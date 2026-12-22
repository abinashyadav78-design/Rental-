package com.example.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.RentLedgerRepository
import com.example.data.model.FlatStatus
import com.example.data.model.FlatUnit
import com.example.data.model.PropertyConfig
import com.example.data.model.formatOrdinalDay
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AutoCycleBillEvaluation(
    val isAutomatic: Boolean,
    val scheduleDay: Int,
    val effectiveDayThisMonth: Int,
    val targetCycleMonth: String,
    val alreadyGeneratedForCurrentMonth: Boolean,
    val shouldGenerateNow: Boolean,
    val nextScheduledDateLabel: String,
    val statusSummary: String
)

object AutoCycleBillScheduler {

    fun formatCycleMonth(cal: Calendar): String =
        SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(cal.time)

    fun formatDateLabel(cal: Calendar): String =
        SimpleDateFormat("MMM d, yyyy", Locale.ENGLISH).format(cal.time)

    fun effectiveDayForMonth(scheduleDay: Int, cal: Calendar): Int {
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return scheduleDay.coerceIn(1, maxDay)
    }

    fun parseCycleMonthYear(cycleMonth: String): Pair<Int, Int>? {
        val trimmed = cycleMonth.trim()
        if (trimmed.isBlank()) return null
        val patterns = listOf("MMM yyyy", "MMMM yyyy", "yyyy-MM")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.ENGLISH).apply { isLenient = false }
                val date = sdf.parse(trimmed) ?: continue
                val cal = Calendar.getInstance().apply { time = date }
                return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
            } catch (_: Exception) {
                // Try next supported cycle month pattern
            }
        }
        return null
    }

    fun nextCycleMonthLabel(
        currentCycleMonth: String,
        now: Calendar = Calendar.getInstance()
    ): String {
        val parsed = parseCycleMonthYear(currentCycleMonth)
        val baseCal = (now.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (parsed != null) {
                set(Calendar.YEAR, parsed.first)
                set(Calendar.MONTH, parsed.second)
            }
            add(Calendar.MONTH, 1)
        }
        return formatCycleMonth(baseCal)
    }

    fun isCycleAtOrAfter(targetCycleMonth: String, effectiveMonth: String): Boolean {
        val cleanEffective = effectiveMonth.trim()
        if (cleanEffective.isBlank()) return true
        val targetYm = parseCycleMonthYear(targetCycleMonth) ?: return true
        val effYm = parseCycleMonthYear(cleanEffective) ?: return true
        return targetYm.first > effYm.first ||
            (targetYm.first == effYm.first && targetYm.second >= effYm.second)
    }

    fun evaluate(
        property: PropertyConfig,
        occupiedCount: Int,
        now: Calendar = Calendar.getInstance()
    ): AutoCycleBillEvaluation {
        val scheduleDay = property.effectiveAutoDispatchDay
        val currentMonth = formatCycleMonth(now)
        val effectiveDayThisMonth = effectiveDayForMonth(scheduleDay, now)
        val todayDay = now.get(Calendar.DAY_OF_MONTH)

        val alreadyGeneratedCurrentMonth =
            property.cycleMonth.trim().equals(currentMonth, ignoreCase = true) ||
                property.autoDispatchMonth.trim().equals(currentMonth, ignoreCase = true)

        val isAutomatic = property.autoDispatchEnabled
        val shouldGenerateNow =
            isAutomatic &&
                occupiedCount > 0 &&
                todayDay >= effectiveDayThisMonth &&
                !alreadyGeneratedCurrentMonth

        val nextCal = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (alreadyGeneratedCurrentMonth) {
                set(Calendar.DAY_OF_MONTH, 1)
                add(Calendar.MONTH, 1)
                set(Calendar.DAY_OF_MONTH, effectiveDayForMonth(scheduleDay, this))
            } else if (todayDay < effectiveDayThisMonth) {
                set(Calendar.DAY_OF_MONTH, effectiveDayThisMonth)
            }
            // If !alreadyGeneratedCurrentMonth && todayDay >= effectiveDayThisMonth, keep today's date
        }

        val nextDateLabel = formatDateLabel(nextCal)
        val ordinal = formatOrdinalDay(scheduleDay)
        val statusSummary = when {
            !isAutomatic -> "Manual mode — generate bills anytime using Create New Month Bills"
            occupiedCount <= 0 -> "Scheduled for $ordinal of every month • Add occupied tenants to auto-generate"
            shouldGenerateNow -> "Due now — auto-generating $currentMonth bills for $occupiedCount unit(s)"
            alreadyGeneratedCurrentMonth -> "$currentMonth generated • Next auto-bill on $nextDateLabel"
            else -> "Scheduled for $ordinal of month • Next auto-bill on $nextDateLabel"
        }

        return AutoCycleBillEvaluation(
            isAutomatic = isAutomatic,
            scheduleDay = scheduleDay,
            effectiveDayThisMonth = effectiveDayThisMonth,
            targetCycleMonth = currentMonth,
            alreadyGeneratedForCurrentMonth = alreadyGeneratedCurrentMonth,
            shouldGenerateNow = shouldGenerateNow,
            nextScheduledDateLabel = nextDateLabel,
            statusSummary = statusSummary
        )
    }
}

class AutoCycleBillWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val uid = Firebase.auth.currentUser?.uid.orEmpty()
        if (uid.isBlank()) {
            return Result.success()
        }

        return try {
            val databaseId = applicationContext.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val repository = RentLedgerRepository(db)

            val propsSnapshot = db.collection("users")
                .document(uid)
                .collection("properties")
                .get()
                .await()

            val properties = propsSnapshot.documents.mapNotNull { doc ->
                doc.toObject(PropertyConfig::class.java)
            }

            if (properties.isEmpty()) {
                return Result.success()
            }

            val flatsSnapshot = db.collection("users")
                .document(uid)
                .collection("flats")
                .get()
                .await()

            val allFlats = flatsSnapshot.documents.mapNotNull { doc ->
                doc.toObject(FlatUnit::class.java)
            }

            val now = Calendar.getInstance()
            properties.forEach { property ->
                val occupiedFlats = allFlats.filter {
                    it.propertyId == property.id && it.flatStatusEnum != FlatStatus.VACANT
                }
                val hasScheduledRentIncrease = occupiedFlats.any { it.nextMonthRentIncrease > 0L }
                if (!property.autoDispatchEnabled && !hasScheduledRentIncrease) {
                    return@forEach
                }
                val effectiveProperty = if (hasScheduledRentIncrease) {
                    property.copy(autoDispatchEnabled = true)
                } else {
                    property
                }
                val eval = AutoCycleBillScheduler.evaluate(effectiveProperty, occupiedFlats.size, now)
                if (eval.shouldGenerateNow) {
                    val result = repository.generateCycleBills(
                        userId = uid,
                        propertyId = property.id,
                        newCycleMonth = eval.targetCycleMonth,
                        occupiedFlats = occupiedFlats
                    )
                    val count = result.getOrDefault(0)
                    if (count > 0) {
                        var smsSentCount = 0
                        if (AutoBillSmsDispatcher.canSendAutoSms(applicationContext)) {
                            val smsBatch = AutoBillSmsDispatcher.dispatchGeneratedCycleBills(
                                context = applicationContext,
                                property = property,
                                cycleMonth = eval.targetCycleMonth,
                                occupiedFlats = occupiedFlats
                            )
                            smsSentCount = smsBatch.sentFlats.size
                            smsBatch.sentFlats.forEach { (flat, phone) ->
                                if (flat.id.isNotBlank()) {
                                    repository.dispatchBill(
                                        userId = uid,
                                        flatId = flat.id,
                                        channel = "SMS",
                                        detailOverride = "Auto-SMS sent to $phone (${eval.targetCycleMonth})"
                                    )
                                }
                            }
                        }
                        RentDueNotificationHelper.postAutoCycleBillsGeneratedNotification(
                            context = applicationContext,
                            propertyName = property.name,
                            cycleMonth = eval.targetCycleMonth,
                            generatedCount = count,
                            autoSmsSentCount = smsSentCount
                        )
                    }
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object AutoCycleBillBackgroundService {
    const val PERIODIC_WORK_NAME = "auto_cycle_bill_generation_service"

    fun syncWorkSchedule(context: Context, anyPropertyAutomatic: Boolean) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        if (!anyPropertyAutomatic) {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<AutoCycleBillWorker>(
            12L,
            TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
