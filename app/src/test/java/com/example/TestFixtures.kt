package com.example

import com.example.data.local.LyricLineEntity
import com.example.data.local.TrackEntity

object TestFixtures {

    fun sampleTracks(): List<TrackEntity> {
        val now = 1_700_000_000_000L
        return listOf(
            TrackEntity(
                id = "ref_obsidian_96k",
                title = "F#m9 Prism Pad (Reference)",
                artist = "VelvetWave Acoustic Lab",
                albumArtist = "VelvetWave Acoustic Lab",
                album = "Lossless Reference Suite",
                durationMs = 36_000L,
                audioUri = "content://media/external/audio/media/101",
                artworkKey = "",
                codec = "FLAC",
                sampleRateHz = 96_000,
                bitDepth = 24,
                bitrateKbps = 2780,
                genre = "Reference",
                mood = "Ambient",
                bpm = 84,
                releaseYear = 2025,
                trackNumber = 1,
                discNumber = 1,
                composer = "VelvetWave DSP Studio",
                folderPath = "/Music/Hi-Res",
                offlineReady = true,
                isBundled = false,
                addedAt = now - 4000L
            ),
            TrackEntity(
                id = "ref_aurora_48k",
                title = "Dmaj9 Shimmer Harmonic (Reference)",
                artist = "VelvetWave Acoustic Lab",
                albumArtist = "VelvetWave Acoustic Lab",
                album = "Lossless Reference Suite",
                durationMs = 38_000L,
                audioUri = "content://media/external/audio/media/102",
                artworkKey = "",
                codec = "FLAC",
                sampleRateHz = 48_000,
                bitDepth = 24,
                bitrateKbps = 1520,
                genre = "Reference",
                mood = "Spatial",
                bpm = 92,
                releaseYear = 2025,
                trackNumber = 2,
                discNumber = 1,
                composer = "VelvetWave DSP Studio",
                folderPath = "/Music/Hi-Res",
                offlineReady = true,
                isBundled = false,
                addedAt = now - 3000L
            ),
            TrackEntity(
                id = "ref_velvet_48k",
                title = "Ebmaj9 Warm Rhodes (Reference)",
                artist = "VelvetWave Acoustic Lab",
                albumArtist = "VelvetWave Acoustic Lab",
                album = "Lossless Reference Suite",
                durationMs = 36_000L,
                audioUri = "content://media/external/audio/media/103",
                artworkKey = "",
                codec = "FLAC",
                sampleRateHz = 48_000,
                bitDepth = 24,
                bitrateKbps = 1480,
                genre = "Reference",
                mood = "Warm",
                bpm = 78,
                releaseYear = 2025,
                trackNumber = 3,
                discNumber = 1,
                composer = "VelvetWave DSP Studio",
                folderPath = "/Music/Hi-Res",
                offlineReady = true,
                isBundled = false,
                addedAt = now - 2000L
            ),
            TrackEntity(
                id = "ref_analog_44k",
                title = "Am9 Uncompressed PCM (Reference)",
                artist = "VelvetWave Acoustic Lab",
                albumArtist = "VelvetWave Acoustic Lab",
                album = "Lossless Reference Suite",
                durationMs = 24_000L,
                audioUri = "content://media/external/audio/media/104",
                artworkKey = "",
                codec = "WAV",
                sampleRateHz = 44_100,
                bitDepth = 16,
                bitrateKbps = 1411,
                genre = "Reference",
                mood = "Acoustic",
                bpm = 74,
                releaseYear = 2025,
                trackNumber = 4,
                discNumber = 1,
                composer = "VelvetWave DSP Studio",
                folderPath = "/Music/PCM",
                offlineReady = true,
                isBundled = false,
                addedAt = now - 1000L
            )
        )
    }

    fun sampleLyrics(): List<LyricLineEntity> = listOf(
        LyricLineEntity(trackId = "ref_obsidian_96k", timestampMs = 0L, text = "24-bit / 96 kHz F#m9 harmonic sweep", sectionTag = "00:00"),
        LyricLineEntity(trackId = "ref_obsidian_96k", timestampMs = 5_700L, text = "Dmaj9 lower-mid warmth calibration", sectionTag = "00:05"),
        LyricLineEntity(trackId = "ref_obsidian_96k", timestampMs = 11_400L, text = "Emaj9 stereo imaging transition", sectionTag = "00:11"),
        LyricLineEntity(trackId = "ref_obsidian_96k", timestampMs = 17_100L, text = "C#m7 high-frequency shimmer decay", sectionTag = "00:17")
    )
}
