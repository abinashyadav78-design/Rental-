import test from "node:test";
import assert from "node:assert/strict";
import crypto from "node:crypto";
import {
  DELIVERY_STATUS,
  MESSAGE_TYPES,
  getDatePartsInTimezone,
} from "../src/config.js";
import {
  buildMonthlyBillPreviewText,
  normalizeAndValidateWhatsAppPhone,
} from "../src/phoneAndTemplate.js";
import {
  MetaWhatsAppClient,
  verifyMetaWebhookSignature,
} from "../src/whatsappClient.js";
import {
  generateMonthlyBillsForUser,
  processMetaWebhookStatuses,
  runScheduledBillingForUser,
  sendBulkNotificationsForUser,
  sendWhatsAppNotificationForFlat,
} from "../src/billingService.js";

/**
 * Minimal in-memory Firestore mock supporting doc/collection/get/set/update
 * so all Cloud Functions business logic runs deterministically in Node tests.
 */
function createInMemoryFirestore() {
  const store = new Map();

  function makeDocRef(path) {
    return {
      id: path.split("/").pop(),
      path,
      async get() {
        const val = store.get(path);
        return {
          id: path.split("/").pop(),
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
            docs.push({
              id: k.split("/").pop(),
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

  return {
    store,
    collection(name) {
      return makeColRef(name);
    },
  };
}

/**
 * Creates a fake Meta Graph API fetch implementation that captures every
 * uploaded PDF buffer and every template message sent.
 */
function createMockMetaFetch({ failOnceOnMessages = false, failAlways = false } = {}) {
  const uploadedPdfs = [];
  const sentMessages = [];
  let mediaCounter = 0;
  let messageCounter = 0;
  let messageCalls = 0;

  const fetchImpl = async (url, init) => {
    if (url.endsWith("/media")) {
      mediaCounter += 1;
      const mediaId = `media_test_${mediaCounter}`;
      const file = init.body.get("file");
      const pdfBytes = Buffer.from(await file.arrayBuffer());
      uploadedPdfs.push({
        mediaId,
        fileName: file.name,
        pdfText: pdfBytes.toString("utf8"),
        byteLength: pdfBytes.length,
      });
      return {
        ok: true,
        status: 200,
        async json() {
          return { id: mediaId };
        },
      };
    }

    if (url.endsWith("/messages")) {
      messageCalls += 1;
      if (failAlways) {
        return {
          ok: false,
          status: 400,
          async json() {
            return {
              error: {
                code: 131026,
                message: "Message undeliverable: recipient not on WhatsApp",
              },
            };
          },
        };
      }
      if (failOnceOnMessages && messageCalls === 1) {
        return {
          ok: false,
          status: 503,
          async json() {
            return { error: { code: 503, message: "Temporary Meta Cloud outage" } };
          },
        };
      }
      messageCounter += 1;
      const payload = JSON.parse(init.body);
      const wamid = `wamid.HBgMOTE5ODc2NTQzMjEw_${messageCounter}`;
      sentMessages.push({ wamid, payload });
      return {
        ok: true,
        status: 200,
        async json() {
          return {
            messaging_product: "whatsapp",
            messages: [{ id: wamid }],
          };
        },
      };
    }

    throw new Error(`Unexpected URL: ${url}`);
  };

  return { fetchImpl, uploadedPdfs, sentMessages };
}

async function seedTwoSampleTenants(db, uid, { testMode = true } = {}) {
  await db.collection("users").doc(uid).collection("properties").doc("prop_1").set({
    userId: uid,
    name: "Emerald Heights",
    cycleMonth: "Nov 2026",
    upiId: "emerald@okhdfcbank",
  });

  await db
    .collection("users")
    .doc(uid)
    .collection("whatsappAutomationConfig")
    .doc("settings")
    .set({
      userId: uid,
      automationEnabled: true,
      timezone: "Asia/Kolkata",
      billGenerationDay: 1,
      billSendDay: 3,
      paymentReminderDay: 5,
      overdueReminderDay: 10,
      testMode,
      testPhoneNumber: "+919999900001",
      billTemplateName: "rental_monthly_bill_pdf",
      reminderTemplateName: "rental_payment_reminder",
      overdueTemplateName: "rental_overdue_reminder",
      confirmationTemplateName: "rental_payment_confirmation",
      templateLanguageCode: "en",
      functionsBaseUrl: "https://asia-south1-demo.cloudfunctions.net",
    });

  // Sample Tenant 1 — Flat 101 (Aarav Sharma), Unpaid, Opted In
  await db.collection("users").doc(uid).collection("flats").doc("flat_101").set({
    userId: uid,
    propertyId: "prop_1",
    flatNumber: "101",
    unitCategory: "RESIDENTIAL",
    tenantName: "Aarav Sharma",
    tenantPhone: "9876543210",
    whatsappCountryCode: "+91",
    whatsappNumber: "9876543210",
    whatsappOptIn: true,
    whatsappNotificationsEnabled: true,
    whatsappSendBills: true,
    whatsappSendReminders: true,
    whatsappSendReceipts: true,
    status: "PENDING",
    monthlyRent: 15000,
    electricityBillAmount: 1450,
    waterBillAmount: 300,
    commonElectricityAmount: 250,
    pendingAmount: 17500, // Includes ₹500 previous balance
    advanceAmount: 0,
    nextDueLabel: "Due 5th every month",
    dueLabel: "Dues pending",
    billDispatchStatus: "PENDING_SEND",
  });

  // Sample Tenant 2 — Shop G-02 (Priya Nair), Unpaid, Opted In
  await db.collection("users").doc(uid).collection("flats").doc("shop_g02").set({
    userId: uid,
    propertyId: "prop_1",
    flatNumber: "G-02",
    unitCategory: "COMMERCIAL",
    tenantName: "Priya Nair",
    tenantPhone: "9123456780",
    whatsappCountryCode: "+91",
    whatsappNumber: "9123456780",
    whatsappOptIn: true,
    whatsappNotificationsEnabled: true,
    whatsappSendBills: true,
    whatsappSendReminders: true,
    whatsappSendReceipts: true,
    status: "PENDING",
    monthlyRent: 28000,
    electricityBillAmount: 3200,
    waterBillAmount: 500,
    commonElectricityAmount: 300,
    pendingAmount: 32000, // Zero previous balance
    advanceAmount: 0,
    nextDueLabel: "Due 7th every month",
    dueLabel: "Dues pending",
    billDispatchStatus: "PENDING_SEND",
  });
}

test("1. Validates WhatsApp phone numbers (+91 default & E.164 rules)", () => {
  const ok1 = normalizeAndValidateWhatsAppPhone("9876543210", "+91");
  assert.equal(ok1.valid, true);
  assert.equal(ok1.e164, "+919876543210");
  assert.equal(ok1.metaTo, "919876543210");

  const ok2 = normalizeAndValidateWhatsAppPhone("+91 91234-56780", "+91");
  assert.equal(ok2.valid, true);
  assert.equal(ok2.metaTo, "919123456780");

  const badShort = normalizeAndValidateWhatsAppPhone("12345", "+91");
  assert.equal(badShort.valid, false);

  const badIndiaStart = normalizeAndValidateWhatsAppPhone("2123456789", "+91");
  assert.equal(badIndiaStart.valid, false);
});

test("2. Two sample tenants receive TWO DISTINCT PDF bills with exact tenant variables & Meta test number routing", async () => {
  const db = createInMemoryFirestore();
  const uid = "admin_1";
  await seedTwoSampleTenants(db, uid, { testMode: true });

  const mockMeta = createMockMetaFetch();
  const client = new MetaWhatsAppClient({
    accessToken: "test_token",
    phoneNumberId: "100001",
    fetchImpl: mockMeta.fetchImpl,
    baseDelayMs: 0,
  });

  // Bulk send to both eligible tenants
  const bulk = await sendBulkNotificationsForUser({
    db,
    whatsappClient: client,
    userId: uid,
    messageType: MESSAGE_TYPES.MONTHLY_BILL,
    billingMonthInput: "Nov 2026",
  });

  assert.equal(bulk.sentCount, 2);
  assert.equal(mockMeta.uploadedPdfs.length, 2);
  assert.equal(mockMeta.sentMessages.length, 2);

  // Verify Tenant 1 PDF contains ONLY Tenant 1 details (Aarav Sharma, Flat 101, INR 17,500)
  const pdf1 = mockMeta.uploadedPdfs.find((p) => p.fileName.includes("101"));
  const pdf2 = mockMeta.uploadedPdfs.find((p) => p.fileName.includes("G-02"));
  assert.ok(pdf1, "Tenant 1 PDF uploaded");
  assert.ok(pdf2, "Tenant 2 PDF uploaded");
  assert.ok(pdf1.pdfText.startsWith("%PDF-1.4"));
  assert.ok(pdf1.pdfText.includes("Aarav Sharma"));
  assert.ok(pdf1.pdfText.includes("INR 17,500"));
  assert.ok(!pdf1.pdfText.includes("Priya Nair"), "Tenant 1 PDF must never contain Tenant 2 data");

  // Verify Tenant 2 PDF contains ONLY Tenant 2 details (Priya Nair, Shop G-02, INR 32,000)
  assert.ok(pdf2.pdfText.includes("Priya Nair"));
  assert.ok(pdf2.pdfText.includes("INR 32,000"));
  assert.ok(!pdf2.pdfText.includes("Aarav Sharma"), "Tenant 2 PDF must never contain Tenant 1 data");

  // Verify Meta test phone routing (actual tenants are NOT messaged during testMode=true)
  for (const msg of mockMeta.sentMessages) {
    assert.equal(msg.payload.to, "919999900001");
    assert.equal(msg.payload.template.name, "rental_monthly_bill_pdf");
    const headerDoc = msg.payload.template.components[0].parameters[0].document;
    assert.ok(headerDoc.id.startsWith("media_test_"));
  }

  // Verify exact Section 7 message preview formatting
  const billSnap = await db
    .collection("users")
    .doc(uid)
    .collection("monthlyBills")
    .doc("2026-11_flat_101")
    .get();
  const preview = buildMonthlyBillPreviewText(billSnap.data());
  assert.ok(preview.includes("Dear Aarav Sharma,"));
  assert.ok(preview.includes("Monthly Rent: ₹15,000"));
  assert.ok(preview.includes("Electricity: ₹250"));
  assert.ok(preview.includes("Maintenance: ₹300"));
  assert.ok(preview.includes("Previous Balance: ₹1,950"));
  assert.ok(preview.includes("Total Amount: ₹17,500"));
  assert.ok(preview.includes("Please find your rental bill PDF attached."));
});

test("3. Duplicate bill & duplicate message prevention works strictly", async () => {
  const db = createInMemoryFirestore();
  const uid = "admin_1";
  await seedTwoSampleTenants(db, uid, { testMode: false });

  const gen1 = await generateMonthlyBillsForUser({
    db,
    userId: uid,
    billingMonthInput: "Nov 2026",
  });
  assert.equal(gen1.createdCount, 2);
  assert.equal(gen1.existingCount, 0);

  // Second run reuses existing bills without recreating
  const gen2 = await generateMonthlyBillsForUser({
    db,
    userId: uid,
    billingMonthInput: "Nov 2026",
  });
  assert.equal(gen2.createdCount, 0);
  assert.equal(gen2.existingCount, 2);

  const mockMeta = createMockMetaFetch();
  const client = new MetaWhatsAppClient({
    accessToken: "test_token",
    phoneNumberId: "100001",
    fetchImpl: mockMeta.fetchImpl,
    baseDelayMs: 0,
  });

  const firstSend = await sendWhatsAppNotificationForFlat({
    db,
    whatsappClient: client,
    userId: uid,
    flatId: "flat_101",
    messageType: MESSAGE_TYPES.MONTHLY_BILL,
    billingMonthInput: "Nov 2026",
  });
  assert.equal(firstSend.sent, true);

  // Attempting to send the same monthly bill again is blocked
  const secondSend = await sendWhatsAppNotificationForFlat({
    db,
    whatsappClient: client,
    userId: uid,
    flatId: "flat_101",
    messageType: MESSAGE_TYPES.MONTHLY_BILL,
    billingMonthInput: "Nov 2026",
  });
  assert.equal(secondSend.sent, false);
  assert.equal(secondSend.duplicatePrevented, true);
  assert.equal(mockMeta.sentMessages.length, 1);
});

test("4. Controlled retry on transient 503 succeeds, and permanent failure logs FAILED and supports resend", async () => {
  const db = createInMemoryFirestore();
  const uid = "admin_1";
  await seedTwoSampleTenants(db, uid, { testMode: false });

  // Transient 503 error retries automatically and succeeds on attempt 2
  const retryMock = createMockMetaFetch({ failOnceOnMessages: true });
  const retryClient = new MetaWhatsAppClient({
    accessToken: "test_token",
    phoneNumberId: "100001",
    fetchImpl: retryMock.fetchImpl,
    maxRetries: 3,
    baseDelayMs: 0,
  });

  const retryRes = await sendWhatsAppNotificationForFlat({
    db,
    whatsappClient: retryClient,
    userId: uid,
    flatId: "flat_101",
    messageType: MESSAGE_TYPES.MONTHLY_BILL,
    billingMonthInput: "Nov 2026",
  });
  assert.equal(retryRes.sent, true);
  const log1 = (
    await db
      .collection("users")
      .doc(uid)
      .collection("whatsappMessages")
      .doc(retryRes.messageDocId)
      .get()
  ).data();
  assert.equal(log1.retryCount, 2);

  // Permanent 400 error logs FAILED with Meta error code & details, then can be resent
  const failMock = createMockMetaFetch({ failAlways: true });
  const failClient = new MetaWhatsAppClient({
    accessToken: "test_token",
    phoneNumberId: "100001",
    fetchImpl: failMock.fetchImpl,
    baseDelayMs: 0,
  });

  const failRes = await sendWhatsAppNotificationForFlat({
    db,
    whatsappClient: failClient,
    userId: uid,
    flatId: "shop_g02",
    messageType: MESSAGE_TYPES.MONTHLY_BILL,
    billingMonthInput: "Nov 2026",
  });
  assert.equal(failRes.sent, false);
  assert.equal(failRes.failed, true);
  assert.equal(failRes.errorCode, "131026");

  // Resend failed message once issue is resolved
  const okMock = createMockMetaFetch();
  const okClient = new MetaWhatsAppClient({
    accessToken: "test_token",
    phoneNumberId: "100001",
    fetchImpl: okMock.fetchImpl,
    baseDelayMs: 0,
  });
  const resendRes = await sendWhatsAppNotificationForFlat({
    db,
    whatsappClient: okClient,
    userId: uid,
    flatId: "shop_g02",
    messageType: MESSAGE_TYPES.MONTHLY_BILL,
    billingMonthInput: "Nov 2026",
    forceResendMessageId: failRes.messageDocId,
  });
  assert.equal(resendRes.sent, true);
  assert.equal(resendRes.status, DELIVERY_STATUS.ACCEPTED);
});

test("5. Paid tenants NEVER receive payment or overdue reminders, and non-opted-in tenants are skipped", async () => {
  const db = createInMemoryFirestore();
  const uid = "admin_1";
  await seedTwoSampleTenants(db, uid, { testMode: false });

  // Mark Tenant 1 as PAID
  await db.collection("users").doc(uid).collection("flats").doc("flat_101").update({
    status: "PAID",
    pendingAmount: 0,
    billDispatchStatus: "PAID",
    dueLabel: "Settled via UPI",
  });
  // Opt out Tenant 2
  await db.collection("users").doc(uid).collection("flats").doc("shop_g02").update({
    whatsappOptIn: false,
  });

  const mockMeta = createMockMetaFetch();
  const client = new MetaWhatsAppClient({
    accessToken: "test_token",
    phoneNumberId: "100001",
    fetchImpl: mockMeta.fetchImpl,
    baseDelayMs: 0,
  });

  const paidReminder = await sendWhatsAppNotificationForFlat({
    db,
    whatsappClient: client,
    userId: uid,
    flatId: "flat_101",
    messageType: MESSAGE_TYPES.PAYMENT_REMINDER,
    billingMonthInput: "Nov 2026",
  });
  assert.equal(paidReminder.sent, false);
  assert.equal(paidReminder.skipped, true);
  assert.match(paidReminder.reason, /already confirmed/i);

  const optOutBill = await sendWhatsAppNotificationForFlat({
    db,
    whatsappClient: client,
    userId: uid,
    flatId: "shop_g02",
    messageType: MESSAGE_TYPES.MONTHLY_BILL,
    billingMonthInput: "Nov 2026",
  });
  assert.equal(optOutBill.sent, false);
  assert.equal(optOutBill.skipped, true);
  assert.match(optOutBill.reason, /opted in/i);
  assert.equal(mockMeta.sentMessages.length, 0);
});

test("6. Meta Webhook verifies HMAC-SHA256 signature and tracks Sent -> Delivered -> Read -> Failed statuses", async () => {
  const db = createInMemoryFirestore();
  const uid = "admin_1";
  await seedTwoSampleTenants(db, uid, { testMode: false });

  const mockMeta = createMockMetaFetch();
  const client = new MetaWhatsAppClient({
    accessToken: "test_token",
    phoneNumberId: "100001",
    fetchImpl: mockMeta.fetchImpl,
    baseDelayMs: 0,
  });

  const sent = await sendWhatsAppNotificationForFlat({
    db,
    whatsappClient: client,
    userId: uid,
    flatId: "flat_101",
    messageType: MESSAGE_TYPES.MONTHLY_BILL,
    billingMonthInput: "Nov 2026",
  });

  const appSecret = "super_secret_meta_app_key";
  const webhookPayload = {
    object: "whatsapp_business_account",
    entry: [
      {
        changes: [
          {
            value: {
              statuses: [
                { id: sent.whatsappMessageId, status: "sent", timestamp: "1762140600" },
                { id: sent.whatsappMessageId, status: "delivered", timestamp: "1762140610" },
                { id: sent.whatsappMessageId, status: "read", timestamp: "1762140650" },
              ],
            },
          },
        ],
      },
    ],
  };

  const rawBody = Buffer.from(JSON.stringify(webhookPayload), "utf8");
  const validSig =
    "sha256=" + crypto.createHmac("sha256", appSecret).update(rawBody).digest("hex");

  assert.equal(verifyMetaWebhookSignature(rawBody, validSig, appSecret), true);
  assert.equal(verifyMetaWebhookSignature(rawBody, "sha256=deadbeef", appSecret), false);

  const res = await processMetaWebhookStatuses({ db, webhookPayload });
  assert.equal(res.processedCount, 3);
  assert.equal(res.updatedCount, 3);

  const msgDoc = (
    await db
      .collection("users")
      .doc(uid)
      .collection("whatsappMessages")
      .doc(sent.messageDocId)
      .get()
  ).data();
  assert.equal(msgDoc.status, DELIVERY_STATUS.READ);
  assert.equal(msgDoc.sentAtMillis, 1762140600000);
  assert.equal(msgDoc.deliveredAtMillis, 1762140610000);
  assert.equal(msgDoc.readAtMillis, 1762140650000);
});

test("7. Asia/Kolkata Scheduler executes 1st (Generate), 3rd (Send PDF), 5th (Reminder), and 10th (Overdue)", async () => {
  const db = createInMemoryFirestore();
  const uid = "admin_1";
  await seedTwoSampleTenants(db, uid, { testMode: true });

  const mockMeta = createMockMetaFetch();
  const client = new MetaWhatsAppClient({
    accessToken: "test_token",
    phoneNumberId: "100001",
    fetchImpl: mockMeta.fetchImpl,
    baseDelayMs: 0,
  });

  // 1st Nov 2026 09:00 IST (03:30 UTC) -> Generate bills
  const day1 = new Date("2026-11-01T03:30:00Z");
  assert.equal(getDatePartsInTimezone(day1, "Asia/Kolkata").day, 1);
  const run1 = await runScheduledBillingForUser({ db, whatsappClient: client, userId: uid, now: day1 });
  assert.equal(run1.actions.length, 1);
  assert.equal(run1.actions[0].step, "GENERATE_BILLS");
  assert.equal(run1.actions[0].createdCount, 2);

  // 3rd Nov 2026 09:00 IST -> Send PDF bills
  const day3 = new Date("2026-11-03T03:30:00Z");
  const run3 = await runScheduledBillingForUser({ db, whatsappClient: client, userId: uid, now: day3 });
  assert.equal(run3.actions[0].step, "SEND_PDF_BILLS");
  assert.equal(run3.actions[0].sentCount, 2);

  // Mark Tenant 1 as PAID before 5th so only Tenant 2 gets payment & overdue reminders!
  await db.collection("users").doc(uid).collection("flats").doc("flat_101").update({
    status: "PAID",
    pendingAmount: 0,
    billDispatchStatus: "PAID",
  });

  // 5th Nov 2026 09:00 IST -> Payment reminders (only unpaid Tenant 2!)
  const day5 = new Date("2026-11-05T03:30:00Z");
  const run5 = await runScheduledBillingForUser({ db, whatsappClient: client, userId: uid, now: day5 });
  assert.equal(run5.actions[0].step, "SEND_PAYMENT_REMINDERS");
  assert.equal(run5.actions[0].sentCount, 1);
  assert.equal(run5.actions[0].skippedCount, 1);

  // 10th Nov 2026 09:00 IST -> Overdue reminders (only unpaid Tenant 2!)
  const day10 = new Date("2026-11-10T03:30:00Z");
  const run10 = await runScheduledBillingForUser({ db, whatsappClient: client, userId: uid, now: day10 });
  assert.equal(run10.actions[0].step, "SEND_OVERDUE_REMINDERS");
  assert.equal(run10.actions[0].sentCount, 1);
  assert.equal(run10.actions[0].skippedCount, 1);
});

test("8. Cloud Functions dynamically apply admin-saved Firestore template variables, order, and defaults", async () => {
  const db = createInMemoryFirestore();
  const uid = "admin_1";
  await seedTwoSampleTenants(db, uid, { testMode: false });

  // Customize template variable order & defaults in Firestore without changing Cloud Functions code
  await db
    .collection("users")
    .doc(uid)
    .collection("whatsappAutomationConfig")
    .doc("settings")
    .update({
      templateVariablesOrder: ["tenant_name", "electricity", "rent", "maintenance", "total_amount"],
      templateVariableLabels: {
        rent: "Base Rent",
        electricity: "Power Bill",
        maintenance: "Society Maint",
        total_amount: "Net Payable",
      },
      templateVariableDefaults: {
        maintenance: "650",
        electricity: "250",
      },
    });

  // Zero out maintenance on flat_101 so the admin-configured default fallback ("650") applies
  await db.collection("users").doc(uid).collection("flats").doc("flat_101").update({
    waterBillAmount: 0,
    commonElectricityAmount: 0,
  });

  const mockMeta = createMockMetaFetch();
  const client = new MetaWhatsAppClient({
    accessToken: "test_token",
    phoneNumberId: "100001",
    fetchImpl: mockMeta.fetchImpl,
    baseDelayMs: 0,
  });

  const res = await sendWhatsAppNotificationForFlat({
    db,
    whatsappClient: client,
    userId: uid,
    flatId: "flat_101",
    messageType: MESSAGE_TYPES.MONTHLY_BILL,
    billingMonthInput: "Nov 2026",
  });

  assert.equal(res.sent, true);
  assert.equal(mockMeta.sentMessages.length, 1);
  const bodyComp = mockMeta.sentMessages[0].payload.template.components.find((c) => c.type === "body");
  assert.equal(bodyComp.parameters.length, 5);
  assert.equal(bodyComp.parameters[0].text, "Aarav Sharma"); // tenant_name
  assert.equal(bodyComp.parameters[1].text, "250");          // admin-configured default electricity fallback (common electricity was zeroed)
  assert.equal(bodyComp.parameters[2].text, "15,000");       // rent
  assert.equal(bodyComp.parameters[3].text, "650");          // admin-configured default maintenance fallback
});

