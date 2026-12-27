package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY addedAt DESC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks")
    suspend fun getAllTracksOnce(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id IN (:ids)")
    suspend fun getTracksByIds(ids: List<String>): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTracks(tracks: List<TrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrack(track: TrackEntity)

    @Update
    suspend fun updateTrack(track: TrackEntity)

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :trackId")
    suspend fun setFavorite(trackId: String, favorite: Boolean)

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id IN (:trackIds)")
    suspend fun setFavoriteBatch(trackIds: List<String>, favorite: Boolean)

    @Query("UPDATE tracks SET rating = :rating WHERE id = :trackId")
    suspend fun setRating(trackId: String, rating: Int)

    @Query(
        "UPDATE tracks SET replayGainTrackDb = :trackDb, replayGainAlbumDb = :albumDb, " +
            "replayGainPeak = :peak WHERE id = :trackId"
    )
    suspend fun updateReplayGain(trackId: String, trackDb: Float?, albumDb: Float?, peak: Float?)

    @Query("UPDATE tracks SET artworkKey = :artworkKey WHERE id = :trackId")
    suspend fun updateArtworkKey(trackId: String, artworkKey: String)

    @Query(
        "UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :playedAt, " +
            "firstPlayedAt = CASE WHEN firstPlayedAt = 0 THEN :playedAt ELSE firstPlayedAt END " +
            "WHERE id = :trackId"
    )
    suspend fun incrementPlayCount(trackId: String, playedAt: Long)

    @Query("UPDATE tracks SET skipCount = skipCount + 1 WHERE id = :trackId")
    suspend fun incrementSkipCount(trackId: String)

    @Query("UPDATE tracks SET offlineReady = :offlineReady WHERE id = :trackId")
    suspend fun setOfflineReady(trackId: String, offlineReady: Boolean)

    @Query("UPDATE tracks SET playCount = 0, skipCount = 0, lastPlayedAt = 0, firstPlayedAt = 0")
    suspend fun resetAllPlayStats()

    @Query("DELETE FROM tracks WHERE id = :trackId")
    suspend fun deleteTrack(trackId: String)

    @Query("DELETE FROM tracks WHERE id IN (:trackIds)")
    suspend fun deleteTracks(trackIds: List<String>)

    @Query("SELECT EXISTS(SELECT 1 FROM tracks WHERE isBundled = 1 OR audioUri LIKE 'rawresource:///%' LIMIT 1)")
    suspend fun hasBundledTracks(): Boolean

    @Query("SELECT COUNT(*) FROM tracks WHERE isBundled = 1 OR audioUri LIKE 'rawresource:///%'")
    suspend fun countBundledTracks(): Int

    @Query("DELETE FROM tracks WHERE isBundled = 1 OR audioUri LIKE 'rawresource:///%'")
    suspend fun deleteBundledTracks()

    @Query("DELETE FROM tracks")
    suspend fun deleteAllTracks()
}

@Dao
interface LyricDao {
    @Query("SELECT * FROM lyric_lines WHERE trackId = :trackId ORDER BY timestampMs ASC")
    fun observeLyricsForTrack(trackId: String): Flow<List<LyricLineEntity>>

    @Query("SELECT * FROM lyric_lines")
    suspend fun getAllLyricsOnce(): List<LyricLineEntity>

    @Query("SELECT * FROM lyric_lines WHERE trackId = :trackId ORDER BY timestampMs ASC")
    suspend fun getLyricsForTrackOnce(trackId: String): List<LyricLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLyrics(lines: List<LyricLineEntity>)

    @Query("DELETE FROM lyric_lines WHERE trackId = :trackId")
    suspend fun deleteLyricsForTrack(trackId: String)

    @Query("DELETE FROM lyric_lines WHERE trackId IN (:trackIds)")
    suspend fun deleteLyricsForTracks(trackIds: List<String>)

    @Query("DELETE FROM lyric_lines WHERE trackId IN (SELECT id FROM tracks WHERE isBundled = 1 OR audioUri LIKE 'rawresource:///%')")
    suspend fun deleteBundledTrackLyrics()

    @Query("DELETE FROM lyric_lines")
    suspend fun deleteAllLyrics()
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists")
    suspend fun getPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_tracks ORDER BY positionIndex ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlist_tracks ORDER BY positionIndex ASC")
    suspend fun getAllPlaylistTracksOnce(): List<PlaylistTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylists(playlists: List<PlaylistEntity>)

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: String, name: String)

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY positionIndex ASC")
    suspend fun getEntriesForPlaylistOnce(playlistId: String): List<PlaylistTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(items: List<PlaylistTrackEntity>)

    @Update
    suspend fun updatePlaylistEntries(items: List<PlaylistTrackEntity>)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun deletePlaylistTracks(playlistId: String)

    @Query("DELETE FROM playlist_tracks WHERE id = :entryId")
    suspend fun deletePlaylistEntry(entryId: Long)

    @Query("DELETE FROM playlists")
    suspend fun deleteAllPlaylists()

    @Query("DELETE FROM playlist_tracks")
    suspend fun deleteAllPlaylistTracks()
}

