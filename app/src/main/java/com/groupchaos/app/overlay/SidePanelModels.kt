package com.groupchaos.app.overlay

import android.content.Context
import android.provider.Settings
import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardPresentationLogic
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.MessageRepository
import com.groupchaos.app.data.db.GroupEntity
import com.groupchaos.app.data.db.MessageEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class EdgeSide {
    LEFT,
    RIGHT
}

data class SidePanelSizeDp(
    val widthDp: Int,
    val bodyHeightDp: Int
)

enum class SidePanelSizePreset(
    val shortLabel: String,
    val widthFraction: Float,
    val bodyHeightFraction: Float
) {
    SMALL("S", 0.62f, 0.24f),
    MEDIUM("M", 0.76f, 0.34f),
    LARGE("L", 0.92f, 0.48f)
}

data class SidePanelSection(
    val subjectLabel: String,
    val messages: List<MessageEntity>
)

data class SidePanelGroupSummary(
    val groupId: Long,
    val groupName: String,
    val subject: String,
    val messageCount: Int,
    val latestMessageTime: Long
)

data class SidePanelCardSummary(
    val id: Long,
    val type: CardType,
    val title: String,
    val subject: String,
    val groupId: Long,
    val groupName: String,
    val dateLabel: String,
    val timeLabel: String?,
    val venue: String?,
    val status: CardStatus,
    val oldTimeLabel: String?,
    val oldVenue: String?,
    val isCompleted: Boolean,
    val sourceSender: String,
    val sourceTime: Long,
    val sourceExcerpt: String
)

data class SidePanelUiSnapshot(
    val watchedGroupCount: Int = 0,
    val totalGroupCount: Int = 0,
    val cards: List<SidePanelCardSummary> = emptyList(),
    val needsReviewCount: Int = 0,
    val groups: List<SidePanelGroupSummary> = emptyList(),
    val sections: List<SidePanelSection> = emptyList(),
    val messagesByGroup: Map<Long, List<MessageEntity>> = emptyMap()
)

data class SidePanelVisibility(
    val showEdgeTab: Boolean,
    val showExpandedPanel: Boolean
)

data class TuckedBubbleFrame(
    val windowX: Int,
    val windowWidth: Int,
    val childTranslationX: Float
)

data class EffectiveBubblePlacement(
    val windowX: Int,
    val childTranslationX: Float,
    val tuckProgress: Float
)

/**
 * Pure Kotlin grouping and ordering for the floating side panel.
 * Decouples Phase 2 message sections from WindowManager/Service code so Phase 3
 * can swap in schedule/deadline cards cleanly.
 */
object SidePanelContentBuilder {

    const val UNTAGGED_SUBJECT = "Untagged"

    private val MESSAGE_NEWEST_FIRST =
        compareByDescending<MessageEntity> { it.messageTime }
            .thenByDescending { it.id }

