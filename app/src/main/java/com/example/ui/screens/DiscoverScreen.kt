package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.GenreSummary
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.PlaylistWithItems
import com.example.data.model.RecommendationMix
import com.example.domain.AudioCodecCatalog
import com.example.domain.DeviceMusicScanner
import kotlinx.coroutines.flow.StateFlow
import com.example.home.ContinueListeningCandidate
import com.example.home.ContinueListeningKind
import com.example.home.DiscoveryExperienceKind
import com.example.home.HomeCollectionPreviewItem
import com.example.home.HomeDashboardState
import com.example.home.HomeDiscoveryCard
import com.example.home.HomeQuickActionId
import com.example.home.HomeSectionId
import com.example.home.HomeWidthBand
import com.example.home.LocalRadioConfig
import com.example.home.LocalRadioResult
import com.example.home.LocalSearchResults
import com.example.home.PersonalizationStage
import com.example.home.QuickMixConfig
import com.example.home.SessionBuilderConfig
import com.example.home.SessionBuilderResult
import com.example.settings.UserSettings
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.VelvetWavyLinearProgress
import com.example.ui.components.formatDuration
import com.example.ui.home.AlbumJourneySection
import com.example.ui.home.CollectionsPreviewSection
import com.example.ui.home.CustomizeHomeSheet
import com.example.ui.home.ForgottenGemsSheet
import com.example.ui.home.GlobalLocalSearchSheet
import com.example.ui.home.HomeTopBar
import com.example.ui.home.LibraryHealthCard
import com.example.ui.home.ListeningInsightsCard
import com.example.ui.home.LocalRadioSheet
import com.example.ui.home.MadeForYouSection
import com.example.ui.home.MusicDnaDetailSheet
import com.example.ui.home.QuickActionsSection
import com.example.ui.home.RecentlyAddedTrackRow
import com.example.ui.theme.VelvetShapes
import com.example.ui.home.RecentlyPlayedSection
import com.example.ui.home.SessionBuilderAndQuickMixSheet
import com.example.ui.home.StageAEmptyCard
import com.example.ui.home.StageBGuidanceCard
import com.example.ui.home.StartupLoadingCard
import com.example.ui.home.TimeCapsuleSection
import com.example.ui.home.WhyThisDialog
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.VelvetWindowMetrics

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    tracks: List<TrackEntity>,
    modifier: Modifier = Modifier,
    recentlyPlayed: List<TrackEntity> = emptyList(),
    mixes: List<RecommendationMix>,
    playbackState: PlayerPlaybackState,
    hasAudioPermission: Boolean,
    isScanning: Boolean,
    onRequestAudioPermission: (Boolean) -> Unit,
    onScanDeviceAudio: () -> Unit,
    onImportSafFolder: (Uri) -> Unit,
    onImportAudioFiles: (List<Uri>) -> Unit,
    onPlayQueue: (List<TrackEntity>, Int) -> Unit,
    onPlayOrToggleTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenStats: () -> Unit = {},
    onSkipNext: () -> Unit = {},
    onSkipPrevious: () -> Unit = {},
    onSeekTo: (Long, Boolean) -> Unit = { _, _ -> },
    onToggleShuffle: () -> Unit = {},
    onCycleRepeat: () -> Unit = {},
    homeState: HomeDashboardState? = null,
    settings: UserSettings = UserSettings(),
    albums: List<AlbumSummary> = emptyList(),
    artists: List<ArtistSummary> = emptyList(),
    genres: List<GenreSummary> = emptyList(),
    playlists: List<PlaylistWithItems> = emptyList(),
    onRequestSafePlayQueue: (String, String, List<TrackEntity>, Int, String) -> Unit = { _, _, q, idx, _ ->
        onPlayQueue(q, idx)
    },
    onResumeContinueListening: () -> Unit = {
        val t = playbackState.currentTrack ?: tracks.firstOrNull()
        if (t != null) onPlayOrToggleTrack(t, tracks)
    },
    onPlayNext: (TrackEntity) -> Unit = {},
    onAddToQueue: (TrackEntity) -> Unit = {},
    onOpenQueue: () -> Unit = onOpenNowPlaying,
    onOpenCollectionDetail: (String, String, String, List<TrackEntity>) -> Unit = { _, _, _, q ->
        if (q.isNotEmpty()) onPlayQueue(q, 0)
    },
    onSavePlaylistFromTracks: (String, List<TrackEntity>) -> Unit = { _, _ -> },
    onRefreshHome: () -> Unit = {},
    onToggleHomeSection: (HomeSectionId) -> Unit = {},
    onMoveHomeSection: (HomeSectionId, Int) -> Unit = { _, _ -> },
    onRestoreHomeDefaults: () -> Unit = {},
    onSetHomeCompactDensity: (Boolean) -> Unit = {},
    onSetHomeShowInsights: (Boolean) -> Unit = {},
    onToggleRecType: (String) -> Unit = {},
    onDismissRecCard: (String) -> Unit = {},
    onExcludeTrack: (TrackEntity) -> Unit = {},
    onExcludeArtist: (String) -> Unit = {},
    onResetRecPreferences: () -> Unit = {},
    onMarkAlbumJourneyComplete: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onClearListeningHistory: () -> Unit = {},
    onGenerateQuickMix: (QuickMixConfig, Int) -> List<TrackEntity> = { _, _ -> tracks.shuffled().take(12) },
    onGenerateLocalRadio: (LocalRadioConfig, Int) -> LocalRadioResult = { cfg, _ ->
        LocalRadioResult(cfg, tracks.take(15), tracks.take(15).sumOf { it.durationMs }, emptyMap(), "Local library tracks")
    },
    onGenerateSession: (SessionBuilderConfig, Int) -> SessionBuilderResult = { cfg, _ ->
        SessionBuilderResult(cfg, tracks.take(12), tracks.take(12).sumOf { it.durationMs }, "Session tracks")
    },
    onSearchLocal: (String) -> LocalSearchResults = { q ->
        val trimmed = q.trim()
        LocalSearchResults(
            query = trimmed,
            tracks = if (trimmed.isBlank()) emptyList() else tracks.filter {
                it.title.contains(trimmed, true) || it.artist.contains(trimmed, true) || it.album.contains(trimmed, true)
            }
        )
    },
    extraBottomPadding: Dp = 0.dp,
    progressFlow: StateFlow<PlaybackProgress>? = null,
    isInitialLoading: Boolean = false,
    isLowEndDevice: Boolean = false
) {
    val context = LocalContext.current
    var audioPermissionDeniedOnce by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            audioPermissionDeniedOnce = !granted && !DeviceMusicScanner.hasAudioPermission(context)
            onRequestAudioPermission(granted)
        }
    )
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri -> uri?.let(onImportSafFolder) }
    )
    val filesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> if (uris.isNotEmpty()) onImportAudioFiles(uris) }
    )

    // Fallback state preserves standalone DiscoverScreen(...) invocation in existing Robolectric tests
    val effectiveState = remember(homeState, tracks, recentlyPlayed, mixes, playbackState, settings) {
        homeState ?: buildFallbackHomeState(tracks, recentlyPlayed, mixes, playbackState, settings)
    }
    val uniqueRecentlyAdded = remember(effectiveState.recentlyAdded) {
        effectiveState.recentlyAdded.distinctBy { it.id }
    }

    var showSearchSheet by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var showForgottenGemsSheet by remember { mutableStateOf(false) }
    var showLocalRadioSheet by remember { mutableStateOf(false) }
    var showSessionQuickMixSheet by remember { mutableStateOf(false) }
    var sessionSheetInitialTab by remember { mutableIntStateOf(0) }
    var showMusicDnaSheet by remember { mutableStateOf(false) }
    var whyThisCard by remember { mutableStateOf<HomeDiscoveryCard?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val spacing = LocalVelvetSpacing.current
        val widthBand = HomeWidthBand.fromWidthDp(maxWidth.value.toInt())
        val isCompactHeight = maxHeight < 480.dp
        val bandTag = when (widthBand) {
            HomeWidthBand.COMPACT -> "home_band_compact"
            HomeWidthBand.MEDIUM -> "home_band_medium"
            HomeWidthBand.EXPANDED -> "home_band_expanded"
            HomeWidthBand.LARGE -> "home_band_large"
            HomeWidthBand.EXTRA_LARGE -> "home_band_extra_large"
        }
        val contentMaxWidth = VelvetWindowMetrics.maxContentWidth(widthBand)
        val horizontalPadding = VelvetWindowMetrics.horizontalPadding(widthBand, spacing)
        val sectionSpacing = if (settings.homeCompactDensity || isCompactHeight) spacing.md else spacing.xl - 2.dp
        val useSideBySideHeroAndActions = widthBand >= HomeWidthBand.EXPANDED &&
            !isCompactHeight &&
            effectiveState.continueListening != null &&
            HomeSectionId.CONTINUE_LISTENING in effectiveState.visibleSectionsInOrder &&
            HomeSectionId.QUICK_ACTIONS in effectiveState.visibleSectionsInOrder

        LazyColumn(
            contentPadding = PaddingValues(
                start = horizontalPadding,
                end = horizontalPadding,
                top = if (isCompactHeight) spacing.md else spacing.lg,
                bottom = spacing.lg + extraBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(sectionSpacing),
            modifier = Modifier
                .widthIn(max = contentMaxWidth)
                .align(Alignment.TopCenter)
                .fillMaxSize()
                .testTag(bandTag)
        ) {
            item(key = "home_top_bar", contentType = "home_top_bar") {
                HomeTopBar(
                    totalTracks = effectiveState.totalTrackCount,
                    losslessCount = effectiveState.losslessCount,
                    compactHeight = isCompactHeight,
                    onOpenSearch = { showSearchSheet = true },
                    onOpenCustomize = { showCustomizeSheet = true },
                    onOpenEqualizer = onOpenEqualizer
                )
            }

            if (playbackState.sleepTimerRemainingMs > 0L || playbackState.sleepAtEndOfTrack) {
                item(key = "sleep_timer_chip", contentType = "sleep_timer_chip") {
                    HomeSleepTimerChip(
                        progressFlow = progressFlow,
                        fallbackRemainingMs = playbackState.sleepTimerRemainingMs,
                        fallbackEndOfTrack = playbackState.sleepAtEndOfTrack,
                        onClick = onOpenNowPlaying
                    )
                }
            }

            if (effectiveState.stage == PersonalizationStage.STAGE_A_EMPTY) {
                if (isInitialLoading && !isScanning) {
                    item(key = "startup_loading", contentType = "startup_loading") {
                        StartupLoadingCard()
                    }
                } else {
                    item(key = "stage_a_empty", contentType = "stage_a_empty") {
                        StageAEmptyCard(
                            isScanning = isScanning,
                            hasAudioPermission = hasAudioPermission || settings.savedFolderUris().isNotEmpty(),
                            onScanOrRequestPermission = {
                                val perm = DeviceMusicScanner.requiredAudioPermission()
                                val activity = context as? Activity
                                when {
                                    hasAudioPermission || settings.savedFolderUris().isNotEmpty() -> onScanDeviceAudio()
                                    audioPermissionDeniedOnce && activity != null &&
                                        !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm) -> {
                                        runCatching {
                                            context.startActivity(
                                                Intent(
                                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                    Uri.fromParts("package", context.packageName, null)
                                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            )
                                        }
                                    }
                                    else -> permissionLauncher.launch(perm)
                                }
                            },
                            onPickFolder = { folderPicker.launch(null) },
                            onPickFiles = { filesPicker.launch(AudioCodecCatalog.PICKER_MIME_TYPES) },
                            isLowEndDevice = isLowEndDevice
                        )
                    }
                }
            } else {
                if (effectiveState.stage == PersonalizationStage.STAGE_B_IMPORTED_NO_HISTORY) {
                    item(key = "stage_b_guidance", contentType = "stage_b_guidance") {
                        StageBGuidanceCard(
                            randomAlbum = effectiveState.randomAlbum,
                            statsTrackingEnabled = effectiveState.statsTrackingEnabled,
                            onPlayRandomAlbum = { alb ->
                                onRequestSafePlayQueue(alb.name, alb.artist, alb.tracks, 0, "Album")
                            },
                            onOpenQuickMix = {
                                sessionSheetInitialTab = 0
                                showSessionQuickMixSheet = true
                            }
                        )
                    }
                }

                if (useSideBySideHeroAndActions) {
                    item(key = "paired_hero_and_actions", contentType = "paired_hero_and_actions") {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            effectiveState.continueListening?.let { candidate ->
                                HomeContinueHeroCard(
                                    candidate = candidate,
                                    tracks = tracks,
                                    playbackState = playbackState,
                                    progressFlow = progressFlow,
                                    onResumeContinueListening = onResumeContinueListening,
                                    onPlayQueue = onPlayQueue,
                                    onSkipNext = onSkipNext,
                                    onToggleFavorite = onToggleFavorite,
                                    onOpenNowPlaying = onOpenNowPlaying,
                                    modifier = Modifier.weight(1.1f)
                                )
                            }
                            QuickActionsSection(
                                actions = effectiveState.enabledQuickActions,
                                playableTrackCount = effectiveState.playableTrackCount,
                                hasActiveQueue = playbackState.queue.isNotEmpty(),
                                widthBand = HomeWidthBand.COMPACT,
                                onActionClick = { action ->
                                    when (action) {
                                        HomeQuickActionId.SHUFFLE_ALL -> {
                                            val playable = tracks.filterNot { it.id in effectiveState.unavailableTrackIds }
                                            if (playable.isNotEmpty()) {
                                                onRequestSafePlayQueue(
                                                    "Shuffle All",
                                                    "${playable.size} local tracks",
                                                    playable.shuffled(),
                                                    0,
                                                    "Shuffle"
                                                )
                                            }
                                        }
                                        HomeQuickActionId.QUICK_MIX -> {
                                            sessionSheetInitialTab = 0
                                            showSessionQuickMixSheet = true
                                        }
                                        HomeQuickActionId.LOCAL_RADIO -> showLocalRadioSheet = true
                                        HomeQuickActionId.OPEN_QUEUE -> onOpenQueue()
                                    }
                                },
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                    }
                }

                effectiveState.visibleSectionsInOrder.forEach { section ->
                    when (section) {
                        HomeSectionId.CONTINUE_LISTENING -> if (!useSideBySideHeroAndActions) {
                            effectiveState.continueListening?.let { candidate ->
                                item(key = "sec_continue_listening") {
                                    HomeContinueHeroCard(
                                        candidate = candidate,
                                        tracks = tracks,
                                        playbackState = playbackState,
                                        progressFlow = progressFlow,
                                        onResumeContinueListening = onResumeContinueListening,
                                        onPlayQueue = onPlayQueue,
                                        onSkipNext = onSkipNext,
                                        onToggleFavorite = onToggleFavorite,
                                        onOpenNowPlaying = onOpenNowPlaying
                                    )
                                }
                            }
                        }

                        HomeSectionId.QUICK_ACTIONS -> if (!useSideBySideHeroAndActions) {
                            item(key = "sec_quick_actions") {
                                QuickActionsSection(
                                    actions = effectiveState.enabledQuickActions,
                                    playableTrackCount = effectiveState.playableTrackCount,
                                    hasActiveQueue = playbackState.queue.isNotEmpty(),
                                    widthBand = widthBand,
                                    onActionClick = { action ->
                                        when (action) {
                                            HomeQuickActionId.SHUFFLE_ALL -> {
                                                val playable = tracks.filterNot { it.id in effectiveState.unavailableTrackIds }
                                                if (playable.isNotEmpty()) {
                                                    onRequestSafePlayQueue(
                                                        "Shuffle All",
                                                        "${playable.size} local tracks",
                                                        playable.shuffled(),
                                                        0,
                                                        "Shuffle"
                                                    )
                                                }
                                            }
                                            HomeQuickActionId.QUICK_MIX -> {
                                                sessionSheetInitialTab = 0
                                                showSessionQuickMixSheet = true
                                            }
                                            HomeQuickActionId.LOCAL_RADIO -> showLocalRadioSheet = true
                                            HomeQuickActionId.OPEN_QUEUE -> onOpenQueue()
                                        }
                                    }
                                )
                            }
                        }

                        HomeSectionId.MADE_FOR_YOU -> if (effectiveState.discoveryCards.isNotEmpty()) {
                            item(key = "sec_made_for_you") {
                                MadeForYouSection(
                                    cards = effectiveState.discoveryCards,
                                    widthBand = widthBand,
                                    onPlayCard = { card ->
                                        if (card.tracks.isNotEmpty()) {
                                            onRequestSafePlayQueue(card.title, card.explanation, card.tracks, 0, card.kind.badge)
                                        }
                                    },
                                    onOpenCardDetail = { card ->
                                        when (card.kind) {
                                            DiscoveryExperienceKind.FORGOTTEN_GEMS -> showForgottenGemsSheet = true
                                            DiscoveryExperienceKind.LOCAL_RADIO -> showLocalRadioSheet = true
                                            DiscoveryExperienceKind.SESSION_BUILDER -> {
                                                sessionSheetInitialTab = 1
                                                showSessionQuickMixSheet = true
                                            }
                                            DiscoveryExperienceKind.QUICK_MIX -> {
                                                sessionSheetInitialTab = 0
                                                showSessionQuickMixSheet = true
                                            }
                                            else -> onOpenCollectionDetail(
                                                card.title,
                                                card.explanation,
                                                card.artworkKeys.firstOrNull().orEmpty(),
                                                card.tracks
                                            )
                                        }
                                    },
                                    onWhyThis = { whyThisCard = it },
                                    onRefresh = onRefreshHome,
                                    onHideCard = { onDismissRecCard(it.id) },
                                    onDisableType = { onToggleRecType(it.kind.typeKey) }
                                )
                            }
                        }

                        HomeSectionId.RECENTLY_PLAYED -> if (effectiveState.recentlyPlayed.isNotEmpty()) {
                            item(key = "sec_recently_played") {
                                RecentlyPlayedSection(
                                    tracks = effectiveState.recentlyPlayed,
                                    onPlayTrack = { t -> onPlayOrToggleTrack(t, effectiveState.recentlyPlayed) },
                                    onPlayNext = onPlayNext,
                                    onAddToQueue = onAddToQueue,
                                    onExcludeTrack = onExcludeTrack
                                )
                            }
                        }

                        HomeSectionId.YOUR_COLLECTIONS -> if (effectiveState.collectionsPreview.isNotEmpty()) {
                            item(key = "sec_collections") {
                                CollectionsPreviewSection(
                                    collections = effectiveState.collectionsPreview,
                                    onOpenCollection = { col ->
                                        onOpenCollectionDetail(col.title, col.subtitle, col.artworkKey, col.tracks)
                                    },
                                    onPlayCollection = { col ->
                                        onRequestSafePlayQueue(col.title, col.subtitle, col.tracks, 0, "Collection")
                                    }
                                )
                            }
                        }

                        HomeSectionId.ALBUM_JOURNEY -> if (effectiveState.albumJourneys.isNotEmpty()) {
                            item(key = "sec_album_journey") {
                                AlbumJourneySection(
                                    journeys = effectiveState.albumJourneys,
                                    onResumeAlbum = { journey ->
                                        val idx = journey.album.tracks.indexOfFirst { it.id == journey.resumeTrack.id }.coerceAtLeast(0)
                                        onRequestSafePlayQueue(
                                            journey.album.name,
                                            "Album Journey",
                                            journey.album.tracks,
                                            idx,
                                            "Album"
                                        )
                                    },
                                    onToggleComplete = { journey ->
                                        onMarkAlbumJourneyComplete(
                                            journey.album.name,
                                            journey.album.artist,
                                            !journey.isMarkedComplete
                                        )
                                    }
                                )
                            }
                        }

                        HomeSectionId.TIME_CAPSULE -> effectiveState.timeCapsule?.let { capsule ->
                            item(key = "sec_time_capsule") {
                                TimeCapsuleSection(
                                    capsule = capsule,
                                    onPlayCapsule = {
                                        onRequestSafePlayQueue(
                                            capsule.periodLabel,
                                            capsule.historicalDateLabel,
                                            capsule.tracks,
                                            0,
                                            "Time Capsule"
                                        )
                                    }
                                )
                            }
                        }

                        HomeSectionId.LISTENING_INSIGHTS -> effectiveState.musicDna?.let { dna ->
                            item(key = "sec_listening_insights") {
                                ListeningInsightsCard(
                                    dna = dna,
                                    onOpenFullDna = { showMusicDnaSheet = true },
                                    onDisableInsights = { onSetHomeShowInsights(false) }
                                )
                            }
                        }

                        HomeSectionId.LIBRARY_HEALTH -> effectiveState.libraryHealth?.takeIf { it.hasIssues }?.let { health ->
                            item(key = "sec_library_health") {
                                LibraryHealthCard(
                                    health = health,
                                    onRescanLibrary = onScanDeviceAudio
                                )
                            }
                        }

                        HomeSectionId.RECENTLY_ADDED -> if (uniqueRecentlyAdded.isNotEmpty()) {
                            item(key = "sec_recently_added_header", contentType = "section_header") {
                                Text(
                                    text = stringResource(R.string.discover_recent),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            items(
                                items = uniqueRecentlyAdded,
                                key = { "rec_added_${it.id}" },
                                contentType = { "recently_added_track_row" }
                            ) { track ->
                                val isCurrent = playbackState.currentTrack?.id == track.id
                                RecentlyAddedTrackRow(
                                    track = track,
                                    isCurrent = isCurrent,
                                    isPlaying = isCurrent && playbackState.isPlaying,
                                    isUnavailable = track.id in effectiveState.unavailableTrackIds,
                                    onPlayOrToggle = { onPlayOrToggleTrack(track, uniqueRecentlyAdded) },
                                    onToggleFavorite = { onToggleFavorite(track) },
                                    onPlayNext = { onPlayNext(track) },
                                    onAddToQueue = { onAddToQueue(track) },
                                    onExcludeTrack = { onExcludeTrack(track) }
                                )
                            }
                        }
                    }
                }

                val hiddenOptionalCount = settings.hiddenHomeSections.size
                if (hiddenOptionalCount > 0) {
                    item(key = "home_footer_customize", contentType = "home_footer_customize") {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 8.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { showCustomizeSheet = true },
                                modifier = Modifier.testTag("home_footer_customize")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Customize Home ($hiddenOptionalCount more)")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSearchSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSearchSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            GlobalLocalSearchSheet(
                onSearch = onSearchLocal,
                onPlayTrack = { t -> onPlayOrToggleTrack(t, tracks) },
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onOpenCollection = onOpenCollectionDetail,
                onDismiss = { showSearchSheet = false }
            )
        }
    }

    if (showCustomizeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCustomizeSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CustomizeHomeSheet(
                settings = settings,
                onToggleSection = onToggleHomeSection,
                onMoveSection = onMoveHomeSection,
                onSetCompactDensity = onSetHomeCompactDensity,
                onSetShowInsights = onSetHomeShowInsights,
                onToggleRecType = onToggleRecType,
                onRestoreDefaults = onRestoreHomeDefaults,
                onResetRecommendationPrefs = onResetRecPreferences,
                onDismiss = { showCustomizeSheet = false }
            )
        }
    }

    if (showForgottenGemsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showForgottenGemsSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ForgottenGemsSheet(
                gems = effectiveState.forgottenGems,
                onPlayTracks = { list, label ->
                    showForgottenGemsSheet = false
                    onRequestSafePlayQueue(label, "Forgotten Gems", list, 0, "Rediscover")
                },
                onSavePlaylist = onSavePlaylistFromTracks,
                onExcludeTrack = onExcludeTrack,
                onDismiss = { showForgottenGemsSheet = false }
            )
        }
    }

    if (showLocalRadioSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLocalRadioSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            LocalRadioSheet(
                tracks = tracks,
                albums = albums,
                artists = artists,
                genres = genres,
                playlists = playlists,
                onGenerateRadio = onGenerateLocalRadio,
                onPlayTracks = { list, label ->
                    showLocalRadioSheet = false
                    onRequestSafePlayQueue(label, "Offline Radio", list, 0, "Local Radio")
                },
                onSavePlaylist = onSavePlaylistFromTracks,
                onDismiss = { showLocalRadioSheet = false }
            )
        }
    }

    if (showSessionQuickMixSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSessionQuickMixSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            SessionBuilderAndQuickMixSheet(
                initialTab = sessionSheetInitialTab,
                onGenerateQuickMix = onGenerateQuickMix,
                onGenerateSession = onGenerateSession,
                onPlayTracks = { list, label ->
                    showSessionQuickMixSheet = false
                    onRequestSafePlayQueue(label, "Local Mix", list, 0, "Quick Mix")
                },
                onSavePlaylist = onSavePlaylistFromTracks,
                onDismiss = { showSessionQuickMixSheet = false }
            )
        }
    }

    if (showMusicDnaSheet && effectiveState.musicDna != null) {
        val dna = effectiveState.musicDna
        ModalBottomSheet(
            onDismissRequest = { showMusicDnaSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            MusicDnaDetailSheet(
                dna = dna,
                onPlayTopTracks = {
                    if (dna.topTracks.isNotEmpty()) {
                        showMusicDnaSheet = false
                        onRequestSafePlayQueue("Most Played", dna.reportingPeriodLabel, dna.topTracks, 0, "Listening Stats")
                    }
                },
                onDisableInsights = { onSetHomeShowInsights(false) },
                onClearHistory = onClearListeningHistory,
                onDismiss = { showMusicDnaSheet = false }
            )
        }
    }

    whyThisCard?.let { card ->
        WhyThisDialog(
            card = card,
            onHideCard = { onDismissRecCard(card.id) },
            onExcludeLeadArtist = {
                card.tracks.firstOrNull()?.artist?.let(onExcludeArtist)
            },
            onDisableType = { onToggleRecType(card.kind.typeKey) },
            onDismiss = { whyThisCard = null }
        )
    }
}

@Composable
private fun HomeContinueHeroCard(
    candidate: ContinueListeningCandidate,
    tracks: List<TrackEntity>,
    playbackState: PlayerPlaybackState,
    progressFlow: StateFlow<PlaybackProgress>?,
    onResumeContinueListening: () -> Unit,
    onPlayQueue: (List<TrackEntity>, Int) -> Unit,
    onSkipNext: () -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onOpenNowPlaying: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCurrentCandidate = playbackState.currentTrack?.id == candidate.track.id
    val activeTrack = if (isCurrentCandidate) {
        playbackState.currentTrack ?: candidate.track
    } else {
        candidate.track
    }
    val isPlaying = isCurrentCandidate && playbackState.isPlaying

    Surface(
        shape = VelvetShapes.card,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(VelvetShapes.card)
            .clickable(role = Role.Button, onClick = onOpenNowPlaying)
            .testTag("discover_hero_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                AlbumArtwork(
                    artworkKey = activeTrack.artworkKey,
                    contentDescription = activeTrack.title,
                    modifier = Modifier.size(64.dp),
                    shape = VelvetShapes.artworkSmall,
                    targetSizePx = 192,
                    animateTransition = false
                )

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    HeroEyebrowLeaf(
                        isPlaying = isPlaying,
                        isFileAvailable = candidate.isFileAvailable,
                        isCurrentCandidate = isCurrentCandidate,
                        progressFlow = progressFlow,
                        fallbackPositionMs = if (isCurrentCandidate) playbackState.positionMs else candidate.savedPositionMs
                    )
                    Text(
                        text = activeTrack.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeTrack.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = { onToggleFavorite(activeTrack) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("hero_favorite_button")
                ) {
                    Icon(
                        imageVector = if (activeTrack.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (activeTrack.isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (activeTrack.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (candidate.isFileAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(
                            enabled = candidate.isFileAvailable,
                            role = Role.Button,
                            onClick = onResumeContinueListening
                        )
                        .testTag("hero_play_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = if (candidate.isFileAvailable) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (playbackState.currentTrack != null) {
                            onSkipNext()
                        } else {
                            val q = candidate.queueTracks.ifEmpty { tracks }
                            if (q.isNotEmpty()) {
                                val idx = q.indexOfFirst { it.id == activeTrack.id }.coerceAtLeast(0)
                                onPlayQueue(q, (idx + 1) % q.size)
                            }
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("hero_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = "Next track",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            HeroProgressLeaf(
                isCurrentCandidate = isCurrentCandidate,
                isPlaying = isPlaying,
                trackDurationMs = activeTrack.durationMs,
                playbackDurationMs = if (isCurrentCandidate) playbackState.durationMs else activeTrack.durationMs,
                fallbackPositionMs = if (isCurrentCandidate) playbackState.positionMs else candidate.savedPositionMs,
                progressFlow = progressFlow
            )
        }
    }
}

@Composable
private fun HeroEyebrowLeaf(
    isPlaying: Boolean,
    isFileAvailable: Boolean,
    isCurrentCandidate: Boolean,
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackPositionMs: Long
) {
    val livePos = if (isCurrentCandidate) {
        progressFlow?.collectAsStateWithLifecycle()?.value?.positionMs
    } else {
        null
    }
    val positionMs = (livePos ?: fallbackPositionMs).coerceAtLeast(0L)
    val eyebrow = when {
        isPlaying -> "Now Playing"
        !isFileAvailable -> "File unavailable"
        positionMs > 0L -> "Continue Listening"
        else -> "Up Next"
    }
    Text(
        text = eyebrow,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = if (!isFileAvailable) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun HeroProgressLeaf(
    isCurrentCandidate: Boolean,
    isPlaying: Boolean,
    trackDurationMs: Long,
    playbackDurationMs: Long,
    fallbackPositionMs: Long,
    progressFlow: StateFlow<PlaybackProgress>?
) {
    val liveProgress = if (isCurrentCandidate) {
        progressFlow?.collectAsStateWithLifecycle()?.value
    } else {
        null
    }
    val durationMs = (liveProgress?.durationMs?.takeIf { it > 0L } ?: playbackDurationMs)
        .coerceAtLeast(trackDurationMs.coerceAtLeast(1L))
    val positionMs = (liveProgress?.positionMs ?: fallbackPositionMs)
        .coerceIn(0L, durationMs)
    if (positionMs <= 0L) return
    val progress = (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    VelvetWavyLinearProgress(
        progress = { progress },
        color = MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
        isPlaying = isPlaying,
        height = 4.dp,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun HomeSleepTimerChip(
    progressFlow: StateFlow<PlaybackProgress>?,
    fallbackRemainingMs: Long,
    fallbackEndOfTrack: Boolean,
    onClick: () -> Unit
) {
    val live = progressFlow?.collectAsStateWithLifecycle()?.value
    val remMs = live?.sleepTimerRemainingMs ?: fallbackRemainingMs
    val endOfTrack = live?.sleepAtEndOfTrack ?: fallbackEndOfTrack
    if (remMs <= 0L && !endOfTrack) return
    AssistChip(
        onClick = onClick,
        leadingIcon = { Icon(Icons.Filled.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp)) },
        label = {
            Text(
                if (endOfTrack) "Sleep timer: End of track"
                else "Sleep timer: ${formatDuration(remMs)}"
            )
        }
    )
}

private fun buildFallbackHomeState(
    tracks: List<TrackEntity>,
    recentlyPlayed: List<TrackEntity>,
    mixes: List<RecommendationMix>,
    playbackState: PlayerPlaybackState,
    settings: UserSettings
): HomeDashboardState {
    if (tracks.isEmpty()) {
        return HomeDashboardState(stage = PersonalizationStage.STAGE_A_EMPTY)
    }
    val heroTrack = playbackState.currentTrack ?: tracks.first()
    val heroDuration = heroTrack.durationMs.coerceAtLeast(1L)
    val continueCandidate = ContinueListeningCandidate(
        kind = ContinueListeningKind.ACTIVE_QUEUE,
        track = heroTrack,
        contextLabel = if (playbackState.currentTrack != null) "Now in Queue" else "Ready to play",
        progressFraction = (playbackState.positionMs.toFloat() / heroDuration).coerceIn(0f, 1f),
        savedPositionMs = playbackState.positionMs,
        isFileAvailable = true,
        queueCount = playbackState.queue.size.coerceAtLeast(1),
        queueTracks = playbackState.queue.ifEmpty { tracks }
    )
    val cards = mixes.take(3).map { mix ->
        HomeDiscoveryCard(
            id = mix.id,
            kind = DiscoveryExperienceKind.QUICK_MIX,
            title = mix.title,
            subtitle = mix.subtitle,
            explanation = mix.subtitle,
            tracks = mix.tracks,
            totalDurationMs = mix.tracks.sumOf { it.durationMs },
            artworkKeys = mix.tracks.mapNotNull { it.artworkKey.takeIf(String::isNotBlank) }.distinct().take(4)
        )
    }
    val hidden = settings.hiddenHomeSections.toSet()
    val visibleSections = HomeSectionId.entries.filterNot { it in hidden }
    return HomeDashboardState(
        stage = PersonalizationStage.STAGE_C_SOME_HISTORY,
        totalTrackCount = tracks.size,
        playableTrackCount = tracks.size,
        losslessCount = tracks.count { it.isLossless },
        visibleSectionsInOrder = visibleSections,
        continueListening = continueCandidate,
        discoveryCards = cards,
        recentlyPlayed = recentlyPlayed,
        recentlyAdded = tracks.take(25),
        collectionsPreview = listOfNotNull(
            tracks.filter { it.isFavorite }.takeIf { it.isNotEmpty() }?.let { favs ->
                HomeCollectionPreviewItem("favs", "Favorites", "${favs.size} liked tracks", favs.first().artworkKey, favs, true)
            }
        )
    )
}
