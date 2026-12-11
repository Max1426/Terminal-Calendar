package net.everythingyuan.terminalcalendar

import net.everythingyuan.terminalcalendar.calendar.LunarCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LunarCalendarTest {

    @Test
    fun verifyDec2026LunarDates() {
        val nov1 = LunarCalendar.toLunar(LocalDate.of(2026, 12, 9))!!
        assertEquals(2026, nov1.lunarYear)
        assertEquals(11, nov1.lunarMonth)
        assertEquals(1, nov1.lunarDay)
        assertEquals("冬月", nov1.monthName)
        assertEquals("冬月", nov1.shortLabel())

        val today = LunarCalendar.toLunar(LocalDate.of(2026, 12, 11))!!
        assertEquals("丙午", today.ganZhiYear)
        assertEquals("马", today.zodiac)
        assertEquals("初三", today.dayName)
        assertEquals("丙午年(马) 冬月初三", today.fullLabel())
    }

    @Test
    fun verifySpringFestival2027AndLeapMonth2025() {
        val cny2027 = LunarCalendar.toLunar(LocalDate.of(2027, 2, 6))!!
        assertEquals(2027, cny2027.lunarYear)
        assertEquals(1, cny2027.lunarMonth)
        assertEquals(1, cny2027.lunarDay)
        assertFalse(cny2027.isLeapMonth)

        val eve2027 = LocalDate.of(2027, 2, 5)
        assertTrue(LunarCalendar.isLunarNewYearEve(eve2027))

        // 2025 has leap 6th month starting 2025-07-25
        val leapSix = LunarCalendar.toLunar(LocalDate.of(2025, 7, 25))!!
        assertEquals(2025, leapSix.lunarYear)
        assertEquals(6, leapSix.lunarMonth)
        assertEquals(1, leapSix.lunarDay)
        assertTrue(leapSix.isLeapMonth)
        assertEquals("闰六月", leapSix.monthName)
    }

    @Test
    fun verifyAstronomicalSolarTerms() {
        assertEquals("大雪", LunarCalendar.solarTerm(LocalDate.of(2026, 12, 7)))
        assertEquals("冬至", LunarCalendar.solarTerm(LocalDate.of(2026, 12, 22)))
        assertEquals("清明", LunarCalendar.solarTerm(LocalDate.of(2026, 4, 5)))
        assertEquals("立春", LunarCalendar.solarTerm(LocalDate.of(2027, 2, 4)))
        assertNotNull(LunarCalendar.toLunar(LocalDate.of(2100, 12, 31)))
    }
}
