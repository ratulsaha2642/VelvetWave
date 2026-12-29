package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.RepeatModeState
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetSearchFieldColors

data class VelvetFilterChipOption(
    val id: String,
    val label: String,
    val selected: Boolean,
    val testTag: String? = null
)

@Composable
fun VelvetSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        action?.invoke()
    }
}

@Composable
fun VelvetBottomSheetHeader(
    title: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    artworkKey: String? = null,
    closeTestTag: String? = null,
    trailingActions: (@Composable () -> Unit)? = null
) {
    val spacing = LocalVelvetSpacing.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            if (!artworkKey.isNullOrBlank()) {
                AlbumArtwork(
                    artworkKey = artworkKey,
                    contentDescription = title,
                    modifier = Modifier.size(44.dp),
                    shape = MaterialTheme.shapes.small,
                    targetSizePx = 144
                )
                Spacer(Modifier.width(spacing.md))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            trailingActions?.invoke()
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .let { if (closeTestTag != null) it.testTag(closeTestTag) else it }
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Close")
            }
        }
    }
}

@Composable
fun VelvetSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    clearContentDescription: String = "Clear search"
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Close, contentDescription = clearContentDescription)
                }
            }
        } else null,
        placeholder = {
            Text(
                text = placeholder,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        singleLine = true,
        shape = VelvetShapes.searchField,
        colors = velvetSearchFieldColors(),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun MusicFilterChips(
    options: List<VelvetFilterChipOption>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val spacing = LocalVelvetSpacing.current
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
        contentPadding = PaddingValues(vertical = 2.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        items(options, key = { it.id }) { option ->
            FilterChip(
                selected = option.selected,
                onClick = { onToggle(option.id) },
                leadingIcon = if (option.selected) {
                    {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                        )
                    }
                } else null,
                label = {
                    Text(
                        text = option.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                shape = VelvetShapes.chip,
                modifier = if (option.testTag != null) Modifier.testTag(option.testTag) else Modifier
            )
        }
        if (trailingContent != null) {
            item(key = "filter_trailing") { trailingContent() }
        }
    }
}

@Composable
fun AlbumCard(
    album: AlbumSummary,
    isGrid: Boolean,
    metaSummary: String,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = LocalVelvetSpacing.current
    val motion = LocalVelvetMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered = if (motion.isLowEndDevice) {
        false
    } else {
        interactionSource.collectIsHoveredAsState().value
    }
    if (isGrid) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (isHovered) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
            modifier = modifier
                .clip(MaterialTheme.shapes.large)
                .then(if (motion.isLowEndDevice) Modifier else Modifier.hoverable(interactionSource = interactionSource))
                .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onOpen)
        ) {
            Column(modifier = Modifier.padding(spacing.sm + 2.dp)) {
                AlbumArtwork(
                    artworkKey = album.artworkKey,
                    contentDescription = album.name,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(142.dp),
                    shape = MaterialTheme.shapes.medium,
                    targetSizePx = 320
                )
                Spacer(Modifier.height(spacing.sm))
                Text(
                    text = album.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = album.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                LosslessSpecText(metaSummary, isLossless = album.isLossless)
            }
        }
    } else {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = if (isHovered) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
            modifier = modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .hoverable(interactionSource = interactionSource)
                .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onOpen)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(spacing.sm + 2.dp)
            ) {
                AlbumArtwork(
                    artworkKey = album.artworkKey,
                    contentDescription = album.name,
                    modifier = Modifier.size(52.dp),
                    shape = MaterialTheme.shapes.small,
                    targetSizePx = 144
                )
                Spacer(Modifier.width(spacing.md))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = metaSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onPlay,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play ${album.name}")
                }
            }
        }
    }
}

