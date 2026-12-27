package com.groupchaos.app.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.provider.OpenableColumns
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.groupchaos.app.GroupChaosApp
import com.groupchaos.app.alerts.KeywordAlertNotifier
import com.groupchaos.app.alerts.KeywordMatcher
import com.groupchaos.app.cards.CardActionUndoSnapshot
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.GroupWithMessages
import com.groupchaos.app.data.ImportSummary
import com.groupchaos.app.data.WatchWordWriteResult
import com.groupchaos.app.data.db.CaptureHealthEntity
import com.groupchaos.app.data.db.ContextFeedbackEntity
import com.groupchaos.app.data.db.ContextLinkEntity
import com.groupchaos.app.data.db.GroupEntity
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.data.db.TrustedSenderEntity
import com.groupchaos.app.data.db.VaultItemEntity
import com.groupchaos.app.data.db.WatchWordEntity
import com.groupchaos.app.health.CaptureHealthLogic
import com.groupchaos.app.health.ListenerStatus
import com.groupchaos.app.importexport.ChatExportStreamReader
import com.groupchaos.app.importexport.ImportSizeLimitException
import com.groupchaos.app.importexport.UnsupportedExportException
import com.groupchaos.app.importexport.WhatsAppExportParser
import com.groupchaos.app.notifications.WhatsAppNotificationListener
import com.groupchaos.app.overlay.FloatingSidePanelService
import com.groupchaos.app.overlay.SidePanelPreferences
import com.groupchaos.app.overlay.SidePanelStateHolder
import com.groupchaos.app.photos.MediaStorePhotoMatcher
import com.groupchaos.app.photos.OnDevicePhotoOcr
import com.groupchaos.app.photos.PhotoAccessLevel
import com.groupchaos.app.photos.PhotoTestCaptureResult
import com.groupchaos.app.photos.PhotoTimeMatcher
import com.groupchaos.app.privacy.BackupSettingsSnapshot
import com.groupchaos.app.privacy.LocalBackupCodec
import com.groupchaos.app.privacy.OnboardingPreferences
import com.groupchaos.app.privacy.LocalCrashReport
import com.groupchaos.app.learning.CommunityKeywords
import com.groupchaos.app.learning.LocalFeedbackLearner
import com.groupchaos.app.learning.LocalLearnedSuggestions
import com.groupchaos.app.learning.TrustedSenderCandidate
import com.groupchaos.app.ui.theme.ThemeMode
import com.groupchaos.app.ui.theme.ThemePreferences
import com.groupchaos.app.vault.VaultItemType
import com.groupchaos.app.widget.GroupChaosWidgetProvider
import com.groupchaos.app.widget.WidgetPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

