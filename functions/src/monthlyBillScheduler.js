import {
  DEFAULT_TIMEZONE,
  getDatePartsInTimezone,
  normalizeBillingMonth,
} from "./config.js";
import { buildPrivateBillStoragePath, buildRentBillPdfFileName } from "./pdfGenerator.js";

/**
 * Cloud Scheduler cron expression: 00:05 on the 1st day of every month.
 * Paired with `Asia/Kolkata` timezone so monthly cycle bills generate immediately
 * as the 1st of each month starts without midnight boundary drift.
 */
export const FIRST_OF_MONTH_CRON = "5 0 1 * *";

export const RUN_STATUS = Object.freeze({
  IN_PROGRESS: "IN_PROGRESS",
  COMPLETED: "COMPLETED",
  FAILED: "FAILED",
});

export const TRIGGER_SOURCE = Object.freeze({
  CLOUD_SCHEDULER_FIRST_OF_MONTH: "CLOUD_SCHEDULER_FIRST_OF_MONTH",
  AUTHENTICATED_ADMIN_API: "AUTHENTICATED_ADMIN_API",
});

const MAX_CURRENCY_AMOUNT = 10_000_000;
const LOCK_STALE_MS = 10 * 60 * 1000; // 10 minutes lease guard against crashed workers
const MAX_BATCH_OPS = 400; // Strictly below Firestore's 500-operation WriteBatch limit

/**
 * Validates that a Firestore document ID contains only safe characters and cannot
 * perform path traversal.
 */
export function isSafeDocId(value) {
  if (typeof value !== "string") return false;
  const trimmed = value.trim();
  return /^[a-zA-Z0-9_-]{1,128}$/.test(trimmed);
}

/**
 * Validates and normalizes the JSON body for authenticated manual monthly-bill endpoints.
 * Any caller-supplied `userId` is explicitly ignored; ownership always derives from the
 * verified Firebase Auth ID token UID.
 */
export function validateManualBillRequestBody(rawBody) {
  if (rawBody === undefined || rawBody === null) {
    return {
      valid: true,
      propertyId: null,
      billingMonth: "",
      applyCycleRollover: true,
    };
  }
  if (typeof rawBody !== "object" || Array.isArray(rawBody)) {
    return { valid: false, error: "Request body must be a JSON object." };
  }

  let propertyId = null;
  if (rawBody.propertyId !== undefined && rawBody.propertyId !== null && rawBody.propertyId !== "") {
    if (typeof rawBody.propertyId !== "string" || !isSafeDocId(rawBody.propertyId)) {
      return {
        valid: false,
        error: "propertyId must be a valid alphanumeric identifier (1-128 characters).",
      };
    }
    propertyId = rawBody.propertyId.trim();
  }

  let billingMonth = "";
  if (
    rawBody.billingMonth !== undefined &&
    rawBody.billingMonth !== null &&
    rawBody.billingMonth !== ""
  ) {
    if (typeof rawBody.billingMonth !== "string") {
      return { valid: false, error: "billingMonth must be a string (e.g. 'Nov 2026' or '2026-11')." };
    }
    const trimmed = rawBody.billingMonth.trim();
    if (
      trimmed.length > 30 ||
      (!/^\d{4}-\d{2}$/.test(trimmed) && !/^[A-Za-z]{3,9}\s+\d{4}$/.test(trimmed))
    ) {
      return {
        valid: false,
        error: "billingMonth must match 'MMM YYYY' (e.g. 'Nov 2026') or 'YYYY-MM' (e.g. '2026-11').",
      };
    }
    billingMonth = trimmed;
  }

  let applyCycleRollover = true;
  if (rawBody.applyCycleRollover !== undefined) {
    if (typeof rawBody.applyCycleRollover !== "boolean") {
      return { valid: false, error: "applyCycleRollover must be a boolean." };
    }
    applyCycleRollover = rawBody.applyCycleRollover;
  }

  return {
    valid: true,
    propertyId,
    billingMonth,
    applyCycleRollover,
  };
}

