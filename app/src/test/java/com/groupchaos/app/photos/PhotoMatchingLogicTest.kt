package com.groupchaos.app.photos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoMatchingLogicTest {

    @Test
    fun findsClosestWhatsAppImageNearNoticeTimeAndPrefersReceivedFolder() {
        val noticeTime = 1_700_000_000_000L

        val candidates = listOf(
            MediaPhotoCandidate(
                contentUri = "content://media/external/images/media/1",
                displayName = "IMG-20261225-WA0001.jpg",
                folderPath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Sent/",
                timestampMillis = noticeTime - 2_000L
            ),
            MediaPhotoCandidate(
                contentUri = "content://media/external/images/media/2",
                displayName = "IMG-20261225-WA0002.jpg",
                folderPath = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/",
                timestampMillis = noticeTime + 8_000L
            ),
            MediaPhotoCandidate(
                contentUri = "content://media/external/images/media/3",
                displayName = "DSC_0010.jpg",
                folderPath = "DCIM/Camera/",
                timestampMillis = noticeTime
            )
        )

        val match = PhotoTimeMatcher.findBestMatch(
            noticeTimestamp = noticeTime,
            candidates = candidates
        )
        assertEquals("content://media/external/images/media/2", match?.contentUri)

        // Outside window (> 5 minutes) returns null
        val stale = listOf(
            MediaPhotoCandidate(
                contentUri = "content://media/external/images/media/9",
                displayName = "IMG-old.jpg",
                folderPath = "WhatsApp/Media/WhatsApp Images/",
                timestampMillis = noticeTime - 6 * 60_000L
            )
        )
        assertNull(PhotoTimeMatcher.findBestMatch(noticeTime, stale))
    }

    @Test
    fun resolvesMediaStoreTimestampSafelyAcrossDateTakenAndSeconds() {
        assertEquals(1_700_000_123_000L, PhotoTimeMatcher.resolveTimestampMillis(dateTaken = 1_700_000_123_000L, dateAddedSec = 1_700_000_000L, dateModifiedSec = 0L))
        assertEquals(1_700_000_456_000L, PhotoTimeMatcher.resolveTimestampMillis(dateTaken = 0L, dateAddedSec = 1_700_000_456L, dateModifiedSec = 0L))
        assertEquals(1_700_000_789_000L, PhotoTimeMatcher.resolveTimestampMillis(dateTaken = 0L, dateAddedSec = 0L, dateModifiedSec = 1_700_000_789L))
    }

    @Test
    fun flagsTimetableSyllabusAndExamTextWithoutFalseMatchesOnCasualPhotos() {
        assertEquals(
            listOf(OcrAcademicFlag.TIMETABLE),
            PhotoOcrClassifier.classify("CS Semester IV Timetable\nMonday 9:00 AM LT-2")
        )
        assertEquals(
            listOf(OcrAcademicFlag.SYLLABUS),
            PhotoOcrClassifier.classify("DBMS Syllabus\nUnit 1: ER Model & SQL")
        )
        assertEquals(
            listOf(OcrAcademicFlag.EXAM),
            PhotoOcrClassifier.classify("Midsem Date Sheet 2026\nSeating Plan Block B")
        )
        assertEquals(
            listOf(OcrAcademicFlag.TIMETABLE, OcrAcademicFlag.EXAM),
            PhotoOcrClassifier.classify("Endsem Exam Timetable — Check dates")
        )
        assertTrue(PhotoOcrClassifier.classify("Happy birthday Rohan, cake at 6!").isEmpty())
        assertTrue(PhotoOcrClassifier.classify("   ").isEmpty())
    }
}
