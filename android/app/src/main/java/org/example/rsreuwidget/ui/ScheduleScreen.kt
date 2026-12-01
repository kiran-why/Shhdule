package org.example.rsreuwidget.ui

import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.Snapshot
import org.example.rsreuwidget.schedule.class_count
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.moscow_time
import org.example.rsreuwidget.schedule.official_url
import org.example.rsreuwidget.schedule.snapshot
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseMode
import org.example.rsreuwidget.schedule.sources.rsreu.browse_url
import org.example.rsreuwidget.schedule.sources.rsreu.read_browse_week
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.settings.display_parity
import org.example.rsreuwidget.settings.display_status
import org.example.rsreuwidget.settings.display_type
import org.example.rsreuwidget.settings.interface_language
import org.example.rsreuwidget.settings.interface_locale
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.show_teachers
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.workers.request_refresh

internal fun MainActivity.load_selected_week() {
	if (browse_mode != null) {
		load_browse_week(false)
		return
	}
	if (settings(this).group.isBlank()) return
	val data = snapshot(this, selected_date)
	if (data.lessons == null && (data.status == "Waiting for sync" || data.status == "Invalid cache; refresh"))
		request_refresh(this, monday(selected_date))
}



internal fun MainActivity.change_date(date: LocalDate) {
	selected_date = date
	render_schedule()
	load_selected_week()
}



