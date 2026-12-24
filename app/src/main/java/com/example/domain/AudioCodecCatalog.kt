package com.example.domain

import android.content.Context
import android.media.MediaCodecList
import androidx.annotation.OptIn
import androidx.compose.runtime.Immutable
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import java.util.Locale

/**
 * Quality tier classification spanning ultra-efficient low-bitrate codecs (e.g. AMR, low-kbps Opus)
 * up through CD-quality lossless and studio Hi-Res lossless audio.
 */
enum class AudioQualityTier(
    val label: String,
    val shortLabel: String,
    val description: String,
    val rank: Int
) {
    HI_RES_LOSSLESS(
        label = "Hi-Res Lossless",
        shortLabel = "Hi-Res",
        description = "24-bit+ or >48 kHz studio master lossless",
        rank = 5
    ),
    LOSSLESS(
        label = "Lossless",
        shortLabel = "Lossless",
        description = "Bit-exact CD or 48 kHz uncompressed/lossless",
        rank = 4
    ),
    HIGH(
        label = "High Quality",
        shortLabel = "High",
        description = "Transparent high-bitrate Opus, AAC, Vorbis, MP3, or surround",
        rank = 3
    ),
    STANDARD(
        label = "Standard",
        shortLabel = "Std",
        description = "Balanced everyday listening bitrate",
        rank = 2
    ),
    COMPACT(
        label = "Compact",
        shortLabel = "Compact",
        description = "Low-bitrate voice, podcast, or space-saving audio",
        rank = 1
    )
}

@Immutable
data class LiveAudioFormat(
    val mediaId: String,
    val codec: String,
    val sampleMimeType: String = "",
    val codecsString: String = "",
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val bitrateKbps: Int = 0,
    val channelCount: Int = 0
)

@Immutable
data class CodecCapabilityInfo(
    val displayName: String,
    val codecKey: String,
    val mimeType: String,
    val tierRange: String,
    val supported: Boolean,
    val hardwareAccelerated: Boolean
)

/**
 * Single source of truth for audio extensions, MIME-to-codec resolution,
 * quality tiering (Compact -> Standard -> High -> Lossless -> Hi-Res),
 * live Media3 format decoding, and Android platform decoder probing.
 */
object AudioCodecCatalog {

    val SUPPORTED_EXTENSIONS: Set<String> = setOf(
        // Lossless & Hi-Res
        "flac", "alac", "wav", "wave", "aiff", "aif", "aifc", "pcm", "lpcm",
        "wv", "ape", "tta", "tak", "dsf", "dff", "dsd", "caf",
        // Modern / Transparent / Surround Lossy
        "opus", "oga", "ogg", "m4a", "m4b", "m4p", "mp4", "aac", "adts",
        "mp3", "mp2", "mpga", "ac3", "ec3", "eac3", "dts", "mpc",
        // Containers & Legacy / Compact / Voice
        "webm", "mka", "wma", "amr", "awb", "3gp", "3ga", "spx", "gsm"
    )

    val LOSSLESS_CODECS: Set<String> = setOf(
        "FLAC", "ALAC", "WAV", "AIFF", "PCM", "LPCM", "WV", "APE", "TTA", "TAK", "DSD", "DSF", "DFF", "CAF"
    )

    val BIT_DEPTH_PROBE_CODECS: Set<String> = setOf(
        "FLAC", "ALAC", "WAV", "AIFF", "PCM", "LPCM", "WV", "APE", "TTA", "TAK", "CAF", "MKA"
    )

    private val DSD_CODECS: Set<String> = setOf("DSD", "DSF", "DFF")
    private val SURROUND_HIGH_CODECS: Set<String> = setOf("EAC3", "EAC3 JOC", "DTS")
    private val COMPACT_VOICE_CODECS: Set<String> = setOf("AMR", "AMR-WB", "GSM", "SPEEX", "MP1")
    private val HE_AAC_CODECS: Set<String> = setOf("HE-AAC", "HE-AACv2", "HE-AACV2")
    private val MID_LOSSY_CODECS: Set<String> = setOf("AAC", "OGG", "VORBIS", "MPC")

