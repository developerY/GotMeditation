package com.example.data

import android.content.Context
import com.example.data.local.FavoriteExerciseEntity
import com.example.data.local.SavedSoundMixEntity
import com.example.data.local.SessionRecordEntity
import com.example.data.local.ZenDatabase
import com.example.data.local.ZenPreferences
import com.example.data.local.ZenPreferencesRepository
import com.example.data.model.SoundscapeId
import kotlinx.coroutines.flow.Flow

class ZenRepository(context: Context) {

    private val database = ZenDatabase.getInstance(context)
    private val dao = database.zenDao()
    private val prefsRepo = ZenPreferencesRepository(context)

    val recentSessions: Flow<List<SessionRecordEntity>> = dao.observeRecentSessions()
    val totalMinutes: Flow<Int> = dao.observeTotalMinutes()
    val totalSessionsCount: Flow<Int> = dao.observeTotalSessionsCount()
    val thisWeekCount: Flow<Int> = dao.observeThisWeekCount()
    val favoriteExercises: Flow<List<FavoriteExerciseEntity>> = dao.observeFavoriteExercises()
    val savedSoundMixes: Flow<List<SavedSoundMixEntity>> = dao.observeSavedMixes()
    val preferences: Flow<ZenPreferences> = prefsRepo.preferencesFlow

    suspend fun logCompletedSession(
        title: String,
        categoryLabel: String,
        durationMinutes: Int
    ) {
        val safeMinutes = durationMinutes.coerceAtLeast(1)
        dao.insertSession(
            SessionRecordEntity(
                title = title,
                subtitle = "Just now · $categoryLabel",
                durationMinutes = safeMinutes,
                timestampMillis = System.currentTimeMillis(),
                isThisWeek = true
            )
        )
    }

    suspend fun toggleFavoriteExercise(
        id: String,
        title: String,
        iconType: String,
        currentlyFavorite: Boolean
    ) {
        if (currentlyFavorite) {
            dao.deleteFavoriteExercise(id)
        } else {
            dao.insertFavoriteExercise(
                FavoriteExerciseEntity(
                    id = id,
                    title = title,
                    iconType = iconType
                )
            )
        }
    }

    suspend fun saveOrRemoveMix(activeSounds: List<SoundscapeId>, alreadySaved: Boolean) {
        if (activeSounds.isEmpty()) return
        val sorted = activeSounds.sortedBy { it.ordinal }
        val key = sorted.joinToString("|") { it.name }
        if (alreadySaved) {
            dao.deleteSavedMix(key)
        } else {
            dao.insertSavedMix(
                SavedSoundMixEntity(
                    mixKey = key,
                    displayTitle = activeSounds.joinToString(" + ") { it.label },
                    soundIdsCsv = activeSounds.joinToString(",") { it.name }
                )
            )
        }
    }

    suspend fun setDailyReminder(enabled: Boolean) = prefsRepo.setDailyReminder(enabled)
    suspend fun setWeeklyGoalTarget(target: Int) = prefsRepo.setWeeklyGoalTarget(target)
    suspend fun setQuietStartingBell(enabled: Boolean) = prefsRepo.setQuietStartingBell(enabled)
    suspend fun setQuietEndingBell(enabled: Boolean) = prefsRepo.setQuietEndingBell(enabled)
    suspend fun setQuietBackgroundSound(sound: String) = prefsRepo.setQuietBackgroundSound(sound)
    suspend fun setQuietSilentMode(enabled: Boolean) = prefsRepo.setQuietSilentMode(enabled)
    suspend fun setQuietScreenDimming(enabled: Boolean) = prefsRepo.setQuietScreenDimming(enabled)
    suspend fun setBreathingAudioEnabled(enabled: Boolean) = prefsRepo.setBreathingAudioEnabled(enabled)
}
