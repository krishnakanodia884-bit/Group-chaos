package com.groupchaos.app.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.groupchaos.app.R
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.MessageEntity
import com.groupchaos.app.ui.formatShortTime
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens

private const val MAX_PANEL_MESSAGES = 14

private enum class SidePanelTabMode {
    CARDS,
    GROUPS,
    MESSAGES
}

@Immutable
private data class SidePanelGreenPalette(
    val accent: Color,
    val accentText: Color,
    val headerBg: Color,
    val sectionBg: Color,
    val pillBg: Color,
    val border: Color,
    val onAccent: Color
)

private fun resolveGreenPalette(isDarkSurface: Boolean): SidePanelGreenPalette {
    return if (isDarkSurface) {
        SidePanelGreenPalette(
            accent = Color(0xFF4ADE80),
            accentText = Color(0xFF86EFAC),
            headerBg = Color(0xFF102A1C),
            sectionBg = Color(0xFF142E20),
            pillBg = Color(0xFF1B432C),
            border = Color(0xFF285E3E),
            onAccent = Color(0xFF052E16)
        )
    } else {
        SidePanelGreenPalette(
            accent = Color(0xFF16A34A),
            accentText = Color(0xFF15803D),
            headerBg = Color(0xFFDCFCE7),
            sectionBg = Color(0xFFECFDF3),
            pillBg = Color(0xFFBBF7D0),
            border = Color(0xFF86EFAC),
            onAccent = Color(0xFFFFFFFF)
        )
    }
}

/**
 * Compact floating panel content composable matching the circular green logo trigger.
 * Supports S/M/L quick size presets and corner drag-to-resize, defaults to a watched-groups
 * overview with drill-down per group and a Messages view, and uses Column + verticalScroll
 * instead of LazyColumn so pre-warmed expansion and live resizing render immediately.
 */
