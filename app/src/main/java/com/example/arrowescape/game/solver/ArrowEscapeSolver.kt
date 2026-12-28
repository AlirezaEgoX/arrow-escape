package com.example.arrowescape.game.solver

import com.example.arrowescape.game.engine.ArrowEscapeEngine
import com.example.arrowescape.game.model.ArrowPiece
import com.example.arrowescape.game.model.ArrowType
import com.example.arrowescape.game.model.BoardState
import com.example.arrowescape.game.model.DifficultyMetrics
import com.example.arrowescape.game.model.Direction
import com.example.arrowescape.game.model.GridPoint
import com.example.arrowescape.game.model.SolutionResult

/**
 * Deterministic solver and difficulty analyzer for Arrow Escape (STING GAMES edition).
 *
 * Simulates:
 * - Moving obstacles advancing 1 cell on every valid player move
 * - KEY -> LOCKED dependencies
 * - DOUBLE 2-stage arrows (cost = 2 moves, obstacles step each tap)
 * - GHOST arrows phasing through barrierCells and movingObstacles
 * - ROTATING single-cell turntables (stepping obstacles on each rotation tap)
 * - BOMB shockwave blasts (simulated accurately via the engine)
 * - HIDDEN veiled arrows (counts veiled density in difficulty telemetry)
 *
 * Computes calibrated DifficultyMetrics including static dependency graph depth,
 * initial branching factor, decoy count, special count, and 1..10 rating.
 */
object ArrowEscapeSolver {

    fun solve(state: BoardState): SolutionResult {
        if (!ArrowEscapeEngine.isBoardGeometryValid(state)) {
            return unsolvableResult()
        }
        if (state.arrows.isEmpty()) {
            return SolutionResult(
                isSolvable = true,
                escapeOrder = emptyList(),
                initialFreeCount = 0,
                maxDependencyDepth = 0,
                totalMovesRequired = 0
            )
        }

        val initialOccupancy = HashMap<GridPoint, Int>(state.arrows.size * 6)
        for (arrow in state.arrows) {
            for (pt in arrow.path) initialOccupancy[pt] = arrow.id
        }
        val initialObstacleCells = state.activeObstacleCells()
        val initialFreeCount = countImmediatelyFree(state.arrows, state, initialOccupancy, initialObstacleCells)
        val decoyCount = (state.arrows.size - initialFreeCount).coerceAtLeast(0)
        val hiddenCount = state.arrows.count { it.isHidden }
        val specialCount = state.arrows.count { it.type != ArrowType.NORMAL || it.isHidden }
        val graphDepth = computeDependencyGraphDepth(state, initialOccupancy)

        var working = state.copy(movesLimit = null)
        val order = mutableListOf<Int>()
        var wave = 0
        var totalMoves = 0
        var guard = 0
        var rotationStreak = 0
        val maxIterations = state.arrows.size * 6 + state.movingObstacles.size * 8 + 24

        while (working.arrows.isNotEmpty() && guard < maxIterations) {
            guard++
            val occupancy = working.occupancyMap()
            val obsCells = working.activeObstacleCells()

            val directlyFree = working.arrows.filter { arrow ->
                ArrowEscapeEngine.isRayClearForArrow(
                    arrow, working.rows, working.cols, occupancy, working.barrierCells, obstacleCells = obsCells
                )
            }

            if (directlyFree.isNotEmpty()) {
                wave++
                rotationStreak = 0
                val ordered = directlyFree.sortedWith(
                    compareBy<ArrowPiece> {
                        when (it.type) {
                            ArrowType.KEY -> 0
                            ArrowType.GHOST -> 1
                            ArrowType.TIMER -> 2
                            ArrowType.DOUBLE -> 3
                            ArrowType.NORMAL -> 4
                            ArrowType.ROTATING -> 5
                            ArrowType.LOCKED -> 6
                            ArrowType.BOMB -> 7
                        }
                    }.thenBy { if (it.isHidden) 1 else 0 }
                        .thenBy { it.id }
                )

                val chosen = ordered.first()
                val outcome = ArrowEscapeEngine.applyTap(working, chosen.id)
                if (outcome != null) {
                    totalMoves++
                    if (outcome.actionKind == com.example.arrowescape.game.model.TapActionOutcome.ActionKind.ESCAPED) {
                        order.add(chosen.id)
                    }
                    working = outcome.nextState
                    continue
                }
            }

            // No directly escapable arrow -> try rotating a ROTATING turntable 1 step CW
            if (rotationStreak < working.arrows.size * 4 + 4) {
                val rotatable = working.arrows.firstOrNull { arrow ->
                    arrow.type == ArrowType.ROTATING &&
                        !(arrow.isLocked) &&
                        Direction.entries.any { dir ->
                            dir != arrow.direction &&
                                ArrowEscapeEngine.isRayClearForArrow(
                                    arrow, working.rows, working.cols, occupancy, working.barrierCells, dir, emptySet()
                                )
                        }
                }
                if (rotatable != null) {
                    val outcome = ArrowEscapeEngine.applyTap(working, rotatable.id)
                    if (outcome != null) {
                        totalMoves++
                        rotationStreak++
                        wave++
                        working = outcome.nextState
                        continue
                    }
                }
            }

            return unsolvableResult()
        }

        if (working.arrows.isNotEmpty()) return unsolvableResult()

        val effectiveDepth = maxOf(graphDepth, (wave / 2).coerceAtLeast(1))
        val tightnessBonus = when {
            initialFreeCount <= 1 -> 45
            initialFreeCount == 2 -> 24
            initialFreeCount == 3 -> 10
            else -> 0
        }
        val complexity = totalMoves * 10 +
            effectiveDepth * 22 +
            decoyCount * 9 +
            specialCount * 18 +
            hiddenCount * 16 +
            state.movingObstacles.size * 28 +
            state.barrierCells.size * 14 +
            state.disabledCells.size * 4 +
            tightnessBonus

        val rating = when {
            complexity < 70 -> 1
            complexity < 120 -> 2
            complexity < 180 -> 3
            complexity < 250 -> 4
            complexity < 330 -> 5
            complexity < 420 -> 6
            complexity < 520 -> 7
            complexity < 630 -> 8
            complexity < 750 -> 9
            else -> 10
        }

        return SolutionResult(
            isSolvable = true,
            escapeOrder = order,
            initialFreeCount = initialFreeCount,
            maxDependencyDepth = effectiveDepth,
            totalMovesRequired = totalMoves,
            metrics = DifficultyMetrics(
                minSolutionMoves = totalMoves,
                initialBranchingFactor = initialFreeCount,
                dependencyDepth = effectiveDepth,
                decoyCount = decoyCount,
                specialMechanicsCount = specialCount,
                complexityScore = complexity,
                hiddenCount = hiddenCount,
                movingObstacleCount = state.movingObstacles.size,
                rating = rating
            )
        )
    }

