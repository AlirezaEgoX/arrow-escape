package com.example.arrowescape.core

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.R
import com.example.arrowescape.domain.ProgressionCalculator
import java.io.File
import java.io.FileOutputStream

/**
 * Renders branded high-resolution shareable result cards (PNG) locally
 * and opens Android's native share sheet via FileProvider.
 */
object ShareCardGenerator {

    fun shareLevelResult(
        context: Context,
        title: String,
        subtitle: String,
        stars: Int,
        moves: Int,
        timeSec: Int,
        badgeLabel: String
    ) {
        try {
            val bitmap = renderCardBitmap(
                title = title,
                subtitle = subtitle,
                stars = stars.coerceIn(0, 3),
                primaryStat = ProgressionCalculator.formatDuration(timeSec.toLong()),
                primaryStatLabel = "TIME",
                secondaryStat = moves.toString(),
                secondaryStatLabel = "MOVES",
                badgeLabel = badgeLabel
            )
            shareBitmap(
                context = context,
                bitmap = bitmap,
                fileName = "arrow_escape_result.png",
                shareText = "$title — $subtitle | ${ProgressionCalculator.formatDuration(timeSec.toLong())} · $moves moves · ★$stars/3"
            )
        } catch (_: Exception) {
            sharePlainText(context, "$title — $subtitle")
        }
    }

    fun shareAchievement(
        context: Context,
        achievementTitle: String,
        achievementDesc: String,
        totalLevels: Int
    ) {
        try {
            val bitmap = renderCardBitmap(
                title = "ARROW ESCAPE",
                subtitle = achievementTitle,
                stars = 3,
                primaryStat = totalLevels.toString(),
                primaryStatLabel = "CLEARED",
                secondaryStat = "★",
                secondaryStatLabel = "BADGE",
                badgeLabel = achievementDesc.take(36)
            )
            shareBitmap(
                context = context,
                bitmap = bitmap,
                fileName = "arrow_escape_badge.png",
                shareText = "Unlocked \"$achievementTitle\" in Arrow Escape! ($totalLevels levels cleared)"
            )
        } catch (_: Exception) {
            sharePlainText(context, "Unlocked \"$achievementTitle\" in Arrow Escape!")
        }
    }

    fun shareDailySummary(
        context: Context,
        title: String,
        dateKey: String,
        currentStreak: Int,
        bestStreak: Int,
        totalCleared: Int
    ) {
        try {
            val bitmap = renderCardBitmap(
                title = title,
                subtitle = "DAILY $dateKey",
                stars = 3,
                primaryStat = currentStreak.toString(),
                primaryStatLabel = "STREAK",
                secondaryStat = bestStreak.toString(),
                secondaryStatLabel = "BEST",
                badgeLabel = "$totalCleared LEVELS CLEARED"
            )
            shareBitmap(
                context = context,
                bitmap = bitmap,
                fileName = "arrow_escape_daily.png",
                shareText = "$title — Daily $dateKey cleared! Streak: $currentStreak (Best: $bestStreak)"
            )
        } catch (_: Exception) {
            sharePlainText(context, "$title — Daily $dateKey cleared! Streak: $currentStreak")
        }
    }

    fun inviteFriends(context: Context, appTitle: String, levelsCleared: Int) {
        val text = if (levelsCleared > 0) {
            "I've cleared $levelsCleared levels in $appTitle! Can you escape the maze faster?"
        } else {
            "Try $appTitle — a pure monochrome offline arrow puzzle with 600 validated levels!"
        }
        sharePlainText(context, text)
    }

    private fun shareBitmap(
        context: Context,
        bitmap: Bitmap,
        fileName: String,
        shareText: String
    ) {
        val dir = File(context.cacheDir, "share_cards").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, shareText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.share_chooser_title))
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun sharePlainText(context: Context, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, context.getString(R.string.share_chooser_title))
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun renderCardBitmap(
        title: String,
        subtitle: String,
        stars: Int,
        primaryStat: String,
        primaryStatLabel: String,
        secondaryStat: String,
        secondaryStatLabel: String,
        badgeLabel: String
    ): Bitmap {
        val width = 960
        val height = 1120
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Pure Black & White monochrome backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(0xFF000000.toInt(), 0xFF121212.toInt(), 0xFF000000.toInt()),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle monochrome ambient rings
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x18FFFFFF
        }
        canvas.drawCircle(width * 0.85f, height * 0.16f, 240f, glowPaint)
        glowPaint.color = 0x12FFFFFF
        canvas.drawCircle(width * 0.15f, height * 0.84f, 260f, glowPaint)

        // Inner card frame
        val cardRect = RectF(64f, 76f, width - 64f, height - 76f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF111111.toInt() }
        canvas.drawRoundRect(cardRect, 56f, 56f, cardPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = 0x66FFFFFF
        }
        canvas.drawRoundRect(cardRect, 56f, 56f, borderPaint)

        // Crisp white arrow glyph
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            strokeWidth = 22f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            style = Paint.Style.STROKE
        }
        val cx = width / 2f
        canvas.drawLine(cx - 80f, 250f, cx + 65f, 250f, arrowPaint)
        canvas.drawLine(cx + 25f, 210f, cx + 70f, 250f, arrowPaint)
        canvas.drawLine(cx + 25f, 290f, cx + 70f, 250f, arrowPaint)

        // Brand title
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB5B5B5.toInt()
            textSize = 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.16f
        }
        canvas.drawText(title, cx, 390f, brandPaint)

        // Subtitle (level / challenge)
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 68f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(subtitle, cx, 495f, subPaint)

        // Stars
        val starText = buildString {
            repeat(stars) { append("★ ") }
            repeat(3 - stars) { append("☆ ") }
        }.trim()
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 78f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(starText, cx, 610f, starPaint)

        // Stat pills
        val statBox1 = RectF(130f, 690f, 455f, 845f)
        val statBox2 = RectF(505f, 690f, 830f, 845f)
        val statBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF050505.toInt() }
        canvas.drawRoundRect(statBox1, 32f, 32f, statBg)
        canvas.drawRoundRect(statBox2, 32f, 32f, statBg)
        val statBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0x33FFFFFF
        }
        canvas.drawRoundRect(statBox1, 32f, 32f, statBorder)
        canvas.drawRoundRect(statBox2, 32f, 32f, statBorder)

        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 54f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8C8C8C.toInt()
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            letterSpacing = 0.12f
        }
        canvas.drawText(primaryStat, statBox1.centerX(), 765f, valuePaint)
        canvas.drawText(primaryStatLabel, statBox1.centerX(), 812f, labelPaint)

        valuePaint.color = 0xFFD9D9D9.toInt()
        canvas.drawText(secondaryStat, statBox2.centerX(), 765f, valuePaint)
        canvas.drawText(secondaryStatLabel, statBox2.centerX(), 812f, labelPaint)

        // Badge pill
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE6E6E6.toInt()
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(badgeLabel, cx, 948f, badgePaint)

        return bitmap
    }
}
