import { initializeApp, getApps } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { getStorage } from "firebase-admin/storage";
import { onRequest } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { defineSecret } from "firebase-functions/params";
import {
  DEFAULT_REGION,
  DEFAULT_TIMEZONE,
  FIRESTORE_DATABASE_ID,
  MESSAGE_TYPES,
} from "./config.js";
import {
  generateMonthlyBillsForUser,
  runScheduledBillingForUser,
  sendBulkNotificationsForUser,
  sendWhatsAppNotificationForFlat,
} from "./billingService.js";
import { createWhatsAppWebhookHandler } from "./webhookHandler.js";
import { MetaWhatsAppClient } from "./whatsappClient.js";
import {
  FIRST_OF_MONTH_CRON,
  createTriggerMonthlyCycleBillsHandler,
  runFirstOfMonthScheduledBilling,
  validateManualBillRequestBody,
} from "./monthlyBillScheduler.js";
import {
  RazorpayApiClient,
  createRazorpayWebhookHandler,
  createSubscriptionCheckoutForUser,
  manageSubscriptionAutoPayForUser,
} from "./paymentGatewayService.js";

// Server-side Firebase Secret Manager definitions (NEVER exposed to Android/client)
const WHATSAPP_ACCESS_TOKEN = defineSecret("WHATSAPP_ACCESS_TOKEN");
const WHATSAPP_PHONE_NUMBER_ID = defineSecret("WHATSAPP_PHONE_NUMBER_ID");
const WHATSAPP_APP_SECRET = defineSecret("WHATSAPP_APP_SECRET");
const WHATSAPP_VERIFY_TOKEN = defineSecret("WHATSAPP_VERIFY_TOKEN");
const RAZORPAY_KEY_ID = defineSecret("RAZORPAY_KEY_ID");
const RAZORPAY_KEY_SECRET = defineSecret("RAZORPAY_KEY_SECRET");
const RAZORPAY_WEBHOOK_SECRET = defineSecret("RAZORPAY_WEBHOOK_SECRET");

const app = getApps().length ? getApps()[0] : initializeApp();
const db = getFirestore(app, FIRESTORE_DATABASE_ID);

function getOptionalStorageBucket() {
  try {
    return getStorage(app).bucket();
  } catch (_err) {
    return null;
  }
}

function createWhatsAppClient() {
  return new MetaWhatsAppClient({
    accessToken: WHATSAPP_ACCESS_TOKEN.value(),
    phoneNumberId: WHATSAPP_PHONE_NUMBER_ID.value(),
  });
}

const serverTimestamp = () => FieldValue.serverTimestamp();

/**
 * Verifies the Firebase ID token from `Authorization: Bearer <token>` and returns the UID.
 * Only authenticated property administrators can invoke billing endpoints, and all queries
 * are strictly scoped to `/users/{uid}/...`.
 */
async function authenticateAdminRequest(req, res) {
  if (typeof res.set === "function") {
    res.set("Cache-Control", "no-store");
    res.set("X-Content-Type-Options", "nosniff");
  }
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method Not Allowed. Use POST." });
    return null;
  }
  const authHeader = String(req.headers.authorization || "");
  if (!authHeader.startsWith("Bearer ")) {
    res.status(401).json({ error: "Missing Authorization Bearer Firebase ID token." });
    return null;
  }
  const idToken = authHeader.slice("Bearer ".length).trim();
  if (!idToken || idToken.length > 4096) {
    res.status(401).json({ error: "Invalid Firebase ID token." });
    return null;
  }
  try {
    const decoded = await getAuth(app).verifyIdToken(idToken, true);
    return decoded.uid;
  } catch (_err) {
    res.status(401).json({ error: "Invalid or expired Firebase ID token." });
    return null;
  }
}

const ADMIN_HTTP_OPTIONS = {
  region: DEFAULT_REGION,
  cors: false,
  secrets: [WHATSAPP_ACCESS_TOKEN, WHATSAPP_PHONE_NUMBER_ID],
};

/**
 * 1. Send an individual PDF rental bill to one opted-in tenant.
 */
export const sendIndividualBill = onRequest(ADMIN_HTTP_OPTIONS, async (req, res) => {
  const uid = await authenticateAdminRequest(req, res);
  if (!uid) return;
  try {
    const { flatId, billingMonth } = req.body || {};
    if (!flatId || typeof flatId !== "string") {
      res.status(400).json({ error: "flatId is required." });
      return;
    }
    const result = await sendWhatsAppNotificationForFlat({
      db,
      storageBucket: getOptionalStorageBucket(),
      whatsappClient: createWhatsAppClient(),
      userId: uid,
      flatId,
      messageType: MESSAGE_TYPES.MONTHLY_BILL,
      billingMonthInput: billingMonth || "",
      serverTimestamp,
    });
    res.status(200).json(result);
  } catch (err) {
    res.status(400).json({ error: err?.message || "Failed to send individual bill." });
  }
});

