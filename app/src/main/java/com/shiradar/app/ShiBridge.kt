package com.shiradar.app

import android.webkit.JavascriptInterface
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.Executors

class ShiBridge(
    private val store: ShiStore,
    private val onOpenUrl: (String) -> Unit,
    private val onFeedChanged: () -> Unit,
) {
    private val io = Executors.newSingleThreadExecutor()

    @JavascriptInterface
    fun submitItem(payloadJson: String, force: Boolean): String {
        return try {
            val payload = JSONObject(payloadJson)
            val platform = payload.optString("platform", "douyin")
            val title = payload.optString("title").ifBlank { payload.optString("url") }
            val url = payload.optString("url")
            val comments = payload.optJSONArray("comments") ?: JSONArray()

            val scored = ShiScorer.score(platform, title, comments)
            val isSpam = scored.optBoolean("is_spam", false)
            val mentionRate = scored.optDouble("mention_rate", 0.0)
            val scoreVal = scored.optDouble("score", 0.0)
            val minRate = store.minMentionPct / 100.0

            val qualifies = force || (!isSpam && (mentionRate >= minRate || scoreVal >= 35.0))
            if (!qualifies) {
                return JSONObject().apply {
                    put("saved", false)
                    put("reason", if (isSpam) "spam" else "below_threshold")
                    put("mention_rate", mentionRate)
                    put("score", scoreVal)
                    put("flavor_label", scored.optString("flavor_label"))
                }.toString()
            }

            val id = sha1("$platform|$url").take(16)
            val savedObj = JSONObject().apply {
                put("id", id)
                put("platform", platform)
                put("content_type", payload.optString("content_type", "video"))
                put("title", title.take(220))
                put("author", payload.optString("author").ifBlank { "匿名" })
                put("url", url)
                put("cover_url", payload.optString("cover_url"))
                put("media", payload.optJSONArray("media") ?: JSONArray())
                put("score", scoreVal)
                put("mention_rate", mentionRate)
                put("flavor_tier", scored.optString("flavor_tier"))
                put("flavor_label", scored.optString("flavor_label"))
                put("sample_comments", scored.optJSONArray("sample_comments") ?: JSONArray())
                put("created_at", System.currentTimeMillis())
            }
            store.upsertItem(savedObj)
            onFeedChanged()

            // Optional sync to shared friend server
            val remote = store.serverUrl
            if (remote.isNotBlank()) {
                io.execute { pushToServer(remote, payload, force) }
            }

            JSONObject().apply {
                put("saved", true)
                put("mention_rate", mentionRate)
                put("score", scoreVal)
                put("flavor_label", scored.optString("flavor_label"))
            }.toString()
        } catch (e: Exception) {
            JSONObject().apply {
                put("saved", false)
                put("reason", e.message ?: "error")
            }.toString()
        }
    }

    @JavascriptInterface
    fun getItems(): String = store.getItems().toString()

    @JavascriptInterface
    fun deleteItem(id: String) {
        store.deleteItem(id)
        onFeedChanged()
    }

    @JavascriptInterface
    fun openInBrowser(url: String) {
        onOpenUrl(url)
    }

    @JavascriptInterface
    fun getConfig(): String {
        return JSONObject().apply {
            put("min_mention_pct", store.minMentionPct)
            put("server_url", store.serverUrl)
        }.toString()
    }

    private fun pushToServer(serverBase: String, payload: JSONObject, force: Boolean) {
        try {
            val conn = (URL("$serverBase/api/items").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 8000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                if (store.passcode.isNotBlank()) {
                    setRequestProperty("X-Passcode", store.passcode)
                }
            }
            payload.put("source", "extension")
            payload.put("only_if_matched", !force)
            payload.put("min_mention_rate", store.minMentionPct / 100.0)
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(payload.toString()) }
            conn.responseCode
            conn.disconnect()
        } catch (_: Exception) {
            // Keep local save resilient even when remote server is offline
        }
    }

    private fun sha1(input: String): String {
        val md = MessageDigest.getInstance("SHA-1").digest(input.toByteArray(Charsets.UTF_8))
        return md.joinToString("") { "%02x".format(it) }
    }
}
