package com.example.arrowescape.presentation

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.arrowescape.audio.SoundEngine
import com.example.arrowescape.data.AppSettings
import com.example.arrowescape.data.GamePreferencesRepository
import com.example.arrowescape.data.SavedGameSession
import com.example.arrowescape.domain.LevelRewardResult
import com.example.arrowescape.domain.MissionCatalog
import com.example.arrowescape.domain.PlayerProgress
import com.example.arrowescape.domain.ProgressionCalculator
import com.example.arrowescape.game.engine.ArrowEscapeEngine
import com.example.arrowescape.game.generator.ChapterCatalog
import com.example.arrowescape.game.generator.PuzzleGenerator
import com.example.arrowescape.game.model.ArrowPiece
import com.example.arrowescape.game.model.ArrowType
import com.example.arrowescape.game.model.BoardState
import com.example.arrowescape.game.model.ChallengeMode
import com.example.arrowescape.game.model.EscapeCheckResult
import com.example.arrowescape.game.model.GameMode
import com.example.arrowescape.game.model.GridPoint
import com.example.arrowescape.game.model.LevelSpec
import com.example.arrowescape.game.model.MoveRecord
import com.example.arrowescape.game.model.TapActionOutcome
import com.example.arrowescape.monetization.AdController
import com.example.arrowescape.monetization.CosmeticsCatalog
import com.example.arrowescape.monetization.OfflineNoOpAdController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Visual feedback events consumed by the Monochrome Canvas renderer.
 */
sealed interface BoardFeedbackEvent {
    data class ArrowEscaping(
        val arrow: ArrowPiece,
        val comboCount: Int,
        val scoreGained: Int,
        val bonusSeconds: Int = 0
    ) : BoardFeedbackEvent
    data class DoubleCracked(val arrow: ArrowPiece, val scoreGained: Int) : BoardFeedbackEvent
    data class ArrowRotated(val arrow: ArrowPiece) : BoardFeedbackEvent
    data class KeyUnlocked(val keyArrow: ArrowPiece, val targetArrows: List<ArrowPiece>) : BoardFeedbackEvent
    data class BombBlasted(val bombArrow: ArrowPiece, val victims: List<ArrowPiece>) : BoardFeedbackEvent
    data class ArrowBlocked(
        val tappedArrowId: Int,
        val blockingArrowId: Int?,
        val hitPoint: GridPoint?,
        val reason: BlockReason
    ) : BoardFeedbackEvent
    data class ArrowsRevealed(val arrowIds: List<Int>) : BoardFeedbackEvent
    data class StageCleared(val completedStage: Int, val nextStage: Int, val totalStages: Int) : BoardFeedbackEvent
    data object BoardShuffled : BoardFeedbackEvent
    data object ToastNotEnoughCoins : BoardFeedbackEvent
}

enum class BlockReason { ARROW, BARRIER, LOCKED, OBSTACLE }

