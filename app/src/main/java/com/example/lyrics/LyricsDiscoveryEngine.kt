package com.example.lyrics

import android.content.Context
import androidx.core.net.toUri
import com.example.data.local.LyricLineEntity
import com.example.data.local.TrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Orchestrates universal lyrics discovery across manual cache, embedded audio tags,
 * local companion files (.lrc/.txt), and prioritized online providers with confidence
 * matching and offline caching. Completely decoupled from the audio playback engine.
 */
class LyricsDiscoveryEngine(
    private val context: Context,
    val cacheStore: LyricsCacheStore = LyricsCacheStore(context),
    val localRepository: LocalLyricsRepository = LocalLyricsRepository(context),
    val providerRegistry: LyricsProviderRegistry = LyricsProviderRegistry()
) {

    fun buildQuery(track: TrackEntity, isrcOverride: String? = null): LyricsQuery {
        val guessedFileName = runCatching {
            track.audioUri.toUri().lastPathSegment?.substringAfterLast('/')
        }.getOrNull()
        return LyricsQuery(
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            albumArtist = track.albumArtist,
            durationMs = track.durationMs,
            audioUri = track.audioUri,
            folderPath = track.folderPath,
            isrc = isrcOverride,
            fileName = guessedFileName
        )
    }

    /**
     * Resolves the best lyrics state for [track] asynchronously on Dispatchers.IO.
     * Never throws; returns explicit Loading/Ready/LowConfidence/NotFound/Error states.
     */
    suspend fun discover(
        track: TrackEntity,
        existingDbLines: List<LyricLineEntity>,
        options: LyricsDiscoveryOptions,
        savedFolderUris: List<String> = emptyList(),
        onStatus: (String) -> Unit = {}
    ): LyricsLoadState = withContext(Dispatchers.IO) {
        val checkedSources = mutableListOf<String>()

        // 1. Cached or user-manual document (manual lyrics always win)
        val cached = cacheStore.getCached(track.id)
        if (cached != null) {
            if (cached.sourceType == LyricsSourceType.MANUAL_USER || !options.forceRefreshOnline) {
                return@withContext LyricsLoadState.Ready(document = cached)
            }
        }

        // If Room already has user-imported/saved lyrics lines and not forcing online refresh, wrap them cleanly
        if (existingDbLines.isNotEmpty() && !options.forceRefreshOnline) {
            val rich = LyricsParser.fromEntities(existingDbLines)
            val doc = LyricsDocument(
                trackId = track.id,
                format = LyricsFormat.LRC,
                sourceType = LyricsSourceType.LOCAL_FILE,
                providerId = "library_db",
                providerName = "Saved Library Lyrics",
                attributionText = "Stored locally in your VelvetWave library",
                matchedTitle = track.title,
                matchedArtist = track.artist,
                matchedAlbum = track.album,
                matchedDurationMs = track.durationMs,
                isSynced = true,
                lines = rich,
                rawText = LyricsParser.exportLrc(rich, track.title, track.artist, track.album)
            )
            return@withContext LyricsLoadState.Ready(document = doc)
        }

        // 2. Embedded tags inside the audio file (and grab ISRC for accurate online matching)
        var embeddedIsrc: String? = null
        if (options.useEmbeddedLyrics && !track.isBundled) {
            onStatus("Checking embedded audio tags…")
            checkedSources.add("Embedded tags")
            val tags = EmbeddedLyricsExtractor.extractFromUri(context, track.audioUri)
            embeddedIsrc = tags.isrc
            if (tags.hasAnyLyrics) {
                val raw = tags.syncedLyrics ?: tags.plainLyrics.orEmpty()
                val parsed = LyricsParser.parse(
                    rawText = raw,
                    trackDurationMs = track.durationMs,
                    preferEmbeddedLabel = true,
                    distributePlainEvenly = options.loadPlainTextLyrics
                )
                if (parsed.lines.isNotEmpty()) {
                    val doc = LyricsDocument(
                        trackId = track.id,
                        format = parsed.format,
                        sourceType = LyricsSourceType.EMBEDDED_TAG,
                        providerId = "embedded_tag",
                        providerName = "Embedded Metadata",
                        attributionText = "Extracted from audio file tags",
                        matchedTitle = parsed.titleTag ?: track.title,
                        matchedArtist = parsed.artistTag ?: track.artist,
                        matchedAlbum = parsed.albumTag ?: track.album,
                        matchedDurationMs = track.durationMs,
                        matchConfidence = LyricsMatchConfidence.EXACT,
                        matchScore = 1.0,
                        matchReason = if (parsed.isSynced) "Embedded synced lyrics" else "Embedded plain lyrics",
                        isSynced = parsed.isSynced,
                        hasWordTiming = parsed.hasWordTiming,
                        hasTranslation = parsed.hasTranslation,
                        languageCode = parsed.languageCode,
                        lines = parsed.lines,
                        rawText = raw
                    )
                    cacheStore.put(doc)
                    return@withContext LyricsLoadState.Ready(document = doc)
                }
            }
        }

        val query = buildQuery(track, isrcOverride = embeddedIsrc)

        // 3. Local companion .lrc / .txt files
        if ((options.loadExternalLrcFiles || options.loadPlainTextLyrics) && !track.isBundled) {
            onStatus("Searching local .lrc & .txt files…")
            checkedSources.add("Local files")
            val localDoc = localRepository.findLocalLyrics(query, options, savedFolderUris)
            if (localDoc != null) {
                cacheStore.put(localDoc)
                return@withContext LyricsLoadState.Ready(document = localDoc)
            }
        }

        // 4. Online providers (controlled explicitly by onlineLyricsEnabled toggle)
        if (!options.onlineLyricsEnabled) {
            return@withContext LyricsLoadState.NotFound(
                message = "No local or embedded lyrics found. Enable online providers or import an .lrc file.",
                checkedSources = checkedSources
            )
        }

        if (!options.forceRefreshOnline && cacheStore.hasFreshNegativeMiss(track.id)) {
            return@withContext LyricsLoadState.NotFound(
                message = "No matching lyrics were found on the last lookup.",
                checkedSources = checkedSources + "Cached lookup history"
            )
        }

        val providers = providerRegistry.activeProviders(options.disabledProviderIds)
        if (providers.isEmpty()) {
            return@withContext LyricsLoadState.NotFound(
                message = "All online lyrics providers are disabled in Settings.",
                checkedSources = checkedSources
            )
        }

        val collectedCandidates = mutableListOf<LyricsCandidate>()
        var hadNetworkError = false
        var lastErrorMessage = ""

        for (provider in providers) {
            onStatus("Searching ${provider.descriptor.displayName}…")
            checkedSources.add(provider.descriptor.displayName)
            when (val result = provider.lookup(query)) {
                is ProviderResult.Success -> {
                    val sorted = result.candidates.sortedByDescending { it.matchScore }
                    collectedCandidates.addAll(sorted)
                    val best = sorted.firstOrNull()
                    if (best != null && LyricsMatcher.shouldAutoAccept(best, sorted)) {
                        val doc = candidateToDocument(track, best, options)
                        if (doc != null) {
                            cacheStore.put(doc)
                            val alts = collectedCandidates
                                .filter { it.id != best.id }
                                .distinctBy { it.id }
                                .sortedByDescending { it.matchScore }
                                .take(8)
                            return@withContext LyricsLoadState.Ready(document = doc, alternatives = alts)
                        }
                    }
                }
                is ProviderResult.NotFound -> Unit
                is ProviderResult.RateLimited -> {
                    hadNetworkError = true
                    lastErrorMessage = result.message
                }
                is ProviderResult.Error -> {
                    hadNetworkError = true
                    lastErrorMessage = result.message
                }
            }
        }

        val deduped = collectedCandidates
            .distinctBy { it.id }
            .sortedByDescending { it.matchScore }
            .filter { it.confidence != LyricsMatchConfidence.NONE }

        if (deduped.isNotEmpty()) {
            // Never silently display low-confidence/ambiguous lyrics
            return@withContext LyricsLoadState.LowConfidence(
                candidates = deduped.take(10),
                message = "Found ${deduped.size} possible ${if (deduped.size == 1) "match" else "matches"}. Pick the right version to display."
            )
        }

        if (hadNetworkError) {
            return@withContext LyricsLoadState.Error(
                message = lastErrorMessage.ifBlank { "Could not reach online lyrics providers." },
                canRetry = true
            )
        }

        cacheStore.recordNegativeMiss(track.id, track.title, track.artist, "No provider matches")
        return@withContext LyricsLoadState.NotFound(
            message = "No lyrics found across local files or online providers.",
            checkedSources = checkedSources
        )
    }

    /**
     * Performs an explicit search across all enabled online providers (e.g., from the
     * "Search Lyrics / Alternatives" sheet with user-editable query text).
     */
    suspend fun searchAlternatives(
        query: LyricsQuery,
        options: LyricsDiscoveryOptions
    ): List<LyricsCandidate> = withContext(Dispatchers.IO) {
        if (!options.onlineLyricsEnabled) return@withContext emptyList()
        val providers = providerRegistry.activeProviders(options.disabledProviderIds)
        val results = mutableListOf<LyricsCandidate>()
        for (provider in providers) {
            val res = provider.search(query)
            if (res is ProviderResult.Success) {
                results.addAll(res.candidates)
            }
        }
        results
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<LyricsCandidate> { it.matchScore }
                    .thenByDescending { it.isSynced }
            )
            .take(15)
    }

    fun candidateToDocument(
        track: TrackEntity,
        candidate: LyricsCandidate,
        options: LyricsDiscoveryOptions
    ): LyricsDocument? {
        if (candidate.isInstrumental) {
            return LyricsDocument(
                trackId = track.id,
                format = LyricsFormat.INSTRUMENTAL,
                sourceType = LyricsSourceType.ONLINE_PROVIDER,
                providerId = candidate.providerId,
                providerName = candidate.providerName,
                attributionUrl = candidate.attributionUrl,
                attributionText = candidate.attributionText,
                matchedTitle = candidate.title,
                matchedArtist = candidate.artist,
                matchedAlbum = candidate.album,
                matchedDurationMs = candidate.durationMs,
                matchConfidence = candidate.confidence,
                matchScore = candidate.matchScore,
                matchReason = candidate.matchReason,
                isSynced = false,
                isInstrumental = true,
                lines = listOf(
                    RichLyricLine(timestampMs = 0L, endMs = track.durationMs.coerceAtLeast(1_000L), text = "Instrumental")
                ),
                rawText = ""
            )
        }

        val raw = candidate.rawSyncedLyrics ?: candidate.rawPlainLyrics ?: return null
        val parsed = LyricsParser.parse(
            rawText = raw,
            trackDurationMs = track.durationMs.coerceAtLeast(candidate.durationMs),
            preferProviderLabel = true,
            distributePlainEvenly = options.loadPlainTextLyrics
        )
        if (parsed.lines.isEmpty()) return null

        val withTranslation = if (!candidate.rawTranslation.isNullOrBlank()) {
            LyricsParser.attachTranslation(parsed.lines, candidate.rawTranslation)
        } else {
            parsed.lines
        }

        return LyricsDocument(
            trackId = track.id,
            format = parsed.format,
            sourceType = LyricsSourceType.ONLINE_PROVIDER,
            providerId = candidate.providerId,
            providerName = candidate.providerName,
            attributionUrl = candidate.attributionUrl,
            attributionText = candidate.attributionText,
            matchedTitle = candidate.title,
            matchedArtist = candidate.artist,
            matchedAlbum = candidate.album,
            matchedDurationMs = candidate.durationMs,
            matchConfidence = candidate.confidence,
            matchScore = candidate.matchScore,
            matchReason = candidate.matchReason,
            isSynced = parsed.isSynced,
            hasWordTiming = parsed.hasWordTiming,
            hasTranslation = parsed.hasTranslation || !candidate.rawTranslation.isNullOrBlank(),
            languageCode = parsed.languageCode,
            lines = withTranslation,
            rawText = raw
        )
    }

    /**
     * Persists manually imported or user-edited lyrics with MANUAL_USER priority so
     * automatic online discovery will never overwrite them.
     */
    fun saveManualLyrics(
        track: TrackEntity,
        rawText: String,
        sourceLabel: String = "Manual Editor",
        distributePlainEvenly: Boolean = true
    ): LyricsDocument? {
        if (rawText.isBlank()) {
            cacheStore.remove(track.id)
            return null
        }
        val parsed = LyricsParser.parse(
            rawText = rawText,
            trackDurationMs = track.durationMs,
            distributePlainEvenly = distributePlainEvenly
        )
        if (parsed.lines.isEmpty()) return null
        val doc = LyricsDocument(
            trackId = track.id,
            format = parsed.format,
            sourceType = LyricsSourceType.MANUAL_USER,
            providerId = "manual_user",
            providerName = sourceLabel,
            attributionText = "Added manually on this device",
            matchedTitle = parsed.titleTag ?: track.title,
            matchedArtist = parsed.artistTag ?: track.artist,
            matchedAlbum = parsed.albumTag ?: track.album,
            matchedDurationMs = track.durationMs,
            matchConfidence = LyricsMatchConfidence.EXACT,
            matchScore = 1.0,
            matchReason = "User selected",
            isSynced = parsed.isSynced,
            hasWordTiming = parsed.hasWordTiming,
            hasTranslation = parsed.hasTranslation,
            languageCode = parsed.languageCode,
            lines = parsed.lines,
            rawText = rawText
        )
        cacheStore.put(doc)
        return doc
    }
}
