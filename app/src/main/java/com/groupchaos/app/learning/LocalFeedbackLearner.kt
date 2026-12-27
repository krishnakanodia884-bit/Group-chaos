package com.groupchaos.app.learning

import com.groupchaos.app.data.MessageHasher
import com.groupchaos.app.data.db.MessageEntity
import com.groupchaos.app.data.db.TrustedSenderEntity
import java.util.Locale

data class TrustedSenderCandidate(
    val groupId: Long,
    val groupName: String,
    val senderName: String,
    val normalizedSender: String,
    val importantCount: Int
)

data class LocalLearnedSuggestions(
    val watchWords: List<String>,
    val trustedSenders: List<TrustedSenderCandidate>
)

/**
 * Pure Kotlin local-learning suggester grounded strictly in explicit user "Important" feedback.
 * Never infers negative/hiding rules from "Not important" ratings.
 */
object LocalFeedbackLearner {

    private val EXCLUDED_SENDERS = setOf("you", "whatsapp", "unknown")

    fun normalizeSenderKey(rawSender: String): String =
        MessageHasher.normalizeSender(rawSender)

    fun formatSenderDisplay(rawSender: String): String =
        MessageHasher.normalizeForFingerprint(rawSender)
            .removePrefix("~")
            .trim()

    fun suggestFromMessages(
        messages: List<MessageEntity>,
        existingWatchWords: Collection<String>,
        existingTrustedSenders: Collection<TrustedSenderEntity>,
        maxWords: Int = 10,
        maxSenders: Int = 8
    ): LocalLearnedSuggestions {
        val important = messages.filter { it.importance == 1 }
        if (important.isEmpty()) {
            return LocalLearnedSuggestions(emptyList(), emptyList())
        }

        val wordScores = linkedMapOf<String, Int>()
        for (msg in important) {
            val extracted = KeywordCandidates.extract(msg.text, existingWatchWords)
            for (word in extracted) {
                wordScores[word] = (wordScores[word] ?: 0) + 1
            }
        }
        val rankedWords = wordScores.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(maxWords)
            .map { it.key }

        val knownSenders = existingTrustedSenders
            .map { it.groupId to it.normalizedSender }
            .toSet()

        val senderCounts = linkedMapOf<Pair<Long, String>, MutableList<MessageEntity>>()
        for (msg in important) {
            val cleanDisplay = formatSenderDisplay(msg.sender)
            val normKey = normalizeSenderKey(cleanDisplay)
            if (normKey.isEmpty() || normKey in EXCLUDED_SENDERS) continue
            if ((msg.groupId to normKey) in knownSenders) continue
            senderCounts.getOrPut(msg.groupId to normKey) { mutableListOf() }.add(msg)
        }

        val rankedSenders = senderCounts.entries
            .map { (key, rows) ->
                val latest = rows.maxByOrNull { it.messageTime } ?: rows.first()
                TrustedSenderCandidate(
                    groupId = key.first,
                    groupName = latest.groupName,
                    senderName = formatSenderDisplay(latest.sender),
                    normalizedSender = key.second,
                    importantCount = rows.size
                )
            }
            .sortedWith(
                compareByDescending<TrustedSenderCandidate> { it.importantCount }
                    .thenBy { it.senderName.lowercase(Locale.ROOT) }
            )
            .take(maxSenders)

        return LocalLearnedSuggestions(
            watchWords = rankedWords,
            trustedSenders = rankedSenders
        )
    }
}
