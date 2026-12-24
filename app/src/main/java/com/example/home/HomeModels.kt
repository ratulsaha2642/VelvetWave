package com.example.home

import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.GenreSummary
import com.example.data.model.PlaylistWithItems
import com.example.data.model.RecommendationMix
import com.example.data.model.SmartPlaylistResolved
import kotlinx.serialization.Serializable

@Serializable
enum class HomeSectionId(
    val title: String,
    val description: String,
    val defaultVisible: Boolean = true
) {
    CONTINUE_LISTENING("Continue Listening", "Resume your paused song or queue", true),
    QUICK_ACTIONS("Quick Actions", "Shuffle, Quick Mix, Radio, or Queue", true),
    MADE_FOR_YOU("Mixes", "Mixes and rediscoveries from your library", true),
    RECENTLY_PLAYED("Recently Played", "Songs you played recently", true),
    RECENTLY_ADDED("Recently Added", "New songs added to your library", false),
    YOUR_COLLECTIONS("Collections", "Favorites and playlists", false),
    ALBUM_JOURNEY("Albums in Progress", "Continue albums you started", false),
    TIME_CAPSULE("On This Day", "Songs played around this date", false),
    LISTENING_INSIGHTS("Listening Stats", "Weekly play time and top artists", false),
    LIBRARY_HEALTH("Library Check", "Missing art, duplicates, and broken files", false);

    companion object {
        fun defaultHiddenSections(): List<HomeSectionId> = entries.filterNot { it.defaultVisible }
    }
}

@Serializable
enum class HomeQuickActionId(val title: String, val subtitle: String) {
    SHUFFLE_ALL("Shuffle All", "Play your songs shuffled"),
    QUICK_MIX("Quick Mix", "Instant mix from your library"),
    LOCAL_RADIO("Radio", "Mix based on a song or artist"),
    OPEN_QUEUE("Queue", "View and reorder Up Next")
}

enum class HomeWidthBand {
    COMPACT,      // < 600dp
    MEDIUM,       // 600 - 839dp
    EXPANDED,     // 840 - 1199dp
    LARGE,        // 1200 - 1599dp
    EXTRA_LARGE;  // >= 1600dp

    companion object {
        fun fromWidthDp(widthDp: Int): HomeWidthBand = when {
            widthDp < 600 -> COMPACT
            widthDp < 840 -> MEDIUM
            widthDp < 1200 -> EXPANDED
            widthDp < 1600 -> LARGE
            else -> EXTRA_LARGE
        }
    }
}

enum class PersonalizationStage(val label: String, val guidance: String) {
    STAGE_A_EMPTY(
        "No music yet",
        "Scan this device or pick a music folder."
    ),
    STAGE_B_IMPORTED_NO_HISTORY(
        "Ready to listen",
        "Home sections fill in as you play music."
    ),
    STAGE_C_SOME_HISTORY(
        "Getting started",
        "Continue Listening and mixes update as you play."
    ),
    STAGE_D_MATURE_HISTORY(
        "Library active",
        "Mixes, radio, and listening stats are ready."
    )
}

enum class ContinueListeningKind {
    PAUSED_TRACK,
    ACTIVE_QUEUE,
    UNFINISHED_ALBUM,
    RECENT_TRACK
}

data class ContinueListeningCandidate(
    val kind: ContinueListeningKind,
    val track: TrackEntity,
    val contextLabel: String,
    val progressFraction: Float,
    val savedPositionMs: Long,
    val isFileAvailable: Boolean,
    val queueCount: Int = 1,
    val queueTracks: List<TrackEntity> = listOf(track)
)

enum class DiscoveryExperienceKind(val typeKey: String, val badge: String) {
    FORGOTTEN_GEMS("forgotten_gems", "Rediscover"),
    LOCAL_RADIO("local_radio", "Radio"),
    QUICK_MIX("quick_mix", "Quick Mix"),
    SESSION_BUILDER("session_builder", "Session"),
    TIME_CAPSULE("time_capsule", "On This Day"),
    SIMILAR_TRACKS("similar_tracks", "Similar")
}

