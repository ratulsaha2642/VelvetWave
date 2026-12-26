package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.model.PlaybackProgress
import com.example.data.model.RepeatModeState
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.VelvetElevation
import com.example.ui.theme.VelvetShapeScale
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.withTabularNumerals
import kotlinx.coroutines.flow.StateFlow

/**
 * Cassette-inspired Material 3 Expressive music player widget.
 * Combines rounded lavender tonal surfaces, album artwork, an animated minimal cassette window,
 * interactive playback progress slider, and five tactile transport controls.
 */
@Composable
fun CassettePlayerWidget(
    track: TrackEntity,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatModeState,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekTo: (Long, Boolean) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier,
    isFavorite: Boolean = track.isFavorite,
    isFileAvailable: Boolean = true,
    useDynamicPalette: Boolean = false,
    progressFlow: StateFlow<PlaybackProgress>? = null,
    isCurrentTrack: Boolean = true,
    compactDensity: Boolean = false,
    onOpenAlbum: () -> Unit = {},
    onPlayNext: () -> Unit = {},
    onAddToQueue: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {}
) {
    val colors = rememberCassetteWidgetColors(useDynamicPalette = useDynamicPalette)
    val motion = LocalVelvetMotion.current
    val containerShape = RoundedCornerShape(VelvetShapeScale.extraLargeIncreased)
    val widgetCd = stringResource(R.string.cassette_cd_container, track.title, track.artist)

    val dragFractionState = remember(track.id) { mutableStateOf<Float?>(null) }

    Surface(
        shape = containerShape,
        color = colors.containerSurface,
        tonalElevation = VelvetElevation.low,
        shadowElevation = if (motion.isLowEndDevice || motion.disableAnimations) 0.dp else 2.dp,
        border = BorderStroke(width = 1.dp, color = colors.containerBorder),
        modifier = modifier
            .fillMaxWidth()
            .clip(containerShape)
            .semantics { contentDescription = widgetCd }
            .testTag("discover_hero_card")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .cassetteTonalWaves(colors)
        ) {
            val isNarrow = maxWidth < 332.dp
            val isWide = maxWidth >= 560.dp

            val outerPaddingH = when {
                isNarrow -> 14.dp
                compactDensity -> 16.dp
                isWide -> 24.dp
                else -> 20.dp
            }
            val outerPaddingV = when {
                isNarrow -> 14.dp
                compactDensity -> 14.dp
                isWide -> 22.dp
                else -> 18.dp
            }
            val artworkSize = when {
                isNarrow -> 64.dp
                compactDensity -> 96.dp
                isWide -> 132.dp
                else -> 112.dp
            }
            val artworkRadius = when {
                isNarrow -> 16.dp
                isWide -> 24.dp
                else -> 22.dp
            }
            val cassetteHeight = when {
                isNarrow -> 52.dp
                compactDensity -> 50.dp
                isWide -> 68.dp
                else -> 58.dp
            }
            val sectionGap = if (compactDensity || isNarrow) 10.dp else 14.dp
            val primaryButtonSize = when {
                isNarrow -> 54.dp
                isWide -> 66.dp
                else -> 62.dp
            }
            val secondaryButtonVisual = when {
                isNarrow -> 40.dp
                isWide -> 50.dp
                else -> 46.dp
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = outerPaddingH, vertical = outerPaddingV)
            ) {
                if (isNarrow) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CassetteArtworkThumb(
                            track = track,
                            size = artworkSize,
                            cornerRadius = artworkRadius,
                            onClick = onOpenPlayer
                        )
                        Spacer(Modifier.width(12.dp))
                        CassetteTrackInfoHeader(
                            track = track,
                            isFavorite = isFavorite,
                            isFileAvailable = isFileAvailable,
                            colors = colors,
                            onToggleFavorite = onToggleFavorite,
                            onOpenPlayer = onOpenPlayer,
                            onOpenAlbum = onOpenAlbum,
                            onPlayNext = onPlayNext,
                            onAddToQueue = onAddToQueue,
                            onOpenEqualizer = onOpenEqualizer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(sectionGap))
                    CassetteLiveWindow(
                        trackDurationMs = track.durationMs,
                        fallbackPositionMs = positionMs,
                        fallbackDurationMs = durationMs,
                        isPlaying = isPlaying,
                        isCurrentTrack = isCurrentTrack,
                        progressFlow = progressFlow,
                        dragFractionState = dragFractionState,
                        colors = colors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(cassetteHeight)
                            .testTag("cassette_window_visual")
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CassetteArtworkThumb(
                            track = track,
                            size = artworkSize,
                            cornerRadius = artworkRadius,
                            onClick = onOpenPlayer
                        )
                        Spacer(Modifier.width(if (isWide) 18.dp else 14.dp))
                        Column(
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .weight(1f)
                        ) {
                            CassetteTrackInfoHeader(
                                track = track,
                                isFavorite = isFavorite,
                                isFileAvailable = isFileAvailable,
                                colors = colors,
                                onToggleFavorite = onToggleFavorite,
                                onOpenPlayer = onOpenPlayer,
                                onOpenAlbum = onOpenAlbum,
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                onOpenEqualizer = onOpenEqualizer,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(if (compactDensity) 6.dp else 8.dp))
                            CassetteLiveWindow(
                                trackDurationMs = track.durationMs,
                                fallbackPositionMs = positionMs,
                                fallbackDurationMs = durationMs,
                                isPlaying = isPlaying,
                                isCurrentTrack = isCurrentTrack,
                                progressFlow = progressFlow,
                                dragFractionState = dragFractionState,
                                colors = colors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(cassetteHeight)
                                    .testTag("cassette_window_visual")
                            )
                        }
                    }
                }

                Spacer(Modifier.height(sectionGap))

                CassetteLiveProgressRow(
                    trackDurationMs = track.durationMs,
                    fallbackPositionMs = positionMs,
                    fallbackDurationMs = durationMs,
                    isCurrentTrack = isCurrentTrack,
                    progressFlow = progressFlow,
                    dragFractionState = dragFractionState,
                    enabled = isFileAvailable,
                    colors = colors,
                    onSeekTo = onSeekTo
                )

                Spacer(Modifier.height(if (compactDensity || isNarrow) 8.dp else 10.dp))

                CassetteTransportRow(
                    isPlaying = isPlaying,
                    shuffleEnabled = shuffleEnabled,
                    repeatMode = repeatMode,
                    enabled = isFileAvailable,
                    colors = colors,
                    primaryButtonSize = primaryButtonSize,
                    secondaryButtonVisual = secondaryButtonVisual,
                    onToggleShuffle = onToggleShuffle,
                    onSkipPrevious = onSkipPrevious,
                    onTogglePlayPause = onTogglePlayPause,
                    onSkipNext = onSkipNext,
                    onCycleRepeat = onCycleRepeat
                )
            }
        }
    }
}

