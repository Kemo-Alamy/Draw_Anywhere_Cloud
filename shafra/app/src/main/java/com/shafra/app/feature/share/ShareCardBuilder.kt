package com.shafra.app.feature.share

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.shafra.app.feature.admin.DEFAULT_UPDATE_URL
import com.shafra.app.feature.dailyriddle.domain.AttemptStatus
import com.shafra.app.feature.dailyriddle.domain.DailyProgress
import com.shafra.app.feature.dailyriddle.domain.Riddle
import java.io.File
import java.io.FileOutputStream

object ShareCardBuilder {

    private fun difficultyLabel(difficulty: Int): String = when (difficulty) {
        2 -> "متوسط"
        3 -> "فوق المتوسط"
        4 -> "صعب"
        5 -> "صعب نار 🔥"
        else -> "تحدي"
    }

    fun formatSpoilerFreeText(progress: DailyProgress, riddle: Riddle? = null): String {
        val dots = buildString {
            for (i in 0 until 3) {
                when {
                    i < progress.guesses.size - 1 -> append("🟣")
                    i == progress.guesses.size - 1 && progress.status == AttemptStatus.SOLVED -> append("🟡")
                    i < progress.guesses.size -> append("🔴")
                    else -> append("⚫")
                }
            }
        }

        val statusLine = when (progress.status) {
            AttemptStatus.SOLVED -> "✅ فكّيت الشفرة من المحاولة ${progress.guesses.size}/3"
            AttemptStatus.FAILED -> "❌ قُفلت عليا النهارده (3/3)"
            AttemptStatus.IN_PROGRESS -> "⏳ لسه بحاول أفك الشفرة"
        }

        val teaser = if (riddle != null) {
            "\n\n❓ لغز اليوم (#${riddle.index} • ${difficultyLabel(riddle.difficulty)}):\n\"${riddle.question}\""
        } else {
            ""
        }

        return """
            🔮 Shafra — لغز #${progress.riddleIndex}
            $dots
            $statusLine
            🔥 سلسلتي: ${progress.currentStreak} يوم$teaser

            تفتكر هتعرف تحله؟ حمّل التطبيق وجرّب قبل الفجر 👇
            $DEFAULT_UPDATE_URL
        """.trimIndent()
    }

    fun formatChallengeText(riddle: Riddle, progress: DailyProgress): String {
        return """
            🔥 تتحداّني تحل لغز النهارده في Shafra؟
            📌 لغز #${riddle.index} • ${difficultyLabel(riddle.difficulty)}

            "${riddle.question}"

            أنا سلسلتي وصلت ${progress.currentStreak} يوم — حمّل التطبيق ووريني شطارتك قبل الفجر 👇
            $DEFAULT_UPDATE_URL
        """.trimIndent()
    }

    fun renderTeaserBitmap(riddle: Riddle, progress: DailyProgress, includeQuestion: Boolean): Bitmap {
        val width = 1080
        val height = 1080
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Cosmic background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                intArrayOf(
                    Color.parseColor("#1A0E38"),
                    Color.parseColor("#0B0617"),
                    Color.parseColor("#1F0B3A")
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Ambient glow circle
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#309B4DFF")
        }
        canvas.drawCircle(width / 2f, 440f, 340f, glowPaint)

        // Outer gold border card
        val cardRect = RectF(56f, 56f, width - 56f, height - 56f)
        val cardBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6180F30")
        }
        canvas.drawRoundRect(cardRect, 52f, 52f, cardBg)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                Color.parseColor("#F5B82E"),
                Color.parseColor("#9B4DFF"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, 52f, 52f, borderPaint)

        // Header title
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5B82E")
            textSize = 68f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Shafra 🔮", width / 2f, 175f, titlePaint)

        // Badge pill
        val badgeText = "لغز #${riddle.index}  •  ${difficultyLabel(riddle.difficulty)}"
        val badgeRect = RectF(width / 2f - 280f, 215f, width / 2f + 280f, 285f)
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#33F5B82E")
        }
        canvas.drawRoundRect(badgeRect, 35f, 35f, badgeBg)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5B82E")
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(badgeText, width / 2f, 262f, badgePaint)

        // Center content (either riddle question teaser or spoiler-free status)
        val centerText = if (includeQuestion) {
            riddle.question
        } else {
            when (progress.status) {
                AttemptStatus.SOLVED -> "فكّيت الشفرة من المحاولة ${progress.guesses.size} من 3!"
                AttemptStatus.FAILED -> "اتقفلت عليا النهارده.. تعرف تحلها أنت؟"
                AttemptStatus.IN_PROGRESS -> "لسه بحاول أفك الشفرة.. جرّب حظك!"
            }
        }

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F2EFF8")
            textSize = if (includeQuestion && centerText.length > 120) 44f else 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val textWidth = (width - 210)
        val layout = StaticLayout.Builder
            .obtain(centerText, 0, centerText.length, textPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(12f, 1.15f)
            .build()

        canvas.save()
        val textTop = 520f - (layout.height / 2f)
        canvas.translate(105f, textTop.coerceAtLeast(320f))
        layout.draw(canvas)
        canvas.restore()

        // Attempt dots
        val dotY = 765f
        val spacing = 74f
        val startX = (width / 2f) - spacing
        for (i in 0 until 3) {
            val dotColor = when {
                i < progress.guesses.size - 1 -> Color.parseColor("#9B4DFF")
                i == progress.guesses.size - 1 && progress.status == AttemptStatus.SOLVED -> Color.parseColor("#F5B82E")
                i < progress.guesses.size -> Color.parseColor("#F43F5E")
                else -> Color.parseColor("#3D246E")
            }
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor }
            canvas.drawCircle(startX + i * spacing, dotY, 22f, dotPaint)
        }

        // Streak & CTA
        val streakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F2EFF8")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("🔥 السلسلة: ${progress.currentStreak} يوم  •  تحدّى عقلك قبل الفجر", width / 2f, 865f, streakPaint)

        // Footer download link
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C291FF")
            textSize = 27f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("حمّل Shafra الآن: $DEFAULT_UPDATE_URL", width / 2f, 955f, footerPaint)

        return bitmap
    }

    private fun shareBitmapWithText(context: Context, bitmap: Bitmap, caption: String, chooserTitle: String) {
        val uri = runCatching {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            val file = File(dir, "shafra_card.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        }.getOrNull()

        val intent = if (uri != null) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, caption)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, caption)
            }
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun share(context: Context, progress: DailyProgress, riddle: Riddle? = null) {
        val text = formatSpoilerFreeText(progress)
        if (riddle != null) {
            val bitmap = renderTeaserBitmap(riddle, progress, includeQuestion = false)
            shareBitmapWithText(context, bitmap, text, "شارك نتيجتك بدون حرق")
        } else {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, "شارك نتيجتك"))
        }
    }

    fun shareChallenge(context: Context, riddle: Riddle, progress: DailyProgress) {
        val caption = formatChallengeText(riddle, progress)
        val bitmap = renderTeaserBitmap(riddle, progress, includeQuestion = true)
        shareBitmapWithText(context, bitmap, caption, "تحدّى صحابك بلُغز اليوم")
    }
}
