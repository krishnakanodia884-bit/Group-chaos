package com.groupchaos.app.cards

import com.groupchaos.app.data.MessageHasher
import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.MessageEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID

enum class ContextRelationshipType {
    PROVISIONAL_EVENT,
    LOCATION_REPLY,
    TIME_DATE_REPLY,
    CORRECTION,
    CONFIRMATION,
    CONTRADICTION,
    AMBIGUOUS_TARGET
}

data class LocalContextFeedbackHint(
    val cueToken: String,
    val relationshipType: String,
    val wrongCount: Int,
    val correctCount: Int
)

data class ContextLinkProposal(
    val groupId: Long,
    val sourceMessageHash: String,
    val rootMessageHash: String,
    val cardId: Long? = null,
    val relationshipType: ContextRelationshipType,
    val confidence: CardConfidence,
    val processingState: String = STATE_SUGGESTED,
    val rejectedValue: String? = null,
    val proposedValue: String? = null,
    val evidenceSummary: String,
    val cueToken: String = ""
) {
    companion object {
        const val STATE_SUGGESTED = "SUGGESTED"
    }
}

data class ExistingContextLink(
    val groupId: Long,
    val sourceMessageHash: String,
    val rootMessageHash: String,
    val cardId: Long? = null,
    val relationshipType: String,
    val processingState: String,
    val rejectedValue: String? = null,
    val proposedValue: String? = null,
    val cueToken: String = ""
)

sealed interface ContextProposal {
    data object NoMatch : ContextProposal

    data class UpdateReviewSuggestion(
        val targetCardId: Long,
        val updatedCard: ScheduleCardEntity,
        val newHistory: List<CardHistoryEntity>,
        val linkRecord: ContextLinkProposal
    ) : ContextProposal

    data class CreateReviewCard(
        val extracted: ExtractedCardCandidate,
        val sourceText: String,
        val targetCandidateIds: List<Long>,
        val linkRecords: List<ContextLinkProposal>
    ) : ContextProposal
}

/**
 * Pure Kotlin bounded intra-group context & corrections engine.
 * Works strictly within one watched group across at most [MAX_CONTEXT_MESSAGES] prior messages
 * within [MAX_CONTEXT_WINDOW_MS], never mutates confirmed cards or user-edited fields,
 * and falls back to [CardStatus.NEEDS_REVIEW] whenever relationships or fields are uncertain.
 */
object LocalContextEngine {

    const val MAX_CONTEXT_MESSAGES = 10
    const val MAX_CONTEXT_WINDOW_MS = 5 * 60_000L
    const val MIN_CONTEXT_CONFIDENCE_GAP_INTERVENING = 3

    const val REASON_MULTI_PERSON_CONTEXT = "MULTI_PERSON_CONTEXT"
    const val REASON_FOLLOW_UP_LOCATION = "FOLLOW_UP_LOCATION"
    const val REASON_CONTEXT_CORRECTION = "CONTEXT_CORRECTION"
    const val REASON_CONTEXT_CONTRADICTION = "CONTEXT_CONTRADICTION"
    const val REASON_AMBIGUOUS_CONTEXT_TARGET = "AMBIGUOUS_CONTEXT_TARGET"
    const val REASON_USER_EDIT_CONFLICT = "USER_EDIT_CONFLICT"
    const val REASON_AMBIGUOUS_TIME = "AMBIGUOUS_TIME"

    private const val STATE_REJECTED_BY_USER = "REJECTED_BY_USER"

    private val IN_FLIGHT_CONTEXT_REASONS = setOf(
        REASON_MULTI_PERSON_CONTEXT,
        REASON_FOLLOW_UP_LOCATION,
        REASON_CONTEXT_CORRECTION,
        REASON_AMBIGUOUS_TIME,
        "PROVISIONAL_EVENT",
        "TIME_DATE_REPLY"
    )

    private val ISO_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    private val INVISIBLE_MARKS = setOf(
        '\uFEFF', '\u200E', '\u200F', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E'
    )

    private val JOKE_EMOJIS = listOf("😂", "🤣", "💀", "😭", "😅")

    private val JOKE_PHRASES = listOf(
        "lol", "lmao", "haha", "hahaha", "xd", "bhagwan bharose", "zindabad",
        "next janam", "sleep schedule", "neend", "kidney", "canteen", "chai peene",
        "terrace pe", "terrace", "sapne", "in your dreams", "karwa do",
        "shift kar do", "extend kar do", "cancel karwa", "dhuaan chhod"
    )

    private val QUESTION_START_REGEX = Regex(
        """^\s*(?:is\s+there|are\s+there|will\s+there|was\s+there|were\s+there|where|when|which|what|who|how|should\s+we|can\s+we|do\s+we|did\s+they|kya|kab|kaha|kahan|kidhar|kitne\s+baje|kon|kaun)\b""",
        RegexOption.IGNORE_CASE
    )

    private val QUESTION_HINT_REGEX = Regex(
        """(?i)(?:\?\s*$|\b(?:kya|kab|kahan|kidhar|kitne\s+baje)\b|\bhai\s+na\b|\bhoga\s+kya\b|\bhogi\s+kya\b|\bconfirmed\s*\?)"""
    )

    private val PERSONAL_OR_CHATTER_REGEX = Regex(
        """(?i)\b(?:lost|missing|forgot|forget|left\s+my|found|find|dropped|drop|stolen|pick(?:ed)?\s+up|pen|pencil|bottle|bag|backpack|keys?|charger|wallet|purse|phone|mobile|laptop|earphones?|airpods|umbrella|id\s+card|jacket|hoodie|spectacles|glasses|watch|lunch|tiffin|snack|snacks|food|coffee|tea|chai|samosa|hanging|chilling|sitting|waiting|going|went|coming|came|reached|woke|met|saw|friend|friends|birthday|party|match|movie|khoya|kho\s+gaya|kho\s+gayi|bhul|bhool|mila|mili|baitha|baithi|khada|peene|khane|missed|bunked|skipped|was\s+boring|was\s+good|was\s+fun|i\s+am|i'm|im|we\s+are|we're|he\s+is|she\s+is|they\s+are)\b"""
    )

    private val PAST_TENSE_RETROSPECTION_REGEX = Regex(
        """(?i)\b(?:yesterday(?:'s)?|last\s+(?:week|monday|tuesday|wednesday|thursday|friday|saturday|sunday)|was\s+(?:great|good|awesome|nice|amazing|interesting|helpful|boring|tough|hard|easy|fun|long|short)|ended|finished|got\s+over|attended|went\s+well)\b"""
    )

    private val SPECULATIVE_PROVISIONAL_REGEX = Regex(
        """(?i)\b(?:shayad|maybe|probably|might|perhaps|someday|confirm\s+nahi|not\s+confirmed|not\s+sure|unsure|idk|pata\s+nahi)\b"""
    )

    private val EVENT_NOUN_REGEX = Regex(
        """\b(class|classes|clas|lecture|lectures|lectur|lec|lab|labs|tutorial|tutorials|tut|quiz|quizzes|exam|exams|mid-sem|midsem|end-sem|endsem|test|viva|seminar|workshop|session|talk|demo|remedial|submission|deadline|assignment|project|proposal|roster)\b""",
        RegexOption.IGNORE_CASE
    )

    private val NEGATED_EVENT_REGEX = Regex(
        """(?i)(?:\b(?:there\s+is\s+no|there's\s+no|there\s+will\s+be\s+no|no|not\s+any|won't\s+be\s+(?:any\s+)?|will\s+not\s+be\s+(?:any\s+)?)\s+(?:extra\s+)?(?:class|classes|clas|lecture|lectures|lectur|lec|lab|labs|tutorial|tutorials|tut|quiz|exam|test|viva|seminar|workshop|session|talk|demo|remedial)\b|\b(?:class|classes|clas|lecture|lectur|lab|tutorial|tut|quiz|exam|test|viva|session|workshop)\s+(?:is\s+off|off\s+(?:today|tomorrow|hai)|(?:nahi|nahin|nhi|nai)\s+(?:hai|hogi|hoga)|is\s+not\s+happening|isn't\s+happening)\b|\b(?:aaj|kal|today|tomorrow|tmrw)\s+(?:koi\s+)?(?:class|lab|lecture|tutorial|quiz|exam|viva|workshop)\s+(?:nahi|nahin|nhi|nai)\b)"""
    )

    private val CANCEL_WORD_REGEX = Regex(
        """\b(?:cancelled|canceled|called\s+off|stand\s+cancelled|cancel)\b""",
        RegexOption.IGNORE_CASE
    )

    private val NEGATED_CANCEL_REGEX = Regex(
        """\b(?:not|isn't|aren't|wasn't|weren't|won't|wouldn't|hasn't|haven't|ain't|never|no\s+longer|nahi|nahin|nhi|nai|mat)\s+(?:be\s+|been\s+|being\s+|getting\s+|get\s+)?(?:cancelled|canceled|called\s+off|stand\s+cancelled)\b|\b(?:cancelled|canceled|cancel)\s+(?:nahi|nahin|nhi|nai|mat)\b""",
        RegexOption.IGNORE_CASE
    )

    private val DISJUNCTIVE_DATE_REGEX = Regex(
        """(?i)\b(?:kal|tomorrow|today|aaj|parso|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\s+(?:or|ya)\s+(?:kal|tomorrow|today|aaj|parso|monday|tuesday|wednesday|thursday|friday|saturday|sunday)\b"""
    )

    private val CONFIRMATION_EXACT_REGEX = Regex(
        """(?i)^(?:yes|yep|yeah|haan|ha|ji|confirmed|confirm|yes[,\s]+confirmed|haan[,\s]+confirmed|it\s+is\s+confirmed|it's\s+confirmed|correct|that's\s+right|thats\s+right|right|sahi\s+hai|bilkul|pakka)[.!]?$"""
    )

    private val UNCERTAINTY_REGEX = Regex(
        """(?i)^(?:shayad|maybe|not\s+sure|unsure|probably|tentative|confirm\s+nahi|not\s+confirmed|idk|pata\s+nahi)(?:\s+(?:hai|ho|hoga|hogi))?[.!]?$|\b(?:shayad|maybe|not\s+sure|confirm\s+nahi|not\s+confirmed)\b"""
    )

    private val NON_VENUE_ACADEMIC_FOLLOWING = Regex(
        """(?i)^\s+(?:year|calendar|session|performance|record|credit|credits|probation|integrity|honesty|term|semester|rules|policy|council|staff|dean)\b"""
    )

    private val NON_VENUE_ADMIN_PREFIX = Regex(
        """(?i)\b(?:group|whatsapp|channel|system|page|sub)\s+$"""
    )

    private val NON_VENUE_ADMIN_SUFFIX = Regex(
        """(?i)^\s+(?:panel|rights|permission|permissions|role|settings|account|password|console|only|sir|ma'am|mam|bhai)\b"""
    )

    private val SUBJECT_LAB_NO_DIGIT_REGEX = Regex(
        """^(?:Embedded|Hardware|Software|Electronics|Robotics|Computer|Physics|Chemistry|Bio|CS|IT|ECE|Mech|Civil|Electrical|Design|Network|DBMS|OS|AI|ML)\s+Lab$""",
        RegexOption.IGNORE_CASE
    )

    private val LOCATION_PREP_BEFORE_REGEX = Regex(
        """(?i)(?:^|\b)(?:in|at|on|to|near|inside|from)\s+(?:the\s+)?$"""
    )

    private val HINGLISH_POSTPOSITION_AFTER_REGEX = Regex(
        """(?i)^\s*(?:mein|me|me'n|pe|par)\b"""
    )

    private val VENUE_PATTERNS = listOf(
        Regex("""\b(?:Examination|Exam)\s+Hall\s+[A-Z0-9-]+\b""", RegexOption.IGNORE_CASE),
        Regex("""\bBlock\s+[A-Z0-9]+\s+Lab\s*[-\s]?\s*\d+\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:Embedded|Hardware|Software|Electronics|Robotics|Computer|Physics|Chemistry|Bio|CS|IT|ECE|Mech|Civil|Electrical|Design|Network|DBMS|OS|AI|ML)\s+Lab(?:\s*[-\s]?\s*\d+)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bSeminar\s+Hall(?:\s+[A-Z0-9-]+)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bLecture\s+(?:Hall|Theatre)(?:\s+[A-Z0-9-]+)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bConference\s+Room(?:\s+[A-Z0-9-]+)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bMain\s+(?:Auditorium|Audi|Ground|Building|Hall)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bCentral\s+Library\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:Admin(?:istration)?|Academic)\s+(?:Building|Block|Bldg)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:LT|LH|CR|CS|Room|Rm)\s*[-\s]?\s*\d+[A-Z]?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bLab\s*[-\s]?\s*\d+[A-Z]?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bBlock\s+[A-Z0-9]+\b""", RegexOption.IGNORE_CASE),
        Regex("""\b[A-Z0-9]{1,3}\s+Block\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:Auditorium|Audi(?:-\d+)?|Library)\b""", RegexOption.IGNORE_CASE),
        Regex("""\b[\p{L}]{2,24}\s+(?:Building|Block|Bldg|Hall|Wing)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bAdmin(?:istration)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bAcademic\b""", RegexOption.IGNORE_CASE)
    )

    private val BAD_BUILDING_PREFIXES = setOf(
        "no", "not", "my", "this", "that", "the", "a", "an", "in", "at", "on", "to", "from",
        "your", "his", "her", "our", "their", "some", "any", "every", "which", "what", "where",
        "when", "lost", "found", "same", "other", "another", "old", "new"
    )

    private val LOCATION_FRAME_PREFIX = Regex(
        """(?i)^(?:it(?:'s|\s+is)?\s+|that(?:'s|\s+is)?\s+|venue(?:\s+is)?\s*[:\-]?\s+|location(?:\s+is)?\s*[:\-]?\s+|room(?:\s+is)?\s*[:\-]?\s+|class\s+(?:is|will\s+be|hogi|hai)\s+|held\s+|shifted\s+to\s+|moved\s+to\s+)?(?:in|at|on|to|near|inside)\s+(?:the\s+)?(.+?)[.!?]*$"""
    )

    private val LOCATION_HINGLISH_FRAME = Regex(
        """(?i)^(?:it(?:'s|\s+is)?\s+|class\s+|lab\s+)?(.+?)\s+(?:mein|me|me'n|pe|par)(?:\s+(?:hai|hoga|hogi|hain))?[.!?]*$"""
    )

    private val CONTRASTIVE_NOT_X_Y = Regex(
        """(?i)^(?:(?:correction|wait|sorry|actually|no|nope|nahi|nahin|nhi|nai)(?:[\s,]+(?:typo|actually|bhai|sir|mam))*\s*[,;:\-]?\s*)?not\s+(?:in\s+|at\s+)?(.+?)\s*[,;]\s*(?:it(?:'s|\s+is)?\s+|rather\s+|instead\s+|but\s+)?(?:in\s+|at\s+)?(.+?)[.!?]*$"""
    )

    private val CONTRASTIVE_Y_NOT_X = Regex(
        """(?i)^(?:(?:correction|wait|sorry|actually|no|nope|nahi|nahin|nhi|nai)(?:[\s,]+(?:typo|actually|bhai|sir|mam))*\s*[,;:\-]?\s*)?(?:(?:venue|location|room)\s+is\s+|it(?:'s|\s+is)?\s+)?(?:in\s+|at\s+)?(.+?)\s*,\s*not\s+(?:in\s+|at\s+)?(.+?)[.!?]*$"""
    )

    private val CONTRASTIVE_HINGLISH_NAHI = Regex(
        """(?i)^(.+?)\s+(?:nahi|nahin|nhi|nai)\s*[,;]\s*(.+?)[.!?]*$"""
    )

    private val CONTRASTIVE_KI_JAGAH = Regex(
        """(?i)^(.+?)\s+ki\s+jagah\s+(.+?)[.!?]*$"""
    )

