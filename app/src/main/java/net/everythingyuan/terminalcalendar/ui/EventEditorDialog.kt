package net.everythingyuan.terminalcalendar.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import net.everythingyuan.terminalcalendar.R
import net.everythingyuan.terminalcalendar.data.EventCategory
import net.everythingyuan.terminalcalendar.data.EventEntity
import java.time.LocalDate

object EventEditorDialog {

    fun show(
        context: Context,
        initialDate: LocalDate,
        existing: EventEntity? = null,
        onPlayClick: () -> Unit,
        onSave: (EventEntity) -> Unit,
        onDelete: ((EventEntity) -> Unit)? = null,
    ) {
        val view = LayoutInflater.from(context).inflate(R.layout.dialog_event_editor, null)
        val etTitle = view.findViewById<EditText>(R.id.etTitle)
        val btnPickDate = view.findViewById<TextView>(R.id.btnPickDate)
        val chipAllDay = view.findViewById<TextView>(R.id.chipAllDay)
        val timeRangeRow = view.findViewById<View>(R.id.timeRangeRow)
        val btnPickStartTime = view.findViewById<TextView>(R.id.btnPickStartTime)
        val btnPickEndTime = view.findViewById<TextView>(R.id.btnPickEndTime)

        val chipCatWork = view.findViewById<TextView>(R.id.chipCatWork)
        val chipCatLife = view.findViewById<TextView>(R.id.chipCatLife)
        val chipCatImp = view.findViewById<TextView>(R.id.chipCatImp)
        val chipCatSpecial = view.findViewById<TextView>(R.id.chipCatSpecial)

        val chipRemNone = view.findViewById<TextView>(R.id.chipRemNone)
        val chipRemZero = view.findViewById<TextView>(R.id.chipRemZero)
        val chipRem15 = view.findViewById<TextView>(R.id.chipRem15)
        val chipRem60 = view.findViewById<TextView>(R.id.chipRem60)

        val etNotes = view.findViewById<EditText>(R.id.etNotes)

        var selectedDate = existing?.let { runCatching { LocalDate.parse(it.dateIso) }.getOrNull() } ?: initialDate
        var isAllDay = existing?.isAllDay ?: true
        var startMin = existing?.startMinute ?: (9 * 60)
        var endMin = existing?.endMinute ?: (10 * 60)
        var category = existing?.category() ?: EventCategory.WORK
        var reminderMin = existing?.reminderMinutesBefore ?: -1

        etTitle.setText(existing?.title.orEmpty())
        etNotes.setText(existing?.notes.orEmpty())

        fun renderForm() {
            btnPickDate.text = selectedDate.toString()
            chipAllDay.text = if (isAllDay) "[*全天]" else "[ ] 全天"
            chipAllDay.setBackgroundResource(if (isAllDay) R.drawable.bg_terminal_selected else R.drawable.bg_terminal_action)
            chipAllDay.setTextColor(
                ContextCompat.getColor(context, if (isAllDay) R.color.exp_accent else R.color.exp_text_muted)
            )
            timeRangeRow.visibility = if (isAllDay) View.GONE else View.VISIBLE
            btnPickStartTime.text = "开始 ${EventEntity.formatMinute(startMin)}"
            btnPickEndTime.text = "结束 ${EventEntity.formatMinute(endMin)}"

            val catChips = listOf(
                chipCatWork to EventCategory.WORK,
                chipCatLife to EventCategory.LIFE,
                chipCatImp to EventCategory.IMPORTANT,
                chipCatSpecial to EventCategory.SPECIAL,
            )
            for ((chip, cat) in catChips) {
                val sel = cat == category
                chip.text = if (sel) "[*${cat.label}]" else "[${cat.label}]"
                chip.setBackgroundResource(if (sel) R.drawable.bg_terminal_selected else R.drawable.bg_terminal_action)
                chip.setTextColor(ContextCompat.getColor(context, cat.colorRes))
            }

            val remChips = listOf(
                Triple(chipRemNone, -1, "不提醒"),
                Triple(chipRemZero, 0, "准时"),
                Triple(chipRem15, 15, "-15m"),
                Triple(chipRem60, 60, "-1h"),
            )
            for ((chip, mins, label) in remChips) {
                val sel = mins == reminderMin
                chip.text = if (sel) "[*$label]" else "[$label]"
                chip.setBackgroundResource(if (sel) R.drawable.bg_terminal_selected else R.drawable.bg_terminal_action)
                chip.setTextColor(
                    ContextCompat.getColor(context, if (sel) R.color.exp_accent else R.color.exp_text_muted)
                )
            }
        }

        btnPickDate.setOnClickListener {
            onPlayClick()
            DatePickerDialog(
                context,
                { _, y, m, d ->
                    selectedDate = LocalDate.of(y, m + 1, d)
                    renderForm()
                },
                selectedDate.year,
                selectedDate.monthValue - 1,
                selectedDate.dayOfMonth,
            ).show()
        }

        chipAllDay.setOnClickListener {
            onPlayClick()
            isAllDay = !isAllDay
            renderForm()
        }

        btnPickStartTime.setOnClickListener {
            onPlayClick()
            TimePickerDialog(
                context,
                { _, h, min ->
                    startMin = h * 60 + min
                    if (endMin < startMin) {
                        endMin = (startMin + 60).coerceAtMost(23 * 60 + 59)
                    }
                    renderForm()
                },
                startMin / 60,
                startMin % 60,
                true,
            ).show()
        }

        btnPickEndTime.setOnClickListener {
            onPlayClick()
            TimePickerDialog(
                context,
                { _, h, min ->
                    val picked = h * 60 + min
                    endMin = if (picked >= startMin) picked else startMin
                    renderForm()
                },
                endMin / 60,
                endMin % 60,
                true,
            ).show()
        }

        chipCatWork.setOnClickListener { onPlayClick(); category = EventCategory.WORK; renderForm() }
        chipCatLife.setOnClickListener { onPlayClick(); category = EventCategory.LIFE; renderForm() }
        chipCatImp.setOnClickListener { onPlayClick(); category = EventCategory.IMPORTANT; renderForm() }
        chipCatSpecial.setOnClickListener { onPlayClick(); category = EventCategory.SPECIAL; renderForm() }

        chipRemNone.setOnClickListener { onPlayClick(); reminderMin = -1; renderForm() }
        chipRemZero.setOnClickListener { onPlayClick(); reminderMin = 0; renderForm() }
        chipRem15.setOnClickListener { onPlayClick(); reminderMin = 15; renderForm() }
        chipRem60.setOnClickListener { onPlayClick(); reminderMin = 60; renderForm() }

        renderForm()

        val builder = AlertDialog.Builder(context)
            .setTitle(if (existing == null) "new_event.conf · 新建日程" else "edit_event.conf · 编辑日程")
            .setView(view)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存日程", null)

        if (existing != null && onDelete != null) {
            builder.setNeutralButton("删除") { _, _ ->
                onPlayClick()
                onDelete(existing)
            }
        }

        val dialog = builder.create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
                val title = etTitle.text.toString().trim()
                if (title.isBlank()) {
                    Toast.makeText(context, "请输入日程标题", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                onPlayClick()
                val entity = EventEntity(
                    id = existing?.id ?: 0L,
                    title = title,
                    dateIso = selectedDate.toString(),
                    isAllDay = isAllDay,
                    startMinute = if (isAllDay) null else startMin,
                    endMinute = if (isAllDay) null else endMin,
                    categoryId = category.id,
                    isDone = existing?.isDone ?: false,
                    reminderMinutesBefore = reminderMin,
                    notes = etNotes.text.toString().trim(),
                    createdAtMs = existing?.createdAtMs ?: System.currentTimeMillis(),
                )
                onSave(entity)
                dialog.dismiss()
            }
        }
        dialog.show()
    }
}
