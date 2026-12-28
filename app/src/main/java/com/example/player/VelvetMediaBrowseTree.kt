package com.example.player

import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.example.data.local.TrackEntity
import com.example.data.model.PlaylistWithItems

/**
 * Pure read-only media browse tree for Android Auto, Wear OS, and external
 * MediaLibraryBrowser controllers. Child lists are capped strictly to stay safely
 * below Android Binder IPC transaction limits on all devices.
 */
object VelvetMediaBrowseTree {

    const val ROOT_ID = "velvet_root"
    const val CATEGORY_SONGS = "velvet_songs"
    const val CATEGORY_ALBUMS = "velvet_albums"
    const val CATEGORY_ARTISTS = "velvet_artists"
    const val CATEGORY_PLAYLISTS = "velvet_playlists"
    const val CATEGORY_FAVORITES = "velvet_favorites"

    const val PREFIX_TRACK = "track:"
    const val PREFIX_ALBUM = "album:"
    const val PREFIX_ARTIST = "artist:"
    const val PREFIX_PLAYLIST = "playlist:"

    const val MAX_CHILDREN_PER_PAGE = 200

    fun buildRootItem(): MediaItem = buildFolderItem(
        mediaId = ROOT_ID,
        title = "VelvetWave",
        mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
    )

    fun buildRootCategories(): List<MediaItem> = listOf(
        buildFolderItem(CATEGORY_SONGS, "Songs", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
        buildFolderItem(CATEGORY_FAVORITES, "Favorites", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
        buildFolderItem(CATEGORY_ALBUMS, "Albums", MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
        buildFolderItem(CATEGORY_ARTISTS, "Artists", MediaMetadata.MEDIA_TYPE_FOLDER_ARTISTS),
        buildFolderItem(CATEGORY_PLAYLISTS, "Playlists", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
    )

    fun getChildren(
        parentId: String,
        tracks: List<TrackEntity>,
        playlists: List<PlaylistWithItems>,
        page: Int = 0,
        pageSize: Int = MAX_CHILDREN_PER_PAGE
    ): List<MediaItem> {
        val safePageSize = pageSize.coerceIn(1, MAX_CHILDREN_PER_PAGE)
        val safePage = page.coerceAtLeast(0)
        val items: List<MediaItem> = when {
            parentId == ROOT_ID -> buildRootCategories()
            parentId == CATEGORY_SONGS -> tracks
                .sortedBy { it.title.lowercase() }
                .map { buildPlayableTrackItem(it) }
            parentId == CATEGORY_FAVORITES -> tracks
                .filter { it.isFavorite }
                .sortedBy { it.title.lowercase() }
                .map { buildPlayableTrackItem(it) }
            parentId == CATEGORY_ALBUMS -> tracks
                .groupBy { it.album.ifBlank { "Unknown Album" } }
                .entries
                .sortedBy { it.key.lowercase() }
                .map { (album, list) ->
                    buildFolderItem(
                        mediaId = "$PREFIX_ALBUM$album",
                        title = album,
                        subtitle = "${list.firstOrNull()?.artist.orEmpty()} • ${list.size} songs",
                        artworkUri = parseSafeArtworkUri(list.firstOrNull()?.artworkKey),
                        mediaType = MediaMetadata.MEDIA_TYPE_ALBUM
                    )
                }
            parentId == CATEGORY_ARTISTS -> tracks
                .groupBy { it.artist.ifBlank { "Unknown Artist" } }
                .entries
                .sortedBy { it.key.lowercase() }
                .map { (artist, list) ->
                    buildFolderItem(
                        mediaId = "$PREFIX_ARTIST$artist",
                        title = artist,
                        subtitle = "${list.size} songs",
                        artworkUri = parseSafeArtworkUri(list.firstOrNull()?.artworkKey),
                        mediaType = MediaMetadata.MEDIA_TYPE_ARTIST
                    )
                }
            parentId == CATEGORY_PLAYLISTS -> playlists
                .sortedBy { it.playlist.name.lowercase() }
                .map { pl ->
                    buildFolderItem(
                        mediaId = "$PREFIX_PLAYLIST${pl.playlist.id}",
                        title = pl.playlist.name,
                        subtitle = "${pl.entries.count { it.track != null }} songs",
                        mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
                    )
                }
            parentId.startsWith(PREFIX_ALBUM) -> {
                val albumName = parentId.removePrefix(PREFIX_ALBUM)
                tracks.filter { it.album.ifBlank { "Unknown Album" } == albumName }
                    .sortedWith(compareBy<TrackEntity> { it.discNumber }.thenBy { it.trackNumber }.thenBy { it.title.lowercase() })
                    .map { buildPlayableTrackItem(it) }
            }
            parentId.startsWith(PREFIX_ARTIST) -> {
                val artistName = parentId.removePrefix(PREFIX_ARTIST)
                tracks.filter { it.artist.ifBlank { "Unknown Artist" } == artistName }
                    .sortedWith(compareBy<TrackEntity> { it.album.lowercase() }.thenBy { it.trackNumber }.thenBy { it.title.lowercase() })
                    .map { buildPlayableTrackItem(it) }
            }
            parentId.startsWith(PREFIX_PLAYLIST) -> {
                val playlistId = parentId.removePrefix(PREFIX_PLAYLIST)
                playlists.firstOrNull { it.playlist.id == playlistId }
                    ?.entries
                    ?.mapNotNull { it.track }
                    ?.map { buildPlayableTrackItem(it) }
                    .orEmpty()
            }
            else -> emptyList()
        }

        val start = safePage * safePageSize
        if (start >= items.size) return emptyList()
        val end = (start + safePageSize).coerceAtMost(items.size)
        return items.subList(start, end)
    }

    fun getItemById(
        mediaId: String,
        tracks: List<TrackEntity>,
        playlists: List<PlaylistWithItems>
    ): MediaItem? {
        if (mediaId == ROOT_ID) return buildRootItem()
        buildRootCategories().firstOrNull { it.mediaId == mediaId }?.let { return it }
        if (mediaId.startsWith(PREFIX_TRACK)) {
            val id = mediaId.removePrefix(PREFIX_TRACK)
            return tracks.firstOrNull { it.id == id }?.let { buildPlayableTrackItem(it) }
        }
        tracks.firstOrNull { it.id == mediaId }?.let { return buildPlayableTrackItem(it) }
        if (mediaId.startsWith(PREFIX_PLAYLIST)) {
            val plId = mediaId.removePrefix(PREFIX_PLAYLIST)
            val pl = playlists.firstOrNull { it.playlist.id == plId } ?: return null
            return buildFolderItem(
                mediaId = mediaId,
                title = pl.playlist.name,
                subtitle = "${pl.entries.count { it.track != null }} songs",
                mediaType = MediaMetadata.MEDIA_TYPE_PLAYLIST
            )
        }
        if (mediaId.startsWith(PREFIX_ALBUM)) {
            val name = mediaId.removePrefix(PREFIX_ALBUM)
            return buildFolderItem(mediaId, name, mediaType = MediaMetadata.MEDIA_TYPE_ALBUM)
        }
        if (mediaId.startsWith(PREFIX_ARTIST)) {
            val name = mediaId.removePrefix(PREFIX_ARTIST)
            return buildFolderItem(mediaId, name, mediaType = MediaMetadata.MEDIA_TYPE_ARTIST)
        }
        return null
    }

    fun searchTracks(
        query: String,
        tracks: List<TrackEntity>,
        maxResults: Int = 50
    ): List<MediaItem> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return emptyList()
        return tracks.asSequence()
            .filter {
                it.title.lowercase().contains(clean) ||
                    it.artist.lowercase().contains(clean) ||
                    it.album.lowercase().contains(clean) ||
                    it.genre.lowercase().contains(clean)
            }
            .take(maxResults.coerceIn(1, MAX_CHILDREN_PER_PAGE))
            .map { buildPlayableTrackItem(it) }
            .toList()
    }

    fun resolvePlayableItem(
        requested: MediaItem,
        tracks: List<TrackEntity>
    ): MediaItem? {
        val directUri = requested.localConfiguration?.uri ?: requested.requestMetadata.mediaUri
        val rawId = requested.mediaId.removePrefix(PREFIX_TRACK)
        val matchedTrack = tracks.firstOrNull { it.id == rawId || it.id == requested.mediaId }
        return when {
            matchedTrack != null -> buildPlayableTrackItem(matchedTrack)
            directUri != null -> requested.buildUpon().setUri(directUri).build()
            else -> null
        }
    }

    fun buildPlayableTrackItem(track: TrackEntity): MediaItem {
        val artworkUri = parseSafeArtworkUri(track.artworkKey)
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setGenre(track.genre)
            .setArtworkUri(artworkUri)
            .setIsBrowsable(false)
            .setIsPlayable(true)
            .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            .build()
        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(track.audioUri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun buildFolderItem(
        mediaId: String,
        title: String,
        mediaType: Int,
        subtitle: String? = null,
        artworkUri: Uri? = null
    ): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setArtworkUri(artworkUri)
            .setIsBrowsable(true)
            .setIsPlayable(false)
            .setMediaType(mediaType)
            .build()
        return MediaItem.Builder()
            .setMediaId(mediaId)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun parseSafeArtworkUri(artworkKey: String?): Uri? {
        val clean = artworkKey?.trim().orEmpty()
        if (clean.isEmpty()) return null
        return if (clean.startsWith("content://") || clean.startsWith("file://") ||
            clean.startsWith("android.resource://")
        ) {
            runCatching { clean.toUri() }.getOrNull()
        } else null
    }
}
