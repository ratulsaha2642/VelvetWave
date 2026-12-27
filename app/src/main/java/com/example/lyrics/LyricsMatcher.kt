package com.example.lyrics

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object LyricsMatcher {

    private val FEAT_SUFFIX_REGEX = Regex(
        """\s*[\(\[]?\s*(?:feat\.?|ft\.?|featuring|with)\s+[^\)\]]+[\)\]]?""",
        RegexOption.IGNORE_CASE
    )
    private val GENERIC_NOISE_REGEX = Regex(
        """\s*[\(\[](?:official\s+(?:music\s+)?(?:video|audio|visualizer)|lyric(?:s)?\s+video|hq|hd|explicit|clean|album\s+version|single\s+version|bonus\s+track)[\)\]]""",
        RegexOption.IGNORE_CASE
    )
    private val REMASTER_REGEX = Regex(
        """\s*(?:-\s*)?[\(\[]?(?:\d{4}\s+)?remaster(?:ed)?(?:\s+\d{4})?[\)\]]?""",
        RegexOption.IGNORE_CASE
    )
    private val VERSION_KEYWORDS = listOf(
        "remix",
        "live",
        "acoustic",
        "instrumental",
        "karaoke",
        "demo",
        "sped up",
        "slowed",
        "nightcore",
        "cover",
        "extended",
        "radio edit",
        "unplugged",
        "piano version",
        "orchestral",
        "vip",
        "dub"
    )
    private val ARTIST_SPLIT_REGEX = Regex(
        """\s*(?:,|;|&|/|\bfeat\.?\b|\bft\.?\b|\bfeaturing\b|\bwith\b|\bx\b)\s*""",
        RegexOption.IGNORE_CASE
    )
    private val COMBINING_MARKS_REGEX = Regex("""\p{Mn}+""")
    private val NON_ALNUM_KEEP_UNICODE = Regex("""[^\p{L}\p{N}\s]+""")
    private val WHITESPACE_REGEX = Regex("""\s+""")
    private val TRACK_NUMBER_PREFIX_REGEX = Regex("""^\s*\d{1,3}\s*[-._)]\s*""")

    fun evaluate(
        query: LyricsQuery,
        candidateTitle: String,
        candidateArtist: String,
        candidateAlbum: String = "",
        candidateDurationMs: Long = 0L,
        candidateIsrc: String? = null,
        candidateIsSynced: Boolean = false
    ): LyricsMatchEvaluation {
        // ISRC exact match takes top precedence when available on both sides
        val qIsrc = query.isrc?.trim()?.uppercase(Locale.US)?.takeIf { it.length >= 10 }
        val cIsrc = candidateIsrc?.trim()?.uppercase(Locale.US)?.takeIf { it.length >= 10 }
        if (qIsrc != null && cIsrc != null && qIsrc == cIsrc) {
            val durDiff = if (query.durationMs > 0L && candidateDurationMs > 0L) {
                abs(query.durationMs - candidateDurationMs)
            } else null
            return LyricsMatchEvaluation(
                confidence = LyricsMatchConfidence.EXACT,
                score = 1.0,
                reason = "Exact ISRC identifier match",
                durationDiffMs = durDiff,
                versionMismatch = false
            )
        }

        val cleanQueryTitle = cleanTitleForMatching(query.title)
        val cleanCandTitle = cleanTitleForMatching(candidateTitle)
        val titleScore = similarity(cleanQueryTitle, cleanCandTitle)

        val queryArtists = extractArtistTokens(query.artist)
        val candArtists = extractArtistTokens(candidateArtist)
        val artistScore = computeArtistSimilarity(queryArtists, candArtists)

        val versionMismatch = hasVersionMismatch(query.title, candidateTitle)

        val albumScore = if (
            query.album.isNotBlank() &&
            !query.album.equals("Unknown Album", ignoreCase = true) &&
            candidateAlbum.isNotBlank()
        ) {
            similarity(normalizeText(query.album), normalizeText(candidateAlbum))
        } else {
            null
        }

        val durationDiffMs = if (query.durationMs > 0L && candidateDurationMs > 0L) {
            abs(query.durationMs - candidateDurationMs)
        } else {
            null
        }

        var score = (titleScore * 0.56) + (artistScore * 0.34)
        val reasons = mutableListOf<String>()

        if (titleScore >= 0.96) reasons.add("title exact")
        else if (titleScore >= 0.78) reasons.add("title close")
        if (artistScore >= 0.95) reasons.add("artist exact")
        else if (artistScore >= 0.70) reasons.add("artist match")

        // Album confirmation bonus
        if (albumScore != null) {
            if (albumScore >= 0.85) {
                score += 0.08
                reasons.add("album match")
            } else if (albumScore >= 0.55) {
                score += 0.04
            }
        }

        // Duration verification
        if (durationDiffMs != null) {
            when {
                durationDiffMs <= 2_000L -> {
                    score += 0.10
                    reasons.add("duration exact")
                }
                durationDiffMs <= 5_000L -> {
                    score += 0.05
                    reasons.add("duration close")
                }
                durationDiffMs <= 10_000L -> {
                    score -= 0.08
                    reasons.add("duration differs ${durationDiffMs / 1000}s")
                }
                durationDiffMs <= 25_000L -> {
                    score -= 0.20
                    reasons.add("duration mismatch (${durationDiffMs / 1000}s)")
                }
                else -> {
                    score -= 0.35
                    reasons.add("large duration gap (${durationDiffMs / 1000}s)")
                }
            }
        }

        if (versionMismatch) {
            score -= 0.26
            reasons.add("version differs")
        }

        if (candidateIsSynced && score >= 0.70) {
            score += 0.02
        }

        // Guardrails: never let an unrelated artist score high just because title matched
        if (artistScore < 0.35 && queryArtists.isNotEmpty() && candArtists.isNotEmpty()) {
            score = min(score, 0.42)
            reasons.add("artist mismatch")
        }
        if (titleScore < 0.45) {
            score = min(score, 0.40)
        }

        val clamped = score.coerceIn(0.0, 1.0)
        val confidence = when {
            clamped >= 0.90 && !versionMismatch -> LyricsMatchConfidence.EXACT
            clamped >= 0.78 && !versionMismatch -> LyricsMatchConfidence.HIGH
            clamped >= 0.62 -> LyricsMatchConfidence.MEDIUM
            clamped >= 0.45 -> LyricsMatchConfidence.LOW
            else -> LyricsMatchConfidence.NONE
        }

        return LyricsMatchEvaluation(
            confidence = confidence,
            score = clamped,
            reason = if (reasons.isEmpty()) "Partial metadata match" else reasons.joinToString(" • "),
            durationDiffMs = durationDiffMs,
            versionMismatch = versionMismatch
        )
    }

    fun shouldAutoAccept(
        best: LyricsCandidate,
        alternatives: List<LyricsCandidate>
    ): Boolean {
        if (best.confidence == LyricsMatchConfidence.EXACT) return true
        if (best.confidence == LyricsMatchConfidence.HIGH) {
            // If another distinct non-equivalent candidate is virtually tied, ask the user
            val conflicting = alternatives.firstOrNull { other ->
                other.id != best.id &&
                    normalizeText(other.artist) != normalizeText(best.artist) &&
                    abs(other.matchScore - best.matchScore) < 0.04
            }
            return conflicting == null
        }
        return false
    }

    fun cleanTitleForSearch(title: String): String {
        return title
            .replace(GENERIC_NOISE_REGEX, " ")
            .replace(REMASTER_REGEX, " ")
            .replace(FEAT_SUFFIX_REGEX, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
            .ifBlank { title.trim() }
    }

    fun primaryArtistForSearch(artist: String): String {
        if (artist.isBlank() || artist.equals("Unknown Artist", ignoreCase = true)) return ""
        return artist.split(ARTIST_SPLIT_REGEX)
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
    }

    fun cleanTitleForMatching(title: String): String {
        val stripped = title
            .replace(GENERIC_NOISE_REGEX, " ")
            .replace(REMASTER_REGEX, " ")
            .replace(FEAT_SUFFIX_REGEX, " ")
        return normalizeText(stripped)
    }

    fun normalizeText(input: String): String {
        if (input.isBlank()) return ""
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFKD)
        val withoutMarks = COMBINING_MARKS_REGEX.replace(decomposed, "")
        return withoutMarks
            .lowercase(Locale.ROOT)
            .replace("&", " and ")
            .replace("’", "'")
            .replace("‘", "'")
            .replace("'", "")
            .replace(NON_ALNUM_KEEP_UNICODE, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    fun filenameMatchKey(nameWithoutExt: String): String =
        normalizeText(
            nameWithoutExt
                .replace(TRACK_NUMBER_PREFIX_REGEX, "")
                .replace('_', ' ')
        )

    private fun extractArtistTokens(rawArtist: String): List<String> {
        if (rawArtist.isBlank() || rawArtist.equals("Unknown Artist", ignoreCase = true)) return emptyList()
        return rawArtist
            .split(ARTIST_SPLIT_REGEX)
            .map { normalizeText(it) }
            .filter { it.isNotEmpty() && it != "various artists" && it != "unknown artist" }
            .distinct()
    }

    private fun computeArtistSimilarity(queryArtists: List<String>, candArtists: List<String>): Double {
        if (queryArtists.isEmpty() || candArtists.isEmpty()) return 0.5
        val qPrimary = queryArtists.first()
        val cPrimary = candArtists.first()
        val primarySim = similarity(qPrimary, cPrimary)

        val bestPair = queryArtists.maxOf { q ->
            candArtists.maxOf { c -> similarity(q, c) }
        }
        val overlapCount = queryArtists.count { q -> candArtists.any { c -> similarity(q, c) >= 0.85 } }
        val overlapRatio = overlapCount.toDouble() / max(queryArtists.size, 1)

        return maxOf(primarySim, bestPair * 0.92, (primarySim * 0.6) + (overlapRatio * 0.4))
    }

    private fun hasVersionMismatch(queryTitle: String, candidateTitle: String): Boolean {
        val q = normalizeText(queryTitle)
        val c = normalizeText(candidateTitle)
        for (kw in VERSION_KEYWORDS) {
            val inQ = q.contains(kw)
            val inC = c.contains(kw)
            if (inQ != inC) {
                return true
            }
        }
        return false
    }

    fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        val tokenSim = jaccardTokens(a, b)
        val editSim = 1.0 - (levenshtein(a, b).toDouble() / max(a.length, b.length).toDouble())
        return (editSim * 0.55) + (tokenSim * 0.45)
    }

    private fun jaccardTokens(a: String, b: String): Double {
        val ta = a.split(' ').filter { it.isNotEmpty() }.toSet()
        val tb = b.split(' ').filter { it.isNotEmpty() }.toSet()
        if (ta.isEmpty() || tb.isEmpty()) return 0.0
        val intersection = ta.count { it in tb }
        val union = (ta + tb).size
        return if (union == 0) 0.0 else intersection.toDouble() / union.toDouble()
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        // Bound lengths for low-end CPU safety
        val s1 = if (a.length > 96) a.substring(0, 96) else a
        val s2 = if (b.length > 96) b.substring(0, 96) else b
        var prev = IntArray(s2.length + 1) { it }
        var curr = IntArray(s2.length + 1)
        for (i in s1.indices) {
            curr[0] = i + 1
            for (j in s2.indices) {
                val cost = if (s1[i] == s2[j]) 0 else 1
                curr[j + 1] = min(min(curr[j] + 1, prev[j + 1] + 1), prev[j] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[s2.length]
    }
}
