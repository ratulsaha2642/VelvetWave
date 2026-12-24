package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.LyricLineEntity
import com.example.data.local.TrackEntity
import com.example.data.model.AudioOutputDeviceInfo
import com.example.data.model.NowPlayingSubView
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.SignalPathInfo
import com.example.domain.AudioCodecCatalog
import com.example.settings.LyricsTextAlignment
import com.example.settings.ReplayGainMode
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.AudioSpectrumBar
import com.example.ui.components.FormatBadgePill
import com.example.ui.components.PlaybackControls
import com.example.ui.components.QueueItem
import com.example.ui.components.VelvetSearchField
import com.example.ui.components.VelvetStateCard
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
import kotlinx.coroutines.launch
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

@Composable
private fun SignalRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StagePlaybackPane(
    track: TrackEntity,
    playbackState: PlayerPlaybackState,
    progressFlow: StateFlow<PlaybackProgress>?,
    signalPath: SignalPathInfo?,
    ecoMode: Boolean,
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
    modifier: Modifier = Modifier
) {
    val motion = LocalVelvetMotion.current
    var artDragX by remember(track.id) { mutableFloatStateOf(0f) }
    val animatedArtOffset = if (ecoMode || motion.isReduced || motion.isLowEndDevice || motion.disableAnimations) {
        artDragX
    } else {
        animateFloatAsState(
            targetValue = artDragX,
            animationSpec = motion.expressiveSpring(),
            label = "artSwipe"
        ).value
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
        modifier = modifier
            .widthIn(max = 440.dp)
            .padding(vertical = 6.dp)
    ) {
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

        Surface(
            shape = VelvetShapes.heroArtwork,
            tonalElevation = if (ecoMode || motion.isLowEndDevice) 0.dp else 3.dp,
            shadowElevation = if (ecoMode || motion.isLowEndDevice || motion.disableAnimations) 0.dp else 8.dp,
            border = BorderStroke(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            ),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth(0.80f)
                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                .graphicsLayer { translationX = animatedArtOffset }
                .clip(VelvetShapes.heroArtwork)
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
                shape = VelvetShapes.heroArtwork,
                targetSizePx = 560,
                animateTransition = !motion.isReduced && !motion.isLowEndDevice
            )
        }

        if (visualizerEnabled && !ecoMode && !motion.isLowEndDevice) {
            Spacer(Modifier.height(8.dp))
            StageSpectrumLeaf(
                isPlaying = playbackState.isPlaying,
                bpm = track.bpm,
                progressFlow = progressFlow,
                fallbackPositionMs = playbackState.positionMs,
                accentColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth(0.75f)
                    .height(20.dp)
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (motion.isReduced || motion.isLowEndDevice) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    AnimatedContent(
                        targetState = track.title,
                        transitionSpec = {
                            fadeIn(motion.fastTween(180)) togetherWith fadeOut(motion.fastTween(140))
                        },
                        label = "stageTrackTitle"
                    ) { titleText ->
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${track.artist} • ${track.album}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onShowSignalPath)
                        .padding(vertical = 2.dp)
                        .testTag("signal_path_badge")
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
                    Text(
                        text = playbackState.outputDeviceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onOpenLyricCardStudio,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("np_share_card_button")
            ) {
                Icon(Icons.Filled.Share, contentDescription = "Share Lyric Card")
            }

            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("np_favorite_button")
            ) {
                Icon(
                    imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onOpenTrackMenu,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("np_track_menu_button")
            ) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Track menu and rating")
            }
        }

        Spacer(Modifier.height(6.dp))

        // Clean 4-pill control strip: EQ, ReplayGain, Speed, and Sleep
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
                .testTag("np_quick_actions_row")
        ) {
            val eqSelected = eqEnabled && !ecoMode
            val eqLabel = when {
                ecoMode -> "Eco"
                !eqEnabled -> "EQ Off"
                else -> activeEqPresetLabel
            }
            StageQuickControlPill(
                icon = Icons.Filled.Tune,
                label = eqLabel,
                selected = eqSelected,
                onClick = onOpenEqualizer,
                modifier = Modifier
                    .weight(1f)
                    .testTag("np_pill_eq")
            )

            val rgSelected = !ecoMode && playbackState.replayGainMode != ReplayGainMode.OFF
            val rgLabel = when {
                ecoMode -> "Eco"
                playbackState.replayGainMode == ReplayGainMode.TRACK -> "Track"
                playbackState.replayGainMode == ReplayGainMode.ALBUM -> "Album"
                else -> "Gain Off"
            }
            StageQuickControlPill(
                icon = Icons.Filled.GraphicEq,
                label = rgLabel,
                selected = rgSelected,
                onClick = onCycleReplayGain,
                modifier = Modifier
                    .weight(1f)
                    .testTag("np_pill_replaygain")
            )

            val speedSelected = playbackState.playbackSpeed != 1f || playbackState.isMuted || playbackState.volume < 0.99f
            val speedLabel = if (playbackState.isMuted) {
                "Muted"
            } else {
                String.format(Locale.getDefault(), "%.2gx", playbackState.playbackSpeed)
            }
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
            SeekBarLeaf(
                progressFlow = progressFlow,
                fallbackPositionMs = playbackState.positionMs,
                fallbackDurationMs = playbackState.durationMs,
                onSeekTo = onSeekTo,
                onHapticTick = onHapticTick
            )
        }

        Spacer(Modifier.height(8.dp))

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

