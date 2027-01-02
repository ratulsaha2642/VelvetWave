package com.example

import android.Manifest
import android.app.Activity
import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.VelvetShapes
import com.example.ui.theme.velvetNavigationBarItemColors
import com.example.ui.theme.velvetNavigationDrawerItemColors
import com.example.ui.theme.velvetNavigationRailItemColors
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.PlaybackProgress
import com.example.domain.IncomingAudioIntentParser
import com.example.home.HomeWidthBand
import com.example.player.MediaNotificationManager
import com.example.settings.AppStartBehavior
import com.example.settings.NavigationLayoutPref
import com.example.ui.VelvetWaveViewModel
import com.example.ui.components.AlbumArtwork
import com.example.ui.components.MiniPlayerBar
import com.example.ui.home.QueueSafetyDialog
import com.example.ui.screens.CollectionDetailSheet
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EqualizerSheet
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ListeningStatsSheet
import com.example.ui.screens.LyricCardStudioSheet
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TrackTagEditorSheet
import com.example.ui.theme.LocalVelvetMotion
import com.example.ui.theme.LocalVelvetSpacing
import com.example.ui.theme.VelvetWaveTheme
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

@Serializable object DiscoverRoute
@Serializable object LibraryRoute
@Serializable object SettingsRoute

internal data class NavDestinationItem(
    val route: Any,
    val routeKey: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private enum class NavChromeMode {
    BOTTOM_BAR,
    RAIL,
    SIDEBAR
}

class MainActivity : ComponentActivity() {
    private var openNowPlayingRequestCount by mutableIntStateOf(0)
    private var incomingAudioUri by mutableStateOf<Uri?>(null)
    private var incomingAudioRequestId by mutableIntStateOf(0)
    private var pendingMediaSearchQuery by mutableStateOf<String?>(null)
    private var pendingMediaSearchRequestId by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        setContent {
            val vm: VelvetWaveViewModel = viewModel()
            VelvetWaveRoot(
                vm = vm,
                openNowPlayingSignal = openNowPlayingRequestCount,
                incomingAudioUri = incomingAudioUri,
                incomingAudioRequestId = incomingAudioRequestId,
                mediaSearchQuery = pendingMediaSearchQuery,
                mediaSearchRequestId = pendingMediaSearchRequestId
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(MediaNotificationManager.EXTRA_OPEN_NOW_PLAYING, false) == true) {
            openNowPlayingRequestCount++
        }
        IncomingAudioIntentParser.extractAudioUri(intent)?.let { uri ->
            incomingAudioUri = uri
            incomingAudioRequestId++
        }
        if (intent?.action == MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH) {
            val query = intent.getStringExtra(SearchManager.QUERY)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: intent.getStringExtra(MediaStore.EXTRA_MEDIA_TITLE)?.trim()?.takeIf { it.isNotEmpty() }
                ?: intent.getStringExtra(MediaStore.EXTRA_MEDIA_ARTIST)?.trim()?.takeIf { it.isNotEmpty() }
                ?: intent.getStringExtra(MediaStore.EXTRA_MEDIA_ALBUM)?.trim().orEmpty()
            pendingMediaSearchQuery = query
            pendingMediaSearchRequestId++
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VelvetWaveRoot(
    vm: VelvetWaveViewModel,
    openNowPlayingSignal: Int = 0,
    incomingAudioUri: Uri? = null,
    incomingAudioRequestId: Int = 0,
    mediaSearchQuery: String? = null,
    mediaSearchRequestId: Int = 0
) {
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> vm.onUiLifecycleChanged(true)
                Lifecycle.Event.ON_STOP -> vm.onUiLifecycleChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val settings by vm.settings.collectAsStateWithLifecycle()
    val settingsLoaded by vm.settingsLoaded.collectAsStateWithLifecycle()
    val tracksLoaded by vm.tracksLoaded.collectAsStateWithLifecycle()
    val startupQueueRestored by vm.startupQueueRestored.collectAsStateWithLifecycle()
    val albumPalette by vm.albumPalette.collectAsStateWithLifecycle()
    val playbackState by vm.playbackState.collectAsStateWithLifecycle()
    val lyricCardDraft by vm.lyricCardDraft.collectAsStateWithLifecycle()
    val editingTrackTags by vm.editingTrackTags.collectAsStateWithLifecycle()
    val collectionDetail by vm.collectionDetail.collectAsStateWithLifecycle()
    val pendingQueueConfirmation by vm.pendingQueueConfirmation.collectAsStateWithLifecycle()
    val hasAudioPermission by vm.hasAudioPermission.collectAsStateWithLifecycle()
    val isScanning by vm.isScanning.collectAsStateWithLifecycle()

    var showNowPlaying by remember { mutableStateOf(false) }
    var showEqualizer by remember { mutableStateOf(false) }
    var showStats by remember { mutableStateOf(false) }
    var showSupportingQueuePane by remember { mutableStateOf(true) }
    var appliedStartupAction by remember { mutableStateOf(false) }
    var requestedNotificationPermission by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Playback works with or without notification permission; status reflects in Settings */ }
    )

    LaunchedEffect(playbackState.isPlaying) {
        if (
            playbackState.isPlaying &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !requestedNotificationPermission &&
            !MediaNotificationManager.hasNotificationPermission(view.context)
        ) {
            requestedNotificationPermission = true
            runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    LaunchedEffect(openNowPlayingSignal, playbackState.currentTrack) {
        if (openNowPlayingSignal > 0 && playbackState.currentTrack != null) {
            showNowPlaying = true
        }
    }

    LaunchedEffect(incomingAudioRequestId) {
        val uri = incomingAudioUri
        if (incomingAudioRequestId > 0 && uri != null) {
            vm.playExternalAudioUri(uri) {
                showNowPlaying = true
            }
        }
    }

    LaunchedEffect(mediaSearchRequestId, tracksLoaded) {
        val query = mediaSearchQuery
        if (mediaSearchRequestId > 0 && query != null && tracksLoaded) {
            vm.playFromSearchQuery(query) {
                showNowPlaying = true
            }
        }
    }

    DisposableEffect(settings.keepScreenOnWhilePlaying, playbackState.isPlaying) {
        val window = (view.context as? Activity)?.window
        if (settings.keepScreenOnWhilePlaying && playbackState.isPlaying) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    LaunchedEffect(settingsLoaded, startupQueueRestored, settings.startBehavior, settings.lastVisitedRoute) {
        if (!appliedStartupAction && settingsLoaded) {
            if (settings.startBehavior == AppStartBehavior.NOW_PLAYING && !startupQueueRestored) {
                return@LaunchedEffect
            }
            appliedStartupAction = true
            when (settings.startBehavior) {
                AppStartBehavior.HOME -> Unit
                AppStartBehavior.NOW_PLAYING -> if (playbackState.currentTrack != null) showNowPlaying = true
                AppStartBehavior.LAST_PLAYED_PLAYLIST -> navController.navigate(LibraryRoute) { launchSingleTop = true }
                AppStartBehavior.LAST_VISITED -> {
                    val dest: Any? = when (settings.lastVisitedRoute) {
                        "library" -> LibraryRoute
                        "settings" -> SettingsRoute
                        else -> null
                    }
                    if (dest != null) navController.navigate(dest) { launchSingleTop = true }
                }
            }
        }
    }

    val navItems = remember {
        listOf(
            NavDestinationItem(DiscoverRoute, "discover", R.string.nav_discover, Icons.Filled.Home, Icons.Outlined.Home, "nav_discover"),
            NavDestinationItem(LibraryRoute, "library", R.string.nav_library, Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library"),
            NavDestinationItem(SettingsRoute, "settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
        )
    }

    LaunchedEffect(playbackState.currentTrack, showNowPlaying) {
        if (showNowPlaying && playbackState.currentTrack == null) {
            showNowPlaying = false
        }
    }

    fun openNowPlayingIfReady() {
        if (vm.playbackState.value.currentTrack != null) {
            showNowPlaying = true
        }
    }

    fun openNowPlayingOrResumeHero() {
        if (vm.playbackState.value.currentTrack == null && vm.homeDashboardState.value.continueListening != null) {
            vm.resumeContinueListening(view)
        }
        openNowPlayingIfReady()
    }

    fun navigateToItem(item: NavDestinationItem) {
        vm.haptics.tick(view)
        vm.updateLastVisitedRoute(item.routeKey)
        navController.navigate(item.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    VelvetWaveTheme(
        themeMode = settings.themeMode,
        artworkPalette = albumPalette,
        ecoMode = settings.ecoHiFiMode,
        dynamicColorEnabled = settings.dynamicColorEnabled,
        customAccentArgb = settings.customAccentArgb,
        cardShapeStyle = settings.cardShapeStyle,
        interfaceDensity = settings.interfaceDensity,
        fontPreference = settings.fontPreference,
        followSystemFontScale = settings.followSystemFontScale,
        customTextScale = settings.customTextScale,
        appLanguage = settings.appLanguage,
        followSystemLanguage = settings.followSystemLanguage,
        reduceMotion = settings.reduceMotion,
        disableAnimations = settings.disableAnimations,
        highContrastAppearance = settings.highContrastAppearance,
        isLowEndDevice = vm.performanceProfile.isLowEnd,
        isExtremeLowEnd = vm.performanceProfile.isExtremeLow
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onKeyEvent { keyEvent ->
                    if (settings.keyboardShortcutsEnabled && keyEvent.type == KeyEventType.KeyDown) {
                        when {
                            keyEvent.key == Key.Spacebar || keyEvent.key == Key.MediaPlayPause -> {
                                vm.togglePlayPause(view)
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.DirectionRight -> {
                                vm.skipNext(view)
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.DirectionLeft -> {
                                vm.skipPrevious(view)
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.E -> {
                                showEqualizer = !showEqualizer
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.F -> {
                                navController.navigate(LibraryRoute) { launchSingleTop = true }
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.L -> {
                                if (playbackState.currentTrack != null) showNowPlaying = !showNowPlaying
                                true
                            }
                            keyEvent.isCtrlPressed && keyEvent.key == Key.Comma -> {
                                navController.navigate(SettingsRoute) { launchSingleTop = true }
                                true
                            }
                            else -> false
                        }
                    } else false
                }
        ) {
            val selectedRouteKey = when {
                currentDestination?.hasRoute(LibraryRoute::class) == true -> "library"
                currentDestination?.hasRoute(SettingsRoute::class) == true -> "settings"
                else -> "discover"
            }

            val motion = LocalVelvetMotion.current
            val nowPlayingExpanded = showNowPlaying && playbackState.currentTrack != null
            DisposableEffect(nowPlayingExpanded) {
                vm.setNowPlayingExpanded(nowPlayingExpanded)
                onDispose {
                    if (nowPlayingExpanded) vm.setNowPlayingExpanded(false)
                }
            }
            VelvetWaveNavChromeScaffold(
                navItems = navItems,
                selectedRouteKey = selectedRouteKey,
                navigationLayoutPref = settings.navigationLayoutPref,
                playbackState = playbackState,
                progressFlow = vm.playbackProgress,
                showNowPlaying = nowPlayingExpanded,
                showSupportingQueuePane = showSupportingQueuePane,
                snackbarHostState = snackbarHostState,
                onSelectNavItem = ::navigateToItem,
                onExpandNowPlaying = { openNowPlayingIfReady() },
                onTogglePlayPause = { vm.togglePlayPause(view) },
                onSkipNext = { vm.skipNext(view) },
                onSkipPrevious = { vm.skipPrevious(view) },
                onSeekTo = { posMs -> vm.seekTo(posMs, true, view) },
                onToggleQueuePane = { showSupportingQueuePane = !showSupportingQueuePane },
                onJumpToQueueIndex = { idx -> vm.playQueue(playbackState.queue, idx, view) },
                miniPlayerSwipeSkip = settings.miniPlayerSwipeSkip
            ) { widthBand, floatingBarPadding ->
                val instantNav = motion.disableAnimations || motion.isExtremeLowEnd
                val navFadeMs = if (motion.isReduced || motion.isLowEndDevice) 110 else 180
                NavHost(
                    navController = navController,
                    startDestination = DiscoverRoute,
                    enterTransition = { if (instantNav) EnterTransition.None else fadeIn(tween(navFadeMs, easing = FastOutSlowInEasing)) },
                    exitTransition = { if (instantNav) ExitTransition.None else fadeOut(tween((navFadeMs * 0.75f).toInt(), easing = FastOutLinearInEasing)) },
                    popEnterTransition = { if (instantNav) EnterTransition.None else fadeIn(tween(navFadeMs, easing = FastOutSlowInEasing)) },
                    popExitTransition = { if (instantNav) ExitTransition.None else fadeOut(tween((navFadeMs * 0.75f).toInt(), easing = FastOutLinearInEasing)) },
                    modifier = Modifier.fillMaxSize()
                ) {
                    composable<DiscoverRoute> {
                        val tracks by vm.sortedTracks.collectAsStateWithLifecycle()
                        val recentlyPlayed by vm.recentlyPlayedTracks.collectAsStateWithLifecycle()
                        val mixes by vm.personalizedMixes.collectAsStateWithLifecycle()
                        val homeState by vm.homeDashboardState.collectAsStateWithLifecycle()
                        val albums by vm.albums.collectAsStateWithLifecycle()
                        val artists by vm.artists.collectAsStateWithLifecycle()
                        val genres by vm.genres.collectAsStateWithLifecycle()
                        val playlists by vm.playlists.collectAsStateWithLifecycle()
                        DiscoverScreen(
                            tracks = tracks,
                            recentlyPlayed = recentlyPlayed,
                            mixes = mixes,
                            playbackState = playbackState,
                            hasAudioPermission = hasAudioPermission,
                            isScanning = isScanning,
                            onRequestAudioPermission = vm::onAudioPermissionResult,
                            onScanDeviceAudio = vm::scanDeviceAudio,
                            onImportSafFolder = vm::importSafFolderTree,
                            onImportAudioFiles = vm::importAudioUris,
                            onPlayQueue = { q, idx ->
                                vm.playQueue(q, idx, view)
                                openNowPlayingIfReady()
                            },
                            onPlayOrToggleTrack = { t, q ->
                                vm.playOrOpenTrack(t, q, view)
                                openNowPlayingIfReady()
                            },
                            onToggleFavorite = { t -> vm.toggleFavorite(t, view) },
                            onOpenNowPlaying = ::openNowPlayingOrResumeHero,
                            onOpenEqualizer = { showEqualizer = true },
                            onOpenStats = { showStats = true },
                            onSkipNext = { vm.skipNext(view) },
                            onSkipPrevious = { vm.skipPrevious(view) },
                            onSeekTo = { pos, haptic -> vm.seekTo(pos, haptic, view) },
                            onToggleShuffle = { vm.toggleShuffle(view) },
                            onCycleRepeat = { vm.cycleRepeatMode(view) },
                            homeState = homeState,
                            settings = settings,
                            albums = albums,
                            artists = artists,
                            genres = genres,
                            playlists = playlists,
                            onRequestSafePlayQueue = { title, sub, q, idx, src ->
                                if (vm.requestSafePlayQueue(title, sub, q, idx, src, view)) {
                                    openNowPlayingIfReady()
                                }
                            },
                            onResumeContinueListening = { vm.resumeContinueListening(view) },
                            onPlayNext = { t -> vm.playNext(t, view) },
                            onAddToQueue = { t -> vm.addToQueue(t, view) },
                            onOpenQueue = {
                                if (widthBand >= HomeWidthBand.LARGE && vm.playbackState.value.queue.isNotEmpty()) {
                                    showSupportingQueuePane = true
                                } else {
                                    openNowPlayingOrResumeHero()
                                }
                            },
                            onOpenCollectionDetail = vm::openCollectionDetail,
                            onSavePlaylistFromTracks = vm::createPlaylistFromTracks,
                            onRefreshHome = vm::refreshHomeRecommendations,
                            onToggleHomeSection = vm::toggleHomeSectionVisibility,
                            onMoveHomeSection = vm::moveHomeSection,
                            onRestoreHomeDefaults = vm::restoreDefaultHomeLayout,
                            onSetHomeCompactDensity = vm::setHomeCompactDensity,
                            onSetHomeShowInsights = vm::setHomeShowInsights,
                            onToggleRecType = vm::toggleRecommendationType,
                            onDismissRecCard = vm::dismissRecommendationCard,
                            onExcludeTrack = { t -> vm.excludeTrackFromRecommendations(t.id, t.title) },
                            onExcludeArtist = vm::excludeArtistFromRecommendations,
                            onResetRecPreferences = vm::resetRecommendationPreferences,
                            onMarkAlbumJourneyComplete = vm::markAlbumJourneyComplete,
                            onClearListeningHistory = vm::clearListeningHistory,
                            onGenerateQuickMix = vm::generateQuickMixPreview,
                            onGenerateLocalRadio = vm::generateLocalRadioPreview,
                            onGenerateSession = vm::generateSessionPreview,
                            onSearchLocal = vm::searchLocalLibrary,
                            extraBottomPadding = floatingBarPadding,
                            progressFlow = vm.playbackProgress,
                            isInitialLoading = !settingsLoaded || !tracksLoaded,
                            isLowEndDevice = vm.performanceProfile.isLowEnd
                        )
                    }

                    composable<LibraryRoute> {
                        val tracks by vm.sortedTracks.collectAsStateWithLifecycle()
                        val albums by vm.albums.collectAsStateWithLifecycle()
                        val artists by vm.artists.collectAsStateWithLifecycle()
                        val genres by vm.genres.collectAsStateWithLifecycle()
                        val folders by vm.folders.collectAsStateWithLifecycle()
                        val playlists by vm.playlists.collectAsStateWithLifecycle()
                        val smartPlaylists by vm.smartPlaylists.collectAsStateWithLifecycle()
                        LibraryScreen(
                            tracks = tracks,
                            albums = albums,
                            artists = artists,
                            genres = genres,
                            folders = folders,
                            playlists = playlists,
                            smartPlaylists = smartPlaylists,
                            playbackState = playbackState,
                            sortOption = settings.sortOption,
                            sortAscending = settings.sortAscending,
                            recentSearches = settings.recentSearches(),
                            hasAudioPermission = hasAudioPermission,
                            isScanning = isScanning,
                            userSettings = settings,
                            onRequestAudioPermission = vm::onAudioPermissionResult,
                            onScanDeviceAudio = vm::scanDeviceAudio,
                            onImportSafFolder = vm::importSafFolderTree,
                            onPlayQueue = { q, idx ->
                                vm.playQueue(q, idx, view)
                                openNowPlayingIfReady()
                            },
                            onPlayOrToggleTrack = { t, q ->
                                vm.playOrOpenTrack(t, q, view)
                                openNowPlayingIfReady()
                            },
                            onToggleFavorite = { t -> vm.toggleFavorite(t, view) },
                            onToggleOfflineReady = { t -> vm.toggleOfflineReady(t, view) },
                            onAddToQueue = { t -> vm.addToQueue(t, view) },
                            onPlayNext = { t -> vm.playNext(t, view) },
                            onAddTracksToQueue = { list -> vm.addTracksToQueue(list, view) },
                            onPlayTracksNext = { list -> vm.playTracksNext(list, view) },
                            onOpenTagEditor = vm::openTagEditor,
                            onOpenCollectionDetail = vm::openCollectionDetail,
                            onImportAudioUris = vm::importAudioUris,
                            onImportPlaylistUri = vm::importPlaylistUri,
                            onExportPlaylistM3u = vm::exportPlaylistM3u,
                            onCreatePlaylist = vm::createPlaylist,
                            onDuplicatePlaylist = vm::duplicatePlaylist,
                            onRenamePlaylist = vm::renamePlaylist,
                            onRemovePlaylistEntry = vm::removePlaylistEntry,
                            onMovePlaylistEntry = vm::movePlaylistEntry,
                            onAddTrackToPlaylist = vm::addTrackToPlaylist,
                            onAddTracksToPlaylist = vm::addTracksToPlaylist,
                            onDeletePlaylist = vm::deletePlaylist,
                            onCreateSmartPlaylist = vm::createSmartPlaylist,
                            onDeleteSmartPlaylist = vm::deleteCustomSmartPlaylist,
                            onSetTracksFavorite = { list, fav -> vm.setTracksFavorite(list, fav, view) },
                            onRemoveTracksFromLibrary = vm::removeTracksFromLibrary,
                            onSetLibrarySort = vm::setLibrarySort,
                            onSetLastLibraryCategory = { tab -> vm.setLastLibraryCategory(tab.name) },
                            onSetSongsLayoutMode = vm::setSongsLayoutMode,
                            onSetAlbumsLayoutMode = vm::setAlbumsLayoutMode,
                            onSetAlbumSort = vm::setAlbumSort,
                            onSetArtistSort = vm::setArtistSort,
                            onSetPlaylistSort = vm::setPlaylistSort,
                            onSetGenreSort = vm::setGenreSort,
                            onSetFolderSort = vm::setFolderSort,
                            onRecordRecentSearch = vm::recordRecentSearch,
                            onClearRecentSearches = vm::clearRecentSearches,
                            onOpenLyricCardStudio = { t -> vm.openLyricCardStudio(t) },
                            onShareMixtape = { pl ->
                                val playable = pl.entries.mapNotNull { it.track }
                                vm.shareCurrentMixtape(pl.playlist.name, playable, pl.playlist.description)
                            },
                            extraBottomPadding = floatingBarPadding
                        )
                    }

                    composable<SettingsRoute> {
                        val tracks by vm.sortedTracks.collectAsStateWithLifecycle()
                        val folders by vm.folders.collectAsStateWithLifecycle()
                        val outputDevices by vm.outputDevices.collectAsStateWithLifecycle()
                        val eqState by vm.equalizerState.collectAsStateWithLifecycle()
                        val eqPresets by vm.eqPresets.collectAsStateWithLifecycle()
                        val signalPath by vm.signalPathInfo.collectAsStateWithLifecycle()
                        val replayGainScanState by vm.replayGainScanState.collectAsStateWithLifecycle()
                        val storageBreakdown by vm.storageBreakdown.collectAsStateWithLifecycle()
                        val scanHistory by vm.scanHistory.collectAsStateWithLifecycle()
                        val pendingSettingsImport by vm.pendingSettingsImport.collectAsStateWithLifecycle()
                        val pendingBackupPreview by vm.pendingBackupPreview.collectAsStateWithLifecycle()
                        LaunchedEffect(Unit) {
                            vm.refreshStorageStats()
                        }
                        SettingsScreen(
                            settings = settings,
                            tracks = tracks,
                            folders = folders,
                            outputDevices = outputDevices,
                            eqState = eqState,
                            eqPresets = eqPresets,
                            signalPath = signalPath,
                            replayGainScanState = replayGainScanState,
                            onScanReplayGain = { vm.scanLibraryReplayGain(forceRescan = false) },
                            storageBreakdown = storageBreakdown,
                            scanHistory = scanHistory,
                            pendingSettingsImport = pendingSettingsImport,
                            pendingBackupPreview = pendingBackupPreview,
                            systemPowerSaver = vm.isSystemPowerSaver,
                            hasAudioPermission = hasAudioPermission,
                            onRequestAudioPermission = vm::onAudioPermissionResult,
                            onScanDeviceAudio = vm::scanDeviceAudio,
                            onImportSafFolder = vm::importSafFolderTree,
                            onRemoveSavedFolder = vm::removeSavedFolderUri,
                            onRescanSavedFolders = vm::rescanSavedFolders,
                            onUpdateSettings = vm::updateSettings,
                            onResetSettingsSection = vm::resetSettingsSection,
                            onResetAllSettings = vm::resetAllSettings,
                            onRecordSettingsSearch = vm::recordSettingsSearch,
                            onClearSettingsSearchHistory = vm::clearSettingsSearchHistory,
                            onSetEcoHiFiMode = { enabled -> vm.setEcoHiFiMode(enabled, view) },
                            onSetHapticsEnabled = vm::setHapticsEnabled,
                            onSetHapticIntensity = vm::setHapticIntensity,
                            onPreviewHapticIntensity = vm::previewHapticIntensity,
                            onSetThemeMode = vm::setThemeMode,
                            onToggleExcludedFolder = vm::toggleExcludedFolder,
                            onClearArtworkCache = vm::clearArtworkCache,
                            onClearLyricsCache = vm::clearOnlineLyricsCache,
                            lyricsProviders = vm.lyricsProviders,
                            onClearTempCache = vm::clearTempCache,
                            onRebuildLibraryDatabase = vm::rebuildLibraryDatabase,
                            onClearLibraryRecordsOnly = vm::clearLibraryRecordsOnly,
                            onClearListeningHistory = vm::clearListeningHistory,
                            onClearRecentSearches = vm::clearRecentSearches,
                            onExportBackupUri = vm::exportFullBackupUri,
                            onPreviewBackupUri = vm::previewBackupUri,
                            onConfirmBackupRestore = vm::confirmBackupRestore,
                            onDismissBackupPreview = vm::dismissBackupPreview,
                            onExportSettingsUri = vm::exportSettingsUri,
                            onPreviewSettingsImportUri = vm::previewSettingsImportUri,
                            onConfirmSettingsImport = vm::confirmSettingsImport,
                            onDismissSettingsImport = vm::dismissSettingsImport,
                            onExportDiagnosticReportUri = vm::exportDiagnosticReportUri,
                            onOpenStats = { showStats = true },
                            onOpenEqualizer = { showEqualizer = true },
                            extraBottomPadding = floatingBarPadding
                        )
                    }
                }
            }

            // Soft dimmed scrim fading behind the expanding Now Playing Stage
            AnimatedVisibility(
                visible = nowPlayingExpanded,
                enter = if (motion.disableAnimations || motion.isExtremeLowEnd) EnterTransition.None else fadeIn(tween(220, easing = FastOutSlowInEasing)),
                exit = if (motion.disableAnimations || motion.isExtremeLowEnd) ExitTransition.None else fadeOut(tween(170, easing = FastOutLinearInEasing))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.42f))
                )
            }

            AnimatedVisibility(
                visible = nowPlayingExpanded,
                enter = when {
                    motion.disableAnimations || motion.isExtremeLowEnd -> EnterTransition.None
                    motion.isReduced -> fadeIn(motion.fastTween(140))
                    else -> slideInVertically(
                        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                        initialOffsetY = { (it * 0.24f).toInt() }
                    ) + fadeIn(tween(180, easing = FastOutSlowInEasing))
                },
                exit = when {
                    motion.disableAnimations || motion.isExtremeLowEnd -> ExitTransition.None
                    motion.isReduced -> fadeOut(motion.fastTween(110))
                    else -> slideOutVertically(
                        animationSpec = tween(durationMillis = 190, easing = FastOutLinearInEasing),
                        targetOffsetY = { (it * 0.28f).toInt() }
                    ) + fadeOut(tween(150, easing = FastOutLinearInEasing))
                }
            ) {
                val eqState by vm.equalizerState.collectAsStateWithLifecycle()
                val eqPresets by vm.eqPresets.collectAsStateWithLifecycle()
                val lyrics by vm.activeLyrics.collectAsStateWithLifecycle()
                val lyricsState by vm.lyricsState.collectAsStateWithLifecycle()
                val lyricsSearchResults by vm.lyricsSearchResults.collectAsStateWithLifecycle()
                val isSearchingLyrics by vm.isSearchingLyrics.collectAsStateWithLifecycle()
                val signalPath by vm.signalPathInfo.collectAsStateWithLifecycle()
                val outputDevices by vm.outputDevices.collectAsStateWithLifecycle()
                val currentBookmarks by vm.currentTrackBookmarks.collectAsStateWithLifecycle()
                val activePresetLabel = remember(eqPresets, eqState.activePresetId) {
                    eqPresets.firstOrNull { it.id == eqState.activePresetId }?.name ?: "EQ"
                }
                NowPlayingSheet(
                    playbackState = playbackState,
                    lyrics = lyrics,
                    lyricsState = lyricsState,
                    lyricsSearchResults = lyricsSearchResults,
                    isSearchingLyrics = isSearchingLyrics,
                    wordByWordEnabled = settings.lyricsWordByWordEnabled,
                    showTranslationDefault = settings.lyricsShowTranslation,
                    plainModeDefault = settings.lyricsPlainModeDefault,
                    signalPath = signalPath,
                    outputDevices = outputDevices,
                    ecoMode = settings.ecoHiFiMode,
                    showEcoBadgeInPlayer = settings.showEcoBadgeInPlayer,
                    visualizerEnabled = settings.visualizerEnabled && !vm.performanceProfile.disableContinuousEffects,
                    eqEnabled = settings.eqEnabled,
                    activeEqPresetLabel = activePresetLabel,
                    lyricFontSizeSp = settings.lyricFontSizeSp,
                    lyricOffsetMs = settings.lyricOffsetMs,
                    lyricsAlignment = settings.lyricsAlignment,
                    lyricsLineSpacingDp = settings.lyricsLineSpacingDp,
                    highlightCurrentLyric = settings.highlightCurrentLyric,
                    synchronizedScrolling = settings.synchronizedScrolling,
                    fullscreenArtworkEnabled = settings.fullscreenArtworkEnabled,
                    artworkDerivedBackground = settings.artworkDerivedBackground,
                    showPlaybackBar = settings.showPlaybackBar,
                    swipeTrackNavigation = settings.swipeTrackNavigation,
                    doubleTapPlayPause = settings.doubleTapPlayPause,
                    confirmClearQueue = settings.confirmClearQueue,
                    autoShowLyrics = settings.autoShowLyrics,
                    onDismiss = { showNowPlaying = false },
                    onTogglePlayPause = { vm.togglePlayPause(view) },
                    onSkipNext = { vm.skipNext(view) },
                    onSkipPrevious = { vm.skipPrevious(view) },
                    onSeekTo = { pos, haptic -> vm.seekTo(pos, haptic, view) },
                    onToggleShuffle = { vm.toggleShuffle(view) },
                    onCycleRepeat = { vm.cycleRepeatMode(view) },
                    onToggleFavorite = { t -> vm.toggleFavorite(t, view) },
                    onSetRating = { t, r -> vm.setTrackRating(t, r, view) },
                    onPlayQueueItem = { idx -> vm.playQueue(playbackState.queue, idx, view) },
                    onMoveQueueItem = vm::moveQueueItem,
                    onRemoveQueueItem = vm::removeFromQueue,
                    onInsertQueueItem = vm::insertQueueItem,
                    onClearQueue = vm::clearQueue,
                    onSaveQueueAsPlaylist = vm::createPlaylistFromTracks,
                    onSetVolume = vm::setVolume,
                    onToggleMute = vm::toggleMute,
                    onSetSpeedAndPitch = vm::setPlaybackSpeedAndPitch,
                    onToggleAbLoop = vm::toggleAbLoopPoint,
                    onClearAbLoop = vm::clearAbLoop,
                    onSetSleepTimerMinutes = vm::setSleepTimerMinutes,
                    onSetSleepEndOfTrack = vm::setSleepEndOfTrack,
                    onCancelSleepTimer = vm::cancelSleepTimer,
                    sleepTimerFadeOutSeconds = settings.sleepTimerFadeOutSeconds,
                    onSetSleepTimerFadeOutSeconds = vm::setSleepTimerFadeOutSeconds,
                    bookmarks = currentBookmarks,
                    onAddBookmark = { vm.addBookmarkForCurrentTrack(view = view) },
                    onDeleteBookmark = { id -> vm.deleteBookmark(id, view) },
                    onOpenEqualizer = { showEqualizer = true },
                    onCycleReplayGain = { vm.cycleReplayGainMode(view) },
                    onOpenTagEditor = vm::openTagEditor,
                    onOpenLyricCardStudio = { t, quote -> vm.openLyricCardStudio(t, quote) },
                    onImportLrcUri = { trackId, uri ->
                        vm.importLrcUri(trackId, uri, playbackState.durationMs.coerceAtLeast(60_000L))
                    },
                    onSaveEditedLyrics = vm::saveEditedLyrics,
                    onExportLrcUri = vm::exportTrackLrc,
                    onSearchLyrics = vm::searchLyricsAlternatives,
                    onSelectLyricsCandidate = vm::applyLyricsCandidate,
                    onRetryLyricsFetch = {
                        playbackState.currentTrack?.let { t ->
                            vm.discoverLyricsForTrack(t, forceRefreshOnline = true)
                        }
                    },
                    onClearLyricsSearchResults = vm::clearLyricsSearchResults,
                    onSetLyricFontSizeSp = vm::setLyricFontSizeSp,
                    onSetLyricOffsetMs = vm::setLyricOffsetMs,
                    onHapticTick = { vm.haptics.tick(view) },
                    progressFlow = vm.playbackProgress
                )
            }

            if (showEqualizer) {
                val eqState by vm.equalizerState.collectAsStateWithLifecycle()
                val eqPresets by vm.eqPresets.collectAsStateWithLifecycle()
                ModalBottomSheet(
                    onDismissRequest = { showEqualizer = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    shape = VelvetShapes.sheet,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    EqualizerSheet(
                        eqState = eqState,
                        presets = eqPresets,
                        activeDeviceKey = playbackState.outputDeviceKey,
                        activeDeviceLabel = playbackState.outputDeviceLabel,
                        activeRouteKey = playbackState.outputRouteKey,
                        deviceProfiles = settings.deviceProfiles,
                        autoSwitchDeviceProfiles = settings.autoSwitchDeviceProfiles,
                        ecoMode = settings.ecoHiFiMode,
                        onDismiss = { showEqualizer = false },
                        onSetEnabled = { enabled -> vm.setEqEnabled(enabled, view) },
                        onSetBandLevel = { idx, mb, crossed -> vm.setEqBandLevel(idx, mb, crossed, view) },
                        onSetFine10BandMode = { enabled -> vm.setEqFine10BandMode(enabled, view) },
                        onSetTenBandLevel = { idx, mb, crossed -> vm.setEqTenBandLevel(idx, mb, crossed, view) },
                        onSetParametricQ = vm::setEqParametricQ,
                        onSetBassBoost = vm::setBassBoost,
                        onSetVirtualizer = vm::setVirtualizer,
                        onSetPreamp = vm::setPreamp,
                        onSetLoudnessGain = vm::setLoudnessGain,
                        onSelectPreset = { preset -> vm.applyEqPreset(preset, view) },
                        onResetToFlat = { vm.resetEqToFlat(view) },
                        onSaveCustomPreset = vm::saveCustomEqPreset,
                        onRenameCustomPreset = vm::renameCustomEqPreset,
                        onDeleteCustomPreset = vm::deleteCustomEqPreset,
                        onSaveDeviceProfile = { vm.saveCurrentEqToActiveDevice(view) },
                        onRemoveDeviceProfile = { vm.removeActiveSpecificDeviceProfile(view) }
                    )
                }
            }

            val detail = collectionDetail
            if (detail != null) {
                ModalBottomSheet(
                    onDismissRequest = vm::closeCollectionDetail,
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    shape = VelvetShapes.sheet,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    CollectionDetailSheet(
                        detail = detail,
                        currentTrackId = playbackState.currentTrack?.id,
                        isPlaying = playbackState.isPlaying,
                        onDismiss = vm::closeCollectionDetail,
                        onPlayQueue = { q, idx ->
                            vm.playQueue(q, idx, view)
                            vm.closeCollectionDetail()
                            openNowPlayingIfReady()
                        },
                        onPlayOrToggleTrack = { t, q ->
                            vm.playOrOpenTrack(t, q, view)
                            vm.closeCollectionDetail()
                            openNowPlayingIfReady()
                        },
                        onToggleFavorite = { t -> vm.toggleFavorite(t, view) }
                    )
                }
            }

            val editingTrack = editingTrackTags
            if (editingTrack != null) {
                ModalBottomSheet(
                    onDismissRequest = vm::closeTagEditor,
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    shape = VelvetShapes.sheet,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    TrackTagEditorSheet(
                        track = editingTrack,
                        onDismiss = vm::closeTagEditor,
                        onSave = vm::saveTrackTags,
                        onRemoveFromLibrary = vm::removeTrackFromLibrary
                    )
                }
            }

            if (showStats) {
                val libraryStats by vm.libraryStats.collectAsStateWithLifecycle()
                ModalBottomSheet(
                    onDismissRequest = { showStats = false },
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    shape = VelvetShapes.sheet,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    ListeningStatsSheet(
                        stats = libraryStats,
                        onDismiss = { showStats = false },
                        onPlayTracks = { q ->
                            vm.playQueue(q, 0, view)
                            showStats = false
                            openNowPlayingIfReady()
                        },
                        onClearHistory = vm::clearListeningHistory
                    )
                }
            }

            val draft = lyricCardDraft
            if (draft != null) {
                ModalBottomSheet(
                    onDismissRequest = vm::closeLyricCardStudio,
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    shape = VelvetShapes.sheet,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    LyricCardStudioSheet(
                        draft = draft,
                        onUpdateDraft = vm::updateLyricCardDraft,
                        onDismiss = vm::closeLyricCardStudio,
                        onSharePng = vm::shareLyricCardImage
                    )
                }
            }

            pendingQueueConfirmation?.let { pending ->
                QueueSafetyDialog(
                    pending = pending,
                    onReplaceQueue = {
                        vm.confirmReplaceQueue(view)
                        openNowPlayingIfReady()
                    },
                    onPlayNext = { vm.confirmPlayNextQueue(view) },
                    onAddToQueue = { vm.confirmAppendQueue(view) },
                    onDismiss = vm::dismissQueueConfirmation
                )
            }
        }
    }
}

@Composable
internal fun VelvetWaveNavChromeScaffold(
    modifier: Modifier = Modifier,
    selectedRouteKey: String = "discover",
    navigationLayoutPref: NavigationLayoutPref = NavigationLayoutPref.AUTOMATIC,
    playbackState: com.example.data.model.PlayerPlaybackState = com.example.data.model.PlayerPlaybackState(),
    showNowPlaying: Boolean = false,
    showSupportingQueuePane: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    navItems: List<NavDestinationItem> = listOf(
        NavDestinationItem(DiscoverRoute, "discover", R.string.nav_discover, Icons.Filled.Home, Icons.Outlined.Home, "nav_discover"),
        NavDestinationItem(LibraryRoute, "library", R.string.nav_library, Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library"),
        NavDestinationItem(SettingsRoute, "settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
    ),
    onSelectNavItem: (NavDestinationItem) -> Unit = {},
    onExpandNowPlaying: () -> Unit = {},
    onTogglePlayPause: () -> Unit = {},
    onSkipNext: () -> Unit = {},
    onSkipPrevious: () -> Unit = {},
    onSeekTo: (Long) -> Unit = {},
    onToggleQueuePane: () -> Unit = {},
    onJumpToQueueIndex: (Int) -> Unit = {},
    progressFlow: StateFlow<PlaybackProgress>? = null,
    miniPlayerSwipeSkip: Boolean = true,
    content: @Composable (HomeWidthBand, androidx.compose.ui.unit.Dp) -> Unit
) {
    val motion = LocalVelvetMotion.current
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthBand = HomeWidthBand.fromWidthDp(maxWidth.value.toInt())
        val chromeMode = when (navigationLayoutPref) {
            NavigationLayoutPref.COMPACT_BAR -> NavChromeMode.BOTTOM_BAR
            NavigationLayoutPref.AUTOMATIC, NavigationLayoutPref.RAIL_OR_SIDEBAR -> when (widthBand) {
                HomeWidthBand.COMPACT -> NavChromeMode.BOTTOM_BAR
                HomeWidthBand.MEDIUM, HomeWidthBand.EXPANDED -> NavChromeMode.RAIL
                HomeWidthBand.LARGE, HomeWidthBand.EXTRA_LARGE -> NavChromeMode.SIDEBAR
            }
        }
        val isCompactHeight = maxHeight < 480.dp
        val sidebarWidth = if (widthBand >= HomeWidthBand.EXTRA_LARGE) 228.dp else 196.dp
        val queuePaneWidth = if (widthBand >= HomeWidthBand.EXTRA_LARGE) 300.dp else 264.dp
        val canShowQueuePane = widthBand >= HomeWidthBand.LARGE &&
            playbackState.queue.isNotEmpty() &&
            showSupportingQueuePane &&
            !showNowPlaying

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.statusBars,
            bottomBar = {
                if (chromeMode == NavChromeMode.BOTTOM_BAR && !showNowPlaying) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    ) {
                        AnimatedVisibility(
                            visible = playbackState.currentTrack != null && selectedRouteKey != "settings",
                            enter = when {
                                motion.disableAnimations || motion.isExtremeLowEnd -> EnterTransition.None
                                motion.isReduced -> fadeIn(motion.fastTween(120))
                                else -> slideInVertically(
                                    animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                    initialOffsetY = { it / 2 }
                                ) + fadeIn(tween(180, easing = FastOutSlowInEasing))
                            },
                            exit = when {
                                motion.disableAnimations || motion.isExtremeLowEnd -> ExitTransition.None
                                motion.isReduced -> fadeOut(motion.fastTween(90))
                                else -> slideOutVertically(
                                    animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing),
                                    targetOffsetY = { it / 2 }
                                ) + fadeOut(tween(120, easing = FastOutLinearInEasing))
                            }
                        ) {
                            MiniPlayerBar(
                                playbackState = playbackState,
                                onExpand = onExpandNowPlaying,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                modifier = Modifier
                                    .widthIn(max = 560.dp)
                                    .padding(horizontal = 16.dp, vertical = if (isCompactHeight) 4.dp else 6.dp),
                                progressFlow = progressFlow,
                                swipeToSkipEnabled = miniPlayerSwipeSkip,
                                onSeekTo = onSeekTo
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f))
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp,
                            modifier = Modifier.testTag("primary_bottom_bar")
                        ) {
                            navItems.forEach { item ->
                                val selected = selectedRouteKey == item.routeKey
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { onSelectNavItem(item) },
                                    colors = velvetNavigationBarItemColors(),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(item.tag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (chromeMode == NavChromeMode.RAIL && !showNowPlaying) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(
                                WindowInsets.navigationBars.union(
                                    WindowInsets.displayCutout.only(WindowInsetsSides.Start)
                                )
                            )
                            .testTag("primary_nav_rail")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = if (isCompactHeight) Arrangement.spacedBy(2.dp) else Arrangement.Center,
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = if (isCompactHeight) 8.dp else 12.dp)
                        ) {
                            navItems.forEach { item ->
                                val selected = selectedRouteKey == item.routeKey
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { onSelectNavItem(item) },
                                    colors = velvetNavigationRailItemColors(),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(item.tag)
                                )
                            }
                        }
                    }
                } else if (chromeMode == NavChromeMode.SIDEBAR && !showNowPlaying) {
                    Column(
                        modifier = Modifier
                            .width(sidebarWidth)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .windowInsetsPadding(
                                WindowInsets.navigationBars.union(
                                    WindowInsets.displayCutout.only(WindowInsetsSides.Start)
                                )
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = if (isCompactHeight) 8.dp else 16.dp)
                            .testTag("primary_nav_sidebar")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(if (isCompactHeight) 4.dp else 12.dp))
                        navItems.forEach { item ->
                            val selected = selectedRouteKey == item.routeKey
                            NavigationDrawerItem(
                                selected = selected,
                                onClick = { onSelectNavItem(item) },
                                colors = velvetNavigationDrawerItemColors(),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .padding(vertical = 2.dp)
                                    .testTag(item.tag)
                            )
                        }
                        Spacer(Modifier.height(if (isCompactHeight) 8.dp else 24.dp))
                        if (widthBand >= HomeWidthBand.LARGE && playbackState.queue.isNotEmpty()) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            NavigationDrawerItem(
                                selected = showSupportingQueuePane,
                                onClick = onToggleQueuePane,
                                colors = velvetNavigationDrawerItemColors(),
                                icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                                label = {
                                    Text(
                                        text = stringResource(R.string.up_next_count, playbackState.queue.size),
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                    VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val showFloatingMiniPlayer = chromeMode != NavChromeMode.BOTTOM_BAR &&
                        !showNowPlaying &&
                        playbackState.currentTrack != null &&
                        selectedRouteKey != "settings"
                    val floatingBarPadding = when {
                        !showFloatingMiniPlayer -> 0.dp
                        isCompactHeight -> 76.dp
                        else -> 88.dp
                    }
                    val endCutoutInsets = if (canShowQueuePane) {
                        Modifier
                    } else {
                        Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.End))
                    }
                    Box(modifier = Modifier.fillMaxSize().then(endCutoutInsets)) {
                        content(widthBand, floatingBarPadding)
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showFloatingMiniPlayer,
                        enter = when {
                            motion.disableAnimations || motion.isExtremeLowEnd -> EnterTransition.None
                            motion.isReduced -> fadeIn(motion.fastTween(120))
                            else -> slideInVertically(
                                animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                                initialOffsetY = { it / 2 }
                            ) + fadeIn(tween(180, easing = FastOutSlowInEasing))
                        },
                        exit = when {
                            motion.disableAnimations || motion.isExtremeLowEnd -> ExitTransition.None
                            motion.isReduced -> fadeOut(motion.fastTween(90))
                            else -> slideOutVertically(
                                animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing),
                                targetOffsetY = { it / 2 }
                            ) + fadeOut(tween(120, easing = FastOutLinearInEasing))
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 560.dp)
                            .padding(
                                horizontal = if (isCompactHeight) 16.dp else 24.dp,
                                vertical = if (isCompactHeight) 8.dp else 16.dp
                            )
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        MiniPlayerBar(
                            playbackState = playbackState,
                            onExpand = onExpandNowPlaying,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onSkipPrevious = onSkipPrevious,
                            progressFlow = progressFlow,
                            swipeToSkipEnabled = miniPlayerSwipeSkip,
                            onSeekTo = onSeekTo
                        )
                    }
                }

                if (canShowQueuePane) {
                    VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    SupportingQueuePane(
                        playbackState = playbackState,
                        paneWidth = queuePaneWidth,
                        onJumpToIndex = onJumpToQueueIndex,
                        onHide = onToggleQueuePane
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportingQueuePane(
    playbackState: com.example.data.model.PlayerPlaybackState,
    paneWidth: androidx.compose.ui.unit.Dp,
    onJumpToIndex: (Int) -> Unit,
    onHide: () -> Unit
) {
    val spacing = LocalVelvetSpacing.current
    Column(
        modifier = Modifier
            .width(paneWidth)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .windowInsetsPadding(
                WindowInsets.navigationBars.union(
                    WindowInsets.displayCutout.only(WindowInsetsSides.End)
                )
            )
            .padding(spacing.md)
            .testTag("desktop_queue_pane")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = stringResource(R.string.up_next_count, playbackState.queue.size),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            TextButton(
                onClick = onHide,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.action_hide))
            }
        }
        Spacer(Modifier.height(spacing.sm))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(spacing.sm),
            contentPadding = PaddingValues(bottom = spacing.lg)
        ) {
            itemsIndexed(
                items = playbackState.queue,
                key = { idx, track -> "${track.id}_$idx" },
                contentType = { _, _ -> "supporting_queue_row" }
            ) { index, track ->
                val isCurrent = index == playbackState.currentIndex
                val isLowEnd = LocalVelvetMotion.current.isLowEndDevice
                val rowInteraction = remember { MutableInteractionSource() }
                val isHovered = if (!isLowEnd) {
                    rowInteraction.collectIsHoveredAsState().value
                } else {
                    false
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = when {
                        isCurrent -> MaterialTheme.colorScheme.primaryContainer
                        isHovered -> MaterialTheme.colorScheme.surfaceContainerHigh
                        else -> MaterialTheme.colorScheme.surfaceContainer
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.medium)
                        .then(if (!isLowEnd) Modifier.hoverable(interactionSource = rowInteraction) else Modifier)
                        .clickable(interactionSource = rowInteraction, indication = androidx.compose.material3.ripple()) { onJumpToIndex(index) }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(spacing.sm)
                    ) {
                        AlbumArtwork(
                            artworkKey = track.artworkKey,
                            contentDescription = track.title,
                            modifier = Modifier.size(38.dp),
                            shape = MaterialTheme.shapes.small,
                            targetSizePx = 128
                        )
                        Spacer(Modifier.width(spacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isCurrent) {
                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
