package com.example.arrowescape.domain

import com.example.arrowescape.game.model.Difficulty
import com.example.arrowescape.game.model.GameMode
import java.util.Calendar
import java.util.Locale

/**
 * Player rank title ladder tied to earned XP levels.
 */
data class PlayerRank(
    val titleEn: String,
    val titleFa: String,
    val titleAr: String,
    val minLevel: Int,
    val accentHex: Long
) {
    fun localizedTitle(lang: String): String = when (lang) {
        "fa" -> titleFa
        "ar" -> titleAr
        else -> titleEn
    }
}

object RankCatalog {
    val ranks: List<PlayerRank> = listOf(
        PlayerRank("Initiate", "تازه‌وارد", "مبتدئ", 1, 0xFF8C8C8C),
        PlayerRank("Pathfinder", "مسیر‌یاب", "مستكشف المسار", 3, 0xFFB0B0B0),
        PlayerRank("Vector Pilot", "خلبان بردار", "طيار المتجه", 6, 0xFFC7C7C7),
        PlayerRank("Cipher Tactician", "رمزگشا", "خبير الشيفرة", 10, 0xFFD9D9D9),
        PlayerRank("Monolith Weaver", "بافنده مونولیت", "نساج المونوليث", 16, 0xFFEBEBEB),
        PlayerRank("Void Architect", "معمار خلأ", "مهندس الفراغ", 24, 0xFFF5F5F5),
        PlayerRank("Obsidian Legend", "افسانه آبسیدین", "أسطورة الأوبسيديان", 35, 0xFFFFFFFF)
    )

    fun rankForLevel(playerLevel: Int): PlayerRank =
        ranks.lastOrNull { playerLevel >= it.minLevel } ?: ranks.first()
}

/**
 * 7-day escalating offline Daily Login Rewards.
 */
data class DailyLoginReward(val day: Int, val coins: Int, val xp: Int)

object DailyLoginCatalog {
    val rewards: List<DailyLoginReward> = listOf(
        DailyLoginReward(1, 20, 25),
        DailyLoginReward(2, 30, 35),
        DailyLoginReward(3, 45, 50),
        DailyLoginReward(4, 60, 65),
        DailyLoginReward(5, 80, 85),
        DailyLoginReward(6, 100, 110),
        DailyLoginReward(7, 160, 175)
    )

    fun rewardForStreakDay(day: Int): DailyLoginReward =
        rewards[((day.coerceAtLeast(1) - 1) % rewards.size)]
}

/**
 * Progress Milestones awarded every 25 levels cleared (25..600).
 */
data class MilestoneDef(val levelTarget: Int, val coinReward: Int, val xpReward: Int)

object MilestoneCatalog {
    val all: List<MilestoneDef> = (25..600 step 25).map { lv ->
        val isMajor = lv % 50 == 0
        MilestoneDef(
            levelTarget = lv,
            coinReward = if (isMajor) 120 + (lv / 50) * 15 else 60 + (lv / 25) * 5,
            xpReward = if (isMajor) 150 + lv / 2 else 80 + lv / 3
        )
    }
}

/**
 * Rotating Daily Missions & Weekly Challenge tracked purely offline.
 */
data class MissionDef(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val titleAr: String,
    val target: Int,
    val coinReward: Int,
    val xpReward: Int
) {
    fun localizedTitle(lang: String): String = when (lang) {
        "fa" -> titleFa
        "ar" -> titleAr
        else -> titleEn
    }
}

object MissionCatalog {
    val dailyMissions: List<MissionDef> = listOf(
        MissionDef("dm_clear_3", "Clear 3 Puzzles", "۳ پازل را حل کنید", "أكمل 3 ألغاز", 3, 45, 50),
        MissionDef("dm_combo_4", "Hit a ×4 Combo", "کمبوی ۴× بزنید", "حقق كومبو ×4", 4, 40, 45),
        MissionDef("dm_special_5", "Trigger 5 Special Arrows", "۵ پیکان ویژه فعال کنید", "فعّل 5 أسهم خاصة", 5, 55, 65)
    )

    val weeklyChallenge = MissionDef(
        id = "weekly_clear_20",
        titleEn = "Weekly Surge: Clear 20 Boards",
        titleFa = "چالش هفتگی: ۲۰ مرحله کامل کنید",
        titleAr = "تحدي الأسبوع: أكمل 20 لوحة",
        target = 20,
        coinReward = 220,
        xpReward = 240
    )
}

