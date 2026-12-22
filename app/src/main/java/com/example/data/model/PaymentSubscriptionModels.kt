package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val DEFAULT_PAYMENT_FUNCTIONS_BASE_URL =
    "https://asia-south1-gen-lang-client-0948872089.cloudfunctions.net"

const val DEFAULT_RAZORPAY_PAYMENT_LINK =
    "https://razorpay.me/@vanitha4270?amount=EPec5evqGoRk2C8icWNJlQ%3D%3D"

enum class SubscriptionPlanTier(
    val displayName: String,
    val shortLabel: String,
    val intervalMonths: Int,
    val defaultPriceInr: Long,
    val badge: String?,
    val tagline: String
) {
    MONTHLY(
        displayName = "Monthly",
        shortLabel = "1 Month",
        intervalMonths = 1,
        defaultPriceInr = 100L,
        badge = null,
        tagline = "Flexible monthly billing"
    ),
    QUARTERLY(
        displayName = "3 Months",
        shortLabel = "3 Months",
        intervalMonths = 3,
        defaultPriceInr = 280L,
        badge = "Save ₹20",
        tagline = "Quarterly auto-renewal"
    ),
    HALF_YEARLY(
        displayName = "6 Months",
        shortLabel = "6 Months",
        intervalMonths = 6,
        defaultPriceInr = 580L,
        badge = "Popular",
        tagline = "Half-yearly convenience"
    ),
    YEARLY(
        displayName = "1 Year",
        shortLabel = "12 Months",
        intervalMonths = 12,
        defaultPriceInr = 1200L,
        badge = "Best Value",
        tagline = "Full year uninterrupted access"
    );

    companion object {
        fun fromRaw(raw: String): SubscriptionPlanTier =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: MONTHLY
    }
}

enum class AutoPayMethod(val label: String, val subtitle: String) {
    UPI_AUTOPAY("UPI AutoPay", "GPay, PhonePe, Paytm, BHIM"),
    CARD_EMANDATE("Card AutoPay", "Credit & Debit Card e-Mandate"),
    NETBANKING_ENACH("Bank e-NACH", "NetBanking Recurring Mandate");

    companion object {
        fun fromRaw(raw: String): AutoPayMethod =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: UPI_AUTOPAY
    }
}

enum class PaymentGatewayMode(val label: String) {
    TEST("Test Mode"),
    LIVE("Live Mode");

    companion object {
        fun fromRaw(raw: String): PaymentGatewayMode =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: TEST
    }
}

enum class SubscriptionStatus(val label: String) {
    CREATED("Awaiting Authorization"),
    AUTHENTICATED("Mandate Authorized"),
    ACTIVE("Active"),
    PENDING("Payment Pending"),
    HALTED("Payment Halted"),
    PAUSED("AutoPay Paused"),
    CANCELLED("Cancelled"),
    COMPLETED("Completed"),
    EXPIRED("Expired");

    val isEntitled: Boolean
        get() = this == ACTIVE || this == AUTHENTICATED

    companion object {
        fun fromRaw(raw: String): SubscriptionStatus =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: CREATED
    }
}

enum class AutoPayManageAction {
    PAUSE,
    RESUME,
    CANCEL,
    SYNC
}

/**
 * Non-secret payment gateway settings stored in Firestore at
 * `/users/{userId}/paymentGatewayConfig/settings`.
 *
 * Security invariant: RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET, and RAZORPAY_WEBHOOK_SECRET
 * are NEVER stored here or in the Android client; they remain strictly in Firebase Secret Manager.
 */
