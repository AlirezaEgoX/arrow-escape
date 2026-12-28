package com.example.arrowescape.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.arrowescape.domain.PlayerProgress
import com.example.arrowescape.game.model.ArrowPiece
import com.example.arrowescape.game.model.ArrowType
import com.example.arrowescape.game.model.BoardState
import com.example.arrowescape.game.model.ChallengeMode
import com.example.arrowescape.game.model.Direction
import com.example.arrowescape.game.model.GameMode
import com.example.arrowescape.game.model.GridPoint
import com.example.arrowescape.game.model.MovingObstacle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.arrowEscapeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "arrow_escape_store"
)

data class AppSettings(
    val musicVolume: Float = 0.35f,
    val sfxVolume: Float = 0.80f,
    val vibrationEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val leftHandedControls: Boolean = false,
    val darkMode: Boolean = true,
    val languageCode: String = "en",
    val selectedArrowThemeId: String = "obsidian_ink",
    val selectedBoardThemeId: String = "obsidian_slate",
    val selectedArrowSkinId: String = "tube",
    val playerName: String = "",
    val hasCompletedNameOnboarding: Boolean = false
)

data class SavedGameSession(
    val isDaily: Boolean,
    val levelNumber: Int,
    val dailyDateKey: String?,
    val elapsedSeconds: Int,
    val boardState: BoardState,
    val gameMode: GameMode = boardState.gameMode,
    val modeStage: Int = 1
)

class GamePreferencesRepository(private val context: Context) {

    private object Keys {
        val MUSIC_VOLUME = floatPreferencesKey("music_volume")
        val SFX_VOLUME = floatPreferencesKey("sfx_volume")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val LEFT_HANDED = booleanPreferencesKey("left_handed_controls")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val LANGUAGE = stringPreferencesKey("language_code")
        val ARROW_THEME = stringPreferencesKey("arrow_theme_id")
        val BOARD_THEME = stringPreferencesKey("board_theme_id")
        val ARROW_SKIN = stringPreferencesKey("arrow_skin_id")
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_name_onboarding")
        val PROGRESS_JSON = stringPreferencesKey("progress_json")
        val ACTIVE_SESSION_JSON = stringPreferencesKey("active_session_json")
    }

    val settingsFlow: Flow<AppSettings> = context.arrowEscapeDataStore.data.map { prefs ->
        AppSettings(
            musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.35f,
            sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.80f,
            vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            leftHandedControls = prefs[Keys.LEFT_HANDED] ?: false,
            darkMode = prefs[Keys.DARK_MODE] ?: true,
            languageCode = prefs[Keys.LANGUAGE] ?: "en",
            selectedArrowThemeId = prefs[Keys.ARROW_THEME] ?: "obsidian_ink",
            selectedBoardThemeId = prefs[Keys.BOARD_THEME] ?: "obsidian_slate",
            selectedArrowSkinId = prefs[Keys.ARROW_SKIN] ?: "tube",
            playerName = prefs[Keys.PLAYER_NAME] ?: "",
            hasCompletedNameOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false
        )
    }

    val progressFlow: Flow<PlayerProgress> = context.arrowEscapeDataStore.data.map { prefs ->
        val raw = prefs[Keys.PROGRESS_JSON]
        if (raw.isNullOrBlank()) PlayerProgress() else decodeProgress(raw)
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.arrowEscapeDataStore.edit { prefs ->
            val current = AppSettings(
                musicVolume = prefs[Keys.MUSIC_VOLUME] ?: 0.35f,
                sfxVolume = prefs[Keys.SFX_VOLUME] ?: 0.80f,
                vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
                leftHandedControls = prefs[Keys.LEFT_HANDED] ?: false,
                darkMode = prefs[Keys.DARK_MODE] ?: true,
                languageCode = prefs[Keys.LANGUAGE] ?: "en",
                selectedArrowThemeId = prefs[Keys.ARROW_THEME] ?: "obsidian_ink",
                selectedBoardThemeId = prefs[Keys.BOARD_THEME] ?: "obsidian_slate",
                selectedArrowSkinId = prefs[Keys.ARROW_SKIN] ?: "tube",
                playerName = prefs[Keys.PLAYER_NAME] ?: "",
                hasCompletedNameOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false
            )
            val updated = transform(current)
            prefs[Keys.MUSIC_VOLUME] = updated.musicVolume.coerceIn(0f, 1f)
            prefs[Keys.SFX_VOLUME] = updated.sfxVolume.coerceIn(0f, 1f)
            prefs[Keys.VIBRATION] = updated.vibrationEnabled
            prefs[Keys.HAPTICS] = updated.hapticsEnabled
            prefs[Keys.LEFT_HANDED] = updated.leftHandedControls
            prefs[Keys.DARK_MODE] = updated.darkMode
            prefs[Keys.LANGUAGE] = updated.languageCode
            prefs[Keys.ARROW_THEME] = updated.selectedArrowThemeId
            prefs[Keys.BOARD_THEME] = updated.selectedBoardThemeId
            prefs[Keys.ARROW_SKIN] = updated.selectedArrowSkinId
            prefs[Keys.PLAYER_NAME] = updated.playerName.trim().take(24)
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = updated.hasCompletedNameOnboarding
        }
    }

