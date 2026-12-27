package com.groupchaos.app.filter

import com.groupchaos.app.alerts.KeywordMatcher
import com.groupchaos.app.data.MessageHasher

enum class NoiseReason(val label: String) {
    EMOJI_ONLY("Emoji only"),
    GREETING("Greeting"),
    ACKNOWLEDGEMENT("Acknowledgement"),
    STICKER_MEDIA("Sticker / media"),
    SYSTEM_NOTICE("System notice");

    companion object {
        fun fromStored(value: String?): NoiseReason? =
            value?.let { entries.firstOrNull { reason -> reason.name == it } }
    }
}

data class NoiseFilterResult(
    val isNoise: Boolean,
    val reason: NoiseReason? = null
)

/**
 * Pure Kotlin offline noise classifier for English and Hinglish group messages.
 * Hard signal-preservation rules are evaluated first so actionable updates are never hidden.
 */
object NoiseFilter {

    private const val MAX_FILLER_WORDS = 6
    private const val MAX_FILLER_NON_EMOJI_CHARS = 40

    private val INVISIBLE_MARKS = Regex("""[\u200E\u200F\u202A-\u202E\u2066-\u2069\uFEFF]""")
    private val NON_STANDARD_SPACES = Regex("""[\u00A0\u202F]+""")

    // 1. URLs & campus/meeting links
    private val URL_OR_DOMAIN_REGEX = Regex(
        """(?i)(?:https?://\S+|www\.\S+|\b(?:forms\.gle|meet\.google\.com|zoom\.us|drive\.google\.com|docs\.google\.com|classroom\.google\.com|youtu\.be|bit\.ly|tinyurl\.com)(?:/\S*)?|\b[a-z0-9-]+(?:\.[a-z0-9-]+)*\.(?:com|org|edu|in|ac\.in|edu\.in|io|net|co|gov|me|gle|us|ly)(?:/\S*)?\b)"""
    )

    // 2. Time & relative schedule cues (English + Hinglish)
    private val TIME_OR_SCHEDULE_REGEX = Regex(
        """(?i)(?:\b\d{1,2}(?::[0-5]\d)?\s*(?:am|pm|a\.m\.|p\.m\.)\b|\b(?:[01]?\d|2[0-3]):[0-5]\d\b|\b\d{1,2}(?::[0-5]\d)?\s*(?:baje|bje|bj)\b|\b(?:today|tomorrow|tonight|aaj|kal|parso|parson|subah|shaam|raat|dopahar|monday|tuesday|wednesday|thursday|friday|saturday|sunday|mon|tue|tues|wed|thu|thur|thurs|fri|sat|sun)\b)"""
    )

    // 3. Date patterns (12/03, 12-03-26, 15th, 24 Dec, March 5)
    private val DATE_NUMERIC_REGEX = Regex("""\b\d{1,2}[/-]\d{1,2}(?:[/-]\d{2,4})?\b""")
    private val DATE_ORDINAL_REGEX = Regex("""(?i)\b(?:[12]?\d|3[01])(?:st|nd|rd|th)\b""")
    private val MONTH_PATTERN =
        """(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)"""
    private val DATE_MONTH_REGEX = Regex(
        """(?i)(?:\b$MONTH_PATTERN\s+(?:[12]?\d|3[01])(?:st|nd|rd|th)?\b|\b(?:[12]?\d|3[01])(?:st|nd|rd|th)?\s+$MONTH_PATTERN\b)"""
    )

    // 4. Venue / room patterns
    private val VENUE_REGEX = Regex(
        """(?i)(?:\b(?:lh|lt|cr|cs|it|ec|ee|me|ce|room|rm|lab|hall|block|floor|cabin|audi|auditorium)[-\s]?\d{1,4}[a-z]?\b|\bblock[-\s]+[a-z0-9]{1,3}\b|\b(?:audi|auditorium|seminar\s+hall|lecture\s+hall|lecture\s+theatre|conference\s+room|computer\s+lab)\b)"""
    )

