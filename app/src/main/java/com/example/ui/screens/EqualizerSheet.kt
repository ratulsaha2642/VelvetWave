package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.EqPresetEntity
import com.example.data.model.EqualizerState
import com.example.player.DeviceProfileMatcher
import com.example.player.ParametricEqResampler
import com.example.settings.DeviceAudioProfile
import com.example.ui.components.VelvetBottomSheetHeader
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetSliderColors
import com.example.ui.theme.velvetSwitchColors
import com.example.ui.theme.velvetTextFieldColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EqualizerSheet(
    eqState: EqualizerState,
    presets: List<EqPresetEntity>,
    modifier: Modifier = Modifier,
    activeDeviceKey: String = "SPEAKER",
    activeDeviceLabel: String = "Device Speaker",
    activeRouteKey: String = "SPEAKER",
    deviceProfiles: List<DeviceAudioProfile> = emptyList(),
    autoSwitchDeviceProfiles: Boolean = true,
    ecoMode: Boolean = false,
    onDismiss: () -> Unit,
    onSetEnabled: (Boolean) -> Unit,
    onSetBandLevel: (Int, Int, Boolean) -> Unit,
    onSetFine10BandMode: (Boolean) -> Unit = {},
    onSetTenBandLevel: (Int, Int, Boolean) -> Unit = { _, _, _ -> },
    onSetParametricQ: (Float) -> Unit = {},
    onSetBassBoost: (Int) -> Unit,
    onSetVirtualizer: (Int) -> Unit,
    onSetPreamp: (Float) -> Unit,
    onSetLoudnessGain: (Int) -> Unit = {},
    onSelectPreset: (EqPresetEntity) -> Unit,
    onResetToFlat: () -> Unit = {},
    onSaveCustomPreset: (String) -> Unit,
    onRenameCustomPreset: (String, String) -> Unit = { _, _ -> },
    onDeleteCustomPreset: (String) -> Unit,
    onSaveDeviceProfile: () -> Unit = {},
    onRemoveDeviceProfile: () -> Unit = {}
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var renamingPreset by remember { mutableStateOf<EqPresetEntity?>(null) }
    val spacing = LocalVelvetSpacing.current
    val activeCustomPreset = presets.firstOrNull { it.id == eqState.activePresetId && !it.isBuiltIn }
    val resolvedDeviceProfile = remember(deviceProfiles, activeDeviceKey, activeDeviceLabel, activeRouteKey) {
        DeviceProfileMatcher.resolveProfile(
            profiles = deviceProfiles,
            activeDeviceKey = activeDeviceKey,
            activeDeviceLabel = activeDeviceLabel,
            activeRouteKey = activeRouteKey
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = spacing.xl)
            .padding(bottom = spacing.xl)
    ) {
        VelvetBottomSheetHeader(
            title = stringResource(R.string.eq_title),
            subtitle = when {
                ecoMode -> "Bypassed in Eco Battery Mode"
                eqState.enabled && eqState.fine10BandMode -> "Active • 10-band parametric"
                eqState.enabled -> "Active • ${eqState.bandFrequenciesHz.size} bands"
                else -> "Off"
            },
            onClose = onDismiss,
            closeTestTag = "eq_close_button",
            trailingActions = {
                IconButton(
                    onClick = onResetToFlat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("eq_reset_button")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = "Reset Equalizer to Flat")
                }
                Switch(
                    checked = eqState.enabled && !ecoMode,
                    onCheckedChange = onSetEnabled,
                    colors = velvetSwitchColors(),
                    modifier = Modifier.testTag("eq_enable_switch")
                )
                Spacer(Modifier.width(spacing.xs))
            }
        )

        Spacer(Modifier.height(spacing.sm))

        DeviceEqProfileCard(
            activeDeviceLabel = activeDeviceLabel,
            activeRouteKey = activeRouteKey,
            resolvedProfileName = resolvedDeviceProfile?.profile?.let { prof ->
                presets.firstOrNull { it.id == prof.eqPresetId }?.name ?: "Custom Curve"
            },
            matchedSpecifically = resolvedDeviceProfile?.matchedSpecifically == true,
            fallbackRouteLabel = resolvedDeviceProfile?.takeIf { !it.matchedSpecifically }?.profile?.routeLabel,
            autoSwitchEnabled = autoSwitchDeviceProfiles,
            ecoMode = ecoMode,
            onSaveDeviceProfile = onSaveDeviceProfile,
            onRemoveDeviceProfile = onRemoveDeviceProfile
        )

        Spacer(Modifier.height(spacing.sm))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            contentPadding = PaddingValues(vertical = spacing.xs)
        ) {
            items(presets.distinctBy { it.id }, key = { it.id }) { preset ->
                FilterChip(
                    selected = eqState.activePresetId == preset.id,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.name) },
                    shape = VelvetShapes.chip,
                    modifier = Modifier.testTag("eq_preset_${preset.id}")
                )
            }
        }

        if (activeCustomPreset != null) {
            Spacer(Modifier.height(spacing.xs))
            Row(
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = activeCustomPreset.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = { renamingPreset = activeCustomPreset },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(spacing.xs))
                    Text("Rename")
                }
                TextButton(
                    onClick = { onDeleteCustomPreset(activeCustomPreset.id) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(spacing.xs))
                    Text("Delete")
                }
            }
        }

        Spacer(Modifier.height(spacing.md))

        Row(
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            FilterChip(
                selected = !eqState.fine10BandMode,
                onClick = { onSetFine10BandMode(false) },
                label = { Text("Standard (${eqState.bandFrequenciesHz.size})") },
                shape = VelvetShapes.chip,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("eq_mode_standard_chip")
            )
            FilterChip(
                selected = eqState.fine10BandMode,
                onClick = { onSetFine10BandMode(true) },
                label = { Text("10-Band Fine") },
                shape = VelvetShapes.chip,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("eq_mode_10band_chip")
            )
        }

        Spacer(Modifier.height(spacing.sm))

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
        ) {
            EqResponseCurveCanvas(
                bandLevelsMb = if (eqState.fine10BandMode) eqState.tenBandLevelsMb else eqState.bandLevelsMb,
                minMb = eqState.minLevelMb,
                maxMb = eqState.maxLevelMb,
                preampDb = eqState.preampDb,
                enabled = eqState.enabled,
                accentColor = MaterialTheme.colorScheme.primary,
                secondaryColor = MaterialTheme.colorScheme.tertiary
            )
        }

        Spacer(Modifier.height(14.dp))

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (eqState.fine10BandMode) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 14.dp)
                    ) {
                        ParametricEqResampler.TEN_BAND_LABELS.forEachIndexed { idx, label ->
                            val levelMb = eqState.tenBandLevelsMb.getOrElse(idx) { 0 }
                            EqBandFader(
                                frequencyLabel = label,
                                levelMb = levelMb,
                                minMb = eqState.minLevelMb,
                                maxMb = eqState.maxLevelMb,
                                enabled = eqState.enabled,
                                onLevelChanged = { nextMb ->
                                    val crossedZero = (levelMb > 0 && nextMb <= 0) ||
                                        (levelMb < 0 && nextMb >= 0) ||
                                        (abs(nextMb) < 55 && abs(levelMb) >= 55)
                                    val snapped = if (abs(nextMb) < 55) 0 else nextMb
                                    onSetTenBandLevel(idx, snapped, crossedZero)
                                },
                                modifier = Modifier
                                    .width(50.dp)
                                    .testTag("eq_band_fine_$idx")
                            )
                        }
                    }
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        EffectSliderRow(
                            label = "Band Width (Q)",
                            valueText = String.format(Locale.getDefault(), "Q %.2f", eqState.parametricQ),
                            value = eqState.parametricQ,
                            valueRange = ParametricEqResampler.MIN_Q..ParametricEqResampler.MAX_Q,
                            enabled = eqState.enabled,
                            onValueChange = onSetParametricQ,
                            testTag = "eq_parametric_q_slider"
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 16.dp)
                ) {
                    eqState.bandFrequenciesHz.forEachIndexed { idx, freqHz ->
                        val levelMb = eqState.bandLevelsMb.getOrElse(idx) { 0 }
                        EqBandFader(
                            frequencyLabel = formatHz(freqHz),
                            levelMb = levelMb,
                            minMb = eqState.minLevelMb,
                            maxMb = eqState.maxLevelMb,
                            enabled = eqState.enabled,
                            onLevelChanged = { nextMb ->
                                val crossedZero = (levelMb > 0 && nextMb <= 0) ||
                                    (levelMb < 0 && nextMb >= 0) ||
                                    (abs(nextMb) < 55 && abs(levelMb) >= 55)
                                val snapped = if (abs(nextMb) < 55) 0 else nextMb
                                onSetBandLevel(idx, snapped, crossedZero)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("eq_band_$idx")
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                EffectSliderRow(
                    label = stringResource(R.string.eq_bass_boost),
                    valueText = "${(eqState.bassBoostStrength / 10)}%",
                    value = eqState.bassBoostStrength.toFloat(),
                    valueRange = 0f..1000f,
                    enabled = eqState.enabled,
                    onValueChange = { onSetBassBoost(it.roundToInt()) },
                    testTag = "eq_bass_slider"
                )
                EffectSliderRow(
                    label = stringResource(R.string.eq_spatializer),
                    valueText = "${(eqState.virtualizerStrength / 10)}%",
                    value = eqState.virtualizerStrength.toFloat(),
                    valueRange = 0f..1000f,
                    enabled = eqState.enabled,
                    onValueChange = { onSetVirtualizer(it.roundToInt()) },
                    testTag = "eq_virtualizer_slider"
                )
                EffectSliderRow(
                    label = "Loudness Enhancer",
                    valueText = String.format(Locale.getDefault(), "+%.1f dB", eqState.loudnessGainMb / 100f),
                    value = eqState.loudnessGainMb.toFloat(),
                    valueRange = 0f..1000f,
                    enabled = eqState.enabled,
                    onValueChange = { onSetLoudnessGain(it.roundToInt()) },
                    testTag = "eq_loudness_slider"
                )
                EffectSliderRow(
                    label = stringResource(R.string.eq_preamp),
                    valueText = String.format(Locale.getDefault(), "%+.1f dB", eqState.preampDb),
                    value = eqState.preampDb,
                    valueRange = -6f..6f,
                    enabled = eqState.enabled,
                    onValueChange = onSetPreamp,
                    testTag = "eq_preamp_slider"
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedButton(
            onClick = { showSaveDialog = true },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("eq_save_preset_button")
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.eq_save_preset))
        }

        Spacer(Modifier.height(16.dp))
    }

    if (showSaveDialog) {
        var presetName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            shape = VelvetShapes.dialog,
            title = { Text("Save Equalizer Preset") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    shape = VelvetShapes.inputField,
                    colors = velvetTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomPreset(presetName)
                        showSaveDialog = false
                    },
                    enabled = presetName.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }

    val pendingRename = renamingPreset
    if (pendingRename != null) {
        var nextName by remember(pendingRename.id) { mutableStateOf(pendingRename.name) }
        AlertDialog(
            onDismissRequest = { renamingPreset = null },
            shape = VelvetShapes.dialog,
            title = { Text("Rename Preset") },
            text = {
                OutlinedTextField(
                    value = nextName,
                    onValueChange = { nextName = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    shape = VelvetShapes.inputField,
                    colors = velvetTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenameCustomPreset(pendingRename.id, nextName)
                        renamingPreset = null
                    },
                    enabled = nextName.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingPreset = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EqResponseCurveCanvas(
    bandLevelsMb: List<Int>,
    minMb: Int,
    maxMb: Int,
    preampDb: Float,
    enabled: Boolean,
    accentColor: Color,
    secondaryColor: Color
) {
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val zeroLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
    val strokePath = remember { Path() }
    val fillPath = remember { Path() }
    val xs = remember(bandLevelsMb.size) { FloatArray(bandLevelsMb.size) }
    val ys = remember(bandLevelsMb.size) { FloatArray(bandLevelsMb.size) }
    val activeColor = if (enabled) accentColor else gridColor
    val dotColor = if (enabled) secondaryColor else gridColor
    val fillBrush = remember(activeColor) {
        Brush.verticalGradient(
            colors = listOf(activeColor.copy(alpha = 0.28f), Color.Transparent)
        )
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val curveStroke = remember(density) {
        Stroke(width = with(density) { 3.dp.toPx() }, cap = StrokeCap.Round)
    }

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        drawLine(gridColor, Offset(0f, h * 0.25f), Offset(w, h * 0.25f), 1.dp.toPx())
        drawLine(zeroLineColor, Offset(0f, midY), Offset(w, midY), 1.5.dp.toPx())
        drawLine(gridColor, Offset(0f, h * 0.75f), Offset(w, h * 0.75f), 1.dp.toPx())

        val count = bandLevelsMb.size
        if (count == 0) return@Canvas

        val range = (maxMb - minMb).coerceAtLeast(1).toFloat()
        val preampOffsetMb = preampDb * 100f
        for (idx in 0 until count) {
            val mb = bandLevelsMb[idx]
            xs[idx] = if (count == 1) w / 2f else (idx.toFloat() / (count - 1)) * w
            val effective = (mb + preampOffsetMb).coerceIn(minMb.toFloat(), maxMb.toFloat())
            val norm = (effective - minMb) / range
            ys[idx] = h - (norm * h)
        }

        strokePath.reset()
        strokePath.moveTo(xs[0], ys[0])
        for (i in 0 until count - 1) {
            val x0 = xs[i]
            val y0 = ys[i]
            val x1 = xs[i + 1]
            val y1 = ys[i + 1]
            val cx = (x0 + x1) / 2f
            strokePath.cubicTo(cx, y0, cx, y1, x1, y1)
        }

        fillPath.reset()
        fillPath.addPath(strokePath)
        fillPath.lineTo(xs[count - 1], h)
        fillPath.lineTo(xs[0], h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = fillBrush
        )
        drawPath(
            path = strokePath,
            color = activeColor,
            style = curveStroke
        )
        val dotRadius = 4.dp.toPx()
        for (idx in 0 until count) {
            drawCircle(color = dotColor, radius = dotRadius, center = Offset(xs[idx], ys[idx]))
        }
    }
}

@Composable
private fun EqBandFader(
    frequencyLabel: String,
    levelMb: Int,
    minMb: Int,
    maxMb: Int,
    enabled: Boolean,
    onLevelChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    val range = (maxMb - minMb).coerceAtLeast(1).toFloat()
    val norm = ((levelMb - minMb) / range).coerceIn(0f, 1f)
    val dbValue = levelMb / 100f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(
            text = String.format(Locale.getDefault(), "%+.1f", dbValue),
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))

        val endMarginPx = with(androidx.compose.ui.platform.LocalDensity.current) { 19.dp.toPx() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .width(48.dp)
                .height(160.dp)
                .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(enabled, minMb, maxMb) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val updateFromY = { y: Float ->
                            val usable = (trackHeightPx - endMarginPx * 2f).coerceAtLeast(1f)
                            val yRatio = (1f - ((y - endMarginPx) / usable)).coerceIn(0f, 1f)
                            val targetMb = (minMb + yRatio * range).roundToInt()
                            onLevelChanged(targetMb)
                        }
                        updateFromY(down.position.y)
                        do {
                            val event = awaitPointerEvent()
                            event.changes.forEach { change ->
                                if (change.pressed) {
                                    change.consume()
                                    updateFromY(change.position.y)
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(144.dp)
                    .clip(VelvetShapes.pill)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            )
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .height(1.5.dp)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
            )

            val thumbOffsetDp = ((0.5f - norm) * 122f).dp
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = thumbOffsetDp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
            )
        }

        Spacer(Modifier.height(6.dp))
        Text(
            text = frequencyLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun EffectSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = velvetSliderColors(),
            modifier = Modifier.testTag(testTag)
        )
    }
}

private fun formatHz(hz: Int): String {
    return if (hz >= 1000) {
        val k = hz / 1000f
        if (hz % 1000 == 0) "${hz / 1000}k" else String.format(Locale.getDefault(), "%.1fk", k)
    } else "${hz}Hz"
}

@Composable
private fun DeviceEqProfileCard(
    activeDeviceLabel: String,
    activeRouteKey: String,
    resolvedProfileName: String?,
    matchedSpecifically: Boolean,
    fallbackRouteLabel: String?,
    autoSwitchEnabled: Boolean,
    ecoMode: Boolean,
    onSaveDeviceProfile: () -> Unit,
    onRemoveDeviceProfile: () -> Unit
) {
    val deviceIcon = when (activeRouteKey) {
        "USB_DAC" -> Icons.Filled.Usb
        "BLUETOOTH" -> Icons.Filled.BluetoothAudio
        "WIRED" -> Icons.Filled.Headphones
        else -> Icons.Filled.Speaker
    }
    val statusText = when {
        ecoMode -> "Eco mode active: auto EQ and ReplayGain bypassed"
        !autoSwitchEnabled -> "Auto-switch disabled in Settings"
        matchedSpecifically && resolvedProfileName != null ->
            "Device profile: $resolvedProfileName"
        fallbackRouteLabel != null && resolvedProfileName != null ->
            "Route fallback ($fallbackRouteLabel): $resolvedProfileName"
        else -> "No profile saved for this output yet"
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .testTag("eq_device_profile_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = deviceIcon,
                contentDescription = activeDeviceLabel,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeDeviceLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (ecoMode) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilledTonalButton(
                onClick = onSaveDeviceProfile,
                shape = VelvetShapes.pill,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("eq_save_device_profile_button")
            ) {
                Text(if (matchedSpecifically) "Update Device EQ" else "Save for This Device")
            }
            if (matchedSpecifically) {
                TextButton(
                    onClick = onRemoveDeviceProfile,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("eq_remove_device_profile_button")
                ) {
                    Text("Reset")
                }
            }
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = 4.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
    }
}