/**
 * Returns common electricity charge ONLY for RESIDENTIAL units.
 * Commercial units are never billed residential common electricity, and individual
 * tenant electricity bills are tracked separately and excluded from monthly rent bills.
 */
export function effectiveCommonElectricityForFlat(flat) {
  const category = String(flat?.unitCategory || "RESIDENTIAL").trim().toUpperCase();
  if (category !== "RESIDENTIAL") return 0;
  return clampCurrency(flat?.commonElectricityAmount);
}

function clampCurrency(value) {
  const n = Math.round(Number(value) || 0);
  if (!Number.isFinite(n) || n <= 0) return 0;
  return Math.min(n, MAX_CURRENCY_AMOUNT);
}

function formatDayOrdinal(day) {
  const safe = Math.min(31, Math.max(1, Math.trunc(Number(day) || 5)));
  const mod100 = safe % 100;
  if (mod100 >= 11 && mod100 <= 13) return `${safe}th`;
  switch (safe % 10) {
    case 1:
      return `${safe}st`;
    case 2:
      return `${safe}nd`;
    case 3:
      return `${safe}rd`;
    default:
      return `${safe}th`;
  }
}

function parseRentDueDay(rawNextDueLabel) {
  const match = /(\d{1,2})/.exec(String(rawNextDueLabel || "").trim());
  if (!match) return 5;
  const parsed = Number(match[1]);
  if (!Number.isFinite(parsed)) return 5;
  return Math.min(28, Math.max(1, Math.trunc(parsed)));
}

function resolveDueDateLabel(dueDay, billingMonth) {
  return `${String(dueDay).padStart(2, "0")} ${billingMonth}`.slice(0, 40);
}

/**
 * Determines whether a property is eligible for the automated 1st-of-month scheduled run.
 */
export function isPropertyDueForFirstOfMonthRun(property, dateParts) {
  if (!property || typeof property !== "object") {
    return { eligible: false, reason: "Property record missing." };
  }
  if (property.autoDispatchEnabled !== true) {
    return { eligible: false, reason: "Automatic monthly billing is disabled (Manual mode)." };
  }

  const rawDay = Number(property.autoDispatchDay);
  const scheduleDay = Number.isFinite(rawDay) && rawDay >= 1 ? Math.min(31, Math.trunc(rawDay)) : 1;
  if (scheduleDay !== 1) {
    return {
      eligible: false,
      reason: `Property schedule day is ${scheduleDay}, not 1st of month.`,
    };
  }

  if (isPropertyAlreadyBilledForMonth(property, dateParts.monthKey)) {
    return {
      eligible: false,
      duplicatePrevented: true,
      reason: `Bills already generated for ${dateParts.billingMonth}.`,
    };
  }

  return { eligible: true, reason: "" };
}

/**
 * Compares property.cycleMonth and property.autoDispatchMonth against target monthKey
 * using canonical normalization so "Nov 2026", "nov 2026", and "2026-11" all match.
 */
export function isPropertyAlreadyBilledForMonth(property, targetMonthKey, now = new Date()) {
  const checkMonth = (raw) => {
    const trimmed = String(raw || "").trim();
    if (!trimmed) return false;
    const normalized = normalizeBillingMonth(trimmed, now, DEFAULT_TIMEZONE);
    return normalized.monthKey === targetMonthKey;
  };
  return checkMonth(property?.autoDispatchMonth) || checkMonth(property?.cycleMonth);
}

/**
 * Computes the deterministic cycle rollover updates for a single occupied flat and its
 * corresponding `users/{userId}/monthlyBills/{monthKey}_{flatId}` document.
 *
 * Strictly enforces RentLedger billing rules:
 * - Individual tenant `electricityBillAmount` is EXCLUDED from monthly rent bills.
 * - `commonElectricityAmount` is INCLUDED only for `RESIDENTIAL` units (0 for `COMMERCIAL`).
 * - Available `advanceAmount` offsets current cycle charges before adding to `pendingAmount`.
 */
