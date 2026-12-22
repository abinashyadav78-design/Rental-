package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.theme.AuthAmber100
import com.example.ui.theme.AuthAmber400
import com.example.ui.theme.AuthAmber500
import com.example.ui.theme.AuthAmber600
import com.example.ui.theme.AuthEmerald200
import com.example.ui.theme.AuthEmerald400
import com.example.ui.theme.AuthEmerald500
import com.example.ui.theme.AuthEmerald600
import com.example.ui.theme.AuthEmerald700
import com.example.ui.theme.AuthEmerald900
import com.example.ui.theme.AuthEmerald950
import com.example.ui.theme.AuthErrorBg
import com.example.ui.theme.AuthErrorBorder
import com.example.ui.theme.AuthErrorText
import com.example.ui.theme.AuthFooterNeutral
import com.example.ui.theme.AuthObsidian
import com.example.ui.theme.AuthTeal400
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal fun isPlayServicesError8OrTransient(error: Throwable): Boolean {
    if (error is GetCredentialUnknownException || error is GetCredentialProviderConfigurationException) {
        return true
    }
    val msg = generateSequence(error) { it.cause }
        .mapNotNull { it.message }
        .joinToString(" | ")
        .lowercase()
    return msg.contains("internal_error") ||
        msg.contains("internal error") ||
        msg.contains("error 8") ||
        msg.contains("[8]") ||
        msg.contains("8:") ||
        msg.contains("statuscode=8") ||
        msg.contains("28436") ||
        msg.contains("28444")
}

internal fun isFatalFirebaseAuthSessionError(error: Throwable): Boolean {
    val authEx = generateSequence(error) { it.cause }
        .filterIsInstance<com.google.firebase.auth.FirebaseAuthException>()
        .firstOrNull()
    if (authEx is com.google.firebase.auth.FirebaseAuthInvalidUserException ||
        authEx is com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
    ) {
        return true
    }
    val code = authEx?.errorCode?.uppercase().orEmpty()
    if (code in setOf(
            "ERROR_USER_DISABLED",
            "ERROR_USER_NOT_FOUND",
            "ERROR_USER_TOKEN_EXPIRED",
            "ERROR_INVALID_USER_TOKEN",
            "ERROR_CREDENTIAL_ALREADY_IN_USE",
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL"
        )
    ) {
        return true
    }
    val msg = generateSequence(error) { it.cause }
        .mapNotNull { it.message }
        .joinToString(" | ")
        .uppercase()
    return msg.contains("USER_DISABLED") ||
        msg.contains("USER_NOT_FOUND") ||
        msg.contains("TOKEN_EXPIRED") ||
        msg.contains("INVALID_USER_TOKEN") ||
        msg.contains("INVALID_REFRESH_TOKEN") ||
        msg.contains("USER_TOKEN_EXPIRED")
}

