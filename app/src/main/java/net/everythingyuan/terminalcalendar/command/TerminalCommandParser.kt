package net.everythingyuan.terminalcalendar.command

import net.everythingyuan.terminalcalendar.data.EventCategory
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

sealed class ParsedCommand {
    data class JumpToDate(val date: LocalDate) : ParsedCommand()
    data class JumpToMonth(val yearMonth: YearMonth) : ParsedCommand()
    data object JumpToNext : ParsedCommand()
    data object ShowHelp : ParsedCommand()
    data class CreateEvent(
        val title: String,
        val date: LocalDate,
        val isAllDay: Boolean,
        val startMinute: Int?,
        val endMinute: Int?,
        val category: EventCategory,
        val reminderMinutesBefore: Int,
    ) : ParsedCommand()

    data class Error(val message: String) : ParsedCommand()
}

/**
 * Offline terminal quick-command & natural Chinese short-phrase parser for the `cmd >` panel.
 */
object TerminalCommandParser {

    private val FULL_DATE_SLASH_REGEX = Regex("""^(\d{4})[-/](\d{1,2})[-/](\d{1,2})$""")
    private val YEAR_MONTH_REGEX = Regex("""^(\d{4})[-/](\d{1,2})$""")
    private val SHORT_DATE_EXACT_REGEX = Regex("""^(\d{1,2})[/-](\d{1,2})$""")
    private val CN_DATE_EXACT_REGEX = Regex("""^(\d{1,2})月(\d{1,2})[日号]?$""")

    private val TAG_HASH_REGEX = Regex("""#([A-Za-z0-9_\u4e00-\u9fa5]+)""")
    private val REMINDER_AT_REGEX = Regex("""@([A-Za-z0-9_\u4e00-\u9fa5]+)""")

    private val INLINE_FULL_DATE_REGEX = Regex("""(\d{4})[-/](\d{1,2})[-/](\d{1,2})""")
    private val INLINE_YMD_CN_REGEX = Regex("""(\d{4})年(\d{1,2})月(\d{1,2})[日号]?""")
    private val INLINE_MD_CN_REGEX = Regex("""(\d{1,2})月(\d{1,2})[日号]?""")
    private val INLINE_MD_SLASH_REGEX = Regex("""(?<!\d)(\d{1,2})[/-](\d{1,2})(?!\d)""")
    private val INLINE_REL_DATE_REGEX = Regex("""(大后天|后天|明早|明晚|明天|明日|今早|今晚|今天|今日)""")
    private val INLINE_WEEKDAY_REGEX = Regex("""(下(?:周|星期)[一二三四五六日天]|(?:这|本)?(?:周|星期)[一二三四五六日天])""")

    private val INLINE_TIME_RANGE_REGEX = Regex("""(\d{1,2}):(\d{2})\s*[-~到至]\s*(\d{1,2}):(\d{2})""")
    private val INLINE_TIME_COLON_REGEX = Regex("""(凌晨|早上|早晨|清晨|上午|中午|下午|傍晚|晚上)?\s*(\d{1,2}):(\d{2})""")
    private val INLINE_TIME_CN_REGEX = Regex(
        """(凌晨|早上|早晨|清晨|上午|中午|下午|傍晚|晚上)?\s*([零〇一二两三四五六七八九十\d]{1,3})\s*[点时時]\s*(半|一刻|三刻|[零〇一二三四五六七八九十\d]{1,3}分?)?"""
    )

    private val LEADING_FILLER_REGEX = Regex(
        """^(?:假设我|假如我|如果我|帮我记一下|帮我记录|帮我记|麻烦帮我|请帮我|提醒我|记得|别忘了|我要去|我要|我想|我打算|我计划|我需要|我得|准备|打算|要去|要|去|早上|早晨|清晨|上午|中午|下午|傍晚|晚上|在|于|的|，|,|。|；|;)+\s*"""
    )

    fun parse(rawInput: String, today: LocalDate, selectedDate: LocalDate): ParsedCommand {
        val input = rawInput.trim().replace('：', ':')
        if (input.isBlank()) {
            return ParsedCommand.Error("请输入指令或日程内容，例如：明天早上七点刷牙")
        }

        if (input.startsWith("/")) {
            return parseSlashCommand(input, today)
        }

        return parseQuickEvent(input, today, selectedDate)
    }

    private fun parseSlashCommand(input: String, today: LocalDate): ParsedCommand {
        val parts = input.split(Regex("""\s+""")).filter { it.isNotBlank() }
        val cmd = parts[0].lowercase()
        return when (cmd) {
            "/today", "/t" -> ParsedCommand.JumpToDate(today)
            "/next", "/n" -> ParsedCommand.JumpToNext
            "/help", "/h", "/?" -> ParsedCommand.ShowHelp
            "/go", "/g" -> {
                if (parts.size < 2) {
                    return ParsedCommand.Error("用法：/go 2027-02 或 /go 2027-02-06")
                }
                val arg = parts[1]
                parseExplicitDateOrMonth(arg, today)
                    ?: ParsedCommand.Error("无法识别日期格式：$arg（支持 YYYY-MM 或 YYYY-MM-DD）")
            }
            else -> ParsedCommand.Error("未知指令 $cmd，输入 /help 查看可用语法")
        }
    }

