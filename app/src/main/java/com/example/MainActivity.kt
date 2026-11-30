package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.RentLedgerRepository
import com.example.data.model.BillDispatchStatus
import com.example.data.model.CashFlowEntry
import com.example.data.model.ExpenseEntry
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.MaintenanceRequest
import com.example.data.model.PropertyConfig
import com.example.data.model.UiState
import com.example.data.model.UnitCategory
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.notifications.AutoCycleBillBackgroundService
import com.example.notifications.DiscomSmsAutoSyncBus
import com.example.notifications.DiscomSmsAutoSyncStore
import com.example.notifications.DiscomSmsMatcher.toUscSnapshot
import com.example.notifications.PendingAutoUpiPayment
import com.example.notifications.RentDueBackgroundService
import com.example.notifications.RentDueCalculator
import com.example.notifications.RentDueCalculator.toReminderSnapshot
import com.example.notifications.RentDueNotificationHelper
import com.example.notifications.UpiAutoPaymentBus
import com.example.notifications.UpiPaymentAutoSyncStore
import com.example.notifications.UpiPaymentMatcher
import com.example.notifications.UpiPaymentMatcher.toUpiSnapshot
import com.example.data.IndiaElectricityCatalog
import com.example.notifications.RentReminderStore
import com.example.util.TenantDocumentManager
import com.example.ai.RentLedgerAiViewModel
import com.example.ai.configureAppCheck
import com.example.ui.RentLedgerViewModel
import com.example.ui.auth.AuthScreen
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
import com.example.ui.screens.WhatsAppAutomationScreen
import com.example.ui.theme.RentLedgerTheme
import com.example.util.FinancialReportPdfExporter
import com.example.util.PlatformActions
import com.example.util.RentBillPdfGenerator
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val pendingNotificationTab = mutableStateOf<String?>(null)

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
        setContent {
            RentLedgerTheme(darkTheme = false) {
                AppNavigation(initialTabExtra = pendingNotificationTab.value)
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
    initialTabExtra: String? = null
) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ })
    } else {
        key(user.uid) {
            RentLedgerMainApp(
                currentUser = user,
                initialTabExtra = initialTabExtra
            )
        }
    }
}