    // 5. Document / file attachment hints
    private val FILE_HINT_REGEX = Regex(
        """(?i)(?:\S+\.(?:pdf|pptx?|docx?|xlsx?|csv|zip|rar)\b|\bdocument\b|\(file attached\))"""
    )

    // Sticker / GIF / deleted / omitted placeholders (checked both raw and with leading/trailing emojis stripped)
    private val STICKER_MEDIA_SET = setOf(
        "sticker",
        "stickers",
        "sent a sticker",
        "gif",
        "gifs",
        "sent a gif",
        "<media omitted>",
        "media omitted",
        "sticker omitted",
        "video omitted",
        "audio omitted",
        "this message was deleted",
        "you deleted this message",
        "waiting for this message. this may take a while.",
        "waiting for this message"
    )
    private val STICKER_OR_GIF_COUNT_REGEX = Regex("""^(?:\d+\s+)?(?:stickers?|gifs?)(?:\s*\(\d+\))?$""")

    // WhatsApp group system notices
    private val SYSTEM_SUBSTRINGS = listOf(
        "joined using this group's invite link",
        "joined via an invite link",
        "joined from the community",
        "changed the subject",
        "changed the group description",
        "changed this group's icon",
        "deleted this group's icon",
        "changed the group settings",
        "turned on disappearing messages",
        "turned off disappearing messages",
        "messages and calls are end-to-end encrypted",
        "end-to-end encrypted"
    )

    private val EXPLICIT_SYSTEM_ADDED_REMOVED_REGEX = Regex(
        """(?i)^(?:you\s+were\s+(?:added|removed)(?:\s+(?:to|from)\s+the\s+group)?\.?|you\s+created\s+(?:this\s+)?group\b.*)$"""
    )

    private val ADDED_REMOVED_PAIR_REGEX = Regex(
        """^([^\n]{1,40}?)\s+(added|removed)\s+([^\n]{1,55})$""",
        RegexOption.IGNORE_CASE
    )

    private val GROUP_ACTION_SUFFIX_REGEX = Regex(
        """(?i)^(.+?)\s+(?:to|from)\s+the\s+group$"""
    )

    private val SYSTEM_PARTICIPANT_PHONE_REGEX = Regex(
        """^\+\d[\d\s\-]{5,18}$"""
    )

    private val SYSTEM_PARTICIPANT_COUNT_REGEX = Regex(
        """(?i)^\d+\s+participants?$"""
    )

    private val SYSTEM_OTHERS_SUFFIX_REGEX = Regex(
        """(?i)^(.+?)\s+and\s+\d+\s+others?$"""
    )

    private val PERSON_NAME_TOKEN_REGEX = Regex(
        """^\p{Lu}[\p{L}'\-]{0,20}\.?$"""
    )