    /**
     * MIME filters for Storage Access Framework document pickers so Android's
     * DocumentsUI allows selecting .opus, .flac, .wv, .dsf, .mka, .webm, etc.
     */
    val PICKER_MIME_TYPES: Array<String> = arrayOf(
        "audio/*",
        "application/ogg",
        "application/x-flac",
        "application/x-matroska",
        "video/webm",
        "application/octet-stream"
    )

    @Volatile
    private var cachedCapabilities: List<CodecCapabilityInfo>? = null

    fun isSupportedAudioFile(displayName: String, mimeType: String?): Boolean {
        val ext = displayName.substringAfterLast(".", "").lowercase(Locale.US)
        val mime = mimeType?.lowercase(Locale.US).orEmpty()
        return mime.startsWith("audio/") ||
            mime == "application/ogg" ||
            mime == "application/x-flac" ||
            mime == "application/x-matroska" ||
            ext in SUPPORTED_EXTENSIONS
    }

    fun isLosslessCodec(codec: String): Boolean =
        codec.trim().uppercase(Locale.US) in LOSSLESS_CODECS

    fun supportsBitDepthProbe(codec: String): Boolean =
        codec.trim().uppercase(Locale.US) in BIT_DEPTH_PROBE_CODECS

    fun resolveCodec(extRaw: String, mimeRaw: String, codecsRaw: String = ""): String {
        val ext = extRaw.trim().trimStart('.').uppercase(Locale.US)
        val mime = mimeRaw.trim().lowercase(Locale.US)
        val codecs = codecsRaw.trim().lowercase(Locale.US)

        return when {
            // Explicit codec parameter wins (crucial for .ogg/.webm/.mka/.m4a containers)
            codecs.contains("opus") || ext == "OPUS" || mime.contains("opus") -> "OPUS"
            codecs.contains("flac") || ext == "FLAC" || mime.contains("flac") -> "FLAC"
            codecs.contains("alac") || ext == "ALAC" || mime.contains("alac") -> "ALAC"
            codecs.contains("ec-3") || codecs.contains("eac3") || ext == "EAC3" || ext == "EC3" || mime.contains("eac3") || mime.contains("e-ac-3") -> "EAC3"
            codecs.contains("ac-3") || codecs.contains("ac3") || ext == "AC3" || mime.contains("ac3") || mime.contains("ac-3") -> "AC3"
            codecs.contains("dts") || ext == "DTS" || mime.contains("vnd.dts") || mime.contains("dts") -> "DTS"
            codecs.contains("vorbis") || mime.contains("vorbis") -> "OGG"
            codecs.contains("mp4a.40.29") -> "HE-AACv2"
            codecs.contains("mp4a.40.5") -> "HE-AAC"
            // DSD & studio lossless
            ext == "DSF" || mime.contains("dsf") -> "DSF"
            ext == "DFF" || mime.contains("dff") -> "DFF"
            ext == "DSD" || mime.contains("dsd") -> "DSD"
            ext == "WV" || mime.contains("wavpack") -> "WV"
            ext == "APE" || mime.contains("x-ape") || mime.contains("monkeys-audio") -> "APE"
            ext == "TTA" || mime.contains("x-tta") -> "TTA"
            ext == "TAK" || mime.contains("x-tak") -> "TAK"
            ext == "AIFF" || ext == "AIF" || ext == "AIFC" || mime.contains("aiff") -> "AIFF"
            ext == "WAV" || ext == "WAVE" || mime.contains("wav") -> "WAV"
            ext == "PCM" || ext == "LPCM" || mime.contains("audio/raw") || mime.contains("lpcm") -> "PCM"
            ext == "CAF" || mime.contains("x-caf") -> "CAF"
            // Lossy / streaming / surround
            ext == "OGG" || ext == "OGA" || mime == "audio/ogg" || mime == "application/ogg" -> "OGG"
            ext == "WEBM" || mime.contains("webm") -> "OPUS"
            ext == "MKA" || mime.contains("matroska") -> "MKA"
            ext == "AAC" || ext == "ADTS" || mime.contains("mp4a") || mime.contains("aac") -> "AAC"
            ext == "M4A" || ext == "M4B" || ext == "M4P" || ext == "MP4" || mime == "audio/mp4" -> "AAC"
            ext == "MP3" || ext == "MPGA" || mime.contains("audio/mpeg") -> "MP3"
            ext == "MP2" || mime.contains("mpeg-l2") -> "MP2"
            ext == "WMA" || mime.contains("x-ms-wma") || mime.contains("wma") -> "WMA"
            ext == "MPC" || mime.contains("musepack") -> "MPC"
            ext == "AWB" || mime.contains("amr-wb") -> "AMR-WB"
            ext == "AMR" || mime.contains("amr") -> "AMR"
            ext == "SPX" || mime.contains("speex") -> "SPEEX"
            ext == "GSM" || mime.contains("gsm") -> "GSM"
            ext == "3GP" || ext == "3GA" || mime.contains("3gpp") -> "AAC"
            ext.isNotBlank() -> ext
            else -> "AUDIO"
        }
    }

