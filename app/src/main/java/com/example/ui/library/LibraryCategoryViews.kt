package com.example.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.example.ui.components.VelvetDropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.FolderSummary
import com.example.data.model.GenreSummary
import com.example.data.model.LibraryFilterTab
import com.example.data.model.LibrarySortOption
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.PlaylistWithItems
import com.example.data.model.SmartPlaylistResolved
import com.example.domain.AudioQualityTier
import com.example.library.AlbumSortOption
import com.example.library.ArtistSortOption
import com.example.library.CollectionLayoutMode
import com.example.library.FolderSortOption
import com.example.library.GenreSortOption
import com.example.library.LibraryDetailTarget
import com.example.library.LibraryGroupingEngine
import com.example.library.LibrarySearchResults
import com.example.library.PlaylistSortOption
import com.example.library.SongFilterState
import com.example.library.SongsLayoutMode
import com.example.ui.theme.VelvetShapes
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.AlbumCard
import com.example.ui.components.ArtistCard
import com.example.ui.components.LosslessSpecText
import com.example.ui.components.MusicFilterChips
import com.example.ui.components.VelvetFilterChipOption
import com.example.ui.components.formatDuration

fun LazyListScope.songsCategoryItems(
    songs: List<TrackEntity>,
    filterState: SongFilterState,
    layoutMode: SongsLayoutMode,
    playbackState: PlayerPlaybackState,
    selectionMode: Boolean,
    selectedIds: Set<String>,
    endPadding: Dp = 0.dp,
    onUpdateFilter: (SongFilterState) -> Unit,
    onClearFilters: () -> Unit,
    onPlayAll: (List<TrackEntity>, Boolean) -> Unit,
    onSongClick: (TrackEntity) -> Unit,
    onSongLongClick: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onOpenDetails: (TrackEntity) -> Unit,
    onOpenTagEditor: (TrackEntity) -> Unit,
    onToggleOfflineReady: (TrackEntity) -> Unit,
    onOpenLyricCardStudio: (TrackEntity) -> Unit,
    onRequestRemoveTrack: (TrackEntity) -> Unit
) {
    item(key = "songs_filter_chips", contentType = "filter_chips") {
        val filterChipOptions = remember(filterState) {
            listOf(
                VelvetFilterChipOption("favorites", "Favourites", filterState.favoritesOnly, "filter_favorites_chip"),
                VelvetFilterChipOption("recent", "Recently Added", filterState.recentlyAddedOnly, "filter_recent_chip"),
                VelvetFilterChipOption("hi_res", "Hi-Res", filterState.qualityTierFilter == AudioQualityTier.HI_RES_LOSSLESS, "filter_hi_res_chip"),
                VelvetFilterChipOption("lossless", "Lossless", filterState.losslessOnly, "filter_lossless_chip"),
                VelvetFilterChipOption("offline", "Offline", filterState.offlineOnly, "filter_offline_chip"),
                VelvetFilterChipOption("top_rated", "4–5★ & Liked", filterState.topRatedOnly, "filter_top_rated_chip")
            )
        }
        Box(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            MusicFilterChips(
                options = filterChipOptions,
                onToggle = { id ->
                    when (id) {
                        "favorites" -> onUpdateFilter(filterState.copy(favoritesOnly = !filterState.favoritesOnly))
                        "recent" -> onUpdateFilter(filterState.copy(recentlyAddedOnly = !filterState.recentlyAddedOnly))
                        "hi_res" -> onUpdateFilter(
                            filterState.copy(
                                qualityTierFilter = if (filterState.qualityTierFilter == AudioQualityTier.HI_RES_LOSSLESS) null else AudioQualityTier.HI_RES_LOSSLESS
                            )
                        )
                        "lossless" -> onUpdateFilter(filterState.copy(losslessOnly = !filterState.losslessOnly))
                        "offline" -> onUpdateFilter(filterState.copy(offlineOnly = !filterState.offlineOnly))
                        "top_rated" -> onUpdateFilter(filterState.copy(topRatedOnly = !filterState.topRatedOnly))
                    }
                },
                trailingContent = if (filterState.hasAnyFilter) {
                    {
                        TextButton(
                            onClick = onClearFilters,
                            modifier = Modifier.testTag("clear_song_filters_chip")
                        ) {
                            Text(stringResource(R.string.library_clear_filters))
                        }
                    }
                } else null
            )
        }
    }

    if (songs.isEmpty()) {
        item(key = "songs_empty_filtered", contentType = "empty_state") {
            LibraryEmptySectionState(
                title = "No songs match these filters",
                subtitle = "Clear or relax your active filters to see all indexed tracks.",
                actionLabel = if (filterState.hasAnyFilter) stringResource(R.string.library_clear_filters) else null,
                onAction = if (filterState.hasAnyFilter) onClearFilters else null
            )
        }
        return
    }

    if (!selectionMode) {
        item(key = "songs_quick_actions", contentType = "quick_actions") {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = endPadding, bottom = 6.dp)
            ) {
                Button(
                    onClick = { onPlayAll(songs, false) },
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("songs_play_all_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Play All")
                }
                FilledTonalButton(
                    onClick = { onPlayAll(songs, true) },
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("songs_shuffle_all_button")
                ) {
                    Icon(Icons.Filled.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }
        }
    }

    items(
        items = songs,
        key = { "song_${it.id}" },
        contentType = { "song_row" }
    ) { track ->
        val isCurrent = playbackState.currentTrack?.id == track.id
        SongListRow(
            track = track,
            isCurrent = isCurrent,
            isPlaying = isCurrent && playbackState.isPlaying,
            layoutMode = layoutMode,
            selectionMode = selectionMode,
            isSelected = track.id in selectedIds,
            onClick = { onSongClick(track) },
            onLongClick = { onSongLongClick(track) },
            onToggleFavorite = { onToggleFavorite(track) },
            onPlayNext = { onPlayNext(track) },
            onAddToQueue = { onAddToQueue(track) },
            onAddToPlaylist = { onAddToPlaylist(track) },
            onOpenDetails = { onOpenDetails(track) },
            onOpenTagEditor = { onOpenTagEditor(track) },
            onToggleOfflineReady = { onToggleOfflineReady(track) },
            onOpenLyricCardStudio = { onOpenLyricCardStudio(track) },
            onRequestRemoveFromLibrary = { onRequestRemoveTrack(track) },
            modifier = Modifier.padding(end = endPadding, bottom = 2.dp)
        )
    }
}

