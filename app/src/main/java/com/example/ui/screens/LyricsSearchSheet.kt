package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.lyrics.LyricsCandidate
import com.example.lyrics.LyricsMatchConfidence
import com.example.ui.components.VelvetBottomSheetHeader
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalVelvetSemanticColors
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetTextFieldColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsSearchSheet(
    track: TrackEntity,
    initialAlternatives: List<LyricsCandidate>,
    searchResults: List<LyricsCandidate>,
    isSearching: Boolean,
    onSearch: (title: String, artist: String, album: String) -> Unit,
    onSelectCandidate: (LyricsCandidate) -> Unit,
    onDismiss: () -> Unit
) {
    var titleQuery by remember(track.id) { mutableStateOf(track.title) }
    var artistQuery by remember(track.id) {
        mutableStateOf(if (track.artist.equals("Unknown Artist", ignoreCase = true)) "" else track.artist)
    }
    var albumQuery by remember(track.id) {
        mutableStateOf(if (track.album.equals("Unknown Album", ignoreCase = true)) "" else track.album)
    }

    val displayed = remember(searchResults, initialAlternatives) {
        if (searchResults.isNotEmpty()) searchResults else initialAlternatives
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = VelvetShapes.sheet,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .testTag("lyrics_search_sheet")
        ) {
            VelvetBottomSheetHeader(
                title = "Find Lyrics",
                subtitle = "Search providers or pick an alternate version",
                onClose = onDismiss
            )
            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = titleQuery,
                onValueChange = { titleQuery = it },
                label = { Text("Song title") },
                singleLine = true,
                shape = VelvetShapes.inputField,
                colors = velvetTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lyrics_search_title_input")
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = artistQuery,
                    onValueChange = { artistQuery = it },
                    label = { Text("Artist") },
                    singleLine = true,
                    shape = VelvetShapes.inputField,
                    colors = velvetTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = albumQuery,
                    onValueChange = { albumQuery = it },
                    label = { Text("Album") },
                    singleLine = true,
                    shape = VelvetShapes.inputField,
                    colors = velvetTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { onSearch(titleQuery, artistQuery, albumQuery) },
                enabled = titleQuery.isNotBlank() && !isSearching,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lyrics_search_submit_button")
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (isSearching) "Searching…" else "Search Providers")
            }

            if (isSearching) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                )
            }

            Spacer(Modifier.height(12.dp))
            if (displayed.isEmpty() && !isSearching) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lyrics,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Tap Search Providers to look for matching synced or plain lyrics.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (displayed.isNotEmpty()) {
                Text(
                    text = if (searchResults.isNotEmpty()) "Search results (${displayed.size})" else "Suggested matches (${displayed.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(displayed.distinctBy { it.id }, key = { it.id }) { candidate ->
                        LyricsCandidateRow(
                            candidate = candidate,
                            trackDurationMs = track.durationMs,
                            onClick = {
                                onSelectCandidate(candidate)
                                onDismiss()
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun LyricsCandidateRow(
    candidate: LyricsCandidate,
    trackDurationMs: Long,
    onClick: () -> Unit
) {
    val semantic = LocalVelvetSemanticColors.current
    val badgeColor = when (candidate.confidence) {
        LyricsMatchConfidence.EXACT, LyricsMatchConfidence.HIGH -> semantic.success
        LyricsMatchConfidence.MEDIUM -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val durationText = if (candidate.durationMs > 0L) formatDuration(candidate.durationMs) else ""
    val diffSec = if (trackDurationMs > 0L && candidate.durationMs > 0L) {
        kotlin.math.abs(trackDurationMs - candidate.durationMs) / 1000L
    } else null

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag("lyrics_candidate_${candidate.id}")
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = candidate.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (candidate.isSynced) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Synced",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                } else if (candidate.isInstrumental) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "Instrumental",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = buildString {
                    append(candidate.artist)
                    if (candidate.album.isNotBlank()) append(" • ${candidate.album}")
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (candidate.previewLine.isNotBlank()) {
                Text(
                    text = "\"${candidate.previewLine}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = candidate.providerName,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = candidate.confidence.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = badgeColor
                )
                if (durationText.isNotEmpty()) {
                    val diffNote = if (diffSec != null && diffSec >= 3L) " (±${diffSec}s)" else ""
                    Text(
                        text = "$durationText$diffNote",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = "Use these lyrics",
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
            modifier = Modifier.size(20.dp)
        )
    }
}
