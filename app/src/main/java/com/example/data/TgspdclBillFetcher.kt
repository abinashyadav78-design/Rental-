package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToLong

data class TgspdclFetchedBill(
    val uscNumber: String,
    val billAmountInr: Long,
    val consumerName: String = "",
    val serviceNumber: String = "",
    val billMonth: String = "",
    val dueDate: String = "",
    val unitsConsumed: Long = 0L,
    val sourceLabel: String = "TGSPDCL Live Portal"
)

sealed interface TgspdclFetchResult {
    data class Success(val bill: TgspdclFetchedBill) : TgspdclFetchResult
    data class PortalGateOrBlocked(
        val httpCode: Int?,
        val portalUrl: String,
        val billDeskUrl: String,
        val message: String
    ) : TgspdclFetchResult
    data class ValidationError(val message: String) : TgspdclFetchResult
}

/**
 * Fetches common electricity bills directly from TGSPDCL (Telangana Southern Power Distribution
 * Company Limited — tgsouthernpower.org & BillDesk Quick Pay) using a Unique Service Number (USC).
 */
object TgspdclBillFetcher {

    const val TGSPDCL_BILLING_INFO_URL = "https://tgsouthernpower.org/billinginfo"
    const val TGSPDCL_ONLINE_ENQUIRY_URL = "https://tgsouthernpower.org/onlinebillenquiry"
    const val TGSPDCL_BILLDESK_URL =
        "https://www.billdesk.com/pgidsk/pgmerc/tsspdclpgi/TSSPDCLPGIDetails.jsp"

    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    /**
     * Extracts digits from a user-entered TGSPDCL USC Number (typically 9 digits).
     */
    fun sanitizeUscNumber(raw: String): String =
        raw.filter { it.isDigit() }.take(15)

    fun isValidUscNumber(raw: String): Boolean {
        val digits = sanitizeUscNumber(raw)
        return digits.length in 6..15
    }