    suspend fun updateProgress(transform: (PlayerProgress) -> PlayerProgress): PlayerProgress {
        var result = PlayerProgress()
        context.arrowEscapeDataStore.edit { prefs ->
            val raw = prefs[Keys.PROGRESS_JSON]
            val current = if (raw.isNullOrBlank()) PlayerProgress() else decodeProgress(raw)
            result = transform(current)
            prefs[Keys.PROGRESS_JSON] = encodeProgress(result)
        }
        return result
    }

    suspend fun saveActiveSession(session: SavedGameSession?) {
        context.arrowEscapeDataStore.edit { prefs ->
            if (session == null) prefs.remove(Keys.ACTIVE_SESSION_JSON)
            else prefs[Keys.ACTIVE_SESSION_JSON] = encodeSession(session)
        }
    }

    suspend fun loadActiveSession(): SavedGameSession? {
        val raw = context.arrowEscapeDataStore.data.first()[Keys.ACTIVE_SESSION_JSON]
        if (raw.isNullOrBlank()) return null
        return decodeSession(raw)
    }

    suspend fun resetAllProgress() {
        context.arrowEscapeDataStore.edit { prefs ->
            prefs[Keys.PROGRESS_JSON] = encodeProgress(PlayerProgress())
            prefs.remove(Keys.ACTIVE_SESSION_JSON)
            prefs[Keys.ARROW_THEME] = "obsidian_ink"
            prefs[Keys.BOARD_THEME] = "obsidian_slate"
            prefs[Keys.ARROW_SKIN] = "tube"
        }
    }