@Keep
@IgnoreExtraProperties
data class PaymentGatewayConfig(
    @DocumentId val id: String = "settings",
    val userId: String = "",
    val provider: String = "RAZORPAY",
    val mode: String = PaymentGatewayMode.LIVE.name,
    val currency: String = "INR",
    val autoPayDefaultEnabled: Boolean = true,
    val preferredAutoPayMethod: String = AutoPayMethod.UPI_AUTOPAY.name,
    val functionsBaseUrl: String = DEFAULT_RAZORPAY_PAYMENT_LINK,
    val monthlyPlanId: String = "",
    val quarterlyPlanId: String = "",
    val halfYearlyPlanId: String = "",
    val yearlyPlanId: String = "",
    val monthlyPriceInr: Long = SubscriptionPlanTier.MONTHLY.defaultPriceInr,
    val quarterlyPriceInr: Long = SubscriptionPlanTier.QUARTERLY.defaultPriceInr,
    val halfYearlyPriceInr: Long = SubscriptionPlanTier.HALF_YEARLY.defaultPriceInr,
    val yearlyPriceInr: Long = SubscriptionPlanTier.YEARLY.defaultPriceInr,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val modeEnum: PaymentGatewayMode
        get() = PaymentGatewayMode.fromRaw(mode)

    val autoPayMethodEnum: AutoPayMethod
        get() = AutoPayMethod.fromRaw(preferredAutoPayMethod)

    fun priceForTier(tier: SubscriptionPlanTier): Long = when (tier) {
        SubscriptionPlanTier.MONTHLY -> monthlyPriceInr.coerceAtLeast(1L)
        SubscriptionPlanTier.QUARTERLY -> quarterlyPriceInr.coerceAtLeast(1L)
        SubscriptionPlanTier.HALF_YEARLY -> halfYearlyPriceInr.coerceAtLeast(1L)
        SubscriptionPlanTier.YEARLY -> yearlyPriceInr.coerceAtLeast(1L)
    }

    fun planIdForTier(tier: SubscriptionPlanTier): String = when (tier) {
        SubscriptionPlanTier.MONTHLY -> monthlyPlanId
        SubscriptionPlanTier.QUARTERLY -> quarterlyPlanId
        SubscriptionPlanTier.HALF_YEARLY -> halfYearlyPlanId
        SubscriptionPlanTier.YEARLY -> yearlyPlanId
    }

    fun savingsPercentForTier(tier: SubscriptionPlanTier): Int {
        if (tier == SubscriptionPlanTier.MONTHLY) return 0
        val baselineTotal = monthlyPriceInr.coerceAtLeast(1L) * tier.intervalMonths
        val actual = priceForTier(tier)
        if (actual >= baselineTotal) return 0
        return (((baselineTotal - actual) * 100L) / baselineTotal).toInt().coerceIn(0, 95)
    }

    fun effectiveMonthlyPrice(tier: SubscriptionPlanTier): Long =
        (priceForTier(tier) / tier.intervalMonths.coerceAtLeast(1)).coerceAtLeast(1L)
}

/**
 * Authoritative owner subscription & AutoPay mandate record stored at
 * `/users/{userId}/subscriptions/active` (client read-only; written by Firebase Cloud Functions).
 */
@Keep
@IgnoreExtraProperties
data class SubscriptionRecord(
    @DocumentId val id: String = "active",
    val userId: String = "",
    val provider: String = "RAZORPAY",
    val mode: String = PaymentGatewayMode.TEST.name,
    val planTier: String = SubscriptionPlanTier.MONTHLY.name,
    val planLabel: String = SubscriptionPlanTier.MONTHLY.displayName,
    val intervalMonths: Int = 1,
    val amountInr: Long = 0L,
    val currency: String = "INR",
    val autoPayEnabled: Boolean = false,
    val paymentMethod: String = AutoPayMethod.UPI_AUTOPAY.name,
    val status: String = SubscriptionStatus.CREATED.name,
    val gatewaySubscriptionId: String = "",
    val gatewayPlanId: String = "",
    val checkoutUrl: String = "",
    val mandateReference: String = "",
    val currentPeriodStartMillis: Long = 0L,
    val currentPeriodEndMillis: Long = 0L,
    val nextBillingAtMillis: Long = 0L,
    val paidCount: Int = 0,
    val totalCount: Int = 0,
    val lastPaymentId: String = "",
    val lastEventType: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val tierEnum: SubscriptionPlanTier
        get() = SubscriptionPlanTier.fromRaw(planTier)

    val statusEnum: SubscriptionStatus
        get() = SubscriptionStatus.fromRaw(status)

    val paymentMethodEnum: AutoPayMethod
        get() = AutoPayMethod.fromRaw(paymentMethod)
}

/**
 * Immutable server-verified subscription billing & AutoPay debit receipt at
 * `/users/{userId}/subscriptionPayments/{paymentId}` (client read-only).
 */
