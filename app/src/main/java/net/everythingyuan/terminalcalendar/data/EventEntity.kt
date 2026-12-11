package net.everythingyuan.terminalcalendar.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "calendar_events",
    indices = [Index(value = ["dateIso"])],
)
data class EventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val dateIso: String, // YYYY-MM-DD
    val isAllDay: Boolean = true,
    val startMinute: Int? = null, // 0..1439
    val endMinute: Int? = null,
    val categoryId: String = EventCategory.WORK.id,
    val isDone: Boolean = false,
    val reminderMinutesBefore: Int = -1, // -1 = none, 0 = on time, 15, 30, 60
    val notes: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
) {
    fun category(): EventCategory = EventCategory.fromId(categoryId)

    fun formattedTimeRange(): String {
        if (isAllDay || startMinute == null) return "全天"
        val start = formatMinute(startMinute)
        val end = endMinute?.let { formatMinute(it) }
        return if (end != null && end != start) "$start-$end" else start
    }

    companion object {
        fun formatMinute(minute: Int): String {
            val clamped = minute.coerceIn(0, 23 * 60 + 59)
            return "%02d:%02d".format(clamped / 60, clamped % 60)
        }
    }
}
