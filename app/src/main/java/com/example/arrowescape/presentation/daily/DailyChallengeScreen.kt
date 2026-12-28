package com.example.arrowescape.presentation.daily

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.arrowescape.core.LocalAppStrings
import com.example.arrowescape.core.ShareCardGenerator
import com.example.arrowescape.domain.DailyLoginCatalog
import com.example.arrowescape.domain.ProgressionCalculator
import com.example.arrowescape.game.generator.ChapterCatalog
import com.example.arrowescape.monetization.CosmeticsCatalog
import com.example.arrowescape.presentation.GameViewModel
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Calendar
import java.util.Locale

@Composable
fun DailyChallengeScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onPlayDaily: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val boardTheme = CosmeticsCatalog.boardTheme(settings.selectedBoardThemeId)

    val todayKey = remember { ChapterCatalog.todayDateKey() }
    val todaySpec = remember(todayKey) { ChapterCatalog.dailySpec(todayKey) }
    val completedToday = todayKey in progress.completedDailyDates
    val canClaimLogin = progress.canClaimDailyLogin(todayKey)
    val activeLoginDay = remember(progress.lastLoginClaimDate, progress.loginStreakDay, todayKey) {
        when {
            !canClaimLogin -> progress.loginStreakDay.coerceIn(1, 7)
            ProgressionCalculator.isYesterday(progress.lastLoginClaimDate, todayKey) -> (progress.loginStreakDay % 7) + 1
            else -> 1
        }
    }

    val monthData = remember(todayKey) {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val firstDayOffset = cal.get(Calendar.DAY_OF_WEEK) - 1
        val monthLabel = cal.getDisplayName(Calendar.MONTH, Calendar.LONG, Locale.getDefault()) ?: ""
        MonthCalendarInfo(
            year = year,
            monthOneBased = month + 1,
            monthTitle = "$monthLabel $year",
            todayDay = todayDay,
            daysInMonth = maxDays,
            leadingEmptyCells = firstDayOffset
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                if (settings.darkMode) {
                    Brush.verticalGradient(listOf(boardTheme.bgTop, boardTheme.bgBottom, boardTheme.bgTop))
                } else {
                    Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background))
                }
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { viewModel.soundEngine.playButtonClick(); onBack() },
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), CircleShape)
                    .testTag("daily_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.mainMenu)
            }
            Text(strings.dailyChallenge, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Spacer(modifier = Modifier.size(48.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 7-Day Daily Login Rewards Strip
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                .testTag("daily_login_card")
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CardGiftcard, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                        Text(strings.dailyLoginTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    }
                    Text(
                        "${strings.dayLabel} $activeLoginDay/7",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (r in DailyLoginCatalog.rewards) {
                        val claimed = (!canClaimLogin && r.day <= activeLoginDay) || (canClaimLogin && r.day < activeLoginDay)
                        val isTodaySlot = r.day == activeLoginDay && canClaimLogin
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isTodaySlot -> MaterialTheme.colorScheme.primary
                                claimed -> MaterialTheme.colorScheme.surfaceVariant
                                else -> MaterialTheme.colorScheme.background
                            },
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = if (isTodaySlot) 1.5.dp else 1.dp,
                                    color = if (isTodaySlot) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    "D${r.day}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily, fontSize = 10.sp),
                                    color = if (isTodaySlot) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (claimed) {
                                    Icon(Icons.Rounded.Check, contentDescription = strings.claimed, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(14.dp))
                                } else {
                                    Text(
                                        "+${r.coins}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = if (isTodaySlot) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = { viewModel.claimDailyLoginReward() },
                    enabled = canClaimLogin,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("daily_login_claim_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Text(
                        if (canClaimLogin) strings.dailyLoginClaim else strings.dailyLoginClaimed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Daily Puzzle Hero Card
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .border(1.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(
                            if (completedToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(20.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (completedToday) Icons.Rounded.CheckCircle else Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        tint = if (completedToday) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = todayKey,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (completedToday) strings.dailyAlreadyDone else strings.dailyHeroSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (completedToday) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Text(
                        text = "${strings.difficultyLabel(todaySpec.difficulty).uppercase()}  ·  ${todaySpec.rows}×${todaySpec.cols}",
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = { viewModel.soundEngine.playButtonClick(); onPlayDaily(todayKey) },
                    modifier = Modifier.fillMaxWidth().height(54.dp).testTag("daily_play_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (completedToday) strings.replayDaily else strings.playDaily,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (completedToday) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            ShareCardGenerator.shareDailySummary(
                                context = context,
                                title = strings.appTitle,
                                dateKey = todayKey,
                                currentStreak = progress.currentDailyStreak,
                                bestStreak = progress.bestDailyStreak,
                                totalCleared = progress.completedLevelsCount
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.share)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Streak row
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.weight(1f).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(28.dp))
                    Column {
                        Text(
                            progress.currentDailyStreak.toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(strings.streak, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.weight(1f).border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.EmojiEvents, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(28.dp))
                    Column {
                        Text(
                            progress.bestDailyStreak.toString(),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(strings.bestStreak, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Monthly completed calendar
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("${strings.calendarTitle} · ${monthData.monthTitle}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(modifier = Modifier.height(12.dp))

                val weekLabels = listOf("S", "M", "T", "W", "T", "F", "S")
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (lbl in weekLabels) {
                        Text(lbl, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                val totalCells = monthData.leadingEmptyCells + monthData.daysInMonth
                val rowCount = (totalCells + 6) / 7
                for (r in 0 until rowCount) {
                    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (c in 0 until 7) {
                            val cellIndex = r * 7 + c
                            val dayNum = cellIndex - monthData.leadingEmptyCells + 1
                            if (dayNum < 1 || dayNum > monthData.daysInMonth) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                val dateKey = String.format(Locale.US, "%04d-%02d-%02d", monthData.year, monthData.monthOneBased, dayNum)
                                val done = dateKey in progress.completedDailyDates
                                val isToday = dayNum == monthData.todayDay
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .background(
                                            when {
                                                done -> MaterialTheme.colorScheme.primary
                                                isToday -> MaterialTheme.colorScheme.surfaceVariant
                                                else -> Color.Transparent
                                            },
                                            CircleShape
                                        )
                                        .border(
                                            width = if (isToday) 1.5.dp else 0.dp,
                                            color = if (isToday) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = if (done || isToday) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = when {
                                            done -> MaterialTheme.colorScheme.onPrimary
                                            isToday -> MaterialTheme.colorScheme.onSurface
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

private data class MonthCalendarInfo(
    val year: Int,
    val monthOneBased: Int,
    val monthTitle: String,
    val todayDay: Int,
    val daysInMonth: Int,
    val leadingEmptyCells: Int
)
