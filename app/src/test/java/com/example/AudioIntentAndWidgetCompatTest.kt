package com.example

import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TrackEntity
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.RepeatModeState
import com.example.domain.IncomingAudioIntentParser
import com.example.domain.MetadataExtractor
import com.example.widget.VelvetPlayerWidgetProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AudioIntentAndWidgetCompatTest {

    @Test
    fun incomingAudioIntentParser_acceptsAudioViewAndSend_rejectsUnsafeAndNonAudio() {
        val contentUri = Uri.parse("content://media/external/audio/media/42")
        val fileUri = Uri.parse("file:///storage/emulated/0/Music/night_drive.flac")
        val httpUri = Uri.parse("https://example.com/song.mp3")
        val txtFileUri = Uri.parse("file:///storage/emulated/0/Download/notes.txt")

        assertEquals(
            contentUri,
            IncomingAudioIntentParser.extractAudioUri(
                Intent(Intent.ACTION_VIEW).setDataAndType(contentUri, "audio/mpeg")
            )
        )
        assertEquals(
            fileUri,
            IncomingAudioIntentParser.extractAudioUri(
                Intent(Intent.ACTION_VIEW).setData(fileUri)
            )
        )
        assertEquals(
            contentUri,
            IncomingAudioIntentParser.extractAudioUri(
                Intent(Intent.ACTION_SEND).apply {
                    type = "audio/flac"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                }
            )
        )
        assertEquals(
            contentUri,
            IncomingAudioIntentParser.extractAudioUri(
                Intent(Intent.ACTION_SEND).apply {
                    type = "audio/ogg"
                    clipData = ClipData.newRawUri("audio", contentUri)
                }
            )
        )

        assertNull(IncomingAudioIntentParser.extractAudioUri(null))
        assertNull(IncomingAudioIntentParser.extractAudioUri(Intent(Intent.ACTION_MAIN)))
        assertNull(
            IncomingAudioIntentParser.extractAudioUri(
                Intent(Intent.ACTION_VIEW).setDataAndType(httpUri, "audio/mpeg")
            )
        )
        assertNull(
            IncomingAudioIntentParser.extractAudioUri(
                Intent(Intent.ACTION_VIEW).setDataAndType(contentUri, "image/jpeg")
            )
        )
        assertNull(
            IncomingAudioIntentParser.extractAudioUri(
                Intent(Intent.ACTION_VIEW).setData(txtFileUri)
            )
        )
    }

    @Test
    fun manifestRegistersAudioOpenWithMusicCategoryAndExactlyOneWidget() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pm = context.packageManager

        val viewMp3 = Intent(Intent.ACTION_VIEW).setDataAndType(
            Uri.parse("content://media/external/audio/media/1"),
            "audio/mpeg"
        )
        val viewFlac = Intent(Intent.ACTION_VIEW).setDataAndType(
            Uri.parse("file:///sdcard/Music/track.flac"),
            "application/x-flac"
        )
        val sendAudio = Intent(Intent.ACTION_SEND).setType("audio/*")
        val musicApp = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MUSIC)

        assertTrue(
            pm.queryIntentActivities(viewMp3, 0).any { it.activityInfo.name == MainActivity::class.java.name }
        )
        assertTrue(
            pm.queryIntentActivities(viewFlac, 0).any { it.activityInfo.name == MainActivity::class.java.name }
        )
        assertTrue(
            pm.queryIntentActivities(sendAudio, 0).any { it.activityInfo.name == MainActivity::class.java.name }
        )
        assertTrue(
            pm.queryIntentActivities(musicApp, 0).any { it.activityInfo.name == MainActivity::class.java.name }
        )

        val widgetReceivers = pm.queryBroadcastReceivers(
            Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE),
            0
        ).map { it.activityInfo.name }
        assertEquals(
            "App must expose exactly 1 home-screen widget, found: $widgetReceivers",
            listOf(VelvetPlayerWidgetProvider::class.java.name),
            widgetReceivers
        )
    }

    @Test
    fun singleWidget_selectsAllSixResponsiveLayoutsAcrossGridSizes() {
        assertEquals(
            R.layout.widget_velvet_player,
            VelvetPlayerWidgetProvider.selectLayoutForOptions(null)
        )
        assertEquals(
            R.layout.widget_velvet_player,
            VelvetPlayerWidgetProvider.selectLayoutForOptions(Bundle())
        )

        val cases = listOf(
            Triple(140, 56, R.layout.widget_velvet_player_mini),
            Triple(180, 100, R.layout.widget_velvet_player_mini),
            Triple(140, 110, R.layout.widget_velvet_player_square),
            Triple(140, 140, R.layout.widget_velvet_player_square),
            Triple(170, 240, R.layout.widget_velvet_player_square),
            Triple(220, 64, R.layout.widget_velvet_player_compact),
            Triple(260, 96, R.layout.widget_velvet_player_compact),
            Triple(300, 64, R.layout.widget_velvet_player_wide),
            Triple(420, 96, R.layout.widget_velvet_player_wide),
            Triple(250, 110, R.layout.widget_velvet_player),
            Triple(260, 110, R.layout.widget_velvet_player),
            Triple(250, 132, R.layout.widget_velvet_player),
            Triple(360, 150, R.layout.widget_velvet_player),
            Triple(280, 200, R.layout.widget_velvet_player_large),
            Triple(420, 260, R.layout.widget_velvet_player_large)
        )
        cases.forEach { (w, h, expectedLayout) ->
            val opts = Bundle().apply {
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
                putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, h)
            }
            assertEquals("Size ${w}x${h}dp", expectedLayout, VelvetPlayerWidgetProvider.selectLayoutForOptions(opts))
        }

        // MAX_WIDTH/MAX_HEIGHT fallback when MIN values are absent
        val maxOnlyOpts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 68)
        }
        assertEquals(
            R.layout.widget_velvet_player_wide,
            VelvetPlayerWidgetProvider.selectLayoutForOptions(maxOnlyOpts)
        )
    }

    @Test
    fun singleWidget_inflatesMeasuresWithSquareArtworkReadableTextAndBalancedCircles() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val density = context.resources.displayMetrics.density

        assertEquals("00:00", VelvetPlayerWidgetProvider.formatWidgetTime(-500L))
        assertEquals("01:24", VelvetPlayerWidgetProvider.formatWidgetTime(84_000L))
        assertEquals("1:02:05", VelvetPlayerWidgetProvider.formatWidgetTime(3_725_000L))

        val sampleTrack = TrackEntity(
            id = "w1",
            title = "Dream Again (Extended Midnight Mix)",
            artist = "Ratul Saha & Velvet Orchestra",
            album = "Midnight",
            durationMs = 217_000L,
            audioUri = "content://media/external/audio/media/9",
            artworkKey = "",
            isFavorite = true,
            codec = "FLAC",
            sampleRateHz = 48_000,
            bitDepth = 24,
            bitrateKbps = 1411,
            genre = "Lo-Fi",
            mood = "Dreamy",
            bpm = 92
        )
        val activeState = PlayerPlaybackState(
            currentTrack = sampleTrack,
            queue = listOf(sampleTrack),
            currentIndex = 0,
            isPlaying = true,
            positionMs = 84_000L,
            durationMs = 217_000L,
            shuffleEnabled = true,
            repeatMode = RepeatModeState.ONE
        )

        val sizeChecks = listOf(
            Triple(R.layout.widget_velvet_player_mini, 124, 56),
            Triple(R.layout.widget_velvet_player_mini, 136, 56),
            Triple(R.layout.widget_velvet_player_square, 136, 108),
            Triple(R.layout.widget_velvet_player_square, 136, 128),
            Triple(R.layout.widget_velvet_player_square, 136, 168),
            Triple(R.layout.widget_velvet_player_compact, 196, 56),
            Triple(R.layout.widget_velvet_player_wide, 276, 56),
            Triple(R.layout.widget_velvet_player, 250, 110),
            Triple(R.layout.widget_velvet_player, 250, 132),
            Triple(R.layout.widget_velvet_player, 380, 156),
            Triple(R.layout.widget_velvet_player_large, 280, 184),
            Triple(R.layout.widget_velvet_player_large, 280, 190),
            Triple(R.layout.widget_velvet_player_large, 380, 236),
            Triple(R.layout.widget_velvet_player_large, 440, 260)
        )

        val parent = FrameLayout(context)
        sizeChecks.forEach { (layoutId, wDp, hDp) ->
            val wPx = (wDp * density).toInt()
            val hPx = (hDp * density).toInt()

            val idleViews = VelvetPlayerWidgetProvider.buildRemoteViews(
                context = context,
                state = PlayerPlaybackState(),
                layoutResId = layoutId,
                dynamicColorsEnabled = false,
                widgetWidthDp = wDp
            )
            assertNotNull(idleViews.apply(context, parent))

            val activeViews = VelvetPlayerWidgetProvider.buildRemoteViews(
                context = context,
                state = activeState,
                layoutResId = layoutId,
                dynamicColorsEnabled = true,
                widgetWidthDp = wDp
            )
            val root = activeViews.apply(context, parent)
            root.measure(
                View.MeasureSpec.makeMeasureSpec(wPx, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(hPx, View.MeasureSpec.EXACTLY)
            )
            root.layout(0, 0, wPx, hPx)

            // Artwork frame must remain 1:1 square
            val artFrame = root.findViewById<View>(R.id.widget_artwork_frame)
            assertNotNull("Artwork frame missing in ${wDp}x${hDp}", artFrame)
            assertTrue("Artwork zero size in ${wDp}x${hDp}", artFrame.width > 0 && artFrame.height > 0)
            assertTrue(
                "Artwork distorted (${artFrame.width}x${artFrame.height}) in ${wDp}x${hDp}",
                abs(artFrame.width - artFrame.height) <= 2
            )

            // Circular button backdrops must stay exact circles (1:1)
            listOf(
                R.id.widget_btn_play_pause_bg,
                R.id.widget_btn_next_bg,
                R.id.widget_btn_prev_bg,
                R.id.widget_btn_shuffle_bg,
                R.id.widget_btn_repeat_bg,
                R.id.widget_btn_favorite_bg,
                R.id.widget_btn_more_bg
            ).forEach { circleId ->
                val bg = root.findViewById<View>(circleId)
                if (bg != null) {
                    assertTrue(
                        "Circle $circleId distorted (${bg.width}x${bg.height}) in ${wDp}x${hDp}",
                        abs(bg.width - bg.height) <= 2
                    )
                }
            }

            // Mini widget artwork must never overlap Play/Pause button even at narrow 124dp
            if (layoutId == R.layout.widget_velvet_player_mini) {
                val playContainer = root.findViewById<View>(R.id.widget_btn_play_pause).parent as View
                assertTrue(
                    "Mini artwork (${artFrame.right}) overlaps play button (${playContainer.left}) in ${wDp}x${hDp}",
                    artFrame.right <= playContainer.left
                )
            }

            // Title text must have real readable width and never crush vertically or overlap subtitle
            if (layoutId != R.layout.widget_velvet_player_mini) {
                val metaArea = root.findViewById<View>(R.id.widget_metadata_area)
                assertNotNull("Metadata area missing in ${wDp}x${hDp}", metaArea)
                assertTrue(
                    "Metadata area crushed (${metaArea.height}px) in ${wDp}x${hDp}",
                    metaArea.height >= (20 * density).toInt()
                )
                val titleView = root.findViewById<TextView>(R.id.widget_title)
                assertNotNull(titleView)
                assertTrue(
                    "Title crushed (${titleView.width}px) in ${wDp}x${hDp}",
                    titleView.width >= (40 * density).toInt()
                )
                assertTrue("Title collapsed vertically in ${wDp}x${hDp}", titleView.height > 0)
                val titleParent = titleView.parent as View
                assertTrue(
                    "Title clipped (${titleView.bottom} > ${titleParent.height}) in ${wDp}x${hDp}",
                    titleView.bottom <= titleParent.height + 2
                )
                val subtitleView = root.findViewById<TextView>(R.id.widget_subtitle)
                assertNotNull(subtitleView)
                if (subtitleView.visibility == View.VISIBLE) {
                    assertTrue("Subtitle collapsed vertically in ${wDp}x${hDp}", subtitleView.height > 0)
                    assertTrue(
                        "Subtitle overlaps title (${subtitleView.top} < ${titleView.bottom}) in ${wDp}x${hDp}",
                        subtitleView.top >= titleView.bottom - 2
                    )
                    assertTrue(
                        "Subtitle clipped (${subtitleView.bottom} > ${titleParent.height}) in ${wDp}x${hDp}",
                        subtitleView.bottom <= titleParent.height + 2
                    )
                }
                val progressBar = root.findViewById<ImageView>(R.id.widget_progress_bar)
                assertNotNull("Expressive progress ImageView missing in ${wDp}x${hDp}", progressBar)
                assertTrue("Progress bar collapsed in ${wDp}x${hDp}", progressBar.width > 0 && progressBar.height > 0)
                val bmpRatio = progressBar.drawable.intrinsicWidth.toFloat() /
                    progressBar.drawable.intrinsicHeight.coerceAtLeast(1).toFloat()
                val viewRatio = progressBar.width.toFloat() / progressBar.height.coerceAtLeast(1).toFloat()
                assertTrue(
                    "Progress bitmap ratio ($bmpRatio) misaligned with view ratio ($viewRatio) in ${wDp}x${hDp}",
                    abs(bmpRatio - viewRatio) / viewRatio <= 0.25f
                )
                if (layoutId == R.layout.widget_velvet_player || layoutId == R.layout.widget_velvet_player_large) {
                    val chrono = root.findViewById<Chronometer>(R.id.player_widget_time_current)
                    assertNotNull("Real-time Chronometer missing in ${wDp}x${hDp}", chrono)
                    val progressRow = root.findViewById<View>(R.id.widget_progress_row)
                    val controlsRow = root.findViewById<View>(R.id.widget_controls_row)
                    val stackParent = progressRow.parent as ViewGroup
                    val headerRow = stackParent.getChildAt(0)
                    val maxGapPx = (16 * density).toInt()
                    assertTrue(
                        "Excessive header->progress gap (${progressRow.top - headerRow.bottom}px) in ${wDp}x${hDp}",
                        progressRow.top - headerRow.bottom <= maxGapPx
                    )
                    assertTrue(
                        "Excessive progress->controls gap (${controlsRow.top - progressRow.bottom}px) in ${wDp}x${hDp}",
                        controlsRow.top - progressRow.bottom <= maxGapPx
                    )
                }
                assertEquals(
                    "Seek zones should be removed from resources",
                    0,
                    context.resources.getIdentifier("widget_seek_0", "id", context.packageName)
                )
                assertEquals(
                    "Seek zones should be removed from resources",
                    0,
                    context.resources.getIdentifier("widget_seek_9", "id", context.packageName)
                )
            }

            // Ensure no child exceeds its parent bounds horizontally or vertically
            assertNoOverflow(root, "${wDp}x${hDp}")
        }

        // Dynamic palette contrast and opaque pre-composited wave colors (for SRC_ATOP accuracy)
        val lightPalette = VelvetPlayerWidgetProvider.buildDynamicPalette(
            accentArgb = 0xFF3E63DD.toInt(),
            secondaryArgb = 0xFF8E4EC6.toInt(),
            isDark = false,
            sourceKey = "test_art"
        )
        val darkPalette = VelvetPlayerWidgetProvider.buildDynamicPalette(
            accentArgb = 0xFF3E63DD.toInt(),
            secondaryArgb = 0xFF8E4EC6.toInt(),
            isDark = true,
            sourceKey = "test_art"
        )
        assertEquals(255, Color.alpha(lightPalette.waveTop))
        assertEquals(255, Color.alpha(lightPalette.waveBottomBack))
        assertEquals(255, Color.alpha(darkPalette.waveTop))
        assertTrue(ColorUtils.calculateContrast(lightPalette.title, lightPalette.surface) >= 4.5)
        assertTrue(ColorUtils.calculateContrast(lightPalette.subtitle, lightPalette.surface) >= 4.5)
        assertTrue(ColorUtils.calculateContrast(lightPalette.onPrimary, lightPalette.primary) >= 4.5)
        assertTrue(ColorUtils.calculateContrast(darkPalette.title, darkPalette.surface) >= 4.5)
        assertTrue(ColorUtils.calculateContrast(darkPalette.subtitle, darkPalette.surface) >= 4.5)
        assertTrue(ColorUtils.calculateContrast(darkPalette.onPrimary, darkPalette.primary) >= 4.5)

        val defaultLight = VelvetPlayerWidgetProvider.defaultLavenderPalette(context, isDark = false)
        assertEquals(255, Color.alpha(defaultLight.waveTop))
        assertEquals(255, Color.alpha(defaultLight.waveBottomBack))
        assertEquals(255, Color.alpha(defaultLight.waveBottomFront))
    }

    private fun assertNoOverflow(view: View, label: String) {
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val child = view.getChildAt(i)
                if (child.visibility == View.GONE) continue
                val childName = runCatching {
                    if (child.id != View.NO_ID) view.resources.getResourceEntryName(child.id) else child.javaClass.simpleName
                }.getOrDefault(child.javaClass.simpleName)
                val parentInfo = "parent(${view.width}x${view.height}) child=$childName(${child.width}x${child.height})"
                assertTrue(
                    "$label: $parentInfo left=${child.left} < 0",
                    child.left >= -2
                )
                assertTrue(
                    "$label: $parentInfo top=${child.top} < 0",
                    child.top >= -2
                )
                assertTrue(
                    "$label: $parentInfo right=${child.right} > parent width=${view.width}",
                    child.right <= view.width + 2
                )
                assertTrue(
                    "$label: $parentInfo bottom=${child.bottom} > parent height=${view.height}",
                    child.bottom <= view.height + 2
                )
                assertNoOverflow(child, label)
            }
        }
    }

    @Test
    fun metadataExtractorResolvesFileUriDisplayNameAndCodec() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempFile = File(context.cacheDir, "night_drive_master.flac")
        try {
            tempFile.writeBytes(ByteArray(128))
            val track = MetadataExtractor.extractTrackFromUri(context, Uri.fromFile(tempFile))
            assertEquals("night_drive_master", track.title)
            assertEquals("FLAC", track.codec)
            assertEquals(128L, track.fileSizeBytes)
        } finally {
            tempFile.delete()
        }
    }
}
