package com.groupchaos.app.photos

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens

data class PhotoTestCaptureResult(
    val summaryTitle: String,
    val detailMessage: String,
    val matchFound: Boolean,
    val matchedUri: String? = null,
    val ocrFlags: List<OcrAcademicFlag> = emptyList()
)

@Composable
fun PhotoMatchingSetupCard(
    photoAccessLevel: PhotoAccessLevel,
    isScanning: Boolean,
    testCaptureResult: PhotoTestCaptureResult?,
    onRefreshPhotoPermission: () -> Unit,
    onScanVaultPhotos: () -> Unit,
    onRunTestPhotoCapture: () -> Unit,
    onClearTestResult: () -> Unit,
    onShowFallbackBanner: (String) -> Unit
) {
    val context = LocalContext.current
    val extended = GroupChaosThemeTokens.colors
    var showPrePermissionDialog by remember { mutableStateOf(false) }
    var showTestCaptureDialog by remember { mutableStateOf(false) }
    var userDeclinedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshPhotoPermission()
        val updatedLevel = MediaStorePhotoMatcher.getPhotoAccessLevel(context)
        if (updatedLevel == PhotoAccessLevel.DENIED) {
            userDeclinedOnce = true
        } else {
            userDeclinedOnce = false
            onScanVaultPhotos()
        }
    }

    val statusBadge = when (photoAccessLevel) {
        PhotoAccessLevel.FULL -> "Full access"
        PhotoAccessLevel.SELECTED_ONLY -> "Selected only"
        PhotoAccessLevel.DENIED -> "Off"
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Photo matching & offline OCR",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                StatusPill(
                    label = statusBadge,
                    containerColor = when (photoAccessLevel) {
                        PhotoAccessLevel.FULL -> extended.okContainer
                        PhotoAccessLevel.SELECTED_ONLY -> extended.shiftContainer
                        PhotoAccessLevel.DENIED -> extended.surfaceSubtle
                    },
                    contentColor = when (photoAccessLevel) {
                        PhotoAccessLevel.FULL -> extended.onOkContainer
                        PhotoAccessLevel.SELECTED_ONLY -> extended.onShiftContainer
                        PhotoAccessLevel.DENIED -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    borderColor = extended.border
                )
            }

            Text(
                text = "Optionally match WhatsApp \"Photo\" notices against local MediaStore images and scan them strictly on-device for Timetable, Syllabus, or Exam text.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (photoAccessLevel) {
                PhotoAccessLevel.FULL -> {
                    OutlinedButton(
                        onClick = onScanVaultPhotos,
                        enabled = !isScanning,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, extended.borderStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(16.dp),
                                strokeWidth = 2.dp
                            )
                        }
                        Text(if (isScanning) "Scanning Vault photos..." else "Scan Vault photos now")
                    }
                }

                PhotoAccessLevel.SELECTED_ONLY -> {
                    Surface(
                        color = extended.shiftContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, extended.shiftRail.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Only selected photos are shared with Group Chaos. New WhatsApp photos won't match automatically unless you select them or allow all photos in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.onShiftContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                permissionLauncher.launch(MediaStorePhotoMatcher.requiredPermissionsForDevice())
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Select photos")
                        }
                        OutlinedButton(
                            onClick = { openAppInfoForPhotos(context, onShowFallbackBanner) },
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, extended.borderStrong),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Settings")
                        }
                    }
                }

                PhotoAccessLevel.DENIED -> {
                    if (userDeclinedOnce) {
                        Surface(
                            color = extended.shiftContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, extended.shiftRail.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Photo permission is off. The Vault still captures \"Photo\" notices without image matching.",
                                style = MaterialTheme.typography.bodySmall,
                                color = extended.onShiftContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showPrePermissionDialog = true },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Allow photo access")
                        }
                        if (userDeclinedOnce) {
                            OutlinedButton(
                                onClick = { openAppInfoForPhotos(context, onShowFallbackBanner) },
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, extended.borderStrong),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Settings")
                            }
                        }
                    }
                }
            }

            // Self-check WhatsApp checklist (NEVER shown as verified programmatically)
            Surface(
                color = extended.surfaceSubtle,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, extended.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "WhatsApp checklist (self-check inside WhatsApp)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "1. Auto-download: In WhatsApp, open Settings > Storage and data > Media auto-download, and tick Photos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "2. Media visibility: In WhatsApp, open Settings > Chats (or the group info screen) and turn on Media visibility.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Group Chaos cannot read or verify WhatsApp's internal settings automatically, so confirm these toggles directly in WhatsApp.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    onClearTestResult()
                    showTestCaptureDialog = true
                },
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, extended.borderStrong),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text("Test photo capture")
            }
        }
    }

    if (showPrePermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPrePermissionDialog = false },
            shape = MaterialTheme.shapes.extraLarge,
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Why Group Chaos asks for photo access",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Group Chaos reads local MediaStore timestamps and filenames to match saved WhatsApp photos with recent \"Photo\" notices in your Vault, then checks them on your phone for Timetable, Syllabus, or Exam words.\n\nNo photos or text ever leave your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    shape = MaterialTheme.shapes.medium,
                    onClick = {
                        showPrePermissionDialog = false
                        permissionLauncher.launch(MediaStorePhotoMatcher.requiredPermissionsForDevice())
                    }
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                OutlinedButton(
                    shape = MaterialTheme.shapes.medium,
                    onClick = { showPrePermissionDialog = false }
                ) {
                    Text("Not now")
                }
            }
        )
    }

    if (showTestCaptureDialog) {
        TestPhotoCaptureDialog(
            photoAccessLevel = photoAccessLevel,
            isScanning = isScanning,
            result = testCaptureResult,
            onCheckMatch = onRunTestPhotoCapture,
            onDismiss = {
                showTestCaptureDialog = false
                onClearTestResult()
            }
        )
    }
}