    fun groupMessagesBySubject(
        groups: List<GroupEntity>,
        messages: List<MessageEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SidePanelSection> {
        if (groups.isEmpty() || messages.isEmpty()) return emptyList()

        val watchedGroupById = groups.filter { it.isWatched }.associateBy { it.id }
        val qualifying = filterRecentWatchedMessages(watchedGroupById, messages, nowMillis)
        if (qualifying.isEmpty()) return emptyList()

        val groupedMap = LinkedHashMap<String, Pair<String, MutableList<MessageEntity>>>()
        for (msg in qualifying) {
            val group = watchedGroupById[msg.groupId] ?: continue
            val rawSubject = group.subject.trim()
            val displayLabel = if (rawSubject.isEmpty()) UNTAGGED_SUBJECT else rawSubject
            val key = if (rawSubject.isEmpty()) "__untagged__" else rawSubject.lowercase(Locale.US)
            val entry = groupedMap[key]
            if (entry == null) {
                groupedMap[key] = displayLabel to mutableListOf(msg)
            } else {
                entry.second.add(msg)
            }
        }

        return groupedMap.values
            .map { (label, list) ->
                SidePanelSection(
                    subjectLabel = label,
                    messages = list.sortedWith(MESSAGE_NEWEST_FIRST)
                )
            }
            .sortedWith(
                compareByDescending<SidePanelSection> { it.messages.firstOrNull()?.messageTime ?: 0L }
                    .thenBy { it.subjectLabel == UNTAGGED_SUBJECT }
                    .thenBy { it.subjectLabel.lowercase(Locale.US) }
            )
    }

    fun buildSnapshot(
        groups: List<GroupEntity>,
        messages: List<MessageEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        cardsWithHistory: List<ScheduleCardWithHistory> = emptyList(),
        today: LocalDate = CardPresentationLogic.todayLocalDate(nowMillis)
    ): SidePanelUiSnapshot {
        val watchedGroups = groups.filter { it.isWatched }
        val watchedGroupById = watchedGroups.associateBy { it.id }
        val qualifying = filterRecentWatchedMessages(watchedGroupById, messages, nowMillis)

        val messagesByGroup = qualifying
            .groupBy { it.groupId }
            .mapValues { (_, list) -> list.sortedWith(MESSAGE_NEWEST_FIRST) }

        val groupSummaries = watchedGroups
            .map { group ->
                val groupMessages = messagesByGroup[group.id].orEmpty()
                SidePanelGroupSummary(
                    groupId = group.id,
                    groupName = group.groupName,
                    subject = group.subject.trim(),
                    messageCount = groupMessages.size,
                    latestMessageTime = groupMessages.firstOrNull()?.messageTime ?: 0L
                )
            }
            .sortedWith(
                compareByDescending<SidePanelGroupSummary> { it.latestMessageTime }
                    .thenBy { it.groupName.lowercase(Locale.US) }
                    .thenBy { it.groupName }
                    .thenBy { it.groupId }
            )

        val activeCards = cardsWithHistory
            .filter { item ->
                val c = item.card
                c.mergedIntoCardId == null &&
                    c.status != CardStatus.DISMISSED.name &&
                    !c.isCompleted &&
                    watchedGroupById.containsKey(c.groupId)
            }
            .sortedWith(
                compareBy<ScheduleCardWithHistory> { item ->
                    when (item.card.status) {
                        CardStatus.NEEDS_REVIEW.name -> 0
                        CardStatus.UNCONFIRMED.name -> 1
                        CardStatus.CANCELLED.name -> 2
                        else -> 3
                    }
                }.thenBy { it.card.eventDate ?: "9999-99-99" }
                    .thenBy { it.card.eventTime ?: "99:99" }
                    .thenByDescending { it.card.updatedAt }
            )
            .map { item ->
                val c = item.card
                val diffs = CardPresentationLogic.latestFieldDiffs(item, today)
                val timeDiff = diffs.firstOrNull { it.field == CardField.TIME }
                val venueDiff = diffs.firstOrNull { it.field == CardField.VENUE }
                val cardType = CardType.entries.firstOrNull { it.name == c.type } ?: CardType.SCHEDULE
                val cardStatus = CardStatus.entries.firstOrNull { it.name == c.status } ?: CardStatus.CONFIRMED

                SidePanelCardSummary(
                    id = c.id,
                    type = cardType,
                    title = c.title,
                    subject = c.subject.trim(),
                    groupId = c.groupId,
                    groupName = c.groupName,
                    dateLabel = CardPresentationLogic.formatDateLabel(c.eventDate, today),
                    timeLabel = c.eventTime?.let { CardPresentationLogic.formatTimeLabel(it) },
                    venue = c.venue,
                    status = cardStatus,
                    oldTimeLabel = timeDiff?.oldValue,
                    oldVenue = venueDiff?.oldValue,
                    isCompleted = c.isCompleted,
                    sourceSender = c.sourceSender,
                    sourceTime = c.sourceTime,
                    sourceExcerpt = c.sourceExcerpt
                )
            }

        val reviewCount = activeCards.count {
            it.status == CardStatus.NEEDS_REVIEW || it.status == CardStatus.UNCONFIRMED
        }

        return SidePanelUiSnapshot(
            watchedGroupCount = watchedGroups.size,
            totalGroupCount = groups.size,
            cards = activeCards,
            needsReviewCount = reviewCount,
            groups = groupSummaries,
            sections = groupMessagesBySubject(groups, messages, nowMillis),
            messagesByGroup = messagesByGroup
        )
    }

    private fun filterRecentWatchedMessages(
        watchedGroupById: Map<Long, GroupEntity>,
        messages: List<MessageEntity>,
        nowMillis: Long
    ): List<MessageEntity> {
        if (watchedGroupById.isEmpty() || messages.isEmpty()) return emptyList()
        val cutoffMillis = nowMillis - TimeUnit.HOURS.toMillis(MessageRepository.RETENTION_HOURS)
        return messages.filter { msg ->
            !msg.isNoise &&
                msg.messageTime >= cutoffMillis &&
                watchedGroupById.containsKey(msg.groupId)
        }
    }
}

object SidePanelGeometry {
    private const val MIN_PANEL_WIDTH_DP = 210
    private const val MIN_PANEL_BODY_HEIGHT_DP = 120
    private const val DEFAULT_COMPACT_WIDTH_FRACTION = 0.66f
    private const val DEFAULT_COMPACT_BODY_HEIGHT_FRACTION = 0.28f

