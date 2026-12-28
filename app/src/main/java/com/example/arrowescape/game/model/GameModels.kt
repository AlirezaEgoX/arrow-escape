package com.example.arrowescape.game.model

/**
 * Cardinal escape directions for directional arrow pieces.
 */
enum class Direction(val dRow: Int, val dCol: Int) {
    UP(-1, 0),
    DOWN(1, 0),
    LEFT(0, -1),
    RIGHT(0, 1);

    fun opposite(): Direction = when (this) {
        UP -> DOWN
        DOWN -> UP
        LEFT -> RIGHT
        RIGHT -> LEFT
    }

    fun rotateClockwise(): Direction = when (this) {
        UP -> RIGHT
        RIGHT -> DOWN
        DOWN -> LEFT
        LEFT -> UP
    }

    fun perpendiculars(): List<Direction> = when (this) {
        UP, DOWN -> listOf(LEFT, RIGHT)
        LEFT, RIGHT -> listOf(UP, DOWN)
    }

    companion object {
        fun fromDelta(dRow: Int, dCol: Int): Direction? = when {
            dRow == -1 && dCol == 0 -> UP
            dRow == 1 && dCol == 0 -> DOWN
            dRow == 0 && dCol == -1 -> LEFT
            dRow == 0 && dCol == 1 -> RIGHT
            else -> null
        }
    }
}

/**
 * Immutable cell coordinate on the puzzle grid.
 */
data class GridPoint(val row: Int, val col: Int) {
    fun step(direction: Direction): GridPoint =
        GridPoint(row + direction.dRow, col + direction.dCol)

    fun isAdjacentTo(other: GridPoint): Boolean {
        val dist = kotlin.math.abs(row - other.row) + kotlin.math.abs(col - other.col)
        return dist == 1
    }
}

/**
 * Distinct functional arrow mechanics introduced gradually in Arrow Escape 2.0.
 */
enum class ArrowType {
    NORMAL,   // Standard directional arrow
    LOCKED,   // Locked until its matching KEY arrow (same lockGroup) escapes
    KEY,      // Unlocks all LOCKED arrows sharing its lockGroup on escape
    DOUBLE,   // Two-stage shielded arrow: 1st valid tap sheds outer shell, 2nd launches core
    GHOST,    // Holographic arrow that phases right through Ghost Barrier cells
    ROTATING, // Single-cell orbital turntable: rotates 90° CW if blocked, escapes if clear
    TIMER,    // Adds +8s bonus time on escape in timed challenges
    BOMB      // Emits a shockwave on escape clearing up to 2 nearby eligible arrows
}

/**
 * A single arrow occupying a connected path of cells from tail (first) to head (last).
 */
data class ArrowPiece(
    val id: Int,
    val path: List<GridPoint>,
    val direction: Direction,
    val colorVariant: Int = 0,
    val isPriority: Boolean = false,
    val type: ArrowType = ArrowType.NORMAL,
    val lockGroup: Int = 0,            // Pairs KEY and LOCKED arrows (1, 2, ...)
    val isLocked: Boolean = false,     // Active lock state on LOCKED arrows
    val chargesRemaining: Int = 1,     // 2 for fresh DOUBLE arrows, 1 otherwise
    val targetRotationTurns: Int = 0,  // Optional metadata for generator/hints
    val isHidden: Boolean = false      // Veiled arrow revealed by nearby escape or hint
) {
    val head: GridPoint get() = path.last()
    val tail: GridPoint get() = path.first()
    val length: Int get() = path.size
}

/**
 * Deterministic sliding blocker rail that steps 1 cell along [track] after every valid player move.
 * Only GHOST arrows can phase through a moving obstacle's occupied cell.
 */