internal fun MainActivity.render_schedule() {
	settings_status = null
	if (settings(this).university != "rsreu") browse_mode = null
	header()
	if (settings(this).university == "rsreu") render_browse_controls()
	val mode = browse_mode
	val target = mode?.let { browse_states.getValue(it).target }
	val data = when {
		mode == null -> snapshot(this, selected_date)
		target != null -> read_browse_week(this, target, selected_date)
		else -> Snapshot("", null, "")
	}
	val week = monday(selected_date)
	val format = DateTimeFormatter.ofPattern("dd MMM", interface_locale(this))
	val group_row = row()
	cell(group_row, text(if (mode == null) "${tr(this, "GROUP", "ГРУППА")} ${settings(this).group}" else target?.option?.label.orEmpty(), 15f))
	cell(group_row, text(display_parity(this, data.parity), 12f, muted).apply { gravity = Gravity.END })
	if (mode == null || target != null) content.addView(group_row)
	val week_row = row()
	cell(week_row, command("[ < ]") { change_date(selected_date.minusWeeks(1)) }, 0.8f)
	val current_week = week == monday(today())
	val week_label = "${week.format(format)} - ${week.plusDays(6).format(format)}"
	val week_caption = if (current_week) "$week_label\n(${tr(this, "current week", "текущая неделя")})" else week_label
	cell(week_row, text(week_caption, 12f, if (current_week) palette.primary else muted).apply {
		gravity = Gravity.CENTER
	}, 2.4f)
	cell(week_row, command("[ > ]") { change_date(selected_date.plusWeeks(1)) }, 0.8f)
	content.addView(week_row)
	val days = row()
	for (index in 0..6) {
		val date = week.plusDays(index.toLong())
		val label = date.format(DateTimeFormatter.ofPattern("EEE", interface_locale(this))).uppercase(Locale.ROOT)
		cell(days, command("$label\n${date.dayOfMonth}", date == selected_date) { change_date(date) }.apply {
			textSize = 11f
			minHeight = dp(38)
			setPadding(dp(1), dp(1), dp(1), dp(1))
			includeFontPadding = false
			contentDescription = date.toString()
		})
	}
	content.addView(days)
	rule()
	val day_row = row()
	cell(day_row, text(selected_date.toString(), 13f, muted))
	cell(day_row, text(data.lessons?.let { class_count(it.count { lesson -> lesson.title.isNotBlank() }, interface_language(this)) } ?: tr(this, "NO DATA", "НЕТ ДАННЫХ"), 12f, muted).apply { gravity = Gravity.END })
	content.addView(day_row)
	val lessons = data.lessons
	val browse_key = target?.let { browse_url(it, selected_date) }
	if (browse_key != null) {
		val status = when {
			browse_key in browse_pending -> tr(this, "loading…", "загрузка…")
			browse_errors.containsKey(browse_key) -> tr(this, "load failed: ", "ошибка загрузки: ") + browse_errors[browse_key] + if (lessons != null) tr(this, " / cache", " / кеш") else ""
			else -> display_status(this, data.status)
		}
		content.addView(text(status, 12f, muted))
	}
	if (mode == BrowseMode.ROOM && lessons != null && selected_date == today()) {
		val now = moscow_time().format(DateTimeFormatter.ofPattern("HH:mm"))
		val active = lessons.filter { now >= it.time.substringBefore('–') && now < it.time.substringAfter('–') }
		val next = lessons.filter { it.time.substringBefore('–') > now }.minByOrNull { it.time.substringBefore('–') }
		val room_status = if (active.isNotEmpty()) {
			tr(this, "Scheduled class until ", "Занятие по расписанию до ") + active.maxOf { it.time.substringAfter('–') }
		} else {
			tr(this, "No scheduled class now", "Сейчас нет занятий по расписанию") +
				if (next != null) " / ${tr(this, "next", "следующее")}: ${next.time.substringBefore('–')}" else ""
		}
		content.addView(text(room_status, 12f, muted))
	}
	if (mode != null && target == null) {
		content.addView(text(tr(this, "Choose an item above.", "Выберите объект выше."), 15f, muted))
	} else if (lessons == null || lessons.isEmpty()) {
		content.addView(text(if (mode == null && settings(this).group.isBlank()) tr(this, "Choose your group in settings.", "Выберите свою группу в настройках.") else if (lessons == null) tr(this, "No schedule loaded.", "Расписание не загружено.") else tr(this, "No classes.", "Нет пар."), 16f).apply {
			setPadding(0, dp(24), 0, dp(24))
		})
	} else {
		for ((index, lesson) in lessons.withIndex()) {
			val now = moscow_time().format(DateTimeFormatter.ofPattern("HH:mm"))
			val finished = selected_date < today() || (selected_date == today() && now >= lesson.time.substringAfter('–'))
			val current = selected_date == today() && now >= lesson.time.substringBefore('–') && now < lesson.time.substringAfter('–')
			val marker = if (current) ">" else if (finished) "x" else " "
			content.addView(text("$marker ${String.format(Locale.ROOT, "%02d", index + 1)} / ${lesson.time}", 12f, if (current) palette.primary else muted))
			content.addView(text(lesson.title.ifBlank { tr(this, "Check changes", "Проверьте изменения") }, 17f, if (finished) muted else palette.primary).apply {
				if (finished) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
				if (current) setTypeface(display_font, Typeface.BOLD)
			})
			content.addView(text(listOf(display_type(this, lesson.type), lesson.rooms).filter { it.isNotBlank() }.joinToString(" / "), 13f, muted))
			if ((mode != null || show_teachers(this)) && lesson.teachers.isNotBlank()) content.addView(text(lesson.teachers, 12f, muted))
			if (mode != null && lesson.groups.isNotBlank()) content.addView(text("${tr(this, "Groups", "Группы")}: ${lesson.groups}", 12f, muted))
			if (lesson.note.isNotBlank()) content.addView(note_view(lesson.note))
			rule()
		}
	}
	val actions = row()
	cell(actions, command(tr(this, "[ refresh ]", "[ обновить ]")) {
		if (mode == null) request_refresh(this, monday(selected_date))
		else if (target == null) load_catalog(mode, true) else load_browse_week(true)
	})
	cell(actions, command(tr(this, "[ today ]", "[ сегодня ]")) { change_date(today()) })
	cell(actions, command(tr(this, "[ source ]", "[ источник ]")) {
		try {
			startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(when {
				target != null -> browse_url(target, selected_date)
				mode != null -> browse_url(mode, browse_states.getValue(mode).filters)
				else -> official_url(this, selected_date)
			})))
		} catch (_: android.content.ActivityNotFoundException) {
			android.widget.Toast.makeText(this, tr(this, "No browser available", "Браузер недоступен"), android.widget.Toast.LENGTH_SHORT).show()
		}
	})
	content.addView(actions)
	theme_footer()
}
