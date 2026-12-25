package com.groupchaos.app.overlay

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens

@Composable
fun SidePanelControlCard(
    isRunning: Boolean,
    @Suppress("UNUSED_PARAMETER") isTabHidden: Boolean,
    overlayPermissionGranted: Boolean,
    postNotificationsGranted: Boolean,
    onRefreshPermissions: () -> Unit,
    onStartService: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onRestoreTab: () -> Unit,
    onStopService: () -> Unit,
    onShowFallbackBanner: (String) -> Unit
) {
    val context = LocalContext.current
    val extended = GroupChaosThemeTokens.colors
    var showPermissionWizard by remember { mutableStateOf(false) }

    val notificationsReady = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || postNotificationsGranted
    val allPermissionsReady = overlayPermissionGranted && notificationsReady

    val statusText = if (isRunning) "Active" else "Off"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            1.dp,
            if (isRunning) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else extended.border
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Floating side panel",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            label = statusText,
                            containerColor = if (isRunning) extended.okContainer else extended.surfaceSubtle,
                            contentColor = if (isRunning) extended.onOkContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            borderColor = if (isRunning) extended.okRail.copy(alpha = 0.35f) else extended.border
                        )
                    }
                    Text(
                        text = "Optional circular green logo button (auto-tucks into the screen edge; slide inward to bring it out). Tap to view extracted cards, group counts & messages, resize with S / M / L or corner drag grip, and tap Turn off to remove it completely.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = isRunning,
                    onCheckedChange = { checked ->
                        if (checked) {
                            onRefreshPermissions()
                            if (allPermissionsReady) {
                                onStartService()
                            } else {
                                showPermissionWizard = true
                            }
                        } else {
                            onStopService()
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = extended.surfaceSubtle,
                        uncheckedBorderColor = extended.borderStrong
                    ),
                    modifier = Modifier.semantics {
                        contentDescription = "Toggle floating side panel"
                    }
                )
            }

            if (!allPermissionsReady && !isRunning) {
                OutlinedButton(
                    onClick = {
                        onRefreshPermissions()
                        showPermissionWizard = true
                    },
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extended.borderStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text("Review overlay & Vivo setup")
                }
            }
        }
    }

    if (showPermissionWizard) {
        SidePanelPermissionDialog(
            context = context,
            overlayGranted = overlayPermissionGranted,
            notificationsGranted = notificationsReady,
            onRefreshPermissions = onRefreshPermissions,
            onStartReady = {
                showPermissionWizard = false
                onStartService()
            },
            onShowFallbackBanner = onShowFallbackBanner,
            onDismiss = { showPermissionWizard = false }
        )
    }
}

@Composable
private fun SidePanelPermissionDialog(
    context: Context,
    overlayGranted: Boolean,
    notificationsGranted: Boolean,
    onRefreshPermissions: () -> Unit,
    onStartReady: () -> Unit,
    onShowFallbackBanner: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    var deniedNotificationPrompt by remember { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        deniedNotificationPrompt = !granted
        onRefreshPermissions()
    }

    val readyToStart = overlayGranted && notificationsGranted

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Floating side panel setup",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "If any permission is declined, the rest of Group Chaos keeps working normally.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Step 1: SYSTEM_ALERT_WINDOW
                PermissionStepCard(
                    stepTitle = "1. Display over other apps",
                    explanation = "Draws the circular green logo button cleanly over WhatsApp. Never reads your screen or uses Accessibility.",
                    granted = overlayGranted,
                    buttonLabel = if (overlayGranted) "Allowed" else "Allow overlay",
                    onClick = { openOverlayPermissionSettings(context, onShowFallbackBanner) }
                )

                // Step 2: POST_NOTIFICATIONS on Android 13+
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionStepCard(
                        stepTitle = "2. Ongoing notification (Android 13+)",
                        explanation = "Shows a quiet private \"Floating button active\" notice (no message text) so Android keeps the button active.",
                        granted = notificationsGranted,
                        buttonLabel = when {
                            notificationsGranted -> "Allowed"
                            deniedNotificationPrompt -> "Open settings"
                            else -> "Allow notifications"
                        },
                        onClick = {
                            if (deniedNotificationPrompt) {
                                openNotificationSettingsFallback(context, onShowFallbackBanner)
                            } else {
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }

                // Step 3: Vivo Y300 guidance
                Surface(
                    color = extended.surfaceSubtle,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extended.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "3. vivo Y300 tips",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "In iManager / App Info, allow Floating Windows, enable Autostart, and set App battery usage to High background power usage.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                shape = MaterialTheme.shapes.medium,
                enabled = readyToStart,
                onClick = onStartReady
            ) {
                Text("Start side panel")
            }
        },
        dismissButton = {
            OutlinedButton(
                shape = MaterialTheme.shapes.medium,
                onClick = onDismiss
            ) {
                Text("Not now")
            }
        }
    )
}

@Composable
private fun PermissionStepCard(
    stepTitle: String,
    explanation: String,
    granted: Boolean,
    buttonLabel: String,
    onClick: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    Surface(
        color = if (granted) extended.okContainer else MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            1.dp,
            if (granted) extended.okRail.copy(alpha = 0.4f) else extended.border
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stepTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (granted) extended.onOkContainer else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                )
                StatusPill(
                    label = if (granted) "Granted" else "Needed",
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = if (granted) extended.onOkContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    borderColor = extended.border
                )
            }
            Text(
                text = explanation,
                style = MaterialTheme.typography.bodySmall,
                color = if (granted) extended.onOkContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!granted) {
                Button(
                    onClick = onClick,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(buttonLabel)
                }
            }
        }
    }
}

private fun openOverlayPermissionSettings(
    context: Context,
    onShowFallbackBanner: (String) -> Unit
) {
    val overlayIntent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    ).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(overlayIntent)
        return
    } catch (_: Exception) {
        // Try App Info fallback below
    }
    val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(fallback)
    } catch (_: Exception) {
        onShowFallbackBanner("Open Settings > Apps > Group Chaos > Display over other apps manually.")
    }
}

private fun openNotificationSettingsFallback(
    context: Context,
    onShowFallbackBanner: (String) -> Unit
) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        onShowFallbackBanner("Open Settings > Apps > Group Chaos > Notifications manually.")
    }
}
