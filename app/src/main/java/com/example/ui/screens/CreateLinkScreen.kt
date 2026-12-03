package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.LinkPlatform
import com.example.security.LinkBuildResult
import com.example.ui.components.PlatformIconTile
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.VerifiedEmerald
import com.example.viewmodel.LinkBuilderFormState

@Composable
fun CreateLinkScreen(
    formState: LinkBuilderFormState,
    onSelectPlatform: (LinkPlatform) -> Unit,
    onTitleChange: (String) -> Unit,
    onRawTargetChange: (String) -> Unit,
    onExtraParamChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onTogglePinned: (Boolean) -> Unit,
    onUtmSourceChange: (String) -> Unit,
    onUtmMediumChange: (String) -> Unit,
    onUtmCampaignChange: (String) -> Unit,
    onAutoFillForm: () -> Unit,
    onSaveClick: () -> Unit,
    onCancelEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showUtmSection by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (formState.editingLinkId != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "وضع تعديل الرابط",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        TextButton(onClick = onCancelEdit) {
                            Text(stringResource(R.string.cancel_edit))
                        }
                    }
                }
            }

            // Platform Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1. اختر نوع الرابط أو المنصة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LinkPlatform.entries.forEach { platform ->
                        val selected = platform == formState.platform
                        PlatformChoiceCard(
                            platform = platform,
                            selected = selected,
                            onClick = { onSelectPlatform(platform) }
                        )
                    }
                }
            }

            // Guided Input Form
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "2. بيانات ${formState.platform.arabicName}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formState.platform.helperText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = formState.title,
                        onValueChange = onTitleChange,
                        label = { Text("اسم تعريفي للرابط (مثال: قناتي الرئيسية)") },
                        placeholder = { Text(formState.platform.arabicName) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("link_title_input")
                    )

                    FilledTonalButton(
                        onClick = onAutoFillForm,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("auto_fill_target_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.auto_fill_target_action))
                    }

                    OutlinedTextField(
                        value = formState.rawTarget,
                        onValueChange = onRawTargetChange,
                        label = { Text("${formState.platform.inputLabel} (اختياري — يُنشأ تلقائياً)") },
                        placeholder = {
                            Text(
                                text = formState.platform.inputPlaceholder,
                                fontFamily = JetBrainsMonoFontFamily
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("link_target_input")
                    )

                    if (formState.platform.supportsExtraParam) {
                        OutlinedTextField(
                            value = formState.extraParam,
                            onValueChange = onExtraParamChange,
                            label = { Text(formState.platform.extraParamLabel) },
                            placeholder = { Text(formState.platform.extraParamPlaceholder) },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("link_extra_param_input")
                        )
                    }

                    if (formState.platform == LinkPlatform.CUSTOM_HTTPS) {
                        OutlinedButton(
                            onClick = { showUtmSection = !showUtmSection },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("وسوم التتبع التسويقي (UTM اختيارية)")
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = if (showUtmSection) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = null
                            )
                        }

                        AnimatedVisibility(visible = showUtmSection) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = formState.utmSource,
                                    onValueChange = onUtmSourceChange,
                                    label = { Text("utm_source (مثال: telegram)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = formState.utmMedium,
                                    onValueChange = onUtmMediumChange,
                                    label = { Text("utm_medium (مثال: bio)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = formState.utmCampaign,
                                    onValueChange = onUtmCampaignChange,
                                    label = { Text("utm_campaign (مثال: launch_2026)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = formState.note,
                        onValueChange = onNoteChange,
                        label = { Text("ملاحظة قصيرة (اختياري)") },
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("link_note_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تثبيت الرابط في أعلى القائمة",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Switch(
                            checked = formState.pinned,
                            onCheckedChange = onTogglePinned,
                            modifier = Modifier.testTag("link_pinned_switch")
                        )
                    }
                }
            }

            // Live Security & Output Preview
            LiveLinkPreviewCard(
                rawTarget = formState.rawTarget,
                preview = formState.livePreview
            )

            if (formState.formError != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = formState.formError,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            val canSave = !formState.isSaving &&
                (formState.rawTarget.isBlank() || formState.livePreview is LinkBuildResult.Valid)

            Button(
                onClick = onSaveClick,
                enabled = canSave,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_link_button")
            ) {
                if (formState.isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(
                        imageVector = if (formState.rawTarget.isBlank() && formState.editingLinkId == null) {
                            Icons.Filled.AutoAwesome
                        } else {
                            Icons.Filled.Save
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            when {
                                formState.editingLinkId != null -> R.string.update_link_action
                                formState.rawTarget.isBlank() -> R.string.save_auto_link_action
                                else -> R.string.save_link_action
                            }
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(72.dp))
        }
    }
}

@Composable
private fun PlatformChoiceCard(
    platform: LinkPlatform,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) platform.accentColor.copy(alpha = 0.16f)
        else MaterialTheme.colorScheme.surface,
        tonalElevation = if (selected) 3.dp else 1.dp,
        modifier = Modifier
            .width(126.dp)
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) platform.accentColor else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .testTag("platform_choice_${platform.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PlatformIconTile(platform = platform, size = 42.dp)
            Text(
                text = platform.arabicName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LiveLinkPreviewCard(
    rawTarget: String,
    preview: LinkBuildResult,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = when {
                    rawTarget.isBlank() -> MaterialTheme.colorScheme.outlineVariant
                    preview is LinkBuildResult.Valid -> VerifiedEmerald.copy(alpha = 0.6f)
                    else -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                },
                shape = RoundedCornerShape(20.dp)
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
                Icon(
                    imageVector = when {
                        rawTarget.isBlank() -> Icons.Filled.Shield
                        preview is LinkBuildResult.Valid -> Icons.Filled.CheckCircle
                        else -> Icons.Filled.ErrorOutline
                    },
                    contentDescription = null,
                    tint = when {
                        rawTarget.isBlank() -> MaterialTheme.colorScheme.primary
                        preview is LinkBuildResult.Valid -> VerifiedEmerald
                        else -> MaterialTheme.colorScheme.error
                    },
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "المعاينة الفورية والفحص الأمني",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            when {
                rawTarget.isBlank() -> {
                    Text(
                        text = "يمكنك ترك الحقل فارغاً والضغط على «إنشاء وحفظ رابط تلقائي» أو «توليد رابط تلقائي» ليتم إنشاؤه فوراً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                preview is LinkBuildResult.Valid -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = preview.url,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    preview.securityNotes.forEach { note ->
                        Text(
                            text = "✓ $note",
                            style = MaterialTheme.typography.labelSmall,
                            color = VerifiedEmerald
                        )
                    }
                }

                preview is LinkBuildResult.Invalid -> {
                    Text(
                        text = preview.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
