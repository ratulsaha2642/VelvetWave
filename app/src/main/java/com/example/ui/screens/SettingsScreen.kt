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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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

@Composable
fun SettingsScreen(
    settings: UserSettings,
    tracks: List<TrackEntity>,
    folders: List<FolderSummary> = emptyList(),
    outputDevices: List<AudioOutputDeviceInfo> = emptyList(),
    eqState: EqualizerState,
    eqPresets: List<EqPresetEntity> = emptyList(),
    signalPath: SignalPathInfo?,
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
    extraBottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier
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

    val renderDetailBody: @Composable (Modifier) -> Unit = { colModifier ->
        LazyColumn(
            state = detailListState,
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 12.dp,
                bottom = 24.dp + extraBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = colModifier.testTag("settings_detail_list")
        ) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = selectedCategory.title,
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.testTag("settings_detail_title")
                    )
                    Text(
                        text = selectedCategory.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = { transform ->
                            val next = transform(settings)
                            if (next.ecoHiFiMode != settings.ecoHiFiMode) onSetEcoHiFiMode(next.ecoHiFiMode)
                            onUpdateSettings(transform)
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
                        onRequestPermission = { permissionLauncher.launch(DeviceMusicScanner.requiredAudioPermission()) },
                        onAddSafFolder = { folderPicker.launch(null) },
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
                        onExportFullBackup = { backupExporter.launch("velvetwave_backup.json") },
                        onPreviewRestoreBackup = { backupRestorer.launch(arrayOf("application/json", "*/*")) },
                        onExportSettingsOnly = { settingsExporter.launch("velvetwave_settings.json") },
                        onPreviewImportSettings = { settingsImporter.launch(arrayOf("application/json", "*/*")) }
                    )
                    SettingsCategoryId.PRIVACY_ACCESSIBILITY_ADVANCED -> PrivacyAccessibilityAdvancedCategoryPage(
                        settings = settings,
                        highlightedSettingId = highlightedSettingId,
                        onUpdate = onUpdateSettings,
                        onClearRecentSearches = onClearRecentSearches,
                        onClearHistory = onClearListeningHistory,
                        onExportDiagnostics = { diagnosticExporter.launch("velvetwave_diagnostics.txt") },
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
            SettingsWidthBand.COMPACT -> {
                if (compactShowingDetail) {
                    BackHandler {
                        compactShowingDetail = false
                        highlightedSettingId = null
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("settings_band_compact_detail")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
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
                                Text(
                                    text = selectedCategory.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (selectedCategory != SettingsCategoryId.BACKUP_RESTORE && selectedCategory != SettingsCategoryId.ABOUT_SUPPORT) {
                                TextButton(onClick = { pendingResetSection = selectedCategory }) {
                                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset")
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        renderDetailBody(Modifier.weight(1f).fillMaxWidth())
                    }
                } else {
                    LazyColumn(
                        state = navListState,
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = 16.dp,
                            bottom = 24.dp + extraBottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("settings_band_compact_home")
                    ) {
                        item {
                            Text(
                                text = stringResource(R.string.settings_title),
                                style = MaterialTheme.typography.headlineLarge
                            )
                            if (systemPowerSaver) {
                                Text(
                                    text = "System Battery Saver active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        item {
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
                                item {
                                    Text(
                                        text = "No settings match \"$searchQuery\".",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 12.dp)
                                    )
                                }
                            } else {
                                items(searchResults, key = { it.id }) { entry ->
                                    SearchResultRow(entry = entry, onClick = { navigateToSearchResult(entry) })
                                }
                            }
                        } else {
                            SettingsRegistry.navigationGroups.forEach { (groupTitle, cats) ->
                                item(key = "hdr_$groupTitle") {
                                    Text(
                                        text = groupTitle,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                                    )
                                }
                                items(cats, key = { it.name }) { cat ->
                                    SettingsCategoryRow(
                                        categoryId = cat,
                                        selected = false,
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

            SettingsWidthBand.MEDIUM,
            SettingsWidthBand.EXPANDED,
            SettingsWidthBand.LARGE,
            SettingsWidthBand.EXTRA_LARGE -> {
                val sidebarWidth = when (widthBand) {
                    SettingsWidthBand.MEDIUM -> 236.dp
                    SettingsWidthBand.EXPANDED -> 300.dp
                    SettingsWidthBand.LARGE -> 288.dp
                    SettingsWidthBand.EXTRA_LARGE -> 310.dp
                    SettingsWidthBand.COMPACT -> 240.dp
                }
                val contentMaxWidth = when (widthBand) {
                    SettingsWidthBand.EXTRA_LARGE -> 1040.dp
                    else -> 780.dp
                }
                val bandTag = "settings_band_${widthBand.name.lowercase()}"

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(bandTag)
                ) {
                    Column(
                        modifier = Modifier
                            .width(sidebarWidth)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                            .padding(horizontal = 12.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineSmall,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        SettingsSearchField(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            recentSearches = settings.settingsRecentSearches(),
                            onSelectRecent = { searchQuery = it },
                            onClearRecent = onClearSettingsSearchHistory
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(
                            state = navListState,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(bottom = 16.dp + extraBottomPadding),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (searchQuery.isNotBlank()) {
                                if (searchResults.isEmpty()) {
                                    item {
                                        Text(
                                            text = "No matching settings.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(8.dp)
                                        )
                                    }
                                } else {
                                    items(searchResults, key = { it.id }) { entry ->
                                        SearchResultRow(entry = entry, onClick = { navigateToSearchResult(entry) })
                                    }
                                }
                            } else {
                                SettingsRegistry.navigationGroups.forEach { (groupTitle, cats) ->
                                    item(key = "hdr_$groupTitle") {
                                        Text(
                                            text = groupTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(start = 4.dp, top = 8.dp, bottom = 2.dp)
                                        )
                                    }
                                    items(cats, key = { it.name }) { cat ->
                                        SettingsCategoryRow(
                                            categoryId = cat,
                                            selected = selectedCategory == cat,
                                            compactRail = widthBand == SettingsWidthBand.MEDIUM,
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

                    if (widthBand == SettingsWidthBand.EXPANDED) {
                        // Hinge-safe separation between list & detail panes
                        Spacer(Modifier.width(12.dp))
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Spacer(Modifier.width(12.dp))
                    } else {
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        renderDetailBody(
                            Modifier
                                .widthIn(max = contentMaxWidth)
                                .align(Alignment.TopCenter)
                                .fillMaxSize()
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
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("search_result_${entry.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Icon(
                imageVector = categoryIcon(entry.categoryId),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    "${entry.categoryId.title} • ${entry.subsection}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    entry.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
