package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import com.example.ui.components.VelvetDropdownMenu
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.PlayerPlaybackState
import com.example.home.AlbumJourneyItem
import com.example.home.ContinueListeningCandidate
import com.example.home.DiscoveryExperienceKind
import com.example.home.HomeCollectionPreviewItem
import com.example.home.HomeDiscoveryCard
import com.example.home.HomeQuickActionId
import com.example.home.HomeWidthBand
import com.example.home.LibraryHealthSummary
import com.example.home.MusicDnaSnapshot
import com.example.home.TimeCapsuleResult
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.FormatBadgePill
import com.example.ui.components.TrackRowItem
import com.example.ui.components.VelvetIndeterminateWavyProgress
import com.example.ui.components.VelvetLoadingIndicator
import com.example.ui.components.VelvetWavyLinearProgress
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.LocalVelvetSemanticColors
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.VelvetShapes

@Composable
fun HomeTopBar(
    totalTracks: Int,
    losslessCount: Int,
    compactHeight: Boolean,
    onOpenSearch: () -> Unit,
    onOpenCustomize: () -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(if (compactHeight) 36.dp else 42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(if (compactHeight) 20.dp else 22.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    style = if (compactHeight) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        totalTracks == 0 -> "Local music player"
                        losslessCount > 0 -> "$totalTracks songs • $losslessCount lossless"
                        else -> "$totalTracks songs"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            IconButton(
                onClick = onOpenSearch,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_search_button")
            ) {
                Icon(Icons.Filled.Search, contentDescription = "Search local library")
            }
            IconButton(
                onClick = onOpenCustomize,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("home_customize_button")
            ) {
                Icon(Icons.Filled.DashboardCustomize, contentDescription = "Customize Home")
            }
            IconButton(
                onClick = onOpenEqualizer,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("discover_eq_button")
            ) {
                Icon(Icons.Filled.Tune, contentDescription = "Equalizer")
            }
        }
    }
}

