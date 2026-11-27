package com.example.notifications

import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import java.util.Locale
import kotlin.math.roundToLong

data class TenantUpiSnapshot(
    val flatId: String,
    val propertyId: String,
    val propertyName: String,
    val flatNumber: String,
    val unitPrefix: String,
    val tenantName: String,
    val tenantUpiId: String,
    val monthlyRent: Long,
    val pendingAmount: Long,
    val cycleMonth: String,
    val paymentSenderName: String = ""
)

data class ParsedUpiNotification(
    val sourceAppLabel: String,
    val packageName: String,
    val amountInr: Long,
    val senderUpiId: String,
    val senderNameHint: String,
    val rawSummary: String,
    val titleHint: String = ""
)

data class MatchedUpiPayment(
    val snapshot: TenantUpiSnapshot,
    val parsed: ParsedUpiNotification,
    val matchReason: String,
    val matchedSenderName: String = ""
)

data class PendingAutoUpiPayment(
    val eventId: String,
    val flatId: String,
    val propertyId: String,
    val flatNumber: String,
    val unitPrefix: String,
    val tenantName: String,
    val matchedUpiId: String,
    val amountInr: Long,
    val sourceAppLabel: String,
    val matchReason: String,
    val detectedAtMillis: Long,
    val matchedSenderName: String = ""
)

object UpiPaymentMatcher {

    val KNOWN_UPI_APPS: Map<String, String> = mapOf(
        // Consumer & Merchant UPI apps
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "com.google.android.apps.nbu.paisa.merchant" to "GPay Business",
        "com.phonepe.app" to "PhonePe",
        "com.phonepe.app.business" to "PhonePe Business",
        "net.one97.paytm" to "Paytm",
        "com.paytm.business" to "Paytm Business",
        "in.org.npci.upiapp" to "BHIM UPI",
        "in.amazon.mShop.android.shopping" to "Amazon Pay",
        "com.dreamplug.androidapp" to "CRED UPI",
        "com.whatsapp" to "WhatsApp Pay",
        "com.freecharge.android" to "Freecharge UPI",
        "com.mobikwik_new" to "MobiKwik UPI",
        "com.myairtelapp" to "Airtel Thanks UPI",
        "com.bharatpe.app" to "BharatPe",
        "com.bharatpe.merchant" to "BharatPe",
        // Major Indian Bank apps
        "com.sbi.lotusintouch" to "SBI YONO",
        "com.sbi.SBIFreedomPlus" to "SBI YONO Lite",
        "com.snapwork.hdfc" to "HDFC Bank",
        "com.hdfcbank.payzapp" to "HDFC PayZapp",
        "com.csam.icici.bank.imobile" to "ICICI iMobile",
        "com.axis.mobile" to "Axis Mobile",
        "com.msf.kbank.mobile" to "Kotak Bank",
        "com.fss.pnbpsp" to "PNB One",
        "com.canarabank.mobility" to "Canara ai1",
        "com.baroda.mpassbook" to "BOB World",
        "com.indusind.indusmobile" to "IndusMobile",
        "com.fedmobile" to "FedMobile",
        "com.unionbank.ecommerce.mobile.android" to "Union Bank",
        "com.idfcfirstbank.optimus" to "IDFC First Bank",
        "com.yesbank.pay" to "YES Bank",
        "com.rblbank.mobank" to "RBL MoBank",
        // SMS & Messages apps (for bank UPI/IMPS/NEFT credit SMS notifications)
        "com.google.android.apps.messaging" to "Bank SMS",
        "com.samsung.android.messaging" to "Bank SMS",
        "com.android.mms" to "Bank SMS",
        "com.oneplus.mms" to "Bank SMS",
        "com.miui.mms" to "Bank SMS",
        "com.truecaller" to "Truecaller SMS",
        "com.microsoft.android.smsorganizer" to "SMS Organizer"
    )

    private val CREDIT_KEYWORDS = listOf(
        "received", "paid you", "sent you", "credited", "deposited",
        "payment from", "money received", "upi credit", "transferred to you",
        "credit alert", "received payment", "has paid"
    )

    private val STRICT_DEBIT_KEYWORDS = listOf(
        "paid to", "sent to", "debited", "spent", "withdrawn", "purchase",
        "request from", "requested", "collect request", "declined", "failed",
        "expired", "you paid", "you sent", "autopay mandate", "debit alert"
    )

    private val AMBIGUOUS_DEBIT_KEYWORDS = listOf(
        "payment to", "transfer to"
    )

    private val INCOMING_TO_OWNER_PHRASES = listOf(
        "to your", "paid you", "sent you", "credited", "received from", "money received"
    )

