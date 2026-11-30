import crypto from "node:crypto";
import { META_GRAPH_API_VERSION } from "./config.js";

const RETRYABLE_HTTP_STATUSES = new Set([408, 429, 500, 502, 503, 504]);

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

/**
 * Official Meta WhatsApp Business Cloud API HTTP client with controlled exponential
 * backoff retries for transient failures (429 / 5xx / network errors).
 */
export class MetaWhatsAppClient {
  constructor({
    accessToken,
    phoneNumberId,
    apiVersion = META_GRAPH_API_VERSION,
    fetchImpl = globalThis.fetch,
    maxRetries = 3,
    baseDelayMs = 400,
  }) {
    this.accessToken = String(accessToken || "").trim();
    this.phoneNumberId = String(phoneNumberId || "").trim();
    this.apiVersion = apiVersion;
    this.fetchImpl = fetchImpl;
    this.maxRetries = maxRetries;
    this.baseDelayMs = baseDelayMs;
  }

  assertConfigured() {
    if (!this.accessToken) {
      throw new Error("Missing Firebase secret WHATSAPP_ACCESS_TOKEN");
    }
    if (!this.phoneNumberId) {
      throw new Error("Missing Firebase secret WHATSAPP_PHONE_NUMBER_ID");
    }
  }

  /**
   * Uploads a tenant's PDF rental bill directly to Meta Media API so bills are
   * NEVER exposed via public URLs. Returns { mediaId, attempts }.
   */
  async uploadPdfMedia({ pdfBuffer, fileName }) {
    this.assertConfigured();
    const url = `https://graph.facebook.com/${this.apiVersion}/${encodeURIComponent(this.phoneNumberId)}/media`;

    return this.executeWithRetry(async () => {
      const form = new FormData();
      form.append("messaging_product", "whatsapp");
      form.append("type", "application/pdf");
      const blob = new Blob([pdfBuffer], { type: "application/pdf" });
      form.append("file", blob, fileName);

      const response = await this.fetchImpl(url, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${this.accessToken}`,
        },
        body: form,
      });

      const body = await safeParseJson(response);
      if (!response.ok || !body?.id) {
        throw buildMetaApiError(response.status, body, "Meta Media API upload failed");
      }
      return { mediaId: String(body.id), rawResponse: body };
    });
  }

  /**
   * Sends a WhatsApp template message (with optional PDF document header).
   * Returns { whatsappMessageId, rawResponse, attempts }.
   */
  async sendTemplateMessage(payload) {
    this.assertConfigured();
    const url = `https://graph.facebook.com/${this.apiVersion}/${encodeURIComponent(this.phoneNumberId)}/messages`;

    return this.executeWithRetry(async () => {
      const response = await this.fetchImpl(url, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${this.accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(payload),
      });

      const body = await safeParseJson(response);
      const wamid = body?.messages?.[0]?.id;
      if (!response.ok || !wamid) {
        throw buildMetaApiError(response.status, body, "Meta WhatsApp Messages API request failed");
      }
      return { whatsappMessageId: String(wamid), rawResponse: body };
    });
  }

  async executeWithRetry(operation) {
    let lastError = null;
    for (let attempt = 1; attempt <= this.maxRetries; attempt += 1) {
      try {
        const result = await operation();
        return { ...result, attempts: attempt };
      } catch (err) {
        lastError = err;
        const retryable = Boolean(err?.retryable);
        if (!retryable || attempt >= this.maxRetries) {
          err.attempts = attempt;
          throw err;
        }
        const delay = this.baseDelayMs * Math.pow(2, attempt - 1);
        if (delay > 0) {
          await sleep(delay);
        }
      }
    }
    throw lastError;
  }
}

async function safeParseJson(response) {
  try {
    return await response.json();
  } catch (_err) {
    return {};
  }
}

function buildMetaApiError(status, body, fallbackMessage) {
  const metaErr = body?.error || {};
  const code = String(metaErr.code || status || "META_API_ERROR");
  const message = String(metaErr.message || fallbackMessage);
  const err = new Error(message);
  err.httpStatus = status;
  err.metaCode = code;
  err.metaSubcode = metaErr.error_subcode ? String(metaErr.error_subcode) : "";
  err.retryable = RETRYABLE_HTTP_STATUSES.has(status) || status === 0;
  return err;
}

/**
 * Timing-safe verification of Meta's `X-Hub-Signature-256` webhook header using WHATSAPP_APP_SECRET.
 */
export function verifyMetaWebhookSignature(rawBody, signatureHeader, appSecret) {
  if (!rawBody || !signatureHeader || !appSecret) return false;
  const headerStr = String(signatureHeader).trim();
  if (!headerStr.startsWith("sha256=")) return false;

  const providedHex = headerStr.slice("sha256=".length);
  if (!/^[0-9a-f]{64}$/i.test(providedHex)) return false;

  const expectedHex = crypto
    .createHmac("sha256", String(appSecret))
    .update(Buffer.isBuffer(rawBody) ? rawBody : Buffer.from(String(rawBody), "utf8"))
    .digest("hex");

  const providedBuf = Buffer.from(providedHex, "hex");
  const expectedBuf = Buffer.from(expectedHex, "hex");
  if (providedBuf.length !== expectedBuf.length || providedBuf.length === 0) {
    return false;
  }
  return crypto.timingSafeEqual(providedBuf, expectedBuf);
}

/**
 * Timing-safe string comparison for Meta webhook verify_token challenge.
 */
export function safeEqualStrings(a, b) {
  const bufA = Buffer.from(String(a || ""), "utf8");
  const bufB = Buffer.from(String(b || ""), "utf8");
  if (bufA.length !== bufB.length || bufA.length === 0) return false;
  return crypto.timingSafeEqual(bufA, bufB);
}
