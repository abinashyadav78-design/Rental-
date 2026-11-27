import {
  DEFAULT_AUTOMATION_CONFIG,
  DEFAULT_TIMEZONE,
  DELIVERY_STATUS,
  MESSAGE_TYPES,
  getDatePartsInTimezone,
  normalizeBillingMonth,
} from "./config.js";
import {
  buildMetaTemplatePayload,
  computeBillBreakdown,
  isFlatPaid,
  normalizeAndValidateWhatsAppPhone,
} from "./phoneAndTemplate.js";
import {
  buildPrivateBillStoragePath,
  buildRentBillPdfFileName,
  getOrCreatePrivateBillPdf,
} from "./pdfGenerator.js";

/**
 * Loads user's WhatsApp automation config merged with safe defaults.
 */
export async function getAutomationConfig(db, userId) {
  const snap = await db
    .collection("users")
    .doc(userId)
    .collection("whatsappAutomationConfig")
    .doc("settings")
    .get();
  const data = snap.exists ? snap.data() || {} : {};
  return {
    ...DEFAULT_AUTOMATION_CONFIG,
    ...data,
    userId,
  };
}

/**
 * Checks whether a tenant is eligible for a specific WhatsApp notification type.
 */
export function evaluateTenantEligibility(flat, messageType, config) {
  if (!flat || !flat.id) {
    return { eligible: false, reason: "Tenant record not found" };
  }
  const status = String(flat.status || "PENDING").toUpperCase();
  if (status === "VACANT" || !String(flat.tenantName || "").trim()) {
    return { eligible: false, reason: "Unit is vacant" };
  }
  if (!flat.whatsappOptIn) {
    return { eligible: false, reason: "Tenant has not opted in to WhatsApp notifications" };
  }
  if (!flat.whatsappNotificationsEnabled) {
    return { eligible: false, reason: "WhatsApp notifications are disabled for this tenant" };
  }

  if (messageType === MESSAGE_TYPES.MONTHLY_BILL && flat.whatsappSendBills === false) {
    return { eligible: false, reason: "Monthly bill WhatsApp alerts disabled for tenant" };
  }
  if (
    (messageType === MESSAGE_TYPES.PAYMENT_REMINDER ||
      messageType === MESSAGE_TYPES.OVERDUE_REMINDER) &&
    flat.whatsappSendReminders === false
  ) {
    return { eligible: false, reason: "Payment reminder WhatsApp alerts disabled for tenant" };
  }
  if (
    messageType === MESSAGE_TYPES.PAYMENT_CONFIRMATION &&
    flat.whatsappSendReceipts === false
  ) {
    return { eligible: false, reason: "Payment confirmation WhatsApp alerts disabled for tenant" };
  }

  if (
    (messageType === MESSAGE_TYPES.PAYMENT_REMINDER ||
      messageType === MESSAGE_TYPES.OVERDUE_REMINDER) &&
    isFlatPaid(flat)
  ) {
    return {
      eligible: false,
      reason: "Payment already confirmed — reminders are blocked after payment",
    };
  }

  const rawNumber = String(flat.whatsappNumber || flat.tenantPhone || "").trim();
  const countryCode = String(flat.whatsappCountryCode || "+91").trim() || "+91";
  const tenantPhone = normalizeAndValidateWhatsAppPhone(rawNumber, countryCode);
  if (!tenantPhone.valid) {
    return { eligible: false, reason: tenantPhone.reason };
  }

  if (config?.testMode) {
    const testPhone = normalizeAndValidateWhatsAppPhone(config.testPhoneNumber, "+91");
    if (!testPhone.valid) {
      return {
        eligible: false,
        reason: "Test Mode is enabled, but a valid Meta test phone number is not configured",
      };
    }
    return {
      eligible: true,
      reason: "",
      recipientE164: testPhone.e164,
      recipientMetaTo: testPhone.metaTo,
      tenantE164: tenantPhone.e164,
      isTestMessage: true,
    };
  }

  return {
    eligible: true,
    reason: "",
    recipientE164: tenantPhone.e164,
    recipientMetaTo: tenantPhone.metaTo,
    tenantE164: tenantPhone.e164,
    isTestMessage: false,
  };
}

/**
 * Generates or reuses an existing monthly bill record for a single tenant.
 * Prevents duplicate bills using deterministic document ID `${monthKey}_${flatId}`.
 */
