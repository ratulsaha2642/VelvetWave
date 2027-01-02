package com.example.ui.settings

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.example.BuildConfig
import com.example.R
import com.example.settings.AppReleaseInfo
import com.example.settings.AppUpdateChecker
import com.example.settings.UpdateCheckResult
import com.example.settings.UserSettings
import com.example.ui.theme.VelvetShapes
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AppUpdateSection(
    settings: UserSettings,
    highlightedSettingId: String?,
    onUpdate: ((UserSettings) -> UserSettings) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(false) }
    var lastResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var pendingUpdate by remember { mutableStateOf<AppReleaseInfo?>(null) }

    val lastCheckedText = remember(settings.lastUpdateCheckMs) {
        if (settings.lastUpdateCheckMs <= 0L) null
        else SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(settings.lastUpdateCheckMs))
    }

    val checkSubtitle = when (val result = lastResult) {
        is UpdateCheckResult.UpToDate ->
            stringResource(R.string.updates_up_to_date_subtitle, result.latestVersion)
        is UpdateCheckResult.UpdateAvailable ->
            stringResource(R.string.updates_available_subtitle, result.release.versionName)
        is UpdateCheckResult.Error -> result.message
        UpdateCheckResult.NotConfigured ->
            stringResource(R.string.updates_check_default_subtitle)
        null -> if (lastCheckedText != null) {
            stringResource(R.string.updates_last_checked_subtitle, lastCheckedText)
        } else {
            stringResource(R.string.updates_check_default_subtitle)
        }
    }

    val statusBadge = when {
        isChecking -> stringResource(R.string.updates_badge_checking)
        lastResult is UpdateCheckResult.UpdateAvailable -> stringResource(R.string.updates_badge_available)
        lastResult is UpdateCheckResult.UpToDate -> stringResource(R.string.updates_badge_latest)
        else -> null
    }

    SettingsSectionCard(
        title = stringResource(R.string.updates_section_title),
        density = settings.interfaceDensity
    ) {
        SettingsActionRow(
            settingId = "check_for_updates",
            title = stringResource(R.string.updates_check_title),
            subtitle = checkSubtitle,
            icon = Icons.Filled.SystemUpdate,
            badge = statusBadge,
            onClick = {
                if (isChecking) return@SettingsActionRow
                isChecking = true
                scope.launch {
                    val result = AppUpdateChecker.checkForUpdates(
                        context = context.applicationContext,
                        manifestUrl = AppUpdateChecker.MANIFEST_URL,
                        currentVersionName = BuildConfig.VERSION_NAME,
                        currentVersionCode = AppUpdateChecker.getInstalledVersionCode(context.applicationContext),
                        forceRefresh = true
                    )
                    lastResult = result
                    isChecking = false
                    if (result is UpdateCheckResult.UpToDate || result is UpdateCheckResult.UpdateAvailable) {
                        val ts = when (result) {
                            is UpdateCheckResult.UpToDate -> result.checkedAtMs
                            is UpdateCheckResult.UpdateAvailable -> result.checkedAtMs
                            else -> System.currentTimeMillis()
                        }
                        onUpdate { it.copy(lastUpdateCheckMs = ts) }
                    }
                    if (result is UpdateCheckResult.UpdateAvailable) {
                        pendingUpdate = result.release
                    }
                }
            },
            highlightedSettingId = highlightedSettingId
        )

        if (isChecking) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("update_check_progress")
            ) {
                com.example.ui.components.VelvetLoadingIndicator(
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(R.string.updates_checking_progress),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    val release = pendingUpdate
    if (release != null) {
        UpdateAvailableDialog(
            currentVersion = BuildConfig.VERSION_NAME,
            release = release,
            onDismiss = { pendingUpdate = null },
            onDownload = {
                openTrustedUpdateUrl(context, release.apkDownloadUrl ?: release.releaseUrl)
                pendingUpdate = null
            },
            onOpenDetails = {
                openTrustedUpdateUrl(context, release.releaseUrl)
            }
        )
    }
}

@Composable
private fun UpdateAvailableDialog(
    currentVersion: String,
    release: AppReleaseInfo,
    onDismiss: () -> Unit,
    onDownload: () -> Unit,
    onOpenDetails: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = VelvetShapes.dialog,
        icon = {
            Icon(
                imageVector = Icons.Filled.CloudDownload,
                contentDescription = stringResource(R.string.updates_available_title)
            )
        },
        title = { Text(stringResource(R.string.updates_available_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = stringResource(
                            R.string.updates_version_comparison,
                            currentVersion,
                            release.versionName
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                if (release.publishedAt.isNotBlank()) {
                    Text(
                        text = release.publishedAt,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (release.apkSizeBytes > 0L) {
                    val sizeText = AppUpdateChecker.formatFileSize(release.apkSizeBytes)
                    if (sizeText.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.updates_download_size, sizeText),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (release.notes.isNotBlank()) {
                    Text(
                        text = release.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDownload,
                modifier = Modifier.testTag("download_update_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudDownload,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.updates_action_download))
            }
        },
        dismissButton = {
            Row {
                if (release.apkDownloadUrl != null) {
                    TextButton(
                        onClick = onOpenDetails,
                        modifier = Modifier.testTag("release_notes_update_button")
                    ) {
                        Text(stringResource(R.string.updates_action_details))
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("later_update_button")
                ) {
                    Text(stringResource(R.string.updates_action_later))
                }
            }
        }
    )
}

private fun openTrustedUpdateUrl(context: Context, url: String) {
    if (!AppUpdateChecker.isValidUpdateUrl(url)) return
    val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
