package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.GenreSummary
import com.example.data.model.PlaylistWithItems
import com.example.home.DiscoveryExperienceKind
import com.example.home.ForgottenGemsResult
import com.example.home.ForgottenGemsSubgroup
import com.example.home.HomeDiscoveryCard
import com.example.home.HomeSectionId
import com.example.home.LocalRadioConfig
import com.example.home.LocalRadioResult
import com.example.home.LocalRadioSeedType
import com.example.home.LocalSearchResults
import com.example.home.MusicDnaSnapshot
import com.example.home.PendingQueueConfirmation
import com.example.home.QuickMixConfig
import com.example.home.QuickMixStrategy
import com.example.home.SessionBuilderConfig
import com.example.home.SessionBuilderResult
import com.example.home.SessionFamiliarity
import com.example.home.SessionSource
import com.example.settings.UserSettings
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.VelvetBottomSheetHeader
import com.example.ui.components.VelvetSearchField
import com.example.ui.components.formatDuration
import com.example.ui.theme.velvetSliderColors
import com.example.ui.theme.velvetSwitchColors
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.withTabularNumerals

@Composable
fun QueueSafetyDialog(
    pending: PendingQueueConfirmation,
    onReplaceQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text("Playback queue is active") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Play \"${pending.title}\" (${pending.tracks.size} ${if (pending.tracks.size == 1) "song" else "songs"}) without losing your queue?",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(
                    onClick = onReplaceQueue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_confirm_replace")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Play Now (Replace Queue)")
                }
                FilledTonalButton(
                    onClick = onPlayNext,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_confirm_play_next")
                ) {
                    Icon(Icons.Filled.QueuePlayNext, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Play Next")
                }
                OutlinedButton(
                    onClick = onAddToQueue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("queue_confirm_add")
                ) {
                    Icon(Icons.Filled.Queue, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add to Queue")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("queue_confirm_cancel")) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun GlobalLocalSearchSheet(
    initialQuery: String = "",
    onSearch: (String) -> LocalSearchResults,
    onPlayTrack: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onOpenCollection: (String, String, String, List<TrackEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf(initialQuery) }
    val results = remember(query) { onSearch(query) }

    val spacing = LocalVelvetSpacing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xl, vertical = spacing.md)
            .heightIn(min = 320.dp, max = 640.dp)
            .testTag("home_search_sheet")
    ) {
        VelvetBottomSheetHeader(
            title = "Search Local Music",
            onClose = onDismiss
        )
        Spacer(Modifier.height(spacing.sm))
        VelvetSearchField(
            query = query,
            onQueryChange = { query = it },
            placeholder = "Songs, albums, artists",
            modifier = Modifier.testTag("home_search_input")
        )
        Spacer(Modifier.height(spacing.md))

        if (query.isBlank()) {
            Text(
                text = "Search your songs, albums, artists, genres, and playlists.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (results.isEmpty) {
            Text(
                text = "No local results found for \"${query.trim()}\".",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (results.tracks.isNotEmpty()) {
                    item {
                        Text("Songs (${results.tracks.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    items(results.tracks.distinctBy { it.id }, key = { "sr_tr_${it.id}" }) { track ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    onPlayTrack(track)
                                    onDismiss()
                                }
                                .testTag("search_result_track_${track.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(10.dp)
                            ) {
                                AlbumArtwork(track.artworkKey, track.title, Modifier.size(42.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(track.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${track.artist} • ${track.album}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(onClick = { onPlayNext(track) }) {
                                    Icon(Icons.Filled.QueuePlayNext, contentDescription = "Play next")
                                }
                                IconButton(onClick = { onAddToQueue(track) }) {
                                    Icon(Icons.Filled.Queue, contentDescription = "Add to queue")
                                }
                            }
                        }
                    }
                }
                if (results.albums.isNotEmpty()) {
                    item { Text("Albums (${results.albums.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                    items(results.albums.distinctBy { "${it.name}_${it.artist}" }, key = { "sr_al_${it.name}_${it.artist}" }) { alb ->
                        SearchGroupRow(alb.name, "${alb.artist} • ${alb.tracks.size} tracks") {
                            onOpenCollection(alb.name, alb.artist, alb.artworkKey, alb.tracks)
                            onDismiss()
                        }
                    }
                }
                if (results.artists.isNotEmpty()) {
                    item { Text("Artists (${results.artists.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                    items(results.artists.distinctBy { it.name }, key = { "sr_ar_${it.name}" }) { artist ->
                        SearchGroupRow(artist.name, "${artist.albumCount} albums • ${artist.tracks.size} tracks") {
                            onOpenCollection(artist.name, "Artist", artist.artworkKey, artist.tracks)
                            onDismiss()
                        }
                    }
                }
                if (results.genres.isNotEmpty()) {
                    item { Text("Genres (${results.genres.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                    items(results.genres.distinctBy { it.name }, key = { "sr_ge_${it.name}" }) { genre ->
                        SearchGroupRow(genre.name, "${genre.tracks.size} tracks") {
                            onOpenCollection(genre.name, "Genre", genre.artworkKey, genre.tracks)
                            onDismiss()
                        }
                    }
                }
                if (results.playlists.isNotEmpty()) {
                    item { Text("Playlists (${results.playlists.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                    items(results.playlists.distinctBy { it.playlist.id }, key = { "sr_pl_${it.playlist.id}" }) { pl ->
                        val playable = pl.entries.mapNotNull { it.track }
                        SearchGroupRow(pl.playlist.name, "${playable.size} playable tracks") {
                            onOpenCollection(pl.playlist.name, pl.playlist.description, playable.firstOrNull()?.artworkKey.orEmpty(), playable)
                            onDismiss()
                        }
                    }
                }
                if (results.smartPlaylists.isNotEmpty()) {
                    item { Text("Smart Playlists (${results.smartPlaylists.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) }
                    items(results.smartPlaylists.distinctBy { it.definition.id }, key = { "sr_sp_${it.definition.id}" }) { sp ->
                        SearchGroupRow(sp.definition.name, "${sp.tracks.size} matching tracks") {
                            onOpenCollection(sp.definition.name, sp.definition.description, sp.tracks.firstOrNull()?.artworkKey.orEmpty(), sp.tracks)
                            onDismiss()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchGroupRow(title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CustomizeHomeSheet(
    settings: UserSettings,
    onToggleSection: (HomeSectionId) -> Unit,
    onMoveSection: (HomeSectionId, Int) -> Unit,
    onSetCompactDensity: (Boolean) -> Unit,
    onSetShowInsights: (Boolean) -> Unit,
    onToggleRecType: (String) -> Unit,
    onRestoreDefaults: () -> Unit,
    onResetRecommendationPrefs: () -> Unit,
    onDismiss: () -> Unit
) {
    val orderedSections = remember(settings.homeSectionOrder) {
        (settings.homeSectionOrder + HomeSectionId.entries).distinct()
    }
    val hidden = settings.hiddenHomeSections.toSet()
    val disabledTypes = settings.disabledRecommendationTypes.toSet()

    val spacing = LocalVelvetSpacing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.xl, vertical = spacing.md)
            .testTag("home_customize_sheet")
    ) {
        VelvetBottomSheetHeader(
            title = "Customize Home",
            onClose = onDismiss
        )

        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Compact cards", style = MaterialTheme.typography.titleSmall)
                Text("Less padding around Home cards", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = settings.homeCompactDensity,
                onCheckedChange = onSetCompactDensity,
                colors = velvetSwitchColors()
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Show Listening Stats", style = MaterialTheme.typography.titleSmall)
                Text("Show weekly listening summary when available", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = settings.homeShowInsights,
                onCheckedChange = onSetShowInsights,
                colors = velvetSwitchColors()
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        Text("Section Order & Visibility", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "Show or hide Home sections anytime.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))

        orderedSections.forEachIndexed { index, section ->
            val isVisible = section !in hidden
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                IconButton(
                    onClick = { onToggleSection(section) },
                    modifier = Modifier.testTag("customize_toggle_${section.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = if (isVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                        contentDescription = if (isVisible) "Hide ${section.title}" else "Show ${section.title}",
                        tint = if (isVisible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(section.title, style = MaterialTheme.typography.bodyLarge)
                    Text(section.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onMoveSection(section, -1) }, enabled = index > 0) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up")
                }
                IconButton(onClick = { onMoveSection(section, 1) }, enabled = index < orderedSections.lastIndex) {
                    Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down")
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
        Text("Mix Types", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        DiscoveryExperienceKind.entries.forEach { kind ->
            val enabled = kind.typeKey !in disabledTypes
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
            ) {
                Text(kind.badge, style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = enabled,
                    onCheckedChange = { onToggleRecType(kind.typeKey) },
                    colors = velvetSwitchColors()
                )
            }
        }

        val excludedCount = settings.excludedTrackIds.size + settings.excludedArtists.size +
            settings.excludedAlbums.size + settings.excludedGenres.size + settings.dismissedRecommendationIds.size
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onRestoreDefaults, modifier = Modifier.weight(1f)) {
                Text("Default Layout")
            }
            FilledTonalButton(onClick = onResetRecommendationPrefs, modifier = Modifier.weight(1f)) {
                Text(if (excludedCount > 0) "Reset Filters ($excludedCount)" else "Reset Filters")
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
fun ForgottenGemsSheet(
    gems: ForgottenGemsResult,
    onPlayTracks: (List<TrackEntity>, String) -> Unit,
    onSavePlaylist: (String, List<TrackEntity>) -> Unit,
    onExcludeTrack: (TrackEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val availableSubgroups = remember(gems) {
        ForgottenGemsSubgroup.entries.filter { (gems.subgroups[it] ?: emptyList()).isNotEmpty() }
    }
    var selectedSubgroup by remember(gems) {
        mutableStateOf(availableSubgroups.firstOrNull() ?: ForgottenGemsSubgroup.NOT_HEARD_30_DAYS)
    }
    val list = gems.subgroups[selectedSubgroup] ?: gems.primaryTracks

    val spacing = LocalVelvetSpacing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xl, vertical = spacing.md)
            .heightIn(max = 640.dp)
            .testTag("forgotten_gems_sheet")
    ) {
        VelvetBottomSheetHeader(
            title = "Rediscover",
            subtitle = gems.explanation,
            onClose = onDismiss
        )
        Spacer(Modifier.height(10.dp))
        if (availableSubgroups.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableSubgroups) { subgroup ->
                    val count = gems.subgroups[subgroup]?.size ?: 0
                    FilterChip(
                        selected = subgroup == selectedSubgroup,
                        onClick = { selectedSubgroup = subgroup },
                        label = { Text("${subgroup.title} ($count)") }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onPlayTracks(list, selectedSubgroup.title); onDismiss() },
                enabled = list.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Play (${list.size})")
            }
            OutlinedButton(
                onClick = { onSavePlaylist("Gems: ${selectedSubgroup.title}", list) },
                enabled = list.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Save Playlist")
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(list.distinctBy { it.id }, key = { "fg_${it.id}" }) { track ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                        AlbumArtwork(track.artworkKey, track.title, Modifier.size(40.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.artist} • ${track.playCount} plays", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        TextButton(onClick = { onExcludeTrack(track) }) { Text("Exclude") }
                    }
                }
            }
        }
    }
}

@Composable
fun LocalRadioSheet(
    tracks: List<TrackEntity>,
    albums: List<AlbumSummary>,
    artists: List<ArtistSummary>,
    genres: List<GenreSummary>,
    playlists: List<PlaylistWithItems>,
    onGenerateRadio: (LocalRadioConfig, Int) -> LocalRadioResult,
    onPlayTracks: (List<TrackEntity>, String) -> Unit,
    onSavePlaylist: (String, List<TrackEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    var seedType by remember { mutableStateOf(LocalRadioSeedType.TRACK) }
    var seedValue by remember(tracks) { mutableStateOf(tracks.firstOrNull()?.id.orEmpty()) }
    var variety by remember { mutableFloatStateOf(0.5f) }
    var discovery by remember { mutableFloatStateOf(0.4f) }
    var seedBump by remember { mutableIntStateOf(0) }

    val seedOptions: List<Pair<String, String>> = remember(seedType, tracks, albums, artists, genres, playlists) {
        when (seedType) {
            LocalRadioSeedType.TRACK -> tracks.take(25).map { it.id to "${it.title} — ${it.artist}" }
            LocalRadioSeedType.ARTIST -> artists.map { it.name to it.name }
            LocalRadioSeedType.ALBUM -> albums.map { it.name to "${it.name} (${it.artist})" }
            LocalRadioSeedType.GENRE -> genres.map { it.name to it.name }
            LocalRadioSeedType.PLAYLIST -> playlists.map { it.playlist.id to it.playlist.name }
        }
    }
    val effectiveSeed = if (seedOptions.any { it.first == seedValue }) seedValue else seedOptions.firstOrNull()?.first.orEmpty()
    val effectiveLabel = seedOptions.firstOrNull { it.first == effectiveSeed }?.second ?: "Library"

    val result = remember(seedType, effectiveSeed, variety, discovery, seedBump) {
        onGenerateRadio(
            LocalRadioConfig(
                seedType = seedType,
                seedValue = effectiveSeed,
                seedLabel = effectiveLabel,
                variety = variety,
                discoveryBalance = discovery
            ),
            seedBump
        )
    }

    val spacing = LocalVelvetSpacing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xl, vertical = spacing.md)
            .heightIn(max = 660.dp)
            .testTag("local_radio_sheet")
    ) {
        VelvetBottomSheetHeader(
            title = "Local Radio",
            subtitle = "Built from your library and play history",
            onClose = onDismiss
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(LocalRadioSeedType.entries) { type ->
                FilterChip(
                    selected = type == seedType,
                    onClick = { seedType = type },
                    label = { Text(type.label) }
                )
            }
        }
        if (seedOptions.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(seedOptions.distinctBy { it.first }, key = { it.first }) { opt ->
                    FilterChip(
                        selected = opt.first == effectiveSeed,
                        onClick = { seedValue = opt.first },
                        label = { Text(opt.second, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Variety (${(variety * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(value = variety, onValueChange = { variety = it }, colors = velvetSliderColors())
        Text("Familiar <-> Discovery (${(discovery * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium)
        Slider(value = discovery, onValueChange = { discovery = it }, colors = velvetSliderColors())

        Text(result.summaryExplanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { onPlayTracks(result.tracks, "$effectiveLabel Radio"); onDismiss() },
                enabled = result.tracks.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Play (${result.tracks.size})")
            }
            OutlinedButton(onClick = { seedBump++ }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Regenerate")
            }
            OutlinedButton(
                onClick = { onSavePlaylist("Radio: $effectiveLabel", result.tracks) },
                enabled = result.tracks.isNotEmpty()
            ) {
                Text("Save")
            }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
            items(result.tracks.distinctBy { it.id }, key = { "lr_${it.id}" }) { track ->
                val reason = result.reasonsByTrackId[track.id] ?: "Library variety"
                Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.artist} • $reason", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(formatDuration(track.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionBuilderAndQuickMixSheet(
    initialTab: Int = 0,
    onGenerateQuickMix: (QuickMixConfig, Int) -> List<TrackEntity>,
    onGenerateSession: (SessionBuilderConfig, Int) -> SessionBuilderResult,
    onPlayTracks: (List<TrackEntity>, String) -> Unit,
    onSavePlaylist: (String, List<TrackEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(initialTab) }
    var quickStrategy by remember { mutableStateOf(QuickMixStrategy.VARIED_DISCOVERY) }
    var targetMinutes by remember { mutableIntStateOf(30) }
    var sessionSource by remember { mutableStateOf(SessionSource.WHOLE_LIBRARY) }
    var familiarity by remember { mutableStateOf(SessionFamiliarity.BALANCED) }
    var avoidRecent by remember { mutableStateOf(true) }
    var preferAlbums by remember { mutableStateOf(false) }
    var seedBump by remember { mutableIntStateOf(0) }

    val quickTracks = remember(quickStrategy, seedBump) {
        onGenerateQuickMix(QuickMixConfig(strategy = quickStrategy), seedBump)
    }
    val sessionResult = remember(targetMinutes, sessionSource, familiarity, avoidRecent, preferAlbums, seedBump) {
        onGenerateSession(
            SessionBuilderConfig(
                targetMinutes = targetMinutes,
                source = sessionSource,
                familiarity = familiarity,
                avoidRecentlyPlayed = avoidRecent,
                preferFullAlbums = preferAlbums
            ),
            seedBump
        )
    }

    val spacing = LocalVelvetSpacing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.xl, vertical = spacing.md)
            .heightIn(max = 660.dp)
            .testTag("session_quickmix_sheet")
    ) {
        VelvetBottomSheetHeader(
            title = if (activeTab == 0) "Quick Mix" else "Session Builder",
            onClose = onDismiss
        )
        PrimaryTabRow(selectedTabIndex = activeTab) {
            Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Quick Mix") })
            Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Session Builder") })
        }
        Spacer(Modifier.height(10.dp))

        if (activeTab == 0) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(QuickMixStrategy.entries) { st ->
                    FilterChip(selected = st == quickStrategy, onClick = { quickStrategy = st }, label = { Text(st.label) })
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(quickStrategy.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(10.dp))
            val totalMs = quickTracks.sumOf { it.durationMs }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onPlayTracks(quickTracks, quickStrategy.label); onDismiss() },
                    enabled = quickTracks.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Play ${quickTracks.size} (${formatDuration(totalMs)})")
                }
                OutlinedButton(onClick = { seedBump++ }) { Icon(Icons.Filled.Refresh, contentDescription = "Regenerate") }
                OutlinedButton(
                    onClick = { onSavePlaylist(quickStrategy.label, quickTracks) },
                    enabled = quickTracks.isNotEmpty()
                ) { Text("Save") }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(quickTracks.distinctBy { it.id }, key = { "qm_${it.id}" }) { t ->
                    Text("${t.title} — ${t.artist} (${formatDuration(t.durationMs)})", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf(15, 30, 45, 60, 90)) { mins ->
                    FilterChip(selected = targetMinutes == mins, onClick = { targetMinutes = mins }, label = { Text("$mins min") })
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SessionFamiliarity.entries) { fam ->
                    FilterChip(selected = familiarity == fam, onClick = { familiarity = fam }, label = { Text(fam.label) })
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Avoid recently played", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = avoidRecent,
                    onCheckedChange = { avoidRecent = it },
                    colors = velvetSwitchColors()
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Prefer cohesive album groups", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = preferAlbums,
                    onCheckedChange = { preferAlbums = it },
                    colors = velvetSwitchColors()
                )
            }
            Text(sessionResult.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onPlayTracks(sessionResult.tracks, "${targetMinutes}m Session"); onDismiss() },
                    enabled = sessionResult.tracks.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Play ${sessionResult.tracks.size} (${formatDuration(sessionResult.actualDurationMs)})")
                }
                OutlinedButton(onClick = { seedBump++ }) { Icon(Icons.Filled.Refresh, contentDescription = "Regenerate") }
                OutlinedButton(
                    onClick = { onSavePlaylist("${targetMinutes}m Session", sessionResult.tracks) },
                    enabled = sessionResult.tracks.isNotEmpty()
                ) { Text("Save") }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(bottom = 20.dp)) {
                items(sessionResult.tracks.distinctBy { it.id }, key = { "sb_${it.id}" }) { t ->
                    Text("${t.title} — ${t.artist} (${formatDuration(t.durationMs)})", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun MusicDnaDetailSheet(
    dna: MusicDnaSnapshot,
    onPlayTopTracks: () -> Unit,
    onDisableInsights: () -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }

    val spacing = LocalVelvetSpacing.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = spacing.xl, vertical = spacing.md)
            .testTag("music_dna_sheet")
    ) {
        VelvetBottomSheetHeader(
            title = "Listening Stats",
            subtitle = "${dna.reportingPeriodLabel} • ${dna.calculationBasis}",
            onClose = onDismiss
        )
        Spacer(Modifier.height(spacing.lg))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Listening Time", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    formatMinutesCompact(dna.listeningMsThisWeek),
                    style = MaterialTheme.typography.titleLarge.withTabularNumerals(),
                    fontWeight = FontWeight.SemiBold
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Total Plays", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${dna.tracksPlayedTotal} (${dna.distinctTracksPlayed} unique)",
                    style = MaterialTheme.typography.titleMedium.withTabularNumerals(),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(12.dp))

        dna.topArtistThisMonth?.let { (artist, plays) ->
            Text("Top Artist: $artist ($plays plays)", style = MaterialTheme.typography.titleSmall)
        }
        dna.topAlbum?.let { (album, plays) ->
            Text("Top Album: $album ($plays plays)", style = MaterialTheme.typography.titleSmall)
        }
        dna.familiarPercentage?.let { pct ->
            Spacer(Modifier.height(6.dp))
            Text("Repeat listens: $pct%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (dna.weekdayMinutes.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Text("This Week", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            val maxMin = dna.weekdayMinutes.maxOf { it.second }.coerceAtLeast(1)
            dna.weekdayMinutes.forEach { (day, mins) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                    Text(day, style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(38.dp))
                    LinearProgressIndicator(
                        progress = { (mins.toFloat() / maxMin).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(VelvetShapes.pill)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("${mins}m", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(34.dp))
                }
            }
        }

        if (dna.topGenres.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Top Genres", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 6.dp)) {
                items(dna.topGenres) { (genre, count) ->
                    Text(
                        text = "$genre ($count)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (dna.topTracks.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Most Played", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { onPlayTopTracks(); onDismiss() }) { Text("Play") }
            }
            dna.topTracks.forEach { track ->
                Text("${track.title} — ${track.artist} (${track.playCount}x)", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { onDisableInsights(); onDismiss() }, modifier = Modifier.weight(1f)) {
                Text("Hide Insights")
            }
            OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Clear History")
            }
        }
        Spacer(Modifier.height(20.dp))
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            shape = VelvetShapes.dialog,
            title = { Text("Clear listening history?") },
            text = { Text("Resets play counts and timestamps on this device. Your audio files stay untouched.") },
            confirmButton = {
                Button(onClick = { confirmClear = false; onClearHistory(); onDismiss() }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun WhyThisDialog(
    card: HomeDiscoveryCard,
    onHideCard: () -> Unit,
    onExcludeLeadArtist: () -> Unit,
    onDisableType: () -> Unit,
    onDismiss: () -> Unit
) {
    val leadArtist = card.tracks.firstOrNull()?.artist?.takeIf { it.isNotBlank() && it != "Unknown Artist" }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        title = { Text(card.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(card.explanation, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = "Generated 100% locally from your indexed track metadata and verified playback history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onHideCard(); onDismiss() }) { Text("Hide") }
                if (leadArtist != null) {
                    TextButton(onClick = { onExcludeLeadArtist(); onDismiss() }) { Text("Exclude $leadArtist") }
                } else {
                    TextButton(onClick = { onDisableType(); onDismiss() }) { Text("Disable") }
                }
            }
        }
    )
}
