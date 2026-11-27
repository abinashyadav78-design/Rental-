package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun currentCycleMonthLabel(): String =
    SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date())

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class FlatStatus(val label: String) {
    ADVANCE("Advance"),
    PENDING("Pending"),
    VACANT("Vacant"),
    PAID("Paid");

    companion object {
        fun fromRaw(raw: String): FlatStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class UnitCategory(val label: String, val unitPrefix: String) {
    RESIDENTIAL("Residential", "Flat"),
    COMMERCIAL("Commercial Shops", "Shop");

    companion object {
        fun fromRaw(raw: String): UnitCategory =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: RESIDENTIAL
    }
}

enum class BillDispatchStatus(val label: String) {
    PENDING_SEND("Pending Send"),
    DELIVERED("Delivered"),
    UNOPENED("Unopened"),
    PAID("Paid");

    companion object {
        fun fromRaw(raw: String): BillDispatchStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING_SEND
    }
}

enum class ExpenseCategory(val label: String) {
    UTILITIES("Utilities"),
    MAINTENANCE("Maintenance"),
    STAFF("Staff"),
    MISCELLANEOUS("Miscellaneous");

    companion object {
        fun fromRaw(raw: String): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: MISCELLANEOUS
    }
}

enum class MaintenanceCategory(val label: String) {
    PLUMBING("Plumbing"),
    ELECTRICAL("Electrical"),
    APPLIANCE("Appliance"),
    CARPENTRY("Carpentry"),
    GENERAL("General");

    companion object {
        fun fromRaw(raw: String): MaintenanceCategory =
            entries.firstOrNull { it.name == raw } ?: GENERAL
    }
}

enum class MaintenancePriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    companion object {
        fun fromRaw(raw: String): MaintenancePriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

enum class MaintenanceStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String): MaintenanceStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class CommonBillTargetScope(val label: String, val unitWordPlural: String) {
    ALL("All Units", "units"),
    RESIDENTIAL("Residential Only", "residential flats"),
    COMMERCIAL("Commercial Only", "commercial shops");

    companion object {
        fun fromRaw(raw: String): CommonBillTargetScope =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}

@Keep
@IgnoreExtraProperties
data class PropertyConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "My Property",
    val subTitle: String = "Primary Building",
    val address: String = "Tap to configure property & targets",
    val cycleMonth: String = currentCycleMonthLabel(),
    val monthlyBudget: Long = 0L,
    val rentTarget: Long = 0L,
    val autoDispatchEnabled: Boolean = true,
    val slabAlertEnabled: Boolean = true,
    val unitAlertThreshold: Long = 250L,
    val whatsappApiActive: Boolean = true,
    val smsGatewayActive: Boolean = true,
    val tsspdclSyncActive: Boolean = true,
    val lastSyncLabel: String = "Not synced yet",
    val upiId: String = "",
    val commonCurrentBillTotal: Long = 0L,
    val commonCurrentBillSplitEqual: Boolean = true,
    val commonCurrentBillTargetScope: String = CommonBillTargetScope.ALL.name,
    val electricityState: String = "",
    val electricityBoardId: String = "",
    val commonMeterConsumerNo: String = "",
    val autoDispatchDay: Int = 1,
    val autoDispatchMonth: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val commonBillScopeEnum: CommonBillTargetScope
        get() = CommonBillTargetScope.fromRaw(commonCurrentBillTargetScope)

    val effectiveAutoDispatchDay: Int
        get() = autoDispatchDay.coerceIn(1, 31)

    val effectiveAutoDispatchMonth: String
        get() = autoDispatchMonth.trim().ifBlank { cycleMonth.ifBlank { currentCycleMonthLabel() } }

    val autoDispatchDayOrdinal: String
        get() = formatOrdinalDay(effectiveAutoDispatchDay)
}

fun formatOrdinalDay(day: Int): String {
    val safeDay = day.coerceIn(1, 31)
    val suffix = when {
        safeDay in 11..13 -> "th"
        safeDay % 10 == 1 -> "st"
        safeDay % 10 == 2 -> "nd"
        safeDay % 10 == 3 -> "rd"
        else -> "th"
    }
    return "$safeDay$suffix"
}

@Keep
@IgnoreExtraProperties
data class FlatUnit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val flatNumber: String = "",
    val unitSubtitle: String = "",
    val tenantName: String = "",
    val tenantPhone: String = "",
    val status: String = FlatStatus.PENDING.name,
    val monthlyRent: Long = 0L,
    val advanceAmount: Long = 0L,
    val pendingAmount: Long = 0L,
    val depositHeld: Long = 0L,
    val dueLabel: String = "",
    val nextDueLabel: String = "",
    val uscNumber: String = "",
    val eroName: String = "All-India BBPS • All India",
    val prevMeterReading: Long = 0L,
    val currMeterReading: Long = 0L,
    val unitsConsumed: Long = 0L,
    val electricityBillAmount: Long = 0L,
    val commonElectricityAmount: Long = 0L,
    val waterBillAmount: Long = 0L,
    val billDispatchStatus: String = BillDispatchStatus.PENDING_SEND.name,
    val billStatusDetail: String = "",
    val idVerified: Boolean = false,
    val autoDebit: Boolean = false,
    val avatarKey: String = "",
    val unitCategory: String = UnitCategory.RESIDENTIAL.name,
    val aadhaarNumber: String = "",
    val aadhaarDocName: String = "",
    val rentalAgreementName: String = "",
    val tenantUpiId: String = "",
    val paymentSenderName: String = "",
    val whatsappCountryCode: String = "+91",
    val whatsappNumber: String = "",
    val whatsappOptIn: Boolean = false,
    val whatsappNotificationsEnabled: Boolean = false,
    val whatsappSendBills: Boolean = true,
    val whatsappSendReminders: Boolean = true,
    val whatsappSendReceipts: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val flatStatusEnum: FlatStatus get() = FlatStatus.fromRaw(status)
    val unitCategoryEnum: UnitCategory get() = UnitCategory.fromRaw(unitCategory)
    val dispatchStatusEnum: BillDispatchStatus get() = BillDispatchStatus.fromRaw(billDispatchStatus)
    val totalPayableBill: Long get() = monthlyRent + electricityBillAmount + commonElectricityAmount + waterBillAmount
    val maintenanceChargeTotal: Long get() = waterBillAmount + commonElectricityAmount

    val effectiveWhatsAppNumberRaw: String
        get() = whatsappNumber.trim().ifBlank { tenantPhone.trim() }

    val validatedWhatsAppE164: String?
        get() = WhatsAppBillingFormatter.normalizeToE164OrNull(
            rawNumber = effectiveWhatsAppNumberRaw,
            countryCode = whatsappCountryCode
        )

    val isWhatsAppEligibleForBills: Boolean
        get() = flatStatusEnum != FlatStatus.VACANT &&
            tenantName.isNotBlank() &&
            whatsappOptIn &&
            whatsappNotificationsEnabled &&
            whatsappSendBills &&
            validatedWhatsAppE164 != null

    val isWhatsAppEligibleForReminders: Boolean
        get() = flatStatusEnum != FlatStatus.VACANT &&
            tenantName.isNotBlank() &&
            !isRentSettled &&
            whatsappOptIn &&
            whatsappNotificationsEnabled &&
            whatsappSendReminders &&
            validatedWhatsAppE164 != null

    /**
     * Detects legacy occupied units that were previously auto-saved as PAID with pendingAmount = 0
     * and dueLabel = "Cycle <day> • Active" even though no rent payment was ever collected.
     */
    val isUnpaidLegacyAutoActive: Boolean
        get() = flatStatusEnum != FlatStatus.VACANT &&
            pendingAmount <= 0L &&
            advanceAmount <= 0L &&
            dispatchStatusEnum != BillDispatchStatus.PAID &&
            dueLabel.contains("Active", ignoreCase = true) &&
            !dueLabel.startsWith("Settled", ignoreCase = true) &&
            !dueLabel.startsWith("Paid", ignoreCase = true) &&
            !dueLabel.startsWith("Covered by Advance", ignoreCase = true)

    /**
     * True ONLY when an occupied unit's rent for the cycle has actually been received
     * (manually marked received, auto-synced via UPI, or covered by advance credit).
     */
    val isRentSettled: Boolean
        get() {
            if (flatStatusEnum == FlatStatus.VACANT) return false
            if (pendingAmount > 0L) return false
            if (isUnpaidLegacyAutoActive) return false
            return flatStatusEnum == FlatStatus.PAID ||
                flatStatusEnum == FlatStatus.ADVANCE ||
                dispatchStatusEnum == BillDispatchStatus.PAID ||
                dueLabel.startsWith("Settled", ignoreCase = true) ||
                dueLabel.startsWith("Paid", ignoreCase = true) ||
                dueLabel.startsWith("Covered by Advance", ignoreCase = true)
        }

    /**
     * Authoritative pending due amount for occupied units: returns 0 when vacant or settled,
     * stored pendingAmount when > 0, or totalPayableBill when unsettled with 0 stored pending.
     */
    val effectivePendingAmount: Long
        get() = when {
            flatStatusEnum == FlatStatus.VACANT -> 0L
            isRentSettled -> 0L
            pendingAmount > 0L -> pendingAmount
            else -> totalPayableBill.coerceAtLeast(0L)
        }
}

@Keep
@IgnoreExtraProperties
data class ExpenseEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val title: String = "",
    val vendorName: String = "",
    val tagLabel: String = "",
    val category: String = ExpenseCategory.MISCELLANEOUS.name,
    val amount: Long = 0L,
    val dateLabel: String = "",
    val sortOrderMillis: Long = 0L,
    val paymentMode: String = "UPI",
    val statusBadge: String = "",
    val attachmentName: String = "",
    val receiptVerified: Boolean = false,
    val cycleMonth: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: ExpenseCategory get() = ExpenseCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class CashFlowEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val title: String = "",
    val categoryBadge: String = "",
    val timeLabel: String = "",
    val amount: Long = 0L,
    val inflow: Boolean = true,
    val proofLabel: String = "",
    val sortOrderMillis: Long = 0L,
    val cycleMonth: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PastTenantRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val flatId: String = "",
    val flatNumber: String = "",
    val tenantName: String = "",
    val tenantPhone: String = "",
    val monthlyRent: Long = 0L,
    val depositHeld: Long = 0L,
    val pendingDeducted: Long = 0L,
    val netRefund: Long = 0L,
    val vacatedDateLabel: String = "",
    val nocIssued: Boolean = true,
    val sortOrderMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MaintenanceRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val flatId: String = "",
    val unitLabel: String = "Common Area",
    val title: String = "",
    val description: String = "",
    val category: String = MaintenanceCategory.GENERAL.name,
    val priority: String = MaintenancePriority.MEDIUM.name,
    val status: String = MaintenanceStatus.OPEN.name,
    val assignedVendor: String = "",
    val estimatedCost: Long = 0L,
    val resolutionNotes: String = "",
    val reportedDateLabel: String = "",
    val resolvedDateLabel: String = "",
    val sortOrderMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: MaintenanceCategory get() = MaintenanceCategory.fromRaw(category)
    val priorityEnum: MaintenancePriority get() = MaintenancePriority.fromRaw(priority)
    val statusEnum: MaintenanceStatus get() = MaintenanceStatus.fromRaw(status)
    val isResolved: Boolean get() = statusEnum == MaintenanceStatus.RESOLVED
}