@Composable
private fun CassetteLiveWindow(
    trackDurationMs: Long,
    fallbackPositionMs: Long,
    fallbackDurationMs: Long,
    isPlaying: Boolean,
    isCurrentTrack: Boolean,
    progressFlow: StateFlow<PlaybackProgress>?,
    dragFractionState: MutableState<Float?>,
    colors: CassetteWidgetColors,
    modifier: Modifier = Modifier
) {
    val liveProgress = if (isCurrentTrack) {
        progressFlow?.collectAsStateWithLifecycle()?.value
    } else {
        null
    }
    val effectiveDurationMs = (liveProgress?.durationMs?.takeIf { it > 0L } ?: fallbackDurationMs)
        .coerceAtLeast(trackDurationMs.coerceAtLeast(1L))
    val effectivePositionMs = (liveProgress?.positionMs ?: fallbackPositionMs)
        .coerceIn(0L, effectiveDurationMs)
    val displayFraction = dragFractionState.value
        ?: (effectivePositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)

    CassetteWindowVisual(
        isPlaying = isPlaying,
        progressFraction = displayFraction,
        colors = colors,
        modifier = modifier
    )
}

@Composable
private fun CassetteLiveProgressRow(
    trackDurationMs: Long,
    fallbackPositionMs: Long,
    fallbackDurationMs: Long,
    isCurrentTrack: Boolean,
    progressFlow: StateFlow<PlaybackProgress>?,
    dragFractionState: MutableState<Float?>,
    enabled: Boolean,
    colors: CassetteWidgetColors,
    onSeekTo: (Long, Boolean) -> Unit
) {
    val liveProgress = if (isCurrentTrack) {
        progressFlow?.collectAsStateWithLifecycle()?.value
    } else {
        null
    }
    val effectiveDurationMs = (liveProgress?.durationMs?.takeIf { it > 0L } ?: fallbackDurationMs)
        .coerceAtLeast(trackDurationMs.coerceAtLeast(1L))
    val effectivePositionMs = (liveProgress?.positionMs ?: fallbackPositionMs)
        .coerceIn(0L, effectiveDurationMs)
    val displayFraction = dragFractionState.value
        ?: (effectivePositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
    val displayPositionMs = (displayFraction * effectiveDurationMs).toLong()
        .coerceIn(0L, effectiveDurationMs)

    CassetteProgressRow(
        positionMs = displayPositionMs,
        durationMs = effectiveDurationMs,
        fraction = displayFraction,
        enabled = enabled,
        colors = colors,
        onValueChange = { next ->
            dragFractionState.value = next.coerceIn(0f, 1f)
        },
        onValueChangeFinished = {
            val committed = dragFractionState.value
            dragFractionState.value = null
            if (committed != null) {
                onSeekTo((committed * effectiveDurationMs).toLong(), true)
            }
        }
    )
}

@Composable
private fun CassetteArtworkThumb(
    track: TrackEntity,
    size: Dp,
    cornerRadius: Dp,
    onClick: () -> Unit
) {
    val motion = LocalVelvetMotion.current
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        shape = shape,
        tonalElevation = 0.dp,
        shadowElevation = if (motion.isLowEndDevice || motion.disableAnimations) 0.dp else 2.dp,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .size(size)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("cassette_artwork_button")
    ) {
        AlbumArtwork(
            artworkKey = track.artworkKey,
            contentDescription = stringResource(R.string.widget_cd_artwork),
            modifier = Modifier.size(size),
            shape = shape,
            targetSizePx = 320,
            animateTransition = !motion.isReduced && !motion.isLowEndDevice
        )
    }
}

