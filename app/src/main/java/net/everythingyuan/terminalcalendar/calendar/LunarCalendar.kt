package net.everythingyuan.terminalcalendar.calendar

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

data class LunarDate(
    val lunarYear: Int,
    val lunarMonth: Int,
    val lunarDay: Int,
    val isLeapMonth: Boolean,
    val ganZhiYear: String,
    val zodiac: String,
    val monthName: String,
    val dayName: String,
) {
    fun fullLabel(): String = "${ganZhiYear}年($zodiac) ${monthName}${dayName}"
    fun shortLabel(): String = if (lunarDay == 1) monthName else dayName
}

/**
 * Pure offline Chinese Lunar Calendar (1900-2100) + 24 Astronomical Solar Terms (UTC+8).
 */
object LunarCalendar {

    private val MIN_GREGORIAN_DATE: LocalDate = LocalDate.of(1900, 1, 31)
    private const val MIN_YEAR = 1900
    private const val MAX_YEAR = 2100

    private val TIAN_GAN = arrayOf("甲", "乙", "丙", "丁", "戊", "己", "庚", "辛", "壬", "癸")
    private val DI_ZHI = arrayOf("子", "丑", "寅", "卯", "辰", "巳", "午", "未", "申", "酉", "戌", "亥")
    private val ZODIAC = arrayOf("鼠", "牛", "虎", "兔", "龙", "蛇", "马", "羊", "猴", "鸡", "狗", "猪")

    private val MONTH_NAMES = arrayOf(
        "", "正月", "二月", "三月", "四月", "五月", "六月",
        "七月", "八月", "九月", "十月", "冬月", "腊月"
    )