@Composable
fun SidePanelContent(
    snapshot: SidePanelUiSnapshot,
    panelWidthDp: Int = 248,
    bodyHeightDp: Int = 200,
    isAnchoredRight: Boolean = true,
    isDarkSurface: Boolean = isSystemInDarkTheme(),
    activePresetLabel: String = "S",
    onCyclePreset: () -> Unit = {},
    onDragResizeDelta: (deltaWidthDp: Float, deltaHeightDp: Float) -> Unit = { _, _ -> },
    onDragResizeFinish: () -> Unit = {},
    onOpenCardInApp: (CardType) -> Unit = {},
    onOpenTodayCardsInApp: () -> Unit = {},
    onOpenGroupInApp: (Long) -> Unit,
    onOpenGroupsTabInApp: () -> Unit,
    onOpenMessagesTabInApp: () -> Unit,
    onTurnOffPanel: () -> Unit,
    onMinimizePanel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = GroupChaosThemeTokens.colors
    val palette = remember(isDarkSurface) { resolveGreenPalette(isDarkSurface) }
    val panelWidth = panelWidthDp.dp
    val maxBodyHeight = bodyHeightDp.dp
    val totalMessages = remember(snapshot.sections, snapshot.groups) {
        maxOf(
            snapshot.sections.sumOf { it.messages.size },
            snapshot.groups.sumOf { it.messageCount }
        )
    }

    var activeMode by remember { mutableStateOf(SidePanelTabMode.CARDS) }
    var selectedGroupId by remember { mutableStateOf<Long?>(null) }

    val selectedGroup = remember(snapshot.groups, selectedGroupId) {
        selectedGroupId?.let { id -> snapshot.groups.firstOrNull { it.groupId == id } }
    }

    LaunchedEffect(snapshot.groups, selectedGroupId) {
        if (selectedGroupId != null && selectedGroup == null) {
            selectedGroupId = null
        }
    }

    val drilledGroup = if (activeMode == SidePanelTabMode.GROUPS) selectedGroup else null

    Box(modifier = modifier.padding(4.dp)) {
        Surface(
            modifier = Modifier.width(panelWidth),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            border = BorderStroke(1.5.dp, palette.border)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Compact light-green header bar
                Surface(
                    color = palette.headerBg,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 4.dp)
                        ) {
                            Text(
                                text = when (activeMode) {
                                    SidePanelTabMode.CARDS -> "Updates (${snapshot.cards.size})"
                                    else -> "Groups (${snapshot.watchedGroupCount})"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.accentText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            CompactPill(
                                label = if (snapshot.needsReviewCount > 0) {
                                    "${snapshot.needsReviewCount} review"
                                } else {
                                    "${snapshot.watchedGroupCount} groups"
                                },
                                containerColor = palette.pillBg,
                                contentColor = palette.accentText
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            PresetSizePill(
                                activePresetLabel = activePresetLabel,
                                palette = palette,
                                onClick = onCyclePreset
                            )
                            IconButton(
                                onClick = onMinimizePanel,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_close),
                                    contentDescription = "Minimize floating window",
                                    tint = palette.accentText,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = palette.border)

                // Compact mode pills: Cards vs Groups vs Messages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModePillButton(
                        label = "Cards (${snapshot.cards.size})",
                        isSelected = activeMode == SidePanelTabMode.CARDS,
                        palette = palette,
                        onClick = {
                            activeMode = SidePanelTabMode.CARDS
                            selectedGroupId = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ModePillButton(
                        label = "Groups (${snapshot.watchedGroupCount})",
                        isSelected = activeMode == SidePanelTabMode.GROUPS,
                        palette = palette,
                        onClick = {
                            activeMode = SidePanelTabMode.GROUPS
                            selectedGroupId = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ModePillButton(
                        label = "Msgs ($totalMessages)",
                        isSelected = activeMode == SidePanelTabMode.MESSAGES,
                        palette = palette,
                        onClick = {
                            activeMode = SidePanelTabMode.MESSAGES
                            selectedGroupId = null
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = extended.border)

                // Scrollable body capped at maxBodyHeight
                when {
                    drilledGroup != null -> {
                        GroupMessagesDrilldownBody(
                            group = drilledGroup,
                            messages = snapshot.messagesByGroup[drilledGroup.groupId].orEmpty(),
                            maxBodyHeight = maxBodyHeight,
                            palette = palette,
                            onBackToAllGroups = { selectedGroupId = null }
                        )
                    }
                    activeMode == SidePanelTabMode.CARDS -> {
                        CardsOverviewBody(
                            cards = snapshot.cards,
                            maxBodyHeight = maxBodyHeight,
                            palette = palette,
                            onCardClick = { card -> onOpenCardInApp(card.type) }
                        )
                    }
                    activeMode == SidePanelTabMode.GROUPS -> {
                        GroupsOverviewBody(
                            groups = snapshot.groups,
                            totalGroupCount = snapshot.totalGroupCount,
                            maxBodyHeight = maxBodyHeight,
                            palette = palette,
                            onSelectGroup = { groupId -> selectedGroupId = groupId }
                        )
                    }
                    else -> {
                        MessagesBySubjectBody(
                            sections = snapshot.sections,
                            totalMessages = totalMessages,
                            maxBodyHeight = maxBodyHeight,
                            palette = palette
                        )
                    }
                }

                HorizontalDivider(color = extended.border)

                // Unmistakable bottom actions: Open app vs Turn off
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val groupId = drilledGroup?.groupId
                            when {
                                groupId != null -> onOpenGroupInApp(groupId)
                                activeMode == SidePanelTabMode.CARDS -> onOpenTodayCardsInApp()
                                activeMode == SidePanelTabMode.GROUPS -> onOpenGroupsTabInApp()
                                else -> onOpenMessagesTabInApp()
                            }
                        },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                    ) {
                        Text(
                            text = "Open app",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onTurnOffPanel,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                    ) {
                        Text(
                            text = "Turn off",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(color = extended.border)

                // Corner drag-to-resize footer strip anchored in open space away from screen edge
                ResizeFooterStrip(
                    panelWidthDp = panelWidthDp,
                    bodyHeightDp = bodyHeightDp,
                    isAnchoredRight = isAnchoredRight,
                    palette = palette,
                    onDragResizeDelta = onDragResizeDelta,
                    onDragResizeFinish = onDragResizeFinish
                )
            }
        }
    }
}

@Composable
private fun PresetSizePill(
    activePresetLabel: String,
    palette: SidePanelGreenPalette,
    onClick: () -> Unit
) {
    val labelText = if (activePresetLabel.length <= 2) {
        "Size: $activePresetLabel"
    } else {
        activePresetLabel
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = palette.accentText,
        shape = MaterialTheme.shapes.small,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.7f)),
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(MaterialTheme.shapes.small)
            .semantics { contentDescription = "Cycle floating window size" }
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
        ) {
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.accentText,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ResizeFooterStrip(
    panelWidthDp: Int,
    bodyHeightDp: Int,
    isAnchoredRight: Boolean,
    palette: SidePanelGreenPalette,
    onDragResizeDelta: (deltaWidthDp: Float, deltaHeightDp: Float) -> Unit,
    onDragResizeFinish: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.sectionBg),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isAnchoredRight) {
            ResizeGripHandle(
                isAnchoredRight = true,
                palette = palette,
                onDragResizeDelta = onDragResizeDelta,
                onDragResizeFinish = onDragResizeFinish
            )
        }

        Text(
            text = "Drag corner to resize • ${panelWidthDp}×${bodyHeightDp}",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isAnchoredRight) TextAlign.Start else TextAlign.End,
            modifier = Modifier
                .weight(1f)
                .padding(
                    start = if (isAnchoredRight) 2.dp else 10.dp,
                    end = if (isAnchoredRight) 10.dp else 2.dp
                )
        )

        if (!isAnchoredRight) {
            ResizeGripHandle(
                isAnchoredRight = false,
                palette = palette,
                onDragResizeDelta = onDragResizeDelta,
                onDragResizeFinish = onDragResizeFinish
            )
        }
    }
}

@Composable
private fun ResizeGripHandle(
    isAnchoredRight: Boolean,
    palette: SidePanelGreenPalette,
    onDragResizeDelta: (deltaWidthDp: Float, deltaHeightDp: Float) -> Unit,
    onDragResizeFinish: () -> Unit
) {
    val density = LocalDensity.current.density
    val currentOnDelta by rememberUpdatedState(onDragResizeDelta)
    val currentOnFinish by rememberUpdatedState(onDragResizeFinish)

    Box(
        contentAlignment = if (isAnchoredRight) Alignment.BottomStart else Alignment.BottomEnd,
        modifier = Modifier
            .size(width = 48.dp, height = 28.dp)
            .semantics { contentDescription = "Drag corner to resize floating window" }
            .pointerInput(isAnchoredRight, density) {
                detectDragGestures(
                    onDragEnd = { currentOnFinish() },
                    onDragCancel = { currentOnFinish() }
                ) { change, dragAmount ->
                    change.consume()
                    val dw = if (isAnchoredRight) -dragAmount.x / density else dragAmount.x / density
                    val dh = dragAmount.y / density
                    currentOnDelta(dw, dh)
                }
            }
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_resize_grip),
            contentDescription = null,
            tint = palette.accentText,
            modifier = Modifier
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .size(16.dp)
                .graphicsLayer { scaleX = if (isAnchoredRight) -1f else 1f }
        )
    }
}

