package com.example.player

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Pure mathematical resampler mapping a 10-band ISO graphic/parametric curve
 * (31 Hz .. 16 kHz) with configurable bandwidth Q onto whatever hardware band
 * count (1..16) the device's Android Equalizer DSP exposes.
 */
object ParametricEqResampler {

    val TEN_BAND_FREQUENCIES_HZ: List<Int> = listOf(
        31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000
    )

    val TEN_BAND_LABELS: List<String> = listOf(
        "31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k"
    )

    const val MIN_Q = 0.5f
    const val MAX_Q = 4.0f
    const val DEFAULT_Q = 1.0f

    /**
     * Evaluates the composite Gaussian bell response at [targetHz] across the 10 ISO bands
     * in log2-frequency space. Higher [qFactor] narrows each band's influence (surgical EQ);
     * lower [qFactor] blends neighboring bands more smoothly (broad shelving feel).
     */
    fun evaluateAtFrequency(
        targetHz: Int,
        tenBandLevelsMb: List<Int>,
        qFactor: Float,
        minMb: Int,
        maxMb: Int
    ): Int {
        if (tenBandLevelsMb.isEmpty()) return 0
        val safeTarget = targetHz.coerceAtLeast(20).toDouble()
        val safeQ = qFactor.takeIf { it.isFinite() }?.coerceIn(MIN_Q, MAX_Q)?.toDouble() ?: 1.0
        val logTarget = ln(safeTarget)
        val sigma = (0.72 / safeQ).coerceIn(0.18, 1.8) // bandwidth in ln(Hz)

        var weightedSum = 0.0
        var weightTotal = 0.0

        val count = minOf(tenBandLevelsMb.size, TEN_BAND_FREQUENCIES_HZ.size)
        for (i in 0 until count) {
            val center = TEN_BAND_FREQUENCIES_HZ[i].toDouble()
            val diff = logTarget - ln(center)
            val w = exp(-(diff * diff) / (2.0 * sigma * sigma))
            weightedSum += w * tenBandLevelsMb[i].coerceIn(minMb, maxMb).toDouble()
            weightTotal += w
        }
        if (weightTotal <= 1e-9) return 0
        val result = (weightedSum / weightTotal).roundToInt()
        return result.coerceIn(minMb, maxMb)
    }

    /**
     * Resamples a 10-band curve onto [hardwareFrequenciesHz].
     */
    fun resampleToHardwareBands(
        tenBandLevelsMb: List<Int>,
        hardwareFrequenciesHz: List<Int>,
        qFactor: Float,
        minMb: Int,
        maxMb: Int
    ): List<Int> {
        if (hardwareFrequenciesHz.isEmpty()) return emptyList()
        return hardwareFrequenciesHz.map { hz ->
            evaluateAtFrequency(
                targetHz = hz,
                tenBandLevelsMb = tenBandLevelsMb,
                qFactor = qFactor,
                minMb = minMb,
                maxMb = maxMb
            )
        }
    }

    /**
     * Expands a 5-band (or arbitrary N-band) hardware curve into 10 ISO bands using
     * log-frequency linear interpolation so switching from Standard -> 10-Band preserves
     * the listener's current tonal shape seamlessly.
     */
    fun interpolateToTenBands(
        sourceFrequenciesHz: List<Int>,
        sourceLevelsMb: List<Int>,
        minMb: Int,
        maxMb: Int
    ): List<Int> {
        if (sourceFrequenciesHz.isEmpty() || sourceLevelsMb.isEmpty()) {
            return List(10) { 0 }
        }
        val pairs = sourceFrequenciesHz.indices.mapNotNull { idx ->
            val hz = sourceFrequenciesHz.getOrNull(idx)?.takeIf { it > 0 } ?: return@mapNotNull null
            val lvl = sourceLevelsMb.getOrNull(idx) ?: 0
            ln(hz.coerceAtLeast(20).toDouble()) to lvl.coerceIn(minMb, maxMb).toDouble()
        }.sortedBy { it.first }

        if (pairs.isEmpty()) return List(10) { 0 }

        return TEN_BAND_FREQUENCIES_HZ.map { targetHz ->
            val x = ln(targetHz.toDouble())
            val interpolated = when {
                x <= pairs.first().first -> pairs.first().second
                x >= pairs.last().first -> pairs.last().second
                else -> {
                    var out = 0.0
                    for (i in 0 until pairs.lastIndex) {
                        val (x0, y0) = pairs[i]
                        val (x1, y1) = pairs[i + 1]
                        if (x in x0..x1) {
                            val span = (x1 - x0).coerceAtLeast(1e-6)
                            val t = (x - x0) / span
                            out = y0 + (y1 - y0) * t
                            break
                        }
                    }
                    out
                }
            }
            interpolated.roundToInt().coerceIn(minMb, maxMb)
        }
    }

    fun parseTenBandCsv(csv: String): List<Int> {
        val parsed = csv.split(",").mapNotNull { it.trim().toIntOrNull() }
        return if (parsed.size == 10) parsed else List(10) { idx -> parsed.getOrElse(idx) { 0 } }
    }
}
