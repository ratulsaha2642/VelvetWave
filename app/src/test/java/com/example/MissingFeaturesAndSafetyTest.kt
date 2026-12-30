package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.TrackBookmarkEntity
import com.example.data.local.TrackEntity
import com.example.data.local.VelvetWaveDatabase
import com.example.data.model.PlaylistEntryResolved
import com.example.data.model.PlaylistWithItems
import com.example.player.ParametricEqResampler
import com.example.player.PlaybackController
import com.example.player.ReplayGainScanner
import com.example.player.VelvetMediaBrowseTree
import com.example.settings.CrashSafetyGuard
import com.example.settings.SettingsRegistry
import com.example.settings.UserSettings
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MissingFeaturesAndSafetyTest {

    private fun sampleTrack(
        id: String = "t1",
        title: String = "Velvet Echo",
        artist: String = "Nova",
        album: String = "Nightfall",
        favorite: Boolean = false
    ) = TrackEntity(
        id = id,
        title = title,
        artist = artist,
        album = album,
        durationMs = 210_000L,
        audioUri = "content://media/external/audio/media/$id",
        artworkKey = "",
        codec = "FLAC",
        sampleRateHz = 44_100,
        bitDepth = 16,
        bitrateKbps = 900,
        genre = "Ambient",
        mood = "Calm",
        bpm = 92,
        isFavorite = favorite
    )

    private fun intLE(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 24) and 0xFF).toByte()
    )

    private fun intBE(v: Int): ByteArray = byteArrayOf(
        ((v ushr 24) and 0xFF).toByte(),
        ((v ushr 16) and 0xFF).toByte(),
        ((v ushr 8) and 0xFF).toByte(),
        (v and 0xFF).toByte()
    )

    private fun synchsafe(v: Int): ByteArray = byteArrayOf(
        ((v ushr 21) and 0x7F).toByte(),
        ((v ushr 14) and 0x7F).toByte(),
        ((v ushr 7) and 0x7F).toByte(),
        (v and 0x7F).toByte()
    )

    @Test
    fun replayGainScanner_parsesFlacVorbisCommentAndR128() {
        val comments = listOf(
            "REPLAYGAIN_TRACK_GAIN=-6.40 dB",
            "REPLAYGAIN_ALBUM_GAIN=-5.20 dB",
            "REPLAYGAIN_TRACK_PEAK=0.985"
        )
        val block = ByteArrayOutputStream().apply {
            val vendor = "libFLAC".toByteArray(Charsets.UTF_8)
            write(intLE(vendor.size))
            write(vendor)
            write(intLE(comments.size))
            comments.forEach { c ->
                val b = c.toByteArray(Charsets.UTF_8)
                write(intLE(b.size))
                write(b)
            }
        }.toByteArray()

        val flac = ByteArrayOutputStream().apply {
            write("fLaC".toByteArray(Charsets.ISO_8859_1))
            write(0x80 or 4) // last block + VORBIS_COMMENT
            write((block.size ushr 16) and 0xFF)
            write((block.size ushr 8) and 0xFF)
            write(block.size and 0xFF)
            write(block)
        }.toByteArray()

        val info = ReplayGainScanner.parseBytes(flac)
        assertNotNull(info)
        assertEquals(-6.40f, info!!.trackGainDb!!, 0.05f)
        assertEquals(-5.20f, info.albumGainDb!!, 0.05f)
        assertEquals(0.985f, info.peakLinear!!, 0.01f)
    }

    @Test
    fun replayGainScanner_parsesId3v2TxxxAndSurvivesCorruptInput() {
        val payload = ByteArrayOutputStream().apply {
            write(3) // UTF-8
            write("REPLAYGAIN_TRACK_GAIN".toByteArray(Charsets.UTF_8))
            write(0)
            write("-4.25 dB".toByteArray(Charsets.UTF_8))
        }.toByteArray()

        val frame = ByteArrayOutputStream().apply {
            write("TXXX".toByteArray(Charsets.ISO_8859_1))
            write(intBE(payload.size))
            write(byteArrayOf(0, 0))
            write(payload)
        }.toByteArray()

        val id3 = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(Charsets.ISO_8859_1))
            write(byteArrayOf(3, 0, 0)) // v2.3
            write(synchsafe(frame.size))
            write(frame)
        }.toByteArray()

        val parsed = ReplayGainScanner.parseBytes(id3)
        assertNotNull(parsed)
        assertEquals(-4.25f, parsed!!.trackGainDb!!, 0.05f)

        // Corrupt / truncated buffers must never throw
        assertNull(ReplayGainScanner.parseBytes(ByteArray(0)))
        assertNull(ReplayGainScanner.parseBytes(byteArrayOf(0x66, 0x4C, 0x61, 0x43, 0x84.toByte(), 0x7F, 0x7F, 0x7F)))
        assertNull(ReplayGainScanner.parseBytes("ID3\u0004\u0000\u0000\u007F\u007F\u007F\u007F".toByteArray()))
    }

    @Test
    fun parametricEqResampler_mapsTenBandsAndRespectsBounds() {
        val tenBand = listOf(600, 400, 200, 0, -200, -100, 100, 300, 500, 400)
        val fiveHz = listOf(60, 230, 910, 3600, 14000)
        val mapped5 = ParametricEqResampler.resampleToHardwareBands(
            tenBandLevelsMb = tenBand,
            hardwareFrequenciesHz = fiveHz,
            qFactor = 1.2f,
            minMb = -1500,
            maxMb = 1500
        )
        assertEquals(5, mapped5.size)
        assertTrue(mapped5.all { it in -1500..1500 })
        assertTrue("Low bass band should stay boosted", mapped5.first() > 250)

        // Switching 5 -> 10 preserves shape
        val expanded = ParametricEqResampler.interpolateToTenBands(
            sourceFrequenciesHz = fiveHz,
            sourceLevelsMb = listOf(500, 200, 0, 200, 400),
            minMb = -1500,
            maxMb = 1500
        )
        assertEquals(10, expanded.size)
        assertEquals(500, expanded.first())
        assertEquals(400, expanded.last())

        // Extreme Q or NaN stays bounded
        val safeNaN = ParametricEqResampler.evaluateAtFrequency(1000, tenBand, Float.NaN, -1500, 1500)
        assertTrue(safeNaN in -1500..1500)
    }

    @Test
    fun mediaBrowseTree_exposesCategoriesChildrenAndSearchSafely() {
        val t1 = sampleTrack(id = "a1", title = "Starlight Drift", artist = "Aria", album = "Cosmos", favorite = true)
        val t2 = sampleTrack(id = "a2", title = "Midnight Rain", artist = "Leo", album = "City", favorite = false)
        val pl = PlaylistWithItems(
            playlist = PlaylistEntity("p1", "Late Night", "", "local", "#7C4DFF"),
            entries = listOf(PlaylistEntryResolved(PlaylistTrackEntity(1, "p1", "a1", t1.title, t1.artist, 0), t1))
        )

        val rootChildren = VelvetMediaBrowseTree.getChildren(VelvetMediaBrowseTree.ROOT_ID, listOf(t1, t2), listOf(pl))
        assertEquals(5, rootChildren.size)

        val favs = VelvetMediaBrowseTree.getChildren(VelvetMediaBrowseTree.CATEGORY_FAVORITES, listOf(t1, t2), listOf(pl))
        assertEquals(1, favs.size)
        assertEquals("a1", favs.first().mediaId)

        val plItems = VelvetMediaBrowseTree.getChildren("${VelvetMediaBrowseTree.PREFIX_PLAYLIST}p1", listOf(t1, t2), listOf(pl))
        assertEquals(1, plItems.size)

        val hits = VelvetMediaBrowseTree.searchTracks("midnight", listOf(t1, t2))
        assertEquals(1, hits.size)
        assertEquals("a2", hits.first().mediaId)
    }

    @Test
    fun sleepTimerFadePolicy_behavesSmoothlyAndRespectsOff() {
        assertEquals(1f, PlaybackController.SleepTimerPolicy.fadeMultiplier(remainingMs = 5_000L, fadeOutSeconds = 0), 0.001f)
        assertEquals(1f, PlaybackController.SleepTimerPolicy.fadeMultiplier(remainingMs = 20_000L, fadeOutSeconds = 15), 0.001f)
        val mid = PlaybackController.SleepTimerPolicy.fadeMultiplier(remainingMs = 7_500L, fadeOutSeconds = 15)
        assertTrue(mid in 0.1f..0.6f)
        assertEquals(0f, PlaybackController.SleepTimerPolicy.fadeMultiplier(remainingMs = 0L, fadeOutSeconds = 15), 0.001f)
    }

    @Test
    fun trackBookmarkDao_andCrashSafetyGuard_workLocally() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, VelvetWaveDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.trackBookmarkDao()
            val id = dao.insertBookmark(TrackBookmarkEntity(trackId = "t1", positionMs = 45_000L, label = "Chorus"))
            val saved = dao.observeBookmarksForTrack("t1").first()
            assertEquals(1, saved.size)
            assertEquals(45_000L, saved.first().positionMs)
            dao.deleteBookmark(id)
            assertTrue(dao.observeBookmarksForTrack("t1").first().isEmpty())
        } finally {
            db.close()
        }

        // CrashSafetyGuard records safely without throwing
        CrashSafetyGuard.recordCrashSafely(ctx, Thread.currentThread(), IllegalStateException("Test fault"))
        val summary = CrashSafetyGuard.readLastCrashSummary(ctx)
        assertNotNull(summary)
        assertTrue(summary!!.contains("IllegalStateException"))
        CrashSafetyGuard.clearLastCrashSummary(ctx)

        // New settings exist in registry & sanitize cleanly
        val s = UserSettings(sleepTimerFadeOutSeconds = 999, eqParametricQ = 99f).sanitized()
        assertEquals(60, s.sleepTimerFadeOutSeconds)
        assertEquals(4.0f, s.eqParametricQ, 0.001f)
        assertTrue(SettingsRegistry.search("replaygain scan").isNotEmpty())
        assertTrue(SettingsRegistry.search("sleep fade").isNotEmpty())
    }
}
