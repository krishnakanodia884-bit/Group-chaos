package com.groupchaos.app.filter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoiseFilterTest {

    @Test
    fun hidesEnglishAndHinglishGreetingsAndStretchedVariants() {
        val samples = listOf(
            "hi",
            "hiiiii",
            "Helloooo everyone",
            "gm",
            "Good morninggg sir",
            "gn",
            "hey guys",
            "Hi ☀️"
        )
        for (sample in samples) {
            val res = NoiseFilter.evaluate(sample)
            assertTrue("Expected greeting noise for: $sample", res.isNoise)
            assertEquals("Wrong reason for: $sample", NoiseReason.GREETING, res.reason)
        }
    }

    @Test
    fun hidesEnglishAndHinglishAcknowledgementsAndLaughter() {
        val samples = listOf(
            "ok",
            "okkk",
            "okay bhai",
            "hmmmm",
            "hahaha",
            "thxxx",
            "haaaa",
            "goooood", // wait -> check good isn't needed solo; ok, ty, wc, noted, done, thik hai
            "theeeek hai",
            "accha ji",
            "achha ok",
            "ji sir",
            "ji mam",
            "sahi hai",
            "badhiya",
            "mast",
            "noted",
            "done",
            "lol",
            "lmao",
            "xd",
            "ty",
            "wc",
            "hbd",
            "Ok 👍",
            "Thanks 🙏"
        ).filterNot { it == "goooood" }

        for (sample in samples) {
            val res = NoiseFilter.evaluate(sample)
            assertTrue("Expected acknowledgement noise for: $sample", res.isNoise)
            assertEquals("Wrong reason for: $sample", NoiseReason.ACKNOWLEDGEMENT, res.reason)
        }
    }

    @Test
    fun hidesPureEmojiIncludingZwjSkinToneAndKeycapButPreservesPlainNumbers() {
        val emojiSamples = listOf(
            "👍",
            "👍🏽",
            "🙏🏻🙏🏻",
            "👩🏽‍🏫",
            "👨‍💻🔥",
            "🇮🇳",
            "1️⃣2️⃣",
            "...",
            "   ?!  "
        )
        for (sample in emojiSamples) {
            val res = NoiseFilter.evaluate(sample)
            assertTrue("Expected emoji-only noise for: $sample", res.isNoise)
            assertEquals("Wrong reason for: $sample", NoiseReason.EMOJI_ONLY, res.reason)
        }

        // Plain room/number text without keycap combining mark is NOT emoji-only
        assertFalse(NoiseFilter.evaluate("204").isNoise)
    }

    @Test
    fun hidesStickerMediaDeletedAndSystemNotices() {
        listOf(
            "Sticker",
            "\uD83D\uDC9F Sticker",
            "\uD83D\uDDBC\uFE0F Sticker",
            "\uD83D\uDC9F 2 stickers",
            "GIF",
            "\uD83C\uDFAC GIF",
            "<Media omitted>",
            "This message was deleted",
            "\uD83D\uDEAB This message was deleted",
            "You deleted this message"
        ).forEach { sample ->
            val res = NoiseFilter.evaluate(sample)
            assertTrue("Expected sticker/media noise for: $sample", res.isNoise)
            assertEquals(NoiseReason.STICKER_MEDIA, res.reason)
        }

        // Real sentences mentioning stickers are NOT hidden
        assertFalse(NoiseFilter.evaluate("Please bring the lab sticker sheet").isNoise)

        listOf(
            "Aarav joined using this group's invite link",
            "Rohan added Priya",
            "Kabir left",
            "Aarav changed the subject",
            "Messages and calls are end-to-end encrypted."
        ).forEach { sample ->
            val res = NoiseFilter.evaluate(sample)
            assertTrue("Expected system notice noise for: $sample", res.isNoise)
            assertEquals(NoiseReason.SYSTEM_NOTICE, res.reason)
        }
    }

    @Test
    fun keepsNormalMessagesContainingAddedOrRemovedWhenUnsure() {
        val keepMessages = listOf(
            "Sir added new syllabus",
            "Ma'am added assignment questions",
            "Prof removed old timetable",
            "I removed the extra slide",
            "Rahul added two topics",
            "Did anyone notice sir added marks?",
            "They added another batch for lab"
        )
        for (sample in keepMessages) {
            val res = NoiseFilter.evaluate(sample)
            assertFalse("Must NOT hide normal message: $sample (was ${res.reason})", res.isNoise)
            assertNull(res.reason)
        }

        // Genuine WhatsApp system notices for added/removed remain detected
        listOf(
            "You added Priya",
            "You were added",
            "Rohan added +91 98765 43210",
            "Aarav removed Kabir",
            "Rohan added Priya"
        ).forEach { sys ->
            val res = NoiseFilter.evaluate(sys)
            assertTrue("Expected system notice for: $sys", res.isNoise)
            assertEquals(NoiseReason.SYSTEM_NOTICE, res.reason)
        }
    }

    @Test
    fun preservesEveryHardSignalEvenWithFillerOrSystemWords() {
        val signals = listOf(
            // 1. URLs & domain-like links
            "Ok check https://portal.example.edu/dbms",
            "Please fill www.forms.gle/demo123",
            "Join forms.gle/abc99",
            "Link: meet.google.com/abc-defg-hij",
            "zoom.us/j/123456",
            "drive.google.com/file/d/demo",
            "classroom.google.com",
            // 2. Time & relative schedule cues (English & Hinglish)
            "Ok 3pm",
            "Done 3:30",
            "Ok 14:00",
            "Haan 2 baje",
            "Ok aaj",
            "Thik hai kal",
            "Parso",
            "Ok today",
            "Tomorrow",
            "Friday",
            // 3. Dates
            "12/03",
            "12-03-26",
            "15th",
            "24 Dec",
            "March 5",
            // 4. Venues & rooms
            "LH1",
            "Ok LH-2",
            "LT-1",
            "CR-104",
            "Room 203",
            "Lab 3",
            "Audi",
            "Seminar Hall",
            "Block A",
            // 5. Files & document notices
            "notes.pdf",
            "slides.pptx",
            "assignment.docx",
            "marks.xlsx",
            "code.zip",
            "Document",
            // 7. Length safeguard (> 6 words or > 40 non-emoji chars)
            "Ok bhai please ask everyone in the second bench to bring lab record"
        )

        for (msg in signals) {
            val res = NoiseFilter.evaluate(msg)
            assertFalse("Expected hard signal preserved for: $msg (got ${res.reason})", res.isNoise)
            assertNull(res.reason)
        }
    }

    @Test
    fun watchWordsOverrideFillerAndRespectWordBoundaries() {
        // Watch word "ai" preserves "ok ai" but does NOT match "said", "hai", or "wait"
        val words = setOf("ai", "dbms quiz")

        val preservedShort = NoiseFilter.evaluate("ok ai", watchWords = words)
        assertFalse(preservedShort.isNoise)

        val preservedPhrase = NoiseFilter.evaluate("ok dbms quiz", watchWords = words)
        assertFalse(preservedPhrase.isNoise)

        val haiMessage = NoiseFilter.evaluate("thik hai", watchWords = words)
        assertTrue("Watch word 'ai' must not false-match 'hai'", haiMessage.isNoise)
    }
}
