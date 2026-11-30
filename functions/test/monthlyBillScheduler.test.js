import test from "node:test";
import assert from "node:assert/strict";
import {
  FIRST_OF_MONTH_CRON,
  RUN_STATUS,
  TRIGGER_SOURCE,
  computeMonthlyCycleUpdateForFlat,
  createTriggerMonthlyCycleBillsHandler,
  effectiveCommonElectricityForFlat,
  executeMonthlyCycleGenerationForProperty,
  isPropertyDueForFirstOfMonthRun,
  isSafeDocId,
  runFirstOfMonthScheduledBilling,
  validateManualBillRequestBody,
} from "../src/monthlyBillScheduler.js";
import { DEFAULT_TIMEZONE, getDatePartsInTimezone } from "../src/config.js";

/**
 * Full-featured in-memory Firestore mock supporting doc/collection/collectionGroup/where/
 * runTransaction/batch so scheduled billing & concurrency locks run deterministically.
 */
function createTransactionalMockFirestore() {
  const store = new Map();
  let batchCommitCount = 0;
  let maxOpsInSingleBatch = 0;

  function makeParentChain(docPath) {
    const parts = docPath.split("/");
    if (parts.length < 2) return null;
    const colPath = parts.slice(0, -1).join("/");
    const parentDocPath = parts.length >= 4 ? parts.slice(0, -2).join("/") : null;
    return {
      id: parts[parts.length - 2],
      path: colPath,
      parent: parentDocPath
        ? {
            id: parts[parts.length - 3],
            path: parentDocPath,
          }
        : null,
    };
  }

  function makeDocRef(path) {
    const id = path.split("/").pop();
    return {
      id,
      path,
      parent: makeParentChain(path),
      async get() {
        const val = store.get(path);
        return {
          id,
          ref: this,
          exists: val !== undefined,
          data: () => (val !== undefined ? structuredClone(val) : undefined),
        };
      },
      async set(data) {
        store.set(path, structuredClone(data));
      },
      async update(partial) {
        const cur = store.get(path);
        if (!cur) throw new Error(`Document ${path} does not exist`);
        store.set(path, { ...structuredClone(cur), ...structuredClone(partial) });
      },
      collection(name) {
        return makeColRef(`${path}/${name}`);
      },
    };
  }

  function makeColRef(prefix) {
    return {
      doc(id) {
        return makeDocRef(`${prefix}/${id}`);
      },
      async get() {
        const docs = [];
        const expectedDepth = prefix.split("/").length + 1;
        for (const [k, v] of store.entries()) {
          if (k.startsWith(`${prefix}/`) && k.split("/").length === expectedDepth) {
            const ref = makeDocRef(k);
            docs.push({
              id: ref.id,
              ref,
              exists: true,
              data: () => structuredClone(v),
            });
          }
        }
        return {
          docs,
          forEach(fn) {
            docs.forEach(fn);
          },
        };
      },
    };
  }

  function makeCollectionGroup(collectionId, filters = []) {
    return {
      where(field, op, value) {
        return makeCollectionGroup(collectionId, [...filters, { field, op, value }]);
      },
      async get() {
        const docs = [];
        for (const [k, v] of store.entries()) {
          const parts = k.split("/");
          if (parts.length >= 2 && parts[parts.length - 2] === collectionId) {
            const matches = filters.every((f) => f.op === "==" && v[f.field] === f.value);
            if (matches) {
              const ref = makeDocRef(k);
              docs.push({
                id: ref.id,
                ref,
                exists: true,
                data: () => structuredClone(v),
              });
            }
          }
        }
        return { docs };
      },
    };
  }

  return {
    store,
    getStats: () => ({ batchCommitCount, maxOpsInSingleBatch }),
    collection(name) {
      return makeColRef(name);
    },
    collectionGroup(name) {
      return makeCollectionGroup(name);
    },
    async runTransaction(fn) {
      const staged = [];
      const tx = {
        get: (ref) => ref.get(),
        set: (ref, data) => staged.push({ type: "set", ref, data }),
        update: (ref, data) => staged.push({ type: "update", ref, data }),
      };
      const result = await fn(tx);
      for (const op of staged) {
        if (op.type === "set") await op.ref.set(op.data);
        else await op.ref.update(op.data);
      }
      return result;
    },
    batch() {
      const ops = [];
      return {
        set(ref, data) {
          ops.push({ type: "set", ref, data });
        },
        update(ref, data) {
          ops.push({ type: "update", ref, data });
        },
        async commit() {
          if (ops.length > 500) {
            throw new Error(`Batch exceeded Firestore 500-op limit (${ops.length})`);
          }
          batchCommitCount += 1;
          if (ops.length > maxOpsInSingleBatch) {
            maxOpsInSingleBatch = ops.length;
          }
          for (const op of ops) {
            if (op.type === "set") await op.ref.set(op.data);
            else await op.ref.update(op.data);
          }
        },
      };
    },
  };
}

