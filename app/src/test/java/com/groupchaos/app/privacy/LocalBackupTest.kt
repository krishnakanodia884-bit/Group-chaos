package com.groupchaos.app.privacy

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.groupchaos.app.cards.CardConfidence
import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.ContextFeedbackEntity
import com.groupchaos.app.data.db.ContextLinkEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.importexport.ImportedChatLine
import com.groupchaos.app.parser.ParsedChatMessage
import com.groupchaos.app.vault.VaultItemType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LocalBackupTest {

    private lateinit var database: AppDatabase
    private lateinit var repository: MessageRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = MessageRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun backupRoundTripRestoresCardsVaultSettingsAndDeletedSuppressionWithoutMessages() = runBlocking {
        val now = 1_780_000_000_000L
        val db = database

        // Register group (starts off by default), watch it, tag subject, then capture message + vault + card.
        repository.processParsedMessages(
            listOf(
                ParsedChatMessage(
                    packageName = "com.whatsapp",
                    groupName = "CS301 Algorithms",
                    sender = "CR",
                    text = "Initial notice",
                    messageTime = now
                )
            ),
            capturedAt = now
        )
        val group = repository.observeAllGroups().first().single()
        repository.setGroupWatched(group.id, true)
        repository.updateGroupSubject(group.id, "Algo")

        // Re-capture after watching so card, vault item, and raw message are stored.
        val capturedCount = repository.processParsedMessages(
            listOf(
                ParsedChatMessage(
                    packageName = "com.whatsapp",
                    groupName = "CS301 Algorithms",
                    sender = "Prof",
                    text = "Algo quiz today 11:00 AM in LH 2 slides https://example.edu/algo",
                    messageTime = now + 5_000L
                )
            ),
            capturedAt = now + 5_000L
        )
        assertEquals(1, capturedCount)
        repository.addWatchWord("midsem")
        val approvedSender = repository.approveTrustedSender(
            groupId = group.id,
            groupName = group.groupName,
            senderName = "~CR   Aarav",
            createdAt = now + 6_000L
        )
        assertTrue(approvedSender != null)

        val cards = repository.observeCardsWithHistory().first()
        assertEquals(1, cards.size)
        val cardId = cards.single().card.id
        repository.confirmCard(cardId)

        // Add one deleted vault key by importing a link and deleting it.
        repository.importChatLines(
            groupId = group.id,
            lines = listOf(
                ImportedChatLine(
                    sender = "TA",
                    text = "Backup sheet https://example.edu/deleted-sheet",
                    messageTime = now + 10_000L
                )
            ),
            importedAt = now + 11_000L
        )
        val vaultBeforeDelete = repository.observeVaultItems().first()
        val deletedItem = vaultBeforeDelete.first { it.value.contains("deleted-sheet") }
        repository.deleteVaultItem(deletedItem.id)

        val settings = BackupSettingsSnapshot(
            themeModeKey = "dark",
            widgetHideDetails = true,
            communityKeywordsEnabled = false
        )
        val snapshot = repository.exportBackup(settings = settings, nowMillis = now + 20_000L)
        val json = LocalBackupCodec.encodeToJson(snapshot)

        // Privacy check: raw messages table must not be exported.
        assertFalse(json.contains("\"messages\""))

        // Wipe local DB cleanly, then restore from JSON.
        repository.deleteAllData()
        assertEquals(0, repository.observeAllGroups().first().size)
        assertEquals(0, repository.observeCardsWithHistory().first().size)
        assertEquals(0, repository.observeVaultItems().first().size)

        val decoded = LocalBackupCodec.decodeFromJson(json)
        val summary = repository.restoreBackup(decoded)
        assertEquals(1, summary.groupsRestored)
        assertEquals(1, summary.cardsRestored)
        assertEquals(1, summary.trustedSendersRestored)
        assertTrue(summary.vaultItemsRestored >= 1)
        assertTrue(summary.watchWordsRestored >= 1)
        assertEquals(settings, decoded.settings)

        val restoredTrusted = repository.observeTrustedSenders().first().single()
        assertEquals("CR Aarav", restoredTrusted.senderName)
        assertEquals("cr aarav", restoredTrusted.normalizedSender)

        val restoredGroup = repository.observeAllGroups().first().single()
        assertTrue(restoredGroup.isWatched)
        assertEquals("Algo", restoredGroup.subject)

        // Verify restored trusted sender preserves terse follow-up even with push '~' prefix.
        repository.processParsedMessages(
            listOf(
                ParsedChatMessage(
                    packageName = "com.whatsapp",
                    groupName = "CS301 Algorithms",
                    sender = "~CR  Aarav",
                    text = "ok noted",
                    messageTime = now + 25_000L
                )
            ),
            capturedAt = now + 25_000L
        )
        val restoredMessages = repository.observeGroupsWithMessages().first().single()
        assertTrue(restoredMessages.visibleMessages.any { it.text == "ok noted" && !it.isNoise })

        val restoredCards = repository.observeCardsWithHistory().first()
        assertEquals(1, restoredCards.size)
        assertTrue(restoredCards.single().card.userConfirmed)
        assertEquals(CardStatus.CONFIRMED.name, restoredCards.single().card.status)

        // Verify deleted vault key stays suppressed on subsequent import.
        repository.importChatLines(
            groupId = restoredGroup.id,
            lines = listOf(
                ImportedChatLine(
                    sender = "TA",
                    text = "Backup sheet https://example.edu/deleted-sheet",
                    messageTime = now + 10_000L
                )
            ),
            importedAt = now + 30_000L
        )
        val vaultAfterReimport = repository.observeVaultItems().first()
        assertFalse(vaultAfterReimport.any { it.value.contains("deleted-sheet") })

        // Restoring the same backup twice must remain idempotent.
        val secondRestore = repository.restoreBackup(decoded)
        assertEquals(0, secondRestore.cardsRestored)
        assertEquals(0, secondRestore.vaultItemsRestored)
        assertEquals(0, secondRestore.trustedSendersRestored)
        assertEquals(1, repository.observeCardsWithHistory().first().size)
    }

    @Test
    fun decodeSupportsV1BackupWithoutTrustedSendersField() {
        val snapshot = LocalBackupCodec.encodeToJson(
            com.groupchaos.app.privacy.LocalBackupSnapshot(
                schemaVersion = com.groupchaos.app.privacy.LocalBackupSnapshot.CURRENT_SCHEMA_VERSION,
                exportedAt = 1_770_000_000_000L,
                settings = BackupSettingsSnapshot("system", false, false),
                groups = emptyList(),
                watchWords = listOf(
                    com.groupchaos.app.privacy.BackupWatchWordRecord(
                        word = "midsem",
                        normalizedWord = "midsem",
                        isEnabled = true,
                        isStarter = false,
                        createdAt = 1_770_000_000_000L
                    )
                ),
                vaultItems = emptyList(),
                deletedVaultKeys = emptyList(),
                scheduleCards = emptyList(),
                contextLinks = emptyList(),
                contextFeedback = emptyList(),
                trustedSenders = emptyList()
            )
        )
        val withoutTrustedField = org.json.JSONObject(snapshot).apply {
            remove("trustedSenders")
        }.toString()
        val decoded = LocalBackupCodec.decodeFromJson(withoutTrustedField)
        assertTrue(decoded.trustedSenders.isEmpty())
        assertEquals(listOf("midsem"), decoded.watchWords.map { it.word })
    }

    @Test(expected = IllegalArgumentException::class)
    fun decodeRejectsCorruptedOrUnsupportedBackupJson() {
        LocalBackupCodec.decodeFromJson("""{"schemaVersion":99,"groups":[]}""")
    }
}
