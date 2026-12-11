package net.everythingyuan.terminalcalendar

import android.app.Activity
import android.app.Application
import android.os.Bundle
import net.everythingyuan.terminalcalendar.alarm.EventReminderScheduler
import net.everythingyuan.terminalcalendar.audio.TerminalSoundController
import net.everythingyuan.terminalcalendar.prefs.AppPrefs
import net.everythingyuan.terminalcalendar.ui.AppIdentityManager

class TerminalCalendarApp : Application() {

    val soundController = TerminalSoundController()

    override fun onCreate() {
        super.onCreate()
        AppPrefs.applyThemeMode(AppPrefs.savedThemeMode(this))
        AppIdentityManager.syncLauncherIdentity(this)
        EventReminderScheduler.ensureChannel(this)
        soundController.init(this)

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityStarted(activity: Activity) = soundController.onActivityStarted()
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = soundController.onActivityStopped()
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