enum class WhatsAppMessageType(val label: String) {
    MONTHLY_BILL("Monthly PDF Bill"),
    PAYMENT_REMINDER("Payment Reminder"),
    OVERDUE_REMINDER("Overdue Reminder"),
    PAYMENT_CONFIRMATION("Payment Receipt");

    companion object {
        fun fromRaw(raw: String): WhatsAppMessageType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: MONTHLY_BILL
    }
}

enum class WhatsAppDeliveryStatus(val label: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    SENT("Sent"),
    DELIVERED("Delivered"),
    READ("Read"),
    FAILED("Failed");

    companion object {
        fun fromRaw(raw: String): WhatsAppDeliveryStatus =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: PENDING
    }
}

const val DEFAULT_WHATSAPP_FUNCTIONS_BASE_URL =
    "https://asia-south1-gen-lang-client-0948872089.cloudfunctions.net"

@Keep
@IgnoreExtraProperties
data class WhatsAppAutomationConfig(
    @DocumentId val id: String = "settings",
    val userId: String = "",
    val automationEnabled: Boolean = false,
    val timezone: String = "Asia/Kolkata",
    val billGenerationDay: Int = 1,
    val billSendDay: Int = 3,
    val paymentReminderDay: Int = 5,
    val overdueReminderDay: Int = 10,
    val testMode: Boolean = true,
    val testPhoneNumber: String = "",
    val billTemplateName: String = "rental_monthly_bill_pdf",
    val reminderTemplateName: String = "rental_payment_reminder",
    val overdueTemplateName: String = "rental_overdue_reminder",
    val confirmationTemplateName: String = "rental_payment_confirmation",
    val templateLanguageCode: String = "en",
    val functionsBaseUrl: String = DEFAULT_WHATSAPP_FUNCTIONS_BASE_URL,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveFunctionsBaseUrl: String
        get() = functionsBaseUrl.trim().trimEnd('/').ifBlank { DEFAULT_WHATSAPP_FUNCTIONS_BASE_URL }

    val webhookCallbackUrl: String
        get() = "$effectiveFunctionsBaseUrl/whatsappWebhook"
}