    private val DAY_TEN = arrayOf("初", "十", "廿", "三")
    private val DAY_UNIT = arrayOf("日", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十")

    // Index 0 = 0 deg (春分), 1 = 15 deg (清明), ..., 18 = 270 deg (冬至), ..., 23 = 345 deg (惊蛰)
    private val SOLAR_TERMS_BY_ANGLE = arrayOf(
        "春分", "清明", "谷雨", "立夏", "小满", "芒种",
        "夏至", "小暑", "大暑", "立秋", "处暑", "白露",
        "秋分", "寒露", "霜降", "立冬", "小雪", "大雪",
        "冬至", "小寒", "大寒", "立春", "雨水", "惊蛰"
    )

    // Packed lunar calendar bitmask for years 1900..2100 (201 entries)
    private val LUNAR_INFO = intArrayOf(
        0x04bd8, 0x04ae0, 0x0a570, 0x054d5, 0x0d260, 0x0d950, 0x16554, 0x056a0, 0x09ad0, 0x055d2, // 1900-1909
        0x04ae0, 0x0a5b6, 0x0a4d0, 0x0d250, 0x1d255, 0x0b540, 0x0d6a0, 0x0ada2, 0x095b0, 0x14977, // 1910-1919
        0x04970, 0x0a4b0, 0x0b4b5, 0x06a50, 0x06d40, 0x1ab54, 0x02b60, 0x09570, 0x052f2, 0x04970, // 1920-1929
        0x06566, 0x0d4a0, 0x0ea50, 0x06e95, 0x05ad0, 0x02b60, 0x186e3, 0x092e0, 0x1c8d7, 0x0c950, // 1930-1939
        0x0d4a0, 0x1d8a6, 0x0b550, 0x056a0, 0x1a5b4, 0x025d0, 0x092d0, 0x0d2b2, 0x0a950, 0x0b557, // 1940-1949
        0x06ca0, 0x0b550, 0x15355, 0x04da0, 0x0a5b0, 0x14573, 0x052b0, 0x0a9a8, 0x0e950, 0x06aa0, // 1950-1959
        0x0aea6, 0x0ab50, 0x04b60, 0x0aae4, 0x0a570, 0x05260, 0x0f263, 0x0d950, 0x05b57, 0x056a0, // 1960-1969
        0x096d0, 0x04dd5, 0x04ad0, 0x0a4d0, 0x0d4d4, 0x0d250, 0x0d558, 0x0b540, 0x0b6a0, 0x195a6, // 1970-1979
        0x095b0, 0x049b0, 0x0a974, 0x0a4b0, 0x0b27a, 0x06a50, 0x06d40, 0x0af46, 0x0ab60, 0x09570, // 1980-1989
        0x04af5, 0x04970, 0x064b0, 0x074a3, 0x0ea50, 0x06b58, 0x055c0, 0x0ab60, 0x096d5, 0x092e0, // 1990-1999
        0x0c960, 0x0d954, 0x0d4a0, 0x0da50, 0x07552, 0x056a0, 0x0abb7, 0x025d0, 0x092d0, 0x0cab5, // 2000-2009
        0x0a950, 0x0b4a0, 0x0baa4, 0x0ad50, 0x055d9, 0x04ba0, 0x0a5b0, 0x15176, 0x052b0, 0x0a930, // 2010-2019
        0x07954, 0x06aa0, 0x0ad50, 0x05b52, 0x04b60, 0x0a6e6, 0x0a4e0, 0x0d260, 0x0ea65, 0x0d530, // 2020-2029
        0x05aa0, 0x076a3, 0x096d0, 0x04afb, 0x04ad0, 0x0a4d0, 0x1d0b6, 0x0d250, 0x0d520, 0x0dd45, // 2030-2039
        0x0b5a0, 0x056d0, 0x055b2, 0x049b0, 0x0a577, 0x0a4b0, 0x0aa50, 0x1b255, 0x06d20, 0x0ada0, // 2040-2049
        0x14b63, 0x09370, 0x049f8, 0x04970, 0x064b0, 0x168a6, 0x0ea50, 0x06b20, 0x1a6c4, 0x0aae0, // 2050-2059
        0x0a2e0, 0x0d2e3, 0x0c960, 0x0d557, 0x0d4a0, 0x0da50, 0x05d55, 0x056a0, 0x0a6d0, 0x055d4, // 2060-2069
        0x052d0, 0x0a9b8, 0x0a950, 0x0b4a0, 0x0b6a6, 0x0ad50, 0x055a0, 0x0aba4, 0x0a5b0, 0x052b0, // 2070-2079
        0x0b273, 0x06930, 0x07337, 0x06aa0, 0x0ad50, 0x14b55, 0x04b60, 0x0a570, 0x054e4, 0x0d160, // 2080-2089
        0x0e968, 0x0d520, 0x0daa0, 0x16aa6, 0x056d0, 0x04ae0, 0x0a9d4, 0x0a2d0, 0x0d150, 0x0f252, // 2090-2099
        0x0d520                                                                                     // 2100
    )

    fun leapMonth(lunarYear: Int): Int = LUNAR_INFO[lunarYear - MIN_YEAR] and 0xF

    fun leapMonthDays(lunarYear: Int): Int {
        if (leapMonth(lunarYear) == 0) return 0
        return if ((LUNAR_INFO[lunarYear - MIN_YEAR] and 0x10000) != 0) 30 else 29
    }

    fun monthDays(lunarYear: Int, month: Int): Int {
        return if ((LUNAR_INFO[lunarYear - MIN_YEAR] and (0x10000 shr month)) != 0) 30 else 29
    }

    fun yearDays(lunarYear: Int): Int {
        var sum = 348
        var mask = 0x8000
        while (mask > 0x8) {
            if ((LUNAR_INFO[lunarYear - MIN_YEAR] and mask) != 0) sum += 1
            mask = mask shr 1
        }
        return sum + leapMonthDays(lunarYear)
    }

    fun toLunar(date: LocalDate): LunarDate? {
        if (date.isBefore(MIN_GREGORIAN_DATE) || date.year > MAX_YEAR) return null

        var offset = ChronoUnit.DAYS.between(MIN_GREGORIAN_DATE, date).toInt()
        var lunarYear = MIN_YEAR
        while (lunarYear < MAX_YEAR && offset > 0) {
            val yd = yearDays(lunarYear)
            if (offset < yd) break
            offset -= yd
            lunarYear++
        }

        val leap = leapMonth(lunarYear)
        var isLeap = false
        var lunarMonth = 1
        while (lunarMonth <= 12 && offset >= 0) {
            val md = if (leap > 0 && lunarMonth == leap + 1 && !isLeap) {
                lunarMonth--
                isLeap = true
                leapMonthDays(lunarYear)
            } else {
                monthDays(lunarYear, lunarMonth)
            }
            if (offset < md) break
            offset -= md
            if (isLeap && lunarMonth == leap) {
                isLeap = false
            }
            lunarMonth++
        }

        val lunarDay = offset + 1
        val gzIdx = ((lunarYear - 4) % 60 + 60) % 60
        val ganZhi = TIAN_GAN[gzIdx % 10] + DI_ZHI[gzIdx % 12]
        val zodiac = ZODIAC[gzIdx % 12]
        val baseMonth = MONTH_NAMES.getOrElse(lunarMonth) { "${lunarMonth}月" }
        val monthName = if (isLeap) "闰$baseMonth" else baseMonth
        val dayName = formatLunarDay(lunarDay)

        return LunarDate(
            lunarYear = lunarYear,
            lunarMonth = lunarMonth,
            lunarDay = lunarDay,
            isLeapMonth = isLeap,
            ganZhiYear = ganZhi,
            zodiac = zodiac,
            monthName = monthName,
            dayName = dayName,
        )
    }

    fun isLunarNewYearEve(date: LocalDate): Boolean {
        val current = toLunar(date) ?: return false
        if (current.lunarMonth != 12 || current.isLeapMonth) return false
        val next = toLunar(date.plusDays(1)) ?: return false
        return next.lunarMonth == 1 && next.lunarDay == 1 && !next.isLeapMonth
    }

    /**
     * Computes the exact 24 Solar Term falling on [date] in China Standard Time (UTC+8).
     */
    fun solarTerm(date: LocalDate): String? {
        // 00:00 CST = 16:00 UTC of previous day; 24:00 CST = 16:00 UTC of current day
        val jdStart = toJulianDayUtc(date.minusDays(1), 16.0)
        val jdEnd = jdStart + 1.0
        val lonStart = apparentSunLongitudeDeg(jdStart)
        val lonEnd = apparentSunLongitudeDeg(jdEnd)

        val idxStart = floor(lonStart / 15.0).toInt()
        val idxEnd = floor(lonEnd / 15.0).toInt()
        if (idxStart != idxEnd) {
            val termIdx = ((idxEnd % 24) + 24) % 24
            return SOLAR_TERMS_BY_ANGLE[termIdx]
        }
        return null
    }

    private fun formatLunarDay(day: Int): String = when (day) {
        10 -> "初十"
        20 -> "二十"
        30 -> "三十"
        else -> DAY_TEN[day / 10] + DAY_UNIT[day % 10]
    }

    private fun toJulianDayUtc(date: LocalDate, hourUtc: Double): Double {
        var y = date.year
        var m = date.monthValue
        val d = date.dayOfMonth + hourUtc / 24.0
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = y / 100
        val b = 2 - a + a / 4
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + d + b - 1524.5
    }

    private fun apparentSunLongitudeDeg(jd: Double): Double {
        val t = (jd - 2451545.0) / 36525.0
        val l0 = 280.46646 + 36000.76983 * t + 0.0003032 * t * t
        val mDeg = 357.52911 + 35999.05029 * t - 0.0001537 * t * t
        val mRad = Math.toRadians(mDeg)
        val c = (1.914602 - 0.004817 * t - 0.000014 * t * t) * sin(mRad) +
            (0.019993 - 0.000101 * t) * sin(2.0 * mRad) +
            0.000289 * sin(3.0 * mRad)
        val trueLon = l0 + c
        val omega = Math.toRadians(125.04 - 1934.136 * t)
        val apparent = trueLon - 0.00569 - 0.00478 * sin(omega)
        val norm = apparent % 360.0
        return if (norm < 0.0) norm + 360.0 else norm
    }
}
