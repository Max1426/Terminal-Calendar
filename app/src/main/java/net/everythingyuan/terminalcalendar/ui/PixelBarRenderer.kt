package net.everythingyuan.terminalcalendar.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow

internal data class PixelBarPalette(
    val trackBg: Int,
    val trackBorder: Int,
    val cellIdle: Int,
    val cellIdleAlt: Int,
    val cLow: Int,
    val cMid: Int,
    val cBright: Int,
    val cHot: Int,
    val glowColor: Int,
    val thumbCore: Int,
    val thumbRim: Int,
)

internal class PixelBarScratch {
    val trackRect = RectF()
    val cellRect = RectF()
    val thumbRect = RectF()
    val glowRect = RectF()

    val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    val cellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val thumbRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
}

internal object PixelBarRenderer {

    private val GLOW_STEPS = arrayOf(
        floatArrayOf(8.5f, 4.5f, 16f),
        floatArrayOf(6.2f, 3.4f, 30f),
        floatArrayOf(4.2f, 2.4f, 52f),
        floatArrayOf(2.5f, 1.5f, 82f),
        floatArrayOf(1.2f, 0.8f, 120f),
    )

    fun blendArgb(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val a = (Color.alpha(c1) + (Color.alpha(c2) - Color.alpha(c1)) * t).toInt()
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).toInt()
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).toInt()
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).toInt()
        return Color.argb(a, r, g, b)
    }

    fun drawBar(
        canvas: Canvas,
        scratch: PixelBarScratch,
        w: Float,
        h: Float,
        density: Float,
        rows: Int,
        thumbWidthDp: Float,
        progress: Float,
        palette: PixelBarPalette,
        shimmerActive: Boolean,
        shimmerPhase: Float,
        drawThumb: Boolean = true,
        glowStrength: Float = progress,
        borderAlpha: Int = 255,
    ) {
        fun dp(v: Float) = v * density

        val borderW = dp(1.2f)
        val halfB = borderW * 0.5f
        val corner = dp(5f)
        scratch.trackRect.set(halfB, halfB, w - halfB, h - halfB)
        scratch.trackPaint.color = palette.trackBg
        canvas.drawRoundRect(scratch.trackRect, corner, corner, scratch.trackPaint)

        val padX = dp(6f)
        val padY = dp(5f)
        val thumbW = dp(thumbWidthDp)
        val thumbH = h - padY * 2f
        val p = progress.coerceIn(0f, 1f)
        val travel = (w - 2f * padX - thumbW).coerceAtLeast(1f)
        val thumbX = padX + travel * p

        val matLeft = padX
        val matRight = w - padX
        val matW = (matRight - matLeft).coerceAtLeast(1f)
        val matH = (h - padY * 2f).coerceAtLeast(1f)

        val pitch = matH / rows
        val cols = floor((matW / pitch).toDouble()).toInt().coerceAtLeast(12)
        val gap = pitch * 0.22f
        val cellSize = pitch - gap
        val startX = matLeft + (matW - cols * pitch + gap) * 0.5f
        val cellRadius = dp(1.2f)

        val activeEdgeX = thumbX + if (p > 0.02f) dp(2f) else 0f
        val midRow = (rows - 1) * 0.5f

        for (r in 0 until rows) {
            val top = padY + r * pitch + gap * 0.5f
            for (c in 0 until cols) {
                val left = startX + c * pitch
                val cellCenter = left + cellSize * 0.5f
                if (cellCenter <= activeEdgeX && p > 0.02f) {
                    val u = ((cellCenter - matLeft) / (activeEdgeX - matLeft).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val fadeAlpha = 0.06f + 0.94f * (u / 0.38f).coerceAtMost(1f).pow(1.15f)
                    val checker = ((c * 17 + r * 31) and 3) * 0.045f
                    val rowCurve = 0.88f + 0.12f * cos(((r - midRow) * 0.55f).toDouble()).toFloat()
                    val shimmerBoost = if (shimmerActive) {
                        val normX = (c + 0.5f) / cols.toFloat()
                        val d = (normX - shimmerPhase).let { raw ->
                            when {
                                raw < -0.5f -> raw + 1f
                                raw > 0.5f -> raw - 1f
                                else -> raw
                            }
                        }
                        (1f - (abs(d) / 0.24f).coerceIn(0f, 1f)) * 0.26f
                    } else {
                        0f
                    }
                    val t = ((0.06f + u * 0.88f + checker) * rowCurve + shimmerBoost).coerceIn(0f, 1f)
                    val rgb = sample4Stop(palette, t)
                    scratch.cellPaint.color = rgb
                    scratch.cellPaint.alpha = (fadeAlpha * 255f).toInt().coerceIn(8, 255)
                } else {
                    val alt = (c + r * 3) % 5 == 0
                    scratch.cellPaint.color = if (alt) palette.cellIdleAlt else palette.cellIdle
                }
                scratch.cellRect.set(left, top, left + cellSize, top + cellSize)
                canvas.drawRoundRect(scratch.cellRect, cellRadius, cellRadius, scratch.cellPaint)
            }
        }

        scratch.borderPaint.strokeWidth = borderW
        scratch.borderPaint.color = palette.trackBorder
        scratch.borderPaint.alpha = borderAlpha
        canvas.drawRoundRect(scratch.trackRect, corner, corner, scratch.borderPaint)

        if (drawThumb) {
            scratch.thumbRect.set(thumbX, padY, thumbX + thumbW, padY + thumbH)
            val thumbCorner = dp(3f)
            val gStrength = glowStrength.coerceIn(0f, 1f)
            if (gStrength > 0.08f) {
                val baseGlowRgb = palette.glowColor and 0x00FFFFFF
                for (step in GLOW_STEPS) {
                    val ex = dp(step[0])
                    val ey = dp(step[1])
                    val alpha = (step[2] * gStrength).toInt().coerceIn(0, 255)
                    scratch.glowPaint.color = (alpha shl 24) or baseGlowRgb
                    scratch.glowRect.set(
                        scratch.thumbRect.left - ex,
                        scratch.thumbRect.top - ey,
                        scratch.thumbRect.right + ex,
                        scratch.thumbRect.bottom + ey,
                    )
                    val r = thumbCorner + dp(step[0] * 0.35f)
                    canvas.drawRoundRect(scratch.glowRect, r, r, scratch.glowPaint)
                }
            }

            scratch.thumbPaint.color = palette.thumbCore
            canvas.drawRoundRect(scratch.thumbRect, thumbCorner, thumbCorner, scratch.thumbPaint)

            scratch.thumbRimPaint.strokeWidth = dp(1f)
            scratch.thumbRimPaint.color = palette.thumbRim
            canvas.drawRoundRect(scratch.thumbRect, thumbCorner, thumbCorner, scratch.thumbRimPaint)
        }
    }

    private fun sample4Stop(p: PixelBarPalette, t: Float): Int = when {
        t < 0.34f -> blendArgb(p.cLow, p.cMid, t / 0.34f)
        t < 0.72f -> blendArgb(p.cMid, p.cBright, (t - 0.34f) / 0.38f)
        else -> blendArgb(p.cBright, p.cHot, (t - 0.72f) / 0.28f)
    }
}
