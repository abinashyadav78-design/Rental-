package com.example.notifications

import com.example.data.model.FlatUnit
import java.util.Locale
import kotlin.math.roundToLong

enum class DiscomMessageType {
    BILL_GENERATED,
    PAYMENT_DONE;

    companion object {
        fun fromRaw(raw: String): DiscomMessageType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: BILL_GENERATED
    }
}

data class TenantUscSnapshot(
    val flatId: String,
    val propertyId: String,
    val propertyName: String,
    val flatNumber: String,
    val unitPrefix: String,
    val tenantName: String,
    val uscNumber: String,
    val discomShortName: String,
    val cycleMonth: String
)

data class ParsedDiscomMessage(
    val messageType: DiscomMessageType,
    val discomName: String,
    val uscCandidates: List<String>,
    val amountInr: Long,
    val unitsConsumed: Long? = null,
    val prevReading: Long? = null,
    val currReading: Long? = null,
    val dueDateLabel: String = "",
    val paymentRef: String = "",
    val rawSummary: String = "",
    val matchedCommonBillUsc: String? = null,
    val sourceAppLabel: String = "Google Messages"
) {
    val isCommonBill: Boolean get() = !matchedCommonBillUsc.isNullOrBlank()
}

data class MatchedDiscomEvent(
    val snapshot: TenantUscSnapshot,
    val parsed: ParsedDiscomMessage,
    val matchedUscNumber: String
)

data class PendingDiscomSmsEvent(
    val eventId: String,
    val flatId: String,
    val propertyId: String,
    val flatNumber: String,
    val unitPrefix: String,
    val tenantName: String,
    val matchedUscNumber: String,
    val discomName: String,
    val messageType: DiscomMessageType,
    val amountInr: Long,
    val unitsConsumed: Long? = null,
    val prevReading: Long? = null,
    val currReading: Long? = null,
    val dueDateLabel: String = "",
    val paymentRef: String = "",
    val detectedAtMillis: Long = System.currentTimeMillis(),
    val rawSnippet: String = "",
    val isCommonBill: Boolean = false,
    val sourceAppLabel: String = "Google Messages"
)

/**
 * Parses incoming SMS/app notifications from Google Messages (`com.google.android.apps.messaging`)
 * and owner-pasted SMS messages from TGSPDCL / TSSPDCL and all Indian state electricity boards.
 *
 * Rules:
 * 1) Individual tenant USC bills & payment-done receipts are matched to the tenant's USC number
 *    and placed in the Tenants section only (NOT added to the tenant's rent bill total).
 * 2) Common meter bills whose USC starts with `111138003` are automatically classified as
 *    Common Current Bills and split/included ONLY in Residential flats (never Commercial shops).
 */
object DiscomSmsMatcher {

    const val COMMON_BILL_USC_PREFIX = "111138003"
    const val GOOGLE_MESSAGES_PACKAGE = "com.google.android.apps.messaging"

    private val COMMON_BILL_USC_REGEX = Regex("""(?i)\b(111138003[0-9A-Za-z\-]{0,12})\b""")