data class GameplayUiState(
    val isLoading: Boolean = false,
    val levelSpec: LevelSpec? = null,
    val boardState: BoardState? = null,
    val undoStack: List<MoveRecord> = emptyList(),
    val elapsedSeconds: Int = 0,
    val timeRemainingSeconds: Int? = null,
    val isPaused: Boolean = false,
    val hintArrowId: Int? = null,
    val revealArrowId: Int? = null,
    val activeMechanicTip: ArrowType? = null,
    val activeSpecialTipText: String? = null,
    val stageTransitionLabel: String? = null,
    val rewardResult: LevelRewardResult? = null,
    val showOutOfMoves: Boolean = false,
    val showTimeExpired: Boolean = false,
    val shuffleCount: Int = 0,
    val canResumeSavedSession: Boolean = false,
    val modeStageCounter: Int = 1,
    val comboWindowActive: Boolean = false
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val isCompleted: Boolean get() = rewardResult != null
    val canShuffle: Boolean
        get() = boardState?.challengeMode == ChallengeMode.SHUFFLE_ALLOWED &&
            boardState.arrows.size > 1 && !isCompleted
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = GamePreferencesRepository(application)
    val soundEngine = SoundEngine(application)
    val adController: AdController = OfflineNoOpAdController()

    val settings: StateFlow<AppSettings> = repository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val progress: StateFlow<PlayerProgress> = repository.progressFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerProgress())

    private val _gameplay = MutableStateFlow(GameplayUiState())
    val gameplay: StateFlow<GameplayUiState> = _gameplay.asStateFlow()

    private val _events = MutableSharedFlow<BoardFeedbackEvent>(extraBufferCapacity = 24)
    val events: SharedFlow<BoardFeedbackEvent> = _events.asSharedFlow()

    private val _selectedChapterIndex = MutableStateFlow(0)
    val selectedChapterIndex: StateFlow<Int> = _selectedChapterIndex.asStateFlow()

    // Real async startup telemetry driving the STING GAMES intro progress line
    private val _startupProgress = MutableStateFlow(0f)
    val startupProgress: StateFlow<Float> = _startupProgress.asStateFlow()

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _startupError = MutableStateFlow<String?>(null)
    val startupError: StateFlow<String?> = _startupError.asStateFlow()

    // Deterministically hydrated from DataStore before Splash routes away
    private val _hasCompletedOnboarding = MutableStateFlow<Boolean?>(null)
    val hasCompletedOnboarding: StateFlow<Boolean?> = _hasCompletedOnboarding.asStateFlow()

    private val escapingIds = mutableSetOf<Int>()
    private var timerJob: Job? = null
    private var comboDecayJob: Job? = null
    private var stageAdvanceJob: Job? = null
    private val boardCache = LinkedHashMap<Long, BoardState>(32)

    init {
        viewModelScope.launch {
            settings.collect { s ->
                soundEngine.updateSettings(
                    music = s.musicVolume,
                    sfx = s.sfxVolume,
                    vibration = s.vibrationEnabled,
                    haptics = s.hapticsEnabled
                )
            }
        }
        runStartupInitialization()
    }

    fun retryStartup() {
        runStartupInitialization()
    }

    private fun runStartupInitialization() {
        viewModelScope.launch {
            _startupError.value = null
            _isInitialized.value = false
            _startupProgress.value = 0.08f
            try {
                // Phase 1: Load persisted settings from DataStore
                val loadedSettings = repository.settingsFlow.first()
                val onboardingDone = loadedSettings.hasCompletedNameOnboarding && loadedSettings.playerName.isNotBlank()
                _hasCompletedOnboarding.value = onboardingDone
                _startupProgress.value = 0.34f

                // Phase 2: Load player progress & chapter selection
                val loadedProgress = repository.progressFlow.first()
                _selectedChapterIndex.value = (loadedProgress.highestChapter - 1)
                    .coerceIn(0, ChapterCatalog.TOTAL_CHAPTERS - 1)
                _startupProgress.value = 0.58f

                // Phase 3: Check active resumable session (ignore completed or out-of-moves boards)
                val saved = repository.loadActiveSession()
                val canResume = saved != null &&
                    !saved.boardState.isCompleted &&
                    !saved.boardState.isOutOfMoves
                if (saved != null && !canResume) {
                    repository.saveActiveSession(null)
                }
                _gameplay.update {
                    it.copy(canResumeSavedSession = canResume)
                }
                _startupProgress.value = 0.78f

                // Phase 4: Pre-warm current unlocked level board in cache off main thread
                withContext(Dispatchers.Default) {
                    val spec = ChapterCatalog.levelSpec(loadedProgress.unlockedLevel)
                    val cacheKey = cacheKeyFor(spec, stageIndex = 1)
                    if (!boardCache.containsKey(cacheKey)) {
                        boardCache[cacheKey] = PuzzleGenerator.generateStage(spec, stageIndex = 1)
                    }
                }
                _startupProgress.value = 1f
                _isInitialized.value = true
            } catch (e: Exception) {
                _startupError.value = e.localizedMessage ?: "Startup error"
            }
        }
    }

    private fun cacheKeyFor(spec: LevelSpec, stageIndex: Int): Long =
        spec.seed * 1009L + spec.globalLevelNumber * 17L + spec.gameMode.ordinal * 7L + stageIndex

    fun selectChapter(index: Int) {
        _selectedChapterIndex.value = index.coerceIn(0, ChapterCatalog.TOTAL_CHAPTERS - 1)
    }

    fun onAppResume() {
        soundEngine.onResume()
        val s = _gameplay.value
        if (s.boardState != null && !s.isPaused && !s.isCompleted && !s.showOutOfMoves && !s.showTimeExpired) {
            startTimer()
        }
    }

    fun onAppPause() {
        soundEngine.onPause()
        stopTimer()
        persistCurrentSession()
    }

    fun setGameplayAudioMode(inGameplay: Boolean) {
        soundEngine.setScreenMode(inGameplay)
    }

    fun startLevel(globalLevelNumber: Int) {
        loadSpec(ChapterCatalog.levelSpec(globalLevelNumber))
    }

    fun startMode(mode: GameMode, stageNumber: Int = 1) {
        if (mode == GameMode.DAILY) {
            startDailyChallenge()
        } else if (mode == GameMode.CLASSIC) {
            startLevel(progress.value.unlockedLevel)
        } else {
            val savedCount = (progress.value.modeClearedCounts[mode.name] ?: 0) + 1
            val stage = if (stageNumber == 1) savedCount else stageNumber
            loadSpec(ChapterCatalog.modeSpec(mode, stage))
        }
    }

    fun startDailyChallenge(dateKey: String = ChapterCatalog.todayDateKey()) {
        loadSpec(ChapterCatalog.dailySpec(dateKey))
    }

    fun resumeSavedSession() {
        stageAdvanceJob?.cancel()
        stopTimer()
        comboDecayJob?.cancel()
        viewModelScope.launch {
            val saved = repository.loadActiveSession() ?: run {
                startLevel(progress.value.unlockedLevel)
                return@launch
            }
            val spec = when {
                saved.isDaily && saved.dailyDateKey != null -> ChapterCatalog.dailySpec(saved.dailyDateKey)
                saved.gameMode != GameMode.CLASSIC -> ChapterCatalog.modeSpec(saved.gameMode, saved.modeStage)
                else -> ChapterCatalog.levelSpec(saved.levelNumber)
            }
            val rawRem = saved.boardState.timeLimitSeconds?.let { limit ->
                limit + saved.boardState.bonusSecondsEarned - saved.elapsedSeconds
            }
            val timeExpired = rawRem != null && rawRem <= 0
            val outOfMoves = saved.boardState.isOutOfMoves
            val remTime = rawRem?.coerceAtLeast(0)
            escapingIds.clear()
            _gameplay.value = GameplayUiState(
                isLoading = false,
                levelSpec = spec,
                boardState = saved.boardState,
                elapsedSeconds = saved.elapsedSeconds,
                timeRemainingSeconds = remTime,
                canResumeSavedSession = !outOfMoves && !timeExpired,
                activeMechanicTip = detectFeaturedMechanic(spec, saved.boardState),
                activeSpecialTipText = detectSpecialBannerTip(spec, saved.boardState),
                showOutOfMoves = outOfMoves,
                showTimeExpired = timeExpired,
                modeStageCounter = saved.modeStage
            )
            if (!outOfMoves && !timeExpired && !saved.boardState.isCompleted) {
                startTimer()
            }
        }
    }

    private fun loadSpec(spec: LevelSpec) {
        stageAdvanceJob?.cancel()
        stopTimer()
        comboDecayJob?.cancel()
        escapingIds.clear()
        _gameplay.value = GameplayUiState(
            isLoading = true,
            levelSpec = spec,
            modeStageCounter = spec.modeLevelIndex.coerceAtLeast(1)
        )

        viewModelScope.launch {
            val board = withContext(Dispatchers.Default) {
                val cacheKey = cacheKeyFor(spec, stageIndex = 1)
                boardCache[cacheKey] ?: PuzzleGenerator.generateStage(spec, stageIndex = 1).also {
                    if (boardCache.size > 48) {
                        boardCache.remove(boardCache.keys.first())
                    }
                    boardCache[cacheKey] = it
                }
            }
            _gameplay.value = GameplayUiState(
                isLoading = false,
                levelSpec = spec,
                boardState = board,
                undoStack = emptyList(),
                elapsedSeconds = 0,
                timeRemainingSeconds = board.timeLimitSeconds,
                isPaused = false,
                hintArrowId = null,
                revealArrowId = null,
                activeMechanicTip = detectFeaturedMechanic(spec, board),
                activeSpecialTipText = detectSpecialBannerTip(spec, board),
                rewardResult = null,
                showOutOfMoves = false,
                showTimeExpired = false,
                canResumeSavedSession = false,
                modeStageCounter = spec.modeLevelIndex.coerceAtLeast(1)
            )
            persistCurrentSession()
            startTimer()
        }
    }

    private fun detectFeaturedMechanic(spec: LevelSpec, board: BoardState): ArrowType? {
        if (spec.featuredMechanic != null) return spec.featuredMechanic
        if (spec.globalLevelNumber <= 12) {
            return board.arrows.firstOrNull { it.type != ArrowType.NORMAL && it.type != ArrowType.LOCKED }?.type
        }
        return null
    }

    private fun detectSpecialBannerTip(spec: LevelSpec, board: BoardState): String? {
        if (spec.globalLevelNumber == 10 || (spec.globalLevelNumber in 32..36 && board.movingObstacles.isNotEmpty())) {
            return "moving_obstacle"
        }
        if (spec.globalLevelNumber in 32..35 && board.arrows.any { it.isHidden }) {
            return "hidden_arrow"
        }
        return null
    }

    fun dismissMechanicTip() {
        _gameplay.update { it.copy(activeMechanicTip = null, activeSpecialTipText = null) }
    }

    fun restartCurrentLevel() {
        val spec = _gameplay.value.levelSpec ?: return
        soundEngine.playButtonClick()
        loadSpec(spec)
    }

    fun onArrowTapped(arrowId: Int) {
        val currentUi = _gameplay.value
        val board = currentUi.boardState ?: return
        if (currentUi.isPaused || currentUi.isCompleted || currentUi.showOutOfMoves ||
            currentUi.showTimeExpired || currentUi.stageTransitionLabel != null
        ) return
        if (arrowId in escapingIds) return

        val arrow = board.arrows.find { it.id == arrowId } ?: return
        val check = ArrowEscapeEngine.checkEscape(board, arrowId)

        when (check) {
            is EscapeCheckResult.CanEscape, is EscapeCheckResult.CanRotate -> {
                val outcome = ArrowEscapeEngine.applyTap(board, arrowId, comboActive = true) ?: return
                val history = currentUi.undoStack + MoveRecord(previousState = board, escapedArrowId = arrowId)

                when (outcome.actionKind) {
                    TapActionOutcome.ActionKind.ROTATED -> {
                        soundEngine.playRotateClick()
                        _events.tryEmit(BoardFeedbackEvent.ArrowRotated(arrow))
                    }
                    TapActionOutcome.ActionKind.STAGE_CRACKED -> {
                        soundEngine.playDoubleStageCrack()
                        _events.tryEmit(BoardFeedbackEvent.DoubleCracked(arrow, outcome.scoreGained))
                        resetComboDecayTimer()
                    }
                    TapActionOutcome.ActionKind.ESCAPED -> {
                        escapingIds.add(arrowId)
                        soundEngine.playArrowEscape(arrow.type, outcome.nextState.comboCount)
                        _events.tryEmit(
                            BoardFeedbackEvent.ArrowEscaping(
                                arrow = arrow,
                                comboCount = outcome.nextState.comboCount,
                                scoreGained = outcome.scoreGained,
                                bonusSeconds = outcome.bonusSecondsAdded
                            )
                        )
                        if (outcome.unlockedArrowIds.isNotEmpty()) {
                            soundEngine.playUnlockBurst()
                            val unlockedPieces = board.arrows.filter { it.id in outcome.unlockedArrowIds }
                            _events.tryEmit(BoardFeedbackEvent.KeyUnlocked(arrow, unlockedPieces))
                        }
                        if (outcome.revealedArrowIds.isNotEmpty()) {
                            _events.tryEmit(BoardFeedbackEvent.ArrowsRevealed(outcome.revealedArrowIds))
                        }
                        if (outcome.blastedArrows.isNotEmpty()) {
                            _events.tryEmit(BoardFeedbackEvent.BombBlasted(arrow, outcome.blastedArrows))
                        }
                        resetComboDecayTimer()
                        viewModelScope.launch {
                            delay(340)
                            escapingIds.remove(arrowId)
                        }
                    }
                }

                val updatedTimeLeft = if (currentUi.timeRemainingSeconds != null && outcome.bonusSecondsAdded > 0) {
                    currentUi.timeRemainingSeconds + outcome.bonusSecondsAdded
                } else {
                    currentUi.timeRemainingSeconds
                }

                _gameplay.update {
                    it.copy(
                        boardState = outcome.nextState,
                        undoStack = history,
                        timeRemainingSeconds = updatedTimeLeft,
                        hintArrowId = if (it.hintArrowId == arrowId) null else it.hintArrowId,
                        revealArrowId = if (it.revealArrowId == arrowId) null else it.revealArrowId,
                        comboWindowActive = outcome.nextState.comboCount >= 2
                    )
                }

                if (outcome.nextState.isCompleted) {
                    if (outcome.nextState.stageIndex < outcome.nextState.totalStages) {
                        advanceToNextStage(outcome.nextState)
                    } else {
                        handleLevelCompleted(outcome.nextState)
                    }
                } else if (outcome.nextState.isOutOfMoves) {
                    stopTimer()
                    _gameplay.update { it.copy(showOutOfMoves = true, canResumeSavedSession = false) }
                    viewModelScope.launch { repository.saveActiveSession(null) }
                } else {
                    persistCurrentSession()
                }
            }

            is EscapeCheckResult.Locked -> {
                soundEngine.playInvalidMove()
                val keyArrow = board.arrows.find { it.id == check.keyArrowId }
                _events.tryEmit(
                    BoardFeedbackEvent.ArrowBlocked(
                        tappedArrowId = arrowId,
                        blockingArrowId = check.keyArrowId,
                        hitPoint = keyArrow?.head,
                        reason = BlockReason.LOCKED
                    )
                )
                _gameplay.update {
                    it.copy(
                        boardState = ArrowEscapeEngine.recordInvalidAttempt(board),
                        comboWindowActive = false
                    )
                }
                persistCurrentSession()
            }

            is EscapeCheckResult.BlockedByBarrier -> {
                soundEngine.playInvalidMove()
                _events.tryEmit(
                    BoardFeedbackEvent.ArrowBlocked(
                        tappedArrowId = arrowId,
                        blockingArrowId = null,
                        hitPoint = check.hitPoint,
                        reason = BlockReason.BARRIER
                    )
                )
                _gameplay.update {
                    it.copy(
                        boardState = ArrowEscapeEngine.recordInvalidAttempt(board),
                        comboWindowActive = false
                    )
                }
                persistCurrentSession()
            }

            is EscapeCheckResult.BlockedByObstacle -> {
                soundEngine.playInvalidMove()
                _events.tryEmit(
                    BoardFeedbackEvent.ArrowBlocked(
                        tappedArrowId = arrowId,
                        blockingArrowId = null,
                        hitPoint = check.hitPoint,
                        reason = BlockReason.OBSTACLE
                    )
                )
                _gameplay.update {
                    it.copy(
                        boardState = ArrowEscapeEngine.recordInvalidAttempt(board),
                        comboWindowActive = false
                    )
                }
                persistCurrentSession()
            }

            is EscapeCheckResult.Blocked -> {
                soundEngine.playInvalidMove()
                _events.tryEmit(
                    BoardFeedbackEvent.ArrowBlocked(
                        tappedArrowId = arrowId,
                        blockingArrowId = check.blockingArrowId,
                        hitPoint = check.hitPoint,
                        reason = BlockReason.ARROW
                    )
                )
                _gameplay.update {
                    it.copy(
                        boardState = ArrowEscapeEngine.recordInvalidAttempt(board),
                        comboWindowActive = false
                    )
                }
                persistCurrentSession()
            }

            EscapeCheckResult.NotFound -> Unit
        }
    }

    private fun advanceToNextStage(completedStageBoard: BoardState) {
        val spec = _gameplay.value.levelSpec ?: return
        val nextStageIndex = completedStageBoard.stageIndex + 1
        val totalStages = completedStageBoard.totalStages
        stageAdvanceJob?.cancel()
        stopTimer()
        escapingIds.clear()
        _events.tryEmit(
            BoardFeedbackEvent.StageCleared(
                completedStage = completedStageBoard.stageIndex,
                nextStage = nextStageIndex,
                totalStages = totalStages
            )
        )
        soundEngine.playUnlockBurst()
        stageAdvanceJob = viewModelScope.launch {
            _gameplay.update {
                it.copy(stageTransitionLabel = "$nextStageIndex / $totalStages")
            }
            val nextRaw = withContext(Dispatchers.Default) {
                val key = cacheKeyFor(spec, nextStageIndex)
                boardCache[key] ?: PuzzleGenerator.generateStage(spec, nextStageIndex).also {
                    if (boardCache.size > 48) boardCache.remove(boardCache.keys.first())
                    boardCache[key] = it
                }
            }
            delay(520L)
            val merged = nextRaw.copy(
                movesTaken = completedStageBoard.movesTaken,
                invalidAttempts = completedStageBoard.invalidAttempts,
                hintsUsed = completedStageBoard.hintsUsed,
                currentScore = completedStageBoard.currentScore,
                comboCount = completedStageBoard.comboCount,
                maxComboAchieved = completedStageBoard.maxComboAchieved,
                specialTriggeredCount = completedStageBoard.specialTriggeredCount,
                bonusSecondsEarned = completedStageBoard.bonusSecondsEarned,
                movesLimit = completedStageBoard.movesLimit?.let { prev -> prev + nextRaw.optimalMoves }
            )
            _gameplay.update {
                it.copy(
                    boardState = merged,
                    undoStack = emptyList(),
                    hintArrowId = null,
                    revealArrowId = null,
                    activeMechanicTip = detectFeaturedMechanic(spec, merged),
                    activeSpecialTipText = detectSpecialBannerTip(spec, merged),
                    stageTransitionLabel = null
                )
            }
            persistCurrentSession()
            startTimer()
        }
    }

    private fun resetComboDecayTimer() {
        comboDecayJob?.cancel()
        comboDecayJob = viewModelScope.launch {
            delay(4500L)
            _gameplay.update { state ->
                val b = state.boardState ?: return@update state
                state.copy(
                    boardState = b.copy(comboCount = 0),
                    comboWindowActive = false
                )
            }
        }
    }

    private fun handleLevelCompleted(finalBoard: BoardState) {
        stageAdvanceJob?.cancel()
        stopTimer()
        comboDecayJob?.cancel()
        val spec = _gameplay.value.levelSpec ?: return
        val elapsed = _gameplay.value.elapsedSeconds.coerceAtLeast(1)
        val arrowsCount = maxOf(finalBoard.movesTaken, spec.targetArrows / 2)
        _gameplay.update { it.copy(stageTransitionLabel = null) }

        viewModelScope.launch {
            soundEngine.playVictory(isBoss = spec.gameMode == GameMode.BOSS)
            var computedReward: LevelRewardResult? = null
            repository.updateProgress { cur ->
                val (updated, reward) = if (spec.isDaily && spec.dailyDateKey != null) {
                    ProgressionCalculator.evaluateDailyCompletion(
                        current = cur,
                        dateKey = spec.dailyDateKey,
                        difficulty = spec.difficulty,
                        arrowsCleared = arrowsCount,
                        elapsedSec = elapsed,
                        invalidAttempts = finalBoard.invalidAttempts,
                        hintsUsed = finalBoard.hintsUsed,
                        boardScore = finalBoard.currentScore,
                        maxCombo = finalBoard.maxComboAchieved,
                        specialsTriggered = finalBoard.specialTriggeredCount
                    )
                } else {
                    ProgressionCalculator.evaluateLevelCompletion(
                        current = cur,
                        levelNumber = spec.globalLevelNumber,
                        difficulty = spec.difficulty,
                        arrowsCleared = arrowsCount,
                        elapsedSec = elapsed,
                        movesTaken = finalBoard.movesTaken,
                        invalidAttempts = finalBoard.invalidAttempts,
                        hintsUsed = finalBoard.hintsUsed,
                        boardScore = finalBoard.currentScore,
                        maxCombo = finalBoard.maxComboAchieved,
                        specialsTriggered = finalBoard.specialTriggeredCount,
                        gameMode = spec.gameMode
                    )
                }
                computedReward = reward
                updated
            }
            repository.saveActiveSession(null)
            delay(280)
            _gameplay.update {
                it.copy(
                    rewardResult = computedReward,
                    canResumeSavedSession = false
                )
            }
            computedReward?.let {
                if (it.coinsEarned > 0) {
                    delay(180)
                    soundEngine.playCoinCollect()
                }
            }
        }
    }

    fun undo() {
        val currentUi = _gameplay.value
        val last = currentUi.undoStack.lastOrNull() ?: return
        if (currentUi.isCompleted) return
        soundEngine.playArrowSelect()
        escapingIds.remove(last.escapedArrowId)
        _gameplay.update {
            it.copy(
                boardState = last.previousState,
                undoStack = it.undoStack.dropLast(1),
                hintArrowId = null,
                revealArrowId = null,
                showOutOfMoves = false,
                showTimeExpired = false
            )
        }
        if (!currentUi.isPaused) startTimer()
        persistCurrentSession()
    }

    fun useHint() {
        val currentUi = _gameplay.value
        val board = currentUi.boardState ?: return
        if (currentUi.isCompleted || currentUi.isPaused) return
        val cost = ProgressionCalculator.HINT_COST_COINS
        if (progress.value.coins < cost && currentUi.hintArrowId == null) {
            soundEngine.playInvalidMove()
            _events.tryEmit(BoardFeedbackEvent.ToastNotEnoughCoins)
            return
        }
        val target = ArrowEscapeEngine.findBestHintArrow(board) ?: return
        soundEngine.playHint()
        val already = currentUi.hintArrowId == target.id
        if (!already) {
            viewModelScope.launch {
                repository.updateProgress {
                    it.copy(coins = (it.coins - cost).coerceAtLeast(0), totalHintsUsed = it.totalHintsUsed + 1)
                }
            }
        }
        val revealedBoard = if (target.isHidden) ArrowEscapeEngine.revealHiddenArrow(board, target.id) else board
        if (target.isHidden) _events.tryEmit(BoardFeedbackEvent.ArrowsRevealed(listOf(target.id)))
        _gameplay.update {
            it.copy(
                boardState = if (!already) revealedBoard.copy(hintsUsed = revealedBoard.hintsUsed + 1) else revealedBoard,
                hintArrowId = target.id
            )
        }
        persistCurrentSession()
    }

    fun useReveal() {
        val currentUi = _gameplay.value
        val board = currentUi.boardState ?: return
        if (currentUi.isCompleted || currentUi.isPaused) return
        val cost = ProgressionCalculator.REVEAL_COST_COINS
        if (progress.value.coins < cost && currentUi.revealArrowId == null) {
            soundEngine.playInvalidMove()
            _events.tryEmit(BoardFeedbackEvent.ToastNotEnoughCoins)
            return
        }
        val target = ArrowEscapeEngine.findBestHintArrow(board) ?: return
        soundEngine.playHint()
        val already = currentUi.revealArrowId == target.id
        if (!already) {
            viewModelScope.launch {
                repository.updateProgress {
                    it.copy(coins = (it.coins - cost).coerceAtLeast(0), totalHintsUsed = it.totalHintsUsed + 1)
                }
            }
        }
        val revealedBoard = if (target.isHidden) ArrowEscapeEngine.revealHiddenArrow(board, target.id) else board
        if (target.isHidden) _events.tryEmit(BoardFeedbackEvent.ArrowsRevealed(listOf(target.id)))
        _gameplay.update {
            it.copy(
                boardState = if (!already) revealedBoard.copy(hintsUsed = revealedBoard.hintsUsed + 1) else revealedBoard,
                hintArrowId = target.id,
                revealArrowId = target.id
            )
        }
        persistCurrentSession()
    }

    fun useShuffle() {
        val currentUi = _gameplay.value
        val board = currentUi.boardState ?: return
        if (!currentUi.canShuffle || currentUi.isPaused) return
        val nextShuffle = currentUi.shuffleCount + 1
        val shuffled = ArrowEscapeEngine.shuffleOrientations(board, System.nanoTime() + nextShuffle * 131L)
        soundEngine.playMenuTransition()
        _events.tryEmit(BoardFeedbackEvent.BoardShuffled)
        _gameplay.update {
            it.copy(boardState = shuffled, hintArrowId = null, revealArrowId = null, shuffleCount = nextShuffle)
        }
        persistCurrentSession()
    }

    fun setPaused(paused: Boolean) {
        if (paused) {
            stopTimer()
            persistCurrentSession()
        } else if (!_gameplay.value.isCompleted && !_gameplay.value.showOutOfMoves && !_gameplay.value.showTimeExpired) {
            startTimer()
        }
        _gameplay.update { it.copy(isPaused = paused) }
    }

    fun leaveGameplay() {
        stageAdvanceJob?.cancel()
        stopTimer()
        comboDecayJob?.cancel()
        _gameplay.update { it.copy(stageTransitionLabel = null) }
        persistCurrentSession()
    }

    fun nextLevel() {
        val currentSpec = _gameplay.value.levelSpec ?: return
        when {
            currentSpec.isDaily -> startLevel(progress.value.unlockedLevel)
            currentSpec.gameMode != GameMode.CLASSIC -> {
                val nextStage = currentSpec.modeLevelIndex + 1
                loadSpec(ChapterCatalog.modeSpec(currentSpec.gameMode, nextStage))
            }
            else -> {
                val next = (currentSpec.globalLevelNumber + 1).coerceAtMost(ChapterCatalog.TOTAL_LEVELS)
                adController.maybeShowInterstitialAfterLevel(currentSpec.globalLevelNumber) {
                    startLevel(next)
                }
            }
        }
    }

    // --- Missions & Weekly Claiming ---
    fun claimDailyMission(missionId: String) {
        val mission = MissionCatalog.dailyMissions.find { it.id == missionId } ?: return
        val p = progress.value
        if (missionId in p.claimedMissionsToday || p.missionProgress(missionId) < mission.target) return
        soundEngine.playCoinCollect()
        viewModelScope.launch {
            repository.updateProgress { cur ->
                cur.copy(
                    coins = cur.coins + mission.coinReward,
                    xp = cur.xp + mission.xpReward,
                    claimedMissionsToday = cur.claimedMissionsToday + missionId
                )
            }
        }
    }

    fun claimWeeklyChallenge() {
        val weekly = MissionCatalog.weeklyChallenge
        val p = progress.value
        if (p.weeklyClaimed || p.weeklyClears < weekly.target) return
        soundEngine.playCoinCollect()
        viewModelScope.launch {
            repository.updateProgress { cur ->
                cur.copy(
                    coins = cur.coins + weekly.coinReward,
                    xp = cur.xp + weekly.xpReward,
                    weeklyClaimed = true
                )
            }
        }
    }

    fun claimDailyLoginReward(): Boolean {
        val today = ChapterCatalog.todayDateKey()
        if (!progress.value.canClaimDailyLogin(today)) return false
        soundEngine.playCoinCollect()
        viewModelScope.launch {
            repository.updateProgress { cur ->
                ProgressionCalculator.evaluateDailyLoginClaim(cur, today)?.first ?: cur
            }
        }
        return true
    }

    fun claimMilestone(levelTarget: Int): Boolean {
        val p = progress.value
        if (levelTarget in p.claimedMilestones || p.completedLevelsCount < levelTarget) return false
        if (ProgressionCalculator.evaluateMilestoneClaim(p, levelTarget) == null) return false
        soundEngine.playCoinCollect()
        viewModelScope.launch {
            repository.updateProgress { cur ->
                ProgressionCalculator.evaluateMilestoneClaim(cur, levelTarget)?.first ?: cur
            }
        }
        return true
    }

    // --- Settings & Cosmetic Shop ---
    fun setMusicVolume(v: Float) = viewModelScope.launch { repository.updateSettings { it.copy(musicVolume = v) } }
    fun setSfxVolume(v: Float) = viewModelScope.launch { repository.updateSettings { it.copy(sfxVolume = v) } }
    fun setVibration(e: Boolean) = viewModelScope.launch { repository.updateSettings { it.copy(vibrationEnabled = e) } }
    fun setHaptics(e: Boolean) = viewModelScope.launch { repository.updateSettings { it.copy(hapticsEnabled = e) } }
    fun setLeftHanded(e: Boolean) = viewModelScope.launch { repository.updateSettings { it.copy(leftHandedControls = e) } }
    fun setDarkMode(e: Boolean) = viewModelScope.launch { repository.updateSettings { it.copy(darkMode = e) } }
    fun setLanguage(code: String) = viewModelScope.launch { repository.updateSettings { it.copy(languageCode = code) } }

    fun setPlayerName(name: String): Boolean {
        val cleaned = name.trim().take(24)
        if (cleaned.isEmpty()) return false
        viewModelScope.launch {
            repository.updateSettings { it.copy(playerName = cleaned) }
        }
        return true
    }

    fun completeNameOnboarding(name: String): Boolean {
        val cleaned = name.trim().take(24)
        if (cleaned.isEmpty()) return false
        _hasCompletedOnboarding.value = true
        viewModelScope.launch {
            repository.updateSettings {
                it.copy(playerName = cleaned, hasCompletedNameOnboarding = true)
            }
        }
        return true
    }

    fun selectOrPurchaseArrowTheme(themeId: String): Boolean {
        val spec = CosmeticsCatalog.arrowTheme(themeId)
        val p = progress.value
        if (themeId in p.purchasedArrowThemes) {
            soundEngine.playButtonClick()
            viewModelScope.launch { repository.updateSettings { it.copy(selectedArrowThemeId = themeId) } }
            return true
        }
        if (p.coins < spec.costCoins) {
            soundEngine.playInvalidMove()
            return false
        }
        soundEngine.playCoinCollect()
        viewModelScope.launch {
            repository.updateProgress {
                it.copy(coins = (it.coins - spec.costCoins).coerceAtLeast(0), purchasedArrowThemes = it.purchasedArrowThemes + themeId)
            }
            repository.updateSettings { it.copy(selectedArrowThemeId = themeId) }
        }
        return true
    }

    fun selectOrPurchaseBoardTheme(themeId: String): Boolean {
        val spec = CosmeticsCatalog.boardTheme(themeId)
        val p = progress.value
        if (themeId in p.purchasedBoardThemes) {
            soundEngine.playButtonClick()
            viewModelScope.launch { repository.updateSettings { it.copy(selectedBoardThemeId = themeId) } }
            return true
        }
        if (p.coins < spec.costCoins) {
            soundEngine.playInvalidMove()
            return false
        }
        soundEngine.playCoinCollect()
        viewModelScope.launch {
            repository.updateProgress {
                it.copy(coins = (it.coins - spec.costCoins).coerceAtLeast(0), purchasedBoardThemes = it.purchasedBoardThemes + themeId)
            }
            repository.updateSettings { it.copy(selectedBoardThemeId = themeId) }
        }
        return true
    }

    fun selectOrPurchaseArrowSkin(skinId: String): Boolean {
        val spec = CosmeticsCatalog.arrowSkin(skinId)
        val p = progress.value
        if (skinId in p.purchasedArrowSkins) {
            soundEngine.playButtonClick()
            viewModelScope.launch { repository.updateSettings { it.copy(selectedArrowSkinId = skinId) } }
            return true
        }
        if (p.coins < spec.costCoins) {
            soundEngine.playInvalidMove()
            return false
        }
        soundEngine.playCoinCollect()
        viewModelScope.launch {
            repository.updateProgress {
                it.copy(coins = (it.coins - spec.costCoins).coerceAtLeast(0), purchasedArrowSkins = it.purchasedArrowSkins + skinId)
            }
            repository.updateSettings { it.copy(selectedArrowSkinId = skinId) }
        }
        return true
    }

    fun resetAllProgress() {
        stageAdvanceJob?.cancel()
        stopTimer()
        comboDecayJob?.cancel()
        boardCache.clear()
        escapingIds.clear()
        viewModelScope.launch {
            repository.resetAllProgress()
            _gameplay.value = GameplayUiState(canResumeSavedSession = false)
            _selectedChapterIndex.value = 0
        }
    }

    private fun startTimer() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val cur = _gameplay.value
                if (cur.isPaused || cur.isCompleted || cur.showOutOfMoves || cur.showTimeExpired || cur.boardState == null) {
                    continue
                }
                val newElapsed = cur.elapsedSeconds + 1
                val rem = cur.timeRemainingSeconds?.minus(1)
                if (rem != null && rem <= 0) {
                    soundEngine.playInvalidMove()
                    stopTimer()
                    _gameplay.update {
                        it.copy(
                            elapsedSeconds = newElapsed,
                            timeRemainingSeconds = 0,
                            showTimeExpired = true,
                            canResumeSavedSession = false
                        )
                    }
                    viewModelScope.launch { repository.saveActiveSession(null) }
                } else {
                    _gameplay.update {
                        it.copy(
                            elapsedSeconds = newElapsed,
                            timeRemainingSeconds = rem
                        )
                    }
                }
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun persistCurrentSession() {
        val cur = _gameplay.value
        val spec = cur.levelSpec ?: return
        val board = cur.boardState ?: return
        if (board.isCompleted || cur.isCompleted || cur.showOutOfMoves || cur.showTimeExpired || board.isOutOfMoves) return
        viewModelScope.launch {
            repository.saveActiveSession(
                SavedGameSession(
                    isDaily = spec.isDaily,
                    levelNumber = spec.globalLevelNumber,
                    dailyDateKey = spec.dailyDateKey,
                    elapsedSeconds = cur.elapsedSeconds,
                    boardState = board,
                    gameMode = spec.gameMode,
                    modeStage = cur.modeStageCounter
                )
            )
            _gameplay.update { it.copy(canResumeSavedSession = true) }
        }
    }

    override fun onCleared() {
        stageAdvanceJob?.cancel()
        stopTimer()
        comboDecayJob?.cancel()
        soundEngine.onPause()
        super.onCleared()
    }
}
