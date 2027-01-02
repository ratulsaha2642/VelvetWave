package com.example.home

import com.example.data.local.ListeningEventEntity
import com.example.data.local.TrackEntity
import com.example.data.model.AlbumSummary
import com.example.data.model.ArtistSummary
import com.example.data.model.GenreSummary
import com.example.data.model.PlayerPlaybackState
import com.example.data.model.PlaylistWithItems
import com.example.data.model.RecommendationMix
import com.example.data.model.SmartPlaylistResolved
import com.example.settings.UserSettings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object IntelligentHomeEngine {

    private const val DAY_MS = 86_400_000L
    private const val THIRTY_DAYS_MS = 30L * DAY_MS
    private const val SIX_MONTHS_MS = 180L * DAY_MS

    fun buildDashboardState(
        tracks: List<TrackEntity>,
        events: List<ListeningEventEntity>,
        albums: List<AlbumSummary>,
        playlists: List<PlaylistWithItems>,
        smartPlaylists: List<SmartPlaylistResolved>,
        playbackState: PlayerPlaybackState,
        settings: UserSettings,
        unavailableTrackIds: Set<String> = emptySet(),
        refreshSeed: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ): HomeDashboardState {
        if (tracks.isEmpty()) {
            return HomeDashboardState(
                stage = PersonalizationStage.STAGE_A_EMPTY,
                totalTrackCount = 0,
                playableTrackCount = 0,
                losslessCount = 0,
                visibleSectionsInOrder = emptyList(),
                statsTrackingEnabled = settings.statsTrackingEnabled
            )
        }

        val playEvents = if (settings.statsTrackingEnabled) {
            events.filter { it.eventType == "PLAY" || it.eventType == "COMPLETE" }
        } else {
            emptyList()
        }
        val playableTracks = ArrayList<TrackEntity>(tracks.size)
        val distinctPlayedIds = HashSet<String>(minOf(tracks.size, 64))
        var tracksPlaySum = 0
        for (track in tracks) {
            if (track.id !in unavailableTrackIds) {
                playableTracks.add(track)
            }
            if (track.playCount > 0) {
                distinctPlayedIds.add(track.id)
                tracksPlaySum += track.playCount
            }
        }
        for (event in playEvents) {
            distinctPlayedIds.add(event.trackId)
        }
        val totalPlayCount = maxOf(tracksPlaySum, playEvents.size)

        val stage = determineStage(
            trackCount = tracks.size,
            distinctPlayedCount = distinctPlayedIds.size,
            totalPlayCount = totalPlayCount,
            historyEnabled = settings.statsTrackingEnabled
        )

        val eligibleForDiscovery = filterExcluded(playableTracks, settings)

        // Continue Listening (even if paused file became unavailable, report honestly)
        val albumJourneys = buildAlbumJourneys(
            albums = albums,
            unavailableTrackIds = unavailableTrackIds,
            completedAlbumKeys = settings.completedAlbumKeys.toSet()
        )
        val continueListening = buildContinueListening(
            tracks = tracks,
            albums = albums,
            albumJourneys = albumJourneys,
            playbackState = playbackState,
            settings = settings,
            unavailableTrackIds = unavailableTrackIds
        )
        val continueTrackId = continueListening?.track?.id

        // Recently Played (hide if history disabled or empty; deduplicate continueTrackId when others exist)
        val recentlyPlayedRaw = if (settings.statsTrackingEnabled) {
            tracks.filter { it.lastPlayedAt > 0L && it.id !in unavailableTrackIds }
                .sortedByDescending { it.lastPlayedAt }
        } else {
            emptyList()
        }
        val recentlyPlayed = if (recentlyPlayedRaw.size > 1 && continueTrackId != null) {
            recentlyPlayedRaw.filterNot { it.id == continueTrackId }.take(12)
        } else {
            recentlyPlayedRaw.take(12)
        }
        val recentTopIds = recentlyPlayed.take(4).map { it.id }.toSet()

        // Recently Added (stable addedAt)
        val recentlyAddedAll = tracks.filter { it.id !in unavailableTrackIds }
            .sortedByDescending { it.addedAt }
        val recentlyAdded = recentlyAddedAll
            .filterNot { it.id == continueTrackId && recentlyAddedAll.size > 2 }
            .take(16)

        // Forgotten Gems
        val forgottenGems = buildForgottenGems(
            tracks = eligibleForDiscovery,
            albumJourneys = albumJourneys,
            nowMs = nowMs
        )

        // Time Capsule (strictly requires timestamped history from >= 28 days ago on matching date OR same month-day in prior year)
        val timeCapsule = if (settings.statsTrackingEnabled) {
            buildTimeCapsule(tracks, playEvents, unavailableTrackIds, nowMs)
        } else null

        // Music DNA / Listening Insights
        val musicDna = if (settings.statsTrackingEnabled && totalPlayCount >= 3 && distinctPlayedIds.size >= 2) {
            buildMusicDnaSnapshot(tracks, playEvents, nowMs)
        } else null

        // Library Health (only if genuine issues exist)
        val libraryHealth = computeLibraryHealth(tracks, unavailableTrackIds)

        // Collections preview
        val collectionsPreview = buildCollectionsPreview(tracks, playlists, smartPlaylists)

        // Discovery Cards (max 3 visible cards, real data only)
        val discoveryCards = buildDiscoveryCards(
            stage = stage,
            eligibleTracks = eligibleForDiscovery,
            playableTracks = playableTracks,
            events = playEvents,
            forgottenGems = forgottenGems,
            timeCapsule = timeCapsule,
            settings = settings,
            recentTopIds = recentTopIds,
            refreshSeed = refreshSeed,
            nowMs = nowMs
        )

        // Legacy RecommendationMix mapping for compatibility
        val legacyMixes = discoveryCards.filter { it.tracks.isNotEmpty() }.map { card ->
            RecommendationMix(
                id = when (card.kind) {
                    DiscoveryExperienceKind.QUICK_MIX -> "mix_daily_velvet"
                    DiscoveryExperienceKind.FORGOTTEN_GEMS -> "mix_forgotten_gems"
                    else -> card.id
                },
                title = card.title,
                subtitle = card.explanation,
                moodTag = card.kind.badge,
                tracks = card.tracks
            )
        }

        // Random Album for Stage B / light browsing
        val randomAlbum = if (albums.size > 1) {
            albums[abs(refreshSeed) % albums.size]
        } else albums.firstOrNull()

        // Enabled quick actions (4 max; disable Local Radio / Quick Mix visually via state checks in UI)
        val quickActions = settings.homeQuickActionsOrder.ifEmpty { HomeQuickActionId.entries }.take(4)

        // Filter visible sections strictly by real data & stage & user hiding preferences
        val hiddenSet = settings.hiddenHomeSections.toSet()
        val ordered = (settings.homeSectionOrder + HomeSectionId.entries).distinct()
        val visibleSections = ordered.filter { sec ->
            if (sec in hiddenSet) return@filter false
            when (sec) {
                HomeSectionId.CONTINUE_LISTENING -> continueListening != null
                HomeSectionId.QUICK_ACTIONS -> playableTracks.isNotEmpty()
                HomeSectionId.MADE_FOR_YOU -> discoveryCards.isNotEmpty()
                HomeSectionId.RECENTLY_PLAYED -> recentlyPlayed.isNotEmpty()
                HomeSectionId.RECENTLY_ADDED -> recentlyAdded.isNotEmpty()
                HomeSectionId.YOUR_COLLECTIONS -> collectionsPreview.isNotEmpty()
                HomeSectionId.ALBUM_JOURNEY -> stage >= PersonalizationStage.STAGE_C_SOME_HISTORY && albumJourneys.any { it.playedTrackCount > 0 }
                HomeSectionId.TIME_CAPSULE -> timeCapsule != null
                HomeSectionId.LISTENING_INSIGHTS -> settings.homeShowInsights && musicDna != null && stage >= PersonalizationStage.STAGE_C_SOME_HISTORY
                HomeSectionId.LIBRARY_HEALTH -> libraryHealth.hasIssues
            }
        }

        return HomeDashboardState(
            stage = stage,
            totalTrackCount = tracks.size,
            playableTrackCount = playableTracks.size,
            losslessCount = tracks.count { it.isLossless },
            unavailableTrackIds = unavailableTrackIds,
            visibleSectionsInOrder = visibleSections,
            continueListening = continueListening,
            enabledQuickActions = quickActions,
            discoveryCards = discoveryCards,
            legacyMixes = legacyMixes,
            forgottenGems = forgottenGems,
            recentlyPlayed = recentlyPlayed,
            recentlyAdded = recentlyAdded,
            collectionsPreview = collectionsPreview,
            albumJourneys = albumJourneys.filter { it.playedTrackCount > 0 }.take(8),
            randomAlbum = randomAlbum,
            timeCapsule = timeCapsule,
            musicDna = musicDna,
            libraryHealth = libraryHealth.takeIf { it.hasIssues },
            statsTrackingEnabled = settings.statsTrackingEnabled
        )
    }

    fun determineStage(
        trackCount: Int,
        distinctPlayedCount: Int,
        totalPlayCount: Int,
        historyEnabled: Boolean
    ): PersonalizationStage = when {
        trackCount == 0 -> PersonalizationStage.STAGE_A_EMPTY
        !historyEnabled || totalPlayCount < 2 || distinctPlayedCount == 0 ->
            PersonalizationStage.STAGE_B_IMPORTED_NO_HISTORY
        distinctPlayedCount < 4 || totalPlayCount < 6 ->
            PersonalizationStage.STAGE_C_SOME_HISTORY
        else -> PersonalizationStage.STAGE_D_MATURE_HISTORY
    }

    private fun filterExcluded(tracks: List<TrackEntity>, settings: UserSettings): List<TrackEntity> {
        val exTracks = settings.excludedTrackIds.toSet()
        val exArtists = settings.excludedArtists.map { it.lowercase() }.toSet()
        val exAlbums = settings.excludedAlbums.map { it.lowercase() }.toSet()
        val exGenres = settings.excludedGenres.map { it.lowercase() }.toSet()
        return tracks.filter { t ->
            t.id !in exTracks &&
                t.artist.lowercase() !in exArtists &&
                t.album.lowercase() !in exAlbums &&
                t.genre.lowercase() !in exGenres
        }
    }

    private fun buildContinueListening(
        tracks: List<TrackEntity>,
        albums: List<AlbumSummary>,
        albumJourneys: List<AlbumJourneyItem>,
        playbackState: PlayerPlaybackState,
        settings: UserSettings,
        unavailableTrackIds: Set<String>
    ): ContinueListeningCandidate? {
        val trackById = tracks.associateBy { it.id }

        // 1. Currently active/paused track in queue
        val activeTrack = playbackState.currentTrack
        if (activeTrack != null) {
            val dur = playbackState.durationMs.takeIf { it > 0L } ?: activeTrack.durationMs.coerceAtLeast(1L)
            val frac = (playbackState.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            val avail = activeTrack.id !in unavailableTrackIds
            val contextLabel = when {
                playbackState.isPlaying -> "Playing now • ${activeTrack.album}"
                playbackState.queue.size > 1 -> "Paused in queue (${playbackState.currentIndex + 1}/${playbackState.queue.size})"
                else -> "Paused • ${activeTrack.album}"
            }
            return ContinueListeningCandidate(
                kind = if (playbackState.queue.size > 1 && !playbackState.isPlaying) {
                    ContinueListeningKind.ACTIVE_QUEUE
                } else {
                    ContinueListeningKind.PAUSED_TRACK
                },
                track = activeTrack,
                contextLabel = contextLabel,
                progressFraction = frac,
                savedPositionMs = playbackState.positionMs,
                isFileAvailable = avail,
                queueCount = playbackState.queue.size.coerceAtLeast(1),
                queueTracks = playbackState.queue.ifEmpty { listOf(activeTrack) }
            )
        }

        // 2. Saved last playback position (respecting resume settings)
        if (settings.rememberPlaybackPosition && settings.lastPlayedTrackId != null) {
            val savedTrack = trackById[settings.lastPlayedTrackId]
            if (savedTrack != null) {
                val dur = savedTrack.durationMs.coerceAtLeast(1L)
                val frac = (settings.lastPositionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                val avail = savedTrack.id !in unavailableTrackIds
                return ContinueListeningCandidate(
                    kind = ContinueListeningKind.PAUSED_TRACK,
                    track = savedTrack,
                    contextLabel = if (avail) "Resume saved position • ${savedTrack.album}" else "File unavailable • ${savedTrack.album}",
                    progressFraction = frac,
                    savedPositionMs = settings.lastPositionMs,
                    isFileAvailable = avail,
                    queueCount = 1,
                    queueTracks = listOf(savedTrack)
                )
            }
        }

        // 3. Unfinished album journey
        val unfinishedAlbum = albumJourneys.firstOrNull {
            !it.isMarkedComplete && it.playedTrackCount in 1 until it.totalTrackCount
        }
        if (unfinishedAlbum != null) {
            val resume = unfinishedAlbum.resumeTrack
            return ContinueListeningCandidate(
                kind = ContinueListeningKind.UNFINISHED_ALBUM,
                track = resume,
                contextLabel = "Album in progress • ${unfinishedAlbum.playedTrackCount}/${unfinishedAlbum.totalTrackCount} tracks",
                progressFraction = unfinishedAlbum.progressFraction,
                savedPositionMs = 0L,
                isFileAvailable = resume.id !in unavailableTrackIds,
                queueCount = unfinishedAlbum.album.tracks.size,
                queueTracks = unfinishedAlbum.album.tracks
            )
        }

        // 4. Most recently played available track fallback
        val recent = tracks.filter { it.lastPlayedAt > 0L && it.id !in unavailableTrackIds }
            .maxByOrNull { it.lastPlayedAt }
        if (recent != null) {
            val albumTracks = albums.firstOrNull { it.name == recent.album }?.tracks ?: listOf(recent)
            return ContinueListeningCandidate(
                kind = ContinueListeningKind.RECENT_TRACK,
                track = recent,
                contextLabel = "Last played • ${recent.album}",
                progressFraction = 0f,
                savedPositionMs = 0L,
                isFileAvailable = true,
                queueCount = albumTracks.size,
                queueTracks = albumTracks
            )
        }

        return null
    }

    fun buildForgottenGems(
        tracks: List<TrackEntity>,
        albumJourneys: List<AlbumJourneyItem>,
        nowMs: Long = System.currentTimeMillis(),
        staleThresholdMs: Long = THIRTY_DAYS_MS
    ): ForgottenGemsResult {
        if (tracks.isEmpty()) return ForgottenGemsResult()

        val not30d = tracks.filter {
            it.playCount > 0 && it.lastPlayedAt > 0L && (nowMs - it.lastPlayedAt) >= staleThresholdMs
        }.sortedBy { it.lastPlayedAt }

        val not6m = tracks.filter {
            it.playCount > 0 && it.lastPlayedAt > 0L && (nowMs - it.lastPlayedAt) >= SIX_MONTHS_MS
        }.sortedBy { it.lastPlayedAt }

        val oldFavorites = tracks.filter {
            (it.isFavorite || it.rating >= 4) &&
                it.playCount > 0 &&
                it.lastPlayedAt > 0L &&
                (nowMs - it.lastPlayedAt) >= staleThresholdMs
        }.sortedByDescending { it.playCount }

        val unfinishedAlbumTracks = albumJourneys
            .filter { !it.isMarkedComplete && it.playedTrackCount in 1 until it.totalTrackCount }
            .flatMap { journey -> journey.album.tracks.filter { it.playCount == 0 } }
            .distinctBy { it.id }

        val neverPlayed = tracks.filter { it.playCount == 0 && it.skipCount < 3 }
            .sortedBy { it.addedAt }

        val map = linkedMapOf<ForgottenGemsSubgroup, List<TrackEntity>>()
        if (not30d.isNotEmpty()) map[ForgottenGemsSubgroup.NOT_HEARD_30_DAYS] = not30d
        if (not6m.isNotEmpty()) map[ForgottenGemsSubgroup.NOT_HEARD_6_MONTHS] = not6m
        if (oldFavorites.isNotEmpty()) map[ForgottenGemsSubgroup.OLD_FAVORITES] = oldFavorites
        if (unfinishedAlbumTracks.isNotEmpty()) map[ForgottenGemsSubgroup.UNFINISHED_ALBUMS] = unfinishedAlbumTracks
        if (neverPlayed.isNotEmpty()) map[ForgottenGemsSubgroup.NEVER_PLAYED] = neverPlayed

        val primary = when {
            oldFavorites.isNotEmpty() -> oldFavorites
            not30d.isNotEmpty() -> not30d
            unfinishedAlbumTracks.isNotEmpty() -> unfinishedAlbumTracks
            else -> neverPlayed
        }
        val explanation = when {
            oldFavorites.isNotEmpty() -> "Favorites and 4–5★ tracks not played in 30+ days."
            not30d.isNotEmpty() -> "Tracks you played before that haven't spun in over 30 days."
            unfinishedAlbumTracks.isNotEmpty() -> "Unplayed tracks from albums you already started."
            neverPlayed.isNotEmpty() -> "Never played yet — indexed in your local library."
            else -> ""
        }
        return ForgottenGemsResult(subgroups = map, primaryTracks = primary, explanation = explanation)
    }

    fun generateQuickMix(
        tracks: List<TrackEntity>,
        config: QuickMixConfig,
        settings: UserSettings,
        unavailableTrackIds: Set<String> = emptySet(),
        refreshSeed: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ): List<TrackEntity> {
        val eligible = filterExcluded(tracks.filterNot { it.id in unavailableTrackIds }, settings)
        if (eligible.isEmpty()) return emptyList()

        val recentCutoff = nowMs - 2L * DAY_MS
        val pool = if (config.avoidRecentlyPlayed) {
            eligible.filter { it.lastPlayedAt < recentCutoff }.ifEmpty { eligible }
        } else eligible

        val ranked = when (config.strategy) {
            QuickMixStrategy.FAVORITES_BLEND -> {
                pool.sortedByDescending {
                    (if (it.isFavorite) 50 else 0) + (it.rating * 10) + it.playCount
                }
            }
            QuickMixStrategy.RECENTLY_ADDED -> {
                pool.sortedByDescending { it.addedAt }
            }
            QuickMixStrategy.RARELY_PLAYED -> {
                pool.sortedWith(compareBy<TrackEntity> { it.playCount }.thenBy { it.addedAt })
            }
            QuickMixStrategy.ARTIST_ALBUM_FOCUS -> {
                val seedLower = config.seedText.trim().lowercase()
                val focused = if (seedLower.isNotBlank()) {
                    pool.filter {
                        it.artist.lowercase().contains(seedLower) ||
                            it.album.lowercase().contains(seedLower)
                    }
                } else emptyList()
                focused.ifEmpty { pool }.sortedByDescending { it.playCount + if (it.isFavorite) 5 else 0 }
            }
            QuickMixStrategy.VARIED_DISCOVERY -> {
                val rng = java.util.Random(refreshSeed.toLong() + 17L)
                pool.sortedByDescending { t ->
                    val affinity = (if (t.isFavorite) 3.0 else 0.0) + (t.rating * 0.7) +
                        (t.playCount.coerceAtMost(8) * 0.5) - (t.skipCount * 0.8)
                    val novelty = if (t.playCount == 0) 2.2 else 0.0
                    affinity + novelty + rng.nextDouble() * 2.5
                }
            }
        }

        // Interleave artists so no prolific artist dominates consecutive tracks
        val spaced = diversifyArtists(ranked)
        val targetMs = config.targetMinutes.coerceIn(5, 180) * 60_000L
        val selected = mutableListOf<TrackEntity>()
        var accMs = 0L
        for (track in spaced) {
            if (selected.size >= config.trackCountLimit.coerceIn(3, 60)) break
            selected.add(track)
            accMs += track.durationMs.coerceAtLeast(15_000L)
            if (accMs >= targetMs && selected.size >= 3) break
        }
        return selected
    }

    fun generateLocalRadio(
        allTracks: List<TrackEntity>,
        playlists: List<PlaylistWithItems>,
        config: LocalRadioConfig,
        settings: UserSettings,
        unavailableTrackIds: Set<String> = emptySet(),
        refreshSeed: Int = 0
    ): LocalRadioResult {
        val eligible = filterExcluded(allTracks.filterNot { it.id in unavailableTrackIds }, settings)
        if (eligible.isEmpty()) {
            return LocalRadioResult(config, emptyList(), 0L, emptyMap(), "No eligible local tracks available.")
        }

        val seedTracks: List<TrackEntity> = when (config.seedType) {
            LocalRadioSeedType.TRACK -> listOfNotNull(eligible.firstOrNull { it.id == config.seedValue } ?: eligible.firstOrNull())
            LocalRadioSeedType.ARTIST -> eligible.filter { it.artist.equals(config.seedValue, ignoreCase = true) }
            LocalRadioSeedType.ALBUM -> eligible.filter { it.album.equals(config.seedValue, ignoreCase = true) }
            LocalRadioSeedType.GENRE -> eligible.filter { it.genre.equals(config.seedValue, ignoreCase = true) }
            LocalRadioSeedType.PLAYLIST -> playlists.firstOrNull { it.playlist.id == config.seedValue }
                ?.entries?.mapNotNull { it.track }?.filter { it.id !in unavailableTrackIds }.orEmpty()
        }.ifEmpty { listOfNotNull(eligible.firstOrNull()) }

        val seedArtists = seedTracks.map { it.artist.lowercase() }.toSet()
        val seedAlbumArtists = seedTracks.map { it.effectiveAlbumArtist.lowercase() }.toSet()
        val seedGenres = seedTracks.map { it.genre.lowercase() }.filter { it.isNotBlank() && it != "unknown" }.toSet()
        val seedAlbums = seedTracks.map { it.album.lowercase() }.toSet()

        val rng = java.util.Random(refreshSeed.toLong() + 99L)
        val reasons = mutableMapOf<String, String>()

        val scored = eligible.map { candidate ->
            var score = 0.0
            val matchedReasons = mutableListOf<String>()

            if (candidate.artist.lowercase() in seedArtists || candidate.effectiveAlbumArtist.lowercase() in seedAlbumArtists) {
                score += 4.5 * (1.2 - config.variety * 0.5)
                matchedReasons += "Same artist (${candidate.artist})"
            }
            if (candidate.genre.isNotBlank() && candidate.genre.lowercase() in seedGenres) {
                score += 3.2
                matchedReasons += "Shared genre (${candidate.genre})"
            }
            if (candidate.album.lowercase() in seedAlbums) {
                score += 2.0
                matchedReasons += "Related album (${candidate.album})"
            }
            if (candidate.isFavorite || candidate.rating >= 4) {
                score += 1.8 * (1.1 - config.discoveryBalance * 0.5)
                matchedReasons += "Rated / favorited in library"
            }
            // Familiar vs Discovery weighting
            if (candidate.playCount == 0) {
                score += 3.0 * config.discoveryBalance
                if (matchedReasons.isEmpty()) matchedReasons += "Unplayed discovery in your library"
            } else {
                score += (candidate.playCount.coerceAtMost(10) * 0.35) * (1f - config.discoveryBalance)
            }
            score -= candidate.skipCount * 0.9
            score += rng.nextDouble() * (0.4 + config.variety * 2.2)

            reasons[candidate.id] = matchedReasons.firstOrNull() ?: "Local library variety match"
            candidate to score
        }.sortedByDescending { it.second }.map { it.first }

        val queue = diversifyArtists(scored).take(config.maxTracks.coerceIn(5, 50))
        val durationMs = queue.sumOf { it.durationMs }
        val seedTitle = config.seedLabel.ifBlank { seedTracks.firstOrNull()?.title ?: "Library" }
        val summary = "Offline radio seeded from \"$seedTitle\" using artist, genre, album, rating, and skip history."
        return LocalRadioResult(
            config = config,
            tracks = queue,
            totalDurationMs = durationMs,
            reasonsByTrackId = reasons,
            summaryExplanation = summary
        )
    }

    fun generateSession(
        allTracks: List<TrackEntity>,
        playlists: List<PlaylistWithItems>,
        config: SessionBuilderConfig,
        settings: UserSettings,
        unavailableTrackIds: Set<String> = emptySet(),
        refreshSeed: Int = 0,
        nowMs: Long = System.currentTimeMillis()
    ): SessionBuilderResult {
        val eligible = filterExcluded(allTracks.filterNot { it.id in unavailableTrackIds }, settings)
        val sourcePool = when (config.source) {
            SessionSource.WHOLE_LIBRARY -> eligible
            SessionSource.FAVORITES -> eligible.filter { it.isFavorite || it.rating >= 4 }
            SessionSource.PLAYLIST -> playlists.firstOrNull {
                it.playlist.id == config.sourceFilterValue || it.playlist.name.equals(config.sourceFilterValue, true)
            }?.entries?.mapNotNull { it.track }?.filter { it.id !in unavailableTrackIds }.orEmpty()
            SessionSource.ARTIST -> eligible.filter { it.artist.equals(config.sourceFilterValue, ignoreCase = true) }
            SessionSource.ALBUM -> eligible.filter { it.album.equals(config.sourceFilterValue, ignoreCase = true) }
            SessionSource.GENRE -> eligible.filter { it.genre.equals(config.sourceFilterValue, ignoreCase = true) }
        }.ifEmpty { eligible }

        val recentCutoff = nowMs - 2L * DAY_MS
        val filteredPool = if (config.avoidRecentlyPlayed) {
            sourcePool.filter { it.lastPlayedAt < recentCutoff }.ifEmpty { sourcePool }
        } else sourcePool

        val rng = java.util.Random(refreshSeed.toLong() + 313L)
        val targetMs = config.targetMinutes.coerceIn(5, 240) * 60_000L

        val ordered = if (config.preferFullAlbums && filteredPool.size >= 3) {
            val grouped = filteredPool.groupBy { it.album }
                .entries
                .sortedByDescending { (_, albumTracks) ->
                    albumTracks.sumOf { it.playCount + if (it.isFavorite) 3 else 0 } + rng.nextInt(5)
                }
            grouped.flatMap { (_, list) ->
                list.sortedWith(compareBy<TrackEntity> { it.discNumber }.thenBy { it.trackNumber })
            }
        } else {
            val ranked = filteredPool.sortedByDescending { track ->
                val famScore = when (config.familiarity) {
                    SessionFamiliarity.FAMILIAR -> (track.playCount * 1.5) + (if (track.isFavorite) 4.0 else 0.0)
                    SessionFamiliarity.DISCOVERY -> if (track.playCount == 0) 6.0 else -track.playCount * 0.4
                    SessionFamiliarity.BALANCED -> (track.playCount.coerceAtMost(5) * 0.6) + (if (track.isFavorite) 2.5 else 0.0) + (if (track.playCount == 0) 2.0 else 0.0)
                }
                famScore - (track.skipCount * 0.8) + rng.nextDouble() * (0.5 + config.variety * 3.0)
            }
            diversifyArtists(ranked)
        }

        val chosen = mutableListOf<TrackEntity>()
        var accMs = 0L
        for (track in ordered) {
            if (chosen.isNotEmpty() && accMs >= targetMs) break
            chosen.add(track)
            accMs += track.durationMs.coerceAtLeast(10_000L)
        }

        val actualMs = chosen.sumOf { it.durationMs }
        val explanation = buildString {
            append("${config.targetMinutes} min target from ${config.source.label}")
            append(" • ${config.familiarity.label} balance")
            if (config.avoidRecentlyPlayed) append(" • Avoiding recent plays")
            if (config.preferFullAlbums) append(" • Full album order")
        }
        return SessionBuilderResult(
            config = config,
            tracks = chosen,
            actualDurationMs = actualMs,
            explanation = explanation
        )
    }

    fun buildAlbumJourneys(
        albums: List<AlbumSummary>,
        unavailableTrackIds: Set<String> = emptySet(),
        completedAlbumKeys: Set<String> = emptySet()
    ): List<AlbumJourneyItem> {
        return albums.mapNotNull { album ->
            if (album.tracks.size < 2) return@mapNotNull null
            val key = "${album.name}|${album.artist}"
            val playedCount = album.tracks.count { it.playCount > 0 }
            val markedComplete = key in completedAlbumKeys
            val progress = (playedCount.toFloat() / album.tracks.size.toFloat()).coerceIn(0f, 1f)
            val lastPlayed = album.tracks.filter { it.lastPlayedAt > 0L }.maxByOrNull { it.lastPlayedAt }
            val nextUnplayed = album.tracks.firstOrNull { it.playCount == 0 && it.id !in unavailableTrackIds }
            val resumeTrack = nextUnplayed ?: lastPlayed ?: album.tracks.first()
            AlbumJourneyItem(
                album = album,
                playedTrackCount = playedCount,
                totalTrackCount = album.tracks.size,
                progressFraction = if (markedComplete) 1f else progress,
                lastPlayedTrack = lastPlayed,
                resumeTrack = resumeTrack,
                isMarkedComplete = markedComplete
            )
        }.sortedByDescending { item ->
            when {
                !item.isMarkedComplete && item.playedTrackCount in 1 until item.totalTrackCount -> 2_000_000_000_000L + (item.lastPlayedTrack?.lastPlayedAt ?: 0L)
                item.playedTrackCount > 0 -> item.lastPlayedTrack?.lastPlayedAt ?: 0L
                else -> 0L
            }
        }
    }

    /**
     * Strictly builds Time Capsule only if real timestamped history exists for this month/day
     * from a prior year (or >= 28 days ago on the same day-of-month when no year-old events exist).
     */
    fun buildTimeCapsule(
        tracks: List<TrackEntity>,
        playEvents: List<ListeningEventEntity>,
        unavailableTrackIds: Set<String> = emptySet(),
        nowMs: Long = System.currentTimeMillis()
    ): TimeCapsuleResult? {
        if (playEvents.isEmpty() || tracks.isEmpty()) return null
        val trackById = tracks.associateBy { it.id }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val nowYear = nowCal.get(Calendar.YEAR)
        val nowMonth = nowCal.get(Calendar.MONTH)
        val nowDay = nowCal.get(Calendar.DAY_OF_MONTH)

        val scratchCal = Calendar.getInstance()
        val priorYearEvents = playEvents.filter { ev ->
            scratchCal.timeInMillis = ev.timestamp
            scratchCal.get(Calendar.YEAR) < nowYear &&
                scratchCal.get(Calendar.MONTH) == nowMonth &&
                scratchCal.get(Calendar.DAY_OF_MONTH) == nowDay
        }
        val matchedEvents: List<ListeningEventEntity>
        val periodLabel: String
        if (priorYearEvents.isNotEmpty()) {
            matchedEvents = priorYearEvents
            scratchCal.timeInMillis = priorYearEvents.maxOf { it.timestamp }
            val year = scratchCal.get(Calendar.YEAR)
            periodLabel = "On This Day in $year"
        } else {
            val priorMonthEvents = playEvents.filter { ev ->
                if ((nowMs - ev.timestamp) < 28L * DAY_MS) return@filter false
                scratchCal.timeInMillis = ev.timestamp
                scratchCal.get(Calendar.DAY_OF_MONTH) == nowDay
            }
            if (priorMonthEvents.isEmpty()) return null
            matchedEvents = priorMonthEvents
            periodLabel = "Previous Month on Day $nowDay"
        }

        val historicalTracks = matchedEvents.mapNotNull { trackById[it.trackId] }
            .filter { it.id !in unavailableTrackIds }
            .distinctBy { it.id }
        if (historicalTracks.isEmpty()) return null

        val dateLabel = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
            .format(Date(matchedEvents.maxOf { it.timestamp }))

        return TimeCapsuleResult(
            periodLabel = periodLabel,
            historicalDateLabel = dateLabel,
            tracks = historicalTracks,
            playEventCount = matchedEvents.size
        )
    }

    fun buildMusicDnaSnapshot(
        tracks: List<TrackEntity>,
        playEvents: List<ListeningEventEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): MusicDnaSnapshot {
        val trackById = tracks.associateBy { it.id }
        val weekCutoff = nowMs - 7L * DAY_MS
        val monthCutoff = nowMs - THIRTY_DAYS_MS

        val weekEvents = playEvents.filter { it.timestamp >= weekCutoff }
        val monthEvents = playEvents.filter { it.timestamp >= monthCutoff }

        val weekListenMs = if (weekEvents.isNotEmpty()) {
            weekEvents.sumOf { ev ->
                ev.durationListenedMs.takeIf { it > 0L } ?: (trackById[ev.trackId]?.durationMs ?: 0L)
            }
        } else {
            tracks.filter { it.lastPlayedAt >= weekCutoff }
                .sumOf { it.durationMs }
        }

        val topArtist = if (monthEvents.isNotEmpty()) {
            monthEvents.mapNotNull { trackById[it.trackId]?.artist }
                .groupingBy { it }
                .eachCount()
                .maxByOrNull { it.value }
                ?.toPair()
        } else {
            tracks.filter { it.playCount > 0 }
                .groupBy { it.artist }
                .mapValues { (_, list) -> list.sumOf { it.playCount } }
                .maxByOrNull { it.value }
                ?.toPair()
        }

        val topAlbum = tracks.filter { it.playCount > 0 }
            .groupBy { it.album }
            .mapValues { (_, list) -> list.sumOf { it.playCount } }
            .maxByOrNull { it.value }
            ?.toPair()

        val topGenres = tracks.filter { it.playCount > 0 && it.genre.isNotBlank() }
            .groupBy { it.genre }
            .mapValues { (_, list) -> list.sumOf { it.playCount } }
            .entries.sortedByDescending { it.value }
            .take(4)
            .map { it.key to it.value }

        val topTracks = tracks.filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }
            .take(5)

        val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val weekdayMsMap = mutableMapOf<Int, Long>()
        val scratchCal = Calendar.getInstance()
        for (ev in weekEvents) {
            scratchCal.timeInMillis = ev.timestamp
            val idx = when (scratchCal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                else -> 6
            }
            val dur = ev.durationListenedMs.takeIf { it > 0L } ?: (trackById[ev.trackId]?.durationMs ?: 0L)
            weekdayMsMap[idx] = (weekdayMsMap[idx] ?: 0L) + dur
        }
        val weekdayMinutes = dayNames.mapIndexed { idx, name ->
            name to ((weekdayMsMap[idx] ?: 0L) / 60_000L).toInt()
        }

        val bucketCounts = mutableMapOf("Morning" to 0, "Afternoon" to 0, "Evening" to 0, "Night" to 0)
        for (ev in playEvents) {
            val bucket = when (ev.hourOfDay) {
                in 5..11 -> "Morning"
                in 12..17 -> "Afternoon"
                in 18..22 -> "Evening"
                else -> "Night"
            }
            bucketCounts[bucket] = (bucketCounts[bucket] ?: 0) + 1
        }
        val timeOfDay = listOf("Morning", "Afternoon", "Evening", "Night").map { it to (bucketCounts[it] ?: 0) }

        val playedCount = tracks.count { it.playCount > 0 }
        val familiarPct = if (tracks.isNotEmpty() && playedCount > 0) {
            val repeatPlays = tracks.filter { it.playCount >= 2 }.sumOf { it.playCount }
            val allPlays = tracks.sumOf { it.playCount }.coerceAtLeast(1)
            ((repeatPlays * 100f) / allPlays).toInt().coerceIn(0, 100)
        } else null

        return MusicDnaSnapshot(
            reportingPeriodLabel = "Last 7 & 30 days",
            calculationBasis = "From your plays on this device.",
            listeningMsThisWeek = weekListenMs,
            tracksPlayedTotal = maxOf(tracks.sumOf { it.playCount }, playEvents.size),
            distinctTracksPlayed = playedCount,
            topArtistThisMonth = topArtist,
            topAlbum = topAlbum,
            topGenres = topGenres,
            topTracks = topTracks,
            weekdayMinutes = weekdayMinutes,
            timeOfDayCounts = timeOfDay,
            familiarPercentage = familiarPct
        )
    }

    fun computeLibraryHealth(
        tracks: List<TrackEntity>,
        unavailableTrackIds: Set<String>
    ): LibraryHealthSummary {
        val missingArt = tracks.count { it.artworkKey.isBlank() }
        val dupCount = tracks.groupBy {
            "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}"
        }.values.count { it.size > 1 }
        val inconsistentTags = tracks.count {
            it.artist.equals("Unknown Artist", ignoreCase = true) ||
                it.album.equals("Unknown Album", ignoreCase = true) ||
                it.artist.isBlank() || it.album.isBlank()
        }
        return LibraryHealthSummary(
            missingArtworkCount = missingArt,
            duplicateGroupCount = dupCount,
            inconsistentTagCount = inconsistentTags,
            unavailableFileCount = unavailableTrackIds.size
        )
    }

    private fun buildCollectionsPreview(
        tracks: List<TrackEntity>,
        playlists: List<PlaylistWithItems>,
        smartPlaylists: List<SmartPlaylistResolved>
    ): List<HomeCollectionPreviewItem> = buildList {
        val favorites = tracks.filter { it.isFavorite }
        if (favorites.isNotEmpty()) {
            add(
                HomeCollectionPreviewItem(
                    id = "col_favorites",
                    title = "Favorites",
                    subtitle = if (favorites.size == 1) "1 favorite" else "${favorites.size} favorites",
                    artworkKey = favorites.firstOrNull { it.artworkKey.isNotBlank() }?.artworkKey.orEmpty(),
                    tracks = favorites,
                    isFavorites = true
                )
            )
        }
        playlists.take(4).forEach { pl ->
            val resolvedTracks = pl.entries.mapNotNull { it.track }
            val countWord = if (resolvedTracks.size == 1) "1 song" else "${resolvedTracks.size} songs"
            add(
                HomeCollectionPreviewItem(
                    id = "col_pl_${pl.playlist.id}",
                    title = pl.playlist.name,
                    subtitle = "$countWord • ${pl.playlist.sourcePlatform}",
                    artworkKey = resolvedTracks.firstOrNull { it.artworkKey.isNotBlank() }?.artworkKey.orEmpty(),
                    tracks = resolvedTracks
                )
            )
        }
        smartPlaylists.filter { it.tracks.isNotEmpty() }.take(3).forEach { sp ->
            val countWord = if (sp.tracks.size == 1) "1 song" else "${sp.tracks.size} songs"
            add(
                HomeCollectionPreviewItem(
                    id = "col_smart_${sp.definition.id}",
                    title = sp.definition.name,
                    subtitle = "$countWord • Auto",
                    artworkKey = sp.tracks.firstOrNull { it.artworkKey.isNotBlank() }?.artworkKey.orEmpty(),
                    tracks = sp.tracks
                )
            )
        }
    }

    private fun buildDiscoveryCards(
        stage: PersonalizationStage,
        eligibleTracks: List<TrackEntity>,
        playableTracks: List<TrackEntity>,
        events: List<ListeningEventEntity>,
        forgottenGems: ForgottenGemsResult,
        timeCapsule: TimeCapsuleResult?,
        settings: UserSettings,
        recentTopIds: Set<String>,
        refreshSeed: Int,
        nowMs: Long
    ): List<HomeDiscoveryCard> {
        if (eligibleTracks.isEmpty() || stage == PersonalizationStage.STAGE_A_EMPTY) return emptyList()
        if (stage == PersonalizationStage.STAGE_B_IMPORTED_NO_HISTORY) return emptyList()

        val disabled = settings.disabledRecommendationTypes.toSet()
        val dismissed = settings.dismissedRecommendationIds.toSet()
        val candidates = mutableListOf<HomeDiscoveryCard>()

        // 1. Quick Mix (Stage C+)
        if (DiscoveryExperienceKind.QUICK_MIX.typeKey !in disabled && playableTracks.size >= 2) {
            val strategy = when (abs(refreshSeed) % 3) {
                0 -> QuickMixStrategy.VARIED_DISCOVERY
                1 -> QuickMixStrategy.RARELY_PLAYED
                else -> QuickMixStrategy.RECENTLY_ADDED
            }
            val qmTracks = generateQuickMix(
                tracks = eligibleTracks,
                config = QuickMixConfig(strategy = strategy, targetMinutes = 30, trackCountLimit = 12),
                settings = settings,
                refreshSeed = refreshSeed,
                nowMs = nowMs
            ).filterNot { it.id in recentTopIds && eligibleTracks.size > 6 }
            if (qmTracks.isNotEmpty()) {
                candidates += HomeDiscoveryCard(
                    id = "card_quick_mix",
                    kind = DiscoveryExperienceKind.QUICK_MIX,
                    title = "Quick Mix • ${strategy.label}",
                    subtitle = "${qmTracks.size} songs • ${qmTracks.distinctBy { it.artist }.size} artists",
                    explanation = "${strategy.description}, with artists spaced apart.",
                    tracks = qmTracks,
                    totalDurationMs = qmTracks.sumOf { it.durationMs },
                    artworkKeys = qmTracks.map { it.artworkKey }.filter { it.isNotBlank() }.distinct().take(3)
                )
            }
        }

        // 2. Forgotten Gems (Stage C+ when eligible)
        if (DiscoveryExperienceKind.FORGOTTEN_GEMS.typeKey !in disabled && !forgottenGems.isEmpty) {
            val gemTracks = forgottenGems.primaryTracks.take(15)
            if (gemTracks.isNotEmpty()) {
                val countWord = if (gemTracks.size == 1) "1 song" else "${gemTracks.size} songs"
                candidates += HomeDiscoveryCard(
                    id = "card_forgotten_gems",
                    kind = DiscoveryExperienceKind.FORGOTTEN_GEMS,
                    title = "Rediscover",
                    subtitle = "$countWord you haven't heard lately",
                    explanation = forgottenGems.explanation,
                    tracks = gemTracks,
                    totalDurationMs = gemTracks.sumOf { it.durationMs },
                    artworkKeys = gemTracks.map { it.artworkKey }.filter { it.isNotBlank() }.distinct().take(3)
                )
            }
        }

        // 3. Local Radio (Stage D when >= 3 tracks)
        if (stage >= PersonalizationStage.STAGE_D_MATURE_HISTORY &&
            DiscoveryExperienceKind.LOCAL_RADIO.typeKey !in disabled &&
            eligibleTracks.size >= 3
        ) {
            val seedTrack = eligibleTracks.filter { it.isFavorite || it.playCount > 0 }
                .sortedByDescending { it.playCount + if (it.isFavorite) 4 else 0 }
                .let { pool -> pool.getOrNull(abs(refreshSeed) % pool.size.coerceAtLeast(1)) ?: eligibleTracks.first() }
            val radio = generateLocalRadio(
                allTracks = eligibleTracks,
                playlists = emptyList(),
                config = LocalRadioConfig(
                    seedType = LocalRadioSeedType.TRACK,
                    seedValue = seedTrack.id,
                    seedLabel = seedTrack.title
                ),
                settings = settings,
                refreshSeed = refreshSeed
            )
            if (radio.tracks.size >= 2) {
                candidates += HomeDiscoveryCard(
                    id = "card_local_radio_${seedTrack.id}",
                    kind = DiscoveryExperienceKind.LOCAL_RADIO,
                    title = "${seedTrack.artist} Radio",
                    subtitle = "${radio.tracks.size} songs",
                    explanation = radio.summaryExplanation,
                    tracks = radio.tracks,
                    totalDurationMs = radio.totalDurationMs,
                    artworkKeys = radio.tracks.map { it.artworkKey }.filter { it.isNotBlank() }.distinct().take(3)
                )
            }
        }

        // 4. Time Capsule (Stage D only when real historical data exists)
        if (timeCapsule != null && DiscoveryExperienceKind.TIME_CAPSULE.typeKey !in disabled) {
            val countWord = if (timeCapsule.tracks.size == 1) "1 song" else "${timeCapsule.tracks.size} songs"
            val playsWord = if (timeCapsule.playEventCount == 1) "1 play" else "${timeCapsule.playEventCount} plays"
            candidates += HomeDiscoveryCard(
                id = "card_time_capsule",
                kind = DiscoveryExperienceKind.TIME_CAPSULE,
                title = timeCapsule.periodLabel,
                subtitle = "$countWord from ${timeCapsule.historicalDateLabel}",
                explanation = "$playsWord on ${timeCapsule.historicalDateLabel}.",
                tracks = timeCapsule.tracks,
                totalDurationMs = timeCapsule.tracks.sumOf { it.durationMs },
                artworkKeys = timeCapsule.tracks.map { it.artworkKey }.filter { it.isNotBlank() }.distinct().take(3)
            )
        }

        // 5. Session Builder entry card (Stage D)
        if (stage >= PersonalizationStage.STAGE_D_MATURE_HISTORY &&
            DiscoveryExperienceKind.SESSION_BUILDER.typeKey !in disabled &&
            eligibleTracks.size >= 3
        ) {
            val preview = generateSession(
                allTracks = eligibleTracks,
                playlists = emptyList(),
                config = SessionBuilderConfig(targetMinutes = 30),
                settings = settings,
                refreshSeed = refreshSeed,
                nowMs = nowMs
            )
            candidates += HomeDiscoveryCard(
                id = "card_session_builder",
                kind = DiscoveryExperienceKind.SESSION_BUILDER,
                title = "Session Builder",
                subtitle = "15–60 min • Custom mix",
                explanation = preview.explanation,
                tracks = preview.tracks,
                totalDurationMs = preview.actualDurationMs,
                artworkKeys = preview.tracks.map { it.artworkKey }.filter { it.isNotBlank() }.distinct().take(3),
                isActionableOnly = true
            )
        }

        // Cap visible discovery cards at 3 to keep Home calm & focused
        return candidates.filterNot { it.id in dismissed }.take(3)
    }

    fun searchLocalLibrary(
        query: String,
        tracks: List<TrackEntity>,
        albums: List<AlbumSummary>,
        artists: List<ArtistSummary>,
        genres: List<GenreSummary>,
        playlists: List<PlaylistWithItems>,
        smartPlaylists: List<SmartPlaylistResolved>
    ): LocalSearchResults {
        val q = query.trim()
        if (q.isEmpty()) return LocalSearchResults()
        return LocalSearchResults(
            query = q,
            tracks = tracks.filter {
                it.title.contains(q, true) || it.artist.contains(q, true) ||
                    it.album.contains(q, true) || it.genre.contains(q, true)
            }.take(25),
            albums = albums.filter {
                it.name.contains(q, true) || it.artist.contains(q, true)
            }.take(12),
            artists = artists.filter { it.name.contains(q, true) }.take(12),
            genres = genres.filter { it.name.contains(q, true) }.take(10),
            playlists = playlists.filter { it.playlist.name.contains(q, true) }.take(10),
            smartPlaylists = smartPlaylists.filter { it.definition.name.contains(q, true) }.take(8)
        )
    }

    private fun diversifyArtists(tracks: List<TrackEntity>): List<TrackEntity> {
        if (tracks.size <= 2) return tracks
        val remaining = tracks.toMutableList()
        val result = mutableListOf<TrackEntity>()
        var lastArtist = ""
        while (remaining.isNotEmpty()) {
            val idx = remaining.indexOfFirst { !it.artist.equals(lastArtist, ignoreCase = true) }
            val picked = if (idx >= 0) remaining.removeAt(idx) else remaining.removeAt(0)
            result.add(picked)
            lastArtist = picked.artist
        }
        return result
    }
}