data class MovingObstacle(
    val id: Int,
    val track: List<GridPoint>,
    val currentIndex: Int = 0,
    val directionSign: Int = 1
) {
    val currentCell: GridPoint
        get() = track[currentIndex.coerceIn(0, track.lastIndex)]

    fun stepped(): MovingObstacle {
        if (track.size <= 1) return this
        var nextIdx = currentIndex + directionSign
        var nextSign = directionSign
        if (nextIdx >= track.size) {
            nextSign = -1
            nextIdx = (track.size - 2).coerceAtLeast(0)
        } else if (nextIdx < 0) {
            nextSign = 1
            nextIdx = minOf(1, track.lastIndex)
        }
        return copy(currentIndex = nextIdx, directionSign = nextSign)
    }
}

/**
 * 9-tier difficulty system across all 600 campaign levels, modes, and daily challenges.
 */
enum class Difficulty(val starWeight: Int, val baseCoinReward: Int, val baseXpReward: Int) {
    TUTORIAL(1, 18, 30),       // Levels 1–10
    NORMAL(2, 26, 45),         // Levels 11–30
    CHALLENGING(3, 38, 65),    // Levels 31–60
    HARD(4, 54, 90),           // Levels 61–100
    VERY_HARD(5, 72, 118),     // Levels 101–200
    EXPERT(6, 94, 150),        // Levels 201–300
    EXTREME(7, 120, 190),      // Levels 301–400
    MASTER(8, 152, 240),       // Levels 401–500
    INSANE(9, 195, 310)        // Levels 501+
}

/**
 * Special playable rule modes in Arrow Escape 2.0.
 */
enum class GameMode {
    CLASSIC,
    MOVE_LIMIT,
    TIME_ATTACK,
    PERFECT_ESCAPE,
    CHAIN_REACTION,
    BOSS,
    DAILY
}

/**
 * Optional board modifier (preserved for backward compatibility with v1 data).
 */
enum class ChallengeMode {
    STANDARD,
    LIMITED_MOVES,
    SHUFFLE_ALLOWED
}

/**
 * Immutable board snapshot representing current puzzle play state.
 */
data class BoardState(
    val rows: Int,
    val cols: Int,
    val arrows: List<ArrowPiece>,
    val movesTaken: Int = 0,
    val invalidAttempts: Int = 0,
    val hintsUsed: Int = 0,
    val movesLimit: Int? = null,
    val timeLimitSeconds: Int? = null,
    val challengeMode: ChallengeMode = ChallengeMode.STANDARD,
    val gameMode: GameMode = GameMode.CLASSIC,
    val disabledCells: Set<GridPoint> = emptySet(), // Non-rectangular void cutouts
    val barrierCells: Set<GridPoint> = emptySet(),  // Ghost barriers (only GHOST passes)
    val movingObstacles: List<MovingObstacle> = emptyList(), // Sliding blockers stepped per move
    val optimalMoves: Int = 0,
    val currentScore: Int = 0,
    val comboCount: Int = 0,
    val maxComboAchieved: Int = 0,
    val specialTriggeredCount: Int = 0,
    val bonusSecondsEarned: Int = 0,
    val difficultyRating: Int = 1,                  // 1..10 calibrated from solver metrics
    val stageIndex: Int = 1,                        // Current stage (1-based) in multi-stage levels
    val totalStages: Int = 1                        // Total stages in this level
) {
    val isCompleted: Boolean get() = arrows.isEmpty()

    val remainingMoves: Int?
        get() = movesLimit?.let { (it - movesTaken).coerceAtLeast(0) }

    val isOutOfMoves: Boolean
        get() = movesLimit != null && movesTaken >= movesLimit && arrows.isNotEmpty()

    fun activeObstacleCells(): Set<GridPoint> =
        if (movingObstacles.isEmpty()) emptySet()
        else movingObstacles.mapTo(HashSet(movingObstacles.size * 2)) { it.currentCell }

    fun occupancyMap(): Map<GridPoint, Int> {
        val map = HashMap<GridPoint, Int>(arrows.sumOf { it.path.size } * 2)
        for (arrow in arrows) {
            for (pt in arrow.path) {
                map[pt] = arrow.id
            }
        }
        return map
    }
}

/**
 * Result of checking what happens if the player taps an arrow right now.
 */
