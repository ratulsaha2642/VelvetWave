package com.example.domain

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.core.net.toUri
import androidx.palette.graphics.Palette
import com.example.R
import com.example.ui.theme.AccentDefaultDark
import com.example.ui.theme.AlbumAccentPalette
import com.example.ui.theme.SecondaryWarm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object AlbumPaletteExtractor {

    private const val DEFAULT_CACHE_CAPACITY = 48

    @Volatile
    private var cache: LruCache<String, AlbumAccentPalette> = LruCache(DEFAULT_CACHE_CAPACITY)
    private val cacheLock = Any()

    fun configureCapacity(maxEntries: Int) {
        val safeCap = maxEntries.coerceIn(12, 160)
        synchronized(cacheLock) {
            if (cache.maxSize() != safeCap) {
                cache.resize(safeCap)
            }
        }
    }

    fun cacheSize(): Int = synchronized(cacheLock) { cache.size() }

    fun clearCache() {
        synchronized(cacheLock) {
            cache.evictAll()
        }
    }

    fun trimMemory(level: Int) {
        synchronized(cacheLock) {
            @Suppress("DEPRECATION")
            when {
                level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
                    level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                    cache.evictAll()
                }
                level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                    level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                    cache.trimToSize((cache.size() / 2).coerceAtLeast(0))
                }
            }
        }
    }

    fun resolveDrawableId(artworkKey: String): Int? {
        return when (artworkKey) {
            "img_album_obsidian_echo" -> R.drawable.img_album_obsidian_echo
            "img_album_aurora_drift" -> R.drawable.img_album_aurora_drift
            "img_album_velvet_horizon" -> R.drawable.img_album_velvet_horizon
            "img_album_analog_rain" -> R.drawable.img_album_analog_rain
            else -> null
        }
    }

    suspend fun extractPalette(context: Context, artworkKey: String): AlbumAccentPalette {
        if (artworkKey.isBlank()) return AlbumAccentPalette()
        val profile = DevicePerformanceManager.detect(context)
        configureCapacity(profile.maxPaletteEntries)

        synchronized(cacheLock) {
            cache.get(artworkKey)?.let { return it }
        }

        return withContext(Dispatchers.IO) {
            synchronized(cacheLock) {
                cache.get(artworkKey)?.let { return@withContext it }
            }
            val bitmap: Bitmap? = loadBitmapForCard(
                context = context,
                artworkKey = artworkKey,
                sampleSize = profile.paletteSampleSize,
                preferRgb565 = true,
                maxTargetPx = 64
            )
            val extracted = if (bitmap != null && !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
                try {
                    val palette = runCatching {
                        Palette.from(bitmap)
                            .maximumColorCount(12)
                            .resizeBitmapArea(4096)
                            .generate()
                    }.getOrNull()
                    val vibrant = palette?.lightVibrantSwatch?.rgb
                        ?: palette?.vibrantSwatch?.rgb
                        ?: palette?.dominantSwatch?.rgb
                    val secondary = palette?.mutedSwatch?.rgb
                        ?: palette?.lightMutedSwatch?.rgb
                        ?: palette?.vibrantSwatch?.rgb
                    val deep = palette?.darkMutedSwatch?.rgb
                        ?: palette?.darkVibrantSwatch?.rgb

                    AlbumAccentPalette(
                        dominant = vibrant?.let { Color(it) } ?: AccentDefaultDark,
                        vibrant = secondary?.let { Color(it) } ?: SecondaryWarm,
                        deepBackdrop = deep?.let { blendTowardStudio(Color(it)) } ?: Color(0xFF17171D)
                    ).also { result ->
                        synchronized(cacheLock) {
                            cache.put(artworkKey, result)
                        }
                    }
                } finally {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
            } else {
                if (bitmap != null && !bitmap.isRecycled) bitmap.recycle()
                AlbumAccentPalette()
            }

            extracted
        }
    }

    private fun blendTowardStudio(color: Color): Color {
        val base = 0.075f
        return Color(
            red = base * 0.62f + color.red * 0.38f,
            green = base * 0.62f + color.green * 0.38f,
            blue = base * 0.62f + color.blue * 0.38f,
            alpha = 1f
        )
    }

    fun loadBitmapForCard(
        context: Context,
        artworkKey: String,
        sampleSize: Int = 1,
        preferRgb565: Boolean = false,
        maxTargetPx: Int = 0
    ): Bitmap? {
        if (artworkKey.isBlank()) return null
        return try {
            val computedSample = if (maxTargetPx > 0) {
                computeBoundsSampleSize(context, artworkKey, maxTargetPx).coerceAtLeast(sampleSize)
            } else {
                sampleSize.coerceAtLeast(1)
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = computedSample
                inPreferredConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            decodeBitmap(context, artworkKey, opts)
        } catch (_: OutOfMemoryError) {
            clearCache()
            null
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun computeBoundsSampleSize(
        context: Context,
        artworkKey: String,
        maxTargetPx: Int
    ): Int {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decodeBitmap(context, artworkKey, boundsOpts)
        val width = boundsOpts.outWidth
        val height = boundsOpts.outHeight
        if (width <= 0 || height <= 0) return 1
        var inSampleSize = 1
        while (width / (inSampleSize * 2) >= maxTargetPx && height / (inSampleSize * 2) >= maxTargetPx) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun decodeBitmap(
        context: Context,
        artworkKey: String,
        opts: BitmapFactory.Options
    ): Bitmap? {
        return when {
            artworkKey.startsWith("file://") -> {
                val file = File(artworkKey.toUri().path.orEmpty())
                if (file.exists()) BitmapFactory.decodeFile(file.absolutePath, opts) else null
            }
            artworkKey.startsWith("content://") -> {
                context.contentResolver.openInputStream(artworkKey.toUri())?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
            else -> {
                val resId = resolveDrawableId(artworkKey) ?: return null
                BitmapFactory.decodeResource(context.resources, resId, opts)
            }
        }
    }
}