    private fun parseExplicitDateOrMonth(token: String, today: LocalDate): ParsedCommand? {
        YEAR_MONTH_REGEX.matchEntire(token)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            return runCatching { ParsedCommand.JumpToMonth(YearMonth.of(y, mo)) }.getOrNull()
        }
        FULL_DATE_SLASH_REGEX.matchEntire(token)?.let { m ->
            val y = m.groupValues[1].toInt()
            val mo = m.groupValues[2].toInt()
            val d = m.groupValues[3].toInt()
            return runCatching { ParsedCommand.JumpToDate(LocalDate.of(y, mo, d)) }.getOrNull()
        }
        val m = SHORT_DATE_EXACT_REGEX.matchEntire(token) ?: CN_DATE_EXACT_REGEX.matchEntire(token)
        if (m != null) {
            val mo = m.groupValues[1].toInt()
            val d = m.groupValues[2].toInt()
            return runCatching { ParsedCommand.JumpToDate(LocalDate.of(today.year, mo, d)) }.getOrNull()
        }
        return null
    }

    private fun parseQuickEvent(input: String, today: LocalDate, selectedDate: LocalDate): ParsedCommand {
        var remaining = input
        var category = EventCategory.WORK
        var reminderMin = -1

        remaining = TAG_HASH_REGEX.replace(remaining) { mr ->
            val cat = parseCategoryTag(mr.groupValues[1])
            if (cat != null) {
                category = cat
                " "
            } else {
                mr.value
            }
        }

        remaining = REMINDER_AT_REGEX.replace(remaining) { mr ->
            val rem = parseReminderTag(mr.groupValues[1])
            if (rem != null) {
                reminderMin = rem
                " "
            } else {
                mr.value
            }
        }

        val (afterDate, extractedDate, periodHint) = extractDate(remaining, today)
        remaining = afterDate

        val (afterTime, startMin, endMin) = extractTime(remaining, periodHint)
        remaining = afterTime

        val rawTitle = remaining.trim().trim('，', ',', '。', '；', ';')
        var cleaned = rawTitle
        while (true) {
            val next = LEADING_FILLER_REGEX.replace(cleaned, "").trim()
            if (next == cleaned) break
            cleaned = next
        }
        val title = cleaned.trim('，', ',', '。', '；', ';').ifBlank { rawTitle }
        if (title.isBlank()) {
            return ParsedCommand.Error("请补充日程标题，例如：明天早上七点刷牙")
        }

        val finalDate = extractedDate ?: selectedDate
        val isAllDay = startMin == null
        return ParsedCommand.CreateEvent(
            title = title,
            date = finalDate,
            isAllDay = isAllDay,
            startMinute = startMin,
            endMinute = endMin,
            category = category,
            reminderMinutesBefore = reminderMin,
        )
    }

    private data class DateExtraction(
        val remaining: String,
        val date: LocalDate?,
        val periodHint: String?,
    )

    private fun extractDate(text: String, today: LocalDate): DateExtraction {
        INLINE_FULL_DATE_REGEX.find(text)?.let { m ->
            val d = runCatching {
                LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            }.getOrNull()
            if (d != null) {
                return DateExtraction(text.removeRange(m.range), d, null)
            }
        }
        INLINE_YMD_CN_REGEX.find(text)?.let { m ->
            val d = runCatching {
                LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            }.getOrNull()
            if (d != null) {
                return DateExtraction(text.removeRange(m.range), d, null)
            }
        }
        INLINE_MD_CN_REGEX.find(text)?.let { m ->
            val d = runCatching {
                LocalDate.of(today.year, m.groupValues[1].toInt(), m.groupValues[2].toInt())
            }.getOrNull()
            if (d != null) {
                return DateExtraction(text.removeRange(m.range), d, null)
            }
        }
        INLINE_REL_DATE_REGEX.find(text)?.let { m ->
            val tok = m.groupValues[1]
            val (d, hint) = when (tok) {
                "大后天" -> today.plusDays(3) to null
                "后天" -> today.plusDays(2) to null
                "明早" -> today.plusDays(1) to "早上"
                "明晚" -> today.plusDays(1) to "晚上"
                "明天", "明日" -> today.plusDays(1) to null
                "今早" -> today to "早上"
                "今晚" -> today to "晚上"
                else -> today to null
            }
            return DateExtraction(text.removeRange(m.range), d, hint)
        }
        INLINE_WEEKDAY_REGEX.find(text)?.let { m ->
            val tok = m.groupValues[1]
            val dow = parseChineseDayOfWeek(tok.last())
            if (dow != null) {
                val d = if (tok.startsWith("下")) {
                    val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
                    nextMonday.plusDays((dow.value - 1).toLong())
                } else {
                    today.with(TemporalAdjusters.nextOrSame(dow))
                }
                return DateExtraction(text.removeRange(m.range), d, null)
            }
        }
        INLINE_MD_SLASH_REGEX.find(text)?.let { m ->
            val d = runCatching {
                LocalDate.of(today.year, m.groupValues[1].toInt(), m.groupValues[2].toInt())
            }.getOrNull()
            if (d != null) {
                return DateExtraction(text.removeRange(m.range), d, null)
            }
        }
        return DateExtraction(text, null, null)
    }

    private data class TimeExtraction(
        val remaining: String,
        val startMinute: Int?,
        val endMinute: Int?,
    )

    private fun extractTime(text: String, periodHint: String?): TimeExtraction {
        INLINE_TIME_RANGE_REGEX.find(text)?.let { m ->
            val s = toMinutes(m.groupValues[1].toInt(), m.groupValues[2].toInt())
            val e = toMinutes(m.groupValues[3].toInt(), m.groupValues[4].toInt())
            if (s != null && e != null) {
                val finalEnd = if (e >= s) e else (s + 60).coerceAtMost(23 * 60 + 59)
                return TimeExtraction(text.removeRange(m.range), s, finalEnd)
            }
        }

        INLINE_TIME_COLON_REGEX.find(text)?.let { m ->
            val period = m.groupValues[1].ifBlank { periodHint.orEmpty() }
            val rawHour = m.groupValues[2].toIntOrNull()
            val rawMin = m.groupValues[3].toIntOrNull()
            if (rawHour != null && rawMin != null) {
                val adjHour = adjustHourByPeriod(rawHour, period)
                val s = toMinutes(adjHour, rawMin)
                if (s != null) {
                    return TimeExtraction(text.removeRange(m.range), s, (s + 60).coerceAtMost(23 * 60 + 59))
                }
            }
        }

        INLINE_TIME_CN_REGEX.find(text)?.let { m ->
            val period = m.groupValues[1].ifBlank { periodHint.orEmpty() }
            val rawHour = parseChineseNumber(m.groupValues[2])
            if (rawHour != null && rawHour in 0..23) {
                val adjHour = adjustHourByPeriod(rawHour, period)
                val minPart = m.groupValues[3]
                val min = when {
                    minPart.isBlank() -> 0
                    minPart == "半" -> 30
                    minPart == "一刻" -> 15
                    minPart == "三刻" -> 45
                    else -> parseChineseNumber(minPart.removeSuffix("分"))
                }
                if (min != null && min in 0..59) {
                    val s = toMinutes(adjHour, min)
                    if (s != null) {
                        return TimeExtraction(text.removeRange(m.range), s, (s + 60).coerceAtMost(23 * 60 + 59))
                    }
                }
            }
        }

        return TimeExtraction(text, null, null)
    }

    private fun adjustHourByPeriod(hour: Int, period: String): Int = when (period) {
        "下午", "傍晚", "晚上" -> if (hour in 1..11) hour + 12 else hour
        "中午" -> if (hour in 1..10) hour + 12 else hour
        "凌晨" -> if (hour == 12) 0 else hour
        else -> hour
    }

    private fun parseChineseNumber(raw: String): Int? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        s.toIntOrNull()?.let { return it }

        val digits = mapOf(
            '零' to 0, '〇' to 0, '一' to 1, '二' to 2, '两' to 2,
            '三' to 3, '四' to 4, '五' to 5, '六' to 6, '七' to 7,
            '八' to 8, '九' to 9,
        )
        if (s.length == 1) {
            return if (s[0] == '十') 10 else digits[s[0]]
        }
        val tenIdx = s.indexOf('十')
        if (tenIdx >= 0) {
            val tens = if (tenIdx == 0) 1 else (digits[s[0]] ?: return null)
            val ones = if (tenIdx == s.lastIndex) 0 else (digits[s.last()] ?: return null)
            return tens * 10 + ones
        }
        // e.g., 零五 -> 5
        var value = 0
        for (ch in s) {
            val d = digits[ch] ?: return null
            value = value * 10 + d
        }
        return value
    }

    private fun parseChineseDayOfWeek(ch: Char): DayOfWeek? = when (ch) {
        '一' -> DayOfWeek.MONDAY
        '二' -> DayOfWeek.TUESDAY
        '三' -> DayOfWeek.WEDNESDAY
        '四' -> DayOfWeek.THURSDAY
        '五' -> DayOfWeek.FRIDAY
        '六' -> DayOfWeek.SATURDAY
        '日', '天' -> DayOfWeek.SUNDAY
        else -> null
    }

    private fun toMinutes(hour: Int, minute: Int): Int? {
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    private fun parseCategoryTag(tag: String): EventCategory? = when (tag.lowercase()) {
        "工作", "work" -> EventCategory.WORK
        "日常", "生活", "life" -> EventCategory.LIFE
        "重要", "紧急", "imp", "important" -> EventCategory.IMPORTANT
        "纪念", "生日", "special" -> EventCategory.SPECIAL
        else -> null
    }

    private fun parseReminderTag(tag: String): Int? = when (tag.lowercase()) {
        "准时", "0", "0m" -> 0
        "15", "15m", "15分", "15分钟" -> 15
        "30", "30m", "30分", "30分钟" -> 30
        "1h", "60", "60m", "1小时" -> 60
        else -> null
    }
}