@Composable
private fun CassetteTrackInfoHeader(
    track: TrackEntity,
    isFavorite: Boolean,
    isFileAvailable: Boolean,
    colors: CassetteWidgetColors,
    onToggleFavorite: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenAlbum: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalVelvetMotion.current
    var showMenu by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(VelvetShapeScale.small))
                .clickable(role = Role.Button, onClick = onOpenPlayer)
                .padding(end = 4.dp)
        ) {
            if (motion.isReduced || motion.isLowEndDevice || motion.disableAnimations) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.titleInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else {
                AnimatedContent(
                    targetState = track.title,
                    transitionSpec = {
                        fadeIn(motion.effectsFast()) togetherWith fadeOut(motion.effectsFast())
                    },
                    label = "cassetteTitle"
                ) { title ->
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.titleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Text(
                text = if (!isFileAvailable) {
                    stringResource(R.string.cassette_file_unavailable)
                } else {
                    track.artist
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (!isFileAvailable) MaterialTheme.colorScheme.error else colors.subtitleInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Favorite action (48dp touch target, circular tonal inner container)
        CassetteHeaderIconButton(
            icon = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
            contentDescription = if (isFavorite) {
                stringResource(R.string.cassette_cd_favorite_remove)
            } else {
                stringResource(R.string.cassette_cd_favorite_add)
            },
            tint = if (isFavorite) colors.favoriteActive else colors.favoriteInactive,
            backgroundColor = colors.controlSurface,
            onClick = onToggleFavorite,
            testTag = "cassette_favorite_button"
        )

        Box {
            CassetteHeaderIconButton(
                icon = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.cassette_cd_more_options),
                tint = colors.controlContent,
                backgroundColor = colors.controlSurface,
                onClick = { showMenu = true },
                testTag = "cassette_more_button"
            )
            DropdownMenu(
                expanded = showMenu,
                onDismissRequest = { showMenu = false },
                shape = VelvetShapes.menu
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.cassette_menu_open_player)) },
                    leadingIcon = { Icon(Icons.Filled.OpenInFull, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onOpenPlayer()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.cassette_menu_open_album)) },
                    leadingIcon = { Icon(Icons.Filled.Album, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onOpenAlbum()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.cassette_menu_play_next)) },
                    leadingIcon = { Icon(Icons.Filled.PlaylistPlay, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onPlayNext()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.cassette_menu_add_queue)) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onAddToQueue()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.cassette_menu_equalizer)) },
                    leadingIcon = { Icon(Icons.Filled.Tune, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        onOpenEqualizer()
                    }
                )
            }
        }
    }
}

