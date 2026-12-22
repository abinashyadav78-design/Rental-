package com.example.ui.auth

import android.app.Activity
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.AuthAmber400
import com.example.ui.theme.AuthEmerald200
import com.example.ui.theme.AuthEmerald400
import com.example.ui.theme.AuthEmerald500
import com.example.ui.theme.AuthEmerald600
import com.example.ui.theme.AuthEmerald700
import com.example.ui.theme.AuthEmerald900
import com.example.ui.theme.AuthEmerald950
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthMissingActivityForRecaptchaException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

internal data class CountryDialOption(
    val code: String,
    val shortLabel: String,
    val countryName: String
)

internal val SUPPORTED_COUNTRY_CODES = listOf(
    CountryDialOption("+91", "IN", "India"),
    CountryDialOption("+1", "US", "United States"),
    CountryDialOption("+44", "UK", "United Kingdom"),
    CountryDialOption("+971", "AE", "UAE"),
    CountryDialOption("+61", "AU", "Australia"),
    CountryDialOption("+65", "SG", "Singapore")
)

internal data class PhoneOtpUiState(
    val isExpanded: Boolean = false,
    val countryCode: String = "+91",
    val phoneNumber: String = "",
    val otpCode: String = "",
    val verificationId: String? = null,
    val sentToFormattedPhone: String = "",
    val resendCountdownSeconds: Int = 0,
    val isSendingOtp: Boolean = false,
    val isVerifyingOtp: Boolean = false,
    val infoMessage: String? = null
) {
    val isAwaitingOtp: Boolean get() = !verificationId.isNullOrBlank()
    val isBusy: Boolean get() = isSendingOtp || isVerifyingOtp
}

internal fun sanitizePhoneDigits(raw: String): String =
    raw.filter { it.isDigit() }.take(15)

internal fun sanitizeOtpDigits(raw: String): String =
    raw.filter { it.isDigit() }.take(6)

internal fun normalizeCountryDialCode(raw: String): String {
    val digits = raw.filter { it.isDigit() }.take(4)
    return if (digits.isBlank()) "+91" else "+$digits"
}

/**
 * Validates and formats the user-entered phone number into strict E.164 format (e.g. +919876543210).
 * Returns Pair(e164Number, validationErrorMessage).
 */
internal fun validateAndFormatPhoneForOtp(
    countryCode: String,
    rawPhone: String
): Pair<String?, String?> {
    val normalizedCode = normalizeCountryDialCode(countryCode)
    val digits = sanitizePhoneDigits(rawPhone).let { d ->
        when {
            normalizedCode == "+91" && d.length == 11 && d.startsWith("0") -> d.drop(1)
            normalizedCode == "+91" && d.length == 12 && d.startsWith("91") -> d.drop(2)
            else -> d
        }
    }
    if (digits.isBlank()) {
        return null to "Please enter your mobile number."
    }
    if (normalizedCode == "+91" && digits.length != 10) {
        return null to "Please enter a valid 10-digit Indian mobile number."
    }
    if (digits.length < 7 || digits.length > 15) {
        return null to "Please enter a valid mobile number (7 to 15 digits)."
    }
    return "$normalizedCode$digits" to null
}

internal fun formatDisplayPhone(countryCode: String, rawPhone: String): String {
    val normalizedCode = normalizeCountryDialCode(countryCode)
    val digits = sanitizePhoneDigits(rawPhone).let { d ->
        when {
            normalizedCode == "+91" && d.length == 11 && d.startsWith("0") -> d.drop(1)
            normalizedCode == "+91" && d.length == 12 && d.startsWith("91") -> d.drop(2)
            else -> d
        }
    }
    return if (normalizedCode == "+91" && digits.length == 10) {
        "$normalizedCode ${digits.substring(0, 5)} ${digits.substring(5)}"
    } else {
        "$normalizedCode $digits"
    }
}

private val BRACKETED_DETAIL_REGEX = Regex("""\[\s*([^\[\]]+?)\s*]""")

