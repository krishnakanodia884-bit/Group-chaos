package com.groupchaos.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.groupchaos.app.R
import com.groupchaos.app.cards.CardActionUndoSnapshot
import com.groupchaos.app.cards.CardPresentationLogic
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.cards.DeadlineUrgencyGroup
import com.groupchaos.app.data.db.ContextFeedbackEntity
import com.groupchaos.app.data.db.ContextLinkEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.ui.components.EmptyStateCard
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens
import kotlinx.coroutines.delay

@Composable
fun DeadlinesScreen(
    cardsWithHistory: List<ScheduleCardWithHistory>,
    lastUndoSnapshot: CardActionUndoSnapshot?,
    onConfirmCard: (Long) -> Unit,
    onEditCard: (Long, CardType, String, String?, String?, String?, CardStatus) -> Unit,
    onMergeCards: (sourceCardId: Long, targetCardId: Long) -> Unit,
    onDismissCard: (Long) -> Unit,
    onAddToCalendar: (ScheduleCardEntity) -> Unit = {},
    onAcknowledgeCalendarWarning: (Long) -> Unit = {},
    onToggleDeadlineCompleted: (Long, Boolean) -> Unit,
    onUndoLastAction: () -> Unit,
    onDismissUndo: () -> Unit,
    onNavigateToGroups: () -> Unit,
    targetCardId: Long? = null,
    targetCardNonce: Long = 0L,
    onConsumeTargetCard: () -> Unit = {},
    contextLinksByCardId: Map<Long, List<ContextLinkEntity>> = emptyMap(),
    contextFeedbackByCardId: Map<Long, List<ContextFeedbackEntity>> = emptyMap(),
    groupsWithAvailableMessages: Set<Long> = emptySet(),
    onSubmitContextFeedback: (Long, Boolean) -> Unit = { _, _ -> },
    onInspectGroupMessages: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extended = GroupChaosThemeTokens.colors
    val today = remember(cardsWithHistory) { CardPresentationLogic.todayLocalDate() }
    val grouped = remember(cardsWithHistory, today) {
        CardPresentationLogic.sortDeadlines(cardsWithHistory, today)
    }

    val listState = rememberLazyListState()
    var editingCard by remember { mutableStateOf<ScheduleCardEntity?>(null) }
    var mergingCard by remember { mutableStateOf<ScheduleCardEntity?>(null) }
    var pendingScrollCardId by remember { mutableStateOf<Long?>(null) }
    var highlightedCardId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(targetCardId, targetCardNonce) {
        if (targetCardId != null && targetCardId > 0L) {
            pendingScrollCardId = targetCardId
            highlightedCardId = targetCardId
            onConsumeTargetCard()
        }
    }

    LaunchedEffect(pendingScrollCardId, grouped, lastUndoSnapshot) {
        val cardId = pendingScrollCardId ?: return@LaunchedEffect
        var index = 1 + (if (lastUndoSnapshot != null) 1 else 0)
        var targetIndex = -1
        for ((_, itemsInBucket) in grouped) {
            index += 1 // bucket header
            val posInBucket = itemsInBucket.indexOfFirst { it.card.id == cardId }
            if (posInBucket >= 0) {
                targetIndex = index + posInBucket
                break
            }
            index += itemsInBucket.size
        }
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
            pendingScrollCardId = null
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

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Assignments, forms, and submission deadlines sorted by urgency with extended dates and source history.",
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

        if (grouped.isEmpty()) {
            item {
                EmptyStateCard(
                    iconRes = R.drawable.ic_nav_deadlines,
                    title = "No deadlines captured yet",
                    description = "Submission dates, form cutoffs, and extended deadlines from watched groups will appear here automatically.",
                    actionLabel = "Open Groups",
                    onAction = onNavigateToGroups
                )
            }
        } else {
            grouped.forEach { (bucket, itemsInBucket) ->
                item(key = "header_${bucket.name}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .semantics(mergeDescendants = true) { heading() },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bucket.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = when (bucket) {
                                DeadlineUrgencyGroup.OVERDUE -> MaterialTheme.colorScheme.error
                                DeadlineUrgencyGroup.TODAY -> extended.onShiftContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        StatusPill(
                            label = "${itemsInBucket.size}",
                            containerColor = when (bucket) {
                                DeadlineUrgencyGroup.OVERDUE -> MaterialTheme.colorScheme.errorContainer
                                DeadlineUrgencyGroup.TODAY -> extended.shiftContainer
                                else -> extended.surfaceSubtle
                            },
                            contentColor = when (bucket) {
                                DeadlineUrgencyGroup.OVERDUE -> MaterialTheme.colorScheme.onErrorContainer
                                DeadlineUrgencyGroup.TODAY -> extended.onShiftContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                items(itemsInBucket, key = { it.card.id }) { item ->
                    RevisionTicketCard(
                        item = item,
                        allActiveCards = cardsWithHistory,
                        today = today,
                        forceUrgentRail = bucket == DeadlineUrgencyGroup.OVERDUE,
                        onConfirm = onConfirmCard,
                        onEditClick = { editingCard = it },
                        onMergeClick = { mergingCard = it },
                        onQuickApplyToCandidate = { srcId, tgtId -> onMergeCards(srcId, tgtId) },
                        onDismiss = onDismissCard,
                        onAddToCalendar = onAddToCalendar,
                        onAcknowledgeCalendarWarning = onAcknowledgeCalendarWarning,
                        onToggleCompleted = onToggleDeadlineCompleted,
                        isHighlighted = item.card.id == highlightedCardId,
                        contextLinks = contextLinksByCardId[item.card.id].orEmpty(),
                        recordedContextFeedback = contextFeedbackByCardId[item.card.id].orEmpty(),
                        hasGroupMessages = item.card.groupId in groupsWithAvailableMessages,
                        onSubmitContextFeedback = onSubmitContextFeedback,
                        onInspectGroupMessages = onInspectGroupMessages
                    )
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
