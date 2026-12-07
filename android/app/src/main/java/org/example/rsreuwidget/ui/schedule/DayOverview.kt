package org.example.rsreuwidget.ui

import org.example.rsreuwidget.schedule.visible_classes

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.Snapshot
import org.example.rsreuwidget.schedule.WidgetSlots
import org.example.rsreuwidget.schedule.class_count
import org.example.rsreuwidget.schedule.lesson_interval
import org.example.rsreuwidget.schedule.moscow_time
import org.example.rsreuwidget.schedule.snapshot
import org.example.rsreuwidget.schedule.sources.rsreu.read_browse_week
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.schedule.widget_slots
import org.example.rsreuwidget.settings.interface_language
import org.example.rsreuwidget.settings.display_subject
import org.example.rsreuwidget.settings.tr

internal fun MainActivity.show_day_overview() {
	val mode = browse_mode
	val target = mode?.let { browse_states.getValue(it).target }
	val data = when {
		mode == null -> snapshot(this, selected_date).visible_classes(this)
		target != null -> read_browse_week(this, target, selected_date).visible_classes(this)
		else -> Snapshot("", null, "")
	}
	val dialog = Dialog(this)
	dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
	val panel = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		setPadding(dp(16), dp(4), dp(16), dp(16))
	}
	val heading = row()
	heading.addView(text(tr(this, "Day overview", "Сводка дня", "Résumé de la journée"), 18f), LinearLayout.LayoutParams(0, -2, 1f))
	heading.addView(close_icon { dialog.dismiss() }, LinearLayout.LayoutParams(dp(44), dp(44)))
	panel.addView(heading)
	panel.addView(text(selected_date.toString(), 13f, muted))
	val lessons = data.lessons
	if (lessons == null) {
		panel.addView(text(tr(this, "No schedule loaded.", "Расписание не загружено.", "Emploi du temps non chargé.")))
	} else if (lessons.isEmpty()) {
		panel.addView(text(tr(this, "No classes.", "Нет пар.", "Aucun cours.")))
	} else {
		val timed = lessons.mapNotNull { lesson -> lesson_interval(lesson)?.let { lesson to it } }
		panel.addView(text(class_count(lessons.map { it.time }.distinct().size, interface_language(this)), 18f))
		val start = timed.minOfOrNull { it.second.first }
		val end = timed.maxOfOrNull { it.second.second }
		if (start != null) panel.addView(text(tr(this, "First class: ", "Начало занятий: ", "Début des cours : ") + start))
		if (end != null) panel.addView(text(tr(this, "End of classes: ", "Конец занятий: ", "Fin des cours : ") + end))
		val now = moscow_time()
		val slots = when {
			selected_date < today() -> WidgetSlots(emptyList(), emptyList())
			selected_date == today() -> widget_slots(lessons, now)
			else -> WidgetSlots(emptyList(), timed.filter { it.second.first == start }.map { it.first })
		}
		if (slots.current.isNotEmpty()) panel.addView(text(tr(this, "Now: ", "Сейчас: ", "En cours : ") + slots.current.joinToString(" / ") { display_subject(this, it.title) }))
		if (slots.next.isNotEmpty()) {
			panel.addView(text(tr(this, "Next: ", "Следующая пара: ", "Prochain cours : ") + slots.next.first().time))
			panel.addView(text(slots.next.joinToString(" / ") { display_subject(this, it.title) }))
		} else if (timed.isNotEmpty() && selected_date <= today()) {
			panel.addView(text(tr(this, "No more scheduled classes.", "Больше занятий по расписанию нет.", "Plus de cours prévus."), 13f, muted))
		}
		if (timed.size != lessons.size) panel.addView(text(tr(this, "Some class times are unavailable.", "Время некоторых занятий неизвестно.", "Certains horaires sont indisponibles."), 12f, muted))
	}
	dialog.setContentView(ScrollView(this).apply {
		background = dropdown_window_background()
		foreground = dropdown_window_background(android.graphics.Color.TRANSPARENT)
		addView(panel)
	})
	panel.isFocusableInTouchMode = true
	panel.requestFocus()
	dialog.window?.apply {
		setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
		addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
		setDimAmount(0.55f)
		setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
	}
	dialog.show()
	dialog.window?.setLayout((resources.displayMetrics.widthPixels - dp(32)).coerceAtLeast(dp(160)), -2)
}
