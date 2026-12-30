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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.LyricLineEntity
import com.example.data.local.TrackEntity
import com.example.data.model.PlaybackProgress
import com.example.lyrics.LyricsCandidate
import com.example.lyrics.LyricsLoadState
import com.example.lyrics.LyricsParser
import com.example.lyrics.LyricsSyncEngine
import com.example.lyrics.RichLyricLine
import com.example.settings.LyricsTextAlignment
import com.example.ui.components.VelvetLoadingIndicator
import com.example.ui.components.VelvetSearchField
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetSliderColors
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

@Composable
internal fun SyncedLyricsPane(
    track: TrackEntity,
    lyrics: List<LyricLineEntity>,
    lyricsState: LyricsLoadState = LyricsLoadState.Idle,
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long,
    isPlaying: Boolean = false,
    durationMs: Long = track.durationMs,
    lyricFontSizeSp: Int,
    lyricOffsetMs: Long,
    lyricsAlignment: LyricsTextAlignment = LyricsTextAlignment.START,
    lyricsLineSpacingDp: Int = 10,
    highlightCurrentLyric: Boolean = true,
    synchronizedScrolling: Boolean = true,
    wordByWordEnabled: Boolean = true,
    showTranslationDefault: Boolean = true,
    plainModeDefault: Boolean = false,
    isFullscreen: Boolean,
    onToggleFullscreen: () -> Unit,
    onSeekToLine: (LyricLineEntity) -> Unit,
    onTogglePlayPause: () -> Unit = {},
    onSeekToPosition: (Long) -> Unit = {},
    onImportLrc: () -> Unit,
    onExportLrc: () -> Unit,
    onEditLyrics: () -> Unit,
    onSearchLyrics: () -> Unit = {},
    onRetryFetch: () -> Unit = {},
    onSelectCandidate: (LyricsCandidate) -> Unit = {},
    onAdjustOffset: (Long) -> Unit,
    onAdjustFontSize: (Int) -> Unit,
    onShareLyricLine: (LyricLineEntity) -> Unit
) {
    val readyDoc = (lyricsState as? LyricsLoadState.Ready)?.document
        ?.takeIf { it.trackId == track.id }

    val richLines: List<RichLyricLine> = remember(readyDoc, lyrics) {
        when {
            readyDoc != null -> readyDoc.lines
            lyrics.isNotEmpty() -> LyricsParser.fromEntities(lyrics)
            else -> emptyList()
        }
    }

    val docIsSynced = readyDoc?.isSynced ?: lyrics.isNotEmpty()
    val docHasTranslation = remember(readyDoc, richLines) {
        readyDoc?.hasTranslation == true || richLines.any { !it.translationText.isNullOrBlank() }
    }
    val docIsInstrumental = readyDoc?.isInstrumental == true

    var plainMode by remember(track.id, plainModeDefault) { mutableStateOf(plainModeDefault) }
    var showTranslation by remember(track.id, showTranslationDefault) { mutableStateOf(showTranslationDefault) }
    var lyricSearch by remember(track.id) { mutableStateOf("") }

    val effectiveSynced = docIsSynced && !plainMode && !docIsInstrumental
    val displayedLines = remember(richLines, lyricSearch) {
        if (lyricSearch.isBlank()) richLines
        else richLines.filter {
            it.text.contains(lyricSearch, ignoreCase = true) ||
                (it.translationText?.contains(lyricSearch, ignoreCase = true) == true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header row: track/source info + actions (never recomposes on playback ticks)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isFullscreen) track.title else stringResource(R.string.lyrics_tap_hint),
                    style = if (isFullscreen) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodySmall,
                    fontWeight = if (isFullscreen) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isFullscreen) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sourceLabel = when {
                    readyDoc != null -> buildString {
                        append(readyDoc.format.displayLabel)
                        if (readyDoc.providerName.isNotBlank()) append(" • ${readyDoc.providerName}")
                    }
                    isFullscreen -> track.artist
                    else -> null
                }
                if (!sourceLabel.isNullOrBlank()) {
                    Text(
                        text = sourceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("lyrics_source_label")
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onSearchLyrics,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("lyrics_search_button")
                ) {
                    Icon(Icons.Filled.Search, contentDescription = "Search or change lyrics")
                }
                IconButton(
                    onClick = onEditLyrics,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit lyrics")
                }
                if (richLines.isNotEmpty() && !docIsInstrumental) {
                    IconButton(
                        onClick = onExportLrc,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = "Export .lrc")
                    }
                }
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen lyrics" else "Fullscreen lyrics"
                    )
                }
                if (!isFullscreen) {
                    FilledTonalButton(
                        onClick = onImportLrc,
                        shape = CircleShape,
                        modifier = Modifier.testTag("import_lrc_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.lyrics_import_lrc))
                    }
                }
            }
        }

        // Utility chips (never recompose on playback ticks)
        if (richLines.isNotEmpty() && !docIsInstrumental) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                if (docIsSynced) {
                    item(key = "lyrics_mode_chip") {
                        FilterChip(
                            selected = plainMode,
                            onClick = { plainMode = !plainMode },
                            shape = CircleShape,
                            label = { Text(if (plainMode) "Plain" else "Synced") },
                            modifier = Modifier.testTag("lyrics_mode_toggle")
                        )
                    }
                }
                if (effectiveSynced) {
                    item(key = "lyrics_offset_minus") {
                        FilterChip(
                            selected = false,
                            onClick = { onAdjustOffset(lyricOffsetMs - 200L) },
                            shape = CircleShape,
                            label = { Text("-0.2s") }
                        )
                    }
                    item(key = "lyrics_offset_reset") {
                        FilterChip(
                            selected = lyricOffsetMs != 0L,
                            onClick = { onAdjustOffset(0L) },
                            shape = CircleShape,
                            label = { Text(String.format(Locale.getDefault(), "Sync %+.1fs", lyricOffsetMs / 1000f)) }
                        )
                    }
                    item(key = "lyrics_offset_plus") {
                        FilterChip(
                            selected = false,
                            onClick = { onAdjustOffset(lyricOffsetMs + 200L) },
                            shape = CircleShape,
                            label = { Text("+0.2s") }
                        )
                    }
                }
                if (docHasTranslation) {
                    item(key = "lyrics_translate_chip") {
                        FilterChip(
                            selected = showTranslation,
                            onClick = { showTranslation = !showTranslation },
                            shape = CircleShape,
                            leadingIcon = { Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            label = { Text("Translate") }
                        )
                    }
                }
                item(key = "lyrics_font_chip") {
                    FilterChip(
                        selected = lyricFontSizeSp != 22,
                        onClick = {
                            val next = when {
                                lyricFontSizeSp <= 18 -> 22
                                lyricFontSizeSp <= 22 -> 26
                                lyricFontSizeSp <= 26 -> 30
                                else -> 18
                            }
                            onAdjustFontSize(next)
                        },
                        shape = CircleShape,
                        label = { Text("Size ${lyricFontSizeSp}sp") }
                    )
                }
            }
        }

        if (richLines.isNotEmpty() && !docIsInstrumental && !isFullscreen) {
            VelvetSearchField(
                query = lyricSearch,
                onQueryChange = { lyricSearch = it },
                placeholder = "Search lyrics",
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }

        // Main lyrics body / states
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                lyricsState is LyricsLoadState.Loading && richLines.isEmpty() -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp)
                            .testTag("lyrics_loading_state")
                    ) {
                        VelvetLoadingIndicator(
                            contained = true,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = lyricsState.statusLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                lyricsState is LyricsLoadState.LowConfidence && richLines.isEmpty() -> {
                    val safeCandidates = remember(lyricsState.candidates) {
                        lyricsState.candidates.distinctBy { it.id }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 8.dp)
                            .testTag("lyrics_low_confidence_state")
                    ) {
                        Text(
                            text = lyricsState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(safeCandidates, key = { it.id }) { candidate ->
                                LyricsCandidateRow(
                                    candidate = candidate,
                                    trackDurationMs = track.durationMs,
                                    onClick = { onSelectCandidate(candidate) }
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(onClick = onSearchLyrics, shape = CircleShape, modifier = Modifier.weight(1f)) {
                                Text("Search manually")
                            }
                            FilledTonalButton(onClick = onImportLrc, shape = CircleShape, modifier = Modifier.weight(1f)) {
                                Text("Import .lrc")
                            }
                        }
                    }
                }

                docIsInstrumental -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Instrumental",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "This track has no vocals according to ${readyDoc?.providerName ?: "metadata"}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                displayedLines.isEmpty() -> {
                    val isError = lyricsState is LyricsLoadState.Error && richLines.isEmpty()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp)
                            .testTag(if (isError) "lyrics_error_state" else "lyrics_empty_state")
                    ) {
                        Icon(
                            imageVector = if (isError) Icons.Filled.CloudOff else Icons.Filled.Lyrics,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(38.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = when {
                                lyricSearch.isNotBlank() -> "No lyric lines match \"$lyricSearch\"."
                                lyricsState is LyricsLoadState.Error -> lyricsState.message
                                lyricsState is LyricsLoadState.NotFound -> lyricsState.message
                                else -> stringResource(R.string.lyrics_empty)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (lyricSearch.isBlank()) {
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onSearchLyrics,
                                    shape = CircleShape,
                                    modifier = Modifier.testTag("lyrics_empty_search_button")
                                ) {
                                    Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Search Lyrics")
                                }
                                FilledTonalButton(onClick = onRetryFetch, shape = CircleShape) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Retry")
                                }
                            }
                            if (isFullscreen) {
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = onImportLrc, shape = CircleShape) {
                                    Text("Import .lrc / .txt")
                                }
                            }
                        }
                    }
                }

                else -> {
                    LyricsLinesList(
                        trackId = track.id,
                        richLines = richLines,
                        displayedLines = displayedLines,
                        progressFlow = progressFlow,
                        fallbackPositionMs = fallbackPositionMs,
                        lyricOffsetMs = lyricOffsetMs,
                        perTrackOffsetMs = readyDoc?.perTrackOffsetMs ?: 0L,
                        attributionText = readyDoc?.attributionText,
                        effectiveSynced = effectiveSynced,
                        isSearching = lyricSearch.isNotBlank(),
                        lyricFontSizeSp = lyricFontSizeSp,
                        lyricsAlignment = lyricsAlignment,
                        lyricsLineSpacingDp = lyricsLineSpacingDp,
                        highlightCurrentLyric = highlightCurrentLyric,
                        synchronizedScrolling = synchronizedScrolling,
                        wordByWordEnabled = wordByWordEnabled,
                        showTranslation = showTranslation,
                        isFullscreen = isFullscreen,
                        onSeekToLine = onSeekToLine,
                        onShareLyricLine = onShareLyricLine
                    )
                }
            }
        }

        // Fullscreen mini playback bar isolated so only this footer tracks tick updates
        if (isFullscreen) {
            FullscreenLyricsControls(
                progressFlow = progressFlow,
                fallbackPositionMs = fallbackPositionMs,
                fallbackDurationMs = durationMs,
                isPlaying = isPlaying,
                onSeekToPosition = onSeekToPosition,
                onTogglePlayPause = onTogglePlayPause
            )
        }
    }
}

