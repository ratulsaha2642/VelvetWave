package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.domain.IncomingAudioIntentParser
import com.example.lyrics.ProviderHttpClient
import com.example.settings.AppUpdateChecker
import com.example.settings.CrashSafetyGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class SecurityHardeningTest {

    @Test
    fun `lyrics http client rejects cleartext, credentials, and untrusted hosts`() {
        val client = ProviderHttpClient()
        assertTrue(client.isAllowedLyricsUrl("https://lrclib.net/api/get?track_name=Test"))
        assertTrue(client.isAllowedLyricsUrl("https://api.lyrics.ovh/v1/Artist/Title"))
        assertFalse(client.isAllowedLyricsUrl("http://lrclib.net/api/get?track_name=Test"))
        assertFalse(client.isAllowedLyricsUrl("https://evil.example.com/api"))
        assertFalse(client.isAllowedLyricsUrl("https://user:pass@lrclib.net/api/get"))
        assertFalse(client.isAllowedLyricsUrl("https://lrclib.net.evil.com/api/get"))
        assertFalse(client.isAllowedLyricsUrl("file:///etc/passwd"))
        assertFalse(client.isAllowedLyricsUrl("https://lrclib.net/api\r\nX-Injected: 1"))
    }

    @Test
    fun `update url validator blocks loopback, link-local, and private ip hosts`() {
        assertTrue(AppUpdateChecker.isValidUpdateUrl("https://github.com/acme/VelvetWave/releases/download/v1.0/app.apk"))
        assertTrue(AppUpdateChecker.isValidUpdateUrl("https://objects.githubusercontent.com/example/app.apk"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("https://127.0.0.1/version.json"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("https://localhost/version.json"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("https://169.254.169.254/latest/meta-data/"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("https://10.0.0.1/version.json"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("https://172.16.0.5/version.json"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("https://192.168.1.1/version.json"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("https://[::1]/version.json"))
        assertFalse(AppUpdateChecker.isValidUpdateUrl("https://0.0.0.0/version.json"))
    }

    @Test
    fun `incoming audio intent parser blocks private app paths, system paths, and traversal`() {
        val valid = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("file:///storage/emulated/0/Music/song.flac"), "audio/flac")
        }
        assertNotNull(IncomingAudioIntentParser.extractAudioUri(valid))

        val blockedPaths = listOf(
            "file:///data/user/0/com.aistudio.velvetwave/databases/velvetwave.db",
            "file:///data/data/com.aistudio.velvetwave/files/logs/last_crash.txt",
            "file:///proc/self/environ",
            "file:///sys/kernel/notes",
            "file:///storage/emulated/0/Music/../../etc/passwd"
        )
        blockedPaths.forEach { raw ->
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(raw), "audio/mpeg")
            }
            assertNull("Expected blocked path: $raw", IncomingAudioIntentParser.extractAudioUri(intent))
        }
    }

    @Test
    fun `crash safety guard reads bounded crash logs and rejects oversized files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val logDir = File(context.filesDir, "logs").apply { mkdirs() }
        val logFile = File(logDir, "last_crash.txt")
        try {
            logFile.writeText("Time: 2026-01-01\nException: TestError", Charsets.UTF_8)
            val summary = CrashSafetyGuard.readLastCrashSummary(context)
            assertNotNull(summary)
            assertTrue(summary?.contains("TestError") == true)

            // Oversized file (>32 KB) should be safely skipped instead of loaded into memory
            logFile.writeBytes(ByteArray(40 * 1024) { 'x'.code.toByte() })
            assertNull(CrashSafetyGuard.readLastCrashSummary(context))
        } finally {
            logFile.delete()
        }
    }

    @Test
    fun `manifest enforces cleartext disabled and scoped backup rules`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appInfo = context.applicationInfo
        assertEquals(0, appInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC)
        // Confirm our XML resources resolve cleanly in the packaged test APK
        assertTrue(context.resources.getIdentifier("network_security_config", "xml", context.packageName) != 0)
        assertTrue(context.resources.getIdentifier("backup_rules", "xml", context.packageName) != 0)
        assertTrue(context.resources.getIdentifier("data_extraction_rules", "xml", context.packageName) != 0)
    }
}
