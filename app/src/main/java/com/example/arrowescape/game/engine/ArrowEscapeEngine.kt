package com.example.arrowescape.game.engine

import com.example.arrowescape.game.model.ArrowPiece
import com.example.arrowescape.game.model.ArrowType
import com.example.arrowescape.game.model.BoardState
import com.example.arrowescape.game.model.Direction
import com.example.arrowescape.game.model.EscapeCheckResult
import com.example.arrowescape.game.model.GridPoint
import com.example.arrowescape.game.model.TapActionOutcome
import kotlin.math.abs
import kotlin.random.Random

/**
 * Core deterministic rules engine for Arrow Escape (STING GAMES edition).
 * Supports all 8 arrow types, Ghost Barriers, Void Cutouts, Moving Obstacles,
 * Hidden veiled arrows, Bomb chain blasts, Key->Lock unlocks, Double 2-stage arrows,
 * Rotating turntables, Timer bonuses, and live combo scoring.
 */
object ArrowEscapeEngine {

    const val TIMER_BONUS_SECONDS = 8
    const val BOMB_MAX_CLEARS = 2
    const val MAX_COMBO_MULTIPLIER = 8
    const val HIDDEN_REVEAL_MANHATTAN_RADIUS = 2

    fun isInBounds(point: GridPoint, rows: Int, cols: Int): Boolean =
        point.row in 0 until rows && point.col in 0 until cols

    fun forwardRay(head: GridPoint, direction: Direction, rows: Int, cols: Int): List<GridPoint> {
        val ray = mutableListOf<GridPoint>()
        var cursor = head.step(direction)
        while (isInBounds(cursor, rows, cols)) {
            ray.add(cursor)
            cursor = cursor.step(direction)
        }
        return ray
    }

    /**
     * Checks geometric validity of an individual arrow against bounds,
     * disabled void cells, contiguity, alignment, and self-blocking.
     */
    fun isArrowGeometryValid(
        arrow: ArrowPiece,
        rows: Int,
        cols: Int,
        disabledCells: Set<GridPoint> = emptySet(),
        barrierCells: Set<GridPoint> = emptySet()
    ): Boolean {
        if (arrow.path.isEmpty()) return false
        if (arrow.type == ArrowType.ROTATING && arrow.path.size != 1) return false

        val seen = HashSet<GridPoint>()
        for (i in arrow.path.indices) {
            val pt = arrow.path[i]
            if (!isInBounds(pt, rows, cols)) return false
            if (pt in disabledCells || pt in barrierCells) return false
            if (!seen.add(pt)) return false
            if (i > 0 && !arrow.path[i - 1].isAdjacentTo(pt)) return false
        }
        if (arrow.path.size >= 2) {
            val prev = arrow.path[arrow.path.lastIndex - 1]
            val head = arrow.path.last()
            val implied = Direction.fromDelta(head.row - prev.row, head.col - prev.col)
            if (implied != arrow.direction) return false
        }
        val ray = forwardRay(arrow.head, arrow.direction, rows, cols)
        return ray.none { it in seen }
    }

    fun isBoardGeometryValid(state: BoardState): Boolean {
        if (state.rows <= 0 || state.cols <= 0) return false
        val occupied = HashSet<GridPoint>()
        val ids = HashSet<Int>()
        for (arrow in state.arrows) {
            if (!ids.add(arrow.id)) return false
            if (!isArrowGeometryValid(arrow, state.rows, state.cols, state.disabledCells, state.barrierCells)) {
                return false
            }
            for (pt in arrow.path) {
                if (!occupied.add(pt)) return false
            }
        }
        val obsIds = HashSet<Int>()
        val obsCells = HashSet<GridPoint>()
        for (obs in state.movingObstacles) {
            if (!obsIds.add(obs.id)) return false
            if (obs.track.isEmpty()) return false
            for (i in obs.track.indices) {
                val pt = obs.track[i]
                if (!isInBounds(pt, state.rows, state.cols)) return false
                if (pt in state.disabledCells || pt in state.barrierCells) return false
                if (pt in occupied) return false
                if (!obsCells.add(pt)) return false
                if (i > 0 && !obs.track[i - 1].isAdjacentTo(pt)) return false
            }
        }
        return true
    }