    companion object {
        fun encodeProgress(p: PlayerProgress): String {
            val root = JSONObject()
            root.put("coins", p.coins)
            root.put("xp", p.xp)
            root.put("unlockedLevel", p.unlockedLevel)
            root.put("levelStars", intMapToJson(p.levelStars))
            root.put("levelBestTimesSec", intMapToJson(p.levelBestTimesSec))
            root.put("levelBestMoves", intMapToJson(p.levelBestMoves))
            root.put("completedDailyDates", JSONArray(p.completedDailyDates.toList()))
            root.put("currentDailyStreak", p.currentDailyStreak)
            root.put("bestDailyStreak", p.bestDailyStreak)
            if (p.lastDailyCompletedDate != null) root.put("lastDailyCompletedDate", p.lastDailyCompletedDate)
            root.put("unlockedAchievements", JSONArray(p.unlockedAchievements.toList()))
            root.put("purchasedArrowThemes", JSONArray(p.purchasedArrowThemes.toList()))
            root.put("purchasedBoardThemes", JSONArray(p.purchasedBoardThemes.toList()))
            root.put("purchasedArrowSkins", JSONArray(p.purchasedArrowSkins.toList()))
            root.put("totalArrowsRemoved", p.totalArrowsRemoved)
            root.put("totalPlaytimeSec", p.totalPlaytimeSec)
            root.put("totalHintsUsed", p.totalHintsUsed)
            root.put("totalNoHintWins", p.totalNoHintWins)
            root.put("totalPerfectWins", p.totalPerfectWins)
            // v2 fields
            root.put("highScore", p.highScore)
            root.put("totalScore", p.totalScore)
            root.put("bestCombo", p.bestCombo)
            root.put("specialArrowsTriggered", p.specialArrowsTriggered)
            root.put("bossWins", p.bossWins)
            root.put("modeClearedCounts", stringIntMapToJson(p.modeClearedCounts))
            if (p.missionDateKey != null) root.put("missionDateKey", p.missionDateKey)
            root.put("dailyClearsToday", p.dailyClearsToday)
            root.put("dailyBestComboToday", p.dailyBestComboToday)
            root.put("dailySpecialsToday", p.dailySpecialsToday)
            root.put("claimedMissionsToday", JSONArray(p.claimedMissionsToday.toList()))
            if (p.weeklyKey != null) root.put("weeklyKey", p.weeklyKey)
            root.put("weeklyClears", p.weeklyClears)
            root.put("weeklyClaimed", p.weeklyClaimed)
            // Monochrome Edition fields (Daily Login & 25-level Milestones)
            if (p.lastLoginClaimDate != null) root.put("lastLoginClaimDate", p.lastLoginClaimDate)
            root.put("loginStreakDay", p.loginStreakDay)
            root.put("claimedMilestones", JSONArray(p.claimedMilestones.toList()))
            return root.toString()
        }

        fun decodeProgress(json: String): PlayerProgress = try {
            val root = JSONObject(json)
            val arrowRaw = jsonArrayToSet(root.optJSONArray("purchasedArrowThemes"))
            val arrowSet = arrowRaw.mapTo(mutableSetOf()) { com.example.arrowescape.monetization.CosmeticsCatalog.arrowTheme(it).id }
            arrowSet.add("obsidian_ink")
            val boardRaw = jsonArrayToSet(root.optJSONArray("purchasedBoardThemes"))
            val boardSet = boardRaw.mapTo(mutableSetOf()) { com.example.arrowescape.monetization.CosmeticsCatalog.boardTheme(it).id }
            boardSet.add("obsidian_slate")
            val skinSet = jsonArrayToSet(root.optJSONArray("purchasedArrowSkins")).toMutableSet()
            skinSet.add("tube")

            val milestonesArr = root.optJSONArray("claimedMilestones")
            val milestones = mutableSetOf<Int>()
            if (milestonesArr != null) {
                for (i in 0 until milestonesArr.length()) {
                    milestones.add(milestonesArr.optInt(i))
                }
            }

            PlayerProgress(
                coins = root.optInt("coins", 80),
                xp = root.optInt("xp", 0),
                unlockedLevel = root.optInt("unlockedLevel", 1).coerceIn(1, 600),
                levelStars = jsonToIntMap(root.optJSONObject("levelStars")),
                levelBestTimesSec = jsonToIntMap(root.optJSONObject("levelBestTimesSec")),
                levelBestMoves = jsonToIntMap(root.optJSONObject("levelBestMoves")),
                completedDailyDates = jsonArrayToSet(root.optJSONArray("completedDailyDates")),
                currentDailyStreak = root.optInt("currentDailyStreak", 0),
                bestDailyStreak = root.optInt("bestDailyStreak", 0),
                lastDailyCompletedDate = root.optString("lastDailyCompletedDate").ifBlank { null },
                unlockedAchievements = jsonArrayToSet(root.optJSONArray("unlockedAchievements")),
                purchasedArrowThemes = arrowSet,
                purchasedBoardThemes = boardSet,
                purchasedArrowSkins = skinSet,
                totalArrowsRemoved = root.optInt("totalArrowsRemoved", 0),
                totalPlaytimeSec = root.optLong("totalPlaytimeSec", 0L),
                totalHintsUsed = root.optInt("totalHintsUsed", 0),
                totalNoHintWins = root.optInt("totalNoHintWins", 0),
                totalPerfectWins = root.optInt("totalPerfectWins", 0),
                highScore = root.optInt("highScore", 0),
                totalScore = root.optLong("totalScore", 0L),
                bestCombo = root.optInt("bestCombo", 0),
                specialArrowsTriggered = root.optInt("specialArrowsTriggered", 0),
                bossWins = root.optInt("bossWins", 0),
                modeClearedCounts = jsonToStringIntMap(root.optJSONObject("modeClearedCounts")),
                missionDateKey = root.optString("missionDateKey").ifBlank { null },
                dailyClearsToday = root.optInt("dailyClearsToday", 0),
                dailyBestComboToday = root.optInt("dailyBestComboToday", 0),
                dailySpecialsToday = root.optInt("dailySpecialsToday", 0),
                claimedMissionsToday = jsonArrayToSet(root.optJSONArray("claimedMissionsToday")),
                weeklyKey = root.optString("weeklyKey").ifBlank { null },
                weeklyClears = root.optInt("weeklyClears", 0),
                weeklyClaimed = root.optBoolean("weeklyClaimed", false),
                lastLoginClaimDate = root.optString("lastLoginClaimDate").ifBlank { null },
                loginStreakDay = root.optInt("loginStreakDay", 0),
                claimedMilestones = milestones
            )
        } catch (_: Exception) {
            PlayerProgress()
        }

        fun encodeSession(session: SavedGameSession): String {
            val root = JSONObject()
            root.put("isDaily", session.isDaily)
            root.put("levelNumber", session.levelNumber)
            if (session.dailyDateKey != null) root.put("dailyDateKey", session.dailyDateKey)
            root.put("elapsedSeconds", session.elapsedSeconds)
            root.put("gameMode", session.gameMode.name)
            root.put("modeStage", session.modeStage)

            val b = session.boardState
            val boardObj = JSONObject()
            boardObj.put("rows", b.rows)
            boardObj.put("cols", b.cols)
            boardObj.put("movesTaken", b.movesTaken)
            boardObj.put("invalidAttempts", b.invalidAttempts)
            boardObj.put("hintsUsed", b.hintsUsed)
            if (b.movesLimit != null) boardObj.put("movesLimit", b.movesLimit)
            if (b.timeLimitSeconds != null) boardObj.put("timeLimitSeconds", b.timeLimitSeconds)
            boardObj.put("challengeMode", b.challengeMode.name)
            boardObj.put("gameMode", b.gameMode.name)
            boardObj.put("optimalMoves", b.optimalMoves)
            boardObj.put("currentScore", b.currentScore)
            boardObj.put("comboCount", b.comboCount)
            boardObj.put("maxComboAchieved", b.maxComboAchieved)
            boardObj.put("specialTriggeredCount", b.specialTriggeredCount)
            boardObj.put("bonusSecondsEarned", b.bonusSecondsEarned)
            boardObj.put("disabledCells", pointsToJson(b.disabledCells))
            boardObj.put("barrierCells", pointsToJson(b.barrierCells))
            boardObj.put("difficultyRating", b.difficultyRating)
            boardObj.put("stageIndex", b.stageIndex)
            boardObj.put("totalStages", b.totalStages)

            val obstaclesArr = JSONArray()
            for (obs in b.movingObstacles) {
                val o = JSONObject()
                o.put("id", obs.id)
                o.put("currentIndex", obs.currentIndex)
                o.put("directionSign", obs.directionSign)
                o.put("track", pointsToJson(obs.track))
                obstaclesArr.put(o)
            }
            boardObj.put("movingObstacles", obstaclesArr)

            val arrowsArr = JSONArray()
            for (a in b.arrows) {
                val obj = JSONObject()
                obj.put("id", a.id)
                obj.put("direction", a.direction.name)
                obj.put("colorVariant", a.colorVariant)
                obj.put("isPriority", a.isPriority)
                obj.put("type", a.type.name)
                obj.put("lockGroup", a.lockGroup)
                obj.put("isLocked", a.isLocked)
                obj.put("chargesRemaining", a.chargesRemaining)
                obj.put("isHidden", a.isHidden)
                obj.put("path", pointsToJson(a.path))
                arrowsArr.put(obj)
            }
            boardObj.put("arrows", arrowsArr)
            root.put("board", boardObj)
            return root.toString()
        }

        fun decodeSession(json: String): SavedGameSession? = try {
            val root = JSONObject(json)
            val boardObj = root.getJSONObject("board")
            val arrowsArr = boardObj.getJSONArray("arrows")
            val arrows = mutableListOf<ArrowPiece>()
            for (i in 0 until arrowsArr.length()) {
                val obj = arrowsArr.getJSONObject(i)
                arrows.add(
                    ArrowPiece(
                        id = obj.getInt("id"),
                        path = jsonToPoints(obj.getJSONArray("path")),
                        direction = Direction.valueOf(obj.getString("direction")),
                        colorVariant = obj.optInt("colorVariant", 0),
                        isPriority = obj.optBoolean("isPriority", false),
                        type = ArrowType.valueOf(obj.optString("type", ArrowType.NORMAL.name)),
                        lockGroup = obj.optInt("lockGroup", 0),
                        isLocked = obj.optBoolean("isLocked", false),
                        chargesRemaining = obj.optInt("chargesRemaining", 1),
                        isHidden = obj.optBoolean("isHidden", false)
                    )
                )
            }
            val obsArr = boardObj.optJSONArray("movingObstacles")
            val obstacles = mutableListOf<MovingObstacle>()
            if (obsArr != null) {
                for (i in 0 until obsArr.length()) {
                    val o = obsArr.getJSONObject(i)
                    val track = jsonToPoints(o.optJSONArray("track"))
                    if (track.isNotEmpty()) {
                        obstacles.add(
                            MovingObstacle(
                                id = o.getInt("id"),
                                track = track,
                                currentIndex = o.optInt("currentIndex", 0).coerceIn(0, track.lastIndex),
                                directionSign = if (o.optInt("directionSign", 1) < 0) -1 else 1
                            )
                        )
                    }
                }
            }
            val board = BoardState(
                rows = boardObj.getInt("rows"),
                cols = boardObj.getInt("cols"),
                arrows = arrows,
                movesTaken = boardObj.optInt("movesTaken", 0),
                invalidAttempts = boardObj.optInt("invalidAttempts", 0),
                hintsUsed = boardObj.optInt("hintsUsed", 0),
                movesLimit = if (boardObj.has("movesLimit")) boardObj.getInt("movesLimit") else null,
                timeLimitSeconds = if (boardObj.has("timeLimitSeconds")) boardObj.getInt("timeLimitSeconds") else null,
                challengeMode = ChallengeMode.valueOf(boardObj.optString("challengeMode", ChallengeMode.STANDARD.name)),
                gameMode = GameMode.valueOf(boardObj.optString("gameMode", GameMode.CLASSIC.name)),
                disabledCells = jsonToPoints(boardObj.optJSONArray("disabledCells")).toSet(),
                barrierCells = jsonToPoints(boardObj.optJSONArray("barrierCells")).toSet(),
                movingObstacles = obstacles,
                optimalMoves = boardObj.optInt("optimalMoves", 0),
                currentScore = boardObj.optInt("currentScore", 0),
                comboCount = boardObj.optInt("comboCount", 0),
                maxComboAchieved = boardObj.optInt("maxComboAchieved", 0),
                specialTriggeredCount = boardObj.optInt("specialTriggeredCount", 0),
                bonusSecondsEarned = boardObj.optInt("bonusSecondsEarned", 0),
                difficultyRating = boardObj.optInt("difficultyRating", 1),
                stageIndex = boardObj.optInt("stageIndex", 1),
                totalStages = boardObj.optInt("totalStages", 1)
            )
            SavedGameSession(
                isDaily = root.optBoolean("isDaily", false),
                levelNumber = root.optInt("levelNumber", 1),
                dailyDateKey = root.optString("dailyDateKey").ifBlank { null },
                elapsedSeconds = root.optInt("elapsedSeconds", 0),
                boardState = board,
                gameMode = GameMode.valueOf(root.optString("gameMode", board.gameMode.name)),
                modeStage = root.optInt("modeStage", 1)
            )
        } catch (_: Exception) {
            null
        }

        private fun pointsToJson(points: Collection<GridPoint>): JSONArray {
            val arr = JSONArray()
            for (pt in points) {
                arr.put(JSONObject().put("r", pt.row).put("c", pt.col))
            }
            return arr
        }

        private fun jsonToPoints(arr: JSONArray?): List<GridPoint> {
            if (arr == null) return emptyList()
            val out = mutableListOf<GridPoint>()
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                out.add(GridPoint(p.getInt("r"), p.getInt("c")))
            }
            return out
        }

        private fun intMapToJson(map: Map<Int, Int>): JSONObject =
            JSONObject().apply { map.forEach { (k, v) -> put(k.toString(), v) } }

        private fun stringIntMapToJson(map: Map<String, Int>): JSONObject =
            JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }

        private fun jsonToIntMap(obj: JSONObject?): Map<Int, Int> {
            if (obj == null) return emptyMap()
            val out = mutableMapOf<Int, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                k.toIntOrNull()?.let { out[it] = obj.optInt(k, 0) }
            }
            return out
        }

        private fun jsonToStringIntMap(obj: JSONObject?): Map<String, Int> {
            if (obj == null) return emptyMap()
            val out = mutableMapOf<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                out[k] = obj.optInt(k, 0)
            }
            return out
        }

        private fun jsonArrayToSet(arr: JSONArray?): Set<String> {
            if (arr == null) return emptySet()
            val out = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val v = arr.optString(i)
                if (v.isNotBlank()) out.add(v)
            }
            return out
        }
    }
}