@Dao
interface SmartPlaylistDao {
    @Query("SELECT * FROM smart_playlists ORDER BY isBuiltIn DESC, createdAt DESC")
    fun observeSmartPlaylists(): Flow<List<SmartPlaylistEntity>>

    @Query("SELECT * FROM smart_playlists")
    suspend fun getSmartPlaylistsOnce(): List<SmartPlaylistEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSmartPlaylist(smartPlaylist: SmartPlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSmartPlaylists(smartPlaylists: List<SmartPlaylistEntity>)

    @Query("DELETE FROM smart_playlists WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomSmartPlaylist(id: String)

    @Query("DELETE FROM smart_playlists WHERE isBuiltIn = 0")
    suspend fun deleteAllCustomSmartPlaylists()
}

@Dao
interface EqPresetDao {
    @Query("SELECT * FROM eq_presets ORDER BY isBuiltIn DESC, name ASC")
    fun observeAllPresets(): Flow<List<EqPresetEntity>>

    @Query("SELECT * FROM eq_presets")
    suspend fun getAllPresetsOnce(): List<EqPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPresets(presets: List<EqPresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPreset(preset: EqPresetEntity)

    @Query("UPDATE eq_presets SET name = :name WHERE id = :presetId AND isBuiltIn = 0")
    suspend fun renameCustomPreset(presetId: String, name: String)

    @Query("DELETE FROM eq_presets WHERE id = :presetId AND isBuiltIn = 0")
    suspend fun deleteCustomPreset(presetId: String)

    @Query("DELETE FROM eq_presets WHERE isBuiltIn = 0")
    suspend fun deleteAllCustomPresets()
}

@Dao
interface ListeningEventDao {
    @Query("SELECT * FROM listening_events ORDER BY timestamp DESC LIMIT 500")
    fun observeRecentEvents(): Flow<List<ListeningEventEntity>>

    @Insert
    suspend fun insertEvent(event: ListeningEventEntity)

    @Query("DELETE FROM listening_events")
    suspend fun clearAllEvents()
}

@Dao
interface TrackBookmarkDao {
    @Query("SELECT * FROM track_bookmarks WHERE trackId = :trackId ORDER BY positionMs ASC")
    fun observeBookmarksForTrack(trackId: String): Flow<List<TrackBookmarkEntity>>

    @Query("SELECT * FROM track_bookmarks ORDER BY createdAt DESC")
    suspend fun getAllBookmarksOnce(): List<TrackBookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: TrackBookmarkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmarks(bookmarks: List<TrackBookmarkEntity>)

    @Query("DELETE FROM track_bookmarks WHERE id = :bookmarkId")
    suspend fun deleteBookmark(bookmarkId: Long)

    @Query("DELETE FROM track_bookmarks WHERE trackId = :trackId")
    suspend fun deleteBookmarksForTrack(trackId: String)

    @Query("DELETE FROM track_bookmarks WHERE trackId IN (:trackIds)")
    suspend fun deleteBookmarksForTracks(trackIds: List<String>)
}

