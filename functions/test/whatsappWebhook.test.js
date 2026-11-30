import test from "node:test";
import assert from "node:assert/strict";
import crypto from "node:crypto";
import { DELIVERY_STATUS } from "../src/config.js";
import {
  createWhatsAppWebhookHandler,
  isSafeFirestoreDocId,
  parseMetaWebhookStatusEvents,
  shouldAdvanceStatus,
} from "../src/webhookHandler.js";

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
    };
  }

  return {
    store,
    collection(name) {
      return makeColRef(name);
    },
  };
}

function createMockResponse() {
  return {
    statusCode: 0,
    contentType: "",
    body: null,
    type(val) {
      this.contentType = val;
      return this;
    },
    status(code) {
      this.statusCode = code;
      return this;
    },
    send(val) {
      this.body = val;
      return this;
    },
    json(val) {
      this.contentType = "application/json";
      this.body = val;
      return this;
    },
  };
}

function signPayload(payload, appSecret) {
  const rawBody = Buffer.from(JSON.stringify(payload), "utf8");
  const signature =
    "sha256=" + crypto.createHmac("sha256", appSecret).update(rawBody).digest("hex");
  return { rawBody, signature };
}

async function seedTrackedMessage(db, { uid = "admin_1", flatId = "flat_101", wamid = "wamid.TEST_001", messageDocId = "2026-11_flat_101_MONTHLY_BILL", flatStatus = "PENDING" } = {}) {
  await db.collection("users").doc(uid).collection("flats").doc(flatId).set({
    userId: uid,
    propertyId: "prop_1",
    flatNumber: "101",
    tenantName: "Aarav Sharma",
    status: flatStatus,
    pendingAmount: flatStatus === "PAID" ? 0 : 15000,
    billDispatchStatus: "PENDING_SEND",
    billStatusDetail: "",
  });

  await db.collection("users").doc(uid).collection("whatsappMessages").doc(messageDocId).set({
    userId: uid,
    flatId,
    billId: "2026-11_flat_101",
    status: DELIVERY_STATUS.ACCEPTED,
    whatsappMessageId: wamid,
    sentAtMillis: 0,
    deliveredAtMillis: 0,
    readAtMillis: 0,
    failedAtMillis: 0,
    errorCode: "",
    errorMessage: "",
  });

  await db.collection("whatsappMessageIndex").doc(wamid).set({
    userId: uid,
    messageDocId,
    flatId,
    billId: "2026-11_flat_101",
  });
}

test("Webhook GET handles Meta subscription challenge verification and rejects bad tokens", async () => {
  const db = createInMemoryFirestore();
  const handler = createWhatsAppWebhookHandler({
    db,
    getAppSecret: () => "meta_app_secret_123",
    getVerifyToken: () => "verify_token_abc",
    serverTimestamp: () => "SERVER_TS",
  });

  // Valid handshake
  const okRes = createMockResponse();
  await handler(
    {
      method: "GET",
      query: {
        "hub.mode": "subscribe",
        "hub.verify_token": "verify_token_abc",
        "hub.challenge": "1158201444",
      },
    },
    okRes
  );
  assert.equal(okRes.statusCode, 200);
  assert.equal(okRes.contentType, "text/plain");
  assert.equal(okRes.body, "1158201444");

  // Invalid token rejected
  const badTokenRes = createMockResponse();
  await handler(
    {
      method: "GET",
      query: {
        "hub.mode": "subscribe",
        "hub.verify_token": "wrong_token",
        "hub.challenge": "1158201444",
      },
    },
    badTokenRes
  );
  assert.equal(badTokenRes.statusCode, 403);

  // Unsupported HTTP method
  const putRes = createMockResponse();
  await handler({ method: "PUT" }, putRes);
  assert.equal(putRes.statusCode, 405);
});

test("Webhook POST rejects missing, malformed, or forged X-Hub-Signature-256", async () => {
  const db = createInMemoryFirestore();
  const appSecret = "meta_app_secret_123";
  const handler = createWhatsAppWebhookHandler({
    db,
    getAppSecret: () => appSecret,
    getVerifyToken: () => "verify_token_abc",
    serverTimestamp: () => "SERVER_TS",
  });

  const payload = { object: "whatsapp_business_account", entry: [] };
  const rawBody = Buffer.from(JSON.stringify(payload), "utf8");

  for (const badSig of [undefined, "sha256=not_hex", "sha256=" + "0".repeat(64)]) {
    const res = createMockResponse();
    await handler(
      {
        method: "POST",
        headers: badSig ? { "x-hub-signature-256": badSig } : {},
        rawBody,
        body: payload,
      },
      res
    );
    assert.equal(res.statusCode, 401);
  }
});

