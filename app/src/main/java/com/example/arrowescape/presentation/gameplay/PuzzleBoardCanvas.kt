package com.example.arrowescape.presentation.gameplay

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.arrowescape.game.model.ArrowPiece
import com.example.arrowescape.game.model.ArrowType
import com.example.arrowescape.game.model.BoardState
import com.example.arrowescape.game.model.Direction
import com.example.arrowescape.game.model.GridPoint
import com.example.arrowescape.game.model.MovingObstacle
import com.example.arrowescape.monetization.ArrowSkinStyle
import com.example.arrowescape.monetization.ArrowThemeSpec
import com.example.arrowescape.monetization.BoardThemeSpec
import com.example.arrowescape.presentation.BlockReason
import com.example.arrowescape.presentation.BoardFeedbackEvent
import com.example.ui.theme.ElectricOrange
import com.example.ui.theme.GoldStar
import com.example.ui.theme.HotPink
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMint
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.WarningCoral
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private class EscapingArrowAnim(
    val arrow: ArrowPiece,
    val progress: Animatable<Float, *> = Animatable(0f)
)

private class BlockedFeedbackAnim(
    val tappedArrowId: Int,
    val blockingArrowId: Int?,
    val hitPoint: GridPoint?,
    val reason: BlockReason,
    val progress: Animatable<Float, *> = Animatable(0f)
)

private class UnlockArcAnim(
    val from: GridPoint,
    val to: GridPoint,
    val progress: Animatable<Float, *> = Animatable(0f)
)

private class ShockwaveAnim(
    val center: GridPoint,
    val color: Color,
    val progress: Animatable<Float, *> = Animatable(0f)
)

private class FloatingCallout(
    val text: String,
    val origin: Offset,
    val color: Color,
    val progress: Animatable<Float, *> = Animatable(0f)
)

private data class SparkParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val radius: Float,
    val color: Color
)

/**
 * Pure Black & White Monochrome Custom High-FPS Puzzle Board Canvas.
 * Renders Void Cutouts, hatched Ghost Barriers, 4 Arrow Skin Styles, all 8 geometrically
 * distinct special arrow emblems, motion trails, Key->Lock lightning arcs, Bomb shockwaves,
 * floating combo callouts, and micro screen-shake.
 */
