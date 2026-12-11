package net.everythingyuan.terminalcalendar.data

import net.everythingyuan.terminalcalendar.R

enum class EventCategory(
    val id: String,
    val label: String,
    val colorRes: Int,
) {
    WORK("work", "工作", R.color.exp_accent),
    LIFE("life", "日常", R.color.exp_green_fg),
    IMPORTANT("important", "重要", R.color.exp_red_fg),
    SPECIAL("special", "纪念", R.color.exp_purple_accent);

    companion object {
        fun fromId(id: String?): EventCategory =
            entries.firstOrNull { it.id == id } ?: WORK
    }
}