    fun isTapGesture(dx: Float, dy: Float, scaledTouchSlop: Float): Boolean =
        hypot(dx.toDouble(), dy.toDouble()) < scaledTouchSlop

    fun resolveSnapEdge(tabCenterX: Int, screenWidth: Int): EdgeSide =
        if (tabCenterX < screenWidth / 2) EdgeSide.LEFT else EdgeSide.RIGHT

    fun untuckedBubbleX(
        edgeSide: EdgeSide,
        screenWidth: Int,
        bubbleSizePx: Int,
        edgeMarginPx: Int
    ): Int {
        val maxX = (screenWidth - bubbleSizePx).coerceAtLeast(0)
        return when (edgeSide) {
            EdgeSide.LEFT -> edgeMarginPx.coerceIn(0, maxX)
            EdgeSide.RIGHT -> (screenWidth - bubbleSizePx - edgeMarginPx).coerceIn(0, maxX)
        }
    }

    fun tuckedEffectiveX(
        edgeSide: EdgeSide,
        screenWidth: Int,
        bubbleSizePx: Int,
        peekWidthPx: Int
    ): Int {
        val clampedPeek = peekWidthPx.coerceIn(1, bubbleSizePx.coerceAtLeast(1))
        return when (edgeSide) {
            EdgeSide.LEFT -> -(bubbleSizePx - clampedPeek)
            EdgeSide.RIGHT -> (screenWidth - clampedPeek).coerceAtLeast(0)
        }
    }

    fun resolveTuckedBubbleFrame(
        edgeSide: EdgeSide,
        screenWidth: Int,
        bubbleSizePx: Int,
        peekWidthPx: Int
    ): TuckedBubbleFrame {
        val clampedPeek = peekWidthPx.coerceIn(1, bubbleSizePx.coerceAtLeast(1))
        return when (edgeSide) {
            EdgeSide.LEFT -> TuckedBubbleFrame(
                windowX = 0,
                windowWidth = clampedPeek,
                childTranslationX = -(bubbleSizePx - clampedPeek).toFloat()
            )
            EdgeSide.RIGHT -> TuckedBubbleFrame(
                windowX = (screenWidth - clampedPeek).coerceAtLeast(0),
                windowWidth = clampedPeek,
                childTranslationX = 0f
            )
        }
    }

    fun resolveWidenedChildTranslationX(
        edgeSide: EdgeSide,
        bubbleSizePx: Int,
        peekWidthPx: Int
    ): Float {
        val clampedPeek = peekWidthPx.coerceIn(1, bubbleSizePx.coerceAtLeast(1))
        val tuckOffset = (bubbleSizePx - clampedPeek).toFloat()
        return when (edgeSide) {
            EdgeSide.LEFT -> -tuckOffset
            EdgeSide.RIGHT -> tuckOffset
        }
    }

