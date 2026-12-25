package com.groupchaos.app.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.groupchaos.app.R
import com.groupchaos.app.data.db.VaultItemEntity
import com.groupchaos.app.photos.MediaStorePhotoMatcher
import com.groupchaos.app.photos.OcrAcademicFlag
import com.groupchaos.app.photos.PhotoAccessLevel
import com.groupchaos.app.photos.PhotoMatchStatus
import com.groupchaos.app.ui.components.EmptyStateCard
import com.groupchaos.app.ui.components.SelectablePillButton
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.CodeTextStyle
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens
import com.groupchaos.app.vault.VaultExtractor
import com.groupchaos.app.vault.VaultItemType

private enum class VaultTypeFilter(val label: String, val targetType: VaultItemType?) {
    ALL("All", null),
    LINKS("Links", VaultItemType.LINK),
    FILES("Files", VaultItemType.FILE),
    PHOTOS("Photos", VaultItemType.PHOTO)
}

@Composable
fun VaultScreen(
    vaultItems: List<VaultItemEntity>,
    photoAccessLevel: PhotoAccessLevel = PhotoAccessLevel.DENIED,
    onScanPhotos: () -> Unit = {},
    onConfirmPhotoMatch: (Long) -> Unit = {},
    onDismissPhotoMatch: (Long) -> Unit = {},
    onOpenPhotoSetup: () -> Unit = {},
    onDeleteItem: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val extended = GroupChaosThemeTokens.colors
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterName by rememberSaveable { mutableStateOf(VaultTypeFilter.ALL.name) }
    var selectedGroupId by rememberSaveable { mutableStateOf<Long?>(null) }
    var feedbackBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val selectedTypeFilter = VaultTypeFilter.entries.firstOrNull { it.name == selectedFilterName }
        ?: VaultTypeFilter.ALL

    val groupOptions = remember(vaultItems) {
        vaultItems
            .distinctBy { it.groupId }
            .map { it.groupId to it.groupName }
    }

    val filteredItems = remember(vaultItems, searchQuery, selectedTypeFilter, selectedGroupId) {
        val q = searchQuery.trim().lowercase()
        vaultItems.filter { item ->
            val matchesType = selectedTypeFilter.targetType == null ||
                item.type == selectedTypeFilter.targetType.name
            val matchesGroup = selectedGroupId == null || item.groupId == selectedGroupId
            val matchesQuery = q.isEmpty() ||
                item.value.lowercase().contains(q) ||
                item.groupName.lowercase().contains(q) ||
                item.sender.lowercase().contains(q)
            matchesType && matchesGroup && matchesQuery
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "vault_intro") {
            Text(
                text = "Saved links, filenames, and photo notices from watched groups. Entries stay here past the 72-hour message cleanup until you delete them.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item(key = "vault_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search links, files, groups, or senders") },
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_search),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_close),
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = extended.border
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Type filter chips (wraps cleanly on large fonts, 48dp touch height)
        item(key = "vault_type_filters") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VaultTypeFilter.entries.forEach { filter ->
                    SelectablePillButton(
                        label = filter.label,
                        selected = selectedTypeFilter == filter,
                        onClick = { selectedFilterName = filter.name }
                    )
                }
            }
        }

        // Group filter chips when items span multiple groups
        if (groupOptions.size > 1) {
            item(key = "vault_group_filters") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SelectablePillButton(
                        label = "All groups",
                        selected = selectedGroupId == null,
                        onClick = { selectedGroupId = null }
                    )
                    groupOptions.forEach { (gId, gName) ->
                        SelectablePillButton(
                            label = gName,
                            selected = selectedGroupId == gId,
                            onClick = { selectedGroupId = gId }
                        )
                    }
                }
            }
        }

        item(key = "vault_count_header") {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "${filteredItems.size} ${if (filteredItems.size == 1) "item" else "items"} saved",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .semantics { heading() }
                )
                val currentFeedback = feedbackBanner
                if (currentFeedback != null) {
                    Text(
                        text = currentFeedback.first,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (currentFeedback.second) MaterialTheme.colorScheme.error else extended.primaryText,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                } else if (vaultItems.any { it.type == VaultItemType.PHOTO.name }) {
                    TextButton(
                        onClick = {
                            if (photoAccessLevel == PhotoAccessLevel.DENIED) {
                                onOpenPhotoSetup()
                            } else {
                                onScanPhotos()
                                feedbackBanner = "Checking MediaStore for photo matches..." to false
                            }
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (photoAccessLevel == PhotoAccessLevel.DENIED) "Set up photo matching" else "Match photos",
                            style = MaterialTheme.typography.labelMedium,
                            color = extended.primaryText
                        )
                    }
                }
            }
        }

        when {
            vaultItems.isEmpty() -> {
                item(key = "vault_empty") {
                    EmptyStateCard(
                        iconRes = R.drawable.ic_nav_vault,
                        title = "Nothing saved in Vault yet",
                        description = "URLs, document filenames, and photo notices captured from watched WhatsApp groups will appear here."
                    )
                }
            }

            filteredItems.isEmpty() -> {
                item(key = "vault_empty_filtered") {
                    EmptyStateCard(
                        iconRes = R.drawable.ic_search,
                        title = "No matching items",
                        description = "Try a different search term or reset the type and group filters.",
                        actionLabel = "Clear filters",
                        onAction = {
                            searchQuery = ""
                            selectedFilterName = VaultTypeFilter.ALL.name
                            selectedGroupId = null
                        }
                    )
                }
            }

            else -> {
                items(filteredItems, key = { it.id }) { item ->
                    VaultItemCard(
                        item = item,
                        onCopyLink = { url ->
                            copyToClipboard(context, url)
                            feedbackBanner = "Copied link" to false
                        },
                        onOpenLink = { url ->
                            openSafeHttpUrl(context, url) { msg ->
                                feedbackBanner = msg to true
                            }
                        },
                        onConfirmMatch = {
                            onConfirmPhotoMatch(item.id)
                            feedbackBanner = "Photo match confirmed" to false
                        },
                        onDismissMatch = {
                            onDismissPhotoMatch(item.id)
                            feedbackBanner = "Photo match dismissed" to false
                        },
                        onDelete = {
                            onDeleteItem(item.id)
                            feedbackBanner = "Removed from Vault" to false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultItemCard(
    item: VaultItemEntity,
    onCopyLink: (String) -> Unit,
    onOpenLink: (String) -> Unit,
    onConfirmMatch: () -> Unit,
    onDismissMatch: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val extended = GroupChaosThemeTokens.colors
    val typeEnum = VaultItemType.fromStored(item.type) ?: VaultItemType.FILE
    val matchStatus = PhotoMatchStatus.fromStored(item.matchStatus)
    val ocrFlags = remember(item.ocrFlags) { OcrAcademicFlag.parse(item.ocrFlags) }
    val thumbnail by produceState<Bitmap?>(initialValue = null, item.matchedUri) {
        val uri = item.matchedUri
        value = if (uri != null) MediaStorePhotoMatcher.loadThumbnail(context, uri, 160) else null
    }
    val iconRes = when (typeEnum) {
        VaultItemType.LINK -> R.drawable.ic_nav_vault
        VaultItemType.FILE -> R.drawable.ic_file
        VaultItemType.PHOTO -> R.drawable.ic_photo
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, extended.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail!!.asImageBitmap(),
                        contentDescription = item.matchedDisplayName ?: "Matched photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            label = typeEnum.label,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        StatusPill(
                            label = item.groupName,
                            containerColor = extended.surfaceSubtle,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            borderColor = extended.border
                        )
                    }

                    if (matchStatus == PhotoMatchStatus.POSSIBLE || matchStatus == PhotoMatchStatus.CONFIRMED || ocrFlags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (matchStatus == PhotoMatchStatus.POSSIBLE) {
                                StatusPill(
                                    label = "Possible match",
                                    containerColor = extended.shiftContainer,
                                    contentColor = extended.onShiftContainer,
                                    borderColor = extended.shiftRail.copy(alpha = 0.4f)
                                )
                            } else if (matchStatus == PhotoMatchStatus.CONFIRMED) {
                                StatusPill(
                                    label = "Confirmed match",
                                    containerColor = extended.okContainer,
                                    contentColor = extended.onOkContainer,
                                    borderColor = extended.okRail.copy(alpha = 0.4f)
                                )
                            }
                            ocrFlags.forEach { flag ->
                                StatusPill(
                                    label = flag.label,
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    Text(
                        text = item.matchedDisplayName ?: item.value,
                        style = if (typeEnum == VaultItemType.LINK) {
                            CodeTextStyle.copy(color = MaterialTheme.colorScheme.onSurface)
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp)
                    )

                    Text(
                        text = "${item.sender} · ${formatTimestamp(item.timestamp)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = extended.border)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (typeEnum == VaultItemType.LINK) {
                        OutlinedButton(
                            onClick = { onCopyLink(item.value) },
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, extended.borderStrong),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_copy),
                                contentDescription = null,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(16.dp)
                            )
                            Text("Copy", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = { onOpenLink(item.value) },
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, extended.borderStrong),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_open_external),
                                contentDescription = null,
                                tint = extended.primaryText,
                                modifier = Modifier
                                    .padding(end = 6.dp)
                                    .size(16.dp)
                            )
                            Text(
                                text = "Open",
                                style = MaterialTheme.typography.labelMedium,
                                color = extended.primaryText
                            )
                        }
                    } else if (typeEnum == VaultItemType.PHOTO && matchStatus == PhotoMatchStatus.POSSIBLE) {
                        Button(
                            onClick = onConfirmMatch,
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Confirm", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onDismissMatch,
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, extended.borderStrong),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Not this", style = MaterialTheme.typography.labelMedium)
                        }
                    } else {
                        Text(
                            text = if (typeEnum == VaultItemType.PHOTO) {
                                if (matchStatus == PhotoMatchStatus.CONFIRMED) "Matched local photo" else "Metadata notice only"
                            } else {
                                "Filename notice only"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_trash),
                        contentDescription = "Delete ${item.value}",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Vault link", text))
}

private fun openSafeHttpUrl(
    context: Context,
    rawUrl: String,
    onMessage: (String) -> Unit
) {
    if (!VaultExtractor.isSafeHttpUrl(rawUrl)) {
        onMessage("Blocked non-HTTP/HTTPS URL")
        return
    }
    val parsed = Uri.parse(rawUrl)
    val scheme = parsed.scheme?.lowercase()
    if (scheme != "http" && scheme != "https") {
        onMessage("Blocked unsupported URL scheme")
        return
    }
    val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onMessage("No browser app found to open link")
    } catch (_: Exception) {
        onMessage("Could not open link")
    }
}
