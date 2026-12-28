package com.example

import com.example.arrowescape.domain.DailyLoginCatalog
import com.example.arrowescape.domain.MilestoneCatalog
import com.example.arrowescape.domain.MissionCatalog
import com.example.arrowescape.domain.PlayerProgress
import com.example.arrowescape.domain.ProgressionCalculator
import com.example.arrowescape.domain.RankCatalog
import com.example.arrowescape.game.engine.ArrowEscapeEngine
import com.example.arrowescape.game.generator.ChapterCatalog
import com.example.arrowescape.game.generator.PuzzleGenerator
import com.example.arrowescape.game.model.ArrowPiece
import com.example.arrowescape.game.model.ArrowType
import com.example.arrowescape.game.model.BoardState
import com.example.arrowescape.game.model.Difficulty
import com.example.arrowescape.game.model.Direction
import com.example.arrowescape.game.model.EscapeCheckResult
import com.example.arrowescape.game.model.GameMode
import com.example.arrowescape.game.model.GridPoint
import com.example.arrowescape.game.model.MovingObstacle
import com.example.arrowescape.game.model.TapActionOutcome
import com.example.arrowescape.game.solver.ArrowEscapeSolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Comprehensive JVM unit test suite for Arrow Escape 2.0 (NEON VOID):
 * engine rules, all 8 special arrows, Ghost Barriers, Void Cutouts, solver metrics,
 * all 7 game modes, all 500 campaign levels, combo scoring, ranks, and missions.
 */
class ArrowEscapeEngineTest {

    @Test
    fun `valid straight and bent arrow geometry passes validation`() {
        val straight = ArrowPiece(1, listOf(GridPoint(0, 0), GridPoint(0, 1)), Direction.RIGHT)
        val bent = ArrowPiece(
            2,
            listOf(GridPoint(3, 1), GridPoint(2, 1), GridPoint(2, 2), GridPoint(2, 3)),
            Direction.RIGHT
        )
        assertTrue(ArrowEscapeEngine.isArrowGeometryValid(straight, 5, 5))
        assertTrue(ArrowEscapeEngine.isArrowGeometryValid(bent, 5, 5))
    }

    @Test
    fun `invalid diagonal, void-overlapping, or self-blocking geometry is rejected`() {
        val diagonal = ArrowPiece(1, listOf(GridPoint(0, 0), GridPoint(1, 1)), Direction.RIGHT)
        val selfBlock = ArrowPiece(
            2,
            listOf(GridPoint(1, 3), GridPoint(2, 3), GridPoint(2, 2), GridPoint(1, 2), GridPoint(1, 1)),
            Direction.RIGHT
        )
        val wrongDir = ArrowPiece(3, listOf(GridPoint(0, 0), GridPoint(0, 1)), Direction.UP)
        val onVoid = ArrowPiece(4, listOf(GridPoint(0, 0), GridPoint(0, 1)), Direction.RIGHT)
        val multiCellRotating = ArrowPiece(
            5,
            listOf(GridPoint(1, 1), GridPoint(1, 2)),
            Direction.RIGHT,
            type = ArrowType.ROTATING
        )
        assertFalse(ArrowEscapeEngine.isArrowGeometryValid(diagonal, 5, 5))
        assertFalse(ArrowEscapeEngine.isArrowGeometryValid(selfBlock, 5, 5))
        assertFalse(ArrowEscapeEngine.isArrowGeometryValid(wrongDir, 5, 5))
        assertFalse(ArrowEscapeEngine.isArrowGeometryValid(onVoid, 5, 5, disabledCells = setOf(GridPoint(0, 0))))
        assertFalse(ArrowEscapeEngine.isArrowGeometryValid(multiCellRotating, 5, 5))
    }

