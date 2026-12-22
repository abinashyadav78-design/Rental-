import test from "node:test";
import assert from "node:assert/strict";
import crypto from "node:crypto";
import {
  SUBSCRIPTION_PLANS,
  createRazorpayWebhookHandler,
  createSubscriptionCheckoutForUser,
  isTrustedRazorpayUrl,
  manageSubscriptionAutoPayForUser,
  verifyRazorpayWebhookSignature,
} from "../src/paymentGatewayService.js";

function createInMemoryFirestore() {
  const store = new Map();
  const docRef = (path) => ({
    path,
    async get() {
      const val = store.get(path);
      return {
        exists: val !== undefined,
        data: () => (val ? structuredClone(val) : undefined),
      };
    },
    async set(data, opts = {}) {
      if (opts.merge && store.has(path)) {
        store.set(path, { ...store.get(path), ...structuredClone(data) });
      } else {
        store.set(path, structuredClone(data));
      }
    },
    async update(data) {
      const current = store.get(path) || {};
      store.set(path, { ...current, ...structuredClone(data) });
    },
    collection(col) {
      return {
        doc: (id) => docRef(`${path}/${col}/${id}`),
      };
    },
  });
  return {
    store,
    collection(col) {
      return {
        doc: (id) => docRef(`${col}/${id}`),
      };
    },
  };
}

test("All 4 subscription tiers (Monthly, 3M, 6M, 1Y) are configured with expected intervals", () => {
  assert.equal(SUBSCRIPTION_PLANS.MONTHLY.intervalMonths, 1);
  assert.equal(SUBSCRIPTION_PLANS.QUARTERLY.intervalMonths, 3);
  assert.equal(SUBSCRIPTION_PLANS.HALF_YEARLY.intervalMonths, 6);
  assert.equal(SUBSCRIPTION_PLANS.YEARLY.intervalMonths, 12);
});

test("Trusted Razorpay checkout URL validation blocks non-HTTPS and untrusted hosts", () => {
  assert.equal(isTrustedRazorpayUrl("https://rzp.io/i/abc123"), true);
  assert.equal(
    isTrustedRazorpayUrl("https://razorpay.me/@vanitha4270?amount=EPec5evqGoRk2C8icWNJlQ%3D%3D"),
    true
  );
  assert.equal(isTrustedRazorpayUrl("https://checkout.razorpay.com/v1/checkout"), true);
  assert.equal(isTrustedRazorpayUrl("http://rzp.io/i/abc123"), false);
  assert.equal(isTrustedRazorpayUrl("http://razorpay.me/@vanitha4270"), false);
  assert.equal(isTrustedRazorpayUrl("https://evilrazorpay.me/@vanitha4270"), false);
  assert.equal(isTrustedRazorpayUrl("https://evil.example.com/phish"), false);
  assert.equal(isTrustedRazorpayUrl("javascript:alert(1)"), false);
});

test("HMAC-SHA256 webhook signature verification fails closed on tampering", () => {
  const secret = "whsec_test_secret_12345";
  const rawBody = Buffer.from(JSON.stringify({ event: "subscription.charged" }), "utf8");
  const validSig = crypto.createHmac("sha256", secret).update(rawBody).digest("hex");

  assert.equal(
    verifyRazorpayWebhookSignature({ rawBody, signatureHeader: validSig, webhookSecret: secret }),
    true
  );
  assert.equal(
    verifyRazorpayWebhookSignature({ rawBody, signatureHeader: "0".repeat(64), webhookSecret: secret }),
    false
  );
  assert.equal(
    verifyRazorpayWebhookSignature({ rawBody, signatureHeader: "", webhookSecret: secret }),
    false
  );
  assert.equal(
    verifyRazorpayWebhookSignature({ rawBody, signatureHeader: validSig, webhookSecret: "" }),
    false
  );
});

