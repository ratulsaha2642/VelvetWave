package com.example.lyrics

import kotlinx.serialization.Serializable

@Serializable
enum class LyricsFormat(val displayLabel: String) {
    ENHANCED_LRC("Enhanced LRC"),
    LRC("Synced LRC"),
    PLAIN_TEXT("Plain Text"),
    EMBEDDED_SYNCED("Embedded Synced"),
    EMBEDDED_PLAIN("Embedded Plain"),
    PROVIDER_SYNCED("Synced"),
    PROVIDER_PLAIN("Unsynced"),
    INSTRUMENTAL("Instrumental")
}

@Serializable
enum class LyricsSourceType(val displayLabel: String) {
    MANUAL_USER("Manual"),
    EMBEDDED_TAG("Embedded"),
    LOCAL_FILE("Local File"),
    CACHE("Cached"),
    ONLINE_PROVIDER("Online")
}

@Serializable
enum class LyricsMatchConfidence(val label: String) {
    EXACT("Exact match"),
    HIGH("High confidence"),
    MEDIUM("Moderate match"),
    LOW("Low confidence"),
    NONE("No match")
}

@Serializable
data class LyricWordSpan(
    val text: String,
    val startMs: Long,
    val endMs: Long
)

@Serializable
data class RichLyricLine(
    val timestampMs: Long,
    val endMs: Long = 0L,
    val text: String,
    val sectionTag: String = "",
    val translationText: String? = null,
    val words: List<LyricWordSpan> = emptyList()
)

data class LyricsQuery(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val albumArtist: String = "",
    val durationMs: Long = 0L,
    val audioUri: String = "",
    val folderPath: String = "",
    val isrc: String? = null,
    val fileName: String? = null
)

data class LyricsMatchEvaluation(
    val confidence: LyricsMatchConfidence,
    val score: Double,
    val reason: String,
    val durationDiffMs: Long? = null,
    val versionMismatch: Boolean = false
)

@Serializable
data class LyricsDocument(
    val trackId: String,
    val format: LyricsFormat,
    val sourceType: LyricsSourceType,
    val providerId: String,
    val providerName: String,
    val attributionUrl: String? = null,
    val attributionText: String? = null,
    val matchedTitle: String = "",
    val matchedArtist: String = "",
    val matchedAlbum: String = "",
    val matchedDurationMs: Long = 0L,
    val matchConfidence: LyricsMatchConfidence = LyricsMatchConfidence.EXACT,
    val matchScore: Double = 1.0,
    val matchReason: String = "",
    val isSynced: Boolean,
    val isInstrumental: Boolean = false,
    val hasWordTiming: Boolean = false,
    val hasTranslation: Boolean = false,
    val languageCode: String? = null,
    val lines: List<RichLyricLine>,
    val rawText: String,
    val fetchedAtMs: Long = System.currentTimeMillis(),
    val perTrackOffsetMs: Long = 0L
)

@Serializable
data class LyricsCandidate(
    val id: String,
    val providerId: String,
    val providerName: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val isSynced: Boolean = false,
    val isInstrumental: Boolean = false,
    val hasTranslation: Boolean = false,
    val previewLine: String = "",
    val matchScore: Double = 0.0,
    val confidence: LyricsMatchConfidence = LyricsMatchConfidence.NONE,
    val matchReason: String = "",
    val attributionUrl: String? = null,
    val attributionText: String? = null,
    val isrc: String? = null,
    val rawSyncedLyrics: String? = null,
    val rawPlainLyrics: String? = null,
    val rawTranslation: String? = null
)

data class LyricsProviderDescriptor(
    val id: String,
    val displayName: String,
    val description: String,
    val supportsSync: Boolean,
    val supportsSearch: Boolean,
    val attributionNotice: String,
    val priority: Int,
    val enabledByDefault: Boolean = true
)

sealed interface LyricsLoadState {
    data object Idle : LyricsLoadState
    data class Loading(val statusLabel: String) : LyricsLoadState
    data class Ready(
        val document: LyricsDocument,
        val alternatives: List<LyricsCandidate> = emptyList()
    ) : LyricsLoadState
    data class LowConfidence(
        val candidates: List<LyricsCandidate>,
        val message: String
    ) : LyricsLoadState
    data class NotFound(
        val message: String,
        val checkedSources: List<String> = emptyList()
    ) : LyricsLoadState
    data class Error(
        val message: String,
        val canRetry: Boolean = true
    ) : LyricsLoadState
}

data class LyricsDiscoveryOptions(
    val useEmbeddedLyrics: Boolean = true,
    val loadExternalLrcFiles: Boolean = true,
    val loadPlainTextLyrics: Boolean = true,
    val searchMusicFolderForLyrics: Boolean = true,
    val customLyricsFolderUri: String = "",
    val onlineLyricsEnabled: Boolean = true,
    val offlineFirstMode: Boolean = false,
    val disabledProviderIds: Set<String> = emptySet(),
    val forceRefreshOnline: Boolean = false
)

@Serializable
data class NegativeLyricsCacheEntry(
    val trackId: String,
    val title: String,
    val artist: String,
    val recordedAtMs: Long,
    val reason: String
)