    fun codecFromMime(sampleMimeType: String?, codecs: String? = null): String {
        val mime = sampleMimeType?.lowercase(Locale.US).orEmpty()
        val c = codecs?.lowercase(Locale.US).orEmpty()
        return when {
            mime == MimeTypes.AUDIO_OPUS || c.contains("opus") -> "OPUS"
            mime == MimeTypes.AUDIO_FLAC || c.contains("flac") -> "FLAC"
            mime == MimeTypes.AUDIO_ALAC || c.contains("alac") -> "ALAC"
            mime == MimeTypes.AUDIO_E_AC3_JOC -> "EAC3 JOC"
            mime == MimeTypes.AUDIO_E_AC3 -> "EAC3"
            mime == MimeTypes.AUDIO_AC3 -> "AC3"
            mime == MimeTypes.AUDIO_DTS || mime == MimeTypes.AUDIO_DTS_HD || mime == MimeTypes.AUDIO_DTS_EXPRESS -> "DTS"
            mime == MimeTypes.AUDIO_VORBIS -> "OGG"
            mime == MimeTypes.AUDIO_AAC -> when {
                c.contains("40.29") -> "HE-AACv2"
                c.contains("40.5") -> "HE-AAC"
                else -> "AAC"
            }
            mime == MimeTypes.AUDIO_MPEG -> "MP3"
            mime == MimeTypes.AUDIO_MPEG_L2 -> "MP2"
            mime == MimeTypes.AUDIO_MPEG_L1 -> "MP1"
            mime == MimeTypes.AUDIO_RAW || mime == MimeTypes.AUDIO_WAV -> "PCM"
            mime == MimeTypes.AUDIO_AMR_WB -> "AMR-WB"
            mime == MimeTypes.AUDIO_AMR_NB -> "AMR"
            mime == MimeTypes.AUDIO_ALAW || mime == MimeTypes.AUDIO_MLAW -> "PCM"
            else -> resolveCodec("", mime, c)
        }
    }

    @OptIn(UnstableApi::class)
    fun bitDepthFromPcmEncoding(pcmEncoding: Int): Int = when (pcmEncoding) {
        C.ENCODING_PCM_8BIT -> 8
        C.ENCODING_PCM_16BIT, C.ENCODING_PCM_16BIT_BIG_ENDIAN -> 16
        C.ENCODING_PCM_24BIT, C.ENCODING_PCM_24BIT_BIG_ENDIAN -> 24
        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT -> 32
        else -> 0
    }

