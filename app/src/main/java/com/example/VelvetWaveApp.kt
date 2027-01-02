package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.data.MusicRepository
import com.example.data.local.PreferencesRepository
import com.example.data.local.VelvetWaveDatabase
import com.example.domain.AlbumPaletteExtractor
import com.example.domain.DevicePerformanceManager
import com.example.domain.DevicePerformanceProfile
import com.example.lyrics.LyricsDiscoveryEngine
import com.example.player.AudioDeviceMonitor
import com.example.player.AudioEffectsManager
import com.example.player.HapticEngine
import com.example.player.PlaybackController
import com.example.settings.CrashSafetyGuard
import com.example.widget.VelvetPlayerWidgetProvider
import java.io.File

class VelvetWaveApp : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()
        CrashSafetyGuard.install(this)
    }

    val performanceProfile: DevicePerformanceProfile by lazy {
        DevicePerformanceManager.detect(this)
    }
    val database by lazy { VelvetWaveDatabase.getInstance(this) }
    val preferencesRepository by lazy { PreferencesRepository(this) }
    val musicRepository by lazy { MusicRepository(this, database, preferencesRepository) }
    val audioEffectsManager by lazy { AudioEffectsManager() }
    val audioDeviceMonitor by lazy { AudioDeviceMonitor(this) }
    val hapticEngine by lazy { HapticEngine(this) }
    @Volatile
    private var lyricsEngineInitialized = false
    val lyricsDiscoveryEngine by lazy {
        lyricsEngineInitialized = true
        LyricsDiscoveryEngine(this)
    }
    @Volatile
    private var playbackControllerInitialized = false

    val playbackController by lazy {
        playbackControllerInitialized = true
        PlaybackController(
            context = this,
            repository = musicRepository,
            preferences = preferencesRepository,
            audioEffectsManager = audioEffectsManager,
            audioDeviceMonitor = audioDeviceMonitor,
            performanceProfile = performanceProfile
        )
    }

    val existingPlaybackController: PlaybackController?
        get() = if (playbackControllerInitialized) playbackController else null

    @Volatile
    private var appImageLoader: ImageLoader? = null

    override fun newImageLoader(): ImageLoader {
        val profile = performanceProfile
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(profile.coilMemoryCachePercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "coil_art_cache"))
                    .maxSizeBytes(profile.coilDiskCacheBytes)
                    .build()
            }
            .allowRgb565(profile.preferRgb565)
            .allowHardware(android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O)
            .crossfade(!profile.disableArtworkCrossfade)
            .respectCacheHeaders(false)
            .build()
            .also { appImageLoader = it }
    }

    fun clearImageMemoryCache() {
        runCatching { appImageLoader?.memoryCache?.clear() }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        runCatching { AlbumPaletteExtractor.trimMemory(level) }
        if (lyricsEngineInitialized) {
            runCatching { lyricsDiscoveryEngine.cacheStore.trimMemory(level) }
        }
        @Suppress("DEPRECATION")
        val shouldClearCaches = level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        if (shouldClearCaches) {
            runCatching { appImageLoader?.memoryCache?.clear() }
            runCatching { VelvetPlayerWidgetProvider.clearMemoryCaches() }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        runCatching { AlbumPaletteExtractor.clearCache() }
        if (lyricsEngineInitialized) {
            runCatching { lyricsDiscoveryEngine.cacheStore.clearMemory() }
        }
        runCatching { appImageLoader?.memoryCache?.clear() }
        runCatching { VelvetPlayerWidgetProvider.clearMemoryCaches() }
    }
}

