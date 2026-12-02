package com.example.data.domain

import java.util.Locale

object SearchHistorySanitizer {
    private const val MAX_QUERY_LENGTH = 80

    private val sensitivePatterns = listOf(
        Regex("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}"), // JWT
        Regex("(?i)\\bbearer\\s+[A-Za-z0-9._-]{8,}"),
        Regex("(?i)\\b(sk-|pk_|rk_|AIza|ghp_|gho_|xoxb-|sbp_|sb_secret_|sb_publishable_)[A-Za-z0-9_-]{6,}"),
        Regex("(?i)(password|passwd|passphrase|secret|api[_-]?key|access[_-]?token|refresh[_-]?token|client[_-]?secret|session[_-]?token)\\s*[:=]"),
        Regex("(?i)[?&](token|apikey|api_key|key|secret|auth)="),
        Regex("(?i)^authorization\\s*:")
    )

    fun sanitize(raw: String?): String? {
        if (raw == null) return null
        val collapsed = raw
            .replace("||", " ")
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (collapsed.length < 2 || collapsed.length > MAX_QUERY_LENGTH) return null
        if (sensitivePatterns.any { it.containsMatchIn(collapsed) }) return null
        return collapsed
    }

    fun normalizeKey(raw: String?): String? {
        return sanitize(raw)?.lowercase(Locale.ROOT)
    }

    fun mergeOrderedHistory(
        primary: List<String>,
        secondary: List<String> = emptyList(),
        maxItems: Int = 15
    ): List<String> {
        val seenKeys = HashSet<String>()
        val result = ArrayList<String>(maxItems)
        for (item in primary + secondary) {
            val cleaned = sanitize(item) ?: continue
            val key = cleaned.lowercase(Locale.ROOT)
            if (seenKeys.add(key)) {
                result.add(cleaned)
                if (result.size >= maxItems) break
            }
        }
        return result
    }
}
