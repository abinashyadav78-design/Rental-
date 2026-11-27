package com.example.ui.screens

import com.example.data.model.CashFlowEntry
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class FinancialOverviewPeriod(val label: String, val monthsCount: Int?) {
    THREE_MONTHS("3M", 3),
    SIX_MONTHS("6M", 6),
    ALL_MONTHS("All", null)
}

data class MonthlyFinancialPoint(
    val monthLabel: String,
    val shortLabel: String,
    val rentalIncome: Long,
    val propertyExpenses: Long
) {
    val netCashFlow: Long get() = rentalIncome - propertyExpenses
    val expenseRatioPercent: Int
        get() = if (rentalIncome > 0L) ((propertyExpenses * 100L) / rentalIncome).toInt() else 0
}

data class ExpenseCategoryBreakdown(
    val category: ExpenseCategory,
    val totalAmount: Long,
    val sharePercent: Int
)

data class FinancialOverviewSnapshot(
    val points: List<MonthlyFinancialPoint>,
    val totalIncome: Long,
    val totalExpenses: Long,
    val netCashFlow: Long,
    val marginPercent: Int,
    val categoryBreakdown: List<ExpenseCategoryBreakdown>
) {
    val hasAnyActivity: Boolean get() = totalIncome > 0L || totalExpenses > 0L
}

object FinancialOverviewAggregator {

    private val FULL_MONTH_FORMAT = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)
    private val SHORT_MONTH_FORMAT = SimpleDateFormat("MMM", Locale.ENGLISH)

    fun parseMonthMillis(monthLabel: String): Long? {
        if (monthLabel.isBlank()) return null
        return try {
            FULL_MONTH_FORMAT.parse(monthLabel.trim())?.time
        } catch (_: Exception) {
            null
        }
    }

    fun shortMonthLabel(monthLabel: String): String {
        val parsed = parseMonthMillis(monthLabel) ?: return monthLabel.take(3)
        return SHORT_MONTH_FORMAT.format(Date(parsed))
    }

    fun formatCompactInrAxis(value: Double): String {
        val v = value.toLong()
        val abs = kotlin.math.abs(v)
        val sign = if (v < 0L) "-" else ""
        return when {
            abs >= 10_000_000L -> "$sign₹${String.format(Locale.ENGLISH, "%.1fCr", abs / 10_000_000.0)}"
            abs >= 100_000L -> {
                val lakhs = abs / 100_000.0
                if (abs % 100_000L == 0L) "$sign₹${abs / 100_000L}L"
                else "$sign₹${String.format(Locale.ENGLISH, "%.1fL", lakhs)}"
            }
            abs >= 1_000L -> {
                val k = abs / 1_000.0
                if (abs % 1_000L == 0L) "$sign₹${abs / 1_000L}k"
                else "$sign₹${String.format(Locale.ENGLISH, "%.1fk", k)}"
            }
            else -> "$sign₹$abs"
        }
    }

    fun buildSnapshot(
        allExpenses: List<ExpenseEntry>,
        allCashFlows: List<CashFlowEntry>,
        activeCycleMonth: String,
        activeCycleCollectedRent: Long,
        period: FinancialOverviewPeriod
    ): FinancialOverviewSnapshot {
        val anchorMillis = parseMonthMillis(activeCycleMonth) ?: System.currentTimeMillis()

        // Group inflows by cycleMonth (falling back to activeCycleMonth or sortOrderMillis)
        val incomeByMonth = linkedMapOf<String, Long>()
        allCashFlows.filter { it.inflow && it.amount > 0L }.forEach { cf ->
            val key = resolveCycleKey(cf.cycleMonth, cf.sortOrderMillis, activeCycleMonth)
            incomeByMonth[key] = (incomeByMonth[key] ?: 0L) + cf.amount
        }

        // Ensure active cycle reflects collected rent even if initial flats were saved directly
        if (activeCycleMonth.isNotBlank() && activeCycleCollectedRent > 0L) {
            val currentRecorded = incomeByMonth[activeCycleMonth] ?: 0L
            if (activeCycleCollectedRent > currentRecorded) {
                incomeByMonth[activeCycleMonth] = activeCycleCollectedRent
            }
        }

        // Group expenses by cycleMonth
        val expensesByMonth = linkedMapOf<String, Long>()
        allExpenses.forEach { exp ->
            val key = resolveCycleKey(exp.cycleMonth, exp.sortOrderMillis, activeCycleMonth)
            expensesByMonth[key] = (expensesByMonth[key] ?: 0L) + exp.amount
        }

        val monthCount = period.monthsCount
        val orderedMonths: List<String> = if (monthCount != null) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = anchorMillis
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, -(monthCount - 1))
            }
            buildList {
                repeat(monthCount) {
                    add(FULL_MONTH_FORMAT.format(cal.time))
                    cal.add(Calendar.MONTH, 1)
                }
            }
        } else {
            val allKeys = (incomeByMonth.keys + expensesByMonth.keys + listOf(activeCycleMonth))
                .filter { it.isNotBlank() }
                .distinct()
                .sortedBy { parseMonthMillis(it) ?: Long.MAX_VALUE }
            if (allKeys.size >= 3) {
                allKeys
            } else {
                // Ensure at least 3 months on axis for readability
                val cal = Calendar.getInstance().apply {
                    timeInMillis = anchorMillis
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -2)
                }
                val defaults = buildList {
                    repeat(3) {
                        add(FULL_MONTH_FORMAT.format(cal.time))
                        cal.add(Calendar.MONTH, 1)
                    }
                }
                (defaults + allKeys).distinct().sortedBy { parseMonthMillis(it) ?: Long.MAX_VALUE }
            }
        }

        val points = orderedMonths.map { month ->
            MonthlyFinancialPoint(
                monthLabel = month,
                shortLabel = shortMonthLabel(month),
                rentalIncome = incomeByMonth[month] ?: 0L,
                propertyExpenses = expensesByMonth[month] ?: 0L
            )
        }

        val includedSet = orderedMonths.toSet()
        val scopedExpenses = allExpenses.filter { exp ->
            resolveCycleKey(exp.cycleMonth, exp.sortOrderMillis, activeCycleMonth) in includedSet
        }

        val totalIncome = points.sumOf { it.rentalIncome }
        val totalExpenses = points.sumOf { it.propertyExpenses }
        val netCashFlow = totalIncome - totalExpenses
        val marginPercent = if (totalIncome > 0L) ((netCashFlow * 100L) / totalIncome).toInt() else 0

        val categoryBreakdown = ExpenseCategory.entries.map { cat ->
            val catSum = scopedExpenses.filter { it.categoryEnum == cat }.sumOf { it.amount }
            val share = if (totalExpenses > 0L) ((catSum * 100L) / totalExpenses).toInt() else 0
            ExpenseCategoryBreakdown(
                category = cat,
                totalAmount = catSum,
                sharePercent = share
            )
        }.sortedByDescending { it.totalAmount }

        return FinancialOverviewSnapshot(
            points = points,
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            netCashFlow = netCashFlow,
            marginPercent = marginPercent,
            categoryBreakdown = categoryBreakdown
        )
    }

    private fun resolveCycleKey(
        cycleMonth: String,
        sortOrderMillis: Long,
        fallbackCycle: String
    ): String {
        if (cycleMonth.isNotBlank()) return cycleMonth.trim()
        if (sortOrderMillis > 0L) return FULL_MONTH_FORMAT.format(Date(sortOrderMillis))
        return fallbackCycle
    }
}
