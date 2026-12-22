package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.currentCycleMonthLabel
import com.example.ui.DispatchQueueFilter
import com.example.ui.ExpenseFilterTab
import com.example.ui.ExpenseSortOrder
import com.example.ui.RentLedgerDashboardData
import com.example.ui.TenantFilterTab
import com.example.ui.components.RentLedgerTopBar
import com.example.ui.screens.BillsWhatsAppScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.TenantsScreen
import com.example.ui.theme.RentLedgerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FreshLedgerRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun freshDashboardData(): RentLedgerDashboardData {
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
            failedCount = 0
        )
    }

    @Test
    fun `default models start completely fresh without seeded values`() {
        val prop = PropertyConfig()
        val flat = FlatUnit()

        assertEquals("My Property", prop.name)
        assertEquals("Primary Building", prop.subTitle)
        assertEquals(0L, prop.monthlyBudget)
        assertEquals(0L, prop.rentTarget)
        assertEquals("Not synced yet", prop.lastSyncLabel)
        assertEquals(currentCycleMonthLabel(), prop.cycleMonth)

        assertEquals("", flat.tenantName)
        assertEquals(0L, flat.monthlyRent)
        assertEquals(0L, flat.waterBillAmount)
        assertEquals(0L, flat.totalPayableBill)
    }

    @Test
    fun `dashboard screen displays fresh empty states and triggers add flat`() {
        var addFlatClicked = false
        val data = freshDashboardData()

        composeTestRule.setContent {
            RentLedgerTheme {
                DashboardScreen(
                    data = data,
                    onChangeCycleMonth = {},
                    onOpenNewCycleModal = {},
                    onOpenAddExpense = {},
                    onOpenAddFlat = { addFlatClicked = true },
                    onOpenReceiveRent = {},
                    onNavigateToBills = {},
                    onNavigateToExpenses = {},
                    onSendReminder = {},
                    onNotifyAllPending = {},
                    onOpenCashFlowDetail = {},
                    onOpenPropertySettings = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Primary Building").assertIsDisplayed()
        composeTestRule.onNodeWithText("0 Units • Setup").assertIsDisplayed()
        composeTestRule.onNodeWithText("Fresh Ledger").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("Rent Target: Not configured"))
        composeTestRule.onNodeWithText("Rent Target: Not configured").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("Urgent Collections"))
        composeTestRule.onNodeWithText("No tenants added yet").assertDoesNotExist()
        composeTestRule.onNodeWithTag("dashboard_urgent_accordion_header").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("No tenants added yet"))
        composeTestRule.onNodeWithText("No tenants added yet").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("Add First Flat / Tenant"))
        composeTestRule.onNodeWithTag("dashboard_add_first_flat_button").performClick()
        assertTrue(addFlatClicked)
    }

    @Test
    fun `tenants screen displays empty state without sample tenants`() {
        var addFlatOpened = false
        val data = freshDashboardData()

        composeTestRule.setContent {
            RentLedgerTheme {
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
                    onOpenAddFlatModal = { addFlatOpened = true },
                    onDeleteFlat = {},
                    onShareBill = {},
                    onSendWhatsApp = {},
                    onOpenPastTenants = {},
                    onOpenStatement = {},
                    onSwitchPropertyClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tenants_list")
            .performScrollToNode(hasText("No residential flats yet"))
        composeTestRule.onNodeWithText("No residential flats yet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Add First Flat / Tenant").performClick()
        assertTrue(addFlatOpened)
    }

    @Test
    fun `expenses screen shows no spend yet and unconfigured budget`() {
        val data = freshDashboardData()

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
                    onAttachSlip = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("No Spend Yet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Monthly Budget: Not configured").assertIsDisplayed()
    }

    @Test
    fun `bills whatsapp screen displays auto generate bills button and opens schedule sheet on click`() {
        val data = freshDashboardData()
        var sheetOpened = false

        composeTestRule.setContent {
            RentLedgerTheme {
                BillsWhatsAppScreen(
                    data = data,
                    queueFilter = DispatchQueueFilter.ALL,
                    onCycleQueueFilter = {},
                    onOpenNewCycleModal = {},
                    onSyncAllUscs = {},
                    onDispatchBill = { _, _ -> },
                    onOpenTsspdclModal = {},
                    onViewDispatchReceipt = {},
                    onOpenAutoGenerateSheet = { sheetOpened = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("bills_auto_generate_button")
            .assertIsDisplayed()
            .performClick()
        assertTrue(sheetOpened)
    }

    @Test
    fun `top bar displays fresh setup label when no units exist`() {
        val prop = PropertyConfig(id = "prop_default", userId = "test_uid")
        composeTestRule.setContent {
            RentLedgerTheme {
                RentLedgerTopBar(
                    property = prop,
                    occupiedCount = 0,
                    vacantCount = 0,
                    alertCount = 0,
                    onPropertyClick = {},
                    onNotificationsClick = {},
                    onProfileClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("My Property").assertIsDisplayed()
        composeTestRule.onNodeWithText("No units yet • Tap to setup").assertIsDisplayed()
    }
}
