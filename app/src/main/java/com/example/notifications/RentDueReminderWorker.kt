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
        if (!RentReminderStore.isServiceEnabled(applicationContext)) {
            return Result.success(
                workDataOf(
                    KEY_NOTIFIED_COUNT to 0,
                    KEY_MATCHED_COUNT to 0
                )
            )
        }

        val forceNotify = inputData.getBoolean(KEY_FORCE_NOTIFY, false)
        val snapshots = loadFreshOrCachedSnapshots()
        val evaluation = evaluateAndNotify(
            context = applicationContext,
            snapshots = snapshots,
            today = Calendar.getInstance(),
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
        val cached = RentReminderStore.loadSnapshots(applicationContext)
        return try {
            val uid = Firebase.auth.currentUser?.uid ?: return cached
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
                    upiId = prop?.upiId ?: ""
                )
            }
            if (snapshots.isNotEmpty() || flatsSnap.isEmpty) {
                RentReminderStore.saveSnapshots(applicationContext, snapshots)
            }
            snapshots
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Using cached tenant snapshots in background worker", e)
            cached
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
            val matches = RentDueCalculator.evaluateDueReminders(
                snapshots = snapshots,
                leadDays = RENT_DUE_LEAD_DAYS,
                today = today
            )
            var posted = 0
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
            RentReminderStore.recordLastCheck(context, posted)
            return EvaluationSummary(
                matchedCount = matches.size,
                notifiedCount = posted
            )
        }
    }
}
