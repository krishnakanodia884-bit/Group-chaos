package com.groupchaos.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.groupchaos.app.R
import com.groupchaos.app.alerts.KeywordMatcher
import com.groupchaos.app.data.WatchWordWriteResult
import com.groupchaos.app.data.db.WatchWordEntity
import com.groupchaos.app.ui.components.EmptyStateCard
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens

@Composable
fun AlertsScreen(
    watchWords: List<WatchWordEntity>,
    postNotificationsGranted: Boolean,
    onRefreshNotificationPermission: () -> Unit,
    onAddWatchWord: (String, (WatchWordWriteResult) -> Unit) -> Unit,
    onUpdateWatchWord: (Long, String, (WatchWordWriteResult) -> Unit) -> Unit,
    onToggleWatchWord: (Long, Boolean) -> Unit,
    onDeleteWatchWord: (Long) -> Unit,
    onRestoreStarterWatchWords: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extended = GroupChaosThemeTokens.colors
    val isLargeFont = LocalDensity.current.fontScale >= 1.4f

    var newWordText by rememberSaveable { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }
    var editingWord by remember { mutableStateOf<WatchWordEntity?>(null) }
    var hasDeniedRuntimePrompt by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasDeniedRuntimePrompt = !granted
        onRefreshNotificationPermission()
    }

    val activeCount = remember(watchWords) { watchWords.count { it.isEnabled } }
    val normalizedExisting = remember(watchWords) { watchWords.map { it.normalizedWord }.toSet() }
    val hasAllStarters = remember(normalizedExisting) {
        KeywordMatcher.STARTER_WORDS.all { KeywordMatcher.normalizeKey(it) in normalizedExisting }
    }

    fun submitNewWord() {
        val candidate = newWordText
        onAddWatchWord(candidate) { result ->
            when (result) {
                WatchWordWriteResult.ADDED -> {
                    newWordText = ""
                    inputError = null
                    actionFeedback = "Watch word added and recent messages updated."
                }
                WatchWordWriteResult.DUPLICATE -> {
                    inputError = "Already in your watch list."
                }
                WatchWordWriteResult.BLANK -> {
                    inputError = "Enter a word, name, or subject code."
                }
                else -> Unit
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Get offline alerts once per message when a watched WhatsApp group mentions your keywords. Matching messages are also rescued from noise filtering.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Notification permission & lock-screen privacy card
        item {
            if (!postNotificationsGranted) {
                val isDeniedBanner = hasDeniedRuntimePrompt || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                val container = if (isDeniedBanner) extended.shiftContainer else extended.cardTint
                val contentColor = if (isDeniedBanner) extended.onShiftContainer else MaterialTheme.colorScheme.onSurface
                val railColor = if (isDeniedBanner) extended.shiftRail else MaterialTheme.colorScheme.primary

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = container,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, railColor.copy(alpha = 0.45f))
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
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isDeniedBanner) {
                                        "Alert notifications are off"
                                    } else {
                                        "Allow alert notifications"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = contentColor,
                                    modifier = Modifier.semantics { heading() }
                                )
                                StatusPill(
                                    label = "Lock-screen safe",
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    contentColor = contentColor,
                                    borderColor = railColor.copy(alpha = 0.45f)
                                )
                            }

                            Text(
                                text = if (isDeniedBanner) {
                                    "Your watch words still unhide matching messages in Messages, but keyword popup alerts are blocked until you enable notifications in settings."
                                } else {
                                    "Allow Group Chaos to post keyword alerts on Android 13+. On the lock screen, alerts only say \"Important update in a watched group\" — zero message text or sender names appear."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor
                            )

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    Button(
                                        onClick = {
                                            notificationPermissionLauncher.launch(
                                                Manifest.permission.POST_NOTIFICATIONS
                                            )
                                        },
                                        shape = MaterialTheme.shapes.medium,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = if (isDeniedBanner) "Ask again" else "Allow notifications"
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = {
                                        openAppNotificationSettings(context) {
                                            actionFeedback = "Could not open notification settings automatically."
                                        }
                                    },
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
                    }
                }
            } else {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = extended.okContainer,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, extended.border)
                ) {
                    FlowRow(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            label = "Alerts ready",
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = extended.onOkContainer,
                            borderColor = extended.okRail.copy(alpha = 0.45f)
                        )
                        Text(
                            text = "Fires once per new watched-group message; lock screen hides text.",
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.onOkContainer
                        )
                    }
                }
            }
        }

        // Add custom keyword / name / subject code card
        item {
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
                        text = "Add your name & subject codes",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Add your name (so direct mentions alert you), subject codes like CS301 or DBMS, or multi-word phrases like \"lab cancelled\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (isLargeFont) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newWordText,
                                onValueChange = {
                                    newWordText = it
                                    if (inputError != null) inputError = null
                                },
                                placeholder = { Text("e.g. Aarav, CS301, lab cancelled") },
                                isError = inputError != null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submitNewWord() }),
                                shape = MaterialTheme.shapes.small,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = extended.surfaceSubtle.copy(alpha = 0.35f),
                                    unfocusedContainerColor = extended.surfaceSubtle.copy(alpha = 0.25f),
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = extended.border
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = { submitNewWord() },
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_plus),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .size(16.dp)
                                )
                                Text("Add")
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            OutlinedTextField(
                                value = newWordText,
                                onValueChange = {
                                    newWordText = it
                                    if (inputError != null) inputError = null
                                },
                                placeholder = { Text("e.g. Aarav, CS301, lab cancelled") },
                                isError = inputError != null,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(onDone = { submitNewWord() }),
                                shape = MaterialTheme.shapes.small,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = extended.surfaceSubtle.copy(alpha = 0.35f),
                                    unfocusedContainerColor = extended.surfaceSubtle.copy(alpha = 0.25f),
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = extended.border
                                ),
                                modifier = Modifier.weight(1f)
                            )

                            Button(
                                onClick = { submitNewWord() },
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.heightIn(min = 56.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_plus),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .size(16.dp)
                                )
                                Text("Add")
                            }
                        }
                    }

                    if (inputError != null) {
                        Text(
                            text = inputError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (actionFeedback != null) {
                        Text(
                            text = actionFeedback!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.primaryText
                        )
                    }
                }
            }
        }

        // Section header
        item {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Text(
                        text = "Watch words",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    StatusPill(
                        label = "$activeCount active",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                if (!hasAllStarters) {
                    TextButton(
                        onClick = {
                            onRestoreStarterWatchWords()
                            actionFeedback = "Starter keywords restored."
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Add starters",
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.primaryText
                        )
                    }
                }
            }
        }

        if (watchWords.isEmpty()) {
            item {
                EmptyStateCard(
                    iconRes = R.drawable.ic_nav_alerts,
                    title = "No watch words set",
                    description = "Add your name, subject codes, or restore the starter academic keywords above.",
                    actionLabel = "Add starter keywords",
                    onAction = {
                        onRestoreStarterWatchWords()
                        actionFeedback = "Starter keywords added."
                    }
                )
            }
        } else {
            items(watchWords, key = { it.id }) { wordEntity ->
                WatchWordRow(
                    item = wordEntity,
                    onToggleEnabled = { enabled ->
                        onToggleWatchWord(wordEntity.id, enabled)
                        actionFeedback = if (enabled) {
                            "Enabled \"${wordEntity.word}\""
                        } else {
                            "Paused \"${wordEntity.word}\""
                        }
                    },
                    onEdit = { editingWord = wordEntity },
                    onDelete = {
                        onDeleteWatchWord(wordEntity.id)
                        actionFeedback = "Removed \"${wordEntity.word}\""
                    }
                )
            }
        }
    }

    val targetEdit = editingWord
    if (targetEdit != null) {
        EditWatchWordDialog(
            initialWord = targetEdit.word,
            onDismiss = { editingWord = null },
            onSave = { updatedText, setDialogError ->
                onUpdateWatchWord(targetEdit.id, updatedText) { result ->
                    when (result) {
                        WatchWordWriteResult.UPDATED -> {
                            editingWord = null
                            actionFeedback = "Updated watch word."
                        }
                        WatchWordWriteResult.DUPLICATE -> {
                            setDialogError("Another watch word already uses that text.")
                        }
                        WatchWordWriteResult.BLANK -> {
                            setDialogError("Watch word cannot be blank.")
                        }
                        WatchWordWriteResult.NOT_FOUND -> {
                            editingWord = null
                        }
                        else -> Unit
                    }
                }
            }
        )
    }
}