    fun resolveEffectiveBubblePlacement(
        effectiveX: Int,
        screenWidth: Int,
        bubbleSizePx: Int,
        peekWidthPx: Int
    ): EffectiveBubblePlacement {
        val clampedPeek = peekWidthPx.coerceIn(1, bubbleSizePx.coerceAtLeast(1))
        val maxTuckOffset = (bubbleSizePx - clampedPeek).coerceAtLeast(0)
        val minEffX = -maxTuckOffset
        val maxEffX = (screenWidth - clampedPeek).coerceAtLeast(0)
        val maxOnScreenWindowX = (screenWidth - bubbleSizePx).coerceAtLeast(0)
        val clampedEffX = effectiveX.coerceIn(minEffX, maxEffX)
        val denom = maxTuckOffset.coerceAtLeast(1).toFloat()

        return when {
            clampedEffX < 0 -> EffectiveBubblePlacement(
                windowX = 0,
                childTranslationX = clampedEffX.toFloat(),
                tuckProgress = (-clampedEffX / denom).coerceIn(0f, 1f)
            )
            clampedEffX > maxOnScreenWindowX -> {
                val offset = clampedEffX - maxOnScreenWindowX
                EffectiveBubblePlacement(
                    windowX = maxOnScreenWindowX,
                    childTranslationX = offset.toFloat(),
                    tuckProgress = (offset / denom).coerceIn(0f, 1f)
                )
            }
            else -> EffectiveBubblePlacement(
                windowX = clampedEffX,
                childTranslationX = 0f,
                tuckProgress = 0f
            )
        }
    }

    fun shouldStayTuckedOnRelease(
        wasTucked: Boolean,
        effectiveX: Int,
        screenWidth: Int,
        bubbleSizePx: Int,
        peekWidthPx: Int
    ): Boolean {
        val clampedPeek = peekWidthPx.coerceIn(1, bubbleSizePx.coerceAtLeast(1))
        val tuckOffset = (bubbleSizePx - clampedPeek).coerceAtLeast(0)
        if (tuckOffset <= 0) return false

        val untuckPullThreshold = (tuckOffset / 3).coerceAtLeast(1)
        val leftTuckedEffX = -tuckOffset
        val rightTuckedEffX = (screenWidth - clampedPeek).coerceAtLeast(0)
        val maxOnScreenWindowX = (screenWidth - bubbleSizePx).coerceAtLeast(0)

        return if (wasTucked) {
            effectiveX <= leftTuckedEffX + untuckPullThreshold ||
                effectiveX >= rightTuckedEffX - untuckPullThreshold
        } else {
            effectiveX <= -untuckPullThreshold ||
                effectiveX >= maxOnScreenWindowX + untuckPullThreshold
        }
    }

    fun clampY(
        rawY: Int,
        tabHeight: Int,
        screenHeight: Int,
        minTopMargin: Int,
        minBottomMargin: Int
    ): Int {
        val maxY = (screenHeight - tabHeight - minBottomMargin).coerceAtLeast(minTopMargin)
        return rawY.coerceIn(minTopMargin, maxY)
    }

    fun clampPanelSize(
        widthDp: Int,
        bodyHeightDp: Int,
        screenWidthDp: Int,
        screenHeightDp: Int
    ): SidePanelSizeDp {
        val maxWidthDp = (screenWidthDp - 16).coerceAtLeast(240)
        val maxBodyHeightDp = (screenHeightDp * 0.62f).toInt().coerceAtLeast(200)
        return SidePanelSizeDp(
            widthDp = widthDp.coerceIn(MIN_PANEL_WIDTH_DP, maxWidthDp),
            bodyHeightDp = bodyHeightDp.coerceIn(MIN_PANEL_BODY_HEIGHT_DP, maxBodyHeightDp)
        )
    }

    fun presetSize(
        preset: SidePanelSizePreset,
        screenWidthDp: Int,
        screenHeightDp: Int
    ): SidePanelSizeDp = clampedFractionSize(
        widthFraction = preset.widthFraction,
        bodyHeightFraction = preset.bodyHeightFraction,
        screenWidthDp = screenWidthDp,
        screenHeightDp = screenHeightDp
    )

    fun defaultCompactSize(
        screenWidthDp: Int,
        screenHeightDp: Int
    ): SidePanelSizeDp = clampedFractionSize(
        widthFraction = DEFAULT_COMPACT_WIDTH_FRACTION,
        bodyHeightFraction = DEFAULT_COMPACT_BODY_HEIGHT_FRACTION,
        screenWidthDp = screenWidthDp,
        screenHeightDp = screenHeightDp
    )

