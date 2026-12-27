@file:Suppress("DEPRECATION")

package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.example.data.model.EqualizerState
import com.example.domain.LiveAudioFormat
import com.example.settings.DebugLogLevel
import com.example.settings.StorageAndDiagnosticsManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalCoroutinesApi::class)
class AudioEffectsManager {

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private val _sessionIdFlow = MutableStateFlow(0)
    val sessionIdFlow: StateFlow<Int> = _sessionIdFlow.asStateFlow()

    private val _liveAudioFormat = MutableStateFlow<LiveAudioFormat?>(null)
    val liveAudioFormat: StateFlow<LiveAudioFormat?> = _liveAudioFormat.asStateFlow()

    fun updateLiveAudioFormat(format: LiveAudioFormat?) {
        _liveAudioFormat.value = format
    }

    private val effectDispatcher = Dispatchers.Default.limitedParallelism(1)
    private val effectScope = CoroutineScope(
        SupervisorJob() + effectDispatcher + CoroutineExceptionHandler { _, err ->
            StorageAndDiagnosticsManager.logEvent(
                DebugLogLevel.ERRORS,
                "AudioEffects",
                "Effect error: ${err.javaClass.simpleName}: ${err.localizedMessage.orEmpty()}"
            )
        }
    )
    private val hardwareLock = Any()
    private val attachLock = Any()
    private var pendingAttachJob: Job? = null

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentSessionId: Int = 0
    private var allocationAttemptedSessionId: Int = 0
    private var cachedEqBandCount: Int = 0
    private var cachedBassStrengthSupported: Boolean = false
    private var cachedVirtStrengthSupported: Boolean = false

    @Volatile
    private var loudnessNormActive: Boolean = false

    @Volatile
    private var outputGainDb: Float = 0f

    @Volatile
    private var softClippingProtection: Boolean = true

    fun attachToAudioSession(sessionId: Int) {
        if (sessionId <= 0) return
        _sessionIdFlow.value = sessionId
        synchronized(attachLock) {
            pendingAttachJob?.cancel()
            pendingAttachJob = effectScope.launch {
                delay(60L)
                attachOnWorker(sessionId)
            }
        }
    }

    private fun shouldAllocateNativeEffectsLocked(): Boolean {
        val s = _state.value
        return s.enabled || loudnessNormActive || outputGainDb != 0f
    }

    private fun attachOnWorker(sessionId: Int) {
        synchronized(hardwareLock) {
            if (sessionId <= 0) return
            val shouldAllocate = shouldAllocateNativeEffectsLocked()
            if (sessionId == currentSessionId) {
                if (!shouldAllocate) {
                    releaseHardwareLocked(clearSessionFlow = false, clearSessionId = false)
                    return
                }
                if (allocationAttemptedSessionId == sessionId) {
                    applyCurrentToHardwareLocked()
                    return
                }
            }
            releaseHardwareLocked(clearSessionFlow = false, clearSessionId = true)
            currentSessionId = sessionId
            if (!shouldAllocate) {
                return
            }
            allocationAttemptedSessionId = sessionId

            var hardwareReady = false
            var frequencies = listOf(60, 230, 910, 3600, 14000)
            var minMb = -1500
            var maxMb = 1500

            runCatching {
                val eq = Equalizer(0, sessionId)
                equalizer = eq
                val numBands = eq.numberOfBands.toInt().coerceIn(1, 16)
                cachedEqBandCount = numBands
                val range = eq.bandLevelRange
                if (range != null && range.size >= 2 && range[1] > range[0]) {
                    minMb = range[0].toInt()
                    maxMb = range[1].toInt()
                }
                frequencies = (0 until numBands).map { band ->
                    (eq.getCenterFreq(band.toShort()) / 1000).coerceAtLeast(20)
                }
                hardwareReady = true
            }.onFailure {
                runCatching { equalizer?.release() }
                equalizer = null
                cachedEqBandCount = 0
            }

            runCatching {
                val bb = BassBoost(0, sessionId)
                bassBoost = bb
                cachedBassStrengthSupported = bb.strengthSupported
            }.onFailure {
                runCatching { bassBoost?.release() }
                bassBoost = null
                cachedBassStrengthSupported = false
            }
            runCatching {
                val vz = Virtualizer(0, sessionId)
                virtualizer = vz
                cachedVirtStrengthSupported = vz.strengthSupported
            }.onFailure {
                runCatching { virtualizer?.release() }
                virtualizer = null
                cachedVirtStrengthSupported = false
            }
            runCatching { loudnessEnhancer = LoudnessEnhancer(sessionId) }
                .onFailure {
                    runCatching { loudnessEnhancer?.release() }
                    loudnessEnhancer = null
                }

            _state.update { current ->
                current.copy(
                    hardwareAvailable = hardwareReady,
                    bandFrequenciesHz = frequencies,
                    bandLevelsMb = resizeBands(current.bandLevelsMb, frequencies.size),
                    minLevelMb = minMb,
                    maxLevelMb = maxMb
                )
            }
            applyCurrentToHardwareLocked()
        }
    }

