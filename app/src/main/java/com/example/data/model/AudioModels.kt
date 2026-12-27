package com.example.data.model

import androidx.compose.runtime.Immutable
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.TrackEntity
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode(val label: String) {
    DARK("Obsidian Dark"),
    LIGHT("Alabaster Light"),
    SYSTEM("System")
}

enum class RepeatModeState {
    OFF,
    ALL,
    ONE
}

enum class LyricCardStyle(val label: String, val subtitle: String) {
    OBSIDIAN_VINYL("Obsidian Vinyl", "Deep studio sleeve with warm gold badge"),
    ALBUM_AURA("Album Aura", "Radiant gradient sampled from artwork"),
    EDITORIAL_MONO("Editorial Print", "Crisp typography on textured slate")
}

enum class LibraryFilterTab(val label: String) {
    TRACKS("Songs"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
    GENRES("Genres"),
    FOLDERS("Folders")
}

@Serializable
enum class LibrarySortOption(val label: String) {
    ADDED_DESC("Recently Added"),
    TITLE_ASC("Title"),
    ARTIST_ASC("Artist"),
    ALBUM_ASC("Album"),
    YEAR_DESC("Year"),
    DURATION_DESC("Duration"),
    PLAY_COUNT_DESC("Most Played"),
    RATING_DESC("Highest Rated")
}

enum class NowPlayingSubView(val label: String) {
    STAGE("Stage"),
    LYRICS("Lyrics"),
    QUEUE("Up Next")
}

@Immutable
data class AlbumSummary(
    val name: String,
    val artist: String,
    val artworkKey: String,
    val tracks: List<TrackEntity>,
    val highestSampleRateHz: Int,
    val isLossless: Boolean,
    val releaseYear: Int = 0
)

@Immutable
data class ArtistSummary(
    val name: String,
    val albumCount: Int,
    val tracks: List<TrackEntity>,
    val artworkKey: String,
    val isLossless: Boolean
)

@Immutable
data class GenreSummary(
    val name: String,
    val tracks: List<TrackEntity>,
    val artworkKey: String
)

@Immutable
data class FolderSummary(
    val path: String,
    val displayName: String,
    val tracks: List<TrackEntity>
)

@Immutable
data class SmartPlaylistResolved(
    val definition: SmartPlaylistEntity,
    val tracks: List<TrackEntity>
)

@Immutable
data class PlaylistWithItems(
    val playlist: PlaylistEntity,
    val entries: List<PlaylistEntryResolved>
)

@Immutable
data class PlaylistEntryResolved(
    val entry: PlaylistTrackEntity,
    val track: TrackEntity?
)

@Immutable
data class RecommendationMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val moodTag: String,
    val tracks: List<TrackEntity>
)

@Immutable
data class AudioOutputDeviceInfo(
    val id: Int,
    val name: String,
    val typeLabel: String,
    val sampleRatesHz: List<Int>,
    val isWireless: Boolean,
    val isUsbOrWired: Boolean
)

@Immutable
data class LibraryStatsSummary(
    val totalTracks: Int = 0,
    val totalAlbums: Int = 0,
    val totalArtists: Int = 0,
    val totalGenres: Int = 0,
    val totalDurationMs: Long = 0L,
    val totalSizeBytes: Long = 0L,
    val losslessCount: Int = 0,
    val totalPlays: Int = 0,
    val totalListeningMs: Long = 0L,
    val neverPlayedCount: Int = 0,
    val topTracks: List<TrackEntity> = emptyList(),
    val topArtists: List<Pair<String, Int>> = emptyList(),
    val topGenres: List<Pair<String, Int>> = emptyList(),
    val forgottenTracks: List<TrackEntity> = emptyList(),
    val duplicateGroups: List<List<TrackEntity>> = emptyList(),
    val missingArtworkCount: Int = 0
)

@Immutable
data class SignalPathInfo(
    val sourceLabel: String,
    val codec: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val bitrateKbps: Int,
    val isLossless: Boolean,
    val dspActive: Boolean,
    val offloadActive: Boolean,
    val audioSessionId: Int,
    val outputDeviceLabel: String = "Device Speaker",
    val channelCount: Int = 2,
    val fileSizeBytes: Long = 0L,
    val replayGainStatusLabel: String = "0.0 dB (Untagged)",
    val replayGainAppliedDb: Float = 0f,
    val deviceProfileLabel: String = "",
    val decoderMimeType: String = "",
    val isLiveFormatDetected: Boolean = false
) {
    val qualityTier: com.example.domain.AudioQualityTier
        get() = com.example.domain.AudioCodecCatalog.qualityTier(codec, sampleRateHz, bitDepth, bitrateKbps)

    val channelLabel: String
        get() = com.example.domain.AudioCodecCatalog.channelLabel(channelCount)

    val badgeText: String
        get() = com.example.domain.AudioCodecCatalog.formatTechnicalSummary(codec, sampleRateHz, bitDepth, bitrateKbps)

    val compactBadgeText: String
        get() = com.example.domain.AudioCodecCatalog.compactBadgeLabel(codec, sampleRateHz, bitDepth, bitrateKbps)
}

@Immutable
data class EqualizerState(
    val enabled: Boolean = true,
    val hardwareAvailable: Boolean = false,
    val bandFrequenciesHz: List<Int> = listOf(60, 230, 910, 3600, 14000),
    val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bassBoostStrength: Int = 200,
    val virtualizerStrength: Int = 140,
    val preampDb: Float = 0f,
    val loudnessGainMb: Int = 0,
    val activePresetId: String = "preset_velvet_warmth",
    val fine10BandMode: Boolean = false,
    val tenBandLevelsMb: List<Int> = List(10) { 0 },
    val parametricQ: Float = 1.0f
)

@Immutable
data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val sleepTimerRemainingMs: Long = 0L,
    val sleepAtEndOfTrack: Boolean = false
)

@Immutable
data class PlayerPlaybackState(
    val currentTrack: TrackEntity? = null,
    val queue: List<TrackEntity> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val audioSessionId: Int = 0,
    val offloadActive: Boolean = false,
    val volume: Float = 1.0f,
    val isMuted: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val skipSilenceEnabled: Boolean = false,
    val abLoopStartMs: Long? = null,
    val abLoopEndMs: Long? = null,
    val sleepTimerRemainingMs: Long = 0L,
    val sleepAtEndOfTrack: Boolean = false,
    val outputDeviceLabel: String = "Speaker",
    val outputDeviceKey: String = "SPEAKER",
    val outputRouteKey: String = "SPEAKER",
    val replayGainMode: com.example.settings.ReplayGainMode = com.example.settings.ReplayGainMode.TRACK,
    val replayGainAppliedDb: Float = 0f,
    val replayGainActive: Boolean = false
)
