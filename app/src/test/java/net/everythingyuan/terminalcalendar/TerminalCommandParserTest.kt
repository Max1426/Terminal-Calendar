package net.everythingyuan.terminalcalendar

import net.everythingyuan.terminalcalendar.command.ParsedCommand
import net.everythingyuan.terminalcalendar.command.TerminalCommandParser
import net.everythingyuan.terminalcalendar.data.EventCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class TerminalCommandParserTest {

    private val today = LocalDate.of(2026, 12, 11) // Friday
    private val selected = LocalDate.of(2026, 12, 15)

    @Test
    fun slashCommandsWork() {
        assertEquals(ParsedCommand.JumpToDate(today), TerminalCommandParser.parse("/today", today, selected))
        assertEquals(ParsedCommand.JumpToMonth(YearMonth.of(2027, 2)), TerminalCommandParser.parse("/go 2027-02", today, selected))
        assertEquals(ParsedCommand.JumpToDate(LocalDate.of(2027, 2, 6)), TerminalCommandParser.parse("/go 2027-02-06", today, selected))
        assertEquals(ParsedCommand.JumpToNext, TerminalCommandParser.parse("/next", today, selected))
        assertEquals(ParsedCommand.ShowHelp, TerminalCommandParser.parse("/help", today, selected))
    }

    @Test
    fun quickAddEventParsing() {
        val tomorrow = TerminalCommandParser.parse("明天 15:00 项目评审 #工作", today, selected) as ParsedCommand.CreateEvent
        assertEquals(LocalDate.of(2026, 12, 12), tomorrow.date)
        assertFalse(tomorrow.isAllDay)
        assertEquals(15 * 60, tomorrow.startMinute)
        assertEquals(16 * 60, tomorrow.endMinute)
        assertEquals("项目评审", tomorrow.title)
        assertEquals(EventCategory.WORK, tomorrow.category)

        val range = TerminalCommandParser.parse("2027-01-01 09:30-11:00 元旦出行 #重要 @15m", today, selected) as ParsedCommand.CreateEvent
        assertEquals(LocalDate.of(2027, 1, 1), range.date)
        assertEquals(9 * 60 + 30, range.startMinute)
        assertEquals(11 * 60, range.endMinute)
        assertEquals("元旦出行", range.title)
        assertEquals(EventCategory.IMPORTANT, range.category)
        assertEquals(15, range.reminderMinutesBefore)

        val allDay = TerminalCommandParser.parse("12/25 圣诞聚餐 #纪念", today, selected) as ParsedCommand.CreateEvent
        assertEquals(LocalDate.of(2026, 12, 25), allDay.date)
        assertTrue(allDay.isAllDay)
        assertEquals("圣诞聚餐", allDay.title)
        assertEquals(EventCategory.SPECIAL, allDay.category)
    }

    @Test
    fun naturalChineseSpeechParsing() {
        val brush = TerminalCommandParser.parse("假设我明天早上七点要耍牙", today, selected) as ParsedCommand.CreateEvent
        assertEquals(LocalDate.of(2026, 12, 12), brush.date)
        assertFalse(brush.isAllDay)
        assertEquals(7 * 60, brush.startMinute)
        assertEquals(8 * 60, brush.endMinute)
        assertEquals("耍牙", brush.title)

        val gym = TerminalCommandParser.parse("今晚8点半去健身 #日常 @15m", today, selected) as ParsedCommand.CreateEvent
        assertEquals(today, gym.date)
        assertEquals(20 * 60 + 30, gym.startMinute)
        assertEquals("健身", gym.title)
        assertEquals(EventCategory.LIFE, gym.category)
        assertEquals(15, gym.reminderMinutesBefore)

        val review = TerminalCommandParser.parse("后天下午3点一刻开项目评审会 #工作", today, selected) as ParsedCommand.CreateEvent
        assertEquals(LocalDate.of(2026, 12, 13), review.date)
        assertEquals(15 * 60 + 15, review.startMinute)
        assertEquals("开项目评审会", review.title)

        val dinner = TerminalCommandParser.parse("12月25日晚上7点半和朋友聚餐 #纪念", today, selected) as ParsedCommand.CreateEvent
        assertEquals(LocalDate.of(2026, 12, 25), dinner.date)
        assertEquals(19 * 60 + 30, dinner.startMinute)
        assertEquals("和朋友聚餐", dinner.title)
        assertEquals(EventCategory.SPECIAL, dinner.category)

        val apples = TerminalCommandParser.parse("买2个苹果", today, selected) as ParsedCommand.CreateEvent
        assertEquals(selected, apples.date)
        assertTrue(apples.isAllDay)
        assertEquals("买2个苹果", apples.title)
    }

    @Test
    fun twoSequentialMorningEventsOnTomorrow() {
        val first = TerminalCommandParser.parse("明天早上七点刷牙", today, selected) as ParsedCommand.CreateEvent
        assertEquals(LocalDate.of(2026, 12, 12), first.date)
        assertFalse(first.isAllDay)
        assertEquals(7 * 60, first.startMinute)
        assertEquals(8 * 60, first.endMinute)
        assertEquals("刷牙", first.title)

        val second = TerminalCommandParser.parse("明天早上九点看视频", today, selected) as ParsedCommand.CreateEvent
        assertEquals(LocalDate.of(2026, 12, 12), second.date)
        assertFalse(second.isAllDay)
        assertEquals(9 * 60, second.startMinute)
        assertEquals(10 * 60, second.endMinute)
        assertEquals("看视频", second.title)
    }

    @Test
    fun blankInputReturnsError() {
        assertTrue(TerminalCommandParser.parse("   ", today, selected) is ParsedCommand.Error)
    }
}
