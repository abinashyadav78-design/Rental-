/**
 * Central configuration and Firebase Secret Manager definitions for
 * RentLedger WhatsApp Billing Automation (Firebase Functions v2).
 *
 * IMPORTANT:
 * - Never hardcode Meta WhatsApp tokens or secrets here.
 * - Configure secrets via Firebase CLI before deployment:
 *     firebase functions:secrets:set WHATSAPP_ACCESS_TOKEN
 *     firebase functions:secrets:set WHATSAPP_PHONE_NUMBER_ID
 *     firebase functions:secrets:set WHATSAPP_APP_SECRET
 *     firebase functions:secrets:set WHATSAPP_VERIFY_TOKEN
 */

export const FIRESTORE_DATABASE_ID =
  process.env.FIRESTORE_DATABASE_ID ||
  "ai-studio-android-rentledg-89d23477-eafe-4f87-8d25-8aba61cb9a1c";

export const DEFAULT_PROJECT_ID =
  process.env.GCLOUD_PROJECT || process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0948872089";
export const DEFAULT_REGION = "asia-south1";
export const DEFAULT_FUNCTIONS_BASE_URL = `https://${DEFAULT_REGION}-${DEFAULT_PROJECT_ID}.cloudfunctions.net`;
export const DEFAULT_TIMEZONE = "Asia/Kolkata";
export const META_GRAPH_API_VERSION = process.env.META_GRAPH_API_VERSION || "v22.0";

export const DEFAULT_TEMPLATE_VARIABLES_ORDER = Object.freeze([
  "tenant_name",
  "billing_month",
  "property_name",
  "rent",
  "electricity",
  "maintenance",
  "previous_balance",
  "total_amount",
  "due_date",
]);

export const DEFAULT_TEMPLATE_VARIABLE_LABELS = Object.freeze({
  tenant_name: "Tenant Name",
  billing_month: "Billing Month",
  property_name: "Property",
  rent: "Monthly Rent",
  electricity: "Electricity",
  maintenance: "Maintenance",
  previous_balance: "Previous Balance",
  total_amount: "Total Amount",
  due_date: "Due Date",
});

export const DEFAULT_TEMPLATE_VARIABLE_DEFAULTS = Object.freeze({
  tenant_name: "Tenant",
  billing_month: "Current Month",
  property_name: "Rental Property",
  rent: "0",
  electricity: "0",
  maintenance: "0",
  previous_balance: "0",
  total_amount: "0",
  due_date: "05th of month",
});

export const DEFAULT_AUTOMATION_CONFIG = Object.freeze({
  automationEnabled: false, // Disabled until admin configures Meta credentials and approves production
  timezone: DEFAULT_TIMEZONE,
  billGenerationDay: 1,
  billSendDay: 3,
  paymentReminderDay: 5,
  overdueReminderDay: 10,
  testMode: true,
  testPhoneNumber: "",
  billTemplateName: "rental_monthly_bill_pdf",
  reminderTemplateName: "rental_payment_reminder",
  overdueTemplateName: "rental_overdue_reminder",
  confirmationTemplateName: "rental_payment_confirmation",
  templateLanguageCode: "en",
  functionsBaseUrl: DEFAULT_FUNCTIONS_BASE_URL,
  templateVariablesOrder: [...DEFAULT_TEMPLATE_VARIABLES_ORDER],
  templateVariableLabels: { ...DEFAULT_TEMPLATE_VARIABLE_LABELS },
  templateVariableDefaults: { ...DEFAULT_TEMPLATE_VARIABLE_DEFAULTS },
  templateCurrencySymbol: "₹",
  templateGreetingPrefix: "Dear",
  templateFooterText: "Please find your rental bill PDF attached.\n\nThank you.\nRental Management Team.",
});

export const MESSAGE_TYPES = Object.freeze({
  MONTHLY_BILL: "MONTHLY_BILL",
  PAYMENT_REMINDER: "PAYMENT_REMINDER",
  OVERDUE_REMINDER: "OVERDUE_REMINDER",
  PAYMENT_CONFIRMATION: "PAYMENT_CONFIRMATION",
});

export const DELIVERY_STATUS = Object.freeze({
  PENDING: "PENDING",
  ACCEPTED: "ACCEPTED",
  SENT: "SENT",
  DELIVERED: "DELIVERED",
  READ: "READ",
  FAILED: "FAILED",
});

/**
 * Returns { year, month (1-12), day (1-31), monthKey ("YYYY-MM"), billingMonth ("MMM YYYY") }
 * in the configured IANA timezone (default Asia/Kolkata).
 */
export function getDatePartsInTimezone(date = new Date(), timeZone = DEFAULT_TIMEZONE) {
  const formatter = new Intl.DateTimeFormat("en-US", {
    timeZone,
    year: "numeric",
    month: "short",
    day: "2-digit",
  });
  const numericFormatter = new Intl.DateTimeFormat("en-CA", {
    timeZone,
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
  });
  const shortParts = formatter.formatToParts(date);
  const numParts = numericFormatter.formatToParts(date);

  const monthShort = shortParts.find((p) => p.type === "month")?.value || "Jan";
  const year = Number(numParts.find((p) => p.type === "year")?.value || date.getUTCFullYear());
  const month = Number(numParts.find((p) => p.type === "month")?.value || date.getUTCMonth() + 1);
  const day = Number(numParts.find((p) => p.type === "day")?.value || date.getUTCDate());

  const monthPadded = String(month).padStart(2, "0");
  return {
    year,
    month,
    day,
    monthKey: `${year}-${monthPadded}`,
    billingMonth: `${monthShort} ${year}`,
  };
}

/**
 * Normalizes a human cycle month label like "Nov 2026" or "2026-11" into { monthKey, billingMonth }.
 */
export function normalizeBillingMonth(rawLabel, fallbackDate = new Date(), timeZone = DEFAULT_TIMEZONE) {
  const fallback = getDatePartsInTimezone(fallbackDate, timeZone);
  const trimmed = String(rawLabel || "").trim();
  if (!trimmed) {
    return { monthKey: fallback.monthKey, billingMonth: fallback.billingMonth };
  }

  const isoMatch = /^(\d{4})-(\d{2})$/.exec(trimmed);
  if (isoMatch) {
    const year = Number(isoMatch[1]);
    const month = Number(isoMatch[2]);
    const monthNames = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];
    if (month >= 1 && month <= 12) {
      return {
        monthKey: `${year}-${String(month).padStart(2, "0")}`,
        billingMonth: `${monthNames[month - 1]} ${year}`,
      };
    }
  }

  const textMatch = /^([A-Za-z]{3,9})\s+(\d{4})$/.exec(trimmed);
  if (textMatch) {
    const monthNames = ["jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec"];
    const idx = monthNames.indexOf(textMatch[1].slice(0, 3).toLowerCase());
    if (idx >= 0) {
      const year = Number(textMatch[2]);
      const canonical = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"][idx];
      return {
        monthKey: `${year}-${String(idx + 1).padStart(2, "0")}`,
        billingMonth: `${canonical} ${year}`,
      };
    }
  }

  const sanitizedKey = trimmed.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 16);
  return {
    monthKey: sanitizedKey || fallback.monthKey,
    billingMonth: trimmed.slice(0, 30),
  };
}
