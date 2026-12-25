package com.groupchaos.app.search

import com.groupchaos.app.cards.CardPresentationLogic
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.data.db.VaultItemEntity
import com.groupchaos.app.photos.OcrAcademicFlag
import com.groupchaos.app.vault.VaultItemType
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * Pure Kotlin offline search engine over active schedule/deadline cards and Vault items.
 * Supports English + Hinglish natural queries, relative/explicit dates, filler stripping,
 * and ranked human-readable answers with zero network calls.
 */
object OfflineSearchEngine {

    sealed interface SearchResultItem {
        val answerText: String
        val sourceText: String
        val timestampMillis: Long
        val score: Int

        data class CardHit(
            val cardWithHistory: ScheduleCardWithHistory,
            override val answerText: String,
            override val sourceText: String,
            override val timestampMillis: Long,
            override val score: Int
        ) : SearchResultItem

        data class VaultHit(
            val item: VaultItemEntity,
            override val answerText: String,
            override val sourceText: String,
            override val timestampMillis: Long,
            override val score: Int
        ) : SearchResultItem
    }

    private val ISO_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    private val INVISIBLE_MARKS = setOf(
        '\uFEFF', '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E'
    )

    private val FILLER_WORDS = setOf(
        "ki", "ka", "ke", "ko", "me", "mein",
        "for", "of", "on", "in", "at", "the",
        "what", "when", "where", "kab", "kahan",
        "kya", "hai", "hain", "hoga", "hogi"
    )

    private val DEADLINE_QUERY_TOKENS = setOf(
        "deadline", "deadlines", "due", "submission", "submissions", "submit"
    )

    private val SCHEDULE_GENERIC_TOKENS = setOf(
        "class", "classes", "lecture", "lectures", "lec", "schedule", "session", "sessions"
    )

    private val SCHEDULE_SYNONYM_TOKENS = setOf(
        "class", "classes", "lecture", "lectures", "lec", "tutorial", "tutorials",
        "tut", "lab", "labs", "seminar", "workshop", "session", "sessions", "remedial"
    )

    private val VENUE_QUERY_TOKENS = setOf(
        "venue", "room", "hall", "location", "place"
    )

    private val TIME_QUERY_TOKENS = setOf(
        "time", "timing", "timings", "baje"
    )

    private val CANCEL_QUERY_TOKENS = setOf(
        "cancel", "cancelled", "canceled", "postponed"
    )

    private val REVIEW_QUERY_TOKENS = setOf(
        "unconfirmed", "review", "tentative", "pending"
    )

    private val LINK_QUERY_TOKENS = setOf("link", "links", "url", "urls")
    private val FILE_QUERY_TOKENS = setOf("file", "files", "document", "documents")
    private val PHOTO_QUERY_TOKENS = setOf(
        "photo", "photos", "image", "images", "pic", "pics", "screenshot", "screenshots"
    )

    private val MONTH_NAMES_MAP = mapOf(
        "jan" to Month.JANUARY, "january" to Month.JANUARY,
        "feb" to Month.FEBRUARY, "february" to Month.FEBRUARY,
        "mar" to Month.MARCH, "march" to Month.MARCH,
        "apr" to Month.APRIL, "april" to Month.APRIL,
        "may" to Month.MAY,
        "jun" to Month.JUNE, "june" to Month.JUNE,
        "jul" to Month.JULY, "july" to Month.JULY,
        "aug" to Month.AUGUST, "august" to Month.AUGUST,
        "sep" to Month.SEPTEMBER, "sept" to Month.SEPTEMBER, "september" to Month.SEPTEMBER,
        "oct" to Month.OCTOBER, "october" to Month.OCTOBER,
        "nov" to Month.NOVEMBER, "november" to Month.NOVEMBER,
        "dec" to Month.DECEMBER, "december" to Month.DECEMBER
    )

