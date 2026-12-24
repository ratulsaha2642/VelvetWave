package com.example

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.TrackEntity
import com.example.player.MediaNotificationManager
import com.example.player.PlaybackService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PlaybackServiceIntegrationTest {

    private fun sampleTrack(): TrackEntity = TrackEntity(
        id = "track_bg_1",
        title = "Midnight Analog",
        artist = "VelvetWave Quintet",
        album = "Warm Resonance",
        durationMs = 240_000L,
        audioUri = "rawresource:///res/raw/velvet_chord",
        artworkKey = "file:///data/user/0/com.example/cache/cover.jpg",
        codec = "FLAC",
        sampleRateHz = 96_000,
        bitDepth = 24,
        bitrateKbps = 2116,
        genre = "Jazz",
        mood = "Warm",
        bpm = 88
    )

    @Test
    fun `playback service registers notification channel and provides playable media session`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = Robolectric.buildService(PlaybackService::class.java).create()
        val service = controller.get()

        try {
            val nm = context.getSystemService(NotificationManager::class.java)
            val channel = nm?.getNotificationChannel(MediaNotificationManager.CHANNEL_ID)
            assertNotNull("Expected playback notification channel to be created", channel)
            assertEquals(NotificationManager.IMPORTANCE_LOW, channel?.importance)
            assertEquals(Notification.VISIBILITY_PUBLIC, channel?.lockscreenVisibility)
            assertFalse(channel?.canShowBadge() ?: true)

            val session: MediaSession? = service.activeMediaSession ?: service.sessions.firstOrNull()
            assertNotNull("Expected PlaybackService to expose active MediaSession", session)

            val player = session!!.player
            assertTrue(player.isCommandAvailable(Player.COMMAND_PLAY_PAUSE))
            assertTrue(player.isCommandAvailable(Player.COMMAND_SET_MEDIA_ITEM))

            val track1 = sampleTrack()
            val track2 = track1.copy(id = "track_bg_2", title = "Dawn Synth")
            player.setMediaItems(
                listOf(
                    MediaNotificationManager.buildMediaItem(track1),
                    MediaNotificationManager.buildMediaItem(track2)
                )
            )
            player.prepare()
            org.robolectric.shadows.ShadowLooper.idleMainLooper()

            assertEquals(2, player.mediaItemCount)
            assertEquals("Midnight Analog", player.currentMediaItem?.mediaMetadata?.title?.toString())
            assertTrue(player.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT))
            assertTrue(player.isCommandAvailable(Player.COMMAND_SEEK_TO_MEDIA_ITEM))

            player.seekToNextMediaItem()
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            assertEquals(1, player.currentMediaItemIndex)
            assertEquals("Dawn Synth", player.currentMediaItem?.mediaMetadata?.title?.toString())

            player.seekToPreviousMediaItem()
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            assertEquals(0, player.currentMediaItemIndex)

            player.seekTo(15_000L)
            assertEquals(15_000L, player.currentPosition)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `media notification manager honors track metadata and artwork privacy flags`() {
        val track = sampleTrack()

        val fullItem = MediaNotificationManager.buildMediaItem(
            track = track,
            showTrackInfo = true,
            showAlbumArtwork = true
        )
        assertEquals("Midnight Analog", fullItem.mediaMetadata.title?.toString())
        assertEquals("VelvetWave Quintet", fullItem.mediaMetadata.artist?.toString())
        assertEquals("Warm Resonance", fullItem.mediaMetadata.albumTitle?.toString())
        assertNotNull(fullItem.mediaMetadata.artworkUri)

        val noArtItem = MediaNotificationManager.buildMediaItem(
            track = track,
            showTrackInfo = true,
            showAlbumArtwork = false
        )
        assertEquals("Midnight Analog", noArtItem.mediaMetadata.title?.toString())
        assertNull(noArtItem.mediaMetadata.artworkUri)

        val privateItem = MediaNotificationManager.buildMediaItem(
            track = track,
            showTrackInfo = false,
            showAlbumArtwork = true,
            hiddenTitle = "VelvetWave Playback",
            hiddenArtist = "Local audio active"
        )
        assertEquals("VelvetWave Playback", privateItem.mediaMetadata.title?.toString())
        assertEquals("Local audio active", privateItem.mediaMetadata.artist?.toString())
        assertNull(privateItem.mediaMetadata.artworkUri)
    }

    @Test
    fun `notification provider and session activity intent build cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val provider = MediaNotificationManager.buildNotificationProvider(context)
        assertNotNull(provider)

        val pendingIntent = MediaNotificationManager.buildSessionActivityIntent(context)
        assertNotNull(pendingIntent)
    }

    @Test
    fun `queue window policy caps large libraries to bounded binder windows`() {
        val balancedStart = com.example.player.PlaybackController.QueueWindowPolicy.computeWindow(
            totalSize = 500,
            targetIndex = 0,
            maxWindow = com.example.player.PlaybackController.QueueWindowPolicy.maxControllerWindow(isLowEnd = false)
        )
        assertEquals(0, balancedStart.first)
        assertEquals(119, balancedStart.last)

        val lowEndMid = com.example.player.PlaybackController.QueueWindowPolicy.computeWindow(
            totalSize = 500,
            targetIndex = 250,
            maxWindow = com.example.player.PlaybackController.QueueWindowPolicy.maxControllerWindow(isLowEnd = true)
        )
        assertEquals(60, lowEndMid.count())
        assertTrue(250 in lowEndMid)

        val tailWindow = com.example.player.PlaybackController.QueueWindowPolicy.computeWindow(
            totalSize = 500,
            targetIndex = 499,
            maxWindow = 60
        )
        assertEquals(440, tailWindow.first)
        assertEquals(499, tailWindow.last)
    }

    @Test
    fun `playback service onPlaybackResumption fails cleanly instead of returning invalid empty index`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = context.applicationContext as VelvetWaveApp
        val controller = Robolectric.buildService(PlaybackService::class.java).create()
        val service = controller.get()
        try {
            kotlinx.coroutines.runBlocking {
                try {
                    service.resolvePlaybackResumption(app)
                    org.junit.Assert.fail("Expected UnsupportedOperationException when library is empty")
                } catch (_: UnsupportedOperationException) {
                    // Expected clean failure instead of returning emptyList + INDEX_UNSET
                }
            }
        } finally {
            controller.destroy()
        }
    }
}