@Composable
private fun WatchWordRow(
    item: WatchWordEntity,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    val isLargeFont = LocalDensity.current.fontScale >= 1.4f
    val cardColor = if (item.isEnabled) MaterialTheme.colorScheme.surface else extended.surfaceSubtle.copy(alpha = 0.45f)
    val borderColor = if (item.isEnabled) extended.border else extended.border.copy(alpha = 0.7f)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = cardColor,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, borderColor)
    ) {
        if (isLargeFont) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.word,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (item.isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    StatusPill(
                        label = if (item.isStarter) "Starter" else "Custom",
                        containerColor = if (item.isStarter) extended.surfaceSubtle else MaterialTheme.colorScheme.primaryContainer,
                        contentColor = if (item.isStarter) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = if (item.isEnabled) "Alerts & rescues from noise" else "Paused",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_edit),
                            contentDescription = "Edit ${item.word}",
                            tint = extended.primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_trash),
                            contentDescription = "Delete ${item.word}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Switch(
                        checked = item.isEnabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = extended.surfaceSubtle,
                            uncheckedBorderColor = extended.borderStrong
                        ),
                        modifier = Modifier.semantics {
                            contentDescription = "Toggle watch word ${item.word}"
                        }
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = item.word,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (item.isEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        StatusPill(
                            label = if (item.isStarter) "Starter" else "Custom",
                            containerColor = if (item.isStarter) extended.surfaceSubtle else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (item.isStarter) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = if (item.isEnabled) "Alerts & rescues from noise" else "Paused",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_edit),
                            contentDescription = "Edit ${item.word}",
                            tint = extended.primaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_trash),
                            contentDescription = "Delete ${item.word}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Switch(
                        checked = item.isEnabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = extended.surfaceSubtle,
                            uncheckedBorderColor = extended.borderStrong
                        ),
                        modifier = Modifier.semantics {
                            contentDescription = "Toggle watch word ${item.word}"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditWatchWordDialog(
    initialWord: String,
    onDismiss: () -> Unit,
    onSave: (String, (String) -> Unit) -> Unit
) {
    var text by remember(initialWord) { mutableStateOf(initialWord) }
    var errorText by remember(initialWord) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Edit watch word",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Update a keyword, name, subject code, or short phrase.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        if (errorText != null) errorText = null
                    },
                    label = { Text("Watch word or phrase") },
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                shape = MaterialTheme.shapes.medium,
                onClick = { onSave(text) { msg -> errorText = msg } },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(
                shape = MaterialTheme.shapes.medium,
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

private fun openAppNotificationSettings(
    context: Context,
    onError: () -> Unit
) {
    val notificationSettings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(notificationSettings)
        return
    } catch (_: Exception) {
        // Fallback below
    }
    val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(appDetails)
    } catch (_: Exception) {
        onError()
    }
}
