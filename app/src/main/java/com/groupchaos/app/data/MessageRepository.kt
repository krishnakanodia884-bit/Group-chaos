package com.groupchaos.app.data

import androidx.room.withTransaction
import com.groupchaos.app.alerts.KeywordAlertPolicy
import com.groupchaos.app.alerts.KeywordMatcher
import com.groupchaos.app.alerts.PendingKeywordAlert
import com.groupchaos.app.cards.CardActionUndoSnapshot
import com.groupchaos.app.cards.CardExcerptFormatter
import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardReconciler
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.cards.OfflineCardExtractor
import com.groupchaos.app.cards.ReconcilePlan
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.data.db.CaptureHealthEntity
import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.DeletedVaultKeyEntity
import com.groupchaos.app.data.db.GroupEntity
import com.groupchaos.app.data.db.MessageEntity
import com.groupchaos.app.data.db.MessageSource
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.data.db.VaultItemEntity
import com.groupchaos.app.data.db.WatchWordEntity
import com.groupchaos.app.filter.NoiseFilter
import com.groupchaos.app.importexport.ImportedChatLine
import com.groupchaos.app.overlay.SidePanelContentBuilder
import com.groupchaos.app.overlay.SidePanelSection
import com.groupchaos.app.overlay.SidePanelUiSnapshot
import com.groupchaos.app.parser.ParsedChatMessage
import com.groupchaos.app.photos.OcrAcademicFlag
import com.groupchaos.app.photos.PhotoMatchStatus
import com.groupchaos.app.vault.VaultExtractor
import com.groupchaos.app.vault.VaultItemType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import java.util.UUID
import java.util.concurrent.TimeUnit

enum class WatchWordWriteResult {
    ADDED,
    UPDATED,
    DUPLICATE,
    BLANK,
    NOT_FOUND
}

data class CaptureBatchResult(
    val insertedCount: Int,
    val pendingAlerts: List<PendingKeywordAlert>
)

data class ImportSummary(
    val importedCount: Int,
    val duplicatesSkipped: Int,
    val vaultItemsSaved: Int,
    val alertsTriggered: Int = 0
)

data class GroupWithMessages(
    val group: GroupEntity,
    val messages: List<MessageEntity>,
    val visibleMessages: List<MessageEntity>,
    val hiddenMessages: List<MessageEntity>
)

