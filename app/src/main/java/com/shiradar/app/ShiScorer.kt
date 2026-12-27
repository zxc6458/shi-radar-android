package com.shiradar.app

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.min

object ShiScorer {
    private val mentionRegex = Regex("""(?:^|[\s,，。！!？?；;：:(\[（【])@([^\s@:：,，。！!？?；;)\]）】]{1,24})""")
    private val stripMentionRegex = Regex("""@[^\s@:：,，。！!？?；;)\]）】]{1,24}""")
    private val punctRegex = Regex("""[\s,，。！!？?；;：:~～…·—\-_()\[\]【】「」"'、/]+""")

    private val blacklistWords = listOf(
        "抽奖", "中奖", "开奖", "抽一个", "抽一位", "抽送", "转发抽奖",
        "互关", "互赞", "互粉", "关我", "回关", "福利", "免费领", "送steam", "送大会员"
    )
    private val spamCommentWords = listOf(
        "接好运", "当分母", "拉低中奖", "分母", "互关", "互赞", "抽我", "万一呢"
    )
    private val hotWords = listOf(
        "典", "逆天", "难绷", "绷不住", "抽象", "神人", "神金", "乐子", "重量级",
        "离谱", "笑死", "不能只有我", "有福同享", "精神状态", "给我干哪来了", "好活",
        "发病", "眼瞎", "味太冲", "没招了", "脑溢血", "太唐", "纯史", "发癫", "小丑"
    )

    fun score(platform: String, title: String, comments: JSONArray): JSONObject {
        var total = 0
        var mentionCount = 0
        var shortMention = 0
        var pureMention = 0
        var spamHits = 0
        var hotHits = 0
        val samples = JSONArray()

        for (i in 0 until comments.length()) {
            val obj = comments.optJSONObject(i) ?: continue
            val text = obj.optString("text").trim()
            if (text.isEmpty()) continue
            total++
            val low = text.lowercase()
            val explicit = obj.optBoolean("has_mention", false)
            val isMention = explicit || (text.contains("@") && mentionRegex.containsMatchIn(text))
            if (isMention) {
                mentionCount++
                val rem = punctRegex.replace(stripMentionRegex.replace(text, ""), "")
                if (rem.length <= 10) shortMention++
                if (rem.length <= 2) pureMention++
            }
            if (spamCommentWords.any { low.contains(it) }) spamHits++
            if (hotWords.any { low.contains(it) }) hotHits++
            if (samples.length() < 6) {
                samples.put(JSONObject().apply {
                    put("text", text.take(200))
                    put("has_mention", isMention)
                })
            }
        }

        val mentionRate = if (total > 0) mentionCount.toDouble() / total else 0.0
        val shortRate = if (total > 0) shortMention.toDouble() / total else 0.0
        val pureRate = if (total > 0) pureMention.toDouble() / total else 0.0
        val titleLow = title.lowercase()
        val isSpam = blacklistWords.any { titleLow.contains(it) } ||
            (total >= 5 && (spamHits.toDouble() / total) >= 0.30)

        val sampleFactor = when {
            total >= 10 -> 1.0
            total >= 3 -> 0.72 + 0.028 * total
            total > 0 -> 0.55 + 0.05 * total
            else -> 0.35
        }
        val hotSig = min(hotHits / 6.0, 1.0)
        val (wM, wS, wP, wH) = when (platform) {
            "tieba" -> listOf(38.0, 18.0, 8.0, 36.0)
            "xiaoheihe" -> listOf(44.0, 20.0, 10.0, 26.0)
            else -> listOf(52.0, 26.0, 12.0, 10.0)
        }
        var scoreVal = (wM * mentionRate + wS * shortRate + wP * pureRate + wH * hotSig) * sampleFactor
        if (isSpam) scoreVal *= 0.22
        val score = ((scoreVal.coerceIn(0.0, 100.0)) * 10.0).toInt() / 10.0

        val (tier, label) = when {
            isSpam -> "spam" to "🚫 疑似噪音"
            score >= 78 || mentionRate >= 0.75 -> "nuclear" to "☢️ 核废料"
            score >= 58 || mentionRate >= 0.55 -> "heavy" to "💩 重度史"
            score >= 36 || mentionRate >= 0.32 -> "mid" to "🤢 够味"
            else -> "mild" to "🫠 微臭"
        }

        return JSONObject().apply {
            put("score", score)
            put("mention_rate", (mentionRate * 10000).toInt() / 10000.0)
            put("short_mention_rate", (shortRate * 10000).toInt() / 10000.0)
            put("flavor_tier", tier)
            put("flavor_label", label)
            put("is_spam", isSpam)
            put("analyzed_count", total)
            put("sample_comments", samples)
        }
    }
}