@Composable
fun RentLedgerMainApp(
    currentUser: FirebaseUser,
    initialTabExtra: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: RentLedgerViewModel = viewModel(
        key = currentUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RentLedgerViewModel(RentLedgerRepository(db), currentUser.uid)
            }
        }
    )

    val aiViewModel: RentLedgerAiViewModel = viewModel(key = "ai_${currentUser.uid}")

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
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
    val whatsAppConfig by viewModel.whatsAppAutomationConfig.collectAsStateWithLifecycle()
    val monthlyBills by viewModel.monthlyBills.collectAsStateWithLifecycle()
    val whatsAppMessages by viewModel.whatsAppMessages.collectAsStateWithLifecycle()
    val whatsAppActionBusy by viewModel.whatsAppActionBusy.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable {
        mutableStateOf(
            if (initialTabExtra == RentDueNotificationHelper.TAB_BILLS) MainTab.BILLS
            else MainTab.DASHBOARD
        )
    }
    var showWhatsAppAutomation by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(initialTabExtra) {
        when (initialTabExtra) {
            RentDueNotificationHelper.TAB_BILLS -> {
                showWhatsAppAutomation = false
                currentTab = MainTab.BILLS
            }
            RentDueNotificationHelper.TAB_DASHBOARD -> {
                showWhatsAppAutomation = false
                currentTab = MainTab.DASHBOARD
            }
        }
    }
    var expensesSubMode by rememberSaveable { mutableStateOf(ExpensesSubMode.EXPENSES) }
    val snackbarHostState = remember { SnackbarHostState() }

    var hasNotificationPermission by remember {
        mutableStateOf(true)
    }
    var upiListenerEnabled by remember {
        mutableStateOf(false)
    }
    var upiAutoSyncEnabled by remember {
        mutableStateOf(true)
    }
    var lastDetectedUpiSummary by remember {
        mutableStateOf("")
    }
    var lastDetectedDiscomSummary by remember {
        mutableStateOf("")
    }
    var resumeTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val initialState = withContext(Dispatchers.IO) {
            listOf(
                RentDueNotificationHelper.hasNotificationPermission(context),
                UpiPaymentAutoSyncStore.isNotificationListenerEnabled(context),
                UpiPaymentAutoSyncStore.isAutoSyncEnabled(context),
                UpiPaymentAutoSyncStore.getLastDetectedSummary(context),
                DiscomSmsAutoSyncStore.getLastDetectedSummary(context)
            )
        }
        hasNotificationPermission = initialState[0] as Boolean
        upiListenerEnabled = initialState[1] as Boolean
        upiAutoSyncEnabled = initialState[2] as Boolean
        lastDetectedUpiSummary = initialState[3] as String
        lastDetectedDiscomSummary = initialState[4] as String
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    val refreshed = withContext(Dispatchers.IO) {
                        listOf(
                            RentDueNotificationHelper.hasNotificationPermission(context),
                            UpiPaymentAutoSyncStore.isNotificationListenerEnabled(context),
                            UpiPaymentAutoSyncStore.getLastDetectedSummary(context),
                            DiscomSmsAutoSyncStore.getLastDetectedSummary(context)
                        )
                    }
                    hasNotificationPermission = refreshed[0] as Boolean
                    upiListenerEnabled = refreshed[1] as Boolean
                    lastDetectedUpiSummary = refreshed[2] as String
                    lastDetectedDiscomSummary = refreshed[3] as String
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

    LaunchedEffect(currentUser.uid) {
        viewModel.syncUserLoginProfile(
            email = currentUser.email,
            displayName = currentUser.displayName,
            photoUrl = currentUser.photoUrl?.toString(),
            authCreationTimestampMillis = currentUser.metadata?.creationTimestamp
        )
        withContext(Dispatchers.IO) {
            RentDueNotificationHelper.createNotificationChannel(context)
            RentDueBackgroundService.schedulePeriodicChecks(context)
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
    var editingMaintenanceTarget by remember { mutableStateOf<Pair<Boolean, MaintenanceRequest?>?>(null) }
    var resolveMaintenanceTarget by remember { mutableStateOf<MaintenanceRequest?>(null) }
    var showAiAssistantSheet by remember { mutableStateOf(false) }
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
                ownerName = currentUser.displayName,
                ownerEmail = currentUser.email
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
        viewModel.toastEvents.collect { msg ->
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
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "Syncing property ledger...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        is UiState.Error -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                onClick = { showAccountSheet = true },
                                modifier = Modifier.testTag("error_account_options_button")
                            ) {
                                Text("Account Options")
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

            LaunchedEffect(data.properties) {
                val anyAutomatic = data.properties.any { it.autoDispatchEnabled }
                withContext(Dispatchers.IO) {
                    AutoCycleBillBackgroundService.syncWorkSchedule(context, anyAutomatic)
                }
            }

            LaunchedEffect(data.allFlats, data.properties, data.activeProperty, resumeTick) {
                val propsById = data.properties.associateBy { it.id }
                val (pendingUpi, pendingDiscom) = withContext(Dispatchers.IO) {
                    val snapshots = data.allFlats.mapNotNull { flat ->
                        val prop = propsById[flat.propertyId] ?: data.activeProperty
                        flat.toReminderSnapshot(prop.name, prop.upiId)
                    }
                    RentReminderStore.saveSnapshots(context, snapshots)

                    val upiSnapshots = data.allFlats.mapNotNull { flat ->
                        val prop = propsById[flat.propertyId] ?: data.activeProperty
                        flat.toUpiSnapshot(prop.name, prop.cycleMonth)
                    }
                    UpiPaymentAutoSyncStore.saveTenantSnapshots(context, upiSnapshots)

                    val uscSnapshots = data.allFlats.mapNotNull { flat ->
                        val prop = propsById[flat.propertyId] ?: data.activeProperty
                        val discom = IndiaElectricityCatalog.resolveForProperty(prop)
                        flat.toUscSnapshot(prop.name, discom.shortName, prop.cycleMonth)
                    }
                    DiscomSmsAutoSyncStore.saveActivePropertyContext(
                        context = context,
                        propertyId = data.activeProperty.id,
                        propertyName = data.activeProperty.name
                    )
                    DiscomSmsAutoSyncStore.saveUscSnapshots(context, uscSnapshots)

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
                                lastDetectedUpiSummary = UpiPaymentAutoSyncStore.getLastDetectedSummary(context)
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
                                lastDetectedUpiSummary = UpiPaymentAutoSyncStore.getLastDetectedSummary(context)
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
                        it.toReminderSnapshot(data.activeProperty.name, data.activeProperty.upiId)
                    }
                    RentReminderStore.saveSnapshots(context, snapshots)
                    val matches = RentDueCalculator.evaluateDueReminders(snapshots)
                    RentDueBackgroundService.runImmediateCheck(context, forceNotify = true)
                    if (matches.isEmpty()) {
                        viewModel.emitToast("Check complete: no tenants due in 3 days")
                    } else {
                        viewModel.emitToast("Triggered ${matches.size} local notification(s) for 3-day rent due")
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

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 600.dp

                Row(modifier = Modifier.fillMaxSize()) {
                    if (useNavRail) {
                        RentLedgerNavRail(
                            currentTab = currentTab,
                            onTabSelected = {
                                whatsAppSettingsFlatId = null
                                showWhatsAppAutomation = false
                                currentTab = it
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
                                onPropertyClick = { showPropertySheet = true },
                                onNotificationsClick = { showNotificationsSheet = true },
                                onProfileClick = { showAccountSheet = true },
                                onOpenWhatsAppAutomation = {
                                    whatsAppSettingsFlatId = null
                                    showWhatsAppAutomation = true
                                }
                            )
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                RentLedgerBottomBar(
                                    currentTab = currentTab,
                                    onTabSelected = {
                                        whatsAppSettingsFlatId = null
                                        showWhatsAppAutomation = false
                                        currentTab = it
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
                            } else if (showWhatsAppAutomation) {
                                WhatsAppAutomationScreen(
                                    data = data,
                                    config = whatsAppConfig,
                                    monthlyBills = monthlyBills,
                                    messages = whatsAppMessages,
                                    isBusy = whatsAppActionBusy,
                                    onNavigateBack = { showWhatsAppAutomation = false },
                                    onSaveConfig = viewModel::saveWhatsAppAutomationConfig,
                                    onGenerateMonthlyBills = viewModel::generateMonthlyBillsForAutomation,
                                    onSendAllEligibleBills = viewModel::sendBulkEligibleWhatsAppBills,
                                    onSendIndividualBill = viewModel::sendIndividualWhatsAppBill,
                                    onSendPaymentReminder = viewModel::sendWhatsAppPaymentReminder,
                                    onResendFailedMessage = viewModel::resendFailedWhatsAppMessage,
                                    onDownloadPdfBill = { flat, prop, month ->
                                        val pdf = RentBillPdfGenerator.getOrGenerateBillPdf(
                                            context = context,
                                            property = prop,
                                            flat = flat,
                                            billingMonth = month
                                        )
                                        if (pdf != null) {
                                            if (!RentBillPdfGenerator.openRentBillPdf(context, pdf)) {
                                                viewModel.emitToast("Saved PDF: ${pdf.name}")
                                            }
                                        } else {
                                            viewModel.emitToast("Could not generate rental bill PDF")
                                        }
                                    },
                                    onEditTenantWhatsAppSettings = { flat ->
                                        whatsAppSettingsFlatId = flat.id
                                    }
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
                                            ownerName = currentUser.displayName,
                                            ownerEmail = currentUser.email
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
                                            ownerName = currentUser.displayName,
                                            ownerEmail = currentUser.email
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
                                    discomListenerEnabled = upiListenerEnabled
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
                                            PlatformActions.launchSmsDispatch(context, data.activeProperty, flat)
                                        } else {
                                            PlatformActions.launchWhatsAppDispatch(context, data.activeProperty, flat)
                                        }
                                        viewModel.dispatchBill(flat, channel)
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
                                    onOpenWhatsAppAutomation = { showWhatsAppAutomation = true },
                                    onOpenAutoGenerateSheet = { showAutoGenerateBillsSheet = true },
                                    onOpenDiscomSmsSync = { showDiscomSmsSyncSheet = true },
                                    discomListenerEnabled = upiListenerEnabled
                                )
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
                AddFlatTenantSheet(
                    prefillFlat = prefillFlat,
                    defaultCategory = prefillFlat?.unitCategoryEnum ?: tenantCategoryTab,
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
                    ownerName = currentUser.displayName.orEmpty(),
                    pickedAadhaarDocName = pickedAadhaarDocName,
                    onPickAadhaarPhoto = { unitNo, tenantNm ->
                        pendingAadhaarContext = unitNo to tenantNm
                        aadhaarPhotoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onOpenAgreementPdf = { file ->
                        if (!TenantDocumentManager.openAgreementPdf(context, file)) {
                            viewModel.emitToast("No PDF viewer available to open ${file.name}")
                        }
                    },
                    onShareAgreementPdf = { file, tName, uLbl ->
                        if (!TenantDocumentManager.shareAgreementPdf(context, file, tName, uLbl)) {
                            viewModel.emitToast("No app available to share ${file.name}")
                        }
                    },
                    onSaveFlatWithKyc = { form ->
                        if (form.existingId != null) {
                            RentReminderStore.clearNotifiedCycleForFlat(context, form.existingId)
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
                            prevMeterReading = form.prevMeter,
                            currMeterReading = form.currMeter,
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
                    ownerName = currentUser.displayName.orEmpty(),
                    onOpenAgreementPdf = { file ->
                        if (!TenantDocumentManager.openAgreementPdf(context, file)) {
                            viewModel.emitToast("No PDF viewer available to open ${file.name}")
                        }
                    },
                    onShareAgreementPdf = { file, tName, uLbl ->
                        if (!TenantDocumentManager.shareAgreementPdf(context, file, tName, uLbl)) {
                            viewModel.emitToast("No app available to share ${file.name}")
                        }
                    },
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
                            viewModel.emitToast("Open Android Settings → Notification access → Enable RentLedger")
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
                    onResendWhatsApp = {
                        PlatformActions.launchWhatsAppDispatch(context, data.activeProperty, flat)
                        viewModel.dispatchBill(flat, "WhatsApp")
                    },
                    onResendSms = {
                        PlatformActions.launchSmsDispatch(context, data.activeProperty, flat)
                        viewModel.dispatchBill(flat, "SMS")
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
                    onCreateProperty = viewModel::addProperty,
                    onUpdatePropertyDetails = viewModel::updatePropertyDetails,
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
                    onRunReminderCheckNow = runReminderCheckNow,
                    upiListenerEnabled = upiListenerEnabled,
                    upiAutoSyncEnabled = upiAutoSyncEnabled,
                    lastDetectedUpiSummary = lastDetectedUpiSummary,
                    onOpenNotificationAccessSettings = {
                        val opened = UpiPaymentAutoSyncStore.openNotificationListenerSettings(context)
                        if (!opened) {
                            viewModel.emitToast("Open Android Settings → Notification access → Enable RentLedger")
                        }
                    },
                    onToggleUpiAutoSync = { enabled ->
                        upiAutoSyncEnabled = enabled
                        UpiPaymentAutoSyncStore.setAutoSyncEnabled(context, enabled)
                        viewModel.emitToast(
                            if (enabled) "UPI automatic Dashboard sync enabled"
                            else "UPI automatic Dashboard sync paused"
                        )
                    },
                    onVerifyIncomingUpiPayment = { flat, amountInr ->
                        val effectiveSender = flat.paymentSenderName
                            .split(',', ';', '|')
                            .firstOrNull { it.isNotBlank() }
                            ?.trim()
                            .orEmpty()
                            .ifBlank { flat.tenantName }
                        val sampleTitle = effectiveSender
                        val sampleBody = "Paid you ₹$amountInr via Google Pay"
                        val parsed = UpiPaymentMatcher.parseNotification(
                            packageName = "com.google.android.apps.nbu.paisa.user",
                            title = sampleTitle,
                            text = sampleBody
                        )
                        val snaps = data.flats.mapNotNull {
                            it.toUpiSnapshot(data.activeProperty.name, data.activeProperty.cycleMonth)
                        }
                        val matched = parsed?.let { UpiPaymentMatcher.matchTenant(it, snaps) }
                        if (matched != null) {
                            val nowMs = System.currentTimeMillis()
                            val payment = PendingAutoUpiPayment(
                                eventId = "upi_verify_${matched.snapshot.flatId}_$nowMs",
                                flatId = matched.snapshot.flatId,
                                propertyId = matched.snapshot.propertyId,
                                flatNumber = matched.snapshot.flatNumber,
                                unitPrefix = matched.snapshot.unitPrefix,
                                tenantName = matched.snapshot.tenantName,
                                matchedUpiId = matched.parsed.senderUpiId.ifBlank { matched.snapshot.tenantUpiId },
                                amountInr = matched.parsed.amountInr,
                                sourceAppLabel = matched.parsed.sourceAppLabel,
                                matchReason = matched.matchReason,
                                detectedAtMillis = nowMs,
                                matchedSenderName = matched.matchedSenderName.ifBlank { effectiveSender }
                            )
                            val enqueued = UpiPaymentAutoSyncStore.enqueueDetectedPayment(
                                context = context,
                                payment = payment,
                                dedupKey = "verify_${payment.eventId}"
                            )
                            if (enqueued) {
                                RentDueNotificationHelper.postUpiPaymentReceivedNotification(context, payment)
                                lastDetectedUpiSummary = UpiPaymentAutoSyncStore.getLastDetectedSummary(context)
                                showNotificationsSheet = false
                                currentTab = MainTab.DASHBOARD
                            }
                        } else {
                            viewModel.emitToast("Could not match notification sender \"$effectiveSender\" to ${flat.tenantName}")
                        }
                    }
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

    if (showAccountSheet) {
        val currentVaultSummary = (dashboardState as? UiState.Success)?.data?.accountVaultSummary
            ?.copy(monthlyBillsCount = monthlyBills.size)
            ?: com.example.data.model.AccountVaultSummary(monthlyBillsCount = monthlyBills.size)
        AccountSheet(
            userEmail = currentUser.email,
            userName = currentUser.displayName,
            userProfile = userProfile,
            authCreationTimestampMillis = currentUser.metadata?.creationTimestamp,
            vaultSummary = currentVaultSummary,
            onResetAllData = {
                RentReminderStore.clearAll(context)
                UpiPaymentAutoSyncStore.clearAll(context)
                DiscomSmsAutoSyncStore.clearAll(context)
                viewModel.resetAllData()
            },
            onSignOut = {
                RentReminderStore.clearAll(context)
                UpiPaymentAutoSyncStore.clearAll(context)
                DiscomSmsAutoSyncStore.clearAll(context)
                signOutUser(credentialManager, scope)
            },
            onDismiss = { showAccountSheet = false }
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