export function computeMonthlyCycleUpdateForFlat({
  flat,
  property,
  userId,
  billingMonth,
  monthKey,
  nowMillis,
}) {
  const monthlyRent = clampCurrency(flat.monthlyRent);
  const commonElectricity = effectiveCommonElectricityForFlat(flat);
  const waterBill = clampCurrency(flat.waterBillAmount);
  const cycleCharge = monthlyRent + commonElectricity + waterBill;

  const previousPending = clampCurrency(flat.pendingAmount);
  const previousAdvance = clampCurrency(flat.advanceAmount);

  const adjustedFromAdvance = Math.max(0, cycleCharge - previousAdvance);
  const remainingAdvance = clampCurrency(previousAdvance - cycleCharge);
  const newPending = clampCurrency(previousPending + adjustedFromAdvance);

  const newStatus =
    newPending > 0 ? "PENDING" : remainingAdvance > 0 ? "ADVANCE" : "PAID";

  const dueDay = parseRentDueDay(flat.nextDueLabel);
  const dueDateLabel = resolveDueDateLabel(dueDay, billingMonth);
  const unitPrefix =
    String(flat.unitCategory || "RESIDENTIAL").trim().toUpperCase() === "COMMERCIAL"
      ? "Shop"
      : "Flat";
  const rawPropName = String(property?.name || "Rental Property").trim();
  const flatNumber = String(flat.flatNumber || "").trim().slice(0, 20);
  const tenantName = String(flat.tenantName || "").trim().slice(0, 80);
  const propertyDisplayName = `${rawPropName} (${unitPrefix} ${flatNumber})`.trim().slice(0, 120);

  const billId = `${monthKey}_${flat.id}`;
  const breakdownForFile = {
    flatNumber,
    monthKey,
    tenantName,
  };
  const pdfFileName = buildRentBillPdfFileName(breakdownForFile).slice(0, 140);
  const storagePath = buildPrivateBillStoragePath(userId, monthKey, flat.id).slice(0, 240);

  const flatUpdate = {
    status: newStatus,
    pendingAmount: newPending,
    advanceAmount: remainingAdvance,
    dueLabel: (newPending > 0 ? `${billingMonth} Bill Due` : "Covered by Advance").slice(0, 80),
    nextDueLabel: `Due: ${formatDayOrdinal(dueDay)}`.slice(0, 60),
    billDispatchStatus: "PENDING_SEND",
    billStatusDetail: `Generated for ${billingMonth}`.slice(0, 120),
    electricityBillPaid: false,
    electricityPaymentDetail: "",
  };

  const totalAmount = clampCurrency(cycleCharge + previousPending);
  const billRecord = {
    userId,
    propertyId: property.id,
    propertyName: propertyDisplayName,
    flatId: flat.id,
    flatNumber,
    tenantName,
    billingMonth: billingMonth.slice(0, 30),
    monthKey: monthKey.slice(0, 16),
    monthlyRent,
    electricityAmount: commonElectricity,
    maintenanceAmount: waterBill,
    previousBalance: previousPending,
    totalAmount,
    dueDateLabel,
    paid: newPending === 0,
    pdfFileName,
    storagePath,
    generatedAtMillis: nowMillis,
  };

  return {
    billId,
    cycleCharge,
    newPending,
    remainingAdvance,
    flatUpdate,
    billRecord,
  };
}

/**
 * Commits an array of Firestore write descriptors in chunks of at most MAX_BATCH_OPS
 * so large properties with hundreds of flats never hit Firestore's 500-op WriteBatch limit.
 */
async function commitChunkedWrites(db, writeOps) {
  if (writeOps.length === 0) return;

  if (typeof db.batch === "function") {
    for (let i = 0; i < writeOps.length; i += MAX_BATCH_OPS) {
      const slice = writeOps.slice(i, i + MAX_BATCH_OPS);
      const batch = db.batch();
      for (const op of slice) {
        if (op.type === "set") {
          batch.set(op.ref, op.data);
        } else if (op.type === "update") {
          batch.update(op.ref, op.data);
        }
      }
      await batch.commit();
    }
    return;
  }

  // Fallback for lightweight in-memory test doubles without batch()
  for (const op of writeOps) {
    if (op.type === "set") {
      await op.ref.set(op.data);
    } else if (op.type === "update") {
      await op.ref.update(op.data);
    }
  }
}

