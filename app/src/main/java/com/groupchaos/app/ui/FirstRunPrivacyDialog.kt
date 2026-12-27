package com.groupchaos.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.groupchaos.app.R
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens

@Composable
fun FirstRunPrivacyDialog(
    isFirstRun: Boolean,
    isNotificationAccessGranted: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    val primaryCtaLabel = if (isFirstRun) "Get started" else "Got it"

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 520.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            border = BorderStroke(1.dp, extended.border)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(extended.okContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_lock),
                            contentDescription = null,
                            tint = extended.onOkContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isFirstRun) "Welcome to Group Chaos" else "Privacy & how it works",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                        Text(
                            text = "Local processing • Optional account backup",
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.onOkContainer
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = extended.okContainer,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, extended.okRail.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Your group updates are stored on this phone",
                                style = MaterialTheme.typography.titleSmall,
                                color = extended.onOkContainer
                            )
                            PrivacyBullet("Community keywords are optional and off by default (uses internet permission). Downloading the curated list sends no chats. Only words you explicitly select are sent with a random request ID for review; words can contain names and cannot be recalled through the app. Messages, senders, groups and links are never sent.")
                            PrivacyBullet("Optional account backup uses your email for sign-in and sends appearance settings and the watch words you review. Watch words can contain names. Chats, sender and group details, cards and vault entries stay on the phone. You can delete account-owned cloud data in Access.")
                            PrivacyBullet("Rate limiting stores your IP for 1 hour and successful request IDs for at least 24 hours, cleared on a later successful new submission. IDs in the review queue remain until the developer removes them; provider logs and backups follow Supabase's retention policy.")
                            PrivacyBullet("Only watched groups are saved: every WhatsApp group starts off by default until you turn it on.")
                            PrivacyBullet("72-hour auto-cleanup: raw chat message text and extra context snippets are deleted or redacted after 72 hours.")
                            PrivacyBullet("Vault items and cards keep details such as links, sender, group, time and a short <=120-char source excerpt until deleted.")
                            PrivacyBullet("Delete all data in Access clears locally stored app data; it does not recall words already submitted anonymously.")
                        }
                    }

                    Text(
                        text = "Permissions & what they do",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )

                    PermissionSummaryCard(
                        title = "Notification access",
                        badgeLabel = if (isNotificationAccessGranted) "Core • Granted" else "Core",
                        badgeContainer = if (isNotificationAccessGranted) extended.okContainer else MaterialTheme.colorScheme.primaryContainer,
                        badgeContent = if (isNotificationAccessGranted) extended.onOkContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                        description = "Reads incoming WhatsApp notifications locally so you can pick which groups to watch. Does not read WhatsApp's database or other apps."
                    )

                    PermissionSummaryCard(
                        title = "Photo access",
                        badgeLabel = "Optional",
                        badgeContainer = extended.surfaceSubtle,
                        badgeContent = MaterialTheme.colorScheme.onSurfaceVariant,
                        description = "Used only if you want to match saved photo alerts with local MediaStore images and run on-device OCR."
                    )

                    PermissionSummaryCard(
                        title = "Floating side panel",
                        badgeLabel = "Optional",
                        badgeContainer = extended.surfaceSubtle,
                        badgeContent = MaterialTheme.colorScheme.onSurfaceVariant,
                        description = "Shows a small draggable tab over WhatsApp for quick updates. Uses overlay permission only—never accessibility or screen capture."
                    )

                    PermissionSummaryCard(
                        title = "Calendar",
                        badgeLabel = "No permission",
                        badgeContainer = extended.okContainer,
                        badgeContent = extended.onOkContainer,
                        description = "Opens your calendar app with event details and a short source excerpt. Your calendar app receives this information. No calendar permission is requested."
                    )
                }

                HorizontalDivider(color = extended.border)

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isNotificationAccessGranted) {
                        OutlinedButton(
                            onClick = onOpenNotificationSettings,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, extended.borderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = extended.primaryText
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_nav_access),
                                contentDescription = null,
                                tint = extended.primaryText,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(18.dp)
                            )
                            Text(
                                text = "Open Notification Access",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = primaryCtaLabel,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PrivacyBullet(text: String) {
    val extended = GroupChaosThemeTokens.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodySmall,
            color = extended.onOkContainer
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = extended.onOkContainer,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun PermissionSummaryCard(
    title: String,
    badgeLabel: String,
    badgeContainer: androidx.compose.ui.graphics.Color,
    badgeContent: androidx.compose.ui.graphics.Color,
    description: String
) {
    val extended = GroupChaosThemeTokens.colors
    Surface(
        color = extended.cardTint,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, extended.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatusPill(
                    label = badgeLabel,
                    containerColor = badgeContainer,
                    contentColor = badgeContent
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
