package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

object RentReminderStore {

    private const val PREFS_NAME = "rent_due_reminder_prefs"
    private const val KEY_SERVICE_ENABLED = "service_enabled"
    private const val KEY_OVERDUE_AUTO_REMINDER_ENABLED = "overdue_auto_reminder_enabled"
    private const val KEY_AUTO_REMINDER_CHANNEL = "auto_reminder_channel"
    private const val KEY_SNAPSHOTS_JSON = "cached_snapshots_json"
    private const val KEY_NOTIFIED_CYCLES = "notified_cycles_set"
    private const val KEY_OVERDUE_SENT_CYCLES = "overdue_sent_cycles_set"
    private const val KEY_LAST_CHECK_MILLIS = "last_check_millis"
    private const val KEY_LAST_NOTIFIED_COUNT = "last_notified_count"
    private const val KEY_AUTO_GENERATE_BILL_PDF = "auto_generate_bill_pdf_enabled"
    private const val KEY_OWNER_USER_ID = "owner_user_id"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOwnerUserId(context: Context): String =
        prefs(context).getString(KEY_OWNER_USER_ID, "").orEmpty()

    /**
     * Ensures cached reminder snapshots belong exclusively to [userId].
     * If a different user (or legacy unowned cache) was previously stored on this device,
     * all cached snapshots and cycle markers are wiped synchronously before binding [userId].
     * Returns true when stale data was cleared or the active owner changed.
     */
    @Synchronized
    fun ensureActiveUser(context: Context, userId: String): Boolean {
        val cleanUid = userId.trim()
        val storedUid = getOwnerUserId(context)
        if (cleanUid.isBlank()) {
            val hadData = storedUid.isNotBlank() ||
                prefs(context).contains(KEY_SNAPSHOTS_JSON) ||
                prefs(context).contains(KEY_NOTIFIED_CYCLES)
            clearAll(context)
            return hadData
        }
        if (storedUid != cleanUid) {
            prefs(context).edit(commit = true) {
                remove(KEY_SNAPSHOTS_JSON)
                remove(KEY_NOTIFIED_CYCLES)
                remove(KEY_OVERDUE_SENT_CYCLES)
                remove(KEY_LAST_CHECK_MILLIS)
                remove(KEY_LAST_NOTIFIED_COUNT)
                putString(KEY_OWNER_USER_ID, cleanUid)
            }
            return true
        }
        return false
    }

