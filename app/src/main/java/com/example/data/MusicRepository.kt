package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.EqPresetEntity
import com.example.data.local.ListeningEventEntity
import com.example.data.local.LyricLineEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.SeedCatalog
import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackEntity
import com.example.data.local.VelvetWaveDatabase
import com.example.data.model.PlaylistEntryResolved
import com.example.data.model.PlaylistWithItems
import com.example.settings.RestoreStrategy
import com.example.settings.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.Serializable
import java.util.Calendar
import java.util.UUID

@Serializable
data class VelvetLibraryBackup(
    val format: String = "velvetwave_backup_v1",
    val createdAtMs: Long = System.currentTimeMillis(),
    val settings: UserSettings = UserSettings(),
    val tracks: List<TrackEntity> = emptyList(),
    val lyrics: List<LyricLineEntity> = emptyList(),
    val playlists: List<PlaylistEntity> = emptyList(),
    val playlistTracks: List<PlaylistTrackEntity> = emptyList(),
    val smartPlaylists: List<SmartPlaylistEntity> = emptyList(),
    val eqPresets: List<EqPresetEntity> = emptyList(),
    val bookmarks: List<TrackBookmarkEntity> = emptyList()
)

class MusicRepository(
    private val context: Context,
    private val db: VelvetWaveDatabase,
    private val prefs: PreferencesRepository
) {
    private val trackDao = db.trackDao()
    private val lyricDao = db.lyricDao()
    private val playlistDao = db.playlistDao()
    private val smartPlaylistDao = db.smartPlaylistDao()
    private val eqPresetDao = db.eqPresetDao()
    private val listeningEventDao = db.listeningEventDao()
    private val trackBookmarkDao = db.trackBookmarkDao()

    val tracksFlow: Flow<List<TrackEntity>> = trackDao.observeAllTracks()
    val smartPlaylistsFlow: Flow<List<SmartPlaylistEntity>> = smartPlaylistDao.observeSmartPlaylists()
    val eqPresetsFlow: Flow<List<EqPresetEntity>> = eqPresetDao.observeAllPresets()
    val eventsFlow: Flow<List<ListeningEventEntity>> = listeningEventDao.observeRecentEvents()

    val playlistsFlow: Flow<List<PlaylistWithItems>> = combine(
        playlistDao.observePlaylists(),
        playlistDao.observeAllPlaylistTracks(),
        trackDao.observeAllTracks()
    ) { playlists, entries, tracks ->
        val trackMap = tracks.associateBy { it.id }
        val entriesByPlaylist = entries.groupBy { it.playlistId }
        playlists.map { pl ->
            val resolved = (entriesByPlaylist[pl.id] ?: emptyList())
                .map { entry ->
                    PlaylistEntryResolved(
                        entry = entry,
                        track = entry.trackId?.let { trackMap[it] }
                    )
                }
            PlaylistWithItems(playlist = pl, entries = resolved)
        }
    }.flowOn(Dispatchers.Default)

    fun observeLyricsForTrack(trackId: String): Flow<List<LyricLineEntity>> =
        lyricDao.observeLyricsForTrack(trackId)

    suspend fun getLyricsOnce(trackId: String): List<LyricLineEntity> =
        lyricDao.getLyricsForTrackOnce(trackId)

    fun observeBookmarksForTrack(trackId: String): Flow<List<TrackBookmarkEntity>> =
        trackBookmarkDao.observeBookmarksForTrack(trackId)

    suspend fun addBookmark(trackId: String, positionMs: Long, label: String = ""): Long =
        trackBookmarkDao.insertBookmark(
            TrackBookmarkEntity(
                trackId = trackId,
                positionMs = positionMs.coerceAtLeast(0L),
                label = label.trim()
            )
        )

    suspend fun deleteBookmark(bookmarkId: Long) {
        trackBookmarkDao.deleteBookmark(bookmarkId)
    }

    suspend fun ensureSeeded() {
        if (trackDao.hasBundledTracks()) {
            db.withTransaction {
                lyricDao.deleteBundledTrackLyrics()
                trackDao.deleteBundledTracks()
            }
        }
        val settings = prefs.settingsFlow.first()
        if (!settings.seeded || eqPresetDao.getAllPresetsOnce().size < SeedCatalog.initialEqPresets().size) {
            eqPresetDao.insertPresets(SeedCatalog.initialEqPresets())
            prefs.markSeeded()
        }
        if (!settings.smartSeeded) {
            smartPlaylistDao.insertSmartPlaylists(SeedCatalog.initialSmartPlaylists())
            prefs.markSmartSeeded()
        } else {
            val existingSmartIds = smartPlaylistDao.getSmartPlaylistsOnce().map { it.id }.toSet()
            val missingBuiltIns = SeedCatalog.initialSmartPlaylists().filterNot { it.id in existingSmartIds }
            if (missingBuiltIns.isNotEmpty()) {
                smartPlaylistDao.insertSmartPlaylists(missingBuiltIns)
            }
        }
    }

    suspend fun upsertDeviceTracks(deviceTracks: List<TrackEntity>) {
        if (deviceTracks.isEmpty()) return
        db.withTransaction {
            val existing = if (deviceTracks.size <= 200) {
                deviceTracks.map { it.id }
                    .chunked(500)
                    .flatMap { trackDao.getTracksByIds(it) }
                    .associateBy { it.id }
            } else {
                trackDao.getAllTracksOnce().associateBy { it.id }
            }
            val changed = deviceTracks.mapNotNull { incoming ->
                val prev = existing[incoming.id]
                if (prev != null) {
                    val mergedTrack = incoming.copy(
                        title = prev.title.ifBlank { incoming.title },
                        artist = if (prev.artist != "Unknown Artist" && prev.artist.isNotBlank()) prev.artist else incoming.artist,
                        album = if (prev.album != "Unknown Album" && prev.album.isNotBlank()) prev.album else incoming.album,
                        albumArtist = prev.albumArtist.ifBlank { incoming.albumArtist },
                        composer = prev.composer.ifBlank { incoming.composer },
                        releaseYear = if (prev.releaseYear > 0) prev.releaseYear else incoming.releaseYear,
                        trackNumber = if (prev.trackNumber > 0) prev.trackNumber else incoming.trackNumber,
                        discNumber = if (prev.discNumber > 0) prev.discNumber else incoming.discNumber,
                        genre = if (prev.genre != "Device Library" && prev.genre != "Local" && prev.genre.isNotBlank()) prev.genre else incoming.genre,
                        mood = if (prev.mood != "Local" && prev.mood.isNotBlank()) prev.mood else incoming.mood,
                        bpm = if (prev.bpm > 0 && incoming.bpm == 96) prev.bpm else incoming.bpm,
                        sampleRateHz = if (incoming.sampleRateHz > 0) incoming.sampleRateHz else prev.sampleRateHz,
                        bitDepth = if (incoming.bitDepth > 0) incoming.bitDepth else prev.bitDepth,
                        bitrateKbps = if (incoming.bitrateKbps > 0) incoming.bitrateKbps else prev.bitrateKbps,
                        comment = prev.comment,
                        rating = prev.rating,
                        artworkKey = prev.artworkKey.ifBlank { incoming.artworkKey },
                        playCount = prev.playCount,
                        skipCount = prev.skipCount,
                        lastPlayedAt = prev.lastPlayedAt,
                        firstPlayedAt = prev.firstPlayedAt,
                        isFavorite = prev.isFavorite,
                        offlineReady = prev.offlineReady,
                        addedAt = prev.addedAt,
                        replayGainTrackDb = incoming.replayGainTrackDb ?: prev.replayGainTrackDb,
                        replayGainAlbumDb = incoming.replayGainAlbumDb ?: prev.replayGainAlbumDb,
                        replayGainPeak = incoming.replayGainPeak ?: prev.replayGainPeak
                    )
                    if (mergedTrack == prev) null else mergedTrack
                } else {
                    incoming
                }
            }
            if (changed.isNotEmpty()) {
                changed.chunked(500).forEach { chunk ->
                    trackDao.insertTracks(chunk)
                }
            }
        }
    }

    suspend fun addImportedTracks(tracks: List<TrackEntity>) {
        upsertDeviceTracks(tracks)
    }

    suspend fun updateTrackTags(updated: TrackEntity) {
        trackDao.updateTrack(updated)
    }

    suspend fun updateTrackReplayGain(trackId: String, trackDb: Float?, albumDb: Float?, peak: Float?) {
        trackDao.updateReplayGain(trackId, trackDb, albumDb, peak)
    }

    suspend fun updateTrackArtworks(updates: List<Pair<String, String>>) {
        if (updates.isEmpty()) return
        db.withTransaction {
            updates.forEach { (trackId, artKey) ->
                if (artKey.isNotBlank()) {
                    trackDao.updateArtworkKey(trackId, artKey)
                }
            }
        }
    }

    suspend fun removeTrackFromLibrary(trackId: String) {
        db.withTransaction {
            trackDao.deleteTrack(trackId)
            lyricDao.deleteLyricsForTrack(trackId)
            trackBookmarkDao.deleteBookmarksForTrack(trackId)
        }
    }

    suspend fun removeTracksFromLibrary(trackIds: List<String>) {
        if (trackIds.isEmpty()) return
        db.withTransaction {
            trackIds.chunked(500).forEach { batch ->
                trackDao.deleteTracks(batch)
                lyricDao.deleteLyricsForTracks(batch)
                trackBookmarkDao.deleteBookmarksForTracks(batch)
            }
        }
    }

    suspend fun replaceLyricsForTrack(trackId: String, lines: List<LyricLineEntity>) {
        db.withTransaction {
            lyricDao.deleteLyricsForTrack(trackId)
            if (lines.isNotEmpty()) {
                lyricDao.insertLyrics(lines)
            }
        }
    }

    suspend fun toggleFavorite(trackId: String, favorite: Boolean) {
        trackDao.setFavorite(trackId, favorite)
    }

    suspend fun setTracksFavorite(trackIds: List<String>, favorite: Boolean) {
        if (trackIds.isEmpty()) return
        db.withTransaction {
            trackIds.chunked(500).forEach { batch ->
                trackDao.setFavoriteBatch(batch, favorite)
            }
        }
    }

    suspend fun setTrackRating(trackId: String, rating: Int) {
        trackDao.setRating(trackId, rating.coerceIn(0, 5))
    }

    suspend fun setOfflineReady(trackId: String, offlineReady: Boolean) {
        trackDao.setOfflineReady(trackId, offlineReady)
    }

    suspend fun recordPlay(trackId: String, durationMs: Long = 0L) {
        val settings = prefs.settingsFlow.first()
        if (!settings.statsTrackingEnabled) return
        val now = System.currentTimeMillis()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        db.withTransaction {
            trackDao.incrementPlayCount(trackId, now)
            listeningEventDao.insertEvent(
                ListeningEventEntity(
                    trackId = trackId,
                    eventType = "PLAY",
                    timestamp = now,
                    hourOfDay = hour,
                    durationListenedMs = durationMs
                )
            )
        }
    }

    suspend fun recordSkip(trackId: String) {
        val settings = prefs.settingsFlow.first()
        if (!settings.statsTrackingEnabled) return
        val now = System.currentTimeMillis()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        db.withTransaction {
            trackDao.incrementSkipCount(trackId)
            listeningEventDao.insertEvent(
                ListeningEventEntity(
                    trackId = trackId,
                    eventType = "SKIP",
                    timestamp = now,
                    hourOfDay = hour
                )
            )
        }
    }

    suspend fun clearListeningHistory() {
        db.withTransaction {
            listeningEventDao.clearAllEvents()
            trackDao.resetAllPlayStats()
        }
    }

    suspend fun createPlaylist(
        name: String,
        description: String,
        sourcePlatform: String,
        accentHex: String,
        trackRefs: List<Pair<TrackEntity?, Pair<String, String>>>
    ): PlaylistEntity {
        val playlistId = "pl_${UUID.randomUUID().toString().take(8)}"
        val playlist = PlaylistEntity(
            id = playlistId,
            name = name,
            description = description,
            sourcePlatform = sourcePlatform,
            accentHex = accentHex
        )
        val entries = trackRefs.mapIndexed { index, (matchedTrack, externalMeta) ->
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = matchedTrack?.id,
                externalTitle = matchedTrack?.title ?: externalMeta.first,
                externalArtist = matchedTrack?.artist ?: externalMeta.second,
                positionIndex = index
            )
        }
        db.withTransaction {
            playlistDao.insertPlaylist(playlist)
            if (entries.isNotEmpty()) {
                playlistDao.insertPlaylistTracks(entries)
            }
        }
        return playlist
    }

    suspend fun duplicatePlaylist(source: PlaylistWithItems): PlaylistEntity {
        val refs = source.entries.map { entry ->
            entry.track to (entry.entry.externalTitle to entry.entry.externalArtist)
        }
        return createPlaylist(
            name = "${source.playlist.name} (Copy)",
            description = source.playlist.description,
            sourcePlatform = source.playlist.sourcePlatform,
            accentHex = source.playlist.accentHex,
            trackRefs = refs
        )
    }

    suspend fun renamePlaylist(playlistId: String, newName: String) {
        if (newName.isBlank()) return
        playlistDao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun removePlaylistEntry(entryId: Long) {
        playlistDao.deletePlaylistEntry(entryId)
    }

    suspend fun addTrackToPlaylist(playlistId: String, track: TrackEntity, currentCount: Int) {
        playlistDao.insertPlaylistTracks(
            listOf(
                PlaylistTrackEntity(
                    playlistId = playlistId,
                    trackId = track.id,
                    externalTitle = track.title,
                    externalArtist = track.artist,
                    positionIndex = currentCount
                )
            )
        )
    }

    suspend fun addTracksToPlaylist(playlistId: String, tracksToAdd: List<TrackEntity>, currentCount: Int) {
        if (tracksToAdd.isEmpty()) return
        val entries = tracksToAdd.mapIndexed { offset, track ->
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = track.id,
                externalTitle = track.title,
                externalArtist = track.artist,
                positionIndex = currentCount + offset
            )
        }
        playlistDao.insertPlaylistTracks(entries)
    }

    suspend fun movePlaylistEntry(playlistId: String, fromIndex: Int, toIndex: Int) {
        db.withTransaction {
            val entries = playlistDao.getEntriesForPlaylistOnce(playlistId)
                .sortedBy { it.positionIndex }
                .toMutableList()
            if (fromIndex !in entries.indices || toIndex !in entries.indices || fromIndex == toIndex) return@withTransaction
            val moved = entries.removeAt(fromIndex)
            entries.add(toIndex, moved)
            val reindexed = entries.mapIndexed { idx, entry ->
                entry.copy(positionIndex = idx)
            }
            playlistDao.updatePlaylistEntries(reindexed)
        }
    }

    suspend fun deletePlaylist(playlistId: String) {
        db.withTransaction {
            playlistDao.deletePlaylistTracks(playlistId)
            playlistDao.deletePlaylist(playlistId)
        }
    }

    suspend fun createSmartPlaylist(smartPlaylist: SmartPlaylistEntity) {
        smartPlaylistDao.insertSmartPlaylist(smartPlaylist)
    }

    suspend fun deleteCustomSmartPlaylist(id: String) {
        smartPlaylistDao.deleteCustomSmartPlaylist(id)
    }

    suspend fun saveCustomEqPreset(
        name: String,
        bandLevelsMb: List<Int>,
        bassBoost: Int,
        virtualizer: Int,
        preampDb: Float
    ): EqPresetEntity {
        val preset = EqPresetEntity(
            id = "preset_${UUID.randomUUID().toString().take(8)}",
            name = name,
            bandLevelsMbCsv = bandLevelsMb.joinToString(","),
            bassBoostStrength = bassBoost,
            virtualizerStrength = virtualizer,
            preampDb = preampDb,
            isBuiltIn = false
        )
        eqPresetDao.insertPreset(preset)
        return preset
    }

    suspend fun renameCustomEqPreset(presetId: String, name: String) {
        if (name.isBlank()) return
        eqPresetDao.renameCustomPreset(presetId, name.trim())
    }

    suspend fun deleteCustomEqPreset(presetId: String) {
        eqPresetDao.deleteCustomPreset(presetId)
    }

    suspend fun exportFullBackup(): VelvetLibraryBackup {
        return VelvetLibraryBackup(
            settings = prefs.settingsFlow.first(),
            tracks = trackDao.getAllTracksOnce(),
            lyrics = lyricDao.getAllLyricsOnce(),
            playlists = playlistDao.getPlaylistsOnce(),
            playlistTracks = playlistDao.getAllPlaylistTracksOnce(),
            smartPlaylists = smartPlaylistDao.getSmartPlaylistsOnce(),
            eqPresets = eqPresetDao.getAllPresetsOnce(),
            bookmarks = trackBookmarkDao.getAllBookmarksOnce()
        )
    }

    suspend fun restoreFullBackup(backup: VelvetLibraryBackup) {
        restoreBackupSelective(
            backup = backup,
            strategy = RestoreStrategy.MERGE
        )
    }

    suspend fun restoreBackupSelective(
        backup: VelvetLibraryBackup,
        strategy: RestoreStrategy,
        includeSettings: Boolean = true,
        includeTracks: Boolean = true,
        includePlaylists: Boolean = true,
        includeSmartPlaylists: Boolean = true,
        includeEqPresets: Boolean = true
    ) {
        if (includeSettings) {
            prefs.applyBackupSettings(backup.settings)
        }
        db.withTransaction {
            if (includeTracks) {
                if (strategy == RestoreStrategy.REPLACE) {
                    trackDao.deleteAllTracks()
                    lyricDao.deleteAllLyrics()
                }
                if (backup.tracks.isNotEmpty()) upsertDeviceTracks(backup.tracks)
                if (backup.lyrics.isNotEmpty()) {
                    backup.lyrics.chunked(500).forEach { lyricDao.insertLyrics(it) }
                }
                if (backup.bookmarks.isNotEmpty()) {
                    backup.bookmarks.chunked(500).forEach { trackBookmarkDao.insertBookmarks(it) }
                }
            }
            if (includePlaylists) {
                if (strategy == RestoreStrategy.REPLACE) {
                    playlistDao.deleteAllPlaylistTracks()
                    playlistDao.deleteAllPlaylists()
                }
                if (backup.playlists.isNotEmpty()) playlistDao.insertPlaylists(backup.playlists)
                if (backup.playlistTracks.isNotEmpty()) {
                    backup.playlistTracks.chunked(500).forEach { playlistDao.insertPlaylistTracks(it) }
                }
            }
            if (includeSmartPlaylists) {
                if (strategy == RestoreStrategy.REPLACE) {
                    smartPlaylistDao.deleteAllCustomSmartPlaylists()
                }
                if (backup.smartPlaylists.isNotEmpty()) smartPlaylistDao.insertSmartPlaylists(backup.smartPlaylists)
            }
            if (includeEqPresets) {
                if (strategy == RestoreStrategy.REPLACE) {
                    eqPresetDao.deleteAllCustomPresets()
                }
                if (backup.eqPresets.isNotEmpty()) eqPresetDao.insertPresets(backup.eqPresets)
            }
        }
    }

    /**
     * Clears indexed track & lyric records from the Room database only.
     * Original audio files on device storage are never deleted.
     */
    suspend fun clearLibraryRecordsOnly() {
        db.withTransaction {
            trackDao.deleteAllTracks()
            lyricDao.deleteAllLyrics()
        }
    }
}
