package com.example.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import java.lang.ref.WeakReference

/**
 * Play-policy-compliant Android NotificationListenerService (zero READ_SMS / RECEIVE_SMS permissions)
 * that automatically fetches:
 * 1) TGSPDCL & all-state DISCOM electricity bill / payment-done notifications from Google Messages
 *    (`com.google.android.apps.messaging`) and SMS messaging apps:
 *    - Common meter USCs starting with `111138003` -> routed to Residential flats only.
 *    - Individual tenant USCs -> placed in the Tenants section only (NOT added to rent bill).
 * 2) Incoming UPI / Bank rent payment notifications (GPay, PhonePe, Paytm, BHIM, Bank apps).
 */
class UpiPaymentNotificationListenerService : NotificationListenerService() {

    companion object {
        @Volatile
        private var activeServiceRef: WeakReference<UpiPaymentNotificationListenerService>? = null

        fun isServiceConnected(): Boolean = activeServiceRef?.get() != null

        /**
         * Scans all currently active Google Messages / messaging notifications in the notification shade
         * for unread TGSPDCL / DISCOM bills & payment confirmations.
         * Returns the number of newly matched & queued DISCOM events.
         */
        fun scanActiveGoogleMessagesNow(): Int {
            val service = activeServiceRef?.get() ?: return 0
            return service.scanActiveDiscomNotificationsInternal()
        }

        /**
         * Scans all currently active GPay, PhonePe, Paytm, Bank app, and Bank SMS notifications
         * in the notification shade and records any matching tenant rent payments immediately.
         * Returns the number of newly matched & queued payment events.
         */
        fun scanActivePaymentNotificationsNow(): Int {
            val service = activeServiceRef?.get() ?: return 0
            return service.scanActivePaymentNotificationsInternal()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeServiceRef = WeakReference(this)
        scanActiveDiscomNotificationsInternal()
        scanActivePaymentNotificationsInternal()
    }

    override fun onListenerDisconnected() {
        activeServiceRef = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (activeServiceRef?.get() === this) {
            activeServiceRef = null
        }
        super.onDestroy()
    }

    private fun scanActiveDiscomNotificationsInternal(): Int {
        val currentNotifications = try {
            activeNotifications ?: emptyArray()
        } catch (_: Exception) {
            emptyArray()
        }
        var syncedCount = 0
        currentNotifications.forEach { sbn ->
            val pkg = sbn?.packageName.orEmpty()
            if (pkg.isNotBlank() && pkg != packageName && DiscomSmsMatcher.isMessagingAppPackage(pkg)) {
                syncedCount += processDiscomNotification(sbn)
            }
        }
        return syncedCount
    }

    private fun scanActivePaymentNotificationsInternal(): Int {
        if (!UpiPaymentAutoSyncStore.isAutoSyncEnabled(applicationContext)) return 0
        val currentNotifications = try {
            activeNotifications ?: emptyArray()
        } catch (_: Exception) {
            emptyArray()
        }
        var syncedCount = 0
        currentNotifications.forEach { sbn ->
            val pkg = sbn?.packageName.orEmpty()
            if (pkg.isNotBlank() && pkg != packageName) {
                syncedCount += processPaymentNotification(sbn)
            }
        }
        return syncedCount
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName.orEmpty()
        if (pkg == packageName) return

        // 1. Auto-fetch TGSPDCL / DISCOM bills & payment-done messages from Google Messages / SMS notifications
        val discomMatched = processDiscomNotification(sbn)
        if (discomMatched > 0) return

        // 2. Otherwise check UPI / Bank rent payment notifications (respecting UPI auto-sync toggle)
        if (!UpiPaymentAutoSyncStore.isAutoSyncEnabled(applicationContext)) return
        processPaymentNotification(sbn)
    }

    private fun isStoreAuthorizedForActiveUser(storedOwnerUid: String): Boolean {
        val firebaseInitialized = runCatching {
            FirebaseApp.getApps(applicationContext).isNotEmpty()
        }.getOrDefault(false)
        if (!firebaseInitialized) return true
        val currentUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull().orEmpty()
        if (currentUid.isBlank()) return false
        return storedOwnerUid.isNotBlank() && storedOwnerUid == currentUid
    }

    private fun processPaymentNotification(sbn: StatusBarNotification): Int {
        val notification = sbn.notification ?: return 0
        val extras = notification.extras ?: return 0
        val pkg = sbn.packageName.orEmpty()
        if (pkg.isBlank() || pkg == packageName) return 0
        if (!isStoreAuthorizedForActiveUser(UpiPaymentAutoSyncStore.getOwnerUserId(applicationContext))) {
            return 0
        }

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val shortText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val text = bigText?.takeIf { it.isNotBlank() } ?: shortText
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()

        val inboxLines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { line -> line.isNotBlank() } }
            .orEmpty()

        val extraLines = buildList {
            if (!bigText.isNullOrBlank() && !shortText.isNullOrBlank() && !shortText.equals(bigText, ignoreCase = true)) {
                add(shortText)
            }
            if (!infoText.isNullOrBlank()) add(infoText)
            if (!summaryText.isNullOrBlank()) add(summaryText)
            inboxLines.forEach { add(it) }
        }

        val tenants = UpiPaymentAutoSyncStore.getTenantSnapshots(applicationContext)
        if (tenants.isEmpty()) return 0
        var enqueuedCount = 0

        // A. Extract individual messages from Google Messages / SMS MessagingStyle threads
        val messagingStyle = try {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        } catch (_: Exception) {
            null
        }
        val messagingPayloads = messagingStyle?.messages?.mapNotNull { msg ->
            val body = msg.text?.toString()?.trim().orEmpty()
            if (body.isBlank()) {
                null
            } else {
                val sender = msg.person?.name?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: title
                val msgTime = msg.timestamp.takeIf { it > 0L } ?: sbn.postTime
                Triple(sender, body, msgTime)
            }
        }.orEmpty()

        if (messagingPayloads.isNotEmpty()) {
            messagingPayloads.forEach { (sender, body, msgTime) ->
                val parsed = UpiPaymentMatcher.parseNotification(
                    packageName = pkg,
                    title = sender,
                    text = body,
                    subText = subText
                )
                if (parsed != null && handleParsedPayment(parsed, tenants, msgTime)) {
                    enqueuedCount++
                }
            }
            if (enqueuedCount > 0) return enqueuedCount
        }

        // B. Check individual lines for bundled UPI / Bank InboxStyle notifications (e.g. GPay / PhonePe Business)
        if (inboxLines.size > 1) {
            inboxLines.forEach { line ->
                val parsed = UpiPaymentMatcher.parseNotification(
                    packageName = pkg,
                    title = title,
                    text = line,
                    subText = subText
                )
                if (parsed != null && handleParsedPayment(parsed, tenants, sbn.postTime)) {
                    enqueuedCount++
                }
            }
            if (enqueuedCount > 0) return enqueuedCount
        }

        // C. Standard single-notification parse across title + bigText/shortText + subText + extraLines
        val parsedFallback = UpiPaymentMatcher.parseNotification(
            packageName = pkg,
            title = title,
            text = text,
            subText = subText,
            textLines = extraLines
        ) ?: return 0

        if (handleParsedPayment(parsedFallback, tenants, sbn.postTime)) {
            enqueuedCount++
        }
        return enqueuedCount
    }