sealed interface ChatImportUiState {
    data object Idle : ChatImportUiState
    data class PendingConfirmation(
        val uri: Uri,
        val displayName: String?,
        val mimeType: String?,
        val suggestedGroupName: String?,
        val preselectedGroupId: Long?
    ) : ChatImportUiState
    data class Importing(val groupName: String) : ChatImportUiState
    data class Completed(
        val groupId: Long,
        val groupName: String,
        val summary: ImportSummary,
        val candidateLinesIn72h: Int
    ) : ChatImportUiState
    data class Failed(val message: String) : ChatImportUiState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as GroupChaosApp).repository

    private val _notificationAccessGranted = MutableStateFlow(checkNotificationAccess(application))
    val notificationAccessGranted: StateFlow<Boolean> = _notificationAccessGranted.asStateFlow()

    private val _postNotificationsGranted = MutableStateFlow(
        KeywordAlertNotifier.hasNotificationPermission(application)
    )
    val postNotificationsGranted: StateFlow<Boolean> = _postNotificationsGranted.asStateFlow()

    private val _overlayPermissionGranted = MutableStateFlow(
        SidePanelPreferences.canDrawOverlays(application)
    )
    val overlayPermissionGranted: StateFlow<Boolean> = _overlayPermissionGranted.asStateFlow()

    val sidePanelRunning: StateFlow<Boolean> = SidePanelStateHolder.isRunning
    val sidePanelTabHidden: StateFlow<Boolean> = SidePanelStateHolder.isTabHidden

    private val _photoAccessLevel = MutableStateFlow(
        MediaStorePhotoMatcher.getPhotoAccessLevel(application)
    )
    val photoAccessLevel: StateFlow<PhotoAccessLevel> = _photoAccessLevel.asStateFlow()

    private val _isScanningPhotos = MutableStateFlow(false)
    val isScanningPhotos: StateFlow<Boolean> = _isScanningPhotos.asStateFlow()

    private val _photoTestResult = MutableStateFlow<PhotoTestCaptureResult?>(null)
    val photoTestResult: StateFlow<PhotoTestCaptureResult?> = _photoTestResult.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemePreferences.getMode(application))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _widgetHideDetails = MutableStateFlow(WidgetPreferences.isHideDetails(application))
    val widgetHideDetails: StateFlow<Boolean> = _widgetHideDetails.asStateFlow()

    private val _isFirstRunPrivacy = MutableStateFlow(
        !OnboardingPreferences.hasCompletedOnboarding(application)
    )
    val isFirstRunPrivacy: StateFlow<Boolean> = _isFirstRunPrivacy.asStateFlow()

    private val _showPrivacyDialog = MutableStateFlow(_isFirstRunPrivacy.value)
    val showPrivacyDialog: StateFlow<Boolean> = _showPrivacyDialog.asStateFlow()

    private val _importUiState = MutableStateFlow<ChatImportUiState>(ChatImportUiState.Idle)
    val importUiState: StateFlow<ChatImportUiState> = _importUiState.asStateFlow()

    val captureHealth: StateFlow<CaptureHealthEntity> = repository.observeCaptureHealth()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CaptureHealthEntity())

    val listenerStatus: StateFlow<ListenerStatus> = combine(
        _notificationAccessGranted,
        captureHealth
    ) { granted, health ->
        CaptureHealthLogic.resolveStatus(
            isPermissionGranted = granted,
            isListenerConnected = health.isListenerConnected
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        CaptureHealthLogic.resolveStatus(_notificationAccessGranted.value, false)
    )

    val groups: StateFlow<List<GroupEntity>> = repository.observeAllGroups()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val groupsWithMessages: StateFlow<List<GroupWithMessages>> = repository.observeGroupsWithMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val vaultItems: StateFlow<List<VaultItemEntity>> = repository.observeVaultItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val watchWords: StateFlow<List<WatchWordEntity>> = repository.observeWatchWords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cardsWithHistory: StateFlow<List<ScheduleCardWithHistory>> = repository.observeCardsWithHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val contextLinks: StateFlow<List<ContextLinkEntity>> = repository.observeContextLinks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val contextFeedback: StateFlow<List<ContextFeedbackEntity>> = repository.observeContextFeedback()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val trustedSenders: StateFlow<List<TrustedSenderEntity>> = repository.observeTrustedSenders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val localLearningSuggestions: StateFlow<LocalLearnedSuggestions> = combine(
        groupsWithMessages,
        watchWords,
        trustedSenders
    ) { groupList, words, senders ->
        LocalFeedbackLearner.suggestFromMessages(
            messages = groupList.flatMap { it.messages },
            existingWatchWords = words.map { it.word } + KeywordMatcher.STARTER_WORDS,
            existingTrustedSenders = senders
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        LocalLearnedSuggestions(emptyList(), emptyList())
    )

    private val _lastCardUndo = MutableStateFlow<CardActionUndoSnapshot?>(null)
    val lastCardUndo: StateFlow<CardActionUndoSnapshot?> = _lastCardUndo.asStateFlow()

    private var autoRebindAttemptedOnResume = false
    private var lastRetentionCleanupAtMillis = 0L
    private var lastAutoPhotoScanAtMillis = 0L

    fun refreshNotificationAccess() {
        val granted = checkNotificationAccess(getApplication())
        _notificationAccessGranted.value = granted
        refreshPostNotificationPermission()
        refreshOverlayPermission()
        refreshPhotoAccess()
        refreshWidgetPreferences()
        if (!granted) {
            autoRebindAttemptedOnResume = false
            viewModelScope.launch(Dispatchers.IO) {
                repository.recordPermissionRevoked()
            }
        } else if (!captureHealth.value.isListenerConnected && !autoRebindAttemptedOnResume) {
            autoRebindAttemptedOnResume = true
            tryRequestRebind()
        }
    }

    fun refreshPostNotificationPermission() {
        val app = getApplication<Application>()
        val granted = KeywordAlertNotifier.hasNotificationPermission(app)
        _postNotificationsGranted.value = granted
        if (granted) {
            KeywordAlertNotifier.ensureChannel(app)
        }
    }

    fun refreshOverlayPermission() {
        _overlayPermissionGranted.value = SidePanelPreferences.canDrawOverlays(getApplication())
    }

    fun refreshPhotoAccess() {
        _photoAccessLevel.value = MediaStorePhotoMatcher.getPhotoAccessLevel(getApplication())
    }

    fun refreshWidgetPreferences() {
        _widgetHideDetails.value = WidgetPreferences.isHideDetails(getApplication())
    }

    fun toggleWidgetHideDetails() {
        val app = getApplication<Application>()
        val nextHide = !WidgetPreferences.isHideDetails(app)
        WidgetPreferences.setHideDetails(app, nextHide)
        _widgetHideDetails.value = nextHide
        GroupChaosWidgetProvider.requestUpdate(app)
    }

    fun openPrivacyDialog() {
        _isFirstRunPrivacy.value = !OnboardingPreferences.hasCompletedOnboarding(getApplication())
        _showPrivacyDialog.value = true
    }

    fun dismissPrivacyDialog() {
        OnboardingPreferences.markOnboardingCompleted(getApplication())
        _showPrivacyDialog.value = false
        _isFirstRunPrivacy.value = false
    }

    fun scanAndMatchVaultPhotos() {
        val app = getApplication<Application>()
        val level = MediaStorePhotoMatcher.getPhotoAccessLevel(app)
        _photoAccessLevel.value = level
        if (level == PhotoAccessLevel.DENIED || _isScanningPhotos.value) return

        viewModelScope.launch {
            _isScanningPhotos.value = true
            try {
                withContext(Dispatchers.IO) {
                    val unmatched = repository.getUnmatchedPhotoVaultItems()
                    if (unmatched.isEmpty()) return@withContext
                    matchUnmatchedVaultPhotos(app, unmatched)
                }
            } finally {
                _isScanningPhotos.value = false
            }
        }
    }

    private fun maybeAutoScanVaultPhotos(nowMillis: Long = System.currentTimeMillis()) {
        if (nowMillis - lastAutoPhotoScanAtMillis < AUTO_PHOTO_SCAN_THROTTLE_MS) return
        val app = getApplication<Application>()
        val level = MediaStorePhotoMatcher.getPhotoAccessLevel(app)
        _photoAccessLevel.value = level
        if (level == PhotoAccessLevel.DENIED || _isScanningPhotos.value) return
        lastAutoPhotoScanAtMillis = nowMillis

        viewModelScope.launch {
            _isScanningPhotos.value = true
            try {
                withContext(Dispatchers.IO) {
                    val unmatched = repository.getUnmatchedPhotoVaultItems()
                    if (unmatched.isEmpty()) return@withContext
                    matchUnmatchedVaultPhotos(app, unmatched)
                }
            } finally {
                _isScanningPhotos.value = false
            }
        }
    }

    private suspend fun matchUnmatchedVaultPhotos(
        app: Application,
        unmatched: List<VaultItemEntity>
    ) {
        val minTs = unmatched.minOf { it.timestamp } - PhotoTimeMatcher.MAX_MATCH_WINDOW_MS
        val maxTs = unmatched.maxOf { it.timestamp } + PhotoTimeMatcher.MAX_MATCH_WINDOW_MS
        val candidates = MediaStorePhotoMatcher.queryCandidatesInRange(app, minTs, maxTs, limit = 120)
        if (candidates.isEmpty()) return

        for (item in unmatched) {
            val best = PhotoTimeMatcher.findBestMatch(item.timestamp, candidates) ?: continue
            val flags = OnDevicePhotoOcr.detectAcademicFlags(app, best.contentUri)
            repository.savePossiblePhotoMatch(
                vaultItemId = item.id,
                matchedUri = best.contentUri,
                matchedDisplayName = best.displayName,
                flags = flags
            )
        }
    }

    fun confirmPhotoMatch(vaultItemId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.confirmPhotoMatch(vaultItemId)
        }
    }

    fun dismissPhotoMatch(vaultItemId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.dismissPhotoMatch(vaultItemId)
        }
    }

    fun runTestPhotoCapture() {
        val app = getApplication<Application>()
        val level = MediaStorePhotoMatcher.getPhotoAccessLevel(app)
        _photoAccessLevel.value = level
        if (level == PhotoAccessLevel.DENIED) {
            _photoTestResult.value = PhotoTestCaptureResult(
                summaryTitle = "Photo access needed",
                detailMessage = "Allow photo access first so Group Chaos can search MediaStore.",
                matchFound = false
            )
            return
        }

        viewModelScope.launch {
            _isScanningPhotos.value = true
            try {
                val result = withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    val window15m = 15 * 60_000L
                    val candidates = MediaStorePhotoMatcher.queryCandidatesInRange(
                        context = app,
                        minTimestampMillis = now - window15m,
                        maxTimestampMillis = now + 60_000L,
                        limit = 40
                    )
                    val recentPhotoNotice = vaultItems.value
                        .firstOrNull { it.type == VaultItemType.PHOTO.name && abs(now - it.timestamp) <= window15m }

                    if (recentPhotoNotice != null) {
                        val matched = PhotoTimeMatcher.findBestMatch(recentPhotoNotice.timestamp, candidates)
                        if (matched != null) {
                            val flags = OnDevicePhotoOcr.detectAcademicFlags(app, matched.contentUri)
                            if (recentPhotoNotice.matchStatus == null) {
                                repository.savePossiblePhotoMatch(
                                    vaultItemId = recentPhotoNotice.id,
                                    matchedUri = matched.contentUri,
                                    matchedDisplayName = matched.displayName,
                                    flags = flags
                                )
                            }
                            val deltaSec = abs(matched.timestampMillis - recentPhotoNotice.timestamp) / 1000L
                            PhotoTestCaptureResult(
                                summaryTitle = "Match found: ${matched.displayName}",
                                detailMessage = "Matched ${recentPhotoNotice.groupName} notice within ${deltaSec}s (${matched.folderPath.ifBlank { "Device photos" }}).",
                                matchFound = true,
                                matchedUri = matched.contentUri,
                                ocrFlags = flags
                            )
                        } else {
                            PhotoTestCaptureResult(
                                summaryTitle = "Photo notice captured, image file not found",
                                detailMessage = "Received Photo notice in ${recentPhotoNotice.groupName}, but no saved image within 5 min was visible in MediaStore. Check WhatsApp auto-download & media visibility (or Selected photos access).",
                                matchFound = false
                            )
                        }
                    } else {
                        val recentCandidate = candidates.firstOrNull()
                        if (recentCandidate != null) {
                            PhotoTestCaptureResult(
                                summaryTitle = "Image found, no Photo notification yet",
                                detailMessage = "Found ${recentCandidate.displayName} in MediaStore, but no recent Photo notice was captured from a watched group.",
                                matchFound = false,
                                matchedUri = recentCandidate.contentUri
                            )
                        } else {
                            PhotoTestCaptureResult(
                                summaryTitle = "Nothing captured yet",
                                detailMessage = "No recent WhatsApp Photo notification or MediaStore image found in the last 15 minutes.",
                                matchFound = false
                            )
                        }
                    }
                }
                _photoTestResult.value = result
            } finally {
                _isScanningPhotos.value = false
            }
        }
    }

    fun clearTestPhotoResult() {
        _photoTestResult.value = null
    }

    fun startSidePanel() {
        val app = getApplication<Application>()
        if (!SidePanelPreferences.canDrawOverlays(app)) {
            _statusBanner.value = "Allow Display over other apps first to show the floating tab."
            return
        }
        FloatingSidePanelService.start(app)
    }

    fun restoreSidePanelTab() {
        FloatingSidePanelService.restoreTab(getApplication())
    }

    fun stopSidePanel() {
        FloatingSidePanelService.stop(getApplication())
    }

    fun requestListenerRebind() {
        val granted = checkNotificationAccess(getApplication())
        _notificationAccessGranted.value = granted
        if (!granted) {
            _statusBanner.value = "Turn on notification access first, then reconnect."
            return
        }
        val requested = tryRequestRebind()
        _statusBanner.value = if (requested) {
            "Reconnect requested. If it stays disconnected on Vivo, check battery and autostart settings below."
        } else {
            "Could not request reconnect automatically. Toggle Notification Access off and back on, or check Vivo settings below."
        }
    }

    private fun tryRequestRebind(): Boolean {
        val app = getApplication<Application>()
        return runCatching {
            NotificationListenerService.requestRebind(
                ComponentName(app, WhatsAppNotificationListener::class.java)
            )
        }.isSuccess
    }

    fun showStatusMessage(message: String) {
        _statusBanner.value = message
    }

    fun setThemeMode(mode: ThemeMode) {
        ThemePreferences.setMode(getApplication(), mode)
        _themeMode.value = mode
    }

    fun setGroupWatched(groupId: Long, watched: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setGroupWatched(groupId, watched)
        }
    }

    fun updateGroupSubject(groupId: Long, subject: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updateGroupSubject(groupId, subject)
        }
    }

    fun runRetentionCleanup() {
        val now = System.currentTimeMillis()
        if (now - lastRetentionCleanupAtMillis >= RETENTION_THROTTLE_MS) {
            lastRetentionCleanupAtMillis = now
            viewModelScope.launch(Dispatchers.IO) {
                repository.deleteExpiredMessages()
            }
        }
        maybeAutoScanVaultPhotos(now)
    }

    fun deleteVaultItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteVaultItem(id)
        }
    }

    fun addWatchWord(rawWord: String, onResult: (WatchWordWriteResult) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.addWatchWord(rawWord)
            }
            onResult(result)
        }
    }

    fun updateWatchWord(id: Long, rawWord: String, onResult: (WatchWordWriteResult) -> Unit) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.updateWatchWord(id, rawWord)
            }
            onResult(result)
        }
    }

    fun setWatchWordEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.setWatchWordEnabled(id, enabled)
        }
    }

    fun deleteWatchWord(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteWatchWord(id)
        }
    }

    fun restoreStarterWatchWords() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.restoreStarterWatchWords()
        }
    }

    fun confirmCard(cardId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.confirmCard(cardId)?.let { _lastCardUndo.value = it }
        }
    }

    fun editCard(
        cardId: Long,
        newType: CardType,
        newTitle: String,
        newDate: String?,
        newTime: String?,
        newVenue: String?,
        newStatus: CardStatus
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.editCard(cardId, newType, newTitle, newDate, newTime, newVenue, newStatus)
                ?.let { _lastCardUndo.value = it }
        }
    }

    fun mergeCards(sourceCardId: Long, targetCardId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.mergeCards(sourceCardId, targetCardId)?.let { _lastCardUndo.value = it }
        }
    }

    fun dismissCard(cardId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.dismissCard(cardId)?.let { _lastCardUndo.value = it }
        }
    }

    fun toggleDeadlineCompleted(cardId: Long, completed: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleDeadlineCompleted(cardId, completed)?.let { _lastCardUndo.value = it }
        }
    }

    fun recordCalendarLaunch(card: ScheduleCardEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.recordCalendarLaunch(card)
        }
    }

    fun acknowledgeCalendarWarning(cardId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.acknowledgeCalendarOutdated(cardId)
        }
    }

    fun undoLastCardAction() {
        val pending = _lastCardUndo.value ?: return
        _lastCardUndo.value = null
        viewModelScope.launch(Dispatchers.IO) {
            repository.undoCardAction(pending)
        }
    }

    fun dismissCardUndo() {
        _lastCardUndo.value = null
    }

    fun submitContextFeedback(cardId: Long, isCorrect: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.submitContextLinkFeedback(cardId = cardId, isCorrect = isCorrect)
        }
    }

    fun deleteContextFeedback(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteContextFeedback(id)
        }
    }

    fun clearAllContextFeedback() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearAllContextFeedback()
        }
    }

    fun approveSuggestedWatchWord(word: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                repository.addWatchWord(word)
            }
            if (result == WatchWordWriteResult.ADDED) {
                _statusBanner.value = "Added \"$word\" to your watch words."
            }
        }
    }

    fun approveTrustedSender(candidate: TrustedSenderCandidate) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                repository.approveTrustedSender(
                    groupId = candidate.groupId,
                    groupName = candidate.groupName,
                    senderName = candidate.senderName
                )
            }
            if (saved != null) {
                _statusBanner.value = "Trusted ${saved.senderName} in ${saved.groupName}."
            }
        }
    }

    fun deleteTrustedSender(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteTrustedSender(id)
        }
    }

    fun resetTrustedSenders() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.resetTrustedSenders()
        }
    }

    fun deleteAllData() {
        FloatingSidePanelService.stop(getApplication())
        LocalCrashReport.clear(getApplication())
        CommunityKeywords.clear(getApplication())
        _lastCardUndo.value = null
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteAllData()
            _statusBanner.value =
                "All saved groups, messages, schedule & deadline cards, context links & feedback, vault entries, watch words, and capture timestamps were deleted."
        }
    }

    fun exportBackupToUri(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val settings = BackupSettingsSnapshot(
                        themeModeKey = _themeMode.value.storageKey,
                        widgetHideDetails = _widgetHideDetails.value,
                        communityKeywordsEnabled = CommunityKeywords.enabled(app)
                    )
                    val snapshot = repository.exportBackup(settings = settings)
                    val json = LocalBackupCodec.encodeToJson(snapshot)
                    val stream = app.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Could not open backup destination.")
                    stream.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    snapshot
                }
            }
            outcome.onSuccess { snapshot ->
                _statusBanner.value =
                    "Private backup exported (${snapshot.scheduleCards.size} cards, ${snapshot.vaultItems.size} vault items, ${snapshot.groups.size} groups). Keep this file private."
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Could not export backup file."
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = app.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not open selected backup file.")
                    val rawJson = stream.bufferedReader(Charsets.UTF_8).use { reader ->
                        val limit = LocalBackupCodec.MAX_BACKUP_JSON_CHARS
                        val buf = CharArray(8192)
                        val sb = StringBuilder()
                        while (true) {
                            val read = reader.read(buf)
                            if (read < 0) break
                            if (sb.length + read > limit) {
                                throw IllegalArgumentException("Backup file exceeds maximum allowed size.")
                            }
                            sb.append(buf, 0, read)
                        }
                        sb.toString()
                    }
                    val decoded = LocalBackupCodec.decodeFromJson(rawJson)
                    val summary = repository.restoreBackup(decoded)
                    val restoredTheme = ThemeMode.fromStorageKey(decoded.settings.themeModeKey)
                    ThemePreferences.setMode(app, restoredTheme)
                    WidgetPreferences.setHideDetails(app, decoded.settings.widgetHideDetails)
                    CommunityKeywords.setEnabled(app, decoded.settings.communityKeywordsEnabled)
                    GroupChaosWidgetProvider.requestUpdate(app)
                    Triple(decoded, restoredTheme, summary)
                }
            }
            outcome.onSuccess { (decoded, restoredTheme, summary) ->
                _themeMode.value = restoredTheme
                _widgetHideDetails.value = decoded.settings.widgetHideDetails
                _statusBanner.value =
                    "Restored ${summary.cardsRestored} cards, ${summary.vaultItemsRestored} vault items, ${summary.groupsRestored} groups, and settings."
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Could not restore backup file."
            }
        }
    }

    fun prepareChatImport(uri: Uri) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            val (displayName, mimeType) = withContext(Dispatchers.IO) {
                val queriedName = runCatching {
                    app.contentResolver.query(
                        uri,
                        arrayOf(OpenableColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
                }.getOrNull()
                val resolvedName = queriedName ?: uri.lastPathSegment?.substringAfterLast('/')
                val mime = runCatching { app.contentResolver.getType(uri) }.getOrNull()
                resolvedName to mime
            }
            val suggestedName = WhatsAppExportParser.extractSuggestedGroupName(displayName)
            val watched = groups.value.filter { it.isWatched }
            val matchedGroupId = findSuggestedGroupId(suggestedName, watched)
            _importUiState.value = ChatImportUiState.PendingConfirmation(
                uri = uri,
                displayName = displayName,
                mimeType = mimeType,
                suggestedGroupName = suggestedName,
                preselectedGroupId = matchedGroupId
            )
        }
    }

    fun confirmChatImport(targetGroupId: Long) {
        val pending = _importUiState.value as? ChatImportUiState.PendingConfirmation ?: return
        val targetGroup = groups.value.firstOrNull { it.id == targetGroupId && it.isWatched } ?: run {
            _importUiState.value = ChatImportUiState.Failed("Selected group is not watched.")
            return
        }

        _importUiState.value = ChatImportUiState.Importing(targetGroup.groupName)
        val app = getApplication<Application>()
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = app.contentResolver.openInputStream(pending.uri)
                        ?: throw UnsupportedExportException("Could not open the selected file.")
                    val parsedLines = stream.use { input ->
                        ChatExportStreamReader.parseStream(
                            inputStream = input,
                            displayName = pending.displayName,
                            mimeType = pending.mimeType
                        )
                    }
                    val summary = repository.importChatLines(
                        groupId = targetGroup.id,
                        lines = parsedLines
                    )
                    summary to parsedLines.size
                }
            }
            outcome.onSuccess { (summary, total72h) ->
                _importUiState.value = ChatImportUiState.Completed(
                    groupId = targetGroup.id,
                    groupName = targetGroup.groupName,
                    summary = summary,
                    candidateLinesIn72h = total72h
                )
            }.onFailure { err ->
                val message = when (err) {
                    is ImportSizeLimitException -> err.message ?: "Export exceeds 25 MB safety limit."
                    is UnsupportedExportException -> err.message ?: "Unsupported chat export format."
                    else -> "Could not read this export file."
                }
                _importUiState.value = ChatImportUiState.Failed(message)
            }
        }
    }

    fun dismissImportDialog() {
        _importUiState.value = ChatImportUiState.Idle
    }

    private fun findSuggestedGroupId(
        suggestedName: String?,
        watchedGroups: List<GroupEntity>
    ): Long? {
        if (suggestedName.isNullOrBlank() || watchedGroups.isEmpty()) return null
        val normalizedSuggested = suggestedName.trim().lowercase()
        val exact = watchedGroups.firstOrNull { it.groupName.trim().lowercase() == normalizedSuggested }
        if (exact != null) return exact.id
        return watchedGroups
            .filter {
                val g = it.groupName.trim().lowercase()
                g.contains(normalizedSuggested) || normalizedSuggested.contains(g)
            }
            .singleOrNull()
            ?.id
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    companion object {
        private const val RETENTION_THROTTLE_MS = 15 * 60_000L
        private const val AUTO_PHOTO_SCAN_THROTTLE_MS = 2 * 60_000L

        fun checkNotificationAccess(application: Application): Boolean {
            return NotificationManagerCompat
                .getEnabledListenerPackages(application)
                .contains(application.packageName)
        }
    }
}
