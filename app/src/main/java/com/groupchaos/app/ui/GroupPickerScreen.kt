package com.groupchaos.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.groupchaos.app.R
import com.groupchaos.app.data.db.GroupEntity
import com.groupchaos.app.ui.components.EmptyStateCard
import com.groupchaos.app.ui.components.ImportChatButton
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens

@Composable
fun GroupPickerScreen(
    groups: List<GroupEntity>,
    onToggleWatched: (Long, Boolean) -> Unit,
    onUpdateSubject: (Long, String) -> Unit,
    onViewMessages: () -> Unit = {},
    onImportChatFile: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var editingGroup by remember { mutableStateOf<GroupEntity?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "groups_intro") {
            Text(
                text = "Detected WhatsApp groups start off by default. Turn on only the ones you want saved, and tag each with a subject.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item(key = "groups_import") {
            ImportChatButton(onClick = onImportChatFile)
        }

        if (groups.isEmpty()) {
            item(key = "groups_empty") {
                EmptyStateCard(
                    iconRes = R.drawable.ic_nav_groups,
                    title = "No groups detected yet",
                    description = "Once notification access is on and a WhatsApp group posts a notification, it will appear here turned off until you enable it."
                )
            }
        } else {
            item(key = "groups_section_header") {
                val watchedCount = groups.count { it.isWatched }
                Text(
                    text = "Detected groups (${groups.size} · $watchedCount watching)",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .semantics { heading() }
                )
            }

            items(groups, key = { it.id }) { group ->
                GroupPickerRow(
                    group = group,
                    onToggleWatched = { watched -> onToggleWatched(group.id, watched) },
                    onEditSubject = { editingGroup = group },
                    onViewMessages = onViewMessages
                )
            }
        }
    }

    val targetGroup = editingGroup
    if (targetGroup != null) {
        SubjectDialog(
            groupName = targetGroup.groupName,
            initialSubject = targetGroup.subject,
            onDismiss = { editingGroup = null },
            onSave = { subject ->
                onUpdateSubject(targetGroup.id, subject)
                editingGroup = null
            }
        )
    }
}

@Composable
private fun GroupPickerRow(
    group: GroupEntity,
    onToggleWatched: (Boolean) -> Unit,
    onEditSubject: () -> Unit,
    onViewMessages: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    val liveCaptured = group.lastLiveCapturedAt ?: group.lastCapturedAt
    val lastCapturedText = liveCaptured?.let { formatTimestamp(it) } ?: "Not captured yet"

    val cardBorder = if (group.isWatched) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        extended.border
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (group.isWatched) extended.cardTint else MaterialTheme.colorScheme.surface
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = group.groupName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (group.isWatched) {
                            "Watching new notifications"
                        } else {
                            "Off, messages ignored"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (group.isWatched) {
                            extended.onOkContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    Text(
                        text = "Last live capture: $lastCapturedText",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (group.lastImportedAt != null) {
                        Text(
                            text = "Last manual import: ${formatTimestamp(group.lastImportedAt)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = extended.primaryText
                        )
                    }
                }

                Switch(
                    checked = group.isWatched,
                    onCheckedChange = onToggleWatched,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        uncheckedTrackColor = extended.surfaceSubtle,
                        uncheckedBorderColor = extended.borderStrong
                    ),
                    modifier = Modifier.semantics {
                        contentDescription = "Watch ${group.groupName}"
                    }
                )
            }

            HorizontalDivider(color = extended.border)

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEditSubject,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, extended.borderStrong),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_tag),
                        contentDescription = null,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = if (group.subject.isBlank()) {
                            "Tag subject"
                        } else {
                            "Subject: ${group.subject}"
                        },
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                TextButton(
                    onClick = onViewMessages,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_nav_messages),
                        contentDescription = null,
                        tint = extended.primaryText,
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(16.dp)
                    )
                    Text(
                        text = "Messages",
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.primaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectDialog(
    groupName: String,
    initialSubject: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var text by remember(groupName, initialSubject) { mutableStateOf(initialSubject) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Subject tag",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Label $groupName so updates group cleanly. Leave blank to clear.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        if (errorMessage != null) errorMessage = null
                    },
                    label = { Text("Subject (e.g. DBMS, OS, Math)") },
                    isError = errorMessage != null,
                    supportingText = errorMessage?.let { msg -> { Text(msg) } },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                shape = MaterialTheme.shapes.medium,
                onClick = {
                    val trimmed = text.trim()
                    if (trimmed.length > 16) {
                        errorMessage = "Keep subject tags to 16 characters or fewer."
                    } else {
                        onSave(trimmed)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Save tag")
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
