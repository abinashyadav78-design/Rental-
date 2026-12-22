package com.example.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

object RentDueBackgroundService {

    const val PERIODIC_WORK_NAME = "rent_due_3_day_reminder_service"
    const val IMMEDIATE_WORK_NAME = "rent_due_immediate_check"

    fun schedulePeriodicChecks(context: Context) {
        if (!RentReminderStore.isServiceEnabled(context) &&
            !RentReminderStore.isOverdueAutoReminderEnabled(context)
        ) {
            cancelPeriodicChecks(context)
            return
        }
        RentDueNotificationHelper.createNotificationChannel(context)
        val request = PeriodicWorkRequestBuilder<RentDueReminderWorker>(
            12L,
            TimeUnit.HOURS
        ).build()

        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelPeriodicChecks(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(PERIODIC_WORK_NAME)
        wm.cancelUniqueWork(IMMEDIATE_WORK_NAME)
    }

    fun runImmediateCheck(context: Context, forceNotify: Boolean = false) {
        RentDueNotificationHelper.createNotificationChannel(context)
        val request = OneTimeWorkRequestBuilder<RentDueReminderWorker>()
            .setInputData(workDataOf(RentDueReminderWorker.KEY_FORCE_NOTIFY to forceNotify))
            .build()

        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            IMMEDIATE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun setEnabledAndSync(context: Context, enabled: Boolean) {
        RentReminderStore.setServiceEnabled(context, enabled)
        if (enabled || RentReminderStore.isOverdueAutoReminderEnabled(context)) {
            schedulePeriodicChecks(context)
            runImmediateCheck(context, forceNotify = false)
        } else {
            cancelPeriodicChecks(context)
        }
    }
}
