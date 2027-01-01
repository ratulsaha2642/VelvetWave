package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.ui.unit.DpOffset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.animateFloatingActionButton
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.VelvetShapes

/**
 * Shared Material 3 Expressive component adapters backed by androidx.compose.material3 1.4.0-alpha15
 * with automatic reduced-motion / eco-mode / low-end fallbacks.
 */

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetLoadingIndicator(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    contained: Boolean = false
) {
    val motion = LocalVelvetMotion.current
    if (motion.disableAnimations || motion.isExtremeLowEnd) {
        CircularProgressIndicator(
            color = color,
            strokeWidth = 2.dp,
            modifier = modifier
        )
    } else if (contained) {
        ContainedLoadingIndicator(
            indicatorColor = color,
            modifier = modifier
        )
    } else {
        LoadingIndicator(
            color = color,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetWavyLinearProgress(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    isPlaying: Boolean = true,
    height: Dp = 6.dp
) {
    val motion = LocalVelvetMotion.current
    if (motion.disableAnimations || motion.isExtremeLowEnd || motion.ecoMode) {
        LinearProgressIndicator(
            progress = progress,
            color = color,
            trackColor = trackColor,
            modifier = modifier.height(height)
        )
    } else {
        LinearWavyProgressIndicator(
            progress = progress,
            color = color,
            trackColor = trackColor,
            amplitude = { p -> if (isPlaying && p > 0.01f && p < 0.99f) 0.7f else 0f },
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetIndeterminateWavyProgress(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    val motion = LocalVelvetMotion.current
    if (motion.disableAnimations || motion.isExtremeLowEnd || motion.ecoMode) {
        LinearProgressIndicator(
            color = color,
            trackColor = trackColor,
            modifier = modifier
        )
    } else {
        LinearWavyProgressIndicator(
            color = color,
            trackColor = trackColor,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetWavyCircularProgress(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    val motion = LocalVelvetMotion.current
    if (motion.disableAnimations || motion.isExtremeLowEnd || motion.ecoMode) {
        CircularProgressIndicator(
            progress = progress,
            color = color,
            trackColor = trackColor,
            modifier = modifier
        )
    } else {
        CircularWavyProgressIndicator(
            progress = progress,
            color = color,
            trackColor = trackColor,
            modifier = modifier
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> VelvetConnectedButtonGroup(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String? = null,
    tagOf: ((T) -> String)? = null
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = modifier.fillMaxWidth()
    ) {
        options.forEachIndexed { index, (value, label) ->
            val isChecked = value == selected
            val shapes = when {
                options.size == 1 -> ToggleButtonDefaults.shapes()
                index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                index == options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            val resolvedTag = tagOf?.invoke(value) ?: testTagPrefix?.let { "${it}_$index" }
            ToggleButton(
                checked = isChecked,
                onCheckedChange = { if (it || !isChecked) onSelect(value) },
                shapes = shapes,
                colors = ToggleButtonDefaults.toggleButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier
                    .weight(1f)
                    .semantics { role = Role.RadioButton }
                    .let { base ->
                        if (resolvedTag != null) base.testTag(resolvedTag) else base
                    }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isChecked) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetSplitButton(
    label: String,
    leadingIcon: ImageVector,
    onPrimaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    tonal: Boolean = false,
    primaryTestTag: String? = null,
    menuTestTag: String? = null,
    menuContent: @Composable (dismiss: () -> Unit) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val motion = LocalVelvetMotion.current
    val chevronRotation by animateFloatAsState(
        targetValue = if (menuExpanded) 180f else 0f,
        animationSpec = motion.spatialFast(),
        label = "splitBtnChevron"
    )
    SplitButtonLayout(
        modifier = modifier,
        leadingButton = {
            val content: @Composable RowScope.() -> Unit = {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize)
                )
                Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                Text(
                    text = label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            val leadMod = if (primaryTestTag != null) Modifier.testTag(primaryTestTag) else Modifier
            if (tonal) {
                SplitButtonDefaults.TonalLeadingButton(
                    onClick = onPrimaryClick,
                    modifier = leadMod,
                    content = content
                )
            } else {
                SplitButtonDefaults.LeadingButton(
                    onClick = onPrimaryClick,
                    modifier = leadMod,
                    content = content
                )
            }
        },
        trailingButton = {
            val trailMod = Modifier
                .semantics {
                    stateDescription = if (menuExpanded) "Expanded" else "Collapsed"
                    contentDescription = "More options"
                }
                .let { if (menuTestTag != null) it.testTag(menuTestTag) else it }
            val trailContent: @Composable RowScope.() -> Unit = {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(SplitButtonDefaults.TrailingIconSize)
                        .graphicsLayer { rotationZ = chevronRotation }
                )
                VelvetDropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    menuContent { menuExpanded = false }
                }
            }
            if (tonal) {
                SplitButtonDefaults.TonalTrailingButton(
                    checked = menuExpanded,
                    onCheckedChange = { menuExpanded = it },
                    modifier = trailMod,
                    content = trailContent
                )
            } else {
                SplitButtonDefaults.TrailingButton(
                    checked = menuExpanded,
                    onCheckedChange = { menuExpanded = it },
                    modifier = trailMod,
                    content = trailContent
                )
            }
        }
    )
}

data class VelvetFabMenuAction(
    val icon: ImageVector,
    val label: String,
    val testTag: String? = null,
    val onClick: () -> Unit
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetFabMenu(
    actions: List<VelvetFabMenuAction>,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    contentDescriptionText: String = "Quick actions"
) {
    FloatingActionButtonMenu(
        expanded = expanded,
        modifier = modifier,
        button = {
            ToggleFloatingActionButton(
                checked = expanded,
                onCheckedChange = onExpandedChange,
                modifier = Modifier
                    .semantics {
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                        contentDescription = contentDescriptionText
                    }
                    .animateFloatingActionButton(
                        visible = visible || expanded,
                        alignment = Alignment.BottomEnd
                    )
                    .testTag("velvet_fab_menu_toggle")
            ) {
                val iconVector by remember {
                    derivedStateOf { if (checkedProgress > 0.5f) Icons.Filled.Close else Icons.Filled.Add }
                }
                Icon(
                    imageVector = iconVector,
                    contentDescription = null,
                    modifier = Modifier.animateIcon({ checkedProgress })
                )
            }
        }
    ) {
        actions.forEach { action ->
            FloatingActionButtonMenuItem(
                onClick = {
                    onExpandedChange(false)
                    action.onClick()
                },
                icon = { Icon(action.icon, contentDescription = null) },
                text = { Text(action.label) },
                modifier = if (action.testTag != null) Modifier.testTag(action.testTag) else Modifier
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetFloatingToolbar(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    leadingContent: @Composable RowScope.() -> Unit = {},
    trailingContent: @Composable RowScope.() -> Unit = {},
    content: @Composable RowScope.() -> Unit
) {
    HorizontalFloatingToolbar(
        expanded = expanded,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        content = content,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetExpressiveButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier,
        content = content
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetExpressiveTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier,
        content = content
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetExpressiveOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shapes = ButtonDefaults.shapes(),
        modifier = modifier,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun VelvetTimeDurationPickerDialog(
    title: String,
    initialHours: Int = 0,
    initialMinutes: Int = 30,
    onDismiss: () -> Unit,
    onConfirmMinutes: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialHours.coerceIn(0, 23),
        initialMinute = initialMinutes.coerceIn(0, 59),
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                TimePicker(state = state)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val totalMinutes = (state.hour * 60 + state.minute).coerceAtLeast(1)
                    onConfirmMinutes(totalMinutes)
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.testTag("time_picker_confirm")
            ) {
                Text("Set Timer")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shapes = ButtonDefaults.shapes()
            ) {
                Text("Cancel")
            }
        }
    )
}

/**
 * Unified dropdown / overflow menu used across the entire app so every popup shares
 * identical rounded corners ([VelvetShapes.menu]), surface color, elevation, and hairline border.
 */
@Composable
fun VelvetDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        shape = VelvetShapes.menu,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        shadowElevation = 6.dp,
        border = BorderStroke(
            width = com.example.ui.theme.VelvetDimensions.hairline,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)
        ),
        modifier = modifier,
        content = content
    )
}