sealed interface EscapeCheckResult {
    data object CanEscape : EscapeCheckResult
    data object CanRotate : EscapeCheckResult
    data class Locked(val lockGroup: Int, val keyArrowId: Int?) : EscapeCheckResult
    data class BlockedByBarrier(val hitPoint: GridPoint) : EscapeCheckResult
    data class BlockedByObstacle(val obstacleId: Int, val hitPoint: GridPoint) : EscapeCheckResult
    data class Blocked(val blockingArrowId: Int, val hitPoint: GridPoint) : EscapeCheckResult
    data object NotFound : EscapeCheckResult
}

/**
 * Outcome emitted after applying a valid arrow tap (escape, stage crack, rotate, bomb blast).
 */
data class TapActionOutcome(
    val nextState: BoardState,
    val actedArrow: ArrowPiece,
    val actionKind: ActionKind,
    val unlockedArrowIds: List<Int> = emptyList(),
    val revealedArrowIds: List<Int> = emptyList(),
    val blastedArrows: List<ArrowPiece> = emptyList(),
    val bonusSecondsAdded: Int = 0,
    val scoreGained: Int = 0
) {
    enum class ActionKind {
        ESCAPED,
        STAGE_CRACKED, // First tap of a DOUBLE arrow
        ROTATED        // ROTATING turntable spun 90° clockwise
    }
}

/**
 * Detailed difficulty telemetry computed by the solver.
 */
data class DifficultyMetrics(
    val minSolutionMoves: Int,
    val initialBranchingFactor: Int,
    val dependencyDepth: Int,
    val decoyCount: Int,
    val specialMechanicsCount: Int,
    val complexityScore: Int,
    val hiddenCount: Int = 0,
    val movingObstacleCount: Int = 0,
    val rating: Int = 1
)

/**
 * Metadata and deterministic recipe for a playable level.
 */
data class LevelSpec(
    val globalLevelNumber: Int,
    val chapterIndex: Int, // 0..23
    val levelInChapter: Int, // 1..25
    val rows: Int,
    val cols: Int,
    val targetArrows: Int,
    val maxArrowLength: Int,
    val bendChance: Float,
    val difficulty: Difficulty,
    val seed: Long,
    val challengeMode: ChallengeMode = ChallengeMode.STANDARD,
    val gameMode: GameMode = GameMode.CLASSIC,
    val moveBuffer: Int = 0,
    val timeLimitSeconds: Int? = null,
    val isDaily: Boolean = false,
    val dailyDateKey: String? = null,
    val modeLevelIndex: Int = 0,
    val featuredMechanic: ArrowType? = null,
    val stageCount: Int = 1
)

/**
 * Metadata describing one of the 10 themed chapters (50 levels each = 500 levels).
 */
data class ChapterSpec(
    val index: Int,
    val code: String,
    val titleEn: String,
    val titleFa: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleFa: String,
    val subtitleAr: String,
    val difficulty: Difficulty,
    val levelCount: Int = 50,
    val accentHex: Long,
    val secondaryAccentHex: Long,
    val unlockStarsRequired: Int
) {
    fun localizedTitle(lang: String): String = when (lang) {
        "fa" -> titleFa
        "ar" -> titleAr
        else -> titleEn
    }

    fun localizedSubtitle(lang: String): String = when (lang) {
        "fa" -> subtitleFa
        "ar" -> subtitleAr
        else -> subtitleEn
    }
}

/**
 * Result emitted by the puzzle solver.
 */
data class SolutionResult(
    val isSolvable: Boolean,
    val escapeOrder: List<Int>,
    val initialFreeCount: Int,
    val maxDependencyDepth: Int,
    val totalMovesRequired: Int = escapeOrder.size,
    val metrics: DifficultyMetrics = DifficultyMetrics(
        minSolutionMoves = escapeOrder.size,
        initialBranchingFactor = initialFreeCount,
        dependencyDepth = maxDependencyDepth,
        decoyCount = 0,
        specialMechanicsCount = 0,
        complexityScore = escapeOrder.size * 10
    )
)

/**
 * Undo history entry containing the prior board state snapshot.
 */
data class MoveRecord(
    val previousState: BoardState,
    val escapedArrowId: Int
)