    fun isServiceEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SERVICE_ENABLED, true)

    fun setServiceEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_SERVICE_ENABLED, enabled) }
    }

    fun isOverdueAutoReminderEnabled(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = true

    fun setOverdueAutoReminderEnabled(context: Context, @Suppress("UNUSED_PARAMETER") enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_OVERDUE_AUTO_REMINDER_ENABLED, true) }
    }

    fun getPreferredAutoReminderChannel(context: Context): AutoReminderChannel {
        val saved = prefs(context).getString(KEY_AUTO_REMINDER_CHANNEL, AutoReminderChannel.WHATSAPP.name)
        return AutoReminderChannel.entries.firstOrNull { it.name == saved }
            ?: AutoReminderChannel.WHATSAPP
    }

    fun setPreferredAutoReminderChannel(context: Context, channel: AutoReminderChannel) {
        prefs(context).edit { putString(KEY_AUTO_REMINDER_CHANNEL, channel.name) }
    }

    fun isAutoGenerateBillPdfEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_GENERATE_BILL_PDF, true)

    fun setAutoGenerateBillPdfEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_AUTO_GENERATE_BILL_PDF, enabled) }
    }

    fun saveSnapshots(
        context: Context,
        snapshots: List<FlatReminderSnapshot>,
        ownerUserId: String? = null
    ) {
        val arr = JSONArray()
        snapshots.forEach { snap ->
            arr.put(
                JSONObject().apply {
                    put("flatId", snap.flatId)
                    put("propertyId", snap.propertyId)
                    put("propertyName", snap.propertyName)
                    put("flatNumber", snap.flatNumber)
                    put("tenantName", snap.tenantName)
                    put("tenantPhone", snap.tenantPhone)
                    put("monthlyRent", snap.monthlyRent)
                    put("pendingAmount", snap.pendingAmount)
                    put("totalPayableBill", snap.totalPayableBill)
                    put("dueDayOfMonth", snap.dueDayOfMonth)
                    put("settledThisCycle", snap.settledThisCycle)
                    put("upiId", snap.upiId)
                    put("unitPrefix", snap.unitPrefix)
                    put("cycleMonth", snap.cycleMonth)
                    put("createdAtMillis", snap.createdAtMillis)
                }
            )
        }
        prefs(context).edit(commit = true) {
            putString(KEY_SNAPSHOTS_JSON, arr.toString())
            if (!ownerUserId.isNullOrBlank()) {
                putString(KEY_OWNER_USER_ID, ownerUserId.trim())
            }
        }
    }

    fun loadSnapshots(context: Context): List<FlatReminderSnapshot> {
        val raw = prefs(context).getString(KEY_SNAPSHOTS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val flatId = obj.optString("flatId")
                    if (flatId.isBlank()) continue
                    add(
                        FlatReminderSnapshot(
                            flatId = flatId,
                            propertyId = obj.optString("propertyId"),
                            propertyName = obj.optString("propertyName", "My Property"),
                            flatNumber = obj.optString("flatNumber"),
                            tenantName = obj.optString("tenantName", "Tenant"),
                            tenantPhone = obj.optString("tenantPhone"),
                            monthlyRent = obj.optLong("monthlyRent", 0L),
                            pendingAmount = obj.optLong("pendingAmount", 0L),
                            totalPayableBill = obj.optLong("totalPayableBill", 0L),
                            dueDayOfMonth = obj.optInt("dueDayOfMonth", DEFAULT_RENT_DUE_DAY),
                            settledThisCycle = obj.optBoolean("settledThisCycle", false),
                            upiId = obj.optString("upiId"),
                            unitPrefix = obj.optString("unitPrefix", "Flat").ifBlank { "Flat" },
                            cycleMonth = obj.optString("cycleMonth"),
                            createdAtMillis = obj.optLong("createdAtMillis", 0L)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun cycleToken(flatId: String, cycleKey: String): String = "$flatId::$cycleKey"

    fun hasNotifiedForCycle(context: Context, flatId: String, cycleKey: String): Boolean {
        val set = prefs(context).getStringSet(KEY_NOTIFIED_CYCLES, emptySet()) ?: emptySet()
        return cycleToken(flatId, cycleKey) in set
    }

    fun markNotifiedForCycle(context: Context, flatId: String, cycleKey: String) {
        val current = prefs(context).getStringSet(KEY_NOTIFIED_CYCLES, emptySet())?.toMutableSet()
            ?: mutableSetOf()
        current.add(cycleToken(flatId, cycleKey))
        // Keep bounded history
        val trimmed = if (current.size > 200) current.toList().takeLast(200).toSet() else current
        prefs(context).edit { putStringSet(KEY_NOTIFIED_CYCLES, trimmed) }
    }

    fun hasOverdueSentForCycle(context: Context, flatId: String, cycleKey: String): Boolean {
        val set = prefs(context).getStringSet(KEY_OVERDUE_SENT_CYCLES, emptySet()) ?: emptySet()
        return cycleToken(flatId, cycleKey) in set
    }

    fun markOverdueSentForCycle(context: Context, flatId: String, cycleKey: String) {
        val current = prefs(context).getStringSet(KEY_OVERDUE_SENT_CYCLES, emptySet())?.toMutableSet()
            ?: mutableSetOf()
        current.add(cycleToken(flatId, cycleKey))
        val trimmed = if (current.size > 200) current.toList().takeLast(200).toSet() else current
        prefs(context).edit { putStringSet(KEY_OVERDUE_SENT_CYCLES, trimmed) }
    }

    fun getOverdueSentFlatIdsForCycle(context: Context, cycleKey: String): Set<String> {
        val set = prefs(context).getStringSet(KEY_OVERDUE_SENT_CYCLES, emptySet()) ?: return emptySet()
        val suffix = "::$cycleKey"
        return set.mapNotNull { token ->
            if (token.endsWith(suffix)) token.removeSuffix(suffix) else null
        }.toSet()
    }

    fun clearNotifiedCycleForFlat(context: Context, flatId: String) {
        val current = prefs(context).getStringSet(KEY_NOTIFIED_CYCLES, emptySet()) ?: emptySet()
        val updated = current.filterNot { it.startsWith("$flatId::") }.toSet()
        val currentSent = prefs(context).getStringSet(KEY_OVERDUE_SENT_CYCLES, emptySet()) ?: emptySet()
        val updatedSent = currentSent.filterNot { it.startsWith("$flatId::") }.toSet()
        prefs(context).edit {
            putStringSet(KEY_NOTIFIED_CYCLES, updated)
            putStringSet(KEY_OVERDUE_SENT_CYCLES, updatedSent)
        }
    }

    fun recordLastCheck(context: Context, notifiedCount: Int, timestampMillis: Long = System.currentTimeMillis()) {
        prefs(context).edit {
            putLong(KEY_LAST_CHECK_MILLIS, timestampMillis)
            putInt(KEY_LAST_NOTIFIED_COUNT, notifiedCount)
        }
    }

    fun getLastCheckMillis(context: Context): Long =
        prefs(context).getLong(KEY_LAST_CHECK_MILLIS, 0L)

    fun getLastNotifiedCount(context: Context): Int =
        prefs(context).getInt(KEY_LAST_NOTIFIED_COUNT, 0)

    fun clearAll(context: Context) {
        prefs(context).edit(commit = true) {
            remove(KEY_OWNER_USER_ID)
            remove(KEY_SNAPSHOTS_JSON)
            remove(KEY_NOTIFIED_CYCLES)
            remove(KEY_OVERDUE_SENT_CYCLES)
            remove(KEY_LAST_CHECK_MILLIS)
            remove(KEY_LAST_NOTIFIED_COUNT)
        }
    }
}
