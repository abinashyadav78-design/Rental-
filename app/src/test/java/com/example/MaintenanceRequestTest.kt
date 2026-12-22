package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.model.MaintenanceCategory
import com.example.data.model.MaintenancePriority
import com.example.data.model.MaintenanceRequest
import com.example.data.model.MaintenanceStatus
import com.example.data.model.PropertyConfig
import com.example.ui.ExpenseFilterTab
import com.example.ui.ExpenseSortOrder
import com.example.ui.MaintenanceStatusFilter
import com.example.ui.RentLedgerDashboardData
import com.example.ui.components.AddOrEditMaintenanceSheet
import com.example.ui.components.ResolveMaintenanceSheet
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.ExpensesSubMode
import com.example.ui.theme.RentLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MaintenanceRequestTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleDashboardData(
        requests: List<MaintenanceRequest> = emptyList()
    ): RentLedgerDashboardData {
        val prop = PropertyConfig(id = "prop_default", userId = "test_uid")
        return RentLedgerDashboardData(
            properties = listOf(prop),
            activeProperty = prop,
            flats = emptyList(),
            expenses = emptyList(),
            cashFlows = emptyList(),
            pastTenants = emptyList(),
            availableCycleMonths = listOf(prop.cycleMonth),
            showAllCycles = false,
            occupiedCount = 0,
            vacantCount = 0,
            totalCollected = 0L,
            paidFlatsCount = 0,
            totalExpenses = 0L,
            expenseCount = 0,
            verifiedExpenseCount = 0,
            netBalance = 0L,
            netMarginPercent = 0,
            budgetStatusLabel = "No Spend Yet",
            pendingRentTotal = 0L,
            pendingFlatsCount = 0,
            rentTargetPercent = 0,
            utilitiesTotal = 0L,
            maintenanceTotal = 0L,
            staffTotal = 0L,
            miscTotal = 0L,
            readyToSendCount = 0,
            sentAndPaidCount = 0,
            failedCount = 0,
            maintenanceRequests = requests,
            openMaintenanceCount = requests.count { it.statusEnum == MaintenanceStatus.OPEN },
            inProgressMaintenanceCount = requests.count { it.statusEnum == MaintenanceStatus.IN_PROGRESS },
            resolvedMaintenanceCount = requests.count { it.statusEnum == MaintenanceStatus.RESOLVED }
        )
    }

    @Test
    fun `maintenance enums map safely with fallback defaults`() {
        assertEquals(MaintenanceCategory.PLUMBING, MaintenanceCategory.fromRaw("PLUMBING"))
        assertEquals(MaintenanceCategory.ELECTRICAL, MaintenanceCategory.fromRaw("ELECTRICAL"))
        assertEquals(MaintenanceCategory.GENERAL, MaintenanceCategory.fromRaw("UNKNOWN"))

        assertEquals(MaintenanceStatus.OPEN, MaintenanceStatus.fromRaw("OPEN"))
        assertEquals(MaintenanceStatus.IN_PROGRESS, MaintenanceStatus.fromRaw("IN_PROGRESS"))
        assertEquals(MaintenanceStatus.RESOLVED, MaintenanceStatus.fromRaw("RESOLVED"))
        assertEquals(MaintenanceStatus.OPEN, MaintenanceStatus.fromRaw("INVALID"))

        val req = MaintenanceRequest(
            title = "Main breaker check",
            category = MaintenanceCategory.ELECTRICAL.name,
            status = MaintenanceStatus.RESOLVED.name
        )
        assertTrue(req.isResolved)
        assertEquals(MaintenanceCategory.ELECTRICAL, req.categoryEnum)
    }

    @Test
    fun `expenses screen switches to repairs mode showing empty state and log CTA`() {
        var subMode by mutableStateOf(ExpensesSubMode.EXPENSES)
        var logClicked = false
        val data = sampleDashboardData()

        composeTestRule.setContent {
            RentLedgerTheme {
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
                    subMode = subMode,
                    onSubModeChange = { subMode = it },
                    onOpenAddMaintenance = { logClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("expenses_mode_repairs").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("expenses_list")
            .performScrollToNode(hasText("No maintenance requests logged yet"))
        composeTestRule.onNodeWithText("No maintenance requests logged yet").assertIsDisplayed()

        composeTestRule.onNodeWithTag("expenses_list")
            .performScrollToNode(hasText("Log Maintenance Request"))
        composeTestRule.onNodeWithTag("log_maintenance_button").performClick()
        assertTrue(logClicked)
    }

    @Test
    fun `repairs list filters plumbing and electrical tickets and triggers status actions`() {
        val plumbingTicket = MaintenanceRequest(
            id = "req_plumb",
            propertyId = "prop_default",
            unitLabel = "Flat 101",
            title = "Kitchen sink pipe leak",
            category = MaintenanceCategory.PLUMBING.name,
            priority = MaintenancePriority.HIGH.name,
            status = MaintenanceStatus.OPEN.name,
            assignedVendor = "Ramesh Plumber",
            estimatedCost = 1200L,
            reportedDateLabel = "15 May 2026",
            sortOrderMillis = 200L
        )
        val electricalTicket = MaintenanceRequest(
            id = "req_elec",
            propertyId = "prop_default",
            unitLabel = "Common Area",
            title = "Corridor MCB tripping",
            category = MaintenanceCategory.ELECTRICAL.name,
            priority = MaintenancePriority.URGENT.name,
            status = MaintenanceStatus.IN_PROGRESS.name,
            assignedVendor = "Vikram Electrician",
            estimatedCost = 850L,
            reportedDateLabel = "14 May 2026",
            sortOrderMillis = 100L
        )
        val data = sampleDashboardData(listOf(plumbingTicket, electricalTicket))

        var statusFilter by mutableStateOf(MaintenanceStatusFilter.ACTIVE)
        var categoryFilter by mutableStateOf<MaintenanceCategory?>(null)
        var startedId = ""
        var resolveTargetId = ""

        composeTestRule.setContent {
            RentLedgerTheme {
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
                    subMode = ExpensesSubMode.REPAIRS,
                    maintenanceStatusFilter = statusFilter,
                    maintenanceCategoryFilter = categoryFilter,
                    onMaintenanceStatusFilterChange = { statusFilter = it },
                    onMaintenanceCategoryFilterChange = { categoryFilter = it },
                    onStartMaintenance = { startedId = it.id },
                    onOpenResolveMaintenance = { resolveTargetId = it.id }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Filter to Electrical only -> hides Plumbing ticket, keeps Electrical ticket
        composeTestRule.onNodeWithTag("expenses_list")
            .performScrollToNode(hasTestTag("maintenance_category_filter_electrical"))
        composeTestRule.onNodeWithTag("maintenance_category_filter_electrical").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("expenses_list")
            .performScrollToNode(hasText("Corridor MCB tripping"))
        composeTestRule.onNodeWithText("Corridor MCB tripping").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kitchen sink pipe leak").assertDoesNotExist()

        // Mark Electrical ticket as resolved
        composeTestRule.onNodeWithTag("expenses_list")
            .performScrollToNode(hasTestTag("resolve_repair_req_elec"))
        composeTestRule.onNodeWithTag("resolve_repair_req_elec").performClick()
        assertEquals("req_elec", resolveTargetId)

        // Switch to Plumbing -> triggers Start Work on Open ticket
        composeTestRule.onNodeWithTag("expenses_list")
            .performScrollToNode(hasTestTag("maintenance_category_filter_plumbing"))
        composeTestRule.onNodeWithTag("maintenance_category_filter_plumbing").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("expenses_list")
            .performScrollToNode(hasText("Kitchen sink pipe leak"))
        composeTestRule.onNodeWithTag("expenses_list")
            .performScrollToNode(hasTestTag("start_repair_req_plumb"))
        composeTestRule.onNodeWithTag("start_repair_req_plumb").performClick()
        assertEquals("req_plumb", startedId)
    }

    @Test
    fun `add maintenance modal captures electrical ticket fields and invokes save`() {
        var savedTitle = ""
        var savedCategory: MaintenanceCategory? = null
        var savedPriority: MaintenancePriority? = null
        var savedVendor = ""
        var savedCost = -1L

        composeTestRule.setContent {
            RentLedgerTheme {
                AddOrEditMaintenanceSheet(
                    editingRequest = null,
                    flats = emptyList(),
                    onDismiss = {},
                    onSaveRequest = { _, _, title, _, category, priority, vendor, cost ->
                        savedTitle = title
                        savedCategory = category
                        savedPriority = priority
                        savedVendor = vendor
                        savedCost = cost
                    },
                    onUpdateRequest = { _, _, _, _, _, _, _, _, _ -> },
                    onDeleteRequest = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("maintenance_category_option_electrical").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("maintenance_priority_option_urgent").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("maintenance_title_input").performScrollTo()
            .performTextInput("Staircase light ballast replacement")
        composeTestRule.onNodeWithTag("maintenance_vendor_input").performScrollTo()
            .performTextInput("Kiran Electricals")
        composeTestRule.onNodeWithTag("maintenance_cost_input").performScrollTo()
            .performTextInput("950")
        composeTestRule.onNodeWithTag("save_maintenance_button").performScrollTo().performClick()

        assertEquals("Staircase light ballast replacement", savedTitle)
        assertEquals(MaintenanceCategory.ELECTRICAL, savedCategory)
        assertEquals(MaintenancePriority.URGENT, savedPriority)
        assertEquals("Kiran Electricals", savedVendor)
        assertEquals(950L, savedCost)
    }

    @Test
    fun `resolve maintenance modal records notes final cost and ledger flag`() {
        val request = MaintenanceRequest(
            id = "req_1",
            unitLabel = "Common Area",
            title = "Water tank float valve leak",
            category = MaintenanceCategory.PLUMBING.name,
            estimatedCost = 600L
        )
        var capturedNotes = ""
        var capturedCost = -1L
        var capturedLogExpense = false

        composeTestRule.setContent {
            RentLedgerTheme {
                ResolveMaintenanceSheet(
                    request = request,
                    onDismiss = {},
                    onConfirmResolve = { notes, cost, logExpense ->
                        capturedNotes = notes
                        capturedCost = cost
                        capturedLogExpense = logExpense
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("resolve_notes_input").performScrollTo()
            .performTextInput("Installed brass float valve")
        composeTestRule.onNodeWithTag("confirm_resolve_maintenance_button").performScrollTo().performClick()

        assertEquals("Installed brass float valve", capturedNotes)
        assertEquals(600L, capturedCost)
        assertTrue(capturedLogExpense)
    }

    @Test
    fun `dashboard maintenance card shows active count and triggers manage action`() {
        val openTicket = MaintenanceRequest(
            id = "req_open",
            unitLabel = "Flat 202",
            title = "Bathroom tap replacement",
            category = MaintenanceCategory.PLUMBING.name,
            status = MaintenanceStatus.OPEN.name
        )
        val data = sampleDashboardData(listOf(openTicket))
        var manageClicked = false
        var addRepairClicked = false

        composeTestRule.setContent {
            RentLedgerTheme {
                DashboardScreen(
                    data = data,
                    onChangeCycleMonth = {},
                    onOpenNewCycleModal = {},
                    onOpenAddExpense = {},
                    onOpenAddFlat = {},
                    onOpenReceiveRent = {},
                    onNavigateToBills = {},
                    onNavigateToExpenses = {},
                    onSendReminder = {},
                    onNotifyAllPending = {},
                    onOpenCashFlowDetail = {},
                    onOpenPropertySettings = {},
                    onNavigateToMaintenance = { manageClicked = true },
                    onOpenAddMaintenance = { addRepairClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("Maintenance & Repairs"))
        composeTestRule.onNodeWithText("1 Open").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bathroom tap replacement").assertDoesNotExist()

        composeTestRule.onNodeWithTag("dashboard_maintenance_accordion_header").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("Bathroom tap replacement"))
        composeTestRule.onNodeWithText("Bathroom tap replacement").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("Manage"))
        composeTestRule.onNodeWithTag("dashboard_view_repairs_button").performClick()
        assertTrue(manageClicked)
        assertFalse(addRepairClicked)

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("Log Repair Request"))
        composeTestRule.onNodeWithTag("dashboard_log_repair_button").performClick()
        assertTrue(addRepairClicked)
    }
}