/**
 * Full player progress snapshot with backward-compatible defaults for v1->v2 migration.
 */
data class PlayerProgress(
    val coins: Int = 80,
    val xp: Int = 0,
    val unlockedLevel: Int = 1,
    val levelStars: Map<Int, Int> = emptyMap(),
    val levelBestTimesSec: Map<Int, Int> = emptyMap(),
    val levelBestMoves: Map<Int, Int> = emptyMap(),
    val completedDailyDates: Set<String> = emptySet(),
    val currentDailyStreak: Int = 0,
    val bestDailyStreak: Int = 0,
    val lastDailyCompletedDate: String? = null,
    val unlockedAchievements: Set<String> = emptySet(),
    val purchasedArrowThemes: Set<String> = setOf("obsidian_ink", "neon_void", "neon_default"),
    val purchasedBoardThemes: Set<String> = setOf("obsidian_slate", "neon_void", "midnight_navy"),
    val purchasedArrowSkins: Set<String> = setOf("tube"),
    val totalArrowsRemoved: Int = 0,
    val totalPlaytimeSec: Long = 0L,
    val totalHintsUsed: Int = 0,
    val totalNoHintWins: Int = 0,
    val totalPerfectWins: Int = 0,
    // Version 2.0 progression fields
    val highScore: Int = 0,
    val totalScore: Long = 0L,
    val bestCombo: Int = 0,
    val specialArrowsTriggered: Int = 0,
    val bossWins: Int = 0,
    val modeClearedCounts: Map<String, Int> = emptyMap(),
    val missionDateKey: String? = null,
    val dailyClearsToday: Int = 0,
    val dailyBestComboToday: Int = 0,
    val dailySpecialsToday: Int = 0,
    val claimedMissionsToday: Set<String> = emptySet(),
    val weeklyKey: String? = null,
    val weeklyClears: Int = 0,
    val weeklyClaimed: Boolean = false,
    // Monochrome Edition: Daily Login & 25-Level Milestones
    val lastLoginClaimDate: String? = null,
    val loginStreakDay: Int = 0,
    val claimedMilestones: Set<Int> = emptySet()
) {
    val completedLevelsCount: Int get() = levelStars.size
    val totalStars: Int get() = levelStars.values.sum()
    val playerLevel: Int get() = ProgressionCalculator.playerLevelForXp(xp)
    val playerRank: PlayerRank get() = RankCatalog.rankForLevel(playerLevel)
    val xpIntoCurrentLevel: Int get() = ProgressionCalculator.xpIntoCurrentLevel(xp)
    val xpForNextLevel: Int get() = ProgressionCalculator.xpRequiredForNextLevel(playerLevel)
    val highestChapter: Int get() = ((unlockedLevel.coerceAtLeast(1) - 1) / 25) + 1
    val bestTimeSec: Int? get() = levelBestTimesSec.values.minOrNull()
    val completionPercent: Int get() = ((completedLevelsCount * 100) / 600).coerceIn(0, 100)

    fun canClaimDailyLogin(todayKey: String): Boolean = lastLoginClaimDate != todayKey

    fun missionProgress(id: String): Int = when (id) {
        "dm_clear_3" -> dailyClearsToday
        "dm_combo_4" -> dailyBestComboToday
        "dm_special_5" -> dailySpecialsToday
        "weekly_clear_20" -> weeklyClears
        else -> 0
    }
}

data class LevelRewardResult(
    val starsEarned: Int,
    val newStarsDelta: Int,
    val coinsEarned: Int,
    val xpEarned: Int,
    val scoreTotal: Int,
    val perfectBonus: Int,
    val noHintBonus: Int,
    val speedBonus: Int,
    val isFirstCompletion: Boolean,
    val isNewBestTime: Boolean,
    val isNewHighScore: Boolean,
    val newlyUnlockedAchievements: List<AchievementDef>
)

data class AchievementDef(
    val id: String,
    val titleEn: String,
    val titleFa: String,
    val titleAr: String,
    val descEn: String,
    val descFa: String,
    val descAr: String,
    val coinReward: Int,
    val targetValue: Int,
    val progressSelector: (PlayerProgress) -> Int
) {
    fun localizedTitle(lang: String): String = when (lang) {
        "fa" -> titleFa
        "ar" -> titleAr
        else -> titleEn
    }

    fun localizedDesc(lang: String): String = when (lang) {
        "fa" -> descFa
        "ar" -> descAr
        else -> descEn
    }
}