@Composable
private fun ModePillButton(
    label: String,
    isSelected: Boolean,
    palette: SidePanelGreenPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = GroupChaosThemeTokens.colors
    Surface(
        color = if (isSelected) palette.pillBg else MaterialTheme.colorScheme.surface,
        contentColor = if (isSelected) palette.accentText else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.small,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) palette.accent else extended.border
        ),
        modifier = modifier
            .heightIn(min = 32.dp)
            .clip(MaterialTheme.shapes.small)
            .semantics { selected = isSelected }
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CardsOverviewBody(
    cards: List<SidePanelCardSummary>,
    maxBodyHeight: Dp,
    palette: SidePanelGreenPalette,
    onCardClick: (SidePanelCardSummary) -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    if (cards.isEmpty()) {
        Text(
            text = "No schedule or deadline cards extracted yet. Switch to Groups or Msgs, or tap Open app.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp)
        )
        return
    }

    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxBodyHeight)
            .verticalScroll(scrollState)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        cards.take(MAX_PANEL_MESSAGES).forEach { card ->
            val railColor = when (card.status) {
                CardStatus.CANCELLED -> MaterialTheme.colorScheme.error
                CardStatus.NEEDS_REVIEW -> MaterialTheme.colorScheme.primary
                CardStatus.UNCONFIRMED -> extended.shiftRail
                else -> if (card.oldTimeLabel != null || card.oldVenue != null) extended.shiftRail else palette.accent
            }
            val badgeText = when {
                card.status == CardStatus.CANCELLED -> "Cancelled"
                card.status == CardStatus.NEEDS_REVIEW -> "Review"
                card.status == CardStatus.UNCONFIRMED -> "Unconfirmed"
                card.type == CardType.DEADLINE -> "Deadline"
                card.oldTimeLabel != null || card.oldVenue != null -> "Shifted"
                else -> "Schedule"
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { onCardClick(card) },
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, extended.border)
            ) {
                Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(railColor)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = card.title,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 6.dp)
                            )
                            CompactPill(
                                label = badgeText,
                                containerColor = if (card.status == CardStatus.CANCELLED) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    palette.pillBg
                                },
                                contentColor = if (card.status == CardStatus.CANCELLED) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    palette.accentText
                                }
                            )
                        }

                        val scheduleSummary = listOfNotNull(
                            card.dateLabel,
                            card.timeLabel,
                            card.venue
                        ).joinToString(" • ")

                        Text(
                            text = scheduleSummary,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Medium,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (card.oldTimeLabel != null || card.oldVenue != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val oldText = listOfNotNull(card.oldTimeLabel, card.oldVenue).joinToString(" ")
                                val newText = listOfNotNull(
                                    card.oldTimeLabel?.let { card.timeLabel },
                                    card.oldVenue?.let { card.venue }
                                ).joinToString(" ")
                                Text(
                                    text = oldText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        textDecoration = TextDecoration.LineThrough,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = "→",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extended.shiftRail
                                )
                                Text(
                                    text = newText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Text(
                            text = "${card.groupName} • ${card.sourceSender}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupsOverviewBody(
    groups: List<SidePanelGroupSummary>,
    totalGroupCount: Int,
    maxBodyHeight: Dp,
    palette: SidePanelGreenPalette,
    onSelectGroup: (Long) -> Unit
) {
    val extended = GroupChaosThemeTokens.colors

    if (groups.isEmpty()) {
        val emptyCopy = if (totalGroupCount > 0) {
            "$totalGroupCount groups detected, none watched yet. Tap Open app to enable groups."
        } else {
            "No watched groups yet. Tap Open app to select WhatsApp groups."
        }
        Text(
            text = emptyCopy,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp)
        )
        return
    }

    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxBodyHeight)
            .verticalScroll(scrollState)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        groups.forEach { group ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { onSelectGroup(group.groupId) },
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.medium,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, extended.border)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = group.groupName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 6.dp)
                        )
                        CompactPill(
                            label = if (group.messageCount == 1) "1 msg" else "${group.messageCount} msgs",
                            containerColor = if (group.messageCount > 0) palette.pillBg else extended.surfaceSubtle,
                            contentColor = if (group.messageCount > 0) palette.accentText else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val timeOrEmpty = if (group.messageCount > 0 && group.latestMessageTime > 0L) {
                        formatShortTime(group.latestMessageTime)
                    } else {
                        "No recent updates"
                    }

                    if (group.subject.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CompactPill(
                                label = group.subject,
                                containerColor = palette.sectionBg,
                                contentColor = palette.accentText,
                                borderColor = palette.border,
                                modifier = Modifier
                                    .weight(1f, fill = false)
                                    .padding(end = 6.dp)
                            )
                            Text(
                                text = timeOrEmpty,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    } else {
                        Text(
                            text = timeOrEmpty,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupMessagesDrilldownBody(
    group: SidePanelGroupSummary,
    messages: List<MessageEntity>,
    maxBodyHeight: Dp,
    palette: SidePanelGreenPalette,
    onBackToAllGroups: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxBodyHeight)
    ) {
        // Pinned back row inside the drill-down view
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.sectionBg)
                .clickable(onClick = onBackToAllGroups)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_caret_down),
                    contentDescription = "Back to all groups",
                    tint = palette.accentText,
                    modifier = Modifier
                        .size(14.dp)
                        .rotate(90f)
                )
                Text(
                    text = "All groups",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accentText,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Text(
                text = group.groupName,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(start = 8.dp)
            )
        }

        HorizontalDivider(color = palette.border)

        if (messages.isEmpty()) {
            Text(
                text = "No recent updates in this group (last 72h).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        } else {
            val capped = messages.take(MAX_PANEL_MESSAGES)
            val scrollState = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(scrollState)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    shadowElevation = 0.dp,
                    tonalElevation = 0.dp,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        capped.forEachIndexed { index, msg ->
                            CompactMessageRow(
                                msg = msg,
                                showGroupName = false,
                                senderColor = palette.accentText
                            )
                            if (index < capped.lastIndex) {
                                HorizontalDivider(color = extended.border)
                            }
                        }
                    }
                }
                if (messages.size > MAX_PANEL_MESSAGES) {
                    Text(
                        text = "Showing newest $MAX_PANEL_MESSAGES of ${messages.size}. Tap Open app for all.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MessagesBySubjectBody(
    sections: List<SidePanelSection>,
    totalMessages: Int,
    maxBodyHeight: Dp,
    palette: SidePanelGreenPalette
) {
    if (sections.isEmpty()) {
        Text(
            text = "No recent updates from watched groups yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(12.dp)
        )
        return
    }

    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = maxBodyHeight)
            .verticalScroll(scrollState)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        var remainingMessages = MAX_PANEL_MESSAGES
        for (section in sections) {
            if (remainingMessages <= 0) break
            val slice = section.messages.take(remainingMessages)
            remainingMessages -= slice.size
            CompactSubjectCard(
                subjectLabel = section.subjectLabel,
                messages = slice,
                totalInSection = section.messages.size,
                palette = palette
            )
        }
        if (totalMessages > MAX_PANEL_MESSAGES) {
            Text(
                text = "Showing newest $MAX_PANEL_MESSAGES of $totalMessages updates.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
private fun CompactSubjectCard(
    subjectLabel: String,
    messages: List<MessageEntity>,
    totalInSection: Int,
    palette: SidePanelGreenPalette
) {
    val extended = GroupChaosThemeTokens.colors

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, extended.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.sectionBg)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subjectLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                )
                CompactPill(
                    label = if (messages.size < totalInSection) {
                        "${messages.size}/$totalInSection"
                    } else {
                        "${messages.size}"
                    },
                    containerColor = palette.pillBg,
                    contentColor = palette.accentText
                )
            }

            HorizontalDivider(color = extended.border)

            messages.forEachIndexed { index, msg ->
                CompactMessageRow(
                    msg = msg,
                    showGroupName = true,
                    senderColor = palette.accentText
                )
                if (index < messages.lastIndex) {
                    HorizontalDivider(color = extended.border)
                }
            }
        }
    }
}

@Composable
private fun CompactMessageRow(
    msg: MessageEntity,
    showGroupName: Boolean,
    senderColor: Color
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = msg.sender,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = senderColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 6.dp)
            )
            Text(
                text = formatShortTime(msg.messageTime),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
        if (showGroupName) {
            Text(
                text = msg.groupName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = msg.text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CompactPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    borderColor: Color = Color.Transparent,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.small,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        border = if (borderColor != Color.Transparent) BorderStroke(1.dp, borderColor) else null
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
