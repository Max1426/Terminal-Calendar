package net.everythingyuan.terminalcalendar.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import net.everythingyuan.terminalcalendar.data.CalendarDatabase

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val events = CalendarDatabase.get(appCtx).eventDao().getActiveReminderEvents()
                for (event in events) {
                    EventReminderScheduler.schedule(appCtx, event)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
