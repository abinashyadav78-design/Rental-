import {
  DEFAULT_TEMPLATE_VARIABLE_DEFAULTS,
  DEFAULT_TEMPLATE_VARIABLE_LABELS,
  DEFAULT_TEMPLATE_VARIABLES_ORDER,
  MESSAGE_TYPES,
} from "./config.js";

/**
 * Formats an integer INR amount using standard Indian numbering (e.g. 12500 -> "12,500").
 */
export function formatInrNumber(amount) {
  const safe = Math.max(0, Math.round(Number(amount) || 0));
  const raw = String(safe);
  if (raw.length <= 3) return raw;
  const lastThree = raw.slice(-3);
  const rest = raw.slice(0, -3);
  const grouped = rest.replace(/\B(?=(\d{2})+(?!\d))/g, ",");
  return `${grouped},${lastThree}`;
}

/**
 * Normalizes and validates a WhatsApp mobile number into E.164 digits-only format
 * required by Meta WhatsApp Cloud API (e.g. "919876543210") and display E.164 ("+919876543210").
 */
export function normalizeAndValidateWhatsAppPhone(rawNumber, countryCode = "+91") {
  const cleanCodeDigits = String(countryCode || "+91").replace(/\D/g, "") || "91";
  const trimmed = String(rawNumber || "").trim();
  if (!trimmed) {
    return { valid: false, reason: "WhatsApp mobile number is missing", e164: "", metaTo: "" };
  }

  let digits = trimmed.replace(/\D/g, "");
  // Strip leading 0 for local numbers (e.g. 09876543210 -> 9876543210)
  if (digits.startsWith("0") && digits.length === 11) {
    digits = digits.slice(1);
  }

  // If 10-digit Indian/local number without country code, prepend country code
  if (digits.length === 10) {
    digits = `${cleanCodeDigits}${digits}`;
  } else if (trimmed.startsWith("+")) {
    // Already includes explicit country code
  } else if (!digits.startsWith(cleanCodeDigits) && digits.length >= 7 && digits.length <= 10) {
    digits = `${cleanCodeDigits}${digits}`;
  }

  // E.164 length validation (10 to 15 digits)
  if (!/^\d{10,15}$/.test(digits)) {
    return {
      valid: false,
      reason: `Invalid WhatsApp phone number format (${trimmed})`,
      e164: "",
      metaTo: "",
    };
  }

  // Additional Indian mobile sanity check when +91
  if (digits.startsWith("91") && digits.length === 12 && !/^91[6-9]\d{9}$/.test(digits)) {
    return {
      valid: false,
      reason: "Indian mobile numbers must be 10 digits starting with 6-9",
      e164: "",
      metaTo: "",
    };
  }

  return {
    valid: true,
    reason: "",
    e164: `+${digits}`,
    metaTo: digits,
  };
}

/**
 * Computes deterministic monthly bill breakdown from existing FlatUnit fields matching
 * RentLedger billing rules:
 *   Rent            = flat.monthlyRent
 *   Electricity     = flat.commonElectricityAmount ONLY for RESIDENTIAL units (0 for COMMERCIAL;
 *                     individual tenant electricityBillAmount is tracked separately and excluded)
 *   Maintenance     = flat.waterBillAmount
 *   CurrentCharges  = Rent + Electricity + Maintenance
 *   PreviousBalance = max(0, effectivePending - CurrentCharges)
 *   TotalAmount     = CurrentCharges + PreviousBalance
 */
export function computeBillBreakdown(flat, property, billingMonth, monthKey) {
  const monthlyRent = Math.max(0, Math.round(Number(flat.monthlyRent) || 0));
  const isResidential =
    String(flat.unitCategory || "RESIDENTIAL").trim().toUpperCase() === "RESIDENTIAL";
  const electricityAmount = isResidential
    ? Math.max(0, Math.round(Number(flat.commonElectricityAmount) || 0))
    : 0;
  const maintenanceAmount = Math.max(0, Math.round(Number(flat.waterBillAmount) || 0));
  const currentCycleTotal = monthlyRent + electricityAmount + maintenanceAmount;

  const isSettled = isFlatPaid(flat);
  const storedPending = Math.max(0, Math.round(Number(flat.pendingAmount) || 0));
  const effectivePending = isSettled ? 0 : (storedPending > 0 ? storedPending : currentCycleTotal);
  const previousBalance = Math.max(0, effectivePending - currentCycleTotal);
  const totalAmount = currentCycleTotal + previousBalance;

  const dueDateLabel = resolveDueDateLabel(flat, billingMonth);
  const unitPrefix = String(flat.unitCategory || "RESIDENTIAL").toUpperCase() === "COMMERCIAL" ? "Shop" : "Flat";
  const propertyName = String(property?.name || "Rental Property").trim();

  return {
    propertyId: String(flat.propertyId || property?.id || ""),
    propertyName: `${propertyName} (${unitPrefix} ${flat.flatNumber || ""})`.trim(),
    rawPropertyName: propertyName,
    flatId: String(flat.id || ""),
    flatNumber: String(flat.flatNumber || ""),
    unitPrefix,
    tenantName: String(flat.tenantName || "").trim(),
    billingMonth,
    monthKey,
    monthlyRent,
    electricityAmount,
    maintenanceAmount,
    previousBalance,
    totalAmount,
    effectivePending,
    dueDateLabel,
    paid: isSettled,
  };
}

