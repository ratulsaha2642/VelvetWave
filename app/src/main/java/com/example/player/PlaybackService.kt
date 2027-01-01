package com.example.player

import android.content.ComponentCallbacks2
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Metadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.upstream.DefaultAllocator
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.example.R
import com.example.VelvetWaveApp
import com.example.domain.AudioCodecCatalog
import com.example.domain.DevicePerformanceProfile
import com.example.domain.LiveAudioFormat
import com.example.settings.AudioFocusBehavior
import com.example.settings.DebugLogLevel
import com.example.settings.ReplayGainMode
import com.example.settings.StorageAndDiagnosticsManager
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground MediaSessionService managing the shared Media3 ExoPlayer instance,
 * dual-deck overlap crossfade (with low-RAM single-player fallback), background
 * playback lifecycle, notification integration, and system playback resumption.
 */
class PlaybackService : MediaLibraryService() {

    companion object {
        const val ACTION_CROSSFADE_SKIP_NEXT = "com.example.velvetwave.ACTION_CROSSFADE_SKIP_NEXT"
        val CMD_CROSSFADE_SKIP_NEXT = SessionCommand(ACTION_CROSSFADE_SKIP_NEXT, Bundle.EMPTY)
        private const val MAX_REPLAY_GAIN_CACHE_ENTRIES = 1_000
    }

    private data class PlaybackSettingsSnapshot(
        val continuePlayingMinimized: Boolean,
        val restoreAfterProcessRecreation: Boolean,
        val crossfadeEnabled: Boolean,
        val crossfadeSeconds: Int,
        val fadeOutEnabled: Boolean,
        val fadeDurationSeconds: Int,
        val isMuted: Boolean,
        val volumeLevel: Float,
        val replayGainMode: ReplayGainMode,
        val softClippingProtection: Boolean,
        val skipSilenceEnabled: Boolean,
        val autoplayNextTrack: Boolean,
        val preservePitch: Boolean,
        val playbackSpeed: Float,
        val playbackPitch: Float,
        val pauseOnHeadphoneDisconnect: Boolean,
        val otherAppAudioBehavior: AudioFocusBehavior,
        val pauseDuringPhoneCall: Boolean,
        val loudnessNormalization: Boolean,
        val ecoHiFiMode: Boolean,
        val outputGainDb: Float
    )

