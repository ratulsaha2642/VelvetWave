package com.example

import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TrackEntity
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.RepeatModeState
import com.example.domain.IncomingAudioIntentParser
import com.example.domain.MetadataExtractor
import com.example.widget.VelvetCassetteWidgetProvider
import com.example.widget.VelvetCompactWidgetProvider
import com.example.widget.VelvetPlaybackWidgetProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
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
    fun manifestRegistersAudioOpenWithMusicCategoryAndBothWidgets() {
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
        assertTrue(widgetReceivers.contains(VelvetPlaybackWidgetProvider::class.java.name))
        assertTrue(widgetReceivers.contains(VelvetCompactWidgetProvider::class.java.name))
        assertTrue(widgetReceivers.contains(VelvetCassetteWidgetProvider::class.java.name))
    }

    @Test
    fun widgetSelectionPreventsVerticalClippingAndCompactDefaultsProperly() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertEquals(
            R.layout.widget_velvet_playback_compact,
            VelvetPlaybackWidgetProvider.selectLayoutForOptions(options = null, preferCompact = true)
        )
        assertEquals(
            R.layout.widget_velvet_playback,
            VelvetPlaybackWidgetProvider.selectLayoutForOptions(options = null, preferCompact = false)
        )

        val tightHeightOpts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
        }
        assertEquals(
            R.layout.widget_velvet_playback_compact,
            VelvetPlaybackWidgetProvider.selectLayoutForOptions(tightHeightOpts)
        )

        val fullHeightOpts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
        }
        assertEquals(
            R.layout.widget_velvet_playback,
            VelvetPlaybackWidgetProvider.selectLayoutForOptions(fullHeightOpts)
        )

        val narrowOpts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 56)
        }
        assertEquals(
            R.layout.widget_velvet_playback_mini,
            VelvetPlaybackWidgetProvider.selectLayoutForOptions(narrowOpts)
        )

        val parent = FrameLayout(context)
        listOf(
            R.layout.widget_velvet_playback,
            R.layout.widget_velvet_playback_compact,
            R.layout.widget_velvet_playback_mini
        ).forEach { layoutId ->
            val views = VelvetPlaybackWidgetProvider.buildRemoteViews(
                context = context,
                track = null,
                isPlaying = false,
                layoutResId = layoutId
            )
            assertNotNull(views.apply(context, parent))
        }
    }

    @Test
    fun cassetteWidget_selectsLayoutsInflatesBothStatesAndCachesWindowBitmap() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        assertEquals(
            R.layout.widget_velvet_cassette,
            VelvetCassetteWidgetProvider.selectLayoutForOptions(null)
        )
        val compactOpts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130)
        }
        assertEquals(
            R.layout.widget_velvet_cassette_compact,
            VelvetCassetteWidgetProvider.selectLayoutForOptions(compactOpts)
        )
        val fullOpts = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180)
        }
        assertEquals(
            R.layout.widget_velvet_cassette,
            VelvetCassetteWidgetProvider.selectLayoutForOptions(fullOpts)
        )

        val sampleTrack = TrackEntity(
            id = "cassette_w1",
            title = "Dream Again",
            artist = "Ratul Saha",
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

        val parent = FrameLayout(context)
        listOf(
            R.layout.widget_velvet_cassette,
            R.layout.widget_velvet_cassette_compact
        ).forEach { layoutId ->
            val idleViews = VelvetCassetteWidgetProvider.buildRemoteViews(
                context = context,
                state = PlayerPlaybackState(),
                layoutResId = layoutId
            )
            assertNotNull(idleViews.apply(context, parent))

            val activeViews = VelvetCassetteWidgetProvider.buildRemoteViews(
                context = context,
                state = activeState,
                layoutResId = layoutId
            )
            assertNotNull(activeViews.apply(context, parent))
        }

        VelvetCassetteWidgetProvider.clearMemoryCaches()
        val first = VelvetCassetteWidgetProvider.renderCassetteWindowBitmap(context, 0.35f, isDark = false)
        val sameBucket = VelvetCassetteWidgetProvider.renderCassetteWindowBitmap(context, 0.36f, isDark = false)
        val laterBucket = VelvetCassetteWidgetProvider.renderCassetteWindowBitmap(context, 0.85f, isDark = false)
        assertNotNull(first)
        assertTrue(first === sameBucket)
        assertTrue(first !== laterBucket)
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