    private val KNOWN_DISCOM_BRANDS: List<Pair<String, String>> = listOf(
        "tgspdcl" to "TGSPDCL",
        "tgspdc" to "TGSPDCL",
        "tsspdcl" to "TSSPDCL",
        "tgnpdcl" to "TGNPDCL",
        "tsnpdcl" to "TSNPDCL",
        "apspdcl" to "APSPDCL",
        "apepdcl" to "APEPDCL",
        "apcpdcl" to "APCPDCL",
        "bescom" to "BESCOM",
        "mescom" to "MESCOM",
        "hescom" to "HESCOM",
        "gescom" to "GESCOM",
        "cescom" to "CESCOM",
        "msedcl" to "MSEDCL",
        "mahavitaran" to "MSEDCL",
        "tata power" to "Tata Power",
        "tatapower" to "Tata Power",
        "adani electricity" to "Adani Electricity",
        "best undertaking" to "BEST",
        "bses" to "BSES",
        "brpl" to "BSES Rajdhani",
        "bypl" to "BSES Yamuna",
        "tpddl" to "TPDDL",
        "tangedco" to "TANGEDCO",
        "tneb" to "TANGEDCO",
        "kseb" to "KSEB",
        "uppcl" to "UPPCL",
        "mvvnl" to "MVVNL",
        "pvvnl" to "PVVNL",
        "dvvnl" to "DVVNL",
        "puvvnl" to "PuVVNL",
        "pspcl" to "PSPCL",
        "uhbvn" to "UHBVN",
        "dhbvn" to "DHBVN",
        "jvvnl" to "JVVNL",
        "avvnl" to "AVVNL",
        "jdvvnl" to "JdVVNL",
        "dgvcl" to "DGVCL",
        "ugvcl" to "UGVCL",
        "mgvcl" to "MGVCL",
        "pgvcl" to "PGVCL",
        "torrent power" to "Torrent Power",
        "wbsedcl" to "WBSEDCL",
        "cesc" to "CESC",
        "nbpdcl" to "NBPDCL",
        "sbpdcl" to "SBPDCL",
        "apdcl" to "APDCL",
        "cspdcl" to "CSPDCL",
        "mpmkvvcl" to "MPMKVVCL",
        "mppkvvcl" to "MPPKVVCL",
        "mppokvvcl" to "MPPoKVVCL",
        "tpcodl" to "TPCODL",
        "tpnodl" to "TPNODL",
        "tpsodl" to "TPSODL",
        "tpwodl" to "TPWODL",
        "jbvnl" to "JBVNL",
        "hpsebl" to "HPSEBL",
        "upcl" to "UPCL",
        "goa electricity" to "Goa ED",
        "discom" to "DISCOM"
    )

    private val ELECTRICITY_CONTEXT_KEYWORDS = listOf(
        "electricity", "electric bill", "power bill", "energy bill", "current bill",
        "usc", "sc no", "sc.no", "service no", "service connection", "consumer no",
        "cons no", "ca no", "account id", "k no", "kno", "ivrs", "rr no", "bp no",
        "meter reading", "kwh", "units consumed", "billed units", "discom",
        "eb bill", "bijli", "bill desk", "bharat billpay", "bbps"
    )

    private val PAYMENT_DONE_STRONG_KEYWORDS = listOf(
        "payment received",
        "payment successful",
        "payment done",
        "payment confirmed",
        "payment of",
        "successfully paid",
        "bill paid",
        "has been paid",
        "is paid",
        "paid successfully",
        "amount paid",
        "received towards",
        "thank you for your payment",
        "thank you for paying",
        "thanks for your payment",
        "receipt no",
        "receipt#",
        "payment receipt",
        "bill payment of",
        "paid rs",
        "paid ₹",
        "paid inr"
    )

    private val PAYMENT_NOT_YET_DONE_EXCLUSIONS = listOf(
        "not paid",
        "unpaid",
        "pay before",
        "pay by",
        "pay on or before",
        "kindly pay",
        "please pay",
        "to be paid",
        "last date to pay",
        "pay immediately",
        "avoid disconnection",
        "if already paid"
    )

    private val BILL_GENERATED_KEYWORDS = listOf(
        "bill generated",
        "bill amount",
        "bill amt",
        "current bill",
        "electricity bill",
        "power bill",
        "energy bill",
        "total due",
        "amount due",
        "amt due",
        "net amt",
        "net amount",
        "payable",
        "due date",
        "due on",
        "due dt",
        "last date",
        "bill for",
        "billed",
        "units",
        "kwh",
        "demand"
    )

    private val LABELED_USC_REGEX = Regex(
        """(?i)(?:usc(?:\s*no\.?|\s*id)?|sc\s*no\.?|service\s*(?:no\.?|connection(?:\s*no\.?)?)|consumer\s*(?:no\.?|id|number)|cons\.?\s*no\.?|ca\s*no\.?|account\s*(?:no\.?|id)|acct\s*no\.?|k\s*no\.?|kno|ivrs(?:\s*no\.?)?|rr\s*no\.?|bp\s*no\.?|connection\s*no\.?)\s*[:#\-]?\s*([A-Za-z0-9][A-Za-z0-9\-/]{4,20})"""
    )

