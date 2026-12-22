package com.example

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BillDispatchStatus
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.notifications.DiscomSmsAutoSyncStore
import com.example.notifications.FlatReminderSnapshot
import com.example.notifications.PendingAutoUpiPayment
import com.example.notifications.RentDueCalculator
import com.example.notifications.RentDueCalculator.toReminderSnapshot
import com.example.notifications.RentDueNotificationHelper
import com.example.notifications.RentDueReminderWorker
import com.example.notifications.RentReminderStore
import com.example.notifications.TenantUpiSnapshot
import com.example.notifications.TenantUscSnapshot
import com.example.notifications.UpiPaymentAutoSyncStore
import com.example.notifications.UpiPaymentMatcher.toUpiSnapshot
import com.google.firebase.Timestamp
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
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PaidAndNewUserNotificationGuardTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        RentReminderStore.clearAll(context)
        UpiPaymentAutoSyncStore.clearAll(context)
        DiscomSmsAutoSyncStore.clearAll(context)
        RentReminderStore.setServiceEnabled(context, true)
    }

    @Test
    fun paidAndSettledFlats_neverTriggerDueOrOverdueReminders_andHaveZeroReminderAmount() {
        val app = context as Application
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val dec12 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 12, 10, 0, 0)
        }
        val dec17 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 17, 10, 0, 0)
        }

        val paidVariants = listOf(
            FlatUnit(
                id = "flat_paid_upi",
                propertyId = "prop_nandigama",
                flatNumber = "101",
                tenantName = "Ramesh Kumar",
                tenantPhone = "9876543210",
                status = FlatStatus.PAID.name,
                monthlyRent = 12000L,
                pendingAmount = 0L,
                dueLabel = "Paid via UPI",
                nextDueLabel = "Due: 5th"
            ),
            FlatUnit(
                id = "flat_settled_cash",
                propertyId = "prop_nandigama",
                flatNumber = "102",
                tenantName = "Suresh Reddy",
                tenantPhone = "9876543211",
                status = FlatStatus.PAID.name,
                monthlyRent = 15000L,
                pendingAmount = 0L,
                dueLabel = "Settled via Cash",
                nextDueLabel = "Due: 20th"
            ),
            FlatUnit(
                id = "flat_advance",
                propertyId = "prop_nandigama",
                flatNumber = "103",
                tenantName = "Lakshmi Devi",
                tenantPhone = "9876543212",
                status = FlatStatus.ADVANCE.name,
                monthlyRent = 10000L,
                pendingAmount = 0L,
                advanceAmount = 5000L,
                dueLabel = "Covered by Advance",
                nextDueLabel = "Due: 5th"
            ),
            FlatUnit(
                id = "flat_dispatch_paid",
                propertyId = "prop_nandigama",
                flatNumber = "104",
                tenantName = "Kiran Babu",
                tenantPhone = "9876543213",
                status = FlatStatus.PENDING.name,
                monthlyRent = 14000L,
                pendingAmount = 0L,
                billDispatchStatus = BillDispatchStatus.PAID.name,
                dueLabel = "Dec 2026",
                nextDueLabel = "Due: 5th"
            )
        )

        val snapshots = paidVariants.mapNotNull {
            it.toReminderSnapshot(
                propertyName = "Nandigama Rental Property",
                upiId = "owner@upi",
                cycleMonth = "Dec 2026"
            )
        }
        assertEquals(paidVariants.size, snapshots.size)

        snapshots.forEach { snap ->
            assertTrue("Expected ${snap.flatId} to be settledThisCycle", snap.settledThisCycle)
            assertEquals("Expected ${snap.flatId} reminderAmount to be 0", 0L, snap.reminderAmount)
        }

        // Zero overdue reminders on Dec 12 (past 5th) and zero 3-day reminders on Dec 17 (before 20th)
        assertTrue(RentDueCalculator.evaluateOverdueReminders(snapshots, today = dec12).isEmpty())
        assertTrue(RentDueCalculator.evaluateDueReminders(snapshots, today = dec17).isEmpty())

        val eval = RentDueReminderWorker.evaluateAndNotify(
            context = context,
            snapshots = snapshots,
            today = dec12,
            forceNotify = true
        )
        assertEquals(0, eval.matchedCount)
        assertEquals(0, eval.notifiedCount)

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertEquals(0, Shadows.shadowOf(nm).size())
    }

    @Test
    fun newlyAddedTenantAfterDueDay_doesNotImmediatelyTriggerOverdueReminder() {
        val dec12 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 12, 11, 0, 0)
        }
        val createdDec12 = Timestamp(Date(dec12.timeInMillis))
        val newlyAddedFlat = FlatUnit(
            id = "flat_new_101",
            propertyId = "prop_new_user",
            flatNumber = "101",
            tenantName = "Anil Kumar",
            tenantPhone = "9000112233",
            status = FlatStatus.PENDING.name,
            monthlyRent = 11000L,
            pendingAmount = 11000L,
            dueLabel = "Dec 2026 Bill Due",
            nextDueLabel = "Due: 5th",
            createdAt = createdDec12
        )

        val snapshot = newlyAddedFlat.toReminderSnapshot(
            propertyName = "Sunrise Residency",
            upiId = "sunrise@upi",
            cycleMonth = "Dec 2026"
        )!!
        assertTrue(snapshot.createdAtMillis > 0L)
        assertTrue(
            "Newly added tenant created on Dec 12 must not immediately be overdue for Dec 5",
            RentDueCalculator.evaluateOverdueReminders(listOf(snapshot), today = dec12).isEmpty()
        )
    }

    @Test
    fun switchingToNewFirstTimeUser_wipesPreviousUserPropertySnapshotsAcrossAllLocalStores() {
        // User A ("Nandigama Rental Property") previously logged in on this device
        val userA = "uid_user_a_nandigama"
        val userB = "uid_user_b_first_time"

        val staleReminder = FlatReminderSnapshot(
            flatId = "flat_nandigama_101",
            propertyId = "prop_nandigama",
            propertyName = "Nandigama Rental Property",
            flatNumber = "101",
            tenantName = "Ramesh",
            tenantPhone = "9876543210",
            monthlyRent = 12000L,
            pendingAmount = 12000L,
            totalPayableBill = 12000L,
            dueDayOfMonth = 5,
            settledThisCycle = false
        )
        RentReminderStore.saveSnapshots(context, listOf(staleReminder), ownerUserId = userA)

        val staleUpiTenant = TenantUpiSnapshot(
            flatId = "flat_nandigama_101",
            propertyId = "prop_nandigama",
            propertyName = "Nandigama Rental Property",
            flatNumber = "101",
            unitPrefix = "Flat",
            tenantName = "Ramesh",
            tenantUpiId = "ramesh@okicici",
            monthlyRent = 12000L,
            pendingAmount = 12000L,
            cycleMonth = "Dec 2026"
        )
        UpiPaymentAutoSyncStore.saveTenantSnapshots(context, listOf(staleUpiTenant), ownerUserId = userA)
        UpiPaymentAutoSyncStore.enqueueDetectedPayment(
            context = context,
            payment = PendingAutoUpiPayment(
                eventId = "evt_stale_1",
                flatId = "flat_nandigama_101",
                propertyId = "prop_nandigama",
                flatNumber = "101",
                unitPrefix = "Flat",
                tenantName = "Ramesh",
                matchedUpiId = "ramesh@okicici",
                amountInr = 12000L,
                sourceAppLabel = "Google Pay",
                matchReason = "Matched UPI ID",
                detectedAtMillis = 1733990000000L
            ),
            dedupKey = "stale_dedup_1"
        )

        DiscomSmsAutoSyncStore.saveActivePropertyContext(
            context = context,
            propertyId = "prop_nandigama",
            propertyName = "Nandigama Rental Property",
            ownerUserId = userA
        )
        DiscomSmsAutoSyncStore.saveUscSnapshots(
            context = context,
            snapshots = listOf(
                TenantUscSnapshot(
                    flatId = "flat_nandigama_101",
                    propertyId = "prop_nandigama",
                    propertyName = "Nandigama Rental Property",
                    flatNumber = "101",
                    unitPrefix = "Flat",
                    tenantName = "Ramesh",
                    uscNumber = "104528391",
                    discomShortName = "TGSPDCL",
                    cycleMonth = "Dec 2026"
                )
            ),
            ownerUserId = userA
        )

        // Now a brand-new user (User B) registers and logs in on the same device
        assertTrue(RentReminderStore.ensureActiveUser(context, userB))
        assertTrue(UpiPaymentAutoSyncStore.ensureActiveUser(context, userB))
        assertTrue(DiscomSmsAutoSyncStore.ensureActiveUser(context, userB))

        // Verify ZERO stale "Nandigama Rental Property" records remain for User B
        assertEquals(userB, RentReminderStore.getOwnerUserId(context))
        assertTrue(RentReminderStore.loadSnapshots(context).isEmpty())

        assertEquals(userB, UpiPaymentAutoSyncStore.getOwnerUserId(context))
        assertTrue(UpiPaymentAutoSyncStore.getTenantSnapshots(context).isEmpty())
        assertTrue(UpiPaymentAutoSyncStore.getPendingPayments(context).isEmpty())

        assertEquals(userB, DiscomSmsAutoSyncStore.getOwnerUserId(context))
        assertTrue(DiscomSmsAutoSyncStore.getUscSnapshots(context).isEmpty())
        assertEquals("", DiscomSmsAutoSyncStore.getActivePropertyId(context))
        assertFalse(DiscomSmsAutoSyncStore.getActivePropertyName(context).contains("Nandigama"))

        // Calling ensureActiveUser again for the same User B does NOT wipe User B's own data
        assertFalse(RentReminderStore.ensureActiveUser(context, userB))
        assertFalse(UpiPaymentAutoSyncStore.ensureActiveUser(context, userB))
        assertFalse(DiscomSmsAutoSyncStore.ensureActiveUser(context, userB))
    }

    @Test
    fun legacyUnownedBackupCache_isWipedImmediatelyWhenFirstUserLogsIn() {
        // Simulate legacy/backup-restored prefs with NO owner_user_id set
        RentReminderStore.saveSnapshots(
            context,
            listOf(
                FlatReminderSnapshot(
                    flatId = "flat_backup_1",
                    propertyId = "prop_nandigama",
                    propertyName = "Nandigama Rental Property",
                    flatNumber = "201",
                    tenantName = "Old Tenant",
                    tenantPhone = "9999988888",
                    monthlyRent = 10000L,
                    pendingAmount = 10000L,
                    totalPayableBill = 10000L,
                    dueDayOfMonth = 5,
                    settledThisCycle = false
                )
            )
        )
        assertEquals("", RentReminderStore.getOwnerUserId(context))
        assertEquals(1, RentReminderStore.loadSnapshots(context).size)

        // First registered user signs in
        val wiped = RentReminderStore.ensureActiveUser(context, "uid_brand_new_user")
        assertTrue(wiped)
        assertTrue(RentReminderStore.loadSnapshots(context).isEmpty())
        assertEquals("uid_brand_new_user", RentReminderStore.getOwnerUserId(context))
    }

    @Test
    fun alreadyPaidFlat_isExcludedFromUpiAutoSyncSnapshot_andCancelsLingeringNotification() {
        val app = context as Application
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)

        val paidFlat = FlatUnit(
            id = "flat_paid_202",
            propertyId = "prop_1",
            flatNumber = "202",
            tenantName = "Priya Sharma",
            tenantPhone = "9876500000",
            status = FlatStatus.PAID.name,
            monthlyRent = 16000L,
            pendingAmount = 0L,
            dueLabel = "Paid via UPI",
            nextDueLabel = "Due: 5th"
        )
        assertNull(
            "Paid flat must not be cached in UpiPaymentAutoSyncStore for notification re-matching",
            paidFlat.toUpiSnapshot("Nandigama Rental Property", "Dec 2026")
        )

        // Verify an active overdue notification is dismissed when the flat becomes settled
        val dec12 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 12, 10, 0, 0)
        }
        val unpaidSnap = FlatReminderSnapshot(
            flatId = "flat_paid_202",
            propertyId = "prop_1",
            propertyName = "Nandigama Rental Property",
            flatNumber = "202",
            tenantName = "Priya Sharma",
            tenantPhone = "9876500000",
            monthlyRent = 16000L,
            pendingAmount = 16000L,
            totalPayableBill = 16000L,
            dueDayOfMonth = 5,
            settledThisCycle = false
        )
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        RentDueReminderWorker.evaluateAndNotify(context, listOf(unpaidSnap), today = dec12, forceNotify = true)
        assertEquals(1, Shadows.shadowOf(nm).size())

        // Now tenant pays -> evaluateAndNotify must dismiss the overdue notification and post 0 new ones
        val settledSnap = paidFlat.toReminderSnapshot("Nandigama Rental Property", "owner@upi", "Dec 2026")!!
        val afterPay = RentDueReminderWorker.evaluateAndNotify(
            context = context,
            snapshots = listOf(settledSnap),
            today = dec12,
            forceNotify = true
        )
        assertEquals(0, afterPay.matchedCount)
        assertEquals(0, afterPay.notifiedCount)
        assertEquals(0, Shadows.shadowOf(nm).size())
    }
}
