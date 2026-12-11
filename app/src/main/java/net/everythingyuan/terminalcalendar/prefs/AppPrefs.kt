package net.everythingyuan.terminalcalendar.prefs

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

enum class HomeModule(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    CMD("cmd", "cmd >", "终端快捷指令栏"),
    TIME_BAR("time_bar", "time.bar", "时间进度像素流光条"),
    TODAY_JSON("today_json", "today.json", "状态总览与节日倒计时"),
    MONTH_CAL("month_cal", "month.cal", "月历主网格"),
    AGENDA_LOG("agenda_log", "agenda.log", "当日日程清单"),
    ACTIVITY_MAP("activity_map", "activity.map", "日程密度热力图");

    companion object {
        fun fromId(id: String): HomeModule? = entries.firstOrNull { it.id == id }
    }
}

object AppPrefs {
    const val PREFS_NAME = "terminal_calendar_ui"

    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_APP_NAME_MODE = "app_name_mode"
    private const val KEY_ICON_MODE = "icon_mode"
    private const val KEY_MODULE_ORDER = "module_order"
    private const val KEY_WEEK_START_MONDAY = "week_start_monday"
    private const val KEY_SHOW_LUNAR = "show_lunar"
    private const val KEY_TIME_BAR_MODE = "time_bar_mode"
    private const val KEY_PIXEL_ANIM = "pixel_bar_animation"
    private const val KEY_SOUND_ENABLED = "yuan_sound"

    const val THEME_DARK = "dark"
    const val THEME_LIGHT = "light"
    const val THEME_SYSTEM = "system"

    const val NAME_EN = "en"
    const val NAME_ZH = "zh"

    const val ICON_DARK = "dark"
    const val ICON_LIGHT = "light"
    const val ICON_LIGHT_VIVID = "light_vivid"
    const val ICON_FOLLOW = "follow"

    const val TIME_BAR_YEAR = "year"
    const val TIME_BAR_DAY = "day"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savedThemeMode(context: Context): String =
        prefs(context).getString(KEY_THEME_MODE, THEME_DARK) ?: THEME_DARK

    fun saveThemeMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_THEME_MODE, mode).apply()
    }

    fun applyThemeMode(mode: String) {
        AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
                THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }

    fun savedAppNameMode(context: Context): String =
        prefs(context).getString(KEY_APP_NAME_MODE, NAME_EN) ?: NAME_EN

    fun saveAppNameMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_APP_NAME_MODE, mode).apply()
    }

    fun displayAppTitle(context: Context): String =
        if (savedAppNameMode(context) == NAME_ZH) "终端日历" else "Terminal Calendar"

    fun savedIconMode(context: Context): String =
        prefs(context).getString(KEY_ICON_MODE, ICON_DARK) ?: ICON_DARK

    fun saveIconMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_ICON_MODE, mode).apply()
    }

    fun normalizeModuleOrder(raw: String?): List<HomeModule> {
        val result = mutableListOf<HomeModule>()
        val seen = mutableSetOf<HomeModule>()
        if (!raw.isNullOrBlank()) {
            for (token in raw.split(',')) {
                val mod = HomeModule.fromId(token.trim())
                if (mod != null && seen.add(mod)) {
                    result.add(mod)
                }
            }
        }
        for (mod in HomeModule.entries) {
            if (seen.add(mod)) {
                result.add(mod)
            }
        }
        return result
    }

    fun savedModuleOrder(context: Context): List<HomeModule> =
        normalizeModuleOrder(prefs(context).getString(KEY_MODULE_ORDER, null))

    fun saveModuleOrder(context: Context, order: List<HomeModule>) {
        val normalized = normalizeModuleOrder(order.joinToString(",") { it.id })
        prefs(context).edit()
            .putString(KEY_MODULE_ORDER, normalized.joinToString(",") { it.id })
            .apply()
    }

    fun resetModuleOrder(context: Context): List<HomeModule> {
        val def = HomeModule.entries.toList()
        saveModuleOrder(context, def)
        return def
    }

    fun isWeekStartMonday(context: Context): Boolean =
        prefs(context).getBoolean(KEY_WEEK_START_MONDAY, true)

    fun setWeekStartMonday(context: Context, monday: Boolean) {
        prefs(context).edit().putBoolean(KEY_WEEK_START_MONDAY, monday).apply()
    }

    fun isShowLunar(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SHOW_LUNAR, true)

    fun setShowLunar(context: Context, show: Boolean) {
        prefs(context).edit().putBoolean(KEY_SHOW_LUNAR, show).apply()
    }

    fun savedTimeBarMode(context: Context): String =
        prefs(context).getString(KEY_TIME_BAR_MODE, TIME_BAR_YEAR) ?: TIME_BAR_YEAR

    fun saveTimeBarMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_TIME_BAR_MODE, mode).apply()
    }

    fun isPixelAnimationEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_PIXEL_ANIM, true)

    fun setPixelAnimationEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PIXEL_ANIM, enabled).apply()
    }

    fun isSoundEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SOUND_ENABLED, true)

    fun setSoundEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SOUND_ENABLED, enabled).apply()
    }
}
