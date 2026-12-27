package com.example.settings

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.data.local.TrackEntity
import com.example.data.model.AudioOutputDeviceInfo
import com.example.data.model.EqualizerState
import com.example.data.model.SignalPathInfo
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object StorageAndDiagnosticsManager {

    private val logBuffer = ArrayDeque<String>(120)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    private val invalidPathCharsRegex = Regex("[\\\\/:*?\"<>|]")
    private const val MAX_STORAGE_SCAN_DEPTH = 8

    @Synchronized
    fun logEvent(level: DebugLogLevel, tag: String, message: String) {
        if (level == DebugLogLevel.OFF) return
        val line = "${timeFormat.format(Date())} [$tag] $message"
        if (logBuffer.size >= 120) logBuffer.removeFirst()
        logBuffer.addLast(line)
    }

    @Synchronized
    fun recentLogs(): List<String> = logBuffer.toList()

    fun measureStorage(context: Context, indexedTracks: List<TrackEntity>): StorageUsageBreakdown {
        val dbBytes = dirOrFileSize(context.getDatabasePath("velvetwave.db")) +
            dirOrFileSize(context.getDatabasePath("velvetwave.db-wal")) +
            dirOrFileSize(context.getDatabasePath("velvetwave.db-shm"))
        val artworksBytes = dirOrFileSize(File(context.filesDir, "artworks"))
        val lyricsBytes = dirOrFileSize(File(context.filesDir, "lyrics_cache"))
        val tempBytes = dirOrFileSize(context.cacheDir)
        val logsBytes = dirOrFileSize(File(context.filesDir, "logs"))
        val sourceBytes = indexedTracks.sumOf { it.fileSizeBytes.coerceAtLeast(0L) }

        return StorageUsageBreakdown(
            indexedSourceBytes = sourceBytes,
            databaseBytes = dbBytes,
            artworkCacheBytes = artworksBytes,
            lyricsCacheBytes = lyricsBytes,
            tempCacheBytes = tempBytes,
            logBytes = logsBytes
        )
    }

    fun clearArtworkCache(context: Context): Int {
        val artDir = File(context.filesDir, "artworks")
        val coilDir = File(context.cacheDir, "coil_art_cache")
        val legacyCoilDir = File(context.cacheDir, "image_cache")
        return deleteChildren(artDir) + deleteChildren(coilDir) + deleteChildren(legacyCoilDir)
    }

    fun clearTempCache(context: Context): Int {
        return deleteChildren(context.cacheDir)
    }

    fun buildDiagnosticReport(
        settings: UserSettings,
        signalPath: SignalPathInfo?,
        eqState: EqualizerState,
        outputDevices: List<AudioOutputDeviceInfo>,
        storage: StorageUsageBreakdown,
        indexedTrackCount: Int,
        includeCountsOnly: Boolean = true
    ): String = buildString {
        appendLine("VelvetWave Diagnostic Report")
        appendLine("Generated: ${Date()}")
        appendLine("App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} • Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        appendLine("Database Schema: VelvetWaveDatabase v7 • Settings Schema v${settings.schemaVersion}")
        appendLine("Indexed Library Tracks: $indexedTrackCount")
        appendLine("Storage (App DB): ${formatMb(storage.databaseBytes)}")
        appendLine("Storage (Artwork Cache): ${formatMb(storage.artworkCacheBytes)}")
        appendLine("Storage (Temp Cache): ${formatMb(storage.tempCacheBytes)}")
        appendLine("")
        appendLine("--- Audio Engine & Signal Path ---")
        appendLine("Engine: AndroidX Media3 ExoPlayer")
        appendLine("Equalizer Hardware Available: ${eqState.hardwareAvailable} • Enabled: ${eqState.enabled}")
        appendLine("Eco-HiFi Offload: ${settings.ecoHiFiMode}")
        if (signalPath != null) {
            appendLine("Active Output Route: ${signalPath.outputDeviceLabel}")
            appendLine("Signal: ${if (includeCountsOnly) signalPath.codec else signalPath.badgeText}")
            appendLine("Audio Session ID: ${signalPath.audioSessionId}")
        } else {
            appendLine("Active Signal: Idle (no active playback)")
        }
        appendLine("Detected Audio Outputs (${outputDevices.size}):")
        outputDevices.forEach { d ->
            val maxRate = d.sampleRatesHz.maxOrNull()?.let { "${it / 1000} kHz" } ?: "Standard PCM"
            appendLine(" - ${d.name} ($maxRate)")
        }
        appendLine("")
        appendLine("--- Privacy Guarantees ---")
        appendLine("Offline-First Mode: ${settings.offlineFirstMode} (no account or background telemetry)")
        appendLine("")
        appendLine("--- Recent Diagnostic Logs ---")
        val logs = recentLogs()
        if (logs.isEmpty()) appendLine("(No recent diagnostic log events)")
        else logs.forEach { appendLine(it) }
    }

    fun formatFilenamePreview(template: String, track: TrackEntity?): String {
        val t = track ?: TrackEntity(
            id = "sample",
            title = "Midnight Prism",
            artist = "VelvetWave Lab",
            albumArtist = "VelvetWave Lab",
            album = "Analog Sessions",
            durationMs = 240_000L,
            audioUri = "",
            artworkKey = "",
            codec = "FLAC",
            sampleRateHz = 96_000,
            bitDepth = 24,
            bitrateKbps = 2400,
            genre = "Ambient",
            mood = "Warm",
            bpm = 84,
            releaseYear = 2025,
            trackNumber = 1,
            discNumber = 1
        )
        val ext = t.codec.lowercase().ifBlank { "flac" }
        val num = if (t.trackNumber > 0) String.format(Locale.US, "%02d", t.trackNumber) else "01"
        val yr = if (t.releaseYear > 0) t.releaseYear.toString() else "2025"
        return template
            .replace("{Artist}", sanitizePathPart(t.artist))
            .replace("{AlbumArtist}", sanitizePathPart(t.effectiveAlbumArtist))
            .replace("{Album}", sanitizePathPart(t.album))
            .replace("{Year}", yr)
            .replace("{TrackNumber}", num)
            .replace("{Title}", sanitizePathPart(t.title))
            .replace("{Genre}", sanitizePathPart(t.genre))
            .replace("{Extension}", ext)
    }

    private fun sanitizePathPart(raw: String): String =
        raw.replace(invalidPathCharsRegex, "_").trim().ifBlank { "Unknown" }

    private fun dirOrFileSize(file: File?, depth: Int = 0): Long {
        if (file == null || !file.exists() || depth > MAX_STORAGE_SCAN_DEPTH) return 0L
        if (file.isFile) return file.length()
        var sum = 0L
        file.listFiles()?.forEach { child ->
            sum += dirOrFileSize(child, depth + 1)
        }
        return sum
    }

    private fun deleteChildren(dir: File?): Int {
        if (dir == null || !dir.exists()) return 0
        var count = 0
        dir.listFiles()?.forEach { child ->
            if (child.deleteRecursively()) count++
        }
        return count
    }

    fun formatMb(bytes: Long): String {
        val mb = bytes / 1_048_576.0
        return if (mb < 0.1 && bytes > 0L) {
            String.format(Locale.US, "%.0f KB", bytes / 1024.0)
        } else {
            String.format(Locale.US, "%.2f MB", mb)
        }
    }
}
