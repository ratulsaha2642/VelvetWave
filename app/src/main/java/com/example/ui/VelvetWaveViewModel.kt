package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.view.View
import androidx.compose.ui.graphics.toArgb
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.VelvetWaveApp
import com.example.data.VelvetLibraryBackup
import com.example.data.local.EqPresetEntity
import com.example.data.local.LyricLineEntity
import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.AudioOutputDeviceInfo
import com.example.data.model.EqualizerState
import com.example.data.model.FolderSummary
import com.example.data.model.GenreSummary
import com.example.data.model.LibrarySortOption
import com.example.data.model.LibraryStatsSummary
import com.example.data.model.LyricCardStyle
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.PlaylistWithItems
import com.example.data.model.RecommendationMix
import com.example.data.model.SignalPathInfo
import com.example.data.model.SmartPlaylistResolved
import com.example.data.model.ThemeMode
import com.example.domain.AlbumPaletteExtractor
import com.example.domain.DeviceMusicScanner
import com.example.domain.DevicePerformanceProfile
import com.example.domain.MediaStoreLibraryObserver
import com.example.domain.MetadataExtractor
import com.example.domain.PlaylistCodec
import com.example.domain.RecommendationEngine
import com.example.home.FileAvailabilityChecker
import com.example.home.HomeDashboardState
import com.example.home.HomeQuickActionId
import com.example.home.HomeSectionId
import com.example.home.IntelligentHomeEngine
import com.example.home.LocalRadioConfig
import com.example.home.LocalRadioResult
import com.example.home.LocalSearchResults
import com.example.home.PendingQueueConfirmation
import com.example.home.QuickMixConfig
import com.example.home.SessionBuilderConfig
import com.example.home.SessionBuilderResult
import com.example.library.AlbumSortOption
import com.example.library.ArtistSortOption
import com.example.library.CollectionLayoutMode
import com.example.library.FolderSortOption
import com.example.library.GenreSortOption
import com.example.library.LibraryGroupingEngine
import com.example.library.PlaylistSortOption
import com.example.library.SongsLayoutMode
import com.example.player.DeviceProfileMatcher
import com.example.player.ParametricEqResampler
import com.example.player.ReplayGainScanState
import com.example.player.ReplayGainScanner
import com.example.settings.AppStartBehavior
import com.example.settings.ReplayGainMode
import com.example.settings.RestoreStrategy
import com.example.settings.ScanHistoryRecord
import com.example.settings.SettingsCategoryId
import com.example.settings.SettingsExportBundle
import com.example.settings.StorageAndDiagnosticsManager
import com.example.settings.StorageUsageBreakdown
import com.example.settings.UserSettings
import com.example.social.LyricCardRenderer
import com.example.ui.theme.AlbumAccentPalette
import com.example.widget.VelvetPlayerWidgetProvider
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID

data class LyricCardDraft(
    val track: TrackEntity,
    val excerpt: String,
    val note: String = "",
    val style: LyricCardStyle = LyricCardStyle.OBSIDIAN_VINYL,
    val accentArgb: Int? = null,
    val backdropArgb: Int? = null
)

data class CollectionDetailState(
    val title: String,
    val subtitle: String,
    val artworkKey: String,
    val tracks: List<TrackEntity>
)

class VelvetWaveViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VelvetWaveApp
    val performanceProfile: DevicePerformanceProfile = app.performanceProfile
    private val repository = app.musicRepository
    private val prefs = app.preferencesRepository
    private val playback = app.playbackController
    private val effects = app.audioEffectsManager
    private val deviceMonitor = app.audioDeviceMonitor
    private val lyricsEngine = app.lyricsDiscoveryEngine
    val lyricsProviders: List<com.example.lyrics.LyricsProviderDescriptor> =
        lyricsEngine.providerRegistry.allDescriptors()
    val haptics = app.hapticEngine

    private val _snackbarEvents = Channel<String>(Channel.BUFFERED)
    val snackbarEvents = _snackbarEvents.receiveAsFlow()

    private val _lyricCardDraft = MutableStateFlow<LyricCardDraft?>(null)
    val lyricCardDraft: StateFlow<LyricCardDraft?> = _lyricCardDraft.asStateFlow()

    private val _editingTrackTags = MutableStateFlow<TrackEntity?>(null)
    val editingTrackTags: StateFlow<TrackEntity?> = _editingTrackTags.asStateFlow()

    private val _collectionDetail = MutableStateFlow<CollectionDetailState?>(null)

    private val _albumPalette = MutableStateFlow(AlbumAccentPalette())
    val albumPalette: StateFlow<AlbumAccentPalette> = _albumPalette.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(DeviceMusicScanner.hasAudioPermission(app))
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _settingsLoaded = MutableStateFlow(false)
    val settingsLoaded: StateFlow<Boolean> = _settingsLoaded.asStateFlow()

    private val _tracksLoaded = MutableStateFlow(false)
    val tracksLoaded: StateFlow<Boolean> = _tracksLoaded.asStateFlow()

    val startupQueueRestored: StateFlow<Boolean> = playback.startupQueueRestored

    private val _storageBreakdown = MutableStateFlow(StorageUsageBreakdown())
    val storageBreakdown: StateFlow<StorageUsageBreakdown> = _storageBreakdown.asStateFlow()

    private val _pendingSettingsImport = MutableStateFlow<Pair<SettingsExportBundle, Boolean>?>(null)
    val pendingSettingsImport: StateFlow<Pair<SettingsExportBundle, Boolean>?> = _pendingSettingsImport.asStateFlow()

    private val _pendingBackupPreview = MutableStateFlow<VelvetLibraryBackup?>(null)
    val pendingBackupPreview: StateFlow<VelvetLibraryBackup?> = _pendingBackupPreview.asStateFlow()

    private val _unavailableTrackIds = MutableStateFlow<Set<String>>(emptySet())
    val unavailableTrackIds: StateFlow<Set<String>> = _unavailableTrackIds.asStateFlow()

    private val _homeRefreshSeed = MutableStateFlow(0)

    private val _pendingQueueConfirmation = MutableStateFlow<PendingQueueConfirmation?>(null)
    val pendingQueueConfirmation: StateFlow<PendingQueueConfirmation?> = _pendingQueueConfirmation.asStateFlow()

    private val vmExceptionHandler = CoroutineExceptionHandler { _, err ->
        StorageAndDiagnosticsManager.logEvent(
            settings.value.debugLogLevel,
            "ViewModel",
            "Recovered coroutine failure: ${err.localizedMessage ?: err.javaClass.simpleName}"
        )
    }

    private fun launchSafe(block: suspend CoroutineScope.() -> Unit): Job =
        viewModelScope.launch(vmExceptionHandler, block = block)

    val settings: StateFlow<UserSettings> = prefs.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val scanHistory: StateFlow<List<ScanHistoryRecord>> = prefs.scanHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tracks: StateFlow<List<TrackEntity>> = repository.tracksFlow
        .onEach { _tracksLoaded.value = true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val collectionDetail: StateFlow<CollectionDetailState?> = combine(_collectionDetail, tracks) { detail, allTracks ->
        if (detail == null) return@combine null
        val byId = allTracks.associateBy { it.id }
        detail.copy(tracks = detail.tracks.map { byId[it.id] ?: it })
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val songSortFlow = settings
        .map { it.sortOption to it.sortAscending }
        .distinctUntilChanged()

    val sortedTracks: StateFlow<List<TrackEntity>> = combine(tracks, songSortFlow) { list, (sortOption, sortAscending) ->
        val comparator = when (sortOption) {
            LibrarySortOption.ADDED_DESC -> compareBy<TrackEntity> { it.addedAt }
            LibrarySortOption.TITLE_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            LibrarySortOption.ARTIST_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist }
            LibrarySortOption.ALBUM_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            LibrarySortOption.YEAR_DESC -> compareBy { it.releaseYear }
            LibrarySortOption.DURATION_DESC -> compareBy { it.durationMs }
            LibrarySortOption.PLAY_COUNT_DESC -> compareBy { it.playCount }
            LibrarySortOption.RATING_DESC -> compareBy<TrackEntity> { it.rating }.thenBy { it.isFavorite }
        }
        list.sortedWith(if (sortAscending) comparator else comparator.reversed())
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playlists: StateFlow<List<PlaylistWithItems>> = repository.playlistsFlow
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val smartPlaylists: StateFlow<List<SmartPlaylistResolved>> = combine(
        repository.smartPlaylistsFlow,
        tracks
    ) { rules, allTracks ->
        rules.map { rule ->
            SmartPlaylistResolved(
                definition = rule,
                tracks = PlaylistCodec.evaluateSmartPlaylist(rule, allTracks)
            )
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val eqPresets: StateFlow<List<EqPresetEntity>> = repository.eqPresetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playbackState: StateFlow<PlayerPlaybackState> = playback.state

    val playbackProgress: StateFlow<PlaybackProgress> = playback.progressFlow

    val equalizerState: StateFlow<EqualizerState> = effects.state

    val outputDevices: StateFlow<List<AudioOutputDeviceInfo>> = deviceMonitor.devices

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentTrackBookmarks: StateFlow<List<TrackBookmarkEntity>> = playbackState
        .map { it.currentTrack?.id }
        .distinctUntilChanged()
        .flatMapLatest { trackId ->
            if (trackId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeBookmarksForTrack(trackId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _replayGainScanState = MutableStateFlow(ReplayGainScanState())
    val replayGainScanState: StateFlow<ReplayGainScanState> = _replayGainScanState.asStateFlow()
    private var replayGainScanJob: Job? = null

    val personalizedMixes: StateFlow<List<RecommendationMix>> = combine(
        tracks,
        repository.eventsFlow
    ) { allTracks, events ->
        RecommendationEngine.buildPersonalizedMixes(allTracks, events)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyPlayedTracks: StateFlow<List<TrackEntity>> = tracks.map { list ->
        list.filter { it.lastPlayedAt > 0L }
            .sortedByDescending { it.lastPlayedAt }
            .take(15)
    }.distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val libraryStats: StateFlow<LibraryStatsSummary> = combine(
        tracks,
        repository.eventsFlow
    ) { allTracks, events ->
        RecommendationEngine.computeLibraryStats(allTracks, events)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryStatsSummary())

    private val albumSortFlow = settings
        .map { it.albumSortOptionName to it.albumSortAscending }
        .distinctUntilChanged()

    val albums: StateFlow<List<AlbumSummary>> = combine(tracks, albumSortFlow) { list, (sortName, ascending) ->
        val sortOpt = runCatching { AlbumSortOption.valueOf(sortName) }
            .getOrDefault(AlbumSortOption.TITLE_ASC)
        LibraryGroupingEngine.buildAlbums(list, sortOpt, ascending)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val artistSortFlow = settings
        .map { it.artistSortOptionName to it.artistSortAscending }
        .distinctUntilChanged()

    val artists: StateFlow<List<ArtistSummary>> = combine(tracks, artistSortFlow) { list, (sortName, ascending) ->
        val sortOpt = runCatching { ArtistSortOption.valueOf(sortName) }
            .getOrDefault(ArtistSortOption.NAME_ASC)
        LibraryGroupingEngine.buildArtists(list, sortOpt, ascending)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val genreSortFlow = settings
        .map { it.genreSortOptionName to it.genreSortAscending }
        .distinctUntilChanged()

    val genres: StateFlow<List<GenreSummary>> = combine(tracks, genreSortFlow) { list, (sortName, ascending) ->
        val sortOpt = runCatching { GenreSortOption.valueOf(sortName) }
            .getOrDefault(GenreSortOption.TRACK_COUNT_DESC)
        LibraryGroupingEngine.buildGenres(list, sortOpt, ascending)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val folderSortFlow = settings
        .map { it.folderSortOptionName to it.folderSortAscending }
        .distinctUntilChanged()

    val folders: StateFlow<List<FolderSummary>> = combine(tracks, folderSortFlow) { list, (sortName, ascending) ->
        val sortOpt = runCatching { FolderSortOption.valueOf(sortName) }
            .getOrDefault(FolderSortOption.NAME_ASC)
        LibraryGroupingEngine.buildFolders(list, sortOpt, ascending)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeLyrics: StateFlow<List<LyricLineEntity>> = playbackState
        .map { it.currentTrack?.id }
        .distinctUntilChanged()
        .flatMapLatest { trackId ->
            if (trackId == null) flowOf(emptyList())
            else repository.observeLyricsForTrack(trackId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _lyricsState = MutableStateFlow<com.example.lyrics.LyricsLoadState>(com.example.lyrics.LyricsLoadState.Idle)
    val lyricsState: StateFlow<com.example.lyrics.LyricsLoadState> = _lyricsState.asStateFlow()

    private val _lyricsSearchResults = MutableStateFlow<List<com.example.lyrics.LyricsCandidate>>(emptyList())
    val lyricsSearchResults: StateFlow<List<com.example.lyrics.LyricsCandidate>> = _lyricsSearchResults.asStateFlow()

    private val _isSearchingLyrics = MutableStateFlow(false)
    val isSearchingLyrics: StateFlow<Boolean> = _isSearchingLyrics.asStateFlow()

    private var lyricsDiscoveryJob: Job? = null

    private data class SignalPathPlaybackKey(
        val track: TrackEntity?,
        val audioSessionId: Int,
        val outputDeviceLabel: String,
        val outputDeviceKey: String,
        val outputRouteKey: String,
        val replayGainMode: ReplayGainMode,
        val replayGainAppliedDb: Float,
        val replayGainActive: Boolean
    )

    private val signalPathPlaybackKeyFlow = playbackState
        .map { pb ->
            SignalPathPlaybackKey(
                track = pb.currentTrack,
                audioSessionId = pb.audioSessionId,
                outputDeviceLabel = pb.outputDeviceLabel,
                outputDeviceKey = pb.outputDeviceKey,
                outputRouteKey = pb.outputRouteKey,
                replayGainMode = pb.replayGainMode,
                replayGainAppliedDb = pb.replayGainAppliedDb,
                replayGainActive = pb.replayGainActive
            )
        }
        .distinctUntilChanged()

    private val signalPathAudioSettingsFlow = settings
        .map { s -> Triple(s.ecoHiFiMode, s.autoSwitchDeviceProfiles, s.deviceProfiles) }
        .distinctUntilChanged()

    val signalPathInfo: StateFlow<SignalPathInfo?> = combine(
        signalPathPlaybackKeyFlow,
        equalizerState.map { it.enabled }.distinctUntilChanged(),
        signalPathAudioSettingsFlow,
        app.audioEffectsManager.liveAudioFormat
    ) { pbKey, eqEnabled, (ecoHiFiMode, autoSwitchProfiles, deviceProfiles), liveFmt ->
        val track = pbKey.track ?: return@combine null
        val audioSessionId = pbKey.audioSessionId
        val outputDeviceLabel = pbKey.outputDeviceLabel
        val outputDeviceKey = pbKey.outputDeviceKey
        val outputRouteKey = pbKey.outputRouteKey
        val rgMode = pbKey.replayGainMode
        val rgAppliedDb = pbKey.replayGainAppliedDb
        val rgActive = pbKey.replayGainActive

        val matchesLive = liveFmt != null && liveFmt.mediaId == track.id
        val effectiveCodec = if (matchesLive && liveFmt.codec.isNotBlank() && liveFmt.codec != "AUDIO") {
            liveFmt.codec
        } else {
            track.codec
        }
        val effectiveSampleRate = if (matchesLive && liveFmt.sampleRateHz > 0) {
            liveFmt.sampleRateHz
        } else {
            track.sampleRateHz
        }
        val effectiveBitDepth = when {
            track.bitDepth > 0 -> track.bitDepth
            matchesLive && liveFmt.bitDepth > 0 && com.example.domain.AudioCodecCatalog.isLosslessCodec(effectiveCodec) -> liveFmt.bitDepth
            else -> 0
        }
        val effectiveBitrate = if (track.bitrateKbps > 0) {
            track.bitrateKbps
        } else if (matchesLive && liveFmt.bitrateKbps > 0) {
            liveFmt.bitrateKbps
        } else {
            0
        }
        val effectiveChannels = if (matchesLive && liveFmt.channelCount > 0) {
            liveFmt.channelCount
        } else {
            track.channelCount
        }
        val effectiveLossless = com.example.domain.AudioCodecCatalog.isLosslessCodec(effectiveCodec)

        val rgStatus = when {
            ecoHiFiMode -> "Bypassed (Eco-HiFi)"
            rgMode == ReplayGainMode.OFF -> "Off"
            rgActive -> String.format(Locale.US, "%+.1f dB (%s)", rgAppliedDb, rgMode.label)
            else -> "0.0 dB (Untagged • ${rgMode.label})"
        }
        val resolvedProfile = DeviceProfileMatcher.resolveProfile(
            profiles = deviceProfiles,
            activeDeviceKey = outputDeviceKey,
            activeDeviceLabel = outputDeviceLabel,
            activeRouteKey = outputRouteKey
        )
        val profileStatus = when {
            ecoHiFiMode -> "Bypassed (Eco-HiFi)"
            !autoSwitchProfiles -> "Manual"
            resolvedProfile == null -> outputDeviceLabel
            resolvedProfile.matchedSpecifically -> "Named • ${resolvedProfile.profile.routeLabel}"
            else -> "Route • ${resolvedProfile.profile.routeLabel}"
        }

        SignalPathInfo(
            sourceLabel = if (track.isBundled) "Bundled Reference" else "Local Device Audio",
            codec = effectiveCodec,
            sampleRateHz = effectiveSampleRate,
            bitDepth = effectiveBitDepth,
            bitrateKbps = effectiveBitrate,
            isLossless = effectiveLossless,
            dspActive = eqEnabled && !ecoHiFiMode,
            offloadActive = ecoHiFiMode,
            audioSessionId = audioSessionId,
            outputDeviceLabel = outputDeviceLabel,
            channelCount = effectiveChannels,
            fileSizeBytes = track.fileSizeBytes,
            replayGainStatusLabel = rgStatus,
            replayGainAppliedDb = rgAppliedDb,
            deviceProfileLabel = profileStatus,
            decoderMimeType = if (matchesLive) liveFmt.sampleMimeType else "",
            isLiveFormatDetected = matchesLive
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Quantize position to 5s buckets so Home dashboard doesn't rebuild every 150-450ms playback tick
    private val homePlaybackStateFlow = playbackState
        .map { pb ->
            pb.copy(
                positionMs = (pb.positionMs / 5_000L) * 5_000L,
                sleepTimerRemainingMs = 0L,
                volume = 0f
            )
        }
        .distinctUntilChanged()

    // Isolate Home-relevant settings so EQ, volume, speed, sort, or minor theme tweaks never rebuild HomeDashboardState
    private val homeSettingsFlow = settings
        .map { s ->
            UserSettings(
                statsTrackingEnabled = s.statsTrackingEnabled,
                rememberPlaybackPosition = s.rememberPlaybackPosition,
                lastPlayedTrackId = s.lastPlayedTrackId,
                lastPositionMs = (s.lastPositionMs / 15_000L) * 15_000L,
                homeSectionOrder = s.homeSectionOrder,
                hiddenHomeSections = s.hiddenHomeSections,
                homeCompactDensity = s.homeCompactDensity,
                homeShowInsights = s.homeShowInsights,
                homeQuickActionsOrder = s.homeQuickActionsOrder,
                disabledRecommendationTypes = s.disabledRecommendationTypes,
                dismissedRecommendationIds = s.dismissedRecommendationIds,
                excludedTrackIds = s.excludedTrackIds,
                excludedArtists = s.excludedArtists,
                excludedAlbums = s.excludedAlbums,
                excludedGenres = s.excludedGenres,
                completedAlbumKeys = s.completedAlbumKeys
            )
        }
        .distinctUntilChanged()

    private data class HomeLibrarySnapshot(
        val tracks: List<TrackEntity>,
        val events: List<com.example.data.local.ListeningEventEntity>,
        val albums: List<AlbumSummary>,
        val playlists: List<PlaylistWithItems>,
        val smartPlaylists: List<SmartPlaylistResolved>
    )

    private data class HomeContextSnapshot(
        val playbackState: PlayerPlaybackState,
        val settings: UserSettings,
        val unavailableTrackIds: Set<String>,
        val refreshSeed: Int
    )

    private val homeLibrarySnapshotFlow = combine(
        tracks,
        repository.eventsFlow,
        albums,
        playlists,
        smartPlaylists
    ) { allTracks, events, albumList, playlistList, smartList ->
        HomeLibrarySnapshot(allTracks, events, albumList, playlistList, smartList)
    }

    private val homeContextSnapshotFlow = combine(
        homePlaybackStateFlow,
        homeSettingsFlow,
        unavailableTrackIds,
        _homeRefreshSeed
    ) { pb, s, unavail, seed ->
        HomeContextSnapshot(pb, s, unavail, seed)
    }

    val homeDashboardState: StateFlow<HomeDashboardState> = combine(
        homeLibrarySnapshotFlow,
        homeContextSnapshotFlow
    ) { lib, ctx ->
        IntelligentHomeEngine.buildDashboardState(
            tracks = lib.tracks,
            events = lib.events,
            albums = lib.albums,
            playlists = lib.playlists,
            smartPlaylists = lib.smartPlaylists,
            playbackState = ctx.playbackState,
            settings = ctx.settings,
            unavailableTrackIds = ctx.unavailableTrackIds,
            refreshSeed = ctx.refreshSeed
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeDashboardState())

    val isSystemPowerSaver: Boolean
        get() = runCatching {
            val pm = app.getSystemService(PowerManager::class.java)
            pm?.isPowerSaveMode == true
        }.getOrDefault(false)

    private var storageStatsJob: Job? = null
    private var artworkBackfillJob: Job? = null

    @Volatile
    private var lastDeltaCheckWallMs: Long = 0L

    @Volatile
    private var isDeltaChecking: Boolean = false

    @Volatile
    private var hasCompletedInitialStartup: Boolean = false

    private val mediaStoreObserver: MediaStoreLibraryObserver = MediaStoreLibraryObserver(
        context = app,
        scope = viewModelScope,
        debounceMs = 1_500L,
        onLibraryChanged = {
            if (_isScanning.value || isDeltaChecking) return@MediaStoreLibraryObserver
            launchSafe {
                val cur = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
                if (cur.automaticScanning && cur.backgroundScanning) {
                    runIncrementalMediaStoreDeltaCheck(
                        silent = true,
                        notifyOnAdditions = true,
                        settingsOverride = cur
                    )
                }
            }
        }
    )

    init {
        lastDeltaCheckWallMs = System.currentTimeMillis()
        viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            try {
                val initial = runCatching { prefs.settingsFlow.first() }.getOrDefault(UserSettings())
                _settingsLoaded.value = true
                val existing = runCatching { repository.tracksFlow.first() }.getOrDefault(emptyList())
                _tracksLoaded.value = true

                val bands = initial.customBandLevelsCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
                if (bands.isNotEmpty()) {
                    runCatching {
                        effects.applyPreset(
                            presetId = initial.activeEqPresetId,
                            bandLevelsMb = bands,
                            bassBoostStrength = initial.bassBoostStrength,
                            virtualizerStrength = initial.virtualizerStrength,
                            preampDb = initial.preampDb,
                            loudnessGainMb = initial.loudnessGainMb
                        )
                    }
                }
                runCatching {
                    effects.hydrateTenBandState(
                        enabled = initial.eqFine10BandMode,
                        tenBandLevelsMb = ParametricEqResampler.parseTenBandCsv(initial.eqTenBandLevelsCsv),
                        parametricQ = initial.eqParametricQ
                    )
                }

                if (existing.isEmpty()) {
                    playback.markStartupQueueRestoredIfSkipped()
                } else {
                    val connectDelay = if (initial.startBehavior == AppStartBehavior.NOW_PLAYING) 0L
                    else performanceProfile.deferStartupConnectMs
                    if (connectDelay > 0L) delay(connectDelay)
                    withContext(Dispatchers.Main.immediate) {
                        playback.connect()
                    }
                }

                runCatching { repository.ensureSeeded() }

                val syncedFolders = syncPersistedFolderUris(initial)
                val permGranted = DeviceMusicScanner.hasAudioPermission(app)
                _hasAudioPermission.value = permGranted

                if (initial.scanAtStartup && (permGranted || syncedFolders.isNotEmpty())) {
                    if (performanceProfile.deferStartupScanMs > 0L) {
                        delay(performanceProfile.deferStartupScanMs)
                    }
                    val resolvedSettings = initial.copy(savedFolderUrisCsv = syncedFolders.joinToString("|"))
                    val hasExistingMsTracks = existing.any { it.id.startsWith("ms_") }
                    if (permGranted && initial.incrementalScanning && hasExistingMsTracks) {
                        runIncrementalMediaStoreDeltaCheck(
                            silent = true,
                            notifyOnAdditions = false,
                            settingsOverride = resolvedSettings
                        )
                        if (syncedFolders.isNotEmpty()) {
                            runSafFoldersScan(saved = syncedFolders, curSettings = resolvedSettings, silent = true)
                        }
                    } else {
                        scanLibrarySourcesInternal(
                            silent = true,
                            curSettings = resolvedSettings
                        )
                    }
                } else if (existing.isNotEmpty() && permGranted) {
                    scheduleArtworkBackfill(existing)
                }
            } finally {
                lastDeltaCheckWallMs = System.currentTimeMillis()
                hasCompletedInitialStartup = true
            }
        }

        launchSafe {
            combine(
                _hasAudioPermission,
                settings.map { it.automaticScanning && it.backgroundScanning }.distinctUntilChanged()
            ) { granted, autoWatchEnabled ->
                granted && autoWatchEnabled
            }
                .distinctUntilChanged()
                .collect { shouldWatch ->
                    if (shouldWatch) {
                        mediaStoreObserver.start()
                    } else {
                        mediaStoreObserver.stop()
                    }
                }
        }

        launchSafe {
            playback.errors.collect { err -> emitMessage(err) }
        }

        launchSafe {
            settings
                .map { Triple(it.hapticsEnabled, it.hapticIntensity, it.eqEnabled && !it.ecoHiFiMode) }
                .distinctUntilChanged()
                .collect { (hapEnabled, hapIntensity, dspEnabled) ->
                    haptics.enabled = hapEnabled
                    haptics.intensity = hapIntensity
                    effects.setEnabled(dspEnabled)
                }
        }

        launchSafe {
            playbackState
                .map { it.currentTrack?.artworkKey }
                .distinctUntilChanged()
                .collect { key ->
                    _albumPalette.value = if (key != null) {
                        runCatching { AlbumPaletteExtractor.extractPalette(app, key) }
                            .getOrDefault(AlbumAccentPalette())
                    } else {
                        AlbumAccentPalette()
                    }
                }
        }

        launchSafe {
            playbackState
                .map { it.currentTrack?.id }
                .distinctUntilChanged()
                .collect { trackId ->
                    val currentTrack = playbackState.value.currentTrack
                    if (trackId == null || currentTrack == null) {
                        lyricsDiscoveryJob?.cancel()
                        _lyricsState.value = com.example.lyrics.LyricsLoadState.Idle
                        return@collect
                    }
                    val curSettings = settings.value
                    if (curSettings.lyricsAutoFetchOnPlay) {
                        discoverLyricsForTrack(currentTrack, forceRefreshOnline = false)
                    } else {
                        val cached = withContext(Dispatchers.IO) { lyricsEngine.cacheStore.getCached(trackId) }
                        if (cached != null) {
                            _lyricsState.value = com.example.lyrics.LyricsLoadState.Ready(cached)
                        } else {
                            _lyricsState.value = com.example.lyrics.LyricsLoadState.Idle
                        }
                    }
                }
        }

        @OptIn(FlowPreview::class)
        launchSafe {
            var isFirstPass = true
            tracks
                .distinctUntilChanged { old, new -> sameTrackIdsAndUris(old, new) }
                .flowOn(Dispatchers.Default)
                .debounce(if (performanceProfile.isLowEnd) 900L else 450L)
                .collect { currentTracks ->
                    if (currentTracks.isEmpty()) {
                        _unavailableTrackIds.value = emptySet()
                        isFirstPass = false
                        return@collect
                    }
                    if (isFirstPass) {
                        isFirstPass = false
                        delay(if (performanceProfile.isLowEnd) 2_000L else 1_100L)
                    }
                    val missing = withContext(Dispatchers.IO) {
                        runCatching { FileAvailabilityChecker.findUnavailableTrackIds(app, currentTracks) }
                            .getOrDefault(emptySet())
                    }
                    _unavailableTrackIds.value = missing
                }
        }
    }

    private fun sameTrackIdsAndUris(old: List<TrackEntity>, new: List<TrackEntity>): Boolean {
        if (old === new) return true
        if (old.size != new.size) return false
        for (i in old.indices) {
            if (old[i].id != new[i].id || old[i].audioUri != new[i].audioUri) {
                return false
            }
        }
        return true
    }

    private suspend fun syncPersistedFolderUris(currentSettings: UserSettings? = null): List<String> {
        val baseSettings = currentSettings ?: runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
        val existing = baseSettings.savedFolderUris()
        val persistedTrees = DeviceMusicScanner.getPersistedFolderUris(app)
            .filter { uri -> runCatching { DocumentsContract.isTreeUri(uri) }.getOrDefault(false) }
            .map { it.toString() }
        val newlyDiscovered = persistedTrees.filterNot { it in existing }
        for (uriStr in newlyDiscovered) {
            runCatching { prefs.addSavedFolderUri(uriStr) }
        }
        return (existing + newlyDiscovered).distinct()
    }

    fun setNowPlayingExpanded(expanded: Boolean) {
        playback.setNowPlayingExpanded(expanded)
    }

    fun onUiLifecycleChanged(visible: Boolean) {
        playback.setUiVisibility(visible)
        if (visible) {
            if (hasCompletedInitialStartup) {
                deviceMonitor.refreshAsync()
            }
            refreshAudioAccessAndScanIfNeeded()
            val now = System.currentTimeMillis()
            if (hasCompletedInitialStartup &&
                !_isScanning.value &&
                !isDeltaChecking &&
                DeviceMusicScanner.hasAudioPermission(app) &&
                now - lastDeltaCheckWallMs >= 10_000L
            ) {
                launchSafe {
                    val cur = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
                    if (cur.automaticScanning) {
                        runIncrementalMediaStoreDeltaCheck(
                            silent = true,
                            notifyOnAdditions = true,
                            settingsOverride = cur
                        )
                    }
                }
            }
        }
    }

    fun refreshAudioAccessAndScanIfNeeded() {
        val prevGranted = _hasAudioPermission.value
        val nowGranted = DeviceMusicScanner.hasAudioPermission(app)
        _hasAudioPermission.value = nowGranted
        if (!prevGranted && nowGranted && !_isScanning.value) {
            mediaStoreObserver.start()
            launchSafe {
                val cur = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
                if (cur.scanAtStartup || tracks.value.isEmpty()) {
                    scanDeviceAudioInternal(silent = false)
                }
            }
        }
    }

    fun onAudioPermissionResult(granted: Boolean) {
        val effectiveGranted = granted || DeviceMusicScanner.hasAudioPermission(app)
        _hasAudioPermission.value = effectiveGranted
        if (effectiveGranted) {
            scanDeviceAudio()
        } else {
            emitMessage("Audio permission declined — enable Audio permission in App Settings, or pick a folder/files directly.")
        }
    }

    fun scanDeviceAudio() {
        launchSafe {
            val cur = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
            val saved = syncPersistedFolderUris(cur)
            if (DeviceMusicScanner.hasAudioPermission(app) || saved.isEmpty()) {
                scanDeviceAudioInternal(silent = false)
            } else {
                rescanSavedFoldersInternal(silent = false, curSettings = cur.copy(savedFolderUrisCsv = saved.joinToString("|")))
            }
        }
    }

    private suspend fun scanLibrarySourcesInternal(silent: Boolean, curSettings: UserSettings) {
        if (_isScanning.value) return
        _isScanning.value = true
        try {
            if (DeviceMusicScanner.hasAudioPermission(app)) {
                runMediaStoreScan(silent = silent, settingsOverride = curSettings)
            } else {
                _hasAudioPermission.value = false
            }
            val saved = curSettings.savedFolderUris()
            if (saved.isNotEmpty()) {
                runSafFoldersScan(saved = saved, curSettings = curSettings, silent = silent)
            }
        } finally {
            _isScanning.value = false
        }
    }

    private suspend fun scanDeviceAudioInternal(silent: Boolean) {
        val curSettings = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
        val saved = syncPersistedFolderUris(curSettings)
        val hasPerm = DeviceMusicScanner.hasAudioPermission(app)
        _hasAudioPermission.value = hasPerm
        if (!hasPerm && saved.isEmpty()) {
            return
        }
        _isScanning.value = true
        try {
            if (hasPerm) {
                runMediaStoreScan(silent = silent, settingsOverride = curSettings)
            }
            if (saved.isNotEmpty()) {
                runSafFoldersScan(saved = saved, curSettings = curSettings, silent = true)
            }
        } finally {
            _isScanning.value = false
        }
    }

    private suspend fun runMediaStoreScan(silent: Boolean, settingsOverride: UserSettings? = null) {
        if (!DeviceMusicScanner.hasAudioPermission(app)) {
            _hasAudioPermission.value = false
            return
        }
        _hasAudioPermission.value = true
        val curSettings = settingsOverride ?: runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
        val excluded = curSettings.excludedFolders()
        val excludedExts = curSettings.excludedExtensions()
        val includeHidden = curSettings.scanHiddenFolders
        val scanned = withContext(Dispatchers.IO) {
            runCatching {
                DeviceMusicScanner.scanMediaStore(
                    context = app,
                    excludedFolders = excluded,
                    excludedExtensions = excludedExts,
                    scanHiddenFolders = includeHidden
                )
            }.getOrDefault(emptyList())
        }
        runCatching { repository.upsertDeviceTracks(scanned) }
        if (scanned.isNotEmpty()) {
            scheduleArtworkBackfill(scanned)
        }
        runCatching {
            prefs.recordScanHistory(
                ScanHistoryRecord(
                    timestampMs = System.currentTimeMillis(),
                    indexedCount = scanned.size,
                    skippedCount = 0,
                    sourceLabel = "Device MediaStore",
                    note = if (excluded.isEmpty()) "Full device scan" else "${excluded.size} ${if (excluded.size == 1) "excluded folder" else "excluded folders"}"
                )
            )
        }
        StorageAndDiagnosticsManager.logEvent(curSettings.debugLogLevel, "Scan", "Indexed ${scanned.size} MediaStore tracks")
        if (!silent) {
            emitMessage(
                if (scanned.isEmpty()) "No audio files found on device"
                else "Indexed ${scanned.size} ${if (scanned.size == 1) "song" else "songs"} from device"
            )
        }
    }

    private fun scheduleArtworkBackfill(candidateTracks: List<TrackEntity>) {
        val pending = candidateTracks.filter { it.id.startsWith("ms_") && it.artworkKey.isBlank() }
        if (pending.isEmpty()) return
        artworkBackfillJob?.cancel()
        artworkBackfillJob = launchSafe {
            delay(if (performanceProfile.isLowEnd) 900L else 350L)
            val chunkSize = if (performanceProfile.isLowEnd) 6 else 12
            val chunkPauseMs = if (performanceProfile.isExtremeLow) 120L else 45L
            pending.chunked(chunkSize).forEach { batch ->
                val updates = withContext(Dispatchers.IO) {
                    runCatching { DeviceMusicScanner.extractMissingMediaStoreArtworksBatch(app, batch) }
                        .getOrDefault(emptyList())
                }
                if (updates.isNotEmpty()) {
                    runCatching { repository.updateTrackArtworks(updates) }
                }
                delay(chunkPauseMs)
            }
        }
    }

    private suspend fun runIncrementalMediaStoreDeltaCheck(
        silent: Boolean,
        notifyOnAdditions: Boolean = false,
        settingsOverride: UserSettings? = null
    ) {
        if (isDeltaChecking || _isScanning.value) return
        if (!DeviceMusicScanner.hasAudioPermission(app)) {
            _hasAudioPermission.value = false
            return
        }
        isDeltaChecking = true
        lastDeltaCheckWallMs = System.currentTimeMillis()
        try {
            val curSettings = settingsOverride ?: runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
            val existing = runCatching { repository.tracksFlow.first() }.getOrDefault(tracks.value)
            val delta = withContext(Dispatchers.IO) {
                runCatching {
                    DeviceMusicScanner.scanMediaStoreDelta(
                        context = app,
                        existingTracks = existing,
                        excludedFolders = curSettings.excludedFolders(),
                        excludedExtensions = curSettings.excludedExtensions(),
                        scanHiddenFolders = curSettings.scanHiddenFolders
                    )
                }.getOrNull()
            } ?: return

            if (!delta.querySucceeded) return

            if (delta.addedOrUpdatedTracks.isNotEmpty()) {
                runCatching { repository.upsertDeviceTracks(delta.addedOrUpdatedTracks) }
            }
            if (delta.removedTrackIds.isNotEmpty() && curSettings.incrementalScanning) {
                runCatching { repository.removeTracksFromLibrary(delta.removedTrackIds) }
            }
            if (delta.addedOrUpdatedTracks.isNotEmpty() || delta.removedTrackIds.isNotEmpty()) {
                runCatching {
                    prefs.recordScanHistory(
                        ScanHistoryRecord(
                            timestampMs = System.currentTimeMillis(),
                            indexedCount = delta.addedOrUpdatedTracks.size,
                            skippedCount = (delta.scannedTotalCount - delta.addedOrUpdatedTracks.size).coerceAtLeast(0),
                            sourceLabel = "Auto-Detect MediaStore",
                            note = "Added ${delta.addedOrUpdatedTracks.size}, removed ${delta.removedTrackIds.size}"
                        )
                    )
                }
                StorageAndDiagnosticsManager.logEvent(
                    curSettings.debugLogLevel,
                    "Scan",
                    "Delta sync: +${delta.addedOrUpdatedTracks.size} / -${delta.removedTrackIds.size} tracks"
                )
                refreshStorageStats()
                if (notifyOnAdditions && delta.addedOrUpdatedTracks.isNotEmpty()) {
                    val added = delta.addedOrUpdatedTracks.size
                    emitMessage("Found $added new ${if (added == 1) "song" else "songs"}")
                }
            } else if (!silent) {
                emitMessage("Library is already up to date")
            }
        } finally {
            isDeltaChecking = false
        }
    }

    private suspend fun runSafFoldersScan(
        saved: List<String>,
        curSettings: UserSettings,
        silent: Boolean
    ): Int {
        var total = 0
        withContext(Dispatchers.IO) {
            saved.forEach { raw ->
                runCatching {
                    val res = DeviceMusicScanner.scanSafFolderTree(
                        context = app,
                        treeUri = raw.toUri(),
                        includeSubfolders = curSettings.includeSubfolders,
                        scanHiddenFolders = curSettings.scanHiddenFolders,
                        excludedExtensions = curSettings.excludedExtensions()
                    )
                    if (res.tracks.isNotEmpty()) {
                        repository.addImportedTracks(res.tracks)
                    }
                    res.lyricsByTrackId.forEach { (id, lines) ->
                        repository.replaceLyricsForTrack(id, lines)
                    }
                    total += res.tracks.size
                }
            }
        }
        if (total > 0 || !silent) {
            runCatching {
                prefs.recordScanHistory(
                    ScanHistoryRecord(
                        timestampMs = System.currentTimeMillis(),
                        indexedCount = total,
                        skippedCount = 0,
                        sourceLabel = "Saved Folders (${saved.size})",
                        note = if (silent) "Startup folder sync" else "Manual folder rescan"
                    )
                )
            }
        }
        refreshStorageStats()
        return total
    }

    fun importSafFolderTree(treeUri: Uri) {
        launchSafe {
            _isScanning.value = true
            try {
                runCatching {
                    app.contentResolver.takePersistableUriPermission(
                        treeUri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                // Persist folder URI immediately so permission grants survive even if scan hits an empty or slow folder
                runCatching { prefs.addSavedFolderUri(treeUri.toString()) }

                val curSettings = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        DeviceMusicScanner.scanSafFolderTree(
                            context = app,
                            treeUri = treeUri,
                            includeSubfolders = curSettings.includeSubfolders,
                            scanHiddenFolders = curSettings.scanHiddenFolders,
                            excludedExtensions = curSettings.excludedExtensions()
                        )
                    }
                }.getOrElse { err ->
                    emitMessage("Could not scan selected folder: ${err.localizedMessage ?: "access error"}")
                    return@launchSafe
                }

                if (result.tracks.isNotEmpty()) {
                    repository.addImportedTracks(result.tracks)
                }
                result.lyricsByTrackId.forEach { (trackId, lines) ->
                    runCatching { repository.replaceLyricsForTrack(trackId, lines) }
                }
                runCatching {
                    prefs.recordScanHistory(
                        ScanHistoryRecord(
                            timestampMs = System.currentTimeMillis(),
                            indexedCount = result.tracks.size,
                            skippedCount = 0,
                            sourceLabel = "SAF Folder",
                            note = treeUri.lastPathSegment ?: "Picked Folder"
                        )
                    )
                }
                StorageAndDiagnosticsManager.logEvent(curSettings.debugLogLevel, "SAF", "Imported ${result.tracks.size} tracks")
                refreshStorageStats()
                emitMessage(
                    if (result.tracks.isEmpty()) "Folder saved — no audio files found inside yet"
                    else {
                        val tCount = result.tracks.size
                        val lCount = result.lyricsByTrackId.size
                        if (lCount > 0) "Imported $tCount ${if (tCount == 1) "song" else "songs"} and $lCount lyric ${if (lCount == 1) "file" else "files"}"
                        else "Imported $tCount ${if (tCount == 1) "song" else "songs"}"
                    }
                )
            } finally {
                _isScanning.value = false
            }
        }
    }

    // Playback Controls
    fun playQueue(
        queue: List<TrackEntity>,
        startIndex: Int = 0,
        view: View? = null,
        startPositionMs: Long = 0L
    ) {
        haptics.trackSkip(view)
        playback.playQueue(queue, startIndex, startPositionMs)
    }

    fun playOrToggleTrack(track: TrackEntity, queue: List<TrackEntity>, view: View? = null) {
        haptics.toggleConfirm(view)
        playback.playOrToggleTrack(track, queue)
    }

    fun playOrOpenTrack(track: TrackEntity, queue: List<TrackEntity>, view: View? = null) {
        haptics.toggleConfirm(view)
        playback.playOrOpenTrack(track, queue)
    }

    fun togglePlayPause(view: View? = null) {
        haptics.toggleConfirm(view)
        playback.togglePlayPause()
    }

    fun skipNext(view: View? = null) {
        haptics.trackSkip(view)
        playback.skipNext()
    }

    fun skipPrevious(view: View? = null) {
        haptics.trackSkip(view)
        playback.skipPrevious()
    }

    fun seekTo(positionMs: Long, withHaptic: Boolean = false, view: View? = null) {
        if (withHaptic) haptics.tick(view)
        playback.seekTo(positionMs)
    }

    fun toggleShuffle(view: View? = null) {
        haptics.toggleConfirm(view)
        playback.toggleShuffle()
    }

    fun cycleRepeatMode(view: View? = null) {
        haptics.toggleConfirm(view)
        playback.cycleRepeatMode()
    }

    fun addToQueue(track: TrackEntity, view: View? = null) {
        haptics.tick(view)
        playback.addToQueue(track)
        emitMessage("Queued \"${track.title}\"")
    }

    fun playNext(track: TrackEntity, view: View? = null) {
        haptics.tick(view)
        playback.playNext(track)
        emitMessage("\"${track.title}\" will play next")
    }

    fun removeFromQueue(index: Int) {
        playback.removeFromQueue(index)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        playback.moveQueueItem(fromIndex, toIndex)
    }

    fun insertQueueItem(index: Int, track: TrackEntity) {
        playback.insertQueueItem(index, track)
    }

    fun clearQueue() {
        playback.clearQueue()
        emitMessage("Playback queue cleared")
    }

    fun setVolume(volume: Float) = playback.setVolume(volume)
    fun toggleMute() = playback.toggleMute()
    fun setPlaybackSpeedAndPitch(speed: Float, pitch: Float) = playback.setPlaybackSpeedAndPitch(speed, pitch)
    fun toggleAbLoopPoint() = playback.toggleAbLoopPoint()
    fun clearAbLoop() = playback.clearABLoop()
    fun setSleepTimerMinutes(minutes: Int) {
        playback.setSleepTimerMinutes(minutes)
        if (minutes > 0) emitMessage("Sleep timer set for $minutes min")
        else emitMessage("Sleep timer cancelled")
    }
    fun setSleepEndOfTrack(enabled: Boolean) {
        playback.setSleepEndOfTrack(enabled)
        if (enabled) emitMessage("Playback will stop after this track")
    }
    fun cancelSleepTimer() = playback.cancelSleepTimer()

    fun setSleepTimerFadeOutSeconds(seconds: Int) {
        val safe = seconds.coerceIn(0, 60)
        launchSafe { prefs.update { it.copy(sleepTimerFadeOutSeconds = safe) } }
    }

    fun addBookmarkForCurrentTrack(label: String = "", view: View? = null) {
        val curTrack = playbackState.value.currentTrack ?: return
        val posMs = playbackProgress.value.positionMs.coerceAtLeast(0L)
        haptics.tick(view)
        launchSafe {
            repository.addBookmark(curTrack.id, posMs, label)
            val secs = (posMs / 1000L)
            emitMessage("Bookmarked at ${secs / 60}:${(secs % 60).toString().padStart(2, '0')}")
        }
    }

    fun deleteBookmark(bookmarkId: Long, view: View? = null) {
        haptics.tick(view)
        launchSafe { repository.deleteBookmark(bookmarkId) }
    }

    fun scanLibraryReplayGain(forceRescan: Boolean = false) {
        if (replayGainScanJob?.isActive == true) return
        replayGainScanJob = viewModelScope.launch(Dispatchers.IO + vmExceptionHandler) {
            val allTracks = tracks.value
            val summary = ReplayGainScanner.scanTracks(
                context = app,
                tracks = allTracks,
                forceRescan = forceRescan,
                onProgress = { state -> _replayGainScanState.value = state },
                onTagFound = { trackId, info ->
                    repository.updateTrackReplayGain(
                        trackId = trackId,
                        trackDb = info.trackGainDb,
                        albumDb = info.albumGainDb,
                        peak = info.peakLinear
                    )
                }
            )
            _replayGainScanState.value = summary
            emitMessage(summary.lastSummary)
        }
    }

    fun toggleFavorite(track: TrackEntity, view: View? = null) {
        haptics.toggleConfirm(view)
        val next = !track.isFavorite
        val updated = track.copy(isFavorite = next)
        playback.refreshTrackInQueue(updated)
        launchSafe { repository.toggleFavorite(track.id, next) }
    }

    fun setTrackRating(track: TrackEntity, rating: Int, view: View? = null) {
        haptics.tick(view)
        val safe = rating.coerceIn(0, 5)
        val updated = track.copy(rating = safe)
        playback.refreshTrackInQueue(updated)
        viewModelScope.launch { repository.setTrackRating(track.id, safe) }
    }

    fun toggleOfflineReady(track: TrackEntity, view: View? = null) {
        haptics.tick(view)
        val next = !track.offlineReady
        playback.refreshTrackInQueue(track.copy(offlineReady = next))
        viewModelScope.launch {
            repository.setOfflineReady(track.id, next)
            emitMessage(
                if (next) "\"${track.title}\" pinned offline"
                else "\"${track.title}\" unpinned"
            )
        }
    }

    // Tag Editor & Collection Drilldown
    fun openTagEditor(track: TrackEntity) {
        _editingTrackTags.value = track
    }

    fun closeTagEditor() {
        _editingTrackTags.value = null
    }

    fun saveTrackTags(updated: TrackEntity, customArtUri: Uri? = null) {
        launchSafe {
            var finalTrack = updated
            if (customArtUri != null) {
                val savedResult = withContext(Dispatchers.IO) {
                    runCatching {
                        val artDir = File(app.filesDir, "artworks").apply { mkdirs() }
                        val target = File(artDir, "custom_${updated.id}_${System.currentTimeMillis()}.jpg")
                        val bounds = android.graphics.BitmapFactory.Options().apply {
                            inJustDecodeBounds = true
                        }
                        app.contentResolver.openInputStream(customArtUri)?.use { input ->
                            android.graphics.BitmapFactory.decodeStream(input, null, bounds)
                        }
                        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                            throw IllegalStateException("Invalid or unreadable image bounds")
                        }
                        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                        var sample = 1
                        while (maxDim / sample > 1024) {
                            sample *= 2
                        }
                        var bitmap: android.graphics.Bitmap? = null
                        var attempt = 0
                        while (bitmap == null && attempt < 3) {
                            val decodeOpts = android.graphics.BitmapFactory.Options().apply {
                                inSampleSize = sample.coerceAtLeast(1)
                                inPreferredConfig = if (performanceProfile.isLowEnd || attempt > 0) {
                                    android.graphics.Bitmap.Config.RGB_565
                                } else {
                                    android.graphics.Bitmap.Config.ARGB_8888
                                }
                            }
                            try {
                                bitmap = app.contentResolver.openInputStream(customArtUri)?.use { input ->
                                    android.graphics.BitmapFactory.decodeStream(input, null, decodeOpts)
                                }
                                if (bitmap == null) break
                            } catch (_: OutOfMemoryError) {
                                sample = (sample * 2).coerceAtLeast(2)
                                attempt++
                            }
                        }
                        val decoded = bitmap ?: throw IllegalStateException("Could not decode image")
                        try {
                            target.outputStream().use { output ->
                                if (!decoded.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, output)) {
                                    throw IllegalStateException("Could not encode cover image")
                                }
                            }
                            if (!target.exists() || target.length() <= 0L) {
                                throw IllegalStateException("Encoded cover image is empty")
                            }
                        } catch (err: Throwable) {
                            runCatching { target.delete() }
                            throw err
                        } finally {
                            if (!decoded.isRecycled) decoded.recycle()
                        }
                        // Clean up previous custom artwork file if replaced
                        val prevPath = updated.artworkKey.removePrefix("file://")
                        if (updated.artworkKey.startsWith("file://") && prevPath.contains("/artworks/custom_")) {
                            runCatching {
                                val old = File(prevPath)
                                if (old.exists() && old.absolutePath != target.absolutePath) old.delete()
                            }
                        }
                        "file://${target.absolutePath}"
                    }
                }
                savedResult.onSuccess { savedKey ->
                    finalTrack = finalTrack.copy(artworkKey = savedKey)
                }.onFailure {
                    emitMessage("Could not load selected cover image")
                }
            }
            repository.updateTrackTags(finalTrack)
            playback.refreshTrackInQueue(finalTrack)
            _editingTrackTags.value = null
            emitMessage("Updated tags for \"${finalTrack.title}\"")
        }
    }

    fun removeTrackFromLibrary(trackId: String) {
        launchSafe {
            playback.removeTrackFromQueueById(trackId)
            repository.removeTrackFromLibrary(trackId)
            _editingTrackTags.value = null
            emitMessage("Removed from library (file on storage kept untouched)")
        }
    }

    fun removeTracksFromLibrary(trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        launchSafe {
            trackIds.forEach { playback.removeTrackFromQueueById(it) }
            repository.removeTracksFromLibrary(trackIds)
            val count = trackIds.size
            emitMessage("Removed $count ${if (count == 1) "song" else "songs"} from library (files kept on device)")
        }
    }

    fun addTracksToQueue(tracksToAdd: List<TrackEntity>, view: View? = null) {
        if (tracksToAdd.isEmpty()) return
        haptics.tick(view)
        playback.addToQueueBatch(tracksToAdd)
        val count = tracksToAdd.size
        emitMessage("Added $count ${if (count == 1) "song" else "songs"} to Up Next")
    }

    fun playTracksNext(tracksToPlayNext: List<TrackEntity>, view: View? = null) {
        if (tracksToPlayNext.isEmpty()) return
        haptics.tick(view)
        playback.playNextBatch(tracksToPlayNext)
        val count = tracksToPlayNext.size
        emitMessage("$count ${if (count == 1) "song" else "songs"} will play next")
    }

    fun setTracksFavorite(tracksToUpdate: List<TrackEntity>, favorite: Boolean, view: View? = null) {
        if (tracksToUpdate.isEmpty()) return
        haptics.toggleConfirm(view)
        tracksToUpdate.forEach { playback.refreshTrackInQueue(it.copy(isFavorite = favorite)) }
        viewModelScope.launch {
            repository.setTracksFavorite(tracksToUpdate.map { it.id }, favorite)
            val count = tracksToUpdate.size
            val noun = if (count == 1) "song" else "songs"
            emitMessage(
                if (favorite) "Added $count $noun to Favourites"
                else "Removed $count $noun from Favourites"
            )
        }
    }

    fun openCollectionDetail(title: String, subtitle: String, artworkKey: String, tracks: List<TrackEntity>) {
        _collectionDetail.value = CollectionDetailState(title, subtitle, artworkKey, tracks)
    }

    fun closeCollectionDetail() {
        _collectionDetail.value = null
    }

    // Library Sort, Layout & Search History
    fun setLibrarySort(option: LibrarySortOption, ascending: Boolean) {
        viewModelScope.launch { prefs.setLibrarySort(option, ascending) }
    }

    fun setLastLibraryCategory(categoryName: String) {
        viewModelScope.launch { prefs.setLastLibraryCategory(categoryName) }
    }

    fun setSongsLayoutMode(mode: SongsLayoutMode) {
        viewModelScope.launch { prefs.setSongsLayoutMode(mode.name) }
    }

    fun setAlbumsLayoutMode(mode: CollectionLayoutMode) {
        viewModelScope.launch { prefs.setAlbumsLayoutMode(mode.name) }
    }

    fun setAlbumSort(option: AlbumSortOption, ascending: Boolean) {
        viewModelScope.launch { prefs.setAlbumSort(option.name, ascending) }
    }

    fun setArtistSort(option: ArtistSortOption, ascending: Boolean) {
        viewModelScope.launch { prefs.setArtistSort(option.name, ascending) }
    }

    fun setPlaylistSort(option: PlaylistSortOption, ascending: Boolean) {
        viewModelScope.launch { prefs.setPlaylistSort(option.name, ascending) }
    }

    fun setGenreSort(option: GenreSortOption, ascending: Boolean) {
        viewModelScope.launch { prefs.setGenreSort(option.name, ascending) }
    }

    fun setFolderSort(option: FolderSortOption, ascending: Boolean) {
        viewModelScope.launch { prefs.setFolderSort(option.name, ascending) }
    }

    fun recordRecentSearch(query: String) {
        viewModelScope.launch { prefs.addRecentSearch(query) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { prefs.clearRecentSearches() }
    }

    fun toggleExcludedFolder(folderPath: String) {
        launchSafe {
            val cur = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
            val current = cur.excludedFolders().toMutableList()
            if (current.contains(folderPath)) current.remove(folderPath) else current.add(folderPath)
            prefs.setExcludedFolders(current)
            emitMessage("Updated excluded folders list")
        }
    }

    // SAF Audio, LRC, and Playlist Importers
    fun importAudioUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        launchSafe {
            val imported = withContext(Dispatchers.IO) {
                uris.mapNotNull { uri ->
                    runCatching {
                        app.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    runCatching { MetadataExtractor.extractTrackFromUri(app, uri) }.getOrNull()
                }
            }
            if (imported.isNotEmpty()) {
                repository.addImportedTracks(imported)
                val count = imported.size
                emitMessage("Added $count ${if (count == 1) "song" else "songs"} to Library")
            } else {
                emitMessage("Could not read metadata from selected files")
            }
        }
    }

    fun playExternalAudioUri(uri: Uri, onReadyToOpenPlayer: () -> Unit = {}) {
        launchSafe {
            val track = withContext(Dispatchers.IO) {
                if (uri.scheme.equals("content", ignoreCase = true)) {
                    runCatching {
                        app.contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                }
                runCatching { MetadataExtractor.extractTrackFromUri(app, uri) }.getOrNull()
            }
            if (track == null) {
                emitMessage("Unable to open this audio file")
                return@launchSafe
            }
            withContext(Dispatchers.IO) {
                runCatching { repository.addImportedTracks(listOf(track)) }
            }
            val queue = buildList {
                add(track)
                tracks.value.forEach { existing ->
                    if (existing.id != track.id && existing.audioUri != track.audioUri) {
                        add(existing)
                    }
                }
            }
            playback.playQueue(queue, startIndex = 0, startPositionMs = 0L)
            onReadyToOpenPlayer()
            emitMessage("Playing \"${track.title}\"")
        }
    }

    fun playFromSearchQuery(query: String, onReadyToOpenPlayer: () -> Unit = {}) {
        val library = tracks.value
        if (library.isEmpty()) {
            emitMessage("No local tracks available to play")
            return
        }
        val trimmed = query.trim()
        val matched = if (trimmed.isEmpty()) {
            library.shuffled()
        } else {
            val hits = searchLocalLibrary(trimmed)
            val fromTracks = hits.tracks
            when {
                fromTracks.isNotEmpty() -> fromTracks
                hits.albums.isNotEmpty() -> hits.albums.first().tracks
                hits.artists.isNotEmpty() -> hits.artists.first().tracks
                hits.playlists.isNotEmpty() -> hits.playlists.first().entries.mapNotNull { it.track }
                else -> emptyList()
            }
        }
        if (matched.isEmpty()) {
            emitMessage("No matches found for \"$trimmed\"")
            return
        }
        playback.playQueue(matched, startIndex = 0, startPositionMs = 0L)
        onReadyToOpenPlayer()
    }

    fun importPlaylistUri(uri: Uri) {
        launchSafe {
            val resultMessage = withContext(Dispatchers.IO) {
                runCatching {
                    val fileName = resolveFileName(uri)
                    val rawText = app.contentResolver.openInputStream(uri)?.use {
                        com.example.domain.BoundedStreamReader.readUtf8(
                            it,
                            maxBytes = com.example.domain.BoundedStreamReader.PLAYLIST_IMPORT_MAX_BYTES,
                            truncate = false
                        )
                    } ?: return@runCatching "Unable to read selected playlist file"
                    val fallbackName = fileName.substringBeforeLast(".").ifBlank { "Imported Playlist" }
                    val trimmed = rawText.trimStart()

                    val parsed = when {
                        fileName.endsWith(".pls", ignoreCase = true) || trimmed.startsWith("[playlist]", ignoreCase = true) ->
                            PlaylistCodec.parsePLS(rawText, fallbackName)
                        fileName.endsWith(".xspf", ignoreCase = true) || trimmed.startsWith("<?xml", ignoreCase = true) || trimmed.startsWith("<playlist", ignoreCase = true) ->
                            PlaylistCodec.parseXSPF(rawText, fallbackName)
                        fileName.endsWith(".json", ignoreCase = true) || trimmed.startsWith("{") || trimmed.startsWith("[") ->
                            PlaylistCodec.parseJsonPlaylist(rawText, fallbackName)
                        else -> PlaylistCodec.parseM3U(rawText, fallbackName)
                    }

                    val library = tracks.value
                    val resolved = PlaylistCodec.matchLibraryTracks(parsed.trackRefs, library)
                    val matchedCount = resolved.count { it.first != null }

                    repository.createPlaylist(
                        name = parsed.name,
                        description = parsed.description,
                        sourcePlatform = parsed.sourcePlatform,
                        accentHex = "#E5BA73",
                        trackRefs = resolved
                    )
                    "Imported \"${parsed.name}\" • $matchedCount/${resolved.size} matched"
                }.getOrElse { err ->
                    "Invalid playlist file: ${err.localizedMessage ?: "parse error"}"
                }
            }
            emitMessage(resultMessage)
        }
    }

    fun discoverLyricsForTrack(
        track: TrackEntity,
        forceRefreshOnline: Boolean = false
    ) {
        lyricsDiscoveryJob?.cancel()
        lyricsDiscoveryJob = launchSafe {
            val curSettings = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
            val existingLines = withContext(Dispatchers.IO) {
                runCatching { repository.getLyricsOnce(track.id) }.getOrDefault(emptyList())
            }
            if (!forceRefreshOnline) {
                val quickCache = withContext(Dispatchers.IO) { lyricsEngine.cacheStore.getCached(track.id) }
                if (quickCache != null) {
                    _lyricsState.value = com.example.lyrics.LyricsLoadState.Ready(quickCache)
                    return@launchSafe
                }
            }
            _lyricsState.value = com.example.lyrics.LyricsLoadState.Loading("Checking lyrics sources…")
            val options = buildLyricsDiscoveryOptions(curSettings, forceRefreshOnline)
            val resolved = lyricsEngine.discover(
                track = track,
                existingDbLines = existingLines,
                options = options,
                savedFolderUris = curSettings.savedFolderUris(),
                onStatus = { status ->
                    if (playbackState.value.currentTrack?.id == track.id) {
                        _lyricsState.value = com.example.lyrics.LyricsLoadState.Loading(status)
                    }
                }
            )
            // Ignore stale results if user already switched tracks
            if (playbackState.value.currentTrack?.id != track.id) return@launchSafe
            _lyricsState.value = resolved
            if (resolved is com.example.lyrics.LyricsLoadState.Ready && resolved.document.lines.isNotEmpty() && !resolved.document.isInstrumental) {
                val entities = com.example.lyrics.LyricsParser.toEntities(track.id, resolved.document.lines)
                withContext(Dispatchers.IO) {
                    runCatching { repository.replaceLyricsForTrack(track.id, entities) }
                }
                refreshStorageStats()
            }
        }
    }

    fun searchLyricsAlternatives(title: String, artist: String, album: String) {
        val track = playbackState.value.currentTrack ?: return
        launchSafe {
            _isSearchingLyrics.value = true
            try {
                val curSettings = settings.value
                val query = lyricsEngine.buildQuery(track).copy(
                    title = title.trim().ifBlank { track.title },
                    artist = artist.trim().ifBlank { track.artist },
                    album = album.trim()
                )
                val options = buildLyricsDiscoveryOptions(curSettings, forceRefreshOnline = true)
                    .copy(onlineLyricsEnabled = true)
                _lyricsSearchResults.value = lyricsEngine.searchAlternatives(query, options)
            } finally {
                _isSearchingLyrics.value = false
            }
        }
    }

    fun clearLyricsSearchResults() {
        _lyricsSearchResults.value = emptyList()
    }

    fun applyLyricsCandidate(candidate: com.example.lyrics.LyricsCandidate) {
        val track = playbackState.value.currentTrack ?: return
        launchSafe {
            val curSettings = settings.value
            val options = buildLyricsDiscoveryOptions(curSettings, forceRefreshOnline = false)
            val doc = withContext(Dispatchers.IO) {
                lyricsEngine.candidateToDocument(track, candidate, options)?.also {
                    lyricsEngine.cacheStore.put(it)
                    if (!it.isInstrumental && it.lines.isNotEmpty()) {
                        repository.replaceLyricsForTrack(
                            track.id,
                            com.example.lyrics.LyricsParser.toEntities(track.id, it.lines)
                        )
                    }
                }
            }
            if (doc != null) {
                _lyricsState.value = com.example.lyrics.LyricsLoadState.Ready(doc)
                refreshStorageStats()
                emitMessage("Applied lyrics from ${candidate.providerName}")
            } else {
                emitMessage("Could not parse selected lyrics")
            }
        }
    }

    fun importLrcUri(trackId: String, uri: Uri, trackDurationMs: Long = 180_000L) {
        viewModelScope.launch {
            val savedDoc = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = lyricsEngine.localRepository.readLyricsText(uri) ?: return@runCatching null
                    val track = playbackState.value.currentTrack?.takeIf { it.id == trackId }
                        ?: TrackEntity(
                            id = trackId,
                            title = "",
                            artist = "",
                            album = "",
                            durationMs = trackDurationMs,
                            audioUri = "",
                            artworkKey = "",
                            codec = "",
                            sampleRateHz = 0,
                            bitDepth = 0,
                            bitrateKbps = 0,
                            genre = "",
                            mood = "",
                            bpm = 0
                        )
                    val doc = lyricsEngine.saveManualLyrics(
                        track = track,
                        rawText = raw,
                        sourceLabel = "Imported File",
                        distributePlainEvenly = settings.value.loadPlainTextLyrics
                    ) ?: return@runCatching null
                    repository.replaceLyricsForTrack(
                        trackId,
                        com.example.lyrics.LyricsParser.toEntities(trackId, doc.lines)
                    )
                    doc
                }.getOrNull()
            }
            if (savedDoc != null) {
                if (playbackState.value.currentTrack?.id == trackId) {
                    _lyricsState.value = com.example.lyrics.LyricsLoadState.Ready(savedDoc)
                }
                refreshStorageStats()
                emitMessage("Imported ${savedDoc.lines.size} lyric lines (${savedDoc.format.displayLabel})")
            } else {
                emitMessage("No lyrics found in selected file")
            }
        }
    }

    fun saveEditedLyrics(trackId: String, rawText: String, trackDurationMs: Long) {
        viewModelScope.launch {
            val track = playbackState.value.currentTrack?.takeIf { it.id == trackId }
                ?: TrackEntity(
                    id = trackId,
                    title = "",
                    artist = "",
                    album = "",
                    durationMs = trackDurationMs,
                    audioUri = "",
                    artworkKey = "",
                    codec = "",
                    sampleRateHz = 0,
                    bitDepth = 0,
                    bitrateKbps = 0,
                    genre = "",
                    mood = "",
                    bpm = 0
                )
            val savedDoc = withContext(Dispatchers.IO) {
                val doc = lyricsEngine.saveManualLyrics(
                    track = track,
                    rawText = rawText,
                    sourceLabel = "Manual Editor",
                    distributePlainEvenly = settings.value.loadPlainTextLyrics
                )
                val entities = if (doc != null) {
                    com.example.lyrics.LyricsParser.toEntities(trackId, doc.lines)
                } else {
                    emptyList()
                }
                repository.replaceLyricsForTrack(trackId, entities)
                doc
            }
            if (playbackState.value.currentTrack?.id == trackId) {
                _lyricsState.value = if (savedDoc != null) {
                    com.example.lyrics.LyricsLoadState.Ready(savedDoc)
                } else {
                    com.example.lyrics.LyricsLoadState.NotFound("No lyrics saved for this song.")
                }
            }
            refreshStorageStats()
            emitMessage(if (savedDoc == null) "Lyrics cleared" else "Saved ${savedDoc.lines.size} lyric lines")
        }
    }

    fun exportTrackLrc(lines: List<LyricLineEntity>, uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val activeDoc = (_lyricsState.value as? com.example.lyrics.LyricsLoadState.Ready)?.document
                    val track = playbackState.value.currentTrack
                    val lrc = if (activeDoc != null && activeDoc.trackId == track?.id && activeDoc.lines.isNotEmpty()) {
                        com.example.lyrics.LyricsParser.exportLrc(
                            lines = activeDoc.lines,
                            title = track.title,
                            artist = track.artist,
                            album = track.album
                        )
                    } else {
                        PlaylistCodec.exportLrc(lines)
                    }
                    val out = app.contentResolver.openOutputStream(uri) ?: return@runCatching false
                    out.bufferedWriter().use { it.write(lrc) }
                    true
                }.getOrDefault(false)
            }
            emitMessage(if (ok) "Exported .lrc lyrics" else "Failed to export .lrc")
        }
    }

    fun clearOnlineLyricsCache() {
        launchSafe {
            val removed = withContext(Dispatchers.IO) {
                lyricsEngine.cacheStore.clearOnlineCache()
            }
            refreshStorageStats()
            emitMessage(if (removed > 0) "Cleared $removed cached lyrics entries" else "Lyrics cache is already empty")
        }
    }

    fun setLyricFontSizeSp(sp: Int) {
        viewModelScope.launch { prefs.setLyricFontSizeSp(sp) }
    }

    fun setLyricOffsetMs(offsetMs: Long) {
        viewModelScope.launch { prefs.setLyricOffsetMs(offsetMs) }
    }

    private fun buildLyricsDiscoveryOptions(
        s: UserSettings,
        forceRefreshOnline: Boolean
    ): com.example.lyrics.LyricsDiscoveryOptions = com.example.lyrics.LyricsDiscoveryOptions(
        useEmbeddedLyrics = s.useEmbeddedLyrics,
        loadExternalLrcFiles = s.loadExternalLrcFiles,
        loadPlainTextLyrics = s.loadPlainTextLyrics,
        searchMusicFolderForLyrics = s.searchMusicFolderForLyrics,
        customLyricsFolderUri = s.customLyricsFolderUri,
        onlineLyricsEnabled = s.onlineLyricsEnabled,
        offlineFirstMode = s.offlineFirstMode,
        disabledProviderIds = s.disabledLyricsProviderIds(),
        forceRefreshOnline = forceRefreshOnline
    )

    fun exportPlaylistM3u(playlist: PlaylistWithItems, uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val m3u = PlaylistCodec.exportPlaylistToM3U(playlist)
                    val out = app.contentResolver.openOutputStream(uri) ?: return@runCatching false
                    out.bufferedWriter().use { it.write(m3u) }
                    true
                }.getOrDefault(false)
            }
            emitMessage(if (ok) "Exported \"${playlist.playlist.name}\"" else "Failed to export playlist")
        }
    }

    fun createPlaylist(name: String, initialTrack: TrackEntity? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val refs = if (initialTrack != null) {
                listOf(initialTrack to (initialTrack.title to initialTrack.artist))
            } else emptyList()
            repository.createPlaylist(
                name = name.trim(),
                description = "Custom playlist",
                sourcePlatform = "VelvetWave",
                accentHex = "#E5BA73",
                trackRefs = refs
            )
            emitMessage("Created \"${name.trim()}\"")
        }
    }

    fun createPlaylistFromTracks(name: String, queueTracks: List<TrackEntity>) {
        if (name.isBlank() || queueTracks.isEmpty()) return
        viewModelScope.launch {
            val refs = queueTracks.map { it to (it.title to it.artist) }
            repository.createPlaylist(
                name = name.trim(),
                description = "Saved from Up Next (${queueTracks.size} tracks)",
                sourcePlatform = "VelvetWave",
                accentHex = "#E5BA73",
                trackRefs = refs
            )
            emitMessage("Saved queue as \"${name.trim()}\"")
        }
    }

    fun duplicatePlaylist(playlist: PlaylistWithItems) {
        viewModelScope.launch {
            repository.duplicatePlaylist(playlist)
            emitMessage("Duplicated \"${playlist.playlist.name}\"")
        }
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newName)
            emitMessage("Playlist renamed")
        }
    }

    fun removePlaylistEntry(entryId: Long) {
        viewModelScope.launch { repository.removePlaylistEntry(entryId) }
    }

    fun addTrackToPlaylist(playlist: PlaylistWithItems, track: TrackEntity) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlist.playlist.id, track, playlist.entries.size)
            emitMessage("Added \"${track.title}\" to ${playlist.playlist.name}")
        }
    }

    fun addTracksToPlaylist(playlist: PlaylistWithItems, tracksToAdd: List<TrackEntity>) {
        if (tracksToAdd.isEmpty()) return
        viewModelScope.launch {
            repository.addTracksToPlaylist(playlist.playlist.id, tracksToAdd, playlist.entries.size)
            val count = tracksToAdd.size
            emitMessage("Added $count ${if (count == 1) "song" else "songs"} to ${playlist.playlist.name}")
        }
    }

    fun movePlaylistEntry(playlistId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            repository.movePlaylistEntry(playlistId, fromIndex, toIndex)
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            emitMessage("Playlist removed")
        }
    }

    fun createSmartPlaylist(
        name: String,
        ruleType: String,
        ruleValue: String,
        losslessOnly: Boolean,
        minRating: Int,
        limitCount: Int
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createSmartPlaylist(
                SmartPlaylistEntity(
                    id = "smart_${UUID.randomUUID().toString().take(8)}",
                    name = name.trim(),
                    description = "Smart rule: $ruleType",
                    ruleType = ruleType,
                    ruleValue = ruleValue.trim(),
                    minRating = minRating,
                    losslessOnly = losslessOnly,
                    limitCount = limitCount,
                    isBuiltIn = false
                )
            )
            emitMessage("Created Smart Playlist \"${name.trim()}\"")
        }
    }

    fun deleteCustomSmartPlaylist(id: String) {
        viewModelScope.launch {
            repository.deleteCustomSmartPlaylist(id)
            emitMessage("Removed Smart Playlist")
        }
    }

    // Equalizer Controls
    fun setEqEnabled(enabled: Boolean, view: View? = null) {
        haptics.toggleConfirm(view)
        effects.setEnabled(enabled)
        viewModelScope.launch { prefs.setEqEnabled(enabled) }
    }

    fun setEqBandLevel(index: Int, levelMb: Int, crossedZero: Boolean, view: View? = null) {
        if (crossedZero) haptics.eqDetent(view)
        effects.setBandLevel(index, levelMb)
        persistCurrentEq()
    }

    fun setEqFine10BandMode(enabled: Boolean, view: View? = null) {
        haptics.toggleConfirm(view)
        effects.setFine10BandMode(enabled)
        persistCurrentEq()
    }

    fun setEqTenBandLevel(index: Int, levelMb: Int, crossedZero: Boolean, view: View? = null) {
        if (crossedZero) haptics.eqDetent(view)
        effects.setTenBandLevel(index, levelMb)
        persistCurrentEq()
    }

    fun setEqParametricQ(q: Float) {
        effects.setParametricQ(q)
        persistCurrentEq()
    }

    fun setBassBoost(strength: Int) {
        effects.setBassBoost(strength)
        persistCurrentEq()
    }

    fun setVirtualizer(strength: Int) {
        effects.setVirtualizer(strength)
        persistCurrentEq()
    }

    fun setPreamp(preampDb: Float) {
        effects.setPreamp(preampDb)
        persistCurrentEq()
    }

    fun setLoudnessGain(gainMb: Int) {
        effects.setLoudnessGain(gainMb)
        persistCurrentEq()
    }

    fun applyEqPreset(preset: EqPresetEntity, view: View? = null) {
        haptics.tick(view)
        val levels = preset.parsedBandLevels()
        effects.applyPreset(
            presetId = preset.id,
            bandLevelsMb = levels,
            bassBoostStrength = preset.bassBoostStrength,
            virtualizerStrength = preset.virtualizerStrength,
            preampDb = preset.preampDb
        )
        viewModelScope.launch {
            prefs.saveEqState(
                presetId = preset.id,
                bandLevelsMb = levels,
                bassBoost = preset.bassBoostStrength,
                virtualizer = preset.virtualizerStrength,
                preampDb = preset.preampDb,
                loudnessGainMb = equalizerState.value.loudnessGainMb
            )
        }
    }

    fun resetEqToFlat(view: View? = null) {
        val flat = eqPresets.value.firstOrNull { it.id == "preset_flat" }
        if (flat != null) applyEqPreset(flat, view)
    }

    fun saveCustomEqPreset(name: String) {
        if (name.isBlank()) return
        val eq = equalizerState.value
        viewModelScope.launch {
            val saved = repository.saveCustomEqPreset(
                name = name.trim(),
                bandLevelsMb = eq.bandLevelsMb,
                bassBoost = eq.bassBoostStrength,
                virtualizer = eq.virtualizerStrength,
                preampDb = eq.preampDb
            )
            applyEqPreset(saved)
            emitMessage("Saved EQ preset \"${saved.name}\"")
        }
    }

    fun renameCustomEqPreset(presetId: String, newName: String) {
        viewModelScope.launch {
            repository.renameCustomEqPreset(presetId, newName)
            emitMessage("Renamed preset")
        }
    }

    fun deleteCustomEqPreset(presetId: String) {
        viewModelScope.launch {
            repository.deleteCustomEqPreset(presetId)
            if (equalizerState.value.activePresetId == presetId) {
                val flat = eqPresets.value.firstOrNull { it.id == "preset_flat" }
                if (flat != null) applyEqPreset(flat)
            }
            emitMessage("Deleted preset")
        }
    }

    fun cycleReplayGainMode(view: View? = null) {
        haptics.toggleConfirm(view)
        viewModelScope.launch {
            val cur = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
            val next = when (cur.replayGainMode) {
                ReplayGainMode.TRACK -> ReplayGainMode.ALBUM
                ReplayGainMode.ALBUM -> ReplayGainMode.OFF
                ReplayGainMode.OFF -> ReplayGainMode.TRACK
            }
            prefs.update { it.copy(replayGainMode = next) }
            val msg = when {
                cur.ecoHiFiMode && next != ReplayGainMode.OFF ->
                    "ReplayGain set to ${next.label} (bypassed while Eco-HiFi is active)"
                else -> "ReplayGain: ${next.label}"
            }
            emitMessage(msg)
        }
    }

    fun saveCurrentEqToActiveDevice(view: View? = null) {
        haptics.toggleConfirm(view)
        val pb = playbackState.value
        val eq = equalizerState.value
        viewModelScope.launch {
            prefs.update { s ->
                val nextProfiles = DeviceProfileMatcher.upsertSpecificDeviceProfile(
                    existing = s.deviceProfiles,
                    deviceKey = pb.outputDeviceKey,
                    deviceLabel = pb.outputDeviceLabel,
                    eqPresetId = eq.activePresetId,
                    bandLevelsMb = eq.bandLevelsMb,
                    preampDb = eq.preampDb,
                    bassBoostStrength = eq.bassBoostStrength,
                    virtualizerStrength = eq.virtualizerStrength
                )
                s.copy(
                    autoSwitchDeviceProfiles = true,
                    deviceProfiles = nextProfiles
                )
            }
            emitMessage("Saved EQ profile for ${pb.outputDeviceLabel}")
        }
    }

    fun removeActiveSpecificDeviceProfile(view: View? = null) {
        haptics.tick(view)
        val pb = playbackState.value
        viewModelScope.launch {
            var updatedSettings: UserSettings? = null
            prefs.update { s ->
                val pruned = DeviceProfileMatcher.removeSpecificDeviceProfile(s.deviceProfiles, pb.outputDeviceKey)
                val next = s.copy(deviceProfiles = pruned)
                updatedSettings = next
                next
            }
            val s = updatedSettings ?: return@launch
            val fallback = DeviceProfileMatcher.resolveProfile(
                profiles = s.deviceProfiles,
                activeDeviceKey = pb.outputDeviceKey,
                activeDeviceLabel = pb.outputDeviceLabel,
                activeRouteKey = pb.outputRouteKey
            )?.profile
            if (fallback != null) {
                val preset = eqPresets.value.firstOrNull { it.id == fallback.eqPresetId }
                val bands = DeviceProfileMatcher.parseBandsCsv(fallback.customBandLevelsCsv)
                    ?: preset?.parsedBandLevels()
                if (bands != null) {
                    effects.applyPreset(
                        presetId = preset?.id ?: fallback.eqPresetId,
                        bandLevelsMb = bands,
                        bassBoostStrength = fallback.bassBoostStrength,
                        virtualizerStrength = preset?.virtualizerStrength ?: fallback.virtualizerStrength,
                        preampDb = fallback.preampDb
                    )
                }
            }
            emitMessage("Removed custom profile for ${pb.outputDeviceLabel}")
        }
    }

    private fun persistCurrentEq() {
        val eq = equalizerState.value
        viewModelScope.launch {
            prefs.saveEqState(
                presetId = eq.activePresetId,
                bandLevelsMb = eq.bandLevelsMb,
                bassBoost = eq.bassBoostStrength,
                virtualizer = eq.virtualizerStrength,
                preampDb = eq.preampDb,
                loudnessGainMb = eq.loudnessGainMb,
                fine10BandMode = eq.fine10BandMode,
                tenBandLevelsMb = eq.tenBandLevelsMb,
                parametricQ = eq.parametricQ
            )
        }
    }

    // Lyric Card Studio & Mixtape Sharing
    fun openLyricCardStudio(track: TrackEntity, excerpt: String? = null) {
        viewModelScope.launch {
            val lyrics = repository.getLyricsOnce(track.id)
            val palette = AlbumPaletteExtractor.extractPalette(app, track.artworkKey)
            val defaultQuote = excerpt ?: lyrics.take(2).joinToString("\n") { it.text }
                .ifBlank { "${track.title} — ${track.artist}" }
            _lyricCardDraft.value = LyricCardDraft(
                track = track,
                excerpt = defaultQuote,
                accentArgb = palette.dominant.toArgb(),
                backdropArgb = palette.deepBackdrop.toArgb()
            )
        }
    }

    fun updateLyricCardDraft(transform: (LyricCardDraft) -> LyricCardDraft) {
        _lyricCardDraft.update { current -> current?.let(transform) }
    }

    fun closeLyricCardStudio() {
        _lyricCardDraft.value = null
    }

    fun shareLyricCardImage(draft: LyricCardDraft) {
        launchSafe {
            val accent = draft.accentArgb ?: albumPalette.value.dominant.toArgb()
            val intentResult = withContext(Dispatchers.IO) {
                runCatching {
                    LyricCardRenderer.buildCardShareIntent(
                        context = app,
                        track = draft.track,
                        lyricExcerpt = draft.excerpt,
                        style = draft.style,
                        accentColorInt = accent,
                        note = draft.note
                    )
                }
            }
            intentResult.onSuccess { chooser ->
                runCatching { app.startActivity(chooser) }.onFailure {
                    emitMessage("Unable to open share sheet: ${it.localizedMessage}")
                }
            }.onFailure {
                emitMessage("Unable to open share sheet: ${it.localizedMessage}")
            }
        }
    }

    fun shareCurrentMixtape(title: String, tracksToShare: List<TrackEntity>, note: String) {
        if (tracksToShare.isEmpty()) return
        launchSafe {
            val intentResult = withContext(Dispatchers.IO) {
                runCatching {
                    val jsonPayload = PlaylistCodec.exportMixtapeJson(
                        playlistName = title,
                        authorName = "VelvetWave Listener",
                        note = note,
                        lyricExcerpt = "",
                        cardStyle = LyricCardStyle.OBSIDIAN_VINYL.name,
                        tracks = tracksToShare
                    )
                    LyricCardRenderer.buildMixtapeShareIntent(app, title, jsonPayload)
                }
            }
            intentResult.onSuccess { chooser ->
                if (chooser != null) {
                    runCatching { app.startActivity(chooser) }.onFailure {
                        emitMessage("Could not share mixtape: ${it.localizedMessage}")
                    }
                } else {
                    emitMessage("Could not share mixtape: invalid filename")
                }
            }.onFailure {
                emitMessage("Could not share mixtape: ${it.localizedMessage}")
            }
        }
    }

    // Settings, Stats & Local Backup
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setEcoHiFiMode(enabled: Boolean, view: View? = null) {
        haptics.toggleConfirm(view)
        viewModelScope.launch { prefs.setEcoHiFiMode(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setHapticsEnabled(enabled) }
    }

    fun setHapticIntensity(intensity: Float) {
        haptics.intensity = intensity
        viewModelScope.launch { prefs.setHapticIntensity(intensity) }
    }

    fun previewHapticIntensity() {
        haptics.previewIntensity()
    }

    fun setSkipSilenceEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setSkipSilenceEnabled(enabled) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch { prefs.setCrossfadeSeconds(seconds) }
    }

    fun setLoudnessNormalization(enabled: Boolean) {
        viewModelScope.launch { prefs.setLoudnessNormalization(enabled) }
    }

    fun setVisualizerEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setVisualizerEnabled(enabled) }
    }

    fun setStatsTrackingEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setStatsTrackingEnabled(enabled) }
    }

    fun clearListeningHistory() {
        viewModelScope.launch {
            repository.clearListeningHistory()
            emitMessage("Listening history & play counts cleared")
        }
    }

    fun exportFullBackupUri(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val backup = repository.exportFullBackup()
                    val jsonStr = PlaylistCodec.encodeFullBackup(backup)
                    val out = app.contentResolver.openOutputStream(uri) ?: return@runCatching false
                    out.bufferedWriter().use { it.write(jsonStr) }
                    true
                }.getOrDefault(false)
            }
            emitMessage(if (ok) "Exported VelvetWave local backup" else "Failed to export backup")
        }
    }

    fun restoreFullBackupUri(uri: Uri) {
        viewModelScope.launch {
            val msg = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = app.contentResolver.openInputStream(uri)?.use {
                        com.example.domain.BoundedStreamReader.readUtf8(
                            it,
                            maxBytes = com.example.domain.BoundedStreamReader.BACKUP_IMPORT_MAX_BYTES,
                            truncate = false
                        )
                    } ?: return@runCatching "Unable to read backup file"
                    val parsed = PlaylistCodec.tryParseFullBackup(raw)
                        ?: return@runCatching "Invalid VelvetWave backup JSON"
                    repository.restoreFullBackup(parsed)
                    "Restored ${parsed.tracks.size} tracks, ${parsed.playlists.size} playlists & settings"
                }.getOrElse { "Restore failed: ${it.localizedMessage ?: "error"}" }
            }
            refreshStorageStats()
            emitMessage(msg)
        }
    }

    // Complete Adaptive Settings Actions
    fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val prevWidgetDynamic = settings.value.widgetDynamicColors
        viewModelScope.launch {
            prefs.update(transform)
            val nextWidgetDynamic = transform(settings.value).widgetDynamicColors
            if (nextWidgetDynamic != prevWidgetDynamic) {
                VelvetPlayerWidgetProvider.requestUpdate(app, playbackState.value)
            }
        }
    }

    fun resetSettingsSection(categoryId: SettingsCategoryId) {
        viewModelScope.launch {
            prefs.resetSection(categoryId)
            StorageAndDiagnosticsManager.logEvent(settings.value.debugLogLevel, "Settings", "Reset section ${categoryId.title}")
            emitMessage("Reset ${categoryId.title} to defaults")
        }
    }

    fun resetAllSettings() {
        viewModelScope.launch {
            prefs.resetAllSettings()
            StorageAndDiagnosticsManager.logEvent(settings.value.debugLogLevel, "Settings", "Reset all preferences")
            emitMessage("All app preferences reset (music & playlists untouched)")
        }
    }

    fun recordSettingsSearch(query: String) {
        viewModelScope.launch { prefs.addSettingsSearchHistory(query) }
    }

    fun clearSettingsSearchHistory() {
        viewModelScope.launch { prefs.clearSettingsSearchHistory() }
    }

    fun updateLastVisitedRoute(route: String) {
        if (settings.value.rememberLastScreen && settings.value.lastVisitedRoute != route) {
            updateSettings { it.copy(lastVisitedRoute = route) }
        }
    }

    fun removeSavedFolderUri(uriStr: String) {
        viewModelScope.launch {
            prefs.removeSavedFolderUri(uriStr)
            emitMessage("Removed folder from watched list (audio files untouched)")
        }
    }

    fun rescanSavedFolders() {
        launchSafe {
            val curSettings = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
            val saved = syncPersistedFolderUris(curSettings)
            if (saved.isEmpty()) {
                scanDeviceAudioInternal(silent = false)
                return@launchSafe
            }
            rescanSavedFoldersInternal(silent = false, curSettings = curSettings.copy(savedFolderUrisCsv = saved.joinToString("|")))
        }
    }

    private suspend fun rescanSavedFoldersInternal(silent: Boolean, curSettings: UserSettings) {
        val saved = curSettings.savedFolderUris()
        if (saved.isEmpty()) return
        _isScanning.value = true
        try {
            if (DeviceMusicScanner.hasAudioPermission(app)) {
                runMediaStoreScan(silent = true, settingsOverride = curSettings)
            }
            val total = runSafFoldersScan(saved = saved, curSettings = curSettings, silent = silent)
            if (!silent) {
                val fCount = saved.size
                emitMessage("Rescanned $fCount ${if (fCount == 1) "folder" else "folders"} • $total ${if (total == 1) "song" else "songs"}")
            }
        } finally {
            _isScanning.value = false
        }
    }

    fun refreshStorageStats() {
        storageStatsJob?.cancel()
        storageStatsJob = launchSafe {
            delay(200L)
            val measured = withContext(Dispatchers.IO) {
                runCatching { StorageAndDiagnosticsManager.measureStorage(app, tracks.value) }
                    .getOrDefault(StorageUsageBreakdown())
            }
            _storageBreakdown.value = measured
        }
    }

    fun clearArtworkCache() {
        launchSafe {
            app.clearImageMemoryCache()
            AlbumPaletteExtractor.clearCache()
            VelvetPlayerWidgetProvider.clearMemoryCaches()
            val removed = withContext(Dispatchers.IO) {
                runCatching { StorageAndDiagnosticsManager.clearArtworkCache(app) }.getOrDefault(0)
            }
            refreshStorageStats()
            emitMessage("Cleared artwork cache ($removed ${if (removed == 1) "item" else "items"})")
        }
    }

    fun clearTempCache() {
        launchSafe {
            val removed = withContext(Dispatchers.IO) {
                runCatching { StorageAndDiagnosticsManager.clearTempCache(app) }.getOrDefault(0)
            }
            refreshStorageStats()
            emitMessage("Cleared temporary cache ($removed ${if (removed == 1) "item" else "items"})")
        }
    }

    fun rebuildLibraryDatabase() {
        launchSafe {
            _isScanning.value = true
            try {
                val curSettings = runCatching { prefs.settingsFlow.first() }.getOrDefault(settings.value)
                val saved = syncPersistedFolderUris(curSettings)
                if (DeviceMusicScanner.hasAudioPermission(app)) {
                    runMediaStoreScan(silent = true, settingsOverride = curSettings)
                }
                if (saved.isNotEmpty()) {
                    runSafFoldersScan(saved = saved, curSettings = curSettings, silent = true)
                }
                refreshStorageStats()
                emitMessage("Library index rebuilt safely")
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun clearLibraryRecordsOnly() {
        launchSafe {
            playback.clearQueue()
            repository.clearLibraryRecordsOnly()
            refreshStorageStats()
            emitMessage("Cleared library index (source audio files untouched)")
        }
    }

    fun exportSettingsUri(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = prefs.exportSettingsJson()
                    val out = app.contentResolver.openOutputStream(uri) ?: return@runCatching false
                    out.bufferedWriter().use { it.write(raw) }
                    true
                }.getOrDefault(false)
            }
            emitMessage(if (ok) "Exported VelvetWave settings JSON" else "Failed to export settings")
        }
    }

    fun previewSettingsImportUri(uri: Uri) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = app.contentResolver.openInputStream(uri)?.use {
                        com.example.domain.BoundedStreamReader.readUtf8(
                            it,
                            maxBytes = com.example.domain.BoundedStreamReader.SETTINGS_IMPORT_MAX_BYTES,
                            truncate = false
                        )
                    } ?: throw IllegalStateException("Empty file")
                    prefs.parseAndValidateSettingsBundle(raw).getOrThrow()
                }
            }
            res.onSuccess { pair ->
                _pendingSettingsImport.value = pair
            }.onFailure { err ->
                emitMessage("Invalid settings file: ${err.localizedMessage ?: "parse error"}")
            }
        }
    }

    fun confirmSettingsImport() {
        val pending = _pendingSettingsImport.value ?: return
        viewModelScope.launch {
            prefs.applyImportedSettingsBundle(pending.first)
            _pendingSettingsImport.value = null
            emitMessage("Settings imported cleanly")
        }
    }

    fun dismissSettingsImport() {
        _pendingSettingsImport.value = null
    }

    fun previewBackupUri(uri: Uri) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = app.contentResolver.openInputStream(uri)?.use {
                        com.example.domain.BoundedStreamReader.readUtf8(
                            it,
                            maxBytes = com.example.domain.BoundedStreamReader.BACKUP_IMPORT_MAX_BYTES,
                            truncate = false
                        )
                    } ?: return@runCatching null
                    PlaylistCodec.tryParseFullBackup(raw)
                }.getOrNull()
            }
            if (parsed != null) {
                _pendingBackupPreview.value = parsed
            } else {
                emitMessage("Invalid or corrupted VelvetWave backup file")
            }
        }
    }

    fun confirmBackupRestore(
        strategy: RestoreStrategy,
        includeSettings: Boolean,
        includeTracks: Boolean,
        includePlaylists: Boolean,
        includeSmart: Boolean,
        includeEq: Boolean
    ) {
        val backup = _pendingBackupPreview.value ?: return
        launchSafe {
            repository.restoreBackupSelective(
                backup = backup,
                strategy = strategy,
                includeSettings = includeSettings,
                includeTracks = includeTracks,
                includePlaylists = includePlaylists,
                includeSmartPlaylists = includeSmart,
                includeEqPresets = includeEq
            )
            _pendingBackupPreview.value = null
            refreshStorageStats()
            emitMessage("Backup restored (${strategy.label})")
        }
    }

    fun dismissBackupPreview() {
        _pendingBackupPreview.value = null
    }

    fun exportDiagnosticReportUri(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val report = StorageAndDiagnosticsManager.buildDiagnosticReport(
                        settings = settings.value,
                        signalPath = signalPathInfo.value,
                        eqState = equalizerState.value,
                        outputDevices = outputDevices.value,
                        storage = storageBreakdown.value,
                        indexedTrackCount = tracks.value.size
                    )
                    val out = app.contentResolver.openOutputStream(uri) ?: return@runCatching false
                    out.bufferedWriter().use { it.write(report) }
                    true
                }.getOrDefault(false)
            }
            emitMessage(if (ok) "Exported diagnostic report" else "Failed to export diagnostics")
        }
    }

    // Intelligent Home Actions & Queue Safety
    fun requestSafePlayQueue(
        title: String,
        subtitle: String,
        tracksToPlay: List<TrackEntity>,
        startIndex: Int = 0,
        sourceLabel: String = "",
        view: View? = null
    ): Boolean {
        val available = tracksToPlay.filterNot { it.id in _unavailableTrackIds.value }
        if (available.isEmpty()) {
            emitMessage("Selected tracks are unavailable on storage")
            return false
        }
        val currentQueue = playbackState.value.queue
        val hasActiveContext = currentQueue.isNotEmpty() && playbackState.value.currentTrack != null
        return if (!hasActiveContext) {
            playQueue(available, startIndex.coerceIn(0, available.lastIndex), view)
            true
        } else {
            _pendingQueueConfirmation.value = PendingQueueConfirmation(
                title = title,
                subtitle = subtitle,
                tracks = available,
                startIndex = startIndex.coerceIn(0, available.lastIndex),
                sourceLabel = sourceLabel
            )
            false
        }
    }

    fun confirmReplaceQueue(view: View? = null) {
        val pending = _pendingQueueConfirmation.value ?: return
        _pendingQueueConfirmation.value = null
        playQueue(pending.tracks, pending.startIndex, view)
    }

    fun confirmPlayNextQueue(view: View? = null) {
        val pending = _pendingQueueConfirmation.value ?: return
        _pendingQueueConfirmation.value = null
        haptics.tick(view)
        playback.playNextBatch(pending.tracks)
        val count = pending.tracks.size
        emitMessage("Queued $count ${if (count == 1) "song" else "songs"} to play next")
    }

    fun confirmAppendQueue(view: View? = null) {
        val pending = _pendingQueueConfirmation.value ?: return
        _pendingQueueConfirmation.value = null
        haptics.tick(view)
        playback.addToQueueBatch(pending.tracks)
        val count = pending.tracks.size
        emitMessage("Added $count ${if (count == 1) "song" else "songs"} to queue")
    }

    fun dismissQueueConfirmation() {
        _pendingQueueConfirmation.value = null
    }

    fun resumeContinueListening(view: View? = null) {
        val candidate = homeDashboardState.value.continueListening ?: return
        if (!candidate.isFileAvailable) {
            emitMessage("Track file is currently unavailable on storage")
            return
        }
        val pb = playbackState.value
        if (pb.currentTrack?.id == candidate.track.id) {
            togglePlayPause(view)
        } else {
            val queue = candidate.queueTracks.ifEmpty { listOf(candidate.track) }
            val startIndex = queue.indexOfFirst { it.id == candidate.track.id }.coerceAtLeast(0)
            playQueue(
                queue = queue,
                startIndex = startIndex,
                view = view,
                startPositionMs = candidate.savedPositionMs
            )
        }
    }

    fun refreshHomeRecommendations() {
        _homeRefreshSeed.update { it + 1 }
    }

    fun toggleHomeSectionVisibility(sectionId: HomeSectionId) {
        updateSettings { cur ->
            val hidden = cur.hiddenHomeSections.toMutableList()
            if (sectionId in hidden) hidden.remove(sectionId) else hidden.add(sectionId)
            cur.copy(hiddenHomeSections = hidden)
        }
    }

    fun moveHomeSection(sectionId: HomeSectionId, delta: Int) {
        updateSettings { cur ->
            val order = (cur.homeSectionOrder + HomeSectionId.entries).distinct().toMutableList()
            val idx = order.indexOf(sectionId)
            val target = (idx + delta).coerceIn(0, order.lastIndex)
            if (idx >= 0 && target != idx) {
                val item = order.removeAt(idx)
                order.add(target, item)
            }
            cur.copy(homeSectionOrder = order)
        }
    }

    fun restoreDefaultHomeLayout() {
        updateSettings { cur ->
            cur.copy(
                homeSectionOrder = HomeSectionId.entries,
                hiddenHomeSections = HomeSectionId.defaultHiddenSections(),
                homeSectionsInitialized = true,
                homeCompactDensity = false,
                homeShowInsights = true,
                homeQuickActionsOrder = HomeQuickActionId.entries
            )
        }
        emitMessage("Restored default Home layout")
    }

    fun setHomeCompactDensity(compact: Boolean) {
        updateSettings { it.copy(homeCompactDensity = compact) }
    }

    fun setHomeShowInsights(show: Boolean) {
        updateSettings { it.copy(homeShowInsights = show) }
    }

    fun toggleRecommendationType(typeKey: String) {
        updateSettings { cur ->
            val disabled = cur.disabledRecommendationTypes.toMutableList()
            if (typeKey in disabled) disabled.remove(typeKey) else disabled.add(typeKey)
            cur.copy(disabledRecommendationTypes = disabled)
        }
    }

    fun dismissRecommendationCard(cardId: String) {
        updateSettings { cur ->
            val dismissed = (cur.dismissedRecommendationIds + cardId).distinct()
            cur.copy(dismissedRecommendationIds = dismissed)
        }
        emitMessage("Hidden from Home recommendations")
    }

    fun excludeTrackFromRecommendations(trackId: String, title: String) {
        updateSettings { cur ->
            cur.copy(excludedTrackIds = (cur.excludedTrackIds + trackId).distinct())
        }
        emitMessage("Excluded \"$title\" from suggestions (file kept)")
    }

    fun excludeArtistFromRecommendations(artist: String) {
        updateSettings { cur ->
            cur.copy(excludedArtists = (cur.excludedArtists + artist).distinct())
        }
        emitMessage("Excluded artist \"$artist\" from suggestions")
    }

    fun excludeAlbumFromRecommendations(album: String) {
        updateSettings { cur ->
            cur.copy(excludedAlbums = (cur.excludedAlbums + album).distinct())
        }
        emitMessage("Excluded album \"$album\" from suggestions")
    }

    fun excludeGenreFromRecommendations(genre: String) {
        updateSettings { cur ->
            cur.copy(excludedGenres = (cur.excludedGenres + genre).distinct())
        }
        emitMessage("Excluded genre \"$genre\" from suggestions")
    }

    fun resetRecommendationPreferences() {
        updateSettings { cur ->
            cur.copy(
                disabledRecommendationTypes = emptyList(),
                dismissedRecommendationIds = emptyList(),
                excludedTrackIds = emptyList(),
                excludedArtists = emptyList(),
                excludedAlbums = emptyList(),
                excludedGenres = emptyList()
            )
        }
        _homeRefreshSeed.update { it + 1 }
        emitMessage("Reset recommendation filters & exclusions")
    }

    fun markAlbumJourneyComplete(albumName: String, artistName: String, complete: Boolean) {
        val key = "$albumName|$artistName"
        updateSettings { cur ->
            val list = cur.completedAlbumKeys.toMutableList()
            if (complete) {
                if (key !in list) list.add(key)
            } else {
                list.remove(key)
            }
            cur.copy(completedAlbumKeys = list)
        }
    }

    fun generateQuickMixPreview(config: QuickMixConfig, seedOverride: Int = _homeRefreshSeed.value): List<TrackEntity> =
        IntelligentHomeEngine.generateQuickMix(
            tracks = tracks.value,
            config = config,
            settings = settings.value,
            unavailableTrackIds = _unavailableTrackIds.value,
            refreshSeed = seedOverride
        )

    fun generateLocalRadioPreview(config: LocalRadioConfig, seedOverride: Int = _homeRefreshSeed.value): LocalRadioResult =
        IntelligentHomeEngine.generateLocalRadio(
            allTracks = tracks.value,
            playlists = playlists.value,
            config = config,
            settings = settings.value,
            unavailableTrackIds = _unavailableTrackIds.value,
            refreshSeed = seedOverride
        )

    fun generateSessionPreview(config: SessionBuilderConfig, seedOverride: Int = _homeRefreshSeed.value): SessionBuilderResult =
        IntelligentHomeEngine.generateSession(
            allTracks = tracks.value,
            playlists = playlists.value,
            config = config,
            settings = settings.value,
            unavailableTrackIds = _unavailableTrackIds.value,
            refreshSeed = seedOverride
        )

    fun searchLocalLibrary(query: String): LocalSearchResults =
        IntelligentHomeEngine.searchLocalLibrary(
            query = query,
            tracks = tracks.value,
            albums = albums.value,
            artists = artists.value,
            genres = genres.value,
            playlists = playlists.value,
            smartPlaylists = smartPlaylists.value
        )

    private fun resolveFileName(uri: Uri): String {
        app.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx) ?: "playlist"
        }
        return uri.lastPathSegment ?: "playlist"
    }

    private fun emitMessage(message: String) {
        _snackbarEvents.trySend(message)
    }

    override fun onCleared() {
        mediaStoreObserver.stop()
        // PlaybackController and AudioDeviceMonitor are Application-scoped singletons;
        // only detach UI-bound ticker work here so rotation or Activity recreation never kills them.
        playback.onUiDetached()
        super.onCleared()
    }
}
