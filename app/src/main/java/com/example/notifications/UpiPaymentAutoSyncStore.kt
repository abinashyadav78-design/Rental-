package com.example.notifications

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject

object UpiAutoPaymentBus {
    private val _events = MutableSharedFlow<PendingAutoUpiPayment>(extraBufferCapacity = 16)
    val events: SharedFlow<PendingAutoUpiPayment> = _events.asSharedFlow()

    fun emit(payment: PendingAutoUpiPayment) {
        _events.tryEmit(payment)
    }
}

object UpiPaymentAutoSyncStore {

    private const val PREFS_NAME = "rentledger_upi_auto_sync"
    private const val KEY_TENANT_SNAPSHOTS = "tenant_upi_snapshots_json"
    private const val KEY_PENDING_PAYMENTS = "pending_upi_payments_json"
    private const val KEY_PROCESSED_KEYS = "processed_upi_event_keys"
    private const val KEY_AUTO_SYNC_ENABLED = "upi_auto_sync_enabled"
    private const val KEY_LAST_DETECTED_SUMMARY = "upi_last_detected_summary"
    private const val KEY_LAST_UNMATCHED_DEBUG = "upi_last_unmatched_debug"
    private const val KEY_OWNER_USER_ID = "owner_user_id"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOwnerUserId(context: Context): String =
        prefs(context).getString(KEY_OWNER_USER_ID, "").orEmpty()

    @Synchronized
    fun ensureActiveUser(context: Context, userId: String): Boolean {
        val cleanUid = userId.trim()
        val storedUid = getOwnerUserId(context)
        if (cleanUid.isBlank()) {
            val hadData = storedUid.isNotBlank() ||
                prefs(context).contains(KEY_TENANT_SNAPSHOTS) ||
                prefs(context).contains(KEY_PENDING_PAYMENTS)
            clearAll(context)
            return hadData
        }
        if (storedUid != cleanUid) {
            val autoSyncEnabled = isAutoSyncEnabled(context)
            prefs(context).edit(commit = true) {
                clear()
                putBoolean(KEY_AUTO_SYNC_ENABLED, autoSyncEnabled)
                putString(KEY_OWNER_USER_ID, cleanUid)
            }
            return true
        }
        return false
    }

