package com.example.lyrics

data class LyricsSyncFrame(
    val activeLineIndex: Int,
    val activeWordIndex: Int,
    val lineProgress: Float,
    val effectivePositionMs: Long
)

/**
 * Lightweight, allocation-minimal synchronization calculator driven exclusively by the
 * actual playback engine position (never independent timers).
 */
object LyricsSyncEngine {

    private const val LEAD_TOLERANCE_MS = 180L

    fun computeFrame(
        lines: List<RichLyricLine>,
        playbackPositionMs: Long,
        globalOffsetMs: Long,
        perTrackOffsetMs: Long = 0L,
        isSynced: Boolean = true
    ): LyricsSyncFrame {
        val effectivePos = (playbackPositionMs + globalOffsetMs + perTrackOffsetMs).coerceAtLeast(0L)
        if (!isSynced || lines.isEmpty()) {
            return LyricsSyncFrame(
                activeLineIndex = -1,
                activeWordIndex = -1,
                lineProgress = 0f,
                effectivePositionMs = effectivePos
            )
        }

        val lineIdx = findActiveLineIndex(lines, effectivePos + LEAD_TOLERANCE_MS)
        if (lineIdx < 0) {
            return LyricsSyncFrame(
                activeLineIndex = -1,
                activeWordIndex = -1,
                lineProgress = 0f,
                effectivePositionMs = effectivePos
            )
        }

        val activeLine = lines[lineIdx]
        val lineDuration = (activeLine.endMs - activeLine.timestampMs).coerceAtLeast(1L)
        val lineProgress = ((effectivePos - activeLine.timestampMs).toFloat() / lineDuration.toFloat())
            .coerceIn(0f, 1f)

        val wordIdx = if (activeLine.words.isEmpty()) {
            -1
        } else {
            findActiveWordIndex(activeLine.words, effectivePos + 80L)
        }

        return LyricsSyncFrame(
            activeLineIndex = lineIdx,
            activeWordIndex = wordIdx,
            lineProgress = lineProgress,
            effectivePositionMs = effectivePos
        )
    }

    /**
     * Binary search for the last line with timestampMs <= targetMs.
     */
    fun findActiveLineIndex(lines: List<RichLyricLine>, targetMs: Long): Int {
        if (lines.isEmpty() || targetMs < lines[0].timestampMs) return -1
        var low = 0
        var high = lines.lastIndex
        var result = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= targetMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    private fun findActiveWordIndex(words: List<LyricWordSpan>, targetMs: Long): Int {
        if (words.isEmpty() || targetMs < words[0].startMs) return -1
        var low = 0
        var high = words.lastIndex
        var result = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (words[mid].startMs <= targetMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }
}
