package net.everythingyuan.terminalcalendar.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.content.ContextCompat
import net.everythingyuan.terminalcalendar.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs

/**
 * GitHub-style 20-week x 7-day pixel density heatmap (`activity.map`).
 * Tapping any cell selects and jumps to that date.
 */
class ActivityHeatmapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    var onDateTapped: ((LocalDate, Int) -> Unit)? = null

    private val weeks = 20
    private val rows = 7
    private var endDate: LocalDate = LocalDate.now().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    private var startDate: LocalDate = endDate.minusDays((weeks * rows - 1).toLong())
    private var selectedDate: LocalDate = LocalDate.now()
    private var todayDate: LocalDate = LocalDate.now()
    private var countsByDate: Map<String, Int> = emptyMap()

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private var downX = 0f
    private var downY = 0f

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.4f)
    }
    private val cellRect = RectF()

    init {
        isClickable = true
        isFocusable = true
        isSoundEffectsEnabled = false
    }

    fun setHeatmapData(
        today: LocalDate,
        selected: LocalDate,
        weekStartMonday: Boolean,
        counts: Map<String, Int>,
    ) {
        todayDate = today
        selectedDate = selected
        val endDow = if (weekStartMonday) DayOfWeek.SUNDAY else DayOfWeek.SATURDAY
        endDate = today.with(TemporalAdjusters.nextOrSame(endDow))
        startDate = endDate.minusDays((weeks * rows - 1).toLong())
        countsByDate = counts
        invalidate()
    }

    fun rangeStart(): LocalDate = startDate
    fun rangeEnd(): LocalDate = endDate

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(dp(220f).toInt())
        val padX = dp(10f)
        val pitch = ((w - 2f * padX) / weeks).coerceAtLeast(dp(10f))
        val h = (dp(8f) + rows * pitch + dp(8f)).toInt()
        setMeasuredDimension(
            resolveSize(w, widthMeasureSpec),
            resolveSize(h, heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val padX = dp(10f)
        val padY = dp(8f)
        val pitch = (width - 2f * padX) / weeks
        val gap = (pitch * 0.20f).coerceAtLeast(dp(2f))
        val sq = (pitch - gap).coerceAtLeast(dp(4f))
        val radius = dp(1.8f)

        val levelColors = intArrayOf(
            ContextCompat.getColor(context, R.color.exp_heat_0),
            ContextCompat.getColor(context, R.color.exp_heat_1),
            ContextCompat.getColor(context, R.color.exp_heat_2),
            ContextCompat.getColor(context, R.color.exp_heat_3),
            ContextCompat.getColor(context, R.color.exp_heat_4),
        )
        val greenRing = ContextCompat.getColor(context, R.color.exp_green_fg)
        val accentRing = ContextCompat.getColor(context, R.color.exp_accent)

        for (c in 0 until weeks) {
            for (r in 0 until rows) {
                val date = startDate.plusDays((c * rows + r).toLong())
                val count = countsByDate[date.toString()] ?: 0
                val level = when {
                    count <= 0 -> 0
                    count == 1 -> 1
                    count == 2 -> 2
                    count <= 4 -> 3
                    else -> 4
                }

                val left = padX + c * pitch + gap * 0.5f
                val top = padY + r * pitch + gap * 0.5f
                cellRect.set(left, top, left + sq, top + sq)

                fillPaint.color = levelColors[level]
                fillPaint.alpha = if (date.isAfter(todayDate) && count == 0) 90 else 255
                canvas.drawRoundRect(cellRect, radius, radius, fillPaint)

                if (date == selectedDate) {
                    strokePaint.color = greenRing
                    canvas.drawRoundRect(cellRect, radius, radius, strokePaint)
                } else if (date == todayDate) {
                    strokePaint.color = accentRing
                    canvas.drawRoundRect(cellRect, radius, radius, strokePaint)
                }
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (abs(event.x - downX) <= touchSlop && abs(event.y - downY) <= touchSlop) {
                    val padX = dp(10f)
                    val padY = dp(8f)
                    val pitch = (width - 2f * padX) / weeks
                    val c = ((event.x - padX) / pitch).toInt()
                    val r = ((event.y - padY) / pitch).toInt()
                    if (c in 0 until weeks && r in 0 until rows) {
                        val date = startDate.plusDays((c * rows + r).toLong())
                        val count = countsByDate[date.toString()] ?: 0
                        performClick()
                        onDateTapped?.invoke(date, count)
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density
}