    fun isAutoSyncEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_SYNC_ENABLED, true)

    fun setAutoSyncEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_AUTO_SYNC_ENABLED, enabled) }
    }

    fun getLastDetectedSummary(context: Context): String =
        prefs(context).getString(KEY_LAST_DETECTED_SUMMARY, "").orEmpty()

    fun getLastUnmatchedPaymentDebug(context: Context): String =
        prefs(context).getString(KEY_LAST_UNMATCHED_DEBUG, "").orEmpty()

    fun recordLastUnmatchedPaymentDebug(context: Context, summary: String) {
        prefs(context).edit { putString(KEY_LAST_UNMATCHED_DEBUG, summary.take(220)) }
    }

    fun clearLastUnmatchedPaymentDebug(context: Context) {
        prefs(context).edit { remove(KEY_LAST_UNMATCHED_DEBUG) }
    }

    fun isNotificationListenerEnabled(context: Context): Boolean {
        return try {
            val enabledListeners = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ).orEmpty()
            val expected = ComponentName(
                context.applicationContext,
                UpiPaymentNotificationListenerService::class.java
            ).flattenToString()
            enabledListeners.contains(expected) ||
                enabledListeners.contains(UpiPaymentNotificationListenerService::class.java.simpleName)
        } catch (_: Exception) {
            false
        }
    }

    fun requestNotificationListenerRebind(context: Context) {
        if (!isNotificationListenerEnabled(context)) return
        try {
            val componentName = ComponentName(
                context.applicationContext,
                UpiPaymentNotificationListenerService::class.java
            )
            NotificationListenerService.requestRebind(componentName)
        } catch (_: Exception) {
            // Best-effort rebind on OEM Android devices
        }
    }

    fun openNotificationListenerSettings(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun saveTenantSnapshots(
        context: Context,
        snapshots: List<TenantUpiSnapshot>,
        ownerUserId: String? = null
    ) {
        val array = JSONArray()
        snapshots.forEach { snap ->
            array.put(
                JSONObject().apply {
                    put("flatId", snap.flatId)
                    put("propertyId", snap.propertyId)
                    put("propertyName", snap.propertyName)
                    put("flatNumber", snap.flatNumber)
                    put("unitPrefix", snap.unitPrefix)
                    put("tenantName", snap.tenantName)
                    put("tenantUpiId", snap.tenantUpiId)
                    put("paymentSenderName", snap.paymentSenderName)
                    put("tenantPhone", snap.tenantPhone)
                    put("monthlyRent", snap.monthlyRent)
                    put("pendingAmount", snap.pendingAmount)
                    put("cycleMonth", snap.cycleMonth)
                }
            )
        }
        prefs(context).edit(commit = true) {
            putString(KEY_TENANT_SNAPSHOTS, array.toString())
            if (!ownerUserId.isNullOrBlank()) {
                putString(KEY_OWNER_USER_ID, ownerUserId.trim())
            }
        }
    }

    fun getTenantSnapshots(context: Context): List<TenantUpiSnapshot> {
        val raw = prefs(context).getString(KEY_TENANT_SNAPSHOTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        TenantUpiSnapshot(
                            flatId = obj.optString("flatId"),
                            propertyId = obj.optString("propertyId"),
                            propertyName = obj.optString("propertyName"),
                            flatNumber = obj.optString("flatNumber"),
                            unitPrefix = obj.optString("unitPrefix", "Flat"),
                            tenantName = obj.optString("tenantName"),
                            tenantUpiId = obj.optString("tenantUpiId"),
                            monthlyRent = obj.optLong("monthlyRent", 0L),
                            pendingAmount = obj.optLong("pendingAmount", 0L),
                            cycleMonth = obj.optString("cycleMonth"),
                            paymentSenderName = obj.optString("paymentSenderName"),
                            tenantPhone = obj.optString("tenantPhone")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun hasProcessedDedupKey(context: Context, dedupKey: String): Boolean {
        val existing = prefs(context).getStringSet(KEY_PROCESSED_KEYS, emptySet()).orEmpty()
        return existing.contains(dedupKey)
    }

    @Synchronized
    fun enqueueDetectedPayment(
        context: Context,
        payment: PendingAutoUpiPayment,
        dedupKey: String
    ): Boolean {
        if (hasProcessedDedupKey(context, dedupKey)) return false

        val existingKeys = prefs(context).getStringSet(KEY_PROCESSED_KEYS, emptySet()).orEmpty().toMutableSet()
        if (existingKeys.size > 80) {
            val trimmed = existingKeys.drop(existingKeys.size - 50).toMutableSet()
            existingKeys.clear()
            existingKeys.addAll(trimmed)
        }
        existingKeys.add(dedupKey)

        val queue = getPendingPayments(context).toMutableList()
        if (queue.none { it.eventId == payment.eventId }) {
            queue.add(payment)
        }

        val summary = "${payment.tenantName} (${payment.unitPrefix} ${payment.flatNumber}) • ₹${payment.amountInr} via ${payment.sourceAppLabel}"
        prefs(context).edit {
            putStringSet(KEY_PROCESSED_KEYS, existingKeys)
            putString(KEY_PENDING_PAYMENTS, serializePayments(queue))
            putString(KEY_LAST_DETECTED_SUMMARY, summary)
            remove(KEY_LAST_UNMATCHED_DEBUG)
        }
        UpiAutoPaymentBus.emit(payment)
        return true
    }

    @Synchronized
    fun getPendingPayments(context: Context): List<PendingAutoUpiPayment> {
        val raw = prefs(context).getString(KEY_PENDING_PAYMENTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        PendingAutoUpiPayment(
                            eventId = obj.optString("eventId"),
                            flatId = obj.optString("flatId"),
                            propertyId = obj.optString("propertyId"),
                            flatNumber = obj.optString("flatNumber"),
                            unitPrefix = obj.optString("unitPrefix", "Flat"),
                            tenantName = obj.optString("tenantName"),
                            matchedUpiId = obj.optString("matchedUpiId"),
                            amountInr = obj.optLong("amountInr", 0L),
                            sourceAppLabel = obj.optString("sourceAppLabel", "UPI"),
                            matchReason = obj.optString("matchReason"),
                            detectedAtMillis = obj.optLong("detectedAtMillis", 0L),
                            matchedSenderName = obj.optString("matchedSenderName")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun markPaymentSynced(context: Context, eventId: String) {
        val remaining = getPendingPayments(context).filterNot { it.eventId == eventId }
        prefs(context).edit {
            putString(KEY_PENDING_PAYMENTS, serializePayments(remaining))
        }
    }

    fun clearAll(context: Context) {
        prefs(context).edit(commit = true) { clear() }
    }

    private fun serializePayments(list: List<PendingAutoUpiPayment>): String {
        val array = JSONArray()
        list.forEach { p ->
            array.put(
                JSONObject().apply {
                    put("eventId", p.eventId)
                    put("flatId", p.flatId)
                    put("propertyId", p.propertyId)
                    put("flatNumber", p.flatNumber)
                    put("unitPrefix", p.unitPrefix)
                    put("tenantName", p.tenantName)
                    put("matchedUpiId", p.matchedUpiId)
                    put("amountInr", p.amountInr)
                    put("sourceAppLabel", p.sourceAppLabel)
                    put("matchReason", p.matchReason)
                    put("detectedAtMillis", p.detectedAtMillis)
                    put("matchedSenderName", p.matchedSenderName)
                }
            )
        }
        return array.toString()
    }
}
