package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.example.MainActivity
import com.example.R
import java.net.URLEncoder
import java.util.Calendar

object RentDueNotificationHelper {

    const val CHANNEL_ID = "rent_due_reminders"
    const val CHANNEL_UPI_PAYMENTS = "upi_payments_received"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val EXTRA_FLAT_ID = "extra_flat_id"
    const val EXTRA_OPEN_OVERDUE_QUEUE = "extra_open_overdue_queue"
    const val TAB_BILLS = "BILLS"
    const val TAB_DASHBOARD = "DASHBOARD"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val rentChannel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_rent_due_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_rent_due_desc)
            }
            val upiChannel = NotificationChannel(
                CHANNEL_UPI_PAYMENTS,
                context.getString(R.string.notification_channel_upi_received_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_upi_received_desc)
            }
            manager?.createNotificationChannel(rentChannel)
            manager?.createNotificationChannel(upiChannel)
        }
    }

    fun cancelFlatReminderNotifications(
        context: Context,
        flatId: String,
        today: Calendar = Calendar.getInstance()
    ) {
        if (flatId.isBlank()) return
        runCatching {
            val nm = NotificationManagerCompat.from(context.applicationContext)
            nm.cancel(flatId.hashCode())
            val overdueCycleKey = RentDueCalculator.currentOverdueCycleKey(today)
            nm.cancel(("overdue_${flatId}_$overdueCycleKey").hashCode())
        }
    }

    fun cancelAllNotifications(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context.applicationContext).cancelAll()
        }
    }

    fun postUpiPaymentReceivedNotification(
        context: Context,
        payment: PendingAutoUpiPayment
    ): Boolean {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            return false
        }

        val amountFormatted = RentDueCalculator.formatInrPlain(payment.amountInr)
        val unitLabel = "${payment.unitPrefix} ${payment.flatNumber}"
        val title = "Rent Received • $amountFormatted"
        val senderDetail = payment.matchedSenderName
            .takeIf { it.isNotBlank() && !it.equals(payment.tenantName, ignoreCase = true) }
            ?.let { " (Sender: $it)" }
            .orEmpty()
        val shortText = "${payment.tenantName}$senderDetail ($unitLabel) via ${payment.sourceAppLabel}"
        val upiSuffix = payment.matchedUpiId.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
        val bigText = "Payment of $amountFormatted auto-matched to ${payment.tenantName}$senderDetail ($unitLabel)$upiSuffix from ${payment.sourceAppLabel}. Dashboard rent received updated automatically."

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_DASHBOARD)
            putExtra(EXTRA_FLAT_ID, payment.flatId)
        }
        val requestCode = payment.eventId.hashCode()
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_UPI_PAYMENTS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .addAction(0, "View Dashboard", contentPendingIntent)

        return try {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun postDiscomMessageSyncedNotification(
        context: Context,
        event: PendingDiscomSmsEvent
    ): Boolean {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            return false
        }

        val isCommon = event.isCommonBill || DiscomSmsMatcher.isCommonBillUsc(event.matchedUscNumber)
        val unitLabel = if (isCommon) "Residential Flats" else "${event.unitPrefix} ${event.flatNumber}"
        val amountText = if (event.amountInr > 0L) RentDueCalculator.formatInrPlain(event.amountInr) else ""
        val isPaid = event.messageType == DiscomMessageType.PAYMENT_DONE
        val title = when {
            isCommon && isPaid -> "${event.discomName} Common Bill Paid"
            isCommon -> "${event.discomName} Common Bill • Residential Only"
            isPaid -> "${event.discomName} Bill Paid • $unitLabel"
            else -> "${event.discomName} Bill Synced • $unitLabel"
        }
        val shortText = when {
            isCommon && isPaid -> "USC ${event.matchedUscNumber} • Paid $amountText (Common Meter)".trim()
            isCommon -> "USC ${event.matchedUscNumber} • $amountText split to Residential flats"
            isPaid -> "USC ${event.matchedUscNumber} • Paid $amountText (${event.tenantName})".trim()
            else -> {
                val dueSuffix = event.dueDateLabel.takeIf { it.isNotBlank() }?.let { " • Due $it" }.orEmpty()
                "USC ${event.matchedUscNumber} • $amountText$dueSuffix (Tenant section)"
            }
        }
        val bigText = when {
            isCommon && isPaid ->
                "${event.discomName} common meter payment confirmation${if (amountText.isNotBlank()) " of $amountText" else ""} (USC ${event.matchedUscNumber}) synced from ${event.sourceAppLabel}."
            isCommon ->
                "${event.discomName} common electricity bill of $amountText (USC ${event.matchedUscNumber}) fetched from ${event.sourceAppLabel} and split equally to Residential flats only."
            isPaid ->
                "${event.discomName} payment confirmation${if (amountText.isNotBlank()) " of $amountText" else ""} matched to ${event.tenantName} ($unitLabel, USC ${event.matchedUscNumber}) via ${event.sourceAppLabel}. Electricity bill marked as PAID in Tenants."
            else -> {
                val unitsSuffix = event.unitsConsumed?.let { " ($it units)" }.orEmpty()
                val dueSuffix = event.dueDateLabel.takeIf { it.isNotBlank() }?.let { " Due: $it." }.orEmpty()
                "${event.discomName} electricity bill of $amountText$unitsSuffix matched to ${event.tenantName} ($unitLabel, USC ${event.matchedUscNumber}) via ${event.sourceAppLabel}.$dueSuffix Placed in Tenants section (not included in rent bill)."
            }
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, if (isCommon) TAB_BILLS else TAB_DASHBOARD)
            putExtra(EXTRA_FLAT_ID, event.flatId)
        }
        val requestCode = event.eventId.hashCode()
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_UPI_PAYMENTS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .addAction(0, if (isCommon) "Open Bills" else "Open Tenants", contentPendingIntent)

        return try {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun buildTenantReminderMessage(match: DueReminderMatch): String {
        val snap = match.snapshot
        val amountStr = RentDueCalculator.formatInrPlain(snap.reminderAmount)
        return buildString {
            appendLine("Hi ${snap.tenantName} (${snap.unitPrefix} ${snap.flatNumber}),")
            appendLine("Rent reminder: Total Due is $amountStr (Due: ${match.dueDateLabel}).")
            append("Kindly pay on time. Ignore if already paid. - ${snap.propertyName}")
        }.trim()
    }

    fun buildOverdueTenantReminderMessage(match: OverdueReminderMatch): String {
        val snap = match.snapshot
        val amountStr = RentDueCalculator.formatInrPlain(snap.reminderAmount)
        val cycleSuffix = snap.cycleMonth.trim().takeIf { it.isNotBlank() }?.let { " for $it" }.orEmpty()
        return buildString {
            appendLine("Hi ${snap.tenantName} (${snap.unitPrefix} ${snap.flatNumber}),")
            appendLine("Rent overdue reminder: Total Due is $amountStr$cycleSuffix (Due date ${match.dueDateLabel} passed).")
            append("Kindly pay at the earliest. Ignore if already paid. - ${snap.propertyName}")
        }.trim()
    }

    fun postOverdueRentReminderNotification(
        context: Context,
        match: OverdueReminderMatch,
        preferredChannel: AutoReminderChannel = AutoReminderChannel.WHATSAPP
    ): Boolean {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            return false
        }

        val snap = match.snapshot
        if (snap.settledThisCycle || snap.pendingAmount <= 0L || snap.reminderAmount <= 0L) {
            cancelFlatReminderNotifications(context, snap.flatId)
            return false
        }
        val amountFormatted = RentDueCalculator.formatInrPlain(snap.reminderAmount)
        val dueOrdinal = RentDueCalculator.formatDayOrdinal(snap.dueDayOfMonth)
        val title = "Rent Due Past $dueOrdinal • ${snap.unitPrefix} ${snap.flatNumber}"
        val shortText = "${snap.tenantName}: Total Due $amountFormatted (${match.daysOverdue}d overdue)"
        val bigText = "${snap.tenantName} (${snap.unitPrefix} ${snap.flatNumber}) has Total Due $amountFormatted — due date (${match.dueDateLabel}) expired. Send reminder now via ${preferredChannel.label} or Messages."

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_BILLS)
            putExtra(EXTRA_FLAT_ID, snap.flatId)
            putExtra(EXTRA_OPEN_OVERDUE_QUEUE, true)
        }
        val requestCode = ("overdue_${snap.flatId}_${match.cycleKey}").hashCode()
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_UPI_PAYMENTS)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)

        val reminderMessage = buildOverdueTenantReminderMessage(match)
        val digits = snap.tenantPhone.filter { it.isDigit() }.trimStart('0')
        val waNumber = when {
            digits.length == 10 -> "91$digits"
            digits.length > 10 -> digits
            else -> ""
        }
        val smsPhone = snap.tenantPhone.filter { it.isDigit() || it == '+' }

        val waPendingIntent = if (waNumber.isNotBlank()) {
            val waUrl = "https://wa.me/$waNumber?text=${URLEncoder.encode(reminderMessage, "UTF-8")}"
            val waIntent = Intent(Intent.ACTION_VIEW, waUrl.toUri()).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            PendingIntent.getActivity(
                context,
                requestCode + 21_000,
                waIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else null

        val smsPendingIntent = if (smsPhone.isNotBlank()) {
            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = "smsto:$smsPhone".toUri()
                putExtra("sms_body", reminderMessage)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            PendingIntent.getActivity(
                context,
                requestCode + 31_000,
                smsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else null

        if (preferredChannel == AutoReminderChannel.SMS) {
            smsPendingIntent?.let { builder.addAction(0, "Send Messages", it) }
            waPendingIntent?.let { builder.addAction(0, "Send WhatsApp", it) }
        } else {
            waPendingIntent?.let { builder.addAction(0, "Send WhatsApp", it) }
            smsPendingIntent?.let { builder.addAction(0, "Send Messages", it) }
        }
        if (waPendingIntent == null && smsPendingIntent == null) {
            builder.addAction(0, "Open Bills", contentPendingIntent)
        }

        return try {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun postRentDueReminderNotification(
        context: Context,
        match: DueReminderMatch
    ): Boolean {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            return false
        }

        val snap = match.snapshot
        if (snap.settledThisCycle || snap.reminderAmount <= 0L) {
            cancelFlatReminderNotifications(context, snap.flatId)
            return false
        }
        val amountFormatted = RentDueCalculator.formatInrPlain(snap.reminderAmount)
        val title = "Rent Due in ${match.daysUntilDue} Days • Flat ${snap.flatNumber}"
        val shortText = "${snap.tenantName}: $amountFormatted due on ${match.dueDateLabel}"
        val bigText = "${snap.tenantName} (${snap.propertyName}) has rent of $amountFormatted due on ${match.dueDateLabel}. Tap to send a WhatsApp or SMS payment link."

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_BILLS)
            putExtra(EXTRA_FLAT_ID, snap.flatId)
        }
        val requestCode = snap.flatId.hashCode()
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)

        val digits = snap.tenantPhone.filter { it.isDigit() }
        val waNumber = when {
            digits.length == 10 -> "91$digits"
            digits.length > 10 -> digits
            else -> ""
        }
        if (waNumber.isNotBlank()) {
            val waUrl = "https://wa.me/$waNumber?text=${URLEncoder.encode(buildTenantReminderMessage(match), "UTF-8")}"
            val waIntent = Intent(Intent.ACTION_VIEW, waUrl.toUri()).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val waPendingIntent = PendingIntent.getActivity(
                context,
                requestCode + 10_000,
                waIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "Notify via WhatsApp", waPendingIntent)
        } else {
            builder.addAction(0, "Open Bills", contentPendingIntent)
        }

        return try {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun postAutoCycleBillsGeneratedNotification(
        context: Context,
        propertyName: String,
        cycleMonth: String,
        generatedCount: Int,
        autoSmsSentCount: Int = 0
    ): Boolean {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            return false
        }

        val title = "$cycleMonth Bills Auto-Generated"
        val shortText = if (autoSmsSentCount > 0) {
            "$propertyName • $generatedCount billed • $autoSmsSentCount tenant SMS sent"
        } else {
            "$propertyName • $generatedCount occupied unit(s) billed automatically"
        }
        val bigText = if (autoSmsSentCount > 0) {
            "Scheduled cycle bills for $cycleMonth have been generated for $generatedCount occupied unit(s) in $propertyName and automatically sent via SMS to $autoSmsSentCount tenant(s)."
        } else {
            "Scheduled cycle bills for $cycleMonth have been generated for $generatedCount occupied unit(s) in $propertyName. Tap to review or send bills."
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_BILLS)
        }
        val requestCode = ("auto_cycle_$propertyName|$cycleMonth").hashCode()
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .addAction(0, "Open Bills", contentPendingIntent)

        return try {
            NotificationManagerCompat.from(context).notify(requestCode, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
