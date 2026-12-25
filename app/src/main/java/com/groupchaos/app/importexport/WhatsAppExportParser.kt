package com.groupchaos.app.importexport

import java.io.BufferedReader
import java.io.Reader
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ImportedChatLine(
    val sender: String,
    val text: String,
    val messageTime: Long
)

/**
 * Pure Kotlin streaming parser for WhatsApp .txt chat exports.
 * Supports dash and bracketed headers, 12h/24h clocks, invisible Unicode marks,
 * narrow no-break spaces, multi-line bodies, DD/MM vs MM/DD auto-detection,
 * and discards messages older than 72 hours while streaming.
 */
object WhatsAppExportParser {

    private enum class DateOrder { DD_MM, MM_DD }

    private data class CandidateBlock(
        val part1: Int,
        val part2: Int,
        val year: Int,
        val hour24: Int,
        val minute: Int,
        val second: Int,
        val sender: String,
        val textBuilder: StringBuilder
    )

    private const val RETENTION_HOURS = 72L

    private val INVISIBLE_MARKS = Regex("""[\u200E\u200F\u202A-\u202E\u2066-\u2069\uFEFF]""")
    private val NON_STANDARD_SPACES = Regex("""[\u00A0\u202F]+""")

    private val DASH_HEADER_REGEX = Regex(
        """^(\d{1,2})[./-](\d{1,2})[./-](\d{2,4}),\s+(\d{1,2}):(\d{2})(?::(\d{2}))?(?:\s*(am|pm))?\s+-\s+(.*)$""",
        RegexOption.IGNORE_CASE
    )
    private val BRACKET_HEADER_REGEX = Regex(
        """^\[(\d{1,2})[./-](\d{1,2})[./-](\d{2,4}),\s+(\d{1,2}):(\d{2})(?::(\d{2}))?(?:\s*(am|pm))?\]\s+(.*)$""",
        RegexOption.IGNORE_CASE
    )

    private val CHAT_FILENAME_REGEX = Regex(
        """(?i)^WhatsApp Chat with\s+(.+?)(?:\s*\(\d+\))?$"""
    )

    private val SYSTEM_SENDER_HINTS = listOf(
        "changed the subject",
        "changed the group description",
        "changed this group's",
        "joined using this group",
        "joined via an invite",
        "joined from the community"
    )

    fun extractSuggestedGroupName(fileName: String?): String? {
        if (fileName.isNullOrBlank()) return null
        val base = fileName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
        val withoutExt = when {
            base.endsWith(".zip", ignoreCase = true) -> base.dropLast(4)
            base.endsWith(".txt", ignoreCase = true) -> base.dropLast(4)
            else -> base
        }.trim()
        val match = CHAT_FILENAME_REGEX.find(withoutExt) ?: return null
        return match.groupValues[1].trim().takeIf { it.isNotEmpty() }
    }