    private val SIMPLE_CORRECTION_PREFIX = Regex(
        """(?i)^(?:(?:wait|sorry|oops|my\s+bad|no|nope|nahi|nahin|nhi|nai|actually|correction|update|galat|typo)(?:[\s,]+(?:typo|actually|no|nope|nahi|nahin|nhi|nai|bhai|bro|sir|ma'am|mam|yaar))*\s*[,;:\-]\s*|(?:actually|sorry|correction|update)\s+)(.+?)[.!?]*$|^no\s+(?:in|at)\s+(.+?)[.!?]*$|^(?:nahi|nai)\s+(.+?)[.!?]*$"""
    )

    private val CLEAR_TIME_REGEX = Regex(
        """\b(\d{1,2})(?::(\d{2}))?\s*(a\.?\s*m\.?|p\.?\s*m\.?)(?![a-z0-9])|\b([01]?\d|2[0-3]):([0-5]\d)\b""",
        RegexOption.IGNORE_CASE
    )

    private val HINGLISH_BAJE_REGEX = Regex(
        """(?i)(?:\b(subah|morning|dopahar|afternoon|sham|shaam|evening|raat|night)\s+)?(\d{1,2})(?::(\d{2}))?\s*baje\b(?:\s+(am|pm|subah|morning|dopahar|afternoon|sham|shaam|evening|raat|night))?"""
    )

    private val BARE_HOUR_WITH_PREP_REGEX = Regex(
        """(?i)(?:^\s*(?:at|around)\s+|(?:^|\s)@\s*|\b(?:at|around|shifted\s+to|moved\s+to|rescheduled\s+to|changed\s+to)\s+)(1[0-2]|[1-9])\b(?![:\d/\-%]|\.\d|(?:st|nd|rd|th)\b|\s*(?:a\.?\s*m\.?|p\.?\s*m\.?|baje|hrs?|hours?|mins?|minutes?|days?|weeks?|months?|years?|marks?|points?|questions?|pages?|slides?|students?|people|groups?|teams?|places?|times?|floors?|rooms?|halls?|blocks?|percent|km|m)\b)"""
    )

