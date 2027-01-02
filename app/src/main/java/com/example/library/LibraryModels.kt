package com.example.library

import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.FolderSummary
import com.example.data.model.GenreSummary
import com.example.data.model.LibraryFilterTab
import com.example.data.model.LibrarySortOption
import com.example.data.model.PlaylistWithItems
import com.example.data.model.SmartPlaylistResolved
import com.example.domain.AudioQualityTier
import kotlinx.serialization.Serializable

enum class LibraryWidthBand {
    COMPACT,
    MEDIUM,
    EXPANDED,
    LARGE;

    companion object {
        fun fromWidthDp(widthDp: Int): LibraryWidthBand = when {
            widthDp < 600 -> COMPACT
            widthDp < 840 -> MEDIUM
            widthDp < 1200 -> EXPANDED
            else -> LARGE
        }
    }
}

@Serializable
enum class SongsLayoutMode(val label: String) {
    LIST("Comfortable List"),
    COMPACT_LIST("Compact List")
}

@Serializable
enum class CollectionLayoutMode(val label: String) {
    GRID("Grid"),
    LIST("List")
}

@Serializable
enum class AlbumSortOption(val label: String) {
    TITLE_ASC("Title"),
    ARTIST_ASC("Artist"),
    YEAR_DESC("Release Year"),
    TRACK_COUNT_DESC("Track Count"),
    ADDED_DESC("Recently Added")
}

@Serializable
enum class ArtistSortOption(val label: String) {
    NAME_ASC("Name"),
    TRACK_COUNT_DESC("Track Count"),
    ALBUM_COUNT_DESC("Album Count")
}

@Serializable
enum class PlaylistSortOption(val label: String) {
    CREATED_DESC("Recently Created"),
    NAME_ASC("Name"),
    TRACK_COUNT_DESC("Track Count")
}

@Serializable
enum class GenreSortOption(val label: String) {
    TRACK_COUNT_DESC("Track Count"),
    NAME_ASC("Name")
}

@Serializable
enum class FolderSortOption(val label: String) {
    NAME_ASC("Name"),
    TRACK_COUNT_DESC("Track Count")
}

data class SongFilterState(
    val favoritesOnly: Boolean = false,
    val recentlyAddedOnly: Boolean = false,
    val losslessOnly: Boolean = false,
    val offlineOnly: Boolean = false,
    val topRatedOnly: Boolean = false,
    val qualityTierFilter: AudioQualityTier? = null,
    val codecFilter: String? = null,
    val artistFilter: String? = null,
    val albumFilter: String? = null,
    val genreFilter: String? = null,
    val folderFilter: String? = null
) {
    val activeCount: Int
        get() = listOf(
            favoritesOnly,
            recentlyAddedOnly,
            losslessOnly,
            offlineOnly,
            topRatedOnly,
            qualityTierFilter != null,
            !codecFilter.isNullOrBlank(),
            !artistFilter.isNullOrBlank(),
            !albumFilter.isNullOrBlank(),
            !genreFilter.isNullOrBlank(),
            !folderFilter.isNullOrBlank()
        ).count { it }

    val hasAnyFilter: Boolean
        get() = activeCount > 0
}

data class LibrarySearchResults(
    val query: String = "",
    val songs: List<TrackEntity> = emptyList(),
    val albums: List<AlbumSummary> = emptyList(),
    val artists: List<ArtistSummary> = emptyList(),
    val playlists: List<PlaylistWithItems> = emptyList(),
    val smartPlaylists: List<SmartPlaylistResolved> = emptyList(),
    val genres: List<GenreSummary> = emptyList()
) {
    val totalMatches: Int
        get() = songs.size + albums.size + artists.size + playlists.size + smartPlaylists.size + genres.size
}

sealed interface LibraryDetailTarget {
    data class AlbumDetail(val name: String, val artist: String) : LibraryDetailTarget
    data class ArtistDetail(val name: String) : LibraryDetailTarget
    data class PlaylistDetail(val playlistId: String) : LibraryDetailTarget
    data class SmartPlaylistDetail(val smartPlaylistId: String) : LibraryDetailTarget
    data class GenreDetail(val name: String) : LibraryDetailTarget
    data class FolderDetail(val path: String) : LibraryDetailTarget
}