    /**
     * Evaluates what happens if the player taps [arrowId] on [state].
     */
    fun checkEscape(state: BoardState, arrowId: Int): EscapeCheckResult {
        val arrow = state.arrows.find { it.id == arrowId } ?: return EscapeCheckResult.NotFound
        if (arrow.type == ArrowType.LOCKED && arrow.isLocked) {
            val keyArrow = state.arrows.find {
                it.type == ArrowType.KEY && it.lockGroup == arrow.lockGroup
            }
            return EscapeCheckResult.Locked(arrow.lockGroup, keyArrow?.id)
        }

        val occupancy = state.occupancyMap()
        val obstacleByCell = if (state.movingObstacles.isEmpty()) emptyMap()
        else state.movingObstacles.associateBy { it.currentCell }

        var cursor = arrow.head.step(arrow.direction)
        while (isInBounds(cursor, state.rows, state.cols)) {
            if (cursor in state.barrierCells && arrow.type != ArrowType.GHOST) {
                return if (arrow.type == ArrowType.ROTATING) {
                    EscapeCheckResult.CanRotate
                } else {
                    EscapeCheckResult.BlockedByBarrier(cursor)
                }
            }
            val obs = obstacleByCell[cursor]
            if (obs != null && arrow.type != ArrowType.GHOST) {
                return if (arrow.type == ArrowType.ROTATING) {
                    EscapeCheckResult.CanRotate
                } else {
                    EscapeCheckResult.BlockedByObstacle(obs.id, cursor)
                }
            }
            val occupantId = occupancy[cursor]
            if (occupantId != null && occupantId != arrow.id) {
                return if (arrow.type == ArrowType.ROTATING) {
                    EscapeCheckResult.CanRotate
                } else {
                    EscapeCheckResult.Blocked(occupantId, cursor)
                }
            }
            cursor = cursor.step(arrow.direction)
        }
        return EscapeCheckResult.CanEscape
    }

    internal fun isRayClearForArrow(
        arrow: ArrowPiece,
        rows: Int,
        cols: Int,
        occupancy: Map<GridPoint, Int>,
        barrierCells: Set<GridPoint>,
        directionOverride: Direction = arrow.direction,
        obstacleCells: Set<GridPoint> = emptySet()
    ): Boolean {
        if (arrow.type == ArrowType.LOCKED && arrow.isLocked) return false
        var cursor = arrow.head.step(directionOverride)
        while (isInBounds(cursor, rows, cols)) {
            if (cursor in barrierCells && arrow.type != ArrowType.GHOST) return false
            if (cursor in obstacleCells && arrow.type != ArrowType.GHOST) return false
            val occupant = occupancy[cursor]
            if (occupant != null && occupant != arrow.id) return false
            cursor = cursor.step(directionOverride)
        }
        return true
    }

    /**
     * Returns all arrows that can currently escape directly (ignoring rotating spins).
     */
    fun findEscapableArrows(state: BoardState): List<ArrowPiece> {
        val occupancy = state.occupancyMap()
        val obstacles = state.activeObstacleCells()
        return state.arrows.filter {
            isRayClearForArrow(it, state.rows, state.cols, occupancy, state.barrierCells, obstacleCells = obstacles)
        }
    }