object AchievementCatalog {
    val all: List<AchievementDef> = listOf(
        AchievementDef(
            "first_escape", "First Escape", "نخستین فرار", "الهروب الأول",
            "Complete your first level", "نخستین مرحله را کامل کنید", "أكمل مستواك الأول",
            25, 1
        ) { it.completedLevelsCount },
        AchievementDef(
            "ten_levels", "Rising Tactician", "استراتژیست نوظهور", "مخطط صاعد",
            "Complete 10 levels", "۱۰ مرحله را کامل کنید", "أكمل 10 مستويات",
            60, 10
        ) { it.completedLevelsCount },
        AchievementDef(
            "chapter_master", "Void Veteran", "کهنه‌کار خلأ", "محترف الفراغ",
            "Complete 50 levels", "۵۰ مرحله را کامل کنید", "أكمل 50 مستوى",
            180, 50
        ) { it.completedLevelsCount },
        AchievementDef(
            "combo_king", "Overdrive ×5", "کمبوی ۵×", "كومبو ×5",
            "Reach a ×5 combo multiplier", "به ضریب ۵× برسید", "حقق مضاعف ×5",
            65, 5
        ) { it.bestCombo },
        AchievementDef(
            "special_ops", "Neon Engineer", "مهندس نئون", "مهندس النيون",
            "Trigger 25 special arrows", "۲۵ پیکان ویژه فعال کنید", "فعّل 25 سهماً خاصاً",
            90, 25
        ) { it.specialArrowsTriggered },
        AchievementDef(
            "boss_slayer", "Boss Breaker", "شکارچی باس", "قاهر الزعماء",
            "Clear a Boss Arena", "یک مرحله باس را ببرید", "أنهِ ساحة زعيم",
            120, 1
        ) { it.bossWins },
        AchievementDef(
            "arrows_100", "Path Clearer", "بازکننده مسیر", "فاتح المسارات",
            "Remove 100 arrows", "۱۰۰ پیکان را خارج کنید", "أخرج 100 سهم",
            50, 100
        ) { it.totalArrowsRemoved },
        AchievementDef(
            "arrows_500", "Vector Storm", "توفان بردارها", "عاصفة المتجهات",
            "Remove 500 arrows", "۵۰۰ پیکان را خارج کنید", "أخرج 500 سهم",
            150, 500
        ) { it.totalArrowsRemoved },
        AchievementDef(
            "perfect_solver", "Perfect Solver", "حل‌کننده بی‌نقص", "حلال مثالي",
            "Earn 3 stars on 5 levels", "در ۵ مرحله ۳ ستاره بگیرید", "احصل على 3 نجوم في 5 مستويات",
            70, 5
        ) { it.totalPerfectWins },
        AchievementDef(
            "no_hint_master", "Pure Instinct", "شهود خالص", "حدس خالص",
            "Win 15 levels without hints", "۱۵ مرحله بدون راهنما ببرید", "اربح 15 مستوى بدون تلميحات",
            95, 15
        ) { it.totalNoHintWins },
        AchievementDef(
            "daily_starter", "Daily Spark", "جرقه روزانه", "شرارة اليوم",
            "Complete a Daily Challenge", "یک چالش روزانه کامل کنید", "أكمل التحدي اليومي",
            40, 1
        ) { it.completedDailyDates.size },
        AchievementDef(
            "daily_streak_7", "Unstoppable", "توقف‌ناپذیر", "لا يُوقَف",
            "Reach a 7-day daily streak", "۷ روز متوالی چالش را ببرید", "حقق سلسلة 7 أيام متتالية",
            200, 7
        ) { it.bestDailyStreak }
    )
}

object ProgressionCalculator {

    const val HINT_COST_COINS = 15
    const val REVEAL_COST_COINS = 25
    const val DAILY_COMPLETION_BONUS = 50

    fun currentWeekKey(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", year, week)
    }

    fun xpRequiredForNextLevel(level: Int): Int =
        100 + (level - 1).coerceAtLeast(0) * 65

    fun playerLevelForXp(totalXp: Int): Int {
        var remaining = totalXp.coerceAtLeast(0)
        var level = 1
        while (remaining >= xpRequiredForNextLevel(level)) {
            remaining -= xpRequiredForNextLevel(level)
            level++
        }
        return level
    }

    fun xpIntoCurrentLevel(totalXp: Int): Int {
        var remaining = totalXp.coerceAtLeast(0)
        var level = 1
        while (remaining >= xpRequiredForNextLevel(level)) {
            remaining -= xpRequiredForNextLevel(level)
            level++
        }
        return remaining
    }

