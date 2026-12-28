package com.example.arrowescape.presentation.levels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Whatshot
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.arrowescape.core.LocalAppStrings
import com.example.arrowescape.game.generator.ChapterCatalog
import com.example.arrowescape.game.model.ChallengeMode
import com.example.arrowescape.game.model.GameMode
import com.example.arrowescape.monetization.CosmeticsCatalog
import com.example.arrowescape.presentation.GameViewModel
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun LevelSelectScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onSelectLevel: (Int) -> Unit
) {
    val strings = LocalAppStrings.current
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val chapterIndex by viewModel.selectedChapterIndex.collectAsStateWithLifecycle()
    val boardTheme = CosmeticsCatalog.boardTheme(settings.selectedBoardThemeId)

    val safeChapterIndex = chapterIndex.coerceIn(0, ChapterCatalog.chapters.lastIndex)
    val activeChapter = ChapterCatalog.chapters[safeChapterIndex]
    val startLevel = safeChapterIndex * ChapterCatalog.LEVELS_PER_CHAPTER + 1
    val chapterLevels = remember(safeChapterIndex) {
        (startLevel until startLevel + ChapterCatalog.LEVELS_PER_CHAPTER).toList()
    }

    val starsInChapter = chapterLevels.sumOf { progress.levelStars[it] ?: 0 }
    val maxStarsInChapter = ChapterCatalog.LEVELS_PER_CHAPTER * 3
    val perChapter = ChapterCatalog.LEVELS_PER_CHAPTER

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
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header with completion percentage
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = {
                    viewModel.soundEngine.playButtonClick()
                    onBack()
                },
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), CircleShape)
                    .testTag("levels_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.mainMenu,
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = strings.chapters,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${progress.completedLevelsCount}/${ChapterCatalog.TOTAL_LEVELS}  ·  ${progress.completionPercent}%  ·  ★ ${progress.totalStars}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.size(48.dp))
        }

        // 24 Monochrome Chapters (25 levels each = 600 total)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(ChapterCatalog.chapters) { idx, ch ->
                val selected = idx == safeChapterIndex
                val chStart = idx * perChapter + 1
                val chDone = (chStart until chStart + perChapter).count { it in progress.levelStars }
                val chipBg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                val chipFg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                val chipSub = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = chipBg,
                    modifier = Modifier
                        .width(146.dp)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            viewModel.soundEngine.playButtonClick()
                            viewModel.selectChapter(idx)
                        }
                        .testTag("chapter_chip_$idx")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = ch.code,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = chipFg
                            )
                            Text(
                                text = "$chDone/$perChapter",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = chipSub
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = ch.localizedTitle(strings.languageCode),
                            style = MaterialTheme.typography.titleMedium,
                            color = chipFg,
                            maxLines = 1
                        )
                        Text(
                            text = strings.difficultyLabel(ch.difficulty),
                            style = MaterialTheme.typography.labelMedium,
                            color = chipSub,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { (chDone / perChapter.toFloat()).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(50)),
                            color = chipFg,
                            trackColor = if (selected) chipFg.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }
        }

        // Selected chapter summary header
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "${strings.chapter} ${activeChapter.code} · ${activeChapter.localizedTitle(strings.languageCode)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = activeChapter.localizedSubtitle(strings.languageCode),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                    Text(
                        text = "$starsInChapter/$maxStarsInChapter",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // 25-Level Grid (5 × 5)
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(chapterLevels, key = { it }) { levelNum ->
                val isUnlocked = levelNum <= progress.unlockedLevel
                val earnedStars = progress.levelStars[levelNum]
                val isCurrent = levelNum == progress.unlockedLevel
                val spec = remember(levelNum) { ChapterCatalog.levelSpec(levelNum) }
                val isBoss = spec.gameMode == GameMode.BOSS

                val tileBg = when {
                    isCurrent -> MaterialTheme.colorScheme.primary
                    isBoss && isUnlocked -> MaterialTheme.colorScheme.surfaceVariant
                    earnedStars != null -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    isUnlocked -> MaterialTheme.colorScheme.surface
                    else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.42f)
                }
                val tileFg = if (isCurrent) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = tileBg,
                    modifier = Modifier
                        .aspectRatio(1f)
                        .border(
                            width = if (isCurrent || (isBoss && isUnlocked)) 1.8.dp else 1.dp,
                            color = when {
                                isCurrent -> MaterialTheme.colorScheme.primary
                                isBoss && isUnlocked -> MaterialTheme.colorScheme.onBackground
                                earnedStars != null -> MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
                                isUnlocked -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                else -> Color.Transparent
                            },
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = isUnlocked) {
                            viewModel.soundEngine.playButtonClick()
                            onSelectLevel(levelNum)
                        }
                        .testTag("level_tile_$levelNum")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (isBoss && isUnlocked) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(16.dp)
                                    .background(tileFg, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Whatshot,
                                    contentDescription = strings.modeBoss,
                                    tint = tileBg,
                                    modifier = Modifier.size(10.dp)
                                )
                            }
                        } else if (isUnlocked && spec.challengeMode != ChallengeMode.STANDARD) {
                            Icon(
                                imageVector = if (spec.challengeMode == ChallengeMode.LIMITED_MOVES) {
                                    Icons.Rounded.Timer
                                } else {
                                    Icons.Rounded.Shuffle
                                },
                                contentDescription = null,
                                tint = tileFg.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(5.dp)
                                    .size(12.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (!isUnlocked) {
                                Icon(
                                    Icons.Rounded.Lock,
                                    contentDescription = strings.locked,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Text(
                                    text = levelNum.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tileFg
                                )
                                if (spec.stageCount > 1 && earnedStars == null) {
                                    Text(
                                        text = "${spec.stageCount}×",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = tileFg.copy(alpha = 0.72f)
                                    )
                                } else if (earnedStars != null) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
                                        for (s in 1..3) {
                                            Icon(
                                                Icons.Rounded.Star,
                                                contentDescription = null,
                                                tint = if (s <= earnedStars) tileFg
                                                else tileFg.copy(alpha = 0.25f),
                                                modifier = Modifier.size(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