/**
 * Runs a Firestore transaction if supported by `db`, or falls back cleanly for minimal mocks.
 */
async function executeTransaction(db, updateFn) {
  if (typeof db.runTransaction === "function") {
    return db.runTransaction(updateFn);
  }
  const tx = {
    get: (ref) => ref.get(),
    set: (ref, data) => ref.set(data),
    update: (ref, data) => ref.update(data),
  };
  return updateFn(tx);
}

/**
 * Executes secure, transactionally idempotent monthly cycle bill generation for a single
 * property owned by `userId`.
 *
 * Security & Reliability Guarantees:
 * - Strictly validates `userId` and `propertyId` identifiers before constructing paths.
 * - Verifies `property.userId === userId` and `flat.userId === userId` on every record.
 * - Claims a transactional per-(monthKey, userId, propertyId) lock in server-only
 *   `monthlyBillGenerationRuns/{runId}` so concurrent invocations or Cloud Scheduler retries
 *   NEVER double-bill tenants.
 * - Writes an immutable, sanitized audit record under `users/{userId}/billGenerationRuns/{monthKey}_{propertyId}`.
 */
export async function executeMonthlyCycleGenerationForProperty({
  db,
  userId,
  propertyId,
  billingMonthInput = "",
  triggerSource = TRIGGER_SOURCE.CLOUD_SCHEDULER_FIRST_OF_MONTH,
  respectScheduleDay = false,
  now = new Date(),
  serverTimestamp = () => now,
}) {
  if (!isSafeDocId(userId) || !isSafeDocId(propertyId)) {
    throw new Error("Invalid userId or propertyId.");
  }

  const dateParts = getDatePartsInTimezone(now, DEFAULT_TIMEZONE);
  const { monthKey, billingMonth } = normalizeBillingMonth(
    billingMonthInput || dateParts.billingMonth,
    now,
    DEFAULT_TIMEZONE
  );
  const nowMillis = now.getTime();
  const lockId = `${monthKey}_${userId}_${propertyId}`;
  const auditId = `${monthKey}_${propertyId}`;

  const lockRef = db.collection("monthlyBillGenerationRuns").doc(lockId);
  const propertyRef = db
    .collection("users")
    .doc(userId)
    .collection("properties")
    .doc(propertyId);
  const auditRef = db
    .collection("users")
    .doc(userId)
    .collection("billGenerationRuns")
    .doc(auditId);

  // Step 1: Transactionally verify ownership, schedule eligibility, and idempotency lock
  const lockOutcome = await executeTransaction(db, async (tx) => {
    const [propSnap, lockSnap] = await Promise.all([tx.get(propertyRef), tx.get(lockRef)]);

    if (!propSnap.exists) {
      return { acquired: false, notFound: true, reason: "Property not found." };
    }

    const property = { id: propSnap.id, ...(propSnap.data() || {}) };
    if (property.userId !== userId) {
      return { acquired: false, forbidden: true, reason: "Property ownership mismatch." };
    }

    if (lockSnap.exists) {
      const existingLock = lockSnap.data() || {};
      const lockStatus = String(existingLock.status || "").toUpperCase();
      const acquiredAt = Number(existingLock.lockAcquiredAtMillis || 0);
      const isFreshLease =
        lockStatus === RUN_STATUS.IN_PROGRESS && nowMillis - acquiredAt < LOCK_STALE_MS;

      if (lockStatus === RUN_STATUS.COMPLETED || isFreshLease) {
        return {
          acquired: false,
          duplicatePrevented: true,
          propertyName: String(property.name || ""),
          reason:
            lockStatus === RUN_STATUS.COMPLETED
              ? `Monthly cycle bills for ${billingMonth} were already generated.`
              : `Monthly cycle bill generation for ${billingMonth} is already in progress.`,
        };
      }
    }

    if (respectScheduleDay) {
      const scheduleCheck = isPropertyDueForFirstOfMonthRun(property, {
        ...dateParts,
        monthKey,
        billingMonth,
      });
      if (!scheduleCheck.eligible) {
        return {
          acquired: false,
          duplicatePrevented: Boolean(scheduleCheck.duplicatePrevented),
          skipped: !scheduleCheck.duplicatePrevented,
          propertyName: String(property.name || ""),
          reason: scheduleCheck.reason,
        };
      }
    } else if (isPropertyAlreadyBilledForMonth(property, monthKey, now)) {
      return {
        acquired: false,
        duplicatePrevented: true,
        propertyName: String(property.name || ""),
        reason: `Monthly cycle bills for ${billingMonth} were already generated.`,
      };
    }

    tx.set(lockRef, {
      runId: lockId,
      userId,
      propertyId,
      monthKey,
      billingMonth,
      triggerSource,
      status: RUN_STATUS.IN_PROGRESS,
      lockAcquiredAtMillis: nowMillis,
      completedAtMillis: 0,
      generatedFlatsCount: 0,
      totalBilledAmount: 0,
      errorCode: "",
      createdAt: lockSnap.exists ? lockSnap.data()?.createdAt || serverTimestamp() : serverTimestamp(),
      updatedAt: serverTimestamp(),
    });

    return { acquired: true, property };
  });

  if (!lockOutcome.acquired) {
    return {
      executed: false,
      userId,
      propertyId,
      monthKey,
      billingMonth,
      notFound: Boolean(lockOutcome.notFound),
      forbidden: Boolean(lockOutcome.forbidden),
      duplicatePrevented: Boolean(lockOutcome.duplicatePrevented),
      skipped: Boolean(lockOutcome.skipped),
      reason: lockOutcome.reason,
      generatedFlatsCount: 0,
      skippedVacantCount: 0,
      totalBilledAmount: 0,
    };
  }

  const property = lockOutcome.property;

  try {
    // Step 2: Load flats scoped strictly to this owner and property
    const flatsSnap = await db.collection("users").doc(userId).collection("flats").get();
    const occupiedFlats = [];
    let skippedVacantCount = 0;

    for (const doc of flatsSnap.docs) {
      const data = doc.data() || {};
      if (data.propertyId !== propertyId) continue;
      if (data.userId !== userId) {
        // Never mutate records failing owner verification
        continue;
      }
      const status = String(data.status || "PENDING").trim().toUpperCase();
      const tenantName = String(data.tenantName || "").trim();
      if (status === "VACANT" || !tenantName) {
        skippedVacantCount += 1;
        continue;
      }
      occupiedFlats.push({ id: doc.id, ...data });
    }

    // Step 3: Build atomic batch operations (flats + monthlyBills + property cycleMonth)
    const writeOps = [];
    let totalBilledAmount = 0;
    const monthlyBillsCol = db.collection("users").doc(userId).collection("monthlyBills");
    const flatsCol = db.collection("users").doc(userId).collection("flats");

    for (const flat of occupiedFlats) {
      const computed = computeMonthlyCycleUpdateForFlat({
        flat,
        property,
        userId,
        billingMonth,
        monthKey,
        nowMillis,
      });

      totalBilledAmount += computed.billRecord.totalAmount;

      writeOps.push({
        type: "update",
        ref: flatsCol.doc(flat.id),
        data: {
          ...computed.flatUpdate,
          updatedAt: serverTimestamp(),
        },
      });

      const billRef = monthlyBillsCol.doc(computed.billId);
      const existingBillSnap = await billRef.get();
      if (existingBillSnap.exists) {
        writeOps.push({
          type: "update",
          ref: billRef,
          data: {
            monthlyRent: computed.billRecord.monthlyRent,
            electricityAmount: computed.billRecord.electricityAmount,
            maintenanceAmount: computed.billRecord.maintenanceAmount,
            previousBalance: computed.billRecord.previousBalance,
            totalAmount: computed.billRecord.totalAmount,
            dueDateLabel: computed.billRecord.dueDateLabel,
            paid: computed.billRecord.paid,
            pdfFileName: computed.billRecord.pdfFileName,
            storagePath: computed.billRecord.storagePath,
            updatedAt: serverTimestamp(),
          },
        });
      } else {
        writeOps.push({
          type: "set",
          ref: billRef,
          data: {
            ...computed.billRecord,
            createdAt: serverTimestamp(),
            updatedAt: serverTimestamp(),
          },
        });
      }
    }

    // Update property cycle markers when at least one occupied flat was billed
    if (occupiedFlats.length > 0) {
      writeOps.push({
        type: "update",
        ref: propertyRef,
        data: {
          cycleMonth: billingMonth.slice(0, 30),
          autoDispatchMonth: billingMonth.slice(0, 30),
          updatedAt: serverTimestamp(),
        },
      });
    }

    await commitChunkedWrites(db, writeOps);

    const completedAtMillis = Date.now();
    const finalStatus = RUN_STATUS.COMPLETED;

    // Step 4: Finalize server-only lock & write sanitized owner-readable audit summary
    await lockRef.update({
      status: finalStatus,
      completedAtMillis,
      generatedFlatsCount: occupiedFlats.length,
      skippedVacantCount,
      totalBilledAmount,
      errorCode: "",
      updatedAt: serverTimestamp(),
    });

    await auditRef.set({
      runId: auditId,
      userId,
      propertyId,
      propertyName: String(property.name || "Rental Property").trim().slice(0, 80),
      monthKey,
      billingMonth,
      triggerSource,
      status: finalStatus,
      generatedFlatsCount: occupiedFlats.length,
      skippedVacantCount,
      totalBilledAmount,
      completedAtMillis,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp(),
    });

    return {
      executed: true,
      runId: auditId,
      userId,
      propertyId,
      monthKey,
      billingMonth,
      generatedFlatsCount: occupiedFlats.length,
      skippedVacantCount,
      totalBilledAmount,
      duplicatePrevented: false,
      skipped: false,
    };
  } catch (err) {
    const safeErrorCode = String(err?.code || "BILL_GEN_FAILED").slice(0, 40);
    try {
      await lockRef.update({
        status: RUN_STATUS.FAILED,
        errorCode: safeErrorCode,
        updatedAt: serverTimestamp(),
      });
    } catch (_lockErr) {
      // Preserve primary error
    }
    throw err;
  }
}

