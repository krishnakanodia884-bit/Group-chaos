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

    @Query("SELECT * FROM groups ORDER BY id ASC")
    suspend fun getAll(): List<GroupEntity>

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
    @Query("SELECT * FROM messages WHERE dedupe_hash = :hash LIMIT 1")
    suspend fun findByHash(hash: String): MessageEntity?

    @Query("SELECT * FROM messages WHERE group_id = :groupId AND (message_time < :time OR (message_time = :time AND id < :currentId)) ORDER BY message_time DESC, id DESC LIMIT 1")
    suspend fun findPreviousInGroup(groupId: Long, time: Long, currentId: Long): MessageEntity?

    /**
     * Returns up to [limit] same-group context messages within [minTime]..[maxTime] excluding
     * the current message, ordered newest-first so callers can reverse into chronological
     * `(message_time ASC, id ASC)` order.
     */
    @Query(
        "SELECT * FROM messages WHERE group_id = :groupId " +
            "AND message_time BETWEEN :minTime AND :maxTime " +
            "AND NOT (message_time = :maxTime AND id = :currentId) " +
            "ORDER BY message_time DESC, id DESC LIMIT :limit"
    )
    suspend fun findRecentContextInGroup(
        groupId: Long,
        minTime: Long,
        maxTime: Long,
        currentId: Long,
        limit: Int = 10
    ): List<MessageEntity>

    @Query("UPDATE messages SET importance = :importance WHERE id = :id")
    suspend fun setImportance(id: Long, importance: Int)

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

    @Query("SELECT * FROM vault_items ORDER BY timestamp ASC, id ASC")
    suspend fun getAll(): List<VaultItemEntity>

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

    @Query("SELECT * FROM deleted_vault_keys ORDER BY deleted_at ASC")
    suspend fun getAllDeletedKeys(): List<DeletedVaultKeyEntity>

    @Query("DELETE FROM deleted_vault_keys")
    suspend fun deleteAllDeletedKeys()

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM vault_items")
    suspend fun deleteAll()
}

@Dao
interface WatchWordDao {
    @Query("SELECT word FROM watch_words")
    suspend fun getAllWords(): List<String>

    @Query("SELECT * FROM watch_words ORDER BY is_starter ASC, created_at DESC, id DESC")
    fun observeAll(): Flow<List<WatchWordEntity>>

    @Query("SELECT * FROM watch_words ORDER BY id ASC")
    suspend fun getAll(): List<WatchWordEntity>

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
    @Query("SELECT * FROM schedule_cards ORDER BY created_at ASC, id ASC")
    suspend fun getAllWithHistory(): List<ScheduleCardWithHistory>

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

    @Query(
        "UPDATE card_history SET source_excerpt = '' " +
            "WHERE source_time < :cutoffMillis AND created_at < :cutoffMillis AND source_excerpt != ''"
    )
    suspend fun redactExpiredHistoryExcerpts(cutoffMillis: Long): Int

    @Query("DELETE FROM schedule_cards WHERE id = :id")
    suspend fun deleteCardById(id: Long)

    @Query("DELETE FROM card_history")
    suspend fun deleteAllHistory()

    @Query("DELETE FROM schedule_cards")
    suspend fun deleteAllCards()
}

@Dao
interface ContextLinkDao {
    @Query("SELECT * FROM context_links ORDER BY created_at DESC, id DESC")
    fun observeAll(): Flow<List<ContextLinkEntity>>

    @Query("SELECT * FROM context_links ORDER BY created_at ASC, id ASC")
    suspend fun getAll(): List<ContextLinkEntity>

    @Query("SELECT * FROM context_links WHERE group_id = :groupId ORDER BY created_at DESC, id DESC")
    suspend fun findByGroup(groupId: Long): List<ContextLinkEntity>

    @Query("SELECT * FROM context_links WHERE card_id = :cardId ORDER BY created_at ASC, id ASC")
    suspend fun findByCardId(cardId: Long): List<ContextLinkEntity>

