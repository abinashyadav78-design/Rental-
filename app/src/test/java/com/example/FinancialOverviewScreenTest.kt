package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.CashFlowEntry
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntry
import com.example.data.model.PropertyConfig
import com.example.ui.RentLedgerDashboardData
import com.example.ui.screens.FinancialOverviewAggregator
import com.example.ui.screens.FinancialOverviewPeriod
import com.example.ui.screens.FinancialOverviewScreen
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
class FinancialOverviewScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleDashboardData(
        expenses: List<ExpenseEntry>,
        cashFlows: List<CashFlowEntry>
    ): RentLedgerDashboardData {
        val prop = PropertyConfig(
            id = "prop_1",
            userId = "uid_1",
            name = "Sunrise Residency",
            cycleMonth = "Nov 2026"
        )
        return RentLedgerDashboardData(
            properties = listOf(prop),
            activeProperty = prop,
            flats = emptyList(),
            expenses = expenses,
            cashFlows = cashFlows,
            pastTenants = emptyList(),
            availableCycleMonths = listOf("Nov 2026", "Oct 2026"),
            showAllCycles = false,
            occupiedCount = 2,
            vacantCount = 0,
            totalCollected = 45000L,
            paidFlatsCount = 2,
            totalExpenses = 12000L,
            expenseCount = 1,
            verifiedExpenseCount = 1,
            netBalance = 33000L,
            netMarginPercent = 73,
            budgetStatusLabel = "30% of Budget",
            pendingRentTotal = 0L,
            pendingFlatsCount = 0,
            rentTargetPercent = 100,
            utilitiesTotal = 12000L,
            maintenanceTotal = 0L,
            staffTotal = 0L,
            miscTotal = 0L,
            readyToSendCount = 0,
            sentAndPaidCount = 2,
            failedCount = 0,
            allPropertyExpenses = expenses,
            allPropertyCashFlows = cashFlows
        )
    }

    @Test
    fun `aggregator groups monthly rental income and property expenses accurately`() {
        val expenses = listOf(
            ExpenseEntry(
                id = "e1",
                category = ExpenseCategory.UTILITIES.name,
                amount = 8000L,
                cycleMonth = "Oct 2026"
            ),
            ExpenseEntry(
                id = "e2",
                category = ExpenseCategory.MAINTENANCE.name,
                amount = 12000L,
                cycleMonth = "Nov 2026"
            )
        )
        val cashFlows = listOf(
            CashFlowEntry(
                id = "c1",
                amount = 40000L,
                inflow = true,
                cycleMonth = "Oct 2026"
            ),
            CashFlowEntry(
                id = "c2",
                amount = 45000L,
                inflow = true,
                cycleMonth = "Nov 2026"
            )
        )

        val snapshot = FinancialOverviewAggregator.buildSnapshot(
            allExpenses = expenses,
            allCashFlows = cashFlows,
            activeCycleMonth = "Nov 2026",
            activeCycleCollectedRent = 45000L,
            period = FinancialOverviewPeriod.THREE_MONTHS
        )

        assertTrue(snapshot.hasAnyActivity)
        assertEquals(3, snapshot.points.size)
        assertEquals(85000L, snapshot.totalIncome)
        assertEquals(20000L, snapshot.totalExpenses)
        assertEquals(65000L, snapshot.netCashFlow)
        assertEquals("Oct 2026", snapshot.points[1].monthLabel)
        assertEquals(40000L, snapshot.points[1].rentalIncome)
        assertEquals(8000L, snapshot.points[1].propertyExpenses)
        assertEquals("Nov 2026", snapshot.points[2].monthLabel)
        assertEquals(45000L, snapshot.points[2].rentalIncome)
        assertEquals(12000L, snapshot.points[2].propertyExpenses)
    }

    @Test
    fun `financial overview screen displays empty state when no activity exists`() {
        val prop = PropertyConfig(id = "prop_default", userId = "uid_1", cycleMonth = "Nov 2026")
        val emptyData = RentLedgerDashboardData(
            properties = listOf(prop),
            activeProperty = prop,
            flats = emptyList(),
            expenses = emptyList(),
            cashFlows = emptyList(),
            pastTenants = emptyList(),
            availableCycleMonths = listOf("Nov 2026"),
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

        val snap = FinancialOverviewAggregator.buildSnapshot(
            allExpenses = emptyList(),
            allCashFlows = emptyList(),
            activeCycleMonth = "Nov 2026",
            activeCycleCollectedRent = 0L,
            period = FinancialOverviewPeriod.SIX_MONTHS
        )
        assertFalse(snap.hasAnyActivity)

        composeTestRule.setContent {
            RentLedgerTheme {
                FinancialOverviewScreen(
                    data = emptyData,
                    onOpenRecordRent = {},
                    onOpenAddExpense = {},
                    onNavigateToExpenses = {},
                    onSelectCycleMonth = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Financial Overview").assertIsDisplayed()
        composeTestRule.onNodeWithText("No Data Yet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("financial_overview_list")
            .performScrollToNode(hasText("No income or expenses recorded yet"))
        composeTestRule.onNodeWithText("No income or expenses recorded yet").assertIsDisplayed()
    }

    @Test
    fun `financial overview screen renders Vico charts with monthly data and switches periods`() {
        val data = sampleDashboardData(
            expenses = listOf(
                ExpenseEntry(
                    id = "e1",
                    category = ExpenseCategory.UTILITIES.name,
                    amount = 12000L,
                    cycleMonth = "Nov 2026"
                )
            ),
            cashFlows = listOf(
                CashFlowEntry(
                    id = "c1",
                    amount = 45000L,
                    inflow = true,
                    cycleMonth = "Nov 2026"
                )
            )
        )

        composeTestRule.setContent {
            RentLedgerTheme {
                FinancialOverviewScreen(
                    data = data,
                    onOpenRecordRent = {},
                    onOpenAddExpense = {},
                    onNavigateToExpenses = {},
                    onSelectCycleMonth = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("financial_overview_list")
            .performScrollToNode(hasTestTag("income_expense_chart_card"))
        composeTestRule.onNodeWithTag("vico_income_expense_chart").assertIsDisplayed()

        composeTestRule.onNodeWithTag("financial_overview_list")
            .performScrollToIndex(0)
        composeTestRule.onNodeWithTag("overview_period_3M").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("financial_overview_list")
            .performScrollToNode(hasText("Net Cash Flow Trend"))
        composeTestRule.onNodeWithTag("vico_net_trend_chart").assertIsDisplayed()
    }
}