internal fun extractBracketedServerDetail(rawMessage: String): String? {
    val match = BRACKETED_DETAIL_REGEX.findAll(rawMessage).lastOrNull() ?: return null
    val detail = match.groupValues.getOrNull(1)?.trim().orEmpty()
    return detail.takeIf { it.isNotBlank() }
}

internal fun resolveActiveFirebaseProjectId(): String =
    runCatching { FirebaseApp.getInstance().options.projectId.orEmpty().trim() }
        .getOrDefault("")

private fun shouldRetryWithRecaptchaFallback(error: Throwable): Boolean {
    val code = (error as? FirebaseAuthException)?.errorCode?.lowercase().orEmpty()
    val msg = (error.localizedMessage ?: error.message).orEmpty().lowercase()
    return code.contains("missing_client_identifier") ||
        code.contains("captcha") ||
        code.contains("app_not_authorized") ||
        msg.contains("play_integrity") ||
        msg.contains("play integrity") ||
        msg.contains("recaptcha") ||
        msg.contains("safety_net") ||
        msg.contains("17028") ||
        msg.contains("17499") ||
        msg.contains("17093") ||
        msg.contains("missing a valid app identifier")
}

internal fun formatPhoneAuthError(
    error: Throwable,
    activeProjectId: String = resolveActiveFirebaseProjectId()
): String {
    if (error is FirebaseTooManyRequestsException) {
        return "Too many OTP requests from this device. Please wait a few minutes and try again."
    }
    if (error is FirebaseAuthMissingActivityForRecaptchaException) {
        return "Unable to launch verification check. Please retry from the app screen."
    }
    val code = (error as? FirebaseAuthException)?.errorCode?.lowercase().orEmpty()
    val rawMessage = error.localizedMessage ?: error.message.orEmpty()
    val message = rawMessage.lowercase()
    val serverDetail = extractBracketedServerDetail(rawMessage)
    val projectLabel = activeProjectId.takeIf { it.isNotBlank() }
    val projectSuffix = projectLabel?.let { " (project $it)" }.orEmpty()

    return when {
        message.contains("billing_not_enabled") || code.contains("billing") ||
            message.contains("billing plan") ->
            "Firebase requires the Blaze billing plan for live SMS OTPs$projectSuffix, or add a test phone number in Firebase Console -> Authentication -> Sign-in method -> Phone."
        message.contains("sms_region") || message.contains("region policy") ||
            message.contains("region enabled") || message.contains("sms unable to be sent") ||
            message.contains("region_not_allowed") || message.contains("sms_not_allowed") ||
            message.contains("country not allowed") ->
            "SMS OTP to this country is blocked by Firebase SMS Region Policy$projectSuffix. In Firebase Console -> Authentication -> Settings -> SMS region policy, allow your country (e.g. India +91) and click Save."
        code.contains("app_check") || message.contains("app_check") ||
            message.contains("app check") || message.contains("attestation") ->
            "Firebase App Check blocked Phone OTP$projectSuffix. Register your debug token or disable App Check enforcement for Authentication in Firebase Console."
        code.contains("operation_not_allowed") || code.contains("operation-not-allowed") ||
            message.contains("operation is not allowed") || message.contains("provider is disabled") -> {
            val detailPart = serverDetail?.let { " Server detail: $it." }.orEmpty()
            val targetProject = projectLabel?.let { "project '$it'" } ?: "this app's Firebase project"
            "Firebase rejected Phone OTP for $targetProject.$detailPart Confirm Authentication -> Sign-in method -> Phone is enabled & saved, and allow your country under Authentication -> Settings -> SMS region policy in $targetProject."
        }
        code.contains("invalid_phone_number") || code.contains("invalid-phone-number") ->
            "The phone number format is invalid. Check your country code and mobile number."
        code.contains("invalid_verification_code") || code.contains("invalid-verification-code") ->
            "Incorrect OTP code. Please check the 6-digit SMS code and try again."
        code.contains("session_expired") || code.contains("session-expired") || code.contains("code_expired") ->
            "This OTP has expired. Tap Resend OTP to receive a new 6-digit code."
        code.contains("too_many_requests") || code.contains("too-many-requests") || code.contains("quota_exceeded") ->
            "SMS OTP limit temporarily reached. Please wait a moment and try again."
        message.contains("recaptcha enterprise") || message.contains("sitekey") ->
            "reCAPTCHA Enterprise is not configured for Phone OTP on this Firebase project$projectSuffix. Use Sign in with Google, or add a Play Integrity / test phone number in Firebase Console."
        shouldRetryWithRecaptchaFallback(error) ->
            "App verification failed (Play Integrity / reCAPTCHA)$projectSuffix. Add SHA-256 fingerprint in Firebase Console Project Settings and enable Play Integrity API, or use a Firebase test phone number."
        code.contains("network") || message.contains("network error") ->
            "Network error while contacting SMS verification service. Check your internet connection and retry."
        error is FirebaseAuthInvalidCredentialsException ->
            "Invalid phone number or verification code. Please double-check and try again."
        else ->
            rawMessage.takeIf { it.isNotBlank() }
                ?: "Phone authentication failed. Please try again."
    }
}