data class AlbumDiscGroup(
    val discNumber: Int,
    val tracks: List<TrackEntity>
)

data class AlbumPlaybackProgress(
    val playedTracks: Int,
    val totalTracks: Int,
    val fraction: Float
)

object LibraryGroupingEngine {

    private val whitespaceRegex = Regex("\\s+")
    private val genreSplitRegex = Regex("[;,/|]+")

    fun normalizeArtistKey(raw: String): String {
        val clean = raw.trim().replace(whitespaceRegex, " ")
        return if (clean.isBlank()) "unknown artist" else clean.lowercase()
    }

    fun displayArtistName(raw: String): String {
        val clean = raw.trim().replace(whitespaceRegex, " ")
        return clean.ifBlank { "Unknown Artist" }
    }

    fun splitGenres(rawGenre: String): List<String> {
        val parts = rawGenre
            .split(genreSplitRegex)
            .map { it.trim().replace(whitespaceRegex, " ") }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
        return if (parts.isEmpty()) listOf("Uncategorized") else parts
    }

    fun buildAlbums(
        tracks: List<TrackEntity>,
        sortOption: AlbumSortOption = AlbumSortOption.TITLE_ASC,
        ascending: Boolean = true
    ): List<AlbumSummary> {
        if (tracks.isEmpty()) return emptyList()
        val grouped = tracks.groupBy { track ->
            val albumName = track.album.trim().ifBlank { "Unknown Album" }
            val albumArtist = displayArtistName(track.effectiveAlbumArtist)
            albumName.lowercase() to albumArtist.lowercase()
        }.values.map { albumTracks ->
            val ordered = albumTracks.sortedWith(
                compareBy<TrackEntity> { if (it.discNumber > 0) it.discNumber else 1 }
                    .thenBy { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            )
            val displayAlbum = ordered.first().album.trim().ifBlank { "Unknown Album" }
            val displayArtist = displayArtistName(ordered.first().effectiveAlbumArtist)
            AlbumSummary(
                name = displayAlbum,
                artist = displayArtist,
                artworkKey = ordered.firstOrNull { it.artworkKey.isNotBlank() }?.artworkKey.orEmpty(),
                tracks = ordered,
                highestSampleRateHz = ordered.maxOf { it.sampleRateHz },
                isLossless = ordered.any { it.isLossless },
                releaseYear = ordered.maxOfOrNull { it.releaseYear } ?: 0
            )
        }
        val comparator: Comparator<AlbumSummary> = when (sortOption) {
            AlbumSortOption.TITLE_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            AlbumSortOption.ARTIST_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { alb: AlbumSummary -> alb.artist }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            AlbumSortOption.YEAR_DESC -> compareBy<AlbumSummary> { it.releaseYear }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            AlbumSortOption.TRACK_COUNT_DESC -> compareBy<AlbumSummary> { it.tracks.size }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            AlbumSortOption.ADDED_DESC -> compareBy<AlbumSummary> { album ->
                album.tracks.maxOfOrNull { it.addedAt } ?: 0L
            }
        }
        val sorted = grouped.sortedWith(comparator)
        return if (ascending) sorted else sorted.reversed()
    }

    fun buildArtists(
        tracks: List<TrackEntity>,
        sortOption: ArtistSortOption = ArtistSortOption.NAME_ASC,
        ascending: Boolean = true
    ): List<ArtistSummary> {
        if (tracks.isEmpty()) return emptyList()
        val grouped = tracks.groupBy { normalizeArtistKey(it.artist) }
            .values
            .map { artistTracks ->
                val canonicalName = artistTracks
                    .groupingBy { displayArtistName(it.artist) }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key ?: displayArtistName(artistTracks.first().artist)
                val ordered = artistTracks.sortedWith(
                    compareBy(String.CASE_INSENSITIVE_ORDER) { t: TrackEntity -> t.album }
                        .thenBy { if (it.discNumber > 0) it.discNumber else 1 }
                        .thenBy { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                        .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                )
                val distinctAlbums = ordered.map { it.album.trim().ifBlank { "Unknown Album" }.lowercase() }.distinct().size
                ArtistSummary(
                    name = canonicalName,
                    albumCount = distinctAlbums,
                    tracks = ordered,
                    artworkKey = ordered.firstOrNull { it.artworkKey.isNotBlank() }?.artworkKey.orEmpty(),
                    isLossless = ordered.any { it.isLossless }
                )
            }
        val comparator: Comparator<ArtistSummary> = when (sortOption) {
            ArtistSortOption.NAME_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            ArtistSortOption.TRACK_COUNT_DESC -> compareBy<ArtistSummary> { it.tracks.size }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            ArtistSortOption.ALBUM_COUNT_DESC -> compareBy<ArtistSummary> { it.albumCount }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val sorted = grouped.sortedWith(comparator)
        return if (ascending) sorted else sorted.reversed()
    }

    fun buildGenres(
        tracks: List<TrackEntity>,
        sortOption: GenreSortOption = GenreSortOption.TRACK_COUNT_DESC,
        ascending: Boolean = false
    ): List<GenreSummary> {
        if (tracks.isEmpty()) return emptyList()
        val byKey = linkedMapOf<String, MutableList<TrackEntity>>()
        val labelByKey = mutableMapOf<String, String>()
        tracks.forEach { track ->
            splitGenres(track.genre).forEach { token ->
                val key = token.lowercase()
                labelByKey.putIfAbsent(key, token)
                byKey.getOrPut(key) { mutableListOf() }.add(track)
            }
        }
        val summaries = byKey.map { (key, list) ->
            val distinctTracks = list.distinctBy { it.id }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
            GenreSummary(
                name = labelByKey[key] ?: "Uncategorized",
                tracks = distinctTracks,
                artworkKey = distinctTracks.firstOrNull { it.artworkKey.isNotBlank() }?.artworkKey.orEmpty()
            )
        }
        val comparator: Comparator<GenreSummary> = when (sortOption) {
            GenreSortOption.TRACK_COUNT_DESC -> compareBy<GenreSummary> { it.tracks.size }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            GenreSortOption.NAME_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        val sorted = summaries.sortedWith(comparator)
        return if (ascending) sorted else sorted.reversed()
    }

    fun buildFolders(
        tracks: List<TrackEntity>,
        sortOption: FolderSortOption = FolderSortOption.NAME_ASC,
        ascending: Boolean = true
    ): List<FolderSummary> {
        if (tracks.isEmpty()) return emptyList()
        val summaries = tracks.groupBy { it.folderPath.trim().ifBlank { "Device Music" } }
            .map { (path, folderTracks) ->
                val cleanName = path.trimEnd('/').substringAfterLast('/').ifBlank { path }
                FolderSummary(
                    path = path,
                    displayName = cleanName,
                    tracks = folderTracks.sortedWith(
                        compareBy<TrackEntity> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                    )
                )
            }
        val comparator: Comparator<FolderSummary> = when (sortOption) {
            FolderSortOption.NAME_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
            FolderSortOption.TRACK_COUNT_DESC -> compareBy<FolderSummary> { it.tracks.size }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.displayName }
        }
        val sorted = summaries.sortedWith(comparator)
        return if (ascending) sorted else sorted.reversed()
    }

    fun sortPlaylists(
        playlists: List<PlaylistWithItems>,
        sortOption: PlaylistSortOption = PlaylistSortOption.CREATED_DESC,
        ascending: Boolean = false
    ): List<PlaylistWithItems> {
        val comparator: Comparator<PlaylistWithItems> = when (sortOption) {
            PlaylistSortOption.CREATED_DESC -> compareBy<PlaylistWithItems> { it.playlist.createdAt }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.playlist.name }
            PlaylistSortOption.NAME_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.playlist.name }
            PlaylistSortOption.TRACK_COUNT_DESC -> compareBy<PlaylistWithItems> { it.entries.size }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.playlist.name }
        }
        val sorted = playlists.sortedWith(comparator)
        return if (ascending) sorted else sorted.reversed()
    }