    fun setEnabled(enabled: Boolean) {
        if (_state.value.enabled == enabled) return
        _state.update { it.copy(enabled = enabled) }
        scheduleHardwareApply()
    }

    fun setLoudnessNormalization(enabled: Boolean) {
        if (loudnessNormActive == enabled) return
        loudnessNormActive = enabled
        scheduleHardwareApply()
    }

    fun setOutputGainAndProtection(gainDb: Float, softClipping: Boolean) {
        val clamped = gainDb.coerceIn(-6f, 6f)
        if (outputGainDb == clamped && softClippingProtection == softClipping) return
        outputGainDb = clamped
        softClippingProtection = softClipping
        scheduleHardwareApply()
    }

    fun setLoudnessGain(gainMb: Int) {
        val clamped = gainMb.coerceIn(0, 1000)
        if (_state.value.loudnessGainMb == clamped) return
        _state.update { it.copy(loudnessGainMb = clamped) }
        scheduleHardwareApply()
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        _state.update { current ->
            val updated = current.bandLevelsMb.toMutableList()
            if (bandIndex in updated.indices) {
                updated[bandIndex] = levelMb.coerceIn(current.minLevelMb, current.maxLevelMb)
            }
            current.copy(bandLevelsMb = updated, activePresetId = "custom")
        }
        scheduleHardwareApply()
    }

    fun setFine10BandMode(enabled: Boolean) {
        _state.update { current ->
            if (current.fine10BandMode == enabled) return@update current
            val nextTen = if (enabled && current.tenBandLevelsMb.all { it == 0 } && current.bandLevelsMb.any { it != 0 }) {
                ParametricEqResampler.interpolateToTenBands(
                    sourceFrequenciesHz = current.bandFrequenciesHz,
                    sourceLevelsMb = current.bandLevelsMb,
                    minMb = current.minLevelMb,
                    maxMb = current.maxLevelMb
                )
            } else {
                current.tenBandLevelsMb
            }
            current.copy(
                fine10BandMode = enabled,
                tenBandLevelsMb = nextTen
            )
        }
        scheduleHardwareApply()
    }

    fun setTenBandLevel(bandIndex: Int, levelMb: Int) {
        _state.update { current ->
            val updatedTen = if (current.tenBandLevelsMb.size == 10) {
                current.tenBandLevelsMb.toMutableList()
            } else {
                MutableList(10) { idx -> current.tenBandLevelsMb.getOrElse(idx) { 0 } }
            }
            if (bandIndex in updatedTen.indices) {
                updatedTen[bandIndex] = levelMb.coerceIn(current.minLevelMb, current.maxLevelMb)
            }
            val mappedHardware = ParametricEqResampler.resampleToHardwareBands(
                tenBandLevelsMb = updatedTen,
                hardwareFrequenciesHz = current.bandFrequenciesHz,
                qFactor = current.parametricQ,
                minMb = current.minLevelMb,
                maxMb = current.maxLevelMb
            )
            current.copy(
                fine10BandMode = true,
                tenBandLevelsMb = updatedTen,
                bandLevelsMb = mappedHardware,
                activePresetId = "custom"
            )
        }
        scheduleHardwareApply()
    }