    fun parseReader(
        reader: Reader,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<ImportedChatLine> {
        val bufferedReader = if (reader is BufferedReader) reader else BufferedReader(reader)
        val cutoffMillis = nowMillis - TimeUnit.HOURS.toMillis(RETENTION_HOURS)
        val maxFutureMillis = nowMillis + TimeUnit.HOURS.toMillis(24)
        // Wide safety bound for streaming buffer before final DD/MM vs MM/DD resolution
        val candidateWindowMin = cutoffMillis - TimeUnit.HOURS.toMillis(36)

        var ddMmEvidence = 0
        var mmDdEvidence = 0
        var currentBlock: CandidateBlock? = null
        val bufferedBlocks = mutableListOf<CandidateBlock>()

        fun flushCurrent() {
            val block = currentBlock ?: return
            currentBlock = null
            val tDdMm = toEpochMillisOrNull(
                day = block.part1,
                month = block.part2,
                year = block.year,
                hour = block.hour24,
                minute = block.minute,
                second = block.second,
                zoneId = zoneId
            )
            val tMmDd = toEpochMillisOrNull(
                day = block.part2,
                month = block.part1,
                year = block.year,
                hour = block.hour24,
                minute = block.minute,
                second = block.second,
                zoneId = zoneId
            )
            val couldBeRecent = (tDdMm != null && tDdMm >= candidateWindowMin) ||
                (tMmDd != null && tMmDd >= candidateWindowMin)
            if (couldBeRecent && block.textBuilder.isNotBlank()) {
                bufferedBlocks.add(block)
            }
        }

        bufferedReader.forEachLine { rawLine ->
            val cleanLine = cleanLineMarks(rawLine)
            val match = DASH_HEADER_REGEX.matchEntire(cleanLine)
                ?: BRACKET_HEADER_REGEX.matchEntire(cleanLine)

            if (match == null) {
                currentBlock?.let { open ->
                    if (open.textBuilder.isNotEmpty()) {
                        open.textBuilder.append('\n')
                    }
                    open.textBuilder.append(cleanLine.trimEnd())
                }
                return@forEachLine
            }

            flushCurrent()

            val part1 = match.groupValues[1].toIntOrNull() ?: return@forEachLine
            val part2 = match.groupValues[2].toIntOrNull() ?: return@forEachLine
            val rawYear = match.groupValues[3].toIntOrNull() ?: return@forEachLine
            val year = if (rawYear < 100) 2000 + rawYear else rawYear
            val rawHour = match.groupValues[4].toIntOrNull() ?: return@forEachLine
            val minute = match.groupValues[5].toIntOrNull() ?: return@forEachLine
            val second = match.groupValues[6].toIntOrNull() ?: 0
            val amPm = match.groupValues[7].lowercase(Locale.US)
            val payload = match.groupValues[8]

            if (part1 > 12 && part2 in 1..12) ddMmEvidence++
            if (part2 > 12 && part1 in 1..12) mmDdEvidence++

            val hour24 = resolveHour24(rawHour, amPm) ?: return@forEachLine
            if (minute !in 0..59 || second !in 0..59) return@forEachLine

            val split = splitSenderAndMessage(payload) ?: return@forEachLine
            currentBlock = CandidateBlock(
                part1 = part1,
                part2 = part2,
                year = year,
                hour24 = hour24,
                minute = minute,
                second = second,
                sender = split.first,
                textBuilder = StringBuilder(split.second)
            )
        }
        flushCurrent()

        val resolvedOrder = if (mmDdEvidence > ddMmEvidence) DateOrder.MM_DD else DateOrder.DD_MM
        val output = ArrayList<ImportedChatLine>(bufferedBlocks.size)
        for (block in bufferedBlocks) {
            val day = if (resolvedOrder == DateOrder.DD_MM) block.part1 else block.part2
            val month = if (resolvedOrder == DateOrder.DD_MM) block.part2 else block.part1
            val epochMillis = toEpochMillisOrNull(
                day = day,
                month = month,
                year = block.year,
                hour = block.hour24,
                minute = block.minute,
                second = block.second,
                zoneId = zoneId
            ) ?: continue

            if (epochMillis < cutoffMillis || epochMillis > maxFutureMillis) continue
            val body = block.textBuilder.toString().trim()
            if (body.isEmpty() || block.sender.isEmpty()) continue

            output.add(
                ImportedChatLine(
                    sender = block.sender,
                    text = body,
                    messageTime = epochMillis
                )
            )
        }
        return output
    }

    private fun resolveHour24(rawHour: Int, amPm: String): Int? {
        return when (amPm) {
            "am" -> when (rawHour) {
                12 -> 0
                in 1..11 -> rawHour
                else -> null
            }
            "pm" -> when (rawHour) {
                12 -> 12
                in 1..11 -> rawHour + 12
                else -> null
            }
            "" -> if (rawHour in 0..23) rawHour else null
            else -> null
        }
    }

    private fun splitSenderAndMessage(payload: String): Pair<String, String>? {
        val cleanedPayload = payload.trimStart()
        val colonIdx = cleanedPayload.indexOf(": ")
        if (colonIdx <= 0) return null

        val rawSender = cleanLineMarks(cleanedPayload.substring(0, colonIdx)).trim()
        if (rawSender.isEmpty()) return null
        val lowerSender = rawSender.lowercase(Locale.US)
        if (SYSTEM_SENDER_HINTS.any { lowerSender.contains(it) }) return null

        val msgBody = cleanedPayload.substring(colonIdx + 2).trimEnd()
        return rawSender to msgBody
    }

    private fun toEpochMillisOrNull(
        day: Int,
        month: Int,
        year: Int,
        hour: Int,
        minute: Int,
        second: Int,
        zoneId: ZoneId
    ): Long? {
        if (month !in 1..12 || day !in 1..31 || year !in 2000..2100) return null
        return try {
            val date = LocalDate.of(year, month, day)
            LocalDateTime.of(date.year, date.monthValue, date.dayOfMonth, hour, minute, second)
                .atZone(zoneId)
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {
            null
        }
    }

    private fun cleanLineMarks(raw: String): String {
        val noMarks = INVISIBLE_MARKS.replace(raw, "")
        return NON_STANDARD_SPACES.replace(noMarks, " ")
    }
}
