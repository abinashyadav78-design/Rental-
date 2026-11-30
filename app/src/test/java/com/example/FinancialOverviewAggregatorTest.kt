package com.example

import com.example.data.model.CashFlowEntry
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntry
import com.example.ui.screens.FinancialOverviewAggregator
import com.example.ui.screens.FinancialOverviewPeriod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancialOverviewAggregatorTest {

    @Test
    fun `current month snapshot matches dashboard total collected even when stale inflows exceed it`() {
        val staleCashFlows = listOf(
            // Stale/orphan inflows from removed or vacated flats in active cycle totaling 80,000
            CashFlowEntry(id = "cf1", amount = 50_000L, inflow = true, cycleMonth = "Nov 2026"),
            CashFlowEntry(id = "cf2", amount = 30_000L, inflow = true, cycleMonth = "Nov 2026"),
            // Prior month inflow that must NOT leak into 1M active cycle total
            CashFlowEntry(id = "cf_prev", amount = 42_000L, inflow = true, cycleMonth = "Oct 2026")
        )
        val expenses = listOf(
            ExpenseEntry(id = "e1", category = ExpenseCategory.UTILITIES.name, amount = 7_500L, cycleMonth = "Nov 2026"),
            ExpenseEntry(id = "e_prev", category = ExpenseCategory.STAFF.name, amount = 5_000L, cycleMonth = "Oct 2026")
        )

        val snapshot = FinancialOverviewAggregator.buildSnapshot(
            allExpenses = expenses,
            allCashFlows = staleCashFlows,
            activeCycleMonth = "Nov 2026",
            activeCycleCollectedRent = 35_000L,
            period = FinancialOverviewPeriod.CURRENT_MONTH,
            activeCycleExpenses = 7_500L
        )

        assertEquals(1, snapshot.points.size)
        assertEquals("Nov 2026", snapshot.points.single().monthLabel)
        assertEquals(35_000L, snapshot.totalIncome)
        assertEquals(7_500L, snapshot.totalExpenses)
        assertEquals(27_500L, snapshot.netCashFlow)
        assertEquals(78, snapshot.marginPercent)
        assertTrue(snapshot.hasAnyActivity)
    }

    @Test
    fun `current month snapshot matches dashboard zero collected rent even when stale cash flows exist`() {
        val staleCashFlows = listOf(
            CashFlowEntry(id = "cf1", amount = 25_000L, inflow = true, cycleMonth = "Nov 2026")
        )

        val snapshot = FinancialOverviewAggregator.buildSnapshot(
            allExpenses = emptyList(),
            allCashFlows = staleCashFlows,
            activeCycleMonth = "Nov 2026",
            activeCycleCollectedRent = 0L,
            period = FinancialOverviewPeriod.CURRENT_MONTH,
            activeCycleExpenses = 0L
        )

        assertEquals(0L, snapshot.totalIncome)
        assertEquals(0L, snapshot.totalExpenses)
        assertEquals(0L, snapshot.netCashFlow)
        assertFalse(snapshot.hasAnyActivity)
    }

    @Test
    fun `multi month snapshot keeps active cycle synced with dashboard while preserving historical months`() {
        val cashFlows = listOf(
            CashFlowEntry(id = "cf_sep", amount = 38_000L, inflow = true, cycleMonth = "Sep 2026"),
            CashFlowEntry(id = "cf_oct", amount = 40_000L, inflow = true, cycleMonth = "Oct 2026"),
            // Inflated stale active cycle inflows (65,000) when Dashboard shows 45,000
            CashFlowEntry(id = "cf_nov_1", amount = 45_000L, inflow = true, cycleMonth = "Nov 2026"),
            CashFlowEntry(id = "cf_nov_2", amount = 20_000L, inflow = true, cycleMonth = "Nov 2026")
        )
        val expenses = listOf(
            ExpenseEntry(id = "e_oct", category = ExpenseCategory.UTILITIES.name, amount = 8_000L, cycleMonth = "Oct 2026"),
            ExpenseEntry(id = "e_nov", category = ExpenseCategory.MAINTENANCE.name, amount = 12_000L, cycleMonth = "Nov 2026")
        )

        val snapshot = FinancialOverviewAggregator.buildSnapshot(
            allExpenses = expenses,
            allCashFlows = cashFlows,
            activeCycleMonth = "Nov 2026",
            activeCycleCollectedRent = 45_000L,
            period = FinancialOverviewPeriod.THREE_MONTHS,
            activeCycleExpenses = 12_000L
        )

        assertEquals(3, snapshot.points.size)
        assertEquals(38_000L, snapshot.points[0].rentalIncome)
        assertEquals(40_000L, snapshot.points[1].rentalIncome)
        assertEquals(45_000L, snapshot.points[2].rentalIncome)
        assertEquals(123_000L, snapshot.totalIncome)
        assertEquals(20_000L, snapshot.totalExpenses)
        assertEquals(103_000L, snapshot.netCashFlow)
    }

    @Test
    fun `normalizeMonthLabel handles full month names ISO strings whitespace and blank cycle fallback`() {
        assertEquals("Nov 2026", FinancialOverviewAggregator.normalizeMonthLabel("November 2026"))
        assertEquals("Nov 2026", FinancialOverviewAggregator.normalizeMonthLabel("  nov   2026 "))
        assertEquals("Nov 2026", FinancialOverviewAggregator.normalizeMonthLabel("2026-11"))

        val expenses = listOf(
            // Blank cycleMonth should attribute to active cycle (same rule as RentLedgerViewModel)
            ExpenseEntry(id = "e_blank", category = ExpenseCategory.MISCELLANEOUS.name, amount = 3_000L, cycleMonth = "", sortOrderMillis = 1_700_000_000_000L),
            // Full month name should normalize into "Nov 2026"
            ExpenseEntry(id = "e_full", category = ExpenseCategory.UTILITIES.name, amount = 2_000L, cycleMonth = "November 2026")
        )

        val snapshot = FinancialOverviewAggregator.buildSnapshot(
            allExpenses = expenses,
            allCashFlows = emptyList(),
            activeCycleMonth = "November 2026",
            activeCycleCollectedRent = 50_000L,
            period = FinancialOverviewPeriod.CURRENT_MONTH
        )

        assertEquals("Nov 2026", snapshot.points.single().monthLabel)
        assertEquals(50_000L, snapshot.totalIncome)
        assertEquals(5_000L, snapshot.totalExpenses)
        assertEquals(45_000L, snapshot.netCashFlow)
    }
}