    /**
     * Selects the smartest hint arrow: prefers Key arrows, Bomb arrows, Timer arrows,
     * arrows that unlock the most blocked pieces, and Rotating arrows close to clear.
     */
    fun findBestHintArrow(state: BoardState): ArrowPiece? {
        val escapable = findEscapableArrows(state)
        if (escapable.isNotEmpty()) {
            val baseFree = escapable.size - 1
            return escapable.maxByOrNull { candidate ->
                val typePriority = when (candidate.type) {
                    ArrowType.KEY -> 500
                    ArrowType.TIMER -> 420
                    ArrowType.BOMB -> 380
                    ArrowType.GHOST -> 240
                    ArrowType.DOUBLE -> 180
                    else -> 100
                }
                val unlockedCount = if (candidate.type == ArrowType.KEY) {
                    state.arrows.count { it.isLocked && it.lockGroup == candidate.lockGroup }
                } else 0
                val simArrows = state.arrows.filterNot { it.id == candidate.id }.map {
                    if (candidate.type == ArrowType.KEY && it.isLocked && it.lockGroup == candidate.lockGroup) {
                        it.copy(isLocked = false)
                    } else it
                }
                val nextObs = state.movingObstacles.map { it.stepped() }
                val afterFree = findEscapableArrows(state.copy(arrows = simArrows, movingObstacles = nextObs)).size - baseFree
                val hiddenBonus = if (candidate.isHidden) -120 else 0
                typePriority + hiddenBonus + unlockedCount * 200 + afterFree * 80 + candidate.length
            }
        }
        // No directly escapable arrow -> recommend a ROTATING arrow that can turn free!
        val occupancy = state.occupancyMap()
        val obstacles = state.activeObstacleCells()
        return state.arrows.firstOrNull { arrow ->
            arrow.type == ArrowType.ROTATING &&
                !arrow.isLocked &&
                Direction.entries.any { dir ->
                    dir != arrow.direction &&
                        isRayClearForArrow(arrow, state.rows, state.cols, occupancy, state.barrierCells, dir, obstacles)
                }
        } ?: state.arrows.firstOrNull { it.type == ArrowType.ROTATING && !it.isLocked }
    }

    private fun hasAnyActionableMove(state: BoardState): Boolean {
        if (findEscapableArrows(state).isNotEmpty()) return true
        val occupancy = state.occupancyMap()
        val obstacles = state.activeObstacleCells()
        return state.arrows.any { arrow ->
            arrow.type == ArrowType.ROTATING &&
                !arrow.isLocked &&
                Direction.entries.any { dir ->
                    dir != arrow.direction &&
                        isRayClearForArrow(arrow, state.rows, state.cols, occupancy, state.barrierCells, dir, obstacles)
                }
        }
    }

    /**
     * Prevents unfair parity softlocks where a player's valid move order leaves every
     * remaining arrow blocked solely by a stationary shutter: if zero legal moves
     * remain after stepping moving obstacles once, continue cycling the shutters along
     * their tracks until at least one arrow is unlocked (bounded to one full cycle).
     */
    private fun autoAdvanceFrozenObstacles(state: BoardState): BoardState {
        if (state.arrows.isEmpty() || state.movingObstacles.isEmpty()) return state
        if (hasAnyActionableMove(state)) return state

        var current = state.movingObstacles
        val maxCycle = state.movingObstacles.maxOf { (it.track.size * 2).coerceAtLeast(2) }.coerceAtMost(16)
        repeat(maxCycle) {
            current = current.map { it.stepped() }
            val candidate = state.copy(movingObstacles = current)
            if (hasAnyActionableMove(candidate)) {
                return candidate
            }
        }
        return state
    }

    /**
     * Uncovers a single hidden arrow (used by Hint/Reveal power-up).
     */
    fun revealHiddenArrow(state: BoardState, arrowId: Int): BoardState =
        state.copy(
            arrows = state.arrows.map { if (it.id == arrowId && it.isHidden) it.copy(isHidden = false) else it }
        )

