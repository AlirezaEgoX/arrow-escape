package com.example.arrowescape.presentation.splash

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke

/**
 * Original pure black-and-white geometric emblem for STING GAMES.
 * Faceted diamond frame split by sharp twin wing blades and a central stinger spire.
 */
@Composable
fun StingGamesEmblem(
    modifier: Modifier = Modifier,
    color: Color = Color(0xFFFFFFFF),
    secondaryColor: Color = Color(0xFFB3B3B3),
    spineColor: Color = Color(0xFF000000),
    revealProgress: Float = 1f,
    sweepProgress: Float = -1f
) {
    Canvas(modifier = modifier) {
        drawStingGamesEmblem(
            color = color,
            secondaryColor = secondaryColor,
            spineColor = spineColor,
            reveal = revealProgress.coerceIn(0f, 1f),
            sweep = sweepProgress
        )
    }
}

internal fun DrawScope.drawStingGamesEmblem(
    color: Color,
    secondaryColor: Color,
    spineColor: Color = Color(0xFF000000),
    reveal: Float,
    sweep: Float = -1f
) {
    if (reveal <= 0.01f) return
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = size.minDimension * 0.44f

    // Staggered phase progress for crisp handcrafted assembly
    val frameT = ((reveal - 0.00f) / 0.52f).coerceIn(0f, 1f)
    val wingT = ((reveal - 0.22f) / 0.50f).coerceIn(0f, 1f)
    val stingerT = ((reveal - 0.35f) / 0.65f).coerceIn(0f, 1f)
    val easedFrame = 1f - (1f - frameT) * (1f - frameT)
    val easedWing = 1f - (1f - wingT) * (1f - wingT) * (1f - wingT)
    val easedStinger = 1f - (1f - stingerT) * (1f - stingerT) * (1f - stingerT)

    // Outer broken diamond perimeter
    val outerTop = Offset(cx, cy - r)
    val outerRight = Offset(cx + r * 0.88f, cy - r * 0.06f)
    val outerBottom = Offset(cx, cy + r)
    val outerLeft = Offset(cx - r * 0.88f, cy - r * 0.06f)

    val frameStroke = (r * 0.068f).coerceAtLeast(1.8f)
    val frameSpread = 0.86f + 0.14f * easedFrame
    val framePath = Path().apply {
        // Upper right chevron
        moveTo(cx + r * 0.16f * frameSpread, outerTop.y + r * 0.11f)
        lineTo(cx + (outerRight.x - cx) * frameSpread, outerRight.y)
        lineTo(cx + r * 0.24f * frameSpread, outerBottom.y - r * 0.26f)
        // Upper left chevron
        moveTo(cx - r * 0.16f * frameSpread, outerTop.y + r * 0.11f)
        lineTo(cx + (outerLeft.x - cx) * frameSpread, outerLeft.y)
        lineTo(cx - r * 0.24f * frameSpread, outerBottom.y - r * 0.26f)
    }
    if (easedFrame > 0.01f) {
        drawPath(
            path = framePath,
            color = secondaryColor.copy(alpha = 0.90f * easedFrame),
            style = Stroke(width = frameStroke, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        )
        // Subtle inner diamond accent corners
        val innerR = r * 0.56f * frameSpread
        val accentStroke = (frameStroke * 0.48f).coerceAtLeast(1f)
        drawLine(
            color = secondaryColor.copy(alpha = 0.32f * easedFrame),
            start = Offset(cx, cy - innerR * 1.15f),
            end = Offset(cx, cy - innerR * 0.78f),
            strokeWidth = accentStroke,
            cap = StrokeCap.Round
        )
    }

    // Twin razor wing facets sliding cleanly into position
    val wingSlide = (1f - easedWing) * r * 0.28f
    val leftWing = Path().apply {
        moveTo(cx - r * 0.62f - wingSlide, cy - r * 0.04f)
        lineTo(cx - r * 0.14f - wingSlide * 0.35f, cy - r * 0.34f)
        lineTo(cx - r * 0.26f - wingSlide * 0.5f, cy + r * 0.18f)
        close()
    }
    val rightWing = Path().apply {
        moveTo(cx + r * 0.62f + wingSlide, cy - r * 0.04f)
        lineTo(cx + r * 0.14f + wingSlide * 0.35f, cy - r * 0.34f)
        lineTo(cx + r * 0.26f + wingSlide * 0.5f, cy + r * 0.18f)
        close()
    }
    if (easedWing > 0.01f) {
        drawPath(leftWing, color.copy(alpha = 0.92f * easedWing))
        drawPath(rightWing, color.copy(alpha = 0.92f * easedWing))
    }

    // Central sharp stinger dart descending into lock
    val stingerDrop = (1f - easedStinger) * r * 0.18f
    val stinger = Path().apply {
        moveTo(cx, cy - r * 0.92f - stingerDrop)
        lineTo(cx + r * 0.20f, cy - r * 0.12f)
        lineTo(cx, cy + r * 0.96f + stingerDrop * 0.5f)
        lineTo(cx - r * 0.20f, cy - r * 0.12f)
        close()
    }
    if (easedStinger > 0.01f) {
        drawPath(stinger, color.copy(alpha = easedStinger))

        // Subtle spine cut inside stinger for depth
        drawLine(
            color = spineColor.copy(alpha = 0.80f * easedStinger),
            start = Offset(cx, cy - r * 0.50f),
            end = Offset(cx, cy + r * 0.42f),
            strokeWidth = (r * 0.048f).coerceAtLeast(1.2f),
            cap = StrokeCap.Round
        )
    }

    // Sleek monochrome diagonal specular light sweep across emblem
    if (sweep in 0f..1f) {
        val sx = (sweep * 1.9f - 0.45f) * size.width
        val band = size.width * 0.30f
        val sweepBrush = Brush.linearGradient(
            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent),
            start = Offset(sx - band, 0f),
            end = Offset(sx + band, size.height)
        )
        drawPath(stinger, brush = sweepBrush)
        drawPath(leftWing, brush = sweepBrush)
        drawPath(rightWing, brush = sweepBrush)
        drawPath(
            framePath,
            brush = sweepBrush,
            style = Stroke(width = frameStroke * 1.1f, cap = StrokeCap.Square, join = StrokeJoin.Miter)
        )
    }
}

