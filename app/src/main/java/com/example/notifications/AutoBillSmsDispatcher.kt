package com.example.notifications

import android.content.Context
import com.example.data.model.BillDispatchStatus
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig

sealed class AutoSmsSingleResult {
    data class Sent(val phone: String) : AutoSmsSingleResult()
    data object PermissionMissing : AutoSmsSingleResult()
    data object MissingPhone : AutoSmsSingleResult()
    data object Unavailable : AutoSmsSingleResult()
    data class Failed(val reason: String) : AutoSmsSingleResult()
}

data class AutoSmsBatchResult(
    val sentFlats: List<Pair<FlatUnit, String>> = emptyList(),
    val skippedNoPhoneCount: Int = 0,
    val failedCount: Int = 0,
    val firstFailureReason: String? = null,
    val permissionMissing: Boolean = false,
    val telephonyUnavailable: Boolean = false
)

/**
 * Play Store compliant SMS phone normalization and bill snapshot helper.
 *
 * Direct background SMS via `SEND_SMS` is intentionally disabled to comply with Google Play's
 * SMS/Call Log permissions policy; SMS bills, welcome messages, and reminders are opened in the
 * user's default SMS app via zero-permission `ACTION_SENDTO` (`smsto:`) intents in
 * [com.example.util.PlatformActions].
 */
object AutoBillSmsDispatcher {