    fun setParametricQ(q: Float) {
        val clamped = q.takeIf { it.isFinite() }?.coerceIn(ParametricEqResampler.MIN_Q, ParametricEqResampler.MAX_Q)
            ?: ParametricEqResampler.DEFAULT_Q
        _state.update { current ->
            val mappedHardware = if (current.fine10BandMode) {
                ParametricEqResampler.resampleToHardwareBands(
                    tenBandLevelsMb = current.tenBandLevelsMb,
                    hardwareFrequenciesHz = current.bandFrequenciesHz,
                    qFactor = clamped,
                    minMb = current.minLevelMb,
                    maxMb = current.maxLevelMb
                )
            } else {
                current.bandLevelsMb
            }
            current.copy(
                parametricQ = clamped,
                bandLevelsMb = mappedHardware
            )
        }
        scheduleHardwareApply()
    }

    fun hydrateTenBandState(enabled: Boolean, tenBandLevelsMb: List<Int>, parametricQ: Float) {
        val normalizedTen = List(10) { idx -> tenBandLevelsMb.getOrElse(idx) { 0 } }
        val safeQ = parametricQ.takeIf { it.isFinite() }?.coerceIn(ParametricEqResampler.MIN_Q, ParametricEqResampler.MAX_Q)
            ?: ParametricEqResampler.DEFAULT_Q
        _state.update { current ->
            val clampedTen = normalizedTen.map { it.coerceIn(current.minLevelMb, current.maxLevelMb) }
            val mapped = if (enabled) {
                ParametricEqResampler.resampleToHardwareBands(
                    tenBandLevelsMb = clampedTen,
                    hardwareFrequenciesHz = current.bandFrequenciesHz,
                    qFactor = safeQ,
                    minMb = current.minLevelMb,
                    maxMb = current.maxLevelMb
                )
            } else {
                current.bandLevelsMb
            }
            current.copy(
                fine10BandMode = enabled,
                tenBandLevelsMb = clampedTen,
                parametricQ = safeQ,
                bandLevelsMb = mapped
            )
        }
        scheduleHardwareApply()
    }

    fun setBassBoost(strength: Int) {
        _state.update { it.copy(bassBoostStrength = strength.coerceIn(0, 1000), activePresetId = "custom") }
        scheduleHardwareApply()
    }

    fun setVirtualizer(strength: Int) {
        _state.update { it.copy(virtualizerStrength = strength.coerceIn(0, 1000), activePresetId = "custom") }
        scheduleHardwareApply()
    }

    fun setPreamp(preampDb: Float) {
        _state.update { it.copy(preampDb = preampDb.coerceIn(-6f, 6f), activePresetId = "custom") }
        scheduleHardwareApply()
    }

    fun applyPreset(
        presetId: String,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int,
        virtualizerStrength: Int,
        preampDb: Float,
        loudnessGainMb: Int = _state.value.loudnessGainMb
    ) {
        _state.update { current ->
            val resized = resizeBands(bandLevelsMb, current.bandFrequenciesHz.size)
            val tenMapped = if (current.fine10BandMode) {
                ParametricEqResampler.interpolateToTenBands(
                    sourceFrequenciesHz = current.bandFrequenciesHz,
                    sourceLevelsMb = resized,
                    minMb = current.minLevelMb,
                    maxMb = current.maxLevelMb
                )
            } else {
                current.tenBandLevelsMb
            }
            current.copy(
                activePresetId = presetId,
                bandLevelsMb = resized,
                tenBandLevelsMb = tenMapped,
                bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
                virtualizerStrength = virtualizerStrength.coerceIn(0, 1000),
                preampDb = preampDb.coerceIn(-6f, 6f),
                loudnessGainMb = loudnessGainMb.coerceIn(0, 1000)
            )
        }
        scheduleHardwareApply()
    }

    private fun scheduleHardwareApply() {
        val sid = _sessionIdFlow.value
        if (sid <= 0 && currentSessionId <= 0) return
        effectScope.launch {
            synchronized(hardwareLock) {
                val targetSession = currentSessionId.takeIf { it > 0 } ?: _sessionIdFlow.value
                if (targetSession <= 0) return@synchronized
                val shouldAllocate = shouldAllocateNativeEffectsLocked()
                when {
                    !shouldAllocate && allocationAttemptedSessionId != 0 -> {
                        releaseHardwareLocked(clearSessionFlow = false, clearSessionId = false)
                    }
                    shouldAllocate && allocationAttemptedSessionId != targetSession -> {
                        attachOnWorker(targetSession)
                    }
                    else -> {
                        applyCurrentToHardwareLocked()
                    }
                }
            }
        }
    }