/**
 * Scheduled 1st-of-month orchestrator invoked by Firebase Cloud Functions v2 `onSchedule`.
 * Scans all properties with `autoDispatchEnabled == true` across owners, enforces strict
 * path-to-field owner verification, isolates per-property errors, and logs only sanitized metrics.
 */
export async function runFirstOfMonthScheduledBilling({
  db,
  now = new Date(),
  serverTimestamp = () => now,
  logger = console,
}) {
  const dateParts = getDatePartsInTimezone(now, DEFAULT_TIMEZONE);
  const propsQuery = db.collectionGroup("properties");
  const propsSnap =
    typeof propsQuery.where === "function"
      ? await propsQuery.where("autoDispatchEnabled", "==", true).get()
      : await propsQuery.get();

  let scannedProperties = 0;
  let processedProperties = 0;
  let generatedBillsTotal = 0;
  let skippedProperties = 0;
  let duplicatePreventedProperties = 0;
  let failedProperties = 0;

  for (const doc of propsSnap.docs) {
    scannedProperties += 1;
    const data = doc.data() || {};
    const pathUserId = doc.ref?.parent?.parent?.id || "";
    const fieldUserId = typeof data.userId === "string" ? data.userId.trim() : "";

    // Strict ownership integrity check between document path and userId field
    if (
      !isSafeDocId(pathUserId) ||
      !isSafeDocId(doc.id) ||
      !fieldUserId ||
      pathUserId !== fieldUserId
    ) {
      skippedProperties += 1;
      continue;
    }

    if (data.autoDispatchEnabled !== true) {
      skippedProperties += 1;
      continue;
    }

    try {
      const outcome = await executeMonthlyCycleGenerationForProperty({
        db,
        userId: pathUserId,
        propertyId: doc.id,
        billingMonthInput: dateParts.billingMonth,
        triggerSource: TRIGGER_SOURCE.CLOUD_SCHEDULER_FIRST_OF_MONTH,
        respectScheduleDay: true,
        now,
        serverTimestamp,
      });

      if (outcome.executed) {
        processedProperties += 1;
        generatedBillsTotal += outcome.generatedFlatsCount;
      } else if (outcome.duplicatePrevented) {
        duplicatePreventedProperties += 1;
      } else {
        skippedProperties += 1;
      }
    } catch (err) {
      failedProperties += 1;
      // Log only opaque IDs and error code — never tenant PII or credentials
      logger.error(
        `[scheduledMonthlyBillGeneration] Property billing failed (propertyId=${doc.id}, code=${String(err?.code || "ERR").slice(0, 40)})`
      );
    }
  }

  return {
    monthKey: dateParts.monthKey,
    billingMonth: dateParts.billingMonth,
    scannedProperties,
    processedProperties,
    generatedBillsTotal,
    skippedProperties,
    duplicatePreventedProperties,
    failedProperties,
  };
}

