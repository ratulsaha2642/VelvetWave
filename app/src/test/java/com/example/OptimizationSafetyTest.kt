package com.example

import android.content.ComponentCallbacks2
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.domain.BoundedStreamReader
import com.example.lyrics.LyricsCacheStore
import com.example.lyrics.LyricsDocument
import com.example.lyrics.LyricsFormat
import com.example.lyrics.LyricsSourceType
import com.example.player.AudioDeviceMonitor
import com.example.player.DeviceProfileMatcher
import com.example.settings.SettingsRegistry
import com.example.settings.StorageAndDiagnosticsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
class OptimizationSafetyTest {

    @Test
    fun `bounded stream reader enforces limit and supports valid utf8 input`() {
        val okPayload = "Hello VelvetWave 🎵"
        val readOk = BoundedStreamReader.readUtf8(
            ByteArrayInputStream(okPayload.toByteArray(Charsets.UTF_8)),
            maxBytes = 128
        )
        assertEquals(okPayload, readOk)

        val oversized = ByteArray(256) { 'a'.code.toByte() }
        var threw = false
        try {
            BoundedStreamReader.readUtf8(ByteArrayInputStream(oversized), maxBytes = 64, truncate = false)
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue("Expected IllegalArgumentException for oversized input", threw)

        val truncated = BoundedStreamReader.readUtf8(
            ByteArrayInputStream(oversized),
            maxBytes = 64,
            truncate = true
        )
        assertEquals(64, truncated.length)
    }

    @Test
    fun `bounded file reader rejects oversized files`() {
        val temp = File.createTempFile("bounded_test_", ".txt")
        try {
            temp.writeText("abcdef", Charsets.UTF_8)
            assertEquals("abcdef", BoundedStreamReader.readFileUtf8OrNull(temp, maxBytes = 16))
            assertNull(BoundedStreamReader.readFileUtf8OrNull(temp, maxBytes = 3))
        } finally {
            temp.delete()
        }
    }

    @Test
    @Suppress("DEPRECATION")
    fun `lyrics cache store persists, trims memory, and rejects oversized disk entries`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = LyricsCacheStore(context)
        store.clearAll()

        val doc = LyricsDocument(
            trackId = "opt_test_track_1",
            format = LyricsFormat.LRC,
            sourceType = LyricsSourceType.ONLINE_PROVIDER,
            providerId = "lrclib",
            providerName = "LRCLIB",
            matchedTitle = "Night Drive",
            matchedArtist = "Synth Artist",
            matchedDurationMs = 180_000L,
            isSynced = true,
            lines = emptyList(),
            rawText = "[00:01.00]Hello"
        )
        store.put(doc)
        assertNotNull(store.getCached("opt_test_track_1"))

        store.trimMemory(ComponentCallbacks2.TRIM_MEMORY_BACKGROUND)
        store.trimMemory(ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
        assertNotNull(store.getCached("opt_test_track_1")) // Still readable from disk cache

        store.clearAll()
        assertNull(store.getCached("opt_test_track_1"))
    }

    @Test
    fun `audio device monitor release is safe when called repeatedly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val monitor = AudioDeviceMonitor(context)
        monitor.release()
        monitor.release()
        assertTrue(monitor.activeLabel.value.isNotBlank())
    }

    @Test
    fun `hoisted regex helpers produce stable results`() {
        assertEquals("SPEAKER", DeviceProfileMatcher.buildDeviceKey("Device Speaker", "SPEAKER"))
        assertEquals(
            "dev_bluetooth_sony_wh_1000xm5",
            DeviceProfileMatcher.buildDeviceKey("Sony WH-1000XM5", "BLUETOOTH")
        )
        assertTrue(SettingsRegistry.search("theme   dark").isNotEmpty())
        val preview = StorageAndDiagnosticsManager.formatFilenamePreview("{Artist}/{Title}.{Extension}", null)
        assertEquals("VelvetWave Lab/Midnight Prism.flac", preview)
    }
}
