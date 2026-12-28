package com.example.arrowescape.presentation.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.arrowescape.core.LocalAppStrings
import com.example.arrowescape.core.ShareCardGenerator
import com.example.arrowescape.domain.AchievementCatalog
import com.example.arrowescape.domain.MilestoneCatalog
import com.example.arrowescape.domain.MissionCatalog
import com.example.arrowescape.domain.MissionDef
import com.example.arrowescape.domain.ProgressionCalculator
import com.example.arrowescape.game.generator.ChapterCatalog
import com.example.arrowescape.presentation.GameViewModel
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun StatisticsScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val rank = progress.playerRank
    val xpFrac = (progress.xpIntoCurrentLevel.toFloat() /
        progress.xpForNextLevel.coerceAtLeast(1)).coerceIn(0f, 1f)

    // Show claimable / unclaimed milestones plus next 3 upcoming targets
    val visibleMilestones = remember(progress.completedLevelsCount, progress.claimedMilestones) {
        val claimable = MilestoneCatalog.all.filter {
            progress.completedLevelsCount >= it.levelTarget && it.levelTarget !in progress.claimedMilestones
        }
        val upcoming = MilestoneCatalog.all.filter {
            progress.completedLevelsCount < it.levelTarget
        }.take(3)
        (claimable + upcoming).distinctBy { it.levelTarget }.take(6)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header bar
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { viewModel.soundEngine.playButtonClick(); onBack() },
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), CircleShape)
                    .testTag("stats_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.mainMenu)
            }
            Text(strings.statistics, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(50))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.MonetizationOn, contentDescription = strings.coins, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                    Text(
                        text = progress.coins.toString(),
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Player Rank Hero Card (pure B&W)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                .testTag("stats_rank_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MilitaryTech, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(32.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        if (settings.playerName.isNotBlank()) {
                            Text(
                                text = settings.playerName,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = rank.localizedTitle(strings.languageCode).uppercase(),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${strings.playerLevel} ${progress.playerLevel}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily))
                            Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Icon(Icons.Rounded.Star, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(15.dp))
                            Text(progress.totalStars.toString(), style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily))
                            Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${progress.completionPercent}%", style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("XP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${progress.xpIntoCurrentLevel} / ${progress.xpForNextLevel}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily))
                    }
                    LinearProgressIndicator(
                        progress = { xpFrac },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Progress Milestones (every 25 levels up to 600)
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.milestonesTitle, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
            for (ms in visibleMilestones) {
                val clamped = progress.completedLevelsCount.coerceAtMost(ms.levelTarget)
                val ready = progress.completedLevelsCount >= ms.levelTarget && ms.levelTarget !in progress.claimedMilestones
                val frac = (clamped.toFloat() / ms.levelTarget.coerceAtLeast(1)).coerceIn(0f, 1f)

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            if (ready) 1.5.dp else 1.dp,
                            if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            RoundedCornerShape(20.dp)
                        )
                        .testTag("milestone_card_${ms.levelTarget}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(
                                    if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = if (ready) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(
                                "${strings.level} ${ms.levelTarget} / ${ChapterCatalog.TOTAL_LEVELS}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "+${ms.coinReward} ${strings.coins}  ·  +${ms.xpReward} XP",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                        if (ready) {
                            Button(
                                onClick = { viewModel.claimMilestone(ms.levelTarget) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("claim_milestone_${ms.levelTarget}")
                            ) {
                                Text(strings.claim, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text(
                                "$clamped/${ms.levelTarget}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // Daily & Weekly Missions Section
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.missions, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)

            for (mission in MissionCatalog.dailyMissions) {
                val cur = progress.missionProgress(mission.id)
                val claimed = mission.id in progress.claimedMissionsToday
                MissionCard(
                    mission = mission,
                    current = cur,
                    claimed = claimed,
                    badgeLabel = "DAILY",
                    claimLabel = strings.claim,
                    claimedLabel = strings.claimed,
                    lang = strings.languageCode,
                    onClaim = { viewModel.claimDailyMission(mission.id) },
                    modifier = Modifier.testTag("mission_card_${mission.id}")
                )
            }

            val weekly = MissionCatalog.weeklyChallenge
            MissionCard(
                mission = weekly,
                current = progress.weeklyClears,
                claimed = progress.weeklyClaimed,
                badgeLabel = "WEEKLY",
                claimLabel = strings.claim,
                claimedLabel = strings.claimed,
                lang = strings.languageCode,
                onClaim = { viewModel.claimWeeklyChallenge() },
                modifier = Modifier.testTag("mission_card_${weekly.id}")
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Stat grid
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Icons.Rounded.EmojiEvents, strings.highScore, progress.highScore.toString(), Modifier.weight(1f))
                StatCard(Icons.Rounded.Bolt, strings.statsBestCombo, "×${progress.bestCombo.coerceAtLeast(1)}", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Icons.Rounded.Whatshot, strings.statsBossWins, progress.bossWins.toString(), Modifier.weight(1f))
                StatCard(Icons.Rounded.CheckCircle, strings.statsCompletedLevels, "${progress.completedLevelsCount}/${ChapterCatalog.TOTAL_LEVELS}", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Icons.Rounded.AutoAwesome, strings.statsArrowsRemoved, progress.totalArrowsRemoved.toString(), Modifier.weight(1f))
                StatCard(Icons.Rounded.Schedule, strings.statsTotalPlaytime, ProgressionCalculator.formatDuration(progress.totalPlaytimeSec), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Icons.Rounded.Speed, strings.statsBestTime, progress.bestTimeSec?.let { ProgressionCalculator.formatDuration(it.toLong()) } ?: "—", Modifier.weight(1f))
                StatCard(Icons.Rounded.LocalFireDepartment, strings.statsCurrentStreak, progress.currentDailyStreak.toString(), Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Icons.Rounded.Explore, strings.statsHighestChapter, "${progress.highestChapter}/${ChapterCatalog.TOTAL_CHAPTERS}", Modifier.weight(1f))
                StatCard(Icons.Rounded.Lightbulb, strings.statsHintsUsed, progress.totalHintsUsed.toString(), Modifier.weight(1f))
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Achievements section
        Column(
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(strings.achievements, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)

            for (ach in AchievementCatalog.all) {
                val unlocked = ach.id in progress.unlockedAchievements
                val cur = ach.progressSelector(progress).coerceAtMost(ach.targetValue)
                val frac = (cur.toFloat() / ach.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                            RoundedCornerShape(20.dp)
                        )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    if (unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = if (unlocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ach.localizedTitle(strings.languageCode), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text(ach.localizedDesc(strings.languageCode), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                        if (unlocked) {
                            IconButton(
                                onClick = {
                                    ShareCardGenerator.shareAchievement(
                                        context = context,
                                        achievementTitle = ach.localizedTitle(strings.languageCode),
                                        achievementDesc = ach.localizedDesc(strings.languageCode),
                                        totalLevels = progress.completedLevelsCount
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = strings.share, tint = MaterialTheme.colorScheme.primary)
                            }
                        } else {
                            Text(
                                text = "$cur/${ach.targetValue}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun MissionCard(
    mission: MissionDef,
    current: Int,
    claimed: Boolean,
    badgeLabel: String,
    claimLabel: String,
    claimedLabel: String,
    lang: String,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = current.coerceAtMost(mission.target)
    val frac = (clamped.toFloat() / mission.target.coerceAtLeast(1)).coerceIn(0f, 1f)
    val ready = clamped >= mission.target && !claimed

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(
                if (ready) 1.5.dp else 1.dp,
                if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(20.dp)
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            text = badgeLabel,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.MonetizationOn, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                        Text("+${mission.coinReward}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), color = MaterialTheme.colorScheme.onSurface)
                    }
                    Text("+${mission.xpReward} XP", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(mission.localizedTitle(lang), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            if (claimed) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = claimedLabel, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(15.dp))
                        Text(claimedLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            } else if (ready) {
                Button(
                    onClick = onClaim,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("claim_mission_${mission.id}")
                ) {
                    Text(claimLabel, fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = "$clamped/${mission.target}",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(36.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
