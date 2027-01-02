package com.example.domain

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Immutable

enum class DevicePerformanceTier {
    EXTREME_LOW,
    LOW_END,
    BALANCED,
    HIGH_END
}

@Immutable
data class DevicePerformanceProfile(
    val tier: DevicePerformanceTier = DevicePerformanceTier.BALANCED,
    val isLowRamDevice: Boolean = false,
    val memoryClassMb: Int = 192,
    val cpuCores: Int = 4,
    val totalRamMb: Long = 3072L,
    val coilMemoryCachePercent: Double = 0.16,
    val coilDiskCacheBytes: Long = 48L * 1024L * 1024L,
    val preferRgb565: Boolean = false,
    val disableArtworkCrossfade: Boolean = false,
    val forceReducedMotion: Boolean = false,
    val disableContinuousEffects: Boolean = false,
    val positionTickerIntervalMs: Long = 150L,
    val ecoPositionTickerIntervalMs: Long = 300L,
    val exoMinBufferMs: Int = 10_000,
    val exoMaxBufferMs: Int = 25_000,
    val exoBufferForPlaybackMs: Int = 1_500,
    val exoBufferForPlaybackAfterRebufferMs: Int = 3_000,
    val exoTargetBufferBytes: Int = 12 * 1024 * 1024,
    val exoBackBufferMs: Int = 2_000,
    val maxPaletteEntries: Int = 80,
    val paletteSampleSize: Int = 4,
    val thumbnailMaxPx: Int = 512,
    val thumbnailJpegQuality: Int = 88,
    val skipDeepLosslessProbeOnBulkScan: Boolean = false,
    val lyricCardWidthPx: Int = 1080,
    val lyricCardHeightPx: Int = 1350,
    val useRgb565LyricCard: Boolean = false,
    val maxInlineArtExtractsPerScan: Int = 60,
    val deferStartupConnectMs: Long = 60L,
    val deferStartupScanMs: Long = 550L
) {
    val isLowEnd: Boolean
        get() = tier == DevicePerformanceTier.EXTREME_LOW || tier == DevicePerformanceTier.LOW_END

    val isExtremeLow: Boolean
        get() = tier == DevicePerformanceTier.EXTREME_LOW

    val lyricCardBitmapConfig: Bitmap.Config
        get() = if (useRgb565LyricCard) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
}

object DevicePerformanceManager {

    @Volatile
    private var cachedProfile: DevicePerformanceProfile? = null

    fun detect(context: Context): DevicePerformanceProfile {
        cachedProfile?.let { return it }
        val appContext = context.applicationContext ?: context
        val am = runCatching {
            appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        }.getOrNull()

        val isLowRam = runCatching { am?.isLowRamDevice ?: false }.getOrDefault(false)
        val memClass = runCatching { am?.memoryClass ?: 192 }.getOrDefault(192).coerceAtLeast(32)
        val totalRamBytes = runCatching {
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            mi.totalMem
        }.getOrDefault(0L)
        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

        return classify(
            isLowRamDevice = isLowRam,
            memoryClassMb = memClass,
            cpuCores = cores,
            totalRamBytes = totalRamBytes
        ).also { cachedProfile = it }
    }

