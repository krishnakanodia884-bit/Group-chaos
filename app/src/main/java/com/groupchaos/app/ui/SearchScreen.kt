package com.groupchaos.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.groupchaos.app.R
import com.groupchaos.app.cards.CardPresentationLogic
import com.groupchaos.app.cards.CardStatus
import com.groupchaos.app.cards.CardType
import com.groupchaos.app.data.db.ScheduleCardEntity
import com.groupchaos.app.data.db.ScheduleCardWithHistory
import com.groupchaos.app.data.db.VaultItemEntity
import com.groupchaos.app.search.OfflineSearchEngine
import com.groupchaos.app.search.OfflineSearchEngine.SearchResultItem
import com.groupchaos.app.ui.components.EmptyStateCard
import com.groupchaos.app.ui.components.SelectablePillButton
import com.groupchaos.app.ui.components.StatusPill
import com.groupchaos.app.ui.theme.CodeTextStyle
import com.groupchaos.app.ui.theme.GroupChaosThemeTokens
import com.groupchaos.app.vault.VaultItemType

private val STARTER_QUERIES = listOf(
    "kal ki lab",
    "DBMS deadline",
    "pdf",
    "cancelled"
)

@Composable
fun SearchScreen(
    cardsWithHistory: List<ScheduleCardWithHistory>,
    vaultItems: List<VaultItemEntity>,
    onOpenCard: (ScheduleCardEntity) -> Unit,
    onOpenVaultItem: (VaultItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val extended = GroupChaosThemeTokens.colors
    val keyboardController = LocalSoftwareKeyboardController.current
    var query by rememberSaveable { mutableStateOf("") }
    val today = remember(cardsWithHistory) { CardPresentationLogic.todayLocalDate() }

    val activeCardCount = remember(cardsWithHistory) {
        cardsWithHistory.count {
            it.card.mergedIntoCardId == null && it.card.status != CardStatus.DISMISSED.name
        }
    }

    val trimmedQuery = query.trim()
    val results = remember(trimmedQuery, cardsWithHistory, vaultItems, today) {
        if (trimmedQuery.isEmpty()) {
            emptyList()
        } else {
            OfflineSearchEngine.search(
                query = trimmedQuery,
                cards = cardsWithHistory,
                vaultItems = vaultItems,
                today = today
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search schedules, deadlines, links, or files") },
            leadingIcon = {
                Icon(
                    painter = painterResource(id = R.drawable.ic_search),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { query = "" },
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
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = { keyboardController?.hide() }
            ),
            shape = MaterialTheme.shapes.small,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = extended.border
            ),
            modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "suggestions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Try asking",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        STARTER_QUERIES.forEach { suggestion ->
                            SelectablePillButton(
                                label = suggestion,
                                selected = trimmedQuery.equals(suggestion, ignoreCase = true),
                                onClick = {
                                    query = suggestion
                                    keyboardController?.hide()
                                }
                            )
                        }
                    }
                }
            }

            if (trimmedQuery.isEmpty()) {
                item(key = "initial_guidance") {
                    EmptyStateCard(
                        iconRes = R.drawable.ic_search,
                        title = "Search offline across cards & Vault",
                        description = "Ask in English or Hinglish — like \"kal ki lab\", \"aaj ki class\", \"CS301 venue\", \"DBMS deadline\", or \"assignment pdf\". Currently indexing $activeCardCount active cards and ${vaultItems.size} saved Vault items on this device."
                    )
                }
            } else if (results.isEmpty()) {
                item(key = "empty_results") {
                    EmptyStateCard(
                        iconRes = R.drawable.ic_search,
                        title = "Nothing found for \"$trimmedQuery\"",
                        description = "Try a course name, relative date like \"kal\" or \"Friday\", or a file extension like \"pdf\".",
                        actionLabel = "Clear search",
                        onAction = { query = "" }
                    )
                }
            } else {
                item(key = "result_count") {
                    Text(
                        text = "${results.size} ${if (results.size == 1) "match" else "matches"}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.semantics { heading() }
                    )
                }

                items(
                    items = results,
                    key = { hit ->
                        when (hit) {
                            is SearchResultItem.CardHit -> "card_${hit.cardWithHistory.card.id}"
                            is SearchResultItem.VaultHit -> "vault_${hit.item.id}"
                        }
                    }
                ) { hit ->
                    when (hit) {
                        is SearchResultItem.CardHit -> {
                            SearchCardHitRow(
                                hit = hit,
                                onClick = { onOpenCard(hit.cardWithHistory.card) }
                            )
                        }
                        is SearchResultItem.VaultHit -> {
                            SearchVaultHitRow(
                                hit = hit,
                                onClick = { onOpenVaultItem(hit.item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchCardHitRow(
    hit: SearchResultItem.CardHit,
    onClick: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    val card = hit.cardWithHistory.card
    val badgeLabel = if (card.type == CardType.DEADLINE.name) "Deadline" else "Schedule"
    val badgeIcon = if (card.type == CardType.DEADLINE.name) {
        R.drawable.ic_nav_deadlines
    } else {
        R.drawable.ic_nav_today
    }
    val isCancelled = card.status == CardStatus.CANCELLED.name
    val isUnconfirmed = card.status == CardStatus.UNCONFIRMED.name ||
        card.status == CardStatus.NEEDS_REVIEW.name

    val badgeContainer = when {
        isCancelled -> MaterialTheme.colorScheme.errorContainer
        isUnconfirmed -> extended.shiftContainer
        else -> MaterialTheme.colorScheme.primaryContainer
    }
    val badgeContent = when {
        isCancelled -> MaterialTheme.colorScheme.onErrorContainer
        isUnconfirmed -> extended.onShiftContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val formattedTime = remember(hit.timestampMillis) { formatTimestamp(hit.timestampMillis) }
    val rowDescription = "$badgeLabel: ${card.title}. ${hit.answerText}. ${hit.sourceText}. $formattedTime"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.large)
            .semantics(mergeDescendants = true) {
                contentDescription = rowDescription
            }
            .clickable(role = Role.Button, onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, extended.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(badgeContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = badgeIcon),
                    contentDescription = null,
                    tint = badgeContent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = badgeLabel,
                        containerColor = badgeContainer,
                        contentColor = badgeContent
                    )
                    val tagLabel = card.subject.ifBlank { card.groupName }
                    if (tagLabel.isNotBlank()) {
                        StatusPill(
                            label = tagLabel,
                            containerColor = extended.surfaceSubtle,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            borderColor = extended.border
                        )
                    }
                }

                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = hit.answerText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isCancelled) MaterialTheme.colorScheme.error else extended.primaryText
                )

                Text(
                    text = "${hit.sourceText} · $formattedTime",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SearchVaultHitRow(
    hit: SearchResultItem.VaultHit,
    onClick: () -> Unit
) {
    val extended = GroupChaosThemeTokens.colors
    val item = hit.item
    val typeEnum = VaultItemType.fromStored(item.type) ?: VaultItemType.FILE
    val iconRes = when (typeEnum) {
        VaultItemType.LINK -> R.drawable.ic_nav_vault
        VaultItemType.FILE -> R.drawable.ic_file
        VaultItemType.PHOTO -> R.drawable.ic_photo
    }
    val formattedTime = remember(hit.timestampMillis) { formatTimestamp(hit.timestampMillis) }
    val rowDescription = "${typeEnum.label}: ${hit.answerText}. ${hit.sourceText}. $formattedTime"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(MaterialTheme.shapes.large)
            .semantics(mergeDescendants = true) {
                contentDescription = rowDescription
            }
            .clickable(role = Role.Button, onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, extended.border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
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

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = typeEnum.label,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (item.groupName.isNotBlank()) {
                        StatusPill(
                            label = item.groupName,
                            containerColor = extended.surfaceSubtle,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            borderColor = extended.border
                        )
                    }
                }

                Text(
                    text = hit.answerText,
                    style = if (typeEnum == VaultItemType.LINK) {
                        CodeTextStyle.copy(color = MaterialTheme.colorScheme.onSurface)
                    } else {
                        MaterialTheme.typography.titleMedium
                    },
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = "${hit.sourceText} · $formattedTime",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
