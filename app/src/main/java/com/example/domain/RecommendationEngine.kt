package com.example.domain

import com.example.data.local.ListeningEventEntity
import com.example.data.local.TrackEntity
import com.example.data.model.LibraryStatsSummary
import com.example.data.model.RecommendationMix
import java.util.Calendar
import kotlin.math.exp

object RecommendationEngine {

    fun buildPersonalizedMixes(
        tracks: List<TrackEntity>,
        events: List<ListeningEventEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<RecommendationMix> {
        if (tracks.isEmpty()) return emptyList()

        val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val genreAffinity = mutableMapOf<String, Double>()
        val moodAffinity = mutableMapOf<String, Double>()
        val trackById = tracks.associateBy { it.id }

        for (event in events) {
            val track = trackById[event.trackId] ?: continue
            val weight = when (event.eventType) {
                "PLAY", "COMPLETE" -> 1.2
                "SKIP" -> -0.7
                else -> 0.2
            }
            val hoursAgo = ((nowMs - event.timestamp).coerceAtLeast(0L) / 3_600_000.0)
            val recency = exp(-hoursAgo / 72.0)
            val timeMatchBonus = if (kotlin.math.abs(event.hourOfDay - currentHour) <= 3) 1.3 else 1.0
            val delta = weight * recency * timeMatchBonus
            genreAffinity[track.genre] = (genreAffinity[track.genre] ?: 0.0) + delta
            moodAffinity[track.mood] = (moodAffinity[track.mood] ?: 0.0) + delta
        }

        fun scoreTrack(track: TrackEntity): Double {
            val base = (track.playCount * 1.4) - (track.skipCount * 1.1) +
                (if (track.isFavorite) 3.5 else 0.0) +
                (track.rating * 0.9)
            val gScore = genreAffinity[track.genre] ?: 0.0
            val mScore = moodAffinity[track.mood] ?: 0.0
            val losslessBonus = if (track.isLossless) 0.8 else 0.0
            val timeMoodBonus = when {
                currentHour in 21..23 || currentHour in 0..5 ->
                    if (track.mood.contains("Nocturnal", true) || track.mood.contains("Warm", true) || track.bpm <= 85) 1.8 else 0.0
                currentHour in 6..12 ->
                    if (track.mood.contains("Ethereal", true) || track.mood.contains("Focus", true)) 1.6 else 0.0
                else -> 0.5
            }
            return base + gScore + mScore + losslessBonus + timeMoodBonus
        }

        val rankedForYou = tracks.sortedByDescending { scoreTrack(it) }
        val losslessVault = tracks.filter { it.isLossless }
            .sortedByDescending { it.sampleRateHz + (it.bitDepth * 1000) }
        val calmFocus = tracks.sortedBy { it.bpm }
        val forgottenGems = tracks.filter { it.playCount == 0 }.sortedBy { it.addedAt }

        val timeWindowLabel = when (currentHour) {
            in 5..11 -> "Morning Clarity"
            in 12..17 -> "Afternoon Drift"
            in 18..21 -> "Dusk Resonance"
            else -> "Late Night Velvet"
        }

        return buildList {
            add(
                RecommendationMix(
                    id = "mix_daily_velvet",
                    title = "Daily Velvet Mix",
                    subtitle = "$timeWindowLabel • Tuned on-device from your listening rhythm",
                    moodTag = "Personalized",
                    tracks = rankedForYou
                )
            )
            if (losslessVault.isNotEmpty()) {
                add(
                    RecommendationMix(
                        id = "mix_lossless_vault",
                        title = "Hi-Res Master Vault",
                        subtitle = "24-bit & uncompressed studio masters ready offline",
                        moodTag = "Lossless",
                        tracks = losslessVault
                    )
                )
            }
            add(
                RecommendationMix(
                    id = "mix_deep_focus",
                    title = "Deep Analog Focus",
                    subtitle = "Low-BPM acoustic & ambient textures for minimal distraction",
                    moodTag = "Focus",
                    tracks = calmFocus
                )
            )
            if (forgottenGems.isNotEmpty()) {
                add(
                    RecommendationMix(
                        id = "mix_forgotten_gems",
                        title = "Unheard Archive",
                        subtitle = "Rediscover tracks you haven't played yet",
                        moodTag = "Rediscover",
                        tracks = forgottenGems
                    )
                )
            }
        }
    }

    fun computeLibraryStats(
        tracks: List<TrackEntity>,
        events: List<ListeningEventEntity>
    ): LibraryStatsSummary {
        if (tracks.isEmpty()) return LibraryStatsSummary()

        val albums = tracks.map { it.album to it.effectiveAlbumArtist }.distinct().size
        val artists = tracks.map { it.artist }.distinct().size
        val genres = tracks.map { it.genre }.distinct().size
        val totalDuration = tracks.sumOf { it.durationMs }
        val totalBytes = tracks.sumOf { it.fileSizeBytes }
        val losslessCount = tracks.count { it.isLossless }
        val totalPlays = tracks.sumOf { it.playCount }
        val neverPlayed = tracks.count { it.playCount == 0 }

        val eventDuration = events.filter { it.eventType == "PLAY" }.sumOf { it.durationListenedMs }
        val estimatedListenMs = if (eventDuration > 0L) {
            eventDuration
        } else {
            tracks.sumOf { it.playCount.toLong() * (it.durationMs / 2L) }
        }

        val topTracks = tracks.filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }
            .take(8)

        val topArtists = tracks.groupBy { it.artist }
            .mapValues { (_, list) -> list.sumOf { it.playCount.coerceAtLeast(1) } }
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key to it.value }

        val topGenres = tracks.groupBy { it.genre }
            .mapValues { (_, list) -> list.size }
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key to it.value }

        val forgotten = tracks.filter { it.playCount == 0 }
            .sortedBy { it.addedAt }
            .take(10)

        val duplicates = tracks.groupBy {
            "${it.title.trim().lowercase()}|${it.artist.trim().lowercase()}"
        }.values.filter { it.size > 1 }

        val missingArt = tracks.count { it.artworkKey.isBlank() }

        return LibraryStatsSummary(
            totalTracks = tracks.size,
            totalAlbums = albums,
            totalArtists = artists,
            totalGenres = genres,
            totalDurationMs = totalDuration,
            totalSizeBytes = totalBytes,
            losslessCount = losslessCount,
            totalPlays = totalPlays,
            totalListeningMs = estimatedListenMs,
            neverPlayedCount = neverPlayed,
            topTracks = topTracks,
            topArtists = topArtists,
            topGenres = topGenres,
            forgottenTracks = forgotten,
            duplicateGroups = duplicates,
            missingArtworkCount = missingArt
        )
    }
}