    fun qualityTier(
        codecRaw: String,
        sampleRateHz: Int,
        bitDepth: Int,
        bitrateKbps: Int
    ): AudioQualityTier {
        val codec = codecRaw.trim().uppercase(Locale.US)
        if (codec in DSD_CODECS) {
            return AudioQualityTier.HI_RES_LOSSLESS
        }
        if (codec in LOSSLESS_CODECS) {
            return if (bitDepth >= 24 || sampleRateHz > 48_000) {
                AudioQualityTier.HI_RES_LOSSLESS
            } else {
                AudioQualityTier.LOSSLESS
            }
        }
        if (codec in SURROUND_HIGH_CODECS) {
            return AudioQualityTier.HIGH
        }
        if (codec == "AC3") {
            return if (bitrateKbps >= 320 || bitrateKbps == 0) AudioQualityTier.HIGH else AudioQualityTier.STANDARD
        }
        if (codec in COMPACT_VOICE_CODECS) {
            return AudioQualityTier.COMPACT
        }
        if (codec == "OPUS") {
            return when {
                bitrateKbps <= 0 -> AudioQualityTier.HIGH // Opus defaults transparent if unknown
                bitrateKbps >= 128 -> AudioQualityTier.HIGH
                bitrateKbps >= 64 -> AudioQualityTier.STANDARD
                else -> AudioQualityTier.COMPACT
            }
        }
        if (codec in HE_AAC_CODECS) {
            return when {
                bitrateKbps >= 96 -> AudioQualityTier.HIGH
                bitrateKbps >= 48 -> AudioQualityTier.STANDARD
                else -> AudioQualityTier.COMPACT
            }
        }
        if (codec in MID_LOSSY_CODECS) {
            return when {
                bitrateKbps <= 0 -> AudioQualityTier.STANDARD
                bitrateKbps >= 192 -> AudioQualityTier.HIGH
                bitrateKbps >= 96 -> AudioQualityTier.STANDARD
                else -> AudioQualityTier.COMPACT
            }
        }
        // MP3, MP2, WMA, MKA fallback
        return when {
            bitrateKbps <= 0 -> AudioQualityTier.STANDARD
            bitrateKbps >= 256 -> AudioQualityTier.HIGH
            bitrateKbps >= 128 -> AudioQualityTier.STANDARD
            else -> AudioQualityTier.COMPACT
        }
    }

    fun formatSampleRateKhz(sampleRateHz: Int): String {
        if (sampleRateHz <= 0) return ""
        return if (sampleRateHz % 1000 == 0) {
            "${sampleRateHz / 1000} kHz"
        } else {
            String.format(Locale.US, "%.1f kHz", sampleRateHz / 1000.0)
        }
    }

