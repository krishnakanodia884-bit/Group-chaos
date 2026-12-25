package com.groupchaos.app.overlay

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.groupchaos.app.BuildConfig
import com.groupchaos.app.GroupChaosApp
import com.groupchaos.app.MainActivity
import com.groupchaos.app.R
import com.groupchaos.app.alerts.KeywordAlertNotifier
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.ui.theme.GroupChaosTheme
import com.groupchaos.app.ui.theme.ThemeMode
import com.groupchaos.app.ui.theme.ThemePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Foreground overlay service providing a draggable circular light-green floating button
 * with the app logo and a compact pre-laid-out expandable window for instant opening.
 * Keeps WhatsApp keyboard/typing untouched, never reads screen contents, and clears
 * content whenever the screen locks.
 */
class FloatingSidePanelService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _snapshotFlow = MutableStateFlow(SidePanelUiSnapshot())
    private val snapshotFlow: StateFlow<SidePanelUiSnapshot> = _snapshotFlow.asStateFlow()
    private val panelSizeFlow = MutableStateFlow(SidePanelSizeDp(248, 200))
    private val isAnchoredRightFlow = MutableStateFlow(true)
    private val lockActiveFlow = MutableStateFlow(false)

    private var dragWidthFloat: Float = 248f
    private var dragHeightFloat: Float = 200f

    private var windowManager: WindowManager? = null
    private var keyguardManager: KeyguardManager? = null
    private var powerManager: PowerManager? = null

    private var edgeBubbleView: FrameLayout? = null
    private var edgeBubbleCircleView: FrameLayout? = null
    private var edgeBubbleParams: WindowManager.LayoutParams? = null
    private var edgeSnapAnimator: ValueAnimator? = null
    private var autoTuckJob: Job? = null
    private var isBubbleTucked: Boolean = false
    private var isDraggingBubble: Boolean = false
    private var pendingRightUntuckLayout: Boolean = false

    private var expandedContainer: OutsideTouchFrameLayout? = null
    private var expandedComposeView: ComposeView? = null
    private var expandedParams: WindowManager.LayoutParams? = null
    private var expandedLifecycleOwner: OverlayLifecycleOwner? = null

    private var currentEdgeSide: EdgeSide = EdgeSide.RIGHT
    private var currentYOffsetPx: Int = 240
    private var isExpanded: Boolean = false
    private var receiverRegistered: Boolean = false

    private val screenLockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF,
                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> syncVisibilityWithLockState()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
        keyguardManager = getSystemService(KEYGUARD_SERVICE) as? KeyguardManager
        powerManager = getSystemService(POWER_SERVICE) as? PowerManager

        currentEdgeSide = SidePanelPreferences.getEdgeSide(this)
        currentYOffsetPx = SidePanelPreferences.getYOffsetPx(this, dpToPx(180))
        isAnchoredRightFlow.value = (currentEdgeSide == EdgeSide.RIGHT)

        val initialSize = SidePanelPreferences.getPanelSizeDp(
            context = this,
            screenWidthDp = currentScreenWidthDp(),
            screenHeightDp = currentScreenHeightDp()
        )
        panelSizeFlow.value = initialSize
        dragWidthFloat = initialSize.widthDp.toFloat()
        dragHeightFloat = initialSize.bodyHeightDp.toFloat()

        ensureForegroundChannel()
        registerScreenLockReceiver()

        val repository = (application as GroupChaosApp).repository
        serviceScope.launch {
            lockActiveFlow.collectLatest { locked ->
                if (!locked) {
                    repository.observeSidePanelSnapshot().collect { snapshot ->
                        _snapshotFlow.value = snapshot
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureForegroundChannel()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            ONGOING_NOTIFICATION_ID,
            buildOngoingNotification(),
            fgsType
        )

        if (intent?.action == ACTION_STOP || !SidePanelPreferences.canDrawOverlays(this)) {
            shutdownPanelAndStopSelf()
            return START_NOT_STICKY
        }

        SidePanelStateHolder.setRunning(true)
        SidePanelStateHolder.setTabHidden(false)
        ensureFloatingBubbleAttached()
        ensureExpandedPanelPrewarmed()
        syncVisibilityWithLockState()
        return START_STICKY
    }

    override fun onDestroy() {
        SidePanelStateHolder.setRunning(false)
        cancelAutoTuck()
        edgeSnapAnimator?.cancel()
        edgeSnapAnimator = null
        unregisterScreenLockReceiver()
        removeAllOverlayViews()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun shutdownPanelAndStopSelf() {
        SidePanelStateHolder.setRunning(false)
        cancelAutoTuck()
        edgeSnapAnimator?.cancel()
        edgeSnapAnimator = null
        removeAllOverlayViews()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureFloatingBubbleAttached() {
        if (edgeBubbleView != null) return
        val wm = windowManager ?: return

        val bubbleSizePx = dpToPx(BUBBLE_SIZE_DP)
        val edgeMarginPx = dpToPx(EDGE_MARGIN_DP)
        val peekWidthPx = dpToPx(TUCKED_PEEK_DP)
        val screenWidth = currentScreenWidthPx()
        val screenHeight = currentScreenHeightPx()

        currentYOffsetPx = SidePanelGeometry.clampY(
            rawY = currentYOffsetPx,
            tabHeight = bubbleSizePx,
            screenHeight = screenHeight,
            minTopMargin = dpToPx(36),
            minBottomMargin = dpToPx(56)
        )

        val circleDrawable = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#DCFCE7"), Color.parseColor("#BBF7D0"))
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke(dpToPx(2), Color.parseColor("#22C55E"))
        }

        val container = FrameLayout(this).apply {
            clipChildren = true
            clipToPadding = true
        }

        val circleContainer = FrameLayout(this).apply {
            background = circleDrawable
            elevation = dpToPx(4).toFloat()
        }

        val logoView = ImageView(this).apply {
            setImageResource(R.drawable.ic_floating_logo)
            contentDescription = "Open Group Chaos updates"
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val logoParams = FrameLayout.LayoutParams(dpToPx(30), dpToPx(30)).apply {
            gravity = Gravity.CENTER
        }
        circleContainer.addView(logoView, logoParams)
        container.addView(
            circleContainer,
            FrameLayout.LayoutParams(bubbleSizePx, bubbleSizePx).apply {
                gravity = Gravity.TOP or Gravity.START
            }
        )

        container.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            val width = right - left
            if (pendingRightUntuckLayout && width >= bubbleSizePx) {
                pendingRightUntuckLayout = false
                circleContainer.translationX = SidePanelGeometry.resolveWidenedChildTranslationX(
                    edgeSide = EdgeSide.RIGHT,
                    bubbleSizePx = bubbleSizePx,
                    peekWidthPx = peekWidthPx
                )
            }
        }

        val startX = SidePanelGeometry.untuckedBubbleX(
            edgeSide = currentEdgeSide,
            screenWidth = screenWidth,
            bubbleSizePx = bubbleSizePx,
            edgeMarginPx = edgeMarginPx
        )

        val params = WindowManager.LayoutParams(
            bubbleSizePx,
            bubbleSizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = startX
            y = currentYOffsetPx
        }

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop.toFloat()
        var downRawX = 0f
        var downRawY = 0f
        var startEffectiveX = startX
        var startParamY = 0
        var touchStartedTucked = false
        var dragging = false

        container.setOnTouchListener { _, event ->
            val lp = edgeBubbleParams ?: return@setOnTouchListener false
            val wManager = windowManager ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    cancelAutoTuck()
                    edgeSnapAnimator?.cancel()
                    touchStartedTucked = isBubbleTucked
                    dragging = false
                    isDraggingBubble = false
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startParamY = lp.y

                    val curWidth = currentScreenWidthPx()
                    if (touchStartedTucked) {
                        isBubbleTucked = false
                        startEffectiveX = SidePanelGeometry.tuckedEffectiveX(
                            edgeSide = currentEdgeSide,
                            screenWidth = curWidth,
                            bubbleSizePx = bubbleSizePx,
                            peekWidthPx = peekWidthPx
                        )
                        lp.width = bubbleSizePx
                        if (currentEdgeSide == EdgeSide.LEFT) {
                            pendingRightUntuckLayout = false
                            lp.x = 0
                            circleContainer.translationX =
                                SidePanelGeometry.resolveWidenedChildTranslationX(
                                    edgeSide = EdgeSide.LEFT,
                                    bubbleSizePx = bubbleSizePx,
                                    peekWidthPx = peekWidthPx
                                )
                        } else {
                            pendingRightUntuckLayout = true
                            lp.x = (curWidth - bubbleSizePx).coerceAtLeast(0)
                        }
                        safeRun { wManager.updateViewLayout(container, lp) }
                    } else {
                        pendingRightUntuckLayout = false
                        startEffectiveX = currentEffectiveX(lp, circleContainer)
                    }

                    circleContainer.animate().scaleX(1.06f).scaleY(1.06f).setDuration(70).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (!dragging && !SidePanelGeometry.isTapGesture(dx, dy, touchSlop)) {
                        dragging = true
                        isDraggingBubble = true
                    }
                    if (dragging) {
                        pendingRightUntuckLayout = false
                        val curWidth = currentScreenWidthPx()
                        val placement = SidePanelGeometry.resolveEffectiveBubblePlacement(
                            effectiveX = startEffectiveX + dx.roundToInt(),
                            screenWidth = curWidth,
                            bubbleSizePx = bubbleSizePx,
                            peekWidthPx = peekWidthPx
                        )
                        lp.width = bubbleSizePx
                        lp.x = placement.windowX
                        lp.y = SidePanelGeometry.clampY(
                            rawY = startParamY + dy.roundToInt(),
                            tabHeight = bubbleSizePx,
                            screenHeight = currentScreenHeightPx(),
                            minTopMargin = dpToPx(24),
                            minBottomMargin = dpToPx(48)
                        )
                        circleContainer.translationX = placement.childTranslationX
                        circleContainer.alpha = 1f - placement.tuckProgress * (1f - TUCKED_ALPHA)
                        safeRun { wManager.updateViewLayout(container, lp) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    circleContainer.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                    isDraggingBubble = false
                    pendingRightUntuckLayout = false
                    if (!dragging) {
                        expandPanel()
                    } else {
                        val curWidth = currentScreenWidthPx()
                        val releasedEffX = startEffectiveX + (event.rawX - downRawX).roundToInt()
                        val clamped = SidePanelGeometry.resolveEffectiveBubblePlacement(
                            effectiveX = releasedEffX,
                            screenWidth = curWidth,
                            bubbleSizePx = bubbleSizePx,
                            peekWidthPx = peekWidthPx
                        )
                        val centerX =
                            clamped.windowX + clamped.childTranslationX.roundToInt() + bubbleSizePx / 2
                        val snappedSide = SidePanelGeometry.resolveSnapEdge(centerX, curWidth)
                        currentEdgeSide = snappedSide
                        isAnchoredRightFlow.value = (snappedSide == EdgeSide.RIGHT)
                        currentYOffsetPx = lp.y
                        SidePanelPreferences.savePosition(this, snappedSide, currentYOffsetPx)

                        val fromEffX = currentEffectiveX(lp, circleContainer)
                        if (SidePanelGeometry.shouldStayTuckedOnRelease(
                                wasTucked = touchStartedTucked,
                                effectiveX = releasedEffX,
                                screenWidth = curWidth,
                                bubbleSizePx = bubbleSizePx,
                                peekWidthPx = peekWidthPx
                            )
                        ) {
                            animateBubbleToTucked(snappedSide, fromEffX)
                        } else {
                            animateBubbleToUntucked(snappedSide, fromEffX)
                            scheduleAutoTuck()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    circleContainer.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                    isDraggingBubble = false
                    pendingRightUntuckLayout = false
                    dragging = false
                    val fromEffX = currentEffectiveX(lp, circleContainer)
                    if (touchStartedTucked) {
                        animateBubbleToTucked(currentEdgeSide, fromEffX)
                    } else {
                        animateBubbleToUntucked(currentEdgeSide, fromEffX)
                        scheduleAutoTuck()
                    }
                    true
                }
                else -> false
            }
        }

        val added = runCatching {
            wm.addView(container, params)
        }.isSuccess

        if (added) {
            edgeBubbleView = container
            edgeBubbleCircleView = circleContainer
            edgeBubbleParams = params
            isBubbleTucked = false
            if (isScreenLocked()) {
                container.visibility = View.GONE
            } else {
                scheduleAutoTuck()
            }
        } else if (BuildConfig.DEBUG) {
            Log.e(TAG, "Could not attach floating circular button")
        }
    }

    private fun currentEffectiveX(
        lp: WindowManager.LayoutParams,
        circleContainer: View
    ): Int = lp.x + circleContainer.translationX.roundToInt()

    private fun scheduleAutoTuck() {
        cancelAutoTuck()
        if (isExpanded || isBubbleTucked || isDraggingBubble || isScreenLocked()) return
        if (edgeBubbleView == null || edgeBubbleView?.visibility != View.VISIBLE) return
        autoTuckJob = serviceScope.launch {
            delay(AUTO_TUCK_DELAY_MS)
            if (!isExpanded && !isBubbleTucked && !isDraggingBubble && !isScreenLocked()) {
                val lp = edgeBubbleParams ?: return@launch
                val circle = edgeBubbleCircleView ?: return@launch
                animateBubbleToTucked(currentEdgeSide, currentEffectiveX(lp, circle))
            }
        }
    }

    private fun cancelAutoTuck() {
        autoTuckJob?.cancel()
        autoTuckJob = null
    }

    private fun animateBubbleToUntucked(edgeSide: EdgeSide, fromEffectiveX: Int) {
        val container = edgeBubbleView ?: return
        val circle = edgeBubbleCircleView ?: return
        val lp = edgeBubbleParams ?: return
        val bubbleSizePx = dpToPx(BUBBLE_SIZE_DP)
        val peekWidthPx = dpToPx(TUCKED_PEEK_DP)
        val edgeMarginPx = dpToPx(EDGE_MARGIN_DP)
        val screenWidth = currentScreenWidthPx()

        isBubbleTucked = false
        pendingRightUntuckLayout = false
        val targetX = SidePanelGeometry.untuckedBubbleX(
            edgeSide = edgeSide,
            screenWidth = screenWidth,
            bubbleSizePx = bubbleSizePx,
            edgeMarginPx = edgeMarginPx
        )
        animateEffectiveBubble(
            container = container,
            circle = circle,
            lp = lp,
            fromEffectiveX = fromEffectiveX,
            toEffectiveX = targetX,
            screenWidth = screenWidth,
            bubbleSizePx = bubbleSizePx,
            peekWidthPx = peekWidthPx,
            durationMs = 170L,
            onFinish = {
                if (isScreenLocked() || edgeBubbleView == null) return@animateEffectiveBubble
                lp.width = bubbleSizePx
                lp.x = targetX
                circle.translationX = 0f
                circle.alpha = 1f
                safeRun { windowManager?.updateViewLayout(container, lp) }
            }
        )
    }

    private fun animateBubbleToTucked(edgeSide: EdgeSide, fromEffectiveX: Int) {
        val container = edgeBubbleView ?: return
        val circle = edgeBubbleCircleView ?: return
        val lp = edgeBubbleParams ?: return
        val bubbleSizePx = dpToPx(BUBBLE_SIZE_DP)
        val peekWidthPx = dpToPx(TUCKED_PEEK_DP)
        val screenWidth = currentScreenWidthPx()

        val targetEffectiveX = SidePanelGeometry.tuckedEffectiveX(
            edgeSide = edgeSide,
            screenWidth = screenWidth,
            bubbleSizePx = bubbleSizePx,
            peekWidthPx = peekWidthPx
        )
        animateEffectiveBubble(
            container = container,
            circle = circle,
            lp = lp,
            fromEffectiveX = fromEffectiveX,
            toEffectiveX = targetEffectiveX,
            screenWidth = screenWidth,
            bubbleSizePx = bubbleSizePx,
            peekWidthPx = peekWidthPx,
            durationMs = 210L,
            onFinish = {
                if (isExpanded || isDraggingBubble || isScreenLocked()) return@animateEffectiveBubble
                val tuckedFrame = SidePanelGeometry.resolveTuckedBubbleFrame(
                    edgeSide = edgeSide,
                    screenWidth = currentScreenWidthPx(),
                    bubbleSizePx = bubbleSizePx,
                    peekWidthPx = peekWidthPx
                )
                isBubbleTucked = true
                pendingRightUntuckLayout = false
                lp.width = tuckedFrame.windowWidth
                lp.x = tuckedFrame.windowX
                circle.translationX = tuckedFrame.childTranslationX
                circle.alpha = TUCKED_ALPHA
                safeRun { windowManager?.updateViewLayout(container, lp) }
            }
        )
    }

    private fun animateEffectiveBubble(
        container: FrameLayout,
        circle: View,
        lp: WindowManager.LayoutParams,
        fromEffectiveX: Int,
        toEffectiveX: Int,
        screenWidth: Int,
        bubbleSizePx: Int,
        peekWidthPx: Int,
        durationMs: Long,
        onFinish: () -> Unit
    ) {
        edgeSnapAnimator?.cancel()
        if (fromEffectiveX == toEffectiveX) {
            onFinish()
            return
        }
        var cancelled = false
        val animator = ValueAnimator.ofInt(fromEffectiveX, toEffectiveX).apply {
            duration = durationMs
            interpolator = DecelerateInterpolator(1.8f)
            addUpdateListener { anim ->
                if (isScreenLocked() || edgeBubbleView == null) {
                    anim.cancel()
                    return@addUpdateListener
                }
                val curEff = anim.animatedValue as Int
                val place = SidePanelGeometry.resolveEffectiveBubblePlacement(
                    effectiveX = curEff,
                    screenWidth = screenWidth,
                    bubbleSizePx = bubbleSizePx,
                    peekWidthPx = peekWidthPx
                )
                lp.width = bubbleSizePx
                lp.x = place.windowX
                circle.translationX = place.childTranslationX
                circle.alpha = 1f - place.tuckProgress * (1f - TUCKED_ALPHA)
                safeRun { windowManager?.updateViewLayout(container, lp) }
            }
            addListener(
                object : AnimatorListenerAdapter() {
                    override fun onAnimationCancel(animation: Animator) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (!cancelled) {
                            onFinish()
                        }
                    }
                }
            )
        }
        edgeSnapAnimator = animator
        animator.start()
    }

    /**
     * Keeps the compact ComposeView pre-composed & pre-measured in an INVISIBLE non-touchable
     * WindowManager layer while unlocked, so opening flips INVISIBLE -> VISIBLE in <16ms.
     * Clears content & uses View.GONE whenever locked so zero text exists on the lock screen.
     */
    private fun ensureExpandedPanelPrewarmed() {
        if (expandedContainer != null) return
        val wm = windowManager ?: return

        val owner = OverlayLifecycleOwner().apply { performResume() }
        val wrapper = OutsideTouchFrameLayout(this) {
            collapseExpandedPanel()
        }.apply {
            visibility = if (isScreenLocked()) View.GONE else View.INVISIBLE
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
        }

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent {
                val snapshot by snapshotFlow.collectAsState()
                val panelSize by panelSizeFlow.collectAsState()
                val isAnchoredRight by isAnchoredRightFlow.collectAsState()
                val locked by lockActiveFlow.collectAsState()
                val themeMode by ThemePreferences.observeMode(this@FloatingSidePanelService).collectAsState()
                val darkTheme = ThemePreferences.resolveDarkTheme(themeMode, isSystemInDarkTheme())
                val activePresetLabel = resolveActivePresetLabel(
                    current = panelSize,
                    screenWidthDp = currentScreenWidthDp(),
                    screenHeightDp = currentScreenHeightDp()
                )
                GroupChaosTheme(
                    darkTheme = darkTheme,
                    dynamicColor = themeMode == ThemeMode.SYSTEM
                ) {
                    if (!locked) {
                        SidePanelContent(
                            snapshot = snapshot,
                            panelWidthDp = panelSize.widthDp,
                            bodyHeightDp = panelSize.bodyHeightDp,
                            isAnchoredRight = isAnchoredRight,
                            isDarkSurface = darkTheme,
                            activePresetLabel = activePresetLabel,
                            onCyclePreset = { cyclePanelPreset() },
                            onDragResizeDelta = { dw, dh -> handleDragResizeDelta(dw, dh) },
                            onDragResizeFinish = { handleDragResizeFinish() },
                            onOpenCardInApp = { cardType ->
                                launchAppFromPanel(
                                    targetTab = if (cardType == CardType.DEADLINE) {
                                        MainActivity.TAB_DEADLINES
                                    } else {
                                        MainActivity.TAB_TODAY
                                    }
                                )
                            },
                            onOpenTodayCardsInApp = {
                                launchAppFromPanel(targetTab = MainActivity.TAB_TODAY)
                            },
                            onOpenGroupInApp = { groupId ->
                                launchAppFromPanel(
                                    targetTab = MainActivity.TAB_MESSAGES,
                                    targetGroupId = groupId
                                )
                            },
                            onOpenGroupsTabInApp = {
                                launchAppFromPanel(targetTab = MainActivity.TAB_GROUPS)
                            },
                            onOpenMessagesTabInApp = {
                                launchAppFromPanel(targetTab = MainActivity.TAB_MESSAGES)
                            },
                            onTurnOffPanel = {
                                shutdownPanelAndStopSelf()
                            },
                            onMinimizePanel = {
                                collapseExpandedPanel()
                            }
                        )
                    } else {
                        Box(modifier = Modifier.size(0.dp))
                    }
                }
            }
        }
        wrapper.addView(
            composeView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            COLLAPSED_PANEL_FLAGS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or if (currentEdgeSide == EdgeSide.RIGHT) Gravity.END else Gravity.START
            x = dpToPx(8)
            y = dpToPx(48)
        }

        val added = runCatching { wm.addView(wrapper, params) }.isSuccess
        if (added) {
            expandedContainer = wrapper
            expandedComposeView = composeView
            expandedParams = params
            expandedLifecycleOwner = owner
        } else {
            owner.performDestroy()
            if (BuildConfig.DEBUG) {
                Log.e(TAG, "Could not pre-warm floating compact panel")
            }
        }
    }

    private fun cyclePanelPreset() {
        if (isScreenLocked()) return
        val screenW = currentScreenWidthDp()
        val screenH = currentScreenHeightDp()
        val nextPreset = SidePanelGeometry.nextPresetForSize(
            current = panelSizeFlow.value,
            screenWidthDp = screenW,
            screenHeightDp = screenH
        )
        val newSize = SidePanelGeometry.presetSize(
            preset = nextPreset,
            screenWidthDp = screenW,
            screenHeightDp = screenH
        )
        panelSizeFlow.value = newSize
        dragWidthFloat = newSize.widthDp.toFloat()
        dragHeightFloat = newSize.bodyHeightDp.toFloat()
        SidePanelPreferences.savePanelSizeDp(this, newSize)
        reclampExpandedPanelPosition(newSize.bodyHeightDp)
    }

    private fun handleDragResizeDelta(dw: Float, dh: Float) {
        if (isScreenLocked()) return
        val screenW = currentScreenWidthDp()
        val screenH = currentScreenHeightDp()
        val minW = 210f
        val maxW = (screenW - 16).coerceAtLeast(240).toFloat()
        val minH = 120f
        val maxH = (screenH * 0.62f).toInt().coerceAtLeast(200).toFloat()

        dragWidthFloat = (dragWidthFloat + dw).coerceIn(minW, maxW)
        dragHeightFloat = (dragHeightFloat + dh).coerceIn(minH, maxH)

        val clamped = SidePanelGeometry.clampPanelSize(
            widthDp = dragWidthFloat.roundToInt(),
            bodyHeightDp = dragHeightFloat.roundToInt(),
            screenWidthDp = screenW,
            screenHeightDp = screenH
        )
        if (clamped != panelSizeFlow.value) {
            panelSizeFlow.value = clamped
        }
    }

    private fun handleDragResizeFinish() {
        if (isScreenLocked()) return
        val screenW = currentScreenWidthDp()
        val screenH = currentScreenHeightDp()
        val clamped = SidePanelGeometry.clampPanelSize(
            widthDp = panelSizeFlow.value.widthDp,
            bodyHeightDp = panelSizeFlow.value.bodyHeightDp,
            screenWidthDp = screenW,
            screenHeightDp = screenH
        )
        panelSizeFlow.value = clamped
        dragWidthFloat = clamped.widthDp.toFloat()
        dragHeightFloat = clamped.bodyHeightDp.toFloat()
        SidePanelPreferences.savePanelSizeDp(this, clamped)
        reclampExpandedPanelPosition(clamped.bodyHeightDp)
    }

    private fun reclampExpandedPanelPosition(bodyHeightDp: Int) {
        if (!isExpanded || isScreenLocked()) return
        val container = expandedContainer ?: return
        val lp = expandedParams ?: return
        val wm = windowManager ?: return
        val clampedY = SidePanelGeometry.clampY(
            rawY = lp.y,
            tabHeight = dpToPx(bodyHeightDp + 165),
            screenHeight = currentScreenHeightPx(),
            minTopMargin = dpToPx(24),
            minBottomMargin = dpToPx(48)
        )
        if (clampedY != lp.y) {
            lp.y = clampedY
            safeRun { wm.updateViewLayout(container, lp) }
        }
    }

    private fun resolveActivePresetLabel(
        current: SidePanelSizeDp,
        screenWidthDp: Int,
        screenHeightDp: Int
    ): String {
        if (current == SidePanelGeometry.defaultCompactSize(screenWidthDp, screenHeightDp)) {
            return SidePanelSizePreset.SMALL.shortLabel
        }
        val nearestPreset = SidePanelSizePreset.entries.minByOrNull { preset ->
            val target = SidePanelGeometry.presetSize(preset, screenWidthDp, screenHeightDp)
            abs(current.widthDp - target.widthDp) + abs(current.bodyHeightDp - target.bodyHeightDp)
        }
        if (nearestPreset != null) {
            val target = SidePanelGeometry.presetSize(nearestPreset, screenWidthDp, screenHeightDp)
            if (abs(current.widthDp - target.widthDp) <= 12 &&
                abs(current.bodyHeightDp - target.bodyHeightDp) <= 24
            ) {
                return nearestPreset.shortLabel
            }
        }
        return "Custom"
    }

    private fun launchAppFromPanel(
        targetTab: String,
        targetGroupId: Long? = null
    ) {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(MainActivity.EXTRA_TARGET_TAB, targetTab)
            if (targetGroupId != null && targetGroupId > 0L) {
                putExtra(KeywordAlertNotifier.EXTRA_TARGET_GROUP_ID, targetGroupId)
            }
        }
        // Launch while overlay window is still visible so BAL fast-path applies cleanly
        safeRun { startActivity(openIntent) }
        collapseExpandedPanel()
    }

    private fun expandPanel() {
        if (isScreenLocked() || !SidePanelPreferences.canDrawOverlays(this)) return
        ensureExpandedPanelPrewarmed()
        val container = expandedContainer ?: return
        val lp = expandedParams ?: return
        val wm = windowManager ?: return

        val clampedSize = SidePanelGeometry.clampPanelSize(
            widthDp = panelSizeFlow.value.widthDp,
            bodyHeightDp = panelSizeFlow.value.bodyHeightDp,
            screenWidthDp = currentScreenWidthDp(),
            screenHeightDp = currentScreenHeightDp()
        )
        if (clampedSize != panelSizeFlow.value) {
            panelSizeFlow.value = clampedSize
        }
        dragWidthFloat = clampedSize.widthDp.toFloat()
        dragHeightFloat = clampedSize.bodyHeightDp.toFloat()

        cancelAutoTuck()
        edgeSnapAnimator?.cancel()
        pendingRightUntuckLayout = false
        isExpanded = true
        isBubbleTucked = false
        isAnchoredRightFlow.value = (currentEdgeSide == EdgeSide.RIGHT)
        lockActiveFlow.value = false
        edgeBubbleView?.visibility = View.GONE

        val panelY = SidePanelGeometry.clampY(
            rawY = currentYOffsetPx,
            tabHeight = dpToPx(clampedSize.bodyHeightDp + 165),
            screenHeight = currentScreenHeightPx(),
            minTopMargin = dpToPx(24),
            minBottomMargin = dpToPx(48)
        )
        lp.gravity = Gravity.TOP or if (currentEdgeSide == EdgeSide.RIGHT) Gravity.END else Gravity.START
        lp.flags = EXPANDED_PANEL_FLAGS
        lp.x = dpToPx(8)
        lp.y = panelY

        safeRun { wm.updateViewLayout(container, lp) }
        container.visibility = View.VISIBLE

        expandedComposeView?.apply {
            animate().cancel()
            alpha = 1f
            scaleX = 0.94f
            scaleY = 0.94f
            animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(90L)
                .setInterpolator(DecelerateInterpolator(1.6f))
                .start()
        }
    }

    private fun collapseExpandedPanel() {
        isExpanded = false
        expandedComposeView?.animate()?.cancel()
        val locked = isScreenLocked()
        val container = expandedContainer
        val lp = expandedParams
        if (container != null) {
            val targetVisibility = if (locked) View.GONE else View.INVISIBLE
            if (container.visibility != targetVisibility) {
                container.visibility = targetVisibility
            }
            if (lp != null && lp.flags != COLLAPSED_PANEL_FLAGS) {
                lp.flags = COLLAPSED_PANEL_FLAGS
                safeRun { windowManager?.updateViewLayout(container, lp) }
            }
        }
        if (!locked) {
            resetBubbleUntuckedLayout()
        }
        syncVisibilityWithLockState()
    }

    private fun resetBubbleUntuckedLayout() {
        val container = edgeBubbleView ?: return
        val circle = edgeBubbleCircleView ?: return
        val lp = edgeBubbleParams ?: return
        val bubbleSizePx = dpToPx(BUBBLE_SIZE_DP)
        val edgeMarginPx = dpToPx(EDGE_MARGIN_DP)

        cancelAutoTuck()
        edgeSnapAnimator?.cancel()
        pendingRightUntuckLayout = false
        isBubbleTucked = false
        lp.width = bubbleSizePx
        lp.x = SidePanelGeometry.untuckedBubbleX(
            edgeSide = currentEdgeSide,
            screenWidth = currentScreenWidthPx(),
            bubbleSizePx = bubbleSizePx,
            edgeMarginPx = edgeMarginPx
        )
        circle.translationX = 0f
        circle.alpha = 1f
        circle.scaleX = 1f
        circle.scaleY = 1f
        safeRun { windowManager?.updateViewLayout(container, lp) }
    }

    private fun removeAllOverlayViews() {
        cancelAutoTuck()
        edgeSnapAnimator?.cancel()
        edgeSnapAnimator = null
        isExpanded = false
        isBubbleTucked = false
        isDraggingBubble = false
        pendingRightUntuckLayout = false
        edgeBubbleCircleView?.animate()?.cancel()
        expandedComposeView?.animate()?.cancel()

        val exp = expandedContainer
        expandedContainer = null
        expandedComposeView = null
        expandedParams = null
        val owner = expandedLifecycleOwner
        expandedLifecycleOwner = null
        if (exp != null) {
            safeRun { windowManager?.removeViewImmediate(exp) }
        }
        owner?.performDestroy()

        val tab = edgeBubbleView
        edgeBubbleView = null
        edgeBubbleCircleView = null
        edgeBubbleParams = null
        if (tab != null) {
            safeRun { windowManager?.removeViewImmediate(tab) }
        }
    }

    private fun syncVisibilityWithLockState() {
        val locked = keyguardManager?.isKeyguardLocked == true
        val interactive = powerManager?.isInteractive != false
        val isLocked = locked || !interactive
        lockActiveFlow.value = isLocked

        val visibility = SidePanelLockPolicy.resolveVisibility(
            isServiceRunning = SidePanelStateHolder.isRunning.value,
            isUserHidden = false,
            isExpanded = isExpanded,
            isKeyguardLocked = locked,
            isScreenInteractive = interactive
        )

        if (!visibility.showExpandedPanel) {
            isExpanded = false
            expandedComposeView?.animate()?.cancel()
            val container = expandedContainer
            val lp = expandedParams
            if (container != null) {
                val targetVisibility = if (isLocked) View.GONE else View.INVISIBLE
                if (container.visibility != targetVisibility) {
                    container.visibility = targetVisibility
                }
                if (lp != null && lp.flags != COLLAPSED_PANEL_FLAGS) {
                    lp.flags = COLLAPSED_PANEL_FLAGS
                    safeRun { windowManager?.updateViewLayout(container, lp) }
                }
            }
        }

        if (isLocked) {
            expandedLifecycleOwner?.performPauseAndStop()
        } else {
            expandedLifecycleOwner?.performResume()
        }

        if (visibility.showEdgeTab) {
            if (edgeBubbleView?.visibility != View.VISIBLE) {
                edgeBubbleView?.visibility = View.VISIBLE
            }
            scheduleAutoTuck()
        } else {
            cancelAutoTuck()
            edgeSnapAnimator?.cancel()
            edgeSnapAnimator = null
            edgeBubbleCircleView?.animate()?.cancel()
            if (edgeBubbleView?.visibility != View.GONE) {
                edgeBubbleView?.visibility = View.GONE
            }
        }
    }

    private fun isScreenLocked(): Boolean {
        val locked = keyguardManager?.isKeyguardLocked == true
        val interactive = powerManager?.isInteractive != false
        return locked || !interactive
    }

    private fun registerScreenLockReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        safeRun {
            ContextCompat.registerReceiver(
                this,
                screenLockReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    private fun unregisterScreenLockReceiver() {
        if (!receiverRegistered) return
        safeRun { unregisterReceiver(screenLockReceiver) }
        receiverRegistered = false
    }

    private fun ensureForegroundChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Side panel service",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Keeps the optional Group Chaos floating button active."
            lockscreenVisibility = Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildOngoingNotification(): Notification {
        val openAppPendingIntent = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, FloatingSidePanelService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val publicVersion = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nav_messages)
            .setContentTitle("Group Chaos")
            .setContentText("Floating button active")
            .setOngoing(true)
            .build()

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_nav_messages)
            .setContentTitle("Floating button active")
            .setContentText("Tap the green logo button for group counts & updates.")
            .setOngoing(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(openAppPendingIntent)
            .addAction(0, "Turn off", stopIntent)
            .build()
    }

    private fun currentScreenWidthPx(): Int = resources.displayMetrics.widthPixels

    private fun currentScreenHeightPx(): Int = resources.displayMetrics.heightPixels

    private fun currentScreenWidthDp(): Int {
        val density = resources.displayMetrics.density
        return (currentScreenWidthPx() / density).roundToInt().coerceAtLeast(1)
    }

    private fun currentScreenHeightDp(): Int {
        val density = resources.displayMetrics.density
        return (currentScreenHeightPx() / density).roundToInt().coerceAtLeast(1)
    }

    private fun dpToPx(dp: Int): Int = (dp * resources.displayMetrics.density).roundToInt()

    private inline fun safeRun(block: () -> Unit) {
        try {
            block()
        } catch (_: Exception) {
            // Best-effort overlay / receiver cleanup
        }
    }

    private class OutsideTouchFrameLayout(
        context: Context,
        private val onOutsideTouch: () -> Unit
    ) : FrameLayout(context) {
        override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
            if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                onOutsideTouch()
                return true
            }
            return super.dispatchTouchEvent(ev)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                onOutsideTouch()
                return true
            }
            return super.onTouchEvent(event)
        }
    }

    companion object {
        private const val TAG = "FloatingSidePanel"
        private const val CHANNEL_ID = "side_panel_service_v1"
        private const val ONGOING_NOTIFICATION_ID = 4101
        private const val BUBBLE_SIZE_DP = 50
        private const val EDGE_MARGIN_DP = 6
        private const val TUCKED_PEEK_DP = 20
        private const val AUTO_TUCK_DELAY_MS = 2200L
        private const val TUCKED_ALPHA = 0.72f

        private const val COLLAPSED_PANEL_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE

        private const val EXPANDED_PANEL_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

        const val ACTION_START = "com.groupchaos.app.overlay.ACTION_START"
        const val ACTION_STOP = "com.groupchaos.app.overlay.ACTION_STOP"

        fun start(context: Context) {
            val intent = Intent(context, FloatingSidePanelService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun restoreTab(context: Context) {
            start(context)
        }

        fun stop(context: Context) {
            if (!SidePanelStateHolder.isRunning.value) return
            val intent = Intent(context, FloatingSidePanelService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Exception) {
                // Service already stopped
            }
            SidePanelStateHolder.setRunning(false)
        }
    }
}
