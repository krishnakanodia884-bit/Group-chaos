package com.groupchaos.app.photos

import java.util.Locale
import kotlin.math.abs

enum class OcrAcademicFlag(val label: String) {
    TIMETABLE("Timetable"),
    SYLLABUS("Syllabus"),
    EXAM("Exam");

    companion object {
        fun serialize(flags: List<OcrAcademicFlag>): String? =
            flags.distinct().takeIf { it.isNotEmpty() }?.joinToString(",") { it.label }

        fun parse(raw: String?): List<OcrAcademicFlag> {
            if (raw.isNullOrBlank()) return emptyList()
            val byLabel = entries.associateBy { it.label.lowercase(Locale.US) }
            return raw.split(',')
                .mapNotNull { byLabel[it.trim().lowercase(Locale.US)] }
                .distinct()
        }
    }
}

enum class PhotoMatchStatus {
    POSSIBLE,
    CONFIRMED,
    DISMISSED;

    companion object {
        fun fromStored(raw: String?): PhotoMatchStatus? =
            raw?.let { entries.firstOrNull { status -> status.name == raw } }
    }
}

enum class PhotoAccessLevel {
    FULL,
    SELECTED_ONLY,
    DENIED
}

data class MediaPhotoCandidate(
    val contentUri: String,
    val displayName: String,
    val folderPath: String,
    val timestampMillis: Long
)

object PhotoTimeMatcher {

    const val MAX_MATCH_WINDOW_MS = 5 * 60_000L

    fun resolveTimestampMillis(
        dateTaken: Long,
        dateAddedSec: Long,
        dateModifiedSec: Long
    ): Long {
        if (dateTaken > 0L) return dateTaken
        if (dateAddedSec > 0L) return dateAddedSec * 1000L
        if (dateModifiedSec > 0L) return dateModifiedSec * 1000L
        return 0L
    }

    fun findBestMatch(
        noticeTimestamp: Long,
        candidates: List<MediaPhotoCandidate>,
        windowMs: Long = MAX_MATCH_WINDOW_MS
    ): MediaPhotoCandidate? {
        if (candidates.isEmpty()) return null
        return candidates
            .asSequence()
            .filter { it.timestampMillis > 0L && abs(it.timestampMillis - noticeTimestamp) <= windowMs }
            .sortedWith(
                compareBy<MediaPhotoCandidate> { folderPriority(it) }
                    .thenBy { abs(it.timestampMillis - noticeTimestamp) }
            )
            .firstOrNull()
    }

    private fun folderPriority(candidate: MediaPhotoCandidate): Int {
        val path = candidate.folderPath.lowercase(Locale.US)
        val name = candidate.displayName.lowercase(Locale.US)
        val isWhatsAppFolder = path.contains("whatsapp") && path.contains("image")
        val isSent = path.contains("/sent") || path.endsWith("sent/") || path.endsWith("\\sent\\")
        val isWaFilename = name.startsWith("img-") && name.contains("-wa")

        return when {
            isWhatsAppFolder && !isSent -> 0
            isWaFilename && !isSent -> 1
            isWhatsAppFolder -> 2
            else -> 3
        }
    }
}

object PhotoOcrClassifier {

    private val TIMETABLE_REGEX = Regex(
        """(?i)(?:\btime[\s-]?table\b|\bclass\s+routine\b|\blecture\s+schedule\b|\bschedule\b|\bperiod\s+\d+\b|\bslot\b)"""
    )
    private val TIMETABLE_DAY_AND_TIME_REGEX = Regex(
        """(?i)(?:\b(?:mon(?:day)?|tue(?:sday)?|wed(?:nesday)?|thu(?:rsday)?|fri(?:day)?|sat(?:urday)?)\b.*\b\d{1,2}:\d{2}\b|\b\d{1,2}:\d{2}\s*(?:am|pm)\b.*\b(?:lh|lt|cr|room|lab)[-\s]?\d+)"""
    )

    private val SYLLABUS_REGEX = Regex(
        """(?i)(?:\bsyllabus\b|\bcourse\s+(?:outline|content|objectives)\b|\bcurriculum\b|\bunit\s*(?:1|i|2|ii)\b|\bmodule\s*(?:1|i)\b|\breference\s+books\b)"""
    )

    private val EXAM_REGEX = Regex(
        """(?i)(?:\bexams?\b|\bexamination\b|\bmid[\s-]?sem\b|\bend[\s-]?sem\b|\bdate[\s-]?sheet\b|\bseating\s+plan\b|\bseat\s+matrix\b|\bquiz\b|\bviva\b|\bpractical\b|\badmit\s+card\b)"""
    )

    fun classify(rawOcrText: String): List<OcrAcademicFlag> {
        val text = rawOcrText.replace(Regex("""\s+"""), " ").trim()
        if (text.isEmpty()) return emptyList()

        val flags = mutableListOf<OcrAcademicFlag>()
        if (TIMETABLE_REGEX.containsMatchIn(text) || TIMETABLE_DAY_AND_TIME_REGEX.containsMatchIn(text)) {
            flags.add(OcrAcademicFlag.TIMETABLE)
        }
        if (SYLLABUS_REGEX.containsMatchIn(text)) {
            flags.add(OcrAcademicFlag.SYLLABUS)
        }
        if (EXAM_REGEX.containsMatchIn(text)) {
            flags.add(OcrAcademicFlag.EXAM)
        }
        return flags
    }
}
