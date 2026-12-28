package com.example.arrowescape.game.generator

import com.example.arrowescape.game.model.ArrowType
import com.example.arrowescape.game.model.ChallengeMode
import com.example.arrowescape.game.model.ChapterSpec
import com.example.arrowescape.game.model.Difficulty
import com.example.arrowescape.game.model.GameMode
import com.example.arrowescape.game.model.LevelSpec
import java.util.Calendar
import java.util.Locale

/**
 * STING GAMES 600-level campaign catalog (24 chapters × 25 levels).
 * Implements the 9-tier difficulty progression:
 * - 1–10:    TUTORIAL
 * - 11–30:   NORMAL
 * - 31–60:   CHALLENGING
 * - 61–100:  HARD
 * - 101–200: VERY_HARD
 * - 201–300: EXPERT
 * - 301–400: EXTREME
 * - 401–500: MASTER
 * - 501–600: INSANE
 */
object ChapterCatalog {

    const val TOTAL_CHAPTERS = 24
    const val LEVELS_PER_CHAPTER = 25
    const val TOTAL_LEVELS = TOTAL_CHAPTERS * LEVELS_PER_CHAPTER // 600

    private val chapterMeta = listOf(
        Triple("Origin", "آغاز", "البداية") to Triple("Tutorials & normal warm-up", "آموزش و شروع عادی", "التدريب والبداية العادية"),
        Triple("First Cut", "برش نخست", "القطع الأول") to Triple("Normal to challenging", "عادی تا چالش‌برانگیز", "عادي إلى مليء بالتحدي"),
        Triple("Crossfire", "تقاطع", "تقاطع") to Triple("Challenging dependency lanes", "مسیرهای وابسته چالش‌برانگیز", "مسارات تبعية متشابكة"),
        Triple("Keystone", "کلید‌سنگ", "حجر المفتاح") to Triple("Hard locks & moving shutters", "قفل‌های سخت و موانع متحرک", "أقفال صعبة وحواجز متحركة"),
        Triple("Veiled Grid", "شبکه پنهان", "الشبكة المخفية") to Triple("Very hard hidden sequences", "پیکان‌های پنهان بسیار سخت", "تسلسلات مخفية صعبة جداً"),
        Triple("Mirror Wall", "دیوار آینه", "جدار المرآة") to Triple("Barriers & dual layers", "موانع شبح و دولایه", "حواجز الشبح والطبقة المزدوجة"),
        Triple("Pivot Trap", "تله محور", "فخ المحور") to Triple("Turntables & timing rails", "محورها و ریل‌های زمان‌بندی", "الأقراص الدوارة والسكك المتحركة"),
        Triple("Blast Logic", "منطق انفجار", "منطق التفجير") to Triple("Strategic chain detonations", "انفجارهای زنجیره‌ای استراتژیک", "تفجيرات متسلسلة استراتيجية"),
        Triple("Expert I", "حرفه‌ای ۱", "خبير ١") to Triple("Deep interlocking knots", "گره‌های عمیق به‌هم‌پیوسته", "عُقد عميقة متشابكة"),
        Triple("Expert II", "حرفه‌ای ۲", "خبير ٢") to Triple("Dense veiled corridors", "راهروهای متراکم پنهان", "ممرات مخفية كثيفة"),
        Triple("Expert III", "حرفه‌ای ۳", "خبير ٣") to Triple("Dual rails & locks", "ریل‌های دوگانه و قفل‌ها", "سكك مزدوجة وأقفال"),
        Triple("Expert IV", "حرفه‌ای ۴", "خبير ٤") to Triple("No-decoy deduction", "استدلال دقیق بدون فریب", "استنتاج دقيق بلا تشتيت"),
        Triple("Extreme I", "فوق‌سخت ۱", "فائق الصعوبة ١") to Triple("Extreme blocker depth", "عمق مسدودسازی فوق‌سخت", "عمق حجب فائق"),
        Triple("Extreme II", "فوق‌سخت ۲", "فائق الصعوبة ٢") to Triple("Tight multi-stage runs", "مراحل چندبخشی فشرده", "جولات متعددة المراحل"),
        Triple("Extreme III", "فوق‌سخت ۳", "فائق الصعوبة ٣") to Triple("Layered timing puzzles", "معماهای زمان‌بندی لایه‌ای", "ألغاز توقيت متعددة الطبقات"),
        Triple("Extreme IV", "فوق‌سخت ۴", "فائق الصعوبة ٤") to Triple("Minimal free exits", "خروجی‌های آزاد حداقل", "مخارج حرة محدودة"),
        Triple("Master I", "استاد ۱", "أستاذ ١") to Triple("Master precision planning", "برنامه‌ریزی دقیق استادی", "تخطيط دقيق بمستوى الأستاذ"),
        Triple("Master II", "استاد ۲", "أستاذ ٢") to Triple("Combined special threats", "ترکیب تهدیدهای ویژه", "تركيب التحديات الخاصة"),
        Triple("Master III", "استاد ۳", "أستاذ ٣") to Triple("Zero-error sequences", "ترتیب‌های بدون خطا", "تسلسلات بلا أخطاء"),
        Triple("Master IV", "استاد ۴", "أستاذ ٤") to Triple("Grandmaster architecture", "معماری استاد بزرگ", "هندسة الأستاذ الكبير"),
        Triple("Insane I", "جنون‌آمیز ۱", "جنوني ١") to Triple("Insane multi-wave boards", "تخته‌های موج‌دار جنون‌آمیز", "لوحات متعددة الموجات"),
        Triple("Insane II", "جنون‌آمیز ۲", "جنوني ٢") to Triple("Abyssal dependency trees", "درخت‌های وابستگی بی‌رحم", "أشجار تبعية معقدة للغاية"),
        Triple("Insane III", "جنون‌آمیز ۳", "جنوني ٣") to Triple("Relentless shutter mazes", "هزارتوهای بی‌امان ریل متحرک", "متاهات الحواجز المتحركة"),
        Triple("Eclipse", "کسوف", "الكسوف") to Triple("The 600th monolith finale", "فینال ششصدمین مونولیت", "نهائي المونوليث الـ 600")
    )