/**
 * Mirrors FlatUnit.isRentSettled in Kotlin so server and app always agree on paid status.
 */
export function isFlatPaid(flat) {
  const status = String(flat?.status || "PENDING").toUpperCase();
  if (status === "VACANT") return false;
  const pending = Math.max(0, Math.round(Number(flat?.pendingAmount) || 0));
  if (pending > 0) return false;
  const advance = Math.max(0, Math.round(Number(flat?.advanceAmount) || 0));
  const dispatch = String(flat?.billDispatchStatus || "").toUpperCase();
  const dueLabel = String(flat?.dueLabel || "");
  const isUnpaidLegacyAutoActive =
    pending <= 0 &&
    advance <= 0 &&
    dispatch !== "PAID" &&
    /active/i.test(dueLabel) &&
    !/^(settled|paid|covered by advance)/i.test(dueLabel);
  if (isUnpaidLegacyAutoActive) return false;

  return (
    status === "PAID" ||
    status === "ADVANCE" ||
    dispatch === "PAID" ||
    /^(settled|paid|covered by advance)/i.test(dueLabel)
  );
}

function resolveDueDateLabel(flat, billingMonth) {
  const rawNextDue = String(flat?.nextDueLabel || "").trim();
  const dayMatch = /(\d{1,2})/.exec(rawNextDue);
  const day = dayMatch ? Math.min(28, Math.max(1, Number(dayMatch[1]))) : 5;
  const dayPadded = String(day).padStart(2, "0");
  return `${dayPadded} ${billingMonth}`;
}

function resolveNumericWithDefault(amount, fallbackValue) {
  const safeNum = Math.max(0, Math.round(Number(amount) || 0));
  if (safeNum > 0) return formatInrNumber(safeNum);
  const digits = String(fallbackValue ?? "").replace(/\D/g, "");
  if (digits && Number(digits) > 0) {
    return formatInrNumber(Number(digits));
  }
  const trimmed = String(fallbackValue ?? "").trim();
  return trimmed || "0";
}

/**
 * Resolves ordered Meta template parameter entries from admin-saved Firestore config
 * (`templateVariablesOrder`, `templateVariableDefaults`, `templateVariableLabels`)
 * so variables are never hardcoded in Cloud Functions.
 */
export function resolveConfiguredTemplateParams(bill, config = {}) {
  const allowedKeys = Object.keys(DEFAULT_TEMPLATE_VARIABLE_LABELS);
  const rawOrder = Array.isArray(config?.templateVariablesOrder)
    ? config.templateVariablesOrder
    : DEFAULT_TEMPLATE_VARIABLES_ORDER;

  const order = [];
  for (const item of rawOrder) {
    const key = String(item || "").trim().toLowerCase();
    if (allowedKeys.includes(key) && !order.includes(key)) {
      order.push(key);
    }
  }
  const effectiveOrder = order.length > 0 ? order : [...DEFAULT_TEMPLATE_VARIABLES_ORDER];

  const defaults = {
    ...DEFAULT_TEMPLATE_VARIABLE_DEFAULTS,
    ...(config?.templateVariableDefaults && typeof config.templateVariableDefaults === "object"
      ? config.templateVariableDefaults
      : {}),
  };
  const labels = {
    ...DEFAULT_TEMPLATE_VARIABLE_LABELS,
    ...(config?.templateVariableLabels && typeof config.templateVariableLabels === "object"
      ? config.templateVariableLabels
      : {}),
  };

  const resolvedMap = {
    tenant_name: String(bill.tenantName || "").trim() || String(defaults.tenant_name || "Tenant"),
    billing_month: String(bill.billingMonth || "").trim() || String(defaults.billing_month || "Current Month"),
    property_name: String(bill.propertyName || "").trim() || String(defaults.property_name || "Rental Property"),
    rent: resolveNumericWithDefault(bill.monthlyRent, defaults.rent),
    electricity: resolveNumericWithDefault(bill.electricityAmount, defaults.electricity),
    maintenance: resolveNumericWithDefault(bill.maintenanceAmount, defaults.maintenance),
    previous_balance: resolveNumericWithDefault(bill.previousBalance, defaults.previous_balance),
    total_amount: resolveNumericWithDefault(bill.totalAmount, defaults.total_amount),
    due_date: String(bill.dueDateLabel || "").trim() || String(defaults.due_date || "05th of month"),
  };

  return {
    order: effectiveOrder,
    labels,
    defaults,
    values: resolvedMap,
    orderedParams: effectiveOrder.map((key) => ({
      key,
      label: String(labels[key] || DEFAULT_TEMPLATE_VARIABLE_LABELS[key] || key).trim(),
      text: String(resolvedMap[key] ?? defaults[key] ?? ""),
    })),
  };
}