/**
 * 2. Send PDF rental bills to all eligible opted-in tenants (requires explicit adminConfirmed: true).
 */
export const sendBulkEligibleBills = onRequest(ADMIN_HTTP_OPTIONS, async (req, res) => {
  const uid = await authenticateAdminRequest(req, res);
  if (!uid) return;
  try {
    const { propertyId, billingMonth, adminConfirmed } = req.body || {};
    if (adminConfirmed !== true) {
      res.status(400).json({
        error: "Administrator confirmation (adminConfirmed: true) is required before bulk sending.",
      });
      return;
    }
    const result = await sendBulkNotificationsForUser({
      db,
      storageBucket: getOptionalStorageBucket(),
      whatsappClient: createWhatsAppClient(),
      userId: uid,
      propertyId: propertyId || null,
      messageType: MESSAGE_TYPES.MONTHLY_BILL,
      billingMonthInput: billingMonth || "",
      serverTimestamp,
    });
    res.status(200).json(result);
  } catch (err) {
    res.status(400).json({ error: err?.message || "Bulk bill dispatch failed." });
  }
});

/**
 * 3. Send payment reminder to an unpaid opted-in tenant (blocked if already paid).
 */
export const sendPaymentReminder = onRequest(ADMIN_HTTP_OPTIONS, async (req, res) => {
  const uid = await authenticateAdminRequest(req, res);
  if (!uid) return;
  try {
    const { flatId, billingMonth } = req.body || {};
    if (!flatId || typeof flatId !== "string") {
      res.status(400).json({ error: "flatId is required." });
      return;
    }
    const result = await sendWhatsAppNotificationForFlat({
      db,
      storageBucket: getOptionalStorageBucket(),
      whatsappClient: createWhatsAppClient(),
      userId: uid,
      flatId,
      messageType: MESSAGE_TYPES.PAYMENT_REMINDER,
      billingMonthInput: billingMonth || "",
      serverTimestamp,
    });
    res.status(200).json(result);
  } catch (err) {
    res.status(400).json({ error: err?.message || "Failed to send payment reminder." });
  }
});

/**
 * 4. Send overdue payment notification to an unpaid opted-in tenant (blocked if already paid).
 */
export const sendOverdueNotification = onRequest(ADMIN_HTTP_OPTIONS, async (req, res) => {
  const uid = await authenticateAdminRequest(req, res);
  if (!uid) return;
  try {
    const { flatId, billingMonth } = req.body || {};
    if (!flatId || typeof flatId !== "string") {
      res.status(400).json({ error: "flatId is required." });
      return;
    }
    const result = await sendWhatsAppNotificationForFlat({
      db,
      storageBucket: getOptionalStorageBucket(),
      whatsappClient: createWhatsAppClient(),
      userId: uid,
      flatId,
      messageType: MESSAGE_TYPES.OVERDUE_REMINDER,
      billingMonthInput: billingMonth || "",
      serverTimestamp,
    });
    res.status(200).json(result);
  } catch (err) {
    res.status(400).json({ error: err?.message || "Failed to send overdue notification." });
  }
});

/**
 * 5. Send payment confirmation receipt to an opted-in tenant after payment is recorded.
 */
export const sendPaymentConfirmation = onRequest(ADMIN_HTTP_OPTIONS, async (req, res) => {
  const uid = await authenticateAdminRequest(req, res);
  if (!uid) return;
  try {
    const { flatId, billingMonth, amountPaid, paymentMode, receiptNo } = req.body || {};
    if (!flatId || typeof flatId !== "string") {
      res.status(400).json({ error: "flatId is required." });
      return;
    }
    const result = await sendWhatsAppNotificationForFlat({
      db,
      storageBucket: getOptionalStorageBucket(),
      whatsappClient: createWhatsAppClient(),
      userId: uid,
      flatId,
      messageType: MESSAGE_TYPES.PAYMENT_CONFIRMATION,
      billingMonthInput: billingMonth || "",
      paymentDetails: { amountPaid, paymentMode, receiptNo },
      serverTimestamp,
    });
    res.status(200).json(result);
  } catch (err) {
    res.status(400).json({ error: err?.message || "Failed to send payment confirmation." });
  }
});

