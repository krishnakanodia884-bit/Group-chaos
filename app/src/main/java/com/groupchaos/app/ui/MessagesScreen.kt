package com.groupchaos.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.groupchaos.app.R
import com.groupchaos.app.data.GroupWithMessages
import com.groupchaos.app.data.db.MessageEntity
import com.groupchaos.app.filter.NoiseReason
import com.groupchaos.app.ui.components.EmptyStateCard
import com.groupchaos.app.ui.components.ImportChatButton
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens

@Composable
fun MessagesScreen(
    groupsWithMessages: List<GroupWithMessages>,
    targetGroupId: Long? = null,
    targetNavigationNonce: Long = 0L,
    onConsumeTargetGroup: () -> Unit = {},
    onNavigateToGroups: () -> Unit = {},
    onImportChatFile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val collapsedGroups = remember { mutableStateMapOf<Long, Boolean>() }
    val showHiddenGroups = remember { mutableStateMapOf<Long, Boolean>() }
    val listState = rememberLazyListState()

    LaunchedEffect(targetGroupId, targetNavigationNonce, groupsWithMessages) {
        if (targetGroupId != null && targetGroupId > 0L) {
            val targetIdx = groupsWithMessages.indexOfFirst { it.group.id == targetGroupId }
            if (targetIdx >= 0) {
                collapsedGroups[targetGroupId] = false
                listState.animateScrollToItem(targetIdx)
                onConsumeTargetGroup()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp)
    ) {
        Text(
            text = "Saved messages by group, newest first (auto-cleared after 72 hours). Filler greetings and reactions are hidden by default.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        ImportChatButton(
            onClick = onImportChatFile,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        if (groupsWithMessages.isEmpty()) {
            EmptyStateCard(
                iconRes = R.drawable.ic_tray,
                title = "No captured messages yet",
                description = "Enable notification access in Access, then turn on a WhatsApp group in Groups. New messages from watched groups will show up here.",
                actionLabel = "Open Groups",
                onAction = onNavigateToGroups
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(groupsWithMessages, key = { it.group.id }) { item ->
                    val isCollapsed = collapsedGroups[item.group.id] == true
                    val showHidden = showHiddenGroups[item.group.id] == true
                    GroupMessagesCard(
                        item = item,
                        isCollapsed = isCollapsed,
                        showHidden = showHidden,
                        onToggleCollapsed = {
                            collapsedGroups[item.group.id] = !isCollapsed
                        },
                        onToggleShowHidden = {
                            showHiddenGroups[item.group.id] = !showHidden
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupMessagesCard(
    item: GroupWithMessages,
    isCollapsed: Boolean,
    showHidden: Boolean,
    onToggleCollapsed: () -> Unit,
    onToggleShowHidden: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    val group = item.group
    val liveCaptured = group.lastLiveCapturedAt ?: group.lastCapturedAt
    val lastCapturedText = liveCaptured?.let { formatTimestamp(it) } ?: "Not captured yet"
    val displayedMessages = if (showHidden) item.messages else item.visibleMessages
    val hiddenCount = item.hiddenMessages.size

    val caretRotation by animateFloatAsState(
        targetValue = if (isCollapsed) 0f else 180f,
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "caretRotation"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
            ),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, extended.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(extended.cardTint)
                    .heightIn(min = 56.dp)
                    .clickable(
                        onClickLabel = if (isCollapsed) "Expand group messages" else "Collapse group messages",
                        onClick = onToggleCollapsed
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = group.groupName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (group.subject.isNotBlank()) {
                            StatusPill(
                                label = group.subject,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Text(
                        text = "Last live capture: $lastCapturedText",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (group.lastImportedAt != null) {
                        Text(
                            text = "Last manual import: ${formatTimestamp(group.lastImportedAt)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = extended.primaryText
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) {}
                ) {
                    Text(
                        text = if (isCollapsed) "Show (${displayedMessages.size})" else "Hide",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = extended.primaryText
                    )
                    Icon(
                        painter = painterResource(id = R.drawable.ic_caret_down),
                        contentDescription = null,
                        tint = extended.primaryText,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(caretRotation)
                    )
                }
            }

            if (!isCollapsed) {
                HorizontalDivider(color = extended.border)

                if (hiddenCount > 0) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(extended.surfaceSubtle.copy(alpha = 0.5f))
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (showHidden) {
                                "Showing $hiddenCount filtered message(s)"
                            } else {
                                "$hiddenCount filler message(s) hidden"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        OutlinedButton(
                            onClick = onToggleShowHidden,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(1.dp, extended.borderStrong),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (showHidden) "Hide noise ($hiddenCount)" else "Show hidden ($hiddenCount)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    HorizontalDivider(color = extended.border)
                }

                if (displayedMessages.isEmpty()) {
                    val emptyCopy = if (hiddenCount > 0) {
                        "No important messages here yet. Tap Show hidden ($hiddenCount) above to review filtered messages."
                    } else {
                        "No messages captured for this group yet."
                    }
                    Text(
                        text = emptyCopy,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    displayedMessages.forEachIndexed { index, message ->
                        MessageRow(message = message)
                        if (index < displayedMessages.lastIndex) {
                            HorizontalDivider(color = extended.border)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageRow(message: MessageEntity) {
    val extended = GroupChaosThemeTokens.colors
    val rowBackground = if (message.isNoise) {
        extended.surfaceSubtle.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val reasonLabel = NoiseReason.fromStored(message.noiseReason)?.label

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = message.sender,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (message.isNoise) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (message.isNoise && reasonLabel != null) {
                    StatusPill(
                        label = reasonLabel,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        borderColor = extended.border
                    )
                }
            }
            Text(
                text = formatShortTime(message.messageTime),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = message.text,
            style = MaterialTheme.typography.bodyLarge,
            color = if (message.isNoise) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
        )
    }
}