function createMockResponse() {
  return {
    statusCode: 0,
    headers: {},
    body: null,
    set(key, val) {
      this.headers[key] = val;
      return this;
    },
    status(code) {
      this.statusCode = code;
      return this;
    },
    json(val) {
      this.body = val;
      return this;
    },
  };
}

test("1. Cron expression and 1st-of-month eligibility enforce schedule day, auto mode, and cycle checks", () => {
  assert.equal(FIRST_OF_MONTH_CRON, "5 0 1 * *");
  assert.equal(DEFAULT_TIMEZONE, "Asia/Kolkata");

  // 1st Dec 2026 00:05 IST == 2026-11-30T18:35:00Z
  const decFirstIst = new Date("2026-11-30T18:35:00Z");
  const parts = getDatePartsInTimezone(decFirstIst, DEFAULT_TIMEZONE);
  assert.equal(parts.day, 1);
  assert.equal(parts.monthKey, "2026-12");
  assert.equal(parts.billingMonth, "Dec 2026");

  // Eligible property (automatic enabled, day 1, billed for Nov 2026)
  const eligible = isPropertyDueForFirstOfMonthRun(
    { autoDispatchEnabled: true, autoDispatchDay: 1, cycleMonth: "Nov 2026", autoDispatchMonth: "Nov 2026" },
    parts
  );
  assert.equal(eligible.eligible, true);

  // Manual mode disabled
  const manual = isPropertyDueForFirstOfMonthRun(
    { autoDispatchEnabled: false, autoDispatchDay: 1, cycleMonth: "Nov 2026" },
    parts
  );
  assert.equal(manual.eligible, false);

  // Non-1st schedule day (e.g., 15th)
  const midMonth = isPropertyDueForFirstOfMonthRun(
    { autoDispatchEnabled: true, autoDispatchDay: 15, cycleMonth: "Nov 2026" },
    parts
  );
  assert.equal(midMonth.eligible, false);

  // Already billed for Dec 2026 (normalized check)
  const alreadyBilled = isPropertyDueForFirstOfMonthRun(
    { autoDispatchEnabled: true, autoDispatchDay: 1, cycleMonth: "2026-12", autoDispatchMonth: "Dec 2026" },
    parts
  );
  assert.equal(alreadyBilled.eligible, false);
  assert.equal(alreadyBilled.duplicatePrevented, true);
});