    private val NON_SYSTEM_ADDED_REMOVED_WORDS = setOf(
        "i", "me", "my", "mine", "we", "us", "our", "ours", "he", "him", "his", "she", "her",
        "hers", "they", "them", "their", "theirs", "it", "its", "who", "whom", "whose", "what",
        "which", "where", "when", "why", "how", "someone", "somebody", "anyone", "anybody",
        "everyone", "everybody", "noone", "nobody", "nothing", "something", "anything",
        "everything", "sir", "mam", "maam", "ma'am", "madam", "prof", "professor", "teacher",
        "lecturer", "instructor", "tutor", "ta", "dean", "hod", "cr", "admin", "admins", "mod",
        "moderator", "member", "members", "student", "students", "team", "class", "batch",
        "group", "dept", "department", "faculty", "college", "university", "club", "society",
        "office", "staff", "bot", "system", "manager", "coordinator", "leader", "captain",
        "friend", "friends", "bro", "bhai", "yaar", "dost", "bhaiya", "didi", "di", "folks",
        "guys", "people", "a", "an", "the", "this", "that", "these", "those", "some", "any",
        "all", "both", "each", "every", "many", "more", "most", "much", "few", "several", "no",
        "none", "other", "another", "extra", "new", "old", "latest", "updated", "first", "second",
        "third", "last", "next", "previous", "final", "same", "different", "one", "two", "three",
        "four", "five", "only", "just", "also", "already", "recently", "finally", "actually",
        "really", "accidentally", "again", "here", "there", "now", "today", "yesterday",
        "please", "pls", "syllabus", "note", "notes", "slide", "slides", "lecture", "lectures",
        "topic", "topics", "chapter", "chapters", "unit", "units", "module", "modules",
        "question", "questions", "answer", "answers", "solution", "solutions", "assignment",
        "assignments", "homework", "project", "projects", "practical", "practicals", "lab",
        "labs", "exam", "exams", "test", "tests", "quiz", "quizzes", "paper", "papers", "mark",
        "marks", "grade", "grades", "score", "scores", "result", "results", "timetable",
        "schedule", "date", "dates", "time", "deadline", "deadlines", "submission",
        "submissions", "file", "files", "document", "documents", "doc", "docs", "pdf", "pdfs",
        "ppt", "pptx", "sheet", "sheets", "form", "forms", "link", "links", "url", "urls",
        "book", "books", "detail", "details", "info", "information", "update", "updates",
        "change", "changes", "notice", "notices", "announcement", "announcements", "message",
        "messages", "msg", "msgs", "photo", "photos", "image", "images", "pic", "pics",
        "video", "videos", "audio", "recording", "recordings", "attendance", "holiday",
        "holidays", "room", "venue", "hall", "block", "course", "courses", "subject", "subjects",
        "code", "codes", "name", "names", "roll", "list", "lists", "row", "rows", "column",
        "columns", "page", "pages", "part", "parts", "section", "sections", "problem",
        "problems", "bug", "bugs", "fix", "fixes", "feature", "features", "item", "items",
        "thing", "things", "stuff", "work", "task", "tasks", "point", "points", "line", "lines",
        "word", "words", "text", "texts", "option", "options", "step", "steps", "rule", "rules",
        "example", "examples", "doubt", "doubts", "hint", "hints", "tag", "tags", "folder",
        "folders", "comment", "comments", "reply", "replies", "spam", "chat", "poll"
    )
    private val SYSTEM_LEFT_REGEX = Regex(
        """(?i)^(?:you|[+\p{L}\p{N}][+\p{L}\p{N}\s._-]{0,28})\s+left$"""
    )
    private val NON_SYSTEM_LEFT_HINTS = setOf(
        "seats", "seat", "min", "mins", "minute", "minutes", "hour", "hours",
        "day", "days", "page", "pages", "question", "questions", "slot", "slots",
        "time", "left", "marks", "nothing", "anything", "something"
    )

    private val GREETING_SINGLE = setOf(
        "hi", "hello", "helo", "hey", "hola", "gm", "gn",
        "morning", "evening", "night", "namaste", "namaskar"
    )

    private val GREETING_PHRASES = setOf(
        "good morning", "good night", "good evening", "good afternoon",
        "hi everyone", "hi all", "hi guys", "hi bhai", "hi bro", "hi sir", "hi mam", "hi maam",
        "hello everyone", "hello all", "hello guys", "hello bhai", "hello bro", "hello sir", "hello mam", "hello maam",
        "hey everyone", "hey all", "hey guys", "hey bhai", "hey bro", "hey sir", "hey mam", "hey maam",
        "good morning everyone", "good morning all", "good morning guys", "good morning sir", "good morning mam", "good morning maam",
        "good night everyone", "good night all", "good night guys", "good night bhai", "good night bro"
    )

    private val ACK_SINGLE = setOf(
        "ok", "okay", "k", "kk", "thanks", "thank", "thx", "ty", "tysm",
        "welcome", "wc", "noted", "done", "sure", "yes", "no", "yup", "yep",
        "nope", "hbd", "congrats", "congratulations", "cool", "nice", "great",
        "haan", "ha", "hn", "hm", "hmm", "accha", "acha", "achha",
        "thik", "theek", "ji", "sahi", "badhiya", "badiya", "mast",
        "lol", "lmao", "rofl", "xd", "haha", "hehe"
    )

