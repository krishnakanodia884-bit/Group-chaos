package com.groupchaos.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.groupchaos.app.data.db.GroupEntity
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens

@Composable
fun ImportChatDialogs(
    uiState: ChatImportUiState,
    watchedGroups: List<GroupEntity>,
    onConfirmImport: (Long) -> Unit,
    onGoToGroups: () -> Unit,
    onViewImportedGroup: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors

    when (uiState) {
        ChatImportUiState.Idle -> Unit

        is ChatImportUiState.PendingConfirmation -> {
            var selectedGroupId by remember(uiState.uri, uiState.preselectedGroupId) {
                mutableStateOf(uiState.preselectedGroupId)
            }

            AlertDialog(
                onDismissRequest = onDismiss,
                shape = MaterialTheme.shapes.extraLarge,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "Import WhatsApp chat",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                    text = uiState.displayName ?: "Selected chat export",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Imports last 72h directly from source without saving a copy of the file. Keyword alerts stay silent for imported history.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (watchedGroups.isEmpty()) {
                            Text(
                                text = "No watched groups are turned on yet. Turn on a group in Groups first, then run Import chat file.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Choose which watched group this export belongs to:",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 260.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(watchedGroups, key = { it.id }) { group ->
                                    val isSelected = selectedGroupId == group.id
                                    val isSuggested = uiState.preselectedGroupId == group.id
                                    Surface(
                                        color = if (isSelected) extended.cardTint else MaterialTheme.colorScheme.surface,
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary else extended.border
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(MaterialTheme.shapes.medium)
                                            .clickable(role = Role.RadioButton) {
                                                selectedGroupId = group.id
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            RadioButton(
                                                selected = isSelected,
                                                onClick = null
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = group.groupName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (group.subject.isNotBlank()) {
                                                    Text(
                                                        text = group.subject,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                            if (isSuggested) {
                                                StatusPill(
                                                    label = "Suggested",
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    if (watchedGroups.isEmpty()) {
                        Button(
                            shape = MaterialTheme.shapes.medium,
                            onClick = onGoToGroups
                        ) {
                            Text("Go to Groups")
                        }
                    } else {
                        Button(
                            shape = MaterialTheme.shapes.medium,
                            enabled = selectedGroupId != null,
                            onClick = { selectedGroupId?.let(onConfirmImport) }
                        ) {
                            Text("Import messages")
                        }
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        shape = MaterialTheme.shapes.medium,
                        onClick = onDismiss
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }

        is ChatImportUiState.Importing -> {
            AlertDialog(
                onDismissRequest = {},
                shape = MaterialTheme.shapes.extraLarge,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "Importing chat",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            text = "Reading last 72h messages for ${uiState.groupName}...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {}
            )
        }

        is ChatImportUiState.Completed -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = MaterialTheme.shapes.extraLarge,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "Import complete",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Group: ${uiState.groupName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            color = extended.okContainer,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, extended.okRail.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${uiState.summary.importedCount} imported, ${uiState.summary.duplicatesSkipped} duplicates skipped, ${uiState.summary.vaultItemsSaved} vault items saved",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                color = extended.onOkContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        if (uiState.candidateLinesIn72h == 0) {
                            Text(
                                text = "No messages from the last 72 hours were found in this export.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        shape = MaterialTheme.shapes.medium,
                        onClick = { onViewImportedGroup(uiState.groupId) }
                    ) {
                        Text("View messages")
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        shape = MaterialTheme.shapes.medium,
                        onClick = onDismiss
                    ) {
                        Text("Done")
                    }
                }
            )
        }

        is ChatImportUiState.Failed -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                shape = MaterialTheme.shapes.extraLarge,
                containerColor = MaterialTheme.colorScheme.surface,
                title = {
                    Text(
                        text = "Could not import chat",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Text(
                        text = uiState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        shape = MaterialTheme.shapes.medium,
                        onClick = onDismiss
                    ) {
                        Text("OK")
                    }
                }
            )
        }
    }
}