    private val WEEKDAY_MAP = mapOf(
        "monday" to DayOfWeek.MONDAY, "mon" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY, "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY,
        "wednesday" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "thu" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY,
        "saturday" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY, "sun" to DayOfWeek.SUNDAY
    )

    private val EXPLICIT_DATE_DMY_REGEX = Regex(
        """\b(\d{1,2})[/\-](\d{1,2})(?:[/\-](\d{2,4}))?\b"""
    )

    private val DAY_MONTH_REGEX = Regex(
        """\b(\d{1,2})(?:st|nd|rd|th)?\s+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)(?:\s+(\d{4}))?\b""",
        RegexOption.IGNORE_CASE
    )

    private val MONTH_DAY_REGEX = Regex(
        """\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+(\d{1,2})(?:st|nd|rd|th)?(?:,?\s+(\d{4}))?\b""",
        RegexOption.IGNORE_CASE
    )

    private val WEEKDAY_REGEX = Regex(
        """\b(?:(next)\s+)?(monday|mon|tuesday|tues?|wednesday|wed|thursday|thurs?|friday|fri|saturday|sat|sunday|sun)(?:'s|’s)?\b""",
        RegexOption.IGNORE_CASE
    )

    private val DATE_TOKEN_REGEX = Regex(
        """\b(?:parso|parson|day\s+after\s+tomorrow|kal|tomorrow|aaj|today)(?:'s|’s)?\b|\b\d{1,2}[/\-]\d{1,2}(?:[/\-]\d{2,4})?\b|\b\d{1,2}(?:st|nd|rd|th)?\s+(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)(?:\s+\d{4})?\b|\b(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+\d{1,2}(?:st|nd|rd|th)?(?:,?\s+\d{4})?\b|\b(?:next\s+)?(?:monday|mon|tuesday|tues?|wednesday|wed|thursday|thurs?|friday|fri|saturday|sat|sunday|sun)(?:'s|’s)?\b""",
        RegexOption.IGNORE_CASE
    )

    private val ALPHA_DIGIT_SPLIT_REGEX = Regex("""(?<=[a-z])(?=\d)|(?<=\d)(?=[a-z])""")

    private data class ParsedQuery(
        val targetDates: Set<LocalDate>,
        val targetDateIsos: Set<String>,
        val rawDateWords: List<String>,
        val tokens: List<String>
    )

    private data class IndexedField(
        val normalizedText: String,
        val tokens: Set<String>
    )

