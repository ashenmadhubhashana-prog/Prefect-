package com.example.data

import android.content.Context
import com.example.core.OfflineScanEvent
import org.json.JSONArray
import org.json.JSONObject

class OfflineScanQueueStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): List<OfflineScanEvent> {
        val raw = prefs.getString(KEY_QUEUE, "[]") ?: "[]"
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        OfflineScanEvent(
                            clientEventId = obj.getString("clientEventId"),
                            guildId = obj.getString("guildId"),
                            rawToken = obj.getString("rawToken"),
                            recordType = obj.getString("recordType"),
                            dutyId = obj.optString("dutyId", ""),
                            source = obj.optString("source", "QR"),
                            scannedAtMs = obj.getLong("scannedAtMs"),
                            dateKey = obj.getString("dateKey"),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun enqueue(event: OfflineScanEvent): Boolean {
        val current = loadAll()
        // Duplicate prevention: ignore exact same guild+token+type+date+duty
        val isDuplicate = current.any {
            it.guildId == event.guildId &&
                it.rawToken == event.rawToken &&
                it.recordType == event.recordType &&
                it.dateKey == event.dateKey &&
                it.dutyId == event.dutyId
        }
        if (isDuplicate) return false
        saveAll(current + event)
        return true
    }

    fun remove(clientEventId: String) {
        saveAll(loadAll().filterNot { it.clientEventId == clientEventId })
    }

    fun clearForSignOut() {
        prefs.edit().remove(KEY_QUEUE).apply()
    }

    private fun saveAll(items: List<OfflineScanEvent>) {
        val arr = JSONArray()
        items.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("clientEventId", e.clientEventId)
                    put("guildId", e.guildId)
                    put("rawToken", e.rawToken)
                    put("recordType", e.recordType)
                    put("dutyId", e.dutyId)
                    put("source", e.source)
                    put("scannedAtMs", e.scannedAtMs)
                    put("dateKey", e.dateKey)
                }
            )
        }
        prefs.edit().putString(KEY_QUEUE, arr.toString()).apply()
    }

    private companion object {
        const val PREFS_NAME = "uniguild_offline_queue"
        const val KEY_QUEUE = "queued_scans_json"
    }
}
