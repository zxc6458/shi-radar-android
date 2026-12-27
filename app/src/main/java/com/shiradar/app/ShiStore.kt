package com.shiradar.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ShiStore(private val context: Context) {
    private val prefs = context.getSharedPreferences("shi_radar_prefs", Context.MODE_PRIVATE)
    private val itemsFile = File(context.filesDir, "shi_items.json")

    var serverUrl: String
        get() = prefs.getString("server_url", "") ?: ""
        set(value) = prefs.edit().putString("server_url", value.trim().trimEnd('/')).apply()

    var passcode: String
        get() = prefs.getString("passcode", "") ?: ""
        set(value) = prefs.edit().putString("passcode", value.trim()).apply()

    var minMentionPct: Int
        get() = prefs.getInt("min_mention_pct", 30)
        set(value) = prefs.edit().putInt("min_mention_pct", value.coerceIn(0, 100)).apply()

    @Synchronized
    fun getItems(): JSONArray {
        if (!itemsFile.exists()) return JSONArray()
        return try {
            JSONArray(itemsFile.readText(Charsets.UTF_8))
        } catch (_: Exception) {
            JSONArray()
        }
    }

    @Synchronized
    fun upsertItem(item: JSONObject) {
        val current = getItems()
        val id = item.optString("id")
        val updated = JSONArray()
        updated.put(item)
        for (i in 0 until current.length()) {
            val old = current.optJSONObject(i) ?: continue
            if (old.optString("id") != id) {
                updated.put(old)
            }
            if (updated.length() >= 300) break
        }
        itemsFile.writeText(updated.toString(), Charsets.UTF_8)
    }

    @Synchronized
    fun deleteItem(id: String) {
        val current = getItems()
        val next = JSONArray()
        for (i in 0 until current.length()) {
            val old = current.optJSONObject(i) ?: continue
            if (old.optString("id") != id) next.put(old)
        }
        itemsFile.writeText(next.toString(), Charsets.UTF_8)
    }

    @Synchronized
    fun clearAll() {
        itemsFile.writeText("[]", Charsets.UTF_8)
    }
}