@Composable
fun SongsCategoryPane(
    songs: List<TrackEntity>,
    filterState: SongFilterState,
    layoutMode: SongsLayoutMode,
    playbackState: PlayerPlaybackState,
    selectionMode: Boolean,
    selectedIds: Set<String>,
    extraBottomPadding: Dp,
    onUpdateFilter: (SongFilterState) -> Unit,
    onClearFilters: () -> Unit,
    onPlayAll: (List<TrackEntity>, Boolean) -> Unit,
    onSongClick: (TrackEntity) -> Unit,
    onSongLongClick: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onOpenDetails: (TrackEntity) -> Unit,
    onOpenTagEditor: (TrackEntity) -> Unit,
    onToggleOfflineReady: (TrackEntity) -> Unit,
    onOpenLyricCardStudio: (TrackEntity) -> Unit,
    onRequestRemoveTrack: (TrackEntity) -> Unit,
    modifier: Modifier = Modifier,
    sortOption: LibrarySortOption = LibrarySortOption.ADDED_DESC
) {
    val uniqueSongs = remember(songs) { songs.distinctBy { it.id } }
    val listState = rememberLazyListState()
    val showQuickActions = !selectionMode && uniqueSongs.isNotEmpty()
    val isAlphaSorted = sortOption == LibrarySortOption.TITLE_ASC ||
        sortOption == LibrarySortOption.ARTIST_ASC ||
        sortOption == LibrarySortOption.ALBUM_ASC
    val alphaIndex = remember(songs, sortOption, showQuickActions) {
        if (!isAlphaSorted || songs.size < 8) {
            AlphabetIndexData(emptyList(), emptyMap())
        } else {
            val labels = when (sortOption) {
                LibrarySortOption.ARTIST_ASC -> songs.map { it.artist }
                LibrarySortOption.ALBUM_ASC -> songs.map { it.album }
                else -> songs.map { it.title }
            }
            buildAlphabetIndex(labels, itemIndexOffset = if (showQuickActions) 2 else 1)
        }
    }
    val showScroller = alphaIndex.sections.size >= 2

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 16.dp + extraBottomPadding),
            modifier = Modifier.fillMaxSize()
        ) {
            songsCategoryItems(
                songs = uniqueSongs,
                filterState = filterState,
                layoutMode = layoutMode,
                playbackState = playbackState,
                selectionMode = selectionMode,
                selectedIds = selectedIds,
                endPadding = if (showScroller) 30.dp else 0.dp,
                onUpdateFilter = onUpdateFilter,
                onClearFilters = onClearFilters,
                onPlayAll = onPlayAll,
                onSongClick = onSongClick,
                onSongLongClick = onSongLongClick,
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylist = onAddToPlaylist,
                onOpenDetails = onOpenDetails,
                onOpenTagEditor = onOpenTagEditor,
                onToggleOfflineReady = onToggleOfflineReady,
                onOpenLyricCardStudio = onOpenLyricCardStudio,
                onRequestRemoveTrack = onRequestRemoveTrack
            )
        }
        if (showScroller) {
            AlphabetFastScroller(
                indexData = alphaIndex,
                listState = listState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(bottom = 12.dp + extraBottomPadding)
            )
        }
    }
}

