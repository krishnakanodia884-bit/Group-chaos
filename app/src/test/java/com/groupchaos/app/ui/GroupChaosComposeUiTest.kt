package com.groupchaos.app.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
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
import androidx.test.core.app.ApplicationProvider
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
import com.groupchaos.app.privacy.LocalCrashReport
import com.groupchaos.app.ui.theme.GroupChaosTheme
import com.groupchaos.app.ui.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp", application = Application::class)
class GroupChaosComposeUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun firstRunPrivacyDialogShowsPrivacyCopyAndTriggersActions() {
        var dismissed = false
        var openedNotificationSettings = false

        composeTestRule.setContent {
            GroupChaosTheme {
                FirstRunPrivacyDialog(
                    isFirstRun = true,
                    isNotificationAccessGranted = false,
                    onOpenNotificationSettings = { openedNotificationSettings = true },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Welcome to Group Chaos").assertIsDisplayed()
        composeTestRule.onNodeWithText("Get started").performClick()
        assertTrue(dismissed)

        composeTestRule.onNodeWithText("Open Notification Access").performClick()
        assertTrue(openedNotificationSettings)
    }

    @Test
    fun todayScreenShowsRevisionDiffCalendarStateAndConfirmFlow() {
        val today = CardPresentationLogic.todayLocalDate()
        val now = 1_770_000_000_000L
        var confirmedCardId: Long? = null
        var calendarCardId: Long? = null

        val unconfirmedShift = ScheduleCardWithHistory(
            card = ScheduleCardEntity(
                id = 11L,
                type = CardType.SCHEDULE.name,
                title = "DBMS Lab",
                eventDate = today.toString(),
                eventTime = null,
                venue = "Lab 3",
                status = CardStatus.UNCONFIRMED.name,
                subject = "DBMS",
                groupId = 1L,
                groupName = "CS Lab Group",
                confidence = CardConfidence.MEDIUM.name,
                sourceSender = "CR",
                sourceTime = now,
                sourceExcerpt = "Lab shifted to Lab 3 around 2 baje",
                createdAt = now,
                updatedAt = now
            ),
            history = listOf(
                CardHistoryEntity(
                    id = 1L,
                    cardId = 11L,
                    fieldChanged = CardField.VENUE.name,
                    oldValue = "Lab 1",
                    newValue = "Lab 3",
                    sourceSender = "CR",
                    sourceTime = now,
                    sourceExcerpt = "Lab shifted to Lab 3 around 2 baje",
                    createdAt = now
                )
            )
        )

        val confirmedCalendarCard = ScheduleCardEntity(
            id = 12L,
            type = CardType.SCHEDULE.name,
            title = "OS Viva",
            eventDate = today.plusDays(1).toString(),
            eventTime = "10:30",
            venue = "LH 2",
            status = CardStatus.CONFIRMED.name,
            subject = "OS",
            groupId = 1L,
            groupName = "CS Lab Group",
            confidence = CardConfidence.HIGH.name,
            userConfirmed = true,
            sourceSender = "Prof",
            sourceTime = now,
            sourceExcerpt = "OS Viva tomorrow 10:30 AM LH 2",
            createdAt = now,
            updatedAt = now,
            calendarAddedAt = now - 5_000L,
            calendarSnapshotTitle = "OS Viva",
            calendarSnapshotDate = today.plusDays(1).toString(),
            calendarSnapshotTime = "09:30",
            calendarSnapshotVenue = "LH 2",
            calendarSnapshotStatus = CardStatus.CONFIRMED.name
        )

        composeTestRule.setContent {
            GroupChaosTheme {
                TodayScreen(
                    cardsWithHistory = listOf(
                        unconfirmedShift,
                        ScheduleCardWithHistory(card = confirmedCalendarCard, history = emptyList())
                    ),
                    groupsWithMessages = emptyList(),
                    lastUndoSnapshot = null,
                    onNavigateToGroups = {},
                    onImportChatFile = {},
                    onConfirmCard = { confirmedCardId = it },
                    onEditCard = { _, _, _, _, _, _, _ -> },
                    onMergeCards = { _, _ -> },
                    onDismissCard = {},
                    onAddToCalendar = { calendarCardId = it.id },
                    onAcknowledgeCalendarWarning = {},
                    onUndoLastAction = {},
                    onDismissUndo = {}
                )
            }
        }

        composeTestRule.onNodeWithText("DBMS Lab").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lab 1").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("Lab 3").assertCountEquals(2)
        composeTestRule.onNodeWithText("Calendar: Confirm date & time first")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Confirm").performClick()
        assertEquals(11L, confirmedCardId)

        composeTestRule.onNodeWithContentDescription(
            "Add to calendar, disabled: Confirm date & time first"
        ).assertIsNotEnabled()

        composeTestRule.onNode(hasScrollToIndexAction()).performScrollToIndex(3)
        composeTestRule.onNodeWithText("OS Viva").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("New calendar event").assertCountEquals(2)
        composeTestRule.onNodeWithContentDescription("New calendar event")
            .assertIsEnabled()
            .performClick()
        assertEquals(12L, calendarCardId)
    }

    @Test
    fun deadlinesScreenGroupsUrgencyAndTogglesDone() {
        val today = CardPresentationLogic.todayLocalDate()
        val now = 1_770_000_000_000L
        var toggled: Pair<Long, Boolean>? = null

        val deadline = ScheduleCardWithHistory(
            card = ScheduleCardEntity(
                id = 21L,
                type = CardType.DEADLINE.name,
                title = "AI Assignment 2",
                eventDate = today.toString(),
                eventTime = "23:59",
                venue = null,
                status = CardStatus.CONFIRMED.name,
                subject = "AI",
                groupId = 2L,
                groupName = "AI Class",
                confidence = CardConfidence.HIGH.name,
                sourceSender = "TA",
                sourceTime = now,
                sourceExcerpt = "Submit AI Assignment 2 tonight 11:59 PM",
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
                    onToggleDeadlineCompleted = { id, done -> toggled = id to done },
                    onUndoLastAction = {},
                    onDismissUndo = {},
                    onNavigateToGroups = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Due today").assertIsDisplayed()
        composeTestRule.onNodeWithText("AI Assignment 2").assertIsDisplayed()
        composeTestRule.onNodeWithText("Done").performClick()
        assertEquals(21L to true, toggled)
    }

    @Test
    fun groupPickerShowsOptInStateAndTogglesWatchedGroup() {
        var toggledGroup: Pair<Long, Boolean>? = null
        val group = GroupEntity(
            id = 5L,
            packageName = "com.whatsapp",
            groupName = "CS301 Operating Systems",
            subject = "OS",
            isWatched = false,
            lastCapturedAt = null,
            lastDetectedAt = 1_770_000_000_000L
        )

        composeTestRule.setContent {
            GroupChaosTheme {
                GroupPickerScreen(
                    groups = listOf(group),
                    onToggleWatched = { id, watched -> toggledGroup = id to watched },
                    onUpdateSubject = { _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithText("CS301 Operating Systems").assertIsDisplayed()
        composeTestRule.onNodeWithText("Off, messages ignored").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Watch CS301 Operating Systems")
            .performClick()
        assertEquals(5L to true, toggledGroup)
    }

    @Test
    fun permissionScreenShowsLocalErrorReportWithoutTraceAndConfirmsDeleteAll() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        var deletedAll = false
        var exportedBackup = false
        var restoredBackup = false
        try {
            LocalCrashReport.clear(context)
            Thread.setDefaultUncaughtExceptionHandler { _, _ -> }
            LocalCrashReport.install(context, "0.1.0")
            Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(
                Thread.currentThread(),
                IllegalStateException("SensitiveGroupName SecretText")
            )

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
                        onExportBackup = { exportedBackup = true },
                        onRestoreBackup = { restoredBackup = true },
                        onDeleteAllData = { deletedAll = true }
                    )
                }
            }

            composeTestRule.onNodeWithText("Listener active").assertIsDisplayed()
            composeTestRule.onNodeWithText("Export backup").performScrollTo().performClick()
            composeTestRule.onNodeWithText("Export private backup?").assertIsDisplayed()
            composeTestRule.onNodeWithText("Choose file").performClick()
            assertTrue(exportedBackup)

            composeTestRule.onNodeWithText("Restore backup").performScrollTo().performClick()
            composeTestRule.onNodeWithText("Restore backup from file?").assertIsDisplayed()
            composeTestRule.onNodeWithText("Choose file").performClick()
            assertTrue(restoredBackup)

            composeTestRule.onNodeWithText("Tester feedback").performScrollTo().assertIsDisplayed()
            val formattedFeedback = formatTesterFeedbackReport(
                category = "Wrong card",
                notes = "  Demo lab moved to Lab 9 at 3 PM  ",
                listenerActive = true,
                versionName = "0.1.0",
                versionCode = 1,
                manufacturer = "vivo",
                model = "V2416",
                sdkInt = 36
            )
            assertTrue(formattedFeedback.contains("Issue type: Wrong card"))
            assertTrue(formattedFeedback.contains("App version: 0.1.0 (1)"))
            assertTrue(formattedFeedback.contains("Demo lab moved to Lab 9 at 3 PM"))

            composeTestRule.onNodeWithText("View error report").performScrollTo().performClick()
            composeTestRule.onNodeWithText("Local error report").assertIsDisplayed()
            composeTestRule.onNodeWithText("App version: 0.1.0", substring = true).assertIsDisplayed()
            composeTestRule.onNodeWithText("Delete").performClick()

            composeTestRule.onNodeWithText("Delete all data").performScrollTo().performClick()
            composeTestRule.onNodeWithText("Delete all data?").assertIsDisplayed()
            composeTestRule.onNodeWithText("Delete all").performClick()
            assertTrue(deletedAll)
            assertFalse(LocalCrashReport.read(context) != null)
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(originalHandler)
            LocalCrashReport.clear(context)
        }
    }

    @Test
    fun localFeedbackLearningCardApprovesDeletesAndResetsInPermissionScreen() {
        var approvedWord: String? = null
        var approvedSender: TrustedSenderCandidate? = null
        var deletedSenderId: Long? = null
        var resetCalled = false

        val suggestions = LocalLearnedSuggestions(
            watchWords = listOf("viva"),
            trustedSenders = listOf(
                TrustedSenderCandidate(
                    groupId = 1L,
                    groupName = "Demo CS",
                    senderName = "CR Aarav",
                    normalizedSender = "cr aarav",
                    importantCount = 2
                )
            )
        )
        val savedTrusted = listOf(
            TrustedSenderEntity(
                id = 10L,
                groupId = 1L,
                groupName = "Demo CS",
                senderName = "Prof Sharma",
                normalizedSender = "prof sharma",
                createdAt = 1_770_000_000_000L
            )
        )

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
                    onDeleteAllData = {},
                    trustedSenders = savedTrusted,
                    localSuggestions = suggestions,
                    onApproveSuggestedWatchWord = { approvedWord = it },
                    onApproveTrustedSender = { approvedSender = it },
                    onDeleteTrustedSender = { deletedSenderId = it },
                    onResetTrustedSenders = { resetCalled = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Local feedback & trusted senders").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("+ Add \"viva\"").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals("viva", approvedWord)

        composeTestRule.onNodeWithText("Trust sender").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals("CR Aarav", approvedSender?.senderName)

        composeTestRule.onNodeWithText("Prof Sharma").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Remove").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertEquals(10L, deletedSenderId)

        composeTestRule.onNodeWithText("Reset trusted senders").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        assertTrue(resetCalled)
    }

    @Test
    fun darkThemeLargeFontAndAllEmptyAndListenerStatesRenderCleanly() {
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
                            onDeleteAllData = {}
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
}