    private fun applyCurrentToHardwareLocked() {
        val s = _state.value
        val preampMb = ((s.preampDb + outputGainDb) * 100f).roundToInt()

        runCatching {
            equalizer?.let { eq ->
                eq.enabled = s.enabled
                val numBands = cachedEqBandCount.coerceAtLeast(0)
                val targetBands = if (s.fine10BandMode) {
                    ParametricEqResampler.resampleToHardwareBands(
                        tenBandLevelsMb = s.tenBandLevelsMb,
                        hardwareFrequenciesHz = s.bandFrequenciesHz,
                        qFactor = s.parametricQ,
                        minMb = s.minLevelMb,
                        maxMb = s.maxLevelMb
                    )
                } else {
                    s.bandLevelsMb
                }
                val peakBand = (targetBands.maxOrNull() ?: 0).coerceAtLeast(0)
                val softCeilingMb = if (softClippingProtection && peakBand + preampMb > s.maxLevelMb) {
                    (s.maxLevelMb - peakBand).coerceAtMost(preampMb)
                } else preampMb
                for (i in 0 until numBands) {
                    val raw = targetBands.getOrElse(i) { 0 } + softCeilingMb
                    val clamped = raw.coerceIn(s.minLevelMb, s.maxLevelMb).toShort()
                    eq.setBandLevel(i.toShort(), clamped)
                }
            }
        }.onFailure {
            runCatching { equalizer?.release() }
            equalizer = null
            cachedEqBandCount = 0
        }

        runCatching {
            bassBoost?.let { bb ->
                val enableBass = s.enabled && s.bassBoostStrength > 0
                bb.enabled = enableBass
                if (enableBass && cachedBassStrengthSupported) {
                    bb.setStrength(s.bassBoostStrength.toShort())
                }
            }
        }.onFailure {
            runCatching { bassBoost?.release() }
            bassBoost = null
            cachedBassStrengthSupported = false
        }

        runCatching {
            virtualizer?.let { vz ->
                val enableVirt = s.enabled && s.virtualizerStrength > 0
                vz.enabled = enableVirt
                if (enableVirt && cachedVirtStrengthSupported) {
                    vz.setStrength(s.virtualizerStrength.toShort())
                }
            }
        }.onFailure {
            runCatching { virtualizer?.release() }
            virtualizer = null
            cachedVirtStrengthSupported = false
        }

        runCatching {
            loudnessEnhancer?.let { le ->
                val targetGain = when {
                    s.enabled && s.loudnessGainMb > 0 -> s.loudnessGainMb
                    loudnessNormActive -> 280
                    else -> 0
                }
                le.setTargetGain(targetGain)
                le.enabled = targetGain > 0
            }
        }.onFailure {
            runCatching { loudnessEnhancer?.release() }
            loudnessEnhancer = null
        }
    }

    private fun resizeBands(source: List<Int>, targetSize: Int): List<Int> {
        if (targetSize <= 0) return emptyList()
        if (source.size == targetSize) return source
        return List(targetSize) { idx -> source.getOrElse(idx) { 0 } }
    }

    fun releaseHardware(clearSessionFlow: Boolean = true) {
        synchronized(attachLock) {
            pendingAttachJob?.cancel()
            pendingAttachJob = null
        }
        if (clearSessionFlow) _sessionIdFlow.value = 0
        effectScope.launch {
            synchronized(hardwareLock) {
                releaseHardwareLocked(clearSessionFlow = clearSessionFlow, clearSessionId = true)
            }
        }
    }

    private fun releaseHardwareLocked(clearSessionFlow: Boolean, clearSessionId: Boolean = true) {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        allocationAttemptedSessionId = 0
        cachedEqBandCount = 0
        cachedBassStrengthSupported = false
        cachedVirtStrengthSupported = false
        if (clearSessionId) currentSessionId = 0
        if (clearSessionFlow) _sessionIdFlow.value = 0
    }
}
