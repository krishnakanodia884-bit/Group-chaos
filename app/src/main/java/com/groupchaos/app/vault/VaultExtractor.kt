package com.groupchaos.app.vault

import java.net.URI
import java.util.Locale

enum class VaultItemType(val label: String) {
    LINK("Link"),
    FILE("File"),
    PHOTO("Photo");

    companion object {
        fun fromStored(raw: String): VaultItemType? =
            entries.firstOrNull { it.name == raw }
    }
}

data class ExtractedVaultItem(
    val type: VaultItemType,
    val value: String
)

/**
 * Pure Kotlin extractor for URLs, document/file notices, and photo notices.
 * Extracts strictly metadata (normalized URLs, filenames, or safe placeholders),
 * never full message bodies or file contents.
 */
object VaultExtractor {

    private val INVISIBLE_MARKS = Regex("""[\u200E\u200F\u202A-\u202E\u2066-\u2069\uFEFF]""")
    private val NON_STANDARD_SPACES = Regex("""[\u00A0\u202F]+""")

    private val URL_REGEX = Regex(
        """(?i)\b(?:https?://[^\s<>"'`]+|www\.[^\s<>"'`]+|(?:forms\.gle|meet\.google\.com|zoom\.us|drive\.google\.com|docs\.google\.com|classroom\.google\.com|youtu\.be|github\.com|bit\.ly|tinyurl\.com)/[^\s<>"'`]+)"""
    )

    private val ATTACHED_FILE_REGEX = Regex(
        """(?i)([^\r\n/\\:*?"<>|]+?\.(?:pdf|docx?|pptx?|xlsx?|csv|zip|rar|txt|jpg|jpeg|png|webp|heic))\s*\(file attached\)"""
    )

    private val STANDALONE_DOC_FILE_REGEX = Regex(
        """(?i)(?:^|[\s(\["'])([A-Za-z0-9._-]+\.(?:pdf|docx?|pptx?|xlsx?|csv|zip|rar))(?=$|[\s.,;!?)}\]"'])"""
    )

