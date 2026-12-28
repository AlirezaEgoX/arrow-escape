package com.example.arrowescape.game.generator

import com.example.arrowescape.game.engine.ArrowEscapeEngine
import com.example.arrowescape.game.model.ArrowPiece
import com.example.arrowescape.game.model.ArrowType
import com.example.arrowescape.game.model.BoardState
import com.example.arrowescape.game.model.ChallengeMode
import com.example.arrowescape.game.model.Difficulty
import com.example.arrowescape.game.model.Direction
import com.example.arrowescape.game.model.GameMode
import com.example.arrowescape.game.model.GridPoint
import com.example.arrowescape.game.model.LevelSpec
import com.example.arrowescape.game.model.MovingObstacle
import com.example.arrowescape.game.solver.ArrowEscapeSolver
import kotlin.random.Random

/**
 * STING GAMES strategic high-density puzzle generator.
 * Packs every stage (starting from Level 1!) with a large number of interlocking arrow
 * tokens/markers using ray-blocking reverse construction, fast boolean-grid ray scans,
 * layered special mechanics, veiled HIDDEN arrows, deterministic Moving Obstacle tracks,
 * and multi-stage bosses.
 */
object PuzzleGenerator {

    fun generate(spec: LevelSpec): BoardState = generateStage(spec, stageIndex = 1)

    fun generateStage(spec: LevelSpec, stageIndex: Int): BoardState {
        val safeStage = stageIndex.coerceIn(1, spec.stageCount.coerceAtLeast(1))
        val stageSeedOffset = if (safeStage == 1) 0L else safeStage * 104_729L
        var bestBoard: BoardState? = null
        var bestScore = -1
        val maxAttempts = when {
            spec.difficulty.ordinal >= Difficulty.MASTER.ordinal -> 6
            spec.difficulty.ordinal >= Difficulty.EXPERT.ordinal -> 7
            spec.difficulty.ordinal >= Difficulty.HARD.ordinal -> 8
            else -> 9
        }
        val maxAllowedFree = maxInitialFreeFor(spec.difficulty)

        for (attempt in 0 until maxAttempts) {
            val attemptSeed = (spec.seed + stageSeedOffset) * 37L +
                attempt * 9973L +
                spec.globalLevelNumber * 29L +
                spec.modeLevelIndex * 53L
            val rng = Random(attemptSeed)
            val candidate = buildCandidate(spec, safeStage, rng)
            if (spec.featuredMechanic != null &&
                candidate.arrows.none { it.type == spec.featuredMechanic }
            ) {
                continue
            }
            val sol = ArrowEscapeSolver.solve(candidate)
            if (!sol.isSolvable) continue

            val tightnessBonus = if (sol.initialFreeCount <= maxAllowedFree) 160 else 0
            val score = sol.metrics.complexityScore + candidate.arrows.size * 14 + tightnessBonus
            if (score > bestScore) {
                bestScore = score
                bestBoard = candidate
            }

            if (candidate.arrows.size >= spec.targetArrows - 2 &&
                sol.metrics.minSolutionMoves >= minimumMovesFor(spec) &&
                sol.initialFreeCount <= maxAllowedFree
            ) {
                return finalizeWithSolver(candidate, spec, safeStage)
            }
        }

        val fallback = bestBoard ?: buildSafeFallback(spec, safeStage)
        val verified = if (ArrowEscapeSolver.isSolvable(fallback)) fallback else buildSafeFallback(spec, safeStage)
        return finalizeWithSolver(verified, spec, safeStage)
    }

    private fun finalizeWithSolver(raw: BoardState, spec: LevelSpec, stageIndex: Int): BoardState {
        val sol = ArrowEscapeSolver.solve(raw)
        val optimal = sol.totalMovesRequired.coerceAtLeast(raw.arrows.size)

        val movesLimit = when (spec.gameMode) {
            GameMode.PERFECT_ESCAPE -> optimal
            GameMode.MOVE_LIMIT -> optimal + spec.moveBuffer.coerceAtLeast(1)
            else -> if (spec.challengeMode == ChallengeMode.LIMITED_MOVES) {
                optimal + spec.moveBuffer.coerceAtLeast(1)
            } else null
        }

        val timeLimit = when (spec.gameMode) {
            GameMode.TIME_ATTACK -> spec.timeLimitSeconds ?: (optimal * 3 + 18).coerceIn(38, 150)
            GameMode.BOSS -> spec.timeLimitSeconds ?: (optimal * 4 + 28).coerceIn(85, 220)
            else -> null
        }

        return raw.copy(
            optimalMoves = optimal,
            movesLimit = movesLimit,
            timeLimitSeconds = timeLimit,
            challengeMode = spec.challengeMode,
            gameMode = spec.gameMode,
            difficultyRating = sol.metrics.rating,
            stageIndex = stageIndex,
            totalStages = spec.stageCount.coerceAtLeast(1)
        )
    }

