package com.groupchaos.app.data

import java.security.MessageDigest
import java.util.Locale

/**
 * Computes a deterministic SHA-256 deduplication hash from the five message identity fields.
 * Length-prefixing prevents collisions when field values contain separators.
 */
object MessageHasher {
    fun computeHash(
        packageName: String,
        groupName: String,
        sender: String,
        text: String,
        messageTime: Long
    ): String {
        val canonical = buildString {
            appendField(packageName)
            appendField(groupName)
            appendField(sender)
            appendField(text)
            appendField(messageTime.toString())
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val value = byte.toInt() and 0xFF
                append(HEX_CHARS[value ushr 4])
                append(HEX_CHARS[value and 0x0F])
            }
        }
    }

    fun computeVaultDedupeKey(
        groupId: Long,
        type: String,
        value: String,
        sender: String,
        timestamp: Long,
        isGenericPlaceholder: Boolean
    ): String {
        val canonical = buildString {
            appendField(groupId.toString())
            appendField(type)
            appendField(value.trim())
            if (isGenericPlaceholder) {
                appendField(sender.trim())
                appendField((timestamp / 60_000L).toString())
            }
        }
        return sha256Hex(canonical)
    }

    fun normalizeForFingerprint(rawText: String): String {
        val noMarks = INVISIBLE_MARKS.replace(rawText, "")
        val normalizedBreaks = noMarks.replace("\r\n", "\n").replace('\r', '\n')
        val stdSpaces = NON_STANDARD_SPACES.replace(normalizedBreaks, " ")
        return MULTI_WHITESPACE.replace(stdSpaces, " ").trim()
    }

    fun computeContentFingerprint(groupId: Long, text: String): String {
        val normalized = normalizeForFingerprint(text)
        val canonical = buildString {
            appendField(groupId.toString())
            appendField(normalized)
        }
        return sha256Hex(canonical)
    }

    fun normalizeSender(rawSender: String): String {
        val noMarks = INVISIBLE_MARKS.replace(rawSender, "")
        val stdSpaces = NON_STANDARD_SPACES.replace(noMarks, " ")
        return MULTI_WHITESPACE.replace(stdSpaces, " ")
            .trim()
            .removePrefix("~")
            .trim()
            .lowercase(Locale.US)
    }

    private fun sha256Hex(canonical: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                val value = byte.toInt() and 0xFF
                append(HEX_CHARS[value ushr 4])
                append(HEX_CHARS[value and 0x0F])
            }
        }
    }

    private fun StringBuilder.appendField(value: String) {
        append(value.length)
        append(':')
        append(value)
        append('|')
    }

    private val INVISIBLE_MARKS = Regex("""[\u200E\u200F\u202A-\u202E\u2066-\u2069\uFEFF]""")
    private val NON_STANDARD_SPACES = Regex("""[\u00A0\u202F]+""")
    private val MULTI_WHITESPACE = Regex("""\s+""")
    private const val HEX_CHARS = "0123456789abcdef"
}