    /**
     * Attempts live HTTP lookup of a TGSPDCL bill by USC number.
     * If TGSPDCL's portal requires interactive CAPTCHA or returns HTTP 403/timeout on this network,
     * returns [TgspdclFetchResult.PortalGateOrBlocked] with direct TGSPDCL portal & BillDesk URLs.
     */
    suspend fun fetchCommonBillByUsc(rawUscNumber: String): TgspdclFetchResult =
        withContext(Dispatchers.IO) {
            val usc = sanitizeUscNumber(rawUscNumber)
            if (!isValidUscNumber(usc)) {
                return@withContext TgspdclFetchResult.ValidationError(
                    "Enter a valid TGSPDCL USC Number (e.g. 9-digit number printed on your TGSPDCL bill)."
                )
            }

            val encodedUsc = URLEncoder.encode(usc, "UTF-8")
            val candidateEndpoints = listOf(
                "TGSPDCL Billing Info" to "$TGSPDCL_BILLING_INFO_URL?ukscno=$encodedUsc",
                "TGSPDCL Online Enquiry" to "$TGSPDCL_ONLINE_ENQUIRY_URL?ukscno=$encodedUsc",
                "TGSPDCL BillDesk Quick Pay" to "$TGSPDCL_BILLDESK_URL?txtServiceNo=$encodedUsc"
            )

            var lastHttpCode: Int? = null
            var sawCaptchaOrForm = false

            for ((sourceLabel, endpointUrl) in candidateEndpoints) {
                var connection: HttpURLConnection? = null
                try {
                    connection = (URL(endpointUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        instanceFollowRedirects = true
                        connectTimeout = 4500
                        readTimeout = 5000
                        setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                        setRequestProperty(
                            "Accept",
                            "application/json, text/html, application/xhtml+xml, */*;q=0.8"
                        )
                        setRequestProperty("Accept-Language", "en-IN,en;q=0.9")
                        setRequestProperty("Referer", "https://tgsouthernpower.org/")
                    }
                    val code = connection.responseCode
                    lastHttpCode = code

                    if (code in 200..299) {
                        val body = readBoundedBody(connection)
                        val parsed = parseTgspdclResponse(
                            uscNumber = usc,
                            rawBody = body,
                            sourceLabel = sourceLabel
                        )
                        if (parsed != null && parsed.billAmountInr > 0L) {
                            return@withContext TgspdclFetchResult.Success(parsed)
                        }
                        if (body.contains("captcha", ignoreCase = true) ||
                            body.contains("ukscno", ignoreCase = true) ||
                            body.contains("service", ignoreCase = true)
                        ) {
                            sawCaptchaOrForm = true
                        }
                    }
                } catch (_: Exception) {
                    // Try next official TGSPDCL endpoint
                } finally {
                    connection?.disconnect()
                }
            }

            val message = when {
                lastHttpCode in listOf(401, 403, 406) ->
                    "TGSPDCL portal returned HTTP $lastHttpCode on direct background fetch (geo-block/firewall). Open TGSPDCL BillDesk Quick Pay, TGSPDCL Portal (USC #$usc auto-copied), or scan your TGSPDCL bill photo."
                sawCaptchaOrForm ->
                    "TGSPDCL requires interactive USC verification/CAPTCHA for USC #$usc. Tap TGSPDCL Portal or BillDesk Quick Pay (USC auto-copied), or scan/calculate your TGSPDCL bill below."
                lastHttpCode != null ->
                    "TGSPDCL server responded with HTTP $lastHttpCode for USC #$usc. Use TGSPDCL BillDesk Quick Pay, TGSPDCL Portal, or Scan Bill Photo below."
                else ->
                    "Could not reach TGSPDCL servers directly on this network. Open TGSPDCL BillDesk Quick Pay, TGSPDCL Portal, or Scan/Calculate your TGSPDCL bill below."
            }

            TgspdclFetchResult.PortalGateOrBlocked(
                httpCode = lastHttpCode,
                portalUrl = TGSPDCL_BILLING_INFO_URL,
                billDeskUrl = TGSPDCL_BILLDESK_URL,
                message = message
            )
        }

    private fun readBoundedBody(connection: HttpURLConnection, maxChars: Int = 65_536): String {
        val stream = try {
            connection.inputStream
        } catch (_: Exception) {
            return ""
        }
        val sb = StringBuilder()
        BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { reader ->
            val buf = CharArray(2048)
            var remaining = maxChars
            while (remaining > 0) {
                val read = reader.read(buf, 0, minOf(buf.size, remaining))
                if (read <= 0) break
                sb.append(buf, 0, read)
                remaining -= read
            }
        }
        return sb.toString()
    }

    /**
     * Parses a real TGSPDCL JSON or HTML bill response to extract bill amount, consumer name,
     * service number, billing month, due date, and units consumed.
     * Returns null when no valid positive bill amount is present (e.g. login/CAPTCHA form HTML).
     */
    fun parseTgspdclResponse(
        uscNumber: String,
        rawBody: String,
        sourceLabel: String = "TGSPDCL Live Portal"
    ): TgspdclFetchedBill? {
        if (rawBody.isBlank()) return null

        val trimmed = rawBody.trim()

        // 1. JSON payload parsing (if TGSPDCL endpoint returns JSON)
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val amount = extractJsonAmount(
                trimmed,
                listOf(
                    "totalAmount", "netAmount", "billAmount", "payableAmount",
                    "currentBill", "amountPayable", "totAmt", "billAmt"
                )
            )
            if (amount != null && amount > 0L) {
                return TgspdclFetchedBill(
                    uscNumber = uscNumber,
                    billAmountInr = amount,
                    consumerName = extractJsonString(
                        trimmed,
                        listOf("consumerName", "custName", "name")
                    ),
                    serviceNumber = extractJsonString(
                        trimmed,
                        listOf("serviceNumber", "serviceNo", "scno", "scNo")
                    ),
                    billMonth = extractJsonString(
                        trimmed,
                        listOf("billMonth", "billingMonth", "billDate")
                    ),
                    dueDate = extractJsonString(
                        trimmed,
                        listOf("dueDate", "billDueDate", "disconnectionDate")
                    ),
                    unitsConsumed = extractJsonLong(
                        trimmed,
                        listOf("unitsConsumed", "billedUnits", "units", "consumption")
                    ) ?: 0L,
                    sourceLabel = sourceLabel
                )
            }
        }

        // 2. HTML table/text parsing (strips scripts, styles & tags cleanly)
        val plainText = trimmed
            .replace(Regex("(?is)<script.*?</script>"), " ")
            .replace(Regex("(?is)<style.*?</style>"), " ")
            .replace(Regex("<[^>]+>"), " | ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace(Regex("\\s+"), " ")
            .trim()

        val htmlAmount = extractLabeledAmount(
            plainText,
            listOf(
                "Total\\s*Amount\\s*Payable",
                "Net\\s*Amount\\s*Payable",
                "Amount\\s*Payable",
                "Total\\s*Amount",
                "Current\\s*Bill\\s*Amount",
                "Current\\s*Bill",
                "Bill\\s*Amount",
                "Net\\s*Amount"
            )
        ) ?: return null

        if (htmlAmount <= 0L) return null

        val consumerName = extractLabeledValue(
            plainText,
            listOf("Consumer\\s*Name", "Customer\\s*Name", "Name\\s*of\\s*Consumer")
        )
        val serviceNo = extractLabeledValue(
            plainText,
            listOf("Service\\s*No\\.?", "SC\\s*No\\.?", "Service\\s*Number")
        )
        val billMonth = extractLabeledValue(
            plainText,
            listOf("Bill\\s*Month", "Billing\\s*Month", "Bill\\s*Date")
        )
        val dueDate = extractLabeledValue(
            plainText,
            listOf("Due\\s*Date", "Last\\s*Date\\s*for\\s*Payment")
        )
        val units = extractLabeledLong(
            plainText,
            listOf("Billed\\s*Units", "Units\\s*Consumed", "Consumption\\s*Units", "Units")
        ) ?: 0L

        return TgspdclFetchedBill(
            uscNumber = uscNumber,
            billAmountInr = htmlAmount,
            consumerName = consumerName,
            serviceNumber = serviceNo,
            billMonth = billMonth,
            dueDate = dueDate,
            unitsConsumed = units,
            sourceLabel = sourceLabel
        )
    }

    private fun extractJsonAmount(json: String, keys: List<String>): Long? {
        for (key in keys) {
            val regex = Regex("\"$key\"\\s*:\\s*\"?(?:Rs\\.?|₹|INR)?\\s*([0-9,]+(?:\\.[0-9]{1,2})?)\"?", RegexOption.IGNORE_CASE)
            val match = regex.find(json) ?: continue
            val value = match.groupValues[1].replace(",", "").toDoubleOrNull()
            if (value != null && value > 0.0) {
                return value.roundToLong()
            }
        }
        return null
    }

    private fun extractJsonLong(json: String, keys: List<String>): Long? {
        for (key in keys) {
            val regex = Regex("\"$key\"\\s*:\\s*\"?([0-9,]+)\"?", RegexOption.IGNORE_CASE)
            val match = regex.find(json) ?: continue
            val value = match.groupValues[1].replace(",", "").toLongOrNull()
            if (value != null && value >= 0L) return value
        }
        return null
    }

    private fun extractJsonString(json: String, keys: List<String>): String {
        for (key in keys) {
            val regex = Regex("\"$key\"\\s*:\\s*\"([^\"]{1,80})\"", RegexOption.IGNORE_CASE)
            val match = regex.find(json) ?: continue
            val value = match.groupValues[1].trim()
            if (value.isNotBlank() && !value.equals("null", ignoreCase = true)) {
                return value
            }
        }
        return ""
    }

    private fun extractLabeledAmount(text: String, labels: List<String>): Long? {
        for (label in labels) {
            val regex = Regex(
                "(?i)$label\\s*[:\\-|\\s]+(?:Rs\\.?|₹|INR)?\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
            )
            val match = regex.find(text) ?: continue
            val parsed = match.groupValues[1].replace(",", "").toDoubleOrNull()
            if (parsed != null && parsed >= 1.0 && parsed <= 10_000_000.0) {
                return parsed.roundToLong()
            }
        }
        return null
    }

    private fun extractLabeledLong(text: String, labels: List<String>): Long? {
        for (label in labels) {
            val regex = Regex("(?i)$label\\s*[:\\-|\\s]+([0-9][0-9,]*)\\b")
            val match = regex.find(text) ?: continue
            val parsed = match.groupValues[1].replace(",", "").toLongOrNull()
            if (parsed != null && parsed in 1L..1_000_000L) {
                return parsed
            }
        }
        return null
    }

    private fun extractLabeledValue(text: String, labels: List<String>): String {
        for (label in labels) {
            val regex = Regex("(?i)$label\\s*[:\\-|\\s]+([A-Za-z0-9][A-Za-z0-9 .\\-/]{1,48})")
            val match = regex.find(text) ?: continue
            val cleaned = match.groupValues[1].substringBefore("|").trim()
            if (cleaned.isNotBlank()) return cleaned
        }
        return ""
    }
}