test("2. Billing formula excludes individual electricity, applies common electricity ONLY to residential flats, and offsets advance credits", () => {
  const property = { id: "prop_1", name: "Emerald Heights" };

  // Residential flat with individual electricity (1800 - excluded), common electricity (350 - included),
  // water (200 - included), previous pending (500), zero advance
  const resFlat = {
    id: "flat_101",
    propertyId: "prop_1",
    flatNumber: "101",
    unitCategory: "RESIDENTIAL",
    tenantName: "Aarav Sharma",
    monthlyRent: 12000,
    electricityBillAmount: 1800,
    commonElectricityAmount: 350,
    waterBillAmount: 200,
    pendingAmount: 500,
    advanceAmount: 0,
    nextDueLabel: "Due: 5th",
  };
  assert.equal(effectiveCommonElectricityForFlat(resFlat), 350);

  const resOut = computeMonthlyCycleUpdateForFlat({
    flat: resFlat,
    property,
    userId: "owner_1",
    billingMonth: "Dec 2026",
    monthKey: "2026-12",
    nowMillis: 1796063700000,
  });
  assert.equal(resOut.cycleCharge, 12550); // 12000 + 350 + 200 (1800 excluded!)
  assert.equal(resOut.flatUpdate.pendingAmount, 13050); // 500 + 12550
  assert.equal(resOut.flatUpdate.status, "PENDING");
  assert.equal(resOut.flatUpdate.electricityBillPaid, false);
  assert.equal(resOut.flatUpdate.electricityPaymentDetail, "");
  assert.equal(resOut.billRecord.electricityAmount, 350);
  assert.equal(resOut.billRecord.maintenanceAmount, 200);
  assert.equal(resOut.billRecord.previousBalance, 500);
  assert.equal(resOut.billRecord.totalAmount, 13050);

  // Commercial shop with commonElectricityAmount (400 - MUST BE EXCLUDED!) and advance credit (30000)
  const commShop = {
    id: "shop_g1",
    propertyId: "prop_1",
    flatNumber: "G-1",
    unitCategory: "COMMERCIAL",
    tenantName: "Priya Traders",
    monthlyRent: 25000,
    electricityBillAmount: 4200,
    commonElectricityAmount: 400,
    waterBillAmount: 500,
    pendingAmount: 0,
    advanceAmount: 30000,
    nextDueLabel: "Due: 7th",
  };
  assert.equal(effectiveCommonElectricityForFlat(commShop), 0);

  const commOut = computeMonthlyCycleUpdateForFlat({
    flat: commShop,
    property,
    userId: "owner_1",
    billingMonth: "Dec 2026",
    monthKey: "2026-12",
    nowMillis: 1796063700000,
  });
  assert.equal(commOut.cycleCharge, 25500); // 25000 + 0 + 500 (both individual 4200 & common 400 excluded!)
  assert.equal(commOut.flatUpdate.pendingAmount, 0);
  assert.equal(commOut.flatUpdate.advanceAmount, 4500); // 30000 - 25500
  assert.equal(commOut.flatUpdate.status, "ADVANCE");
  assert.equal(commOut.flatUpdate.dueLabel, "Covered by Advance");
  assert.equal(commOut.billRecord.electricityAmount, 0);
  assert.equal(commOut.billRecord.maintenanceAmount, 500);
  assert.equal(commOut.billRecord.paid, true);
});

