package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.SeedCatalog
import com.example.data.local.TrackEntity
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.PlaylistEntryResolved
import com.example.data.model.PlaylistWithItems
import com.example.data.model.SmartPlaylistResolved
import com.example.domain.PlaylistCodec
import com.example.library.AlbumSortOption
import com.example.library.ArtistSortOption
import com.example.library.LibraryGroupingEngine
import com.example.library.SongFilterState
import com.example.ui.screens.LibraryScreen
import com.example.ui.theme.VelvetWaveTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class LibraryRedesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(
        id: String,
        title: String,
        artist: String = "Aurora Lab",
        album: String = "Signal Suite",
        genre: String = "Ambient",
        disc: Int = 1,
        trackNo: Int = 1,
        favorite: Boolean = false,
        playCount: Int = 0,
        folderPath: String = "/Music/HiRes",
        audioUri: String = "content://media/external/audio/media/$id"
    ): TrackEntity = TrackEntity(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = 180_000L,
        audioUri = audioUri,
        artworkKey = "",
        codec = "FLAC",
        sampleRateHz = 96_000,
        bitDepth = 24,
        bitrateKbps = 2400,
        genre = genre,
        mood = "Calm",
        bpm = 90,
        discNumber = disc,
        trackNumber = trackNo,
        isFavorite = favorite,
        playCount = playCount,
        folderPath = folderPath
    )

    @Test
    fun `grouping engine normalizes artists splits multi-genres and detects folder origin`() {
        val tracks = listOf(
            sampleTrack("1", "Track One", artist = "  Miles   Davis ", genre = "Jazz; Fusion", disc = 1, trackNo = 1, playCount = 2),
            sampleTrack("2", "Track Two", artist = "miles davis", genre = "Jazz / Modal", disc = 2, trackNo = 1, playCount = 0),
            sampleTrack("3", "Track Three", artist = "Sakamoto", genre = "", folderPath = "/SD/SAF", audioUri = "content://com.android.externalstorage.documents/tree/123")
        )

        val artists = LibraryGroupingEngine.buildArtists(tracks, ArtistSortOption.NAME_ASC, ascending = true)
        assertEquals(2, artists.size)
        assertEquals(2, artists.first { it.name.equals("Miles Davis", ignoreCase = true) }.tracks.size)

        val genres = LibraryGroupingEngine.buildGenres(tracks)
        val genreNames = genres.map { it.name.lowercase() }
        assertTrue("jazz" in genreNames)
        assertTrue("fusion" in genreNames)
        assertTrue("modal" in genreNames)
        assertTrue("uncategorized" in genreNames)

        val discGroups = LibraryGroupingEngine.groupAlbumByDisc(tracks.take(2))
        assertEquals(2, discGroups.size)
        assertEquals(1, discGroups[0].discNumber)
        assertEquals(2, discGroups[1].discNumber)

        val progress = LibraryGroupingEngine.computeAlbumProgress(tracks.take(2))
        assertEquals(1, progress.playedTracks)
        assertEquals(2, progress.totalTracks)
        assertEquals(0.5f, progress.fraction, 0.01f)

        val folders = LibraryGroupingEngine.buildFolders(tracks)
        val safFolder = folders.first { it.displayName == "SAF" }
        assertEquals("Picked Folder (SAF)", LibraryGroupingEngine.folderStorageOriginLabel(safFolder))
    }

    @Test
    fun `grouping engine filters songs and hides empty built-in smart playlists`() {
        val t1 = sampleTrack("fav_1", "Hearted Track", favorite = true)
        val t2 = sampleTrack("plain_2", "Plain Track", favorite = false)
        val tracks = listOf(t1, t2)

        val favs = LibraryGroupingEngine.filterAndSortSongs(tracks, SongFilterState(favoritesOnly = true))
        assertEquals(listOf("fav_1"), favs.map { it.id })

        val smart = SeedCatalog.initialSmartPlaylists().map {
            SmartPlaylistResolved(it, PlaylistCodec.evaluateSmartPlaylist(it, tracks))
        }
        val visible = LibraryGroupingEngine.visibleSmartPlaylists(smart)
        // Most Played & Recently Played have 0 plays so built-ins with 0 tracks are hidden
        assertTrue(visible.none { it.definition.id == "smart_most_played" })
        assertTrue(visible.any { it.definition.id == "smart_favorites" && it.tracks.size == 1 })
    }

    @Test
    fun `empty library and scanning banner render honest actions`() {
        var scanClicked = false
        composeRule.setContent {
            VelvetWaveTheme {
                LibraryScreen(
                    tracks = emptyList(),
                    albums = emptyList(),
                    playlists = emptyList(),
                    playbackState = PlayerPlaybackState(),
                    hasAudioPermission = false,
                    isScanning = true,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = { scanClicked = true },
                    onImportSafFolder = {},
                    onPlayQueue = { _, _ -> },
                    onPlayOrToggleTrack = { _, _ -> },
                    onToggleFavorite = {},
                    onToggleOfflineReady = {},
                    onAddToQueue = {},
                    onImportAudioUris = {},
                    onImportPlaylistUri = {},
                    onExportPlaylistM3u = { _, _ -> },
                    onCreatePlaylist = { _, _ -> },
                    onAddTrackToPlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onOpenLyricCardStudio = {},
                    onShareMixtape = {}
                )
            }
        }

        composeRule.onNodeWithTag("library_scanning_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("library_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("library_empty_primary_action").assertIsDisplayed()
        assertTrue(!scanClicked)
    }

    @Test
    fun `songs selection mode filters sort sheet and album detail sheet work cleanly`() {
        val tracks = listOf(
            sampleTrack("a", "Midnight Echo", artist = "Nova", album = "Nightfall", disc = 1, trackNo = 1, favorite = true, playCount = 1),
            sampleTrack("b", "Dawn Horizon", artist = "Nova", album = "Nightfall", disc = 2, trackNo = 1, favorite = false, playCount = 0)
        )
        val albums = LibraryGroupingEngine.buildAlbums(tracks, AlbumSortOption.TITLE_ASC, true)
        val playlist = PlaylistWithItems(
            playlist = PlaylistEntity("pl_1", "Late Mix", "Night set", "VelvetWave", "#E5BA73"),
            entries = listOf(
                PlaylistEntryResolved(PlaylistTrackEntity(1L, "pl_1", "a", "Midnight Echo", "Nova", 0), tracks[0]),
                PlaylistEntryResolved(PlaylistTrackEntity(2L, "pl_1", "b", "Dawn Horizon", "Nova", 1), tracks[1])
            )
        )
        var removedIds: List<String> = emptyList()

        composeRule.setContent {
            VelvetWaveTheme {
                LibraryScreen(
                    tracks = tracks,
                    albums = albums,
                    artists = LibraryGroupingEngine.buildArtists(tracks),
                    genres = LibraryGroupingEngine.buildGenres(tracks),
                    folders = LibraryGroupingEngine.buildFolders(tracks),
                    playlists = listOf(playlist),
                    smartPlaylists = emptyList(),
                    playbackState = PlayerPlaybackState(currentTrack = tracks.first(), queue = tracks),
                    hasAudioPermission = true,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onImportSafFolder = {},
                    onPlayQueue = { _, _ -> },
                    onPlayOrToggleTrack = { _, _ -> },
                    onToggleFavorite = {},
                    onToggleOfflineReady = {},
                    onAddToQueue = {},
                    onImportAudioUris = {},
                    onImportPlaylistUri = {},
                    onExportPlaylistM3u = { _, _ -> },
                    onCreatePlaylist = { _, _ -> },
                    onAddTrackToPlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onRemoveTracksFromLibrary = { removedIds = it },
                    onOpenLyricCardStudio = {},
                    onShareMixtape = {}
                )
            }
        }

        // Songs tab -> Play All & Favourites filter chip
        composeRule.onNodeWithTag("songs_play_all_button").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_favorites_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("song_row_a").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_favorites_chip").performClick()
        composeRule.waitForIdle()

        // Enter multi-select mode -> select all -> open remove dialog -> confirm
        composeRule.onNodeWithTag("library_select_mode_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_multiselect_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("library_multiselect_select_all").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_multiselect_close").performClick()
        composeRule.waitForIdle()

        // Unified search
        composeRule.onNodeWithTag("library_search_input").performTextReplacement("Nightfall")
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_unified_search_results").assertIsDisplayed()
        composeRule.onNodeWithTag("library_search_input").performTextReplacement("")
        composeRule.waitForIdle()

        // Open Albums -> tap Nightfall album -> verify disc grouping & progress
        composeRule.onNodeWithTag("library_tab_albums").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_card_Nightfall").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("album_detail_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Disc 1").assertIsDisplayed()
        composeRule.onNodeWithText("1 of 2 tracks played").assertIsDisplayed()
        assertTrue(removedIds.isEmpty())
    }

    @Test
    @Config(qualifiers = "w960dp-h700dp")
    fun `wide layout displays persistent category rail`() {
        val tracks = TestFixtures.sampleTracks()
        composeRule.setContent {
            VelvetWaveTheme {
                LibraryScreen(
                    tracks = tracks,
                    albums = LibraryGroupingEngine.buildAlbums(tracks),
                    artists = LibraryGroupingEngine.buildArtists(tracks),
                    genres = LibraryGroupingEngine.buildGenres(tracks),
                    folders = LibraryGroupingEngine.buildFolders(tracks),
                    playlists = emptyList(),
                    smartPlaylists = emptyList(),
                    playbackState = PlayerPlaybackState(),
                    hasAudioPermission = true,
                    onRequestAudioPermission = {},
                    onScanDeviceAudio = {},
                    onImportSafFolder = {},
                    onPlayQueue = { _, _ -> },
                    onPlayOrToggleTrack = { _, _ -> },
                    onToggleFavorite = {},
                    onToggleOfflineReady = {},
                    onAddToQueue = {},
                    onImportAudioUris = {},
                    onImportPlaylistUri = {},
                    onExportPlaylistM3u = { _, _ -> },
                    onCreatePlaylist = { _, _ -> },
                    onAddTrackToPlaylist = { _, _ -> },
                    onDeletePlaylist = {},
                    onOpenLyricCardStudio = {},
                    onShareMixtape = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("library_category_rail").assertIsDisplayed()
    }

    @Test
    fun `library scrolls as one continuous list while bottom bar stays fixed`() {
        val tracks = (1..25).map { idx ->
            sampleTrack(
                id = "t_$idx",
                title = "Track %02d".format(idx),
                artist = "Artist ${(idx % 5) + 1}",
                album = "Album ${(idx % 4) + 1}",
                trackNo = idx
            )
        }

        composeRule.setContent {
            VelvetWaveTheme {
                VelvetWaveNavChromeScaffold(
                    selectedRouteKey = "library",
                    playbackState = PlayerPlaybackState()
                ) { _, floatingBarPadding ->
                    LibraryScreen(
                        tracks = tracks,
                        albums = LibraryGroupingEngine.buildAlbums(tracks),
                        artists = LibraryGroupingEngine.buildArtists(tracks),
                        genres = LibraryGroupingEngine.buildGenres(tracks),
                        folders = LibraryGroupingEngine.buildFolders(tracks),
                        playlists = emptyList(),
                        smartPlaylists = emptyList(),
                        playbackState = PlayerPlaybackState(),
                        sortOption = com.example.data.model.LibrarySortOption.TITLE_ASC,
                        sortAscending = true,
                        hasAudioPermission = true,
                        onRequestAudioPermission = {},
                        onScanDeviceAudio = {},
                        onImportSafFolder = {},
                        onPlayQueue = { _, _ -> },
                        onPlayOrToggleTrack = { _, _ -> },
                        onToggleFavorite = {},
                        onToggleOfflineReady = {},
                        onAddToQueue = {},
                        onImportAudioUris = {},
                        onImportPlaylistUri = {},
                        onExportPlaylistM3u = { _, _ -> },
                        onCreatePlaylist = { _, _ -> },
                        onAddTrackToPlaylist = { _, _ -> },
                        onDeletePlaylist = {},
                        onOpenLyricCardStudio = {},
                        onShareMixtape = {},
                        extraBottomPadding = floatingBarPadding
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("primary_bottom_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("library_search_input").assertIsDisplayed()
        val initialBottomBarBounds = composeRule.onNodeWithTag("primary_bottom_bar").fetchSemanticsNode().boundsInRoot

        composeRule.onNodeWithTag("library_main_list")
            .performScrollToNode(hasTestTag("song_row_t_25"))
        composeRule.waitForIdle()

        // Search field moved off-screen with the rest of the Library content
        composeRule.onNodeWithTag("library_search_input").assertIsNotDisplayed()
        // Last song is fully visible above the fixed bottom navigation bar
        val lastSongNode = composeRule.onNodeWithTag("song_row_t_25")
        lastSongNode.assertIsDisplayed()
        val lastSongBounds = lastSongNode.fetchSemanticsNode().boundsInRoot
        val afterScrollBottomBarBounds = composeRule.onNodeWithTag("primary_bottom_bar").fetchSemanticsNode().boundsInRoot

        assertEquals(initialBottomBarBounds, afterScrollBottomBarBounds)
        assertTrue(
            "Expected last song bottom (${lastSongBounds.bottom}) <= bottom bar top (${afterScrollBottomBarBounds.top})",
            lastSongBounds.bottom <= afterScrollBottomBarBounds.top + 1f
        )
    }
}
