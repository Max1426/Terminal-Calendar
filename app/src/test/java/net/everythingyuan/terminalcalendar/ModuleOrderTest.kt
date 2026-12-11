package net.everythingyuan.terminalcalendar

import net.everythingyuan.terminalcalendar.prefs.AppPrefs
import net.everythingyuan.terminalcalendar.prefs.HomeModule
import org.junit.Assert.assertEquals
import org.junit.Test

class ModuleOrderTest {

    @Test
    fun normalizePreservesCustomOrderAndDeduplicates() {
        val custom = AppPrefs.normalizeModuleOrder("agenda_log,month_cal,agenda_log,unknown,cmd")
        assertEquals(
            listOf(
                HomeModule.AGENDA_LOG,
                HomeModule.MONTH_CAL,
                HomeModule.CMD,
                HomeModule.TIME_BAR,
                HomeModule.TODAY_JSON,
                HomeModule.ACTIVITY_MAP,
            ),
            custom,
        )
    }

    @Test
    fun blankReturnsDefaultOrder() {
        assertEquals(HomeModule.entries.toList(), AppPrefs.normalizeModuleOrder(null))
        assertEquals(HomeModule.entries.toList(), AppPrefs.normalizeModuleOrder("   "))
    }
}