@Keep
@IgnoreExtraProperties
data class MonthlyBillRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val propertyName: String = "",
    val flatId: String = "",
    val flatNumber: String = "",
    val tenantName: String = "",
    val billingMonth: String = "",
    val monthKey: String = "",
    val monthlyRent: Long = 0L,
    val electricityAmount: Long = 0L,
    val maintenanceAmount: Long = 0L,
    val previousBalance: Long = 0L,
    val totalAmount: Long = 0L,
    val dueDateLabel: String = "",
    val paid: Boolean = false,
    val pdfFileName: String = "",
    val storagePath: String = "",
    val generatedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WhatsAppMessageLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val propertyId: String = "",
    val propertyName: String = "",
    val flatId: String = "",
    val flatNumber: String = "",
    val tenantName: String = "",
    val mobileNumber: String = "",
    val billingMonth: String = "",
    val monthKey: String = "",
    val billId: String = "",
    val billAmount: Long = 0L,
    val messageType: String = WhatsAppMessageType.MONTHLY_BILL.name,
    val status: String = WhatsAppDeliveryStatus.PENDING.name,
    val whatsappMessageId: String = "",
    val mediaId: String = "",
    val pdfFileName: String = "",
    val templateName: String = "",
    val idempotencyKey: String = "",
    val retryCount: Int = 0,
    val errorCode: String = "",
    val errorMessage: String = "",
    val isTestMessage: Boolean = false,
    val sentAtMillis: Long = 0L,
    val deliveredAtMillis: Long = 0L,
    val readAtMillis: Long = 0L,
    val failedAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val messageTypeEnum: WhatsAppMessageType get() = WhatsAppMessageType.fromRaw(messageType)
    val deliveryStatusEnum: WhatsAppDeliveryStatus get() = WhatsAppDeliveryStatus.fromRaw(status)
}