    fun filterAndSortSongs(
        tracks: List<TrackEntity>,
        filter: SongFilterState,
        sortOption: LibrarySortOption = LibrarySortOption.ADDED_DESC,
        ascending: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): List<TrackEntity> {
        val hasFilters = filter.favoritesOnly ||
            filter.recentlyAddedOnly ||
            filter.losslessOnly ||
            filter.offlineOnly ||
            filter.topRatedOnly ||
            filter.qualityTierFilter != null ||
            !filter.codecFilter.isNullOrBlank() ||
            !filter.artistFilter.isNullOrBlank() ||
            !filter.albumFilter.isNullOrBlank() ||
            !filter.genreFilter.isNullOrBlank() ||
            !filter.folderFilter.isNullOrBlank()
        val filtered = if (!hasFilters) {
            tracks
        } else {
            val recentCutoffMs = nowMs - (14L * 24L * 60L * 60L * 1000L)
            val normalizedArtistFilter = filter.artistFilter?.takeIf { it.isNotBlank() }?.let(::normalizeArtistKey)
            tracks.filter { track ->
                (!filter.favoritesOnly || track.isFavorite) &&
                    (!filter.recentlyAddedOnly || track.addedAt >= recentCutoffMs) &&
                    (!filter.losslessOnly || track.isLossless) &&
                    (!filter.offlineOnly || track.offlineReady) &&
                    (!filter.topRatedOnly || track.rating >= 4 || track.isFavorite) &&
                    (filter.qualityTierFilter == null || track.qualityTier == filter.qualityTierFilter) &&
                    (filter.codecFilter.isNullOrBlank() || track.codec.equals(filter.codecFilter, ignoreCase = true)) &&
                    (normalizedArtistFilter == null || normalizeArtistKey(track.artist) == normalizedArtistFilter) &&
                    (filter.albumFilter.isNullOrBlank() || track.album.equals(filter.albumFilter, ignoreCase = true)) &&
                    (filter.genreFilter.isNullOrBlank() || splitGenres(track.genre).any { it.equals(filter.genreFilter, ignoreCase = true) }) &&
                    (filter.folderFilter.isNullOrBlank() || track.folderPath.equals(filter.folderFilter, ignoreCase = true))
            }
        }
        val comparator: Comparator<TrackEntity> = when (sortOption) {
            LibrarySortOption.ADDED_DESC -> compareBy<TrackEntity> { it.addedAt }
            LibrarySortOption.TITLE_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            LibrarySortOption.ARTIST_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { t: TrackEntity -> t.artist }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            LibrarySortOption.ALBUM_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { t: TrackEntity -> t.album }
                .thenBy { if (it.discNumber > 0) it.discNumber else 1 }
                .thenBy { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
            LibrarySortOption.YEAR_DESC -> compareBy<TrackEntity> { it.releaseYear }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            LibrarySortOption.DURATION_DESC -> compareBy { it.durationMs }
            LibrarySortOption.PLAY_COUNT_DESC -> compareBy<TrackEntity> { it.playCount }
                .thenBy { it.lastPlayedAt }
            LibrarySortOption.RATING_DESC -> compareBy<TrackEntity> { it.rating }
                .thenBy { it.isFavorite }
        }
        val sorted = filtered.sortedWith(comparator)
        return if (ascending) sorted else sorted.reversed()
    }

    fun searchUnified(
        query: String,
        tracks: List<TrackEntity>,
        albums: List<AlbumSummary>,
        artists: List<ArtistSummary>,
        playlists: List<PlaylistWithItems>,
        smartPlaylists: List<SmartPlaylistResolved>,
        genres: List<GenreSummary>
    ): LibrarySearchResults {
        val clean = query.trim()
        if (clean.isEmpty()) return LibrarySearchResults()
        return LibrarySearchResults(
            query = clean,
            songs = tracks.filter { track ->
                track.title.contains(clean, ignoreCase = true) ||
                    track.artist.contains(clean, ignoreCase = true) ||
                    track.album.contains(clean, ignoreCase = true) ||
                    track.genre.contains(clean, ignoreCase = true) ||
                    track.composer.contains(clean, ignoreCase = true) ||
                    track.folderPath.contains(clean, ignoreCase = true) ||
                    track.codec.contains(clean, ignoreCase = true) ||
                    track.qualityTier.label.contains(clean, ignoreCase = true) ||
                    (clean.equals("lossless", ignoreCase = true) && track.isLossless)
            },
            albums = albums.filter {
                it.name.contains(clean, ignoreCase = true) ||
                    it.artist.contains(clean, ignoreCase = true)
            },
            artists = artists.filter {
                it.name.contains(clean, ignoreCase = true)
            },
            playlists = playlists.filter {
                it.playlist.name.contains(clean, ignoreCase = true) ||
                    it.playlist.description.contains(clean, ignoreCase = true)
            },
            smartPlaylists = smartPlaylists.filter {
                it.tracks.isNotEmpty() && (
                    it.definition.name.contains(clean, ignoreCase = true) ||
                        it.definition.description.contains(clean, ignoreCase = true)
                    )
            },
            genres = genres.filter {
                it.name.contains(clean, ignoreCase = true)
            }
        )
    }

    fun groupAlbumByDisc(tracks: List<TrackEntity>): List<AlbumDiscGroup> {
        if (tracks.isEmpty()) return emptyList()
        return tracks.groupBy { if (it.discNumber > 0) it.discNumber else 1 }
            .toSortedMap()
            .map { (disc, list) ->
                AlbumDiscGroup(
                    discNumber = disc,
                    tracks = list.sortedWith(
                        compareBy<TrackEntity> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
                            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
                    )
                )
            }
    }

    fun computeAlbumProgress(tracks: List<TrackEntity>): AlbumPlaybackProgress {
        if (tracks.isEmpty()) return AlbumPlaybackProgress(0, 0, 0f)
        val played = tracks.count { it.playCount > 0 || it.lastPlayedAt > 0L }
        return AlbumPlaybackProgress(
            playedTracks = played,
            totalTracks = tracks.size,
            fraction = (played.toFloat() / tracks.size.toFloat()).coerceIn(0f, 1f)
        )
    }

    fun visibleSmartPlaylists(smartPlaylists: List<SmartPlaylistResolved>): List<SmartPlaylistResolved> {
        return smartPlaylists.filter { resolved ->
            !resolved.definition.isBuiltIn || resolved.tracks.isNotEmpty()
        }
    }

    fun folderStorageOriginLabel(folder: FolderSummary): String {
        val sampleUri = folder.tracks.firstOrNull()?.audioUri.orEmpty()
        val isBundled = folder.tracks.firstOrNull()?.isBundled == true
        return when {
            isBundled || sampleUri.startsWith("rawresource://") -> "Bundled Reference"
            sampleUri.startsWith("content://com.android.externalstorage.documents") -> "Picked Folder (SAF)"
            sampleUri.startsWith("content://media/") -> "Device MediaStore"
            else -> "Local Storage"
        }
    }

    fun categoryCountLabel(
        tab: LibraryFilterTab,
        songsCount: Int,
        albumsCount: Int,
        artistsCount: Int,
        playlistsCount: Int,
        genresCount: Int,
        foldersCount: Int
    ): Int = when (tab) {
        LibraryFilterTab.TRACKS -> songsCount
        LibraryFilterTab.ALBUMS -> albumsCount
        LibraryFilterTab.ARTISTS -> artistsCount
        LibraryFilterTab.PLAYLISTS -> playlistsCount
        LibraryFilterTab.GENRES -> genresCount
        LibraryFilterTab.FOLDERS -> foldersCount
    }
}
