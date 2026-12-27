package com.groupchaos.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.groupchaos.app.alerts.KeywordAlertNotifier
import com.groupchaos.app.calendar.CalendarIntentLauncher
import com.groupchaos.app.calendar.CalendarLaunchResult
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.ScheduleCardEntity
import java.util.Locale
import com.groupchaos.app.ui.AlertsScreen
import com.groupchaos.app.ui.DeadlinesScreen
import com.groupchaos.app.ui.FirstRunPrivacyDialog
import com.groupchaos.app.ui.GroupPickerScreen
import com.groupchaos.app.ui.ImportChatDialogs
import com.groupchaos.app.ui.MainViewModel
import com.groupchaos.app.ui.PermissionScreen
import com.groupchaos.app.ui.SearchScreen
import com.groupchaos.app.ui.TodayScreen
import com.groupchaos.app.ui.TodaySubTab
import com.groupchaos.app.ui.VaultScreen
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.GroupChaosTheme
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens
import com.groupchaos.app.ui.theme.ThemeMode
import com.groupchaos.app.ui.theme.ThemePreferences
import com.groupchaos.app.vault.VaultExtractor
import com.groupchaos.app.vault.VaultItemType
import com.groupchaos.app.widget.GroupChaosWidgetProvider

class MainActivity : ComponentActivity() {