export async function ensureMonthlyBillForFlat({
  db,
  userId,
  flat,
  property,
  billingMonthInput,
  now = new Date(),
  serverTimestamp = () => now,
}) {
  if (!flat || flat.userId !== userId) {
    throw new Error("Unauthorized tenant/flat relationship");
  }
  if (!property || property.userId !== userId || flat.propertyId !== property.id) {
    throw new Error("Tenant does not belong to the specified property");
  }
  if (String(flat.status || "").toUpperCase() === "VACANT" || !String(flat.tenantName || "").trim()) {
    throw new Error("Cannot generate rental bill for a vacant unit");
  }

  const { monthKey, billingMonth } = normalizeBillingMonth(
    billingMonthInput || property.cycleMonth,
    now,
    DEFAULT_TIMEZONE
  );
  const billId = `${monthKey}_${flat.id}`;
  const billRef = db
    .collection("users")
    .doc(userId)
    .collection("monthlyBills")
    .doc(billId);

  const existingSnap = await billRef.get();
  if (existingSnap.exists) {
    const existing = existingSnap.data();
    const currentlyPaid = isFlatPaid(flat);
    if (Boolean(existing.paid) !== currentlyPaid) {
      await billRef.update({
        paid: currentlyPaid,
        updatedAt: serverTimestamp(),
      });
      return {
        bill: { id: billId, ...existing, paid: currentlyPaid },
        created: false,
      };
    }
    return {
      bill: { id: billId, ...existing },
      created: false,
    };
  }

  const breakdown = computeBillBreakdown(flat, property, billingMonth, monthKey);
  const pdfFileName = buildRentBillPdfFileName(breakdown);
  const storagePath = buildPrivateBillStoragePath(userId, monthKey, flat.id);
  const nowMillis = now.getTime();

  const payload = {
    userId,
    propertyId: property.id,
    propertyName: breakdown.propertyName,
    flatId: flat.id,
    flatNumber: flat.flatNumber,
    tenantName: breakdown.tenantName,
    billingMonth: breakdown.billingMonth,
    monthKey: breakdown.monthKey,
    monthlyRent: breakdown.monthlyRent,
    electricityAmount: breakdown.electricityAmount,
    maintenanceAmount: breakdown.maintenanceAmount,
    previousBalance: breakdown.previousBalance,
    totalAmount: breakdown.totalAmount,
    dueDateLabel: breakdown.dueDateLabel,
    paid: breakdown.paid,
    pdfFileName,
    storagePath,
    generatedAtMillis: nowMillis,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  await billRef.set(payload);
  return {
    bill: { id: billId, ...payload },
    created: true,
  };
}

/**
 * Generates monthly bills for all occupied flats of a user (or specific property),
 * reusing existing records so duplicate bills are never created.
 */
export async function generateMonthlyBillsForUser({
  db,
  userId,
  propertyId = null,
  billingMonthInput = "",
  now = new Date(),
  serverTimestamp = () => now,
}) {
  const propsSnap = await db.collection("users").doc(userId).collection("properties").get();
  const propertiesById = new Map();
  propsSnap.forEach((doc) => {
    propertiesById.set(doc.id, { id: doc.id, ...doc.data() });
  });

  const flatsSnap = await db.collection("users").doc(userId).collection("flats").get();
  let createdCount = 0;
  let existingCount = 0;
  const bills = [];

  for (const doc of flatsSnap.docs) {
    const flat = { id: doc.id, ...doc.data() };
    if (propertyId && flat.propertyId !== propertyId) continue;
    if (String(flat.status || "").toUpperCase() === "VACANT" || !String(flat.tenantName || "").trim()) {
      continue;
    }
    const property = propertiesById.get(flat.propertyId);
    if (!property) continue;

    const result = await ensureMonthlyBillForFlat({
      db,
      userId,
      flat,
      property,
      billingMonthInput: billingMonthInput || property.cycleMonth,
      now,
      serverTimestamp,
    });
    if (result.created) createdCount += 1;
    else existingCount += 1;
    bills.push(result.bill);
  }

  return {
    totalBills: bills.length,
    createdCount,
    existingCount,
    bills,
  };
}

/**
 * Sends a single WhatsApp notification (Monthly PDF Bill, Payment Reminder,
 * Overdue Reminder, or Payment Confirmation) with full server-side verification,
 * duplicate prevention, Meta Media API upload, retries, and Firestore logging.
 */
export async function sendWhatsAppNotificationForFlat({
  db,
  storageBucket = null,
  whatsappClient,
  userId,
  flatId,
  messageType = MESSAGE_TYPES.MONTHLY_BILL,
  billingMonthInput = "",
  forceResendMessageId = null,
  paymentDetails = null,
  now = new Date(),
  serverTimestamp = () => now,
}) {
  const flatSnap = await db.collection("users").doc(userId).collection("flats").doc(flatId).get();
  if (!flatSnap.exists) {
    throw new Error("Tenant record not found");
  }
  const flat = { id: flatSnap.id, ...flatSnap.data() };
  if (flat.userId !== userId) {
    throw new Error("Unauthorized tenant access");
  }

  const propSnap = await db
    .collection("users")
    .doc(userId)
    .collection("properties")
    .doc(flat.propertyId)
    .get();
  if (!propSnap.exists) {
    throw new Error("Associated property not found");
  }
  const property = { id: propSnap.id, ...propSnap.data() };
  if (property.userId !== userId) {
    throw new Error("Unauthorized property access");
  }

  const config = await getAutomationConfig(db, userId);
  const eligibility = evaluateTenantEligibility(flat, messageType, config);
  if (!eligibility.eligible) {
    return {
      sent: false,
      skipped: true,
      reason: eligibility.reason,
      flatId,
      tenantName: flat.tenantName,
    };
  }

  // Ensure deterministic bill exists (reusing existing bill if already generated)
  const { bill } = await ensureMonthlyBillForFlat({
    db,
    userId,
    flat,
    property,
    billingMonthInput: billingMonthInput || property.cycleMonth,
    now,
    serverTimestamp,
  });

  // Extra server-side verification that bill belongs strictly to this tenant
  if (bill.flatId !== flat.id || bill.userId !== userId) {
    throw new Error("Bill-to-tenant ownership mismatch detected; aborting send");
  }

  // Extra guard: never send payment/overdue reminder if bill is marked paid
  if (
    (messageType === MESSAGE_TYPES.PAYMENT_REMINDER ||
      messageType === MESSAGE_TYPES.OVERDUE_REMINDER) &&
    (bill.paid || isFlatPaid(flat))
  ) {
    return {
      sent: false,
      skipped: true,
      reason: "Payment already confirmed — reminders are blocked after payment",
      flatId,
      billId: bill.id,
      tenantName: flat.tenantName,
    };
  }

  const receiptSuffix =
    messageType === MESSAGE_TYPES.PAYMENT_CONFIRMATION && paymentDetails?.receiptNo
      ? `_${String(paymentDetails.receiptNo).replace(/[^a-zA-Z0-9_-]/g, "")}`
      : "";
  const idempotencyKey = `${bill.monthKey}_${flat.id}_${messageType}${receiptSuffix}`;
  const messagesCol = db.collection("users").doc(userId).collection("whatsappMessages");
  const msgDocId = forceResendMessageId || idempotencyKey;
  const msgRef = messagesCol.doc(msgDocId);

  const existingMsgSnap = await msgRef.get();
  if (existingMsgSnap.exists) {
    const existingMsg = existingMsgSnap.data();
    const status = String(existingMsg.status || "").toUpperCase();
    const isAlreadySent =
      status === DELIVERY_STATUS.ACCEPTED ||
      status === DELIVERY_STATUS.SENT ||
      status === DELIVERY_STATUS.DELIVERED ||
      status === DELIVERY_STATUS.READ;
    if (isAlreadySent) {
      return {
        sent: false,
        duplicatePrevented: true,
        reason: `Duplicate prevented: ${messageType} already ${status} for ${bill.billingMonth}`,
        messageDocId: msgDocId,
        whatsappMessageId: existingMsg.whatsappMessageId || "",
        flatId,
        billId: bill.id,
        tenantName: flat.tenantName,
      };
    }
  }

  const previousRetries = existingMsgSnap.exists
    ? Number(existingMsgSnap.data()?.retryCount || 0)
    : 0;

  let mediaId = "";
  let pdfFileName = bill.pdfFileName || buildRentBillPdfFileName(bill);
  const templateName = resolveTemplateName(messageType, config);

  try {
    if (messageType === MESSAGE_TYPES.MONTHLY_BILL) {
      const { buffer: pdfBuffer } = await getOrCreatePrivateBillPdf({
        storageBucket,
        storagePath: bill.storagePath,
        bill: { ...bill, billId: bill.id },
        ownerUpiId: property.upiId || "",
      });
      const uploadRes = await whatsappClient.uploadPdfMedia({
        pdfBuffer,
        fileName: pdfFileName,
      });
      mediaId = uploadRes.mediaId;
    }

    const templatePayload = buildMetaTemplatePayload({
      toMetaPhone: eligibility.recipientMetaTo,
      messageType,
      bill: {
        ...bill,
        effectivePending: Math.max(0, Number(flat.pendingAmount) || bill.totalAmount),
      },
      config,
      mediaId,
      pdfFileName,
      paymentDetails,
    });

    const sendRes = await whatsappClient.sendTemplateMessage(templatePayload);
    const nowMillis = now.getTime();

    const logRecord = {
      userId,
      propertyId: property.id,
      propertyName: property.name || bill.propertyName,
      flatId: flat.id,
      flatNumber: flat.flatNumber,
      tenantName: flat.tenantName,
      mobileNumber: eligibility.recipientE164,
      billingMonth: bill.billingMonth,
      monthKey: bill.monthKey,
      billId: bill.id,
      billAmount: bill.totalAmount,
      messageType,
      status: DELIVERY_STATUS.ACCEPTED,
      whatsappMessageId: sendRes.whatsappMessageId,
      mediaId,
      pdfFileName: messageType === MESSAGE_TYPES.MONTHLY_BILL ? pdfFileName : "",
      templateName,
      idempotencyKey,
      retryCount: previousRetries + (sendRes.attempts || 1),
      errorCode: "",
      errorMessage: "",
      isTestMessage: eligibility.isTestMessage,
      sentAtMillis: nowMillis,
      deliveredAtMillis: 0,
      readAtMillis: 0,
      failedAtMillis: 0,
      createdAt: existingMsgSnap.exists ? existingMsgSnap.data().createdAt : serverTimestamp(),
      updatedAt: serverTimestamp(),
    };

    await msgRef.set(logRecord);

    // Server-only webhook lookup index for O(1) delivery status updates
    if (sendRes.whatsappMessageId) {
      await db.collection("whatsappMessageIndex").doc(sendRes.whatsappMessageId).set({
        userId,
        messageDocId: msgDocId,
        flatId: flat.id,
        billId: bill.id,
        createdAt: serverTimestamp(),
      });
    }

    // Update flat dispatch detail without overwriting PAID status
    if (!isFlatPaid(flat) && messageType === MESSAGE_TYPES.MONTHLY_BILL) {
      await db
        .collection("users")
        .doc(userId)
        .collection("flats")
        .doc(flat.id)
        .update({
          billDispatchStatus: "DELIVERED",
          billStatusDetail: `WhatsApp API accepted (${bill.billingMonth})`.slice(0, 120),
          updatedAt: serverTimestamp(),
        });
    }

    return {
      sent: true,
      messageDocId: msgDocId,
      whatsappMessageId: sendRes.whatsappMessageId,
      mediaId,
      pdfFileName,
      billId: bill.id,
      flatId: flat.id,
      tenantName: flat.tenantName,
      mobileNumber: eligibility.recipientE164,
      isTestMessage: eligibility.isTestMessage,
      status: DELIVERY_STATUS.ACCEPTED,
    };
  } catch (err) {
    const nowMillis = now.getTime();
    const errorCode = String(err?.metaCode || err?.httpStatus || "SEND_FAILED").slice(0, 40);
    const errorMessage = String(err?.message || "Failed to send WhatsApp message").slice(0, 240);

    const failedRecord = {
      userId,
      propertyId: property.id,
      propertyName: property.name || bill.propertyName,
      flatId: flat.id,
      flatNumber: flat.flatNumber,
      tenantName: flat.tenantName,
      mobileNumber: eligibility.recipientE164,
      billingMonth: bill.billingMonth,
      monthKey: bill.monthKey,
      billId: bill.id,
      billAmount: bill.totalAmount,
      messageType,
      status: DELIVERY_STATUS.FAILED,
      whatsappMessageId: "",
      mediaId,
      pdfFileName: messageType === MESSAGE_TYPES.MONTHLY_BILL ? pdfFileName : "",
      templateName,
      idempotencyKey,
      retryCount: previousRetries + (err?.attempts || 1),
      errorCode,
      errorMessage,
      isTestMessage: eligibility.isTestMessage,
      sentAtMillis: 0,
      deliveredAtMillis: 0,
      readAtMillis: 0,
      failedAtMillis: nowMillis,
      createdAt: existingMsgSnap.exists ? existingMsgSnap.data().createdAt : serverTimestamp(),
      updatedAt: serverTimestamp(),
    };

    await msgRef.set(failedRecord);

    return {
      sent: false,
      failed: true,
      messageDocId: msgDocId,
      billId: bill.id,
      flatId: flat.id,
      tenantName: flat.tenantName,
      errorCode,
      errorMessage,
      status: DELIVERY_STATUS.FAILED,
    };
  }
}

/**
 * Bulk-sends a notification type across all eligible tenants for a user (optionally filtered by propertyId).
 */
export async function sendBulkNotificationsForUser({
  db,
  storageBucket = null,
  whatsappClient,
  userId,
  propertyId = null,
  messageType = MESSAGE_TYPES.MONTHLY_BILL,
  billingMonthInput = "",
  now = new Date(),
  serverTimestamp = () => now,
}) {
  const flatsSnap = await db.collection("users").doc(userId).collection("flats").get();
  const results = [];
  let sentCount = 0;
  let duplicateCount = 0;
  let skippedCount = 0;
  let failedCount = 0;

  for (const doc of flatsSnap.docs) {
    const flat = { id: doc.id, ...doc.data() };
    if (propertyId && flat.propertyId !== propertyId) continue;
    const outcome = await sendWhatsAppNotificationForFlat({
      db,
      storageBucket,
      whatsappClient,
      userId,
      flatId: flat.id,
      messageType,
      billingMonthInput,
      now,
      serverTimestamp,
    });
    results.push(outcome);
    if (outcome.sent) sentCount += 1;
    else if (outcome.duplicatePrevented) duplicateCount += 1;
    else if (outcome.failed) failedCount += 1;
    else skippedCount += 1;
  }

  return {
    messageType,
    sentCount,
    duplicateCount,
    skippedCount,
    failedCount,
    totalProcessed: results.length,
    results,
  };
}

/**
 * Processes incoming Meta WhatsApp webhook delivery-status events:
 *   accepted -> ACCEPTED
 *   sent     -> SENT
 *   delivered -> DELIVERED
 *   read     -> READ
 *   failed   -> FAILED (with errorCode & errorMessage)
 */
export async function processMetaWebhookStatuses({
  db,
  webhookPayload,
  now = new Date(),
  serverTimestamp = () => now,
}) {
  const entries = Array.isArray(webhookPayload?.entry) ? webhookPayload.entry : [];
  let processedCount = 0;
  let updatedCount = 0;

  for (const entry of entries) {
    const changes = Array.isArray(entry?.changes) ? entry.changes : [];
    for (const change of changes) {
      const statuses = Array.isArray(change?.value?.statuses) ? change.value.statuses : [];
      for (const statusEvent of statuses) {
        processedCount += 1;
        const wamid = String(statusEvent?.id || "").trim();
        if (!wamid) continue;

        const indexSnap = await db.collection("whatsappMessageIndex").doc(wamid).get();
        if (!indexSnap.exists) continue;
        const { userId, messageDocId, flatId } = indexSnap.data() || {};
        if (!userId || !messageDocId) continue;

        const rawStatus = String(statusEvent?.status || "").toLowerCase();
        const mappedStatus = mapMetaStatus(rawStatus);
        if (!mappedStatus) continue;

        const eventMillis = statusEvent?.timestamp
          ? Number(statusEvent.timestamp) * 1000
          : now.getTime();
        const msgRef = db
          .collection("users")
          .doc(userId)
          .collection("whatsappMessages")
          .doc(messageDocId);

        const updates = {
          status: mappedStatus,
          updatedAt: serverTimestamp(),
        };
        if (mappedStatus === DELIVERY_STATUS.SENT) {
          updates.sentAtMillis = eventMillis;
        } else if (mappedStatus === DELIVERY_STATUS.DELIVERED) {
          updates.deliveredAtMillis = eventMillis;
        } else if (mappedStatus === DELIVERY_STATUS.READ) {
          updates.readAtMillis = eventMillis;
        } else if (mappedStatus === DELIVERY_STATUS.FAILED) {
          updates.failedAtMillis = eventMillis;
          const firstErr = Array.isArray(statusEvent?.errors) ? statusEvent.errors[0] : null;
          updates.errorCode = String(firstErr?.code || "WEBHOOK_FAILED").slice(0, 40);
          updates.errorMessage = String(
            firstErr?.title || firstErr?.message || firstErr?.error_data?.details || "Delivery failed"
          ).slice(0, 240);
        }

        await msgRef.update(updates);
        updatedCount += 1;

        if (flatId && (mappedStatus === DELIVERY_STATUS.DELIVERED || mappedStatus === DELIVERY_STATUS.READ)) {
          const flatRef = db.collection("users").doc(userId).collection("flats").doc(flatId);
          const flatSnap = await flatRef.get();
          if (flatSnap.exists && !isFlatPaid(flatSnap.data())) {
            await flatRef.update({
              billDispatchStatus: "DELIVERED",
              billStatusDetail: `WhatsApp ${mappedStatus.toLowerCase()}`,
              updatedAt: serverTimestamp(),
            });
          }
        }
      }
    }
  }

  return { processedCount, updatedCount };
}

/**
 * Executes the daily Asia/Kolkata scheduled billing checks for a single user
 * according to their configured dates (default: 1st generate, 3rd send PDF bills,
 * 5th payment reminder, 10th overdue reminder).
 */
export async function runScheduledBillingForUser({
  db,
  storageBucket = null,
  whatsappClient,
  userId,
  now = new Date(),
  serverTimestamp = () => now,
}) {
  const config = await getAutomationConfig(db, userId);
  if (!config.automationEnabled) {
    return { userId, skipped: true, reason: "Automation disabled by admin", actions: [] };
  }

  const timeZone = config.timezone || DEFAULT_TIMEZONE;
  const dateParts = getDatePartsInTimezone(now, timeZone);
  const actions = [];

  if (dateParts.day === Number(config.billGenerationDay || 1)) {
    const res = await generateMonthlyBillsForUser({
      db,
      userId,
      billingMonthInput: dateParts.billingMonth,
      now,
      serverTimestamp,
    });
    actions.push({ step: "GENERATE_BILLS", ...res });
  }

  if (dateParts.day === Number(config.billSendDay || 3)) {
    const res = await sendBulkNotificationsForUser({
      db,
      storageBucket,
      whatsappClient,
      userId,
      messageType: MESSAGE_TYPES.MONTHLY_BILL,
      billingMonthInput: dateParts.billingMonth,
      now,
      serverTimestamp,
    });
    actions.push({ step: "SEND_PDF_BILLS", ...res });
  }

  if (dateParts.day === Number(config.paymentReminderDay || 5)) {
    const res = await sendBulkNotificationsForUser({
      db,
      storageBucket,
      whatsappClient,
      userId,
      messageType: MESSAGE_TYPES.PAYMENT_REMINDER,
      billingMonthInput: dateParts.billingMonth,
      now,
      serverTimestamp,
    });
    actions.push({ step: "SEND_PAYMENT_REMINDERS", ...res });
  }

  if (dateParts.day === Number(config.overdueReminderDay || 10)) {
    const res = await sendBulkNotificationsForUser({
      db,
      storageBucket,
      whatsappClient,
      userId,
      messageType: MESSAGE_TYPES.OVERDUE_REMINDER,
      billingMonthInput: dateParts.billingMonth,
      now,
      serverTimestamp,
    });
    actions.push({ step: "SEND_OVERDUE_REMINDERS", ...res });
  }

  return {
    userId,
    skipped: false,
    dayOfMonth: dateParts.day,
    billingMonth: dateParts.billingMonth,
    actions,
  };
}

function mapMetaStatus(rawStatus) {
  switch (rawStatus) {
    case "accepted":
      return DELIVERY_STATUS.ACCEPTED;
    case "sent":
      return DELIVERY_STATUS.SENT;
    case "delivered":
      return DELIVERY_STATUS.DELIVERED;
    case "read":
      return DELIVERY_STATUS.READ;
    case "failed":
      return DELIVERY_STATUS.FAILED;
    default:
      return null;
  }
}

function resolveTemplateName(messageType, config) {
  switch (messageType) {
    case MESSAGE_TYPES.MONTHLY_BILL:
      return String(config?.billTemplateName || "rental_monthly_bill_pdf");
    case MESSAGE_TYPES.PAYMENT_REMINDER:
      return String(config?.reminderTemplateName || "rental_payment_reminder");
    case MESSAGE_TYPES.OVERDUE_REMINDER:
      return String(config?.overdueTemplateName || "rental_overdue_reminder");
    case MESSAGE_TYPES.PAYMENT_CONFIRMATION:
      return String(config?.confirmationTemplateName || "rental_payment_confirmation");
    default:
      return "rental_monthly_bill_pdf";
  }
}