    private val STANDALONE_IMAGE_FILE_REGEX = Regex(
        """(?i)(?:^|[\s(\["'])([A-Za-z0-9._-]+\.(?:jpg|jpeg|png|webp|heic))(?=$|[\s.,;!?)}\]"'])"""
    )

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "heic")
    private val PHOTO_CAMERA_EMOJI_REGEX = Regex("""(?:\uD83D\uDCF7|\uD83D\uDCF8|\uD83D\uDDBC\uFE0F?)""")
    private val PHOTO_PLACEHOLDER_REGEX = Regex("""(?i)^(?:\d+\s+)?photos?(?:\s*\(\d+\))?$""")
    private val DOC_PLACEHOLDER_REGEX = Regex("""(?i)^document(?:\s*(?:\([^)]+\)|•.*|\d+\s+pages?))?$""")

    fun extract(rawText: String): List<ExtractedVaultItem> {
        val text = normalizeText(rawText)
        if (text.isEmpty()) return emptyList()

        val results = linkedSetOf<ExtractedVaultItem>()
        val urlRanges = mutableListOf<IntRange>()

        // 1. Extract all URLs cleanly
        for (match in URL_REGEX.findAll(text)) {
            val cleaned = trimTrailingUrlPunctuation(match.value)
            val normalized = normalizeUrl(cleaned)
            if (isSafeHttpUrl(normalized)) {
                results.add(ExtractedVaultItem(VaultItemType.LINK, normalized))
            }
            urlRanges.add(match.range)
        }

        // Mask out matched URL ranges so URLs ending in .pdf aren't double-counted as filenames
        val textWithoutUrls = maskRanges(text, urlRanges)

        // 2. WhatsApp export "(file attached)" lines (may contain spaces in filename)
        val attachedRanges = mutableListOf<IntRange>()
        for (match in ATTACHED_FILE_REGEX.findAll(textWithoutUrls)) {
            val filename = match.groupValues[1].trim()
            if (filename.isNotEmpty()) {
                val ext = filename.substringAfterLast('.', "").lowercase(Locale.US)
                val type = if (ext in IMAGE_EXTENSIONS) VaultItemType.PHOTO else VaultItemType.FILE
                results.add(ExtractedVaultItem(type, filename))
            }
            attachedRanges.add(match.range)
        }

        val textForStandaloneFiles = maskRanges(textWithoutUrls, attachedRanges)

        // 3. Standalone document filenames (outside URLs)
        for (match in STANDALONE_DOC_FILE_REGEX.findAll(textForStandaloneFiles)) {
            val filename = match.groupValues[1].trim()
            if (filename.isNotEmpty()) {
                results.add(ExtractedVaultItem(VaultItemType.FILE, filename))
            }
        }

        // 4. Standalone image filenames (outside URLs)
        var hasExplicitPhotoFilename = results.any { it.type == VaultItemType.PHOTO }
        for (match in STANDALONE_IMAGE_FILE_REGEX.findAll(textForStandaloneFiles)) {
            val filename = match.groupValues[1].trim()
            if (filename.isNotEmpty()) {
                results.add(ExtractedVaultItem(VaultItemType.PHOTO, filename))
                hasExplicitPhotoFilename = true
            }
        }

        // 5. WhatsApp "Document" placeholder (when no specific doc filename was already found)
        val hasDocFilename = results.any { it.type == VaultItemType.FILE }
        if (!hasDocFilename) {
            val withoutEmojis = stripLeadingControlEmojis(text).trim()
            if (DOC_PLACEHOLDER_REGEX.matches(withoutEmojis)) {
                results.add(ExtractedVaultItem(VaultItemType.FILE, "Document"))
            }
        }

        // 6. WhatsApp "Photo" notices (never store caption text)
        if (!hasExplicitPhotoFilename) {
            val withoutEmojis = stripLeadingControlEmojis(text).trim()
            val hasCameraEmoji = PHOTO_CAMERA_EMOJI_REGEX.containsMatchIn(text)
            if (hasCameraEmoji || PHOTO_PLACEHOLDER_REGEX.matches(withoutEmojis)) {
                results.add(ExtractedVaultItem(VaultItemType.PHOTO, "Photo"))
            }
        }

        return results.toList()
    }

    /**
     * Validates that a URL is strictly http or https with a non-blank host.
     * Blocks javascript:, file:, content:, intent:, data:, etc.
     */
    fun isSafeHttpUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ->
                "http://" + trimmed.substring(7)
            trimmed.startsWith("https://", ignoreCase = true) ->
                "https://" + trimmed.substring(8)
            else -> "https://$trimmed"
        }
    }

    private fun trimTrailingUrlPunctuation(raw: String): String {
        var current = raw
        val simpleTrailing = setOf('.', ',', ';', ':', '!', '?', '"', '\'', ']', '}')
        while (current.isNotEmpty()) {
            val last = current.last()
            if (last in simpleTrailing) {
                current = current.dropLast(1)
            } else if (last == ')') {
                val opens = current.count { it == '(' }
                val closes = current.count { it == ')' }
                if (closes > opens) {
                    current = current.dropLast(1)
                } else {
                    break
                }
            } else {
                break
            }
        }
        return current
    }

    private fun maskRanges(text: String, ranges: List<IntRange>): String {
        if (ranges.isEmpty()) return text
        val chars = text.toCharArray()
        for (range in ranges) {
            for (idx in range) {
                if (idx in chars.indices) chars[idx] = ' '
            }
        }
        return String(chars)
    }

    private fun stripLeadingControlEmojis(text: String): String {
        return text.replace(Regex("""^[\p{So}\p{Cs}\uFE0E\uFE0F\u200D\s]+"""), "")
    }

    private fun normalizeText(raw: String): String {
        val noMarks = INVISIBLE_MARKS.replace(raw, "")
        return NON_STANDARD_SPACES.replace(noMarks, " ").trim()
    }
}