    @Query(
        "SELECT * FROM context_links WHERE group_id = :groupId " +
            "AND source_message_hash = :sourceHash ORDER BY created_at ASC, id ASC"
    )
    suspend fun findBySourceHash(groupId: Long, sourceHash: String): List<ContextLinkEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: ContextLinkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReplace(entity: ContextLinkEntity): Long

    @Query("UPDATE context_links SET processing_state = :state WHERE card_id = :cardId")
    suspend fun updateStateByCardId(cardId: Long, state: String)

    @Query("UPDATE context_links SET processing_state = :state WHERE id = :id")
    suspend fun updateStateById(id: Long, state: String)

    @Query("UPDATE context_links SET evidence_summary = :evidenceSummary WHERE id = :id")
    suspend fun updateEvidenceSummaryById(id: Long, evidenceSummary: String)

    /**
     * Deletes expired unconfirmed, dismissed, rejected, or orphan context links whose
     * [ContextLinkEntity.expiresAt] is older than [cutoffMillis].
     */
    @Query(
        "DELETE FROM context_links WHERE expires_at < :cutoffMillis " +
            "AND (processing_state != 'CONFIRMED' OR card_id IS NULL)"
    )
    suspend fun deleteExpired(cutoffMillis: Long): Int

    /**
     * Redacts copied message text and cue tokens from expired confirmed context links while
     * preserving non-text association metadata.
     */
    @Query(
        "UPDATE context_links SET evidence_summary = '', cue_token = '' " +
            "WHERE expires_at < :cutoffMillis AND processing_state = 'CONFIRMED' AND card_id IS NOT NULL " +
            "AND (evidence_summary != '' OR cue_token != '')"
    )
    suspend fun redactExpiredConfirmedEvidence(cutoffMillis: Long): Int

    @Query("DELETE FROM context_links")
    suspend fun deleteAll()
}

@Dao
interface ContextFeedbackDao {
    @Query("SELECT * FROM context_feedback ORDER BY created_at DESC, id DESC")
    fun observeAll(): Flow<List<ContextFeedbackEntity>>

    @Query("SELECT * FROM context_feedback ORDER BY created_at DESC, id DESC")
    suspend fun getAll(): List<ContextFeedbackEntity>

    @Query("SELECT * FROM context_feedback WHERE group_id = :groupId ORDER BY created_at DESC, id DESC")
    suspend fun findForGroup(groupId: Long): List<ContextFeedbackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ContextFeedbackEntity): Long

    @Query("DELETE FROM context_feedback WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query(
        "UPDATE context_feedback SET evidence_summary = '' " +
            "WHERE created_at < :cutoffMillis AND evidence_summary != ''"
    )
    suspend fun redactExpiredEvidence(cutoffMillis: Long): Int

    @Query("DELETE FROM context_feedback")
    suspend fun deleteAll()
}

@Dao
interface TrustedSenderDao {
    @Query("SELECT * FROM trusted_senders ORDER BY created_at DESC, id DESC")
    fun observeAll(): Flow<List<TrustedSenderEntity>>

    @Query("SELECT * FROM trusted_senders ORDER BY created_at ASC, id ASC")
    suspend fun getAll(): List<TrustedSenderEntity>

    @Query("SELECT * FROM trusted_senders WHERE group_id = :groupId ORDER BY created_at DESC, id DESC")
    suspend fun findByGroupId(groupId: Long): List<TrustedSenderEntity>

    @Query("SELECT * FROM trusted_senders WHERE group_id = :groupId AND normalized_sender = :normalizedSender LIMIT 1")
    suspend fun findByKey(groupId: Long, normalizedSender: String): TrustedSenderEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: TrustedSenderEntity): Long

    @Query("DELETE FROM trusted_senders WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trusted_senders")
    suspend fun deleteAll()
}
