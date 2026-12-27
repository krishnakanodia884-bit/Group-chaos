package com.groupchaos.app.privacy

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class BackupSettingsSnapshot(
    val themeModeKey: String,
    val widgetHideDetails: Boolean,
    val communityKeywordsEnabled: Boolean
)

data class BackupGroupRecord(
    val originalId: Long,
    val packageName: String,
    val groupName: String,
    val subject: String,
    val isWatched: Boolean,
    val lastCapturedAt: Long?,
    val lastLiveCapturedAt: Long?,
    val lastImportedAt: Long?,
    val lastDetectedAt: Long
)

data class BackupWatchWordRecord(
    val word: String,
    val normalizedWord: String,
    val isEnabled: Boolean,
    val isStarter: Boolean,
    val createdAt: Long
)

data class BackupVaultItemRecord(
    val type: String,
    val value: String,
    val originalGroupId: Long,
    val packageName: String,
    val groupName: String,
    val sender: String,
    val timestamp: Long,
    val dedupeKey: String,
    val matchedUri: String?,
    val matchedDisplayName: String?,
    val matchStatus: String?,
    val ocrFlags: String?
)

data class BackupDeletedVaultKeyRecord(
    val dedupeKey: String,
    val deletedAt: Long
)

data class BackupCardHistoryRecord(
    val fieldChanged: String,
    val oldValue: String?,
    val newValue: String?,
    val sourceSender: String,
    val sourceTime: Long,
    val sourceExcerpt: String,
    val changedByUser: Boolean,
    val actionGroupId: String,
    val createdAt: Long
)

data class BackupCardRecord(
    val originalId: Long,
    val originalGroupId: Long,
    val packageName: String,
    val groupName: String,
    val type: String,
    val title: String,
    val eventDate: String?,
    val eventTime: String?,
    val venue: String?,
    val status: String,
    val subject: String,
    val confidence: String,
    val isCompleted: Boolean,
    val sourceSender: String,
    val sourceTime: Long,
    val sourceExcerpt: String,
    val sourceMessageHash: String,
    val editedFields: String,
    val userConfirmed: Boolean,
    val reviewReason: String?,
    val candidateCardIds: String,
    val mergedIntoCardId: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val calendarAddedAt: Long?,
    val calendarSnapshotTitle: String?,
    val calendarSnapshotDate: String?,
    val calendarSnapshotTime: String?,
    val calendarSnapshotVenue: String?,
    val calendarSnapshotStatus: String?,
    val history: List<BackupCardHistoryRecord>
)

data class BackupContextLinkRecord(
    val originalGroupId: Long,
    val packageName: String,
    val groupName: String,
    val sourceMessageHash: String,
    val rootMessageHash: String,
    val originalCardId: Long?,
    val relationshipType: String,
    val confidence: String,
    val processingState: String,
    val rejectedValue: String?,
    val proposedValue: String?,
    val evidenceSummary: String,
    val cueToken: String,
    val createdAt: Long,
    val expiresAt: Long
)

data class BackupContextFeedbackRecord(
    val originalGroupId: Long,
    val packageName: String,
    val groupName: String,
    val originalCardId: Long?,
    val relationshipType: String,
    val cueToken: String,
    val verdict: String,
    val evidenceSummary: String,
    val createdAt: Long
)

data class BackupTrustedSenderRecord(
    val originalGroupId: Long,
    val packageName: String,
    val groupName: String,
    val senderName: String,
    val normalizedSender: String,
    val createdAt: Long
)

data class LocalBackupSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAt: Long,
    val settings: BackupSettingsSnapshot,
    val groups: List<BackupGroupRecord>,
    val watchWords: List<BackupWatchWordRecord>,
    val vaultItems: List<BackupVaultItemRecord>,
    val deletedVaultKeys: List<BackupDeletedVaultKeyRecord>,
    val scheduleCards: List<BackupCardRecord>,
    val contextLinks: List<BackupContextLinkRecord>,
    val contextFeedback: List<BackupContextFeedbackRecord>,
    val trustedSenders: List<BackupTrustedSenderRecord> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class BackupRestoreSummary(
    val groupsRestored: Int,
    val watchWordsRestored: Int,
    val vaultItemsRestored: Int,
    val deletedKeysRestored: Int,
    val cardsRestored: Int,
    val contextLinksRestored: Int,
    val contextFeedbackRestored: Int,
    val trustedSendersRestored: Int = 0
)

