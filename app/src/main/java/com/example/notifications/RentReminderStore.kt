package com.example.notifications

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

object RentReminderStore {

    private const val PREFS_NAME = "rent_due_reminder_prefs"
    private const val KEY_SERVICE_ENABLED = "service_enabled"
    private const val KEY_SNAPSHOTS_JSON = "cached_snapshots_json"
    private const val KEY_NOTIFIED_CYCLES = "notified_cycles_set"
    private const val KEY_LAST_CHECK_MILLIS = "last_check_millis"
    private const val KEY_LAST_NOTIFIED_COUNT = "last_notified_count"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isServiceEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SERVICE_ENABLED, true)

    fun setServiceEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_SERVICE_ENABLED, enabled) }
    }

    fun saveSnapshots(context: Context, snapshots: List<FlatReminderSnapshot>) {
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
                }
            )
        }
        prefs(context).edit { putString(KEY_SNAPSHOTS_JSON, arr.toString()) }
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
                            dueDayOfMonth = obj.optInt("dueDayOfMonth", 1),
                            settledThisCycle = obj.optBoolean("settledThisCycle", false),
                            upiId = obj.optString("upiId")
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

    fun clearNotifiedCycleForFlat(context: Context, flatId: String) {
        val current = prefs(context).getStringSet(KEY_NOTIFIED_CYCLES, emptySet()) ?: return
        val updated = current.filterNot { it.startsWith("$flatId::") }.toSet()
        prefs(context).edit { putStringSet(KEY_NOTIFIED_CYCLES, updated) }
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
        prefs(context).edit {
            remove(KEY_SNAPSHOTS_JSON)
            remove(KEY_NOTIFIED_CYCLES)
            remove(KEY_LAST_CHECK_MILLIS)
            remove(KEY_LAST_NOTIFIED_COUNT)
        }
    }
}
