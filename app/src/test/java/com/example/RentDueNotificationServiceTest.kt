package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.notifications.FlatReminderSnapshot
import com.example.notifications.RentDueBackgroundService
import com.example.notifications.RentDueCalculator
import com.example.notifications.RentDueNotificationHelper
import com.example.notifications.RentDueReminderWorker
import com.example.notifications.RentReminderStore
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RentDueNotificationServiceTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        RentReminderStore.clearAll(context)
        RentReminderStore.setServiceEnabled(context, true)
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
    }

    @Test
    fun `calculator matches tenant due in exactly 3 days including month rollover`() {
        // Test 1: Same month (Nov 17 -> Nov 20)
        val nov17 = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 17, 9, 0, 0)
        }
        val flat20th = FlatUnit(
            id = "f1",
            flatNumber = "101",
            tenantName = "Aarav Mehta",
            tenantPhone = "+919876543210",
            status = FlatStatus.PENDING.name,
            monthlyRent = 18000L,
            pendingAmount = 18000L,
            nextDueLabel = "Due: 20th"
        )
        assertEquals(3, RentDueCalculator.daysUntilDue(flat20th, nov17))

        // Settled flat in current month should advance to next month (33 days away)
        val settledNov20 = flat20th.copy(
            status = FlatStatus.PAID.name,
            pendingAmount = 0L,
            dueLabel = "Settled via UPI"
        )
        assertEquals(33, RentDueCalculator.daysUntilDue(settledNov20, nov17))

        // Vacant flat returns null
        val vacant = flat20th.copy(status = FlatStatus.VACANT.name, tenantName = "")
        assertNull(RentDueCalculator.daysUntilDue(vacant, nov17))

        // Test 2: Month rollover (Nov 28 -> Dec 1 is 3 days)
        val nov28 = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 28, 9, 0, 0)
        }
        val flat1stSettled = FlatUnit(
            id = "f2",
            flatNumber = "102",
            tenantName = "Priya Nair",
            status = FlatStatus.PAID.name,
            monthlyRent = 14500L,
            pendingAmount = 0L,
            dueLabel = "Settled via IMPS",
            nextDueLabel = "Next: 01st"
        )
        assertEquals(3, RentDueCalculator.daysUntilDue(flat1stSettled, nov28))
    }

    @Test
    fun `evaluateAndNotify posts local notification 3 days before due date and deduplicates cycle`() {
        val app = context as Application
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val today = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 17, 10, 0, 0)
        }
        val dueIn3DaysSnapshot = FlatReminderSnapshot(
            flatId = "flat_301",
            propertyId = "prop_1",
            propertyName = "Sunrise Residency",
            flatNumber = "301",
            tenantName = "Karan Verma",
            tenantPhone = "9876543210",
            monthlyRent = 22000L,
            pendingAmount = 22000L,
            totalPayableBill = 22000L,
            dueDayOfMonth = 20,
            settledThisCycle = false
        )
        val dueLaterSnapshot = dueIn3DaysSnapshot.copy(
            flatId = "flat_302",
            flatNumber = "302",
            dueDayOfMonth = 25
        )

        val firstRun = RentDueReminderWorker.evaluateAndNotify(
            context = context,
            snapshots = listOf(dueIn3DaysSnapshot, dueLaterSnapshot),
            today = today
        )
        assertEquals(1, firstRun.matchedCount)
        assertEquals(1, firstRun.notifiedCount)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(nm)
        assertEquals(1, shadowNm.size())
        val posted = shadowNm.allNotifications.first()
        val title = posted.extras.getString(android.app.Notification.EXTRA_TITLE) ?: ""
        val text = posted.extras.getString(android.app.Notification.EXTRA_TEXT) ?: ""
        assertTrue(title.contains("3 Days"))
        assertTrue(title.contains("Flat 301"))
        assertTrue(text.contains("Karan Verma"))

        // Second run in the same cycle should deduplicate
        val secondRun = RentDueReminderWorker.evaluateAndNotify(
            context = context,
            snapshots = listOf(dueIn3DaysSnapshot, dueLaterSnapshot),
            today = today
        )
        assertEquals(1, secondRun.matchedCount)
        assertEquals(0, secondRun.notifiedCount)
    }

    @Test
    fun `worker executes background check and respects disabled toggle`() = runTest {
        val app = context as Application
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val threeDaysFromNow = RentDueCalculator.suggestedDueDayInThreeDays()
        RentReminderStore.saveSnapshots(
            context,
            listOf(
                FlatReminderSnapshot(
                    flatId = "flat_auto",
                    propertyId = "prop_default",
                    propertyName = "My Property",
                    flatNumber = "204",
                    tenantName = "Neha Kapoor",
                    tenantPhone = "9988776655",
                    monthlyRent = 16000L,
                    pendingAmount = 16000L,
                    totalPayableBill = 16000L,
                    dueDayOfMonth = threeDaysFromNow,
                    settledThisCycle = false
                )
            )
        )

        val worker = TestListenableWorkerBuilder<RentDueReminderWorker>(context)
            .setInputData(workDataOf(RentDueReminderWorker.KEY_FORCE_NOTIFY to true))
            .build()

        val result = worker.doWork()
        assertTrue(result is ListenableWorker.Result.Success)
        val outData = (result as ListenableWorker.Result.Success).outputData
        assertEquals(1, outData.getInt(RentDueReminderWorker.KEY_NOTIFIED_COUNT, 0))

        // Pause service and verify worker skips notifications
        RentReminderStore.setServiceEnabled(context, false)
        val pausedWorker = TestListenableWorkerBuilder<RentDueReminderWorker>(context)
            .setInputData(workDataOf(RentDueReminderWorker.KEY_FORCE_NOTIFY to true))
            .build()
        val pausedResult = pausedWorker.doWork() as ListenableWorker.Result.Success
        assertEquals(0, pausedResult.outputData.getInt(RentDueReminderWorker.KEY_NOTIFIED_COUNT, -1))
    }

    @Test
    fun `background service schedules and cancels periodic WorkManager job`() {
        RentDueBackgroundService.schedulePeriodicChecks(context)

        val workInfos = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(RentDueBackgroundService.PERIODIC_WORK_NAME)
            .get()
        assertFalse(workInfos.isEmpty())
        assertEquals(WorkInfo.State.ENQUEUED, workInfos.first().state)

        RentDueBackgroundService.cancelPeriodicChecks(context)
        val afterCancel = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWork(RentDueBackgroundService.PERIODIC_WORK_NAME)
            .get()
        assertTrue(afterCancel.all { it.state == WorkInfo.State.CANCELLED })

        RentDueNotificationHelper.createNotificationChannel(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = nm.getNotificationChannel(RentDueNotificationHelper.CHANNEL_ID)
        assertTrue(channel != null)
    }
}
