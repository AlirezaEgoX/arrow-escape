package com.example.arrowescape.presentation.gameplay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.arrowescape.core.LocalAppStrings
import com.example.arrowescape.core.ShareCardGenerator
import com.example.arrowescape.domain.LevelRewardResult
import com.example.arrowescape.domain.ProgressionCalculator
import com.example.arrowescape.game.model.ChallengeMode
import com.example.arrowescape.game.model.GameMode
import com.example.arrowescape.monetization.CosmeticsCatalog
import com.example.arrowescape.presentation.BoardFeedbackEvent
import com.example.arrowescape.presentation.GameViewModel
import com.example.ui.theme.ElectricOrange
import com.example.ui.theme.GoldStar
import com.example.ui.theme.HotPink
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.WarningCoral
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GameplayScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val ui by viewModel.gameplay.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val arrowTheme = CosmeticsCatalog.arrowTheme(settings.selectedArrowThemeId)
    val boardTheme = CosmeticsCatalog.boardTheme(settings.selectedBoardThemeId)
    val arrowSkin = CosmeticsCatalog.arrowSkin(settings.selectedArrowSkinId)

    DisposableEffect(Unit) {
        viewModel.setGameplayAudioMode(true)
        onDispose {
            viewModel.setGameplayAudioMode(false)
            viewModel.leaveGameplay()
        }
    }

    LaunchedEffect(viewModel.events) {
        viewModel.events.collect { ev ->
            if (ev is BoardFeedbackEvent.ToastNotEnoughCoins) {
                snackbarHostState.showSnackbar(strings.notEnoughCoins)
            }
        }
    }

    BackHandler {
        when {
            ui.isCompleted || ui.showOutOfMoves || ui.showTimeExpired || ui.stageTransitionLabel != null -> onBack()
            ui.isPaused -> viewModel.setPaused(false)
            else -> viewModel.setPaused(true)
        }
    }

    val bgBrush = if (settings.darkMode) {
        Brush.verticalGradient(listOf(boardTheme.bgTop, boardTheme.bgBottom, boardTheme.bgTop))
    } else {
        Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), MaterialTheme.colorScheme.background))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // --- TOP NEON HUD ---
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            viewModel.soundEngine.playButtonClick()
                            onBack()
                        },
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f), CircleShape)
                            .testTag("gameplay_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.mainMenu)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val spec = ui.levelSpec
                        val headerText = when {
                            spec == null -> strings.appTitle
                            spec.isDaily -> strings.dailyChallenge
                            spec.gameMode == GameMode.BOSS -> "${strings.modeBoss} #${spec.modeLevelIndex.coerceAtLeast(1)}"
                            spec.gameMode != GameMode.CLASSIC -> "${strings.modeTitle(spec.gameMode)} #${spec.modeLevelIndex.coerceAtLeast(1)}"
                            else -> "${strings.level} ${spec.globalLevelNumber}"
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${strings.score}: ${ui.boardState?.currentScore ?: 0}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val timeDisplay = ui.timeRemainingSeconds?.let {
                                ProgressionCalculator.formatDuration(it.toLong())
                            } ?: ProgressionCalculator.formatDuration(ui.elapsedSeconds.toLong())
                            val urgentTime = (ui.timeRemainingSeconds ?: 99) <= 10
                            Text(
                                text = timeDisplay,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = if (urgentTime) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (urgentTime) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val diff = ui.levelSpec?.difficulty
                            if (diff != null) {
                                Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = strings.difficultyLabel(diff).uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = if (strings.isRtl) 0.sp else 1.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.MonetizationOn,
                                    contentDescription = strings.coins,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = progress.coins.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                viewModel.soundEngine.playButtonClick()
                                viewModel.setPaused(true)
                            },
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.78f), CircleShape)
                                .testTag("gameplay_pause_button")
                        ) {
                            Icon(Icons.Rounded.Pause, contentDescription = strings.pause)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // --- STATUS STRIP (Combo, Move Limit, Remaining Arrows) ---
                val board = ui.boardState
                if (board != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val remMoves = board.remainingMoves
                        if (remMoves != null) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (remMoves <= 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.border(
                                    1.dp,
                                    if (remMoves <= 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    RoundedCornerShape(50)
                                )
                            ) {
                                Text(
                                    text = "${strings.movesLeft}: $remMoves",
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = if (remMoves <= 2) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        if (board.totalStages > 1) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                            ) {
                                Text(
                                    text = "${strings.stageLabel} ${board.stageIndex}/${board.totalStages}",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        ) {
                            Text(
                                text = "${board.arrows.size} ↗  ·  ${strings.moves}: ${board.movesTaken}",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = board.comboCount >= 2) {
                            Row {
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(Icons.Rounded.Bolt, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = "×${board.comboCount.coerceAtMost(8)}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Inline tutorial pill introducing a new special arrow / obstacle mechanic!
                val tipText = when {
                    ui.activeMechanicTip != null -> strings.mechanicTip(ui.activeMechanicTip!!)
                    ui.activeSpecialTipText == "moving_obstacle" -> strings.tipMovingObstacle
                    ui.activeSpecialTipText == "hidden_arrow" -> strings.tipHidden
                    else -> null
                }
                AnimatedVisibility(visible = tipText != null && !ui.isCompleted) {
                    if (tipText != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 560.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                .clickable { viewModel.dismissMechanicTip() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = tipText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // --- MAIN PUZZLE BOARD ---
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 660.dp)
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (ui.isLoading || board == null) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    } else {
                        PuzzleBoardCanvas(
                            boardState = board,
                            arrowTheme = arrowTheme,
                            boardTheme = boardTheme,
                            skinStyle = arrowSkin.style,
                            isDarkMode = settings.darkMode,
                            hintArrowId = ui.hintArrowId,
                            revealArrowId = ui.revealArrowId,
                            events = viewModel.events,
                            onArrowTapped = viewModel::onArrowTapped,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // --- BOTTOM POWER-UP BAR ---
                val monoPrimary = MaterialTheme.colorScheme.onSurface
                val tools = buildList {
                    add(ToolAction("tool_undo", strings.undo, null, Icons.AutoMirrored.Rounded.Undo, ui.canUndo && !ui.isCompleted, monoPrimary, viewModel::undo))
                    add(ToolAction("tool_hint", strings.hint, ProgressionCalculator.HINT_COST_COINS, Icons.Rounded.Lightbulb, !ui.isCompleted && (board?.arrows?.isNotEmpty() == true), monoPrimary, viewModel::useHint))
                    add(ToolAction("tool_reveal", strings.reveal, ProgressionCalculator.REVEAL_COST_COINS, Icons.Rounded.Visibility, !ui.isCompleted && (board?.arrows?.isNotEmpty() == true), monoPrimary, viewModel::useReveal))
                    if (ui.canShuffle) {
                        add(ToolAction("tool_shuffle", strings.shuffle, null, Icons.Rounded.Shuffle, true, monoPrimary, viewModel::useShuffle))
                    } else {
                        add(ToolAction("tool_restart", strings.restart, null, Icons.Rounded.Refresh, !ui.isCompleted, monoPrimary, viewModel::restartCurrentLevel))
                    }
                }
                val orderedTools = if (settings.leftHandedControls) tools.asReversed() else tools

                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .border(1.dp, boardTheme.ambientAccent.copy(alpha = 0.28f), RoundedCornerShape(26.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (tool in orderedTools) PowerUpButton(tool, Modifier.weight(1f))
                    }
                }
            }
        }

        // --- PAUSE OVERLAY ---
        AnimatedVisibility(visible = ui.isPaused && !ui.isCompleted, enter = fadeIn(tween(180)), exit = fadeOut(tween(150))) {
            PauseOverlay(
                onResume = { viewModel.soundEngine.playButtonClick(); viewModel.setPaused(false) },
                onRestart = viewModel::restartCurrentLevel,
                onSettings = { viewModel.soundEngine.playButtonClick(); onOpenSettings() },
                onMainMenu = { viewModel.soundEngine.playButtonClick(); onBack() }
            )
        }

        // --- OUT OF MOVES / TIME EXPIRED ---
        AnimatedVisibility(visible = (ui.showOutOfMoves || ui.showTimeExpired) && !ui.isCompleted, enter = fadeIn(tween(190)), exit = fadeOut(tween(150))) {
            FailureOverlay(
                title = if (ui.showTimeExpired) strings.timesUp else strings.outOfMoves,
                desc = if (ui.showTimeExpired) strings.timesUpDesc else strings.outOfMovesDesc,
                showUndo = ui.showOutOfMoves && ui.canUndo,
                onUndo = viewModel::undo,
                onRetry = viewModel::restartCurrentLevel,
                onMainMenu = onBack
            )
        }

        // --- MULTI-STAGE TRANSITION BANNER ---
        AnimatedVisibility(
            visible = ui.stageTransitionLabel != null && !ui.isCompleted,
            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.92f),
            exit = fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 36.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = strings.stageClearedBanner,
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = if (strings.isRtl) 0.sp else 2.5.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${strings.stageLabel} ${ui.stageTransitionLabel}",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // --- VICTORY CELEBRATION ---
        val reward = ui.rewardResult
        AnimatedVisibility(
            visible = reward != null,
            enter = fadeIn(tween(240)) + scaleIn(initialScale = 0.88f, animationSpec = spring(dampingRatio = 0.72f)),
            exit = fadeOut(tween(160))
        ) {
            if (reward != null && ui.levelSpec != null) {
                val spec = ui.levelSpec!!
                val baseTitle = when {
                    spec.gameMode == GameMode.BOSS -> strings.bossComplete
                    spec.isDaily -> strings.dailyComplete
                    else -> strings.levelComplete
                }
                val personalizedTitle = if (settings.playerName.isNotBlank()) {
                    "$baseTitle · ${settings.playerName.uppercase()}"
                } else baseTitle
                val isCampaignFinale = !spec.isDaily &&
                    spec.gameMode == GameMode.CLASSIC &&
                    spec.globalLevelNumber >= com.example.arrowescape.game.generator.ChapterCatalog.TOTAL_LEVELS
                LevelCompletedOverlay(
                    isBoss = spec.gameMode == GameMode.BOSS,
                    isDaily = spec.isDaily,
                    isFinale = isCampaignFinale,
                    title = personalizedTitle,
                    levelLabel = when {
                        spec.isDaily -> spec.dailyDateKey ?: strings.dailyChallenge
                        spec.gameMode != GameMode.CLASSIC -> "${strings.modeTitle(spec.gameMode)} #${spec.modeLevelIndex}"
                        else -> "${strings.level} ${spec.globalLevelNumber}"
                    },
                    reward = reward,
                    timeSec = ui.elapsedSeconds,
                    movesTaken = ui.boardState?.movesTaken ?: 0,
                    onStarPop = { viewModel.soundEngine.playStarPop(it) },
                    onNext = {
                        viewModel.soundEngine.playButtonClick()
                        if (isCampaignFinale) viewModel.restartCurrentLevel() else viewModel.nextLevel()
                    },
                    onReplay = viewModel::restartCurrentLevel,
                    onShare = {
                        ShareCardGenerator.shareLevelResult(
                            context = context,
                            title = strings.appTitle,
                            subtitle = if (spec.isDaily) "Daily ${spec.dailyDateKey}" else "Level ${spec.globalLevelNumber}",
                            stars = reward.starsEarned,
                            moves = ui.boardState?.movesTaken ?: 0,
                            timeSec = ui.elapsedSeconds,
                            badgeLabel = "SCORE ${reward.scoreTotal}"
                        )
                    }
                )
            }
        }
    }
}

private data class ToolAction(
    val tag: String,
    val label: String,
    val cost: Int?,
    val icon: ImageVector,
    val enabled: Boolean,
    val accent: Color,
    val onClick: () -> Unit
)

@Composable
private fun PowerUpButton(action: ToolAction, modifier: Modifier = Modifier) {
    val alpha = if (action.enabled) 1f else 0.34f
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = action.enabled, onClick = action.onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(action.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(action.accent.copy(alpha = if (action.enabled) 0.14f else 0.05f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(action.icon, contentDescription = action.label, tint = action.accent.copy(alpha = alpha), modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(action.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha), maxLines = 1)
        if (action.cost != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha), modifier = Modifier.size(10.dp))
                Text(action.cost.toString(), style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily, fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha))
            }
        }
    }
}

@Composable
private fun PauseOverlay(onResume: () -> Unit, onRestart: () -> Unit, onSettings: () -> Unit, onMainMenu: () -> Unit) {
    val strings = LocalAppStrings.current
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)).clickable { onResume() },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(24.dp).widthIn(max = 360.dp).fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(30.dp))
                .clickable(enabled = false) {}
        ) {
            Column(modifier = Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(strings.pause, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                Button(onClick = onResume, modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pause_resume_button"), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text(strings.resume)
                }
                OutlinedButton(onClick = onRestart, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_restart_button"), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.width(8.dp)); Text(strings.restart)
                }
                OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_settings_button"), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.Settings, null); Spacer(Modifier.width(8.dp)); Text(strings.settings)
                }
                OutlinedButton(onClick = onMainMenu, modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_menu_button"), shape = RoundedCornerShape(16.dp)) {
                    Text(strings.mainMenu)
                }
            }
        }
    }
}

@Composable
private fun FailureOverlay(
    title: String,
    desc: String,
    showUndo: Boolean,
    onUndo: () -> Unit,
    onRetry: () -> Unit,
    onMainMenu: () -> Unit
) {
    val strings = LocalAppStrings.current
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(24.dp).widthIn(max = 360.dp).fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(30.dp))
        ) {
            Column(modifier = Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.Refresh, null); Spacer(Modifier.width(8.dp)); Text(strings.retry)
                }
                if (showUndo) {
                    OutlinedButton(onClick = onUndo, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, null); Spacer(Modifier.width(8.dp)); Text(strings.undo)
                    }
                }
                OutlinedButton(onClick = onMainMenu, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(16.dp)) {
                    Text(strings.mainMenu)
                }
            }
        }
    }
}

