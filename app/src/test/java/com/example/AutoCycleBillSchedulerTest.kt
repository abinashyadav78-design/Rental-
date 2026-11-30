package com.example

import com.example.data.model.PropertyConfig
import com.example.notifications.AutoCycleBillScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AutoCycleBillSchedulerTest {

    private fun cal(year: Int, monthZeroBased: Int, day: Int): Calendar =
        Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

    @Test
    fun `manual mode never triggers automatic cycle bill generation`() {
        val prop = PropertyConfig(
            id = "p1",
            cycleMonth = "Oct 2026",
            autoDispatchEnabled = false,
            autoDispatchDay = 1,
            autoDispatchMonth = "Oct 2026"
        )
        val eval = AutoCycleBillScheduler.evaluate(prop, occupiedCount = 4, now = cal(2026, Calendar.NOVEMBER, 5))
        assertFalse(eval.isAutomatic)
        assertFalse(eval.shouldGenerateNow)
        assertTrue(eval.statusSummary.contains("Manual mode"))
    }

    @Test
    fun `automatic mode triggers generation on or after schedule date when current month not yet generated`() {
        val prop = PropertyConfig(
            id = "p1",
            cycleMonth = "Oct 2026",
            autoDispatchEnabled = true,
            autoDispatchDay = 5,
            autoDispatchMonth = "Oct 2026"
        )
        val eval = AutoCycleBillScheduler.evaluate(prop, occupiedCount = 3, now = cal(2026, Calendar.NOVEMBER, 5))
        assertTrue(eval.isAutomatic)
        assertTrue(eval.shouldGenerateNow)
        assertEquals("Nov 2026", eval.targetCycleMonth)
        assertEquals("Nov 5, 2026", eval.nextScheduledDateLabel)
    }

    @Test
    fun `automatic mode waits before schedule date and displays upcoming date in current month`() {
        val prop = PropertyConfig(
            id = "p1",
            cycleMonth = "Oct 2026",
            autoDispatchEnabled = true,
            autoDispatchDay = 10,
            autoDispatchMonth = "Oct 2026"
        )
        val eval = AutoCycleBillScheduler.evaluate(prop, occupiedCount = 3, now = cal(2026, Calendar.NOVEMBER, 3))
        assertTrue(eval.isAutomatic)
        assertFalse(eval.shouldGenerateNow)
        assertEquals("Nov 10, 2026", eval.nextScheduledDateLabel)
    }

    @Test
    fun `automatic mode does not duplicate bills once current month is generated and schedules next month`() {
        val prop = PropertyConfig(
            id = "p1",
            cycleMonth = "Nov 2026",
            autoDispatchEnabled = true,
            autoDispatchDay = 5,
            autoDispatchMonth = "Nov 2026"
        )
        val eval = AutoCycleBillScheduler.evaluate(prop, occupiedCount = 3, now = cal(2026, Calendar.NOVEMBER, 28))
        assertTrue(eval.isAutomatic)
        assertTrue(eval.alreadyGeneratedForCurrentMonth)
        assertFalse(eval.shouldGenerateNow)
        assertEquals("Dec 5, 2026", eval.nextScheduledDateLabel)
    }

    @Test
    fun `schedule day 31 clamps cleanly to last day of short months like February`() {
        val prop = PropertyConfig(
            id = "p1",
            cycleMonth = "Jan 2026",
            autoDispatchEnabled = true,
            autoDispatchDay = 31,
            autoDispatchMonth = "Jan 2026"
        )
        val evalFeb28 = AutoCycleBillScheduler.evaluate(prop, occupiedCount = 2, now = cal(2026, Calendar.FEBRUARY, 28))
        assertEquals(28, evalFeb28.effectiveDayThisMonth)
        assertTrue(evalFeb28.shouldGenerateNow)
        assertEquals("Feb 2026", evalFeb28.targetCycleMonth)

        val propAfterJan = prop.copy(cycleMonth = "Jan 2026", autoDispatchMonth = "Jan 2026")
        val evalJan20 = AutoCycleBillScheduler.evaluate(propAfterJan, occupiedCount = 2, now = cal(2026, Calendar.JANUARY, 20))
        assertFalse(evalJan20.shouldGenerateNow)
        assertEquals("Feb 28, 2026", evalJan20.nextScheduledDateLabel)
    }

    @Test
    fun `automatic mode does not generate when there are zero occupied units`() {
        val prop = PropertyConfig(
            id = "p1",
            cycleMonth = "Oct 2026",
            autoDispatchEnabled = true,
            autoDispatchDay = 1,
            autoDispatchMonth = "Oct 2026"
        )
        val eval = AutoCycleBillScheduler.evaluate(prop, occupiedCount = 0, now = cal(2026, Calendar.NOVEMBER, 5))
        assertFalse(eval.shouldGenerateNow)
    }
}
