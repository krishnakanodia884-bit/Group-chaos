package com.groupchaos.app.data.db

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.groupchaos.app.alerts.KeywordMatcher
import com.groupchaos.app.cards.CardConfidence
import com.groupchaos.app.cards.CardExcerptFormatter
import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.MessageHasher
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.WatchWordWriteResult
import com.groupchaos.app.filter.NoiseReason
import com.groupchaos.app.importexport.ImportedChatLine
import com.groupchaos.app.parser.ParsedChatMessage
import com.groupchaos.app.photos.OcrAcademicFlag
import com.groupchaos.app.photos.PhotoMatchStatus
import com.groupchaos.app.vault.VaultItemType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AppDatabaseMigrationTest {

    // Workaround for Room 2.8 SupportSQLiteDriver on Windows where Robolectric's getDatabasePath()
    // returns backslashes while SupportSQLiteDriver.open() compares substringAfterLast('/').
    private val windowsSafeFactory = SupportSQLiteOpenHelper.Factory { configuration ->
        val delegate = FrameworkSQLiteOpenHelperFactory().create(configuration)
        object : SupportSQLiteOpenHelper by delegate {
            override val databaseName: String?
                get() = configuration.name?.let {
                    configuration.context.getDatabasePath(it).path
                } ?: delegate.databaseName
        }
    }

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        windowsSafeFactory
    )

    @Test
    fun migrate10To11PreservesMessagesAndDefaultsImportance() {
        val name = "migration-10-11-test"
        helper.createDatabase(name, 10).use { db ->
            db.execSQL("INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_detected_at) VALUES (1, 'com.whatsapp', 'Example', '', 1, 1)")
            db.execSQL("INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash) VALUES (1, 1, 'com.whatsapp', 'Example', 'Test', 'hello', 1, 1, 'testhash')")
        }
        helper.runMigrationsAndValidate(name, 11, true, AppDatabase.MIGRATION_10_11).use { db ->
            db.query("SELECT text, importance FROM messages WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("hello", c.getString(0))
                assertEquals(0, c.getInt(1))
            }
        }
    }

    @Test
    fun migrate1To5PreservesPhase1RowsAcrossAllUpgrades() {
        val dbName = "migration-1-to-5-test.db"

        helper.createDatabase(dbName, 1).use { v1Db ->
            v1Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_detected_at)
                VALUES (1, 'com.whatsapp', 'Demo DBMS Lab', 'DBMS', 1, 1700000500000, 1700000500000)
                """.trimIndent()
            )
            v1Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_detected_at)
                VALUES (2, 'com.whatsapp', 'Demo Hostel Mess', '', 0, NULL, 1700000600000)
                """.trimIndent()
            )
            v1Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash)
                VALUES (10, 1, 'com.whatsapp', 'Demo DBMS Lab', 'Asha', 'Notes: https://portal.example.edu/dbms.pdf', 1700000400000, 1700000500000, 'hash_demo_1')
                """.trimIndent()
            )
            v1Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash)
                VALUES (11, 1, 'com.whatsapp', 'Demo DBMS Lab', 'Rohan', 'okkk', 1700000450000, 1700000500000, 'hash_demo_2')
                """.trimIndent()
            )
        }

        val migratedDb = helper.runMigrationsAndValidate(
            dbName,
            10,
            true,
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
            AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6,
            AppDatabase.MIGRATION_6_7,
            AppDatabase.MIGRATION_7_8,
            AppDatabase.MIGRATION_8_9,
            AppDatabase.MIGRATION_9_10
        )
        migratedDb.close()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6,
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8,
                AppDatabase.MIGRATION_8_9,
                AppDatabase.MIGRATION_9_10,
                AppDatabase.MIGRATION_10_11,
                AppDatabase.MIGRATION_11_12,
                AppDatabase.MIGRATION_12_13,
                AppDatabase.MIGRATION_13_14
            )
            .allowMainThreadQueries()
            .build()

        try {
            runBlocking {
                val groups = roomDb.groupDao().observeAll().first()
                assertEquals(2, groups.size)

                val dbms = groups.first { it.groupName == "Demo DBMS Lab" }
                assertEquals("DBMS", dbms.subject)
                assertTrue(dbms.isWatched)
                assertEquals(1_700_000_500_000L, dbms.lastLiveCapturedAt)

                val hostel = groups.first { it.groupName == "Demo Hostel Mess" }
                assertFalse(hostel.isWatched)
                assertNull(hostel.lastLiveCapturedAt)

                // Re-evaluation classifies noise AND backfills Vault from stored <72h links
                val repo = MessageRepository(roomDb)
                repo.reevaluateStoredMessages()
                val afterEval = roomDb.messageDao().observeAll().first()
                val noiseRow = afterEval.first { it.id == 11L }
                assertTrue(noiseRow.isNoise)
                assertEquals(NoiseReason.ACKNOWLEDGEMENT.name, noiseRow.noiseReason)

                val vault = repo.observeVaultItems().first()
                assertEquals(1, vault.size)
                assertEquals(VaultItemType.LINK.name, vault[0].type)
                assertEquals("https://portal.example.edu/dbms.pdf", vault[0].value)

                val starters = repo.observeWatchWords().first()
                assertEquals(KeywordMatcher.STARTER_WORDS.size, starters.size)
            }
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate3To4CreatesVaultTableAndPreservesV3Messages() {
        val dbName = "migration-3-to-4-test.db"
        helper.createDatabase(dbName, 3).use { v3Db ->
            v3Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_live_captured_at, last_detected_at)
                VALUES (1, 'com.whatsapp', 'Demo OS', 'OS', 1, 1700000500000, 1700000500000, 1700000500000)
                """.trimIndent()
            )
            v3Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash, is_noise, noise_reason)
                VALUES (5, 1, 'com.whatsapp', 'Demo OS', 'Priya', 'Lab_Slides.pptx uploaded', 1700000400000, 1700000500000, 'hash_v3_row', 0, NULL)
                """.trimIndent()
            )
        }

        val migrated = helper.runMigrationsAndValidate(dbName, 4, true, AppDatabase.MIGRATION_3_4)
        migrated.close()
    }

    @Test
    fun vaultSurvives72hCleanupAndGroupDisableAndDeduplicatesAndClearsOnDeleteAll() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(roomDb)
            val oldTime = 1_700_000_000_000L

            // Detect group, enable watching
            val initMsg = ParsedChatMessage(
                packageName = "com.whatsapp",
                groupName = "Demo CS Notices",
                sender = "Aarav",
                text = "Notes at https://drive.example.edu/cs-unit1 and exam.pdf and \uD83D\uDCF7 Timetable",
                messageTime = oldTime
            )
            repo.processParsedMessages(listOf(initMsg), oldTime)
            val group = repo.observeAllGroups().first().single()
            repo.setGroupWatched(group.id, true)

            assertEquals(1, repo.processParsedMessages(listOf(initMsg), oldTime))

            // Repeat same link/file with slightly different message text or notification update -> zero duplicate vault entries
            val dupUpdate = ParsedChatMessage(
                packageName = "com.whatsapp",
                groupName = "Demo CS Notices",
                sender = "Aarav",
                text = "Reminder: https://drive.example.edu/cs-unit1 exam.pdf",
                messageTime = oldTime + 10_000L
            )
            repo.processParsedMessages(listOf(dupUpdate), oldTime + 10_000L)

            val vaultAfter = repo.observeVaultItems().first()
            assertEquals(3, vaultAfter.size) // 1 LINK + 1 FILE + 1 PHOTO ("Photo", no caption stored!)
            assertTrue(vaultAfter.any { it.type == VaultItemType.PHOTO.name && it.value == "Photo" })
            assertFalse(vaultAfter.any { it.value.contains("Timetable") })

            // 72h cleanup deletes messages but Vault items stay intact
            val after72h = oldTime + TimeUnit.HOURS.toMillis(73)
            val deletedCount = repo.deleteExpiredMessages(after72h)
            assertEquals(2, deletedCount)
            assertTrue(roomDb.messageDao().observeAll().first().isEmpty())
            assertEquals(3, repo.observeVaultItems().first().size)

            // Toggling group off still keeps Vault items readable
            repo.setGroupWatched(group.id, false)
            assertEquals(3, repo.observeVaultItems().first().size)

            // Individual delete removes only that item
            val linkItem = repo.observeVaultItems().first().first { it.type == VaultItemType.LINK.name }
            repo.deleteVaultItem(linkItem.id)
            assertEquals(2, repo.observeVaultItems().first().size)

            // Delete all data wipes Vault too
            repo.deleteAllData()
            assertTrue(repo.observeVaultItems().first().isEmpty())
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate4To5CreatesWatchWordsAndSeedsStartersPreservingVault() {
        val dbName = "migration-4-to-5-test.db"
        helper.createDatabase(dbName, 4).use { v4Db ->
            v4Db.execSQL(
                """
                INSERT INTO vault_items (id, type, value, group_id, group_name, sender, timestamp, dedupe_key)
                VALUES (1, 'LINK', 'https://forms.gle/demo', 3, 'Demo Lab', 'Asha', 1700000500000, 'vault_v4_key')
                """.trimIndent()
            )
        }

        val migrated = helper.runMigrationsAndValidate(dbName, 5, true, AppDatabase.MIGRATION_4_5)
        migrated.use { db ->
            db.query("SELECT COUNT(*) FROM watch_words").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(KeywordMatcher.STARTER_WORDS.size, cursor.getInt(0))
            }
            db.query("SELECT value FROM vault_items WHERE dedupe_key = 'vault_v4_key'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("https://forms.gle/demo", cursor.getString(0))
            }
        }
    }

    @Test
    fun watchWordCrudReevaluatesHiddenMessagesAndEmitsSingleAntiSpamAlert() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(roomDb)
            val now = 1_700_000_000_000L

            assertEquals(WatchWordWriteResult.ADDED, repo.addWatchWord("  CS301 ", now))
            assertEquals(WatchWordWriteResult.DUPLICATE, repo.addWatchWord("cs301", now))
            assertEquals(WatchWordWriteResult.ADDED, repo.addWatchWord("cancelled", now))
            assertEquals(WatchWordWriteResult.ADDED, repo.addWatchWord("quiz", now))

            // Register and watch group
            val trigger = ParsedChatMessage("com.whatsapp", "Demo CS301", "CR", "setup", now)
            repo.processNotificationBatch(listOf(trigger), now, isLiveNotification = true)
            val group = repo.observeAllGroups().first().single()
            repo.setGroupWatched(group.id, true)

            // Stored noise message becomes visible when matching watch word is added later
            val fillerMsg = ParsedChatMessage("com.whatsapp", "Demo CS301", "Rohan", "ok bhai", now - 2_000L)
            repo.processNotificationBatch(listOf(fillerMsg), now, isLiveNotification = true)
            val beforeAdd = roomDb.messageDao().observeAll().first().first { it.text == "ok bhai" }
            assertTrue(beforeAdd.isNoise)

            assertEquals(WatchWordWriteResult.ADDED, repo.addWatchWord("bhai", now))
            val afterAdd = roomDb.messageDao().observeAll().first().first { it.text == "ok bhai" }
            assertFalse(afterAdd.isNoise)

            val bhaiRow = repo.observeWatchWords().first().first { it.normalizedWord == "bhai" }
            assertEquals(WatchWordWriteResult.UPDATED, repo.updateWatchWord(bhaiRow.id, "  ji "))
            assertEquals(WatchWordWriteResult.DUPLICATE, repo.updateWatchWord(bhaiRow.id, "quiz"))
            repo.setWatchWordEnabled(bhaiRow.id, false)
            assertTrue(roomDb.messageDao().observeAll().first().first { it.text == "ok bhai" }.isNoise)
            repo.setWatchWordEnabled(bhaiRow.id, true)
            repo.updateWatchWord(bhaiRow.id, "bhai")
            assertFalse(roomDb.messageDao().observeAll().first().first { it.text == "ok bhai" }.isNoise)

            repo.deleteWatchWord(bhaiRow.id)
            val afterDelete = roomDb.messageDao().observeAll().first().first { it.text == "ok bhai" }
            assertTrue(afterDelete.isNoise)

            // Single alert when multiple watch words match one live message
            val multiMatchMsg = ParsedChatMessage(
                "com.whatsapp",
                "Demo CS301",
                "Prof",
                "CS301 quiz is cancelled today",
                now - 30_000L
            )
            val firstBatch = repo.processNotificationBatch(listOf(multiMatchMsg), now, isLiveNotification = true)
            assertEquals(1, firstBatch.insertedCount)
            assertEquals(1, firstBatch.pendingAlerts.size)
            assertEquals(listOf("quiz", "cancelled", "CS301").toSet(), firstBatch.pendingAlerts.single().matchedKeywords.toSet())

            // Re-posted duplicate notification fires 0 alerts
            val duplicateBatch = repo.processNotificationBatch(listOf(multiMatchMsg), now + 5_000L, isLiveNotification = true)
            assertEquals(0, duplicateBatch.insertedCount)
            assertTrue(duplicateBatch.pendingAlerts.isEmpty())

            // Old MessagingStyle history line (>10 min) fires 0 alerts
            val oldHistory = ParsedChatMessage(
                "com.whatsapp",
                "Demo CS301",
                "Prof",
                "Old quiz notice",
                now - TimeUnit.MINUTES.toMillis(15)
            )
            val staleBatch = repo.processNotificationBatch(listOf(oldHistory), now, isLiveNotification = true)
            assertEquals(1, staleBatch.insertedCount)
            assertTrue(staleBatch.pendingAlerts.isEmpty())

            // Non-live import fires 0 alerts
            val importedMsg = ParsedChatMessage(
                "com.whatsapp",
                "Demo CS301",
                "Prof",
                "Fresh quiz imported",
                now - 10_000L
            )
            val importBatch = repo.processNotificationBatch(listOf(importedMsg), now, isLiveNotification = false)
            assertEquals(1, importBatch.insertedCount)
            assertTrue(importBatch.pendingAlerts.isEmpty())

            // Delete all data removes watch words too
            repo.deleteAllData()
            assertTrue(repo.observeWatchWords().first().isEmpty())
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate5To6AddsSourceAndFingerprintAndLastImportedAt() {
        val dbName = "migration-5-to-6-test.db"
        helper.createDatabase(dbName, 5).use { v5Db ->
            v5Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_live_captured_at, last_detected_at)
                VALUES (1, 'com.whatsapp', 'Demo OS', 'OS', 1, 1700000500000, 1700000500000, 1700000500000)
                """.trimIndent()
            )
            v5Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash, is_noise, noise_reason)
                VALUES (9, 1, 'com.whatsapp', 'Demo OS', '+91 9876543210', 'Exam shifted to LT-2', 1700000412345, 1700000500000, 'hash_v5_row', 0, NULL)
                """.trimIndent()
            )
        }

        val migrated = helper.runMigrationsAndValidate(dbName, 6, true, AppDatabase.MIGRATION_5_6)
        migrated.use { db ->
            db.query("SELECT source, content_fingerprint FROM messages WHERE id = 9").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(MessageSource.NOTIFICATION.name, c.getString(0))
            }
        }

        // Cross-source deduplication matches migrated v5 message against minute-rounded import with contact name
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_5_6,
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8,
                AppDatabase.MIGRATION_8_9,
                AppDatabase.MIGRATION_9_10,
                AppDatabase.MIGRATION_10_11,
                AppDatabase.MIGRATION_11_12,
                AppDatabase.MIGRATION_12_13,
                AppDatabase.MIGRATION_13_14
            )
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val repo = MessageRepository(roomDb)
                val summary = repo.importChatLines(
                    groupId = 1L,
                    lines = listOf(
                        ImportedChatLine(
                            sender = "Prof Verma",
                            text = "Exam  shifted to   LT-2",
                            messageTime = 1_700_000_400_000L // rounded to minute within 120s of 1700000412345
                        )
                    ),
                    importedAt = 1_700_000_900_000L
                )
                assertEquals(0, summary.importedCount)
                assertEquals(1, summary.duplicatesSkipped)
                assertEquals(0, summary.vaultItemsSaved)
                assertEquals(1_700_000_500_000L, repo.observeAllGroups().first().single().lastLiveCapturedAt)
            }
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun chatImportDeduplicatesRepeatedAndCrossSourceAndExtractsVaultWithoutAlertsOrOverwritingLiveCapture() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(roomDb)
            val liveTime = 1_700_000_418_450L // millisecond precision

            assertEquals(WatchWordWriteResult.ADDED, repo.addWatchWord("cancelled", liveTime))

            // Detect & watch group via notification
            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "Demo DBMS", "CR", "init", liveTime - 500_000L)),
                capturedAt = liveTime - 500_000L,
                isLiveNotification = true
            )
            val group = repo.observeAllGroups().first().single()
            repo.setGroupWatched(group.id, true)

            // Live notification with push name / phone variant + invisible marks
            val liveMsg = ParsedChatMessage(
                packageName = "com.whatsapp",
                groupName = "Demo DBMS",
                sender = "Aarav ~",
                text = "Quiz at https://forms.gle/demo99 is cancelled!",
                messageTime = liveTime
            )
            val liveBatch = repo.processNotificationBatch(listOf(liveMsg), liveTime, isLiveNotification = true)
            assertEquals(1, liveBatch.insertedCount)
            assertEquals(1, liveBatch.pendingAlerts.size)

            val minuteRoundedTime = (liveTime / 60_000L) * 60_000L // within 120s!
            val exportLines = listOf(
                // Already captured via notification -> must NOT duplicate even with contact name & minute time
                ImportedChatLine(
                    sender = "Aarav Sharma",
                    text = "Quiz at\u200E https://forms.gle/demo99 is cancelled!",
                    messageTime = minuteRoundedTime
                ),
                // Brand new message with watch word + file -> must import, filter=false, save Vault, fire 0 alerts
                ImportedChatLine(
                    sender = "Priya",
                    text = "Lab cancelled today check Syllabus_v2.pdf",
                    messageTime = minuteRoundedTime + 180_000L
                ),
                // Noise message -> stored with isNoise = true
                ImportedChatLine(
                    sender = "Rohan",
                    text = "okkk bhai",
                    messageTime = minuteRoundedTime + 240_000L
                )
            )

            val importTime = liveTime + 600_000L
            val firstImport = repo.importChatLines(group.id, exportLines, importedAt = importTime)
            assertEquals(2, firstImport.importedCount)
            assertEquals(1, firstImport.duplicatesSkipped)
            assertEquals(1, firstImport.vaultItemsSaved) // Syllabus_v2.pdf (forms.gle was already saved)
            assertTrue(firstImport.alertsTriggered == 0)

            // Live capture timestamp was NOT overwritten by import!
            val updatedGroup = repo.observeAllGroups().first().single()
            assertEquals(liveTime, updatedGroup.lastLiveCapturedAt)
            assertEquals(importTime, updatedGroup.lastImportedAt)

            // Re-importing same chat adds 0 rows
            val secondImport = repo.importChatLines(group.id, exportLines, importedAt = importTime + 60_000L)
            assertEquals(0, secondImport.importedCount)
            assertEquals(3, secondImport.duplicatesSkipped)
            assertEquals(0, secondImport.vaultItemsSaved)

            // Check content_fingerprint populated cleanly
            val allMsgs = roomDb.messageDao().getAll()
            assertTrue(allMsgs.all { it.contentFingerprint.length == 64 })
            assertEquals(MessageHasher.computeContentFingerprint(group.id, "Lab cancelled today check Syllabus_v2.pdf"), allMsgs.first { it.text.contains("Syllabus_v2.pdf") }.contentFingerprint)
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate6To7AddsPhotoMatchAndOcrColumnsAndSupportsConfirmDismissFlow() {
        val dbName = "migration-6-to-7-test.db"
        helper.createDatabase(dbName, 6).use { v6Db ->
            v6Db.execSQL(
                """
                INSERT INTO vault_items (id, type, value, group_id, group_name, sender, timestamp, dedupe_key)
                VALUES (1, 'PHOTO', 'Photo', 2, 'Demo DBMS', 'Aarav', 1700000500000, 'photo_v6_key')
                """.trimIndent()
            )
        }

        val migrated = helper.runMigrationsAndValidate(dbName, 7, true, AppDatabase.MIGRATION_6_7)
        migrated.close()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8,
                AppDatabase.MIGRATION_8_9,
                AppDatabase.MIGRATION_9_10,
                AppDatabase.MIGRATION_10_11,
                AppDatabase.MIGRATION_11_12,
                AppDatabase.MIGRATION_12_13,
                AppDatabase.MIGRATION_13_14
            )
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val repo = MessageRepository(roomDb)
                val initial = repo.observeVaultItems().first().single()
                assertNull(initial.matchStatus)

                repo.savePossiblePhotoMatch(
                    vaultItemId = initial.id,
                    matchedUri = "content://media/external/images/media/44",
                    matchedDisplayName = "IMG-20261225-WA0008.jpg",
                    flags = listOf(OcrAcademicFlag.TIMETABLE, OcrAcademicFlag.EXAM)
                )
                val possible = repo.observeVaultItems().first().single()
                assertEquals(PhotoMatchStatus.POSSIBLE.name, possible.matchStatus)
                assertEquals("IMG-20261225-WA0008.jpg", possible.matchedDisplayName)
                assertEquals("Timetable,Exam", possible.ocrFlags)

                repo.confirmPhotoMatch(initial.id)
                assertEquals(PhotoMatchStatus.CONFIRMED.name, repo.observeVaultItems().first().single().matchStatus)

                repo.dismissPhotoMatch(initial.id)
                val dismissed = repo.observeVaultItems().first().single()
                assertEquals(PhotoMatchStatus.DISMISSED.name, dismissed.matchStatus)
                assertNull(dismissed.matchedUri)
            }
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun deletedVaultItemDoesNotReappearAfterResumeOrWatchWordChanges() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(roomDb)
            val baseTime = 1_700_000_400_000L

            repo.processNotificationBatch(
                listOf(ParsedChatMessage("com.whatsapp", "Demo OS", "CR", "init", baseTime - 60_000L)),
                capturedAt = baseTime - 60_000L,
                isLiveNotification = true
            )
            val group = repo.observeAllGroups().first().single()
            repo.setGroupWatched(group.id, true)

            val batch = repo.processNotificationBatch(
                parsedMessages = listOf(
                    ParsedChatMessage(
                        packageName = "com.whatsapp",
                        groupName = "Demo OS",
                        sender = "Prof Sharma",
                        text = "Fill https://forms.gle/demo-notes and read Syllabus_2026.pdf",
                        messageTime = baseTime
                    )
                ),
                capturedAt = baseTime,
                isLiveNotification = true
            )
            assertEquals(1, batch.insertedCount)

            val initialVault = repo.observeVaultItems().first()
            assertEquals(2, initialVault.size)
            val linkItem = initialVault.first { it.type == VaultItemType.LINK.name }
            val fileItem = initialVault.first { it.type == VaultItemType.FILE.name }

            repo.deleteVaultItem(linkItem.id)
            assertEquals(listOf(fileItem.id), repo.observeVaultItems().first().map { it.id })

            // Simulate app resume retention/reevaluation
            repo.reevaluateStoredMessages()
            assertEquals(listOf(fileItem.value), repo.observeVaultItems().first().map { it.value })

            // Simulate watch-word add, edit, toggle, delete
            assertEquals(WatchWordWriteResult.ADDED, repo.addWatchWord("demo_notes_kw", baseTime + 10_000L))
            val addedWord = repo.observeWatchWords().first().first { it.normalizedWord == "demo_notes_kw" }
            assertEquals(listOf(fileItem.value), repo.observeVaultItems().first().map { it.value })

            assertEquals(
                WatchWordWriteResult.UPDATED,
                repo.updateWatchWord(addedWord.id, "updated_notes_kw")
            )
            assertEquals(listOf(fileItem.value), repo.observeVaultItems().first().map { it.value })

            repo.setWatchWordEnabled(addedWord.id, false)
            assertEquals(listOf(fileItem.value), repo.observeVaultItems().first().map { it.value })

            repo.deleteWatchWord(addedWord.id)
            assertEquals(listOf(fileItem.value), repo.observeVaultItems().first().map { it.value })

            // Cross-source re-import of the exact same message must also respect deletion
            repo.importChatLines(
                groupId = group.id,
                lines = listOf(
                    ImportedChatLine(
                        sender = "Prof Sharma",
                        text = "Fill https://forms.gle/demo-notes and read Syllabus_2026.pdf",
                        messageTime = baseTime
                    )
                ),
                importedAt = baseTime + 30_000L
            )
            assertEquals(listOf(fileItem.value), repo.observeVaultItems().first().map { it.value })
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate7To8PreservesVaultItemsAndBlocksReappearanceOfDeletedItems() {
        val dbName = "migration-7-to-8-test.db"
        val baseTime = 1_700_000_500_000L
        val messageText = "Check https://forms.gle/v7link and Notes_v7.pdf"
        val linkKey = MessageHasher.computeVaultDedupeKey(
            groupId = 1L,
            type = VaultItemType.LINK.name,
            value = "https://forms.gle/v7link",
            sender = "CR",
            timestamp = baseTime,
            isGenericPlaceholder = false
        )
        val fileKey = MessageHasher.computeVaultDedupeKey(
            groupId = 1L,
            type = VaultItemType.FILE.name,
            value = "Notes_v7.pdf",
            sender = "CR",
            timestamp = baseTime,
            isGenericPlaceholder = false
        )
        val contentFingerprint = MessageHasher.computeContentFingerprint(1L, messageText)

        helper.createDatabase(dbName, 7).use { v7Db ->
            v7Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_live_captured_at, last_imported_at, last_detected_at)
                VALUES (1, 'com.whatsapp', 'Demo OS', 'OS', 1, $baseTime, $baseTime, NULL, $baseTime)
                """.trimIndent()
            )
            v7Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash, is_noise, noise_reason, source, content_fingerprint)
                VALUES (10, 1, 'com.whatsapp', 'Demo OS', 'CR', '$messageText', $baseTime, $baseTime, 'msg_v7_hash', 0, NULL, 'NOTIFICATION', '$contentFingerprint')
                """.trimIndent()
            )
            v7Db.execSQL(
                """
                INSERT INTO vault_items (id, type, value, group_id, group_name, sender, timestamp, dedupe_key)
                VALUES
                    (1, 'LINK', 'https://forms.gle/v7link', 1, 'Demo OS', 'CR', $baseTime, '$linkKey'),
                    (2, 'FILE', 'Notes_v7.pdf', 1, 'Demo OS', 'CR', $baseTime, '$fileKey')
                """.trimIndent()
            )
        }

        val migrated = helper.runMigrationsAndValidate(dbName, 8, true, AppDatabase.MIGRATION_7_8)
        migrated.close()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_7_8,
                AppDatabase.MIGRATION_8_9,
                AppDatabase.MIGRATION_9_10,
                AppDatabase.MIGRATION_10_11,
                AppDatabase.MIGRATION_11_12,
                AppDatabase.MIGRATION_12_13,
                AppDatabase.MIGRATION_13_14
            )
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val repo = MessageRepository(roomDb)
                val initial = repo.observeVaultItems().first()
                assertEquals(2, initial.size)

                // Delete link item preserved from v7
                val linkItem = initial.first { it.dedupeKey == linkKey }
                repo.deleteVaultItem(linkItem.id)
                assertTrue(roomDb.vaultDao().isKeyDeleted(linkKey))
                assertEquals(listOf("Notes_v7.pdf"), repo.observeVaultItems().first().map { it.value })

                // Resume + watch word mutation must keep it deleted
                repo.reevaluateStoredMessages()
                assertEquals(WatchWordWriteResult.ADDED, repo.addWatchWord("v7kw", baseTime + 1_000L))
                assertEquals(listOf("Notes_v7.pdf"), repo.observeVaultItems().first().map { it.value })

                // Delete all data wipes tombstones as well
                repo.deleteAllData()
                assertFalse(roomDb.vaultDao().isKeyDeleted(linkKey))
                assertTrue(repo.observeVaultItems().first().isEmpty())
            }
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate8To9CreatesCardStoragePreservesExistingDataSurvives72hCleanupAndClearsOnDeleteAllData() {
        val dbName = "migration-8-to-9-test.db"
        val oldTime = 1_700_000_000_000L
        val cleanupNow = oldTime + TimeUnit.HOURS.toMillis(80)

        helper.createDatabase(dbName, 8).use { v8Db ->
            v8Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_live_captured_at, last_imported_at, last_detected_at)
                VALUES (1, 'com.whatsapp', 'DBMS Lab', 'DBMS', 1, $oldTime, $oldTime, NULL, $oldTime)
                """.trimIndent()
            )
            v8Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash, is_noise, noise_reason, source, content_fingerprint)
                VALUES (5, 1, 'com.whatsapp', 'DBMS Lab', 'Prof Nair', 'DBMS lab moved to CS-304 at 11:15 AM', $oldTime, $oldTime, 'msg_v8_old', 0, NULL, 'NOTIFICATION', 'fp_old')
                """.trimIndent()
            )
            v8Db.execSQL(
                """
                INSERT INTO vault_items (id, type, value, group_id, group_name, sender, timestamp, dedupe_key)
                VALUES (2, 'LINK', 'https://forms.gle/keepme', 1, 'DBMS Lab', 'Prof Nair', $oldTime, 'v8_vault_key')
                """.trimIndent()
            )
        }

        val migrated = helper.runMigrationsAndValidate(dbName, 9, true, AppDatabase.MIGRATION_8_9)
        migrated.close()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_8_9, AppDatabase.MIGRATION_9_10, AppDatabase.MIGRATION_10_11, AppDatabase.MIGRATION_11_12, AppDatabase.MIGRATION_12_13, AppDatabase.MIGRATION_13_14)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val repo = MessageRepository(roomDb)
                val dao = roomDb.scheduleCardDao()

                // Existing v8 rows survived
                assertEquals(1, repo.observeAllGroups().first().size)
                assertEquals(1, repo.observeVaultItems().first().size)

                // Insert schedule card with history & short excerpt (<= 120 chars)
                val longText = "DBMS lab tomorrow at 10:00 AM in LT-2. Please bring practical files, laptops, and signed manuals before entering the laboratory."
                val cardId = dao.insertCard(
                    ScheduleCardEntity(
                        type = CardType.SCHEDULE.name,
                        title = "DBMS lab",
                        eventDate = "2026-03-10",
                        eventTime = "11:15",
                        venue = "CS-304",
                        status = CardStatus.CONFIRMED.name,
                        subject = "DBMS",
                        groupId = 1L,
                        groupName = "DBMS Lab",
                        confidence = CardConfidence.HIGH.name,
                        sourceSender = "Prof Nair",
                        sourceTime = oldTime,
                        sourceExcerpt = CardExcerptFormatter.format(longText),
                        sourceMessageHash = "msg_v8_old",
                        editedFields = CardExcerptFormatter.serializeEditedFields(setOf(CardField.VENUE)),
                        createdAt = oldTime,
                        updatedAt = oldTime + 1_000L
                    )
                )
                dao.insertHistory(
                    listOf(
                        CardHistoryEntity(
                            cardId = cardId,
                            fieldChanged = CardField.TIME.name,
                            oldValue = "10:00",
                            newValue = "11:15",
                            sourceSender = "Prof Nair",
                            sourceTime = oldTime + 1_000L,
                            sourceExcerpt = CardExcerptFormatter.format("Update: 10 AM lab shifted to 11:15 AM"),
                            changedByUser = false,
                            createdAt = oldTime + 1_000L
                        )
                    )
                )

                val cardsBeforeCleanup = repo.observeCardsWithHistory().first()
                assertEquals(1, cardsBeforeCleanup.size)
                assertTrue(cardsBeforeCleanup.single().card.sourceExcerpt.length <= 120)
                assertEquals(1, cardsBeforeCleanup.single().history.size)

                // 72-hour cleanup removes old messages, but keeps schedule cards & history intact
                val deletedMsgs = repo.deleteExpiredMessages(cleanupNow)
                assertEquals(1, deletedMsgs)
                assertTrue(roomDb.messageDao().getAll().isEmpty())
                assertEquals(1, repo.observeCardsWithHistory().first().size)

                // Delete all data wipes cards & history too
                repo.deleteAllData()
                assertTrue(repo.observeCardsWithHistory().first().isEmpty())
                assertTrue(dao.getHistoryForCard(cardId).isEmpty())
            }
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate9To10PreservesPhase1To3RowsAndAddsCalendarSnapshotColumns() {
        val dbName = "migration-9-to-10-test.db"
        val baseTime = 1_700_000_000_000L

        helper.createDatabase(dbName, 9).use { v9Db ->
            v9Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_live_captured_at, last_imported_at, last_detected_at)
                VALUES (1, 'com.whatsapp', 'Demo DBMS Lab', 'DBMS', 1, $baseTime, $baseTime, NULL, $baseTime)
                """.trimIndent()
            )
            v9Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash, is_noise, noise_reason, source, content_fingerprint)
                VALUES (10, 1, 'com.whatsapp', 'Demo DBMS Lab', 'Prof Nair', 'DBMS lab tomorrow at 10:00 AM in LT-2', $baseTime, $baseTime, 'hash_v9_msg', 0, NULL, 'NOTIFICATION', 'fp_v9_msg')
                """.trimIndent()
            )
            v9Db.execSQL(
                """
                INSERT INTO vault_items (id, type, value, group_id, group_name, sender, timestamp, dedupe_key)
                VALUES (1, 'LINK', 'https://portal.example.edu/dbms-lab', 1, 'Demo DBMS Lab', 'Prof Nair', $baseTime, 'vault_v9_key')
                """.trimIndent()
            )
            v9Db.execSQL(
                """
                INSERT INTO watch_words (id, word, normalized_word, is_enabled, is_starter, created_at)
                VALUES (1, 'cancelled', 'cancelled', 1, 1, $baseTime)
                """.trimIndent()
            )
            v9Db.execSQL(
                """
                INSERT INTO schedule_cards (id, type, title, event_date, event_time, venue, status, subject, group_id, group_name, confidence, is_completed, source_sender, source_time, source_excerpt, source_message_hash, edited_fields, review_reason, candidate_card_ids, merged_into_card_id, created_at, updated_at)
                VALUES (7, 'SCHEDULE', 'DBMS lab', '2026-03-10', '10:00', 'LT-2', 'CONFIRMED', 'DBMS', 1, 'Demo DBMS Lab', 'HIGH', 0, 'Prof Nair', $baseTime, 'DBMS lab tomorrow at 10:00 AM in LT-2', 'hash_v9_msg', '', NULL, '', NULL, $baseTime, $baseTime)
                """.trimIndent()
            )
            v9Db.execSQL(
                """
                INSERT INTO card_history (id, card_id, field_changed, old_value, new_value, source_sender, source_time, source_excerpt, changed_by_user, action_group_id, created_at)
                VALUES (1, 7, 'CREATED', NULL, '2026-03-10 · 10:00 · LT-2 · CONFIRMED', 'Prof Nair', $baseTime, 'DBMS lab tomorrow at 10:00 AM in LT-2', 0, 'hash_v9_msg', $baseTime)
                """.trimIndent()
            )
        }

        val migrated = helper.runMigrationsAndValidate(dbName, 10, true, AppDatabase.MIGRATION_9_10)
        migrated.close()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_9_10, AppDatabase.MIGRATION_10_11, AppDatabase.MIGRATION_11_12, AppDatabase.MIGRATION_12_13, AppDatabase.MIGRATION_13_14)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val repo = MessageRepository(roomDb)

                assertEquals(1, repo.observeAllGroups().first().size)
                assertEquals(1, roomDb.messageDao().getAll().size)
                assertEquals(1, repo.observeVaultItems().first().size)
                assertEquals(1, repo.observeWatchWords().first().size)

                val migratedCardWithHistory = repo.observeCardsWithHistory().first().single()
                val card = migratedCardWithHistory.card
                assertEquals(7L, card.id)
                assertEquals("DBMS lab", card.title)
                assertEquals("2026-03-10", card.eventDate)
                assertEquals("10:00", card.eventTime)
                assertEquals("LT-2", card.venue)
                assertEquals(CardStatus.CONFIRMED.name, card.status)
                assertEquals(1, migratedCardWithHistory.history.size)

                // New calendar columns default to NULL after migration 9 -> 10
                assertNull(card.calendarAddedAt)
                assertNull(card.calendarSnapshotTitle)
                assertNull(card.calendarSnapshotDate)
                assertNull(card.calendarSnapshotTime)
                assertNull(card.calendarSnapshotVenue)
                assertNull(card.calendarSnapshotStatus)

                // Recording calendar added populates timestamp and snapshot columns
                val addedAt = baseTime + 5_000L
                repo.recordCalendarLaunch(card, addedAt)
                val afterCalendarAdd = roomDb.scheduleCardDao().findById(card.id)!!
                assertEquals(addedAt, afterCalendarAdd.calendarAddedAt)
                assertEquals("DBMS lab", afterCalendarAdd.calendarSnapshotTitle)
                assertEquals("2026-03-10", afterCalendarAdd.calendarSnapshotDate)
                assertEquals("10:00", afterCalendarAdd.calendarSnapshotTime)
                assertEquals("LT-2", afterCalendarAdd.calendarSnapshotVenue)
                assertEquals(CardStatus.CONFIRMED.name, afterCalendarAdd.calendarSnapshotStatus)
            }
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun calendarSnapshotTracksEditUpdateMergeCancelUndoAndAcknowledge() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = MessageRepository(roomDb)
            val dao = roomDb.scheduleCardDao()
            val ist = ZoneId.of("Asia/Kolkata")
            val t0 = istMillis(2026, 3, 9, 10, 0)

            // Register and watch two test groups
            repo.processNotificationBatch(
                listOf(
                    ParsedChatMessage("com.whatsapp", "DBMS Lab Section 2", "Init", "setup", t0 - 10_000L),
                    ParsedChatMessage("com.whatsapp", "OS & Systems 2026", "Init", "setup", t0 - 10_000L)
                ),
                capturedAt = t0 - 10_000L,
                isLiveNotification = true,
                extractionZoneId = ist
            )
            val groups = repo.observeAllGroups().first()
            val dbmsGroup = groups.first { it.groupName == "DBMS Lab Section 2" }
            val osGroup = groups.first { it.groupName == "OS & Systems 2026" }
            repo.setGroupWatched(dbmsGroup.id, true)
            repo.updateGroupSubject(dbmsGroup.id, "DBMS")
            repo.setGroupWatched(osGroup.id, true)
            repo.updateGroupSubject(osGroup.id, "OS")

            // Create confirmed DBMS lab card and OS quiz card
            repo.processNotificationBatch(
                listOf(
                    ParsedChatMessage(
                        "com.whatsapp",
                        "DBMS Lab Section 2",
                        "Prof Nair",
                        "DBMS lab tomorrow at 10:00 AM in LT-2. Bring practical file.",
                        istMillis(2026, 3, 9, 10, 15)
                    ),
                    ParsedChatMessage(
                        "com.whatsapp",
                        "OS & Systems 2026",
                        "Dr Verma",
                        "OS Quiz 1 scheduled for Friday 2:30 PM in CR-104.",
                        istMillis(2026, 3, 9, 11, 0)
                    )
                ),
                capturedAt = istMillis(2026, 3, 9, 11, 0),
                isLiveNotification = true,
                extractionZoneId = ist
            )

            val dbmsCardInitial = repo.observeCardsWithHistory().first()
                .first { it.card.groupId == dbmsGroup.id }.card
            val osCardInitial = repo.observeCardsWithHistory().first()
                .first { it.card.groupId == osGroup.id }.card

            assertNull(dbmsCardInitial.calendarAddedAt)
            assertFalse(hasSnapshotDivergence(dbmsCardInitial))

            // Calling acknowledge on a never-added card is a safe no-op
            repo.acknowledgeCalendarOutdated(dbmsCardInitial.id)
            assertNull(dao.findById(dbmsCardInitial.id)!!.calendarAddedAt)

            // 1. Add DBMS card to calendar -> snapshot matches current fields
            val calendarAddedTime = istMillis(2026, 3, 9, 11, 30)
            val historyBeforeCalendarAdd = dao.getHistoryForCard(dbmsCardInitial.id).size
            repo.recordCalendarLaunch(dbmsCardInitial, calendarAddedTime)
            val afterAdded = dao.findById(dbmsCardInitial.id)!!
            assertEquals(calendarAddedTime, afterAdded.calendarAddedAt)
            assertEquals(afterAdded.title, afterAdded.calendarSnapshotTitle)
            assertEquals("2026-03-10", afterAdded.calendarSnapshotDate)
            assertEquals("10:00", afterAdded.calendarSnapshotTime)
            assertEquals("LT-2", afterAdded.calendarSnapshotVenue)
            assertEquals(CardStatus.CONFIRMED.name, afterAdded.calendarSnapshotStatus)
            assertFalse(hasSnapshotDivergence(afterAdded))
            assertEquals(historyBeforeCalendarAdd, dao.getHistoryForCard(dbmsCardInitial.id).size)

            // 2. User edit triggers outdated snapshot divergence; undo restores sync
            val editUndo = repo.editCard(
                cardId = dbmsCardInitial.id,
                newType = CardType.SCHEDULE,
                newTitle = "DBMS Practical Lab",
                newDate = "2026-03-10",
                newTime = "12:00",
                newVenue = "LT-3",
                newStatus = CardStatus.CONFIRMED,
                nowMillis = istMillis(2026, 3, 9, 12, 0)
            )
            assertNotNull(editUndo)
            val afterEdit = dao.findById(dbmsCardInitial.id)!!
            assertEquals(calendarAddedTime, afterEdit.calendarAddedAt)
            assertEquals("12:00", afterEdit.eventTime)
            assertEquals("10:00", afterEdit.calendarSnapshotTime)
            assertEquals("LT-2", afterEdit.calendarSnapshotVenue)
            assertTrue(hasSnapshotDivergence(afterEdit))

            assertTrue(repo.undoCardAction(editUndo!!))
            val afterUndoEdit = dao.findById(dbmsCardInitial.id)!!
            assertEquals(calendarAddedTime, afterUndoEdit.calendarAddedAt)
            assertEquals("10:00", afterUndoEdit.eventTime)
            assertEquals("LT-2", afterUndoEdit.venue)
            assertFalse(hasSnapshotDivergence(afterUndoEdit))

            // 3. Incoming chat update shifts time & venue -> preserves calendarAddedAt & old snapshot (outdated)
            repo.processNotificationBatch(
                listOf(
                    ParsedChatMessage(
                        "com.whatsapp",
                        "DBMS Lab Section 2",
                        "Prof Nair",
                        "Update: Kal subah 10 baje wali DBMS lab 11:15 AM pe shift ho gayi hai, LT-2 ki jagah CS-304 mein hogi.",
                        istMillis(2026, 3, 9, 16, 40)
                    )
                ),
                capturedAt = istMillis(2026, 3, 9, 16, 40),
                isLiveNotification = true,
                extractionZoneId = ist
            )
            val afterChatUpdate = dao.findById(dbmsCardInitial.id)!!
            assertEquals("11:15", afterChatUpdate.eventTime)
            assertEquals("CS-304", afterChatUpdate.venue)
            assertEquals(calendarAddedTime, afterChatUpdate.calendarAddedAt)
            assertEquals("10:00", afterChatUpdate.calendarSnapshotTime)
            assertEquals("LT-2", afterChatUpdate.calendarSnapshotVenue)
            assertTrue(hasSnapshotDivergence(afterChatUpdate))

            // The editor opened with the initial card while the incoming update was being saved.
            repo.recordCalendarLaunch(dbmsCardInitial, calendarAddedTime)
            assertEquals(afterChatUpdate, dao.findById(dbmsCardInitial.id))

            // 4. Acknowledge outdated clears divergence while keeping calendarAddedAt non-null
            repo.acknowledgeCalendarOutdated(dbmsCardInitial.id)
            val afterAck = dao.findById(dbmsCardInitial.id)!!
            assertEquals(calendarAddedTime, afterAck.calendarAddedAt)
            assertEquals("11:15", afterAck.calendarSnapshotTime)
            assertEquals("CS-304", afterAck.calendarSnapshotVenue)
            assertFalse(hasSnapshotDivergence(afterAck))

            // 5. Merge into calendar-added card triggers divergence; undo restores sync
            val reviewId = dao.insertCard(
                ScheduleCardEntity(
                    type = CardType.SCHEDULE.name,
                    title = "DBMS lab (incoming)",
                    eventDate = "2026-03-10",
                    eventTime = "13:00",
                    venue = "Audi-1",
                    status = CardStatus.NEEDS_REVIEW.name,
                    subject = "DBMS",
                    groupId = dbmsGroup.id,
                    groupName = dbmsGroup.groupName,
                    confidence = CardConfidence.LOW.name,
                    sourceSender = "CR",
                    sourceTime = istMillis(2026, 3, 9, 17, 0),
                    sourceExcerpt = "DBMS lab moved to 1:00 PM Audi-1",
                    createdAt = istMillis(2026, 3, 9, 17, 0),
                    updatedAt = istMillis(2026, 3, 9, 17, 0)
                )
            )
            val mergeUndo = repo.mergeCards(reviewId, dbmsCardInitial.id, istMillis(2026, 3, 9, 17, 5))
            assertNotNull(mergeUndo)
            val afterMerge = dao.findById(dbmsCardInitial.id)!!
            assertEquals("13:00", afterMerge.eventTime)
            assertEquals("Audi-1", afterMerge.venue)
            assertEquals("11:15", afterMerge.calendarSnapshotTime)
            assertEquals("CS-304", afterMerge.calendarSnapshotVenue)
            assertTrue(hasSnapshotDivergence(afterMerge))

            assertTrue(repo.undoCardAction(mergeUndo!!))
            assertFalse(hasSnapshotDivergence(dao.findById(dbmsCardInitial.id)!!))

            assertNotNull(repo.mergeCards(reviewId, dbmsCardInitial.id, istMillis(2026, 3, 9, 17, 6)))
            assertTrue(hasSnapshotDivergence(dao.findById(dbmsCardInitial.id)!!))

            // Re-adding to calendar updates calendarAddedAt & snapshots to merged values
            val reAddedTime = istMillis(2026, 3, 9, 17, 10)
            repo.recordCalendarLaunch(dao.findById(dbmsCardInitial.id)!!, reAddedTime)
            val afterReAdd = dao.findById(dbmsCardInitial.id)!!
            assertEquals(reAddedTime, afterReAdd.calendarAddedAt)
            assertEquals("13:00", afterReAdd.calendarSnapshotTime)
            assertEquals("Audi-1", afterReAdd.calendarSnapshotVenue)
            assertFalse(hasSnapshotDivergence(afterReAdd))

            // 6. Incoming cancellation sets CANCELLED while keeping calendarAddedAt & CONFIRMED snapshot
            repo.recordCalendarLaunch(osCardInitial, calendarAddedTime)
            repo.processNotificationBatch(
                listOf(
                    ParsedChatMessage(
                        "com.whatsapp",
                        "OS & Systems 2026",
                        "Dr Verma",
                        "Attention: Friday OS Quiz 1 is cancelled due to tech fest prep.",
                        istMillis(2026, 3, 10, 14, 15)
                    )
                ),
                capturedAt = istMillis(2026, 3, 10, 14, 15),
                isLiveNotification = true,
                extractionZoneId = ist
            )
            val afterCancel = dao.findById(osCardInitial.id)!!
            assertEquals(CardStatus.CANCELLED.name, afterCancel.status)
            assertEquals(calendarAddedTime, afterCancel.calendarAddedAt)
            assertEquals(CardStatus.CONFIRMED.name, afterCancel.calendarSnapshotStatus)
            assertTrue(hasSnapshotDivergence(afterCancel))

            repo.acknowledgeCalendarOutdated(osCardInitial.id)
            val afterCancelAck = dao.findById(osCardInitial.id)!!
            assertEquals(calendarAddedTime, afterCancelAck.calendarAddedAt)
            assertEquals(CardStatus.CANCELLED.name, afterCancelAck.calendarSnapshotStatus)
            assertFalse(hasSnapshotDivergence(afterCancelAck))

            // 7. Confirm, dismiss + undo, and toggleDeadlineCompleted preserve calendar snapshots cleanly
            val deadlineId = dao.insertCard(
                ScheduleCardEntity(
                    type = CardType.DEADLINE.name,
                    title = "CN Report",
                    eventDate = "2026-03-14",
                    eventTime = "23:59",
                    venue = null,
                    status = CardStatus.CONFIRMED.name,
                    subject = "CN",
                    groupId = osGroup.id,
                    groupName = osGroup.groupName,
                    confidence = CardConfidence.HIGH.name,
                    sourceSender = "Prof",
                    sourceTime = t0,
                    sourceExcerpt = "Submit CN Report by Saturday 11:59 PM",
                    createdAt = t0,
                    updatedAt = t0
                )
            )
            repo.recordCalendarLaunch(dao.findById(deadlineId)!!, calendarAddedTime)
            repo.toggleDeadlineCompleted(deadlineId, completed = true, nowMillis = t0 + 1_000L)
            val completedDeadline = dao.findById(deadlineId)!!
            assertTrue(completedDeadline.isCompleted)
            assertEquals(calendarAddedTime, completedDeadline.calendarAddedAt)
            assertFalse(hasSnapshotDivergence(completedDeadline))

            val dismissUndo = repo.dismissCard(deadlineId, t0 + 2_000L)
            assertNotNull(dismissUndo)
            val dismissedDeadline = dao.findById(deadlineId)!!
            assertEquals(CardStatus.DISMISSED.name, dismissedDeadline.status)
            assertEquals(calendarAddedTime, dismissedDeadline.calendarAddedAt)
            assertTrue(hasSnapshotDivergence(dismissedDeadline))
            assertTrue(repo.undoCardAction(dismissUndo!!))
            assertFalse(hasSnapshotDivergence(dao.findById(deadlineId)!!))

            val unconfirmedId = dao.insertCard(
                ScheduleCardEntity(
                    type = CardType.SCHEDULE.name,
                    title = "Extra OS Lab",
                    eventDate = "2026-03-15",
                    eventTime = "10:00",
                    venue = "LT-1",
                    status = CardStatus.UNCONFIRMED.name,
                    subject = "OS",
                    groupId = osGroup.id,
                    groupName = osGroup.groupName,
                    confidence = CardConfidence.MEDIUM.name,
                    sourceSender = "CR",
                    sourceTime = t0,
                    sourceExcerpt = "Extra OS Lab at 10 AM LT-1",
                    createdAt = t0,
                    updatedAt = t0
                )
            )
            repo.recordCalendarLaunch(dao.findById(unconfirmedId)!!, calendarAddedTime)
            val confirmUndo = repo.confirmCard(unconfirmedId, t0 + 3_000L)
            assertNotNull(confirmUndo)
            val afterConfirm = dao.findById(unconfirmedId)!!
            assertEquals(CardStatus.CONFIRMED.name, afterConfirm.status)
            assertEquals(calendarAddedTime, afterConfirm.calendarAddedAt)
            assertEquals(CardStatus.UNCONFIRMED.name, afterConfirm.calendarSnapshotStatus)
            assertTrue(hasSnapshotDivergence(afterConfirm))
            assertTrue(repo.undoCardAction(confirmUndo!!))
            assertFalse(hasSnapshotDivergence(dao.findById(unconfirmedId)!!))
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate11To12PreservesExistingRowsAndCreatesContextTables() {
        val dbName = "migration-11-to-12-test.db"
        val baseTime = 1_800_000_000_000L
        val retentionMs = TimeUnit.HOURS.toMillis(72)

        helper.createDatabase(dbName, 11).use { v11Db ->
            v11Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_live_captured_at, last_imported_at, last_detected_at)
                VALUES
                    (1, 'com.whatsapp', 'Demo OS Lab', 'OS', 1, $baseTime, $baseTime, NULL, $baseTime),
                    (2, 'com.whatsapp', 'Demo DBMS', 'DBMS', 1, $baseTime, $baseTime, NULL, $baseTime)
                """.trimIndent()
            )
            v11Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash, is_noise, noise_reason, source, content_fingerprint, importance)
                VALUES
                    (10, 1, 'com.whatsapp', 'Demo OS Lab', 'Student A', 'There is a class.', ${baseTime - 30_000L}, $baseTime, 'hash_v11_msg_10', 0, NULL, 'NOTIFICATION', 'fp_10', 1),
                    (11, 1, 'com.whatsapp', 'Demo OS Lab', 'Student B', 'In academic.', $baseTime, $baseTime, 'hash_v11_msg_11', 0, NULL, 'NOTIFICATION', 'fp_11', 0),
                    (12, 1, 'com.whatsapp', 'Demo OS Lab', 'Student A', 'No, in admin.', $baseTime, $baseTime, 'hash_v11_msg_12', 0, NULL, 'NOTIFICATION', 'fp_12', 0),
                    (13, 2, 'com.whatsapp', 'Demo DBMS', 'Student C', 'Other group message', $baseTime, $baseTime, 'hash_v11_msg_13', 0, NULL, 'NOTIFICATION', 'fp_13', 0)
                """.trimIndent()
            )
            v11Db.execSQL(
                """
                INSERT INTO schedule_cards (id, type, title, event_date, event_time, venue, status, subject, group_id, group_name, confidence, is_completed, source_sender, source_time, source_excerpt, source_message_hash, edited_fields, review_reason, candidate_card_ids, merged_into_card_id, created_at, updated_at)
                VALUES (7, 'SCHEDULE', 'OS lab', '2026-03-12', '10:00', 'LT-2', 'CONFIRMED', 'OS', 1, 'Demo OS Lab', 'HIGH', 0, 'Prof Rao', $baseTime, 'OS lab confirmed at 10:00 in LT-2', 'hash_v11_card_7', '', NULL, '', NULL, $baseTime, $baseTime)
                """.trimIndent()
            )
        }

        helper.runMigrationsAndValidate(dbName, 12, true, AppDatabase.MIGRATION_11_12).use { db ->
            db.query("SELECT group_name, is_watched FROM groups WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Demo OS Lab", c.getString(0))
                assertEquals(1, c.getInt(1))
            }
            db.query("SELECT text, importance FROM messages WHERE id = 10").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("There is a class.", c.getString(0))
                assertEquals(1, c.getInt(1))
            }
            db.query("SELECT title, status, venue FROM schedule_cards WHERE id = 7").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("OS lab", c.getString(0))
                assertEquals(CardStatus.CONFIRMED.name, c.getString(1))
                assertEquals("LT-2", c.getString(2))
            }
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_11_12, AppDatabase.MIGRATION_12_13, AppDatabase.MIGRATION_13_14)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val messageDao = roomDb.messageDao()
                val cardDao = roomDb.scheduleCardDao()
                val linkDao = roomDb.contextLinkDao()
                val feedbackDao = roomDb.contextFeedbackDao()

                // Preserved v11 data via DAOs
                assertEquals(2, roomDb.groupDao().observeAll().first().size)
                assertEquals(1, messageDao.getAll().first { it.id == 10L }.importance)
                assertEquals("LT-2", cardDao.findById(7L)!!.venue)

                // Bounded same-group context lookup excludes current (maxTime, currentId) and other groups,
                // handles equal timestamps deterministically, and reverses into (messageTime ASC, id ASC).
                val recentDesc = messageDao.findRecentContextInGroup(
                    groupId = 1L,
                    minTime = baseTime - 300_000L,
                    maxTime = baseTime,
                    currentId = 12L,
                    limit = 10
                )
                assertEquals(listOf(11L, 10L), recentDesc.map { it.id })
                assertEquals(listOf(10L, 11L), recentDesc.asReversed().map { it.id })

                val limitedDesc = messageDao.findRecentContextInGroup(
                    groupId = 1L,
                    minTime = baseTime - 300_000L,
                    maxTime = baseTime,
                    currentId = 12L,
                    limit = 1
                )
                assertEquals(listOf(11L), limitedDesc.map { it.id })

                // ContextLinkDao CRUD, idempotency on (group_id, source_message_hash, relationship_type),
                // bounded <=120 char evidenceSummary, and 72h expiry without deleting schedule_cards.
                val longEvidence = CardExcerptFormatter.format(
                    "There is a class. / In academic. / No, in admin. " +
                        "Extra trailing text so the stored evidence excerpt stays strictly capped at 120 characters."
                )
                assertTrue(longEvidence.length <= CardExcerptFormatter.MAX_EXCERPT_LENGTH)

                val suggestedLink = ContextLinkEntity(
                    groupId = 1L,
                    sourceMessageHash = "hash_v11_msg_12",
                    rootMessageHash = "hash_v11_msg_10",
                    cardId = 7L,
                    relationshipType = "CORRECTION",
                    confidence = CardConfidence.MEDIUM.name,
                    processingState = ContextLinkEntity.STATE_SUGGESTED,
                    rejectedValue = "Academic",
                    proposedValue = "Admin",
                    evidenceSummary = longEvidence,
                    cueToken = "no_in",
                    createdAt = baseTime,
                    expiresAt = baseTime + retentionMs
                )
                val insertedLinkId = linkDao.insertIgnore(suggestedLink)
                assertTrue(insertedLinkId > 0L)
                // Duplicate key returns -1L via IGNORE
                assertEquals(-1L, linkDao.insertIgnore(suggestedLink.copy(proposedValue = "LT-2")))

                // Upsert replaces by unique key
                val replacedId = linkDao.upsertReplace(suggestedLink.copy(proposedValue = "Admin"))
                assertTrue(replacedId > 0L)
                assertEquals(1, linkDao.findByGroup(1L).size)
                assertEquals(1, linkDao.findByCardId(7L).size)
                assertEquals(1, linkDao.findBySourceHash(1L, "hash_v11_msg_12").size)

                // Orphan/unconfirmed link expires while confirmed link + schedule_cards stay intact
                val orphanLink = ContextLinkEntity(
                    groupId = 1L,
                    sourceMessageHash = "hash_v11_msg_11",
                    rootMessageHash = "hash_v11_msg_10",
                    cardId = null,
                    relationshipType = "LOCATION_REPLY",
                    confidence = CardConfidence.LOW.name,
                    processingState = ContextLinkEntity.STATE_SUGGESTED,
                    rejectedValue = null,
                    proposedValue = "Academic",
                    evidenceSummary = CardExcerptFormatter.format("In academic."),
                    cueToken = "in_location",
                    createdAt = baseTime,
                    expiresAt = baseTime + retentionMs
                )
                assertTrue(linkDao.insertIgnore(orphanLink) > 0L)

                linkDao.updateStateByCardId(7L, ContextLinkEntity.STATE_CONFIRMED)
                assertEquals(
                    ContextLinkEntity.STATE_CONFIRMED,
                    linkDao.findByCardId(7L).single().processingState
                )

                val deletedExpired = linkDao.deleteExpired(baseTime + retentionMs + 1_000L)
                assertEquals(1, deletedExpired)
                assertEquals(1, linkDao.observeAll().first().size)
                assertNotNull(cardDao.findById(7L))

                // ContextFeedbackDao CRUD
                val fbId = feedbackDao.insert(
                    ContextFeedbackEntity(
                        groupId = 1L,
                        cardId = 7L,
                        relationshipType = "CORRECTION",
                        cueToken = "no_in",
                        verdict = ContextFeedbackEntity.VERDICT_CORRECT,
                        evidenceSummary = CardExcerptFormatter.format("Academic -> Admin"),
                        createdAt = baseTime + 2_000L
                    )
                )
                assertTrue(fbId > 0L)
                assertEquals(1, feedbackDao.getAll().size)
                assertEquals(1, feedbackDao.findForGroup(1L).size)
                assertEquals(1, feedbackDao.observeAll().first().size)

                feedbackDao.deleteById(fbId)
                assertTrue(feedbackDao.getAll().isEmpty())

                feedbackDao.insert(
                    ContextFeedbackEntity(
                        groupId = 1L,
                        cardId = 7L,
                        relationshipType = "CORRECTION",
                        cueToken = "no_in",
                        verdict = ContextFeedbackEntity.VERDICT_WRONG,
                        evidenceSummary = CardExcerptFormatter.format("Academic -> Admin"),
                        createdAt = baseTime + 3_000L
                    )
                )
                linkDao.deleteAll()
                feedbackDao.deleteAll()
                assertTrue(linkDao.observeAll().first().isEmpty())
                assertTrue(feedbackDao.getAll().isEmpty())
            }
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate1To12PreservesAllSchemaVersionsAndDataIntegrity() {
        val dbName = "migration-1-to-12-test.db"
        val baseTime = 1_750_000_000_000L

        helper.createDatabase(dbName, 1).use { v1Db ->
            v1Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_detected_at)
                VALUES (1, 'com.whatsapp', 'Demo Algo 2026', 'Algo', 1, $baseTime, $baseTime)
                """.trimIndent()
            )
            v1Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash)
                VALUES (1, 1, 'com.whatsapp', 'Demo Algo 2026', 'CR Priya', 'Algo lecture in LT-3 at 11 AM', $baseTime, $baseTime, 'hash_v1_to_12')
                """.trimIndent()
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            14,
            true,
            AppDatabase.MIGRATION_1_2,
            AppDatabase.MIGRATION_2_3,
            AppDatabase.MIGRATION_3_4,
            AppDatabase.MIGRATION_4_5,
            AppDatabase.MIGRATION_5_6,
            AppDatabase.MIGRATION_6_7,
            AppDatabase.MIGRATION_7_8,
            AppDatabase.MIGRATION_8_9,
            AppDatabase.MIGRATION_9_10,
            AppDatabase.MIGRATION_10_11,
            AppDatabase.MIGRATION_11_12,
            AppDatabase.MIGRATION_12_13,
            AppDatabase.MIGRATION_13_14
        )
        migrated.close()

        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(
                AppDatabase.MIGRATION_1_2,
                AppDatabase.MIGRATION_2_3,
                AppDatabase.MIGRATION_3_4,
                AppDatabase.MIGRATION_4_5,
                AppDatabase.MIGRATION_5_6,
                AppDatabase.MIGRATION_6_7,
                AppDatabase.MIGRATION_7_8,
                AppDatabase.MIGRATION_8_9,
                AppDatabase.MIGRATION_9_10,
                AppDatabase.MIGRATION_10_11,
                AppDatabase.MIGRATION_11_12,
                AppDatabase.MIGRATION_12_13,
                AppDatabase.MIGRATION_13_14
            )
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val groups = roomDb.groupDao().observeAll().first()
                assertEquals(1, groups.size)
                assertEquals("Demo Algo 2026", groups.single().groupName)

                val messages = roomDb.messageDao().getAll()
                assertEquals(1, messages.size)
                assertEquals(0, messages.single().importance)
                assertEquals(MessageSource.NOTIFICATION.name, messages.single().source)

                val watchWords = roomDb.watchWordDao().observeAll().first()
                assertEquals(KeywordMatcher.STARTER_WORDS.size, watchWords.size)

                val linkId = roomDb.contextLinkDao().insertIgnore(
                    ContextLinkEntity(
                        groupId = 1L,
                        sourceMessageHash = "hash_v1_to_12",
                        rootMessageHash = "hash_v1_to_12",
                        cardId = null,
                        relationshipType = "PROVISIONAL_EVENT",
                        confidence = CardConfidence.LOW.name,
                        processingState = ContextLinkEntity.STATE_SUGGESTED,
                        evidenceSummary = CardExcerptFormatter.format("Algo lecture in LT-3 at 11 AM"),
                        createdAt = baseTime,
                        expiresAt = baseTime + TimeUnit.HOURS.toMillis(72)
                    )
                )
                assertTrue(linkId > 0L)
                assertEquals(1, roomDb.contextLinkDao().observeAll().first().size)

                val feedbackId = roomDb.contextFeedbackDao().insert(
                    ContextFeedbackEntity(
                        groupId = 1L,
                        cardId = null,
                        relationshipType = "PROVISIONAL_EVENT",
                        cueToken = "lecture",
                        verdict = ContextFeedbackEntity.VERDICT_CORRECT,
                        evidenceSummary = CardExcerptFormatter.format("Algo lecture in LT-3"),
                        createdAt = baseTime + 1_000L
                    )
                )
                assertTrue(feedbackId > 0L)
                assertEquals(1, roomDb.contextFeedbackDao().getAll().size)

                roomDb.contextLinkDao().deleteAll()
                roomDb.contextFeedbackDao().deleteAll()
                assertTrue(roomDb.contextLinkDao().observeAll().first().isEmpty())
                assertTrue(roomDb.contextFeedbackDao().getAll().isEmpty())
            }
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate12To13PreservesExistingDataAndEnforces72HourEvidenceCleanup() {
        val dbName = "migration-12-to-13-test.db"
        val baseTime = 1_810_000_000_000L
        val retentionMs = TimeUnit.HOURS.toMillis(72)

        helper.createDatabase(dbName, 12).use { v12Db ->
            v12Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_live_captured_at, last_imported_at, last_detected_at)
                VALUES (1, 'com.whatsapp', 'Demo Migration 12', 'CS', 1, $baseTime, $baseTime, NULL, $baseTime)
                """.trimIndent()
            )
            v12Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash, is_noise, noise_reason, source, content_fingerprint, importance)
                VALUES (1, 1, 'com.whatsapp', 'Demo Migration 12', 'A', 'There is a class.', $baseTime, $baseTime, 'hash_v12_m1', 0, NULL, 'NOTIFICATION', 'fp_1', 0)
                """.trimIndent()
            )
            v12Db.execSQL(
                """
                INSERT INTO schedule_cards (id, type, title, event_date, event_time, venue, status, subject, group_id, group_name, confidence, is_completed, source_sender, source_time, source_excerpt, source_message_hash, edited_fields, review_reason, candidate_card_ids, merged_into_card_id, created_at, updated_at)
                VALUES (10, 'SCHEDULE', 'CS Class', '2026-08-01', '10:00', 'Admin', 'CONFIRMED', 'CS', 1, 'Demo Migration 12', 'HIGH', 0, 'A', $baseTime, 'There is a class. / No, in Admin.', 'hash_v12_m1', '', NULL, '', NULL, $baseTime, $baseTime)
                """.trimIndent()
            )
            v12Db.execSQL(
                """
                INSERT INTO card_history (id, card_id, field_changed, old_value, new_value, source_sender, source_time, source_excerpt, changed_by_user, action_group_id, created_at)
                VALUES (1, 10, 'VENUE', 'Academic', 'Admin', 'A', $baseTime, 'No, in Admin.', 0, 'hash_v12_m1', $baseTime)
                """.trimIndent()
            )
            v12Db.execSQL(
                """
                INSERT INTO context_links (id, group_id, source_message_hash, root_message_hash, card_id, relationship_type, confidence, processing_state, rejected_value, proposed_value, evidence_summary, cue_token, created_at, expires_at)
                VALUES
                    (1, 1, 'hash_v12_m2', 'hash_v12_m1', 10, 'CORRECTION', 'LOW', 'CONFIRMED', 'Academic', 'Admin', 'No, in Admin.', 'no in admin', $baseTime, ${baseTime + retentionMs}),
                    (2, 1, 'hash_v12_m3', 'hash_v12_m1', NULL, 'LOCATION_REPLY', 'LOW', 'SUGGESTED', NULL, 'Academic', 'In Academic.', 'in academic', $baseTime, ${baseTime + retentionMs})
                """.trimIndent()
            )
            v12Db.execSQL(
                """
                INSERT INTO context_feedback (id, group_id, card_id, relationship_type, cue_token, verdict, evidence_summary, created_at)
                VALUES (1, 1, 10, 'CORRECTION', 'no in admin', 'CORRECT', 'No, in Admin.', $baseTime)
                """.trimIndent()
            )
        }

        helper.runMigrationsAndValidate(dbName, 13, true, AppDatabase.MIGRATION_12_13).use { db ->
            db.query("SELECT title, user_confirmed FROM schedule_cards WHERE id = 10").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("CS Class", c.getString(0))
                assertEquals(0, c.getInt(1))
            }
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_12_13, AppDatabase.MIGRATION_13_14)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val repo = MessageRepository(roomDb)
                val deleted = repo.deleteExpiredMessages(baseTime + retentionMs + 1_000L)
                assertEquals(1, deleted)
                assertTrue(roomDb.messageDao().getAll().isEmpty())

                val cardWithHistory = repo.observeCardsWithHistory().first().single()
                assertEquals("CS Class", cardWithHistory.card.title)
                assertTrue(cardWithHistory.history.all { it.sourceExcerpt.isEmpty() })

                val links = roomDb.contextLinkDao().findByGroup(1L)
                assertEquals(1, links.size)
                assertEquals(ContextLinkEntity.STATE_CONFIRMED, links.single().processingState)
                assertEquals("", links.single().evidenceSummary)
                assertEquals("", links.single().cueToken)

                val fb = roomDb.contextFeedbackDao().getAll().single()
                assertEquals("no in admin", fb.cueToken)
                assertEquals("", fb.evidenceSummary)
            }
        } finally {
            roomDb.close()
        }
    }

    @Test
    fun migrate13To14CreatesTrustedSendersPreservesDataAndReevaluates() {
        val dbName = "migration-13-to-14-test.db"
        val baseTime = 1_820_000_000_000L

        helper.createDatabase(dbName, 13).use { v13Db ->
            v13Db.execSQL(
                """
                INSERT INTO groups (id, package_name, group_name, subject, is_watched, last_captured_at, last_live_captured_at, last_imported_at, last_detected_at)
                VALUES (1, 'com.whatsapp', 'Demo Migration 13', 'CS', 1, $baseTime, $baseTime, NULL, $baseTime)
                """.trimIndent()
            )
            v13Db.execSQL(
                """
                INSERT INTO messages (id, group_id, package_name, group_name, sender, text, message_time, captured_at, dedupe_hash, is_noise, noise_reason, source, content_fingerprint, importance)
                VALUES (1, 1, 'com.whatsapp', 'Demo Migration 13', 'CR Aarav', 'ok noted', $baseTime, $baseTime, 'hash_v13_m1', 1, 'ACKNOWLEDGEMENT', 'NOTIFICATION', 'fp_v13_1', 0)
                """.trimIndent()
            )
        }

        helper.runMigrationsAndValidate(dbName, 14, true, AppDatabase.MIGRATION_13_14).use { db ->
            db.query("SELECT text, is_noise FROM messages WHERE id = 1").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("ok noted", c.getString(0))
                assertEquals(1, c.getInt(1))
            }
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        val roomDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_13_14)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val repo = MessageRepository(roomDb)
                val approved = repo.approveTrustedSender(
                    groupId = 1L,
                    groupName = "Demo Migration 13",
                    senderName = "CR Aarav",
                    createdAt = baseTime + 1_000L
                )
                assertTrue(approved != null)
                assertEquals(1, repo.observeTrustedSenders().first().size)
                // Existing terse message from CR Aarav is now rescued cleanly
                val visible = repo.observeGroupsWithMessages().first().single().visibleMessages
                assertEquals(1, visible.size)
                assertEquals("ok noted", visible.single().text)

                repo.deleteTrustedSender(approved!!.id)
                assertTrue(repo.observeTrustedSenders().first().isEmpty())
                val hiddenAgain = repo.observeGroupsWithMessages().first().single().hiddenMessages
                assertEquals(1, hiddenAgain.size)
            }
        } finally {
            roomDb.close()
        }
    }

    private fun hasSnapshotDivergence(card: ScheduleCardEntity): Boolean {
        if (card.calendarAddedAt == null) return false
        return card.title != card.calendarSnapshotTitle ||
            card.eventDate != card.calendarSnapshotDate ||
            card.eventTime != card.calendarSnapshotTime ||
            card.venue != card.calendarSnapshotVenue ||
            card.status != card.calendarSnapshotStatus
    }

    private fun istMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZoneId.of("Asia/Kolkata"))
            .toInstant()
            .toEpochMilli()
}
