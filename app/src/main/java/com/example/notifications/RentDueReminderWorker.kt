package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.notifications.RentDueCalculator.toReminderSnapshot
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.Calendar

class RentDueReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        if (!RentReminderStore.isServiceEnabled(applicationContext) &&
            !RentReminderStore.isOverdueAutoReminderEnabled(applicationContext)
        ) {
            return Result.success(
                workDataOf(
                    KEY_NOTIFIED_COUNT to 0,
                    KEY_MATCHED_COUNT to 0
                )
            )
        }

        val forceNotify = inputData.getBoolean(KEY_FORCE_NOTIFY, false)
        val snapshots = loadFreshOrCachedSnapshots()
        val today = Calendar.getInstance()

        val evaluation = evaluateAndNotify(
            context = applicationContext,
            snapshots = snapshots,
            today = today,
            forceNotify = forceNotify
        )

        return Result.success(
            workDataOf(
                KEY_NOTIFIED_COUNT to evaluation.notifiedCount,
                KEY_MATCHED_COUNT to evaluation.matchedCount
            )
        )
    }

    private suspend fun loadFreshOrCachedSnapshots(): List<FlatReminderSnapshot> {
        val firebaseInitialized = runCatching {
            FirebaseApp.getApps(applicationContext).isNotEmpty()
        }.getOrDefault(false)

        if (!firebaseInitialized) {
            // Pure local unit-test environment (no FirebaseApp initialized)
            return if (RentReminderStore.getOwnerUserId(applicationContext).isBlank()) {
                RentReminderStore.loadSnapshots(applicationContext)
            } else {
                emptyList()
            }
        }

        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (uid.isNullOrBlank()) {
            // User is signed out: never fire notifications from a previous account's cache
            RentReminderStore.clearAll(applicationContext)
            RentDueNotificationHelper.cancelAllNotifications(applicationContext)
            return emptyList()
        }

        val switchedOwner = RentReminderStore.ensureActiveUser(applicationContext, uid)
        if (switchedOwner) {
            RentDueNotificationHelper.cancelAllNotifications(applicationContext)
        }
        val cachedForCurrentUser = if (!switchedOwner && RentReminderStore.getOwnerUserId(applicationContext) == uid) {
            RentReminderStore.loadSnapshots(applicationContext)
        } else {
            emptyList()
        }

        return try {
            val dbId = applicationContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(dbId)

            val propSnap = db.collection("users").document(uid).collection("properties").get().await()
            val propsById = propSnap.documents.mapNotNull { doc ->
                doc.toObject(PropertyConfig::class.java)?.let { it.id to it }
            }.toMap()

            val flatsSnap = db.collection("users").document(uid).collection("flats").get().await()
            val snapshots = flatsSnap.documents.mapNotNull { doc ->
                val flat = doc.toObject(FlatUnit::class.java) ?: return@mapNotNull null
                val prop = propsById[flat.propertyId]
                flat.toReminderSnapshot(
                    propertyName = prop?.name ?: "My Property",
                    upiId = prop?.upiId ?: "",
                    cycleMonth = prop?.cycleMonth ?: ""
                )
            }
            if (snapshots.isNotEmpty() || flatsSnap.isEmpty) {
                RentReminderStore.saveSnapshots(applicationContext, snapshots, ownerUserId = uid)
            }
            snapshots
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Using cached tenant snapshots for active user in background worker", e)
            cachedForCurrentUser
        }
    }

    data class EvaluationSummary(
        val matchedCount: Int,
        val notifiedCount: Int
    )

    companion object {
        private const val TAG = "RentDueReminderWorker"
        const val KEY_FORCE_NOTIFY = "force_notify"
        const val KEY_NOTIFIED_COUNT = "notified_count"
        const val KEY_MATCHED_COUNT = "matched_count"

        fun evaluateAndNotify(
            context: Context,
            snapshots: List<FlatReminderSnapshot>,
            today: Calendar = Calendar.getInstance(),
            forceNotify: Boolean = false
        ): EvaluationSummary {
            var totalMatched = 0
            var posted = 0

            // Dismiss any lingering rent notifications for flats that are now paid/settled
            snapshots.forEach { snap ->
                if (snap.settledThisCycle || snap.pendingAmount <= 0L) {
                    RentDueNotificationHelper.cancelFlatReminderNotifications(context, snap.flatId, today)
                }
            }

            if (RentReminderStore.isServiceEnabled(context)) {
                val matches = RentDueCalculator.evaluateDueReminders(
                    snapshots = snapshots,
                    leadDays = RENT_DUE_LEAD_DAYS,
                    today = today
                )
                totalMatched += matches.size
                matches.forEach { match ->
                    val alreadyNotified = RentReminderStore.hasNotifiedForCycle(
                        context = context,
                        flatId = match.snapshot.flatId,
                        cycleKey = match.cycleKey
                    )
                    if (forceNotify || !alreadyNotified) {
                        val sent = RentDueNotificationHelper.postRentDueReminderNotification(context, match)
                        if (sent) {
                            RentReminderStore.markNotifiedForCycle(
                                context = context,
                                flatId = match.snapshot.flatId,
                                cycleKey = match.cycleKey
                            )
                            posted++
                        }
                    }
                }
            }

            if (RentReminderStore.isOverdueAutoReminderEnabled(context)) {
                val preferredChannel = RentReminderStore.getPreferredAutoReminderChannel(context)
                val overdueMatches = RentDueCalculator.evaluateOverdueReminders(
                    snapshots = snapshots,
                    today = today
                )
                totalMatched += overdueMatches.size
                overdueMatches.forEach { overdueMatch ->
                    val alreadyNotified = RentReminderStore.hasNotifiedForCycle(
                        context = context,
                        flatId = overdueMatch.snapshot.flatId,
                        cycleKey = overdueMatch.cycleKey
                    )
                    val alreadySent = RentReminderStore.hasOverdueSentForCycle(
                        context = context,
                        flatId = overdueMatch.snapshot.flatId,
                        cycleKey = overdueMatch.cycleKey
                    )
                    if (forceNotify || (!alreadyNotified && !alreadySent)) {
                        val sent = RentDueNotificationHelper.postOverdueRentReminderNotification(
                            context = context,
                            match = overdueMatch,
                            preferredChannel = preferredChannel
                        )
                        if (sent) {
                            RentReminderStore.markNotifiedForCycle(
                                context = context,
                                flatId = overdueMatch.snapshot.flatId,
                                cycleKey = overdueMatch.cycleKey
                            )
                            posted++
                        }
                    }
                }
            }

            RentReminderStore.recordLastCheck(context, posted)
            return EvaluationSummary(
                matchedCount = totalMatched,
                notifiedCount = posted
            )
        }
    }
}