/**
 * Builds the WhatsApp message preview text using admin-saved Firestore template variable configuration.
 */
export function buildMonthlyBillPreviewText(bill, config = {}) {
  const { order, labels, values } = resolveConfiguredTemplateParams(bill, config);
  const rawCurrency = String(config?.templateCurrencySymbol || "");
  const currency = rawCurrency.trim() ? rawCurrency.trimStart() : "₹";
  const greeting = String(config?.templateGreetingPrefix || "Dear").trim() || "Dear";
  const footer =
    String(config?.templateFooterText || "").trim() ||
    "Please find your rental bill PDF attached.\n\nThank you.\nRental Management Team.";

  const lines = [
    `${greeting} ${values.tenant_name},`,
    "",
    `Your rental bill for ${values.billing_month} is ready.`,
  ];

  if (order.includes("property_name")) {
    lines.push("", `${labels.property_name || "Property"}: ${values.property_name}`);
  }

  const chargeKeys = order.filter((k) =>
    ["rent", "electricity", "maintenance", "previous_balance"].includes(k)
  );
  if (chargeKeys.length > 0) {
    lines.push("");
    for (const key of chargeKeys) {
      lines.push(`${labels[key] || key}: ${currency}${values[key]}`);
    }
  }

  if (order.includes("total_amount")) {
    lines.push("", `${labels.total_amount || "Total Amount"}: ${currency}${values.total_amount}`);
  }

  if (order.includes("due_date")) {
    lines.push("", `${labels.due_date || "Due Date"}: ${values.due_date}`);
  }

  lines.push("", footer);
  return lines.join("\n");
}

/**
 * Builds the official Meta WhatsApp Business Cloud API template payload using dynamic
 * admin-saved template variable order and default values from Firestore.
 */
export function buildMetaTemplatePayload({
  toMetaPhone,
  messageType,
  bill,
  config,
  mediaId = "",
  pdfFileName = "",
  paymentDetails = null,
}) {
  const languageCode = String(config?.templateLanguageCode || "en").trim() || "en";

  if (messageType === MESSAGE_TYPES.MONTHLY_BILL) {
    const { orderedParams } = resolveConfiguredTemplateParams(bill, config);
    const components = [];
    if (mediaId) {
      components.push({
        type: "header",
        parameters: [
          {
            type: "document",
            document: {
              id: mediaId,
              filename: pdfFileName || `RentBill_${bill.monthKey}_${bill.flatNumber}.pdf`,
            },
          },
        ],
      });
    }
    components.push({
      type: "body",
      parameters: orderedParams.map((entry) => ({
        type: "text",
        text: entry.text,
      })),
    });
    return {
      messaging_product: "whatsapp",
      recipient_type: "individual",
      to: toMetaPhone,
      type: "template",
      template: {
        name: String(config?.billTemplateName || "rental_monthly_bill_pdf").trim(),
        language: { code: languageCode },
        components,
      },
    };
  }

  if (messageType === MESSAGE_TYPES.PAYMENT_REMINDER || messageType === MESSAGE_TYPES.OVERDUE_REMINDER) {
    const isOverdue = messageType === MESSAGE_TYPES.OVERDUE_REMINDER;
    const templateName = isOverdue
      ? String(config?.overdueTemplateName || "rental_overdue_reminder").trim()
      : String(config?.reminderTemplateName || "rental_payment_reminder").trim();
    const outstanding = bill.effectivePending > 0 ? bill.effectivePending : bill.totalAmount;
    return {
      messaging_product: "whatsapp",
      recipient_type: "individual",
      to: toMetaPhone,
      type: "template",
      template: {
        name: templateName,
        language: { code: languageCode },
        components: [
          {
            type: "body",
            parameters: [
              { type: "text", text: bill.tenantName },
              { type: "text", text: bill.billingMonth },
              { type: "text", text: bill.propertyName },
              { type: "text", text: formatInrNumber(outstanding) },
              { type: "text", text: bill.dueDateLabel },
            ],
          },
        ],
      },
    };
  }

  if (messageType === MESSAGE_TYPES.PAYMENT_CONFIRMATION) {
    const amountPaid = paymentDetails?.amountPaid ?? bill.totalAmount;
    const paymentMode = String(paymentDetails?.paymentMode || "UPI").trim();
    const receiptNo = String(paymentDetails?.receiptNo || `RL-${bill.monthKey}`).trim();
    return {
      messaging_product: "whatsapp",
      recipient_type: "individual",
      to: toMetaPhone,
      type: "template",
      template: {
        name: String(config?.confirmationTemplateName || "rental_payment_confirmation").trim(),
        language: { code: languageCode },
        components: [
          {
            type: "body",
            parameters: [
              { type: "text", text: bill.tenantName },
              { type: "text", text: bill.billingMonth },
              { type: "text", text: bill.propertyName },
              { type: "text", text: formatInrNumber(amountPaid) },
              { type: "text", text: paymentMode },
              { type: "text", text: receiptNo },
            ],
          },
        ],
      },
    };
  }

  throw new Error(`Unsupported WhatsApp messageType: ${messageType}`);
}
