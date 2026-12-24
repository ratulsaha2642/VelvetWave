package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LyricLineEntity
import com.example.data.local.TrackEntity
import com.example.data.model.AudioOutputDeviceInfo
import com.example.data.model.NowPlayingSubView
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.SignalPathInfo
import com.example.domain.AudioCodecCatalog
import com.example.settings.LyricsTextAlignment
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.FormatBadgePill
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalAlbumPalette
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.LocalVelvetSemanticColors
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.LyricDarkMutedText
import com.example.ui.theme.StudioDarkBackground
import com.example.ui.theme.TextDarkPrimary
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.VelvetWaveArtworkOverlayTheme
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
    playbackState: PlayerPlaybackState,
    lyrics: List<LyricLineEntity>,
    signalPath: SignalPathInfo?,
    outputDevices: List<AudioOutputDeviceInfo> = emptyList(),
    ecoMode: Boolean,
    visualizerEnabled: Boolean = true,
    eqEnabled: Boolean = true,
    activeEqPresetLabel: String = "EQ",
    lyricFontSizeSp: Int = 22,
    lyricOffsetMs: Long = 0L,
    lyricsAlignment: LyricsTextAlignment = LyricsTextAlignment.START,
    lyricsLineSpacingDp: Int = 10,
    highlightCurrentLyric: Boolean = true,
    synchronizedScrolling: Boolean = true,
    fullscreenArtworkEnabled: Boolean = true,
    artworkDerivedBackground: Boolean = true,
    showPlaybackBar: Boolean = true,
    swipeTrackNavigation: Boolean = true,
    doubleTapPlayPause: Boolean = true,
    confirmClearQueue: Boolean = true,
    autoShowLyrics: Boolean = false,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long, Boolean) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onSetRating: (TrackEntity, Int) -> Unit = { _, _ -> },
    onPlayQueueItem: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
    onRemoveQueueItem: (Int) -> Unit = {},
    onInsertQueueItem: (Int, TrackEntity) -> Unit = { _, _ -> },
    onClearQueue: () -> Unit = {},
    onSaveQueueAsPlaylist: (String, List<TrackEntity>) -> Unit = { _, _ -> },
    onSetVolume: (Float) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onSetSpeedAndPitch: (Float, Float) -> Unit = { _, _ -> },
    onToggleAbLoop: () -> Unit = {},
    onClearAbLoop: () -> Unit = {},
    onSetSleepTimerMinutes: (Int) -> Unit = {},
    onSetSleepEndOfTrack: (Boolean) -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onOpenEqualizer: () -> Unit,
    onCycleReplayGain: () -> Unit = {},
    onOpenTagEditor: (TrackEntity) -> Unit = {},
    onOpenLyricCardStudio: (TrackEntity, String?) -> Unit,
    onImportLrcUri: (String, Uri) -> Unit,
    onSaveEditedLyrics: (String, String, Long) -> Unit = { _, _, _ -> },
    onExportLrcUri: (List<LyricLineEntity>, Uri) -> Unit = { _, _ -> },
    onSetLyricFontSizeSp: (Int) -> Unit = {},
    onSetLyricOffsetMs: (Long) -> Unit = {},
    onHapticTick: () -> Unit,
    modifier: Modifier = Modifier,
    progressFlow: StateFlow<PlaybackProgress>? = null
) {
    val track = playbackState.currentTrack ?: return
    val albumPalette = LocalAlbumPalette.current
    var subView by remember(autoShowLyrics) {
        mutableStateOf(if (autoShowLyrics) NowPlayingSubView.LYRICS else NowPlayingSubView.STAGE)
    }
    var showSignalPathDialog by remember { mutableStateOf(false) }
    var showAudioControlsDialog by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var showTrackMenuSheet by remember { mutableStateOf(false) }
    var showEditLyricsDialog by remember { mutableStateOf(false) }
    var showFullscreenArtwork by remember { mutableStateOf(false) }
    var showFullscreenLyrics by remember { mutableStateOf(false) }

    BackHandler {
        when {
            showFullscreenArtwork -> showFullscreenArtwork = false
            showFullscreenLyrics -> showFullscreenLyrics = false
            else -> onDismiss()
        }
    }

    val lrcPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> if (uri != null) onImportLrcUri(track.id, uri) }
    )

    val lrcExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
        onResult = { uri -> if (uri != null) onExportLrcUri(lyrics, uri) }
    )

    VelvetWaveArtworkOverlayTheme(
        enabled = artworkDerivedBackground,
        albumPalette = albumPalette
    ) {
        val motion = LocalVelvetMotion.current
        val spacing = LocalVelvetSpacing.current
        val isDarkBackdrop = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val hasExtractedBackdrop = artworkDerivedBackground && albumPalette.deepBackdrop != Color.Unspecified
        val backdropTarget = when {
            !hasExtractedBackdrop -> MaterialTheme.colorScheme.surface
            isDarkBackdrop -> albumPalette.deepBackdrop
            else -> lerp(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.primaryContainer, 0.55f)
        }
        val animDuration = motion.colorTransitionDurationMs()
        val topBackdrop = if (animDuration == 0) {
            backdropTarget
        } else {
            animateColorAsState(
                targetValue = backdropTarget,
                animationSpec = motion.fastTween(animDuration),
                label = "stageBackdrop"
            ).value
        }
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                topBackdrop,
                                MaterialTheme.colorScheme.background,
                                MaterialTheme.colorScheme.background
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWide = maxWidth >= 720.dp

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = spacing.xl)
                    ) {
                    if (!showFullscreenLyrics) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("now_playing_collapse_button")
                            ) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Collapse")
                            }

                            if (!isWide) {
                                SingleChoiceSegmentedButtonRow {
                                    NowPlayingSubView.entries.forEachIndexed { idx, tab ->
                                        SegmentedButton(
                                            selected = subView == tab,
                                            onClick = { subView = tab },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = idx,
                                                count = NowPlayingSubView.entries.size
                                            ),
                                            colors = SegmentedButtonDefaults.colors(
                                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                                inactiveContainerColor = Color.Transparent,
                                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            label = { Text(tab.label, maxLines = 1) },
                                            modifier = Modifier.testTag("np_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = onOpenEqualizer,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("now_playing_eq_button")
                            ) {
                                Icon(Icons.Filled.Tune, contentDescription = "Equalizer")
                            }
                        }
                    }

                    if (isWide && !showFullscreenLyrics) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(28.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(bottom = 16.dp)
                                .testTag("np_stage_split_pane")
                        ) {
                            StagePlaybackPane(
                                track = track,
                                playbackState = playbackState,
                                progressFlow = progressFlow,
                                signalPath = signalPath,
                                ecoMode = ecoMode,
                                visualizerEnabled = visualizerEnabled,
                                eqEnabled = eqEnabled,
                                activeEqPresetLabel = activeEqPresetLabel,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                onSeekTo = onSeekTo,
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeat = onCycleRepeat,
                                onToggleFavorite = { onToggleFavorite(track) },
                                onOpenEqualizer = onOpenEqualizer,
                                onCycleReplayGain = onCycleReplayGain,
                                onShowSignalPath = { showSignalPathDialog = true },
                                onShowAudioControls = { showAudioControlsDialog = true },
                                onShowSleepTimer = { showSleepDialog = true },
                                onOpenTrackMenu = { showTrackMenuSheet = true },
                                onOpenFullscreenArtwork = { if (fullscreenArtworkEnabled) showFullscreenArtwork = true },
                                onOpenLyricCardStudio = {
                                    val pos = progressFlow?.value?.positionMs ?: playbackState.positionMs
                                    val idx = lyrics.indexOfLast { it.timestampMs <= pos + lyricOffsetMs + 250L }
                                    val quote = lyrics.getOrNull(idx)?.text
                                    onOpenLyricCardStudio(track, quote)
                                },
                                showPlaybackBar = showPlaybackBar,
                                swipeTrackNavigation = swipeTrackNavigation,
                                doubleTapPlayPause = doubleTapPlayPause,
                                onHapticTick = onHapticTick,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )

                            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    listOf(NowPlayingSubView.LYRICS, NowPlayingSubView.QUEUE).forEachIndexed { idx, tab ->
                                        SegmentedButton(
                                            selected = subView == tab || (subView == NowPlayingSubView.STAGE && idx == 0),
                                            onClick = { subView = tab },
                                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
                                            colors = SegmentedButtonDefaults.colors(
                                                activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                activeBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                                inactiveContainerColor = Color.Transparent,
                                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                inactiveBorderColor = MaterialTheme.colorScheme.outlineVariant
                                            ),
                                            label = { Text(tab.label) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                if (subView == NowPlayingSubView.QUEUE) {
                                    QueuePane(
                                        playbackState = playbackState,
                                        confirmClearQueue = confirmClearQueue,
                                        onPlayQueueItem = onPlayQueueItem,
                                        onToggleFavorite = onToggleFavorite,
                                        onMoveQueueItem = onMoveQueueItem,
                                        onRemoveQueueItem = onRemoveQueueItem,
                                        onInsertQueueItem = onInsertQueueItem,
                                        onClearQueue = onClearQueue,
                                        onSaveQueueAsPlaylist = onSaveQueueAsPlaylist
                                    )
                                } else {
                                    SyncedLyricsPane(
                                        track = track,
                                        lyrics = lyrics,
                                        progressFlow = progressFlow,
                                        fallbackPositionMs = playbackState.positionMs,
                                        lyricFontSizeSp = lyricFontSizeSp,
                                        lyricOffsetMs = lyricOffsetMs,
                                        lyricsAlignment = lyricsAlignment,
                                        lyricsLineSpacingDp = lyricsLineSpacingDp,
                                        highlightCurrentLyric = highlightCurrentLyric,
                                        synchronizedScrolling = synchronizedScrolling,
                                        isFullscreen = false,
                                        onToggleFullscreen = { showFullscreenLyrics = true },
                                        onSeekToLine = { line -> onSeekTo(line.timestampMs, true) },
                                        onImportLrc = {
                                            lrcPicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*"))
                                        },
                                        onExportLrc = {
                                            val slug = track.title.lowercase().replace(" ", "_")
                                            lrcExporter.launch("$slug.lrc")
                                        },
                                        onEditLyrics = { showEditLyricsDialog = true },
                                        onAdjustOffset = onSetLyricOffsetMs,
                                        onAdjustFontSize = onSetLyricFontSizeSp,
                                        onShareLyricLine = { line -> onOpenLyricCardStudio(track, line.text) }
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            when {
                                showFullscreenLyrics || subView == NowPlayingSubView.LYRICS -> SyncedLyricsPane(
                                    track = track,
                                    lyrics = lyrics,
                                    progressFlow = progressFlow,
                                    fallbackPositionMs = playbackState.positionMs,
                                    lyricFontSizeSp = lyricFontSizeSp,
                                    lyricOffsetMs = lyricOffsetMs,
                                    lyricsAlignment = lyricsAlignment,
                                    lyricsLineSpacingDp = lyricsLineSpacingDp,
                                    highlightCurrentLyric = highlightCurrentLyric,
                                    synchronizedScrolling = synchronizedScrolling,
                                    isFullscreen = showFullscreenLyrics,
                                    onToggleFullscreen = { showFullscreenLyrics = !showFullscreenLyrics },
                                    onSeekToLine = { line -> onSeekTo(line.timestampMs, true) },
                                    onImportLrc = {
                                        lrcPicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*"))
                                    },
                                    onExportLrc = {
                                        val slug = track.title.lowercase().replace(" ", "_")
                                        lrcExporter.launch("$slug.lrc")
                                    },
                                    onEditLyrics = { showEditLyricsDialog = true },
                                    onAdjustOffset = onSetLyricOffsetMs,
                                    onAdjustFontSize = onSetLyricFontSizeSp,
                                    onShareLyricLine = { line -> onOpenLyricCardStudio(track, line.text) }
                                )

                                subView == NowPlayingSubView.STAGE -> StagePlaybackPane(
                                    track = track,
                                    playbackState = playbackState,
                                    progressFlow = progressFlow,
                                    signalPath = signalPath,
                                    ecoMode = ecoMode,
                                    visualizerEnabled = visualizerEnabled,
                                    eqEnabled = eqEnabled,
                                    activeEqPresetLabel = activeEqPresetLabel,
                                    onTogglePlayPause = onTogglePlayPause,
                                    onSkipNext = onSkipNext,
                                    onSkipPrevious = onSkipPrevious,
                                    onSeekTo = onSeekTo,
                                    onToggleShuffle = onToggleShuffle,
                                    onCycleRepeat = onCycleRepeat,
                                    onToggleFavorite = { onToggleFavorite(track) },
                                    onOpenEqualizer = onOpenEqualizer,
                                    onCycleReplayGain = onCycleReplayGain,
                                    onShowSignalPath = { showSignalPathDialog = true },
                                    onShowAudioControls = { showAudioControlsDialog = true },
                                    onShowSleepTimer = { showSleepDialog = true },
                                    onOpenTrackMenu = { showTrackMenuSheet = true },
                                    onOpenFullscreenArtwork = { if (fullscreenArtworkEnabled) showFullscreenArtwork = true },
                                    onOpenLyricCardStudio = {
                                        val pos = progressFlow?.value?.positionMs ?: playbackState.positionMs
                                        val idx = lyrics.indexOfLast { it.timestampMs <= pos + lyricOffsetMs + 250L }
                                        val quote = lyrics.getOrNull(idx)?.text
                                        onOpenLyricCardStudio(track, quote)
                                    },
                                    showPlaybackBar = showPlaybackBar,
                                    swipeTrackNavigation = swipeTrackNavigation,
                                    doubleTapPlayPause = doubleTapPlayPause,
                                    onHapticTick = onHapticTick,
                                    modifier = Modifier.fillMaxSize()
                                )

                                subView == NowPlayingSubView.QUEUE -> QueuePane(
                                    playbackState = playbackState,
                                    confirmClearQueue = confirmClearQueue,
                                    onPlayQueueItem = onPlayQueueItem,
                                    onToggleFavorite = onToggleFavorite,
                                    onMoveQueueItem = onMoveQueueItem,
                                    onRemoveQueueItem = onRemoveQueueItem,
                                    onInsertQueueItem = onInsertQueueItem,
                                    onClearQueue = onClearQueue,
                                    onSaveQueueAsPlaylist = onSaveQueueAsPlaylist
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }

    if (showFullscreenArtwork) {
        Surface(
            color = StudioDarkBackground,
            modifier = Modifier
                .fillMaxSize()
                .clickable { showFullscreenArtwork = false }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(24.dp)
            ) {
                AlbumArtwork(
                    artworkKey = track.artworkKey,
                    contentDescription = track.title,
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    shape = VelvetShapes.heroArtwork,
                    targetSizePx = 720,
                    animateTransition = false
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextDarkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} • ${track.album}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LyricDarkMutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showSignalPathDialog && signalPath != null) {
        val activeCodec = signalPath.codec
        val activeSampleRate = signalPath.sampleRateHz
        val activeBitDepth = signalPath.bitDepth
        val activeBitrate = signalPath.bitrateKbps
        val semantic = LocalVelvetSemanticColors.current
        AlertDialog(
            onDismissRequest = { showSignalPathDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Audio Details")
                    if (signalPath.isLiveFormatDetected) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = semantic.successContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(semantic.success)
                                )
                                Text(
                                    text = "Live",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = semantic.success
                                )
                            }
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FormatBadgePill(
                        codec = activeCodec,
                        sampleRateHz = activeSampleRate,
                        bitDepth = activeBitDepth,
                        bitrateKbps = activeBitrate,
                        isLive = signalPath.isLiveFormatDetected
                    )
                    Text(
                        text = signalPath.qualityTier.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HorizontalDivider()
                    Text("Source", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    SignalRow("Origin", signalPath.sourceLabel)
                    if (signalPath.fileSizeBytes > 0L) {
                        SignalRow("File Size", String.format(Locale.getDefault(), "%.2f MB", signalPath.fileSizeBytes / 1_048_576.0))
                    }
                    Text("Decoder", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    SignalRow("Codec", activeCodec)
                    if (signalPath.decoderMimeType.isNotBlank()) {
                        SignalRow("MIME", signalPath.decoderMimeType)
                    }
                    if (activeSampleRate > 0) {
                        SignalRow("Sample Rate", AudioCodecCatalog.formatSampleRateKhz(activeSampleRate) + " ($activeSampleRate Hz)")
                    }
                    if (activeBitDepth > 0 || activeBitrate > 0) {
                        val res = buildList {
                            if (activeBitDepth > 0) add("${activeBitDepth}-bit")
                            if (activeBitrate > 0) add("$activeBitrate kbps")
                        }.joinToString(" • ")
                        SignalRow("Resolution", res)
                    }
                    SignalRow("Channels", signalPath.channelLabel)
                    Text("Output", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    SignalRow("Equalizer", if (signalPath.dspActive) "Active" else "Off")
                    SignalRow("ReplayGain", signalPath.replayGainStatusLabel)
                    SignalRow("Eco Mode", if (signalPath.offloadActive) "On" else "Off")
                    SignalRow("Route", signalPath.outputDeviceLabel)
                    if (signalPath.deviceProfileLabel.isNotBlank()) {
                        SignalRow("Profile", signalPath.deviceProfileLabel)
                    }
                    if (signalPath.audioSessionId > 0) SignalRow("Session ID", "#${signalPath.audioSessionId}")
                    if (outputDevices.isNotEmpty()) {
                        Spacer(Modifier.height(2.dp))
                        Text("Connected Outputs", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        outputDevices.take(3).forEach { dev ->
                            Text("• ${dev.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSignalPathDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAudioControlsDialog) {
        AlertDialog(
            onDismissRequest = { showAudioControlsDialog = false },
            title = { Text("Speed, Pitch & Volume") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Volume: ${if (playbackState.isMuted) "Muted" else "${(playbackState.volume * 100).roundToInt()}%"}")
                        IconButton(onClick = onToggleMute) {
                            Icon(
                                if (playbackState.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Mute toggle"
                            )
                        }
                    }
                    Slider(
                        value = (if (playbackState.isMuted) 0f else playbackState.volume).coerceIn(0f, 1f),
                        onValueChange = onSetVolume,
                        valueRange = 0f..1f
                    )
                    Text("Speed: ${String.format(Locale.getDefault(), "%.2fx", playbackState.playbackSpeed)}")
                    Slider(
                        value = playbackState.playbackSpeed.coerceIn(0.5f, 2.0f),
                        onValueChange = { onSetSpeedAndPitch(it, playbackState.playbackPitch) },
                        valueRange = 0.5f..2.0f
                    )
                    Text("Pitch: ${String.format(Locale.getDefault(), "%.2fx", playbackState.playbackPitch)}")
                    Slider(
                        value = playbackState.playbackPitch.coerceIn(0.5f, 2.0f),
                        onValueChange = { onSetSpeedAndPitch(playbackState.playbackSpeed, it) },
                        valueRange = 0.5f..2.0f
                    )
                    TextButton(onClick = { onSetSpeedAndPitch(1.0f, 1.0f) }) {
                        Text("Reset Speed & Pitch (1.0x)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioControlsDialog = false }) { Text("Done") }
            }
        )
    }

    if (showSleepDialog) {
        val liveSleep = progressFlow?.collectAsStateWithLifecycle()?.value
        val remMs = liveSleep?.sleepTimerRemainingMs ?: playbackState.sleepTimerRemainingMs
        val endOfTrack = liveSleep?.sleepAtEndOfTrack ?: playbackState.sleepAtEndOfTrack
        AlertDialog(
            onDismissRequest = { showSleepDialog = false },
            title = { Text("Sleep Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (remMs > 0L) {
                        Text("Time remaining: ${formatDuration(remMs)}", color = MaterialTheme.colorScheme.primary)
                    } else if (endOfTrack) {
                        Text("Stopping at end of current track", color = MaterialTheme.colorScheme.primary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(10, 15, 30, 60).forEach { min ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onSetSleepTimerMinutes(min)
                                    showSleepDialog = false
                                },
                                shape = VelvetShapes.chip,
                                label = { Text("${min}m") }
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            onSetSleepEndOfTrack(true)
                            showSleepDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Stop at End of Track") }
                    if (remMs > 0L || endOfTrack) {
                        TextButton(
                            onClick = {
                                onCancelSleepTimer()
                                showSleepDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Cancel Sleep Timer") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSleepDialog = false }) { Text("Close") }
            }
        )
    }

    if (showTrackMenuSheet) {
        val abLabel = when {
            playbackState.abLoopStartMs != null && playbackState.abLoopEndMs != null ->
                "A-B Loop (${formatDuration(playbackState.abLoopStartMs)} – ${formatDuration(playbackState.abLoopEndMs)})"
            playbackState.abLoopStartMs != null ->
                "Tap to set Loop End (A at ${formatDuration(playbackState.abLoopStartMs)})"
            else -> "A-B Loop"
        }
        ModalBottomSheet(
            onDismissRequest = { showTrackMenuSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
                    .testTag("np_track_menu_sheet")
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} • ${track.album}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
                    ) {
                        Text(
                            text = "Rate Track",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = {
                                        onHapticTick()
                                        onSetRating(track, if (track.rating == star) 0 else star)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("np_rate_star_$star")
                                ) {
                                    Icon(
                                        imageVector = if (star <= track.rating) Icons.Filled.Star else Icons.Filled.StarBorder,
                                        contentDescription = "Rate $star stars",
                                        tint = if (star <= track.rating) LocalVelvetSemanticColors.current.lossless
                                        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                ListItem(
                    headlineContent = { Text(abLabel) },
                    supportingContent = { Text("Repeat a section between A and B") },
                    leadingContent = {
                        Icon(
                            Icons.Filled.Repeat,
                            contentDescription = null,
                            tint = if (playbackState.abLoopStartMs != null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onHapticTick()
                            onToggleAbLoop()
                        }
                        .testTag("np_menu_ab_loop")
                )
                ListItem(
                    headlineContent = { Text("Edit Tags & Cover Art") },
                    supportingContent = { Text("Edit song info and cover art") },
                    leadingContent = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showTrackMenuSheet = false
                            onOpenTagEditor(track)
                        }
                        .testTag("np_menu_edit_tags")
                )
                ListItem(
                    headlineContent = { Text("Audio Details") },
                    supportingContent = {
                        Text(signalPath?.replayGainStatusLabel ?: "${playbackState.outputDeviceLabel} • ${track.codec}")
                    },
                    leadingContent = { Icon(Icons.Filled.GraphicEq, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showTrackMenuSheet = false
                            showSignalPathDialog = true
                        }
                        .testTag("np_menu_signal_path")
                )
                ListItem(
                    headlineContent = { Text("Share Lyric Card") },
                    supportingContent = { Text("Save a quote card image") },
                    leadingContent = { Icon(Icons.Filled.Share, contentDescription = null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showTrackMenuSheet = false
                            val pos = progressFlow?.value?.positionMs ?: playbackState.positionMs
                            val idx = lyrics.indexOfLast { it.timestampMs <= pos + lyricOffsetMs + 250L }
                            val quote = lyrics.getOrNull(idx)?.text
                            onOpenLyricCardStudio(track, quote)
                        }
                        .testTag("np_menu_share_card")
                )
            }
        }
    }

    if (showEditLyricsDialog) {
        EditLyricsDialog(
            trackTitle = track.title,
            existingLines = lyrics,
            onDismiss = { showEditLyricsDialog = false },
            onSaveRawText = { raw -> onSaveEditedLyrics(track.id, raw, track.durationMs) }
        )
    }
}

