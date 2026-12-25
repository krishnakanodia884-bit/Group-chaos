package com.groupchaos.app.importexport

import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.FilterInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.time.ZoneId
import java.util.Locale
import java.util.zip.ZipInputStream

class ImportSizeLimitException(message: String) : Exception(message)
class UnsupportedExportException(message: String) : Exception(message)

/**
 * Streams WhatsApp .txt or .zip exports directly from ContentResolver InputStreams
 * without ever copying files to internal/external cache, ignoring media entries,
 * rejecting zip-slip entry names, and enforcing a strict uncompressed byte cap.
 */
object ChatExportStreamReader {

    const val DEFAULT_MAX_UNCOMPRESSED_BYTES = 25L * 1024L * 1024L

    fun parseStream(
        inputStream: InputStream,
        displayName: String?,
        mimeType: String?,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        maxUncompressedBytes: Long = DEFAULT_MAX_UNCOMPRESSED_BYTES
    ): List<ImportedChatLine> {
        val buffered = if (inputStream is BufferedInputStream) inputStream else BufferedInputStream(inputStream)
        val hasZipSignature = peekZipMagicBytes(buffered)
        val looksLikeZip = hasZipSignature ||
            displayName?.endsWith(".zip", ignoreCase = true) == true ||
            mimeType?.lowercase(Locale.US)?.contains("zip") == true

        return if (looksLikeZip) {
            parseZipStream(
                inputStream = buffered,
                nowMillis = nowMillis,
                zoneId = zoneId,
                maxUncompressedBytes = maxUncompressedBytes
            )
        } else {
            val bounded = BoundedReadInputStream(buffered, maxUncompressedBytes)
            val reader = BufferedReader(InputStreamReader(bounded, Charsets.UTF_8))
            WhatsAppExportParser.parseReader(
                reader = reader,
                nowMillis = nowMillis,
                zoneId = zoneId
            )
        }
    }

    private fun parseZipStream(
        inputStream: InputStream,
        nowMillis: Long,
        zoneId: ZoneId,
        maxUncompressedBytes: Long
    ): List<ImportedChatLine> {
        ZipInputStream(inputStream).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                val rawName = entry.name ?: continue
                if (entry.isDirectory || !isSafeChatTextEntry(rawName)) {
                    zis.closeEntry()
                    continue
                }

                // Read only the chat .txt entry; do not extract media or close underlying ZipInputStream
                val nonClosingStream = object : FilterInputStream(zis) {
                    override fun close() {
                        // Leave ZipInputStream intact for outer use block
                    }
                }
                val bounded = BoundedReadInputStream(nonClosingStream, maxUncompressedBytes)
                val reader = BufferedReader(InputStreamReader(bounded, Charsets.UTF_8))
                val parsed = WhatsAppExportParser.parseReader(
                    reader = reader,
                    nowMillis = nowMillis,
                    zoneId = zoneId
                )
                zis.closeEntry()
                return parsed
            }
        }
        throw UnsupportedExportException("No WhatsApp .txt chat file was found inside this archive.")
    }

    private fun isSafeChatTextEntry(entryName: String): Boolean {
        if (entryName.contains("..")) return false
        val normalized = entryName.replace('\\', '/')
        if (normalized.startsWith("/") || normalized.startsWith("__MACOSX/", ignoreCase = true)) {
            return false
        }
        val baseName = normalized.substringAfterLast('/')
        if (baseName.startsWith("._")) return false
        return baseName.endsWith(".txt", ignoreCase = true)
    }

    private fun peekZipMagicBytes(buffered: BufferedInputStream): Boolean {
        if (!buffered.markSupported()) return false
        buffered.mark(4)
        val header = ByteArray(4)
        val count = buffered.read(header)
        buffered.reset()
        if (count < 4) return false
        return header[0] == 0x50.toByte() &&
            header[1] == 0x4B.toByte() &&
            (header[2] == 0x03.toByte() || header[2] == 0x05.toByte()) &&
            (header[3] == 0x04.toByte() || header[3] == 0x06.toByte())
    }

    private class BoundedReadInputStream(
        delegate: InputStream,
        private val maxBytes: Long
    ) : FilterInputStream(delegate) {
        private var totalRead = 0L

        override fun read(): Int {
            val b = super.read()
            if (b != -1) recordBytes(1)
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) recordBytes(n.toLong())
            return n
        }

        private fun recordBytes(count: Long) {
            totalRead += count
            if (totalRead > maxBytes) {
                throw ImportSizeLimitException("Chat export exceeds the 25 MB safety limit.")
            }
        }
    }
}
