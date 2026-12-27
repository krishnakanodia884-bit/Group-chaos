package com.groupchaos.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.groupchaos.app.R
import com.groupchaos.app.calendar.CalendarStalenessState
import com.groupchaos.app.calendar.CardCalendarLogic
import com.groupchaos.app.cards.CardActionUndoSnapshot
import com.groupchaos.app.cards.CardExcerptFormatter
import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardPresentationLogic
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.ContextFeedbackEntity
import com.groupchaos.app.data.db.ContextLinkEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.ui.components.SelectablePillButton
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CardActionUndoBar(
    undoSnapshot: CardActionUndoSnapshot?,
    onUndo: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (undoSnapshot == null) return
    val extended = GroupChaosThemeTokens.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = extended.cardTint,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = undoSnapshot.actionLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onUndo,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Undo",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = extended.primaryText
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_close),
                        contentDescription = "Dismiss undo notice",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RevisionTicketCard(
    item: ScheduleCardWithHistory,
    allActiveCards: List<ScheduleCardWithHistory>,
    today: LocalDate,
    isReviewContext: Boolean = false,
    forceUrgentRail: Boolean = false,
    onConfirm: (Long) -> Unit,
    onEditClick: (ScheduleCardEntity) -> Unit,
    onMergeClick: (ScheduleCardEntity) -> Unit,
    onQuickApplyToCandidate: (sourceId: Long, targetId: Long) -> Unit,
    onDismiss: (Long) -> Unit,
    onAddToCalendar: (ScheduleCardEntity) -> Unit = {},
    onAcknowledgeCalendarWarning: (Long) -> Unit = {},
    onToggleCompleted: ((Long, Boolean) -> Unit)? = null,
    isHighlighted: Boolean = false,
    contextLinks: List<ContextLinkEntity> = emptyList(),
    recordedContextFeedback: List<ContextFeedbackEntity> = emptyList(),
    hasGroupMessages: Boolean = false,
    onSubmitContextFeedback: (cardId: Long, isCorrect: Boolean) -> Unit = { _, _ -> },
    onInspectGroupMessages: (groupId: Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extended = GroupChaosThemeTokens.colors
    val card = item.card
    var showSourceAndHistory by rememberSaveable(card.id) { mutableStateOf(isReviewContext) }

    val diffs = remember(item, today) { CardPresentationLogic.latestFieldDiffs(item, today) }
    val eligibility = remember(card) { CardCalendarLogic.evaluateEligibility(card) }
    val staleness = remember(card, today) { CardCalendarLogic.evaluateStaleness(card, today) }
    val editedFields = remember(card.editedFields) { CardExcerptFormatter.parseEditedFields(card.editedFields) }
    val candidateIds = remember(card.candidateCardIds) {
        CardExcerptFormatter.parseCandidateIds(card.candidateCardIds)
    }
    val candidateTargets = remember(candidateIds, allActiveCards) {
        val byId = allActiveCards.associateBy { it.card.id }
        candidateIds.mapNotNull { byId[it]?.card }.filter {
            it.id != card.id && it.mergedIntoCardId == null && it.status != CardStatus.DISMISSED.name
        }
    }
    val sameGroupMergeTargets = remember(card.id, card.groupId, allActiveCards) {
        allActiveCards.map { it.card }.filter {
            it.id != card.id &&
                it.groupId == card.groupId &&
                it.mergedIntoCardId == null &&
                it.status != CardStatus.DISMISSED.name
        }
    }

    val railColor = when {
        forceUrgentRail || card.status == CardStatus.CANCELLED.name -> MaterialTheme.colorScheme.error
        card.status == CardStatus.NEEDS_REVIEW.name -> MaterialTheme.colorScheme.primary
        card.status == CardStatus.UNCONFIRMED.name || diffs.isNotEmpty() || staleness.isOutdated -> extended.shiftRail
        else -> extended.okRail
    }

    val statusPillLabel = when (card.status) {
        CardStatus.CANCELLED.name -> "Cancelled"
        CardStatus.NEEDS_REVIEW.name -> "Needs review"
        CardStatus.UNCONFIRMED.name -> "Unconfirmed"
        else -> if (diffs.isNotEmpty()) "Updated" else "Confirmed"
    }
    val statusPillContainer = when (card.status) {
        CardStatus.CANCELLED.name -> MaterialTheme.colorScheme.errorContainer
        CardStatus.NEEDS_REVIEW.name -> MaterialTheme.colorScheme.primaryContainer
        CardStatus.UNCONFIRMED.name -> extended.shiftContainer
        else -> if (diffs.isNotEmpty()) extended.shiftContainer else extended.okContainer
    }
    val statusPillContent = when (card.status) {
        CardStatus.CANCELLED.name -> MaterialTheme.colorScheme.onErrorContainer
        CardStatus.NEEDS_REVIEW.name -> MaterialTheme.colorScheme.onPrimaryContainer
        CardStatus.UNCONFIRMED.name -> extended.onShiftContainer
        else -> if (diffs.isNotEmpty()) extended.onShiftContainer else extended.onOkContainer
    }

    val borderColor by animateColorAsState(
        targetValue = if (isHighlighted) MaterialTheme.colorScheme.primary else extended.border,
        label = "cardHighlightBorder"
    )
    val cardContainerColor by animateColorAsState(
        targetValue = if (isHighlighted) extended.cardTint else MaterialTheme.colorScheme.surface,
        label = "cardHighlightBackground"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        color = cardContainerColor,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(if (isHighlighted) 2.dp else 1.dp, borderColor)
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(railColor)
            )
            Column(modifier = Modifier.weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Header row: status + subject + edited lock
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        ) {
                            StatusPill(
                                label = statusPillLabel,
                                containerColor = statusPillContainer,
                                contentColor = statusPillContent
                            )
                            val tagLabel = card.subject.ifBlank { card.groupName }
                            StatusPill(
                                label = tagLabel,
                                containerColor = extended.surfaceSubtle,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                borderColor = extended.border
                            )
                            if (editedFields.isNotEmpty()) {
                                StatusPill(
                                    label = "Edited",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        if (onToggleCompleted != null && card.type == CardType.DEADLINE.name) {
                            OutlinedButton(
                                onClick = { onToggleCompleted(card.id, !card.isCompleted) },
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, extended.borderStrong),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .semantics {
                                        contentDescription = if (card.isCompleted) {
                                            "Reopen ${card.title}"
                                        } else {
                                            "Mark ${card.title} done"
                                        }
                                    }
                            ) {
                                Text(
                                    text = if (card.isCompleted) "Reopen" else "Done",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    // Title
                    Text(
                        text = card.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (card.isCompleted || card.status == CardStatus.CANCELLED.name) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            }
                        ),
                        color = if (card.isCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )

                    // Current normalized Date / Time / Venue
                    val dateLabel = CardPresentationLogic.formatDateLabel(card.eventDate, today)
                    val timeLabel = card.eventTime?.let { CardPresentationLogic.formatTimeLabel(it) }
                    val venueLabel = card.venue
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (timeLabel != null) {
                            Text(
                                text = timeLabel,
                                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                color = extended.primaryText
                            )
                        } else if (card.status == CardStatus.UNCONFIRMED.name) {
                            Text(
                                text = "Time unconfirmed",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.onShiftContainer
                            )
                        }
                        if (!venueLabel.isNullOrBlank()) {
                            StatusPill(
                                label = venueLabel,
                                containerColor = extended.surfaceSubtle,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                borderColor = extended.border
                            )
                        }
                    }

                    // Signature Old -> New revision ticket strip
                    if (diffs.isNotEmpty()) {
                        Surface(
                            color = extended.shiftContainer.copy(alpha = 0.72f),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, extended.shiftRail.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                diffs.forEach { diff ->
                                    FlowRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .semantics(mergeDescendants = true) {},
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${diff.fieldLabel}:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extended.onShiftContainer
                                        )
                                        Text(
                                            text = diff.oldValue,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                textDecoration = TextDecoration.LineThrough,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_arrow_right),
                                            contentDescription = "changed to",
                                            tint = extended.shiftRail,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = diff.newValue,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Clear review prompt + 1-tap candidate apply when ambiguous/conflicting
                    if (staleness.isOutdated) {
                        CalendarOutdatedBanner(
                            staleness = staleness,
                            canUpdateCalendar = eligibility.canAddToCalendar,
                            onUpdateCalendar = { onAddToCalendar(card) },
                            onAcknowledge = { onAcknowledgeCalendarWarning(card.id) }
                        )
                    }

                    if (card.reviewReason != null || card.status == CardStatus.NEEDS_REVIEW.name) {
                        val reasonDescription = when (card.reviewReason) {
                            "MULTIPLE_CARDS_MATCH" -> "Several cards in ${card.groupName} could match this update. Choose which card to update:"
                            "AMBIGUOUS_TIME" -> "Ambiguous time (e.g. '2 baje' without AM/PM). Tap Edit to confirm exact time."
                            "USER_EDIT_CONFLICT" -> "Incoming message conflicts with a field you manually edited."
                            "CONFIRMED_CARD_CONFLICT" -> "Incoming message conflicts with a confirmed card. Review before changing anything."
                            "CONFIRMED_CANCEL_CONFLICT" -> "Incoming message says this confirmed event is cancelled. Review before cancelling."
                            "SPECULATIVE_UPDATE" -> "Uncertain/unconfirmed update — existing confirmed card stayed unchanged."
                            "FOLLOW_UP_LOCATION" -> "A nearby message may give the location. Check both messages before confirming."
                            "MULTI_PERSON_CONTEXT" -> "Combined from nearby messages in ${card.groupName}. Check the source messages before confirming."
                            "CONTEXT_CORRECTION" -> "A nearby follow-up looks like a correction. Check the earlier value and proposed update before confirming."
                            "CONTEXT_CONTRADICTION" -> "A nearby message may contradict or cancel this update. Review before changing anything."
                            "AMBIGUOUS_CONTEXT_TARGET" -> "A nearby reply could apply to multiple active updates in ${card.groupName}. Choose which card to update:"
                            else -> "Details need confirmation before locking this card."
                        }
                        Text(
                            text = reasonDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (candidateTargets.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                candidateTargets.forEach { target ->
                                    OutlinedButton(
                                        onClick = { onQuickApplyToCandidate(card.id, target.id) },
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = extended.cardTint,
                                            contentColor = extended.primaryText
                                        ),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = "Apply to \"${target.title}\" (${CardPresentationLogic.formatDateLabel(target.eventDate, today)})",
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (contextLinks.isNotEmpty()) {
                        ContextEvidenceSection(
                            contextLinks = contextLinks,
                            recordedContextFeedback = recordedContextFeedback,
                            hasGroupMessages = hasGroupMessages,
                            onSubmitFeedback = { isCorrect -> onSubmitContextFeedback(card.id, isCorrect) },
                            onInspectMessages = { onInspectGroupMessages(card.groupId) }
                        )
                    }

                    // Source line + expand toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(MaterialTheme.shapes.small)
                            .clickable(
                                onClickLabel = if (showSourceAndHistory) {
                                    "Hide source and change history"
                                } else {
                                    "Show source and change history"
                                }
                            ) { showSourceAndHistory = !showSourceAndHistory }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Source: ${card.sourceSender} · ${formatTimestamp(card.sourceTime)} (${card.groupName})",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (showSourceAndHistory) "Hide source" else "Source (${item.history.size})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = extended.primaryText
                            )
                            Icon(
                                painter = painterResource(id = R.drawable.ic_caret_down),
                                contentDescription = null,
                                tint = extended.primaryText,
                                modifier = Modifier
                                    .size(14.dp)
                                    .rotate(if (showSourceAndHistory) 180f else 0f)
                            )
                        }
                    }

                    if (showSourceAndHistory) {
                        SourceAndHistoryBox(
                            excerpt = card.sourceExcerpt,
                            history = item.history,
                            today = today,
                            hasGroupMessages = hasGroupMessages,
                            showInspectButton = contextLinks.isEmpty(),
                            onInspectGroupMessages = { onInspectGroupMessages(card.groupId) }
                        )
                    }

                    if (!eligibility.canAddToCalendar && !eligibility.disabledReason.isNullOrBlank()) {
                        Text(
                            text = "Calendar: ${eligibility.disabledReason}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = extended.border)

                // Bottom action row (>=48dp touch height)
                val calendarButtonLabel = when {
                    card.calendarAddedAt != null && eligibility.canAddToCalendar -> "New calendar event"
                    else -> "Add to calendar"
                }
                val calendarContentColor = when {
                    !eligibility.canAddToCalendar -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    staleness.isOutdated -> extended.shiftRail
                    else -> extended.primaryText
                }
                val calendarSemanticsDescription = when {
                    !eligibility.canAddToCalendar -> {
                        val reason = eligibility.disabledReason
                        if (!reason.isNullOrBlank()) {
                            "$calendarButtonLabel, disabled: $reason"
                        } else {
                            "$calendarButtonLabel, disabled"
                        }
                    }
                    else -> calendarButtonLabel
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (card.status != CardStatus.CONFIRMED.name && candidateTargets.isEmpty()) {
                        TextButton(
                            onClick = { onConfirm(card.id) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_check_circle),
                                contentDescription = null,
                                tint = extended.okRail,
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(16.dp)
                            )
                            Text("Confirm", color = extended.okRail)
                        }
                    }
                    TextButton(
                        onClick = {
                            if (eligibility.canAddToCalendar) {
                                onAddToCalendar(card)
                            }
                        },
                        enabled = eligibility.canAddToCalendar,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = calendarContentColor,
                            disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .semantics {
                                contentDescription = calendarSemanticsDescription
                            }
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_calendar),
                            contentDescription = null,
                            tint = calendarContentColor,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = calendarButtonLabel,
                            color = calendarContentColor
                        )
                    }
                    TextButton(
                        onClick = { onEditClick(card) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_edit),
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(16.dp)
                        )
                        Text("Edit")
                    }
                    if (sameGroupMergeTargets.isNotEmpty()) {
                        TextButton(
                            onClick = { onMergeClick(card) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Merge")
                        }
                    }
                    TextButton(
                        onClick = { onDismiss(card.id) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Dismiss", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarOutdatedBanner(
    staleness: CalendarStalenessState,
    canUpdateCalendar: Boolean,
    onUpdateCalendar: () -> Unit,
    onAcknowledge: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = GroupChaosThemeTokens.colors
    val containerColor = if (staleness.wasCancelled) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        extended.shiftContainer
    }
    val contentColor = if (staleness.wasCancelled) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        extended.onShiftContainer
    }
    val accentColor = if (staleness.wasCancelled) {
        MaterialTheme.colorScheme.error
    } else {
        extended.shiftRail
    }
    val summaryDetail = staleness.summaryText?.takeIf { it.isNotBlank() }
        ?: staleness.changedLabels.takeIf { it.isNotEmpty() }?.joinToString(" · ")

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_warning_circle),
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(18.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Calendar event may be outdated",
                        style = MaterialTheme.typography.titleSmall,
                        color = contentColor
                    )
                    Text(
                        text = "If you saved the event, check it in your calendar before creating another.",
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor
                    )
                    if (summaryDetail != null) {
                        Text(
                            text = summaryDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (canUpdateCalendar) {
                    OutlinedButton(
                        onClick = onUpdateCalendar,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, extended.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = extended.primaryText
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_calendar),
                            contentDescription = null,
                            tint = extended.primaryText,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = "New calendar event",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                TextButton(
                    onClick = onAcknowledge,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics {
                            contentDescription = "Got it, dismiss calendar outdated warning"
                        }
                ) {
                    Text(
                        text = "Got it",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = contentColor
                    )
                }
            }
        }
    }
}

internal fun formatContextRelationshipLabel(relationshipType: String): String {
    return when (relationshipType.uppercase(Locale.US)) {
        "PROVISIONAL_EVENT" -> "Initial event"
        "LOCATION_REPLY" -> "Location follow-up"
        "TIME_DATE_REPLY" -> "Time/date follow-up"
        "CORRECTION" -> "Correction"
        "CONFIRMATION" -> "Confirmation"
        "CONTRADICTION" -> "Possible contradiction"
        "AMBIGUOUS_TARGET" -> "Ambiguous target"
        else -> relationshipType.lowercase(Locale.US)
            .replace('_', ' ')
            .replaceFirstChar { it.titlecase(Locale.US) }
    }
}

@Composable
private fun ContextEvidenceSection(
    contextLinks: List<ContextLinkEntity>,
    recordedContextFeedback: List<ContextFeedbackEntity>,
    hasGroupMessages: Boolean,
    onSubmitFeedback: (Boolean) -> Unit,
    onInspectMessages: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = GroupChaosThemeTokens.colors
    val orderedLinks = remember(contextLinks) {
        contextLinks
            .sortedWith(compareBy<ContextLinkEntity> { it.createdAt }.thenBy { it.id })
            .distinctBy {
                listOf(
                    it.relationshipType,
                    it.rejectedValue.orEmpty(),
                    it.proposedValue.orEmpty(),
                    it.evidenceSummary
                )
            }
    }
    val latestVerdict = remember(recordedContextFeedback) {
        recordedContextFeedback
            .maxWithOrNull(compareBy<ContextFeedbackEntity> { it.createdAt }.thenBy { it.id })
            ?.verdict
    }
    val isWrongSelected = latestVerdict == ContextFeedbackEntity.VERDICT_WRONG ||
        (latestVerdict == null && contextLinks.any { it.processingState == ContextLinkEntity.STATE_REJECTED_BY_USER })
    val isCorrectSelected = latestVerdict == ContextFeedbackEntity.VERDICT_CORRECT
    val isLinkConfirmedOnly = !isWrongSelected && !isCorrectSelected &&
        contextLinks.all { it.processingState == ContextLinkEntity.STATE_CONFIRMED }

    val stateLabel = when {
        isWrongSelected -> "Marked wrong"
        isCorrectSelected -> "Marked correct"
        isLinkConfirmedOnly -> "Link confirmed"
        else -> "Needs check"
    }
    val stateContainer = when {
        isWrongSelected -> MaterialTheme.colorScheme.errorContainer
        isCorrectSelected || isLinkConfirmedOnly -> extended.okContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val stateContent = when {
        isWrongSelected -> MaterialTheme.colorScheme.onErrorContainer
        isCorrectSelected || isLinkConfirmedOnly -> extended.onOkContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Surface(
        color = extended.cardTint,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, extended.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Linked context (${orderedLinks.size})",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = extended.primaryText
                )
                StatusPill(
                    label = stateLabel,
                    containerColor = stateContainer,
                    contentColor = stateContent
                )
            }

            orderedLinks.forEachIndexed { index, link ->
                key(link.id, link.relationshipType, link.evidenceSummary) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatusPill(
                            label = formatContextRelationshipLabel(link.relationshipType),
                            containerColor = extended.surfaceSubtle,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            borderColor = extended.border
                        )
                        val rejected = link.rejectedValue?.trim()?.takeIf { it.isNotEmpty() }
                        val proposed = link.proposedValue?.trim()?.takeIf { it.isNotEmpty() }
                        if (rejected != null && proposed != null) {
                            val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
                            val onSurface = MaterialTheme.colorScheme.onSurface
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            textDecoration = TextDecoration.LineThrough,
                                            color = onSurfaceVariant
                                        )
                                    ) {
                                        append(rejected)
                                    }
                                    append(" -> ")
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.SemiBold,
                                            color = onSurface
                                        )
                                    ) {
                                        append(proposed)
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        } else if (proposed != null) {
                            Text(
                                text = "Proposed: $proposed",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        } else if (rejected != null) {
                            Text(
                                text = "Previous: $rejected",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.CenterVertically)
                            )
                        }
                    }

                    val boundedEvidence = remember(link.evidenceSummary) {
                        CardExcerptFormatter.format(link.evidenceSummary)
                    }
                    if (boundedEvidence.isNotEmpty()) {
                        Text(
                            text = "\"$boundedEvidence\"",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (boundedEvidence.endsWith("…")) {
                            Text(
                                text = "Excerpt trimmed to 120 chars (…)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            text = "Source snippet removed after 72h.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    }
                }
                if (index < orderedLinks.lastIndex) {
                    HorizontalDivider(color = extended.border)
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectablePillButton(
                    label = "Correct link",
                    selected = isCorrectSelected,
                    onClick = { onSubmitFeedback(true) }
                )
                SelectablePillButton(
                    label = "Wrong link",
                    selected = isWrongSelected,
                    onClick = { onSubmitFeedback(false) }
                )
                if (hasGroupMessages) {
                    OutlinedButton(
                        onClick = onInspectMessages,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, extended.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = extended.primaryText
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Inspect messages",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            val helperCopy = when {
                isWrongSelected -> "Saved locally as wrong link — source messages stay visible."
                isCorrectSelected -> "Saved on this phone only — source messages stay visible."
                !hasGroupMessages && orderedLinks.all { it.evidenceSummary.isBlank() } ->
                    "Source messages and context snippets expired after 72h."
                !hasGroupMessages -> "Raw source messages expired after 72h; <=120 char evidence stays saved locally."
                else -> null
            }
            if (helperCopy != null) {
                Text(
                    text = helperCopy,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SourceAndHistoryBox(
    excerpt: String,
    history: List<CardHistoryEntity>,
    today: LocalDate,
    hasGroupMessages: Boolean = false,
    showInspectButton: Boolean = false,
    onInspectGroupMessages: () -> Unit = {}
) {
    val extended = GroupChaosThemeTokens.colors
    val boundedExcerpt = remember(excerpt) { CardExcerptFormatter.format(excerpt) }
    val sorted = remember(history) {
        history.sortedWith(
            compareByDescending<CardHistoryEntity> { it.createdAt }
                .thenByDescending { it.id }
        )
    }
    Surface(
        color = extended.surfaceSubtle,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, extended.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (boundedExcerpt.isNotEmpty()) {
                Text(
                    text = "\"$boundedExcerpt\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (boundedExcerpt.endsWith("…")) {
                    Text(
                        text = "Source excerpt trimmed to 120 chars (…)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    text = "Source excerpt unavailable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (showInspectButton && hasGroupMessages) {
                OutlinedButton(
                    onClick = onInspectGroupMessages,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, extended.borderStrong),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = extended.primaryText
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Inspect messages",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
            if (sorted.isNotEmpty()) {
                HorizontalDivider(color = extended.border)
                Text(
                    text = "Change history",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                sorted.take(6).forEach { entry ->
                    val fieldEnum = CardField.entries.firstOrNull { it.name == entry.fieldChanged }
                    val detail = when {
                        entry.fieldChanged == CardField.CREATED.name ->
                            "Created (${entry.newValue.orEmpty()})"
                        entry.fieldChanged == CardField.MERGED.name ->
                            "Merged: ${entry.oldValue.orEmpty()} -> ${entry.newValue.orEmpty()}"
                        entry.oldValue != null && entry.newValue != null && fieldEnum != null ->
                            "${fieldEnum.name.lowercase().replaceFirstChar { it.uppercase() }}: " +
                                "${CardPresentationLogic.formatFieldValue(fieldEnum, entry.oldValue, today)} -> " +
                                CardPresentationLogic.formatFieldValue(fieldEnum, entry.newValue, today)
                        else -> "${entry.fieldChanged}: ${entry.newValue.orEmpty()}"
                    }
                    Text(
                        text = "$detail · ${entry.sourceSender} (${formatTimestamp(entry.sourceTime)})",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun CardEditDialog(
    card: ScheduleCardEntity,
    today: LocalDate,
    onSave: (
        type: CardType,
        title: String,
        dateIso: String?,
        time24h: String?,
        venue: String?,
        status: CardStatus
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    var titleText by remember(card.id) { mutableStateOf(card.title) }
    var dateText by remember(card.id) { mutableStateOf(card.eventDate.orEmpty()) }
    var timeText by remember(card.id) { mutableStateOf(card.eventTime.orEmpty()) }
    var venueText by remember(card.id) { mutableStateOf(card.venue.orEmpty()) }
    var selectedType by remember(card.id) {
        mutableStateOf(CardType.entries.firstOrNull { it.name == card.type } ?: CardType.SCHEDULE)
    }
    var selectedStatus by remember(card.id) {
        val current = CardStatus.entries.firstOrNull { it.name == card.status } ?: CardStatus.CONFIRMED
        mutableStateOf(if (current == CardStatus.NEEDS_REVIEW) CardStatus.CONFIRMED else current)
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Edit card",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Fields you edit here stay locked so incoming WhatsApp updates won't silently overwrite them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectablePillButton(
                        label = "Schedule",
                        selected = selectedType == CardType.SCHEDULE,
                        onClick = { selectedType = CardType.SCHEDULE }
                    )
                    SelectablePillButton(
                        label = "Deadline",
                        selected = selectedType == CardType.DEADLINE,
                        onClick = { selectedType = CardType.DEADLINE }
                    )
                }

                OutlinedTextField(
                    value = titleText,
                    onValueChange = {
                        titleText = it
                        validationError = null
                    },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.borderStrong
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = dateText,
                    onValueChange = {
                        dateText = it
                        validationError = null
                    },
                    label = { Text("Date (YYYY-MM-DD, optional)") },
                    placeholder = { Text("e.g. ${today.format(DateTimeFormatter.ISO_LOCAL_DATE)}") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.borderStrong
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SelectablePillButton(
                        label = "Today",
                        selected = dateText.trim() == today.format(DateTimeFormatter.ISO_LOCAL_DATE),
                        onClick = { dateText = today.format(DateTimeFormatter.ISO_LOCAL_DATE) }
                    )
                    SelectablePillButton(
                        label = "Tomorrow",
                        selected = dateText.trim() == today.plusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE),
                        onClick = { dateText = today.plusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE) }
                    )
                    SelectablePillButton(
                        label = "Clear date",
                        selected = dateText.isBlank(),
                        onClick = { dateText = "" }
                    )
                }

                OutlinedTextField(
                    value = timeText,
                    onValueChange = {
                        timeText = it
                        validationError = null
                    },
                    label = { Text("Time (24h HH:mm, optional)") },
                    placeholder = { Text("e.g. 14:15 for 2:15 PM") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.borderStrong
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = venueText,
                    onValueChange = { venueText = it },
                    label = { Text("Venue / room (optional)") },
                    placeholder = { Text("e.g. CS-304 or LT-2") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = extended.borderStrong
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SelectablePillButton(
                        label = "Confirmed",
                        selected = selectedStatus == CardStatus.CONFIRMED,
                        onClick = { selectedStatus = CardStatus.CONFIRMED }
                    )
                    SelectablePillButton(
                        label = "Unconfirmed",
                        selected = selectedStatus == CardStatus.UNCONFIRMED,
                        onClick = { selectedStatus = CardStatus.UNCONFIRMED }
                    )
                    SelectablePillButton(
                        label = "Cancelled",
                        selected = selectedStatus == CardStatus.CANCELLED,
                        onClick = { selectedStatus = CardStatus.CANCELLED }
                    )
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedTitle = titleText.trim()
                    if (trimmedTitle.isEmpty()) {
                        validationError = "Title cannot be blank."
                        return@Button
                    }
                    val trimmedDate = dateText.trim().ifEmpty { null }
                    if (trimmedDate != null && runCatching { LocalDate.parse(trimmedDate) }.isFailure) {
                        validationError = "Use YYYY-MM-DD date format (e.g. 2026-03-15)."
                        return@Button
                    }
                    val trimmedTime = timeText.trim().ifEmpty { null }
                    if (trimmedTime != null && runCatching { LocalTime.parse(trimmedTime) }.isFailure) {
                        validationError = "Use 24-hour HH:mm time format (e.g. 09:30 or 14:15)."
                        return@Button
                    }
                    val trimmedVenue = venueText.trim().ifEmpty { null }
                    onSave(selectedType, trimmedTitle, trimmedDate, trimmedTime, trimmedVenue, selectedStatus)
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save edits")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun CardMergeDialog(
    sourceCard: ScheduleCardEntity,
    targets: List<ScheduleCardEntity>,
    today: LocalDate,
    onMergeConfirm: (targetCardId: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    var selectedTargetId by remember(sourceCard.id, targets) {
        val candidateId = CardExcerptFormatter.parseCandidateIds(sourceCard.candidateCardIds)
            .firstOrNull { cid -> targets.any { it.id == cid } }
        mutableStateOf(candidateId ?: targets.firstOrNull()?.id)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Merge card",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose which existing card in ${sourceCard.groupName} should absorb \"${sourceCard.title}\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier.heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(targets, key = { it.id }) { target ->
                        val isSelected = target.id == selectedTargetId
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) extended.cardTint else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else extended.border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable(role = Role.RadioButton) { selectedTargetId = target.id }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = target.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            CardPresentationLogic.formatDateLabel(target.eventDate, today),
                                            target.eventTime?.let { CardPresentationLogic.formatTimeLabel(it) },
                                            target.venue
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedTargetId != null,
                onClick = { selectedTargetId?.let(onMergeConfirm) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Merge cards")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
