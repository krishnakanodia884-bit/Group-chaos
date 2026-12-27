package com.groupchaos.app.learning

import java.util.Locale

/** Suggestions only. A word can be a name, so candidates must never be uploaded without review. */
object KeywordCandidates {
    private val links = Regex("(?i)\\b(?:https?://|www\\.)\\S+|\\b[\\w-]+(?:\\.[\\w-]+)+\\S*")
    private val words = Regex("[\\p{L}]{3,32}")
    private val common = setOf(
        "the", "and", "for", "you", "your", "are", "was", "will", "with", "this", "that", "have", "from", "please", "hai", "hain", "aur", "mein", "karo", "kar", "hoga"
    )

    fun extract(message: String, existing: Collection<String> = emptyList()): List<String> {
        val known = existing.map { it.trim().lowercase(Locale.ROOT) }.toSet()
        return words.findAll(message.replace(links, " "))
            .map { it.value.lowercase(Locale.ROOT) }
            .filter { it !in common && it !in known }
            .distinct()
            .take(20)
            .toList()
    }
}