    fun hasSendSmsPermission(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = false

    fun canSendAutoSms(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = false

    /**
     * Resolves the tenant's SMS phone number from [FlatUnit.tenantPhone], falling back to
     * [FlatUnit.whatsappNumber] if the primary phone field was left blank.
     */
    fun resolveTenantSmsPhone(flat: FlatUnit): String {
        val raw = flat.tenantPhone.trim().ifBlank { flat.whatsappNumber.trim() }
        return sanitizePhoneForSms(raw, flat.whatsappCountryCode)
    }

    fun sanitizePhoneForSms(rawPhone: String, defaultCountryCode: String = "+91"): String {
        val trimmed = rawPhone.trim()
        if (trimmed.isBlank()) return ""
        val hasLeadingPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        if (digits.length < 7) return ""
        val ccDigits = defaultCountryCode.filter { it.isDigit() }.ifBlank { "91" }
        return when {
            hasLeadingPlus -> "+$digits"
            digits.length == 11 && digits.startsWith("0") -> "+$ccDigits${digits.substring(1)}"
            digits.length == 10 -> "+$ccDigits$digits"
            digits.length in 11..15 -> "+$digits"
            else -> digits
        }
    }

    /**
     * Returns true if the tenant phone number resolves to the same last 10 digits as the
     * logged-in owner's phone number, so the UI can warn the owner before texting themselves.
     */
    fun isSameAsOwnerPhone(tenantPhone: String, ownerPhone: String?): Boolean {
        val ownerDigits = ownerPhone.orEmpty().filter { it.isDigit() }
        val tenantDigits = tenantPhone.filter { it.isDigit() }
        if (ownerDigits.length < 10 || tenantDigits.length < 10) return false
        return ownerDigits.takeLast(10) == tenantDigits.takeLast(10)
    }

    /**
     * Computes the exact post-generation [FlatUnit] snapshot matching
     * [com.example.data.RentLedgerRepository.generateCycleBills], so SMS/WhatsApp bill text
     * contains the newly generated cycle rent, charges, advance credit deduction, and balance.
     */
    fun computePostGenerationFlat(
        flat: FlatUnit,
        safeCycleMonth: String
    ): FlatUnit {
        val applyRentIncrease = flat.nextMonthRentIncrease > 0L &&
            AutoCycleBillScheduler.isCycleAtOrAfter(safeCycleMonth, flat.rentIncreaseEffectiveMonth)
        val appliedIncrease = if (applyRentIncrease) {
            flat.nextMonthRentIncrease.coerceIn(0L, 10_000_000L)
        } else {
            0L
        }
        val effectiveMonthlyRent = (flat.monthlyRent + appliedIncrease).coerceIn(0L, 10_000_000L)
        val cycleCharge = effectiveMonthlyRent + flat.effectiveCommonElectricityForBill + flat.waterBillAmount
        val adjustedFromAdvance = (cycleCharge - flat.advanceAmount).coerceAtLeast(0L)
        val remainingAdvance = (flat.advanceAmount - cycleCharge).coerceIn(0L, 10_000_000L)
        val newPending = (flat.pendingAmount + adjustedFromAdvance).coerceIn(0L, 10_000_000L)
        val newStatus = when {
            newPending > 0L -> FlatStatus.PENDING.name
            remainingAdvance > 0L -> FlatStatus.ADVANCE.name
            else -> FlatStatus.PAID.name
        }
        val dueDay = RentDueCalculator.parseRentDueDay(flat.nextDueLabel)
        return flat.copy(
            monthlyRent = effectiveMonthlyRent,
            status = newStatus,
            pendingAmount = newPending,
            advanceAmount = remainingAdvance,
            dueLabel = (if (newPending > 0L) "$safeCycleMonth Bill Due" else "Covered by Advance").take(80),
            nextDueLabel = RentDueCalculator.formatDueLabelForDay(dueDay).take(60),
            billDispatchStatus = BillDispatchStatus.PENDING_SEND.name,
            electricityBillPaid = false,
            electricityPaymentDetail = "",
            nextMonthRentIncrease = if (applyRentIncrease) 0L else flat.nextMonthRentIncrease,
            rentIncreaseEffectiveMonth = if (applyRentIncrease) "" else flat.rentIncreaseEffectiveMonth
        )
    }

    suspend fun sendSingleBillSms(
        @Suppress("UNUSED_PARAMETER") context: Context,
        @Suppress("UNUSED_PARAMETER") property: PropertyConfig,
        flat: FlatUnit
    ): AutoSmsSingleResult {
        if (resolveTenantSmsPhone(flat).isBlank()) {
            return AutoSmsSingleResult.MissingPhone
        }
        return AutoSmsSingleResult.PermissionMissing
    }

    suspend fun sendSingleOverdueReminderSms(
        @Suppress("UNUSED_PARAMETER") context: Context,
        @Suppress("UNUSED_PARAMETER") property: PropertyConfig,
        flat: FlatUnit
    ): AutoSmsSingleResult {
        if (resolveTenantSmsPhone(flat).isBlank()) {
            return AutoSmsSingleResult.MissingPhone
        }
        return AutoSmsSingleResult.PermissionMissing
    }

    suspend fun sendOverdueReminderSnapshotSms(
        @Suppress("UNUSED_PARAMETER") context: Context,
        match: OverdueReminderMatch
    ): AutoSmsSingleResult {
        if (sanitizePhoneForSms(match.snapshot.tenantPhone).isBlank()) {
            return AutoSmsSingleResult.MissingPhone
        }
        return AutoSmsSingleResult.PermissionMissing
    }

    suspend fun sendWelcomeTenantSms(
        @Suppress("UNUSED_PARAMETER") context: Context,
        @Suppress("UNUSED_PARAMETER") property: PropertyConfig,
        @Suppress("UNUSED_PARAMETER") unitPrefix: String,
        @Suppress("UNUSED_PARAMETER") flatNumber: String,
        @Suppress("UNUSED_PARAMETER") tenantName: String,
        rawTenantPhone: String,
        countryCode: String = "+91",
        @Suppress("UNUSED_PARAMETER") monthlyRent: Long,
        @Suppress("UNUSED_PARAMETER") depositHeld: Long,
        @Suppress("UNUSED_PARAMETER") rentDueDay: Int
    ): AutoSmsSingleResult {
        if (sanitizePhoneForSms(rawTenantPhone, countryCode).isBlank()) {
            return AutoSmsSingleResult.MissingPhone
        }
        return AutoSmsSingleResult.PermissionMissing
    }

    suspend fun dispatchGeneratedCycleBills(
        @Suppress("UNUSED_PARAMETER") context: Context,
        @Suppress("UNUSED_PARAMETER") property: PropertyConfig,
        @Suppress("UNUSED_PARAMETER") cycleMonth: String,
        occupiedFlats: List<FlatUnit>
    ): AutoSmsBatchResult {
        val eligibleFlats = occupiedFlats.filter { it.flatStatusEnum != FlatStatus.VACANT }
        if (eligibleFlats.isEmpty()) {
            return AutoSmsBatchResult()
        }
        return AutoSmsBatchResult(permissionMissing = true)
    }
}
