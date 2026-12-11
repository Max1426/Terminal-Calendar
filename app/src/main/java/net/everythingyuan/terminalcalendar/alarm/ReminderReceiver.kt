package net.everythingyuan.terminalcalendar.alarm

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import net.everythingyuan.terminalcalendar.MainActivity
import net.everythingyuan.terminalcalendar.R
import net.everythingyuan.terminalcalendar.prefs.AppPrefs

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val eventId = intent.getLongExtra(EventReminderScheduler.EXTRA_EVENT_ID, 0L)
        val title = intent.getStringExtra(EventReminderScheduler.EXTRA_EVENT_TITLE).orEmpty()
        val dateIso = intent.getStringExtra(EventReminderScheduler.EXTRA_EVENT_DATE).orEmpty()
        val timeRange = intent.getStringExtra(EventReminderScheduler.EXTRA_EVENT_TIME).orEmpty()
        if (title.isBlank()) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        EventReminderScheduler.ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (dateIso.isNotBlank()) {
                putExtra(MainActivity.EXTRA_JUMP_DATE, dateIso)
            }
        }
        val contentPi = PendingIntent.getActivity(
            context,
            (eventId and 0x7FFFFFFFL).toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val appTitle = AppPrefs.displayAppTitle(context)
        val body = buildString {
            if (dateIso.isNotBlank()) append(dateIso)
            if (timeRange.isNotBlank()) {
                if (isNotEmpty()) append(" · ")
                append(timeRange)
            }
        }.ifBlank { appTitle }

        val notification = NotificationCompat.Builder(context, EventReminderScheduler.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_pixel_calendar)
            .setContentTitle(">>> $title")
            .setContentText(body)
            .setColor(ContextCompat.getColor(context, R.color.exp_accent))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify((eventId and 0x7FFFFFFFL).toInt().coerceAtLeast(1), notification)
        }
    }
}
