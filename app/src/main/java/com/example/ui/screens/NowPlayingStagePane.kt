package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.TrackEntity
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.SignalPathInfo
import com.example.settings.ReplayGainMode
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.AudioSpectrumBar
import com.example.ui.components.FormatBadgePill
import com.example.ui.components.PlaybackControls
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetSliderColors
import com.example.ui.theme.withTabularNumerals
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@Composable
internal fun SignalRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StagePlaybackPane(
    track: TrackEntity,
    playbackState: PlayerPlaybackState,
    progressFlow: StateFlow<PlaybackProgress>?,
    signalPath: SignalPathInfo?,
    ecoMode: Boolean,
    modifier: Modifier = Modifier,
    showEcoBadgeInPlayer: Boolean = false,
    visualizerEnabled: Boolean,
    eqEnabled: Boolean,
    activeEqPresetLabel: String,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long, Boolean) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onCycleReplayGain: () -> Unit,
    onShowSignalPath: () -> Unit,
    onShowAudioControls: () -> Unit,
    onShowSleepTimer: () -> Unit,
    onOpenTrackMenu: () -> Unit,
    onOpenFullscreenArtwork: () -> Unit,
    onOpenLyricCardStudio: () -> Unit,
    showPlaybackBar: Boolean = true,
    swipeTrackNavigation: Boolean = true,
    doubleTapPlayPause: Boolean = true,
    onHapticTick: () -> Unit,
    bottomPadding: Dp = 14.dp
) {
    val motion = LocalVelvetMotion.current
    val lightweightMotion = ecoMode || motion.isReduced || motion.isLowEndDevice || motion.disableAnimations
    var artDragX by remember(track.id) { mutableFloatStateOf(0f) }
    val animatedArtOffsetState = if (lightweightMotion) {
        rememberUpdatedState(artDragX)
    } else {
        animateFloatAsState(
            targetValue = artDragX,
            animationSpec = motion.expressiveSpring(),
            label = "artSwipe"
        )
    }
    val targetArtScale = if (playbackState.isPlaying) 1.0f else 0.94f
    val artScaleState = if (lightweightMotion) {
        rememberUpdatedState(1.0f)
    } else {
        animateFloatAsState(
            targetValue = targetArtScale,
            animationSpec = motion.expressiveSpring(),
            label = "artBreathScale"
        )
    }
    val heroShape = VelvetShapes.heroArtworkLarge
    val routeIcon = remember(playbackState.outputDeviceLabel) {
        when {
            playbackState.outputDeviceLabel.contains("USB", ignoreCase = true) -> Icons.Filled.Usb
            playbackState.outputDeviceLabel.contains("Bluetooth", ignoreCase = true) ||
                playbackState.outputDeviceLabel.contains("BT", ignoreCase = true) ||
                playbackState.outputDeviceLabel.contains("AirPods", ignoreCase = true) ||
                playbackState.outputDeviceLabel.contains("Buds", ignoreCase = true) -> Icons.Filled.BluetoothAudio
            playbackState.outputDeviceLabel.contains("Wired", ignoreCase = true) ||
                playbackState.outputDeviceLabel.contains("Headphone", ignoreCase = true) -> Icons.Filled.Headphones
            else -> Icons.AutoMirrored.Filled.VolumeUp
        }
    }

    BoxWithConstraints(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.widthIn(max = 460.dp)
    ) {
        val isCompactHeight = maxHeight < 460.dp
        val swipeModifier = if (swipeTrackNavigation) {
            Modifier.pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        when {
                            artDragX < -100f -> onSkipNext()
                            artDragX > 100f -> onSkipPrevious()
                        }
                        artDragX = 0f
                    },
                    onDragCancel = { artDragX = 0f },
                    onHorizontalDrag = { _, delta ->
                        artDragX = (artDragX + delta).coerceIn(-180f, 180f)
                    }
                )
            }
        } else {
            Modifier
        }

        val metadataAndActions: @Composable (Modifier) -> Unit = { rowMod ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = rowMod.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val titleStyle = if (isCompactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium
                    if (lightweightMotion) {
                        Text(
                            text = track.title,
                            style = titleStyle,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (track.album.isNotBlank()) "${track.artist} • ${track.album}" else track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        AnimatedContent(
                            targetState = Triple(track.id, track.title, if (track.album.isNotBlank()) "${track.artist} • ${track.album}" else track.artist),
                            transitionSpec = {
                                (fadeIn(motion.fastTween(200)) + slideInVertically { it / 5 }) togetherWith
                                    (fadeOut(motion.fastTween(140)) + slideOutVertically { -it / 5 })
                            },
                            label = "stageTrackMeta"
                        ) { (_, titleText, subtitleText) ->
                            Column {
                                Text(
                                    text = titleText,
                                    style = titleStyle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(if (isCompactHeight) 0.dp else 6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.86f),
                            onClick = onShowSignalPath,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .minimumInteractiveComponentSize()
                                .testTag("signal_path_badge")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
                            ) {
                                FormatBadgePill(
                                    codec = signalPath?.codec ?: track.codec,
                                    sampleRateHz = signalPath?.sampleRateHz ?: track.sampleRateHz,
                                    bitDepth = signalPath?.bitDepth ?: track.bitDepth,
                                    bitrateKbps = signalPath?.bitrateKbps ?: track.bitrateKbps,
                                    compact = true,
                                    showTierSuffix = true,
                                    isLive = signalPath?.isLiveFormatDetected == true
                                )
                                Icon(
                                    imageVector = routeIcon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = playbackState.outputDeviceLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (ecoMode && showEcoBadgeInPlayer) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier.testTag("np_single_eco_badge")
                            ) {
                                Text(
                                    text = "Eco",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                if (!isCompactHeight) {
                    IconButton(
                        onClick = onOpenLyricCardStudio,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("np_share_card_button")
                    ) {
                        Icon(
                            Icons.Filled.Share,
                            contentDescription = "Share Lyric Card",
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        onHapticTick()
                        onToggleFavorite()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("np_favorite_button")
                ) {
                    val targetFavTint = if (track.isFavorite) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)
                    }
                    val favTint = if (lightweightMotion) targetFavTint else animateColorAsState(targetFavTint, label = "npFavTint").value
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = favTint,
                        modifier = Modifier.size(24.dp)
                    )
                }

                IconButton(
                    onClick = onOpenTrackMenu,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("np_track_menu_button")
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = "Track menu and rating",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (isCompactHeight) Arrangement.SpaceBetween else Arrangement.Top,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 2.dp, bottom = if (isCompactHeight) 4.dp else bottomPadding)
        ) {
            if (isCompactHeight) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .padding(vertical = 2.dp)
                ) {
                    Surface(
                        shape = heroShape,
                        tonalElevation = 0.dp,
                        shadowElevation = if (lightweightMotion) 0.dp else 6.dp,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .size(if (isCompactHeight) 72.dp else 84.dp)
                            .graphicsLayer {
                                val offset = animatedArtOffsetState.value
                                val s = artScaleState.value
                                translationX = offset
                                scaleX = s
                                scaleY = s
                            }
                            .clip(heroShape)
                            .combinedClickable(
                                onClick = onOpenFullscreenArtwork,
                                onDoubleClick = if (doubleTapPlayPause) onTogglePlayPause else null
                            )
                            .then(swipeModifier)
                    ) {
                        AlbumArtwork(
                            artworkKey = track.artworkKey,
                            contentDescription = "${track.title} album art",
                            modifier = Modifier.fillMaxSize(),
                            shape = heroShape,
                            targetSizePx = 280,
                            animateTransition = !motion.isReduced && !motion.isLowEndDevice
                        )
                    }
                    metadataAndActions(Modifier.weight(1f))
                }
                Spacer(Modifier.height(4.dp))
            } else {
                // All extra vertical space frames the artwork gracefully instead of spreading bottom controls apart
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Surface(
                        shape = heroShape,
                        tonalElevation = 0.dp,
                        shadowElevation = if (lightweightMotion) 0.dp else 10.dp,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth(0.88f)
                            .aspectRatio(1f, matchHeightConstraintsFirst = true)
                            .graphicsLayer {
                                val offset = animatedArtOffsetState.value
                                val s = artScaleState.value
                                translationX = offset
                                scaleX = s
                                scaleY = s
                                rotationZ = if (lightweightMotion) 0f else offset * 0.02f
                            }
                            .clip(heroShape)
                            .combinedClickable(
                                onClick = onOpenFullscreenArtwork,
                                onDoubleClick = if (doubleTapPlayPause) onTogglePlayPause else null
                            )
                            .then(swipeModifier)
                    ) {
                        AlbumArtwork(
                            artworkKey = track.artworkKey,
                            contentDescription = "${track.title} album art",
                            modifier = Modifier.fillMaxSize(),
                            shape = heroShape,
                            targetSizePx = 640,
                            animateTransition = !motion.isReduced && !motion.isLowEndDevice
                        )
                    }
                }

                if (visualizerEnabled && !ecoMode && !motion.isLowEndDevice) {
                    Spacer(Modifier.height(6.dp))
                    StageSpectrumLeaf(
                        isPlaying = playbackState.isPlaying,
                        bpm = track.bpm,
                        progressFlow = progressFlow,
                        fallbackPositionMs = playbackState.positionMs,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(16.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                } else {
                    Spacer(Modifier.height(8.dp))
                }

                metadataAndActions(Modifier)

                Spacer(Modifier.height(10.dp))
            }

        // Expressive 3-pill control strip: EQ, Speed, and Sleep
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("np_quick_actions_row")
        ) {
            val eqSelected = eqEnabled && !ecoMode
            val eqLabel = if (!eqEnabled) "EQ Off" else activeEqPresetLabel
            StageQuickControlPill(
                icon = Icons.Filled.Tune,
                label = eqLabel,
                selected = eqSelected,
                onClick = onOpenEqualizer,
                modifier = Modifier
                    .weight(1f)
                    .testTag("np_pill_eq")
            )

            val speedSelected = playbackState.playbackSpeed != 1f || playbackState.isMuted || playbackState.volume < 0.99f
            val formattedSpeed = remember(playbackState.playbackSpeed) {
                String.format(Locale.getDefault(), "%.2gx", playbackState.playbackSpeed)
            }
            val speedLabel = if (playbackState.isMuted) "Muted" else formattedSpeed
            StageQuickControlPill(
                icon = Icons.Filled.Speed,
                label = speedLabel,
                selected = speedSelected,
                onClick = onShowAudioControls,
                modifier = Modifier
                    .weight(1f)
                    .testTag("np_pill_speed")
            )

            SleepTimerPillLeaf(
                progressFlow = progressFlow,
                fallbackRemainingMs = playbackState.sleepTimerRemainingMs,
                fallbackEndOfTrack = playbackState.sleepAtEndOfTrack,
                onShowSleepTimer = onShowSleepTimer,
                modifier = Modifier.weight(1f)
            )
        }

        if (showPlaybackBar) {
            if (!isCompactHeight) Spacer(Modifier.height(4.dp))
            SeekBarLeaf(
                progressFlow = progressFlow,
                fallbackPositionMs = playbackState.positionMs,
                fallbackDurationMs = playbackState.durationMs,
                onSeekTo = onSeekTo,
                onHapticTick = onHapticTick,
                inlineTimestamps = isCompactHeight
            )
            if (!isCompactHeight) Spacer(Modifier.height(2.dp))
        } else {
            Spacer(Modifier.height(if (isCompactHeight) 4.dp else 12.dp))
        }

            PlaybackControls(
                isPlaying = playbackState.isPlaying,
                shuffleEnabled = playbackState.shuffleEnabled,
                repeatMode = playbackState.repeatMode,
                onToggleShuffle = onToggleShuffle,
                onSkipPrevious = onSkipPrevious,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onCycleRepeat = onCycleRepeat
            )
        }
    }
}

@Composable
private fun StageQuickControlPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalVelvetMotion.current
    val targetContainer = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
    }
    val targetContent = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f)
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
    }
    val container = if (motion.isLowEndDevice || motion.isReduced || motion.disableAnimations) {
        targetContainer
    } else {
        animateColorAsState(targetContainer, label = "npPillBg").value
    }
    val content = if (motion.isLowEndDevice || motion.isReduced || motion.disableAnimations) {
        targetContent
    } else {
        animateColorAsState(targetContent, label = "npPillFg").value
    }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        contentColor = content,
        border = BorderStroke(0.5.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StageSpectrumLeaf(
    isPlaying: Boolean,
    bpm: Int,
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val livePos = progressFlow?.collectAsStateWithLifecycle()?.value?.positionMs ?: fallbackPositionMs
    AudioSpectrumBar(
        isPlaying = isPlaying,
        positionMs = livePos,
        bpm = bpm,
        accentColor = accentColor,
        modifier = modifier
    )
}

@Composable
private fun SleepTimerPillLeaf(
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackRemainingMs: Long,
    fallbackEndOfTrack: Boolean,
    onShowSleepTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val live = progressFlow?.collectAsStateWithLifecycle()?.value
    val remainingMs = live?.sleepTimerRemainingMs ?: fallbackRemainingMs
    val endOfTrack = live?.sleepAtEndOfTrack ?: fallbackEndOfTrack
    StageQuickControlPill(
        icon = Icons.Filled.Bedtime,
        label = when {
            remainingMs > 0L -> formatDuration(remainingMs)
            endOfTrack -> "End Track"
            else -> "Sleep"
        },
        selected = remainingMs > 0L || endOfTrack,
        onClick = onShowSleepTimer,
        modifier = modifier.testTag("np_sleep_timer_chip")
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SeekBarLeaf(
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long,
    fallbackDurationMs: Long,
    onSeekTo: (Long, Boolean) -> Unit,
    onHapticTick: () -> Unit,
    inlineTimestamps: Boolean = false
) {
    val live = progressFlow?.collectAsStateWithLifecycle()?.value
    val sliderInteraction = remember { MutableInteractionSource() }
    val isThumbDragged by sliderInteraction.collectIsDraggedAsState()
    var draggingPosition by remember { mutableFloatStateOf(-1f) }
    var lastHapticBucket by remember { mutableIntStateOf(-1) }
    var showRemaining by remember { mutableStateOf(false) }
    val duration = (live?.durationMs?.takeIf { it > 0L } ?: fallbackDurationMs).coerceAtLeast(1L)
    val currentPosMs = live?.positionMs ?: fallbackPositionMs
    val displayPosMs = if (draggingPosition >= 0f) draggingPosition.toLong() else currentPosMs
    val remainingMs = (duration - displayPosMs).coerceAtLeast(0L)
    val sliderColors = velvetSliderColors()
    val timestampColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f)

    val sliderComposable: @Composable (Modifier) -> Unit = { sliderMod ->
        Slider(
            value = displayPosMs.toFloat().coerceIn(0f, duration.toFloat()),
            onValueChange = { newVal ->
                draggingPosition = newVal
                val bucket = ((newVal / duration.toFloat()) * 10f).toInt()
                if (bucket != lastHapticBucket) {
                    lastHapticBucket = bucket
                    onHapticTick()
                }
            },
            onValueChangeFinished = {
                if (draggingPosition >= 0f) {
                    onSeekTo(draggingPosition.toLong(), true)
                    draggingPosition = -1f
                }
            },
            valueRange = 0f..duration.toFloat(),
            interactionSource = sliderInteraction,
            colors = sliderColors,
            thumb = {
                SliderDefaults.Thumb(
                    interactionSource = sliderInteraction,
                    colors = sliderColors,
                    thumbSize = DpSize(
                        width = if (isThumbDragged || draggingPosition >= 0f) 6.dp else 5.dp,
                        height = if (isThumbDragged || draggingPosition >= 0f) 34.dp else 28.dp
                    )
                )
            },
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    colors = sliderColors,
                    drawStopIndicator = null,
                    thumbTrackGapSize = 6.dp,
                    trackInsideCornerSize = 3.dp,
                    modifier = Modifier.height(if (isThumbDragged || draggingPosition >= 0f) 14.dp else 12.dp)
                )
            },
            modifier = sliderMod.testTag("np_seek_slider")
        )
    }

    if (inlineTimestamps) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = formatDuration(displayPosMs),
                style = MaterialTheme.typography.labelMedium.withTabularNumerals(),
                fontWeight = FontWeight.Medium,
                color = timestampColor
            )
            sliderComposable(Modifier.weight(1f))
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(VelvetShapes.badge)
                    .clickable { showRemaining = !showRemaining }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("np_duration_toggle")
            ) {
                Text(
                    text = if (showRemaining) "-${formatDuration(remainingMs)}" else formatDuration(duration),
                    style = MaterialTheme.typography.labelMedium.withTabularNumerals(),
                    fontWeight = FontWeight.Medium,
                    color = timestampColor
                )
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            sliderComposable(Modifier.fillMaxWidth())

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
            ) {
                Text(
                    text = formatDuration(displayPosMs),
                    style = MaterialTheme.typography.labelMedium.withTabularNumerals(),
                    fontWeight = FontWeight.Medium,
                    color = timestampColor,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Box(
                    contentAlignment = Alignment.TopEnd,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(VelvetShapes.badge)
                        .clickable { showRemaining = !showRemaining }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("np_duration_toggle")
                ) {
                    Text(
                        text = if (showRemaining) "-${formatDuration(remainingMs)}" else formatDuration(duration),
                        style = MaterialTheme.typography.labelMedium.withTabularNumerals(),
                        fontWeight = FontWeight.Medium,
                        color = timestampColor
                    )
                }
            }
        }
    }
}
