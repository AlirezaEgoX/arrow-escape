package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.arrowescape.data.GamePreferencesRepository
import com.example.arrowescape.data.SavedGameSession
import com.example.arrowescape.domain.PlayerProgress
import com.example.arrowescape.game.model.ArrowPiece
import com.example.arrowescape.game.model.ArrowType
import com.example.arrowescape.game.model.BoardState
import com.example.arrowescape.game.model.Direction
import com.example.arrowescape.game.model.GameMode
import com.example.arrowescape.game.model.GridPoint
import com.example.arrowescape.game.model.MovingObstacle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Arrow Escape`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Arrow Escape", context.getString(R.string.app_name))
    }

    @Test
    fun `v2 player progress save and load JSON round trip is lossless`() {
        val original = PlayerProgress(
            coins = 245,
            xp = 680,
            unlockedLevel = 14,
            levelStars = mapOf(1 to 3, 2 to 2, 3 to 3),
            levelBestTimesSec = mapOf(1 to 9, 2 to 18),
            levelBestMoves = mapOf(1 to 3, 2 to 4),
            completedDailyDates = setOf("2026-12-26", "2026-12-27"),
            currentDailyStreak = 2,
            bestDailyStreak = 4,
            lastDailyCompletedDate = "2026-12-27",
            unlockedAchievements = setOf("first_escape", "daily_starter", "boss_slayer"),
            purchasedArrowThemes = setOf("obsidian_ink", "high_contrast"),
            purchasedBoardThemes = setOf("obsidian_slate", "charcoal_gallery"),
            purchasedArrowSkins = setOf("tube", "blade"),
            totalArrowsRemoved = 142,
            totalPlaytimeSec = 940L,
            totalHintsUsed = 3,
            totalNoHintWins = 9,
            totalPerfectWins = 6,
            highScore = 4250,
            totalScore = 18900L,
            bestCombo = 6,
            specialArrowsTriggered = 31,
            bossWins = 2,
            modeClearedCounts = mapOf("BOSS" to 2, "TIME_ATTACK" to 4),
            missionDateKey = "2026-12-27",
            dailyClearsToday = 2,
            dailyBestComboToday = 5,
            dailySpecialsToday = 7,
            claimedMissionsToday = setOf("dm_combo_4"),
            weeklyKey = "2026-W52",
            weeklyClears = 11,
            weeklyClaimed = true,
            lastLoginClaimDate = "2026-12-27",
            loginStreakDay = 4,
            claimedMilestones = setOf(25, 50)
        )
        val encoded = GamePreferencesRepository.encodeProgress(original)
        val decoded = GamePreferencesRepository.decodeProgress(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun `legacy v1 progress JSON migrates cleanly into v2 defaults`() {
        val legacyJson = """
            {
              "coins": 310,
              "xp": 520,
              "unlockedLevel": 19,
              "levelStars": {"1": 3, "2": 2},
              "levelBestTimesSec": {"1": 12},
              "levelBestMoves": {"1": 4},
              "completedDailyDates": ["2026-12-20"],
              "currentDailyStreak": 3,
              "bestDailyStreak": 5,
              "lastDailyCompletedDate": "2026-12-20",
              "unlockedAchievements": ["first_escape"],
              "purchasedArrowThemes": ["neon_default"],
              "purchasedBoardThemes": ["midnight_navy"],
              "totalArrowsRemoved": 95,
              "totalPlaytimeSec": 480,
              "totalHintsUsed": 2,
              "totalNoHintWins": 7,
              "totalPerfectWins": 4
            }
        """.trimIndent()
        val decoded = GamePreferencesRepository.decodeProgress(legacyJson)
        assertEquals(310, decoded.coins)
        assertEquals(520, decoded.xp)
        assertEquals(19, decoded.unlockedLevel)
        assertEquals(mapOf(1 to 3, 2 to 2), decoded.levelStars)
        assertEquals(3, decoded.currentDailyStreak)
        assertEquals(5, decoded.bestDailyStreak)
        assertEquals(0, decoded.highScore)
        assertEquals(0, decoded.bossWins)
        assertTrue("tube" in decoded.purchasedArrowSkins)
        assertTrue("obsidian_ink" in decoded.purchasedArrowThemes)
        assertTrue("obsidian_slate" in decoded.purchasedBoardThemes)
        assertEquals(null, decoded.lastLoginClaimDate)
        assertEquals(0, decoded.loginStreakDay)
        assertTrue(decoded.claimedMilestones.isEmpty())
    }

    @Test
    fun `active v2 gameplay session save and load preserves specials, barriers, and voids`() {
        val board = BoardState(
            rows = 5,
            cols = 5,
            arrows = listOf(
                ArrowPiece(1, listOf(GridPoint(0, 1), GridPoint(0, 2)), Direction.RIGHT, type = ArrowType.KEY, lockGroup = 1),
                ArrowPiece(2, listOf(GridPoint(1, 0), GridPoint(1, 1)), Direction.RIGHT, type = ArrowType.LOCKED, lockGroup = 1, isLocked = true),
                ArrowPiece(3, listOf(GridPoint(2, 0), GridPoint(2, 1)), Direction.RIGHT, type = ArrowType.DOUBLE, chargesRemaining = 2),
                ArrowPiece(4, listOf(GridPoint(3, 0)), Direction.RIGHT, type = ArrowType.GHOST),
                ArrowPiece(5, listOf(GridPoint(3, 3)), Direction.UP, type = ArrowType.ROTATING),
                ArrowPiece(6, listOf(GridPoint(4, 1)), Direction.RIGHT, type = ArrowType.BOMB),
                ArrowPiece(7, listOf(GridPoint(4, 3)), Direction.UP, type = ArrowType.TIMER, isHidden = true)
            ),
            movesTaken = 3,
            invalidAttempts = 1,
            hintsUsed = 1,
            disabledCells = setOf(GridPoint(0, 0), GridPoint(0, 4)),
            barrierCells = setOf(GridPoint(3, 2)),
            movingObstacles = listOf(
                MovingObstacle(
                    id = 1,
                    track = listOf(GridPoint(2, 3), GridPoint(2, 4)),
                    currentIndex = 1,
                    directionSign = -1
                )
            ),
            gameMode = GameMode.BOSS,
            timeLimitSeconds = 90,
            optimalMoves = 8,
            currentScore = 450,
            comboCount = 3,
            maxComboAchieved = 4,
            specialTriggeredCount = 2,
            bonusSecondsEarned = 8,
            difficultyRating = 8,
            stageIndex = 2,
            totalStages = 3
        )
        val session = SavedGameSession(
            isDaily = false,
            levelNumber = 25,
            dailyDateKey = null,
            elapsedSeconds = 27,
            boardState = board,
            gameMode = GameMode.BOSS,
            modeStage = 3
        )
        val encoded = GamePreferencesRepository.encodeSession(session)
        val decoded = GamePreferencesRepository.decodeSession(encoded)
        assertNotNull(decoded)
        assertEquals(session, decoded)
    }

    @Test
    fun `resetAllProgress preserves local player name and onboarding completion`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = GamePreferencesRepository(context)

        repo.updateSettings {
            it.copy(playerName = "Aria", hasCompletedNameOnboarding = true)
        }
        repo.updateProgress {
            it.copy(coins = 500, unlockedLevel = 42, levelStars = mapOf(1 to 3))
        }
        repo.resetAllProgress()

        val settingsAfter = repo.settingsFlow.first()
        val progressAfter = repo.progressFlow.first()
        assertEquals("Aria", settingsAfter.playerName)
        assertTrue(settingsAfter.hasCompletedNameOnboarding)
        assertEquals(1, progressAfter.unlockedLevel)
        assertTrue(progressAfter.levelStars.isEmpty())
    }

    @Test
    fun `studio intro audio honors muted sfx toggle without crashing on JVM`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = com.example.arrowescape.audio.SoundEngine(context)
        engine.updateSettings(music = 0f, sfx = 0f, vibration = false, haptics = false)
        // Must return immediately without crashing when muted
        engine.playStudioIntroSweep()
        engine.playStudioIntroLockTick(1.0)
        engine.playStudioIntroChime()
        engine.onPause()
    }

    @Test
    fun `GameViewModel enforces non-blank player name and updates onboarding flag deterministically`() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val vm = com.example.arrowescape.presentation.GameViewModel(app)

        // Blank / whitespace names must be rejected
        assertTrue(!vm.completeNameOnboarding(""))
        assertTrue(!vm.completeNameOnboarding("    "))
        assertTrue(!vm.setPlayerName(""))
        assertTrue(!vm.setPlayerName("   "))

        // Valid name trimmed and accepted
        assertTrue(vm.completeNameOnboarding("  StingPlayer  "))
        assertEquals(true, vm.hasCompletedOnboarding.value)
        assertTrue(vm.setPlayerName("  Updated  "))
    }
}
