package com.groupchaos.app.alerts

import java.util.Locale

/**
 * Pure Kotlin case-insensitive, punctuation-tolerant, word-boundary matcher
 * supporting single keywords (e.g. "ai", "CS301") and multi-word phrases
 * (e.g. "lab cancelled", "room changed").
 */
object KeywordMatcher {

    val STARTER_WORDS: List<String> = listOf(
        "cancelled",
        "postponed",
        "rescheduled",
        "deadline",
        "shift",
        "venue",
        "exam",
        "quiz",
        "submission"
    )

    private val INVISIBLE_MARKS = Regex("""[\u200E\u200F\u202A-\u202E\u2066-\u2069\uFEFF]""")
    private val NON_STANDARD_SPACES = Regex("""[\u00A0\u202F]+""")
    private val MULTI_WHITESPACE = Regex("""\s+""")

    fun normalizeDisplay(raw: String): String {
        val noMarks = INVISIBLE_MARKS.replace(raw, "")
        val stdSpaces = NON_STANDARD_SPACES.replace(noMarks, " ")
        return MULTI_WHITESPACE.replace(stdSpaces, " ").trim()
    }

    fun normalizeKey(raw: String): String =
        normalizeDisplay(raw).lowercase(Locale.US)

    fun matches(text: String, watchWords: Collection<String>): Boolean =
        findMatches(text, watchWords, stopAfterFirst = true).isNotEmpty()

    fun findMatches(
        text: String,
        watchWords: Collection<String>,
        stopAfterFirst: Boolean = false
    ): List<String> {
        if (watchWords.isEmpty()) return emptyList()
        val normalizedText = normalizeMessageText(text)
        if (normalizedText.isEmpty()) return emptyList()

        val matched = mutableListOf<String>()
        val seenKeys = HashSet<String>()

        for (rawWord in watchWords) {
            val display = normalizeDisplay(rawWord)
            if (display.isEmpty()) continue
            val key = display.lowercase(Locale.US)
            if (!seenKeys.add(key)) continue

            val regex = buildBoundaryRegex(display) ?: continue
            if (regex.containsMatchIn(normalizedText)) {
                matched.add(display)
                if (stopAfterFirst) return matched
            }
        }
        return matched
    }

    private fun buildBoundaryRegex(normalizedPhrase: String): Regex? {
        val parts = normalizedPhrase.split(' ').filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        val joined = parts.joinToString(separator = """[^\p{L}\p{N}]+""") { Regex.escape(it) }
        return Regex(
            """(?<![\p{L}\p{N}])$joined(?![\p{L}\p{N}])""",
            RegexOption.IGNORE_CASE
        )
    }

    private fun normalizeMessageText(raw: String): String {
        val noMarks = INVISIBLE_MARKS.replace(raw, "")
        return NON_STANDARD_SPACES.replace(noMarks, " ").trim()
    }
}