/**
 * Initiates Firebase Phone Number Authentication via SMS OTP.
 * Automatically retries once using Chrome Custom Tabs reCAPTCHA fallback if Play Integrity rejects an emulator/debug build.
 */
internal fun startPhoneNumberVerification(
    activity: Activity,
    e164PhoneNumber: String,
    resendToken: PhoneAuthProvider.ForceResendingToken?,
    scope: CoroutineScope,
    onAutoVerifiedSuccess: () -> Unit,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onError: (String) -> Unit,
    allowRecaptchaFallbackRetry: Boolean = true,
    preferRecaptchaDirectly: Boolean = false,
    onStatusUpdate: (String) -> Unit = {},
    onCodeAutoRetrievalTimeout: (verificationId: String) -> Unit = {},
    onFallbackToRecaptcha: () -> Unit = {}
) {
    val auth = Firebase.auth
    val useRecaptchaFirst = preferRecaptchaDirectly || !allowRecaptchaFallbackRetry
    try {
        auth.useAppLanguage()
        auth.firebaseAuthSettings.forceRecaptchaFlowForTesting(useRecaptchaFirst)
    } catch (_: Exception) {
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            try {
                auth.firebaseAuthSettings.forceRecaptchaFlowForTesting(false)
            } catch (_: Exception) {
            }
            scope.launch(Dispatchers.Main.immediate) {
                try {
                    auth.signInWithCredential(credential).await()
                    onAutoVerifiedSuccess()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("Auth", "Phone auto-verification sign-in failed", e)
                    onError(formatPhoneAuthError(e))
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            val errorCode = (e as? FirebaseAuthException)?.errorCode ?: "UNKNOWN"
            val projectId = resolveActiveFirebaseProjectId()
            Log.w(
                "Auth",
                "Phone verification failed (project=$projectId, code=$errorCode, fallbackRetry=$allowRecaptchaFallbackRetry): ${e.message}",
                e
            )
            if (allowRecaptchaFallbackRetry && !preferRecaptchaDirectly && shouldRetryWithRecaptchaFallback(e)) {
                Log.i("Auth", "Retrying phone verification via Chrome Custom Tabs reCAPTCHA fallback")
                scope.launch(Dispatchers.Main.immediate) {
                    onFallbackToRecaptcha()
                    onStatusUpdate("Opening security check (reCAPTCHA)… Complete it to receive your SMS OTP.")
                }
                startPhoneNumberVerification(
                    activity = activity,
                    e164PhoneNumber = e164PhoneNumber,
                    resendToken = resendToken,
                    scope = scope,
                    onAutoVerifiedSuccess = onAutoVerifiedSuccess,
                    onCodeSent = onCodeSent,
                    onError = onError,
                    allowRecaptchaFallbackRetry = false,
                    preferRecaptchaDirectly = true,
                    onStatusUpdate = onStatusUpdate,
                    onCodeAutoRetrievalTimeout = onCodeAutoRetrievalTimeout,
                    onFallbackToRecaptcha = onFallbackToRecaptcha
                )
                return
            }
            try {
                auth.firebaseAuthSettings.forceRecaptchaFlowForTesting(false)
            } catch (_: Exception) {
            }
            scope.launch(Dispatchers.Main.immediate) {
                onError(formatPhoneAuthError(e))
            }
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            try {
                auth.firebaseAuthSettings.forceRecaptchaFlowForTesting(false)
            } catch (_: Exception) {
            }
            scope.launch(Dispatchers.Main.immediate) {
                onCodeSent(verificationId, token)
            }
        }

        override fun onCodeAutoRetrievalTimeOut(verificationId: String) {
            scope.launch(Dispatchers.Main.immediate) {
                onCodeAutoRetrievalTimeout(verificationId)
            }
        }
    }

    try {
        val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(e164PhoneNumber)
            .setTimeout(30L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
        if (resendToken != null) {
            optionsBuilder.setForceResendingToken(resendToken)
        }
        PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
    } catch (e: Exception) {
        try {
            auth.firebaseAuthSettings.forceRecaptchaFlowForTesting(false)
        } catch (_: Exception) {
        }
        Log.e("Auth", "Failed to start phone verification", e)
        scope.launch(Dispatchers.Main.immediate) {
            onError(formatPhoneAuthError(e))
        }
    }
}

/**
 * Verifies a 6-digit SMS OTP code against Firebase Authentication and completes sign-in.
 */
internal fun verifyPhoneOtpCode(
    verificationId: String,
    otpCode: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val sanitizedCode = sanitizeOtpDigits(otpCode)
    if (sanitizedCode.length != 6) {
        onError("Please enter the complete 6-digit OTP sent to your phone.")
        return
    }
    scope.launch {
        try {
            val credential = PhoneAuthProvider.getCredential(verificationId, sanitizedCode)
            Firebase.auth.signInWithCredential(credential).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "OTP verification failed", e)
            onError(formatPhoneAuthError(e))
        }
    }
}

@Composable
internal fun PhoneOtpAuthSection(
    state: PhoneOtpUiState,
    isAnyAuthBusy: Boolean,
    onToggleExpand: (Boolean) -> Unit,
    onCountryCodeChange: (String) -> Unit,
    onPhoneNumberChange: (String) -> Unit,
    onOtpCodeChange: (String) -> Unit,
    onSendOtpClick: () -> Unit,
    onVerifyOtpClick: () -> Unit,
    onResendOtpClick: () -> Unit,
    onChangeNumberClick: () -> Unit,
    onCancelSendOtpClick: () -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Subtle luxury "OR" divider between Gmail Sign-In and Phone OTP
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = AuthEmerald400.copy(alpha = 0.24f)
            )
            Text(
                text = stringResource(R.string.auth_or_divider).uppercase(),
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp,
                letterSpacing = 1.4.sp,
                color = AuthEmerald200.copy(alpha = 0.72f)
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                color = AuthEmerald400.copy(alpha = 0.24f)
            )
        }

        if (!state.isExpanded) {
            // Frosted Obsidian-Emerald Phone & OTP CTA button
            val phoneBtnShape = RoundedCornerShape(16.dp)
            OutlinedButton(
                onClick = { onToggleExpand(true) },
                enabled = !isAnyAuthBusy,
                shape = phoneBtnShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                border = BorderStroke(1.dp, AuthEmerald400.copy(alpha = 0.42f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = AuthEmerald950.copy(alpha = 0.68f),
                    contentColor = Color.White,
                    disabledContainerColor = AuthEmerald950.copy(alpha = 0.4f),
                    disabledContentColor = Color.White.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("phone_otp_toggle_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(AuthEmerald500.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhoneAndroid,
                        contentDescription = null,
                        tint = AuthEmerald400,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.auth_sign_in_phone_otp),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Color.White
                )
            }
        }

        AnimatedVisibility(
            visible = state.isExpanded,
            enter = expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = shrinkVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ) + fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = AuthEmerald950.copy(alpha = 0.84f),
                border = BorderStroke(1.dp, AuthEmerald400.copy(alpha = 0.36f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phone_otp_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Card Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(AuthEmerald500.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.isAwaitingOtp) Icons.Rounded.Sms else Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    tint = AuthEmerald400,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (state.isAwaitingOtp) {
                                        stringResource(R.string.auth_verify_otp_title)
                                    } else {
                                        stringResource(R.string.auth_phone_otp_title)
                                    },
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = if (state.isAwaitingOtp) {
                                        "Sent to ${state.sentToFormattedPhone}"
                                    } else {
                                        stringResource(R.string.auth_phone_otp_subtitle)
                                    },
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 11.5.sp,
                                    color = AuthEmerald200.copy(alpha = 0.78f)
                                )
                            }
                        }

                        IconButton(
                            onClick = { onToggleExpand(false) },
                            enabled = !state.isBusy,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("phone_otp_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close phone OTP login",
                                tint = AuthEmerald200.copy(alpha = 0.8f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Success/info status chip (e.g. OTP sent)
                    if (!state.infoMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AuthEmerald600.copy(alpha = 0.24f),
                            border = BorderStroke(1.dp, AuthEmerald400.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.infoMessage,
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = AuthEmerald200,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = state.isAwaitingOtp,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "phone_otp_step_transition"
                    ) { awaitingOtp ->
                        if (!awaitingOtp) {
                            PhoneNumberEntryStep(
                                countryCode = state.countryCode,
                                phoneNumber = state.phoneNumber,
                                isSending = state.isSendingOtp,
                                enabled = !isAnyAuthBusy,
                                onCountryCodeChange = onCountryCodeChange,
                                onPhoneNumberChange = onPhoneNumberChange,
                                onSendOtpClick = onSendOtpClick,
                                onCancelSendOtpClick = onCancelSendOtpClick
                            )
                        } else {
                            OtpVerificationStep(
                                otpCode = state.otpCode,
                                resendCountdownSeconds = state.resendCountdownSeconds,
                                isVerifying = state.isVerifyingOtp,
                                isResending = state.isSendingOtp,
                                enabled = !isAnyAuthBusy,
                                onOtpCodeChange = onOtpCodeChange,
                                onVerifyOtpClick = onVerifyOtpClick,
                                onResendOtpClick = onResendOtpClick,
                                onChangeNumberClick = onChangeNumberClick
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneNumberEntryStep(
    countryCode: String,
    phoneNumber: String,
    isSending: Boolean,
    enabled: Boolean,
    onCountryCodeChange: (String) -> Unit,
    onPhoneNumberChange: (String) -> Unit,
    onSendOtpClick: () -> Unit,
    onCancelSendOtpClick: () -> Unit = {}
) {
    var showCountryMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Country Dial Code Selector
            Box {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, AuthEmerald400.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = enabled) { showCountryMenu = true }
                        .testTag("phone_country_code_selector")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = countryCode,
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Color.White
                        )
                        Icon(
                            imageVector = Icons.Rounded.ArrowDropDown,
                            contentDescription = "Select country code",
                            tint = AuthEmerald400,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = showCountryMenu,
                    onDismissRequest = { showCountryMenu = false }
                ) {
                    SUPPORTED_COUNTRY_CODES.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "${option.shortLabel}  ${option.code} (${option.countryName})",
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 13.sp
                                )
                            },
                            onClick = {
                                onCountryCodeChange(option.code)
                                showCountryMenu = false
                            }
                        )
                    }
                }
            }

            // Mobile Number Input
            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { onPhoneNumberChange(sanitizePhoneDigits(it)) },
                enabled = enabled,
                singleLine = true,
                placeholder = {
                    Text(
                        text = if (countryCode == "+91") "10-digit mobile number" else "Mobile number",
                        fontFamily = PlusJakartaSansFontFamily,
                        fontSize = 13.5.sp,
                        color = AuthEmerald200.copy(alpha = 0.5f)
                    )
                },
                textStyle = TextStyle(
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Color.White,
                    letterSpacing = 0.8.sp
                ),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { if (enabled) onSendOtpClick() }
                ),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AuthEmerald400,
                    unfocusedBorderColor = AuthEmerald400.copy(alpha = 0.35f),
                    focusedContainerColor = Color.White.copy(alpha = 0.08f),
                    unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
                    cursorColor = AuthAmber400,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("phone_number_input")
            )
        }

        val sendShape = RoundedCornerShape(14.dp)
        Button(
            onClick = onSendOtpClick,
            enabled = enabled && phoneNumber.length >= 7,
            shape = sendShape,
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = Color.White,
                disabledContainerColor = AuthEmerald900.copy(alpha = 0.5f),
                disabledContentColor = Color.White.copy(alpha = 0.55f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(AuthEmerald600, AuthEmerald700, AuthEmerald900),
                        start = Offset(0f, 0f),
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                    ),
                    shape = sendShape
                )
                .testTag("send_otp_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isSending) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.auth_sending_otp),
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.auth_send_otp),
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
            }
        }

        if (isSending) {
            TextButton(
                onClick = onCancelSendOtpClick,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .minimumInteractiveComponentSize()
                    .testTag("cancel_send_otp_button")
            ) {
                Text(
                    text = "Taking too long? Cancel & retry",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                    color = AuthEmerald200
                )
            }
        }
    }
}

