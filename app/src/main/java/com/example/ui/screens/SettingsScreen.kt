package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VelvetLibraryBackup
import com.example.data.local.EqPresetEntity
import com.example.data.local.TrackEntity
import com.example.data.model.AudioOutputDeviceInfo
import com.example.data.model.EqualizerState
import com.example.data.model.FolderSummary
import com.example.data.model.SignalPathInfo
import com.example.data.model.ThemeMode
import com.example.domain.DeviceMusicScanner
import com.example.settings.RestoreStrategy
import com.example.settings.ScanHistoryRecord
import com.example.settings.SettingSearchEntry
import com.example.settings.SettingsCategoryId
import com.example.settings.SettingsExportBundle
import com.example.settings.SettingsRegistry
import com.example.settings.SettingsWidthBand
import com.example.settings.StorageUsageBreakdown
import com.example.settings.UserSettings
import com.example.ui.settings.AboutSupportCategoryPage
import com.example.ui.settings.AppearanceCategoryPage
import com.example.ui.settings.AudioDiagnosticsDialog
import com.example.ui.settings.AudioOutputCategoryPage
import com.example.ui.settings.BackupPreviewDialog
import com.example.ui.settings.BackupRestoreCategoryPage
import com.example.ui.settings.CapabilitiesMatrixDialog
import com.example.ui.settings.ControlsShortcutsCategoryPage
import com.example.ui.settings.DeviceProfilesDialog
import com.example.ui.settings.EqualizerCategoryPage
import com.example.ui.settings.GeneralCategoryPage
import com.example.ui.settings.LibraryScanningCategoryPage
import com.example.ui.settings.LyricsCategoryPage
import com.example.ui.settings.MetadataArtworkCategoryPage
import com.example.ui.settings.NotificationsBackgroundCategoryPage
import com.example.ui.settings.OpenSourceLicensesDialog
import com.example.ui.settings.PlaybackCategoryPage
import com.example.ui.settings.PlaylistsCategoryPage
import com.example.ui.settings.PrivacyAccessibilityAdvancedCategoryPage
import com.example.ui.settings.SettingsCategoryRow
import com.example.ui.settings.SettingsImportPreviewDialog
import com.example.ui.settings.SettingsResetConfirmDialog
import com.example.ui.settings.SettingsSearchField
import com.example.ui.settings.ShortcutEditorDialog
import com.example.ui.settings.StorageCacheCategoryPage
import com.example.ui.settings.categoryIcon
import com.example.ui.settings.settingsDividerColor
import com.example.ui.settings.settingsIconTint
import com.example.ui.settings.settingsSectionContainerShape
import com.example.ui.settings.settingsVerticalScrollbar
import com.example.ui.theme.LocalVelvetSemanticColors

