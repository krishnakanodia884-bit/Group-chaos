package com.groupchaos.app.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultExtractorTest {

    @Test
    fun extractsMultipleUrlsAndStripsTrailingPunctuationAndNormalizesWww() {
        val text = "Form: (www.forms.gle/demo123), notes at https://portal.example.edu/dbms/manual.pdf! " +
            "Also wiki: https://en.wikipedia.org/wiki/SQL_(language)."

        val items = VaultExtractor.extract(text)

        assertEquals(
            listOf(
                ExtractedVaultItem(VaultItemType.LINK, "https://www.forms.gle/demo123"),
                ExtractedVaultItem(VaultItemType.LINK, "https://portal.example.edu/dbms/manual.pdf"),
                ExtractedVaultItem(VaultItemType.LINK, "https://en.wikipedia.org/wiki/SQL_(language)")
            ),
            items
        )
    }

    @Test
    fun extractsDocumentsAndExportAttachedLinesWithoutDoubleCountingUrlPdfs() {
        val msgWithFile = "Check Unit4_Notes.pdf and Lab_Slides.pptx before quiz."
        assertEquals(
            listOf(
                ExtractedVaultItem(VaultItemType.FILE, "Unit4_Notes.pdf"),
                ExtractedVaultItem(VaultItemType.FILE, "Lab_Slides.pptx")
            ),
            VaultExtractor.extract(msgWithFile)
        )

        val exportAttachedDoc = "DBMS Lab Manual v4.pdf (file attached)"
        assertEquals(
            listOf(ExtractedVaultItem(VaultItemType.FILE, "DBMS Lab Manual v4.pdf")),
            VaultExtractor.extract(exportAttachedDoc)
        )

        val docPlaceholder = "\uD83D\uDCC4 Document"
        assertEquals(
            listOf(ExtractedVaultItem(VaultItemType.FILE, "Document")),
            VaultExtractor.extract(docPlaceholder)
        )
    }

    @Test
    fun extractsPhotoNoticeWithoutCaptionAndHandlesAttachedImageFiles() {
        val captionedPhoto = "\uD83D\uDCF7 Kal ka DBMS timetable dekh lo sab log"
        assertEquals(
            listOf(ExtractedVaultItem(VaultItemType.PHOTO, "Photo")),
            VaultExtractor.extract(captionedPhoto)
        )

        val barePhoto = "\uD83D\uDCF7 Photo"
        assertEquals(
            listOf(ExtractedVaultItem(VaultItemType.PHOTO, "Photo")),
            VaultExtractor.extract(barePhoto)
        )

        val attachedImage = "IMG-20261224-WA0001.jpg (file attached)"
        assertEquals(
            listOf(ExtractedVaultItem(VaultItemType.PHOTO, "IMG-20261224-WA0001.jpg")),
            VaultExtractor.extract(attachedImage)
        )

        // Normal prose mentioning 'photo' without notice or file is ignored
        assertTrue(VaultExtractor.extract("Everyone smile for the class photo tomorrow").isEmpty())
    }

    @Test
    fun extractsMixedUrlFileAndMidMessageCameraPhotoWithoutCaption() {
        val text = "Notes at https://drive.example.edu/cs-unit1 and exam.pdf and \uD83D\uDCF7 Timetable"

        val items = VaultExtractor.extract(text)

        assertEquals(
            listOf(
                ExtractedVaultItem(VaultItemType.LINK, "https://drive.example.edu/cs-unit1"),
                ExtractedVaultItem(VaultItemType.FILE, "exam.pdf"),
                ExtractedVaultItem(VaultItemType.PHOTO, "Photo")
            ),
            items
        )
        assertFalse(items.any { it.value.contains("Timetable") })
    }

    @Test
    fun validatesHttpAndHttpsUrlsStrictlyAndBlocksUnsafeSchemes() {
        assertTrue(VaultExtractor.isSafeHttpUrl("https://forms.gle/abc"))
        assertTrue(VaultExtractor.isSafeHttpUrl("http://192.168.1.5:8080/notes"))

        listOf(
            "javascript:alert(1)",
            "file:///etc/passwd",
            "content://com.whatsapp.provider/media/1",
            "intent://scan/#Intent;scheme=zxing;end",
            "data:text/html,<script>alert(1)</script>",
            "tel:+919876543210",
            "https://",
            ""
        ).forEach { unsafe ->
            assertFalse("Expected unsafe URL blocked: $unsafe", VaultExtractor.isSafeHttpUrl(unsafe))
        }
    }
}
