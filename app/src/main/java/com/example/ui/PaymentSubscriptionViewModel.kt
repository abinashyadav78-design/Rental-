package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PaymentBackendNotDeployedException
import com.example.data.PaymentGatewayClient
import com.example.data.PaymentSubscriptionRepository
import com.example.data.formatFirestoreErrorMessage
import com.example.data.model.AutoPayManageAction
import com.example.data.model.AutoPayMethod
import com.example.data.model.DEFAULT_PAYMENT_FUNCTIONS_BASE_URL
import com.example.data.model.PaymentGatewayConfig
import com.example.data.model.PaymentGatewayMode
import com.example.data.model.SubscriptionPaymentRecord
import com.example.data.model.SubscriptionPlanTier
import com.example.data.model.SubscriptionRecord
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class CheckoutLaunchEvent {
    data class RazorpayUrl(val url: String) : CheckoutLaunchEvent()
    data class UpiIntent(
        val upiId: String,
        val payeeName: String,
        val amountInr: Long,
        val planLabel: String,
        val transactionNote: String,
        val transactionRef: String
    ) : CheckoutLaunchEvent()
}

class PaymentSubscriptionViewModel(
    private val repository: PaymentSubscriptionRepository,
    private val currentUserId: String,
    private val gatewayClient: PaymentGatewayClient = PaymentGatewayClient()
) : ViewModel() {

    private val _sessionActive = MutableStateFlow(true)

    fun detachForSignOut() {
        _sessionActive.value = false
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val gatewayConfig: StateFlow<PaymentGatewayConfig> =
        _sessionActive.flatMapLatest { active ->
            if (!active) {
                flow { emit(PaymentGatewayConfig(userId = currentUserId)) }
            } else {
                repository.observePaymentGatewayConfig(currentUserId)
                    .catch { err ->
                        val firestoreError = generateSequence(err) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && err is CancellationException) throw err
                        Log.w(TAG, "observePaymentGatewayConfig failed: ${(firestoreError ?: err).message}")
                        emit(PaymentGatewayConfig(userId = currentUserId))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(1_000),
            initialValue = PaymentGatewayConfig(userId = currentUserId)
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeSubscription: StateFlow<SubscriptionRecord?> =
        _sessionActive.flatMapLatest { active ->
            if (!active) {
                flow { emit(null) }
            } else {
                repository.observeActiveSubscription(currentUserId)
                    .catch { err ->
                        val firestoreError = generateSequence(err) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && err is CancellationException) throw err
                        Log.w(TAG, "observeActiveSubscription failed: ${(firestoreError ?: err).message}")
                        emit(null)
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(1_000),
            initialValue = null
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val paymentHistory: StateFlow<List<SubscriptionPaymentRecord>> =
        _sessionActive.flatMapLatest { active ->
            if (!active) {
                flow { emit(emptyList()) }
            } else {
                repository.observeSubscriptionPayments(currentUserId)
                    .catch { err ->
                        val firestoreError = generateSequence(err) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && err is CancellationException) throw err
                        Log.w(TAG, "observeSubscriptionPayments failed: ${(firestoreError ?: err).message}")
                        emit(emptyList())
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(1_000),
            initialValue = emptyList()
        )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _statusBanner = MutableStateFlow<Pair<Boolean, String>?>(null)
    val statusBanner: StateFlow<Pair<Boolean, String>?> = _statusBanner.asStateFlow()

    private val _needsBackendSetup = MutableStateFlow(false)
    val needsBackendSetup: StateFlow<Boolean> = _needsBackendSetup.asStateFlow()

    private val _activeUpiCheckout = MutableStateFlow<CheckoutLaunchEvent.UpiIntent?>(null)
    val activeUpiCheckout: StateFlow<CheckoutLaunchEvent.UpiIntent?> = _activeUpiCheckout.asStateFlow()

    private val _checkoutEvents = MutableSharedFlow<CheckoutLaunchEvent>(extraBufferCapacity = 2)
    val checkoutEvents = _checkoutEvents.asSharedFlow()

    fun clearStatusBanner() {
        _statusBanner.value = null
        _needsBackendSetup.value = false
    }

    fun clearActiveUpiCheckout() {
        _activeUpiCheckout.value = null
    }

    fun onUpiAppLaunchResult(launched: Boolean, event: CheckoutLaunchEvent.UpiIntent) {
        _activeUpiCheckout.value = event
        _statusBanner.value = if (launched) {
            true to "UPI app opened for ₹${event.amountInr} (${event.planLabel}) • Payee: ${event.upiId}"
        } else {
            true to "UPI payment ready for ₹${event.amountInr} (${event.planLabel}). No UPI app is installed on this device — copy the UPI ID or share the payment link below."
        }
    }

    fun saveGatewayConfig(
        mode: PaymentGatewayMode,
        autoPayDefaultEnabled: Boolean,
        preferredAutoPayMethod: AutoPayMethod,
        functionsBaseUrl: String,
        monthlyPlanId: String,
        quarterlyPlanId: String,
        halfYearlyPlanId: String,
        yearlyPlanId: String,
        monthlyPriceInr: Long,
        quarterlyPriceInr: Long,
        halfYearlyPriceInr: Long,
        yearlyPriceInr: Long,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _statusBanner.value = null
            val res = repository.savePaymentGatewayConfig(
                userId = currentUserId,
                mode = mode,
                autoPayDefaultEnabled = autoPayDefaultEnabled,
                preferredAutoPayMethod = preferredAutoPayMethod,
                functionsBaseUrl = functionsBaseUrl,
                monthlyPlanId = monthlyPlanId,
                quarterlyPlanId = quarterlyPlanId,
                halfYearlyPlanId = halfYearlyPlanId,
                yearlyPlanId = yearlyPlanId,
                monthlyPriceInr = monthlyPriceInr,
                quarterlyPriceInr = quarterlyPriceInr,
                halfYearlyPriceInr = halfYearlyPriceInr,
                yearlyPriceInr = yearlyPriceInr
            )
            _isBusy.value = false
            res.onSuccess {
                _needsBackendSetup.value = false
                val msg = "Payment gateway & AutoPay settings saved"
                _statusBanner.value = true to msg
                onComplete(true, msg)
            }.onFailure { err ->
                val msg = formatFirestoreErrorMessage(err, "Could not save payment gateway settings")
                _statusBanner.value = false to msg
                onComplete(false, msg)
            }
        }
    }

    fun startSubscriptionCheckout(
        planTier: SubscriptionPlanTier,
        autoPayEnabled: Boolean,
        paymentMethod: AutoPayMethod,
        merchantUpiId: String = "",
        merchantName: String = "",
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _statusBanner.value = null
            _needsBackendSetup.value = false
            _activeUpiCheckout.value = null

            val cfg = gatewayConfig.value
            val planAmountInr = cfg.priceForTier(planTier)
            val cleanUpi = merchantUpiId.trim()
            val hasValidUpi = PaymentGatewayClient.isValidUpiVpa(cleanUpi)

            fun emitUpiCheckout(): String {
                val ref = "RL${planTier.name.take(3)}${System.currentTimeMillis() % 1000000}"
                val note = "Rent Hisab ${planTier.displayName} Plan"
                val upiEvent = CheckoutLaunchEvent.UpiIntent(
                    upiId = cleanUpi,
                    payeeName = merchantName.ifBlank { "Rent Hisab" },
                    amountInr = planAmountInr,
                    planLabel = planTier.displayName,
                    transactionNote = note,
                    transactionRef = ref
                )
                val msg = "Launching UPI checkout for ₹$planAmountInr (${planTier.displayName})…"
                _activeUpiCheckout.value = upiEvent
                _statusBanner.value = true to msg
                _checkoutEvents.tryEmit(upiEvent)
                return msg
            }

            // 1. Direct verified Razorpay Hosted Payment/Subscription Link (zero Cloud Functions needed)
            val directRazorpayUrl = PaymentGatewayClient.resolveDirectCheckoutUrl(cfg, planTier)
            if (directRazorpayUrl != null) {
                _isBusy.value = false
                val msg = "Opening Razorpay checkout (${planTier.displayName} • ₹$planAmountInr)…"
                _statusBanner.value = true to msg
                _checkoutEvents.tryEmit(CheckoutLaunchEvent.RazorpayUrl(directRazorpayUrl))
                onComplete(true, msg)
                return@launch
            }

            // 2. If user updated a valid Merchant UPI ID and has not configured a custom deployed Functions URL,
            // launch Direct UPI checkout immediately without waiting on the default undeployed endpoint.
            val configuredBase = cfg.functionsBaseUrl.trim().trimEnd('/')
            val hasCustomFunctionsUrl = configuredBase.isNotBlank() &&
                !configuredBase.equals(DEFAULT_PAYMENT_FUNCTIONS_BASE_URL, ignoreCase = true)
            if (!hasCustomFunctionsUrl && hasValidUpi) {
                _isBusy.value = false
                val msg = emitUpiCheckout()
                onComplete(true, msg)
                return@launch
            }

            // 3. Call deployed Firebase Cloud Functions v2 backend (full automated Razorpay AutoPay & webhooks)
            val res = gatewayClient.createSubscriptionCheckout(
                functionsBaseUrl = cfg.functionsBaseUrl,
                planTier = planTier,
                autoPayEnabled = autoPayEnabled,
                paymentMethod = paymentMethod
            )
            _isBusy.value = false

            res.onSuccess { checkout ->
                val modeLabel = if (checkout.autoPayEnabled) {
                    "${paymentMethod.label} AutoPay"
                } else {
                    "One-time Pass"
                }
                val msg = "Opening Razorpay checkout (${planTier.displayName} • $modeLabel)…"
                _statusBanner.value = true to msg
                _checkoutEvents.tryEmit(CheckoutLaunchEvent.RazorpayUrl(checkout.checkoutUrl))
                onComplete(true, msg)
            }.onFailure { err ->
                if (err is PaymentBackendNotDeployedException) {
                    if (hasValidUpi) {
                        val msg = emitUpiCheckout()
                        onComplete(true, msg)
                    } else {
                        _needsBackendSetup.value = true
                        val msg = "To complete checkout right now, add either a Razorpay Payment Link (https://razorpay.me/... or https://rzp.io/...) or your UPI ID in Payment Gateway Configuration below."
                        _statusBanner.value = false to msg
                        onComplete(false, msg)
                    }
                } else {
                    val msg = err.message?.takeIf { it.isNotBlank() }
                        ?: "Could not start payment checkout."
                    _statusBanner.value = false to msg
                    onComplete(false, msg)
                }
            }
        }
    }

    fun manageAutoPay(
        action: AutoPayManageAction,
        cancelAtCycleEnd: Boolean = false,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _statusBanner.value = null
            val cfg = gatewayConfig.value
            val res = gatewayClient.manageSubscriptionAutoPay(
                functionsBaseUrl = cfg.functionsBaseUrl,
                action = action,
                cancelAtCycleEnd = cancelAtCycleEnd
            )
            _isBusy.value = false
            res.onSuccess { resp ->
                val msg = when (action) {
                    AutoPayManageAction.PAUSE -> "AutoPay mandate paused (${resp.status})"
                    AutoPayManageAction.RESUME -> "AutoPay mandate resumed (${resp.status})"
                    AutoPayManageAction.CANCEL -> "AutoPay subscription cancelled (${resp.status})"
                    AutoPayManageAction.SYNC -> "Subscription synced (${resp.status})"
                }
                _statusBanner.value = true to msg
                onComplete(true, msg)
            }.onFailure { err ->
                val msg = if (err is PaymentBackendNotDeployedException) {
                    _needsBackendSetup.value = true
                    "AutoPay management requires deployed Firebase Functions. Configure your deployed Functions URL in Payment Gateway Configuration below."
                } else {
                    err.message?.takeIf { it.isNotBlank() }
                        ?: "Could not update AutoPay subscription."
                }
                _statusBanner.value = false to msg
                onComplete(false, msg)
            }
        }
    }

    companion object {
        private const val TAG = "PaymentSubVM"
    }
}
