package net.everythingyuan.terminalcalendar.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import net.everythingyuan.terminalcalendar.R
import net.everythingyuan.terminalcalendar.calendar.HolidayEngine
import net.everythingyuan.terminalcalendar.data.EventCategory
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/**
 * Custom Canvas 7-column month calendar grid with lunar/solar-term sub-labels,
 * multi-color event pixel dots, tap-to-select, and horizontal swipe-to-change-month.
 */
class MonthCalendarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    data class DayCell(
        val date: LocalDate,
        val inCurrentMonth: Boolean,
        val subLabel: String,
        val highlightSub: Boolean,
    )

    var onDateSelected: ((LocalDate) -> Unit)? = null
    var onMonthSwipe: ((Int) -> Unit)? = null // -1 prev, +1 next

    private var currentMonth: YearMonth = YearMonth.now()
    private var selectedDate: LocalDate = LocalDate.now()
    private var todayDate: LocalDate = LocalDate.now()
    private var weekStartMonday: Boolean = true
    private var showLunar: Boolean = true
    private var dayEventColors: Map<String, List<Int>> = emptyMap()
    private var cells: List<DayCell> = emptyList()
    private var rowCount: Int = 6

    private val pixelFont = ResourcesCompat.getFont(context, R.font.fusion_pixel_12px_zh_hans)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val swipeThreshold = dp(48f)
    private var downX = 0f
    private var downY = 0f
    private var isHorizontalGesture = false

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(1.2f)
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val weekdayPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = pixelFont
        textAlign = Paint.Align.CENTER
        textSize = sp(11f)
    }
    private val dayNumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = pixelFont
        textAlign = Paint.Align.CENTER
        textSize = sp(13.5f)
    }
    private val subLabelPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = pixelFont
        textAlign = Paint.Align.CENTER
        textSize = sp(9.5f)
    }
    private val cellRect = RectF()

    init {
        isClickable = true
        isFocusable = true
        isSoundEffectsEnabled = false
        rebuildCells()
    }

    fun setCalendarState(
        month: YearMonth,
        selected: LocalDate,
        today: LocalDate,
        weekStartMon: Boolean,
        showLunarLabels: Boolean,
        eventsByDate: Map<String, List<EventCategory>>,
    ) {
        val gridChanged = month != currentMonth ||
            weekStartMon != weekStartMonday ||
            showLunarLabels != showLunar
        currentMonth = month
        selectedDate = selected
        todayDate = today
        weekStartMonday = weekStartMon
        showLunar = showLunarLabels
        dayEventColors = eventsByDate.mapValues { (_, cats) ->
            cats.distinct().take(3).map { ContextCompat.getColor(context, it.colorRes) }
        }
        if (gridChanged) {
            rebuildCells()
            requestLayout()
        }
        invalidate()
    }

    private fun rebuildCells() {
        val firstOfMonth = currentMonth.atDay(1)
        val startDow = if (weekStartMonday) DayOfWeek.MONDAY.value else DayOfWeek.SUNDAY.value
        val firstDow = firstOfMonth.dayOfWeek.value
        val leadingDays = ((firstDow - startDow) + 7) % 7
        val totalDaysInMonth = currentMonth.lengthOfMonth()
        val totalCells = if (leadingDays + totalDaysInMonth <= 35) 35 else 42
        rowCount = totalCells / 7

        val gridStart = firstOfMonth.minusDays(leadingDays.toLong())
        val list = ArrayList<DayCell>(totalCells)
        for (i in 0 until totalCells) {
            val d = gridStart.plusDays(i.toLong())
            val (sub, hl) = HolidayEngine.cellSubLabel(d, showLunar)
            list.add(
                DayCell(
                    date = d,
                    inCurrentMonth = d.year == currentMonth.year && d.monthValue == currentMonth.monthValue,
                    subLabel = sub,
                    highlightSub = hl,
                )
            )
        }
        cells = list
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec).coerceAtLeast(dp(240f).toInt())
        val headerH = dp(24f)
        val padTop = dp(6f)
        val padBottom = dp(8f)
        val rowH = dp(44f)
        val h = (padTop + headerH + rowCount * rowH + padBottom).toInt()
        setMeasuredDimension(
            resolveSize(w, widthMeasureSpec),
            resolveSize(h, heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0 || cells.isEmpty()) return

        val padX = dp(6f)
        val padTop = dp(6f)
        val headerH = dp(24f)
        val cellW = (width - 2f * padX) / 7f
        val rowH = ((height - padTop - headerH - dp(8f)) / rowCount).coerceAtLeast(dp(36f))

        val colText1 = ContextCompat.getColor(context, R.color.exp_text_primary)
        val colMuted = ContextCompat.getColor(context, R.color.exp_text_muted)
        val colHint = ContextCompat.getColor(context, R.color.exp_text_hint)
        val colAccent = ContextCompat.getColor(context, R.color.exp_accent)
        val colAmber = ContextCompat.getColor(context, R.color.exp_amber_fg)
        val colGreen = ContextCompat.getColor(context, R.color.exp_green_fg)
        val colSelBg = ContextCompat.getColor(context, R.color.exp_selected_bg)
        val colSelStroke = ContextCompat.getColor(context, R.color.exp_selected_stroke)
        val colTodayBg = ContextCompat.getColor(context, R.color.exp_today_bg)
        val colTodayStroke = ContextCompat.getColor(context, R.color.exp_today_stroke)

        val weekdays = if (weekStartMonday) {
            arrayOf("一", "二", "三", "四", "五", "六", "日")
        } else {
            arrayOf("日", "一", "二", "三", "四", "五", "六")
        }

        val wkFm = weekdayPaint.fontMetrics
        val wkBaseY = padTop + (headerH - (wkFm.descent + wkFm.ascent)) * 0.5f
        for (c in 0 until 7) {
            val isWeekend = if (weekStartMonday) c >= 5 else (c == 0 || c == 6)
            weekdayPaint.color = if (isWeekend) colAccent else colMuted
            canvas.drawText(weekdays[c], padX + (c + 0.5f) * cellW, wkBaseY, weekdayPaint)
        }

        val gridTop = padTop + headerH
        val dayFm = dayNumPaint.fontMetrics
        val subFm = subLabelPaint.fontMetrics
        val dotSize = dp(3.5f)
        val dotGap = dp(2.2f)
        val corner = dp(4f)

        for (i in cells.indices) {
            val cell = cells[i]
            val r = i / 7
            val c = i % 7
            val left = padX + c * cellW + dp(1.5f)
            val top = gridTop + r * rowH + dp(1.5f)
            val right = padX + (c + 1) * cellW - dp(1.5f)
            val bottom = gridTop + (r + 1) * rowH - dp(1.5f)
            val cx = (left + right) * 0.5f

            val isSelected = cell.date == selectedDate
            val isToday = cell.date == todayDate

            if (isSelected) {
                cellRect.set(left, top, right, bottom)
                fillPaint.color = colSelBg
                strokePaint.color = colSelStroke
                canvas.drawRoundRect(cellRect, corner, corner, fillPaint)
                canvas.drawRoundRect(cellRect, corner, corner, strokePaint)
            } else if (isToday) {
                cellRect.set(left, top, right, bottom)
                fillPaint.color = colTodayBg
                strokePaint.color = colTodayStroke
                canvas.drawRoundRect(cellRect, corner, corner, fillPaint)
                canvas.drawRoundRect(cellRect, corner, corner, strokePaint)
            }

            val isWeekend = cell.date.dayOfWeek == DayOfWeek.SATURDAY || cell.date.dayOfWeek == DayOfWeek.SUNDAY
            dayNumPaint.color = when {
                isSelected -> colAccent
                isToday -> colGreen
                !cell.inCurrentMonth -> colHint
                isWeekend -> colAccent
                else -> colText1
            }

            val dayCenterY = top + (bottom - top) * 0.34f - (dayFm.descent + dayFm.ascent) * 0.5f
            canvas.drawText(cell.date.dayOfMonth.toString(), cx, dayCenterY, dayNumPaint)

            if (cell.subLabel.isNotEmpty()) {
                val subText = if (cell.subLabel.length > 3) cell.subLabel.substring(0, 3) else cell.subLabel
                subLabelPaint.color = when {
                    !cell.inCurrentMonth -> colHint
                    cell.highlightSub -> colAmber
                    else -> colMuted
                }
                val subCenterY = top + (bottom - top) * 0.68f - (subFm.descent + subFm.ascent) * 0.5f
                canvas.drawText(subText, cx, subCenterY, subLabelPaint)
            }

            val dots = dayEventColors[cell.date.toString()]
            if (!dots.isNullOrEmpty() && cell.inCurrentMonth) {
                val totalW = dots.size * dotSize + (dots.size - 1) * dotGap
                var dx = cx - totalW * 0.5f
                val dy = bottom - dp(4.8f)
                for (dc in dots) {
                    dotPaint.color = dc
                    canvas.drawRect(dx, dy, dx + dotSize, dy + dotSize, dotPaint)
                    dx += dotSize + dotGap
                }
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                isHorizontalGesture = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = event.x - downX
                val dy = event.y - downY
                if (!isHorizontalGesture && abs(dx) > touchSlop && abs(dx) > abs(dy) * 1.25f) {
                    isHorizontalGesture = true
                    parent?.requestDisallowInterceptTouchEvent(true)
                }
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - downX
                if (isHorizontalGesture && abs(dx) >= swipeThreshold) {
                    onMonthSwipe?.invoke(if (dx < 0) 1 else -1)
                    return true
                }
                if (!isHorizontalGesture && abs(dx) <= touchSlop && abs(event.y - downY) <= touchSlop) {
                    hitTestCell(event.x, event.y)?.let { cell ->
                        performClick()
                        onDateSelected?.invoke(cell.date)
                    }
                }
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isHorizontalGesture = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        return super.performClick()
    }

    private fun hitTestCell(x: Float, y: Float): DayCell? {
        val padX = dp(6f)
        val padTop = dp(6f)
        val headerH = dp(24f)
        val gridTop = padTop + headerH
        if (y < gridTop || x < padX || x > width - padX) return null
        val cellW = (width - 2f * padX) / 7f
        val rowH = ((height - gridTop - dp(8f)) / rowCount).coerceAtLeast(dp(36f))
        val col = ((x - padX) / cellW).toInt().coerceIn(0, 6)
        val row = ((y - gridTop) / rowH).toInt()
        if (row !in 0 until rowCount) return null
        val idx = row * 7 + col
        return cells.getOrNull(idx)
    }

    private fun dp(v: Float): Float = v * resources.displayMetrics.density
    private fun sp(v: Float): Float = v * resources.displayMetrics.density
}
