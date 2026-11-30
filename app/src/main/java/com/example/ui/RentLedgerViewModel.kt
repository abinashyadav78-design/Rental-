package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiLedgerAction
import com.example.ai.AiLedgerActionParser
import com.example.ai.AiLedgerActionType
import com.example.data.ElectricityDiscom
import com.example.data.IndiaElectricityCatalog
import com.example.data.RentLedgerRepository
import com.example.data.WhatsAppFunctionsClient
import com.example.data.formatFirestoreErrorMessage
import com.example.data.model.AccountVaultSummary
import com.example.data.model.BillDispatchStatus
import com.example.data.model.CashFlowEntry
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.MaintenanceCategory
import com.example.data.model.MaintenancePriority
import com.example.data.model.MaintenanceRequest
import com.example.data.model.MaintenanceStatus
import com.example.data.model.MonthlyBillRecord
import com.example.data.model.PastTenantRecord
import com.example.data.model.PropertyConfig
import com.example.data.model.UiState
import com.example.data.model.UnitCategory
import com.example.data.model.UserAccountProfile
import com.example.data.model.WhatsAppAutomationConfig
import com.example.data.model.WhatsAppMessageLog
import com.example.data.model.formatOrdinalDay
import com.example.notifications.AutoCycleBillScheduler
import com.example.notifications.DiscomMessageType
import com.example.notifications.DiscomSmsMatcher
import com.example.notifications.DiscomSmsMatcher.toUscSnapshot
import com.example.notifications.PendingDiscomSmsEvent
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TenantFilterTab(val label: String) {
    ALL("All"),
    ADVANCE("Advance"),
    PENDING("Pending"),
    VACANT("Vacant")
}

enum class ExpenseFilterTab(val label: String) {
    ALL("All"),
    UTILITIES("Utilities"),
    MAINTENANCE("Maintenance"),
    STAFF("Staff"),
    MISCELLANEOUS("Misc")
}

enum class ExpenseSortOrder(val label: String) {
    DATE_NEWEST("Date (Newest)"),
    AMOUNT_HIGH("Amount (High-Low)"),
    AMOUNT_LOW("Amount (Low-High)")
}

enum class DispatchQueueFilter(val label: String) {
    ALL("All"),
    PENDING_SEND("Pending Send"),
    UNOPENED("Unopened"),
    DELIVERED("Delivered"),
    PAID("Paid")
}

enum class MaintenanceStatusFilter(val label: String) {
    ACTIVE("Open & Active"),
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved"),
    ALL("All")
}

data class RentLedgerDashboardData(
    val properties: List<PropertyConfig>,
    val activeProperty: PropertyConfig,
    val flats: List<FlatUnit>,
    val expenses: List<ExpenseEntry>,
    val cashFlows: List<CashFlowEntry>,
    val pastTenants: List<PastTenantRecord>,
    val availableCycleMonths: List<String>,
    val showAllCycles: Boolean,
    val occupiedCount: Int,
    val vacantCount: Int,
    val totalCollected: Long,
    val paidFlatsCount: Int,
    val totalExpenses: Long,
    val expenseCount: Int,
    val verifiedExpenseCount: Int,
    val netBalance: Long,
    val netMarginPercent: Int,
    val budgetStatusLabel: String,
    val pendingRentTotal: Long,
    val pendingFlatsCount: Int,
    val rentTargetPercent: Int,
    val utilitiesTotal: Long,
    val maintenanceTotal: Long,
    val staffTotal: Long,
    val miscTotal: Long,
    val readyToSendCount: Int,
    val sentAndPaidCount: Int,
    val failedCount: Int,
    val allPropertyExpenses: List<ExpenseEntry> = emptyList(),
    val allPropertyCashFlows: List<CashFlowEntry> = emptyList(),
    val maintenanceRequests: List<MaintenanceRequest> = emptyList(),
    val openMaintenanceCount: Int = 0,
    val inProgressMaintenanceCount: Int = 0,
    val resolvedMaintenanceCount: Int = 0,
    val residentialCount: Int = 0,
    val residentialOccupiedCount: Int = 0,
    val residentialCollected: Long = 0L,
    val residentialPending: Long = 0L,
    val residentialPaidCount: Int = 0,
    val commercialCount: Int = 0,
    val commercialOccupiedCount: Int = 0,
    val commercialCollected: Long = 0L,
    val commercialPending: Long = 0L,
    val commercialPaidCount: Int = 0,
    val residentialExpectedAmount: Long = flats
        .filter { it.flatStatusEnum != FlatStatus.VACANT && it.unitCategoryEnum == UnitCategory.RESIDENTIAL }
        .sumOf { RentLedgerViewModel.computeUnitExpectedTotal(it) },
    val commercialExpectedAmount: Long = flats
        .filter { it.flatStatusEnum != FlatStatus.VACANT && it.unitCategoryEnum == UnitCategory.COMMERCIAL }
        .sumOf { RentLedgerViewModel.computeUnitExpectedTotal(it) },
    val totalMonthlyRent: Long = flats
        .filter { it.flatStatusEnum != FlatStatus.VACANT }
        .sumOf { it.monthlyRent.coerceAtLeast(0L) },
    val totalExpectedAmount: Long = residentialExpectedAmount + commercialExpectedAmount,
    val effectiveRentTarget: Long = if (totalExpectedAmount > 0L) {
        totalExpectedAmount
    } else {
        activeProperty.rentTarget.coerceAtLeast(0L)
    },
    val allFlats: List<FlatUnit> = flats,
    val accountVaultSummary: AccountVaultSummary = AccountVaultSummary()
)

data class DashboardTotalsSummary(
    val residentialCount: Int = 0,
    val residentialOccupiedCount: Int = 0,
    val residentialMonthlyRent: Long = 0L,
    val residentialExpectedAmount: Long = 0L,
    val residentialCollected: Long = 0L,
    val residentialPending: Long = 0L,
    val residentialPaidCount: Int = 0,
    val commercialCount: Int = 0,
    val commercialOccupiedCount: Int = 0,
    val commercialMonthlyRent: Long = 0L,
    val commercialExpectedAmount: Long = 0L,
    val commercialCollected: Long = 0L,
    val commercialPending: Long = 0L,
    val commercialPaidCount: Int = 0,
    val totalMonthlyRent: Long = 0L,
    val totalExpectedAmount: Long = 0L,
    val totalCollected: Long = 0L,
    val pendingRentTotal: Long = 0L,
    val paidFlatsCount: Int = 0,
    val pendingFlatsCount: Int = 0,
    val effectiveRentTarget: Long = 0L,
    val rentTargetPercent: Int = 0
)

private data class ObservedStreams(
    val properties: List<PropertyConfig>,
    val flats: List<FlatUnit>,
    val expenses: List<ExpenseEntry>,
    val cashFlows: List<CashFlowEntry>,
    val pastTenants: List<PastTenantRecord>,
    val maintenanceRequests: List<MaintenanceRequest>
)

