package net.everythingyuan.terminalcalendar

import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.everythingyuan.terminalcalendar.alarm.EventReminderScheduler
import net.everythingyuan.terminalcalendar.data.CalendarDatabase
import net.everythingyuan.terminalcalendar.prefs.AppPrefs
import net.everythingyuan.terminalcalendar.prefs.HomeModule
import net.everythingyuan.terminalcalendar.ui.AmbientStarfieldView
import net.everythingyuan.terminalcalendar.ui.AppIdentityManager
import java.util.Collections

class SettingsActivity : AppCompatActivity() {

    private lateinit var starfieldView: AmbientStarfieldView
    private lateinit var rootScroll: NestedScrollView
    private lateinit var btnBack: View
    private lateinit var tvSettingsVersion: TextView

    private lateinit var tvAppearanceSummary: TextView
    private lateinit var chipNameEn: TextView
    private lateinit var chipNameZh: TextView
    private lateinit var chipThemeDark: TextView
    private lateinit var chipThemeLight: TextView
    private lateinit var chipThemeAuto: TextView
    private lateinit var cardIconDark: View
    private lateinit var tvIconDarkTitle: TextView
    private lateinit var cardIconLight: View
    private lateinit var tvIconLightTitle: TextView
    private lateinit var cardIconLightVivid: View
    private lateinit var tvIconLightVividTitle: TextView
    private lateinit var chipIconFollow: TextView

    private lateinit var btnResetLayout: TextView
    private lateinit var layoutRowsContainer: LinearLayout

    private lateinit var chipWeekMon: TextView
    private lateinit var chipWeekSun: TextView
    private lateinit var rowShowLunar: View
    private lateinit var tvToggleLunar: TextView
    private lateinit var chipTimeYear: TextView
    private lateinit var chipTimeDay: TextView

    private lateinit var rowSound: View
    private lateinit var tvToggleSound: TextView
    private lateinit var rowPixelAnim: View
    private lateinit var tvTogglePixelAnim: TextView

    private lateinit var tvDataSummary: TextView
    private lateinit var btnClearDone: TextView
    private lateinit var btnClearAll: TextView
    private lateinit var btnViewLicense: TextView

    private val soundController get() = (application as TerminalCalendarApp).soundController
    private val dao by lazy { CalendarDatabase.get(this).eventDao() }
    private var moduleOrder: MutableList<HomeModule> = mutableListOf()

    override fun onCreate(savedInstanceState: Bundle?) {
        AppPrefs.applyThemeMode(AppPrefs.savedThemeMode(this))
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        configureSystemBars()
        bindViews()
        moduleOrder = AppPrefs.savedModuleOrder(this).toMutableList()
        renderAll()
        refreshDataStats()
    }

    override fun onStart() {
        super.onStart()
        starfieldView.setAnimationActive(AppPrefs.isPixelAnimationEnabled(this))
    }

    override fun onStop() {
        starfieldView.setAnimationActive(false)
        super.onStop()
    }

    private fun configureSystemBars() {
        val lightBars = !isNightMode()
        window.statusBarColor = c(R.color.exp_bg)
        window.navigationBarColor = c(R.color.exp_nav_bar)
        WindowCompat.getInsetsController(window, window.decorView)?.apply {
            isAppearanceLightStatusBars = lightBars
            isAppearanceLightNavigationBars = lightBars
        }
    }