@Composable
fun ArtistCard(
    artist: ArtistSummary,
    subtitle: String,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = LocalVelvetSpacing.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isHovered) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .hoverable(interactionSource = interactionSource)
            .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onOpen)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(spacing.md)
        ) {
            if (artist.artworkKey.isNotBlank()) {
                AlbumArtwork(
                    artworkKey = artist.artworkKey,
                    contentDescription = artist.name,
                    modifier = Modifier.size(48.dp),
                    shape = VelvetShapes.pill,
                    targetSizePx = 144
                )
            } else {
                Surface(
                    shape = VelvetShapes.pill,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
            Spacer(Modifier.width(spacing.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onPlay,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play ${artist.name}")
            }
        }
    }
}

@Composable
fun PlaybackControls(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: RepeatModeState,
    onToggleShuffle: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = LocalVelvetMotion.current
    val targetPlayCorner = if (isPlaying) 24.dp else 40.dp
    val playCorner = if (motion.isReduced || motion.isExtremeLowEnd) {
        targetPlayCorner
    } else {
        animateDpAsState(
            targetValue = targetPlayCorner,
            animationSpec = motion.expressiveSpring(),
            label = "playCornerMorph"
        ).value
    }
    val playWidth = if (isPlaying) 80.dp else 76.dp
    val animatedPlayWidth = if (motion.isReduced || motion.isExtremeLowEnd) {
        playWidth
    } else {
        animateDpAsState(
            targetValue = playWidth,
            animationSpec = motion.expressiveSpring(),
            label = "playWidthMorph"
        ).value
    }
    val targetPlayBg = if (isPlaying) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val targetPlayFg = if (isPlaying) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val playBg = if (motion.isReduced || motion.isExtremeLowEnd || motion.disableAnimations) {
        targetPlayBg
    } else {
        animateColorAsState(
            targetValue = targetPlayBg,
            animationSpec = motion.fastTween(180),
            label = "playBgMorph"
        ).value
    }
    val playFg = if (motion.isReduced || motion.isExtremeLowEnd || motion.disableAnimations) {
        targetPlayFg
    } else {
        animateColorAsState(
            targetValue = targetPlayFg,
            animationSpec = motion.fastTween(180),
            label = "playFgMorph"
        ).value
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (shuffleEnabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    else Color.Transparent
                )
                .semantics { selected = shuffleEnabled }
                .testTag("np_shuffle_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
                tint = if (shuffleEnabled) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                modifier = Modifier.size(22.dp)
            )
        }

        IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f))
                .testTag("np_prev_button")
        ) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = "Previous track",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(32.dp)
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = animatedPlayWidth, height = 76.dp)
                .clip(RoundedCornerShape(playCorner))
                .background(playBg)
                .clickable(role = Role.Button, onClick = onTogglePlayPause)
                .testTag("np_play_pause_button")
        ) {
            if (motion.isReduced || motion.isLowEndDevice || motion.disableAnimations) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = playFg,
                    modifier = Modifier.size(36.dp)
                )
            } else {
                AnimatedContent(
                    targetState = isPlaying,
                    label = "playPauseIconMorph"
                ) { playing ->
                    Icon(
                        imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (playing) "Pause" else "Play",
                        tint = playFg,
                        modifier = Modifier.size(36.dp)
                    )
                }
            }
        }

        IconButton(
            onClick = onSkipNext,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f))
                .testTag("np_next_button")
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = "Next track",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(32.dp)
            )
        }

        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (repeatMode != RepeatModeState.OFF) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    else Color.Transparent
                )
                .semantics { selected = repeatMode != RepeatModeState.OFF }
                .testTag("np_repeat_button")
        ) {
            Icon(
                imageVector = if (repeatMode == RepeatModeState.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = when (repeatMode) {
                    RepeatModeState.OFF -> "Repeat off"
                    RepeatModeState.ALL -> "Repeat all"
                    RepeatModeState.ONE -> "Repeat one"
                },
                tint = if (repeatMode != RepeatModeState.OFF) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun QueueItem(
    track: TrackEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    isDragging: Boolean = false,
    onDragStart: (() -> Unit)? = null,
    onDragDelta: ((Float) -> Unit)? = null,
    onDragEnd: (() -> Unit)? = null
) {
    val motion = LocalVelvetMotion.current
    val spacing = LocalVelvetSpacing.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered = if (motion.isLowEndDevice) {
        false
    } else {
        interactionSource.collectIsHoveredAsState().value
    }
    var dragAccumulatedPx by remember { mutableFloatStateOf(0f) }
    var showOverflow by remember { mutableStateOf(false) }

    val targetContainerColor = when {
        isDragging -> MaterialTheme.colorScheme.surfaceContainerHighest
        isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
        isHovered -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
        else -> Color.Transparent
    }
    val containerColor = if (motion.isLowEndDevice || motion.disableAnimations || isDragging) {
        targetContainerColor
    } else {
        animateColorAsState(
            targetValue = targetContainerColor,
            animationSpec = motion.fastTween(160),
            label = "queueItemBg"
        ).value
    }

    val a11yActions = remember(canMoveUp, canMoveDown, track.id) {
        buildList {
            if (canMoveUp) {
                add(CustomAccessibilityAction("Move up") { onMoveUp(); true })
            }
            if (canMoveDown) {
                add(CustomAccessibilityAction("Move down") { onMoveDown(); true })
            }
            add(CustomAccessibilityAction("Remove from queue") { onRemove(); true })
        }
    }

    val canDrag = canMoveUp || canMoveDown
    val useExternalDrag = onDragStart != null && onDragDelta != null && onDragEnd != null
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragDelta by rememberUpdatedState(onDragDelta)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(containerColor)
            .then(if (motion.isLowEndDevice) Modifier else Modifier.hoverable(interactionSource = interactionSource))
            .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), role = Role.Button, onClick = onPlay)
            .semantics {
                selected = isCurrent
                customActions = a11yActions
            }
            .testTag("queue_item_${track.id}")
    ) {
        val compactActions = maxWidth < 380.dp
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.xs, vertical = spacing.xs)
        ) {
            val dragModifier = if (!canDrag) {
                Modifier
            } else if (useExternalDrag) {
                Modifier.pointerInput(track.id) {
                    detectVerticalDragGestures(
                        onDragStart = { currentOnDragStart?.invoke() },
                        onDragEnd = { currentOnDragEnd?.invoke() },
                        onDragCancel = { currentOnDragEnd?.invoke() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            currentOnDragDelta?.invoke(dragAmount)
                        }
                    )
                }
            } else {
                Modifier.draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        dragAccumulatedPx += delta
                        if (dragAccumulatedPx <= -44f && canMoveUp) {
                            dragAccumulatedPx = 0f
                            onMoveUp()
                        } else if (dragAccumulatedPx >= 44f && canMoveDown) {
                            dragAccumulatedPx = 0f
                            onMoveDown()
                        }
                    },
                    onDragStopped = { dragAccumulatedPx = 0f }
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .then(dragModifier)
                    .testTag("queue_drag_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = "Reorder ${track.title}",
                    tint = when {
                        isDragging -> MaterialTheme.colorScheme.primary
                        canDrag -> MaterialTheme.colorScheme.onSurfaceVariant
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    },
                    modifier = Modifier.size(20.dp)
                )
            }

            Box(modifier = Modifier.size(44.dp)) {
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
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.width(spacing.sm + 2.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} • ${formatDuration(track.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (compactActions) {
                Box {
                    IconButton(
                        onClick = { showOverflow = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Queue actions for ${track.title}")
                    }
                    DropdownMenu(
                        expanded = showOverflow,
                        onDismissRequest = { showOverflow = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(if (track.isFavorite) "Remove favorite" else "Favorite track") },
                            leadingIcon = {
                                Icon(
                                    if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                showOverflow = false
                                onToggleFavorite()
                            }
                        )
                        if (canMoveUp) {
                            DropdownMenuItem(
                                text = { Text("Move up") },
                                leadingIcon = { Icon(Icons.Filled.ArrowUpward, contentDescription = null) },
                                onClick = {
                                    showOverflow = false
                                    onMoveUp()
                                }
                            )
                        }
                        if (canMoveDown) {
                            DropdownMenuItem(
                                text = { Text("Move down") },
                                leadingIcon = { Icon(Icons.Filled.ArrowDownward, contentDescription = null) },
                                onClick = {
                                    showOverflow = false
                                    onMoveDown()
                                }
                            )
                        }
                    }
                }
            } else {
                if (canMoveUp) {
                    IconButton(
                        onClick = onMoveUp,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                    }
                }
                if (canMoveDown) {
                    IconButton(
                        onClick = onMoveDown,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                    }
                }
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Remove from queue", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun VelvetStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    primaryLabel: String? = null,
    onPrimaryClick: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null
) {
    val spacing = LocalVelvetSpacing.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            modifier = Modifier.padding(spacing.xl)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
            Text(text = title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (primaryLabel != null && onPrimaryClick != null) {
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    Button(
                        onClick = onPrimaryClick,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(primaryLabel)
                    }
                    if (secondaryLabel != null && onSecondaryClick != null) {
                        OutlinedButton(
                            onClick = onSecondaryClick,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(secondaryLabel)
                        }
                    }
                }
            } else if (secondaryLabel != null && onSecondaryClick != null) {
                FilledTonalButton(
                    onClick = onSecondaryClick,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(secondaryLabel)
                }
            }
        }
    }
}
