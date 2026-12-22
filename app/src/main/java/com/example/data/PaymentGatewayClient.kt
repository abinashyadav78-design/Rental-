package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import com.example.data.model.AutoPayManageAction
import com.example.data.model.AutoPayMethod
import com.example.data.model.DEFAULT_PAYMENT_FUNCTIONS_BASE_URL
import com.example.data.model.DEFAULT_RAZORPAY_PAYMENT_LINK
import com.example.data.model.PaymentGatewayConfig
import com.example.data.model.SubscriptionPlanTier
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
import java.net.URI
import java.net.URL

data class SubscriptionCheckoutResponse(
    val gatewaySubscriptionId: String,
    val gatewayPlanId: String,
    val checkoutUrl: String,
    val planTier: SubscriptionPlanTier,
    val amountInr: Long,
    val autoPayEnabled: Boolean,
    val status: String
)

data class AutoPayManageResponse(
    val action: AutoPayManageAction,
    val status: String,
    val autoPayActive: Boolean,
    val gatewaySubscriptionId: String
)

/**
 * Thrown when the configured Cloud Functions endpoint responds with HTTP 404
 * (the backend function has not been deployed at that URL yet).
 */
class PaymentBackendNotDeployedException(
    val attemptedUrl: String,
    val endpointName: String
) : IllegalStateException(
    "Payment backend function '$endpointName' is not deployed at $attemptedUrl yet."
)

/**
 * Authenticated HTTPS client for RentLedger Razorpay Payment Gateway Cloud Functions v2,
 * plus verified Razorpay hosted link & direct Android UPI intent checkout helpers.
 *
 * Security invariants:
 * - Authenticates every Cloud Functions request with the signed-in user's Firebase Auth ID token.
 * - Zero Razorpay API secrets exist in the Android client.
 * - Rejects plaintext HTTP or private/loopback/link-local endpoints and allows launching only
 *   verified HTTPS Razorpay checkout hosts inside Chrome Custom Tabs or strictly validated `upi://pay` intents.
 */