    private val ACK_PHRASES = setOf(
        "thank you", "thank u", "thanks a lot", "thank you so much",
        "thank you sir", "thank you mam", "thank you maam", "thank you bhai", "thank you bro",
        "thanks sir", "thanks mam", "thanks maam", "thanks bhai", "thanks bro", "thanks everyone",
        "you're welcome", "your welcome", "most welcome",
        "happy birthday", "many many happy returns",
        "thik hai", "theek hai", "ok theek hai", "ok thik hai", "haan thik hai", "acha thik hai",
        "ji sir", "ji mam", "ji maam", "ji bhai", "ji haan", "haan ji", "ha ji",
        "ok bhai", "ok bro", "ok sir", "ok mam", "ok maam", "ok ji", "ok done", "ok noted", "ok thanks",
        "okay bhai", "okay bro", "okay sir", "okay mam", "okay maam", "okay thanks", "okay noted", "okay done",
        "haan bhai", "haan bro", "ha bhai", "haan ok", "ha ok",
        "acha ok", "accha ok", "achha ok", "acha bhai", "accha bhai", "achha ji",
        "sahi hai", "badhiya hai", "badiya hai", "mast hai", "noted sir", "noted mam", "noted maam",
        "done sir", "done mam", "done maam", "done bhai", "same here"
    )

    private val VOCATIVE_TAIL = setOf(
        "bhai", "bro", "sir", "mam", "maam", "ji", "guys", "everyone", "all", "yaar"
    )

    private val LAUGHTER_REGEX = Regex("""^(?:ha|he|hi|ho){2,}h?$""")

    fun evaluate(
        text: String,
        watchWords: Set<String> = emptySet(),
        sender: String = "",
        trustedSenders: Set<String> = emptySet()
    ): NoiseFilterResult {
        val cleaned = normalizeWhitespace(text)
        if (cleaned.isEmpty()) {
            return NoiseFilterResult(isNoise = true, reason = NoiseReason.EMOJI_ONLY)
        }

        // Hard signal-preservation rules (evaluated FIRST)
        if (hasHardSignal(cleaned, watchWords)) {
            return NoiseFilterResult(isNoise = false, reason = null)
        }

        // Pure emoji / punctuation / whitespace check
        if (isEmojiOrPunctuationOnly(cleaned)) {
            return NoiseFilterResult(isNoise = true, reason = NoiseReason.EMOJI_ONLY)
        }

        // Sticker / GIF / deleted / omitted placeholders (including WhatsApp emoji prefixes like "💟 Sticker", "🎬 GIF", "🚫 This message was deleted")
        val lowerTrimmed = cleaned.lowercase()
        val textWithoutEmojisLower = stripEmojiCodePoints(cleaned)
            .replace(Regex("""\s+"""), " ")
            .trim()
            .lowercase()
        if (
            lowerTrimmed in STICKER_MEDIA_SET ||
            textWithoutEmojisLower in STICKER_MEDIA_SET ||
            STICKER_OR_GIF_COUNT_REGEX.matches(textWithoutEmojisLower)
        ) {
            return NoiseFilterResult(isNoise = true, reason = NoiseReason.STICKER_MEDIA)
        }

        // WhatsApp system notices
        if (isSystemNotice(cleaned, lowerTrimmed)) {
            return NoiseFilterResult(isNoise = true, reason = NoiseReason.SYSTEM_NOTICE)
        }

        // User-approved trusted senders keep terse word messages visible (without bypassing stickers/emoji/system notices).
        if (trustedSenders.isNotEmpty() && isTrustedSender(sender, trustedSenders)) {
            return NoiseFilterResult(isNoise = false, reason = null)
        }

        // Length safeguard before greeting / acknowledgement classification (Rule 7)
        val nonEmojiCharCount = countNonEmojiChars(cleaned)
        val normalizedWords = extractNormalizedWords(cleaned)
        if (normalizedWords.isEmpty()) {
            return NoiseFilterResult(isNoise = true, reason = NoiseReason.EMOJI_ONLY)
        }
        if (normalizedWords.size > MAX_FILLER_WORDS || nonEmojiCharCount > MAX_FILLER_NON_EMOJI_CHARS) {
            return NoiseFilterResult(isNoise = false, reason = null)
        }

        if (isGreeting(normalizedWords)) {
            return NoiseFilterResult(isNoise = true, reason = NoiseReason.GREETING)
        }
        if (isAcknowledgement(normalizedWords)) {
            return NoiseFilterResult(isNoise = true, reason = NoiseReason.ACKNOWLEDGEMENT)
        }

        return NoiseFilterResult(isNoise = false, reason = null)
    }