@Composable
private fun OtpVerificationStep(
    otpCode: String,
    resendCountdownSeconds: Int,
    isVerifying: Boolean,
    isResending: Boolean,
    enabled: Boolean,
    onOtpCodeChange: (String) -> Unit,
    onVerifyOtpClick: () -> Unit,
    onResendOtpClick: () -> Unit,
    onChangeNumberClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = otpCode,
            onValueChange = { onOtpCodeChange(sanitizeOtpDigits(it)) },
            enabled = enabled,
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = AuthEmerald400,
                    modifier = Modifier.size(18.dp)
                )
            },
            placeholder = {
                Text(
                    text = "Enter 6-digit OTP",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontSize = 14.sp,
                    color = AuthEmerald200.copy(alpha = 0.55f)
                )
            },
            textStyle = TextStyle(
                fontFamily = PlusJakartaSansFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = Color.White,
                letterSpacing = 6.sp,
                textAlign = TextAlign.Center
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = { if (enabled && otpCode.length == 6) onVerifyOtpClick() }
            ),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AuthEmerald400,
                unfocusedBorderColor = AuthEmerald400.copy(alpha = 0.35f),
                focusedContainerColor = Color.White.copy(alpha = 0.08f),
                unfocusedContainerColor = Color.White.copy(alpha = 0.06f),
                cursorColor = AuthAmber400,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("otp_code_input")
        )

        val verifyShape = RoundedCornerShape(14.dp)
        Button(
            onClick = onVerifyOtpClick,
            enabled = enabled && otpCode.length == 6,
            shape = verifyShape,
            contentPadding = PaddingValues(0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = Color.White,
                disabledContainerColor = AuthEmerald900.copy(alpha = 0.5f),
                disabledContentColor = Color.White.copy(alpha = 0.55f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(AuthEmerald600, AuthEmerald700, AuthEmerald900),
                        start = Offset(0f, 0f),
                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                    ),
                    shape = verifyShape
                )
                .testTag("verify_otp_button")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.auth_verifying_otp),
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                } else {
                    Text(
                        text = stringResource(R.string.auth_verify_otp_cta),
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
            }
        }

        // Secondary actions: Change Number & Resend OTP
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onChangeNumberClick,
                enabled = enabled,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("change_phone_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = AuthEmerald200,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.auth_change_number),
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = AuthEmerald200
                )
            }

            if (resendCountdownSeconds > 0) {
                Text(
                    text = "Resend in ${resendCountdownSeconds}s",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = AuthEmerald200.copy(alpha = 0.65f),
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            } else {
                TextButton(
                    onClick = onResendOtpClick,
                    enabled = enabled && !isResending,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("resend_otp_button")
                ) {
                    Text(
                        text = if (isResending) "Sending…" else stringResource(R.string.auth_resend_otp),
                        fontFamily = PlusJakartaSansFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = AuthAmber400
                    )
                }
            }
        }
    }
}
