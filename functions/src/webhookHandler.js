import { DELIVERY_STATUS } from "./config.js";
import { isFlatPaid } from "./phoneAndTemplate.js";
import { safeEqualStrings, verifyMetaWebhookSignature } from "./whatsappClient.js";

const STATUS_RANK = Object.freeze({
  [DELIVERY_STATUS.PENDING]: 0,
  [DELIVERY_STATUS.ACCEPTED]: 1,
  [DELIVERY_STATUS.SENT]: 2,
  [DELIVERY_STATUS.DELIVERED]: 3,
  [DELIVERY_STATUS.READ]: 4,
});

/**
 * Maps Meta WhatsApp Cloud API delivery status strings to canonical Firestore status enum values.
 */
export function mapMetaDeliveryStatus(rawStatus) {
  switch (String(rawStatus || "").trim().toLowerCase()) {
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

/**
 * Validates that a Firestore document ID (such as a Meta wamid) is non-empty and cannot
 * traverse Firestore document paths.
 */
export function isSafeFirestoreDocId(value) {
  if (typeof value !== "string") return false;
  const trimmed = value.trim();
  if (!trimmed || trimmed.length > 256) return false;
  if (trimmed === "." || trimmed === ".." || trimmed.includes("/")) return false;
  return true;
}

/**
 * Enforces monotonic delivery-status progression so delayed or out-of-order Meta webhooks
 * never downgrade a DELIVERED or READ message back to SENT or ACCEPTED.
 */
export function shouldAdvanceStatus(currentStatus, incomingStatus) {
  const cur = String(currentStatus || DELIVERY_STATUS.PENDING).toUpperCase();
  const next = String(incomingStatus || "").toUpperCase();
  if (!next) return false;
  if (cur === next) return true;

  if (next === DELIVERY_STATUS.FAILED) {
    // Allow failure updates for pending/accepted/sent messages, but never downgrade delivered/read
    return cur !== DELIVERY_STATUS.DELIVERED && cur !== DELIVERY_STATUS.READ;
  }

  if (cur === DELIVERY_STATUS.FAILED) {
    // Allow a subsequent accepted/sent/delivered/read event (e.g., retry or late confirmation)
    return next in STATUS_RANK;
  }

  const curRank = STATUS_RANK[cur] ?? -1;
  const nextRank = STATUS_RANK[next] ?? -1;
  return nextRank >= curRank;
}

/**
 * Extracts and normalizes all delivery-status events from a Meta WhatsApp webhook payload.
 * Returns { ignored, events }.
 */
export function parseMetaWebhookStatusEvents(webhookPayload, now = new Date()) {
  if (!webhookPayload || typeof webhookPayload !== "object") {
    return { ignored: true, events: [] };
  }

  // Meta WhatsApp Business API webhooks always set object = "whatsapp_business_account"
  if (
    webhookPayload.object &&
    String(webhookPayload.object) !== "whatsapp_business_account"
  ) {
    return { ignored: true, events: [] };
  }

  const entries = Array.isArray(webhookPayload.entry) ? webhookPayload.entry : [];
  const events = [];

  for (const entry of entries) {
    const changes = Array.isArray(entry?.changes) ? entry.changes : [];
    for (const change of changes) {
      if (change?.field && String(change.field) !== "messages") {
        continue;
      }
      const value = change?.value || {};
      const statuses = Array.isArray(value.statuses) ? value.statuses : [];
      for (const statusEvent of statuses) {
        const wamid = String(statusEvent?.id || "").trim();
        const mappedStatus = mapMetaDeliveryStatus(statusEvent?.status);
        const rawTs = Number(statusEvent?.timestamp);
        const eventMillis =
          Number.isFinite(rawTs) && rawTs > 0
            ? Math.trunc(rawTs * 1000)
            : now.getTime();

        const firstErr = Array.isArray(statusEvent?.errors) ? statusEvent.errors[0] : null;
        const errorCode = firstErr
          ? String(firstErr.code || "WEBHOOK_FAILED").slice(0, 40)
          : "";
        const errorMessage = firstErr
          ? String(
              firstErr.error_data?.details ||
                firstErr.message ||
                firstErr.title ||
                "Delivery failed"
            ).slice(0, 240)
          : "";

        events.push({
          wamid,
          status: mappedStatus,
          recipientId: String(statusEvent?.recipient_id || "").trim(),
          eventMillis,
          errorCode,
          errorMessage,
        });
      }
    }
  }

  return { ignored: false, events };
}

/**
 * Processes incoming Meta WhatsApp webhook delivery-status events and updates
 * `/users/{userId}/whatsappMessages/{messageDocId}` (and tenant flat status detail) in Firestore.
 *
 * Tracks: Accepted -> Sent -> Delivered -> Read -> Failed with monotonic status protection,
 * exact event timestamps, and Meta error diagnostics.
 */
export async function processMetaWebhookStatuses({
  db,
  webhookPayload,
  now = new Date(),
  serverTimestamp = () => now,
}) {
  const { ignored, events } = parseMetaWebhookStatusEvents(webhookPayload, now);
  if (ignored) {
    return { ignored: true, processedCount: 0, updatedCount: 0, skippedCount: 0 };
  }

  let processedCount = 0;
  let updatedCount = 0;
  let skippedCount = 0;

  for (const event of events) {
    processedCount += 1;

    if (!isSafeFirestoreDocId(event.wamid) || !event.status) {
      skippedCount += 1;
      continue;
    }

    try {
      const indexSnap = await db.collection("whatsappMessageIndex").doc(event.wamid).get();
      if (!indexSnap.exists) {
        skippedCount += 1;
        continue;
      }

      const { userId, messageDocId, flatId } = indexSnap.data() || {};
      if (!isSafeFirestoreDocId(userId) || !isSafeFirestoreDocId(messageDocId)) {
        skippedCount += 1;
        continue;
      }

      const msgRef = db
        .collection("users")
        .doc(userId)
        .collection("whatsappMessages")
        .doc(messageDocId);

      const msgSnap = await msgRef.get();
      if (!msgSnap.exists) {
        skippedCount += 1;
        continue;
      }

      const existing = msgSnap.data() || {};
      const canAdvance = shouldAdvanceStatus(existing.status, event.status);

      const updates = {
        updatedAt: serverTimestamp(),
      };

      if (canAdvance) {
        updates.status = event.status;
      }

      // Always record lifecycle timestamps even if an earlier event arrives out of order
      if (event.status === DELIVERY_STATUS.SENT) {
        updates.sentAtMillis = event.eventMillis;
      } else if (event.status === DELIVERY_STATUS.DELIVERED) {
        updates.deliveredAtMillis = event.eventMillis;
        if (canAdvance) {
          updates.errorCode = "";
          updates.errorMessage = "";
        }
      } else if (event.status === DELIVERY_STATUS.READ) {
        updates.readAtMillis = event.eventMillis;
        if (canAdvance) {
          updates.errorCode = "";
          updates.errorMessage = "";
        }
      } else if (event.status === DELIVERY_STATUS.FAILED) {
        updates.failedAtMillis = event.eventMillis;
        if (canAdvance) {
          updates.errorCode = event.errorCode || "WEBHOOK_FAILED";
          updates.errorMessage = event.errorMessage || "Delivery failed";
        }
      }

      await msgRef.update(updates);
      updatedCount += 1;

      if (isSafeFirestoreDocId(flatId) && canAdvance) {
        if (
          event.status === DELIVERY_STATUS.DELIVERED ||
          event.status === DELIVERY_STATUS.READ
        ) {
          const flatRef = db.collection("users").doc(userId).collection("flats").doc(flatId);
          const flatSnap = await flatRef.get();
          if (flatSnap.exists && !isFlatPaid(flatSnap.data())) {
            await flatRef.update({
              billDispatchStatus: "DELIVERED",
              billStatusDetail: `WhatsApp ${event.status.toLowerCase()}`,
              updatedAt: serverTimestamp(),
            });
          }
        } else if (event.status === DELIVERY_STATUS.FAILED) {
          const flatRef = db.collection("users").doc(userId).collection("flats").doc(flatId);
          const flatSnap = await flatRef.get();
          if (flatSnap.exists && !isFlatPaid(flatSnap.data())) {
            await flatRef.update({
              billStatusDetail: `WhatsApp failed (${updates.errorCode || "ERROR"})`.slice(0, 120),
              updatedAt: serverTimestamp(),
            });
          }
        }
      }
    } catch (_err) {
      // Isolate individual status failures so remaining events in the Meta batch still process
      skippedCount += 1;
    }
  }

  return {
    ignored: false,
    processedCount,
    updatedCount,
    skippedCount,
  };
}

/**
 * Creates the HTTP request handler for the Meta WhatsApp Cloud API webhook Cloud Function.
 *
 * - GET: Verifies Meta subscription handshake (`hub.mode`, `hub.verify_token`, `hub.challenge`).
 * - POST: Verifies `X-Hub-Signature-256` HMAC-SHA256 using `WHATSAPP_APP_SECRET`, parses
 *   delivery-status updates, and updates Firestore message logs.
 */
export function createWhatsAppWebhookHandler({
  db,
  getAppSecret,
  getVerifyToken,
  serverTimestamp,
  nowProvider = () => new Date(),
}) {
  return async function handleWhatsAppWebhookRequest(req, res) {
    const method = String(req.method || "").toUpperCase();

    if (method === "GET") {
      const mode = String(req.query?.["hub.mode"] || "");
      const token = String(req.query?.["hub.verify_token"] || "");
      const challenge = String(req.query?.["hub.challenge"] || "");
      const expectedToken = String(getVerifyToken() || "");

      if (
        mode === "subscribe" &&
        challenge.length > 0 &&
        safeEqualStrings(token, expectedToken)
      ) {
        if (typeof res.type === "function") {
          res.type("text/plain");
        }
        res.status(200).send(challenge);
        return;
      }

      res.status(403).send("Forbidden");
      return;
    }

    if (method === "POST") {
      const signature =
        req.headers?.["x-hub-signature-256"] || req.headers?.["X-Hub-Signature-256"];
      const rawBody =
        req.rawBody !== undefined && req.rawBody !== null
          ? req.rawBody
          : typeof req.body === "string"
            ? Buffer.from(req.body, "utf8")
            : null;
      const appSecret = String(getAppSecret() || "");

      if (!rawBody || !verifyMetaWebhookSignature(rawBody, signature, appSecret)) {
        res.status(401).json({ error: "Invalid X-Hub-Signature-256 signature." });
        return;
      }

      let payload = req.body;
      if (!payload || typeof payload !== "object") {
        try {
          payload = JSON.parse(
            Buffer.isBuffer(rawBody) ? rawBody.toString("utf8") : String(rawBody)
          );
        } catch (_err) {
          res.status(400).json({ error: "Invalid JSON webhook payload." });
          return;
        }
      }

      try {
        const result = await processMetaWebhookStatuses({
          db,
          webhookPayload: payload,
          now: nowProvider(),
          serverTimestamp,
        });
        res.status(200).json({ ok: true, ...result });
      } catch (_err) {
        res.status(500).json({ error: "Webhook processing failed." });
      }
      return;
    }

    res.status(405).send("Method Not Allowed");
  };
}
