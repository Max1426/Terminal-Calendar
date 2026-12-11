-keep class net.everythingyuan.terminalcalendar.data.** { *; }
-keep class net.everythingyuan.terminalcalendar.alarm.** { *; }
-keepclassmembers class * extends android.app.Activity {
    public void *(android.view.View);
}