/**
 * Shared WhatsApp phone validator, bill breakdown helper, and exact Section 7
 * message preview builder matching the server-side Firebase Cloud Functions.
 */
object WhatsAppBillingFormatter {

    data class PhoneValidationResult(
        val valid: Boolean,
        val e164: String = "",
        val errorMessage: String = ""
    )

    data class BillBreakdown(
        val propertyName: String,
        val billingMonth: String,
        val monthKey: String,
        val monthlyRent: Long,
        val electricity: Long,
        val maintenance: Long,
        val previousBalance: Long,
        val totalAmount: Long,
        val dueDate: String
    )

    fun normalizeCountryCode(rawCode: String): String {
        val digits = rawCode.filter { it.isDigit() }.take(4)
        return if (digits.isBlank()) "+91" else "+$digits"
    }

    fun validatePhone(rawNumber: String, countryCode: String = "+91"): PhoneValidationResult {
        val trimmed = rawNumber.trim()
        if (trimmed.isBlank()) {
            return PhoneValidationResult(false, errorMessage = "Enter WhatsApp mobile number")
        }
        val ccDigits = countryCode.filter { it.isDigit() }.ifBlank { "91" }
        var digits = trimmed.filter { it.isDigit() }
        if (digits.startsWith("0") && digits.length == 11) {
            digits = digits.drop(1)
        }
        if (digits.length == 10) {
            digits = "$ccDigits$digits"
        } else if (!trimmed.startsWith("+") && !digits.startsWith(ccDigits) && digits.length in 7..10) {
            digits = "$ccDigits$digits"
        }

        if (digits.length !in 10..15) {
            return PhoneValidationResult(false, errorMessage = "Enter a valid 10–15 digit WhatsApp number")
        }
        if (digits.startsWith("91") && digits.length == 12) {
            val firstLocal = digits[2]
            if (firstLocal !in '6'..'9') {
                return PhoneValidationResult(false, errorMessage = "Indian mobile number must start with 6–9")
            }
        }
        return PhoneValidationResult(true, e164 = "+$digits")
    }