test("3. Scheduled 1st-of-month run executes once, enforces transactional idempotency on replays, and writes audit logs", async () => {
  const db = createTransactionalMockFirestore();
  const uid = "owner_alpha";
  const decFirstIst = new Date("2026-11-30T18:35:00Z"); // 2026-12-01 00:05 IST

  await db.collection("users").doc(uid).collection("properties").doc("prop_main").set({
    userId: uid,
    name: "Greenview Residency",
    autoDispatchEnabled: true,
    autoDispatchDay: 1,
    cycleMonth: "Nov 2026",
    autoDispatchMonth: "Nov 2026",
  });

  // Occupied residential flat
  await db.collection("users").doc(uid).collection("flats").doc("flat_201").set({
    userId: uid,
    propertyId: "prop_main",
    flatNumber: "201",
    unitCategory: "RESIDENTIAL",
    tenantName: "Kiran Rao",
    status: "PAID",
    monthlyRent: 14000,
    electricityBillAmount: 1950,
    commonElectricityAmount: 250,
    waterBillAmount: 300,
    pendingAmount: 0,
    advanceAmount: 0,
    nextDueLabel: "Due: 5th",
    electricityBillPaid: true,
    electricityPaymentDetail: "Paid Nov 2026",
  });

  // Vacant flat (must be skipped)
  await db.collection("users").doc(uid).collection("flats").doc("flat_202").set({
    userId: uid,
    propertyId: "prop_main",
    flatNumber: "202",
    unitCategory: "RESIDENTIAL",
    tenantName: "",
    status: "VACANT",
    monthlyRent: 14000,
    commonElectricityAmount: 250,
    waterBillAmount: 300,
    pendingAmount: 0,
    advanceAmount: 0,
  });

  // First scheduled invocation on Dec 1st
  const run1 = await runFirstOfMonthScheduledBilling({
    db,
    now: decFirstIst,
    serverTimestamp: () => "SERVER_TS",
  });
  assert.equal(run1.monthKey, "2026-12");
  assert.equal(run1.processedProperties, 1);
  assert.equal(run1.generatedBillsTotal, 1);
  assert.equal(run1.duplicatePreventedProperties, 0);
  assert.equal(run1.failedProperties, 0);

  const updatedFlat = (
    await db.collection("users").doc(uid).collection("flats").doc("flat_201").get()
  ).data();
  assert.equal(updatedFlat.pendingAmount, 14550); // 14000 + 250 + 300
  assert.equal(updatedFlat.status, "PENDING");
  assert.equal(updatedFlat.electricityBillPaid, false);
  assert.equal(updatedFlat.electricityPaymentDetail, "");

  const billDoc = (
    await db.collection("users").doc(uid).collection("monthlyBills").doc("2026-12_flat_201").get()
  ).data();
  assert.equal(billDoc.totalAmount, 14550);
  assert.equal(billDoc.electricityAmount, 250);
  assert.equal(billDoc.maintenanceAmount, 300);

  const lockDoc = (
    await db.collection("monthlyBillGenerationRuns").doc("2026-12_owner_alpha_prop_main").get()
  ).data();
  assert.equal(lockDoc.status, RUN_STATUS.COMPLETED);
  assert.equal(lockDoc.triggerSource, TRIGGER_SOURCE.CLOUD_SCHEDULER_FIRST_OF_MONTH);

  const auditDoc = (
    await db
      .collection("users")
      .doc(uid)
      .collection("billGenerationRuns")
      .doc("2026-12_prop_main")
      .get()
  ).data();
  assert.equal(auditDoc.status, RUN_STATUS.COMPLETED);
  assert.equal(auditDoc.generatedFlatsCount, 1);
  assert.equal(auditDoc.skippedVacantCount, 1);
  assert.equal(auditDoc.totalBilledAmount, 14550);
  // Ensure audit record contains zero PII
  assert.equal(auditDoc.tenantPhone, undefined);
  assert.equal(auditDoc.tenantName, undefined);

  // Replay on the same 1st-of-month MUST be blocked without double-billing!
  const run2 = await runFirstOfMonthScheduledBilling({
    db,
    now: decFirstIst,
    serverTimestamp: () => "SERVER_TS",
  });
  assert.equal(run2.processedProperties, 0);
  assert.equal(run2.duplicatePreventedProperties, 1);

  const flatAfterReplay = (
    await db.collection("users").doc(uid).collection("flats").doc("flat_201").get()
  ).data();
  assert.equal(flatAfterReplay.pendingAmount, 14550, "Tenants must NEVER be double-billed on replay");
});