    private fun hasHardSignal(cleaned: String, watchWords: Set<String>): Boolean {
        if (URL_OR_DOMAIN_REGEX.containsMatchIn(cleaned)) return true
        if (TIME_OR_SCHEDULE_REGEX.containsMatchIn(cleaned)) return true
        if (DATE_NUMERIC_REGEX.containsMatchIn(cleaned)) return true
        if (DATE_ORDINAL_REGEX.containsMatchIn(cleaned)) return true
        if (DATE_MONTH_REGEX.containsMatchIn(cleaned)) return true
        if (VENUE_REGEX.containsMatchIn(cleaned)) return true
        if (FILE_HINT_REGEX.containsMatchIn(cleaned)) return true
        if (watchWords.isNotEmpty() && KeywordMatcher.matches(cleaned, watchWords)) return true
        return false
    }

    private fun isTrustedSender(sender: String, trustedSenders: Set<String>): Boolean {
        val norm = MessageHasher.normalizeSender(sender)
        if (norm.isEmpty()) return false
        return trustedSenders.any { MessageHasher.normalizeSender(it) == norm }
    }

    private fun isSystemNotice(cleaned: String, lowerTrimmed: String): Boolean {
        if (SYSTEM_SUBSTRINGS.any { lowerTrimmed.contains(it) }) return true
        if (isAddedOrRemovedSystemNotice(cleaned)) return true
        if (SYSTEM_LEFT_REGEX.matches(cleaned)) {
            val tokens = lowerTrimmed.split(Regex("""\s+"""))
            val beforeLeft = tokens.dropLast(1)
            if (beforeLeft.size in 1..3 && beforeLeft.none { it in NON_SYSTEM_LEFT_HINTS }) {
                return true
            }
        }
        return false
    }

    private fun isAddedOrRemovedSystemNotice(cleaned: String): Boolean {
        if (EXPLICIT_SYSTEM_ADDED_REMOVED_REGEX.matches(cleaned)) return true
        val match = ADDED_REMOVED_PAIR_REGEX.matchEntire(cleaned) ?: return false
        val rawActor = match.groupValues[1].trim()
        val verb = match.groupValues[2]
        val rawTarget = match.groupValues[3].trim()
        if (hasConversationalPunctuation(rawActor) || hasConversationalPunctuation(rawTarget)) {
            return false
        }
        if (!isSystemParticipantActor(rawActor)) return false
        return isSystemParticipantTarget(rawTarget, verb)
    }

    private fun hasConversationalPunctuation(segment: String): Boolean =
        segment.any { it in charArrayOf('.', '!', '?', ':', ';', '(', ')', '[', ']', '"', '/', '@') }

    private fun isSystemParticipantActor(actor: String): Boolean =
        actor.equals("you", ignoreCase = true) || isSystemParticipantPhrase(actor)

