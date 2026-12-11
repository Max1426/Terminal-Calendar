package net.everythingyuan.terminalcalendar.calendar

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class ArrangementType {
    REST,
    WORK,
}

data class DayArrangement(
    val type: ArrangementType,
    val badge: String,
)

/**
 * Extension hook reserved for v0.2+ annual State Council holiday / makeup-workday schedules.
 * v0.1.0 ships strictly offline with [OfflineNoOpRuleProvider].
 */
interface HolidayRuleProvider {
    fun arrangementFor(date: LocalDate): DayArrangement?
}

object OfflineNoOpRuleProvider : HolidayRuleProvider {
    override fun arrangementFor(date: LocalDate): DayArrangement? = null
}

data class UpcomingHoliday(
    val name: String,
    val date: LocalDate,
    val daysRemaining: Long,
)

object HolidayEngine {

    var ruleProvider: HolidayRuleProvider = OfflineNoOpRuleProvider

    private val MAJOR_COUNTDOWN_NAMES = setOf(
        "元旦", "除夕", "春节", "元宵节", "清明", "劳动节", "端午节", "中秋节", "国庆节", "冬至"
    )

    private val GREGORIAN_FESTIVALS: Map<Pair<Int, Int>, String> = mapOf(
        (1 to 1) to "元旦",
        (2 to 14) to "情人节",
        (3 to 8) to "妇女节",
        (5 to 1) to "劳动节",
        (5 to 4) to "青年节",
        (6 to 1) to "儿童节",
        (8 to 1) to "建军节",
        (9 to 10) to "教师节",
        (10 to 1) to "国庆节",
        (12 to 25) to "圣诞节",
    )

    fun festivalsOn(date: LocalDate): List<String> {
        val list = mutableListOf<String>()

        GREGORIAN_FESTIVALS[date.monthValue to date.dayOfMonth]?.let { list.add(it) }

        val lunar = LunarCalendar.toLunar(date)
        if (lunar != null && !lunar.isLeapMonth) {
            when (lunar.lunarMonth to lunar.lunarDay) {
                1 to 1 -> list.add("春节")
                1 to 15 -> list.add("元宵节")
                2 to 2 -> list.add("龙抬头")
                5 to 5 -> list.add("端午节")
                7 to 7 -> list.add("七夕")
                7 to 15 -> list.add("中元节")
                8 to 15 -> list.add("中秋节")
                9 to 9 -> list.add("重阳节")
                12 to 8 -> list.add("腊八节")
                12 to 23 -> list.add("小年")
            }
            if (LunarCalendar.isLunarNewYearEve(date)) {
                list.add("除夕")
            }
        }

        LunarCalendar.solarTerm(date)?.let { term ->
            if (!list.contains(term)) {
                list.add(term)
            }
        }

        return list
    }

    /**
     * Sub-label rendered below each day number in month.cal.
     * Pair(label, isHighlighted)
     */
    fun cellSubLabel(date: LocalDate, showLunar: Boolean): Pair<String, Boolean> {
        val fests = festivalsOn(date)
        if (fests.isNotEmpty()) {
            // Prefer major/short festival name on the cell
            val primary = fests.firstOrNull { it in MAJOR_COUNTDOWN_NAMES } ?: fests.first()
            return primary to true
        }
        if (!showLunar) return "" to false
        val lunar = LunarCalendar.toLunar(date) ?: return "" to false
        return lunar.shortLabel() to (lunar.lunarDay == 1)
    }

    /**
     * Finds the nearest upcoming major holidays / key solar terms starting after [fromDate].
     */
    fun upcomingHolidays(fromDate: LocalDate, limit: Int = 2): List<UpcomingHoliday> {
        val results = mutableListOf<UpcomingHoliday>()
        for (offset in 1..370) {
            val candidate = fromDate.plusDays(offset.toLong())
            val matches = festivalsOn(candidate).filter { it in MAJOR_COUNTDOWN_NAMES }
            for (name in matches) {
                if (results.none { it.name == name }) {
                    results.add(
                        UpcomingHoliday(
                            name = name,
                            date = candidate,
                            daysRemaining = ChronoUnit.DAYS.between(fromDate, candidate),
                        )
                    )
                    if (results.size >= limit) return results
                }
            }
        }
        return results
    }
}