    fun search(
        query: String,
        cards: List<ScheduleCardWithHistory>,
        vaultItems: List<VaultItemEntity>,
        today: LocalDate = LocalDate.now(ZoneId.systemDefault()),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<SearchResultItem> {
        val cleaned = normalizeText(query).lowercase(Locale.US)
        if (cleaned.isEmpty()) return emptyList()

        val parsed = parseQuery(cleaned, today)
        if (parsed.targetDates.isEmpty() && parsed.tokens.isEmpty()) {
            return emptyList()
        }

        val results = mutableListOf<SearchResultItem>()
        val asksForScheduledLab = parsed.targetDates.isNotEmpty() &&
            parsed.tokens.any { it == "lab" || it == "labs" } &&
            parsed.tokens.none { it in DEADLINE_QUERY_TOKENS }

        for (cardWithHistory in cards) {
            val card = cardWithHistory.card
            if (asksForScheduledLab && card.type != CardType.SCHEDULE.name) continue
            if (card.mergedIntoCardId != null || card.status == CardStatus.DISMISSED.name) {
                continue
            }
            val score = scoreCard(cardWithHistory, parsed, today) ?: continue
            val timestamp = if (card.sourceTime > 0L) card.sourceTime else card.updatedAt
            results.add(
                SearchResultItem.CardHit(
                    cardWithHistory = cardWithHistory,
                    answerText = formatCardAnswer(card, today),
                    sourceText = formatSourceText(card.sourceSender, card.groupName),
                    timestampMillis = timestamp,
                    score = score
                )
            )
        }

        for (item in vaultItems) {
            val score = scoreVaultItem(item, parsed, zoneId) ?: continue
            results.add(
                SearchResultItem.VaultHit(
                    item = item,
                    answerText = formatVaultAnswer(item),
                    sourceText = formatSourceText(item.sender, item.groupName),
                    timestampMillis = item.timestamp,
                    score = score
                )
            )
        }

        return results.sortedWith(
            compareByDescending<SearchResultItem> { it.score }
                .thenByDescending { it.timestampMillis }
        )
    }

    private fun parseQuery(cleaned: String, today: LocalDate): ParsedQuery {
        val targetDates = linkedSetOf<LocalDate>()
        val rawDateWords = mutableListOf<String>()
        val consumedRanges = mutableListOf<IntRange>()

        for (match in DATE_TOKEN_REGEX.findAll(cleaned)) {
            val rawLower = match.value.lowercase(Locale.US).trim()
            val resolved = resolveDateToken(rawLower, today) ?: continue
            targetDates.add(resolved)
            consumedRanges.add(match.range)
            rawDateWords.addAll(tokenizeText(rawLower))
        }

        val masked = buildString(cleaned.length) {
            for (i in cleaned.indices) {
                val inDate = consumedRanges.any { i in it }
                append(if (inDate) ' ' else cleaned[i])
            }
        }

        // Match course codes such as CS301 against both CS301 and CS-301.
        val tokens = tokenizeText(masked, includeCompoundTokens = false)
            .filterNot { it in FILLER_WORDS }
            .distinct()

        return ParsedQuery(
            targetDates = targetDates,
            targetDateIsos = targetDates.map { it.format(ISO_DATE_FMT) }.toSet(),
            rawDateWords = rawDateWords.distinct(),
            tokens = tokens
        )
    }

    private fun scoreCard(
        cardWithHistory: ScheduleCardWithHistory,
        parsed: ParsedQuery,
        today: LocalDate
    ): Int? {
        val card = cardWithHistory.card
        val subjectField = indexField(card.subject)
        val titleField = indexField(card.title)
        val venueField = indexField(card.venue.orEmpty())
        val groupField = indexField(card.groupName)
        val senderField = indexField(card.sourceSender)
        val excerptField = indexField(card.sourceExcerpt)
        val historyText = cardWithHistory.history.joinToString(" ") { entry ->
            listOfNotNull(entry.oldValue, entry.newValue, entry.sourceExcerpt).joinToString(" ")
        }
        val historyField = indexField(historyText)

        val allFields = listOf(
            subjectField,
            titleField,
            venueField,
            groupField,
            senderField,
            excerptField,
            historyField
        )

        var score = when (card.status) {
            CardStatus.CONFIRMED.name -> 10
            CardStatus.CANCELLED.name -> 8
            CardStatus.UNCONFIRMED.name, CardStatus.NEEDS_REVIEW.name -> 6
            else -> 4
        }

        if (parsed.targetDateIsos.isNotEmpty()) {
            val eventDate = card.eventDate?.trim()
            val matchesStructuredDate = eventDate != null && eventDate in parsed.targetDateIsos
            val matchesRawDateWord = eventDate == null &&
                parsed.rawDateWords.isNotEmpty() &&
                parsed.rawDateWords.all { rawWord ->
                    allFields.any { fieldMatchesToken(it, rawWord) > 0 }
                }

            if (matchesStructuredDate) {
                score += 120
            } else if (matchesRawDateWord) {
                score += 55
            } else {
                return null
            }
        }

        for (token in parsed.tokens) {
            var tokenScore = 0

            tokenScore = maxOf(tokenScore, fieldMatchesToken(subjectField, token) * 70 / 2)
            tokenScore = maxOf(tokenScore, fieldMatchesToken(titleField, token) * 65 / 2)
            tokenScore = maxOf(tokenScore, fieldMatchesToken(venueField, token) * 50 / 2)
            tokenScore = maxOf(tokenScore, fieldMatchesToken(groupField, token) * 35 / 2)
            tokenScore = maxOf(tokenScore, fieldMatchesToken(senderField, token) * 25 / 2)
            tokenScore = maxOf(tokenScore, fieldMatchesToken(excerptField, token) * 20 / 2)
            tokenScore = maxOf(tokenScore, fieldMatchesToken(historyField, token) * 12 / 2)

            if (token in DEADLINE_QUERY_TOKENS && card.type == CardType.DEADLINE.name) {
                tokenScore = maxOf(tokenScore, 55)
            }
            if (token in SCHEDULE_GENERIC_TOKENS && card.type == CardType.SCHEDULE.name) {
                val hasSynonym = SCHEDULE_SYNONYM_TOKENS.any { syn ->
                    syn in titleField.tokens || syn in excerptField.tokens
                }
                tokenScore = maxOf(tokenScore, if (hasSynonym) 45 else 30)
            }
            if (token in VENUE_QUERY_TOKENS && !card.venue.isNullOrBlank()) {
                tokenScore = maxOf(tokenScore, 40)
            }
            if (token in TIME_QUERY_TOKENS && !card.eventTime.isNullOrBlank()) {
                tokenScore = maxOf(tokenScore, 30)
            }
            if (token in CANCEL_QUERY_TOKENS && card.status == CardStatus.CANCELLED.name) {
                tokenScore = maxOf(tokenScore, 75)
            }
            if (token in REVIEW_QUERY_TOKENS &&
                (card.status == CardStatus.UNCONFIRMED.name || card.status == CardStatus.NEEDS_REVIEW.name)
            ) {
                tokenScore = maxOf(tokenScore, 45)
            }

            if (tokenScore == 0) {
                return null
            }
            score += tokenScore
        }

        val parsedDate = CardPresentationLogic.parseLocalDate(card.eventDate)
        score += when {
            parsedDate == today -> 12
            parsedDate == today.plusDays(1) -> 10
            parsedDate != null && !parsedDate.isBefore(today) -> 6
            else -> 0
        }
        if (card.type == CardType.DEADLINE.name && !card.isCompleted) {
            score += 4
        }

        return score
    }

    private fun scoreVaultItem(
        item: VaultItemEntity,
        parsed: ParsedQuery,
        zoneId: ZoneId
    ): Int? {
        val displayField = indexField(item.matchedDisplayName.orEmpty())
        val valueField = indexField(item.value)
        val ocrField = indexField(item.ocrFlags.orEmpty())
        val groupField = indexField(item.groupName)
        val senderField = indexField(item.sender)

        val allFields = listOf(displayField, valueField, ocrField, groupField, senderField)
        val itemType = VaultItemType.fromStored(item.type) ?: VaultItemType.FILE

        var score = 4

        if (parsed.targetDates.isNotEmpty()) {
            val itemDate = Instant.ofEpochMilli(item.timestamp).atZone(zoneId).toLocalDate()
            val matchesItemDate = itemDate in parsed.targetDates
            val matchesDateInText = parsed.rawDateWords.isNotEmpty() &&
                parsed.rawDateWords.all { rawWord ->
                    allFields.any { fieldMatchesToken(it, rawWord) > 0 }
                }

            if (matchesItemDate) {
                score += 90
            } else if (matchesDateInText) {
                score += 45
            } else {
                return null
            }
        }

        for (token in parsed.tokens) {
            var tokenScore = 0

            tokenScore = maxOf(tokenScore, fieldMatchesToken(displayField, token) * 65 / 2)
            tokenScore = maxOf(tokenScore, fieldMatchesToken(valueField, token) * 60 / 2)
            tokenScore = maxOf(tokenScore, fieldMatchesToken(ocrField, token) * 55 / 2)
            tokenScore = maxOf(tokenScore, fieldMatchesToken(groupField, token) * 35 / 2)
            tokenScore = maxOf(tokenScore, fieldMatchesToken(senderField, token) * 25 / 2)

            if (token in LINK_QUERY_TOKENS && itemType == VaultItemType.LINK) {
                tokenScore = maxOf(tokenScore, 40)
            }
            if (token in FILE_QUERY_TOKENS && itemType == VaultItemType.FILE) {
                tokenScore = maxOf(tokenScore, 40)
            }
            if (token in PHOTO_QUERY_TOKENS && itemType == VaultItemType.PHOTO) {
                tokenScore = maxOf(tokenScore, 40)
            }

            if (tokenScore == 0) {
                return null
            }
            score += tokenScore
        }

        if (itemType == VaultItemType.PHOTO && !item.matchedUri.isNullOrBlank()) {
            score += 5
        }

        return score
    }

    /**
     * Returns 2 for an exact token match, 1 for a substring match (for tokens >= 3 chars), or 0.
     */
    private fun fieldMatchesToken(field: IndexedField, token: String): Int {
        if (field.tokens.isEmpty()) return 0
        if (token in field.tokens) return 2
        if (token.length >= 3) {
            if (field.tokens.any { it.contains(token) } || field.normalizedText.contains(token)) {
                return 1
            }
        }
        return 0
    }

    private fun indexField(raw: String): IndexedField {
        val normalized = normalizeText(raw).lowercase(Locale.US)
        if (normalized.isEmpty()) return IndexedField("", emptySet())
        return IndexedField(normalized, tokenizeText(normalized).toSet())
    }

    private fun tokenizeText(rawLower: String, includeCompoundTokens: Boolean = true): List<String> {
        if (rawLower.isBlank()) return emptyList()
        val out = mutableListOf<String>()
        val baseParts = rawLower
            .replace("'s", "")
            .replace("’s", "")
            .split(Regex("""[^a-z0-9]+"""))
        for (part in baseParts) {
            if (part.isEmpty()) continue
            val subParts = part.split(ALPHA_DIGIT_SPLIT_REGEX)
            if (includeCompoundTokens && subParts.size > 1) {
                out.add(part)
            }
            out.addAll(subParts)
        }
        return out
    }

    private fun normalizeText(raw: String): String {
        val stripped = buildString(raw.length) {
            for (ch in raw) {
                when (ch) {
                    in INVISIBLE_MARKS -> Unit
                    '\u202F', '\u00A0' -> append(' ')
                    else -> append(ch)
                }
            }
        }
        return stripped.replace(Regex("""\s+"""), " ").trim()
    }

    private fun resolveDateToken(tokenLower: String, baseDate: LocalDate): LocalDate? {
        val clean = tokenLower
            .removeSuffix("'s")
            .removeSuffix("’s")
            .trim()
        return when (clean) {
            "today", "aaj" -> baseDate
            "tomorrow", "kal" -> baseDate.plusDays(1)
            "parso", "parson", "day after tomorrow" -> baseDate.plusDays(2)
            else -> {
                DAY_MONTH_REGEX.matchEntire(clean)?.let { m ->
                    val day = m.groupValues[1].toIntOrNull() ?: return null
                    val month = MONTH_NAMES_MAP[m.groupValues[2]] ?: return null
                    val explicitYear = m.groupValues[3].toIntOrNull()
                    return safeMonthDayDate(baseDate, month, day, explicitYear)
                }
                MONTH_DAY_REGEX.matchEntire(clean)?.let { m ->
                    val month = MONTH_NAMES_MAP[m.groupValues[1]] ?: return null
                    val day = m.groupValues[2].toIntOrNull() ?: return null
                    val explicitYear = m.groupValues[3].toIntOrNull()
                    return safeMonthDayDate(baseDate, month, day, explicitYear)
                }
                EXPLICIT_DATE_DMY_REGEX.matchEntire(clean)?.let { m ->
                    val day = m.groupValues[1].toIntOrNull() ?: return null
                    val monthVal = m.groupValues[2].toIntOrNull() ?: return null
                    if (monthVal !in 1..12 || day !in 1..31) return null
                    val rawYear = m.groupValues[3].toIntOrNull()
                    val year = when {
                        rawYear == null -> null
                        rawYear < 100 -> 2000 + rawYear
                        else -> rawYear
                    }
                    return safeMonthDayDate(baseDate, Month.of(monthVal), day, year)
                }
                WEEKDAY_REGEX.matchEntire(clean)?.let { m ->
                    val hasNext = m.groupValues[1].equals("next", ignoreCase = true)
                    val dow = WEEKDAY_MAP[m.groupValues[2].lowercase(Locale.US)] ?: return null
                    return if (hasNext) {
                        baseDate.with(TemporalAdjusters.next(dow))
                    } else if (baseDate.dayOfWeek == dow) {
                        baseDate
                    } else {
                        baseDate.with(TemporalAdjusters.next(dow))
                    }
                }
                null
            }
        }
    }

    private fun safeMonthDayDate(
        baseDate: LocalDate,
        month: Month,
        day: Int,
        explicitYear: Int?
    ): LocalDate? {
        return runCatching {
            if (explicitYear != null) {
                LocalDate.of(explicitYear, month, day)
            } else {
                val thisYear = LocalDate.of(baseDate.year, month, day)
                if (thisYear.isBefore(baseDate.minusMonths(6))) {
                    thisYear.plusYears(1)
                } else {
                    thisYear
                }
            }
        }.getOrNull()
    }

    private fun formatCardAnswer(card: ScheduleCardEntity, today: LocalDate): String {
        val dateLabel = if (card.eventDate != null) {
            CardPresentationLogic.formatDateLabel(card.eventDate, today)
        } else {
            null
        }
        val timeLabel = card.eventTime?.let { CardPresentationLogic.formatTimeLabel(it) }
        val venueLabel = card.venue?.takeIf { it.isNotBlank() }

        return when {
            card.status == CardStatus.CANCELLED.name -> {
                listOfNotNull("Cancelled", dateLabel, timeLabel, venueLabel)
                    .joinToString(" · ")
            }
            card.type == CardType.DEADLINE.name -> {
                if (card.isCompleted) {
                    listOfNotNull("Done", dateLabel ?: "Completed", timeLabel, venueLabel)
                        .joinToString(" · ")
                } else if (dateLabel != null) {
                    listOfNotNull("Due $dateLabel", timeLabel, venueLabel)
                        .joinToString(" · ")
                } else {
                    listOfNotNull("Deadline", timeLabel ?: "Date unconfirmed", venueLabel)
                        .joinToString(" · ")
                }
            }
            else -> {
                val resolvedDate = dateLabel ?: "Date unconfirmed"
                val resolvedTime = timeLabel ?: if (card.status == CardStatus.UNCONFIRMED.name) {
                    "Time unconfirmed"
                } else {
                    null
                }
                val prefix = if (card.status == CardStatus.NEEDS_REVIEW.name) "Needs review" else null
                listOfNotNull(prefix, resolvedDate, resolvedTime, venueLabel)
                    .joinToString(" · ")
            }
        }
    }

    private fun formatVaultAnswer(item: VaultItemEntity): String {
        val displayValue = item.matchedDisplayName?.takeIf { it.isNotBlank() } ?: item.value
        val ocrFlags = OcrAcademicFlag.parse(item.ocrFlags)
        return if (ocrFlags.isNotEmpty()) {
            "$displayValue · ${ocrFlags.joinToString(", ") { it.label }}"
        } else {
            displayValue
        }
    }

    private fun formatSourceText(sender: String, groupName: String): String {
        val s = sender.trim()
        val g = groupName.trim()
        return when {
            s.isNotEmpty() && g.isNotEmpty() -> "From $s in $g"
            s.isNotEmpty() -> "From $s"
            g.isNotEmpty() -> "In $g"
            else -> "Saved locally"
        }
    }
}
