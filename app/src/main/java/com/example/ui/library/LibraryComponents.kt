package com.example.ui.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import com.example.ui.components.VelvetDropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetNavigationRailItemColors
import com.example.ui.theme.velvetSearchFieldColors
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.model.LibraryFilterTab
import com.example.data.model.PlaylistWithItems
import com.example.domain.AudioCodecCatalog
import com.example.library.SongsLayoutMode
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.FormatBadgePill
import com.example.ui.components.LosslessSpecText
import com.example.ui.components.VelvetIndeterminateWavyProgress
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalVelvetMotion
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LibraryTopAppHeader(
    hasAudioPermission: Boolean,
    onOpenSortSheet: () -> Unit,
    onScanOrRequestPermission: () -> Unit,
    onPickFolder: () -> Unit,
    onPickFiles: () -> Unit,
    onImportPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    onEnterSelectionMode: (() -> Unit)? = null,
    onCreatePlaylist: (() -> Unit)? = null
) {
    var showImportMenu by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = stringResource(R.string.library_title),
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onEnterSelectionMode != null) {
                IconButton(
                    onClick = onEnterSelectionMode,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("library_select_mode_button")
                ) {
                    Icon(Icons.Filled.CheckBoxOutlineBlank, contentDescription = "Select multiple songs")
                }
            }

            IconButton(
                onClick = onOpenSortSheet,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("library_sort_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort library")
            }

            Box {
                IconButton(
                    onClick = { showImportMenu = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("library_add_menu_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Import audio or playlists")
                }
                VelvetDropdownMenu(
                    expanded = showImportMenu,
                    onDismissRequest = { showImportMenu = false }
                ) {
                    if (onCreatePlaylist != null) {
                        DropdownMenuItem(
                            text = { Text("New Playlist") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                            onClick = {
                                showImportMenu = false
                                onCreatePlaylist()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Text(if (hasAudioPermission) "Scan Device Audio" else "Grant Permission & Scan")
                        },
                        leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                        onClick = {
                            showImportMenu = false
                            onScanOrRequestPermission()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Pick Music Folder") },
                        leadingIcon = { Icon(Icons.Filled.FolderOpen, contentDescription = null) },
                        onClick = {
                            showImportMenu = false
                            onPickFolder()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Pick Audio Files") },
                        leadingIcon = { Icon(Icons.Filled.AudioFile, contentDescription = null) },
                        onClick = {
                            showImportMenu = false
                            onPickFiles()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Import M3U / PLS / XSPF / JSON") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                        onClick = {
                            showImportMenu = false
                            onImportPlaylist()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun LibraryMultiSelectTopBar(
    selectedCount: Int,
    allSelected: Boolean,
    onClose: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onPlaySelected: () -> Unit,
    onPlayNextSelected: () -> Unit,
    onAddSelectedToQueue: () -> Unit,
    onAddSelectedToPlaylist: () -> Unit,
    onFavoriteSelected: () -> Unit,
    onRemoveSelectedFromLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    var overflowOpen by remember { mutableStateOf(false) }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("library_multiselect_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("library_multiselect_close")
            ) {
                Icon(Icons.Filled.Close, contentDescription = "Exit selection")
            }

            Text(
                text = pluralStringResource(R.plurals.library_selected_count, selectedCount, selectedCount),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            IconButton(
                onClick = onToggleSelectAll,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("library_multiselect_select_all")
            ) {
                Icon(
                    imageVector = if (allSelected) Icons.Filled.CheckBox else Icons.Filled.SelectAll,
                    contentDescription = if (allSelected) "Deselect all" else "Select all"
                )
            }

            IconButton(
                onClick = onPlaySelected,
                enabled = selectedCount > 0,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("library_multiselect_play")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Play selected")
            }

            IconButton(
                onClick = onAddSelectedToPlaylist,
                enabled = selectedCount > 0,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("library_multiselect_playlist")
            ) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = "Add selected to playlist")
            }

            Box {
                IconButton(
                    onClick = { overflowOpen = true },
                    enabled = selectedCount > 0,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("library_multiselect_more")
                ) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More batch actions")
                }
                VelvetDropdownMenu(
                    expanded = overflowOpen,
                    onDismissRequest = { overflowOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Play Next") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
                        onClick = {
                            overflowOpen = false
                            onPlayNextSelected()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Queue") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                        onClick = {
                            overflowOpen = false
                            onAddSelectedToQueue()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Mark as Favourite") },
                        leadingIcon = { Icon(Icons.Filled.FavoriteBorder, contentDescription = null) },
                        onClick = {
                            overflowOpen = false
                            onFavoriteSelected()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Remove from Library") },
                        leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null) },
                        onClick = {
                            overflowOpen = false
                            onRemoveSelectedFromLibrary()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun LibraryUnifiedSearchField(
    query: String,
    recentSearches: List<String>,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSelectRecent: (String) -> Unit,
    onClearRecentSearches: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = stringResource(R.string.library_search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = onClearQuery,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = VelvetShapes.searchField,
            colors = velvetSearchFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("library_search_input")
        )

        if (query.isEmpty() && recentSearches.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            val uniqueRecent = remember(recentSearches) { recentSearches.distinct() }
            LazyRow(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items = uniqueRecent, key = { it }) { recent ->
                    FilterChip(
                        selected = false,
                        shape = VelvetShapes.chip,
                        onClick = { onSelectRecent(recent) },
                        label = { Text(recent, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
                item {
                    TextButton(onClick = onClearRecentSearches) {
                        Text(stringResource(R.string.library_clear_search))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryCategoryTabBar(
    activeTab: LibraryFilterTab,
    onSelectTab: (LibraryFilterTab) -> Unit,
    modifier: Modifier = Modifier
) {
    PrimaryScrollableTabRow(
        selectedTabIndex = activeTab.ordinal,
        edgePadding = 0.dp,
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
    ) {
        LibraryFilterTab.entries.forEach { tab ->
            Tab(
                selected = activeTab == tab,
                onClick = { onSelectTab(tab) },
                text = {
                    Text(
                        text = tab.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}")
            )
        }
    }
}

@Composable
fun LibraryCategoryRail(
    activeTab: LibraryFilterTab,
    onSelectTab: (LibraryFilterTab) -> Unit,
    modifier: Modifier = Modifier
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxHeight()
            .testTag("library_category_rail")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            LibraryFilterTab.entries.forEach { tab ->
                val icon = categoryIcon(tab)
                NavigationRailItem(
                    selected = activeTab == tab,
                    onClick = { onSelectTab(tab) },
                    colors = velvetNavigationRailItemColors(),
                    icon = { Icon(icon, contentDescription = tab.label) },
                    label = { Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}")
                )
            }
        }
    }
}

private fun categoryIcon(tab: LibraryFilterTab): ImageVector = when (tab) {
    LibraryFilterTab.TRACKS -> Icons.Filled.MusicNote
    LibraryFilterTab.ALBUMS -> Icons.Filled.Album
    LibraryFilterTab.ARTISTS -> Icons.Filled.Person
    LibraryFilterTab.PLAYLISTS -> Icons.AutoMirrored.Filled.QueueMusic
    LibraryFilterTab.GENRES -> Icons.Filled.AutoAwesome
    LibraryFilterTab.FOLDERS -> Icons.Filled.Folder
}

@Composable
fun LibraryContentHeader(
    title: String,
    countText: String,
    sortLabel: String,
    modifier: Modifier = Modifier,
    activeFilterCount: Int = 0,
    showFilterButton: Boolean = false,
    showLayoutToggle: Boolean = false,
    showAlphaQuickToggle: Boolean = false,
    isAlphaSorted: Boolean = false,
    isGridOrCompactActive: Boolean = false,
    isAlbumsLayout: Boolean = false,
    onOpenSortSheet: () -> Unit,
    onOpenFilterSheet: () -> Unit = {},
    onToggleLayout: () -> Unit = {},
    onToggleAlphaSort: () -> Unit = {}
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier
            .fillMaxWidth()
            .testTag("library_content_header")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = countText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (showAlphaQuickToggle) {
                FilterChip(
                    selected = isAlphaSorted,
                    onClick = onToggleAlphaSort,
                    shape = VelvetShapes.chip,
                    label = { Text("A–Z", maxLines = 1) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("library_quick_alpha_button")
                )
            }

            TextButton(
                onClick = onOpenSortSheet,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("library_header_sort_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(sortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            if (showFilterButton) {
                IconButton(
                    onClick = onOpenFilterSheet,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("library_filter_button")
                ) {
                    if (activeFilterCount > 0) {
                        BadgedBox(badge = { Badge { Text("$activeFilterCount") } }) {
                            Icon(Icons.Filled.FilterList, contentDescription = "Filter songs")
                        }
                    } else {
                        Icon(Icons.Filled.FilterList, contentDescription = "Filter songs")
                    }
                }
            }

            if (showLayoutToggle) {
                IconButton(
                    onClick = onToggleLayout,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("library_layout_toggle_button")
                ) {
                    val icon = when {
                        isAlbumsLayout && isGridOrCompactActive -> Icons.AutoMirrored.Filled.FormatListBulleted
                        isAlbumsLayout -> Icons.Filled.GridView
                        isGridOrCompactActive -> Icons.Filled.ViewAgenda
                        else -> Icons.AutoMirrored.Filled.ViewList
                    }
                    val desc = if (isAlbumsLayout) {
                        if (isGridOrCompactActive) "Switch to album list" else "Switch to album grid"
                    } else {
                        if (isGridOrCompactActive) "Switch to comfortable list" else "Switch to compact list"
                    }
                    Icon(icon, contentDescription = desc)
                }
            }
        }
    }
}

@Composable
fun PlaylistCoverCollage(
    playlist: PlaylistWithItems,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = VelvetShapes.artworkSmall
) {
    val artKeys = remember(playlist.entries) {
        val unique = ArrayList<String>(4)
        for (entry in playlist.entries) {
            val key = entry.track?.artworkKey
            if (!key.isNullOrBlank() && key !in unique) {
                unique.add(key)
                if (unique.size == 4) break
            }
        }
        unique
    }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        when {
            artKeys.size >= 4 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AlbumArtwork(artKeys[0], playlist.playlist.name, Modifier.weight(1f).fillMaxHeight(), VelvetShapes.none, targetSizePx = 96)
                        AlbumArtwork(artKeys[1], playlist.playlist.name, Modifier.weight(1f).fillMaxHeight(), VelvetShapes.none, targetSizePx = 96)
                    }
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        AlbumArtwork(artKeys[2], playlist.playlist.name, Modifier.weight(1f).fillMaxHeight(), VelvetShapes.none, targetSizePx = 96)
                        AlbumArtwork(artKeys[3], playlist.playlist.name, Modifier.weight(1f).fillMaxHeight(), VelvetShapes.none, targetSizePx = 96)
                    }
                }
            }
            artKeys.isNotEmpty() -> {
                AlbumArtwork(
                    artworkKey = artKeys.first(),
                    contentDescription = playlist.playlist.name,
                    modifier = Modifier.fillMaxSize(),
                    shape = shape,
                    targetSizePx = 144
                )
            }
            else -> {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = playlist.playlist.name,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f),
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongListRow(
    track: TrackEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    layoutMode: SongsLayoutMode,
    selectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onOpenDetails: () -> Unit,
    onOpenTagEditor: () -> Unit,
    onToggleOfflineReady: () -> Unit,
    onOpenLyricCardStudio: () -> Unit,
    onRequestRemoveFromLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    val rowBg = when {
        isSelected -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
        isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.36f)
        else -> Color.Transparent
    }
    val durationLabel = remember(track.durationMs) { formatDuration(track.durationMs) }
    val verticalPad = if (layoutMode == SongsLayoutMode.COMPACT_LIST) 4.dp else 7.dp
    val artSize = if (layoutMode == SongsLayoutMode.COMPACT_LIST) 40.dp else 46.dp

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(rowBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 10.dp, vertical = verticalPad)
            .testTag("song_row_${track.id}")
    ) {
        if (selectionMode) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onClick() },
                modifier = Modifier.padding(end = 6.dp)
            )
        } else {
            Box(modifier = Modifier.size(artSize)) {
                AlbumArtwork(
                    artworkKey = track.artworkKey,
                    contentDescription = "${track.title} cover",
                    modifier = Modifier.fillMaxSize(),
                    shape = MaterialTheme.shapes.small,
                    targetSizePx = 144
                )
                if (isCurrent) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(MaterialTheme.shapes.small)
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.58f))
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.GraphicEq else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Playing" else "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = if (layoutMode == SongsLayoutMode.COMPACT_LIST) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Text("•", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                LosslessSpecText(
                    text = track.compactFormatLabel,
                    isLossless = track.isLossless,
                    qualityTier = track.qualityTier
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Text(
            text = durationLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (!selectionMode) {
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("track_menu_${track.id}")
                ) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                }
                VelvetDropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (track.isFavorite) "Remove from Favourites" else "Add to Favourites") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (track.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = null,
                                tint = if (track.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleFavorite()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Play Next") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onPlayNext()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Queue") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onAddToQueue()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Add to Playlist") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onAddToPlaylist()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Track Details") },
                        leadingIcon = { Icon(Icons.Filled.Info, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onOpenDetails()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Edit Tags & Rating") },
                        leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onOpenTagEditor()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (track.offlineReady) "Unpin Offline" else "Pin Offline") },
                        leadingIcon = {
                            Icon(
                                imageVector = if (track.offlineReady) Icons.Filled.DownloadDone else Icons.Filled.OfflinePin,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onToggleOfflineReady()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Create Lyric Card") },
                        leadingIcon = { Icon(Icons.Filled.FormatQuote, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onOpenLyricCardStudio()
                        }
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Remove from Library") },
                        leadingIcon = { Icon(Icons.Filled.DeleteOutline, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onRequestRemoveFromLibrary()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun LibraryScanningBanner(
    modifier: Modifier = Modifier
) {
    Surface(
        shape = VelvetShapes.card,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .testTag("library_scanning_banner")
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                text = stringResource(R.string.library_scanning_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            VelvetIndeterminateWavyProgress(modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun LibraryEmptyLibraryState(
    hasAudioPermission: Boolean,
    onGrantOrScan: () -> Unit,
    onPickFolder: () -> Unit,
    onPickFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = VelvetShapes.cardLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .testTag("library_empty_state")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.LibraryMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = stringResource(
                    if (hasAudioPermission) R.string.library_empty_title
                    else R.string.library_permission_title
                ),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(
                    if (hasAudioPermission) R.string.library_empty_subtitle
                    else R.string.library_permission_subtitle
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onGrantOrScan,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("library_empty_primary_action")
            ) {
                Text(
                    text = stringResource(
                        if (hasAudioPermission) R.string.action_scan_device
                        else R.string.library_grant_permission
                    )
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = onPickFolder,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.action_pick_folder), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onPickFiles,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.action_pick_files), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun LibraryEmptySectionState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 24.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = onAction,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun TrackTechnicalDetailsSheet(
    track: TrackEntity,
    onDismiss: () -> Unit,
    onEditTags: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sizeFormatted = remember(track.fileSizeBytes) {
        when {
            track.fileSizeBytes <= 0L -> "Unknown"
            track.fileSizeBytes >= 1_048_576L -> String.format(Locale.US, "%.2f MB", track.fileSizeBytes / 1_048_576.0)
            else -> "${track.fileSizeBytes / 1024L} KB"
        }
    }
    val addedDate = remember(track.addedAt) {
        if (track.addedAt > 0L) DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(track.addedAt)) else "Unknown"
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
            .testTag("track_details_sheet")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                AlbumArtwork(track.artworkKey, track.title, Modifier.size(56.dp), VelvetShapes.artworkSmall, targetSizePx = 160)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("${track.artist} • ${track.album}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Filled.Close, contentDescription = "Close track details")
            }
        }

        HorizontalDivider()

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FormatBadgePill(
                codec = track.codec,
                sampleRateHz = track.sampleRateHz,
                bitDepth = track.bitDepth,
                bitrateKbps = track.bitrateKbps
            )
            Text(
                text = track.qualityTier.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = track.qualityTier.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        DetailRow("Codec & Tier", track.formatSummary)
        DetailRow("Sample Rate", if (track.sampleRateHz > 0) "${AudioCodecCatalog.formatSampleRateKhz(track.sampleRateHz)} (${track.sampleRateHz} Hz)" else "Unknown")
        DetailRow("Bit Depth", if (track.bitDepth > 0) "${track.bitDepth}-bit" else "Lossy / Variable")
        DetailRow("Bitrate", if (track.bitrateKbps > 0) "${track.bitrateKbps} kbps" else "Variable")
        DetailRow("Channels", AudioCodecCatalog.channelLabel(track.channelCount))
        DetailRow("Duration", formatDuration(track.durationMs))
        DetailRow("File Size", sizeFormatted)
        DetailRow("Track / Disc", "Track ${if (track.trackNumber > 0) track.trackNumber else "—"} • Disc ${track.discNumber.coerceAtLeast(1)}")
        if (track.releaseYear > 0) DetailRow("Release Year", "${track.releaseYear}")
        if (track.genre.isNotBlank()) DetailRow("Genre", track.genre)
        if (track.composer.isNotBlank()) DetailRow("Composer", track.composer)
        DetailRow("Folder", track.folderPath.ifBlank { if (track.isBundled) "Bundled Reference" else "Device Storage" })
        DetailRow("Play Count", "${track.playCount}")
        DetailRow("Added", addedDate)

        Spacer(Modifier.height(6.dp))
        FilledTonalButton(
            onClick = {
                onDismiss()
                onEditTags()
            },
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
        ) {
            Text("Edit Metadata Tags")
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 16.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}