@Composable
private fun CassetteHeaderIconButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    backgroundColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(backgroundColor)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CassetteProgressRow(
    positionMs: Long,
    durationMs: Long,
    fraction: Float,
    enabled: Boolean,
    colors: CassetteWidgetColors,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    val seekCd = stringResource(R.string.cassette_cd_seek_slider)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val thumbSize by animateDpAsState(
        targetValue = if (isPressed) 18.dp else 14.dp,
        animationSpec = LocalVelvetMotion.current.spatialFast(),
        label = "cassetteThumbSize"
    )

    val sliderColors = SliderDefaults.colors(
        thumbColor = colors.sliderActive,
        activeTrackColor = colors.sliderActive,
        inactiveTrackColor = colors.sliderInactive,
        disabledThumbColor = colors.subtitleInk.copy(alpha = 0.38f),
        disabledActiveTrackColor = colors.subtitleInk.copy(alpha = 0.24f),
        disabledInactiveTrackColor = colors.sliderInactive.copy(alpha = 0.55f)
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = formatCassetteTime(positionMs),
            style = MaterialTheme.typography.labelMedium.withTabularNumerals(),
            fontWeight = FontWeight.Medium,
            color = colors.timestampInk,
            modifier = Modifier.testTag("cassette_time_current")
        )

        Slider(
            value = fraction.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            interactionSource = interactionSource,
            colors = sliderColors,
            thumb = {
                Box(
                    modifier = Modifier
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(if (enabled) colors.sliderActive else colors.subtitleInk.copy(alpha = 0.38f))
                )
            },
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    colors = sliderColors,
                    enabled = enabled,
                    thumbTrackGapSize = 0.dp,
                    drawStopIndicator = null,
                    modifier = Modifier
                        .height(6.dp)
                        .clip(VelvetShapes.pill)
                )
            },
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .semantics { contentDescription = seekCd }
                .testTag("cassette_progress_slider")
        )

        Text(
            text = formatCassetteTime(durationMs),
            style = MaterialTheme.typography.labelMedium.withTabularNumerals(),
            fontWeight = FontWeight.Medium,
            color = colors.timestampInk,
            modifier = Modifier.testTag("cassette_time_total")
        )
    }
}