/**
 * Factory for the authenticated HTTPS endpoint `triggerMonthlyCycleBills`.
 * Enables a signed-in property owner to securely invoke server-side cycle bill generation
 * for one property or all their properties while enforcing Firebase Auth verification,
 * strict input validation, and transactional duplicate-billing prevention.
 */
export function createTriggerMonthlyCycleBillsHandler({
  db,
  authenticateRequest,
  serverTimestamp,
  nowProvider = () => new Date(),
}) {
  return async function handleTriggerMonthlyCycleBills(req, res) {
    if (typeof res.set === "function") {
      res.set("Cache-Control", "no-store");
      res.set("X-Content-Type-Options", "nosniff");
    }

    const uid = await authenticateRequest(req, res);
    if (!uid) return;

    const validation = validateManualBillRequestBody(req.body);
    if (!validation.valid) {
      res.status(400).json({ error: validation.error });
      return;
    }

    const now = nowProvider();
    try {
      let targetPropertyIds = [];
      if (validation.propertyId) {
        targetPropertyIds = [validation.propertyId];
      } else {
        const propsSnap = await db.collection("users").doc(uid).collection("properties").get();
        targetPropertyIds = propsSnap.docs.map((d) => d.id).filter((id) => isSafeDocId(id));
      }

      const results = [];
      let totalGeneratedFlats = 0;
      let duplicatePreventedCount = 0;

      for (const propId of targetPropertyIds) {
        const outcome = await executeMonthlyCycleGenerationForProperty({
          db,
          userId: uid,
          propertyId: propId,
          billingMonthInput: validation.billingMonth,
          triggerSource: TRIGGER_SOURCE.AUTHENTICATED_ADMIN_API,
          respectScheduleDay: false,
          now,
          serverTimestamp,
        });

        if (outcome.notFound && validation.propertyId) {
          res.status(404).json({ error: "Property not found." });
          return;
        }
        if (outcome.forbidden) {
          res.status(403).json({ error: "Forbidden." });
          return;
        }

        if (outcome.executed) totalGeneratedFlats += outcome.generatedFlatsCount;
        if (outcome.duplicatePrevented) duplicatePreventedCount += 1;

        results.push({
          propertyId: outcome.propertyId,
          executed: outcome.executed,
          duplicatePrevented: outcome.duplicatePrevented,
          monthKey: outcome.monthKey,
          billingMonth: outcome.billingMonth,
          generatedFlatsCount: outcome.generatedFlatsCount,
          skippedVacantCount: outcome.skippedVacantCount,
          totalBilledAmount: outcome.totalBilledAmount,
          runId: outcome.runId || "",
          reason: outcome.reason || "",
        });
      }

      res.status(200).json({
        ok: true,
        totalPropertiesChecked: targetPropertyIds.length,
        generatedFlatsCount: totalGeneratedFlats,
        duplicatePreventedCount,
        results,
      });
    } catch (_err) {
      res.status(500).json({ error: "Failed to execute monthly cycle bill generation." });
    }
  };
}
