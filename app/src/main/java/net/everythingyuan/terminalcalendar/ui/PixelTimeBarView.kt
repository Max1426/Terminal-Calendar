package net.everythingyuan.terminalcalendar.ui

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.provider.Settings
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator

/**
 * 5-row glowing pixel-matrix progress bar visualizing YEAR or DAY elapsed progress.
 */
class PixelTimeBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    private var isDayMode = false
    private var animatedProgress = 0f
    private var targetProgress = 0f
    private var shimmerPhase = 0f
    private var animationAllowed = true

    private var progressAnimator: ValueAnimator? = null
    private var shimmerAnimator: ValueAnimator? = null
    private val scratch = PixelBarScratch()

    init {
        isClickable = true
        isFocusable = true
        isSoundEffectsEnabled = false
    }

    fun setTimeProgress(fraction: Float, dayMode: Boolean) {
        isDayMode = dayMode
        val clamped = fraction.coerceIn(0f, 1f)
        if (clamped != targetProgress || progressAnimator == null) {
            targetProgress = clamped
            animateTo(clamped)
        }
        syncShimmer()
        invalidate()
    }

    fun setAnimationActive(active: Boolean) {
        animationAllowed = active
        syncShimmer()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        syncShimmer()
    }

    override fun onDetachedFromWindow() {
        progressAnimator?.cancel()
        shimmerAnimator?.cancel()
        progressAnimator = null
        shimmerAnimator = null
        super.onDetachedFromWindow()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredW = suggestedMinimumWidth
        val desiredH = (40f * resources.displayMetrics.density).toInt()
        setMeasuredDimension(
            resolveSize(desiredW, widthMeasureSpec),
            resolveSize(desiredH, heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val night = isNightMode()
        val palette = when {
            isDayMode && night -> PURPLE_DARK
            isDayMode && !night -> PURPLE_LIGHT
            night -> BLUE_DARK
            else -> BLUE_LIGHT
        }

        PixelBarRenderer.drawBar(
            canvas = canvas,
            scratch = scratch,
            w = width.toFloat(),
            h = height.toFloat(),
            density = resources.displayMetrics.density,
            rows = 5,
            thumbWidthDp = 10f,
            progress = animatedProgress,
            palette = palette,
            shimmerActive = animationAllowed && !isReducedMotion(),
            shimmerPhase = shimmerPhase,
            drawThumb = true,
            glowStrength = 1f,
            borderAlpha = 255,
        )
    }

    private fun animateTo(target: Float) {
        progressAnimator?.cancel()
        if (isReducedMotion() || !isAttachedToWindow) {
            animatedProgress = target
            invalidate()
            return
        }
        progressAnimator = ValueAnimator.ofFloat(animatedProgress, target).apply {
            duration = 320L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                animatedProgress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun syncShimmer() {
        if (!animationAllowed || !isAttachedToWindow || isReducedMotion()) {
            shimmerAnimator?.cancel()
            shimmerAnimator = null
            return
        }
        if (shimmerAnimator?.isRunning == true) return
        shimmerAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2800L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            interpolator = LinearInterpolator()
            addUpdateListener {
                shimmerPhase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun isNightMode(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    private fun isReducedMotion(): Boolean {
        val scale = runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
        }.getOrDefault(1.0f)
        return scale == 0f
    }

    companion object {
        private val BLUE_DARK = PixelBarPalette(
            trackBg = Color.rgb(8, 12, 18),
            trackBorder = Color.rgb(45, 76, 128),
            cellIdle = Color.rgb(28, 34, 46),
            cellIdleAlt = Color.rgb(36, 44, 58),
            cLow = Color.rgb(23, 62, 132),
            cMid = Color.rgb(37, 99, 235),
            cBright = Color.rgb(56, 189, 248),
            cHot = Color.rgb(186, 230, 253),
            glowColor = Color.rgb(56, 189, 248),
            thumbCore = Color.rgb(224, 242, 254),
            thumbRim = Color.rgb(125, 211, 252),
        )
        private val BLUE_LIGHT = PixelBarPalette(
            trackBg = Color.rgb(241, 245, 249),
            trackBorder = Color.rgb(147, 197, 253),
            cellIdle = Color.rgb(226, 232, 240),
            cellIdleAlt = Color.rgb(213, 222, 234),
            cLow = Color.rgb(59, 130, 246),
            cMid = Color.rgb(37, 99, 235),
            cBright = Color.rgb(29, 78, 216),
            cHot = Color.rgb(14, 165, 233),
            glowColor = Color.rgb(37, 99, 235),
            thumbCore = Color.rgb(239, 246, 255),
            thumbRim = Color.rgb(37, 99, 235),
        )
        private val PURPLE_DARK = PixelBarPalette(
            trackBg = Color.rgb(12, 10, 20),
            trackBorder = Color.rgb(107, 33, 168),
            cellIdle = Color.rgb(30, 26, 44),
            cellIdleAlt = Color.rgb(38, 32, 56),
            cLow = Color.rgb(76, 29, 149),
            cMid = Color.rgb(124, 58, 237),
            cBright = Color.rgb(168, 85, 247),
            cHot = Color.rgb(216, 180, 254),
            glowColor = Color.rgb(168, 85, 247),
            thumbCore = Color.rgb(243, 232, 255),
            thumbRim = Color.rgb(192, 132, 252),
        )
        private val PURPLE_LIGHT = PixelBarPalette(
            trackBg = Color.rgb(245, 243, 255),
            trackBorder = Color.rgb(196, 181, 253),
            cellIdle = Color.rgb(229, 225, 242),
            cellIdleAlt = Color.rgb(219, 213, 238),
            cLow = Color.rgb(124, 58, 237),
            cMid = Color.rgb(109, 40, 217),
            cBright = Color.rgb(91, 33, 182),
            cHot = Color.rgb(147, 51, 234),
            glowColor = Color.rgb(124, 58, 237),
            thumbCore = Color.rgb(250, 245, 255),
            thumbRim = Color.rgb(109, 40, 217),
        )
    }
}