fun LazyListScope.albumsCategoryItems(
    albums: List<AlbumSummary>,
    albumRows: List<List<AlbumSummary>>,
    gridColumns: Int,
    layoutMode: CollectionLayoutMode,
    endPadding: Dp = 0.dp,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onPlayAlbum: (AlbumSummary) -> Unit
) {
    if (albums.isEmpty()) {
        item(key = "albums_empty", contentType = "empty_state") {
            LibraryEmptySectionState(
                title = "No albums indexed yet",
                subtitle = "Add audio files with album tags or scan device storage."
            )
        }
        return
    }

    if (layoutMode == CollectionLayoutMode.GRID) {
        itemsIndexed(
            items = albumRows,
            key = { idx, row -> "album_row_${idx}_${row.first().name}_${row.first().artist}_${row.size}" },
            contentType = { _, _ -> "album_grid_row" }
        ) { _, rowAlbums ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = endPadding, bottom = 12.dp)
            ) {
                rowAlbums.forEach { album ->
                    val rateText = if (album.highestSampleRateHz > 0) " • ${album.highestSampleRateHz / 1000} kHz" else ""
                    AlbumCard(
                        album = album,
                        isGrid = true,
                        metaSummary = "${album.tracks.size} tracks$rateText",
                        onOpen = { onOpenAlbum(album) },
                        onPlay = { onPlayAlbum(album) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("album_card_${album.name}")
                    )
                }
                val emptySlots = (gridColumns - rowAlbums.size).coerceAtLeast(0)
                repeat(emptySlots) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    } else {
        items(
            items = albums,
            key = { "album_list_${it.name}_${it.artist}" },
            contentType = { "album_list_row" }
        ) { album ->
            val yearSuffix = if (album.releaseYear > 0) " • ${album.releaseYear}" else ""
            AlbumCard(
                album = album,
                isGrid = false,
                metaSummary = "${album.artist}$yearSuffix • ${album.tracks.size} songs",
                onOpen = { onOpenAlbum(album) },
                onPlay = { onPlayAlbum(album) },
                modifier = Modifier
                    .padding(end = endPadding, bottom = 6.dp)
                    .testTag("album_row_${album.name}")
            )
        }
    }
}

@Composable
fun AlbumsCategoryPane(
    albums: List<AlbumSummary>,
    layoutMode: CollectionLayoutMode,
    extraBottomPadding: Dp,
    onOpenAlbum: (AlbumSummary) -> Unit,
    onPlayAlbum: (AlbumSummary) -> Unit,
    modifier: Modifier = Modifier,
    sortOption: AlbumSortOption = AlbumSortOption.TITLE_ASC
) {
    val gridColumns = 2
    val albumRows = remember(albums, gridColumns) { albums.chunked(gridColumns) }
    val isAlphaSorted = sortOption == AlbumSortOption.TITLE_ASC || sortOption == AlbumSortOption.ARTIST_ASC
    val alphaIndex = remember(albums, sortOption, layoutMode) {
        if (!isAlphaSorted || albums.size < 8) {
            AlphabetIndexData(emptyList(), emptyMap())
        } else {
            val labels = if (sortOption == AlbumSortOption.ARTIST_ASC) albums.map { it.artist } else albums.map { it.name }
            if (layoutMode == CollectionLayoutMode.GRID) {
                buildAlphabetGridRowIndex(labels, columnCount = gridColumns)
            } else {
                buildAlphabetIndex(labels)
            }
        }
    }
    val showScroller = alphaIndex.sections.size >= 2
    val listState = rememberLazyListState()

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 16.dp + extraBottomPadding),
            modifier = Modifier.fillMaxSize()
        ) {
            albumsCategoryItems(
                albums = albums,
                albumRows = albumRows,
                gridColumns = gridColumns,
                layoutMode = layoutMode,
                endPadding = if (showScroller) 30.dp else 0.dp,
                onOpenAlbum = onOpenAlbum,
                onPlayAlbum = onPlayAlbum
            )
        }
        if (showScroller) {
            AlphabetFastScroller(
                indexData = alphaIndex,
                listState = listState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(bottom = 12.dp + extraBottomPadding)
            )
        }
    }
}

fun LazyListScope.artistsCategoryItems(
    artists: List<ArtistSummary>,
    endPadding: Dp = 0.dp,
    onOpenArtist: (ArtistSummary) -> Unit,
    onPlayArtist: (ArtistSummary) -> Unit
) {
    if (artists.isEmpty()) {
        item(key = "artists_empty", contentType = "empty_state") {
            LibraryEmptySectionState(
                title = "No artists indexed yet",
                subtitle = "Add audio files with artist metadata to browse by artist."
            )
        }
        return
    }
    items(
        items = artists,
        key = { "artist_${it.name}" },
        contentType = { "artist_row" }
    ) { artist ->
        val subtitle = "${pluralStringResource(R.plurals.library_album_count, artist.albumCount, artist.albumCount)} • ${pluralStringResource(R.plurals.library_song_count, artist.tracks.size, artist.tracks.size)}"
        ArtistCard(
            artist = artist,
            subtitle = subtitle,
            onOpen = { onOpenArtist(artist) },
            onPlay = { onPlayArtist(artist) },
            modifier = Modifier
                .padding(end = endPadding, bottom = 6.dp)
                .testTag("artist_row_${artist.name}")
        )
    }
}

@Composable
fun ArtistsCategoryPane(
    artists: List<ArtistSummary>,
    extraBottomPadding: Dp,
    onOpenArtist: (ArtistSummary) -> Unit,
    onPlayArtist: (ArtistSummary) -> Unit,
    modifier: Modifier = Modifier,
    sortOption: ArtistSortOption = ArtistSortOption.NAME_ASC
) {
    val listState = rememberLazyListState()
    val alphaIndex = remember(artists, sortOption) {
        if (sortOption != ArtistSortOption.NAME_ASC || artists.size < 8) {
            AlphabetIndexData(emptyList(), emptyMap())
        } else {
            buildAlphabetIndex(artists.map { it.name })
        }
    }
    val showScroller = alphaIndex.sections.size >= 2

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 16.dp + extraBottomPadding),
            modifier = Modifier.fillMaxSize()
        ) {
            artistsCategoryItems(
                artists = artists,
                endPadding = if (showScroller) 30.dp else 0.dp,
                onOpenArtist = onOpenArtist,
                onPlayArtist = onPlayArtist
            )
        }
        if (showScroller) {
            AlphabetFastScroller(
                indexData = alphaIndex,
                listState = listState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(bottom = 12.dp + extraBottomPadding)
            )
        }
    }
}