data class HomeDiscoveryCard(
    val id: String,
    val kind: DiscoveryExperienceKind,
    val title: String,
    val subtitle: String,
    val explanation: String,
    val tracks: List<TrackEntity>,
    val totalDurationMs: Long,
    val artworkKeys: List<String>,
    val isActionableOnly: Boolean = false
)

enum class ForgottenGemsSubgroup(val title: String, val description: String) {
    NOT_HEARD_30_DAYS("30+ days ago", "Not played in the last month"),
    NOT_HEARD_6_MONTHS("6+ months ago", "Not played in over half a year"),
    OLD_FAVORITES("Older favorites", "Liked or 4–5★, unplayed for 30+ days"),
    UNFINISHED_ALBUMS("Unfinished albums", "Albums you started and left partway"),
    NEVER_PLAYED("Never played", "Tracks you haven't played yet")
}

data class ForgottenGemsResult(
    val subgroups: Map<ForgottenGemsSubgroup, List<TrackEntity>> = emptyMap(),
    val primaryTracks: List<TrackEntity> = emptyList(),
    val explanation: String = ""
) {
    val isEmpty: Boolean get() = subgroups.values.all { it.isEmpty() }
}

enum class LocalRadioSeedType(val label: String) {
    TRACK("Song"),
    ARTIST("Artist"),
    ALBUM("Album"),
    GENRE("Genre"),
    PLAYLIST("Playlist")
}

data class LocalRadioConfig(
    val seedType: LocalRadioSeedType = LocalRadioSeedType.TRACK,
    val seedValue: String = "",
    val seedLabel: String = "",
    val variety: Float = 0.5f,
    val discoveryBalance: Float = 0.4f,
    val maxTracks: Int = 25
)

data class LocalRadioResult(
    val config: LocalRadioConfig,
    val tracks: List<TrackEntity>,
    val totalDurationMs: Long,
    val reasonsByTrackId: Map<String, String>,
    val summaryExplanation: String
)

enum class QuickMixStrategy(val label: String, val description: String) {
    VARIED_DISCOVERY("Varied", "Balanced mix of artists and genres"),
    FAVORITES_BLEND("Favorites", "Liked and top-rated tracks"),
    RECENTLY_ADDED("Recently Added", "Newest tracks in your library"),
    RARELY_PLAYED("Rarely Played", "Low-play tracks to revisit"),
    ARTIST_ALBUM_FOCUS("Artist or Album", "Focused on one artist or album")
}

data class QuickMixConfig(
    val strategy: QuickMixStrategy = QuickMixStrategy.VARIED_DISCOVERY,
    val targetMinutes: Int = 30,
    val trackCountLimit: Int = 15,
    val avoidRecentlyPlayed: Boolean = true,
    val seedText: String = ""
)

enum class SessionSource(val label: String) {
    WHOLE_LIBRARY("Whole Library"),
    FAVORITES("Favorites"),
    PLAYLIST("Playlist"),
    ARTIST("Artist"),
    ALBUM("Album"),
    GENRE("Genre")
}

enum class SessionFamiliarity(val label: String) {
    FAMILIAR("Familiar"),
    BALANCED("Balanced"),
    DISCOVERY("Discovery")
}

data class SessionBuilderConfig(
    val targetMinutes: Int = 30,
    val source: SessionSource = SessionSource.WHOLE_LIBRARY,
    val sourceFilterValue: String = "",
    val familiarity: SessionFamiliarity = SessionFamiliarity.BALANCED,
    val variety: Float = 0.6f,
    val avoidRecentlyPlayed: Boolean = true,
    val preferFullAlbums: Boolean = false
)

data class SessionBuilderResult(
    val config: SessionBuilderConfig,
    val tracks: List<TrackEntity>,
    val actualDurationMs: Long,
    val explanation: String
)

data class AlbumJourneyItem(
    val album: AlbumSummary,
    val playedTrackCount: Int,
    val totalTrackCount: Int,
    val progressFraction: Float,
    val lastPlayedTrack: TrackEntity?,
    val resumeTrack: TrackEntity,
    val isMarkedComplete: Boolean
)

