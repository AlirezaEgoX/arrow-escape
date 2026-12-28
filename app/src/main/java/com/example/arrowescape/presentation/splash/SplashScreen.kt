package com.example.arrowescape.presentation.splash

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.arrowescape.core.LocalAppStrings
import com.example.arrowescape.presentation.GameViewModel
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class KineticShard(
    val angleRad: Float,
    val distFrac: Float,
    val lengthDp: Float,
    val thicknessDp: Float,
    val shade: Color,
    val delayFrac: Float
)

/**
 * Kinetic 4.0-second pure black-and-white game-studio motion-graphics title card for STING GAMES.
 *
 * Timeline:
 * - 0.00–0.45 s: Center hairline laser beam opens across void black + anticipation sweep cue
 * - 0.45–1.25 s: Angled monochrome kinetic bar slashes cut in, corner brackets lock, radial shards burst
 * - 1.25–1.85 s: StingGamesEmblem snaps into lock with crisp 2-frame invert flash, shockwave ring & synth chime
 * - 1.85–2.75 s: Kinetic split wordmark slam ("STING" / "GAMES" converging; unified reveal for RTL) & rules
 * - 2.75–3.55 s: Confident studio hold with diagonal specular sheen & live initialization progress hairline
 * - 3.55–4.00 s: Vertical shutter wipe exit straight into required Name Gate (1st launch) or Main Menu
 *
 * Strictly monochrome (#000000–#FFFFFF) and respects system reduced-motion & SFX mute toggle.
 */
