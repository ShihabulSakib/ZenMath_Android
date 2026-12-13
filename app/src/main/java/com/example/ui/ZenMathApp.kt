package com.example.ui

/**
 * ZenMath Application Main Entry
 *
 * Inspired by Shihabul Sakib's open-source ZenMath:
 * Repository: https://github.com/ShihabulSakib/zenmath
 * Original Creator: Shihabul Sakib
 */

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.domain.MistakeSelector
import com.example.ui.components.MainTab
import com.example.ui.components.ZenNavbar
import com.example.ui.screens.GameScreen
import com.example.ui.screens.GameSetupScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MistakeReviewScreen
import com.example.ui.screens.PeriodicGameScreen
import com.example.ui.screens.PeriodicResultsScreen
import com.example.ui.screens.PeriodicSetupScreen
import com.example.ui.screens.ResultsScreen
import com.example.ui.screens.RevisionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpecialMenuScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.ZenMathTheme
import com.example.ui.theme.ZenTheme

@Composable
fun ZenMathApp(
    viewModel: ZenMathViewModel = viewModel()
) {
    val settings by viewModel.settingsFlow.collectAsState()
    val currentScreen by viewModel.currentScreen.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val dailyProgress by viewModel.dailyProgressFlow.collectAsState()

    // Game Setup state
    val selectedMode by viewModel.selectedMode.collectAsState()
    val difficulty by viewModel.difficulty.collectAsState()
    val digits by viewModel.digits.collectAsState()
    val allowRemainder by viewModel.allowRemainder.collectAsState()
    val allowNegativeResults by viewModel.allowNegativeResults.collectAsState()
    val mixedOps by viewModel.mixedOps.collectAsState()
    val multiplicationNumberType by viewModel.multiplicationNumberType.collectAsState()
    val squareRangeType by viewModel.squareRangeType.collectAsState()
    val customSquareRange by viewModel.customSquareRange.collectAsState()
    val squaresSubtype by viewModel.squaresSubtype.collectAsState()
    val sqrtRangeType by viewModel.sqrtRangeType.collectAsState()
    val customSqrtRange by viewModel.customSqrtRange.collectAsState()
    val fractionDenRange by viewModel.fractionDenRange.collectAsState()
    val fractionNumRange by viewModel.fractionNumRange.collectAsState()
    val fractionUseCourseValues by viewModel.fractionUseCourseValues.collectAsState()
    val memoryDirection by viewModel.memoryDirection.collectAsState()
    val memoryCategories by viewModel.memoryCategories.collectAsState()
    val sciNotationSubtype by viewModel.sciNotationSubtype.collectAsState()
    val phSubType by viewModel.phSubType.collectAsState()
    val compositeLogRootSubtype by viewModel.compositeLogRootSubtype.collectAsState()
    val cubesPowersSubtype by viewModel.cubesPowersSubtype.collectAsState()
    val cubeRange by viewModel.cubeRange.collectAsState()
    val mcqEnabled by viewModel.mcqEnabled.collectAsState()
    val speedRoundDurationMin by viewModel.speedRoundDurationMin.collectAsState()
    val speedRoundTopics by viewModel.speedRoundTopics.collectAsState()
    val constantSubjects by viewModel.constantSubjects.collectAsState()
    val constantsIncludeAlternateUnits by viewModel.constantsIncludeAlternateUnits.collectAsState()
    val constantsSelectedPapers by viewModel.constantsSelectedPapers.collectAsState()
    val constantsSelectedChapters by viewModel.constantsSelectedChapters.collectAsState()
    val constantsSelectedReliability by viewModel.constantsSelectedReliability.collectAsState()
    val constantsIncludeMath by viewModel.constantsIncludeMath.collectAsState()
    val constantsMathOnly by viewModel.constantsMathOnly.collectAsState()
    val constantsMathSubtype by viewModel.constantsMathSubtype.collectAsState()

    // Active Game state
    val currentQuestionIndex by viewModel.currentQuestionIndex.collectAsState()
    val currentProblem by viewModel.currentProblem.collectAsState()
    val userInput by viewModel.userInput.collectAsState()
    val timeRemaining by viewModel.timeRemaining.collectAsState()
    val currentQuestionElapsedMs by viewModel.currentQuestionElapsedMs.collectAsState()
    val feedback by viewModel.feedback.collectAsState()
    val hintRevealed by viewModel.hintRevealed.collectAsState()
    val waitingForManualNext by viewModel.waitingForManualNext.collectAsState()
    val score by viewModel.score.collectAsState()
    val streak by viewModel.streak.collectAsState()
    val questionResults by viewModel.questionResults.collectAsState()

    // Stats & History
    val sessions by viewModel.sessions.collectAsState()
    val allQuestions by viewModel.allQuestions.collectAsState()
    val weakSpotsSummary by viewModel.weakSpotsSummary.collectAsState()
    val statsData by viewModel.statsData.collectAsState()
    val recentPerformance by viewModel.recentPerformance.collectAsState()
    val horizonWaveBuckets by viewModel.horizonWaveBuckets.collectAsState()
    val historyFilter by viewModel.historyFilter.collectAsState()
    val mistakeReviewScope by viewModel.mistakeReviewScope.collectAsState()
    val mistakeIncludeResolved by viewModel.mistakeIncludeResolved.collectAsState()
    val lastCompletedSessionId by viewModel.lastCompletedSessionId.collectAsState()
    val replayQueueSize by viewModel.replayQueueSize.collectAsState()
    val periodicProgress by viewModel.periodicProgressFlow.collectAsState()
    val periodicSession by viewModel.periodicSession.collectAsState()

    var isAppForeground by remember { mutableStateOf(false) }
    LifecycleStartEffect(Unit) {
        isAppForeground = true
        onStopOrDispose {
            isAppForeground = false
            viewModel.updateGameplayAudioActive(
                isPlayingScreen = false,
                isForeground = false,
                soundEnabled = false
            )
        }
    }
    LaunchedEffect(currentScreen, isAppForeground, settings.soundEnabled) {
        viewModel.updateGameplayAudioActive(
            isPlayingScreen = currentScreen == ZenScreen.PLAYING || currentScreen == ZenScreen.PERIODIC_PLAYING,
            isForeground = isAppForeground,
            soundEnabled = settings.soundEnabled
        )
    }

    // Handle Android system back button
    BackHandler(enabled = currentScreen != ZenScreen.MENU) {
        when (currentScreen) {
            ZenScreen.PLAYING -> viewModel.onQuitGame()
            ZenScreen.PERIODIC_PLAYING -> viewModel.endPeriodicSession()
            ZenScreen.RESULTS, ZenScreen.PERIODIC_RESULTS -> viewModel.navigateTo(ZenScreen.MENU)
            ZenScreen.MISTAKE_REVIEW -> {
                if (mistakeReviewScope == MistakeReviewScope.SESSION) {
                    viewModel.navigateTo(ZenScreen.RESULTS)
                } else {
                    viewModel.navigateTo(ZenScreen.STATS)
                }
            }
            ZenScreen.SETUP, ZenScreen.SPECIAL_MENU, ZenScreen.PERIODIC_SETUP -> viewModel.navigateTo(ZenScreen.MENU)
            ZenScreen.REVISION, ZenScreen.STATS, ZenScreen.HISTORY, ZenScreen.SETTINGS -> {
                viewModel.selectTab(MainTab.PRACTICE)
            }
            ZenScreen.MENU -> { /* let system handle exit */ }
        }
    }

    ZenMathTheme(darkTheme = settings.isDarkTheme) {
        val colors = ZenTheme.colors

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.surface)
                .padding(
                    top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                )
        ) {
            // Screen switcher
            when (currentScreen) {
                ZenScreen.MENU -> {
                    MainMenuScreen(
                        onSelectMode = { mode -> viewModel.onSelectMode(mode) },
                        dailyProgress = dailyProgress,
                        settings = settings,
                        onToggleTheme = { viewModel.toggleTheme() },
                        onUpdateDailyGoal = { goal -> viewModel.updateDailyGoal(goal) }
                    )
                }

                ZenScreen.SETUP -> {
                    GameSetupScreen(
                        mode = selectedMode,
                        digits = digits,
                        difficulty = difficulty,
                        allowRemainder = allowRemainder,
                        allowNegativeResults = allowNegativeResults,
                        mixedOps = mixedOps,
                        multiplicationNumberType = multiplicationNumberType,
                        squareRangeType = squareRangeType,
                        customSquareRange = customSquareRange,
                        sqrtRangeType = sqrtRangeType,
                        customSqrtRange = customSqrtRange,
                        fractionDenRange = fractionDenRange,
                        fractionNumRange = fractionNumRange,
                        fractionUseCourseValues = fractionUseCourseValues,
                        memoryDirection = memoryDirection,
                        memoryCategories = memoryCategories,
                        sciNotationSubtype = sciNotationSubtype,
                        phSubType = phSubType,
                        compositeLogRootSubtype = compositeLogRootSubtype,
                        cubesPowersSubtype = cubesPowersSubtype,
                        cubeRange = cubeRange,
                        squaresSubtype = squaresSubtype,
                        mcqEnabled = mcqEnabled,
                        speedRoundDurationMin = speedRoundDurationMin,
                        speedRoundTopics = speedRoundTopics,
                        constantSubjects = constantSubjects,
                        onDigitsChange = { viewModel.setDigits(it) },
                        onDifficultyChange = { viewModel.setDifficulty(it) },
                        onAllowRemainderChange = { viewModel.setAllowRemainder(it) },
                        onAllowNegativeResultsChange = { viewModel.setAllowNegativeResults(it) },
                        onMixedOpsChange = { viewModel.setMixedOps(it) },
                        onMultiplicationNumberTypeChange = { viewModel.setMultiplicationNumberType(it) },
                        onSquareRangeTypeChange = { viewModel.setSquareRangeType(it) },
                        onCustomSquareRangeChange = { viewModel.setCustomSquareRange(it) },
                        onSqrtRangeTypeChange = { viewModel.setSqrtRangeType(it) },
                        onCustomSqrtRangeChange = { viewModel.setCustomSqrtRange(it) },
                        onFractionDenRangeChange = { viewModel.setFractionDenRange(it) },
                        onFractionNumRangeChange = { viewModel.setFractionNumRange(it) },
                        onFractionUseCourseValuesChange = { viewModel.setFractionUseCourseValues(it) },
                        onMemoryDirectionChange = { viewModel.setMemoryDirection(it) },
                        onMemoryCategoriesChange = { viewModel.setMemoryCategories(it) },
                        onSciNotationSubtypeChange = { viewModel.setSciNotationSubtype(it) },
                        onPhSubTypeChange = { viewModel.setPhSubType(it) },
                        onCompositeLogRootSubtypeChange = { viewModel.setCompositeLogRootSubtype(it) },
                        onCubesPowersSubtypeChange = { viewModel.setCubesPowersSubtype(it) },
                        onCubeRangeChange = { viewModel.setCubeRange(it) },
                        onSquaresSubtypeChange = { viewModel.setSquaresSubtype(it) },
                        onMcqEnabledChange = { viewModel.setMcqEnabled(it) },
                        onSpeedRoundDurationMinChange = { viewModel.setSpeedRoundDurationMin(it) },
                        onSpeedRoundTopicsChange = { viewModel.setSpeedRoundTopics(it) },
                        onConstantSubjectsChange = { viewModel.setConstantSubjects(it) },
                        constantsIncludeAlternateUnits = constantsIncludeAlternateUnits,
                        constantsSelectedPapers = constantsSelectedPapers,
                        constantsSelectedChapters = constantsSelectedChapters,
                        constantsSelectedReliability = constantsSelectedReliability,
                        constantsIncludeMath = constantsIncludeMath,
                        constantsMathOnly = constantsMathOnly,
                        constantsMathSubtype = constantsMathSubtype,
                        onConstantsIncludeAlternateUnitsChange = { viewModel.setConstantsIncludeAlternateUnits(it) },
                        onConstantsSelectedPapersChange = { viewModel.setConstantsSelectedPapers(it) },
                        onConstantsSelectedChaptersChange = { viewModel.setConstantsSelectedChapters(it) },
                        onConstantsSelectedReliabilityChange = { viewModel.setConstantsSelectedReliability(it) },
                        onConstantsIncludeMathChange = { viewModel.setConstantsIncludeMath(it) },
                        onConstantsMathOnlyChange = { viewModel.setConstantsMathOnly(it) },
                        onConstantsMathSubtypeChange = { viewModel.setConstantsMathSubtype(it) },
                        onStart = { viewModel.startGame() },
                        onBack = { viewModel.navigateTo(ZenScreen.MENU) }
                    )
                }

                ZenScreen.SPECIAL_MENU -> {
                    SpecialMenuScreen(
                        mode = selectedMode,
                        onSelectRange = { range ->
                            viewModel.setTableRange(range)
                            viewModel.startGame()
                        },
                        onBack = { viewModel.navigateTo(ZenScreen.MENU) }
                    )
                }

                ZenScreen.PLAYING -> {
                    val effectiveTotalQ = if (selectedMode == com.example.domain.GameMode.MISTAKE_REVIEW) {
                        replayQueueSize.coerceAtLeast(1)
                    } else {
                        settings.totalQuestions
                    }
                    GameScreen(
                        currentQuestion = currentQuestionIndex,
                        totalQuestions = effectiveTotalQ,
                        timeRemaining = timeRemaining,
                        currentQuestionElapsedMs = currentQuestionElapsedMs,
                        problem = currentProblem,
                        userInput = userInput,
                        feedback = feedback,
                        mode = selectedMode,
                        streak = streak,
                        showStreak = settings.showStreak,
                        allowNegativeResults = allowNegativeResults,
                        onKey = { key -> viewModel.handleKeyPress(key) },
                        onQuit = { viewModel.onQuitGame() },
                        hapticFeedbackEnabled = settings.hapticFeedback,
                        onKeyPressSound = { viewModel.playKeyTapSound() },
                        onSelectMcqOption = { opt -> viewModel.selectMcqOption(opt) },
                        hintRevealed = hintRevealed,
                        onRevealHint = { viewModel.revealHint() },
                        waitingForManualNext = waitingForManualNext,
                        onManualNext = { viewModel.onManualNextClicked() }
                    )
                }

                ZenScreen.RESULTS -> {
                    val effectiveTotalQ = if (selectedMode == com.example.domain.GameMode.MISTAKE_REVIEW) {
                        replayQueueSize.coerceAtLeast(questionResults.size)
                    } else {
                        settings.totalQuestions
                    }
                    ResultsScreen(
                        score = score,
                        totalQuestions = effectiveTotalQ,
                        results = questionResults,
                        onPlayAgain = { viewModel.onPlayAgain() },
                        onMenu = { viewModel.navigateTo(ZenScreen.MENU) },
                        isSpeedRound = selectedMode == com.example.domain.GameMode.SPEED_ROUND,
                        speedRoundDurationMin = speedRoundDurationMin,
                        onViewMistakes = { viewModel.openSessionMistakeReview() }
                    )
                }

                ZenScreen.MISTAKE_REVIEW -> {
                    val isAllTime = mistakeReviewScope == MistakeReviewScope.ALL_TIME
                    val groups = if (isAllTime) {
                        MistakeSelector.fromAllRecords(allQuestions, mistakeIncludeResolved)
                    } else {
                        MistakeSelector.fromSessionResults(questionResults, selectedMode)
                    }
                    MistakeReviewScreen(
                        groups = groups,
                        isAllTimeScope = isAllTime,
                        includeResolved = mistakeIncludeResolved,
                        onToggleIncludeResolved = { viewModel.setMistakeIncludeResolved(it) },
                        onBack = {
                            if (isAllTime) {
                                viewModel.navigateTo(ZenScreen.STATS)
                            } else {
                                viewModel.navigateTo(ZenScreen.RESULTS)
                            }
                        },
                        onStartPractice = { items, scopeLabel ->
                            viewModel.startMistakeReviewSession(
                                items = items,
                                scopeLabel = scopeLabel,
                                sourceSessionId = if (isAllTime) null else lastCompletedSessionId
                            )
                        }
                    )
                }

                ZenScreen.PERIODIC_SETUP -> {
                    PeriodicSetupScreen(
                        progressData = periodicProgress,
                        onUpdatePrefs = { viewModel.updatePeriodicPrefs(it) },
                        onStartSession = { viewModel.startPeriodicSession() },
                        onStartWeakDrill = { viewModel.startPeriodicWeakDrill() },
                        onBack = { viewModel.navigateTo(ZenScreen.MENU) }
                    )
                }

                ZenScreen.PERIODIC_PLAYING -> {
                    val pSession = periodicSession
                    if (pSession != null) {
                        PeriodicGameScreen(
                            session = pSession,
                            prefs = periodicProgress.prefs,
                            showStreak = settings.showStreak,
                            hapticFeedbackEnabled = settings.hapticFeedback,
                            stats = periodicProgress.stats,
                            onAnswerMcq = { viewModel.answerPeriodicMcq(it) },
                            onSelectPeriod = { viewModel.selectPeriodicPeriod(it) },
                            onSelectGroup = { viewModel.selectPeriodicGroup(it) },
                            onSubmitTyping = { viewModel.submitPeriodicTyping(it) },
                            onNextQuestion = { viewModel.nextPeriodicQuestion() },
                            onEndSession = { viewModel.endPeriodicSession() },
                            onKeyPressSound = { viewModel.playKeyTapSound() }
                        )
                    }
                }

                ZenScreen.PERIODIC_RESULTS -> {
                    val pSession = periodicSession
                    if (pSession != null) {
                        PeriodicResultsScreen(
                            session = pSession,
                            prefs = periodicProgress.prefs,
                            stats = periodicProgress.stats,
                            onDrillMissed = { viewModel.drillPeriodicMissed() },
                            onPracticeAgain = { viewModel.restartPeriodicSession() },
                            onChangeSetup = { viewModel.navigateTo(ZenScreen.PERIODIC_SETUP) },
                            onMenu = { viewModel.navigateTo(ZenScreen.MENU) }
                        )
                    }
                }

                ZenScreen.REVISION -> {
                    RevisionScreen(
                        periodicProgress = periodicProgress,
                        onUpdatePeriodicPrefs = { viewModel.updatePeriodicPrefs(it) },
                        onDrillPeriodicWeak = { viewModel.startPeriodicWeakDrill() },
                        onOpenPeriodicPractice = { viewModel.navigateTo(ZenScreen.PERIODIC_SETUP) }
                    )
                }

                ZenScreen.STATS -> {
                    StatsScreen(
                        statsData = statsData,
                        sessions = sessions,
                        recentPerformance = recentPerformance,
                        horizonWaveBuckets = horizonWaveBuckets,
                        dailyGoal = settings.dailyGoal,
                        onClearAllData = { viewModel.clearAllData() },
                        onExportBackup = { viewModel.exportBackup() },
                        onImportBackup = { json -> viewModel.importBackup(json) },
                        weakSpotsSummary = weakSpotsSummary,
                        onPracticeWeakSpots = { viewModel.openAllTimeMistakeReview() },
                        allQuestions = allQuestions,
                        settings = settings
                    )
                }

                ZenScreen.HISTORY -> {
                    HistoryScreen(
                        sessions = sessions,
                        selectedFilter = historyFilter,
                        onFilterChange = { viewModel.setHistoryFilter(it) },
                        allQuestions = allQuestions
                    )
                }

                ZenScreen.SETTINGS -> {
                    SettingsScreen(
                        settings = settings,
                        onSaveSettings = { viewModel.saveSettings(it) },
                        onPreviewSound = { viewModel.playSoundTogglePreview() },
                        periodicProgress = periodicProgress,
                        onUpdatePeriodicPrefs = { viewModel.updatePeriodicPrefs(it) },
                        onResetPeriodicProgress = { viewModel.resetPeriodicStats() },
                        onExportPeriodicJson = { viewModel.exportPeriodicJson() },
                        onImportPeriodicJson = { json -> viewModel.importPeriodicJson(json) }
                    )
                }
            }

            // Floating Navigation Bar (shown on tabbed screens)
            val showNavbar = currentScreen in listOf(
                ZenScreen.MENU,
                ZenScreen.REVISION,
                ZenScreen.HISTORY,
                ZenScreen.STATS,
                ZenScreen.SETTINGS
            )

            if (showNavbar) {
                ZenNavbar(
                    selectedTab = selectedTab,
                    onTabSelected = { tab -> viewModel.selectTab(tab) },
                    dailyProgress = dailyProgress,
                    dailyGoal = settings.dailyGoal,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}
