package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.data.model.LibraryStatsSummary
import com.example.ui.CollectionDetailState
import com.example.ui.components.TrackRowItem
import com.example.ui.components.VelvetBottomSheetHeader
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalVelvetSemanticColors
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.VelvetShapes
import java.util.Locale

@Composable
fun CollectionDetailSheet(
    detail: CollectionDetailState,
    currentTrackId: String?,
    isPlaying: Boolean,
    onDismiss: () -> Unit,
    onPlayQueue: (List<TrackEntity>, Int) -> Unit,
    onPlayOrToggleTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalMs = detail.tracks.sumOf { it.durationMs }
    val spacing = LocalVelvetSpacing.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = spacing.xl)
            .padding(bottom = spacing.xl)
    ) {
        VelvetBottomSheetHeader(
            title = detail.title,
            subtitle = "${detail.subtitle} • ${detail.tracks.size} tracks • ${formatDuration(totalMs)}",
            artworkKey = detail.artworkKey,
            onClose = onDismiss
        )

        Spacer(Modifier.height(spacing.md))

        Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { if (detail.tracks.isNotEmpty()) onPlayQueue(detail.tracks, 0) },
                enabled = detail.tracks.isNotEmpty(),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Play All")
            }
            FilledTonalButton(
                onClick = { if (detail.tracks.isNotEmpty()) onPlayQueue(detail.tracks.shuffled(), 0) },
                enabled = detail.tracks.isNotEmpty(),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.Shuffle, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Shuffle")
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        ) {
            itemsIndexed(detail.tracks, key = { idx, t -> "${t.id}_$idx" }) { _, track ->
                val isCurrent = track.id == currentTrackId
                TrackRowItem(
                    track = track,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && isPlaying,
                    onClick = { onPlayOrToggleTrack(track, detail.tracks) },
                    onToggleFavorite = { onToggleFavorite(track) }
                )
            }
        }
    }
}

@Composable
fun ListeningStatsSheet(
    stats: LibraryStatsSummary,
    onDismiss: () -> Unit,
    onPlayTracks: (List<TrackEntity>) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearConfirm by remember { mutableStateOf(false) }
    val spacing = LocalVelvetSpacing.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = spacing.xl)
            .padding(bottom = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.md)
    ) {
        VelvetBottomSheetHeader(
            title = "Library Stats",
            subtitle = "Summary from this device",
            onClose = onDismiss
        )

        // KPI Grid
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    StatCell("Songs", "${stats.totalTracks}", Modifier.weight(1f))
                    StatCell("Albums", "${stats.totalAlbums}", Modifier.weight(1f))
                    StatCell("Artists", "${stats.totalArtists}", Modifier.weight(1f))
                    StatCell("Genres", "${stats.totalGenres}", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    StatCell("Lossless", "${stats.losslessCount}", Modifier.weight(1f), highlight = true)
                    StatCell("Total Plays", "${stats.totalPlays}", Modifier.weight(1f))
                    StatCell(
                        "Runtime",
                        "${(stats.totalDurationMs / 60_000L)} min",
                        Modifier.weight(1f)
                    )
                    StatCell(
                        "Size",
                        String.format(Locale.getDefault(), "%.1f MB", stats.totalSizeBytes / 1_048_576.0),
                        Modifier.weight(1f)
                    )
                }
            }
        }

        // Top Artists Breakdown
        if (stats.topArtists.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                    Text("Top Artists", style = MaterialTheme.typography.titleMedium)
                    val maxScore = stats.topArtists.maxOf { it.second }.coerceAtLeast(1)
                    stats.topArtists.forEach { (artist, score) ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(artist, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$score", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            LinearProgressIndicator(
                                progress = { score.toFloat() / maxScore.toFloat() },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(VelvetShapes.pill)
                            )
                        }
                    }
                }
            }
        }

        // Most Played Tracks
        if (stats.topTracks.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Most Played", style = MaterialTheme.typography.titleMedium)
                        TextButton(
                            onClick = { onPlayTracks(stats.topTracks) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) { Text("Play Top") }
                    }
                    stats.topTracks.take(5).forEachIndexed { idx, track ->
                        val interactionSource = remember { MutableInteractionSource() }
                        val isHovered by interactionSource.collectIsHoveredAsState()
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    if (isHovered) MaterialTheme.colorScheme.surfaceContainerHigh
                                    else androidx.compose.ui.graphics.Color.Transparent
                                )
                                .hoverable(interactionSource)
                                .clickable(interactionSource = interactionSource, indication = null) {
                                    onPlayTracks(listOf(track))
                                }
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = spacing.xs, vertical = spacing.xs)
                        ) {
                            Text("${idx + 1}.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(spacing.sm))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            Text("${track.playCount} plays", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        // Library Health (Duplicates, Missing Artwork, Never Played)
        val semantic = LocalVelvetSemanticColors.current
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = semantic.warning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Library Health", style = MaterialTheme.typography.titleMedium)
                }
                val dupCount = stats.duplicateGroups.size
                Text("Possible duplicates: $dupCount ${if (dupCount == 1) "group" else "groups"}", style = MaterialTheme.typography.bodySmall)
                Text("Missing cover art: ${stats.missingArtworkCount}", style = MaterialTheme.typography.bodySmall)
                Text("Unplayed songs: ${stats.neverPlayedCount}", style = MaterialTheme.typography.bodySmall)
                if (stats.forgottenTracks.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { onPlayTracks(stats.forgottenTracks) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = spacing.xs)
                            .minimumInteractiveComponentSize()
                    ) {
                        Text("Play Unheard Archive (${stats.forgottenTracks.size})")
                    }
                }
            }
        }

        OutlinedButton(
            onClick = { showClearConfirm = true },
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("stats_clear_history_button")
        ) {
            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Clear Listening History")
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Listening History?") },
            text = { Text("Resets play counts, skip counts, and listening timeline events. Your songs, playlists, and ratings are kept.") },
            confirmButton = {
                Button(onClick = {
                    showClearConfirm = false
                    onClearHistory()
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val semantic = LocalVelvetSemanticColors.current
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = if (highlight) semantic.lossless else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