/**
 * Private JSON codec for user-initiated local backup export & restore.
 * Raw chat messages (`messages` table) and crash diagnostics are intentionally excluded.
 */
object LocalBackupCodec {

    const val MAX_BACKUP_JSON_CHARS = 20 * 1024 * 1024

    fun encodeToJson(snapshot: LocalBackupSnapshot): String {
        val root = JSONObject()
        root.put("schemaVersion", snapshot.schemaVersion)
        root.put("exportedAt", snapshot.exportedAt)

        root.put(
            "settings",
            JSONObject().apply {
                put("themeModeKey", snapshot.settings.themeModeKey)
                put("widgetHideDetails", snapshot.settings.widgetHideDetails)
                put("communityKeywordsEnabled", snapshot.settings.communityKeywordsEnabled)
            }
        )

        root.put(
            "groups",
            JSONArray().apply {
                snapshot.groups.forEach { g ->
                    put(
                        JSONObject().apply {
                            put("originalId", g.originalId)
                            put("packageName", g.packageName)
                            put("groupName", g.groupName)
                            put("subject", g.subject)
                            put("isWatched", g.isWatched)
                            put("lastCapturedAt", g.lastCapturedAt ?: JSONObject.NULL)
                            put("lastLiveCapturedAt", g.lastLiveCapturedAt ?: JSONObject.NULL)
                            put("lastImportedAt", g.lastImportedAt ?: JSONObject.NULL)
                            put("lastDetectedAt", g.lastDetectedAt)
                        }
                    )
                }
            }
        )

        root.put(
            "watchWords",
            JSONArray().apply {
                snapshot.watchWords.forEach { w ->
                    put(
                        JSONObject().apply {
                            put("word", w.word)
                            put("normalizedWord", w.normalizedWord)
                            put("isEnabled", w.isEnabled)
                            put("isStarter", w.isStarter)
                            put("createdAt", w.createdAt)
                        }
                    )
                }
            }
        )

        root.put(
            "vaultItems",
            JSONArray().apply {
                snapshot.vaultItems.forEach { v ->
                    put(
                        JSONObject().apply {
                            put("type", v.type)
                            put("value", v.value)
                            put("originalGroupId", v.originalGroupId)
                            put("packageName", v.packageName)
                            put("groupName", v.groupName)
                            put("sender", v.sender)
                            put("timestamp", v.timestamp)
                            put("dedupeKey", v.dedupeKey)
                            put("matchedUri", v.matchedUri ?: JSONObject.NULL)
                            put("matchedDisplayName", v.matchedDisplayName ?: JSONObject.NULL)
                            put("matchStatus", v.matchStatus ?: JSONObject.NULL)
                            put("ocrFlags", v.ocrFlags ?: JSONObject.NULL)
                        }
                    )
                }
            }
        )

        root.put(
            "deletedVaultKeys",
            JSONArray().apply {
                snapshot.deletedVaultKeys.forEach { k ->
                    put(
                        JSONObject().apply {
                            put("dedupeKey", k.dedupeKey)
                            put("deletedAt", k.deletedAt)
                        }
                    )
                }
            }
        )

        root.put(
            "scheduleCards",
            JSONArray().apply {
                snapshot.scheduleCards.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("originalId", c.originalId)
                            put("originalGroupId", c.originalGroupId)
                            put("packageName", c.packageName)
                            put("groupName", c.groupName)
                            put("type", c.type)
                            put("title", c.title)
                            put("eventDate", c.eventDate ?: JSONObject.NULL)
                            put("eventTime", c.eventTime ?: JSONObject.NULL)
                            put("venue", c.venue ?: JSONObject.NULL)
                            put("status", c.status)
                            put("subject", c.subject)
                            put("confidence", c.confidence)
                            put("isCompleted", c.isCompleted)
                            put("sourceSender", c.sourceSender)
                            put("sourceTime", c.sourceTime)
                            put("sourceExcerpt", c.sourceExcerpt)
                            put("sourceMessageHash", c.sourceMessageHash)
                            put("editedFields", c.editedFields)
                            put("userConfirmed", c.userConfirmed)
                            put("reviewReason", c.reviewReason ?: JSONObject.NULL)
                            put("candidateCardIds", c.candidateCardIds)
                            put("mergedIntoCardId", c.mergedIntoCardId ?: JSONObject.NULL)
                            put("createdAt", c.createdAt)
                            put("updatedAt", c.updatedAt)
                            put("calendarAddedAt", c.calendarAddedAt ?: JSONObject.NULL)
                            put("calendarSnapshotTitle", c.calendarSnapshotTitle ?: JSONObject.NULL)
                            put("calendarSnapshotDate", c.calendarSnapshotDate ?: JSONObject.NULL)
                            put("calendarSnapshotTime", c.calendarSnapshotTime ?: JSONObject.NULL)
                            put("calendarSnapshotVenue", c.calendarSnapshotVenue ?: JSONObject.NULL)
                            put("calendarSnapshotStatus", c.calendarSnapshotStatus ?: JSONObject.NULL)
                            put(
                                "history",
                                JSONArray().apply {
                                    c.history.forEach { h ->
                                        put(
                                            JSONObject().apply {
                                                put("fieldChanged", h.fieldChanged)
                                                put("oldValue", h.oldValue ?: JSONObject.NULL)
                                                put("newValue", h.newValue ?: JSONObject.NULL)
                                                put("sourceSender", h.sourceSender)
                                                put("sourceTime", h.sourceTime)
                                                put("sourceExcerpt", h.sourceExcerpt)
                                                put("changedByUser", h.changedByUser)
                                                put("actionGroupId", h.actionGroupId)
                                                put("createdAt", h.createdAt)
                                            }
                                        )
                                    }
                                }
                            )
                        }
                    )
                }
            }
        )

        root.put(
            "contextLinks",
            JSONArray().apply {
                snapshot.contextLinks.forEach { link ->
                    put(
                        JSONObject().apply {
                            put("originalGroupId", link.originalGroupId)
                            put("packageName", link.packageName)
                            put("groupName", link.groupName)
                            put("sourceMessageHash", link.sourceMessageHash)
                            put("rootMessageHash", link.rootMessageHash)
                            put("originalCardId", link.originalCardId ?: JSONObject.NULL)
                            put("relationshipType", link.relationshipType)
                            put("confidence", link.confidence)
                            put("processingState", link.processingState)
                            put("rejectedValue", link.rejectedValue ?: JSONObject.NULL)
                            put("proposedValue", link.proposedValue ?: JSONObject.NULL)
                            put("evidenceSummary", link.evidenceSummary)
                            put("cueToken", link.cueToken)
                            put("createdAt", link.createdAt)
                            put("expiresAt", link.expiresAt)
                        }
                    )
                }
            }
        )

        root.put(
            "contextFeedback",
            JSONArray().apply {
                snapshot.contextFeedback.forEach { fb ->
                    put(
                        JSONObject().apply {
                            put("originalGroupId", fb.originalGroupId)
                            put("packageName", fb.packageName)
                            put("groupName", fb.groupName)
                            put("originalCardId", fb.originalCardId ?: JSONObject.NULL)
                            put("relationshipType", fb.relationshipType)
                            put("cueToken", fb.cueToken)
                            put("verdict", fb.verdict)
                            put("evidenceSummary", fb.evidenceSummary)
                            put("createdAt", fb.createdAt)
                        }
                    )
                }
            }
        )

        root.put(
            "trustedSenders",
            JSONArray().apply {
                snapshot.trustedSenders.forEach { ts ->
                    put(
                        JSONObject().apply {
                            put("originalGroupId", ts.originalGroupId)
                            put("packageName", ts.packageName)
                            put("groupName", ts.groupName)
                            put("senderName", ts.senderName)
                            put("normalizedSender", ts.normalizedSender)
                            put("createdAt", ts.createdAt)
                        }
                    )
                }
            }
        )

        return root.toString(2)
    }

    fun decodeFromJson(rawJson: String): LocalBackupSnapshot {
        if (rawJson.length > MAX_BACKUP_JSON_CHARS) {
            throw IllegalArgumentException("Backup file is too large.")
        }
        val root = try {
            JSONObject(rawJson)
        } catch (e: JSONException) {
            throw IllegalArgumentException("Invalid backup JSON format.", e)
        }
        val schemaVersion = root.optInt("schemaVersion", -1)
        if (schemaVersion != LocalBackupSnapshot.CURRENT_SCHEMA_VERSION) {
            throw IllegalArgumentException("Unsupported backup version: $schemaVersion.")
        }
        val settingsObj = root.optJSONObject("settings")
            ?: throw IllegalArgumentException("Backup settings section is missing.")
        val groupsArr = root.optJSONArray("groups") ?: JSONArray()
        val watchWordsArr = root.optJSONArray("watchWords") ?: JSONArray()
        val vaultArr = root.optJSONArray("vaultItems") ?: JSONArray()
        val deletedKeysArr = root.optJSONArray("deletedVaultKeys") ?: JSONArray()
        val cardsArr = root.optJSONArray("scheduleCards") ?: JSONArray()
        val linksArr = root.optJSONArray("contextLinks") ?: JSONArray()
        val feedbackArr = root.optJSONArray("contextFeedback") ?: JSONArray()
        val trustedSendersArr = root.optJSONArray("trustedSenders") ?: JSONArray()

        return LocalBackupSnapshot(
            schemaVersion = schemaVersion,
            exportedAt = root.optLong("exportedAt", 0L),
            settings = BackupSettingsSnapshot(
                themeModeKey = settingsObj.optString("themeModeKey", "system"),
                widgetHideDetails = settingsObj.optBoolean("widgetHideDetails", false),
                communityKeywordsEnabled = settingsObj.optBoolean("communityKeywordsEnabled", false)
            ),
            groups = buildList {
                for (i in 0 until groupsArr.length()) {
                    val o = groupsArr.getJSONObject(i)
                    add(
                        BackupGroupRecord(
                            originalId = o.getLong("originalId"),
                            packageName = o.getString("packageName"),
                            groupName = o.getString("groupName"),
                            subject = o.optString("subject", ""),
                            isWatched = o.optBoolean("isWatched", false),
                            lastCapturedAt = o.optNullableLong("lastCapturedAt"),
                            lastLiveCapturedAt = o.optNullableLong("lastLiveCapturedAt"),
                            lastImportedAt = o.optNullableLong("lastImportedAt"),
                            lastDetectedAt = o.getLong("lastDetectedAt")
                        )
                    )
                }
            },
            watchWords = buildList {
                for (i in 0 until watchWordsArr.length()) {
                    val o = watchWordsArr.getJSONObject(i)
                    add(
                        BackupWatchWordRecord(
                            word = o.getString("word"),
                            normalizedWord = o.getString("normalizedWord"),
                            isEnabled = o.optBoolean("isEnabled", true),
                            isStarter = o.optBoolean("isStarter", false),
                            createdAt = o.optLong("createdAt", 0L)
                        )
                    )
                }
            },
            vaultItems = buildList {
                for (i in 0 until vaultArr.length()) {
                    val o = vaultArr.getJSONObject(i)
                    add(
                        BackupVaultItemRecord(
                            type = o.getString("type"),
                            value = o.getString("value"),
                            originalGroupId = o.optLong("originalGroupId", 0L),
                            packageName = o.optString("packageName", "com.whatsapp"),
                            groupName = o.getString("groupName"),
                            sender = o.getString("sender"),
                            timestamp = o.getLong("timestamp"),
                            dedupeKey = o.getString("dedupeKey"),
                            matchedUri = o.optNullableString("matchedUri"),
                            matchedDisplayName = o.optNullableString("matchedDisplayName"),
                            matchStatus = o.optNullableString("matchStatus"),
                            ocrFlags = o.optNullableString("ocrFlags")
                        )
                    )
                }
            },
            deletedVaultKeys = buildList {
                for (i in 0 until deletedKeysArr.length()) {
                    val o = deletedKeysArr.getJSONObject(i)
                    add(
                        BackupDeletedVaultKeyRecord(
                            dedupeKey = o.getString("dedupeKey"),
                            deletedAt = o.optLong("deletedAt", 0L)
                        )
                    )
                }
            },
            scheduleCards = buildList {
                for (i in 0 until cardsArr.length()) {
                    val o = cardsArr.getJSONObject(i)
                    val histArr = o.optJSONArray("history") ?: JSONArray()
                    add(
                        BackupCardRecord(
                            originalId = o.getLong("originalId"),
                            originalGroupId = o.getLong("originalGroupId"),
                            packageName = o.optString("packageName", "com.whatsapp"),
                            groupName = o.getString("groupName"),
                            type = o.getString("type"),
                            title = o.getString("title"),
                            eventDate = o.optNullableString("eventDate"),
                            eventTime = o.optNullableString("eventTime"),
                            venue = o.optNullableString("venue"),
                            status = o.getString("status"),
                            subject = o.optString("subject", ""),
                            confidence = o.getString("confidence"),
                            isCompleted = o.optBoolean("isCompleted", false),
                            sourceSender = o.getString("sourceSender"),
                            sourceTime = o.getLong("sourceTime"),
                            sourceExcerpt = o.optString("sourceExcerpt", ""),
                            sourceMessageHash = o.optString("sourceMessageHash", ""),
                            editedFields = o.optString("editedFields", ""),
                            userConfirmed = o.optBoolean("userConfirmed", false),
                            reviewReason = o.optNullableString("reviewReason"),
                            candidateCardIds = o.optString("candidateCardIds", ""),
                            mergedIntoCardId = o.optNullableLong("mergedIntoCardId"),
                            createdAt = o.getLong("createdAt"),
                            updatedAt = o.getLong("updatedAt"),
                            calendarAddedAt = o.optNullableLong("calendarAddedAt"),
                            calendarSnapshotTitle = o.optNullableString("calendarSnapshotTitle"),
                            calendarSnapshotDate = o.optNullableString("calendarSnapshotDate"),
                            calendarSnapshotTime = o.optNullableString("calendarSnapshotTime"),
                            calendarSnapshotVenue = o.optNullableString("calendarSnapshotVenue"),
                            calendarSnapshotStatus = o.optNullableString("calendarSnapshotStatus"),
                            history = buildList {
                                for (j in 0 until histArr.length()) {
                                    val h = histArr.getJSONObject(j)
                                    add(
                                        BackupCardHistoryRecord(
                                            fieldChanged = h.getString("fieldChanged"),
                                            oldValue = h.optNullableString("oldValue"),
                                            newValue = h.optNullableString("newValue"),
                                            sourceSender = h.getString("sourceSender"),
                                            sourceTime = h.getLong("sourceTime"),
                                            sourceExcerpt = h.optString("sourceExcerpt", ""),
                                            changedByUser = h.optBoolean("changedByUser", false),
                                            actionGroupId = h.optString("actionGroupId", ""),
                                            createdAt = h.getLong("createdAt")
                                        )
                                    )
                                }
                            }
                        )
                    )
                }
            },
            contextLinks = buildList {
                for (i in 0 until linksArr.length()) {
                    val o = linksArr.getJSONObject(i)
                    add(
                        BackupContextLinkRecord(
                            originalGroupId = o.getLong("originalGroupId"),
                            packageName = o.optString("packageName", "com.whatsapp"),
                            groupName = o.optString("groupName"),
                            sourceMessageHash = o.getString("sourceMessageHash"),
                            rootMessageHash = o.optString("rootMessageHash"),
                            originalCardId = o.optNullableLong("originalCardId"),
                            relationshipType = o.getString("relationshipType"),
                            confidence = o.getString("confidence"),
                            processingState = o.getString("processingState"),
                            rejectedValue = o.optNullableString("rejectedValue"),
                            proposedValue = o.optNullableString("proposedValue"),
                            evidenceSummary = o.optString("evidenceSummary", ""),
                            cueToken = o.optString("cueToken", ""),
                            createdAt = o.getLong("createdAt"),
                            expiresAt = o.getLong("expiresAt")
                        )
                    )
                }
            },
            contextFeedback = buildList {
                for (i in 0 until feedbackArr.length()) {
                    val o = feedbackArr.getJSONObject(i)
                    add(
                        BackupContextFeedbackRecord(
                            originalGroupId = o.getLong("originalGroupId"),
                            packageName = o.optString("packageName", "com.whatsapp"),
                            groupName = o.optString("groupName"),
                            originalCardId = o.optNullableLong("originalCardId"),
                            relationshipType = o.getString("relationshipType"),
                            cueToken = o.getString("cueToken"),
                            verdict = o.getString("verdict"),
                            evidenceSummary = o.optString("evidenceSummary", ""),
                            createdAt = o.getLong("createdAt")
                        )
                    )
                }
            },
            trustedSenders = buildList {
                for (i in 0 until trustedSendersArr.length()) {
                    val o = trustedSendersArr.getJSONObject(i)
                    add(
                        BackupTrustedSenderRecord(
                            originalGroupId = o.getLong("originalGroupId"),
                            packageName = o.optString("packageName", "com.whatsapp"),
                            groupName = o.getString("groupName"),
                            senderName = o.getString("senderName"),
                            normalizedSender = o.getString("normalizedSender"),
                            createdAt = o.optLong("createdAt", 0L)
                        )
                    )
                }
            }
        )
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key)

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else optLong(key)
}