    fun calculateStars(invalidAttempts: Int, hintsUsed: Int): Int = when {
        invalidAttempts == 0 && hintsUsed == 0 -> 3
        invalidAttempts <= 2 && hintsUsed <= 1 -> 2
        else -> 1
    }

    private fun refreshPeriodCounters(current: PlayerProgress, todayKey: String, weekKey: String): PlayerProgress {
        var p = current
        if (p.missionDateKey != todayKey) {
            p = p.copy(
                missionDateKey = todayKey,
                dailyClearsToday = 0,
                dailyBestComboToday = 0,
                dailySpecialsToday = 0,
                claimedMissionsToday = emptySet()
            )
        }
        if (p.weeklyKey != weekKey) {
            p = p.copy(
                weeklyKey = weekKey,
                weeklyClears = 0,
                weeklyClaimed = false
            )
        }
        return p
    }

    fun evaluateLevelCompletion(
        current: PlayerProgress,
        levelNumber: Int,
        difficulty: Difficulty,
        arrowsCleared: Int,
        elapsedSec: Int,
        movesTaken: Int,
        invalidAttempts: Int,
        hintsUsed: Int,
        boardScore: Int = arrowsCleared * 50,
        maxCombo: Int = 1,
        specialsTriggered: Int = 0,
        gameMode: GameMode = GameMode.CLASSIC,
        todayKey: String = com.example.arrowescape.game.generator.ChapterCatalog.todayDateKey(),
        weekKey: String = currentWeekKey()
    ): Pair<PlayerProgress, LevelRewardResult> {
        val refreshed = refreshPeriodCounters(current, todayKey, weekKey)
        val stars = calculateStars(invalidAttempts, hintsUsed)
        val isClassic = gameMode == GameMode.CLASSIC
        val previousStars = if (isClassic) refreshed.levelStars[levelNumber] else null
        val isFirstCompletion = if (isClassic) previousStars == null else true
        val newStarsDelta = if (isClassic) (stars - (previousStars ?: 0)).coerceAtLeast(0) else 0

        // Score bonuses
        val perfectBonus = if (stars == 3) 200 else 0
        val noHintBonus = if (hintsUsed == 0) 120 else 0
        val speedBonus = ((90 - elapsedSec).coerceAtLeast(0) * 3)
        val modeBonusMult = if (gameMode == GameMode.BOSS) 1.5f else 1.0f
        val scoreTotal = ((boardScore + perfectBonus + noHintBonus + speedBonus) * modeBonusMult).toInt()
        val isNewHighScore = scoreTotal > refreshed.highScore

        // Anti-farming coin guard on Classic campaign levels
        val modeExtraCoins = when (gameMode) {
            GameMode.BOSS -> 45
            GameMode.CHAIN_REACTION, GameMode.PERFECT_ESCAPE -> 25
            GameMode.TIME_ATTACK, GameMode.MOVE_LIMIT -> 18
            else -> 0
        }
        val baseCoins = if (isFirstCompletion) difficulty.baseCoinReward + modeExtraCoins else 0
        val starBonusCoins = if (isClassic) newStarsDelta * 6 else 0
        val xpEarned = if (isFirstCompletion) difficulty.baseXpReward + stars * 12 + modeExtraCoins else newStarsDelta * 10

        val prevBestTime = if (isClassic) refreshed.levelBestTimesSec[levelNumber] else null
        val isNewBestTime = isClassic && (prevBestTime == null || elapsedSec < prevBestTime)
        val updatedBestMoves = if (isClassic && ((refreshed.levelBestMoves[levelNumber] ?: Int.MAX_VALUE) > movesTaken)) {
            refreshed.levelBestMoves + (levelNumber to movesTaken)
        } else refreshed.levelBestMoves

        val prevModeCount = refreshed.modeClearedCounts[gameMode.name] ?: 0

        var updated = refreshed.copy(
            coins = refreshed.coins + baseCoins + starBonusCoins,
            xp = refreshed.xp + xpEarned,
            unlockedLevel = if (isClassic) maxOf(refreshed.unlockedLevel, (levelNumber + 1).coerceAtMost(600)) else refreshed.unlockedLevel,
            levelStars = if (isClassic) refreshed.levelStars + (levelNumber to maxOf(stars, previousStars ?: 0)) else refreshed.levelStars,
            levelBestTimesSec = if (isNewBestTime) refreshed.levelBestTimesSec + (levelNumber to elapsedSec.coerceAtLeast(1)) else refreshed.levelBestTimesSec,
            levelBestMoves = updatedBestMoves,
            totalArrowsRemoved = refreshed.totalArrowsRemoved + arrowsCleared,
            totalPlaytimeSec = refreshed.totalPlaytimeSec + elapsedSec.coerceAtLeast(1),
            totalNoHintWins = refreshed.totalNoHintWins + if (isFirstCompletion && hintsUsed == 0) 1 else 0,
            totalPerfectWins = refreshed.totalPerfectWins + if (isClassic && stars == 3 && (previousStars ?: 0) < 3) 1 else 0,
            highScore = maxOf(refreshed.highScore, scoreTotal),
            totalScore = refreshed.totalScore + scoreTotal,
            bestCombo = maxOf(refreshed.bestCombo, maxCombo),
            specialArrowsTriggered = refreshed.specialArrowsTriggered + specialsTriggered,
            bossWins = refreshed.bossWins + if (gameMode == GameMode.BOSS) 1 else 0,
            modeClearedCounts = refreshed.modeClearedCounts + (gameMode.name to prevModeCount + 1),
            dailyClearsToday = refreshed.dailyClearsToday + 1,
            dailyBestComboToday = maxOf(refreshed.dailyBestComboToday, maxCombo),
            dailySpecialsToday = refreshed.dailySpecialsToday + specialsTriggered,
            weeklyClears = refreshed.weeklyClears + 1
        )

        val newlyUnlocked = AchievementCatalog.all.filter { ach ->
            ach.id !in updated.unlockedAchievements && ach.progressSelector(updated) >= ach.targetValue
        }
        val achCoins = newlyUnlocked.sumOf { it.coinReward }
        if (newlyUnlocked.isNotEmpty()) {
            updated = updated.copy(
                coins = updated.coins + achCoins,
                unlockedAchievements = updated.unlockedAchievements + newlyUnlocked.map { it.id }
            )
        }

        return updated to LevelRewardResult(
            starsEarned = stars,
            newStarsDelta = newStarsDelta,
            coinsEarned = baseCoins + starBonusCoins + achCoins,
            xpEarned = xpEarned,
            scoreTotal = scoreTotal,
            perfectBonus = perfectBonus,
            noHintBonus = noHintBonus,
            speedBonus = speedBonus,
            isFirstCompletion = isFirstCompletion,
            isNewBestTime = isNewBestTime,
            isNewHighScore = isNewHighScore,
            newlyUnlockedAchievements = newlyUnlocked
        )
    }