@Composable
private fun LevelCompletedOverlay(
    isBoss: Boolean,
    isDaily: Boolean,
    isFinale: Boolean,
    title: String,
    levelLabel: String,
    reward: LevelRewardResult,
    timeSec: Int,
    movesTaken: Int,
    onStarPop: (Int) -> Unit,
    onNext: () -> Unit,
    onReplay: () -> Unit,
    onShare: () -> Unit
) {
    val strings = LocalAppStrings.current
    val burstProgress = remember { Animatable(0f) }
    val starScales = remember { List(3) { Animatable(0f) } }

    LaunchedEffect(Unit) {
        launch { burstProgress.animateTo(1f, tween(1150, easing = FastOutSlowInEasing)) }
        for (i in 0 until reward.starsEarned.coerceIn(1, 3)) {
            delay(170)
            onStarPop(i + 1)
            launch { starScales[i].animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium)) }
        }
    }

    val burstDots = remember {
        val rng = Random(77)
        List(38) {
            Triple(
                rng.nextFloat() * (Math.PI * 2).toFloat(),
                0.26f + rng.nextFloat() * 0.7f,
                listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFD9D9D9),
                    Color(0xFFB3B3B3),
                    Color(0xFF8C8C8C),
                    Color(0xFFEAEAEA)
                )[rng.nextInt(5)]
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.74f)), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.42f
            val maxR = size.minDimension * 0.58f
            val p = burstProgress.value
            val alpha = (1f - (p - 0.35f).coerceAtLeast(0f) / 0.65f).coerceIn(0f, 1f)
            for ((angle, distFrac, color) in burstDots) {
                val r = p * maxR * distFrac
                drawCircle(color.copy(alpha = alpha * 0.9f), 6.dp.toPx() * (1f - p * 0.4f), Offset(cx + cos(angle) * r, cy + sin(angle) * r))
            }
        }

        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(24.dp).widthIn(max = 390.dp).fillMaxWidth()
                .border(
                    1.5.dp,
                    MaterialTheme.colorScheme.primary,
                    RoundedCornerShape(32.dp)
                )
        ) {
            Column(modifier = Modifier.padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isBoss) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 2.2.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(levelLabel, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onSurface)

                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    for (i in 0 until 3) {
                        val earned = i < reward.starsEarned
                        val scale = if (earned) starScales[i].value.coerceAtLeast(0.05f) else 1f
                        Icon(
                            Icons.Rounded.Star,
                            contentDescription = null,
                            tint = if (earned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(if (i == 1) 54.dp else 44.dp).scale(scale)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                // Score hero badge
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (reward.isNewHighScore) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 4.dp)
                            ) {
                                Text(
                                    text = "★ NEW ${strings.highScore.uppercase()}",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                        Text(
                            text = "${reward.scoreTotal}",
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${strings.bonusPerfect}: +${reward.perfectBonus} · ${strings.bonusNoHint}: +${reward.noHintBonus} · ${strings.bonusSpeed}: +${reward.speedBonus}",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    VictoryStatTile(Icons.Rounded.Timer, strings.timeTaken, ProgressionCalculator.formatDuration(timeSec.toLong()), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    VictoryStatTile(Icons.Rounded.AutoAwesome, strings.moves, movesTaken.toString(), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                    VictoryStatTile(Icons.Rounded.MonetizationOn, strings.coins, if (reward.coinsEarned > 0) "+${reward.coinsEarned}" else "0", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                }

                if (reward.newlyUnlockedAchievements.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(strings.newAchievement, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            Text(reward.newlyUnlockedAchievements.joinToString(" · ") { it.localizedTitle(strings.languageCode) }, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onNext,
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("victory_next_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    val primaryCta = when {
                        isFinale -> strings.replay
                        isDaily -> strings.continueGame
                        else -> strings.nextLevel
                    }
                    Text(primaryCta, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        if (isFinale) Icons.Rounded.Refresh else Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onReplay, modifier = Modifier.weight(1f).height(48.dp).testTag("victory_replay_button"), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text(strings.replay)
                    }
                    OutlinedButton(onClick = onShare, modifier = Modifier.weight(1f).height(48.dp).testTag("victory_share_button"), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text(strings.share)
                    }
                }
            }
        }
    }
}

@Composable
private fun VictoryStatTile(icon: ImageVector, label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f), modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.height(3.dp))
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