    private val PAYMENT_CONTEXT_KEYWORDS = listOf(
        "upi", "imps", "neft", "rtgs", "a/c", "acct", "account", "bank",
        "paid you", "sent you", "money received", "received payment",
        "gpay", "google pay", "phonepe", "paytm", "bhim", "utr", "vpa", "credited"
    )

    private val GENERIC_TITLES = setOf(
        "google pay", "gpay", "gpay business", "phonepe", "phonepe business",
        "paytm", "paytm business", "bhim", "bhim upi", "amazon pay", "cred",
        "whatsapp", "whatsapp pay", "money received", "payment received",
        "upi alert", "credit alert", "transaction alert", "bank alert",
        "hdfc bank", "hdfc bank upi alert", "icici bank", "sbi", "sbi yono",
        "axis bank", "kotak bank", "messages", "sms", "new message",
        "payment successful", "upi credit alert"
    )

    private val AMOUNT_REGEX = Regex(
        """(?:₹|rs\.?|inr|rupees?)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val UPI_ID_REGEX = Regex("""\b([a-zA-Z0-9._\-]{2,64}@[a-zA-Z0-9.\-]{2,32})\b""")

    private val FROM_NAME_REGEX = Regex(
        """(?:from|by)\s+(?:vpa\s+\S+\s+)?([A-Za-z][A-Za-z0-9 .&']{1,48}?)(?:\s+(?:on|via|to|for|using|upi|ref|utr|at|in|has|paid|info|towards|a/c|acct|\(|-|$)|[,;\n]|$)""",
        RegexOption.IGNORE_CASE
    )

    private val PAID_YOU_NAME_REGEX = Regex(
        """^([A-Za-z][A-Za-z0-9 .&']{1,48}?)\s+(?:has\s+)?(?:paid you|sent you|transferred)""",
        RegexOption.IGNORE_CASE
    )

    private val BANK_SLASH_NAME_REGEX = Regex(
        """(?:upi|imps|neft)/(?:cr/|dr/)?[a-z0-9]{4,20}/([A-Za-z][A-Za-z .&']{2,44})""",
        RegexOption.IGNORE_CASE
    )

    fun FlatUnit.toUpiSnapshot(propertyName: String, cycleMonth: String): TenantUpiSnapshot? {
        if (flatStatusEnum == FlatStatus.VACANT || tenantName.isBlank()) return null
        return TenantUpiSnapshot(
            flatId = id,
            propertyId = propertyId,
            propertyName = propertyName,
            flatNumber = flatNumber,
            unitPrefix = unitCategoryEnum.unitPrefix,
            tenantName = tenantName,
            tenantUpiId = tenantUpiId.trim(),
            monthlyRent = monthlyRent,
            pendingAmount = effectivePendingAmount,
            cycleMonth = cycleMonth,
            paymentSenderName = paymentSenderName.trim()
        )
    }

    fun isPaymentSourceApp(packageName: String, combinedLower: String): Boolean {
        if (KNOWN_UPI_APPS.containsKey(packageName)) return true
        val pkgLower = packageName.lowercase(Locale.ENGLISH)
        val looksLikePaymentOrSmsPkg = pkgLower.contains("upi") ||
            pkgLower.contains("pay") ||
            pkgLower.contains("bank") ||
            pkgLower.contains("paisa") ||
            pkgLower.contains("messaging") ||
            pkgLower.contains("sms") ||
            pkgLower.contains("mms") ||
            pkgLower.contains("wallet")
        if (looksLikePaymentOrSmsPkg) {
            return PAYMENT_CONTEXT_KEYWORDS.any { combinedLower.contains(it) } ||
                CREDIT_KEYWORDS.any { combinedLower.contains(it) }
        }
        // Fallback for regional bank / notification apps whose package name isn't in the static map:
        // require explicit payment context (UPI/IMPS/NEFT/A/c/Bank/Paid you) AND credit wording.
        val hasPaymentChannel = PAYMENT_CONTEXT_KEYWORDS.any { combinedLower.contains(it) }
        val hasCredit = CREDIT_KEYWORDS.any { combinedLower.contains(it) }
        return hasPaymentChannel && hasCredit
    }

    fun parseNotification(
        packageName: String,
        title: String?,
        text: String?,
        subText: String? = null,
        textLines: List<String> = emptyList()
    ): ParsedUpiNotification? {
        val cleanTitle = title.orEmpty().trim()
        val cleanText = text.orEmpty().trim()
        val cleanSub = subText.orEmpty().trim()
        val cleanLines = textLines.map { it.trim() }.filter { it.isNotBlank() }

        val parts = buildList {
            if (cleanTitle.isNotBlank()) add(cleanTitle)
            if (cleanText.isNotBlank()) add(cleanText)
            if (cleanSub.isNotBlank() && !cleanSub.equals(cleanTitle, ignoreCase = true)) add(cleanSub)
            cleanLines.forEach { line ->
                if (!line.equals(cleanText, ignoreCase = true) && !line.equals(cleanTitle, ignoreCase = true)) {
                    add(line)
                }
            }
        }
        val combined = parts.joinToString(" — ")
        if (combined.isBlank()) return null

        val lower = combined.lowercase(Locale.ENGLISH)
        if (!isPaymentSourceApp(packageName, lower)) return null

        // Filter out outgoing debits, failed alerts, or collect requests
        if (STRICT_DEBIT_KEYWORDS.any { lower.contains(it) }) return null
        if (AMBIGUOUS_DEBIT_KEYWORDS.any { lower.contains(it) } &&
            INCOMING_TO_OWNER_PHRASES.none { lower.contains(it) }
        ) {
            return null
        }
        if (CREDIT_KEYWORDS.none { lower.contains(it) }) return null

        val amountMatch = AMOUNT_REGEX.find(combined) ?: return null
        val numericRaw = amountMatch.groupValues[1].replace(",", "")
        val parsedDouble = numericRaw.toDoubleOrNull() ?: return null
        val amountInr = parsedDouble.roundToLong()
        if (amountInr <= 0L || amountInr > 10_000_000L) return null

        val senderUpi = UPI_ID_REGEX.find(combined)?.groupValues?.getOrNull(1)
            ?.trim()?.lowercase(Locale.ENGLISH).orEmpty()

        val senderName = extractSenderName(cleanTitle, cleanText, combined)
        val appLabel = KNOWN_UPI_APPS[packageName] ?: inferAppLabel(packageName, lower)

        return ParsedUpiNotification(
            sourceAppLabel = appLabel,
            packageName = packageName,
            amountInr = amountInr,
            senderUpiId = senderUpi,
            senderNameHint = senderName,
            rawSummary = combined.take(260),
            titleHint = cleanTitle
        )
    }

    fun parseSenderNameAliases(configuredSenderNames: String): List<String> {
        return configuredSenderNames
            .split(',', ';', '|', '\n')
            .map { it.trim() }
            .filter { normalizePersonName(it).length >= 2 }
    }

    fun matchesConfiguredSenderName(configuredSenderNames: String, candidateName: String): Boolean {
        val normalizedCandidate = normalizePersonName(candidateName)
        if (normalizedCandidate.length < 2) return false
        return parseSenderNameAliases(configuredSenderNames).any { alias ->
            val normAlias = normalizePersonName(alias)
            normAlias.length >= 2 && (
                normAlias == normalizedCandidate ||
                    containsWholePhrase(normalizedCandidate, normAlias) ||
                    containsWholePhrase(normAlias, normalizedCandidate)
                )
        }
    }

    fun matchTenant(
        parsed: ParsedUpiNotification,
        tenants: List<TenantUpiSnapshot>
    ): MatchedUpiPayment? {
        if (tenants.isEmpty()) return null

        val normalizedHint = normalizePersonName(parsed.senderNameHint)
        val normalizedTitle = normalizePersonName(parsed.titleHint)
        val normalizedSummary = normalizePersonName(parsed.rawSummary)

        // 1. Explicit Payment Sender Name placed in Tenants Form (highest priority per owner config)
        val senderFormMatches = tenants.mapNotNull { snap ->
            val aliases = parseSenderNameAliases(snap.paymentSenderName)
            val matchedAlias = aliases.firstOrNull { alias ->
                matchesNameAgainstNotification(
                    configuredName = alias,
                    normalizedHint = normalizedHint,
                    normalizedTitle = normalizedTitle,
                    normalizedSummary = normalizedSummary
                )
            }
            matchedAlias?.let { snap to it }
        }
        if (senderFormMatches.isNotEmpty()) {
            val resolved = resolveBestSenderMatch(senderFormMatches, parsed, normalizedHint, normalizedTitle)
            if (resolved != null) {
                val (winner, matchedAlias) = resolved
                return MatchedUpiPayment(
                    snapshot = winner,
                    parsed = parsed,
                    matchReason = "Matched sender name ($matchedAlias)",
                    matchedSenderName = matchedAlias
                )
            }
        }

        // 2. Exact Tenant UPI ID match
        if (parsed.senderUpiId.isNotBlank()) {
            val exactUpiMatches = tenants.filter { snap ->
                snap.tenantUpiId.isNotBlank() &&
                    snap.tenantUpiId.trim().equals(parsed.senderUpiId, ignoreCase = true)
            }
            val exactUpi = resolveSingleUnitByAmount(exactUpiMatches, parsed.amountInr)
            if (exactUpi != null) {
                return MatchedUpiPayment(
                    snapshot = exactUpi,
                    parsed = parsed,
                    matchReason = "Matched UPI ID (${parsed.senderUpiId})",
                    matchedSenderName = parsed.senderNameHint.ifBlank { exactUpi.paymentSenderName.ifBlank { exactUpi.tenantName } }
                )
            }
        }

        // 3. UPI ID mentioned anywhere in raw summary matching a configured tenant UPI ID
        val rawLower = parsed.rawSummary.lowercase(Locale.ENGLISH)
        val embeddedUpiMatches = tenants.filter { snap ->
            val u = snap.tenantUpiId.trim().lowercase(Locale.ENGLISH)
            u.contains("@") && rawLower.contains(u)
        }
        val embeddedUpi = resolveSingleUnitByAmount(embeddedUpiMatches, parsed.amountInr)
        if (embeddedUpi != null) {
            return MatchedUpiPayment(
                snapshot = embeddedUpi,
                parsed = parsed,
                matchReason = "Matched UPI ID (${embeddedUpi.tenantUpiId})",
                matchedSenderName = parsed.senderNameHint.ifBlank { embeddedUpi.paymentSenderName.ifBlank { embeddedUpi.tenantName } }
            )
        }

        // 4. Tenant Name placed in Tenants Form (matches sender name, title, or notification summary)
        val tenantNameMatches = tenants.filter { snap ->
            matchesNameAgainstNotification(
                configuredName = snap.tenantName,
                normalizedHint = normalizedHint,
                normalizedTitle = normalizedTitle,
                normalizedSummary = normalizedSummary
            )
        }
        val resolvedByName = resolveBestSenderMatch(
            matches = tenantNameMatches.map { it to it.tenantName },
            parsed = parsed,
            normalizedHint = normalizedHint,
            normalizedTitle = normalizedTitle
        )?.first
        if (resolvedByName != null) {
            return MatchedUpiPayment(
                snapshot = resolvedByName,
                parsed = parsed,
                matchReason = "Matched tenant sender name (${resolvedByName.tenantName})",
                matchedSenderName = parsed.senderNameHint.ifBlank { resolvedByName.tenantName }
            )
        }

        // 5. Explicit unit number mention in payment note (e.g., "Flat 101" or "Shop S-01")
        val unitMatches = tenants.filter { snap ->
            val num = snap.flatNumber.trim().lowercase(Locale.ENGLISH)
            num.isNotBlank() && (
                rawLower.contains("flat $num") ||
                    rawLower.contains("flat-$num") ||
                    rawLower.contains("shop $num") ||
                    rawLower.contains("shop-$num") ||
                    rawLower.contains("unit $num")
                )
        }
        val resolvedUnit = resolveSingleUnitByAmount(unitMatches, parsed.amountInr)
        if (resolvedUnit != null) {
            return MatchedUpiPayment(
                snapshot = resolvedUnit,
                parsed = parsed,
                matchReason = "Matched unit note (${resolvedUnit.unitPrefix} ${resolvedUnit.flatNumber})",
                matchedSenderName = parsed.senderNameHint.ifBlank { resolvedUnit.tenantName }
            )
        }

        return null
    }

    private fun resolveBestSenderMatch(
        matches: List<Pair<TenantUpiSnapshot, String>>,
        parsed: ParsedUpiNotification,
        normalizedHint: String,
        normalizedTitle: String
    ): Pair<TenantUpiSnapshot, String>? {
        if (matches.isEmpty()) return null
        if (matches.size == 1) return matches.first()

        // Prefer exact alias match against sender hint or notification title
        val exactMatches = matches.filter { (_, alias) ->
            val normAlias = normalizePersonName(alias)
            (normalizedHint.isNotBlank() && normAlias == normalizedHint) ||
                (normalizedTitle.isNotBlank() && normAlias == normalizedTitle)
        }
        if (exactMatches.size == 1) return exactMatches.first()

        val candidates = exactMatches.ifEmpty { matches }

        // Disambiguate multi-unit tenants by matching pending amount or monthly rent
        val byPending = candidates.filter { (snap, _) ->
            snap.pendingAmount > 0L && snap.pendingAmount == parsed.amountInr
        }
        if (byPending.size == 1) return byPending.first()

        val byRent = candidates.filter { (snap, _) ->
            snap.monthlyRent > 0L && snap.monthlyRent == parsed.amountInr
        }
        if (byRent.size == 1) return byRent.first()

        val withPending = candidates.filter { (snap, _) -> snap.pendingAmount > 0L }
        if (withPending.size == 1) return withPending.first()

        return null
    }

    private fun resolveSingleUnitByAmount(
        matches: List<TenantUpiSnapshot>,
        amountInr: Long
    ): TenantUpiSnapshot? {
        if (matches.isEmpty()) return null
        if (matches.size == 1) return matches.first()
        val byPending = matches.filter { it.pendingAmount > 0L && it.pendingAmount == amountInr }
        if (byPending.size == 1) return byPending.first()
        val byRent = matches.filter { it.monthlyRent > 0L && it.monthlyRent == amountInr }
        if (byRent.size == 1) return byRent.first()
        val withPending = matches.filter { it.pendingAmount > 0L }
        if (withPending.size == 1) return withPending.first()
        return null
    }

    private fun matchesNameAgainstNotification(
        configuredName: String,
        normalizedHint: String,
        normalizedTitle: String,
        normalizedSummary: String
    ): Boolean {
        val normTarget = normalizePersonName(configuredName)
        if (normTarget.length < 3) return false

        // Direct / phrase match in extracted sender name hint
        if (normalizedHint.isNotBlank()) {
            if (normalizedHint == normTarget ||
                containsWholePhrase(normalizedHint, normTarget) ||
                (normalizedHint.length >= 4 && containsWholePhrase(normTarget, normalizedHint))
            ) {
                return true
            }
        }

        // Direct / phrase match in notification title (e.g. GPay/PhonePe sets title to Sender Name)
        if (normalizedTitle.isNotBlank() && !GENERIC_TITLES.contains(normalizedTitle)) {
            if (normalizedTitle == normTarget ||
                containsWholePhrase(normalizedTitle, normTarget)
            ) {
                return true
            }
        }

        // Whole-phrase match anywhere in the notification summary
        if (containsWholePhrase(normalizedSummary, normTarget)) {
            return true
        }

        // Unambiguous multi-word token match (e.g. "Ramesh Sharma" matching "Ramesh Kumar Sharma" in bank SMS)
        val targetTokens = normTarget.split(" ").filter { it.length >= 2 }
        if (targetTokens.size >= 2) {
            val summaryTokens = normalizedSummary.split(" ").toSet()
            if (targetTokens.all { summaryTokens.contains(it) }) {
                return true
            }
        }

        return false
    }

    private fun containsWholePhrase(haystack: String, phrase: String): Boolean {
        if (haystack.isBlank() || phrase.isBlank()) return false
        return " $haystack ".contains(" $phrase ")
    }

    private fun extractSenderName(title: String, text: String, combined: String): String {
        PAID_YOU_NAME_REGEX.find(title)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length >= 2 }?.let { return it }
        PAID_YOU_NAME_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length >= 2 }?.let { return it }
        BANK_SLASH_NAME_REGEX.find(combined)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.length >= 2 }?.let { return it }
        FROM_NAME_REGEX.find(combined)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { candidate ->
                candidate.length >= 2 &&
                    !candidate.contains("@") &&
                    !candidate.lowercase(Locale.ENGLISH).startsWith("a/c")
            }?.let { return it }

        // Many UPI apps (Google Pay, PhonePe, Paytm) put the Sender's Name directly in the notification Title
        val normTitle = normalizePersonName(title)
        if (normTitle.length >= 3 &&
            !GENERIC_TITLES.contains(normTitle) &&
            !normTitle.contains("received") &&
            !normTitle.contains("credited") &&
            !normTitle.contains("rs ") &&
            !normTitle.contains("inr ") &&
            !title.contains("₹") &&
            normTitle.any { it.isLetter() }
        ) {
            return title.trim()
        }
        return ""
    }

    private fun inferAppLabel(packageName: String, combinedLower: String): String {
        val pkgLower = packageName.lowercase(Locale.ENGLISH)
        return when {
            pkgLower.contains("messaging") || pkgLower.contains("sms") || pkgLower.contains("mms") -> "Bank SMS"
            combinedLower.contains("phonepe") -> "PhonePe"
            combinedLower.contains("google pay") || combinedLower.contains("gpay") -> "Google Pay"
            combinedLower.contains("paytm") -> "Paytm"
            else -> "Payment Alert"
        }
    }

    private fun normalizePersonName(raw: String): String {
        return raw.lowercase(Locale.ENGLISH)
            .replace(Regex("[^a-z0-9 ]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
