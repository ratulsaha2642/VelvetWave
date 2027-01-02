package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import kotlin.math.abs
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.data.local.TrackEntity
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlayerPlaybackState
import com.example.domain.AlbumPaletteExtractor
import com.example.domain.AudioCodecCatalog
import com.example.domain.AudioQualityTier
import com.example.ui.theme.LocalAlbumPalette
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.LocalVelvetSemanticColors
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.VelvetDimensions
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.withTabularNumerals
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AlbumArtwork(
    artworkKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.small,
    targetSizePx: Int = 256,
    animateTransition: Boolean = false
) {
    val motion = LocalVelvetMotion.current
    val useAnimatedFade = animateTransition && !motion.isReduced && !motion.isExtremeLowEnd
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        if (useAnimatedFade) {
            AnimatedContent(
                targetState = artworkKey,
                transitionSpec = {
                    fadeIn(motion.fastTween(180)) togetherWith fadeOut(motion.fastTween(140))
                },
                label = "albumArtworkFade",
                modifier = Modifier.fillMaxSize()
            ) { targetKey ->
                AlbumArtworkContent(
                    targetKey = targetKey,
                    contentDescription = contentDescription,
                    targetSizePx = targetSizePx,
                    isLowEndDevice = motion.isLowEndDevice,
                    isExtremeLowEnd = motion.isExtremeLowEnd
                )
            }
        } else {
            AlbumArtworkContent(
                targetKey = artworkKey,
                contentDescription = contentDescription,
                targetSizePx = targetSizePx,
                isLowEndDevice = motion.isLowEndDevice,
                isExtremeLowEnd = motion.isExtremeLowEnd
            )
        }
    }
}