@Composable
fun PuzzleBoardCanvas(
    boardState: BoardState,
    arrowTheme: ArrowThemeSpec,
    boardTheme: BoardThemeSpec,
    skinStyle: ArrowSkinStyle,
    isDarkMode: Boolean,
    hintArrowId: Int?,
    revealArrowId: Int?,
    events: SharedFlow<BoardFeedbackEvent>,
    onArrowTapped: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val escapingAnims = remember { mutableStateListOf<EscapingArrowAnim>() }
    val unlockArcs = remember { mutableStateListOf<UnlockArcAnim>() }
    val shockwaves = remember { mutableStateListOf<ShockwaveAnim>() }
    val callouts = remember { mutableStateListOf<FloatingCallout>() }
    val particles = remember { mutableStateListOf<SparkParticle>() }

    var blockedAnim by remember { mutableStateOf<BlockedFeedbackAnim?>(null) }
    val shuffleScale = remember { Animatable(1f) }
    val screenShake = remember { Animatable(0f) }
    var lastFrameNanos by remember { mutableLongStateOf(0L) }

    val infinite = rememberInfiniteTransition(label = "void_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1150, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    val chevronPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(880, easing = LinearEasing), RepeatMode.Restart),
        label = "chevron"
    )
    val scanPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "scan"
    )

    var boardOrigin by remember { mutableStateOf(Offset.Zero) }
    var cellSizePx by remember { mutableStateOf(64f) }

    // Reusable native Paint for crisp floating callouts
    val textPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
    }

    // Active particle physics loop (sleeps when idle!)
    LaunchedEffect(particles.size > 0) {
        if (particles.isEmpty()) return@LaunchedEffect
        lastFrameNanos = 0L
        while (particles.isNotEmpty()) {
            withFrameNanos { now ->
                val dt = if (lastFrameNanos == 0L) 0.016f
                else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastFrameNanos = now
                val iter = particles.listIterator()
                while (iter.hasNext()) {
                    val p = iter.next()
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.vx *= 0.955f
                    p.vy *= 0.955f
                    p.life += dt
                    if (p.life >= p.maxLife) iter.remove()
                }
            }
        }
    }

    LaunchedEffect(events) {
        events.collect { ev ->
            when (ev) {
                is BoardFeedbackEvent.ArrowEscaping -> {
                    val anim = EscapingArrowAnim(ev.arrow)
                    escapingAnims.add(anim)
                    val color = colorForArrow(ev.arrow, arrowTheme)
                    val headPos = cellCenter(ev.arrow.head.row, ev.arrow.head.col, boardOrigin.x, boardOrigin.y, cellSizePx)
                    spawnSparks(particles, headPos, ev.arrow.direction, cellSizePx, color, count = if (ev.arrow.type == ArrowType.BOMB) 24 else 14)

                    val calloutLabel = buildString {
                        append("+${ev.scoreGained}")
                        if (ev.comboCount >= 2) append(" ×${ev.comboCount.coerceAtMost(8)}")
                        if (ev.bonusSeconds > 0) append(" +${ev.bonusSeconds}s")
                    }
                    val callout = FloatingCallout(calloutLabel, headPos, if (ev.bonusSeconds > 0) ElectricOrange else color)
                    callouts.add(callout)
                    launch {
                        callout.progress.animateTo(1f, tween(850, easing = FastOutSlowInEasing))
                        callouts.remove(callout)
                    }
                    launch {
                        anim.progress.animateTo(1f, tween(360, easing = FastOutLinearInEasing))
                        escapingAnims.remove(anim)
                    }
                }

                is BoardFeedbackEvent.DoubleCracked -> {
                    val headPos = cellCenter(ev.arrow.head.row, ev.arrow.head.col, boardOrigin.x, boardOrigin.y, cellSizePx)
                    spawnSparks(particles, headPos, ev.arrow.direction, cellSizePx, NeonPurple, count = 16)
                    val wave = ShockwaveAnim(ev.arrow.head, NeonPurple)
                    shockwaves.add(wave)
                    val callout = FloatingCallout("CRACK! +${ev.scoreGained}", headPos, NeonPurple)
                    callouts.add(callout)
                    launch { wave.progress.animateTo(1f, tween(420)); shockwaves.remove(wave) }
                    launch { callout.progress.animateTo(1f, tween(700)); callouts.remove(callout) }
                }

                is BoardFeedbackEvent.ArrowRotated -> {
                    val pos = cellCenter(ev.arrow.head.row, ev.arrow.head.col, boardOrigin.x, boardOrigin.y, cellSizePx)
                    val wave = ShockwaveAnim(ev.arrow.head, NeonCyan)
                    shockwaves.add(wave)
                    launch { wave.progress.animateTo(1f, tween(280)); shockwaves.remove(wave) }
                }

                is BoardFeedbackEvent.KeyUnlocked -> {
                    for (t in ev.targetArrows) {
                        val arc = UnlockArcAnim(ev.keyArrow.head, t.head)
                        unlockArcs.add(arc)
                        val tPos = cellCenter(t.head.row, t.head.col, boardOrigin.x, boardOrigin.y, cellSizePx)
                        spawnSparks(particles, tPos, t.direction, cellSizePx, GoldStar, count = 14)
                        val callout = FloatingCallout("UNLOCKED!", tPos, GoldStar)
                        callouts.add(callout)
                        launch { arc.progress.animateTo(1f, tween(600)); unlockArcs.remove(arc) }
                        launch { callout.progress.animateTo(1f, tween(800)); callouts.remove(callout) }
                    }
                }

                is BoardFeedbackEvent.BombBlasted -> {
                    val wave = ShockwaveAnim(ev.bombArrow.head, HotPink)
                    shockwaves.add(wave)
                    launch { wave.progress.animateTo(1f, tween(520, easing = FastOutSlowInEasing)); shockwaves.remove(wave) }
                    launch {
                        screenShake.animateTo(1f, tween(90))
                        screenShake.animateTo(0f, tween(260))
                    }
                    for (v in ev.victims) {
                        val vPos = cellCenter(v.head.row, v.head.col, boardOrigin.x, boardOrigin.y, cellSizePx)
                        spawnSparks(particles, vPos, v.direction, cellSizePx, HotPink, count = 20)
                        val vAnim = EscapingArrowAnim(v)
                        escapingAnims.add(vAnim)
                        launch {
                            vAnim.progress.animateTo(1f, tween(290, easing = FastOutLinearInEasing))
                            escapingAnims.remove(vAnim)
                        }
                    }
                }

                is BoardFeedbackEvent.ArrowBlocked -> {
                    val anim = BlockedFeedbackAnim(ev.tappedArrowId, ev.blockingArrowId, ev.hitPoint, ev.reason)
                    blockedAnim = anim
                    launch {
                        anim.progress.animateTo(1f, tween(520, easing = LinearEasing))
                        if (blockedAnim === anim) blockedAnim = null
                    }
                }

                is BoardFeedbackEvent.ArrowsRevealed -> {
                    for (id in ev.arrowIds) {
                        boardState.arrows.find { it.id == id }?.let { arrow ->
                            val pos = cellCenter(arrow.head.row, arrow.head.col, boardOrigin.x, boardOrigin.y, cellSizePx)
                            val wave = ShockwaveAnim(arrow.head, Color.White)
                            shockwaves.add(wave)
                            spawnSparks(particles, pos, arrow.direction, cellSizePx, Color.White, count = 12)
                            val callout = FloatingCallout("REVEALED!", pos, Color.White)
                            callouts.add(callout)
                            launch { wave.progress.animateTo(1f, tween(380)); shockwaves.remove(wave) }
                            launch { callout.progress.animateTo(1f, tween(700)); callouts.remove(callout) }
                        }
                    }
                }

                is BoardFeedbackEvent.StageCleared -> {
                    launch {
                        shuffleScale.animateTo(0.90f, tween(130, easing = FastOutSlowInEasing))
                        shuffleScale.animateTo(1f, tween(240, easing = FastOutSlowInEasing))
                    }
                }

                BoardFeedbackEvent.BoardShuffled -> {
                    launch {
                        shuffleScale.animateTo(0.88f, tween(110, easing = FastOutSlowInEasing))
                        shuffleScale.animateTo(1f, tween(220, easing = FastOutSlowInEasing))
                    }
                }

                BoardFeedbackEvent.ToastNotEnoughCoins -> Unit
            }
        }
    }

    // Lock puzzle board strictly to LTR so directional arrow geometry never mirrors in RTL locales!
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .testTag("puzzle_board_canvas")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(boardState) {
                        detectTapGestures { offset ->
                            if (cellSizePx <= 0f) return@detectTapGestures
                            val tapped = hitTestArrow(boardState, offset, boardOrigin, cellSizePx)
                            if (tapped != null) onArrowTapped(tapped.id)
                        }
                    }
            ) {
                val isDense = boardState.rows >= 9 || boardState.cols >= 9
                val outerPad = if (isDense) 8.dp.toPx() else 12.dp.toPx()
                val innerPad = if (isDense) 10.dp.toPx() else 16.dp.toPx()
                val availW = (size.width - outerPad * 2f - innerPad * 2f).coerceAtLeast(100f)
                val availH = (size.height - outerPad * 2f - innerPad * 2f).coerceAtLeast(100f)
                val cell = min(availW / boardState.cols, availH / boardState.rows) * shuffleScale.value

                val gridW = cell * boardState.cols
                val gridH = cell * boardState.rows
                val originX = (size.width - gridW) / 2f
                val originY = (size.height - gridH) / 2f
                boardOrigin = Offset(originX, originY)
                cellSizePx = cell

                val shakeAmp = screenShake.value * 11.dp.toPx()
                val shakeX = if (shakeAmp > 0.2f) sin(scanPhase * 180f) * shakeAmp else 0f
                val shakeY = if (shakeAmp > 0.2f) cos(scanPhase * 140f) * shakeAmp * 0.7f else 0f

                translate(left = shakeX, top = shakeY) {
                    // 1. Multi-layered futuristic holographic board frame
                    val slabLeft = originX - innerPad
                    val slabTop = originY - innerPad
                    val slabW = gridW + innerPad * 2f
                    val slabH = gridH + innerPad * 2f
                    val corner = CornerRadius(30.dp.toPx(), 30.dp.toPx())

                    if (isDarkMode) {
                        drawRoundRect(
                            color = boardTheme.ambientAccent.copy(alpha = 0.08f + pulse * 0.05f),
                            topLeft = Offset(slabLeft - 6.dp.toPx(), slabTop - 4.dp.toPx()),
                            size = Size(slabW + 12.dp.toPx(), slabH + 14.dp.toPx()),
                            cornerRadius = CornerRadius(34.dp.toPx(), 34.dp.toPx())
                        )
                    }
                    drawRoundRect(
                        color = if (isDarkMode) Color(0x88000000) else Color(0x1F000000),
                        topLeft = Offset(slabLeft, slabTop + 8.dp.toPx()),
                        size = Size(slabW, slabH),
                        cornerRadius = corner
                    )
                    drawRoundRect(
                        color = if (isDarkMode) boardTheme.darkSurface else boardTheme.lightSurface,
                        topLeft = Offset(slabLeft, slabTop),
                        size = Size(slabW, slabH),
                        cornerRadius = corner
                    )

                    // Subtle moving cyber-grid scanline shimmer
                    val scanY = slabTop + scanPhase * slabH
                    if (isDarkMode) {
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    boardTheme.ambientAccent.copy(alpha = 0.055f),
                                    Color.Transparent
                                ),
                                startY = (scanY - 40.dp.toPx()),
                                endY = (scanY + 40.dp.toPx())
                            ),
                            topLeft = Offset(slabLeft + 4.dp.toPx(), slabTop + 4.dp.toPx()),
                            size = Size(slabW - 8.dp.toPx(), slabH - 8.dp.toPx())
                        )
                    }

                    // Glowing beveled border
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(
                                boardTheme.ambientAccent.copy(alpha = if (isDarkMode) 0.55f else 0.45f),
                                boardTheme.darkBorder.copy(alpha = if (isDarkMode) 0.5f else 0.7f),
                                NeonPurple.copy(alpha = if (isDarkMode) 0.45f else 0.35f)
                            ),
                            start = Offset(slabLeft, slabTop),
                            end = Offset(slabLeft + slabW, slabTop + slabH)
                        ),
                        topLeft = Offset(slabLeft, slabTop),
                        size = Size(slabW, slabH),
                        cornerRadius = corner,
                        style = Stroke(width = 1.8.dp.toPx())
                    )

                    // 2. Grid lines, dots & Void Cutouts
                    val gridColor = if (isDarkMode) boardTheme.darkGridDot else boardTheme.lightGridDot
                    val dotRadius = (cell * 0.045f).coerceIn(1.8f, 4f)
                    for (r in 0 until boardState.rows) {
                        for (c in 0 until boardState.cols) {
                            val pt = GridPoint(r, c)
                            val center = cellCenter(r, c, originX, originY, cell)
                            if (pt in boardState.disabledCells) {
                                // Sculpted sunken void cutout cell
                                drawRoundRect(
                                    color = if (isDarkMode) Color(0xFF030303) else Color(0xFFE0E0E0),
                                    topLeft = Offset(originX + c * cell + cell * 0.1f, originY + r * cell + cell * 0.1f),
                                    size = Size(cell * 0.8f, cell * 0.8f),
                                    cornerRadius = CornerRadius(cell * 0.2f, cell * 0.2f)
                                )
                            } else if (pt in boardState.barrierCells) {
                                // Hatch-framed monochrome Ghost Barrier gate
                                drawGhostBarrierCell(originX + c * cell, originY + r * cell, cell, pulse, isDarkMode)
                            } else {
                                drawCircle(color = gridColor.copy(alpha = 0.55f), radius = dotRadius, center = center)
                            }
                        }
                    }

                    // 3. Faint subtle cell guide hairlines
                    val lineCol = gridColor.copy(alpha = if (isDarkMode) 0.16f else 0.30f)
                    for (r in 1 until boardState.rows) {
                        val y = originY + r * cell
                        drawLine(lineCol, Offset(originX, y), Offset(originX + gridW, y), strokeWidth = 1f)
                    }
                    for (c in 1 until boardState.cols) {
                        val x = originX + c * cell
                        drawLine(lineCol, Offset(x, originY), Offset(x, originY + gridH), strokeWidth = 1f)
                    }

                    // 3.5. Moving Obstacle rails & sliding metallic-white blockers
                    if (boardState.movingObstacles.isNotEmpty()) {
                        for (obs in boardState.movingObstacles) {
                            drawMovingObstacle(obs, originX, originY, cell, pulse, isDarkMode)
                        }
                    }

                    // 4. Reveal animated lane chevrons
                    val revealColor = if (isDarkMode) NeonMint else Color(0xFF141414)
                    revealArrowId?.let { id -> boardState.arrows.find { it.id == id } }?.let { arrow ->
                        drawRevealLane(arrow, boardState.rows, boardState.cols, originX, originY, cell, chevronPhase, revealColor)
                    }

                    // 5. Blocked warning sightline
                    val activeBlocked = blockedAnim
                    if (activeBlocked != null && activeBlocked.hitPoint != null) {
                        val tapped = boardState.arrows.find { it.id == activeBlocked.tappedArrowId }
                        if (tapped != null) {
                            val alpha = (1f - activeBlocked.progress.value).coerceIn(0f, 1f)
                            val start = cellCenter(tapped.head.row, tapped.head.col, originX, originY, cell)
                            val end = cellCenter(activeBlocked.hitPoint.row, activeBlocked.hitPoint.col, originX, originY, cell)
                            val warnColor = if (!isDarkMode) {
                                Color(0xFF111111)
                            } else when (activeBlocked.reason) {
                                BlockReason.LOCKED -> GoldStar
                                BlockReason.BARRIER -> NeonPurple
                                BlockReason.OBSTACLE -> Color(0xFFFFFFFF)
                                BlockReason.ARROW -> WarningCoral
                            }
                            drawLine(
                                color = warnColor.copy(alpha = alpha * 0.9f),
                                start = start,
                                end = end,
                                strokeWidth = cell * 0.11f,
                                cap = StrokeCap.Round,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f)
                            )
                            drawCircle(
                                color = warnColor.copy(alpha = alpha * 0.35f),
                                radius = cell * (0.28f + activeBlocked.progress.value * 0.25f),
                                center = end
                            )
                        }
                    }

                    // 6. Active arrows with distinct special visuals & skin styles
                    for (arrow in boardState.arrows) {
                        val isBlockedTap = activeBlocked?.tappedArrowId == arrow.id
                        val isBlockerHighlight = activeBlocked?.blockingArrowId == arrow.id
                        val isHinted = hintArrowId == arrow.id || revealArrowId == arrow.id

                        var shakeOffset = Offset.Zero
                        var colorOverride: Color? = null
                        var extraGlow = 0f

                        if (isBlockedTap && activeBlocked != null) {
                            val t = activeBlocked.progress.value
                            val damp = 1f - t
                            val mag = sin(t * 30f).toFloat() * cell * 0.13f * damp
                            shakeOffset = Offset(mag, mag * 0.35f)
                            colorOverride = lerpColor(
                                colorForArrow(arrow, arrowTheme),
                                if (activeBlocked.reason == BlockReason.LOCKED) GoldStar else WarningCoral,
                                damp * 0.85f
                            )
                            extraGlow = damp * 0.55f
                        } else if (isBlockerHighlight && activeBlocked != null) {
                            val damp = 1f - activeBlocked.progress.value
                            extraGlow = damp * 0.5f
                        } else if (isHinted) {
                            extraGlow = 0.34f + pulse * 0.50f
                        }

                        val baseColor = colorOverride ?: colorForArrow(arrow, arrowTheme)
                        val pts = arrow.path.map {
                            cellCenter(it.row, it.col, originX, originY, cell) + shakeOffset
                        }

                        drawSpecialNeonArrow(
                            arrow = arrow,
                            points = pts,
                            direction = arrow.direction,
                            cell = cell,
                            baseColor = baseColor,
                            skinStyle = skinStyle,
                            isDarkMode = isDarkMode,
                            alpha = if (arrow.type == ArrowType.GHOST) 0.86f else 1f,
                            glowStrength = (if (arrow.isPriority || arrow.type != ArrowType.NORMAL) 0.38f else arrowTheme.glowAlpha * 0.6f) + extraGlow,
                            pulse = pulse,
                            textPaint = textPaint
                        )
                    }

                    // 7. Escaping arrows with glowing trailing ribbons!
                    for (esc in escapingAnims) {
                        val t = esc.progress.value
                        val color = colorForArrow(esc.arrow, arrowTheme)
                        val maxTravel = (maxOf(boardState.rows, boardState.cols) + 2.4f) * cell
                        val slideDist = t * maxTravel
                        val alpha = (1f - (t - 0.52f).coerceAtLeast(0f) / 0.48f).coerceIn(0f, 1f)

                        // Luminous motion trail fading behind escaping arrow
                        val headStart = cellCenter(esc.arrow.head.row, esc.arrow.head.col, originX, originY, cell)
                        val dirVec = Offset(esc.arrow.direction.dCol.toFloat(), esc.arrow.direction.dRow.toFloat())
                        val trailEnd = headStart + dirVec * slideDist
                        drawLine(
                            brush = Brush.linearGradient(
                                listOf(Color.Transparent, color.copy(alpha = alpha * 0.55f)),
                                start = headStart,
                                end = trailEnd
                            ),
                            start = headStart,
                            end = trailEnd,
                            strokeWidth = cell * 0.28f * (1f - t * 0.35f),
                            cap = StrokeCap.Round
                        )

                        val shifted = slidePathAlongDirection(esc.arrow.path, esc.arrow.direction, originX, originY, cell, slideDist)
                        drawSpecialNeonArrow(
                            arrow = esc.arrow,
                            points = shifted,
                            direction = esc.arrow.direction,
                            cell = cell,
                            baseColor = lerpColor(color, Color.White, t * 0.35f),
                            skinStyle = skinStyle,
                            isDarkMode = isDarkMode,
                            alpha = alpha,
                            glowStrength = 0.65f * alpha,
                            pulse = pulse,
                            textPaint = textPaint
                        )
                    }

                    // 8. Key -> Lock jagged electric lightning unlock arcs
                    for (arc in unlockArcs) {
                        val t = arc.progress.value
                        val alpha = (1f - t).coerceIn(0f, 1f)
                        val p1 = cellCenter(arc.from.row, arc.from.col, originX, originY, cell)
                        val p2 = cellCenter(arc.to.row, arc.to.col, originX, originY, cell)
                        val dx = p2.x - p1.x
                        val dy = p2.y - p1.y
                        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                        val nx = -dy / len
                        val ny = dx / len
                        val bolt = Path().apply {
                            moveTo(p1.x, p1.y)
                            val segs = 5
                            for (s in 1 until segs) {
                                val f = s / segs.toFloat()
                                val jitter = (if (s % 2 == 0) -1f else 1f) * (cell * 0.24f) * (0.4f + alpha * 0.6f)
                                lineTo(p1.x + dx * f + nx * jitter, p1.y + dy * f + ny * jitter)
                            }
                            lineTo(p2.x, p2.y)
                        }
                        drawPath(bolt, GoldStar.copy(alpha = alpha * 0.42f), style = Stroke(12.dp.toPx() * alpha + 3f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        drawPath(bolt, Color.White.copy(alpha = alpha * 0.92f), style = Stroke(3.2.dp.toPx() * alpha + 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }

                    // 9. Bomb / crack / rotate shockwave rings
                    for (w in shockwaves) {
                        val t = w.progress.value
                        val c = cellCenter(w.center.row, w.center.col, originX, originY, cell)
                        drawCircle(
                            color = w.color.copy(alpha = (1f - t) * 0.75f),
                            radius = cell * (0.4f + t * 2.4f),
                            center = c,
                            style = Stroke(width = (8.dp.toPx() * (1f - t)).coerceAtLeast(1.5f))
                        )
                    }

                    // 10. Particles
                    for (p in particles) {
                        val alpha = (1f - p.life / p.maxLife).coerceIn(0f, 1f)
                        drawCircle(
                            color = p.color.copy(alpha = alpha * 0.95f),
                            radius = p.radius * (0.4f + alpha * 0.65f),
                            center = Offset(p.x, p.y)
                        )
                    }

                    // 11. Floating score & combo popups
                    for (c in callouts) {
                        val t = c.progress.value
                        val alpha = (1f - (t - 0.35f).coerceAtLeast(0f) / 0.65f).coerceIn(0f, 1f)
                        val y = c.origin.y - t * cell * 0.95f
                        textPaint.textSize = (cell * 0.28f).coerceIn(22f, 38f)
                        textPaint.color = c.color.copy(alpha = alpha).toArgb()
                        drawContext.canvas.nativeCanvas.drawText(c.text, c.origin.x, y, textPaint)
                    }
                }
            }
        }
    }
}

