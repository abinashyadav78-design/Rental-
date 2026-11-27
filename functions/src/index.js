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
  processMetaWebhookStatuses,
  runScheduledBillingForUser,
  sendBulkNotificationsForUser,
  sendWhatsAppNotificationForFlat,
} from "./billingService.js";
import {
  MetaWhatsAppClient,
  safeEqualStrings,
  verifyMetaWebhookSignature,
} from "./whatsappClient.js";

// Server-side Firebase Secret Manager definitions (NEVER exposed to Android/client)
const WHATSAPP_ACCESS_TOKEN = defineSecret("WHATSAPP_ACCESS_TOKEN");
const WHATSAPP_PHONE_NUMBER_ID = defineSecret("WHATSAPP_PHONE_NUMBER_ID");
const WHATSAPP_APP_SECRET = defineSecret("WHATSAPP_APP_SECRET");
const WHATSAPP_VERIFY_TOKEN = defineSecret("WHATSAPP_VERIFY_TOKEN");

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
  if (!idToken) {
    res.status(401).json({ error: "Empty Firebase ID token." });
    return null;
  }
  try {
    const decoded = await getAuth(app).verifyIdToken(idToken);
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
    try {
      const { propertyId, billingMonth } = req.body || {};
      const result = await generateMonthlyBillsForUser({
        db,
        userId: uid,
        propertyId: propertyId || null,
        billingMonthInput: billingMonth || "",
        serverTimestamp,
      });
      res.status(200).json(result);
    } catch (err) {
      res.status(400).json({ error: err?.message || "Failed to generate monthly bills." });
    }
  }
);

/**
 * 8. Official Meta WhatsApp Cloud API Webhook endpoint (GET verification + POST delivery status).
 */
export const whatsappWebhook = onRequest(
  {
    region: DEFAULT_REGION,
    cors: false,
    secrets: [WHATSAPP_APP_SECRET, WHATSAPP_VERIFY_TOKEN],
  },
  async (req, res) => {
    if (req.method === "GET") {
      const mode = String(req.query["hub.mode"] || "");
      const token = String(req.query["hub.verify_token"] || "");
      const challenge = String(req.query["hub.challenge"] || "");
      if (mode === "subscribe" && safeEqualStrings(token, WHATSAPP_VERIFY_TOKEN.value())) {
        res.status(200).send(challenge);
        return;
      }
      res.status(403).send("Forbidden");
      return;
    }

    if (req.method === "POST") {
      const signature = req.headers["x-hub-signature-256"];
      const rawBody = req.rawBody || Buffer.from(JSON.stringify(req.body || {}), "utf8");
      if (!verifyMetaWebhookSignature(rawBody, signature, WHATSAPP_APP_SECRET.value())) {
        res.status(401).json({ error: "Invalid X-Hub-Signature-256 signature." });
        return;
      }
      try {
        const result = await processMetaWebhookStatuses({
          db,
          webhookPayload: req.body,
          serverTimestamp,
        });
        res.status(200).json({ ok: true, ...result });
      } catch (err) {
        res.status(500).json({ error: err?.message || "Webhook processing failed." });
      }
      return;
    }

    res.status(405).send("Method Not Allowed");
  }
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
        console.error(`[scheduledWhatsAppBillingJob] Error for user ${userId}:`, err?.message);
      }
    }
  }
);
