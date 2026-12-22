import crypto from "node:crypto";

export const SUBSCRIPTION_PLANS = Object.freeze({
  MONTHLY: Object.freeze({
    tier: "MONTHLY",
    label: "Monthly Plan",
    intervalMonths: 1,
    razorpayPeriod: "monthly",
    razorpayInterval: 1,
    defaultAmountInr: 100,
    totalCount: 120,
    configPlanIdKey: "monthlyPlanId",
    configPriceKey: "monthlyPriceInr",
  }),
  QUARTERLY: Object.freeze({
    tier: "QUARTERLY",
    label: "3 Months Plan",
    intervalMonths: 3,
    razorpayPeriod: "monthly",
    razorpayInterval: 3,
    defaultAmountInr: 280,
    totalCount: 40,
    configPlanIdKey: "quarterlyPlanId",
    configPriceKey: "quarterlyPriceInr",
  }),
  HALF_YEARLY: Object.freeze({
    tier: "HALF_YEARLY",
    label: "6 Months Plan",
    intervalMonths: 6,
    razorpayPeriod: "monthly",
    razorpayInterval: 6,
    defaultAmountInr: 580,
    totalCount: 20,
    configPlanIdKey: "halfYearlyPlanId",
    configPriceKey: "halfYearlyPriceInr",
  }),
  YEARLY: Object.freeze({
    tier: "YEARLY",
    label: "1 Year Plan",
    intervalMonths: 12,
    razorpayPeriod: "yearly",
    razorpayInterval: 1,
    defaultAmountInr: 1200,
    totalCount: 10,
    configPlanIdKey: "yearlyPlanId",
    configPriceKey: "yearlyPriceInr",
  }),
});

export const ALLOWED_PAYMENT_METHODS = Object.freeze([
  "UPI_AUTOPAY",
  "CARD_EMANDATE",
  "NETBANKING_ENACH",
]);

export const TRUSTED_RAZORPAY_HOSTS = Object.freeze([
  "rzp.io",
  "razorpay.me",
  "api.razorpay.com",
  "checkout.razorpay.com",
  "pages.razorpay.com",
]);

export function sanitizePlanTier(raw) {
  const key = String(raw || "").trim().toUpperCase();
  return SUBSCRIPTION_PLANS[key] || null;
}

export function sanitizePaymentMethod(raw) {
  const key = String(raw || "UPI_AUTOPAY").trim().toUpperCase();
  return ALLOWED_PAYMENT_METHODS.includes(key) ? key : "UPI_AUTOPAY";
}

export function isTrustedRazorpayUrl(rawUrl) {
  try {
    const parsed = new URL(String(rawUrl || "").trim());
    if (parsed.protocol !== "https:") return false;
    const host = parsed.hostname.toLowerCase();
    return TRUSTED_RAZORPAY_HOSTS.some(
      (allowed) => host === allowed || host.endsWith(`.${allowed}`)
    );
  } catch (_err) {
    return false;
  }
}

