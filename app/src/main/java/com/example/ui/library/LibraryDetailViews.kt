package com.example.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import com.example.ui.components.VelvetDropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.FolderSummary
import com.example.data.model.GenreSummary
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.PlaylistWithItems
import com.example.data.model.SmartPlaylistResolved
import com.example.library.LibraryDetailTarget
import com.example.library.LibraryGroupingEngine
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.LosslessSpecText
import com.example.ui.components.TrackRowItem
import com.example.ui.components.VelvetExpressiveTonalButton
import com.example.ui.components.VelvetSplitButton
import com.example.ui.components.VelvetWavyLinearProgress
import com.example.ui.components.formatDuration
import com.example.ui.theme.VelvetShapes

@Composable
fun LibraryDetailSheetContent(
    target: LibraryDetailTarget,
    albums: List<AlbumSummary>,
    artists: List<ArtistSummary>,
    playlists: List<PlaylistWithItems>,
    smartPlaylists: List<SmartPlaylistResolved>,
    genres: List<GenreSummary>,
    folders: List<FolderSummary>,
    playbackState: PlayerPlaybackState,
    onDismiss: () -> Unit,
    onNavigateTarget: (LibraryDetailTarget) -> Unit,
    onPlayQueue: (List<TrackEntity>, Int) -> Unit,
    onPlayOrToggleTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddTracksToQueue: (List<TrackEntity>) -> Unit,
    onPickPlaylistForTracks: (List<TrackEntity>) -> Unit,
    onMovePlaylistEntry: (String, Int, Int) -> Unit,
    onRemovePlaylistEntry: (Long) -> Unit,
    onRenamePlaylist: (PlaylistWithItems) -> Unit,
    onDuplicatePlaylist: (PlaylistWithItems) -> Unit,
    onExportPlaylist: (PlaylistWithItems) -> Unit,
    onShareMixtape: (PlaylistWithItems) -> Unit,
    onRequestDeletePlaylist: (PlaylistWithItems) -> Unit,
    modifier: Modifier = Modifier
) {
    val contentModifier = modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.navigationBars)
        .padding(horizontal = 20.dp)
        .padding(bottom = 20.dp)

    when (target) {
        is LibraryDetailTarget.AlbumDetail -> {
            val album = albums.firstOrNull {
                it.name.equals(target.name, ignoreCase = true) &&
                    it.artist.equals(target.artist, ignoreCase = true)
            } ?: albums.firstOrNull { it.name.equals(target.name, ignoreCase = true) }

            if (album == null) {
                EmptyDetailFallback("Album unavailable", onDismiss, contentModifier)
                return
            }

            val discGroups = remember(album.tracks) { LibraryGroupingEngine.groupAlbumByDisc(album.tracks) }
            val progress = remember(album.tracks) { LibraryGroupingEngine.computeAlbumProgress(album.tracks) }
            val totalMs = remember(album.tracks) { album.tracks.sumOf { it.durationMs } }
            val durationLabel = remember(totalMs) { formatDuration(totalMs) }
            val yearLabel = if (album.releaseYear > 0) " • ${album.releaseYear}" else ""

            Column(modifier = contentModifier.testTag("album_detail_sheet")) {
                DetailHeaderRow(
                    artworkKey = album.artworkKey,
                    title = album.name,
                    subtitle = "${album.artist}$yearLabel • ${pluralStringResource(R.plurals.library_song_count, album.tracks.size, album.tracks.size)} • $durationLabel",
                    onDismiss = onDismiss
                )
                if (progress.playedTracks > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "${progress.playedTracks} of ${progress.totalTracks} tracks played",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    VelvetWavyLinearProgress(
                        progress = { progress.fraction },
                        isPlaying = false,
                        height = 5.dp,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(Modifier.height(12.dp))
                CollectionActionButtonsRow(
                    hasTracks = album.tracks.isNotEmpty(),
                    onPlay = { onPlayQueue(album.tracks, 0) },
                    onShuffle = { onPlayQueue(album.tracks.shuffled(), 0) },
                    onAddToQueue = { onAddTracksToQueue(album.tracks) },
                    onAddToPlaylist = { onPickPlaylistForTracks(album.tracks) }
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth().height(340.dp)
                ) {
                    discGroups.forEach { group ->
                        if (discGroups.size > 1) {
                            item(key = "disc_${group.discNumber}") {
                                Text(
                                    text = "Disc ${group.discNumber}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                                )
                            }
                        }
                        itemsIndexed(
                            items = group.tracks,
                            key = { idx, t -> "${group.discNumber}_${t.id}_$idx" },
                            contentType = { _, _ -> "detail_track_row" }
                        ) { _, track ->
                            val isCurrent = track.id == playbackState.currentTrack?.id
                            TrackRowItem(
                                track = track,
                                isCurrent = isCurrent,
                                isPlaying = isCurrent && playbackState.isPlaying,
                                onClick = { onPlayOrToggleTrack(track, album.tracks) },
                                onToggleFavorite = { onToggleFavorite(track) }
                            )
                        }
                    }
                }
            }
        }

        is LibraryDetailTarget.ArtistDetail -> {
            val artist = remember(artists, target.name) {
                val key = LibraryGroupingEngine.normalizeArtistKey(target.name)
                artists.firstOrNull { LibraryGroupingEngine.normalizeArtistKey(it.name) == key }
            }
            if (artist == null) {
                EmptyDetailFallback("Artist unavailable", onDismiss, contentModifier)
                return
            }
            val artistAlbums = remember(albums, artist.name) {
                val targetKey = LibraryGroupingEngine.normalizeArtistKey(artist.name)
                albums.filter { alb ->
                    LibraryGroupingEngine.normalizeArtistKey(alb.artist) == targetKey ||
                        alb.tracks.any { LibraryGroupingEngine.normalizeArtistKey(it.artist) == targetKey }
                }
            }

            Column(modifier = contentModifier.testTag("artist_detail_sheet")) {
                DetailHeaderRow(
                    artworkKey = artist.artworkKey,
                    title = artist.name,
                    subtitle = "${pluralStringResource(R.plurals.library_album_count, artistAlbums.size, artistAlbums.size)} • ${pluralStringResource(R.plurals.library_song_count, artist.tracks.size, artist.tracks.size)}",
                    onDismiss = onDismiss
                )
                Spacer(Modifier.height(12.dp))
                CollectionActionButtonsRow(
                    hasTracks = artist.tracks.isNotEmpty(),
                    onPlay = { onPlayQueue(artist.tracks, 0) },
                    onShuffle = { onPlayQueue(artist.tracks.shuffled(), 0) },
                    onAddToQueue = { onAddTracksToQueue(artist.tracks) },
                    onAddToPlaylist = { onPickPlaylistForTracks(artist.tracks) },
                    secondaryLabel = "Artist Radio",
                    secondaryIcon = Icons.Filled.Radio,
                    onSecondaryAction = { onPlayQueue(artist.tracks.shuffled(), 0) }
                )

                if (artistAlbums.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Albums", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(artistAlbums.distinctBy { "${it.name}_${it.artist}" }, key = { "${it.name}_${it.artist}" }) { alb ->
                            Surface(
                                shape = VelvetShapes.artworkSmall,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .width(126.dp)
                                    .clip(VelvetShapes.artworkSmall)
                                    .clickable { onNavigateTarget(LibraryDetailTarget.AlbumDetail(alb.name, alb.artist)) }
                            ) {
                                Column(modifier = Modifier.padding(8.dp)) {
                                    AlbumArtwork(alb.artworkKey, alb.name, Modifier.fillMaxWidth().height(92.dp), VelvetShapes.artworkTiny, targetSizePx = 200)
                                    Spacer(Modifier.height(6.dp))
                                    Text(alb.name, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${alb.tracks.size} songs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Songs", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.fillMaxWidth().height(250.dp)
                ) {
                    itemsIndexed(
                        items = artist.tracks,
                        key = { idx, t -> "${t.id}_$idx" },
                        contentType = { _, _ -> "detail_track_row" }
                    ) { _, track ->
                        val isCurrent = track.id == playbackState.currentTrack?.id
                        TrackRowItem(
                            track = track,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && playbackState.isPlaying,
                            onClick = { onPlayOrToggleTrack(track, artist.tracks) },
                            onToggleFavorite = { onToggleFavorite(track) }
                        )
                    }
                }
            }
        }

        is LibraryDetailTarget.PlaylistDetail -> {
            val playlist = playlists.firstOrNull { it.playlist.id == target.playlistId }
            if (playlist == null) {
                EmptyDetailFallback("Playlist removed", onDismiss, contentModifier)
                return
            }
            val playableTracks = remember(playlist.entries) { playlist.entries.mapNotNull { it.track } }
            val totalMs = remember(playableTracks) { playableTracks.sumOf { it.durationMs } }
            val durationLabel = remember(totalMs) { formatDuration(totalMs) }
            var menuOpen by remember { mutableStateOf(false) }

            Column(modifier = contentModifier.testTag("playlist_detail_sheet")) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        PlaylistCoverCollage(playlist, Modifier.size(56.dp), VelvetShapes.artworkSmall)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(playlist.playlist.name, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${pluralStringResource(R.plurals.library_song_count, playlist.entries.size, playlist.entries.size)} • $durationLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Playlist actions")
                        }
                        VelvetDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { menuOpen = false; onRenamePlaylist(playlist) })
                            DropdownMenuItem(text = { Text("Duplicate") }, leadingIcon = { Icon(Icons.Filled.ContentCopy, null) }, onClick = { menuOpen = false; onDuplicatePlaylist(playlist) })
                            DropdownMenuItem(text = { Text("Export M3U8") }, leadingIcon = { Icon(Icons.Filled.FileDownload, null) }, onClick = { menuOpen = false; onExportPlaylist(playlist) })
                            DropdownMenuItem(text = { Text("Share Mixtape") }, leadingIcon = { Icon(Icons.Filled.Share, null) }, onClick = { menuOpen = false; onShareMixtape(playlist) })
                            HorizontalDivider()
                            DropdownMenuItem(text = { Text("Delete Playlist") }, leadingIcon = { Icon(Icons.Filled.Delete, null) }, onClick = { menuOpen = false; onRequestDeletePlaylist(playlist) })
                        }
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close playlist") }
                }

                Spacer(Modifier.height(12.dp))
                CollectionActionButtonsRow(
                    hasTracks = playableTracks.isNotEmpty(),
                    onPlay = { onPlayQueue(playableTracks, 0) },
                    onShuffle = { onPlayQueue(playableTracks.shuffled(), 0) },
                    onAddToQueue = { onAddTracksToQueue(playableTracks) },
                    onAddToPlaylist = null
                )
                Spacer(Modifier.height(12.dp))
                if (playlist.entries.isEmpty()) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(160.dp)) {
                        Text("This playlist has no songs yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth().height(340.dp)
                    ) {
                        itemsIndexed(playlist.entries, key = { idx, e -> "${e.entry.id}_$idx" }) { idx, entry ->
                            val matched = entry.track
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(VelvetShapes.artworkSmall)
                                    .clickable(enabled = matched != null) {
                                        if (matched != null) onPlayOrToggleTrack(matched, playableTracks)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                Text("${idx + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(matched?.title ?: entry.entry.externalTitle, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(matched?.artist ?: entry.entry.externalArtist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(
                                    onClick = { onMovePlaylistEntry(playlist.playlist.id, idx, idx - 1) },
                                    enabled = idx > 0,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onMovePlaylistEntry(playlist.playlist.id, idx, idx + 1) },
                                    enabled = idx < playlist.entries.lastIndex,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onRemovePlaylistEntry(entry.entry.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove from playlist", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        is LibraryDetailTarget.SmartPlaylistDetail -> {
            val sp = smartPlaylists.firstOrNull { it.definition.id == target.smartPlaylistId }
            if (sp == null) {
                EmptyDetailFallback("Smart playlist unavailable", onDismiss, contentModifier)
                return
            }
            SimpleTrackCollectionDetail(
                title = sp.definition.name,
                subtitle = "${sp.definition.description} • ${sp.tracks.size} songs",
                artworkKey = sp.tracks.firstOrNull { it.artworkKey.isNotBlank() }?.artworkKey.orEmpty(),
                tracks = sp.tracks,
                playbackState = playbackState,
                onDismiss = onDismiss,
                onPlayQueue = onPlayQueue,
                onPlayOrToggleTrack = onPlayOrToggleTrack,
                onToggleFavorite = onToggleFavorite,
                onAddTracksToQueue = onAddTracksToQueue,
                onPickPlaylistForTracks = onPickPlaylistForTracks,
                modifier = contentModifier
            )
        }

        is LibraryDetailTarget.GenreDetail -> {
            val genre = genres.firstOrNull { it.name.equals(target.name, ignoreCase = true) }
            if (genre == null) {
                EmptyDetailFallback("Genre unavailable", onDismiss, contentModifier)
                return
            }
            val genreDurationLabel = remember(genre.tracks) {
                formatDuration(genre.tracks.sumOf { it.durationMs })
            }
            SimpleTrackCollectionDetail(
                title = genre.name,
                subtitle = "${pluralStringResource(R.plurals.library_song_count, genre.tracks.size, genre.tracks.size)} • $genreDurationLabel",
                artworkKey = genre.artworkKey,
                tracks = genre.tracks,
                playbackState = playbackState,
                onDismiss = onDismiss,
                onPlayQueue = onPlayQueue,
                onPlayOrToggleTrack = onPlayOrToggleTrack,
                onToggleFavorite = onToggleFavorite,
                onAddTracksToQueue = onAddTracksToQueue,
                onPickPlaylistForTracks = onPickPlaylistForTracks,
                modifier = contentModifier
            )
        }

        is LibraryDetailTarget.FolderDetail -> {
            val folder = folders.firstOrNull { it.path == target.path }
            if (folder == null) {
                EmptyDetailFallback("Folder unavailable", onDismiss, contentModifier)
                return
            }
            val origin = LibraryGroupingEngine.folderStorageOriginLabel(folder)
            SimpleTrackCollectionDetail(
                title = folder.displayName,
                subtitle = "$origin • ${folder.path} • ${folder.tracks.size} songs",
                artworkKey = folder.tracks.firstOrNull { it.artworkKey.isNotBlank() }?.artworkKey.orEmpty(),
                tracks = folder.tracks,
                playbackState = playbackState,
                onDismiss = onDismiss,
                onPlayQueue = onPlayQueue,
                onPlayOrToggleTrack = onPlayOrToggleTrack,
                onToggleFavorite = onToggleFavorite,
                onAddTracksToQueue = onAddTracksToQueue,
                onPickPlaylistForTracks = onPickPlaylistForTracks,
                modifier = contentModifier
            )
        }
    }
}

@Composable
private fun SimpleTrackCollectionDetail(
    title: String,
    subtitle: String,
    artworkKey: String,
    tracks: List<TrackEntity>,
    playbackState: PlayerPlaybackState,
    onDismiss: () -> Unit,
    onPlayQueue: (List<TrackEntity>, Int) -> Unit,
    onPlayOrToggleTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddTracksToQueue: (List<TrackEntity>) -> Unit,
    onPickPlaylistForTracks: (List<TrackEntity>) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        DetailHeaderRow(artworkKey, title, subtitle, onDismiss)
        Spacer(Modifier.height(12.dp))
        CollectionActionButtonsRow(
            hasTracks = tracks.isNotEmpty(),
            onPlay = { onPlayQueue(tracks, 0) },
            onShuffle = { onPlayQueue(tracks.shuffled(), 0) },
            onAddToQueue = { onAddTracksToQueue(tracks) },
            onAddToPlaylist = { onPickPlaylistForTracks(tracks) }
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.fillMaxWidth().height(340.dp)
        ) {
            itemsIndexed(
                items = tracks,
                key = { idx, t -> "${t.id}_$idx" },
                contentType = { _, _ -> "detail_track_row" }
            ) { _, track ->
                val isCurrent = track.id == playbackState.currentTrack?.id
                TrackRowItem(
                    track = track,
                    isCurrent = isCurrent,
                    isPlaying = isCurrent && playbackState.isPlaying,
                    onClick = { onPlayOrToggleTrack(track, tracks) },
                    onToggleFavorite = { onToggleFavorite(track) }
                )
            }
        }
    }
}

@Composable
private fun DetailHeaderRow(
    artworkKey: String,
    title: String,
    subtitle: String,
    onDismiss: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            AlbumArtwork(artworkKey, title, Modifier.size(56.dp), VelvetShapes.artworkSmall, targetSizePx = 160)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
            Icon(Icons.Filled.Close, contentDescription = "Close detail")
        }
    }
}

@Composable
private fun CollectionActionButtonsRow(
    hasTracks: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: (() -> Unit)?,
    secondaryLabel: String? = null,
    secondaryIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onSecondaryAction: (() -> Unit)? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            VelvetSplitButton(
                label = "Play",
                leadingIcon = Icons.Filled.PlayArrow,
                onPrimaryClick = { if (hasTracks) onPlay() },
                primaryTestTag = "detail_play_split_primary",
                menuTestTag = "detail_play_split_menu",
                modifier = Modifier.weight(1f)
            ) { dismiss ->
                DropdownMenuItem(
                    text = { Text("Shuffle Play") },
                    leadingIcon = { Icon(Icons.Filled.Shuffle, contentDescription = null) },
                    enabled = hasTracks,
                    onClick = {
                        dismiss()
                        onShuffle()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Add to Queue") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                    enabled = hasTracks,
                    onClick = {
                        dismiss()
                        onAddToQueue()
                    }
                )
                if (onAddToPlaylist != null) {
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                        enabled = hasTracks,
                        onClick = {
                            dismiss()
                            onAddToPlaylist()
                        }
                    )
                }
            }
            VelvetExpressiveTonalButton(
                onClick = onShuffle,
                enabled = hasTracks,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Shuffle", maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            VelvetExpressiveTonalButton(
                onClick = onAddToQueue,
                enabled = hasTracks,
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
            ) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Queue", maxLines = 1)
            }
            if (onAddToPlaylist != null) {
                VelvetExpressiveTonalButton(
                    onClick = onAddToPlaylist,
                    enabled = hasTracks,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Playlist", maxLines = 1)
                }
            }
            if (secondaryLabel != null && secondaryIcon != null && onSecondaryAction != null) {
                VelvetExpressiveTonalButton(
                    onClick = onSecondaryAction,
                    enabled = hasTracks,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                ) {
                    Icon(secondaryIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun EmptyDetailFallback(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier.padding(vertical = 24.dp)) {
        Text(message, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onDismiss) { Text("Close") }
    }
}