    /**
     * Computes longest acyclic chain depth of blocking arrows (including KEY -> LOCKED links).
     */
    private fun computeDependencyGraphDepth(
        state: BoardState,
        occupancy: Map<GridPoint, Int>
    ): Int {
        if (state.arrows.isEmpty()) return 0
        val arrowById = state.arrows.associateBy { it.id }
        val blockers = HashMap<Int, MutableSet<Int>>(state.arrows.size * 2)
        val keysByGroup = state.arrows.filter { it.type == ArrowType.KEY }.groupBy { it.lockGroup }

        for (arrow in state.arrows) {
            val deps = HashSet<Int>()
            var cursor = arrow.head.step(arrow.direction)
            while (ArrowEscapeEngine.isInBounds(cursor, state.rows, state.cols)) {
                val occ = occupancy[cursor]
                if (occ != null && occ != arrow.id) {
                    deps.add(occ)
                }
                cursor = cursor.step(arrow.direction)
            }
            if (arrow.type == ArrowType.LOCKED && arrow.isLocked) {
                keysByGroup[arrow.lockGroup]?.forEach { key ->
                    if (key.id != arrow.id) deps.add(key.id)
                }
            }
            blockers[arrow.id] = deps
        }

        val memo = HashMap<Int, Int>()
        val visiting = HashSet<Int>()
        fun depthOf(id: Int): Int {
            memo[id]?.let { return it }
            if (!visiting.add(id)) return 1
            var best = 1
            for (dep in blockers[id].orEmpty()) {
                if (dep in arrowById) {
                    best = maxOf(best, 1 + depthOf(dep))
                }
            }
            visiting.remove(id)
            memo[id] = best
            return best
        }

        return state.arrows.maxOfOrNull { depthOf(it.id) } ?: 1
    }

    private fun countImmediatelyFree(
        arrows: List<ArrowPiece>,
        state: BoardState,
        occupancy: Map<GridPoint, Int>,
        obstacleCells: Set<GridPoint>
    ): Int = arrows.count { arrow ->
        ArrowEscapeEngine.isRayClearForArrow(
            arrow, state.rows, state.cols, occupancy, state.barrierCells, obstacleCells = obstacleCells
        )
    }

    private fun unsolvableResult() = SolutionResult(
        isSolvable = false,
        escapeOrder = emptyList(),
        initialFreeCount = 0,
        maxDependencyDepth = 0,
        totalMovesRequired = 0
    )

    fun isSolvable(state: BoardState): Boolean = solve(state).isSolvable
}