@Composable
fun SplashScreen(
    viewModel: GameViewModel,
    onNavigateToMenu: () -> Unit,
    onNavigateToOnboarding: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val hasCompletedOnboarding by viewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()
    val isInitialized by viewModel.isInitialized.collectAsStateWithLifecycle()
    val startupProgress by viewModel.startupProgress.collectAsStateWithLifecycle()
    val startupError by viewModel.startupError.collectAsStateWithLifecycle()

    // Prevent hardware back from leaving the studio intro mid-sequence
    BackHandler(enabled = true) {}

    val reducedMotion = remember {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }

    val shards = remember {
        val rng = Random(8412)
        val shades = listOf(Color(0xFFFFFFFF), Color(0xFFE0E0E0), Color(0xFFB3B3B3), Color(0xFF7D7D7D))
        List(32) { idx ->
            KineticShard(
                angleRad = (idx.toFloat() / 32f) * (2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.14f,
                distFrac = 0.24f + rng.nextFloat() * 0.34f,
                lengthDp = 10f + rng.nextFloat() * 24f,
                thicknessDp = 1.2f + rng.nextFloat() * 1.8f,
                shade = shades[rng.nextInt(shades.size)],
                delayFrac = rng.nextFloat() * 0.18f
            )
        }
    }

    // Core motion-graphics choreography tracks
    val beamOpen = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val slashProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val bracketLock = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val emblemReveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val emblemScale = remember { Animatable(if (reducedMotion) 1f else 0.72f) }
    val impactRing = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val shardBurst = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val wordSlam = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val ruleExpand = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val metaAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val sweep = remember { Animatable(if (reducedMotion) -1f else 0f) }
    val exitShutter = remember { Animatable(0f) }
    val progressAnim = remember { Animatable(0f) }

    var invertFlash by remember { mutableStateOf(false) }
    var animDone by remember { mutableStateOf(reducedMotion) }
    var navigated by remember { mutableStateOf(false) }

    LaunchedEffect(startupProgress) {
        progressAnim.animateTo(
            targetValue = startupProgress.coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = if (reducedMotion) 60 else 220, easing = FastOutSlowInEasing)
        )
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            delay(300L)
            animDone = true
            return@LaunchedEffect
        }
        val razorEase = CubicBezierEasing(0.12f, 1f, 0.24f, 1f)
        val snapEase = CubicBezierEasing(0.16f, 1f, 0.30f, 1f)
        val exitEase = CubicBezierEasing(0.65f, 0f, 0.85f, 0.35f)

        // 0.00–0.45 s: Center horizontal laser beam opens across void black + anticipation sweep
        launch {
            viewModel.soundEngine.playStudioIntroSweep()
            beamOpen.animateTo(1f, tween(460, easing = razorEase))
        }

        // 0.45–1.25 s: Angled kinetic bar slashes + studio frame brackets lock in
        launch {
            delay(430L)
            viewModel.soundEngine.playStudioIntroLockTick(0.92)
            slashProgress.animateTo(1f, tween(760, easing = razorEase))
        }
        launch {
            delay(620L)
            bracketLock.animateTo(1f, tween(560, easing = snapEase))
        }
        launch {
            delay(760L)
            viewModel.soundEngine.playStudioIntroLockTick(1.18)
            emblemReveal.animateTo(1f, tween(520, easing = razorEase))
        }

        // 1.25–1.85 s: Emblem snaps into lock + 2-frame stark B&W invert flash + shockwave + synth chime!
        launch {
            delay(1240L)
            viewModel.soundEngine.playStudioIntroChime()
            invertFlash = true
            delay(55L)
            invertFlash = false
            delay(38L)
            invertFlash = true
            delay(32L)
            invertFlash = false
        }
        launch {
            delay(1220L)
            emblemScale.animateTo(1.12f, tween(130, easing = snapEase))
            emblemScale.animateTo(1.0f, tween(420, easing = razorEase))
        }
        launch {
            delay(1240L)
            impactRing.animateTo(1f, tween(680, easing = razorEase))
        }
        launch {
            delay(1240L)
            shardBurst.animateTo(1f, tween(620, easing = razorEase))
        }

        // 1.85–2.75 s: Split kinetic wordmark slam ("STING" / "GAMES") + flanking rules + micro-labels
        launch {
            delay(1800L)
            ruleExpand.animateTo(1f, tween(540, easing = razorEase))
        }
        launch {
            delay(1860L)
            wordSlam.animateTo(1f, tween(620, easing = razorEase))
        }
        launch {
            delay(2320L)
            metaAlpha.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
        }

        // 2.75–3.55 s: Confident hold with diagonal specular sheen pass
        launch {
            delay(2680L)
            sweep.animateTo(1f, tween(760, easing = LinearEasing))
        }

        // 3.55–4.00 s: Crisp vertical shutter close/wipe exit
        delay(3540L)
        exitShutter.animateTo(1f, tween(460, easing = exitEase))
        animDone = true
    }

    LaunchedEffect(animDone, isInitialized, hasCompletedOnboarding, startupError) {
        val onboardingDone = hasCompletedOnboarding
        if (!navigated && animDone && isInitialized && onboardingDone != null && startupError == null) {
            navigated = true
            if (!onboardingDone) {
                onNavigateToOnboarding()
            } else {
                onNavigateToMenu()
            }
        }
    }

    val bgColor = if (invertFlash) Color(0xFFFFFFFF) else Color(0xFF000000)
    val fgColor = if (invertFlash) Color(0xFF000000) else Color(0xFFFFFFFF)
    val secondaryColor = if (invertFlash) Color(0xFF333333) else Color(0xFFA8A8A8)
    val mutedColor = if (invertFlash) Color(0xFF555555) else Color(0xFF8C8C8C)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .testTag("studio_intro_screen"),
        contentAlignment = Alignment.Center
    ) {
        // Motion-graphics background layer: hairline beam, angled bar slashes, brackets, shockwave & shards
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.43f
            val minDim = size.minDimension

            // Soft monochrome core glow behind locked emblem
            if (!invertFlash && emblemReveal.value > 0.05f) {
                val haloR = minDim * 0.50f * (0.65f + emblemReveal.value * 0.35f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0x20FFFFFF), Color(0x06FFFFFF), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = haloR
                    ),
                    center = Offset(cx, cy),
                    radius = haloR
                )
            }

            // Phase 1: Center horizontal hairline laser beam opening outward
            val beam = beamOpen.value
            if (!reducedMotion && beam > 0.01f && wordSlam.value < 0.85f) {
                val beamFade = (1f - (wordSlam.value - 0.15f).coerceAtLeast(0f) / 0.70f).coerceIn(0f, 1f)
                val halfLen = (size.width * 0.5f) * beam
                val beamStroke = (2.8.dp.toPx() * (1f - beam * 0.62f)).coerceAtLeast(0.8f)
                drawLine(
                    color = fgColor.copy(alpha = 0.85f * beamFade),
                    start = Offset(cx - halfLen, cy),
                    end = Offset(cx + halfLen, cy),
                    strokeWidth = beamStroke,
                    cap = StrokeCap.Square
                )
            }

            // Phase 2: Angled razor-sharp kinetic bar slashes sweeping across frame
            val sp = slashProgress.value
            if (!reducedMotion && sp in 0.01f..0.99f) {
                val slashAlpha = sin(sp * PI.toFloat()).coerceIn(0f, 1f) * 0.72f
                val travel = (sp - 0.5f) * size.width * 1.45f
                rotate(-28f, pivot = Offset(cx, cy)) {
                    drawRect(
                        color = fgColor.copy(alpha = slashAlpha),
                        topLeft = Offset(cx + travel - 24.dp.toPx(), cy - size.height * 0.75f),
                        size = Size(3.dp.toPx(), size.height * 1.5f)
                    )
                    drawRect(
                        color = secondaryColor.copy(alpha = slashAlpha * 0.55f),
                        topLeft = Offset(cx - travel + 14.dp.toPx(), cy - size.height * 0.75f),
                        size = Size(1.5.dp.toPx(), size.height * 1.5f)
                    )
                }
            }

            // Precision corner studio framing brackets snapping inward
            val bl = bracketLock.value
            if (bl > 0.01f) {
                val insetBase = 26.dp.toPx()
                val slideOffset = (1f - bl) * 44.dp.toPx()
                val arm = 22.dp.toPx()
                val bw = 1.6.dp.toPx()
                val ba = 0.36f * bl
                val left = insetBase - slideOffset
                val right = size.width - insetBase + slideOffset
                val top = insetBase + 18.dp.toPx() - slideOffset * 0.6f
                val bottom = size.height - insetBase - 18.dp.toPx() + slideOffset * 0.6f
                val bCol = fgColor.copy(alpha = ba)

                // Top-left
                drawLine(bCol, Offset(left, top + arm), Offset(left, top), bw, StrokeCap.Square)
                drawLine(bCol, Offset(left, top), Offset(left + arm, top), bw, StrokeCap.Square)
                // Top-right
                drawLine(bCol, Offset(right - arm, top), Offset(right, top), bw, StrokeCap.Square)
                drawLine(bCol, Offset(right, top), Offset(right, top + arm), bw, StrokeCap.Square)
                // Bottom-left
                drawLine(bCol, Offset(left, bottom - arm), Offset(left, bottom), bw, StrokeCap.Square)
                drawLine(bCol, Offset(left, bottom), Offset(left + arm, bottom), bw, StrokeCap.Square)
                // Bottom-right
                drawLine(bCol, Offset(right - arm, bottom), Offset(right, bottom), bw, StrokeCap.Square)
                drawLine(bCol, Offset(right, bottom), Offset(right, bottom - arm), bw, StrokeCap.Square)
            }

            // Phase 3: Double shockwave ring on emblem lock-in
            val ringT = impactRing.value
            if (!reducedMotion && ringT in 0.01f..0.99f) {
                val waveAlpha = (1f - ringT) * (1f - ringT) * 0.68f
                val waveR = minDim * (0.12f + ringT * 0.44f)
                drawCircle(
                    color = fgColor.copy(alpha = waveAlpha),
                    radius = waveR,
                    center = Offset(cx, cy),
                    style = Stroke(width = (3.4.dp.toPx() * (1f - ringT)).coerceAtLeast(0.8f))
                )
                val diamondR = minDim * (0.10f + ringT * 0.28f)
                val diamondPath = Path().apply {
                    moveTo(cx, cy - diamondR)
                    lineTo(cx + diamondR, cy)
                    lineTo(cx, cy + diamondR)
                    lineTo(cx - diamondR, cy)
                    close()
                }
                drawPath(
                    diamondPath,
                    color = secondaryColor.copy(alpha = waveAlpha * 0.65f),
                    style = Stroke(width = (2.dp.toPx() * (1f - ringT)).coerceAtLeast(0.6f), join = StrokeJoin.Miter)
                )
            }

            // Radial crisp geometric impact shards
            val sb = shardBurst.value
            if (!reducedMotion && sb in 0.01f..0.99f) {
                for (shard in shards) {
                    val localT = ((sb - shard.delayFrac) / (1f - shard.delayFrac)).coerceIn(0f, 1f)
                    if (localT in 0.01f..0.98f) {
                        val r0 = minDim * (0.09f + localT * shard.distFrac)
                        val r1 = r0 + shard.lengthDp.dp.toPx() * (1f - localT * 0.55f)
                        val sx = cx + cos(shard.angleRad) * r0
                        val sy = cy + sin(shard.angleRad) * r0
                        val ex = cx + cos(shard.angleRad) * r1
                        val ey = cy + sin(shard.angleRad) * r1
                        val sa = (1f - localT) * (1f - localT) * 0.85f
                        drawLine(
                            color = (if (invertFlash) Color.Black else shard.shade).copy(alpha = sa),
                            start = Offset(sx, sy),
                            end = Offset(ex, ey),
                            strokeWidth = shard.thicknessDp.dp.toPx(),
                            cap = StrokeCap.Square
                        )
                    }
                }
            }
        }

        // Studio centerpiece emblem + kinetic split wordmark + loading line
        val contentAlpha = (1f - exitShutter.value * 1.15f).coerceIn(0f, 1f)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 28.dp)
                .alpha(contentAlpha)
                .scale(1f - exitShutter.value * 0.04f)
        ) {
            Box(
                modifier = Modifier
                    .size(164.dp)
                    .scale(emblemScale.value),
                contentAlignment = Alignment.Center
            ) {
                StingGamesEmblem(
                    modifier = Modifier.fillMaxSize(),
                    color = fgColor,
                    secondaryColor = secondaryColor,
                    spineColor = bgColor,
                    revealProgress = emblemReveal.value,
                    sweepProgress = if (!reducedMotion && !invertFlash && sweep.value in 0.01f..0.99f) sweep.value else -1f
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Expanding upper hairline divider
            Box(
                modifier = Modifier
                    .width(236.dp * ruleExpand.value.coerceIn(0f, 1f))
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, fgColor.copy(alpha = 0.88f), Color.Transparent)
                        )
                    )
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Kinetic split typographic slam ("STING" / "GAMES") for LTR; smooth unified slam for RTL
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!strings.isRtl && strings.studioName.contains(" ")) {
                    val parts = strings.studioName.split(" ", limit = 2)
                    val slamT = wordSlam.value
                    val slidePx = ((1f - slamT) * 96f).roundToInt()
                    val dynTracking = if (reducedMotion) 5.5.sp else (12f - 6.5f * slamT).sp
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.alpha(slamT.coerceIn(0f, 1f))
                    ) {
                        Text(
                            text = parts[0],
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = dynTracking
                            ),
                            color = fgColor,
                            modifier = Modifier.offset { IntOffset(-slidePx, 0) }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = parts[1],
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Light,
                                letterSpacing = dynTracking
                            ),
                            color = secondaryColor,
                            modifier = Modifier.offset { IntOffset(slidePx, 0) }
                        )
                    }
                } else {
                    Text(
                        text = strings.studioName,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                        color = fgColor,
                        modifier = Modifier
                            .alpha(wordSlam.value.coerceIn(0f, 1f))
                            .scale(0.92f + 0.08f * wordSlam.value)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Expanding lower hairline divider
            Box(
                modifier = Modifier
                    .width(236.dp * ruleExpand.value.coerceIn(0f, 1f))
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, fgColor.copy(alpha = 0.58f), Color.Transparent)
                        )
                    )
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Micro studio presentation credits
            Text(
                text = "PRESENTS  ·  ${strings.appTitle}",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    letterSpacing = if (strings.isRtl) 0.sp else 3.2.sp
                ),
                color = mutedColor,
                modifier = Modifier.alpha(metaAlpha.value)
            )

            Spacer(modifier = Modifier.height(42.dp))

            if (startupError != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = strings.startupErrorTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryColor
                    )
                    Button(
                        onClick = { viewModel.retryStartup() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = fgColor,
                            contentColor = bgColor
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("startup_retry_button")
                    ) {
                        Text(strings.retry, fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                // Live initialization hairline bound directly to real async hydration progress
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.alpha(metaAlpha.value.coerceAtLeast(if (reducedMotion) 1f else 0.22f))
                ) {
                    Box(
                        modifier = Modifier
                            .width(164.dp)
                            .height(2.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (invertFlash) Color(0xFFD0D0D0) else Color(0xFF262626))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progressAnim.value.coerceIn(0f, 1f))
                                .background(fgColor)
                        )
                    }
                    Spacer(modifier = Modifier.height(9.dp))
                    Text(
                        text = strings.startupLoadingLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            letterSpacing = if (strings.isRtl) 0.sp else 2.5.sp,
                            fontSize = 10.sp
                        ),
                        color = mutedColor
                    )
                }
            }
        }

        // Phase 6: Crisp vertical cinema shutter exit bars
        if (exitShutter.value > 0.01f) {
            val shutterFrac = exitShutter.value.coerceIn(0f, 1f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val h = size.height * 0.51f * shutterFrac
                drawRect(color = Color(0xFF000000), topLeft = Offset.Zero, size = Size(size.width, h))
                drawRect(
                    color = Color(0xFF000000),
                    topLeft = Offset(0f, size.height - h),
                    size = Size(size.width, h + 1f)
                )
            }
        }
    }
}