class PaymentGatewayClient(
    private val auth: FirebaseAuth = Firebase.auth
) {
    suspend fun createSubscriptionCheckout(
        functionsBaseUrl: String,
        planTier: SubscriptionPlanTier,
        autoPayEnabled: Boolean,
        paymentMethod: AutoPayMethod
    ): Result<SubscriptionCheckoutResponse> = postEndpoint(
        functionsBaseUrl = functionsBaseUrl,
        endpointName = "createSubscriptionCheckout",
        body = JSONObject().apply {
            put("planTier", planTier.name)
            put("autoPayEnabled", autoPayEnabled)
            put("paymentMethod", paymentMethod.name)
        }
    ).mapCatching { json ->
        val checkoutUrl = json.optString("checkoutUrl").trim()
        if (!isTrustedRazorpayCheckoutUrl(checkoutUrl)) {
            throw IllegalStateException("Payment gateway returned an untrusted checkout URL.")
        }
        SubscriptionCheckoutResponse(
            gatewaySubscriptionId = json.optString("gatewaySubscriptionId"),
            gatewayPlanId = json.optString("gatewayPlanId"),
            checkoutUrl = checkoutUrl,
            planTier = SubscriptionPlanTier.fromRaw(json.optString("planTier", planTier.name)),
            amountInr = json.optLong("amountInr", planTier.defaultPriceInr),
            autoPayEnabled = json.optBoolean("autoPayEnabled", autoPayEnabled),
            status = json.optString("status", "CREATED")
        )
    }

    suspend fun manageSubscriptionAutoPay(
        functionsBaseUrl: String,
        action: AutoPayManageAction,
        cancelAtCycleEnd: Boolean = false
    ): Result<AutoPayManageResponse> = postEndpoint(
        functionsBaseUrl = functionsBaseUrl,
        endpointName = "manageSubscriptionAutoPay",
        body = JSONObject().apply {
            put("action", action.name)
            put("cancelAtCycleEnd", cancelAtCycleEnd)
        }
    ).map { json ->
        AutoPayManageResponse(
            action = action,
            status = json.optString("status", "ACTIVE"),
            autoPayActive = json.optBoolean("autoPayActive", false),
            gatewaySubscriptionId = json.optString("gatewaySubscriptionId")
        )
    }

    private suspend fun postEndpoint(
        functionsBaseUrl: String,
        endpointName: String,
        body: JSONObject
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val effectiveBase = functionsBaseUrl.trim().trimEnd('/').ifBlank {
                DEFAULT_PAYMENT_FUNCTIONS_BASE_URL
            }
            if (!isValidFunctionsHttpsBaseUrl(effectiveBase)) {
                return@withContext Result.failure(
                    IllegalArgumentException(
                        "Configure a valid HTTPS Firebase Cloud Functions URL or Razorpay link in Payment Gateway Configuration."
                    )
                )
            }
            val currentUser = auth.currentUser
                ?: return@withContext Result.failure(IllegalStateException("Please sign in first."))
            val idToken = currentUser.getIdToken(false).await().token
                ?: return@withContext Result.failure(IllegalStateException("Unable to fetch Firebase Auth token."))

            val candidateUrls = buildCandidateUrls(effectiveBase, endpointName)
            var lastCode = 0
            var lastJson = JSONObject()
            var lastTargetUrl = candidateUrls.first()

            for (targetUrl in candidateUrls) {
                lastTargetUrl = targetUrl
                val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12_000
                    readTimeout = 25_000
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
                lastCode = code
                lastJson = json
                if (code in 200..299) {
                    return@withContext Result.success(json)
                }
                if (code != 404) {
                    break
                }
            }

            if (lastCode == 404) {
                return@withContext Result.failure(
                    PaymentBackendNotDeployedException(
                        attemptedUrl = candidateUrls.first(),
                        endpointName = endpointName
                    )
                )
            }

            val errMsg = when (lastCode) {
                401, 403 -> lastJson.optString("error").ifBlank {
                    "Authorization failed (HTTP $lastCode). Please sign out and sign back in, or verify invoker permissions for '$endpointName'."
                }
                else -> lastJson.optString("error").ifBlank {
                    "Payment Gateway HTTP $lastCode error ($lastTargetUrl)"
                }
            }
            Result.failure(IllegalStateException(errMsg))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private val TRUSTED_CHECKOUT_HOSTS = setOf(
            "rzp.io",
            "razorpay.me",
            "api.razorpay.com",
            "checkout.razorpay.com",
            "pages.razorpay.com"
        )

        private val UPI_VPA_REGEX =
            Regex("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z0-9](?:[a-zA-Z0-9.-]{0,30}[a-zA-Z0-9])?$")
        private val PRIVATE_172_REGEX = Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\..*")

        fun isValidFunctionsHttpsBaseUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (trimmed.isBlank() || !trimmed.startsWith("https://", ignoreCase = true)) return false
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
            val host = uri.host?.lowercase()?.trim().orEmpty()
            if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
            if (host == "127.0.0.1" || host == "0.0.0.0" || host == "::1" || host == "[::1]" ||
                host.startsWith("10.") || host.startsWith("192.168.") ||
                host.startsWith("169.254.") || PRIVATE_172_REGEX.matches(host)
            ) {
                return false
            }
            return true
        }

        fun isTrustedRazorpayCheckoutUrl(rawUrl: String): Boolean {
            val trimmed = rawUrl.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true)) return false
            val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
            val host = uri.host?.lowercase()?.trim().orEmpty()
            return TRUSTED_CHECKOUT_HOSTS.any { allowed ->
                host == allowed || host.endsWith(".$allowed")
            }
        }

        /**
         * Resolves a direct verified Razorpay Hosted Payment/Subscription Link if configured
         * for the selected plan tier (e.g. `https://razorpay.me/...`, `https://rzp.io/l/...`, or
         * `https://pages.razorpay.com/...`), configured in `functionsBaseUrl`, or falling back to
         * the default verified Razorpay.me link when no custom Cloud Functions URL is configured.
         */
        fun resolveDirectCheckoutUrl(
            config: PaymentGatewayConfig,
            tier: SubscriptionPlanTier
        ): String? {
            val planField = config.planIdForTier(tier).trim()
            if (isTrustedRazorpayCheckoutUrl(planField)) {
                return planField
            }
            val baseField = config.functionsBaseUrl.trim().trimEnd('/')
            if (isTrustedRazorpayCheckoutUrl(baseField)) {
                return baseField
            }
            if (baseField.isBlank() ||
                baseField.equals(DEFAULT_PAYMENT_FUNCTIONS_BASE_URL, ignoreCase = true)
            ) {
                return DEFAULT_RAZORPAY_PAYMENT_LINK
            }
            return null
        }

        fun isValidUpiVpa(rawVpa: String): Boolean =
            UPI_VPA_REGEX.matches(rawVpa.trim())

        fun buildUpiPaymentUri(
            upiId: String,
            payeeName: String,
            amountInr: Long,
            transactionNote: String,
            transactionRef: String
        ): Uri? {
            val cleanVpa = upiId.trim()
            if (!isValidUpiVpa(cleanVpa)) return null
            val safeAmount = amountInr.coerceIn(1L, 1_000_000L)
            val cleanName = payeeName.trim().ifBlank { "Rent Hisab" }.take(60)
            val cleanNote = transactionNote.trim().ifBlank { "Rent Hisab Plan" }.take(80)
            val cleanRef = transactionRef.replace(Regex("[^a-zA-Z0-9_-]"), "").take(35)
                .ifBlank { "RL${System.currentTimeMillis()}" }

            return Uri.Builder()
                .scheme("upi")
                .authority("pay")
                .appendQueryParameter("pa", cleanVpa)
                .appendQueryParameter("pn", cleanName)
                .appendQueryParameter("am", "$safeAmount.00")
                .appendQueryParameter("cu", "INR")
                .appendQueryParameter("tn", cleanNote)
                .appendQueryParameter("tr", cleanRef)
                .build()
        }

        fun hasInstalledUpiApp(context: Context): Boolean {
            val probeIntent = Intent(Intent.ACTION_VIEW, "upi://pay".toUri())
            return try {
                val matches = context.packageManager.queryIntentActivities(probeIntent, 0)
                matches.isNotEmpty()
            } catch (_: Exception) {
                false
            }
        }

        fun launchUpiAppCheckout(
            context: Context,
            upiId: String,
            payeeName: String,
            amountInr: Long,
            transactionNote: String,
            transactionRef: String
        ): Boolean {
            val uri = buildUpiPaymentUri(
                upiId = upiId,
                payeeName = payeeName,
                amountInr = amountInr,
                transactionNote = transactionNote,
                transactionRef = transactionRef
            ) ?: return false

            val upiIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val handlers = try {
                context.packageManager.queryIntentActivities(upiIntent, 0)
            } catch (_: Exception) {
                emptyList()
            }
            if (handlers.isEmpty()) {
                return false
            }

            return try {
                val chooser = Intent.createChooser(upiIntent, "Pay with UPI App").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                true
            } catch (_: Exception) {
                false
            }
        }

        private fun toKebabCase(endpointName: String): String =
            endpointName.replace(Regex("([a-z])([A-Z])"), "$1-$2").lowercase()

        fun resolveEndpointUrl(baseUrl: String, endpointName: String): String {
            val clean = baseUrl.trim().trimEnd('/')
            val parsedHost = runCatching { URI(clean).host?.lowercase().orEmpty() }.getOrDefault("")
            val lowerEndpoint = endpointName.lowercase()
            val kebabEndpoint = toKebabCase(endpointName)

            // Handle Cloud Run Gen 2 sibling function URLs (e.g. createsubscriptioncheckout-xxx-el.a.run.app)
            if (parsedHost.endsWith(".a.run.app")) {
                if (parsedHost.startsWith("$lowerEndpoint-")) {
                    return clean
                }
                val knownPrefixes = listOf("createsubscriptioncheckout-", "managesubscriptionautopay-")
                val matchedPrefix = knownPrefixes.firstOrNull { parsedHost.startsWith(it) }
                if (matchedPrefix != null) {
                    val siblingHost = parsedHost.replaceFirst(matchedPrefix, "$lowerEndpoint-")
                    return "https://$siblingHost"
                }
            }

            return when {
                clean.endsWith("/$endpointName", ignoreCase = true) -> clean
                clean.endsWith("/$kebabEndpoint", ignoreCase = true) -> clean
                else -> "$clean/$endpointName"
            }
        }

        fun buildCandidateUrls(baseUrl: String, endpointName: String): List<String> {
            val clean = baseUrl.trim().trimEnd('/')
            val primary = resolveEndpointUrl(clean, endpointName)
            val candidates = linkedSetOf(primary)
            val kebabEndpoint = toKebabCase(endpointName)
            if (primary.endsWith("/$endpointName", ignoreCase = true)) {
                val parsedHost = runCatching { URI(clean).host?.lowercase().orEmpty() }.getOrDefault("")
                if (parsedHost.endsWith(".cloudfunctions.net") && parsedHost.startsWith("asia-south1-")) {
                    val usCentralBase = clean.replaceFirst("https://asia-south1-", "https://us-central1-")
                    candidates.add("$usCentralBase/$endpointName")
                } else if (!parsedHost.endsWith(".cloudfunctions.net") && !parsedHost.endsWith(".a.run.app")) {
                    candidates.add("$clean/$kebabEndpoint")
                }
            }
            return candidates.toList()
        }

        fun launchCheckoutInCustomTab(context: Context, checkoutUrl: String): Boolean {
            if (!isTrustedRazorpayCheckoutUrl(checkoutUrl)) return false
            val checkoutUri = checkoutUrl.toUri()
            return try {
                val customTabsIntent = CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                customTabsIntent.launchUrl(context, checkoutUri)
                true
            } catch (_: Exception) {
                try {
                    val fallback = Intent(Intent.ACTION_VIEW, checkoutUri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(fallback)
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }
    }
}
