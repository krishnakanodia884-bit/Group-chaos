package com.groupchaos.app.cards

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

enum class ExtractedActionIntent {
    NONE,
    ANNOUNCE_OR_UPDATE,
    CANCEL,
    UNCLEAR_NEEDS_REVIEW
}

data class ExtractedCardCandidate(
    val actionIntent: ExtractedActionIntent,
    val type: CardType,
    val title: String,
    val eventDateIso: String?,
    val eventTime24h: String?,
    val ambiguousTimeRaw: String?,
    val venue: String?,
    val status: CardStatus,
    val confidence: CardConfidence,
    val reviewReason: String?,
    val previousDateHint: String?,
    val previousTimeHint: String?,
    val previousVenueHint: String?,
    val topicTokens: Set<String>
)

/**
 * Pure Kotlin rule-based offline extractor for English & Hinglish college logistics.
 * Resolves relative dates ("kal", "tomorrow", "parso", weekdays) from [sentAtMillis],
 * refuses to invent missing values, and leaves uncontextualized Hinglish times ("2 baje")
 * unconfirmed until clarified.
 */
object OfflineCardExtractor {

    private val ISO_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    private val INVISIBLE_MARKS = setOf(
        '\uFEFF', '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E'
    )

    private val JOKE_EMOJIS = listOf("😂", "🤣", "💀", "😭", "😅")

    private val JOKE_PHRASES = listOf(
        "lol", "lmao", "haha", "hahaha", "xd", "bhagwan bharose", "zindabad",
        "next janam", "sleep schedule", "neend", "kidney", "canteen", "chai peene",
        "terrace pe", "terrace", "sapne", "in your dreams", "karwa do",
        "shift kar do", "extend kar do", "cancel karwa", "dhuaan chhod", "aadha message",
        "adha message", "blink karunga"
    )

    private val QUESTION_HINTS = listOf(
        "kya?", " kya ", "kab ", "kab?", "khali hai", "rakh lein", "allowed hai",
        "bhejna", "hai na?", "matlb", "matlab", "kaise", "where is", "when is",
        "which room", "should we", "will there"
    )

    private val SPECULATIVE_HINTS = listOf(
        "shayad", "maybe", "confirm nahi", "not confirmed", "lagta hai",
        "tentative", "probably", "might shift", "might cancel", "rumor", "decide hoke batata"
    )

