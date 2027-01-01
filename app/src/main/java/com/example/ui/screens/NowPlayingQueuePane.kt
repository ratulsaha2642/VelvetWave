package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.model.PlayerPlaybackState
import com.example.ui.components.QueueItem
import com.example.ui.components.VelvetSearchField
import com.example.ui.components.VelvetStateCard
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetTextFieldColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

private data class QueuedTrackEntry(
    val queueIndex: Int,
    val track: TrackEntity,
    val stableKey: String
)

private data class RemovedQueueTrack(
    val originalIndex: Int,
    val track: TrackEntity
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QueuePane(
    playbackState: PlayerPlaybackState,
    confirmClearQueue: Boolean = true,
    onPlayQueueItem: (Int) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onInsertQueueItem: (Int, TrackEntity) -> Unit,
    onClearQueue: () -> Unit,
    onSaveQueueAsPlaylist: (String, List<TrackEntity>) -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val motion = LocalVelvetMotion.current
    val haptics = LocalHapticFeedback.current
    var queueSearch by remember { mutableStateOf("") }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    // Stable occurrence-based keys so drag gestures survive live queue index swaps.
    val stableQueue = remember(playbackState.queue) {
        val seenCounts = HashMap<String, Int>(playbackState.queue.size)
        playbackState.queue.mapIndexed { idx, track ->
            val occurrence = seenCounts[track.id] ?: 0
            seenCounts[track.id] = occurrence + 1
            QueuedTrackEntry(
                queueIndex = idx,
                track = track,
                stableKey = "${track.id}#$occurrence"
            )
        }
    }

    val indexedQueue = remember(stableQueue, queueSearch) {
        if (queueSearch.isBlank()) {
            stableQueue
        } else {
            stableQueue.filter { entry ->
                entry.track.title.contains(queueSearch, true) ||
                    entry.track.artist.contains(queueSearch, true)
            }
        }
    }

    var draggedStableKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val avgItemHeightRef = remember { FloatArray(1) { 168f } }
    val lastAutoScrollRef = remember { LongArray(1) }
    val currentStableQueue by rememberUpdatedState(stableQueue)

    val remainingMinutes = remember(playbackState.queue, playbackState.currentIndex) {
        val start = playbackState.currentIndex.coerceAtLeast(0)
        if (start >= playbackState.queue.size) 0L
        else {
            var totalMs = 0L
            for (i in start until playbackState.queue.size) {
                totalMs += playbackState.queue[i].durationMs.coerceAtLeast(0L)
            }
            totalMs / 60_000L
        }
    }

    var recentlyRemoved by remember { mutableStateOf<RemovedQueueTrack?>(null) }
    var savedBannerText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(recentlyRemoved) {
        if (recentlyRemoved != null) {
            delay(4_000L)
            recentlyRemoved = null
        }
    }

    LaunchedEffect(savedBannerText) {
        if (savedBannerText != null) {
            delay(3_000L)
            savedBannerText = null
        }
    }

    fun removeWithUndo(index: Int, track: TrackEntity) {
        recentlyRemoved = RemovedQueueTrack(index, track)
        onRemoveQueueItem(index)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
            ) {
                Text(
                    text = if (remainingMinutes > 0L) {
                        "${playbackState.queue.size} in queue • ${remainingMinutes}m left"
                    } else {
                        "${playbackState.queue.size} in queue"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
            Row {
                IconButton(
                    onClick = {
                        val targetIdx = indexedQueue.indexOfFirst { it.queueIndex == playbackState.currentIndex }
                        if (targetIdx >= 0) {
                            scope.launch {
                                listState.animateScrollToItem(targetIdx)
                            }
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("queue_jump_current_button")
                ) {
                    Icon(Icons.Filled.MyLocation, contentDescription = "Jump to current track")
                }
                IconButton(
                    onClick = { showSaveDialog = true },
                    enabled = playbackState.queue.isNotEmpty(),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("queue_save_playlist_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Save queue as playlist")
                }
                IconButton(
                    onClick = {
                        if (confirmClearQueue) showClearConfirmDialog = true
                        else onClearQueue()
                    },
                    enabled = playbackState.queue.isNotEmpty(),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("queue_clear_button")
                ) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear queue")
                }
            }
        }

        VelvetSearchField(
            query = queueSearch,
            onQueryChange = { queueSearch = it },
            placeholder = stringResource(R.string.queue_filter_placeholder),
            modifier = Modifier
                .padding(bottom = 8.dp)
                .testTag("queue_filter_input")
        )

        val removed = recentlyRemoved
        if (removed != null) {
            Surface(
                shape = VelvetShapes.card,
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("queue_undo_banner")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Text(
                        text = "Removed \"${removed.track.title}\"",
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = {
                            onInsertQueueItem(removed.originalIndex, removed.track)
                            recentlyRemoved = null
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("queue_undo_button")
                    ) {
                        Text(
                            text = "Undo",
                            color = MaterialTheme.colorScheme.inversePrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else if (savedBannerText != null) {
            Surface(
                shape = VelvetShapes.card,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("queue_saved_banner")
            ) {
                Text(
                    text = savedBannerText.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                )
            }
        }

        if (indexedQueue.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 16.dp)
            ) {
                VelvetStateCard(
                    icon = Icons.AutoMirrored.Filled.QueueMusic,
                    title = if (playbackState.queue.isEmpty()) stringResource(R.string.queue_empty_title) else stringResource(R.string.queue_filter_empty_title),
                    subtitle = if (playbackState.queue.isEmpty()) {
                        stringResource(R.string.queue_empty_subtitle)
                    } else {
                        "No queued tracks match \"$queueSearch\"."
                    }
                )
            }
        } else {
            val allowReorder = queueSearch.isBlank()
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("queue_lazy_list")
            ) {
                itemsIndexed(
                    items = indexedQueue,
                    key = { _, entry -> entry.stableKey },
                    contentType = { _, _ -> "queue_item" }
                ) { _, entry ->
                    val index = entry.queueIndex
                    val track = entry.track
                    val isCurrent = index == playbackState.currentIndex
                    val isPlayed = playbackState.currentIndex >= 0 && index < playbackState.currentIndex
                    val isDraggingThis = draggedStableKey == entry.stableKey

                    val stableKeyRef = entry.stableKey
                    val currentTrack by rememberUpdatedState(track)
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart && draggedStableKey == null) {
                                val liveIdx = currentStableQueue.indexOfFirst { it.stableKey == stableKeyRef }
                                if (liveIdx in currentStableQueue.indices) {
                                    if (!motion.isLowEndDevice) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    removeWithUndo(liveIdx, currentTrack)
                                    true
                                } else {
                                    false
                                }
                            } else {
                                false
                            }
                        }
                    )

                    val itemMotionModifier = if (!isDraggingThis && !motion.isReduced && !motion.isLowEndDevice) {
                        Modifier.animateItem()
                    } else {
                        Modifier
                    }

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = false,
                        enableDismissFromEndToStart = draggedStableKey == null,
                        backgroundContent = {
                            val isDismissing = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                            Box(
                                contentAlignment = Alignment.CenterEnd,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(
                                        if (isDismissing) MaterialTheme.colorScheme.errorContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                    .padding(horizontal = 20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = "Remove ${track.title}",
                                    tint = if (isDismissing) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        modifier = itemMotionModifier
                            .zIndex(if (isDraggingThis) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDraggingThis) dragOffsetY else 0f
                                shadowElevation = if (isDraggingThis && !motion.isLowEndDevice) 10f else 0f
                                alpha = if (isPlayed && !isDraggingThis) 0.58f else 1f
                            }
                            .onSizeChanged { sz ->
                                if (sz.height > 0) avgItemHeightRef[0] = sz.height.toFloat()
                            }
                    ) {
                        QueueItem(
                            track = track,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && playbackState.isPlaying,
                            canMoveUp = allowReorder && index > 0,
                            canMoveDown = allowReorder && index < playbackState.queue.lastIndex,
                            isDragging = isDraggingThis,
                            onPlay = { onPlayQueueItem(index) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onMoveUp = {
                                if (index > 0 && index <= currentStableQueue.lastIndex) {
                                    onMoveQueueItem(index, index - 1)
                                }
                            },
                            onMoveDown = {
                                if (index >= 0 && index < currentStableQueue.lastIndex) {
                                    onMoveQueueItem(index, index + 1)
                                }
                            },
                            onRemove = {
                                val liveIdx = currentStableQueue.indexOfFirst { it.stableKey == stableKeyRef }
                                if (liveIdx in currentStableQueue.indices) {
                                    removeWithUndo(liveIdx, track)
                                }
                            },
                            onDragStart = if (allowReorder) {
                                {
                                    draggedStableKey = entry.stableKey
                                    dragOffsetY = 0f
                                    if (!motion.isLowEndDevice) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                }
                            } else null,
                            onDragDelta = if (allowReorder) {
                                { delta ->
                                    if (draggedStableKey == entry.stableKey) {
                                        dragOffsetY += delta
                                        val stepPx = avgItemHeightRef[0].coerceAtLeast(80f)
                                        val liveQueue = currentStableQueue
                                        val liveIdx = liveQueue.indexOfFirst { it.stableKey == entry.stableKey }
                                        if (liveIdx >= 0) {
                                            val nowMs = System.currentTimeMillis()
                                            if (dragOffsetY > stepPx * 0.6f && liveIdx < liveQueue.lastIndex) {
                                                onMoveQueueItem(liveIdx, liveIdx + 1)
                                                dragOffsetY -= stepPx
                                                if (!motion.isLowEndDevice) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                val lastVis = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                                                if (liveIdx + 1 >= lastVis - 1 && nowMs - lastAutoScrollRef[0] >= 120L) {
                                                    lastAutoScrollRef[0] = nowMs
                                                    scope.launch { listState.scrollToItem((listState.firstVisibleItemIndex + 1).coerceAtMost(liveQueue.lastIndex)) }
                                                }
                                            } else if (dragOffsetY < -stepPx * 0.6f && liveIdx > 0) {
                                                onMoveQueueItem(liveIdx, liveIdx - 1)
                                                dragOffsetY += stepPx
                                                if (!motion.isLowEndDevice) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                if (liveIdx - 1 <= listState.firstVisibleItemIndex && nowMs - lastAutoScrollRef[0] >= 120L) {
                                                    lastAutoScrollRef[0] = nowMs
                                                    scope.launch { listState.scrollToItem((listState.firstVisibleItemIndex - 1).coerceAtLeast(0)) }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else null,
                            onDragEnd = if (allowReorder) {
                                {
                                    draggedStableKey = null
                                    dragOffsetY = 0f
                                }
                            } else null
                        )
                    }
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            shape = VelvetShapes.dialog,
            title = { Text("Clear playback queue?") },
            text = {
                val count = playbackState.queue.size
                Text("This stops playback and removes $count ${if (count == 1) "queued track" else "queued tracks"}. Your library files stay untouched.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirmDialog = false
                        recentlyRemoved = null
                        onClearQueue()
                    },
                    modifier = Modifier.testTag("confirm_clear_queue_button")
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSaveDialog) {
        val upNextTracks = remember(playbackState.queue, playbackState.currentIndex) {
            val start = playbackState.currentIndex.coerceAtLeast(0)
            if (start < playbackState.queue.size) playbackState.queue.subList(start, playbackState.queue.size).toList()
            else emptyList()
        }
        val showScopePicker = playbackState.currentIndex > 0 && upNextTracks.isNotEmpty()
        var saveUpNextOnly by remember { mutableStateOf(false) }
        val defaultName = remember {
            val cal = Calendar.getInstance()
            val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            "Queue • ${monthNames[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.DAY_OF_MONTH)}"
        }
        var name by remember { mutableStateOf(defaultName) }
        val tracksToSave = if (showScopePicker && saveUpNextOnly) upNextTracks else playbackState.queue

        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            shape = VelvetShapes.dialog,
            title = { Text("Save Queue as Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Playlist Name") },
                        singleLine = true,
                        shape = VelvetShapes.inputField,
                        colors = velvetTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_queue_name_input")
                    )
                    if (showScopePicker) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !saveUpNextOnly,
                                onClick = { saveUpNextOnly = false },
                                shape = CircleShape,
                                label = { Text("All (${playbackState.queue.size})") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                            FilterChip(
                                selected = saveUpNextOnly,
                                onClick = { saveUpNextOnly = true },
                                shape = CircleShape,
                                label = { Text("Up next (${upNextTracks.size})") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                        }
                    } else {
                        Text(
                            text = "${tracksToSave.size} ${if (tracksToSave.size == 1) "track" else "tracks"} will be saved in current order.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = name.trim()
                        onSaveQueueAsPlaylist(trimmed, tracksToSave)
                        savedBannerText = "Saved \"$trimmed\" (${tracksToSave.size} tracks)"
                        showSaveDialog = false
                    },
                    enabled = name.isNotBlank() && tracksToSave.isNotEmpty(),
                    modifier = Modifier.testTag("save_queue_confirm_button")
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            }
        )
    }
}