    private val STANDALONE_BARE_HOUR_REGEX = Regex(
        """^\s*(1[0-2]|[1-9])\s*[.?!]*$"""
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

    private val EXPLICIT_DATE_DMY_REGEX = Regex(
        """\b(\d{1,2})[/\-](\d{1,2})(?:[/\-](\d{2,4}))?\b"""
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

    private val DATE_TOKEN_REGEX = Regex(
        """\b(?:parso|day\s+after\s+tomorrow|kal|tomorrow|tommorow|tomorow|tmrw(?:'s)?|aaj|today(?:'s)?)\b|\b\d{1,2}[/\-]\d{1,2}(?:[/\-]\d{2,4})?\b|\b\d{1,2}(?:st|nd|rd|th)?\s+(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)(?:\s+\d{4})?\b|\b(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|june?|july?|aug(?:ust)?|sep(?:t(?:ember)?)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)\s+\d{1,2}(?:st|nd|rd|th)?(?:,?\s+\d{4})?\b|\b(?:next\s+)?(?:monday|mon|tuesday|tues?|wednesday|wed|thursday|thurs?|friday|fri|saturday|sat|sunday|sun)\b""",
        RegexOption.IGNORE_CASE
    )

    private val GENERIC_EVENT_WORDS = setOf(
        "class", "classes", "clas", "lecture", "lectures", "lectur", "lec", "lab", "labs",
        "tutorial", "tutorials", "tut", "quiz", "quizzes", "exam", "exams", "test", "viva",
        "seminar", "workshop", "session", "talk", "demo", "remedial", "submission",
        "deadline", "assignment", "project"
    )

    private val NON_TOPIC_WORDS = GENERIC_EVENT_WORDS + setOf(
        "there", "no", "not", "nahi", "nahin", "nhi", "nai", "any", "some", "extra", "remedial",
        "practical", "special", "we", "are", "is", "am", "was", "were", "be", "been", "being",
        "have", "has", "had", "will", "would", "can", "could", "should", "may", "might", "must",
        "scheduled", "planned", "starting", "shortly", "soon", "today", "todays", "tomorrow",
        "yesterday", "kal", "aaj", "parso", "tmrw", "tommorow", "tomorow", "someday", "prof",
        "professor", "sir", "mam", "maam", "madam", "instructor", "teacher", "ta", "cr", "busy",
        "free", "bhai", "bro", "yaar", "dost", "guys", "everyone", "all", "koi", "kuch", "abhi",
        "hua", "hui", "huye", "gaya", "gayi", "hoga", "hogi", "hai", "hain", "tha", "thi", "the",
        "just", "only", "also", "actually", "sorry", "wait", "typo", "oops", "it", "its", "that",
        "this", "one", "got", "over", "cancel", "cancelled", "canceled", "off"
    )

    private enum class FeedbackGate {
        NORMAL,
        REQUIRE_STRICT,
        SUPPRESS_WEAK
    }

    private data class ProvisionalEvent(
        val message: MessageEntity,
        val title: String,
        val type: CardType,
        val topicTokens: Set<String>,
        val eventDateIso: String?,
        val eventTime24h: String?,
        val ambiguousTimeRaw: String?,
        val inlineVenue: String?
    )

    private sealed interface FollowUpCue {
        val cueToken: String
        val isQuestion: Boolean
    }

    private data class LocationCue(
        val venue: String,
        override val cueToken: String,
        override val isQuestion: Boolean,
        val isExplicitFrame: Boolean
    ) : FollowUpCue

    private data class TimeDateCue(
        val dateIso: String?,
        val time24h: String?,
        val ambiguousTimeRaw: String?,
        val venue: String? = null,
        override val cueToken: String,
        override val isQuestion: Boolean,
        val isBareNumberOnly: Boolean
    ) : FollowUpCue

    private data class CorrectionCue(
        val rejectedVenue: String?,
        val proposedVenue: String?,
        val rejectedTimeRaw: String?,
        val proposedTime24h: String?,
        val proposedAmbiguousTime: String?,
        val rejectedDateIso: String?,
        val proposedDateIso: String?,
        override val cueToken: String,
        val hasContrastiveOldValue: Boolean,
        val eventTokensInMessage: Set<String>
    ) : FollowUpCue {
        override val isQuestion: Boolean = false
    }

    private data class ConfirmationCue(
        override val cueToken: String
    ) : FollowUpCue {
        override val isQuestion: Boolean = false
    }

    private data class UncertaintyCue(
        override val cueToken: String
    ) : FollowUpCue {
        override val isQuestion: Boolean = false
    }

    private data class ContradictionCue(
        val eventTokens: Set<String>,
        val dateIso: String?,
        val isNegatedCancel: Boolean,
        val rawNegativeLabel: String,
        override val cueToken: String
    ) : FollowUpCue {
        override val isQuestion: Boolean = false
    }

    private data class AnalyzedMessage(
        val message: MessageEntity,
        val cleaned: String,
        val isQuestion: Boolean,
        val isJokeOrChatter: Boolean,
        val isCancellation: Boolean,
        val provisionalEvent: ProvisionalEvent?,
        val followUpCue: FollowUpCue?,
        val standaloneCandidate: ExtractedCardCandidate?
    )

    fun evaluate(
        currentMessage: MessageEntity,
        recentGroupMessages: List<MessageEntity>,
        existingGroupCards: List<ScheduleCardEntity>,
        subject: String = "",
        zoneId: ZoneId = ZoneId.systemDefault(),
        feedbackHints: List<LocalContextFeedbackHint> = emptyList(),
        existingLinks: List<ExistingContextLink> = emptyList()
    ): ContextProposal {
        if (currentMessage.messageTime <= 0L || currentMessage.text.isBlank()) {
            return ContextProposal.NoMatch
        }
        val groupId = currentMessage.groupId
        val currentHash = currentMessage.dedupeHash
        if (currentHash.isNotEmpty()) {
            if (existingGroupCards.any { it.groupId == groupId && it.sourceMessageHash == currentHash }) {
                return ContextProposal.NoMatch
            }
            if (existingLinks.any { it.groupId == groupId && it.sourceMessageHash == currentHash }) {
                return ContextProposal.NoMatch
            }
        }

        val sameGroupCards = existingGroupCards.filter {
            it.groupId == groupId &&
                it.mergedIntoCardId == null &&
                it.status != CardStatus.DISMISSED.name
        }

        val priorMessages = filterAndOrderPriorMessages(
            currentMessage = currentMessage,
            recentGroupMessages = recentGroupMessages
        )
        val analyzedPrior = priorMessages.map { analyzeMessage(it, subject, zoneId) }
        val analyzedCurrent = analyzeMessage(currentMessage, subject, zoneId)

        if (analyzedCurrent.isJokeOrChatter) {
            return ContextProposal.NoMatch
        }

        // Single-message provisional event with inline campus building venue (e.g., "Class in Academic.")
        // when OfflineCardExtractor did not recognize the building token.
        val currentProv = analyzedCurrent.provisionalEvent
        if (currentProv != null && currentProv.inlineVenue != null && analyzedCurrent.standaloneCandidate == null) {
            return handleInlineProvisionalVenue(
                current = analyzedCurrent,
                prov = currentProv,
                analyzedPrior = analyzedPrior,
                sameGroupCards = sameGroupCards,
                feedbackHints = feedbackHints,
                existingLinks = existingLinks
            )
        }

        val cue = analyzedCurrent.followUpCue ?: return ContextProposal.NoMatch
        if (cue.isQuestion) {
            return ContextProposal.NoMatch
        }

        return when (cue) {
            is ContradictionCue -> handleContradiction(
                current = analyzedCurrent,
                cue = cue,
                analyzedPrior = analyzedPrior,
                sameGroupCards = sameGroupCards,
                feedbackHints = feedbackHints
            )

            is CorrectionCue -> handleValueOrCorrectionFollowUp(
                current = analyzedCurrent,
                cue = cue,
                analyzedPrior = analyzedPrior,
                sameGroupCards = sameGroupCards,
                zoneId = zoneId,
                feedbackHints = feedbackHints,
                existingLinks = existingLinks
            )

            is LocationCue -> handleValueOrCorrectionFollowUp(
                current = analyzedCurrent,
                cue = cue,
                analyzedPrior = analyzedPrior,
                sameGroupCards = sameGroupCards,
                zoneId = zoneId,
                feedbackHints = feedbackHints,
                existingLinks = existingLinks
            )

            is TimeDateCue -> handleValueOrCorrectionFollowUp(
                current = analyzedCurrent,
                cue = cue,
                analyzedPrior = analyzedPrior,
                sameGroupCards = sameGroupCards,
                zoneId = zoneId,
                feedbackHints = feedbackHints,
                existingLinks = existingLinks
            )

            is ConfirmationCue -> handleConfirmation(
                current = analyzedCurrent,
                cue = cue,
                analyzedPrior = analyzedPrior,
                sameGroupCards = sameGroupCards,
                feedbackHints = feedbackHints,
                existingLinks = existingLinks
            )

            is UncertaintyCue -> handleUncertainty(
                current = analyzedCurrent,
                cue = cue,
                analyzedPrior = analyzedPrior,
                sameGroupCards = sameGroupCards,
                feedbackHints = feedbackHints,
                existingLinks = existingLinks
            )
        }
    }

    /**
     * Converts a [ContextProposal.CreateReviewCard] into a [ReconcilePlan.CreateCard] ready for Room persistence,
     * preserving [CreateReviewCard.targetCandidateIds] and adding field diff history when a previous value is known.
     */
    fun toCreateCardPlan(
        proposal: ContextProposal.CreateReviewCard,
        groupId: Long,
        groupName: String,
        subject: String,
        sender: String,
        sentAtMillis: Long,
        sourceMessageHash: String
    ): ReconcilePlan.CreateCard {
        val extracted = proposal.extracted
        val excerpt = CardExcerptFormatter.format(proposal.sourceText)
        val candidateIdsStr = CardExcerptFormatter.serializeCandidateIds(proposal.targetCandidateIds)
        val card = ScheduleCardEntity(
            type = extracted.type.name,
            title = extracted.title,
            eventDate = extracted.eventDateIso,
            eventTime = extracted.eventTime24h,
            venue = extracted.venue,
            status = CardStatus.NEEDS_REVIEW.name,
            subject = subject.trim(),
            groupId = groupId,
            groupName = groupName,
            confidence = extracted.confidence.name,
            sourceSender = sender,
            sourceTime = sentAtMillis,
            sourceExcerpt = excerpt,
            sourceMessageHash = sourceMessageHash,
            reviewReason = extracted.reviewReason ?: REASON_MULTI_PERSON_CONTEXT,
            candidateCardIds = candidateIdsStr,
            createdAt = sentAtMillis,
            updatedAt = sentAtMillis
        )
        val actionGroup = sourceMessageHash.ifEmpty { UUID.randomUUID().toString() }
        val history = mutableListOf(
            CardHistoryEntity(
                cardId = 0,
                fieldChanged = CardField.CREATED.name,
                oldValue = null,
                newValue = extracted.reviewReason ?: REASON_MULTI_PERSON_CONTEXT,
                sourceSender = sender,
                sourceTime = sentAtMillis,
                sourceExcerpt = excerpt,
                changedByUser = false,
                actionGroupId = actionGroup,
                createdAt = sentAtMillis
            )
        )
        extracted.previousDateHint?.takeIf { extracted.eventDateIso != null && it != extracted.eventDateIso }?.let { prev ->
            history.add(
                historyEntry(CardField.DATE, prev, extracted.eventDateIso, sender, sentAtMillis, excerpt, actionGroup)
            )
        }
        extracted.previousTimeHint?.takeIf {
            val next = extracted.eventTime24h ?: extracted.ambiguousTimeRaw
            next != null && it != next
        }?.let { prev ->
            val next = extracted.eventTime24h ?: extracted.ambiguousTimeRaw
            history.add(
                historyEntry(CardField.TIME, prev, next, sender, sentAtMillis, excerpt, actionGroup)
            )
        }
        extracted.previousVenueHint?.takeIf { extracted.venue != null && !it.equals(extracted.venue, ignoreCase = true) }?.let { prev ->
            history.add(
                historyEntry(CardField.VENUE, prev, extracted.venue, sender, sentAtMillis, excerpt, actionGroup)
            )
        }
        return ReconcilePlan.CreateCard(card = card, initialHistory = history)
    }

    private fun handleInlineProvisionalVenue(
        current: AnalyzedMessage,
        prov: ProvisionalEvent,
        analyzedPrior: List<AnalyzedMessage>,
        sameGroupCards: List<ScheduleCardEntity>,
        feedbackHints: List<LocalContextFeedbackHint>,
        existingLinks: List<ExistingContextLink>
    ): ContextProposal {
        val venue = prov.inlineVenue ?: return ContextProposal.NoMatch
        val cueToken = normalizeCueToken("in $venue")
        val gate = feedbackGate(cueToken, ContextRelationshipType.LOCATION_REPLY, feedbackHints)
        if (gate == FeedbackGate.SUPPRESS_WEAK) {
            return ContextProposal.NoMatch
        }

        val activeMatching = findMatchingActiveCards(
            topicTokens = prov.topicTokens,
            dateIso = prov.eventDateIso,
            cards = sameGroupCards.filter { it.status != CardStatus.CANCELLED.name },
            currentMillis = current.message.messageTime
        )
        if (activeMatching.size >= 2) {
            val ids = activeMatching.map { it.id }
            return ContextProposal.CreateReviewCard(
                extracted = ExtractedCardCandidate(
                    actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                    type = prov.type,
                    title = prov.title,
                    eventDateIso = prov.eventDateIso,
                    eventTime24h = prov.eventTime24h,
                    ambiguousTimeRaw = prov.ambiguousTimeRaw,
                    venue = venue,
                    status = CardStatus.NEEDS_REVIEW,
                    confidence = CardConfidence.LOW,
                    reviewReason = REASON_AMBIGUOUS_CONTEXT_TARGET,
                    previousDateHint = null,
                    previousTimeHint = null,
                    previousVenueHint = null,
                    topicTokens = prov.topicTokens
                ),
                sourceText = formatContextExcerpt(listOf(current.cleaned)),
                targetCandidateIds = ids,
                linkRecords = listOf(
                    ContextLinkProposal(
                        groupId = current.message.groupId,
                        sourceMessageHash = current.message.dedupeHash,
                        rootMessageHash = current.message.dedupeHash,
                        cardId = null,
                        relationshipType = ContextRelationshipType.AMBIGUOUS_TARGET,
                        confidence = CardConfidence.LOW,
                        proposedValue = venue,
                        evidenceSummary = formatContextExcerpt(listOf(current.cleaned)),
                        cueToken = cueToken
                    )
                )
            )
        }

        val singleActive = activeMatching.singleOrNull()
        if (singleActive != null &&
            isEligibleInFlightReviewCard(singleActive, current.message.messageTime, analyzedPrior, existingLinks) &&
            hasSameEventKindOrSpecificTopic(prov.topicTokens, OfflineCardExtractor.extractTopicTokensForCard(singleActive.title))
        ) {
            if (singleActive.venue.equals(venue, ignoreCase = true)) {
                return ContextProposal.NoMatch
            }
            val excerpt = buildUpdatedExcerpt(singleActive, analyzedPrior, current.cleaned)
            val link = ContextLinkProposal(
                groupId = current.message.groupId,
                sourceMessageHash = current.message.dedupeHash,
                rootMessageHash = resolveRootMessageHash(singleActive, analyzedPrior, current.message.dedupeHash),
                cardId = singleActive.id,
                relationshipType = ContextRelationshipType.CORRECTION,
                confidence = CardConfidence.LOW,
                rejectedValue = singleActive.venue,
                proposedValue = venue,
                evidenceSummary = CardExcerptFormatter.format(current.cleaned),
                cueToken = cueToken
            )
            val actionGroup = current.message.dedupeHash.ifEmpty { UUID.randomUUID().toString() }
            val updated = singleActive.copy(
                venue = venue,
                reviewReason = REASON_CONTEXT_CORRECTION,
                sourceSender = current.message.sender,
                sourceTime = current.message.messageTime,
                sourceExcerpt = excerpt,
                sourceMessageHash = current.message.dedupeHash,
                updatedAt = maxOf(singleActive.updatedAt, current.message.messageTime)
            )
            val hist = historyEntry(
                field = CardField.VENUE,
                oldValue = singleActive.venue,
                newValue = venue,
                sender = current.message.sender,
                sentAtMillis = current.message.messageTime,
                excerpt = excerpt,
                actionGroupId = actionGroup
            ).copy(cardId = singleActive.id)
            return ContextProposal.UpdateReviewSuggestion(
                targetCardId = singleActive.id,
                updatedCard = updated,
                newHistory = listOf(hist),
                linkRecord = link
            )
        }

        val isConflict = singleActive != null
        val reason = when {
            singleActive != null && CardField.VENUE in CardExcerptFormatter.parseEditedFields(singleActive.editedFields) ->
                REASON_USER_EDIT_CONFLICT
            isConflict -> REASON_CONTEXT_CORRECTION
            else -> REASON_FOLLOW_UP_LOCATION
        }
        val excerpt = formatContextExcerpt(listOf(current.cleaned))
        val prevVenue = singleActive?.venue?.takeIf { !it.equals(venue, ignoreCase = true) }
        return ContextProposal.CreateReviewCard(
            extracted = ExtractedCardCandidate(
                actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                type = prov.type,
                title = prov.title,
                eventDateIso = prov.eventDateIso ?: singleActive?.eventDate,
                eventTime24h = prov.eventTime24h ?: singleActive?.eventTime,
                ambiguousTimeRaw = prov.ambiguousTimeRaw,
                venue = venue,
                status = CardStatus.NEEDS_REVIEW,
                confidence = CardConfidence.LOW,
                reviewReason = reason,
                previousDateHint = null,
                previousTimeHint = null,
                previousVenueHint = prevVenue,
                topicTokens = prov.topicTokens
            ),
            sourceText = excerpt,
            targetCandidateIds = listOfNotNull(singleActive?.id),
            linkRecords = listOf(
                ContextLinkProposal(
                    groupId = current.message.groupId,
                    sourceMessageHash = current.message.dedupeHash,
                    rootMessageHash = current.message.dedupeHash,
                    cardId = null,
                    relationshipType = if (isConflict) ContextRelationshipType.CORRECTION else ContextRelationshipType.LOCATION_REPLY,
                    confidence = CardConfidence.LOW,
                    rejectedValue = prevVenue,
                    proposedValue = venue,
                    evidenceSummary = excerpt,
                    cueToken = cueToken
                )
            )
        )
    }

    private fun handleContradiction(
        current: AnalyzedMessage,
        cue: ContradictionCue,
        analyzedPrior: List<AnalyzedMessage>,
        sameGroupCards: List<ScheduleCardEntity>,
        feedbackHints: List<LocalContextFeedbackHint>
    ): ContextProposal {
        val gate = feedbackGate(cue.cueToken, ContextRelationshipType.CONTRADICTION, feedbackHints)
        if (gate == FeedbackGate.SUPPRESS_WEAK && cue.eventTokens.isEmpty()) {
            return ContextProposal.NoMatch
        }

        if (cue.isNegatedCancel) {
            val cancelledCards = sameGroupCards.filter { card ->
                card.status == CardStatus.CANCELLED.name &&
                    (cue.eventTokens.isEmpty() ||
                        topicsCompatible(cue.eventTokens, OfflineCardExtractor.extractTopicTokensForCard(card.title)))
            }
            val recentCancelMsg = findReachablePriorMessages(
                analyzedPrior = analyzedPrior,
                maxIntervening = if (gate == FeedbackGate.REQUIRE_STRICT) 0 else MIN_CONTEXT_CONFIDENCE_GAP_INTERVENING - 1
            ).firstOrNull { msg ->
                msg.isCancellation &&
                    (cue.eventTokens.isEmpty() ||
                        topicsCompatible(cue.eventTokens, msg.provisionalEvent?.topicTokens ?: OfflineCardExtractor.extractTopicTokensForCard(msg.cleaned)))
            }
            if (cancelledCards.isEmpty() && recentCancelMsg == null) {
                return ContextProposal.NoMatch
            }
            val targetCard = cancelledCards.firstOrNull()
            val segments = listOfNotNull(recentCancelMsg?.cleaned ?: targetCard?.sourceExcerpt, current.cleaned)
            val excerpt = formatContextExcerpt(segments)
            val title = targetCard?.title ?: recentCancelMsg?.provisionalEvent?.title ?: "Class"
            val rootHash = recentCancelMsg?.message?.dedupeHash ?: targetCard?.sourceMessageHash ?: current.message.dedupeHash
            return ContextProposal.CreateReviewCard(
                extracted = ExtractedCardCandidate(
                    actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                    type = targetCard?.let { runCatching { CardType.valueOf(it.type) }.getOrNull() } ?: CardType.SCHEDULE,
                    title = title,
                    eventDateIso = cue.dateIso ?: targetCard?.eventDate,
                    eventTime24h = targetCard?.eventTime,
                    ambiguousTimeRaw = null,
                    venue = targetCard?.venue,
                    status = CardStatus.NEEDS_REVIEW,
                    confidence = CardConfidence.LOW,
                    reviewReason = REASON_CONTEXT_CONTRADICTION,
                    previousDateHint = null,
                    previousTimeHint = null,
                    previousVenueHint = null,
                    topicTokens = cue.eventTokens.ifEmpty { setOf("class") }
                ),
                sourceText = excerpt,
                targetCandidateIds = cancelledCards.map { it.id },
                linkRecords = listOf(
                    ContextLinkProposal(
                        groupId = current.message.groupId,
                        sourceMessageHash = current.message.dedupeHash,
                        rootMessageHash = rootHash,
                        cardId = null,
                        relationshipType = ContextRelationshipType.CONTRADICTION,
                        confidence = CardConfidence.LOW,
                        rejectedValue = "CANCELLED",
                        proposedValue = cue.rawNegativeLabel,
                        evidenceSummary = excerpt,
                        cueToken = cue.cueToken
                    )
                )
            )
        }

        val maxIntervening = if (gate == FeedbackGate.REQUIRE_STRICT) 0 else MIN_CONTEXT_CONFIDENCE_GAP_INTERVENING - 1
        val reachableMsgs = findReachablePriorMessages(analyzedPrior, maxIntervening)
        val reachableProv = reachableMsgs.filter {
            it.provisionalEvent != null &&
                topicsCompatible(cue.eventTokens, it.provisionalEvent.topicTokens) &&
                (cue.dateIso == null || it.provisionalEvent.eventDateIso == null || cue.dateIso == it.provisionalEvent.eventDateIso)
        }

        val activeCards = sameGroupCards.filter { card ->
            card.status != CardStatus.CANCELLED.name &&
                topicsCompatible(cue.eventTokens, OfflineCardExtractor.extractTopicTokensForCard(card.title)) &&
                (cue.dateIso == null || card.eventDate == null || card.eventDate == cue.dateIso) &&
                (card.sourceMessageHash in reachableMsgs.map { it.message.dedupeHash } ||
                    current.message.messageTime - card.sourceTime in 0L..24 * 3600_000L ||
                    (card.eventDate != null && (cue.dateIso == null || card.eventDate == cue.dateIso)))
        }

        if (reachableProv.isEmpty() && activeCards.isEmpty()) {
            return ContextProposal.NoMatch
        }

        val primaryCard = activeCards.firstOrNull()
        val primaryProv = reachableProv.lastOrNull()?.provisionalEvent
        val title = primaryCard?.title ?: primaryProv?.title ?: cue.eventTokens.firstOrNull()
            ?.replaceFirstChar { it.titlecase(Locale.US) } ?: "Class"
        val segments = listOfNotNull(
            primaryProv?.message?.text?.trim() ?: primaryCard?.sourceExcerpt,
            current.cleaned
        )
        val excerpt = formatContextExcerpt(segments)
        val rootHash = primaryProv?.message?.dedupeHash ?: primaryCard?.sourceMessageHash ?: current.message.dedupeHash

        return ContextProposal.CreateReviewCard(
            extracted = ExtractedCardCandidate(
                actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                type = primaryCard?.let { runCatching { CardType.valueOf(it.type) }.getOrNull() }
                    ?: primaryProv?.type
                    ?: CardType.SCHEDULE,
                title = title,
                eventDateIso = cue.dateIso ?: primaryCard?.eventDate ?: primaryProv?.eventDateIso,
                eventTime24h = primaryCard?.eventTime ?: primaryProv?.eventTime24h,
                ambiguousTimeRaw = primaryProv?.ambiguousTimeRaw,
                venue = primaryCard?.venue ?: primaryProv?.inlineVenue,
                status = CardStatus.NEEDS_REVIEW,
                confidence = CardConfidence.LOW,
                reviewReason = REASON_CONTEXT_CONTRADICTION,
                previousDateHint = null,
                previousTimeHint = null,
                previousVenueHint = null,
                topicTokens = cue.eventTokens
            ),
            sourceText = excerpt,
            targetCandidateIds = activeCards.map { it.id },
            linkRecords = listOf(
                ContextLinkProposal(
                    groupId = current.message.groupId,
                    sourceMessageHash = current.message.dedupeHash,
                    rootMessageHash = rootHash,
                    cardId = null,
                    relationshipType = ContextRelationshipType.CONTRADICTION,
                    confidence = CardConfidence.LOW,
                    rejectedValue = title,
                    proposedValue = cue.rawNegativeLabel,
                    evidenceSummary = excerpt,
                    cueToken = cue.cueToken
                )
            )
        )
    }

    private fun handleValueOrCorrectionFollowUp(
        current: AnalyzedMessage,
        cue: FollowUpCue,
        analyzedPrior: List<AnalyzedMessage>,
        sameGroupCards: List<ScheduleCardEntity>,
        zoneId: ZoneId,
        feedbackHints: List<LocalContextFeedbackHint>,
        existingLinks: List<ExistingContextLink>
    ): ContextProposal {
        val relType = when (cue) {
            is CorrectionCue -> ContextRelationshipType.CORRECTION
            is LocationCue -> ContextRelationshipType.LOCATION_REPLY
            is TimeDateCue -> ContextRelationshipType.TIME_DATE_REPLY
            else -> return ContextProposal.NoMatch
        }

        val gate = feedbackGate(cue.cueToken, relType, feedbackHints)
        if (gate == FeedbackGate.SUPPRESS_WEAK) {
            val hasStrongSelfAnchor = cue is CorrectionCue &&
                (cue.hasContrastiveOldValue || cue.eventTokensInMessage.isNotEmpty())
            if (!hasStrongSelfAnchor) {
                return ContextProposal.NoMatch
            }
        }

        val maxIntervening = if (gate == FeedbackGate.REQUIRE_STRICT || gate == FeedbackGate.SUPPRESS_WEAK) {
            0
        } else {
            MIN_CONTEXT_CONFIDENCE_GAP_INTERVENING - 1
        }

        val reachableMsgs = findReachablePriorMessages(analyzedPrior, maxIntervening)

        // Bare number ("10.") without preposition or correction cue only resolves immediately after a time question.
        if (cue is TimeDateCue && cue.isBareNumberOnly) {
            val prevMsg = analyzedPrior.lastOrNull()
            val prevIsTimeQuestion = prevMsg != null &&
                prevMsg.followUpCue is TimeDateCue &&
                prevMsg.followUpCue.isQuestion
            if (!prevIsTimeQuestion) {
                return ContextProposal.NoMatch
            }
        }

        val filterTokens = when (cue) {
            is CorrectionCue -> cue.eventTokensInMessage
            else -> emptySet()
        }

        val reachableProvisionalEvents = reachableMsgs
            .mapNotNull { it.provisionalEvent }
            .filter { filterTokens.isEmpty() || topicsCompatible(filterTokens, it.topicTokens) }

        // Bare time correction without "at"/"baje"/"am/pm" (e.g. "No, 10.") requires time context
        if (cue is CorrectionCue &&
            cue.proposedVenue == null &&
            cue.proposedTime24h == null &&
            cue.proposedDateIso == null &&
            cue.proposedAmbiguousTime != null &&
            !Regex("""(?i)\b(?:at|baje|am|pm)\b""").containsMatchIn(current.cleaned)
        ) {
            val hasTimeContext = findPriorTimeQuestion(reachableMsgs) != null ||
                reachableProvisionalEvents.any { it.eventTime24h != null || it.ambiguousTimeRaw != null } ||
                sameGroupCards.any {
                    it.status != CardStatus.CANCELLED.name &&
                        (it.eventTime != null || it.reviewReason == REASON_AMBIGUOUS_TIME)
                }
            if (!hasTimeContext) {
                return ContextProposal.NoMatch
            }
        }

        val reachableHashes = reachableMsgs.map { it.message.dedupeHash }.filter { it.isNotEmpty() }.toSet()

        // Group A: in-flight NEEDS_REVIEW cards created in this context window (unedited, not user-confirmed)
        val inFlightReviewCards = sameGroupCards.filter { card ->
            isEligibleInFlightReviewCard(card, current.message.messageTime, reachableMsgs, existingLinks) &&
                (filterTokens.isEmpty() || topicsCompatible(filterTokens, OfflineCardExtractor.extractTopicTokensForCard(card.title)))
        }

        // Group B: active non-review or user-edited cards in the same group
        val currentLocalDate = Instant.ofEpochMilli(current.message.messageTime).atZone(zoneId).toLocalDate()
        val activeOtherCards = sameGroupCards.filter { card ->
            card.status != CardStatus.CANCELLED.name &&
                card !in inFlightReviewCards &&
                (card.status != CardStatus.NEEDS_REVIEW.name || card.editedFields.isNotBlank()) &&
                isPlausibleCardTarget(card, current.message.messageTime, currentLocalDate, reachableHashes, filterTokens)
        }

        // Filter candidates if a contrastive correction names the old value (e.g., "Not Academic, Admin building.")
        val explicitOldVenue = (cue as? CorrectionCue)?.rejectedVenue
        val explicitOldTime = (cue as? CorrectionCue)?.rejectedTimeRaw
        val explicitOldDate = (cue as? CorrectionCue)?.rejectedDateIso

        val matchingInFlight = filterByExplicitOldValue(inFlightReviewCards, explicitOldVenue, explicitOldTime, explicitOldDate)
        val matchingActiveOther = filterByExplicitOldValue(activeOtherCards, explicitOldVenue, explicitOldTime, explicitOldDate)

        // Check for uncarded fresh provisional events in reachableMsgs, deduplicating against existing cards
        // via link hashes/source hashes (or timestamp+topic heuristic when no link rows are provided).
        val uncardedProvEvents = reachableProvisionalEvents.filter { prov ->
            sameGroupCards.none { card -> isProvisionalRepresentedByCard(prov, card, existingLinks) }
        }
        val distinctUncardedProv = distinctProvisionalEvents(uncardedProvEvents).let { list ->
            filterProvisionalsByExplicitOldValue(
                provisionals = list,
                cardsAlreadyMatched = matchingInFlight.isNotEmpty() || matchingActiveOther.isNotEmpty(),
                oldVenue = explicitOldVenue,
                oldTime = explicitOldTime,
                oldDate = explicitOldDate
            )
        }

        // Check if current message is a follow-up with NO event context at all
        if (matchingInFlight.isEmpty() && matchingActiveOther.isEmpty() && reachableProvisionalEvents.isEmpty()) {
            return ContextProposal.NoMatch
        }

        // Build unified in-window candidate set across in-flight cards, recent active cards, and uncarded provisional events
        // before selecting a target so competing events (e.g., in-flight Class + uncarded Lab) never merge silently.
        val distinctRecentProv = distinctProvisionalEvents(reachableProvisionalEvents)
        val recentCardMatches = matchingActiveOther.filter { card ->
            card.sourceMessageHash in reachableHashes ||
                (current.message.messageTime - card.sourceTime in 0L..MAX_CONTEXT_WINDOW_MS) ||
                existingLinks.any { it.cardId == card.id && (it.sourceMessageHash in reachableHashes || it.rootMessageHash in reachableHashes) }
        }
        val nonRecentUpcomingMatches = matchingActiveOther.filter { it !in recentCardMatches }
        val inWindowCardCandidates = (matchingInFlight + recentCardMatches).distinctBy { it.id }
        val totalInWindowCandidates = inWindowCardCandidates.size + distinctUncardedProv.size

        if (totalInWindowCandidates >= 2) {
            val allCandidateCards = (inWindowCardCandidates + nonRecentUpcomingMatches).distinctBy { it.id }
            return buildAmbiguousTargetProposal(
                current = current,
                cue = cue,
                analyzedPrior = reachableMsgs,
                candidateCards = allCandidateCards,
                provisionalEvents = distinctUncardedProv.ifEmpty { distinctRecentProv }
            )
        }

        if (totalInWindowCandidates == 0 && nonRecentUpcomingMatches.size >= 2) {
            return buildAmbiguousTargetProposal(
                current = current,
                cue = cue,
                analyzedPrior = reachableMsgs,
                candidateCards = nonRecentUpcomingMatches,
                provisionalEvents = distinctRecentProv
            )
        }

        // Single in-flight NEEDS_REVIEW target (with no competing uncarded provisional event or recent card) -> UpdateReviewSuggestion
        val inFlightTarget = matchingInFlight.singleOrNull()
        if (inFlightTarget != null) {
            val conflictingOlder = nonRecentUpcomingMatches.filter { older ->
                val olderTopics = OfflineCardExtractor.extractTopicTokensForCard(older.title)
                val targetTopics = OfflineCardExtractor.extractTopicTokensForCard(inFlightTarget.title)
                val specOlder = specificTokens(olderTopics)
                val specTarget = specificTokens(targetTopics)
                specOlder.isNotEmpty() && specOlder.intersect(specTarget).isNotEmpty()
            }
            if (conflictingOlder.isNotEmpty()) {
                return buildAmbiguousTargetProposal(
                    current = current,
                    cue = cue,
                    analyzedPrior = reachableMsgs,
                    candidateCards = (listOf(inFlightTarget) + conflictingOlder).distinctBy { it.id },
                    provisionalEvents = distinctRecentProv
                )
            }
            return buildUpdateReviewProposal(
                target = inFlightTarget,
                current = current,
                cue = cue,
                analyzedPrior = reachableMsgs,
                existingLinks = existingLinks
            )
        }

        // Otherwise, we either have 1 active non-review/edited card OR 1 provisional event -> CreateReviewCard (never mutate confirmed/edited cards!)
        val singleActiveCard = when {
            distinctUncardedProv.size == 1 && recentCardMatches.isEmpty() && nonRecentUpcomingMatches.isNotEmpty() -> {
                // Fresh uncarded provisional event (e.g. "There is a class." 30s ago) shouldn't collide with an older unrelated card
                // unless topics clearly match.
                val prov = distinctUncardedProv.single()
                nonRecentUpcomingMatches.singleOrNull { card ->
                    val cardTopics = OfflineCardExtractor.extractTopicTokensForCard(card.title)
                    val specificProv = specificTokens(prov.topicTokens)
                    val specificCard = specificTokens(cardTopics)
                    specificProv.isNotEmpty() && specificProv.intersect(specificCard).isNotEmpty()
                }
            }
            else -> matchingActiveOther.singleOrNull()
        }

        val rootProv = distinctUncardedProv.lastOrNull() ?: reachableProvisionalEvents.lastOrNull()
        if (singleActiveCard == null && rootProv == null) {
            return ContextProposal.NoMatch
        }

        return buildCreateReviewProposal(
            current = current,
            cue = cue,
            analyzedPrior = reachableMsgs,
            singleActiveCard = singleActiveCard,
            rootProv = rootProv
        )
    }

    private fun handleConfirmation(
        current: AnalyzedMessage,
        cue: ConfirmationCue,
        analyzedPrior: List<AnalyzedMessage>,
        sameGroupCards: List<ScheduleCardEntity>,
        feedbackHints: List<LocalContextFeedbackHint>,
        existingLinks: List<ExistingContextLink>
    ): ContextProposal {
        val gate = feedbackGate(cue.cueToken, ContextRelationshipType.CONFIRMATION, feedbackHints)
        if (gate == FeedbackGate.SUPPRESS_WEAK) {
            return ContextProposal.NoMatch
        }
        val maxIntervening = if (gate == FeedbackGate.REQUIRE_STRICT) 0 else MIN_CONTEXT_CONFIDENCE_GAP_INTERVENING - 1
        val reachableMsgs = findReachablePriorMessages(analyzedPrior, maxIntervening)

        val priorQuestionProposal = reachableMsgs.lastOrNull { msg ->
            msg.followUpCue != null && msg.followUpCue.isQuestion &&
                (msg.followUpCue is LocationCue || msg.followUpCue is TimeDateCue)
        }
        val inFlightReview = sameGroupCards.filter {
            isEligibleInFlightReviewCard(it, current.message.messageTime, reachableMsgs, existingLinks)
        }
        val recentUnconfirmed = sameGroupCards.filter {
            it.status == CardStatus.UNCONFIRMED.name &&
                it.sourceMessageHash in reachableMsgs.map { m -> m.message.dedupeHash }
        }

        // Ignore bare "yes"/"haan" when no open question or unconfirmed/review card exists in context
        // (prevents false positives on acknowledgements in normal confirmed threads).
        if (priorQuestionProposal == null && inFlightReview.isEmpty() && recentUnconfirmed.isEmpty()) {
            return ContextProposal.NoMatch
        }

        val uncardedProv = distinctProvisionalEvents(
            reachableMsgs.mapNotNull { it.provisionalEvent }.filter { prov ->
                sameGroupCards.none { card -> isProvisionalRepresentedByCard(prov, card, existingLinks) }
            }
        )
        val candidateCards = (inFlightReview + recentUnconfirmed).distinctBy { it.id }
        if (candidateCards.size + uncardedProv.size >= 2 && candidateCards.isNotEmpty()) {
            val ids = candidateCards.map { it.id }
            val excerpt = formatContextExcerpt(listOf(current.cleaned))
            val rootHash = uncardedProv.lastOrNull()?.message?.dedupeHash
                ?: reachableMsgs.lastOrNull()?.message?.dedupeHash
                ?: current.message.dedupeHash
            return ContextProposal.CreateReviewCard(
                extracted = ExtractedCardCandidate(
                    actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                    type = CardType.SCHEDULE,
                    title = "Confirm which update",
                    eventDateIso = null,
                    eventTime24h = null,
                    ambiguousTimeRaw = null,
                    venue = null,
                    status = CardStatus.NEEDS_REVIEW,
                    confidence = CardConfidence.LOW,
                    reviewReason = REASON_AMBIGUOUS_CONTEXT_TARGET,
                    previousDateHint = null,
                    previousTimeHint = null,
                    previousVenueHint = null,
                    topicTokens = setOf("class")
                ),
                sourceText = excerpt,
                targetCandidateIds = ids,
                linkRecords = listOf(
                    ContextLinkProposal(
                        groupId = current.message.groupId,
                        sourceMessageHash = current.message.dedupeHash,
                        rootMessageHash = rootHash,
                        cardId = null,
                        relationshipType = ContextRelationshipType.AMBIGUOUS_TARGET,
                        confidence = CardConfidence.LOW,
                        proposedValue = current.cleaned,
                        evidenceSummary = excerpt,
                        cueToken = cue.cueToken
                    )
                )
            )
        }

        if (priorQuestionProposal != null) {
            val qCue = priorQuestionProposal.followUpCue
            val rootProv = reachableMsgs.lastOrNull { it.provisionalEvent != null }?.provisionalEvent
            val targetCard = candidateCards.singleOrNull()
                ?: sameGroupCards.firstOrNull {
                    it.status != CardStatus.CANCELLED.name &&
                        it.sourceMessageHash == rootProv?.message?.dedupeHash
                }
            val proposedVenue = (qCue as? LocationCue)?.venue
            val proposedTime24h = (qCue as? TimeDateCue)?.time24h
            val proposedAmbigTime = (qCue as? TimeDateCue)?.ambiguousTimeRaw
            val proposedDate = (qCue as? TimeDateCue)?.dateIso
            val excerpt = formatContextExcerpt(
                listOfNotNull(
                    rootProv?.message?.text?.trim() ?: targetCard?.sourceExcerpt,
                    priorQuestionProposal.cleaned,
                    current.cleaned
                )
            )
            val title = targetCard?.title ?: rootProv?.title ?: "Class"
            val rootHash = rootProv?.message?.dedupeHash ?: priorQuestionProposal.message.dedupeHash
            return ContextProposal.CreateReviewCard(
                extracted = ExtractedCardCandidate(
                    actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                    type = targetCard?.let { runCatching { CardType.valueOf(it.type) }.getOrNull() }
                        ?: rootProv?.type ?: CardType.SCHEDULE,
                    title = title,
                    eventDateIso = proposedDate ?: targetCard?.eventDate ?: rootProv?.eventDateIso,
                    eventTime24h = proposedTime24h ?: if (proposedAmbigTime != null) null else (targetCard?.eventTime ?: rootProv?.eventTime24h),
                    ambiguousTimeRaw = proposedAmbigTime,
                    venue = proposedVenue ?: targetCard?.venue ?: rootProv?.inlineVenue,
                    status = CardStatus.NEEDS_REVIEW,
                    confidence = CardConfidence.LOW,
                    reviewReason = if (proposedAmbigTime != null && proposedTime24h == null) {
                        REASON_AMBIGUOUS_TIME
                    } else {
                        REASON_MULTI_PERSON_CONTEXT
                    },
                    previousDateHint = null,
                    previousTimeHint = null,
                    previousVenueHint = null,
                    topicTokens = rootProv?.topicTokens ?: OfflineCardExtractor.extractTopicTokensForCard(title)
                ),
                sourceText = excerpt,
                targetCandidateIds = listOfNotNull(targetCard?.id),
                linkRecords = listOf(
                    ContextLinkProposal(
                        groupId = current.message.groupId,
                        sourceMessageHash = current.message.dedupeHash,
                        rootMessageHash = rootHash,
                        cardId = null,
                        relationshipType = ContextRelationshipType.CONFIRMATION,
                        confidence = CardConfidence.LOW,
                        proposedValue = proposedVenue ?: proposedTime24h ?: proposedAmbigTime ?: proposedDate ?: current.cleaned,
                        evidenceSummary = excerpt,
                        cueToken = cue.cueToken
                    )
                )
            )
        }

        // Single in-flight NEEDS_REVIEW card + bare confirmation ("yes"/"confirmed") -> keeps NEEDS_REVIEW, records evidence without silent auto-confirm
        val singleReview = inFlightReview.singleOrNull()
        if (singleReview != null) {
            val excerpt = buildUpdatedExcerpt(singleReview, reachableMsgs, current.cleaned)
            val updated = singleReview.copy(
                sourceSender = current.message.sender,
                sourceTime = current.message.messageTime,
                sourceExcerpt = excerpt,
                sourceMessageHash = current.message.dedupeHash,
                updatedAt = maxOf(singleReview.updatedAt, current.message.messageTime)
            )
            return ContextProposal.UpdateReviewSuggestion(
                targetCardId = singleReview.id,
                updatedCard = updated,
                newHistory = emptyList(),
                linkRecord = ContextLinkProposal(
                    groupId = current.message.groupId,
                    sourceMessageHash = current.message.dedupeHash,
                    rootMessageHash = resolveRootMessageHash(singleReview, reachableMsgs, current.message.dedupeHash),
                    cardId = singleReview.id,
                    relationshipType = ContextRelationshipType.CONFIRMATION,
                    confidence = CardConfidence.LOW,
                    proposedValue = singleReview.venue ?: singleReview.eventTime ?: singleReview.eventDate ?: current.cleaned,
                    evidenceSummary = CardExcerptFormatter.format(current.cleaned),
                    cueToken = cue.cueToken
                )
            )
        }

        // Single UNCONFIRMED card within window + confirmation -> ask for review without silently promoting to CONFIRMED
        val singleUnconfirmed = recentUnconfirmed.singleOrNull() ?: return ContextProposal.NoMatch
        val excerpt = formatContextExcerpt(listOf(singleUnconfirmed.sourceExcerpt, current.cleaned))
        return ContextProposal.CreateReviewCard(
            extracted = ExtractedCardCandidate(
                actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                type = runCatching { CardType.valueOf(singleUnconfirmed.type) }.getOrElse { CardType.SCHEDULE },
                title = singleUnconfirmed.title,
                eventDateIso = singleUnconfirmed.eventDate,
                eventTime24h = singleUnconfirmed.eventTime,
                ambiguousTimeRaw = null,
                venue = singleUnconfirmed.venue,
                status = CardStatus.NEEDS_REVIEW,
                confidence = CardConfidence.LOW,
                reviewReason = REASON_MULTI_PERSON_CONTEXT,
                previousDateHint = null,
                previousTimeHint = null,
                previousVenueHint = null,
                topicTokens = OfflineCardExtractor.extractTopicTokensForCard(singleUnconfirmed.title)
            ),
            sourceText = excerpt,
            targetCandidateIds = listOf(singleUnconfirmed.id),
            linkRecords = listOf(
                ContextLinkProposal(
                    groupId = current.message.groupId,
                    sourceMessageHash = current.message.dedupeHash,
                    rootMessageHash = singleUnconfirmed.sourceMessageHash.ifEmpty { current.message.dedupeHash },
                    cardId = null,
                    relationshipType = ContextRelationshipType.CONFIRMATION,
                    confidence = CardConfidence.LOW,
                    proposedValue = current.cleaned,
                    evidenceSummary = excerpt,
                    cueToken = cue.cueToken
                )
            )
        )
    }

    private fun handleUncertainty(
        current: AnalyzedMessage,
        cue: UncertaintyCue,
        analyzedPrior: List<AnalyzedMessage>,
        sameGroupCards: List<ScheduleCardEntity>,
        feedbackHints: List<LocalContextFeedbackHint>,
        existingLinks: List<ExistingContextLink>
    ): ContextProposal {
        val gate = feedbackGate(cue.cueToken, ContextRelationshipType.CORRECTION, feedbackHints)
        if (gate == FeedbackGate.SUPPRESS_WEAK) {
            return ContextProposal.NoMatch
        }
        val reachableMsgs = findReachablePriorMessages(
            analyzedPrior = analyzedPrior,
            maxIntervening = if (gate == FeedbackGate.REQUIRE_STRICT) 0 else MIN_CONTEXT_CONFIDENCE_GAP_INTERVENING - 1
        )
        val singleReview = sameGroupCards.firstOrNull {
            isEligibleInFlightReviewCard(it, current.message.messageTime, reachableMsgs, existingLinks)
        }
        if (singleReview != null) {
            val excerpt = buildUpdatedExcerpt(singleReview, reachableMsgs, current.cleaned)
            val updated = singleReview.copy(
                reviewReason = REASON_CONTEXT_CORRECTION,
                sourceSender = current.message.sender,
                sourceTime = current.message.messageTime,
                sourceExcerpt = excerpt,
                sourceMessageHash = current.message.dedupeHash,
                updatedAt = maxOf(singleReview.updatedAt, current.message.messageTime)
            )
            return ContextProposal.UpdateReviewSuggestion(
                targetCardId = singleReview.id,
                updatedCard = updated,
                newHistory = emptyList(),
                linkRecord = ContextLinkProposal(
                    groupId = current.message.groupId,
                    sourceMessageHash = current.message.dedupeHash,
                    rootMessageHash = resolveRootMessageHash(singleReview, reachableMsgs, current.message.dedupeHash),
                    cardId = singleReview.id,
                    relationshipType = ContextRelationshipType.CORRECTION,
                    confidence = CardConfidence.LOW,
                    rejectedValue = null,
                    proposedValue = current.cleaned,
                    evidenceSummary = CardExcerptFormatter.format(current.cleaned),
                    cueToken = cue.cueToken
                )
            )
        }

        val recentActiveCard = sameGroupCards.firstOrNull {
            it.status != CardStatus.CANCELLED.name &&
                it.sourceMessageHash in reachableMsgs.map { m -> m.message.dedupeHash }
        } ?: return ContextProposal.NoMatch

        val excerpt = formatContextExcerpt(listOf(recentActiveCard.sourceExcerpt, current.cleaned))
        return ContextProposal.CreateReviewCard(
            extracted = ExtractedCardCandidate(
                actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                type = runCatching { CardType.valueOf(recentActiveCard.type) }.getOrElse { CardType.SCHEDULE },
                title = recentActiveCard.title,
                eventDateIso = recentActiveCard.eventDate,
                eventTime24h = recentActiveCard.eventTime,
                ambiguousTimeRaw = null,
                venue = recentActiveCard.venue,
                status = CardStatus.NEEDS_REVIEW,
                confidence = CardConfidence.LOW,
                reviewReason = "SPECULATIVE_UPDATE",
                previousDateHint = null,
                previousTimeHint = null,
                previousVenueHint = null,
                topicTokens = OfflineCardExtractor.extractTopicTokensForCard(recentActiveCard.title)
            ),
            sourceText = excerpt,
            targetCandidateIds = listOf(recentActiveCard.id),
            linkRecords = listOf(
                ContextLinkProposal(
                    groupId = current.message.groupId,
                    sourceMessageHash = current.message.dedupeHash,
                    rootMessageHash = recentActiveCard.sourceMessageHash.ifEmpty { current.message.dedupeHash },
                    cardId = null,
                    relationshipType = ContextRelationshipType.CORRECTION,
                    confidence = CardConfidence.LOW,
                    proposedValue = current.cleaned,
                    evidenceSummary = excerpt,
                    cueToken = cue.cueToken
                )
            )
        )
    }

    private fun buildAmbiguousTargetProposal(
        current: AnalyzedMessage,
        cue: FollowUpCue,
        analyzedPrior: List<AnalyzedMessage>,
        candidateCards: List<ScheduleCardEntity>,
        provisionalEvents: List<ProvisionalEvent>
    ): ContextProposal.CreateReviewCard {
        val (venue, time24h, ambigTime, dateIso) = extractCueValues(cue)
        val candidateIds = candidateCards.take(4).map { it.id }
        val segments = mutableListOf<String>()
        if (provisionalEvents.size >= 2) {
            segments.add(provisionalEvents[provisionalEvents.size - 2].message.text.trim())
            segments.add(provisionalEvents[provisionalEvents.size - 1].message.text.trim())
        } else if (candidateCards.size >= 2) {
            segments.add("${candidateCards[0].title} vs ${candidateCards[1].title}")
        } else if (candidateCards.size == 1 && provisionalEvents.isNotEmpty()) {
            val c = candidateCards[0]
            val cardLabel = c.venue?.takeIf { it.isNotBlank() }?.let { "${c.title} ($it)" } ?: c.title
            segments.add(cardLabel)
            segments.add(provisionalEvents.last().message.text.trim())
        }
        segments.add(current.cleaned)
        val excerpt = formatContextExcerpt(segments)
        val title = when {
            venue != null -> "Schedule update ($venue)"
            time24h != null -> "Schedule update ($time24h)"
            ambigTime != null -> "Schedule update ($ambigTime)"
            else -> "Schedule update"
        }
        val rootHash = provisionalEvents.lastOrNull()?.message?.dedupeHash
            ?: candidateCards.firstOrNull()?.sourceMessageHash
            ?: analyzedPrior.lastOrNull()?.message?.dedupeHash
            ?: current.message.dedupeHash
        val proposedSummary = venue ?: time24h ?: ambigTime ?: dateIso ?: current.cleaned

        return ContextProposal.CreateReviewCard(
            extracted = ExtractedCardCandidate(
                actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                type = CardType.SCHEDULE,
                title = title,
                eventDateIso = dateIso,
                eventTime24h = time24h,
                ambiguousTimeRaw = ambigTime,
                venue = venue,
                status = CardStatus.NEEDS_REVIEW,
                confidence = CardConfidence.LOW,
                reviewReason = REASON_AMBIGUOUS_CONTEXT_TARGET,
                previousDateHint = null,
                previousTimeHint = null,
                previousVenueHint = null,
                topicTokens = setOf("class")
            ),
            sourceText = excerpt,
            targetCandidateIds = candidateIds,
            linkRecords = listOf(
                ContextLinkProposal(
                    groupId = current.message.groupId,
                    sourceMessageHash = current.message.dedupeHash,
                    rootMessageHash = rootHash,
                    cardId = null,
                    relationshipType = ContextRelationshipType.AMBIGUOUS_TARGET,
                    confidence = CardConfidence.LOW,
                    proposedValue = proposedSummary,
                    evidenceSummary = excerpt,
                    cueToken = cue.cueToken
                )
            )
        )
    }

    private fun buildUpdateReviewProposal(
        target: ScheduleCardEntity,
        current: AnalyzedMessage,
        cue: FollowUpCue,
        analyzedPrior: List<AnalyzedMessage>,
        existingLinks: List<ExistingContextLink>
    ): ContextProposal {
        val (venue, time24h, ambigTime, dateIso) = extractCueValues(cue)
        val isCorrection = cue is CorrectionCue
        val actionGroup = current.message.dedupeHash.ifEmpty { UUID.randomUUID().toString() }
        val excerpt = buildUpdatedExcerpt(target, analyzedPrior, current.cleaned)
        val history = mutableListOf<CardHistoryEntity>()

        var nextVenue = target.venue
        var nextTime = target.eventTime
        var nextDate = target.eventDate
        var nextReason = target.reviewReason ?: REASON_MULTI_PERSON_CONTEXT

        var rejectedVal: String? = null
        var proposedVal: String? = null

        if (venue != null && !venue.equals(target.venue, ignoreCase = true)) {
            rejectedVal = (cue as? CorrectionCue)?.rejectedVenue ?: target.venue
            proposedVal = venue
            history.add(
                historyEntry(
                    field = CardField.VENUE,
                    oldValue = target.venue,
                    newValue = venue,
                    sender = current.message.sender,
                    sentAtMillis = current.message.messageTime,
                    excerpt = excerpt,
                    actionGroupId = actionGroup
                ).copy(cardId = target.id)
            )
            nextVenue = venue
            if (isCorrection) nextReason = REASON_CONTEXT_CORRECTION
        }

        if (time24h != null && time24h != target.eventTime) {
            rejectedVal = rejectedVal ?: (cue as? CorrectionCue)?.rejectedTimeRaw ?: target.eventTime
            proposedVal = proposedVal ?: time24h
            history.add(
                historyEntry(
                    field = CardField.TIME,
                    oldValue = target.eventTime,
                    newValue = time24h,
                    sender = current.message.sender,
                    sentAtMillis = current.message.messageTime,
                    excerpt = excerpt,
                    actionGroupId = actionGroup
                ).copy(cardId = target.id)
            )
            nextTime = time24h
            if (isCorrection) nextReason = REASON_CONTEXT_CORRECTION
        } else if (ambigTime != null) {
            val priorTimeQuestion = findPriorTimeQuestion(analyzedPrior)
            val oldTimeLabel = (cue as? CorrectionCue)?.rejectedTimeRaw ?: priorTimeQuestion ?: target.eventTime
            val newTimeLabel = "$ambigTime (AM/PM?)"
            if (oldTimeLabel != newTimeLabel) {
                rejectedVal = rejectedVal ?: oldTimeLabel
                proposedVal = proposedVal ?: ambigTime
                history.add(
                    historyEntry(
                        field = CardField.TIME,
                        oldValue = oldTimeLabel,
                        newValue = newTimeLabel,
                        sender = current.message.sender,
                        sentAtMillis = current.message.messageTime,
                        excerpt = excerpt,
                        actionGroupId = actionGroup
                    ).copy(cardId = target.id)
                )
            }
            nextTime = null
            nextReason = if (isCorrection) REASON_CONTEXT_CORRECTION else REASON_AMBIGUOUS_TIME
        }

        if (dateIso != null && dateIso != target.eventDate) {
            rejectedVal = rejectedVal ?: (cue as? CorrectionCue)?.rejectedDateIso ?: target.eventDate
            proposedVal = proposedVal ?: dateIso
            history.add(
                historyEntry(
                    field = CardField.DATE,
                    oldValue = target.eventDate,
                    newValue = dateIso,
                    sender = current.message.sender,
                    sentAtMillis = current.message.messageTime,
                    excerpt = excerpt,
                    actionGroupId = actionGroup
                ).copy(cardId = target.id)
            )
            nextDate = dateIso
            if (isCorrection) nextReason = REASON_CONTEXT_CORRECTION
        }

        if (history.isEmpty()) {
            return ContextProposal.NoMatch
        }

        val updatedCard = target.copy(
            eventDate = nextDate,
            eventTime = nextTime,
            venue = nextVenue,
            status = CardStatus.NEEDS_REVIEW.name,
            confidence = CardConfidence.LOW.name,
            reviewReason = nextReason,
            sourceSender = current.message.sender,
            sourceTime = current.message.messageTime,
            sourceExcerpt = excerpt,
            sourceMessageHash = current.message.dedupeHash,
            updatedAt = maxOf(target.updatedAt, current.message.messageTime)
        )

        val relType = when (cue) {
            is CorrectionCue -> ContextRelationshipType.CORRECTION
            is LocationCue -> ContextRelationshipType.LOCATION_REPLY
            is TimeDateCue -> ContextRelationshipType.TIME_DATE_REPLY
            else -> ContextRelationshipType.CORRECTION
        }
        val rootHash = resolveRootMessageHash(target, analyzedPrior, current.message.dedupeHash, existingLinks)
        return ContextProposal.UpdateReviewSuggestion(
            targetCardId = target.id,
            updatedCard = updatedCard,
            newHistory = history,
            linkRecord = ContextLinkProposal(
                groupId = current.message.groupId,
                sourceMessageHash = current.message.dedupeHash,
                rootMessageHash = rootHash,
                cardId = target.id,
                relationshipType = relType,
                confidence = CardConfidence.LOW,
                rejectedValue = rejectedVal,
                proposedValue = proposedVal,
                evidenceSummary = CardExcerptFormatter.format(current.cleaned),
                cueToken = cue.cueToken
            )
        )
    }

    private fun buildCreateReviewProposal(
        current: AnalyzedMessage,
        cue: FollowUpCue,
        analyzedPrior: List<AnalyzedMessage>,
        singleActiveCard: ScheduleCardEntity?,
        rootProv: ProvisionalEvent?
    ): ContextProposal.CreateReviewCard {
        val (venue, time24h, ambigTime, dateIso) = extractCueValues(cue)
        val corr = cue as? CorrectionCue

        val priorLocQuestion = findPriorLocationQuestion(analyzedPrior)
        val priorTimeQuestion = findPriorTimeQuestion(analyzedPrior)
        val priorFollowUpVenue = analyzedPrior.lastOrNull {
            it.followUpCue is LocationCue && !it.followUpCue.isQuestion
        }?.let { (it.followUpCue as LocationCue).venue }

        val prevVenue = corr?.rejectedVenue ?: priorLocQuestion ?: priorFollowUpVenue ?: singleActiveCard?.venue
            ?.takeIf { venue != null && !it.equals(venue, ignoreCase = true) }
        val nextTimeVal = time24h ?: ambigTime
        val prevTime = corr?.rejectedTimeRaw
            ?: singleActiveCard?.eventTime?.takeIf { nextTimeVal != null && it != nextTimeVal }
            ?: priorTimeQuestion
        val prevDate = corr?.rejectedDateIso ?: singleActiveCard?.eventDate
            ?.takeIf { dateIso != null && it != dateIso }

        val editedFields = singleActiveCard?.let { CardExcerptFormatter.parseEditedFields(it.editedFields) }.orEmpty()
        val hasUserEditConflict = singleActiveCard != null && (
            (venue != null && CardField.VENUE in editedFields && !venue.equals(singleActiveCard.venue, ignoreCase = true)) ||
                ((time24h != null || ambigTime != null) && CardField.TIME in editedFields) ||
                (dateIso != null && CardField.DATE in editedFields && dateIso != singleActiveCard.eventDate)
            )

        val rootMsg = rootProv?.message ?: analyzedPrior.firstOrNull { it.message.dedupeHash == singleActiveCard?.sourceMessageHash }?.message
        val isMultiPerson = isMultiPersonConversation(
            messages = listOfNotNull(rootMsg, analyzedPrior.lastOrNull()?.message, current.message),
            fallbackSender = singleActiveCard?.sourceSender
        )

        val reason = when {
            hasUserEditConflict -> REASON_USER_EDIT_CONFLICT
            ambigTime != null && time24h == null -> REASON_AMBIGUOUS_TIME
            cue is CorrectionCue -> REASON_CONTEXT_CORRECTION
            isMultiPerson -> REASON_MULTI_PERSON_CONTEXT
            cue is LocationCue -> REASON_FOLLOW_UP_LOCATION
            else -> REASON_MULTI_PERSON_CONTEXT
        }

        val relType = when (cue) {
            is CorrectionCue -> ContextRelationshipType.CORRECTION
            is LocationCue -> ContextRelationshipType.LOCATION_REPLY
            is TimeDateCue -> ContextRelationshipType.TIME_DATE_REPLY
            else -> ContextRelationshipType.CORRECTION
        }

        val title = singleActiveCard?.title ?: rootProv?.title ?: "Class"
        val type = singleActiveCard?.let { runCatching { CardType.valueOf(it.type) }.getOrNull() }
            ?: rootProv?.type ?: CardType.SCHEDULE

        val resolvedDate = dateIso ?: singleActiveCard?.eventDate ?: rootProv?.eventDateIso
        val resolvedTime = time24h ?: if (ambigTime != null) null else (singleActiveCard?.eventTime ?: rootProv?.eventTime24h)
        val resolvedVenue = venue ?: singleActiveCard?.venue ?: rootProv?.inlineVenue
        val topicTokens = rootProv?.topicTokens ?: OfflineCardExtractor.extractTopicTokensForCard(title)

        val segments = buildCreationExcerptSegments(
            singleActiveCard = singleActiveCard,
            rootMsg = rootMsg,
            analyzedPrior = analyzedPrior,
            currentText = current.cleaned
        )
        val excerpt = formatContextExcerpt(segments)
        val rootHash = rootMsg?.dedupeHash ?: singleActiveCard?.sourceMessageHash ?: current.message.dedupeHash

        val rejectedVal = when {
            venue != null -> prevVenue
            time24h != null || ambigTime != null -> prevTime
            dateIso != null -> prevDate
            else -> null
        }
        val proposedVal = venue ?: time24h ?: ambigTime ?: dateIso

        return ContextProposal.CreateReviewCard(
            extracted = ExtractedCardCandidate(
                actionIntent = ExtractedActionIntent.UNCLEAR_NEEDS_REVIEW,
                type = type,
                title = title,
                eventDateIso = resolvedDate,
                eventTime24h = resolvedTime,
                ambiguousTimeRaw = ambigTime,
                venue = resolvedVenue,
                status = CardStatus.NEEDS_REVIEW,
                confidence = CardConfidence.LOW,
                reviewReason = reason,
                previousDateHint = prevDate,
                previousTimeHint = prevTime,
                previousVenueHint = prevVenue,
                topicTokens = topicTokens
            ),
            sourceText = excerpt,
            targetCandidateIds = listOfNotNull(singleActiveCard?.id),
            linkRecords = listOf(
                ContextLinkProposal(
                    groupId = current.message.groupId,
                    sourceMessageHash = current.message.dedupeHash,
                    rootMessageHash = rootHash,
                    cardId = null,
                    relationshipType = relType,
                    confidence = CardConfidence.LOW,
                    rejectedValue = rejectedVal,
                    proposedValue = proposedVal,
                    evidenceSummary = excerpt,
                    cueToken = cue.cueToken
                )
            )
        )
    }

    private data class CueValues(
        val venue: String?,
        val time24h: String?,
        val ambiguousTime: String?,
        val dateIso: String?
    )

    private fun extractCueValues(cue: FollowUpCue): CueValues = when (cue) {
        is LocationCue -> CueValues(cue.venue, null, null, null)
        is TimeDateCue -> CueValues(cue.venue, cue.time24h, cue.ambiguousTimeRaw, cue.dateIso)
        is CorrectionCue -> CueValues(cue.proposedVenue, cue.proposedTime24h, cue.proposedAmbiguousTime, cue.proposedDateIso)
        else -> CueValues(null, null, null, null)
    }

    private fun isEligibleInFlightReviewCard(
        card: ScheduleCardEntity,
        currentMillis: Long,
        reachableMsgs: List<AnalyzedMessage>,
        existingLinks: List<ExistingContextLink>
    ): Boolean {
        if (card.status != CardStatus.NEEDS_REVIEW.name) return false
        if (card.mergedIntoCardId != null) return false
        if (card.editedFields.isNotBlank()) return false
        if (card.reviewReason !in IN_FLIGHT_CONTEXT_REASONS) return false
        val reachableHashes = reachableMsgs.map { it.message.dedupeHash }.filter { it.isNotEmpty() }.toSet()
        val linkedByHash = card.sourceMessageHash.isNotEmpty() && card.sourceMessageHash in reachableHashes
        val linkedByLinkTable = existingLinks.any {
            it.cardId == card.id &&
                it.processingState != STATE_REJECTED_BY_USER &&
                (it.sourceMessageHash in reachableHashes || it.rootMessageHash in reachableHashes)
        }
        val hasHashAndHistory = card.sourceMessageHash.isNotEmpty() && reachableMsgs.isNotEmpty()
        val withinWindow = currentMillis - card.sourceTime in 0L..MAX_CONTEXT_WINDOW_MS
        return linkedByHash || linkedByLinkTable || (!hasHashAndHistory && withinWindow)
    }

    private fun isPlausibleCardTarget(
        card: ScheduleCardEntity,
        currentMillis: Long,
        currentLocalDate: LocalDate,
        reachableHashes: Set<String>,
        filterTokens: Set<String>
    ): Boolean {
        if (filterTokens.isNotEmpty() && !topicsCompatible(filterTokens, OfflineCardExtractor.extractTopicTokensForCard(card.title))) {
            return false
        }
        if (card.sourceMessageHash.isNotEmpty() && card.sourceMessageHash in reachableHashes) {
            return true
        }
        val gap = currentMillis - card.sourceTime
        if (gap < 0L) return false
        val eventDate = card.eventDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (eventDate != null) {
            return !eventDate.isBefore(currentLocalDate)
        }
        return gap <= 24 * 3600_000L
    }

    private fun filterByExplicitOldValue(
        cards: List<ScheduleCardEntity>,
        oldVenue: String?,
        oldTime: String?,
        oldDate: String?
    ): List<ScheduleCardEntity> {
        if (cards.size <= 1) return cards
        val narrowed = cards.filter { card ->
            (oldVenue != null && card.venue != null && card.venue.equals(oldVenue, ignoreCase = true)) ||
                (oldTime != null && card.eventTime != null && card.eventTime == oldTime) ||
                (oldDate != null && card.eventDate != null && card.eventDate == oldDate)
        }
        return narrowed.ifEmpty { cards }
    }

    private fun filterProvisionalsByExplicitOldValue(
        provisionals: List<ProvisionalEvent>,
        cardsAlreadyMatched: Boolean,
        oldVenue: String?,
        oldTime: String?,
        oldDate: String?
    ): List<ProvisionalEvent> {
        if (provisionals.isEmpty()) return emptyList()
        if (oldVenue == null && oldTime == null && oldDate == null) return provisionals
        val narrowed = provisionals.filter { prov ->
            (oldVenue != null && prov.inlineVenue != null && prov.inlineVenue.equals(oldVenue, ignoreCase = true)) ||
                (oldTime != null && (prov.eventTime24h == oldTime || prov.ambiguousTimeRaw == oldTime)) ||
                (oldDate != null && prov.eventDateIso == oldDate)
        }
        return if (narrowed.isNotEmpty()) {
            narrowed
        } else if (cardsAlreadyMatched) {
            emptyList()
        } else {
            provisionals
        }
    }

    private fun isProvisionalRepresentedByCard(
        prov: ProvisionalEvent,
        card: ScheduleCardEntity,
        existingLinks: List<ExistingContextLink>
    ): Boolean {
        val hash = prov.message.dedupeHash
        val cardLinks = existingLinks.filter { it.cardId == card.id }
        if (hash.isNotEmpty()) {
            if (card.sourceMessageHash == hash) return true
            if (cardLinks.any { it.rootMessageHash == hash || it.sourceMessageHash == hash }) return true
        }
        if (cardLinks.isNotEmpty()) {
            return false
        }
        // Fallback when ContextLinkEntity rows are not supplied (e.g., pure unit tests)
        if (card.reviewReason !in IN_FLIGHT_CONTEXT_REASONS && card.sourceMessageHash != hash) {
            return false
        }
        if (prov.message.messageTime > card.sourceTime) return false
        val cardTopics = OfflineCardExtractor.extractTopicTokensForCard(card.title)
        return topicsCompatible(cardTopics, prov.topicTokens) &&
            specificTokens(cardTopics) == specificTokens(prov.topicTokens)
    }

    private fun hasSameEventKindOrSpecificTopic(a: Set<String>, b: Set<String>): Boolean {
        val specA = specificTokens(a)
        val specB = specificTokens(b)
        if (specA.isNotEmpty() && specB.isNotEmpty()) {
            return specA.intersect(specB).isNotEmpty()
        }
        if (specA.isNotEmpty() || specB.isNotEmpty()) {
            return false
        }
        val genA = a.filter { it in GENERIC_EVENT_WORDS }.toSet()
        val genB = b.filter { it in GENERIC_EVENT_WORDS }.toSet()
        return genA.intersect(genB).isNotEmpty()
    }

    private fun findMatchingActiveCards(
        topicTokens: Set<String>,
        dateIso: String?,
        cards: List<ScheduleCardEntity>,
        currentMillis: Long
    ): List<ScheduleCardEntity> {
        return cards.filter { card ->
            val cardTopics = OfflineCardExtractor.extractTopicTokensForCard(card.title)
            val topicMatch = topicsCompatible(topicTokens, cardTopics)
            val dateMatch = dateIso == null || card.eventDate == null || card.eventDate == dateIso
            val recentOrFuture = currentMillis - card.sourceTime in 0L..24 * 3600_000L || card.eventDate != null
            topicMatch && dateMatch && recentOrFuture
        }
    }

    private fun filterAndOrderPriorMessages(
        currentMessage: MessageEntity,
        recentGroupMessages: List<MessageEntity>
    ): List<MessageEntity> {
        val currentNormSender = MessageHasher.normalizeSender(currentMessage.sender)
        val currentFingerprint = MessageHasher.normalizeForFingerprint(currentMessage.text)

        val candidates = recentGroupMessages.filter { msg ->
            if (msg === currentMessage) return@filter false
            if (msg.groupId != currentMessage.groupId) return@filter false
            if (currentMessage.id > 0L && msg.id == currentMessage.id) return@filter false
            if (currentMessage.dedupeHash.isNotEmpty() && msg.dedupeHash == currentMessage.dedupeHash) return@filter false
            if (msg.messageTime <= 0L) return@filter false
            val gap = currentMessage.messageTime - msg.messageTime
            if (gap !in 0L..MAX_CONTEXT_WINDOW_MS) return@filter false
            if (gap == 0L && currentMessage.id > 0L && msg.id > 0L && msg.id >= currentMessage.id) {
                return@filter false
            }
            // Ignore duplicate copy of the exact current message
            if (gap == 0L &&
                MessageHasher.normalizeSender(msg.sender) == currentNormSender &&
                MessageHasher.normalizeForFingerprint(msg.text) == currentFingerprint
            ) {
                return@filter false
            }
            true
        }

        val sorted = candidates.sortedWith(
            compareBy<MessageEntity> { it.messageTime }.thenBy { it.id }
        )

        // Deduplicate repeated notification copies in context window
        val seenKeys = mutableSetOf<String>()
        val deduped = mutableListOf<MessageEntity>()
        for (msg in sorted) {
            val key = "${MessageHasher.normalizeSender(msg.sender)}|${MessageHasher.normalizeForFingerprint(msg.text)}|${msg.messageTime / 1000L}"
            if (seenKeys.add(key)) {
                deduped.add(msg)
            }
        }
        return deduped.takeLast(MAX_CONTEXT_MESSAGES)
    }

    private fun findReachablePriorMessages(
        analyzedPrior: List<AnalyzedMessage>,
        maxIntervening: Int
    ): List<AnalyzedMessage> {
        val result = mutableListOf<AnalyzedMessage>()
        var unrelated = 0
        for (msg in analyzedPrior.asReversed()) {
            val isContextRelevant = msg.provisionalEvent != null || msg.followUpCue != null || msg.isCancellation
            if (!isContextRelevant) {
                unrelated++
                if (unrelated > maxIntervening) break
            } else {
                result.add(msg)
            }
        }
        return result.asReversed()
    }

    private fun distinctProvisionalEvents(events: List<ProvisionalEvent>): List<ProvisionalEvent> {
        val distinct = mutableListOf<ProvisionalEvent>()
        for (ev in events) {
            val sameAsExisting = distinct.any { existing ->
                topicsCompatible(existing.topicTokens, ev.topicTokens) &&
                    (existing.eventDateIso == null || ev.eventDateIso == null || existing.eventDateIso == ev.eventDateIso) &&
                    specificTokens(existing.topicTokens) == specificTokens(ev.topicTokens)
            }
            if (!sameAsExisting) {
                distinct.add(ev)
            }
        }
        return distinct
    }

    private fun analyzeMessage(
        message: MessageEntity,
        subject: String,
        zoneId: ZoneId
    ): AnalyzedMessage {
        val cleaned = normalizeText(message.text)
        val lower = cleaned.lowercase(Locale.US)
        val baseDate = Instant.ofEpochMilli(message.messageTime).atZone(zoneId).toLocalDate()
        val isPastRecap = PAST_TENSE_RETROSPECTION_REGEX.containsMatchIn(lower) &&
            !Regex("""(?i)\b(?:shifted|moved|rescheduled|cancelled|canceled)\b""").containsMatchIn(lower)
        val isJokeOrChatter = isJokeOrBanter(cleaned, lower) ||
            PERSONAL_OR_CHATTER_REGEX.containsMatchIn(lower) ||
            isPastRecap
        val isQuestion = isQuestionText(cleaned)
        val isNegatedCancel = NEGATED_CANCEL_REGEX.containsMatchIn(cleaned)
        val isCancellation = CANCEL_WORD_REGEX.containsMatchIn(cleaned) && !isNegatedCancel && !isQuestion && !isJokeOrChatter

        if (isJokeOrChatter) {
            return AnalyzedMessage(message, cleaned, isQuestion, true, false, null, null, null)
        }

        val standalone = OfflineCardExtractor.extract(cleaned, subject, message.messageTime, zoneId)

        // Check contradiction / negated event / negated cancel first (before positive event rules)
        val contradiction = parseContradiction(cleaned, lower, baseDate, isQuestion, isNegatedCancel)
        if (contradiction != null) {
            return AnalyzedMessage(message, cleaned, isQuestion, false, isCancellation, null, contradiction, standalone)
        }

        val provisional = if (!isQuestion) {
            parseProvisionalEvent(message, cleaned, lower, subject, baseDate, standalone)
        } else {
            null
        }

        val followUp = when {
            standalone != null -> null
            isQuestion -> parseQuestionCue(cleaned, lower, baseDate)
            else -> parseFollowUpCue(cleaned, lower, baseDate)
        }

        return AnalyzedMessage(
            message = message,
            cleaned = cleaned,
            isQuestion = isQuestion,
            isJokeOrChatter = false,
            isCancellation = isCancellation,
            provisionalEvent = provisional,
            followUpCue = followUp,
            standaloneCandidate = standalone
        )
    }

    private fun parseProvisionalEvent(
        message: MessageEntity,
        cleaned: String,
        lower: String,
        subject: String,
        baseDate: LocalDate,
        standalone: ExtractedCardCandidate?
    ): ProvisionalEvent? {
        if (standalone != null) {
            if (standalone.actionIntent == ExtractedActionIntent.CANCEL) return null
            return ProvisionalEvent(
                message = message,
                title = standalone.title,
                type = standalone.type,
                topicTokens = standalone.topicTokens,
                eventDateIso = standalone.eventDateIso,
                eventTime24h = standalone.eventTime24h,
                ambiguousTimeRaw = standalone.ambiguousTimeRaw,
                inlineVenue = standalone.venue
            )
        }
        if (NEGATED_EVENT_REGEX.containsMatchIn(cleaned) ||
            NEGATED_CANCEL_REGEX.containsMatchIn(cleaned) ||
            SPECULATIVE_PROVISIONAL_REGEX.containsMatchIn(cleaned)
        ) {
            return null
        }
        // Do not turn contrastive corrections like "No, in Admin." or "Not Academic, Admin" into provisional events
        if (SIMPLE_CORRECTION_PREFIX.containsMatchIn(cleaned) ||
            CONTRASTIVE_NOT_X_Y.containsMatchIn(cleaned) ||
            CONTRASTIVE_Y_NOT_X.containsMatchIn(cleaned)
        ) {
            return null
        }
        val cleanedWithoutVenues = stripVenuesForEventCheck(cleaned)
        val eventMatch = EVENT_NOUN_REGEX.find(cleanedWithoutVenues) ?: return null
        val inlineVenue = extractVenue(cleaned)
        val dateIso = if (DISJUNCTIVE_DATE_REGEX.containsMatchIn(cleaned)) null else extractDateIso(cleaned, baseDate)
        val (time24h, ambigTime) = extractTime(cleaned)
        val topicTokens = OfflineCardExtractor.extractTopicTokensForCard(cleaned).ifEmpty {
            setOf(eventMatch.value.lowercase(Locale.US))
        }
        val title = buildProvisionalTitle(cleaned, lower, subject, inlineVenue, eventMatch.value)
        val type = if (Regex("""(?i)\b(?:deadline|submission|assignment|project|proposal|roster)\b""").containsMatchIn(cleaned) &&
            !Regex("""(?i)\b(?:class|lecture|lab|tutorial|quiz|exam|viva|seminar|workshop|session|talk)\b""").containsMatchIn(cleaned)
        ) {
            CardType.DEADLINE
        } else {
            CardType.SCHEDULE
        }
        return ProvisionalEvent(
            message = message,
            title = title,
            type = type,
            topicTokens = topicTokens,
            eventDateIso = dateIso,
            eventTime24h = time24h,
            ambiguousTimeRaw = ambigTime,
            inlineVenue = inlineVenue
        )
    }

    private fun parseQuestionCue(cleaned: String, lower: String, baseDate: LocalDate): FollowUpCue? {
        val venue = extractVenue(cleaned)
        if (venue != null) {
            return LocationCue(
                venue = venue,
                cueToken = normalizeCueToken(cleaned),
                isQuestion = true,
                isExplicitFrame = true
            )
        }
        val (time24h, ambigTime) = extractTime(cleaned, allowStandaloneBareHour = false)
        val dateIso = if (DISJUNCTIVE_DATE_REGEX.containsMatchIn(cleaned)) null else extractDateIso(cleaned, baseDate)
        if (time24h != null || ambigTime != null || dateIso != null) {
            return TimeDateCue(
                dateIso = dateIso,
                time24h = time24h,
                ambiguousTimeRaw = ambigTime,
                cueToken = normalizeCueToken(cleaned),
                isQuestion = true,
                isBareNumberOnly = false
            )
        }
        return null
    }

    private fun parseContradiction(
        cleaned: String,
        lower: String,
        baseDate: LocalDate,
        isQuestion: Boolean,
        isNegatedCancel: Boolean
    ): ContradictionCue? {
        if (isQuestion) return null
        if (isNegatedCancel) {
            val tokens = OfflineCardExtractor.extractTopicTokensForCard(cleaned)
                .filter { it in GENERIC_EVENT_WORDS || it.length >= 2 }
                .toSet()
            val dateIso = if (DISJUNCTIVE_DATE_REGEX.containsMatchIn(cleaned)) null else extractDateIso(cleaned, baseDate)
            return ContradictionCue(
                eventTokens = tokens,
                dateIso = dateIso,
                isNegatedCancel = true,
                rawNegativeLabel = "Not cancelled",
                cueToken = normalizeCueToken("not cancelled")
            )
        }
        if (NEGATED_EVENT_REGEX.containsMatchIn(cleaned)) {
            val eventMatch = EVENT_NOUN_REGEX.find(cleaned)
            val eventWord = eventMatch?.value?.lowercase(Locale.US) ?: "class"
            val tokens = OfflineCardExtractor.extractTopicTokensForCard(cleaned).ifEmpty { setOf(eventWord) }
            val dateIso = if (DISJUNCTIVE_DATE_REGEX.containsMatchIn(cleaned)) null else extractDateIso(cleaned, baseDate)
            return ContradictionCue(
                eventTokens = tokens,
                dateIso = dateIso,
                isNegatedCancel = false,
                rawNegativeLabel = "No $eventWord",
                cueToken = normalizeCueToken("no $eventWord")
            )
        }
        return null
    }

    private fun parseFollowUpCue(cleaned: String, lower: String, baseDate: LocalDate): FollowUpCue? {
        if (CONFIRMATION_EXACT_REGEX.matches(cleaned)) {
            return ConfirmationCue(cueToken = normalizeCueToken(cleaned))
        }
        if (UNCERTAINTY_REGEX.containsMatchIn(cleaned)) {
            return UncertaintyCue(cueToken = normalizeCueToken(cleaned))
        }

        // 1. Contrastive corrections: "Not Academic, Admin building." / "Academic nahi, Admin mein." / "Admin, not Academic."
        CONTRASTIVE_NOT_X_Y.matchEntire(cleaned)?.let { m ->
            return buildContrastiveCorrection(
                oldPart = m.groupValues[1].trim(),
                newPart = m.groupValues[2].trim(),
                fullCleaned = cleaned,
                baseDate = baseDate
            )
        }
        CONTRASTIVE_Y_NOT_X.matchEntire(cleaned)?.let { m ->
            return buildContrastiveCorrection(
                oldPart = m.groupValues[2].trim(),
                newPart = m.groupValues[1].trim(),
                fullCleaned = cleaned,
                baseDate = baseDate
            )
        }
        CONTRASTIVE_HINGLISH_NAHI.matchEntire(cleaned)?.let { m ->
            return buildContrastiveCorrection(
                oldPart = m.groupValues[1].trim(),
                newPart = m.groupValues[2].trim(),
                fullCleaned = cleaned,
                baseDate = baseDate
            )
        }
        CONTRASTIVE_KI_JAGAH.matchEntire(cleaned)?.let { m ->
            return buildContrastiveCorrection(
                oldPart = m.groupValues[1].trim(),
                newPart = m.groupValues[2].trim(),
                fullCleaned = cleaned,
                baseDate = baseDate
            )
        }

        // 2. Simple corrections: "No, in Admin." / "Nahi, Admin mein." / "No, 10."
        SIMPLE_CORRECTION_PREFIX.matchEntire(cleaned)?.let { m ->
            val newPart = (m.groupValues[1].ifEmpty { m.groupValues[2] }.ifEmpty { m.groupValues[3] }).trim()
            if (newPart.isNotEmpty()) {
                val venue = extractVenue(newPart)
                val (time24h, ambigTime) = extractTime(newPart, allowStandaloneBareHour = true)
                val dateIso = if (DISJUNCTIVE_DATE_REGEX.containsMatchIn(newPart)) null else extractDateIso(newPart, baseDate)
                if (venue != null || time24h != null || ambigTime != null || dateIso != null) {
                    val eventTokens = OfflineCardExtractor.extractTopicTokensForCard(newPart)
                        .filter { it in GENERIC_EVENT_WORDS }
                        .toSet()
                    return CorrectionCue(
                        rejectedVenue = null,
                        proposedVenue = venue,
                        rejectedTimeRaw = null,
                        proposedTime24h = time24h,
                        proposedAmbiguousTime = if (venue == null) ambigTime else null,
                        rejectedDateIso = null,
                        proposedDateIso = dateIso,
                        cueToken = normalizeCueToken(cleaned),
                        hasContrastiveOldValue = false,
                        eventTokensInMessage = eventTokens
                    )
                }
            }
        }

        // 3. Location replies: "In Admin.", "Admin building mein", "LT-2"
        parseLocationReply(cleaned)?.let { return it }

        // 4. Time / Date replies: "at 2 pm", "2 baje", "Kal", "10." (after time question)
        parseTimeDateReply(cleaned, baseDate)?.let { return it }

        return null
    }

    private fun buildContrastiveCorrection(
        oldPart: String,
        newPart: String,
        fullCleaned: String,
        baseDate: LocalDate
    ): CorrectionCue? {
        val oldVenue = extractVenue(oldPart)
        val newVenue = extractVenue(newPart)
        val (oldTime24, oldAmbig) = extractTime(oldPart, allowStandaloneBareHour = true)
        val (newTime24, newAmbig) = extractTime(newPart, allowStandaloneBareHour = true)
        val oldDate = extractDateIso(oldPart, baseDate)
        val newDate = if (DISJUNCTIVE_DATE_REGEX.containsMatchIn(newPart)) null else extractDateIso(newPart, baseDate)

        if (newVenue == null && newTime24 == null && newAmbig == null && newDate == null) {
            return null
        }

        val eventTokens = OfflineCardExtractor.extractTopicTokensForCard(fullCleaned)
            .filter { it in GENERIC_EVENT_WORDS }
            .toSet()

        return CorrectionCue(
            rejectedVenue = oldVenue,
            proposedVenue = newVenue,
            rejectedTimeRaw = oldTime24 ?: oldAmbig,
            proposedTime24h = newTime24,
            proposedAmbiguousTime = if (newVenue == null) newAmbig else null,
            rejectedDateIso = oldDate,
            proposedDateIso = newDate,
            cueToken = normalizeCueToken(fullCleaned),
            hasContrastiveOldValue = (oldVenue != null || oldTime24 != null || oldAmbig != null || oldDate != null),
            eventTokensInMessage = eventTokens
        )
    }

    private fun parseLocationReply(cleaned: String): LocationCue? {
        val words = cleaned.split(Regex("""\s+""")).filter { it.isNotBlank() }
        if (words.size > 8) return null

        LOCATION_FRAME_PREFIX.matchEntire(cleaned)?.let { m ->
            val inner = m.groupValues[1].trim()
            val venue = extractVenue(inner)
            if (venue != null && isRemainderCleanForLocation(inner, venue)) {
                return LocationCue(
                    venue = venue,
                    cueToken = normalizeCueToken(cleaned),
                    isQuestion = false,
                    isExplicitFrame = true
                )
            }
        }

        LOCATION_HINGLISH_FRAME.matchEntire(cleaned)?.let { m ->
            val inner = m.groupValues[1].trim()
            val venue = extractVenue(inner)
            if (venue != null && isRemainderCleanForLocation(inner, venue)) {
                return LocationCue(
                    venue = venue,
                    cueToken = normalizeCueToken(cleaned),
                    isQuestion = false,
                    isExplicitFrame = true
                )
            }
        }

        // Bare venue reply like "Admin.", "Admin building.", "LT-2", "Seminar Hall 2"
        if (words.size <= 4) {
            val venue = extractVenue(cleaned)
            if (venue != null && isRemainderCleanForLocation(cleaned, venue)) {
                return LocationCue(
                    venue = venue,
                    cueToken = normalizeCueToken(cleaned),
                    isQuestion = false,
                    isExplicitFrame = false
                )
            }
        }
        return null
    }

    private fun isRemainderCleanForLocation(segment: String, extractedVenue: String): Boolean {
        val withoutVenue = stripVenuesForEventCheck(
            segment.replace(Regex("""\b${Regex.escape(extractedVenue)}\b""", RegexOption.IGNORE_CASE), " ")
        )
        val leftover = withoutVenue
            .replace(Regex("""[.,!?;:\-]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (leftover.isEmpty()) return true
        val allowedLeftover = setOf(
            "the", "in", "at", "on", "to", "mein", "me", "pe", "par", "hai", "hogi", "hoga",
            "hain", "is", "it", "its", "it's", "maybe", "probably", "building", "block", "bldg",
            "bhai", "sir", "mam", "ma'am", "actually", "sorry", "wait", "typo"
        )
        return leftover.lowercase(Locale.US).split(" ").all { it in allowedLeftover }
    }

    private fun parseTimeDateReply(cleaned: String, baseDate: LocalDate): TimeDateCue? {
        val words = cleaned.split(Regex("""\s+""")).filter { it.isNotBlank() }
        if (words.size > 10) return null

        val isBareNumber = STANDALONE_BARE_HOUR_REGEX.matches(cleaned)
        val (time24h, ambigTime) = extractTime(cleaned, allowStandaloneBareHour = isBareNumber)
        val dateIso = if (DISJUNCTIVE_DATE_REGEX.containsMatchIn(cleaned)) null else extractDateIso(cleaned, baseDate)
        val venue = extractVenue(cleaned)

        if (time24h == null && ambigTime == null && dateIso == null) return null

        if (venue != null) {
            val withoutTimeDate = cleaned
                .replace(DATE_TOKEN_REGEX, " ")
                .replace(CLEAR_TIME_REGEX, " ")
                .replace(HINGLISH_BAJE_REGEX, " ")
                .replace(BARE_HOUR_WITH_PREP_REGEX, " ")
                .replace(Regex("""\b${Regex.escape(venue)}\b""", RegexOption.IGNORE_CASE), " ")
            val remainder = stripVenuesForEventCheck(withoutTimeDate)
                .replace(Regex("""[.,!?;:\-]+"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val allowed = setOf(
                "the", "in", "at", "on", "to", "by", "till", "until", "from", "around", "and",
                "mein", "me", "pe", "par", "hai", "hogi", "hoga", "hain", "is", "it", "its", "it's",
                "bhai", "sir", "mam", "ma'am", "actually", "sorry", "wait"
            )
            if (remainder.isNotEmpty() && !remainder.lowercase(Locale.US).split(" ").all { it in allowed }) {
                return null
            }
        }

        return TimeDateCue(
            dateIso = dateIso,
            time24h = time24h,
            ambiguousTimeRaw = ambigTime,
            venue = venue,
            cueToken = normalizeCueToken(cleaned),
            isQuestion = false,
            isBareNumberOnly = isBareNumber
        )
    }

    private fun stripVenuesForEventCheck(cleaned: String): String {
        var stripped = cleaned
        for (pattern in VENUE_PATTERNS) {
            stripped = pattern.replace(stripped) { m ->
                val raw = m.value.trim()
                val prefix = stripped.substring(0, m.range.first)
                val suffix = stripped.substring((m.range.last + 1).coerceAtMost(stripped.length))
                if (isUnframedSubjectLab(raw, prefix, suffix)) m.value else " "
            }
        }
        return stripped.replace(Regex("""\s+"""), " ").trim()
    }

    private fun extractVenue(text: String): String? {
        for (pattern in VENUE_PATTERNS) {
            for (m in pattern.findAll(text)) {
                val raw = m.value.trim()
                val lowerRaw = raw.lowercase(Locale.US)
                val prefix = text.substring(0, m.range.first)
                val suffix = text.substring((m.range.last + 1).coerceAtMost(text.length))

                if (isUnframedSubjectLab(raw, prefix, suffix)) {
                    continue
                }
                if (lowerRaw == "academic" && NON_VENUE_ACADEMIC_FOLLOWING.containsMatchIn(suffix)) {
                    continue
                }
                if ((lowerRaw == "admin" || lowerRaw == "administration") &&
                    (NON_VENUE_ADMIN_PREFIX.containsMatchIn(prefix) || NON_VENUE_ADMIN_SUFFIX.containsMatchIn(suffix))
                ) {
                    continue
                }
                if (lowerRaw.endsWith(" building") || lowerRaw.endsWith(" block") || lowerRaw.endsWith(" bldg") ||
                    lowerRaw.endsWith(" hall") || lowerRaw.endsWith(" wing")
                ) {
                    val firstWord = lowerRaw.substringBefore(' ')
                    if (firstWord in BAD_BUILDING_PREFIXES) continue
                }
                return normalizeVenueDisplay(raw)
            }
        }
        return null
    }

    private fun isUnframedSubjectLab(raw: String, prefix: String, suffix: String): Boolean {
        if (!SUBJECT_LAB_NO_DIGIT_REGEX.matches(raw)) return false
        val hasLocationFrame = LOCATION_PREP_BEFORE_REGEX.containsMatchIn(prefix) ||
            HINGLISH_POSTPOSITION_AFTER_REGEX.containsMatchIn(suffix)
        return !hasLocationFrame
    }

    private fun normalizeVenueDisplay(raw: String): String {
        val collapsed = raw
            .replace(Regex("""\s+"""), " ")
            .replace(Regex("""\s*-\s*"""), "-")
            .trim()
        val roomCodeMatch = Regex("""^(lt|lh|cr|cs|rm|room|lab)([-\s]?\d+[a-z]?)$""", RegexOption.IGNORE_CASE).matchEntire(collapsed)
        if (roomCodeMatch != null) {
            val prefix = roomCodeMatch.groupValues[1].lowercase(Locale.US)
            val rest = roomCodeMatch.groupValues[2].uppercase(Locale.US)
            return when (prefix) {
                "lt", "lh", "cr", "cs" -> prefix.uppercase(Locale.US) + "-" + rest.trimStart('-', ' ')
                "rm" -> "Rm$rest"
                "room" -> "Room$rest"
                "lab" -> "Lab$rest"
                else -> prefix.replaceFirstChar { it.titlecase(Locale.US) } + rest
            }
        }
        return if (collapsed == collapsed.lowercase(Locale.US)) {
            collapsed.replaceFirstChar { it.titlecase(Locale.US) }
        } else {
            collapsed
        }
    }

    private fun extractTime(
        text: String,
        allowStandaloneBareHour: Boolean = false
    ): Pair<String?, String?> {
        CLEAR_TIME_REGEX.find(text)?.let { m ->
            val h12 = m.groupValues[1].toIntOrNull()
            val m12 = m.groupValues[2].toIntOrNull() ?: 0
            val amPm = m.groupValues[3]
            val h24 = m.groupValues[4].toIntOrNull()
            val m24 = m.groupValues[5].toIntOrNull()
            val formatted = when {
                h12 != null && amPm.isNotEmpty() -> to24Hour(h12, m12, amPm)
                h24 != null && m24 != null -> "%02d:%02d".format(Locale.US, h24, m24)
                else -> null
            }
            if (formatted != null) return formatted to null
        }

        HINGLISH_BAJE_REGEX.find(text)?.let { m ->
            val beforeCtx = m.groupValues[1].lowercase(Locale.US)
            val hour = m.groupValues[2].toIntOrNull()
            val minute = m.groupValues[3].toIntOrNull() ?: 0
            val afterCtx = m.groupValues[4].lowercase(Locale.US)
            if (hour != null && hour in 1..24 && minute in 0..59) {
                val ctx = beforeCtx.ifEmpty { afterCtx }
                if (ctx.isNotEmpty()) {
                    val resolved = when (ctx) {
                        "am", "subah", "morning" -> to24Hour(if (hour == 0) 12 else hour, minute, "am")
                        "pm", "dopahar", "afternoon", "sham", "shaam", "evening", "raat", "night" ->
                            if (hour <= 12) to24Hour(hour, minute, "pm") else "%02d:%02d".format(Locale.US, hour, minute)
                        else -> null
                    }
                    if (resolved != null) return resolved to null
                }
                val rawHour = if (minute > 0) "$hour:${"%02d".format(Locale.US, minute)} baje" else "$hour baje"
                return null to rawHour
            }
        }

        BARE_HOUR_WITH_PREP_REGEX.find(text)?.let { m ->
            val hour = m.groupValues[1].toIntOrNull()
            if (hour != null && hour in 1..12) {
                return null to hour.toString()
            }
        }

        if (allowStandaloneBareHour) {
            // Avoid mistaking room codes like "Room 10" or "LT-10" for bare hours
            if (!Regex("""(?i)\b(?:lt|lh|cr|cs|room|rm|lab|hall|block)\b""").containsMatchIn(text)) {
                Regex("""\b(1[0-2]|[1-9])\b""").find(text)?.let { m ->
                    val hour = m.groupValues[1].toIntOrNull()
                    if (hour != null && hour in 1..12) {
                        return null to hour.toString()
                    }
                }
            }
        }

        return null to null
    }

    private fun to24Hour(hour: Int, minute: Int, amPm: String): String? {
        if (hour !in 1..12 || minute !in 0..59) return null
        val norm = amPm.lowercase(Locale.US).filter { it == 'a' || it == 'p' || it == 'm' }
        val h24 = when {
            norm == "am" && hour == 12 -> 0
            norm == "am" -> hour
            norm == "pm" && hour == 12 -> 12
            else -> hour + 12
        }
        return "%02d:%02d".format(Locale.US, h24, minute)
    }

    private fun extractDateIso(text: String, baseDate: LocalDate): String? {
        val m = DATE_TOKEN_REGEX.find(text) ?: return null
        val token = m.value.lowercase(Locale.US).trim()
        val resolved = when {
            token == "today" || token == "today's" || token == "aaj" -> baseDate
            token == "tomorrow" || token == "tommorow" || token == "tomorow" ||
                token == "tmrw" || token == "tmrw's" || token == "kal" -> baseDate.plusDays(1)
            token == "parso" || token == "day after tomorrow" -> baseDate.plusDays(2)
            else -> {
                DAY_MONTH_REGEX.matchEntire(token)?.let { dm ->
                    val day = dm.groupValues[1].toIntOrNull() ?: return null
                    val month = MONTH_NAMES_MAP[dm.groupValues[2]] ?: return null
                    val year = dm.groupValues[3].toIntOrNull()
                    safeMonthDayDate(baseDate, month, day, year)
                } ?: MONTH_DAY_REGEX.matchEntire(token)?.let { md ->
                    val month = MONTH_NAMES_MAP[md.groupValues[1]] ?: return null
                    val day = md.groupValues[2].toIntOrNull() ?: return null
                    val year = md.groupValues[3].toIntOrNull()
                    safeMonthDayDate(baseDate, month, day, year)
                } ?: EXPLICIT_DATE_DMY_REGEX.matchEntire(token)?.let { dmy ->
                    val day = dmy.groupValues[1].toIntOrNull() ?: return null
                    val monthVal = dmy.groupValues[2].toIntOrNull() ?: return null
                    if (monthVal !in 1..12 || day !in 1..31) return null
                    val rawYear = dmy.groupValues[3].toIntOrNull()
                    val year = when {
                        rawYear == null -> null
                        rawYear < 100 -> 2000 + rawYear
                        else -> rawYear
                    }
                    safeMonthDayDate(baseDate, Month.of(monthVal), day, year)
                } ?: WEEKDAY_REGEX.matchEntire(token)?.let { wd ->
                    val hasNext = wd.groupValues[1].equals("next", ignoreCase = true)
                    val dow = WEEKDAY_MAP[wd.groupValues[2].lowercase(Locale.US)] ?: return null
                    if (hasNext || baseDate.dayOfWeek != dow) {
                        baseDate.with(TemporalAdjusters.next(dow))
                    } else {
                        baseDate
                    }
                }
            }
        }
        return resolved?.format(ISO_DATE_FMT)
    }

    private fun safeMonthDayDate(
        baseDate: LocalDate,
        month: Month,
        day: Int,
        explicitYear: Int?
    ): LocalDate? = runCatching {
        if (explicitYear != null) {
            LocalDate.of(explicitYear, month, day)
        } else {
            val thisYear = LocalDate.of(baseDate.year, month, day)
            if (thisYear.isBefore(baseDate.minusMonths(6))) thisYear.plusYears(1) else thisYear
        }
    }.getOrNull()

    private fun buildProvisionalTitle(
        cleaned: String,
        lower: String,
        subject: String,
        inlineVenue: String?,
        fallbackEventWord: String
    ): String {
        var working = cleaned
            .replace(DATE_TOKEN_REGEX, " ")
            .replace(CLEAR_TIME_REGEX, " ")
            .replace(HINGLISH_BAJE_REGEX, " ")
            .replace(BARE_HOUR_WITH_PREP_REGEX, " ")
        if (inlineVenue != null) {
            working = working.replace(Regex("""\b${Regex.escape(inlineVenue)}\b""", RegexOption.IGNORE_CASE), " ")
        }
        working = working
            .replace(Regex("""(?i)\b(?:there\s+is|there's|there\s+will\s+be|we\s+have|today's|today|tomorrow|kal|aaj|parso|hai|hogi|hoga|hain|in|at|on|for|to|a|an|the|mein|me|pe|is|are|will\s+be)\b"""), " ")
            .replace(Regex("""[.,!?;:\-]+$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (working.length < 3) {
            val eventTitle = fallbackEventWord.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
            val subj = subject.trim()
            return if (subj.isNotEmpty() && !eventTitle.contains(subj, ignoreCase = true)) {
                "$subj $eventTitle"
            } else {
                eventTitle
            }
        }
        return working.take(56).trim()
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }

    private fun feedbackGate(
        cueToken: String,
        relationshipType: ContextRelationshipType,
        hints: List<LocalContextFeedbackHint>
    ): FeedbackGate {
        if (hints.isEmpty() || cueToken.isBlank()) return FeedbackGate.NORMAL
        val matching = hints.filter { hint ->
            hint.cueToken.equals(cueToken, ignoreCase = true) &&
                (hint.relationshipType.isBlank() || hint.relationshipType == relationshipType.name)
        }
        if (matching.isEmpty()) return FeedbackGate.NORMAL
        val wrong = matching.sumOf { it.wrongCount }
        val correct = matching.sumOf { it.correctCount }
        return when {
            wrong > correct && (wrong - correct >= 2 || (wrong >= 2 && correct == 0)) -> FeedbackGate.SUPPRESS_WEAK
            wrong > correct -> FeedbackGate.REQUIRE_STRICT
            else -> FeedbackGate.NORMAL
        }
    }

    private fun findPriorLocationQuestion(analyzedPrior: List<AnalyzedMessage>): String? =
        analyzedPrior.asReversed()
            .mapNotNull { it.followUpCue as? LocationCue }
            .firstOrNull { it.isQuestion }
            ?.venue

    private fun findPriorTimeQuestion(analyzedPrior: List<AnalyzedMessage>): String? =
        analyzedPrior.asReversed()
            .mapNotNull { it.followUpCue as? TimeDateCue }
            .firstOrNull { it.isQuestion }
            ?.let { it.time24h ?: it.ambiguousTimeRaw }

    private fun resolveRootMessageHash(
        targetCard: ScheduleCardEntity,
        analyzedPrior: List<AnalyzedMessage>,
        fallbackHash: String,
        existingLinks: List<ExistingContextLink> = emptyList()
    ): String {
        val existingRoot = existingLinks.firstOrNull { it.cardId == targetCard.id && it.rootMessageHash.isNotEmpty() }?.rootMessageHash
        if (existingRoot != null) return existingRoot
        val firstProvHash = analyzedPrior.firstOrNull { it.provisionalEvent != null }?.message?.dedupeHash
        return firstProvHash?.takeIf { it.isNotEmpty() }
            ?: targetCard.sourceMessageHash.takeIf { it.isNotEmpty() }
            ?: fallbackHash
    }

    private fun buildCreationExcerptSegments(
        singleActiveCard: ScheduleCardEntity?,
        rootMsg: MessageEntity?,
        analyzedPrior: List<AnalyzedMessage>,
        currentText: String
    ): List<String> {
        val segments = mutableListOf<String>()
        val rootText = rootMsg?.text?.let(::normalizeText) ?: singleActiveCard?.sourceExcerpt?.takeIf { it.isNotBlank() }
        if (rootText != null) {
            segments.add(rootText)
        }
        val intermediate = analyzedPrior.lastOrNull {
            it.message !== rootMsg &&
                (it.followUpCue is LocationCue || it.followUpCue is TimeDateCue || it.followUpCue is CorrectionCue)
        }?.cleaned
        if (intermediate != null && intermediate != rootText) {
            segments.add(intermediate)
        }
        segments.add(currentText)
        return segments
    }

    private fun buildUpdatedExcerpt(
        targetCard: ScheduleCardEntity,
        analyzedPrior: List<AnalyzedMessage>,
        currentText: String
    ): String {
        val relevant = analyzedPrior
            .filter { it.provisionalEvent != null || it.followUpCue != null }
            .takeLast(2)
            .map { it.cleaned }
        return if (relevant.isNotEmpty()) {
            formatContextExcerpt(relevant + currentText)
        } else {
            val prev = targetCard.sourceExcerpt.trim()
            if (prev.isEmpty()) formatContextExcerpt(listOf(currentText))
            else formatContextExcerpt(listOf(prev, currentText))
        }
    }

    internal fun formatContextExcerpt(rawSegments: List<String>): String {
        val segments = rawSegments.map(::normalizeText).filter { it.isNotEmpty() }
        if (segments.isEmpty()) return ""
        if (segments.size == 1) {
            return CardExcerptFormatter.format(segments.single())
        }
        val direct = buildJoinedSegments(segments)
        if (direct.length <= CardExcerptFormatter.MAX_EXCERPT_LENGTH) {
            return direct
        }
        // Budget space across segments so both the original context and the latest correction remain visible
        val sepCount = segments.size - 1
        val maxContentChars = (CardExcerptFormatter.MAX_EXCERPT_LENGTH - (sepCount * 3)).coerceAtLeast(24)
        val perSegmentMax = (maxContentChars / segments.size).coerceAtLeast(12)
        val lastBudget = (maxContentChars - perSegmentMax * (segments.size - 1)).coerceAtLeast(perSegmentMax)
        val trimmed = segments.mapIndexed { idx, seg ->
            val budget = if (idx == segments.lastIndex) lastBudget else perSegmentMax
            truncateSegment(seg, budget)
        }
        return CardExcerptFormatter.format(buildJoinedSegments(trimmed))
    }

    private fun buildJoinedSegments(segments: List<String>): String = when (segments.size) {
        0 -> ""
        1 -> segments[0]
        2 -> "${segments[0]} / ${segments[1]}"
        else -> segments.dropLast(1).joinToString(" / ") + " → " + segments.last()
    }

    private fun truncateSegment(text: String, maxLen: Int): String {
        if (text.length <= maxLen) return text
        if (maxLen <= 2) return text.take(maxLen)
        return text.take(maxLen - 1).trimEnd() + "…"
    }

    private fun isMultiPersonConversation(
        messages: List<MessageEntity>,
        fallbackSender: String?
    ): Boolean {
        val senders = messages.map { MessageHasher.normalizeSender(it.sender) }.toMutableList()
        if (fallbackSender != null) {
            senders.add(MessageHasher.normalizeSender(fallbackSender))
        }
        if (senders.any { it.isBlank() }) return true
        return senders.distinct().size >= 2
    }

    private fun topicsCompatible(a: Set<String>, b: Set<String>): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        val specA = specificTokens(a)
        val specB = specificTokens(b)
        if (specA.isNotEmpty() && specB.isNotEmpty()) {
            return specA.intersect(specB).isNotEmpty()
        }
        if (a.intersect(b).isNotEmpty()) return true
        val genericMatch = a.any { it in GENERIC_EVENT_WORDS } && b.any { it in GENERIC_EVENT_WORDS }
        return genericMatch && (specA.isEmpty() || specB.isEmpty())
    }

    private fun specificTokens(tokens: Set<String>): Set<String> =
        tokens.filter { it !in NON_TOPIC_WORDS }.toSet()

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

    private fun isQuestionText(cleaned: String): Boolean {
        if (cleaned.endsWith("?")) return true
        if (QUESTION_START_REGEX.containsMatchIn(cleaned)) return true
        return QUESTION_HINT_REGEX.containsMatchIn(cleaned)
    }

    private fun normalizeCueToken(raw: String): String =
        raw.lowercase(Locale.US)
            .replace(Regex("""[.,!?;:"'()\[\]]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(48)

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

    private fun historyEntry(
        field: CardField,
        oldValue: String?,
        newValue: String?,
        sender: String,
        sentAtMillis: Long,
        excerpt: String,
        actionGroupId: String
    ) = CardHistoryEntity(
        cardId = 0,
        fieldChanged = field.name,
        oldValue = oldValue,
        newValue = newValue,
        sourceSender = sender,
        sourceTime = sentAtMillis,
        sourceExcerpt = excerpt,
        changedByUser = false,
        actionGroupId = actionGroupId,
        createdAt = sentAtMillis
    )
}
