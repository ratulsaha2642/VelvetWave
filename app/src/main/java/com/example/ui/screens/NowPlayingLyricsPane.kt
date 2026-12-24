package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.LyricLineEntity
import com.example.data.local.TrackEntity
import com.example.data.model.PlaybackProgress
import com.example.settings.LyricsTextAlignment
import com.example.ui.components.VelvetSearchField
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.VelvetShapes
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@Composable
internal fun SyncedLyricsPane(
    track: TrackEntity,
    lyrics: List<LyricLineEntity>,
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long,
    lyricFontSizeSp: Int,
    lyricOffsetMs: Long,
    lyricsAlignment: LyricsTextAlignment = LyricsTextAlignment.START,
    lyricsLineSpacingDp: Int = 10,
    highlightCurrentLyric: Boolean = true,
    synchronizedScrolling: Boolean = true,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onSeekToLine: (LyricLineEntity) -> Unit,
    onImportLrc: () -> Unit,
    onExportLrc: () -> Unit,
    onEditLyrics: () -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onAdjustFontSize: (Int) -> Unit,
    onShareLyricLine: (LyricLineEntity) -> Unit
) {
    val livePosMs = progressFlow?.collectAsStateWithLifecycle()?.value?.positionMs ?: fallbackPositionMs
    val activeIndex = remember(lyrics, livePosMs, lyricOffsetMs) {
        val effectivePos = livePosMs + lyricOffsetMs + 250L
        lyrics.indexOfLast { it.timestampMs <= effectivePos }
    }
    val listState = rememberLazyListState()
    var lyricSearch by remember { mutableStateOf("") }

    LaunchedEffect(activeIndex, lyricSearch, synchronizedScrolling, lyrics.size) {
        if (synchronizedScrolling && activeIndex >= 0 && lyrics.isNotEmpty() && lyricSearch.isBlank()) {
            listState.animateScrollToItem((activeIndex - 1).coerceIn(0, (lyrics.size - 1).coerceAtLeast(0)))
        }
    }

    val displayed = remember(lyrics, lyricSearch) {
        if (lyricSearch.isBlank()) lyrics
        else lyrics.filter { it.text.contains(lyricSearch, ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (isFullscreen) "${track.title} • Lyrics" else stringResource(R.string.lyrics_tap_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Row {
                IconButton(onClick = onEditLyrics, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit lyrics")
                }
                if (lyrics.isNotEmpty()) {
                    IconButton(onClick = onExportLrc, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.FileDownload, contentDescription = "Export .lrc")
                    }
                }
                IconButton(onClick = onToggleFullscreen, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.Filled.Fullscreen, contentDescription = "Fullscreen lyrics")
                }
                FilledTonalButton(
                    onClick = onImportLrc,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.testTag("import_lrc_button")
                ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.lyrics_import_lrc))
                }
            }
        }

        // Offset + Font Size + Search bar
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            item {
                FilterChip(
                    selected = false,
                    onClick = { onAdjustOffset(lyricOffsetMs - 200L) },
                    shape = VelvetShapes.chip,
                    label = { Text("-0.2s") }
                )
            }
            item {
                FilterChip(
                    selected = lyricOffsetMs != 0L,
                    onClick = { onAdjustOffset(0L) },
                    shape = VelvetShapes.chip,
                    label = { Text(String.format(Locale.getDefault(), "Sync %+.1fs", lyricOffsetMs / 1000f)) }
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = { onAdjustOffset(lyricOffsetMs + 200L) },
                    shape = VelvetShapes.chip,
                    label = { Text("+0.2s") }
                )
            }
            item {
                FilterChip(
                    selected = lyricFontSizeSp != 22,
                    onClick = {
                        val next = when {
                            lyricFontSizeSp <= 18 -> 22
                            lyricFontSizeSp <= 22 -> 26
                            else -> 18
                        }
                        onAdjustFontSize(next)
                    },
                    shape = VelvetShapes.chip,
                    label = { Text("Size ${lyricFontSizeSp}sp") }
                )
            }
        }

        if (lyrics.isNotEmpty()) {
            VelvetSearchField(
                query = lyricSearch,
                onQueryChange = { lyricSearch = it },
                placeholder = "Search lyrics",
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        val motion = LocalVelvetMotion.current
        if (displayed.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.Lyrics, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (lyrics.isEmpty()) stringResource(R.string.lyrics_empty) else "No lyric lines match \"$lyricSearch\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(lyricsLineSpacingDp.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items = displayed,
                    key = { idx, line -> "${line.id}_$idx" },
                    contentType = { _, _ -> "lyric_line" }
                ) { index, line ->
                    val isActive = highlightCurrentLyric && lyricSearch.isBlank() && index == activeIndex
                    val scale = if (motion.isReduced || motion.isLowEndDevice) {
                        1.0f
                    } else {
                        animateFloatAsState(
                            targetValue = if (isActive) 1.02f else 0.98f,
                            animationSpec = motion.spatialSpring(),
                            label = "lyricScale"
                        ).value
                    }
                    val targetTextColor = if (isActive) {
                        MaterialTheme.colorScheme.onBackground
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                    }
                    val textColor = if (motion.isReduced || motion.isLowEndDevice) {
                        targetTextColor
                    } else {
                        animateColorAsState(
                            targetValue = targetTextColor,
                            animationSpec = motion.fastTween(180),
                            label = "lyricColor"
                        ).value
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .scale(scale)
                            .clip(MaterialTheme.shapes.medium)
                            .background(
                                if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f)
                                else Color.Transparent
                            )
                            .clickable { onSeekToLine(line) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("lyric_line_$index")
                    ) {
                        Text(
                            text = line.text,
                            textAlign = if (lyricsAlignment == LyricsTextAlignment.CENTER) TextAlign.Center else TextAlign.Start,
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = lyricFontSizeSp.sp),
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            color = textColor,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onShareLyricLine(line) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.FormatQuote, contentDescription = "Share lyric quote", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
