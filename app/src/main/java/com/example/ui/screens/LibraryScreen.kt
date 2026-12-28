package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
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
import com.example.domain.AudioCodecCatalog
import com.example.domain.DeviceMusicScanner
import com.example.library.AlbumSortOption
import com.example.library.ArtistSortOption
import com.example.library.CollectionLayoutMode
import com.example.library.FolderSortOption
import com.example.library.GenreSortOption
import com.example.library.LibraryDetailTarget
import com.example.library.LibraryGroupingEngine
import com.example.library.LibraryWidthBand
import com.example.library.PlaylistSortOption
import com.example.library.SongFilterState
import com.example.library.SongsLayoutMode
import com.example.settings.UserSettings
import com.example.ui.library.AlphabetFastScroller
import com.example.ui.library.AlphabetIndexData
import com.example.ui.library.BatchPlaylistPickerDialog
import com.example.ui.library.ConfirmDeletePlaylistDialog
import com.example.ui.library.ConfirmRemoveTracksDialog
import com.example.ui.library.LibraryCategoryRail
import com.example.ui.library.LibraryCategoryTabBar
import com.example.ui.library.LibraryContentHeader
import com.example.ui.library.LibraryDetailSheetContent
import com.example.ui.library.LibraryEmptyLibraryState
import com.example.ui.library.LibraryMultiSelectTopBar
import com.example.ui.library.LibraryScanningBanner
import com.example.ui.library.LibrarySortSheetContent
import com.example.ui.library.LibraryTopAppHeader
import com.example.ui.library.LibraryUnifiedSearchField
import com.example.ui.library.SongsFilterSheetContent
import com.example.ui.library.TrackTechnicalDetailsSheet
import com.example.ui.library.albumsCategoryItems
import com.example.ui.library.artistsCategoryItems
import com.example.ui.library.buildAlphabetGridRowIndex
import com.example.ui.library.buildAlphabetIndex
import com.example.ui.library.foldersCategoryItems
import com.example.ui.library.genresCategoryItems
import com.example.ui.library.playlistsCategoryItems
import com.example.ui.library.songsCategoryItems
import com.example.ui.components.VelvetFabMenu
import com.example.ui.components.VelvetFabMenuAction
import com.example.ui.library.unifiedSearchResultItems
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetTextFieldColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    tracks: List<TrackEntity>,
    albums: List<AlbumSummary>,
    artists: List<ArtistSummary> = emptyList(),
    genres: List<GenreSummary> = emptyList(),
    folders: List<FolderSummary> = emptyList(),
    playlists: List<PlaylistWithItems>,
    smartPlaylists: List<SmartPlaylistResolved> = emptyList(),
    playbackState: PlayerPlaybackState,
    sortOption: LibrarySortOption = LibrarySortOption.ADDED_DESC,
    sortAscending: Boolean = false,
    recentSearches: List<String> = emptyList(),
    hasAudioPermission: Boolean,
    isScanning: Boolean = false,
    userSettings: UserSettings = UserSettings(),
    onRequestAudioPermission: (Boolean) -> Unit,
    onScanDeviceAudio: () -> Unit,
    onImportSafFolder: (Uri) -> Unit,
    onPlayQueue: (List<TrackEntity>, Int) -> Unit,
    onPlayOrToggleTrack: (TrackEntity, List<TrackEntity>) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onToggleOfflineReady: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit = {},
    onAddTracksToQueue: (List<TrackEntity>) -> Unit = { list -> list.forEach(onAddToQueue) },
    onPlayTracksNext: (List<TrackEntity>) -> Unit = { list -> list.asReversed().forEach(onPlayNext) },
    onOpenTagEditor: (TrackEntity) -> Unit = {},
    onOpenCollectionDetail: (String, String, String, List<TrackEntity>) -> Unit = { _, _, _, q ->
        if (q.isNotEmpty()) onPlayQueue(q, 0)
    },
    onImportAudioUris: (List<Uri>) -> Unit,
    onImportPlaylistUri: (Uri) -> Unit,
    onExportPlaylistM3u: (PlaylistWithItems, Uri) -> Unit,
    onCreatePlaylist: (String, TrackEntity?) -> Unit,
    onDuplicatePlaylist: (PlaylistWithItems) -> Unit = {},
    onRenamePlaylist: (String, String) -> Unit = { _, _ -> },
    onRemovePlaylistEntry: (Long) -> Unit = {},
    onMovePlaylistEntry: (String, Int, Int) -> Unit = { _, _, _ -> },
    onAddTrackToPlaylist: (PlaylistWithItems, TrackEntity) -> Unit,
    onAddTracksToPlaylist: (PlaylistWithItems, List<TrackEntity>) -> Unit = { pl, list ->
        list.forEach { onAddTrackToPlaylist(pl, it) }
    },
    onDeletePlaylist: (String) -> Unit,
    onCreateSmartPlaylist: (String, String, String, Boolean, Int, Int) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteSmartPlaylist: (String) -> Unit = {},
    onSetTracksFavorite: (List<TrackEntity>, Boolean) -> Unit = { list, _ -> list.forEach(onToggleFavorite) },
    onRemoveTracksFromLibrary: (List<String>) -> Unit = {},
    onSetLibrarySort: (LibrarySortOption, Boolean) -> Unit = { _, _ -> },
    onSetLastLibraryCategory: (LibraryFilterTab) -> Unit = {},
    onSetSongsLayoutMode: (SongsLayoutMode) -> Unit = {},
    onSetAlbumsLayoutMode: (CollectionLayoutMode) -> Unit = {},
    onSetAlbumSort: (AlbumSortOption, Boolean) -> Unit = { _, _ -> },
    onSetArtistSort: (ArtistSortOption, Boolean) -> Unit = { _, _ -> },
    onSetPlaylistSort: (PlaylistSortOption, Boolean) -> Unit = { _, _ -> },
    onSetGenreSort: (GenreSortOption, Boolean) -> Unit = { _, _ -> },
    onSetFolderSort: (FolderSortOption, Boolean) -> Unit = { _, _ -> },
    onRecordRecentSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onOpenLyricCardStudio: (TrackEntity) -> Unit,
    onShareMixtape: (PlaylistWithItems) -> Unit,
    extraBottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    var activeTab by remember {
        mutableStateOf(
            runCatching { LibraryFilterTab.valueOf(userSettings.lastLibraryCategoryName) }
                .getOrDefault(LibraryFilterTab.TRACKS)
        )
    }
    var songsLayoutMode by remember {
        mutableStateOf(
            runCatching { SongsLayoutMode.valueOf(userSettings.songsLayoutModeName) }
                .getOrDefault(SongsLayoutMode.LIST)
        )
    }
    var albumsLayoutMode by remember {
        mutableStateOf(
            runCatching { CollectionLayoutMode.valueOf(userSettings.albumsLayoutModeName) }
                .getOrDefault(CollectionLayoutMode.GRID)
        )
    }

    LaunchedEffect(userSettings.songsLayoutModeName) {
        songsLayoutMode = runCatching { SongsLayoutMode.valueOf(userSettings.songsLayoutModeName) }
            .getOrDefault(songsLayoutMode)
    }
    LaunchedEffect(userSettings.albumsLayoutModeName) {
        albumsLayoutMode = runCatching { CollectionLayoutMode.valueOf(userSettings.albumsLayoutModeName) }
            .getOrDefault(albumsLayoutMode)
    }

    var rawSearchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    LaunchedEffect(rawSearchQuery) {
        if (rawSearchQuery.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(180L)
            debouncedQuery = rawSearchQuery
        }
    }

    var songFilter by remember { mutableStateOf(SongFilterState()) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedTrackIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var activeDetailTarget by remember { mutableStateOf<LibraryDetailTarget?>(null) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var trackForDetails by remember { mutableStateOf<TrackEntity?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var pendingPlaylistCreateTracks by remember { mutableStateOf<List<TrackEntity>>(emptyList()) }
    var showSmartPlaylistDialog by remember { mutableStateOf(false) }
    var renamingPlaylist by remember { mutableStateOf<PlaylistWithItems?>(null) }
    var deletingPlaylist by remember { mutableStateOf<PlaylistWithItems?>(null) }
    var tracksForPlaylistPicker by remember { mutableStateOf<List<TrackEntity>>(emptyList()) }
    var tracksPendingRemoval by remember { mutableStateOf<List<TrackEntity>>(emptyList()) }
    var pendingPlaylistExport by remember { mutableStateOf<PlaylistWithItems?>(null) }
    var fabMenuExpanded by remember { mutableStateOf(false) }

    BackHandler(enabled = fabMenuExpanded) {
        fabMenuExpanded = false
    }

    val albumSort = remember(userSettings.albumSortOptionName) {
        runCatching { AlbumSortOption.valueOf(userSettings.albumSortOptionName) }.getOrDefault(AlbumSortOption.TITLE_ASC)
    }
    val artistSort = remember(userSettings.artistSortOptionName) {
        runCatching { ArtistSortOption.valueOf(userSettings.artistSortOptionName) }.getOrDefault(ArtistSortOption.NAME_ASC)
    }
    val playlistSort = remember(userSettings.playlistSortOptionName) {
        runCatching { PlaylistSortOption.valueOf(userSettings.playlistSortOptionName) }.getOrDefault(PlaylistSortOption.CREATED_DESC)
    }
    val genreSort = remember(userSettings.genreSortOptionName) {
        runCatching { GenreSortOption.valueOf(userSettings.genreSortOptionName) }.getOrDefault(GenreSortOption.TRACK_COUNT_DESC)
    }
    val folderSort = remember(userSettings.folderSortOptionName) {
        runCatching { FolderSortOption.valueOf(userSettings.folderSortOptionName) }.getOrDefault(FolderSortOption.NAME_ASC)
    }

    val context = LocalContext.current
    var audioPermissionDeniedOnce by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            audioPermissionDeniedOnce = !granted && !DeviceMusicScanner.hasAudioPermission(context)
            onRequestAudioPermission(granted)
        }
    )
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri -> uri?.let(onImportSafFolder) }
    )
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> if (uris.isNotEmpty()) onImportAudioUris(uris) }
    )
    val playlistImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onImportPlaylistUri) }
    )
    val playlistExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl"),
        onResult = { uri ->
            val pl = pendingPlaylistExport
            if (uri != null && pl != null) onExportPlaylistM3u(pl, uri)
            pendingPlaylistExport = null
        }
    )

    val filteredSongs = remember(tracks, songFilter, sortOption, sortAscending) {
        LibraryGroupingEngine.filterAndSortSongs(tracks, songFilter, sortOption, sortAscending)
    }
    val sortedPlaylists = remember(playlists, playlistSort, userSettings.playlistSortAscending) {
        LibraryGroupingEngine.sortPlaylists(playlists, playlistSort, userSettings.playlistSortAscending)
    }
    val unifiedSearchResults = remember(debouncedQuery, tracks, albums, artists, sortedPlaylists, smartPlaylists, genres) {
        LibraryGroupingEngine.searchUnified(
            query = debouncedQuery,
            tracks = tracks,
            albums = albums,
            artists = artists,
            playlists = sortedPlaylists,
            smartPlaylists = smartPlaylists,
            genres = genres
        )
    }

    BackHandler(enabled = activeDetailTarget != null || selectionMode || rawSearchQuery.isNotEmpty()) {
        when {
            activeDetailTarget != null -> activeDetailTarget = null
            selectionMode -> {
                selectionMode = false
                selectedTrackIds = emptySet()
            }
            rawSearchQuery.isNotEmpty() -> {
                rawSearchQuery = ""
                debouncedQuery = ""
            }
        }
    }

    val hasEffectiveAudioAccess = hasAudioPermission || userSettings.savedFolderUris().isNotEmpty()

    fun triggerScanOrPermission() {
        val perm = DeviceMusicScanner.requiredAudioPermission()
        val activity = context as? Activity
        when {
            hasEffectiveAudioAccess -> onScanDeviceAudio()
            audioPermissionDeniedOnce && activity != null &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, perm) -> {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
            else -> permissionLauncher.launch(perm)
        }
    }

    fun selectTab(tab: LibraryFilterTab) {
        activeTab = tab
        if (selectionMode && tab != LibraryFilterTab.TRACKS) {
            selectionMode = false
            selectedTrackIds = emptySet()
        }
        onSetLastLibraryCategory(tab)
    }

    val selectedTracks = remember(filteredSongs, selectedTrackIds) {
        filteredSongs.filter { it.id in selectedTrackIds }
    }

    val mainListState = rememberLazyListState()
    val visibleSmartPlaylists = remember(smartPlaylists) {
        LibraryGroupingEngine.visibleSmartPlaylists(smartPlaylists)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val widthBand = LibraryWidthBand.fromWidthDp(maxWidth.value.toInt())
        val showRail = widthBand >= LibraryWidthBand.EXPANDED
        val availableContentWidthDp = (maxWidth.value - (if (showRail) 80f else 0f) - 40f).coerceIn(152f, 920f)
        val albumGridColumns = ((availableContentWidthDp + 12f) / (152f + 12f)).toInt().coerceAtLeast(1)
        val genreGridColumns = ((availableContentWidthDp + 10f) / (152f + 10f)).toInt().coerceAtLeast(1)
        val albumRows = remember(albums, albumGridColumns) { albums.chunked(albumGridColumns) }
        val genreRows = remember(genres, genreGridColumns) { genres.chunked(genreGridColumns) }

        val isSearching = debouncedQuery.isNotBlank()
        val isEmptyLibrary = tracks.isEmpty() && activeTab != LibraryFilterTab.PLAYLISTS
        val showTabBar = !showRail && !isSearching
        val baseHeaderCount = 2 + (if (isScanning) 1 else 0) + (if (showTabBar) 1 else 0)
        val contentHeaderIndexOffset = baseHeaderCount + 1

        val alphaIndex = remember(
            isSearching,
            isEmptyLibrary,
            activeTab,
            filteredSongs,
            sortOption,
            selectionMode,
            albums,
            albumSort,
            albumsLayoutMode,
            albumGridColumns,
            artists,
            artistSort,
            contentHeaderIndexOffset
        ) {
            if (isSearching || isEmptyLibrary) {
                AlphabetIndexData(emptyList(), emptyMap())
            } else {
                when (activeTab) {
                    LibraryFilterTab.TRACKS -> {
                        val isAlphaSorted = sortOption == LibrarySortOption.TITLE_ASC ||
                            sortOption == LibrarySortOption.ARTIST_ASC ||
                            sortOption == LibrarySortOption.ALBUM_ASC
                        if (!isAlphaSorted || filteredSongs.size < 8) {
                            AlphabetIndexData(emptyList(), emptyMap())
                        } else {
                            val labels = when (sortOption) {
                                LibrarySortOption.ARTIST_ASC -> filteredSongs.map { it.artist }
                                LibrarySortOption.ALBUM_ASC -> filteredSongs.map { it.album }
                                else -> filteredSongs.map { it.title }
                            }
                            val songsStartOffset = contentHeaderIndexOffset + 1 + (if (!selectionMode) 1 else 0)
                            buildAlphabetIndex(labels, itemIndexOffset = songsStartOffset)
                        }
                    }

                    LibraryFilterTab.ALBUMS -> {
                        val isAlphaSorted = albumSort == AlbumSortOption.TITLE_ASC || albumSort == AlbumSortOption.ARTIST_ASC
                        if (!isAlphaSorted || albums.size < 8) {
                            AlphabetIndexData(emptyList(), emptyMap())
                        } else {
                            val labels = if (albumSort == AlbumSortOption.ARTIST_ASC) albums.map { it.artist } else albums.map { it.name }
                            if (albumsLayoutMode == CollectionLayoutMode.GRID) {
                                buildAlphabetGridRowIndex(labels, columnCount = albumGridColumns, itemIndexOffset = contentHeaderIndexOffset)
                            } else {
                                buildAlphabetIndex(labels, itemIndexOffset = contentHeaderIndexOffset)
                            }
                        }
                    }

                    LibraryFilterTab.ARTISTS -> {
                        if (artistSort != ArtistSortOption.NAME_ASC || artists.size < 8) {
                            AlphabetIndexData(emptyList(), emptyMap())
                        } else {
                            buildAlphabetIndex(artists.map { it.name }, itemIndexOffset = contentHeaderIndexOffset)
                        }
                    }

                    else -> AlphabetIndexData(emptyList(), emptyMap())
                }
            }
        }
        val showScroller = userSettings.showAlphabetIndexRail && alphaIndex.sections.size >= 2
        val scrollerEndPadding = if (showScroller) 30.dp else 0.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showRail) {
                LibraryCategoryRail(
                    activeTab = activeTab,
                    onSelectTab = ::selectTab
                )
                VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val listTestTag = if (isSearching && unifiedSearchResults.totalMatches > 0) {
                    "library_unified_search_results"
                } else {
                    "library_main_list"
                }

                val spacing = LocalVelvetSpacing.current
                val horizontalGutter = if (showRail) spacing.screenHorizontalExpanded else spacing.screenHorizontalCompact
                LazyColumn(
                    state = mainListState,
                    contentPadding = PaddingValues(
                        start = horizontalGutter,
                        end = horizontalGutter,
                        top = spacing.lg,
                        bottom = spacing.xxl + extraBottomPadding
                    ),
                    modifier = Modifier
                        .widthIn(max = 960.dp)
                        .align(Alignment.TopCenter)
                        .fillMaxSize()
                        .testTag(listTestTag)
                ) {
                    item(key = "library_top_header", contentType = "top_header") {
                        Box(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                            if (selectionMode) {
                                LibraryMultiSelectTopBar(
                                    selectedCount = selectedTracks.size,
                                    allSelected = filteredSongs.isNotEmpty() && selectedTracks.size == filteredSongs.size,
                                    onClose = {
                                        selectionMode = false
                                        selectedTrackIds = emptySet()
                                    },
                                    onToggleSelectAll = {
                                        selectedTrackIds = if (selectedTracks.size == filteredSongs.size) emptySet()
                                        else filteredSongs.map { it.id }.toSet()
                                    },
                                    onPlaySelected = {
                                        if (selectedTracks.isNotEmpty()) {
                                            onPlayQueue(selectedTracks, 0)
                                            selectionMode = false
                                            selectedTrackIds = emptySet()
                                        }
                                    },
                                    onPlayNextSelected = {
                                        onPlayTracksNext(selectedTracks)
                                        selectionMode = false
                                        selectedTrackIds = emptySet()
                                    },
                                    onAddSelectedToQueue = {
                                        onAddTracksToQueue(selectedTracks)
                                        selectionMode = false
                                        selectedTrackIds = emptySet()
                                    },
                                    onAddSelectedToPlaylist = {
                                        tracksForPlaylistPicker = selectedTracks
                                    },
                                    onFavoriteSelected = {
                                        onSetTracksFavorite(selectedTracks, true)
                                        selectionMode = false
                                        selectedTrackIds = emptySet()
                                    },
                                    onRemoveSelectedFromLibrary = {
                                        tracksPendingRemoval = selectedTracks
                                    }
                                )
                            } else {
                                LibraryTopAppHeader(
                                    hasAudioPermission = hasEffectiveAudioAccess,
                                    onOpenSortSheet = { showSortSheet = true },
                                    onScanOrRequestPermission = ::triggerScanOrPermission,
                                    onPickFolder = { folderPicker.launch(null) },
                                    onPickFiles = { audioPicker.launch(AudioCodecCatalog.PICKER_MIME_TYPES) },
                                    onImportPlaylist = {
                                        playlistImporter.launch(arrayOf("audio/x-mpegurl", "audio/mpegurl", "application/json", "text/plain", "*/*"))
                                    },
                                    onEnterSelectionMode = if (activeTab == LibraryFilterTab.TRACKS && filteredSongs.isNotEmpty()) {
                                        {
                                            selectionMode = true
                                            selectedTrackIds = emptySet()
                                        }
                                    } else null
                                )
                            }
                        }
                    }

                    item(key = "library_search_field", contentType = "search_field") {
                        LibraryUnifiedSearchField(
                            query = rawSearchQuery,
                            recentSearches = recentSearches,
                            onQueryChange = { rawSearchQuery = it },
                            onClearQuery = {
                                if (rawSearchQuery.isNotBlank()) onRecordRecentSearch(rawSearchQuery)
                                rawSearchQuery = ""
                                debouncedQuery = ""
                            },
                            onSelectRecent = {
                                rawSearchQuery = it
                                debouncedQuery = it
                            },
                            onClearRecentSearches = onClearRecentSearches,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    if (isScanning) {
                        item(key = "library_scanning_banner", contentType = "scanning_banner") {
                            LibraryScanningBanner(
                                modifier = Modifier.padding(bottom = if (showTabBar) 6.dp else 8.dp)
                            )
                        }
                    }

                    if (showTabBar) {
                        item(key = "library_category_tabs", contentType = "category_tabs") {
                            LibraryCategoryTabBar(
                                activeTab = activeTab,
                                onSelectTab = ::selectTab,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }

                    if (isSearching) {
                        unifiedSearchResultItems(
                            results = unifiedSearchResults,
                            playbackState = playbackState,
                            layoutMode = songsLayoutMode,
                            onClearSearch = {
                                onRecordRecentSearch(debouncedQuery)
                                rawSearchQuery = ""
                                debouncedQuery = ""
                            },
                            onPlaySong = { track, queue ->
                                onRecordRecentSearch(debouncedQuery)
                                onPlayOrToggleTrack(track, queue)
                            },
                            onToggleFavorite = onToggleFavorite,
                            onPlayNext = onPlayNext,
                            onAddToQueue = onAddToQueue,
                            onAddToPlaylist = { tracksForPlaylistPicker = listOf(it) },
                            onOpenDetails = { trackForDetails = it },
                            onOpenTagEditor = onOpenTagEditor,
                            onToggleOfflineReady = onToggleOfflineReady,
                            onOpenLyricCardStudio = onOpenLyricCardStudio,
                            onRequestRemoveTrack = { tracksPendingRemoval = listOf(it) },
                            onOpenTarget = { target ->
                                onRecordRecentSearch(debouncedQuery)
                                activeDetailTarget = target
                            }
                        )
                    } else if (isEmptyLibrary) {
                        item(key = "library_empty_state", contentType = "empty_state") {
                            LibraryEmptyLibraryState(
                                hasAudioPermission = hasEffectiveAudioAccess,
                                onGrantOrScan = ::triggerScanOrPermission,
                                onPickFolder = { folderPicker.launch(null) },
                                onPickFiles = { audioPicker.launch(AudioCodecCatalog.PICKER_MIME_TYPES) }
                            )
                        }
                    } else {
                        item(key = "library_content_header", contentType = "content_header") {
                            val headerCountText = when (activeTab) {
                                LibraryFilterTab.TRACKS -> pluralStringResource(R.plurals.library_song_count, filteredSongs.size, filteredSongs.size)
                                LibraryFilterTab.ALBUMS -> pluralStringResource(R.plurals.library_album_count, albums.size, albums.size)
                                LibraryFilterTab.ARTISTS -> pluralStringResource(R.plurals.library_artist_count, artists.size, artists.size)
                                LibraryFilterTab.PLAYLISTS -> pluralStringResource(R.plurals.library_playlist_count, sortedPlaylists.size, sortedPlaylists.size)
                                LibraryFilterTab.GENRES -> pluralStringResource(R.plurals.library_genre_count, genres.size, genres.size)
                                LibraryFilterTab.FOLDERS -> pluralStringResource(R.plurals.library_folder_count, folders.size, folders.size)
                            }
                            val headerSortLabel = when (activeTab) {
                                LibraryFilterTab.TRACKS -> sortOption.label
                                LibraryFilterTab.ALBUMS -> albumSort.label
                                LibraryFilterTab.ARTISTS -> artistSort.label
                                LibraryFilterTab.PLAYLISTS -> playlistSort.label
                                LibraryFilterTab.GENRES -> genreSort.label
                                LibraryFilterTab.FOLDERS -> folderSort.label
                            }

                            val isAlphaSortedForTab = when (activeTab) {
                                LibraryFilterTab.TRACKS -> sortOption == LibrarySortOption.TITLE_ASC ||
                                    sortOption == LibrarySortOption.ARTIST_ASC ||
                                    sortOption == LibrarySortOption.ALBUM_ASC
                                LibraryFilterTab.ALBUMS -> albumSort == AlbumSortOption.TITLE_ASC ||
                                    albumSort == AlbumSortOption.ARTIST_ASC
                                LibraryFilterTab.ARTISTS -> artistSort == ArtistSortOption.NAME_ASC
                                else -> false
                            }
                            val canQuickAlpha = userSettings.libraryQuickAlphaSort && (
                                activeTab == LibraryFilterTab.TRACKS ||
                                    activeTab == LibraryFilterTab.ALBUMS ||
                                    activeTab == LibraryFilterTab.ARTISTS
                                )

                            LibraryContentHeader(
                                title = activeTab.label,
                                countText = headerCountText,
                                sortLabel = headerSortLabel,
                                activeFilterCount = songFilter.activeCount,
                                showFilterButton = activeTab == LibraryFilterTab.TRACKS,
                                showLayoutToggle = activeTab == LibraryFilterTab.TRACKS || activeTab == LibraryFilterTab.ALBUMS,
                                showAlphaQuickToggle = canQuickAlpha,
                                isAlphaSorted = isAlphaSortedForTab,
                                isGridOrCompactActive = when (activeTab) {
                                    LibraryFilterTab.TRACKS -> songsLayoutMode == SongsLayoutMode.COMPACT_LIST
                                    LibraryFilterTab.ALBUMS -> albumsLayoutMode == CollectionLayoutMode.GRID
                                    else -> false
                                },
                                isAlbumsLayout = activeTab == LibraryFilterTab.ALBUMS,
                                onOpenSortSheet = { showSortSheet = true },
                                onOpenFilterSheet = { showFilterSheet = true },
                                onToggleAlphaSort = {
                                    when (activeTab) {
                                        LibraryFilterTab.TRACKS -> {
                                            if (isAlphaSortedForTab) {
                                                onSetLibrarySort(LibrarySortOption.ADDED_DESC, false)
                                            } else {
                                                onSetLibrarySort(LibrarySortOption.TITLE_ASC, true)
                                            }
                                        }
                                        LibraryFilterTab.ALBUMS -> {
                                            if (isAlphaSortedForTab) {
                                                onSetAlbumSort(AlbumSortOption.YEAR_DESC, false)
                                            } else {
                                                onSetAlbumSort(AlbumSortOption.TITLE_ASC, true)
                                            }
                                        }
                                        LibraryFilterTab.ARTISTS -> {
                                            if (isAlphaSortedForTab) {
                                                onSetArtistSort(ArtistSortOption.TRACK_COUNT_DESC, false)
                                            } else {
                                                onSetArtistSort(ArtistSortOption.NAME_ASC, true)
                                            }
                                        }
                                        else -> Unit
                                    }
                                },
                                onToggleLayout = {
                                    if (activeTab == LibraryFilterTab.TRACKS) {
                                        val next = if (songsLayoutMode == SongsLayoutMode.LIST) SongsLayoutMode.COMPACT_LIST else SongsLayoutMode.LIST
                                        songsLayoutMode = next
                                        onSetSongsLayoutMode(next)
                                    } else if (activeTab == LibraryFilterTab.ALBUMS) {
                                        val next = if (albumsLayoutMode == CollectionLayoutMode.GRID) CollectionLayoutMode.LIST else CollectionLayoutMode.GRID
                                        albumsLayoutMode = next
                                        onSetAlbumsLayoutMode(next)
                                    }
                                },
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }

                        when (activeTab) {
                            LibraryFilterTab.TRACKS -> songsCategoryItems(
                                songs = filteredSongs,
                                filterState = songFilter,
                                layoutMode = songsLayoutMode,
                                playbackState = playbackState,
                                selectionMode = selectionMode,
                                selectedIds = selectedTrackIds,
                                endPadding = scrollerEndPadding,
                                onUpdateFilter = { songFilter = it },
                                onClearFilters = { songFilter = SongFilterState() },
                                onPlayAll = { list, shuffled ->
                                    if (list.isNotEmpty()) {
                                        onPlayQueue(if (shuffled) list.shuffled() else list, 0)
                                    }
                                },
                                onSongClick = { track ->
                                    if (selectionMode) {
                                        selectedTrackIds = if (track.id in selectedTrackIds) {
                                            selectedTrackIds - track.id
                                        } else {
                                            selectedTrackIds + track.id
                                        }
                                    } else {
                                        onPlayOrToggleTrack(track, filteredSongs)
                                    }
                                },
                                onSongLongClick = { track ->
                                    selectionMode = true
                                    selectedTrackIds = selectedTrackIds + track.id
                                },
                                onToggleFavorite = onToggleFavorite,
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                onAddToPlaylist = { tracksForPlaylistPicker = listOf(it) },
                                onOpenDetails = { trackForDetails = it },
                                onOpenTagEditor = onOpenTagEditor,
                                onToggleOfflineReady = onToggleOfflineReady,
                                onOpenLyricCardStudio = onOpenLyricCardStudio,
                                onRequestRemoveTrack = { tracksPendingRemoval = listOf(it) }
                            )

                            LibraryFilterTab.ALBUMS -> albumsCategoryItems(
                                albums = albums,
                                albumRows = albumRows,
                                gridColumns = albumGridColumns,
                                layoutMode = albumsLayoutMode,
                                endPadding = scrollerEndPadding,
                                onOpenAlbum = { alb -> activeDetailTarget = LibraryDetailTarget.AlbumDetail(alb.name, alb.artist) },
                                onPlayAlbum = { alb -> if (alb.tracks.isNotEmpty()) onPlayQueue(alb.tracks, 0) }
                            )

                            LibraryFilterTab.ARTISTS -> artistsCategoryItems(
                                artists = artists,
                                endPadding = scrollerEndPadding,
                                onOpenArtist = { art -> activeDetailTarget = LibraryDetailTarget.ArtistDetail(art.name) },
                                onPlayArtist = { art -> if (art.tracks.isNotEmpty()) onPlayQueue(art.tracks, 0) }
                            )

                            LibraryFilterTab.PLAYLISTS -> playlistsCategoryItems(
                                playlists = sortedPlaylists,
                                visibleSmart = visibleSmartPlaylists,
                                onCreatePlaylist = {
                                    pendingPlaylistCreateTracks = emptyList()
                                    showCreatePlaylistDialog = true
                                },
                                onCreateSmartPlaylist = { showSmartPlaylistDialog = true },
                                onOpenSmartPlaylist = { sp -> activeDetailTarget = LibraryDetailTarget.SmartPlaylistDetail(sp.definition.id) },
                                onDeleteSmartPlaylist = onDeleteSmartPlaylist,
                                onOpenPlaylist = { pl -> activeDetailTarget = LibraryDetailTarget.PlaylistDetail(pl.playlist.id) },
                                onPlayPlaylist = { pl ->
                                    val playable = pl.entries.mapNotNull { it.track }
                                    if (playable.isNotEmpty()) onPlayQueue(playable, 0)
                                },
                                onShufflePlaylist = { pl ->
                                    val playable = pl.entries.mapNotNull { it.track }
                                    if (playable.isNotEmpty()) onPlayQueue(playable.shuffled(), 0)
                                },
                                onAddPlaylistToQueue = { pl ->
                                    onAddTracksToQueue(pl.entries.mapNotNull { it.track })
                                },
                                onRenamePlaylist = { renamingPlaylist = it },
                                onDuplicatePlaylist = onDuplicatePlaylist,
                                onExportPlaylist = { pl ->
                                    pendingPlaylistExport = pl
                                    val slug = pl.playlist.name.lowercase().replace(" ", "_")
                                    playlistExporter.launch("$slug.m3u8")
                                },
                                onShareMixtape = onShareMixtape,
                                onRequestDeletePlaylist = { deletingPlaylist = it }
                            )

                            LibraryFilterTab.GENRES -> genresCategoryItems(
                                genres = genres,
                                genreRows = genreRows,
                                gridColumns = genreGridColumns,
                                onOpenGenre = { gen -> activeDetailTarget = LibraryDetailTarget.GenreDetail(gen.name) }
                            )

                            LibraryFilterTab.FOLDERS -> foldersCategoryItems(
                                folders = folders,
                                onOpenFolder = { folder -> activeDetailTarget = LibraryDetailTarget.FolderDetail(folder.path) },
                                onPlayFolder = { folder -> if (folder.tracks.isNotEmpty()) onPlayQueue(folder.tracks, 0) }
                            )
                        }
                    }
                }

                if (showScroller) {
                    AlphabetFastScroller(
                        indexData = alphaIndex,
                        listState = mainListState,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 6.dp, top = 12.dp, bottom = 24.dp + extraBottomPadding)
                    )
                }

                if (!selectionMode) {
                    val fabActions = remember(activeTab) {
                        listOf(
                            VelvetFabMenuAction(
                                icon = Icons.AutoMirrored.Filled.PlaylistAdd,
                                label = "New Playlist",
                                testTag = "fab_action_new_playlist",
                                onClick = {
                                    pendingPlaylistCreateTracks = emptyList()
                                    showCreatePlaylistDialog = true
                                }
                            ),
                            VelvetFabMenuAction(
                                icon = Icons.Filled.AudioFile,
                                label = "Import Audio",
                                testTag = "fab_action_import_audio",
                                onClick = { audioPicker.launch(AudioCodecCatalog.PICKER_MIME_TYPES) }
                            ),
                            VelvetFabMenuAction(
                                icon = Icons.Filled.CreateNewFolder,
                                label = "Import Folder",
                                testTag = "fab_action_import_folder",
                                onClick = { folderPicker.launch(null) }
                            ),
                            VelvetFabMenuAction(
                                icon = Icons.Filled.Refresh,
                                label = "Scan Audio",
                                testTag = "fab_action_scan_audio",
                                onClick = ::triggerScanOrPermission
                            )
                        )
                    }
                    VelvetFabMenu(
                        actions = fabActions,
                        expanded = fabMenuExpanded,
                        onExpandedChange = { fabMenuExpanded = it },
                        visible = !isEmptyLibrary && !isScanning,
                        contentDescriptionText = "Library quick actions",
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = if (showScroller) 32.dp else 12.dp, bottom = 12.dp + extraBottomPadding)
                    )
                }
            }
        }
    }

    // Detail Bottom Sheet
    val detailTarget = activeDetailTarget
    if (detailTarget != null) {
        ModalBottomSheet(
            onDismissRequest = { activeDetailTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            LibraryDetailSheetContent(
                target = detailTarget,
                albums = albums,
                artists = artists,
                playlists = sortedPlaylists,
                smartPlaylists = smartPlaylists,
                genres = genres,
                folders = folders,
                playbackState = playbackState,
                onDismiss = { activeDetailTarget = null },
                onNavigateTarget = { activeDetailTarget = it },
                onPlayQueue = { q, idx ->
                    onPlayQueue(q, idx)
                    activeDetailTarget = null
                },
                onPlayOrToggleTrack = { track, q ->
                    onPlayOrToggleTrack(track, q)
                    activeDetailTarget = null
                },
                onToggleFavorite = onToggleFavorite,
                onAddTracksToQueue = onAddTracksToQueue,
                onPickPlaylistForTracks = { tracksForPlaylistPicker = it },
                onMovePlaylistEntry = onMovePlaylistEntry,
                onRemovePlaylistEntry = onRemovePlaylistEntry,
                onRenamePlaylist = { renamingPlaylist = it },
                onDuplicatePlaylist = onDuplicatePlaylist,
                onExportPlaylist = { pl ->
                    pendingPlaylistExport = pl
                    val slug = pl.playlist.name.lowercase().replace(" ", "_")
                    playlistExporter.launch("$slug.m3u8")
                },
                onShareMixtape = onShareMixtape,
                onRequestDeletePlaylist = { deletingPlaylist = it }
            )
        }
    }

    // Sort Sheet
    if (showSortSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSortSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            LibrarySortSheetContent(
                activeTab = activeTab,
                songSort = sortOption,
                songAsc = sortAscending,
                albumSort = albumSort,
                albumAsc = userSettings.albumSortAscending,
                artistSort = artistSort,
                artistAsc = userSettings.artistSortAscending,
                playlistSort = playlistSort,
                playlistAsc = userSettings.playlistSortAscending,
                genreSort = genreSort,
                genreAsc = userSettings.genreSortAscending,
                folderSort = folderSort,
                folderAsc = userSettings.folderSortAscending,
                onSelectSongSort = onSetLibrarySort,
                onSelectAlbumSort = onSetAlbumSort,
                onSelectArtistSort = onSetArtistSort,
                onSelectPlaylistSort = onSetPlaylistSort,
                onSelectGenreSort = onSetGenreSort,
                onSelectFolderSort = onSetFolderSort,
                onDismiss = { showSortSheet = false }
            )
        }
    }

    // Songs Filter Sheet
    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            SongsFilterSheetContent(
                filter = songFilter,
                artists = artists,
                albums = albums,
                genres = genres,
                folders = folders,
                allTracks = tracks,
                onApplyFilter = { songFilter = it },
                onDismiss = { showFilterSheet = false }
            )
        }
    }

    // Track Technical Details Sheet
    val detailsTarget = trackForDetails
    if (detailsTarget != null) {
        ModalBottomSheet(
            onDismissRequest = { trackForDetails = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = VelvetShapes.sheet,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            TrackTechnicalDetailsSheet(
                track = detailsTarget,
                onDismiss = { trackForDetails = null },
                onEditTags = { onOpenTagEditor(detailsTarget) }
            )
        }
    }

    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            shape = VelvetShapes.dialog,
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    shape = VelvetShapes.inputField,
                    colors = velvetTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pendingPlaylistCreateTracks.isNotEmpty()) {
                            onCreatePlaylist(name, pendingPlaylistCreateTracks.first())
                        } else {
                            onCreatePlaylist(name, null)
                        }
                        pendingPlaylistCreateTracks = emptyList()
                        showCreatePlaylistDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showSmartPlaylistDialog) {
        SmartPlaylistBuilderDialog(
            onDismiss = { showSmartPlaylistDialog = false },
            onCreate = onCreateSmartPlaylist
        )
    }

    val renameTarget = renamingPlaylist
    if (renameTarget != null) {
        var nextName by remember(renameTarget.playlist.id) { mutableStateOf(renameTarget.playlist.name) }
        AlertDialog(
            onDismissRequest = { renamingPlaylist = null },
            shape = VelvetShapes.dialog,
            title = { Text("Rename Playlist") },
            text = {
                OutlinedTextField(
                    value = nextName,
                    onValueChange = { nextName = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    shape = VelvetShapes.inputField,
                    colors = velvetTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRenamePlaylist(renameTarget.playlist.id, nextName)
                        renamingPlaylist = null
                    },
                    enabled = nextName.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingPlaylist = null }) { Text("Cancel") }
            }
        )
    }

    if (tracksForPlaylistPicker.isNotEmpty()) {
        BatchPlaylistPickerDialog(
            tracksCount = tracksForPlaylistPicker.size,
            playlists = sortedPlaylists,
            onSelectPlaylist = { pl ->
                onAddTracksToPlaylist(pl, tracksForPlaylistPicker)
                tracksForPlaylistPicker = emptyList()
                selectionMode = false
                selectedTrackIds = emptySet()
            },
            onCreateNewPlaylist = {
                pendingPlaylistCreateTracks = tracksForPlaylistPicker
                tracksForPlaylistPicker = emptyList()
                showCreatePlaylistDialog = true
            },
            onDismiss = { tracksForPlaylistPicker = emptyList() }
        )
    }

    val deleteTarget = deletingPlaylist
    if (deleteTarget != null) {
        ConfirmDeletePlaylistDialog(
            playlistName = deleteTarget.playlist.name,
            onConfirm = {
                onDeletePlaylist(deleteTarget.playlist.id)
                if (activeDetailTarget is LibraryDetailTarget.PlaylistDetail &&
                    (activeDetailTarget as LibraryDetailTarget.PlaylistDetail).playlistId == deleteTarget.playlist.id
                ) {
                    activeDetailTarget = null
                }
                deletingPlaylist = null
            },
            onDismiss = { deletingPlaylist = null }
        )
    }

    if (tracksPendingRemoval.isNotEmpty()) {
        ConfirmRemoveTracksDialog(
            count = tracksPendingRemoval.size,
            onConfirm = {
                onRemoveTracksFromLibrary(tracksPendingRemoval.map { it.id })
                tracksPendingRemoval = emptyList()
                selectionMode = false
                selectedTrackIds = emptySet()
            },
            onDismiss = { tracksPendingRemoval = emptyList() }
        )
    }
}
