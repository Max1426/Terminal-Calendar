package net.everythingyuan.terminalcalendar

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.NestedScrollView
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.everythingyuan.terminalcalendar.alarm.EventReminderScheduler
import net.everythingyuan.terminalcalendar.calendar.HolidayEngine
import net.everythingyuan.terminalcalendar.calendar.LunarCalendar
import net.everythingyuan.terminalcalendar.command.ParsedCommand
import net.everythingyuan.terminalcalendar.command.TerminalCommandParser
import net.everythingyuan.terminalcalendar.data.CalendarDatabase
import net.everythingyuan.terminalcalendar.data.EventCategory
import net.everythingyuan.terminalcalendar.data.EventEntity
import net.everythingyuan.terminalcalendar.prefs.AppPrefs
import net.everythingyuan.terminalcalendar.prefs.HomeModule
import net.everythingyuan.terminalcalendar.ui.ActivityHeatmapView
import net.everythingyuan.terminalcalendar.ui.AgendaListRenderer
import net.everythingyuan.terminalcalendar.ui.AmbientStarfieldView
import net.everythingyuan.terminalcalendar.ui.AppIdentityManager
import net.everythingyuan.terminalcalendar.ui.EventEditorDialog
import net.everythingyuan.terminalcalendar.ui.MonthCalendarView
import net.everythingyuan.terminalcalendar.ui.PixelTimeBarView
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var starfieldView: AmbientStarfieldView
    private lateinit var rootScroll: NestedScrollView
    private lateinit var tvAppTitle: TextView
    private lateinit var versionBadge: TextView
    private lateinit var soundToggleBtn: TextView
    private lateinit var settingsBtn: TextView

    private lateinit var modulesContainer: LinearLayout
    private lateinit var panelCmd: View
    private lateinit var panelTimeBar: View
    private lateinit var panelTodayJson: View
    private lateinit var panelMonthCal: View
    private lateinit var panelAgendaLog: View
    private lateinit var panelActivityMap: View

    private lateinit var etCmdInput: EditText
    private lateinit var btnCmdRun: TextView
    private lateinit var btnCmdHelp: TextView
    private lateinit var cmdOutputBox: View
    private lateinit var tvCmdEcho: TextView
    private lateinit var btnCmdDismissOutput: TextView
    private lateinit var tvCmdResult: TextView
    private lateinit var cmdActionRow: View
    private lateinit var btnCmdViewEvent: TextView
    private lateinit var btnCmdUndoEvent: TextView

    private lateinit var btnTimeBarToggle: TextView
    private lateinit var tvTimeBarPercent: TextView
    private lateinit var pixelTimeBarView: PixelTimeBarView
    private lateinit var tvTimeBarDetail: TextView

    private lateinit var tvTodayBadge: TextView
    private lateinit var tvTodayJson: TextView

    private lateinit var tvMonthTitle: TextView
    private lateinit var btnPrevMonth: TextView
    private lateinit var btnJumpToday: TextView
    private lateinit var btnNextMonth: TextView
    private lateinit var monthCalendarView: MonthCalendarView

    private lateinit var tvAgendaHeader: TextView
    private lateinit var btnAddEvent: TextView
    private lateinit var tvAgendaEmpty: TextView
    private lateinit var agendaListContainer: LinearLayout

    private lateinit var tvHeatmapSummary: TextView
    private lateinit var activityHeatmapView: ActivityHeatmapView
    private lateinit var tvHeatmapSelectedInfo: TextView

    private val soundController get() = (application as TerminalCalendarApp).soundController
    private val dao by lazy { CalendarDatabase.get(this).eventDao() }

    private var themeMode: String = AppPrefs.THEME_DARK
    private var selectedDate: LocalDate = LocalDate.now()
    private var displayedMonth: YearMonth = YearMonth.now()
    private var selectedEvents: List<EventEntity> = emptyList()
    private var monthEventsByDate: Map<String, List<EventCategory>> = emptyMap()
    private var heatmapCounts: Map<String, Int> = emptyMap()
    private var lastCmdEvent: EventEntity? = null
    private var highlightedEventId: Long = -1L
    private var appliedModuleOrder: List<HomeModule>? = null
    private var reloadJob: Job? = null
    private var timeBarTickerJob: Job? = null

    private var pendingReminderEvent: EventEntity? = null
    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val pending = pendingReminderEvent
        pendingReminderEvent = null
        if (granted && pending != null) {
            EventReminderScheduler.schedule(this, pending)
            toast("已开启本地提醒")
        } else if (!granted && pending != null) {
            toast("未授予定时通知权限，日程已保存但无法弹窗提醒")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        themeMode = AppPrefs.savedThemeMode(this)
        AppPrefs.applyThemeMode(themeMode)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        configureSystemBars()
        bindViews()
        handleJumpIntent(intent)
        applyModuleOrder()
        renderAll()
        reloadData()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleJumpIntent(intent)
        renderAll()
        reloadData()
    }

    override fun onStart() {
        super.onStart()
        val latestTheme = AppPrefs.savedThemeMode(this)
        if (latestTheme != themeMode) {
            themeMode = latestTheme
            AppPrefs.applyThemeMode(latestTheme)
        }
        AppIdentityManager.syncLauncherIdentity(this)

        val animActive = AppPrefs.isPixelAnimationEnabled(this)
        starfieldView.setAnimationActive(animActive)
        pixelTimeBarView.setAnimationActive(animActive)

        applyModuleOrder()
        renderAll()
        reloadData()
        startTimeBarTicker()
    }

    override fun onStop() {
        starfieldView.setAnimationActive(false)
        pixelTimeBarView.setAnimationActive(false)
        timeBarTickerJob?.cancel()
        timeBarTickerJob = null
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

        tvAppTitle = findViewById(R.id.tvAppTitle)
        versionBadge = findViewById(R.id.versionBadge)
        versionBadge.text = "v${BuildConfig.VERSION_NAME}"
        soundToggleBtn = findViewById(R.id.soundToggleBtn)
        settingsBtn = findViewById(R.id.settingsBtn)

        modulesContainer = findViewById(R.id.modulesContainer)
        panelCmd = findViewById(R.id.panelCmd)
        panelTimeBar = findViewById(R.id.panelTimeBar)
        panelTodayJson = findViewById(R.id.panelTodayJson)
        panelMonthCal = findViewById(R.id.panelMonthCal)
        panelAgendaLog = findViewById(R.id.panelAgendaLog)
        panelActivityMap = findViewById(R.id.panelActivityMap)

        etCmdInput = findViewById(R.id.etCmdInput)
        btnCmdRun = findViewById(R.id.btnCmdRun)
        btnCmdHelp = findViewById(R.id.btnCmdHelp)
        cmdOutputBox = findViewById(R.id.cmdOutputBox)
        tvCmdEcho = findViewById(R.id.tvCmdEcho)
        btnCmdDismissOutput = findViewById(R.id.btnCmdDismissOutput)
        tvCmdResult = findViewById(R.id.tvCmdResult)
        cmdActionRow = findViewById(R.id.cmdActionRow)
        btnCmdViewEvent = findViewById(R.id.btnCmdViewEvent)
        btnCmdUndoEvent = findViewById(R.id.btnCmdUndoEvent)

        btnTimeBarToggle = findViewById(R.id.btnTimeBarToggle)
        tvTimeBarPercent = findViewById(R.id.tvTimeBarPercent)
        pixelTimeBarView = findViewById(R.id.pixelTimeBarView)
        tvTimeBarDetail = findViewById(R.id.tvTimeBarDetail)

        tvTodayBadge = findViewById(R.id.tvTodayBadge)
        tvTodayJson = findViewById(R.id.tvTodayJson)

        tvMonthTitle = findViewById(R.id.tvMonthTitle)
        btnPrevMonth = findViewById(R.id.btnPrevMonth)
        btnJumpToday = findViewById(R.id.btnJumpToday)
        btnNextMonth = findViewById(R.id.btnNextMonth)
        monthCalendarView = findViewById(R.id.monthCalendarView)

        tvAgendaHeader = findViewById(R.id.tvAgendaHeader)
        btnAddEvent = findViewById(R.id.btnAddEvent)
        tvAgendaEmpty = findViewById(R.id.tvAgendaEmpty)
        agendaListContainer = findViewById(R.id.agendaListContainer)

        tvHeatmapSummary = findViewById(R.id.tvHeatmapSummary)
        activityHeatmapView = findViewById(R.id.activityHeatmapView)
        tvHeatmapSelectedInfo = findViewById(R.id.tvHeatmapSelectedInfo)

        soundToggleBtn.setOnClickListener {
            val next = !soundController.isEnabled
            soundController.setEnabled(this, next)
            renderHeader()
        }

        settingsBtn.setOnClickListener {
            playClick()
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        btnCmdRun.setOnClickListener { executeCommand() }
        etCmdInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                executeCommand()
                true
            } else {
                false
            }
        }
        btnCmdHelp.setOnClickListener {
            playClick()
            showCommandHelpDialog()
        }
        btnCmdDismissOutput.setOnClickListener {
            playClick()
            cmdOutputBox.visibility = View.GONE
        }
        btnCmdViewEvent.setOnClickListener {
            val ev = lastCmdEvent ?: return@setOnClickListener
            playClick()
            highlightedEventId = ev.id
            val date = runCatching { LocalDate.parse(ev.dateIso) }.getOrNull()
            if (date != null) {
                jumpToDate(date)
            } else {
                renderAgenda()
            }
            scrollToPanel(panelAgendaLog)
        }
        btnCmdUndoEvent.setOnClickListener {
            val ev = lastCmdEvent ?: return@setOnClickListener
            playClick()
            undoLastCmdEvent(ev)
        }

        btnTimeBarToggle.setOnClickListener { toggleTimeBarMode() }
        pixelTimeBarView.setOnClickListener { toggleTimeBarMode() }

        btnPrevMonth.setOnClickListener {
            playClick()
            changeMonth(-1)
        }
        btnNextMonth.setOnClickListener {
            playClick()
            changeMonth(1)
        }
        btnJumpToday.setOnClickListener {
            playClick()
            jumpToDate(LocalDate.now())
        }

        monthCalendarView.onDateSelected = { date ->
            playClick()
            jumpToDate(date)
        }
        monthCalendarView.onMonthSwipe = { delta ->
            playClick()
            changeMonth(delta)
        }

        btnAddEvent.setOnClickListener {
            playClick()
            openEventEditor(null)
        }

        activityHeatmapView.onDateTapped = { date, count ->
            playClick()
            jumpToDate(date)
            tvHeatmapSelectedInfo.text = "# $date · $count 项日程（已定位）"
        }
    }

    private fun handleJumpIntent(intent: Intent?) {
        val jumpStr = intent?.getStringExtra(EXTRA_JUMP_DATE) ?: return
        intent.removeExtra(EXTRA_JUMP_DATE)
        val parsed = runCatching { LocalDate.parse(jumpStr) }.getOrNull() ?: return
        selectedDate = parsed
        displayedMonth = YearMonth.from(parsed)
    }

    private fun scrollToPanel(target: View) {
        rootScroll.post {
            var y = 0
            var cur: View? = target
            while (cur != null && cur !== rootScroll) {
                y += cur.top
                cur = cur.parent as? View
            }
            rootScroll.smoothScrollTo(0, (y - 12).coerceAtLeast(0))
        }
    }

    private fun applyModuleOrder() {
        val order = AppPrefs.savedModuleOrder(this)
        if (order == appliedModuleOrder) return
        appliedModuleOrder = order
        val viewByModule = mapOf(
            HomeModule.CMD to panelCmd,
            HomeModule.TIME_BAR to panelTimeBar,
            HomeModule.TODAY_JSON to panelTodayJson,
            HomeModule.MONTH_CAL to panelMonthCal,
            HomeModule.AGENDA_LOG to panelAgendaLog,
            HomeModule.ACTIVITY_MAP to panelActivityMap,
        )
        modulesContainer.removeAllViews()
        for (mod in order) {
            viewByModule[mod]?.let { modulesContainer.addView(it) }
        }
    }

    private fun startTimeBarTicker() {
        timeBarTickerJob?.cancel()
        timeBarTickerJob = lifecycleScope.launch {
            while (isActive) {
                delay(30_000L)
                renderTimeBar()
            }
        }
    }

    private fun toggleTimeBarMode() {
        playClick()
        val current = AppPrefs.savedTimeBarMode(this)
        val next = if (current == AppPrefs.TIME_BAR_DAY) AppPrefs.TIME_BAR_YEAR else AppPrefs.TIME_BAR_DAY
        AppPrefs.saveTimeBarMode(this, next)
        renderTimeBar()
    }

    private fun changeMonth(delta: Int) {
        displayedMonth = displayedMonth.plusMonths(delta.toLong())
        renderMonthCalendar()
        reloadMonthAndHeatmap()
    }

    private fun jumpToDate(date: LocalDate) {
        val monthChanged = YearMonth.from(date) != displayedMonth
        selectedDate = date
        displayedMonth = YearMonth.from(date)
        renderAll()
        if (monthChanged) {
            reloadData()
        } else {
            reloadSelectedDayEvents()
        }
    }

    private fun executeCommand() {
        playClick()
        val raw = etCmdInput.text.toString().trim()
        hideKeyboard()
        val today = LocalDate.now()
        when (val parsed = TerminalCommandParser.parse(raw, today, selectedDate)) {
            is ParsedCommand.JumpToDate -> {
                etCmdInput.text.clear()
                jumpToDate(parsed.date)
                showCmdFeedback(raw, "→ 已定位到 ${parsed.date} ${relativeDayLabel(parsed.date, today)}", R.color.exp_accent)
            }
            is ParsedCommand.JumpToMonth -> {
                etCmdInput.text.clear()
                val firstDay = parsed.yearMonth.atDay(1)
                selectedDate = firstDay
                displayedMonth = parsed.yearMonth
                renderAll()
                reloadData()
                showCmdFeedback(raw, "→ 已切换到 ${parsed.yearMonth}", R.color.exp_accent)
            }
            ParsedCommand.JumpToNext -> {
                etCmdInput.text.clear()
                lifecycleScope.launch {
                    val nextAgendaStr = withContext(Dispatchers.IO) {
                        dao.getNextPendingDateAfter(selectedDate.toString())
                    }
                    val nextAgendaDate = nextAgendaStr?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    val nextHol = HolidayEngine.upcomingHolidays(selectedDate, 1).firstOrNull()?.date
                    val target = listOfNotNull(nextAgendaDate, nextHol).minOrNull()
                    if (target != null) {
                        jumpToDate(target)
                        showCmdFeedback(raw, "→ 已跳转到 $target", R.color.exp_accent)
                    } else {
                        showCmdFeedback(raw, "! 未来暂无待办或节日", R.color.exp_amber_fg)
                    }
                }
            }
            ParsedCommand.ShowHelp -> {
                etCmdInput.text.clear()
                showCommandHelpDialog()
            }
            is ParsedCommand.CreateEvent -> {
                val entity = EventEntity(
                    title = parsed.title,
                    dateIso = parsed.date.toString(),
                    isAllDay = parsed.isAllDay,
                    startMinute = parsed.startMinute,
                    endMinute = parsed.endMinute,
                    categoryId = parsed.category.id,
                    reminderMinutesBefore = parsed.reminderMinutesBefore,
                )
                etCmdInput.text.clear()
                saveEvent(entity, jumpAfterSave = true, cmdEcho = raw)
            }
            is ParsedCommand.Error -> {
                showCmdFeedback(raw.ifBlank { "(empty)" }, "✗ ${parsed.message}", R.color.exp_red_fg)
            }
        }
    }

    private fun showCmdFeedback(
        inputEcho: String,
        resultText: String,
        colorRes: Int,
        createdEvent: EventEntity? = null,
    ) {
        lastCmdEvent = createdEvent
        cmdOutputBox.visibility = View.VISIBLE
        tvCmdEcho.text = "$ $inputEcho"
        tvCmdResult.text = resultText
        tvCmdResult.setTextColor(c(colorRes))
        cmdActionRow.visibility = if (createdEvent != null) View.VISIBLE else View.GONE
    }

    private fun undoLastCmdEvent(ev: EventEntity) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                dao.deleteById(ev.id)
            }
            EventReminderScheduler.cancel(this@MainActivity, ev.id)
            if (highlightedEventId == ev.id) {
                highlightedEventId = -1L
            }
            lastCmdEvent = null
            tvCmdResult.text = "↺ 已撤销：${ev.title}"
            tvCmdResult.setTextColor(c(R.color.exp_amber_fg))
            cmdActionRow.visibility = View.GONE
            reloadData()
            toast("已撤销日程")
        }
    }

    private fun relativeDayLabel(date: LocalDate, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, date)) {
        0L -> "(今天)"
        1L -> "(明天)"
        2L -> "(后天)"
        -1L -> "(昨天)"
        else -> ""
    }

    private fun showCommandHelpDialog() {
        val msg = """
            自然口语 & 快速建日程（免空格也可）：
            • 假设我明天早上七点要刷牙
            • 今晚8点半去健身 #日常 @15m
            • 后天下午3点一刻开项目评审会 #工作
            • 12月25日晚上7点半聚餐 #纪念
            • 明天 15:00 项目评审 #工作

            常用标签与提醒：
            • 标签：#工作  #日常  #重要  #纪念
            • 提醒：@准时  @15m  @30m  @1h

            快捷跳转命令：
            • /today       定位今天
            • /go 2027-02  切换年月
            • /go 02-17    跳转日期
            • /next        跳至下个日程或节日
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("cmd > 终端指令速查")
            .setMessage(msg)
            .setPositiveButton("知道了", null)
            .show()
    }

    private fun openEventEditor(existing: EventEntity?) {
        EventEditorDialog.show(
            context = this,
            initialDate = selectedDate,
            existing = existing,
            onPlayClick = { playClick() },
            onSave = { entity -> saveEvent(entity, jumpAfterSave = true) },
            onDelete = { entity -> deleteEvent(entity) },
        )
    }

    private fun saveEvent(entity: EventEntity, jumpAfterSave: Boolean, cmdEcho: String? = null) {
        reloadJob?.cancel()
        reloadJob = lifecycleScope.launch {
            val savedId = withContext(Dispatchers.IO) {
                if (entity.id > 0L) {
                    dao.update(entity)
                    entity.id
                } else {
                    dao.insert(entity)
                }
            }
            val savedEntity = entity.copy(id = savedId)
            scheduleOrPromptReminder(savedEntity)

            val savedDate = runCatching { LocalDate.parse(savedEntity.dateIso) }.getOrNull()
            if (jumpAfterSave && savedDate != null) {
                selectedDate = savedDate
                displayedMonth = YearMonth.from(savedDate)
            }
            val (dayList, monthRows, heatRows) = fetchAllData()
            selectedEvents = dayList
            monthEventsByDate = monthRows.groupBy({ it.dateIso }, { it.category() })
            heatmapCounts = heatRows.associate { it.dateIso to it.total }

            if (cmdEcho != null) {
                highlightedEventId = savedEntity.id
                val rel = savedDate?.let { relativeDayLabel(it, LocalDate.now()) }.orEmpty()
                val relPart = if (rel.isNotEmpty()) " $rel" else ""
                val catLabel = savedEntity.category().label
                val summary = "✓ 已记录 -> ${savedEntity.dateIso}$relPart ${savedEntity.formattedTimeRange()} · ${savedEntity.title} [$catLabel]（该日共 ${selectedEvents.size} 项）"
                showCmdFeedback(cmdEcho, summary, R.color.exp_green_fg, createdEvent = savedEntity)
            }
            renderAll()
            toast("已保存：${savedEntity.title}")
        }
    }

    private fun scheduleOrPromptReminder(entity: EventEntity) {
        if (entity.reminderMinutesBefore < 0 || entity.isDone) {
            EventReminderScheduler.cancel(this, entity.id)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                pendingReminderEvent = entity
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        EventReminderScheduler.schedule(this, entity)
    }

    private fun toggleEventDone(entity: EventEntity) {
        playClick()
        val nextDone = !entity.isDone
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                dao.setDone(entity.id, nextDone)
            }
            if (nextDone) {
                EventReminderScheduler.cancel(this@MainActivity, entity.id)
            } else {
                scheduleOrPromptReminder(entity.copy(isDone = false))
            }
            reloadData()
        }
    }

    private fun confirmDeleteEvent(entity: EventEntity) {
        playClick()
        AlertDialog.Builder(this)
            .setTitle("删除日程")
            .setMessage("确认删除「${entity.title}」吗？")
            .setNegativeButton("取消", null)
            .setPositiveButton("删除") { _, _ ->
                playClick()
                deleteEvent(entity)
            }
            .show()
    }

    private fun deleteEvent(entity: EventEntity) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                dao.deleteById(entity.id)
            }
            EventReminderScheduler.cancel(this@MainActivity, entity.id)
            reloadData()
            toast("已删除")
        }
    }

    private suspend fun fetchAllData(): Triple<List<EventEntity>, List<EventEntity>, List<net.everythingyuan.terminalcalendar.data.DayCountRow>> {
        val selIso = selectedDate.toString()
        val monthStart = displayedMonth.atDay(1).minusDays(7).toString()
        val monthEnd = displayedMonth.atEndOfMonth().plusDays(7).toString()
        val heatStart = activityHeatmapView.rangeStart().toString()
        val heatEnd = activityHeatmapView.rangeEnd().toString()
        return withContext(Dispatchers.IO) {
            Triple(
                dao.getByDate(selIso),
                dao.getInRange(monthStart, monthEnd),
                dao.getCountsInRange(heatStart, heatEnd),
            )
        }
    }

    private fun reloadData() {
        reloadJob?.cancel()
        reloadJob = lifecycleScope.launch {
            val (dayList, monthRows, heatRows) = fetchAllData()
            selectedEvents = dayList
            monthEventsByDate = monthRows.groupBy({ it.dateIso }, { it.category() })
            heatmapCounts = heatRows.associate { it.dateIso to it.total }
            renderAll()
        }
    }

    private fun reloadMonthAndHeatmap() {
        val monthStart = displayedMonth.atDay(1).minusDays(7).toString()
        val monthEnd = displayedMonth.atEndOfMonth().plusDays(7).toString()
        lifecycleScope.launch {
            val monthRows = withContext(Dispatchers.IO) {
                dao.getInRange(monthStart, monthEnd)
            }
            monthEventsByDate = monthRows.groupBy({ it.dateIso }, { it.category() })
            renderMonthCalendar()
        }
    }

    private fun reloadSelectedDayEvents() {
        val selIso = selectedDate.toString()
        reloadJob?.cancel()
        reloadJob = lifecycleScope.launch {
            selectedEvents = withContext(Dispatchers.IO) { dao.getByDate(selIso) }
            renderTodayJson()
            renderAgenda()
            renderHeatmap()
        }
    }

    private fun renderAll() {
        renderHeader()
        renderTimeBar()
        renderTodayJson()
        renderMonthCalendar()
        renderAgenda()
        renderHeatmap()
    }

    private fun renderHeader() {
        tvAppTitle.text = AppPrefs.displayAppTitle(this)
        val soundOn = soundController.isEnabled
        soundToggleBtn.text = if (soundOn) "[音效 ON]" else "[音效 OFF]"
        soundToggleBtn.setTextColor(c(if (soundOn) R.color.exp_green_fg else R.color.exp_text_muted))
    }

    private fun renderTimeBar() {
        val dayMode = AppPrefs.savedTimeBarMode(this) == AppPrefs.TIME_BAR_DAY
        val now = LocalDateTime.now()
        if (!dayMode) {
            val today = now.toLocalDate()
            val totalDays = today.lengthOfYear()
            val passedDays = today.dayOfYear
            val remainDays = (totalDays - passedDays).coerceAtLeast(0)
            val fraction = (passedDays.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)
            btnTimeBarToggle.text = "[YEAR ↻]"
            btnTimeBarToggle.setTextColor(c(R.color.exp_accent))
            tvTimeBarPercent.text = String.format(Locale.US, "%.1f%%", fraction * 100f)
            pixelTimeBarView.setTimeProgress(fraction, dayMode = false)
            tvTimeBarDetail.text = "# 今年已过 $passedDays / $totalDays 天 · 剩余 $remainDays 天 (${today.year})"
        } else {
            val elapsedSec = now.hour * 3600 + now.minute * 60 + now.second
            val totalSec = 24 * 3600
            val remainMin = ((totalSec - elapsedSec) / 60).coerceAtLeast(0)
            val fraction = (elapsedSec.toFloat() / totalSec.toFloat()).coerceIn(0f, 1f)
            btnTimeBarToggle.text = "[DAY ↻]"
            btnTimeBarToggle.setTextColor(c(R.color.exp_purple_accent))
            tvTimeBarPercent.text = String.format(Locale.US, "%.1f%%", fraction * 100f)
            pixelTimeBarView.setTimeProgress(fraction, dayMode = true)
            tvTimeBarDetail.text = "# 今日已过 ${now.hour}h ${now.minute}m · 距离零点剩余 ${remainMin / 60}h ${remainMin % 60}m"
        }
    }

    private fun renderTodayJson() {
        val today = LocalDate.now()
        val diff = ChronoUnit.DAYS.between(today, selectedDate)
        tvTodayBadge.text = when {
            diff == 0L -> "TODAY"
            diff > 0L -> "+${diff}D"
            else -> "${diff}D"
        }
        tvTodayBadge.setTextColor(c(if (diff == 0L) R.color.exp_green_fg else R.color.exp_accent))

        val sb = SpannableStringBuilder()
        val keyCol = c(R.color.exp_text_primary)
        val punctCol = c(R.color.exp_text_punct)
        val greenCol = c(R.color.exp_green_fg)
        val purpleCol = c(R.color.exp_purple_accent)
        val amberCol = c(R.color.exp_amber_fg)
        val blueCol = c(R.color.exp_accent)

        fun put(text: String, color: Int) {
            val start = sb.length
            sb.append(text)
            sb.setSpan(ForegroundColorSpan(color), start, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

        fun field(name: String, value: String, valueColor: Int, trailingComma: Boolean) {
            put("  \"", punctCol)
            put(name, keyCol)
            put("\": \"", punctCol)
            put(value, valueColor)
            put(if (trailingComma) "\",\n" else "\"\n", punctCol)
        }

        val dowName = when (selectedDate.dayOfWeek) {
            DayOfWeek.MONDAY -> "周一"
            DayOfWeek.TUESDAY -> "周二"
            DayOfWeek.WEDNESDAY -> "周三"
            DayOfWeek.THURSDAY -> "周四"
            DayOfWeek.FRIDAY -> "周五"
            DayOfWeek.SATURDAY -> "周六"
            DayOfWeek.SUNDAY -> "周日"
        }

        val showLunar = AppPrefs.isShowLunar(this)
        val lunarText = if (showLunar) LunarCalendar.toLunar(selectedDate)?.fullLabel() else null
        val festivals = HolidayEngine.festivalsOn(selectedDate)
        val upcoming = HolidayEngine.upcomingHolidays(selectedDate, 2)
        val nextHolStr = if (upcoming.isEmpty()) {
            "暂无"
        } else {
            upcoming.joinToString(" · ") { h ->
                "${h.name} ${h.daysRemaining}天后"
            }
        }

        val total = selectedEvents.size
        val doneCount = selectedEvents.count { it.isDone }
        val pendingCount = total - doneCount
        val agendaSummary = if (total == 0) {
            "0 项（今日空闲）"
        } else {
            "$total 项 ($pendingCount 待办 · $doneCount 已完成)"
        }

        put("{\n", punctCol)
        field("date", "$selectedDate ($dowName)", greenCol, true)
        if (lunarText != null) {
            field("lunar", lunarText, purpleCol, true)
        }
        if (festivals.isNotEmpty()) {
            field("festival", festivals.joinToString(" · "), amberCol, true)
        }
        field("next_holiday", nextHolStr, amberCol, true)
        field("agenda", agendaSummary, blueCol, false)
        put("}", punctCol)
        tvTodayJson.text = sb
    }

    private fun renderMonthCalendar() {
        tvMonthTitle.text = "month.cal · %04d-%02d".format(displayedMonth.year, displayedMonth.monthValue)
        monthCalendarView.setCalendarState(
            month = displayedMonth,
            selected = selectedDate,
            today = LocalDate.now(),
            weekStartMon = AppPrefs.isWeekStartMonday(this),
            showLunarLabels = AppPrefs.isShowLunar(this),
            eventsByDate = monthEventsByDate,
        )
    }

    private fun renderAgenda() {
        val mmdd = "%02d-%02d".format(selectedDate.monthValue, selectedDate.dayOfMonth)
        tvAgendaHeader.text = if (selectedEvents.isEmpty()) {
            "agenda.log · $mmdd"
        } else {
            "agenda.log · $mmdd (${selectedEvents.size}项)"
        }
        if (selectedEvents.isEmpty()) {
            agendaListContainer.removeAllViews()
            tvAgendaEmpty.visibility = View.VISIBLE
            agendaListContainer.visibility = View.GONE
        } else {
            tvAgendaEmpty.visibility = View.GONE
            agendaListContainer.visibility = View.VISIBLE
            AgendaListRenderer.bindList(
                container = agendaListContainer,
                items = selectedEvents,
                highlightedEventId = highlightedEventId,
                onToggleDone = { toggleEventDone(it) },
                onEdit = { openEventEditor(it) },
                onDelete = { confirmDeleteEvent(it) },
            )
            agendaListContainer.requestLayout()
            panelAgendaLog.requestLayout()
        }
    }

    private fun renderHeatmap() {
        val today = LocalDate.now()
        activityHeatmapView.setHeatmapData(
            today = today,
            selected = selectedDate,
            weekStartMonday = AppPrefs.isWeekStartMonday(this),
            counts = heatmapCounts,
        )
        val total20w = heatmapCounts.values.sum()
        tvHeatmapSummary.text = "近 20 周 · $total20w 项"
        val selCount = heatmapCounts[selectedDate.toString()] ?: 0
        tvHeatmapSelectedInfo.text = "# $selectedDate · $selCount 项日程 · 点击像素方块跳转"
    }

    private fun playClick() {
        soundController.playOperation(this)
    }

    private fun hideKeyboard() {
        val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager ?: return
        imm.hideSoftInputFromWindow(etCmdInput.windowToken, 0)
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun c(resId: Int): Int = ContextCompat.getColor(this, resId)

    private fun isNightMode(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    companion object {
        const val EXTRA_JUMP_DATE = "extra_jump_date"
    }
}
