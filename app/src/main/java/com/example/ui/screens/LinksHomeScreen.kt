package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LinkCategory
import com.example.model.LinkPlatform
import com.example.model.SavedLink
import com.example.model.UiState
import com.example.ui.components.PlatformIconTile
import com.example.ui.components.PlatformPill
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LenxwaDeepViolet
import com.example.ui.theme.LenxwaViolet
import com.example.ui.theme.VerifiedEmerald

@Composable
fun LinksHomeScreen(
    allLinksState: UiState<List<SavedLink>>,
    filteredLinksState: UiState<List<SavedLink>>,
    searchQuery: String,
    selectedCategory: LinkCategory,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (LinkCategory) -> Unit,
    onAutoCreateInstant: (LinkPlatform?, String) -> Unit,
    onQuickCreate: (LinkPlatform) -> Unit,
    onCopyLink: (SavedLink) -> Unit,
    onShareLink: (SavedLink) -> Unit,
    onShowQr: (SavedLink) -> Unit,
    onOpenLink: (SavedLink) -> Unit,
    onEditLink: (SavedLink) -> Unit,
    onTogglePin: (SavedLink) -> Unit,
    onDeleteLink: (SavedLink) -> Unit,
    modifier: Modifier = Modifier,
) {
    var linkPendingDelete by remember { mutableStateOf<SavedLink?>(null) }
    var autoTopic by remember { mutableStateOf("") }
    var selectedAutoPlatform by remember { mutableStateOf<LinkPlatform?>(null) }

    val totalCount = (allLinksState as? UiState.Success)?.data?.size ?: 0
    val pinnedCount = (allLinksState as? UiState.Success)?.data?.count { it.pinned } ?: 0
    val totalUses = (allLinksState as? UiState.Success)?.data?.sumOf { it.clickCount } ?: 0L

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero Metrics Banner
            item(key = "hero_banner") {
                LenxwaStatsBanner(
                    totalLinks = totalCount,
                    pinnedLinks = pinnedCount,
                    totalUses = totalUses
                )
            }

            // 1-Tap Auto-Create Card (no manual link input required)
            item(key = "auto_create_magic") {
                AutoCreateMagicCard(
                    topic = autoTopic,
                    selectedPlatform = selectedAutoPlatform,
                    onTopicChange = { autoTopic = it.take(80) },
                    onSelectPlatform = { selectedAutoPlatform = it },
                    onGenerateNow = {
                        onAutoCreateInstant(selectedAutoPlatform, autoTopic)
                        autoTopic = ""
                    }
                )
            }

            // Search & Filter Controls
            item(key = "search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text(stringResource(R.string.search_links_hint)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Filled.Clear,
                                        contentDescription = "مسح البحث"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_links_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinkCategory.entries.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { onSelectCategory(category) },
                                label = { Text(category.arabicLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("filter_chip_${category.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            when (filteredLinksState) {
                is UiState.Loading -> {
                    item(key = "loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "error") {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = filteredLinksState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val itemsList = filteredLinksState.data
                    if (itemsList.isEmpty()) {
                        item(key = "empty") {
                            EmptyLinksCard(
                                isFiltered = searchQuery.isNotBlank() || selectedCategory != LinkCategory.ALL,
                                onResetFilters = {
                                    onSearchQueryChange("")
                                    onSelectCategory(LinkCategory.ALL)
                                },
                                onAutoQuickCreate = { platform ->
                                    onAutoCreateInstant(platform, "")
                                },
                                onOpenManualCreate = { onQuickCreate(LinkPlatform.CUSTOM_HTTPS) }
                            )
                        }
                    } else {
                        items(items = itemsList, key = { it.id }) { link ->
                            SavedLinkCard(
                                link = link,
                                onCopy = { onCopyLink(link) },
                                onShare = { onShareLink(link) },
                                onQr = { onShowQr(link) },
                                onOpen = { onOpenLink(link) },
                                onEdit = { onEditLink(link) },
                                onTogglePin = { onTogglePin(link) },
                                onRequestDelete = { linkPendingDelete = link }
                            )
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(76.dp))
            }
        }
    }

    linkPendingDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { linkPendingDelete = null },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = {
                Text("${stringResource(R.string.delete_confirm_body)}\n(${pending.title})")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteLink(pending)
                        linkPendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_link_button")
                ) {
                    Text(stringResource(R.string.delete_link))
                }
            },
            dismissButton = {
                TextButton(onClick = { linkPendingDelete = null }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}

@Composable
private fun LenxwaStatsBanner(
    totalLinks: Int,
    pinnedLinks: Int,
    totalUses: Long,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(LenxwaViolet, LenxwaDeepViolet)
                )
            )
            .padding(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "خزنة روابطك الذكية",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "جميع الروابط مفحوصة ومشفّرة بـ HTTPS",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.White.copy(alpha = 0.18f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = Color(0xFFA7F3D0),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "محمي",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile(label = "الروابط", value = totalLinks.toString(), modifier = Modifier.weight(1f))
                MetricTile(label = "المثبتة", value = pinnedLinks.toString(), modifier = Modifier.weight(1f))
                MetricTile(label = "المشاركات", value = totalUses.toString(), modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun AutoCreateMagicCard(
    topic: String,
    selectedPlatform: LinkPlatform?,
    onTopicChange: (String) -> Unit,
    onSelectPlatform: (LinkPlatform?) -> Unit,
    onGenerateNow: () -> Unit,
) {
    val quickOptions: List<LinkPlatform?> = listOf(
        null,
        LinkPlatform.TELEGRAM_CHANNEL,
        LinkPlatform.TELEGRAM_INVITE,
        LinkPlatform.WHATSAPP_GROUP,
        LinkPlatform.WHATSAPP_DIRECT,
        LinkPlatform.INSTAGRAM,
        LinkPlatform.TIKTOK,
        LinkPlatform.YOUTUBE,
        LinkPlatform.CUSTOM_HTTPS
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.auto_create_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.auto_create_card_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = topic,
                onValueChange = onTopicChange,
                placeholder = { Text(stringResource(R.string.auto_create_topic_hint)) },
                singleLine = true,
                trailingIcon = {
                    if (topic.isNotEmpty()) {
                        IconButton(onClick = { onTopicChange("") }) {
                            Icon(
                                imageVector = Icons.Filled.Clear,
                                contentDescription = "مسح"
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auto_create_topic_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickOptions.forEach { option ->
                    val isSelected = selectedPlatform == option
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectPlatform(option) },
                        label = {
                            Text(option?.shortBadge ?: stringResource(R.string.auto_smart_choice))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag(
                            "auto_chip_${option?.name?.lowercase() ?: "smart"}"
                        )
                    )
                }
            }

            Button(
                onClick = onGenerateNow,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("auto_create_instant_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.auto_create_action),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun EmptyLinksCard(
    isFiltered: Boolean,
    onResetFilters: () -> Unit,
    onAutoQuickCreate: (LinkPlatform) -> Unit,
    onOpenManualCreate: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Link,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = if (isFiltered) "لا توجد نتائج مطابقة لبحثك" else stringResource(R.string.empty_links_title),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isFiltered) "جرّب تغيير كلمة البحث أو الفئة." else stringResource(R.string.empty_links_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (isFiltered) {
                OutlinedButton(onClick = onResetFilters) {
                    Text("إظهار كل الروابط")
                }
            } else {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    QuickTemplateChip(
                        label = stringResource(R.string.quick_start_telegram),
                        onClick = { onAutoQuickCreate(LinkPlatform.TELEGRAM_CHANNEL) },
                        testTag = "quick_telegram_button"
                    )
                    QuickTemplateChip(
                        label = stringResource(R.string.quick_start_whatsapp_group),
                        onClick = { onAutoQuickCreate(LinkPlatform.WHATSAPP_GROUP) },
                        testTag = "quick_wa_group_button"
                    )
                    QuickTemplateChip(
                        label = stringResource(R.string.quick_start_whatsapp_chat),
                        onClick = { onAutoQuickCreate(LinkPlatform.WHATSAPP_DIRECT) },
                        testTag = "quick_wa_direct_button"
                    )
                }
                TextButton(onClick = onOpenManualCreate) {
                    Text("أو تخصيص رابط متقدم")
                }
            }
        }
    }
}

@Composable
private fun QuickTemplateChip(
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .height(48.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun SavedLinkCard(
    link: SavedLink,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onQr: () -> Unit,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onRequestDelete: () -> Unit,
) {
    val platform = link.resolvedPlatform
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (link.pinned) 4.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (link.pinned) 1.5.dp else 1.dp,
                color = if (link.pinned) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(20.dp)
            )
            .testTag("link_card_${link.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PlatformIconTile(platform = platform)

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = link.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlatformPill(platform = platform)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = VerifiedEmerald.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "آمن • ${link.clickCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VerifiedEmerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("pin_link_button_${link.id}")
                ) {
                    Icon(
                        imageVector = if (link.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(if (link.pinned) R.string.unpin_link else R.string.pin_link),
                        tint = if (link.pinned) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = link.url,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                )
            }

            AnimatedVisibility(visible = link.note.isNotBlank()) {
                Text(
                    text = link.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onCopy,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("copy_link_button_${link.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = stringResource(R.string.copy_link),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("share_link_button_${link.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(R.string.share_link)
                        )
                    }
                    IconButton(
                        onClick = onQr,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("qr_link_button_${link.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCode2,
                            contentDescription = stringResource(R.string.qr_code)
                        )
                    }
                    IconButton(
                        onClick = onOpen,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_link_button_${link.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = stringResource(R.string.open_link)
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_link_button_${link.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.edit_link)
                        )
                    }
                    IconButton(
                        onClick = onRequestDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_link_button_${link.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_link),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