@Composable
private fun LyricsLinesList(
    trackId: String,
    richLines: List<RichLyricLine>,
    displayedLines: List<RichLyricLine>,
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long,
    lyricOffsetMs: Long,
    perTrackOffsetMs: Long,
    attributionText: String?,
    effectiveSynced: Boolean,
    isSearching: Boolean,
    lyricFontSizeSp: Int,
    lyricsAlignment: LyricsTextAlignment,
    lyricsLineSpacingDp: Int,
    highlightCurrentLyric: Boolean,
    synchronizedScrolling: Boolean,
    wordByWordEnabled: Boolean,
    showTranslation: Boolean,
    isFullscreen: Boolean,
    onSeekToLine: (LyricLineEntity) -> Unit,
    onShareLyricLine: (LyricLineEntity) -> Unit
) {
    val liveProgress = progressFlow?.collectAsStateWithLifecycle()?.value
    val livePosMs = liveProgress?.positionMs ?: fallbackPositionMs
    val syncFrame = remember(richLines, livePosMs, lyricOffsetMs, perTrackOffsetMs, effectiveSynced) {
        LyricsSyncEngine.computeFrame(
            lines = richLines,
            playbackPositionMs = livePosMs,
            globalOffsetMs = lyricOffsetMs,
            perTrackOffsetMs = perTrackOffsetMs,
            isSynced = effectiveSynced
        )
    }
    val activeIndex = syncFrame.activeLineIndex
    val listState = rememberLazyListState()
    val motion = LocalVelvetMotion.current

    LaunchedEffect(activeIndex, isSearching, synchronizedScrolling, effectiveSynced, richLines.size) {
        if (synchronizedScrolling && effectiveSynced && activeIndex >= 0 && richLines.isNotEmpty() && !isSearching) {
            val targetIdx = activeIndex.coerceIn(0, (richLines.size - 1).coerceAtLeast(0))
            val viewportHeight = listState.layoutInfo.viewportSize.height
            val centerOffsetPx = if (viewportHeight > 0) -(viewportHeight / 3) else 0
            if (motion.isReduced || motion.isLowEndDevice) {
                listState.scrollToItem(targetIdx, scrollOffset = centerOffsetPx)
            } else {
                listState.animateScrollToItem(targetIdx, scrollOffset = centerOffsetPx)
            }
        }
    }

    val align = if (lyricsAlignment == LyricsTextAlignment.CENTER) TextAlign.Center else TextAlign.Start
    val primaryColor = MaterialTheme.colorScheme.primary
    val inactiveWordColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(vertical = if (isFullscreen) 28.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(lyricsLineSpacingDp.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(
            items = displayedLines,
            key = { idx, line -> "${line.timestampMs}_${idx}_${line.text.hashCode()}" },
            contentType = { _, _ -> "lyric_line" }
        ) { index, line ->
            val isActive = highlightCurrentLyric && effectiveSynced && !isSearching && index == activeIndex
            val isPast = effectiveSynced && !isSearching && activeIndex >= 0 && index < activeIndex
            val animateLyrics = !motion.isReduced && !motion.isLowEndDevice && !motion.disableAnimations && effectiveSynced
            val scaleState = if (!animateLyrics) {
                rememberUpdatedState(1.0f)
            } else {
                animateFloatAsState(
                    targetValue = if (isActive) 1.025f else 0.98f,
                    animationSpec = motion.spatialSpring(),
                    label = "lyricScale"
                )
            }
            val lineAlphaState = if (!animateLyrics) {
                rememberUpdatedState(1.0f)
            } else {
                animateFloatAsState(
                    targetValue = when {
                        !effectiveSynced || isSearching -> 1.0f
                        isActive -> 1.0f
                        isPast -> 0.58f
                        else -> 0.78f
                    },
                    animationSpec = motion.fastTween(260),
                    label = "lyricAlpha"
                )
            }
            val targetTextColor = when {
                !effectiveSynced -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f)
                isActive -> MaterialTheme.colorScheme.onBackground
                isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
            }
            val textColor = if (!animateLyrics) {
                targetTextColor
            } else {
                animateColorAsState(
                    targetValue = targetTextColor,
                    animationSpec = motion.fastTween(240),
                    label = "lyricColor"
                ).value
            }
            val targetBgColor = if (isActive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                Color.Transparent
            }
            val bgColor = if (!animateLyrics) {
                targetBgColor
            } else {
                animateColorAsState(
                    targetValue = targetBgColor,
                    animationSpec = motion.fastTween(260),
                    label = "lyricBgColor"
                ).value
            }
            val translationAlpha = if (!animateLyrics) {
                if (isActive) 0.92f else 0.65f
            } else {
                animateFloatAsState(
                    targetValue = if (isActive) 0.92f else 0.62f,
                    animationSpec = motion.fastTween(220),
                    label = "lyricTranslationAlpha"
                ).value
            }

            val entityBridge = remember(trackId, line) {
                LyricLineEntity(
                    trackId = trackId,
                    timestampMs = line.timestampMs,
                    text = line.text,
                    sectionTag = line.sectionTag
                )
            }

            val styledText = if (
                isActive &&
                wordByWordEnabled &&
                line.words.isNotEmpty() &&
                !motion.isLowEndDevice
            ) {
                remember(line.words, syncFrame.activeWordIndex, primaryColor, inactiveWordColor) {
                    buildAnnotatedString {
                        line.words.forEachIndexed { wIdx, word ->
                            val style = if (wIdx <= syncFrame.activeWordIndex) {
                                SpanStyle(
                                    color = primaryColor,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            } else {
                                SpanStyle(
                                    color = inactiveWordColor,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            pushStyle(style)
                            append(word.text)
                            pop()
                        }
                    }
                }
            } else {
                null
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val s = scaleState.value
                        scaleX = s
                        scaleY = s
                        alpha = lineAlphaState.value
                    }
                    .clip(VelvetShapes.card)
                    .background(bgColor)
                    .clickable(enabled = effectiveSynced) { onSeekToLine(entityBridge) }
                    .padding(horizontal = 16.dp, vertical = if (isFullscreen) 12.dp else 10.dp)
                    .testTag("lyric_line_$index")
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (styledText != null) {
                        Text(
                            text = styledText,
                            textAlign = align,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = lyricFontSizeSp.sp,
                                lineHeight = (lyricFontSizeSp + 8).sp
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = line.text,
                            textAlign = align,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = lyricFontSizeSp.sp,
                                lineHeight = (lyricFontSizeSp + 8).sp
                            ),
                            fontWeight = if (isActive || !effectiveSynced) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (showTranslation && !line.translationText.isNullOrBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = line.translationText,
                            textAlign = align,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = (lyricFontSizeSp - 5).coerceAtLeast(13).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = translationAlpha),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                if (!isFullscreen) {
                    IconButton(
                        onClick = { onShareLyricLine(entityBridge) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            Icons.Filled.FormatQuote,
                            contentDescription = "Share lyric quote",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (!attributionText.isNullOrBlank()) {
            item(key = "lyrics_attribution") {
                Text(
                    text = attributionText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun FullscreenLyricsControls(
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long,
    fallbackDurationMs: Long,
    isPlaying: Boolean,
    onSeekToPosition: (Long) -> Unit,
    onTogglePlayPause: () -> Unit
) {
    val liveProgress = progressFlow?.collectAsStateWithLifecycle()?.value
    val livePosMs = liveProgress?.positionMs ?: fallbackPositionMs
    val effectiveDurationMs = (liveProgress?.durationMs ?: fallbackDurationMs).coerceAtLeast(1L)

    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(top = 8.dp, bottom = 4.dp)
            .testTag("lyrics_fullscreen_controls")
    ) {
        Text(
            text = formatDuration(livePosMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Slider(
            value = livePosMs.toFloat().coerceIn(0f, effectiveDurationMs.toFloat()),
            onValueChange = { onSeekToPosition(it.toLong()) },
            valueRange = 0f..effectiveDurationMs.toFloat(),
            colors = velvetSliderColors(),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatDuration(effectiveDurationMs),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FilledIconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play"
            )
        }
    }
}