    private fun isSystemParticipantTarget(rawTarget: String, verb: String): Boolean {
        var target = rawTarget.trim()
        val suffixMatch = GROUP_ACTION_SUFFIX_REGEX.matchEntire(target)
        if (suffixMatch != null) {
            val suffixIsTo = target.endsWith("to the group", ignoreCase = true)
            val suffixIsFrom = target.endsWith("from the group", ignoreCase = true)
            val validForVerb =
                (verb.equals("added", ignoreCase = true) && suffixIsTo) ||
                    (verb.equals("removed", ignoreCase = true) && suffixIsFrom)
            if (!validForVerb) return false
            target = suffixMatch.groupValues[1].trim()
        }
        if (target.equals("you", ignoreCase = true)) return true
        if (SYSTEM_PARTICIPANT_COUNT_REGEX.matches(target)) return true

        val othersMatch = SYSTEM_OTHERS_SUFFIX_REGEX.matchEntire(target)
        val withoutOthers = othersMatch?.groupValues?.get(1)?.trim() ?: target
        val parts = withoutOthers.split(',').map { it.trim() }
        if (parts.isEmpty() || parts.size > 3 || parts.any { it.isEmpty() }) return false
        return parts.all { isSystemParticipantPhrase(it) }
    }

    private fun isSystemParticipantPhrase(raw: String): Boolean {
        val cleanedName = raw.trim().removePrefix("~").trim()
        if (cleanedName.isEmpty()) return false
        if (SYSTEM_PARTICIPANT_PHONE_REGEX.matches(cleanedName)) return true
        if (cleanedName.any { it.isDigit() }) return false

        val tokens = cleanedName.split(Regex("""\s+""")).filter { it.isNotEmpty() }
        if (tokens.size !in 1..3) return false
        if (tokens.none { it.count(Char::isLetter) >= 2 }) return false

        return tokens.all { token ->
            PERSON_NAME_TOKEN_REGEX.matches(token) &&
                token.trimEnd('.').lowercase() !in NON_SYSTEM_ADDED_REMOVED_WORDS
        }
    }

    private fun isGreeting(words: List<String>): Boolean {
        val joined = words.joinToString(" ")
        if (joined in GREETING_PHRASES) return true
        if (words.size == 1 && words[0] in GREETING_SINGLE) return true
        if (words.size >= 2 && words[0] in GREETING_SINGLE && words.drop(1).all { it in VOCATIVE_TAIL }) {
            return true
        }
        return false
    }

    private fun isAcknowledgement(words: List<String>): Boolean {
        val joined = words.joinToString(" ")
        if (joined in ACK_PHRASES) return true
        if (words.all { it in ACK_SINGLE || LAUGHTER_REGEX.matches(it) }) {
            return true
        }
        if (words.size >= 2 &&
            (words[0] in ACK_SINGLE || LAUGHTER_REGEX.matches(words[0])) &&
            words.drop(1).all { it in ACK_SINGLE || it in VOCATIVE_TAIL || LAUGHTER_REGEX.matches(it) }
        ) {
            return true
        }
        return false
    }

    private fun extractNormalizedWords(text: String): List<String> {
        val stripped = stripEmojiCodePoints(text)
        val rawTokens = stripped.split(Regex("""[\s,!?;:."“”‘’()\[\]{}]+"""))
            .filter { it.isNotBlank() }
        return rawTokens.map { normalizeFillerToken(it) }.filter { it.isNotEmpty() }
    }

    internal fun normalizeFillerToken(token: String): String {
        val lower = token.lowercase().replace("'", "")
        if (lower.isEmpty()) return ""
        // Collapse 3+ consecutive letters into 1 char (okkk -> ok, hiiii -> hi, thxxx -> thx)
        val collapsed1 = lower.replace(Regex("""([a-z])\1{2,}"""), "$1")
        if (collapsed1 in GREETING_SINGLE || collapsed1 in ACK_SINGLE || collapsed1 in VOCATIVE_TAIL) {
            return collapsed1
        }
        // Also collapse 3+ consecutive letters into 2 chars (goooood -> good, theeeek -> theek, haaaaan -> haan)
        val collapsed2Stretch = lower.replace(Regex("""([a-z])\1{2,}"""), "$1$1")
        if (collapsed2Stretch in GREETING_SINGLE || collapsed2Stretch in ACK_SINGLE || collapsed2Stretch in VOCATIVE_TAIL) {
            return collapsed2Stretch
        }
        // Fully deduplicated skeleton for stretched 2-char variants (okk -> ok, achhaa -> acha, heloo -> helo)
        val collapsedAll = lower.replace(Regex("""([a-z])\1+"""), "$1")
        if (collapsedAll in GREETING_SINGLE || collapsedAll in ACK_SINGLE || collapsedAll in VOCATIVE_TAIL) {
            return collapsedAll
        }
        if (collapsedAll == "helo") return "hello"
        if (LAUGHTER_REGEX.matches(collapsed1)) return collapsed1
        return collapsed1
    }

