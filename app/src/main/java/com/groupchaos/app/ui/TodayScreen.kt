package com.groupchaos.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.groupchaos.app.R
import com.groupchaos.app.cards.CardActionUndoSnapshot
import com.groupchaos.app.cards.CardPresentationLogic
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.GroupWithMessages
import com.groupchaos.app.data.db.ContextFeedbackEntity
import com.groupchaos.app.data.db.ContextLinkEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.ui.components.EmptyStateCard
import com.groupchaos.app.ui.components.SelectablePillButton
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens
import kotlinx.coroutines.delay

enum class TodaySubTab(val label: String) {
    UPDATES("Updates"),
    REVIEW("Review"),
    RAW_LOG("Raw chat")
}

private enum class TodayScheduleFilter(val label: String) {
    ALL("All"),
    SHIFTS("Shifts"),
    CANCELLED("Cancelled"),
    CONFIRMED("Confirmed")
}

@Composable
fun TodayScreen(
    cardsWithHistory: List<ScheduleCardWithHistory>,
    groupsWithMessages: List<GroupWithMessages>,
    lastUndoSnapshot: CardActionUndoSnapshot?,
    targetGroupId: Long? = null,
    targetNavigationNonce: Long = 0L,
    subTabRequest: Pair<TodaySubTab, Long>? = null,
    onConsumeSubTabRequest: () -> Unit = {},
    onConsumeTargetGroup: () -> Unit = {},
    targetCardId: Long? = null,
    targetCardNonce: Long = 0L,
    onConsumeTargetCard: () -> Unit = {},
    onNavigateToGroups: () -> Unit,
    onImportChatFile: () -> Unit,
    onConfirmCard: (Long) -> Unit,
    onEditCard: (Long, CardType, String, String?, String?, String?, CardStatus) -> Unit,
    onMergeCards: (sourceCardId: Long, targetCardId: Long) -> Unit,
    onDismissCard: (Long) -> Unit,
    onAddToCalendar: (ScheduleCardEntity) -> Unit = {},
    onAcknowledgeCalendarWarning: (Long) -> Unit = {},
    onUndoLastAction: () -> Unit,
    onDismissUndo: () -> Unit,
    contextLinksByCardId: Map<Long, List<ContextLinkEntity>> = emptyMap(),
    contextFeedbackByCardId: Map<Long, List<ContextFeedbackEntity>> = emptyMap(),
    onSubmitContextFeedback: (Long, Boolean) -> Unit = { _, _ -> },
    onInspectGroupMessages: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extended = GroupChaosThemeTokens.colors
    val today = remember(cardsWithHistory) { CardPresentationLogic.todayLocalDate() }
    val isLargeFont = LocalDensity.current.fontScale >= 1.4f

    var activeSubTab by rememberSaveable {
        mutableStateOf(if (targetGroupId != null) TodaySubTab.RAW_LOG else TodaySubTab.UPDATES)
    }
    var scheduleFilter by rememberSaveable { mutableStateOf(TodayScheduleFilter.ALL) }
    var editingCard by remember { mutableStateOf<ScheduleCardEntity?>(null) }
    var mergingCard by remember { mutableStateOf<ScheduleCardEntity?>(null) }
    var pendingScrollCardId by remember { mutableStateOf<Long?>(null) }
    var highlightedCardId by remember { mutableStateOf<Long?>(null) }

    val updatesListState = rememberLazyListState()
    val reviewListState = rememberLazyListState()
    var localInspectTarget by remember { mutableStateOf<Pair<Long, Long>?>(null) }

    val groupsWithAvailableMessages = remember(groupsWithMessages) {
        groupsWithMessages.asSequence()
            .filter { it.messages.isNotEmpty() }
            .map { it.group.id }
            .toSet()
    }

    val effectiveTargetGroupId = targetGroupId ?: localInspectTarget?.first
    val effectiveTargetNavigationNonce = if (targetGroupId != null) {
        targetNavigationNonce
    } else {
        localInspectTarget?.second ?: 0L
    }

    val handleInspectGroupMessages: (Long) -> Unit = { groupId ->
        localInspectTarget = groupId to System.nanoTime()
        activeSubTab = TodaySubTab.RAW_LOG
        onInspectGroupMessages(groupId)
    }

    val reviewCards = remember(cardsWithHistory) {
        cardsWithHistory.filter {
            it.card.mergedIntoCardId == null &&
                (it.card.status == CardStatus.NEEDS_REVIEW.name ||
                    it.card.status == CardStatus.UNCONFIRMED.name)
        }
    }

    val scheduleCards = remember(cardsWithHistory, today) {
        CardPresentationLogic.sortTodayCards(cardsWithHistory, today)
    }

    val filteredScheduleCards = remember(scheduleCards, scheduleFilter, today) {
        when (scheduleFilter) {
            TodayScheduleFilter.ALL -> scheduleCards
            TodayScheduleFilter.SHIFTS -> scheduleCards.filter {
                CardPresentationLogic.latestFieldDiffs(it, today).isNotEmpty() ||
                    it.card.status == CardStatus.NEEDS_REVIEW.name
            }
            TodayScheduleFilter.CANCELLED -> scheduleCards.filter {
                it.card.status == CardStatus.CANCELLED.name
            }
            TodayScheduleFilter.CONFIRMED -> scheduleCards.filter {
                it.card.status == CardStatus.CONFIRMED.name
            }
        }
    }

    LaunchedEffect(targetGroupId, targetNavigationNonce) {
        if (targetGroupId != null && targetGroupId > 0L) {
            activeSubTab = TodaySubTab.RAW_LOG
        }
    }

    LaunchedEffect(subTabRequest) {
        if (subTabRequest != null) {
            activeSubTab = subTabRequest.first
            onConsumeSubTabRequest()
        }
    }

    LaunchedEffect(targetCardId, targetCardNonce) {
        if (targetCardId != null && targetCardId > 0L) {
            pendingScrollCardId = targetCardId
            highlightedCardId = targetCardId
            onConsumeTargetCard()
        }
    }

    LaunchedEffect(pendingScrollCardId, activeSubTab, scheduleCards, filteredScheduleCards, reviewCards, lastUndoSnapshot) {
        val cardId = pendingScrollCardId ?: return@LaunchedEffect
        val inSchedule = scheduleCards.any { it.card.id == cardId }
        val inReview = reviewCards.any { it.card.id == cardId }
        if (!inSchedule && !inReview) {
            return@LaunchedEffect
        }

        if (inSchedule && activeSubTab != TodaySubTab.UPDATES) {
            activeSubTab = TodaySubTab.UPDATES
            scheduleFilter = TodayScheduleFilter.ALL
            return@LaunchedEffect
        }
        if (!inSchedule && inReview && activeSubTab != TodaySubTab.REVIEW) {
            activeSubTab = TodaySubTab.REVIEW
            return@LaunchedEffect
        }

        if (activeSubTab == TodaySubTab.UPDATES) {
            if (scheduleFilter != TodayScheduleFilter.ALL &&
                filteredScheduleCards.none { it.card.id == cardId }
            ) {
                scheduleFilter = TodayScheduleFilter.ALL
                return@LaunchedEffect
            }
            val cardIdx = filteredScheduleCards.indexOfFirst { it.card.id == cardId }
            if (cardIdx >= 0) {
                val headerCount = 1 +
                    (if (lastUndoSnapshot != null) 1 else 0) +
                    (if (reviewCards.isNotEmpty()) 1 else 0)
                updatesListState.animateScrollToItem(headerCount + cardIdx)
                pendingScrollCardId = null
            }
        } else if (activeSubTab == TodaySubTab.REVIEW) {
            val cardIdx = reviewCards.indexOfFirst { it.card.id == cardId }
            if (cardIdx >= 0) {
                val headerCount = 1 + (if (lastUndoSnapshot != null) 1 else 0)
                reviewListState.animateScrollToItem(headerCount + cardIdx)
                pendingScrollCardId = null
            }
        }
    }

    LaunchedEffect(highlightedCardId, pendingScrollCardId) {
        if (highlightedCardId != null && pendingScrollCardId == null) {
            delay(2400L)
            highlightedCardId = null
        } else if (pendingScrollCardId != null) {
            delay(3000L)
            pendingScrollCardId = null
            highlightedCardId = null
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Sub-tab switcher: Updates | Review (N) | Raw chat (wraps cleanly at large font scales)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SelectablePillButton(
                label = "Updates (${scheduleCards.size})",
                selected = activeSubTab == TodaySubTab.UPDATES,
                onClick = { activeSubTab = TodaySubTab.UPDATES }
            )
            SelectablePillButton(
                label = if (reviewCards.isNotEmpty()) "Review (${reviewCards.size})" else "Review",
                selected = activeSubTab == TodaySubTab.REVIEW,
                onClick = { activeSubTab = TodaySubTab.REVIEW }
            )
            SelectablePillButton(
                label = "Raw chat",
                selected = activeSubTab == TodaySubTab.RAW_LOG,
                onClick = { activeSubTab = TodaySubTab.RAW_LOG }
            )
        }

        when (activeSubTab) {
            TodaySubTab.RAW_LOG -> {
                MessagesScreen(
                    groupsWithMessages = groupsWithMessages,
                    targetGroupId = effectiveTargetGroupId,
                    targetNavigationNonce = effectiveTargetNavigationNonce,
                    onConsumeTargetGroup = {
                        localInspectTarget = null
                        onConsumeTargetGroup()
                    },
                    onNavigateToGroups = onNavigateToGroups,
                    onImportChatFile = onImportChatFile,
                    modifier = Modifier.weight(1f)
                )
            }

            TodaySubTab.REVIEW -> {
                LazyColumn(
                    state = reviewListState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            text = "Confirm, edit, merge, or dismiss uncertain updates. Your manual edits are locked against silent overwrites.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (lastUndoSnapshot != null) {
                        item {
                            CardActionUndoBar(
                                undoSnapshot = lastUndoSnapshot,
                                onUndo = onUndoLastAction,
                                onDismiss = onDismissUndo
                            )
                        }
                    }

                    if (reviewCards.isEmpty()) {
                        item {
                            EmptyStateCard(
                                iconRes = R.drawable.ic_check_circle,
                                title = "Nothing waiting for review",
                                description = "Ambiguous Hinglish times (like \"2 baje\"), multi-card ties, and uncertain rumors appear here for your confirmation.",
                                actionLabel = "Back to Updates",
                                onAction = { activeSubTab = TodaySubTab.UPDATES }
                            )
                        }
                    } else {
                        items(reviewCards, key = { it.card.id }) { item ->
                            RevisionTicketCard(
                                item = item,
                                allActiveCards = cardsWithHistory,
                                today = today,
                                isReviewContext = true,
                                onConfirm = onConfirmCard,
                                onEditClick = { editingCard = it },
                                onMergeClick = { mergingCard = it },
                                onQuickApplyToCandidate = { srcId, tgtId -> onMergeCards(srcId, tgtId) },
                                onDismiss = onDismissCard,
                                onAddToCalendar = onAddToCalendar,
                                onAcknowledgeCalendarWarning = onAcknowledgeCalendarWarning,
                                isHighlighted = item.card.id == highlightedCardId,
                                contextLinks = contextLinksByCardId[item.card.id].orEmpty(),
                                recordedContextFeedback = contextFeedbackByCardId[item.card.id].orEmpty(),
                                hasGroupMessages = item.card.groupId in groupsWithAvailableMessages,
                                onSubmitContextFeedback = onSubmitContextFeedback,
                                onInspectGroupMessages = handleInspectGroupMessages
                            )
                        }
                    }
                }
            }

            TodaySubTab.UPDATES -> {
                LazyColumn(
                    state = updatesListState,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TodayScheduleFilter.entries.forEach { filter ->
                                SelectablePillButton(
                                    label = filter.label,
                                    selected = scheduleFilter == filter,
                                    onClick = { scheduleFilter = filter }
                                )
                            }
                        }
                    }

                    if (lastUndoSnapshot != null) {
                        item {
                            CardActionUndoBar(
                                undoSnapshot = lastUndoSnapshot,
                                onUndo = onUndoLastAction,
                                onDismiss = onDismissUndo
                            )
                        }
                    }

                    if (reviewCards.isNotEmpty()) {
                        item {
                            Surface(
                                color = extended.cardTint,
                                shape = MaterialTheme.shapes.large,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (isLargeFont) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = if (reviewCards.size == 1) "1 item needs your review" else "${reviewCards.size} items need your review",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.semantics { heading() }
                                        )
                                        Text(
                                            text = "Unclear times or multi-card matches won't overwrite confirmed slots automatically.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(
                                            onClick = { activeSubTab = TodaySubTab.REVIEW },
                                            shape = MaterialTheme.shapes.medium,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text("Review")
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = if (reviewCards.size == 1) "1 item needs your review" else "${reviewCards.size} items need your review",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.semantics { heading() }
                                            )
                                            Text(
                                                text = "Unclear times or multi-card matches won't overwrite confirmed slots automatically.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            onClick = { activeSubTab = TodaySubTab.REVIEW },
                                            shape = MaterialTheme.shapes.medium,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Review")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredScheduleCards.isEmpty()) {
                        item {
                            val title = if (scheduleCards.isEmpty()) {
                                "No schedule cards yet"
                            } else {
                                "No ${scheduleFilter.label.lowercase()} schedule cards"
                            }
                            EmptyStateCard(
                                iconRes = R.drawable.ic_nav_today,
                                title = title,
                                description = if (scheduleCards.isEmpty()) {
                                    "Turn on a watched group in Groups or import a chat export from Raw chat. Extracted class, lab, quiz, and venue updates appear here."
                                } else {
                                    "Switch filters above or check Raw chat for captured messages."
                                },
                                actionLabel = if (scheduleCards.isEmpty()) "Open Raw chat" else "Show all",
                                onAction = {
                                    if (scheduleCards.isEmpty()) {
                                        activeSubTab = TodaySubTab.RAW_LOG
                                    } else {
                                        scheduleFilter = TodayScheduleFilter.ALL
                                    }
                                }
                            )
                        }
                    } else {
                        items(filteredScheduleCards, key = { it.card.id }) { item ->
                            RevisionTicketCard(
                                item = item,
                                allActiveCards = cardsWithHistory,
                                today = today,
                                onConfirm = onConfirmCard,
                                onEditClick = { editingCard = it },
                                onMergeClick = { mergingCard = it },
                                onQuickApplyToCandidate = { srcId, tgtId -> onMergeCards(srcId, tgtId) },
                                onDismiss = onDismissCard,
                                onAddToCalendar = onAddToCalendar,
                                onAcknowledgeCalendarWarning = onAcknowledgeCalendarWarning,
                                isHighlighted = item.card.id == highlightedCardId,
                                contextLinks = contextLinksByCardId[item.card.id].orEmpty(),
                                recordedContextFeedback = contextFeedbackByCardId[item.card.id].orEmpty(),
                                hasGroupMessages = item.card.groupId in groupsWithAvailableMessages,
                                onSubmitContextFeedback = onSubmitContextFeedback,
                                onInspectGroupMessages = handleInspectGroupMessages
                            )
                        }
                    }
                }
            }
        }
    }

    editingCard?.let { card ->
        CardEditDialog(
            card = card,
            today = today,
            onSave = { newType, newTitle, newDate, newTime, newVenue, newStatus ->
                onEditCard(card.id, newType, newTitle, newDate, newTime, newVenue, newStatus)
                editingCard = null
            },
            onDismiss = { editingCard = null }
        )
    }

    mergingCard?.let { source ->
        val targets = cardsWithHistory
            .map { it.card }
            .filter {
                it.id != source.id &&
                    it.groupId == source.groupId &&
                    it.mergedIntoCardId == null &&
                    it.status != CardStatus.DISMISSED.name
            }
        CardMergeDialog(
            sourceCard = source,
            targets = targets,
            today = today,
            onMergeConfirm = { targetId ->
                onMergeCards(source.id, targetId)
                mergingCard = null
            },
            onDismiss = { mergingCard = null }
        )
    }
}