@Composable
private fun AlbumArtworkContent(
    targetKey: String,
    contentDescription: String,
    targetSizePx: Int,
    isLowEndDevice: Boolean,
    isExtremeLowEnd: Boolean
) {
    val context = LocalContext.current
    val drawableId = remember(targetKey) { AlbumPaletteExtractor.resolveDrawableId(targetKey) }
    var imageFailed by remember(targetKey) { mutableStateOf(false) }
    val clampedSizePx = remember(targetSizePx, isLowEndDevice, isExtremeLowEnd) {
        when {
            isExtremeLowEnd -> if (targetSizePx <= 200) targetSizePx.coerceAtMost(128) else targetSizePx.coerceAtMost(320)
            isLowEndDevice -> if (targetSizePx <= 200) targetSizePx.coerceAtMost(144) else targetSizePx.coerceAtMost(420)
            else -> targetSizePx.coerceIn(64, 720)
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize()
    ) {
        when {
            drawableId != null && !imageFailed -> {
                val request = remember(drawableId, clampedSizePx, isLowEndDevice, context) {
                    ImageRequest.Builder(context)
                        .data(drawableId)
                        .size(clampedSizePx)
                        .precision(Precision.INEXACT)
                        .allowRgb565(isLowEndDevice)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
            (targetKey.startsWith("file://") || targetKey.startsWith("content://")) && !imageFailed -> {
                val request = remember(targetKey, clampedSizePx, isLowEndDevice, context) {
                    ImageRequest.Builder(context)
                        .data(targetKey.toUri())
                        .size(clampedSizePx)
                        .precision(Precision.INEXACT)
                        .allowRgb565(isLowEndDevice)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun audioQualityAccent(tier: AudioQualityTier): Color {
    val semantic = LocalVelvetSemanticColors.current
    return when (tier) {
        AudioQualityTier.HI_RES_LOSSLESS -> semantic.lossless
        AudioQualityTier.LOSSLESS -> semantic.lossless
        AudioQualityTier.HIGH -> semantic.info
        AudioQualityTier.STANDARD -> MaterialTheme.colorScheme.onSurfaceVariant
        AudioQualityTier.COMPACT -> semantic.success
    }
}

@Composable
fun audioQualityContainer(tier: AudioQualityTier): Color {
    val semantic = LocalVelvetSemanticColors.current
    return when (tier) {
        AudioQualityTier.HI_RES_LOSSLESS -> semantic.losslessContainer
        AudioQualityTier.LOSSLESS -> semantic.losslessContainer.copy(alpha = 0.78f)
        AudioQualityTier.HIGH -> semantic.infoContainer
        AudioQualityTier.STANDARD -> MaterialTheme.colorScheme.surfaceContainerHigh
        AudioQualityTier.COMPACT -> semantic.successContainer.copy(alpha = 0.85f)
    }
}

@Composable
fun FormatBadgePill(
    codec: String,
    sampleRateHz: Int,
    bitDepth: Int,
    bitrateKbps: Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showTierSuffix: Boolean = true,
    isLive: Boolean = false
) {
    val tier = remember(codec, sampleRateHz, bitDepth, bitrateKbps) {
        AudioCodecCatalog.qualityTier(codec, sampleRateHz, bitDepth, bitrateKbps)
    }
    val label = remember(codec, sampleRateHz, bitDepth, bitrateKbps, compact, showTierSuffix, tier) {
        val base = AudioCodecCatalog.compactBadgeLabel(codec, sampleRateHz, bitDepth, bitrateKbps)
        if (!compact && showTierSuffix && tier == AudioQualityTier.HI_RES_LOSSLESS && !base.contains("Hi-Res", ignoreCase = true)) {
            "$base • Hi-Res"
        } else {
            base
        }
    }
    val accent = audioQualityAccent(tier)
    val container = audioQualityContainer(tier)
    val borderAlpha = if (tier == AudioQualityTier.HI_RES_LOSSLESS) 0.55f else 0.30f

    Surface(
        shape = VelvetShapes.badge,
        color = container,
        border = BorderStroke(VelvetDimensions.hairline, accent.copy(alpha = borderAlpha)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.dp else 4.dp
            )
        ) {
            if (isLive) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (tier.rank >= AudioQualityTier.LOSSLESS.rank) FontWeight.SemiBold else FontWeight.Medium,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LosslessSpecText(
    text: String,
    isLossless: Boolean,
    modifier: Modifier = Modifier,
    qualityTier: AudioQualityTier? = null
) {
    val semantic = LocalVelvetSemanticColors.current
    val textColor = when {
        qualityTier != null -> audioQualityAccent(qualityTier)
        isLossless -> semantic.lossless
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = if (isLossless || qualityTier == AudioQualityTier.HI_RES_LOSSLESS) FontWeight.Medium else FontWeight.Normal,
        color = textColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun TrackRowItem(
    track: TrackEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val motion = LocalVelvetMotion.current
    val spacing = LocalVelvetSpacing.current
    val formatLabel = remember(track.codec, track.sampleRateHz, track.bitDepth, track.bitrateKbps) {
        track.compactFormatLabel
    }
    val isLossless = remember(track.codec, track.sampleRateHz, track.bitDepth) {
        track.isLossless
    }
    val qualityTier = remember(track.codec, track.sampleRateHz, track.bitDepth, track.bitrateKbps) {
        track.qualityTier
    }
    val durationLabel = remember(track.durationMs) {
        formatDuration(track.durationMs)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered = if (motion.isLowEndDevice) {
        false
    } else {
        interactionSource.collectIsHoveredAsState().value
    }
    val targetRowBg = when {
        isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        isHovered -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f)
        else -> Color.Transparent
    }
    val rowBg = if (motion.isLowEndDevice || motion.disableAnimations) {
        targetRowBg
    } else {
        animateColorAsState(
            targetValue = targetRowBg,
            animationSpec = motion.fastTween(180),
            label = "trackRowBg"
        ).value
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(rowBg)
            .then(if (motion.isLowEndDevice) Modifier else Modifier.hoverable(interactionSource = interactionSource))
            .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onClick)
            .padding(horizontal = spacing.sm + 2.dp, vertical = spacing.listItemVerticalPadding)
    ) {
        Box(modifier = Modifier.size(48.dp)) {
            AlbumArtwork(
                artworkKey = track.artworkKey,
                contentDescription = "${track.title} cover",
                modifier = Modifier.fillMaxSize(),
                shape = MaterialTheme.shapes.small,
                targetSizePx = 144
            )
            if (isCurrent) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.58f))
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Playing" else "Selected",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Spacer(Modifier.width(spacing.md))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.xs + 2.dp)
            ) {
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text(
                    text = "•",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                )
                LosslessSpecText(
                    text = formatLabel,
                    isLossless = isLossless,
                    qualityTier = qualityTier
                )
            }
        }

        Spacer(Modifier.width(spacing.sm))

        Text(
            text = durationLabel,
            style = MaterialTheme.typography.labelSmall.withTabularNumerals(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("favorite_btn_${track.id}")
        ) {
            Icon(
                imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = if (track.isFavorite) "Remove favorite" else "Favorite track",
                tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        trailingAction?.invoke()
    }
}

@Composable
fun MiniPlayerBar(
    playbackState: PlayerPlaybackState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    progressFlow: StateFlow<PlaybackProgress>? = null,
    swipeToSkipEnabled: Boolean = true,
    onSeekTo: (Long) -> Unit = {}
) {
    val track = playbackState.currentTrack ?: return
    val motion = LocalVelvetMotion.current
    val spacing = LocalVelvetSpacing.current
    val albumPalette = LocalAlbumPalette.current
    val lightweightMotion = motion.isReduced || motion.isLowEndDevice || motion.disableAnimations
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered = if (motion.isLowEndDevice) {
        false
    } else {
        interactionSource.collectIsHoveredAsState().value
    }

    val currentOnExpand by rememberUpdatedState(onExpand)
    val currentOnSkipNext by rememberUpdatedState(onSkipNext)
    val currentOnSkipPrevious by rememberUpdatedState(onSkipPrevious)

    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(track.id) {
        dragOffsetX = 0f
    }
    val animatedOffsetXState = if (lightweightMotion) {
        rememberUpdatedState(dragOffsetX)
    } else {
        animateFloatAsState(
            targetValue = dragOffsetX,
            animationSpec = motion.expressiveSpring(),
            label = "miniPlayerSwipeX"
        )
    }
    val animatedOffsetYState = if (lightweightMotion) {
        rememberUpdatedState(dragOffsetY)
    } else {
        animateFloatAsState(
            targetValue = dragOffsetY,
            animationSpec = motion.expressiveSpring(),
            label = "miniPlayerSwipeY"
        )
    }

    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainerColor = MaterialTheme.colorScheme.primaryContainer
    val accentTint = remember(primaryColor, albumPalette.vibrant) {
        if (albumPalette.vibrant != Color.Unspecified) {
            lerp(primaryColor, albumPalette.vibrant, 0.42f)
        } else {
            primaryColor
        }
    }
    val onAccentTint = remember(accentTint) {
        if (accentTint.luminance() > 0.42f) Color(0xFF16111F) else Color.White
    }

    val baseSurface = if (isHovered) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val surfaceContainer = remember(baseSurface, albumPalette.deepBackdrop, isDarkTheme, primaryContainerColor) {
        if (albumPalette.deepBackdrop != Color.Unspecified) {
            if (isDarkTheme) {
                lerp(baseSurface, albumPalette.deepBackdrop, 0.34f)
            } else {
                lerp(baseSurface, primaryContainerColor, 0.28f)
            }
        } else {
            baseSurface
        }
    }

    // Harmonized M3 concentric shape radii: 20dp outer bar - 8dp padding = 12dp inner art & play button
    val innerRadius = 12.dp
    val capsuleShape = remember { RoundedCornerShape(20.dp) }
    val playShape = remember { RoundedCornerShape(innerRadius) }
    val innerArtShape = playShape
    val miniBorder = remember(accentTint) {
        BorderStroke(
            VelvetDimensions.hairline,
            accentTint.copy(alpha = 0.36f)
        )
    }

    val artScaleState = if (lightweightMotion) {
        rememberUpdatedState(1.0f)
    } else {
        animateFloatAsState(
            targetValue = if (playbackState.isPlaying) 1.0f else 0.94f,
            animationSpec = motion.expressiveSpring(),
            label = "miniArtBreath"
        )
    }

    Surface(
        shape = capsuleShape,
        tonalElevation = 2.dp,
        shadowElevation = if (lightweightMotion) 0.dp else if (isHovered) 6.dp else 3.dp,
        color = surfaceContainer,
        border = miniBorder,
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                val dx = animatedOffsetXState.value
                translationX = dx
                translationY = animatedOffsetYState.value
                alpha = (1f - (abs(dx) / 360f)).coerceIn(0.82f, 1f)
            }
            .then(if (motion.isLowEndDevice) Modifier else Modifier.hoverable(interactionSource = interactionSource))
            .draggable(
                enabled = swipeToSkipEnabled,
                orientation = Orientation.Horizontal,
                state = rememberDraggableState { delta ->
                    dragOffsetX = (dragOffsetX + delta).coerceIn(-140f, 140f)
                },
                onDragStopped = {
                    when {
                        dragOffsetX < -90f -> currentOnSkipNext()
                        dragOffsetX > 90f -> currentOnSkipPrevious()
                    }
                    dragOffsetX = 0f
                }
            )
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { delta ->
                    if (delta < 0f || dragOffsetY < 0f) {
                        dragOffsetY = (dragOffsetY + delta).coerceIn(-90f, 0f)
                    }
                },
                onDragStopped = { velocity ->
                    if (dragOffsetY < -40f || velocity < -600f) {
                        currentOnExpand()
                    }
                    dragOffsetY = 0f
                }
            )
            .clip(capsuleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = { currentOnExpand() }
            )
            .semantics {
                contentDescription = "Now playing ${track.title} by ${track.artist}. Tap or swipe up to open player."
            }
            .testTag("mini_player_bar")
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 14.dp)
            ) {
                AlbumArtwork(
                    artworkKey = track.artworkKey,
                    contentDescription = "${track.title} cover",
                    modifier = Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            val s = artScaleState.value
                            scaleX = s
                            scaleY = s
                        },
                    shape = innerArtShape,
                    targetSizePx = 160,
                    animateTransition = !motion.isReduced && !motion.isLowEndDevice
                )

                Spacer(Modifier.width(spacing.md))

                Column(modifier = Modifier.weight(1f)) {
                    if (lightweightMotion) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        AnimatedContent(
                            targetState = Triple(track.id, track.title, track.artist),
                            contentKey = { it.first },
                            transitionSpec = {
                                fadeIn(motion.fastTween(180)) togetherWith fadeOut(motion.fastTween(120))
                            },
                            label = "miniTrackMeta"
                        ) { (_, title, artist) ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(spacing.xs))

                // M3 Expressive Play/Pause pill inside a full 48dp accessible hit target
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            role = Role.Button,
                            onClick = onTogglePlayPause
                        )
                        .testTag("mini_play_pause_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(playShape)
                            .background(accentTint)
                    ) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                            tint = onAccentTint,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(Modifier.width(0.dp))

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next track",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            MiniPlayerProgressBar(
                trackId = track.id,
                progressFlow = progressFlow,
                fallbackPositionMs = playbackState.positionMs,
                fallbackDurationMs = playbackState.durationMs,
                accentTint = accentTint,
                isPlaying = playbackState.isPlaying,
                onSeekTo = onSeekTo,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun MiniPlayerProgressBar(
    trackId: String,
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long,
    fallbackDurationMs: Long,
    accentTint: Color,
    isPlaying: Boolean,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalVelvetMotion.current
    val lightweightMotion = motion.isReduced || motion.isExtremeLowEnd || motion.disableAnimations
    val liveProgress = progressFlow?.collectAsStateWithLifecycle()?.value
    val positionMs = liveProgress?.positionMs ?: fallbackPositionMs
    val durationMs = liveProgress?.durationMs?.takeIf { it > 0L } ?: fallbackDurationMs
    val rawProgress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val currentOnSeekTo by rememberUpdatedState(onSeekTo)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val progressAnim = remember { Animatable(rawProgress) }
    var lastTrackId by remember { mutableStateOf(trackId) }
    LaunchedEffect(trackId, rawProgress, isPlaying, isDragging, lightweightMotion) {
        val trackChanged = lastTrackId != trackId
        lastTrackId = trackId
        val largeJump = abs(rawProgress - progressAnim.value) > 0.08f || rawProgress < progressAnim.value
        if (isDragging || lightweightMotion || !isPlaying || trackChanged || largeJump) {
            progressAnim.snapTo(rawProgress)
        } else {
            progressAnim.animateTo(
                targetValue = rawProgress,
                animationSpec = tween(durationMillis = 480, easing = LinearEasing)
            )
        }
    }
    val semanticsFraction = if (isDragging) dragFraction else rawProgress

    val trackHeightState = if (lightweightMotion) {
        rememberUpdatedState(if (isDragging) 5.dp else 3.dp)
    } else {
        animateDpAsState(
            targetValue = if (isDragging) 5.dp else 3.dp,
            animationSpec = motion.spatialFast(),
            label = "miniSeekHeight"
        )
    }
    val thumbRadiusState = if (lightweightMotion) {
        rememberUpdatedState(if (isDragging) 6.dp else 0.dp)
    } else {
        animateDpAsState(
            targetValue = if (isDragging) 6.dp else 0.dp,
            animationSpec = motion.spatialFast(),
            label = "miniSeekThumb"
        )
    }

    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val subtleTrackColor = remember(onSurfaceColor) { onSurfaceColor.copy(alpha = 0.24f) }
    val playedColor = accentTint

    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .semantics {
                contentDescription = "Playback progress"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = semanticsFraction,
                    range = 0f..1f
                )
                if (durationMs > 0L) {
                    setProgress { target ->
                        val clamped = target.coerceIn(0f, 1f)
                        currentOnSeekTo((clamped * durationMs).toLong())
                        true
                    }
                }
            }
            .pointerInput(durationMs, trackId) {
                if (durationMs <= 0L) return@pointerInput
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    currentOnSeekTo((fraction * durationMs).toLong())
                }
            }
            .pointerInput(durationMs, trackId) {
                if (durationMs <= 0L) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        currentOnSeekTo((dragFraction * durationMs).toLong())
                        isDragging = false
                    },
                    onDragCancel = {
                        isDragging = false
                    }
                )
            }
            .testTag("mini_player_seek_bar")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .height(10.dp)
        ) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val displayFraction = if (isDragging) dragFraction else progressAnim.value
            val barH = trackHeightState.value.toPx()
            val barTop = size.height - barH
            val barRadius = CornerRadius(barH / 2f, barH / 2f)
            val playedW = (size.width * displayFraction.coerceIn(0f, 1f)).coerceIn(0f, size.width)

            // Remaining rounded pill track inset cleanly inside outer 20dp corner clearance
            drawRoundRect(
                color = subtleTrackColor,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barH),
                cornerRadius = barRadius
            )
            // Bright rounded played portion from start
            if (playedW > 0f) {
                drawRoundRect(
                    color = playedColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(playedW.coerceAtLeast(barH), barH),
                    cornerRadius = barRadius
                )
            }
            // Active scrubbing thumb
            val r = thumbRadiusState.value.toPx()
            if (r > 0.5f) {
                val cx = playedW.coerceIn(r, (size.width - r).coerceAtLeast(r))
                val cy = (size.height - barH / 2f).coerceIn(r, size.height - r)
                drawCircle(
                    color = playedColor,
                    radius = r,
                    center = Offset(cx, cy)
                )
            }
        }
    }
}

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return if (seconds < 10L) "$minutes:0$seconds" else "$minutes:$seconds"
}

