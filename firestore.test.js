const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_landlord_1";
const BOB_UID = "bob_landlord_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPropertyPayload(uid, now) {
  return {
    userId: uid,
    name: "RK Apartment, Delhi",
    subTitle: "RK Apartment, Rohini",
    address: "Sector 13, North Delhi",
    cycleMonth: "May 2024",
    monthlyBudget: 35000,
    rentTarget: 240000,
    autoDispatchEnabled: true,
    slabAlertEnabled: true,
    unitAlertThreshold: 250,
    whatsappApiActive: true,
    smsGatewayActive: true,
    tsspdclSyncActive: true,
    lastSyncLabel: "Today 08:30 AM",
    createdAt: now,
    updatedAt: now,
  };
}

function validFlatPayload(uid, now) {
  return {
    userId: uid,
    propertyId: "prop_rk_1",
    flatNumber: "1(1)",
    unitSubtitle: "1BHK • Cycle 1st",
    tenantName: "Rahul Kumar",
    tenantPhone: "+91 91234 56789",
    status: "PENDING",
    monthlyRent: 9500,
    advanceAmount: 0,
    pendingAmount: 2232,
    depositHeld: 15000,
    dueLabel: "Overdue 4d",
    nextDueLabel: "Water & Dues",
    uscNumber: "104829104",
    eroName: "Hyderabad Central ERO-02",
    prevMeterReading: 4120,
    currMeterReading: 4262,
    unitsConsumed: 142,
    electricityBillAmount: 1136,
    waterBillAmount: 200,
    billDispatchStatus: "UNOPENED",
    billStatusDetail: "Fetched today 08:30 AM",
    idVerified: true,
    autoDebit: false,
    avatarKey: "rahul",
    createdAt: now,
    updatedAt: now,
  };
}

function validExpensePayload(uid, now) {
  return {
    userId: uid,
    propertyId: "prop_rk_1",
    title: "BESCOM Electricity Bill",
    vendorName: "Common Areas & Lift",
    tagLabel: "RR# N234901",
    category: "UTILITIES",
    amount: 5620,
    dateLabel: "28 May 2024",
    sortOrderMillis: 1716854400000,
    paymentMode: "UPI (HDFC)",
    statusBadge: "Auto-Debited",
    attachmentName: "",
    receiptVerified: true,
    createdAt: now,
    updatedAt: now,
  };
}

function validCashFlowPayload(uid, now) {
  return {
    userId: uid,
    propertyId: "prop_rk_1",
    title: "Meera Sen (Flat 202)",
    categoryBadge: "UPI • Settle",
    timeLabel: "Today, 11:42 AM",
    amount: 22000,
    inflow: true,
    proofLabel: "Receipt #8901",
    sortOrderMillis: 1716896520000,
    createdAt: now,
    updatedAt: now,
  };
}

function validMaintenancePayload(uid, now) {
  return {
    userId: uid,
    propertyId: "prop_rk_1",
    flatId: "flat_101",
    unitLabel: "Flat 101",
    title: "Kitchen sink pipe leak",
    description: "Water dripping under the P-trap after evening usage.",
    category: "PLUMBING",
    priority: "HIGH",
    status: "OPEN",
    assignedVendor: "Ramesh Plumber",
    estimatedCost: 1200,
    resolutionNotes: "",
    reportedDateLabel: "28 May 2024",
    resolvedDateLabel: "",
    sortOrderMillis: 1716896600000,
    createdAt: now,
    updatedAt: now,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("properties").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_1")
      .set(validFlatPayload(ALICE_UID, past))
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_1")
      .set(validExpensePayload(ALICE_UID, past))
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("maintenanceRequests")
      .doc("maint_1")
      .set(validMaintenancePayload(ALICE_UID, past))
  );
});

