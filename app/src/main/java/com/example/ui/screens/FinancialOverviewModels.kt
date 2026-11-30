package com.example.ui.screens

import com.example.data.model.CashFlowEntry
import com.example.data.model.ExpenseCategory
import com.example.data.model.ExpenseEntry
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class FinancialOverviewPeriod(val label: String, val monthsCount: Int?) {
    CURRENT_MONTH("1M", 1),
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

    private val MONTH_PATTERNS = listOf("MMM yyyy", "MMMM yyyy", "yyyy-MM")

    private fun formatFullMonth(millis: Long): String =
        SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date(millis))

    private fun formatShortMonth(millis: Long): String =
        SimpleDateFormat("MMM", Locale.ENGLISH).format(Date(millis))

    fun parseMonthMillis(monthLabel: String): Long? {
        val cleaned = monthLabel.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return null
        for (pattern in MONTH_PATTERNS) {
            try {
                val parser = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
                val parsed = parser.parse(cleaned)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // Try next supported month format
            }
        }
        return null
    }

    fun normalizeMonthLabel(monthLabel: String): String {
        val cleaned = monthLabel.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return ""
        val millis = parseMonthMillis(cleaned) ?: return cleaned
        return formatFullMonth(millis)
    }

    fun shortMonthLabel(monthLabel: String): String {
        val parsed = parseMonthMillis(monthLabel) ?: return monthLabel.trim().take(3)
        return formatShortMonth(parsed)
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
        period: FinancialOverviewPeriod,
        activeCycleExpenses: Long? = null
    ): FinancialOverviewSnapshot {
        val normalizedActiveCycle = normalizeMonthLabel(activeCycleMonth)
        val anchorMillis = parseMonthMillis(normalizedActiveCycle) ?: System.currentTimeMillis()
        val anchorMonthLabel = normalizedActiveCycle.ifBlank { formatFullMonth(anchorMillis) }

        // Group inflows by normalized cycleMonth (falling back to activeCycleMonth to match Dashboard)
        val incomeByMonth = linkedMapOf<String, Long>()
        allCashFlows.filter { it.inflow && it.amount > 0L }.forEach { cf ->
            val key = resolveCycleKey(cf.cycleMonth, cf.sortOrderMillis, anchorMonthLabel)
            if (key.isNotBlank()) {
                incomeByMonth[key] = (incomeByMonth[key] ?: 0L) + cf.amount
            }
        }

        // Always sync the active cycle month with Dashboard's reconciled collected rent
        // so Overview never overcounts stale/vacated inflows or undercounts settled flat rent.
        if (anchorMonthLabel.isNotBlank()) {
            incomeByMonth[anchorMonthLabel] = activeCycleCollectedRent.coerceAtLeast(0L)
        }

        // Group expenses by normalized cycleMonth
        val expensesByMonth = linkedMapOf<String, Long>()
        allExpenses.forEach { exp ->
            val key = resolveCycleKey(exp.cycleMonth, exp.sortOrderMillis, anchorMonthLabel)
            if (key.isNotBlank()) {
                expensesByMonth[key] = (expensesByMonth[key] ?: 0L) + exp.amount
            }
        }

        // Keep active cycle expenses aligned with Dashboard when provided
        if (activeCycleExpenses != null && anchorMonthLabel.isNotBlank()) {
            expensesByMonth[anchorMonthLabel] = activeCycleExpenses.coerceAtLeast(0L)
        }

        val monthCount = period.monthsCount
        val orderedMonths: List<String> = when {
            monthCount == 1 -> listOf(anchorMonthLabel)
            monthCount != null -> {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = anchorMillis
                    set(Calendar.DAY_OF_MONTH, 1)
                    add(Calendar.MONTH, -(monthCount - 1))
                }
                buildList {
                    repeat(monthCount) { idx ->
                        val formatted = formatFullMonth(cal.timeInMillis)
                        add(if (idx == monthCount - 1 && anchorMonthLabel.isNotBlank()) anchorMonthLabel else formatted)
                        cal.add(Calendar.MONTH, 1)
                    }
                }.distinct()
            }
            else -> {
                val allKeys = (incomeByMonth.keys + expensesByMonth.keys + listOf(anchorMonthLabel))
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
                            add(formatFullMonth(cal.timeInMillis))
                            cal.add(Calendar.MONTH, 1)
                        }
                    }
                    (defaults + allKeys).distinct().sortedBy { parseMonthMillis(it) ?: Long.MAX_VALUE }
                }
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
            resolveCycleKey(exp.cycleMonth, exp.sortOrderMillis, anchorMonthLabel) in includedSet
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
        if (cycleMonth.isNotBlank()) return normalizeMonthLabel(cycleMonth)
        if (fallbackCycle.isNotBlank()) return normalizeMonthLabel(fallbackCycle)
        if (sortOrderMillis > 0L) return formatFullMonth(sortOrderMillis)
        return ""
    }
}
