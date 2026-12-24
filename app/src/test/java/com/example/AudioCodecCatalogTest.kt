package com.example

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import com.example.data.local.TrackEntity
import com.example.domain.AudioCodecCatalog
import com.example.domain.AudioQualityTier
import com.example.library.LibraryGroupingEngine
import com.example.library.SongFilterState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioCodecCatalogTest {

    @Test
    fun resolveCodec_coversLowToHighestFormats() {
        assertEquals("OPUS", AudioCodecCatalog.resolveCodec("opus", "audio/ogg"))
        assertEquals("OPUS", AudioCodecCatalog.resolveCodec("ogg", "audio/ogg", "opus"))
        assertEquals("OPUS", AudioCodecCatalog.resolveCodec("webm", "audio/webm"))
        assertEquals("OPUS", AudioCodecCatalog.resolveCodec("mka", "audio/x-matroska", "A_OPUS"))
        assertEquals("FLAC", AudioCodecCatalog.resolveCodec("flac", "audio/flac"))
        assertEquals("FLAC", AudioCodecCatalog.resolveCodec("mka", "audio/x-matroska", "flac"))
        assertEquals("ALAC", AudioCodecCatalog.resolveCodec("m4a", "audio/mp4", "alac"))
        assertEquals("WAV", AudioCodecCatalog.resolveCodec("wav", "audio/wav"))
        assertEquals("AIFF", AudioCodecCatalog.resolveCodec("aiff", "audio/aiff"))
        assertEquals("WV", AudioCodecCatalog.resolveCodec("wv", "audio/x-wavpack"))
        assertEquals("APE", AudioCodecCatalog.resolveCodec("ape", "audio/x-ape"))
        assertEquals("TTA", AudioCodecCatalog.resolveCodec("tta", "audio/x-tta"))
        assertEquals("TAK", AudioCodecCatalog.resolveCodec("tak", "audio/x-tak"))
        assertEquals("DSF", AudioCodecCatalog.resolveCodec("dsf", "application/octet-stream"))
        assertEquals("DFF", AudioCodecCatalog.resolveCodec("dff", "application/octet-stream"))
        assertEquals("OGG", AudioCodecCatalog.resolveCodec("ogg", "audio/ogg", "vorbis"))
        assertEquals("HE-AAC", AudioCodecCatalog.resolveCodec("m4a", "audio/mp4", "mp4a.40.5"))
        assertEquals("HE-AACv2", AudioCodecCatalog.resolveCodec("m4a", "audio/mp4", "mp4a.40.29"))
        assertEquals("AAC", AudioCodecCatalog.resolveCodec("m4a", "audio/mp4"))
        assertEquals("MP3", AudioCodecCatalog.resolveCodec("mp3", "audio/mpeg"))
        assertEquals("AC3", AudioCodecCatalog.resolveCodec("ac3", "audio/ac3"))
        assertEquals("EAC3", AudioCodecCatalog.resolveCodec("ec3", "audio/eac3"))
        assertEquals("DTS", AudioCodecCatalog.resolveCodec("dts", "audio/vnd.dts"))
        assertEquals("WMA", AudioCodecCatalog.resolveCodec("wma", "audio/x-ms-wma"))
        assertEquals("AMR-WB", AudioCodecCatalog.resolveCodec("awb", "audio/amr-wb"))
        assertEquals("AMR", AudioCodecCatalog.resolveCodec("amr", "audio/3gpp"))
    }

    @Test
    fun codecFromMime_mapsMedia3MimeTypes() {
        assertEquals("OPUS", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_OPUS))
        assertEquals("FLAC", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_FLAC))
        assertEquals("ALAC", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_ALAC))
        assertEquals("EAC3 JOC", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_E_AC3_JOC))
        assertEquals("EAC3", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_E_AC3))
        assertEquals("AC3", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_AC3))
        assertEquals("DTS", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_DTS_HD))
        assertEquals("OGG", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_VORBIS))
        assertEquals("HE-AAC", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_AAC, "mp4a.40.5"))
        assertEquals("HE-AACv2", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_AAC, "mp4a.40.29"))
        assertEquals("MP3", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_MPEG))
        assertEquals("AMR-WB", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_AMR_WB))
        assertEquals("AMR", AudioCodecCatalog.codecFromMime(MimeTypes.AUDIO_AMR_NB))
    }

    @Test
    fun qualityTier_ordersCompactToHiResCorrectly() {
        assertEquals(AudioQualityTier.COMPACT, AudioCodecCatalog.qualityTier("OPUS", 48_000, 0, 32))
        assertEquals(AudioQualityTier.COMPACT, AudioCodecCatalog.qualityTier("AMR", 8_000, 0, 12))
        assertEquals(AudioQualityTier.COMPACT, AudioCodecCatalog.qualityTier("MP3", 44_100, 0, 96))

        assertEquals(AudioQualityTier.STANDARD, AudioCodecCatalog.qualityTier("OPUS", 48_000, 0, 96))
        assertEquals(AudioQualityTier.STANDARD, AudioCodecCatalog.qualityTier("MP3", 44_100, 0, 192))
        assertEquals(AudioQualityTier.STANDARD, AudioCodecCatalog.qualityTier("AAC", 44_100, 0, 128))

        assertEquals(AudioQualityTier.HIGH, AudioCodecCatalog.qualityTier("OPUS", 48_000, 0, 160))
        assertEquals(AudioQualityTier.HIGH, AudioCodecCatalog.qualityTier("MP3", 44_100, 0, 320))
        assertEquals(AudioQualityTier.HIGH, AudioCodecCatalog.qualityTier("EAC3", 48_000, 0, 640))

        assertEquals(AudioQualityTier.LOSSLESS, AudioCodecCatalog.qualityTier("FLAC", 44_100, 16, 850))
        assertEquals(AudioQualityTier.LOSSLESS, AudioCodecCatalog.qualityTier("ALAC", 48_000, 16, 1100))

        assertEquals(AudioQualityTier.HI_RES_LOSSLESS, AudioCodecCatalog.qualityTier("FLAC", 96_000, 24, 2800))
        assertEquals(AudioQualityTier.HI_RES_LOSSLESS, AudioCodecCatalog.qualityTier("WAV", 192_000, 24, 9216))
        assertEquals(AudioQualityTier.HI_RES_LOSSLESS, AudioCodecCatalog.qualityTier("DSF", 2_822_400, 1, 5644))
    }

    @Test
    fun formatLabelsAndHelpers_areCleanAndAccurate() {
        assertEquals("FLAC 24/96", AudioCodecCatalog.compactBadgeLabel("FLAC", 96_000, 24, 2780))
        assertEquals("WAV 16/44.1", AudioCodecCatalog.compactBadgeLabel("WAV", 44_100, 16, 1411))
        assertEquals("OPUS 160k", AudioCodecCatalog.compactBadgeLabel("OPUS", 48_000, 0, 160))
        assertEquals("MP3 320k", AudioCodecCatalog.compactBadgeLabel("MP3", 44_100, 0, 320))

        assertEquals(
            "FLAC • 24-bit • 96 kHz • Hi-Res",
            AudioCodecCatalog.formatTechnicalSummary("FLAC", 96_000, 24, 2780)
        )
        assertEquals(
            "OPUS • 48 kHz • 160 kbps",
            AudioCodecCatalog.formatTechnicalSummary("OPUS", 48_000, 0, 160)
        )

        assertTrue(AudioCodecCatalog.isSupportedAudioFile("song.opus", "application/octet-stream"))
        assertTrue(AudioCodecCatalog.isSupportedAudioFile("master.dsf", null))
        assertTrue(AudioCodecCatalog.isSupportedAudioFile("track.wv", null))
        assertTrue(AudioCodecCatalog.isSupportedAudioFile("live.mka", "application/x-matroska"))
        assertFalse(AudioCodecCatalog.isSupportedAudioFile("notes.txt", "text/plain"))

        assertEquals("Surround (5.1)", AudioCodecCatalog.channelLabel(6))
        assertEquals("Stereo (2.0)", AudioCodecCatalog.channelLabel(2))
        assertEquals("Mono (1.0)", AudioCodecCatalog.channelLabel(1))
    }

    @OptIn(UnstableApi::class)
    @Test
    fun bitDepthFromPcmEncoding_andFriendlyError_workCorrectly() {
        assertEquals(16, AudioCodecCatalog.bitDepthFromPcmEncoding(C.ENCODING_PCM_16BIT))
        assertEquals(24, AudioCodecCatalog.bitDepthFromPcmEncoding(C.ENCODING_PCM_24BIT))
        assertEquals(32, AudioCodecCatalog.bitDepthFromPcmEncoding(C.ENCODING_PCM_FLOAT))
        assertEquals(0, AudioCodecCatalog.bitDepthFromPcmEncoding(C.ENCODING_INVALID))

        val unsupportedMsg = AudioCodecCatalog.friendlyPlaybackError(
            "Master",
            "DSF",
            "ERROR_CODE_DECODING_FORMAT_UNSUPPORTED"
        )
        assertTrue(unsupportedMsg.contains("DSF"))
        assertTrue(unsupportedMsg.contains("decoder"))
    }

    @Test
    fun filterAndSearch_supportQualityTierAndCodec() {
        val base = TestFixtures.sampleTracks()
        val opusTrack = TrackEntity(
            id = "opus_160",
            title = "Night Drive",
            artist = "Neon Lab",
            album = "Portable Mix",
            durationMs = 180_000L,
            audioUri = "content://media/external/audio/media/201",
            artworkKey = "",
            codec = "OPUS",
            sampleRateHz = 48_000,
            bitDepth = 0,
            bitrateKbps = 160,
            genre = "Electronic",
            mood = "Chill",
            bpm = 110,
            addedAt = 1_700_000_000_000L
        )
        val amrTrack = TrackEntity(
            id = "amr_12",
            title = "Voice Memo",
            artist = "Field Notes",
            album = "Archive",
            durationMs = 45_000L,
            audioUri = "content://media/external/audio/media/202",
            artworkKey = "",
            codec = "AMR",
            sampleRateHz = 8_000,
            bitDepth = 0,
            bitrateKbps = 12,
            genre = "Voice",
            mood = "Spoken",
            bpm = 0,
            addedAt = 1_700_000_000_000L
        )
        val all = base + opusTrack + amrTrack

        val opusOnly = LibraryGroupingEngine.filterAndSortSongs(
            tracks = all,
            filter = SongFilterState(codecFilter = "OPUS")
        )
        assertEquals(listOf("opus_160"), opusOnly.map { it.id })

        val compactOnly = LibraryGroupingEngine.filterAndSortSongs(
            tracks = all,
            filter = SongFilterState(qualityTierFilter = AudioQualityTier.COMPACT)
        )
        assertEquals(listOf("amr_12"), compactOnly.map { it.id })

        val hiResOnly = LibraryGroupingEngine.filterAndSortSongs(
            tracks = all,
            filter = SongFilterState(qualityTierFilter = AudioQualityTier.HI_RES_LOSSLESS)
        )
        assertEquals(3, hiResOnly.size)

        val opusSearch = LibraryGroupingEngine.searchUnified(
            query = "opus",
            tracks = all,
            albums = emptyList(),
            artists = emptyList(),
            playlists = emptyList(),
            smartPlaylists = emptyList(),
            genres = emptyList()
        )
        assertEquals(listOf("opus_160"), opusSearch.songs.map { it.id })

        val losslessSearch = LibraryGroupingEngine.searchUnified(
            query = "lossless",
            tracks = all,
            albums = emptyList(),
            artists = emptyList(),
            playlists = emptyList(),
            smartPlaylists = emptyList(),
            genres = emptyList()
        )
        assertEquals(4, losslessSearch.songs.size)

        assertEquals(2, SongFilterState(qualityTierFilter = AudioQualityTier.HIGH, codecFilter = "OPUS").activeCount)
    }
}
