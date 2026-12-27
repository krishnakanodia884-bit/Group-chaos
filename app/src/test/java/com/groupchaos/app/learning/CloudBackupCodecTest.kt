package com.groupchaos.app.learning

import android.app.Application
import com.groupchaos.app.privacy.BackupSettingsSnapshot
import com.groupchaos.app.privacy.BackupWatchWordRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class CloudBackupCodecTest {
    @Test fun blocksLikelyContactDetailsAndLinks() {
        assertTrue(CloudBackupCodec.canUploadWord("deadline"))
        assertFalse(CloudBackupCodec.canUploadWord("+91 98765 43210"))
        assertFalse(CloudBackupCodec.canUploadWord("name@example.org"))
        assertFalse(CloudBackupCodec.canUploadWord("https://example.org"))
        assertFalse(CloudBackupCodec.canUploadWord("example.org"))
    }
    @Test fun serializesOnlyExplicitSettingsAndWatchWords() {
        val input = listOf(BackupWatchWordRecord("deadline", "deadline", true, false, 123))
        val payload = CloudBackupCodec.encode(BackupSettingsSnapshot("dark", true, true), input)
        assertEquals(setOf("version", "theme", "hideWidgetDetails", "words"), payload.keys().asSequence().toSet())
        assertEquals(setOf("word", "normalized", "enabled", "starter"), payload.getJSONArray("words").getJSONObject(0).keys().asSequence().toSet())
        assertFalse(payload.has("groups"))
        assertFalse(payload.has("messages"))
        val decoded = CloudBackupCodec.decode(payload)
        assertEquals("dark", decoded.theme)
        assertEquals(true, decoded.hideWidgetDetails)
        assertEquals("deadline", decoded.words.single().word)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsUnknownVersion() {
        CloudBackupCodec.decode(org.json.JSONObject().put("version", 99))
    }
}
