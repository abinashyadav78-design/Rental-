package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.PaymentGatewayClient
import com.example.data.PaymentSubscriptionRepository
import com.example.data.RentLedgerRepository
import com.example.data.model.AutoPayManageAction
import com.example.data.model.BillDispatchStatus
import com.example.data.model.CashFlowEntry
import com.example.data.model.ExpenseEntry
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.MaintenanceRequest
import com.example.data.model.PropertyConfig
import com.example.data.model.SubscriptionStatus
import com.example.data.model.TrialAccessPolicy
import com.example.data.model.UiState
import com.example.data.model.UnitCategory
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.notifications.AutoBillSmsDispatcher
import com.example.notifications.AutoCycleBillBackgroundService
import com.example.notifications.AutoCycleBillScheduler
import com.example.notifications.AutoReminderChannel
import com.example.notifications.AutoSmsSingleResult
import com.example.notifications.DiscomSmsAutoSyncBus
import com.example.notifications.DiscomSmsAutoSyncStore
import com.example.notifications.DiscomSmsMatcher.toUscSnapshot
import com.example.notifications.RentDueBackgroundService
import com.example.notifications.RentDueCalculator
import com.example.notifications.RentDueCalculator.toReminderSnapshot
import com.example.notifications.RentDueNotificationHelper
import com.example.notifications.UpiAutoPaymentBus
import com.example.notifications.UpiPaymentAutoSyncStore
import com.example.notifications.UpiPaymentMatcher.toUpiSnapshot
import com.example.data.IndiaElectricityCatalog
import com.example.notifications.RentReminderStore
import com.example.util.AgreementRenderInput
import com.example.util.TenantAgreementDetails
import com.example.util.TenantAgreementProfileStore
import com.example.util.TenantDocumentManager
import com.example.ai.RentLedgerAiViewModel
import com.example.ai.configureAppCheck
import com.example.ui.CheckoutLaunchEvent
import com.example.ui.PaymentSubscriptionViewModel
import com.example.ui.RentLedgerViewModel
import com.example.ui.screens.AppWalkthroughVideoDialog
import com.example.ui.screens.FirstPropertyOnboardingScreen
import com.example.ui.screens.SubscriptionPaymentSheet
import com.example.ui.screens.WebsiteLandingPreviewDialog
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.isFatalFirebaseAuthSessionError
import com.example.ui.auth.signOutUser
import com.example.ui.components.AccountSheet
import com.example.ui.components.AddFlatTenantSheet
import com.example.ui.components.AddOrEditExpenseSheet
import com.example.ui.components.AddOrEditMaintenanceSheet
import com.example.ui.components.AutoGenerateBillsScheduleSheet
import com.example.ui.components.CashFlowDetailSheet
import com.example.ui.components.CommonCurrentBillSheet
import com.example.ui.components.DiscomSmsSyncSheet
import com.example.ui.components.DispatchReceiptSheet
import com.example.ui.components.ElectricityBoardPickerSheet
import com.example.ui.components.RentLedgerAiAssistantSheet
import com.example.ui.components.RentalAgreementSheet
import com.example.ui.components.MainTab
import com.example.ui.components.NewCycleSheet
import com.example.ui.components.NotificationsSheet
import com.example.ui.components.PastTenantsSheet
import com.example.ui.components.PropertySwitcherSheet
import com.example.ui.components.ReceivePaymentSheet
import com.example.ui.components.RentLedgerBottomBar
import com.example.ui.components.RentLedgerNavRail
import com.example.ui.components.RentLedgerTopBar
import com.example.ui.components.ResolveMaintenanceSheet
import com.example.ui.components.TenantDocumentsSheet
import com.example.ui.components.TenantStatementSheet
import com.example.ui.components.TsspdclBreakdownSheet
import com.example.ui.components.VacateTenantSheet
import com.example.ui.components.formatInr
import com.example.ui.screens.BillsWhatsAppScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.ExpensesSubMode
import com.example.ui.screens.FinancialOverviewPeriod
import com.example.ui.screens.FinancialOverviewScreen
import com.example.ui.screens.FinancialOverviewSnapshot
import com.example.ui.screens.TenantWhatsAppSettingsScreen
import com.example.ui.screens.TenantsScreen
import com.example.ui.theme.RentLedgerTheme
import com.example.util.FinancialReportPdfExporter
import com.example.util.PlatformActions
import com.example.util.RentBillPdfGenerator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private data class DeviceSyncInitialSnapshot(
    val hasNotificationPermission: Boolean,
    val hasSendSmsPermission: Boolean,
    val upiListenerEnabled: Boolean,
    val lastDetectedDiscomSummary: String,
    val overdueAutoReminderEnabled: Boolean,
    val preferredReminderChannel: AutoReminderChannel,
    val overdueSentFlatIds: Set<String>
)

private data class DeviceSyncResumedSnapshot(
    val hasNotificationPermission: Boolean,
    val hasSendSmsPermission: Boolean,
    val upiListenerEnabled: Boolean,
    val lastDetectedDiscomSummary: String,
    val overdueSentFlatIds: Set<String>
)

