package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import com.example.MainActivity
import com.example.R
import com.example.VelvetWaveApp
import com.example.data.local.TrackEntity
import com.example.data.model.PlayerPlaybackState
import com.example.domain.DevicePerformanceManager
import com.example.player.MediaNotificationManager
import com.example.settings.DebugLogLevel
import com.example.settings.StorageAndDiagnosticsManager
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Adaptive home-screen widget supporting 4x2 full, 3x1 compact, and 2x1 mini sizes,
 * dynamic Light/Dark + Material You colors, rounded artwork, playback progress bar,
 * favorite toggle, and cold-start safe transport controls across Android 7–16.
 */
class VelvetPlaybackWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        onProviderEnabled()
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        onAnyProviderDisabled(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        invalidateWidgetPresenceCache()
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgetIds(
            provider = this,
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetIds = appWidgetIds,
            preferCompact = false
        )
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateSingleWidgetOptions(
            provider = this,
            context = context,
            appWidgetManager = appWidgetManager,
            appWidgetId = appWidgetId,
            newOptions = newOptions,
            preferCompact = false
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        handleActionIfSupported(this, context, intent)
    }

    private data class ColdStartQueue(
        val tracks: List<TrackEntity>,
        val index: Int,
        val positionMs: Long
    )

    companion object {
        const val ACTION_PLAY_PAUSE = "com.example.velvetwave.widget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.velvetwave.widget.ACTION_NEXT"
        const val ACTION_PREVIOUS = "com.example.velvetwave.widget.ACTION_PREVIOUS"
        const val ACTION_TOGGLE_FAVORITE = "com.example.velvetwave.widget.ACTION_TOGGLE_FAVORITE"
        const val ACTION_SHUFFLE = "com.example.velvetwave.widget.ACTION_SHUFFLE"
        const val ACTION_REPEAT = "com.example.velvetwave.widget.ACTION_REPEAT"

        private const val COMPACT_HEIGHT_THRESHOLD_DP = 114
        private const val MINI_WIDTH_THRESHOLD_DP = 200
        private const val UPDATE_DEBOUNCE_MS = 120L

        private val SUPPORTED_ACTIONS = setOf(
            ACTION_PLAY_PAUSE,
            ACTION_NEXT,
            ACTION_PREVIOUS,
            ACTION_TOGGLE_FAVORITE,
            ACTION_SHUFFLE,
            ACTION_REPEAT
        )

        internal val widgetScope = CoroutineScope(
            SupervisorJob() + Dispatchers.Main.immediate + CoroutineExceptionHandler { _, err ->
                StorageAndDiagnosticsManager.logEvent(
                    DebugLogLevel.ERRORS,
                    "VelvetWidget",
                    "Widget update error: ${err.javaClass.simpleName}: ${err.localizedMessage.orEmpty()}"
                )
            }
        )

        private val artCacheLock = Any()

        @Volatile
        private var hasWidgetsCache: Boolean? = null

        @Volatile
        private var cachedArtKey: String? = null

        @Volatile
        private var cachedArtBitmap: Bitmap? = null

        @Volatile
        private var pendingUpdateJob: Job? = null

        internal fun onProviderEnabled() {
            hasWidgetsCache = true
        }

        internal fun invalidateWidgetPresenceCache() {
            hasWidgetsCache = null
        }

        internal fun onAnyProviderDisabled(context: Context) {
            val appContext = context.applicationContext
            val stillHasAny = runCatching {
                val mgr = AppWidgetManager.getInstance(appContext)
                mgr.getAppWidgetIds(ComponentName(appContext, VelvetPlaybackWidgetProvider::class.java)).isNotEmpty() ||
                    mgr.getAppWidgetIds(ComponentName(appContext, VelvetCompactWidgetProvider::class.java)).isNotEmpty() ||
                    mgr.getAppWidgetIds(ComponentName(appContext, VelvetCassetteWidgetProvider::class.java)).isNotEmpty()
            }.getOrDefault(false)
            if (!stillHasAny) {
                hasWidgetsCache = false
                pendingUpdateJob?.cancel()
                pendingUpdateJob = null
                clearMemoryCaches()
            } else {
                hasWidgetsCache = true
            }
        }

        internal fun updateWidgetIds(
            provider: AppWidgetProvider,
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            preferCompact: Boolean
        ) {
            if (appWidgetIds.isEmpty()) {
                hasWidgetsCache = null
                return
            }
            hasWidgetsCache = true
            val pendingResult = provider.goAsync()
            widgetScope.launch {
                try {
                    val app = context.applicationContext as? VelvetWaveApp
                    val state = app?.existingPlaybackController?.state?.value ?: PlayerPlaybackState()
                    val track = state.currentTrack ?: resolveFallbackTrack(app)
                    val posMs = if (state.currentTrack != null) state.positionMs else 0L
                    val durMs = if (state.currentTrack != null) {
                        state.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
                    } else {
                        track?.durationMs ?: 0L
                    }
                    withContext(Dispatchers.IO) {
                        val artBitmap = loadRoundedArtwork(context, track?.artworkKey.orEmpty())
                        appWidgetIds.forEach { widgetId ->
                            val options = runCatching { appWidgetManager.getAppWidgetOptions(widgetId) }.getOrNull()
                            val views = buildResponsiveRemoteViews(
                                context = context,
                                track = track,
                                isPlaying = state.isPlaying,
                                positionMs = posMs,
                                durationMs = durMs,
                                options = options,
                                preloadedArt = artBitmap,
                                preferCompact = preferCompact
                            )
                            runCatching { appWidgetManager.updateAppWidget(widgetId, views) }
                        }
                    }
                } finally {
                    runCatching { pendingResult?.finish() }
                }
            }
        }

        internal fun updateSingleWidgetOptions(
            provider: AppWidgetProvider,
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            newOptions: Bundle,
            preferCompact: Boolean
        ) {
            val pendingResult = provider.goAsync()
            widgetScope.launch {
                try {
                    val app = context.applicationContext as? VelvetWaveApp
                    val state = app?.existingPlaybackController?.state?.value ?: PlayerPlaybackState()
                    val track = state.currentTrack ?: resolveFallbackTrack(app)
                    val posMs = if (state.currentTrack != null) state.positionMs else 0L
                    val durMs = if (state.currentTrack != null) {
                        state.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
                    } else {
                        track?.durationMs ?: 0L
                    }
                    withContext(Dispatchers.IO) {
                        val artBitmap = loadRoundedArtwork(context, track?.artworkKey.orEmpty())
                        val views = buildResponsiveRemoteViews(
                            context = context,
                            track = track,
                            isPlaying = state.isPlaying,
                            positionMs = posMs,
                            durationMs = durMs,
                            options = newOptions,
                            preloadedArt = artBitmap,
                            preferCompact = preferCompact
                        )
                        runCatching { appWidgetManager.updateAppWidget(appWidgetId, views) }
                    }
                } finally {
                    runCatching { pendingResult?.finish() }
                }
            }
        }

        internal fun handleActionIfSupported(
            provider: AppWidgetProvider,
            context: Context,
            intent: Intent
        ) {
            val action = intent.action ?: return
            if (action !in SUPPORTED_ACTIONS) return

            val pendingResult = provider.goAsync()
            widgetScope.launch {
                try {
                    val app = context.applicationContext as? VelvetWaveApp ?: return@launch
                    when (action) {
                        ACTION_PLAY_PAUSE -> {
                            val controller = app.playbackController
                            val cur = controller.state.value.currentTrack
                            if (cur != null) {
                                controller.togglePlayPause()
                            } else {
                                val start = withContext(Dispatchers.IO) { resolveColdStartQueue(app) }
                                if (start != null) {
                                    controller.playQueue(start.tracks, start.index, start.positionMs)
                                }
                            }
                        }
                        ACTION_NEXT -> {
                            val controller = app.playbackController
                            if (controller.state.value.currentTrack != null) {
                                controller.skipNext()
                            } else {
                                val start = withContext(Dispatchers.IO) { resolveColdStartQueue(app) }
                                if (start != null && start.tracks.isNotEmpty()) {
                                    val nextIdx = (start.index + 1) % start.tracks.size
                                    controller.playQueue(start.tracks, nextIdx, 0L)
                                }
                            }
                        }
                        ACTION_PREVIOUS -> {
                            val controller = app.playbackController
                            if (controller.state.value.currentTrack != null) {
                                controller.skipPrevious()
                            } else {
                                val start = withContext(Dispatchers.IO) { resolveColdStartQueue(app) }
                                if (start != null && start.tracks.isNotEmpty()) {
                                    val prevIdx = (start.index - 1 + start.tracks.size) % start.tracks.size
                                    controller.playQueue(start.tracks, prevIdx, 0L)
                                }
                            }
                        }
                        ACTION_TOGGLE_FAVORITE -> {
                            val existingController = app.existingPlaybackController
                            val active = existingController?.state?.value?.currentTrack ?: resolveFallbackTrack(app)
                            if (active != null) {
                                val nextFav = !active.isFavorite
                                val updated = active.copy(isFavorite = nextFav)
                                existingController?.refreshTrackInQueue(updated)
                                withContext(Dispatchers.IO) {
                                    runCatching { app.musicRepository.toggleFavorite(active.id, nextFav) }
                                }
                                val nextState = (existingController?.state?.value ?: PlayerPlaybackState())
                                    .copy(currentTrack = updated)
                                requestUpdate(context, nextState)
                            }
                        }
                        ACTION_SHUFFLE -> {
                            val controller = app.playbackController
                            controller.toggleShuffle()
                        }
                        ACTION_REPEAT -> {
                            val controller = app.playbackController
                            controller.cycleRepeatMode()
                        }
                    }
                } finally {
                    runCatching { pendingResult?.finish() }
                }
            }
        }

        private suspend fun resolveColdStartQueue(app: VelvetWaveApp): ColdStartQueue? {
            return runCatching {
                val tracks = app.musicRepository.tracksFlow.first()
                if (tracks.isEmpty()) return@runCatching null
                val settings = app.preferencesRepository.settingsFlow.first()
                val idx = tracks.indexOfFirst { it.id == settings.lastPlayedTrackId }.takeIf { it >= 0 } ?: 0
                val pos = if (settings.rememberPlaybackPosition) settings.lastPositionMs.coerceAtLeast(0L) else 0L
                ColdStartQueue(tracks = tracks, index = idx, positionMs = pos)
            }.getOrNull()
        }

        fun clearMemoryCaches() {
            synchronized(artCacheLock) {
                cachedArtKey = null
                cachedArtBitmap = null
            }
        }

        fun requestUpdate(context: Context, state: PlayerPlaybackState) {
            if (hasWidgetsCache == false) return
            val appContext = context.applicationContext
            pendingUpdateJob?.cancel()
            pendingUpdateJob = widgetScope.launch {
                delay(UPDATE_DEBOUNCE_MS)
                withContext(Dispatchers.IO) {
                    val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull()
                    if (manager == null) {
                        hasWidgetsCache = false
                        return@withContext
                    }
                    val fullIds = runCatching {
                        manager.getAppWidgetIds(ComponentName(appContext, VelvetPlaybackWidgetProvider::class.java))
                    }.getOrDefault(intArrayOf())
                    val compactIds = runCatching {
                        manager.getAppWidgetIds(ComponentName(appContext, VelvetCompactWidgetProvider::class.java))
                    }.getOrDefault(intArrayOf())
                    val cassetteIds = runCatching {
                        manager.getAppWidgetIds(ComponentName(appContext, VelvetCassetteWidgetProvider::class.java))
                    }.getOrDefault(intArrayOf())
                    if (fullIds.isEmpty() && compactIds.isEmpty() && cassetteIds.isEmpty()) {
                        hasWidgetsCache = false
                        return@withContext
                    }
                    hasWidgetsCache = true
                    val track = state.currentTrack
                    val artBitmap = loadRoundedArtwork(appContext, track?.artworkKey.orEmpty())
                    val durMs = state.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
                    fullIds.forEach { widgetId ->
                        val options = runCatching { manager.getAppWidgetOptions(widgetId) }.getOrNull()
                        val views = buildResponsiveRemoteViews(
                            context = appContext,
                            track = track,
                            isPlaying = state.isPlaying,
                            positionMs = state.positionMs,
                            durationMs = durMs,
                            options = options,
                            preloadedArt = artBitmap,
                            preferCompact = false
                        )
                        runCatching { manager.updateAppWidget(widgetId, views) }
                    }
                    compactIds.forEach { widgetId ->
                        val options = runCatching { manager.getAppWidgetOptions(widgetId) }.getOrNull()
                        val views = buildResponsiveRemoteViews(
                            context = appContext,
                            track = track,
                            isPlaying = state.isPlaying,
                            positionMs = state.positionMs,
                            durationMs = durMs,
                            options = options,
                            preloadedArt = artBitmap,
                            preferCompact = true
                        )
                        runCatching { manager.updateAppWidget(widgetId, views) }
                    }
                    cassetteIds.forEach { widgetId ->
                        val options = runCatching { manager.getAppWidgetOptions(widgetId) }.getOrNull()
                        val views = VelvetCassetteWidgetProvider.buildResponsiveRemoteViews(
                            context = appContext,
                            state = state,
                            options = options,
                            preloadedArt = artBitmap
                        )
                        runCatching { manager.updateAppWidget(widgetId, views) }
                    }
                }
            }
        }

        private fun buildResponsiveRemoteViews(
            context: Context,
            track: TrackEntity?,
            isPlaying: Boolean,
            positionMs: Long,
            durationMs: Long,
            options: Bundle?,
            preloadedArt: Bitmap?,
            preferCompact: Boolean = false
        ): RemoteViews {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val miniViews = populateRemoteViews(
                    context, track, isPlaying, positionMs, durationMs,
                    R.layout.widget_velvet_playback_mini, preloadedArt
                )
                val compactViews = populateRemoteViews(
                    context, track, isPlaying, positionMs, durationMs,
                    R.layout.widget_velvet_playback_compact, preloadedArt
                )
                val fullViews = populateRemoteViews(
                    context, track, isPlaying, positionMs, durationMs,
                    R.layout.widget_velvet_playback, preloadedArt
                )
                return RemoteViews(
                    mapOf(
                        SizeF(140f, 48f) to miniViews,
                        SizeF(210f, 48f) to compactViews,
                        SizeF(250f, 120f) to fullViews
                    )
                )
            }
            val layoutResId = selectLayoutForOptions(options, preferCompact = preferCompact)
            return populateRemoteViews(context, track, isPlaying, positionMs, durationMs, layoutResId, preloadedArt)
        }

        internal fun selectLayoutForOptions(options: Bundle?, preferCompact: Boolean = false): Int {
            if (options == null) {
                return if (preferCompact) R.layout.widget_velvet_playback_compact else R.layout.widget_velvet_playback
            }
            val defaultHeight = if (preferCompact) 56 else 120
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, defaultHeight)
            return when {
                minWidth in 1 until MINI_WIDTH_THRESHOLD_DP -> R.layout.widget_velvet_playback_mini
                minHeight in 1 until COMPACT_HEIGHT_THRESHOLD_DP -> R.layout.widget_velvet_playback_compact
                else -> R.layout.widget_velvet_playback
            }
        }

        internal suspend fun buildRemoteViews(
            context: Context,
            track: TrackEntity?,
            isPlaying: Boolean,
            positionMs: Long = 0L,
            durationMs: Long = track?.durationMs ?: 0L,
            @LayoutRes layoutResId: Int = R.layout.widget_velvet_playback
        ): RemoteViews {
            val artBitmap = withContext(Dispatchers.IO) {
                loadRoundedArtwork(context, track?.artworkKey.orEmpty())
            }
            return populateRemoteViews(context, track, isPlaying, positionMs, durationMs, layoutResId, artBitmap)
        }

        private fun populateRemoteViews(
            context: Context,
            track: TrackEntity?,
            isPlaying: Boolean,
            positionMs: Long,
            durationMs: Long,
            @LayoutRes layoutResId: Int,
            artBitmap: Bitmap?
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutResId)
            val isFull = layoutResId == R.layout.widget_velvet_playback
            val isMini = layoutResId == R.layout.widget_velvet_playback_mini

            if (!isMini) {
                if (track != null) {
                    views.setTextViewText(R.id.widget_title, track.title)
                    views.setTextViewText(
                        R.id.widget_subtitle,
                        if (track.album.isNotBlank() && track.album != "Unknown Album") {
                            "${track.artist} • ${track.album}"
                        } else {
                            track.artist
                        }
                    )
                } else {
                    views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_idle_title))
                    views.setTextViewText(R.id.widget_subtitle, context.getString(R.string.widget_idle_subtitle))
                }
            }

            if (isFull) {
                val badge = if (track != null) {
                    if (track.isLossless && track.sampleRateHz > 0) {
                        "${track.codec} • ${track.sampleRateHz / 1000}kHz"
                    } else {
                        track.codec.ifBlank { context.getString(R.string.app_name) }
                    }
                } else {
                    context.getString(R.string.app_name)
                }
                views.setTextViewText(R.id.widget_badge, badge)
                views.setImageViewResource(
                    R.id.widget_btn_favorite,
                    if (track?.isFavorite == true) R.drawable.ic_widget_favorite_filled else R.drawable.ic_widget_favorite_border
                )
                val progressPermille = if (track != null && durationMs > 0L) {
                    ((positionMs.coerceIn(0L, durationMs) * 1000L) / durationMs).toInt().coerceIn(0, 1000)
                } else {
                    0
                }
                views.setProgressBar(R.id.widget_progress, 1000, progressPermille, false)
                views.setOnClickPendingIntent(R.id.widget_btn_prev, actionIntent(context, ACTION_PREVIOUS, 103))
                views.setOnClickPendingIntent(R.id.widget_btn_favorite, actionIntent(context, ACTION_TOGGLE_FAVORITE, 104))
            }

            views.setImageViewResource(
                R.id.widget_btn_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )

            if (artBitmap != null && !artBitmap.isRecycled) {
                views.setImageViewBitmap(R.id.widget_artwork, artBitmap)
            } else {
                views.setImageViewResource(R.id.widget_artwork, R.drawable.ic_velvetwave_mark)
            }

            val openIntent = PendingIntent.getActivity(
                context,
                100,
                Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_MAIN
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    putExtra(MediaNotificationManager.EXTRA_OPEN_NOW_PLAYING, track != null)
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            views.setOnClickPendingIntent(R.id.widget_artwork_frame, openIntent)
            if (!isMini) {
                views.setOnClickPendingIntent(R.id.widget_metadata_area, openIntent)
            }
            views.setOnClickPendingIntent(R.id.widget_btn_play_pause, actionIntent(context, ACTION_PLAY_PAUSE, 101))
            views.setOnClickPendingIntent(R.id.widget_btn_next, actionIntent(context, ACTION_NEXT, 102))

            return views
        }

        internal fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, VelvetPlaybackWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        internal suspend fun resolveFallbackTrack(app: VelvetWaveApp?): TrackEntity? {
            if (app == null) return null
            return withContext(Dispatchers.IO) {
                runCatching {
                    val settings = app.preferencesRepository.settingsFlow.first()
                    val tracks = app.musicRepository.tracksFlow.first()
                    tracks.firstOrNull { it.id == settings.lastPlayedTrackId } ?: tracks.firstOrNull()
                }.getOrNull()
            }
        }

        internal fun loadRoundedArtwork(context: Context, artworkKey: String): Bitmap? {
            if (artworkKey.isBlank()) return null
            synchronized(artCacheLock) {
                val existing = cachedArtBitmap
                if (cachedArtKey == artworkKey && existing != null && !existing.isRecycled) {
                    return existing
                }
            }
            val isLowEnd = DevicePerformanceManager.detect(context).isLowEnd
            // Keep IPC payload comfortably below Binder transaction limits when replicated across API 31+ SizeF maps
            val maxSide = if (isLowEnd) 96 else 128
            val cornerRadius = if (isLowEnd) 14f else 18f
            val decoded = try {
                val opts = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                openArtworkStream(context, artworkKey)?.use { BitmapFactory.decodeStream(it, null, opts) }
                if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
                var sample = 1
                while ((opts.outWidth / sample) > maxSide * 2 && (opts.outHeight / sample) > maxSide * 2) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sample
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                openArtworkStream(context, artworkKey)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            } catch (_: OutOfMemoryError) {
                clearMemoryCaches()
                null
            } catch (_: SecurityException) {
                null
            } catch (_: Exception) {
                null
            } ?: return null

            val rounded = cropAndRoundBitmap(decoded, maxSide, cornerRadius)
            if (decoded !== rounded && !decoded.isRecycled) {
                decoded.recycle()
            }
            if (rounded != null && !rounded.isRecycled) {
                synchronized(artCacheLock) {
                    cachedArtKey = artworkKey
                    cachedArtBitmap = rounded
                }
                return rounded
            }
            return null
        }

        private fun openArtworkStream(context: Context, artworkKey: String) = when {
            artworkKey.startsWith("file://") -> {
                val path = runCatching { artworkKey.toUri().path }.getOrNull()
                path?.let { File(it) }?.takeIf { it.exists() && it.canRead() }?.inputStream()
            }
            artworkKey.startsWith("content://") -> {
                runCatching { context.contentResolver.openInputStream(artworkKey.toUri()) }.getOrNull()
            }
            else -> null
        }

        private fun cropAndRoundBitmap(src: Bitmap, targetPx: Int, radiusPx: Float): Bitmap? {
            return runCatching {
                val out = createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                val srcMin = minOf(src.width, src.height).coerceAtLeast(1)
                val scale = targetPx.toFloat() / srcMin.toFloat()
                val dx = (targetPx - src.width * scale) / 2f
                val dy = (targetPx - src.height * scale) / 2f
                val matrix = android.graphics.Matrix().apply {
                    setScale(scale, scale)
                    postTranslate(dx, dy)
                }
                val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(matrix)
                }
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.shader = shader
                }
                canvas.drawRoundRect(
                    RectF(0f, 0f, targetPx.toFloat(), targetPx.toFloat()),
                    radiusPx,
                    radiusPx,
                    paint
                )
                out
            }.getOrNull()
        }
    }
}