    /**
     * Applies a player tap to [arrowId] handling every special arrow rule,
     * moving obstacle stepping, hidden arrow reveals, combo scoring, Key unlocks,
     * Bomb chain blasts, Double stage crack, and Rotation!
     */
    fun applyTap(state: BoardState, arrowId: Int, comboActive: Boolean = true): TapActionOutcome? {
        if (state.isOutOfMoves) return null
        val arrow = state.arrows.find { it.id == arrowId } ?: return null
        val check = checkEscape(state, arrowId)
        val steppedObstacles = state.movingObstacles.map { it.stepped() }

        return when (check) {
            is EscapeCheckResult.CanRotate -> {
                val rotated = arrow.copy(direction = arrow.direction.rotateClockwise(), isHidden = false)
                val updatedArrows = state.arrows.map { if (it.id == arrow.id) rotated else it }
                val next = autoAdvanceFrozenObstacles(
                    state.copy(
                        arrows = updatedArrows,
                        movingObstacles = steppedObstacles,
                        movesTaken = state.movesTaken + 1,
                        specialTriggeredCount = state.specialTriggeredCount + 1
                    )
                )
                TapActionOutcome(
                    nextState = next,
                    actedArrow = arrow,
                    actionKind = TapActionOutcome.ActionKind.ROTATED,
                    scoreGained = 15
                )
            }

            is EscapeCheckResult.CanEscape -> {
                val newCombo = if (comboActive) state.comboCount + 1 else 1
                val comboMult = newCombo.coerceIn(1, MAX_COMBO_MULTIPLIER)

                // DOUBLE arrow stage 1: fires outer energy shell, remains with 1 charge!
                if (arrow.type == ArrowType.DOUBLE && arrow.chargesRemaining > 1) {
                    val cracked = arrow.copy(chargesRemaining = arrow.chargesRemaining - 1, isHidden = false)
                    val updatedArrows = state.arrows.map { if (it.id == arrow.id) cracked else it }
                    val gained = 60 * comboMult
                    val next = autoAdvanceFrozenObstacles(
                        state.copy(
                            arrows = updatedArrows,
                            movingObstacles = steppedObstacles,
                            movesTaken = state.movesTaken + 1,
                            comboCount = newCombo,
                            maxComboAchieved = maxOf(state.maxComboAchieved, newCombo),
                            currentScore = state.currentScore + gained,
                            specialTriggeredCount = state.specialTriggeredCount + 1
                        )
                    )
                    return TapActionOutcome(
                        nextState = next,
                        actedArrow = arrow,
                        actionKind = TapActionOutcome.ActionKind.STAGE_CRACKED,
                        scoreGained = gained
                    )
                }

                // Full escape!
                var remaining = state.arrows.filterNot { it.id == arrow.id }
                val unlockedIds = mutableListOf<Int>()
                val blasted = mutableListOf<ArrowPiece>()
                var bonusSeconds = 0
                var specialTriggered = if (arrow.type != ArrowType.NORMAL) 1 else 0

                // KEY arrow unlocks matching LOCKED group!
                if (arrow.type == ArrowType.KEY) {
                    remaining = remaining.map { piece ->
                        if (piece.type == ArrowType.LOCKED && piece.isLocked && piece.lockGroup == arrow.lockGroup) {
                            unlockedIds.add(piece.id)
                            piece.copy(isLocked = false)
                        } else piece
                    }
                }

                // TIMER arrow grants bonus time!
                if (arrow.type == ArrowType.TIMER) {
                    bonusSeconds = TIMER_BONUS_SECONDS
                }

                // BOMB arrow vaporizes up to 2 nearest unlocked non-key arrows!
                // (Never destroys an active KEY arrow needed for a remaining LOCKED arrow!)
                if (arrow.type == ArrowType.BOMB) {
                    val activeLockGroups = remaining
                        .filter { it.type == ArrowType.LOCKED && it.isLocked }
                        .map { it.lockGroup }
                        .toSet()

                    val eligibleTargets = remaining
                        .filter { target ->
                            !(target.type == ArrowType.KEY && target.lockGroup in activeLockGroups) &&
                                !(target.type == ArrowType.LOCKED && target.isLocked)
                        }
                        .sortedBy { target ->
                            target.path.minOf { pt ->
                                abs(pt.row - arrow.head.row) + abs(pt.col - arrow.head.col)
                            }
                        }
                        .take(BOMB_MAX_CLEARS)

                    if (eligibleTargets.isNotEmpty()) {
                        val blastIds = eligibleTargets.map { it.id }.toSet()
                        blasted.addAll(eligibleTargets)
                        remaining = remaining.filterNot { it.id in blastIds }
                        specialTriggered += eligibleTargets.size
                    }
                }

                // Auto-reveal any hidden arrows adjacent to the escaped arrow's body or exit ray!
                val revealedIds = mutableListOf<Int>()
                val revealAnchorCells = HashSet<GridPoint>(arrow.path)
                val nextEscapeCell = arrow.head.step(arrow.direction)
                if (isInBounds(nextEscapeCell, state.rows, state.cols)) {
                    revealAnchorCells.add(nextEscapeCell)
                }
                remaining = remaining.map { piece ->
                    if (piece.isHidden && piece.path.any { pt ->
                            revealAnchorCells.any { anchor ->
                                abs(pt.row - anchor.row) + abs(pt.col - anchor.col) <= HIDDEN_REVEAL_MANHATTAN_RADIUS
                            }
                        }
                    ) {
                        revealedIds.add(piece.id)
                        piece.copy(isHidden = false)
                    } else piece
                }

                val basePts = when (arrow.type) {
                    ArrowType.NORMAL -> 50
                    ArrowType.KEY -> 110
                    ArrowType.LOCKED -> 90
                    ArrowType.DOUBLE -> 100
                    ArrowType.GHOST -> 100
                    ArrowType.ROTATING -> 95
                    ArrowType.TIMER -> 120
                    ArrowType.BOMB -> 140
                }
                val blastBonus = blasted.size * 75
                val unlockBonus = unlockedIds.size * 40
                val revealBonus = revealedIds.size * 25
                val gained = (basePts + blastBonus + unlockBonus + revealBonus) * comboMult

                val next = autoAdvanceFrozenObstacles(
                    state.copy(
                        arrows = remaining,
                        movingObstacles = steppedObstacles,
                        movesTaken = state.movesTaken + 1,
                        comboCount = newCombo + blasted.size,
                        maxComboAchieved = maxOf(state.maxComboAchieved, newCombo + blasted.size),
                        currentScore = state.currentScore + gained,
                        specialTriggeredCount = state.specialTriggeredCount + specialTriggered,
                        bonusSecondsEarned = state.bonusSecondsEarned + bonusSeconds
                    )
                )
                TapActionOutcome(
                    nextState = next,
                    actedArrow = arrow,
                    actionKind = TapActionOutcome.ActionKind.ESCAPED,
                    unlockedArrowIds = unlockedIds,
                    revealedArrowIds = revealedIds,
                    blastedArrows = blasted,
                    bonusSecondsAdded = bonusSeconds,
                    scoreGained = gained
                )
            }

            else -> null
        }
    }