    private fun isEmojiOrPunctuationOnly(text: String): Boolean {
        val cps = text.codePoints().toArray()
        var i = 0
        while (i < cps.size) {
            val cp = cps[i]
            val nextCp = if (i + 1 < cps.size) cps[i + 1] else -1
            val nextNextCp = if (i + 2 < cps.size) cps[i + 2] else -1

            // Keycap emoji sequence: [0-9#*]\uFE0F?\u20E3
            if (nextCp == 0x20E3 || (nextCp == 0xFE0F && nextNextCp == 0x20E3)) {
                i += if (nextCp == 0x20E3) 2 else 3
                continue
            }

            if (!isNonTextCodePoint(cp)) {
                return false
            }
            i++
        }
        return true
    }

    private fun countNonEmojiChars(text: String): Int {
        var count = 0
        val cps = text.codePoints().toArray()
        for (cp in cps) {
            if (Character.isLetterOrDigit(cp)) {
                count++
            }
        }
        return count
    }

    private fun stripEmojiCodePoints(text: String): String {
        val sb = StringBuilder(text.length)
        val cps = text.codePoints().toArray()
        var i = 0
        while (i < cps.size) {
            val cp = cps[i]
            val nextCp = if (i + 1 < cps.size) cps[i + 1] else -1
            val nextNextCp = if (i + 2 < cps.size) cps[i + 2] else -1
            if (nextCp == 0x20E3 || (nextCp == 0xFE0F && nextNextCp == 0x20E3)) {
                sb.append(' ')
                i += if (nextCp == 0x20E3) 2 else 3
                continue
            }
            if (isEmojiLikeCodePoint(cp)) {
                sb.append(' ')
            } else {
                sb.appendCodePoint(cp)
            }
            i++
        }
        return sb.toString()
    }

    private fun isNonTextCodePoint(cp: Int): Boolean {
        if (Character.isWhitespace(cp) || Character.isSpaceChar(cp)) return true
        if (isEmojiLikeCodePoint(cp)) return true
        return when (Character.getType(cp).toByte()) {
            Character.CONNECTOR_PUNCTUATION,
            Character.DASH_PUNCTUATION,
            Character.START_PUNCTUATION,
            Character.END_PUNCTUATION,
            Character.INITIAL_QUOTE_PUNCTUATION,
            Character.FINAL_QUOTE_PUNCTUATION,
            Character.OTHER_PUNCTUATION,
            Character.MATH_SYMBOL,
            Character.CURRENCY_SYMBOL,
            Character.MODIFIER_SYMBOL,
            Character.OTHER_SYMBOL,
            Character.FORMAT,
            Character.CONTROL -> true
            else -> false
        }
    }

    private fun isEmojiLikeCodePoint(cp: Int): Boolean {
        if (cp == 0x200D || cp == 0xFE0E || cp == 0xFE0F || cp == 0x20E3) return true
        if (cp in 0x1F1E6..0x1F1FF) return true // Regional indicator flags
        if (cp in 0x1F3FB..0x1F3FF) return true // Skin tone modifiers
        if (cp in 0xE0020..0xE007F) return true // Subdivision tag chars
        if (cp in 0x1F300..0x1FAFF) return true // Misc pictographs / emojis
        if (cp in 0x2600..0x27BF) return true   // Dingbats / misc symbols
        return false
    }

    private fun normalizeWhitespace(raw: String): String {
        val noMarks = INVISIBLE_MARKS.replace(raw, "")
        return NON_STANDARD_SPACES.replace(noMarks, " ").trim()
    }
}
