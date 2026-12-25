package com.groupchaos.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.groupchaos.app.alerts.KeywordMatcher

@Database(
    entities = [
        GroupEntity::class,
        MessageEntity::class,
        CaptureHealthEntity::class,
        VaultItemEntity::class,
        DeletedVaultKeyEntity::class,
        WatchWordEntity::class,
        ScheduleCardEntity::class,
        CardHistoryEntity::class
    ],
    version = 10,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun groupDao(): GroupDao
    abstract fun messageDao(): MessageDao
    abstract fun captureHealthDao(): CaptureHealthDao
    abstract fun vaultDao(): VaultDao
    abstract fun watchWordDao(): WatchWordDao
    abstract fun scheduleCardDao(): ScheduleCardDao

    companion object {
        private const val DATABASE_NAME = "group_chaos.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE groups ADD COLUMN last_live_captured_at INTEGER")
                db.execSQL("UPDATE groups SET last_live_captured_at = last_captured_at")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS capture_health (
                        id INTEGER NOT NULL,
                        is_listener_connected INTEGER NOT NULL,
                        last_connected_at INTEGER,
                        last_disconnected_at INTEGER,
                        PRIMARY KEY(id)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "INSERT OR IGNORE INTO capture_health (id, is_listener_connected, last_connected_at, last_disconnected_at) VALUES (1, 0, NULL, NULL)"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN is_noise INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN noise_reason TEXT")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_messages_group_id_is_noise_message_time ON messages (group_id, is_noise, message_time)"
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS vault_items (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        type TEXT NOT NULL,
                        value TEXT NOT NULL,
                        group_id INTEGER NOT NULL,
                        group_name TEXT NOT NULL,
                        sender TEXT NOT NULL,
                        timestamp INTEGER NOT NULL,
                        dedupe_key TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_vault_items_dedupe_key ON vault_items (dedupe_key)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_vault_items_timestamp ON vault_items (timestamp)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_vault_items_type_timestamp ON vault_items (type, timestamp)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_vault_items_group_id ON vault_items (group_id)"
                )
            }
        }

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS watch_words (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        word TEXT NOT NULL,
                        normalized_word TEXT NOT NULL,
                        is_enabled INTEGER NOT NULL DEFAULT 1,
                        is_starter INTEGER NOT NULL DEFAULT 0,
                        created_at INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS index_watch_words_normalized_word ON watch_words (normalized_word)"
                )
                seedStarterWatchWordsSql(db)
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE groups ADD COLUMN last_imported_at INTEGER")
                db.execSQL("ALTER TABLE messages ADD COLUMN source TEXT NOT NULL DEFAULT 'NOTIFICATION'")
                db.execSQL("ALTER TABLE messages ADD COLUMN content_fingerprint TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_messages_group_id_content_fingerprint_message_time ON messages (group_id, content_fingerprint, message_time)"
                )
            }
        }

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vault_items ADD COLUMN matched_uri TEXT")
                db.execSQL("ALTER TABLE vault_items ADD COLUMN matched_display_name TEXT")
                db.execSQL("ALTER TABLE vault_items ADD COLUMN match_status TEXT")
                db.execSQL("ALTER TABLE vault_items ADD COLUMN ocr_flags TEXT")
            }
        }

        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS deleted_vault_keys (
                        dedupe_key TEXT NOT NULL PRIMARY KEY,
                        deleted_at INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS schedule_cards (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        type TEXT NOT NULL,
                        title TEXT NOT NULL,
                        event_date TEXT,
                        event_time TEXT,
                        venue TEXT,
                        status TEXT NOT NULL,
                        subject TEXT NOT NULL DEFAULT '',
                        group_id INTEGER NOT NULL,
                        group_name TEXT NOT NULL,
                        confidence TEXT NOT NULL,
                        is_completed INTEGER NOT NULL DEFAULT 0,
                        source_sender TEXT NOT NULL,
                        source_time INTEGER NOT NULL,
                        source_excerpt TEXT NOT NULL,
                        source_message_hash TEXT NOT NULL DEFAULT '',
                        edited_fields TEXT NOT NULL DEFAULT '',
                        review_reason TEXT,
                        candidate_card_ids TEXT NOT NULL DEFAULT '',
                        merged_into_card_id INTEGER,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_schedule_cards_group_id ON schedule_cards (group_id)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_schedule_cards_type_status_event_date ON schedule_cards (type, status, event_date)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_schedule_cards_status ON schedule_cards (status)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_schedule_cards_updated_at ON schedule_cards (updated_at)"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS card_history (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        card_id INTEGER NOT NULL,
                        field_changed TEXT NOT NULL,
                        old_value TEXT,
                        new_value TEXT,
                        source_sender TEXT NOT NULL,
                        source_time INTEGER NOT NULL,
                        source_excerpt TEXT NOT NULL,
                        changed_by_user INTEGER NOT NULL DEFAULT 0,
                        action_group_id TEXT NOT NULL DEFAULT '',
                        created_at INTEGER NOT NULL,
                        FOREIGN KEY(card_id) REFERENCES schedule_cards(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_card_history_card_id_created_at ON card_history (card_id, created_at)"
                )
            }
        }

        val MIGRATION_9_10: Migration = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE schedule_cards ADD COLUMN calendar_added_at INTEGER")
                db.execSQL("ALTER TABLE schedule_cards ADD COLUMN calendar_snapshot_title TEXT")
                db.execSQL("ALTER TABLE schedule_cards ADD COLUMN calendar_snapshot_date TEXT")
                db.execSQL("ALTER TABLE schedule_cards ADD COLUMN calendar_snapshot_time TEXT")
                db.execSQL("ALTER TABLE schedule_cards ADD COLUMN calendar_snapshot_venue TEXT")
                db.execSQL("ALTER TABLE schedule_cards ADD COLUMN calendar_snapshot_status TEXT")
            }
        }

        internal fun seedStarterWatchWordsSql(
            db: SupportSQLiteDatabase,
            baseTimestamp: Long = System.currentTimeMillis()
        ) {
            KeywordMatcher.STARTER_WORDS.forEachIndexed { index, word ->
                val normalized = KeywordMatcher.normalizeKey(word)
                db.execSQL(
                    "INSERT OR IGNORE INTO watch_words (word, normalized_word, is_enabled, is_starter, created_at) VALUES (?, ?, 1, 1, ?)",
                    arrayOf<Any>(word, normalized, baseTimestamp - index)
                )
            }
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10
                    )
                    .addCallback(
                        object : Callback() {
                            override fun onCreate(db: SupportSQLiteDatabase) {
                                super.onCreate(db)
                                seedStarterWatchWordsSql(db)
                            }
                        }
                    )
                    .build()
                    .also { instance = it }
            }
        }
    }
}
