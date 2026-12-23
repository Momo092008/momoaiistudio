package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.CartoonCharacter
import com.example.model.CartoonStory
import com.example.model.SceneBackdrop
import com.example.model.StoryScene
import com.example.model.SubtitleCue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class SceneTimelineSegment(
    val scene: StoryScene,
    val startMs: Long,
    val endMs: Long,
    val narrationEndMs: Long,
    val dialogueStartMs: Long,
    val dialogueEndMs: Long,
)

/**
 * Draws crisp, animated 2D cartoon storybook frames directly onto any Android Canvas
 * (used both for live Compose preview frames and real MediaCodec MP4 encoding).
 */
class CartoonCanvasRenderer(context: Context) {

    private val backdropBitmaps: Map<SceneBackdrop, Bitmap> = SceneBackdrop.entries.associateWith { bg ->
        decodeScaledBackdrop(context, bg.drawableRes, 960, 540)
    }

    private val displayTypeface: Typeface = runCatching {
        ResourcesCompat.getFont(context, R.font.fredoka)
    }.getOrNull() ?: Typeface.DEFAULT_BOLD

    private val captionTypeface: Typeface = runCatching {
        ResourcesCompat.getFont(context, R.font.noto_sans_devanagari)
    }.getOrNull() ?: Typeface.DEFAULT

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = displayTypeface
        textSize = 18f
    }
    private val bubbleTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2E1065")
        typeface = captionTypeface
        textSize = 17f
    }
    private val subtitleTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = captionTypeface
        textSize = 23f
    }
    private val destRect = RectF()
    private val srcRect = Rect()

    fun drawFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        story: CartoonStory,
        segments: List<SceneTimelineSegment>,
        cues: List<SubtitleCue>,
        timeMs: Long,
    ) {
        if (segments.isEmpty()) {
            canvas.drawColor(Color.parseColor("#3B0764"))
            return
        }

        val segmentIndex = segments.indexOfFirst { timeMs in it.startMs..it.endMs }
            .takeIf { it >= 0 } ?: segments.lastIndex
        val segment = segments[segmentIndex]
        val sceneDuration = (segment.endMs - segment.startMs).coerceAtLeast(1L)
        val localMs = (timeMs - segment.startMs).coerceIn(0L, sceneDuration)
        val progress = localMs.toFloat() / sceneDuration.toFloat()

        val scale = width / 720f
        val isDialogueActive = timeMs in segment.dialogueStartMs..segment.dialogueEndMs
        val isNarrating = timeMs in segment.startMs..segment.narrationEndMs

        // 1. Backdrop with gentle Ken Burns zoom & pan
        drawBackdrop(canvas, width, height, segment.scene.backdrop, progress, segmentIndex)

        // 2. Soft dreamy purple-pink vignette so characters and subtitles pop cleanly
        fillPaint.shader = LinearGradient(
            0f, 0f, 0f, height.toFloat(),
            intArrayOf(
                Color.argb(65, 59, 7, 100),
                Color.argb(12, 236, 72, 153),
                Color.argb(125, 30, 10, 56),
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fillPaint)
        fillPaint.shader = null

        // 3. Ambient floating sparkles & particles
        drawSparkles(canvas, width, height, timeMs, scale)

        // 4. Cute animated cartoon characters
        val speakingPrimary = isDialogueActive
        val tSec = timeMs / 1000.0
        val bounceA = (sin(tSec * 3.8) * 6.0 * scale).toFloat()
        val bounceB = (sin(tSec * 3.2 + 1.4) * 5.0 * scale).toFloat()

        drawCharacter(
            canvas = canvas,
            character = segment.scene.primaryCharacter,
            cx = width * 0.31f,
            cy = height * 0.67f + bounceA,
            scale = scale * (if (speakingPrimary) 1.07f else 1.0f),
            timeSec = tSec,
            isTalking = speakingPrimary || (isNarrating && !isDialogueActive && segmentIndex % 2 == 0),
        )

        drawCharacter(
            canvas = canvas,
            character = segment.scene.secondaryCharacter,
            cx = width * 0.69f,
            cy = height * 0.68f + bounceB,
            scale = scale * 0.94f,
            timeSec = tSec + 0.9,
            isTalking = isNarrating && !isDialogueActive && segmentIndex % 2 == 1,
        )

        // 5. Animated dialogue bubble when a character speaks
        if (isDialogueActive && segment.scene.dialogueLine.isNotBlank()) {
            val bubbleAlpha = ((timeMs - segment.dialogueStartMs).toFloat() / 220f).coerceIn(0f, 1f)
            drawSpeechBubble(
                canvas = canvas,
                width = width,
                anchorX = width * 0.33f,
                bottomY = height * 0.44f + bounceA * 0.5f,
                speaker = segment.scene.dialogueSpeaker,
                line = segment.scene.dialogueLine,
                scale = scale,
                alpha = bubbleAlpha,
            )
        }

        // 6. Top scene badge + studio watermark
        drawTopBadges(canvas, width, segment.scene, segmentIndex + 1, segments.size, story.title, scale)

        // 7. Timed Hindi/English burned-in subtitle bar
        if (story.showCaptions) {
            val activeCue = cues.firstOrNull { timeMs in it.startMs..it.endMs }
            if (activeCue != null) {
                drawSubtitleBar(canvas, width, height, activeCue.text, scale)
            }
        }

        // 8. Soft scene fade-in / fade-out transitions
        val fadeMs = 360L
        val fadeAlpha = when {
            localMs < fadeMs && segmentIndex > 0 -> 1f - (localMs.toFloat() / fadeMs)
            sceneDuration - localMs < fadeMs && segmentIndex < segments.lastIndex ->
                1f - ((sceneDuration - localMs).toFloat() / fadeMs)
            else -> 0f
        }
        if (fadeAlpha > 0.01f) {
            fillPaint.color = Color.argb((fadeAlpha * 230).toInt(), 91, 33, 182)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), fillPaint)
        }
    }

    private fun drawBackdrop(
        canvas: Canvas,
        width: Int,
        height: Int,
        backdrop: SceneBackdrop,
        progress: Float,
        sceneIndex: Int,
    ) {
        val bmp = backdropBitmaps[backdrop]
        if (bmp == null) {
            canvas.drawColor(Color.parseColor("#5B21B6"))
            return
        }

        val zoom = 1.04f + progress * 0.08f
        val panX = if (sceneIndex % 2 == 0) progress - 0.5f else 0.5f - progress
        val cropW = (bmp.width / zoom).toInt().coerceIn(1, bmp.width)
        val cropH = (bmp.height / zoom).toInt().coerceIn(1, bmp.height)
        val maxOffsetX = (bmp.width - cropW).coerceAtLeast(0)
        val maxOffsetY = (bmp.height - cropH).coerceAtLeast(0)
        val left = (maxOffsetX / 2f + panX * maxOffsetX * 0.45f).toInt().coerceIn(0, maxOffsetX)
        val top = (maxOffsetY * 0.45f).toInt().coerceIn(0, maxOffsetY)

        srcRect.set(left, top, left + cropW, top + cropH)
        destRect.set(0f, 0f, width.toFloat(), height.toFloat())
        canvas.drawBitmap(bmp, srcRect, destRect, bitmapPaint)
    }

    private fun drawSparkles(canvas: Canvas, width: Int, height: Int, timeMs: Long, scale: Float) {
        val t = timeMs / 1000.0
        for (i in 0 until 14) {
            val seed = i * 73.13
            val px = ((sin(seed + t * 0.25) * 0.48 + 0.5) * width).toFloat()
            val py = (((i * 0.11 + t * 0.035) % 0.78) * height).toFloat()
            val twinkle = (0.35 + 0.65 * abs(sin(t * 2.4 + seed))).toFloat()
            val r = (2.5f + (i % 3) * 1.4f) * scale * twinkle
            fillPaint.color = if (i % 2 == 0) {
                Color.argb((twinkle * 210).toInt(), 255, 232, 245)
            } else {
                Color.argb((twinkle * 210).toInt(), 254, 240, 138)
            }
            canvas.drawCircle(px, py, r, fillPaint)
        }
    }

    private fun drawCharacter(
        canvas: Canvas,
        character: CartoonCharacter,
        cx: Float,
        cy: Float,
        scale: Float,
        timeSec: Double,
        isTalking: Boolean,
    ) {
        val mainColor = character.primaryColorHex.toInt()
        val accentColor = character.accentColorHex.toInt()

        // Soft ground shadow
        fillPaint.color = Color.argb(72, 30, 10, 56)
        canvas.drawOval(cx - 48f * scale, cy + 50f * scale, cx + 48f * scale, cy + 66f * scale, fillPaint)

        // Character ears / wings behind head
        when (character) {
            CartoonCharacter.MOMO -> {
                val earSway = (sin(timeSec * 3.0) * 4.0 * scale).toFloat()
                // Cute bunny ears
                fillPaint.color = mainColor
                canvas.save()
                canvas.rotate(-12f + earSway * 0.3f, cx - 22f * scale, cy - 38f * scale)
                canvas.drawRoundRect(
                    cx - 34f * scale, cy - 92f * scale, cx - 10f * scale, cy - 30f * scale,
                    14f * scale, 14f * scale, fillPaint
                )
                fillPaint.color = Color.parseColor("#FCE7F3")
                canvas.drawRoundRect(
                    cx - 28f * scale, cy - 82f * scale, cx - 16f * scale, cy - 38f * scale,
                    8f * scale, 8f * scale, fillPaint
                )
                canvas.restore()

                fillPaint.color = mainColor
                canvas.save()
                canvas.rotate(12f - earSway * 0.3f, cx + 22f * scale, cy - 38f * scale)
                canvas.drawRoundRect(
                    cx + 10f * scale, cy - 92f * scale, cx + 34f * scale, cy - 30f * scale,
                    14f * scale, 14f * scale, fillPaint
                )
                fillPaint.color = Color.parseColor("#FCE7F3")
                canvas.drawRoundRect(
                    cx + 16f * scale, cy - 82f * scale, cx + 28f * scale, cy - 38f * scale,
                    8f * scale, 8f * scale, fillPaint
                )
                canvas.restore()
            }

            CartoonCharacter.TARA -> {
                // Cute fluttering wings + star tuft
                val flap = (sin(timeSec * 8.0) * 9.0 * scale).toFloat()
                fillPaint.color = accentColor
                canvas.drawOval(cx - 64f * scale, cy - 12f * scale + flap, cx - 20f * scale, cy + 28f * scale + flap, fillPaint)
                canvas.drawOval(cx + 20f * scale, cy - 12f * scale + flap, cx + 64f * scale, cy + 28f * scale + flap, fillPaint)
                // Little crown star on top
                fillPaint.color = Color.parseColor("#FDE047")
                canvas.drawCircle(cx, cy - 58f * scale, 11f * scale, fillPaint)
            }

            CartoonCharacter.BHOLU -> {
                // Round bear ears
                fillPaint.color = mainColor
                canvas.drawCircle(cx - 34f * scale, cy - 46f * scale, 18f * scale, fillPaint)
                canvas.drawCircle(cx + 34f * scale, cy - 46f * scale, 18f * scale, fillPaint)
                fillPaint.color = Color.parseColor("#FBCFE8")
                canvas.drawCircle(cx - 34f * scale, cy - 46f * scale, 9f * scale, fillPaint)
                canvas.drawCircle(cx + 34f * scale, cy - 46f * scale, 9f * scale, fillPaint)
            }

            CartoonCharacter.MITHI -> {
                // Cute pointed kitten ears
                val leftEar = Path().apply {
                    moveTo(cx - 34f * scale, cy - 26f * scale)
                    lineTo(cx - 26f * scale, cy - 68f * scale)
                    lineTo(cx - 4f * scale, cy - 44f * scale)
                    close()
                }
                val rightEar = Path().apply {
                    moveTo(cx + 34f * scale, cy - 26f * scale)
                    lineTo(cx + 26f * scale, cy - 68f * scale)
                    lineTo(cx + 4f * scale, cy - 44f * scale)
                    close()
                }
                fillPaint.color = mainColor
                canvas.drawPath(leftEar, fillPaint)
                canvas.drawPath(rightEar, fillPaint)
                fillPaint.color = Color.parseColor("#D1FAE5")
                canvas.drawCircle(cx - 21f * scale, cy - 44f * scale, 6f * scale, fillPaint)
                canvas.drawCircle(cx + 21f * scale, cy - 44f * scale, 6f * scale, fillPaint)
            }
        }

        // Cute rounded body
        fillPaint.color = accentColor
        canvas.drawRoundRect(
            cx - 36f * scale, cy + 6f * scale, cx + 36f * scale, cy + 56f * scale,
            26f * scale, 26f * scale, fillPaint
        )
        // Belly patch
        fillPaint.color = Color.argb(185, 255, 255, 255)
        canvas.drawOval(cx - 20f * scale, cy + 16f * scale, cx + 20f * scale, cy + 50f * scale, fillPaint)

        // Head
        fillPaint.color = mainColor
        canvas.drawCircle(cx, cy - 12f * scale, 42f * scale, fillPaint)
        // Crisp cartoon outline
        strokePaint.color = Color.parseColor("#2E1065")
        strokePaint.strokeWidth = 3f * scale
        canvas.drawCircle(cx, cy - 12f * scale, 42f * scale, strokePaint)

        // Cream inner face
        fillPaint.color = Color.parseColor("#FFF8FD")
        canvas.drawOval(cx - 31f * scale, cy - 26f * scale, cx + 31f * scale, cy + 20f * scale, fillPaint)

        // Blinking eyes
        val blinking = (timeSec % 3.6) > 3.44
        if (blinking) {
            strokePaint.color = Color.parseColor("#2E1065")
            strokePaint.strokeWidth = 3.2f * scale
            canvas.drawLine(cx - 18f * scale, cy - 10f * scale, cx - 8f * scale, cy - 10f * scale, strokePaint)
            canvas.drawLine(cx + 8f * scale, cy - 10f * scale, cx + 18f * scale, cy - 10f * scale, strokePaint)
        } else {
            fillPaint.color = Color.parseColor("#1E1033")
            canvas.drawCircle(cx - 13f * scale, cy - 11f * scale, 5.5f * scale, fillPaint)
            canvas.drawCircle(cx + 13f * scale, cy - 11f * scale, 5.5f * scale, fillPaint)
            // Eye sparkles
            fillPaint.color = Color.WHITE
            canvas.drawCircle(cx - 15f * scale, cy - 13f * scale, 2f * scale, fillPaint)
            canvas.drawCircle(cx + 11f * scale, cy - 13f * scale, 2f * scale, fillPaint)
        }

        // Rosy cheeks
        fillPaint.color = Color.argb(145, 244, 114, 182)
        canvas.drawOval(cx - 28f * scale, cy - 3f * scale, cx - 16f * scale, cy + 5f * scale, fillPaint)
        canvas.drawOval(cx + 16f * scale, cy - 3f * scale, cx + 28f * scale, cy + 5f * scale, fillPaint)

        // Talking mouth / happy smile
        if (isTalking) {
            val openAmt = (4f + abs(sin(timeSec * 14.0)).toFloat() * 7f) * scale
            fillPaint.color = Color.parseColor("#BE185D")
            canvas.drawOval(cx - 9f * scale, cy + 2f * scale, cx + 9f * scale, cy + 2f * scale + openAmt, fillPaint)
        } else {
            strokePaint.color = Color.parseColor("#2E1065")
            strokePaint.strokeWidth = 2.8f * scale
            val smilePath = Path().apply {
                moveTo(cx - 9f * scale, cy + 4f * scale)
                quadTo(cx, cy + 12f * scale, cx + 9f * scale, cy + 4f * scale)
            }
            canvas.drawPath(smilePath, strokePaint)
        }

        // Name tag pill
        badgeTextPaint.textSize = 13f * scale
        val label = character.displayName
        val tw = badgeTextPaint.measureText(label)
        val pillW = tw + 18f * scale
        val pillTop = cy + 60f * scale
        fillPaint.color = Color.argb(215, 76, 29, 149)
        canvas.drawRoundRect(
            cx - pillW / 2f, pillTop, cx + pillW / 2f, pillTop + 22f * scale,
            11f * scale, 11f * scale, fillPaint
        )
        canvas.drawText(label, cx - tw / 2f, pillTop + 15.5f * scale, badgeTextPaint)
    }

    private fun drawSpeechBubble(
        canvas: Canvas,
        width: Int,
        anchorX: Float,
        bottomY: Float,
        speaker: String,
        line: String,
        scale: Float,
        alpha: Float,
    ) {
        val maxBubbleW = (width * 0.56f).toInt().coerceAtLeast(180)
        bubbleTextPaint.textSize = 16.5f * scale
        bubbleTextPaint.alpha = (alpha * 255).toInt()
        val displayText = "$speaker: $line"
        val layout = StaticLayout.Builder
            .obtain(displayText, 0, displayText.length, bubbleTextPaint, maxBubbleW - (28f * scale).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .build()

        val bubbleW = (maxBubbleW).toFloat()
        val bubbleH = layout.height + 22f * scale
        val left = (anchorX - bubbleW * 0.35f).coerceIn(18f * scale, width - bubbleW - 18f * scale)
        val top = (bottomY - bubbleH).coerceAtLeast(52f * scale)

        fillPaint.color = Color.argb((alpha * 244).toInt(), 255, 250, 255)
        canvas.drawRoundRect(left, top, left + bubbleW, top + bubbleH, 18f * scale, 18f * scale, fillPaint)
        strokePaint.color = Color.argb((alpha * 235).toInt(), 219, 39, 119)
        strokePaint.strokeWidth = 2.6f * scale
        canvas.drawRoundRect(left, top, left + bubbleW, top + bubbleH, 18f * scale, 18f * scale, strokePaint)

        // Tail pointer
        val tailPath = Path().apply {
            moveTo(anchorX - 10f * scale, top + bubbleH - 1f)
            lineTo(anchorX + 2f * scale, top + bubbleH + 12f * scale)
            lineTo(anchorX + 14f * scale, top + bubbleH - 1f)
            close()
        }
        fillPaint.color = Color.argb((alpha * 244).toInt(), 255, 250, 255)
        canvas.drawPath(tailPath, fillPaint)

        canvas.save()
        canvas.translate(left + 14f * scale, top + 11f * scale)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawTopBadges(
        canvas: Canvas,
        width: Int,
        scene: StoryScene,
        sceneNum: Int,
        totalScenes: Int,
        storyTitle: String,
        scale: Float,
    ) {
        val margin = 16f * scale
        badgeTextPaint.textSize = 14f * scale
        val sceneBadge = "Scene $sceneNum/$totalScenes • ${scene.title}"
        val sWidth = badgeTextPaint.measureText(sceneBadge).coerceAtMost(width * 0.56f)
        fillPaint.color = Color.argb(190, 91, 33, 182)
        canvas.drawRoundRect(margin, margin, margin + sWidth + 24f * scale, margin + 28f * scale, 14f * scale, 14f * scale, fillPaint)
        canvas.drawText(
            sceneBadge.take(28),
            margin + 12f * scale,
            margin + 19f * scale,
            badgeTextPaint,
        )

        val brand = "Momo AI Studio"
        val bWidth = badgeTextPaint.measureText(brand)
        fillPaint.color = Color.argb(185, 219, 39, 119)
        canvas.drawRoundRect(
            width - margin - bWidth - 22f * scale,
            margin,
            width - margin,
            margin + 28f * scale,
            14f * scale,
            14f * scale,
            fillPaint,
        )
        canvas.drawText(brand, width - margin - bWidth - 11f * scale, margin + 19f * scale, badgeTextPaint)
        // Subtle story title in bottom-left when needed is omitted to keep captions unobstructed
        if (storyTitle.isEmpty()) return
    }

    private fun drawSubtitleBar(
        canvas: Canvas,
        width: Int,
        height: Int,
        text: String,
        scale: Float,
    ) {
        val sideMargin = 28f * scale
        val contentWidth = (width - sideMargin * 2 - 28f * scale).toInt().coerceAtLeast(160)
        subtitleTextPaint.textSize = 20.5f * scale

        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, subtitleTextPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(2)
            .build()

        val boxH = layout.height + 20f * scale
        val boxW = width - sideMargin * 2
        val top = height - boxH - 18f * scale

        fillPaint.color = Color.argb(215, 28, 15, 51)
        canvas.drawRoundRect(sideMargin, top, sideMargin + boxW, top + boxH, 16f * scale, 16f * scale, fillPaint)
        strokePaint.color = Color.argb(175, 236, 72, 153)
        strokePaint.strokeWidth = 2f * scale
        canvas.drawRoundRect(sideMargin, top, sideMargin + boxW, top + boxH, 16f * scale, 16f * scale, strokePaint)

        canvas.save()
        canvas.translate(sideMargin + 14f * scale, top + 10f * scale)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun decodeScaledBackdrop(context: Context, resId: Int, targetW: Int, targetH: Int): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        var sample = 1
        while (bounds.outWidth / sample > targetW * 2 && bounds.outHeight / sample > targetH * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeResource(context.resources, resId, opts)
            ?: Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    }
}
