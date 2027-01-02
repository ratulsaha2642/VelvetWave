package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.example.ui.components.VelvetConnectedButtonGroup
import com.example.ui.components.VelvetExpressiveOutlinedButton
import com.example.ui.components.VelvetTimeDurationPickerDialog
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalAlbumPalette
import com.example.ui.theme.velvetSliderColors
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
    modifier: Modifier = Modifier,
    lyricsState: com.example.lyrics.LyricsLoadState = com.example.lyrics.LyricsLoadState.Idle,
    lyricsSearchResults: List<com.example.lyrics.LyricsCandidate> = emptyList(),
    isSearchingLyrics: Boolean = false,
    signalPath: SignalPathInfo?,
    outputDevices: List<AudioOutputDeviceInfo> = emptyList(),
    ecoMode: Boolean,
    showEcoBadgeInPlayer: Boolean = false,
    visualizerEnabled: Boolean = true,
    eqEnabled: Boolean = true,
    activeEqPresetLabel: String = "EQ",
    lyricFontSizeSp: Int = 22,
    lyricOffsetMs: Long = 0L,
    lyricsAlignment: LyricsTextAlignment = LyricsTextAlignment.START,
    lyricsLineSpacingDp: Int = 10,
    highlightCurrentLyric: Boolean = true,
    synchronizedScrolling: Boolean = true,
    wordByWordEnabled: Boolean = true,
    showTranslationDefault: Boolean = true,
    plainModeDefault: Boolean = false,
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
    sleepTimerFadeOutSeconds: Int = 15,
    onSetSleepTimerFadeOutSeconds: (Int) -> Unit = {},
    bookmarks: List<com.example.data.local.TrackBookmarkEntity> = emptyList(),
    onAddBookmark: () -> Unit = {},
    onDeleteBookmark: (Long) -> Unit = {},
    onOpenEqualizer: () -> Unit,
    onCycleReplayGain: () -> Unit = {},
    onOpenTagEditor: (TrackEntity) -> Unit = {},
    onOpenLyricCardStudio: (TrackEntity, String?) -> Unit,
    onImportLrcUri: (String, Uri) -> Unit,
    onSaveEditedLyrics: (String, String, Long) -> Unit = { _, _, _ -> },
    onExportLrcUri: (List<LyricLineEntity>, Uri) -> Unit = { _, _ -> },
    onSearchLyrics: (String, String, String) -> Unit = { _, _, _ -> },
    onSelectLyricsCandidate: (com.example.lyrics.LyricsCandidate) -> Unit = {},
    onRetryLyricsFetch: () -> Unit = {},
    onClearLyricsSearchResults: () -> Unit = {},
    onSetLyricFontSizeSp: (Int) -> Unit = {},
    onSetLyricOffsetMs: (Long) -> Unit = {},
    onHapticTick: () -> Unit,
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
    var showCustomSleepPicker by remember { mutableStateOf(false) }
    var showTrackMenuSheet by remember { mutableStateOf(false) }
    var showEditLyricsDialog by remember { mutableStateOf(false) }
    var showLyricsSearchSheet by remember { mutableStateOf(false) }
    var showFullscreenArtwork by remember { mutableStateOf(false) }
    var showFullscreenLyrics by remember { mutableStateOf(false) }

    BackHandler {
        when {
            showCustomSleepPicker -> showCustomSleepPicker = false
            showLyricsSearchSheet -> showLyricsSearchSheet = false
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
        val context = LocalContext.current
        val lightweightMotion = motion.isReduced || motion.isLowEndDevice || motion.disableAnimations
        val isDarkBackdrop = MaterialTheme.colorScheme.background.luminance() < 0.5f
        val hasExtractedBackdrop = artworkDerivedBackground && albumPalette.deepBackdrop != Color.Unspecified
        val backdropTarget = when {
            !hasExtractedBackdrop -> MaterialTheme.colorScheme.surfaceContainerLow
            isDarkBackdrop -> lerp(albumPalette.deepBackdrop, MaterialTheme.colorScheme.background, 0.14f)
            else -> lerp(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.primaryContainer, 0.62f)
        }
        val animDuration = motion.colorTransitionDurationMs()
        val topBackdropState = if (animDuration == 0) {
            rememberUpdatedState(backdropTarget)
        } else {
            animateColorAsState(
                targetValue = backdropTarget,
                animationSpec = motion.fastTween(animDuration),
                label = "stageBackdrop"
            )
        }
        val baseBackground = MaterialTheme.colorScheme.background
        val backdropBrushCache = remember {
            object {
                var lastTop: Color = Color.Unspecified
                var lastBase: Color = Color.Unspecified
                var lastHeight: Float = -1f
                var brush: Brush? = null
            }
        }

        var collapseDragY by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        val animatedDragYState = if (lightweightMotion) {
            rememberUpdatedState(collapseDragY)
        } else {
            animateFloatAsState(
                targetValue = collapseDragY,
                animationSpec = motion.spatialSpring(),
                label = "npCollapseDrag"
            )
        }
        val activeCornerShape = remember(collapseDragY > 0f, lightweightMotion) {
            if (lightweightMotion || collapseDragY <= 0f) RoundedCornerShape(0.dp) else RoundedCornerShape(28.dp)
        }

        Surface(
            color = MaterialTheme.colorScheme.background,
            shape = activeCornerShape,
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    val dragY = animatedDragYState.value
                    val dragFraction = (dragY / 600f).coerceIn(0f, 1f)
                    val dragScale = if (lightweightMotion) 1f else 1f - dragFraction * 0.08f
                    translationY = dragY.coerceAtLeast(0f)
                    scaleX = dragScale
                    scaleY = dragScale
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val top = topBackdropState.value
                        val h = size.height
                        val cached = backdropBrushCache.brush
                        val brush = if (
                            cached != null &&
                            backdropBrushCache.lastTop == top &&
                            backdropBrushCache.lastBase == baseBackground &&
                            backdropBrushCache.lastHeight == h
                        ) {
                            cached
                        } else {
                            val mid = lerp(top, baseBackground, 0.52f)
                            Brush.verticalGradient(
                                0.0f to top,
                                0.42f to mid,
                                0.78f to baseBackground,
                                1.0f to baseBackground,
                                startY = 0f,
                                endY = h.coerceAtLeast(1f)
                            ).also {
                                backdropBrushCache.lastTop = top
                                backdropBrushCache.lastBase = baseBackground
                                backdropBrushCache.lastHeight = h
                                backdropBrushCache.brush = it
                            }
                        }
                        drawRect(brush = brush)
                    }
                    .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWide = maxWidth >= 720.dp
                    val isCompactHeight = maxHeight < 520.dp

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = if (isWide) spacing.xl else spacing.lg)
                    ) {
                    if (!showFullscreenLyrics) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggable(
                                    enabled = !isWide,
                                    orientation = Orientation.Vertical,
                                    state = rememberDraggableState { delta ->
                                        collapseDragY = (collapseDragY + delta).coerceIn(0f, 480f)
                                    },
                                    onDragStopped = { velocity ->
                                        if (collapseDragY > 150f || velocity > 900f) {
                                            collapseDragY = 0f
                                            onDismiss()
                                        } else {
                                            collapseDragY = 0f
                                        }
                                    }
                                )
                        ) {
                            if (!isWide) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = if (isCompactHeight) 4.dp else 8.dp, bottom = 2.dp)
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.36f))
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = if (isCompactHeight) 2.dp else 6.dp)
                            ) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f))
                                        .testTag("now_playing_collapse_button")
                                ) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowDown,
                                        contentDescription = "Collapse",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (!isWide) {
                                    ExpressivePillTabBar(
                                        tabs = NowPlayingSubView.entries,
                                        selectedTab = subView,
                                        labelOf = { it.label },
                                        tagOf = { "np_tab_${it.name.lowercase()}" },
                                        onSelect = { subView = it },
                                        equalWidth = true,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 8.dp)
                                    )
                                }

                                IconButton(
                                    onClick = onOpenEqualizer,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.82f))
                                        .testTag("now_playing_eq_button")
                                ) {
                                    Icon(
                                        Icons.Filled.Tune,
                                        contentDescription = "Equalizer",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    if (isWide && !showFullscreenLyrics) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 20.dp else 28.dp),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .padding(top = if (isCompactHeight) 0.dp else 4.dp, bottom = if (isCompactHeight) 6.dp else 16.dp)
                                .testTag("np_stage_split_pane")
                        ) {
                            StagePlaybackPane(
                                track = track,
                                playbackState = playbackState,
                                progressFlow = progressFlow,
                                signalPath = signalPath,
                                ecoMode = ecoMode,
                                showEcoBadgeInPlayer = showEcoBadgeInPlayer,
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
                                bottomPadding = 4.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )

                            Surface(
                                shape = VelvetShapes.dialog,
                                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.68f),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp)
                                ) {
                                    val wideTab = if (subView == NowPlayingSubView.QUEUE) NowPlayingSubView.QUEUE else NowPlayingSubView.LYRICS
                                    ExpressivePillTabBar(
                                        tabs = listOf(NowPlayingSubView.LYRICS, NowPlayingSubView.QUEUE),
                                        selectedTab = wideTab,
                                        labelOf = { it.label },
                                        tagOf = { "np_wide_tab_${it.name.lowercase()}" },
                                        onSelect = { subView = it },
                                        equalWidth = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    val wideContent: @Composable (NowPlayingSubView) -> Unit = { target ->
                                        if (target == NowPlayingSubView.QUEUE) {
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
                                                lyricsState = lyricsState,
                                                progressFlow = progressFlow,
                                                fallbackPositionMs = playbackState.positionMs,
                                                isPlaying = playbackState.isPlaying,
                                                durationMs = playbackState.durationMs,
                                                lyricFontSizeSp = lyricFontSizeSp,
                                                lyricOffsetMs = lyricOffsetMs,
                                                lyricsAlignment = lyricsAlignment,
                                                lyricsLineSpacingDp = lyricsLineSpacingDp,
                                                highlightCurrentLyric = highlightCurrentLyric,
                                                synchronizedScrolling = synchronizedScrolling,
                                                wordByWordEnabled = wordByWordEnabled,
                                                showTranslationDefault = showTranslationDefault,
                                                plainModeDefault = plainModeDefault,
                                                isFullscreen = false,
                                                onToggleFullscreen = { showFullscreenLyrics = true },
                                                onSeekToLine = { line -> onSeekTo(line.timestampMs, true) },
                                                onTogglePlayPause = onTogglePlayPause,
                                                onSeekToPosition = { pos -> onSeekTo(pos, false) },
                                                onImportLrc = {
                                                    lrcPicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*"))
                                                },
                                                onExportLrc = {
                                                    val slug = track.title.lowercase().replace(" ", "_")
                                                    lrcExporter.launch("$slug.lrc")
                                                },
                                                onEditLyrics = { showEditLyricsDialog = true },
                                                onSearchLyrics = { showLyricsSearchSheet = true },
                                                onRetryFetch = onRetryLyricsFetch,
                                                onSelectCandidate = onSelectLyricsCandidate,
                                                onAdjustOffset = onSetLyricOffsetMs,
                                                onAdjustFontSize = onSetLyricFontSizeSp,
                                                onShareLyricLine = { line -> onOpenLyricCardStudio(track, line.text) }
                                            )
                                        }
                                    }
                                    if (lightweightMotion) {
                                        wideContent(wideTab)
                                    } else {
                                        AnimatedContent(
                                            targetState = wideTab,
                                            transitionSpec = {
                                                fadeIn(motion.fastTween(180)) togetherWith fadeOut(motion.fastTween(140))
                                            },
                                            label = "wideSidePane"
                                        ) { target -> wideContent(target) }
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            val activeCompactTab = if (showFullscreenLyrics) NowPlayingSubView.LYRICS else subView
                            val compactContent: @Composable (NowPlayingSubView) -> Unit = { target ->
                                when (target) {
                                    NowPlayingSubView.LYRICS -> SyncedLyricsPane(
                                        track = track,
                                        lyrics = lyrics,
                                        lyricsState = lyricsState,
                                        progressFlow = progressFlow,
                                        fallbackPositionMs = playbackState.positionMs,
                                        isPlaying = playbackState.isPlaying,
                                        durationMs = playbackState.durationMs,
                                        lyricFontSizeSp = lyricFontSizeSp,
                                        lyricOffsetMs = lyricOffsetMs,
                                        lyricsAlignment = lyricsAlignment,
                                        lyricsLineSpacingDp = lyricsLineSpacingDp,
                                        highlightCurrentLyric = highlightCurrentLyric,
                                        synchronizedScrolling = synchronizedScrolling,
                                        wordByWordEnabled = wordByWordEnabled,
                                        showTranslationDefault = showTranslationDefault,
                                        plainModeDefault = plainModeDefault,
                                        isFullscreen = showFullscreenLyrics,
                                        onToggleFullscreen = { showFullscreenLyrics = !showFullscreenLyrics },
                                        onSeekToLine = { line -> onSeekTo(line.timestampMs, true) },
                                        onTogglePlayPause = onTogglePlayPause,
                                        onSeekToPosition = { pos -> onSeekTo(pos, false) },
                                        onImportLrc = {
                                            lrcPicker.launch(arrayOf("text/plain", "application/octet-stream", "*/*"))
                                        },
                                        onExportLrc = {
                                            val slug = track.title.lowercase().replace(" ", "_")
                                            lrcExporter.launch("$slug.lrc")
                                        },
                                        onEditLyrics = { showEditLyricsDialog = true },
                                        onSearchLyrics = { showLyricsSearchSheet = true },
                                        onRetryFetch = onRetryLyricsFetch,
                                        onSelectCandidate = onSelectLyricsCandidate,
                                        onAdjustOffset = onSetLyricOffsetMs,
                                        onAdjustFontSize = onSetLyricFontSizeSp,
                                        onShareLyricLine = { line -> onOpenLyricCardStudio(track, line.text) }
                                    )

                                    NowPlayingSubView.STAGE -> StagePlaybackPane(
                                        track = track,
                                        playbackState = playbackState,
                                        progressFlow = progressFlow,
                                        signalPath = signalPath,
                                        ecoMode = ecoMode,
                                        showEcoBadgeInPlayer = showEcoBadgeInPlayer,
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

                                    NowPlayingSubView.QUEUE -> QueuePane(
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
                            if (lightweightMotion) {
                                compactContent(activeCompactTab)
                            } else {
                                AnimatedContent(
                                    targetState = activeCompactTab,
                                    transitionSpec = {
                                        fadeIn(motion.fastTween(180)) togetherWith fadeOut(motion.fastTween(140))
                                    },
                                    label = "compactSubView"
                                ) { target -> compactContent(target) }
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(24.dp)
            ) {
                IconButton(
                    onClick = { showFullscreenArtwork = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close artwork view",
                        tint = TextDarkPrimary
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    AlbumArtwork(
                        artworkKey = track.artworkKey,
                        contentDescription = track.title,
                        modifier = Modifier
                            .widthIn(max = 460.dp)
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        shape = VelvetShapes.heroArtworkLarge,
                        targetSizePx = 720,
                        animateTransition = false
                    )
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = TextDarkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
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
    }

    if (showSignalPathDialog && signalPath != null) {
        val activeCodec = signalPath.codec
        val activeSampleRate = signalPath.sampleRateHz
        val activeBitDepth = signalPath.bitDepth
        val activeBitrate = signalPath.bitrateKbps
        val semantic = LocalVelvetSemanticColors.current
        val context = LocalContext.current
        ModalBottomSheet(
            onDismissRequest = { showSignalPathDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Audio Details & Output",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (signalPath.isLiveFormatDetected) {
                        Surface(
                            shape = CircleShape,
                            color = semantic.successContainer
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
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
                                    fontWeight = FontWeight.SemiBold,
                                    color = semantic.success
                                )
                            }
                        }
                    }
                }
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Source", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    SignalRow("Origin", signalPath.sourceLabel)
                    if (signalPath.fileSizeBytes > 0L) {
                        SignalRow("File Size", String.format(Locale.getDefault(), "%.2f MB", signalPath.fileSizeBytes / 1_048_576.0))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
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
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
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
                        Spacer(Modifier.height(4.dp))
                        Text("Connected Outputs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        outputDevices.take(4).forEach { dev ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Headphones,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = dev.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                FilledTonalButton(
                    onClick = {
                        runCatching {
                            val intent = Intent(Settings.ACTION_SOUND_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open System Sound Settings")
                }
            }
        }
    }

    if (showAudioControlsDialog) {
        ModalBottomSheet(
            onDismissRequest = { showAudioControlsDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Volume, Speed & Pitch",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    TextButton(onClick = { onSetSpeedAndPitch(1.0f, 1.0f) }) {
                        Text("Reset")
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Volume",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (playbackState.isMuted) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(onClick = onToggleMute)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = if (playbackState.isMuted) Icons.AutoMirrored.Filled.VolumeOff
                                    else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Mute toggle",
                                    tint = if (playbackState.isMuted) MaterialTheme.colorScheme.onErrorContainer
                                    else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (playbackState.isMuted) "Muted" else "${(playbackState.volume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (playbackState.isMuted) MaterialTheme.colorScheme.onErrorContainer
                                    else MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    Slider(
                        value = (if (playbackState.isMuted) 0f else playbackState.volume).coerceIn(0f, 1f),
                        onValueChange = onSetVolume,
                        valueRange = 0f..1f,
                        colors = velvetSliderColors()
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Playback Speed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = String.format(Locale.getDefault(), "%.2fx", playbackState.playbackSpeed),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = playbackState.playbackSpeed.coerceIn(0.5f, 2.0f),
                        onValueChange = { onSetSpeedAndPitch(it, playbackState.playbackPitch) },
                        valueRange = 0.5f..2.0f,
                        colors = velvetSliderColors()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { preset ->
                            val selected = kotlin.math.abs(playbackState.playbackSpeed - preset) < 0.03f
                            FilterChip(
                                selected = selected,
                                onClick = { onSetSpeedAndPitch(preset, playbackState.playbackPitch) },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                label = { Text("${if (preset == 1.0f || preset == 2.0f) preset.toInt() else preset}x", maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Pitch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = String.format(Locale.getDefault(), "%.2fx", playbackState.playbackPitch),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = playbackState.playbackPitch.coerceIn(0.5f, 2.0f),
                        onValueChange = { onSetSpeedAndPitch(playbackState.playbackSpeed, it) },
                        valueRange = 0.5f..2.0f,
                        colors = velvetSliderColors()
                    )
                }

                Button(
                    onClick = { showAudioControlsDialog = false },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Done") }
            }
        }
    }

    if (showSleepDialog) {
        val liveSleep = progressFlow?.collectAsStateWithLifecycle()?.value
        val remMs = liveSleep?.sleepTimerRemainingMs ?: playbackState.sleepTimerRemainingMs
        val endOfTrack = liveSleep?.sleepAtEndOfTrack ?: playbackState.sleepAtEndOfTrack
        ModalBottomSheet(
            onDismissRequest = { showSleepDialog = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Sleep Timer",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (remMs > 0L || endOfTrack) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = if (endOfTrack) "End of track" else formatDuration(remMs),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(10, 15, 30, 60).forEach { min ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                onSetSleepTimerMinutes(min)
                                showSleepDialog = false
                            },
                            shape = CircleShape,
                            label = {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                                    Text("${min}m", fontWeight = FontWeight.Medium)
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Text(
                    text = "Fade-Out Before Pause",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(0 to "Off", 10 to "10s", 20 to "20s", 30 to "30s").forEach { (secs, label) ->
                        FilterChip(
                            selected = sleepTimerFadeOutSeconds == secs,
                            onClick = { onSetSleepTimerFadeOutSeconds(secs) },
                            shape = CircleShape,
                            label = {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                                    Text(label, fontWeight = FontWeight.Medium)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sleep_fade_${secs}s")
                        )
                    }
                }
                VelvetExpressiveOutlinedButton(
                    onClick = { showCustomSleepPicker = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sleep_custom_time_button")
                ) {
                    Text("Custom Time (HH:MM)")
                }
                FilledTonalButton(
                    onClick = {
                        onSetSleepEndOfTrack(true)
                        showSleepDialog = false
                    },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Stop at End of Track") }
                if (remMs > 0L || endOfTrack) {
                    TextButton(
                        onClick = {
                            onCancelSleepTimer()
                            showSleepDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Cancel Sleep Timer",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Track Bookmarks",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FilledTonalButton(
                        onClick = onAddBookmark,
                        shape = CircleShape,
                        modifier = Modifier.testTag("np_add_bookmark_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Save Here")
                    }
                }

                if (bookmarks.isEmpty()) {
                    Text(
                        text = "Save timestamps to jump back to favorite parts or long mixes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    bookmarks.distinctBy { it.id }.forEach { bm ->
                        Surface(
                            shape = VelvetShapes.card,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSeekTo(bm.positionMs, true)
                                        showSleepDialog = false
                                    }
                                    .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = formatDuration(bm.positionMs),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (bm.label.isNotBlank()) {
                                        Text(
                                            text = bm.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteBookmark(bm.id) },
                                    modifier = Modifier.testTag("np_delete_bookmark_${bm.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete bookmark"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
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
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 22.dp)
                    .testTag("np_track_menu_sheet")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    AlbumArtwork(
                        artworkKey = track.artworkKey,
                        contentDescription = track.title,
                        modifier = Modifier.size(52.dp),
                        shape = VelvetShapes.artworkSmall,
                        targetSizePx = 192,
                        animateTransition = false
                    )
                    Column(modifier = Modifier.weight(1f)) {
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
                    }
                }
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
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
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                ListItem(
                    headlineContent = { Text(abLabel) },
                    supportingContent = { Text("Repeat a section between A and B") },
                    leadingContent = {
                        SheetLeadingIcon(
                            icon = Icons.Filled.Repeat,
                            active = playbackState.abLoopStartMs != null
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
                    leadingContent = { SheetLeadingIcon(icon = Icons.Filled.Edit) },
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
                    leadingContent = { SheetLeadingIcon(icon = Icons.Filled.GraphicEq) },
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
                    leadingContent = { SheetLeadingIcon(icon = Icons.Filled.Share) },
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

    if (showLyricsSearchSheet) {
        val initialAlts = when (lyricsState) {
            is com.example.lyrics.LyricsLoadState.Ready -> lyricsState.alternatives
            is com.example.lyrics.LyricsLoadState.LowConfidence -> lyricsState.candidates
            else -> emptyList()
        }
        LyricsSearchSheet(
            track = track,
            initialAlternatives = initialAlts,
            searchResults = lyricsSearchResults,
            isSearching = isSearchingLyrics,
            onSearch = onSearchLyrics,
            onSelectCandidate = onSelectLyricsCandidate,
            onDismiss = {
                showLyricsSearchSheet = false
                onClearLyricsSearchResults()
            }
        )
    }

    if (showCustomSleepPicker) {
        VelvetTimeDurationPickerDialog(
            title = "Custom Sleep Timer",
            initialHours = 0,
            initialMinutes = 45,
            onDismiss = { showCustomSleepPicker = false },
            onConfirmMinutes = { totalMinutes ->
                onSetSleepTimerMinutes(totalMinutes)
                showCustomSleepPicker = false
                showSleepDialog = false
            }
        )
    }
}

@Composable
private fun <T> ExpressivePillTabBar(
    tabs: List<T>,
    selectedTab: T,
    labelOf: (T) -> String,
    tagOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    equalWidth: Boolean = false
) {
    val options = remember(tabs) { tabs.map { it to labelOf(it) } }
    VelvetConnectedButtonGroup(
        options = options,
        selected = selectedTab,
        onSelect = onSelect,
        tagOf = tagOf,
        modifier = modifier
    )
}

@Composable
private fun SheetLeadingIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean = false
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(
                if (active) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

