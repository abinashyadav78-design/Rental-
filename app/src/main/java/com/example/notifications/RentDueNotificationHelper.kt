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

object RentDueNotificationHelper {

    const val CHANNEL_ID = "rent_due_reminders"
    const val CHANNEL_UPI_PAYMENTS = "upi_payments_received"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val EXTRA_FLAT_ID = "extra_flat_id"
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
            .setSmallIcon(R.drawable.ic_launcher_foreground)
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
            appendLine("Dear ${snap.tenantName},")
            appendLine("Friendly reminder: Rent of $amountStr for Flat ${snap.flatNumber} (${snap.propertyName}) is due in ${match.daysUntilDue} days on ${match.dueDateLabel}.")
            if (snap.upiId.isNotBlank()) {
                val note = URLEncoder.encode("Rent Flat ${snap.flatNumber}", "UTF-8")
                appendLine("Pay via UPI: upi://pay?pa=${snap.upiId}&pn=${URLEncoder.encode(snap.propertyName, "UTF-8")}&am=${snap.reminderAmount}&cu=INR&tn=$note")
            }
        }.trim()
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
            .setSmallIcon(R.drawable.ic_launcher_foreground)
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
}