@Composable
fun SettingsScreen(
    settings: UserSettings,
    tracks: List<TrackEntity>,
    modifier: Modifier = Modifier,
    folders: List<FolderSummary> = emptyList(),
    outputDevices: List<AudioOutputDeviceInfo> = emptyList(),
    eqState: EqualizerState,
    eqPresets: List<EqPresetEntity> = emptyList(),
    signalPath: SignalPathInfo?,
    replayGainScanState: com.example.player.ReplayGainScanState = com.example.player.ReplayGainScanState(),
    onScanReplayGain: () -> Unit = {},
    storageBreakdown: StorageUsageBreakdown = StorageUsageBreakdown(),
    scanHistory: List<ScanHistoryRecord> = emptyList(),
    pendingSettingsImport: Pair<SettingsExportBundle, Boolean>? = null,
    pendingBackupPreview: VelvetLibraryBackup? = null,
    systemPowerSaver: Boolean,
    hasAudioPermission: Boolean,
    onRequestAudioPermission: (Boolean) -> Unit,
    onScanDeviceAudio: () -> Unit,
    onImportSafFolder: (Uri) -> Unit = {},
    onRemoveSavedFolder: (String) -> Unit = {},
    onRescanSavedFolders: () -> Unit = onScanDeviceAudio,
    onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit = {},
    onResetSettingsSection: (SettingsCategoryId) -> Unit = {},
    onResetAllSettings: () -> Unit = {},
    onRecordSettingsSearch: (String) -> Unit = {},
    onClearSettingsSearchHistory: () -> Unit = {},
    onSetEcoHiFiMode: (Boolean) -> Unit = {},
    onSetHapticsEnabled: (Boolean) -> Unit = {},
    onSetHapticIntensity: (Float) -> Unit = {},
    onPreviewHapticIntensity: () -> Unit = {},
    onSetThemeMode: (ThemeMode) -> Unit = {},
    onToggleExcludedFolder: (String) -> Unit = {},
    onClearArtworkCache: () -> Unit = {},
    onClearLyricsCache: () -> Unit = {},
    lyricsProviders: List<com.example.lyrics.LyricsProviderDescriptor> = emptyList(),
    onClearTempCache: () -> Unit = {},
    onRebuildLibraryDatabase: () -> Unit = {},
    onClearLibraryRecordsOnly: () -> Unit = {},
    onClearListeningHistory: () -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onExportBackupUri: (Uri) -> Unit = {},
    onPreviewBackupUri: (Uri) -> Unit = {},
    onConfirmBackupRestore: (RestoreStrategy, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onDismissBackupPreview: () -> Unit = {},
    onExportSettingsUri: (Uri) -> Unit = {},
    onPreviewSettingsImportUri: (Uri) -> Unit = {},
    onConfirmSettingsImport: () -> Unit = {},
    onDismissSettingsImport: () -> Unit = {},
    onExportDiagnosticReportUri: (Uri) -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenEqualizer: () -> Unit,
    extraBottomPadding: Dp = 0.dp
) {
    var selectedCategory by rememberSaveable { mutableStateOf(SettingsCategoryId.GENERAL) }
    var compactShowingDetail by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var highlightedSettingId by rememberSaveable { mutableStateOf<String?>(null) }

    var pendingResetSection by remember { mutableStateOf<SettingsCategoryId?>(null) }
    var showResetAllDialog by remember { mutableStateOf(false) }
    var showShortcutEditor by remember { mutableStateOf(false) }
    var showDeviceProfilesDialog by remember { mutableStateOf(false) }
    var showAudioDiagnosticsDialog by remember { mutableStateOf(false) }
    var showCapabilityMatrix by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    val navListState = rememberLazyListState()
    val detailListState = rememberLazyListState()
    val semanticColors = LocalVelvetSemanticColors.current

    LaunchedEffect(selectedCategory) {
        if (highlightedSettingId == null) {
            detailListState.scrollToItem(0)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = onRequestAudioPermission
    )
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri -> uri?.let(onImportSafFolder) }
    )
    val backupExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let(onExportBackupUri) }
    )
    val backupRestorer = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onPreviewBackupUri) }
    )
    val settingsExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
        onResult = { uri -> uri?.let(onExportSettingsUri) }
    )
    val settingsImporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let(onPreviewSettingsImportUri) }
    )
    val diagnosticExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
        onResult = { uri -> uri?.let(onExportDiagnosticReportUri) }
    )

    val searchResults = remember(searchQuery) { SettingsRegistry.search(searchQuery) }

    val navigateToSearchResult: (SettingSearchEntry) -> Unit = { entry ->
        if (searchQuery.isNotBlank()) onRecordSettingsSearch(searchQuery)
        selectedCategory = entry.categoryId
        highlightedSettingId = entry.id
        compactShowingDetail = true
        searchQuery = ""
    }

    val renderDetailBody: @Composable (Modifier, Boolean, Dp) -> Unit = { colModifier, showInlineBackBar, horizontalPad ->
        LazyColumn(
            state = detailListState,
            contentPadding = PaddingValues(
                start = horizontalPad,
                end = horizontalPad,
                top = if (showInlineBackBar) 8.dp else 24.dp,
                bottom = 32.dp + extraBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = colModifier
                .settingsVerticalScrollbar(detailListState)
                .testTag("settings_detail_list")
        ) {
            if (showInlineBackBar) {
                item(key = "detail_inline_topbar") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_detail_topbar")
                    ) {
                        IconButton(
                            onClick = {
                                compactShowingDetail = false
                                highlightedSettingId = null
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
                        }
                        if (selectedCategory != SettingsCategoryId.BACKUP_RESTORE && selectedCategory != SettingsCategoryId.ABOUT_SUPPORT) {
                            TextButton(
                                onClick = { pendingResetSection = selectedCategory },
                                shape = CircleShape
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                        }
                    }
                }
            }

            item(key = "detail_hero_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = categoryIcon(selectedCategory),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = selectedCategory.title,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Normal,
                                modifier = Modifier.testTag("settings_detail_title")
                            )
                        }
                        if (!showInlineBackBar &&
                            selectedCategory != SettingsCategoryId.BACKUP_RESTORE &&
                            selectedCategory != SettingsCategoryId.ABOUT_SUPPORT
                        ) {
                            TextButton(
                                onClick = { pendingResetSection = selectedCategory },
                                shape = CircleShape
                            ) {
                                Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = selectedCategory.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 40.dp)
                    )
                }
            }

            item {
                when (selectedCategory) {
                    SettingsCategoryId.GENERAL -> GeneralCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.PLAYBACK -> PlaybackCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.AUDIO_OUTPUT -> AudioOutputCategoryPage(
                        settings = settings,
                        signalPath = signalPath,
                        outputDevices = outputDevices,
                        replayGainScanState = replayGainScanState,
                        onScanReplayGain = onScanReplayGain,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = { transform ->
                            val next = transform(settings)
                            if (next.ecoHiFiMode != settings.ecoHiFiMode) {
                                onSetEcoHiFiMode(next.ecoHiFiMode)
                            } else {
                                onUpdateSettings(transform)
                            }
                        },
                        onOpenDiagnostics = { showAudioDiagnosticsDialog = true },
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.EQUALIZER_EFFECTS -> EqualizerCategoryPage(
                        settings = settings,
                        eqState = eqState,
                        eqPresets = eqPresets,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onOpenEqualizer = onOpenEqualizer,
                        onOpenDeviceProfiles = { showDeviceProfilesDialog = true },
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.LIBRARY_SCANNING -> LibraryScanningCategoryPage(
                        settings = settings,
                        folders = folders,
                        scanHistory = scanHistory,
                        hasAudioPermission = hasAudioPermission,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onRequestPermission = { runCatching { permissionLauncher.launch(DeviceMusicScanner.requiredAudioPermission()) } },
                        onAddSafFolder = { runCatching { folderPicker.launch(null) } },
                        onRemoveSavedFolder = onRemoveSavedFolder,
                        onRescanAll = onRescanSavedFolders,
                        onToggleExcludedFolder = onToggleExcludedFolder,
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.METADATA_ARTWORK -> MetadataArtworkCategoryPage(
                        settings = settings,
                        sampleTrack = tracks.firstOrNull(),
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.LYRICS -> LyricsCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        lyricsProviders = lyricsProviders,
                        lyricsCacheBytes = storageBreakdown.lyricsCacheBytes,
                        onClearLyricsCache = onClearLyricsCache,
                        onUpdate = onUpdateSettings,
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.PLAYLISTS -> PlaylistsCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.APPEARANCE -> AppearanceCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = { transform ->
                            val next = transform(settings)
                            if (next.themeMode != settings.themeMode) onSetThemeMode(next.themeMode)
                            onUpdateSettings(transform)
                        },
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.CONTROLS_SHORTCUTS -> ControlsShortcutsCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = { transform ->
                            val next = transform(settings)
                            if (next.hapticsEnabled != settings.hapticsEnabled) onSetHapticsEnabled(next.hapticsEnabled)
                            if (next.hapticIntensity != settings.hapticIntensity) onSetHapticIntensity(next.hapticIntensity)
                            onUpdateSettings(transform)
                        },
                        onPreviewHaptics = onPreviewHapticIntensity,
                        onOpenShortcutEditor = { showShortcutEditor = true },
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.NOTIFICATIONS_BACKGROUND -> NotificationsBackgroundCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.STORAGE_CACHE -> StorageCacheCategoryPage(
                        settings = settings,
                        storage = storageBreakdown,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onClearArtworkCache = onClearArtworkCache,
                        onClearTempCache = onClearTempCache,
                        onRebuildLibrary = onRebuildLibraryDatabase,
                        onClearLibraryRecords = onClearLibraryRecordsOnly,
                        onClearHistory = onClearListeningHistory,
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.BACKUP_RESTORE -> BackupRestoreCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        onExportFullBackup = { runCatching { backupExporter.launch("velvetwave_backup.json") } },
                        onPreviewRestoreBackup = { runCatching { backupRestorer.launch(arrayOf("application/json", "*/*")) } },
                        onExportSettingsOnly = { runCatching { settingsExporter.launch("velvetwave_settings.json") } },
                        onPreviewImportSettings = { runCatching { settingsImporter.launch(arrayOf("application/json", "*/*")) } }
                    )
                    SettingsCategoryId.PRIVACY_ACCESSIBILITY_ADVANCED -> PrivacyAccessibilityAdvancedCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onClearRecentSearches = onClearRecentSearches,
                        onClearHistory = onClearListeningHistory,
                        onExportDiagnostics = { runCatching { diagnosticExporter.launch("velvetwave_diagnostics.txt") } },
                        onOpenDiagnosticsDialog = { showAudioDiagnosticsDialog = true },
                        onNavigateCategory = { cat ->
                            selectedCategory = cat
                            compactShowingDetail = true
                        },
                        onRequestResetSection = { pendingResetSection = it }
                    )
                    SettingsCategoryId.ABOUT_SUPPORT -> AboutSupportCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onOpenLicenses = { showLicensesDialog = true },
                        onOpenCapabilityMatrix = { showCapabilityMatrix = true },
                        onOpenStats = onOpenStats,
                        onRequestResetAll = { showResetAllDialog = true }
                    )
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val widthBand = SettingsWidthBand.fromWidthDp(maxWidth.value.toInt())

        when (widthBand) {
            SettingsWidthBand.COMPACT,
            SettingsWidthBand.MEDIUM -> {
                val isLargeMobile = widthBand == SettingsWidthBand.MEDIUM
                val singleHorizontalPad = if (isLargeMobile) 28.dp else 16.dp
                val singleMaxWidth = if (isLargeMobile) 720.dp else Dp.Unspecified

                val wrapperModifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (isLargeMobile) Modifier.testTag("settings_band_medium")
                        else Modifier
                    )

                Box(modifier = wrapperModifier) {
                    if (compactShowingDetail) {
                        BackHandler {
                            compactShowingDetail = false
                            highlightedSettingId = null
                        }
                        renderDetailBody(
                            Modifier
                                .then(
                                    if (isLargeMobile) {
                                        Modifier
                                            .widthIn(max = singleMaxWidth)
                                            .align(Alignment.TopCenter)
                                            .fillMaxSize()
                                    } else {
                                        Modifier.fillMaxSize()
                                    }
                                )
                                .testTag(
                                    if (isLargeMobile) "settings_band_medium_detail"
                                    else "settings_band_compact_detail"
                                ),
                            true,
                            singleHorizontalPad
                        )
                    } else {
                        val dividerColor = settingsDividerColor()
                        LazyColumn(
                            state = navListState,
                            contentPadding = PaddingValues(
                                start = singleHorizontalPad,
                                end = singleHorizontalPad,
                                top = if (isLargeMobile) 28.dp else 20.dp,
                                bottom = 32.dp + extraBottomPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier
                                .then(
                                    if (isLargeMobile) {
                                        Modifier
                                            .widthIn(max = singleMaxWidth)
                                            .align(Alignment.TopCenter)
                                            .fillMaxSize()
                                    } else {
                                        Modifier.fillMaxSize()
                                    }
                                )
                                .settingsVerticalScrollbar(navListState)
                                .testTag(
                                    if (isLargeMobile) "settings_band_medium_home"
                                    else "settings_band_compact_home"
                                )
                        ) {
                            item(key = "settings_home_topbar") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                        .testTag("settings_home_topbar")
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_title),
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.Normal
                                    )
                                    if (systemPowerSaver) {
                                        Surface(
                                            shape = CircleShape,
                                            color = semanticColors.warningContainer
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.BatterySaver,
                                                    contentDescription = null,
                                                    tint = semanticColors.onWarningContainer,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    text = "Battery Saver",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Medium,
                                                    color = semanticColors.onWarningContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item(key = "settings_search_field") {
                                SettingsSearchField(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    recentSearches = settings.settingsRecentSearches(),
                                    onSelectRecent = { searchQuery = it },
                                    onClearRecent = onClearSettingsSearchHistory
                                )
                            }

                            if (searchQuery.isNotBlank()) {
                                if (searchResults.isEmpty()) {
                                    item(key = "settings_search_empty") {
                                        Text(
                                            text = "No settings match \"$searchQuery\".",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                                        )
                                    }
                                } else {
                                    item(key = "settings_search_results_group") {
                                        val resultsShape = settingsSectionContainerShape()
                                        Surface(
                                            shape = resultsShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            tonalElevation = 0.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(resultsShape)
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                searchResults.forEachIndexed { idx, entry ->
                                                    if (idx > 0) {
                                                        HorizontalDivider(
                                                            modifier = Modifier.padding(start = 54.dp, end = 16.dp),
                                                            color = dividerColor
                                                        )
                                                    }
                                                    SearchResultRow(
                                                        entry = entry,
                                                        onClick = { navigateToSearchResult(entry) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                SettingsRegistry.navigationGroups.forEach { (groupTitle, cats) ->
                                    item(key = "grp_$groupTitle") {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = groupTitle,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 8.dp)
                                            )
                                            val groupShape = settingsSectionContainerShape()
                                            Surface(
                                                shape = groupShape,
                                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                                tonalElevation = 0.dp,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(groupShape)
                                            ) {
                                                Column(modifier = Modifier.fillMaxWidth()) {
                                                    cats.forEachIndexed { idx, cat ->
                                                        if (idx > 0) {
                                                            HorizontalDivider(
                                                                modifier = Modifier.padding(start = 54.dp, end = 16.dp),
                                                                color = dividerColor
                                                            )
                                                        }
                                                        SettingsCategoryRow(
                                                            categoryId = cat,
                                                            selected = false,
                                                            showChevron = true,
                                                            onClick = {
                                                                selectedCategory = cat
                                                                highlightedSettingId = null
                                                                compactShowingDetail = true
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SettingsWidthBand.EXPANDED,
            SettingsWidthBand.LARGE,
            SettingsWidthBand.EXTRA_LARGE -> {
                val sidebarWidth = when (widthBand) {
                    SettingsWidthBand.EXPANDED -> 296.dp
                    SettingsWidthBand.LARGE -> 320.dp
                    SettingsWidthBand.EXTRA_LARGE -> 340.dp
                    else -> 296.dp
                }
                val contentMaxWidth = when (widthBand) {
                    SettingsWidthBand.EXPANDED -> 780.dp
                    SettingsWidthBand.LARGE -> 860.dp
                    SettingsWidthBand.EXTRA_LARGE -> 880.dp
                    else -> 780.dp
                }
                val detailHorizontalPad = when (widthBand) {
                    SettingsWidthBand.EXPANDED -> 28.dp
                    SettingsWidthBand.LARGE -> 36.dp
                    else -> 40.dp
                }
                val bandTag = "settings_band_${widthBand.name.lowercase()}"
                val dividerColor = settingsDividerColor()

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(bandTag)
                ) {
                    LazyColumn(
                        state = navListState,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 24.dp,
                            bottom = 28.dp + extraBottomPadding
                        ),
                        modifier = Modifier
                            .width(sidebarWidth)
                            .fillMaxHeight()
                            .settingsVerticalScrollbar(navListState)
                    ) {
                        item(key = "wide_sidebar_header") {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp)
                                        .testTag("settings_home_topbar")
                                ) {
                                    Text(
                                        text = stringResource(R.string.settings_title),
                                        style = MaterialTheme.typography.headlineMedium,
                                        fontWeight = FontWeight.Normal
                                    )
                                    if (systemPowerSaver) {
                                        Icon(
                                            imageVector = Icons.Filled.BatterySaver,
                                            contentDescription = "System Battery Saver active",
                                            tint = semanticColors.warning,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                SettingsSearchField(
                                    query = searchQuery,
                                    onQueryChange = { searchQuery = it },
                                    recentSearches = settings.settingsRecentSearches(),
                                    onSelectRecent = { searchQuery = it },
                                    onClearRecent = onClearSettingsSearchHistory
                                )
                            }
                        }

                        if (searchQuery.isNotBlank()) {
                            if (searchResults.isEmpty()) {
                                item(key = "wide_search_empty") {
                                    Text(
                                        text = "No matching settings.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                item(key = "wide_search_results") {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        searchResults.forEachIndexed { idx, entry ->
                                            if (idx > 0) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(start = 52.dp, end = 12.dp),
                                                    color = dividerColor
                                                )
                                            }
                                            SearchResultRow(
                                                entry = entry,
                                                onClick = { navigateToSearchResult(entry) }
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            SettingsRegistry.navigationGroups.forEach { (groupTitle, cats) ->
                                item(key = "wide_grp_$groupTitle") {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = groupTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)
                                        )
                                        cats.forEach { cat ->
                                            SettingsCategoryRow(
                                                categoryId = cat,
                                                selected = selectedCategory == cat,
                                                showChevron = false,
                                                onClick = {
                                                    selectedCategory = cat
                                                    highlightedSettingId = null
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        renderDetailBody(
                            Modifier
                                .widthIn(max = contentMaxWidth)
                                .align(Alignment.TopCenter)
                                .fillMaxSize(),
                            false,
                            detailHorizontalPad
                        )
                    }
                }
            }
        }
    }

    // Dialogs
    pendingResetSection?.let { cat ->
        SettingsResetConfirmDialog(
            title = "Reset ${cat.title}?",
            body = "Restores default preferences for ${cat.title}. Your music library, playlists, and listening history will NOT be deleted.",
            confirmLabel = "Reset Section",
            destructive = false,
            onDismiss = { pendingResetSection = null },
            onConfirm = {
                onResetSettingsSection(cat)
                pendingResetSection = null
            }
        )
    }

    if (showResetAllDialog) {
        SettingsResetConfirmDialog(
            title = "Reset All Settings?",
            body = "Restores every VelvetWave preference to defaults. Indexed songs, playlists, smart rules, and listening history stay intact.",
            confirmLabel = "Reset All",
            destructive = true,
            onDismiss = { showResetAllDialog = false },
            onConfirm = {
                onResetAllSettings()
                showResetAllDialog = false
            }
        )
    }

    pendingSettingsImport?.let { (bundle, checksumOk) ->
        SettingsImportPreviewDialog(
            bundle = bundle,
            checksumValid = checksumOk,
            onDismiss = onDismissSettingsImport,
            onConfirm = onConfirmSettingsImport
        )
    }

    pendingBackupPreview?.let { backup ->
        BackupPreviewDialog(
            backup = backup,
            onDismiss = onDismissBackupPreview,
            onConfirmRestore = onConfirmBackupRestore
        )
    }

    if (showShortcutEditor) {
        ShortcutEditorDialog(
            shortcuts = settings.shortcuts,
            onSave = { map ->
                onUpdateSettings { it.copy(shortcuts = map) }
                showShortcutEditor = false
            },
            onDismiss = { showShortcutEditor = false }
        )
    }

    if (showDeviceProfilesDialog) {
        DeviceProfilesDialog(
            profiles = settings.deviceProfiles,
            eqPresets = eqPresets,
            onUpdateProfiles = { list ->
                onUpdateSettings { it.copy(deviceProfiles = list) }
                showDeviceProfilesDialog = false
            },
            onDismiss = { showDeviceProfilesDialog = false }
        )
    }

    if (showAudioDiagnosticsDialog) {
        AudioDiagnosticsDialog(
            signalPath = signalPath,
            eqState = eqState,
            outputDevices = outputDevices,
            ecoHiFiMode = settings.ecoHiFiMode,
            onDismiss = { showAudioDiagnosticsDialog = false }
        )
    }

    if (showCapabilityMatrix) {
        CapabilitiesMatrixDialog(onDismiss = { showCapabilityMatrix = false })
    }

    if (showLicensesDialog) {
        OpenSourceLicensesDialog(onDismiss = { showLicensesDialog = false })
    }
}

@Composable
private fun SearchResultRow(
    entry: SettingSearchEntry,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("search_result_${entry.id}")
    ) {
        Icon(
            imageVector = categoryIcon(entry.categoryId),
            contentDescription = null,
            tint = settingsIconTint(selected = false),
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Normal
            )
            Text(
                text = "${entry.categoryId.title} • ${entry.subsection}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = entry.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f),
            modifier = Modifier.size(18.dp)
        )
    }
}