@Composable
private fun CassetteTransportRow(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: RepeatModeState,
    enabled: Boolean,
    colors: CassetteWidgetColors,
    primaryButtonSize: Dp,
    secondaryButtonVisual: Dp,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit
) {
    val motion = LocalVelvetMotion.current
    val shuffleCd = stringResource(
        if (shuffleEnabled) R.string.cassette_cd_shuffle_on else R.string.cassette_cd_shuffle_off
    )
    val repeatCd = stringResource(
        when (repeatMode) {
            RepeatModeState.OFF -> R.string.cassette_cd_repeat_off
            RepeatModeState.ALL -> R.string.cassette_cd_repeat_all
            RepeatModeState.ONE -> R.string.cassette_cd_repeat_one
        }
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier.fillMaxWidth()
    ) {
        CassetteSecondaryControl(
            icon = Icons.Filled.Shuffle,
            contentDescription = shuffleCd,
            isActive = shuffleEnabled,
            enabled = enabled,
            visualSize = secondaryButtonVisual,
            colors = colors,
            onClick = onToggleShuffle,
            testTag = "cassette_shuffle_button"
        )

        CassetteSecondaryControl(
            icon = Icons.Filled.SkipPrevious,
            contentDescription = stringResource(R.string.widget_cd_previous),
            isActive = false,
            enabled = enabled,
            visualSize = secondaryButtonVisual,
            colors = colors,
            onClick = onSkipPrevious,
            testTag = "cassette_prev_button"
        )

        // Primary Play/Pause control with tactile press feedback and expressive icon morph
        val playInteraction = remember { MutableInteractionSource() }
        val playPressed by playInteraction.collectIsPressedAsState()
        val pressScale by animateFloatAsState(
            targetValue = if (playPressed && !motion.isReduced) 0.93f else 1f,
            animationSpec = motion.spatialFast(),
            label = "cassettePlayScale"
        )
        val playCornerTarget = if (playPressed) primaryButtonSize * 0.36f else primaryButtonSize / 2f
        val playCorner = if (motion.isReduced || motion.disableAnimations) {
            primaryButtonSize / 2f
        } else {
            animateDpAsState(
                targetValue = playCornerTarget,
                animationSpec = motion.expressiveSpring(),
                label = "cassettePlayCorner"
            ).value
        }
        val playShape = RoundedCornerShape(playCorner)
        val playBg = if (enabled) colors.primary else colors.controlSurface
        val playFg = if (enabled) colors.onPrimary else colors.subtitleInk.copy(alpha = 0.45f)

        Surface(
            shape = playShape,
            color = playBg,
            shadowElevation = if (enabled && !motion.isLowEndDevice && !motion.disableAnimations) 3.dp else 0.dp,
            modifier = Modifier
                .size(primaryButtonSize)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(playShape)
                .clickable(
                    enabled = enabled,
                    interactionSource = playInteraction,
                    indication = ripple(color = playFg),
                    role = Role.Button,
                    onClick = onTogglePlayPause
                )
                .testTag("hero_play_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (motion.isReduced || motion.isLowEndDevice || motion.disableAnimations) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.cassette_cd_pause else R.string.cassette_cd_play
                        ),
                        tint = playFg,
                        modifier = Modifier.size(30.dp)
                    )
                } else {
                    AnimatedContent(
                        targetState = isPlaying,
                        transitionSpec = {
                            (fadeIn(motion.effectsFast()) + scaleIn(initialScale = 0.82f)) togetherWith
                                (fadeOut(motion.effectsFast()) + scaleOut(targetScale = 0.82f))
                        },
                        label = "cassettePlayIcon"
                    ) { playing ->
                        Icon(
                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(
                                if (playing) R.string.cassette_cd_pause else R.string.cassette_cd_play
                            ),
                            tint = playFg,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }

        CassetteSecondaryControl(
            icon = Icons.Filled.SkipNext,
            contentDescription = stringResource(R.string.widget_cd_next),
            isActive = false,
            enabled = enabled,
            visualSize = secondaryButtonVisual,
            colors = colors,
            onClick = onSkipNext,
            testTag = "cassette_next_button"
        )

        CassetteSecondaryControl(
            icon = if (repeatMode == RepeatModeState.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
            contentDescription = repeatCd,
            isActive = repeatMode != RepeatModeState.OFF,
            enabled = enabled,
            visualSize = secondaryButtonVisual,
            colors = colors,
            onClick = onCycleRepeat,
            testTag = "cassette_repeat_button"
        )
    }
}

@Composable
private fun CassetteSecondaryControl(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    enabled: Boolean,
    visualSize: Dp,
    colors: CassetteWidgetColors,
    onClick: () -> Unit,
    testTag: String
) {
    val motion = LocalVelvetMotion.current
    val targetBg = when {
        !enabled -> colors.controlSurface.copy(alpha = 0.45f)
        isActive -> colors.controlActiveSurface
        else -> colors.controlSurface
    }
    val targetFg = when {
        !enabled -> colors.subtitleInk.copy(alpha = 0.38f)
        isActive -> colors.controlActiveContent
        else -> colors.controlContent
    }
    val bgColor = if (motion.isReduced || motion.disableAnimations || motion.isLowEndDevice) {
        targetBg
    } else {
        animateColorAsState(
            targetValue = targetBg,
            animationSpec = motion.effectsFast(),
            label = "cassetteCtrlBg"
        ).value
    }
    val fgColor = if (motion.isReduced || motion.disableAnimations || motion.isLowEndDevice) {
        targetFg
    } else {
        animateColorAsState(
            targetValue = targetFg,
            animationSpec = motion.effectsFast(),
            label = "cassetteCtrlFg"
        ).value
    }

    // Reserve >= 48dp minimum interactive touch target while keeping visual circle proportional
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(visualSize.coerceAtLeast(48.dp))
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { selected = isActive }
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(visualSize)
                .clip(CircleShape)
                .background(bgColor)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = fgColor,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
