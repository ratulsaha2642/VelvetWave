package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["addedAt"]),
        Index(value = ["lastPlayedAt"]),
        Index(value = ["isFavorite"]),
        Index(value = ["artist"]),
        Index(value = ["album"]),
        Index(value = ["genre"]),
        Index(value = ["folderPath"])
    ]
)
data class TrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val audioUri: String,
    val artworkKey: String,
    val codec: String,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val bitrateKbps: Int,
    val genre: String,
    val mood: String,
    val bpm: Int,
    val offlineReady: Boolean = true,
    val isBundled: Boolean = false,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val isFavorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val albumArtist: String = "",
    val composer: String = "",
    val releaseYear: Int = 0,
    val trackNumber: Int = 0,
    val discNumber: Int = 1,
    val rating: Int = 0,
    val comment: String = "",
    val folderPath: String = "",
    val fileSizeBytes: Long = 0L,
    val channelCount: Int = 2,
    val firstPlayedAt: Long = 0L,
    val replayGainTrackDb: Float? = null,
    val replayGainAlbumDb: Float? = null,
    val replayGainPeak: Float? = null
) {
    val isLossless: Boolean
        get() = com.example.domain.AudioCodecCatalog.isLosslessCodec(codec)

    val qualityTier: com.example.domain.AudioQualityTier
        get() = com.example.domain.AudioCodecCatalog.qualityTier(codec, sampleRateHz, bitDepth, bitrateKbps)

    val isHiRes: Boolean
        get() = qualityTier == com.example.domain.AudioQualityTier.HI_RES_LOSSLESS

    val compactFormatLabel: String
        get() = com.example.domain.AudioCodecCatalog.compactBadgeLabel(codec, sampleRateHz, bitDepth, bitrateKbps)

    val effectiveAlbumArtist: String
        get() = albumArtist.ifBlank { artist }

    val formatSummary: String
        get() = com.example.domain.AudioCodecCatalog.formatTechnicalSummary(codec, sampleRateHz, bitDepth, bitrateKbps)
}

@Serializable
@Entity(
    tableName = "lyric_lines",
    indices = [
        Index(value = ["trackId"]),
        Index(value = ["trackId", "timestampMs"])
    ]
)
data class LyricLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val timestampMs: Long,
    val text: String,
    val sectionTag: String = ""
)

@Serializable
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val sourcePlatform: String,
    val accentHex: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "playlist_tracks",
    indices = [
        Index(value = ["playlistId"]),
        Index(value = ["trackId"]),
        Index(value = ["playlistId", "positionIndex"])
    ]
)
data class PlaylistTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: String,
    val trackId: String?,
    val externalTitle: String,
    val externalArtist: String,
    val positionIndex: Int
)

@Serializable
@Entity(tableName = "smart_playlists")
data class SmartPlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val ruleType: String,
    val ruleValue: String = "",
    val minRating: Int = 0,
    val losslessOnly: Boolean = false,
    val limitCount: Int = 50,
    val isBuiltIn: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "eq_presets")
data class EqPresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val bandLevelsMbCsv: String,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int,
    val preampDb: Float,
    val isBuiltIn: Boolean = false
) {
    fun parsedBandLevels(): List<Int> =
        bandLevelsMbCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
}

@Serializable
@Entity(
    tableName = "listening_events",
    indices = [
        Index(value = ["trackId"]),
        Index(value = ["timestamp"])
    ]
)
data class ListeningEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val eventType: String,
    val timestamp: Long = System.currentTimeMillis(),
    val hourOfDay: Int = 20,
    val durationListenedMs: Long = 0L
)

@Serializable
@Entity(
    tableName = "track_bookmarks",
    indices = [
        Index(value = ["trackId"]),
        Index(value = ["trackId", "positionMs"])
    ]
)
data class TrackBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val positionMs: Long,
    val label: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

