package com.groupchaos.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface GroupDao {
    @Query("SELECT * FROM groups ORDER BY is_watched DESC, last_detected_at DESC, group_name ASC")
    fun observeAll(): Flow<List<GroupEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(group: GroupEntity): Long

    @Query("SELECT * FROM groups WHERE package_name = :packageName AND group_name = :groupName LIMIT 1")
    suspend fun findByKey(packageName: String, groupName: String): GroupEntity?

    @Query("SELECT * FROM groups WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): GroupEntity?

    @Query("UPDATE groups SET last_detected_at = :detectedAt WHERE id = :id")
    suspend fun updateLastDetectedAt(id: Long, detectedAt: Long)

    @Query("UPDATE groups SET last_captured_at = :capturedAt, last_live_captured_at = :capturedAt WHERE id = :id")
    suspend fun updateLiveCaptureTimestamps(id: Long, capturedAt: Long)

    @Query("UPDATE groups SET last_imported_at = :importedAt WHERE id = :id")
    suspend fun updateImportedTimestamp(id: Long, importedAt: Long)

    @Query("UPDATE groups SET is_watched = :watched WHERE id = :id")
    suspend fun setWatched(id: Long, watched: Boolean)

    @Query("UPDATE groups SET subject = :subject WHERE id = :id")
    suspend fun updateSubject(id: Long, subject: String)

    @Query("DELETE FROM groups")
    suspend fun deleteAll()
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages ORDER BY message_time DESC, id DESC")
    fun observeAll(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages")
    suspend fun getAll(): List<MessageEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(message: MessageEntity): Long

    @Query("UPDATE messages SET is_noise = :isNoise, noise_reason = :noiseReason WHERE id = :id")
    suspend fun updateNoiseStatus(id: Long, isNoise: Boolean, noiseReason: String?)

    @Query("UPDATE messages SET content_fingerprint = :fingerprint WHERE id = :id")
    suspend fun updateContentFingerprint(id: Long, fingerprint: String)

    @Query(
        "SELECT * FROM messages WHERE group_id = :groupId " +
            "AND content_fingerprint = :fingerprint " +
            "AND message_time BETWEEN :minTime AND :maxTime"
    )
    suspend fun findFingerprintMatchesInWindow(
        groupId: Long,
        fingerprint: String,
        minTime: Long,
        maxTime: Long
    ): List<MessageEntity>

    @Query("DELETE FROM messages WHERE message_time < :cutoffMillis OR captured_at < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM messages")
    suspend fun deleteAll()
}

@Dao
interface CaptureHealthDao {
    @Query("SELECT * FROM capture_health WHERE id = 1 LIMIT 1")
    fun observeHealth(): Flow<CaptureHealthEntity?>

    @Query(
        "INSERT OR IGNORE INTO capture_health (id, is_listener_connected, last_connected_at, last_disconnected_at) " +
            "VALUES (1, 0, NULL, NULL)"
    )
    suspend fun ensureRowExists()

    @Query("UPDATE capture_health SET is_listener_connected = 1, last_connected_at = :timestamp WHERE id = 1")
    suspend fun markConnected(timestamp: Long)

    @Query("UPDATE capture_health SET is_listener_connected = 0, last_disconnected_at = :timestamp WHERE id = 1")
    suspend fun markDisconnected(timestamp: Long)

    @Query("UPDATE capture_health SET is_listener_connected = 0 WHERE id = 1")
    suspend fun markPermissionRevoked()

    @Query("UPDATE capture_health SET last_connected_at = NULL, last_disconnected_at = NULL WHERE id = 1")
    suspend fun clearTimestamps()
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY timestamp DESC, id DESC")
    fun observeAll(): Flow<List<VaultItemEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(item: VaultItemEntity): Long

    @Query("SELECT * FROM vault_items WHERE type = 'PHOTO' AND match_status IS NULL ORDER BY timestamp DESC")
    suspend fun getUnmatchedPhotoItems(): List<VaultItemEntity>

    @Query(
        "UPDATE vault_items SET matched_uri = :matchedUri, matched_display_name = :matchedDisplayName, " +
            "match_status = :matchStatus, ocr_flags = :ocrFlags WHERE id = :id"
    )
    suspend fun updatePhotoMatch(
        id: Long,
        matchedUri: String?,
        matchedDisplayName: String?,
        matchStatus: String?,
        ocrFlags: String?
    )

    @Query("UPDATE vault_items SET match_status = :matchStatus WHERE id = :id")
    suspend fun updatePhotoMatchStatus(id: Long, matchStatus: String)

    @Query("SELECT dedupe_key FROM vault_items WHERE id = :id LIMIT 1")
    suspend fun findDedupeKeyById(id: Long): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeletedKey(entity: DeletedVaultKeyEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM deleted_vault_keys WHERE dedupe_key = :dedupeKey)")
    suspend fun isKeyDeleted(dedupeKey: String): Boolean

    @Query("DELETE FROM deleted_vault_keys")
    suspend fun deleteAllDeletedKeys()

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM vault_items")
    suspend fun deleteAll()
}

@Dao
interface WatchWordDao {
    @Query("SELECT * FROM watch_words ORDER BY is_starter ASC, created_at DESC, id DESC")
    fun observeAll(): Flow<List<WatchWordEntity>>

    @Query("SELECT word FROM watch_words WHERE is_enabled = 1 ORDER BY is_starter ASC, created_at DESC, id DESC")
    suspend fun getEnabledWords(): List<String>

    @Query("SELECT * FROM watch_words WHERE normalized_word = :normalizedWord LIMIT 1")
    suspend fun findByNormalizedWord(normalizedWord: String): WatchWordEntity?

    @Query("SELECT * FROM watch_words WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): WatchWordEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: WatchWordEntity): Long

    @Query("UPDATE watch_words SET word = :word, normalized_word = :normalizedWord, is_starter = 0 WHERE id = :id")
    suspend fun updateWord(id: Long, word: String, normalizedWord: String)

    @Query("UPDATE watch_words SET is_enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM watch_words WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM watch_words")
    suspend fun deleteAll()
}

@Dao
interface ScheduleCardDao {
    @Transaction
    @Query("SELECT * FROM schedule_cards WHERE merged_into_card_id IS NULL ORDER BY updated_at DESC, id DESC")
    fun observeAllWithHistory(): Flow<List<ScheduleCardWithHistory>>

    @Transaction
    @Query("SELECT * FROM schedule_cards WHERE id = :id LIMIT 1")
    suspend fun findWithHistoryById(id: Long): ScheduleCardWithHistory?

    @Query("SELECT * FROM schedule_cards WHERE group_id = :groupId AND merged_into_card_id IS NULL ORDER BY updated_at DESC, id DESC")
    suspend fun findActiveByGroupId(groupId: Long): List<ScheduleCardEntity>

    @Query("SELECT * FROM schedule_cards WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): ScheduleCardEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM schedule_cards WHERE source_message_hash = :hash AND source_message_hash != '')")
    suspend fun hasCardForMessageHash(hash: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM card_history WHERE action_group_id = :actionGroupId AND action_group_id != '')")
    suspend fun hasAnyHistoryActionGroup(actionGroupId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM card_history WHERE card_id = :cardId AND action_group_id = :actionGroupId AND action_group_id != '')")
    suspend fun hasHistoryActionGroup(cardId: Long, actionGroupId: String): Boolean

    @Insert
    suspend fun insertCard(card: ScheduleCardEntity): Long

    @Update
    suspend fun updateCard(card: ScheduleCardEntity)

    @Query(
        "UPDATE schedule_cards SET " +
            "calendar_added_at = :calendarAddedAt, " +
            "calendar_snapshot_title = :snapshotTitle, " +
            "calendar_snapshot_date = :snapshotDate, " +
            "calendar_snapshot_time = :snapshotTime, " +
            "calendar_snapshot_venue = :snapshotVenue, " +
            "calendar_snapshot_status = :snapshotStatus " +
            "WHERE id = :cardId"
    )
    suspend fun updateCalendarSnapshot(
        cardId: Long,
        calendarAddedAt: Long?,
        snapshotTitle: String?,
        snapshotDate: String?,
        snapshotTime: String?,
        snapshotVenue: String?,
        snapshotStatus: String?
    )

    @Insert
    suspend fun insertHistory(entries: List<CardHistoryEntity>): List<Long>

    @Query("SELECT * FROM card_history WHERE card_id = :cardId ORDER BY created_at DESC, id DESC")
    suspend fun getHistoryForCard(cardId: Long): List<CardHistoryEntity>

    @Query("DELETE FROM card_history WHERE id IN (:ids)")
    suspend fun deleteHistoryByIds(ids: List<Long>)

    @Query("DELETE FROM schedule_cards WHERE id = :id")
    suspend fun deleteCardById(id: Long)

    @Query("DELETE FROM card_history")
    suspend fun deleteAllHistory()

    @Query("DELETE FROM schedule_cards")
    suspend fun deleteAllCards()
}