    fun evaluateDailyCompletion(
        current: PlayerProgress,
        dateKey: String,
        difficulty: Difficulty,
        arrowsCleared: Int,
        elapsedSec: Int,
        invalidAttempts: Int,
        hintsUsed: Int,
        boardScore: Int = arrowsCleared * 60,
        maxCombo: Int = 1,
        specialsTriggered: Int = 0
    ): Pair<PlayerProgress, LevelRewardResult> {
        val refreshed = refreshPeriodCounters(current, dateKey, currentWeekKey())
        val stars = calculateStars(invalidAttempts, hintsUsed)
        val isFirstCompletion = dateKey !in refreshed.completedDailyDates

        val (newStreak, newBestStreak) = if (isFirstCompletion) {
            val streak = if (isYesterday(refreshed.lastDailyCompletedDate, dateKey)) {
                refreshed.currentDailyStreak + 1
            } else 1
            streak to maxOf(refreshed.bestDailyStreak, streak)
        } else {
            refreshed.currentDailyStreak to refreshed.bestDailyStreak
        }

        val perfectBonus = if (stars == 3) 220 else 0
        val noHintBonus = if (hintsUsed == 0) 140 else 0
        val speedBonus = ((100 - elapsedSec).coerceAtLeast(0) * 3)
        val scoreTotal = boardScore + perfectBonus + noHintBonus + speedBonus

        val streakBonus = if (isFirstCompletion) minOf(newStreak * 6, 42) else 0
        val coinsEarned = if (isFirstCompletion) DAILY_COMPLETION_BONUS + difficulty.baseCoinReward + streakBonus else 0
        val xpEarned = if (isFirstCompletion) difficulty.baseXpReward + 55 else 0

        var updated = refreshed.copy(
            coins = refreshed.coins + coinsEarned,
            xp = refreshed.xp + xpEarned,
            completedDailyDates = refreshed.completedDailyDates + dateKey,
            currentDailyStreak = newStreak,
            bestDailyStreak = newBestStreak,
            lastDailyCompletedDate = if (isFirstCompletion) dateKey else refreshed.lastDailyCompletedDate,
            totalArrowsRemoved = refreshed.totalArrowsRemoved + arrowsCleared,
            totalPlaytimeSec = refreshed.totalPlaytimeSec + elapsedSec.coerceAtLeast(1),
            highScore = maxOf(refreshed.highScore, scoreTotal),
            totalScore = refreshed.totalScore + scoreTotal,
            bestCombo = maxOf(refreshed.bestCombo, maxCombo),
            specialArrowsTriggered = refreshed.specialArrowsTriggered + specialsTriggered,
            dailyClearsToday = refreshed.dailyClearsToday + 1,
            dailyBestComboToday = maxOf(refreshed.dailyBestComboToday, maxCombo),
            dailySpecialsToday = refreshed.dailySpecialsToday + specialsTriggered,
            weeklyClears = refreshed.weeklyClears + 1
        )

        val newlyUnlocked = AchievementCatalog.all.filter { ach ->
            ach.id !in updated.unlockedAchievements && ach.progressSelector(updated) >= ach.targetValue
        }
        val achCoins = newlyUnlocked.sumOf { it.coinReward }
        if (newlyUnlocked.isNotEmpty()) {
            updated = updated.copy(
                coins = updated.coins + achCoins,
                unlockedAchievements = updated.unlockedAchievements + newlyUnlocked.map { it.id }
            )
        }

        return updated to LevelRewardResult(
            starsEarned = stars,
            newStarsDelta = if (isFirstCompletion) stars else 0,
            coinsEarned = coinsEarned + achCoins,
            xpEarned = xpEarned,
            scoreTotal = scoreTotal,
            perfectBonus = perfectBonus,
            noHintBonus = noHintBonus,
            speedBonus = speedBonus,
            isFirstCompletion = isFirstCompletion,
            isNewBestTime = isFirstCompletion,
            isNewHighScore = scoreTotal > refreshed.highScore,
            newlyUnlockedAchievements = newlyUnlocked
        )
    }