data class TimeCapsuleResult(
    val periodLabel: String,
    val historicalDateLabel: String,
    val tracks: List<TrackEntity>,
    val playEventCount: Int
)

data class MusicDnaSnapshot(
    val reportingPeriodLabel: String,
    val calculationBasis: String,
    val listeningMsThisWeek: Long,
    val tracksPlayedTotal: Int,
    val distinctTracksPlayed: Int,
    val topArtistThisMonth: Pair<String, Int>?,
    val topAlbum: Pair<String, Int>?,
    val topGenres: List<Pair<String, Int>>,
    val topTracks: List<TrackEntity>,
    val weekdayMinutes: List<Pair<String, Int>>,
    val timeOfDayCounts: List<Pair<String, Int>>,
    val familiarPercentage: Int?
)

data class LibraryHealthSummary(
    val missingArtworkCount: Int = 0,
    val duplicateGroupCount: Int = 0,
    val inconsistentTagCount: Int = 0,
    val unavailableFileCount: Int = 0
) {
    val hasIssues: Boolean
        get() = missingArtworkCount > 0 || duplicateGroupCount > 0 || inconsistentTagCount > 0 || unavailableFileCount > 0

    val summaryLines: List<String>
        get() = buildList {
            if (unavailableFileCount > 0) add(if (unavailableFileCount == 1) "1 missing file" else "$unavailableFileCount missing files")
            if (duplicateGroupCount > 0) add(if (duplicateGroupCount == 1) "1 duplicate group" else "$duplicateGroupCount duplicate groups")
            if (missingArtworkCount > 0) add(if (missingArtworkCount == 1) "1 song without cover art" else "$missingArtworkCount songs without cover art")
            if (inconsistentTagCount > 0) add(if (inconsistentTagCount == 1) "1 song missing artist or album" else "$inconsistentTagCount songs missing artist or album")
        }
}

data class HomeCollectionPreviewItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkKey: String,
    val tracks: List<TrackEntity>,
    val isFavorites: Boolean = false
)

data class LocalSearchResults(
    val query: String = "",
    val tracks: List<TrackEntity> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    val genres: List<GenreSummary> = emptyList(),
    val playlists: List<PlaylistWithItems> = emptyList(),
    val smartPlaylists: List<SmartPlaylistResolved> = emptyList()
) {
    val isEmpty: Boolean
        get() = tracks.isEmpty() && albums.isEmpty() && artists.isEmpty() &&
            genres.isEmpty() && playlists.isEmpty() && smartPlaylists.isEmpty()
}

data class PendingQueueConfirmation(
    val title: String,
    val subtitle: String,
    val tracks: List<TrackEntity>,
    val startIndex: Int = 0,
    val sourceLabel: String = ""
)

data class HomeDashboardState(
    val stage: PersonalizationStage = PersonalizationStage.STAGE_A_EMPTY,
    val totalTrackCount: Int = 0,
    val playableTrackCount: Int = 0,
    val losslessCount: Int = 0,
    val unavailableTrackIds: Set<String> = emptySet(),
    val visibleSectionsInOrder: List<HomeSectionId> = HomeSectionId.entries,
    val continueListening: ContinueListeningCandidate? = null,
    val enabledQuickActions: List<HomeQuickActionId> = HomeQuickActionId.entries,
    val discoveryCards: List<HomeDiscoveryCard> = emptyList(),
    val legacyMixes: List<RecommendationMix> = emptyList(),
    val forgottenGems: ForgottenGemsResult = ForgottenGemsResult(),
    val recentlyPlayed: List<TrackEntity> = emptyList(),
    val recentlyAdded: List<TrackEntity> = emptyList(),
    val collectionsPreview: List<HomeCollectionPreviewItem> = emptyList(),
    val albumJourneys: List<AlbumJourneyItem> = emptyList(),
    val randomAlbum: AlbumSummary? = null,
    val timeCapsule: TimeCapsuleResult? = null,
    val musicDna: MusicDnaSnapshot? = null,
    val libraryHealth: LibraryHealthSummary? = null,
    val statsTrackingEnabled: Boolean = true
)
