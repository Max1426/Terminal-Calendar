package net.everythingyuan.terminalcalendar

import net.everythingyuan.terminalcalendar.calendar.HolidayEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HolidayEngineTest {

    @Test
    fun upcomingHolidaysFromDec11_2026() {
        val base = LocalDate.of(2026, 12, 11)
        val upcoming = HolidayEngine.upcomingHolidays(base, limit = 2)
        assertEquals(2, upcoming.size)
        assertEquals("冬至", upcoming[0].name)
        assertEquals(11L, upcoming[0].daysRemaining)
        assertEquals("元旦", upcoming[1].name)
        assertEquals(21L, upcoming[1].daysRemaining)
    }

    @Test
    fun festivalsAndEveDetection() {
        assertTrue(HolidayEngine.festivalsOn(LocalDate.of(2027, 2, 5)).contains("除夕"))
        assertTrue(HolidayEngine.festivalsOn(LocalDate.of(2027, 2, 6)).contains("春节"))
        assertTrue(HolidayEngine.festivalsOn(LocalDate.of(2026, 10, 1)).contains("国庆节"))
        assertTrue(HolidayEngine.festivalsOn(LocalDate.of(2026, 4, 5)).contains("清明"))
    }
}
