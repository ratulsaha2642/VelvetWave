package com.example.player

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.R
import com.example.data.MusicRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.TrackEntity
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.RepeatModeState
import com.example.domain.DevicePerformanceManager
import com.example.domain.DevicePerformanceProfile
import com.example.settings.ReplayGainMode
import com.example.widget.VelvetPlayerWidgetProvider
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackController(
    private val context: Context,
    private val repository: MusicRepository,
    private val preferences: PreferencesRepository,
    private val audioEffectsManager: AudioEffectsManager,
    private val audioDeviceMonitor: AudioDeviceMonitor,
    private val performanceProfile: DevicePerformanceProfile = DevicePerformanceManager.detect(context)
) {
    private data class ControllerSettingsKey(
        val ecoHiFiMode: Boolean,
        val crossfadeEnabled: Boolean,
        val crossfadeSeconds: Int,
        val fadeInEnabled: Boolean,
        val fadeOutEnabled: Boolean,
        val fadeDurationSeconds: Int,
        val preservePitch: Boolean,
        val stopWhenQueueEnds: Boolean,
        val autoplayNextTrack: Boolean,
        val rememberPlaybackPosition: Boolean,
        val restorePreviousQueue: Boolean,
        val continuePlayingMinimized: Boolean,
        val notificationTrackInfo: Boolean,
        val notificationAlbumArtwork: Boolean,
        val volumeLevel: Float,
        val isMuted: Boolean,
        val replayGainMode: ReplayGainMode,
        val softClippingProtection: Boolean,
        val playbackSpeed: Float,
        val playbackPitch: Float,
        val skipSilenceEnabled: Boolean,
        val sleepTimerFadeOutSeconds: Int
    )

    private data class WidgetStateKey(
        val trackId: String?,
        val title: String?,
        val artist: String?,
        val artworkKey: String?,
        val isFavorite: Boolean?,
        val isPlaying: Boolean,
        val shuffleEnabled: Boolean,
        val repeatMode: RepeatModeState,
        val progressBucket: Int
    )

    private val controllerExceptionHandler = CoroutineExceptionHandler { _, err ->
        _errors.trySend("Playback recovered: ${err.localizedMessage ?: "internal state"}")
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + controllerExceptionHandler)

    private val _state = MutableStateFlow(PlayerPlaybackState())
    val state: StateFlow<PlayerPlaybackState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgress())
    val progressFlow: StateFlow<PlaybackProgress> = _progress.asStateFlow()

    private val _errors = Channel<String>(Channel.BUFFERED)
    val errors = _errors.receiveAsFlow()

    private val _startupQueueRestored = MutableStateFlow(false)
    val startupQueueRestored: StateFlow<Boolean> = _startupQueueRestored.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private val pendingCommands = mutableListOf<(MediaController) -> Unit>()
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var fadeInJob: Job? = null
    private var activeQueue: List<TrackEntity> = emptyList()
    private var controllerWindowStart: Int = 0
    private var controllerWindowEnd: Int = 0
    private var isUpdatingControllerWindow: Boolean = false
    @Volatile
    private var isReleased: Boolean = false
    private var ecoModeEnabled: Boolean = false
    private var crossfadeEnabled: Boolean = false
    private var crossfadeSeconds: Int = 0
    private var fadeInEnabled: Boolean = false
    private var fadeOutEnabled: Boolean = false
    private var fadeDurationSeconds: Int = 2
    private var sleepTimerFadeOutSeconds: Int = 15
    private var preservePitch: Boolean = true
    private var stopWhenQueueEnds: Boolean = false
    private var autoplayNextTrack: Boolean = true
    private var rememberPlaybackPosition: Boolean = true
    private var restorePreviousQueue: Boolean = true
    private var continuePlayingMinimized: Boolean = true
    private var notificationTrackInfo: Boolean = true
    private var notificationAlbumArtwork: Boolean = true
    private var targetVolume: Float = 1.0f
    private var isMuted: Boolean = false
    private var replayGainMode: ReplayGainMode = ReplayGainMode.TRACK
    private var softClippingProtection: Boolean = true
    private var appliedSpeed: Float = Float.NaN
    private var appliedPitch: Float = Float.NaN
    private var appliedVolume: Float = Float.NaN
    private var uiVisible: Boolean = true
    @Volatile
    private var isNowPlayingExpanded: Boolean = false
    private var lastRecordedPlayId: String? = null
    private var activePlayTrackId: String? = null
    private var activePlayAccumulatedMs: Long = 0L
    private var lastTickWallMs: Long = 0L
    private var lastPositionPersistWallMs: Long = 0L
    @Volatile
    private var lastWidgetPushWallMs: Long = 0L
    private var sleepEndTimeMs: Long = 0L

    private fun resolveReplayGain(track: TrackEntity? = _state.value.currentTrack): ReplayGainApplication {
        return ReplayGainEngine.computeVolume(
            masterVolume = targetVolume,
            isMuted = isMuted,
            replayGainMode = replayGainMode,
            ecoHiFiMode = ecoModeEnabled,
            trackGainDb = track?.replayGainTrackDb,
            albumGainDb = track?.replayGainAlbumDb,
            peakLinear = track?.replayGainPeak,
            softClippingProtection = softClippingProtection
        )
    }

    private fun effectiveTargetVolumeForCurrent(track: TrackEntity? = _state.value.currentTrack): Float {
        return resolveReplayGain(track).deckVolume
    }

    object PlayThresholdPolicy {
        fun requiredPlayMs(trackDurationMs: Long): Long {
            val safeDuration = trackDurationMs.coerceAtLeast(1_000L)
            return minOf(10_000L, (safeDuration * 0.35).toLong()).coerceAtLeast(2_000L)
        }

        fun shouldCountAsPlay(playedMs: Long, trackDurationMs: Long): Boolean {
            return playedMs >= requiredPlayMs(trackDurationMs)
        }
    }

    object SleepTimerPolicy {
        /**
         * Returns a smooth equal-power-like volume multiplier in [0f, 1f] during the
         * configured fade-out window at the end of a sleep timer. Returns 1f when outside
         * the fade window or when fade-out is disabled (0 seconds).
         */
        fun fadeMultiplier(remainingMs: Long, fadeOutSeconds: Int): Float {
            if (fadeOutSeconds <= 0) return 1f
            val windowMs = fadeOutSeconds.coerceIn(1, 60) * 1_000L
            if (remainingMs >= windowMs) return 1f
            if (remainingMs <= 0L) return 0f
            val linear = (remainingMs.toFloat() / windowMs.toFloat()).coerceIn(0f, 1f)
            return linear * linear
        }
    }

    internal object QueueWindowPolicy {
        const val BINDER_CHUNK_SIZE = 25
        const val MAX_RESUMPTION_WINDOW = 60
        const val MAX_PENDING_COMMANDS = 20

        fun maxControllerWindow(isLowEnd: Boolean): Int = if (isLowEnd) 60 else 120

        fun computeWindow(totalSize: Int, targetIndex: Int, maxWindow: Int): IntRange {
            if (totalSize <= 0 || maxWindow <= 0) return 0 until 0
            val cappedMax = maxWindow.coerceAtLeast(1)
            if (totalSize <= cappedMax) return 0 until totalSize
            val safeTarget = targetIndex.coerceIn(0, totalSize - 1)
            val half = cappedMax / 2
            var start = (safeTarget - half).coerceAtLeast(0)
            val endExclusive = (start + cappedMax).coerceAtMost(totalSize)
            if (endExclusive - start < cappedMax) {
                start = (endExclusive - cappedMax).coerceAtLeast(0)
            }
            return start until endExclusive
        }
    }

    init {
        scope.launch {
            preferences.settingsFlow
                .map { s ->
                    ControllerSettingsKey(
                        ecoHiFiMode = s.ecoHiFiMode,
                        crossfadeEnabled = s.crossfadeEnabled,
                        crossfadeSeconds = s.crossfadeSeconds,
                        fadeInEnabled = s.fadeInEnabled,
                        fadeOutEnabled = s.fadeOutEnabled,
                        fadeDurationSeconds = s.fadeDurationSeconds,
                        preservePitch = s.preservePitch,
                        stopWhenQueueEnds = s.stopWhenQueueEnds,
                        autoplayNextTrack = s.autoplayNextTrack,
                        rememberPlaybackPosition = s.rememberPlaybackPosition,
                        restorePreviousQueue = s.restorePreviousQueue,
                        continuePlayingMinimized = s.continuePlayingMinimized,
                        notificationTrackInfo = s.notificationTrackInfo,
                        notificationAlbumArtwork = s.notificationAlbumArtwork,
                        volumeLevel = s.volumeLevel,
                        isMuted = s.isMuted,
                        replayGainMode = s.replayGainMode,
                        softClippingProtection = s.softClippingProtection,
                        playbackSpeed = s.playbackSpeed,
                        playbackPitch = s.playbackPitch,
                        skipSilenceEnabled = s.skipSilenceEnabled,
                        sleepTimerFadeOutSeconds = s.sleepTimerFadeOutSeconds
                    )
                }
                .distinctUntilChanged()
                .collect { settings ->
                    ecoModeEnabled = settings.ecoHiFiMode
                    crossfadeEnabled = settings.crossfadeEnabled
                    crossfadeSeconds = settings.crossfadeSeconds
                fadeInEnabled = settings.fadeInEnabled
                fadeOutEnabled = settings.fadeOutEnabled
                fadeDurationSeconds = settings.fadeDurationSeconds
                sleepTimerFadeOutSeconds = settings.sleepTimerFadeOutSeconds
                preservePitch = settings.preservePitch
                stopWhenQueueEnds = settings.stopWhenQueueEnds
                autoplayNextTrack = settings.autoplayNextTrack
                rememberPlaybackPosition = settings.rememberPlaybackPosition
                restorePreviousQueue = settings.restorePreviousQueue
                continuePlayingMinimized = settings.continuePlayingMinimized
                val metadataPrivacyChanged =
                    notificationTrackInfo != settings.notificationTrackInfo ||
                    notificationAlbumArtwork != settings.notificationAlbumArtwork
                notificationTrackInfo = settings.notificationTrackInfo
                notificationAlbumArtwork = settings.notificationAlbumArtwork
                targetVolume = settings.volumeLevel
                isMuted = settings.isMuted
                replayGainMode = settings.replayGainMode
                softClippingProtection = settings.softClippingProtection
                val effectivePitch = if (settings.preservePitch) 1.0f else settings.playbackPitch
                val rgApp = resolveReplayGain()
                val desiredVolume = rgApp.deckVolume
                val volumeChanged = appliedVolume != desiredVolume
                val paramsChanged = appliedSpeed != settings.playbackSpeed || appliedPitch != effectivePitch
                controller?.let { mc ->
                    runCatching {
                        if (volumeChanged && !(fadeInJob?.isActive == true)) {
                            mc.volume = desiredVolume
                            appliedVolume = desiredVolume
                        }
                        if (paramsChanged) {
                            mc.playbackParameters = PlaybackParameters(settings.playbackSpeed, effectivePitch)
                            appliedSpeed = settings.playbackSpeed
                            appliedPitch = effectivePitch
                        }
                        if (metadataPrivacyChanged) {
                            refreshControllerNotificationMetadata(mc)
                        }
                    }
                }
                _state.update { cur ->
                    if (cur.offloadActive == settings.ecoHiFiMode &&
                        cur.volume == settings.volumeLevel &&
                        cur.isMuted == settings.isMuted &&
                        cur.playbackSpeed == settings.playbackSpeed &&
                        cur.playbackPitch == effectivePitch &&
                        cur.skipSilenceEnabled == settings.skipSilenceEnabled &&
                        cur.replayGainMode == settings.replayGainMode &&
                        cur.replayGainAppliedDb == rgApp.appliedDb &&
                        cur.replayGainActive == rgApp.isActive
                    ) {
                        cur
                    } else {
                        cur.copy(
                            offloadActive = settings.ecoHiFiMode,
                            volume = settings.volumeLevel,
                            isMuted = settings.isMuted,
                            playbackSpeed = settings.playbackSpeed,
                            playbackPitch = effectivePitch,
                            skipSilenceEnabled = settings.skipSilenceEnabled,
                            replayGainMode = settings.replayGainMode,
                            replayGainAppliedDb = rgApp.appliedDb,
                            replayGainActive = rgApp.isActive
                        )
                    }
                }
            }
        }
        scope.launch {
            audioEffectsManager.sessionIdFlow.collect { sessionId ->
                _state.update { it.copy(audioSessionId = sessionId) }
            }
        }
        scope.launch {
            combine(
                repository.tracksFlow,
                _state.map { it.currentTrack?.id }.distinctUntilChanged()
            ) { dbTracks, curId ->
                if (curId == null) null else dbTracks.firstOrNull { it.id == curId }
            }
                .distinctUntilChanged()
                .flowOn(Dispatchers.Default)
                .collect { updated ->
                    if (updated == null) return@collect
                    val cur = _state.value.currentTrack ?: return@collect
                    if (updated.id == cur.id && updated != cur) {
                        val rg = resolveReplayGain(updated)
                        _state.update {
                            it.copy(
                                currentTrack = updated,
                                replayGainAppliedDb = rg.appliedDb,
                                replayGainActive = rg.isActive
                            )
                        }
                    }
                }
        }
        scope.launch {
            combine(
                audioDeviceMonitor.activeDeviceKey,
                audioDeviceMonitor.activeLabel,
                audioDeviceMonitor.activeRouteKey
            ) { deviceKey, deviceLabel, routeKey ->
                Triple(deviceKey, deviceLabel, routeKey)
            }.distinctUntilChanged().collect { (deviceKey, deviceLabel, routeKey) ->
                _state.update {
                    it.copy(
                        outputDeviceLabel = deviceLabel,
                        outputDeviceKey = deviceKey,
                        outputRouteKey = routeKey
                    )
                }
                val s = preferences.settingsFlow.first()
                if (s.autoSwitchDeviceProfiles && !s.ecoHiFiMode) {
                    val resolved = DeviceProfileMatcher.resolveProfile(
                        profiles = s.deviceProfiles,
                        activeDeviceKey = deviceKey,
                        activeDeviceLabel = deviceLabel,
                        activeRouteKey = routeKey
                    )
                    if (resolved != null) {
                        val profile = resolved.profile
                        val presets = repository.eqPresetsFlow.first()
                        val preset = presets.firstOrNull { it.id == profile.eqPresetId }
                        val customBands = DeviceProfileMatcher.parseBandsCsv(profile.customBandLevelsCsv)
                        val bandsToApply = customBands ?: preset?.parsedBandLevels()
                        if (bandsToApply != null) {
                            audioEffectsManager.applyPreset(
                                presetId = preset?.id ?: profile.eqPresetId,
                                bandLevelsMb = bandsToApply,
                                bassBoostStrength = profile.bassBoostStrength,
                                virtualizerStrength = preset?.virtualizerStrength ?: profile.virtualizerStrength,
                                preampDb = profile.preampDb
                            )
                        }
                    }
                }
            }
        }
        scope.launch {
            _state
                .map { s ->
                    WidgetStateKey(
                        trackId = s.currentTrack?.id,
                        title = s.currentTrack?.title,
                        artist = s.currentTrack?.artist,
                        artworkKey = s.currentTrack?.artworkKey,
                        isFavorite = s.currentTrack?.isFavorite,
                        isPlaying = s.isPlaying,
                        shuffleEnabled = s.shuffleEnabled,
                        repeatMode = s.repeatMode,
                        progressBucket = if (s.durationMs > 0L) {
                            (s.positionMs.coerceIn(0L, s.durationMs) / 1000L).toInt()
                        } else {
                            0
                        }
                    )
                }
                .distinctUntilChanged()
                .collect {
                    val liveProg = _progress.value
                    val liveState = _state.value
                    VelvetPlayerWidgetProvider.requestUpdate(
                        context,
                        liveState.copy(
                            positionMs = liveProg.positionMs,
                            durationMs = liveProg.durationMs.coerceAtLeast(liveState.durationMs)
                        )
                    )
                }
        }
    }

    fun markStartupQueueRestoredIfSkipped() {
        _startupQueueRestored.value = true
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    val desiredVolume = effectiveTargetVolumeForCurrent()
                    runCatching {
                        mc.volume = desiredVolume
                        appliedVolume = desiredVolume
                    }
                    attachListener(mc)
                    if (pendingCommands.isNotEmpty()) {
                        val toRun = pendingCommands.toList()
                        pendingCommands.clear()
                        toRun.forEach { cmd -> runCatching { cmd(mc) } }
                        _startupQueueRestored.value = true
                    } else {
                        restoreInitialQueueIfEmpty(mc)
                    }
                }.onFailure { err ->
                    controllerFuture = null
                    _startupQueueRestored.value = true
                    _errors.trySend("Unable to connect playback service: ${err.localizedMessage ?: "error"}")
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun setNowPlayingExpanded(expanded: Boolean) {
        isNowPlayingExpanded = expanded
    }

    fun setUiVisibility(visible: Boolean) {
        uiVisible = visible
        val playingNow = _state.value.isPlaying || runCatching { controller?.isPlaying == true }.getOrDefault(false)
        if (visible && playingNow) {
            startPositionTicker()
        } else if (!visible) {
            if (!continuePlayingMinimized && playingNow) {
                positionTickerJob?.cancel()
                positionTickerJob = null
                pause()
            } else if (playingNow && VelvetPlayerWidgetProvider.mightHaveWidgets()) {
                lastWidgetPushWallMs = System.currentTimeMillis()
                val st = _state.value
                val prog = _progress.value
                if (st.currentTrack != null && prog.durationMs > 0L) {
                    VelvetPlayerWidgetProvider.requestProgressUpdate(
                        context,
                        st.copy(positionMs = prog.positionMs, durationMs = prog.durationMs)
                    )
                }
                startPositionTicker()
            } else {
                positionTickerJob?.cancel()
                positionTickerJob = null
            }
        }
    }

    private fun withController(action: (MediaController) -> Unit) {
        val mc = controller
        if (mc != null && mc.isConnected) {
            action(mc)
        } else {
            if (mc != null && !mc.isConnected) {
                controller = null
                controllerFuture = null
            }
            if (pendingCommands.size >= QueueWindowPolicy.MAX_PENDING_COMMANDS) {
                pendingCommands.removeAt(0)
            }
            pendingCommands.add(action)
            connect()
        }
    }

    private fun attachListener(mc: MediaController) {
        mc.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                val syncedPos = runCatching { mc.currentPosition.coerceAtLeast(0L) }.getOrNull()
                val syncedDur = runCatching { mc.duration.takeIf { it > 0L } }.getOrNull()
                if (syncedPos != null || syncedDur != null) {
                    _progress.update {
                        it.copy(
                            positionMs = syncedPos ?: it.positionMs,
                            durationMs = syncedDur ?: it.durationMs
                        )
                    }
                }
                val nextState = _state.value.copy(
                    isPlaying = isPlaying,
                    positionMs = syncedPos ?: _state.value.positionMs,
                    durationMs = syncedDur ?: _state.value.durationMs
                )
                _state.value = nextState
                if (VelvetPlayerWidgetProvider.mightHaveWidgets() && nextState.currentTrack != null) {
                    lastWidgetPushWallMs = System.currentTimeMillis()
                    VelvetPlayerWidgetProvider.requestUpdate(context, nextState)
                }
                if (isPlaying && (uiVisible || VelvetPlayerWidgetProvider.mightHaveWidgets())) {
                    startPositionTicker()
                } else {
                    positionTickerJob?.cancel()
                    positionTickerJob = null
                    persistCurrentPosition()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (isUpdatingControllerWindow) return
                clearABLoop()
                if (_state.value.sleepAtEndOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    runCatching { mc.pause() }
                    cancelSleepTimer()
                    return
                }
                syncQueueState(mc)
                maybeExtendForwardWindow(mc, _state.value.currentIndex)
                val needsSingleDeckFadeIn = fadeInEnabled || ((ecoModeEnabled || performanceProfile.isExtremeLow) && crossfadeEnabled && crossfadeSeconds > 0)
                if (needsSingleDeckFadeIn && mc.isPlaying && !isMuted) {
                    runFadeIn(mc)
                }
                val current = _state.value.currentTrack
                if (current != null && (
                        reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT ||
                            reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK ||
                            current.id != activePlayTrackId
                        )
                ) {
                    activePlayTrackId = current.id
                    activePlayAccumulatedMs = 0L
                    lastRecordedPlayId = null
                    lastTickWallMs = System.currentTimeMillis()
                }
                if (VelvetPlayerWidgetProvider.mightHaveWidgets() && _state.value.currentTrack != null) {
                    lastWidgetPushWallMs = System.currentTimeMillis()
                    VelvetPlayerWidgetProvider.requestUpdate(context, _state.value)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                syncQueueState(mc)
                if (playbackState == Player.STATE_ENDED) {
                    if (_state.value.sleepAtEndOfTrack) cancelSleepTimer()
                    if (stopWhenQueueEnds) {
                        mc.playWhenReady = false
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _state.update { it.copy(isPlaying = false) }
                val current = _state.value.currentTrack
                val trackTitle = current?.title ?: "audio file"
                val codec = current?.codec.orEmpty()
                _errors.trySend(
                    com.example.domain.AudioCodecCatalog.friendlyPlaybackError(
                        trackTitle = trackTitle,
                        codec = codec,
                        errorCodeName = error.errorCodeName
                    )
                )
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _state.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                val mapped = when (repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                    Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                    else -> RepeatModeState.OFF
                }
                _state.update { it.copy(repeatMode = mapped) }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                syncQueueState(mc)
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                syncQueueState(mc)
            }
        })
    }

    private fun runFadeIn(mc: MediaController) {
        fadeInJob?.cancel()
        fadeInJob = scope.launch {
            val steps = 8
            val secs = if (fadeInEnabled) fadeDurationSeconds.coerceIn(1, 6) else crossfadeSeconds.coerceIn(1, 4)
            val totalDelay = secs * 320L
            val stepDelay = (totalDelay / steps).coerceAtLeast(30L)
            for (i in 1..steps) {
                val fadeWindowMs = sleepTimerFadeOutSeconds.coerceIn(0, 60) * 1_000L
                val sleepFading = sleepTimerJob?.isActive == true && fadeWindowMs > 0L &&
                    (sleepEndTimeMs - System.currentTimeMillis()) <= fadeWindowMs
                val playing = runCatching { mc.isPlaying }.getOrDefault(false)
                if (!playing || isMuted || sleepFading) break
                runCatching { mc.volume = effectiveTargetVolumeForCurrent() * (i.toFloat() / steps) }
                delay(stepDelay)
            }
            val fadeWindowMs = sleepTimerFadeOutSeconds.coerceIn(0, 60) * 1_000L
            val sleepFading = sleepTimerJob?.isActive == true && fadeWindowMs > 0L &&
                (sleepEndTimeMs - System.currentTimeMillis()) <= fadeWindowMs
            if (!isMuted && !sleepFading) {
                val target = effectiveTargetVolumeForCurrent()
                runCatching {
                    mc.volume = target
                    appliedVolume = target
                }
            }
        }
    }

    private fun restoreInitialQueueIfEmpty(mc: MediaController) {
        scope.launch {
            try {
                val allTracks = repository.tracksFlow.first()
                if (allTracks.isEmpty() || activeQueue.isNotEmpty()) return@launch

                val existingCount = runCatching { mc.mediaItemCount }.getOrDefault(0)
                if (existingCount == 0) {
                    val settings = preferences.settingsFlow.first()
                    runCatching { mc.shuffleModeEnabled = settings.defaultShuffleOn }
                    val repeatConstant = when (settings.defaultRepeatModeName) {
                        "ALL" -> Player.REPEAT_MODE_ALL
                        "ONE" -> Player.REPEAT_MODE_ONE
                        else -> Player.REPEAT_MODE_OFF
                    }
                    runCatching { mc.repeatMode = repeatConstant }
                    val mappedRepeat = when (repeatConstant) {
                        Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                        Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                        else -> RepeatModeState.OFF
                    }
                    if (!settings.restorePreviousQueue) {
                        _state.update {
                            it.copy(
                                shuffleEnabled = settings.defaultShuffleOn,
                                repeatMode = mappedRepeat
                            )
                        }
                        return@launch
                    }
                    val startTrack = allTracks.firstOrNull { it.id == settings.lastPlayedTrackId }
                        ?: allTracks.first()
                    val startIndex = allTracks.indexOfFirst { it.id == startTrack.id }.coerceAtLeast(0)
                    val initialPos = if (settings.rememberPlaybackPosition) settings.lastPositionMs.coerceAtLeast(0L) else 0L
                    activeQueue = allTracks
                    setControllerQueueWindow(
                        mc = mc,
                        queue = allTracks,
                        globalIndex = startIndex,
                        positionMs = initialPos,
                        autoPlay = false
                    )
                    _progress.update {
                        it.copy(positionMs = initialPos, durationMs = startTrack.durationMs)
                    }
                    _state.update {
                        it.copy(
                            currentTrack = startTrack,
                            queue = allTracks,
                            currentIndex = startIndex,
                            durationMs = startTrack.durationMs,
                            positionMs = initialPos,
                            shuffleEnabled = settings.defaultShuffleOn,
                            repeatMode = mappedRepeat
                        )
                    }
                } else {
                    val trackMap = allTracks.associateBy { it.id }
                    val restoredWindow = (0 until existingCount).mapNotNull { idx ->
                        val mediaId = runCatching { mc.getMediaItemAt(idx).mediaId }.getOrNull()
                        mediaId?.let { trackMap[it] }
                    }
                    if (restoredWindow.isNotEmpty()) {
                        val firstOffset = allTracks.indexOfFirst { it.id == restoredWindow.first().id }
                        val matchesContiguousSlice = firstOffset >= 0 &&
                            firstOffset + restoredWindow.size <= allTracks.size &&
                            restoredWindow.indices.all { i -> allTracks[firstOffset + i].id == restoredWindow[i].id }
                        if (matchesContiguousSlice) {
                            activeQueue = allTracks
                            controllerWindowStart = firstOffset
                            controllerWindowEnd = firstOffset + restoredWindow.size
                        } else {
                            activeQueue = restoredWindow
                            controllerWindowStart = 0
                            controllerWindowEnd = restoredWindow.size
                        }
                    } else {
                        activeQueue = allTracks
                        controllerWindowStart = 0
                        controllerWindowEnd = 0
                    }
                    syncQueueState(mc)
                }
            } finally {
                _startupQueueRestored.value = true
            }
        }
    }

    fun playQueue(tracks: List<TrackEntity>, startIndex: Int = 0, startPositionMs: Long = 0L) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val safePos = startPositionMs.coerceAtLeast(0L)
        activeQueue = tracks
        val targetTrack = tracks[safeIndex]
        clearABLoop()
        _startupQueueRestored.value = true

        _progress.update {
            it.copy(positionMs = safePos, durationMs = targetTrack.durationMs)
        }
        _state.update {
            it.copy(
                currentTrack = targetTrack,
                queue = tracks,
                currentIndex = safeIndex,
                positionMs = safePos,
                durationMs = targetTrack.durationMs
            )
        }

        withController { mc ->
            setControllerQueueWindow(
                mc = mc,
                queue = tracks,
                globalIndex = safeIndex,
                positionMs = safePos,
                autoPlay = true
            )
        }

        activePlayTrackId = targetTrack.id
        activePlayAccumulatedMs = 0L
        lastTickWallMs = System.currentTimeMillis()
        lastRecordedPlayId = null
    }

    fun playOrToggleTrack(track: TrackEntity, contextQueue: List<TrackEntity>) {
        val current = _state.value.currentTrack
        if (current?.id == track.id && controller != null && (controller?.mediaItemCount ?: 0) > 0) {
            togglePlayPause()
        } else {
            val idx = contextQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            playQueue(contextQueue.ifEmpty { listOf(track) }, idx)
        }
    }

    fun playOrOpenTrack(track: TrackEntity, contextQueue: List<TrackEntity>) {
        val current = _state.value.currentTrack
        if (current?.id == track.id && controller != null && (controller?.mediaItemCount ?: 0) > 0) {
            if (!_state.value.isPlaying) {
                togglePlayPause()
            }
        } else {
            val idx = contextQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
            playQueue(contextQueue.ifEmpty { listOf(track) }, idx)
        }
    }

    fun play() {
        withController { mc ->
            runCatching {
                if (mc.mediaItemCount == 0 && activeQueue.isNotEmpty()) {
                    setControllerQueueWindow(
                        mc = mc,
                        queue = activeQueue,
                        globalIndex = _state.value.currentIndex.coerceIn(0, activeQueue.lastIndex),
                        positionMs = _state.value.positionMs,
                        autoPlay = true
                    )
                    return@runCatching
                }
                if (mc.playbackState == Player.STATE_ENDED) {
                    if (mc.hasNextMediaItem()) {
                        mc.seekTo(0, 0L)
                    } else {
                        mc.seekTo(0L)
                    }
                }
                if (mc.playbackState == Player.STATE_IDLE) {
                    mc.prepare()
                }
                mc.play()
            }
        }
    }

    fun pause() {
        withController { mc ->
            runCatching {
                if (mc.isPlaying || mc.playWhenReady) {
                    mc.pause()
                }
            }
        }
    }

    fun togglePlayPause() {
        withController { mc ->
            runCatching {
                if (mc.isPlaying) {
                    mc.pause()
                } else {
                    play()
                }
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val duration = _progress.value.durationMs.coerceAtLeast(_state.value.durationMs).coerceAtLeast(1L)
        val clamped = positionMs.coerceIn(0L, duration)
        _progress.update { it.copy(positionMs = clamped) }
        _state.update { it.copy(positionMs = clamped) }
        withController { mc ->
            runCatching { mc.seekTo(clamped) }
        }
        if (VelvetPlayerWidgetProvider.mightHaveWidgets()) {
            lastWidgetPushWallMs = System.currentTimeMillis()
            VelvetPlayerWidgetProvider.requestProgressUpdate(
                context,
                _state.value.copy(positionMs = clamped, durationMs = duration)
            )
        }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_progress.value.positionMs + deltaMs)
    }

    fun skipNext() {
        clearABLoop()
        val current = _state.value.currentTrack
        if (current != null && _progress.value.positionMs < (current.durationMs / 3)) {
            scope.launch { repository.recordSkip(current.id) }
        }
        withController { mc ->
            runCatching {
                if (activeQueue.isNotEmpty() && !mc.shuffleModeEnabled) {
                    val curIdx = _state.value.currentIndex.coerceIn(0, activeQueue.lastIndex)
                    val nextIdx = if (curIdx + 1 < activeQueue.size) curIdx + 1 else 0
                    if (nextIdx !in controllerWindowStart until controllerWindowEnd) {
                        setControllerQueueWindow(mc, activeQueue, nextIdx, 0L, autoPlay = true)
                        return@runCatching
                    }
                }
                if (mc.hasNextMediaItem()) {
                    if (crossfadeEnabled && crossfadeSeconds > 0 && !ecoModeEnabled && !performanceProfile.isExtremeLow && mc.isPlaying) {
                        mc.sendCustomCommand(PlaybackService.CMD_CROSSFADE_SKIP_NEXT, Bundle.EMPTY)
                        return@runCatching
                    }
                    mc.seekToNextMediaItem()
                } else if (mc.mediaItemCount > 0) {
                    mc.seekTo(0, 0L)
                }
                if (mc.playbackState == Player.STATE_IDLE) mc.prepare()
                if (!mc.isPlaying) mc.play()
            }
        }
    }

    fun skipPrevious() {
        clearABLoop()
        withController { mc ->
            runCatching {
                if (mc.currentPosition > 3_500L) {
                    mc.seekTo(0L)
                } else {
                    if (activeQueue.isNotEmpty() && !mc.shuffleModeEnabled) {
                        val curIdx = _state.value.currentIndex.coerceIn(0, activeQueue.lastIndex)
                        val prevIdx = if (curIdx - 1 >= 0) curIdx - 1 else activeQueue.lastIndex
                        if (prevIdx !in controllerWindowStart until controllerWindowEnd) {
                            setControllerQueueWindow(mc, activeQueue, prevIdx, 0L, autoPlay = true)
                            return@runCatching
                        }
                    }
                    if (mc.hasPreviousMediaItem()) {
                        mc.seekToPreviousMediaItem()
                    } else if (mc.mediaItemCount > 0) {
                        mc.seekTo(mc.mediaItemCount - 1, 0L)
                    } else {
                        mc.seekTo(0L)
                    }
                }
                if (mc.playbackState == Player.STATE_IDLE) mc.prepare()
                if (!mc.isPlaying) mc.play()
            }
        }
    }

    fun toggleShuffle() {
        withController { mc ->
            runCatching { mc.shuffleModeEnabled = !mc.shuffleModeEnabled }
        }
    }

    fun cycleRepeatMode() {
        withController { mc ->
            runCatching {
                mc.repeatMode = when (mc.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
            }
        }
    }

    fun addToQueue(track: TrackEntity) {
        if (activeQueue.isEmpty() && _state.value.currentTrack == null) {
            playQueue(listOf(track), 0)
            return
        }
        val prevSize = activeQueue.size
        activeQueue = activeQueue + track
        _state.update { it.copy(queue = activeQueue) }
        withController { mc ->
            if (controllerWindowEnd == prevSize &&
                (controllerWindowEnd - controllerWindowStart) < QueueWindowPolicy.maxControllerWindow(performanceProfile.isLowEnd) + QueueWindowPolicy.BINDER_CHUNK_SIZE
            ) {
                runCatching { mc.addMediaItem(track.toMediaItem()) }.onSuccess {
                    controllerWindowEnd = activeQueue.size
                }
            }
        }
    }

    fun addToQueueBatch(tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        if (activeQueue.isEmpty() && _state.value.currentTrack == null) {
            playQueue(tracks, 0)
            return
        }
        val prevSize = activeQueue.size
        activeQueue = activeQueue + tracks
        _state.update { it.copy(queue = activeQueue) }
        withController { mc ->
            val maxCap = QueueWindowPolicy.maxControllerWindow(performanceProfile.isLowEnd) + QueueWindowPolicy.BINDER_CHUNK_SIZE
            val curWindowCount = (controllerWindowEnd - controllerWindowStart).coerceAtLeast(0)
            val remainingRoom = (maxCap - curWindowCount).coerceAtLeast(0)
            if (controllerWindowEnd == prevSize && remainingRoom > 0) {
                val slice = tracks.take(remainingRoom).map { it.toMediaItem() }
                runCatching {
                    slice.chunked(QueueWindowPolicy.BINDER_CHUNK_SIZE).forEach { chunk ->
                        mc.addMediaItems(chunk)
                    }
                    controllerWindowEnd += slice.size
                }
            }
        }
    }

    fun playNext(track: TrackEntity) {
        if (activeQueue.isEmpty() && _state.value.currentTrack == null) {
            playQueue(listOf(track), 0)
            return
        }
        val insertIdx = (_state.value.currentIndex + 1).coerceIn(0, activeQueue.size)
        val mutable = activeQueue.toMutableList()
        mutable.add(insertIdx, track)
        activeQueue = mutable
        _state.update { it.copy(queue = activeQueue) }
        withController { mc ->
            val localIdx = insertIdx - controllerWindowStart
            val count = runCatching { mc.mediaItemCount }.getOrDefault(0)
            if (localIdx in 0..count) {
                runCatching { mc.addMediaItem(localIdx, track.toMediaItem()) }.onSuccess {
                    controllerWindowEnd++
                }
            } else {
                setControllerQueueWindow(
                    mc = mc,
                    queue = activeQueue,
                    globalIndex = _state.value.currentIndex,
                    positionMs = runCatching { mc.currentPosition.coerceAtLeast(0L) }.getOrDefault(_progress.value.positionMs),
                    autoPlay = runCatching { mc.isPlaying }.getOrDefault(false)
                )
            }
        }
    }

    fun playNextBatch(tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        if (activeQueue.isEmpty() && _state.value.currentTrack == null) {
            playQueue(tracks, 0)
            return
        }
        val insertIdx = (_state.value.currentIndex + 1).coerceIn(0, activeQueue.size)
        val mutable = activeQueue.toMutableList()
        mutable.addAll(insertIdx, tracks)
        activeQueue = mutable
        _state.update { it.copy(queue = activeQueue) }
        withController { mc ->
            val localIdx = insertIdx - controllerWindowStart
            val count = runCatching { mc.mediaItemCount }.getOrDefault(0)
            if (localIdx in 0..count &&
                tracks.size <= QueueWindowPolicy.maxControllerWindow(performanceProfile.isLowEnd)
            ) {
                runCatching {
                    var cursor = localIdx
                    tracks.map { it.toMediaItem() }
                        .chunked(QueueWindowPolicy.BINDER_CHUNK_SIZE)
                        .forEach { chunk ->
                            mc.addMediaItems(cursor, chunk)
                            cursor += chunk.size
                        }
                    controllerWindowEnd += tracks.size
                }.onFailure {
                    setControllerQueueWindow(
                        mc = mc,
                        queue = activeQueue,
                        globalIndex = _state.value.currentIndex,
                        positionMs = runCatching { mc.currentPosition.coerceAtLeast(0L) }.getOrDefault(_progress.value.positionMs),
                        autoPlay = runCatching { mc.isPlaying }.getOrDefault(false)
                    )
                }
            } else {
                setControllerQueueWindow(
                    mc = mc,
                    queue = activeQueue,
                    globalIndex = _state.value.currentIndex,
                    positionMs = runCatching { mc.currentPosition.coerceAtLeast(0L) }.getOrDefault(_progress.value.positionMs),
                    autoPlay = runCatching { mc.isPlaying }.getOrDefault(false)
                )
            }
        }
    }

    fun removeFromQueue(index: Int) {
        if (index !in activeQueue.indices) return
        if (activeQueue.size == 1) {
            clearQueue()
            return
        }
        val mutable = activeQueue.toMutableList()
        mutable.removeAt(index)
        val currentIdx = _state.value.currentIndex
        val removedCurrent = index == currentIdx
        val nextIdx = when {
            index < currentIdx -> (currentIdx - 1).coerceAtLeast(0)
            removedCurrent -> currentIdx.coerceIn(0, mutable.lastIndex)
            else -> currentIdx
        }
        activeQueue = mutable
        val nextTrack = activeQueue.getOrNull(nextIdx)
        if (removedCurrent) {
            _progress.update {
                it.copy(positionMs = 0L, durationMs = nextTrack?.durationMs ?: 0L)
            }
        }
        _state.update {
            it.copy(
                queue = activeQueue,
                currentIndex = nextIdx,
                currentTrack = nextTrack,
                positionMs = if (removedCurrent) 0L else it.positionMs,
                durationMs = if (removedCurrent) (nextTrack?.durationMs ?: 0L) else it.durationMs
            )
        }
        if (removedCurrent) {
            clearABLoop()
            activePlayTrackId = nextTrack?.id
            activePlayAccumulatedMs = 0L
            lastRecordedPlayId = null
            lastTickWallMs = System.currentTimeMillis()
        }
        withController { mc ->
            val localIdx = index - controllerWindowStart
            val count = runCatching { mc.mediaItemCount }.getOrDefault(0)
            when {
                localIdx in 0 until count -> {
                    runCatching { mc.removeMediaItem(localIdx) }.onSuccess {
                        controllerWindowEnd = (controllerWindowEnd - 1).coerceAtLeast(controllerWindowStart)
                    }
                }
                index < controllerWindowStart -> {
                    controllerWindowStart = (controllerWindowStart - 1).coerceAtLeast(0)
                    controllerWindowEnd = (controllerWindowEnd - 1).coerceAtLeast(controllerWindowStart)
                }
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex !in activeQueue.indices || toIndex !in activeQueue.indices || fromIndex == toIndex) return
        val mutable = activeQueue.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val currentIdx = _state.value.currentIndex
        val nextCurrentIdx = when {
            currentIdx == fromIndex -> toIndex
            fromIndex < currentIdx && toIndex >= currentIdx -> currentIdx - 1
            fromIndex > currentIdx && toIndex <= currentIdx -> currentIdx + 1
            else -> currentIdx
        }
        activeQueue = mutable
        _state.update { it.copy(queue = activeQueue, currentIndex = nextCurrentIdx) }
        withController { mc ->
            val localFrom = fromIndex - controllerWindowStart
            val localTo = toIndex - controllerWindowStart
            val count = runCatching { mc.mediaItemCount }.getOrDefault(0)
            if (localFrom in 0 until count && localTo in 0 until count) {
                runCatching { mc.moveMediaItem(localFrom, localTo) }
            } else if (fromIndex == currentIdx || toIndex == currentIdx ||
                fromIndex in controllerWindowStart until controllerWindowEnd ||
                toIndex in controllerWindowStart until controllerWindowEnd
            ) {
                setControllerQueueWindow(
                    mc = mc,
                    queue = activeQueue,
                    globalIndex = nextCurrentIdx,
                    positionMs = runCatching { mc.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L),
                    autoPlay = runCatching { mc.isPlaying }.getOrDefault(false)
                )
            }
        }
    }

    fun insertQueueItem(index: Int, track: TrackEntity) {
        if (activeQueue.isEmpty()) {
            playQueue(listOf(track), 0)
            return
        }
        val targetIndex = index.coerceIn(0, activeQueue.size)
        val mutable = activeQueue.toMutableList()
        mutable.add(targetIndex, track)
        val currentIdx = _state.value.currentIndex
        val nextCurrentIdx = if (targetIndex <= currentIdx) currentIdx + 1 else currentIdx
        activeQueue = mutable
        _state.update { it.copy(queue = activeQueue, currentIndex = nextCurrentIdx) }
        withController { mc ->
            val localIdx = targetIndex - controllerWindowStart
            val count = runCatching { mc.mediaItemCount }.getOrDefault(0)
            when {
                localIdx in 0..count -> {
                    runCatching { mc.addMediaItem(localIdx, track.toMediaItem()) }.onSuccess {
                        controllerWindowEnd += 1
                    }
                }
                targetIndex < controllerWindowStart -> {
                    controllerWindowStart += 1
                    controllerWindowEnd += 1
                }
            }
        }
    }

    fun clearQueue() {
        fadeInJob?.cancel()
        activeQueue = emptyList()
        controllerWindowStart = 0
        controllerWindowEnd = 0
        activePlayTrackId = null
        activePlayAccumulatedMs = 0L
        lastRecordedPlayId = null
        clearABLoop()
        cancelSleepTimer()
        _progress.update {
            it.copy(positionMs = 0L, durationMs = 0L, sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = false)
        }
        _state.update {
            it.copy(
                currentTrack = null,
                queue = emptyList(),
                currentIndex = 0,
                isPlaying = false,
                positionMs = 0L,
                durationMs = 0L
            )
        }
        withController { mc ->
            runCatching {
                mc.stop()
                mc.clearMediaItems()
            }
        }
    }

    fun setVolume(volume: Float) {
        fadeInJob?.cancel()
        val clamped = volume.coerceIn(0f, 1f)
        targetVolume = clamped
        isMuted = false
        val rgApp = resolveReplayGain()
        runCatching {
            controller?.volume = rgApp.deckVolume
            appliedVolume = rgApp.deckVolume
        }
        _state.update {
            it.copy(
                volume = clamped,
                isMuted = false,
                replayGainAppliedDb = rgApp.appliedDb,
                replayGainActive = rgApp.isActive
            )
        }
        scope.launch { preferences.setVolumeAndMute(clamped, false) }
    }

    fun toggleMute() {
        fadeInJob?.cancel()
        val nextMuted = !isMuted
        isMuted = nextMuted
        val rgApp = resolveReplayGain()
        runCatching {
            controller?.volume = rgApp.deckVolume
            appliedVolume = rgApp.deckVolume
        }
        _state.update {
            it.copy(
                isMuted = nextMuted,
                replayGainAppliedDb = rgApp.appliedDb,
                replayGainActive = rgApp.isActive
            )
        }
        scope.launch { preferences.setVolumeAndMute(targetVolume, nextMuted) }
    }

    fun setPlaybackSpeedAndPitch(speed: Float, pitch: Float) {
        val safeSpeed = speed.coerceIn(0.5f, 2.0f)
        val safePitch = pitch.coerceIn(0.5f, 2.0f)
        val nextPreservePitch = if (kotlin.math.abs(safePitch - 1.0f) > 0.01f) false else preservePitch
        preservePitch = nextPreservePitch
        runCatching {
            controller?.playbackParameters = PlaybackParameters(safeSpeed, safePitch)
            appliedSpeed = safeSpeed
            appliedPitch = safePitch
        }
        _state.update { it.copy(playbackSpeed = safeSpeed, playbackPitch = safePitch) }
        scope.launch { preferences.setPlaybackSpeedAndPitch(safeSpeed, safePitch, nextPreservePitch) }
    }

    fun toggleAbLoopPoint() {
        val pos = _progress.value.positionMs
        val a = _state.value.abLoopStartMs
        val b = _state.value.abLoopEndMs
        when {
            a == null -> _state.update { it.copy(abLoopStartMs = pos, abLoopEndMs = null) }
            b == null -> {
                if (pos > a + 500L) {
                    _state.update { it.copy(abLoopEndMs = pos) }
                    seekTo(a)
                } else {
                    _state.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
                }
            }
            else -> clearABLoop()
        }
    }

    fun clearABLoop() {
        _state.update { it.copy(abLoopStartMs = null, abLoopEndMs = null) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepTimerJob?.cancel()
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        val durationMs = minutes * 60_000L
        sleepEndTimeMs = System.currentTimeMillis() + durationMs
        _progress.update { it.copy(sleepTimerRemainingMs = durationMs, sleepAtEndOfTrack = false) }
        _state.update { it.copy(sleepTimerRemainingMs = durationMs, sleepAtEndOfTrack = false) }
        sleepTimerJob = scope.launch {
            while (isActive) {
                val rem = (sleepEndTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _progress.update { it.copy(sleepTimerRemainingMs = rem, sleepAtEndOfTrack = false) }
                val fadeWindowMs = sleepTimerFadeOutSeconds.coerceIn(0, 60) * 1_000L
                if (fadeWindowMs > 0L && rem <= fadeWindowMs && rem > 0L && !isMuted) {
                    fadeInJob?.cancel()
                    val mult = SleepTimerPolicy.fadeMultiplier(rem, sleepTimerFadeOutSeconds)
                    runCatching { controller?.volume = effectiveTargetVolumeForCurrent() * mult }
                }
                if (rem == 0L) {
                    val resetVol = effectiveTargetVolumeForCurrent()
                    runCatching {
                        controller?.pause()
                        controller?.volume = resetVol
                        appliedVolume = resetVol
                    }
                    _progress.update { it.copy(sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = false) }
                    _state.update { it.copy(sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = false) }
                    break
                }
                delay(if (fadeWindowMs > 0L && rem <= fadeWindowMs) 250L else 1_000L)
            }
        }
    }

    fun setSleepEndOfTrack(enabled: Boolean) {
        sleepTimerJob?.cancel()
        _progress.update { it.copy(sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = enabled) }
        _state.update { it.copy(sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = enabled) }
    }

    fun cancelSleepTimer() {
        fadeInJob?.cancel()
        sleepTimerJob?.cancel()
        sleepEndTimeMs = 0L
        val resetVol = effectiveTargetVolumeForCurrent()
        runCatching {
            controller?.volume = resetVol
            appliedVolume = resetVol
        }
        _progress.update { it.copy(sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = false) }
        _state.update { it.copy(sleepTimerRemainingMs = 0L, sleepAtEndOfTrack = false) }
    }

    fun refreshTrackInQueue(updated: TrackEntity) {
        activeQueue = activeQueue.map { if (it.id == updated.id) updated else it }
        val rgApp = resolveReplayGain(updated)
        _state.update { cur ->
            val isCur = cur.currentTrack?.id == updated.id
            cur.copy(
                currentTrack = if (isCur) updated else cur.currentTrack,
                queue = activeQueue,
                replayGainAppliedDb = if (isCur) rgApp.appliedDb else cur.replayGainAppliedDb,
                replayGainActive = if (isCur) rgApp.isActive else cur.replayGainActive
            )
        }
    }

    fun removeTrackFromQueueById(trackId: String) {
        val idx = activeQueue.indexOfFirst { it.id == trackId }
        if (idx >= 0) removeFromQueue(idx)
    }

    private fun syncQueueState(mc: MediaController) {
        if (isUpdatingControllerWindow) return
        val mediaId = runCatching { mc.currentMediaItem?.mediaId }.getOrNull()
        val playerIdx = runCatching { mc.currentMediaItemIndex }.getOrDefault(-1)
        val mappedGlobal = if (playerIdx >= 0) controllerWindowStart + playerIdx else -1
        val matchedIndex = when {
            mappedGlobal in activeQueue.indices &&
                (mediaId == null || activeQueue[mappedGlobal].id == mediaId) -> mappedGlobal
            mediaId != null -> activeQueue.indexOfFirst { it.id == mediaId }.takeIf { it >= 0 } ?: 0
            else -> mappedGlobal.coerceIn(0, (activeQueue.size - 1).coerceAtLeast(0))
        }
        val track = activeQueue.getOrNull(matchedIndex) ?: _state.value.currentTrack
        val duration = runCatching { mc.duration }.getOrDefault(0L).takeIf { it > 0 } ?: track?.durationMs ?: 0L
        val pos = runCatching { mc.currentPosition.coerceAtLeast(0L) }.getOrDefault(_progress.value.positionMs)
        val rgApp = resolveReplayGain(track)

        _progress.update { cur ->
            if (cur.positionMs == pos && cur.durationMs == duration) cur
            else cur.copy(positionMs = pos, durationMs = duration)
        }
        val playingNow = runCatching { mc.isPlaying }.getOrDefault(_state.value.isPlaying)
        val shuffleNow = runCatching { mc.shuffleModeEnabled }.getOrDefault(_state.value.shuffleEnabled)
        val sessionIdNow = audioEffectsManager.sessionIdFlow.value
        _state.update { cur ->
            if (cur.currentTrack == track &&
                cur.queue === activeQueue &&
                cur.currentIndex == matchedIndex &&
                cur.isPlaying == playingNow &&
                cur.positionMs == pos &&
                cur.durationMs == duration &&
                cur.shuffleEnabled == shuffleNow &&
                cur.audioSessionId == sessionIdNow &&
                cur.replayGainMode == replayGainMode &&
                cur.replayGainAppliedDb == rgApp.appliedDb &&
                cur.replayGainActive == rgApp.isActive
            ) {
                cur
            } else {
                cur.copy(
                    currentTrack = track,
                    queue = activeQueue,
                    currentIndex = matchedIndex,
                    isPlaying = playingNow,
                    positionMs = pos,
                    durationMs = duration,
                    shuffleEnabled = shuffleNow,
                    audioSessionId = sessionIdNow,
                    replayGainMode = replayGainMode,
                    replayGainAppliedDb = rgApp.appliedDb,
                    replayGainActive = rgApp.isActive
                )
            }
        }
    }

    private fun setControllerQueueWindow(
        mc: MediaController,
        queue: List<TrackEntity>,
        globalIndex: Int,
        positionMs: Long,
        autoPlay: Boolean
    ) {
        if (queue.isEmpty()) {
            controllerWindowStart = 0
            controllerWindowEnd = 0
            runCatching {
                mc.stop()
                mc.clearMediaItems()
            }
            return
        }
        val safeGlobal = globalIndex.coerceIn(0, queue.lastIndex)
        val maxWindow = QueueWindowPolicy.maxControllerWindow(performanceProfile.isLowEnd)
        val range = QueueWindowPolicy.computeWindow(queue.size, safeGlobal, maxWindow)
        val windowTracks = queue.subList(range.first, range.last + 1)
        val localIndex = (safeGlobal - range.first).coerceIn(0, windowTracks.lastIndex)
        val hiddenTitle = context.getString(R.string.notification_hidden_title)
        val hiddenArtist = context.getString(R.string.notification_hidden_artist)
        val mediaItems = windowTracks.map { it.toMediaItem(hiddenTitle, hiddenArtist) }
        val safePos = positionMs.coerceAtLeast(0L)

        isUpdatingControllerWindow = true
        try {
            runCatching {
                val chunks = mediaItems.chunked(QueueWindowPolicy.BINDER_CHUNK_SIZE)
                if (chunks.size <= 1) {
                    mc.setMediaItems(mediaItems, localIndex, safePos)
                } else {
                    mc.setMediaItems(chunks.first(), 0, 0L)
                    for (i in 1 until chunks.size) {
                        mc.addMediaItems(chunks[i])
                    }
                    mc.seekTo(localIndex, safePos)
                }
                mc.prepare()
                if (autoPlay) {
                    mc.play()
                }
                controllerWindowStart = range.first
                controllerWindowEnd = range.last + 1
            }.onFailure { err ->
                _errors.trySend("Playback queue sync failed: ${err.localizedMessage ?: "service busy"}")
            }
        } finally {
            isUpdatingControllerWindow = false
        }
    }

    private fun maybeExtendForwardWindow(mc: MediaController, globalIdx: Int) {
        val shuffleOn = runCatching { mc.shuffleModeEnabled }.getOrDefault(true)
        if (shuffleOn || activeQueue.isEmpty()) return
        if (controllerWindowEnd < activeQueue.size && globalIdx >= controllerWindowEnd - 5) {
            val nextEnd = (controllerWindowEnd + QueueWindowPolicy.BINDER_CHUNK_SIZE).coerceAtMost(activeQueue.size)
            if (nextEnd > controllerWindowEnd) {
                val hiddenTitle = context.getString(R.string.notification_hidden_title)
                val hiddenArtist = context.getString(R.string.notification_hidden_artist)
                val extra = activeQueue.subList(controllerWindowEnd, nextEnd).map { it.toMediaItem(hiddenTitle, hiddenArtist) }
                runCatching { mc.addMediaItems(extra) }.onSuccess {
                    controllerWindowEnd = nextEnd
                    val maxAllowed = QueueWindowPolicy.maxControllerWindow(performanceProfile.isLowEnd) +
                        QueueWindowPolicy.BINDER_CHUNK_SIZE
                    val currentCount = controllerWindowEnd - controllerWindowStart
                    val playerLocalIdx = runCatching { mc.currentMediaItemIndex }.getOrDefault(0)
                    if (currentCount > maxAllowed && playerLocalIdx > QueueWindowPolicy.BINDER_CHUNK_SIZE) {
                        val trimCount = minOf(QueueWindowPolicy.BINDER_CHUNK_SIZE, playerLocalIdx - 5)
                        if (trimCount > 0) {
                            runCatching { mc.removeMediaItems(0, trimCount) }.onSuccess {
                                controllerWindowStart += trimCount
                            }
                        }
                    }
                }
            }
        }
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            var cachedDurationMediaId: String? = null
            var cachedDurationMs = 0L
            while (isActive) {
                val mc = controller
                val isPlaying = mc != null && runCatching { mc.isPlaying }.getOrDefault(false)
                if (isPlaying) {
                    val pos = runCatching { mc.currentPosition.coerceAtLeast(0L) }.getOrDefault(_progress.value.positionMs)
                    val curState = _state.value
                    val a = curState.abLoopStartMs
                    val b = curState.abLoopEndMs
                    if (a != null && b != null && pos >= b) {
                        runCatching { mc.seekTo(a) }
                    }
                    val curProgress = _progress.value
                    val curId = curState.currentTrack?.id
                    if (curId != cachedDurationMediaId || cachedDurationMs <= 0L) {
                        val queried = runCatching { mc.duration }.getOrDefault(0L)
                        cachedDurationMediaId = curId
                        cachedDurationMs = queried.takeIf { it > 0L }
                            ?: curProgress.durationMs.takeIf { it > 0L }
                            ?: curState.durationMs
                    }
                    val dur = cachedDurationMs.takeIf { it > 0L }
                        ?: curProgress.durationMs.takeIf { it > 0L }
                        ?: curState.durationMs
                    if (uiVisible && (pos != curProgress.positionMs || dur != curProgress.durationMs)) {
                        _progress.update { it.copy(positionMs = pos, durationMs = dur) }
                    }
                    val nowWall = System.currentTimeMillis()
                    if (VelvetPlayerWidgetProvider.mightHaveWidgets() && curState.currentTrack != null && dur > 0L) {
                        val widgetIntervalMs = when {
                            uiVisible && ecoModeEnabled -> 4_000L
                            uiVisible -> 2_000L
                            ecoModeEnabled || performanceProfile.isExtremeLow -> 2_000L
                            else -> 1_000L
                        }
                        if (lastWidgetPushWallMs == 0L || nowWall - lastWidgetPushWallMs >= widgetIntervalMs) {
                            lastWidgetPushWallMs = nowWall
                            VelvetPlayerWidgetProvider.requestProgressUpdate(
                                context,
                                curState.copy(positionMs = pos, durationMs = dur)
                            )
                        }
                    }
                    val persistIntervalMs = if (performanceProfile.isLowEnd) 20_000L else 10_000L
                    if (lastPositionPersistWallMs == 0L || nowWall - lastPositionPersistWallMs >= persistIntervalMs) {
                        persistCurrentPosition(nowWall, pos)
                    }
                    val deltaMs = if (lastTickWallMs > 0L) (nowWall - lastTickWallMs).coerceIn(0L, 4_000L) else 0L
                    lastTickWallMs = nowWall
                    val current = curState.currentTrack
                    if (current != null) {
                        if (activePlayTrackId != current.id) {
                            activePlayTrackId = current.id
                            activePlayAccumulatedMs = 0L
                        }
                        activePlayAccumulatedMs += deltaMs
                        if (lastRecordedPlayId != current.id &&
                            PlayThresholdPolicy.shouldCountAsPlay(
                                activePlayAccumulatedMs,
                                dur.coerceAtLeast(current.durationMs)
                            )
                        ) {
                            lastRecordedPlayId = current.id
                            scope.launch { repository.recordPlay(current.id, activePlayAccumulatedMs) }
                        }
                    }
                } else {
                    lastTickWallMs = 0L
                    break
                }
                val intervalMs = when {
                    !uiVisible && VelvetPlayerWidgetProvider.mightHaveWidgets() ->
                        if (ecoModeEnabled || performanceProfile.isExtremeLow) 2_000L else 1_000L
                    !uiVisible && _state.value.abLoopStartMs == null -> 2_000L
                    ecoModeEnabled -> performanceProfile.ecoPositionTickerIntervalMs
                    !isNowPlayingExpanded && _state.value.abLoopStartMs == null ->
                        maxOf(performanceProfile.positionTickerIntervalMs, 400L)
                    else -> performanceProfile.positionTickerIntervalMs
                }
                delay(intervalMs)
            }
        }
    }

    private fun persistCurrentPosition(
        nowWallMs: Long = System.currentTimeMillis(),
        livePosMs: Long = _progress.value.positionMs
    ) {
        if (!rememberPlaybackPosition) return
        val track = _state.value.currentTrack ?: return
        lastPositionPersistWallMs = nowWallMs
        scope.launch {
            preferences.saveLastPlayback(track.id, livePosMs)
        }
    }

    fun onUiDetached() {
        uiVisible = false
        val st = _state.value
        val prog = _progress.value
        if (st.isPlaying && VelvetPlayerWidgetProvider.mightHaveWidgets()) {
            if (st.currentTrack != null && prog.durationMs > 0L) {
                lastWidgetPushWallMs = System.currentTimeMillis()
                VelvetPlayerWidgetProvider.requestProgressUpdate(
                    context,
                    st.copy(positionMs = prog.positionMs, durationMs = prog.durationMs)
                )
            }
            startPositionTicker()
        } else {
            positionTickerJob?.cancel()
            positionTickerJob = null
        }
        persistCurrentPosition()
    }

    fun release() {
        if (isReleased) return
        isReleased = true
        fadeInJob?.cancel()
        positionTickerJob?.cancel()
        sleepTimerJob?.cancel()
        val track = _state.value.currentTrack
        val pos = _progress.value.positionMs
        if (rememberPlaybackPosition && track != null) {
            val safePersistHandler = CoroutineExceptionHandler { _, _ -> }
            CoroutineScope(Dispatchers.IO + safePersistHandler).launch {
                runCatching { preferences.saveLastPlayback(track.id, pos) }
            }
        }
        pendingCommands.clear()
        controllerFuture?.let { runCatching { MediaController.releaseFuture(it) } }
        controllerFuture = null
        controller = null
        scope.cancel()
    }

    private fun refreshControllerNotificationMetadata(mc: MediaController) {
        if (activeQueue.isEmpty()) return
        val hiddenTitle = context.getString(R.string.notification_hidden_title)
        val hiddenArtist = context.getString(R.string.notification_hidden_artist)
        val count = runCatching { mc.mediaItemCount }.getOrDefault(0)
        for (localIdx in 0 until count) {
            val globalIdx = controllerWindowStart + localIdx
            if (globalIdx in activeQueue.indices) {
                runCatching { mc.replaceMediaItem(localIdx, activeQueue[globalIdx].toMediaItem(hiddenTitle, hiddenArtist)) }
            }
        }
    }

    private fun TrackEntity.toMediaItem(
        hiddenTitle: String = context.getString(R.string.notification_hidden_title),
        hiddenArtist: String = context.getString(R.string.notification_hidden_artist)
    ): MediaItem {
        return MediaNotificationManager.buildMediaItem(
            track = this,
            showTrackInfo = notificationTrackInfo,
            showAlbumArtwork = notificationAlbumArtwork,
            hiddenTitle = hiddenTitle,
            hiddenArtist = hiddenArtist
        )
    }
}
