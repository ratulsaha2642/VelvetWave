package com.example.player

import androidx.annotation.OptIn
import androidx.media3.common.Metadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.container.MdtaMetadataEntry
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import com.example.settings.ReplayGainMode
import kotlin.math.pow

data class ReplayGainInfo(
    val trackGainDb: Float? = null,
    val albumGainDb: Float? = null,
    val peakLinear: Float? = null
) {
    val hasAnyTag: Boolean
        get() = trackGainDb != null || albumGainDb != null || peakLinear != null
}

data class ReplayGainApplication(
    val deckVolume: Float,
    val appliedDb: Float,
    val isActive: Boolean,
    val isBypassedForEco: Boolean,
    val usedUntaggedFallback: Boolean
)

object ReplayGainEngine {

    private val numberRegex = Regex("([+-]?\\d+(?:\\.\\d+)?)")

    fun parseDbTag(raw: String?): Float? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val match = numberRegex.find(text) ?: return null
        val parsed = match.groupValues[1].toFloatOrNull() ?: return null
        if (!parsed.isFinite()) return null
        return parsed.coerceIn(-24f, 18f)
    }

    fun parsePeakTag(raw: String?): Float? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val match = numberRegex.find(text) ?: return null
        val parsed = match.groupValues[1].toFloatOrNull() ?: return null
        if (!parsed.isFinite() || parsed <= 0f) return null
        return parsed.coerceIn(0.01f, 2.0f)
    }

    /**
     * Parses R128_TRACK_GAIN / R128_ALBUM_GAIN (Q7.8 fixed-point 1/256 dB, referenced to -23 LUFS).
     * Adds +5.0 dB so it aligns cleanly with the standard -18 LUFS ReplayGain target.
     */
    fun parseR128Tag(raw: String?): Float? {
        val q78 = raw?.trim()?.toIntOrNull() ?: return null
        val db = (q78 / 256f) + 5.0f
        return db.coerceIn(-24f, 18f)
    }

    @OptIn(UnstableApi::class)
    fun extractFromMedia3Metadata(metadata: Metadata?): ReplayGainInfo? {
        if (metadata == null || metadata.length() == 0) return null
        var trackDb: Float? = null
        var albumDb: Float? = null
        var peak: Float? = null

        for (i in 0 until metadata.length()) {
            when (val entry = metadata.get(i)) {
                is VorbisComment -> {
                    val key = entry.key.trim().uppercase()
                    val value = entry.value
                    when (key) {
                        "REPLAYGAIN_TRACK_GAIN" -> trackDb = parseDbTag(value) ?: trackDb
                        "REPLAYGAIN_ALBUM_GAIN" -> albumDb = parseDbTag(value) ?: albumDb
                        "REPLAYGAIN_TRACK_PEAK", "REPLAYGAIN_ALBUM_PEAK" ->
                            peak = parsePeakTag(value) ?: peak
                        "R128_TRACK_GAIN" -> if (trackDb == null) trackDb = parseR128Tag(value)
                        "R128_ALBUM_GAIN" -> if (albumDb == null) albumDb = parseR128Tag(value)
                    }
                }

                is TextInformationFrame -> {
                    val desc = entry.description?.trim()?.uppercase().orEmpty()
                    val idUpper = entry.id.trim().uppercase()
                    val firstVal = entry.values.firstOrNull()
                    if (idUpper == "TXXX") {
                        when (desc) {
                            "REPLAYGAIN_TRACK_GAIN" -> trackDb = parseDbTag(firstVal) ?: trackDb
                            "REPLAYGAIN_ALBUM_GAIN" -> albumDb = parseDbTag(firstVal) ?: albumDb
                            "REPLAYGAIN_TRACK_PEAK", "REPLAYGAIN_ALBUM_PEAK" ->
                                peak = parsePeakTag(firstVal) ?: peak
                        }
                    }
                }

                is MdtaMetadataEntry -> {
                    val key = entry.key.trim().uppercase()
                    if (key.contains("REPLAYGAIN")) {
                        val strVal = runCatching { String(entry.value, Charsets.UTF_8) }.getOrNull()
                        when {
                            key.contains("TRACK_GAIN") -> trackDb = parseDbTag(strVal) ?: trackDb
                            key.contains("ALBUM_GAIN") -> albumDb = parseDbTag(strVal) ?: albumDb
                            key.contains("PEAK") -> peak = parsePeakTag(strVal) ?: peak
                        }
                    }
                }
            }
        }

        val info = ReplayGainInfo(trackDb, albumDb, peak)
        return if (info.hasAnyTag) info else null
    }

    /**
     * Computes effective ExoPlayer deck volume multiplier.
     * Untagged files safely fall back to 0 dB (no blind amplification), and Eco-HiFi mode
     * bypasses ReplayGain completely so bit-direct offload remains untouched.
     */
    fun computeVolume(
        masterVolume: Float,
        isMuted: Boolean,
        replayGainMode: ReplayGainMode,
        ecoHiFiMode: Boolean,
        trackGainDb: Float?,
        albumGainDb: Float?,
        peakLinear: Float?,
        softClippingProtection: Boolean = true
    ): ReplayGainApplication {
        val safeMaster = masterVolume.coerceIn(0f, 1f)
        if (isMuted) {
            return ReplayGainApplication(
                deckVolume = 0f,
                appliedDb = 0f,
                isActive = false,
                isBypassedForEco = false,
                usedUntaggedFallback = false
            )
        }
        if (replayGainMode == ReplayGainMode.OFF) {
            return ReplayGainApplication(
                deckVolume = safeMaster,
                appliedDb = 0f,
                isActive = false,
                isBypassedForEco = false,
                usedUntaggedFallback = false
            )
        }
        if (ecoHiFiMode) {
            return ReplayGainApplication(
                deckVolume = safeMaster,
                appliedDb = 0f,
                isActive = false,
                isBypassedForEco = true,
                usedUntaggedFallback = false
            )
        }

        val chosenDb = when (replayGainMode) {
            ReplayGainMode.OFF -> null
            ReplayGainMode.TRACK -> trackGainDb ?: albumGainDb
            ReplayGainMode.ALBUM -> albumGainDb ?: trackGainDb
        }

        if (chosenDb == null) {
            return ReplayGainApplication(
                deckVolume = safeMaster,
                appliedDb = 0f,
                isActive = false,
                isBypassedForEco = false,
                usedUntaggedFallback = true
            )
        }

        var gainLinear = 10.0.pow(chosenDb / 20.0).toFloat()
        if (softClippingProtection && peakLinear != null && peakLinear > 0f) {
            if (gainLinear * peakLinear > 1.0f) {
                gainLinear = (1.0f / peakLinear).coerceAtMost(gainLinear)
            }
        }
        val effectiveLinear = (safeMaster * gainLinear).coerceIn(0f, 1f)
        val effectiveDb = if (gainLinear > 0f && safeMaster > 0f) {
            (20.0 * kotlin.math.log10((effectiveLinear / safeMaster).toDouble())).toFloat()
        } else {
            0f
        }
        return ReplayGainApplication(
            deckVolume = effectiveLinear,
            appliedDb = effectiveDb,
            isActive = true,
            isBypassedForEco = false,
            usedUntaggedFallback = false
        )
    }
}
