package com.example.domain

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/**
 * Safely parses incoming audio playback intents (`ACTION_VIEW` and `ACTION_SEND`)
 * from file managers, messaging apps, and system music choosers across Android 7–16.
 */
object IncomingAudioIntentParser {

    private val supportedSchemes = setOf("content", "file")

    private val supportedMimeTypes = setOf(
        "application/ogg",
        "application/x-ogg",
        "application/flac",
        "application/x-flac",
        "application/x-wav",
        "application/x-matroska",
        "application/mp4",
        "application/x-mpegurl"
    )

    private val supportedExtensions = setOf(
        "mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "oga",
        "wma", "aiff", "aif", "alac", "wv", "ape", "mka", "amr",
        "3gp", "3gpp", "mp4", "webm", "mid", "midi", "dsf", "dff"
    )

    fun extractAudioUri(intent: Intent?): Uri? {
        if (intent == null) return null
        val action = intent.action ?: return null
        val mime = intent.type?.lowercase()?.substringBefore(";")?.trim().orEmpty()

        val candidateUri = when (action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                    ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
            }
            else -> null
        } ?: return null

        val scheme = candidateUri.scheme?.lowercase().orEmpty()
        if (scheme !in supportedSchemes) return null

        if (mime.isNotEmpty() && !isSupportedAudioMime(mime)) {
            return null
        }

        if (scheme == "file") {
            val rawPath = candidateUri.path?.lowercase().orEmpty()
            if (isBlockedFilePath(rawPath)) {
                return null
            }
            if (mime.isEmpty()) {
                val ext = candidateUri.lastPathSegment
                    ?.substringAfterLast('.', "")
                    ?.lowercase()
                    .orEmpty()
                if (ext.isNotEmpty() && ext !in supportedExtensions) {
                    return null
                }
            }
        }

        return candidateUri
    }

    @SuppressLint("SdCardPath")
    private fun isBlockedFilePath(rawPath: String): Boolean {
        if (rawPath.isEmpty()) return true
        val normalized = rawPath.replace('\\', '/')
        if (normalized.contains("/../") || normalized.endsWith("/..")) return true
        return normalized.startsWith("/proc/") ||
            normalized.startsWith("/sys/") ||
            normalized.startsWith("/dev/") ||
            normalized.startsWith("/data/data/") ||
            normalized.startsWith("/data/user/") ||
            normalized.startsWith("/data/user_de/")
    }

    internal fun isSupportedAudioMime(mime: String): Boolean {
        val normalized = mime.lowercase().substringBefore(";").trim()
        return normalized.startsWith("audio/") || normalized in supportedMimeTypes
    }
}