    fun normalizeToE164OrNull(rawNumber: String, countryCode: String = "+91"): String? {
        val result = validatePhone(rawNumber, countryCode)
        return if (result.valid) result.e164 else null
    }

    fun formatInrDigits(amount: Long): String {
        val safe = amount.coerceAtLeast(0L)
        val raw = safe.toString()
        if (raw.length <= 3) return raw
        val lastThree = raw.takeLast(3)
        val rest = raw.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRest,$lastThree"
    }

    fun normalizeMonthKey(billingMonth: String): String {
        val trimmed = billingMonth.trim()
        val isoRegex = Regex("^(\\d{4})-(\\d{2})$")
        isoRegex.matchEntire(trimmed)?.let { return trimmed }

        val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
        val textRegex = Regex("^([A-Za-z]{3,9})\\s+(\\d{4})$")
        textRegex.matchEntire(trimmed)?.let { match ->
            val idx = months.indexOf(match.groupValues[1].take(3).lowercase(Locale.ENGLISH))
            if (idx >= 0) {
                val monthNum = (idx + 1).toString().padStart(2, '0')
                return "${match.groupValues[2]}-$monthNum"
            }
        }
        return SimpleDateFormat("yyyy-MM", Locale.ENGLISH).format(Date())
    }

    fun resolveDueDateLabel(flat: FlatUnit, billingMonth: String): String {
        val dayMatch = Regex("(\\d{1,2})").find(flat.nextDueLabel)
        val day = dayMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 28) ?: 5
        val dayStr = day.toString().padStart(2, '0')
        return "$dayStr $billingMonth"
    }

    fun computeBreakdown(
        flat: FlatUnit,
        property: PropertyConfig,
        billingMonth: String = property.cycleMonth.ifBlank { currentCycleMonthLabel() }
    ): BillBreakdown {
        val rent = flat.monthlyRent.coerceAtLeast(0L)
        val electricity = flat.electricityBillAmount.coerceAtLeast(0L)
        val maintenance = (flat.waterBillAmount + flat.commonElectricityAmount).coerceAtLeast(0L)
        val currentCharges = rent + electricity + maintenance
        val effectivePending = flat.effectivePendingAmount.coerceAtLeast(0L)
        val previousBalance = (effectivePending - currentCharges).coerceAtLeast(0L)
        val total = currentCharges + previousBalance
        val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}".trim()
        val propDisplay = "${property.name} ($unitLabel)".trim()
        return BillBreakdown(
            propertyName = propDisplay,
            billingMonth = billingMonth,
            monthKey = normalizeMonthKey(billingMonth),
            monthlyRent = rent,
            electricity = electricity,
            maintenance = maintenance,
            previousBalance = previousBalance,
            totalAmount = total,
            dueDate = resolveDueDateLabel(flat, billingMonth)
        )
    }

    /**
     * Exact Section 7 WhatsApp Message Template preview.
     */
    fun buildOfficialWhatsAppBillMessage(
        flat: FlatUnit,
        property: PropertyConfig,
        billingMonth: String = property.cycleMonth.ifBlank { currentCycleMonthLabel() }
    ): String {
        val b = computeBreakdown(flat, property, billingMonth)
        return buildString {
            appendLine("Dear ${flat.tenantName.ifBlank { "Tenant" }},")
            appendLine()
            appendLine("Your rental bill for ${b.billingMonth} is ready.")
            appendLine()
            appendLine("Property: ${b.propertyName}")
            appendLine()
            appendLine("Monthly Rent: ₹${formatInrDigits(b.monthlyRent)}")
            appendLine("Electricity: ₹${formatInrDigits(b.electricity)}")
            appendLine("Maintenance: ₹${formatInrDigits(b.maintenance)}")
            appendLine("Previous Balance: ₹${formatInrDigits(b.previousBalance)}")
            appendLine()
            appendLine("Total Amount: ₹${formatInrDigits(b.totalAmount)}")
            appendLine()
            appendLine("Due Date: ${b.dueDate}")
            appendLine()
            appendLine("Please find your rental bill PDF attached.")
            appendLine()
            appendLine("Thank you.")
            append("Rental Management Team.")
        }
    }
}
