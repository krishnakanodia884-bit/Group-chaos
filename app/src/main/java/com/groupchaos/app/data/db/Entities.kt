package com.groupchaos.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class MessageSource {
    NOTIFICATION,
    IMPORT
}

@Entity(
    tableName = "groups",
    indices = [
        Index(value = ["package_name", "group_name"], unique = true)
    ]
)
data class GroupEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "package_name")
    val packageName: String,
    @ColumnInfo(name = "group_name")
    val groupName: String,
    @ColumnInfo(name = "subject")
    val subject: String = "",
    @ColumnInfo(name = "is_watched")
    val isWatched: Boolean = false,
    @ColumnInfo(name = "last_captured_at")
    val lastCapturedAt: Long? = null,
    @ColumnInfo(name = "last_live_captured_at")
    val lastLiveCapturedAt: Long? = null,
    @ColumnInfo(name = "last_imported_at")
    val lastImportedAt: Long? = null,
    @ColumnInfo(name = "last_detected_at")
    val lastDetectedAt: Long
)

@Entity(
    tableName = "messages",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["group_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["dedupe_hash"], unique = true),
        Index(value = ["group_id"]),
        Index(value = ["message_time"]),
        Index(value = ["group_id", "is_noise", "message_time"]),
        Index(value = ["group_id", "content_fingerprint", "message_time"])
    ]
)
data class MessageEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "group_id")
    val groupId: Long,
    @ColumnInfo(name = "package_name")
    val packageName: String,
    @ColumnInfo(name = "group_name")
    val groupName: String,
    @ColumnInfo(name = "sender")
    val sender: String,
    @ColumnInfo(name = "text")
    val text: String,
    @ColumnInfo(name = "message_time")
    val messageTime: Long,
    @ColumnInfo(name = "captured_at")
    val capturedAt: Long,
    @ColumnInfo(name = "dedupe_hash")
    val dedupeHash: String,
    @ColumnInfo(name = "is_noise", defaultValue = "0")
    val isNoise: Boolean = false,
    @ColumnInfo(name = "noise_reason")
    val noiseReason: String? = null,
    @ColumnInfo(name = "source", defaultValue = "NOTIFICATION")
    val source: String = MessageSource.NOTIFICATION.name,
    @ColumnInfo(name = "content_fingerprint", defaultValue = "")
    val contentFingerprint: String = ""
)

@Entity(tableName = "capture_health")
data class CaptureHealthEntity(
    @PrimaryKey
    val id: Int = SINGLETON_ID,
    @ColumnInfo(name = "is_listener_connected")
    val isListenerConnected: Boolean = false,
    @ColumnInfo(name = "last_connected_at")
    val lastConnectedAt: Long? = null,
    @ColumnInfo(name = "last_disconnected_at")
    val lastDisconnectedAt: Long? = null
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}

/**
 * Decoupled from [MessageEntity] and [GroupEntity] (no CASCADE delete) so 72-hour message
 * cleanup or toggling groups off never removes saved Vault items.
 */
@Entity(
    tableName = "vault_items",
    indices = [
        Index(value = ["dedupe_key"], unique = true),
        Index(value = ["timestamp"]),
        Index(value = ["type", "timestamp"]),
        Index(value = ["group_id"])
    ]
)
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "type")
    val type: String,
    @ColumnInfo(name = "value")
    val value: String,
    @ColumnInfo(name = "group_id")
    val groupId: Long,
    @ColumnInfo(name = "group_name")
    val groupName: String,
    @ColumnInfo(name = "sender")
    val sender: String,
    @ColumnInfo(name = "timestamp")
    val timestamp: Long,
    @ColumnInfo(name = "dedupe_key")
    val dedupeKey: String,
    @ColumnInfo(name = "matched_uri")
    val matchedUri: String? = null,
    @ColumnInfo(name = "matched_display_name")
    val matchedDisplayName: String? = null,
    @ColumnInfo(name = "match_status")
    val matchStatus: String? = null,
    @ColumnInfo(name = "ocr_flags")
    val ocrFlags: String? = null
)

@Entity(tableName = "deleted_vault_keys")
data class DeletedVaultKeyEntity(
    @PrimaryKey
    @ColumnInfo(name = "dedupe_key")
    val dedupeKey: String,
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long
)

