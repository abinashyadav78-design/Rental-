package com.example.notifications

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject

object DiscomSmsAutoSyncBus {
    private val _events = MutableSharedFlow<PendingDiscomSmsEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<PendingDiscomSmsEvent> = _events.asSharedFlow()

    fun emit(event: PendingDiscomSmsEvent) {
        _events.tryEmit(event)
    }
}

/**
 * Local thread-safe queue and tenant USC snapshot cache for automatic TGSPDCL / All-State
 * DISCOM electricity bill and payment-done message syncing via Android NotificationListenerService.
 */
object DiscomSmsAutoSyncStore {

    private const val PREFS_NAME = "rentledger_discom_sms_sync"
    private const val KEY_USC_SNAPSHOTS = "tenant_usc_snapshots_json"
    private const val KEY_PENDING_EVENTS = "pending_discom_events_json"
    private const val KEY_PROCESSED_KEYS = "processed_discom_event_keys"
    private const val KEY_LAST_DETECTED_SUMMARY = "discom_last_detected_summary"
    private const val KEY_ACTIVE_PROPERTY_ID = "discom_active_property_id"
    private const val KEY_ACTIVE_PROPERTY_NAME = "discom_active_property_name"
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
                prefs(context).contains(KEY_USC_SNAPSHOTS) ||
                prefs(context).contains(KEY_PENDING_EVENTS) ||
                prefs(context).contains(KEY_ACTIVE_PROPERTY_ID)
            clearAll(context)
            return hadData
        }
        if (storedUid != cleanUid) {
            prefs(context).edit(commit = true) {
                clear()
                putString(KEY_OWNER_USER_ID, cleanUid)
            }
            return true
        }
        return false
    }

    fun getLastDetectedSummary(context: Context): String =
        prefs(context).getString(KEY_LAST_DETECTED_SUMMARY, "").orEmpty()

    fun saveActivePropertyContext(
        context: Context,
        propertyId: String,
        propertyName: String,
        ownerUserId: String? = null
    ) {
        if (propertyId.isBlank()) return
        prefs(context).edit(commit = true) {
            putString(KEY_ACTIVE_PROPERTY_ID, propertyId)
            putString(KEY_ACTIVE_PROPERTY_NAME, propertyName.ifBlank { "Property" })
            if (!ownerUserId.isNullOrBlank()) {
                putString(KEY_OWNER_USER_ID, ownerUserId.trim())
            }
        }
    }

    fun getActivePropertyId(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_PROPERTY_ID, "").orEmpty()

    fun getActivePropertyName(context: Context): String =
        prefs(context).getString(KEY_ACTIVE_PROPERTY_NAME, "Property").orEmpty().ifBlank { "Property" }

    fun saveUscSnapshots(
        context: Context,
        snapshots: List<TenantUscSnapshot>,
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
                    put("uscNumber", snap.uscNumber)
                    put("discomShortName", snap.discomShortName)
                    put("cycleMonth", snap.cycleMonth)
                }
            )
        }
        prefs(context).edit(commit = true) {
            putString(KEY_USC_SNAPSHOTS, array.toString())
            if (!ownerUserId.isNullOrBlank()) {
                putString(KEY_OWNER_USER_ID, ownerUserId.trim())
            }
        }
    }

    fun getUscSnapshots(context: Context): List<TenantUscSnapshot> {
        val raw = prefs(context).getString(KEY_USC_SNAPSHOTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        TenantUscSnapshot(
                            flatId = obj.optString("flatId"),
                            propertyId = obj.optString("propertyId"),
                            propertyName = obj.optString("propertyName"),
                            flatNumber = obj.optString("flatNumber"),
                            unitPrefix = obj.optString("unitPrefix", "Flat"),
                            tenantName = obj.optString("tenantName"),
                            uscNumber = obj.optString("uscNumber"),
                            discomShortName = obj.optString("discomShortName", "DISCOM"),
                            cycleMonth = obj.optString("cycleMonth")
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
    fun enqueueDetectedEvent(
        context: Context,
        event: PendingDiscomSmsEvent,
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

        val queue = getPendingEvents(context).toMutableList()
        if (queue.none { it.eventId == event.eventId }) {
            queue.add(event)
        }

        val kindLabel = if (event.messageType == DiscomMessageType.PAYMENT_DONE) "Paid" else "Bill"
        val amtPart = if (event.amountInr > 0L) " ₹${event.amountInr}" else ""
        val targetPart = if (event.isCommonBill || DiscomSmsMatcher.isCommonBillUsc(event.matchedUscNumber)) {
            "Common Residential Only (USC ${event.matchedUscNumber})"
        } else {
            "${event.unitPrefix} ${event.flatNumber} (USC ${event.matchedUscNumber})"
        }
        val summary = "${event.discomName} $kindLabel$amtPart → $targetPart"
        prefs(context).edit {
            putStringSet(KEY_PROCESSED_KEYS, existingKeys)
            putString(KEY_PENDING_EVENTS, serializeEvents(queue))
            putString(KEY_LAST_DETECTED_SUMMARY, summary)
        }
        DiscomSmsAutoSyncBus.emit(event)
        return true
    }

    @Synchronized
    fun recordManualSyncSummary(context: Context, summary: String) {
        prefs(context).edit { putString(KEY_LAST_DETECTED_SUMMARY, summary) }
    }

    @Synchronized
    fun getPendingEvents(context: Context): List<PendingDiscomSmsEvent> {
        val raw = prefs(context).getString(KEY_PENDING_EVENTS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        PendingDiscomSmsEvent(
                            eventId = obj.optString("eventId"),
                            flatId = obj.optString("flatId"),
                            propertyId = obj.optString("propertyId"),
                            flatNumber = obj.optString("flatNumber"),
                            unitPrefix = obj.optString("unitPrefix", "Flat"),
                            tenantName = obj.optString("tenantName"),
                            matchedUscNumber = obj.optString("matchedUscNumber"),
                            discomName = obj.optString("discomName", "DISCOM"),
                            messageType = DiscomMessageType.fromRaw(obj.optString("messageType")),
                            amountInr = obj.optLong("amountInr", 0L),
                            unitsConsumed = if (obj.has("unitsConsumed") && !obj.isNull("unitsConsumed")) obj.optLong("unitsConsumed") else null,
                            prevReading = if (obj.has("prevReading") && !obj.isNull("prevReading")) obj.optLong("prevReading") else null,
                            currReading = if (obj.has("currReading") && !obj.isNull("currReading")) obj.optLong("currReading") else null,
                            dueDateLabel = obj.optString("dueDateLabel"),
                            paymentRef = obj.optString("paymentRef"),
                            detectedAtMillis = obj.optLong("detectedAtMillis", 0L),
                            rawSnippet = obj.optString("rawSnippet"),
                            isCommonBill = obj.optBoolean("isCommonBill", false),
                            sourceAppLabel = obj.optString("sourceAppLabel", "Google Messages")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun markEventSynced(context: Context, eventId: String) {
        val remaining = getPendingEvents(context).filterNot { it.eventId == eventId }
        prefs(context).edit {
            putString(KEY_PENDING_EVENTS, serializeEvents(remaining))
        }
    }

    fun clearAll(context: Context) {
        prefs(context).edit(commit = true) { clear() }
    }

    private fun serializeEvents(list: List<PendingDiscomSmsEvent>): String {
        val array = JSONArray()
        list.forEach { e ->
            array.put(
                JSONObject().apply {
                    put("eventId", e.eventId)
                    put("flatId", e.flatId)
                    put("propertyId", e.propertyId)
                    put("flatNumber", e.flatNumber)
                    put("unitPrefix", e.unitPrefix)
                    put("tenantName", e.tenantName)
                    put("matchedUscNumber", e.matchedUscNumber)
                    put("discomName", e.discomName)
                    put("messageType", e.messageType.name)
                    put("amountInr", e.amountInr)
                    if (e.unitsConsumed != null) put("unitsConsumed", e.unitsConsumed)
                    if (e.prevReading != null) put("prevReading", e.prevReading)
                    if (e.currReading != null) put("currReading", e.currReading)
                    put("dueDateLabel", e.dueDateLabel)
                    put("paymentRef", e.paymentRef)
                    put("detectedAtMillis", e.detectedAtMillis)
                    put("rawSnippet", e.rawSnippet)
                    put("isCommonBill", e.isCommonBill)
                    put("sourceAppLabel", e.sourceAppLabel)
                }
            )
        }
        return array.toString()
    }
}