    @Test
    fun `escape validation and blocker detection identify exact blocking arrow`() {
        val board = BoardState(
            rows = 4,
            cols = 4,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(0, 0), GridPoint(0, 1)), Direction.RIGHT),
                ArrowPiece(2, listOf(GridPoint(1, 2), GridPoint(0, 2)), Direction.UP)
            )
        )
        val a1Check = ArrowEscapeEngine.checkEscape(board, 1)
        assertTrue(a1Check is EscapeCheckResult.Blocked)
        assertEquals(2, (a1Check as EscapeCheckResult.Blocked).blockingArrowId)
        assertEquals(GridPoint(0, 2), a1Check.hitPoint)
        assertNull(ArrowEscapeEngine.applyEscape(board, 1))

        val a2Check = ArrowEscapeEngine.checkEscape(board, 2)
        assertTrue(a2Check is EscapeCheckResult.CanEscape)
        val afterA2 = ArrowEscapeEngine.applyEscape(board, 2)
        assertNotNull(afterA2)
        assertTrue(ArrowEscapeEngine.checkEscape(afterA2!!, 1) is EscapeCheckResult.CanEscape)
    }

    @Test
    fun `key arrow unlocks matching locked arrow when escaped`() {
        val board = BoardState(
            rows = 4,
            cols = 4,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(0, 0), GridPoint(0, 1)), Direction.RIGHT, type = ArrowType.LOCKED, lockGroup = 1, isLocked = true),
                ArrowPiece(2, listOf(GridPoint(2, 0), GridPoint(2, 1)), Direction.RIGHT, type = ArrowType.KEY, lockGroup = 1)
            )
        )
        val lockedCheck = ArrowEscapeEngine.checkEscape(board, 1)
        assertTrue(lockedCheck is EscapeCheckResult.Locked)
        assertEquals(2, (lockedCheck as EscapeCheckResult.Locked).keyArrowId)
        assertNull(ArrowEscapeEngine.applyTap(board, 1))

        val unlockOutcome = ArrowEscapeEngine.applyTap(board, 2)
        assertNotNull(unlockOutcome)
        assertEquals(listOf(1), unlockOutcome!!.unlockedArrowIds)
        val unlockedPiece = unlockOutcome.nextState.arrows.first { it.id == 1 }
        assertFalse(unlockedPiece.isLocked)
        assertTrue(ArrowEscapeEngine.checkEscape(unlockOutcome.nextState, 1) is EscapeCheckResult.CanEscape)
    }

    @Test
    fun `double arrow requires two clear taps to escape`() {
        val board = BoardState(
            rows = 4,
            cols = 4,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(1, 0), GridPoint(1, 1)), Direction.RIGHT, type = ArrowType.DOUBLE, chargesRemaining = 2)
            )
        )
        val firstTap = ArrowEscapeEngine.applyTap(board, 1)
        assertNotNull(firstTap)
        assertEquals(TapActionOutcome.ActionKind.STAGE_CRACKED, firstTap!!.actionKind)
        assertEquals(1, firstTap.nextState.arrows.size)
        assertEquals(1, firstTap.nextState.arrows.first().chargesRemaining)

        val secondTap = ArrowEscapeEngine.applyTap(firstTap.nextState, 1)
        assertNotNull(secondTap)
        assertEquals(TapActionOutcome.ActionKind.ESCAPED, secondTap!!.actionKind)
        assertTrue(secondTap.nextState.isCompleted)
    }

    @Test
    fun `ghost arrow phases through barrier while normal arrow is blocked`() {
        val barrier = GridPoint(1, 2)
        val board = BoardState(
            rows = 4,
            cols = 4,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(1, 0), GridPoint(1, 1)), Direction.RIGHT, type = ArrowType.NORMAL),
                ArrowPiece(2, listOf(GridPoint(0, 2)), Direction.DOWN, type = ArrowType.GHOST)
            ),
            barrierCells = setOf(barrier)
        )
        val normalCheck = ArrowEscapeEngine.checkEscape(board, 1)
        assertTrue(normalCheck is EscapeCheckResult.BlockedByBarrier)
        assertEquals(barrier, (normalCheck as EscapeCheckResult.BlockedByBarrier).hitPoint)
        assertNull(ArrowEscapeEngine.applyTap(board, 1))

        val ghostCheck = ArrowEscapeEngine.checkEscape(board, 2)
        assertTrue(ghostCheck is EscapeCheckResult.CanEscape)
    }

    @Test
    fun `rotating turntable spins clockwise until forward lane clears`() {
        val board = BoardState(
            rows = 4,
            cols = 4,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(1, 1)), Direction.UP, type = ArrowType.ROTATING),
                ArrowPiece(2, listOf(GridPoint(0, 1)), Direction.RIGHT, type = ArrowType.NORMAL)
            )
        )
        assertTrue(ArrowEscapeEngine.checkEscape(board, 1) is EscapeCheckResult.CanRotate)
        val spun = ArrowEscapeEngine.applyTap(board, 1)
        assertNotNull(spun)
        assertEquals(TapActionOutcome.ActionKind.ROTATED, spun!!.actionKind)
        assertEquals(Direction.RIGHT, spun.nextState.arrows.first { it.id == 1 }.direction)
        assertTrue(ArrowEscapeEngine.checkEscape(spun.nextState, 1) is EscapeCheckResult.CanEscape)
    }

    @Test
    fun `bomb arrow blasts up to two nearby unlocked non-key arrows`() {
        val board = BoardState(
            rows = 5,
            cols = 5,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(0, 0), GridPoint(0, 1)), Direction.RIGHT, type = ArrowType.BOMB),
                ArrowPiece(2, listOf(GridPoint(1, 1)), Direction.DOWN, type = ArrowType.NORMAL),
                ArrowPiece(3, listOf(GridPoint(1, 2)), Direction.DOWN, type = ArrowType.NORMAL),
                ArrowPiece(4, listOf(GridPoint(4, 4)), Direction.RIGHT, type = ArrowType.KEY, lockGroup = 1),
                ArrowPiece(5, listOf(GridPoint(4, 0)), Direction.LEFT, type = ArrowType.LOCKED, lockGroup = 1, isLocked = true)
            )
        )
        val outcome = ArrowEscapeEngine.applyTap(board, 1)
        assertNotNull(outcome)
        assertEquals(2, outcome!!.blastedArrows.size)
        // Active KEY (4) and LOCKED (5) must survive the blast
        val survivingIds = outcome.nextState.arrows.map { it.id }.toSet()
        assertTrue(4 in survivingIds && 5 in survivingIds)
    }

    @Test
    fun `timer arrow grants bonus seconds and combo multiplier scales score`() {
        val board = BoardState(
            rows = 4,
            cols = 4,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(0, 0)), Direction.LEFT, type = ArrowType.NORMAL),
                ArrowPiece(2, listOf(GridPoint(1, 0)), Direction.LEFT, type = ArrowType.TIMER)
            ),
            timeLimitSeconds = 30
        )
        val first = ArrowEscapeEngine.applyTap(board, 1, comboActive = true)!!
        assertEquals(1, first.nextState.comboCount)
        assertEquals(50, first.scoreGained)

        val second = ArrowEscapeEngine.applyTap(first.nextState, 2, comboActive = true)!!
        assertEquals(ArrowEscapeEngine.TIMER_BONUS_SECONDS, second.bonusSecondsAdded)
        assertEquals(2, second.nextState.comboCount)
        assertEquals(240, second.scoreGained) // 120 * 2x combo

        val reset = ArrowEscapeEngine.recordInvalidAttempt(first.nextState)
        assertEquals(0, reset.comboCount)
    }

    @Test
    fun `solver detects cyclic deadlock as unsolvable`() {
        val deadlock = BoardState(
            rows = 5,
            cols = 5,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(2, 0), GridPoint(1, 0), GridPoint(1, 1), GridPoint(1, 2)), Direction.RIGHT, 0),
                ArrowPiece(2, listOf(GridPoint(0, 3), GridPoint(1, 3), GridPoint(2, 3)), Direction.DOWN, 1),
                ArrowPiece(3, listOf(GridPoint(4, 1), GridPoint(3, 1), GridPoint(2, 1)), Direction.UP, 2),
                ArrowPiece(4, listOf(GridPoint(3, 4), GridPoint(3, 3), GridPoint(3, 2)), Direction.LEFT, 3)
            )
        )
        val result = ArrowEscapeSolver.solve(deadlock)
        assertFalse(result.isSolvable)
    }

    @Test
    fun `all handcrafted mechanic intro levels 1 to 10 are valid and solvable`() {
        for (levelNum in 1..10) {
            val spec = ChapterCatalog.levelSpec(levelNum)
            val board = PuzzleGenerator.generate(spec)
            assertTrue("Geometry invalid for intro level $levelNum", ArrowEscapeEngine.isBoardGeometryValid(board))
            val solution = ArrowEscapeSolver.solve(board)
            assertTrue("Intro level $levelNum is NOT solvable!", solution.isSolvable)
            assertTrue("Intro level $levelNum should have positive totalMovesRequired", solution.totalMovesRequired > 0)
            assertTrue("Intro level $levelNum metrics score invalid", solution.metrics.complexityScore >= 0)
        }
        // Verify specific mechanic intros exist
        assertTrue(PuzzleGenerator.generate(ChapterCatalog.levelSpec(5)).arrows.any { it.type == ArrowType.KEY })
        assertTrue(PuzzleGenerator.generate(ChapterCatalog.levelSpec(6)).arrows.any { it.type == ArrowType.DOUBLE })
        assertTrue(PuzzleGenerator.generate(ChapterCatalog.levelSpec(7)).arrows.any { it.type == ArrowType.GHOST })
        assertTrue(PuzzleGenerator.generate(ChapterCatalog.levelSpec(8)).arrows.any { it.type == ArrowType.ROTATING })
        assertTrue(PuzzleGenerator.generate(ChapterCatalog.levelSpec(9)).arrows.any { it.type == ArrowType.BOMB })
    }

    @Test
    fun `every chapter level across all 600 levels in 24 chapters is valid and solvable`() {
        assertEquals(600, ChapterCatalog.TOTAL_LEVELS)
        assertEquals(24, ChapterCatalog.TOTAL_CHAPTERS)
        assertEquals(25, ChapterCatalog.LEVELS_PER_CHAPTER)
        assertEquals(24, ChapterCatalog.chapters.size)

        for (levelNum in 1..ChapterCatalog.TOTAL_LEVELS) {
            val spec = ChapterCatalog.levelSpec(levelNum)
            val board = PuzzleGenerator.generate(spec)
            assertTrue("Geometry invalid for level $levelNum", ArrowEscapeEngine.isBoardGeometryValid(board))
            assertTrue("No arrows generated for level $levelNum", board.arrows.isNotEmpty())
            val solution = ArrowEscapeSolver.solve(board)
            assertTrue("Level $levelNum is NOT solvable!", solution.isSolvable)
            assertTrue("Total moves required must be > 0 for level $levelNum", solution.totalMovesRequired > 0)
        }
    }

    @Test
    fun `all 7 game modes generate valid solvable boards`() {
        for (mode in GameMode.entries) {
            val spec = if (mode == GameMode.DAILY) {
                ChapterCatalog.dailySpec("2026-12-27")
            } else {
                ChapterCatalog.modeSpec(mode, stageNumber = 1)
            }
            val board = PuzzleGenerator.generate(spec)
            assertTrue("Geometry invalid for mode $mode", ArrowEscapeEngine.isBoardGeometryValid(board))
            val solution = ArrowEscapeSolver.solve(board)
            assertTrue("Mode $mode board is NOT solvable!", solution.isSolvable)
        }
    }

    @Test
    fun `daily challenge generation is deterministic per date and solvable`() {
        val specA1 = ChapterCatalog.dailySpec("2026-12-27")
        val specA2 = ChapterCatalog.dailySpec("2026-12-27")
        val specB = ChapterCatalog.dailySpec("2026-12-28")

        val boardA1 = PuzzleGenerator.generate(specA1)
        val boardA2 = PuzzleGenerator.generate(specA2)
        val boardB = PuzzleGenerator.generate(specB)

        assertEquals(boardA1, boardA2)
        assertNotEquals(boardA1.arrows, boardB.arrows)
        assertTrue(ArrowEscapeSolver.isSolvable(boardA1))
        assertTrue(ArrowEscapeSolver.isSolvable(boardB))
    }

    @Test
    fun `shuffle preserves exact solvability and geometry`() {
        val spec = ChapterCatalog.levelSpec(15)
        val board = PuzzleGenerator.generate(spec)
        val shuffled = ArrowEscapeEngine.shuffleOrientations(board, seed = 999L)
        assertTrue(ArrowEscapeEngine.isBoardGeometryValid(shuffled))
        assertTrue(ArrowEscapeSolver.isSolvable(shuffled))
        assertEquals(board.arrows.size, shuffled.arrows.size)
    }

    @Test
    fun `undo preserves exact immutable prior board state`() {
        val original = PuzzleGenerator.generate(ChapterCatalog.levelSpec(1))
        val freeArrow = ArrowEscapeEngine.findBestHintArrow(original)!!
        val afterMove = ArrowEscapeEngine.applyEscape(original, freeArrow.id)!!
        assertEquals(original.arrows.size - 1, afterMove.arrows.size)
        assertEquals(1, afterMove.movesTaken)
        assertEquals(0, original.movesTaken)
        assertTrue(original.arrows.any { it.id == freeArrow.id })
    }

    @Test
    fun `completed levels do not reward completion coins repeatedly`() {
        val start = PlayerProgress(coins = 0, xp = 0)
        val (afterFirst, firstReward) = ProgressionCalculator.evaluateLevelCompletion(
            current = start,
            levelNumber = 1,
            difficulty = Difficulty.TUTORIAL,
            arrowsCleared = 3,
            elapsedSec = 10,
            movesTaken = 3,
            invalidAttempts = 1,
            hintsUsed = 0
        )
        assertTrue(firstReward.isFirstCompletion)
        assertTrue(firstReward.coinsEarned > 0)

        val (afterReplaySame, replaySameReward) = ProgressionCalculator.evaluateLevelCompletion(
            current = afterFirst,
            levelNumber = 1,
            difficulty = Difficulty.TUTORIAL,
            arrowsCleared = 3,
            elapsedSec = 8,
            movesTaken = 3,
            invalidAttempts = 1,
            hintsUsed = 0
        )
        assertFalse(replaySameReward.isFirstCompletion)
        assertEquals(0, replaySameReward.coinsEarned)
        assertEquals(afterFirst.coins, afterReplaySame.coins)

        // Replay improving from 2 stars to 3 stars -> ONLY +6 star delta bonus!
        val (_, replayUpgradeReward) = ProgressionCalculator.evaluateLevelCompletion(
            current = afterReplaySame,
            levelNumber = 1,
            difficulty = Difficulty.TUTORIAL,
            arrowsCleared = 3,
            elapsedSec = 7,
            movesTaken = 3,
            invalidAttempts = 0,
            hintsUsed = 0
        )
        assertEquals(1, replayUpgradeReward.newStarsDelta)
        assertEquals(6, replayUpgradeReward.coinsEarned)
    }

    @Test
    fun `rank ladder and mission counters update on level clear`() {
        assertEquals("Initiate", RankCatalog.rankForLevel(1).titleEn)
        assertEquals("Void Architect", RankCatalog.rankForLevel(24).titleEn)
        assertEquals("Obsidian Legend", RankCatalog.rankForLevel(40).titleEn)

        val start = PlayerProgress(coins = 0, xp = 0)
        val (afterBoss, reward) = ProgressionCalculator.evaluateLevelCompletion(
            current = start,
            levelNumber = 1,
            difficulty = Difficulty.HARD,
            arrowsCleared = 12,
            elapsedSec = 25,
            movesTaken = 12,
            invalidAttempts = 0,
            hintsUsed = 0,
            boardScore = 800,
            maxCombo = 5,
            specialsTriggered = 6,
            gameMode = GameMode.BOSS,
            todayKey = "2026-12-27"
        )
        assertEquals(1, afterBoss.bossWins)
        assertEquals(5, afterBoss.bestCombo)
        assertEquals(1, afterBoss.dailyClearsToday)
        assertEquals(5, afterBoss.dailyBestComboToday)
        assertEquals(6, afterBoss.dailySpecialsToday)
        assertTrue(afterBoss.missionProgress("dm_combo_4") >= MissionCatalog.dailyMissions[1].target)
        assertTrue(afterBoss.missionProgress("dm_special_5") >= MissionCatalog.dailyMissions[2].target)
        assertTrue(reward.scoreTotal > 800)
        assertTrue(reward.isNewHighScore)
    }

    @Test
    fun `daily streak increments on consecutive days and resets after gap`() {
        val start = PlayerProgress(coins = 0)
        val (day1, r1) = ProgressionCalculator.evaluateDailyCompletion(
            current = start,
            dateKey = "2026-12-20",
            difficulty = Difficulty.CHALLENGING,
            arrowsCleared = 12,
            elapsedSec = 45,
            invalidAttempts = 0,
            hintsUsed = 0
        )
        assertEquals(1, day1.currentDailyStreak)
        assertTrue(r1.coinsEarned > 0)

        val (day1Again, r1Again) = ProgressionCalculator.evaluateDailyCompletion(
            current = day1,
            dateKey = "2026-12-20",
            difficulty = Difficulty.CHALLENGING,
            arrowsCleared = 12,
            elapsedSec = 40,
            invalidAttempts = 0,
            hintsUsed = 0
        )
        assertEquals(1, day1Again.currentDailyStreak)
        assertEquals(0, r1Again.coinsEarned)

        val (day2, _) = ProgressionCalculator.evaluateDailyCompletion(
            current = day1Again,
            dateKey = "2026-12-21",
            difficulty = Difficulty.CHALLENGING,
            arrowsCleared = 12,
            elapsedSec = 42,
            invalidAttempts = 0,
            hintsUsed = 0
        )
        assertEquals(2, day2.currentDailyStreak)
        assertEquals(2, day2.bestDailyStreak)

        val (dayGap, _) = ProgressionCalculator.evaluateDailyCompletion(
            current = day2,
            dateKey = "2026-12-25",
            difficulty = Difficulty.CHALLENGING,
            arrowsCleared = 12,
            elapsedSec = 42,
            invalidAttempts = 0,
            hintsUsed = 0
        )
        assertEquals(1, dayGap.currentDailyStreak)
        assertEquals(2, dayGap.bestDailyStreak)
    }

    @Test
    fun `daily login rewards escalate across 7 days, prevent double claims, and reset on gap`() {
        assertEquals(7, DailyLoginCatalog.rewards.size)
        val start = PlayerProgress(coins = 0, xp = 0)
        val (d1, r1) = ProgressionCalculator.evaluateDailyLoginClaim(start, "2026-12-20")!!
        assertEquals(1, d1.loginStreakDay)
        assertEquals(20, r1.coins)
        // Double claim same day must return null
        assertNull(ProgressionCalculator.evaluateDailyLoginClaim(d1, "2026-12-20"))
        // Consecutive day escalates
        val (d2, r2) = ProgressionCalculator.evaluateDailyLoginClaim(d1, "2026-12-21")!!
        assertEquals(2, d2.loginStreakDay)
        assertTrue(r2.coins > r1.coins)
        // Gap resets to day 1
        val (reset, rReset) = ProgressionCalculator.evaluateDailyLoginClaim(d2, "2026-12-25")!!
        assertEquals(1, reset.loginStreakDay)
        assertEquals(20, rReset.coins)
    }

    @Test
    fun `milestones every 25 levels up to 600 enforce completion threshold and anti-double-claim`() {
        assertEquals(24, MilestoneCatalog.all.size)
        assertEquals(25, MilestoneCatalog.all.first().levelTarget)
        assertEquals(600, MilestoneCatalog.all.last().levelTarget)

        val underProgress = PlayerProgress(coins = 0, levelStars = (1..24).associateWith { 1 })
        assertNull(ProgressionCalculator.evaluateMilestoneClaim(underProgress, 25))

        val ready = PlayerProgress(coins = 0, levelStars = (1..25).associateWith { 2 })
        val (claimed, def) = ProgressionCalculator.evaluateMilestoneClaim(ready, 25)!!
        assertEquals(def.coinReward, claimed.coins)
        assertTrue(25 in claimed.claimedMilestones)
        assertNull(ProgressionCalculator.evaluateMilestoneClaim(claimed, 25))
    }

    @Test
    fun `9-tier difficulty system maps exact requested level ranges`() {
        assertEquals(Difficulty.TUTORIAL, ChapterCatalog.levelSpec(1).difficulty)
        assertEquals(Difficulty.TUTORIAL, ChapterCatalog.levelSpec(10).difficulty)
        assertEquals(Difficulty.NORMAL, ChapterCatalog.levelSpec(11).difficulty)
        assertEquals(Difficulty.NORMAL, ChapterCatalog.levelSpec(30).difficulty)
        assertEquals(Difficulty.CHALLENGING, ChapterCatalog.levelSpec(31).difficulty)
        assertEquals(Difficulty.CHALLENGING, ChapterCatalog.levelSpec(60).difficulty)
        assertEquals(Difficulty.HARD, ChapterCatalog.levelSpec(61).difficulty)
        assertEquals(Difficulty.HARD, ChapterCatalog.levelSpec(100).difficulty)
        assertEquals(Difficulty.VERY_HARD, ChapterCatalog.levelSpec(101).difficulty)
        assertEquals(Difficulty.VERY_HARD, ChapterCatalog.levelSpec(200).difficulty)
        assertEquals(Difficulty.EXPERT, ChapterCatalog.levelSpec(201).difficulty)
        assertEquals(Difficulty.EXPERT, ChapterCatalog.levelSpec(300).difficulty)
        assertEquals(Difficulty.EXTREME, ChapterCatalog.levelSpec(301).difficulty)
        assertEquals(Difficulty.EXTREME, ChapterCatalog.levelSpec(400).difficulty)
        assertEquals(Difficulty.MASTER, ChapterCatalog.levelSpec(401).difficulty)
        assertEquals(Difficulty.MASTER, ChapterCatalog.levelSpec(500).difficulty)
        assertEquals(Difficulty.INSANE, ChapterCatalog.levelSpec(501).difficulty)
        assertEquals(Difficulty.INSANE, ChapterCatalog.levelSpec(600).difficulty)
    }

    @Test
    fun `moving obstacle blocks normal arrows, allows ghost, and ping-pongs on valid moves`() {
        val obstacle = MovingObstacle(
            id = 1,
            track = listOf(GridPoint(1, 2), GridPoint(2, 2), GridPoint(3, 2)),
            currentIndex = 0,
            directionSign = 1
        )
        val board = BoardState(
            rows = 4,
            cols = 4,
            movingObstacles = listOf(obstacle),
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(1, 0), GridPoint(1, 1)), Direction.RIGHT, type = ArrowType.NORMAL),
                ArrowPiece(2, listOf(GridPoint(0, 2)), Direction.DOWN, type = ArrowType.GHOST),
                ArrowPiece(3, listOf(GridPoint(0, 0)), Direction.LEFT, type = ArrowType.NORMAL)
            )
        )
        // Normal arrow 1 blocked by obstacle at (1,2)
        val blocked = ArrowEscapeEngine.checkEscape(board, 1)
        assertTrue(blocked is EscapeCheckResult.BlockedByObstacle)
        assertEquals(GridPoint(1, 2), (blocked as EscapeCheckResult.BlockedByObstacle).hitPoint)
        // Ghost arrow 2 phases right past obstacle
        assertTrue(ArrowEscapeEngine.checkEscape(board, 2) is EscapeCheckResult.CanEscape)
        // Escape arrow 3 steps obstacle down to (2,2), opening arrow 1's lane!
        val after3 = ArrowEscapeEngine.applyTap(board, 3)!!.nextState
        assertEquals(GridPoint(2, 2), after3.movingObstacles.first().currentCell)
        assertTrue(ArrowEscapeEngine.checkEscape(after3, 1) is EscapeCheckResult.CanEscape)
        // Verify ping-pong bounce at end of track
        var obs = obstacle
        obs = obs.stepped() // idx 1
        obs = obs.stepped() // idx 2
        obs = obs.stepped() // bounce back to idx 1
        assertEquals(1, obs.currentIndex)
        assertEquals(-1, obs.directionSign)
    }

    @Test
    fun `hidden arrow auto-reveals when nearby arrow escapes`() {
        val board = BoardState(
            rows = 5,
            cols = 5,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(0, 0), GridPoint(0, 1)), Direction.RIGHT),
                ArrowPiece(2, listOf(GridPoint(1, 2), GridPoint(1, 3)), Direction.RIGHT, isHidden = true),
                ArrowPiece(3, listOf(GridPoint(4, 4)), Direction.RIGHT, isHidden = true)
            )
        )
        val outcome = ArrowEscapeEngine.applyTap(board, 1)!!
        assertTrue(2 in outcome.revealedArrowIds)
        assertFalse(3 in outcome.revealedArrowIds)
        assertFalse(outcome.nextState.arrows.first { it.id == 2 }.isHidden)
        assertTrue(outcome.nextState.arrows.first { it.id == 3 }.isHidden)
        val manuallyRevealed = ArrowEscapeEngine.revealHiddenArrow(outcome.nextState, 3)
        assertFalse(manuallyRevealed.arrows.first { it.id == 3 }.isHidden)
    }

    @Test
    fun `multi-stage boss milestones generate solvable independent stages`() {
        val boss50 = ChapterCatalog.levelSpec(50)
        assertEquals(2, boss50.stageCount)
        for (stage in 1..boss50.stageCount) {
            val board = PuzzleGenerator.generateStage(boss50, stage)
            assertEquals(stage, board.stageIndex)
            assertEquals(2, board.totalStages)
            assertTrue(ArrowEscapeEngine.isBoardGeometryValid(board))
            assertTrue(ArrowEscapeSolver.isSolvable(board))
        }

        val finale600 = ChapterCatalog.levelSpec(600)
        assertEquals(3, finale600.stageCount)
        for (stage in 1..finale600.stageCount) {
            val board = PuzzleGenerator.generateStage(finale600, stage)
            assertEquals(stage, board.stageIndex)
            assertEquals(3, board.totalStages)
            assertTrue(ArrowEscapeEngine.isBoardGeometryValid(board))
            assertTrue(ArrowEscapeSolver.isSolvable(board))
        }
    }

    @Test
    fun `advanced tiers exhibit genuinely higher complexity and deeper chains than early tiers`() {
        val tutorialBoard = PuzzleGenerator.generate(ChapterCatalog.levelSpec(2))
        val hardBoard = PuzzleGenerator.generate(ChapterCatalog.levelSpec(80))
        val expertBoard = PuzzleGenerator.generate(ChapterCatalog.levelSpec(250))
        val insaneBoard = PuzzleGenerator.generate(ChapterCatalog.levelSpec(550))

        val tutorialSol = ArrowEscapeSolver.solve(tutorialBoard)
        val hardSol = ArrowEscapeSolver.solve(hardBoard)
        val expertSol = ArrowEscapeSolver.solve(expertBoard)
        val insaneSol = ArrowEscapeSolver.solve(insaneBoard)

        assertTrue("Early levels must still contain many tokens (${tutorialBoard.arrows.size})", tutorialBoard.arrows.size >= 10)
        assertTrue("Hard levels must contain many tokens (${hardBoard.arrows.size})", hardBoard.arrows.size >= 25)
        assertTrue("Expert levels must contain many tokens (${expertBoard.arrows.size})", expertBoard.arrows.size >= 34)
        assertTrue("Insane levels must contain a very large number of tokens (${insaneBoard.arrows.size})", insaneBoard.arrows.size >= 48)
        assertTrue("Hard should be more complex than Tutorial", hardSol.metrics.complexityScore > tutorialSol.metrics.complexityScore)
        assertTrue("Expert should be more complex than Hard", expertSol.metrics.complexityScore > hardSol.metrics.complexityScore)
        assertTrue("Insane should be more complex than Expert", insaneSol.metrics.complexityScore > expertSol.metrics.complexityScore)
        assertTrue("Insane should require significantly more moves than Tutorial", insaneSol.totalMovesRequired >= tutorialSol.totalMovesRequired * 3)
        assertTrue("Insane rating should be high", insaneSol.metrics.rating >= 7)
    }

    @Test
    fun `every single campaign level 1 to 600 clears completely via applyTap without deadlocks`() {
        for (levelNum in 1..ChapterCatalog.TOTAL_LEVELS) {
            val spec = ChapterCatalog.levelSpec(levelNum)
            for (stage in 1..spec.stageCount) {
                var board = PuzzleGenerator.generateStage(spec, stage)
                assertTrue("Invalid geometry on L$levelNum S$stage", ArrowEscapeEngine.isBoardGeometryValid(board))
                assertTrue("Token count too low on L$levelNum S$stage (${board.arrows.size})", board.arrows.size >= 8)

                val solverRes = ArrowEscapeSolver.solve(board)
                assertTrue("Solver says L$levelNum S$stage is unsolvable", solverRes.isSolvable)
                board.movesLimit?.let { limit ->
                    assertTrue(
                        "L$levelNum S$stage movesLimit=$limit is below solver optimal=${solverRes.totalMovesRequired}",
                        limit >= solverRes.totalMovesRequired
                    )
                }

                var simBoard = board.copy(movesLimit = null)
                var safety = 0
                val maxSteps = simBoard.arrows.size * 12 + 40
                while (!simBoard.isCompleted && safety < maxSteps) {
                    val hint = ArrowEscapeEngine.findBestHintArrow(simBoard)
                    if (hint == null) {
                        val info = buildString {
                            append("Stuck on L$levelNum S$stage with ${simBoard.arrows.size} arrows left (obs=${simBoard.movingObstacles}, barriers=${simBoard.barrierCells})\n")
                            simBoard.arrows.forEach { a ->
                                val chk = ArrowEscapeEngine.checkEscape(simBoard, a.id)
                                append("  arrow id=${a.id} type=${a.type} dir=${a.direction} locked=${a.isLocked}(g=${a.lockGroup}) hidden=${a.isHidden} path=${a.path} check=$chk\n")
                            }
                        }
                        org.junit.Assert.fail(info)
                    }
                    val outcome = ArrowEscapeEngine.applyTap(simBoard, hint!!.id, comboActive = true)
                    assertNotNull(
                        "applyTap returned null for hint arrow ${hint.id} (${hint.type}, locked=${hint.isLocked}) on L$levelNum S$stage: check=${ArrowEscapeEngine.checkEscape(simBoard, hint.id)}",
                        outcome
                    )
                    simBoard = outcome!!.nextState
                    safety++
                }
                assertTrue("Did not complete L$levelNum S$stage within $maxSteps taps", simBoard.isCompleted)
                assertTrue("Empty board after completion must hold on L$levelNum S$stage", simBoard.arrows.isEmpty())
            }
        }
    }

    @Test
    fun `all 7 game modes complete end-to-end via applyTap`() {
        for (mode in GameMode.entries) {
            val spec = if (mode == GameMode.DAILY) {
                ChapterCatalog.dailySpec("2026-12-27")
            } else {
                ChapterCatalog.modeSpec(mode, stageNumber = 1)
            }
            for (stage in 1..spec.stageCount) {
                var board = PuzzleGenerator.generateStage(spec, stage)
                var steps = 0
                val maxSteps = board.arrows.size * 12 + 40
                while (!board.isCompleted && steps < maxSteps) {
                    val hint = ArrowEscapeEngine.findBestHintArrow(board)
                    assertNotNull("Mode $mode S$stage deadlocked", hint)
                    val out = ArrowEscapeEngine.applyTap(board, hint!!.id, comboActive = true)
                    assertNotNull("Mode $mode S$stage tap failed", out)
                    board = out!!.nextState
                    steps++
                }
                assertTrue("Mode $mode S$stage did not complete", board.isCompleted)
            }
        }
    }

    @Test
    fun `move limit triggers outOfMoves cleanly and undo recovers`() {
        val board = BoardState(
            rows = 4,
            cols = 4,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(0, 0)), Direction.LEFT),
                ArrowPiece(2, listOf(GridPoint(1, 0)), Direction.LEFT)
            ),
            movesLimit = 1
        )
        val afterFirst = ArrowEscapeEngine.applyTap(board, 1)!!.nextState
        assertFalse(afterFirst.isCompleted)
        assertTrue(afterFirst.isOutOfMoves)
        assertEquals(0, afterFirst.remainingMoves)
        // Original immutable snapshot still recoverable via undo
        assertFalse(board.isOutOfMoves)
        assertEquals(1, board.remainingMoves)
    }

    @Test
    fun `multi-stage level 600 finale carries stats cleanly across 3 stages`() {
        val finale = ChapterCatalog.levelSpec(600)
        assertEquals(3, finale.stageCount)
        var cumulativeMoves = 0
        var cumulativeScore = 0
        for (stage in 1..3) {
            var board = PuzzleGenerator.generateStage(finale, stage).copy(
                movesTaken = cumulativeMoves,
                currentScore = cumulativeScore
            )
            var guard = 0
            while (!board.isCompleted && guard < 1200) {
                val next = ArrowEscapeEngine.findBestHintArrow(board)!!
                board = ArrowEscapeEngine.applyTap(board, next.id, comboActive = true)!!.nextState
                guard++
            }
            assertTrue(board.isCompleted)
            assertTrue(board.movesTaken > cumulativeMoves)
            assertTrue(board.currentScore > cumulativeScore)
            cumulativeMoves = board.movesTaken
            cumulativeScore = board.currentScore
        }
    }
}