@Composable
private fun TestPhotoCaptureDialog(
    photoAccessLevel: PhotoAccessLevel,
    isScanning: Boolean,
    result: PhotoTestCaptureResult?,
    onCheckMatch: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val extended = GroupChaosThemeTokens.colors
    val previewBitmap by produceState<Bitmap?>(initialValue = null, result?.matchedUri) {
        val uri = result?.matchedUri
        value = if (uri != null) MediaStorePhotoMatcher.loadThumbnail(context, uri, 180) else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Test photo capture",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ask a friend to send a test photo into a watched group, wait 2 to 3 seconds for WhatsApp to download it, then tap Check for match.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (photoAccessLevel == PhotoAccessLevel.DENIED) {
                    Surface(
                        color = extended.shiftContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, extended.shiftRail.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Allow photo access first so Group Chaos can check MediaStore for the downloaded image.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.onShiftContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (result != null) {
                    Surface(
                        color = if (result.matchFound) extended.okContainer else extended.shiftContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            1.dp,
                            if (result.matchFound) extended.okRail.copy(alpha = 0.45f) else extended.shiftRail.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap!!.asImageBitmap(),
                                    contentDescription = "Matched test image preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(MaterialTheme.shapes.small)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = result.summaryTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (result.matchFound) extended.onOkContainer else extended.onShiftContainer
                                )
                                Text(
                                    text = result.detailMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (result.matchFound) extended.onOkContainer else extended.onShiftContainer
                                )
                                if (result.ocrFlags.isNotEmpty()) {
                                    Text(
                                        text = "OCR flags: ${result.ocrFlags.joinToString(", ") { it.label }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (result.matchFound) extended.onOkContainer else extended.onShiftContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                shape = MaterialTheme.shapes.medium,
                enabled = !isScanning && photoAccessLevel != PhotoAccessLevel.DENIED,
                onClick = onCheckMatch
            ) {
                Text(if (isScanning) "Checking..." else "Check for match")
            }
        },
        dismissButton = {
            OutlinedButton(
                shape = MaterialTheme.shapes.medium,
                onClick = onDismiss
            ) {
                Text("Close")
            }
        }
    )
}

private fun openAppInfoForPhotos(
    context: Context,
    onShowFallbackBanner: (String) -> Unit
) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        onShowFallbackBanner("Open Settings > Apps > Group Chaos > Permissions > Photos manually.")
    }
}
