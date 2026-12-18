package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ZenCatalog
import com.example.ui.components.GotMindAppHeader
import com.example.ui.components.GotMindBottomBar
import com.example.ui.components.MainNavTab
import com.example.ui.screens.BreathingExercisesScreen
import com.example.ui.screens.GuidedMeditationScreen
import com.example.ui.screens.MindfulnessExercisesScreen
import com.example.ui.screens.PersonalZenProgressScreen
import com.example.ui.screens.QuietTimeScreen
import com.example.ui.screens.SoundscapesScreen
import com.example.ui.screens.ZenHomeScreen

private object ZenRoutes {
    const val HOME = "zen_home"
    const val MEDITATE = "guided_meditation"
    const val SOUNDS = "soundscapes"
    const val JOURNEY = "personal_zen_progress"
    const val BREATHING = "breathing_exercises"
    const val QUIET_TIME = "quiet_time"
    const val MINDFULNESS = "mindfulness_exercises"
}

@Composable
fun GotMindApp(
    viewModel: ZenViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ZenRoutes.HOME

    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val mindIntention by viewModel.mindIntention.collectAsStateWithLifecycle()
    val mindPromptIndex by viewModel.mindPromptIndex.collectAsStateWithLifecycle()
    val breathingState by viewModel.breathingState.collectAsStateWithLifecycle()
    val meditationState by viewModel.meditationState.collectAsStateWithLifecycle()
    val soundscapesState by viewModel.soundscapesState.collectAsStateWithLifecycle()
    val savedMixes by viewModel.savedSoundMixes.collectAsStateWithLifecycle()
    val quietTimeState by viewModel.quietTimeState.collectAsStateWithLifecycle()
    val mindfulnessState by viewModel.mindfulnessState.collectAsStateWithLifecycle()
    val progressState by viewModel.progressState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()

    val isMainTab = currentRoute in setOf(
        ZenRoutes.HOME,
        ZenRoutes.MEDITATE,
        ZenRoutes.SOUNDS,
        ZenRoutes.JOURNEY
    )

    val currentTab = when (currentRoute) {
        ZenRoutes.MEDITATE -> MainNavTab.MEDITATE
        ZenRoutes.SOUNDS -> MainNavTab.SOUNDS
        ZenRoutes.JOURNEY -> MainNavTab.JOURNEY
        else -> MainNavTab.HOME
    }

    fun navigateToMainTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (isMainTab) {
                GotMindAppHeader(
                    mode = mode,
                    onModeChange = viewModel::setMode,
                    onProfileClick = { navigateToMainTab(ZenRoutes.JOURNEY) }
                )
            }
        },
        bottomBar = {
            if (isMainTab) {
                GotMindBottomBar(
                    currentTab = currentTab,
                    onTabSelected = { tab -> navigateToMainTab(tab.route) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = ZenRoutes.HOME
            ) {
                composable(ZenRoutes.HOME) {
                    ZenHomeScreen(
                        mode = mode,
                        mindIntention = mindIntention,
                        mindPromptIndex = mindPromptIndex,
                        onMindIntentionChange = viewModel::updateMindIntention,
                        onCycleMindPrompt = viewModel::cycleMindPrompt,
                        onSaveMindReflection = viewModel::saveMindReflection,
                        onQuickBreathReset = {
                            viewModel.startQuickBreathReset()
                            navController.navigate(ZenRoutes.BREATHING)
                        },
                        onBeginMomentOfCalm = {
                            viewModel.selectMeditationSession(ZenCatalog.featuredMeditation, autoPlay = true)
                            navigateToMainTab(ZenRoutes.MEDITATE)
                        },
                        onOpenBreathing = { navController.navigate(ZenRoutes.BREATHING) },
                        onOpenMeditations = { navigateToMainTab(ZenRoutes.MEDITATE) },
                        onOpenSoundscapes = { navigateToMainTab(ZenRoutes.SOUNDS) },
                        onOpenQuietTime = { navController.navigate(ZenRoutes.QUIET_TIME) },
                        onOpenMindfulness = { navController.navigate(ZenRoutes.MINDFULNESS) }
                    )
                }

                composable(ZenRoutes.MEDITATE) {
                    val favoriteIds = progressState.favoriteExercises.map { it.id }.toSet()
                    GuidedMeditationScreen(
                        playerState = meditationState,
                        favoriteIds = favoriteIds,
                        onSelectSession = { session ->
                            viewModel.selectMeditationSession(session, autoPlay = true)
                        },
                        onTogglePlay = viewModel::toggleMeditationPlay,
                        onCompleteNow = viewModel::completeCurrentMeditationNow,
                        onToggleFavorite = { session ->
                            viewModel.toggleFavoriteExercise(
                                id = session.id,
                                title = session.title,
                                iconType = "meditation"
                            )
                        }
                    )
                }

                composable(ZenRoutes.SOUNDS) {
                    SoundscapesScreen(
                        state = soundscapesState,
                        savedMixes = savedMixes,
                        onToggleSound = viewModel::toggleSoundscape,
                        onToggleMixPlay = viewModel::toggleSoundMixPlay,
                        onToggleSaveMix = viewModel::toggleSaveCurrentMix,
                        onLoadSavedMix = viewModel::loadSavedMix,
                        onToggleFavoritesView = viewModel::toggleShowFavoritesOnly
                    )
                }

                composable(ZenRoutes.JOURNEY) {
                    PersonalZenProgressScreen(
                        state = progressState,
                        onToggleDailyReminder = viewModel::toggleDailyReminder,
                        onCycleWeeklyGoal = viewModel::cycleWeeklyGoalTarget
                    )
                }

                composable(ZenRoutes.BREATHING) {
                    BreathingExercisesScreen(
                        state = breathingState,
                        audioEnabled = preferences.breathingAudioEnabled,
                        onBackClick = { navController.popBackStack() },
                        onToggleAudio = viewModel::toggleBreathingAudio,
                        onSelectTechnique = viewModel::selectBreathingTechnique,
                        onUpdateCustom = viewModel::updateCustomBreathing,
                        onSelectDuration = viewModel::setBreathingDuration,
                        onTogglePause = viewModel::toggleBreathingPause,
                        onStop = viewModel::stopBreathing
                    )
                }

                composable(ZenRoutes.QUIET_TIME) {
                    QuietTimeScreen(
                        state = quietTimeState,
                        preferences = preferences,
                        onBackClick = { navController.popBackStack() },
                        onPickMinutes = viewModel::pickQuietMinutes,
                        onToggleTimer = viewModel::toggleQuietTimer,
                        onResetTimer = viewModel::resetQuietTimer,
                        onToggleStartingBell = viewModel::setQuietStartingBell,
                        onToggleEndingBell = viewModel::setQuietEndingBell,
                        onCycleBackgroundSound = viewModel::cycleQuietBackgroundSound,
                        onToggleSilentMode = viewModel::setQuietSilentMode,
                        onToggleScreenDimming = viewModel::setQuietScreenDimming
                    )
                }

                composable(ZenRoutes.MINDFULNESS) {
                    MindfulnessExercisesScreen(
                        state = mindfulnessState,
                        onBackClick = { navController.popBackStack() },
                        onSelectExercise = viewModel::selectMindfulnessExercise,
                        onNextStep = viewModel::nextMindfulnessStep,
                        onPrevStep = viewModel::prevMindfulnessStep
                    )
                }
            }
        }
    }
}