internal fun formatGoogleSignInError(error: Throwable): String {
    if (error is NoCredentialException) {
        return "No Google account found on this device. Add a Google account in Settings and try again."
    }
    val msg = generateSequence(error) { it.cause }
        .mapNotNull { it.message }
        .joinToString(" | ")
    val lower = msg.lowercase()
    return when {
        isPlayServicesError8OrTransient(error) ->
            "Google Play Services returned a temporary internal error (Error 8). Check your internet connection, ensure Google Play Services is signed in, and tap Sign in with Google again."
        lower.contains("network_error") || lower.contains("network error") || lower.contains("[7]") || lower.contains("7:") ->
            "Network error while contacting Google Sign-In. Please check your internet connection and retry."
        lower.contains("developer_error") || lower.contains("[10]") || lower.contains("10:") ->
            "Google Sign-In configuration mismatch (Error 10). Please refresh the app build and retry."
        else -> error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Sign in failed. Please try again."
    }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
): Job? {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return null
    }
    val activity = context.findActivity()
    if (activity == null) {
        onUnauthenticated()
        return null
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    return scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                try {
                    authResult.user?.getIdToken(false)?.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (tokenErr: Exception) {
                    Log.w("Auth", "Post-auto-sign-in token check skipped: ${tokenErr.message}")
                }
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.d("Auth", "No saved Google credentials for auto sign-in: ${e.message}")
            onUnauthenticated()
        } catch (e: Exception) {
            Log.d("Auth", "Silent auto sign-in skipped: ${e.message}")
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
    pendingAutoSignInJob: Job? = null
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val primaryRequest = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            // Avoid concurrent Credential Manager requests on the same Activity (prevents Error 8)
            if (pendingAutoSignInJob != null && pendingAutoSignInJob.isActive) {
                pendingAutoSignInJob.cancelAndJoin()
            }
            val activity = context.findActivity()
                ?: run {
                    onAuthError("Unable to resolve Activity for Google Sign-In")
                    return@launch
                }

            val cred = try {
                credentialManager.getCredential(activity, primaryRequest).credential
            } catch (primaryErr: GetCredentialCancellationException) {
                throw primaryErr
            } catch (primaryErr: CancellationException) {
                throw primaryErr
            } catch (primaryErr: Exception) {
                if (isPlayServicesError8OrTransient(primaryErr) || primaryErr is NoCredentialException) {
                    Log.w("Auth", "Primary Google Sign-In failed (${primaryErr.message}); retrying via GetGoogleIdOption", primaryErr)
                    val fallbackOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(fallbackOption)
                        .build()
                    credentialManager.getCredential(activity, fallbackRequest).credential
                } else {
                    throw primaryErr
                }
            }

            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                val authResult = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                try {
                    authResult.user?.getIdToken(false)?.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (tokenErr: Exception) {
                    Log.w("Auth", "Post-sign-in token check skipped: ${tokenErr.message}")
                }
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned by Credential Manager.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials available on device: ${e.message}", e)
            onAuthError(formatGoogleSignInError(e))
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(formatGoogleSignInError(e))
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    suppressAutoSignIn: Boolean = false,
    initialErrorMessage: String? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember(initialErrorMessage) { mutableStateOf(initialErrorMessage) }
    var autoSignInJob by remember { mutableStateOf<Job?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var phoneState by remember { mutableStateOf(PhoneOtpUiState()) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var activeOtpRequestId by remember { mutableIntStateOf(0) }
    var preferRecaptchaDirectly by remember { mutableStateOf(false) }
    var pausedWhileSendingOtp by remember { mutableStateOf(false) }

    // Ensure crisp light system bar icons over the dark obsidian login screen
    DisposableEffect(view) {
        val window = context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            controller?.isAppearanceLightStatusBars = true
            controller?.isAppearanceLightNavigationBars = true
        }
    }

    // Detect if the user returns from Chrome Custom Tabs reCAPTCHA without completing it
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    if (phoneState.isSendingOtp) {
                        pausedWhileSendingOtp = true
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (pausedWhileSendingOtp && phoneState.isSendingOtp) {
                        pausedWhileSendingOtp = false
                        val resumeRequestId = activeOtpRequestId
                        scope.launch {
                            delay(6000L)
                            if (activeOtpRequestId == resumeRequestId && phoneState.isSendingOtp) {
                                activeOtpRequestId += 1
                                phoneState = phoneState.copy(
                                    isSendingOtp = false,
                                    infoMessage = null
                                )
                                errorMessage = "Verification check closed before completing. Tap Send OTP to try again, or use Sign in with Google."
                            }
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(suppressAutoSignIn) {
        if (!suppressAutoSignIn) {
            autoSignInJob = attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = { /* Stay on interactive sign-in screen */ },
                scope = scope
            )
        }
    }

    // Watchdog so "Sending OTP..." never hangs indefinitely if Play Integrity / reCAPTCHA stalls
    LaunchedEffect(phoneState.isSendingOtp, activeOtpRequestId) {
        if (!phoneState.isSendingOtp) return@LaunchedEffect
        val watchedId = activeOtpRequestId
        delay(8000L)
        if (activeOtpRequestId == watchedId && phoneState.isSendingOtp) {
            phoneState = phoneState.copy(
                infoMessage = "Still waiting for device verification (Play Integrity / reCAPTCHA)…"
            )
        }
        delay(17000L)
        if (activeOtpRequestId == watchedId && phoneState.isSendingOtp) {
            activeOtpRequestId += 1
            pausedWhileSendingOtp = false
            preferRecaptchaDirectly = true
            phoneState = phoneState.copy(
                isSendingOtp = false,
                infoMessage = null
            )
            errorMessage = "OTP request timed out after 25s. Ensure your signing SHA-1 & SHA-256 are added in Firebase Console (gen-lang-client-0948872089) and Play Integrity API is enabled—then tap Send OTP to retry, or use Sign in with Google."
        }
    }

    // Countdown timer for SMS OTP resend button
    LaunchedEffect(phoneState.resendCountdownSeconds) {
        if (phoneState.resendCountdownSeconds > 0) {
            delay(1000L)
            phoneState = phoneState.copy(
                resendCountdownSeconds = (phoneState.resendCountdownSeconds - 1).coerceAtLeast(0)
            )
        }
    }

    fun cancelActiveOtpSend() {
        activeOtpRequestId += 1
        pausedWhileSendingOtp = false
        try {
            Firebase.auth.firebaseAuthSettings.forceRecaptchaFlowForTesting(false)
        } catch (_: Exception) {
        }
        phoneState = phoneState.copy(
            isSendingOtp = false,
            infoMessage = null
        )
        errorMessage = "OTP request cancelled. Check your mobile number and tap Send OTP to retry, or use Sign in with Google."
    }

    fun triggerPhoneOtpSend(useResendToken: Boolean) {
        if (isLoading || phoneState.isBusy) return
        val (e164Phone, validationError) = validateAndFormatPhoneForOtp(
            countryCode = phoneState.countryCode,
            rawPhone = phoneState.phoneNumber
        )
        if (validationError != null || e164Phone == null) {
            errorMessage = validationError ?: "Please enter a valid mobile number."
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            errorMessage = "Unable to launch phone verification right now. Please try again."
            return
        }
        errorMessage = null
        val requestId = activeOtpRequestId + 1
        activeOtpRequestId = requestId
        pausedWhileSendingOtp = false
        val displayPhone = formatDisplayPhone(phoneState.countryCode, phoneState.phoneNumber)
        phoneState = phoneState.copy(
            isSendingOtp = true,
            infoMessage = "Verifying device & requesting SMS OTP…"
        )
        startPhoneNumberVerification(
            activity = activity,
            e164PhoneNumber = e164Phone,
            resendToken = if (useResendToken) resendToken else null,
            scope = scope,
            preferRecaptchaDirectly = preferRecaptchaDirectly,
            onStatusUpdate = { statusMsg ->
                if (activeOtpRequestId == requestId && phoneState.isSendingOtp) {
                    phoneState = phoneState.copy(infoMessage = statusMsg)
                }
            },
            onFallbackToRecaptcha = {
                preferRecaptchaDirectly = true
            },
            onAutoVerifiedSuccess = {
                if (activeOtpRequestId != requestId) return@startPhoneNumberVerification
                pausedWhileSendingOtp = false
                phoneState = phoneState.copy(
                    isSendingOtp = false,
                    isVerifyingOtp = false,
                    infoMessage = null
                )
                onAuthSuccess()
            },
            onCodeSent = { verId, token ->
                if (activeOtpRequestId != requestId) return@startPhoneNumberVerification
                pausedWhileSendingOtp = false
                resendToken = token
                phoneState = phoneState.copy(
                    isSendingOtp = false,
                    verificationId = verId,
                    sentToFormattedPhone = displayPhone,
                    otpCode = "",
                    resendCountdownSeconds = 30,
                    infoMessage = "6-digit OTP requested for $displayPhone. If SMS doesn't arrive within 30s, check Messages Spam/Blocked or tap Resend OTP."
                )
            },
            onCodeAutoRetrievalTimeout = { verId ->
                if (activeOtpRequestId != requestId) return@startPhoneNumberVerification
                if (phoneState.isSendingOtp || phoneState.verificationId.isNullOrBlank()) {
                    pausedWhileSendingOtp = false
                    phoneState = phoneState.copy(
                        isSendingOtp = false,
                        verificationId = verId.ifBlank { phoneState.verificationId },
                        sentToFormattedPhone = displayPhone,
                        resendCountdownSeconds = phoneState.resendCountdownSeconds.coerceAtLeast(0),
                        infoMessage = "Enter the 6-digit SMS OTP sent to $displayPhone, or tap Resend OTP if not received."
                    )
                }
            },
            onError = { msg ->
                if (activeOtpRequestId != requestId) return@startPhoneNumberVerification
                pausedWhileSendingOtp = false
                phoneState = phoneState.copy(
                    isSendingOtp = false,
                    isVerifyingOtp = false,
                    infoMessage = null
                )
                errorMessage = msg
            }
        )
    }

    AuthScreenContent(
        isLoading = isLoading,
        errorMessage = errorMessage,
        onSignInClick = {
            if (isLoading || phoneState.isBusy) return@AuthScreenContent
            errorMessage = null
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    errorMessage = msg
                },
                scope = scope,
                onAuthCancelled = {
                    isLoading = false
                },
                pendingAutoSignInJob = autoSignInJob
            )
        },
        phoneOtpState = phoneState,
        onTogglePhoneOtp = { expand ->
            if (isLoading || phoneState.isBusy) return@AuthScreenContent
            errorMessage = null
            phoneState = if (expand) {
                phoneState.copy(isExpanded = true)
            } else {
                phoneState.copy(
                    isExpanded = false,
                    otpCode = "",
                    verificationId = null,
                    resendCountdownSeconds = 0,
                    infoMessage = null
                )
            }
        },
        onPhoneCountryCodeChange = { code ->
            errorMessage = null
            phoneState = phoneState.copy(countryCode = code)
        },
        onPhoneNumberChange = { digits ->
            errorMessage = null
            phoneState = phoneState.copy(phoneNumber = digits)
        },
        onOtpCodeChange = { code ->
            errorMessage = null
            phoneState = phoneState.copy(otpCode = code)
        },
        onSendOtpClick = { triggerPhoneOtpSend(useResendToken = false) },
        onResendOtpClick = { triggerPhoneOtpSend(useResendToken = true) },
        onChangePhoneNumberClick = {
            if (phoneState.isBusy) return@AuthScreenContent
            errorMessage = null
            phoneState = phoneState.copy(
                verificationId = null,
                otpCode = "",
                resendCountdownSeconds = 0,
                infoMessage = null
            )
        },
        onVerifyOtpClick = {
            if (isLoading || phoneState.isBusy) return@AuthScreenContent
            val verId = phoneState.verificationId
            if (verId.isNullOrBlank()) {
                errorMessage = "Please request an OTP first."
                return@AuthScreenContent
            }
            errorMessage = null
            phoneState = phoneState.copy(isVerifyingOtp = true)
            verifyPhoneOtpCode(
                verificationId = verId,
                otpCode = phoneState.otpCode,
                scope = scope,
                onSuccess = {
                    phoneState = phoneState.copy(isVerifyingOtp = false)
                    onAuthSuccess()
                },
                onError = { msg ->
                    phoneState = phoneState.copy(isVerifyingOtp = false)
                    errorMessage = msg
                }
            )
        },
        onCancelSendOtpClick = { cancelActiveOtpSend() }
    )
}

@Composable
internal fun AuthScreenContent(
    isLoading: Boolean,
    errorMessage: String?,
    onSignInClick: () -> Unit,
    phoneOtpState: PhoneOtpUiState = PhoneOtpUiState(),
    onTogglePhoneOtp: (Boolean) -> Unit = {},
    onPhoneCountryCodeChange: (String) -> Unit = {},
    onPhoneNumberChange: (String) -> Unit = {},
    onOtpCodeChange: (String) -> Unit = {},
    onSendOtpClick: () -> Unit = {},
    onVerifyOtpClick: () -> Unit = {},
    onResendOtpClick: () -> Unit = {},
    onChangePhoneNumberClick: () -> Unit = {},
    onCancelSendOtpClick: () -> Unit = {}
) {
    val anyAuthBusy = isLoading || phoneOtpState.isBusy
    val badgePulse by rememberInfiniteTransition(label = "vault_badge_pulse").animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badge_dot_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AuthObsidian)
    ) {
        // Full-bleed twilight cityscape background with obsidian-emerald scrims & dot mesh
        TwilightSkylineBackground(modifier = Modifier.fillMaxSize())

        // Edge-to-edge safe foreground layout
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            val availableHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 440.dp)
                        .heightIn(min = availableHeight)
                        .padding(top = 16.dp, bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.height(8.dp))

                    // Center Brand Showcase Section
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        LuxuryTowerEmblem(
                            modifier = Modifier.padding(bottom = 20.dp)
                        )

                        // Sovereign Vault glass pill badge
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(AuthEmerald950.copy(alpha = 0.72f))
                                .border(
                                    width = 1.dp,
                                    color = AuthEmerald500.copy(alpha = 0.32f),
                                    shape = CircleShape
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .alpha(badgePulse)
                                    .clip(CircleShape)
                                    .background(AuthEmerald400)
                            )
                            Text(
                                text = stringResource(R.string.auth_vault_badge).uppercase(),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.3.sp,
                                color = AuthEmerald400,
                                textAlign = TextAlign.Center
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Gold Gradient Luxury Serif Brand Title
                        Text(
                            text = stringResource(R.string.auth_brand_estate_ledger).uppercase(),
                            style = TextStyle(
                                fontFamily = CinzelFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 30.sp,
                                lineHeight = 36.sp,
                                letterSpacing = 4.5.sp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White,
                                        AuthAmber100,
                                        AuthAmber400,
                                        AuthAmber600
                                    )
                                ),
                                shadow = Shadow(
                                    color = Color.Black.copy(alpha = 0.55f),
                                    offset = Offset(0f, 4f),
                                    blurRadius = 12f
                                )
                            ),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Executive Tenancy Intelligence Tagline
                        Text(
                            text = stringResource(R.string.auth_brand_tagline).uppercase(),
                            fontFamily = PlusJakartaSansFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            letterSpacing = 3.0.sp,
                            color = AuthEmerald200.copy(alpha = 0.74f),
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(20.dp))

                        // Trust & Compliance Micro-Capsules (balanced 2+1 wrap matching reference)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AuthTrustCapsule(
                                    dotColor = AuthEmerald400,
                                    label = stringResource(R.string.auth_trust_bill_autofetch)
                                )
                                AuthTrustCapsule(
                                    dotColor = AuthAmber400,
                                    label = stringResource(R.string.auth_trust_uidai_stamping)
                                )
                            }
                            AuthTrustCapsule(
                                dotColor = AuthTeal400,
                                label = stringResource(R.string.auth_trust_encrypted)
                            )
                        }
                    }

                    // Bottom Interactive Actions & Provenance Footer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Animated Sync Status Indicator Pill
                        VaultSyncStatusPill(
                            statusText = when {
                                isLoading -> stringResource(R.string.auth_sync_authenticating)
                                phoneOtpState.isSendingOtp -> stringResource(R.string.auth_sending_otp)
                                phoneOtpState.isVerifyingOtp -> stringResource(R.string.auth_verifying_otp)
                                else -> stringResource(R.string.auth_sync_status)
                            }
                        )

                        // Error Banner (shown when authentication fails)
                        if (errorMessage != null) {
                            Surface(
                                color = AuthErrorBg,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, AuthErrorBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = errorMessage.orEmpty(),
                                    fontFamily = PlusJakartaSansFontFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = AuthErrorText,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }

                        // Luxury Emerald Gradient Google Sign-In CTA Button
                        val buttonShape = RoundedCornerShape(16.dp)
                        Button(
                            onClick = onSignInClick,
                            enabled = !anyAuthBusy,
                            shape = buttonShape,
                            contentPadding = PaddingValues(0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White,
                                disabledContainerColor = Color.Transparent,
                                disabledContentColor = Color.White.copy(alpha = 0.85f)
                            ),
                            border = BorderStroke(1.dp, AuthEmerald400.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .shadow(
                                    elevation = 16.dp,
                                    shape = buttonShape,
                                    ambientColor = AuthEmerald500.copy(alpha = 0.45f),
                                    spotColor = AuthEmerald500.copy(alpha = 0.55f)
                                )
                                .background(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            AuthEmerald600,
                                            AuthEmerald700,
                                            AuthEmerald900
                                        ),
                                        start = Offset(0f, 0f),
                                        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                                    ),
                                    shape = buttonShape
                                )
                                .testTag("google_sign_in_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = Color.White,
                                        strokeWidth = 2.2.dp
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = stringResource(R.string.auth_signing_in),
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = Color.White
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.White),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        GoogleGLogo(modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(
                                        text = stringResource(R.string.auth_sign_in_google),
                                        fontFamily = PlusJakartaSansFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Phone Number & OTP Authentication Section
                        PhoneOtpAuthSection(
                            state = phoneOtpState,
                            isAnyAuthBusy = anyAuthBusy,
                            onToggleExpand = onTogglePhoneOtp,
                            onCountryCodeChange = onPhoneCountryCodeChange,
                            onPhoneNumberChange = onPhoneNumberChange,
                            onOtpCodeChange = onOtpCodeChange,
                            onSendOtpClick = onSendOtpClick,
                            onVerifyOtpClick = onVerifyOtpClick,
                            onResendOtpClick = onResendOtpClick,
                            onChangeNumberClick = onChangePhoneNumberClick,
                            onCancelSendOtpClick = onCancelSendOtpClick
                        )

                        // Legal Compliance & Provenance Footer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.auth_footer_made_in_india),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.25.sp,
                                color = AuthFooterNeutral
                            )
                            Text(
                                text = "•",
                                fontFamily = PlusJakartaSansFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp,
                                color = AuthAmber500
                            )
                            Text(
                                text = stringResource(R.string.auth_footer_stamp_compliant),
                                fontFamily = PlusJakartaSansFontFamily,
                                fontSize = 10.5.sp,
                                letterSpacing = 0.25.sp,
                                color = AuthFooterNeutral
                            )
                        }
                    }
                }
            }
        }
    }
}
