package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ZenAudioEngine
import com.example.data.ZenCatalog
import com.example.data.ZenRepository
import com.example.data.local.FavoriteExerciseEntity
import com.example.data.local.SavedSoundMixEntity
import com.example.data.local.SessionRecordEntity
import com.example.data.local.ZenPreferences
import com.example.data.model.BreathingTechniqueId
import com.example.data.model.GotMindMode
import com.example.data.model.MeditationSession
import com.example.data.model.SoundscapeId
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class BreathPhase(val label: String) {
    INHALE("Inhale"),
    HOLD_IN("Hold"),
    EXHALE("Exhale"),
    HOLD_OUT("Hold"),
    IDLE("Natural breath")
}

data class BreathingUiState(
    val technique: BreathingTechniqueId = BreathingTechniqueId.RELAXING,
    val customInhaleSec: Int = 4,
    val customExhaleSec: Int = 6,
    val durationMinutes: Int = 3,
    val remainingSeconds: Int = 165, // 02:45 matching Stitch visual initial state
    val isRunning: Boolean = false,
    val phase: BreathPhase = BreathPhase.INHALE,
    val phaseProgress: Float = 0f,
    val sessionCompletedMessage: String? = null
) {
    val inhaleSec: Int
        get() = if (technique == BreathingTechniqueId.CUSTOM) customInhaleSec else technique.defaultInhaleSec

    val holdInSec: Int
        get() = if (technique == BreathingTechniqueId.CUSTOM) 0 else technique.holdAfterInhaleSec

    val exhaleSec: Int
        get() = if (technique == BreathingTechniqueId.CUSTOM) customExhaleSec else technique.defaultExhaleSec

    val holdOutSec: Int
        get() = if (technique == BreathingTechniqueId.CUSTOM) 0 else technique.holdAfterExhaleSec

    val paceCaption: String
        get() = when (technique) {
            BreathingTechniqueId.CUSTOM -> "${customInhaleSec}s in · ${customExhaleSec}s out · Custom pace"
            else -> technique.paceSummary
        }
}

data class MeditationPlayerState(
    val currentSession: MeditationSession = ZenCatalog.meditationCategories.first().sessions.first(),
    val isPlaying: Boolean = false,
    val remainingSeconds: Int = ZenCatalog.meditationCategories.first().sessions.first().durationMinutes * 60,
    val currentStepIndex: Int = 0
)

data class SoundscapesUiState(
    val activeSounds: List<SoundscapeId> = listOf(SoundscapeId.OCEAN_WAVES, SoundscapeId.GENTLE_RAINFALL),
    val isPlaying: Boolean = false,
    val showFavoritesOnly: Boolean = false,
    val sleepTimerMinutes: Int? = null
) {
    val mixSummary: String
        get() = if (activeSounds.isEmpty()) {
            "Select a sound above"
        } else {
            activeSounds.joinToString(" + ") { it.label }
        }
}

data class QuietTimeUiState(
    val selectedMinutes: Int = 15,
    val remainingSeconds: Int = 15 * 60,
    val isRunning: Boolean = false,
    val completedBannerVisible: Boolean = false
)

data class MindfulnessUiState(
    val selectedExerciseId: String = "54321",
    val currentStepIndex: Int = 0,
    val completedToastMessage: String? = null
)

data class ProgressUiState(
    val totalMinutes: Int = 145,
    val totalSessions: Int = 18,
    val thisWeekSessions: Int = 2,
    val weeklyGoalTarget: Int = 3,
    val dailyReminderEnabled: Boolean = true,
    val favoriteExercises: List<FavoriteExerciseEntity> = emptyList(),
    val recentSessions: List<SessionRecordEntity> = emptyList()
)

class ZenViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ZenRepository(application)
    private val audioEngine = ZenAudioEngine()

    private val _mode = MutableStateFlow(GotMindMode.ZEN)
    val mode: StateFlow<GotMindMode> = _mode

    private val _mindIntention = MutableStateFlow("")
    val mindIntention: StateFlow<String> = _mindIntention

    private val _mindPromptIndex = MutableStateFlow(0)
    val mindPromptIndex: StateFlow<Int> = _mindPromptIndex

    private val _breathingState = MutableStateFlow(BreathingUiState())
    val breathingState: StateFlow<BreathingUiState> = _breathingState

    private val _meditationState = MutableStateFlow(MeditationPlayerState())
    val meditationState: StateFlow<MeditationPlayerState> = _meditationState

    private val _soundscapesState = MutableStateFlow(SoundscapesUiState())
    val soundscapesState: StateFlow<SoundscapesUiState> = _soundscapesState

    private val _quietTimeState = MutableStateFlow(QuietTimeUiState())
    val quietTimeState: StateFlow<QuietTimeUiState> = _quietTimeState

    private val _mindfulnessState = MutableStateFlow(MindfulnessUiState())
    val mindfulnessState: StateFlow<MindfulnessUiState> = _mindfulnessState

    val preferences: StateFlow<ZenPreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ZenPreferences())

    val savedSoundMixes: StateFlow<List<SavedSoundMixEntity>> = repository.savedSoundMixes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val progressState: StateFlow<ProgressUiState> = combine(
        repository.totalMinutes,
        repository.totalSessionsCount,
        repository.thisWeekCount,
        repository.preferences,
        repository.favoriteExercises,
        repository.recentSessions
    ) { values ->
        val totalMin = values[0] as Int
        val totalSess = values[1] as Int
        val weekSess = values[2] as Int
        val prefs = values[3] as ZenPreferences
        @Suppress("UNCHECKED_CAST")
        val favs = values[4] as List<FavoriteExerciseEntity>
        @Suppress("UNCHECKED_CAST")
        val recent = values[5] as List<SessionRecordEntity>

        ProgressUiState(
            totalMinutes = totalMin,
            totalSessions = totalSess,
            thisWeekSessions = weekSess,
            weeklyGoalTarget = prefs.weeklyGoalTarget,
            dailyReminderEnabled = prefs.dailyReminderEnabled,
            favoriteExercises = favs,
            recentSessions = recent
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProgressUiState())

    private var breathingJob: Job? = null
    private var meditationJob: Job? = null
    private var quietTimeJob: Job? = null

    fun setMode(newMode: GotMindMode) {
        _mode.value = newMode
    }

    fun updateMindIntention(text: String) {
        _mindIntention.value = text
    }

    fun cycleMindPrompt() {
        _mindPromptIndex.update { (it + 1) % ZenCatalog.mindModePrompts.size }
    }

    fun saveMindReflection() {
        val text = _mindIntention.value.trim()
        if (text.isNotEmpty()) {
            val prompt = ZenCatalog.mindModePrompts[_mindPromptIndex.value]
            viewModelScope.launch {
                repository.logCompletedSession(
                    title = prompt.title,
                    categoryLabel = "Mind Check-In",
                    durationMinutes = 2
                )
            }
            _mindIntention.value = ""
        }
    }

    // --- Breathing ---

    fun startQuickBreathReset() {
        _breathingState.value = BreathingUiState(
            technique = BreathingTechniqueId.RELAXING,
            durationMinutes = 1,
            remainingSeconds = 60,
            isRunning = true,
            phase = BreathPhase.INHALE,
            phaseProgress = 0f
        )
        runBreathingLoop()
    }

    fun selectBreathingTechnique(technique: BreathingTechniqueId) {
        val current = _breathingState.value
        _breathingState.value = current.copy(
            technique = technique,
            phase = BreathPhase.INHALE,
            phaseProgress = 0f,
            sessionCompletedMessage = null
        )
        if (current.isRunning) {
            runBreathingLoop()
        }
    }

    fun updateCustomBreathing(inhaleSec: Int, exhaleSec: Int) {
        val current = _breathingState.value
        _breathingState.value = current.copy(
            customInhaleSec = inhaleSec.coerceIn(2, 8),
            customExhaleSec = exhaleSec.coerceIn(2, 10)
        )
    }

    fun setBreathingDuration(minutes: Int) {
        breathingJob?.cancel()
        _breathingState.update {
            it.copy(
                durationMinutes = minutes,
                remainingSeconds = minutes * 60,
                isRunning = false,
                phase = BreathPhase.INHALE,
                phaseProgress = 0f,
                sessionCompletedMessage = null
            )
        }
    }

    fun toggleBreathingPause() {
        val current = _breathingState.value
        if (current.isRunning) {
            breathingJob?.cancel()
            _breathingState.value = current.copy(isRunning = false)
        } else {
            val nextRem = if (current.remainingSeconds <= 0) current.durationMinutes * 60 else current.remainingSeconds
            _breathingState.value = current.copy(
                remainingSeconds = nextRem,
                isRunning = true,
                phase = BreathPhase.INHALE,
                sessionCompletedMessage = null
            )
            runBreathingLoop()
        }
    }

    fun stopBreathing() {
        breathingJob?.cancel()
        val state = _breathingState.value
        val elapsedMin = ((state.durationMinutes * 60 - state.remainingSeconds) / 60).coerceAtLeast(0)
        if (elapsedMin >= 1) {
            viewModelScope.launch {
                repository.logCompletedSession(
                    title = "${state.technique.title} Breathing",
                    categoryLabel = "Breathing guide",
                    durationMinutes = elapsedMin
                )
            }
        }
        _breathingState.value = state.copy(
            isRunning = false,
            phase = BreathPhase.IDLE,
            phaseProgress = 0f,
            remainingSeconds = state.durationMinutes * 60
        )
    }

    fun toggleBreathingAudio() {
        viewModelScope.launch {
            repository.setBreathingAudioEnabled(!preferences.value.breathingAudioEnabled)
        }
    }

    private fun runBreathingLoop() {
        breathingJob?.cancel()
        breathingJob = viewModelScope.launch {
            var tickMs = 0L
            var secAccumulator = 0L
            var lastPhase: BreathPhase? = null

            while (isActive && _breathingState.value.isRunning) {
                val st = _breathingState.value
                val inhMs = st.inhaleSec * 1000L
                val holdInMs = st.holdInSec * 1000L
                val exhMs = st.exhaleSec * 1000L
                val holdOutMs = st.holdOutSec * 1000L
                val cycleMs = (inhMs + holdInMs + exhMs + holdOutMs).coerceAtLeast(1000L)

                val posInCycle = tickMs % cycleMs
                val (phase, progress) = when {
                    posInCycle < inhMs -> BreathPhase.INHALE to (posInCycle.toFloat() / inhMs.toFloat())
                    posInCycle < inhMs + holdInMs -> BreathPhase.HOLD_IN to 1f
                    posInCycle < inhMs + holdInMs + exhMs -> {
                        val exhPos = posInCycle - inhMs - holdInMs
                        BreathPhase.EXHALE to (1f - (exhPos.toFloat() / exhMs.toFloat()))
                    }
                    else -> BreathPhase.HOLD_OUT to 0f
                }

                if (phase != lastPhase) {
                    if (preferences.value.breathingAudioEnabled && (phase == BreathPhase.INHALE || phase == BreathPhase.EXHALE)) {
                        audioEngine.playBreathCue(isInhale = phase == BreathPhase.INHALE)
                    }
                    lastPhase = phase
                }

                var remSec = st.remainingSeconds
                if (secAccumulator >= 1000L) {
                    secAccumulator -= 1000L
                    remSec = (remSec - 1).coerceAtLeast(0)
                }

                if (remSec <= 0) {
                    _breathingState.value = st.copy(
                        remainingSeconds = 0,
                        isRunning = false,
                        phase = BreathPhase.IDLE,
                        phaseProgress = 0f,
                        sessionCompletedMessage = "Completed ${st.durationMinutes} min ${st.technique.title} breathing"
                    )
                    if (preferences.value.breathingAudioEnabled) {
                        audioEngine.playSingingBowlBell()
                    }
                    repository.logCompletedSession(
                        title = "${st.technique.title} Breathing",
                        categoryLabel = "Breathing guide",
                        durationMinutes = st.durationMinutes
                    )
                    break
                } else {
                    _breathingState.value = st.copy(
                        remainingSeconds = remSec,
                        phase = phase,
                        phaseProgress = progress
                    )
                }

                delay(50L)
                tickMs += 50L
                secAccumulator += 50L
            }
        }
    }

    // --- Guided Meditation ---

    fun selectMeditationSession(session: MeditationSession, autoPlay: Boolean = true) {
        meditationJob?.cancel()
        // Pause soundscape mix if switching into meditation pad
        if (autoPlay && _soundscapesState.value.isPlaying) {
            _soundscapesState.update { it.copy(isPlaying = false) }
        }
        _meditationState.value = MeditationPlayerState(
            currentSession = session,
            isPlaying = autoPlay,
            remainingSeconds = session.durationMinutes * 60,
            currentStepIndex = 0
        )
        syncAmbientAudio()
        if (autoPlay) {
            audioEngine.playSingingBowlBell()
            runMeditationLoop()
        }
    }

    fun toggleMeditationPlay() {
        val current = _meditationState.value
        val nextPlaying = !current.isPlaying
        if (nextPlaying && _soundscapesState.value.isPlaying) {
            _soundscapesState.update { it.copy(isPlaying = false) }
        }
        val nextRem = if (nextPlaying && current.remainingSeconds <= 0) {
            current.currentSession.durationMinutes * 60
        } else {
            current.remainingSeconds
        }
        _meditationState.value = current.copy(isPlaying = nextPlaying, remainingSeconds = nextRem)
        syncAmbientAudio()
        if (nextPlaying) {
            runMeditationLoop()
        } else {
            meditationJob?.cancel()
        }
    }

    fun completeCurrentMeditationNow() {
        meditationJob?.cancel()
        val current = _meditationState.value
        val session = current.currentSession
        _meditationState.value = current.copy(
            isPlaying = false,
            remainingSeconds = session.durationMinutes * 60,
            currentStepIndex = 0
        )
        syncAmbientAudio()
        audioEngine.playSingingBowlBell()
        viewModelScope.launch {
            repository.logCompletedSession(
                title = session.title,
                categoryLabel = session.categoryName,
                durationMinutes = session.durationMinutes
            )
        }
    }

    private fun runMeditationLoop() {
        meditationJob?.cancel()
        meditationJob = viewModelScope.launch {
            while (isActive && _meditationState.value.isPlaying) {
                delay(1000L)
                val st = _meditationState.value
                if (!st.isPlaying) break
                val nextRem = (st.remainingSeconds - 1).coerceAtLeast(0)
                val totalSec = (st.currentSession.durationMinutes * 60).coerceAtLeast(1)
                val elapsed = totalSec - nextRem
                val stepCount = st.currentSession.guidanceSteps.size.coerceAtLeast(1)
                val stepIdx = ((elapsed.toFloat() / totalSec.toFloat()) * stepCount)
                    .toInt()
                    .coerceIn(0, stepCount - 1)

                if (nextRem <= 0) {
                    _meditationState.value = st.copy(
                        isPlaying = false,
                        remainingSeconds = st.currentSession.durationMinutes * 60,
                        currentStepIndex = 0
                    )
                    syncAmbientAudio()
                    audioEngine.playSingingBowlBell()
                    repository.logCompletedSession(
                        title = st.currentSession.title,
                        categoryLabel = st.currentSession.categoryName,
                        durationMinutes = st.currentSession.durationMinutes
                    )
                    break
                } else {
                    _meditationState.value = st.copy(
                        remainingSeconds = nextRem,
                        currentStepIndex = stepIdx
                    )
                }
            }
        }
    }

    // --- Soundscapes ---

    fun toggleSoundscape(id: SoundscapeId) {
        _soundscapesState.update { state ->
            val updated = if (id in state.activeSounds) {
                state.activeSounds - id
            } else {
                state.activeSounds + id
            }
            val shouldPlay = if (updated.isEmpty()) false else true
            state.copy(activeSounds = updated, isPlaying = shouldPlay)
        }
        if (_meditationState.value.isPlaying && _soundscapesState.value.isPlaying) {
            meditationJob?.cancel()
            _meditationState.update { it.copy(isPlaying = false) }
        }
        syncAmbientAudio()
    }

    fun toggleSoundMixPlay() {
        val current = _soundscapesState.value
        if (current.activeSounds.isEmpty()) return
        val nextPlaying = !current.isPlaying
        if (nextPlaying && _meditationState.value.isPlaying) {
            meditationJob?.cancel()
            _meditationState.update { it.copy(isPlaying = false) }
        }
        _soundscapesState.value = current.copy(isPlaying = nextPlaying)
        syncAmbientAudio()
    }

    fun toggleSaveCurrentMix() {
        val active = _soundscapesState.value.activeSounds
        if (active.isEmpty()) return
        val key = active.sortedBy { it.ordinal }.joinToString("|") { it.name }
        val alreadySaved = savedSoundMixes.value.any { it.mixKey == key }
        viewModelScope.launch {
            repository.saveOrRemoveMix(active, alreadySaved)
        }
    }

    fun loadSavedMix(mix: SavedSoundMixEntity) {
        val parsed = mix.soundIdsCsv
            .split(",")
            .mapNotNull { name -> runCatching { SoundscapeId.valueOf(name) }.getOrNull() }
        if (parsed.isNotEmpty()) {
            _soundscapesState.update {
                it.copy(activeSounds = parsed, isPlaying = true, showFavoritesOnly = false)
            }
            syncAmbientAudio()
        }
    }

    fun toggleShowFavoritesOnly() {
        _soundscapesState.update { it.copy(showFavoritesOnly = !it.showFavoritesOnly) }
    }

    // --- Quiet Time ---

    fun pickQuietMinutes(minutes: Int) {
        quietTimeJob?.cancel()
        _quietTimeState.value = QuietTimeUiState(
            selectedMinutes = minutes,
            remainingSeconds = minutes * 60,
            isRunning = false,
            completedBannerVisible = false
        )
        syncAmbientAudio()
    }

    fun toggleQuietTimer() {
        val current = _quietTimeState.value
        val prefs = preferences.value
        if (current.isRunning) {
            quietTimeJob?.cancel()
            _quietTimeState.value = current.copy(isRunning = false)
            syncAmbientAudio()
        } else {
            val startRem = if (current.remainingSeconds <= 0) current.selectedMinutes * 60 else current.remainingSeconds
            if (prefs.quietStartingBell && !prefs.quietSilentMode) {
                audioEngine.playSingingBowlBell()
            }
            _quietTimeState.value = current.copy(
                remainingSeconds = startRem,
                isRunning = true,
                completedBannerVisible = false
            )
            syncAmbientAudio()
            runQuietTimeLoop()
        }
    }

    fun resetQuietTimer() {
        quietTimeJob?.cancel()
        _quietTimeState.update {
            it.copy(
                remainingSeconds = it.selectedMinutes * 60,
                isRunning = false,
                completedBannerVisible = false
            )
        }
        syncAmbientAudio()
    }

    fun setQuietStartingBell(enabled: Boolean) = viewModelScope.launch { repository.setQuietStartingBell(enabled) }
    fun setQuietEndingBell(enabled: Boolean) = viewModelScope.launch { repository.setQuietEndingBell(enabled) }
    fun setQuietSilentMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setQuietSilentMode(enabled)
            syncAmbientAudio()
        }
    }
    fun setQuietScreenDimming(enabled: Boolean) = viewModelScope.launch { repository.setQuietScreenDimming(enabled) }
    fun cycleQuietBackgroundSound() {
        val current = preferences.value.quietBackgroundSound
        val list = ZenCatalog.quietBackgroundSounds
        val next = list[(list.indexOf(current) + 1).mod(list.size)]
        viewModelScope.launch {
            repository.setQuietBackgroundSound(next)
            syncAmbientAudio()
        }
    }

    private fun runQuietTimeLoop() {
        quietTimeJob?.cancel()
        quietTimeJob = viewModelScope.launch {
            while (isActive && _quietTimeState.value.isRunning) {
                delay(1000L)
                val st = _quietTimeState.value
                if (!st.isRunning) break
                val nextRem = (st.remainingSeconds - 1).coerceAtLeast(0)
                if (nextRem <= 0) {
                    _quietTimeState.value = st.copy(
                        remainingSeconds = 0,
                        isRunning = false,
                        completedBannerVisible = true
                    )
                    syncAmbientAudio()
                    if (preferences.value.quietEndingBell && !preferences.value.quietSilentMode) {
                        audioEngine.playSingingBowlBell()
                    }
                    repository.logCompletedSession(
                        title = "Quiet Time",
                        categoryLabel = "Open timer",
                        durationMinutes = st.selectedMinutes
                    )
                    break
                } else {
                    _quietTimeState.value = st.copy(remainingSeconds = nextRem)
                }
            }
        }
    }

    // --- Mindfulness Exercises ---

    fun selectMindfulnessExercise(exerciseId: String) {
        _mindfulnessState.value = MindfulnessUiState(
            selectedExerciseId = exerciseId,
            currentStepIndex = 0,
            completedToastMessage = null
        )
    }

    fun nextMindfulnessStep() {
        val st = _mindfulnessState.value
        val exercise = ZenCatalog.mindfulnessExercises.find { it.id == st.selectedExerciseId }
            ?: ZenCatalog.mindfulnessExercises.first()
        val total = exercise.steps.size
        if (st.currentStepIndex >= total - 1) {
            viewModelScope.launch {
                repository.logCompletedSession(
                    title = exercise.name,
                    categoryLabel = "Mindfulness Exercise",
                    durationMinutes = 3
                )
            }
            _mindfulnessState.value = st.copy(
                currentStepIndex = 0,
                completedToastMessage = "Completed ${exercise.name} · Added to Zen Journey"
            )
        } else {
            _mindfulnessState.value = st.copy(
                currentStepIndex = st.currentStepIndex + 1,
                completedToastMessage = null
            )
        }
    }

    fun prevMindfulnessStep() {
        val st = _mindfulnessState.value
        val exercise = ZenCatalog.mindfulnessExercises.find { it.id == st.selectedExerciseId }
            ?: ZenCatalog.mindfulnessExercises.first()
        val total = exercise.steps.size
        val nextIndex = (st.currentStepIndex - 1 + total) % total
        _mindfulnessState.value = st.copy(
            currentStepIndex = nextIndex,
            completedToastMessage = null
        )
    }

    // --- Progress & Favorites ---

    fun toggleDailyReminder(enabled: Boolean) {
        viewModelScope.launch { repository.setDailyReminder(enabled) }
    }

    fun cycleWeeklyGoalTarget() {
        val current = preferences.value.weeklyGoalTarget
        val next = when (current) {
            3 -> 5
            5 -> 7
            else -> 3
        }
        viewModelScope.launch { repository.setWeeklyGoalTarget(next) }
    }

    fun toggleFavoriteExercise(id: String, title: String, iconType: String) {
        val isFav = progressState.value.favoriteExercises.any { it.id == id }
        viewModelScope.launch {
            repository.toggleFavoriteExercise(id, title, iconType, isFav)
        }
    }

    private fun syncAmbientAudio() {
        val quiet = _quietTimeState.value
        val prefs = preferences.value
        val quietSound: Set<SoundscapeId> = if (quiet.isRunning && !prefs.quietSilentMode) {
            when (prefs.quietBackgroundSound) {
                "Gentle Rain" -> setOf(SoundscapeId.GENTLE_RAINFALL)
                "Ocean Waves" -> setOf(SoundscapeId.OCEAN_WAVES)
                "Forest" -> setOf(SoundscapeId.FOREST)
                "Water Stream" -> setOf(SoundscapeId.WATER_STREAM)
                "Night Ambience" -> setOf(SoundscapeId.NIGHT_AMBIENCE)
                else -> emptySet()
            }
        } else emptySet()

        val soundscapeSet = if (_soundscapesState.value.isPlaying) {
            _soundscapesState.value.activeSounds.toSet()
        } else emptySet()

        val combinedSounds = quietSound + soundscapeSet
        val medActive = _meditationState.value.isPlaying

        audioEngine.updateAmbientMix(
            sounds = combinedSounds,
            meditationActive = medActive,
            playing = combinedSounds.isNotEmpty() || medActive
        )
    }

    override fun onCleared() {
        super.onCleared()
        breathingJob?.cancel()
        meditationJob?.cancel()
        quietTimeJob?.cancel()
        audioEngine.release()
    }
}

fun formatSecondsMmSs(totalSeconds: Int): String {
    val safe = totalSeconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "%02d:%02d".format(mins, secs)
}