@Composable
private fun StageQuickControlPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val container = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = container,
        contentColor = content,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(4.dp))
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

@Composable
private fun SeekBarLeaf(
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long,
    fallbackDurationMs: Long,
    onSeekTo: (Long, Boolean) -> Unit,
    onHapticTick: () -> Unit
) {
    val live = progressFlow?.collectAsStateWithLifecycle()?.value
    var draggingPosition by remember { mutableFloatStateOf(-1f) }
    var lastHapticBucket by remember { mutableIntStateOf(-1) }
    val duration = (live?.durationMs?.takeIf { it > 0L } ?: fallbackDurationMs).coerceAtLeast(1L)
    val currentPosMs = live?.positionMs ?: fallbackPositionMs
    val displayPosMs = if (draggingPosition >= 0f) draggingPosition.toLong() else currentPosMs

    Column(modifier = Modifier.fillMaxWidth()) {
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
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("np_seek_slider")
        )

        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(formatDuration(displayPosMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatDuration(duration), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SyncedLyricsPane(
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
                            textAlign = if (lyricsAlignment == LyricsTextAlignment.CENTER) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start,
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
private fun QueuePane(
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
    var avgItemHeightPx by remember { mutableFloatStateOf(168f) }
    val currentStableQueue by rememberUpdatedState(stableQueue)

    var recentlyRemoved by remember { mutableStateOf<RemovedQueueTrack?>(null) }
    var savedBannerText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(recentlyRemoved) {
        if (recentlyRemoved != null) {
            kotlinx.coroutines.delay(4_000L)
            recentlyRemoved = null
        }
    }

    LaunchedEffect(savedBannerText) {
        if (savedBannerText != null) {
            kotlinx.coroutines.delay(3_000L)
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
            Text(
                text = "${playbackState.queue.size} in queue",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
                shape = MaterialTheme.shapes.medium,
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
                shape = MaterialTheme.shapes.medium,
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
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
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
                    val isDraggingThis = draggedStableKey == entry.stableKey

                    val currentIndex by rememberUpdatedState(index)
                    val currentTrack by rememberUpdatedState(track)
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = { value ->
                            if (value == SwipeToDismissBoxValue.EndToStart && draggedStableKey == null) {
                                if (!motion.isLowEndDevice) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                removeWithUndo(currentIndex, currentTrack)
                                true
                            } else {
                                false
                            }
                        }
                    )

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
                        modifier = Modifier
                            .zIndex(if (isDraggingThis) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDraggingThis) dragOffsetY else 0f
                                shadowElevation = if (isDraggingThis && !motion.isLowEndDevice) 10f else 0f
                            }
                            .onSizeChanged { sz ->
                                if (sz.height > 0) avgItemHeightPx = sz.height.toFloat()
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
                            onMoveUp = { onMoveQueueItem(index, index - 1) },
                            onMoveDown = { onMoveQueueItem(index, index + 1) },
                            onRemove = { removeWithUndo(index, track) },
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
                                        val stepPx = avgItemHeightPx.coerceAtLeast(80f)
                                        val liveQueue = currentStableQueue
                                        val liveIdx = liveQueue.indexOfFirst { it.stableKey == entry.stableKey }
                                        if (liveIdx >= 0) {
                                            if (dragOffsetY > stepPx * 0.6f && liveIdx < liveQueue.lastIndex) {
                                                onMoveQueueItem(liveIdx, liveIdx + 1)
                                                dragOffsetY -= stepPx
                                                if (!motion.isLowEndDevice) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                val lastVis = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                                                if (liveIdx + 1 >= lastVis - 1) {
                                                    scope.launch { listState.scrollToItem((listState.firstVisibleItemIndex + 1).coerceAtMost(liveQueue.lastIndex)) }
                                                }
                                            } else if (dragOffsetY < -stepPx * 0.6f && liveIdx > 0) {
                                                onMoveQueueItem(liveIdx, liveIdx - 1)
                                                dragOffsetY += stepPx
                                                if (!motion.isLowEndDevice) {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                if (liveIdx - 1 <= listState.firstVisibleItemIndex) {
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
            val cal = java.util.Calendar.getInstance()
            val monthNames = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
            "Queue • ${monthNames[cal.get(java.util.Calendar.MONTH)]} ${cal.get(java.util.Calendar.DAY_OF_MONTH)}"
        }
        var name by remember { mutableStateOf(defaultName) }
        val tracksToSave = if (showScopePicker && saveUpNextOnly) upNextTracks else playbackState.queue

        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Queue as Playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Playlist Name") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_queue_name_input")
                    )
                    if (showScopePicker) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !saveUpNextOnly,
                                onClick = { saveUpNextOnly = false },
                                label = { Text("All (${playbackState.queue.size})") },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            )
                            FilterChip(
                                selected = saveUpNextOnly,
                                onClick = { saveUpNextOnly = true },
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