/**
 * 6. Resend a previously FAILED WhatsApp message (verifies ownership & failed status).
 */
export const resendFailedMessage = onRequest(ADMIN_HTTP_OPTIONS, async (req, res) => {
  const uid = await authenticateAdminRequest(req, res);
  if (!uid) return;
  try {
    const { messageId } = req.body || {};
    if (!messageId || typeof messageId !== "string") {
      res.status(400).json({ error: "messageId is required." });
      return;
    }
    const msgSnap = await db
      .collection("users")
      .doc(uid)
      .collection("whatsappMessages")
      .doc(messageId)
      .get();
    if (!msgSnap.exists) {
      res.status(404).json({ error: "Message log not found." });
      return;
    }
    const msg = msgSnap.data();
    if (msg.userId !== uid) {
      res.status(403).json({ error: "Forbidden." });
      return;
    }
    if (String(msg.status || "").toUpperCase() !== "FAILED") {
      res.status(409).json({ error: `Cannot resend message with status ${msg.status}.` });
      return;
    }
    const result = await sendWhatsAppNotificationForFlat({
      db,
      storageBucket: getOptionalStorageBucket(),
      whatsappClient: createWhatsAppClient(),
      userId: uid,
      flatId: msg.flatId,
      messageType: msg.messageType || MESSAGE_TYPES.MONTHLY_BILL,
      billingMonthInput: msg.billingMonth || "",
      forceResendMessageId: messageId,
      serverTimestamp,
    });
    res.status(200).json(result);
  } catch (err) {
    res.status(400).json({ error: err?.message || "Failed to resend message." });
  }
});

/**
 * 7. Generate monthly bill records now without creating duplicates.
 */
export const generateMonthlyBillsNow = onRequest(
  { region: DEFAULT_REGION, cors: false },
  async (req, res) => {
    const uid = await authenticateAdminRequest(req, res);
    if (!uid) return;
    const validation = validateManualBillRequestBody(req.body);
    if (!validation.valid) {
      res.status(400).json({ error: validation.error });
      return;
    }
    try {
      const result = await generateMonthlyBillsForUser({
        db,
        userId: uid,
        propertyId: validation.propertyId,
        billingMonthInput: validation.billingMonth,
        serverTimestamp,
      });
      res.status(200).json(result);
    } catch (_err) {
      res.status(400).json({ error: "Failed to generate monthly bills." });
    }
  }
);

/**
 * 7b. Secure authenticated on-demand trigger for full monthly cycle bill rollover
 * (updates occupied flat dues/advances + writes deterministic monthlyBills + audit run log)
 * with transactional duplicate-billing prevention scoped strictly to the signed-in owner.
 */
export const triggerMonthlyCycleBills = onRequest(
  {
    region: DEFAULT_REGION,
    cors: false,
    timeoutSeconds: 120,
    memory: "256MiB",
  },
  createTriggerMonthlyCycleBillsHandler({
    db,
    authenticateRequest: authenticateAdminRequest,
    serverTimestamp,
  })
);

/**
 * 8. Official Meta WhatsApp Cloud API Webhook endpoint (GET verification + POST delivery status).
 */
const handleWhatsAppWebhook = createWhatsAppWebhookHandler({
  db,
  getAppSecret: () => WHATSAPP_APP_SECRET.value(),
  getVerifyToken: () => WHATSAPP_VERIFY_TOKEN.value(),
  serverTimestamp,
});

export const whatsappWebhook = onRequest(
  {
    region: DEFAULT_REGION,
    cors: false,
    secrets: [WHATSAPP_APP_SECRET, WHATSAPP_VERIFY_TOKEN],
  },
  handleWhatsAppWebhook
);

/**
 * 9. Automatic Daily Scheduler in Asia/Kolkata (09:00 IST).
 * Checks each user's admin-configured schedule dates (defaults: 1st generate bills,
 * 3rd send PDF bills, 5th payment reminders, 10th overdue reminders).
 */
export const scheduledWhatsAppBillingJob = onSchedule(
  {
    region: DEFAULT_REGION,
    schedule: "0 9 * * *",
    timeZone: DEFAULT_TIMEZONE,
    secrets: [WHATSAPP_ACCESS_TOKEN, WHATSAPP_PHONE_NUMBER_ID],
  },
  async () => {
    const configsSnap = await db.collectionGroup("whatsappAutomationConfig").get();
    const whatsappClient = createWhatsAppClient();
    const storageBucket = getOptionalStorageBucket();

    for (const doc of configsSnap.docs) {
      const data = doc.data() || {};
      const userId = data.userId || doc.ref.parent?.parent?.id;
      if (!userId || !data.automationEnabled) continue;

      try {
        await runScheduledBillingForUser({
          db,
          storageBucket,
          whatsappClient,
          userId,
          serverTimestamp,
        });
      } catch (err) {
        console.error(
          `[scheduledWhatsAppBillingJob] Error for user (code=${String(err?.code || "ERR").slice(0, 40)})`
        );
      }
    }
  }
);

