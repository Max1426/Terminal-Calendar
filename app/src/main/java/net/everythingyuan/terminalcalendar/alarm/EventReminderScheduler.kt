package net.everythingyuan.terminalcalendar.alarm

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import net.everythingyuan.terminalcalendar.R
import net.everythingyuan.terminalcalendar.data.EventEntity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object EventReminderScheduler {

    const val CHANNEL_ID = "terminal_calendar_reminders"
    const val EXTRA_EVENT_ID = "extra_event_id"
    const val EXTRA_EVENT_TITLE = "extra_event_title"
    const val EXTRA_EVENT_DATE = "extra_event_date"
    const val EXTRA_EVENT_TIME = "extra_event_time"

    fun ensureChannel(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (mgr.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notif_channel_desc)
            enableVibration(true)
        }
        mgr.createNotificationChannel(channel)
    }

    fun computeTriggerMillis(event: EventEntity): Long? {
        if (event.isDone || event.reminderMinutesBefore < 0) return null
        val date = runCatching { LocalDate.parse(event.dateIso) }.getOrNull() ?: return null
        val baseMinute = if (event.isAllDay || event.startMinute == null) {
            9 * 60 // 09:00 for all-day reminders
        } else {
            event.startMinute
        }
        val baseTime = LocalTime.of((baseMinute / 60).coerceIn(0, 23), (baseMinute % 60).coerceIn(0, 59))
        val triggerDateTime = LocalDateTime.of(date, baseTime).minusMinutes(event.reminderMinutesBefore.toLong())
        return triggerDateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun schedule(context: Context, event: EventEntity) {
        if (event.id <= 0L) return
        cancel(context, event.id)
        val triggerMs = computeTriggerMillis(event) ?: return
        if (triggerMs <= System.currentTimeMillis()) return

        ensureChannel(context)
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pending = buildPendingIntent(context, event)

        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmMgr.canScheduleExactAlarms()
        } else {
            true
        }

        if (canExact) {
            runCatching {
                alarmMgr.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pending)
            }.onFailure {
                alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pending)
            }
        } else {
            alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pending)
        }
    }

    fun cancel(context: Context, eventId: Long) {
        if (eventId <= 0L) return
        val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java)
        val flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        val existing = PendingIntent.getBroadcast(context, requestCodeFor(eventId), intent, flags)
        if (existing != null) {
            alarmMgr.cancel(existing)
            existing.cancel()
        }
    }

    private fun buildPendingIntent(context: Context, event: EventEntity): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra(EXTRA_EVENT_ID, event.id)
            putExtra(EXTRA_EVENT_TITLE, event.title)
            putExtra(EXTRA_EVENT_DATE, event.dateIso)
            putExtra(EXTRA_EVENT_TIME, event.formattedTimeRange())
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, requestCodeFor(event.id), intent, flags)
    }

    private fun requestCodeFor(eventId: Long): Int = (eventId and 0x7FFFFFFFL).toInt()
}
