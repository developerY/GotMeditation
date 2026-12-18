package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

@Entity(tableName = "session_records")
data class SessionRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subtitle: String,
    val durationMinutes: Int,
    val timestampMillis: Long,
    val isThisWeek: Boolean = true
)

@Entity(tableName = "favorite_exercises")
data class FavoriteExerciseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val iconType: String // "meditation", "breathing", "sound"
)

@Entity(tableName = "saved_sound_mixes")
data class SavedSoundMixEntity(
    @PrimaryKey val mixKey: String,
    val displayTitle: String,
    val soundIdsCsv: String,
    val savedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface ZenDao {
    @Query("SELECT * FROM session_records ORDER BY timestampMillis DESC")
    fun observeAllSessions(): Flow<List<SessionRecordEntity>>

    @Query("SELECT * FROM session_records ORDER BY timestampMillis DESC LIMIT 10")
    fun observeRecentSessions(): Flow<List<SessionRecordEntity>>

    @Query("SELECT COALESCE(SUM(durationMinutes), 0) FROM session_records")
    fun observeTotalMinutes(): Flow<Int>

    @Query("SELECT COUNT(*) FROM session_records")
    fun observeTotalSessionsCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM session_records WHERE isThisWeek = 1")
    fun observeThisWeekCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(record: SessionRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSessions(records: List<SessionRecordEntity>)

    @Query("SELECT * FROM favorite_exercises")
    fun observeFavoriteExercises(): Flow<List<FavoriteExerciseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavoriteExercise(favorite: FavoriteExerciseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllFavorites(favorites: List<FavoriteExerciseEntity>)

    @Query("DELETE FROM favorite_exercises WHERE id = :id")
    suspend fun deleteFavoriteExercise(id: String)

    @Query("SELECT * FROM saved_sound_mixes ORDER BY savedAtMillis DESC")
    fun observeSavedMixes(): Flow<List<SavedSoundMixEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedMix(mix: SavedSoundMixEntity)

    @Query("DELETE FROM saved_sound_mixes WHERE mixKey = :mixKey")
    suspend fun deleteSavedMix(mixKey: String)
}

@Database(
    entities = [
        SessionRecordEntity::class,
        FavoriteExerciseEntity::class,
        SavedSoundMixEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ZenDatabase : RoomDatabase() {
    abstract fun zenDao(): ZenDao

    companion object {
        @Volatile
        private var INSTANCE: ZenDatabase? = null

        fun getInstance(context: Context): ZenDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): ZenDatabase {
            return Room.databaseBuilder(
                appContext,
                ZenDatabase::class.java,
                "gotmind_zen.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            val dao = getInstance(appContext).zenDao()
                            dao.insertAllSessions(seedSessions())
                            dao.insertAllFavorites(seedFavorites())
                            dao.insertSavedMix(
                                SavedSoundMixEntity(
                                    mixKey = "OCEAN_WAVES|GENTLE_RAINFALL",
                                    displayTitle = "Ocean Waves + Gentle Rainfall",
                                    soundIdsCsv = "OCEAN_WAVES,GENTLE_RAINFALL"
                                )
                            )
                        }
                    }
                })
                .build()
        }

        private fun seedSessions(): List<SessionRecordEntity> {
            val now = System.currentTimeMillis()
            val dayMs = 86_400_000L
            // 18 historical sessions summing to 145 quiet minutes, with 2 completed this week.
            return listOf(
                SessionRecordEntity(
                    title = "A Moment of Calm",
                    subtitle = "Today · Calm & Relaxation",
                    durationMinutes = 5,
                    timestampMillis = now - 3_600_000L,
                    isThisWeek = true
                ),
                SessionRecordEntity(
                    title = "Quiet Time",
                    subtitle = "Yesterday · Open timer",
                    durationMinutes = 15,
                    timestampMillis = now - dayMs,
                    isThisWeek = true
                ),
                SessionRecordEntity(
                    title = "Relaxing Breathing",
                    subtitle = "Dec 15 · Breathing guide",
                    durationMinutes = 3,
                    timestampMillis = now - 2 * dayMs,
                    isThisWeek = false
                ),
                SessionRecordEntity(title = "Drifting into Rest", subtitle = "Sleep Wind-Down", durationMinutes = 15, timestampMillis = now - 4 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Clear Mental Desk", subtitle = "Focus & Clarity", durationMinutes = 6, timestampMillis = now - 5 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Noticing the Breath", subtitle = "Mindfulness", durationMinutes = 10, timestampMillis = now - 6 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Quiet Appreciation", subtitle = "Gratitude & Positivity", durationMinutes = 5, timestampMillis = now - 7 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Softening the Shoulders", subtitle = "Calm & Relaxation", durationMinutes = 5, timestampMillis = now - 8 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Quiet Time", subtitle = "Open timer", durationMinutes = 15, timestampMillis = now - 9 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Evening Unwind", subtitle = "Calm & Relaxation", durationMinutes = 12, timestampMillis = now - 10 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Slow Breathing", subtitle = "Breathing guide", durationMinutes = 5, timestampMillis = now - 11 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Deep Work Anchor", subtitle = "Focus & Clarity", durationMinutes = 10, timestampMillis = now - 12 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Midday Check-In", subtitle = "Mindfulness", durationMinutes = 5, timestampMillis = now - 13 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Gentle Kindness", subtitle = "Gratitude & Positivity", durationMinutes = 8, timestampMillis = now - 14 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Quiet Night Breath", subtitle = "Sleep Wind-Down", durationMinutes = 8, timestampMillis = now - 15 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Morning Clarity", subtitle = "Focus & Clarity", durationMinutes = 4, timestampMillis = now - 16 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "Equal-length Breathing", subtitle = "Breathing guide", durationMinutes = 4, timestampMillis = now - 17 * dayMs, isThisWeek = false),
                SessionRecordEntity(title = "5-4-3-2-1 Grounding", subtitle = "Mindfulness Exercise", durationMinutes = 10, timestampMillis = now - 18 * dayMs, isThisWeek = false)
            )
        }

        private fun seedFavorites(): List<FavoriteExerciseEntity> = listOf(
            FavoriteExerciseEntity(
                id = "moment_of_calm",
                title = "A Moment of Calm",
                iconType = "meditation"
            ),
            FavoriteExerciseEntity(
                id = "relaxing_breathing",
                title = "Relaxing Breathing",
                iconType = "breathing"
            ),
            FavoriteExerciseEntity(
                id = "ocean_waves",
                title = "Ocean Waves",
                iconType = "sound"
            )
        )
    }
}