    private fun bindViews() {
        starfieldView = findViewById(R.id.starfieldView)
        rootScroll = findViewById(R.id.rootScroll)
        ViewCompat.setOnApplyWindowInsetsListener(rootScroll) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        btnBack = findViewById(R.id.btnBack)
        tvSettingsVersion = findViewById(R.id.tvSettingsVersion)
        tvSettingsVersion.text = "v${BuildConfig.VERSION_NAME}"

        tvAppearanceSummary = findViewById(R.id.tvAppearanceSummary)
        chipNameEn = findViewById(R.id.chipNameEn)
        chipNameZh = findViewById(R.id.chipNameZh)
        chipThemeDark = findViewById(R.id.chipThemeDark)
        chipThemeLight = findViewById(R.id.chipThemeLight)
        chipThemeAuto = findViewById(R.id.chipThemeAuto)
        cardIconDark = findViewById(R.id.cardIconDark)
        tvIconDarkTitle = findViewById(R.id.tvIconDarkTitle)
        cardIconLight = findViewById(R.id.cardIconLight)
        tvIconLightTitle = findViewById(R.id.tvIconLightTitle)
        cardIconLightVivid = findViewById(R.id.cardIconLightVivid)
        tvIconLightVividTitle = findViewById(R.id.tvIconLightVividTitle)
        chipIconFollow = findViewById(R.id.chipIconFollow)

        btnResetLayout = findViewById(R.id.btnResetLayout)
        layoutRowsContainer = findViewById(R.id.layoutRowsContainer)

        chipWeekMon = findViewById(R.id.chipWeekMon)
        chipWeekSun = findViewById(R.id.chipWeekSun)
        rowShowLunar = findViewById(R.id.rowShowLunar)
        tvToggleLunar = findViewById(R.id.tvToggleLunar)
        chipTimeYear = findViewById(R.id.chipTimeYear)
        chipTimeDay = findViewById(R.id.chipTimeDay)

        rowSound = findViewById(R.id.rowSound)
        tvToggleSound = findViewById(R.id.tvToggleSound)
        rowPixelAnim = findViewById(R.id.rowPixelAnim)
        tvTogglePixelAnim = findViewById(R.id.tvTogglePixelAnim)

        tvDataSummary = findViewById(R.id.tvDataSummary)
        btnClearDone = findViewById(R.id.btnClearDone)
        btnClearAll = findViewById(R.id.btnClearAll)
        btnViewLicense = findViewById(R.id.btnViewLicense)

        btnBack.setOnClickListener {
            playClick()
            finish()
        }

        chipNameEn.setOnClickListener { selectAppName(AppPrefs.NAME_EN) }
        chipNameZh.setOnClickListener { selectAppName(AppPrefs.NAME_ZH) }

        chipThemeDark.setOnClickListener { selectThemeMode(AppPrefs.THEME_DARK) }
        chipThemeLight.setOnClickListener { selectThemeMode(AppPrefs.THEME_LIGHT) }
        chipThemeAuto.setOnClickListener { selectThemeMode(AppPrefs.THEME_SYSTEM) }

        cardIconDark.setOnClickListener { selectIconMode(AppPrefs.ICON_DARK) }
        cardIconLight.setOnClickListener { selectIconMode(AppPrefs.ICON_LIGHT) }
        cardIconLightVivid.setOnClickListener { selectIconMode(AppPrefs.ICON_LIGHT_VIVID) }
        chipIconFollow.setOnClickListener { selectIconMode(AppPrefs.ICON_FOLLOW) }

        btnResetLayout.setOnClickListener {
            playClick()
            moduleOrder = AppPrefs.resetModuleOrder(this).toMutableList()
            renderLayoutRows()
            toast("板块顺序已恢复默认")
        }

        chipWeekMon.setOnClickListener {
            playClick()
            AppPrefs.setWeekStartMonday(this, true)
            renderCalendarPrefs()
        }
        chipWeekSun.setOnClickListener {
            playClick()
            AppPrefs.setWeekStartMonday(this, false)
            renderCalendarPrefs()
        }
        rowShowLunar.setOnClickListener {
            playClick()
            AppPrefs.setShowLunar(this, !AppPrefs.isShowLunar(this))
            renderCalendarPrefs()
        }
        chipTimeYear.setOnClickListener {
            playClick()
            AppPrefs.saveTimeBarMode(this, AppPrefs.TIME_BAR_YEAR)
            renderCalendarPrefs()
        }
        chipTimeDay.setOnClickListener {
            playClick()
            AppPrefs.saveTimeBarMode(this, AppPrefs.TIME_BAR_DAY)
            renderCalendarPrefs()
        }

        rowSound.setOnClickListener {
            val next = !soundController.isEnabled
            soundController.setEnabled(this, next)
            renderInteractionPrefs()
        }

        rowPixelAnim.setOnClickListener {
            playClick()
            val next = !AppPrefs.isPixelAnimationEnabled(this)
            AppPrefs.setPixelAnimationEnabled(this, next)
            starfieldView.setAnimationActive(next)
            renderInteractionPrefs()
        }

        btnClearDone.setOnClickListener { confirmClearDone() }
        btnClearAll.setOnClickListener { confirmClearAll() }
        btnViewLicense.setOnClickListener {
            playClick()
            showFontLicenseDialog()
        }
    }