fun LazyListScope.playlistsCategoryItems(
    playlists: List<PlaylistWithItems>,
    visibleSmart: List<SmartPlaylistResolved>,
    onCreatePlaylist: () -> Unit,
    onCreateSmartPlaylist: () -> Unit,
    onOpenSmartPlaylist: (SmartPlaylistResolved) -> Unit,
    onDeleteSmartPlaylist: (String) -> Unit,
    onOpenPlaylist: (PlaylistWithItems) -> Unit,
    onPlayPlaylist: (PlaylistWithItems) -> Unit,
    onShufflePlaylist: (PlaylistWithItems) -> Unit,
    onAddPlaylistToQueue: (PlaylistWithItems) -> Unit,
    onRenamePlaylist: (PlaylistWithItems) -> Unit,
    onDuplicatePlaylist: (PlaylistWithItems) -> Unit,
    onExportPlaylist: (PlaylistWithItems) -> Unit,
    onShareMixtape: (PlaylistWithItems) -> Unit,
    onRequestDeletePlaylist: (PlaylistWithItems) -> Unit
) {
    item(key = "playlists_actions", contentType = "playlist_actions") {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            Button(
                onClick = onCreatePlaylist,
                shape = VelvetShapes.card,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("create_playlist_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.library_create_playlist), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
                onClick = onCreateSmartPlaylist,
                shape = VelvetShapes.card,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .testTag("create_smart_playlist_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Smart Rule", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    if (visibleSmart.isNotEmpty()) {
        item(key = "smart_playlists_header", contentType = "section_header") {
            Text(
                text = "Smart Playlists",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 10.dp)
            )
        }
        item(key = "smart_playlists_row", contentType = "smart_playlists_row") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(bottom = 10.dp)
            ) {
                items(visibleSmart, key = { it.definition.id }) { sp ->
                    Surface(
                        shape = VelvetShapes.card,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .width(184.dp)
                            .clip(VelvetShapes.card)
                            .clickable { onOpenSmartPlaylist(sp) }
                            .testTag("smart_playlist_${sp.definition.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                if (!sp.definition.isBuiltIn) {
                                    IconButton(
                                        onClick = { onDeleteSmartPlaylist(sp.definition.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete smart playlist", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(sp.definition.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                pluralStringResource(R.plurals.library_song_count, sp.tracks.size, sp.tracks.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    item(key = "user_playlists_header", contentType = "section_header") {
        Text(
            text = "Your Playlists",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 10.dp)
        )
    }

    if (playlists.isEmpty()) {
        item(key = "user_playlists_empty", contentType = "empty_state") {
            Text(
                text = "No custom playlists yet. Create one above or import .m3u / .pls / .xspf / .json from the + menu.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 12.dp)
            )
        }
    } else {
        items(
            items = playlists,
            key = { "playlist_${it.playlist.id}" },
            contentType = { "playlist_card" }
        ) { item ->
            val playlistStats = remember(item.entries) {
                var sum = 0L
                var hasPlayable = false
                for (entry in item.entries) {
                    val t = entry.track
                    if (t != null) {
                        hasPlayable = true
                        sum += t.durationMs
                    }
                }
                sum to hasPlayable
            }
            val durationLabel = remember(playlistStats.first) { formatDuration(playlistStats.first) }
            val hasPlayable = playlistStats.second
            var menuOpen by remember { mutableStateOf(false) }

            Surface(
                shape = VelvetShapes.card,
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(VelvetShapes.card)
                    .clickable { onOpenPlaylist(item) }
                    .testTag("playlist_card_${item.playlist.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(12.dp)
                ) {
                    PlaylistCoverCollage(
                        playlist = item,
                        modifier = Modifier.size(56.dp),
                        shape = VelvetShapes.artworkSmall
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.playlist.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = "${pluralStringResource(R.plurals.library_song_count, item.entries.size, item.entries.size)} • $durationLabel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = item.playlist.sourcePlatform,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = { onPlayPlaylist(item) },
                        enabled = hasPlayable,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = "Play ${item.playlist.name}")
                    }

                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "Playlist options")
                        }
                        VelvetDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Shuffle") },
                                leadingIcon = { Icon(Icons.Filled.Shuffle, contentDescription = null) },
                                onClick = { menuOpen = false; onShufflePlaylist(item) }
                            )
                            DropdownMenuItem(
                                text = { Text("Add to Queue") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                                onClick = { menuOpen = false; onAddPlaylistToQueue(item) }
                            )
                            DropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                                onClick = { menuOpen = false; onRenamePlaylist(item) }
                            )
                            DropdownMenuItem(
                                text = { Text("Duplicate") },
                                leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                onClick = { menuOpen = false; onDuplicatePlaylist(item) }
                            )
                            DropdownMenuItem(
                                text = { Text("Export M3U8") },
                                leadingIcon = { Icon(Icons.Filled.FileDownload, contentDescription = null) },
                                onClick = { menuOpen = false; onExportPlaylist(item) }
                            )
                            DropdownMenuItem(
                                text = { Text("Share Mixtape") },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = { menuOpen = false; onShareMixtape(item) }
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Delete Playlist") },
                                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) },
                                onClick = { menuOpen = false; onRequestDeletePlaylist(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistsCategoryPane(
    playlists: List<PlaylistWithItems>,
    smartPlaylists: List<SmartPlaylistResolved>,
    extraBottomPadding: Dp,
    onCreatePlaylist: () -> Unit,
    onCreateSmartPlaylist: () -> Unit,
    onOpenSmartPlaylist: (SmartPlaylistResolved) -> Unit,
    onDeleteSmartPlaylist: (String) -> Unit,
    onOpenPlaylist: (PlaylistWithItems) -> Unit,
    onPlayPlaylist: (PlaylistWithItems) -> Unit,
    onShufflePlaylist: (PlaylistWithItems) -> Unit,
    onAddPlaylistToQueue: (PlaylistWithItems) -> Unit,
    onRenamePlaylist: (PlaylistWithItems) -> Unit,
    onDuplicatePlaylist: (PlaylistWithItems) -> Unit,
    onExportPlaylist: (PlaylistWithItems) -> Unit,
    onShareMixtape: (PlaylistWithItems) -> Unit,
    onRequestDeletePlaylist: (PlaylistWithItems) -> Unit,
    modifier: Modifier = Modifier
) {
    val uniquePlaylists = remember(playlists) { playlists.distinctBy { it.playlist.id } }
    val visibleSmart = remember(smartPlaylists) {
        LibraryGroupingEngine.visibleSmartPlaylists(smartPlaylists).distinctBy { it.definition.id }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp + extraBottomPadding),
        modifier = modifier.fillMaxSize()
    ) {
        playlistsCategoryItems(
            playlists = uniquePlaylists,
            visibleSmart = visibleSmart,
            onCreatePlaylist = onCreatePlaylist,
            onCreateSmartPlaylist = onCreateSmartPlaylist,
            onOpenSmartPlaylist = onOpenSmartPlaylist,
            onDeleteSmartPlaylist = onDeleteSmartPlaylist,
            onOpenPlaylist = onOpenPlaylist,
            onPlayPlaylist = onPlayPlaylist,
            onShufflePlaylist = onShufflePlaylist,
            onAddPlaylistToQueue = onAddPlaylistToQueue,
            onRenamePlaylist = onRenamePlaylist,
            onDuplicatePlaylist = onDuplicatePlaylist,
            onExportPlaylist = onExportPlaylist,
            onShareMixtape = onShareMixtape,
            onRequestDeletePlaylist = onRequestDeletePlaylist
        )
    }
}

fun LazyListScope.genresCategoryItems(
    genres: List<GenreSummary>,
    genreRows: List<List<GenreSummary>>,
    gridColumns: Int,
    onOpenGenre: (GenreSummary) -> Unit
) {
    if (genres.isEmpty()) {
        item(key = "genres_empty", contentType = "empty_state") {
            LibraryEmptySectionState(
                title = "No genres indexed yet",
                subtitle = "Tracks with genre tags will appear grouped automatically here."
            )
        }
        return
    }
    itemsIndexed(
        items = genreRows,
        key = { idx, row -> "genre_row_${idx}_${row.first().name}_${row.size}" },
        contentType = { _, _ -> "genre_grid_row" }
    ) { _, rowGenres ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp)
        ) {
            rowGenres.forEach { genre ->
                Surface(
                    shape = VelvetShapes.card,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .clip(VelvetShapes.card)
                        .clickable { onOpenGenre(genre) }
                        .testTag("genre_card_${genre.name}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        AlbumArtwork(genre.artworkKey, genre.name, Modifier.size(44.dp), VelvetShapes.artworkSmall, targetSizePx = 128)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(genre.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                pluralStringResource(R.plurals.library_song_count, genre.tracks.size, genre.tracks.size),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            val emptySlots = (gridColumns - rowGenres.size).coerceAtLeast(0)
            repeat(emptySlots) {
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun GenresCategoryPane(
    genres: List<GenreSummary>,
    extraBottomPadding: Dp,
    onOpenGenre: (GenreSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColumns = 2
    val genreRows = remember(genres, gridColumns) { genres.chunked(gridColumns) }
    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp + extraBottomPadding),
        modifier = modifier.fillMaxSize()
    ) {
        genresCategoryItems(
            genres = genres,
            genreRows = genreRows,
            gridColumns = gridColumns,
            onOpenGenre = onOpenGenre
        )
    }
}

fun LazyListScope.foldersCategoryItems(
    folders: List<FolderSummary>,
    onOpenFolder: (FolderSummary) -> Unit,
    onPlayFolder: (FolderSummary) -> Unit
) {
    if (folders.isEmpty()) {
        item(key = "folders_empty", contentType = "empty_state") {
            LibraryEmptySectionState(
                title = "No folders indexed yet",
                subtitle = "Use + -> Pick Music Folder or Scan Device Audio to browse by storage folder."
            )
        }
        return
    }
    items(
        items = folders,
        key = { "folder_${it.path}" },
        contentType = { "folder_row" }
    ) { folder ->
        val origin = LibraryGroupingEngine.folderStorageOriginLabel(folder)
        Surface(
            shape = VelvetShapes.card,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .clip(VelvetShapes.card)
                .clickable { onOpenFolder(folder) }
                .testTag("folder_row_${folder.displayName}")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp)
            ) {
                Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(folder.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "$origin • ${pluralStringResource(R.plurals.library_song_count, folder.tracks.size, folder.tracks.size)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        folder.path,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { onPlayFolder(folder) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = "Play ${folder.displayName}")
                }
            }
        }
    }
}

@Composable
fun FoldersCategoryPane(
    folders: List<FolderSummary>,
    extraBottomPadding: Dp,
    onOpenFolder: (FolderSummary) -> Unit,
    onPlayFolder: (FolderSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp + extraBottomPadding),
        modifier = modifier.fillMaxSize()
    ) {
        foldersCategoryItems(
            folders = folders,
            onOpenFolder = onOpenFolder,
            onPlayFolder = onPlayFolder
        )
    }
}

fun LazyListScope.unifiedSearchResultItems(
    results: LibrarySearchResults,
    playbackState: PlayerPlaybackState,
    layoutMode: SongsLayoutMode,
    onClearSearch: () -> Unit,
    onPlaySong: (TrackEntity, List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onOpenDetails: (TrackEntity) -> Unit,
    onOpenTagEditor: (TrackEntity) -> Unit,
    onToggleOfflineReady: (TrackEntity) -> Unit,
    onOpenLyricCardStudio: (TrackEntity) -> Unit,
    onRequestRemoveTrack: (TrackEntity) -> Unit,
    onOpenTarget: (LibraryDetailTarget) -> Unit
) {
    if (results.totalMatches == 0) {
        item(key = "search_empty_state", contentType = "empty_state") {
            LibraryEmptySectionState(
                title = stringResource(R.string.library_no_search_results),
                subtitle = "No songs, albums, artists, playlists, or genres match \"${results.query}\".",
                actionLabel = stringResource(R.string.library_clear_search),
                onAction = onClearSearch,
                modifier = Modifier.testTag("library_search_empty_state")
            )
        }
        return
    }

    if (results.songs.isNotEmpty()) {
        item(key = "search_songs_hdr", contentType = "section_header") {
            Text(
                text = "Songs (${results.songs.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        items(results.songs.distinctBy { it.id }.take(25), key = { "search_song_${it.id}" }, contentType = { "song_row" }) { track ->
            val isCurrent = playbackState.currentTrack?.id == track.id
            SongListRow(
                track = track,
                isCurrent = isCurrent,
                isPlaying = isCurrent && playbackState.isPlaying,
                layoutMode = layoutMode,
                selectionMode = false,
                isSelected = false,
                onClick = { onPlaySong(track, results.songs) },
                onLongClick = {},
                onToggleFavorite = { onToggleFavorite(track) },
                onPlayNext = { onPlayNext(track) },
                onAddToQueue = { onAddToQueue(track) },
                onAddToPlaylist = { onAddToPlaylist(track) },
                onOpenDetails = { onOpenDetails(track) },
                onOpenTagEditor = { onOpenTagEditor(track) },
                onToggleOfflineReady = { onToggleOfflineReady(track) },
                onOpenLyricCardStudio = { onOpenLyricCardStudio(track) },
                onRequestRemoveFromLibrary = { onRequestRemoveTrack(track) },
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
    if (results.albums.isNotEmpty()) {
        item(key = "search_albums_hdr", contentType = "section_header") {
            Text(
                text = "Albums (${results.albums.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        items(results.albums.distinctBy { "${it.name}_${it.artist}" }.take(10), key = { "search_alb_${it.name}_${it.artist}" }, contentType = { "search_row" }) { alb ->
            Box(modifier = Modifier.padding(bottom = 8.dp)) {
                CompactSearchResultRow(
                    artworkKey = alb.artworkKey,
                    title = alb.name,
                    subtitle = "${alb.artist} • ${alb.tracks.size} songs",
                    onClick = { onOpenTarget(LibraryDetailTarget.AlbumDetail(alb.name, alb.artist)) }
                )
            }
        }
    }
    if (results.artists.isNotEmpty()) {
        item(key = "search_artists_hdr", contentType = "section_header") {
            Text(
                text = "Artists (${results.artists.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        items(results.artists.distinctBy { it.name }.take(10), key = { "search_art_${it.name}" }, contentType = { "search_row" }) { art ->
            Box(modifier = Modifier.padding(bottom = 8.dp)) {
                CompactSearchResultRow(
                    artworkKey = art.artworkKey,
                    title = art.name,
                    subtitle = "${art.albumCount} albums • ${art.tracks.size} songs",
                    onClick = { onOpenTarget(LibraryDetailTarget.ArtistDetail(art.name)) }
                )
            }
        }
    }
    if (results.playlists.isNotEmpty()) {
        item(key = "search_playlists_hdr", contentType = "section_header") {
            Text(
                text = "Playlists (${results.playlists.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        items(results.playlists.distinctBy { it.playlist.id }.take(10), key = { "search_pl_${it.playlist.id}" }, contentType = { "search_row" }) { pl ->
            Box(modifier = Modifier.padding(bottom = 8.dp)) {
                CompactSearchResultRow(
                    artworkKey = pl.entries.firstOrNull { it.track?.artworkKey?.isNotBlank() == true }?.track?.artworkKey.orEmpty(),
                    title = pl.playlist.name,
                    subtitle = "${pl.entries.size} songs • ${pl.playlist.sourcePlatform}",
                    onClick = { onOpenTarget(LibraryDetailTarget.PlaylistDetail(pl.playlist.id)) }
                )
            }
        }
    }
    if (results.genres.isNotEmpty()) {
        item(key = "search_genres_hdr", contentType = "section_header") {
            Text(
                text = "Genres (${results.genres.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        items(results.genres.distinctBy { it.name }.take(10), key = { "search_gen_${it.name}" }, contentType = { "search_row" }) { gen ->
            Box(modifier = Modifier.padding(bottom = 8.dp)) {
                CompactSearchResultRow(
                    artworkKey = gen.artworkKey,
                    title = gen.name,
                    subtitle = "${gen.tracks.size} songs",
                    onClick = { onOpenTarget(LibraryDetailTarget.GenreDetail(gen.name)) }
                )
            }
        }
    }
}

@Composable
fun UnifiedSearchResultsPane(
    results: LibrarySearchResults,
    playbackState: PlayerPlaybackState,
    layoutMode: SongsLayoutMode,
    extraBottomPadding: Dp,
    onClearSearch: () -> Unit,
    onPlaySong: (TrackEntity, List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onOpenDetails: (TrackEntity) -> Unit,
    onOpenTagEditor: (TrackEntity) -> Unit,
    onToggleOfflineReady: (TrackEntity) -> Unit,
    onOpenLyricCardStudio: (TrackEntity) -> Unit,
    onRequestRemoveTrack: (TrackEntity) -> Unit,
    onOpenTarget: (LibraryDetailTarget) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp + extraBottomPadding),
        modifier = modifier
            .fillMaxSize()
            .then(if (results.totalMatches > 0) Modifier.testTag("library_unified_search_results") else Modifier)
    ) {
        unifiedSearchResultItems(
            results = results,
            playbackState = playbackState,
            layoutMode = layoutMode,
            onClearSearch = onClearSearch,
            onPlaySong = onPlaySong,
            onToggleFavorite = onToggleFavorite,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onOpenDetails = onOpenDetails,
            onOpenTagEditor = onOpenTagEditor,
            onToggleOfflineReady = onToggleOfflineReady,
            onOpenLyricCardStudio = onOpenLyricCardStudio,
            onRequestRemoveTrack = onRequestRemoveTrack,
            onOpenTarget = onOpenTarget
        )
    }
}

@Composable
private fun CompactSearchResultRow(
    artworkKey: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = VelvetShapes.artworkSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .clip(VelvetShapes.artworkSmall)
            .clickable(onClick = onClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
            AlbumArtwork(artworkKey, title, Modifier.size(44.dp), VelvetShapes.artworkTiny, targetSizePx = 128)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun SongsFilterSheetContent(
    filter: SongFilterState,
    artists: List<ArtistSummary>,
    albums: List<AlbumSummary>,
    genres: List<GenreSummary>,
    folders: List<FolderSummary>,
    onApplyFilter: (SongFilterState) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    allTracks: List<TrackEntity> = emptyList()
) {
    val codecCounts = remember(allTracks) {
        allTracks
            .groupingBy { it.codec.trim().uppercase() }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
    }
    val uniqueGenres = remember(genres) { genres.distinctBy { it.name } }
    val uniqueArtists = remember(artists) { artists.distinctBy { it.name } }
    val uniqueAlbums = remember(albums) { albums.distinctBy { "${it.name}_${it.artist}" } }
    val uniqueFolders = remember(folders) { folders.distinctBy { it.path } }
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("songs_filter_sheet")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Filter Songs", style = MaterialTheme.typography.titleLarge)
            Row {
                if (filter.hasAnyFilter) {
                    TextButton(onClick = { onApplyFilter(SongFilterState()) }) { Text("Clear all") }
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close filters") }
            }
        }

        Text("Quality Tier", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(AudioQualityTier.entries, key = { it.name }) { tier ->
                val selected = filter.qualityTierFilter == tier
                FilterChip(
                    selected = selected,
                    onClick = { onApplyFilter(filter.copy(qualityTierFilter = if (selected) null else tier)) },
                    label = { Text(tier.shortLabel, maxLines = 1) },
                    modifier = Modifier.testTag("filter_tier_${tier.name.lowercase()}")
                )
            }
        }

        if (codecCounts.isNotEmpty()) {
            Text("Format / Codec", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(codecCounts, key = { it.key }) { (codec, count) ->
                    val selected = filter.codecFilter.equals(codec, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onApplyFilter(filter.copy(codecFilter = if (selected) null else codec)) },
                        label = { Text("$codec ($count)", maxLines = 1) },
                        modifier = Modifier.testTag("filter_codec_${codec.lowercase()}")
                    )
                }
            }
        }

        if (uniqueGenres.isNotEmpty()) {
            Text("Genre", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uniqueGenres, key = { it.name }) { gen ->
                    val selected = filter.genreFilter.equals(gen.name, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onApplyFilter(filter.copy(genreFilter = if (selected) null else gen.name)) },
                        label = { Text(gen.name, maxLines = 1) }
                    )
                }
            }
        }
        if (uniqueArtists.isNotEmpty()) {
            Text("Artist", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uniqueArtists, key = { it.name }) { art ->
                    val selected = filter.artistFilter.equals(art.name, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onApplyFilter(filter.copy(artistFilter = if (selected) null else art.name)) },
                        label = { Text(art.name, maxLines = 1) }
                    )
                }
            }
        }
        if (uniqueAlbums.isNotEmpty()) {
            Text("Album", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uniqueAlbums, key = { "${it.name}_${it.artist}" }) { alb ->
                    val selected = filter.albumFilter.equals(alb.name, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onApplyFilter(filter.copy(albumFilter = if (selected) null else alb.name)) },
                        label = { Text(alb.name, maxLines = 1) }
                    )
                }
            }
        }
        if (uniqueFolders.isNotEmpty()) {
            Text("Folder", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uniqueFolders, key = { it.path }) { folder ->
                    val selected = filter.folderFilter.equals(folder.path, ignoreCase = true)
                    FilterChip(
                        selected = selected,
                        onClick = { onApplyFilter(filter.copy(folderFilter = if (selected) null else folder.path)) },
                        label = { Text(folder.displayName, maxLines = 1) }
                    )
                }
            }
        }
        Button(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
        ) {
            Text("Done")
        }
    }
}

@Composable
fun LibrarySortSheetContent(
    activeTab: LibraryFilterTab,
    songSort: LibrarySortOption,
    songAsc: Boolean,
    albumSort: AlbumSortOption,
    albumAsc: Boolean,
    artistSort: ArtistSortOption,
    artistAsc: Boolean,
    playlistSort: PlaylistSortOption,
    playlistAsc: Boolean,
    genreSort: GenreSortOption,
    genreAsc: Boolean,
    folderSort: FolderSortOption,
    folderAsc: Boolean,
    onSelectSongSort: (LibrarySortOption, Boolean) -> Unit,
    onSelectAlbumSort: (AlbumSortOption, Boolean) -> Unit,
    onSelectArtistSort: (ArtistSortOption, Boolean) -> Unit,
    onSelectPlaylistSort: (PlaylistSortOption, Boolean) -> Unit,
    onSelectGenreSort: (GenreSortOption, Boolean) -> Unit,
    onSelectFolderSort: (FolderSortOption, Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentAscending = when (activeTab) {
        LibraryFilterTab.TRACKS -> songAsc
        LibraryFilterTab.ALBUMS -> albumAsc
        LibraryFilterTab.ARTISTS -> artistAsc
        LibraryFilterTab.PLAYLISTS -> playlistAsc
        LibraryFilterTab.GENRES -> genreAsc
        LibraryFilterTab.FOLDERS -> folderAsc
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("library_sort_sheet")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Sort ${activeTab.label}", style = MaterialTheme.typography.titleLarge)
            FilledTonalButton(
                onClick = {
                    val flipped = !currentAscending
                    when (activeTab) {
                        LibraryFilterTab.TRACKS -> onSelectSongSort(songSort, flipped)
                        LibraryFilterTab.ALBUMS -> onSelectAlbumSort(albumSort, flipped)
                        LibraryFilterTab.ARTISTS -> onSelectArtistSort(artistSort, flipped)
                        LibraryFilterTab.PLAYLISTS -> onSelectPlaylistSort(playlistSort, flipped)
                        LibraryFilterTab.GENRES -> onSelectGenreSort(genreSort, flipped)
                        LibraryFilterTab.FOLDERS -> onSelectFolderSort(folderSort, flipped)
                    }
                }
            ) {
                Icon(Icons.Filled.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (currentAscending) "Ascending" else "Descending")
            }
        }
        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

        when (activeTab) {
            LibraryFilterTab.TRACKS -> LibrarySortOption.entries.forEach { opt ->
                SortOptionRow(opt.label, opt == songSort) { onSelectSongSort(opt, songAsc); onDismiss() }
            }
            LibraryFilterTab.ALBUMS -> AlbumSortOption.entries.forEach { opt ->
                SortOptionRow(opt.label, opt == albumSort) { onSelectAlbumSort(opt, albumAsc); onDismiss() }
            }
            LibraryFilterTab.ARTISTS -> ArtistSortOption.entries.forEach { opt ->
                SortOptionRow(opt.label, opt == artistSort) { onSelectArtistSort(opt, artistAsc); onDismiss() }
            }
            LibraryFilterTab.PLAYLISTS -> PlaylistSortOption.entries.forEach { opt ->
                SortOptionRow(opt.label, opt == playlistSort) { onSelectPlaylistSort(opt, playlistAsc); onDismiss() }
            }
            LibraryFilterTab.GENRES -> GenreSortOption.entries.forEach { opt ->
                SortOptionRow(opt.label, opt == genreSort) { onSelectGenreSort(opt, genreAsc); onDismiss() }
            }
            LibraryFilterTab.FOLDERS -> FolderSortOption.entries.forEach { opt ->
                SortOptionRow(opt.label, opt == folderSort) { onSelectFolderSort(opt, folderAsc); onDismiss() }
            }
        }
    }
}

@Composable
private fun SortOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(VelvetShapes.artworkSmall)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp)
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun BatchPlaylistPickerDialog(
    tracksCount: Int,
    playlists: List<PlaylistWithItems>,
    onSelectPlaylist: (PlaylistWithItems) -> Unit,
    onCreateNewPlaylist: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text(if (tracksCount == 1) "Add to Playlist" else "Add $tracksCount Songs to Playlist") },
        text = {
            if (playlists.isEmpty()) {
                Text("No custom playlists yet. Create one first to add songs.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    playlists.forEach { pl ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(VelvetShapes.artworkSmall)
                                .clickable { onSelectPlaylist(pl) }
                                .padding(12.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
                            Spacer(Modifier.width(10.dp))
                            Text(pl.playlist.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCreateNewPlaylist) { Text("New Playlist") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun ConfirmDeletePlaylistDialog(
    playlistName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("Delete \"$playlistName\"?") },
        text = { Text("This deletes the playlist from VelvetWave. Audio files stored on your device remain untouched.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text("Delete") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ConfirmRemoveTracksDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text(if (count == 1) "Remove song from library?" else "Remove $count songs from library?") },
        text = { Text("Removes the selected entries from VelvetWave's index only. Your actual audio files on device storage will NOT be deleted.") },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text("Remove") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
