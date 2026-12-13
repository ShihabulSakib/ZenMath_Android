package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ZenSoundEffect
import com.example.audio.ZenSoundPlayer
import com.example.data.MemoryTableCategory
import com.example.data.PeriodicElement
import com.example.data.PeriodicImportResult
import com.example.data.PeriodicPreferences
import com.example.data.PeriodicProgressData
import com.example.data.PeriodicProgressStore
import com.example.data.PreferencesManager
import com.example.data.QuestionRecordEntity
import com.example.data.SessionEntity
import com.example.data.ZenMathDatabase
import com.example.data.ZenMathRepository
import com.example.domain.AnswerChecker
import com.example.domain.AnswerSpec
import com.example.domain.CompositeLogRootSubtype
import com.example.domain.CubesPowersSubtype
import com.example.domain.DateBucketUtils
import com.example.domain.Difficulty
import com.example.domain.FractionsPool
import com.example.domain.GameMode
import com.example.domain.GameSettings
import com.example.domain.MathConstantSubtype
import com.example.domain.MathProblem
import com.example.domain.MemoryDirection
import com.example.domain.MistakeItem
import com.example.domain.MonotonicClock
import com.example.domain.MultiplicationNumberType
import com.example.domain.PeriodicDeckFilter
import com.example.domain.PeriodicGroupAnswer
import com.example.domain.PeriodicPracticeMode
import com.example.domain.PeriodicQuestion
import com.example.domain.PeriodicQuestionKind
import com.example.domain.PeriodicQuestionType
import com.example.domain.PeriodicQuizEngine
import com.example.domain.PeriodicTopic
import com.example.domain.PhSubType
import com.example.domain.ProblemCodec
import com.example.domain.QuestionGenerator
import com.example.domain.QuestionResult
import com.example.domain.RecentPerformanceDay
import com.example.domain.SciNotationSubtype
import com.example.domain.ScientificInputParser
import com.example.domain.SquaresSubtype
import com.example.domain.StatsData
import com.example.domain.WeakSpotsSummary
import com.example.domain.drills.TopicTagResolver
import com.example.notifications.NotificationScheduler
import com.example.ui.components.MainTab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import kotlin.math.abs

enum class ZenScreen {
    MENU,
    SETUP,
    SPECIAL_MENU,
    PLAYING,
    RESULTS,
    MISTAKE_REVIEW,
    PERIODIC_SETUP,
    PERIODIC_PLAYING,
    PERIODIC_RESULTS,
    REVISION,
    STATS,
    HISTORY,
    SETTINGS
}

data class PeriodicAnswerFeedback(
    val isCorrect: Boolean,
    val headline: String,
    val chosenIndex: Int? = null,
    val typedInput: String? = null,
    val selectedPeriod: Int? = null,
    val selectedGroup: PeriodicGroupAnswer? = null
)

data class PeriodicSessionState(
    val mode: PeriodicPracticeMode,
    val topics: Set<PeriodicTopic>,
    val types: List<PeriodicQuestionType>,
    val deck: List<PeriodicElement>,
    val customSymbols: List<String>? = null,
    val length: Int,
    val index: Int = 0,
    val answeredCount: Int = 0,
    val correctCount: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val recent: List<String> = emptyList(),
    val used: List<String> = emptyList(),
    val missedSymbols: List<String> = emptyList(),
    val currentQuestion: PeriodicQuestion? = null,
    val answered: PeriodicAnswerFeedback? = null,
    val selectedPeriod: Int? = null,
    val selectedGroup: PeriodicGroupAnswer? = null,
    val questionResults: List<QuestionResult> = emptyList(),
    val questionElapsedMs: Long = 0L
)

enum class MistakeReviewScope {
    SESSION,
    ALL_TIME
}

enum class FeedbackType {
    NONE,
    CORRECT,
    INCORRECT,
    TIMEOUT
}

class ZenMathViewModel(application: Application) : AndroidViewModel(application) {

    private val db = ZenMathDatabase.getDatabase(application)
    private val preferencesManager = PreferencesManager(application)
    private val periodicStore = PeriodicProgressStore(application)
    private val repository = ZenMathRepository(db.dao(), preferencesManager)
    private val soundLock = Any()

    @Volatile
    private var soundPlayer: ZenSoundPlayer? = null
    private var soundInitStarted = false
    private var viewModelCleared = false
    private var pendingGameplayActive: Pair<Boolean, Boolean>? = null

    init {
        com.example.data.ConstantsData.preload(application)
        val settings = preferencesManager.loadSettings()
        if (settings.soundEnabled) {
            ensureSoundPlayerInitialized()
        }
        if (settings.notificationsEnabled) {
            NotificationScheduler.scheduleReminders(application, settings.notificationTimes)
        }
    }

