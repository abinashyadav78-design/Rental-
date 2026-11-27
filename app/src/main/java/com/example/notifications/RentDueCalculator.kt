package com.example.notifications

import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

const val RENT_DUE_LEAD_DAYS = 3

data class FlatReminderSnapshot(
    val flatId: String,
    val propertyId: String,
    val propertyName: String,
    val flatNumber: String,
    val tenantName: String,
    val tenantPhone: String,
    val monthlyRent: Long,
    val pendingAmount: Long,
    val totalPayableBill: Long,
    val dueDayOfMonth: Int,
    val settledThisCycle: Boolean,
    val upiId: String = ""
) {
    val reminderAmount: Long
        get() = when {
            pendingAmount > 0L -> pendingAmount
            totalPayableBill > 0L -> totalPayableBill
            else -> monthlyRent
        }
}

data class DueReminderMatch(
    val snapshot: FlatReminderSnapshot,
    val dueDateMillis: Long,
    val dueDateLabel: String,
    val cycleKey: String,
    val daysUntilDue: Int
)

object RentDueCalculator {

    private val DAY_NUMBER_REGEX = Regex("""\b([1-9]|[12]\d|3[01])(?:st|nd|rd|th)?\b""")

    fun formatDayOrdinal(day: Int): String {
        val clamped = day.coerceIn(1, 31)
        val suffix = if (clamped in 11..13) {
            "th"
        } else {
            when (clamped % 10) {
                1 -> "st"
                2 -> "nd"
                3 -> "rd"
                else -> "th"
            }
        }
        return "$clamped$suffix"
    }

    fun formatDueLabelForDay(day: Int): String = "Due: ${formatDayOrdinal(day)}"

    fun parseRentDueDay(nextDueLabel: String, defaultDay: Int = 1): Int {
        if (nextDueLabel.isBlank()) return defaultDay.coerceIn(1, 31)
        // Skip year tokens like 2026 by matching 1..31 with optional ordinal suffix
        val match = DAY_NUMBER_REGEX.find(nextDueLabel)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 31)
            ?: defaultDay.coerceIn(1, 31)
    }

    fun isSettledForCurrentCycle(flat: FlatUnit): Boolean {
        return flat.pendingAmount == 0L &&
            flat.dueLabel.startsWith("Settled", ignoreCase = true)
    }

    fun FlatUnit.toReminderSnapshot(propertyName: String, upiId: String): FlatReminderSnapshot? {
        if (flatStatusEnum == FlatStatus.VACANT) return null
        if (monthlyRent <= 0L && pendingAmount <= 0L && totalPayableBill <= 0L) return null
        return FlatReminderSnapshot(
            flatId = id,
            propertyId = propertyId,
            propertyName = propertyName.ifBlank { "My Property" },
            flatNumber = flatNumber,
            tenantName = tenantName.ifBlank { "Tenant" },
            tenantPhone = tenantPhone,
            monthlyRent = monthlyRent,
            pendingAmount = effectivePendingAmount,
            totalPayableBill = totalPayableBill,
            dueDayOfMonth = parseRentDueDay(nextDueLabel),
            settledThisCycle = isSettledForCurrentCycle(this),
            upiId = upiId
        )
    }

    fun computeNextDueCalendar(
        dueDayOfMonth: Int,
        settledThisCycle: Boolean,
        pendingAmount: Long,
        today: Calendar = Calendar.getInstance()
    ): Calendar {
        val targetDay = dueDayOfMonth.coerceIn(1, 31)
        val todayNormalized = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val candidate = (todayNormalized.clone() as Calendar).apply {
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, targetDay.coerceAtMost(maxDay))
        }

        val candidateIsInPast = calendarDayDiff(todayNormalized, candidate) < 0
        val alreadySettledUpcomingInThisMonth = settledThisCycle && pendingAmount == 0L

        if (candidateIsInPast || alreadySettledUpcomingInThisMonth) {
            candidate.add(Calendar.MONTH, 1)
            val maxNextDay = candidate.getActualMaximum(Calendar.DAY_OF_MONTH)
            candidate.set(Calendar.DAY_OF_MONTH, targetDay.coerceAtMost(maxNextDay))
        }

        return candidate
    }

    /**
     * DST-safe calendar day difference: positive when [to] is after [from].
     */
    fun calendarDayDiff(from: Calendar, to: Calendar): Int {
        val utcFrom = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(from.get(Calendar.YEAR), from.get(Calendar.MONTH), from.get(Calendar.DAY_OF_MONTH))
        }
        val utcTo = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(to.get(Calendar.YEAR), to.get(Calendar.MONTH), to.get(Calendar.DAY_OF_MONTH))
        }
        val diffMillis = utcTo.timeInMillis - utcFrom.timeInMillis
        return (diffMillis / 86_400_000L).toInt()
    }

    fun daysUntilDue(
        snapshot: FlatReminderSnapshot,
        today: Calendar = Calendar.getInstance()
    ): Int {
        val nextDue = computeNextDueCalendar(
            dueDayOfMonth = snapshot.dueDayOfMonth,
            settledThisCycle = snapshot.settledThisCycle,
            pendingAmount = snapshot.pendingAmount,
            today = today
        )
        return calendarDayDiff(today, nextDue)
    }

    fun daysUntilDue(
        flat: FlatUnit,
        today: Calendar = Calendar.getInstance()
    ): Int? {
        val snapshot = flat.toReminderSnapshot(propertyName = "", upiId = "") ?: return null
        return daysUntilDue(snapshot, today)
    }

    fun evaluateDueReminders(
        snapshots: List<FlatReminderSnapshot>,
        leadDays: Int = RENT_DUE_LEAD_DAYS,
        today: Calendar = Calendar.getInstance()
    ): List<DueReminderMatch> {
        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        val cycleFormat = SimpleDateFormat("yyyy-MM", Locale.ENGLISH)

        return snapshots.mapNotNull { snapshot ->
            val nextDue = computeNextDueCalendar(
                dueDayOfMonth = snapshot.dueDayOfMonth,
                settledThisCycle = snapshot.settledThisCycle,
                pendingAmount = snapshot.pendingAmount,
                today = today
            )
            val diff = calendarDayDiff(today, nextDue)
            if (diff == leadDays) {
                DueReminderMatch(
                    snapshot = snapshot,
                    dueDateMillis = nextDue.timeInMillis,
                    dueDateLabel = dateFormat.format(nextDue.time),
                    cycleKey = cycleFormat.format(nextDue.time),
                    daysUntilDue = diff
                )
            } else {
                null
            }
        }
    }

    fun suggestedDueDayInThreeDays(today: Calendar = Calendar.getInstance()): Int {
        val target = (today.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, RENT_DUE_LEAD_DAYS)
        }
        return target.get(Calendar.DAY_OF_MONTH)
    }

    fun formatInrPlain(amount: Long): String {
        val abs = kotlin.math.abs(amount)
        val raw = abs.toString()
        val formatted = if (raw.length <= 3) {
            raw
        } else {
            val lastThree = raw.takeLast(3)
            val rest = raw.dropLast(3)
            val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
            "$groupedRest,$lastThree"
        }
        return if (amount < 0L) "-₹$formatted" else "₹$formatted"
    }
}
