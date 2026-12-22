package com.example

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.robolectric.shadows.ShadowLooper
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
import com.example.data.model.PropertyConfig
import com.example.data.model.PropertyUnitType
import com.example.data.model.UnitCategory
import com.example.ui.DispatchQueueFilter
import com.example.ui.ExpenseFilterTab
import com.example.ui.ExpenseSortOrder
import com.example.ui.RentLedgerDashboardData
import com.example.ui.TenantFilterTab
import com.example.ui.auth.AuthScreenContent
import com.example.ui.components.MainTab
import com.example.ui.components.RentLedgerBottomBar
import com.example.ui.components.RentLedgerTopBar
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.ui.screens.BillsWhatsAppScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.ExpensesSubMode
import com.example.ui.screens.FinancialOverviewScreen
import com.example.ui.screens.FirstPropertyOnboardingScreen
import com.example.ui.screens.TenantsScreen
import com.example.ui.theme.RentLedgerTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h892dp-xhdpi")
class LandingPageScreenshotGeneratorTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun demoProperty(): PropertyConfig = PropertyConfig(
        id = "prop_sri_sai",
        userId = "owner_demo",
        name = "Sri Sai Residency & Arcade",
        subTitle = "Jubilee Hills, Hyderabad",
        address = "Plot 42, Road No. 12, Jubilee Hills, Hyderabad",
        cycleMonth = "May 2026",
        monthlyBudget = 45000L,
        rentTarget = 168000L,
        unitAlertThreshold = 250L,
        upiId = "srisairesidency@okaxis",
        electricityBoardId = "TGSPDCL",
        electricityState = "Telangana",
        propertyUnitType = PropertyUnitType.BOTH.name
    )

    private fun demoFlats(): List<FlatUnit> = listOf(
        FlatUnit(
            id = "flat_101",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            flatNumber = "101",
            unitSubtitle = "2BHK • Floor 1",
            unitCategory = UnitCategory.RESIDENTIAL.name,
            tenantName = "Ananya Reddy",
            tenantPhone = "9848011223",
            status = FlatStatus.PAID.name,
            monthlyRent = 22000L,
            waterBillAmount = 400L,
            electricityBillAmount = 1850L,
            unitsConsumed = 212L,
            commonElectricityAmount = 350L,
            depositHeld = 44000L,
            pendingAmount = 0L,
            dueLabel = "Paid via UPI",
            billDispatchStatus = BillDispatchStatus.PAID.name,
            billStatusDetail = "Settled • UPI Auto-Sync",
            idVerified = true,
            aadhaarNumber = "XXXX-XXXX-4821",
            rentalAgreementName = "Flat101_Agreement_50Bond.pdf"
        ),
        FlatUnit(
            id = "flat_102",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            flatNumber = "102",
            unitSubtitle = "3BHK • Floor 1",
            unitCategory = UnitCategory.RESIDENTIAL.name,
            tenantName = "Vikramaditya Nair",
            tenantPhone = "9848044556",
            status = FlatStatus.PENDING.name,
            monthlyRent = 28000L,
            waterBillAmount = 500L,
            electricityBillAmount = 2420L,
            unitsConsumed = 268L,
            commonElectricityAmount = 350L,
            depositHeld = 56000L,
            pendingAmount = 28850L,
            dueLabel = "Due 5 May",
            billDispatchStatus = BillDispatchStatus.PENDING_SEND.name,
            billStatusDetail = "Ready to send",
            idVerified = true,
            aadhaarNumber = "XXXX-XXXX-9104"
        ),
        FlatUnit(
            id = "flat_201",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            flatNumber = "201",
            unitSubtitle = "2BHK • Floor 2",
            unitCategory = UnitCategory.RESIDENTIAL.name,
            tenantName = "Priya Deshmukh",
            tenantPhone = "9848077889",
            status = FlatStatus.PAID.name,
            monthlyRent = 24000L,
            waterBillAmount = 400L,
            electricityBillAmount = 1620L,
            unitsConsumed = 190L,
            commonElectricityAmount = 350L,
            depositHeld = 48000L,
            pendingAmount = 0L,
            dueLabel = "Paid via UPI",
            billDispatchStatus = BillDispatchStatus.PAID.name,
            billStatusDetail = "Settled • UPI Auto-Sync",
            idVerified = true,
            aadhaarNumber = "XXXX-XXXX-3372"
        ),
        FlatUnit(
            id = "shop_g01",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            flatNumber = "G-01",
            unitSubtitle = "Corner Pharmacy",
            unitCategory = UnitCategory.COMMERCIAL.name,
            tenantName = "MedPlus Wellness",
            tenantPhone = "9848099001",
            status = FlatStatus.PAID.name,
            monthlyRent = 48000L,
            waterBillAmount = 600L,
            electricityBillAmount = 6400L,
            unitsConsumed = 580L,
            commonElectricityAmount = 0L,
            depositHeld = 150000L,
            pendingAmount = 0L,
            dueLabel = "Paid via UPI",
            billDispatchStatus = BillDispatchStatus.PAID.name,
            billStatusDetail = "Settled • UPI Auto-Sync",
            idVerified = true
        ),
        FlatUnit(
            id = "shop_g02",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            flatNumber = "G-02",
            unitSubtitle = "Artisan Bakery",
            unitCategory = UnitCategory.COMMERCIAL.name,
            tenantName = "Deccan Bakehouse",
            tenantPhone = "9848099002",
            status = FlatStatus.PENDING.name,
            monthlyRent = 36000L,
            waterBillAmount = 500L,
            electricityBillAmount = 4150L,
            unitsConsumed = 390L,
            commonElectricityAmount = 0L,
            depositHeld = 100000L,
            pendingAmount = 36500L,
            dueLabel = "Due 5 May",
            billDispatchStatus = BillDispatchStatus.DELIVERED.name,
            billStatusDetail = "Delivered on WhatsApp",
            idVerified = true
        )
    )

    private fun demoExpenses(): List<ExpenseEntry> = listOf(
        ExpenseEntry(
            id = "exp_1",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "TGSPDCL Common Area & Lift Meter",
            vendorName = "TGSPDCL Hyderabad",
            tagLabel = "Auto-Scanned",
            category = ExpenseCategory.UTILITIES.name,
            amount = 8450L,
            dateLabel = "04 May 2026",
            sortOrderMillis = 1777900000000L,
            paymentMode = "UPI",
            statusBadge = "Verified",
            cycleMonth = "May 2026",
            receiptVerified = true,
            attachmentName = "TGSPDCL_May2026.jpg"
        ),
        ExpenseEntry(
            id = "exp_2",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "Watchman & Housekeeping Salary",
            vendorName = "Ramesh & Team",
            tagLabel = "Monthly Staff",
            category = ExpenseCategory.STAFF.name,
            amount = 14500L,
            dateLabel = "02 May 2026",
            sortOrderMillis = 1777700000000L,
            paymentMode = "UPI",
            statusBadge = "Verified",
            cycleMonth = "May 2026",
            receiptVerified = true
        ),
        ExpenseEntry(
            id = "exp_3",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "Borewell Motor Servicing & Valve",
            vendorName = "Sri Balaji Borewells",
            tagLabel = "Receipt Saved",
            category = ExpenseCategory.MAINTENANCE.name,
            amount = 5200L,
            dateLabel = "06 May 2026",
            sortOrderMillis = 1778000000000L,
            paymentMode = "UPI",
            statusBadge = "Verified",
            cycleMonth = "May 2026",
            receiptVerified = true,
            attachmentName = "Motor_Bill_May.jpg"
        ),
        ExpenseEntry(
            id = "exp_4",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "Municipal Water Tanker Supply",
            vendorName = "HMWSSB Tanker",
            category = ExpenseCategory.UTILITIES.name,
            amount = 3600L,
            dateLabel = "14 Apr 2026",
            sortOrderMillis = 1776100000000L,
            cycleMonth = "Apr 2026",
            receiptVerified = true
        ),
        ExpenseEntry(
            id = "exp_5",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "Watchman & Cleaning Staff",
            vendorName = "Ramesh & Team",
            category = ExpenseCategory.STAFF.name,
            amount = 14500L,
            dateLabel = "02 Apr 2026",
            sortOrderMillis = 1775100000000L,
            cycleMonth = "Apr 2026",
            receiptVerified = true
        ),
        ExpenseEntry(
            id = "exp_6",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "Lift AMC & Generator Service",
            vendorName = "Kone Elevators",
            category = ExpenseCategory.MAINTENANCE.name,
            amount = 9800L,
            dateLabel = "10 Mar 2026",
            sortOrderMillis = 1773100000000L,
            cycleMonth = "Mar 2026",
            receiptVerified = true
        ),
        ExpenseEntry(
            id = "exp_7",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "Watchman & Common Electricity",
            vendorName = "TGSPDCL & Staff",
            category = ExpenseCategory.UTILITIES.name,
            amount = 21200L,
            dateLabel = "05 Mar 2026",
            sortOrderMillis = 1772700000000L,
            cycleMonth = "Mar 2026",
            receiptVerified = true
        )
    )

    private fun demoCashFlows(): List<CashFlowEntry> = listOf(
        CashFlowEntry(
            id = "cf_1",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "Shop G-01 • MedPlus Wellness",
            categoryBadge = "UPI Auto-Sync",
            timeLabel = "03 May • 10:18 AM",
            amount = 48600L,
            inflow = true,
            proofLabel = "UTR 6123984012",
            sortOrderMillis = 1777800000000L,
            cycleMonth = "May 2026"
        ),
        CashFlowEntry(
            id = "cf_2",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "Flat 201 • Priya Deshmukh",
            categoryBadge = "UPI Auto-Sync",
            timeLabel = "04 May • 09:42 AM",
            amount = 24750L,
            inflow = true,
            proofLabel = "UTR 6124112983",
            sortOrderMillis = 1777890000000L,
            cycleMonth = "May 2026"
        ),
        CashFlowEntry(
            id = "cf_3",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "Flat 101 • Ananya Reddy",
            categoryBadge = "UPI Auto-Sync",
            timeLabel = "05 May • 08:15 AM",
            amount = 22750L,
            inflow = true,
            proofLabel = "UTR 6125089241",
            sortOrderMillis = 1777960000000L,
            cycleMonth = "May 2026"
        ),
        CashFlowEntry(
            id = "cf_apr",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "April Rent Settlement Total",
            categoryBadge = "5 of 5 Units",
            timeLabel = "06 Apr",
            amount = 161450L,
            inflow = true,
            proofLabel = "All Verified",
            sortOrderMillis = 1775400000000L,
            cycleMonth = "Apr 2026"
        ),
        CashFlowEntry(
            id = "cf_mar",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            title = "March Rent Settlement Total",
            categoryBadge = "5 of 5 Units",
            timeLabel = "05 Mar",
            amount = 158900L,
            inflow = true,
            proofLabel = "All Verified",
            sortOrderMillis = 1772700000000L,
            cycleMonth = "Mar 2026"
        )
    )

    private fun demoMaintenance(): List<MaintenanceRequest> = listOf(
        MaintenanceRequest(
            id = "mr_1",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            flatId = "flat_102",
            unitLabel = "Flat 102 • Vikramaditya Nair",
            title = "Master Bathroom Concealed Tap Leak",
            description = "Concealed diverter washer replacement requested by tenant.",
            category = MaintenanceCategory.PLUMBING.name,
            priority = MaintenancePriority.HIGH.name,
            status = MaintenanceStatus.IN_PROGRESS.name,
            estimatedCost = 1800L,
            reportedDateLabel = "06 May 2026",
            assignedVendor = "Raju Plumbing Works"
        ),
        MaintenanceRequest(
            id = "mr_2",
            propertyId = "prop_sri_sai",
            userId = "owner_demo",
            flatId = "shop_g02",
            unitLabel = "Shop G-02 • Deccan Bakehouse",
            title = "3-Phase MCB Trip Inspection",
            description = "Oven line breaker tripping during peak baking hours.",
            category = MaintenanceCategory.ELECTRICAL.name,
            priority = MaintenancePriority.MEDIUM.name,
            status = MaintenanceStatus.OPEN.name,
            estimatedCost = 1200L,
            reportedDateLabel = "07 May 2026",
            assignedVendor = "Sri Venkateswara Electricals"
        )
    )

    private fun demoDashboardData(): RentLedgerDashboardData {
        val property = demoProperty()
        val flats = demoFlats()
        val allExpenses = demoExpenses()
        val mayExpenses = allExpenses.filter { it.cycleMonth == "May 2026" }
        val allCashFlows = demoCashFlows()
        val mayCashFlows = allCashFlows.filter { it.cycleMonth == "May 2026" }
        val totalCollected = 96100L
        val totalMayExpenses = mayExpenses.sumOf { it.amount }
        val pendingTotal = flats.sumOf { it.pendingAmount }
        return RentLedgerDashboardData(
            properties = listOf(property),
            activeProperty = property,
            flats = flats,
            expenses = mayExpenses,
            cashFlows = mayCashFlows,
            pastTenants = emptyList(),
            availableCycleMonths = listOf("May 2026", "Apr 2026", "Mar 2026"),
            showAllCycles = false,
            occupiedCount = 5,
            vacantCount = 0,
            totalCollected = totalCollected,
            paidFlatsCount = 3,
            totalExpenses = totalMayExpenses,
            expenseCount = mayExpenses.size,
            verifiedExpenseCount = mayExpenses.size,
            netBalance = totalCollected - totalMayExpenses,
            netMarginPercent = 71,
            budgetStatusLabel = "63% of Budget",
            pendingRentTotal = pendingTotal,
            pendingFlatsCount = 2,
            rentTargetPercent = 60,
            utilitiesTotal = 8450L,
            maintenanceTotal = 5200L,
            staffTotal = 14500L,
            miscTotal = 0L,
            readyToSendCount = 1,
            sentAndPaidCount = 4,
            failedCount = 0,
            allPropertyExpenses = allExpenses,
            allPropertyCashFlows = allCashFlows,
            maintenanceRequests = demoMaintenance(),
            openMaintenanceCount = 1,
            inProgressMaintenanceCount = 1,
            resolvedMaintenanceCount = 3,
            residentialCount = 3,
            residentialOccupiedCount = 3,
            residentialCollected = 47500L,
            residentialPending = 28850L,
            residentialPaidCount = 2,
            commercialCount = 2,
            commercialOccupiedCount = 2,
            commercialCollected = 48600L,
            commercialPending = 36500L,
            commercialPaidCount = 1
        )
    }

    private fun saveScreenshot(
        fileName: String,
        postRenderAction: (() -> Unit)? = null,
        content: @Composable () -> Unit
    ) {
        composeTestRule.mainClock.autoAdvance = false
        composeTestRule.setContent {
            RentLedgerTheme(darkTheme = false) {
                content()
            }
        }
        repeat(4) {
            composeTestRule.mainClock.advanceTimeBy(120)
            ShadowLooper.idleMainLooper()
        }
        postRenderAction?.invoke()
        repeat(6) {
            composeTestRule.mainClock.advanceTimeBy(120)
            ShadowLooper.idleMainLooper()
        }

        val rootView = composeTestRule.activity.window.decorView.rootView
        val width = rootView.width.coerceAtLeast(824)
        val height = rootView.height.coerceAtLeast(1784)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        composeTestRule.runOnUiThread {
            rootView.draw(AndroidCanvas(bitmap))
        }

        val appDir = File(System.getProperty("user.dir") ?: ".")
        val repoRoot = if (appDir.name == "app") appDir.parentFile else appDir
        val outDir = File(repoRoot, "website/screenshots")
        outDir.mkdirs()
        val outFile = File(outDir, fileName)
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        assertTrue(
            "Expected screenshot ${outFile.absolutePath} to be written",
            outFile.exists() && outFile.length() > 10_000L
        )
    }

    @Composable
    private fun FramedAppScaffold(
        data: RentLedgerDashboardData,
        tab: MainTab,
        body: @Composable () -> Unit
    ) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                RentLedgerTopBar(
                    property = data.activeProperty,
                    occupiedCount = data.occupiedCount,
                    vacantCount = data.vacantCount,
                    alertCount = 2,
                    onPropertyClick = {},
                    onNotificationsClick = {},
                    onProfileClick = {}
                )
            },
            bottomBar = {
                RentLedgerBottomBar(
                    currentTab = tab,
                    onTabSelected = {}
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                body()
            }
        }
    }

    @Test
    fun captureDashboardScreen() {
        val data = demoDashboardData()
        saveScreenshot("screen_dashboard.png") {
            FramedAppScaffold(data = data, tab = MainTab.DASHBOARD) {
                DashboardScreen(
                    data = data,
                    onChangeCycleMonth = {},
                    onOpenNewCycleModal = {},
                    onOpenAddExpense = {},
                    onOpenAddFlat = {},
                    onOpenReceiveRent = {},
                    onNavigateToExpenses = {},
                    onSendReminder = {},
                    onNotifyAllPending = {},
                    onOpenCashFlowDetail = {},
                    onOpenPropertySettings = {}
                )
            }
        }
    }

    @Test
    fun captureTenantsScreen() {
        val data = demoDashboardData()
        saveScreenshot("screen_tenants.png") {
            FramedAppScaffold(data = data, tab = MainTab.TENANTS) {
                TenantsScreen(
                    data = data,
                    searchQuery = "",
                    activeFilter = TenantFilterTab.ALL,
                    onSearchQueryChange = {},
                    onFilterChange = {},
                    onSyncPortalNow = {},
                    onOpenReceiveModal = {},
                    onOpenVacateModal = {},
                    onOpenTsspdclModal = {},
                    onOpenAddFlatModal = {},
                    onDeleteFlat = {},
                    onShareBill = {},
                    onSendWhatsApp = {},
                    onOpenPastTenants = {},
                    onOpenStatement = {},
                    onSwitchPropertyClick = {},
                    activeCategory = UnitCategory.RESIDENTIAL
                )
            }
        }
    }

    @Test
    fun captureBillsScreen() {
        val data = demoDashboardData()
        saveScreenshot("screen_bills.png") {
            FramedAppScaffold(data = data, tab = MainTab.BILLS) {
                BillsWhatsAppScreen(
                    data = data,
                    queueFilter = DispatchQueueFilter.ALL,
                    onCycleQueueFilter = {},
                    onOpenNewCycleModal = {},
                    onDispatchBill = { _, _ -> },
                    onOpenTsspdclModal = {},
                    onViewDispatchReceipt = {},
                    overdueAutoReminderEnabled = true,
                    autoSmsPermissionGranted = true
                )
            }
        }
    }

    @Test
    fun captureFinancialOverviewScreen() {
        val data = demoDashboardData()
        saveScreenshot(
            fileName = "screen_overview.png",
            postRenderAction = {
                composeTestRule.onNodeWithText("3M").performClick()
            }
        ) {
            FramedAppScaffold(data = data, tab = MainTab.OVERVIEW) {
                FinancialOverviewScreen(
                    data = data,
                    onOpenRecordRent = {},
                    onOpenAddExpense = {},
                    onNavigateToExpenses = {},
                    onSelectCycleMonth = {}
                )
            }
        }
    }

    @Test
    fun captureExpensesScreen() {
        val data = demoDashboardData()
        saveScreenshot("screen_expenses.png") {
            FramedAppScaffold(data = data, tab = MainTab.EXPENSES) {
                ExpensesScreen(
                    data = data,
                    activeFilter = ExpenseFilterTab.ALL,
                    sortOrder = ExpenseSortOrder.DATE_NEWEST,
                    onFilterChange = {},
                    onCycleSortOrder = {},
                    onChangeCycleMonth = {},
                    onOpenRecordExpense = {},
                    onOpenEditExpense = {},
                    onExportReport = {},
                    onAttachSlip = {}
                )
            }
        }
    }

    @Test
    fun captureRepairsScreen() {
        val data = demoDashboardData()
        saveScreenshot("screen_repairs.png") {
            FramedAppScaffold(data = data, tab = MainTab.EXPENSES) {
                ExpensesScreen(
                    data = data,
                    activeFilter = ExpenseFilterTab.ALL,
                    sortOrder = ExpenseSortOrder.DATE_NEWEST,
                    onFilterChange = {},
                    onCycleSortOrder = {},
                    onChangeCycleMonth = {},
                    onOpenRecordExpense = {},
                    onOpenEditExpense = {},
                    onExportReport = {},
                    onAttachSlip = {},
                    subMode = ExpensesSubMode.REPAIRS
                )
            }
        }
    }

    @Test
    fun captureAuthScreen() {
        saveScreenshot("screen_auth.png") {
            AuthScreenContent(
                isLoading = false,
                errorMessage = null,
                onSignInClick = {}
            )
        }
    }

    @Test
    fun capturePropertySetupScreen() {
        saveScreenshot("screen_property_setup.png") {
            FirstPropertyOnboardingScreen(
                ownerDisplayName = "Ramesh Kumar",
                initialPropertyName = "Sri Sai Residency & Arcade",
                initialSubTitle = "Block A • Main Tower",
                initialAddress = "Jubilee Hills, Hyderabad",
                initialBudgetText = "45000",
                initialRentTargetText = "168000",
                initialUpiId = "srisairesidency@okaxis",
                initialUnitType = PropertyUnitType.BOTH,
                onSaveProperty = { _, _, _, _, _, _, _ -> },
                onSignOut = {}
            )
        }
    }
}