    /**
     * Legacy convenience helper used by existing callers/tests.
     */
    fun applyEscape(state: BoardState, arrowId: Int): BoardState? =
        applyTap(state, arrowId)?.nextState

    fun recordInvalidAttempt(state: BoardState): BoardState =
        state.copy(invalidAttempts = state.invalidAttempts + 1, comboCount = 0)

    /**
     * Rotates the entire board topology 90° clockwise (preserves exact solvability & barrier mapping).
     */
    fun shuffleOrientations(state: BoardState, seed: Long): BoardState {
        if (state.arrows.isEmpty()) return state
        val rng = Random(seed)
        val rotations = if (state.rows == state.cols) 1 + rng.nextInt(3) else 2
        var current = state
        repeat(rotations) {
            current = rotate90Clockwise(current)
        }
        val offset = 1 + rng.nextInt(4)
        return current.copy(
            arrows = current.arrows.map { it.copy(colorVariant = (it.colorVariant + offset) % 5) }
        )
    }

    fun rotate90Clockwise(state: BoardState): BoardState {
        val oldRows = state.rows
        fun rotPt(pt: GridPoint) = GridPoint(row = pt.col, col = oldRows - 1 - pt.row)
        val newArrows = state.arrows.map { arrow ->
            arrow.copy(
                path = arrow.path.map(::rotPt),
                direction = arrow.direction.rotateClockwise()
            )
        }
        val newObstacles = state.movingObstacles.map { obs ->
            obs.copy(track = obs.track.map(::rotPt))
        }
        return state.copy(
            rows = state.cols,
            cols = state.rows,
            arrows = newArrows,
            disabledCells = state.disabledCells.map(::rotPt).toSet(),
            barrierCells = state.barrierCells.map(::rotPt).toSet(),
            movingObstacles = newObstacles
        )
    }

    fun findArrowAtPoint(state: BoardState, point: GridPoint): ArrowPiece? =
        state.arrows.find { arrow -> point in arrow.path }
}
