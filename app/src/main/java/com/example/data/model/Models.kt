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
    data class Error(val message: String, val diagnostics: String = "") : UiState<Nothing>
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

enum class PropertyUnitType(val label: String, val shortLabel: String) {
    RESIDENTIAL_ONLY("Only Residential", "Residential"),
    COMMERCIAL_ONLY("Only Commercial", "Commercial"),
    BOTH("Both", "Residential & Commercial");

    val includesResidential: Boolean
        get() = this != COMMERCIAL_ONLY

    val includesCommercial: Boolean
        get() = this != RESIDENTIAL_ONLY

    val defaultUnitCategory: UnitCategory
        get() = if (this == COMMERCIAL_ONLY) UnitCategory.COMMERCIAL else UnitCategory.RESIDENTIAL

    fun coerceCategory(category: UnitCategory): UnitCategory = when (this) {
        RESIDENTIAL_ONLY -> UnitCategory.RESIDENTIAL
        COMMERCIAL_ONLY -> UnitCategory.COMMERCIAL
        BOTH -> category
    }

    companion object {
        fun fromRaw(raw: String): PropertyUnitType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: BOTH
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

enum class TenantDocumentCategory(val label: String, val shortPrefix: String) {
    AADHAAR("Aadhaar Card", "Aadhaar"),
    TENANT_PHOTO("Tenant Photo", "Photo"),
    ID_PROOF("PAN / ID Proof", "IDProof"),
    AGREEMENT("Agreement", "Agreement"),
    OTHER("Other Document", "Doc");

    companion object {
        fun fromRaw(raw: String): TenantDocumentCategory =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: OTHER
    }
}

data class TenantDocumentItem(
    val id: String,
    val category: TenantDocumentCategory,
    val label: String,
    val fileName: String,
    val mimeType: String,
    val uploadedAtMillis: Long,
    val isLegacyAadhaar: Boolean = false
) {
    val isImage: Boolean
        get() = mimeType.startsWith("image/", ignoreCase = true) ||
            fileName.endsWith(".jpg", ignoreCase = true) ||
            fileName.endsWith(".jpeg", ignoreCase = true) ||
            fileName.endsWith(".png", ignoreCase = true) ||
            fileName.endsWith(".webp", ignoreCase = true)

    val isPdf: Boolean
        get() = mimeType.equals("application/pdf", ignoreCase = true) ||
            fileName.endsWith(".pdf", ignoreCase = true)

    fun serialize(): String {
        val safeId = id.replace("|", "_").take(32)
        val safeLabel = label.replace("|", " ").trim().ifBlank { category.label }.take(60)
        val safeFile = fileName.replace("|", "_").trim().take(120)
        val safeMime = mimeType.replace("|", "").trim().ifBlank { "image/jpeg" }.take(40)
        return listOf(safeId, category.name, safeLabel, safeFile, safeMime, uploadedAtMillis.toString())
            .joinToString("|")
    }

    companion object {
        fun parse(raw: String): TenantDocumentItem? {
            val parts = raw.split("|")
            if (parts.size < 4) return null
            val id = parts[0].trim().ifBlank { return null }
            val category = TenantDocumentCategory.fromRaw(parts[1])
            val label = parts[2].trim().ifBlank { category.label }
            val fileName = parts[3].trim().ifBlank { return null }
            val mimeType = parts.getOrNull(4)?.trim().orEmpty().ifBlank {
                if (fileName.endsWith(".pdf", ignoreCase = true)) "application/pdf" else "image/jpeg"
            }
            val uploadedAt = parts.getOrNull(5)?.trim()?.toLongOrNull() ?: 0L
            return TenantDocumentItem(
                id = id,
                category = category,
                label = label,
                fileName = fileName,
                mimeType = mimeType,
                uploadedAtMillis = uploadedAt
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccountProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val registeredAtMillis: Long = 0L,
    val lastLoginAtMillis: Long = 0L,
    val loginCount: Long = 1L,
    @ServerTimestamp val registeredAt: Timestamp? = null,
    @ServerTimestamp val lastLoginAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveRegisteredAtMillis: Long
        get() = when {
            registeredAtMillis > 0L -> registeredAtMillis
            registeredAt != null -> registeredAt.toDate().time
            createdAt != null -> createdAt.toDate().time
            else -> 0L
        }

    val effectiveLastLoginAtMillis: Long
        get() = when {
            lastLoginAtMillis > 0L -> lastLoginAtMillis
            lastLoginAt != null -> lastLoginAt.toDate().time
            updatedAt != null -> updatedAt.toDate().time
            else -> 0L
        }
}

data class AccountVaultSummary(
    val propertiesCount: Int = 0,
    val unitsCount: Int = 0,
    val cashFlowsCount: Int = 0,
    val expensesCount: Int = 0,
    val pastTenantsCount: Int = 0,
    val maintenanceRequestsCount: Int = 0,
    val monthlyBillsCount: Int = 0
) {
    val totalRecordsCount: Int
        get() = propertiesCount + unitsCount + cashFlowsCount + expensesCount +
            pastTenantsCount + maintenanceRequestsCount + monthlyBillsCount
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
    val propertyUnitType: String = PropertyUnitType.BOTH.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val propertyUnitTypeEnum: PropertyUnitType
        get() = PropertyUnitType.fromRaw(propertyUnitType)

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
    val nextMonthRentIncrease: Long = 0L,
    val rentIncreaseEffectiveMonth: String = "",
    val advanceAmount: Long = 0L,
    val pendingAmount: Long = 0L,
    val depositHeld: Long = 0L,
    val dueLabel: String = "",
    val nextDueLabel: String = "",
    val uscNumber: String = "",
    val eroName: String = "All-India Standard • All India",
    val prevMeterReading: Long = 0L,
    val currMeterReading: Long = 0L,
    val unitsConsumed: Long = 0L,
    val electricityBillAmount: Long = 0L,
    val commonElectricityAmount: Long = 0L,
    val waterBillAmount: Long = 0L,
    val electricityBillPaid: Boolean = false,
    val electricityBillDueDate: String = "",
    val electricityPaymentDetail: String = "",
    val electricityLastUpdatedMillis: Long = 0L,
    val billDispatchStatus: String = BillDispatchStatus.PENDING_SEND.name,
    val billStatusDetail: String = "",
    val idVerified: Boolean = false,
    val autoDebit: Boolean = false,
    val avatarKey: String = "",
    val unitCategory: String = UnitCategory.RESIDENTIAL.name,
    val aadhaarNumber: String = "",
    val aadhaarDocName: String = "",
    val tenantDocuments: List<String> = emptyList(),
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

    val resolvedDocuments: List<TenantDocumentItem>
        get() {
            val parsed = tenantDocuments.mapNotNull { TenantDocumentItem.parse(it) }.toMutableList()
            val legacyName = aadhaarDocName.trim()
            if (legacyName.isNotBlank() && parsed.none { it.fileName == legacyName }) {
                parsed.add(
                    0,
                    TenantDocumentItem(
                        id = "legacy_aadhaar",
                        category = TenantDocumentCategory.AADHAAR,
                        label = "Aadhaar Card",
                        fileName = legacyName,
                        mimeType = if (legacyName.endsWith(".pdf", ignoreCase = true)) "application/pdf" else "image/jpeg",
                        uploadedAtMillis = 0L,
                        isLegacyAadhaar = true
                    )
                )
            }
            return parsed.sortedByDescending { it.uploadedAtMillis }
        }
    val effectiveCommonElectricityForBill: Long
        get() = if (unitCategoryEnum == UnitCategory.RESIDENTIAL) {
            commonElectricityAmount.coerceAtLeast(0L)
        } else {
            0L
        }
    val totalPayableBill: Long get() = monthlyRent + effectiveCommonElectricityForBill + waterBillAmount
    val scheduledNextMonthRent: Long
        get() = (monthlyRent + nextMonthRentIncrease.coerceAtLeast(0L)).coerceIn(0L, 10_000_000L)
    val maintenanceChargeTotal: Long get() = waterBillAmount + effectiveCommonElectricityForBill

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

val DEFAULT_TEMPLATE_VARIABLES_ORDER: List<String> = listOf(
    "tenant_name",
    "billing_month",
    "property_name",
    "rent",
    "electricity",
    "maintenance",
    "previous_balance",
    "total_amount",
    "due_date"
)

val DEFAULT_TEMPLATE_VARIABLE_LABELS: Map<String, String> = mapOf(
    "tenant_name" to "Tenant Name",
    "billing_month" to "Billing Month",
    "property_name" to "Property",
    "rent" to "Monthly Rent",
    "electricity" to "Electricity",
    "maintenance" to "Maintenance",
    "previous_balance" to "Previous Balance",
    "total_amount" to "Total Amount",
    "due_date" to "Due Date"
)

val DEFAULT_TEMPLATE_VARIABLE_DEFAULTS: Map<String, String> = mapOf(
    "tenant_name" to "Tenant",
    "billing_month" to "Current Month",
    "property_name" to "Rental Property",
    "rent" to "0",
    "electricity" to "0",
    "maintenance" to "0",
    "previous_balance" to "0",
    "total_amount" to "0",
    "due_date" to "05th of month"
)

const val DEFAULT_TEMPLATE_CURRENCY_SYMBOL = "₹"
const val DEFAULT_TEMPLATE_GREETING_PREFIX = "Dear"
const val DEFAULT_TEMPLATE_FOOTER_TEXT =
    "Please find your rental bill PDF attached.\n\nThank you.\nRental Management Team."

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
    val templateVariablesOrder: List<String> = DEFAULT_TEMPLATE_VARIABLES_ORDER,
    val templateVariableLabels: Map<String, String> = DEFAULT_TEMPLATE_VARIABLE_LABELS,
    val templateVariableDefaults: Map<String, String> = DEFAULT_TEMPLATE_VARIABLE_DEFAULTS,
    val templateCurrencySymbol: String = DEFAULT_TEMPLATE_CURRENCY_SYMBOL,
    val templateGreetingPrefix: String = DEFAULT_TEMPLATE_GREETING_PREFIX,
    val templateFooterText: String = DEFAULT_TEMPLATE_FOOTER_TEXT,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveFunctionsBaseUrl: String
        get() = functionsBaseUrl.trim().trimEnd('/').ifBlank { DEFAULT_WHATSAPP_FUNCTIONS_BASE_URL }

    val webhookCallbackUrl: String
        get() = "$effectiveFunctionsBaseUrl/whatsappWebhook"

    val effectiveTemplateVariablesOrder: List<String>
        get() = templateVariablesOrder
            .map { it.trim().lowercase(Locale.ENGLISH) }
            .filter { it in DEFAULT_TEMPLATE_VARIABLE_LABELS.keys }
            .distinct()
            .ifEmpty { DEFAULT_TEMPLATE_VARIABLES_ORDER }

    fun effectiveLabelFor(key: String): String =
        templateVariableLabels[key]?.trim()?.takeIf { it.isNotBlank() }
            ?: DEFAULT_TEMPLATE_VARIABLE_LABELS[key]
            ?: key

    fun effectiveDefaultFor(key: String): String =
        templateVariableDefaults[key]?.trim()?.takeIf { it.isNotBlank() }
            ?: DEFAULT_TEMPLATE_VARIABLE_DEFAULTS[key]
            ?: ""

    val effectiveCurrencySymbol: String
        get() = templateCurrencySymbol.trimStart().ifBlank { DEFAULT_TEMPLATE_CURRENCY_SYMBOL }

    val effectiveGreetingPrefix: String
        get() = templateGreetingPrefix.trim().ifBlank { DEFAULT_TEMPLATE_GREETING_PREFIX }

    val effectiveFooterText: String
        get() = templateFooterText.trim().ifBlank { DEFAULT_TEMPLATE_FOOTER_TEXT }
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
        billingMonth: String = property.cycleMonth.ifBlank { currentCycleMonthLabel() },
        billRecord: MonthlyBillRecord? = null
    ): BillBreakdown {
        val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${billRecord?.flatNumber?.ifBlank { null } ?: flat.flatNumber}".trim()
        if (billRecord != null) {
            val resolvedMonth = billRecord.billingMonth.ifBlank { billingMonth }
            val resolvedMonthKey = billRecord.monthKey.ifBlank { normalizeMonthKey(resolvedMonth) }
            val rent = billRecord.monthlyRent.coerceAtLeast(0L)
            val electricity = billRecord.electricityAmount.coerceAtLeast(0L)
            val maintenance = billRecord.maintenanceAmount.coerceAtLeast(0L)
            val previousBalance = billRecord.previousBalance.coerceAtLeast(0L)
            val computedSum = rent + electricity + maintenance + previousBalance
            val total = if (billRecord.totalAmount > 0L) billRecord.totalAmount else computedSum
            val basePropName = billRecord.propertyName.ifBlank { property.name }.trim()
            val propDisplay = if (unitLabel.isNotBlank() && basePropName.contains(unitLabel, ignoreCase = true)) {
                basePropName
            } else {
                "$basePropName ($unitLabel)".trim()
            }
            return BillBreakdown(
                propertyName = propDisplay,
                billingMonth = resolvedMonth,
                monthKey = resolvedMonthKey,
                monthlyRent = rent,
                electricity = electricity,
                maintenance = maintenance,
                previousBalance = previousBalance,
                totalAmount = total,
                dueDate = billRecord.dueDateLabel.ifBlank { resolveDueDateLabel(flat, resolvedMonth) }
            )
        }

        val rent = flat.monthlyRent.coerceAtLeast(0L)
        val electricity = flat.effectiveCommonElectricityForBill
        val maintenance = flat.waterBillAmount.coerceAtLeast(0L)
        val currentCharges = rent + electricity + maintenance
        val effectivePending = flat.effectivePendingAmount.coerceAtLeast(0L)
        val previousBalance = (effectivePending - currentCharges).coerceAtLeast(0L)
        val total = currentCharges + previousBalance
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
     * Resolves a numeric bill amount with admin-configured default fallback when the unit value is 0.
     */
    fun resolveNumericVariableText(
        amount: Long,
        defaultFallback: String
    ): String {
        if (amount > 0L) return formatInrDigits(amount)
        val parsedFallback = defaultFallback.filter { it.isDigit() }.toLongOrNull()
        return if (parsedFallback != null && parsedFallback > 0L) {
            formatInrDigits(parsedFallback)
        } else {
            defaultFallback.trim().ifBlank { "0" }
        }
    }

    /**
     * Resolves ordered Meta WhatsApp template parameter values for a bill using saved admin configuration
     * and the persisted Firestore MonthlyBillRecord when available.
     */
    fun resolveTemplateParameters(
        flat: FlatUnit,
        property: PropertyConfig,
        billingMonth: String = property.cycleMonth.ifBlank { currentCycleMonthLabel() },
        config: WhatsAppAutomationConfig = WhatsAppAutomationConfig(),
        billRecord: MonthlyBillRecord? = null
    ): List<Pair<String, String>> {
        val b = computeBreakdown(flat, property, billingMonth, billRecord)
        val fallbackRent = config.effectiveDefaultFor("rent")
        val fallbackElec = config.effectiveDefaultFor("electricity")
        val fallbackMaint = config.effectiveDefaultFor("maintenance")
        val fallbackPrev = config.effectiveDefaultFor("previous_balance")
        val fallbackTotal = config.effectiveDefaultFor("total_amount")
        val tenantDisplay = billRecord?.tenantName?.trim()?.ifBlank { null }
            ?: flat.tenantName.trim().ifBlank { config.effectiveDefaultFor("tenant_name") }

        val valueMap = mapOf(
            "tenant_name" to tenantDisplay,
            "billing_month" to b.billingMonth.trim().ifBlank { config.effectiveDefaultFor("billing_month") },
            "property_name" to b.propertyName.trim().ifBlank { config.effectiveDefaultFor("property_name") },
            "rent" to resolveNumericVariableText(b.monthlyRent, fallbackRent),
            "electricity" to resolveNumericVariableText(b.electricity, fallbackElec),
            "maintenance" to resolveNumericVariableText(b.maintenance, fallbackMaint),
            "previous_balance" to resolveNumericVariableText(b.previousBalance, fallbackPrev),
            "total_amount" to resolveNumericVariableText(b.totalAmount, fallbackTotal),
            "due_date" to b.dueDate.trim().ifBlank { config.effectiveDefaultFor("due_date") }
        )

        return config.effectiveTemplateVariablesOrder.map { key ->
            key to (valueMap[key] ?: config.effectiveDefaultFor(key))
        }
    }

    /**
     * Builds the WhatsApp bill preview message using admin-configured template variables,
     * labels, fallback defaults, currency symbol, greeting, and footer.
     */
    fun buildOfficialWhatsAppBillMessage(
        flat: FlatUnit,
        property: PropertyConfig,
        billingMonth: String = property.cycleMonth.ifBlank { currentCycleMonthLabel() },
        config: WhatsAppAutomationConfig = WhatsAppAutomationConfig(),
        billRecord: MonthlyBillRecord? = null
    ): String {
        val params = resolveTemplateParameters(flat, property, billingMonth, config, billRecord).toMap()
        val enabledKeys = config.effectiveTemplateVariablesOrder
        val currency = config.effectiveCurrencySymbol
        val greeting = config.effectiveGreetingPrefix
        val tenantDisplay = params["tenant_name"]
            ?: billRecord?.tenantName?.ifBlank { null }
            ?: flat.tenantName.ifBlank { config.effectiveDefaultFor("tenant_name") }
        val monthDisplay = params["billing_month"]
            ?: billRecord?.billingMonth?.ifBlank { null }
            ?: billingMonth.ifBlank { config.effectiveDefaultFor("billing_month") }

        val currencyKeys = setOf("rent", "electricity", "maintenance", "previous_balance", "total_amount")
        val chargeLineKeys = enabledKeys.filter { it in setOf("rent", "electricity", "maintenance", "previous_balance") }

        return buildString {
            appendLine("$greeting $tenantDisplay,")
            appendLine()
            appendLine("Your rental bill for $monthDisplay is ready.")
            if ("property_name" in enabledKeys) {
                appendLine()
                appendLine("${config.effectiveLabelFor("property_name")}: ${params["property_name"].orEmpty()}")
            }
            if (chargeLineKeys.isNotEmpty()) {
                appendLine()
                chargeLineKeys.forEach { key ->
                    val label = config.effectiveLabelFor(key)
                    val value = params[key].orEmpty()
                    val formattedVal = if (key in currencyKeys) "$currency$value" else value
                    appendLine("$label: $formattedVal")
                }
            }
            if ("total_amount" in enabledKeys) {
                appendLine()
                appendLine("${config.effectiveLabelFor("total_amount")}: $currency${params["total_amount"].orEmpty()}")
            }
            if ("due_date" in enabledKeys) {
                appendLine()
                appendLine("${config.effectiveLabelFor("due_date")}: ${params["due_date"].orEmpty()}")
            }
            appendLine()
            append(config.effectiveFooterText)
        }
    }

    data class RenderedWhatsAppPreview(
        val messageType: WhatsAppMessageType,
        val templateName: String,
        val languageCode: String,
        val messageBody: String,
        val pdfFileName: String?,
        val resolvedParameters: List<Pair<String, String>>,
        val recipientDisplay: String,
        val isTestMode: Boolean,
        val isEligible: Boolean,
        val eligibilityReason: String,
        val hasSavedBillRecord: Boolean = false,
        val billId: String = "",
        val billGeneratedAtMillis: Long = 0L,
        val totalAmount: Long = 0L,
        val isPaid: Boolean = false
    )

    /**
     * Dynamically renders any official WhatsApp template (Monthly PDF Bill, Payment Reminder,
     * Overdue Reminder, or Payment Confirmation) using real tenant Firestore data, persisted
     * MonthlyBillRecord data (when generated), and saved admin template configuration.
     */
    fun buildMessagePreviewForType(
        flat: FlatUnit,
        property: PropertyConfig,
        billingMonth: String = property.cycleMonth.ifBlank { currentCycleMonthLabel() },
        messageType: WhatsAppMessageType = WhatsAppMessageType.MONTHLY_BILL,
        config: WhatsAppAutomationConfig = WhatsAppAutomationConfig(),
        billRecord: MonthlyBillRecord? = null
    ): RenderedWhatsAppPreview {
        val b = computeBreakdown(flat, property, billingMonth, billRecord)
        val currency = config.effectiveCurrencySymbol
        val greeting = config.effectiveGreetingPrefix
        val tenantDisplay = billRecord?.tenantName?.trim()?.ifBlank { null }
            ?: flat.tenantName.trim().ifBlank { config.effectiveDefaultFor("tenant_name") }
        val isSettled = (billRecord?.paid == true) || flat.isRentSettled
        val outstanding = when {
            isSettled -> 0L
            billRecord != null && billRecord.totalAmount > 0L -> billRecord.totalAmount
            flat.effectivePendingAmount > 0L -> flat.effectivePendingAmount
            else -> b.totalAmount
        }
        val outstandingText = formatInrDigits(outstanding)

        val tenantPhoneValid = flat.validatedWhatsAppE164
        val testPhoneValid = normalizeToE164OrNull(config.testPhoneNumber, "+91")
        val recipientDisplay = when {
            config.testMode && testPhoneValid != null -> "TEST → $testPhoneValid"
            config.testMode -> "TEST MODE (set test phone in Settings)"
            tenantPhoneValid != null -> tenantPhoneValid
            else -> flat.effectiveWhatsAppNumberRaw.ifBlank { "No valid WhatsApp number" }
        }

        val (isEligible, eligibilityReason) = when {
            flat.flatStatusEnum == FlatStatus.VACANT || flat.tenantName.isBlank() ->
                false to "Unit is vacant"
            !flat.whatsappOptIn ->
                false to "Tenant consent opt-in is OFF"
            !flat.whatsappNotificationsEnabled ->
                false to "WhatsApp notifications disabled for this tenant"
            tenantPhoneValid == null ->
                false to "Invalid or missing tenant WhatsApp number"
            config.testMode && testPhoneValid == null ->
                false to "Set a valid Meta test phone in Settings"
            messageType == WhatsAppMessageType.MONTHLY_BILL && !flat.whatsappSendBills ->
                false to "Monthly bill alerts disabled for this tenant"
            (messageType == WhatsAppMessageType.PAYMENT_REMINDER ||
                messageType == WhatsAppMessageType.OVERDUE_REMINDER) && isSettled ->
                false to "Payment already confirmed — reminders are blocked"
            (messageType == WhatsAppMessageType.PAYMENT_REMINDER ||
                messageType == WhatsAppMessageType.OVERDUE_REMINDER) && !flat.whatsappSendReminders ->
                false to "Payment reminders disabled for this tenant"
            messageType == WhatsAppMessageType.PAYMENT_CONFIRMATION && !flat.whatsappSendReceipts ->
                false to "Payment receipts disabled for this tenant"
            else -> true to "Ready to send via Meta Cloud API"
        }

        val safeUnitSlug = (billRecord?.flatNumber?.ifBlank { null } ?: flat.flatNumber)
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .ifBlank { "Unit" }
        val lang = config.templateLanguageCode.ifBlank { "en" }
        val hasSavedBill = billRecord != null
        val savedBillId = billRecord?.id.orEmpty()
        val savedGeneratedAt = billRecord?.generatedAtMillis ?: 0L

        return when (messageType) {
            WhatsAppMessageType.MONTHLY_BILL -> {
                val orderedParams = resolveTemplateParameters(flat, property, billingMonth, config, billRecord)
                    .map { (key, value) -> config.effectiveLabelFor(key) to value }
                val resolvedPdfName = billRecord?.pdfFileName?.ifBlank { null }
                    ?: "RentBill_${b.monthKey}_$safeUnitSlug.pdf"
                RenderedWhatsAppPreview(
                    messageType = messageType,
                    templateName = config.billTemplateName.ifBlank { "rental_monthly_bill_pdf" },
                    languageCode = lang,
                    messageBody = buildOfficialWhatsAppBillMessage(flat, property, billingMonth, config, billRecord),
                    pdfFileName = resolvedPdfName,
                    resolvedParameters = orderedParams,
                    recipientDisplay = recipientDisplay,
                    isTestMode = config.testMode,
                    isEligible = isEligible,
                    eligibilityReason = eligibilityReason,
                    hasSavedBillRecord = hasSavedBill,
                    billId = savedBillId,
                    billGeneratedAtMillis = savedGeneratedAt,
                    totalAmount = b.totalAmount,
                    isPaid = isSettled
                )
            }

            WhatsAppMessageType.PAYMENT_REMINDER -> {
                val body = buildString {
                    appendLine("$greeting $tenantDisplay,")
                    appendLine()
                    appendLine("This is a friendly reminder that your rental payment for ${b.billingMonth} is pending.")
                    appendLine()
                    appendLine("${config.effectiveLabelFor("property_name")}: ${b.propertyName}")
                    appendLine("Outstanding Amount: $currency$outstandingText")
                    appendLine("${config.effectiveLabelFor("due_date")}: ${b.dueDate}")
                    appendLine()
                    appendLine("Kindly clear the dues before the due date. Please ignore if already paid.")
                    appendLine()
                    append("Thank you.\nRental Management Team.")
                }
                RenderedWhatsAppPreview(
                    messageType = messageType,
                    templateName = config.reminderTemplateName.ifBlank { "rental_payment_reminder" },
                    languageCode = lang,
                    messageBody = body,
                    pdfFileName = null,
                    resolvedParameters = listOf(
                        config.effectiveLabelFor("tenant_name") to tenantDisplay,
                        config.effectiveLabelFor("billing_month") to b.billingMonth,
                        config.effectiveLabelFor("property_name") to b.propertyName,
                        "Outstanding Amount" to outstandingText,
                        config.effectiveLabelFor("due_date") to b.dueDate
                    ),
                    recipientDisplay = recipientDisplay,
                    isTestMode = config.testMode,
                    isEligible = isEligible,
                    eligibilityReason = eligibilityReason,
                    hasSavedBillRecord = hasSavedBill,
                    billId = savedBillId,
                    billGeneratedAtMillis = savedGeneratedAt,
                    totalAmount = b.totalAmount,
                    isPaid = isSettled
                )
            }

            WhatsAppMessageType.OVERDUE_REMINDER -> {
                val body = buildString {
                    appendLine("$greeting $tenantDisplay,")
                    appendLine()
                    appendLine("Your rental payment for ${b.billingMonth} is now overdue.")
                    appendLine()
                    appendLine("${config.effectiveLabelFor("property_name")}: ${b.propertyName}")
                    appendLine("Overdue Balance: $currency$outstandingText")
                    appendLine("Original ${config.effectiveLabelFor("due_date")}: ${b.dueDate}")
                    appendLine()
                    appendLine("Please settle the outstanding balance at the earliest to avoid late fees.")
                    appendLine()
                    append("Thank you.\nRental Management Team.")
                }
                RenderedWhatsAppPreview(
                    messageType = messageType,
                    templateName = config.overdueTemplateName.ifBlank { "rental_overdue_reminder" },
                    languageCode = lang,
                    messageBody = body,
                    pdfFileName = null,
                    resolvedParameters = listOf(
                        config.effectiveLabelFor("tenant_name") to tenantDisplay,
                        config.effectiveLabelFor("billing_month") to b.billingMonth,
                        config.effectiveLabelFor("property_name") to b.propertyName,
                        "Overdue Balance" to outstandingText,
                        config.effectiveLabelFor("due_date") to b.dueDate
                    ),
                    recipientDisplay = recipientDisplay,
                    isTestMode = config.testMode,
                    isEligible = isEligible,
                    eligibilityReason = eligibilityReason,
                    hasSavedBillRecord = hasSavedBill,
                    billId = savedBillId,
                    billGeneratedAtMillis = savedGeneratedAt,
                    totalAmount = b.totalAmount,
                    isPaid = isSettled
                )
            }

            WhatsAppMessageType.PAYMENT_CONFIRMATION -> {
                val paidDisplay = formatInrDigits(b.totalAmount)
                val receiptRef = "RL-${b.monthKey}"
                val body = buildString {
                    appendLine("$greeting $tenantDisplay,")
                    appendLine()
                    appendLine("We have received your rental payment for ${b.billingMonth}. Thank you!")
                    appendLine()
                    appendLine("${config.effectiveLabelFor("property_name")}: ${b.propertyName}")
                    appendLine("Amount Paid: $currency$paidDisplay")
                    appendLine("Payment Mode: UPI")
                    appendLine("Receipt Ref: $receiptRef")
                    appendLine()
                    append("Thank you.\nRental Management Team.")
                }
                RenderedWhatsAppPreview(
                    messageType = messageType,
                    templateName = config.confirmationTemplateName.ifBlank { "rental_payment_confirmation" },
                    languageCode = lang,
                    messageBody = body,
                    pdfFileName = null,
                    resolvedParameters = listOf(
                        config.effectiveLabelFor("tenant_name") to tenantDisplay,
                        config.effectiveLabelFor("billing_month") to b.billingMonth,
                        config.effectiveLabelFor("property_name") to b.propertyName,
                        "Amount Paid" to paidDisplay,
                        "Payment Mode" to "UPI",
                        "Receipt Ref" to receiptRef
                    ),
                    recipientDisplay = recipientDisplay,
                    isTestMode = config.testMode,
                    isEligible = isEligible,
                    eligibilityReason = eligibilityReason,
                    hasSavedBillRecord = hasSavedBill,
                    billId = savedBillId,
                    billGeneratedAtMillis = savedGeneratedAt,
                    totalAmount = b.totalAmount,
                    isPaid = isSettled
                )
            }
        }
    }
}
