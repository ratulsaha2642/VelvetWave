package com.example.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.VelvetLibraryBackup
import com.example.data.local.EqPresetEntity
import com.example.data.model.AudioOutputDeviceInfo
import com.example.data.model.EqualizerState
import com.example.data.model.SignalPathInfo
import com.example.domain.AudioCodecCatalog
import com.example.settings.DeviceAudioProfile
import com.example.settings.InterfaceDensity
import com.example.settings.KeyboardShortcutMap
import com.example.settings.RestoreStrategy
import com.example.settings.SettingsCategoryId
import com.example.settings.SettingsExportBundle
import com.example.settings.UserSettings
import com.example.ui.components.FormatBadgePill
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetSearchFieldColors
import com.example.ui.theme.velvetSliderColors
import com.example.ui.theme.velvetSwitchColors
import com.example.ui.theme.velvetTextFieldColors
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.LocalVelvetSemanticColors
import com.example.ui.theme.VelvetAccentPresets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun categoryIcon(categoryId: SettingsCategoryId): ImageVector = when (categoryId) {
    SettingsCategoryId.GENERAL -> Icons.Filled.Settings
    SettingsCategoryId.PLAYBACK -> Icons.Filled.PlayCircleOutline
    SettingsCategoryId.AUDIO_OUTPUT -> Icons.Filled.Headphones
    SettingsCategoryId.EQUALIZER_EFFECTS -> Icons.Filled.Equalizer
    SettingsCategoryId.LIBRARY_SCANNING -> Icons.Filled.FolderOpen
    SettingsCategoryId.METADATA_ARTWORK -> Icons.Filled.Tag
    SettingsCategoryId.LYRICS -> Icons.Filled.Lyrics
    SettingsCategoryId.PLAYLISTS -> Icons.AutoMirrored.Filled.QueueMusic
    SettingsCategoryId.APPEARANCE -> Icons.Filled.Palette
    SettingsCategoryId.CONTROLS_SHORTCUTS -> Icons.Filled.Keyboard
    SettingsCategoryId.NOTIFICATIONS_BACKGROUND -> Icons.Filled.Notifications
    SettingsCategoryId.STORAGE_CACHE -> Icons.Filled.Storage
    SettingsCategoryId.BACKUP_RESTORE -> Icons.Filled.Backup
    SettingsCategoryId.PRIVACY_ACCESSIBILITY_ADVANCED -> Icons.Filled.Security
    SettingsCategoryId.ABOUT_SUPPORT -> Icons.Filled.Info
}

@Composable
fun SettingsSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    recentSearches: List<String>,
    onSelectRecent: (String) -> Unit,
    onClearRecent: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = "Search settings",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear search",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = VelvetShapes.searchField,
            colors = velvetSearchFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_search_input")
        )
        if (query.isBlank() && recentSearches.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Recent",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp)
                )
                recentSearches.forEach { term ->
                    FilterChip(
                        selected = false,
                        shape = VelvetShapes.chip,
                        onClick = { onSelectRecent(term) },
                        label = { Text(term, style = MaterialTheme.typography.labelSmall) }
                    )
                }
                TextButton(onClick = onClearRecent) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
fun SettingsCategoryRow(
    categoryId: SettingsCategoryId,
    selected: Boolean,
    compactRail: Boolean = false,
    showChevron: Boolean = !compactRail,
    position: SettingsItemPosition = SettingsItemPosition.ONLY,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalVelvetMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetBg = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        isHovered -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
        else -> Color.Transparent
    }
    val bgColor = if (motion.isLowEndDevice || motion.isReduced || motion.disableAnimations) {
        targetBg
    } else {
        animateColorAsState(targetValue = targetBg, label = "settingsCatBg").value
    }

    val titleColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val subtitleColor = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val rowShape = if (selected || isHovered) CircleShape else RoundedCornerShape(0.dp)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(rowShape)
            .background(bgColor)
            .focusable()
            .hoverable(interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
            .padding(
                horizontal = if (selected || compactRail) 16.dp else 16.dp,
                vertical = if (compactRail) 12.dp else 14.dp
            )
            .testTag("settings_cat_${categoryId.name.lowercase()}")
    ) {
        Icon(
            imageVector = categoryIcon(categoryId),
            contentDescription = null,
            tint = settingsIconTint(selected = selected),
            modifier = Modifier.size(if (compactRail) 20.dp else 22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = categoryId.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!compactRail) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = categoryId.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showChevron) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = subtitleColor.copy(alpha = 0.62f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun SettingsSectionCard(
    title: String,
    subtitle: String? = null,
    density: InterfaceDensity = InterfaceDensity.COMFORTABLE,
    onResetSection: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val verticalPad = if (density == InterfaceDensity.COMPACT) 2.dp else 4.dp
    val containerShape = settingsSectionContainerShape()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, bottom = 6.dp)
        ) {
            Column(modifier = Modifier.weight(1f).semantics { heading() }) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onResetSection != null) {
                TextButton(
                    onClick = onResetSection,
                    shape = CircleShape
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Surface(
            shape = containerShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(vertical = verticalPad)
            ) {
                content()
            }
        }
    }
}