class MainActivity : ComponentActivity() {
    private val pendingNotificationTab = mutableStateOf<String?>(null)
    private val pendingOpenOverdueQueue = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        pendingNotificationTab.value = intent?.getStringExtra(RentDueNotificationHelper.EXTRA_OPEN_TAB)
        pendingOpenOverdueQueue.value = intent?.getBooleanExtra(RentDueNotificationHelper.EXTRA_OPEN_OVERDUE_QUEUE, false) == true
        setContent {
            RentLedgerTheme(darkTheme = false) {
                AppNavigation(
                    initialTabExtra = pendingNotificationTab.value,
                    openOverdueQueueExtra = pendingOpenOverdueQueue.value
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val targetTab = intent.getStringExtra(RentDueNotificationHelper.EXTRA_OPEN_TAB)
        if (!targetTab.isNullOrBlank()) {
            pendingNotificationTab.value = targetTab
        }
        if (intent.getBooleanExtra(RentDueNotificationHelper.EXTRA_OPEN_OVERDUE_QUEUE, false)) {
            pendingOpenOverdueQueue.value = true
        }
    }
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun AppNavigation(
    auth: FirebaseAuth = Firebase.auth,
    initialTabExtra: String? = null,
    openOverdueQueueExtra: Boolean = false
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }
    var isSigningOut by remember { mutableStateOf(false) }
    var suppressAutoSignIn by rememberSaveable { mutableStateOf(false) }
    var authSessionNonce by remember { mutableIntStateOf(0) }
    var verifiedSessionKey by remember { mutableStateOf<String?>(null) }
    var authBannerMessage by remember { mutableStateOf<String?>(null) }
    val navScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (showLaunchSplash) {
            delay(850L)
            showLaunchSplash = false
        }
    }

    val appContext = LocalContext.current
    val navCredentialManager = remember { CredentialManager.create(appContext) }

    val performCleanSignOut: (String?, () -> Unit) -> Unit = { reasonMessage, detachActiveSync ->
        if (!isSigningOut) {
            detachActiveSync()
            isSigningOut = true
            suppressAutoSignIn = true
            verifiedSessionKey = null
            authBannerMessage = reasonMessage
            navScope.launch {
                withContext(NonCancellable) {
                    // Allow RentLedgerMainApp to leave composition and close Firestore listeners
                    // while FirebaseAuth credentials are still intact (prevents spurious PERMISSION_DENIED).
                    delay(120L)
                    withContext(Dispatchers.IO) {
                        RentReminderStore.clearAll(appContext)
                        UpiPaymentAutoSyncStore.clearAll(appContext)
                        DiscomSmsAutoSyncStore.clearAll(appContext)
                        RentDueNotificationHelper.cancelAllNotifications(appContext)
                        RentDueBackgroundService.cancelPeriodicChecks(appContext)
                        AutoCycleBillBackgroundService.syncWorkSchedule(appContext, false)
                    }
                    try {
                        navCredentialManager.clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
                    } catch (_: Exception) {
                        // Best-effort credential cache reset
                    }
                    auth.signOut()
                    authSessionNonce += 1
                    isSigningOut = false
                }
            }
        }
    }

    LaunchedEffect(user?.uid) {
        if (user == null) {
            verifiedSessionKey = null
            authSessionNonce += 1
            withContext(Dispatchers.IO) {
                RentReminderStore.clearAll(appContext)
                UpiPaymentAutoSyncStore.clearAll(appContext)
                DiscomSmsAutoSyncStore.clearAll(appContext)
                RentDueNotificationHelper.cancelAllNotifications(appContext)
                RentDueBackgroundService.cancelPeriodicChecks(appContext)
                AutoCycleBillBackgroundService.syncWorkSchedule(appContext, false)
            }
        }
    }

    val activeSessionKey = user?.let { "${it.uid}_$authSessionNonce" }
    LaunchedEffect(activeSessionKey, isSigningOut) {
        if (user == null || activeSessionKey == null || isSigningOut) return@LaunchedEffect
        if (verifiedSessionKey == activeSessionKey) return@LaunchedEffect
        try {
            // Force-verify a fresh Firebase ID token before mounting Firestore listeners.
            // This immediately catches expired, revoked, or stale persisted sessions and
            // ensures Firestore's IdTokenListener receives a fresh token on first connect.
            user.getIdToken(true).await()
            authBannerMessage = null
            verifiedSessionKey = activeSessionKey
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isFatalFirebaseAuthSessionError(e)) {
                val errCode = (e as? FirebaseAuthException)?.errorCode
                    ?.takeIf { it.isNotBlank() }
                    ?.let { " ($it)" }
                    .orEmpty()
                val accountHint = user.email?.takeIf { it.isNotBlank() } ?: "this account"
                performCleanSignOut(
                    "Your previous Google sign-in session for $accountHint expired or could not be verified$errCode. Please tap Sign in with Google again."
                ) {}
            } else {
                // Offline or transient token refresh failure: fall back to cached token if valid
                val cachedOk = try {
                    user.getIdToken(false).await()
                    true
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    false
                }
                if (cachedOk) {
                    authBannerMessage = null
                    verifiedSessionKey = activeSessionKey
                } else {
                    val accountHint = user.email?.takeIf { it.isNotBlank() } ?: "this account"
                    performCleanSignOut(
                        "Unable to verify your sign-in session for $accountHint. Please check your internet connection and tap Sign in with Google again."
                    ) {}
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when {
            isSigningOut -> {
                BrandedSplashOverlay(
                    subtitle = "Signing out securely...",
                    showSpinner = true
                )
            }
            user == null -> {
                AuthScreen(
                    onAuthSuccess = {
                        authBannerMessage = null
                        /* AuthStateListener updates currentUser reactively */
                    },
                    suppressAutoSignIn = suppressAutoSignIn,
                    initialErrorMessage = authBannerMessage
                )
            }
            activeSessionKey == null || verifiedSessionKey != activeSessionKey -> {
                BrandedSplashOverlay(
                    subtitle = "Verifying Google session...",
                    showSpinner = true
                )
            }
            else -> {
                key(activeSessionKey) {
                    RentLedgerMainApp(
                        currentUser = user,
                        sessionKey = activeSessionKey,
                        onRequestSignOut = { detachSync ->
                            performCleanSignOut(null, detachSync)
                        },
                        initialTabExtra = initialTabExtra,
                        openOverdueQueueExtra = openOverdueQueueExtra
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showLaunchSplash,
            exit = fadeOut(animationSpec = tween(durationMillis = 320))
        ) {
            BrandedSplashOverlay(subtitle = "Smart Rent Ledger")
        }
    }
}

@Composable
private fun BrandedSplashOverlay(
    subtitle: String,
    showSpinner: Boolean = false
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("estate_ledger_splash_overlay"),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_estate_ledger_logo),
                    contentDescription = "Rent Hisab logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(116.dp)
                )
                Text(
                    text = "Rent Hisab",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (showSpinner) {
                    Spacer(modifier = Modifier.height(6.dp))
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 3.dp
                    )
                }
            }
        }
    }
}

@Composable
fun RentLedgerMainApp(
    currentUser: FirebaseUser,
    sessionKey: String = currentUser.uid,
    onRequestSignOut: ((() -> Unit) -> Unit)? = null,
    initialTabExtra: String? = null,
    openOverdueQueueExtra: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: RentLedgerViewModel = viewModel(
        key = "ledger_$sessionKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RentLedgerViewModel(RentLedgerRepository(db, databaseIdLabel = databaseId), currentUser.uid)
            }
        }
    )

    val aiViewModel: RentLedgerAiViewModel = viewModel(key = "ai_$sessionKey")
    val paymentViewModel: PaymentSubscriptionViewModel = viewModel(
        key = "pay_$sessionKey",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                PaymentSubscriptionViewModel(PaymentSubscriptionRepository(db), currentUser.uid)
            }
        }
    )

    val triggerCleanSignOut: () -> Unit = {
        val detach: () -> Unit = {
            viewModel.detachForSignOut()
            paymentViewModel.detachForSignOut()
        }
        if (onRequestSignOut != null) {
            onRequestSignOut(detach)
        } else {
            detach()
            RentReminderStore.clearAll(context)
            UpiPaymentAutoSyncStore.clearAll(context)
            DiscomSmsAutoSyncStore.clearAll(context)
            RentDueNotificationHelper.cancelAllNotifications(context)
            RentDueBackgroundService.cancelPeriodicChecks(context)
            AutoCycleBillBackgroundService.syncWorkSchedule(context, false)
            signOutUser(credentialManager, scope)
        }
    }

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val paymentGatewayConfig by paymentViewModel.gatewayConfig.collectAsStateWithLifecycle()
    val activeSubscription by paymentViewModel.activeSubscription.collectAsStateWithLifecycle()
    val subscriptionPayments by paymentViewModel.paymentHistory.collectAsStateWithLifecycle()
    val paymentBusy by paymentViewModel.isBusy.collectAsStateWithLifecycle()
    val paymentStatusBanner by paymentViewModel.statusBanner.collectAsStateWithLifecycle()
    val paymentNeedsBackendSetup by paymentViewModel.needsBackendSetup.collectAsStateWithLifecycle()
    val activeUpiCheckout by paymentViewModel.activeUpiCheckout.collectAsStateWithLifecycle()
    val aiAssistantState by aiViewModel.assistantState.collectAsStateWithLifecycle()
    val aiChatMessages by aiViewModel.chatMessages.collectAsStateWithLifecycle()
    val receiptScanState by aiViewModel.receiptScanState.collectAsStateWithLifecycle()
    val tenantSearchQuery by viewModel.tenantSearchQuery.collectAsStateWithLifecycle()
    val tenantFilterTab by viewModel.tenantFilterTab.collectAsStateWithLifecycle()
    val tenantCategoryTab by viewModel.tenantCategoryTab.collectAsStateWithLifecycle()
    val expenseFilterTab by viewModel.expenseFilterTab.collectAsStateWithLifecycle()
    val expenseSortOrder by viewModel.expenseSortOrder.collectAsStateWithLifecycle()
    val dispatchQueueFilter by viewModel.dispatchQueueFilter.collectAsStateWithLifecycle()
    val maintenanceStatusFilter by viewModel.maintenanceStatusFilter.collectAsStateWithLifecycle()
    val maintenanceCategoryFilter by viewModel.maintenanceCategoryFilter.collectAsStateWithLifecycle()
    val monthlyBills by viewModel.monthlyBills.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()

    var awaitingCheckoutReturn by remember { mutableStateOf(false) }

    LaunchedEffect(paymentViewModel) {
        paymentViewModel.checkoutEvents.collect { event ->
            when (event) {
                is CheckoutLaunchEvent.RazorpayUrl -> {
                    val launched = PaymentGatewayClient.launchCheckoutInCustomTab(context, event.url)
                    if (launched) {
                        awaitingCheckoutReturn = true
                    } else {
                        viewModel.emitToast("Could not open secure Razorpay checkout in browser.")
                    }
                }
                is CheckoutLaunchEvent.UpiIntent -> {
                    val launched = PaymentGatewayClient.launchUpiAppCheckout(
                        context = context,
                        upiId = event.upiId,
                        payeeName = event.payeeName,
                        amountInr = event.amountInr,
                        transactionNote = event.transactionNote,
                        transactionRef = event.transactionRef
                    )
                    paymentViewModel.onUpiAppLaunchResult(launched, event)
                }
            }
        }
    }

    var currentTab by rememberSaveable {
        mutableStateOf(
            if (initialTabExtra == RentDueNotificationHelper.TAB_BILLS) MainTab.BILLS
            else MainTab.DASHBOARD
        )
    }
    LaunchedEffect(initialTabExtra) {
        when (initialTabExtra) {
            RentDueNotificationHelper.TAB_BILLS -> {
                currentTab = MainTab.BILLS
            }
            RentDueNotificationHelper.TAB_DASHBOARD -> {
                currentTab = MainTab.DASHBOARD
            }
        }
    }
    var expensesSubMode by rememberSaveable { mutableStateOf(ExpensesSubMode.EXPENSES) }
    val snackbarHostState = remember { SnackbarHostState() }

    var hasNotificationPermission by remember {
        mutableStateOf(true)
    }
    var hasSendSmsPermission by remember {
        mutableStateOf(false)
    }
    var overdueAutoReminderEnabled by remember {
        mutableStateOf(true)
    }
    var preferredReminderChannel by remember {
        mutableStateOf(AutoReminderChannel.WHATSAPP)
    }
    var overdueSentFlatIds by remember {
        mutableStateOf<Set<String>>(emptySet())
    }
    var upiListenerEnabled by remember {
        mutableStateOf(false)
    }
    var lastDetectedDiscomSummary by remember {
        mutableStateOf("")
    }
    var resumeTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentUser.uid) {
        val cycleKey = RentDueCalculator.currentOverdueCycleKey()
        val initialState = withContext(Dispatchers.IO) {
            // Isolate local caches strictly to the newly signed-in user before reading or scanning anything
            val switchedReminder = RentReminderStore.ensureActiveUser(context, currentUser.uid)
            val switchedUpi = UpiPaymentAutoSyncStore.ensureActiveUser(context, currentUser.uid)
            val switchedDiscom = DiscomSmsAutoSyncStore.ensureActiveUser(context, currentUser.uid)
            if (switchedReminder || switchedUpi || switchedDiscom) {
                RentDueNotificationHelper.cancelAllNotifications(context)
                RentDueBackgroundService.cancelPeriodicChecks(context)
            }

            // Keep background UPI auto-update active silently without displaying UI controls in Notifications.
            if (!UpiPaymentAutoSyncStore.isAutoSyncEnabled(context)) {
                UpiPaymentAutoSyncStore.setAutoSyncEnabled(context, true)
            }
            val listenerEnabled = UpiPaymentAutoSyncStore.isNotificationListenerEnabled(context)
            if (listenerEnabled && !com.example.notifications.UpiPaymentNotificationListenerService.isServiceConnected()) {
                UpiPaymentAutoSyncStore.requestNotificationListenerRebind(context)
            }
            DeviceSyncInitialSnapshot(
                hasNotificationPermission = RentDueNotificationHelper.hasNotificationPermission(context),
                hasSendSmsPermission = AutoBillSmsDispatcher.hasSendSmsPermission(context),
                upiListenerEnabled = listenerEnabled,
                lastDetectedDiscomSummary = DiscomSmsAutoSyncStore.getLastDetectedSummary(context),
                overdueAutoReminderEnabled = RentReminderStore.isOverdueAutoReminderEnabled(context),
                preferredReminderChannel = RentReminderStore.getPreferredAutoReminderChannel(context),
                overdueSentFlatIds = RentReminderStore.getOverdueSentFlatIdsForCycle(context, cycleKey)
            )
        }
        hasNotificationPermission = initialState.hasNotificationPermission
        hasSendSmsPermission = initialState.hasSendSmsPermission
        upiListenerEnabled = initialState.upiListenerEnabled
        lastDetectedDiscomSummary = initialState.lastDetectedDiscomSummary
        overdueAutoReminderEnabled = initialState.overdueAutoReminderEnabled
        preferredReminderChannel = initialState.preferredReminderChannel
        overdueSentFlatIds = initialState.overdueSentFlatIds
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUser.uid) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    val cycleKey = RentDueCalculator.currentOverdueCycleKey()
                    val refreshed = withContext(Dispatchers.IO) {
                        RentReminderStore.ensureActiveUser(context, currentUser.uid)
                        UpiPaymentAutoSyncStore.ensureActiveUser(context, currentUser.uid)
                        DiscomSmsAutoSyncStore.ensureActiveUser(context, currentUser.uid)
                        val listenerEnabled = UpiPaymentAutoSyncStore.isNotificationListenerEnabled(context)
                        if (listenerEnabled) {
                            if (!com.example.notifications.UpiPaymentNotificationListenerService.isServiceConnected()) {
                                UpiPaymentAutoSyncStore.requestNotificationListenerRebind(context)
                            }
                            if (UpiPaymentAutoSyncStore.getTenantSnapshots(context).isNotEmpty()) {
                                com.example.notifications.UpiPaymentNotificationListenerService.scanActivePaymentNotificationsNow()
                            }
                        }
                        DeviceSyncResumedSnapshot(
                            hasNotificationPermission = RentDueNotificationHelper.hasNotificationPermission(context),
                            hasSendSmsPermission = AutoBillSmsDispatcher.hasSendSmsPermission(context),
                            upiListenerEnabled = listenerEnabled,
                            lastDetectedDiscomSummary = DiscomSmsAutoSyncStore.getLastDetectedSummary(context),
                            overdueSentFlatIds = RentReminderStore.getOverdueSentFlatIdsForCycle(context, cycleKey)
                        )
                    }
                    hasNotificationPermission = refreshed.hasNotificationPermission
                    hasSendSmsPermission = refreshed.hasSendSmsPermission
                    upiListenerEnabled = refreshed.upiListenerEnabled
                    lastDetectedDiscomSummary = refreshed.lastDetectedDiscomSummary
                    overdueSentFlatIds = refreshed.overdueSentFlatIds
                    resumeTick += 1
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted && RentDueNotificationHelper.hasNotificationPermission(context)
        if (granted) {
            scope.launch(Dispatchers.IO) {
                RentDueBackgroundService.schedulePeriodicChecks(context)
                RentDueBackgroundService.runImmediateCheck(context, forceNotify = false)
            }
            viewModel.emitToast("Notifications enabled for 3-day rent due reminders")
        } else {
            viewModel.emitToast("Notification permission denied — enable it in App Settings to receive rent alerts")
        }
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotificationPermission = RentDueNotificationHelper.hasNotificationPermission(context)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.autoSmsBillEvents.collect { event ->
            val eligibleCount = event.occupiedFlats.count { it.flatStatusEnum != FlatStatus.VACANT }
            if (eligibleCount > 0) {
                viewModel.emitToast(
                    "Generated ${event.cycleMonth} bills for $eligibleCount units — share via WhatsApp or SMS from the Bills tab."
                )
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.welcomeTenantSmsEvents.collect { event ->
            val welcomeBody = PlatformActions.buildSmsWelcomeTenantText(
                property = event.property,
                unitPrefix = event.unitPrefix,
                flatNumber = event.flatNumber,
                tenantName = event.tenantName,
                monthlyRent = event.monthlyRent,
                depositHeld = event.depositHeld,
                rentDueDay = event.rentDueDay
            )
            val normalizedPhone = AutoBillSmsDispatcher.sanitizePhoneForSms(
                event.tenantPhone,
                event.countryCode
            )
            if (normalizedPhone.isNotBlank()) {
                PlatformActions.launchSmsText(context, normalizedPhone, welcomeBody)
            }
        }
    }

    val resolvedOwnerContact = currentUser.email?.takeIf { it.isNotBlank() } ?: currentUser.phoneNumber
    val resolvedOwnerName = currentUser.displayName?.takeIf { it.isNotBlank() } ?: currentUser.phoneNumber

    LaunchedEffect(currentUser.uid) {
        viewModel.syncUserLoginProfile(
            email = resolvedOwnerContact,
            displayName = resolvedOwnerName,
            photoUrl = currentUser.photoUrl?.toString(),
            authCreationTimestampMillis = currentUser.metadata?.creationTimestamp
        )
        withContext(Dispatchers.IO) {
            val switchedReminder = RentReminderStore.ensureActiveUser(context, currentUser.uid)
            val switchedUpi = UpiPaymentAutoSyncStore.ensureActiveUser(context, currentUser.uid)
            val switchedDiscom = DiscomSmsAutoSyncStore.ensureActiveUser(context, currentUser.uid)
            if (switchedReminder || switchedUpi || switchedDiscom) {
                RentDueNotificationHelper.cancelAllNotifications(context)
                RentDueBackgroundService.cancelPeriodicChecks(context)
            }
            RentDueNotificationHelper.createNotificationChannel(context)
        }
    }

    // Modal sheet states
    var receiveTargetFlat by remember { mutableStateOf<Pair<Boolean, FlatUnit?>?>(null) }
    var vacateTargetFlat by remember { mutableStateOf<FlatUnit?>(null) }
    var tsspdclTargetFlat by remember { mutableStateOf<FlatUnit?>(null) }
    var editingExpenseTarget by remember { mutableStateOf<Pair<Boolean, ExpenseEntry?>?>(null) }
    var expenseAttachmentName by remember { mutableStateOf("") }
    var pendingSlipExpenseId by remember { mutableStateOf<String?>(null) }
    var addFlatTarget by remember { mutableStateOf<Pair<Boolean, FlatUnit?>?>(null) }
    var pickedAadhaarDocName by remember { mutableStateOf("") }
    var pendingAadhaarContext by remember { mutableStateOf("" to "") }
    var cashFlowDetailTarget by remember { mutableStateOf<CashFlowEntry?>(null) }
    var statementTargetFlat by remember { mutableStateOf<FlatUnit?>(null) }
    var documentsTargetFlatId by remember { mutableStateOf<String?>(null) }
    var agreementTargetFlatId by remember { mutableStateOf<String?>(null) }
    var whatsAppSettingsFlatId by remember { mutableStateOf<String?>(null) }
    var pastTenantsTargetFlat by remember { mutableStateOf<FlatUnit?>(null) }
    var showNewCycleSheet by remember { mutableStateOf(false) }
    var showAutoGenerateBillsSheet by remember { mutableStateOf(false) }
    var showDiscomSmsSyncSheet by remember { mutableStateOf(false) }
    var showCommonCurrentSheet by remember { mutableStateOf(false) }
    var showElectricityBoardPicker by remember { mutableStateOf(false) }
    var dispatchReceiptTargetFlat by remember { mutableStateOf<FlatUnit?>(null) }
    var showPropertySheet by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }
    var showSubscriptionSheet by remember { mutableStateOf(false) }
    var showWebsitePreview by remember { mutableStateOf(false) }
    var showVideoTour by remember { mutableStateOf(false) }
    var initialOnboardingCompleted by rememberSaveable(currentUser.uid) { mutableStateOf(false) }
    var isSavingInitialProperty by remember(currentUser.uid) { mutableStateOf(false) }
    var initialOnboardingError by remember(currentUser.uid) { mutableStateOf<String?>(null) }
    LaunchedEffect(resumeTick) {
        if (resumeTick > 0 && awaitingCheckoutReturn) {
            awaitingCheckoutReturn = false
            val sub = activeSubscription
            if (sub != null && !sub.statusEnum.isEntitled) {
                paymentViewModel.manageAutoPay(AutoPayManageAction.SYNC)
            }
        }
    }
    var editingMaintenanceTarget by remember { mutableStateOf<Pair<Boolean, MaintenanceRequest?>?>(null) }
    var resolveMaintenanceTarget by remember { mutableStateOf<MaintenanceRequest?>(null) }
    var showAiAssistantSheet by remember { mutableStateOf(false) }

    val resolvedTrialEmail = currentUser.email?.takeIf { it.isNotBlank() } ?: userProfile?.email
    val resolvedRegisteredAtMillis = remember(userProfile, currentUser.metadata?.creationTimestamp) {
        val fromProfile = userProfile?.effectiveRegisteredAtMillis ?: 0L
        when {
            fromProfile > 0L -> fromProfile
            (currentUser.metadata?.creationTimestamp ?: 0L) > 0L -> currentUser.metadata?.creationTimestamp ?: 0L
            else -> 0L
        }
    }
    val accessStatus = remember(
        resolvedTrialEmail,
        resolvedRegisteredAtMillis,
        activeSubscription,
        resumeTick
    ) {
        TrialAccessPolicy.evaluate(
            userEmail = resolvedTrialEmail,
            registeredAtMillis = resolvedRegisteredAtMillis,
            activeSubscription = activeSubscription
        )
    }
    val openAutoDebitPaywall: () -> Unit = {
        paymentViewModel.clearStatusBanner()
        showSubscriptionSheet = true
    }
    var wasLockedForPayment by remember { mutableStateOf(false) }
    LaunchedEffect(accessStatus.isLockedForPayment) {
        if (accessStatus.isLockedForPayment) {
            wasLockedForPayment = true
            receiveTargetFlat = null
            vacateTargetFlat = null
            tsspdclTargetFlat = null
            editingExpenseTarget = null
            addFlatTarget = null
            cashFlowDetailTarget = null
            statementTargetFlat = null
            documentsTargetFlatId = null
            agreementTargetFlatId = null
            whatsAppSettingsFlatId = null
            pastTenantsTargetFlat = null
            showNewCycleSheet = false
            showAutoGenerateBillsSheet = false
            showDiscomSmsSyncSheet = false
            showCommonCurrentSheet = false
            showElectricityBoardPicker = false
            dispatchReceiptTargetFlat = null
            showPropertySheet = false
            showNotificationsSheet = false
            editingMaintenanceTarget = null
            resolveMaintenanceTarget = null
            showAiAssistantSheet = false
        } else if (wasLockedForPayment) {
            wasLockedForPayment = false
            showSubscriptionSheet = false
            viewModel.emitToast("Payment confirmed! All Rent Hisab services are now active.")
        }
    }
    var autoApplyAiActions by rememberSaveable { mutableStateOf(true) }
    var autoScanOnNextPick by remember { mutableStateOf(false) }
    var pendingOwnerPdfExport by remember {
        mutableStateOf<Triple<com.example.ui.RentLedgerDashboardData, FinancialOverviewPeriod, FinancialOverviewSnapshot>?>(null)
    }

    val saveOwnerPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { targetUri: Uri? ->
        val payload = pendingOwnerPdfExport
        pendingOwnerPdfExport = null
        if (targetUri != null && payload != null) {
            val (reportData, period, snapshot) = payload
            val saved = FinancialReportPdfExporter.savePdfToUri(
                context = context,
                targetUri = targetUri,
                data = reportData,
                snapshot = snapshot,
                period = period,
                ownerName = resolvedOwnerName,
                ownerEmail = resolvedOwnerContact
            )
            if (saved) {
                viewModel.emitToast("Saved Owner Financial PDF (${period.label}) for your records")
            } else {
                viewModel.emitToast("Could not write PDF to selected location")
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val shouldAutoScan = autoScanOnNextPick
        autoScanOnNextPick = false
        if (uri != null) {
            val persistedName = PlatformActions.persistPickedReceiptImage(context, uri)
                ?: uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "Receipt_Slip.jpg" }
                ?: "Receipt_Slip.jpg"
            val targetExpId = pendingSlipExpenseId
            if (targetExpId != null) {
                viewModel.attachExpenseReceipt(targetExpId, persistedName)
                pendingSlipExpenseId = null
            } else {
                expenseAttachmentName = persistedName
                if (editingExpenseTarget == null) {
                    editingExpenseTarget = true to null
                }
                if (shouldAutoScan) {
                    val scanBitmap = PlatformActions.loadScaledReceiptBitmap(context, uri)
                        ?: PlatformActions.loadLocalReceiptBitmap(context, persistedName)
                    if (scanBitmap != null) {
                        aiViewModel.scanReceiptBitmap(scanBitmap)
                    } else {
                        viewModel.emitToast("Could not decode receipt image for scanning")
                    }
                } else {
                    viewModel.emitToast("Receipt photo saved & attached")
                }
            }
        } else {
            pendingSlipExpenseId = null
        }
    }

    val aadhaarPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val (unitNo, tenantNm) = pendingAadhaarContext
            val savedDoc = TenantDocumentManager.persistAadhaarPhoto(
                context = context,
                uri = uri,
                flatNumber = unitNo,
                tenantName = tenantNm
            )
            if (savedDoc != null) {
                pickedAadhaarDocName = savedDoc
                viewModel.emitToast("Aadhaar card photo attached ($savedDoc)")
            } else {
                viewModel.emitToast("Could not save selected Aadhaar card photo")
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collectLatest { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    if (currentTab != MainTab.DASHBOARD) {
        BackHandler {
            currentTab = MainTab.DASHBOARD
        }
    }

    when (val state = dashboardState) {
        UiState.Loading -> {
            BrandedSplashOverlay(
                subtitle = "Syncing property ledger...",
                showSpinner = true
            )
        }

        is UiState.Error -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { viewModel.retrySync() },
                                modifier = Modifier.testTag("retry_sync_button")
                            ) {
                                Text("Retry Sync")
                            }
                            OutlinedButton(
                                onClick = triggerCleanSignOut,
                                modifier = Modifier.testTag("error_sign_out_button")
                            ) {
                                Text("Sign Out & Re-Sign In")
                            }
                        }
                        OutlinedButton(
                            onClick = { showAccountSheet = true },
                            modifier = Modifier.testTag("error_account_options_button")
                        ) {
                            Text("Account Options")
                        }
                        if (state.diagnostics.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp)
                                    .testTag("sync_error_diagnostics_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Sync Diagnostics",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = state.diagnostics,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                            cm?.setPrimaryClip(
                                                android.content.ClipData.newPlainText(
                                                    "Rent Hisab Sync Diagnostics",
                                                    state.diagnostics
                                                )
                                            )
                                            Toast.makeText(context, "Diagnostics copied", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.testTag("copy_sync_diagnostics_button")
                                    ) {
                                        Text("Copy Details")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        is UiState.Success -> {
            val data = state.data
            val latestData by rememberUpdatedState(data)

            LaunchedEffect(
                data.activeProperty.id,
                data.activeProperty.autoDispatchEnabled,
                data.activeProperty.autoDispatchDay,
                data.activeProperty.cycleMonth,
                data.activeProperty.autoDispatchMonth,
                data.flats.size,
                resumeTick
            ) {
                viewModel.checkAndAutoGenerateCycleBillsIfDue(
                    property = data.activeProperty,
                    flats = data.flats
                )
            }

            LaunchedEffect(data.properties, data.allFlats) {
                val anyAutomatic = data.properties.any { it.autoDispatchEnabled } ||
                    data.allFlats.any { it.nextMonthRentIncrease > 0L }
                withContext(Dispatchers.IO) {
                    AutoCycleBillBackgroundService.syncWorkSchedule(context, anyAutomatic)
                }
            }

            LaunchedEffect(
                currentUser.uid,
                data.allFlats,
                data.properties,
                data.activeProperty,
                data.needsInitialPropertySetup,
                resumeTick
            ) {
                val propsById = data.properties.associateBy { it.id }
                val (pendingUpi, pendingDiscom) = withContext(Dispatchers.IO) {
                    RentReminderStore.ensureActiveUser(context, currentUser.uid)
                    UpiPaymentAutoSyncStore.ensureActiveUser(context, currentUser.uid)
                    DiscomSmsAutoSyncStore.ensureActiveUser(context, currentUser.uid)

                    if (data.needsInitialPropertySetup) {
                        RentReminderStore.saveSnapshots(context, emptyList(), ownerUserId = currentUser.uid)
                        UpiPaymentAutoSyncStore.saveTenantSnapshots(context, emptyList(), ownerUserId = currentUser.uid)
                        DiscomSmsAutoSyncStore.saveUscSnapshots(context, emptyList(), ownerUserId = currentUser.uid)
                        RentDueNotificationHelper.cancelAllNotifications(context)
                        RentDueBackgroundService.cancelPeriodicChecks(context)
                        return@withContext emptyList<com.example.notifications.PendingAutoUpiPayment>() to
                            emptyList<com.example.notifications.PendingDiscomSmsEvent>()
                    }

                    // Immediately dismiss any stale reminder notifications for flats that are already paid
                    data.allFlats.forEach { flat ->
                        if (flat.isRentSettled || flat.flatStatusEnum == FlatStatus.VACANT) {
                            RentDueNotificationHelper.cancelFlatReminderNotifications(context, flat.id)
                        }
                    }

                    val snapshots = data.allFlats.mapNotNull { flat ->
                        val prop = propsById[flat.propertyId] ?: data.activeProperty
                        flat.toReminderSnapshot(prop.name, prop.upiId, prop.cycleMonth)
                    }
                    RentReminderStore.saveSnapshots(context, snapshots, ownerUserId = currentUser.uid)
                    val hasUnsettledPendingFlats = snapshots.any { !it.settledThisCycle && it.pendingAmount > 0L }
                    if (snapshots.isNotEmpty()) {
                        RentDueBackgroundService.schedulePeriodicChecks(context)
                    }
                    if (hasUnsettledPendingFlats && RentReminderStore.isOverdueAutoReminderEnabled(context)) {
                        RentDueBackgroundService.runImmediateCheck(context, forceNotify = false)
                    }

                    val upiSnapshots = data.allFlats.mapNotNull { flat ->
                        val prop = propsById[flat.propertyId] ?: data.activeProperty
                        flat.toUpiSnapshot(prop.name, prop.cycleMonth)
                    }
                    UpiPaymentAutoSyncStore.saveTenantSnapshots(context, upiSnapshots, ownerUserId = currentUser.uid)

                    val uscSnapshots = data.allFlats.mapNotNull { flat ->
                        val prop = propsById[flat.propertyId] ?: data.activeProperty
                        val discom = IndiaElectricityCatalog.resolveForProperty(prop)
                        flat.toUscSnapshot(prop.name, discom.shortName, prop.cycleMonth)
                    }
                    DiscomSmsAutoSyncStore.saveActivePropertyContext(
                        context = context,
                        propertyId = data.activeProperty.id,
                        propertyName = data.activeProperty.name,
                        ownerUserId = currentUser.uid
                    )
                    DiscomSmsAutoSyncStore.saveUscSnapshots(context, uscSnapshots, ownerUserId = currentUser.uid)

                    if (UpiPaymentAutoSyncStore.isNotificationListenerEnabled(context)) {
                        if (!com.example.notifications.UpiPaymentNotificationListenerService.isServiceConnected()) {
                            UpiPaymentAutoSyncStore.requestNotificationListenerRebind(context)
                        }
                        if (UpiPaymentAutoSyncStore.isAutoSyncEnabled(context) && upiSnapshots.isNotEmpty()) {
                            com.example.notifications.UpiPaymentNotificationListenerService.scanActivePaymentNotificationsNow()
                        }
                    }

                    UpiPaymentAutoSyncStore.getPendingPayments(context) to
                        DiscomSmsAutoSyncStore.getPendingEvents(context)
                }

                pendingUpi.forEach { payment ->
                    viewModel.processAutoUpiPayment(
                        payment = payment,
                        flats = data.allFlats.ifEmpty { data.flats },
                        property = data.activeProperty,
                        allProperties = data.properties.ifEmpty { listOf(data.activeProperty) },
                        onProcessed = { success ->
                            if (success) {
                                UpiPaymentAutoSyncStore.markPaymentSynced(context, payment.eventId)
                            }
                        }
                    )
                }

                pendingDiscom.forEach { discomEvent ->
                    viewModel.processDiscomSmsEvent(
                        event = discomEvent,
                        flats = data.allFlats.ifEmpty { data.flats },
                        activeProperty = data.activeProperty,
                        allProperties = data.properties.ifEmpty { listOf(data.activeProperty) },
                        onProcessed = { success ->
                            if (success) {
                                DiscomSmsAutoSyncStore.markEventSynced(context, discomEvent.eventId)
                                lastDetectedDiscomSummary = DiscomSmsAutoSyncStore.getLastDetectedSummary(context)
                            }
                        }
                    )
                }
            }

            // Live listener for real-time incoming UPI payments while the app is open
            // Keyed on Unit with rememberUpdatedState so collector never restarts or drops events
            LaunchedEffect(Unit) {
                UpiAutoPaymentBus.events.collect { payment ->
                    val current = latestData
                    viewModel.processAutoUpiPayment(
                        payment = payment,
                        flats = current.allFlats.ifEmpty { current.flats },
                        property = current.activeProperty,
                        allProperties = current.properties.ifEmpty { listOf(current.activeProperty) },
                        onProcessed = { success ->
                            if (success) {
                                UpiPaymentAutoSyncStore.markPaymentSynced(context, payment.eventId)
                            }
                        }
                    )
                }
            }

            // Live listener for real-time incoming TGSPDCL / Google Messages bill & payment-done messages
            LaunchedEffect(Unit) {
                DiscomSmsAutoSyncBus.events.collect { discomEvent ->
                    val current = latestData
                    viewModel.processDiscomSmsEvent(
                        event = discomEvent,
                        flats = current.allFlats.ifEmpty { current.flats },
                        activeProperty = current.activeProperty,
                        allProperties = current.properties.ifEmpty { listOf(current.activeProperty) },
                        onProcessed = { success ->
                            if (success) {
                                DiscomSmsAutoSyncStore.markEventSynced(context, discomEvent.eventId)
                                lastDetectedDiscomSummary = DiscomSmsAutoSyncStore.getLastDetectedSummary(context)
                            }
                        }
                    )
                }
            }

            val runReminderCheckNow: () -> Unit = {
                if (!RentDueNotificationHelper.hasNotificationPermission(context)) {
                    requestNotificationPermission()
                } else {
                    val snapshots = data.flats.mapNotNull {
                        it.toReminderSnapshot(
                            data.activeProperty.name,
                            data.activeProperty.upiId,
                            data.activeProperty.cycleMonth
                        )
                    }
                    RentReminderStore.saveSnapshots(context, snapshots, ownerUserId = currentUser.uid)
                    val upcomingMatches = RentDueCalculator.evaluateDueReminders(snapshots)
                    val overdueMatches = if (overdueAutoReminderEnabled) {
                        RentDueCalculator.evaluateOverdueReminders(snapshots)
                    } else {
                        emptyList()
                    }
                    RentDueBackgroundService.runImmediateCheck(context, forceNotify = true)
                    val total = upcomingMatches.size + overdueMatches.size
                    if (total == 0) {
                        viewModel.emitToast("Check complete: no upcoming or past-5th overdue tenants")
                    } else {
                        viewModel.emitToast("Triggered $total rent reminder notification(s)")
                    }
                }
            }

            val alertCount = remember(data.flats, data.activeProperty.unitAlertThreshold) {
                data.flats.count {
                    it.flatStatusEnum != FlatStatus.VACANT &&
                        (!it.isRentSettled ||
                            it.effectivePendingAmount > 0L ||
                            it.unitsConsumed > data.activeProperty.unitAlertThreshold ||
                            RentDueCalculator.daysUntilDue(it) == 3)
                }
            }

            val showFirstPropertyOnboarding = data.needsInitialPropertySetup &&
                !initialOnboardingCompleted &&
                !accessStatus.isLockedForPayment

            if (showFirstPropertyOnboarding) {
                FirstPropertyOnboardingScreen(
                    ownerDisplayName = resolvedOwnerName,
                    isSaving = isSavingInitialProperty,
                    errorMessage = initialOnboardingError,
                    snackbarHostState = snackbarHostState,
                    onSaveProperty = { propName, propSub, propAddr, propBudget, propTarget, propUpi, propUnitType ->
                        isSavingInitialProperty = true
                        initialOnboardingError = null
                        viewModel.completeInitialPropertySetup(
                            name = propName,
                            subTitle = propSub,
                            address = propAddr,
                            monthlyBudget = propBudget,
                            rentTarget = propTarget,
                            upiId = propUpi,
                            propertyUnitType = propUnitType,
                            onResult = { success, errorMsg ->
                                isSavingInitialProperty = false
                                if (success) {
                                    initialOnboardingCompleted = true
                                    currentTab = MainTab.DASHBOARD
                                } else {
                                    initialOnboardingError = errorMsg ?: "Could not save property. Please try again."
                                }
                            }
                        )
                    },
                    onSignOut = {
                        triggerCleanSignOut()
                    }
                )
            } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        RentLedgerNavRail(
                            currentTab = currentTab,
                            onTabSelected = {
                                if (accessStatus.isLockedForPayment) {
                                    openAutoDebitPaywall()
                                } else {
                                    whatsAppSettingsFlatId = null
                                    currentTab = it
                                }
                            }
                        )
                    }

                    Scaffold(
                        containerColor = MaterialTheme.colorScheme.surface,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            RentLedgerTopBar(
                                property = data.activeProperty,
                                occupiedCount = data.occupiedCount,
                                vacantCount = data.vacantCount,
                                alertCount = alertCount,
                                onPropertyClick = {
                                    if (accessStatus.isLockedForPayment) openAutoDebitPaywall()
                                    else showPropertySheet = true
                                },
                                onNotificationsClick = {
                                    if (accessStatus.isLockedForPayment) openAutoDebitPaywall()
                                    else showNotificationsSheet = true
                                },
                                onProfileClick = { showAccountSheet = true },
                                onSubscriptionClick = {
                                    paymentViewModel.clearStatusBanner()
                                    showSubscriptionSheet = true
                                }
                            )
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                RentLedgerBottomBar(
                                    currentTab = currentTab,
                                    onTabSelected = {
                                        if (accessStatus.isLockedForPayment) {
                                            openAutoDebitPaywall()
                                        } else {
                                            whatsAppSettingsFlatId = null
                                            currentTab = it
                                        }
                                    }
                                )
                            }
                        }
                    ) { innerPadding ->
                        val activeWhatsAppSettingsFlat = remember(whatsAppSettingsFlatId, data.allFlats, data.flats) {
                            whatsAppSettingsFlatId?.let { targetId ->
                                (data.allFlats.ifEmpty { data.flats }).firstOrNull { it.id == targetId }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (activeWhatsAppSettingsFlat != null) {
                                val targetProperty = remember(
                                    activeWhatsAppSettingsFlat.propertyId,
                                    data.properties,
                                    data.activeProperty
                                ) {
                                    data.properties.firstOrNull { it.id == activeWhatsAppSettingsFlat.propertyId }
                                        ?: data.activeProperty
                                }
                                TenantWhatsAppSettingsScreen(
                                    flat = activeWhatsAppSettingsFlat,
                                    property = targetProperty,
                                    onSaveSettings = { countryCode, mobileNumber, consent, enabled, sendBills, sendReminders, sendReceipts, onComplete ->
                                        viewModel.updateTenantWhatsAppConfig(
                                            flat = activeWhatsAppSettingsFlat,
                                            countryCode = countryCode,
                                            mobileNumber = mobileNumber,
                                            notificationConsent = consent,
                                            notificationsEnabled = enabled,
                                            sendBills = sendBills,
                                            sendReminders = sendReminders,
                                            sendReceipts = sendReceipts,
                                            onComplete = onComplete
                                        )
                                    },
                                    onNavigateBack = { whatsAppSettingsFlatId = null }
                                )
                            } else when (currentTab) {
                                MainTab.DASHBOARD -> DashboardScreen(
                                    data = data,
                                    onChangeCycleMonth = { month ->
                                        viewModel.changeCycleMonth(data.activeProperty, month)
                                    },
                                    onOpenNewCycleModal = { showNewCycleSheet = true },
                                    onOpenAddExpense = {
                                        expenseAttachmentName = ""
                                        editingExpenseTarget = true to null
                                    },
                                    onOpenAddFlat = {
                                        addFlatTarget = true to null
                                    },
                                    onOpenReceiveRent = { flat ->
                                        receiveTargetFlat = true to flat
                                    },
                                    onNavigateToBills = { currentTab = MainTab.BILLS },
                                    onNavigateToExpenses = { currentTab = MainTab.EXPENSES },
                                    onSendReminder = { flat ->
                                        PlatformActions.launchWhatsAppDispatch(context, data.activeProperty, flat)
                                        viewModel.dispatchBill(flat, "WhatsApp")
                                    },
                                    onNotifyAllPending = {
                                        val pending = data.flats.filter {
                                            it.flatStatusEnum != FlatStatus.VACANT && !it.isRentSettled
                                        }
                                        if (pending.isEmpty()) {
                                            viewModel.emitToast("All occupied flats have settled rent for this cycle")
                                        } else {
                                            PlatformActions.launchBatchShareBills(context, data.activeProperty, pending)
                                            viewModel.dispatchAllPendingBills(data.flats)
                                        }
                                    },
                                    onOpenCashFlowDetail = { entry ->
                                        cashFlowDetailTarget = entry
                                    },
                                    onOpenPropertySettings = { showPropertySheet = true },
                                    onNavigateToOverview = { currentTab = MainTab.OVERVIEW },
                                    onNavigateToMaintenance = {
                                        expensesSubMode = ExpensesSubMode.REPAIRS
                                        currentTab = MainTab.EXPENSES
                                    },
                                    onOpenAddMaintenance = {
                                        editingMaintenanceTarget = true to null
                                    },
                                    onOpenAiAssistant = {
                                        showAiAssistantSheet = true
                                    },
                                    onOpenTenantCategory = { category ->
                                        viewModel.setTenantCategoryTab(category)
                                        currentTab = MainTab.TENANTS
                                    },
                                    onOpenSubscription = {
                                        paymentViewModel.clearStatusBanner()
                                        showSubscriptionSheet = true
                                    }
                                )

                                MainTab.OVERVIEW -> FinancialOverviewScreen(
                                    data = data,
                                    onOpenRecordRent = { receiveTargetFlat = true to null },
                                    onOpenAddExpense = {
                                        expenseAttachmentName = ""
                                        editingExpenseTarget = true to null
                                    },
                                    onNavigateToExpenses = { currentTab = MainTab.EXPENSES },
                                    onSelectCycleMonth = { month ->
                                        viewModel.changeCycleMonth(data.activeProperty, month)
                                    },
                                    onSaveOwnerPdf = { period, snapshot ->
                                        pendingOwnerPdfExport = Triple(data, period, snapshot)
                                        val suggested = FinancialReportPdfExporter.suggestedFileName(
                                            propertyName = data.activeProperty.name,
                                            period = period,
                                            cycleMonth = data.activeProperty.cycleMonth
                                        )
                                        saveOwnerPdfLauncher.launch(suggested)
                                    },
                                    onShareOwnerPdf = { period, snapshot ->
                                        val ok = FinancialReportPdfExporter.sharePdfReport(
                                            context = context,
                                            data = data,
                                            snapshot = snapshot,
                                            period = period,
                                            ownerName = resolvedOwnerName,
                                            ownerEmail = resolvedOwnerContact
                                        )
                                        if (ok) {
                                            viewModel.emitToast("Prepared Owner Financial PDF (${period.label}) for sharing")
                                        } else {
                                            viewModel.emitToast("Could not generate Owner Financial PDF")
                                        }
                                    },
                                    onPreviewOwnerPdf = { period, snapshot ->
                                        val ok = FinancialReportPdfExporter.openPdfPreview(
                                            context = context,
                                            data = data,
                                            snapshot = snapshot,
                                            period = period,
                                            ownerName = resolvedOwnerName,
                                            ownerEmail = resolvedOwnerContact
                                        )
                                        if (!ok) {
                                            viewModel.emitToast("Could not open PDF preview")
                                        }
                                    }
                                )

                                MainTab.TENANTS -> TenantsScreen(
                                    data = data,
                                    searchQuery = tenantSearchQuery,
                                    activeFilter = tenantFilterTab,
                                    onSearchQueryChange = viewModel::setTenantSearchQuery,
                                    onFilterChange = viewModel::setTenantFilterTab,
                                    onSyncPortalNow = {
                                        val activeDiscom = IndiaElectricityCatalog.resolveForProperty(data.activeProperty)
                                        viewModel.syncTsspdclMeters(
                                            data.activeProperty.id,
                                            data.flats,
                                            data.activeProperty.unitAlertThreshold,
                                            activeDiscom
                                        )
                                    },
                                    onOpenReceiveModal = { flat ->
                                        receiveTargetFlat = true to flat
                                    },
                                    onOpenVacateModal = { flat ->
                                        vacateTargetFlat = flat
                                    },
                                    onOpenTsspdclModal = { flat ->
                                        tsspdclTargetFlat = flat
                                    },
                                    onOpenAddFlatModal = { flat ->
                                        addFlatTarget = true to flat
                                    },
                                    onDeleteFlat = { flat ->
                                        viewModel.deleteFlat(flat)
                                    },
                                    onShareBill = { flat ->
                                        shareFormattedBill(context, data.activeProperty, flat)
                                    },
                                    onSendWhatsApp = { flat ->
                                        PlatformActions.launchWhatsAppDispatch(context, data.activeProperty, flat)
                                        viewModel.dispatchBill(flat, "WhatsApp")
                                    },
                                    onOpenPastTenants = { flat ->
                                        pastTenantsTargetFlat = flat
                                    },
                                    onOpenStatement = { flat ->
                                        statementTargetFlat = flat
                                    },
                                    onOpenCommonCurrentModal = {
                                        showCommonCurrentSheet = true
                                    },
                                    activeCategory = tenantCategoryTab,
                                    onCategoryChange = viewModel::setTenantCategoryTab,
                                    onOpenElectricityBoardPicker = { showElectricityBoardPicker = true },
                                    onSwitchPropertyClick = { showPropertySheet = true },
                                    onOpenWhatsAppSettings = { flat ->
                                        whatsAppSettingsFlatId = flat.id
                                    },
                                    onOpenDiscomSmsSync = { showDiscomSmsSyncSheet = true },
                                    discomListenerEnabled = upiListenerEnabled,
                                    onOpenDocuments = { flat ->
                                        documentsTargetFlatId = flat.id
                                    },
                                    onOpenRentalAgreement = { flat ->
                                        agreementTargetFlatId = flat.id
                                    }
                                )

                                MainTab.EXPENSES -> ExpensesScreen(
                                    data = data,
                                    activeFilter = expenseFilterTab,
                                    sortOrder = expenseSortOrder,
                                    onFilterChange = viewModel::setExpenseFilterTab,
                                    onCycleSortOrder = viewModel::cycleExpenseSortOrder,
                                    onChangeCycleMonth = { month ->
                                        viewModel.changeCycleMonth(data.activeProperty, month)
                                    },
                                    onOpenRecordExpense = { autoScan ->
                                        if (autoScan) {
                                            pendingSlipExpenseId = null
                                            aiViewModel.clearReceiptScanState()
                                            autoScanOnNextPick = true
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        } else {
                                            aiViewModel.clearReceiptScanState()
                                            expenseAttachmentName = ""
                                            editingExpenseTarget = true to null
                                        }
                                    },
                                    onOpenEditExpense = { expense ->
                                        expenseAttachmentName = expense.attachmentName
                                        editingExpenseTarget = true to expense
                                    },
                                    onExportReport = { format ->
                                        val ok = if (format.equals("PDF", ignoreCase = true)) {
                                            PlatformActions.exportAndShareCaPdf(context, data)
                                        } else {
                                            PlatformActions.exportAndShareCaCsv(context, data)
                                        }
                                        if (ok) {
                                            viewModel.emitToast("Exported $format CA report for ${data.activeProperty.cycleMonth}")
                                        } else {
                                            viewModel.emitToast("Could not prepare $format file")
                                        }
                                    },
                                    onAttachSlip = { expense ->
                                        pendingSlipExpenseId = expense.id
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    subMode = expensesSubMode,
                                    onSubModeChange = { expensesSubMode = it },
                                    maintenanceStatusFilter = maintenanceStatusFilter,
                                    maintenanceCategoryFilter = maintenanceCategoryFilter,
                                    onMaintenanceStatusFilterChange = viewModel::setMaintenanceStatusFilter,
                                    onMaintenanceCategoryFilterChange = viewModel::setMaintenanceCategoryFilter,
                                    onOpenAddMaintenance = {
                                        editingMaintenanceTarget = true to null
                                    },
                                    onOpenEditMaintenance = { req ->
                                        editingMaintenanceTarget = true to req
                                    },
                                    onStartMaintenance = viewModel::startMaintenanceRequest,
                                    onOpenResolveMaintenance = { req ->
                                        resolveMaintenanceTarget = req
                                    },
                                    onReopenMaintenance = viewModel::reopenMaintenanceRequest
                                )

                                MainTab.BILLS -> BillsWhatsAppScreen(
                                    data = data,
                                    queueFilter = dispatchQueueFilter,
                                    onCycleQueueFilter = viewModel::cycleDispatchQueueFilter,
                                    onOpenNewCycleModal = { showNewCycleSheet = true },
                                    onSyncAllUscs = {
                                        val activeDiscom = IndiaElectricityCatalog.resolveForProperty(data.activeProperty)
                                        viewModel.syncTsspdclMeters(
                                            data.activeProperty.id,
                                            data.flats,
                                            data.activeProperty.unitAlertThreshold,
                                            activeDiscom
                                        )
                                    },
                                    onDispatchBill = { flat, channel ->
                                        if (channel.equals("SMS", ignoreCase = true)) {
                                            if (AutoBillSmsDispatcher.resolveTenantSmsPhone(flat).isBlank()) {
                                                viewModel.emitToast(
                                                    "Add tenant phone number for ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} to send SMS"
                                                )
                                            } else {
                                                PlatformActions.launchSmsDispatch(context, data.activeProperty, flat)
                                                viewModel.dispatchBill(flat, "SMS")
                                            }
                                        } else {
                                            PlatformActions.launchWhatsAppDispatch(context, data.activeProperty, flat)
                                            viewModel.dispatchBill(flat, channel)
                                        }
                                    },
                                    onSendRentReminder = { flat, channel ->
                                        val launched = if (channel.equals("SMS", ignoreCase = true)) {
                                            if (AutoBillSmsDispatcher.resolveTenantSmsPhone(flat).isBlank()) {
                                                viewModel.emitToast(
                                                    "Add tenant phone number for ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} to send SMS"
                                                )
                                                false
                                            } else {
                                                PlatformActions.launchSmsRentReminder(context, data.activeProperty, flat)
                                            }
                                        } else {
                                            PlatformActions.launchWhatsAppRentReminder(context, data.activeProperty, flat)
                                        }
                                        if (launched) {
                                            val cycleKey = RentDueCalculator.currentOverdueCycleKey()
                                            RentReminderStore.markOverdueSentForCycle(context, flat.id, cycleKey)
                                            overdueSentFlatIds = overdueSentFlatIds + flat.id
                                        } else if (!channel.equals("SMS", ignoreCase = true)) {
                                            Toast.makeText(
                                                context,
                                                "Unable to open $channel on this device",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    onOpenTsspdclModal = { flat ->
                                        tsspdclTargetFlat = flat
                                    },
                                    onViewDispatchReceipt = { flat ->
                                        dispatchReceiptTargetFlat = flat
                                    },
                                    onDraftNoticeWithAi = { flat ->
                                        showAiAssistantSheet = true
                                        aiViewModel.draftTenantNotice(flat, data.activeProperty)
                                    },
                                    onOpenElectricityBoardPicker = { showElectricityBoardPicker = true },
                                    onCollectRent = { flat ->
                                        receiveTargetFlat = true to flat
                                    },
                                    onOpenAutoGenerateSheet = { showAutoGenerateBillsSheet = true },
                                    onOpenDiscomSmsSync = { showDiscomSmsSyncSheet = true },
                                    onOpenCommonCurrentModal = { showCommonCurrentSheet = true },
                                    discomListenerEnabled = upiListenerEnabled,
                                    overdueAutoReminderEnabled = overdueAutoReminderEnabled,
                                    preferredReminderChannel = preferredReminderChannel,
                                    overdueSentFlatIds = overdueSentFlatIds,
                                    openOverdueQueueInitially = openOverdueQueueExtra,
                                    onToggleOverdueAutoReminder = { enabled ->
                                        overdueAutoReminderEnabled = enabled
                                        scope.launch(Dispatchers.IO) {
                                            RentReminderStore.setOverdueAutoReminderEnabled(context, enabled)
                                            RentDueBackgroundService.schedulePeriodicChecks(context)
                                            if (enabled) {
                                                RentDueBackgroundService.runImmediateCheck(context, forceNotify = false)
                                            }
                                        }
                                        if (enabled && !hasNotificationPermission) {
                                            requestNotificationPermission()
                                        }
                                        viewModel.emitToast(
                                            if (enabled) {
                                                "Auto reminder after 5th enabled (${preferredReminderChannel.label})"
                                            } else {
                                                "Auto reminder after 5th paused"
                                            }
                                        )
                                    },
                                    onSelectReminderChannel = { channel ->
                                        preferredReminderChannel = channel
                                        scope.launch(Dispatchers.IO) {
                                            RentReminderStore.setPreferredAutoReminderChannel(context, channel)
                                        }
                                        viewModel.emitToast("Auto reminder channel set to ${channel.label}")
                                    },
                                    autoSmsPermissionGranted = hasSendSmsPermission,
                                    ownerPhoneNumber = currentUser.phoneNumber.orEmpty(),
                                    onToggleAutoSmsOnGenerate = { enabled ->
                                        viewModel.toggleAutoSmsOnBillGeneration(data.activeProperty, enabled)
                                    },
                                    onRequestSmsPermission = {
                                        viewModel.emitToast("Tap SMS on any bill to open your pre-filled SMS composer.")
                                    },
                                    onOpenPropertySettings = { showPropertySheet = true }
                                )
                            }

                            if (accessStatus.isLockedForPayment) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("trial_expired_overlay")
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 10.dp)
                                            .clickable { openAutoDebitPaywall() }
                                            .testTag("trial_expired_lock_bar"),
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                                        ),
                                        shadowElevation = 4.dp
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "Services locked after 1-month free trial",
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "1-Month Free Access Ended",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                                Text(
                                                    text = "Tap any service or activate Auto-Debit to restore full access.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.88f)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Button(
                                                onClick = openAutoDebitPaywall,
                                                modifier = Modifier.testTag("trial_expired_activate_autopay_btn")
                                            ) {
                                                Text("Auto-Debit")
                                            }
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = openAutoDebitPaywall
                                            )
                                            .testTag("trial_expired_tap_interceptor")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Sheet Modals
            receiveTargetFlat?.let { (_, flat) ->
                ReceivePaymentSheet(
                    initialFlat = flat,
                    occupiedFlats = data.flats.filter { it.flatStatusEnum != FlatStatus.VACANT },
                    onAddFlatClick = {
                        receiveTargetFlat = null
                        addFlatTarget = true to null
                    },
                    onDismiss = { receiveTargetFlat = null },
                    onConfirmPayment = { target, amount, mode ->
                        RentDueNotificationHelper.cancelFlatReminderNotifications(context, target.id)
                        viewModel.collectRentPayment(target, amount, mode, data.activeProperty.cycleMonth)
                        receiveTargetFlat = null
                    }
                )
            }

            vacateTargetFlat?.let { flat ->
                VacateTenantSheet(
                    flat = flat,
                    onDismiss = { vacateTargetFlat = null },
                    onConfirmVacate = { target, archiveNoc ->
                        viewModel.vacateTenant(target, archiveNoc)
                        vacateTargetFlat = null
                    }
                )
            }

            tsspdclTargetFlat?.let { flat ->
                val activeDiscom = IndiaElectricityCatalog.resolveForProperty(data.activeProperty)
                TsspdclBreakdownSheet(
                    flat = flat,
                    thresholdUnits = data.activeProperty.unitAlertThreshold,
                    slabAlertEnabled = data.activeProperty.slabAlertEnabled,
                    onToggleSlabAlert = { enabled ->
                        viewModel.toggleSlabAlert(data.activeProperty, enabled)
                    },
                    onSaveMeter = { prevRdg, currRdg, waterAmt, addToPending ->
                        viewModel.updateSingleFlatMeter(
                            propertyId = data.activeProperty.id,
                            flat = flat,
                            newPrevReading = prevRdg,
                            newCurrReading = currRdg,
                            newWaterBill = waterAmt,
                            addElectricityToPending = addToPending,
                            unitThreshold = data.activeProperty.unitAlertThreshold,
                            discom = activeDiscom
                        )
                    },
                    onDismiss = {
                        tsspdclTargetFlat = null
                    },
                    property = data.activeProperty,
                    onChangeBoardClick = { showElectricityBoardPicker = true },
                    onToggleElectricityPaid = { paid ->
                        viewModel.updateElectricityBillPaidStatus(flat, paid)
                        tsspdclTargetFlat = flat.copy(electricityBillPaid = paid)
                    }
                )
            }

            editingExpenseTarget?.let { (_, existingExpense) ->
                AddOrEditExpenseSheet(
                    editingExpense = existingExpense,
                    initialAttachmentLabel = expenseAttachmentName,
                    onLaunchPhotoPicker = { expId ->
                        pendingSlipExpenseId = expId
                        autoScanOnNextPick = true
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onDismiss = {
                        aiViewModel.clearReceiptScanState()
                        editingExpenseTarget = null
                        expenseAttachmentName = ""
                    },
                    onSaveExpense = { title, vendor, tag, category, amount, mode, slip ->
                        viewModel.addExpense(
                            propertyId = data.activeProperty.id,
                            title = title,
                            vendorName = vendor,
                            tagLabel = tag,
                            category = category,
                            amount = amount,
                            paymentMode = mode,
                            attachmentName = slip,
                            cycleMonth = data.activeProperty.cycleMonth
                        )
                        aiViewModel.clearReceiptScanState()
                        editingExpenseTarget = null
                        expenseAttachmentName = ""
                    },
                    onUpdateExpense = { id, title, vendor, tag, category, amount, mode ->
                        viewModel.updateExpense(id, title, vendor, tag, category, amount, mode)
                        aiViewModel.clearReceiptScanState()
                        editingExpenseTarget = null
                        expenseAttachmentName = ""
                    },
                    onDeleteExpense = { id ->
                        viewModel.deleteExpense(id)
                        aiViewModel.clearReceiptScanState()
                        editingExpenseTarget = null
                        expenseAttachmentName = ""
                    },
                    receiptScanState = receiptScanState,
                    onScanReceiptBitmap = { bitmap ->
                        aiViewModel.scanReceiptBitmap(bitmap)
                    }
                )
            }

            editingMaintenanceTarget?.let { (_, existingRequest) ->
                AddOrEditMaintenanceSheet(
                    editingRequest = existingRequest,
                    flats = data.flats,
                    onDismiss = { editingMaintenanceTarget = null },
                    onSaveRequest = { flatId, unitLabel, title, description, category, priority, vendor, estimatedCost ->
                        viewModel.addMaintenanceRequest(
                            propertyId = data.activeProperty.id,
                            flatId = flatId,
                            unitLabel = unitLabel,
                            title = title,
                            description = description,
                            category = category,
                            priority = priority,
                            assignedVendor = vendor,
                            estimatedCost = estimatedCost
                        )
                        editingMaintenanceTarget = null
                    },
                    onUpdateRequest = { id, flatId, unitLabel, title, description, category, priority, vendor, estimatedCost ->
                        viewModel.updateMaintenanceRequest(
                            requestId = id,
                            flatId = flatId,
                            unitLabel = unitLabel,
                            title = title,
                            description = description,
                            category = category,
                            priority = priority,
                            assignedVendor = vendor,
                            estimatedCost = estimatedCost
                        )
                        editingMaintenanceTarget = null
                    },
                    onDeleteRequest = { id ->
                        viewModel.deleteMaintenanceRequest(id)
                        editingMaintenanceTarget = null
                    }
                )
            }

            resolveMaintenanceTarget?.let { targetRequest ->
                ResolveMaintenanceSheet(
                    request = targetRequest,
                    onDismiss = { resolveMaintenanceTarget = null },
                    onConfirmResolve = { notes, finalCost, logExpense ->
                        viewModel.resolveMaintenanceRequest(
                            request = targetRequest,
                            resolutionNotes = notes,
                            finalCost = finalCost,
                            logExpenseOnResolve = logExpense,
                            cycleMonth = data.activeProperty.cycleMonth
                        )
                        resolveMaintenanceTarget = null
                    }
                )
            }

            addFlatTarget?.let { (_, prefillFlat) ->
                val activeDiscom = IndiaElectricityCatalog.resolveForProperty(data.activeProperty)
                val isNewTenantFlow = prefillFlat == null || prefillFlat.flatStatusEnum == FlatStatus.VACANT
                AddFlatTenantSheet(
                    prefillFlat = prefillFlat,
                    defaultCategory = prefillFlat?.unitCategoryEnum
                        ?: data.activeProperty.propertyUnitTypeEnum.coerceCategory(tenantCategoryTab),
                    onDismiss = {
                        addFlatTarget = null
                        pickedAadhaarDocName = ""
                    },
                    onSaveFlat = { existingId, flatNum, sub, name, phone, rent, deposit, usc, pending, prevM, currM, water, commonElec, dueDay, unitCategory ->
                        if (existingId != null) {
                            RentReminderStore.clearNotifiedCycleForFlat(context, existingId)
                        }
                        viewModel.addOrAssignFlat(
                            propertyId = data.activeProperty.id,
                            existingFlatId = existingId,
                            flatNumber = flatNum,
                            unitSubtitle = sub,
                            tenantName = name,
                            tenantPhone = phone,
                            monthlyRent = rent,
                            depositHeld = deposit,
                            uscNumber = usc,
                            pendingAmount = pending,
                            prevMeterReading = prevM,
                            currMeterReading = currM,
                            waterBillAmount = water,
                            commonElectricityAmount = commonElec,
                            rentDueDay = dueDay,
                            unitCategory = unitCategory,
                            discom = activeDiscom,
                            sendWelcomeSms = isNewTenantFlow && name.isNotBlank() && phone.isNotBlank(),
                            onSaved = {
                                if (RentReminderStore.isServiceEnabled(context)) {
                                    RentDueBackgroundService.runImmediateCheck(context, forceNotify = false)
                                }
                            }
                        )
                        addFlatTarget = null
                        pickedAadhaarDocName = ""
                    },
                    property = data.activeProperty,
                    ownerName = resolvedOwnerName.orEmpty(),
                    pickedAadhaarDocName = pickedAadhaarDocName,
                    onPickAadhaarPhoto = { unitNo, tenantNm ->
                        pendingAadhaarContext = unitNo to tenantNm
                        aadhaarPhotoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onOpenAgreementPdf = { pdfFile ->
                        val opened = TenantDocumentManager.openAgreementPdf(context, pdfFile)
                        if (!opened) {
                            viewModel.emitToast("Rental Agreement saved: ${pdfFile.name}")
                        }
                    },
                    onShareAgreementPdf = { pdfFile, tenantNm, unitLbl ->
                        val shared = TenantDocumentManager.shareAgreementPdf(context, pdfFile, tenantNm, unitLbl)
                        if (!shared) {
                            viewModel.emitToast("No app available to share Rental Agreement PDF")
                        }
                    },
                    onSaveFlatWithKyc = { form ->
                        if (form.existingId != null) {
                            RentReminderStore.clearNotifiedCycleForFlat(context, form.existingId)
                        }
                        val effectiveRentIncreaseMonth = if (form.nextMonthRentIncrease > 0L) {
                            AutoCycleBillScheduler.nextCycleMonthLabel(data.activeProperty.cycleMonth)
                        } else {
                            ""
                        }
                        val existingProfile = TenantAgreementProfileStore.loadForUnit(
                            context = context,
                            propertyId = data.activeProperty.id,
                            flatId = form.existingId,
                            unitCategory = form.unitCategory,
                            flatNumber = form.flatNumber
                        )
                        val agreementDetails = TenantAgreementDetails(
                            executionDate = form.agreementDate.ifBlank { TenantAgreementProfileStore.todayDateString() },
                            commencementDate = form.commencementDate.ifBlank {
                                form.agreementDate.ifBlank { TenantAgreementProfileStore.todayDateString() }
                            },
                            durationMonths = form.agreementDurationMonths.coerceIn(1, 120),
                            tenantAge = form.tenantAge,
                            tenantOccupation = form.tenantOccupation.ifBlank {
                                if (form.unitCategory == UnitCategory.COMMERCIAL) "Business" else ""
                            },
                            tenantFatherName = form.tenantFatherName,
                            businessName = form.businessName,
                            tenantPermanentAddress = form.tenantPermanentAddress,
                            landlordDetails = existingProfile.landlordDetails,
                            propertyAddress = existingProfile.propertyAddress
                        )
                        TenantAgreementProfileStore.saveForUnit(
                            context = context,
                            propertyId = data.activeProperty.id,
                            flatId = form.existingId,
                            unitCategory = form.unitCategory,
                            flatNumber = form.flatNumber,
                            details = agreementDetails
                        )
                        if (form.generateAgreementPdf && form.flatNumber.isNotBlank() && form.tenantName.isNotBlank()) {
                            scope.launch {
                                val generated = withContext(Dispatchers.IO) {
                                    TenantDocumentManager.generateRentalAgreementPdf(
                                        context = context,
                                        input = AgreementRenderInput(
                                            property = data.activeProperty,
                                            flatNumber = form.flatNumber,
                                            unitCategory = form.unitCategory,
                                            unitSubtitle = form.unitSubtitle,
                                            tenantName = form.tenantName,
                                            tenantPhone = form.tenantPhone,
                                            aadhaarNumber = form.aadhaarNumber,
                                            monthlyRent = form.monthlyRent,
                                            depositHeld = form.depositHeld,
                                            rentDueDay = form.rentDueDay,
                                            details = agreementDetails
                                        )
                                    )
                                }
                                if (generated != null) {
                                    val kindLabel = if (form.unitCategory == UnitCategory.COMMERCIAL) "Commercial" else "Residential"
                                    viewModel.emitToast("$kindLabel Rental Agreement auto-filled for ${form.tenantName}")
                                }
                            }
                        }
                        viewModel.addOrAssignFlat(
                            propertyId = data.activeProperty.id,
                            existingFlatId = form.existingId,
                            flatNumber = form.flatNumber,
                            unitSubtitle = form.unitSubtitle,
                            tenantName = form.tenantName,
                            tenantPhone = form.tenantPhone,
                            monthlyRent = form.monthlyRent,
                            depositHeld = form.depositHeld,
                            uscNumber = form.uscNumber,
                            pendingAmount = form.pendingAmount,
                            prevMeterReading = if (form.existingId != null) null else form.prevMeter,
                            currMeterReading = if (form.existingId != null) null else form.currMeter,
                            waterBillAmount = form.waterBill,
                            commonElectricityAmount = form.commonElectricityAmount,
                            rentDueDay = form.rentDueDay,
                            unitCategory = form.unitCategory,
                            discom = activeDiscom,
                            aadhaarNumber = form.aadhaarNumber,
                            aadhaarDocName = form.aadhaarDocName,
                            rentalAgreementName = form.rentalAgreementName,
                            tenantUpiId = form.tenantUpiId,
                            paymentSenderName = form.paymentSenderName,
                            whatsappCountryCode = form.whatsappCountryCode,
                            whatsappNumber = form.whatsappNumber,
                            whatsappOptIn = form.whatsappOptIn,
                            whatsappNotificationsEnabled = form.whatsappNotificationsEnabled,
                            whatsappSendBills = form.whatsappSendBills,
                            whatsappSendReminders = form.whatsappSendReminders,
                            whatsappSendReceipts = form.whatsappSendReceipts,
                            nextMonthRentIncrease = form.nextMonthRentIncrease,
                            rentIncreaseEffectiveMonth = effectiveRentIncreaseMonth,
                            sendWelcomeSms = isNewTenantFlow && form.sendWelcomeSms,
                            onSaved = {
                                if (RentReminderStore.isServiceEnabled(context)) {
                                    RentDueBackgroundService.runImmediateCheck(context, forceNotify = false)
                                }
                            }
                        )
                        addFlatTarget = null
                        pickedAadhaarDocName = ""
                    }
                )
            }

            cashFlowDetailTarget?.let { cf ->
                CashFlowDetailSheet(
                    entry = cf,
                    onShareReceipt = {
                        val body = "${cf.title}\nAmount: ${formatInr(cf.amount, showPlus = cf.inflow)}\nMode: ${cf.categoryBadge}\nTime: ${cf.timeLabel}\nProof: ${cf.proofLabel}"
                        val ok = PlatformActions.sharePlainText(
                            context = context,
                            title = "Share Transaction Receipt",
                            message = body
                        )
                        if (!ok) {
                            viewModel.emitToast("No app available to share this receipt")
                        }
                        cashFlowDetailTarget = null
                    },
                    onDeleteEntry = {
                        viewModel.deleteCashFlow(cf.id)
                        cashFlowDetailTarget = null
                    },
                    onDismiss = { cashFlowDetailTarget = null }
                )
            }

            statementTargetFlat?.let { targetFlat ->
                val flat = data.flats.firstOrNull { it.id == targetFlat.id } ?: targetFlat
                TenantStatementSheet(
                    flat = flat,
                    property = data.activeProperty,
                    cashFlows = data.cashFlows,
                    onEditFlat = {
                        statementTargetFlat = null
                        pickedAadhaarDocName = ""
                        addFlatTarget = true to flat
                    },
                    onCollectRent = {
                        statementTargetFlat = null
                        receiveTargetFlat = true to flat
                    },
                    onOpenMeterBreakdown = {
                        statementTargetFlat = null
                        tsspdclTargetFlat = flat
                    },
                    onShareStatement = {
                        shareFormattedBill(context, data.activeProperty, flat)
                    },
                    onDismiss = { statementTargetFlat = null },
                    ownerName = resolvedOwnerName.orEmpty(),
                    onSaveWhatsAppConfig = { countryCode, mobileNumber, notificationConsent ->
                        viewModel.updateTenantWhatsAppConfig(
                            flat = flat,
                            countryCode = countryCode,
                            mobileNumber = mobileNumber,
                            notificationConsent = notificationConsent
                        )
                    },
                    onOpenWhatsAppSettings = {
                        statementTargetFlat = null
                        whatsAppSettingsFlatId = flat.id
                    }
                )
            }

            documentsTargetFlatId?.let { targetId ->
                val targetFlat = (data.allFlats.ifEmpty { data.flats }).firstOrNull { it.id == targetId }
                if (targetFlat != null) {
                    TenantDocumentsSheet(
                        flat = targetFlat,
                        onAddDocument = { doc ->
                            viewModel.addTenantDocument(targetFlat, doc)
                        },
                        onDeleteDocument = { doc ->
                            viewModel.deleteTenantDocument(
                                flat = targetFlat,
                                document = doc,
                                onDeleted = {
                                    TenantDocumentManager.deleteTenantDocFile(context, doc.fileName)
                                }
                            )
                        },
                        onEmitMessage = { msg -> viewModel.emitToast(msg) },
                        onDismiss = { documentsTargetFlatId = null }
                    )
                } else {
                    documentsTargetFlatId = null
                }
            }

            agreementTargetFlatId?.let { targetId ->
                val targetFlat = (data.allFlats.ifEmpty { data.flats }).firstOrNull { it.id == targetId }
                if (targetFlat != null) {
                    RentalAgreementSheet(
                        flat = targetFlat,
                        property = data.activeProperty,
                        onEmitMessage = { msg -> viewModel.emitToast(msg) },
                        onDismiss = { agreementTargetFlatId = null }
                    )
                } else {
                    agreementTargetFlatId = null
                }
            }

            pastTenantsTargetFlat?.let { flat ->
                PastTenantsSheet(
                    flatNumberFilter = flat.flatNumber,
                    records = data.pastTenants,
                    onDismiss = { pastTenantsTargetFlat = null }
                )
            }

            if (showNewCycleSheet) {
                NewCycleSheet(
                    currentCycle = data.activeProperty.cycleMonth,
                    occupiedCount = data.occupiedCount,
                    onGenerateCycle = { newMonth ->
                        viewModel.generateCycleBills(
                            propertyId = data.activeProperty.id,
                            newCycleMonth = newMonth,
                            occupiedFlats = data.flats
                        )
                    },
                    onDismiss = { showNewCycleSheet = false }
                )
            }

            if (showAutoGenerateBillsSheet) {
                AutoGenerateBillsScheduleSheet(
                    property = data.activeProperty,
                    occupiedCount = data.occupiedCount,
                    onSaveSchedule = { automatic, scheduleDay ->
                        viewModel.updateAutoBillGenerationSchedule(
                            property = data.activeProperty,
                            automaticEnabled = automatic,
                            scheduleDay = scheduleDay
                        )
                    },
                    onGenerateManuallyNow = {
                        showNewCycleSheet = true
                    },
                    onDismiss = { showAutoGenerateBillsSheet = false }
                )
            }

            if (showDiscomSmsSyncSheet) {
                DiscomSmsSyncSheet(
                    flats = data.flats,
                    activeDiscom = IndiaElectricityCatalog.resolveForProperty(data.activeProperty),
                    notificationListenerEnabled = upiListenerEnabled,
                    lastDetectedDiscomSummary = lastDetectedDiscomSummary,
                    onOpenNotificationAccessSettings = {
                        val opened = UpiPaymentAutoSyncStore.openNotificationListenerSettings(context)
                        if (!opened) {
                            viewModel.emitToast("Open Android Settings → Notification access → Enable Rent Hisab")
                        }
                    },
                    onFetchGoogleMessagesNow = {
                        val found = com.example.notifications.UpiPaymentNotificationListenerService.scanActiveGoogleMessagesNow()
                        if (found > 0) {
                            lastDetectedDiscomSummary = DiscomSmsAutoSyncStore.getLastDetectedSummary(context)
                            viewModel.emitToast("Fetched $found TGSPDCL message(s) from Google Messages")
                        } else {
                            viewModel.emitToast("No new active TGSPDCL notifications in Google Messages right now. Paste any older SMS below.")
                        }
                    },
                    onImportSmsText = { rawText, onResult ->
                        viewModel.importDiscomSmsText(
                            rawMessage = rawText,
                            allFlats = data.allFlats.ifEmpty { data.flats },
                            allProperties = data.properties.ifEmpty { listOf(data.activeProperty) },
                            activeProperty = data.activeProperty,
                            onResult = { ok, msg ->
                                if (ok) {
                                    DiscomSmsAutoSyncStore.recordManualSyncSummary(context, msg)
                                    lastDetectedDiscomSummary = msg
                                }
                                onResult(ok, msg)
                            }
                        )
                    },
                    onToggleElectricityPaid = { flat, paid ->
                        viewModel.updateElectricityBillPaidStatus(flat, paid)
                    },
                    onDismiss = { showDiscomSmsSyncSheet = false }
                )
            }

            if (showCommonCurrentSheet) {
                CommonCurrentBillSheet(
                    property = data.activeProperty,
                    flats = data.flats,
                    onApplyCommonCurrentBill = { amountInput, splitEqually, addToPending, alsoLogExpense ->
                        viewModel.applyCommonCurrentBill(
                            propertyId = data.activeProperty.id,
                            flats = data.flats,
                            amountInput = amountInput,
                            splitEqually = splitEqually,
                            addToPending = addToPending,
                            alsoLogExpense = alsoLogExpense,
                            cycleMonth = data.activeProperty.cycleMonth
                        )
                    },
                    onDismiss = {
                        showCommonCurrentSheet = false
                    },
                    onChangeBoardClick = { showElectricityBoardPicker = true },
                    onApplyWithCommonMeterNo = { amountInput, splitEqually, addToPending, alsoLogExpense, meterNo ->
                        viewModel.applyCommonCurrentBill(
                            propertyId = data.activeProperty.id,
                            flats = data.flats,
                            amountInput = amountInput,
                            splitEqually = splitEqually,
                            addToPending = addToPending,
                            alsoLogExpense = alsoLogExpense,
                            cycleMonth = data.activeProperty.cycleMonth,
                            commonMeterConsumerNo = meterNo
                        )
                    },
                    onApplyWithScope = { amountInput, splitEqually, addToPending, alsoLogExpense, meterNo, targetScope ->
                        viewModel.applyCommonCurrentBill(
                            propertyId = data.activeProperty.id,
                            flats = data.flats,
                            amountInput = amountInput,
                            splitEqually = splitEqually,
                            addToPending = addToPending,
                            alsoLogExpense = alsoLogExpense,
                            cycleMonth = data.activeProperty.cycleMonth,
                            commonMeterConsumerNo = meterNo,
                            targetScope = targetScope
                        )
                    }
                )
            }

            if (showElectricityBoardPicker) {
                ElectricityBoardPickerSheet(
                    selectedDiscom = IndiaElectricityCatalog.resolveForProperty(data.activeProperty),
                    onSelectDiscom = { chosenDiscom ->
                        viewModel.updateElectricityBoard(data.activeProperty.id, chosenDiscom)
                    },
                    onDismiss = { showElectricityBoardPicker = false }
                )
            }

            dispatchReceiptTargetFlat?.let { flat ->
                DispatchReceiptSheet(
                    flat = flat,
                    property = data.activeProperty,
                    onSendPdfViaWhatsApp = { pdfFile ->
                        val launched = RentBillPdfGenerator.sendReceiptPdfViaWhatsApp(
                            context = context,
                            pdfFile = pdfFile,
                            property = data.activeProperty,
                            flat = flat
                        )
                        if (launched) {
                            viewModel.dispatchBill(flat, "WhatsApp PDF")
                        } else {
                            Toast.makeText(
                                context,
                                "Unable to send PDF via WhatsApp on this device",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onOpenPdf = { pdfFile ->
                        val opened = RentBillPdfGenerator.openRentBillPdf(context, pdfFile)
                        if (!opened) {
                            Toast.makeText(
                                context,
                                "No PDF viewer available on this device",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onSharePdf = { pdfFile ->
                        val subject = "Rent Receipt - ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} (${data.activeProperty.cycleMonth})"
                        val shared = RentBillPdfGenerator.shareRentBillPdf(context, pdfFile, subject)
                        if (!shared) {
                            Toast.makeText(
                                context,
                                "Unable to share receipt PDF",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onCollectRent = {
                        receiveTargetFlat = true to flat
                    },
                    onDismiss = { dispatchReceiptTargetFlat = null }
                )
            }

            if (showPropertySheet) {
                PropertySwitcherSheet(
                    properties = data.properties,
                    activeProperty = data.activeProperty,
                    onSelectProperty = viewModel::selectProperty,
                    onCreateProperty = { propName, propSub, propAddr, propBudget, propTarget, propUpi, propUnitType ->
                        viewModel.addProperty(
                            name = propName,
                            subTitle = propSub,
                            address = propAddr,
                            monthlyBudget = propBudget,
                            rentTarget = propTarget,
                            upiId = propUpi,
                            propertyUnitType = propUnitType
                        )
                    },
                    onUpdatePropertyDetails = { propId, propName, propSub, propAddr, propBudget, propTarget, propCap, propUpi, propUnitType ->
                        viewModel.updatePropertyDetails(
                            propertyId = propId,
                            name = propName,
                            subTitle = propSub,
                            address = propAddr,
                            monthlyBudget = propBudget,
                            rentTarget = propTarget,
                            unitAlertThreshold = propCap,
                            upiId = propUpi,
                            propertyUnitType = propUnitType
                        )
                    },
                    onDismiss = { showPropertySheet = false },
                    onDeleteProperty = { prop ->
                        viewModel.deleteProperty(
                            property = prop,
                            remainingProperties = data.properties.filterNot { it.id == prop.id }
                        )
                    }
                )
            }

            if (showNotificationsSheet) {
                NotificationsSheet(
                    flats = data.flats,
                    thresholdUnits = data.activeProperty.unitAlertThreshold,
                    onDismiss = { showNotificationsSheet = false },
                    onActionFlat = { flat ->
                        currentTab = MainTab.TENANTS
                        receiveTargetFlat = true to flat
                    },
                    hasNotificationPermission = hasNotificationPermission,
                    onRequestNotificationPermission = requestNotificationPermission,
                    onRunReminderCheckNow = runReminderCheckNow
                )
            }

            if (showAiAssistantSheet) {
                RentLedgerAiAssistantSheet(
                    data = data,
                    assistantState = aiAssistantState,
                    messages = aiChatMessages,
                    onSendPrompt = { prompt ->
                        aiViewModel.askAssistant(
                            userPrompt = prompt,
                            dashboardData = data,
                            autoApplyActions = autoApplyAiActions,
                            executeAction = viewModel::executeAiLedgerAction
                        )
                    },
                    onClearConversation = {
                        aiViewModel.clearAssistantConversation()
                    },
                    onCopyFeedback = { msg ->
                        viewModel.emitToast(msg)
                    },
                    onDismiss = { showAiAssistantSheet = false },
                    autoApplyActions = autoApplyAiActions,
                    onToggleAutoApply = { enabled ->
                        autoApplyAiActions = enabled
                        viewModel.emitToast(
                            if (enabled) "AI will automatically apply ledger commands"
                            else "AI will ask you to review before applying ledger commands"
                        )
                    },
                    onExecuteAction = { messageId, actionId ->
                        aiViewModel.executePendingAction(
                            messageId = messageId,
                            actionId = actionId,
                            dashboardData = data,
                            executeAction = viewModel::executeAiLedgerAction
                        )
                    },
                    onRetryLastPrompt = {
                        aiViewModel.retryLastPrompt(
                            dashboardData = data,
                            autoApplyActions = autoApplyAiActions,
                            executeAction = viewModel::executeAiLedgerAction
                        )
                    }
                )
            }
            }
        }
    }

    if (showAccountSheet) {
        val currentVaultSummary = (dashboardState as? UiState.Success)?.data?.accountVaultSummary
            ?.copy(monthlyBillsCount = monthlyBills.size)
            ?: com.example.data.model.AccountVaultSummary(monthlyBillsCount = monthlyBills.size)
        AccountSheet(
            userEmail = currentUser.email?.takeIf { it.isNotBlank() } ?: currentUser.phoneNumber,
            userName = currentUser.displayName?.takeIf { it.isNotBlank() } ?: currentUser.phoneNumber,
            userProfile = userProfile,
            authCreationTimestampMillis = currentUser.metadata?.creationTimestamp,
            vaultSummary = currentVaultSummary,
            activeSubscription = activeSubscription,
            onOpenSubscription = {
                showAccountSheet = false
                paymentViewModel.clearStatusBanner()
                showSubscriptionSheet = true
            },
            onOpenWebsitePreview = {
                showAccountSheet = false
                showWebsitePreview = true
            },
            onOpenVideoTour = {
                showAccountSheet = false
                showVideoTour = true
            },
            onResetAllData = {
                RentReminderStore.clearAll(context)
                UpiPaymentAutoSyncStore.clearAll(context)
                DiscomSmsAutoSyncStore.clearAll(context)
                RentDueNotificationHelper.cancelAllNotifications(context)
                RentDueBackgroundService.cancelPeriodicChecks(context)
                AutoCycleBillBackgroundService.syncWorkSchedule(context, false)
                initialOnboardingCompleted = false
                initialOnboardingError = null
                viewModel.resetAllData()
            },
            onSignOut = {
                showAccountSheet = false
                triggerCleanSignOut()
            },
            onDismiss = { showAccountSheet = false }
        )
    }

    if (showSubscriptionSheet) {
        val activeProp = (dashboardState as? UiState.Success)?.data?.activeProperty
        SubscriptionPaymentSheet(
            config = paymentGatewayConfig,
            activeSubscription = activeSubscription,
            paymentHistory = subscriptionPayments,
            isBusy = paymentBusy,
            statusBanner = paymentStatusBanner,
            merchantUpiId = activeProp?.upiId.orEmpty(),
            needsBackendSetup = paymentNeedsBackendSetup,
            activeUpiCheckout = activeUpiCheckout,
            trialExpiredLock = accessStatus.isLockedForPayment,
            onStartCheckout = { tier, autoPay, method, enteredUpi ->
                paymentViewModel.startSubscriptionCheckout(
                    planTier = tier,
                    autoPayEnabled = autoPay,
                    paymentMethod = method,
                    merchantUpiId = enteredUpi.ifBlank { activeProp?.upiId.orEmpty() },
                    merchantName = activeProp?.name.orEmpty()
                )
            },
            onOpenExistingCheckout = { url ->
                val ok = PaymentGatewayClient.launchCheckoutInCustomTab(context, url)
                if (ok) {
                    awaitingCheckoutReturn = true
                } else {
                    viewModel.emitToast("Could not open secure Razorpay checkout link.")
                }
            },
            onOpenUpiApp = { event ->
                val launched = PaymentGatewayClient.launchUpiAppCheckout(
                    context = context,
                    upiId = event.upiId,
                    payeeName = event.payeeName,
                    amountInr = event.amountInr,
                    transactionNote = event.transactionNote,
                    transactionRef = event.transactionRef
                )
                paymentViewModel.onUpiAppLaunchResult(launched, event)
            },
            onShareUpiLink = { event ->
                val shareText = buildString {
                    appendLine("Rent Hisab ${event.planLabel} Payment")
                    appendLine("• Payee: ${event.payeeName}")
                    appendLine("• UPI ID: ${event.upiId}")
                    appendLine("• Amount: ₹${event.amountInr}")
                    appendLine("• Reference: ${event.transactionRef}")
                    append("(Open GPay / PhonePe / Paytm / BHIM → Pay UPI ID → enter the UPI ID & amount above)")
                }
                try {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Rent Hisab UPI Payment - ₹${event.amountInr}")
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share UPI Payment Details"))
                } catch (_: Exception) {
                    viewModel.emitToast("Could not share UPI payment details.")
                }
            },
            onDismissUpiCheckout = { paymentViewModel.clearActiveUpiCheckout() },
            onManageAutoPay = { action, cancelAtCycleEnd ->
                paymentViewModel.manageAutoPay(
                    action = action,
                    cancelAtCycleEnd = cancelAtCycleEnd
                )
            },
            onSaveMerchantUpiId = { newUpi ->
                activeProp?.let { prop ->
                    viewModel.updatePropertyDetails(
                        propertyId = prop.id,
                        name = prop.name,
                        subTitle = prop.subTitle,
                        address = prop.address,
                        monthlyBudget = prop.monthlyBudget,
                        rentTarget = prop.rentTarget,
                        unitAlertThreshold = prop.unitAlertThreshold,
                        upiId = newUpi
                    )
                }
            },
            onSaveGatewayConfig = { mode, autoPayDefault, method, baseUrl, mPlan, qPlan, hPlan, yPlan, mPrice, qPrice, hPrice, yPrice ->
                paymentViewModel.saveGatewayConfig(
                    mode = mode,
                    autoPayDefaultEnabled = autoPayDefault,
                    preferredAutoPayMethod = method,
                    functionsBaseUrl = baseUrl,
                    monthlyPlanId = mPlan,
                    quarterlyPlanId = qPlan,
                    halfYearlyPlanId = hPlan,
                    yearlyPlanId = yPlan,
                    monthlyPriceInr = mPrice,
                    quarterlyPriceInr = qPrice,
                    halfYearlyPriceInr = hPrice,
                    yearlyPriceInr = yPrice
                )
            },
            onDismiss = {
                paymentViewModel.clearStatusBanner()
                paymentViewModel.clearActiveUpiCheckout()
                showSubscriptionSheet = false
            }
        )
    }

    if (showWebsitePreview) {
        WebsiteLandingPreviewDialog(
            onDismiss = { showWebsitePreview = false }
        )
    }

    if (showVideoTour) {
        AppWalkthroughVideoDialog(
            onDismiss = { showVideoTour = false }
        )
    }
}

private fun shareFormattedBill(
    context: Context,
    property: PropertyConfig,
    flat: FlatUnit
) {
    val body = PlatformActions.buildBillMessageText(property, flat)
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Rent Bill - Flat ${flat.flatNumber} (${property.cycleMonth})")
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, "Share Rent Bill"))
    } catch (_: Exception) {
    }
}
