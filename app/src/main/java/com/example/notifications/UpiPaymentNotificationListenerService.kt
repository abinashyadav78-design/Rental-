package com.example.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Play-policy-compliant Android NotificationListenerService that listens for incoming
 * payment notifications (GPay, PhonePe, Paytm, BHIM, Bank apps, and Bank SMS alerts),
 * matches the sender name placed in the Tenants form (or tenant UPI ID / name),
 * alerts the owner, and queues an automatic Dashboard rent-received update.
 */
class UpiPaymentNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName.orEmpty()
        if (pkg == packageName) return
        if (!UpiPaymentAutoSyncStore.isAutoSyncEnabled(applicationContext)) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val shortText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val text = bigText?.takeIf { it.isNotBlank() } ?: shortText
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()
        val extraLines = buildList {
            if (!bigText.isNullOrBlank() && !shortText.isNullOrBlank() && !shortText.equals(bigText, ignoreCase = true)) {
                add(shortText)
            }
            if (!infoText.isNullOrBlank()) add(infoText)
            if (!summaryText.isNullOrBlank()) add(summaryText)
            extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
                ?.mapNotNull { it?.toString()?.takeIf { line -> line.isNotBlank() } }
                ?.forEach { add(it) }
        }

        val parsed = UpiPaymentMatcher.parseNotification(
            packageName = pkg,
            title = title,
            text = text,
            subText = subText,
            textLines = extraLines
        ) ?: return

        val tenants = UpiPaymentAutoSyncStore.getTenantSnapshots(applicationContext)
        val matched = UpiPaymentMatcher.matchTenant(parsed, tenants) ?: return

        // Bucket by 5-minute window + flat + amount to avoid duplicate posts from updated status notifications
        val fiveMinBucket = sbn.postTime / 300_000L
        val dedupKey = "${pkg}_${matched.snapshot.flatId}_${parsed.amountInr}_$fiveMinBucket"
        val eventId = "upi_${matched.snapshot.flatId}_${sbn.postTime}_${parsed.amountInr}"

        val payment = PendingAutoUpiPayment(
            eventId = eventId,
            flatId = matched.snapshot.flatId,
            propertyId = matched.snapshot.propertyId,
            flatNumber = matched.snapshot.flatNumber,
            unitPrefix = matched.snapshot.unitPrefix,
            tenantName = matched.snapshot.tenantName,
            matchedUpiId = parsed.senderUpiId.ifBlank { matched.snapshot.tenantUpiId },
            amountInr = parsed.amountInr,
            sourceAppLabel = parsed.sourceAppLabel,
            matchReason = matched.matchReason,
            detectedAtMillis = sbn.postTime,
            matchedSenderName = matched.matchedSenderName.ifBlank { parsed.senderNameHint }
        )

        val enqueued = UpiPaymentAutoSyncStore.enqueueDetectedPayment(
            context = applicationContext,
            payment = payment,
            dedupKey = dedupKey
        )
        if (enqueued) {
            RentDueNotificationHelper.postUpiPaymentReceivedNotification(
                context = applicationContext,
                payment = payment
            )
        }
    }
}