@Composable
fun SettingsHighlightBox(
    settingId: String,
    highlightedSettingId: String?,
    content: @Composable () -> Unit
) {
    val isHighlighted = highlightedSettingId == settingId
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isHighlighted) {
                    Modifier
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f))
                        .padding(horizontal = 10.dp)
                } else {
                    Modifier.padding(horizontal = 16.dp)
                }
            )
            .testTag("setting_row_$settingId")
    ) {
        content()
    }
}

@Composable
fun SettingsSwitchRow(
    settingId: String,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    highlightedSettingId: String? = null,
    enabled: Boolean = true
) {
    SettingsHighlightBox(settingId, highlightedSettingId) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(enabled = enabled) { onCheckedChange(!checked) }
                .padding(vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Normal,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = velvetSwitchColors(),
                thumbContent = if (checked) {
                    {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(SwitchDefaults.IconSize)
                        )
                    }
                } else null,
                modifier = Modifier.testTag("switch_$settingId")
            )
        }
    }
}

@Composable
fun SettingsSliderRow(
    settingId: String,
    title: String,
    subtitle: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    highlightedSettingId: String? = null,
    steps: Int = 0
) {
    SettingsHighlightBox(settingId, highlightedSettingId) {
        Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Normal
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = valueLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(2.dp))
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                colors = velvetSliderColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("slider_$settingId")
            )
        }
    }
}