    fun nextPresetForSize(
        current: SidePanelSizeDp,
        screenWidthDp: Int,
        screenHeightDp: Int
    ): SidePanelSizePreset {
        val smallWidth = presetSize(SidePanelSizePreset.SMALL, screenWidthDp, screenHeightDp).widthDp
        val mediumWidth = presetSize(SidePanelSizePreset.MEDIUM, screenWidthDp, screenHeightDp).widthDp
        val largeWidth = presetSize(SidePanelSizePreset.LARGE, screenWidthDp, screenHeightDp).widthDp

        val smallToMediumCutoff = (smallWidth + mediumWidth) / 2
        val mediumToLargeCutoff = (mediumWidth + largeWidth) / 2

        return when {
            current.widthDp < smallToMediumCutoff -> SidePanelSizePreset.MEDIUM
            current.widthDp < mediumToLargeCutoff -> SidePanelSizePreset.LARGE
            else -> SidePanelSizePreset.SMALL
        }
    }

    private fun clampedFractionSize(
        widthFraction: Float,
        bodyHeightFraction: Float,
        screenWidthDp: Int,
        screenHeightDp: Int
    ): SidePanelSizeDp = clampPanelSize(
        widthDp = (screenWidthDp * widthFraction).roundToInt(),
        bodyHeightDp = (screenHeightDp * bodyHeightFraction).roundToInt(),
        screenWidthDp = screenWidthDp,
        screenHeightDp = screenHeightDp
    )
}

object SidePanelLockPolicy {
    fun resolveVisibility(
        isServiceRunning: Boolean,
        isUserHidden: Boolean,
        isExpanded: Boolean,
        isKeyguardLocked: Boolean,
        isScreenInteractive: Boolean
    ): SidePanelVisibility {
        if (!isServiceRunning || isKeyguardLocked || !isScreenInteractive || isUserHidden) {
            return SidePanelVisibility(showEdgeTab = false, showExpandedPanel = false)
        }
        return SidePanelVisibility(
            showEdgeTab = !isExpanded,
            showExpandedPanel = isExpanded
        )
    }
}

object SidePanelStateHolder {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _isTabHidden = MutableStateFlow(false)
    val isTabHidden: StateFlow<Boolean> = _isTabHidden.asStateFlow()

    fun setRunning(running: Boolean) {
        _isRunning.value = running
        if (!running) {
            _isTabHidden.value = false
        }
    }

    fun setTabHidden(hidden: Boolean) {
        _isTabHidden.value = hidden
    }
}

object SidePanelPreferences {
    private const val PREFS_NAME = "group_chaos_side_panel_prefs"
    private const val KEY_EDGE_SIDE = "edge_side"
    private const val KEY_Y_PX = "y_px"
    private const val KEY_PANEL_WIDTH_DP = "panel_width_dp"
    private const val KEY_PANEL_BODY_HEIGHT_DP = "panel_body_height_dp"

    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun getEdgeSide(context: Context): EdgeSide {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_EDGE_SIDE, EdgeSide.RIGHT.name)
        return EdgeSide.entries.firstOrNull { it.name == raw } ?: EdgeSide.RIGHT
    }

    fun getYOffsetPx(context: Context, defaultY: Int): Int =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_Y_PX, defaultY)

    fun savePosition(context: Context, edgeSide: EdgeSide, yOffsetPx: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_EDGE_SIDE, edgeSide.name)
            .putInt(KEY_Y_PX, yOffsetPx)
            .apply()
    }

    fun getPanelSizeDp(
        context: Context,
        screenWidthDp: Int,
        screenHeightDp: Int
    ): SidePanelSizeDp {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val fallback = SidePanelGeometry.defaultCompactSize(screenWidthDp, screenHeightDp)
        if (!prefs.contains(KEY_PANEL_WIDTH_DP) || !prefs.contains(KEY_PANEL_BODY_HEIGHT_DP)) {
            return fallback
        }
        val savedWidth = prefs.getInt(KEY_PANEL_WIDTH_DP, fallback.widthDp)
        val savedHeight = prefs.getInt(KEY_PANEL_BODY_HEIGHT_DP, fallback.bodyHeightDp)
        return SidePanelGeometry.clampPanelSize(
            widthDp = savedWidth,
            bodyHeightDp = savedHeight,
            screenWidthDp = screenWidthDp,
            screenHeightDp = screenHeightDp
        )
    }

    fun savePanelSizeDp(context: Context, size: SidePanelSizeDp) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_PANEL_WIDTH_DP, size.widthDp)
            .putInt(KEY_PANEL_BODY_HEIGHT_DP, size.bodyHeightDp)
            .apply()
    }
}
