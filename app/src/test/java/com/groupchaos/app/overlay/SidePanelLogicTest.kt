package com.groupchaos.app.overlay

import com.groupchaos.app.cards.CardConfidence
import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.GroupEntity
import com.groupchaos.app.data.db.MessageEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class SidePanelLogicTest {

    @Test
    fun groupsOnlyRecentNonNoiseMessagesFromWatchedGroupsBySubjectAndUntaggedNewestFirst() {
        val now = 1_700_000_000_000L
        val old = now - TimeUnit.HOURS.toMillis(73)

        val watchedDbms = GroupEntity(1L, "com.whatsapp", "CS301 DBMS", "DBMS", true, now, now, null, now)
        val watchedUntagged = GroupEntity(2L, "com.whatsapp", "Batch Notice", "", true, now, now, null, now)
        val unwatchedGroup = GroupEntity(3L, "com.whatsapp", "Hostel Memes", "Fun", false, now, now, null, now)

        val messages = listOf(
            // Should be ignored (noise)
            msg(1L, 1L, "CS301 DBMS", "Rohan", "okkk", now - 1_000L, isNoise = true),
            // Should be ignored (unwatched group)
            msg(2L, 3L, "Hostel Memes", "Kabir", "Dinner shifted to 8pm", now - 2_000L, isNoise = false),
            // Should be ignored (> 72h)
            msg(3L, 1L, "CS301 DBMS", "Prof", "Old syllabus update", old, isNoise = false),
            // Valid Untagged newer
            msg(4L, 2L, "Batch Notice", "CR", "ID card desk open at 2pm", now - 10_000L, isNoise = false),
            // Valid DBMS older than Untagged
            msg(5L, 1L, "CS301 DBMS", "Prof", "Quiz moved to LT-2", now - 30_000L, isNoise = false),
            // Valid DBMS newer than Untagged
            msg(6L, 1L, "CS301 DBMS", "Prof", "Lab cancelled today", now - 5_000L, isNoise = false)
        )

        val sections = SidePanelContentBuilder.groupMessagesBySubject(
            groups = listOf(watchedDbms, watchedUntagged, unwatchedGroup),
            messages = messages,
            nowMillis = now
        )

        assertEquals(2, sections.size)
        // DBMS has newest message overall (now - 5s), comes first
        assertEquals("DBMS", sections[0].subjectLabel)
        assertEquals(listOf(6L, 5L), sections[0].messages.map { it.id })

        // Blank subject goes into "Untagged"
        assertEquals("Untagged", sections[1].subjectLabel)
        assertEquals(listOf(4L), sections[1].messages.map { it.id })
    }

    @Test
    fun tapVsDragEdgeSnapAndYClampingRespectTouchSlop() {
        val touchSlop = 24f

        assertTrue(SidePanelGeometry.isTapGesture(dx = 8f, dy = -12f, scaledTouchSlop = touchSlop))
        assertFalse(SidePanelGeometry.isTapGesture(dx = 30f, dy = 4f, scaledTouchSlop = touchSlop))

        assertEquals(EdgeSide.LEFT, SidePanelGeometry.resolveSnapEdge(tabCenterX = 120, screenWidth = 1080))
        assertEquals(EdgeSide.RIGHT, SidePanelGeometry.resolveSnapEdge(tabCenterX = 900, screenWidth = 1080))

        assertEquals(48, SidePanelGeometry.clampY(rawY = -20, tabHeight = 140, screenHeight = 2400, minTopMargin = 48, minBottomMargin = 48))
        assertEquals(2212, SidePanelGeometry.clampY(rawY = 2350, tabHeight = 140, screenHeight = 2400, minTopMargin = 48, minBottomMargin = 48))
    }

    @Test
    fun lockScreenStateAlwaysHidesPanelAndContentWhileLocked() {
        val hiddenLocked = SidePanelLockPolicy.resolveVisibility(
            isServiceRunning = true,
            isUserHidden = false,
            isExpanded = true,
            isKeyguardLocked = true,
            isScreenInteractive = true
        )
        assertFalse(hiddenLocked.showEdgeTab)
        assertFalse(hiddenLocked.showExpandedPanel)

        val screenOff = SidePanelLockPolicy.resolveVisibility(
            isServiceRunning = true,
            isUserHidden = false,
            isExpanded = true,
            isKeyguardLocked = false,
            isScreenInteractive = false
        )
        assertFalse(screenOff.showEdgeTab)
        assertFalse(screenOff.showExpandedPanel)

        val unlockedVisible = SidePanelLockPolicy.resolveVisibility(
            isServiceRunning = true,
            isUserHidden = false,
            isExpanded = false,
            isKeyguardLocked = false,
            isScreenInteractive = true
        )
        assertTrue(unlockedVisible.showEdgeTab)
        assertFalse(unlockedVisible.showExpandedPanel)

        val userHidTab = SidePanelLockPolicy.resolveVisibility(
            isServiceRunning = true,
            isUserHidden = true,
            isExpanded = false,
            isKeyguardLocked = false,
            isScreenInteractive = true
        )
        assertFalse(userHidTab.showEdgeTab)
        assertFalse(userHidTab.showExpandedPanel)
    }

    @Test
    fun buildSnapshotIncludesAllWatchedGroupsEvenWithZeroRecentMessagesAndExcludesNoiseOldAndUnwatched() {
        val now = 1_700_000_000_000L
        val olderThan72h = now - TimeUnit.HOURS.toMillis(73)
        val exactCutoff = now - TimeUnit.HOURS.toMillis(72)

        val watchedDbms = GroupEntity(1L, "com.whatsapp", "CS301 DBMS", " DBMS ", true, now, now, null, now)
        val watchedNotice = GroupEntity(2L, "com.whatsapp", "Batch Notice", "", true, now, now, null, now)
        val watchedEmpty = GroupEntity(3L, "com.whatsapp", "Alpha Lab", "Lab", true, now, now, null, now)
        val watchedOnlyNoise = GroupEntity(4L, "com.whatsapp", "Zeta Seminar", "Seminar", true, now, now, null, now)
        val unwatchedGroup = GroupEntity(5L, "com.whatsapp", "Hostel Memes", "Fun", false, now, now, null, now)

        val messages = listOf(
            // Noise in watched group -> excluded everywhere
            msg(1L, 1L, "CS301 DBMS", "Rohan", "okkk", now - 1_000L, isNoise = true),
            // Only noise in watchedOnlyNoise -> group remains in snapshot.groups with 0 count
            msg(2L, 4L, "Zeta Seminar", "Kabir", "thanks", now - 1_500L, isNoise = true),
            // Unwatched group message -> excluded everywhere
            msg(3L, 5L, "Hostel Memes", "Kabir", "Dinner shifted to 8pm", now - 2_000L, isNoise = false),
            // Expired (> 72h) message -> excluded everywhere
            msg(4L, 1L, "CS301 DBMS", "Prof", "Old syllabus", olderThan72h, isNoise = false),
            // Valid Batch Notice message (at exact 72h cutoff -> included)
            msg(5L, 2L, "Batch Notice", "CR", "ID card desk", exactCutoff, isNoise = false),
            // Valid DBMS older message
            msg(6L, 1L, "CS301 DBMS", "Prof", "Quiz at LT-2", now - 30_000L, isNoise = false),
            // Valid DBMS newer message
            msg(7L, 1L, "CS301 DBMS", "Prof", "Lab cancelled today", now - 5_000L, isNoise = false),
            // Tie timestamp with id=7L -> higher id (8L) should appear first
            msg(8L, 1L, "CS301 DBMS", "TA", "Room changed to 104", now - 5_000L, isNoise = false)
        )

        val snapshot = SidePanelContentBuilder.buildSnapshot(
            groups = listOf(watchedDbms, watchedNotice, watchedEmpty, watchedOnlyNoise, unwatchedGroup),
            messages = messages,
            nowMillis = now
        )

        assertEquals(4, snapshot.watchedGroupCount)
        assertEquals(5, snapshot.totalGroupCount)

        // All 4 watched groups included, sorted by latestMessageTime desc then groupName asc
        assertEquals(listOf(1L, 2L, 3L, 4L), snapshot.groups.map { it.groupId })

        val dbmsSummary = snapshot.groups[0]
        assertEquals("CS301 DBMS", dbmsSummary.groupName)
        assertEquals("DBMS", dbmsSummary.subject)
        assertEquals(3, dbmsSummary.messageCount)
        assertEquals(now - 5_000L, dbmsSummary.latestMessageTime)

        val noticeSummary = snapshot.groups[1]
        assertEquals("Batch Notice", noticeSummary.groupName)
        assertEquals("", noticeSummary.subject)
        assertEquals(1, noticeSummary.messageCount)
        assertEquals(exactCutoff, noticeSummary.latestMessageTime)

        val alphaSummary = snapshot.groups[2]
        assertEquals("Alpha Lab", alphaSummary.groupName)
        assertEquals("Lab", alphaSummary.subject)
        assertEquals(0, alphaSummary.messageCount)
        assertEquals(0L, alphaSummary.latestMessageTime)

        val zetaSummary = snapshot.groups[3]
        assertEquals("Zeta Seminar", zetaSummary.groupName)
        assertEquals(0, zetaSummary.messageCount)
        assertEquals(0L, zetaSummary.latestMessageTime)

        // Per-group messages: newest-first (with id desc tiebreak), noise/unwatched/>72h excluded
        assertEquals(setOf(1L, 2L), snapshot.messagesByGroup.keys)
        assertEquals(listOf(8L, 7L, 6L), snapshot.messagesByGroup[1L]?.map { it.id })
        assertEquals(listOf(5L), snapshot.messagesByGroup[2L]?.map { it.id })
        assertTrue(snapshot.messagesByGroup[3L].isNullOrEmpty())
        assertTrue(snapshot.messagesByGroup[4L].isNullOrEmpty())
        assertFalse(snapshot.messagesByGroup.containsKey(5L))

        // Sections reuse groupMessagesBySubject
        assertEquals(
            SidePanelContentBuilder.groupMessagesBySubject(
                groups = listOf(watchedDbms, watchedNotice, watchedEmpty, watchedOnlyNoise, unwatchedGroup),
                messages = messages,
                nowMillis = now
            ),
            snapshot.sections
        )
    }

    @Test
    fun buildSnapshotHandlesEmptyAndAllUnwatchedInputs() {
        val now = 1_700_000_000_000L

        val emptySnapshot = SidePanelContentBuilder.buildSnapshot(emptyList(), emptyList(), now)
        assertEquals(0, emptySnapshot.watchedGroupCount)
        assertEquals(0, emptySnapshot.totalGroupCount)
        assertTrue(emptySnapshot.groups.isEmpty())
        assertTrue(emptySnapshot.sections.isEmpty())
        assertTrue(emptySnapshot.messagesByGroup.isEmpty())

        val unwatched = GroupEntity(10L, "com.whatsapp", "Random", "", false, now, now, null, now)
        val unwatchedSnapshot = SidePanelContentBuilder.buildSnapshot(
            groups = listOf(unwatched),
            messages = listOf(msg(1L, 10L, "Random", "User", "Deadline tomorrow", now - 1_000L, isNoise = false)),
            nowMillis = now
        )
        assertEquals(0, unwatchedSnapshot.watchedGroupCount)
        assertEquals(1, unwatchedSnapshot.totalGroupCount)
        assertTrue(unwatchedSnapshot.groups.isEmpty())
        assertTrue(unwatchedSnapshot.sections.isEmpty())
        assertTrue(unwatchedSnapshot.messagesByGroup.isEmpty())
    }

    @Test
    fun clampPanelSizeRespectsMinMaxAndTinyScreenFloors() {
        assertEquals(
            SidePanelSizeDp(widthDp = 210, bodyHeightDp = 120),
            SidePanelGeometry.clampPanelSize(
                widthDp = 100,
                bodyHeightDp = 40,
                screenWidthDp = 360,
                screenHeightDp = 800
            )
        )
        assertEquals(
            SidePanelSizeDp(widthDp = 344, bodyHeightDp = 496),
            SidePanelGeometry.clampPanelSize(
                widthDp = 500,
                bodyHeightDp = 700,
                screenWidthDp = 360,
                screenHeightDp = 800
            )
        )
        assertEquals(
            SidePanelSizeDp(widthDp = 260, bodyHeightDp = 220),
            SidePanelGeometry.clampPanelSize(
                widthDp = 260,
                bodyHeightDp = 220,
                screenWidthDp = 360,
                screenHeightDp = 800
            )
        )
        // Tiny screen still preserves 240 / 200 max floors
        assertEquals(
            SidePanelSizeDp(widthDp = 240, bodyHeightDp = 200),
            SidePanelGeometry.clampPanelSize(
                widthDp = 300,
                bodyHeightDp = 300,
                screenWidthDp = 200,
                screenHeightDp = 250
            )
        )
    }

    @Test
    fun presetSizeAndDefaultCompactSizeScaleAndClampCleanly() {
        assertEquals(
            SidePanelSizeDp(widthDp = 264, bodyHeightDp = 224),
            SidePanelGeometry.defaultCompactSize(screenWidthDp = 400, screenHeightDp = 800)
        )
        assertEquals(
            SidePanelSizeDp(widthDp = 248, bodyHeightDp = 192),
            SidePanelGeometry.presetSize(SidePanelSizePreset.SMALL, screenWidthDp = 400, screenHeightDp = 800)
        )
        assertEquals(
            SidePanelSizeDp(widthDp = 304, bodyHeightDp = 272),
            SidePanelGeometry.presetSize(SidePanelSizePreset.MEDIUM, screenWidthDp = 400, screenHeightDp = 800)
        )
        assertEquals(
            SidePanelSizeDp(widthDp = 368, bodyHeightDp = 384),
            SidePanelGeometry.presetSize(SidePanelSizePreset.LARGE, screenWidthDp = 400, screenHeightDp = 800)
        )
        // Small screen clamps SMALL up to minimums
        assertEquals(
            SidePanelSizeDp(widthDp = 210, bodyHeightDp = 120),
            SidePanelGeometry.presetSize(SidePanelSizePreset.SMALL, screenWidthDp = 300, screenHeightDp = 400)
        )
    }

    @Test
    fun nextPresetForSizeCyclesCleanlyAcrossPresetsAndDraggedSizes() {
        val w = 400
        val h = 800
        val compact = SidePanelGeometry.defaultCompactSize(w, h) // 264
        val small = SidePanelGeometry.presetSize(SidePanelSizePreset.SMALL, w, h) // 248
        val medium = SidePanelGeometry.presetSize(SidePanelSizePreset.MEDIUM, w, h) // 304
        val large = SidePanelGeometry.presetSize(SidePanelSizePreset.LARGE, w, h) // 368

        assertEquals(SidePanelSizePreset.MEDIUM, SidePanelGeometry.nextPresetForSize(compact, w, h))
        assertEquals(SidePanelSizePreset.MEDIUM, SidePanelGeometry.nextPresetForSize(small, w, h))
        assertEquals(SidePanelSizePreset.LARGE, SidePanelGeometry.nextPresetForSize(medium, w, h))
        assertEquals(SidePanelSizePreset.SMALL, SidePanelGeometry.nextPresetForSize(large, w, h))

        // Custom dragged sizes near each tier
        assertEquals(
            SidePanelSizePreset.MEDIUM,
            SidePanelGeometry.nextPresetForSize(SidePanelSizeDp(255, 200), w, h)
        )
        assertEquals(
            SidePanelSizePreset.LARGE,
            SidePanelGeometry.nextPresetForSize(SidePanelSizeDp(290, 260), w, h)
        )
        assertEquals(
            SidePanelSizePreset.SMALL,
            SidePanelGeometry.nextPresetForSize(SidePanelSizeDp(350, 360), w, h)
        )

        // Narrow screen where SMALL and MEDIUM clamp to minWidth (210) still cycles without stalling
        val tinySmall = SidePanelGeometry.presetSize(SidePanelSizePreset.SMALL, 240, 320)
        val tinyLarge = SidePanelGeometry.presetSize(SidePanelSizePreset.LARGE, 240, 320)
        assertEquals(SidePanelSizePreset.LARGE, SidePanelGeometry.nextPresetForSize(tinySmall, 240, 320))
        assertEquals(SidePanelSizePreset.SMALL, SidePanelGeometry.nextPresetForSize(tinyLarge, 240, 320))
    }

    @Test
    fun autoTuckGeometryCalculatesTuckedFramesSlideInPlacementAndReleaseState() {
        val screenW = 1080
        val bubble = 150
        val peek = 60
        val margin = 18

        // Untucked resting X on both edges
        assertEquals(18, SidePanelGeometry.untuckedBubbleX(EdgeSide.LEFT, screenW, bubble, margin))
        assertEquals(912, SidePanelGeometry.untuckedBubbleX(EdgeSide.RIGHT, screenW, bubble, margin))

        // Tucked window frames clip to peekWidth while aligning circle seamlessly
        val leftTuck = SidePanelGeometry.resolveTuckedBubbleFrame(EdgeSide.LEFT, screenW, bubble, peek)
        assertEquals(0, leftTuck.windowX)
        assertEquals(60, leftTuck.windowWidth)
        assertEquals(-90f, leftTuck.childTranslationX, 0.01f)

        val rightTuck = SidePanelGeometry.resolveTuckedBubbleFrame(EdgeSide.RIGHT, screenW, bubble, peek)
        assertEquals(1020, rightTuck.windowX)
        assertEquals(60, rightTuck.windowWidth)
        assertEquals(0f, rightTuck.childTranslationX, 0.01f)

        // Widening window on ACTION_DOWN preserves exact visual screen pixels
        assertEquals(-90f, SidePanelGeometry.resolveWidenedChildTranslationX(EdgeSide.LEFT, bubble, peek), 0.01f)
        assertEquals(90f, SidePanelGeometry.resolveWidenedChildTranslationX(EdgeSide.RIGHT, bubble, peek), 0.01f)

        // Effective placement maps partially tucked, on-screen, and right-tucked coordinates
        val tuckedLeftPlace = SidePanelGeometry.resolveEffectiveBubblePlacement(-90, screenW, bubble, peek)
        assertEquals(0, tuckedLeftPlace.windowX)
        assertEquals(-90f, tuckedLeftPlace.childTranslationX, 0.01f)
        assertEquals(1f, tuckedLeftPlace.tuckProgress, 0.01f)

        val midScreenPlace = SidePanelGeometry.resolveEffectiveBubblePlacement(400, screenW, bubble, peek)
        assertEquals(400, midScreenPlace.windowX)
        assertEquals(0f, midScreenPlace.childTranslationX, 0.01f)
        assertEquals(0f, midScreenPlace.tuckProgress, 0.01f)

        val tuckedRightPlace = SidePanelGeometry.resolveEffectiveBubblePlacement(975, screenW, bubble, peek)
        assertEquals(930, tuckedRightPlace.windowX)
        assertEquals(45f, tuckedRightPlace.childTranslationX, 0.01f)
        assertEquals(0.5f, tuckedRightPlace.tuckProgress, 0.01f)

        // Release behavior:
        // - Sliding in >= 1/3 tuckOffset (30px) from tucked LEFT (-90 -> -50) untucks cleanly
        assertFalse(SidePanelGeometry.shouldStayTuckedOnRelease(wasTucked = true, effectiveX = -50, screenW, bubble, peek))
        // - Barely nudging from tucked LEFT (-90 -> -80) keeps it tucked
        assertTrue(SidePanelGeometry.shouldStayTuckedOnRelease(wasTucked = true, effectiveX = -80, screenW, bubble, peek))
        // - Sliding in >= 30px from tucked RIGHT (1020 -> 980) untucks cleanly
        assertFalse(SidePanelGeometry.shouldStayTuckedOnRelease(wasTucked = true, effectiveX = 980, screenW, bubble, peek))
        // - Pushing untucked bubble deep into edge tucks immediately; normal release near edge stays untucked
        assertTrue(SidePanelGeometry.shouldStayTuckedOnRelease(wasTucked = false, effectiveX = -35, screenW, bubble, peek))
        assertTrue(SidePanelGeometry.shouldStayTuckedOnRelease(wasTucked = false, effectiveX = 965, screenW, bubble, peek))
        assertFalse(SidePanelGeometry.shouldStayTuckedOnRelease(wasTucked = false, effectiveX = 18, screenW, bubble, peek))
    }

    @Test
    fun buildSnapshotIncludesActiveWatchedCardsWithDiffsAndCountsReviewItems() {
        val now = 1_700_000_000_000L
        val today = LocalDate.of(2026, 3, 10)
        val watchedDbms = GroupEntity(1L, "com.whatsapp", "DBMS Lab", "DBMS", true, now, now, null, now)
        val unwatched = GroupEntity(2L, "com.whatsapp", "Hostel", "Fun", false, now, now, null, now)

        val shiftedCard = ScheduleCardEntity(
            id = 10L,
            type = CardType.SCHEDULE.name,
            title = "DBMS lab",
            eventDate = "2026-03-10",
            eventTime = "11:15",
            venue = "CS-304",
            status = CardStatus.CONFIRMED.name,
            subject = "DBMS",
            groupId = 1L,
            groupName = "DBMS Lab",
            confidence = CardConfidence.HIGH.name,
            sourceSender = "Prof Nair",
            sourceTime = now,
            sourceExcerpt = "Shifted to 11:15 AM CS-304",
            createdAt = now - 10_000L,
            updatedAt = now
        )
        val reviewCard = shiftedCard.copy(
            id = 11L,
            title = "Extra class venue?",
            status = CardStatus.NEEDS_REVIEW.name,
            eventTime = null,
            venue = "Audi-1"
        )
        val dismissedCard = shiftedCard.copy(id = 12L, status = CardStatus.DISMISSED.name)
        val completedDeadline = shiftedCard.copy(id = 13L, type = CardType.DEADLINE.name, isCompleted = true)
        val unwatchedCard = shiftedCard.copy(id = 14L, groupId = 2L, groupName = "Hostel")

        val cards = listOf(
            ScheduleCardWithHistory(
                card = shiftedCard,
                history = listOf(
                    CardHistoryEntity(
                        id = 1L,
                        cardId = 10L,
                        fieldChanged = CardField.TIME.name,
                        oldValue = "10:00",
                        newValue = "11:15",
                        sourceSender = "Prof Nair",
                        sourceTime = now,
                        sourceExcerpt = "Shifted to 11:15 AM",
                        createdAt = now
                    )
                )
            ),
            ScheduleCardWithHistory(card = reviewCard, history = emptyList()),
            ScheduleCardWithHistory(card = dismissedCard, history = emptyList()),
            ScheduleCardWithHistory(card = completedDeadline, history = emptyList()),
            ScheduleCardWithHistory(card = unwatchedCard, history = emptyList())
        )

        val snapshot = SidePanelContentBuilder.buildSnapshot(
            groups = listOf(watchedDbms, unwatched),
            messages = emptyList(),
            cardsWithHistory = cards,
            nowMillis = now,
            today = today
        )

        assertEquals(2, snapshot.cards.size)
        assertEquals(1, snapshot.needsReviewCount)
        // NEEDS_REVIEW orders first, followed by shifted schedule card carrying oldTimeLabel
        assertEquals(11L, snapshot.cards[0].id)
        assertEquals(10L, snapshot.cards[1].id)
        assertEquals("10:00 AM", snapshot.cards[1].oldTimeLabel)
    }

    private fun msg(
        id: Long,
        groupId: Long,
        groupName: String,
        sender: String,
        text: String,
        messageTime: Long,
        isNoise: Boolean
    ) = MessageEntity(
        id = id,
        groupId = groupId,
        packageName = "com.whatsapp",
        groupName = groupName,
        sender = sender,
        text = text,
        messageTime = messageTime,
        capturedAt = messageTime,
        dedupeHash = "h_$id",
        isNoise = isNoise
    )
}
