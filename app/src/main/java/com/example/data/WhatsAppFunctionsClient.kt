package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class WhatsAppCloudApiResponse(
    val ok: Boolean,
    val message: String,
    val sentCount: Int = 0,
    val skippedCount: Int = 0,
    val duplicateCount: Int = 0,
    val failedCount: Int = 0,
    val whatsappMessageId: String = ""
)

/**
 * Secure HTTPS client for RentLedger Firebase Cloud Functions v2 WhatsApp endpoints.
 *
 * Security guarantees:
 * - Authenticates every request with the signed-in admin's Firebase Auth ID token
 *   (`Authorization: Bearer <idToken>`).
 * - Zero Meta WhatsApp tokens, App Secrets, or Verify Tokens exist in the Android client.
 * - Requires HTTPS base URL (refuses plaintext HTTP).
 */
class WhatsAppFunctionsClient(
    private val auth: FirebaseAuth = Firebase.auth
) {

    suspend fun sendIndividualBill(
        functionsBaseUrl: String,
        flatId: String,
        billingMonth: String
    ): Result<WhatsAppCloudApiResponse> = postFunction(
        functionsBaseUrl = functionsBaseUrl,
        endpointName = "sendIndividualBill",
        body = JSONObject().apply {
            put("flatId", flatId)
            put("billingMonth", billingMonth)
        }
    )

    suspend fun sendBulkEligibleBills(
        functionsBaseUrl: String,
        propertyId: String,
        billingMonth: String,
        adminConfirmed: Boolean
    ): Result<WhatsAppCloudApiResponse> = postFunction(
        functionsBaseUrl = functionsBaseUrl,
        endpointName = "sendBulkEligibleBills",
        body = JSONObject().apply {
            put("propertyId", propertyId)
            put("billingMonth", billingMonth)
            put("adminConfirmed", adminConfirmed)
        }
    )

    suspend fun sendPaymentReminder(
        functionsBaseUrl: String,
        flatId: String,
        billingMonth: String
    ): Result<WhatsAppCloudApiResponse> = postFunction(
        functionsBaseUrl = functionsBaseUrl,
        endpointName = "sendPaymentReminder",
        body = JSONObject().apply {
            put("flatId", flatId)
            put("billingMonth", billingMonth)
        }
    )

    suspend fun sendOverdueNotification(
        functionsBaseUrl: String,
        flatId: String,
        billingMonth: String
    ): Result<WhatsAppCloudApiResponse> = postFunction(
        functionsBaseUrl = functionsBaseUrl,
        endpointName = "sendOverdueNotification",
        body = JSONObject().apply {
            put("flatId", flatId)
            put("billingMonth", billingMonth)
        }
    )

    suspend fun sendPaymentConfirmation(
        functionsBaseUrl: String,
        flatId: String,
        billingMonth: String,
        amountPaid: Long,
        paymentMode: String,
        receiptNo: String
    ): Result<WhatsAppCloudApiResponse> = postFunction(
        functionsBaseUrl = functionsBaseUrl,
        endpointName = "sendPaymentConfirmation",
        body = JSONObject().apply {
            put("flatId", flatId)
            put("billingMonth", billingMonth)
            put("amountPaid", amountPaid)
            put("paymentMode", paymentMode)
            put("receiptNo", receiptNo)
        }
    )

    suspend fun resendFailedMessage(
        functionsBaseUrl: String,
        messageId: String
    ): Result<WhatsAppCloudApiResponse> = postFunction(
        functionsBaseUrl = functionsBaseUrl,
        endpointName = "resendFailedMessage",
        body = JSONObject().apply {
            put("messageId", messageId)
        }
    )

    suspend fun generateMonthlyBillsNow(
        functionsBaseUrl: String,
        propertyId: String,
        billingMonth: String
    ): Result<WhatsAppCloudApiResponse> = postFunction(
        functionsBaseUrl = functionsBaseUrl,
        endpointName = "generateMonthlyBillsNow",
        body = JSONObject().apply {
            put("propertyId", propertyId)
            put("billingMonth", billingMonth)
        }
    )

    suspend fun triggerMonthlyCycleBills(
        functionsBaseUrl: String,
        propertyId: String,
        billingMonth: String
    ): Result<WhatsAppCloudApiResponse> = postFunction(
        functionsBaseUrl = functionsBaseUrl,
        endpointName = "triggerMonthlyCycleBills",
        body = JSONObject().apply {
            put("propertyId", propertyId)
            put("billingMonth", billingMonth)
        }
    )

    private suspend fun postFunction(
        functionsBaseUrl: String,
        endpointName: String,
        body: JSONObject
    ): Result<WhatsAppCloudApiResponse> = withContext(Dispatchers.IO) {
        try {
            val cleanBase = functionsBaseUrl.trim().trimEnd('/')
            if (cleanBase.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Firebase Cloud Functions URL is not configured yet. Deploy `/functions` and set the HTTPS Functions Base URL in Automation Settings."
                    )
                )
            }
            if (!cleanBase.startsWith("https://", ignoreCase = true)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Functions Base URL must use HTTPS (e.g. https://asia-south1-<project>.cloudfunctions.net).")
                )
            }
            val currentUser = auth.currentUser
                ?: return@withContext Result.failure(IllegalStateException("Sign in with Google first."))
            val idToken = currentUser.getIdToken(false).await().token
                ?: return@withContext Result.failure(IllegalStateException("Unable to fetch Firebase Auth ID token."))

            val endpointUrl = URL("$cleanBase/$endpointName")
            val conn = (endpointUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val rawResponse = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()
            conn.disconnect()

            val json = runCatching { JSONObject(rawResponse) }.getOrElse { JSONObject() }
            if (code !in 200..299) {
                val errMsg = when (code) {
                    404 -> "Cloud Function '$endpointName' not deployed yet at $cleanBase (HTTP 404). Run 'firebase deploy --only functions' from Firebase CLI."
                    else -> json.optString("error").ifBlank { "Cloud Function HTTP $code error" }
                }
                return@withContext Result.failure(IllegalStateException(errMsg))
            }

            val sentCount = json.optInt("sentCount", if (json.optBoolean("sent", false)) 1 else 0)
            val skippedCount = json.optInt("skippedCount", if (json.optBoolean("skipped", false)) 1 else 0)
            val duplicateCount = json.optInt("duplicateCount", if (json.optBoolean("duplicatePrevented", false)) 1 else 0)
            val failedCount = json.optInt("failedCount", if (json.optBoolean("failed", false)) 1 else 0)
            val wamid = json.optString("whatsappMessageId", "")
            val reason = json.optString("reason", "")
            val errDetail = json.optString("errorMessage", "")

            val summary = when {
                json.has("createdCount") -> {
                    val created = json.optInt("createdCount", 0)
                    val existing = json.optInt("existingCount", 0)
                    "Generated $created new monthly bill(s); reused $existing existing bill(s)."
                }
                json.has("totalProcessed") -> {
                    "Bulk send complete: $sentCount sent, $duplicateCount duplicate skipped, $skippedCount ineligible, $failedCount failed."
                }
                json.optBoolean("sent", false) -> {
                    val testTag = if (json.optBoolean("isTestMessage", false)) " [TEST MODE]" else ""
                    "WhatsApp message accepted$testTag (${json.optString("tenantName")})."
                }
                json.optBoolean("duplicatePrevented", false) -> reason.ifBlank { "Duplicate message prevented." }
                json.optBoolean("skipped", false) -> reason.ifBlank { "Skipped tenant." }
                json.optBoolean("failed", false) -> errDetail.ifBlank { "Meta WhatsApp delivery failed." }
                else -> "Request completed."
            }

            Result.success(
                WhatsAppCloudApiResponse(
                    ok = failedCount == 0,
                    message = summary,
                    sentCount = sentCount,
                    skippedCount = skippedCount,
                    duplicateCount = duplicateCount,
                    failedCount = failedCount,
                    whatsappMessageId = wamid
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