export function verifyRazorpayWebhookSignature({ rawBody, signatureHeader, webhookSecret }) {
  const secret = String(webhookSecret || "").trim();
  const signature = String(signatureHeader || "").trim().toLowerCase();
  if (!secret || !signature || !/^[a-f0-9]{64}$/.test(signature)) {
    return false;
  }
  const payload = Buffer.isBuffer(rawBody)
    ? rawBody
    : Buffer.from(String(rawBody || ""), "utf8");
  const expected = crypto.createHmac("sha256", secret).update(payload).digest("hex");
  const sigBuf = Buffer.from(signature, "hex");
  const expBuf = Buffer.from(expected, "hex");
  if (sigBuf.length !== expBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(sigBuf, expBuf);
}

export class RazorpayApiClient {
  constructor({ keyId, keySecret, fetchImpl = globalThis.fetch, baseUrl = "https://api.razorpay.com/v1" }) {
    this.keyId = String(keyId || "").trim();
    this.keySecret = String(keySecret || "").trim();
    this.fetchImpl = fetchImpl;
    this.baseUrl = baseUrl.replace(/\/+$/, "");
  }

  _authHeader() {
    if (!this.keyId || !this.keySecret) {
      throw new Error(
        "Razorpay API secrets are not configured on Firebase Functions. Set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET via Firebase Secret Manager."
      );
    }
    const encoded = Buffer.from(`${this.keyId}:${this.keySecret}`, "utf8").toString("base64");
    return `Basic ${encoded}`;
  }

  async _request(method, path, body = null) {
    const res = await this.fetchImpl(`${this.baseUrl}${path}`, {
      method,
      headers: {
        Authorization: this._authHeader(),
        "Content-Type": "application/json",
        Accept: "application/json",
      },
      body: body ? JSON.stringify(body) : undefined,
    });
    const text = await res.text();
    let json = {};
    try {
      json = text ? JSON.parse(text) : {};
    } catch (_err) {
      json = {};
    }
    if (!res.ok) {
      const msg =
        json?.error?.description ||
        json?.error?.reason ||
        `Razorpay API HTTP ${res.status}`;
      throw new Error(msg);
    }
    return json;
  }

  async createPlan({ period, interval, name, amountPaise, currency = "INR", description = "" }) {
    return this._request("POST", "/plans", {
      period,
      interval,
      item: {
        name: String(name).slice(0, 80),
        amount: amountPaise,
        currency,
        description: String(description || name).slice(0, 200),
      },
    });
  }

  async createSubscription({ planId, totalCount, customerNotify = 1, notes = {} }) {
    return this._request("POST", "/subscriptions", {
      plan_id: planId,
      total_count: totalCount,
      quantity: 1,
      customer_notify: customerNotify,
      notes,
    });
  }

  async createPaymentLink({ amountPaise, currency = "INR", description, referenceId, notes = {} }) {
    return this._request("POST", "/payment_links", {
      amount: amountPaise,
      currency,
      description: String(description).slice(0, 200),
      reference_id: String(referenceId).slice(0, 40),
      upi_link: false,
      notify: { sms: false, email: false },
      notes,
    });
  }

  async fetchSubscription(subscriptionId) {
    return this._request("GET", `/subscriptions/${encodeURIComponent(subscriptionId)}`);
  }

  async pauseSubscription(subscriptionId) {
    return this._request("POST", `/subscriptions/${encodeURIComponent(subscriptionId)}/pause`, {
      pause_at: "now",
    });
  }

  async resumeSubscription(subscriptionId) {
    return this._request("POST", `/subscriptions/${encodeURIComponent(subscriptionId)}/resume`, {
      resume_at: "now",
    });
  }

  async cancelSubscription(subscriptionId, cancelAtCycleEnd = false) {
    return this._request("POST", `/subscriptions/${encodeURIComponent(subscriptionId)}/cancel`, {
      cancel_at_cycle_end: cancelAtCycleEnd ? 1 : 0,
    });
  }
}

export function normalizeGatewayStatus(rawStatus) {
  const upper = String(rawStatus || "CREATED").trim().toUpperCase();
  const allowed = [
    "CREATED",
    "AUTHENTICATED",
    "ACTIVE",
    "PENDING",
    "HALTED",
    "PAUSED",
    "CANCELLED",
    "COMPLETED",
    "EXPIRED",
  ];
  if (upper === "PAID") return "ACTIVE";
  return allowed.includes(upper) ? upper : "CREATED";
}

function secondsToMillis(sec) {
  const num = Number(sec || 0);
  if (!Number.isFinite(num) || num <= 0) return 0;
  return num > 10_000_000_000 ? Math.trunc(num) : Math.trunc(num * 1000);
}

/**
 * Creates a real Razorpay AutoPay Subscription (recurring mandate) or one-time Payment Link
 * for Monthly, 3 Months, 6 Months, or 1 Year plans, persists authoritative state to Firestore,
 * and returns a verified Razorpay checkout URL for Chrome Custom Tabs.
 */
export async function createSubscriptionCheckoutForUser({
  db,
  razorpayClient,
  userId,
  planTier,
  autoPayEnabled = true,
  paymentMethod = "UPI_AUTOPAY",
  serverTimestamp,
}) {
  const plan = sanitizePlanTier(planTier);
  if (!plan) {
    throw new Error("Invalid planTier. Choose MONTHLY, QUARTERLY, HALF_YEARLY, or YEARLY.");
  }
  const safeMethod = sanitizePaymentMethod(paymentMethod);

  const configRef = db
    .collection("users")
    .doc(userId)
    .collection("paymentGatewayConfig")
    .doc("settings");
  const configSnap = await configRef.get();
  const cfg = configSnap.exists ? configSnap.data() || {} : {};

  const configuredPrice = Number(cfg[plan.configPriceKey]);
  const amountInr =
    Number.isFinite(configuredPrice) && configuredPrice >= 1 && configuredPrice <= 1_000_000
      ? Math.trunc(configuredPrice)
      : plan.defaultAmountInr;
  const amountPaise = amountInr * 100;
  const mode = String(cfg.mode || "TEST").toUpperCase() === "LIVE" ? "LIVE" : "TEST";

  let gatewaySubscriptionId = "";
  let gatewayPlanId = String(cfg[plan.configPlanIdKey] || "").trim();
  let checkoutUrl = "";
  let status = "CREATED";
  let currentPeriodStartMillis = 0;
  let currentPeriodEndMillis = 0;
  let nextBillingAtMillis = 0;
  let paidCount = 0;
  let totalCount = autoPayEnabled ? plan.totalCount : 1;

  if (autoPayEnabled) {
    if (!gatewayPlanId) {
      const createdPlan = await razorpayClient.createPlan({
        period: plan.razorpayPeriod,
        interval: plan.razorpayInterval,
        name: `Rent Hisab ${plan.label}`,
        amountPaise,
        currency: "INR",
        description: `Rent Hisab AutoPay (${plan.label})`,
      });
      gatewayPlanId = String(createdPlan?.id || "").trim();
      if (!gatewayPlanId) {
        throw new Error("Razorpay did not return a valid plan ID.");
      }
      if (configSnap.exists) {
        await configRef.update({
          [plan.configPlanIdKey]: gatewayPlanId,
          updatedAt: serverTimestamp(),
        });
      }
    }

    const sub = await razorpayClient.createSubscription({
      planId: gatewayPlanId,
      totalCount: plan.totalCount,
      customerNotify: 1,
      notes: {
        userId,
        planTier: plan.tier,
        intervalMonths: String(plan.intervalMonths),
        preferredMethod: safeMethod,
        autoPay: "true",
      },
    });
    gatewaySubscriptionId = String(sub?.id || "").trim();
    checkoutUrl = String(sub?.short_url || "").trim();
    status = normalizeGatewayStatus(sub?.status);
    currentPeriodStartMillis = secondsToMillis(sub?.current_start);
    currentPeriodEndMillis = secondsToMillis(sub?.current_end);
    nextBillingAtMillis = secondsToMillis(sub?.charge_at || sub?.current_end);
    paidCount = Number(sub?.paid_count || 0);
    totalCount = Number(sub?.total_count || plan.totalCount);
  } else {
    const referenceId = `rl_${plan.tier.toLowerCase()}_${Date.now()}`.slice(0, 40);
    const link = await razorpayClient.createPaymentLink({
      amountPaise,
      currency: "INR",
      description: `Rent Hisab ${plan.label} (Prepaid Pass)`,
      referenceId,
      notes: {
        userId,
        planTier: plan.tier,
        intervalMonths: String(plan.intervalMonths),
        preferredMethod: safeMethod,
        autoPay: "false",
      },
    });
    gatewaySubscriptionId = String(link?.id || "").trim();
    checkoutUrl = String(link?.short_url || "").trim();
    status = normalizeGatewayStatus(link?.status);
  }

  if (!gatewaySubscriptionId || !isTrustedRazorpayUrl(checkoutUrl)) {
    throw new Error("Gateway returned an invalid checkout URL.");
  }

  const nowTs = serverTimestamp();
  const record = {
    userId,
    provider: "RAZORPAY",
    mode,
    planTier: plan.tier,
    planLabel: plan.label,
    intervalMonths: plan.intervalMonths,
    amountInr,
    currency: "INR",
    autoPayEnabled: Boolean(autoPayEnabled),
    paymentMethod: safeMethod,
    status,
    gatewaySubscriptionId,
    gatewayPlanId,
    checkoutUrl,
    mandateReference: "",
    currentPeriodStartMillis,
    currentPeriodEndMillis,
    nextBillingAtMillis,
    paidCount,
    totalCount,
    lastPaymentId: "",
    lastEventType: autoPayEnabled ? "subscription.created" : "payment_link.created",
    createdAt: nowTs,
    updatedAt: nowTs,
  };

  await db
    .collection("users")
    .doc(userId)
    .collection("subscriptions")
    .doc("active")
    .set(record, { merge: false });

  await db
    .collection("razorpaySubscriptionIndex")
    .doc(gatewaySubscriptionId)
    .set({
      userId,
      planTier: plan.tier,
      autoPayEnabled: Boolean(autoPayEnabled),
      updatedAt: nowTs,
    });

  return {
    ok: true,
    gatewaySubscriptionId,
    gatewayPlanId,
    checkoutUrl,
    planTier: plan.tier,
    planLabel: plan.label,
    amountInr,
    autoPayEnabled: Boolean(autoPayEnabled),
    status,
  };
}

/**
 * Authenticated management of an existing Razorpay AutoPay subscription (PAUSE, RESUME, CANCEL, SYNC).
 */
export async function manageSubscriptionAutoPayForUser({
  db,
  razorpayClient,
  userId,
  action,
  cancelAtCycleEnd = false,
  serverTimestamp,
}) {
  const normalizedAction = String(action || "").trim().toUpperCase();
  if (!["PAUSE", "RESUME", "CANCEL", "SYNC"].includes(normalizedAction)) {
    throw new Error("Invalid action. Use PAUSE, RESUME, CANCEL, or SYNC.");
  }

  const subRef = db
    .collection("users")
    .doc(userId)
    .collection("subscriptions")
    .doc("active");
  const subSnap = await subRef.get();
  if (!subSnap.exists) {
    throw new Error("No subscription found for this account.");
  }
  const existing = subSnap.data() || {};
  if (existing.userId !== userId) {
    throw new Error("Forbidden subscription access.");
  }
  const gatewaySubId = String(existing.gatewaySubscriptionId || "").trim();
  if (!gatewaySubId) {
    throw new Error("Subscription is missing gateway reference ID.");
  }

  if (!existing.autoPayEnabled && normalizedAction !== "SYNC") {
    throw new Error("This prepaid pass does not have an AutoPay mandate to pause, resume, or cancel.");
  }

  let updated;
  if (normalizedAction === "PAUSE") {
    updated = await razorpayClient.pauseSubscription(gatewaySubId);
  } else if (normalizedAction === "RESUME") {
    updated = await razorpayClient.resumeSubscription(gatewaySubId);
  } else if (normalizedAction === "CANCEL") {
    updated = await razorpayClient.cancelSubscription(gatewaySubId, Boolean(cancelAtCycleEnd));
  } else {
    updated = await razorpayClient.fetchSubscription(gatewaySubId);
  }

  const nextStatus = normalizeGatewayStatus(updated?.status || existing.status);
  const autoPayStillActive =
    existing.autoPayEnabled && nextStatus !== "CANCELLED" && nextStatus !== "PAUSED";

  await subRef.update({
    status: nextStatus,
    autoPayEnabled: nextStatus === "CANCELLED" ? false : Boolean(existing.autoPayEnabled),
    currentPeriodStartMillis:
      secondsToMillis(updated?.current_start) || existing.currentPeriodStartMillis || 0,
    currentPeriodEndMillis:
      secondsToMillis(updated?.current_end) || existing.currentPeriodEndMillis || 0,
    nextBillingAtMillis:
      nextStatus === "CANCELLED" || nextStatus === "PAUSED"
        ? 0
        : secondsToMillis(updated?.charge_at || updated?.current_end) ||
          existing.nextBillingAtMillis ||
          0,
    paidCount: Number(updated?.paid_count ?? existing.paidCount ?? 0),
    lastEventType: `admin.${normalizedAction.toLowerCase()}`,
    updatedAt: serverTimestamp(),
  });

  return {
    ok: true,
    action: normalizedAction,
    status: nextStatus,
    autoPayActive: autoPayStillActive,
    gatewaySubscriptionId: gatewaySubId,
  };
}

/**
 * Processes an HMAC-SHA256 verified Razorpay webhook event and updates Firestore authoritatively.
 */
export async function processRazorpayWebhookEvent({ db, eventPayload, serverTimestamp }) {
  const eventType = String(eventPayload?.event || "").trim();
  const subEntity = eventPayload?.payload?.subscription?.entity || null;
  const paymentEntity = eventPayload?.payload?.payment?.entity || null;
  const linkEntity = eventPayload?.payload?.payment_link?.entity || null;

  const gatewayId = String(subEntity?.id || linkEntity?.id || "").trim();
  if (!gatewayId) {
    return { handled: false, reason: "missing_gateway_id" };
  }

  let userId = String(
    subEntity?.notes?.userId || linkEntity?.notes?.userId || paymentEntity?.notes?.userId || ""
  ).trim();

  if (!userId) {
    const idxSnap = await db.collection("razorpaySubscriptionIndex").doc(gatewayId).get();
    if (idxSnap.exists) {
      userId = String(idxSnap.data()?.userId || "").trim();
    }
  }
  if (!userId) {
    return { handled: false, reason: "unknown_user" };
  }

  const subRef = db
    .collection("users")
    .doc(userId)
    .collection("subscriptions")
    .doc("active");
  const subSnap = await subRef.get();
  const existing = subSnap.exists ? subSnap.data() || {} : {};
  const plan =
    sanitizePlanTier(subEntity?.notes?.planTier || linkEntity?.notes?.planTier || existing.planTier) ||
    SUBSCRIPTION_PLANS.MONTHLY;

  const nowMillis = Date.now();
  const computedEndMillis = nowMillis + plan.intervalMonths * 30 * 24 * 60 * 60 * 1000;
  const statusFromEvent = (() => {
    switch (eventType) {
      case "subscription.authenticated":
        return "AUTHENTICATED";
      case "subscription.activated":
      case "subscription.charged":
      case "subscription.resumed":
      case "payment_link.paid":
        return "ACTIVE";
      case "subscription.pending":
        return "PENDING";
      case "subscription.halted":
        return "HALTED";
      case "subscription.paused":
        return "PAUSED";
      case "subscription.cancelled":
        return "CANCELLED";
      case "subscription.completed":
        return "COMPLETED";
      default:
        return normalizeGatewayStatus(subEntity?.status || linkEntity?.status || existing.status);
    }
  })();

  const startMillis =
    secondsToMillis(subEntity?.current_start) || existing.currentPeriodStartMillis || nowMillis;
  const endMillis =
    secondsToMillis(subEntity?.current_end) || existing.currentPeriodEndMillis || computedEndMillis;
  const nextBillingMillis =
    statusFromEvent === "CANCELLED" || statusFromEvent === "PAUSED" || !existing.autoPayEnabled
      ? 0
      : secondsToMillis(subEntity?.charge_at || subEntity?.current_end) || endMillis;

  const paymentId = String(paymentEntity?.id || "").trim();
  const amountInr = paymentEntity?.amount
    ? Math.round(Number(paymentEntity.amount) / 100)
    : existing.amountInr || plan.defaultAmountInr;

  const updatePayload = {
    userId,
    provider: "RAZORPAY",
    mode: existing.mode || "LIVE",
    planTier: plan.tier,
    planLabel: plan.label,
    intervalMonths: plan.intervalMonths,
    amountInr,
    currency: "INR",
    autoPayEnabled:
      statusFromEvent === "CANCELLED"
        ? false
        : existing.autoPayEnabled ?? Boolean(subEntity),
    paymentMethod: sanitizePaymentMethod(
      existing.paymentMethod || subEntity?.notes?.preferredMethod || "UPI_AUTOPAY"
    ),
    status: statusFromEvent,
    gatewaySubscriptionId: gatewayId,
    gatewayPlanId: String(subEntity?.plan_id || existing.gatewayPlanId || ""),
    checkoutUrl: String(subEntity?.short_url || linkEntity?.short_url || existing.checkoutUrl || ""),
    mandateReference: String(
      paymentEntity?.token_id || subEntity?.payment_method || existing.mandateReference || ""
    ).slice(0, 80),
    currentPeriodStartMillis: startMillis,
    currentPeriodEndMillis: endMillis,
    nextBillingAtMillis: nextBillingMillis,
    paidCount: Number(subEntity?.paid_count ?? existing.paidCount ?? (paymentId ? 1 : 0)),
    totalCount: Number(subEntity?.total_count ?? existing.totalCount ?? plan.totalCount),
    lastPaymentId: paymentId || existing.lastPaymentId || "",
    lastEventType: eventType.slice(0, 60),
    updatedAt: serverTimestamp(),
  };

  if (!subSnap.exists) {
    updatePayload.createdAt = serverTimestamp();
  }
  await subRef.set(updatePayload, { merge: true });

  if (
    paymentId &&
    (eventType === "subscription.charged" ||
      eventType === "payment_link.paid" ||
      eventType === "payment.captured")
  ) {
    const safePayDocId = paymentId.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 120);
    await db
      .collection("users")
      .doc(userId)
      .collection("subscriptionPayments")
      .doc(safePayDocId)
      .set(
        {
          userId,
          gatewayPaymentId: paymentId,
          gatewaySubscriptionId: gatewayId,
          planTier: plan.tier,
          planLabel: plan.label,
          amountInr,
          currency: "INR",
          status: "CAPTURED",
          autoPayCharge: Boolean(subEntity),
          paymentMethod: String(paymentEntity?.method || updatePayload.paymentMethod).toUpperCase(),
          paidAtMillis: secondsToMillis(paymentEntity?.created_at) || nowMillis,
          createdAt: serverTimestamp(),
        },
        { merge: true }
      );
  }

  return { handled: true, userId, gatewayId, status: statusFromEvent, paymentId };
}

export function createRazorpayWebhookHandler({
  db,
  getWebhookSecret,
  serverTimestamp,
}) {
  return async (req, res) => {
    if (typeof res.set === "function") {
      res.set("Cache-Control", "no-store");
      res.set("X-Content-Type-Options", "nosniff");
    }
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method Not Allowed." });
      return;
    }
    const signatureHeader = req.headers?.["x-razorpay-signature"] || "";
    const rawBody = req.rawBody || Buffer.from(JSON.stringify(req.body || {}), "utf8");
    const secret = typeof getWebhookSecret === "function" ? getWebhookSecret() : "";
    if (
      !verifyRazorpayWebhookSignature({
        rawBody,
        signatureHeader,
        webhookSecret: secret,
      })
    ) {
      res.status(401).json({ error: "Invalid Razorpay webhook signature." });
      return;
    }

    try {
      const result = await processRazorpayWebhookEvent({
        db,
        eventPayload: req.body || {},
        serverTimestamp,
      });
      res.status(200).json({ ok: true, ...result });
    } catch (_err) {
      res.status(500).json({ error: "Failed to process Razorpay webhook." });
    }
  };
}
