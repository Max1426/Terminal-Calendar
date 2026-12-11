package net.everythingyuan.terminalcalendar.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import net.everythingyuan.terminalcalendar.prefs.AppPrefs

/**
 * Switches launcher icon & display label seamlessly across the 6 manifest <activity-alias>
 * combinations (EN/ZH x Dark/LightSoft/LightVivid) without killing the app or losing data.
 */
object AppIdentityManager {

    enum class LauncherAlias(val className: String) {
        EN_DARK("net.everythingyuan.terminalcalendar.AliasEnDark"),
        EN_LIGHT("net.everythingyuan.terminalcalendar.AliasEnLight"),
        EN_LIGHT_VIVID("net.everythingyuan.terminalcalendar.AliasEnLightVivid"),
        ZH_DARK("net.everythingyuan.terminalcalendar.AliasZhDark"),
        ZH_LIGHT("net.everythingyuan.terminalcalendar.AliasZhLight"),
        ZH_LIGHT_VIVID("net.everythingyuan.terminalcalendar.AliasZhLightVivid"),
    }

    fun resolveTargetAlias(context: Context): LauncherAlias {
        val isZh = AppPrefs.savedAppNameMode(context) == AppPrefs.NAME_ZH
        val iconVariant = when (AppPrefs.savedIconMode(context)) {
            AppPrefs.ICON_LIGHT -> 1
            AppPrefs.ICON_LIGHT_VIVID -> 2
            AppPrefs.ICON_DARK -> 0
            else -> {
                val useLight = when (AppPrefs.savedThemeMode(context)) {
                    AppPrefs.THEME_LIGHT -> true
                    AppPrefs.THEME_DARK -> false
                    else -> {
                        val sysUiMode = context.applicationContext.resources.configuration.uiMode
                        (sysUiMode and Configuration.UI_MODE_NIGHT_MASK) != Configuration.UI_MODE_NIGHT_YES
                    }
                }
                if (useLight) 2 else 0
            }
        }
        return when {
            !isZh && iconVariant == 0 -> LauncherAlias.EN_DARK
            !isZh && iconVariant == 1 -> LauncherAlias.EN_LIGHT
            !isZh -> LauncherAlias.EN_LIGHT_VIVID
            iconVariant == 0 -> LauncherAlias.ZH_DARK
            iconVariant == 1 -> LauncherAlias.ZH_LIGHT
            else -> LauncherAlias.ZH_LIGHT_VIVID
        }
    }

    fun syncLauncherIdentity(context: Context): Boolean {
        val appCtx = context.applicationContext
        val pm = appCtx.packageManager
        val target = resolveTargetAlias(appCtx)

        val targetComp = ComponentName(appCtx, target.className)
        val targetState = pm.getComponentEnabledSetting(targetComp)
        val targetActive = targetState == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
            (target == LauncherAlias.EN_DARK && targetState == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)

        val others = LauncherAlias.entries.filter { it != target }
        val othersDisabled = others.all { other ->
            val st = pm.getComponentEnabledSetting(ComponentName(appCtx, other.className))
            st == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                (other != LauncherAlias.EN_DARK && st == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        }

        if (targetActive && othersDisabled) {
            return false
        }

        // Enable target first so a valid launcher entry is always present
        pm.setComponentEnabledSetting(
            targetComp,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        for (other in others) {
            pm.setComponentEnabledSetting(
                ComponentName(appCtx, other.className),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        return true
    }
}