    private fun minimumMovesFor(spec: LevelSpec): Int = when (spec.gameMode) {
        GameMode.BOSS -> spec.targetArrows + 4
        GameMode.CHAIN_REACTION -> spec.targetArrows
        else -> when (spec.difficulty) {
            Difficulty.TUTORIAL -> 12
            Difficulty.NORMAL -> 18
            Difficulty.CHALLENGING -> 24
            Difficulty.HARD -> 30
            Difficulty.VERY_HARD -> 36
            Difficulty.EXPERT -> 42
            Difficulty.EXTREME -> 48
            Difficulty.MASTER -> 54
            Difficulty.INSANE -> 60
        }
    }

    private fun maxInitialFreeFor(difficulty: Difficulty): Int = when (difficulty) {
        Difficulty.TUTORIAL -> 3
        Difficulty.NORMAL -> 3
        Difficulty.CHALLENGING -> 2
        Difficulty.HARD -> 2
        Difficulty.VERY_HARD -> 2
        Difficulty.EXPERT -> 2
        Difficulty.EXTREME -> 2
        Difficulty.MASTER -> 2
        Difficulty.INSANE -> 2
    }

    private fun buildCandidate(spec: LevelSpec, stageIndex: Int, rng: Random): BoardState {
        val rows = spec.rows
        val cols = spec.cols
        val size = rows * cols
        val disabled = buildVoidCutouts(spec, stageIndex, rng)
        val wantGhost = shouldIncludeMechanic(spec, ArrowType.GHOST, rng)
        val barriers = if (wantGhost) buildGhostBarriers(rows, cols, disabled, spec.difficulty, rng) else emptySet()

        val blockedGrid = BooleanArray(size)
        val blockedSet = HashSet<GridPoint>(size)
        for (pt in disabled) {
            blockedGrid[pt.row * cols + pt.col] = true
            blockedSet.add(pt)
        }
        for (pt in barriers) {
            blockedGrid[pt.row * cols + pt.col] = true
            blockedSet.add(pt)
        }

        val placed = mutableListOf<ArrowPiece>()
        val rayDemand = IntArray(size)
        var nextId = 1
        var usedCount = 0

        fun markOccupied(path: List<GridPoint>) {
            for (pt in path) {
                val idx = pt.row * cols + pt.col
                if (!blockedGrid[idx]) {
                    blockedGrid[idx] = true
                    blockedSet.add(pt)
                    usedCount++
                }
            }
        }

        // 1. Place GHOST arrows facing through barriers if barriers exist
        if (barriers.isNotEmpty()) {
            for (barrier in barriers) {
                val ghostArrow = tryPlaceGhostArrow(nextId, rows, cols, blockedSet, barrier, rng)
                if (ghostArrow != null) {
                    placed.add(ghostArrow)
                    markOccupied(ghostArrow.path)
                    addRayDemandFast(ghostArrow, rows, cols, rayDemand)
                    nextId++
                }
            }
        }

        val totalUsable = size - disabled.size - barriers.size
        val targetFill = (totalUsable * fillRatioFor(spec.difficulty)).toInt()
        val headPool = ArrayList<ScoredHead>(size * 2)
        val dirs = Direction.entries
        var stall = 0

        // Ensure single-cell markers exist if ROTATING is featured or on higher tiers
        val needSingleCellForRotator = spec.featuredMechanic == ArrowType.ROTATING ||
            spec.difficulty.ordinal >= Difficulty.CHALLENGING.ordinal

        // 2. Ray-blocking reverse-construction placement optimized for dense token packing!
        while (placed.size < spec.targetArrows && usedCount < targetFill && stall < 60) {
            headPool.clear()
            for (r in 0 until rows) {
                val rowOff = r * cols
                for (c in 0 until cols) {
                    val idx = rowOff + c
                    if (blockedGrid[idx]) continue
                    val demand = rayDemand[idx]
                    for (dir in dirs) {
                        var cr = r + dir.dRow
                        var cc = c + dir.dCol
                        var clear = true
                        while (cr in 0 until rows && cc in 0 until cols) {
                            if (blockedGrid[cr * cols + cc]) {
                                clear = false
                                break
                            }
                            cr += dir.dRow
                            cc += dir.dCol
                        }
                        if (clear) {
                            val br = r - dir.dRow
                            val bc = c - dir.dCol
                            val backBonus = if (br in 0 until rows && bc in 0 until cols && !blockedGrid[br * cols + bc]) {
                                2 + rayDemand[br * cols + bc] * 3
                            } else 0
                            val jitter = rng.nextInt(3)
                            headPool.add(ScoredHead(GridPoint(r, c), dir, demand * 6 + backBonus + jitter))
                        }
                    }
                }
            }

            if (headPool.isEmpty()) break
            headPool.sortByDescending { it.score }
            val pickPoolSize = minOf(6, headPool.size)
            val chosen = headPool[rng.nextInt(pickPoolSize)]

            val head = chosen.head
            val direction = chosen.direction
            val raySet = ArrowEscapeEngine.forwardRay(head, direction, rows, cols).toHashSet()

            // Smart length distribution: pack MANY crisp 1- and 2-cell markers alongside occasional 3–4 cell blockers!
            val fillRatio = usedCount.toFloat() / totalUsable.coerceAtLeast(1)
            val tokenRatio = placed.size.toFloat() / spec.targetArrows.coerceAtLeast(1)
            val maxLen = when {
                needSingleCellForRotator && placed.size == 1 -> 1
                tokenRatio < fillRatio + 0.05f -> if (rng.nextFloat() < 0.48f) 1 else 2
                fillRatio > 0.72f -> if (rng.nextFloat() < 0.65f) 1 else 2
                spec.maxArrowLength <= 2 -> spec.maxArrowLength.coerceAtLeast(1)
                else -> {
                    val roll = rng.nextFloat()
                    when {
                        roll < 0.24f -> 1
                        roll < 0.76f -> 2
                        roll < 0.94f -> minOf(3, spec.maxArrowLength)
                        else -> spec.maxArrowLength
                    }
                }
            }

            val reversedBody = growBodyFromHead(
                head = head,
                direction = direction,
                maxLen = maxLen,
                bendChance = spec.bendChance,
                rows = rows,
                cols = cols,
                blocked = blockedGrid,
                forbidden = raySet,
                rayDemand = rayDemand,
                rng = rng
            )

            val path = reversedBody.asReversed()
            val piece = ArrowPiece(
                id = nextId++,
                path = path,
                direction = direction,
                colorVariant = (placed.size + rng.nextInt(2)) % 5
            )

            if (ArrowEscapeEngine.isArrowGeometryValid(piece, rows, cols, disabled, barriers)) {
                placed.add(piece)
                markOccupied(path)
                addRayDemandFast(piece, rows, cols, rayDemand)
                stall = 0
            } else {
                stall++
            }
        }

        // 3. Second-pass micro-token packer: fill remaining safe pockets with 1-cell arrow markers!
        if (placed.size < spec.targetArrows) {
            val openCells = ArrayList<GridPoint>(size)
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (!blockedGrid[r * cols + c]) openCells.add(GridPoint(r, c))
                }
            }
            openCells.shuffle(rng)
            for (pt in openCells) {
                if (placed.size >= spec.targetArrows) break
                val idx = pt.row * cols + pt.col
                if (blockedGrid[idx]) continue
                val clearDirs = dirs.filter { dir ->
                    var cr = pt.row + dir.dRow
                    var cc = pt.col + dir.dCol
                    while (cr in 0 until rows && cc in 0 until cols) {
                        if (blockedGrid[cr * cols + cc]) return@filter false
                        cr += dir.dRow
                        cc += dir.dCol
                    }
                    true
                }
                if (clearDirs.isNotEmpty()) {
                    val dir = clearDirs[rng.nextInt(clearDirs.size)]
                    val piece = ArrowPiece(
                        id = nextId++,
                        path = listOf(pt),
                        direction = dir,
                        colorVariant = rng.nextInt(5)
                    )
                    placed.add(piece)
                    blockedGrid[idx] = true
                    blockedSet.add(pt)
                    addRayDemandFast(piece, rows, cols, rayDemand)
                }
            }
        }

        // 4. Decorate with layered special mechanics + veiled HIDDEN arrows
        val decorated = decorateSpecialArrows(placed, spec, rows, cols, disabled, barriers, rng)

        // 5. Add deterministic Moving Obstacle shutter tracks on remaining open lanes
        val obstacles = if (shouldIncludeMovingObstacles(spec)) {
            buildMovingObstacles(rows, cols, disabled, barriers, decorated, targetMovingObstacleCount(spec), rng)
        } else {
            emptyList()
        }

        val withObstacles = BoardState(
            rows = rows,
            cols = cols,
            arrows = decorated.shuffled(rng),
            disabledCells = disabled,
            barrierCells = barriers,
            movingObstacles = obstacles
        )

        return if (obstacles.isEmpty() || ArrowEscapeSolver.isSolvable(withObstacles)) {
            withObstacles
        } else {
            withObstacles.copy(movingObstacles = emptyList())
        }
    }

    private fun addRayDemandFast(arrow: ArrowPiece, rows: Int, cols: Int, demand: IntArray) {
        var r = arrow.head.row + arrow.direction.dRow
        var c = arrow.head.col + arrow.direction.dCol
        while (r in 0 until rows && c in 0 until cols) {
            demand[r * cols + c]++
            r += arrow.direction.dRow
            c += arrow.direction.dCol
        }
    }

    private fun decorateSpecialArrows(
        placedInReverseOrder: List<ArrowPiece>,
        spec: LevelSpec,
        rows: Int,
        cols: Int,
        disabled: Set<GridPoint>,
        barriers: Set<GridPoint>,
        rng: Random
    ): List<ArrowPiece> {
        if (placedInReverseOrder.size < 3) return placedInReverseOrder
        val mutable = placedInReverseOrder.toMutableList()

        // Pair KEY (shallower) with LOCKED (deeper in dependency chain) — escalates up to 4 pairs!
        val wantKeyLock = shouldIncludeMechanic(spec, ArrowType.KEY, rng)
        if (wantKeyLock && mutable.size >= 4) {
            val pairCount = when {
                spec.gameMode == GameMode.BOSS -> 3
                spec.difficulty.ordinal >= Difficulty.MASTER.ordinal -> 4
                spec.difficulty.ordinal >= Difficulty.EXPERT.ordinal -> 3
                spec.difficulty.ordinal >= Difficulty.CHALLENGING.ordinal -> 2
                spec.gameMode == GameMode.CHAIN_REACTION -> 2
                else -> 1
            }
            for (g in 1..pairCount) {
                val keyIdx = mutable.indices.lastOrNull { idx ->
                    idx >= mutable.size / 2 && mutable[idx].type == ArrowType.NORMAL
                }
                val lockIdx = mutable.indices.firstOrNull { idx ->
                    idx < mutable.size / 2 && mutable[idx].type == ArrowType.NORMAL
                }
                if (keyIdx != null && lockIdx != null) {
                    mutable[keyIdx] = mutable[keyIdx].copy(type = ArrowType.KEY, lockGroup = g, colorVariant = 4)
                    mutable[lockIdx] = mutable[lockIdx].copy(
                        type = ArrowType.LOCKED,
                        lockGroup = g,
                        isLocked = true,
                        colorVariant = 4
                    )
                }
            }
        }

        // DOUBLE 2-stage shielded arrows (escalates generously on dense tiers)
        if (shouldIncludeMechanic(spec, ArrowType.DOUBLE, rng)) {
            val targetDoubles = when {
                spec.difficulty.ordinal >= Difficulty.INSANE.ordinal -> 6
                spec.difficulty.ordinal >= Difficulty.MASTER.ordinal -> 5
                spec.difficulty.ordinal >= Difficulty.EXPERT.ordinal -> 4
                spec.difficulty.ordinal >= Difficulty.HARD.ordinal || spec.gameMode == GameMode.BOSS -> 3
                else -> 2
            }
            var added = 0
            for (i in mutable.indices.reversed()) {
                if (added >= targetDoubles) break
                val p = mutable[i]
                if (p.type == ArrowType.NORMAL && p.length >= 2) {
                    mutable[i] = p.copy(type = ArrowType.DOUBLE, chargesRemaining = 2, colorVariant = 1)
                    added++
                }
            }
            if (added == 0 && spec.featuredMechanic == ArrowType.DOUBLE) {
                val idx = mutable.indexOfFirst { it.type == ArrowType.NORMAL }
                if (idx >= 0) {
                    mutable[idx] = mutable[idx].copy(type = ArrowType.DOUBLE, chargesRemaining = 2, colorVariant = 1)
                }
            }
        }

        // ROTATING orbital turntables (single-cell arrows spun off-axis!)
        if (shouldIncludeMechanic(spec, ArrowType.ROTATING, rng)) {
            val maxRotators = when {
                spec.difficulty.ordinal >= Difficulty.INSANE.ordinal -> 6
                spec.difficulty.ordinal >= Difficulty.EXTREME.ordinal -> 5
                spec.difficulty.ordinal >= Difficulty.EXPERT.ordinal -> 4
                spec.difficulty.ordinal >= Difficulty.HARD.ordinal -> 3
                else -> 2
            }
            var added = 0
            for (i in mutable.indices) {
                if (added >= maxRotators) break
                val base = mutable[i]
                if (base.type == ArrowType.NORMAL && base.length == 1) {
                    val spins = 1 + rng.nextInt(2)
                    var spunDir = base.direction
                    repeat(spins) { spunDir = spunDir.rotateClockwise() }
                    mutable[i] = base.copy(type = ArrowType.ROTATING, direction = spunDir, colorVariant = 0)
                    added++
                }
            }
        }

        // BOMB plasma arrows
        if (shouldIncludeMechanic(spec, ArrowType.BOMB, rng)) {
            val bombCount = when {
                spec.gameMode == GameMode.CHAIN_REACTION -> 4
                spec.difficulty.ordinal >= Difficulty.INSANE.ordinal -> 4
                spec.difficulty.ordinal >= Difficulty.EXPERT.ordinal -> 3
                spec.difficulty.ordinal >= Difficulty.HARD.ordinal -> 2
                else -> 1
            }
            var added = 0
            for (i in mutable.indices.reversed()) {
                if (added >= bombCount) break
                val p = mutable[i]
                if (p.type == ArrowType.NORMAL) {
                    mutable[i] = p.copy(type = ArrowType.BOMB, colorVariant = 3)
                    added++
                }
            }
        }

        // TIMER bonus arrows in Time Attack & Boss stages
        if (spec.gameMode == GameMode.TIME_ATTACK || spec.gameMode == GameMode.BOSS) {
            var added = 0
            for (i in mutable.indices.shuffled(rng)) {
                if (added >= 3) break
                val p = mutable[i]
                if (p.type == ArrowType.NORMAL) {
                    mutable[i] = p.copy(type = ArrowType.TIMER, colorVariant = 4)
                    added++
                }
            }
        }

        // HIDDEN veiled arrows — concealed deeper in the board (never hiding KEY, ROTATING, or opening moves!)
        val targetHidden = targetHiddenCount(spec)
        if (targetHidden > 0 && mutable.size >= 8) {
            val hidePoolEnd = (mutable.size - 3).coerceAtLeast(1)
            val hideCandidates = (0 until hidePoolEnd)
                .filter { idx -> mutable[idx].type != ArrowType.KEY && mutable[idx].type != ArrowType.ROTATING }
                .shuffled(rng)
                .take(targetHidden)
            for (idx in hideCandidates) {
                mutable[idx] = mutable[idx].copy(isHidden = true)
            }
        }

        val testBoard = BoardState(rows = rows, cols = cols, arrows = mutable, disabledCells = disabled, barrierCells = barriers)
        return if (ArrowEscapeSolver.isSolvable(testBoard)) mutable else placedInReverseOrder
    }

    private fun targetHiddenCount(spec: LevelSpec): Int {
        if (spec.gameMode == GameMode.CLASSIC && spec.globalLevelNumber == 10) return 2
        if (spec.gameMode == GameMode.CLASSIC && spec.globalLevelNumber < 15) return 0
        if (spec.gameMode == GameMode.TIME_ATTACK) return 0
        return when (spec.difficulty) {
            Difficulty.TUTORIAL -> 0
            Difficulty.NORMAL -> 2
            Difficulty.CHALLENGING -> 4
            Difficulty.HARD -> 6
            Difficulty.VERY_HARD -> 7
            Difficulty.EXPERT -> 9
            Difficulty.EXTREME -> 11
            Difficulty.MASTER -> 12
            Difficulty.INSANE -> 14
        }
    }

    private fun shouldIncludeMovingObstacles(spec: LevelSpec): Boolean = when {
        spec.gameMode == GameMode.BOSS -> true
        spec.gameMode == GameMode.DAILY -> true
        spec.gameMode == GameMode.CLASSIC -> when {
            spec.globalLevelNumber == 10 -> true
            spec.globalLevelNumber < 18 -> false
            spec.difficulty == Difficulty.NORMAL -> spec.globalLevelNumber % 3 == 0
            spec.difficulty == Difficulty.CHALLENGING -> spec.globalLevelNumber % 2 == 0
            else -> true
        }
        else -> true
    }

    private fun targetMovingObstacleCount(spec: LevelSpec): Int = when {
        spec.difficulty.ordinal >= Difficulty.INSANE.ordinal -> 3
        spec.difficulty.ordinal >= Difficulty.EXTREME.ordinal -> 2
        spec.difficulty.ordinal >= Difficulty.EXPERT.ordinal && spec.gameMode == GameMode.BOSS -> 2
        else -> 1
    }

    private fun buildMovingObstacles(
        rows: Int,
        cols: Int,
        disabled: Set<GridPoint>,
        barriers: Set<GridPoint>,
        arrows: List<ArrowPiece>,
        targetCount: Int,
        rng: Random
    ): List<MovingObstacle> {
        val blocked = HashSet<GridPoint>()
        blocked.addAll(disabled)
        blocked.addAll(barriers)
        for (a in arrows) blocked.addAll(a.path)

        val tracks = mutableListOf<List<GridPoint>>()
        // Horizontal 2–3 cell open tracks
        for (r in 0 until rows) {
            for (c in 0 until cols - 1) {
                val p1 = GridPoint(r, c)
                val p2 = GridPoint(r, c + 1)
                if (p1 !in blocked && p2 !in blocked) {
                    val p3 = GridPoint(r, c + 2)
                    if (c + 2 < cols && p3 !in blocked) {
                        tracks.add(listOf(p1, p2, p3))
                    } else {
                        tracks.add(listOf(p1, p2))
                    }
                }
            }
        }
        // Vertical 2–3 cell open tracks
        for (c in 0 until cols) {
            for (r in 0 until rows - 1) {
                val p1 = GridPoint(r, c)
                val p2 = GridPoint(r + 1, c)
                if (p1 !in blocked && p2 !in blocked) {
                    val p3 = GridPoint(r + 2, c)
                    if (r + 2 < rows && p3 !in blocked) {
                        tracks.add(listOf(p1, p2, p3))
                    } else {
                        tracks.add(listOf(p1, p2))
                    }
                }
            }
        }

        if (tracks.isEmpty()) return emptyList()
        val nonGhostRays = arrows
            .filter { it.type != ArrowType.GHOST && it.type != ArrowType.ROTATING }
            .map { ArrowEscapeEngine.forwardRay(it.head, it.direction, rows, cols).toHashSet() }
        val chosen = mutableListOf<MovingObstacle>()
        val usedTrackCells = HashSet<GridPoint>()
        val ranked = tracks.sortedByDescending { track ->
            val centerScore = track.sumOf { pt ->
                val distR = kotlin.math.abs(pt.row - rows / 2)
                val distC = kotlin.math.abs(pt.col - cols / 2)
                (rows + cols - distR - distC)
            }
            track.size * 10 + centerScore + rng.nextInt(5)
        }

        for (track in ranked) {
            if (chosen.size >= targetCount) break
            if (track.any { it in usedTrackCells }) continue
            // Never place a shutter track entirely collinear inside a single arrow's ray
            // (otherwise the shutter permanently seals that arrow regardless of phase).
            if (nonGhostRays.any { ray -> track.all { it in ray } }) continue
            val startIdx = if (rng.nextBoolean()) 0 else track.lastIndex
            val sign = if (startIdx == 0) 1 else -1
            val candidate = MovingObstacle(id = chosen.size + 1, track = track, currentIndex = startIdx, directionSign = sign)
            // Ensure this shutter does not phase-lock with already-chosen shutters across the full cycle.
            val combined = chosen + candidate
            if (nonGhostRays.any { ray -> isPhaseLockedAcrossCycle(ray, combined) }) continue
            usedTrackCells.addAll(track)
            chosen.add(candidate)
        }
        return chosen
    }

    private fun isPhaseLockedAcrossCycle(ray: Set<GridPoint>, obstacles: List<MovingObstacle>): Boolean {
        if (ray.isEmpty() || obstacles.isEmpty()) return false
        var sim = obstacles
        val cycleSteps = obstacles.maxOf { (it.track.size * 2).coerceAtLeast(2) }.coerceAtMost(12)
        repeat(cycleSteps) {
            if (sim.none { it.currentCell in ray }) return false
            sim = sim.map { it.stepped() }
        }
        return true
    }

    private fun shouldIncludeMechanic(spec: LevelSpec, type: ArrowType, rng: Random): Boolean {
        if (spec.featuredMechanic == type) return true
        return when (spec.gameMode) {
            GameMode.CHAIN_REACTION -> type == ArrowType.KEY || type == ArrowType.BOMB || type == ArrowType.DOUBLE
            GameMode.BOSS -> true
            GameMode.TIME_ATTACK -> type == ArrowType.TIMER || type == ArrowType.BOMB || (type == ArrowType.DOUBLE && rng.nextBoolean())
            GameMode.PERFECT_ESCAPE -> type == ArrowType.KEY || type == ArrowType.DOUBLE || type == ArrowType.GHOST
            GameMode.MOVE_LIMIT -> type == ArrowType.KEY || type == ArrowType.GHOST || type == ArrowType.DOUBLE
            GameMode.DAILY -> when (type) {
                ArrowType.KEY -> true
                ArrowType.DOUBLE -> true
                ArrowType.GHOST -> rng.nextFloat() < 0.75f
                ArrowType.BOMB -> rng.nextFloat() < 0.7f
                ArrowType.ROTATING -> rng.nextFloat() < 0.65f
                else -> false
            }
            GameMode.CLASSIC -> {
                val n = spec.globalLevelNumber
                when (type) {
                    ArrowType.KEY -> n == 10 || n >= 12
                    ArrowType.DOUBLE -> n == 10 || n >= 16
                    ArrowType.GHOST -> n >= 20 && (n % 2 == 0 || n >= 45)
                    ArrowType.ROTATING -> n >= 24 && (n % 3 == 0 || n >= 60)
                    ArrowType.BOMB -> n == 10 || (n >= 28 && (n % 3 == 0 || n >= 75))
                    else -> false
                }
            }
        }
    }

    private fun buildVoidCutouts(spec: LevelSpec, stageIndex: Int, rng: Random): Set<GridPoint> {
        val r = spec.rows
        val c = spec.cols
        if (r < 6 || c < 6) return emptySet()
        if (spec.gameMode == GameMode.CLASSIC && spec.globalLevelNumber < 10) return emptySet()
        if (spec.gameMode == GameMode.CLASSIC && spec.globalLevelNumber % 2 != 0 && spec.difficulty.ordinal < Difficulty.EXPERT.ordinal) {
            return emptySet()
        }

        val shape = (rng.nextInt(5) + stageIndex) % 5
        return when (shape) {
            0 -> setOf(GridPoint(0, 0), GridPoint(0, c - 1), GridPoint(r - 1, 0), GridPoint(r - 1, c - 1))
            1 -> if (r >= 7 && c >= 7) setOf(GridPoint(r / 2, c / 2)) else emptySet()
            2 -> setOf(GridPoint(0, c / 2), GridPoint(r - 1, c / 2))
            3 -> if (r >= 7 && c >= 7) setOf(GridPoint(r / 3, c / 3), GridPoint(r - 1 - r / 3, c - 1 - c / 3)) else emptySet()
            else -> emptySet()
        }
    }

    private fun buildGhostBarriers(
        rows: Int,
        cols: Int,
        disabled: Set<GridPoint>,
        difficulty: Difficulty,
        rng: Random
    ): Set<GridPoint> {
        if (rows < 5 || cols < 5) return emptySet()
        val candidates = listOf(
            GridPoint(0, cols / 2),
            GridPoint(rows - 1, cols / 2),
            GridPoint(rows / 2, 0),
            GridPoint(rows / 2, cols - 1)
        ).filter { it !in disabled }.shuffled(rng)
        val count = when {
            difficulty.ordinal >= Difficulty.MASTER.ordinal -> 3
            difficulty.ordinal >= Difficulty.EXPERT.ordinal -> 2
            else -> 1
        }
        return candidates.take(count).toSet()
    }

    private fun tryPlaceGhostArrow(
        id: Int,
        rows: Int,
        cols: Int,
        blocked: Set<GridPoint>,
        barrier: GridPoint,
        rng: Random
    ): ArrowPiece? {
        val dir = when {
            barrier.row == 0 -> Direction.UP
            barrier.row == rows - 1 -> Direction.DOWN
            barrier.col == 0 -> Direction.LEFT
            else -> Direction.RIGHT
        }
        val behind = barrier.step(dir.opposite())
        if (!ArrowEscapeEngine.isInBounds(behind, rows, cols) || behind in blocked) return null
        val tail = behind.step(dir.opposite())
        val path = if (ArrowEscapeEngine.isInBounds(tail, rows, cols) && tail !in blocked) {
            listOf(tail, behind)
        } else {
            listOf(behind)
        }
        return ArrowPiece(
            id = id,
            path = path,
            direction = dir,
            colorVariant = 1 + rng.nextInt(2),
            type = ArrowType.GHOST
        )
    }

    private fun growBodyFromHead(
        head: GridPoint,
        direction: Direction,
        maxLen: Int,
        bendChance: Float,
        rows: Int,
        cols: Int,
        blocked: BooleanArray,
        forbidden: Set<GridPoint>,
        rayDemand: IntArray,
        rng: Random
    ): List<GridPoint> {
        val body = mutableListOf(head)
        if (maxLen <= 1) return body
        val localSet = hashSetOf(head)
        var current = head
        var currentBackDir = direction.opposite()

        while (body.size < maxLen) {
            val candidates = mutableListOf<Direction>()
            candidates.add(currentBackDir)
            if (body.size >= 2 && rng.nextFloat() < bendChance) {
                candidates.addAll(currentBackDir.perpendiculars().shuffled(rng))
            }
            val validDirs = candidates.filter { d ->
                canOccupy(current.step(d), rows, cols, blocked, forbidden, localSet)
            }
            val stepDir = validDirs.maxByOrNull { d ->
                val nextPt = current.step(d)
                rayDemand[nextPt.row * cols + nextPt.col] * 4 + (if (d == currentBackDir) 1 else 2)
            } ?: if (body.size >= 2) {
                currentBackDir.perpendiculars().shuffled(rng).firstOrNull { d ->
                    canOccupy(current.step(d), rows, cols, blocked, forbidden, localSet)
                }
            } else null

            if (stepDir != null) {
                val nextPt = current.step(stepDir)
                body.add(nextPt)
                localSet.add(nextPt)
                current = nextPt
                currentBackDir = stepDir
            } else break
        }
        return body
    }

    private fun canOccupy(
        point: GridPoint,
        rows: Int,
        cols: Int,
        blocked: BooleanArray,
        forbidden: Set<GridPoint>,
        local: Set<GridPoint>
    ): Boolean =
        ArrowEscapeEngine.isInBounds(point, rows, cols) &&
            !blocked[point.row * cols + point.col] &&
            point !in forbidden &&
            point !in local

    private fun fillRatioFor(difficulty: Difficulty): Float = when (difficulty) {
        Difficulty.TUTORIAL -> 0.72f
        Difficulty.NORMAL -> 0.78f
        Difficulty.CHALLENGING -> 0.83f
        Difficulty.HARD -> 0.86f
        Difficulty.VERY_HARD -> 0.89f
        Difficulty.EXPERT -> 0.91f
        Difficulty.EXTREME -> 0.93f
        Difficulty.MASTER -> 0.94f
        Difficulty.INSANE -> 0.96f
    }

    /**
     * Dense guaranteed-solvable fallback grid (every arrow in left half shoots LEFT,
     * every arrow in right half shoots RIGHT, ensuring 100% solvability & high token count).
     */
    private fun buildSafeFallback(spec: LevelSpec, stageIndex: Int): BoardState {
        val arrows = mutableListOf<ArrowPiece>()
        var id = 1
        val mid = spec.cols / 2
        val featured = spec.featuredMechanic
        val barriers = if (featured == ArrowType.GHOST && spec.cols >= 5) {
            setOf(GridPoint(0, mid))
        } else emptySet()

        if (barriers.isNotEmpty()) {
            arrows.add(
                ArrowPiece(id++, listOf(GridPoint(1, mid)), Direction.UP, 0, type = ArrowType.GHOST)
            )
        }

        for (r in 0 until spec.rows) {
            for (c in 0 until spec.cols) {
                if (arrows.size >= spec.targetArrows) break
                val pt = GridPoint(r, c)
                if (pt in barriers || arrows.any { pt in it.path }) continue
                val dir = if (c < mid) Direction.LEFT else Direction.RIGHT
                val type = when {
                    featured == ArrowType.KEY && id == 1 -> ArrowType.KEY
                    featured == ArrowType.DOUBLE && id == 1 -> ArrowType.DOUBLE
                    featured == ArrowType.ROTATING && id == 1 -> ArrowType.ROTATING
                    featured == ArrowType.BOMB && id == 1 -> ArrowType.BOMB
                    else -> ArrowType.NORMAL
                }
                arrows.add(
                    ArrowPiece(
                        id = id++,
                        path = listOf(pt),
                        direction = dir,
                        colorVariant = (r + c + stageIndex) % 5,
                        type = type,
                        chargesRemaining = if (type == ArrowType.DOUBLE) 2 else 1,
                        lockGroup = if (type == ArrowType.KEY) 1 else 0
                    )
                )
            }
        }
        return BoardState(rows = spec.rows, cols = spec.cols, arrows = arrows, barrierCells = barriers)
    }

    private data class ScoredHead(val head: GridPoint, val direction: Direction, val score: Int)
}
