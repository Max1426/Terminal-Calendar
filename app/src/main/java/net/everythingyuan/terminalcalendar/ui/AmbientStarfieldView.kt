package net.everythingyuan.terminalcalendar.ui

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin

/**
 * Quiet, sparse ambient starfield rendered behind terminal panels in dark mode.
 */
class AmbientStarfieldView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private data class Star(
        val nx: Float,
        val ny: Float,
        val radiusDp: Float,
        val minAlpha: Float,
        val maxAlpha: Float,
        val phase: Float,
        val freq: Float,
    )

    private val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0xEE, 0xF2, 0xFF)
        style = Paint.Style.FILL
    }

    private val stars: List<Star> = buildList {
        val rng = Random(1426L)
        repeat(56) {
            val base = 0.06f + rng.nextFloat() * 0.16f
            add(
                Star(
                    nx = rng.nextFloat(),
                    ny = rng.nextFloat(),
                    radiusDp = 0.65f + rng.nextFloat() * 0.85f,
                    minAlpha = base,
                    maxAlpha = (base + 0.06f + rng.nextFloat() * 0.10f).coerceAtMost(0.32f),
                    phase = (rng.nextFloat() * 2.0 * PI).toFloat(),
                    freq = 1f + rng.nextInt(3),
                )
            )
        }
    }

    private var animator: ValueAnimator? = null
    private var phaseAngle: Float = 0f
    private var desiredActive: Boolean = false

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun setAnimationActive(active: Boolean) {
        desiredActive = active
        syncAnimator()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncAnimator()
    }

    override fun onDetachedFromWindow() {
        stopAnimator()
        super.onDetachedFromWindow()
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        syncAnimator()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!isNightMode() || width <= 0 || height <= 0) return

        val density = resources.displayMetrics.density
        val w = width.toFloat()
        val h = height.toFloat()

        for (s in stars) {
            val wave = 0.5f + 0.5f * sin((phaseAngle * s.freq + s.phase).toDouble()).toFloat()
            val alpha = s.minAlpha + (s.maxAlpha - s.minAlpha) * wave
            starPaint.alpha = (alpha * 255f).toInt().coerceIn(8, 90)
            canvas.drawCircle(s.nx * w, s.ny * h, s.radiusDp * density, starPaint)
        }
    }

    private fun syncAnimator() {
        if (!desiredActive || !isAttachedToWindow || !isNightMode() || isReducedMotion()) {
            stopAnimator()
            invalidate()
            return
        }
        if (animator?.isRunning == true) return
        animator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
            duration = 14_000L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            addUpdateListener {
                phaseAngle = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopAnimator() {
        animator?.cancel()
        animator = null
    }

    private fun isNightMode(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun isReducedMotion(): Boolean {
        val scale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
        }.getOrDefault(1.0f)
        return scale == 0f
    }
}