private fun colorForArrow(arrow: ArrowPiece, theme: ArrowThemeSpec): Color = when (arrow.type) {
    ArrowType.KEY -> Color(0xFFFFFFFF)
    ArrowType.LOCKED -> if (arrow.isLocked) Color(0xFF616161) else Color(0xFFFFFFFF)
    ArrowType.BOMB -> Color(0xFFF5F5F5)
    ArrowType.TIMER -> Color(0xFFEAEAEA)
    ArrowType.GHOST -> Color(0xFFCCCCCC)
    ArrowType.DOUBLE -> Color(0xFFFFFFFF)
    ArrowType.ROTATING -> Color(0xFFD9D9D9)
    ArrowType.NORMAL -> theme.colors[arrow.colorVariant % theme.colors.size]
}

private fun DrawScope.drawGhostBarrierCell(x: Float, y: Float, cell: Float, pulse: Float, isDarkMode: Boolean) {
    val pad = cell * 0.12f
    val rectLeft = x + pad
    val rectTop = y + pad
    val w = cell - pad * 2f
    val h = cell - pad * 2f
    val borderCol = if (isDarkMode) NeonPurple else Color(0xFF262626)
    val crossCol = if (isDarkMode) NeonCyan else Color(0xFF0A0A0A)
    drawRoundRect(
        color = borderCol.copy(alpha = if (isDarkMode) 0.16f + pulse * 0.12f else 0.10f + pulse * 0.08f),
        topLeft = Offset(rectLeft, rectTop),
        size = Size(w, h),
        cornerRadius = CornerRadius(cell * 0.2f, cell * 0.2f)
    )
    drawRoundRect(
        color = borderCol.copy(alpha = 0.72f + pulse * 0.25f),
        topLeft = Offset(rectLeft, rectTop),
        size = Size(w, h),
        cornerRadius = CornerRadius(cell * 0.2f, cell * 0.2f),
        style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f))
    )
    // Inner monochrome X-diamond gate
    val cx = x + cell / 2f
    val cy = y + cell / 2f
    val d = cell * 0.18f
    drawLine(crossCol.copy(alpha = 0.65f + pulse * 0.3f), Offset(cx - d, cy - d), Offset(cx + d, cy + d), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(crossCol.copy(alpha = 0.65f + pulse * 0.3f), Offset(cx + d, cy - d), Offset(cx - d, cy + d), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
}

private fun DrawScope.drawMovingObstacle(
    obs: MovingObstacle,
    originX: Float,
    originY: Float,
    cell: Float,
    pulse: Float,
    isDarkMode: Boolean
) {
    if (obs.track.isEmpty()) return
    // Slotted rail track behind all track cells
    val first = cellCenter(obs.track.first().row, obs.track.first().col, originX, originY, cell)
    val last = cellCenter(obs.track.last().row, obs.track.last().col, originX, originY, cell)
    val railColor = if (isDarkMode) Color(0xFF424242) else Color(0xFFBDBDBD)
    if (obs.track.size >= 2) {
        drawLine(
            color = railColor,
            start = first,
            end = last,
            strokeWidth = (cell * 0.26f).coerceIn(8f, 22f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = if (isDarkMode) Color(0xFF141414) else Color(0xFFEEEEEE),
            start = first,
            end = last,
            strokeWidth = (cell * 0.12f).coerceIn(4f, 10f),
            cap = StrokeCap.Round
        )
    }
    for (pt in obs.track) {
        val c = cellCenter(pt.row, pt.col, originX, originY, cell)
        drawCircle(color = railColor, radius = cell * 0.08f, center = c)
    }

    // Active sliding metallic-white blocker shutter
    val cur = obs.currentCell
    val pad = cell * 0.13f
    val rx = originX + cur.col * cell + pad
    val ry = originY + cur.row * cell + pad
    val w = cell - pad * 2f
    val h = cell - pad * 2f
    val corner = CornerRadius(cell * 0.18f, cell * 0.18f)

    // Shadow
    drawRoundRect(
        color = Color.Black.copy(alpha = if (isDarkMode) 0.55f else 0.18f),
        topLeft = Offset(rx, ry + 3.dp.toPx()),
        size = Size(w, h),
        cornerRadius = corner
    )
    // Dark metal housing
    drawRoundRect(
        color = if (isDarkMode) Color(0xFF212121) else Color(0xFF2B2B2B),
        topLeft = Offset(rx, ry),
        size = Size(w, h),
        cornerRadius = corner
    )
    // Diagonal high-contrast white shutter bars
    val barColor = Color(0xFFFFFFFF).copy(alpha = 0.85f + pulse * 0.15f)
    val barW = (cell * 0.065f).coerceIn(2f, 5f)
    drawLine(barColor, Offset(rx + w * 0.18f, ry + h * 0.78f), Offset(rx + w * 0.55f, ry + h * 0.22f), strokeWidth = barW, cap = StrokeCap.Round)
    drawLine(barColor, Offset(rx + w * 0.45f, ry + h * 0.78f), Offset(rx + w * 0.82f, ry + h * 0.22f), strokeWidth = barW, cap = StrokeCap.Round)

    // Crisp outer rim
    drawRoundRect(
        color = Color(0xFFFFFFFF).copy(alpha = 0.90f),
        topLeft = Offset(rx, ry),
        size = Size(w, h),
        cornerRadius = corner,
        style = Stroke(width = 2.dp.toPx())
    )

    // Next-step direction tick dot showing where shutter moves next
    val nextIdx = obs.stepped().currentIndex
    if (nextIdx != obs.currentIndex && obs.track.size >= 2) {
        val nextPt = obs.track[nextIdx]
        val dCol = nextPt.col - cur.col
        val dRow = nextPt.row - cur.row
        val indicator = Offset(rx + w / 2f + dCol * (w * 0.34f), ry + h / 2f + dRow * (h * 0.34f))
        drawCircle(color = Color(0xFFFFFFFF), radius = (cell * 0.06f).coerceIn(2.5f, 5f), center = indicator)
    }
}

private fun DrawScope.drawSpecialNeonArrow(
    arrow: ArrowPiece,
    points: List<Offset>,
    direction: Direction,
    cell: Float,
    baseColor: Color,
    skinStyle: ArrowSkinStyle,
    isDarkMode: Boolean,
    alpha: Float,
    glowStrength: Float,
    pulse: Float,
    textPaint: Paint
) {
    if (points.isEmpty()) return
    val strokeW = (cell * 0.28f).coerceIn(5f, 34f)
    val head = points.last()
    val tail = if (points.size == 1) head else points.first()
    val dirVec = Offset(direction.dCol.toFloat(), direction.dRow.toFloat())
    val perpVec = Offset(-dirVec.y, dirVec.x)

    // HIDDEN / VEILED arrow: conceal direction and special emblem behind a sleek monochrome shroud
    if (arrow.isHidden) {
        val bodyPath = Path().apply {
            if (points.size == 1) {
                moveTo(head.x - cell * 0.10f, head.y)
                lineTo(head.x + cell * 0.10f, head.y)
            } else {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
            }
        }
        val shroudColor = if (isDarkMode) Color(0xFF333333) else Color(0xFFBDBDBD)
        drawPath(
            path = bodyPath,
            color = shroudColor.copy(alpha = alpha),
            style = Stroke(width = strokeW * 1.02f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            path = bodyPath,
            color = Color(0xFFFFFFFF).copy(alpha = (0.35f + pulse * 0.2f) * alpha),
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f), 0f)
            )
        )
        val badgeCenter = if (points.size >= 2) points[points.size / 2] else head
        val badgeR = strokeW * 0.56f
        drawCircle(Color(0xFF141414).copy(alpha = 0.96f * alpha), badgeR, badgeCenter)
        drawCircle(Color(0xFFFFFFFF).copy(alpha = 0.78f * alpha), badgeR, badgeCenter, style = Stroke((cell * 0.04f).coerceIn(1.2f, 3.6f)))
        textPaint.textSize = (strokeW * 0.72f).coerceIn(11f, 28f)
        textPaint.color = Color.White.copy(alpha = (0.82f + pulse * 0.18f) * alpha).toArgb()
        drawContext.canvas.nativeCanvas.drawText("?", badgeCenter.x, badgeCenter.y + textPaint.textSize * 0.36f, textPaint)
        return
    }

    // Rotating orbital turntable disc rendered behind head
    if (arrow.type == ArrowType.ROTATING) {
        drawCircle(
            color = NeonMint.copy(alpha = (0.14f + pulse * 0.10f) * alpha),
            radius = cell * 0.40f,
            center = head
        )
        drawCircle(
            color = NeonMint.copy(alpha = 0.65f * alpha),
            radius = cell * 0.38f,
            center = head,
            style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f))
        )
    }

    // Timer pulsing halo
    if (arrow.type == ArrowType.TIMER) {
        drawCircle(
            color = ElectricOrange.copy(alpha = (0.20f + pulse * 0.22f) * alpha),
            radius = cell * (0.34f + pulse * 0.08f),
            center = head,
            style = Stroke(width = 2.5.dp.toPx())
        )
    }

    val bodyPath = Path().apply {
        if (points.size == 1) {
            moveTo(head.x - dirVec.x * (cell * 0.20f), head.y - dirVec.y * (cell * 0.20f))
            lineTo(head.x + dirVec.x * (cell * 0.02f), head.y + dirVec.y * (cell * 0.02f))
        } else {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        }
    }

    // Drop shadow
    val shadowPath = Path().apply { addPath(bodyPath, Offset(0f, strokeW * 0.24f)) }
    drawPath(
        path = shadowPath,
        color = Color.Black.copy(alpha = (if (isDarkMode) 0.40f else 0.14f) * alpha),
        style = Stroke(width = strokeW * 1.05f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    // Controlled neon outer glow
    if (glowStrength > 0.01f) {
        drawPath(
            path = bodyPath,
            color = baseColor.copy(alpha = (glowStrength * 0.42f).coerceAtMost(0.55f) * alpha),
            style = Stroke(width = strokeW * 1.68f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }

    // Skin-specific body rendering!
    when (skinStyle) {
        ArrowSkinStyle.NEON_TUBE -> {
            drawPath(bodyPath, baseColor.copy(alpha = alpha), style = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(bodyPath, Color.White.copy(alpha = (if (isDarkMode) 0.30f else 0.38f) * alpha), style = Stroke(strokeW * 0.28f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        ArrowSkinStyle.HOLO_WIRE -> {
            drawPath(bodyPath, baseColor.copy(alpha = 0.22f * alpha), style = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(bodyPath, baseColor.copy(alpha = alpha), style = Stroke(strokeW * 0.30f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        ArrowSkinStyle.PLASMA_BLADE -> {
            drawPath(bodyPath, baseColor.copy(alpha = alpha), style = Stroke(strokeW * 0.72f, cap = StrokeCap.Butt, join = StrokeJoin.Miter))
            drawPath(bodyPath, Color.White.copy(alpha = 0.55f * alpha), style = Stroke(strokeW * 0.20f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        ArrowSkinStyle.CYBER_PULSE -> {
            drawPath(bodyPath, baseColor.copy(alpha = 0.90f * alpha), style = Stroke(strokeW * 1.08f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(
                bodyPath,
                Color.White.copy(alpha = 0.48f * alpha),
                style = Stroke(strokeW * 0.26f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f))
            )
        }
    }

    // Ghost dashed shimmer overlay
    if (arrow.type == ArrowType.GHOST) {
        drawPath(
            bodyPath,
            Color.White.copy(alpha = (0.45f + pulse * 0.3f) * alpha),
            style = Stroke(strokeW * 0.24f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 9f), 0f))
        )
    }

    // Arrowhead
    val tipLen = cell * 0.30f
    val tip = head + dirVec * (tipLen * 0.75f)
    val wingBack = head - dirVec * (tipLen * 0.55f)
    val wingSpread = cell * 0.30f
    val headPath = Path().apply {
        moveTo(wingBack.x + perpVec.x * wingSpread, wingBack.y + perpVec.y * wingSpread)
        lineTo(tip.x, tip.y)
        lineTo(wingBack.x - perpVec.x * wingSpread, wingBack.y - perpVec.y * wingSpread)
        close()
    }
    drawPath(headPath, baseColor.copy(alpha = alpha))
    drawPath(headPath, baseColor.copy(alpha = alpha), style = Stroke(strokeW * 0.30f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // DOUBLE arrow extra second chevron behind head when 2 charges remain!
    if (arrow.type == ArrowType.DOUBLE && arrow.chargesRemaining >= 2) {
        val backShift = dirVec * (-cell * 0.25f)
        val cTip = tip + backShift
        val cLeft = wingBack + perpVec * (wingSpread * 0.92f) + backShift
        val cRight = wingBack - perpVec * (wingSpread * 0.92f) + backShift
        val chev2 = Path().apply {
            moveTo(cLeft.x, cLeft.y)
            lineTo(cTip.x, cTip.y)
            lineTo(cRight.x, cRight.y)
        }
        drawPath(chev2, Color.White.copy(alpha = 0.85f * alpha), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }

    // Distinct crisp vector emblems for special arrow types
    when (arrow.type) {
        ArrowType.KEY -> {
            val r = strokeW * 0.36f
            drawCircle(Color(0xFF0A0A0A).copy(alpha = 0.96f * alpha), r * 1.30f, tail)
            drawCircle(Color(0xFFFFFFFF).copy(alpha = 0.85f * alpha), r * 1.30f, tail, style = Stroke(1.4.dp.toPx()))
            drawCircle(GoldStar.copy(alpha = alpha), r * 0.68f, Offset(tail.x - r * 0.24f, tail.y), style = Stroke(2.2.dp.toPx()))
            drawLine(
                GoldStar.copy(alpha = alpha),
                Offset(tail.x + r * 0.42f, tail.y),
                Offset(tail.x + r * 0.98f, tail.y),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                GoldStar.copy(alpha = alpha),
                Offset(tail.x + r * 0.85f, tail.y),
                Offset(tail.x + r * 0.85f, tail.y + r * 0.45f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        ArrowType.LOCKED -> {
            if (arrow.isLocked) {
                val badgePos = if (points.size >= 2) points[points.size / 2] else head
                val r = strokeW * 0.50f
                drawCircle(Color(0xFF0D0D0D).copy(alpha = 0.98f * alpha), r, badgePos)
                drawCircle(Color(0xFFFFFFFF).copy(alpha = 0.90f * alpha), r, badgePos, style = Stroke(1.8.dp.toPx()))
                // Vector padlock shackle
                val shW = r * 0.62f
                val shH = r * 0.56f
                drawArc(
                    color = Color(0xFFFFFFFF).copy(alpha = alpha),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(badgePos.x - shW / 2f, badgePos.y - shH * 0.95f),
                    size = Size(shW, shH),
                    style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                )
                // Vector padlock body
                val bodyW = r * 0.96f
                val bodyH = r * 0.68f
                drawRoundRect(
                    color = Color(0xFFFFFFFF).copy(alpha = alpha),
                    topLeft = Offset(badgePos.x - bodyW / 2f, badgePos.y - bodyH * 0.18f),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(r * 0.18f, r * 0.18f)
                )
                // Keyhole dot
                drawCircle(Color(0xFF0D0D0D).copy(alpha = alpha), r * 0.13f, Offset(badgePos.x, badgePos.y + bodyH * 0.18f))
            }
        }
        ArrowType.BOMB -> {
            val glowR = strokeW * (0.50f + pulse * 0.16f)
            drawCircle(Color(0xFFFFFFFF).copy(alpha = 0.30f * alpha), glowR, tail)
            drawCircle(Color(0xFF141414).copy(alpha = 0.96f * alpha), strokeW * 0.40f, tail)
            drawCircle(Color(0xFFFFFFFF).copy(alpha = alpha), strokeW * 0.34f, tail, style = Stroke(2.dp.toPx()))
            // Pulsing bright monochrome core + 4 spark ticks
            drawCircle(Color.White.copy(alpha = (0.80f + pulse * 0.20f) * alpha), strokeW * 0.16f, tail)
            val tickIn = strokeW * 0.40f
            val tickOut = strokeW * (0.58f + pulse * 0.08f)
            for (a in 0 until 4) {
                val rad = (a * 90.0 + 45.0) * PI / 180.0
                drawLine(
                    Color(0xFFFFFFFF).copy(alpha = 0.90f * alpha),
                    Offset(tail.x + cos(rad).toFloat() * tickIn, tail.y + sin(rad).toFloat() * tickIn),
                    Offset(tail.x + cos(rad).toFloat() * tickOut, tail.y + sin(rad).toFloat() * tickOut),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        ArrowType.TIMER -> {
            drawCircle(Color(0xFF121212).copy(alpha = 0.96f * alpha), strokeW * 0.48f, tail)
            drawCircle(Color(0xFFFFFFFF).copy(alpha = alpha), strokeW * 0.46f, tail, style = Stroke((cell * 0.04f).coerceIn(1.2f, 3.4f)))
            textPaint.textSize = (strokeW * 0.50f).coerceIn(10f, 22f)
            textPaint.color = Color.White.copy(alpha = alpha).toArgb()
            drawContext.canvas.nativeCanvas.drawText("+8", tail.x, tail.y + textPaint.textSize * 0.35f, textPaint)
        }
        ArrowType.DOUBLE -> {
            if (arrow.chargesRemaining >= 2) {
                drawCircle(Color.White.copy(alpha = 0.9f * alpha), strokeW * 0.22f, tail)
            }
        }
        else -> {
            drawCircle(Color.White.copy(alpha = 0.48f * alpha), strokeW * 0.18f, tail)
        }
    }
}

private fun DrawScope.drawRevealLane(
    arrow: ArrowPiece,
    rows: Int,
    cols: Int,
    originX: Float,
    originY: Float,
    cell: Float,
    phase: Float,
    color: Color
) {
    val dirVec = Offset(arrow.direction.dCol.toFloat(), arrow.direction.dRow.toFloat())
    val perpVec = Offset(-dirVec.y, dirVec.x)
    var r = arrow.head.row + arrow.direction.dRow
    var c = arrow.head.col + arrow.direction.dCol
    var step = 0
    while (r in 0 until rows && c in 0 until cols) {
        val center = cellCenter(r, c, originX, originY, cell)
        val localAlpha = (((sin((phase * 2.0 * PI) - step * 0.9) + 1.0) / 2.0).toFloat() * 0.7f + 0.15f)
        val h = cell * 0.18f
        val chev = Path().apply {
            moveTo(center.x - dirVec.x * h * 0.5f + perpVec.x * h, center.y - dirVec.y * h * 0.5f + perpVec.y * h)
            lineTo(center.x + dirVec.x * h * 0.75f, center.y + dirVec.y * h * 0.75f)
            lineTo(center.x - dirVec.x * h * 0.5f - perpVec.x * h, center.y - dirVec.y * h * 0.5f - perpVec.y * h)
        }
        drawPath(chev, color.copy(alpha = localAlpha), style = Stroke((cell * 0.08f).coerceIn(3f, 8f), cap = StrokeCap.Round, join = StrokeJoin.Round))
        r += arrow.direction.dRow
        c += arrow.direction.dCol
        step++
    }
}

private fun cellCenter(row: Int, col: Int, originX: Float, originY: Float, cell: Float): Offset =
    Offset(originX + (col + 0.5f) * cell, originY + (row + 0.5f) * cell)

private fun slidePathAlongDirection(
    path: List<GridPoint>,
    direction: Direction,
    originX: Float,
    originY: Float,
    cell: Float,
    travelPx: Float
): List<Offset> {
    val raw = path.map { cellCenter(it.row, it.col, originX, originY, cell) }
    val dirVec = Offset(direction.dCol.toFloat(), direction.dRow.toFloat())
    val extended = raw + (raw.last() + dirVec * (travelPx + cell * 2.6f))
    val cumLen = FloatArray(extended.size)
    for (i in 1 until extended.size) {
        cumLen[i] = cumLen[i - 1] + (extended[i] - extended[i - 1]).getDistance()
    }
    val totalBodyLen = cumLen[raw.lastIndex]

    fun sampleAt(dist: Float): Offset {
        val clamped = dist.coerceIn(0f, cumLen.last())
        for (i in 1 until extended.size) {
            if (clamped <= cumLen[i]) {
                val seg = (cumLen[i] - cumLen[i - 1]).coerceAtLeast(0.001f)
                val f = (clamped - cumLen[i - 1]) / seg
                return Offset(
                    extended[i - 1].x + (extended[i].x - extended[i - 1].x) * f,
                    extended[i - 1].y + (extended[i].y - extended[i - 1].y) * f
                )
            }
        }
        return extended.last()
    }

    val startDist = travelPx
    val endDist = travelPx + totalBodyLen
    val out = mutableListOf(sampleAt(startDist))
    for (i in 1 until extended.size - 1) {
        if (cumLen[i] > startDist && cumLen[i] < endDist) out.add(extended[i])
    }
    out.add(sampleAt(endDist))
    return out
}

private fun spawnSparks(
    particles: MutableList<SparkParticle>,
    origin: Offset,
    direction: Direction,
    cellSize: Float,
    color: Color,
    count: Int
) {
    val rng = Random(origin.x.toInt() * 31 + particles.size + count)
    val baseAngle = when (direction) {
        Direction.RIGHT -> 0f
        Direction.LEFT -> PI.toFloat()
        Direction.DOWN -> (PI / 2.0).toFloat()
        Direction.UP -> (-PI / 2.0).toFloat()
    }
    repeat(count) {
        val angle = baseAngle + (rng.nextFloat() - 0.5f) * 2.4f
        val speed = cellSize * (1.8f + rng.nextFloat() * 3.6f)
        particles.add(
            SparkParticle(
                x = origin.x + (rng.nextFloat() - 0.5f) * cellSize * 0.25f,
                y = origin.y + (rng.nextFloat() - 0.5f) * cellSize * 0.25f,
                vx = cos(angle) * speed,
                vy = sin(angle) * speed,
                life = 0f,
                maxLife = 0.34f + rng.nextFloat() * 0.34f,
                radius = (cellSize * 0.065f).coerceIn(3f, 8.5f),
                color = if (rng.nextFloat() < 0.32f) Color.White else color
            )
        )
    }
}

private fun hitTestArrow(
    boardState: BoardState,
    tap: Offset,
    origin: Offset,
    cellSize: Float
): ArrowPiece? {
    val col = ((tap.x - origin.x) / cellSize).toInt()
    val row = ((tap.y - origin.y) / cellSize).toInt()
    if (row in 0 until boardState.rows && col in 0 until boardState.cols) {
        val exact = boardState.arrows.find { GridPoint(row, col) in it.path }
        if (exact != null) return exact
    }
    val maxDist = cellSize * 0.54f
    var best: ArrowPiece? = null
    var bestDist = maxDist
    for (arrow in boardState.arrows) {
        for (pt in arrow.path) {
            val c = cellCenter(pt.row, pt.col, origin.x, origin.y, cellSize)
            val d = abs(tap.x - c.x) + abs(tap.y - c.y)
            if (d < bestDist) {
                bestDist = d
                best = arrow
            }
        }
    }
    return best
}

private fun lerpColor(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * f,
        green = a.green + (b.green - a.green) * f,
        blue = a.blue + (b.blue - a.blue) * f,
        alpha = a.alpha + (b.alpha - a.alpha) * f
    )
}