    private var deepLinkRequest by mutableStateOf<Pair<Long, Long>?>(null)
    private var targetTabRequest by mutableStateOf<Pair<AppTab, Long>?>(null)
    private var todaySubTabRequest by mutableStateOf<Pair<TodaySubTab, Long>?>(null)
    private var targetCardRequest by mutableStateOf<Pair<Long, Long>?>(null)
    private var incomingShareUri by mutableStateOf<Pair<Uri, Long>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            val viewModel: MainViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val darkTheme = ThemePreferences.resolveDarkTheme(themeMode, isSystemInDarkTheme())
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkTheme) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(0xE6FFFFFF.toInt(), 0x801B1B1B.toInt())
                    }
                )
                onDispose {}
            }
            GroupChaosTheme(
                darkTheme = darkTheme,
                dynamicColor = themeMode == ThemeMode.SYSTEM
            ) {
                GroupChaosRoot(
                    viewModel = viewModel,
                    deepLinkRequest = deepLinkRequest,
                    onRequestJumpToGroup = { groupId ->
                        deepLinkRequest = groupId to System.nanoTime()
                    },
                    onConsumeDeepLink = { deepLinkRequest = null },
                    targetTabRequest = targetTabRequest,
                    onConsumeTargetTab = { targetTabRequest = null },
                    todaySubTabRequest = todaySubTabRequest,
                    onRequestTodaySubTab = { subTab ->
                        todaySubTabRequest = subTab to System.nanoTime()
                    },
                    onConsumeTodaySubTab = { todaySubTabRequest = null },
                    targetCardRequest = targetCardRequest,
                    onRequestTargetCard = { cardId ->
                        targetCardRequest = cardId to System.nanoTime()
                    },
                    onConsumeTargetCard = { targetCardRequest = null },
                    incomingShareUri = incomingShareUri,
                    onConsumeShareUri = { incomingShareUri = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        val groupId = intent.getLongExtra(KeywordAlertNotifier.EXTRA_TARGET_GROUP_ID, -1L)
        if (groupId > 0L) {
            deepLinkRequest = groupId to System.nanoTime()
            todaySubTabRequest = TodaySubTab.RAW_LOG to System.nanoTime()
            intent.removeExtra(KeywordAlertNotifier.EXTRA_TARGET_GROUP_ID)
        }

        val cardId = intent.getLongExtra(GroupChaosWidgetProvider.EXTRA_TARGET_CARD_ID, -1L)
        if (cardId > 0L) {
            targetCardRequest = cardId to System.nanoTime()
            intent.removeExtra(GroupChaosWidgetProvider.EXTRA_TARGET_CARD_ID)
        }

        val targetTabRaw = intent.getStringExtra(EXTRA_TARGET_TAB)
        if (targetTabRaw != null) {
            val nonce = System.nanoTime()
            when (targetTabRaw.trim().uppercase(Locale.US)) {
                TAB_TODAY -> {
                    targetTabRequest = AppTab.TODAY to nonce
                    todaySubTabRequest = TodaySubTab.UPDATES to nonce
                }
                TAB_DEADLINES -> {
                    targetTabRequest = AppTab.DEADLINES to nonce
                }
                TAB_GROUPS -> {
                    deepLinkRequest = null
                    targetTabRequest = AppTab.GROUPS to nonce
                }
                TAB_MESSAGES -> {
                    targetTabRequest = AppTab.TODAY to nonce
                    todaySubTabRequest = TodaySubTab.RAW_LOG to nonce
                }
            }
            intent.removeExtra(EXTRA_TARGET_TAB)
        }

        if (intent.action == Intent.ACTION_SEND) {
            val streamUri = androidx.core.content.IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            if (streamUri != null) {
                incomingShareUri = streamUri to System.nanoTime()
                intent.action = Intent.ACTION_MAIN
                intent.removeExtra(Intent.EXTRA_STREAM)
            }
        }
    }

    companion object {
        const val EXTRA_TARGET_TAB = "extra_target_tab"
        const val TAB_TODAY = "TODAY"
        const val TAB_DEADLINES = "DEADLINES"
        const val TAB_GROUPS = "GROUPS"
        const val TAB_MESSAGES = "MESSAGES"
    }
}

private enum class AppTab(
    val label: String,
    @androidx.annotation.DrawableRes val iconRes: Int,
    @androidx.annotation.DrawableRes val selectedIconRes: Int
) {
    TODAY("Today", R.drawable.ic_nav_today, R.drawable.ic_nav_today_filled),
    DEADLINES("Deadlines", R.drawable.ic_nav_deadlines, R.drawable.ic_nav_deadlines_filled),
    VAULT("Vault", R.drawable.ic_nav_vault, R.drawable.ic_nav_vault_filled),
    GROUPS("Groups", R.drawable.ic_nav_groups, R.drawable.ic_nav_groups_filled),
    ACCESS("Access", R.drawable.ic_nav_access, R.drawable.ic_nav_access_filled)
}

@Composable
private fun GroupChaosRoot(
    viewModel: MainViewModel = viewModel(),
    deepLinkRequest: Pair<Long, Long>? = null,
    onRequestJumpToGroup: (Long) -> Unit = {},
    onConsumeDeepLink: () -> Unit = {},
    targetTabRequest: Pair<AppTab, Long>? = null,
    onConsumeTargetTab: () -> Unit = {},
    todaySubTabRequest: Pair<TodaySubTab, Long>? = null,
    onRequestTodaySubTab: (TodaySubTab) -> Unit = {},
    onConsumeTodaySubTab: () -> Unit = {},
    targetCardRequest: Pair<Long, Long>? = null,
    onRequestTargetCard: (Long) -> Unit = {},
    onConsumeTargetCard: () -> Unit = {},
    incomingShareUri: Pair<Uri, Long>? = null,
    onConsumeShareUri: () -> Unit = {}
) {
    val extended = GroupChaosThemeTokens.colors
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val isAccessGranted by viewModel.notificationAccessGranted.collectAsStateWithLifecycle()
    val postNotificationsGranted by viewModel.postNotificationsGranted.collectAsStateWithLifecycle()
    val captureHealth by viewModel.captureHealth.collectAsStateWithLifecycle()
    val listenerStatus by viewModel.listenerStatus.collectAsStateWithLifecycle()
    val groups by viewModel.groups.collectAsStateWithLifecycle()
    val groupsWithMessages by viewModel.groupsWithMessages.collectAsStateWithLifecycle()
    val vaultItems by viewModel.vaultItems.collectAsStateWithLifecycle()
    val watchWords by viewModel.watchWords.collectAsStateWithLifecycle()
    val cardsWithHistory by viewModel.cardsWithHistory.collectAsStateWithLifecycle()
    val contextLinks by viewModel.contextLinks.collectAsStateWithLifecycle()
    val contextFeedback by viewModel.contextFeedback.collectAsStateWithLifecycle()
    val trustedSenders by viewModel.trustedSenders.collectAsStateWithLifecycle()
    val localSuggestions by viewModel.localLearningSuggestions.collectAsStateWithLifecycle()
    val lastCardUndo by viewModel.lastCardUndo.collectAsStateWithLifecycle()

    val contextLinksByCardId = remember(contextLinks) {
        contextLinks
            .filter { it.cardId != null }
            .groupBy { it.cardId!! }
    }
    val contextFeedbackByCardId = remember(contextFeedback) {
        contextFeedback
            .filter { it.cardId != null }
            .groupBy { it.cardId!! }
    }
    val groupsWithAvailableMessages = remember(groupsWithMessages) {
        groupsWithMessages.asSequence()
            .filter { it.messages.isNotEmpty() }
            .map { it.group.id }
            .toSet()
    }
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val widgetHideDetails by viewModel.widgetHideDetails.collectAsStateWithLifecycle()
    val showPrivacyDialog by viewModel.showPrivacyDialog.collectAsStateWithLifecycle()
    val isFirstRunPrivacy by viewModel.isFirstRunPrivacy.collectAsStateWithLifecycle()
    val importUiState by viewModel.importUiState.collectAsStateWithLifecycle()
    val sidePanelRunning by viewModel.sidePanelRunning.collectAsStateWithLifecycle()
    val sidePanelTabHidden by viewModel.sidePanelTabHidden.collectAsStateWithLifecycle()
    val overlayPermissionGranted by viewModel.overlayPermissionGranted.collectAsStateWithLifecycle()
    val photoAccessLevel by viewModel.photoAccessLevel.collectAsStateWithLifecycle()
    val isScanningPhotos by viewModel.isScanningPhotos.collectAsStateWithLifecycle()
    val photoTestResult by viewModel.photoTestResult.collectAsStateWithLifecycle()

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.prepareChatImport(uri)
        }
    }
    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri)
        }
    }
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreBackupFromUri(uri)
        }
    }
    val launchDocumentPicker = {
        openDocumentLauncher.launch(
            arrayOf(
                "text/plain",
                "application/zip",
                "application/x-zip-compressed",
                "application/octet-stream"
            )
        )
    }

    LaunchedEffect(incomingShareUri) {
        if (incomingShareUri != null) {
            viewModel.prepareChatImport(incomingShareUri.first)
            onConsumeShareUri()
        }
    }

    var selectedTab by rememberSaveable {
        mutableStateOf(
            when {
                deepLinkRequest != null -> AppTab.TODAY
                targetTabRequest != null -> targetTabRequest.first
                isAccessGranted -> AppTab.TODAY
                else -> AppTab.ACCESS
            }
        )
    }
    var showingAlertsScreen by rememberSaveable { mutableStateOf(false) }
    var showingSearchScreen by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showingSearchScreen || showingAlertsScreen) {
        if (showingSearchScreen) {
            showingSearchScreen = false
        } else {
            showingAlertsScreen = false
        }
    }

    LaunchedEffect(targetTabRequest) {
        if (targetTabRequest != null) {
            showingSearchScreen = false
            showingAlertsScreen = false
            selectedTab = targetTabRequest.first
            onConsumeTargetTab()
        }
    }

    LaunchedEffect(deepLinkRequest) {
        if (deepLinkRequest != null) {
            showingSearchScreen = false
            showingAlertsScreen = false
            selectedTab = AppTab.TODAY
        }
    }

    LaunchedEffect(targetCardRequest) {
        if (targetCardRequest != null) {
            showingSearchScreen = false
            showingAlertsScreen = false
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshNotificationAccess()
        viewModel.runRetentionCleanup()
    }

    val activeWatchWordsCount = watchWords.count { it.isEnabled }
    val onAddToCalendar: (ScheduleCardEntity) -> Unit = { card ->
        when (CalendarIntentLauncher.openInsertEvent(context, card)) {
            CalendarLaunchResult.Launched -> {
                viewModel.recordCalendarLaunch(card)
            }
            CalendarLaunchResult.NoCalendarApp -> {
                viewModel.showStatusMessage("No calendar app found on this device.")
            }
            CalendarLaunchResult.InvalidDateTime -> {
                viewModel.showStatusMessage("Confirm the date and time before adding to calendar.")
            }
        }
    }

    LaunchedEffect(statusBanner, selectedTab, showingAlertsScreen, showingSearchScreen) {
        val message = statusBanner
        if (message != null && (showingSearchScreen || showingAlertsScreen || selectedTab != AppTab.ACCESS)) {
            try {
                snackbarHostState.showSnackbar(
                    message = message,
                    withDismissAction = true,
                    duration = SnackbarDuration.Short
                )
            } finally {
                viewModel.clearStatusBanner()
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionColor = extended.primaryText,
                    dismissActionContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    shape = MaterialTheme.shapes.medium
                )
            }
        },
        topBar = {
            Surface(
                color = extended.headerContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (showingSearchScreen || showingAlertsScreen) {
                                TextButton(
                                    onClick = {
                                        if (showingSearchScreen) {
                                            showingSearchScreen = false
                                        } else {
                                            showingAlertsScreen = false
                                        }
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Back")
                                }
                            }
                            Text(
                                text = when {
                                    showingSearchScreen -> "Search"
                                    showingAlertsScreen -> "Keyword Alerts"
                                    else -> selectedTab.label
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!showingSearchScreen && !showingAlertsScreen) {
                                IconButton(
                                    onClick = { showingSearchScreen = true },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_search),
                                        contentDescription = "Search cards and links",
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = MaterialTheme.shapes.small,
                                    border = BorderStroke(1.dp, extended.borderStrong),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable { showingAlertsScreen = true }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_nav_alerts),
                                            contentDescription = "Open keyword alerts",
                                            tint = extended.primaryText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Alerts ($activeWatchWordsCount)",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = extended.primaryText,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            StatusPill(
                                label = "Local-first",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                            )
                        }
                    }
                    HorizontalDivider(color = extended.border)
                }
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(color = extended.border)
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 0.dp
                ) {
                    AppTab.entries.forEach { tab ->
                        val isSelected = !showingSearchScreen && !showingAlertsScreen && selectedTab == tab
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = {
                                showingSearchScreen = false
                                showingAlertsScreen = false
                                selectedTab = tab
                            },
                            icon = {
                                Icon(
                                    painter = painterResource(
                                        id = if (isSelected) tab.selectedIconRes else tab.iconRes
                                    ),
                                    contentDescription = null
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = extended.primaryText,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier.padding(innerPadding)
        if (showingSearchScreen) {
            SearchScreen(
                cardsWithHistory = cardsWithHistory,
                vaultItems = vaultItems,
                onOpenCard = { card ->
                    showingSearchScreen = false
                    showingAlertsScreen = false
                    selectedTab = if (card.type == CardType.DEADLINE.name) {
                        AppTab.DEADLINES
                    } else {
                        AppTab.TODAY
                    }
                    onRequestTargetCard(card.id)
                },
                onOpenVaultItem = { item ->
                    showingSearchScreen = false
                    showingAlertsScreen = false
                    val typeEnum = VaultItemType.fromStored(item.type)
                    if (typeEnum == VaultItemType.LINK && VaultExtractor.isSafeHttpUrl(item.value)) {
                        openSafeExternalLink(
                            context = context,
                            rawUrl = item.value,
                            onError = { msg ->
                                viewModel.showStatusMessage(msg)
                                selectedTab = AppTab.VAULT
                            }
                        )
                    } else {
                        selectedTab = AppTab.VAULT
                    }
                },
                modifier = contentModifier
            )
        } else if (showingAlertsScreen) {
            AlertsScreen(
                watchWords = watchWords,
                postNotificationsGranted = postNotificationsGranted,
                onRefreshNotificationPermission = viewModel::refreshPostNotificationPermission,
                onAddWatchWord = viewModel::addWatchWord,
                onUpdateWatchWord = viewModel::updateWatchWord,
                onToggleWatchWord = viewModel::setWatchWordEnabled,
                onDeleteWatchWord = viewModel::deleteWatchWord,
                onRestoreStarterWatchWords = viewModel::restoreStarterWatchWords,
                modifier = contentModifier
            )
        } else {
            when (selectedTab) {
                AppTab.TODAY -> TodayScreen(
                    cardsWithHistory = cardsWithHistory,
                    groupsWithMessages = groupsWithMessages,
                    lastUndoSnapshot = lastCardUndo,
                    targetGroupId = deepLinkRequest?.first,
                    targetNavigationNonce = deepLinkRequest?.second ?: 0L,
                    subTabRequest = todaySubTabRequest,
                    onConsumeSubTabRequest = onConsumeTodaySubTab,
                    onConsumeTargetGroup = onConsumeDeepLink,
                    targetCardId = targetCardRequest?.first,
                    targetCardNonce = targetCardRequest?.second ?: 0L,
                    onConsumeTargetCard = onConsumeTargetCard,
                    onNavigateToGroups = { selectedTab = AppTab.GROUPS },
                    onImportChatFile = launchDocumentPicker,
                    onConfirmCard = viewModel::confirmCard,
                    onEditCard = viewModel::editCard,
                    onMergeCards = viewModel::mergeCards,
                    onDismissCard = viewModel::dismissCard,
                    onAddToCalendar = onAddToCalendar,
                    onAcknowledgeCalendarWarning = viewModel::acknowledgeCalendarWarning,
                    onUndoLastAction = viewModel::undoLastCardAction,
                    onDismissUndo = viewModel::dismissCardUndo,
                    contextLinksByCardId = contextLinksByCardId,
                    contextFeedbackByCardId = contextFeedbackByCardId,
                    onSubmitContextFeedback = viewModel::submitContextFeedback,
                    onInspectGroupMessages = { groupId ->
                        onRequestJumpToGroup(groupId)
                        onRequestTodaySubTab(TodaySubTab.RAW_LOG)
                        selectedTab = AppTab.TODAY
                    },
                    modifier = contentModifier
                )
                AppTab.DEADLINES -> DeadlinesScreen(
                    cardsWithHistory = cardsWithHistory,
                    lastUndoSnapshot = lastCardUndo,
                    onConfirmCard = viewModel::confirmCard,
                    onEditCard = viewModel::editCard,
                    onMergeCards = viewModel::mergeCards,
                    onDismissCard = viewModel::dismissCard,
                    onAddToCalendar = onAddToCalendar,
                    onAcknowledgeCalendarWarning = viewModel::acknowledgeCalendarWarning,
                    onToggleDeadlineCompleted = viewModel::toggleDeadlineCompleted,
                    onUndoLastAction = viewModel::undoLastCardAction,
                    onDismissUndo = viewModel::dismissCardUndo,
                    onNavigateToGroups = { selectedTab = AppTab.GROUPS },
                    targetCardId = targetCardRequest?.first,
                    targetCardNonce = targetCardRequest?.second ?: 0L,
                    onConsumeTargetCard = onConsumeTargetCard,
                    contextLinksByCardId = contextLinksByCardId,
                    contextFeedbackByCardId = contextFeedbackByCardId,
                    groupsWithAvailableMessages = groupsWithAvailableMessages,
                    onSubmitContextFeedback = viewModel::submitContextFeedback,
                    onInspectGroupMessages = { groupId ->
                        onRequestJumpToGroup(groupId)
                        onRequestTodaySubTab(TodaySubTab.RAW_LOG)
                        selectedTab = AppTab.TODAY
                    },
                    modifier = contentModifier
                )
                AppTab.VAULT -> VaultScreen(
                    vaultItems = vaultItems,
                    photoAccessLevel = photoAccessLevel,
                    onScanPhotos = viewModel::scanAndMatchVaultPhotos,
                    onConfirmPhotoMatch = viewModel::confirmPhotoMatch,
                    onDismissPhotoMatch = viewModel::dismissPhotoMatch,
                    onOpenPhotoSetup = { selectedTab = AppTab.ACCESS },
                    onDeleteItem = viewModel::deleteVaultItem,
                    modifier = contentModifier
                )
                AppTab.GROUPS -> GroupPickerScreen(
                    groups = groups,
                    onToggleWatched = viewModel::setGroupWatched,
                    onUpdateSubject = viewModel::updateGroupSubject,
                    onViewMessages = {
                        onRequestTodaySubTab(TodaySubTab.RAW_LOG)
                        selectedTab = AppTab.TODAY
                    },
                    onImportChatFile = launchDocumentPicker,
                    modifier = contentModifier
                )
                AppTab.ACCESS -> PermissionScreen(
                    listenerStatus = listenerStatus,
                    captureHealth = captureHealth,
                    themeMode = themeMode,
                    sidePanelRunning = sidePanelRunning,
                    sidePanelTabHidden = sidePanelTabHidden,
                    overlayPermissionGranted = overlayPermissionGranted,
                    postNotificationsGranted = postNotificationsGranted,
                    photoAccessLevel = photoAccessLevel,
                    isScanningPhotos = isScanningPhotos,
                    photoTestResult = photoTestResult,
                    activeWatchWordCount = activeWatchWordsCount,
                    widgetHideDetails = widgetHideDetails,
                    statusBanner = statusBanner,
                    onSelectThemeMode = viewModel::setThemeMode,
                    onOpenAlerts = { showingAlertsScreen = true },
                    onToggleWidgetHideDetails = viewModel::toggleWidgetHideDetails,
                    onOpenPrivacyGuide = viewModel::openPrivacyDialog,
                    onRefreshSidePanelPermissions = {
                        viewModel.refreshOverlayPermission()
                        viewModel.refreshPostNotificationPermission()
                    },
                    onStartSidePanel = viewModel::startSidePanel,
                    onRestoreSidePanelTab = viewModel::restoreSidePanelTab,
                    onStopSidePanel = viewModel::stopSidePanel,
                    onRefreshPhotoPermission = viewModel::refreshPhotoAccess,
                    onScanVaultPhotos = viewModel::scanAndMatchVaultPhotos,
                    onRunTestPhotoCapture = viewModel::runTestPhotoCapture,
                    onClearPhotoTestResult = viewModel::clearTestPhotoResult,
                    onReconnectListener = viewModel::requestListenerRebind,
                    onShowFallbackBanner = viewModel::showStatusMessage,
                    onDismissBanner = viewModel::clearStatusBanner,
                    onExportBackup = { createBackupLauncher.launch("group-chaos-backup.json") },
                    onRestoreBackup = {
                        restoreBackupLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    onDeleteAllData = viewModel::deleteAllData,
                    contextFeedback = contextFeedback,
                    onDeleteContextFeedback = viewModel::deleteContextFeedback,
                    onResetContextFeedback = viewModel::clearAllContextFeedback,
                    trustedSenders = trustedSenders,
                    localSuggestions = localSuggestions,
                    onApproveSuggestedWatchWord = viewModel::approveSuggestedWatchWord,
                    onApproveTrustedSender = viewModel::approveTrustedSender,
                    onDeleteTrustedSender = viewModel::deleteTrustedSender,
                    onResetTrustedSenders = viewModel::resetTrustedSenders,
                    modifier = contentModifier
                )
            }
        }
    }

    ImportChatDialogs(
        uiState = importUiState,
        watchedGroups = groups.filter { it.isWatched },
        onConfirmImport = viewModel::confirmChatImport,
        onGoToGroups = {
            viewModel.dismissImportDialog()
            showingSearchScreen = false
            showingAlertsScreen = false
            selectedTab = AppTab.GROUPS
        },
        onViewImportedGroup = { groupId ->
            viewModel.dismissImportDialog()
            showingSearchScreen = false
            showingAlertsScreen = false
            onRequestJumpToGroup(groupId)
            onRequestTodaySubTab(TodaySubTab.RAW_LOG)
            selectedTab = AppTab.TODAY
        },
        onDismiss = viewModel::dismissImportDialog
    )

    if (showPrivacyDialog) {
        FirstRunPrivacyDialog(
            isFirstRun = isFirstRunPrivacy,
            isNotificationAccessGranted = isAccessGranted,
            onOpenNotificationSettings = {
                openNotificationAccessSettingsSafely(context) { fallbackMsg ->
                    viewModel.showStatusMessage(fallbackMsg)
                }
            },
            onDismiss = viewModel::dismissPrivacyDialog
        )
    }
}

private fun openNotificationAccessSettingsSafely(
    context: Context,
    onFallback: (String) -> Unit
) {
    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            onFallback("Open Settings > Apps > Special app access > Notification access > Group Chaos.")
        } catch (_: Exception) {
            onFallback("Open Android Settings > Notification access and allow Group Chaos.")
        }
    }
}

private fun openSafeExternalLink(
    context: Context,
    rawUrl: String,
    onError: (String) -> Unit
) {
    if (!VaultExtractor.isSafeHttpUrl(rawUrl)) {
        onError("Blocked non-HTTP/HTTPS URL")
        return
    }
    val parsed = Uri.parse(rawUrl)
    val scheme = parsed.scheme?.lowercase(Locale.US)
    if (scheme != "http" && scheme != "https") {
        onError("Blocked unsupported URL scheme")
        return
    }
    val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onError("No browser app found to open link")
    } catch (_: Exception) {
        onError("Could not open link")
    }
}