    private fun ensureSoundPlayerInitialized() {
        synchronized(soundLock) {
            if (viewModelCleared || soundInitStarted) return
            soundInitStarted = true
        }
        val appContext = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val created = ZenSoundPlayer(appContext)
            synchronized(soundLock) {
                if (viewModelCleared) {
                    created.release()
                } else {
                    soundPlayer = created
                    pendingGameplayActive?.let { (active, enabled) ->
                        created.setGameplayActive(active = active, soundEnabled = enabled)
                    }
                }
            }
        }
    }

    // Navigation state
    private val _currentScreen = MutableStateFlow(ZenScreen.MENU)
    val currentScreen: StateFlow<ZenScreen> = _currentScreen.asStateFlow()

    private val _selectedTab = MutableStateFlow(MainTab.PRACTICE)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    // Settings
    val settingsFlow: StateFlow<GameSettings> = preferencesManager.settingsFlow
    val dailyProgressFlow: StateFlow<Int> = preferencesManager.dailyProgressFlow
    val bestStreakFlow: StateFlow<Int> = preferencesManager.bestStreakFlow
    val periodicProgressFlow: StateFlow<PeriodicProgressData> = periodicStore.progressFlow

    private val _periodicSession = MutableStateFlow<PeriodicSessionState?>(null)
    val periodicSession: StateFlow<PeriodicSessionState?> = _periodicSession.asStateFlow()

    // Game Setup Configuration
    private val _selectedMode = MutableStateFlow(GameMode.ADDITION)
    val selectedMode: StateFlow<GameMode> = _selectedMode.asStateFlow()

    private val _difficulty = MutableStateFlow(Difficulty.MEDIUM)
    val difficulty: StateFlow<Difficulty> = _difficulty.asStateFlow()

    private val _digits = MutableStateFlow(1)
    val digits: StateFlow<Int> = _digits.asStateFlow()

    private val _allowRemainder = MutableStateFlow(false)
    val allowRemainder: StateFlow<Boolean> = _allowRemainder.asStateFlow()

    private val _allowNegativeResults = MutableStateFlow(false)
    val allowNegativeResults: StateFlow<Boolean> = _allowNegativeResults.asStateFlow()

    private val _mixedOps = MutableStateFlow(listOf(true, true, true, true)) // +, -, *, /
    val mixedOps: StateFlow<List<Boolean>> = _mixedOps.asStateFlow()

    private val _multiplicationNumberType = MutableStateFlow(MultiplicationNumberType.INTEGERS_ONLY)
    val multiplicationNumberType: StateFlow<MultiplicationNumberType> = _multiplicationNumberType.asStateFlow()

    private val _tableRange = MutableStateFlow(Pair(1, 10))
    val tableRange: StateFlow<Pair<Int, Int>> = _tableRange.asStateFlow()

    private val _squareRangeType = MutableStateFlow("fixed") // "fixed" or "custom"
    val squareRangeType: StateFlow<String> = _squareRangeType.asStateFlow()

    private val _customSquareRange = MutableStateFlow(Pair(1, 25))
    val customSquareRange: StateFlow<Pair<Int, Int>> = _customSquareRange.asStateFlow()

    private val _squaresSubtype = MutableStateFlow(SquaresSubtype.ALL)
    val squaresSubtype: StateFlow<SquaresSubtype> = _squaresSubtype.asStateFlow()

    private val _sqrtRangeType = MutableStateFlow("fixed")
    val sqrtRangeType: StateFlow<String> = _sqrtRangeType.asStateFlow()

    private val _customSqrtRange = MutableStateFlow(Pair(1, 35))
    val customSqrtRange: StateFlow<Pair<Int, Int>> = _customSqrtRange.asStateFlow()

    private val _fractionDenRange = MutableStateFlow(Pair(2, 10))
    val fractionDenRange: StateFlow<Pair<Int, Int>> = _fractionDenRange.asStateFlow()

    private val _fractionNumRange = MutableStateFlow(Pair(1, 9))
    val fractionNumRange: StateFlow<Pair<Int, Int>> = _fractionNumRange.asStateFlow()

    private val _fractionUseCourseValues = MutableStateFlow(false)
    val fractionUseCourseValues: StateFlow<Boolean> = _fractionUseCourseValues.asStateFlow()

    // Phase 3 & Phase 5 Setup Configuration
    private val _memoryDirection = MutableStateFlow(MemoryDirection.MIXED)
    val memoryDirection: StateFlow<MemoryDirection> = _memoryDirection.asStateFlow()

    private val _memoryCategories = MutableStateFlow(MemoryTableCategory.entries.toSet())
    val memoryCategories: StateFlow<Set<MemoryTableCategory>> = _memoryCategories.asStateFlow()

    private val _sciNotationSubtype = MutableStateFlow(SciNotationSubtype.ALL)
    val sciNotationSubtype: StateFlow<SciNotationSubtype> = _sciNotationSubtype.asStateFlow()

    private val _phSubType = MutableStateFlow(PhSubType.ALL)
    val phSubType: StateFlow<PhSubType> = _phSubType.asStateFlow()

    private val _compositeLogRootSubtype = MutableStateFlow(CompositeLogRootSubtype.ALL)
    val compositeLogRootSubtype: StateFlow<CompositeLogRootSubtype> = _compositeLogRootSubtype.asStateFlow()

    private val _cubesPowersSubtype = MutableStateFlow(CubesPowersSubtype.ALL)
    val cubesPowersSubtype: StateFlow<CubesPowersSubtype> = _cubesPowersSubtype.asStateFlow()

    private val _cubeRange = MutableStateFlow(Pair(1, 15))
    val cubeRange: StateFlow<Pair<Int, Int>> = _cubeRange.asStateFlow()

    private val _mcqEnabled = MutableStateFlow(false)
    val mcqEnabled: StateFlow<Boolean> = _mcqEnabled.asStateFlow()

    private val _speedRoundDurationMin = MutableStateFlow(1)
    val speedRoundDurationMin: StateFlow<Int> = _speedRoundDurationMin.asStateFlow()

    private val _speedRoundTopics = MutableStateFlow(
        setOf(
            GameMode.ADDITION,
            GameMode.SUBTRACTION,
            GameMode.MULTIPLICATION,
            GameMode.DIVISION,
            GameMode.MEMORY_TABLES,
            GameMode.SCIENTIFIC_NOTATION,
            GameMode.PH_POH
        )
    )
    val speedRoundTopics: StateFlow<Set<GameMode>> = _speedRoundTopics.asStateFlow()

    private val _constantSubjects = MutableStateFlow<Set<String>>(emptySet())
    val constantSubjects: StateFlow<Set<String>> = _constantSubjects.asStateFlow()

    private val _constantsIncludeAlternateUnits = MutableStateFlow(false)
    val constantsIncludeAlternateUnits: StateFlow<Boolean> = _constantsIncludeAlternateUnits.asStateFlow()

    private val _constantsSelectedPapers = MutableStateFlow<Set<com.example.data.HscPaper>>(emptySet())
    val constantsSelectedPapers: StateFlow<Set<com.example.data.HscPaper>> = _constantsSelectedPapers.asStateFlow()

    private val _constantsSelectedChapters = MutableStateFlow<Set<String>>(emptySet())
    val constantsSelectedChapters: StateFlow<Set<String>> = _constantsSelectedChapters.asStateFlow()

    private val _constantsSelectedReliability = MutableStateFlow<Set<com.example.data.ReliabilityClass>>(
        com.example.data.ReliabilityClass.entries.toSet()
    )
    val constantsSelectedReliability: StateFlow<Set<com.example.data.ReliabilityClass>> = _constantsSelectedReliability.asStateFlow()

    private val _constantsIncludeMath = MutableStateFlow(true)
    val constantsIncludeMath: StateFlow<Boolean> = _constantsIncludeMath.asStateFlow()

    private val _constantsMathOnly = MutableStateFlow(false)
    val constantsMathOnly: StateFlow<Boolean> = _constantsMathOnly.asStateFlow()

    private val _constantsMathSubtype = MutableStateFlow(MathConstantSubtype.ALL)
    val constantsMathSubtype: StateFlow<MathConstantSubtype> = _constantsMathSubtype.asStateFlow()

    // Active Gameplay State
    private val _currentQuestionIndex = MutableStateFlow(1)
    val currentQuestionIndex: StateFlow<Int> = _currentQuestionIndex.asStateFlow()

    private val _currentProblem = MutableStateFlow<MathProblem?>(null)
    val currentProblem: StateFlow<MathProblem?> = _currentProblem.asStateFlow()

    private val _userInput = MutableStateFlow("")
    val userInput: StateFlow<String> = _userInput.asStateFlow()

    private val _timeRemaining = MutableStateFlow(20)
    val timeRemaining: StateFlow<Int> = _timeRemaining.asStateFlow()

    private val _currentQuestionElapsedMs = MutableStateFlow(0L)
    val currentQuestionElapsedMs: StateFlow<Long> = _currentQuestionElapsedMs.asStateFlow()

    private val _feedback = MutableStateFlow(FeedbackType.NONE)
    val feedback: StateFlow<FeedbackType> = _feedback.asStateFlow()

    private val _hintRevealed = MutableStateFlow(false)
    val hintRevealed: StateFlow<Boolean> = _hintRevealed.asStateFlow()

    private val _waitingForManualNext = MutableStateFlow(false)
    val waitingForManualNext: StateFlow<Boolean> = _waitingForManualNext.asStateFlow()

    private val _score = MutableStateFlow(0)
    val score: StateFlow<Int> = _score.asStateFlow()

    private val _streak = MutableStateFlow(0)
    val streak: StateFlow<Int> = _streak.asStateFlow()

    private val _questionResults = MutableStateFlow<List<QuestionResult>>(emptyList())
    val questionResults: StateFlow<List<QuestionResult>> = _questionResults.asStateFlow()

    // Sessions & Stats State
    private val _sessions = MutableStateFlow<List<SessionEntity>>(emptyList())
    val sessions: StateFlow<List<SessionEntity>> = _sessions.asStateFlow()

    private val _allQuestions = MutableStateFlow<List<QuestionRecordEntity>>(emptyList())
    val allQuestions: StateFlow<List<QuestionRecordEntity>> = _allQuestions.asStateFlow()

    private val _weakSpotsSummary = MutableStateFlow(WeakSpotsSummary(emptyList(), emptyList()))
    val weakSpotsSummary: StateFlow<WeakSpotsSummary> = _weakSpotsSummary.asStateFlow()

    private val _statsData = MutableStateFlow(
        StatsData(0, 0, 0, 0.0, 0.0, 0, emptyMap())
    )
    val statsData: StateFlow<StatsData> = _statsData.asStateFlow()

    private val _recentPerformance = MutableStateFlow<List<RecentPerformanceDay>>(emptyList())
    val recentPerformance: StateFlow<List<RecentPerformanceDay>> = _recentPerformance.asStateFlow()

    private val _horizonWaveBuckets = MutableStateFlow<List<com.example.domain.DayBucket>>(emptyList())
    val horizonWaveBuckets: StateFlow<List<com.example.domain.DayBucket>> = _horizonWaveBuckets.asStateFlow()

    private val _historyFilter = MutableStateFlow("all")
    val historyFilter: StateFlow<String> = _historyFilter.asStateFlow()

    // Mistake Review & Replay State
    private val _mistakeReviewScope = MutableStateFlow(MistakeReviewScope.SESSION)
    val mistakeReviewScope: StateFlow<MistakeReviewScope> = _mistakeReviewScope.asStateFlow()

    private val _mistakeIncludeResolved = MutableStateFlow(false)
    val mistakeIncludeResolved: StateFlow<Boolean> = _mistakeIncludeResolved.asStateFlow()

    private val _lastCompletedSessionId = MutableStateFlow<String?>(null)
    val lastCompletedSessionId: StateFlow<String?> = _lastCompletedSessionId.asStateFlow()

    private val _replayQueueSize = MutableStateFlow(0)
    val replayQueueSize: StateFlow<Int> = _replayQueueSize.asStateFlow()

    private var activeMistakeQueue: List<MistakeItem> = emptyList()
    private var activeMistakeScopeLabel: String? = null
    private var activeMistakeSourceSessionId: String? = null

    // Timers
    private var timerJob: Job? = null
    private var periodicTimerJob: Job? = null
    private var periodicAutoAdvanceJob: Job? = null
    private var periodicQuestionStartMs: Long = 0L
    private var questionStartTimeMs: Long = 0L
    private var sessionStartTimeMs: Long = 0L
    private var isProcessingAnswer: Boolean = false
    private var currentEffectiveDrillMode: GameMode = GameMode.ADDITION

    init {
        // Collect sessions and update stats
        viewModelScope.launch {
            repository.getAllSessionsFlow().collect { sessionList ->
                _sessions.value = sessionList
                _statsData.value = repository.computeStats(sessionList)
                _recentPerformance.value = repository.getRecentPerformance(sessionList, 7)
                _horizonWaveBuckets.value = repository.getHorizonWaveBuckets(sessionList, 10)
                _weakSpotsSummary.value = repository.computeWeakSpots(_allQuestions.value, sessionList)
            }
        }
        viewModelScope.launch {
            repository.getAllQuestionsFlow().collect { qList ->
                _allQuestions.value = qList
                _weakSpotsSummary.value = repository.computeWeakSpots(qList, _sessions.value)
            }
        }
    }

    // Navigation
    fun navigateTo(screen: ZenScreen) {
        stopTimer()
        stopPeriodicTimers()
        _currentScreen.value = screen
        when (screen) {
            ZenScreen.MENU -> _selectedTab.value = MainTab.PRACTICE
            ZenScreen.REVISION -> _selectedTab.value = MainTab.REVISION
            ZenScreen.HISTORY -> _selectedTab.value = MainTab.HISTORY
            ZenScreen.STATS -> _selectedTab.value = MainTab.STATS
            ZenScreen.SETTINGS -> _selectedTab.value = MainTab.SETTINGS
            else -> {}
        }
    }

    fun selectTab(tab: MainTab) {
        stopTimer()
        stopPeriodicTimers()
        _selectedTab.value = tab
        when (tab) {
            MainTab.PRACTICE -> _currentScreen.value = ZenScreen.MENU
            MainTab.REVISION -> _currentScreen.value = ZenScreen.REVISION
            MainTab.HISTORY -> _currentScreen.value = ZenScreen.HISTORY
            MainTab.STATS -> _currentScreen.value = ZenScreen.STATS
            MainTab.SETTINGS -> _currentScreen.value = ZenScreen.SETTINGS
        }
    }

    fun onSelectMode(mode: GameMode) {
        _selectedMode.value = mode
        _allowRemainder.value = false
        _allowNegativeResults.value = false
        _mcqEnabled.value = false
        when (mode) {
            GameMode.MULTIPLICATION_TABLE, GameMode.FACTOR_FINDING -> {
                _currentScreen.value = ZenScreen.SPECIAL_MENU
            }
            GameMode.PERIODIC_TABLE -> {
                _currentScreen.value = ZenScreen.PERIODIC_SETUP
            }
            else -> {
                _currentScreen.value = ZenScreen.SETUP
            }
        }
    }

    fun setDifficulty(d: Difficulty) { _difficulty.value = d }
    fun setDigits(d: Int) { _digits.value = d }
    fun setAllowRemainder(v: Boolean) { _allowRemainder.value = v }
    fun setAllowNegativeResults(v: Boolean) { _allowNegativeResults.value = v }
    fun setMixedOps(ops: List<Boolean>) { _mixedOps.value = ops }
    fun setMultiplicationNumberType(type: MultiplicationNumberType) { _multiplicationNumberType.value = type }
    fun setTableRange(range: Pair<Int, Int>) { _tableRange.value = range }
    fun setSquareRangeType(type: String) { _squareRangeType.value = type }
    fun setCustomSquareRange(range: Pair<Int, Int>) { _customSquareRange.value = range }
    fun setSquaresSubtype(sub: SquaresSubtype) { _squaresSubtype.value = sub }
    fun setSqrtRangeType(type: String) { _sqrtRangeType.value = type }
    fun setCustomSqrtRange(range: Pair<Int, Int>) { _customSqrtRange.value = range }
    fun setFractionDenRange(range: Pair<Int, Int>) { _fractionDenRange.value = range }
    fun setFractionNumRange(range: Pair<Int, Int>) { _fractionNumRange.value = range }
    fun setFractionUseCourseValues(v: Boolean) { _fractionUseCourseValues.value = v }
    fun setMemoryDirection(dir: MemoryDirection) { _memoryDirection.value = dir }
    fun setMemoryCategories(cats: Set<MemoryTableCategory>) {
        if (cats.isNotEmpty()) _memoryCategories.value = cats
    }
    fun setSciNotationSubtype(sub: SciNotationSubtype) { _sciNotationSubtype.value = sub }
    fun setPhSubType(sub: PhSubType) { _phSubType.value = sub }
    fun setCompositeLogRootSubtype(sub: CompositeLogRootSubtype) { _compositeLogRootSubtype.value = sub }
    fun setCubesPowersSubtype(sub: CubesPowersSubtype) { _cubesPowersSubtype.value = sub }
    fun setCubeRange(range: Pair<Int, Int>) { _cubeRange.value = range }
    fun setMcqEnabled(enabled: Boolean) { _mcqEnabled.value = enabled }
    fun setSpeedRoundDurationMin(mins: Int) { _speedRoundDurationMin.value = mins.coerceIn(1, 5) }
    fun setSpeedRoundTopics(topics: Set<GameMode>) {
        if (topics.isNotEmpty()) _speedRoundTopics.value = topics
    }
    fun setConstantSubjects(subjects: Set<String>) { _constantSubjects.value = subjects }
    fun setConstantsIncludeAlternateUnits(include: Boolean) { _constantsIncludeAlternateUnits.value = include }
    fun setConstantsSelectedPapers(papers: Set<com.example.data.HscPaper>) { _constantsSelectedPapers.value = papers }
    fun setConstantsSelectedChapters(chapters: Set<String>) { _constantsSelectedChapters.value = chapters }
    fun setConstantsSelectedReliability(rels: Set<com.example.data.ReliabilityClass>) { _constantsSelectedReliability.value = rels }
    fun setConstantsIncludeMath(include: Boolean) { _constantsIncludeMath.value = include }
    fun setConstantsMathOnly(mathOnly: Boolean) { _constantsMathOnly.value = mathOnly }
    fun setConstantsMathSubtype(sub: MathConstantSubtype) { _constantsMathSubtype.value = sub }
    fun setHistoryFilter(filter: String) { _historyFilter.value = filter }
    fun setMistakeIncludeResolved(include: Boolean) { _mistakeIncludeResolved.value = include }

    fun openSessionMistakeReview() {
        stopTimer()
        _mistakeReviewScope.value = MistakeReviewScope.SESSION
        _currentScreen.value = ZenScreen.MISTAKE_REVIEW
    }

    fun openAllTimeMistakeReview() {
        stopTimer()
        _mistakeReviewScope.value = MistakeReviewScope.ALL_TIME
        _currentScreen.value = ZenScreen.MISTAKE_REVIEW
    }

    fun startMistakeReviewSession(
        items: List<MistakeItem>,
        scopeLabel: String,
        sourceSessionId: String? = null
    ) {
        if (items.isEmpty()) return
        activeMistakeQueue = items
        activeMistakeScopeLabel = scopeLabel
        activeMistakeSourceSessionId = sourceSessionId
        _replayQueueSize.value = items.size
        _selectedMode.value = GameMode.MISTAKE_REVIEW
        _mcqEnabled.value = false
        startGame()
    }

    fun revealHint() {
        _hintRevealed.value = true
    }

    fun onManualNextClicked() {
        if (!_waitingForManualNext.value) return
        _waitingForManualNext.value = false
        advanceToNext()
    }

    fun startWeakSpotsPractice() {
        _selectedMode.value = GameMode.WEAK_SPOTS
        _allowRemainder.value = false
        _allowNegativeResults.value = false
        _mcqEnabled.value = false
        startGame()
    }

    fun selectMcqOption(option: String) {
        if (isProcessingAnswer || _feedback.value != FeedbackType.NONE) return
        _userInput.value = option
        submitAnswer()
    }

    // Gameplay
    fun startGame() {
        _questionResults.value = emptyList()
        _score.value = 0
        _streak.value = 0
        _currentQuestionIndex.value = 1
        _userInput.value = ""
        _feedback.value = FeedbackType.NONE
        _hintRevealed.value = false
        _waitingForManualNext.value = false
        isProcessingAnswer = false

        sessionStartTimeMs = MonotonicClock.nowMs()
        generateNextQuestion(1)
        _currentScreen.value = ZenScreen.PLAYING
        startTimer()
    }

    private fun startTimer() {
        timerJob?.cancel()
        questionStartTimeMs = MonotonicClock.nowMs()
        _currentQuestionElapsedMs.value = 0L

        if (_selectedMode.value == GameMode.SPEED_ROUND) {
            val totalSec = _speedRoundDurationMin.value * 60
            _timeRemaining.value = totalSec
            timerJob = viewModelScope.launch {
                while (true) {
                    delay(100L)
                    val now = MonotonicClock.nowMs()
                    val qElapsed = (now - questionStartTimeMs).coerceAtLeast(0L)
                    _currentQuestionElapsedMs.value = qElapsed
                    val sessionElapsedSec = ((now - sessionStartTimeMs).coerceAtLeast(0L) / 1000L).toInt()
                    val remaining = (totalSec - sessionElapsedSec).coerceAtLeast(0)
                    _timeRemaining.value = remaining
                    if (remaining == 0) {
                        stopTimer()
                        completeSession()
                        break
                    }
                }
            }
        } else {
            val limit = settingsFlow.value.timeLimit
            _timeRemaining.value = limit
            timerJob = viewModelScope.launch {
                while (true) {
                    delay(100L)
                    val elapsed = (MonotonicClock.nowMs() - questionStartTimeMs).coerceAtLeast(0L)
                    _currentQuestionElapsedMs.value = elapsed
                    val remaining = (limit - (elapsed / 1000L).toInt()).coerceAtLeast(0)
                    _timeRemaining.value = remaining

                    if (remaining == 0 && _feedback.value == FeedbackType.NONE && !isProcessingAnswer) {
                        handleTimeout()
                        break
                    }
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    fun handleKeyPress(key: String) {
        if (_waitingForManualNext.value) {
            if (key == "enter") {
                onManualNextClicked()
            }
            return
        }
        if (_feedback.value != FeedbackType.NONE || isProcessingAnswer) return
        val marker = ScientificInputParser.SCI_MARKER

        when (key) {
            "enter" -> submitAnswer()
            "backspace" -> {
                val current = _userInput.value
                if (current.isNotEmpty()) {
                    _userInput.value = if (current.endsWith(marker)) {
                        current.dropLast(marker.length)
                    } else {
                        current.dropLast(1)
                    }
                }
            }
            "sci" -> {
                val current = _userInput.value
                if (!current.contains(marker) && !current.contains("/") && current.length + marker.length <= ScientificInputParser.MAX_INPUT_LENGTH) {
                    _userInput.value = current + marker
                }
            }
            "-" -> {
                val current = _userInput.value
                val markerIdx = current.indexOf(marker)
                if (markerIdx >= 0) {
                    // Toggle minus on the exponent part
                    val mantissaPart = current.substring(0, markerIdx + marker.length)
                    val expPart = current.substring(markerIdx + marker.length)
                    _userInput.value = if (expPart.startsWith("-")) {
                        mantissaPart + expPart.drop(1)
                    } else {
                        "$mantissaPart-$expPart"
                    }
                } else {
                    val mode = _selectedMode.value
                    val allowNeg = _allowNegativeResults.value
                    if ((mode == GameMode.SUBTRACTION && allowNeg) ||
                        (mode == GameMode.MIXED && allowNeg) ||
                        mode in listOf(
                            GameMode.CHAIN_CALCULATION,
                            GameMode.APPROXIMATION,
                            GameMode.NUMBER_SERIES,
                            GameMode.SCIENTIFIC_NOTATION,
                            GameMode.COMPOSITE_LOGS_ROOTS,
                            GameMode.CONSTANTS,
                            GameMode.SPEED_ROUND,
                            GameMode.WEAK_SPOTS,
                            GameMode.MISTAKE_REVIEW
                        )
                    ) {
                        _userInput.value = if (current.startsWith("-")) current.drop(1) else "-$current"
                    }
                }
            }
            "/" -> {
                val mode = _selectedMode.value
                val prob = _currentProblem.value
                val allowSlash = mode == GameMode.FRACTION ||
                    mode == GameMode.MATH_CONSTANTS ||
                    prob?.topicTag?.startsWith("math-constant-") == true ||
                    (prob?.answerSpec as? AnswerSpec.FractionSpec)?.isFractionToDecimal == false
                if (allowSlash && !_userInput.value.contains("/") && !_userInput.value.contains(marker) && _userInput.value.isNotEmpty()) {
                    _userInput.value = _userInput.value + "/"
                }
            }
            "." -> {
                val current = _userInput.value
                if (!current.contains(marker) && !current.contains(".") && !current.contains("/")) {
                    _userInput.value = current + "."
                }
            }
            else -> {
                if (key.length == 1 && key[0].isDigit()) {
                    if (_userInput.value.length < ScientificInputParser.MAX_INPUT_LENGTH) {
                        _userInput.value = _userInput.value + key
                    }
                }
            }
        }
    }

    fun submitAnswer() {
        if (isProcessingAnswer || _feedback.value != FeedbackType.NONE || _userInput.value.isEmpty()) return
        val problem = _currentProblem.value ?: return
        val input = _userInput.value.trim()

        // Ignore malformed numeric/scientific input rather than crashing or penalizing an incomplete exponent
        val isMalformed = when (val spec = problem.answerSpec) {
            is AnswerSpec.Choice -> input.isEmpty()
            is AnswerSpec.FractionSpec -> {
                if (spec.isFractionToDecimal) {
                    ScientificInputParser.parse(input) == null
                } else {
                    input.endsWith("/") || input.startsWith("/")
                }
            }
            else -> ScientificInputParser.parse(input) == null
        }
        if (isMalformed) return

        val isSpeedRound = _selectedMode.value == GameMode.SPEED_ROUND
        isProcessingAnswer = true
        if (!isSpeedRound) {
            stopTimer()
        }

        val isCorrect = AnswerChecker.check(
            userInput = input,
            spec = problem.answerSpec,
            preset = settingsFlow.value.tolerancePreset
        )

        recordResult(isCorrect, input, timedOut = false)
        _feedback.value = if (isCorrect) FeedbackType.CORRECT else FeedbackType.INCORRECT
        soundPlayer?.play(
            if (isCorrect) ZenSoundEffect.CORRECT else ZenSoundEffect.INCORRECT,
            enabled = settingsFlow.value.soundEnabled
        )

        if (isCorrect) {
            val newStreak = _streak.value + 1
            _streak.value = newStreak
            preferencesManager.updateBestStreak(newStreak)
        } else {
            _streak.value = 0
        }

        if (isSpeedRound) {
            viewModelScope.launch {
                delay(200L)
                if (_currentScreen.value == ZenScreen.PLAYING) {
                    val nextIdx = _currentQuestionIndex.value + 1
                    _currentQuestionIndex.value = nextIdx
                    questionStartTimeMs = MonotonicClock.nowMs()
                    _currentQuestionElapsedMs.value = 0L
                    generateNextQuestion(nextIdx)
                }
            }
        } else if (!isCorrect) {
            _waitingForManualNext.value = true
        } else {
            viewModelScope.launch {
                delay(800L)
                advanceToNext()
            }
        }
    }

    private fun handleTimeout() {
        if (isProcessingAnswer) return
        isProcessingAnswer = true
        stopTimer()

        recordResult(isCorrect = false, userAns = null, timedOut = true)
        _feedback.value = FeedbackType.TIMEOUT
        soundPlayer?.play(ZenSoundEffect.TIMEOUT, enabled = settingsFlow.value.soundEnabled)
        _streak.value = 0

        val isSpeedRound = _selectedMode.value == GameMode.SPEED_ROUND
        if (isSpeedRound) {
            viewModelScope.launch {
                delay(200L)
                advanceToNext()
            }
        } else {
            _waitingForManualNext.value = true
        }
    }

    private fun recordResult(isCorrect: Boolean, userAns: String?, timedOut: Boolean) {
        val problem = _currentProblem.value ?: return
        val elapsedMs = if (timedOut) {
            settingsFlow.value.timeLimit.toLong() * 1000L
        } else {
            (MonotonicClock.nowMs() - questionStartTimeMs).coerceAtLeast(1L)
        }
        val elapsedSec = ((elapsedMs + 500L) / 1000L).toInt().coerceAtLeast(1)

        val resolvedDrillMode = TopicTagResolver.resolveDrillMode(
            topicTag = problem.topicTag,
            modeId = currentEffectiveDrillMode.id
        ).id
        val answerFormat = if (problem.mcqOptions != null || problem.answerSpec is AnswerSpec.Choice) "mcq" else "typed"
        val encodedProblem = ProblemCodec.encode(problem)

        val result = QuestionResult(
            num1 = problem.num1,
            num2 = problem.num2,
            operation = problem.operation,
            correctAnswer = problem.answer,
            userAnswer = userAns,
            isCorrect = isCorrect,
            timeTaken = elapsedSec,
            timedOut = timedOut,
            timeTakenMs = elapsedMs,
            questionText = problem.questionDisplay,
            topicTag = problem.topicTag,
            hintUsed = _hintRevealed.value,
            solutionSteps = problem.solutionSteps,
            unitText = problem.unitText,
            drillModeId = resolvedDrillMode,
            answerFormat = answerFormat,
            problemJson = encodedProblem
        )
        _questionResults.value = _questionResults.value + result
        if (isCorrect) {
            _score.value = _score.value + 1
        }
    }

    private fun advanceToNext() {
        val totalQ = if (_selectedMode.value == GameMode.MISTAKE_REVIEW) {
            activeMistakeQueue.size.coerceAtLeast(1)
        } else {
            settingsFlow.value.totalQuestions
        }
        val currentIndex = _currentQuestionIndex.value

        if (currentIndex >= totalQ) {
            stopTimer()
            completeSession()
        } else {
            _currentQuestionIndex.value = currentIndex + 1
            generateNextQuestion(currentIndex + 1)
            startTimer()
        }
    }

    private fun completeSession() {
        val results = _questionResults.value
        val totalQ = results.size
        val correctCount = results.count { it.isCorrect }
        val avgTimeMs = if (totalQ > 0) results.sumOf { it.timeTakenMs }.toDouble() / totalQ.toDouble() else 0.0
        val durationTotal = results.sumOf { it.timeTakenMs }.toDouble() / 1000.0

        val sessionId = UUID.randomUUID().toString()
        _lastCompletedSessionId.value = sessionId
        val nowMs = System.currentTimeMillis()
        val isoDate = DateBucketUtils.nowUtcIso(nowMs)
        val localDate = DateBucketUtils.formatLocalDate(nowMs)

        val isMistakeReview = _selectedMode.value == GameMode.MISTAKE_REVIEW
        val sessionType = when (_selectedMode.value) {
            GameMode.SPEED_ROUND -> SessionEntity.SESSION_TYPE_SPEED_ROUND
            GameMode.WEAK_SPOTS -> SessionEntity.SESSION_TYPE_WEAK_SPOTS
            GameMode.MISTAKE_REVIEW -> SessionEntity.SESSION_TYPE_MISTAKE_REVIEW
            else -> SessionEntity.SESSION_TYPE_NORMAL
        }
        val finalDuration = if (_selectedMode.value == GameMode.SPEED_ROUND) {
            _speedRoundDurationMin.value * 60.0
        } else {
            durationTotal
        }

        val sessionEntity = SessionEntity(
            id = sessionId,
            date = isoDate,
            mode = _selectedMode.value.id,
            totalQuestions = totalQ,
            correct = correctCount,
            avgTimeMs = avgTimeMs,
            difficulty = if (isMistakeReview) "mixed" else _difficulty.value.key,
            duration = finalDuration,
            localDate = localDate,
            sessionType = sessionType,
            sourceSessionId = if (isMistakeReview) activeMistakeSourceSessionId else null,
            scopeLabel = if (isMistakeReview) activeMistakeScopeLabel.orEmpty() else ""
        )

        val questionEntities = results.map { r ->
            QuestionRecordEntity(
                sessionId = sessionId,
                num1 = r.num1,
                num2 = r.num2,
                operation = r.operation,
                correctAnswer = r.correctAnswer,
                userAnswer = r.userAnswer,
                timeMs = r.timeTakenMs,
                isCorrect = r.isCorrect,
                mode = _selectedMode.value.id,
                difficulty = if (isMistakeReview) "mixed" else _difficulty.value.key,
                questionText = r.questionText,
                topicTag = r.topicTag,
                hintUsed = r.hintUsed,
                drillMode = r.drillModeId.ifBlank {
                    TopicTagResolver.resolveDrillMode(r.topicTag, _selectedMode.value.id).id
                },
                answerFormat = r.answerFormat.ifBlank { "typed" },
                problemJson = r.problemJson
            )
        }

        val countsAsFullSession = shouldCountAsFullSession(
            isMistakeReview = isMistakeReview,
            totalQuestionsInRun = totalQ,
            allottedSessionQuestions = settingsFlow.value.totalQuestions
        )

        viewModelScope.launch {
            if (countsAsFullSession) {
                repository.insertSession(sessionEntity, questionEntities)
            } else {
                // Still record question attempts so resolved mistakes update in Weak Spots / Mistake Review,
                // without adding a session card in History or incrementing Total Sessions.
                repository.insertQuestionsOnly(questionEntities)
            }
        }

        if (countsAsFullSession) {
            preferencesManager.incrementDailyProgress()
        }

        // Adaptive Difficulty auto-escalation and step-down (skipped for Mistake Review)
        if (!isMistakeReview && settingsFlow.value.adaptiveDifficulty && totalQ > 0) {
            val accuracy = correctCount.toDouble() / totalQ.toDouble()
            applyAdaptiveDifficulty(accuracy)
        }

        soundPlayer?.play(ZenSoundEffect.SESSION_COMPLETE, enabled = settingsFlow.value.soundEnabled)
        _currentScreen.value = ZenScreen.RESULTS
    }

    internal fun applyAdaptiveDifficulty(accuracy: Double) {
        if (accuracy >= 0.85) {
            when (_difficulty.value) {
                Difficulty.EASY -> _difficulty.value = Difficulty.MEDIUM
                Difficulty.MEDIUM -> _difficulty.value = Difficulty.HARD
                Difficulty.HARD -> {
                    if (_digits.value < 4) {
                        _digits.value = _digits.value + 1
                    }
                }
            }
        } else if (accuracy < 0.50) {
            when (_difficulty.value) {
                Difficulty.HARD -> _difficulty.value = Difficulty.MEDIUM
                Difficulty.MEDIUM -> _difficulty.value = Difficulty.EASY
                Difficulty.EASY -> {
                    if (_digits.value > 1) {
                        _digits.value = _digits.value - 1
                    }
                }
            }
        }
    }

    private fun generateNextQuestion(index: Int) {
        val outerMode = _selectedMode.value
        if (outerMode == GameMode.MISTAKE_REVIEW && activeMistakeQueue.isNotEmpty()) {
            val item = activeMistakeQueue.getOrElse(index - 1) { activeMistakeQueue.last() }
            currentEffectiveDrillMode = item.drillMode
            _currentProblem.value = item.problem.copy(mcqOptions = null)
            _userInput.value = ""
            _feedback.value = FeedbackType.NONE
            _hintRevealed.value = false
            _waitingForManualNext.value = false
            isProcessingAnswer = false
            return
        }
        val effectiveMode = when (outerMode) {
            GameMode.SPEED_ROUND -> {
                val pool = _speedRoundTopics.value.ifEmpty { setOf(GameMode.ADDITION) }
                pool.random()
            }
            GameMode.WEAK_SPOTS -> pickWeakSpotMode()
            else -> outerMode
        }
        currentEffectiveDrillMode = effectiveMode
        val diff = _difficulty.value
        val digitsVal = _digits.value

        val baseProblem: MathProblem = when (effectiveMode) {
            GameMode.ADDITION -> QuestionGenerator.generateStandardQuestion("+", digitsVal, diff, _allowRemainder.value, _allowNegativeResults.value)
            GameMode.SUBTRACTION -> QuestionGenerator.generateStandardQuestion("-", digitsVal, diff, _allowRemainder.value, _allowNegativeResults.value)
            GameMode.MULTIPLICATION -> QuestionGenerator.generateStandardQuestion("*", digitsVal, diff, _allowRemainder.value, _allowNegativeResults.value, _multiplicationNumberType.value)
            GameMode.DIVISION -> QuestionGenerator.generateStandardQuestion("/", digitsVal, diff, _allowRemainder.value, _allowNegativeResults.value)
            GameMode.MIXED -> {
                val ops = listOf("+", "-", "*", "/")
                val enabled = ops.filterIndexed { i, _ -> _mixedOps.value.getOrElse(i) { true } }
                val op = if (enabled.isNotEmpty()) enabled.random() else "+"
                QuestionGenerator.generateStandardQuestion(op, digitsVal, diff, _allowRemainder.value, _allowNegativeResults.value, _multiplicationNumberType.value)
            }
            GameMode.MULTIPLICATION_TABLE -> QuestionGenerator.generateTableQuestion(_tableRange.value)
            GameMode.FACTOR_FINDING -> QuestionGenerator.generateFactorFindingQuestion(_tableRange.value)
            GameMode.SQUARE -> {
                val range = if (_squareRangeType.value == "fixed") Pair(1, 25) else _customSquareRange.value
                QuestionGenerator.generateSquaresQuestion(_squaresSubtype.value, range)
            }
            GameMode.SQUARE_ROOT -> {
                val range = if (_sqrtRangeType.value == "custom") _customSqrtRange.value else null
                QuestionGenerator.generateSquareRootQuestion(diff, range)
            }
            GameMode.PERCENTAGE -> QuestionGenerator.generatePercentageQuestion(diff)
            GameMode.APPROXIMATION -> QuestionGenerator.generateApproximationQuestion(diff, _allowNegativeResults.value)
            GameMode.NUMBER_SERIES -> QuestionGenerator.generateNumberSeriesQuestion(diff)
            GameMode.RATIO -> QuestionGenerator.generateRatioQuestion(diff)
            GameMode.CHAIN_CALCULATION -> QuestionGenerator.generateChainCalculationQuestion(diff)
            GameMode.FRACTION -> {
                val useCourse = _fractionUseCourseValues.value
                val gen = FractionsPool.generateFractionQuestion(
                    _fractionNumRange.value.first, _fractionNumRange.value.second,
                    _fractionDenRange.value.first, _fractionDenRange.value.second,
                    useCourseValues = useCourse
                )
                MathProblem(
                    num1 = gen.numerator.toDouble(),
                    num2 = gen.denominator.toDouble(),
                    operation = if (gen.isFractionToDecimal) "Fraction to Decimal" else "Decimal to Fraction",
                    questionDisplay = gen.question,
                    answer = gen.answer,
                    numericAnswer = gen.numerator.toDouble() / gen.denominator.toDouble(),
                    topicTag = "fraction",
                    answerSpec = AnswerSpec.FractionSpec(
                        numerator = gen.numerator,
                        denominator = gen.denominator,
                        isFractionToDecimal = gen.isFractionToDecimal,
                        useCourseValues = useCourse
                    ),
                    solutionSteps = gen.solutionSteps
                )
            }
            GameMode.MEMORY_TABLES -> QuestionGenerator.generateMemoryTableQuestion(
                direction = _memoryDirection.value,
                categories = _memoryCategories.value
            )
            GameMode.SCIENTIFIC_NOTATION -> QuestionGenerator.generateScientificNotationQuestion(
                subtype = _sciNotationSubtype.value
            )
            GameMode.PH_POH -> QuestionGenerator.generatePhQuestion(
                subtype = _phSubType.value
            )
            GameMode.COMPOSITE_LOGS_ROOTS -> QuestionGenerator.generateCompositeLogRootQuestion(
                subtype = _compositeLogRootSubtype.value
            )
            GameMode.CUBES_AND_POWERS -> QuestionGenerator.generateCubesPowersQuestion(
                subtype = _cubesPowersSubtype.value,
                cubeRange = _cubeRange.value
            )
            GameMode.CONSTANTS -> {
                val missedMap = _allQuestions.value
                    .filter { !it.isCorrect && (it.topicTag.startsWith("constant-") || it.topicTag.isNotEmpty()) }
                    .groupingBy { it.topicTag.removePrefix("constant-") }
                    .eachCount()
                QuestionGenerator.generateConstantQuestion(
                    papers = _constantsSelectedPapers.value,
                    chapters = _constantsSelectedChapters.value,
                    reliabilityClasses = _constantsSelectedReliability.value,
                    includeAlternateUnits = _constantsIncludeAlternateUnits.value,
                    missedCounts = missedMap,
                    includeMathConstants = _constantsIncludeMath.value,
                    mathOnly = _constantsMathOnly.value,
                    mathSubtype = _constantsMathSubtype.value
                )
            }
            GameMode.ATOMIC_MASSES -> QuestionGenerator.generateAtomicMassQuestion()
            GameMode.PERIODIC_TABLE -> QuestionGenerator.generateAtomicMassQuestion()
            GameMode.UNIT_CONVERSIONS -> QuestionGenerator.generateUnitConversionQuestion()
            GameMode.MATH_CONSTANTS -> QuestionGenerator.generateMathConstantQuestion(_constantsMathSubtype.value)
            else -> QuestionGenerator.generateStandardQuestion("+", digitsVal, diff, _allowRemainder.value, _allowNegativeResults.value)
        }

        val problem = if (_mcqEnabled.value && outerMode.supportsMcq) {
            QuestionGenerator.attachMcqOptions(baseProblem, settingsFlow.value.tolerancePreset)
        } else {
            baseProblem
        }

        _currentProblem.value = problem
        _userInput.value = ""
        _feedback.value = FeedbackType.NONE
        _hintRevealed.value = false
        _waitingForManualNext.value = false
        isProcessingAnswer = false
    }

    private fun pickWeakSpotMode(): GameMode {
        val worst = _weakSpotsSummary.value.worstTopics
        if (worst.isEmpty()) {
            return listOf(
                GameMode.MEMORY_TABLES,
                GameMode.SCIENTIFIC_NOTATION,
                GameMode.PH_POH,
                GameMode.FRACTION,
                GameMode.PERCENTAGE
            ).random()
        }
        val chosen = worst.random()
        val resolved = TopicTagResolver.resolveDrillMode(
            topicTag = chosen.topicTag.ifBlank { chosen.key },
            modeId = chosen.modeId
        )
        return TopicTagResolver.canonicalActiveMode(resolved)
    }

    fun onQuitGame() {
        stopTimer()
        _currentScreen.value = ZenScreen.MENU
        _selectedTab.value = MainTab.PRACTICE
    }

    fun onPlayAgain() {
        startGame()
    }

    fun toggleTheme() {
        preferencesManager.toggleTheme()
    }

    fun updateDailyGoal(goal: Int) {
        preferencesManager.updateDailyGoal(goal)
    }

    fun saveSettings(newSettings: GameSettings) {
        preferencesManager.saveSettings(newSettings)
        if (newSettings.soundEnabled) {
            ensureSoundPlayerInitialized()
        }
        if (newSettings.notificationsEnabled) {
            NotificationScheduler.scheduleReminders(
                getApplication(),
                newSettings.notificationTimes
            )
        } else {
            NotificationScheduler.cancelAllReminders(getApplication())
        }
    }

    fun playKeyTapSound() {
        if (settingsFlow.value.soundEnabled) {
            ensureSoundPlayerInitialized()
        }
        soundPlayer?.play(ZenSoundEffect.KEY_TAP, enabled = settingsFlow.value.soundEnabled)
    }

    fun updateGameplayAudioActive(
        isPlayingScreen: Boolean,
        isForeground: Boolean,
        soundEnabled: Boolean
    ) {
        val active = isPlayingScreen && isForeground
        if (soundEnabled) {
            ensureSoundPlayerInitialized()
        }
        val player = synchronized(soundLock) {
            pendingGameplayActive = active to soundEnabled
            soundPlayer
        }
        player?.setGameplayActive(active = active, soundEnabled = soundEnabled)
    }

    fun playSoundTogglePreview() {
        ensureSoundPlayerInitialized()
        soundPlayer?.play(ZenSoundEffect.CORRECT, enabled = true)
    }

    override fun onCleared() {
        stopTimer()
        stopPeriodicTimers()
        val toRelease = synchronized(soundLock) {
            viewModelCleared = true
            soundPlayer.also { soundPlayer = null }
        }
        toRelease?.release()
        super.onCleared()
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            periodicStore.clearAll()
        }
    }

    // =========================================================================
    // Periodic Table Practice (Native Compose Port of PeriodicPractice)
    // =========================================================================

    fun updatePeriodicPrefs(transform: (PeriodicPreferences) -> PeriodicPreferences) {
        periodicStore.updatePrefs(transform)
    }

    fun resetPeriodicStats() {
        periodicStore.resetStats()
    }

    fun exportPeriodicJson(): String = periodicStore.exportJson()

    fun importPeriodicJson(text: String): PeriodicImportResult = periodicStore.importJson(text)

    fun startPeriodicWeakDrill() {
        val weakSyms = PeriodicQuizEngine.weakList(periodicProgressFlow.value.stats).map { it.element.symbol }
        if (weakSyms.isEmpty()) return
        startPeriodicSession(customSymbols = weakSyms)
    }

    fun startPeriodicSession(customSymbols: List<String>? = null) {
        stopTimer()
        stopPeriodicTimers()
        val data = periodicProgressFlow.value
        val prefs = data.prefs
        val deck = PeriodicQuizEngine.buildDeck(
            filter = if (customSymbols != null) PeriodicDeckFilter.ALL else prefs.launcherDeck,
            tag = prefs.launcherTag,
            customSymbols = customSymbols,
            stats = data.stats
        )
        if (deck.isEmpty()) return

        val mode = prefs.launcherMode
        val types = PeriodicQuizEngine.typesForSession(mode, prefs.launcherTopics)
        val length = customSymbols?.size ?: prefs.launcherLength

        val initialSession = PeriodicSessionState(
            mode = mode,
            topics = prefs.launcherTopics,
            types = types,
            deck = deck,
            customSymbols = customSymbols,
            length = length
        )
        _selectedMode.value = GameMode.PERIODIC_TABLE
        _periodicSession.value = initialSession
        _currentScreen.value = ZenScreen.PERIODIC_PLAYING
        advancePeriodicQuestion(initialSession)
    }

    fun answerPeriodicMcq(chosenIndex: Int) {
        val s = _periodicSession.value ?: return
        val q = s.currentQuestion ?: return
        if (s.answered != null || q.kind != PeriodicQuestionKind.MCQ) return
        if (chosenIndex !in q.options.indices) return
        val isCorrect = chosenIndex == q.correctIndex
        val correctText = q.options[q.correctIndex]
        val chosenText = q.options[chosenIndex]
        registerPeriodicAnswer(
            session = s,
            question = q,
            isCorrect = isCorrect,
            userAnswerText = chosenText,
            correctAnswerText = correctText,
            feedback = PeriodicAnswerFeedback(
                isCorrect = isCorrect,
                headline = "Answer: $correctText",
                chosenIndex = chosenIndex
            )
        )
    }

    fun selectPeriodicPeriod(period: Int) {
        val s = _periodicSession.value ?: return
        val q = s.currentQuestion ?: return
        if (s.answered != null || q.kind != PeriodicQuestionKind.POSITION) return
        val updated = s.copy(selectedPeriod = period)
        if (updated.selectedGroup != null) {
            finishPeriodicPosition(updated, q)
        } else {
            _periodicSession.value = updated
        }
    }

    fun selectPeriodicGroup(group: PeriodicGroupAnswer) {
        val s = _periodicSession.value ?: return
        val q = s.currentQuestion ?: return
        if (s.answered != null || q.kind != PeriodicQuestionKind.POSITION) return
        val updated = s.copy(selectedGroup = group)
        if (updated.selectedPeriod != null) {
            finishPeriodicPosition(updated, q)
        } else {
            _periodicSession.value = updated
        }
    }

    private fun finishPeriodicPosition(s: PeriodicSessionState, q: PeriodicQuestion) {
        val res = PeriodicQuizEngine.checkPosition(q.element, s.selectedPeriod, s.selectedGroup)
        val groupDesc = when (val g = s.selectedGroup) {
            is PeriodicGroupAnswer.Iupac -> "Group ${g.group}"
            PeriodicGroupAnswer.Lanthanoid -> PeriodicQuizEngine.LAN
            PeriodicGroupAnswer.Actinoid -> PeriodicQuizEngine.ACT
            null -> "?"
        }
        val userText = "Period ${s.selectedPeriod ?: "?"}, $groupDesc"
        val headline = "${if (res.periodOk) "Period ✓" else "Period ✗"}, ${if (res.groupOk) "Group ✓" else "Group ✗"} — ${q.positionAnswerText}"
        registerPeriodicAnswer(
            session = s,
            question = q,
            isCorrect = res.correct,
            userAnswerText = userText,
            correctAnswerText = q.positionAnswerText,
            feedback = PeriodicAnswerFeedback(
                isCorrect = res.correct,
                headline = headline,
                selectedPeriod = s.selectedPeriod,
                selectedGroup = s.selectedGroup
            )
        )
    }

    fun submitPeriodicTyping(rawInput: String) {
        val s = _periodicSession.value ?: return
        val q = s.currentQuestion ?: return
        if (s.answered != null || q.kind != PeriodicQuestionKind.TYPING) return
        val res = PeriodicQuizEngine.checkTyped(q.type, q.element, rawInput)
        val massNote = if (q.type == PeriodicQuestionType.SYMBOL_MASS) {
            " (exam ${PeriodicQuizEngine.fmtMass(q.element.atomicMass)} · precise ${PeriodicQuizEngine.fmtMass(q.element.atomicMassPrecise)})"
        } else ""
        registerPeriodicAnswer(
            session = s,
            question = q,
            isCorrect = res.correct,
            userAnswerText = rawInput.trim(),
            correctAnswerText = res.canonical,
            feedback = PeriodicAnswerFeedback(
                isCorrect = res.correct,
                headline = "Answer: ${res.canonical}$massNote",
                typedInput = rawInput
            )
        )
    }

    private fun registerPeriodicAnswer(
        session: PeriodicSessionState,
        question: PeriodicQuestion,
        isCorrect: Boolean,
        userAnswerText: String,
        correctAnswerText: String,
        feedback: PeriodicAnswerFeedback
    ) {
        stopPeriodicTimers()
        val elapsedMs = (MonotonicClock.nowMs() - periodicQuestionStartMs).coerceAtLeast(1L)
        val elapsedSec = ((elapsedMs + 500L) / 1000L).toInt().coerceAtLeast(1)

        val nextStreak = if (isCorrect) session.streak + 1 else 0
        val nextBest = maxOf(session.bestStreak, nextStreak)
        val nextCorrect = session.correctCount + if (isCorrect) 1 else 0
        val nextMissed = if (isCorrect) session.missedSymbols else session.missedSymbols + question.element.symbol

        val qDisplay = when {
            question.cell != null -> "${question.ask} (R${question.cell.row}C${question.cell.col})"
            question.sub.isNotBlank() -> "${question.ask}: ${question.prompt} (${question.sub})"
            else -> "${question.ask}: ${question.prompt}"
        }

        val qResult = QuestionResult(
            num1 = question.element.atomicNumber.toDouble(),
            num2 = question.element.atomicMass,
            operation = "Periodic Table",
            correctAnswer = correctAnswerText,
            userAnswer = userAnswerText,
            isCorrect = isCorrect,
            timeTaken = elapsedSec,
            timedOut = false,
            timeTakenMs = elapsedMs,
            questionText = qDisplay,
            topicTag = "periodic-${question.type.key}",
            hintUsed = false,
            solutionSteps = listOf(question.explain),
            drillModeId = GameMode.PERIODIC_TABLE.id,
            answerFormat = question.kind.key
        )

        periodicStore.recordAnswer(
            symbol = question.element.symbol,
            typeKey = question.type.key,
            isCorrect = isCorrect,
            currentStreak = nextStreak
        )

        soundPlayer?.play(
            if (isCorrect) ZenSoundEffect.CORRECT else ZenSoundEffect.INCORRECT,
            enabled = settingsFlow.value.soundEnabled
        )

        val updatedSession = session.copy(
            answeredCount = session.answeredCount + 1,
            correctCount = nextCorrect,
            streak = nextStreak,
            bestStreak = nextBest,
            missedSymbols = nextMissed,
            answered = feedback,
            questionResults = session.questionResults + qResult,
            questionElapsedMs = elapsedMs
        )
        _periodicSession.value = updatedSession

        if (periodicProgressFlow.value.prefs.autoAdvance) {
            periodicAutoAdvanceJob = viewModelScope.launch {
                delay(1200L)
                if (_currentScreen.value == ZenScreen.PERIODIC_PLAYING &&
                    _periodicSession.value?.answered != null
                ) {
                    nextPeriodicQuestion()
                }
            }
        }
    }

    fun nextPeriodicQuestion() {
        val s = _periodicSession.value ?: return
        stopPeriodicTimers()
        if (s.length > 0 && s.answeredCount >= s.length) {
            completePeriodicSession(s)
        } else {
            advancePeriodicQuestion(s)
        }
    }

    private fun advancePeriodicQuestion(s: PeriodicSessionState) {
        val data = periodicProgressFlow.value
        val pick = PeriodicQuizEngine.pickNext(
            deck = s.deck,
            types = s.types,
            stats = data.stats,
            recent = s.recent,
            used = s.used
        )
        val nextUsed = if (pick.resetUsed) listOf(pick.element.symbol) else s.used + pick.element.symbol
        val nextRecent = (s.recent + pick.element.symbol).takeLast(5)
        val nextQuestion = when (s.mode) {
            PeriodicPracticeMode.TYPING -> PeriodicQuizEngine.makeTypingQuestion(
                type = pick.type,
                element = pick.element,
                deck = s.deck
            )
            PeriodicPracticeMode.POSITION -> {
                if (kotlin.random.Random.nextDouble() < 0.3) {
                    PeriodicQuizEngine.makeMcqQuestion(
                        type = PeriodicQuestionType.CELL_ELEMENT,
                        element = pick.element,
                        deck = s.deck,
                        optionCount = data.prefs.optionCount,
                        showClassical = data.prefs.showClassical
                    )
                } else {
                    PeriodicQuizEngine.makePositionQuestion(
                        element = pick.element,
                        deck = s.deck
                    )
                }
            }
            PeriodicPracticeMode.MCQ -> PeriodicQuizEngine.makeMcqQuestion(
                type = pick.type,
                element = pick.element,
                deck = s.deck,
                optionCount = data.prefs.optionCount,
                showClassical = data.prefs.showClassical
            )
        }

        _periodicSession.value = s.copy(
            index = s.answeredCount,
            used = nextUsed,
            recent = nextRecent,
            currentQuestion = nextQuestion,
            answered = null,
            selectedPeriod = null,
            selectedGroup = null,
            questionElapsedMs = 0L
        )
        startPeriodicStopwatch()
    }

    fun endPeriodicSession() {
        stopPeriodicTimers()
        val s = _periodicSession.value
        if (s != null && s.answeredCount > 0) {
            completePeriodicSession(s)
        } else {
            _periodicSession.value = null
            _currentScreen.value = ZenScreen.PERIODIC_SETUP
        }
    }

    private fun completePeriodicSession(s: PeriodicSessionState) {
        stopPeriodicTimers()
        val results = s.questionResults
        val totalQ = results.size
        val correctCount = results.count { it.isCorrect }
        val avgTimeMs = if (totalQ > 0) results.sumOf { it.timeTakenMs }.toDouble() / totalQ.toDouble() else 0.0
        val durationSec = results.sumOf { it.timeTakenMs }.toDouble() / 1000.0
        val sessionId = UUID.randomUUID().toString()
        val nowMs = System.currentTimeMillis()

        val sessionEntity = SessionEntity(
            id = sessionId,
            date = DateBucketUtils.nowUtcIso(nowMs),
            mode = GameMode.PERIODIC_TABLE.id,
            totalQuestions = totalQ,
            correct = correctCount,
            avgTimeMs = avgTimeMs,
            difficulty = s.mode.key,
            duration = durationSec,
            localDate = DateBucketUtils.formatLocalDate(nowMs),
            sessionType = SessionEntity.SESSION_TYPE_NORMAL
        )

        val questionEntities = results.map { r ->
            QuestionRecordEntity(
                sessionId = sessionId,
                num1 = r.num1,
                num2 = r.num2,
                operation = r.operation,
                correctAnswer = r.correctAnswer,
                userAnswer = r.userAnswer,
                timeMs = r.timeTakenMs,
                isCorrect = r.isCorrect,
                mode = GameMode.PERIODIC_TABLE.id,
                difficulty = s.mode.key,
                questionText = r.questionText,
                topicTag = r.topicTag,
                hintUsed = false,
                drillMode = GameMode.PERIODIC_TABLE.id,
                answerFormat = r.answerFormat
            )
        }

        viewModelScope.launch {
            repository.insertSession(sessionEntity, questionEntities)
        }
        preferencesManager.incrementDailyProgress()
        soundPlayer?.play(ZenSoundEffect.SESSION_COMPLETE, enabled = settingsFlow.value.soundEnabled)
        _currentScreen.value = ZenScreen.PERIODIC_RESULTS
    }

    fun drillPeriodicMissed() {
        val missed = _periodicSession.value?.missedSymbols?.distinct().orEmpty()
        if (missed.isEmpty()) return
        startPeriodicSession(customSymbols = missed)
    }

    fun restartPeriodicSession() {
        val custom = _periodicSession.value?.customSymbols
        startPeriodicSession(customSymbols = custom)
    }

    private fun startPeriodicStopwatch() {
        periodicTimerJob?.cancel()
        periodicQuestionStartMs = MonotonicClock.nowMs()
        periodicTimerJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val cur = _periodicSession.value ?: break
                if (cur.answered != null) break
                val elapsed = (MonotonicClock.nowMs() - periodicQuestionStartMs).coerceAtLeast(0L)
                _periodicSession.value = cur.copy(questionElapsedMs = elapsed)
            }
        }
    }

    private fun stopPeriodicTimers() {
        periodicTimerJob?.cancel()
        periodicTimerJob = null
        periodicAutoAdvanceJob?.cancel()
        periodicAutoAdvanceJob = null
    }

    suspend fun exportBackup(): String {
        return repository.exportBackupJson()
    }

    suspend fun importBackup(jsonStr: String) {
        repository.importBackupJson(jsonStr)
    }

    companion object {
        /**
         * Mistake Review sessions only count as a full session (in History, Total Sessions,
         * and Daily Goal progress) when the number of questions practiced is at least the
         * allotted session question count (`settings.totalQuestions`).
         */
        fun shouldCountAsFullSession(
            isMistakeReview: Boolean,
            totalQuestionsInRun: Int,
            allottedSessionQuestions: Int
        ): Boolean {
            if (!isMistakeReview) return true
            return totalQuestionsInRun >= allottedSessionQuestions.coerceAtLeast(1)
        }
    }
}