    internal fun isYesterday(previousDateKey: String?, todayDateKey: String): Boolean {
        if (previousDateKey.isNullOrBlank()) return false
        val prevParts = previousDateKey.split("-")
        val todayParts = todayDateKey.split("-")
        if (prevParts.size != 3 || todayParts.size != 3) return false
        return try {
            val prevCal = Calendar.getInstance().apply {
                set(prevParts[0].toInt(), prevParts[1].toInt() - 1, prevParts[2].toInt(), 12, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val todayCal = Calendar.getInstance().apply {
                set(todayParts[0].toInt(), todayParts[1].toInt() - 1, todayParts[2].toInt(), 12, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            ((todayCal.timeInMillis - prevCal.timeInMillis) / 86_400_000L) == 1L
        } catch (_: Exception) {
            false
        }
    }

    fun evaluateDailyLoginClaim(
        current: PlayerProgress,
        todayKey: String = com.example.arrowescape.game.generator.ChapterCatalog.todayDateKey()
    ): Pair<PlayerProgress, DailyLoginReward>? {
        if (current.lastLoginClaimDate == todayKey) return null
        val nextDay = if (isYesterday(current.lastLoginClaimDate, todayKey)) {
            (current.loginStreakDay % 7) + 1
        } else {
            1
        }
        val reward = DailyLoginCatalog.rewardForStreakDay(nextDay)
        val updated = current.copy(
            coins = current.coins + reward.coins,
            xp = current.xp + reward.xp,
            lastLoginClaimDate = todayKey,
            loginStreakDay = nextDay
        )
        return updated to reward
    }

    fun evaluateMilestoneClaim(
        current: PlayerProgress,
        levelTarget: Int
    ): Pair<PlayerProgress, MilestoneDef>? {
        val def = MilestoneCatalog.all.find { it.levelTarget == levelTarget } ?: return null
        if (levelTarget in current.claimedMilestones || current.completedLevelsCount < levelTarget) return null
        val updated = current.copy(
            coins = current.coins + def.coinReward,
            xp = current.xp + def.xpReward,
            claimedMilestones = current.claimedMilestones + levelTarget
        )
        return updated to def
    }

    fun formatDuration(totalSeconds: Long): String {
        val hours = totalSeconds / 3600L
        val mins = (totalSeconds % 3600L) / 60L
        val secs = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%dh %02dm", hours, mins)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }
}