class RentLedgerViewModel(
    private val repository: RentLedgerRepository,
    private val currentUserId: String,
    private val whatsAppFunctionsClient: WhatsAppFunctionsClient = WhatsAppFunctionsClient()
) : ViewModel() {

    private val _selectedPropertyId = MutableStateFlow<String?>(null)
    private val _showAllCycles = MutableStateFlow(false)
    private val _retryTrigger = MutableStateFlow(0)
    private val _whatsAppActionBusy = MutableStateFlow(false)
    val whatsAppActionBusy: StateFlow<Boolean> = _whatsAppActionBusy.asStateFlow()

    private val _tenantSearchQuery = MutableStateFlow("")
    val tenantSearchQuery: StateFlow<String> = _tenantSearchQuery.asStateFlow()

    private val _tenantFilterTab = MutableStateFlow(TenantFilterTab.ALL)
    val tenantFilterTab: StateFlow<TenantFilterTab> = _tenantFilterTab.asStateFlow()

    private val _tenantCategoryTab = MutableStateFlow(UnitCategory.RESIDENTIAL)
    val tenantCategoryTab: StateFlow<UnitCategory> = _tenantCategoryTab.asStateFlow()

    private val _expenseFilterTab = MutableStateFlow(ExpenseFilterTab.ALL)
    val expenseFilterTab: StateFlow<ExpenseFilterTab> = _expenseFilterTab.asStateFlow()

    private val _expenseSortOrder = MutableStateFlow(ExpenseSortOrder.DATE_NEWEST)
    val expenseSortOrder: StateFlow<ExpenseSortOrder> = _expenseSortOrder.asStateFlow()

    private val _dispatchQueueFilter = MutableStateFlow(DispatchQueueFilter.ALL)
    val dispatchQueueFilter: StateFlow<DispatchQueueFilter> = _dispatchQueueFilter.asStateFlow()

    private val _maintenanceStatusFilter = MutableStateFlow(MaintenanceStatusFilter.ACTIVE)
    val maintenanceStatusFilter: StateFlow<MaintenanceStatusFilter> = _maintenanceStatusFilter.asStateFlow()

    private val _maintenanceCategoryFilter = MutableStateFlow<MaintenanceCategory?>(null)
    val maintenanceCategoryFilter: StateFlow<MaintenanceCategory?> = _maintenanceCategoryFilter.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    val whatsAppAutomationConfig: StateFlow<WhatsAppAutomationConfig> =
        repository.observeWhatsAppAutomationConfig(currentUserId)
            .catch { emit(WhatsAppAutomationConfig(userId = currentUserId)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = WhatsAppAutomationConfig(userId = currentUserId)
            )

    val monthlyBills: StateFlow<List<MonthlyBillRecord>> =
        repository.observeMonthlyBills(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val whatsAppMessages: StateFlow<List<WhatsAppMessageLog>> =
        repository.observeWhatsAppMessages(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )

    val userProfile: StateFlow<UserAccountProfile?> =
        repository.observeUserProfile(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing user account profile", firestoreError ?: error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = null
            )

    private var loginProfileSynced = false

    fun syncUserLoginProfile(
        email: String?,
        displayName: String?,
        photoUrl: String?,
        authCreationTimestampMillis: Long?
    ) {
        if (loginProfileSynced) return
        loginProfileSynced = true
        viewModelScope.launch {
            repository.syncUserProfileOnLogin(
                userId = currentUserId,
                email = email,
                displayName = displayName,
                photoUrl = photoUrl,
                authCreationTimestampMillis = authCreationTimestampMillis
            ).onFailure { err ->
                loginProfileSynced = false
                Log.w(TAG, "Failed to sync Day-1 user login profile", err)
            }
        }
    }

    init {
        viewModelScope.launch {
            repository.ensureCleanInitialSetup(currentUserId)
                .onFailure { err ->
                    Log.w(TAG, "Initial clean setup failed or skipped", err)
                }
        }
    }

    private fun createObservedStreams() = combine(
        combine(
            repository.observeProperties(currentUserId),
            repository.observeFlats(currentUserId),
            repository.observeExpenses(currentUserId),
            repository.observeCashFlows(currentUserId),
            repository.observePastTenants(currentUserId)
        ) { properties, flats, expenses, cashFlows, pastTenants ->
            ObservedStreams(
                properties = properties,
                flats = flats,
                expenses = expenses,
                cashFlows = cashFlows,
                pastTenants = pastTenants,
                maintenanceRequests = emptyList()
            )
        },
        repository.observeMaintenanceRequests(currentUserId)
    ) { core, maintenanceRequests ->
        core.copy(maintenanceRequests = maintenanceRequests)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val dashboardState: StateFlow<UiState<RentLedgerDashboardData>> = _retryTrigger.flatMapLatest {
        combine(
            createObservedStreams(),
            _selectedPropertyId,
            _showAllCycles
        ) { streams, selectedPropId, showAllCycles ->
        val properties = streams.properties
        val activeProp = properties.firstOrNull { it.id == selectedPropId }
            ?: properties.firstOrNull()
            ?: PropertyConfig(id = "prop_default", userId = currentUserId)

        val propFlats = streams.flats
            .filter { it.propertyId == activeProp.id || properties.isEmpty() }
            .sortedWith(compareBy<FlatUnit> { it.flatStatusEnum == FlatStatus.VACANT }.thenBy { it.flatNumber })

        val allPropExpenses = streams.expenses
            .filter { it.propertyId == activeProp.id || properties.isEmpty() }
        val allPropCashFlows = streams.cashFlows
            .filter { it.propertyId == activeProp.id || properties.isEmpty() }

        val cycleSet = linkedSetOf(activeProp.cycleMonth)
        allPropExpenses.forEach { cycleSet.add(it.cycleMonth.ifBlank { activeProp.cycleMonth }) }
        allPropCashFlows.forEach { cycleSet.add(it.cycleMonth.ifBlank { activeProp.cycleMonth }) }
        val availableCycleMonths = cycleSet.filter { it.isNotBlank() }

        val propExpenses = allPropExpenses
            .filter { showAllCycles || it.cycleMonth.ifBlank { activeProp.cycleMonth } == activeProp.cycleMonth }
            .sortedByDescending { it.sortOrderMillis }

        val propCashFlows = allPropCashFlows
            .filter { showAllCycles || it.cycleMonth.ifBlank { activeProp.cycleMonth } == activeProp.cycleMonth }
            .sortedByDescending { it.sortOrderMillis }

        val propPastTenants = streams.pastTenants
            .filter { it.propertyId == activeProp.id || properties.isEmpty() }
            .sortedByDescending { it.sortOrderMillis }

        val propMaintenance = streams.maintenanceRequests
            .filter { it.propertyId == activeProp.id || properties.isEmpty() }
            .sortedWith(
                compareBy<MaintenanceRequest> { it.isResolved }
                    .thenByDescending { it.sortOrderMillis }
            )

        val occupiedFlats = propFlats.filter { it.flatStatusEnum != FlatStatus.VACANT }
        val vacantFlats = propFlats.filter { it.flatStatusEnum == FlatStatus.VACANT }

        val inflowCashFlows = propCashFlows.filter { it.inflow && it.amount > 0L }
        val totals = computeDashboardTotals(
            flats = propFlats,
            inflowCashFlows = inflowCashFlows,
            propertyRentTarget = activeProp.rentTarget
        )

        val totalCollected = totals.totalCollected
        val paidFlatsCount = totals.paidFlatsCount
        val totalExpenses = propExpenses.sumOf { it.amount }
        val netBalance = totalCollected - totalExpenses
        val netMarginPercent = if (totalCollected > 0L) {
            ((netBalance * 100L) / totalCollected).toInt()
        } else 0
        val pendingRentTotal = totals.pendingRentTotal
        val pendingFlatsCount = totals.pendingFlatsCount
        val rentTargetPercent = totals.rentTargetPercent

        val budgetStatusLabel = when {
            totalExpenses == 0L -> "No Spend Yet"
            activeProp.monthlyBudget <= 0L -> "No Cap Set"
            else -> {
                val utilizedPct = ((totalExpenses * 100L) / activeProp.monthlyBudget).toInt()
                when {
                    utilizedPct > 100 -> "${utilizedPct - 100}% Over Budget"
                    utilizedPct >= 85 -> "$utilizedPct% Near Cap"
                    else -> "$utilizedPct% of Budget"
                }
            }
        }

        val utilitiesTotal = propExpenses.filter { it.categoryEnum == ExpenseCategory.UTILITIES }.sumOf { it.amount }
        val maintenanceTotal = propExpenses.filter { it.categoryEnum == ExpenseCategory.MAINTENANCE }.sumOf { it.amount }
        val staffTotal = propExpenses.filter { it.categoryEnum == ExpenseCategory.STAFF }.sumOf { it.amount }
        val miscTotal = propExpenses.filter { it.categoryEnum == ExpenseCategory.MISCELLANEOUS }.sumOf { it.amount }

        val readyToSendCount = occupiedFlats.count {
            it.dispatchStatusEnum == BillDispatchStatus.PENDING_SEND ||
                it.dispatchStatusEnum == BillDispatchStatus.UNOPENED
        }
        val sentAndPaidCount = occupiedFlats.count {
            it.dispatchStatusEnum == BillDispatchStatus.DELIVERED ||
                it.dispatchStatusEnum == BillDispatchStatus.PAID
        }

        UiState.Success(
            RentLedgerDashboardData(
                properties = properties,
                activeProperty = activeProp,
                flats = propFlats,
                expenses = propExpenses,
                cashFlows = propCashFlows,
                pastTenants = propPastTenants,
                availableCycleMonths = availableCycleMonths,
                showAllCycles = showAllCycles,
                occupiedCount = occupiedFlats.size,
                vacantCount = vacantFlats.size,
                totalCollected = totalCollected,
                paidFlatsCount = paidFlatsCount,
                totalExpenses = totalExpenses,
                expenseCount = propExpenses.size,
                verifiedExpenseCount = propExpenses.count { it.receiptVerified },
                netBalance = netBalance,
                netMarginPercent = netMarginPercent,
                budgetStatusLabel = budgetStatusLabel,
                pendingRentTotal = pendingRentTotal,
                pendingFlatsCount = pendingFlatsCount,
                rentTargetPercent = rentTargetPercent,
                utilitiesTotal = utilitiesTotal,
                maintenanceTotal = maintenanceTotal,
                staffTotal = staffTotal,
                miscTotal = miscTotal,
                readyToSendCount = readyToSendCount,
                sentAndPaidCount = sentAndPaidCount,
                failedCount = 0,
                allPropertyExpenses = allPropExpenses,
                allPropertyCashFlows = allPropCashFlows,
                maintenanceRequests = propMaintenance,
                openMaintenanceCount = propMaintenance.count { it.statusEnum == MaintenanceStatus.OPEN },
                inProgressMaintenanceCount = propMaintenance.count { it.statusEnum == MaintenanceStatus.IN_PROGRESS },
                resolvedMaintenanceCount = propMaintenance.count { it.statusEnum == MaintenanceStatus.RESOLVED },
                residentialCount = totals.residentialCount,
                residentialOccupiedCount = totals.residentialOccupiedCount,
                residentialCollected = totals.residentialCollected,
                residentialPending = totals.residentialPending,
                residentialPaidCount = totals.residentialPaidCount,
                commercialCount = totals.commercialCount,
                commercialOccupiedCount = totals.commercialOccupiedCount,
                commercialCollected = totals.commercialCollected,
                commercialPending = totals.commercialPending,
                commercialPaidCount = totals.commercialPaidCount,
                residentialExpectedAmount = totals.residentialExpectedAmount,
                commercialExpectedAmount = totals.commercialExpectedAmount,
                totalMonthlyRent = totals.totalMonthlyRent,
                totalExpectedAmount = totals.totalExpectedAmount,
                effectiveRentTarget = totals.effectiveRentTarget,
                allFlats = streams.flats,
                accountVaultSummary = AccountVaultSummary(
                    propertiesCount = streams.properties.size,
                    unitsCount = streams.flats.size,
                    cashFlowsCount = streams.cashFlows.size,
                    expensesCount = streams.expenses.size,
                    pastTenantsCount = streams.pastTenants.size,
                    maintenanceRequestsCount = streams.maintenanceRequests.size
                )
            )
        ) as UiState<RentLedgerDashboardData>
        }.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing RentLedger streams", rootError)
            emit(UiState.Error(formatFirestoreErrorMessage(rootError, "Failed to sync property data")))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    fun retrySync() {
        _retryTrigger.value += 1
    }

    fun selectProperty(propertyId: String) {
        _selectedPropertyId.value = propertyId
        _showAllCycles.value = false
    }

    fun setTenantSearchQuery(query: String) {
        _tenantSearchQuery.value = query
    }

    fun setTenantFilterTab(tab: TenantFilterTab) {
        _tenantFilterTab.value = tab
    }

    fun setTenantCategoryTab(category: UnitCategory) {
        _tenantCategoryTab.value = category
    }

    fun setExpenseFilterTab(tab: ExpenseFilterTab) {
        _expenseFilterTab.value = tab
    }

    fun cycleExpenseSortOrder() {
        val values = ExpenseSortOrder.entries
        val next = (values.indexOf(_expenseSortOrder.value) + 1) % values.size
        _expenseSortOrder.value = values[next]
    }

    fun setDispatchQueueFilter(filter: DispatchQueueFilter) {
        _dispatchQueueFilter.value = filter
    }

    fun cycleDispatchQueueFilter() {
        val values = DispatchQueueFilter.entries
        val next = (values.indexOf(_dispatchQueueFilter.value) + 1) % values.size
        _dispatchQueueFilter.value = values[next]
    }

    fun setMaintenanceStatusFilter(filter: MaintenanceStatusFilter) {
        _maintenanceStatusFilter.value = filter
    }

    fun setMaintenanceCategoryFilter(category: MaintenanceCategory?) {
        _maintenanceCategoryFilter.value = category
    }

    fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    fun collectRentPayment(flat: FlatUnit, amount: Long, mode: String, cycleMonth: String) {
        viewModelScope.launch {
            repository.collectRentPayment(currentUserId, flat, amount, mode, cycleMonth)
                .onSuccess {
                    emitToast("Settled ₹$amount for Flat ${flat.flatNumber} via $mode!")
                    val cfg = whatsAppAutomationConfig.value
                    val baseUrl = cfg.effectiveFunctionsBaseUrl
                    if (baseUrl.isNotBlank() &&
                        flat.whatsappOptIn &&
                        flat.whatsappNotificationsEnabled &&
                        flat.whatsappSendReceipts
                    ) {
                        val receiptNo = "RL-${System.currentTimeMillis() % 900000L + 100000L}"
                        whatsAppFunctionsClient.sendPaymentConfirmation(
                            functionsBaseUrl = baseUrl,
                            flatId = flat.id,
                            billingMonth = cycleMonth,
                            amountPaid = amount,
                            paymentMode = mode,
                            receiptNo = receiptNo
                        )
                    }
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to record payment")
                }
        }
    }

    fun vacateTenant(flat: FlatUnit, archiveNoc: Boolean) {
        viewModelScope.launch {
            repository.vacateTenant(currentUserId, flat, archiveNoc)
                .onSuccess {
                    emitToast("Flat ${flat.flatNumber} vacated & archived to past tenants")
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to vacate tenant")
                }
        }
    }

    private val inFlightAutoPaymentIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val completedAutoPaymentIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun processAutoUpiPayment(
        payment: com.example.notifications.PendingAutoUpiPayment,
        flats: List<FlatUnit>,
        property: PropertyConfig,
        allProperties: List<PropertyConfig> = listOf(property),
        onProcessed: (Boolean) -> Unit = {}
    ) {
        if (payment.eventId.isNotBlank() && completedAutoPaymentIds.contains(payment.eventId)) {
            onProcessed(true)
            return
        }
        if (payment.eventId.isNotBlank() && !inFlightAutoPaymentIds.add(payment.eventId)) {
            return
        }
        val targetFlat = flats.firstOrNull { it.id == payment.flatId }
            ?: flats.firstOrNull { flat ->
                payment.matchedSenderName.isNotBlank() &&
                    com.example.notifications.UpiPaymentMatcher.matchesConfiguredSenderName(
                        configuredSenderNames = flat.paymentSenderName,
                        candidateName = payment.matchedSenderName
                    )
            }
            ?: flats.firstOrNull {
                payment.matchedUpiId.isNotBlank() &&
                    it.tenantUpiId.equals(payment.matchedUpiId, ignoreCase = true)
            }
            ?: flats.firstOrNull {
                payment.tenantName.isNotBlank() &&
                    it.tenantName.equals(payment.tenantName, ignoreCase = true)
            }
        if (targetFlat == null || payment.amountInr <= 0L) {
            inFlightAutoPaymentIds.remove(payment.eventId)
            onProcessed(false)
            return
        }
        val targetCycleMonth = allProperties
            .firstOrNull { it.id == targetFlat.propertyId }
            ?.cycleMonth
            ?.ifBlank { property.cycleMonth }
            ?: property.cycleMonth
        viewModelScope.launch {
            val modeLabel = "Auto ${payment.sourceAppLabel}".take(24)
            repository.collectRentPayment(
                userId = currentUserId,
                flat = targetFlat,
                amountPaid = payment.amountInr,
                paymentMode = modeLabel,
                cycleMonth = targetCycleMonth
            ).onSuccess {
                if (payment.eventId.isNotBlank()) {
                    completedAutoPaymentIds.add(payment.eventId)
                }
                // Mark synced in SharedPreferences BEFORE releasing in-flight guard to prevent double-crediting
                onProcessed(true)
                inFlightAutoPaymentIds.remove(payment.eventId)
                val unitLabel = "${targetFlat.unitCategoryEnum.unitPrefix} ${targetFlat.flatNumber}"
                val senderSuffix = payment.matchedSenderName
                    .takeIf { it.isNotBlank() && !it.equals(targetFlat.tenantName, ignoreCase = true) }
                    ?.let { " via sender \"$it\"" }
                    .orEmpty()
                emitToast("Auto-Received ₹${payment.amountInr} from ${targetFlat.tenantName}$senderSuffix ($unitLabel) — Dashboard updated!")
            }.onFailure { err ->
                inFlightAutoPaymentIds.remove(payment.eventId)
                onProcessed(false)
                emitToast(formatFirestoreErrorMessage(err, "Failed to sync payment for ${targetFlat.tenantName}"))
            }
        }
    }

    fun addOrAssignFlat(
        propertyId: String,
        existingFlatId: String?,
        flatNumber: String,
        unitSubtitle: String,
        tenantName: String,
        tenantPhone: String,
        monthlyRent: Long,
        depositHeld: Long,
        uscNumber: String,
        pendingAmount: Long = 0L,
        prevMeterReading: Long? = null,
        currMeterReading: Long? = null,
        waterBillAmount: Long? = null,
        commonElectricityAmount: Long? = null,
        rentDueDay: Int = 1,
        unitCategory: UnitCategory = UnitCategory.RESIDENTIAL,
        discom: ElectricityDiscom = IndiaElectricityCatalog.ALL_INDIA_STANDARD,
        aadhaarNumber: String = "",
        aadhaarDocName: String = "",
        rentalAgreementName: String = "",
        tenantUpiId: String = "",
        paymentSenderName: String = "",
        whatsappCountryCode: String = "+91",
        whatsappNumber: String = "",
        whatsappOptIn: Boolean = false,
        whatsappNotificationsEnabled: Boolean = false,
        whatsappSendBills: Boolean = true,
        whatsappSendReminders: Boolean = true,
        whatsappSendReceipts: Boolean = true,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addOrAssignFlat(
                userId = currentUserId,
                propertyId = propertyId,
                existingFlatId = existingFlatId,
                flatNumber = flatNumber,
                unitSubtitle = unitSubtitle,
                tenantName = tenantName,
                tenantPhone = tenantPhone,
                monthlyRent = monthlyRent,
                depositHeld = depositHeld,
                uscNumber = uscNumber,
                pendingAmount = pendingAmount,
                prevMeterReading = prevMeterReading,
                currMeterReading = currMeterReading,
                waterBillAmount = waterBillAmount,
                commonElectricityAmount = commonElectricityAmount,
                rentDueDay = rentDueDay,
                unitCategory = unitCategory,
                discom = discom,
                aadhaarNumber = aadhaarNumber,
                aadhaarDocName = aadhaarDocName,
                rentalAgreementName = rentalAgreementName,
                tenantUpiId = tenantUpiId,
                paymentSenderName = paymentSenderName,
                whatsappCountryCode = whatsappCountryCode,
                whatsappNumber = whatsappNumber,
                whatsappOptIn = whatsappOptIn,
                whatsappNotificationsEnabled = whatsappNotificationsEnabled,
                whatsappSendBills = whatsappSendBills,
                whatsappSendReminders = whatsappSendReminders,
                whatsappSendReceipts = whatsappSendReceipts
            ).onSuccess {
                onSaved()
                val prefix = unitCategory.unitPrefix
                emitToast(
                    if (existingFlatId != null) "Updated $prefix $flatNumber"
                    else "$prefix $flatNumber added to ledger"
                )
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to save unit")
            }
        }
    }

    fun updateTenantWhatsAppConfig(
        flat: FlatUnit,
        countryCode: String,
        mobileNumber: String,
        notificationConsent: Boolean,
        notificationsEnabled: Boolean = notificationConsent,
        sendBills: Boolean? = null,
        sendReminders: Boolean? = null,
        sendReceipts: Boolean? = null,
        onSaved: () -> Unit = {},
        onComplete: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateTenantWhatsAppConfig(
                userId = currentUserId,
                flatId = flat.id,
                countryCode = countryCode,
                mobileNumber = mobileNumber,
                notificationConsent = notificationConsent,
                existingTenantPhone = flat.tenantPhone,
                notificationsEnabled = notificationsEnabled,
                sendBills = sendBills,
                sendReminders = sendReminders,
                sendReceipts = sendReceipts
            ).onSuccess {
                onSaved()
                onComplete(true)
                val prefix = flat.unitCategoryEnum.unitPrefix
                emitToast("Saved WhatsApp Settings for $prefix ${flat.flatNumber}")
            }.onFailure { err ->
                onComplete(false)
                emitToast(formatFirestoreErrorMessage(err, "Failed to save WhatsApp settings"))
            }
        }
    }

    fun saveWhatsAppAutomationConfig(config: WhatsAppAutomationConfig) {
        viewModelScope.launch {
            repository.saveWhatsAppAutomationConfig(currentUserId, config)
                .onSuccess {
                    emitToast("Saved WhatsApp Automation schedule & settings")
                }
                .onFailure { err ->
                    emitToast(formatFirestoreErrorMessage(err, "Failed to save WhatsApp settings"))
                }
        }
    }

    fun generateMonthlyBillsForAutomation(
        property: PropertyConfig,
        flats: List<FlatUnit>,
        billingMonth: String
    ) {
        if (_whatsAppActionBusy.value) return
        viewModelScope.launch {
            _whatsAppActionBusy.value = true
            try {
                val baseUrl = whatsAppAutomationConfig.value.effectiveFunctionsBaseUrl
                if (baseUrl.isNotBlank()) {
                    whatsAppFunctionsClient.generateMonthlyBillsNow(
                        functionsBaseUrl = baseUrl,
                        propertyId = property.id,
                        billingMonth = billingMonth
                    ).onSuccess { res ->
                        emitToast(res.message)
                    }.onFailure {
                        // Fallback cleanly to Firestore deterministic bill record creation
                        repository.ensureMonthlyBillsForProperty(currentUserId, property, flats, billingMonth)
                            .onSuccess { (created, reused) ->
                                emitToast("Generated $created new bill record(s); reused $reused existing bill(s).")
                            }
                            .onFailure { err ->
                                emitToast(formatFirestoreErrorMessage(err, "Failed to generate monthly bills"))
                            }
                    }
                } else {
                    repository.ensureMonthlyBillsForProperty(currentUserId, property, flats, billingMonth)
                        .onSuccess { (created, reused) ->
                            emitToast("Generated $created new bill record(s); reused $reused existing bill(s).")
                        }
                        .onFailure { err ->
                            emitToast(formatFirestoreErrorMessage(err, "Failed to generate monthly bills"))
                        }
                }
            } finally {
                _whatsAppActionBusy.value = false
            }
        }
    }

    fun sendIndividualWhatsAppBill(flat: FlatUnit, billingMonth: String) {
        if (_whatsAppActionBusy.value) return
        viewModelScope.launch {
            _whatsAppActionBusy.value = true
            try {
                val baseUrl = whatsAppAutomationConfig.value.effectiveFunctionsBaseUrl
                whatsAppFunctionsClient.sendIndividualBill(
                    functionsBaseUrl = baseUrl,
                    flatId = flat.id,
                    billingMonth = billingMonth
                ).onSuccess { res ->
                    emitToast(res.message)
                }.onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to send WhatsApp PDF bill")
                }
            } finally {
                _whatsAppActionBusy.value = false
            }
        }
    }

    fun sendBulkEligibleWhatsAppBills(propertyId: String, billingMonth: String) {
        if (_whatsAppActionBusy.value) return
        viewModelScope.launch {
            _whatsAppActionBusy.value = true
            try {
                val baseUrl = whatsAppAutomationConfig.value.effectiveFunctionsBaseUrl
                whatsAppFunctionsClient.sendBulkEligibleBills(
                    functionsBaseUrl = baseUrl,
                    propertyId = propertyId,
                    billingMonth = billingMonth,
                    adminConfirmed = true
                ).onSuccess { res ->
                    emitToast(res.message)
                }.onFailure { err ->
                    emitToast(err.localizedMessage ?: "Bulk WhatsApp send failed")
                }
            } finally {
                _whatsAppActionBusy.value = false
            }
        }
    }

    fun sendWhatsAppPaymentReminder(flat: FlatUnit, billingMonth: String) {
        if (_whatsAppActionBusy.value) return
        if (flat.isRentSettled) {
            emitToast("${flat.tenantName} has already paid — payment reminder blocked.")
            return
        }
        viewModelScope.launch {
            _whatsAppActionBusy.value = true
            try {
                val baseUrl = whatsAppAutomationConfig.value.effectiveFunctionsBaseUrl
                whatsAppFunctionsClient.sendPaymentReminder(
                    functionsBaseUrl = baseUrl,
                    flatId = flat.id,
                    billingMonth = billingMonth
                ).onSuccess { res ->
                    emitToast(res.message)
                }.onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to send payment reminder")
                }
            } finally {
                _whatsAppActionBusy.value = false
            }
        }
    }

    fun sendWhatsAppOverdueReminder(flat: FlatUnit, billingMonth: String) {
        if (_whatsAppActionBusy.value) return
        if (flat.isRentSettled) {
            emitToast("${flat.tenantName} has already paid — overdue reminder blocked.")
            return
        }
        viewModelScope.launch {
            _whatsAppActionBusy.value = true
            try {
                val baseUrl = whatsAppAutomationConfig.value.effectiveFunctionsBaseUrl
                whatsAppFunctionsClient.sendOverdueNotification(
                    functionsBaseUrl = baseUrl,
                    flatId = flat.id,
                    billingMonth = billingMonth
                ).onSuccess { res ->
                    emitToast(res.message)
                }.onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to send overdue notification")
                }
            } finally {
                _whatsAppActionBusy.value = false
            }
        }
    }

    fun resendFailedWhatsAppMessage(messageId: String) {
        if (_whatsAppActionBusy.value) return
        viewModelScope.launch {
            _whatsAppActionBusy.value = true
            try {
                val baseUrl = whatsAppAutomationConfig.value.effectiveFunctionsBaseUrl
                whatsAppFunctionsClient.resendFailedMessage(
                    functionsBaseUrl = baseUrl,
                    messageId = messageId
                ).onSuccess { res ->
                    emitToast(res.message)
                }.onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to resend WhatsApp message")
                }
            } finally {
                _whatsAppActionBusy.value = false
            }
        }
    }

    fun applyCommonCurrentBill(
        propertyId: String,
        flats: List<FlatUnit>,
        amountInput: Long,
        splitEqually: Boolean,
        addToPending: Boolean,
        alsoLogExpense: Boolean,
        cycleMonth: String,
        commonMeterConsumerNo: String? = null,
        targetScope: com.example.data.model.CommonBillTargetScope = com.example.data.model.CommonBillTargetScope.ALL
    ) {
        val targetCount = RentLedgerRepository.filterFlatsForCommonBillScope(flats, targetScope).size
        if (targetCount == 0 && amountInput > 0L) {
            emitToast("Add at least one occupied unit under ${targetScope.label} to split common current bill")
            return
        }
        viewModelScope.launch {
            repository.applyCommonCurrentBill(
                userId = currentUserId,
                propertyId = propertyId,
                flats = flats,
                amountInput = amountInput,
                splitEqually = splitEqually,
                addToPending = addToPending,
                alsoLogExpense = alsoLogExpense,
                cycleMonth = cycleMonth,
                commonMeterConsumerNo = commonMeterConsumerNo,
                targetScope = targetScope
            ).onSuccess { perFlat ->
                if (perFlat == 0L) {
                    emitToast("Cleared common current bill for ${targetScope.label}")
                } else {
                    val expenseNote = if (alsoLogExpense) " & logged to Expenses" else ""
                    emitToast("Added Common Current ₹$perFlat/unit ($targetCount ${targetScope.unitWordPlural})$expenseNote")
                }
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to apply common current bill")
            }
        }
    }

    fun updateSingleFlatMeter(
        propertyId: String,
        flat: FlatUnit,
        newPrevReading: Long,
        newCurrReading: Long,
        newWaterBill: Long,
        addElectricityToPending: Boolean,
        unitThreshold: Long,
        discom: ElectricityDiscom = IndiaElectricityCatalog.ALL_INDIA_STANDARD
    ) {
        viewModelScope.launch {
            repository.updateSingleFlatMeter(
                userId = currentUserId,
                propertyId = propertyId,
                flat = flat,
                newPrevReading = newPrevReading,
                newCurrReading = newCurrReading,
                newWaterBill = newWaterBill,
                addElectricityToPending = addElectricityToPending,
                unitThreshold = unitThreshold,
                discom = discom
            ).onSuccess { elecBill ->
                emitToast("Updated ${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} meter • ${discom.shortName} ₹$elecBill")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to update meter reading")
            }
        }
    }

    fun deleteFlat(flat: FlatUnit) {
        viewModelScope.launch {
            repository.deleteFlat(currentUserId, flat.id)
                .onSuccess { emitToast("${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber} deleted from ledger") }
                .onFailure { err -> emitToast(formatFirestoreErrorMessage(err, "Failed to delete unit")) }
        }
    }

    fun addExpense(
        propertyId: String,
        title: String,
        vendorName: String,
        tagLabel: String,
        category: ExpenseCategory,
        amount: Long,
        paymentMode: String,
        attachmentName: String,
        cycleMonth: String
    ) {
        viewModelScope.launch {
            repository.addExpense(
                userId = currentUserId,
                propertyId = propertyId,
                title = title,
                vendorName = vendorName,
                tagLabel = tagLabel,
                category = category,
                amount = amount,
                paymentMode = paymentMode,
                attachmentName = attachmentName,
                cycleMonth = cycleMonth
            ).onSuccess {
                emitToast("Expense ₹$amount logged under ${category.label}")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to log expense")
            }
        }
    }

    fun updateExpense(
        expenseId: String,
        title: String,
        vendorName: String,
        tagLabel: String,
        category: ExpenseCategory,
        amount: Long,
        paymentMode: String
    ) {
        viewModelScope.launch {
            repository.updateExpense(
                userId = currentUserId,
                expenseId = expenseId,
                title = title,
                vendorName = vendorName,
                tagLabel = tagLabel,
                category = category,
                amount = amount,
                paymentMode = paymentMode
            ).onSuccess {
                emitToast("Updated expense: $title")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to update expense")
            }
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            repository.deleteExpense(currentUserId, expenseId)
                .onSuccess { emitToast("Expense deleted from ledger") }
                .onFailure { err -> emitToast(err.localizedMessage ?: "Failed to delete expense") }
        }
    }

    fun deleteCashFlow(cashFlowId: String) {
        viewModelScope.launch {
            repository.deleteCashFlow(currentUserId, cashFlowId)
                .onSuccess { emitToast("Cash flow entry removed") }
                .onFailure { err -> emitToast(err.localizedMessage ?: "Failed to remove entry") }
        }
    }

    fun attachExpenseReceipt(expenseId: String, fileName: String) {
        viewModelScope.launch {
            repository.attachExpenseReceipt(currentUserId, expenseId, fileName)
                .onSuccess { emitToast("Receipt slip verified & attached") }
                .onFailure { err -> emitToast(err.localizedMessage ?: "Failed to attach slip") }
        }
    }

    fun addMaintenanceRequest(
        propertyId: String,
        flatId: String,
        unitLabel: String,
        title: String,
        description: String,
        category: MaintenanceCategory,
        priority: MaintenancePriority,
        assignedVendor: String,
        estimatedCost: Long
    ) {
        viewModelScope.launch {
            repository.createMaintenanceRequest(
                userId = currentUserId,
                propertyId = propertyId,
                flatId = flatId,
                unitLabel = unitLabel,
                title = title,
                description = description,
                category = category,
                priority = priority,
                assignedVendor = assignedVendor,
                estimatedCost = estimatedCost
            ).onSuccess {
                emitToast("Logged ${category.label} repair for $unitLabel")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to log maintenance request")
            }
        }
    }

    fun updateMaintenanceRequest(
        requestId: String,
        flatId: String,
        unitLabel: String,
        title: String,
        description: String,
        category: MaintenanceCategory,
        priority: MaintenancePriority,
        assignedVendor: String,
        estimatedCost: Long
    ) {
        viewModelScope.launch {
            repository.updateMaintenanceRequest(
                userId = currentUserId,
                requestId = requestId,
                flatId = flatId,
                unitLabel = unitLabel,
                title = title,
                description = description,
                category = category,
                priority = priority,
                assignedVendor = assignedVendor,
                estimatedCost = estimatedCost
            ).onSuccess {
                emitToast("Updated repair ticket: $title")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to update repair ticket")
            }
        }
    }

    fun startMaintenanceRequest(request: MaintenanceRequest) {
        viewModelScope.launch {
            repository.updateMaintenanceStatus(
                userId = currentUserId,
                request = request,
                newStatus = MaintenanceStatus.IN_PROGRESS
            ).onSuccess {
                emitToast("Marked \"${request.title}\" as In Progress")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to update repair status")
            }
        }
    }

    fun resolveMaintenanceRequest(
        request: MaintenanceRequest,
        resolutionNotes: String,
        finalCost: Long,
        logExpenseOnResolve: Boolean,
        cycleMonth: String
    ) {
        viewModelScope.launch {
            repository.updateMaintenanceStatus(
                userId = currentUserId,
                request = request,
                newStatus = MaintenanceStatus.RESOLVED,
                resolutionNotes = resolutionNotes,
                finalCost = finalCost,
                logExpenseOnResolve = logExpenseOnResolve,
                cycleMonth = cycleMonth
            ).onSuccess {
                val msg = if (logExpenseOnResolve && finalCost > 0L) {
                    "Resolved \"${request.title}\" & logged ₹$finalCost to Expenses"
                } else {
                    "Marked \"${request.title}\" as Resolved"
                }
                emitToast(msg)
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to resolve repair request")
            }
        }
    }

    fun reopenMaintenanceRequest(request: MaintenanceRequest) {
        viewModelScope.launch {
            repository.updateMaintenanceStatus(
                userId = currentUserId,
                request = request,
                newStatus = MaintenanceStatus.OPEN
            ).onSuccess {
                emitToast("Reopened \"${request.title}\"")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to reopen repair request")
            }
        }
    }

    fun deleteMaintenanceRequest(requestId: String) {
        viewModelScope.launch {
            repository.deleteMaintenanceRequest(currentUserId, requestId)
                .onSuccess { emitToast("Removed maintenance request") }
                .onFailure { err -> emitToast(err.localizedMessage ?: "Failed to delete repair request") }
        }
    }

    fun syncTsspdclMeters(
        propertyId: String,
        flats: List<FlatUnit>,
        unitThreshold: Long,
        discom: ElectricityDiscom = IndiaElectricityCatalog.ALL_INDIA_STANDARD
    ) {
        val syncableCount = flats.count { it.flatStatusEnum != FlatStatus.VACANT && it.uscNumber.isNotBlank() }
        if (syncableCount == 0) {
            emitToast("Add an occupied unit with a ${discom.consumerIdLabel} first")
            return
        }
        viewModelScope.launch {
            repository.syncTsspdclMeters(currentUserId, propertyId, flats, unitThreshold, discom)
                .onSuccess { count ->
                    emitToast("${discom.shortName} (${discom.stateName}) tariff recalculated: $count meters synced!")
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Electricity board sync failed")
                }
        }
    }

    fun updateElectricityBoard(propertyId: String, discom: ElectricityDiscom) {
        viewModelScope.launch {
            repository.updateElectricityBoard(currentUserId, propertyId, discom)
                .onSuccess {
                    emitToast("Electricity board set to ${discom.shortName} (${discom.stateName})")
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to update electricity board")
                }
        }
    }

    private val processedDiscomEventIdsInSession = mutableSetOf<String>()

    fun processDiscomSmsEvent(
        event: PendingDiscomSmsEvent,
        flats: List<FlatUnit>,
        activeProperty: PropertyConfig? = null,
        allProperties: List<PropertyConfig> = emptyList(),
        onProcessed: (Boolean) -> Unit = {}
    ) {
        if (!processedDiscomEventIdsInSession.add(event.eventId)) {
            onProcessed(true)
            return
        }

        // Rule 1: Common meter bills starting with 111138003 -> Residential flats ONLY
        if (event.isCommonBill || DiscomSmsMatcher.isCommonBillUsc(event.matchedUscNumber)) {
            val targetProp = allProperties.firstOrNull { it.id == event.propertyId }
                ?: activeProperty
                ?: allProperties.firstOrNull()
            if (targetProp == null || targetProp.id.isBlank()) {
                processedDiscomEventIdsInSession.remove(event.eventId)
                onProcessed(false)
                return
            }
            val propFlats = flats.filter { it.propertyId == targetProp.id }.ifEmpty { flats }
            val residentialCount = RentLedgerRepository.filterFlatsForCommonBillScope(
                propFlats,
                com.example.data.model.CommonBillTargetScope.RESIDENTIAL
            ).size
            if (event.messageType == DiscomMessageType.BILL_GENERATED && residentialCount == 0) {
                emitToast("Common bill USC ${event.matchedUscNumber} skipped: no occupied Residential flats")
                onProcessed(true)
                return
            }
            viewModelScope.launch {
                repository.applyCommonDiscomSmsEvent(
                    userId = currentUserId,
                    propertyId = targetProp.id,
                    flats = propFlats,
                    event = event,
                    cycleMonth = targetProp.cycleMonth
                ).onSuccess { perFlat ->
                    val amtText = if (event.amountInr > 0L) "₹${event.amountInr}" else ""
                    if (event.messageType == DiscomMessageType.PAYMENT_DONE) {
                        emitToast("${event.discomName} Common Bill PAID $amtText (USC ${event.matchedUscNumber})".replace("  ", " "))
                    } else {
                        emitToast("${event.discomName} Common Bill $amtText (USC ${event.matchedUscNumber}) → ₹$perFlat/flat in $residentialCount Residential flat(s) only")
                    }
                    onProcessed(true)
                }.onFailure { err ->
                    processedDiscomEventIdsInSession.remove(event.eventId)
                    Log.w(TAG, "Failed to apply common DISCOM SMS event", err)
                    onProcessed(false)
                }
            }
            return
        }

        // Rule 2: Individual tenant USC -> Tenants section ONLY (not added to rent bill)
        val targetFlat = flats.firstOrNull { it.id == event.flatId }
            ?: flats.firstOrNull {
                val norm = DiscomSmsMatcher.normalizeUsc(it.uscNumber)
                norm.isNotBlank() && norm == DiscomSmsMatcher.normalizeUsc(event.matchedUscNumber)
            }
        if (targetFlat == null) {
            onProcessed(true)
            return
        }
        viewModelScope.launch {
            repository.applyDiscomSmsEvent(currentUserId, targetFlat, event)
                .onSuccess {
                    val unitLabel = "${targetFlat.unitCategoryEnum.unitPrefix} ${targetFlat.flatNumber}"
                    val amtText = if (event.amountInr > 0L) "₹${event.amountInr}" else ""
                    if (event.messageType == DiscomMessageType.PAYMENT_DONE) {
                        emitToast("${event.discomName} bill PAID ${amtText.ifBlank { "" }} synced to Tenants • $unitLabel (USC ${event.matchedUscNumber})".replace("  ", " "))
                    } else {
                        emitToast("${event.discomName} bill $amtText placed in Tenants for $unitLabel (not included in rent bill)")
                    }
                    onProcessed(true)
                }
                .onFailure { err ->
                    processedDiscomEventIdsInSession.remove(event.eventId)
                    Log.w(TAG, "Failed to apply DISCOM SMS event", err)
                    onProcessed(false)
                }
        }
    }

    fun importDiscomSmsText(
        rawMessage: String,
        allFlats: List<FlatUnit>,
        allProperties: List<PropertyConfig>,
        activeProperty: PropertyConfig,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val propsById = allProperties.associateBy { it.id }
        val snapshots = allFlats.mapNotNull { flat ->
            val prop = propsById[flat.propertyId] ?: activeProperty
            val discom = IndiaElectricityCatalog.resolveForProperty(prop)
            flat.toUscSnapshot(prop.name, discom.shortName, prop.cycleMonth)
        }
        val parsed = DiscomSmsMatcher.parseMessageText(
            rawMessage = rawMessage,
            knownUscNumbers = snapshots.map { it.uscNumber }
        )
        if (parsed == null) {
            val msg = "Could not detect a TGSPDCL / DISCOM electricity bill or payment confirmation with a valid USC number."
            emitToast(msg)
            onResult(false, msg)
            return
        }

        // Common meter bills starting with 111138003 -> automatically split to Residential flats ONLY
        if (parsed.isCommonBill) {
            val commonEvent = DiscomSmsMatcher.buildCommonBillEvent(
                parsed = parsed,
                propertyId = activeProperty.id,
                propertyName = activeProperty.name,
                eventIdPrefix = "manual_discom_common"
            )
            if (commonEvent == null) {
                val msg = "Invalid common meter USC number."
                emitToast(msg)
                onResult(false, msg)
                return
            }
            val propFlats = allFlats.filter { it.propertyId == activeProperty.id }.ifEmpty { allFlats }
            val resCount = RentLedgerRepository.filterFlatsForCommonBillScope(
                propFlats,
                com.example.data.model.CommonBillTargetScope.RESIDENTIAL
            ).size
            if (commonEvent.messageType == DiscomMessageType.BILL_GENERATED && resCount == 0) {
                val msg = "No occupied Residential flats found to include common bill USC ${commonEvent.matchedUscNumber}."
                emitToast(msg)
                onResult(false, msg)
                return
            }
            processDiscomSmsEvent(
                event = commonEvent,
                flats = allFlats,
                activeProperty = activeProperty,
                allProperties = allProperties
            ) { success ->
                if (success) {
                    val perFlat = RentLedgerRepository.computeCommonCurrentPerFlat(commonEvent.amountInr, resCount, true)
                    val detail = if (commonEvent.messageType == DiscomMessageType.PAYMENT_DONE) {
                        "${commonEvent.discomName} Common Bill PAID (USC ${commonEvent.matchedUscNumber})"
                    } else {
                        "${commonEvent.discomName} Common Bill ₹${commonEvent.amountInr} (USC ${commonEvent.matchedUscNumber}) → ₹$perFlat/flat to $resCount Residential flat(s) only"
                    }
                    onResult(true, detail)
                } else {
                    onResult(false, "Failed to update Firestore for common USC ${commonEvent.matchedUscNumber}")
                }
            }
            return
        }

        if (snapshots.isEmpty()) {
            val msg = "Add a USC / Consumer number in a tenant's profile first (or paste a 111138003* common bill)."
            emitToast(msg)
            onResult(false, msg)
            return
        }
        val matched = DiscomSmsMatcher.matchTenantByUsc(parsed, snapshots)
        if (matched == null) {
            val msg = "No tenant matches USC/Consumer number ${parsed.uscCandidates.firstOrNull().orEmpty()}. Check the USC number saved in Tenants."
            emitToast(msg)
            onResult(false, msg)
            return
        }
        val event = PendingDiscomSmsEvent(
            eventId = "manual_discom_${matched.snapshot.flatId}_${System.currentTimeMillis()}",
            flatId = matched.snapshot.flatId,
            propertyId = matched.snapshot.propertyId,
            flatNumber = matched.snapshot.flatNumber,
            unitPrefix = matched.snapshot.unitPrefix,
            tenantName = matched.snapshot.tenantName,
            matchedUscNumber = matched.matchedUscNumber,
            discomName = matched.parsed.discomName,
            messageType = matched.parsed.messageType,
            amountInr = matched.parsed.amountInr,
            unitsConsumed = matched.parsed.unitsConsumed,
            prevReading = matched.parsed.prevReading,
            currReading = matched.parsed.currReading,
            dueDateLabel = matched.parsed.dueDateLabel,
            paymentRef = matched.parsed.paymentRef,
            detectedAtMillis = System.currentTimeMillis(),
            rawSnippet = matched.parsed.rawSummary,
            isCommonBill = false,
            sourceAppLabel = "Manual Paste"
        )
        processDiscomSmsEvent(
            event = event,
            flats = allFlats,
            activeProperty = activeProperty,
            allProperties = allProperties
        ) { success ->
            if (success) {
                val unitLabel = "${matched.snapshot.unitPrefix} ${matched.snapshot.flatNumber}"
                val statusWord = if (event.messageType == DiscomMessageType.PAYMENT_DONE) {
                    "Bill PAID"
                } else {
                    "Bill ₹${event.amountInr} placed in Tenants (not in rent bill)"
                }
                onResult(true, "${event.discomName} $statusWord → $unitLabel (USC ${event.matchedUscNumber})")
            } else {
                onResult(false, "Failed to update Firestore for USC ${event.matchedUscNumber}")
            }
        }
    }

    fun updateElectricityBillPaidStatus(flat: FlatUnit, paid: Boolean) {
        viewModelScope.launch {
            repository.setElectricityBillPaidStatus(currentUserId, flat, paid)
                .onSuccess {
                    val unitLabel = "${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber}"
                    emitToast(
                        if (paid) "Electricity bill marked PAID for $unitLabel"
                        else "Electricity bill marked UNPAID for $unitLabel"
                    )
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to update electricity bill status")
                }
        }
    }

    private val autoGeneratedCyclesInSession = mutableSetOf<String>()

    fun generateCycleBills(propertyId: String, newCycleMonth: String, occupiedFlats: List<FlatUnit>) {
        viewModelScope.launch {
            repository.generateCycleBills(currentUserId, propertyId, newCycleMonth, occupiedFlats)
                .onSuccess { count ->
                    _showAllCycles.value = false
                    autoGeneratedCyclesInSession.add("$propertyId|${newCycleMonth.trim().lowercase()}")
                    emitToast("Generated $newCycleMonth bills for $count occupied flats!")
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to generate cycle bills")
                }
        }
    }

    fun updateAutoBillGenerationSchedule(
        property: PropertyConfig,
        automaticEnabled: Boolean,
        scheduleDay: Int
    ) {
        val safeDay = scheduleDay.coerceIn(1, 31)
        viewModelScope.launch {
            repository.updatePropertyToggles(
                userId = currentUserId,
                propertyId = property.id,
                autoDispatchEnabled = automaticEnabled,
                autoDispatchDay = safeDay
            ).onSuccess {
                if (automaticEnabled) {
                    emitToast("Automatic cycle bills scheduled for the ${formatOrdinalDay(safeDay)} of every month")
                } else {
                    emitToast("Switched cycle bill generation to Manual mode")
                }
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to save bill generation schedule")
            }
        }
    }

    fun checkAndAutoGenerateCycleBillsIfDue(
        property: PropertyConfig,
        flats: List<FlatUnit>
    ) {
        if (property.id.isBlank() || !property.autoDispatchEnabled) return
        val occupiedFlats = flats.filter {
            it.propertyId == property.id && it.flatStatusEnum != FlatStatus.VACANT
        }
        val eval = AutoCycleBillScheduler.evaluate(property, occupiedFlats.size)
        if (!eval.shouldGenerateNow) return

        val cycleKey = "${property.id}|${eval.targetCycleMonth.lowercase()}"
        if (!autoGeneratedCyclesInSession.add(cycleKey)) return

        viewModelScope.launch {
            repository.generateCycleBills(
                userId = currentUserId,
                propertyId = property.id,
                newCycleMonth = eval.targetCycleMonth,
                occupiedFlats = occupiedFlats
            ).onSuccess { count ->
                _showAllCycles.value = false
                if (count > 0) {
                    emitToast(
                        "Auto-generated ${eval.targetCycleMonth} bills for $count occupied unit(s) (${formatOrdinalDay(eval.scheduleDay)} schedule)"
                    )
                }
            }.onFailure {
                autoGeneratedCyclesInSession.remove(cycleKey)
            }
        }
    }

    fun dispatchBill(flat: FlatUnit, channel: String, detailOverride: String? = null) {
        viewModelScope.launch {
            repository.dispatchBill(currentUserId, flat.id, channel, detailOverride)
                .onSuccess {
                    emitToast(detailOverride ?: "Bill sent to ${flat.tenantName} via $channel!")
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Dispatch failed")
                }
        }
    }

    fun dispatchAllPendingBills(flats: List<FlatUnit>) {
        val pending = flats.filter {
            it.flatStatusEnum != FlatStatus.VACANT &&
                (it.dispatchStatusEnum == BillDispatchStatus.PENDING_SEND ||
                    it.dispatchStatusEnum == BillDispatchStatus.UNOPENED)
        }
        if (pending.isEmpty()) {
            emitToast("All occupied flats have already been notified this cycle")
            return
        }
        viewModelScope.launch {
            repository.dispatchAllPendingBills(currentUserId, pending)
                .onSuccess { count ->
                    emitToast("Batch dispatched: $count bills marked sent!")
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Batch dispatch failed")
                }
        }
    }

    fun toggleSlabAlert(property: PropertyConfig, enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePropertyToggles(
                userId = currentUserId,
                propertyId = property.id,
                slabAlertEnabled = enabled
            ).onSuccess {
                emitToast(if (enabled) "Slab Surge Guard enabled" else "Slab Surge Guard muted")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to update slab alert setting")
            }
        }
    }

    fun changeCycleMonth(property: PropertyConfig, month: String) {
        if (month == ALL_CYCLES_LABEL) {
            _showAllCycles.value = true
            emitToast("Showing all billing cycles")
            return
        }
        viewModelScope.launch {
            repository.updatePropertyToggles(
                userId = currentUserId,
                propertyId = property.id,
                cycleMonth = month
            ).onSuccess {
                _showAllCycles.value = false
                emitToast("Switched active cycle to $month")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to switch billing cycle")
            }
        }
    }

    fun updatePropertyDetails(
        propertyId: String,
        name: String,
        subTitle: String,
        address: String,
        monthlyBudget: Long,
        rentTarget: Long,
        unitAlertThreshold: Long,
        upiId: String
    ) {
        viewModelScope.launch {
            repository.updatePropertyDetails(
                userId = currentUserId,
                propertyId = propertyId,
                name = name,
                subTitle = subTitle,
                address = address,
                monthlyBudget = monthlyBudget,
                rentTarget = rentTarget,
                unitAlertThreshold = unitAlertThreshold,
                upiId = upiId
            ).onSuccess {
                emitToast("Saved property settings for $name")
            }.onFailure { err ->
                emitToast(err.localizedMessage ?: "Failed to update property")
            }
        }
    }

    fun addProperty(
        name: String,
        subTitle: String,
        address: String,
        monthlyBudget: Long,
        rentTarget: Long,
        upiId: String = ""
    ) {
        viewModelScope.launch {
            repository.addProperty(
                userId = currentUserId,
                name = name,
                subTitle = subTitle,
                address = address,
                monthlyBudget = monthlyBudget,
                rentTarget = rentTarget,
                upiId = upiId
            ).onSuccess { newId ->
                _selectedPropertyId.value = newId
                _showAllCycles.value = false
                emitToast("Added property: $name")
            }.onFailure { err ->
                emitToast(formatFirestoreErrorMessage(err, "Failed to create property"))
            }
        }
    }

    fun deleteProperty(
        property: PropertyConfig,
        remainingProperties: List<PropertyConfig>
    ) {
        viewModelScope.launch {
            val isLastProperty = remainingProperties.isEmpty()
            repository.deleteProperty(
                userId = currentUserId,
                propertyId = property.id,
                recreateDefaultIfLast = isLastProperty
            ).onSuccess {
                _selectedPropertyId.value = remainingProperties.firstOrNull()?.id
                _showAllCycles.value = false
                if (isLastProperty) {
                    emitToast("Deleted ${property.name} and initialized a fresh property ledger")
                } else {
                    emitToast("Deleted property: ${property.name}")
                }
            }.onFailure { err ->
                emitToast(formatFirestoreErrorMessage(err, "Failed to delete property"))
            }
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllUserData(currentUserId)
                .onSuccess {
                    _selectedPropertyId.value = null
                    _showAllCycles.value = false
                    emitToast("All data cleared — fresh ledger ready")
                }
                .onFailure { err ->
                    emitToast(err.localizedMessage ?: "Failed to reset data")
                }
        }
    }

    suspend fun executeAiLedgerAction(
        action: AiLedgerAction,
        data: RentLedgerDashboardData
    ): Result<String> {
        val prop = data.activeProperty
        val discom = IndiaElectricityCatalog.resolveForProperty(prop)
        return when (action.type) {
            AiLedgerActionType.ADD_COMMON_CURRENT_BILL -> {
                val targetCount = RentLedgerRepository.filterFlatsForCommonBillScope(data.flats, action.targetScope).size
                if (targetCount == 0 && action.amountInr > 0L) {
                    return Result.failure(
                        IllegalStateException("No occupied units found under ${action.targetScope.label} to split common current bill.")
                    )
                }
                repository.applyCommonCurrentBill(
                    userId = currentUserId,
                    propertyId = prop.id,
                    flats = data.flats,
                    amountInput = action.amountInr,
                    splitEqually = action.splitEqually,
                    addToPending = action.addToPending,
                    alsoLogExpense = action.alsoLogExpense,
                    cycleMonth = prop.cycleMonth,
                    commonMeterConsumerNo = action.commonMeterConsumerNo.takeIf { it.isNotBlank() },
                    targetScope = action.targetScope
                ).map { perFlat ->
                    val msg = if (perFlat == 0L) {
                        "Cleared common current bill for ${action.targetScope.label}"
                    } else {
                        val expSuffix = if (action.alsoLogExpense) " & logged to Expenses" else ""
                        "Applied Common Current ₹$perFlat/unit across $targetCount ${action.targetScope.unitWordPlural}$expSuffix"
                    }
                    emitToast(msg)
                    msg
                }.recoverCatching { err ->
                    throw IllegalStateException(formatFirestoreErrorMessage(err, "Failed to apply common current bill"), err)
                }
            }

            AiLedgerActionType.ADD_EXPENSE -> {
                val title = action.title.trim().ifBlank { "Property Expense" }
                repository.addExpense(
                    userId = currentUserId,
                    propertyId = prop.id,
                    title = title,
                    vendorName = action.vendorName.ifBlank { "General Vendor" },
                    tagLabel = action.tagLabel.ifBlank { action.expenseCategory.label },
                    category = action.expenseCategory,
                    amount = action.amountInr,
                    paymentMode = action.paymentMode.ifBlank { "UPI" },
                    attachmentName = "",
                    cycleMonth = prop.cycleMonth
                ).map {
                    val msg = "Logged expense ₹${action.amountInr} ($title • ${action.expenseCategory.label})"
                    emitToast(msg)
                    msg
                }.recoverCatching { err ->
                    throw IllegalStateException(formatFirestoreErrorMessage(err, "Failed to log expense"), err)
                }
            }

            AiLedgerActionType.COLLECT_RENT_PAYMENT -> {
                val targetFlat = AiLedgerActionParser.resolveTargetFlat(
                    flats = data.flats,
                    flatNumber = action.flatNumber,
                    tenantName = action.tenantName
                ) ?: return Result.failure(
                    IllegalStateException(
                        "Could not find unit \"${action.flatNumber.ifBlank { action.tenantName }}\" in ${prop.name}."
                    )
                )
                repository.collectRentPayment(
                    userId = currentUserId,
                    flat = targetFlat,
                    amountPaid = action.amountInr,
                    paymentMode = action.paymentMode.ifBlank { "UPI" },
                    cycleMonth = prop.cycleMonth
                ).map {
                    val unitLbl = "${targetFlat.unitCategoryEnum.unitPrefix} ${targetFlat.flatNumber}"
                    val msg = "Recorded ₹${action.amountInr} rent from ${targetFlat.tenantName.ifBlank { unitLbl }} ($unitLbl) via ${action.paymentMode}"
                    emitToast(msg)
                    msg
                }.recoverCatching { err ->
                    throw IllegalStateException(formatFirestoreErrorMessage(err, "Failed to record rent payment"), err)
                }
            }

            AiLedgerActionType.UPDATE_FLAT_METER -> {
                val targetFlat = AiLedgerActionParser.resolveTargetFlat(
                    flats = data.flats,
                    flatNumber = action.flatNumber,
                    tenantName = action.tenantName
                ) ?: return Result.failure(
                    IllegalStateException(
                        "Could not find unit \"${action.flatNumber.ifBlank { action.tenantName }}\" for meter update."
                    )
                )
                val newPrev = action.prevMeterReading ?: targetFlat.prevMeterReading
                val newCurr = action.currMeterReading ?: targetFlat.currMeterReading.coerceAtLeast(newPrev)
                val newWater = action.waterBillAmount ?: targetFlat.waterBillAmount
                repository.updateSingleFlatMeter(
                    userId = currentUserId,
                    propertyId = prop.id,
                    flat = targetFlat,
                    newPrevReading = newPrev,
                    newCurrReading = newCurr,
                    newWaterBill = newWater,
                    addElectricityToPending = action.addToPending,
                    unitThreshold = prop.unitAlertThreshold,
                    discom = discom
                ).map { elecBill ->
                    val unitLbl = "${targetFlat.unitCategoryEnum.unitPrefix} ${targetFlat.flatNumber}"
                    val msg = "Updated $unitLbl meter (${(newCurr - newPrev).coerceAtLeast(0L)}U • ${discom.shortName} ₹$elecBill, Water ₹$newWater)"
                    emitToast(msg)
                    msg
                }.recoverCatching { err ->
                    throw IllegalStateException(formatFirestoreErrorMessage(err, "Failed to update meter reading"), err)
                }
            }

            AiLedgerActionType.ADD_OR_UPDATE_UNIT -> {
                val existing = AiLedgerActionParser.resolveTargetFlat(
                    flats = data.flats,
                    flatNumber = action.flatNumber,
                    tenantName = ""
                )
                val effectiveRent = if (action.monthlyRent > 0L) action.monthlyRent else (existing?.monthlyRent ?: 0L)
                val effectiveDeposit = if (action.depositHeld > 0L) action.depositHeld else (existing?.depositHeld ?: 0L)
                val effectivePending = if (action.pendingAmount > 0L) {
                    action.pendingAmount
                } else if (existing != null) {
                    if (existing.isRentSettled) 0L else existing.effectivePendingAmount
                } else {
                    if (action.tenantName.isNotBlank()) effectiveRent else 0L
                }
                val effectiveCategory = if (existing != null && action.unitSubtitle.isBlank() && action.unitCategory == UnitCategory.RESIDENTIAL) {
                    existing.unitCategoryEnum
                } else {
                    action.unitCategory
                }
                repository.addOrAssignFlat(
                    userId = currentUserId,
                    propertyId = prop.id,
                    existingFlatId = existing?.id,
                    flatNumber = action.flatNumber.ifBlank { existing?.flatNumber.orEmpty() },
                    unitSubtitle = action.unitSubtitle.ifBlank { existing?.unitSubtitle.orEmpty() },
                    tenantName = action.tenantName.ifBlank { existing?.tenantName.orEmpty() },
                    tenantPhone = action.tenantPhone.ifBlank { existing?.tenantPhone.orEmpty() },
                    monthlyRent = effectiveRent,
                    depositHeld = effectiveDeposit,
                    uscNumber = action.uscNumber.ifBlank { existing?.uscNumber.orEmpty() },
                    pendingAmount = effectivePending,
                    prevMeterReading = action.prevMeterReading,
                    currMeterReading = action.currMeterReading,
                    waterBillAmount = action.waterBillAmount,
                    rentDueDay = action.rentDueDay,
                    unitCategory = effectiveCategory,
                    discom = discom,
                    aadhaarNumber = existing?.aadhaarNumber.orEmpty(),
                    aadhaarDocName = existing?.aadhaarDocName.orEmpty(),
                    rentalAgreementName = existing?.rentalAgreementName.orEmpty(),
                    tenantUpiId = action.tenantUpiId.ifBlank { existing?.tenantUpiId.orEmpty() },
                    paymentSenderName = action.paymentSenderName.ifBlank { existing?.paymentSenderName.orEmpty() }
                ).map {
                    val unitLbl = "${effectiveCategory.unitPrefix} ${action.flatNumber.ifBlank { existing?.flatNumber.orEmpty() }}"
                    val verb = if (existing != null) "Updated" else "Added"
                    val msg = "$verb $unitLbl (${action.tenantName.ifBlank { existing?.tenantName?.ifBlank { "Vacant" } ?: "Vacant" }} • ₹$effectiveRent/mo)"
                    emitToast(msg)
                    msg
                }.recoverCatching { err ->
                    throw IllegalStateException(formatFirestoreErrorMessage(err, "Failed to save unit"), err)
                }
            }

            AiLedgerActionType.ADD_MAINTENANCE_REQUEST -> {
                val targetFlat = if (action.flatNumber.isNotBlank() || action.tenantName.isNotBlank()) {
                    AiLedgerActionParser.resolveTargetFlat(data.flats, action.flatNumber, action.tenantName)
                } else null
                val unitLabel = targetFlat?.let { "${it.unitCategoryEnum.unitPrefix} ${it.flatNumber}" }
                    ?: action.flatNumber.ifBlank { "Common Area" }
                val safeTitle = action.title.ifBlank { "${action.maintenanceCategory.label} Repair" }
                repository.createMaintenanceRequest(
                    userId = currentUserId,
                    propertyId = prop.id,
                    flatId = targetFlat?.id.orEmpty(),
                    unitLabel = unitLabel,
                    title = safeTitle,
                    description = action.description.ifBlank { safeTitle },
                    category = action.maintenanceCategory,
                    priority = action.maintenancePriority,
                    assignedVendor = action.vendorName,
                    estimatedCost = action.amountInr
                ).map {
                    val msg = "Logged ${action.maintenanceCategory.label} ticket \"$safeTitle\" for $unitLabel"
                    emitToast(msg)
                    msg
                }.recoverCatching { err ->
                    throw IllegalStateException(formatFirestoreErrorMessage(err, "Failed to create maintenance ticket"), err)
                }
            }

            AiLedgerActionType.GENERATE_CYCLE_BILLS -> {
                val occupied = data.flats.filter { it.flatStatusEnum != FlatStatus.VACANT }
                if (occupied.isEmpty()) {
                    return Result.failure(IllegalStateException("Add at least one occupied flat or shop before generating cycle bills."))
                }
                repository.generateCycleBills(
                    userId = currentUserId,
                    propertyId = prop.id,
                    newCycleMonth = action.cycleMonth,
                    occupiedFlats = occupied
                ).map { count ->
                    _showAllCycles.value = false
                    val msg = "Generated ${action.cycleMonth} bills for $count occupied units"
                    emitToast(msg)
                    msg
                }.recoverCatching { err ->
                    throw IllegalStateException(formatFirestoreErrorMessage(err, "Failed to generate cycle bills"), err)
                }
            }

            AiLedgerActionType.UPDATE_PROPERTY_SETTINGS -> {
                val nextName = action.propertyName.ifBlank { prop.name }
                repository.updatePropertyDetails(
                    userId = currentUserId,
                    propertyId = prop.id,
                    name = nextName,
                    subTitle = prop.subTitle,
                    address = prop.address,
                    monthlyBudget = action.monthlyBudget ?: prop.monthlyBudget,
                    rentTarget = action.rentTarget ?: prop.rentTarget,
                    unitAlertThreshold = action.unitAlertThreshold ?: prop.unitAlertThreshold,
                    upiId = action.upiId.ifBlank { prop.upiId }
                ).map {
                    val msg = "Updated property settings for $nextName"
                    emitToast(msg)
                    msg
                }.recoverCatching { err ->
                    throw IllegalStateException(formatFirestoreErrorMessage(err, "Failed to update property settings"), err)
                }
            }
        }
    }

    companion object {
        const val ALL_CYCLES_LABEL = "All Cycles"
        private const val TAG = "RentLedgerVM"

        /**
         * Determines whether on-demand auto-billing should generate fresh cycle charges in Firestore
         * or reuse the current cycle's already-generated bills (preventing double-charging rent).
         */
        fun shouldGenerateNewCycleOnDemand(
            property: PropertyConfig,
            occupiedFlats: List<FlatUnit>,
            currentCalendarMonth: String
        ): Boolean {
            if (occupiedFlats.isEmpty()) return false
            val sameCycleMonth = property.cycleMonth.trim().equals(currentCalendarMonth.trim(), ignoreCase = true)
            if (!sameCycleMonth) return true
            // Same month: only generate if no occupied flat has pending dues or settled status yet
            return occupiedFlats.none { it.pendingAmount > 0L || it.isRentSettled }
        }

        fun computeUnitExpectedTotal(flat: FlatUnit): Long {
            if (flat.flatStatusEnum == FlatStatus.VACANT) return 0L
            return maxOf(
                flat.totalPayableBill.coerceAtLeast(0L),
                flat.effectivePendingAmount.coerceAtLeast(0L)
            )
        }

        fun computeUnitCollected(
            flat: FlatUnit,
            inflowCashFlows: List<CashFlowEntry>
        ): Long {
            if (flat.flatStatusEnum == FlatStatus.VACANT) return 0L
            val unitBill = flat.totalPayableBill.coerceAtLeast(0L)
            val monthlyRent = flat.monthlyRent.coerceAtLeast(0L)
            val pending = flat.effectivePendingAmount.coerceAtLeast(0L)
            val advance = flat.advanceAmount.coerceAtLeast(0L)

            val unitTag = "(${flat.unitCategoryEnum.unitPrefix} ${flat.flatNumber.trim()})"
            val recordedInflows = inflowCashFlows
                .filter { entry ->
                    entry.inflow && entry.amount > 0L &&
                        entry.title.contains(unitTag, ignoreCase = true)
                }
                .sumOf { it.amount }

            val ledgerCollected = when {
                flat.isRentSettled && pending == 0L -> unitBill + advance
                !flat.isRentSettled && pending == 0L -> advance
                pending >= unitBill && recordedInflows == 0L -> advance
                pending == monthlyRent && recordedInflows == 0L -> advance
                else -> (unitBill - pending).coerceAtLeast(0L) + advance
            }

            return maxOf(ledgerCollected, recordedInflows)
        }

        fun computeCategoryCollected(
            occupiedFlats: List<FlatUnit>,
            inflowCashFlows: List<CashFlowEntry>
        ): Long {
            if (occupiedFlats.isEmpty()) return 0L
            return occupiedFlats.sumOf { flat -> computeUnitCollected(flat, inflowCashFlows) }
        }

        fun computeDashboardTotals(
            flats: List<FlatUnit>,
            inflowCashFlows: List<CashFlowEntry>,
            propertyRentTarget: Long = 0L
        ): DashboardTotalsSummary {
            val occupiedFlats = flats.filter { it.flatStatusEnum != FlatStatus.VACANT }

            val residentialFlats = flats.filter { it.unitCategoryEnum == UnitCategory.RESIDENTIAL }
            val residentialOccupied = occupiedFlats.filter { it.unitCategoryEnum == UnitCategory.RESIDENTIAL }
            val residentialMonthlyRent = residentialOccupied.sumOf { it.monthlyRent.coerceAtLeast(0L) }
            val residentialExpected = residentialOccupied.sumOf { computeUnitExpectedTotal(it) }
            val residentialCollected = computeCategoryCollected(residentialOccupied, inflowCashFlows)
            val residentialPending = residentialOccupied.sumOf { it.effectivePendingAmount }
            val residentialPaidCount = residentialOccupied.count { it.isRentSettled }

            val commercialFlats = flats.filter { it.unitCategoryEnum == UnitCategory.COMMERCIAL }
            val commercialOccupied = occupiedFlats.filter { it.unitCategoryEnum == UnitCategory.COMMERCIAL }
            val commercialMonthlyRent = commercialOccupied.sumOf { it.monthlyRent.coerceAtLeast(0L) }
            val commercialExpected = commercialOccupied.sumOf { computeUnitExpectedTotal(it) }
            val commercialCollected = computeCategoryCollected(commercialOccupied, inflowCashFlows)
            val commercialPending = commercialOccupied.sumOf { it.effectivePendingAmount }
            val commercialPaidCount = commercialOccupied.count { it.isRentSettled }

            val totalMonthlyRent = residentialMonthlyRent + commercialMonthlyRent
            val totalExpectedAmount = residentialExpected + commercialExpected
            val totalCollected = residentialCollected + commercialCollected
            val pendingRentTotal = residentialPending + commercialPending
            val paidFlatsCount = residentialPaidCount + commercialPaidCount
            val pendingFlatsCount = occupiedFlats.count { !it.isRentSettled }
            val effectiveRentTarget = if (totalExpectedAmount > 0L) {
                totalExpectedAmount
            } else {
                propertyRentTarget.coerceAtLeast(0L)
            }
            val rentTargetPercent = if (effectiveRentTarget > 0L) {
                ((totalCollected * 100L) / effectiveRentTarget).toInt().coerceIn(0, 100)
            } else 0

            return DashboardTotalsSummary(
                residentialCount = residentialFlats.size,
                residentialOccupiedCount = residentialOccupied.size,
                residentialMonthlyRent = residentialMonthlyRent,
                residentialExpectedAmount = residentialExpected,
                residentialCollected = residentialCollected,
                residentialPending = residentialPending,
                residentialPaidCount = residentialPaidCount,
                commercialCount = commercialFlats.size,
                commercialOccupiedCount = commercialOccupied.size,
                commercialMonthlyRent = commercialMonthlyRent,
                commercialExpectedAmount = commercialExpected,
                commercialCollected = commercialCollected,
                commercialPending = commercialPending,
                commercialPaidCount = commercialPaidCount,
                totalMonthlyRent = totalMonthlyRent,
                totalExpectedAmount = totalExpectedAmount,
                totalCollected = totalCollected,
                pendingRentTotal = pendingRentTotal,
                paidFlatsCount = paidFlatsCount,
                pendingFlatsCount = pendingFlatsCount,
                effectiveRentTarget = effectiveRentTarget,
                rentTargetPercent = rentTargetPercent
            )
        }
    }
}
