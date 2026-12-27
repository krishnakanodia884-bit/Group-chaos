package com.groupchaos.app.ui

import android.content.Intent
import android.provider.CalendarContract
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.groupchaos.app.R
import com.groupchaos.app.calendar.CalendarIntentLauncher
import com.groupchaos.app.cards.CardConfidence
import com.groupchaos.app.cards.CardField
import com.groupchaos.app.cards.CardPresentationLogic
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.CaptureHealthEntity
import com.groupchaos.app.data.db.CardHistoryEntity
import com.groupchaos.app.data.db.GroupEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.data.db.TrustedSenderEntity
import com.groupchaos.app.health.ListenerStatus
import com.groupchaos.app.learning.LocalLearnedSuggestions
import com.groupchaos.app.learning.TrustedSenderCandidate
import com.groupchaos.app.photos.PhotoAccessLevel
import com.groupchaos.app.ui.theme.GroupChaosTheme
import com.groupchaos.app.ui.theme.ThemeMode
import com.groupchaos.app.widget.GroupChaosWidgetProvider
import com.groupchaos.app.widget.WidgetSnapshotBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device Jetpack Compose UI verification tests running against synthetic in-memory state
 * so existing user data on the connected phone is never modified.
 */
@RunWith(AndroidJUnit4::class)
class GroupChaosDeviceUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun firstRunPrivacyDialogRendersAndDismissesOnDevice() {
        var dismissed = false
        composeTestRule.setContent {
            GroupChaosTheme {
                FirstRunPrivacyDialog(
                    isFirstRun = true,
                    isNotificationAccessGranted = false,
                    onOpenNotificationSettings = {},
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Welcome to Group Chaos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Get started").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun todayScreenCalendarEligibilityAndShiftDiffWorkOnDevice() {
        val today = CardPresentationLogic.todayLocalDate()
        val now = 1_770_000_000_000L
        var addedCardId: Long? = null

        val unclearCard = ScheduleCardWithHistory(
            card = ScheduleCardEntity(
                id = 101L,
                type = CardType.SCHEDULE.name,
                title = "Networks Tutorial",
                eventDate = today.toString(),
                eventTime = null,
                venue = "CR 4",
                status = CardStatus.UNCONFIRMED.name,
                subject = "CN",
                groupId = 1L,
                groupName = "CN Group",
                confidence = CardConfidence.MEDIUM.name,
                sourceSender = "CR",
                sourceTime = now,
                sourceExcerpt = "Networks tutorial 2 baje CR 4",
                createdAt = now,
                updatedAt = now
            ),
            history = listOf(
                CardHistoryEntity(
                    id = 1L,
                    cardId = 101L,
                    fieldChanged = CardField.VENUE.name,
                    oldValue = "CR 1",
                    newValue = "CR 4",
                    sourceSender = "CR",
                    sourceTime = now,
                    sourceExcerpt = "Networks tutorial 2 baje CR 4",
                    createdAt = now
                )
            )
        )

        val readyCard = ScheduleCardWithHistory(
            card = ScheduleCardEntity(
                id = 102L,
                type = CardType.SCHEDULE.name,
                title = "DBMS Seminar",
                eventDate = today.toString(),
                eventTime = "14:00",
                venue = "LH 1",
                status = CardStatus.CONFIRMED.name,
                subject = "DBMS",
                groupId = 1L,
                groupName = "CN Group",
                confidence = CardConfidence.HIGH.name,
                userConfirmed = true,
                sourceSender = "Prof",
                sourceTime = now,
                sourceExcerpt = "DBMS Seminar today 2:00 PM LH 1",
                createdAt = now,
                updatedAt = now
            ),
            history = emptyList()
        )

        composeTestRule.setContent {
            GroupChaosTheme {
                TodayScreen(
                    cardsWithHistory = listOf(unclearCard, readyCard),
                    groupsWithMessages = emptyList(),
                    lastUndoSnapshot = null,
                    onNavigateToGroups = {},
                    onImportChatFile = {},
                    onConfirmCard = {},
                    onEditCard = { _, _, _, _, _, _, _ -> },
                    onMergeCards = { _, _ -> },
                    onDismissCard = {},
                    onAddToCalendar = { addedCardId = it.id },
                    onAcknowledgeCalendarWarning = {},
                    onUndoLastAction = {},
                    onDismissUndo = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Networks Tutorial").assertIsDisplayed()
        composeTestRule.onNodeWithText("CR 1").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("CR 4").assertCountEquals(2)
        composeTestRule.onNodeWithContentDescription(
            "Add to calendar, disabled: Confirm date & time first"
        ).assertIsNotEnabled()

        composeTestRule.onNode(hasScrollToIndexAction()).performScrollToIndex(3)
        composeTestRule.onNodeWithText("DBMS Seminar").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Add to calendar")
            .assertIsEnabled()
            .performClick()
        assertEquals(102L, addedCardId)
    }

    @Test
    fun deadlinesScreenTogglesDoneOnDevice() {
        val today = CardPresentationLogic.todayLocalDate()
        val now = 1_770_000_000_000L
        var completedToggle: Pair<Long, Boolean>? = null

        val deadline = ScheduleCardWithHistory(
            card = ScheduleCardEntity(
                id = 201L,
                type = CardType.DEADLINE.name,
                title = "Lab File Upload",
                eventDate = today.toString(),
                eventTime = "17:00",
                venue = null,
                status = CardStatus.CONFIRMED.name,
                subject = "CSE",
                groupId = 9L,
                groupName = "Test Study Group",
                confidence = CardConfidence.HIGH.name,
                sourceSender = "TA",
                sourceTime = now,
                sourceExcerpt = "Upload lab file by 5 PM today",
                createdAt = now,
                updatedAt = now
            ),
            history = emptyList()
        )

        composeTestRule.setContent {
            GroupChaosTheme {
                DeadlinesScreen(
                    cardsWithHistory = listOf(deadline),
                    lastUndoSnapshot = null,
                    onConfirmCard = {},
                    onEditCard = { _, _, _, _, _, _, _ -> },
                    onMergeCards = { _, _ -> },
                    onDismissCard = {},
                    onToggleDeadlineCompleted = { id, done -> completedToggle = id to done },
                    onUndoLastAction = {},
                    onDismissUndo = {},
                    onNavigateToGroups = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Due today").assertIsDisplayed()
        composeTestRule.onNodeWithText("Done").performClick()
        assertEquals(201L to true, completedToggle)
    }

    @Test
    fun groupPickerScreenTogglesWatchOnDevice() {
        val now = 1_770_000_000_000L
        var toggledGroup: Pair<Long, Boolean>? = null
        val group = GroupEntity(
            id = 9L,
            packageName = "com.whatsapp",
            groupName = "Test Study Group",
            subject = "CSE",
            isWatched = false,
            lastDetectedAt = now
        )

        composeTestRule.setContent {
            GroupChaosTheme {
                GroupPickerScreen(
                    groups = listOf(group),
                    onToggleWatched = { id, w -> toggledGroup = id to w },
                    onUpdateSubject = { _, _ -> }
                )
            }
        }
        composeTestRule.onNodeWithText("Test Study Group").assertIsDisplayed()
        composeTestRule.onNodeWithText("Off, messages ignored").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Watch Test Study Group").performClick()
        assertEquals(9L to true, toggledGroup)
    }

    @Test
    fun permissionScreenConfirmsDeleteAllWithoutMutatingStorage() {
        var deleteClicked = false
        var exportClicked = false
        var restoreClicked = false
        composeTestRule.setContent {
            GroupChaosTheme {
                PermissionScreen(
                    listenerStatus = ListenerStatus.ACTIVE,
                    captureHealth = CaptureHealthEntity(isListenerConnected = true),
                    themeMode = ThemeMode.SYSTEM,
                    sidePanelRunning = false,
                    sidePanelTabHidden = false,
                    overlayPermissionGranted = false,
                    postNotificationsGranted = false,
                    photoAccessLevel = PhotoAccessLevel.DENIED,
                    isScanningPhotos = false,
                    photoTestResult = null,
                    statusBanner = null,
                    onSelectThemeMode = {},
                    onRefreshSidePanelPermissions = {},
                    onStartSidePanel = {},
                    onRestoreSidePanelTab = {},
                    onStopSidePanel = {},
                    onRefreshPhotoPermission = {},
                    onScanVaultPhotos = {},
                    onRunTestPhotoCapture = {},
                    onClearPhotoTestResult = {},
                    onReconnectListener = {},
                    onShowFallbackBanner = {},
                    onDismissBanner = {},
                    onExportBackup = { exportClicked = true },
                    onRestoreBackup = { restoreClicked = true },
                    onDeleteAllData = { deleteClicked = true }
                )
            }
        }
        composeTestRule.onNodeWithText("Listener active").assertIsDisplayed()
        composeTestRule.onNodeWithText("Export backup").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Export private backup?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Choose file").performClick()
        assertTrue(exportClicked)

        composeTestRule.onNodeWithText("Restore backup").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Restore backup from file?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Choose file").performClick()
        assertTrue(restoreClicked)

        composeTestRule.onNodeWithText("Tester feedback").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Use invented example text only.", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Cancel").performClick()

        composeTestRule.onNodeWithText("Delete all data").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Delete all").performClick()
        assertTrue(deleteClicked)
    }

    @Test
    fun darkThemeLargeFontTouchTargetsAndAllEmptyStatesPassOnDevice() {
        var approvedSender: TrustedSenderCandidate? = null
        var screenStep by mutableIntStateOf(0)
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.5f)
            ) {
                GroupChaosTheme(darkTheme = true) {
                    when (screenStep) {
                        0 -> PermissionScreen(
                            listenerStatus = ListenerStatus.DISCONNECTED,
                            captureHealth = CaptureHealthEntity(isListenerConnected = false),
                            themeMode = ThemeMode.DARK,
                            sidePanelRunning = false,
                            sidePanelTabHidden = false,
                            overlayPermissionGranted = false,
                            postNotificationsGranted = false,
                            photoAccessLevel = PhotoAccessLevel.DENIED,
                            isScanningPhotos = false,
                            photoTestResult = null,
                            statusBanner = null,
                            onSelectThemeMode = {},
                            onRefreshSidePanelPermissions = {},
                            onStartSidePanel = {},
                            onRestoreSidePanelTab = {},
                            onStopSidePanel = {},
                            onRefreshPhotoPermission = {},
                            onScanVaultPhotos = {},
                            onRunTestPhotoCapture = {},
                            onClearPhotoTestResult = {},
                            onReconnectListener = {},
                            onShowFallbackBanner = {},
                            onDismissBanner = {},
                            onDeleteAllData = {},
                            trustedSenders = listOf(
                                TrustedSenderEntity(
                                    id = 5L,
                                    groupId = 1L,
                                    groupName = "CS Eval",
                                    senderName = "Prof Nair",
                                    normalizedSender = "prof nair",
                                    createdAt = 1_770_000_000_000L
                                )
                            ),
                            localSuggestions = LocalLearnedSuggestions(
                                watchWords = listOf("viva"),
                                trustedSenders = listOf(
                                    TrustedSenderCandidate(1L, "CS Eval", "CR Aarav", "cr aarav", 2)
                                )
                            ),
                            onApproveTrustedSender = { approvedSender = it }
                        )
                        1 -> PermissionScreen(
                            listenerStatus = ListenerStatus.PERMISSION_OFF,
                            captureHealth = CaptureHealthEntity(isListenerConnected = false),
                            themeMode = ThemeMode.DARK,
                            sidePanelRunning = false,
                            sidePanelTabHidden = false,
                            overlayPermissionGranted = false,
                            postNotificationsGranted = false,
                            photoAccessLevel = PhotoAccessLevel.DENIED,
                            isScanningPhotos = false,
                            photoTestResult = null,
                            statusBanner = null,
                            onSelectThemeMode = {},
                            onRefreshSidePanelPermissions = {},
                            onStartSidePanel = {},
                            onRestoreSidePanelTab = {},
                            onStopSidePanel = {},
                            onRefreshPhotoPermission = {},
                            onScanVaultPhotos = {},
                            onRunTestPhotoCapture = {},
                            onClearPhotoTestResult = {},
                            onReconnectListener = {},
                            onShowFallbackBanner = {},
                            onDismissBanner = {},
                            onDeleteAllData = {}
                        )
                        2 -> TodayScreen(
                            cardsWithHistory = emptyList(),
                            groupsWithMessages = emptyList(),
                            lastUndoSnapshot = null,
                            onNavigateToGroups = {},
                            onImportChatFile = {},
                            onConfirmCard = {},
                            onEditCard = { _, _, _, _, _, _, _ -> },
                            onMergeCards = { _, _ -> },
                            onDismissCard = {},
                            onUndoLastAction = {},
                            onDismissUndo = {}
                        )
                        3 -> DeadlinesScreen(
                            cardsWithHistory = emptyList(),
                            lastUndoSnapshot = null,
                            onConfirmCard = {},
                            onEditCard = { _, _, _, _, _, _, _ -> },
                            onMergeCards = { _, _ -> },
                            onDismissCard = {},
                            onToggleDeadlineCompleted = { _, _ -> },
                            onUndoLastAction = {},
                            onDismissUndo = {},
                            onNavigateToGroups = {}
                        )
                        4 -> VaultScreen(
                            vaultItems = emptyList(),
                            onDeleteItem = {}
                        )
                        5 -> SearchScreen(
                            cardsWithHistory = emptyList(),
                            vaultItems = emptyList(),
                            onOpenCard = {},
                            onOpenVaultItem = {}
                        )
                        else -> GroupPickerScreen(
                            groups = emptyList(),
                            onToggleWatched = { _, _ -> },
                            onUpdateSubject = { _, _ -> }
                        )
                    }
                }
            }
        }
        composeTestRule.onNodeWithText("Listener disconnected").assertIsDisplayed()
        composeTestRule.onNodeWithText("Trust sender").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals("CR Aarav", approvedSender?.senderName)
        composeTestRule.onNodeWithText("Delete all data").performScrollTo().assertHeightIsAtLeast(48.dp)

        composeTestRule.runOnUiThread { screenStep = 1 }
        composeTestRule.onNodeWithText("Notification access: Off").assertIsDisplayed()
        composeTestRule.runOnUiThread { screenStep = 2 }
        composeTestRule.onNodeWithText("No schedule cards yet").assertIsDisplayed()
        composeTestRule.runOnUiThread { screenStep = 3 }
        composeTestRule.onNodeWithText("No deadlines captured yet").assertIsDisplayed()
        composeTestRule.runOnUiThread { screenStep = 4 }
        composeTestRule.onNodeWithText("Nothing saved in Vault yet").assertIsDisplayed()
        composeTestRule.runOnUiThread { screenStep = 5 }
        composeTestRule.onNodeWithText("Search offline across cards & Vault").assertIsDisplayed()
        composeTestRule.runOnUiThread { screenStep = 6 }
        composeTestRule.onNodeWithText("No groups detected yet").assertIsDisplayed()
    }

    @Test
    fun calendarIntentAndWidgetRemoteViewsBuildCleanlyOnDevice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val today = CardPresentationLogic.todayLocalDate()
        val now = 1_770_000_000_000L
        val card = ScheduleCardEntity(
            id = 501L,
            type = CardType.SCHEDULE.name,
            title = "OS Lab Evaluation",
            eventDate = today.toString(),
            eventTime = "14:00",
            venue = "CS-304",
            status = CardStatus.CONFIRMED.name,
            subject = "OS",
            groupId = 1L,
            groupName = "Demo OS",
            confidence = CardConfidence.HIGH.name,
            sourceSender = "Prof Verma",
            sourceTime = now,
            sourceExcerpt = "OS Lab Evaluation at 2 PM in CS-304",
            createdAt = now,
            updatedAt = now
        )

        val insertIntent = CalendarIntentLauncher.buildInsertIntent(card)
        assertTrue(insertIntent != null)
        assertEquals(Intent.ACTION_INSERT, insertIntent!!.action)
        assertEquals(CalendarContract.Events.CONTENT_URI, insertIntent.data)
        assertEquals("OS Lab Evaluation", insertIntent.getStringExtra(CalendarContract.Events.TITLE))
        assertEquals("CS-304", insertIntent.getStringExtra(CalendarContract.Events.EVENT_LOCATION))

        val resolvedHandlers = context.packageManager.queryIntentActivities(insertIntent, 0)
        assertTrue("Expected at least one Calendar handler on device", resolvedHandlers.isNotEmpty())

        val snapshotVisible = WidgetSnapshotBuilder.build(
            cards = listOf(ScheduleCardWithHistory(card = card, history = emptyList())),
            hideDetails = false,
            lastUpdatedMillis = now,
            today = today
        )
        val snapshotHidden = WidgetSnapshotBuilder.build(
            cards = listOf(ScheduleCardWithHistory(card = card, history = emptyList())),
            hideDetails = true,
            lastUpdatedMillis = now,
            today = today
        )

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val containerVisible = FrameLayout(context)
            val viewsVisible = GroupChaosWidgetProvider.buildRemoteViews(context, snapshotVisible)
            val inflatedVisible = viewsVisible.apply(context, containerVisible)
            val toggleBtnVisible = inflatedVisible.findViewById<TextView>(R.id.widget_toggle_hide_btn)
            assertEquals("Hide", toggleBtnVisible.text.toString())

            val containerHidden = FrameLayout(context)
            val viewsHidden = GroupChaosWidgetProvider.buildRemoteViews(context, snapshotHidden)
            val inflatedHidden = viewsHidden.apply(context, containerHidden)
            val toggleBtnHidden = inflatedHidden.findViewById<TextView>(R.id.widget_toggle_hide_btn)
            assertEquals("Show", toggleBtnHidden.text.toString())
        }
    }
}
