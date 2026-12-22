package com.example.notifications

import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

const val RENT_DUE_LEAD_DAYS = 3
const val DEFAULT_RENT_DUE_DAY = 5

enum class AutoReminderChannel(val label: String) {
    WHATSAPP("WhatsApp"),
    SMS("Messages")
}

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
    val upiId: String = "",
    val unitPrefix: String = "Flat",
    val cycleMonth: String = "",
    val createdAtMillis: Long = 0L
) {
    val reminderAmount: Long
        get() = when {
            settledThisCycle && pendingAmount <= 0L -> 0L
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

data class OverdueReminderMatch(
    val snapshot: FlatReminderSnapshot,
    val dueDateMillis: Long,
    val dueDateLabel: String,
    val cycleKey: String,
    val daysOverdue: Int
)

object RentDueCalculator {

    private val DAY_NUMBER_REGEX = Regex("""\b(0?[1-9]|[12]\d|3[01])(?:st|nd|rd|th)?\b""")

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
        return flat.isRentSettled
    }

    private val CYCLE_MONTH_YEAR_REGEX = Regex(
        """\b(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\s+(20\d{2})\b""",
        RegexOption.IGNORE_CASE
    )

    private fun parseMonthYearOrNull(raw: String): Pair<Int, Int>? {
        val match = CYCLE_MONTH_YEAR_REGEX.find(raw) ?: return null
        val monthToken = match.groupValues[1].take(3).lowercase(Locale.ENGLISH)
        val year = match.groupValues[2].toIntOrNull() ?: return null
        val monthIndex = when (monthToken) {
            "jan" -> Calendar.JANUARY
            "feb" -> Calendar.FEBRUARY
            "mar" -> Calendar.MARCH
            "apr" -> Calendar.APRIL
            "may" -> Calendar.MAY
            "jun" -> Calendar.JUNE
            "jul" -> Calendar.JULY
            "aug" -> Calendar.AUGUST
            "sep" -> Calendar.SEPTEMBER
            "oct" -> Calendar.OCTOBER
            "nov" -> Calendar.NOVEMBER
            "dec" -> Calendar.DECEMBER
            else -> return null
        }
        return year to monthIndex
    }

    /**
     * Returns true ONLY when an occupied, unsettled tenant has NOT paid by their due date.
     * Freshly generated or upcoming bills whose due date has not passed yet return false.
     */
    fun isPastDueDate(
        flat: FlatUnit,
        cycleMonth: String,
        today: Calendar = Calendar.getInstance()
    ): Boolean {
        if (flat.flatStatusEnum == FlatStatus.VACANT || flat.isRentSettled) return false
        if (flat.dueLabel.contains("Overdue", ignoreCase = true) ||
            flat.nextDueLabel.contains("Overdue", ignoreCase = true)
        ) {
            return true
        }

        val todayNormalized = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // Prefer an explicit cycle month inside dueLabel (e.g. "Dec 2026 Bill Due"), else active cycleMonth, else today
        val (billYear, billMonth) = parseMonthYearOrNull(flat.dueLabel)
            ?: parseMonthYearOrNull(cycleMonth)
            ?: (todayNormalized.get(Calendar.YEAR) to todayNormalized.get(Calendar.MONTH))

        val dueDay = parseRentDueDay(flat.nextDueLabel, defaultDay = 5)
        val dueCalendar = Calendar.getInstance().apply {
            clear()
            set(Calendar.YEAR, billYear)
            set(Calendar.MONTH, billMonth)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, dueDay.coerceAtMost(maxDay))
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        // If today is still on or before the due date, it is a fresh/current bill — not urgent overdue
        if (calendarDayDiff(dueCalendar, todayNormalized) <= 0) {
            return false
        }

        // Guard against newly added/generated bills created after this month's due day (fresh bills)
        val isCurrentCalendarMonth =
            billYear == todayNormalized.get(Calendar.YEAR) &&
                billMonth == todayNormalized.get(Calendar.MONTH)
        if (isCurrentCalendarMonth) {
            val createdMillis = flat.createdAt?.toDate()?.time
            if (createdMillis != null) {
                val createdCal = Calendar.getInstance().apply {
                    timeInMillis = createdMillis
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                if (calendarDayDiff(dueCalendar, createdCal) > 0) {
                    return false
                }
            }
        }

        return true
    }

    fun FlatUnit.toReminderSnapshot(
        propertyName: String,
        upiId: String,
        cycleMonth: String = ""
    ): FlatReminderSnapshot? {
        if (flatStatusEnum == FlatStatus.VACANT) return null
        if (monthlyRent <= 0L && pendingAmount <= 0L && totalPayableBill <= 0L) return null
        return FlatReminderSnapshot(
            flatId = id,
            propertyId = propertyId,
            propertyName = propertyName.ifBlank { "My Property" },
            flatNumber = flatNumber,
            tenantName = tenantName.ifBlank { "Tenant" },
            tenantPhone = tenantPhone.trim().ifBlank { whatsappNumber.trim() },
            monthlyRent = monthlyRent,
            pendingAmount = effectivePendingAmount,
            totalPayableBill = totalPayableBill,
            dueDayOfMonth = parseRentDueDay(nextDueLabel, defaultDay = DEFAULT_RENT_DUE_DAY),
            settledThisCycle = isSettledForCurrentCycle(this),
            upiId = upiId,
            unitPrefix = unitCategoryEnum.unitPrefix,
            cycleMonth = cycleMonth,
            createdAtMillis = createdAt?.toDate()?.time ?: 0L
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
            if (snapshot.settledThisCycle || snapshot.reminderAmount <= 0L) {
                return@mapNotNull null
            }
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

    fun currentOverdueCycleKey(today: Calendar = Calendar.getInstance()): String {
        val cycleFormat = SimpleDateFormat("yyyy-MM", Locale.ENGLISH)
        return "overdue-${cycleFormat.format(today.time)}"
    }

    /**
     * Evaluates occupied, unsettled tenants whose monthly due date (default 5th of the month)
     * has expired (today is past the due day, e.g. 6th or later).
     */
    fun evaluateOverdueReminders(
        snapshots: List<FlatReminderSnapshot>,
        today: Calendar = Calendar.getInstance()
    ): List<OverdueReminderMatch> {
        val todayNormalized = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monthYearFormat = SimpleDateFormat("MMM yyyy", Locale.ENGLISH)
        val cycleKey = currentOverdueCycleKey(todayNormalized)

        return snapshots.mapNotNull { snapshot ->
            if (snapshot.settledThisCycle || snapshot.pendingAmount <= 0L || snapshot.reminderAmount <= 0L) {
                return@mapNotNull null
            }

            // If snapshot explicitly belongs to a future cycle month, it cannot be overdue yet
            val parsedCycle = parseMonthYearOrNull(snapshot.cycleMonth)
            val todayYear = todayNormalized.get(Calendar.YEAR)
            val todayMonth = todayNormalized.get(Calendar.MONTH)
            if (parsedCycle != null) {
                val (cycleYear, cycleMonth) = parsedCycle
                if (cycleYear > todayYear || (cycleYear == todayYear && cycleMonth > todayMonth)) {
                    return@mapNotNull null
                }
            }

            val dueDay = snapshot.dueDayOfMonth.coerceIn(1, 31)
            val dueThisMonth = (todayNormalized.clone() as Calendar).apply {
                val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, dueDay.coerceAtMost(maxDay))
            }
            val daysOverdue = calendarDayDiff(dueThisMonth, todayNormalized)
            if (daysOverdue > 0) {
                // Guard against newly created flats added AFTER this month's due day
                if (snapshot.createdAtMillis > 0L) {
                    val createdCal = Calendar.getInstance().apply {
                        timeInMillis = snapshot.createdAtMillis
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    if (calendarDayDiff(dueThisMonth, createdCal) > 0) {
                        return@mapNotNull null
                    }
                }

                val actualDueDay = dueThisMonth.get(Calendar.DAY_OF_MONTH)
                val cycleLabel = snapshot.cycleMonth.trim().ifBlank {
                    monthYearFormat.format(dueThisMonth.time)
                }
                OverdueReminderMatch(
                    snapshot = snapshot,
                    dueDateMillis = dueThisMonth.timeInMillis,
                    dueDateLabel = "${formatDayOrdinal(actualDueDay)} $cycleLabel",
                    cycleKey = cycleKey,
                    daysOverdue = daysOverdue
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
