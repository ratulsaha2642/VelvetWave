package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.LayoutRes
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import com.example.MainActivity
import com.example.R
import com.example.VelvetWaveApp
import com.example.data.local.TrackEntity
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.RepeatModeState
import com.example.domain.AlbumPaletteExtractor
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
import java.util.Locale

/**
 * VelvetWave's single, unified, resizeable Material 3 Expressive home-screen music widget.
 * Uses distortion-free XML vector/shape card surfaces, anchored non-stretching corner accents,
 * a native horizontal ProgressBar (zero oval-thumb distortion), dynamic album-art color palettes,
 * and six responsive layouts (2x1 mini, 2x2 square, 3x1 compact, 4x1 wide, 4x2 full, 4x3+ large).
 */
class VelvetPlayerWidgetProvider : AppWidgetProvider() {

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        hasWidgetsCache = true
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        hasWidgetsCache = false
        pendingUpdateJob?.cancel()
        pendingUpdateJob = null
        progressUpdateJob?.cancel()
        progressUpdateJob = null
        clearMemoryCaches()
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        hasWidgetsCache = null
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) {
            hasWidgetsCache = null
            return
        }
        hasWidgetsCache = true
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                updateWidgetsInternal(context, appWidgetManager, appWidgetIds, overrideOptions = null)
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
        widgetScope.launch {
            try {
                updateWidgetsInternal(
                    context = context,
                    appWidgetManager = appWidgetManager,
                    appWidgetIds = intArrayOf(appWidgetId),
                    overrideOptions = newOptions
                )
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                handleAction(context, action, intent)
            } finally {
                runCatching { pendingResult?.finish() }
            }
        }
    }

    private data class ColdStartQueue(
        val tracks: List<TrackEntity>,
        val index: Int,
        val positionMs: Long
    )

    data class WidgetDynamicPalette(
        val surface: Int,
        val stroke: Int,
        val waveTop: Int,
        val waveBottomBack: Int,
        val waveBottomFront: Int,
        val title: Int,
        val subtitle: Int,
        val primary: Int,
        val onPrimary: Int,
        val controlBg: Int,
        val controlActiveBg: Int,
        val controlInk: Int,
        val sliderTrack: Int,
        val isDark: Boolean,
        val cacheKey: String
    )

    companion object {
        const val ACTION_PLAY_PAUSE = "com.example.velvetwave.widget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.velvetwave.widget.ACTION_NEXT"
        const val ACTION_PREVIOUS = "com.example.velvetwave.widget.ACTION_PREVIOUS"
        const val ACTION_TOGGLE_FAVORITE = "com.example.velvetwave.widget.ACTION_TOGGLE_FAVORITE"
        const val ACTION_SHUFFLE = "com.example.velvetwave.widget.ACTION_SHUFFLE"
        const val ACTION_REPEAT = "com.example.velvetwave.widget.ACTION_REPEAT"

        internal const val MINI_MAX_WIDTH_EXCLUSIVE_DP = 196
        internal const val WIDE_MIN_WIDTH_DP = 276
        internal const val SQUARE_MIN_HEIGHT_DP = 108
        internal const val FULL_MIN_HEIGHT_DP = 108
        internal const val LARGE_MIN_WIDTH_DP = 260
        internal const val LARGE_MIN_HEIGHT_DP = 184

        private fun responsiveSizeMap(): LinkedHashMap<SizeF, Int> = linkedMapOf(
            SizeF(136f, 56f) to R.layout.widget_velvet_player_mini,
            SizeF(136f, 108f) to R.layout.widget_velvet_player_square,
            SizeF(196f, 56f) to R.layout.widget_velvet_player_compact,
            SizeF(276f, 56f) to R.layout.widget_velvet_player_wide,
            SizeF(240f, 108f) to R.layout.widget_velvet_player,
            SizeF(260f, 184f) to R.layout.widget_velvet_player_large
        )

        private fun resolveWidgetWidthDp(options: Bundle?, @LayoutRes layoutResId: Int): Int {
            val minW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
            val maxW = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) ?: 0
            val measured = if (minW > 0) minW else maxW
            if (measured > 0) return measured
            return when (layoutResId) {
                R.layout.widget_velvet_player_mini -> 150
                R.layout.widget_velvet_player_square -> 156
                R.layout.widget_velvet_player_compact -> 236
                R.layout.widget_velvet_player_wide -> 320
                R.layout.widget_velvet_player_large -> 320
                else -> 300
            }
        }

        private const val UPDATE_DEBOUNCE_MS = 45L

        private val SUPPORTED_ACTIONS = setOf(
            ACTION_PLAY_PAUSE,
            ACTION_NEXT,
            ACTION_PREVIOUS,
            ACTION_TOGGLE_FAVORITE,
            ACTION_SHUFFLE,
            ACTION_REPEAT
        )

        private val widgetScope = CoroutineScope(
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
        private var cachedFallbackArtBitmap: Bitmap? = null

        @Volatile
        private var cachedPaletteKey: String? = null

        @Volatile
        private var cachedPalette: WidgetDynamicPalette? = null

        @Volatile
        private var pendingUpdateJob: Job? = null

        private class ProgressDrawScratch {
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
            }
            val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }
            val wavePath = Path()
            val handleRect = RectF()
        }

        private val progressScratchLocal = object : ThreadLocal<ProgressDrawScratch>() {
            override fun initialValue(): ProgressDrawScratch = ProgressDrawScratch()
        }

        @Volatile
        private var progressUpdateJob: Job? = null

        @Volatile
        private var cachedDynamicColorsEnabled: Boolean? = null

        @Volatile
        private var lastFullStateSignature: String? = null

        @Volatile
        private var progressWaveTick: Int = 0

        fun mightHaveWidgets(): Boolean = hasWidgetsCache != false

        fun clearMemoryCaches() {
            synchronized(artCacheLock) {
                cachedArtKey = null
                cachedArtBitmap = null
                cachedFallbackArtBitmap = null
                cachedPaletteKey = null
                cachedPalette = null
                cachedDynamicColorsEnabled = null
                lastFullStateSignature = null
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
                    val ids = runCatching {
                        manager.getAppWidgetIds(
                            ComponentName(appContext, VelvetPlayerWidgetProvider::class.java)
                        )
                    }.getOrDefault(intArrayOf())
                    if (ids.isEmpty()) {
                        hasWidgetsCache = false
                        return@withContext
                    }
                    hasWidgetsCache = true
                    val app = appContext as? VelvetWaveApp
                    val track = state.currentTrack
                    val dynamicColorsEnabled = runCatching {
                        app?.preferencesRepository?.settingsFlow?.first()?.widgetDynamicColors ?: true
                    }.getOrDefault(true)
                    cachedDynamicColorsEnabled = dynamicColorsEnabled
                    val artBitmap = loadRoundedArtwork(appContext, track?.artworkKey.orEmpty())
                    val palette = resolvePaletteForTrack(
                        context = appContext,
                        artworkKey = track?.artworkKey.orEmpty(),
                        dynamicEnabled = dynamicColorsEnabled
                    )
                    ids.forEach { widgetId ->
                        val options = runCatching { manager.getAppWidgetOptions(widgetId) }.getOrNull()
                        val views = buildResponsiveRemoteViews(
                            context = appContext,
                            state = state,
                            options = options,
                            preloadedArt = artBitmap,
                            preloadedPalette = palette
                        )
                        runCatching { manager.updateAppWidget(widgetId, views) }
                    }
                    lastFullStateSignature = stateSignature(state, dynamicColorsEnabled)
                }
            }
        }

        /**
         * Ultra-lightweight 1-second progress fast path using partiallyUpdateAppWidget() so
         * launchers animate the M3 Expressive wavy progress bar and live Chronometer smoothly
         * without re-inflating the widget or re-sending album artwork over Binder IPC.
         */
        fun requestProgressUpdate(context: Context, state: PlayerPlaybackState) {
            if (hasWidgetsCache == false) return
            if (progressUpdateJob?.isActive == true) return
            val appContext = context.applicationContext
            val app = appContext as? VelvetWaveApp
            progressUpdateJob = widgetScope.launch(Dispatchers.IO) {
                val manager = runCatching { AppWidgetManager.getInstance(appContext) }.getOrNull() ?: return@launch
                val ids = runCatching {
                    manager.getAppWidgetIds(
                        ComponentName(appContext, VelvetPlayerWidgetProvider::class.java)
                    )
                }.getOrDefault(intArrayOf())
                if (ids.isEmpty()) {
                    hasWidgetsCache = false
                    return@launch
                }
                hasWidgetsCache = true
                val dynamicColorsEnabled = cachedDynamicColorsEnabled ?: runCatching {
                    app?.preferencesRepository?.settingsFlow?.first()?.widgetDynamicColors ?: true
                }.getOrDefault(true).also { cachedDynamicColorsEnabled = it }
                val sig = stateSignature(state, dynamicColorsEnabled)
                if (lastFullStateSignature != sig) {
                    requestUpdate(appContext, state)
                    return@launch
                }
                val track = state.currentTrack
                val palette = resolvePaletteForTrack(
                    context = appContext,
                    artworkKey = track?.artworkKey.orEmpty(),
                    dynamicEnabled = dynamicColorsEnabled
                )
                val durMs = state.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
                val posMs = if (track != null && durMs > 0L) state.positionMs.coerceIn(0L, durMs) else 0L
                val progressFraction = if (track != null && durMs > 0L) {
                    (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
                val phase = if (state.isPlaying) {
                    progressWaveTick = (progressWaveTick + 1) % 60
                    (progressWaveTick * 0.85f)
                } else {
                    0f
                }
                ids.forEach { widgetId ->
                    val options = runCatching { manager.getAppWidgetOptions(widgetId) }.getOrNull()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val sizeMap = responsiveSizeMap().mapValues { (size, layoutId) ->
                            val targetWidthDp = maxOf(
                                size.width.toInt(),
                                if (layoutId == R.layout.widget_velvet_player_wide ||
                                    layoutId == R.layout.widget_velvet_player ||
                                    layoutId == R.layout.widget_velvet_player_large
                                ) {
                                    resolveWidgetWidthDp(options, layoutId)
                                } else {
                                    size.width.toInt()
                                }
                            )
                            buildPartialProgressRemoteViews(
                                context = appContext,
                                state = state,
                                positionMs = posMs,
                                durationMs = durMs,
                                progressFraction = progressFraction,
                                wavePhaseRad = phase,
                                layoutResId = layoutId,
                                palette = palette,
                                widgetWidthDp = targetWidthDp
                            )
                        }
                        runCatching { manager.partiallyUpdateAppWidget(widgetId, RemoteViews(sizeMap)) }
                    } else {
                        val layoutId = selectLayoutForOptions(options)
                        val partial = buildPartialProgressRemoteViews(
                            context = appContext,
                            state = state,
                            positionMs = posMs,
                            durationMs = durMs,
                            progressFraction = progressFraction,
                            wavePhaseRad = phase,
                            layoutResId = layoutId,
                            palette = palette,
                            widgetWidthDp = resolveWidgetWidthDp(options, layoutId)
                        )
                        runCatching { manager.partiallyUpdateAppWidget(widgetId, partial) }
                    }
                }
            }
        }

        private fun stateSignature(state: PlayerPlaybackState, dynamicColors: Boolean): String {
            val t = state.currentTrack
            return "${t?.id}|${t?.title}|${t?.artist}|${t?.album}|${t?.artworkKey}|${t?.isFavorite}|" +
                "${state.isPlaying}|${state.shuffleEnabled}|${state.repeatMode}|${state.durationMs}|" +
                "${state.playbackSpeed}|$dynamicColors"
        }

        private suspend fun updateWidgetsInternal(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray,
            overrideOptions: Bundle?
        ) {
            val app = context.applicationContext as? VelvetWaveApp
            val state = app?.existingPlaybackController?.state?.value ?: PlayerPlaybackState()
            val track = state.currentTrack ?: resolveFallbackTrack(app)
            val effectiveState = if (state.currentTrack != null) {
                state
            } else {
                state.copy(
                    currentTrack = track,
                    positionMs = 0L,
                    durationMs = track?.durationMs ?: 0L
                )
            }
            val dynamicColorsEnabled = runCatching {
                app?.preferencesRepository?.settingsFlow?.first()?.widgetDynamicColors ?: true
            }.getOrDefault(true)
            cachedDynamicColorsEnabled = dynamicColorsEnabled
            withContext(Dispatchers.IO) {
                val artBitmap = loadRoundedArtwork(context, track?.artworkKey.orEmpty())
                val palette = resolvePaletteForTrack(
                    context = context,
                    artworkKey = track?.artworkKey.orEmpty(),
                    dynamicEnabled = dynamicColorsEnabled
                )
                appWidgetIds.forEach { widgetId ->
                    val options = overrideOptions
                        ?: runCatching { appWidgetManager.getAppWidgetOptions(widgetId) }.getOrNull()
                    val views = buildResponsiveRemoteViews(
                        context = context,
                        state = effectiveState,
                        options = options,
                        preloadedArt = artBitmap,
                        preloadedPalette = palette
                    )
                    runCatching { appWidgetManager.updateAppWidget(widgetId, views) }
                }
            }
        }

        private suspend fun handleAction(context: Context, action: String, intent: Intent? = null) {
            val app = context.applicationContext as? VelvetWaveApp ?: return
            when (action) {
                ACTION_PLAY_PAUSE -> {
                    val controller = app.playbackController
                    if (controller.state.value.currentTrack != null) {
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
                ACTION_SHUFFLE -> app.playbackController.toggleShuffle()
                ACTION_REPEAT -> app.playbackController.cycleRepeatMode()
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

        private suspend fun resolveFallbackTrack(app: VelvetWaveApp?): TrackEntity? {
            if (app == null) return null
            return withContext(Dispatchers.IO) {
                runCatching {
                    val settings = app.preferencesRepository.settingsFlow.first()
                    val tracks = app.musicRepository.tracksFlow.first()
                    tracks.firstOrNull { it.id == settings.lastPlayedTrackId } ?: tracks.firstOrNull()
                }.getOrNull()
            }
        }

        internal fun formatWidgetTime(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val hours = totalSeconds / 3600L
            val minutes = (totalSeconds % 3600L) / 60L
            val seconds = totalSeconds % 60L
            return if (hours > 0L) {
                String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
            } else {
                String.format(Locale.US, "%02d:%02d", minutes, seconds)
            }
        }

        internal fun selectLayoutForOptions(options: Bundle?): Int {
            if (options == null) return R.layout.widget_velvet_player
            val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            val width = if (minWidth > 0) minWidth else maxWidth
            val height = if (minHeight > 0) minHeight else maxHeight
            if (width <= 0 && height <= 0) return R.layout.widget_velvet_player
            return selectLayoutForDp(
                widthDp = if (width > 0) width else 250,
                heightDp = if (height > 0) height else 148
            )
        }

        internal fun selectLayoutForDp(widthDp: Int, heightDp: Int): Int {
            return when {
                widthDp < MINI_MAX_WIDTH_EXCLUSIVE_DP && heightDp >= SQUARE_MIN_HEIGHT_DP ->
                    R.layout.widget_velvet_player_square
                widthDp < MINI_MAX_WIDTH_EXCLUSIVE_DP ->
                    R.layout.widget_velvet_player_mini
                heightDp < FULL_MIN_HEIGHT_DP && widthDp >= WIDE_MIN_WIDTH_DP ->
                    R.layout.widget_velvet_player_wide
                heightDp < FULL_MIN_HEIGHT_DP ->
                    R.layout.widget_velvet_player_compact
                widthDp >= LARGE_MIN_WIDTH_DP && heightDp >= LARGE_MIN_HEIGHT_DP ->
                    R.layout.widget_velvet_player_large
                else ->
                    R.layout.widget_velvet_player
            }
        }

        internal suspend fun resolvePaletteForTrack(
            context: Context,
            artworkKey: String,
            dynamicEnabled: Boolean
        ): WidgetDynamicPalette {
            val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            if (!dynamicEnabled || artworkKey.isBlank()) {
                return defaultLavenderPalette(context, isDark)
            }
            val key = "$artworkKey|$isDark|$dynamicEnabled"
            synchronized(artCacheLock) {
                val existing = cachedPalette
                if (cachedPaletteKey == key && existing != null) {
                    return existing
                }
            }
            val extracted = runCatching {
                AlbumPaletteExtractor.extractPalette(context, artworkKey)
            }.getOrNull() ?: return defaultLavenderPalette(context, isDark)
            return buildDynamicPalette(
                accentArgb = extracted.dominant.toArgb(),
                secondaryArgb = extracted.vibrant.toArgb(),
                isDark = isDark,
                sourceKey = artworkKey
            ).also { built ->
                synchronized(artCacheLock) {
                    cachedPaletteKey = key
                    cachedPalette = built
                }
            }
        }

        internal fun defaultLavenderPalette(context: Context, isDark: Boolean): WidgetDynamicPalette {
            val surface = ContextCompat.getColor(context, R.color.player_widget_surface)
            val stroke = ContextCompat.getColor(context, R.color.player_widget_stroke)
            // Pre-composite translucent wave colors onto opaque surface so SRC_ATOP setColorFilter matches accurately
            val waveTop = ColorUtils.compositeColors(
                ContextCompat.getColor(context, R.color.player_widget_wave_top),
                surface
            )
            val waveBottomBack = ColorUtils.compositeColors(
                ContextCompat.getColor(context, R.color.player_widget_wave_bottom_back),
                surface
            )
            val waveBottomFront = ColorUtils.compositeColors(
                ContextCompat.getColor(context, R.color.player_widget_wave_bottom_front),
                surface
            )
            return WidgetDynamicPalette(
                surface = surface,
                stroke = stroke,
                waveTop = waveTop,
                waveBottomBack = waveBottomBack,
                waveBottomFront = waveBottomFront,
                title = ContextCompat.getColor(context, R.color.player_widget_title),
                subtitle = ContextCompat.getColor(context, R.color.player_widget_subtitle),
                primary = ContextCompat.getColor(context, R.color.player_widget_primary),
                onPrimary = ContextCompat.getColor(context, R.color.player_widget_on_primary),
                controlBg = ContextCompat.getColor(context, R.color.player_widget_control_bg),
                controlActiveBg = ContextCompat.getColor(context, R.color.player_widget_control_active_bg),
                controlInk = ContextCompat.getColor(context, R.color.player_widget_control_ink),
                sliderTrack = ContextCompat.getColor(context, R.color.player_widget_slider_track),
                isDark = isDark,
                cacheKey = "lavender|$isDark"
            )
        }

        internal fun buildDynamicPalette(
            accentArgb: Int,
            secondaryArgb: Int,
            isDark: Boolean,
            sourceKey: String = ""
        ): WidgetDynamicPalette {
            val baseSurface = if (isDark) {
                ColorUtils.blendARGB(0xFF15131B.toInt(), accentArgb, 0.14f)
            } else {
                ColorUtils.blendARGB(0xFFFCFBFF.toInt(), accentArgb, 0.11f)
            }
            val primary = if (isDark) {
                ensureContrast(
                    ColorUtils.blendARGB(accentArgb, AndroidColor.WHITE, 0.28f),
                    baseSurface,
                    minRatio = 4.5
                )
            } else {
                ensureContrast(
                    ColorUtils.blendARGB(accentArgb, 0xFF1B1528.toInt(), 0.26f),
                    baseSurface,
                    minRatio = 4.5
                )
            }
            val onPrimary = bestOnColor(primary)
            val title = ensureContrast(
                if (isDark) 0xFFF4F1FA.toInt() else 0xFF1C1826.toInt(),
                baseSurface,
                minRatio = 7.0
            )
            val subtitle = ensureContrast(
                if (isDark) ColorUtils.blendARGB(0xFFC2BBCF.toInt(), accentArgb, 0.16f)
                else ColorUtils.blendARGB(0xFF564F67.toInt(), accentArgb, 0.20f),
                baseSurface,
                minRatio = 4.5
            )
            val controlBg = if (isDark) {
                ColorUtils.blendARGB(baseSurface, AndroidColor.WHITE, 0.10f)
            } else {
                ColorUtils.blendARGB(baseSurface, accentArgb, 0.14f)
            }
            val controlActiveBg = if (isDark) {
                ColorUtils.blendARGB(baseSurface, primary, 0.28f)
            } else {
                ColorUtils.blendARGB(baseSurface, primary, 0.22f)
            }
            val controlInk = ensureContrast(title, controlBg, minRatio = 4.5)
            // Keep wave tints opaque (alpha=255) pre-blended against baseSurface for exact SRC_ATOP rendering
            val waveTop = if (isDark) {
                ColorUtils.blendARGB(baseSurface, secondaryArgb, 0.22f)
            } else {
                ColorUtils.blendARGB(baseSurface, secondaryArgb, 0.18f)
            }
            val waveBottomBack = if (isDark) {
                ColorUtils.blendARGB(baseSurface, accentArgb, 0.18f)
            } else {
                ColorUtils.blendARGB(baseSurface, accentArgb, 0.14f)
            }
            val waveBottomFront = if (isDark) {
                ColorUtils.blendARGB(baseSurface, accentArgb, 0.27f)
            } else {
                ColorUtils.blendARGB(baseSurface, accentArgb, 0.22f)
            }
            val stroke = if (isDark) {
                ColorUtils.blendARGB(baseSurface, accentArgb, 0.30f)
            } else {
                ColorUtils.blendARGB(baseSurface, accentArgb, 0.24f)
            }
            val sliderTrack = if (isDark) {
                ColorUtils.blendARGB(baseSurface, AndroidColor.WHITE, 0.18f)
            } else {
                ColorUtils.blendARGB(baseSurface, accentArgb, 0.22f)
            }
            return WidgetDynamicPalette(
                surface = baseSurface,
                stroke = stroke,
                waveTop = waveTop,
                waveBottomBack = waveBottomBack,
                waveBottomFront = waveBottomFront,
                title = title,
                subtitle = subtitle,
                primary = primary,
                onPrimary = onPrimary,
                controlBg = controlBg,
                controlActiveBg = controlActiveBg,
                controlInk = controlInk,
                sliderTrack = sliderTrack,
                isDark = isDark,
                cacheKey = "dyn|$sourceKey|$accentArgb|$secondaryArgb|$isDark"
            )
        }

        private fun ensureContrast(candidate: Int, background: Int, minRatio: Double): Int {
            if (ColorUtils.calculateContrast(candidate, background) >= minRatio) return candidate
            val target = if (ColorUtils.calculateLuminance(background) < 0.5) AndroidColor.WHITE else 0xFF100E16.toInt()
            var step = 0.15f
            while (step <= 1.0f) {
                val blended = ColorUtils.blendARGB(candidate, target, step)
                if (ColorUtils.calculateContrast(blended, background) >= minRatio) return blended
                step += 0.15f
            }
            return target
        }

        private fun bestOnColor(background: Int): Int {
            val whiteContrast = ColorUtils.calculateContrast(AndroidColor.WHITE, background)
            val dark = 0xFF14111D.toInt()
            val darkContrast = ColorUtils.calculateContrast(dark, background)
            return if (whiteContrast >= darkContrast) AndroidColor.WHITE else dark
        }

        internal fun buildResponsiveRemoteViews(
            context: Context,
            state: PlayerPlaybackState,
            options: Bundle?,
            preloadedArt: Bitmap?,
            preloadedPalette: WidgetDynamicPalette? = null
        ): RemoteViews {
            val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
            val palette = preloadedPalette ?: defaultLavenderPalette(context, isDark)
            val track = state.currentTrack
            val durMs = state.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
            val posMs = if (track != null && durMs > 0L) state.positionMs.coerceIn(0L, durMs) else 0L
            val progressFraction = if (track != null && durMs > 0L) {
                (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val sizeMap = responsiveSizeMap().mapValues { (size, layoutId) ->
                    val targetWidthDp = if (options != null &&
                        (layoutId == R.layout.widget_velvet_player_wide ||
                            layoutId == R.layout.widget_velvet_player ||
                            layoutId == R.layout.widget_velvet_player_large)
                    ) {
                        maxOf(size.width.toInt(), resolveWidgetWidthDp(options, layoutId))
                    } else {
                        resolveWidgetWidthDp(options = null, layoutResId = layoutId)
                    }
                    populateRemoteViews(
                        context = context,
                        state = state,
                        positionMs = posMs,
                        durationMs = durMs,
                        progressFraction = progressFraction,
                        layoutResId = layoutId,
                        artBitmap = preloadedArt,
                        palette = palette,
                        widgetWidthDp = targetWidthDp
                    )
                }
                return RemoteViews(sizeMap)
            }

            val layoutResId = selectLayoutForOptions(options)
            return populateRemoteViews(
                context = context,
                state = state,
                positionMs = posMs,
                durationMs = durMs,
                progressFraction = progressFraction,
                layoutResId = layoutResId,
                artBitmap = preloadedArt,
                palette = palette,
                widgetWidthDp = resolveWidgetWidthDp(options, layoutResId)
            )
        }

        internal suspend fun buildRemoteViews(
            context: Context,
            state: PlayerPlaybackState,
            @LayoutRes layoutResId: Int = R.layout.widget_velvet_player,
            dynamicColorsEnabled: Boolean = true,
            widgetWidthDp: Int = 0
        ): RemoteViews = withContext(Dispatchers.IO) {
            val track = state.currentTrack
            val artBitmap = loadRoundedArtwork(context, track?.artworkKey.orEmpty())
            val palette = resolvePaletteForTrack(
                context = context,
                artworkKey = track?.artworkKey.orEmpty(),
                dynamicEnabled = dynamicColorsEnabled
            )
            val durMs = state.durationMs.coerceAtLeast(track?.durationMs ?: 0L)
            val posMs = if (track != null && durMs > 0L) state.positionMs.coerceIn(0L, durMs) else 0L
            val progressFraction = if (track != null && durMs > 0L) {
                (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val resolvedW = if (widgetWidthDp > 0) widgetWidthDp else resolveWidgetWidthDp(null, layoutResId)
            populateRemoteViews(
                context, state, posMs, durMs, progressFraction, layoutResId, artBitmap, palette, resolvedW
            )
        }

        private fun populateRemoteViews(
            context: Context,
            state: PlayerPlaybackState,
            positionMs: Long,
            durationMs: Long,
            progressFraction: Float,
            @LayoutRes layoutResId: Int,
            artBitmap: Bitmap?,
            palette: WidgetDynamicPalette,
            widgetWidthDp: Int = resolveWidgetWidthDp(null, layoutResId)
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutResId)
            val track: TrackEntity? = state.currentTrack
            val isMini = layoutResId == R.layout.widget_velvet_player_mini
            val isLarge = layoutResId == R.layout.widget_velvet_player_large
            val hasPrev = layoutResId == R.layout.widget_velvet_player_square ||
                layoutResId == R.layout.widget_velvet_player_wide ||
                layoutResId == R.layout.widget_velvet_player ||
                isLarge
            val hasFullControls = layoutResId == R.layout.widget_velvet_player || isLarge

            // Scale-independent vector/shape card surface, corner-matched ambient arcs & crisp 1dp border
            views.setInt(R.id.widget_bg_fill, "setColorFilter", palette.surface)
            views.setInt(R.id.widget_bg_stroke, "setColorFilter", palette.stroke)
            views.setInt(R.id.widget_artwork_bg, "setColorFilter", palette.controlBg)
            if (hasFullControls) {
                views.setInt(R.id.widget_wave_top_right, "setColorFilter", palette.waveTop)
                views.setInt(R.id.widget_wave_bottom_left, "setColorFilter", palette.waveBottomBack)
                views.setInt(R.id.widget_wave_bottom_left_front, "setColorFilter", palette.waveBottomFront)
            }

            val resolvedArt = artBitmap?.takeIf { !it.isRecycled } ?: loadRoundedFallbackArtwork(context)
            if (resolvedArt != null && !resolvedArt.isRecycled) {
                views.setImageViewBitmap(R.id.widget_artwork, resolvedArt)
            } else {
                views.setImageViewResource(R.id.widget_artwork, R.drawable.ic_velvetwave_mark)
            }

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

            // Play/Pause + Next present in all layouts; morph Play/Pause pill <-> squircle on every size
            views.setImageViewResource(
                R.id.widget_btn_play_pause_bg,
                if (state.isPlaying) R.drawable.bg_widget_play_playing else R.drawable.bg_widget_play_paused
            )
            views.setInt(R.id.widget_btn_play_pause_bg, "setColorFilter", palette.primary)
            views.setImageViewResource(
                R.id.widget_btn_play_pause,
                if (state.isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )
            views.setInt(R.id.widget_btn_play_pause, "setColorFilter", palette.onPrimary)
            views.setOnClickPendingIntent(
                R.id.widget_btn_play_pause,
                actionIntent(context, ACTION_PLAY_PAUSE, 201)
            )

            views.setInt(R.id.widget_btn_next_bg, "setColorFilter", palette.controlBg)
            views.setInt(R.id.widget_btn_next, "setColorFilter", palette.controlInk)
            views.setOnClickPendingIntent(
                R.id.widget_btn_next,
                actionIntent(context, ACTION_NEXT, 202)
            )

            if (!isMini) {
                if (track != null) {
                    views.setTextViewText(R.id.widget_title, track.title)
                    val artistText = track.artist.ifBlank { context.getString(R.string.app_name) }
                    val subtitleText = if (isLarge && track.album.isNotBlank() && track.album != artistText) {
                        "$artistText • ${track.album}"
                    } else {
                        artistText
                    }
                    views.setTextViewText(R.id.widget_subtitle, subtitleText)
                } else {
                    views.setTextViewText(R.id.widget_title, context.getString(R.string.widget_idle_title))
                    views.setTextViewText(R.id.widget_subtitle, context.getString(R.string.widget_idle_subtitle))
                }
                views.setTextColor(R.id.widget_title, palette.title)
                views.setTextColor(R.id.widget_subtitle, palette.subtitle)
                views.setOnClickPendingIntent(R.id.widget_metadata_area, openIntent)

                val wavePhase = if (state.isPlaying) (progressWaveTick * 0.85f) else 0f
                val progressBmp = renderExpressiveProgressBitmap(
                    layoutResId = layoutResId,
                    progressFraction = progressFraction,
                    isPlaying = state.isPlaying && track != null,
                    wavePhaseRad = wavePhase,
                    activeColor = palette.primary,
                    trackColor = palette.sliderTrack,
                    widgetWidthDp = widgetWidthDp
                )
                views.setImageViewBitmap(R.id.widget_progress_bar, progressBmp)
            }

            if (hasPrev) {
                views.setInt(R.id.widget_btn_prev_bg, "setColorFilter", palette.controlBg)
                views.setInt(R.id.widget_btn_prev, "setColorFilter", palette.controlInk)
                views.setOnClickPendingIntent(
                    R.id.widget_btn_prev,
                    actionIntent(context, ACTION_PREVIOUS, 203)
                )
            }

            if (hasFullControls) {
                bindChronometer(views, state, positionMs, track != null)
                views.setTextViewText(R.id.player_widget_time_total, formatWidgetTime(durationMs))
                views.setTextColor(R.id.player_widget_time_current, palette.subtitle)
                views.setTextColor(R.id.player_widget_time_total, palette.subtitle)

                val isFav = track?.isFavorite == true
                views.setInt(
                    R.id.widget_btn_favorite_bg,
                    "setColorFilter",
                    if (isFav) palette.controlActiveBg else palette.controlBg
                )
                views.setImageViewResource(
                    R.id.widget_btn_favorite,
                    if (isFav) R.drawable.ic_widget_favorite_filled else R.drawable.ic_widget_favorite_border
                )
                views.setInt(
                    R.id.widget_btn_favorite,
                    "setColorFilter",
                    if (isFav) palette.primary else palette.subtitle
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_favorite,
                    actionIntent(context, ACTION_TOGGLE_FAVORITE, 204)
                )

                views.setInt(R.id.widget_btn_more_bg, "setColorFilter", palette.controlBg)
                views.setInt(R.id.widget_btn_more, "setColorFilter", palette.controlInk)
                views.setOnClickPendingIntent(R.id.widget_btn_more, openIntent)

                // Tertiary toggles stay clean/ghost when off and highlight with an accent pill when active
                val shuffleActive = state.shuffleEnabled
                views.setViewVisibility(
                    R.id.widget_btn_shuffle_bg,
                    if (shuffleActive) View.VISIBLE else View.INVISIBLE
                )
                views.setInt(R.id.widget_btn_shuffle_bg, "setColorFilter", palette.controlActiveBg)
                views.setImageViewResource(
                    R.id.widget_btn_shuffle,
                    if (shuffleActive) R.drawable.ic_widget_shuffle_active else R.drawable.ic_widget_shuffle
                )
                views.setInt(
                    R.id.widget_btn_shuffle,
                    "setColorFilter",
                    if (shuffleActive) palette.primary else palette.subtitle
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_shuffle,
                    actionIntent(context, ACTION_SHUFFLE, 205)
                )

                val repeatActive = state.repeatMode != RepeatModeState.OFF
                views.setViewVisibility(
                    R.id.widget_btn_repeat_bg,
                    if (repeatActive) View.VISIBLE else View.INVISIBLE
                )
                views.setInt(R.id.widget_btn_repeat_bg, "setColorFilter", palette.controlActiveBg)
                views.setImageViewResource(
                    R.id.widget_btn_repeat,
                    when (state.repeatMode) {
                        RepeatModeState.OFF -> R.drawable.ic_widget_repeat
                        RepeatModeState.ALL -> R.drawable.ic_widget_repeat_active
                        RepeatModeState.ONE -> R.drawable.ic_widget_repeat_one_active
                    }
                )
                views.setInt(
                    R.id.widget_btn_repeat,
                    "setColorFilter",
                    if (repeatActive) palette.primary else palette.subtitle
                )
                views.setOnClickPendingIntent(
                    R.id.widget_btn_repeat,
                    actionIntent(context, ACTION_REPEAT, 206)
                )
            }

            return views
        }

        private fun buildPartialProgressRemoteViews(
            context: Context,
            state: PlayerPlaybackState,
            positionMs: Long,
            durationMs: Long,
            progressFraction: Float,
            wavePhaseRad: Float,
            @LayoutRes layoutResId: Int,
            palette: WidgetDynamicPalette,
            widgetWidthDp: Int = resolveWidgetWidthDp(null, layoutResId)
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layoutResId)
            val isMini = layoutResId == R.layout.widget_velvet_player_mini
            val hasFullControls = layoutResId == R.layout.widget_velvet_player ||
                layoutResId == R.layout.widget_velvet_player_large
            if (!isMini) {
                val progressBmp = renderExpressiveProgressBitmap(
                    layoutResId = layoutResId,
                    progressFraction = progressFraction,
                    isPlaying = state.isPlaying && state.currentTrack != null,
                    wavePhaseRad = wavePhaseRad,
                    activeColor = palette.primary,
                    trackColor = palette.sliderTrack,
                    widgetWidthDp = widgetWidthDp
                )
                views.setImageViewBitmap(R.id.widget_progress_bar, progressBmp)
            }
            if (hasFullControls) {
                bindChronometer(views, state, positionMs, state.currentTrack != null)
                views.setTextViewText(R.id.player_widget_time_total, formatWidgetTime(durationMs))
            }
            return views
        }

        private fun bindChronometer(
            views: RemoteViews,
            state: PlayerPlaybackState,
            positionMs: Long,
            hasTrack: Boolean
        ) {
            val base = SystemClock.elapsedRealtime() - positionMs.coerceAtLeast(0L)
            val running = state.isPlaying && hasTrack && state.playbackSpeed in 0.98f..1.02f
            views.setChronometer(R.id.player_widget_time_current, base, null, running)
        }

        /**
         * Renders a crisp, distortion-free Material 3 Expressive linear progress indicator
         * (wavy animated active segment when playing, rounded flat pill when paused, gap,
         * vertical thumb handle, rounded inactive track, and trailing stop-indicator dot).
         */
        internal fun renderExpressiveProgressBitmap(
            @LayoutRes layoutResId: Int,
            progressFraction: Float,
            isPlaying: Boolean,
            wavePhaseRad: Float,
            activeColor: Int,
            trackColor: Int,
            widgetWidthDp: Int = resolveWidgetWidthDp(null, layoutResId)
        ): Bitmap {
            // Compute exact container dp dimensions so fitCenter fills 100% edge-to-edge without dead side gaps
            val containerWidthDp = when (layoutResId) {
                R.layout.widget_velvet_player_square -> (widgetWidthDp - 20).coerceAtLeast(88)
                R.layout.widget_velvet_player_compact -> (widgetWidthDp - 20).coerceAtLeast(136)
                R.layout.widget_velvet_player_wide -> (widgetWidthDp - 24).coerceAtLeast(200)
                R.layout.widget_velvet_player_large -> (widgetWidthDp - 32).coerceAtLeast(200)
                else -> (widgetWidthDp - 28 - 84).coerceAtLeast(106) // 14dp*2 pad + 36dp*2 timestamps + 6dp*2 margins
            }
            val containerHeightDp = when (layoutResId) {
                R.layout.widget_velvet_player_compact -> 7
                R.layout.widget_velvet_player_square -> 7
                R.layout.widget_velvet_player_wide -> 8
                R.layout.widget_velvet_player -> 12
                R.layout.widget_velvet_player_large -> 16
                else -> 10
            }
            val scale = (720f / containerWidthDp.toFloat()).coerceIn(1.5f, 2.5f)
            val widthPx = (containerWidthDp * scale).toInt().coerceIn(180, 720)
            val heightPx = (containerHeightDp * scale).toInt().coerceIn(18, 44)
            val bmp = createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val cy = heightPx / 2f
            val strokeW = (heightPx * 0.28f).coerceIn(5f, 9f)
            val handleW = (strokeW * 0.62f).coerceIn(3.5f, 6f)
            val handleH = (heightPx * 0.80f).coerceAtLeast(strokeW * 1.9f).coerceAtMost(heightPx - 2f)
            val padX = (strokeW * 0.65f).coerceAtLeast(handleW * 0.6f)
            val usableW = (widthPx - padX * 2f).coerceAtLeast(1f)
            val clamped = progressFraction.coerceIn(0f, 1f)
            val thumbX = padX + usableW * clamped
            val gapPx = strokeW * 1.15f

            val scratch = progressScratchLocal.get() ?: ProgressDrawScratch()
            val trackPaint = scratch.trackPaint.apply {
                color = trackColor
                strokeWidth = strokeW
            }
            val activePaint = scratch.activePaint.apply {
                color = activeColor
                strokeWidth = strokeW
            }
            val fillPaint = scratch.fillPaint.apply {
                color = activeColor
            }

            // Inactive rounded track to the right of the thumb handle gap
            val inactiveStart = (thumbX + gapPx).coerceAtMost(widthPx - padX)
            val inactiveEnd = widthPx - padX
            if (inactiveEnd > inactiveStart + 2f) {
                canvas.drawLine(inactiveStart, cy, inactiveEnd, cy, trackPaint)
            }

            // Signature M3 Expressive end stop indicator dot (hidden once thumb reaches end)
            val dotRadius = strokeW * 0.34f
            if (inactiveEnd - thumbX > gapPx + dotRadius * 1.5f) {
                canvas.drawCircle(inactiveEnd, cy, dotRadius, fillPaint)
            }

            // Active segment: animated sine wave when playing, smooth rounded pill when paused
            val activeEnd = (thumbX - gapPx).coerceAtLeast(padX)
            if (activeEnd > padX + 2f) {
                if (isPlaying) {
                    val path = scratch.wavePath
                    path.reset()
                    val waveLen = (heightPx * 1.65f).coerceAtLeast(36f)
                    val amp = ((heightPx - strokeW) * 0.22f).coerceAtLeast(2.2f)
                    val steps = ((activeEnd - padX) / 4f).toInt().coerceAtLeast(8)
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps.toFloat()
                        val x = padX + (activeEnd - padX) * t
                        val envelope = ((x - padX) / 14f).coerceIn(0f, 1f) *
                            ((activeEnd - x) / 14f).coerceIn(0f, 1f)
                        val y = cy + sin((x / waveLen) * (2.0 * PI) - wavePhaseRad).toFloat() * amp * envelope
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    canvas.drawPath(path, activePaint)
                } else {
                    canvas.drawLine(padX, cy, activeEnd, cy, activePaint)
                }
            }

            // Expressive vertical pill handle
            val handleRect = scratch.handleRect.apply {
                set(
                    thumbX - handleW / 2f,
                    cy - handleH / 2f,
                    thumbX + handleW / 2f,
                    cy + handleH / 2f
                )
            }
            canvas.drawRoundRect(handleRect, handleW / 2f, handleW / 2f, fillPaint)

            return bmp
        }

        internal fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, VelvetPlayerWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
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
            // Keep square center-cropped artwork safely below Binder IPC transaction limits
            val maxSide = if (isLowEnd) 96 else 144
            val cornerRadius = maxSide * 0.22f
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

        private fun loadRoundedFallbackArtwork(context: Context): Bitmap? {
            synchronized(artCacheLock) {
                val existing = cachedFallbackArtBitmap
                if (existing != null && !existing.isRecycled) return existing
            }
            val isLowEnd = DevicePerformanceManager.detect(context).isLowEnd
            val maxSide = if (isLowEnd) 96 else 144
            val cornerRadius = maxSide * 0.22f
            val decoded = try {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                BitmapFactory.decodeResource(context.resources, R.drawable.ic_velvetwave_mark, opts)
            } catch (_: OutOfMemoryError) {
                clearMemoryCaches()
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
                    cachedFallbackArtBitmap = rounded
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
                val matrix = Matrix().apply {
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