@Keep
@IgnoreExtraProperties
data class SubscriptionPaymentRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val gatewayPaymentId: String = "",
    val gatewaySubscriptionId: String = "",
    val planTier: String = SubscriptionPlanTier.MONTHLY.name,
    val planLabel: String = "",
    val amountInr: Long = 0L,
    val currency: String = "INR",
    val status: String = "CAPTURED",
    val autoPayCharge: Boolean = false,
    val paymentMethod: String = "",
    val paidAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val tierEnum: SubscriptionPlanTier
        get() = SubscriptionPlanTier.fromRaw(planTier)
}

/**
 * Central access & 1-month free-trial policy for RentLedger:
 * - App owner (`abinashyadav78@gmail.com`) is permanently exempt and never prompted for payment.
 * - All other users receive full access for 30 days (1 month) from their immutable registration date.
 * - Once the 1-month trial ends, app services lock and redirect to Auto-Debit payment until
 *   an active/authenticated subscription is recorded, at which point full access resumes automatically.
 */
object TrialAccessPolicy {
    const val OWNER_EXEMPT_EMAIL: String = "abinashyadav78@gmail.com"
    const val FREE_TRIAL_DAYS: Int = 30
    const val FREE_TRIAL_DURATION_MILLIS: Long = FREE_TRIAL_DAYS * 24L * 60L * 60L * 1000L

    fun isOwnerEmail(email: String?): Boolean =
        email?.trim()?.equals(OWNER_EXEMPT_EMAIL, ignoreCase = true) == true

    fun isSubscriptionActive(
        subscription: SubscriptionRecord?,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (subscription == null) return false
        if (!subscription.statusEnum.isEntitled) return false
        val periodEnd = subscription.currentPeriodEndMillis
        return periodEnd <= 0L || periodEnd > nowMillis
    }

    fun evaluate(
        userEmail: String?,
        registeredAtMillis: Long,
        activeSubscription: SubscriptionRecord?,
        nowMillis: Long = System.currentTimeMillis()
    ): AppAccessStatus {
        val ownerExempt = isOwnerEmail(userEmail)
        val subscribed = isSubscriptionActive(activeSubscription, nowMillis)
        if (ownerExempt) {
            return AppAccessStatus(
                isOwnerExempt = true,
                isSubscribed = subscribed,
                isTrialActive = true,
                trialDaysRemaining = FREE_TRIAL_DAYS,
                trialEndMillis = 0L
            )
        }
        if (subscribed) {
            return AppAccessStatus(
                isOwnerExempt = false,
                isSubscribed = true,
                isTrialActive = false,
                trialDaysRemaining = 0,
                trialEndMillis = if (registeredAtMillis > 0L) registeredAtMillis + FREE_TRIAL_DURATION_MILLIS else 0L
            )
        }
        // While registration timestamp is still loading (<= 0L), keep unlocked to avoid false lock flash.
        if (registeredAtMillis <= 0L) {
            return AppAccessStatus(
                isOwnerExempt = false,
                isSubscribed = false,
                isTrialActive = true,
                trialDaysRemaining = FREE_TRIAL_DAYS,
                trialEndMillis = 0L
            )
        }
        val trialEnd = registeredAtMillis + FREE_TRIAL_DURATION_MILLIS
        val remainingMillis = (trialEnd - nowMillis).coerceAtLeast(0L)
        val trialActive = remainingMillis > 0L
        val daysRemaining = if (trialActive) {
            ((remainingMillis + (24L * 60L * 60L * 1000L - 1L)) / (24L * 60L * 60L * 1000L)).toInt()
                .coerceIn(1, FREE_TRIAL_DAYS)
        } else {
            0
        }
        return AppAccessStatus(
            isOwnerExempt = false,
            isSubscribed = false,
            isTrialActive = trialActive,
            trialDaysRemaining = daysRemaining,
            trialEndMillis = trialEnd
        )
    }
}

data class AppAccessStatus(
    val isOwnerExempt: Boolean,
    val isSubscribed: Boolean,
    val isTrialActive: Boolean,
    val trialDaysRemaining: Int,
    val trialEndMillis: Long
) {
    val isLockedForPayment: Boolean
        get() = !isOwnerExempt && !isSubscribed && !isTrialActive
}

