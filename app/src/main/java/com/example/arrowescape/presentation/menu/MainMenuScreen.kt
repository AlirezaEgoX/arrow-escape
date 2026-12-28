package com.example.arrowescape.presentation.menu

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.arrowescape.core.LocalAppStrings
import com.example.arrowescape.core.ShareCardGenerator
import com.example.arrowescape.domain.DailyLoginCatalog
import com.example.arrowescape.domain.ProgressionCalculator
import com.example.arrowescape.game.generator.ChapterCatalog
import com.example.arrowescape.monetization.CosmeticsCatalog
import com.example.arrowescape.presentation.GameViewModel
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun MainMenuScreen(
    viewModel: GameViewModel,
    onPlay: () -> Unit,
    onContinue: () -> Unit,
    onOpenModes: () -> Unit,
    onOpenDaily: () -> Unit,
    onOpenLevels: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val ui by viewModel.gameplay.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val boardTheme = CosmeticsCatalog.boardTheme(settings.selectedBoardThemeId)
    val todayKey = remember { ChapterCatalog.todayDateKey() }
    val dailyDone = todayKey in progress.completedDailyDates
    val canClaimLogin = progress.canClaimDailyLogin(todayKey)
    val nextLoginDay = remember(progress.lastLoginClaimDate, progress.loginStreakDay, todayKey) {
        if (ProgressionCalculator.isYesterday(progress.lastLoginClaimDate, todayKey)) {
            (progress.loginStreakDay % 7) + 1
        } else 1
    }
    val nextLoginReward = remember(nextLoginDay) { DailyLoginCatalog.rewardForStreakDay(nextLoginDay) }

    val xpFrac = (progress.xpIntoCurrentLevel.toFloat() / progress.xpForNextLevel.coerceAtLeast(1)).coerceIn(0f, 1f)
    val rank = progress.playerRank
    val primaryColor = MaterialTheme.colorScheme.primary
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary

    val inf = rememberInfiniteTransition(label = "menu_hero")
    val pulseScale by inf.animateFloat(
        1f, 1.022f,
        infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "play_pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (settings.darkMode) {
                    Brush.verticalGradient(listOf(boardTheme.bgTop, boardTheme.bgBottom, boardTheme.bgTop))
                } else {
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.background,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            MaterialTheme.colorScheme.background
                        )
                    )
                }
            )
    ) {
        MonochromeMenuBackdrop(accent = boardTheme.ambientAccent, isDark = settings.darkMode)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // --- TOP PROFILE & RANK BAR ---
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(50))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(primaryColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = progress.playerLevel.toString(),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = onPrimaryColor
                            )
                        }
                        Column {
                            Text(
                                text = rank.localizedTitle(strings.languageCode),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            LinearProgressIndicator(
                                progress = { xpFrac },
                                modifier = Modifier.width(68.dp).height(4.dp).clip(RoundedCornerShape(50)),
                                color = primaryColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                        modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(50))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Rounded.MonetizationOn,
                                contentDescription = strings.coins,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = progress.coins.toString(),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                    IconButton(
                        onClick = { viewModel.soundEngine.playButtonClick(); onOpenSettings() },
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f), CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), CircleShape)
                            .testTag("menu_settings_button")
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = strings.settings)
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // --- PURE MONOCHROME LOGO ---
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .border(2.dp, primaryColor.copy(alpha = 0.85f), RoundedCornerShape(26.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_arrow_logo),
                        contentDescription = strings.appTitle,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = strings.appTitle,
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = if (strings.isRtl) 0.sp else 3.5.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(50))
                ) {
                    Text(
                        text = "${strings.appTagline}  ·  ${strings.editionBadge}",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = if (strings.isRtl) 0.sp else 1.8.sp
                    )
                }
                if (settings.playerName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${strings.welcomeBackPrefix} ${settings.playerName}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("menu_player_greeting")
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.Star, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(16.dp))
                        Text("${progress.totalStars}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily))
                    }
                    Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${progress.completedLevelsCount}/${ChapterCatalog.TOTAL_LEVELS} (${progress.completionPercent}%)",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "${strings.highScore} ${progress.highScore}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // --- PRIMARY ACTIONS ---
            Column(
                modifier = Modifier.fillMaxWidth().widthIn(max = 500.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { viewModel.soundEngine.playButtonClick(); onPlay() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(66.dp)
                        .scale(pulseScale)
                        .testTag("menu_play_button"),
                    shape = RoundedCornerShape(22.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryColor,
                        contentColor = onPrimaryColor
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${strings.play}  ·  ${strings.level} ${progress.unlockedLevel}",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (ui.canResumeSavedSession) {
                        OutlinedButton(
                            onClick = { viewModel.soundEngine.playButtonClick(); onContinue() },
                            modifier = Modifier.weight(1f).height(50.dp).testTag("menu_continue_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(strings.continueGame, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { viewModel.soundEngine.playButtonClick(); onOpenModes() }
                            .testTag("menu_modes_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.SportsEsports, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.gameModes, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                // Daily Login Reward Claim Banner (visible when unclaimed today)
                AnimatedVisibility(visible = canClaimLogin) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = primaryColor,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { viewModel.claimDailyLoginReward() }
                            .testTag("menu_daily_login_banner")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.CardGiftcard, null, tint = onPrimaryColor, modifier = Modifier.size(24.dp))
                                Column {
                                    Text(
                                        "${strings.dailyLoginTitle} · ${strings.dayLabel} $nextLoginDay",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = onPrimaryColor
                                    )
                                    Text(
                                        "+${nextLoginReward.coins} ${strings.coins}  ·  +${nextLoginReward.xp} XP",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        color = onPrimaryColor.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = onPrimaryColor
                            ) {
                                Text(
                                    strings.claim,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = primaryColor
                                )
                            }
                        }
                    }
                }

                // Daily Challenge monochrome card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                        .clip(RoundedCornerShape(22.dp))
                        .clickable { viewModel.soundEngine.playButtonClick(); onOpenDaily() }
                        .testTag("menu_daily_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.CalendarToday, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                            }
                            Column {
                                Text(strings.dailyChallenge, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (dailyDone) strings.dailyAlreadyDone else todayKey,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (progress.currentDailyStreak > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(Icons.Rounded.LocalFireDepartment, null, tint = MaterialTheme.colorScheme.onBackground, modifier = Modifier.size(18.dp))
                                Text(
                                    "${progress.currentDailyStreak}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                // Quick Navigation Tiles
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuTile(
                        Icons.Rounded.GridView,
                        strings.chapters,
                        "${ChapterCatalog.TOTAL_LEVELS} ${strings.level}",
                        "menu_levels_tile",
                        { viewModel.soundEngine.playButtonClick(); onOpenLevels() },
                        Modifier.weight(1f)
                    )
                    MenuTile(
                        Icons.Rounded.BarChart,
                        strings.statistics,
                        "${progress.bestCombo}× ${strings.combo}",
                        "menu_stats_tile",
                        { viewModel.soundEngine.playButtonClick(); onOpenStats() },
                        Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MenuTile(
                        Icons.Rounded.Palette,
                        strings.themes,
                        "${CosmeticsCatalog.boardThemes.size} Designs",
                        "menu_themes_tile",
                        { viewModel.soundEngine.playButtonClick(); onOpenThemes() },
                        Modifier.weight(1f)
                    )
                    MenuTile(
                        Icons.Rounded.Share,
                        strings.inviteFriends,
                        "${progress.completedLevelsCount} ${strings.completed}",
                        "menu_invite_tile",
                        {
                            viewModel.soundEngine.playButtonClick()
                            ShareCardGenerator.inviteFriends(context, strings.appTitle, progress.completedLevelsCount)
                        },
                        Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = strings.byStudio,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    letterSpacing = if (strings.isRtl) 0.sp else 2.2.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
            )
            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun MenuTile(
    icon: ImageVector,
    label: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        modifier = modifier
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
            }
            Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun MonochromeMenuBackdrop(accent: Color, isDark: Boolean) {
    val inf = rememberInfiniteTransition(label = "mono_bg")
    val drift by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(15000, easing = LinearEasing), RepeatMode.Restart), label = "drift")
    Canvas(modifier = Modifier.fillMaxSize()) {
        val alpha = if (isDark) 0.10f else 0.05f
        val lineCol = if (isDark) accent else Color(0xFF1A1A1A)
        val step = 52.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(lineCol.copy(alpha = alpha * 0.35f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            x += step
        }
        var y = (drift * step) % step
        while (y < size.height) {
            drawLine(lineCol.copy(alpha = alpha * 0.30f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            y += step
        }

        val arrows = listOf(
            Triple(Offset(size.width * 0.12f, size.height * (1.05f - drift)), Color(0xFFFFFFFF), 68.dp.toPx()),
            Triple(Offset(size.width * 0.86f, size.height * ((1.28f - drift) % 1f)), Color(0xFFB3B3B3), 56.dp.toPx()),
            Triple(Offset(size.width * 0.56f, size.height * ((0.7f - drift + 1f) % 1f)), Color(0xFF8C8C8C), 50.dp.toPx())
        )
        for ((pos, col, len) in arrows) {
            val drawCol = if (isDark) col else Color(0xFF141414)
            val body = Path().apply { moveTo(pos.x, pos.y + len); lineTo(pos.x, pos.y) }
            drawPath(body, drawCol.copy(alpha = alpha), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
            val head = Path().apply {
                moveTo(pos.x - 14.dp.toPx(), pos.y + 16.dp.toPx())
                lineTo(pos.x, pos.y)
                lineTo(pos.x + 14.dp.toPx(), pos.y + 16.dp.toPx())
            }
            drawPath(head, drawCol.copy(alpha = alpha), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