    fun compactBadgeLabel(
        codecRaw: String,
        sampleRateHz: Int,
        bitDepth: Int,
        bitrateKbps: Int
    ): String {
        val codec = codecRaw.trim().uppercase(Locale.US).ifBlank { "AUDIO" }
        return when {
            isLosslessCodec(codec) && bitDepth > 0 && sampleRateHz > 0 -> {
                val khzShort = if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000}" else String.format(Locale.US, "%.1f", sampleRateHz / 1000.0)
                "$codec $bitDepth/$khzShort"
            }
            isLosslessCodec(codec) && sampleRateHz > 0 -> {
                val khzShort = if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000}k" else String.format(Locale.US, "%.1fk", sampleRateHz / 1000.0)
                "$codec $khzShort"
            }
            bitrateKbps > 0 -> "$codec ${bitrateKbps}k"
            else -> codec
        }
    }

    fun formatTechnicalSummary(
        codecRaw: String,
        sampleRateHz: Int,
        bitDepth: Int,
        bitrateKbps: Int
    ): String {
        val codec = codecRaw.trim().uppercase(Locale.US).ifBlank { "AUDIO" }
        val tier = qualityTier(codec, sampleRateHz, bitDepth, bitrateKbps)
        val khz = formatSampleRateKhz(sampleRateHz)
        return listOfNotNull(
            codec,
            if (bitDepth > 0) "${bitDepth}-bit" else null,
            khz.takeIf { it.isNotEmpty() },
            when {
                isLosslessCodec(codec) && tier == AudioQualityTier.HI_RES_LOSSLESS -> "Hi-Res"
                isLosslessCodec(codec) -> "Lossless"
                bitrateKbps > 0 -> "${bitrateKbps} kbps"
                else -> tier.shortLabel
            }
        ).joinToString(" • ")
    }

    fun channelLabel(channelCount: Int): String = when (channelCount) {
        1 -> "Mono (1.0)"
        2 -> "Stereo (2.0)"
        6 -> "Surround (5.1)"
        8 -> "Surround (7.1)"
        in 3..16 -> "Multi-ch (${channelCount}ch)"
        else -> "Stereo"
    }

    /**
     * Queries the Android device's real MediaCodecList once and caches the result.
     * Zero network calls, zero steady-state allocations.
     */
    fun probeDeviceCodecSupport(): List<CodecCapabilityInfo> {
        cachedCapabilities?.let { return it }
        val targets = listOf(
            Triple("FLAC", "FLAC", MimeTypes.AUDIO_FLAC to "Lossless / Hi-Res"),
            Triple("ALAC", "ALAC", MimeTypes.AUDIO_ALAC to "Lossless / Hi-Res"),
            Triple("WAV / PCM", "PCM", MimeTypes.AUDIO_RAW to "Lossless / Hi-Res"),
            Triple("Opus", "OPUS", MimeTypes.AUDIO_OPUS to "Compact → High"),
            Triple("Vorbis (OGG)", "OGG", MimeTypes.AUDIO_VORBIS to "Standard → High"),
            Triple("AAC / HE-AAC", "AAC", MimeTypes.AUDIO_AAC to "Compact → High"),
            Triple("MP3", "MP3", MimeTypes.AUDIO_MPEG to "Compact → High"),
            Triple("Dolby AC-3", "AC3", MimeTypes.AUDIO_AC3 to "High / Surround"),
            Triple("Dolby E-AC-3", "EAC3", MimeTypes.AUDIO_E_AC3 to "High / Surround"),
            Triple("DTS", "DTS", MimeTypes.AUDIO_DTS to "High / Surround"),
            Triple("AMR-WB", "AMR-WB", MimeTypes.AUDIO_AMR_WB to "Compact / Voice"),
            Triple("AMR-NB", "AMR", MimeTypes.AUDIO_AMR_NB to "Compact / Voice")
        )
        val decoders = runCatching {
            MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filter { !it.isEncoder }
        }.getOrDefault(emptyList())

        val results = targets.map { (name, key, mimeAndRange) ->
            val (mime, tierRange) = mimeAndRange
            val matching = decoders.filter { info ->
                runCatching {
                    info.supportedTypes.any { it.equals(mime, ignoreCase = true) }
                }.getOrDefault(false)
            }
            val isHw = matching.any { info ->
                runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                        info.isHardwareAccelerated
                    } else {
                        !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                            !info.name.startsWith("c2.android.", ignoreCase = true)
                    }
                }.getOrDefault(false)
            }
            val supported = matching.isNotEmpty() || mime == MimeTypes.AUDIO_RAW
            CodecCapabilityInfo(
                displayName = name,
                codecKey = key,
                mimeType = mime,
                tierRange = tierRange,
                supported = supported,
                hardwareAccelerated = isHw
            )
        }
        cachedCapabilities = results
        return results
    }

    fun friendlyPlaybackError(trackTitle: String, codec: String, errorCodeName: String): String {
        val cleanCodec = codec.uppercase(Locale.US).ifBlank { "this format" }
        return when {
            errorCodeName.contains("DECODING_FORMAT_UNSUPPORTED", ignoreCase = true) ||
                errorCodeName.contains("DECODER_INIT_FAILED", ignoreCase = true) ||
                errorCodeName.contains("PARSING_CONTAINER_UNSUPPORTED", ignoreCase = true) ->
                "This device doesn't have a built-in decoder for $cleanCodec (\"$trackTitle\")."
            errorCodeName.contains("IO_FILE_NOT_FOUND", ignoreCase = true) ->
                "\"$trackTitle\" was moved or removed from storage."
            errorCodeName.contains("IO_NO_PERMISSION", ignoreCase = true) ->
                "Permission needed to read \"$trackTitle\". Re-select its folder or file."
            else -> "Could not play \"$trackTitle\" ($cleanCodec): $errorCodeName"
        }
    }

    /** Utility kept for unit test / debug cache reset if needed */
    internal fun clearCachedCapabilities() {
        cachedCapabilities = null
    }
}
