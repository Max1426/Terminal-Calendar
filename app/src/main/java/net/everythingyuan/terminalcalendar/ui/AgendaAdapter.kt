package net.everythingyuan.terminalcalendar.ui

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import net.everythingyuan.terminalcalendar.R
import net.everythingyuan.terminalcalendar.data.EventEntity

object AgendaListRenderer {

    fun bindList(
        container: LinearLayout,
        items: List<EventEntity>,
        highlightedEventId: Long,
        onToggleDone: (EventEntity) -> Unit,
        onEdit: (EventEntity) -> Unit,
        onDelete: (EventEntity) -> Unit,
    ) {
        container.removeAllViews()
        val ctx = container.context
        val inflater = LayoutInflater.from(ctx)

        for (item in items) {
            val row = inflater.inflate(R.layout.item_agenda_event, container, false)
            val strip = row.findViewById<View>(R.id.viewCategoryStrip)
            val btnCheck = row.findViewById<TextView>(R.id.btnCheckDone)
            val tvTitle = row.findViewById<TextView>(R.id.tvEventTitle)
            val tvMeta = row.findViewById<TextView>(R.id.tvEventMeta)
            val btnDelete = row.findViewById<TextView>(R.id.btnDeleteEvent)

            row.setBackgroundResource(
                if (item.id == highlightedEventId) R.drawable.bg_terminal_selected else R.drawable.bg_terminal_action
            )

            val cat = item.category()
            strip.setBackgroundColor(ContextCompat.getColor(ctx, cat.colorRes))

            btnCheck.text = if (item.isDone) "[x]" else "[ ]"
            btnCheck.setTextColor(
                ContextCompat.getColor(ctx, if (item.isDone) R.color.exp_green_fg else R.color.exp_accent)
            )

            tvTitle.text = "${item.formattedTimeRange()} · ${item.title}"
            if (item.isDone) {
                tvTitle.paintFlags = tvTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                tvTitle.setTextColor(ContextCompat.getColor(ctx, R.color.exp_text_muted))
            } else {
                tvTitle.paintFlags = tvTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                tvTitle.setTextColor(ContextCompat.getColor(ctx, R.color.exp_text_primary))
            }

            val metaParts = mutableListOf("[${cat.label}]")
            when (item.reminderMinutesBefore) {
                0 -> metaParts.add("[提醒:准时]")
                15 -> metaParts.add("[提醒:-15m]")
                30 -> metaParts.add("[提醒:-30m]")
                60 -> metaParts.add("[提醒:-1h]")
            }
            if (item.notes.isNotBlank()) {
                metaParts.add("# ${item.notes}")
            }
            tvMeta.text = metaParts.joinToString("  ")

            btnCheck.setOnClickListener { onToggleDone(item) }
            btnDelete.setOnClickListener { onDelete(item) }
            row.setOnClickListener { onEdit(item) }

            container.addView(row)
        }
    }
}