test("Owner can create, list, partially update, and delete valid documents", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Create property
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("properties")
      .doc("prop_rk_1")
      .set(validPropertyPayload(ALICE_UID, past))
  );

  // Create flat
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_101")
      .set(validFlatPayload(ALICE_UID, past))
  );

  // Create expense
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_1")
      .set(validExpensePayload(ALICE_UID, past))
  );

  // Create cashflow
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("cashflows")
      .doc("cf_1")
      .set(validCashFlowPayload(ALICE_UID, past))
  );

  // List queries succeed across all core ledger subcollections (unfiltered + filtered)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("properties").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("flats").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cashflows").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .where("propertyId", "==", "prop_rk_1")
      .get()
  );

  // Partial update on flat (collect payment)
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_101")
      .update({
        status: "PAID",
        pendingAmount: 0,
        billDispatchStatus: "PAID",
        billStatusDetail: "Settled via UPI",
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Partial update on property toggles, upiId, electricity board & common current bill config
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("properties")
      .doc("prop_rk_1")
      .update({
        autoDispatchEnabled: false,
        upiId: "rkapt@okicici",
        commonCurrentBillTotal: 1500,
        commonCurrentBillSplitEqual: true,
        commonCurrentBillTargetScope: "RESIDENTIAL",
        electricityState: "Karnataka",
        electricityBoardId: "BESCOM",
        commonMeterConsumerNo: "1234567890",
        updatedAt: new Date(Date.now() - 1000),
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("properties")
      .doc("prop_rk_1")
      .update({
        commonCurrentBillTargetScope: "COMMERCIAL",
        updatedAt: new Date(Date.now() - 975),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("properties")
      .doc("prop_rk_1")
      .update({
        commonCurrentBillTargetScope: "PARKING_ONLY",
        updatedAt: new Date(Date.now() - 960),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("properties")
      .doc("prop_rk_1")
      .update({
        electricityBoardId: "X".repeat(45),
        updatedAt: new Date(Date.now() - 950),
      })
  );

  // Partial update on flat for commonElectricityAmount and invalid negative rejection
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_101")
      .update({
        commonElectricityAmount: 500,
        pendingAmount: 500,
        status: "PENDING",
        billStatusDetail: "Common current ₹500 added to bill",
        updatedAt: new Date(Date.now() - 800),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_101")
      .update({
        commonElectricityAmount: -100,
        updatedAt: new Date(Date.now() - 700),
      })
  );

  // Create COMMERCIAL shop unit & update unitCategory, reject invalid category enum
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("shop_g1")
      .set({
        ...validFlatPayload(ALICE_UID, past),
        flatNumber: "S-01",
        unitSubtitle: "Ground Floor Medical Shop",
        unitCategory: "COMMERCIAL",
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("shop_g1")
      .update({
        unitCategory: "RESIDENTIAL",
        updatedAt: new Date(Date.now() - 600),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("shop_g1")
      .update({
        unitCategory: "WAREHOUSE",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Update Aadhaar KYC, auto-allocated Rental Agreement name, Tenant UPI ID, and Payment Sender Name
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("shop_g1")
      .update({
        aadhaarNumber: "2345 6789 0123",
        aadhaarDocName: "Aadhaar_S01_Rahul_Kumar.jpg",
        rentalAgreementName: "Rental_Agreement_Shop_S01_Rahul_Kumar.pdf",
        tenantUpiId: "rahul.kumar@okhdfcbank",
        paymentSenderName: "RAHUL KUMAR SHARMA, Sunita Sharma",
        updatedAt: new Date(Date.now() - 450),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("shop_g1")
      .update({
        paymentSenderName: "S".repeat(105),
        updatedAt: new Date(Date.now() - 425),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("shop_g1")
      .update({
        tenantUpiId: "u".repeat(85) + "@okaxis",
        updatedAt: new Date(Date.now() - 400),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("shop_g1")
      .update({
        aadhaarNumber: "1".repeat(25),
        updatedAt: new Date(Date.now() - 350),
      })
  );

  // Create and list pastTenants archive record
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pastTenants")
      .doc("pt_1")
      .set({
        userId: ALICE_UID,
        propertyId: "prop_rk_1",
        flatId: "flat_101",
        flatNumber: "2(1)",
        tenantName: "Arjun Verma",
        tenantPhone: "+91 98111 22334",
        monthlyRent: 8500,
        depositHeld: 17000,
        pendingDeducted: 500,
        netRefund: 16500,
        vacatedDateLabel: "15 Apr 2024",
        nocIssued: true,
        sortOrderMillis: 1713139200000,
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("pastTenants").get()
  );

  // Delete expense
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_1")
      .delete()
  );

  // Create, list, update status to IN_PROGRESS & RESOLVED, and delete maintenanceRequests
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("maintenanceRequests")
      .doc("maint_1")
      .set(validMaintenancePayload(ALICE_UID, past))
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("maintenanceRequests")
      .get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("maintenanceRequests")
      .doc("maint_1")
      .update({
        status: "IN_PROGRESS",
        assignedVendor: "Suresh Plumbing Works",
        updatedAt: new Date(Date.now() - 1000),
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("maintenanceRequests")
      .doc("maint_1")
      .update({
        status: "RESOLVED",
        estimatedCost: 1450,
        resolutionNotes: "Replaced P-trap gasket and tested pressure.",
        resolvedDateLabel: "29 May 2024",
        updatedAt: new Date(Date.now() - 500),
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("maintenanceRequests")
      .doc("maint_1")
      .delete()
  );
});

test("Cross-user access is strictly denied", async () => {
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("flats")
      .doc("bob_flat")
      .set(validFlatPayload(BOB_UID, past));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("flats").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("flats")
      .doc("bob_flat")
      .update({ pendingAmount: 0, updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Rejects shadow fields, @DocumentId 'id' injection, immutable field edits, and bad enums/timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Reject 'id' field inside document payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_bad_id")
      .set({
        id: "flat_bad_id",
        ...validFlatPayload(ALICE_UID, past),
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_future")
      .set(validExpensePayload(ALICE_UID, new Date(Date.now() + 60000)))
  );

  // Reject invalid category enum
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("exp_bad_cat")
      .set({
        ...validExpensePayload(ALICE_UID, past),
        category: "HACKED",
      })
  );

  // Create valid flat then reject createdAt mutation & ghost field
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_2")
      .set(validFlatPayload(ALICE_UID, past))
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_2")
      .update({
        createdAt: new Date(Date.now() - 1000),
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_2")
      .update({
        ghostField: true,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject invalid maintenance category/status, future timestamp, and propertyId edit
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("maintenanceRequests")
      .doc("maint_bad_cat")
      .set({
        ...validMaintenancePayload(ALICE_UID, past),
        category: "ROOFING",
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("maintenanceRequests")
      .doc("maint_bad_status")
      .set({
        ...validMaintenancePayload(ALICE_UID, past),
        status: "CLOSED_BY_HACK",
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("maintenanceRequests")
      .doc("maint_valid_2")
      .set(validMaintenancePayload(ALICE_UID, past))
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("maintenanceRequests")
      .doc("maint_valid_2")
      .update({
        propertyId: "other_prop",
        updatedAt: new Date(Date.now() - 500),
      })
  );
});

test("Tenant WhatsApp settings, whatsappAutomationConfig, monthlyBills, and server-only whatsappMessages rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  // Create flat with WhatsApp settings
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_wa_1")
      .set({
        ...validFlatPayload(ALICE_UID, past),
        whatsappCountryCode: "+91",
        whatsappNumber: "9876543210",
        whatsappOptIn: true,
        whatsappNotificationsEnabled: true,
        whatsappSendBills: true,
        whatsappSendReminders: true,
        whatsappSendReceipts: true,
      })
  );

  // Update WhatsApp opt-in settings
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_wa_1")
      .update({
        whatsappOptIn: false,
        whatsappNotificationsEnabled: false,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Reject oversized WhatsApp country code
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("flats")
      .doc("flat_wa_1")
      .update({
        whatsappCountryCode: "+91999999999",
        updatedAt: new Date(Date.now() - 900),
      })
  );

  // Create and update whatsappAutomationConfig
  const validConfig = {
    userId: ALICE_UID,
    automationEnabled: true,
    timezone: "Asia/Kolkata",
    billGenerationDay: 1,
    billSendDay: 3,
    paymentReminderDay: 5,
    overdueReminderDay: 10,
    testMode: true,
    testPhoneNumber: "+919876543210",
    billTemplateName: "rental_monthly_bill_pdf",
    reminderTemplateName: "rental_payment_reminder",
    overdueTemplateName: "rental_overdue_reminder",
    confirmationTemplateName: "rental_payment_confirmation",
    templateLanguageCode: "en",
    functionsBaseUrl: "https://asia-south1-gen-lang-client-0948872089.cloudfunctions.net",
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("whatsappAutomationConfig")
      .doc("settings")
      .set(validConfig)
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("whatsappAutomationConfig")
      .doc("settings")
      .update({
        billSendDay: 4,
        testMode: false,
        updatedAt: new Date(Date.now() - 800),
      })
  );
  // Reject invalid schedule day > 28
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("whatsappAutomationConfig")
      .doc("settings")
      .update({
        billSendDay: 31,
        updatedAt: new Date(Date.now() - 700),
      })
  );
  // Cross-user read denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("whatsappAutomationConfig")
      .doc("settings")
      .get()
  );

  // Create monthlyBill record
  const validBill = {
    userId: ALICE_UID,
    propertyId: "prop_rk_1",
    propertyName: "RK Apartment",
    flatId: "flat_wa_1",
    flatNumber: "101",
    tenantName: "Rahul Kumar",
    billingMonth: "Nov 2026",
    monthKey: "2026-11",
    monthlyRent: 9500,
    electricityAmount: 1136,
    maintenanceAmount: 200,
    previousBalance: 0,
    totalAmount: 10836,
    dueDateLabel: "05 Nov 2026",
    paid: false,
    pdfFileName: "RentBill_2026-11_Flat_101.pdf",
    storagePath: `users/${ALICE_UID}/bills/2026-11/flat_wa_1.pdf`,
    generatedAtMillis: Date.now() - 2000,
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("monthlyBills")
      .doc("2026-11_flat_wa_1")
      .set(validBill)
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("monthlyBills")
      .doc("2026-11_flat_wa_1")
      .update({
        paid: true,
        updatedAt: new Date(Date.now() - 600),
      })
  );

  // Client CANNOT forge whatsappMessages directly (server-only via Admin SDK)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("whatsappMessages")
      .doc("msg_forged")
      .set({
        userId: ALICE_UID,
        status: "DELIVERED",
        createdAt: past,
        updatedAt: past,
      })
  );
  // Owner CAN list/read whatsappMessages written by Cloud Functions
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("whatsappMessages").get()
  );
  // Cross-user read denied on whatsappMessages
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("whatsappMessages").get()
  );
  // Server-only webhook index strictly denied to clients
  await assertFails(
    aliceDb.collection("whatsappMessageIndex").doc("wamid_123").get()
  );
});

test("UserAccountProfile (/users/{userId}): Day-1 create, repeat login update, immutability, isolation, and delete denial", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const dayOne = new Date(Date.now() - 86400000);
  const dayOneMillis = dayOne.getTime();
  const secondLogin = new Date(Date.now() - 1000);
  const secondLoginMillis = secondLogin.getTime();

  const validProfile = {
    userId: ALICE_UID,
    email: "alice@example.com",
    displayName: "Alice Owner",
    photoUrl: "",
    registeredAtMillis: dayOneMillis,
    lastLoginAtMillis: dayOneMillis,
    loginCount: 1,
    registeredAt: dayOne,
    lastLoginAt: dayOne,
    createdAt: dayOne,
    updatedAt: dayOne,
  };

  // Unauthenticated read/write denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile));

  // Listing /users collection strictly denied
  await assertFails(aliceDb.collection("users").get());

  // Cross-user create denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).set(validProfile));

  // Owner Day-1 create succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validProfile));

  // Owner get succeeds; cross-user get denied
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Repeat login update succeeds while preserving Day-1 registration fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      email: "alice@example.com",
      displayName: "Alice Owner Updated",
      photoUrl: "https://example.com/photo.jpg",
      lastLoginAtMillis: secondLoginMillis,
      loginCount: 2,
      lastLoginAt: secondLogin,
      updatedAt: secondLogin,
    })
  );

  // Reject tampering with immutable Day-1 registeredAtMillis
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      registeredAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampering with immutable Day-1 registeredAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      registeredAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject tampering with immutable createdAt
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject decreasing loginCount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      loginCount: 1,
      lastLoginAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Client delete is strictly prohibited so Day-1 registration record is never wiped
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("FlatUnit DISCOM electricity bill & payment-done SMS status fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const flatRef = aliceDb.collection("users").doc(ALICE_UID).collection("flats").doc("flat_discom_1");
  await assertSucceeds(
    flatRef.set({
      userId: ALICE_UID,
      propertyId: "prop_rk_1",
      flatNumber: "101",
      unitSubtitle: "2BHK",
      tenantName: "Suresh Rao",
      tenantPhone: "+919876543210",
      status: "PENDING",
      monthlyRent: 12000,
      advanceAmount: 0,
      pendingAmount: 12000,
      depositHeld: 24000,
      dueLabel: "Due 5th",
      nextDueLabel: "Due 5th",
      uscNumber: "104528391",
      eroName: "TGSPDCL • Telangana",
      prevMeterReading: 4100,
      currMeterReading: 4100,
      unitsConsumed: 0,
      electricityBillAmount: 0,
      waterBillAmount: 200,
      electricityBillPaid: false,
      electricityBillDueDate: "",
      electricityPaymentDetail: "",
      electricityLastUpdatedMillis: 0,
      billDispatchStatus: "PENDING_SEND",
      billStatusDetail: "",
      idVerified: true,
      autoDebit: false,
      avatarKey: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Sync TGSPDCL bill generated SMS
  await assertSucceeds(
    flatRef.update({
      electricityBillAmount: 1420,
      electricityBillPaid: false,
      electricityBillDueDate: "15-12-2026",
      electricityPaymentDetail: "Bill ₹1,420 • TGSPDCL • Due 15-12-2026",
      electricityLastUpdatedMillis: Date.now() - 2000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Sync TGSPDCL payment done SMS
  await assertSucceeds(
    flatRef.update({
      electricityBillPaid: true,
      electricityPaymentDetail: "Paid ₹1,420 • TGSPDCL • Ref TXN99812",
      electricityLastUpdatedMillis: Date.now() - 500,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Reject oversized electricityPaymentDetail (>140 chars)
  await assertFails(
    flatRef.update({
      electricityPaymentDetail: "X".repeat(150),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject cross-user update
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("flats").doc("flat_discom_1").update({
      electricityBillPaid: false,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("FlatUnit scheduled next-month rent increase fields validation and access control", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const flatRef = aliceDb.collection("users").doc(ALICE_UID).collection("flats").doc("flat_rent_inc_1");
  await assertSucceeds(
    flatRef.set({
      ...validFlatPayload(ALICE_UID, past),
      nextMonthRentIncrease: 1000,
      rentIncreaseEffectiveMonth: "Jan 2027",
    })
  );

  // Owner updates scheduled rent increase and later applies it to monthlyRent
  await assertSucceeds(
    flatRef.update({
      nextMonthRentIncrease: 1500,
      rentIncreaseEffectiveMonth: "Feb 2027",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    flatRef.update({
      monthlyRent: 11000,
      nextMonthRentIncrease: 0,
      rentIncreaseEffectiveMonth: "",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject negative rent increase
  await assertFails(
    flatRef.update({
      nextMonthRentIncrease: -500,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Reject oversized rent increase (> 10,000,000)
  await assertFails(
    flatRef.update({
      nextMonthRentIncrease: 20000000,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Reject oversized effective month string (> 30 chars)
  await assertFails(
    flatRef.update({
      rentIncreaseEffectiveMonth: "X".repeat(35),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject cross-user update
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("flats").doc("flat_rent_inc_1").update({
      nextMonthRentIncrease: 500,
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

test("PaymentGatewayConfig, server-only subscriptions, subscriptionPayments, and razorpaySubscriptionIndex rules", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  const validGatewayConfig = {
    userId: ALICE_UID,
    provider: "RAZORPAY",
    mode: "TEST",
    currency: "INR",
    autoPayDefaultEnabled: true,
    preferredAutoPayMethod: "UPI_AUTOPAY",
    functionsBaseUrl: "https://asia-south1-gen-lang-client-0948872089.cloudfunctions.net",
    monthlyPlanId: "plan_monthly_01",
    quarterlyPlanId: "plan_quarterly_03",
    halfYearlyPlanId: "plan_halfyearly_06",
    yearlyPlanId: "plan_yearly_12",
    monthlyPriceInr: 199,
    quarterlyPriceInr: 549,
    halfYearlyPriceInr: 999,
    yearlyPriceInr: 1799,
    createdAt: past,
    updatedAt: past,
  };

  const cfgRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("paymentGatewayConfig")
    .doc("settings");

  // Unauthenticated access denied
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("paymentGatewayConfig")
      .doc("settings")
      .set(validGatewayConfig)
  );

  // Owner create & update succeed
  await assertSucceeds(cfgRef.set(validGatewayConfig));
  await assertSucceeds(
    cfgRef.update({
      mode: "LIVE",
      preferredAutoPayMethod: "CARD_EMANDATE",
      yearlyPriceInr: 1699,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject plaintext HTTP functionsBaseUrl
  await assertFails(
    cfgRef.update({
      functionsBaseUrl: "http://insecure.example.com",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Reject invalid AutoPay rail enum & zero price
  await assertFails(
    cfgRef.update({
      preferredAutoPayMethod: "CRYPTO_AUTO",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertFails(
    cfgRef.update({
      monthlyPriceInr: 0,
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Cross-user read/write denied on paymentGatewayConfig
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("paymentGatewayConfig")
      .doc("settings")
      .get()
  );

  // Client CANNOT forge active subscription or payment receipt (server-only via Admin SDK)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("subscriptions")
      .doc("active")
      .set({
        userId: ALICE_UID,
        provider: "RAZORPAY",
        planTier: "YEARLY",
        status: "ACTIVE",
        autoPayEnabled: true,
        createdAt: past,
        updatedAt: past,
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("subscriptionPayments")
      .doc("pay_forged_1")
      .set({
        userId: ALICE_UID,
        gatewayPaymentId: "pay_forged_1",
        amountInr: 1799,
        status: "CAPTURED",
        createdAt: past,
      })
  );

  // Owner CAN read own subscriptions & receipts; cross-user read denied
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptionPayments").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("subscriptions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("subscriptionPayments").get()
  );

  // Server-only razorpaySubscriptionIndex denied to all clients
  await assertFails(
    aliceDb.collection("razorpaySubscriptionIndex").doc("sub_123").get()
  );
});

test("Property propertyUnitType supports RESIDENTIAL_ONLY, COMMERCIAL_ONLY, BOTH and rejects invalid values", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);
  const propRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("properties")
    .doc("prop_unit_type_1");

  await assertSucceeds(
    propRef.set({
      ...validPropertyPayload(ALICE_UID, past),
      propertyUnitType: "RESIDENTIAL_ONLY",
    })
  );

  await assertSucceeds(
    propRef.update({
      propertyUnitType: "COMMERCIAL_ONLY",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(
    propRef.update({
      propertyUnitType: "BOTH",
      updatedAt: new Date(Date.now() - 800),
    })
  );

  await assertFails(
    propRef.update({
      propertyUnitType: "MIXED_INVALID",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});