@Composable
fun StartupLoadingCard(
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_startup_loading")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Loading library",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Reading saved songs and queue",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            VelvetIndeterminateWavyProgress(
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun StageAEmptyCard(
    isScanning: Boolean,
    hasAudioPermission: Boolean,
    onScanOrRequestPermission: () -> Unit,
    onPickFolder: () -> Unit,
    onPickFiles: () -> Unit,
    modifier: Modifier = Modifier,
    isLowEndDevice: Boolean = false
) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_stage_a_empty")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LibraryMusic,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.discover_empty_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.discover_empty_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isScanning) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        VelvetLoadingIndicator(modifier = Modifier.size(28.dp))
                        Text(
                            text = "Scanning for audio…",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    VelvetIndeterminateWavyProgress(
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Songs appear as they are found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Button(
                    onClick = onScanOrRequestPermission,
                    shape = VelvetShapes.pill,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("scan_device_audio_button")
                ) {
                    Text(
                        if (hasAudioPermission) stringResource(R.string.action_scan_device)
                        else "Allow Audio Access & Scan",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilledTonalButton(
                        onClick = onPickFolder,
                        shape = VelvetShapes.pill,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("pick_folder_button")
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_pick_folder), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = onPickFiles,
                        shape = VelvetShapes.pill,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("pick_files_button")
                    ) {
                        Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_pick_files), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun StageBGuidanceCard(
    randomAlbum: AlbumSummary?,
    statsTrackingEnabled: Boolean,
    onPlayRandomAlbum: (AlbumSummary) -> Unit,
    onOpenQuickMix: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_stage_b_guidance")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = if (statsTrackingEnabled) "Start playing to fill Home" else "Listening history paused",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (statsTrackingEnabled) {
                    "Recently played songs, mixes, and stats appear here once you listen."
                } else {
                    "History tracking is off in Privacy settings."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (randomAlbum != null && randomAlbum.tracks.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = { onPlayRandomAlbum(randomAlbum) },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Album, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play ${randomAlbum.name}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(
                    onClick = onOpenQuickMix,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("Quick Mix", maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun ContinueListeningHeroCard(
    candidate: ContinueListeningCandidate,
    playbackState: PlayerPlaybackState,
    compactDensity: Boolean,
    onCardClick: () -> Unit,
    onResumeOrToggle: () -> Unit,
    onOpenAlbum: () -> Unit,
    modifier: Modifier = Modifier
) {
    val spacing = LocalVelvetSpacing.current
    val motion = LocalVelvetMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered = if (motion.isLowEndDevice) {
        false
    } else {
        interactionSource.collectIsHoveredAsState().value
    }
    val isCurrent = playbackState.currentTrack?.id == candidate.track.id
    val isPlaying = isCurrent && playbackState.isPlaying

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (isHovered) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        border = if (isCurrent) {
            BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
            )
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .then(if (motion.isLowEndDevice) Modifier else Modifier.hoverable(interactionSource = interactionSource))
            .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), onClick = onCardClick)
            .testTag("discover_hero_card")
    ) {
        Column(modifier = Modifier.padding(if (compactDensity) spacing.md else spacing.lg)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = candidate.contextLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                if (!candidate.isFileAvailable) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Unavailable file",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "File unavailable",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                } else if (candidate.queueCount > 1) {
                    Text(
                        text = "${candidate.queueCount} in queue",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                AlbumArtwork(
                    artworkKey = candidate.track.artworkKey,
                    contentDescription = candidate.track.title,
                    modifier = Modifier.size(if (compactDensity) 60.dp else 72.dp),
                    shape = MaterialTheme.shapes.medium,
                    targetSizePx = 192
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = candidate.track.title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${candidate.track.artist} • ${candidate.track.album}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    FormatBadgePill(
                        codec = candidate.track.codec,
                        sampleRateHz = candidate.track.sampleRateHz,
                        bitDepth = candidate.track.bitDepth,
                        bitrateKbps = candidate.track.bitrateKbps,
                        compact = true,
                        isLive = isPlaying
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (candidate.isFileAvailable) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        .clickable(enabled = candidate.isFileAvailable, onClick = onResumeOrToggle)
                        .testTag("hero_play_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Resume",
                        tint = if (candidate.isFileAvailable) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (candidate.progressFraction > 0.02f) {
                Spacer(Modifier.height(10.dp))
                VelvetWavyLinearProgress(
                    progress = { candidate.progressFraction.coerceIn(0f, 1f) },
                    isPlaying = isPlaying,
                    height = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "${formatDuration(candidate.savedPositionMs)} / ${formatDuration(candidate.track.durationMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(
                        onClick = onOpenAlbum,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = "Open album",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionsSection(
    actions: List<HomeQuickActionId>,
    playableTrackCount: Int,
    hasActiveQueue: Boolean,
    widthBand: HomeWidthBand,
    onActionClick: (HomeQuickActionId) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        Text(
            text = "Quick Actions",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        val columns = if (widthBand == HomeWidthBand.COMPACT) 2 else 4
        val chunked = remember(actions, columns) { actions.take(4).chunked(columns) }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            chunked.forEach { rowItems ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowItems.forEach { action ->
                        val enabled = when (action) {
                            HomeQuickActionId.SHUFFLE_ALL -> playableTrackCount >= 1
                            HomeQuickActionId.QUICK_MIX -> playableTrackCount >= 2
                            HomeQuickActionId.LOCAL_RADIO -> playableTrackCount >= 3
                            HomeQuickActionId.OPEN_QUEUE -> true
                        }
                        val icon = when (action) {
                            HomeQuickActionId.SHUFFLE_ALL -> Icons.Filled.Shuffle
                            HomeQuickActionId.QUICK_MIX -> Icons.Filled.AutoAwesome
                            HomeQuickActionId.LOCAL_RADIO -> Icons.Filled.Radio
                            HomeQuickActionId.OPEN_QUEUE -> Icons.AutoMirrored.Filled.QueueMusic
                        }
                        val sub = when {
                            action == HomeQuickActionId.QUICK_MIX && playableTrackCount < 2 -> "Needs 2+ tracks"
                            action == HomeQuickActionId.LOCAL_RADIO && playableTrackCount < 3 -> "Needs 3+ tracks"
                            action == HomeQuickActionId.OPEN_QUEUE && !hasActiveQueue -> "Queue is empty"
                            else -> action.subtitle
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (enabled) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .weight(1f)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable(enabled = enabled) { onActionClick(action) }
                                .testTag("quick_action_${action.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = action.title,
                                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = action.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun MadeForYouSection(
    cards: List<HomeDiscoveryCard>,
    widthBand: HomeWidthBand,
    onPlayCard: (HomeDiscoveryCard) -> Unit,
    onOpenCardDetail: (HomeDiscoveryCard) -> Unit,
    onWhyThis: (HomeDiscoveryCard) -> Unit,
    onRefresh: () -> Unit,
    onHideCard: (HomeDiscoveryCard) -> Unit,
    onDisableType: (HomeDiscoveryCard) -> Unit,
    modifier: Modifier = Modifier
) {
    val uniqueCards = remember(cards) { cards.distinctBy { it.id } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Mixes",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = onRefresh,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Refresh")
            }
        }

        if (widthBand == HomeWidthBand.COMPACT) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(
                    items = uniqueCards,
                    key = { it.id },
                    contentType = { "discovery_mix_card" }
                ) { card ->
                    DiscoveryMixCardItem(
                        card = card,
                        onPlay = { onPlayCard(card) },
                        onOpenDetail = { onOpenCardDetail(card) },
                        onWhyThis = { onWhyThis(card) },
                        onRefresh = onRefresh,
                        onHideCard = { onHideCard(card) },
                        onDisableType = { onDisableType(card) },
                        modifier = Modifier.width(236.dp)
                    )
                }
            }
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                uniqueCards.take(3).forEach { card ->
                    DiscoveryMixCardItem(
                        card = card,
                        onPlay = { onPlayCard(card) },
                        onOpenDetail = { onOpenCardDetail(card) },
                        onWhyThis = { onWhyThis(card) },
                        onRefresh = onRefresh,
                        onHideCard = { onHideCard(card) },
                        onDisableType = { onDisableType(card) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoveryMixCardItem(
    card: HomeDiscoveryCard,
    onPlay: () -> Unit,
    onOpenDetail: () -> Unit,
    onWhyThis: () -> Unit,
    onRefresh: () -> Unit,
    onHideCard: () -> Unit,
    onDisableType: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    val motion = LocalVelvetMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered = if (motion.isLowEndDevice) {
        false
    } else {
        interactionSource.collectIsHoveredAsState().value
    }
    val tagId = when {
        card.id == "mix_daily_velvet" -> "mix_card_mix_daily_velvet"
        else -> "mix_card_${card.id}"
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (isHovered) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .then(if (motion.isLowEndDevice) Modifier else Modifier.hoverable(interactionSource = interactionSource))
            .clickable(interactionSource = interactionSource, indication = androidx.compose.material3.ripple(), onClick = onOpenDetail)
            .testTag(tagId)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(modifier = Modifier.fillMaxWidth()) {
                AlbumArtwork(
                    artworkKey = card.artworkKeys.firstOrNull().orEmpty(),
                    contentDescription = card.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp),
                    shape = MaterialTheme.shapes.medium,
                    targetSizePx = 280
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = card.kind.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Box(modifier = Modifier.align(Alignment.TopEnd)) {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = "Card options",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    VelvetDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Why this?") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onWhyThis()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Refresh mix") },
                            leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onRefresh()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Hide this card") },
                            leadingIcon = { Icon(Icons.Filled.VisibilityOff, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onHideCard()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Disable ${card.kind.badge} suggestions") },
                            leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onDisableType()
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = card.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = card.explanation.ifBlank { card.subtitle },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (card.tracks.isNotEmpty()) {
                        "${card.tracks.size} tracks • ${formatDuration(card.totalDurationMs)}"
                    } else {
                        "Customize"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FilledTonalButton(
                    onClick = if (card.tracks.isNotEmpty() && !card.isActionableOnly) onPlay else onOpenDetail,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    shape = VelvetShapes.pill,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (card.tracks.isNotEmpty() && !card.isActionableOnly) Icons.Filled.PlayArrow else Icons.Filled.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (card.tracks.isNotEmpty() && !card.isActionableOnly) "Play" else "Build",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
fun RecentlyPlayedSection(
    tracks: List<TrackEntity>,
    onPlayTrack: (TrackEntity) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onExcludeTrack: (TrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val uniqueTracks = remember(tracks) { tracks.distinctBy { it.id } }
    val isLowEnd = LocalVelvetMotion.current.isLowEndDevice
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        Text(
            text = "Recently Played",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(
                items = uniqueTracks,
                key = { "recent_played_${it.id}" },
                contentType = { "recent_played_card" }
            ) { track ->
                var menuOpen by remember { mutableStateOf(false) }
                val cardInteraction = remember { MutableInteractionSource() }
                val isHovered = if (isLowEnd) {
                    false
                } else {
                    cardInteraction.collectIsHoveredAsState().value
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = if (isHovered) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .width(156.dp)
                        .clip(MaterialTheme.shapes.large)
                        .then(if (isLowEnd) Modifier else Modifier.hoverable(interactionSource = cardInteraction))
                        .clickable(interactionSource = cardInteraction, indication = androidx.compose.material3.ripple()) { onPlayTrack(track) }
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            AlbumArtwork(
                                artworkKey = track.artworkKey,
                                contentDescription = track.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(92.dp),
                                shape = MaterialTheme.shapes.small,
                                targetSizePx = 220
                            )
                            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                                IconButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "Options", modifier = Modifier.size(18.dp))
                                }
                                VelvetDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Play Next") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
                                        onClick = { menuOpen = false; onPlayNext(track) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Add to Queue") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                                        onClick = { menuOpen = false; onAddToQueue(track) }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Exclude from suggestions") },
                                        leadingIcon = { Icon(Icons.Filled.VisibilityOff, contentDescription = null) },
                                        onClick = { menuOpen = false; onExcludeTrack(track) }
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CollectionsPreviewSection(
    collections: List<HomeCollectionPreviewItem>,
    onOpenCollection: (HomeCollectionPreviewItem) -> Unit,
    onPlayCollection: (HomeCollectionPreviewItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val uniqueCollections = remember(collections) { collections.distinctBy { it.id } }
    val isLowEnd = LocalVelvetMotion.current.isLowEndDevice
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        Text(
            text = "Collections",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(
                items = uniqueCollections,
                key = { it.id },
                contentType = { "collection_preview_card" }
            ) { col ->
                val cardInteraction = remember { MutableInteractionSource() }
                val isHovered = if (isLowEnd) {
                    false
                } else {
                    cardInteraction.collectIsHoveredAsState().value
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = if (isHovered) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .width(176.dp)
                        .clip(MaterialTheme.shapes.large)
                        .then(if (isLowEnd) Modifier else Modifier.hoverable(interactionSource = cardInteraction))
                        .clickable(interactionSource = cardInteraction, indication = androidx.compose.material3.ripple()) { onOpenCollection(col) }
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = if (col.isFavorites) Icons.Filled.Favorite else Icons.AutoMirrored.Filled.PlaylistPlay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = { onPlayCollection(col) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "Play ${col.title}")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = col.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = col.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AlbumJourneySection(
    journeys: List<AlbumJourneyItem>,
    onResumeAlbum: (AlbumJourneyItem) -> Unit,
    onToggleComplete: (AlbumJourneyItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val uniqueJourneys = remember(journeys) { journeys.distinctBy { "${it.album.name}_${it.album.artist}" } }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier) {
        Text(
            text = "Albums in Progress",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(
                items = uniqueJourneys,
                key = { "${it.album.name}_${it.album.artist}" },
                contentType = { "album_journey_card" }
            ) { journey ->
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.width(248.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AlbumArtwork(
                                artworkKey = journey.album.artworkKey,
                                contentDescription = journey.album.name,
                                modifier = Modifier.size(52.dp),
                                shape = MaterialTheme.shapes.small,
                                targetSizePx = 144
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = journey.album.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${journey.playedTrackCount}/${journey.totalTrackCount} tracks heard",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        VelvetWavyLinearProgress(
                            progress = { journey.progressFraction },
                            isPlaying = false,
                            height = 5.dp,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            TextButton(
                                onClick = { onToggleComplete(journey) },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (journey.isMarkedComplete) "Completed" else "Mark done", style = MaterialTheme.typography.labelSmall)
                            }
                            FilledTonalButton(
                                onClick = { onResumeAlbum(journey) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = VelvetShapes.pill,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Resume", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TimeCapsuleSection(
    capsule: TimeCapsuleResult,
    onPlayCapsule: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_time_capsule_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = capsule.periodLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${if (capsule.tracks.size == 1) "1 song" else "${capsule.tracks.size} songs"} from ${capsule.historicalDateLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            FilledTonalButton(onClick = onPlayCapsule, shape = VelvetShapes.pill) {
                Text("Play")
            }
        }
    }
}

@Composable
fun ListeningInsightsCard(
    dna: MusicDnaSnapshot,
    onOpenFullDna: () -> Unit,
    onDisableInsights: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onOpenFullDna)
            .testTag("home_listening_insights_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Insights, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Listening Stats • ${dna.reportingPeriodLabel}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onDisableInsights, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("Hide", style = MaterialTheme.typography.labelSmall)
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricPill(
                    label = "This Week",
                    value = formatMinutesCompact(dna.listeningMsThisWeek),
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "Top Artist",
                    value = dna.topArtistThisMonth?.first ?: "—",
                    modifier = Modifier.weight(1f)
                )
                MetricPill(
                    label = "Played",
                    value = "${dna.distinctTracksPlayed} songs",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun LibraryHealthCard(
    health: LibraryHealthSummary,
    onRescanLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalVelvetSemanticColors.current
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .fillMaxWidth()
            .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .testTag("home_library_health_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = semantic.warning
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Library Check", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = health.summaryLines.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onRescanLibrary) {
                Text("Rescan")
            }
        }
    }
}

@Composable
fun RecentlyAddedTrackRow(
    track: TrackEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isUnavailable: Boolean,
    onPlayOrToggle: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onExcludeTrack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    TrackRowItem(
        track = track,
        isCurrent = isCurrent,
        isPlaying = isPlaying,
        onClick = onPlayOrToggle,
        onToggleFavorite = onToggleFavorite,
        trailingAction = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isUnavailable) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = "Unavailable file",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Track actions")
                    }
                    VelvetDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Play Next") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
                            onClick = { menuOpen = false; onPlayNext() }
                        )
                        DropdownMenuItem(
                            text = { Text("Add to Queue") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                            onClick = { menuOpen = false; onAddToQueue() }
                        )
                        DropdownMenuItem(
                            text = { Text("Exclude from suggestions") },
                            leadingIcon = { Icon(Icons.Filled.VisibilityOff, contentDescription = null) },
                            onClick = { menuOpen = false; onExcludeTrack() }
                        )
                    }
                }
            }
        },
        modifier = modifier.testTag("discover_track_${track.id}")
    )
}

fun formatMinutesCompact(ms: Long): String {
    val totalMin = (ms / 60_000L).toInt()
    return when {
        totalMin >= 60 -> "${totalMin / 60}h ${totalMin % 60}m"
        totalMin > 0 -> "${totalMin}m"
        ms > 0L -> "<1m"
        else -> "0m"
    }
}