    private fun handleParsedPayment(
        parsed: ParsedUpiNotification,
        tenants: List<TenantUpiSnapshot>,
        eventTimeMillis: Long
    ): Boolean {
        val matched = UpiPaymentMatcher.matchTenant(parsed, tenants)
        if (matched == null) {
            val senderInfo = parsed.senderNameHint
                .ifBlank { parsed.senderUpiId }
                .ifBlank { parsed.titleHint }
                .ifBlank { parsed.rawSummary.take(60) }
            UpiPaymentAutoSyncStore.recordLastUnmatchedPaymentDebug(
                context = applicationContext,
                summary = "${parsed.sourceAppLabel} ₹${parsed.amountInr} from \"$senderInfo\" did not match any saved tenant name/UPI"
            )
            return false
        }

        // Cross-app 5-minute dedup bucket (app-independent so GPay alert + Bank SMS for same transfer never double-credit)
        val fiveMinBucket = eventTimeMillis / 300_000L
        val dedupKey = "upi_${matched.snapshot.flatId}_${parsed.amountInr}_$fiveMinBucket"
        val eventId = "upi_${matched.snapshot.flatId}_${eventTimeMillis}_${parsed.amountInr}"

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
            detectedAtMillis = eventTimeMillis,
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
        return enqueued
    }

    private fun processDiscomNotification(sbn: StatusBarNotification): Int {
        val notification = sbn.notification ?: return 0
        val extras = notification.extras ?: return 0
        val pkg = sbn.packageName.orEmpty()
        if (!isStoreAuthorizedForActiveUser(DiscomSmsAutoSyncStore.getOwnerUserId(applicationContext))) {
            return 0
        }
        val sourceLabel = DiscomSmsMatcher.resolveSourceAppLabel(pkg)

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val shortText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val text = bigText?.takeIf { it.isNotBlank() } ?: shortText
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()
        val infoText = extras.getCharSequence(Notification.EXTRA_INFO_TEXT)?.toString()
        val summaryText = extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT)?.toString()

        val uscSnapshots = DiscomSmsAutoSyncStore.getUscSnapshots(applicationContext)
        val knownUscs = uscSnapshots.map { it.uscNumber }
        val activePropertyId = DiscomSmsAutoSyncStore.getActivePropertyId(applicationContext)
            .ifBlank { uscSnapshots.firstOrNull()?.propertyId.orEmpty() }
        val activePropertyName = DiscomSmsAutoSyncStore.getActivePropertyName(applicationContext)
        if (uscSnapshots.isEmpty() && activePropertyId.isBlank()) return 0