test("4. Cross-tenant isolation rejects ownership mismatches and isolates failures per property", async () => {
  const db = createTransactionalMockFirestore();
  const decFirstIst = new Date("2026-11-30T18:35:00Z");

  // Tampered property where path UID != userId field -> MUST be skipped
  await db.collection("users").doc("owner_real").collection("properties").doc("prop_spoofed").set({
    userId: "attacker_uid",
    name: "Spoofed Building",
    autoDispatchEnabled: true,
    autoDispatchDay: 1,
    cycleMonth: "Nov 2026",
  });

  // Valid property for owner_valid
  await db.collection("users").doc("owner_valid").collection("properties").doc("prop_ok").set({
    userId: "owner_valid",
    name: "Oak Towers",
    autoDispatchEnabled: true,
    autoDispatchDay: 1,
    cycleMonth: "Nov 2026",
  });
  await db.collection("users").doc("owner_valid").collection("flats").doc("flat_1").set({
    userId: "owner_valid",
    propertyId: "prop_ok",
    flatNumber: "1",
    unitCategory: "RESIDENTIAL",
    tenantName: "Meera Nair",
    status: "PAID",
    monthlyRent: 10000,
    commonElectricityAmount: 100,
    waterBillAmount: 200,
    pendingAmount: 0,
    advanceAmount: 0,
  });
  // Foreign flat erroneously placed inside owner_valid's collection with mismatched userId
  await db.collection("users").doc("owner_valid").collection("flats").doc("flat_foreign").set({
    userId: "other_owner",
    propertyId: "prop_ok",
    flatNumber: "99",
    unitCategory: "RESIDENTIAL",
    tenantName: "Foreign Tenant",
    status: "PAID",
    monthlyRent: 99999,
    pendingAmount: 0,
  });

  const summary = await runFirstOfMonthScheduledBilling({
    db,
    now: decFirstIst,
    serverTimestamp: () => "SERVER_TS",
  });
  assert.equal(summary.processedProperties, 1);
  assert.equal(summary.skippedProperties, 1);
  assert.equal(summary.generatedBillsTotal, 1);

  const foreignFlat = (
    await db.collection("users").doc("owner_valid").collection("flats").doc("flat_foreign").get()
  ).data();
  assert.equal(foreignFlat.pendingAmount, 0, "Foreign flat with mismatched userId must never be mutated");
});

test("5. Large property (> 220 flats / > 440 write ops) chunks WriteBatches safely below Firestore 500-op limit", async () => {
  const db = createTransactionalMockFirestore();
  const uid = "owner_large";
  const decFirstIst = new Date("2026-11-30T18:35:00Z");

  await db.collection("users").doc(uid).collection("properties").doc("prop_tower").set({
    userId: uid,
    name: "Skyline Mega Tower",
    autoDispatchEnabled: true,
    autoDispatchDay: 1,
    cycleMonth: "Nov 2026",
  });

  // 225 occupied flats => 225 flat updates + 225 bill sets + 1 property update = 451 ops (2 batches!)
  for (let i = 1; i <= 225; i++) {
    await db.collection("users").doc(uid).collection("flats").doc(`flat_${i}`).set({
      userId: uid,
      propertyId: "prop_tower",
      flatNumber: String(i),
      unitCategory: "RESIDENTIAL",
      tenantName: `Tenant ${i}`,
      status: "PAID",
      monthlyRent: 10000,
      commonElectricityAmount: 200,
      waterBillAmount: 100,
      pendingAmount: 0,
      advanceAmount: 0,
    });
  }

  const res = await executeMonthlyCycleGenerationForProperty({
    db,
    userId: uid,
    propertyId: "prop_tower",
    billingMonthInput: "Dec 2026",
    now: decFirstIst,
    serverTimestamp: () => "SERVER_TS",
  });
  assert.equal(res.executed, true);
  assert.equal(res.generatedFlatsCount, 225);

  const stats = db.getStats();
  assert.equal(stats.batchCommitCount, 2);
  assert.ok(stats.maxOpsInSingleBatch <= 400, "Each WriteBatch must stay <= 400 ops");
});