@Composable
fun <T> SettingsDropdownRow(
    settingId: String,
    title: String,
    subtitle: String,
    selectedLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    highlightedSettingId: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    SettingsHighlightBox(settingId, highlightedSettingId) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { expanded = true }
                    .padding(vertical = 12.dp)
                    .testTag("dropdown_$settingId")
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Normal
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = RoundedCornerShape(18.dp)
            ) {
                options.forEach { (item, label) ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                fontWeight = if (label == selectedLabel) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        trailingIcon = {
                            if (label == selectedLabel) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        onClick = {
                            onSelect(item)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun <T> SettingsSegmentedRow(
    settingId: String,
    title: String,
    subtitle: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    highlightedSettingId: String? = null
) {
    SettingsHighlightBox(settingId, highlightedSettingId) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Normal
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { idx, (value, label) ->
                    SegmentedButton(
                        selected = value == selected,
                        onClick = { onSelect(value) },
                        shape = SegmentedButtonDefaults.itemShape(idx, options.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            activeBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            inactiveContainerColor = Color.Transparent,
                            inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (value == selected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("seg_${settingId}_$idx")
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsActionRow(
    settingId: String,
    title: String,
    subtitle: String,
    icon: ImageVector? = null,
    badge: String? = null,
    destructive: Boolean = false,
    onClick: () -> Unit,
    highlightedSettingId: String? = null
) {
    SettingsHighlightBox(settingId, highlightedSettingId) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp)
                .testTag("action_$settingId")
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(16.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Normal,
                    color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!badge.isNullOrBlank()) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun SettingsStatusRow(
    settingId: String,
    title: String,
    subtitle: String,
    statusLabel: String,
    isPositive: Boolean = true,
    isWarning: Boolean = false,
    highlightedSettingId: String? = null
) {
    val semantic = LocalVelvetSemanticColors.current
    val hasSemanticPill = isWarning || isPositive
    val badgeBg = when {
        isWarning -> semantic.warningContainer
        isPositive -> semantic.successContainer
        else -> Color.Transparent
    }
    val badgeFg = when {
        isWarning -> semantic.onWarningContainer
        isPositive -> semantic.onSuccessContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    SettingsHighlightBox(settingId, highlightedSettingId) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp)
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Normal
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (hasSemanticPill) {
                Surface(shape = CircleShape, color = badgeBg) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            } else {
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = badgeFg
                )
            }
        }
    }
}

@Composable
fun SettingsColorAccentPickerRow(
    settingId: String,
    selectedAccentArgb: Long?,
    onSelectAccent: (Long?) -> Unit,
    highlightedSettingId: String? = null
) {
    val swatches: List<Pair<Long?, String>> = buildList {
        add(null to "Studio")
        addAll(VelvetAccentPresets)
    }
    SettingsHighlightBox(settingId, highlightedSettingId) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 2.dp)) {
            Text(
                text = "Accent Palette",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                "Use neutral Studio ink/platinum or lock a custom accent color",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                swatches.forEach { (argb, label) ->
                    val isSelected = selectedAccentArgb == argb
                    FilterChip(
                        selected = isSelected,
                        shape = CircleShape,
                        onClick = { onSelectAccent(argb) },
                        leadingIcon = {
                            if (argb != null) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb.toInt()))
                                )
                            } else if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsPreviewPanel(
    settings: UserSettings,
    modifier: Modifier = Modifier
) {
    val outerShape = settingsSectionContainerShape()
    Surface(
        shape = outerShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("appearance_live_preview_panel")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Live Preview",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "${settings.themeMode.label} • ${settings.interfaceDensity.label} • ${settings.cardShapeStyle.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(settings.albumArtworkSizeDp.dp.coerceIn(42.dp, 60.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        Icons.Filled.Audiotrack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Midnight Nocturne", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                    Text(
                        if (settings.showMetadataLabels) "Acoustic Sessions • FLAC 24-bit / 96 kHz" else "Acoustic Sessions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}

@Composable
fun SettingsResetConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String = "Reset",
    destructive: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val semantic = LocalVelvetSemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        icon = { Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = if (destructive) MaterialTheme.colorScheme.error else semantic.warning) },
        title = { Text(title) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (destructive) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else ButtonDefaults.buttonColors()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun SettingsImportPreviewDialog(
    bundle: SettingsExportBundle,
    checksumValid: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val semantic = LocalVelvetSemanticColors.current
    val dateStr = remember(bundle.exportedAtMs) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(bundle.exportedAtMs))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("Preview Settings Import") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Format: ${bundle.format} (schema v${bundle.schemaVersion})", style = MaterialTheme.typography.bodySmall)
                Text("Exported: $dateStr • App v${bundle.appVersion}", style = MaterialTheme.typography.bodySmall)
                Text(
                    if (checksumValid) "Integrity Check: Verified (${bundle.checksum.ifBlank { "OK" }})"
                    else "Warning: Checksum mismatch — inspect before importing.",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (checksumValid) semantic.success else semantic.warning
                )
                HorizontalDivider()
                Text("Theme: ${bundle.settings.themeMode.label}", style = MaterialTheme.typography.bodySmall)
                Text("Audio Speed: ${bundle.settings.playbackSpeed}x • Crossfade: ${bundle.settings.crossfadeSeconds}s", style = MaterialTheme.typography.bodySmall)
                Text("Active EQ Preset: ${bundle.settings.activeEqPresetId}", style = MaterialTheme.typography.bodySmall)
                if (bundle.preservedUnknownKeys.isNotEmpty()) {
                    val keyCount = bundle.preservedUnknownKeys.size
                    Text(
                        "Preserves $keyCount ${if (keyCount == 1) "extra field" else "extra fields"}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text("Apply Settings") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun BackupPreviewDialog(
    backup: VelvetLibraryBackup,
    onDismiss: () -> Unit,
    onConfirmRestore: (RestoreStrategy, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit
) {
    var strategy by remember { mutableStateOf(RestoreStrategy.MERGE) }
    var incSettings by remember { mutableStateOf(true) }
    var incTracks by remember { mutableStateOf(true) }
    var incPlaylists by remember { mutableStateOf(true) }
    var incSmart by remember { mutableStateOf(true) }
    var incEq by remember { mutableStateOf(true) }
    val dateStr = remember(backup.createdAtMs) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(backup.createdAtMs))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("Inspect & Restore Backup") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text("Format: ${backup.format} • $dateStr", style = MaterialTheme.typography.bodySmall)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.fillMaxWidth()) {
                    Text("Tracks: ${backup.tracks.size} • Lyrics lines: ${backup.lyrics.size}", style = MaterialTheme.typography.labelSmall)
                    Text("Playlists: ${backup.playlists.size} • Smart Rules: ${backup.smartPlaylists.size}", style = MaterialTheme.typography.labelSmall)
                    Text("EQ Presets: ${backup.eqPresets.size}", style = MaterialTheme.typography.labelSmall)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text("Restore Strategy", style = MaterialTheme.typography.titleSmall)
                RestoreStrategy.entries.forEach { st ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { strategy = st }
                    ) {
                        RadioButton(selected = strategy == st, onClick = { strategy = st })
                        Column {
                            Text(st.label, style = MaterialTheme.typography.bodyMedium)
                            Text(st.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text("Include Categories", style = MaterialTheme.typography.titleSmall)
                CheckboxRow("Settings & Preferences", incSettings) { incSettings = it }
                CheckboxRow("Indexed Tracks & Lyrics (${backup.tracks.size})", incTracks) { incTracks = it }
                CheckboxRow("Playlists (${backup.playlists.size})", incPlaylists) { incPlaylists = it }
                CheckboxRow("Smart Playlist Rules (${backup.smartPlaylists.size})", incSmart) { incSmart = it }
                CheckboxRow("EQ Presets (${backup.eqPresets.size})", incEq) { incEq = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmRestore(strategy, incSettings, incTracks, incPlaylists, incSmart, incEq) },
                enabled = incSettings || incTracks || incPlaylists || incSmart || incEq
            ) {
                Text("Restore Selected")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CheckboxRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable { onCheckedChange(!checked) }
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun ShortcutEditorDialog(
    shortcuts: KeyboardShortcutMap,
    onSave: (KeyboardShortcutMap) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(shortcuts) { mutableStateOf(shortcuts) }
    val conflicts = remember(draft) { draft.conflicts() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("Customize Keyboard Shortcuts") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (conflicts.isNotEmpty()) {
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.errorContainer) {
                        Text(
                            text = "Conflict detected: ${conflicts.joinToString("; ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                ShortcutField("Play / Pause", draft.playPause) { draft = draft.copy(playPause = it) }
                ShortcutField("Next track", draft.nextTrack) { draft = draft.copy(nextTrack = it) }
                ShortcutField("Previous track", draft.previousTrack) { draft = draft.copy(previousTrack = it) }
                ShortcutField("Search library", draft.search) { draft = draft.copy(search = it) }
                ShortcutField("Open Equalizer", draft.openEqualizer) { draft = draft.copy(openEqualizer = it) }
                ShortcutField("Open Lyrics / Now Playing", draft.openLyrics) { draft = draft.copy(openLyrics = it) }
                ShortcutField("Open Settings", draft.openSettings) { draft = draft.copy(openSettings = it) }
                TextButton(onClick = { draft = KeyboardShortcutMap() }) {
                    Text("Reset Default Bindings")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(draft) }, enabled = conflicts.isEmpty()) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ShortcutField(label: String, value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        shape = VelvetShapes.inputField,
        colors = velvetTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun DeviceProfilesDialog(
    profiles: List<DeviceAudioProfile>,
    eqPresets: List<EqPresetEntity>,
    onUpdateProfiles: (List<DeviceAudioProfile>) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(profiles) { mutableStateOf(profiles) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("Output Device EQ Profiles") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    "Assign an EQ preset to activate automatically when that audio output route is active.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                draft.forEachIndexed { idx, profile ->
                    var menuOpen by remember { mutableStateOf(false) }
                    val presetName = eqPresets.firstOrNull { it.id == profile.eqPresetId }?.name ?: "Custom"
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Text(profile.routeLabel, style = MaterialTheme.typography.titleSmall)
                        Box {
                            OutlinedButton(onClick = { menuOpen = true }) {
                                Text(presetName, style = MaterialTheme.typography.labelSmall)
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                eqPresets.forEach { preset ->
                                    DropdownMenuItem(
                                        text = { Text(preset.name) },
                                        onClick = {
                                            val copy = draft.toMutableList()
                                            copy[idx] = profile.copy(
                                                eqPresetId = preset.id,
                                                bassBoostStrength = preset.bassBoostStrength,
                                                preampDb = preset.preampDb
                                            )
                                            draft = copy
                                            menuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onUpdateProfiles(draft) }) { Text("Save Profiles") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun AudioDiagnosticsDialog(
    signalPath: SignalPathInfo?,
    eqState: EqualizerState,
    outputDevices: List<AudioOutputDeviceInfo>,
    ecoHiFiMode: Boolean,
    onDismiss: () -> Unit
) {
    val codecCaps = remember { AudioCodecCatalog.probeDeviceCodecSupport() }
    val semantic = LocalVelvetSemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("Audio Diagnostics") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                DiagLine("Playback Engine", "Media3 ExoPlayer")
                DiagLine("Active Route", signalPath?.outputDeviceLabel ?: outputDevices.firstOrNull()?.name ?: "Device Speaker")
                DiagLine("Output Mode", if (ecoHiFiMode) "Eco Mode" else "Standard")
                DiagLine("Equalizer", if (eqState.hardwareAvailable) "Active (${eqState.bandFrequenciesHz.size} bands)" else "Off")
                if (signalPath != null) {
                    HorizontalDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FormatBadgePill(
                            codec = signalPath.codec,
                            sampleRateHz = signalPath.sampleRateHz,
                            bitDepth = signalPath.bitDepth,
                            bitrateKbps = signalPath.bitrateKbps,
                            isLive = signalPath.isLiveFormatDetected
                        )
                        if (signalPath.isLiveFormatDetected) {
                            Text("Live", style = MaterialTheme.typography.labelSmall, color = semantic.success)
                        }
                    }
                    DiagLine("Quality Tier", signalPath.qualityTier.label)
                    if (signalPath.decoderMimeType.isNotBlank()) DiagLine("MIME Type", signalPath.decoderMimeType)
                    if (signalPath.sampleRateHz > 0) DiagLine("Sample Rate", "${AudioCodecCatalog.formatSampleRateKhz(signalPath.sampleRateHz)} (${signalPath.sampleRateHz} Hz)")
                    if (signalPath.bitDepth > 0) DiagLine("Bit Depth", "${signalPath.bitDepth}-bit")
                    if (signalPath.bitrateKbps > 0) DiagLine("Bitrate", "${signalPath.bitrateKbps} kbps")
                    DiagLine("Channels", signalPath.channelLabel)
                    DiagLine("Session ID", "#${signalPath.audioSessionId}")
                } else {
                    Text("Play any song to see live codec and output info.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider()
                Text("Device Codec Support", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                codecCaps.forEach { cap ->
                    val statusLabel = when {
                        cap.hardwareAccelerated -> "HW"
                        cap.supported -> "SW"
                        else -> "N/A"
                    }
                    val statusColor = when {
                        cap.hardwareAccelerated -> semantic.success
                        cap.supported -> semantic.info
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cap.displayName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            Text(cap.tierRange, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = statusColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                HorizontalDivider()
                Text("Connected Outputs (${outputDevices.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                outputDevices.forEach { d ->
                    val maxRate = d.sampleRatesHz.maxOrNull()?.let { "max ${it / 1000} kHz" } ?: "Standard PCM"
                    DiagLine(d.name, maxRate)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun DiagLine(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun CapabilitiesMatrixDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("Feature Support") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                MatrixItem("Audio Formats", "Plays compact voice codecs (AMR, AMR-WB, GSM, Speex), everyday formats (Opus, Vorbis, AAC, HE-AAC, MP3, WMA), surround (AC-3, E-AC-3, DTS), and lossless/Hi-Res (FLAC, ALAC, WAV, AIFF, WavPack, APE, DSD/DSF/DFF).")
                MatrixItem("System Features", "Bluetooth, USB, and speaker routing, lock-screen controls, and battery saver follow Android.")
                MatrixItem("Hardware Limits", "Specialty formats like DSD, DTS, or APE depend on your device's built-in decoders. Check Audio Diagnostics for live status.")
                MatrixItem("Privacy", "Everything stays on this device with no tracking or online lookups.")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun MatrixItem(heading: String, body: String) {
    Column {
        Text(heading, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun OpenSourceLicensesDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("Open-Source Licenses") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("VelvetWave v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                Text("• Jetpack Compose & Material 3 (Apache 2.0)", style = MaterialTheme.typography.bodySmall)
                Text("• AndroidX Media3 ExoPlayer & MediaSession (Apache 2.0)", style = MaterialTheme.typography.bodySmall)
                Text("• AndroidX Room Persistence Library (Apache 2.0)", style = MaterialTheme.typography.bodySmall)
                Text("• AndroidX DataStore Preferences (Apache 2.0)", style = MaterialTheme.typography.bodySmall)
                Text("• Kotlinx Serialization JSON (Apache 2.0)", style = MaterialTheme.typography.bodySmall)
                Text("• Coil Compose Image Loading (Apache 2.0)", style = MaterialTheme.typography.bodySmall)
                Text("• Outfit, Plus Jakarta Sans & Roboto Mono Fonts (SIL OFL / Apache 2.0)", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
