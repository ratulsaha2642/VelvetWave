package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import com.example.MainActivity
import com.example.R
import com.example.VelvetWaveApp
import com.example.data.local.TrackEntity
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.RepeatModeState
import com.example.player.MediaNotificationManager
import com.example.ui.components.formatCassetteTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated lavender cassette-inspired Material 3 Expressive home-screen widget.
 * Renders rounded album artwork, track title/artist, favorite & player actions,
 * a progress-linked cassette tape window with turning 6-tooth reel snapshots,
 * timestamped progress bar, and five circular transport controls (Shuffle, Previous,
 * Play/Pause, Next, Repeat). Shares playback/cold-start transport handling with
 * [VelvetPlaybackWidgetProvider].
 */
class VelvetCassetteWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        VelvetPlaybackWidgetProvider.onProviderEnabled()
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        VelvetPlaybackWidgetProvider.onAnyProviderDisabled(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        VelvetPlaybackWidgetProvider.invalidateWidgetPresenceCache()
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) {
            VelvetPlaybackWidgetProvider.invalidateWidgetPresenceCache()
            return
        }
        VelvetPlaybackWidgetProvider.onProviderEnabled()
        val pendingResult = goAsync()
        VelvetPlaybackWidgetProvider.widgetScope.launch {
            try {
                val app = context.applicationContext as? VelvetWaveApp
                val state = app?.existingPlaybackController?.state?.value ?: PlayerPlaybackState()
                val track = state.currentTrack ?: VelvetPlaybackWidgetProvider.resolveFallbackTrack(app)
                val effectiveState = if (state.currentTrack != null) {
                    state
                } else {
                    state.copy(currentTrack = track, positionMs = 0L, durationMs = track?.durationMs ?: 0L)
                }
                withContext(Dispatchers.IO) {
                    val artBitmap = VelvetPlaybackWidgetProvider.loadRoundedArtwork(
                        context,
                        track?.artworkKey.orEmpty()
                    )
                    appWidgetIds.forEach { widgetId ->
                        val options = runCatching { appWidgetManager.getAppWidgetOptions(widgetId) }.getOrNull()
                        val views = buildResponsiveRemoteViews(
                            context = context,
                            state = effectiveState,
                            options = options,
                            preloadedArt = artBitmap
                        )
                        runCatching { appWidgetManager.updateAppWidget(widgetId, views) }
                    }
                }
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pendingResult = goAsync()
        VelvetPlaybackWidgetProvider.widgetScope.launch {
            try {
                val app = context.applicationContext as? VelvetWaveApp
                val state = app?.existingPlaybackController?.state?.value ?: PlayerPlaybackState()
                val track = state.currentTrack ?: VelvetPlaybackWidgetProvider.resolveFallbackTrack(app)
                val effectiveState = if (state.currentTrack != null) {
                    state
                } else {
                    state.copy(currentTrack = track, positionMs = 0L, durationMs = track?.durationMs ?: 0L)
                }
                withContext(Dispatchers.IO) {
                    val artBitmap = VelvetPlaybackWidgetProvider.loadRoundedArtwork(
                        context,
                        track?.artworkKey.orEmpty()
                    )
                    val views = buildResponsiveRemoteViews(
                        context = context,
                        state = effectiveState,
                        options = newOptions,
                        preloadedArt = artBitmap
                    )
                    runCatching { appWidgetManager.updateAppWidget(appWidgetId, views) }
                }
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        VelvetPlaybackWidgetProvider.handleActionIfSupported(this, context, intent)
    }

    companion object {
        private const val COMPACT_HEIGHT_THRESHOLD_DP = 164
        private const val WINDOW_BITMAP_WIDTH_PX = 200
        private const val WINDOW_BITMAP_HEIGHT_PX = 52
        private const val PROGRESS_BUCKET_COUNT = 20

        private val windowCacheLock = Any()

        @Volatile
        private var cachedWindowKey: String? = null

        @Volatile
        private var cachedWindowBitmap: Bitmap? = null

        fun clearMemoryCaches() {
            synchronized(windowCacheLock) {
                cachedWindowKey = null
                cachedWindowBitmap = null
            }
        }

        internal fun selectLayoutForOptions(options: Bundle?): Int {
            if (options == null) return R.layout.widget_velvet_cassette
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
            return if (minHeight in 1 until COMPACT_HEIGHT_THRESHOLD_DP) {
                R.layout.widget_velvet_cassette_compact
            } else {
                R.layout.widget_velvet_cassette
            }
        }

        internal fun buildResponsiveRemoteViews(
            context: Context,
            state: PlayerPlaybackState,
            options: Bundle?,
            preloadedArt: Bitmap?
        ): RemoteViews {
            val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val track = state.currentTrack
            val durMs = state.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
            val posMs = if (track != null && durMs > 0L) state.positionMs.coerceIn(0L, durMs) else 0L
            val progressFraction = if (track != null && durMs > 0L) {
                (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val windowBitmap = renderCassetteWindowBitmap(
                context = context,
                progressFraction = progressFraction,
                isDark = isDark
            )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val compactViews = populateRemoteViews(
                    context = context,
                    state = state,
                    positionMs = posMs,
                    durationMs = durMs,
                    layoutResId = R.layout.widget_velvet_cassette_compact,
                    artBitmap = preloadedArt,
                    windowBitmap = windowBitmap
                )
                val fullViews = populateRemoteViews(
                    context = context,
                    state = state,
                    positionMs = posMs,
                    durationMs = durMs,
                    layoutResId = R.layout.widget_velvet_cassette,
                    artBitmap = preloadedArt,
                    windowBitmap = windowBitmap
                )
                return RemoteViews(
                    mapOf(
                        SizeF(220f, 110f) to compactViews,
                        SizeF(250f, 175f) to fullViews
                    )
                )
            }
            val layoutResId = selectLayoutForOptions(options)
            return populateRemoteViews(
                context = context,
                state = state,
                positionMs = posMs,
                durationMs = durMs,
                layoutResId = layoutResId,
                artBitmap = preloadedArt,
                windowBitmap = windowBitmap
            )
        }

        internal suspend fun buildRemoteViews(
            context: Context,
            state: PlayerPlaybackState,
            @LayoutRes layoutResId: Int = R.layout.widget_velvet_cassette
        ): RemoteViews = withContext(Dispatchers.IO) {
            val track = state.currentTrack
            val artBitmap = VelvetPlaybackWidgetProvider.loadRoundedArtwork(
                context,
                track?.artworkKey.orEmpty()
            )
            val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val durMs = state.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
            val posMs = if (track != null && durMs > 0L) state.positionMs.coerceIn(0L, durMs) else 0L
            val progressFraction = if (track != null && durMs > 0L) {
                (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val windowBitmap = renderCassetteWindowBitmap(context, progressFraction, isDark)
            populateRemoteViews(context, state, posMs, durMs, layoutResId, artBitmap, windowBitmap)
        }

        private fun populateRemoteViews(
            context: Context,
            state: PlayerPlaybackState,
            positionMs: Long,
            durationMs: Long,
            @LayoutRes layoutResId: Int,
            artBitmap: Bitmap?,
            windowBitmap: Bitmap?
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutResId)
            val track: TrackEntity? = state.currentTrack
            val isFull = layoutResId == R.layout.widget_velvet_cassette

            if (track != null) {
                views.setTextViewText(R.id.widget_title, track.title)
                views.setTextViewText(R.id.widget_subtitle, track.artist.ifBlank { context.getString(R.string.app_name) })
            } else {
                views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_idle_title))
                views.setTextViewText(R.id.widget_subtitle, context.getString(R.string.widget_idle_subtitle))
            }

            if (artBitmap != null && !artBitmap.isRecycled) {
                views.setImageViewBitmap(R.id.widget_artwork, artBitmap)
            } else {
                views.setImageViewResource(R.id.widget_artwork, R.drawable.ic_velvetwave_mark)
            }

            if (windowBitmap != null && !windowBitmap.isRecycled) {
                views.setImageViewBitmap(R.id.cassette_widget_window_art, windowBitmap)
            } else {
                views.setImageViewResource(R.id.cassette_widget_window_art, R.drawable.ic_cassette_window_static)
            }

            val progressPermille = if (track != null && durationMs > 0L) {
                ((positionMs.coerceIn(0L, durationMs) * 1000L) / durationMs).toInt().coerceIn(0, 1000)
            } else {
                0
            }
            views.setProgressBar(R.id.widget_progress, 1000, progressPermille, false)

            views.setImageViewResource(
                R.id.widget_btn_play_pause,
                if (state.isPlaying) R.drawable.ic_cassette_pause else R.drawable.ic_cassette_play
            )

            val openIntent = PendingIntent.getActivity(
                context,
                200,
                Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_MAIN
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    putExtra(MediaNotificationManager.EXTRA_OPEN_NOW_PLAYING, track != null)
                    addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                },
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )

            views.setOnClickPendingIntent(R.id.widget_artwork_frame, openIntent)
            views.setOnClickPendingIntent(R.id.widget_metadata_area, openIntent)
            views.setOnClickPendingIntent(R.id.cassette_widget_window_frame, openIntent)
            views.setOnClickPendingIntent(
                R.id.widget_btn_prev,
                VelvetPlaybackWidgetProvider.actionIntent(context, VelvetPlaybackWidgetProvider.ACTION_PREVIOUS, 203)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_play_pause,
                VelvetPlaybackWidgetProvider.actionIntent(context, VelvetPlaybackWidgetProvider.ACTION_PLAY_PAUSE, 201)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_next,
                VelvetPlaybackWidgetProvider.actionIntent(context, VelvetPlaybackWidgetProvider.ACTION_NEXT, 202)
            )

            if (isFull) {
                views.setTextViewText(R.id.cassette_widget_time_current, formatCassetteTime(positionMs))
                views.setTextViewText(R.id.cassette_widget_time_total, formatCassetteTime(durationMs))
                views.setImageViewResource(
                    R.id.widget_btn_favorite,
                    if (track?.isFavorite == true) R.drawable.ic_cassette_favorite_filled else R.drawable.ic_cassette_favorite_border
                )
                views.setInt(
                    R.id.widget_btn_shuffle,
                    "setBackgroundResource",
                    if (state.shuffleEnabled) R.drawable.bg_cassette_control_circle_active else R.drawable.bg_cassette_control_circle
                )
                views.setImageViewResource(
                    R.id.widget_btn_shuffle,
                    if (state.shuffleEnabled) R.drawable.ic_cassette_shuffle_active else R.drawable.ic_cassette_shuffle
                )
                views.setInt(
                    R.id.widget_btn_repeat,
                    "setBackgroundResource",
                    if (state.repeatMode != RepeatModeState.OFF) {
                        R.drawable.bg_cassette_control_circle_active
                    } else {
                        R.drawable.bg_cassette_control_circle
                    }
                )
                views.setImageViewResource(
                    R.id.widget_btn_repeat,
                    when (state.repeatMode) {
                        RepeatModeState.OFF -> R.drawable.ic_cassette_repeat
                        RepeatModeState.ALL -> R.drawable.ic_cassette_repeat_active
                        RepeatModeState.ONE -> R.drawable.ic_cassette_repeat_one_active
                    }
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_favorite,
                    VelvetPlaybackWidgetProvider.actionIntent(context, VelvetPlaybackWidgetProvider.ACTION_TOGGLE_FAVORITE, 204)
                )
                views.setOnClickPendingIntent(R.id.widget_btn_more, openIntent)
                views.setOnClickPendingIntent(
                    R.id.widget_btn_shuffle,
                    VelvetPlaybackWidgetProvider.actionIntent(context, VelvetPlaybackWidgetProvider.ACTION_SHUFFLE, 205)
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_repeat,
                    VelvetPlaybackWidgetProvider.actionIntent(context, VelvetPlaybackWidgetProvider.ACTION_REPEAT, 206)
                )
            }

            return views
        }

        internal fun renderCassetteWindowBitmap(
            context: Context,
            progressFraction: Float,
            isDark: Boolean
        ): Bitmap? {
            val clamped = progressFraction.coerceIn(0f, 1f)
            val bucket = (clamped * PROGRESS_BUCKET_COUNT).toInt().coerceIn(0, PROGRESS_BUCKET_COUNT)
            val cacheKey = "$bucket|$isDark"
            synchronized(windowCacheLock) {
                val existing = cachedWindowBitmap
                if (cachedWindowKey == cacheKey && existing != null && !existing.isRecycled) {
                    return existing
                }
            }

            val bitmap = runCatching {
                val w = WINDOW_BITMAP_WIDTH_PX.toFloat()
                val h = WINDOW_BITMAP_HEIGHT_PX.toFloat()
                val out = createBitmap(WINDOW_BITMAP_WIDTH_PX, WINDOW_BITMAP_HEIGHT_PX, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)

                val cavityColor = ContextCompat.getColor(context, R.color.cassette_widget_window_cavity)
                val glowColor = ContextCompat.getColor(context, R.color.cassette_widget_window_glow)
                val spoolOuterColor = ContextCompat.getColor(context, R.color.cassette_widget_spool_outer)
                val spoolInnerColor = ContextCompat.getColor(context, R.color.cassette_widget_spool_inner)
                val hubColor = ContextCompat.getColor(context, R.color.cassette_widget_reel_hub)
                val cutoutColor = ContextCompat.getColor(context, R.color.cassette_widget_reel_cutout)

                val clipPath = Path().apply {
                    addRoundRect(RectF(0f, 0f, w, h), h / 2f, h / 2f, Path.Direction.CW)
                }
                canvas.save()
                canvas.clipPath(clipPath)

                // Base cavity
                canvas.drawColor(cavityColor)

                // Horizontal soft center tape bridge glow
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, 0f, w, 0f,
                        intArrayOf(cavityColor, cavityColor, withAlpha(glowColor, 224), cavityColor, cavityColor),
                        floatArrayOf(0f, 0.28f, 0.50f, 0.72f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w, h, glowPaint)

                val hubInset = (h * 0.50f).coerceAtMost(w * 0.28f)
                val leftCx = hubInset
                val rightCx = w - hubInset
                val cy = h / 2f
                val hubRadius = h * 0.345f
                val maxSpoolExtra = h * 0.48f
                val bucketFraction = bucket.toFloat() / PROGRESS_BUCKET_COUNT.toFloat()
                val leftSpoolOuter = hubRadius + maxSpoolExtra * (0.28f + 0.62f * (1f - bucketFraction))
                val rightSpoolOuter = hubRadius + maxSpoolExtra * (0.28f + 0.62f * bucketFraction)

                drawSpoolRings(canvas, leftCx, cy, leftSpoolOuter, hubRadius, spoolInnerColor, spoolOuterColor, cavityColor)
                drawSpoolRings(canvas, rightCx, cy, rightSpoolOuter, hubRadius, spoolInnerColor, spoolOuterColor, cavityColor)

                // Subtle reel rotation synced to progress bucket
                val rotationDeg = (bucket * 24f) % 360f
                drawReelHub(canvas, leftCx, cy, hubRadius, rotationDeg, hubColor, cutoutColor)
                drawReelHub(canvas, rightCx, cy, hubRadius, rotationDeg, hubColor, cutoutColor)

                canvas.restore()
                out
            }.getOrNull()

            if (bitmap != null && !bitmap.isRecycled) {
                synchronized(windowCacheLock) {
                    cachedWindowKey = cacheKey
                    cachedWindowBitmap = bitmap
                }
                return bitmap
            }
            return null
        }

        private fun drawSpoolRings(
            canvas: Canvas,
            cx: Float,
            cy: Float,
            outerRadius: Float,
            innerRadius: Float,
            spoolInnerColor: Int,
            spoolOuterColor: Int,
            cavityColor: Int
        ) {
            val midRadius = innerRadius + (outerRadius - innerRadius) * 0.60f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = withAlpha(spoolInnerColor, 88)
            canvas.drawCircle(cx, cy, outerRadius * 1.18f, paint)
            paint.color = withAlpha(spoolOuterColor, 218)
            canvas.drawCircle(cx, cy, outerRadius, paint)
            paint.color = withAlpha(cavityColor, 230)
            canvas.drawCircle(cx, cy, midRadius, paint)
        }

        private fun drawReelHub(
            canvas: Canvas,
            cx: Float,
            cy: Float,
            outerRadius: Float,
            rotationDeg: Float,
            hubColor: Int,
            cutoutColor: Int
        ) {
            val innerHoleRadius = outerRadius * 0.72f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = hubColor
            canvas.drawCircle(cx, cy, outerRadius, paint)
            paint.color = cutoutColor
            canvas.drawCircle(cx, cy, innerHoleRadius, paint)

            val toothWidth = outerRadius * 0.22f
            val toothHeight = outerRadius * 0.26f
            val toothRadius = innerHoleRadius - toothHeight * 0.28f
            val corner = toothWidth * 0.28f
            val toothRect = RectF(
                cx - toothWidth / 2f,
                cy - toothRadius - toothHeight / 2f,
                cx + toothWidth / 2f,
                cy - toothRadius + toothHeight / 2f
            )
            paint.color = hubColor
            for (i in 0 until 6) {
                canvas.save()
                canvas.rotate(rotationDeg + i * 60f, cx, cy)
                canvas.drawRoundRect(toothRect, corner, corner, paint)
                canvas.restore()
            }
        }

        private fun withAlpha(color: Int, alpha: Int): Int {
            return (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)
        }
    }
}