        // Extract individual messages from Google Messages MessagingStyle (handles bundled threads cleanly)
        val candidatePayloads = mutableListOf<Triple<String, String, Long>>()
        val messagingStyle = try {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        } catch (_: Exception) {
            null
        }
        messagingStyle?.messages?.forEach { msg ->
            val body = msg.text?.toString()?.trim().orEmpty()
            if (body.isNotBlank()) {
                val sender = msg.person?.name?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: title
                val msgTime = msg.timestamp.takeIf { it > 0L } ?: sbn.postTime
                candidatePayloads.add(Triple(sender, body, msgTime))
            }
        }

        // Also inspect standard BigText / Inbox lines as fallback (or if MessagingStyle wasn't set)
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

        var enqueuedCount = 0

        if (candidatePayloads.isNotEmpty()) {
            candidatePayloads.forEach { (sender, body, msgTime) ->
                val parsed = DiscomSmsMatcher.parseMessageText(
                    rawMessage = body,
                    senderHint = sender,
                    knownUscNumbers = knownUscs,
                    sourceAppLabel = sourceLabel
                )
                if (parsed != null && enqueueParsedDiscomMessage(parsed, uscSnapshots, activePropertyId, activePropertyName, msgTime)) {
                    enqueuedCount++
                }
            }
            if (enqueuedCount > 0) return enqueuedCount
        }

        // Fallback to combined notification extras (handles single-message & summary notifications)
        val parsedFallback = DiscomSmsMatcher.parseNotification(
            title = title,
            text = text,
            subText = subText,
            textLines = extraLines,
            knownUscNumbers = knownUscs,
            packageName = pkg
        ) ?: return 0

        if (enqueueParsedDiscomMessage(parsedFallback, uscSnapshots, activePropertyId, activePropertyName, sbn.postTime)) {
            enqueuedCount++
        }
        return enqueuedCount
    }

    private fun enqueueParsedDiscomMessage(
        parsed: ParsedDiscomMessage,
        uscSnapshots: List<TenantUscSnapshot>,
        activePropertyId: String,
        activePropertyName: String,
        eventTimeMillis: Long
    ): Boolean {
        val fiveMinBucket = eventTimeMillis / 300_000L

        // Rule A: Common meter bills starting with 111138003 -> ALWAYS Residential flats common bill
        if (parsed.isCommonBill) {
            val commonEvent = DiscomSmsMatcher.buildCommonBillEvent(
                parsed = parsed,
                propertyId = activePropertyId,
                propertyName = activePropertyName,
                detectedAtMillis = eventTimeMillis
            ) ?: return false
            val dedupKey = "discom_common_${commonEvent.matchedUscNumber}_${parsed.messageType.name}_${parsed.amountInr}_$fiveMinBucket"
            val enqueued = DiscomSmsAutoSyncStore.enqueueDetectedEvent(
                context = applicationContext,
                event = commonEvent,
                dedupKey = dedupKey
            )
            if (enqueued) {
                RentDueNotificationHelper.postDiscomMessageSyncedNotification(
                    context = applicationContext,
                    event = commonEvent
                )
            }
            return enqueued
        }

        // Rule B: Individual tenant USC -> place in Tenants section only (NOT added to rent bill)
        val matchedDiscom = DiscomSmsMatcher.matchTenantByUsc(parsed, uscSnapshots) ?: return false
        val dedupKey = "discom_${matchedDiscom.snapshot.flatId}_${parsed.messageType.name}_${parsed.amountInr}_$fiveMinBucket"
        val eventId = "discom_${matchedDiscom.snapshot.flatId}_${eventTimeMillis}_${parsed.messageType.name}"
        val discomEvent = PendingDiscomSmsEvent(
            eventId = eventId,
            flatId = matchedDiscom.snapshot.flatId,
            propertyId = matchedDiscom.snapshot.propertyId,
            flatNumber = matchedDiscom.snapshot.flatNumber,
            unitPrefix = matchedDiscom.snapshot.unitPrefix,
            tenantName = matchedDiscom.snapshot.tenantName,
            matchedUscNumber = matchedDiscom.matchedUscNumber,
            discomName = parsed.discomName,
            messageType = parsed.messageType,
            amountInr = parsed.amountInr,
            unitsConsumed = parsed.unitsConsumed,
            prevReading = parsed.prevReading,
            currReading = parsed.currReading,
            dueDateLabel = parsed.dueDateLabel,
            paymentRef = parsed.paymentRef,
            detectedAtMillis = eventTimeMillis,
            rawSnippet = parsed.rawSummary,
            isCommonBill = false,
            sourceAppLabel = parsed.sourceAppLabel
        )
        val enqueuedDiscom = DiscomSmsAutoSyncStore.enqueueDetectedEvent(
            context = applicationContext,
            event = discomEvent,
            dedupKey = dedupKey
        )
        if (enqueuedDiscom) {
            RentDueNotificationHelper.postDiscomMessageSyncedNotification(
                context = applicationContext,
                event = discomEvent
            )
        }
        return enqueuedDiscom
    }
}