class MessageRepository(
    private val database: AppDatabase,
    private val onCardsChanged: () -> Unit = {}
) {
    private val groupDao = database.groupDao()
    private val messageDao = database.messageDao()
    private val captureHealthDao = database.captureHealthDao()
    private val vaultDao = database.vaultDao()
    private val watchWordDao = database.watchWordDao()
    private val scheduleCardDao = database.scheduleCardDao()

    fun observeAllGroups(): Flow<List<GroupEntity>> = groupDao.observeAll()

    fun observeCaptureHealth(): Flow<CaptureHealthEntity> =
        captureHealthDao.observeHealth().map { it ?: CaptureHealthEntity() }

    fun observeVaultItems(): Flow<List<VaultItemEntity>> = vaultDao.observeAll()

    fun observeWatchWords(): Flow<List<WatchWordEntity>> = watchWordDao.observeAll()

    fun observeCardsWithHistory(): Flow<List<ScheduleCardWithHistory>> =
        scheduleCardDao.observeAllWithHistory()

    fun observeSidePanelSections(): Flow<List<SidePanelSection>> {
        return combine(groupDao.observeAll(), messageDao.observeAll()) { groups, messages ->
            SidePanelContentBuilder.groupMessagesBySubject(groups, messages)
        }
    }

    fun observeSidePanelSnapshot(): Flow<SidePanelUiSnapshot> {
        return combine(
            groupDao.observeAll(),
            messageDao.observeAll(),
            scheduleCardDao.observeAllWithHistory()
        ) { groups, messages, cards ->
            SidePanelContentBuilder.buildSnapshot(
                groups = groups,
                messages = messages,
                cardsWithHistory = cards
            )
        }
    }

    fun observeGroupsWithMessages(): Flow<List<GroupWithMessages>> {
        return combine(groupDao.observeAll(), messageDao.observeAll()) { groups, messages ->
            val messagesByGroup = messages.groupBy { it.groupId }
            groups
                .filter { it.isWatched || !messagesByGroup[it.id].isNullOrEmpty() }
                .map { group ->
                    val all = messagesByGroup[group.id].orEmpty()
                    val visible = all.filter { !it.isNoise }
                    val hidden = all.filter { it.isNoise }
                    GroupWithMessages(
                        group = group,
                        messages = all,
                        visibleMessages = visible,
                        hiddenMessages = hidden
                    )
                }
                .sortedWith(
                    compareByDescending<GroupWithMessages> { it.messages.firstOrNull()?.messageTime ?: 0L }
                        .thenByDescending { it.group.lastLiveCapturedAt ?: it.group.lastCapturedAt ?: 0L }
                        .thenBy { it.group.groupName.lowercase() }
                )
        }
    }

    /**
     * Registers detected groups (off by default) and stores messages and vault items
     * only for groups turned on.
     */
    suspend fun processParsedMessages(
        parsedMessages: List<ParsedChatMessage>,
        capturedAt: Long = System.currentTimeMillis()
    ): Int = processNotificationBatch(
        parsedMessages = parsedMessages,
        capturedAt = capturedAt,
        isLiveNotification = true
    ).insertedCount

    suspend fun processNotificationBatch(
        parsedMessages: List<ParsedChatMessage>,
        capturedAt: Long = System.currentTimeMillis(),
        isLiveNotification: Boolean = true,
        extractionZoneId: ZoneId = ZoneId.systemDefault()
    ): CaptureBatchResult {
        if (parsedMessages.isEmpty()) return CaptureBatchResult(0, emptyList())

        var insertedTotal = 0
        var cardsChanged = false
        val pendingAlerts = mutableListOf<PendingKeywordAlert>()
        database.withTransaction {
            backfillContentFingerprintsLocked()
            val activeWords = watchWordDao.getEnabledWords()
            val activeWordSet = activeWords.toSet()
            val grouped = parsedMessages.groupBy { it.packageName to it.groupName }
            for ((key, messages) in grouped) {
                val (packageName, groupName) = key
                val group = ensureGroupExists(packageName, groupName, capturedAt)
                if (!group.isWatched) continue

                var insertedForGroup = 0
                for (message in messages) {
                    val fingerprint = MessageHasher.computeContentFingerprint(group.id, message.text)
                    val targetSource = if (isLiveNotification) {
                        MessageSource.NOTIFICATION.name
                    } else {
                        MessageSource.IMPORT.name
                    }
                    if (
                        isCrossSourceOrWindowDuplicate(
                            groupId = group.id,
                            fingerprint = fingerprint,
                            messageTime = message.messageTime,
                            sender = message.sender,
                            incomingSource = targetSource
                        )
                    ) {
                        continue
                    }

                    val hash = MessageHasher.computeHash(
                        packageName = message.packageName,
                        groupName = message.groupName,
                        sender = message.sender,
                        text = message.text,
                        messageTime = message.messageTime
                    )
                    val noise = NoiseFilter.evaluate(message.text, watchWords = activeWordSet)
                    val rowId = messageDao.insertIgnore(
                        MessageEntity(
                            groupId = group.id,
                            packageName = message.packageName,
                            groupName = message.groupName,
                            sender = message.sender,
                            text = message.text,
                            messageTime = message.messageTime,
                            capturedAt = capturedAt,
                            dedupeHash = hash,
                            isNoise = noise.isNoise,
                            noiseReason = noise.reason?.name,
                            source = targetSource,
                            contentFingerprint = fingerprint
                        )
                    )
                    if (rowId != -1L) {
                        insertedForGroup++
                        insertExtractedVaultItems(
                            groupId = group.id,
                            groupName = group.groupName,
                            sender = message.sender,
                            text = message.text,
                            timestamp = message.messageTime
                        )
                        if (
                            reconcileMessageIntoCardsLocked(
                                group = group,
                                sender = message.sender,
                                text = message.text,
                                sentAtMillis = message.messageTime,
                                sourceMessageHash = hash,
                                zoneId = extractionZoneId
                            )
                        ) {
                            cardsChanged = true
                        }
                        val alert = KeywordAlertPolicy.evaluate(
                            messageId = rowId,
                            groupId = group.id,
                            groupName = group.groupName,
                            text = message.text,
                            messageTime = message.messageTime,
                            capturedAt = capturedAt,
                            isLiveNotification = isLiveNotification,
                            isWatchedGroup = true,
                            wasNewlyInserted = true,
                            activeWatchWords = activeWords
                        )
                        if (alert != null) {
                            pendingAlerts.add(alert)
                        }
                    }
                }
                if (insertedForGroup > 0) {
                    if (isLiveNotification) {
                        groupDao.updateLiveCaptureTimestamps(group.id, capturedAt)
                    }
                    insertedTotal += insertedForGroup
                }
            }
        }
        if (cardsChanged) {
            onCardsChanged()
        }
        return CaptureBatchResult(insertedTotal, pendingAlerts)
    }

    private suspend fun reconcileMessageIntoCardsLocked(
        group: GroupEntity,
        sender: String,
        text: String,
        sentAtMillis: Long,
        sourceMessageHash: String,
        zoneId: ZoneId
    ): Boolean {
        if (sourceMessageHash.isNotEmpty() &&
            (scheduleCardDao.hasCardForMessageHash(sourceMessageHash) ||
                scheduleCardDao.hasAnyHistoryActionGroup(sourceMessageHash))
        ) {
            return false
        }
        val extracted = OfflineCardExtractor.extract(
            text = text,
            subject = group.subject,
            sentAtMillis = sentAtMillis,
            zoneId = zoneId
        ) ?: return false

        val existingGroupCards = scheduleCardDao.findActiveByGroupId(group.id)
        return when (
            val plan = CardReconciler.reconcile(
                groupId = group.id,
                groupName = group.groupName,
                subject = group.subject,
                sender = sender,
                sentAtMillis = sentAtMillis,
                sourceMessageHash = sourceMessageHash,
                rawText = text,
                extracted = extracted,
                existingGroupCards = existingGroupCards
            )
        ) {
            ReconcilePlan.NoOp -> false
            is ReconcilePlan.CreateCard -> {
                val newCardId = scheduleCardDao.insertCard(plan.card)
                if (plan.initialHistory.isNotEmpty()) {
                    scheduleCardDao.insertHistory(plan.initialHistory.map { it.copy(cardId = newCardId) })
                }
                true
            }
            is ReconcilePlan.UpdateCard -> {
                if (plan.newHistory.isNotEmpty()) {
                    scheduleCardDao.updateCard(plan.updatedCard)
                    scheduleCardDao.insertHistory(plan.newHistory)
                }
                if (plan.conflictReviewCard != null) {
                    val conflictId = scheduleCardDao.insertCard(plan.conflictReviewCard)
                    if (plan.conflictReviewHistory.isNotEmpty()) {
                        scheduleCardDao.insertHistory(
                            plan.conflictReviewHistory.map { it.copy(cardId = conflictId) }
                        )
                    }
                }
                plan.newHistory.isNotEmpty() || plan.conflictReviewCard != null
            }
        }
    }

    private suspend fun insertExtractedVaultItems(
        groupId: Long,
        groupName: String,
        sender: String,
        text: String,
        timestamp: Long
    ): Int {
        val extracted = VaultExtractor.extract(text)
        if (extracted.isEmpty()) return 0
        var added = 0
        for (item in extracted) {
            val isGenericPlaceholder =
                (item.type == VaultItemType.PHOTO && item.value == "Photo") ||
                    (item.type == VaultItemType.FILE && item.value == "Document")
            val dedupeKey = MessageHasher.computeVaultDedupeKey(
                groupId = groupId,
                type = item.type.name,
                value = item.value,
                sender = sender,
                timestamp = timestamp,
                isGenericPlaceholder = isGenericPlaceholder
            )
            if (vaultDao.isKeyDeleted(dedupeKey)) continue
            val id = vaultDao.insertIgnore(
                VaultItemEntity(
                    type = item.type.name,
                    value = item.value,
                    groupId = groupId,
                    groupName = groupName,
                    sender = sender,
                    timestamp = timestamp,
                    dedupeKey = dedupeKey
                )
            )
            if (id != -1L) added++
        }
        return added
    }

    /**
     * Re-evaluates stored messages against NoiseFilter rules and active watch words,
     * and backfills any missing Vault items from existing <72h messages without duplicating rows.
     */
    suspend fun reevaluateStoredMessages(watchWords: Set<String>? = null) {
        var cardsChanged = false
        database.withTransaction {
            val activeWords = watchWords ?: watchWordDao.getEnabledWords().toSet()
            cardsChanged = reevaluateStoredMessagesLocked(activeWords)
        }
        if (cardsChanged) {
            onCardsChanged()
        }
    }

    /**
     * Imports parsed chat lines into a specific watched group without firing keyword alerts
     * and without overwriting lastLiveCapturedAt.
     */
    suspend fun importChatLines(
        groupId: Long,
        lines: List<ImportedChatLine>,
        importedAt: Long = System.currentTimeMillis(),
        extractionZoneId: ZoneId = ZoneId.systemDefault()
    ): ImportSummary {
        if (lines.isEmpty()) return ImportSummary(0, 0, 0, 0)

        var importedCount = 0
        var duplicatesSkipped = 0
        var vaultItemsSaved = 0
        var cardsChanged = false

        database.withTransaction {
            val group = groupDao.findById(groupId) ?: return@withTransaction
            if (!group.isWatched) return@withTransaction

            backfillContentFingerprintsLocked()
            val activeWordSet = watchWordDao.getEnabledWords().toSet()

            for (line in lines.sortedBy { it.messageTime }) {
                val fingerprint = MessageHasher.computeContentFingerprint(group.id, line.text)
                if (
                    isCrossSourceOrWindowDuplicate(
                        groupId = group.id,
                        fingerprint = fingerprint,
                        messageTime = line.messageTime,
                        sender = line.sender,
                        incomingSource = MessageSource.IMPORT.name
                    )
                ) {
                    duplicatesSkipped++
                    continue
                }

                val hash = MessageHasher.computeHash(
                    packageName = group.packageName,
                    groupName = group.groupName,
                    sender = line.sender,
                    text = line.text,
                    messageTime = line.messageTime
                )
                val noise = NoiseFilter.evaluate(line.text, watchWords = activeWordSet)
                val rowId = messageDao.insertIgnore(
                    MessageEntity(
                        groupId = group.id,
                        packageName = group.packageName,
                        groupName = group.groupName,
                        sender = line.sender,
                        text = line.text,
                        messageTime = line.messageTime,
                        capturedAt = importedAt,
                        dedupeHash = hash,
                        isNoise = noise.isNoise,
                        noiseReason = noise.reason?.name,
                        source = MessageSource.IMPORT.name,
                        contentFingerprint = fingerprint
                    )
                )
                if (rowId == -1L) {
                    duplicatesSkipped++
                } else {
                    importedCount++
                    vaultItemsSaved += insertExtractedVaultItems(
                        groupId = group.id,
                        groupName = group.groupName,
                        sender = line.sender,
                        text = line.text,
                        timestamp = line.messageTime
                    )
                    if (
                        reconcileMessageIntoCardsLocked(
                            group = group,
                            sender = line.sender,
                            text = line.text,
                            sentAtMillis = line.messageTime,
                            sourceMessageHash = hash,
                            zoneId = extractionZoneId
                        )
                    ) {
                        cardsChanged = true
                    }
                }
            }

            if (importedCount > 0) {
                groupDao.updateImportedTimestamp(group.id, importedAt)
            }
        }

        if (cardsChanged || vaultItemsSaved > 0 || importedCount > 0) {
            onCardsChanged()
        }

        return ImportSummary(
            importedCount = importedCount,
            duplicatesSkipped = duplicatesSkipped,
            vaultItemsSaved = vaultItemsSaved,
            alertsTriggered = 0
        )
    }

    private suspend fun isCrossSourceOrWindowDuplicate(
        groupId: Long,
        fingerprint: String,
        messageTime: Long,
        sender: String,
        incomingSource: String
    ): Boolean {
        val candidates = messageDao.findFingerprintMatchesInWindow(
            groupId = groupId,
            fingerprint = fingerprint,
            minTime = messageTime - CROSS_SOURCE_WINDOW_MS,
            maxTime = messageTime + CROSS_SOURCE_WINDOW_MS
        )
        if (candidates.isEmpty()) return false
        val incomingNormSender = MessageHasher.normalizeSender(sender)
        return candidates.any { existing ->
            existing.source != incomingSource ||
                MessageHasher.normalizeSender(existing.sender) == incomingNormSender
        }
    }

    private suspend fun backfillContentFingerprintsLocked() {
        val stored = messageDao.getAll()
        for (msg in stored) {
            if (msg.contentFingerprint.isEmpty()) {
                val fp = MessageHasher.computeContentFingerprint(msg.groupId, msg.text)
                messageDao.updateContentFingerprint(msg.id, fp)
            }
        }
    }

    private suspend fun reevaluateStoredMessagesLocked(watchWords: Set<String>): Boolean {
        val stored = messageDao.getAll().sortedBy { it.messageTime }
        val groupCache = HashMap<Long, GroupEntity?>()
        val zoneId = ZoneId.systemDefault()
        var cardsChanged = false

        for (msg in stored) {
            if (msg.contentFingerprint.isEmpty()) {
                val fp = MessageHasher.computeContentFingerprint(msg.groupId, msg.text)
                messageDao.updateContentFingerprint(msg.id, fp)
            }
            val result = NoiseFilter.evaluate(msg.text, watchWords = watchWords)
            val reasonName = result.reason?.name
            if (msg.isNoise != result.isNoise || msg.noiseReason != reasonName) {
                messageDao.updateNoiseStatus(msg.id, result.isNoise, reasonName)
            }
            insertExtractedVaultItems(
                groupId = msg.groupId,
                groupName = msg.groupName,
                sender = msg.sender,
                text = msg.text,
                timestamp = msg.messageTime
            )
            val group = groupCache.getOrPut(msg.groupId) { groupDao.findById(msg.groupId) }
            if (group != null && group.isWatched && !result.isNoise) {
                if (
                    reconcileMessageIntoCardsLocked(
                        group = group,
                        sender = msg.sender,
                        text = msg.text,
                        sentAtMillis = msg.messageTime,
                        sourceMessageHash = msg.dedupeHash,
                        zoneId = zoneId
                    )
                ) {
                    cardsChanged = true
                }
            }
        }
        return cardsChanged
    }

    suspend fun addWatchWord(
        rawWord: String,
        createdAt: Long = System.currentTimeMillis()
    ): WatchWordWriteResult {
        val display = KeywordMatcher.normalizeDisplay(rawWord)
        if (display.isEmpty()) return WatchWordWriteResult.BLANK
        val normalized = KeywordMatcher.normalizeKey(display)

        var outcome = WatchWordWriteResult.DUPLICATE
        var cardsChanged = false
        database.withTransaction {
            val rowId = watchWordDao.insertIgnore(
                WatchWordEntity(
                    word = display,
                    normalizedWord = normalized,
                    isEnabled = true,
                    isStarter = false,
                    createdAt = createdAt
                )
            )
            if (rowId != -1L) {
                outcome = WatchWordWriteResult.ADDED
                cardsChanged = reevaluateStoredMessagesLocked(watchWordDao.getEnabledWords().toSet())
            }
        }
        if (cardsChanged) onCardsChanged()
        return outcome
    }

    suspend fun updateWatchWord(id: Long, rawWord: String): WatchWordWriteResult {
        val display = KeywordMatcher.normalizeDisplay(rawWord)
        if (display.isEmpty()) return WatchWordWriteResult.BLANK
        val normalized = KeywordMatcher.normalizeKey(display)

        var outcome = WatchWordWriteResult.NOT_FOUND
        var cardsChanged = false
        database.withTransaction {
            val target = watchWordDao.findById(id) ?: return@withTransaction
            val existingByNorm = watchWordDao.findByNormalizedWord(normalized)
            if (existingByNorm != null && existingByNorm.id != target.id) {
                outcome = WatchWordWriteResult.DUPLICATE
                return@withTransaction
            }
            watchWordDao.updateWord(id, display, normalized)
            cardsChanged = reevaluateStoredMessagesLocked(watchWordDao.getEnabledWords().toSet())
            outcome = WatchWordWriteResult.UPDATED
        }
        if (cardsChanged) onCardsChanged()
        return outcome
    }

    suspend fun setWatchWordEnabled(id: Long, enabled: Boolean) {
        var cardsChanged = false
        database.withTransaction {
            watchWordDao.setEnabled(id, enabled)
            cardsChanged = reevaluateStoredMessagesLocked(watchWordDao.getEnabledWords().toSet())
        }
        if (cardsChanged) onCardsChanged()
    }

    suspend fun deleteWatchWord(id: Long) {
        var cardsChanged = false
        database.withTransaction {
            watchWordDao.deleteById(id)
            cardsChanged = reevaluateStoredMessagesLocked(watchWordDao.getEnabledWords().toSet())
        }
        if (cardsChanged) onCardsChanged()
    }

    suspend fun restoreStarterWatchWords(nowMillis: Long = System.currentTimeMillis()) {
        var cardsChanged = false
        database.withTransaction {
            KeywordMatcher.STARTER_WORDS.forEachIndexed { index, word ->
                watchWordDao.insertIgnore(
                    WatchWordEntity(
                        word = word,
                        normalizedWord = KeywordMatcher.normalizeKey(word),
                        isEnabled = true,
                        isStarter = true,
                        createdAt = nowMillis - index
                    )
                )
            }
            cardsChanged = reevaluateStoredMessagesLocked(watchWordDao.getEnabledWords().toSet())
        }
        if (cardsChanged) onCardsChanged()
    }

    suspend fun confirmCard(
        cardId: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): CardActionUndoSnapshot? {
        var snapshot: CardActionUndoSnapshot? = null
        database.withTransaction {
            val existing = scheduleCardDao.findById(cardId) ?: return@withTransaction
            if (existing.mergedIntoCardId != null || existing.status == CardStatus.DISMISSED.name) {
                return@withTransaction
            }
            val updated = existing.copy(
                status = CardStatus.CONFIRMED.name,
                reviewReason = null,
                updatedAt = nowMillis
            )
            val insertedIds = if (existing.status != CardStatus.CONFIRMED.name) {
                val entry = CardHistoryEntity(
                    cardId = existing.id,
                    fieldChanged = CardField.STATUS.name,
                    oldValue = existing.status,
                    newValue = CardStatus.CONFIRMED.name,
                    sourceSender = "You",
                    sourceTime = nowMillis,
                    sourceExcerpt = existing.sourceExcerpt,
                    changedByUser = true,
                    actionGroupId = "user_${UUID.randomUUID()}",
                    createdAt = nowMillis
                )
                scheduleCardDao.insertHistory(listOf(entry))
            } else {
                emptyList()
            }
            scheduleCardDao.updateCard(updated)
            snapshot = CardActionUndoSnapshot(
                actionLabel = "Confirmed \"${existing.title}\"",
                previousCards = listOf(existing),
                insertedHistoryIds = insertedIds
            )
        }
        if (snapshot != null) onCardsChanged()
        return snapshot
    }

    suspend fun editCard(
        cardId: Long,
        newType: CardType,
        newTitle: String,
        newDate: String?,
        newTime: String?,
        newVenue: String?,
        newStatus: CardStatus,
        nowMillis: Long = System.currentTimeMillis()
    ): CardActionUndoSnapshot? {
        var snapshot: CardActionUndoSnapshot? = null
        database.withTransaction {
            val existing = scheduleCardDao.findById(cardId) ?: return@withTransaction
            val cleanedTitle = newTitle.trim().ifEmpty { existing.title }
            val cleanedDate = newDate?.trim()?.ifEmpty { null }
            val cleanedTime = newTime?.trim()?.ifEmpty { null }
            val cleanedVenue = newVenue?.trim()?.ifEmpty { null }

            val changedFields = mutableSetOf<CardField>()
            val historyEntries = mutableListOf<CardHistoryEntity>()
            val actionGroup = "edit_${UUID.randomUUID()}"

            fun recordIfChanged(field: CardField, oldVal: String?, newVal: String?) {
                if (oldVal != newVal) {
                    changedFields.add(field)
                    historyEntries.add(
                        CardHistoryEntity(
                            cardId = existing.id,
                            fieldChanged = field.name,
                            oldValue = oldVal,
                            newValue = newVal,
                            sourceSender = "You",
                            sourceTime = nowMillis,
                            sourceExcerpt = existing.sourceExcerpt,
                            changedByUser = true,
                            actionGroupId = actionGroup,
                            createdAt = nowMillis
                        )
                    )
                }
            }

            recordIfChanged(CardField.TYPE, existing.type, newType.name)
            recordIfChanged(CardField.TITLE, existing.title, cleanedTitle)
            recordIfChanged(CardField.DATE, existing.eventDate, cleanedDate)
            recordIfChanged(CardField.TIME, existing.eventTime, cleanedTime)
            recordIfChanged(CardField.VENUE, existing.venue, cleanedVenue)
            recordIfChanged(CardField.STATUS, existing.status, newStatus.name)

            if (changedFields.isEmpty()) return@withTransaction

            val combinedEditedFields =
                CardExcerptFormatter.parseEditedFields(existing.editedFields) + changedFields
            val updated = existing.copy(
                type = newType.name,
                title = cleanedTitle,
                eventDate = cleanedDate,
                eventTime = cleanedTime,
                venue = cleanedVenue,
                status = newStatus.name,
                editedFields = CardExcerptFormatter.serializeEditedFields(combinedEditedFields),
                reviewReason = if (newStatus == CardStatus.CONFIRMED) null else existing.reviewReason,
                updatedAt = nowMillis
            )
            scheduleCardDao.updateCard(updated)
            val insertedIds = scheduleCardDao.insertHistory(historyEntries)
            snapshot = CardActionUndoSnapshot(
                actionLabel = "Saved edits to \"$cleanedTitle\"",
                previousCards = listOf(existing),
                insertedHistoryIds = insertedIds
            )
        }
        if (snapshot != null) onCardsChanged()
        return snapshot
    }

    suspend fun dismissCard(
        cardId: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): CardActionUndoSnapshot? {
        var snapshot: CardActionUndoSnapshot? = null
        database.withTransaction {
            val existing = scheduleCardDao.findById(cardId) ?: return@withTransaction
            if (existing.status == CardStatus.DISMISSED.name) return@withTransaction
            val updated = existing.copy(
                status = CardStatus.DISMISSED.name,
                updatedAt = nowMillis
            )
            scheduleCardDao.updateCard(updated)
            val insertedIds = scheduleCardDao.insertHistory(
                listOf(
                    CardHistoryEntity(
                        cardId = existing.id,
                        fieldChanged = CardField.STATUS.name,
                        oldValue = existing.status,
                        newValue = CardStatus.DISMISSED.name,
                        sourceSender = "You",
                        sourceTime = nowMillis,
                        sourceExcerpt = existing.sourceExcerpt,
                        changedByUser = true,
                        actionGroupId = "dismiss_${UUID.randomUUID()}",
                        createdAt = nowMillis
                    )
                )
            )
            snapshot = CardActionUndoSnapshot(
                actionLabel = "Dismissed \"${existing.title}\"",
                previousCards = listOf(existing),
                insertedHistoryIds = insertedIds
            )
        }
        if (snapshot != null) onCardsChanged()
        return snapshot
    }

    suspend fun mergeCards(
        sourceCardId: Long,
        targetCardId: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): CardActionUndoSnapshot? {
        if (sourceCardId == targetCardId) return null
        var snapshot: CardActionUndoSnapshot? = null
        database.withTransaction {
            val source = scheduleCardDao.findById(sourceCardId) ?: return@withTransaction
            val target = scheduleCardDao.findById(targetCardId) ?: return@withTransaction
            if (source.mergedIntoCardId != null) return@withTransaction

            val actionGroup = "merge_${UUID.randomUUID()}"
            val targetHistory = mutableListOf<CardHistoryEntity>()
            val newEditedFields = CardExcerptFormatter.parseEditedFields(target.editedFields).toMutableSet()

            var nextDate = target.eventDate
            var nextTime = target.eventTime
            var nextVenue = target.venue
            var nextStatus = target.status

            fun mergeField(field: CardField, oldVal: String?, incomingVal: String?, apply: (String) -> Unit) {
                if (incomingVal != null && incomingVal != oldVal) {
                    targetHistory.add(
                        CardHistoryEntity(
                            cardId = target.id,
                            fieldChanged = field.name,
                            oldValue = oldVal,
                            newValue = incomingVal,
                            sourceSender = source.sourceSender,
                            sourceTime = source.sourceTime,
                            sourceExcerpt = source.sourceExcerpt,
                            changedByUser = true,
                            actionGroupId = actionGroup,
                            createdAt = nowMillis
                        )
                    )
                    apply(incomingVal)
                    newEditedFields.add(field)
                }
            }

            if (source.status == CardStatus.CANCELLED.name && target.status != CardStatus.CANCELLED.name) {
                mergeField(CardField.STATUS, target.status, CardStatus.CANCELLED.name) {
                    nextStatus = it
                }
            } else {
                mergeField(CardField.DATE, target.eventDate, source.eventDate) { nextDate = it }
                mergeField(CardField.TIME, target.eventTime, source.eventTime) { nextTime = it }
                mergeField(CardField.VENUE, target.venue, source.venue) { nextVenue = it }
                if (target.status == CardStatus.UNCONFIRMED.name) {
                    mergeField(CardField.STATUS, target.status, CardStatus.CONFIRMED.name) {
                        nextStatus = it
                    }
                }
            }

            targetHistory.add(
                CardHistoryEntity(
                    cardId = target.id,
                    fieldChanged = CardField.MERGED.name,
                    oldValue = source.title,
                    newValue = "Applied review item",
                    sourceSender = source.sourceSender,
                    sourceTime = source.sourceTime,
                    sourceExcerpt = source.sourceExcerpt,
                    changedByUser = true,
                    actionGroupId = actionGroup,
                    createdAt = nowMillis
                )
            )

            val updatedTarget = target.copy(
                eventDate = nextDate,
                eventTime = nextTime,
                venue = nextVenue,
                status = nextStatus,
                sourceSender = source.sourceSender,
                sourceTime = maxOf(target.sourceTime, source.sourceTime),
                sourceExcerpt = source.sourceExcerpt,
                editedFields = CardExcerptFormatter.serializeEditedFields(newEditedFields),
                reviewReason = if (nextStatus == CardStatus.CONFIRMED.name) null else target.reviewReason,
                updatedAt = nowMillis
            )
            val updatedSource = source.copy(
                status = CardStatus.DISMISSED.name,
                mergedIntoCardId = target.id,
                updatedAt = nowMillis
            )
            val sourceHistory = CardHistoryEntity(
                cardId = source.id,
                fieldChanged = CardField.MERGED.name,
                oldValue = null,
                newValue = "Merged into #${target.id}",
                sourceSender = "You",
                sourceTime = nowMillis,
                sourceExcerpt = source.sourceExcerpt,
                changedByUser = true,
                actionGroupId = actionGroup,
                createdAt = nowMillis
            )

            scheduleCardDao.updateCard(updatedTarget)
            scheduleCardDao.updateCard(updatedSource)
            val insertedIds = scheduleCardDao.insertHistory(targetHistory + sourceHistory)

            snapshot = CardActionUndoSnapshot(
                actionLabel = "Merged into \"${target.title}\"",
                previousCards = listOf(source, target),
                insertedHistoryIds = insertedIds
            )
        }
        if (snapshot != null) onCardsChanged()
        return snapshot
    }

    suspend fun toggleDeadlineCompleted(
        cardId: Long,
        completed: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): CardActionUndoSnapshot? {
        var snapshot: CardActionUndoSnapshot? = null
        database.withTransaction {
            val existing = scheduleCardDao.findById(cardId) ?: return@withTransaction
            if (existing.isCompleted == completed) return@withTransaction
            val updated = existing.copy(
                isCompleted = completed,
                updatedAt = nowMillis
            )
            scheduleCardDao.updateCard(updated)
            val insertedIds = scheduleCardDao.insertHistory(
                listOf(
                    CardHistoryEntity(
                        cardId = existing.id,
                        fieldChanged = CardField.COMPLETED.name,
                        oldValue = existing.isCompleted.toString(),
                        newValue = completed.toString(),
                        sourceSender = "You",
                        sourceTime = nowMillis,
                        sourceExcerpt = existing.sourceExcerpt,
                        changedByUser = true,
                        actionGroupId = "done_${UUID.randomUUID()}",
                        createdAt = nowMillis
                    )
                )
            )
            snapshot = CardActionUndoSnapshot(
                actionLabel = if (completed) "Marked \"${existing.title}\" done" else "Reopened \"${existing.title}\"",
                previousCards = listOf(existing),
                insertedHistoryIds = insertedIds
            )
        }
        if (snapshot != null) onCardsChanged()
        return snapshot
    }

    suspend fun undoCardAction(snapshot: CardActionUndoSnapshot): Boolean {
        var undone = false
        database.withTransaction {
            if (snapshot.insertedHistoryIds.isNotEmpty()) {
                scheduleCardDao.deleteHistoryByIds(snapshot.insertedHistoryIds)
            }
            for (prev in snapshot.previousCards) {
                scheduleCardDao.updateCard(prev)
            }
            undone = snapshot.previousCards.isNotEmpty()
        }
        if (undone) onCardsChanged()
        return undone
    }

    suspend fun recordCalendarLaunch(
        card: ScheduleCardEntity,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        // A notification can change the card between opening the editor and saving this snapshot.
        scheduleCardDao.updateCalendarSnapshot(
            cardId = card.id,
            calendarAddedAt = nowMillis,
            snapshotTitle = card.title,
            snapshotDate = card.eventDate,
            snapshotTime = card.eventTime,
            snapshotVenue = card.venue,
            snapshotStatus = card.status
        )
        onCardsChanged()
    }

    suspend fun acknowledgeCalendarOutdated(cardId: Long) {
        var updated = false
        database.withTransaction {
            val existing = scheduleCardDao.findById(cardId) ?: return@withTransaction
            val addedAt = existing.calendarAddedAt ?: return@withTransaction
            scheduleCardDao.updateCalendarSnapshot(
                cardId = existing.id,
                calendarAddedAt = addedAt,
                snapshotTitle = existing.title,
                snapshotDate = existing.eventDate,
                snapshotTime = existing.eventTime,
                snapshotVenue = existing.venue,
                snapshotStatus = existing.status
            )
            updated = true
        }
        if (updated) onCardsChanged()
    }

    suspend fun deleteVaultItem(id: Long) {
        database.withTransaction {
            val dedupeKey = vaultDao.findDedupeKeyById(id)
            if (dedupeKey != null) {
                vaultDao.insertDeletedKey(
                    DeletedVaultKeyEntity(
                        dedupeKey = dedupeKey,
                        deletedAt = System.currentTimeMillis()
                    )
                )
            }
            vaultDao.deleteById(id)
        }
    }

    suspend fun getUnmatchedPhotoVaultItems(): List<VaultItemEntity> =
        vaultDao.getUnmatchedPhotoItems()

    suspend fun savePossiblePhotoMatch(
        vaultItemId: Long,
        matchedUri: String,
        matchedDisplayName: String,
        flags: List<OcrAcademicFlag>
    ) {
        vaultDao.updatePhotoMatch(
            id = vaultItemId,
            matchedUri = matchedUri,
            matchedDisplayName = matchedDisplayName,
            matchStatus = PhotoMatchStatus.POSSIBLE.name,
            ocrFlags = OcrAcademicFlag.serialize(flags)
        )
    }

    suspend fun confirmPhotoMatch(vaultItemId: Long) {
        vaultDao.updatePhotoMatchStatus(vaultItemId, PhotoMatchStatus.CONFIRMED.name)
    }

    suspend fun dismissPhotoMatch(vaultItemId: Long) {
        vaultDao.updatePhotoMatch(
            id = vaultItemId,
            matchedUri = null,
            matchedDisplayName = null,
            matchStatus = PhotoMatchStatus.DISMISSED.name,
            ocrFlags = null
        )
    }

    private suspend fun ensureGroupExists(
        packageName: String,
        groupName: String,
        detectedAt: Long
    ): GroupEntity {
        val existing = groupDao.findByKey(packageName, groupName)
        if (existing != null) {
            groupDao.updateLastDetectedAt(existing.id, detectedAt)
            return existing
        }

        groupDao.insertIgnore(
            GroupEntity(
                packageName = packageName,
                groupName = groupName,
                subject = "",
                isWatched = false,
                lastCapturedAt = null,
                lastLiveCapturedAt = null,
                lastDetectedAt = detectedAt
            )
        )
        return checkNotNull(groupDao.findByKey(packageName, groupName)) {
            "Failed to load group after insert"
        }
    }

    suspend fun recordListenerConnected(connectedAt: Long = System.currentTimeMillis()) {
        database.withTransaction {
            captureHealthDao.ensureRowExists()
            captureHealthDao.markConnected(connectedAt)
        }
    }

    suspend fun recordListenerDisconnected(disconnectedAt: Long = System.currentTimeMillis()) {
        database.withTransaction {
            captureHealthDao.ensureRowExists()
            captureHealthDao.markDisconnected(disconnectedAt)
        }
    }

    suspend fun recordPermissionRevoked() {
        database.withTransaction {
            captureHealthDao.ensureRowExists()
            captureHealthDao.markPermissionRevoked()
        }
    }

    suspend fun setGroupWatched(groupId: Long, watched: Boolean) {
        groupDao.setWatched(groupId, watched)
    }

    suspend fun updateGroupSubject(groupId: Long, subject: String) {
        groupDao.updateSubject(groupId, subject.trim())
    }

    suspend fun deleteExpiredMessages(nowMillis: Long = System.currentTimeMillis()): Int {
        val cutoffMillis = nowMillis - TimeUnit.HOURS.toMillis(RETENTION_HOURS)
        return messageDao.deleteOlderThan(cutoffMillis)
    }

    suspend fun deleteAllData() {
        database.withTransaction {
            scheduleCardDao.deleteAllHistory()
            scheduleCardDao.deleteAllCards()
            messageDao.deleteAll()
            vaultDao.deleteAll()
            vaultDao.deleteAllDeletedKeys()
            watchWordDao.deleteAll()
            groupDao.deleteAll()
            captureHealthDao.ensureRowExists()
            captureHealthDao.clearTimestamps()
        }
        onCardsChanged()
    }

    companion object {
        const val RETENTION_HOURS = 72L
        const val CROSS_SOURCE_WINDOW_MS = 120_000L
    }
}
