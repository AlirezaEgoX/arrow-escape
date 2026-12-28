package com.example.arrowescape.presentation.themes

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.arrowescape.core.LocalAppStrings
import com.example.arrowescape.monetization.ArrowSkinStyle
import com.example.arrowescape.monetization.CosmeticsCatalog
import com.example.arrowescape.presentation.GameViewModel
import com.example.ui.theme.GoldStar
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import kotlinx.coroutines.launch

@Composable
fun ThemesScreen(
    viewModel: GameViewModel,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val activeArrowPreview = if (settings.darkMode) {
        CosmeticsCatalog.arrowTheme(settings.selectedArrowThemeId).colors.firstOrNull() ?: MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.primary
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp),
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
                        .testTag("themes_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.mainMenu)
                }

                Text(
                    text = strings.themes,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Rounded.MonetizationOn,
                            contentDescription = strings.coins,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = progress.coins.toString(),
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // --- 1. Arrow Skins ---
                Text(
                    text = strings.arrowSkinsTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                for (skin in CosmeticsCatalog.arrowSkins) {
                    val owned = skin.id in progress.purchasedArrowSkins
                    val equipped = settings.selectedArrowSkinId == skin.id
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                if (equipped) 1.5.dp else 1.dp,
                                if (equipped) activeArrowPreview else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                RoundedCornerShape(22.dp)
                            )
                            .testTag("skin_card_${skin.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                ArrowSkinPreviewBadge(
                                    style = skin.style,
                                    accent = activeArrowPreview
                                )
                                Text(
                                    text = skin.localizedName(strings.languageCode),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            ShopActionButton(
                                owned = owned,
                                equipped = equipped,
                                costCoins = skin.costCoins,
                                equipLabel = strings.equip,
                                equippedLabel = strings.equipped,
                                testTag = "skin_action_${skin.id}",
                                onClick = {
                                    val ok = viewModel.selectOrPurchaseArrowSkin(skin.id)
                                    if (!ok) {
                                        scope.launch { snackbarHostState.showSnackbar(strings.notEnoughCoins) }
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // --- 2. Neon Arrow Palettes (7 themes) ---
                Text(
                    text = strings.arrowThemesTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                for (theme in CosmeticsCatalog.arrowThemes) {
                    val owned = theme.id in progress.purchasedArrowThemes
                    val equipped = settings.selectedArrowThemeId == theme.id
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    if (equipped) 1.5.dp else 1.dp,
                                    if (equipped) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                    RoundedCornerShape(22.dp)
                                )
                                .testTag("arrow_theme_card_${theme.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = theme.localizedName(strings.languageCode),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        for (c in theme.colors) {
                                            Box(
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .background(c, CircleShape)
                                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), CircleShape)
                                            )
                                        }
                                    }
                            }
                            ShopActionButton(
                                owned = owned,
                                equipped = equipped,
                                costCoins = theme.costCoins,
                                equipLabel = strings.equip,
                                equippedLabel = strings.equipped,
                                testTag = "arrow_theme_action_${theme.id}",
                                onClick = {
                                    val ok = viewModel.selectOrPurchaseArrowTheme(theme.id)
                                    if (!ok) {
                                        scope.launch { snackbarHostState.showSnackbar(strings.notEnoughCoins) }
                                    }
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // --- 3. Void Environments (7 board themes with gradient preview) ---
                Text(
                    text = strings.boardThemesTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                for (theme in CosmeticsCatalog.boardThemes) {
                    val owned = theme.id in progress.purchasedBoardThemes
                    val equipped = settings.selectedBoardThemeId == theme.id
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                if (equipped) 1.5.dp else 1.dp,
                                if (equipped) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                RoundedCornerShape(22.dp)
                            )
                            .testTag("board_theme_card_${theme.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(width = 56.dp, height = 46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (settings.darkMode) {
                                                Brush.verticalGradient(listOf(theme.bgTop, theme.bgBottom))
                                            } else {
                                                Brush.verticalGradient(listOf(theme.lightSurface, theme.lightBorder.copy(alpha = 0.4f)))
                                            }
                                        )
                                        .border(
                                            1.5.dp,
                                            if (settings.darkMode) theme.ambientAccent.copy(alpha = 0.65f) else theme.lightBorder,
                                            RoundedCornerShape(14.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(theme.ambientAccent, CircleShape)
                                    )
                                }
                                Column {
                                    Text(
                                        text = theme.localizedName(strings.languageCode),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 4.dp)
                                            .size(width = 34.dp, height = 4.dp)
                                            .background(theme.ambientAccent.copy(alpha = 0.75f), RoundedCornerShape(50))
                                    )
                                }
                            }

                            ShopActionButton(
                                owned = owned,
                                equipped = equipped,
                                costCoins = theme.costCoins,
                                equipLabel = strings.equip,
                                equippedLabel = strings.equipped,
                                testTag = "board_theme_action_${theme.id}",
                                onClick = {
                                    val ok = viewModel.selectOrPurchaseBoardTheme(theme.id)
                                    if (!ok) {
                                        scope.launch { snackbarHostState.showSnackbar(strings.notEnoughCoins) }
                                    }
                                }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShopActionButton(
    owned: Boolean,
    equipped: Boolean,
    costCoins: Int,
    equipLabel: String,
    equippedLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    if (equipped) {
        Button(
            onClick = {},
            enabled = false,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                disabledContentColor = MaterialTheme.colorScheme.onSurface
            ),
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                .testTag(testTag)
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(equippedLabel)
        }
    } else if (owned) {
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag(testTag)
        ) {
            Text(equipLabel)
        }
    } else {
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(
                costCoins.toString(),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ArrowSkinPreviewBadge(
    style: ArrowSkinStyle,
    accent: Color
) {
    Box(
        modifier = Modifier
            .size(width = 60.dp, height = 42.dp)
            .background(Color(0xFF0D0D0D), RoundedCornerShape(12.dp))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 10.dp)) {
            val y = size.height / 2f
            val start = Offset(4f, y)
            val tip = Offset(size.width - 4f, y)
            val headSize = size.height * 0.42f
            val lineEnd = Offset(tip.x - headSize * 0.35f, y)
            val headPath = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(tip.x - headSize, tip.y - headSize * 0.72f)
                lineTo(tip.x - headSize, tip.y + headSize * 0.72f)
                close()
            }

            when (style) {
                ArrowSkinStyle.NEON_TUBE -> {
                    drawLine(accent.copy(alpha = 0.35f), start, lineEnd, strokeWidth = 14f, cap = StrokeCap.Round)
                    drawLine(accent, start, lineEnd, strokeWidth = 7f, cap = StrokeCap.Round)
                    drawLine(Color.White.copy(alpha = 0.6f), start, lineEnd, strokeWidth = 2.2f, cap = StrokeCap.Round)
                    drawPath(headPath, accent)
                }
                ArrowSkinStyle.HOLO_WIRE -> {
                    drawLine(accent, start, lineEnd, strokeWidth = 8f, cap = StrokeCap.Round)
                    drawLine(Color(0xFF0D0D0D), start, lineEnd, strokeWidth = 4f, cap = StrokeCap.Round)
                    drawPath(headPath, accent, style = Stroke(width = 2.4f, join = StrokeJoin.Round))
                }
                ArrowSkinStyle.PLASMA_BLADE -> {
                    drawLine(accent.copy(alpha = 0.35f), start, lineEnd, strokeWidth = 10f, cap = StrokeCap.Butt)
                    drawLine(accent, start, lineEnd, strokeWidth = 4f, cap = StrokeCap.Butt)
                    drawPath(headPath, Color.White.copy(alpha = 0.9f))
                    drawPath(headPath, accent, style = Stroke(width = 2f, join = StrokeJoin.Miter))
                }
                ArrowSkinStyle.CYBER_PULSE -> {
                    drawLine(accent.copy(alpha = 0.4f), start, lineEnd, strokeWidth = 16f, cap = StrokeCap.Round)
                    drawLine(accent, start, lineEnd, strokeWidth = 8f, cap = StrokeCap.Round)
                    drawCircle(Color.White, radius = 3f, center = Offset(size.width * 0.28f, y))
                    drawCircle(Color.White, radius = 3f, center = Offset(size.width * 0.52f, y))
                    drawPath(headPath, accent)
                }
            }
        }
    }
}
