package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zenDataStore: DataStore<Preferences> by preferencesDataStore(name = "gotmind_zen_prefs")

data class ZenPreferences(
    val dailyReminderEnabled: Boolean = true,
    val weeklyGoalTarget: Int = 3,
    val quietStartingBell: Boolean = true,
    val quietEndingBell: Boolean = true,
    val quietBackgroundSound: String = "Gentle Rain",
    val quietSilentMode: Boolean = false,
    val quietScreenDimming: Boolean = true,
    val breathingAudioEnabled: Boolean = true
)

class ZenPreferencesRepository(context: Context) {

    private val dataStore = context.applicationContext.zenDataStore

    private object Keys {
        val DAILY_REMINDER = booleanPreferencesKey("daily_reminder")
        val WEEKLY_GOAL = intPreferencesKey("weekly_goal")
        val QUIET_START_BELL = booleanPreferencesKey("quiet_start_bell")
        val QUIET_END_BELL = booleanPreferencesKey("quiet_end_bell")
        val QUIET_BG_SOUND = stringPreferencesKey("quiet_bg_sound")
        val QUIET_SILENT_MODE = booleanPreferencesKey("quiet_silent_mode")
        val QUIET_SCREEN_DIM = booleanPreferencesKey("quiet_screen_dim")
        val BREATHING_AUDIO = booleanPreferencesKey("breathing_audio")
    }

    val preferencesFlow: Flow<ZenPreferences> = dataStore.data.map { prefs ->
        ZenPreferences(
            dailyReminderEnabled = prefs[Keys.DAILY_REMINDER] ?: true,
            weeklyGoalTarget = prefs[Keys.WEEKLY_GOAL] ?: 3,
            quietStartingBell = prefs[Keys.QUIET_START_BELL] ?: true,
            quietEndingBell = prefs[Keys.QUIET_END_BELL] ?: true,
            quietBackgroundSound = prefs[Keys.QUIET_BG_SOUND] ?: "Gentle Rain",
            quietSilentMode = prefs[Keys.QUIET_SILENT_MODE] ?: false,
            quietScreenDimming = prefs[Keys.QUIET_SCREEN_DIM] ?: true,
            breathingAudioEnabled = prefs[Keys.BREATHING_AUDIO] ?: true
        )
    }

    suspend fun setDailyReminder(enabled: Boolean) {
        dataStore.edit { it[Keys.DAILY_REMINDER] = enabled }
    }

    suspend fun setWeeklyGoalTarget(target: Int) {
        dataStore.edit { it[Keys.WEEKLY_GOAL] = target.coerceIn(1, 7) }
    }

    suspend fun setQuietStartingBell(enabled: Boolean) {
        dataStore.edit { it[Keys.QUIET_START_BELL] = enabled }
    }

    suspend fun setQuietEndingBell(enabled: Boolean) {
        dataStore.edit { it[Keys.QUIET_END_BELL] = enabled }
    }

    suspend fun setQuietBackgroundSound(soundName: String) {
        dataStore.edit { it[Keys.QUIET_BG_SOUND] = soundName }
    }

    suspend fun setQuietSilentMode(enabled: Boolean) {
        dataStore.edit { it[Keys.QUIET_SILENT_MODE] = enabled }
    }

    suspend fun setQuietScreenDimming(enabled: Boolean) {
        dataStore.edit { it[Keys.QUIET_SCREEN_DIM] = enabled }
    }

    suspend fun setBreathingAudioEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BREATHING_AUDIO] = enabled }
    }
}