test("6. Authenticated HTTP trigger enforces input validation, security headers, and strict caller UID scoping", async () => {
  // Input validator edge cases
  assert.equal(isSafeDocId("prop_123-ABC"), true);
  assert.equal(isSafeDocId("../other_user"), false);
  assert.equal(isSafeDocId("a/b"), false);
  assert.equal(validateManualBillRequestBody(["not-an-object"]).valid, false);
  assert.equal(validateManualBillRequestBody({ propertyId: "../escape" }).valid, false);
  assert.equal(validateManualBillRequestBody({ billingMonth: "<script>alert(1)</script>" }).valid, false);
  assert.equal(validateManualBillRequestBody({ applyCycleRollover: "yes" }).valid, false);
  assert.equal(
    validateManualBillRequestBody({ propertyId: "prop_1", billingMonth: "Dec 2026" }).valid,
    true
  );

  const db = createTransactionalMockFirestore();
  await db.collection("users").doc("verified_uid").collection("properties").doc("prop_1").set({
    userId: "verified_uid",
    name: "Sunrise Plaza",
    autoDispatchEnabled: true,
    autoDispatchDay: 1,
    cycleMonth: "Nov 2026",
  });
  await db.collection("users").doc("verified_uid").collection("flats").doc("flat_1").set({
    userId: "verified_uid",
    propertyId: "prop_1",
    flatNumber: "101",
    unitCategory: "RESIDENTIAL",
    tenantName: "Rohan Verma",
    status: "PAID",
    monthlyRent: 11000,
    commonElectricityAmount: 200,
    waterBillAmount: 150,
    pendingAmount: 0,
    advanceAmount: 0,
  });

  const handler = createTriggerMonthlyCycleBillsHandler({
    db,
    authenticateRequest: async (req, res) => {
      if (req.headers?.authorization !== "Bearer valid_token") {
        res.status(401).json({ error: "Unauthorized" });
        return null;
      }
      return "verified_uid";
    },
    serverTimestamp: () => "SERVER_TS",
    nowProvider: () => new Date("2026-11-30T18:35:00Z"),
  });

  // Unauthenticated request blocked with 401
  const unauthRes = createMockResponse();
  await handler({ method: "POST", headers: {}, body: { propertyId: "prop_1" } }, unauthRes);
  assert.equal(unauthRes.statusCode, 401);
  assert.equal(unauthRes.headers["Cache-Control"], "no-store");
  assert.equal(unauthRes.headers["X-Content-Type-Options"], "nosniff");

  // Path-traversal propertyId blocked with 400
  const badIdRes = createMockResponse();
  await handler(
    {
      method: "POST",
      headers: { authorization: "Bearer valid_token" },
      body: { propertyId: "../victim_prop" },
    },
    badIdRes
  );
  assert.equal(badIdRes.statusCode, 400);

  // Authenticated request with spoofed body.userId STILL scopes strictly to verified_uid
  const okRes = createMockResponse();
  await handler(
    {
      method: "POST",
      headers: { authorization: "Bearer valid_token" },
      body: {
        userId: "victim_other_uid",
        propertyId: "prop_1",
        billingMonth: "Dec 2026",
      },
    },
    okRes
  );
  assert.equal(okRes.statusCode, 200);
  assert.equal(okRes.body.ok, true);
  assert.equal(okRes.body.generatedFlatsCount, 1);

  // Duplicate HTTP trigger for same month prevented cleanly
  const dupRes = createMockResponse();
  await handler(
    {
      method: "POST",
      headers: { authorization: "Bearer valid_token" },
      body: { propertyId: "prop_1", billingMonth: "Dec 2026" },
    },
    dupRes
  );
  assert.equal(dupRes.statusCode, 200);
  assert.equal(dupRes.body.generatedFlatsCount, 0);
  assert.equal(dupRes.body.duplicatePreventedCount, 1);
});
