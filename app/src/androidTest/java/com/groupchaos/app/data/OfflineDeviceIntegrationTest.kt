package com.groupchaos.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.importexport.ImportedChatLine
import com.groupchaos.app.parser.ParsedChatMessage
import com.groupchaos.app.privacy.BackupSettingsSnapshot
import com.groupchaos.app.privacy.LocalBackupCodec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Exercises real Android SQLite with synthetic data in memory, never the user's database. */
@RunWith(AndroidJUnit4::class)
class OfflineDeviceIntegrationTest {
    @Test
    fun captureImportDeletionAndPrivateBackupRoundTrip() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        val restoredDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val source = MessageRepository(sourceDb)
            val now = System.currentTimeMillis()
            fun message(sender: String, text: String, time: Long) =
                ParsedChatMessage("com.whatsapp", "Synthetic course", sender, text, time)
            source.processNotificationBatch(listOf(message("Teacher", "setup", now - 1000)), now - 1000, true)
            val group = source.observeAllGroups().first().single()
            source.setGroupWatched(group.id, true)
            source.addWatchWord("cancelled", now)
            val captured = source.processNotificationBatch(
                listOf(message("Asha", "Quiz cancelled https://example.org/test", now)), now, true
            )
            assertEquals(1, captured.insertedCount)
            assertEquals(1, captured.pendingAlerts.size)

            val lines = listOf(
                ImportedChatLine("Asha", "Quiz cancelled https://example.org/test", (now / 60_000) * 60_000),
                ImportedChatLine("Sam", "Slides demo.pdf", (now / 60_000) * 60_000 + 180_000)
            )
            val first = source.importChatLines(group.id, lines, now + 200_000)
            assertEquals(1, first.importedCount)
            assertEquals(1, first.duplicatesSkipped)
            val second = source.importChatLines(group.id, lines, now + 201_000)
            assertEquals(0, second.importedCount)
            assertEquals(2, second.duplicatesSkipped)
            val deleted = source.observeVaultItems().first().first { it.value.contains("demo.pdf") }
            source.deleteVaultItem(deleted.id)
            source.importChatLines(group.id, lines, now + 202_000)
            assertFalse(source.observeVaultItems().first().any { it.value.contains("demo.pdf") })

            val backup = source.exportBackup(BackupSettingsSnapshot("system", true, false))
            val encoded = LocalBackupCodec.encodeToJson(backup)
            assertFalse(org.json.JSONObject(encoded).has("messages"))
            val restored = MessageRepository(restoredDb)
            restored.restoreBackup(LocalBackupCodec.decodeFromJson(encoded))
            assertTrue(restored.observeWatchWords().first().any { it.word == "cancelled" })
            assertEquals(1, restored.observeVaultItems().first().size)
            assertTrue(restoredDb.messageDao().getAll().isEmpty())
        } finally {
            sourceDb.close()
            restoredDb.close()
        }
    }
}