    /**
     * Exact 9-tier difficulty mapping requested for campaign levels 1..600.
     */
    fun difficultyForLevel(globalLevelNumber: Int): Difficulty = when {
        globalLevelNumber <= 10 -> Difficulty.TUTORIAL
        globalLevelNumber <= 30 -> Difficulty.NORMAL
        globalLevelNumber <= 60 -> Difficulty.CHALLENGING
        globalLevelNumber <= 100 -> Difficulty.HARD
        globalLevelNumber <= 200 -> Difficulty.VERY_HARD
        globalLevelNumber <= 300 -> Difficulty.EXPERT
        globalLevelNumber <= 400 -> Difficulty.EXTREME
        globalLevelNumber <= 500 -> Difficulty.MASTER
        else -> Difficulty.INSANE
    }

    val chapters: List<ChapterSpec> = chapterMeta.mapIndexed { idx, (titles, subs) ->
        val endLevel = (idx + 1) * LEVELS_PER_CHAPTER
        val difficulty = difficultyForLevel(endLevel)
        // Strictly monochrome luminance ramp (light silver -> stark pure white)
        val shade = when (idx % 4) {
            0 -> 0xFFFFFFFFL
            1 -> 0xFFD9D9D9L
            2 -> 0xFFF2F2F2L
            else -> 0xFFB8B8B8L
        }
        val shadeSecondary = if (idx % 2 == 0) 0xFFA3A3A3L else 0xFFE5E5E5L
        ChapterSpec(
            index = idx,
            code = toRoman(idx + 1),
            titleEn = titles.first,
            titleFa = titles.second,
            titleAr = titles.third,
            subtitleEn = subs.first,
            subtitleFa = subs.second,
            subtitleAr = subs.third,
            difficulty = difficulty,
            levelCount = LEVELS_PER_CHAPTER,
            accentHex = shade,
            secondaryAccentHex = shadeSecondary,
            unlockStarsRequired = 0
        )
    }