    private fun selectAppName(mode: String) {
        if (AppPrefs.savedAppNameMode(this) == mode) return
        playClick()
        AppPrefs.saveAppNameMode(this, mode)
        val changed = AppIdentityManager.syncLauncherIdentity(this)
        renderAppearance()
        val label = if (mode == AppPrefs.NAME_ZH) "终端日历" else "Terminal Calendar"
        toast(if (changed) "已切换为「$label」，桌面名称 1-3 秒内刷新" else "已设为「$label」")
    }

    private fun selectThemeMode(mode: String) {
        if (AppPrefs.savedThemeMode(this) == mode) return
        playClick()
        AppPrefs.saveThemeMode(this, mode)
        AppPrefs.applyThemeMode(mode)
        AppIdentityManager.syncLauncherIdentity(this)
        renderAppearance()
    }

    private fun selectIconMode(mode: String) {
        if (AppPrefs.savedIconMode(this) == mode) return
        playClick()
        AppPrefs.saveIconMode(this, mode)
        val changed = AppIdentityManager.syncLauncherIdentity(this)
        renderAppearance()
        toast(if (changed) "桌面图标已切换，1-3 秒内刷新" else "已更新图标模式")
    }

    private fun moveModule(index: Int, delta: Int) {
        val target = index + delta
        if (target !in moduleOrder.indices) return
        playClick()
        Collections.swap(moduleOrder, index, target)
        AppPrefs.saveModuleOrder(this, moduleOrder)
        renderLayoutRows()
    }

    private fun renderAll() {
        renderAppearance()
        renderLayoutRows()
        renderCalendarPrefs()
        renderInteractionPrefs()
    }

    private fun renderAppearance() {
        val nameMode = AppPrefs.savedAppNameMode(this)
        styleChip(chipNameEn, nameMode == AppPrefs.NAME_EN, "[*Terminal Calendar]", "[Terminal Calendar]")
        styleChip(chipNameZh, nameMode == AppPrefs.NAME_ZH, "[*终端日历]", "[终端日历]")

        val theme = AppPrefs.savedThemeMode(this)
        styleChip(chipThemeDark, theme == AppPrefs.THEME_DARK, "[*深色]", "[深色]")
        styleChip(chipThemeLight, theme == AppPrefs.THEME_LIGHT, "[*浅色]", "[浅色]")
        styleChip(chipThemeAuto, theme == AppPrefs.THEME_SYSTEM, "[*自动]", "[自动]")

        tvAppearanceSummary.text = when (theme) {
            AppPrefs.THEME_DARK -> "深色"
            AppPrefs.THEME_LIGHT -> "浅色"
            else -> "自动"
        }

        val icon = AppPrefs.savedIconMode(this)
        styleIconCard(cardIconDark, tvIconDarkTitle, icon == AppPrefs.ICON_DARK)
        styleIconCard(cardIconLight, tvIconLightTitle, icon == AppPrefs.ICON_LIGHT)
        styleIconCard(cardIconLightVivid, tvIconLightVividTitle, icon == AppPrefs.ICON_LIGHT_VIVID)
        styleChip(chipIconFollow, icon == AppPrefs.ICON_FOLLOW, "[*跟随主题]", "[跟随主题]")
    }

    private fun styleIconCard(card: View, title: TextView, active: Boolean) {
        card.setBackgroundResource(if (active) R.drawable.bg_terminal_selected else R.drawable.bg_terminal_action)
        title.setTextColor(c(if (active) R.color.exp_accent else R.color.exp_text_primary))
    }

    private fun renderLayoutRows() {
        layoutRowsContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        for ((idx, mod) in moduleOrder.withIndex()) {
            val row = inflater.inflate(R.layout.item_layout_module, layoutRowsContainer, false)
            val tvIdx = row.findViewById<TextView>(R.id.tvModIndex)
            val tvId = row.findViewById<TextView>(R.id.tvModId)
            val tvDesc = row.findViewById<TextView>(R.id.tvModDesc)
            val btnUp = row.findViewById<TextView>(R.id.btnMoveUp)
            val btnDown = row.findViewById<TextView>(R.id.btnMoveDown)

            tvIdx.text = "%02d".format(idx + 1)
            tvId.text = mod.title
            tvDesc.text = mod.subtitle

            val canUp = idx > 0
            val canDown = idx < moduleOrder.lastIndex
            btnUp.isEnabled = canUp
            btnDown.isEnabled = canDown
            btnUp.setTextColor(c(if (canUp) R.color.exp_accent else R.color.exp_text_hint))
            btnDown.setTextColor(c(if (canDown) R.color.exp_accent else R.color.exp_text_hint))

            btnUp.setOnClickListener { moveModule(idx, -1) }
            btnDown.setOnClickListener { moveModule(idx, +1) }
            layoutRowsContainer.addView(row)
        }
    }

