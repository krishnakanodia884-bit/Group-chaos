package com.groupchaos.app.ui

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.groupchaos.app.R
import com.groupchaos.app.data.db.CaptureHealthEntity
import com.groupchaos.app.health.ListenerStatus
import com.groupchaos.app.overlay.SidePanelControlCard
import com.groupchaos.app.photos.PhotoAccessLevel
import com.groupchaos.app.photos.PhotoMatchingSetupCard
import com.groupchaos.app.photos.PhotoTestCaptureResult
import com.groupchaos.app.ui.components.SelectablePillButton
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.CodeTextStyle
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens
import com.groupchaos.app.ui.theme.ThemeMode

@Composable
fun PermissionScreen(
    listenerStatus: ListenerStatus,
    captureHealth: CaptureHealthEntity,
    themeMode: ThemeMode,
    sidePanelRunning: Boolean,
    sidePanelTabHidden: Boolean,
    overlayPermissionGranted: Boolean,
    postNotificationsGranted: Boolean,
    photoAccessLevel: PhotoAccessLevel,
    isScanningPhotos: Boolean,
    photoTestResult: PhotoTestCaptureResult?,
    activeWatchWordCount: Int = 0,
    widgetHideDetails: Boolean = false,
    statusBanner: String?,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onOpenAlerts: () -> Unit = {},
    onToggleWidgetHideDetails: () -> Unit = {},
    onOpenPrivacyGuide: () -> Unit = {},
    onRefreshSidePanelPermissions: () -> Unit,
    onStartSidePanel: () -> Unit,
    onRestoreSidePanelTab: () -> Unit,
    onStopSidePanel: () -> Unit,
    onRefreshPhotoPermission: () -> Unit,
    onScanVaultPhotos: () -> Unit,
    onRunTestPhotoCapture: () -> Unit,
    onClearPhotoTestResult: () -> Unit,
    onReconnectListener: () -> Unit,
    onShowFallbackBanner: (String) -> Unit,
    onDismissBanner: () -> Unit,
    onDeleteAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extended = GroupChaosThemeTokens.colors
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showVivoGuideDialog by remember { mutableStateOf(false) }

    val cardContainer = when (listenerStatus) {
        ListenerStatus.ACTIVE -> extended.okContainer
        ListenerStatus.DISCONNECTED -> extended.shiftContainer
        ListenerStatus.PERMISSION_OFF -> MaterialTheme.colorScheme.errorContainer
    }
    val cardContent = when (listenerStatus) {
        ListenerStatus.ACTIVE -> extended.onOkContainer
        ListenerStatus.DISCONNECTED -> extended.onShiftContainer
        ListenerStatus.PERMISSION_OFF -> MaterialTheme.colorScheme.onErrorContainer
    }
    val railColor = when (listenerStatus) {
        ListenerStatus.ACTIVE -> extended.okRail
        ListenerStatus.DISCONNECTED -> extended.shiftRail
        ListenerStatus.PERMISSION_OFF -> MaterialTheme.colorScheme.error
    }
    val cardBorder = when (listenerStatus) {
        ListenerStatus.ACTIVE -> extended.border
        ListenerStatus.DISCONNECTED -> extended.shiftRail.copy(alpha = 0.55f)
        ListenerStatus.PERMISSION_OFF -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
    }

    val statusBadgeText = when (listenerStatus) {
        ListenerStatus.ACTIVE -> "Active"
        ListenerStatus.DISCONNECTED -> "Disconnected"
        ListenerStatus.PERMISSION_OFF -> "Permission off"
    }
    val cardTitle = when (listenerStatus) {
        ListenerStatus.ACTIVE -> "Listener active"
        ListenerStatus.DISCONNECTED -> "Listener disconnected"
        ListenerStatus.PERMISSION_OFF -> "Notification access: Off"
    }
    val cardBody = when (listenerStatus) {
        ListenerStatus.ACTIVE ->
            "Notification access is granted and the listener is connected. Only groups turned on in Groups are saved locally."
        ListenerStatus.DISCONNECTED ->
            "Permission is granted, but Android or Vivo disconnected the background listener. Tap Reconnect or check Vivo battery and autostart settings."
        ListenerStatus.PERMISSION_OFF ->
            "Turn on notification access so Group Chaos can detect incoming WhatsApp group notifications. No internet permission is requested."
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Capture Health & Listener Status card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = cardContainer,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, cardBorder)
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
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(
                                    id = if (listenerStatus == ListenerStatus.ACTIVE) {
                                        R.drawable.ic_nav_access
                                    } else {
                                        R.drawable.ic_warning_circle
                                    }
                                ),
                                contentDescription = null,
                                tint = cardContent,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = cardTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = cardContent,
                                modifier = Modifier.semantics { heading() }
                            )
                        }
                        StatusPill(
                            label = statusBadgeText,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = cardContent,
                            borderColor = railColor.copy(alpha = 0.45f)
                        )
                    }

                    Text(
                        text = cardBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cardContent
                    )

                    if (captureHealth.lastConnectedAt != null || captureHealth.lastDisconnectedAt != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, extended.border)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Last connected: ${captureHealth.lastConnectedAt?.let { formatTimestamp(it) } ?: "Not recorded yet"}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Last disconnected: ${captureHealth.lastDisconnectedAt?.let { formatTimestamp(it) } ?: "Never"}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    when (listenerStatus) {
                        ListenerStatus.ACTIVE -> {
                            OutlinedButton(
                                onClick = { openNotificationAccessSettings(context, onShowFallbackBanner) },
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, extended.borderStrong),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Manage notification access")
                            }
                        }

                        ListenerStatus.DISCONNECTED -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onReconnectListener,
                                    shape = MaterialTheme.shapes.medium,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_refresh),
                                        contentDescription = null,
                                        modifier = Modifier
                                            .padding(end = 6.dp)
                                            .size(18.dp)
                                    )
                                    Text("Reconnect")
                                }
                                OutlinedButton(
                                    onClick = { openNotificationAccessSettings(context, onShowFallbackBanner) },
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, extended.borderStrong),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Settings")
                                }
                            }
                        }

                        ListenerStatus.PERMISSION_OFF -> {
                            Button(
                                onClick = { openNotificationAccessSettings(context, onShowFallbackBanner) },
                                shape = MaterialTheme.shapes.medium,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Open notification access settings")
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                OutlinedButton(
                                    onClick = { openAppInfoSettings(context, onShowFallbackBanner) },
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, extended.borderStrong),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Open App Info")
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, extended.border)
                                ) {
                                    Text(
                                        text = "Tip for sideloaded APKs on Android 13+: if the toggle is greyed out, open App Info, tap the 3-dot menu, and choose Allow restricted settings.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (statusBanner != null) {
                        StatusBannerBox(
                            message = statusBanner,
                            onDismiss = onDismissBanner
                        )
                    }
                }
            }
        }

        // Appearance selector
        val phoneIsDark = isSystemInDarkTheme()
        val appearancePillLabel = when (themeMode) {
            ThemeMode.SYSTEM -> if (phoneIsDark) "Phone: Dark" else "Phone: Light"
            ThemeMode.LIGHT -> "Light Blue"
            ThemeMode.DARK -> "Midnight Dark"
        }
        val appearanceHelperText = when (themeMode) {
            ThemeMode.SYSTEM ->
                if (phoneIsDark) {
                    "Matches your phone's Android system colors (currently Dark)."
                } else {
                    "Matches your phone's Android system colors (currently Light)."
                }
            ThemeMode.LIGHT -> "Using Group Chaos light-blue daylight theme."
            ThemeMode.DARK -> "Using Group Chaos midnight obsidian and sky-blue dark theme."
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, extended.border)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .semantics { heading() }
                    )
                    StatusPill(
                        label = appearancePillLabel,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    )
                }
                Text(
                    text = appearanceHelperText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        SelectablePillButton(
                            label = mode.label,
                            selected = themeMode == mode,
                            onClick = { onSelectThemeMode(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Keyword watch-words manager shortcut
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, extended.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Keyword alerts",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "$activeWatchWordCount active watch words (lock-screen private notifications).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onOpenAlerts,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extended.borderStrong),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Manage")
                }
            }
        }

        // Floating side panel control & permission guide
        SidePanelControlCard(
            isRunning = sidePanelRunning,
            isTabHidden = sidePanelTabHidden,
            overlayPermissionGranted = overlayPermissionGranted,
            postNotificationsGranted = postNotificationsGranted,
            onRefreshPermissions = onRefreshSidePanelPermissions,
            onStartService = onStartSidePanel,
            onRestoreTab = onRestoreSidePanelTab,
            onStopService = onStopSidePanel,
            onShowFallbackBanner = onShowFallbackBanner
        )

        // Photo matching & bundled offline OCR setup + Test photo capture
        PhotoMatchingSetupCard(
            photoAccessLevel = photoAccessLevel,
            isScanning = isScanningPhotos,
            testCaptureResult = photoTestResult,
            onRefreshPhotoPermission = onRefreshPhotoPermission,
            onScanVaultPhotos = onScanVaultPhotos,
            onRunTestPhotoCapture = onRunTestPhotoCapture,
            onClearTestResult = onClearPhotoTestResult,
            onShowFallbackBanner = onShowFallbackBanner
        )

        // Home Screen Widget card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, extended.border)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Home Screen Widget",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .semantics { heading() }
                    )
                    StatusPill(
                        label = if (widgetHideDetails) "Details hidden" else "Showing updates",
                        containerColor = if (widgetHideDetails) {
                            extended.surfaceSubtle
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        contentColor = if (widgetHideDetails) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        borderColor = extended.border
                    )
                }

                Text(
                    text = "Pin the widget from your home screen (long-press home screen > Widgets > Group Chaos) for at-a-glance today updates and deadlines. Updates are event-driven with zero polling.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Hide details on widget",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Shows safe counts only without titles, venues, or excerpts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = widgetHideDetails,
                        onCheckedChange = { onToggleWidgetHideDetails() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = extended.surfaceSubtle,
                            uncheckedBorderColor = extended.borderStrong
                        ),
                        modifier = Modifier.semantics {
                            contentDescription = "Hide details on widget"
                        }
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = extended.surfaceSubtle,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    Text(
                        text = "vivo Y300 note: if the home widget stops refreshing after a reboot, turn on Autostart and High background power usage in the guide below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // vivo Y300 reliability guide
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, extended.border)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "vivo Y300 background reliability",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Funtouch OS can pause background listeners to save battery. Complete these three steps if notifications stop arriving:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ReliabilityStep("1. Battery: Allow High background power usage (disable battery restrictions).")
                ReliabilityStep("2. Autostart: Enable Autostart so the listener recovers after reboots.")
                ReliabilityStep("3. Recents: Open Recents, tap Group Chaos icon, and lock the app card.")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { openBatteryOptimizationSettings(context, onShowFallbackBanner) },
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, extended.borderStrong),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Battery settings")
                    }
                    OutlinedButton(
                        onClick = { openVivoAutostartSettings(context, onShowFallbackBanner) },
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, extended.borderStrong),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("Autostart")
                    }
                }

                TextButton(
                    onClick = { showVivoGuideDialog = true },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "View step-by-step manual guide",
                        color = extended.primaryText
                    )
                }
            }
        }

        // Local storage & privacy card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, extended.border)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_lock),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Local storage and privacy",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = extended.surfaceSubtle,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Package scope",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "com.whatsapp",
                            style = CodeTextStyle,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = extended.surfaceSubtle,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Auto-cleanup window",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "72 hours on device",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PrivacyBullet("No internet permission and cloud backups are disabled.")
                    PrivacyBullet("Duplicates are blocked using a local SHA-256 hash per message.")
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = extended.surfaceSubtle.copy(alpha = 0.7f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    Text(
                        text = "Known limit: chats muted in WhatsApp, chats already open, or messages read on another device may not emit a notification. Silenced (not disabled) notifications are still captured.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenPrivacyGuide,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, extended.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = extended.primaryText
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Privacy & how it works")
                    }

                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_trash),
                            contentDescription = null,
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(18.dp)
                        )
                        Text("Delete all data")
                    }
                }
            }
        }
    }

    if (showVivoGuideDialog) {
        AlertDialog(
            onDismissRequest = { showVivoGuideDialog = false },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "vivo Y300 setup steps",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "1. High background power: Settings > Apps > Group Chaos > App battery usage > High background power usage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "2. Autostart: Open iManager (or Settings > Apps > Special app access > Autostart) and switch on Group Chaos.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "3. Lock in Recents: Open Recents, tap the app menu or pull down on Group Chaos, and choose Lock.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                Button(
                    shape = MaterialTheme.shapes.medium,
                    onClick = { showVivoGuideDialog = false }
                ) {
                    Text("Got it")
                }
            },
            dismissButton = {
                OutlinedButton(
                    shape = MaterialTheme.shapes.medium,
                    onClick = {
                        showVivoGuideDialog = false
                        openAppInfoSettings(context, onShowFallbackBanner)
                    }
                ) {
                    Text("Open App Info")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Delete all data?",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "This permanently removes every detected group, subject tag, saved message, schedule & deadline card, vault entry, watch word, and capture timestamp stored in this app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAllData()
                    }
                ) {
                    Text("Delete all")
                }
            },
            dismissButton = {
                OutlinedButton(
                    shape = MaterialTheme.shapes.medium,
                    onClick = { showDeleteConfirm = false }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StatusBannerBox(
    message: String,
    onDismiss: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, extended.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 4.dp, end = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = "Dismiss",
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun ReliabilityStep(text: String) {
    val extended = GroupChaosThemeTokens.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_check_circle),
            contentDescription = null,
            tint = extended.primaryText,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PrivacyBullet(text: String) {
    val extended = GroupChaosThemeTokens.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_check_circle),
            contentDescription = null,
            tint = extended.okRail,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun openNotificationAccessSettings(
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

private fun openAppInfoSettings(
    context: Context,
    onFallback: (String) -> Unit
) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        onFallback("Open Settings > Apps > Group Chaos manually.")
    }
}

private fun openBatteryOptimizationSettings(
    context: Context,
    onFallback: (String) -> Unit
) {
    val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(batteryIntent)
    } catch (_: Exception) {
        openAppInfoSettings(context) {
            onFallback("Open Settings > Apps > Group Chaos > App battery usage > High background power usage.")
        }
        onFallback("In App Info, open App battery usage and select High background power usage.")
    }
}

private fun openVivoAutostartSettings(
    context: Context,
    onFallback: (String) -> Unit
) {
    val candidates = listOf(
        ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
        ComponentName("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
        ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.PurviewTabActivity")
    )
    for (component in candidates) {
        val intent = Intent().apply {
            setComponent(component)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Try next known Vivo / Funtouch OS component
        } catch (_: SecurityException) {
            // OEM blocks direct non-exported launch
        } catch (_: Exception) {
            // Fall through to safe fallback
        }
    }
    openAppInfoSettings(context) {
        onFallback("Open iManager (or Settings > Apps > Autostart) and allow Autostart for Group Chaos.")
    }
    onFallback("Vivo blocks direct Autostart shortcuts on some builds. Open iManager or Settings > Apps > Autostart and enable Group Chaos.")
}