    private fun toRoman(n: Int): String {
        val pairs = listOf(10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")
        var rem = n
        val sb = StringBuilder()
        for ((v, sym) in pairs) {
            while (rem >= v) {
                sb.append(sym)
                rem -= v
            }
        }
        return sb.toString()
    }

    fun chapterForLevel(globalLevelNumber: Int): ChapterSpec {
        val clamped = globalLevelNumber.coerceIn(1, TOTAL_LEVELS)
        return chapters[(clamped - 1) / LEVELS_PER_CHAPTER]
    }

    fun levelSpec(globalLevelNumber: Int): LevelSpec {
        val number = globalLevelNumber.coerceIn(1, TOTAL_LEVELS)
        val chapterIndex = (number - 1) / LEVELS_PER_CHAPTER
        val levelInChapter = ((number - 1) % LEVELS_PER_CHAPTER) + 1
        val difficulty = difficultyForLevel(number)

        val (rows, cols, baseArrows, maxLen, bendChance) = when (difficulty) {
            Difficulty.TUTORIAL -> Quint(
                if (number <= 5) 6 else 7,
                6,
                (11 + number).coerceAtMost(21),
                3,
                0.44f
            )
            Difficulty.NORMAL -> Quint(
                if (number <= 20) 7 else 8,
                7,
                18 + ((number - 10) * 8) / 20,
                3,
                0.50f
            )
            Difficulty.CHALLENGING -> Quint(
                8,
                if (number <= 45) 7 else 8,
                24 + ((number - 30) * 8) / 30,
                3,
                0.55f
            )
            Difficulty.HARD -> Quint(
                if (number <= 80) 8 else 9,
                8,
                30 + ((number - 60) * 8) / 40,
                4,
                0.58f
            )
            Difficulty.VERY_HARD -> Quint(
                9,
                if (number <= 150) 8 else 9,
                36 + ((number - 100) * 9) / 100,
                4,
                0.62f
            )
            Difficulty.EXPERT -> Quint(
                if (number <= 250) 9 else 10,
                9,
                42 + ((number - 200) * 10) / 100,
                4,
                0.64f
            )
            Difficulty.EXTREME -> Quint(
                10,
                if (number <= 350) 9 else 10,
                48 + ((number - 300) * 12) / 100,
                4,
                0.66f
            )
            Difficulty.MASTER -> Quint(
                if (number <= 450) 10 else 11,
                10,
                54 + ((number - 400) * 12) / 100,
                4,
                0.68f
            )
            Difficulty.INSANE -> Quint(
                11,
                if (number <= 550) 10 else 11,
                62 + ((number - 500) * 14) / 100,
                4,
                0.70f
            )
        }

        val isMilestoneBoss = number >= 10 && (number == 10 || number % 25 == 0)
        val stageCount = when {
            number == 600 -> 3
            number >= 50 && number % 25 == 0 -> 2
            number >= 300 && number % 20 == 0 -> 2
            else -> 1
        }

        val challengeMode = when {
            number >= 15 && levelInChapter % 6 == 0 -> ChallengeMode.LIMITED_MOVES
            number >= 12 && levelInChapter % 11 == 0 -> ChallengeMode.SHUFFLE_ALLOWED
            else -> ChallengeMode.STANDARD
        }

        val moveBuffer = when {
            challengeMode != ChallengeMode.LIMITED_MOVES -> 0
            difficulty.ordinal >= Difficulty.MASTER.ordinal -> 1
            difficulty.ordinal >= Difficulty.VERY_HARD.ordinal -> 1
            difficulty.ordinal >= Difficulty.HARD.ordinal -> 2
            else -> 2
        }

        val featured = when (number) {
            5 -> ArrowType.KEY
            6 -> ArrowType.DOUBLE
            7 -> ArrowType.GHOST
            8 -> ArrowType.ROTATING
            9 -> ArrowType.BOMB
            else -> null
        }

        val deterministicSeed = (chapterIndex + 1L) * 1_000_033L + levelInChapter * 7_919L + number * 97L + 501L

        return LevelSpec(
            globalLevelNumber = number,
            chapterIndex = chapterIndex,
            levelInChapter = levelInChapter,
            rows = rows,
            cols = cols,
            targetArrows = baseArrows,
            maxArrowLength = maxLen,
            bendChance = bendChance,
            difficulty = difficulty,
            seed = deterministicSeed,
            challengeMode = challengeMode,
            gameMode = if (isMilestoneBoss) GameMode.BOSS else GameMode.CLASSIC,
            moveBuffer = moveBuffer,
            featuredMechanic = featured,
            stageCount = stageCount
        )
    }

    fun modeSpec(mode: GameMode, stageNumber: Int = 1): LevelSpec {
        val stage = stageNumber.coerceAtLeast(1)
        val baseSeed = mode.ordinal * 88_237L + stage * 11_927L + 302_600L
        return when (mode) {
            GameMode.CLASSIC -> levelSpec(stage)
            GameMode.MOVE_LIMIT -> LevelSpec(
                globalLevelNumber = stage,
                chapterIndex = 1,
                levelInChapter = stage,
                rows = (8 + stage / 3).coerceAtMost(10),
                cols = (8 + stage / 6).coerceAtMost(9),
                targetArrows = (26 + stage * 2).coerceAtMost(46),
                maxArrowLength = 3,
                bendChance = 0.56f,
                difficulty = when {
                    stage < 3 -> Difficulty.CHALLENGING
                    stage < 6 -> Difficulty.HARD
                    else -> Difficulty.VERY_HARD
                },
                seed = baseSeed,
                challengeMode = ChallengeMode.LIMITED_MOVES,
                gameMode = GameMode.MOVE_LIMIT,
                moveBuffer = if (stage <= 3) 2 else 1,
                modeLevelIndex = stage
            )
            GameMode.TIME_ATTACK -> LevelSpec(
                globalLevelNumber = stage,
                chapterIndex = 3,
                levelInChapter = stage,
                rows = 8,
                cols = 8,
                targetArrows = (26 + stage * 2).coerceAtMost(42),
                maxArrowLength = 3,
                bendChance = 0.54f,
                difficulty = if (stage < 4) Difficulty.CHALLENGING else Difficulty.HARD,
                seed = baseSeed,
                gameMode = GameMode.TIME_ATTACK,
                timeLimitSeconds = (75 - stage * 2).coerceAtLeast(42),
                modeLevelIndex = stage,
                featuredMechanic = ArrowType.TIMER
            )
            GameMode.PERFECT_ESCAPE -> LevelSpec(
                globalLevelNumber = stage,
                chapterIndex = 4,
                levelInChapter = stage,
                rows = 8,
                cols = 8,
                targetArrows = (24 + stage * 2).coerceAtMost(40),
                maxArrowLength = 3,
                bendChance = 0.58f,
                difficulty = if (stage < 4) Difficulty.HARD else Difficulty.EXPERT,
                seed = baseSeed,
                challengeMode = ChallengeMode.LIMITED_MOVES,
                gameMode = GameMode.PERFECT_ESCAPE,
                moveBuffer = 0,
                modeLevelIndex = stage
            )
            GameMode.CHAIN_REACTION -> LevelSpec(
                globalLevelNumber = stage,
                chapterIndex = 5,
                levelInChapter = stage,
                rows = 9,
                cols = 8,
                targetArrows = (30 + stage * 2).coerceAtMost(50),
                maxArrowLength = 3,
                bendChance = 0.56f,
                difficulty = if (stage < 4) Difficulty.HARD else Difficulty.VERY_HARD,
                seed = baseSeed,
                gameMode = GameMode.CHAIN_REACTION,
                modeLevelIndex = stage,
                featuredMechanic = ArrowType.BOMB
            )
            GameMode.BOSS -> LevelSpec(
                globalLevelNumber = stage,
                chapterIndex = 23,
                levelInChapter = stage,
                rows = 10,
                cols = 9,
                targetArrows = (42 + stage * 3).coerceAtMost(62),
                maxArrowLength = 4,
                bendChance = 0.64f,
                difficulty = if (stage < 3) Difficulty.EXTREME else Difficulty.MASTER,
                seed = baseSeed,
                gameMode = GameMode.BOSS,
                timeLimitSeconds = 165,
                modeLevelIndex = stage,
                stageCount = 2
            )
            GameMode.DAILY -> dailySpec(todayDateKey())
        }
    }

    fun dailySpec(dateKey: String = todayDateKey()): LevelSpec {
        val hash = dateKey.fold(1125899906842597L) { acc, ch -> acc * 31L + ch.code }
        val daySeed = if (hash < 0) -hash else hash
        val variant = (daySeed % 3L).toInt()
        val (rows, cols, target, difficulty) = when (variant) {
            0 -> Quad(8, 8, 30, Difficulty.HARD)
            1 -> Quad(9, 8, 36, Difficulty.VERY_HARD)
            else -> Quad(9, 9, 44, Difficulty.EXPERT)
        }
        return LevelSpec(
            globalLevelNumber = 0,
            chapterIndex = 0,
            levelInChapter = 0,
            rows = rows,
            cols = cols,
            targetArrows = target,
            maxArrowLength = 4,
            bendChance = 0.60f,
            difficulty = difficulty,
            seed = daySeed,
            challengeMode = ChallengeMode.SHUFFLE_ALLOWED,
            gameMode = GameMode.DAILY,
            isDaily = true,
            dailyDateKey = dateKey
        )
    }

    fun todayDateKey(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    private data class Quint(val rows: Int, val cols: Int, val arrows: Int, val maxLen: Int, val bendChance: Float)
    private data class Quad(val rows: Int, val cols: Int, val arrows: Int, val difficulty: Difficulty)
}