test("Webhook POST processes signed delivery events and preserves monotonic status order on out-of-order callbacks", async () => {
  const db = createInMemoryFirestore();
  const appSecret = "meta_app_secret_123";
  const wamid = "wamid.HBgMOTE5ODc2NTQzMjEw_MONO";
  await seedTrackedMessage(db, { wamid });

  const handler = createWhatsAppWebhookHandler({
    db,
    getAppSecret: () => appSecret,
    getVerifyToken: () => "verify_token_abc",
    serverTimestamp: () => "SERVER_TS",
  });

  // Out-of-order: "read" arrives first, followed by delayed "delivered" and "sent"
  const payload = {
    object: "whatsapp_business_account",
    entry: [
      {
        id: "WABA_1",
        changes: [
          {
            field: "messages",
            value: {
              messaging_product: "whatsapp",
              statuses: [
                { id: wamid, status: "read", timestamp: "1762140650", recipient_id: "919876543210" },
                { id: wamid, status: "delivered", timestamp: "1762140610", recipient_id: "919876543210" },
                { id: wamid, status: "sent", timestamp: "1762140600", recipient_id: "919876543210" },
              ],
            },
          },
        ],
      },
    ],
  };

  const { rawBody, signature } = signPayload(payload, appSecret);
  const res = createMockResponse();
  await handler(
    {
      method: "POST",
      headers: { "x-hub-signature-256": signature },
      rawBody,
      body: payload,
    },
    res
  );

  assert.equal(res.statusCode, 200);
  assert.equal(res.body.ok, true);
  assert.equal(res.body.processedCount, 3);
  assert.equal(res.body.updatedCount, 3);

  const msg = (
    await db
      .collection("users")
      .doc("admin_1")
      .collection("whatsappMessages")
      .doc("2026-11_flat_101_MONTHLY_BILL")
      .get()
  ).data();

  // Status must remain READ (never regressed to SENT), while all timestamps are recorded
  assert.equal(msg.status, DELIVERY_STATUS.READ);
  assert.equal(msg.sentAtMillis, 1762140600000);
  assert.equal(msg.deliveredAtMillis, 1762140610000);
  assert.equal(msg.readAtMillis, 1762140650000);

  const flat = (
    await db.collection("users").doc("admin_1").collection("flats").doc("flat_101").get()
  ).data();
  assert.equal(flat.billDispatchStatus, "DELIVERED");
  assert.equal(flat.billStatusDetail, "WhatsApp read");
});

test("Webhook POST captures FAILED delivery details and ignores unsafe/unknown wamids cleanly", async () => {
  const db = createInMemoryFirestore();
  const appSecret = "meta_app_secret_123";
  const wamid = "wamid.HBgMOTE5ODc2NTQzMjEw_FAIL";
  await seedTrackedMessage(db, { wamid });

  const handler = createWhatsAppWebhookHandler({
    db,
    getAppSecret: () => appSecret,
    getVerifyToken: () => "verify_token_abc",
    serverTimestamp: () => "SERVER_TS",
  });

  const payload = {
    object: "whatsapp_business_account",
    entry: [
      {
        changes: [
          {
            field: "messages",
            value: {
              statuses: [
                {
                  id: "../../users/other/doc",
                  status: "failed",
                  timestamp: "1762140700",
                },
                {
                  id: "wamid.UNKNOWN_999",
                  status: "delivered",
                  timestamp: "1762140701",
                },
                {
                  id: wamid,
                  status: "failed",
                  timestamp: "1762140715",
                  errors: [
                    {
                      code: 131047,
                      title: "Re-engagement message",
                      error_data: {
                        details: "More than 24 hours have passed since the recipient last replied",
                      },
                    },
                  ],
                },
              ],
            },
          },
        ],
      },
    ],
  };

  const { rawBody, signature } = signPayload(payload, appSecret);
  const res = createMockResponse();
  await handler(
    {
      method: "POST",
      headers: { "x-hub-signature-256": signature },
      rawBody,
      body: payload,
    },
    res
  );

  assert.equal(res.statusCode, 200);
  assert.equal(res.body.processedCount, 3);
  assert.equal(res.body.updatedCount, 1);
  assert.equal(res.body.skippedCount, 2);

  const msg = (
    await db
      .collection("users")
      .doc("admin_1")
      .collection("whatsappMessages")
      .doc("2026-11_flat_101_MONTHLY_BILL")
      .get()
  ).data();

  assert.equal(msg.status, DELIVERY_STATUS.FAILED);
  assert.equal(msg.failedAtMillis, 1762140715000);
  assert.equal(msg.errorCode, "131047");
  assert.match(msg.errorMessage, /24 hours/i);

  const flat = (
    await db.collection("users").doc("admin_1").collection("flats").doc("flat_101").get()
  ).data();
  assert.equal(flat.billStatusDetail, "WhatsApp failed (131047)");
});

test("Helper guards validate Firestore IDs, payload object filtering, and monotonic transitions", () => {
  assert.equal(isSafeFirestoreDocId("wamid.HBgM12345"), true);
  assert.equal(isSafeFirestoreDocId("../secret"), false);
  assert.equal(isSafeFirestoreDocId("a/b"), false);
  assert.equal(isSafeFirestoreDocId(""), false);

  assert.equal(shouldAdvanceStatus("READ", "SENT"), false);
  assert.equal(shouldAdvanceStatus("DELIVERED", "FAILED"), false);
  assert.equal(shouldAdvanceStatus("SENT", "DELIVERED"), true);
  assert.equal(shouldAdvanceStatus("SENT", "FAILED"), true);
  assert.equal(shouldAdvanceStatus("FAILED", "DELIVERED"), true);

  const ignored = parseMetaWebhookStatusEvents({ object: "instagram", entry: [] });
  assert.equal(ignored.ignored, true);
  assert.equal(ignored.events.length, 0);
});