test("AutoPay subscription checkout creates plan, registers index, and supports pause/resume/cancel + webhook", async () => {
  const db = createInMemoryFirestore();
  const uid = "owner_uid_1";
  const serverTimestamp = () => "SERVER_TS";

  await db
    .collection("users")
    .doc(uid)
    .collection("paymentGatewayConfig")
    .doc("settings")
    .set({
      userId: uid,
      provider: "RAZORPAY",
      mode: "TEST",
      currency: "INR",
      autoPayDefaultEnabled: true,
      preferredAutoPayMethod: "UPI_AUTOPAY",
      monthlyPlanId: "",
      quarterlyPlanId: "",
      halfYearlyPlanId: "",
      yearlyPlanId: "",
      monthlyPriceInr: 199,
      quarterlyPriceInr: 549,
      halfYearlyPriceInr: 999,
      yearlyPriceInr: 1799,
    });

  const mockRazorpay = {
    async createPlan({ period, interval, amountPaise }) {
      assert.equal(period, "monthly");
      assert.equal(interval, 6);
      assert.equal(amountPaise, 99900);
      return { id: "plan_halfyearly_001" };
    },
    async createSubscription({ planId }) {
      assert.equal(planId, "plan_halfyearly_001");
      return {
        id: "sub_live_001",
        short_url: "https://rzp.io/i/sub001",
        status: "created",
        paid_count: 0,
        total_count: 20,
      };
    },
    async pauseSubscription(id) {
      assert.equal(id, "sub_live_001");
      return { id, status: "paused", paid_count: 1 };
    },
    async resumeSubscription(id) {
      assert.equal(id, "sub_live_001");
      return { id, status: "active", paid_count: 1, charge_at: 1800000000 };
    },
    async cancelSubscription(id) {
      assert.equal(id, "sub_live_001");
      return { id, status: "cancelled", paid_count: 1 };
    },
  };

  const checkout = await createSubscriptionCheckoutForUser({
    db,
    razorpayClient: mockRazorpay,
    userId: uid,
    planTier: "HALF_YEARLY",
    autoPayEnabled: true,
    paymentMethod: "UPI_AUTOPAY",
    serverTimestamp,
  });

  assert.equal(checkout.ok, true);
  assert.equal(checkout.gatewaySubscriptionId, "sub_live_001");
  assert.equal(checkout.checkoutUrl, "https://rzp.io/i/sub001");
  assert.equal(checkout.amountInr, 999);

  // Verify webhook updates subscription to ACTIVE and logs payment receipt
  const webhookSecret = "whsec_rentledger_999";
  const handler = createRazorpayWebhookHandler({
    db,
    getWebhookSecret: () => webhookSecret,
    serverTimestamp,
  });
  const webhookBody = {
    event: "subscription.charged",
    payload: {
      subscription: {
        entity: {
          id: "sub_live_001",
          plan_id: "plan_halfyearly_001",
          status: "active",
          paid_count: 1,
          total_count: 20,
          current_start: 1770000000,
          current_end: 1785552000,
          charge_at: 1785552000,
          notes: { userId: uid, planTier: "HALF_YEARLY" },
        },
      },
      payment: {
        entity: {
          id: "pay_auto_001",
          amount: 99900,
          method: "upi",
          created_at: 1770000010,
        },
      },
    },
  };
  const rawBody = Buffer.from(JSON.stringify(webhookBody), "utf8");
  const sig = crypto.createHmac("sha256", webhookSecret).update(rawBody).digest("hex");
  let resStatus = 0;
  let resJson = null;
  await handler(
    {
      method: "POST",
      headers: { "x-razorpay-signature": sig },
      rawBody,
      body: webhookBody,
    },
    {
      set() {},
      status(code) {
        resStatus = code;
        return {
          json(obj) {
            resJson = obj;
          },
        };
      },
    }
  );
  assert.equal(resStatus, 200);
  assert.equal(resJson.status, "ACTIVE");
  assert.equal(
    db.store.get(`users/${uid}/subscriptionPayments/pay_auto_001`).amountInr,
    999
  );

  // Pause -> Resume -> Cancel AutoPay
  const paused = await manageSubscriptionAutoPayForUser({
    db,
    razorpayClient: mockRazorpay,
    userId: uid,
    action: "PAUSE",
    serverTimestamp,
  });
  assert.equal(paused.status, "PAUSED");

  const resumed = await manageSubscriptionAutoPayForUser({
    db,
    razorpayClient: mockRazorpay,
    userId: uid,
    action: "RESUME",
    serverTimestamp,
  });
  assert.equal(resumed.status, "ACTIVE");

  const cancelled = await manageSubscriptionAutoPayForUser({
    db,
    razorpayClient: mockRazorpay,
    userId: uid,
    action: "CANCEL",
    serverTimestamp,
  });
  assert.equal(cancelled.status, "CANCELLED");
  assert.equal(db.store.get(`users/${uid}/subscriptions/active`).autoPayEnabled, false);
});
