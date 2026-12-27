package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrackEntity::class,
        LyricLineEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        SmartPlaylistEntity::class,
        EqPresetEntity::class,
        ListeningEventEntity::class,
        TrackBookmarkEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class VelvetWaveDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun lyricDao(): LyricDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun smartPlaylistDao(): SmartPlaylistDao
    abstract fun eqPresetDao(): EqPresetDao
    abstract fun listeningEventDao(): ListeningEventDao
    abstract fun trackBookmarkDao(): TrackBookmarkDao

    companion object {
        @Volatile
        private var INSTANCE: VelvetWaveDatabase? = null

        val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tracks ADD COLUMN replayGainTrackDb REAL")
                db.execSQL("ALTER TABLE tracks ADD COLUMN replayGainAlbumDb REAL")
                db.execSQL("ALTER TABLE tracks ADD COLUMN replayGainPeak REAL")
            }
        }

        val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `track_bookmarks` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `trackId` TEXT NOT NULL,
                        `positionMs` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_bookmarks_trackId` ON `track_bookmarks` (`trackId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_bookmarks_trackId_positionMs` ON `track_bookmarks` (`trackId`, `positionMs`)")
            }
        }

        fun getInstance(context: Context): VelvetWaveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VelvetWaveDatabase::class.java,
                    "velvetwave.db"
                )
                    .addMigrations(MIGRATION_5_6, MIGRATION_6_7)
                    .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object SeedCatalog {

    fun initialSmartPlaylists(): List<SmartPlaylistEntity> = listOf(
        SmartPlaylistEntity(
            id = "smart_favorites",
            name = "Favourites",
            description = "Songs you have hearted across your local library",
            ruleType = "FAVORITES_ONLY",
            limitCount = 200,
            isBuiltIn = true
        ),
        SmartPlaylistEntity(
            id = "smart_most_played",
            name = "Most Played",
            description = "Tracks with the highest play count in your library",
            ruleType = "MOST_PLAYED",
            limitCount = 40,
            isBuiltIn = true
        ),
        SmartPlaylistEntity(
            id = "smart_recently_added",
            name = "Recently Added",
            description = "Newest audio files indexed into VelvetWave",
            ruleType = "RECENTLY_ADDED",
            limitCount = 40,
            isBuiltIn = true
        ),
        SmartPlaylistEntity(
            id = "smart_recently_played",
            name = "Recently Played",
            description = "Your latest listening sessions",
            ruleType = "RECENTLY_PLAYED",
            limitCount = 40,
            isBuiltIn = true
        ),
        SmartPlaylistEntity(
            id = "smart_never_played",
            name = "Unheard & Forgotten",
            description = "Tracks waiting for their first spin",
            ruleType = "NEVER_PLAYED",
            limitCount = 40,
            isBuiltIn = true
        ),
        SmartPlaylistEntity(
            id = "smart_top_rated",
            name = "Top Rated (4–5★)",
            description = "Favorites & songs rated 4 stars or higher",
            ruleType = "MIN_RATING",
            minRating = 4,
            limitCount = 50,
            isBuiltIn = true
        ),
        SmartPlaylistEntity(
            id = "smart_lossless_vault",
            name = "Lossless Archive",
            description = "FLAC, WAV, ALAC, and AIFF bit-perfect masters",
            ruleType = "LOSSLESS_ONLY",
            losslessOnly = true,
            limitCount = 100,
            isBuiltIn = true
        )
    )

    fun initialEqPresets(): List<EqPresetEntity> = listOf(
        EqPresetEntity("preset_flat", "Flat", "0,0,0,0,0", 0, 0, 0f, true),
        EqPresetEntity("preset_velvet_warmth", "Warm", "280,150,-40,120,220", 200, 140, 0f, true),
        EqPresetEntity("preset_acoustic", "Acoustic", "240,120,160,260,180", 120, 160, 0f, true),
        EqPresetEntity("preset_classical", "Classical", "300,180,-60,220,320", 80, 220, 0f, true),
        EqPresetEntity("preset_dance", "Dance", "420,260,-80,280,360", 400, 200, -0.5f, true),
        EqPresetEntity("preset_electronic", "Electronic", "460,220,-120,240,420", 450, 260, -0.5f, true),
        EqPresetEntity("preset_hiphop", "Hip-Hop", "520,280,-80,120,240", 540, 140, -1.0f, true),
        EqPresetEntity("preset_jazz", "Jazz", "220,140,-100,200,300", 160, 240, 0f, true),
        EqPresetEntity("preset_pop", "Pop", "-120,180,320,240,-100", 140, 180, 0f, true),
        EqPresetEntity("preset_rock", "Rock", "380,140,-120,220,360", 280, 160, -0.5f, true),
        EqPresetEntity("preset_vocal_clarity", "Vocal", "-140,60,380,460,200", 80, 260, 0f, true),
        EqPresetEntity("preset_sub_bass", "Bass+", "550,320,-100,100,260", 580, 180, -1.0f, true),
        EqPresetEntity("preset_late_night", "Night", "180,120,80,-160,-280", 140, 80, -1.5f, true)
    )
}
