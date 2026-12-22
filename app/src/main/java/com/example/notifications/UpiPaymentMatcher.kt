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
    val paymentSenderName: String = "",
    val tenantPhone: String = ""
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
        "com.google.android.apps.walletnfcrel" to "Google Pay",
        "com.phonepe.app" to "PhonePe",
        "com.phonepe.app.business" to "PhonePe Business",
        "com.phonepe.simulator" to "PhonePe",
        "net.one97.paytm" to "Paytm",
        "com.paytm.business" to "Paytm Business",
        "com.paytmmall" to "Paytm",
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
        "com.sbi.upi" to "BHIM SBI Pay",
        "com.snapwork.hdfc" to "HDFC Bank",
        "com.hdfcbank.payzapp" to "HDFC PayZapp",
        "com.csam.icici.bank.imobile" to "ICICI iMobile",
        "com.icicibank.pockets" to "ICICI Pockets",
        "com.axis.mobile" to "Axis Mobile",
        "com.axis.bank" to "Axis Bank",
        "com.msf.kbank.mobile" to "Kotak Bank",
        "com.kotak811mobilebankingapp.instantsavingsupipayments" to "Kotak 811",
        "com.fss.pnbpsp" to "PNB One",
        "com.canarabank.mobility" to "Canara ai1",
        "com.canarabank.canaramobile" to "Canara Bank",
        "com.baroda.mpassbook" to "BOB World",
        "com.bankofbaroda.mconnect" to "BOB World",
        "com.indianbank.indpay" to "Indian Bank",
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
        "com.xiaomi.mms" to "Bank SMS",
        "com.coloros.mms" to "Bank SMS",
        "com.oplus.mms" to "Bank SMS",
        "com.vivo.message" to "Bank SMS",
        "com.asus.message" to "Bank SMS",
        "com.motorola.messaging" to "Bank SMS",
        "com.truecaller" to "Truecaller SMS",
        "com.microsoft.android.smsorganizer" to "SMS Organizer"
    )

    private val CREDIT_KEYWORDS = listOf(
        "received", "recd", "rec'd", "paid you", "sent you", "credited", "deposited",
        "payment from", "money received", "upi credit", "transferred to you",
        "credit alert", "received payment", "has paid", "has sent", "money added",
        "transfer from", "to your bank", "to your account", "to your a/c",
        "in your account", "in your a/c", "into your account", "into your a/c",
        "/cr/", " cr ", "cr.", "upi/p2a/", "upi/p2p/", "upi/p2m/"
    )

    private val STRICT_DEBIT_KEYWORDS = listOf(
        "debited", "spent", "withdrawn", "purchase",
        "request from", "requested", "collect request", "declined", "failed",
        "expired", "you paid", "you sent", "you have paid", "you have sent",
        "you transferred", "autopay mandate", "debit alert",
        "sent from your", "paid from your", "debited from", "debited by"
    )

    private val AMBIGUOUS_DEBIT_KEYWORDS = listOf(
        "paid to", "sent to", "payment to", "transfer to"
    )

    private val INCOMING_TO_OWNER_PHRASES = listOf(
        "to your", "in your", "into your", "your a/c", "your account", "your bank",
        "paid you", "sent you", "credited", "received from", "money received",
        "payment received", "deposited", "upi credit", "credit alert"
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
        "axis bank", "kotak bank", "messages", "sms", "new message", "bank sms",
        "payment successful", "upi credit alert", "money credited", "amount credited"
    )

    private val HONORIFIC_TOKENS = setOf(
        "mr", "mrs", "ms", "miss", "sri", "smt", "shri", "dr", "kumari"
    )

    private val PAYMENT_NOISE_WORDS = setOf(
        "ref", "rec", "recd", "received", "credited", "credit", "bank", "paid",
        "payment", "sent", "account", "acct", "transfer", "transferred", "upi",
        "imps", "neft", "rtgs", "from", "your", "inr", "rs", "rupees", "avl",
        "bal", "balance", "alert", "dear", "customer", "info", "vpa", "utr"
    )

    private val BALANCE_PREFIX_REGEX = Regex(
        """(?:avl|avbl|avail(?:able)?|clr|clear|closing|current|total|a/c|acct)?\s*(?:bal(?:ance)?|limit)\s*(?:is|of|:|-)?\s*$""",
        RegexOption.IGNORE_CASE
    )

    private val AMOUNT_REGEX = Regex(
        """(?:₹|rs\.?/?-?:?|inr\.?:?|rupees?)\s*[-:]?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val UPI_ID_REGEX = Regex("""\b([a-zA-Z0-9._\-]{2,64}@[a-zA-Z0-9.\-]{2,32})\b""")

    private val FROM_NAME_REGEX = Regex(
        """(?:from|by)\s+(?:vpa\s+\S+\s+)?([A-Za-z][A-Za-z0-9 .&']{1,48}?)(?:\s+(?:on|via|to|for|using|upi|ref|utr|at|in|has|paid|info|towards|a/c|acct|is|credited|received|avl|bal|rs|inr|\(|-|$)|[,;\n]|$)""",
        RegexOption.IGNORE_CASE
    )

    private val PAID_YOU_NAME_REGEX = Regex(
        """^([A-Za-z][A-Za-z0-9 .&']{1,48}?)\s+(?:has\s+)?(?:paid you|sent you|paid\s+(?:₹|rs|inr)|sent\s+(?:₹|rs|inr)|transferred)""",
        RegexOption.IGNORE_CASE
    )

    private val BANK_SLASH_NAME_REGEX = Regex(
        """(?:upi|imps|neft|rtgs)/(?:(?:cr|dr|p2a|p2p|p2m|in|mb)/)?[a-z0-9]{4,24}/([A-Za-z][A-Za-z .&']{2,48})""",
        RegexOption.IGNORE_CASE
    )

    private val PAREN_NAME_REGEX = Regex(
        """\(\s*([A-Za-z][A-Za-z .&']{2,48}?)\s*\)"""
    )

    fun FlatUnit.toUpiSnapshot(propertyName: String, cycleMonth: String): TenantUpiSnapshot? {
        if (flatStatusEnum == FlatStatus.VACANT || tenantName.isBlank() || isRentSettled) return null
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
            paymentSenderName = paymentSenderName.trim(),
            tenantPhone = effectiveWhatsAppNumberRaw.ifBlank { tenantPhone }.trim()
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

    fun parseRawSmsText(
        rawMessage: String,
        senderHint: String = ""
    ): ParsedUpiNotification? {
        val trimmed = rawMessage.trim()
        if (trimmed.isBlank()) return null
        return parseNotification(
            packageName = "com.google.android.apps.messaging",
            title = senderHint.trim().ifBlank { "Bank SMS" },
            text = trimmed
        )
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
        val hasIncomingToOwner = INCOMING_TO_OWNER_PHRASES.any { lower.contains(it) }
        if (AMBIGUOUS_DEBIT_KEYWORDS.any { lower.contains(it) } && !hasIncomingToOwner) {
            return null
        }
        if (CREDIT_KEYWORDS.none { lower.contains(it) }) return null

        val amountInr = extractCreditedAmountInr(combined) ?: return null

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

    private fun extractCreditedAmountInr(combined: String): Long? {
        val matches = AMOUNT_REGEX.findAll(combined).toList()
        if (matches.isEmpty()) return null

        val nonBalanceMatch = matches.firstOrNull { match ->
            val startIdx = (match.range.first - 28).coerceAtLeast(0)
            val prefix = combined.substring(startIdx, match.range.first)
            !BALANCE_PREFIX_REGEX.containsMatchIn(prefix)
        } ?: matches.first()

        val numericRaw = nonBalanceMatch.groupValues[1].replace(",", "")
        val parsedDouble = numericRaw.toDoubleOrNull() ?: return null
        val amountInr = parsedDouble.roundToLong()
        if (amountInr <= 0L || amountInr > 10_000_000L) return null
        return amountInr
    }

    fun parseSenderNameAliases(configuredSenderNames: String): List<String> {
        return configuredSenderNames
            .split(',', ';', '|', '\n')
            .map { it.trim() }
            .filter { normalizePersonName(it).length >= 2 }
    }

    fun matchesConfiguredSenderName(configuredSenderNames: String, candidateName: String): Boolean {
        val normalizedCandidate = stripHonorificPrefix(normalizePersonName(candidateName))
        if (normalizedCandidate.length < 2) return false
        return parseSenderNameAliases(configuredSenderNames).any { alias ->
            val normAlias = stripHonorificPrefix(normalizePersonName(alias))
            normAlias.length >= 2 && (
                normAlias == normalizedCandidate ||
                    containsWholePhrase(normalizedCandidate, normAlias) ||
                    containsWholePhrase(normAlias, normalizedCandidate) ||
                    (normAlias.replace(" ", "").length >= 5 &&
                        normAlias.replace(" ", "") == normalizedCandidate.replace(" ", ""))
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

        // 3b. Tenant mobile number embedded in UPI VPA (e.g., 9618069300@ybl, 9618069300@paytm)
        val vpaHandleDigits = parsed.senderUpiId.substringBefore("@").filter { it.isDigit() }
        val phoneVpaMatches = tenants.filter { snap ->
            val tenantLast10 = normalizePhoneLast10(snap.tenantPhone)
            tenantLast10.length == 10 && (
                (vpaHandleDigits.length >= 10 && vpaHandleDigits.endsWith(tenantLast10)) ||
                    rawLower.contains("$tenantLast10@")
                )
        }
        val resolvedPhoneVpa = resolveSingleUnitByAmount(phoneVpaMatches, parsed.amountInr)
        if (resolvedPhoneVpa != null) {
            return MatchedUpiPayment(
                snapshot = resolvedPhoneVpa,
                parsed = parsed,
                matchReason = "Matched mobile UPI (${parsed.senderUpiId.ifBlank { normalizePhoneLast10(resolvedPhoneVpa.tenantPhone) }})",
                matchedSenderName = parsed.senderNameHint.ifBlank { resolvedPhoneVpa.paymentSenderName.ifBlank { resolvedPhoneVpa.tenantName } }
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

        val cleanHint = stripHonorificPrefix(normalizedHint)
        val cleanTitle = stripHonorificPrefix(normalizedTitle)

        // Prefer exact alias match against sender hint or notification title
        val exactMatches = matches.filter { (_, alias) ->
            val normAlias = stripHonorificPrefix(normalizePersonName(alias))
            (cleanHint.isNotBlank() && (normAlias == cleanHint || normAlias.replace(" ", "") == cleanHint.replace(" ", ""))) ||
                (cleanTitle.isNotBlank() && (normAlias == cleanTitle || normAlias.replace(" ", "") == cleanTitle.replace(" ", "")))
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
        val normTarget = stripHonorificPrefix(normalizePersonName(configuredName))
        if (normTarget.length < 3) return false

        val cleanHint = stripHonorificPrefix(normalizedHint)
        val cleanTitle = stripHonorificPrefix(normalizedTitle)

        // Direct / phrase match in extracted sender name hint
        if (cleanHint.isNotBlank()) {
            if (cleanHint == normTarget ||
                containsWholePhrase(cleanHint, normTarget) ||
                (cleanHint.length >= 4 && containsWholePhrase(normTarget, cleanHint))
            ) {
                return true
            }
        }

        // Direct / phrase match in notification title (e.g. GPay/PhonePe sets title to Sender Name)
        if (cleanTitle.isNotBlank() && !GENERIC_TITLES.contains(normalizedTitle)) {
            if (cleanTitle == normTarget ||
                containsWholePhrase(cleanTitle, normTarget)
            ) {
                return true
            }
        }

        // Whole-phrase match anywhere in the notification summary
        if (containsWholePhrase(normalizedSummary, normTarget)) {
            return true
        }

        // Concatenated bank name match (e.g., "RAMESHKUMAR" in bank SMS vs "Ramesh Kumar" in form)
        val compactTarget = normTarget.replace(" ", "")
        if (compactTarget.length >= 5) {
            val compactHint = cleanHint.replace(" ", "")
            val compactTitle = cleanTitle.replace(" ", "")
            val compactSummary = normalizedSummary.replace(" ", "")
            if (compactSummary.contains(compactTarget) ||
                (compactHint.length >= 5 && (compactHint.contains(compactTarget) || compactTarget.contains(compactHint))) ||
                (compactTitle.length >= 5 && !GENERIC_TITLES.contains(normalizedTitle) && compactTitle.contains(compactTarget))
            ) {
                return true
            }
        }

        val allTargetTokens = normTarget.split(" ").filter { it.isNotBlank() }
        val targetTokens = allTargetTokens.filter { it.length >= 2 }
        val summaryTokens = normalizedSummary.split(" ").filter { it.isNotBlank() }.toSet()
        val hintTokens = cleanHint.split(" ").filter { it.isNotBlank() }.toSet()

        // Unambiguous multi-word token match (handles reversed order & extra middle names, e.g. "YADAV ABINASH" vs "M. Abinash Yadav")
        if (targetTokens.size >= 2) {
            if (targetTokens.all { summaryTokens.contains(it) }) {
                return true
            }
            // Bank SMS last-word truncation (e.g. "Ramesh Kumar Reddy" truncated by bank to "RAMESH KUMAR RED")
            val leadingTokens = targetTokens.dropLast(1)
            val lastToken = targetTokens.last()
            if (lastToken.length >= 4 && leadingTokens.all { summaryTokens.contains(it) }) {
                val hasTruncatedLast = summaryTokens.any { st ->
                    st.length >= 3 &&
                        st !in PAYMENT_NOISE_WORDS &&
                        lastToken.startsWith(st)
                }
                if (hasTruncatedLast) return true
            }
        } else if (targetTokens.size == 1) {
            // Single main name + optional initial (e.g. "K. Venkatesh" matching "VENKATESH K" or GPay title "Venkatesh")
            val mainToken = targetTokens.first()
            if (mainToken.length >= 4) {
                val initials = allTargetTokens.filter { it.length == 1 }
                if (initials.isNotEmpty() &&
                    summaryTokens.contains(mainToken) &&
                    initials.any { summaryTokens.contains(it) }
                ) {
                    return true
                }
                if (hintTokens.contains(mainToken)) {
                    return true
                }
                if (cleanTitle.isNotBlank() &&
                    !GENERIC_TITLES.contains(normalizedTitle) &&
                    cleanTitle.split(" ").contains(mainToken)
                ) {
                    return true
                }
            }
        }

        return false
    }

    private fun containsWholePhrase(haystack: String, phrase: String): Boolean {
        if (haystack.isBlank() || phrase.isBlank()) return false
        return " $haystack ".contains(" $phrase ")
    }

    private fun extractSenderName(title: String, text: String, combined: String): String {
        PAID_YOU_NAME_REGEX.find(title)?.groupValues?.getOrNull(1)?.trim()?.takeIf { isPlausibleSenderName(it) }?.let { return it }
        PAID_YOU_NAME_REGEX.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { isPlausibleSenderName(it) }?.let { return it }
        BANK_SLASH_NAME_REGEX.find(combined)?.groupValues?.getOrNull(1)?.trim()?.takeIf { isPlausibleSenderName(it) }?.let { return it }
        PAREN_NAME_REGEX.findAll(combined)
            .mapNotNull { it.groupValues.getOrNull(1)?.trim() }
            .firstOrNull { candidate ->
                isPlausibleSenderName(candidate) &&
                    !candidate.lowercase(Locale.ENGLISH).startsWith("upi") &&
                    !candidate.lowercase(Locale.ENGLISH).startsWith("ref")
            }?.let { return it }
        FROM_NAME_REGEX.find(combined)?.groupValues?.getOrNull(1)?.trim()
            ?.takeIf { candidate ->
                isPlausibleSenderName(candidate) &&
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
            !normTitle.startsWith("vm ") &&
            !normTitle.startsWith("ad ") &&
            !normTitle.startsWith("jd ") &&
            !normTitle.startsWith("ax ") &&
            !normTitle.startsWith("bp ") &&
            !normTitle.startsWith("cp ") &&
            normTitle.any { it.isLetter() }
        ) {
            return title.trim()
        }
        return ""
    }

    private fun isPlausibleSenderName(candidate: String): Boolean {
        val norm = stripHonorificPrefix(normalizePersonName(candidate))
        if (norm.length < 2) return false
        if (GENERIC_TITLES.contains(norm)) return false
        val tokens = norm.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty() || tokens.all { it in PAYMENT_NOISE_WORDS }) return false
        return norm.any { it.isLetter() }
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

    private fun stripHonorificPrefix(norm: String): String {
        if (norm.isBlank()) return ""
        val tokens = norm.split(" ").filter { it.isNotBlank() }
        val stripped = tokens.dropWhile { it in HONORIFIC_TOKENS }
        return if (stripped.isNotEmpty()) stripped.joinToString(" ") else norm
    }

    private fun normalizePhoneLast10(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    private fun normalizePersonName(raw: String): String {
        return raw.lowercase(Locale.ENGLISH)
            .replace(Regex("[^a-z0-9 ]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
