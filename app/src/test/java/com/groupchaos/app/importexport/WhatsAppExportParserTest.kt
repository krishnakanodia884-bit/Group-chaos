package com.groupchaos.app.importexport

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class WhatsAppExportParserTest {

    private val zone = ZoneId.of("Asia/Kolkata")

    @Test
    fun parsesBomUnicodeMarksNarrowSpacesMultiLine12h24hDashAndBracketFormats() {
        val nowZdt = ZonedDateTime.of(2026, 12, 25, 13, 0, 0, 0, zone)
        val nowMillis = nowZdt.toInstant().toEpochMilli()

        val raw = buildString {
            append('\uFEFF') // UTF-8 BOM
            append("18/12/26, 10:00\u202Fam - Asha: Very old message outside 72h cutoff\n")
            append("24/12/26, 9:15\u202Fpm - \u200EAarav: Lab shifted to LT-2\nBring record\nhttps://forms.gle/demo1\n")
            append("24/12/26, 9:16\u202Fpm - Rohan changed the subject to \"DBMS Section A\"\n")
            append("24/12/26, 9:17\u202Fpm - Messages and calls are end-to-end encrypted. No one outside of this chat, not even WhatsApp, can read or listen to them.\n")
            append("[25/12/26, 08:30:15] Priya: Slides uploaded_notes.pdf\n")
            append("[25/12/26, 11:05:45 AM] Kabir: Quiz tomorrow!\n")
        }

        val messages = WhatsAppExportParser.parseReader(
            reader = raw.reader(),
            nowMillis = nowMillis,
            zoneId = zone
        )

        assertEquals(3, messages.size)

        assertEquals("Aarav", messages[0].sender)
        assertEquals("Lab shifted to LT-2\nBring record\nhttps://forms.gle/demo1", messages[0].text)
        assertEquals(
            LocalDateTime.of(2026, 12, 24, 21, 15).atZone(zone).toInstant().toEpochMilli(),
            messages[0].messageTime
        )

        assertEquals("Priya", messages[1].sender)
        assertEquals("Slides uploaded_notes.pdf", messages[1].text)
        assertEquals(
            LocalDateTime.of(2026, 12, 25, 8, 30, 15).atZone(zone).toInstant().toEpochMilli(),
            messages[1].messageTime
        )

        assertEquals("Kabir", messages[2].sender)
        assertEquals("Quiz tomorrow!", messages[2].text)
        assertEquals(
            LocalDateTime.of(2026, 12, 25, 11, 5, 45).atZone(zone).toInstant().toEpochMilli(),
            messages[2].messageTime
        )
    }

    @Test
    fun autoDetectsMmDdWhenUnambiguousAndDefaultsToDdMmWhenAmbiguous() {
        val usNow = ZonedDateTime.of(2026, 3, 18, 12, 0, 0, 0, zone).toInstant().toEpochMilli()
        val usExport = """
            03/17/26, 2:00 pm - Sam: Lecture moved to Room 203
            03/18/26, 9:30 am - Sam: Check quiz link
        """.trimIndent()

        val usParsed = WhatsAppExportParser.parseReader(usExport.reader(), usNow, zone)
        assertEquals(2, usParsed.size)
        assertEquals(
            LocalDateTime.of(2026, 3, 17, 14, 0).atZone(zone).toInstant().toEpochMilli(),
            usParsed[0].messageTime
        )

        // All numeric parts <= 12 -> defaults to DD/MM (Indian locale): 05/04/26 = 5 April 2026
        val inNow = ZonedDateTime.of(2026, 4, 6, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        val ambiguousExport = """
            04/04/26, 11:00 am - Neha: Timetable PDF shared
            05/04/26, 09:00 am - Neha: Lab starts at 10am
        """.trimIndent()

        val inParsed = WhatsAppExportParser.parseReader(ambiguousExport.reader(), inNow, zone)
        assertEquals(2, inParsed.size)
        assertEquals(
            LocalDateTime.of(2026, 4, 5, 9, 0).atZone(zone).toInstant().toEpochMilli(),
            inParsed[1].messageTime
        )
    }

    @Test
    fun zipReaderExtractsOnlyChatTxtSkipsMediaAndEnforces25MbCap() {
        val nowZdt = ZonedDateTime.of(2026, 12, 25, 13, 0, 0, 0, zone)
        val nowMillis = nowZdt.toInstant().toEpochMilli()
        val ts = nowZdt.minusHours(2).format(DateTimeFormatter.ofPattern("dd/MM/yy, h:mm a", Locale.US))

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry("IMG-20261225-WA0001.jpg"))
            zos.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0x00, 0x01))
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("__MACOSX/._WhatsApp Chat with Demo OS.txt"))
            zos.write("junk metadata".toByteArray())
            zos.closeEntry()

            zos.putNextEntry(ZipEntry("WhatsApp Chat with Demo OS.txt"))
            zos.write("$ts - Asha: IMG-20261225-WA0001.jpg (file attached)\n".toByteArray(Charsets.UTF_8))
            zos.closeEntry()
        }

        val parsed = ChatExportStreamReader.parseStream(
            inputStream = ByteArrayInputStream(baos.toByteArray()),
            displayName = "WhatsApp Chat with Demo OS.zip",
            mimeType = "application/zip",
            nowMillis = nowMillis,
            zoneId = zone
        )
        assertEquals(1, parsed.size)
        assertEquals("IMG-20261225-WA0001.jpg (file attached)", parsed[0].text)

        // Zip bomb guard: exceed cap (custom small cap test) -> throws ImportSizeLimitException
        val overLimitBaos = ByteArrayOutputStream()
        ZipOutputStream(overLimitBaos).use { zos ->
            zos.putNextEntry(ZipEntry("WhatsApp Chat with Big.txt"))
            zos.write(ByteArray(2048) { 'a'.code.toByte() })
            zos.closeEntry()
        }
        var caughtSizeLimit = false
        try {
            ChatExportStreamReader.parseStream(
                inputStream = ByteArrayInputStream(overLimitBaos.toByteArray()),
                displayName = "big.zip",
                mimeType = "application/zip",
                nowMillis = nowMillis,
                zoneId = zone,
                maxUncompressedBytes = 1024L
            )
        } catch (_: ImportSizeLimitException) {
            caughtSizeLimit = true
        }
        assertTrue(caughtSizeLimit)
    }

    @Test
    fun extractsSuggestedGroupNameFromExportFilename() {
        assertEquals(
            "CS301 DBMS Lab",
            WhatsAppExportParser.extractSuggestedGroupName("WhatsApp Chat with CS301 DBMS Lab.zip")
        )
        assertEquals(
            "B.Tech Sem 6",
            WhatsAppExportParser.extractSuggestedGroupName("WhatsApp Chat with B.Tech Sem 6 (1).txt")
        )
        assertNull(WhatsAppExportParser.extractSuggestedGroupName("random_notes.txt"))
    }
}
