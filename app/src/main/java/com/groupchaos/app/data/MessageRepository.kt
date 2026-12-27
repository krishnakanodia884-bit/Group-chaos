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
import com.groupchaos.app.cards.ContextLinkProposal
import com.groupchaos.app.cards.ContextProposal
import com.groupchaos.app.cards.ExistingContextLink
import com.groupchaos.app.cards.LocalContextEngine
import com.groupchaos.app.cards.LocalContextFeedbackHint
import com.groupchaos.app.cards.OfflineCardExtractor
import com.groupchaos.app.cards.ReconcilePlan
import com.groupchaos.app.data.db.AppDatabase
import com.groupchaos.app.data.db.CaptureHealthEntity
import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.ContextFeedbackEntity
import com.groupchaos.app.data.db.ContextLinkEntity
import com.groupchaos.app.data.db.DeletedVaultKeyEntity
import com.groupchaos.app.data.db.GroupEntity
import com.groupchaos.app.data.db.MessageEntity
import com.groupchaos.app.data.db.MessageSource
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.data.db.TrustedSenderEntity
import com.groupchaos.app.data.db.VaultItemEntity
import com.groupchaos.app.data.db.WatchWordEntity
import com.groupchaos.app.filter.NoiseFilter
import com.groupchaos.app.importexport.ImportedChatLine
import com.groupchaos.app.learning.LocalFeedbackLearner
import com.groupchaos.app.overlay.SidePanelContentBuilder
import com.groupchaos.app.overlay.SidePanelSection
import com.groupchaos.app.overlay.SidePanelUiSnapshot
import com.groupchaos.app.parser.MessageParserLogic
import com.groupchaos.app.parser.ParsedChatMessage
import com.groupchaos.app.photos.OcrAcademicFlag
import com.groupchaos.app.photos.PhotoMatchStatus
import com.groupchaos.app.privacy.BackupCardHistoryRecord
import com.groupchaos.app.privacy.BackupCardRecord
import com.groupchaos.app.privacy.BackupContextFeedbackRecord
import com.groupchaos.app.privacy.BackupContextLinkRecord
import com.groupchaos.app.privacy.BackupDeletedVaultKeyRecord
import com.groupchaos.app.privacy.BackupGroupRecord
import com.groupchaos.app.privacy.BackupRestoreSummary
import com.groupchaos.app.privacy.BackupSettingsSnapshot
import com.groupchaos.app.privacy.BackupTrustedSenderRecord
import com.groupchaos.app.privacy.BackupVaultItemRecord
import com.groupchaos.app.privacy.BackupWatchWordRecord
import com.groupchaos.app.privacy.LocalBackupSnapshot
import com.groupchaos.app.vault.VaultExtractor
import com.groupchaos.app.vault.VaultItemType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import java.util.Locale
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
    private val onCardsChanged: () -> Unit = {},
    private val sharedWords: () -> Set<String> = { emptySet() }
) {
    private val groupDao = database.groupDao()
    private val messageDao = database.messageDao()
    private val captureHealthDao = database.captureHealthDao()
    private val vaultDao = database.vaultDao()
    private val watchWordDao = database.watchWordDao()
    private val scheduleCardDao = database.scheduleCardDao()
    private val contextLinkDao = database.contextLinkDao()
    private val contextFeedbackDao = database.contextFeedbackDao()
    private val trustedSenderDao = database.trustedSenderDao()

    private val undoContextLinkStates = object : LinkedHashMap<CardActionUndoSnapshot, List<Pair<Long, String>>>() {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<CardActionUndoSnapshot, List<Pair<Long, String>>>?
        ): Boolean = size > 32
    }

    fun observeAllGroups(): Flow<List<GroupEntity>> = groupDao.observeAll()

    fun observeCaptureHealth(): Flow<CaptureHealthEntity> =
        captureHealthDao.observeHealth().map { it ?: CaptureHealthEntity() }

    fun observeVaultItems(): Flow<List<VaultItemEntity>> = vaultDao.observeAll()

    fun observeWatchWords(): Flow<List<WatchWordEntity>> = watchWordDao.observeAll()

    fun observeCardsWithHistory(): Flow<List<ScheduleCardWithHistory>> =
        scheduleCardDao.observeAllWithHistory()

    fun observeContextLinks(): Flow<List<ContextLinkEntity>> = contextLinkDao.observeAll()

    fun observeContextFeedback(): Flow<List<ContextFeedbackEntity>> = contextFeedbackDao.observeAll()

    fun observeTrustedSenders(): Flow<List<TrustedSenderEntity>> = trustedSenderDao.observeAll()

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
                    val visible = all.filter { !it.isNoise || it.importance == 1 }
                    val hidden = all.filter { it.isNoise && it.importance != 1 }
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
            val activeWords = (watchWordDao.getEnabledWords() + sharedWords()).distinct()
            val activeWordSet = activeWords.toSet()
            val grouped = parsedMessages.groupBy { it.packageName to it.groupName }
            for ((key, messages) in grouped) {
                val (packageName, groupName) = key
                val group = ensureGroupExists(packageName, groupName, capturedAt)
                if (!group.isWatched) continue
                val groupTrustedSenders = trustedSenderDao.findByGroupId(group.id)
                    .map { it.normalizedSender }
                    .toSet()

                var insertedForGroup = 0
                for (message in messages.sortedBy { it.messageTime }) {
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
                    val noise = NoiseFilter.evaluate(
                        text = message.text,
                        watchWords = activeWordSet,
                        sender = message.sender,
                        trustedSenders = groupTrustedSenders
                    )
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
                scheduleCardDao.hasAnyHistoryActionGroup(sourceMessageHash) ||
                contextLinkDao.findBySourceHash(group.id, sourceMessageHash).isNotEmpty())
        ) {
            return false
        }

        val existingGroupCards = scheduleCardDao.findActiveByGroupId(group.id)
        val standalone = OfflineCardExtractor.extract(
            text = text,
            subject = group.subject,
            sentAtMillis = sentAtMillis,
            zoneId = zoneId
        )

        if (standalone != null) {
            val plan = CardReconciler.reconcile(
                groupId = group.id,
                groupName = group.groupName,
                subject = group.subject,
                sender = sender,
                sentAtMillis = sentAtMillis,
                sourceMessageHash = sourceMessageHash,
                rawText = text,
                extracted = standalone,
                existingGroupCards = existingGroupCards
            )
            if (applyReconcilePlanLocked(plan)) {
                return true
            }
        }

        val currentMessage = if (sourceMessageHash.isNotEmpty()) {
            messageDao.findByHash(sourceMessageHash)
        } else {
            null
        } ?: return false

        val recentDescending = messageDao.findRecentContextInGroup(
            groupId = group.id,
            minTime = sentAtMillis - LocalContextEngine.MAX_CONTEXT_WINDOW_MS,
            maxTime = sentAtMillis,
            currentId = currentMessage.id,
            limit = LocalContextEngine.MAX_CONTEXT_MESSAGES
        )
        val recentChronological = recentDescending
            .filter {
                it.messageTime < currentMessage.messageTime ||
                    (it.messageTime == currentMessage.messageTime && it.id < currentMessage.id)
            }
            .asReversed()

        val existingLinks = contextLinkDao.findByGroup(group.id).map { link ->
            ExistingContextLink(
                groupId = link.groupId,
                sourceMessageHash = link.sourceMessageHash,
                rootMessageHash = link.rootMessageHash,
                cardId = link.cardId,
                relationshipType = link.relationshipType,
                processingState = link.processingState,
                rejectedValue = link.rejectedValue,
                proposedValue = link.proposedValue,
                cueToken = link.cueToken
            )
        }
        val feedbackHints = buildFeedbackHints(contextFeedbackDao.findForGroup(group.id))

        val proposal = LocalContextEngine.evaluate(
            currentMessage = currentMessage,
            recentGroupMessages = recentChronological,
            existingGroupCards = existingGroupCards,
            subject = group.subject,
            zoneId = zoneId,
            feedbackHints = feedbackHints,
            existingLinks = existingLinks
        )

        return applyContextProposalLocked(
            proposal = proposal,
            group = group,
            sender = sender,
            sentAtMillis = sentAtMillis,
            sourceMessageHash = sourceMessageHash
        )
    }

    private suspend fun applyReconcilePlanLocked(plan: ReconcilePlan): Boolean {
        return when (plan) {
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

    private suspend fun applyContextProposalLocked(
        proposal: ContextProposal,
        group: GroupEntity,
        sender: String,
        sentAtMillis: Long,
        sourceMessageHash: String
    ): Boolean {
        return when (proposal) {
            ContextProposal.NoMatch -> false
            is ContextProposal.UpdateReviewSuggestion -> {
                scheduleCardDao.updateCard(proposal.updatedCard)
                if (proposal.newHistory.isNotEmpty()) {
                    scheduleCardDao.insertHistory(
                        proposal.newHistory.map { it.copy(cardId = proposal.targetCardId) }
                    )
                }
                insertBoundedContextLinkLocked(
                    link = proposal.linkRecord,
                    resolvedCardId = proposal.targetCardId,
                    sentAtMillis = sentAtMillis
                )
                true
            }
            is ContextProposal.CreateReviewCard -> {
                val plan = LocalContextEngine.toCreateCardPlan(
                    proposal = proposal,
                    groupId = group.id,
                    groupName = group.groupName,
                    subject = group.subject,
                    sender = sender,
                    sentAtMillis = sentAtMillis,
                    sourceMessageHash = sourceMessageHash
                )
                val newCardId = scheduleCardDao.insertCard(plan.card)
                if (plan.initialHistory.isNotEmpty()) {
                    scheduleCardDao.insertHistory(plan.initialHistory.map { it.copy(cardId = newCardId) })
                }
                for (link in proposal.linkRecords) {
                    insertBoundedContextLinkLocked(
                        link = link,
                        resolvedCardId = newCardId,
                        sentAtMillis = sentAtMillis
                    )
                }
                true
            }
        }
    }

    private suspend fun insertBoundedContextLinkLocked(
        link: ContextLinkProposal,
        resolvedCardId: Long?,
        sentAtMillis: Long
    ) {
        val insertedId = contextLinkDao.insertIgnore(
            link.toEntity(
                resolvedCardId = resolvedCardId,
                sentAtMillis = sentAtMillis
            )
        )
        if (insertedId == -1L || resolvedCardId == null) return

        val linksForCard = contextLinkDao.findByCardId(resolvedCardId)
            .filter { it.evidenceSummary.isNotBlank() }
        if (linksForCard.isEmpty()) return
        val totalLen = linksForCard.sumOf { it.evidenceSummary.length }
        if (totalLen <= CardExcerptFormatter.MAX_EXCERPT_LENGTH) return

        // Enforce a total 120-char budget across all links attached to the same card.
        val count = linksForCard.size
        val baseBudget = (CardExcerptFormatter.MAX_EXCERPT_LENGTH / count).coerceAtLeast(1)
        var remaining = CardExcerptFormatter.MAX_EXCERPT_LENGTH
        for ((idx, row) in linksForCard.withIndex()) {
            val isLast = idx == linksForCard.lastIndex
            val allowance = if (isLast) remaining else minOf(baseBudget, remaining)
            val trimmed = if (row.evidenceSummary.length <= allowance) {
                row.evidenceSummary
            } else if (allowance <= 1) {
                row.evidenceSummary.take(allowance)
            } else {
                row.evidenceSummary.take(allowance - 1).trimEnd() + "…"
            }
            if (trimmed != row.evidenceSummary) {
                contextLinkDao.updateEvidenceSummaryById(row.id, trimmed)
            }
            remaining = (remaining - trimmed.length).coerceAtLeast(0)
        }
    }

    private fun ContextLinkProposal.toEntity(
        resolvedCardId: Long?,
        sentAtMillis: Long
    ): ContextLinkEntity = ContextLinkEntity(
        groupId = groupId,
        sourceMessageHash = sourceMessageHash,
        rootMessageHash = rootMessageHash.ifEmpty { sourceMessageHash },
        cardId = resolvedCardId ?: cardId,
        relationshipType = relationshipType.name,
        confidence = confidence.name,
        processingState = processingState,
        rejectedValue = rejectedValue,
        proposedValue = proposedValue,
        evidenceSummary = CardExcerptFormatter.format(evidenceSummary),
        cueToken = cueToken,
        createdAt = sentAtMillis,
        expiresAt = sentAtMillis + TimeUnit.HOURS.toMillis(RETENTION_HOURS)
    )

    private fun buildFeedbackHints(
        feedback: List<ContextFeedbackEntity>
    ): List<LocalContextFeedbackHint> {
        if (feedback.isEmpty()) return emptyList()
        return feedback
            .filter { it.cueToken.isNotBlank() }
            .groupBy { it.cueToken.lowercase(Locale.US) to it.relationshipType }
            .map { (key, rows) ->
                LocalContextFeedbackHint(
                    cueToken = key.first,
                    relationshipType = key.second,
                    wrongCount = rows.count { it.verdict == ContextFeedbackEntity.VERDICT_WRONG },
                    correctCount = rows.count { it.verdict == ContextFeedbackEntity.VERDICT_CORRECT }
                )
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
            val activeWordSet = watchWordDao.getEnabledWords().toSet() + sharedWords()
            val groupTrustedSenders = trustedSenderDao.findByGroupId(group.id)
                .map { it.normalizedSender }
                .toSet()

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
                val noise = NoiseFilter.evaluate(
                    text = line.text,
                    watchWords = activeWordSet,
                    sender = line.sender,
                    trustedSenders = groupTrustedSenders
                )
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
        val stored = messageDao.getAll().sortedWith(
            compareBy<MessageEntity> { it.messageTime }.thenBy { it.id }
        )
        val groupCache = HashMap<Long, GroupEntity?>()
        val trustedByGroup = trustedSenderDao.getAll()
            .groupBy { it.groupId }
            .mapValues { (_, list) -> list.map { it.normalizedSender }.toSet() }
        val zoneId = ZoneId.systemDefault()
        var cardsChanged = false

        for (msg in stored) {
            if (msg.contentFingerprint.isEmpty()) {
                val fp = MessageHasher.computeContentFingerprint(msg.groupId, msg.text)
                messageDao.updateContentFingerprint(msg.id, fp)
            }
            val result = NoiseFilter.evaluate(
                text = msg.text,
                watchWords = watchWords + sharedWords(),
                sender = msg.sender,
                trustedSenders = trustedByGroup[msg.groupId].orEmpty()
            )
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
            if (group != null && group.isWatched) {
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

    suspend fun approveTrustedSender(
        groupId: Long,
        groupName: String,
        senderName: String,
        createdAt: Long = System.currentTimeMillis()
    ): TrustedSenderEntity? {
        val cleanDisplay = LocalFeedbackLearner.formatSenderDisplay(senderName)
        val normKey = LocalFeedbackLearner.normalizeSenderKey(cleanDisplay)
        if (normKey.isEmpty()) return null

        var resolved: TrustedSenderEntity? = null
        var cardsChanged = false
        database.withTransaction {
            val group = groupDao.findById(groupId) ?: return@withTransaction
            val existing = trustedSenderDao.findByKey(groupId, normKey)
            if (existing != null) {
                resolved = existing
                return@withTransaction
            }
            trustedSenderDao.insertIgnore(
                TrustedSenderEntity(
                    groupId = groupId,
                    groupName = groupName.ifBlank { group.groupName },
                    senderName = cleanDisplay,
                    normalizedSender = normKey,
                    createdAt = createdAt
                )
            )
            resolved = trustedSenderDao.findByKey(groupId, normKey)
            cardsChanged = reevaluateStoredMessagesLocked(watchWordDao.getEnabledWords().toSet())
        }
        if (cardsChanged) onCardsChanged()
        return resolved
    }

    suspend fun deleteTrustedSender(id: Long) {
        var cardsChanged = false
        database.withTransaction {
            trustedSenderDao.deleteById(id)
            cardsChanged = reevaluateStoredMessagesLocked(watchWordDao.getEnabledWords().toSet())
        }
        if (cardsChanged) onCardsChanged()
    }

    suspend fun resetTrustedSenders() {
        var cardsChanged = false
        database.withTransaction {
            trustedSenderDao.deleteAll()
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
                userConfirmed = true,
                reviewReason = null,
                updatedAt = nowMillis
            )
            val insertedIds = if (existing.status != CardStatus.CONFIRMED.name || !existing.userConfirmed) {
                val entry = CardHistoryEntity(
                    cardId = existing.id,
                    fieldChanged = CardField.STATUS.name,
                    oldValue = existing.status,
                    newValue = CardStatus.CONFIRMED.name,
                    sourceSender = "You",
                    sourceTime = nowMillis,
                    sourceExcerpt = "",
                    changedByUser = true,
                    actionGroupId = "user_${UUID.randomUUID()}",
                    createdAt = nowMillis
                )
                scheduleCardDao.insertHistory(listOf(entry))
            } else {
                emptyList()
            }
            scheduleCardDao.updateCard(updated)
            val changedLinkStates = syncSuggestedLinksLocked(
                cardId = existing.id,
                nextState = ContextLinkEntity.STATE_CONFIRMED
            )
            val createdSnapshot = CardActionUndoSnapshot(
                actionLabel = "Confirmed \"${existing.title}\"",
                previousCards = listOf(existing),
                insertedHistoryIds = insertedIds
            )
            recordUndoableLinkStates(createdSnapshot, changedLinkStates)
            snapshot = createdSnapshot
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
                            sourceExcerpt = "",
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

            val nextUserConfirmed = newStatus == CardStatus.CONFIRMED
            if (changedFields.isEmpty() && existing.userConfirmed == nextUserConfirmed) return@withTransaction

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
                userConfirmed = nextUserConfirmed,
                reviewReason = if (newStatus == CardStatus.CONFIRMED) null else existing.reviewReason,
                updatedAt = nowMillis
            )
            scheduleCardDao.updateCard(updated)
            val insertedIds = scheduleCardDao.insertHistory(historyEntries)
            val changedLinkStates = when (newStatus) {
                CardStatus.CONFIRMED -> syncSuggestedLinksLocked(existing.id, ContextLinkEntity.STATE_CONFIRMED)
                CardStatus.DISMISSED -> syncSuggestedLinksLocked(existing.id, ContextLinkEntity.STATE_DISMISSED)
                else -> emptyList()
            }
            val createdSnapshot = CardActionUndoSnapshot(
                actionLabel = "Saved edits to \"$cleanedTitle\"",
                previousCards = listOf(existing),
                insertedHistoryIds = insertedIds
            )
            recordUndoableLinkStates(createdSnapshot, changedLinkStates)
            snapshot = createdSnapshot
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
                        sourceExcerpt = "",
                        changedByUser = true,
                        actionGroupId = "dismiss_${UUID.randomUUID()}",
                        createdAt = nowMillis
                    )
                )
            )
            val changedLinkStates = syncSuggestedLinksLocked(
                cardId = existing.id,
                nextState = ContextLinkEntity.STATE_DISMISSED
            )
            val createdSnapshot = CardActionUndoSnapshot(
                actionLabel = "Dismissed \"${existing.title}\"",
                previousCards = listOf(existing),
                insertedHistoryIds = insertedIds
            )
            recordUndoableLinkStates(createdSnapshot, changedLinkStates)
            snapshot = createdSnapshot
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

            val isContradictionApply = source.reviewReason == LocalContextEngine.REASON_CONTEXT_CONTRADICTION
            val sourceLinks = contextLinkDao.findByCardId(source.id)
            val sourceHistoryRows = scheduleCardDao.getHistoryForCard(source.id)
            val isCancelConflictApply = source.reviewReason == CardReconciler.REASON_CONFIRMED_CANCEL_CONFLICT ||
                ((source.reviewReason == CardReconciler.REASON_USER_EDIT_CONFLICT ||
                    source.reviewReason == "MULTIPLE_CARDS_MATCH") &&
                    sourceHistoryRows.any {
                        it.fieldChanged == CardField.STATUS.name && it.newValue == CardStatus.CANCELLED.name
                    })
            val isNegatedCancelApply = isContradictionApply &&
                target.status == CardStatus.CANCELLED.name &&
                sourceLinks.any { it.rejectedValue == CardStatus.CANCELLED.name }

            if ((source.status == CardStatus.CANCELLED.name ||
                    isCancelConflictApply ||
                    (isContradictionApply && !isNegatedCancelApply)) &&
                target.status != CardStatus.CANCELLED.name
            ) {
                mergeField(CardField.STATUS, target.status, CardStatus.CANCELLED.name) {
                    nextStatus = it
                }
            } else if (isNegatedCancelApply) {
                mergeField(CardField.DATE, target.eventDate, source.eventDate) { nextDate = it }
                mergeField(CardField.TIME, target.eventTime, source.eventTime) { nextTime = it }
                mergeField(CardField.VENUE, target.venue, source.venue) { nextVenue = it }
                val restoredStatus = if (nextDate != null && nextTime != null) {
                    CardStatus.CONFIRMED.name
                } else {
                    CardStatus.UNCONFIRMED.name
                }
                mergeField(CardField.STATUS, target.status, restoredStatus) {
                    nextStatus = it
                }
            } else {
                mergeField(CardField.DATE, target.eventDate, source.eventDate) { nextDate = it }
                mergeField(CardField.TIME, target.eventTime, source.eventTime) { nextTime = it }
                mergeField(CardField.VENUE, target.venue, source.venue) { nextVenue = it }
                if (target.status == CardStatus.UNCONFIRMED.name &&
                    (source.status == CardStatus.CONFIRMED.name || (nextDate != null && nextTime != null))
                ) {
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
                userConfirmed = nextStatus == CardStatus.CONFIRMED.name ||
                    (target.userConfirmed && nextStatus != CardStatus.CANCELLED.name),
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
            val changedLinkStates = buildList {
                addAll(syncSuggestedLinksLocked(source.id, ContextLinkEntity.STATE_CONFIRMED))
                if (nextStatus == CardStatus.CONFIRMED.name) {
                    addAll(syncSuggestedLinksLocked(target.id, ContextLinkEntity.STATE_CONFIRMED))
                }
            }
            val createdSnapshot = CardActionUndoSnapshot(
                actionLabel = "Merged into \"${target.title}\"",
                previousCards = listOf(source, target),
                insertedHistoryIds = insertedIds
            )
            recordUndoableLinkStates(createdSnapshot, changedLinkStates)
            snapshot = createdSnapshot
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
                        sourceExcerpt = "",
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
        val savedLinkStates = synchronized(undoContextLinkStates) {
            undoContextLinkStates.remove(snapshot)
        }
        database.withTransaction {
            if (snapshot.insertedHistoryIds.isNotEmpty()) {
                scheduleCardDao.deleteHistoryByIds(snapshot.insertedHistoryIds)
            }
            for (prev in snapshot.previousCards) {
                scheduleCardDao.updateCard(prev)
            }
            if (savedLinkStates != null) {
                for ((linkId, prevState) in savedLinkStates) {
                    contextLinkDao.updateStateById(linkId, prevState)
                }
            }
            undone = snapshot.previousCards.isNotEmpty()
        }
        if (undone) onCardsChanged()
        return undone
    }

    private suspend fun syncSuggestedLinksLocked(
        cardId: Long,
        nextState: String
    ): List<Pair<Long, String>> {
        val suggested = contextLinkDao.findByCardId(cardId)
            .filter { it.processingState == ContextLinkEntity.STATE_SUGGESTED }
        if (suggested.isEmpty()) return emptyList()
        val previousStates = mutableListOf<Pair<Long, String>>()
        for (link in suggested) {
            previousStates.add(link.id to link.processingState)
            contextLinkDao.updateStateById(link.id, nextState)
        }
        return previousStates
    }

    private fun recordUndoableLinkStates(
        snapshot: CardActionUndoSnapshot,
        changedLinkStates: List<Pair<Long, String>>
    ) {
        if (changedLinkStates.isEmpty()) return
        synchronized(undoContextLinkStates) {
            undoContextLinkStates[snapshot] = changedLinkStates
        }
    }

    suspend fun submitContextLinkFeedback(
        cardId: Long,
        isCorrect: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        database.withTransaction {
            val links = contextLinkDao.findByCardId(cardId).ifEmpty {
                val card = scheduleCardDao.findById(cardId)
                if (card != null && card.sourceMessageHash.isNotEmpty()) {
                    contextLinkDao.findBySourceHash(card.groupId, card.sourceMessageHash)
                } else {
                    emptyList()
                }
            }
            if (links.isEmpty()) return@withTransaction

            val nextState = if (isCorrect) {
                ContextLinkEntity.STATE_CONFIRMED
            } else {
                ContextLinkEntity.STATE_REJECTED_BY_USER
            }
            val verdict = if (isCorrect) {
                ContextFeedbackEntity.VERDICT_CORRECT
            } else {
                ContextFeedbackEntity.VERDICT_WRONG
            }

            for (link in links) {
                contextLinkDao.updateStateById(link.id, nextState)
            }

            val existingByGroup = mutableMapOf<Long, List<ContextFeedbackEntity>>()
            val seenCues = mutableSetOf<Pair<String, String>>()
            for (link in links) {
                val cue = link.cueToken.ifBlank {
                    (link.proposedValue ?: link.relationshipType).lowercase(Locale.US)
                }.take(48)
                val key = cue to link.relationshipType
                if (!seenCues.add(key)) continue

                val existing = existingByGroup.getOrPut(link.groupId) {
                    contextFeedbackDao.findForGroup(link.groupId)
                }
                existing.filter {
                    it.cardId == cardId &&
                        it.relationshipType == link.relationshipType &&
                        it.cueToken == cue
                }.forEach { prev ->
                    contextFeedbackDao.deleteById(prev.id)
                }

                contextFeedbackDao.insert(
                    ContextFeedbackEntity(
                        groupId = link.groupId,
                        cardId = cardId,
                        relationshipType = link.relationshipType,
                        cueToken = cue,
                        verdict = verdict,
                        evidenceSummary = CardExcerptFormatter.format(link.evidenceSummary),
                        createdAt = nowMillis
                    )
                )
            }
        }
    }

    suspend fun deleteContextFeedback(id: Long) {
        contextFeedbackDao.deleteById(id)
    }

    suspend fun clearAllContextFeedback() {
        contextFeedbackDao.deleteAll()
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
        var deletedMessages = 0
        database.withTransaction {
            deletedMessages = messageDao.deleteOlderThan(cutoffMillis)
            contextLinkDao.deleteExpired(nowMillis)
            contextLinkDao.redactExpiredConfirmedEvidence(nowMillis)
            scheduleCardDao.redactExpiredHistoryExcerpts(cutoffMillis)
            contextFeedbackDao.redactExpiredEvidence(cutoffMillis)
        }
        return deletedMessages
    }

    suspend fun deleteAllData() {
        database.withTransaction {
            scheduleCardDao.deleteAllHistory()
            scheduleCardDao.deleteAllCards()
            contextLinkDao.deleteAll()
            contextFeedbackDao.deleteAll()
            messageDao.deleteAll()
            vaultDao.deleteAll()
            vaultDao.deleteAllDeletedKeys()
            trustedSenderDao.deleteAll()
            watchWordDao.deleteAll()
            groupDao.deleteAll()
            captureHealthDao.ensureRowExists()
            captureHealthDao.clearTimestamps()
        }
        onCardsChanged()
    }

    suspend fun exportBackup(
        settings: BackupSettingsSnapshot,
        nowMillis: Long = System.currentTimeMillis()
    ): LocalBackupSnapshot = database.withTransaction {
        val groups = groupDao.getAll()
        val groupById = groups.associateBy { it.id }
        val watchWords = watchWordDao.getAll()
        val vaultItems = vaultDao.getAll()
        val deletedKeys = vaultDao.getAllDeletedKeys()
        val cardsWithHistory = scheduleCardDao.getAllWithHistory()
        val contextLinks = contextLinkDao.getAll()
        val contextFeedback = contextFeedbackDao.getAll()
        val trustedSenders = trustedSenderDao.getAll()

        LocalBackupSnapshot(
            exportedAt = nowMillis,
            settings = settings,
            groups = groups.map { g ->
                BackupGroupRecord(
                    originalId = g.id,
                    packageName = g.packageName,
                    groupName = g.groupName,
                    subject = g.subject,
                    isWatched = g.isWatched,
                    lastCapturedAt = g.lastCapturedAt,
                    lastLiveCapturedAt = g.lastLiveCapturedAt,
                    lastImportedAt = g.lastImportedAt,
                    lastDetectedAt = g.lastDetectedAt
                )
            },
            watchWords = watchWords.map { w ->
                BackupWatchWordRecord(
                    word = w.word,
                    normalizedWord = w.normalizedWord,
                    isEnabled = w.isEnabled,
                    isStarter = w.isStarter,
                    createdAt = w.createdAt
                )
            },
            vaultItems = vaultItems.map { v ->
                val g = groupById[v.groupId]
                BackupVaultItemRecord(
                    type = v.type,
                    value = v.value,
                    originalGroupId = v.groupId,
                    packageName = g?.packageName ?: MessageParserLogic.WHATSAPP_PACKAGE,
                    groupName = v.groupName,
                    sender = v.sender,
                    timestamp = v.timestamp,
                    dedupeKey = v.dedupeKey,
                    matchedUri = v.matchedUri,
                    matchedDisplayName = v.matchedDisplayName,
                    matchStatus = v.matchStatus,
                    ocrFlags = v.ocrFlags
                )
            },
            deletedVaultKeys = deletedKeys.map { k ->
                BackupDeletedVaultKeyRecord(
                    dedupeKey = k.dedupeKey,
                    deletedAt = k.deletedAt
                )
            },
            scheduleCards = cardsWithHistory.map { cwh ->
                val c = cwh.card
                val g = groupById[c.groupId]
                BackupCardRecord(
                    originalId = c.id,
                    originalGroupId = c.groupId,
                    packageName = g?.packageName ?: MessageParserLogic.WHATSAPP_PACKAGE,
                    groupName = c.groupName,
                    type = c.type,
                    title = c.title,
                    eventDate = c.eventDate,
                    eventTime = c.eventTime,
                    venue = c.venue,
                    status = c.status,
                    subject = c.subject,
                    confidence = c.confidence,
                    isCompleted = c.isCompleted,
                    sourceSender = c.sourceSender,
                    sourceTime = c.sourceTime,
                    sourceExcerpt = c.sourceExcerpt,
                    sourceMessageHash = c.sourceMessageHash,
                    editedFields = c.editedFields,
                    userConfirmed = c.userConfirmed,
                    reviewReason = c.reviewReason,
                    candidateCardIds = c.candidateCardIds,
                    mergedIntoCardId = c.mergedIntoCardId,
                    createdAt = c.createdAt,
                    updatedAt = c.updatedAt,
                    calendarAddedAt = c.calendarAddedAt,
                    calendarSnapshotTitle = c.calendarSnapshotTitle,
                    calendarSnapshotDate = c.calendarSnapshotDate,
                    calendarSnapshotTime = c.calendarSnapshotTime,
                    calendarSnapshotVenue = c.calendarSnapshotVenue,
                    calendarSnapshotStatus = c.calendarSnapshotStatus,
                    history = cwh.history.map { h ->
                        BackupCardHistoryRecord(
                            fieldChanged = h.fieldChanged,
                            oldValue = h.oldValue,
                            newValue = h.newValue,
                            sourceSender = h.sourceSender,
                            sourceTime = h.sourceTime,
                            sourceExcerpt = h.sourceExcerpt,
                            changedByUser = h.changedByUser,
                            actionGroupId = h.actionGroupId,
                            createdAt = h.createdAt
                        )
                    }
                )
            },
            contextLinks = contextLinks.map { l ->
                val g = groupById[l.groupId]
                BackupContextLinkRecord(
                    originalGroupId = l.groupId,
                    packageName = g?.packageName ?: MessageParserLogic.WHATSAPP_PACKAGE,
                    groupName = g?.groupName.orEmpty(),
                    sourceMessageHash = l.sourceMessageHash,
                    rootMessageHash = l.rootMessageHash,
                    originalCardId = l.cardId,
                    relationshipType = l.relationshipType,
                    confidence = l.confidence,
                    processingState = l.processingState,
                    rejectedValue = l.rejectedValue,
                    proposedValue = l.proposedValue,
                    evidenceSummary = l.evidenceSummary,
                    cueToken = l.cueToken,
                    createdAt = l.createdAt,
                    expiresAt = l.expiresAt
                )
            },
            contextFeedback = contextFeedback.map { fb ->
                val g = groupById[fb.groupId]
                BackupContextFeedbackRecord(
                    originalGroupId = fb.groupId,
                    packageName = g?.packageName ?: MessageParserLogic.WHATSAPP_PACKAGE,
                    groupName = g?.groupName.orEmpty(),
                    originalCardId = fb.cardId,
                    relationshipType = fb.relationshipType,
                    cueToken = fb.cueToken,
                    verdict = fb.verdict,
                    evidenceSummary = fb.evidenceSummary,
                    createdAt = fb.createdAt
                )
            },
            trustedSenders = trustedSenders.map { ts ->
                val g = groupById[ts.groupId]
                BackupTrustedSenderRecord(
                    originalGroupId = ts.groupId,
                    packageName = g?.packageName ?: MessageParserLogic.WHATSAPP_PACKAGE,
                    groupName = ts.groupName.ifBlank { g?.groupName.orEmpty() },
                    senderName = ts.senderName,
                    normalizedSender = ts.normalizedSender,
                    createdAt = ts.createdAt
                )
            }
        )
    }

    suspend fun restoreBackup(snapshot: LocalBackupSnapshot): BackupRestoreSummary {
        var groupsRestored = 0
        var watchWordsRestored = 0
        var vaultItemsRestored = 0
        var deletedKeysRestored = 0
        var cardsRestored = 0
        var contextLinksRestored = 0
        var contextFeedbackRestored = 0
        var trustedSendersRestored = 0

        database.withTransaction {
            val groupIdMap = mutableMapOf<Long, Long>()
            val existingGroupsByKey = groupDao.getAll()
                .associateBy { it.packageName to it.groupName }
                .toMutableMap()

            suspend fun resolveGroupId(
                originalGroupId: Long,
                packageName: String,
                groupName: String,
                fallbackDetectedAt: Long = snapshot.exportedAt
            ): Long {
                groupIdMap[originalGroupId]?.let { return it }
                val key = packageName to groupName
                val existing = existingGroupsByKey[key] ?: groupDao.findByKey(packageName, groupName)
                if (existing != null) {
                    existingGroupsByKey[key] = existing
                    groupIdMap[originalGroupId] = existing.id
                    return existing.id
                }
                val newId = groupDao.insertIgnore(
                    GroupEntity(
                        packageName = packageName,
                        groupName = groupName,
                        subject = "",
                        isWatched = false,
                        lastCapturedAt = null,
                        lastLiveCapturedAt = null,
                        lastImportedAt = null,
                        lastDetectedAt = fallbackDetectedAt
                    )
                )
                val inserted = checkNotNull(groupDao.findByKey(packageName, groupName)) {
                    "Failed to resolve restored group $packageName / $groupName"
                }
                existingGroupsByKey[key] = inserted
                groupIdMap[originalGroupId] = inserted.id
                if (newId != -1L) groupsRestored++
                return inserted.id
            }

            for (g in snapshot.groups) {
                val existing = existingGroupsByKey[g.packageName to g.groupName]
                if (existing == null) {
                    val preferredId = if (g.originalId > 0L && groupDao.findById(g.originalId) == null) {
                        g.originalId
                    } else {
                        0L
                    }
                    val insertedId = groupDao.insertIgnore(
                        GroupEntity(
                            id = preferredId,
                            packageName = g.packageName,
                            groupName = g.groupName,
                            subject = g.subject,
                            isWatched = g.isWatched,
                            lastCapturedAt = g.lastCapturedAt,
                            lastLiveCapturedAt = g.lastLiveCapturedAt,
                            lastImportedAt = g.lastImportedAt,
                            lastDetectedAt = g.lastDetectedAt
                        )
                    )
                    val loaded = checkNotNull(groupDao.findByKey(g.packageName, g.groupName))
                    existingGroupsByKey[g.packageName to g.groupName] = loaded
                    groupIdMap[g.originalId] = loaded.id
                    if (insertedId != -1L) groupsRestored++
                } else {
                    groupIdMap[g.originalId] = existing.id
                    if (g.isWatched && !existing.isWatched) {
                        groupDao.setWatched(existing.id, true)
                    }
                    if (existing.subject.isBlank() && g.subject.isNotBlank()) {
                        groupDao.updateSubject(existing.id, g.subject)
                    }
                }
            }

            for (w in snapshot.watchWords) {
                val rowId = watchWordDao.insertIgnore(
                    WatchWordEntity(
                        word = w.word,
                        normalizedWord = w.normalizedWord,
                        isEnabled = w.isEnabled,
                        isStarter = w.isStarter,
                        createdAt = w.createdAt
                    )
                )
                if (rowId != -1L) watchWordsRestored++
            }

            val existingDeletedKeys = vaultDao.getAllDeletedKeys().map { it.dedupeKey }.toMutableSet()
            for (k in snapshot.deletedVaultKeys) {
                if (existingDeletedKeys.add(k.dedupeKey)) {
                    vaultDao.insertDeletedKey(
                        DeletedVaultKeyEntity(
                            dedupeKey = k.dedupeKey,
                            deletedAt = k.deletedAt
                        )
                    )
                    deletedKeysRestored++
                }
            }

            for (v in snapshot.vaultItems) {
                if (v.dedupeKey in existingDeletedKeys) continue
                val targetGroupId = resolveGroupId(v.originalGroupId, v.packageName, v.groupName, v.timestamp)
                val isGenericPlaceholder =
                    (v.type == VaultItemType.PHOTO.name && v.value == "Photo") ||
                        (v.type == VaultItemType.FILE.name && v.value == "Document")
                val effectiveDedupeKey = if (targetGroupId == v.originalGroupId) {
                    v.dedupeKey
                } else {
                    MessageHasher.computeVaultDedupeKey(
                        groupId = targetGroupId,
                        type = v.type,
                        value = v.value,
                        sender = v.sender,
                        timestamp = v.timestamp,
                        isGenericPlaceholder = isGenericPlaceholder
                    )
                }
                if (effectiveDedupeKey in existingDeletedKeys) continue
                val rowId = vaultDao.insertIgnore(
                    VaultItemEntity(
                        type = v.type,
                        value = v.value,
                        groupId = targetGroupId,
                        groupName = v.groupName,
                        sender = v.sender,
                        timestamp = v.timestamp,
                        dedupeKey = effectiveDedupeKey,
                        matchedUri = v.matchedUri,
                        matchedDisplayName = v.matchedDisplayName,
                        matchStatus = v.matchStatus,
                        ocrFlags = v.ocrFlags
                    )
                )
                if (rowId != -1L) vaultItemsRestored++
            }

            val cardIdMap = mutableMapOf<Long, Long>()
            val newlyInsertedCards = mutableListOf<Pair<BackupCardRecord, ScheduleCardEntity>>()
            val existingCardsBySignature = scheduleCardDao.getAllWithHistory().associateBy { existing ->
                val c = existing.card
                CardRestoreSignature(
                    groupId = c.groupId,
                    type = c.type,
                    title = c.title,
                    createdAt = c.createdAt,
                    sourceMessageHash = c.sourceMessageHash
                )
            }

            for (c in snapshot.scheduleCards) {
                val targetGroupId = resolveGroupId(c.originalGroupId, c.packageName, c.groupName, c.createdAt)
                val sig = CardRestoreSignature(
                    groupId = targetGroupId,
                    type = c.type,
                    title = c.title,
                    createdAt = c.createdAt,
                    sourceMessageHash = c.sourceMessageHash
                )
                val existing = existingCardsBySignature[sig]
                if (existing != null) {
                    cardIdMap[c.originalId] = existing.card.id
                    continue
                }
                val entity = ScheduleCardEntity(
                    type = c.type,
                    title = c.title,
                    eventDate = c.eventDate,
                    eventTime = c.eventTime,
                    venue = c.venue,
                    status = c.status,
                    subject = c.subject,
                    groupId = targetGroupId,
                    groupName = c.groupName,
                    confidence = c.confidence,
                    isCompleted = c.isCompleted,
                    sourceSender = c.sourceSender,
                    sourceTime = c.sourceTime,
                    sourceExcerpt = c.sourceExcerpt,
                    sourceMessageHash = c.sourceMessageHash,
                    editedFields = c.editedFields,
                    userConfirmed = c.userConfirmed,
                    reviewReason = c.reviewReason,
                    candidateCardIds = "",
                    mergedIntoCardId = null,
                    createdAt = c.createdAt,
                    updatedAt = c.updatedAt,
                    calendarAddedAt = c.calendarAddedAt,
                    calendarSnapshotTitle = c.calendarSnapshotTitle,
                    calendarSnapshotDate = c.calendarSnapshotDate,
                    calendarSnapshotTime = c.calendarSnapshotTime,
                    calendarSnapshotVenue = c.calendarSnapshotVenue,
                    calendarSnapshotStatus = c.calendarSnapshotStatus
                )
                val insertedId = scheduleCardDao.insertCard(entity)
                val savedEntity = entity.copy(id = insertedId)
                cardIdMap[c.originalId] = insertedId
                newlyInsertedCards += c to savedEntity
                cardsRestored++
                if (c.history.isNotEmpty()) {
                    scheduleCardDao.insertHistory(
                        c.history.map { h ->
                            CardHistoryEntity(
                                cardId = insertedId,
                                fieldChanged = h.fieldChanged,
                                oldValue = h.oldValue,
                                newValue = h.newValue,
                                sourceSender = h.sourceSender,
                                sourceTime = h.sourceTime,
                                sourceExcerpt = h.sourceExcerpt,
                                changedByUser = h.changedByUser,
                                actionGroupId = h.actionGroupId,
                                createdAt = h.createdAt
                            )
                        }
                    )
                }
            }

            // Second pass remaps cross-card references (mergedIntoCardId and candidateCardIds).
            for ((backupCard, savedEntity) in newlyInsertedCards) {
                val remappedMergedInto = backupCard.mergedIntoCardId?.let { cardIdMap[it] }
                val remappedCandidates = CardExcerptFormatter.parseCandidateIds(backupCard.candidateCardIds)
                    .mapNotNull { cardIdMap[it] }
                    .distinct()
                    .joinToString(",")
                if (remappedMergedInto != savedEntity.mergedIntoCardId ||
                    remappedCandidates != savedEntity.candidateCardIds
                ) {
                    scheduleCardDao.updateCard(
                        savedEntity.copy(
                            mergedIntoCardId = remappedMergedInto,
                            candidateCardIds = remappedCandidates
                        )
                    )
                }
            }

            for (link in snapshot.contextLinks) {
                if (link.groupName.isBlank() && groupIdMap[link.originalGroupId] == null) continue
                val targetGroupId = resolveGroupId(
                    originalGroupId = link.originalGroupId,
                    packageName = link.packageName,
                    groupName = link.groupName,
                    fallbackDetectedAt = link.createdAt
                )
                val mappedCardId = link.originalCardId?.let { cardIdMap[it] }
                val rowId = contextLinkDao.insertIgnore(
                    ContextLinkEntity(
                        groupId = targetGroupId,
                        sourceMessageHash = link.sourceMessageHash,
                        rootMessageHash = link.rootMessageHash,
                        cardId = mappedCardId,
                        relationshipType = link.relationshipType,
                        confidence = link.confidence,
                        processingState = link.processingState,
                        rejectedValue = link.rejectedValue,
                        proposedValue = link.proposedValue,
                        evidenceSummary = CardExcerptFormatter.format(link.evidenceSummary),
                        cueToken = link.cueToken,
                        createdAt = link.createdAt,
                        expiresAt = link.expiresAt
                    )
                )
                if (rowId != -1L) contextLinksRestored++
            }

            val existingFeedback = contextFeedbackDao.getAll().map { existing ->
                FeedbackSignature(
                    groupId = existing.groupId,
                    relationshipType = existing.relationshipType,
                    cueToken = existing.cueToken,
                    createdAt = existing.createdAt
                )
            }.toMutableSet()
            for (fb in snapshot.contextFeedback) {
                if (fb.groupName.isBlank() && groupIdMap[fb.originalGroupId] == null) continue
                val targetGroupId = resolveGroupId(
                    originalGroupId = fb.originalGroupId,
                    packageName = fb.packageName,
                    groupName = fb.groupName,
                    fallbackDetectedAt = fb.createdAt
                )
                val sig = FeedbackSignature(
                    groupId = targetGroupId,
                    relationshipType = fb.relationshipType,
                    cueToken = fb.cueToken,
                    createdAt = fb.createdAt
                )
                if (!existingFeedback.add(sig)) continue
                contextFeedbackDao.insert(
                    ContextFeedbackEntity(
                        groupId = targetGroupId,
                        cardId = fb.originalCardId?.let { cardIdMap[it] },
                        relationshipType = fb.relationshipType,
                        cueToken = fb.cueToken,
                        verdict = fb.verdict,
                        evidenceSummary = CardExcerptFormatter.format(fb.evidenceSummary),
                        createdAt = fb.createdAt
                    )
                )
                contextFeedbackRestored++
            }

            for (ts in snapshot.trustedSenders) {
                if (ts.groupName.isBlank()) continue
                val displaySender = LocalFeedbackLearner.formatSenderDisplay(
                    ts.senderName.ifBlank { ts.normalizedSender }
                )
                val normKey = LocalFeedbackLearner.normalizeSenderKey(
                    ts.normalizedSender.ifBlank { displaySender }
                )
                if (normKey.isEmpty()) continue
                val targetGroupId = resolveGroupId(
                    originalGroupId = ts.originalGroupId,
                    packageName = ts.packageName,
                    groupName = ts.groupName,
                    fallbackDetectedAt = ts.createdAt
                )
                val rowId = trustedSenderDao.insertIgnore(
                    TrustedSenderEntity(
                        groupId = targetGroupId,
                        groupName = ts.groupName,
                        senderName = displaySender.ifBlank { normKey },
                        normalizedSender = normKey,
                        createdAt = ts.createdAt
                    )
                )
                if (rowId != -1L) trustedSendersRestored++
            }
            if (trustedSendersRestored > 0 || watchWordsRestored > 0) {
                reevaluateStoredMessagesLocked(watchWordDao.getEnabledWords().toSet())
            }
        }

        if (cardsRestored > 0 || trustedSendersRestored > 0) {
            onCardsChanged()
        }
        return BackupRestoreSummary(
            groupsRestored = groupsRestored,
            watchWordsRestored = watchWordsRestored,
            vaultItemsRestored = vaultItemsRestored,
            deletedKeysRestored = deletedKeysRestored,
            cardsRestored = cardsRestored,
            contextLinksRestored = contextLinksRestored,
            contextFeedbackRestored = contextFeedbackRestored,
            trustedSendersRestored = trustedSendersRestored
        )
    }

    private data class CardRestoreSignature(
        val groupId: Long,
        val type: String,
        val title: String,
        val createdAt: Long,
        val sourceMessageHash: String
    )

    private data class FeedbackSignature(
        val groupId: Long,
        val relationshipType: String,
        val cueToken: String,
        val createdAt: Long
    )

    companion object {
        const val RETENTION_HOURS = 72L
        const val CROSS_SOURCE_WINDOW_MS = 120_000L
    }
}