    private val CANCEL_REGEX = Regex(
        """\b(?:cancelled|canceled|called\s+off|stand\s+cancelled)\b""",
        RegexOption.IGNORE_CASE
    )
    private val NEGATED_CANCEL_REGEX = Regex(
        """\b(?:not|isn't|aren't|wasn't|weren't|won't|wouldn't|hasn't|haven't|ain't|never|no\s+longer|nahi|nahin|mat)\s+(?:be\s+|been\s+|being\s+|getting\s+|get\s+)?(?:cancelled|canceled|called\s+off|stand\s+cancelled)\b|\b(?:cancelled|canceled|cancel)\s+(?:nahi|nahin|mat)\b""",
        RegexOption.IGNORE_CASE
    )
    private val POSTPONED_REGEX = Regex("""\bpostponed\b""", RegexOption.IGNORE_CASE)
    private val NEGATED_POSTPONED_REGEX = Regex(
        """\b(?:not|isn't|aren't|wasn't|weren't|won't|wouldn't|hasn't|haven't|ain't|never|no\s+longer|nahi|nahin|mat)\s+(?:be\s+|been\s+|being\s+|getting\s+|get\s+)?postponed\b|\bpostponed?\s+(?:nahi|nahin|mat)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DEADLINE_REGEX = Regex(
        """\b(?:deadline|last\s+date|due|submission|submissions|submit|upload|uploaded|closes|close|closing|extended|extend|roster|registration|turn\s+in|hand\s+in|homework|hw|worksheet)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DELIVERABLE_NOUN_REGEX = Regex(
        """\b(?:assignment|assignments|assg|homework|hw|worksheet|proposal|report|record|roster|registration|form)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DEADLINE_SEND_FILL_VERB_REGEX = Regex(
        """\b(?:send|mail|email|forward|bhej|bhejna|bhejo|fill|bhar|bharna|submit|upload|turn\s+in|hand\s+in)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DEADLINE_CUTOFF_PREP_REGEX = Regex(
        """\b(?:by|before|till|until|tak)\b""",
        RegexOption.IGNORE_CASE
    )

    private val IN_PERSON_SESSION_REGEX = Regex(
        """\b(?:lab|labs|class|classes|lecture|lectures|lec|tutorial|tutorials|tut|quiz|quizzes|exam|exams|mid-sem|midsem|end-sem|endsem|test|viva|seminar|workshop|session|talk|remedial|trials|discussion)\b""",
        RegexOption.IGNORE_CASE
    )

    private val EVENT_NOUN_REGEX = Regex(
        """\b(?:lab|labs|class|classes|lecture|lectures|lec|tutorial|tutorials|tut|quiz|quizzes|exam|exams|mid-sem|midsem|end-sem|endsem|test|viva|seminar|workshop|session|talk|ppt|remedial|trials|assignment|assignments|assg|homework|hw|worksheet|report|project|proposal|submission|deadline|last\s+date|roster|registration|record)\b""",
        RegexOption.IGNORE_CASE
    )

    private val LOGISTICS_ACTION_REGEX = Regex(
        """\b(?:shifted|shift|moved|move|rescheduled|reschedule|cancelled|canceled|postponed|extended|extend|scheduled|planned|due|send|bhej|bhejna|bhejo|fill|submit|upload|closes|last\s+date|seating\s+plan|venue\s+changed|room\s+changed|changed\s+from|will\s+be\s+held)\b""",
        RegexOption.IGNORE_CASE
    )

    private val CONCRETE_UPDATE_OR_DEADLINE_ACTION_REGEX = Regex(
        """\b(?:shifted|shift|moved|move|rescheduled|reschedule|cancelled|canceled|postponed|extended|extend|due|send|bhej|bhejna|bhejo|fill|submit|upload|closes|last\s+date|seating\s+plan|venue\s+changed|room\s+changed|changed\s+from|will\s+be\s+held)\b""",
        RegexOption.IGNORE_CASE
    )

    private val EXPLICIT_DATE_DMY_REGEX = Regex(
        """\b(\d{1,2})[/\-](\d{1,2})(?:[/\-](\d{2,4}))?\b"""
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

    private val DAY_MONTH_REGEX = Regex(
        """\b(\d{1,2})(?:st|nd|rd|th)?\s+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)(?:\s+(\d{4}))?\b""",
        RegexOption.IGNORE_CASE
    )

    private val MONTH_DAY_REGEX = Regex(
        """\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+(\d{1,2})(?:st|nd|rd|th)?(?:,?\s+(\d{4}))?\b""",
        RegexOption.IGNORE_CASE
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

    private val WEEKDAY_REGEX = Regex(
        """\b(?:(next)\s+)?(monday|mon|tuesday|tues?|wednesday|wed|thursday|thurs?|friday|fri|saturday|sat|sunday|sun)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DATE_TOKEN_WITH_INDEX_REGEX = Regex(
        """\b(?:parso|day\s+after\s+tomorrow|kal|tomorrow|aaj|today(?:'s)?)\b|\b\d{1,2}[/\-]\d{1,2}(?:[/\-]\d{2,4})?\b|\b\d{1,2}(?:st|nd|rd|th)?\s+(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)(?:\s+\d{4})?\b|\b(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+\d{1,2}(?:st|nd|rd|th)?(?:,?\s+\d{4})?\b|\b(?:next\s+)?(?:monday|mon|tuesday|tues?|wednesday|wed|thursday|thurs?|friday|fri|saturday|sat|sunday|sun)\b""",
        RegexOption.IGNORE_CASE
    )

    private val CLEAR_TIME_REGEX = Regex(
        """\b(\d{1,2})(?::(\d{2}))?\s*(a\.?\s*m\.?|p\.?\s*m\.?)(?![a-z0-9])|\b([01]?\d|2[0-3]):([0-5]\d)\b""",
        RegexOption.IGNORE_CASE
    )

    private val HINGLISH_BAJE_REGEX = Regex(
        """(?i)(?:\b(subah|morning|dopahar|afternoon|sham|shaam|evening|raat|night)\s+)?(\d{1,2})(?::(\d{2}))?\s*baje\b(?:\s+(am|pm|subah|morning|dopahar|afternoon|sham|shaam|evening|raat|night))?"""
    )

    private val BARE_HOUR_TIME_REGEX = Regex(
        """(?i)(?:\b(?:at|around|shifted\s+to|moved\s+to|rescheduled\s+to|changed\s+to)\s+|@\s*)(1[0-2]|[1-9])\b(?![:\d/\-%]|\.\d|(?:st|nd|rd|th)\b|\s*(?:a\.?\s*m\.?|p\.?\s*m\.?|baje|hrs?|hours?|mins?|minutes?|sec(?:ond)?s?|days?|weeks?|months?|years?|marks?|points?|questions?|pages?|slides?|students?|people|groups?|teams?|batches?|things?|items?|topics?|chapters?|units?|modules?|exercises?|assignments?|labs?|classes?|sessions?|problems?|examples?|files?|links?|forms?|records?|places?|times?|ways?|steps?|levels?|floors?|rooms?|halls?|blocks?|seats?|percent|km|m|cm|mm|mb|gb|kb)\b)"""
    )

    private val VENUE_PATTERNS = listOf(
        Regex("""\bExamination\s+Hall\s+[A-Z0-9-]+\b""", RegexOption.IGNORE_CASE),
        Regex("""\bBlock\s+[A-Z0-9]+\s+Lab\s*[-\s]?\s*\d+\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:Embedded|Hardware|Software|Electronics|Robotics|Computer)\s+Lab(?:\s*[-\s]?\s*\d+)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bSeminar\s+Hall(?:\s+[A-Z0-9-]+)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bMain\s+(?:Auditorium|Audi|Ground)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:Auditorium|Audi(?:-\d+)?)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:LT|LH|CR|CS|Room)\s*[-\s]?\s*\d+[A-Z]?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bLab\s*[-\s]?\s*\d+[A-Z]?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bBlock\s+[A-Z0-9]+\b""", RegexOption.IGNORE_CASE)
    )

    private val LEAD_PREFIX_REGEX = Regex(
        """^(?:update|notice|attention|correction|confirmed|reminder|note|seating\s+plan\s+out|also)\s*:\s*""",
        RegexOption.IGNORE_CASE
    )

    private val CONVERSATIONAL_DENIAL_START_REGEX = Regex(
        """^(?:nahi|nahin|nhi|nai|nope|no\b|thanks|thank\s+you|good\s+(?:morning|night|evening)|sorry|wait|oops|my\s+bad)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DEADLINE_LAB_NUMBER_SUFFIX_REGEX = Regex(
        """^\s*(?:submission|submissions|deadline|due|report|record|file|work|extended|assignment|sheet|quiz|exam)\b""",
        RegexOption.IGNORE_CASE
    )

    private val STOP_TOPIC_WORDS = setOf(
        "the", "a", "an", "and", "or", "for", "of", "on", "in", "at", "by", "to", "till", "until",
        "from", "with", "due", "ki", "ka", "ke", "ko", "pe", "mein", "me", "se", "hai", "hogi",
        "hoga", "hain", "gaya", "gayi", "ho", "wali", "wala", "ki", "jagah", "kal", "aaj", "parso",
        "today", "todays", "today's", "tomorrow", "next", "week", "this", "update", "notice",
        "attention", "correction", "confirmed", "note", "seating", "plan", "out", "also", "is", "are",
        "be", "must", "will", "scheduled", "planned", "moved", "move", "shifted", "shift",
        "rescheduled", "reschedule", "changed", "change", "extended", "extend", "cancelled", "cancel",
        "canceled", "postponed", "venue", "room", "timing", "date", "last",
        "time", "subah", "dopahar", "sham", "shaam", "evening", "morning", "baje", "am", "pm",
        "monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday",
        "january", "february", "march", "april", "may", "june", "july", "august", "september",
        "october", "november", "december", "moodle", "classroom", "lms", "link", "closes",
        "uploaded", "upload", "submit", "deadline", "bring", "practical", "file", "held", "soon",
        "later", "shared", "please", "pls", "further", "maintenance", "prep", "fest", "tech",
        "shuru", "decide", "hoke", "batata", "hu"
    )

    fun extract(
        text: String,
        subject: String,
        sentAtMillis: Long,
        zoneId: ZoneId = ZoneId.of("Asia/Kolkata")
    ): ExtractedCardCandidate? {
        val cleaned = normalizeText(text)
        if (cleaned.isEmpty()) return null
        val lower = cleaned.lowercase(Locale.US)

        if (isJokeOrBanter(cleaned, lower)) return null
        if (isQuestionNotAnnouncement(cleaned, lower)) return null
        if (CONVERSATIONAL_DENIAL_START_REGEX.containsMatchIn(cleaned) &&
            !LOGISTICS_ACTION_REGEX.containsMatchIn(cleaned)
        ) {
            return null
        }

        if (!EVENT_NOUN_REGEX.containsMatchIn(cleaned) &&
            !LOGISTICS_ACTION_REGEX.containsMatchIn(cleaned)
        ) {
            return null
        }

        val isNegatedCancel = NEGATED_CANCEL_REGEX.containsMatchIn(cleaned)
        val isNegatedPostponed = NEGATED_POSTPONED_REGEX.containsMatchIn(cleaned)
        val isCancelWord = CANCEL_REGEX.containsMatchIn(cleaned) && !isNegatedCancel
        val isPostponedWord = POSTPONED_REGEX.containsMatchIn(cleaned) && !isNegatedPostponed
        val baseDate = Instant.ofEpochMilli(sentAtMillis).atZone(zoneId).toLocalDate()

        val dates = extractDates(cleaned, lower, baseDate)
        val times = extractTimes(cleaned)
        val venues = extractVenues(cleaned)
        val cleanedWithoutVenues = stripVenuesForEventCheck(cleaned)
        val hasEventOutsideVenues = EVENT_NOUN_REGEX.containsMatchIn(cleanedWithoutVenues)
        val hasActionOutsideVenues = LOGISTICS_ACTION_REGEX.containsMatchIn(cleanedWithoutVenues)

        if (!hasEventOutsideVenues &&
            !hasActionOutsideVenues &&
            times.targetTime24h == null &&
            !isCancelWord &&
            !isPostponedWord
        ) {
            return null
        }

        if ((isNegatedCancel || isNegatedPostponed) &&
            !isCancelWord &&
            !isPostponedWord &&
            times.targetTime24h == null &&
            times.ambiguousTimeRaw == null &&
            venues.targetVenue == null
        ) {
            return null
        }

        val type = classifyType(cleaned, isCancelWord)
        val title = extractTitle(cleaned, lower, subject, venues)
        val topicTokens = extractTopicTokens(title, cleaned)

        val isSpeculative = SPECULATIVE_HINTS.any { lower.contains(it) }
        val isPlannedUncertain = lower.contains("decide hoke batata") ||
            lower.contains("time decide") ||
            lower.contains("to be decided")

        if (isSpeculative && !isPlannedUncertain) {
            return if (hasActionOutsideVenues || isCancelWord) {
                ExtractedCardCandidate(
                    actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                    type = type,
                    title = title,
                    eventDateIso = null,
                    eventTime24h = null,
                    ambiguousTimeRaw = null,
                    venue = null,
                    status = CardStatus.NEEDS_REVIEW,
                    confidence = CardConfidence.LOW,
                    reviewReason = "SPECULATIVE_UPDATE",
                    previousDateHint = null,
                    previousTimeHint = null,
                    previousVenueHint = null,
                    topicTokens = topicTokens
                )
            } else {
                null
            }
        }

        val isBareDateOnlySchedule =
            type == CardType.SCHEDULE &&
                dates.targetDateIso != null &&
                times.targetTime24h == null &&
                times.ambiguousTimeRaw == null &&
                venues.targetVenue == null &&
                !isCancelWord &&
                !isPostponedWord &&
                !isPlannedUncertain &&
                !CONCRETE_UPDATE_OR_DEADLINE_ACTION_REGEX.containsMatchIn(cleanedWithoutVenues)

        if (isBareDateOnlySchedule) return null

        val hasConcreteLogisticsCue =
            dates.targetDateIso != null ||
                times.targetTime24h != null ||
                times.ambiguousTimeRaw != null ||
                venues.targetVenue != null ||
                isCancelWord ||
                isPostponedWord ||
                isPlannedUncertain

        if (!hasConcreteLogisticsCue) return null

        val isPostponeCancel = isPostponedWord && dates.targetDateIso == null && times.targetTime24h == null
        val isCancellation = isCancelWord || isPostponeCancel

        val hasAmbiguousTime = times.targetTime24h == null && times.ambiguousTimeRaw != null
        val hasMissingScheduleBasics = !isCancellation && type == CardType.SCHEDULE &&
            (dates.targetDateIso == null && times.targetTime24h == null && isPlannedUncertain)

        val status = when {
            isCancellation -> CardStatus.CANCELLED
            hasAmbiguousTime || hasMissingScheduleBasics -> CardStatus.UNCONFIRMED
            else -> CardStatus.CONFIRMED
        }

        val confidence = when {
            status == CardStatus.UNCONFIRMED -> CardConfidence.LOW
            dates.targetDateIso != null && (times.targetTime24h != null || isCancellation) -> CardConfidence.HIGH
            else -> CardConfidence.MEDIUM
        }

        val actionIntent = if (isCancellation) {
            ExtractedActionIntent.CANCEL
        } else {
            ExtractedActionIntent.ANNOUNCE_OR_UPDATE
        }

        val reviewReason = when {
            hasAmbiguousTime -> "AMBIGUOUS_TIME"
            hasMissingScheduleBasics -> "MISSING_TIME_OR_DATE"
            else -> null
        }

        return ExtractedCardCandidate(
            actionIntent = actionIntent,
            type = type,
            title = title,
            eventDateIso = dates.targetDateIso,
            eventTime24h = times.targetTime24h,
            ambiguousTimeRaw = times.ambiguousTimeRaw,
            venue = venues.targetVenue,
            status = status,
            confidence = confidence,
            reviewReason = reviewReason,
            previousDateHint = dates.previousDateIso,
            previousTimeHint = times.previousTime24h,
            previousVenueHint = venues.previousVenue,
            topicTokens = topicTokens
        )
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

    private fun isJokeOrBanter(cleaned: String, lower: String): Boolean {
        if (JOKE_EMOJIS.any { cleaned.contains(it) }) return true
        return JOKE_PHRASES.any { phrase ->
            if (phrase.all { it.isLetter() }) {
                Regex("""\b${Regex.escape(phrase)}\b""", RegexOption.IGNORE_CASE).containsMatchIn(lower)
            } else {
                lower.contains(phrase)
            }
        }
    }

    private fun isQuestionNotAnnouncement(cleaned: String, lower: String): Boolean {
        if (cleaned.endsWith("?")) return true
        if (cleaned.contains("?")) {
            // Allow leading rhetorical question ONLY if followed by an explicit announcement sentence
            val tail = cleaned.substringAfter("?").trim()
            if (tail.isEmpty() || !LEAD_PREFIX_REGEX.containsMatchIn(tail)) return true
        }
        return QUESTION_HINTS.any { lower.contains(it) }
    }

    private fun classifyType(cleaned: String, isCancelWord: Boolean): CardType {
        if (isCancelWord) return CardType.SCHEDULE
        if (DEADLINE_REGEX.containsMatchIn(cleaned)) return CardType.DEADLINE
        val hasSendOrFillVerb = DEADLINE_SEND_FILL_VERB_REGEX.containsMatchIn(cleaned)
        val hasDeliverable = DELIVERABLE_NOUN_REGEX.containsMatchIn(cleaned)
        val hasCutoffPrep = DEADLINE_CUTOFF_PREP_REGEX.containsMatchIn(cleaned)
        val hasInPersonSession = IN_PERSON_SESSION_REGEX.containsMatchIn(cleaned)

        if (hasSendOrFillVerb && (hasDeliverable || hasCutoffPrep)) {
            return CardType.DEADLINE
        }
        if (hasDeliverable && !hasInPersonSession) {
            return CardType.DEADLINE
        }
        return CardType.SCHEDULE
    }

    private data class DateMatch(
        val startIndex: Int,
        val endIndex: Int,
        val iso: String,
        val rawLower: String
    )

    private data class ExtractedDates(
        val targetDateIso: String?,
        val previousDateIso: String?
    )

    private fun extractDates(cleaned: String, lower: String, baseDate: LocalDate): ExtractedDates {
        val matches = mutableListOf<DateMatch>()
        for (m in DATE_TOKEN_WITH_INDEX_REGEX.findAll(cleaned)) {
            val tokenLower = m.value.lowercase(Locale.US).trim()
            val resolved = resolveDateToken(tokenLower, baseDate) ?: continue
            matches.add(
                DateMatch(
                    startIndex = m.range.first,
                    endIndex = m.range.last + 1,
                    iso = resolved.format(ISO_DATE_FMT),
                    rawLower = tokenLower
                )
            )
        }
        if (matches.isEmpty()) return ExtractedDates(null, null)

        // Check explicit "from <oldDate> to <newDate>" or "ki jagah" or "wali" markers
        var previousDateIso: String? = null
        val targetCandidates = mutableListOf<DateMatch>()

        for (match in matches) {
            val afterWindow = lower.substring(match.endIndex, (match.endIndex + 12).coerceAtMost(lower.length))
            val beforeWindow = lower.substring((match.startIndex - 10).coerceAtLeast(0), match.startIndex)
            val isMarkedOld = afterWindow.startsWith(" wali") ||
                afterWindow.startsWith(" ki jagah") ||
                beforeWindow.endsWith("from ") ||
                beforeWindow.endsWith("instead of ")
            if (isMarkedOld) {
                previousDateIso = match.iso
            } else {
                targetCandidates.add(match)
            }
        }

        val target = when {
            targetCandidates.isNotEmpty() -> {
                // If an update verb precedes one of the dates ("moved to 16 March", "extended till Friday"), prefer that date
                targetCandidates.lastOrNull { match ->
                    val prefix = lower.substring((match.startIndex - 22).coerceAtLeast(0), match.startIndex)
                    prefix.contains("moved to") ||
                        prefix.contains("shifted to") ||
                        prefix.contains("rescheduled") ||
                        prefix.contains("extended") ||
                        prefix.contains("till ") ||
                        prefix.contains("to ")
                } ?: targetCandidates.first()
            }
            matches.size == 1 -> matches.first()
            else -> matches.last()
        }

        if (previousDateIso == target.iso) previousDateIso = null
        return ExtractedDates(targetDateIso = target.iso, previousDateIso = previousDateIso)
    }

    private fun resolveDateToken(tokenLower: String, baseDate: LocalDate): LocalDate? {
        return when {
            tokenLower == "today" || tokenLower == "today's" || tokenLower == "aaj" -> baseDate
            tokenLower == "tomorrow" || tokenLower == "kal" -> baseDate.plusDays(1)
            tokenLower == "parso" || tokenLower == "day after tomorrow" -> baseDate.plusDays(2)
            else -> {
                DAY_MONTH_REGEX.matchEntire(tokenLower)?.let { m ->
                    val day = m.groupValues[1].toIntOrNull() ?: return null
                    val month = MONTH_NAMES_MAP[m.groupValues[2]] ?: return null
                    val explicitYear = m.groupValues[3].toIntOrNull()
                    return safeMonthDayDate(baseDate, month, day, explicitYear)
                }
                MONTH_DAY_REGEX.matchEntire(tokenLower)?.let { m ->
                    val month = MONTH_NAMES_MAP[m.groupValues[1]] ?: return null
                    val day = m.groupValues[2].toIntOrNull() ?: return null
                    val explicitYear = m.groupValues[3].toIntOrNull()
                    return safeMonthDayDate(baseDate, month, day, explicitYear)
                }
                EXPLICIT_DATE_DMY_REGEX.matchEntire(tokenLower)?.let { m ->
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
                WEEKDAY_REGEX.matchEntire(tokenLower)?.let { m ->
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

    private data class TimeCandidate(
        val startIndex: Int,
        val endIndex: Int,
        val time24h: String?,
        val ambiguousRaw: String?
    )

    private data class ExtractedTimes(
        val targetTime24h: String?,
        val previousTime24h: String?,
        val ambiguousTimeRaw: String?
    )

    private fun extractTimes(cleaned: String): ExtractedTimes {
        val candidates = mutableListOf<TimeCandidate>()
        val coveredRanges = mutableListOf<IntRange>()

        for (m in CLEAR_TIME_REGEX.findAll(cleaned)) {
            val h12 = m.groupValues[1].toIntOrNull()
            val m12 = m.groupValues[2].toIntOrNull() ?: 0
            val amPm = m.groupValues[3]
            val h24 = m.groupValues[4].toIntOrNull()
            val m24 = m.groupValues[5].toIntOrNull()

            val formatted = when {
                h12 != null && amPm.isNotEmpty() -> to24Hour(h12, m12, amPm)
                h24 != null && m24 != null -> "%02d:%02d".format(Locale.US, h24, m24)
                else -> null
            } ?: continue

            coveredRanges.add(m.range)
            candidates.add(
                TimeCandidate(
                    startIndex = m.range.first,
                    endIndex = m.range.last + 1,
                    time24h = formatted,
                    ambiguousRaw = null
                )
            )
        }

        for (m in HINGLISH_BAJE_REGEX.findAll(cleaned)) {
            if (coveredRanges.any { it.first <= m.range.last && m.range.first <= it.last }) continue
            val beforeCtx = m.groupValues[1].lowercase(Locale.US)
            val hour = m.groupValues[2].toIntOrNull() ?: continue
            val minute = m.groupValues[3].toIntOrNull() ?: 0
            val afterCtx = m.groupValues[4].lowercase(Locale.US)
            if (hour !in 1..24 || minute !in 0..59) continue

            val ctx = beforeCtx.ifEmpty { afterCtx }
            coveredRanges.add(m.range)
            if (ctx.isNotEmpty()) {
                val resolved = resolveContextualBaje(hour, minute, ctx)
                candidates.add(
                    TimeCandidate(
                        startIndex = m.range.first,
                        endIndex = m.range.last + 1,
                        time24h = resolved,
                        ambiguousRaw = null
                    )
                )
            } else {
                val rawHour = if (minute > 0) "$hour:${"%02d".format(Locale.US, minute)} baje" else "$hour baje"
                candidates.add(
                    TimeCandidate(
                        startIndex = m.range.first,
                        endIndex = m.range.last + 1,
                        time24h = null,
                        ambiguousRaw = rawHour
                    )
                )
            }
        }

        for (m in BARE_HOUR_TIME_REGEX.findAll(cleaned)) {
            if (coveredRanges.any { it.first <= m.range.last && m.range.first <= it.last }) continue
            val hour = m.groupValues[1].toIntOrNull() ?: continue
            if (hour !in 1..12) continue
            coveredRanges.add(m.range)
            candidates.add(
                TimeCandidate(
                    startIndex = m.range.first,
                    endIndex = m.range.last + 1,
                    time24h = null,
                    ambiguousRaw = hour.toString()
                )
            )
        }

        if (candidates.isEmpty()) return ExtractedTimes(null, null, null)
        candidates.sortBy { it.startIndex }

        val lower = cleaned.lowercase(Locale.US)
        var previousTimeHint: String? = null
        val targetCandidates = mutableListOf<TimeCandidate>()

        for (c in candidates) {
            val afterWindow = lower.substring(c.endIndex, (c.endIndex + 12).coerceAtMost(lower.length))
            val beforeWindow = lower.substring((c.startIndex - 10).coerceAtLeast(0), c.startIndex)
            val isMarkedOld = afterWindow.startsWith(" wali") ||
                afterWindow.startsWith(" ki jagah") ||
                beforeWindow.endsWith("from ") ||
                beforeWindow.endsWith("instead of ")
            if (isMarkedOld) {
                previousTimeHint = c.time24h
            } else {
                targetCandidates.add(c)
            }
        }

        val chosen = targetCandidates.lastOrNull() ?: candidates.last()
        if (previousTimeHint == chosen.time24h) previousTimeHint = null

        return ExtractedTimes(
            targetTime24h = chosen.time24h,
            previousTime24h = previousTimeHint,
            ambiguousTimeRaw = chosen.ambiguousRaw
        )
    }

    private fun to24Hour(hour: Int, minute: Int, amPm: String): String? {
        if (hour !in 1..12 || minute !in 0..59) return null
        val normalizedAmPm = amPm.lowercase(Locale.US).filter { it == 'a' || it == 'p' || it == 'm' }
        val h24 = when {
            normalizedAmPm == "am" && hour == 12 -> 0
            normalizedAmPm == "am" -> hour
            normalizedAmPm == "pm" && hour == 12 -> 12
            else -> hour + 12
        }
        return "%02d:%02d".format(Locale.US, h24, minute)
    }

    private fun resolveContextualBaje(hour: Int, minute: Int, ctx: String): String? {
        return when (ctx) {
            "am", "subah", "morning" -> to24Hour(if (hour == 0) 12 else hour, minute, "am")
            "pm", "dopahar", "afternoon", "sham", "shaam", "evening", "raat", "night" ->
                if (hour <= 12) to24Hour(hour, minute, "pm") else "%02d:%02d".format(Locale.US, hour, minute)
            else -> null
        }
    }

    private data class VenueCandidate(
        val startIndex: Int,
        val endIndex: Int,
        val name: String
    )

    private data class ExtractedVenues(
        val targetVenue: String?,
        val previousVenue: String?
    )

    private fun extractVenues(cleaned: String): ExtractedVenues {
        val candidates = mutableListOf<VenueCandidate>()
        val usedRanges = mutableListOf<IntRange>()

        for (pattern in VENUE_PATTERNS) {
            for (m in pattern.findAll(cleaned)) {
                val overlaps = usedRanges.any { r -> m.range.first <= r.last && r.first <= m.range.last }
                if (overlaps) continue
                val tail = cleaned.substring((m.range.last + 1).coerceAtMost(cleaned.length))
                val isBareLabExerciseNumber =
                    m.value.trim().startsWith("lab", ignoreCase = true) &&
                        DEADLINE_LAB_NUMBER_SUFFIX_REGEX.containsMatchIn(tail)
                if (isBareLabExerciseNumber) continue
                usedRanges.add(m.range)
                candidates.add(
                    VenueCandidate(
                        startIndex = m.range.first,
                        endIndex = m.range.last + 1,
                        name = normalizeVenueSpacing(m.value)
                    )
                )
            }
        }

        if (candidates.isEmpty()) return ExtractedVenues(null, null)
        candidates.sortBy { it.startIndex }

        val lower = cleaned.lowercase(Locale.US)
        var previousVenueHint: String? = null
        val targetCandidates = mutableListOf<VenueCandidate>()

        for (v in candidates) {
            val afterWindow = lower.substring(v.endIndex, (v.endIndex + 12).coerceAtMost(lower.length))
            val beforeWindow = lower.substring((v.startIndex - 10).coerceAtLeast(0), v.startIndex)
            val isMarkedOld = afterWindow.startsWith(" ki jagah") ||
                beforeWindow.endsWith("from ") ||
                beforeWindow.endsWith("instead of ")
            if (isMarkedOld) {
                previousVenueHint = v.name
            } else {
                targetCandidates.add(v)
            }
        }

        val chosen = targetCandidates.lastOrNull() ?: candidates.last()
        if (previousVenueHint.equals(chosen.name, ignoreCase = true)) {
            previousVenueHint = null
        }

        return ExtractedVenues(
            targetVenue = chosen.name,
            previousVenue = previousVenueHint
        )
    }

    private fun stripVenuesForEventCheck(cleaned: String): String {
        var stripped = cleaned
        for (pattern in VENUE_PATTERNS) {
            stripped = pattern.replace(stripped, " ")
        }
        return stripped.replace(Regex("""\s+"""), " ").trim()
    }

    private fun normalizeVenueSpacing(raw: String): String =
        raw.replace(Regex("""\s+"""), " ")
            .replace(Regex("""\s*-\s*"""), "-")
            .trim()

    private fun extractTitle(
        cleaned: String,
        lower: String,
        subject: String,
        venues: ExtractedVenues
    ): String {
        var working = cleaned
        while (LEAD_PREFIX_REGEX.containsMatchIn(working)) {
            working = LEAD_PREFIX_REGEX.replaceFirst(working, "").trim()
        }
        // Strip dates/times before sentence splitting so "2:00 p.m. tomorrow" does not break on the dot in "p.m."
        var candidate = working
            .replace(DATE_TOKEN_WITH_INDEX_REGEX, " ")
            .replace(CLEAR_TIME_REGEX, " ")
            .replace(HINGLISH_BAJE_REGEX, " ")
            .replace(BARE_HOUR_TIME_REGEX, " ")
            .split(Regex("""\.\s+"""))
            .first()
            .trim()
            .trimEnd('.')

        venues.targetVenue?.let { v ->
            candidate = candidate.replace(Regex("""\b${Regex.escape(v)}\b""", RegexOption.IGNORE_CASE), " ")
        }
        venues.previousVenue?.let { v ->
            candidate = candidate.replace(Regex("""\b${Regex.escape(v)}\b""", RegexOption.IGNORE_CASE), " ")
        }

        candidate = candidate
            .replace(
                Regex(
                    """\b(?:scheduled\s+for|planned\s+this\s+week|shifted\s+to|shift\s+ho\s+gaya\s+hai|moved\s+to|rescheduled\s+to|extended\s+(?:till|to)|venue\s+changed|room\s+changed|changed\s+from|will\s+be\s+held|ki\s+jagah|pe\s+shift\s+ho\s+gayi\s+hai|pe\s+shuru\s+hogi|mein\s+hogi|mein\s+hoga|ho\s+gaya\s+hai|shift\b|is\s+cancelled.*|are\s+cancelled.*|cancelled.*|postponed.*|deadline\s+is|must\s+be\s+uploaded.*|decide\s+hoke\s+batata\s+hu.*|ki\b|ka\b|ke\b|wali\b|mein\b|pe\b|on\b|at\b|in\b|by\b|to\b|from\b|is\b|are\b|due\b)\b""",
                    RegexOption.IGNORE_CASE
                ),
                " "
            )
            .replace(Regex("""[,;:\-]+$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (candidate.length < 3) {
            val fallbackEvent = EVENT_NOUN_REGEX.find(lower)?.value
                ?.replaceFirstChar { it.titlecase(Locale.US) } ?: "Update"
            candidate = listOf(subject.trim(), fallbackEvent).filter { it.isNotEmpty() }.joinToString(" ")
        }
        return candidate.take(56).trim()
    }

    private fun extractTopicTokens(title: String, cleaned: String): Set<String> =
        extractTopicTokensForCard("$title $cleaned")

    fun extractTopicTokensForCard(text: String): Set<String> {
        var stripped = text
        for (pattern in VENUE_PATTERNS) {
            stripped = pattern.replace(stripped, " ")
        }
        stripped = DATE_TOKEN_WITH_INDEX_REGEX.replace(stripped, " ")
        stripped = CLEAR_TIME_REGEX.replace(stripped, " ")
        stripped = HINGLISH_BAJE_REGEX.replace(stripped, " ")
        stripped = BARE_HOUR_TIME_REGEX.replace(stripped, " ")
        return stripped.lowercase(Locale.US)
            .split(Regex("""[^a-z0-9]+"""))
            .map { it.trim() }
            .filter { token ->
                token.length >= 2 &&
                    token !in STOP_TOPIC_WORDS &&
                    (!token.all { it.isDigit() } || token == "8085")
            }
            .toSet()
    }
}