@Composable
fun AudioSpectrumBar(
    isPlaying: Boolean,
    positionMs: Long,
    bpm: Int,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isReduced = LocalVelvetMotion.current.isReduced
    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val bars = 24
        val barWidth = size.width / (bars * 1.6f)
        val spacing = (size.width - bars * barWidth) / (bars - 1).coerceAtLeast(1)
        val phase = if (isPlaying && !isReduced) {
            (positionMs / 1000.0) * (bpm.coerceIn(60, 180) / 60.0) * Math.PI
        } else 0.0
        val barColor = accentColor.copy(alpha = if (isPlaying) 0.78f else 0.25f)
        val cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
        for (i in 0 until bars) {
            val normIdx = i / bars.toFloat()
            val envelope = 1.0 - abs(normIdx - 0.5) * 0.65
            val wave = when {
                isPlaying && isReduced -> (0.35 + 0.35 * envelope).toFloat()
                isPlaying -> {
                    val a = sin(phase * 1.8 + i * 0.55) * 0.5 + 0.5
                    val b = cos(phase * 2.9 + i * 0.9) * 0.35 + 0.5
                    ((a * 0.6 + b * 0.4) * envelope).toFloat().coerceIn(0.14f, 1.0f)
                }
                else -> 0.16f
            }
            val barHeight = size.height * wave
            val left = i * (barWidth + spacing)
            val top = size.height - barHeight
            drawRoundRect(
                color = barColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = cornerRadius
            )
        }
    }
}