@Entity(
    tableName = "watch_words",
    indices = [
        Index(value = ["normalized_word"], unique = true)
    ]
)
data class WatchWordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "word")
    val word: String,
    @ColumnInfo(name = "normalized_word")
    val normalizedWord: String,
    @ColumnInfo(name = "is_enabled", defaultValue = "1")
    val isEnabled: Boolean = true,
    @ColumnInfo(name = "is_starter", defaultValue = "0")
    val isStarter: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)

/**
 * Decoupled from [MessageEntity] and [GroupEntity] (no CASCADE delete) so 72-hour message
 * cleanup or toggling groups off never wipes extracted schedule/deadline cards.
 */
@Entity(
    tableName = "schedule_cards",
    indices = [
        Index(value = ["group_id"]),
        Index(value = ["type", "status", "event_date"]),
        Index(value = ["status"]),
        Index(value = ["updated_at"])
    ]
)
data class ScheduleCardEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "type")
    val type: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "event_date")
    val eventDate: String? = null,
    @ColumnInfo(name = "event_time")
    val eventTime: String? = null,
    @ColumnInfo(name = "venue")
    val venue: String? = null,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "subject", defaultValue = "")
    val subject: String = "",
    @ColumnInfo(name = "group_id")
    val groupId: Long,
    @ColumnInfo(name = "group_name")
    val groupName: String,
    @ColumnInfo(name = "confidence")
    val confidence: String,
    @ColumnInfo(name = "is_completed", defaultValue = "0")
    val isCompleted: Boolean = false,
    @ColumnInfo(name = "source_sender")
    val sourceSender: String,
    @ColumnInfo(name = "source_time")
    val sourceTime: Long,
    @ColumnInfo(name = "source_excerpt")
    val sourceExcerpt: String,
    @ColumnInfo(name = "source_message_hash", defaultValue = "")
    val sourceMessageHash: String = "",
    @ColumnInfo(name = "edited_fields", defaultValue = "")
    val editedFields: String = "",
    @ColumnInfo(name = "review_reason")
    val reviewReason: String? = null,
    @ColumnInfo(name = "candidate_card_ids", defaultValue = "")
    val candidateCardIds: String = "",
    @ColumnInfo(name = "merged_into_card_id")
    val mergedIntoCardId: Long? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    @ColumnInfo(name = "calendar_added_at")
    val calendarAddedAt: Long? = null,
    @ColumnInfo(name = "calendar_snapshot_title")
    val calendarSnapshotTitle: String? = null,
    @ColumnInfo(name = "calendar_snapshot_date")
    val calendarSnapshotDate: String? = null,
    @ColumnInfo(name = "calendar_snapshot_time")
    val calendarSnapshotTime: String? = null,
    @ColumnInfo(name = "calendar_snapshot_venue")
    val calendarSnapshotVenue: String? = null,
    @ColumnInfo(name = "calendar_snapshot_status")
    val calendarSnapshotStatus: String? = null
)

@Entity(
    tableName = "card_history",
    foreignKeys = [
        ForeignKey(
            entity = ScheduleCardEntity::class,
            parentColumns = ["id"],
            childColumns = ["card_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["card_id", "created_at"])
    ]
)
data class CardHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "card_id")
    val cardId: Long,
    @ColumnInfo(name = "field_changed")
    val fieldChanged: String,
    @ColumnInfo(name = "old_value")
    val oldValue: String? = null,
    @ColumnInfo(name = "new_value")
    val newValue: String? = null,
    @ColumnInfo(name = "source_sender")
    val sourceSender: String,
    @ColumnInfo(name = "source_time")
    val sourceTime: Long,
    @ColumnInfo(name = "source_excerpt")
    val sourceExcerpt: String,
    @ColumnInfo(name = "changed_by_user", defaultValue = "0")
    val changedByUser: Boolean = false,
    @ColumnInfo(name = "action_group_id", defaultValue = "")
    val actionGroupId: String = "",
    @ColumnInfo(name = "created_at")
    val createdAt: Long
)

data class ScheduleCardWithHistory(
    @Embedded val card: ScheduleCardEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "card_id"
    )
    val history: List<CardHistoryEntity>
)