/**
 * 10. Dedicated 1st-of-Month Automated Monthly Cycle Bill Generator (00:05 IST on day 1 of every month).
 *
 * Security & Reliability Guarantees:
 * - Invoked exclusively by Google Cloud Scheduler IAM (not publicly accessible via HTTP).
 * - Requires zero third-party/WhatsApp secrets to execute.
 * - Uses transactional server-only locks (`monthlyBillGenerationRuns/{monthKey}_{userId}_{propertyId}`)
 *   and property cycle checks so retries never double-bill any tenant.
 * - Enforces strict owner-to-property/flat isolation and writes sanitized owner-readable
 *   audit summaries to `users/{userId}/billGenerationRuns/{monthKey}_{propertyId}`.
 */
export const scheduledMonthlyBillGeneration = onSchedule(
  {
    region: DEFAULT_REGION,
    schedule: FIRST_OF_MONTH_CRON,
    timeZone: DEFAULT_TIMEZONE,
    retryCount: 0,
    maxInstances: 1,
    timeoutSeconds: 540,
    memory: "512MiB",
  },
  async () => {
    const summary = await runFirstOfMonthScheduledBilling({
      db,
      serverTimestamp,
    });
    console.info("[scheduledMonthlyBillGeneration] Summary:", JSON.stringify(summary));
  }
);

function createRazorpayClient() {
  return new RazorpayApiClient({
    keyId: RAZORPAY_KEY_ID.value(),
    keySecret: RAZORPAY_KEY_SECRET.value(),
  });
}

const PAYMENT_HTTP_OPTIONS = {
  region: DEFAULT_REGION,
  cors: false,
  secrets: [RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET],
};

/**
 * 11. Create a Razorpay AutoPay Subscription (or one-time prepaid pass) for
 * Monthly (1M), 3 Months (3M), 6 Months (6M), or 1 Year (1Y) plans.
 */
export const createSubscriptionCheckout = onRequest(PAYMENT_HTTP_OPTIONS, async (req, res) => {
  const uid = await authenticateAdminRequest(req, res);
  if (!uid) return;
  try {
    const { planTier, autoPayEnabled = true, paymentMethod = "UPI_AUTOPAY" } = req.body || {};
    const result = await createSubscriptionCheckoutForUser({
      db,
      razorpayClient: createRazorpayClient(),
      userId: uid,
      planTier,
      autoPayEnabled: Boolean(autoPayEnabled),
      paymentMethod,
      serverTimestamp,
    });
    res.status(200).json(result);
  } catch (err) {
    res.status(400).json({ error: err?.message || "Failed to initialize payment gateway checkout." });
  }
});

/**
 * 12. Pause, Resume, Cancel, or Sync an active Razorpay AutoPay Subscription mandate.
 */
export const manageSubscriptionAutoPay = onRequest(PAYMENT_HTTP_OPTIONS, async (req, res) => {
  const uid = await authenticateAdminRequest(req, res);
  if (!uid) return;
  try {
    const { action, cancelAtCycleEnd = false } = req.body || {};
    const result = await manageSubscriptionAutoPayForUser({
      db,
      razorpayClient: createRazorpayClient(),
      userId: uid,
      action,
      cancelAtCycleEnd: Boolean(cancelAtCycleEnd),
      serverTimestamp,
    });
    res.status(200).json(result);
  } catch (err) {
    res.status(400).json({ error: err?.message || "Failed to update AutoPay subscription." });
  }
});

/**
 * 13. Cryptographically verified Razorpay Webhook (X-Razorpay-Signature HMAC-SHA256)
 * updating server-only subscription status & payment receipts in Firestore.
 */
const handleRazorpayWebhook = createRazorpayWebhookHandler({
  db,
  getWebhookSecret: () => RAZORPAY_WEBHOOK_SECRET.value(),
  serverTimestamp,
});

export const razorpayWebhook = onRequest(
  {
    region: DEFAULT_REGION,
    cors: false,
    secrets: [RAZORPAY_WEBHOOK_SECRET],
  },
  handleRazorpayWebhook
);