    fun classify(
        isLowRamDevice: Boolean,
        memoryClassMb: Int,
        cpuCores: Int,
        totalRamBytes: Long = 0L
    ): DevicePerformanceProfile {
        val totalRamMb = if (totalRamBytes > 0L) totalRamBytes / (1024L * 1024L) else (memoryClassMb * 16L)
        val tier = when {
            isLowRamDevice ||
                memoryClassMb <= 96 ||
                (totalRamBytes in 1L..1_610_612_736L) || // <= 1.5 GB RAM
                (cpuCores <= 2 && (memoryClassMb <= 192 || totalRamBytes in 1L..2_684_354_560L)) ->
                DevicePerformanceTier.EXTREME_LOW

            memoryClassMb <= 160 ||
                (totalRamBytes in 1L..2_684_354_560L) || // <= 2.5 GB RAM
                (cpuCores <= 4 && (memoryClassMb <= 192 || totalRamBytes in 1L..3_221_225_472L)) ->
                DevicePerformanceTier.LOW_END

            memoryClassMb <= 256 ||
                (totalRamBytes in 1L..4_831_838_208L) || // <= 4.5 GB RAM
                cpuCores <= 6 -> DevicePerformanceTier.BALANCED

            else -> DevicePerformanceTier.HIGH_END
        }

        return when (tier) {
            DevicePerformanceTier.EXTREME_LOW -> DevicePerformanceProfile(
                tier = tier,
                isLowRamDevice = isLowRamDevice,
                memoryClassMb = memoryClassMb,
                cpuCores = cpuCores,
                totalRamMb = totalRamMb,
                coilMemoryCachePercent = 0.08,
                coilDiskCacheBytes = 12L * 1024L * 1024L,
                preferRgb565 = true,
                disableArtworkCrossfade = true,
                forceReducedMotion = true,
                disableContinuousEffects = true,
                positionTickerIntervalMs = 450L,
                ecoPositionTickerIntervalMs = 750L,
                exoMinBufferMs = 4_000,
                exoMaxBufferMs = 8_000,
                exoBufferForPlaybackMs = 1_000,
                exoBufferForPlaybackAfterRebufferMs = 2_000,
                exoTargetBufferBytes = 3 * 1024 * 1024,
                exoBackBufferMs = 0,
                maxPaletteEntries = 24,
                paletteSampleSize = 8,
                thumbnailMaxPx = 256,
                thumbnailJpegQuality = 76,
                skipDeepLosslessProbeOnBulkScan = true,
                lyricCardWidthPx = 720,
                lyricCardHeightPx = 900,
                useRgb565LyricCard = true,
                maxInlineArtExtractsPerScan = 16,
                deferStartupConnectMs = 160L,
                deferStartupScanMs = 1_400L
            )

            DevicePerformanceTier.LOW_END -> DevicePerformanceProfile(
                tier = tier,
                isLowRamDevice = isLowRamDevice,
                memoryClassMb = memoryClassMb,
                cpuCores = cpuCores,
                totalRamMb = totalRamMb,
                coilMemoryCachePercent = 0.12,
                coilDiskCacheBytes = 24L * 1024L * 1024L,
                preferRgb565 = true,
                disableArtworkCrossfade = true,
                forceReducedMotion = false,
                disableContinuousEffects = true,
                positionTickerIntervalMs = 300L,
                ecoPositionTickerIntervalMs = 350L,
                exoMinBufferMs = 6_000,
                exoMaxBufferMs = 15_000,
                exoBufferForPlaybackMs = 1_200,
                exoBufferForPlaybackAfterRebufferMs = 2_500,
                exoTargetBufferBytes = 8 * 1024 * 1024,
                exoBackBufferMs = 1_000,
                maxPaletteEntries = 40,
                paletteSampleSize = 6,
                thumbnailMaxPx = 256,
                thumbnailJpegQuality = 80,
                skipDeepLosslessProbeOnBulkScan = true,
                lyricCardWidthPx = 720,
                lyricCardHeightPx = 900,
                useRgb565LyricCard = true,
                maxInlineArtExtractsPerScan = 28,
                deferStartupConnectMs = 120L,
                deferStartupScanMs = 1_000L
            )

            DevicePerformanceTier.BALANCED -> DevicePerformanceProfile(
                tier = tier,
                isLowRamDevice = isLowRamDevice,
                memoryClassMb = memoryClassMb,
                cpuCores = cpuCores,
                totalRamMb = totalRamMb,
                coilMemoryCachePercent = 0.18,
                coilDiskCacheBytes = 48L * 1024L * 1024L,
                preferRgb565 = false,
                disableArtworkCrossfade = false,
                forceReducedMotion = false,
                disableContinuousEffects = false,
                positionTickerIntervalMs = 150L,
                ecoPositionTickerIntervalMs = 300L,
                exoMinBufferMs = 10_000,
                exoMaxBufferMs = 25_000,
                exoBufferForPlaybackMs = 1_500,
                exoBufferForPlaybackAfterRebufferMs = 3_000,
                exoTargetBufferBytes = 12 * 1024 * 1024,
                exoBackBufferMs = 2_000,
                maxPaletteEntries = 80,
                paletteSampleSize = 4,
                thumbnailMaxPx = 512,
                thumbnailJpegQuality = 88,
                skipDeepLosslessProbeOnBulkScan = false,
                lyricCardWidthPx = 1080,
                lyricCardHeightPx = 1350,
                useRgb565LyricCard = false,
                maxInlineArtExtractsPerScan = 60,
                deferStartupConnectMs = 60L,
                deferStartupScanMs = 550L
            )

            DevicePerformanceTier.HIGH_END -> DevicePerformanceProfile(
                tier = tier,
                isLowRamDevice = isLowRamDevice,
                memoryClassMb = memoryClassMb,
                cpuCores = cpuCores,
                totalRamMb = totalRamMb,
                coilMemoryCachePercent = 0.22,
                coilDiskCacheBytes = 80L * 1024L * 1024L,
                preferRgb565 = false,
                disableArtworkCrossfade = false,
                forceReducedMotion = false,
                disableContinuousEffects = false,
                positionTickerIntervalMs = 150L,
                ecoPositionTickerIntervalMs = 300L,
                exoMinBufferMs = 12_000,
                exoMaxBufferMs = 32_000,
                exoBufferForPlaybackMs = 1_500,
                exoBufferForPlaybackAfterRebufferMs = 3_000,
                exoTargetBufferBytes = 16 * 1024 * 1024,
                exoBackBufferMs = 5_000,
                maxPaletteEntries = 120,
                paletteSampleSize = 4,
                thumbnailMaxPx = 512,
                thumbnailJpegQuality = 90,
                skipDeepLosslessProbeOnBulkScan = false,
                lyricCardWidthPx = 1080,
                lyricCardHeightPx = 1350,
                useRgb565LyricCard = false,
                maxInlineArtExtractsPerScan = 120,
                deferStartupConnectMs = 0L,
                deferStartupScanMs = 350L
            )
        }
    }
}