    private fun renderCalendarPrefs() {
        val mon = AppPrefs.isWeekStartMonday(this)
        styleChip(chipWeekMon, mon, "[*周一]", "[周一]")
        styleChip(chipWeekSun, !mon, "[*周日]", "[周日]")

        styleToggle(tvToggleLunar, AppPrefs.isShowLunar(this))

        val isYear = AppPrefs.savedTimeBarMode(this) != AppPrefs.TIME_BAR_DAY
        styleChip(chipTimeYear, isYear, "[*YEAR]", "[YEAR]")
        styleChip(chipTimeDay, !isYear, "[*DAY]", "[DAY]")
    }

    private fun renderInteractionPrefs() {
        styleToggle(tvToggleSound, soundController.isEnabled)
        styleToggle(tvTogglePixelAnim, AppPrefs.isPixelAnimationEnabled(this))
    }

    private fun styleChip(view: TextView, selected: Boolean, onLabel: String, offLabel: String) {
        view.text = if (selected) onLabel else offLabel
        view.setBackgroundResource(if (selected) R.drawable.bg_terminal_selected else R.drawable.bg_terminal_action)
        view.setTextColor(c(if (selected) R.color.exp_accent else R.color.exp_text_muted))
    }

    private fun styleToggle(view: TextView, enabled: Boolean) {
        view.text = if (enabled) "[ON]" else "[OFF]"
        view.setTextColor(c(if (enabled) R.color.exp_green_fg else R.color.exp_text_muted))
    }

    private fun refreshDataStats() {
        lifecycleScope.launch {
            val (total, done) = withContext(Dispatchers.IO) {
                dao.getAllCount() to dao.getCompletedCount()
            }
            tvDataSummary.text = "# 共 $total 条日程（已完成 $done 条）"
        }
    }

    private fun confirmClearDone() {
        playClick()
        AlertDialog.Builder(this)
            .setTitle("清空已完成日程")
            .setMessage("确认移除全部已打勾完成的日程吗？")
            .setNegativeButton("取消", null)
            .setPositiveButton("确认") { _, _ ->
                playClick()
                lifecycleScope.launch {
                    val count = withContext(Dispatchers.IO) { dao.deleteCompleted() }
                    refreshDataStats()
                    toast("已清理 $count 条已完成日程")
                }
            }
            .show()
    }

    private fun confirmClearAll() {
        playClick()
        AlertDialog.Builder(this)
            .setTitle("清空全部数据")
            .setMessage("此操作将清空所有本地日程并取消全部提醒，确定继续吗？")
            .setNegativeButton("取消", null)
            .setPositiveButton("全部清空") { _, _ ->
                playClick()
                lifecycleScope.launch {
                    val active = withContext(Dispatchers.IO) { dao.getActiveReminderEvents() }
                    for (ev in active) {
                        EventReminderScheduler.cancel(this@SettingsActivity, ev.id)
                    }
                    withContext(Dispatchers.IO) { dao.deleteAll() }
                    refreshDataStats()
                    toast("已清空全部本地日程")
                }
            }
            .show()
    }

    private fun showFontLicenseDialog() {
        val text = runCatching {
            assets.open("FUSION_PIXEL_LICENSE.txt").bufferedReader().use { it.readText() }
        }.getOrDefault("Fusion Pixel 12px Simplified Chinese · SIL Open Font License 1.1")

        val body = TextView(this).apply {
            this.text = text
            textSize = 11f
            setTextColor(c(R.color.exp_text_secondary))
            val p = (16 * resources.displayMetrics.density).toInt()
            setPadding(p, p / 2, p, p / 2)
        }
        val scroll = ScrollView(this).apply { addView(body) }

        AlertDialog.Builder(this)
            .setTitle("Fusion Pixel 12px · SIL OFL 1.1")
            .setView(scroll)
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun playClick() {
        soundController.playOperation(this)
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun c(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun isNightMode(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
}