    private var mediaSession: MediaLibrarySession? = null
    private var exoPlayer: ExoPlayer? = null
    private var standbyPlayer: ExoPlayer? = null
    private var activeDeckListener: Player.Listener? = null
    private var outgoingFocusPlayer: ExoPlayer? = null
    private var outgoingFocusListener: Player.Listener? = null
    private val serviceExceptionHandler = CoroutineExceptionHandler { _, err ->
        StorageAndDiagnosticsManager.logEvent(
            DebugLogLevel.ERRORS,
            "PlaybackService",
            "Recovered service coroutine failure: ${err.localizedMessage ?: err.javaClass.simpleName}"
        )
    }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + serviceExceptionHandler)

    private lateinit var appRef: VelvetWaveApp
    private lateinit var performanceProfile: DevicePerformanceProfile
    private val musicAudioAttributes = AudioAttributes.Builder()
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .setUsage(C.USAGE_MEDIA)
        .build()

    private var crossfadeJob: Job? = null
    private var crossfadeMonitorJob: Job? = null

    @Volatile
    private var isCrossfading: Boolean = false

    @Volatile
    private var tailFadeActive: Boolean = false

    @Volatile
    private var continuePlayingMinimized: Boolean = true

    @Volatile
    private var restoreAfterProcessRecreation: Boolean = true

    @Volatile
    private var crossfadeEnabled: Boolean = false

    @Volatile
    private var crossfadeSeconds: Int = 0

    @Volatile
    private var fadeOutEnabled: Boolean = false

    @Volatile
    private var fadeDurationSeconds: Int = 2

    @Volatile
    private var desiredMasterVolume: Float = 1.0f

    @Volatile
    private var isMuted: Boolean = false

    @Volatile
    private var currentHandleFocus: Boolean = true

    @Volatile
    private var currentOffloadEnabled: Boolean = false

    @Volatile
    private var currentSkipSilence: Boolean = false

    @Volatile
    private var currentPauseAtEnd: Boolean = false

    @Volatile
    private var currentHandleNoisy: Boolean = true

    @Volatile
    private var currentPlaybackParams: PlaybackParameters = PlaybackParameters.DEFAULT

    @Volatile
    private var replayGainMode: ReplayGainMode = ReplayGainMode.TRACK

    @Volatile
    private var softClippingProtection: Boolean = true

    @Volatile
    private var effectiveTargetVolume: Float = 1.0f

    private val replayGainCache = ConcurrentHashMap<String, ReplayGainInfo>()
    private var lastAutoCrossfadeMediaId: String? = null

    private fun targetVolumeForMediaId(mediaId: String?): Float {
        val info = mediaId?.let { replayGainCache[it] }
        return ReplayGainEngine.computeVolume(
            masterVolume = desiredMasterVolume,
            isMuted = isMuted,
            replayGainMode = replayGainMode,
            ecoHiFiMode = currentOffloadEnabled,
            trackGainDb = info?.trackGainDb,
            albumGainDb = info?.albumGainDb,
            peakLinear = info?.peakLinear,
            softClippingProtection = softClippingProtection
        ).deckVolume
    }

    private fun refreshActiveDeckReplayGainVolume() {
        val active = exoPlayer ?: return
        val mediaId = runCatching { active.currentMediaItem?.mediaId }.getOrNull()
        val nextVol = targetVolumeForMediaId(mediaId)
        effectiveTargetVolume = nextVol
        if (!isCrossfading && !tailFadeActive) {
            runCatching { active.volume = nextVol }
        }
    }

    private fun handleExtractedReplayGain(mediaId: String?, info: ReplayGainInfo?) {
        if (mediaId.isNullOrBlank() || info == null || !info.hasAnyTag) return
        val existing = replayGainCache[mediaId]
        val merged = ReplayGainInfo(
            trackGainDb = info.trackGainDb ?: existing?.trackGainDb,
            albumGainDb = info.albumGainDb ?: existing?.albumGainDb,
            peakLinear = info.peakLinear ?: existing?.peakLinear
        )
        if (merged == existing) return
        if (replayGainCache.size >= MAX_REPLAY_GAIN_CACHE_ENTRIES && !replayGainCache.containsKey(mediaId)) {
            val activeId = runCatching { exoPlayer?.currentMediaItem?.mediaId }.getOrNull()
            val activeEntry = activeId?.let { replayGainCache[it] }
            replayGainCache.clear()
            if (activeId != null && activeEntry != null) replayGainCache[activeId] = activeEntry
        }
        replayGainCache[mediaId] = merged
        refreshActiveDeckReplayGainVolume()
        serviceScope.launch(Dispatchers.IO) {
            appRef.musicRepository.updateTrackReplayGain(
                trackId = mediaId,
                trackDb = merged.trackGainDb,
                albumDb = merged.albumGainDb,
                peak = merged.peakLinear
            )
        }
    }

    @OptIn(UnstableApi::class)
    private fun createDeckPlayer(handleAudioFocus: Boolean): ExoPlayer {
        val segmentBytes = if (performanceProfile.isLowEnd) 16 * 1024 else C.DEFAULT_BUFFER_SEGMENT_SIZE
        val loadControl = DefaultLoadControl.Builder()
            .setAllocator(DefaultAllocator(true, segmentBytes))
            .setBufferDurationsMs(
                performanceProfile.exoMinBufferMs,
                performanceProfile.exoMaxBufferMs,
                performanceProfile.exoBufferForPlaybackMs,
                performanceProfile.exoBufferForPlaybackAfterRebufferMs
            )
            .setTargetBufferBytes(performanceProfile.exoTargetBufferBytes)
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(performanceProfile.exoBackBufferMs, false)
            .build()

        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)

        return ExoPlayer.Builder(this, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(musicAudioAttributes, handleAudioFocus)
            .setHandleAudioBecomingNoisy(currentHandleNoisy)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
            .apply {
                applyConfigToPlayer(this, applyFocus = handleAudioFocus)
            }
    }

    @OptIn(UnstableApi::class)
    private fun applyConfigToPlayer(player: ExoPlayer, applyFocus: Boolean) {
        val mode = if (currentOffloadEnabled) {
            AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
        } else {
            AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
        }
        val offloadPrefs = AudioOffloadPreferences.Builder()
            .setAudioOffloadMode(mode)
            .build()
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setAudioOffloadPreferences(offloadPrefs)
            .build()
        player.skipSilenceEnabled = currentSkipSilence
        player.pauseAtEndOfMediaItems = currentPauseAtEnd
        player.playbackParameters = currentPlaybackParams
        player.setHandleAudioBecomingNoisy(currentHandleNoisy)
        if (applyFocus) {
            player.setAudioAttributes(musicAudioAttributes, currentHandleFocus)
        }
    }

    @OptIn(UnstableApi::class)
    private fun attachActiveDeckListener(player: ExoPlayer) {
        activeDeckListener?.let { prev ->
            runCatching { exoPlayer?.removeListener(prev) }
            runCatching { standbyPlayer?.removeListener(prev) }
        }
        val listener = object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                if (exoPlayer === player && audioSessionId > 0) {
                    appRef.audioEffectsManager.attachToAudioSession(audioSessionId)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (exoPlayer === player && playbackState == Player.STATE_READY && player.audioSessionId > 0) {
                    appRef.audioEffectsManager.attachToAudioSession(player.audioSessionId)
                }
                if (exoPlayer === player) {
                    if (playbackState == Player.STATE_ENDED || playbackState == Player.STATE_IDLE) {
                        stopCrossfadeMonitor()
                    } else {
                        updateCrossfadeMonitorState()
                    }
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (exoPlayer !== player) return
                if (isPlaying) {
                    updateCrossfadeMonitorState()
                } else {
                    stopCrossfadeMonitor()
                    if (!isCrossfading && standbyPlayer != null) {
                        releaseStandbyPlayer()
                    }
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (exoPlayer === player && !playWhenReady && isCrossfading) {
                    cancelActiveCrossfade(restoreVolume = true)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (exoPlayer === player) {
                    lastAutoCrossfadeMediaId = null
                    val nextVol = targetVolumeForMediaId(mediaItem?.mediaId)
                    effectiveTargetVolume = nextVol
                    if (tailFadeActive) {
                        tailFadeActive = false
                    }
                    if (!isCrossfading) {
                        runCatching { player.volume = nextVol }
                    }
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK && isCrossfading) {
                        cancelActiveCrossfade(restoreVolume = true)
                    }
                    updateCrossfadeMonitorState()
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                if (exoPlayer === player && reason == Player.DISCONTINUITY_REASON_SEEK && !isCrossfading) {
                    updateCrossfadeMonitorState()
                }
            }

            @OptIn(UnstableApi::class)
            override fun onMetadata(metadata: Metadata) {
                if (exoPlayer === player) {
                    val mediaId = player.currentMediaItem?.mediaId ?: return
                    if (replayGainCache[mediaId]?.hasAnyTag == true) return
                    val info = ReplayGainEngine.extractFromMedia3Metadata(metadata)
                    handleExtractedReplayGain(mediaId, info)
                }
            }

            @OptIn(UnstableApi::class)
            override fun onTracksChanged(tracks: Tracks) {
                if (exoPlayer !== player) return
                val mediaId = player.currentMediaItem?.mediaId ?: return
                val shouldExtractRg = replayGainCache[mediaId]?.hasAnyTag != true
                var publishedFormat = false
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_AUDIO && !publishedFormat) {
                        for (i in 0 until group.length) {
                            if (group.isTrackSelected(i) || i == 0) {
                                val fmt = group.getTrackFormat(i)
                                val mime = fmt.sampleMimeType.orEmpty()
                                val codecs = fmt.codecs.orEmpty()
                                val resolvedCodec = AudioCodecCatalog.codecFromMime(mime, codecs)
                                val bps = when {
                                    fmt.averageBitrate > 0 -> fmt.averageBitrate
                                    fmt.bitrate > 0 -> fmt.bitrate
                                    fmt.peakBitrate > 0 -> fmt.peakBitrate
                                    else -> 0
                                }
                                appRef.audioEffectsManager.updateLiveAudioFormat(
                                    LiveAudioFormat(
                                        mediaId = mediaId,
                                        codec = resolvedCodec,
                                        sampleMimeType = mime,
                                        codecsString = codecs,
                                        sampleRateHz = fmt.sampleRate.coerceAtLeast(0),
                                        bitDepth = AudioCodecCatalog.bitDepthFromPcmEncoding(fmt.pcmEncoding),
                                        bitrateKbps = if (bps > 0) bps / 1000 else 0,
                                        channelCount = fmt.channelCount.coerceAtLeast(0)
                                    )
                                )
                                publishedFormat = true
                                break
                            }
                        }
                    }
                    if (shouldExtractRg) {
                        for (i in 0 until group.length) {
                            val fmtMetadata = group.getTrackFormat(i).metadata ?: continue
                            val info = ReplayGainEngine.extractFromMedia3Metadata(fmtMetadata)
                            if (info != null) {
                                handleExtractedReplayGain(mediaId, info)
                            }
                        }
                    }
                }
            }
        }
        activeDeckListener = listener
        player.addListener(listener)
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val app = applicationContext as? VelvetWaveApp ?: run {
            stopSelf()
            return
        }
        appRef = app
        performanceProfile = app.performanceProfile

        setMediaNotificationProvider(MediaNotificationManager.buildNotificationProvider(this))

        val initialPlayer = createDeckPlayer(handleAudioFocus = currentHandleFocus)
        exoPlayer = initialPlayer
        attachActiveDeckListener(initialPlayer)

        serviceScope.launch {
            app.musicRepository.tracksFlow
                .map { list ->
                    val map = HashMap<String, ReplayGainInfo>()
                    for (t in list) {
                        if (t.replayGainTrackDb != null || t.replayGainAlbumDb != null || t.replayGainPeak != null) {
                            map[t.id] = ReplayGainInfo(
                                trackGainDb = t.replayGainTrackDb,
                                albumGainDb = t.replayGainAlbumDb,
                                peakLinear = t.replayGainPeak
                            )
                        }
                    }
                    map
                }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .collect { rgMap ->
                    val activeId = runCatching { exoPlayer?.currentMediaItem?.mediaId }.getOrNull()
                    val prevActiveRg = activeId?.let { replayGainCache[it] }
                    replayGainCache.clear()
                    var count = 0
                    for ((id, info) in rgMap) {
                        if (count >= MAX_REPLAY_GAIN_CACHE_ENTRIES && id != activeId) continue
                        replayGainCache[id] = info
                        count++
                    }
                    val nextActiveRg = activeId?.let { replayGainCache[it] }
                    if (prevActiveRg != nextActiveRg) {
                        refreshActiveDeckReplayGainVolume()
                    }
                }
        }

        serviceScope.launch {
            app.preferencesRepository.settingsFlow
                .map { it.ecoHiFiMode }
                .distinctUntilChanged()
                .collect { ecoMode ->
                    runCatching {
                        currentOffloadEnabled = ecoMode
                        val mode = if (ecoMode) {
                            AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                        } else {
                            AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED
                        }
                        val offloadPrefs = AudioOffloadPreferences.Builder()
                            .setAudioOffloadMode(mode)
                            .build()
                        exoPlayer?.let { p ->
                            p.trackSelectionParameters = p.trackSelectionParameters
                                .buildUpon()
                                .setAudioOffloadPreferences(offloadPrefs)
                                .build()
                        }
                        refreshActiveDeckReplayGainVolume()
                    }
                }
        }

        serviceScope.launch {
            var lastSkipSilence: Boolean? = null
            var lastPauseAtEnd: Boolean? = null
            var lastHandleNoisy: Boolean? = null
            var lastHandleFocus: Boolean? = null
            var lastSpeed: Float? = null
            var lastPitch: Float? = null
            var lastGainKey: Triple<Boolean, Float, ReplayGainMode>? = null
            var lastSoftClip: Boolean? = null
            app.preferencesRepository.settingsFlow
                .map { s ->
                    PlaybackSettingsSnapshot(
                        continuePlayingMinimized = s.continuePlayingMinimized,
                        restoreAfterProcessRecreation = s.restoreAfterProcessRecreation,
                        crossfadeEnabled = s.crossfadeEnabled,
                        crossfadeSeconds = s.crossfadeSeconds,
                        fadeOutEnabled = s.fadeOutEnabled,
                        fadeDurationSeconds = s.fadeDurationSeconds,
                        isMuted = s.isMuted,
                        volumeLevel = s.volumeLevel,
                        replayGainMode = s.replayGainMode,
                        softClippingProtection = s.softClippingProtection,
                        skipSilenceEnabled = s.skipSilenceEnabled,
                        autoplayNextTrack = s.autoplayNextTrack,
                        preservePitch = s.preservePitch,
                        playbackSpeed = s.playbackSpeed,
                        playbackPitch = s.playbackPitch,
                        pauseOnHeadphoneDisconnect = s.pauseOnHeadphoneDisconnect,
                        otherAppAudioBehavior = s.otherAppAudioBehavior,
                        pauseDuringPhoneCall = s.pauseDuringPhoneCall,
                        loudnessNormalization = s.loudnessNormalization,
                        ecoHiFiMode = s.ecoHiFiMode,
                        outputGainDb = s.outputGainDb
                    )
                }
                .distinctUntilChanged()
                .collect { s ->
                    runCatching {
                        val active = exoPlayer ?: return@runCatching
                        continuePlayingMinimized = s.continuePlayingMinimized
                        restoreAfterProcessRecreation = s.restoreAfterProcessRecreation
                        crossfadeEnabled = s.crossfadeEnabled
                        crossfadeSeconds = s.crossfadeSeconds
                        fadeOutEnabled = s.fadeOutEnabled
                        fadeDurationSeconds = s.fadeDurationSeconds
                        isMuted = s.isMuted
                        desiredMasterVolume = if (s.isMuted) 0f else s.volumeLevel
                        replayGainMode = s.replayGainMode
                        softClippingProtection = s.softClippingProtection

                        val gainKey = Triple(s.isMuted, desiredMasterVolume, s.replayGainMode)
                        if (lastGainKey != gainKey || lastSoftClip != s.softClippingProtection) {
                            lastGainKey = gainKey
                            lastSoftClip = s.softClippingProtection
                            refreshActiveDeckReplayGainVolume()
                        }

                        if (!crossfadeEnabled || crossfadeSeconds <= 0 || s.ecoHiFiMode || performanceProfile.isExtremeLow) {
                            if (isCrossfading) cancelActiveCrossfade(restoreVolume = true)
                            releaseStandbyPlayer()
                        }
                        updateCrossfadeMonitorState()

                        if (lastSkipSilence != s.skipSilenceEnabled) {
                            lastSkipSilence = s.skipSilenceEnabled
                            currentSkipSilence = s.skipSilenceEnabled
                            active.skipSilenceEnabled = s.skipSilenceEnabled
                        }
                        val pauseAtEnd = !s.autoplayNextTrack
                        if (lastPauseAtEnd != pauseAtEnd) {
                            lastPauseAtEnd = pauseAtEnd
                            currentPauseAtEnd = pauseAtEnd
                            active.pauseAtEndOfMediaItems = pauseAtEnd
                        }
                        val effectivePitch = if (s.preservePitch) 1.0f else s.playbackPitch
                        if (lastSpeed != s.playbackSpeed || lastPitch != effectivePitch) {
                            lastSpeed = s.playbackSpeed
                            lastPitch = effectivePitch
                            val params = PlaybackParameters(s.playbackSpeed, effectivePitch)
                            currentPlaybackParams = params
                            active.playbackParameters = params
                        }
                        if (lastHandleNoisy != s.pauseOnHeadphoneDisconnect) {
                            lastHandleNoisy = s.pauseOnHeadphoneDisconnect
                            currentHandleNoisy = s.pauseOnHeadphoneDisconnect
                            active.setHandleAudioBecomingNoisy(s.pauseOnHeadphoneDisconnect)
                        }
                        val handleFocus = s.otherAppAudioBehavior != AudioFocusBehavior.FOLLOW_SYSTEM ||
                            s.pauseDuringPhoneCall
                        if (lastHandleFocus != handleFocus) {
                            lastHandleFocus = handleFocus
                            currentHandleFocus = handleFocus
                            if (!isCrossfading) {
                                active.setAudioAttributes(musicAudioAttributes, handleFocus)
                            }
                        }
                        app.audioEffectsManager.setLoudnessNormalization(s.loudnessNormalization && !s.ecoHiFiMode)
                        app.audioEffectsManager.setOutputGainAndProtection(s.outputGainDb, s.softClippingProtection)
                    }
                }
        }

        val sessionActivityIntent = MediaNotificationManager.buildSessionActivityIntent(this)

        val callback = object : MediaLibrarySession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS
                    .buildUpon()
                    .add(CMD_CROSSFADE_SKIP_NEXT)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailablePlayerCommands(MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onGetLibraryRoot(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<MediaItem>> {
                return Futures.immediateFuture(
                    LibraryResult.ofItem(VelvetMediaBrowseTree.buildRootItem(), params)
                )
            }

            override fun onGetChildren(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                parentId: String,
                page: Int,
                pageSize: Int,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                serviceScope.launch(Dispatchers.IO) {
                    val result = runCatching {
                        val tracks = app.musicRepository.tracksFlow.first()
                        val playlists = app.musicRepository.playlistsFlow.first()
                        val children = VelvetMediaBrowseTree.getChildren(
                            parentId = parentId,
                            tracks = tracks,
                            playlists = playlists,
                            page = page,
                            pageSize = pageSize
                        )
                        LibraryResult.ofItemList(ImmutableList.copyOf(children), params)
                    }.getOrElse {
                        LibraryResult.ofError(SessionError.ERROR_IO)
                    }
                    future.set(result)
                }
                return future
            }

            override fun onGetItem(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                mediaId: String
            ): ListenableFuture<LibraryResult<MediaItem>> {
                val future = SettableFuture.create<LibraryResult<MediaItem>>()
                serviceScope.launch(Dispatchers.IO) {
                    val result = runCatching {
                        val tracks = app.musicRepository.tracksFlow.first()
                        val playlists = app.musicRepository.playlistsFlow.first()
                        val item = VelvetMediaBrowseTree.getItemById(mediaId, tracks, playlists)
                        if (item != null) LibraryResult.ofItem(item, null)
                        else LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
                    }.getOrElse {
                        LibraryResult.ofError(SessionError.ERROR_IO)
                    }
                    future.set(result)
                }
                return future
            }

            override fun onSearch(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                query: String,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<Void>> {
                val future = SettableFuture.create<LibraryResult<Void>>()
                serviceScope.launch(Dispatchers.IO) {
                    val count = runCatching {
                        val tracks = app.musicRepository.tracksFlow.first()
                        VelvetMediaBrowseTree.searchTracks(query, tracks).size
                    }.getOrDefault(0)
                    runCatching { session.notifySearchResultChanged(browser, query, count, params) }
                    future.set(LibraryResult.ofVoid(params))
                }
                return future
            }

            override fun onGetSearchResult(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                query: String,
                page: Int,
                pageSize: Int,
                params: LibraryParams?
            ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
                serviceScope.launch(Dispatchers.IO) {
                    val result = runCatching {
                        val tracks = app.musicRepository.tracksFlow.first()
                        val hits = VelvetMediaBrowseTree.searchTracks(query, tracks, pageSize)
                        LibraryResult.ofItemList(ImmutableList.copyOf(hits), params)
                    }.getOrElse {
                        LibraryResult.ofError(SessionError.ERROR_IO)
                    }
                    future.set(result)
                }
                return future
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == ACTION_CROSSFADE_SKIP_NEXT) {
                    val active = exoPlayer
                    if (active != null &&
                        crossfadeEnabled &&
                        crossfadeSeconds > 0 &&
                        !performanceProfile.isExtremeLow &&
                        active.isPlaying &&
                        active.hasNextMediaItem() &&
                        !isCrossfading
                    ) {
                        val nextIdx = active.nextMediaItemIndex
                        if (nextIdx != C.INDEX_UNSET) {
                            val blendMs = (crossfadeSeconds.coerceIn(1, 3) * 1_000L)
                            startDualDeckCrossfade(active, nextIdx, blendMs)
                            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                        }
                    }
                    // Fallback clean instant skip if crossfade precondition is not met
                    active?.let { p ->
                        runCatching {
                            if (p.hasNextMediaItem()) p.seekToNextMediaItem()
                            if (p.playbackState == Player.STATE_IDLE) p.prepare()
                            if (!p.isPlaying) p.play()
                        }
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }

            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: MutableList<MediaItem>
            ): ListenableFuture<MutableList<MediaItem>> {
                val future = SettableFuture.create<MutableList<MediaItem>>()
                val needsDbLookup = mediaItems.any {
                    it.localConfiguration?.uri == null && it.requestMetadata.mediaUri == null
                }
                if (!needsDbLookup) {
                    val resolved = mediaItems.map { item ->
                        val uri = item.localConfiguration?.uri ?: item.requestMetadata.mediaUri
                        if (uri != null && item.localConfiguration?.uri == null) {
                            item.buildUpon().setUri(uri).build()
                        } else {
                            item
                        }
                    }.toMutableList()
                    return Futures.immediateFuture(resolved)
                }
                serviceScope.launch(Dispatchers.IO) {
                    val resolved = runCatching {
                        val tracks = app.musicRepository.tracksFlow.first()
                        mediaItems.mapNotNull { VelvetMediaBrowseTree.resolvePlayableItem(it, tracks) }.toMutableList()
                    }.getOrDefault(mutableListOf())
                    future.set(resolved)
                }
                return future
            }

            override fun onPlaybackResumption(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo
            ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
                val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
                serviceScope.launch {
                    runCatching { resolvePlaybackResumption(app) }
                        .onSuccess { future.set(it) }
                        .onFailure { future.setException(it) }
                }
                return future
            }
        }

        mediaSession = runCatching {
            MediaLibrarySession.Builder(this, initialPlayer, callback)
                .setSessionActivity(sessionActivityIntent)
                .build()
        }.onFailure { err ->
            StorageAndDiagnosticsManager.logEvent(
                DebugLogLevel.ERRORS,
                "PlaybackService",
                "MediaLibrarySession init failed: ${err.javaClass.simpleName}"
            )
        }.getOrNull()
    }

    private fun needsCrossfadeMonitor(): Boolean {
        val p = exoPlayer ?: return false
        return p.isPlaying &&
            !isCrossfading &&
            ((crossfadeEnabled && crossfadeSeconds > 0) || fadeOutEnabled)
    }

    private fun stopCrossfadeMonitor() {
        crossfadeMonitorJob?.cancel()
        crossfadeMonitorJob = null
    }

    private fun updateCrossfadeMonitorState() {
        if (needsCrossfadeMonitor()) {
            if (crossfadeMonitorJob?.isActive != true) {
                startCrossfadeMonitor()
            }
        } else {
            stopCrossfadeMonitor()
        }
    }

    private fun startCrossfadeMonitor() {
        crossfadeMonitorJob?.cancel()
        crossfadeMonitorJob = serviceScope.launch {
            while (isActive) {
                val p = exoPlayer
                if (p == null ||
                    !p.isPlaying ||
                    isCrossfading ||
                    !((crossfadeEnabled && crossfadeSeconds > 0) || fadeOutEnabled)
                ) {
                    break
                }
                val dur = p.duration
                val pos = p.currentPosition.coerceAtLeast(0L)
                var nextDelayMs = if (performanceProfile.isLowEnd) 120L else 80L
                if (dur > 0L) {
                    val nextIdx = p.nextMediaItemIndex
                    val hasNext = nextIdx != C.INDEX_UNSET && nextIdx in 0 until p.mediaItemCount
                    val curMediaId = p.currentMediaItem?.mediaId
                    if (CrossfadeEngine.shouldTriggerOverlapCrossfade(
                            crossfadeEnabled = crossfadeEnabled,
                            crossfadeSeconds = crossfadeSeconds,
                            isExtremeLowEnd = performanceProfile.isExtremeLow,
                            hasNextItem = hasNext,
                            repeatMode = p.repeatMode,
                            isPlaying = p.isPlaying,
                            durationMs = dur,
                            positionMs = pos
                        ) && curMediaId != lastAutoCrossfadeMediaId
                    ) {
                        lastAutoCrossfadeMediaId = curMediaId
                        val remainingMs = (dur - pos).coerceIn(500L, crossfadeSeconds * 1_000L)
                        startDualDeckCrossfade(p, nextIdx, remainingMs)
                        break
                    } else {
                        val tailVol = CrossfadeEngine.computeTailFadeVolume(
                            crossfadeEnabled = crossfadeEnabled,
                            crossfadeSeconds = crossfadeSeconds,
                            fadeOutEnabled = fadeOutEnabled,
                            fadeDurationSeconds = fadeDurationSeconds,
                            isExtremeLowEnd = performanceProfile.isExtremeLow,
                            masterVolume = effectiveTargetVolume,
                            isMuted = isMuted,
                            durationMs = dur,
                            positionMs = pos
                        )
                        if (tailVol != null) {
                            tailFadeActive = true
                            runCatching { p.volume = tailVol }
                        } else if (tailFadeActive) {
                            tailFadeActive = false
                            runCatching { p.volume = effectiveTargetVolume }
                        }
                        val fadeWindowMs = maxOf(
                            if (crossfadeEnabled && crossfadeSeconds > 0) crossfadeSeconds * 1_000L else 0L,
                            if (fadeOutEnabled) fadeDurationSeconds * 1_000L else 0L
                        )
                        val msUntilWindow = (dur - pos) - fadeWindowMs - 600L
                        if (msUntilWindow > 250L) {
                            nextDelayMs = minOf(if (performanceProfile.isLowEnd) 2_000L else 1_200L, msUntilWindow)
                        }
                    }
                } else {
                    nextDelayMs = 600L
                }
                delay(nextDelayMs)
            }
            crossfadeMonitorJob = null
        }
    }

    @OptIn(UnstableApi::class)
    private fun startDualDeckCrossfade(outgoing: ExoPlayer, nextMediaItemIndex: Int, durationMs: Long) {
        val count = outgoing.mediaItemCount
        if (nextMediaItemIndex !in 0 until count) return
        val items = ArrayList<MediaItem>(count)
        for (i in 0 until count) {
            items.add(outgoing.getMediaItemAt(i))
        }
        val nextMediaId = items.getOrNull(nextMediaItemIndex)?.mediaId
        val shuffleEnabled = outgoing.shuffleModeEnabled
        val repeatMode = outgoing.repeatMode
        val outTargetVol = targetVolumeForMediaId(runCatching { outgoing.currentMediaItem?.mediaId }.getOrNull())

        crossfadeJob?.cancel()
        isCrossfading = true
        tailFadeActive = false

        val incoming = try {
            standbyPlayer?.takeIf { it !== outgoing } ?: createDeckPlayer(handleAudioFocus = false)
        } catch (err: Throwable) {
            if (err is OutOfMemoryError) {
                runCatching { com.example.domain.AlbumPaletteExtractor.clearCache() }
                runCatching { com.example.widget.VelvetPlayerWidgetProvider.clearMemoryCaches() }
            }
            StorageAndDiagnosticsManager.logEvent(
                DebugLogLevel.ERRORS,
                "PlaybackService",
                "Dual-deck allocation failed; falling back to single-deck skip: ${err.javaClass.simpleName}"
            )
            exoPlayer = outgoing
            standbyPlayer = null
            isCrossfading = false
            runCatching {
                outgoing.volume = outTargetVol
                outgoing.seekTo(nextMediaItemIndex, 0L)
                if (!outgoing.isPlaying) outgoing.play()
            }
            return
        }
        standbyPlayer = outgoing
        exoPlayer = incoming

        runCatching {
            incoming.setAudioAttributes(musicAudioAttributes, false)
            applyConfigToPlayer(incoming, applyFocus = false)
            incoming.volume = 0f
            incoming.shuffleModeEnabled = shuffleEnabled
            incoming.repeatMode = repeatMode
            incoming.setMediaItems(items, nextMediaItemIndex, 0L)
            incoming.prepare()
            incoming.play()
        }.onFailure {
            exoPlayer = outgoing
            standbyPlayer = incoming
            isCrossfading = false
            runCatching { outgoing.volume = outTargetVol }
            return
        }

        detachOutgoingFocusListener()
        val focusGuard = object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady && isCrossfading &&
                    (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                        reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)
                ) {
                    runCatching { incoming.pause() }
                    cancelActiveCrossfade(restoreVolume = false)
                }
            }

            override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
                if (isCrossfading &&
                    playbackSuppressionReason == Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
                ) {
                    runCatching { incoming.pause() }
                    cancelActiveCrossfade(restoreVolume = false)
                }
            }
        }
        outgoingFocusPlayer = outgoing
        outgoingFocusListener = focusGuard
        runCatching { outgoing.addListener(focusGuard) }

        attachActiveDeckListener(incoming)
        runCatching { mediaSession?.setPlayer(incoming) }
        if (incoming.audioSessionId > 0) {
            appRef.audioEffectsManager.attachToAudioSession(incoming.audioSessionId)
        }

        crossfadeJob = serviceScope.launch {
            val startWallMs = System.currentTimeMillis()
            val safeDurMs = durationMs.coerceAtLeast(400L)
            val rampStepDelayMs = if (performanceProfile.isLowEnd) 65L else 40L
            try {
                while (isActive && isCrossfading) {
                    val elapsed = System.currentTimeMillis() - startWallMs
                    val fraction = (elapsed.toFloat() / safeDurMs.toFloat()).coerceIn(0f, 1f)
                    val (outNorm, inNorm) = CrossfadeEngine.equalPowerGains(fraction, 1.0f)
                    val liveInTarget = targetVolumeForMediaId(nextMediaId)
                    runCatching { outgoing.volume = (outNorm * outTargetVol).coerceIn(0f, 1f) }
                    runCatching { incoming.volume = (inNorm * liveInTarget).coerceIn(0f, 1f) }
                    if (fraction >= 1f || !incoming.playWhenReady) break
                    delay(rampStepDelayMs)
                }
            } finally {
                isCrossfading = false
                detachOutgoingFocusListener()
                val finalInVol = targetVolumeForMediaId(nextMediaId)
                effectiveTargetVolume = finalInVol
                runCatching {
                    outgoing.setAudioAttributes(musicAudioAttributes, false)
                    outgoing.pause()
                    outgoing.clearMediaItems()
                    outgoing.volume = desiredMasterVolume
                }
                if (standbyPlayer === outgoing && outgoing !== exoPlayer) {
                    releaseStandbyPlayer()
                }
                runCatching {
                    incoming.setAudioAttributes(musicAudioAttributes, currentHandleFocus)
                    incoming.volume = finalInVol
                    if (incoming.audioSessionId > 0) {
                        appRef.audioEffectsManager.attachToAudioSession(incoming.audioSessionId)
                    }
                }
                updateCrossfadeMonitorState()
            }
        }
    }

    private fun detachOutgoingFocusListener() {
        val listener = outgoingFocusListener ?: return
        runCatching { outgoingFocusPlayer?.removeListener(listener) }
        outgoingFocusListener = null
        outgoingFocusPlayer = null
    }

    private fun cancelActiveCrossfade(restoreVolume: Boolean) {
        isCrossfading = false
        detachOutgoingFocusListener()
        crossfadeJob?.cancel()
        crossfadeJob = null
        releaseStandbyPlayer()
        if (restoreVolume) {
            refreshActiveDeckReplayGainVolume()
            runCatching {
                exoPlayer?.let { active ->
                    active.setAudioAttributes(musicAudioAttributes, currentHandleFocus)
                    active.volume = effectiveTargetVolume
                }
            }
        }
    }

    private fun releaseStandbyPlayer() {
        runCatching {
            standbyPlayer?.let { sp ->
                if (sp !== exoPlayer) {
                    sp.pause()
                    sp.clearMediaItems()
                    sp.release()
                }
            }
        }
        standbyPlayer = null
    }

    @OptIn(UnstableApi::class)
    internal suspend fun resolvePlaybackResumption(app: VelvetWaveApp): MediaSession.MediaItemsWithStartPosition {
        val settings = app.preferencesRepository.settingsFlow.first()
        if (!settings.restoreAfterProcessRecreation) {
            throw UnsupportedOperationException("Playback resumption disabled")
        }
        val tracks = app.musicRepository.tracksFlow.first()
        if (tracks.isEmpty()) {
            throw UnsupportedOperationException("No tracks available to resume")
        }
        val hiddenTitle = getString(R.string.notification_hidden_title)
        val hiddenArtist = getString(R.string.notification_hidden_artist)
        val startIndex = tracks.indexOfFirst { it.id == settings.lastPlayedTrackId }
            .takeIf { it >= 0 } ?: 0
        val startPositionMs = if (settings.rememberPlaybackPosition) {
            settings.lastPositionMs.coerceAtLeast(0L)
        } else {
            0L
        }
        val windowRange = PlaybackController.QueueWindowPolicy.computeWindow(
            totalSize = tracks.size,
            targetIndex = startIndex,
            maxWindow = PlaybackController.QueueWindowPolicy.MAX_RESUMPTION_WINDOW
        )
        val windowTracks = tracks.subList(windowRange.first, windowRange.last + 1)
        val localStartIndex = (startIndex - windowRange.first).coerceIn(0, windowTracks.lastIndex)
        val mediaItems = windowTracks.map { track ->
            MediaNotificationManager.buildMediaItem(
                track = track,
                showTrackInfo = settings.notificationTrackInfo,
                showAlbumArtwork = settings.notificationAlbumArtwork,
                hiddenTitle = hiddenTitle,
                hiddenArtist = hiddenArtist
            )
        }
        return MediaSession.MediaItemsWithStartPosition(mediaItems, localStartIndex, startPositionMs)
    }

    internal val activeMediaSession: MediaLibrarySession?
        get() = mediaSession

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || !continuePlayingMinimized) {
            cancelActiveCrossfade(restoreVolume = false)
            runCatching { player?.pause() }
            stopSelf()
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && !isCrossfading) {
            releaseStandbyPlayer()
            if (replayGainCache.size > 200) {
                val activeId = runCatching { exoPlayer?.currentMediaItem?.mediaId }.getOrNull()
                val activeEntry = activeId?.let { replayGainCache[it] }
                replayGainCache.clear()
                if (activeId != null && activeEntry != null) {
                    replayGainCache[activeId] = activeEntry
                }
            }
        }
    }

    override fun onDestroy() {
        stopCrossfadeMonitor()
        cancelActiveCrossfade(restoreVolume = false)
        serviceScope.cancel()
        activeDeckListener?.let { listener ->
            runCatching { exoPlayer?.removeListener(listener) }
            runCatching { standbyPlayer?.removeListener(listener) }
            activeDeckListener = null
        }
        runCatching { (applicationContext as? VelvetWaveApp)?.audioEffectsManager?.releaseHardware(clearSessionFlow = false) }
        releaseStandbyPlayer()
        mediaSession?.run {
            runCatching { player.release() }
            runCatching { release() }
            mediaSession = null
        }
        exoPlayer = null
        super.onDestroy()
    }
}