    private val GENERIC_TOKEN_REGEX = Regex("""\b([A-Za-z0-9][A-Za-z0-9\-]{5,19})\b""")

    private val AMOUNT_REGEX = Regex(
        """(?i)(?:₹|rs\.?|inr|rupees?|amt\.?\s*[:\-]?\s*(?:rs\.?|₹)?|amount\s*[:\-]?\s*(?:rs\.?|₹)?)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val BILL_SPECIFIC_AMOUNT_REGEX = Regex(
        """(?i)(?:bill\s*(?:amount|amt)|net\s*(?:amount|amt)|total\s*(?:due|amount|bill)|payable\s*(?:amount|amt)?|amount\s*(?:paid|received|due)|payment\s*of|paid)\s*[:\-]?\s*(?:₹|rs\.?|inr)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    private val LABELED_UNITS_REGEX = Regex(
        """(?i)(?:units(?:\s*consumed)?|billed\s*units|consumption)\s*[:\-]\s*(\d{1,6})\b|(?i)(?:units\s*consumed|billed\s*units|consumption)\s+(\d{1,6})\b"""
    )

    private val SUFFIX_UNITS_REGEX = Regex(
        """(?i)\b(\d{1,6})\s*(?:units|kwh)\b(?!\s*[:\-])"""
    )

    private val PREV_READING_REGEX = Regex(
        """(?i)(?:prev(?:ious)?|old|open(?:ing)?)\s*(?:meter\s*)?(?:reading|rdg|rd)\s*[:\-]?\s*(\d{1,8})\b"""
    )

    private val CURR_READING_REGEX = Regex(
        """(?i)(?:curr(?:ent)?|present|new|clos(?:ing)?)\s*(?:meter\s*)?(?:reading|rdg|rd)\s*[:\-]?\s*(\d{1,8})\b"""
    )

    private val DUE_DATE_REGEX = Regex(
        """(?i)(?:due\s*(?:date|dt|on)|last\s*date|pay\s*(?:by|before))\s*[:\-]?\s*([0-9]{1,2}[\-/ ][A-Za-z0-9]{2,9}(?:[\-/ ][0-9]{2,4})?)"""
    )

    private val PAYMENT_REF_REGEX = Regex(
        """(?i)(?:receipt\s*(?:no\.?|id|#)?|txn\s*(?:id|no\.?|ref)?|transaction\s*(?:id|no\.?)?|ref(?:erence)?\s*(?:no\.?|id)?|utr\s*(?:no\.?)?|pr\s*no\.?)\s*[:#\-]?\s*([A-Za-z0-9\-]{4,28})"""
    )

    fun normalizeUsc(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9]"), "").uppercase(Locale.ENGLISH)

    fun isCommonBillUsc(rawUsc: String): Boolean {
        val norm = normalizeUsc(rawUsc)
        return norm.startsWith(COMMON_BILL_USC_PREFIX)
    }

    fun isMessagingAppPackage(packageName: String): Boolean {
        val pkg = packageName.lowercase(Locale.ENGLISH)
        return pkg == GOOGLE_MESSAGES_PACKAGE ||
            pkg.contains("messaging") ||
            pkg.contains("mms") ||
            pkg.contains("sms") ||
            pkg.contains("truecaller")
    }

    fun resolveSourceAppLabel(packageName: String): String {
        val pkg = packageName.lowercase(Locale.ENGLISH)
        return when {
            pkg == GOOGLE_MESSAGES_PACKAGE -> "Google Messages"
            pkg.contains("samsung.android.messaging") -> "Samsung Messages"
            pkg.contains("truecaller") -> "Truecaller SMS"
            pkg.contains("messaging") || pkg.contains("mms") || pkg.contains("sms") -> "Messages"
            else -> "Messages"
        }
    }

    fun FlatUnit.toUscSnapshot(
        propertyName: String,
        discomShortName: String,
        cycleMonth: String
    ): TenantUscSnapshot? {
        val cleanUsc = uscNumber.trim()
        if (cleanUsc.isBlank() || normalizeUsc(cleanUsc).length < 4) return null
        return TenantUscSnapshot(
            flatId = id,
            propertyId = propertyId,
            propertyName = propertyName,
            flatNumber = flatNumber,
            unitPrefix = unitCategoryEnum.unitPrefix,
            tenantName = tenantName.ifBlank { "Unit $flatNumber" },
            uscNumber = cleanUsc,
            discomShortName = discomShortName.ifBlank { "DISCOM" },
            cycleMonth = cycleMonth
        )
    }

    fun parseNotification(
        title: String?,
        text: String?,
        subText: String? = null,
        textLines: List<String> = emptyList(),
        knownUscNumbers: Collection<String> = emptyList(),
        packageName: String = GOOGLE_MESSAGES_PACKAGE
    ): ParsedDiscomMessage? {
        val parts = buildList {
            title?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
            text?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
            subText?.trim()?.takeIf { it.isNotBlank() && !it.equals(title, ignoreCase = true) }?.let { add(it) }
            textLines.map { it.trim() }.filter { it.isNotBlank() }.forEach { line ->
                if (!line.equals(title, ignoreCase = true) && !line.equals(text, ignoreCase = true)) {
                    add(line)
                }
            }
        }
        if (parts.isEmpty()) return null
        return parseMessageText(
            rawMessage = parts.joinToString(" — "),
            senderHint = title.orEmpty(),
            knownUscNumbers = knownUscNumbers,
            sourceAppLabel = resolveSourceAppLabel(packageName)
        )
    }

    fun parseMessageText(
        rawMessage: String,
        senderHint: String = "",
        knownUscNumbers: Collection<String> = emptyList(),
        sourceAppLabel: String = "Google Messages"
    ): ParsedDiscomMessage? {
        val combined = buildString {
            val cleanHint = senderHint.trim()
            val cleanBody = rawMessage.trim()
            if (cleanHint.isNotBlank() && !cleanBody.startsWith(cleanHint, ignoreCase = true)) {
                append(cleanHint)
                append(" — ")
            }
            append(cleanBody)
        }.trim()
        if (combined.length < 8) return null

        val lower = combined.lowercase(Locale.ENGLISH)
        val detectedDiscom = detectDiscomName(lower)
        val hasDiscomContext = detectedDiscom != null ||
            ELECTRICITY_CONTEXT_KEYWORDS.any { lower.contains(it) }

        val normalizedKnownUscs = knownUscNumbers
            .map { normalizeUsc(it) }
            .filter { it.length >= 4 }
            .toSet()

        val candidates = linkedSetOf<String>()
        COMMON_BILL_USC_REGEX.findAll(combined).forEach { m ->
            val norm = normalizeUsc(m.groupValues[1])
            if (norm.startsWith(COMMON_BILL_USC_PREFIX)) candidates.add(norm)
        }
        LABELED_USC_REGEX.findAll(combined).forEach { m ->
            val norm = normalizeUsc(m.groupValues[1])
            if (norm.length in 4..20) candidates.add(norm)
        }
        GENERIC_TOKEN_REGEX.findAll(combined).forEach { m ->
            val norm = normalizeUsc(m.groupValues[1])
            if (norm.length in 5..20 && norm.any { it.isDigit() }) {
                if (norm in normalizedKnownUscs || norm.startsWith(COMMON_BILL_USC_PREFIX) || hasDiscomContext) {
                    candidates.add(norm)
                }
            }
        }
        // Also check direct substring match for known USC numbers (handles formatting with spaces/slashes)
        val compactAll = normalizeUsc(combined)
        normalizedKnownUscs.forEach { known ->
            if (known.length >= 5 && compactAll.contains(known)) {
                candidates.add(known)
            }
        }

        val commonBillUsc = candidates.firstOrNull { isCommonBillUsc(it) }
        val matchedKnownUsc = candidates.any { it in normalizedKnownUscs }
        if (!hasDiscomContext && !matchedKnownUsc && commonBillUsc == null) return null
        if (candidates.isEmpty()) return null

        val messageType = classifyMessageType(lower) ?: return null

        val amountInr = extractAmountInr(combined)
        // Require a positive amount for BILL_GENERATED; for PAYMENT_DONE allow 0 if SMS omits amount
        if (messageType == DiscomMessageType.BILL_GENERATED && amountInr <= 0L) return null

        val labeledUnits = LABELED_UNITS_REGEX.find(combined)?.let {
            (it.groupValues[1].ifBlank { it.groupValues[2] }).toLongOrNull()
        }
        val suffixUnits = SUFFIX_UNITS_REGEX.find(combined)?.groupValues?.getOrNull(1)?.toLongOrNull()
        val unitsConsumed = (labeledUnits ?: suffixUnits)?.takeIf { it in 0L..100_000L }

        val prevReading = PREV_READING_REGEX.find(combined)?.groupValues?.getOrNull(1)
            ?.toLongOrNull()?.takeIf { it in 0L..10_000_000L }
        val currReading = CURR_READING_REGEX.find(combined)?.groupValues?.getOrNull(1)
            ?.toLongOrNull()?.takeIf { it in 0L..10_000_000L }
        val resolvedUnits = unitsConsumed ?: if (prevReading != null && currReading != null && currReading >= prevReading) {
            (currReading - prevReading).coerceIn(0L, 100_000L)
        } else null

        val dueDate = DUE_DATE_REGEX.find(combined)?.groupValues?.getOrNull(1)
            ?.trim()?.trimEnd('.', ',', ';')?.take(32).orEmpty()

        val paymentRef = PAYMENT_REF_REGEX.find(combined)?.groupValues?.getOrNull(1)
            ?.trim()?.trimEnd('.', ',', ';')?.take(28).orEmpty()

        return ParsedDiscomMessage(
            messageType = messageType,
            discomName = detectedDiscom ?: if (commonBillUsc != null) "TGSPDCL" else "DISCOM",
            uscCandidates = candidates.toList(),
            amountInr = amountInr,
            unitsConsumed = resolvedUnits,
            prevReading = prevReading,
            currReading = currReading,
            dueDateLabel = dueDate,
            paymentRef = paymentRef,
            rawSummary = combined.take(240),
            matchedCommonBillUsc = commonBillUsc,
            sourceAppLabel = sourceAppLabel
        )
    }

    fun buildCommonBillEvent(
        parsed: ParsedDiscomMessage,
        propertyId: String,
        propertyName: String,
        detectedAtMillis: Long = System.currentTimeMillis(),
        eventIdPrefix: String = "discom_common"
    ): PendingDiscomSmsEvent? {
        val commonUsc = parsed.matchedCommonBillUsc ?: parsed.uscCandidates.firstOrNull { isCommonBillUsc(it) }
            ?: return null
        return PendingDiscomSmsEvent(
            eventId = "${eventIdPrefix}_${commonUsc}_${detectedAtMillis}_${parsed.messageType.name}",
            flatId = "",
            propertyId = propertyId,
            flatNumber = "Residential",
            unitPrefix = "Common",
            tenantName = propertyName.ifBlank { "Residential Common Meter" },
            matchedUscNumber = commonUsc,
            discomName = parsed.discomName,
            messageType = parsed.messageType,
            amountInr = parsed.amountInr,
            unitsConsumed = parsed.unitsConsumed,
            prevReading = parsed.prevReading,
            currReading = parsed.currReading,
            dueDateLabel = parsed.dueDateLabel,
            paymentRef = parsed.paymentRef,
            detectedAtMillis = detectedAtMillis,
            rawSnippet = parsed.rawSummary,
            isCommonBill = true,
            sourceAppLabel = parsed.sourceAppLabel
        )
    }

    fun matchTenantByUsc(
        parsed: ParsedDiscomMessage,
        snapshots: List<TenantUscSnapshot>
    ): MatchedDiscomEvent? {
        if (snapshots.isEmpty() || parsed.uscCandidates.isEmpty()) return null
        val candidateSet = parsed.uscCandidates.map { normalizeUsc(it) }.filter { it.length >= 4 }.toSet()
        val candidateStrippedZeros = candidateSet.map { it.trimStart('0') }.filter { it.length >= 4 }.toSet()

        // Pass 1: exact normalized match
        for (snap in snapshots) {
            val snapNorm = normalizeUsc(snap.uscNumber)
            if (snapNorm.length < 4) continue
            if (snapNorm in candidateSet) {
                return MatchedDiscomEvent(
                    snapshot = snap,
                    parsed = parsed,
                    matchedUscNumber = snap.uscNumber
                )
            }
        }

        // Pass 2: leading-zero-insensitive exact match (some DISCOMs pad USC/CA numbers with leading 0s)
        for (snap in snapshots) {
            val snapTrimmed = normalizeUsc(snap.uscNumber).trimStart('0')
            if (snapTrimmed.length < 5) continue
            if (snapTrimmed in candidateStrippedZeros) {
                return MatchedDiscomEvent(
                    snapshot = snap,
                    parsed = parsed,
                    matchedUscNumber = snap.uscNumber
                )
            }
        }

        // Pass 3: suffix match when DISCOM adds a short 2–4 char ERO/circle prefix before the USC digits
        for (snap in snapshots) {
            val snapNorm = normalizeUsc(snap.uscNumber)
            if (snapNorm.length < 7) continue
            val matchedCand = candidateSet.firstOrNull { cand ->
                cand.length > snapNorm.length && cand.endsWith(snapNorm)
            }
            if (matchedCand != null) {
                return MatchedDiscomEvent(
                    snapshot = snap,
                    parsed = parsed,
                    matchedUscNumber = snap.uscNumber
                )
            }
        }

        return null
    }

    private fun detectDiscomName(lower: String): String? {
        for ((needle, display) in KNOWN_DISCOM_BRANDS) {
            if (lower.contains(needle)) return display
        }
        return null
    }

    private fun classifyMessageType(lower: String): DiscomMessageType? {
        // Check explicit "failed / declined / pending / bounced" first to ignore failed payment attempts
        val failedPayment = lower.contains("payment failed") ||
            lower.contains("transaction failed") ||
            lower.contains("payment declined") ||
            lower.contains("unsuccessful")
        if (failedPayment) return null

        val hasStrongPaid = PAYMENT_DONE_STRONG_KEYWORDS.any { lower.contains(it) }
        val hasNotPaidExclusion = PAYMENT_NOT_YET_DONE_EXCLUSIONS.any { lower.contains(it) }
        val hasBillGen = BILL_GENERATED_KEYWORDS.any { lower.contains(it) }

        // If message explicitly says "payment received / paid / receipt" and isn't just a "kindly pay / if already paid" bill notice
        if (hasStrongPaid) {
            val isJustBillDisclaimer = lower.contains("if already paid") ||
                lower.contains("ignore if paid") ||
                lower.contains("already paid ignore")
            if (!isJustBillDisclaimer && (!hasNotPaidExclusion || lower.contains("payment received") || lower.contains("payment successful") || lower.contains("successfully paid"))) {
                return DiscomMessageType.PAYMENT_DONE
            }
        }

        if (hasBillGen) {
            return DiscomMessageType.BILL_GENERATED
        }

        // Fallback: if message mentions "paid" without "not paid / unpaid / kindly pay / if already paid"
        if (Regex("""\bpaid\b""").containsMatchIn(lower) && !hasNotPaidExclusion) {
            return DiscomMessageType.PAYMENT_DONE
        }

        return null
    }

    private fun extractAmountInr(text: String): Long {
        val specific = BILL_SPECIFIC_AMOUNT_REGEX.find(text)?.groupValues?.getOrNull(1)
        val raw = specific ?: AMOUNT_REGEX.find(text)?.groupValues?.getOrNull(1) ?: return 0L
        val parsed = raw.replace(",", "").toDoubleOrNull() ?: return 0L
        val rounded = parsed.roundToLong()
        return if (rounded in 1L..10_000_000L) rounded else 0L
    }
}
