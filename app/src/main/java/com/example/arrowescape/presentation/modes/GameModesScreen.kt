package com.example.arrowescape.presentation.modes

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.arrowescape.core.LocalAppStrings
import com.example.arrowescape.game.generator.ChapterCatalog
import com.example.arrowescape.game.model.GameMode
import com.example.arrowescape.presentation.GameViewModel
import com.example.ui.theme.JetBrainsMonoFamily

private data class ModeCardSpec(
    val mode: GameMode,
    val icon: ImageVector,
    val inverted: Boolean = false
)

@Composable
fun GameModesScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit,
    onLaunchMode: (GameMode) -> Unit
) {
    val strings = LocalAppStrings.current
    val progress by viewModel.progress.collectAsStateWithLifecycle()

    val modes = listOf(
        ModeCardSpec(GameMode.CLASSIC, Icons.Rounded.GridView, inverted = true),
        ModeCardSpec(GameMode.MOVE_LIMIT, Icons.Rounded.Shield),
        ModeCardSpec(GameMode.TIME_ATTACK, Icons.Rounded.Timer),
        ModeCardSpec(GameMode.PERFECT_ESCAPE, Icons.Rounded.AutoAwesome),
        ModeCardSpec(GameMode.CHAIN_REACTION, Icons.Rounded.Bolt),
        ModeCardSpec(GameMode.BOSS, Icons.Rounded.Whatshot, inverted = true)
    )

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
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = { viewModel.soundEngine.playButtonClick(); onBack() },
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), CircleShape)
                    .testTag("modes_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.mainMenu)
            }
            Text(strings.gameModes, style = MaterialTheme.typography.headlineMedium)
            Spacer(modifier = Modifier.size(48.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (spec in modes) {
                val cleared = if (spec.mode == GameMode.CLASSIC) progress.completedLevelsCount
                else progress.modeClearedCounts[spec.mode.name] ?: 0
                val isBoss = spec.mode == GameMode.BOSS
                val cardBg = if (isBoss) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                val cardFg = if (isBoss) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                val subFg = if (isBoss) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                val iconBg = if (isBoss) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = cardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (spec.inverted) 1.5.dp else 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = if (spec.inverted) 0.85f else 0.45f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .clip(RoundedCornerShape(24.dp))
                        .clickable {
                            viewModel.soundEngine.playButtonClick()
                            onLaunchMode(spec.mode)
                        }
                        .testTag("mode_card_${spec.mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier.size(52.dp).background(iconBg, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(spec.icon, contentDescription = null, tint = cardFg, modifier = Modifier.size(28.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    strings.modeTitle(spec.mode),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = cardFg
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = iconBg
                                ) {
                                    Text(
                                        text = if (spec.mode == GameMode.CLASSIC) "$cleared/${ChapterCatalog.TOTAL_LEVELS}" else "★ $cleared",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        color = cardFg
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(strings.modeDesc(spec.mode), style = MaterialTheme.typography.bodyMedium, color = subFg)
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = cardFg)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}
