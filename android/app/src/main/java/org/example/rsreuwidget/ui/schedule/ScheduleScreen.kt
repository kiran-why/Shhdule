package org.example.rsreuwidget.ui

import org.example.rsreuwidget.schedule.visible_classes

import org.example.rsreuwidget.themes.lesson_color

import org.example.rsreuwidget.schedule.class_break
import org.example.rsreuwidget.schedule.gap_minutes
import org.example.rsreuwidget.schedule.lesson_progress
import org.example.rsreuwidget.schedule.lesson_interval
import org.example.rsreuwidget.settings.finished_policy
import java.time.Duration
import android.widget.ProgressBar
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.widget.LinearLayout
import android.view.View

import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.example.rsreuwidget.schedule.numbered_lesson_time
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.Snapshot
import org.example.rsreuwidget.schedule.class_count
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.moscow_time
import org.example.rsreuwidget.schedule.official_url
import org.example.rsreuwidget.schedule.display_snapshot
import org.example.rsreuwidget.schedule.snapshot
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseMode
import org.example.rsreuwidget.schedule.sources.rsreu.browse_url
import org.example.rsreuwidget.schedule.sources.rsreu.read_browse_week
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.settings.display_parity
import org.example.rsreuwidget.settings.display_status
import org.example.rsreuwidget.settings.data_load_message
import org.example.rsreuwidget.settings.schedule_load_failed
import org.example.rsreuwidget.settings.display_type
import org.example.rsreuwidget.settings.interface_language
import org.example.rsreuwidget.settings.interface_locale
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.show_teachers
import org.example.rsreuwidget.settings.display_subject
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.workers.request_refresh

internal fun MainActivity.load_selected_week() {
	if (makeups_open || tasks_open) return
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
	finished_expanded = false
	render_schedule()
	load_selected_week()
}



private fun MainActivity.lesson_type_color(type: String): Int = palette.lesson_color(type)



internal fun MainActivity.render_schedule() {
	settings_status = null
	if (ai_open) {
		header()
		render_ai_chat()
		return
	}
	if (settings(this).university != "rsreu") {
		browse_mode = null
		if (campus.page != org.example.rsreuwidget.campus.CampusPage.GAMES) campus.page = null
	}
	if (campus.page?.let { !org.example.rsreuwidget.campus.campus_page_enabled(this, it) } == true) campus.page = null
	header()
	if (campus.page != null) {
		render_campus(campus.page!!)
		return
	}
	if (tasks_open) {
		render_tasks()
		return
	}
	if (makeups_open) {
		render_makeups()
		return
	}
	if (settings(this).university == "rsreu") render_browse_controls()
	val mode = browse_mode
	val target = mode?.let { browse_states.getValue(it).target }
	val data = when {
		mode == null -> display_snapshot(this, selected_date)
		target != null -> read_browse_week(this, target, selected_date).visible_classes(this)
		else -> Snapshot("", null, "")
	}
	val week = monday(selected_date)
	val format = DateTimeFormatter.ofPattern("dd MMM", interface_locale(this))
	val group_row = row()
	cell(group_row, text(if (mode == null) "${tr(this, "Group", "Группа", "Groupe")} ${settings(this).group}" else target?.option?.label.orEmpty(), 15f))
	cell(group_row, text(display_parity(this, data.parity), 12f, muted).apply { gravity = Gravity.END })
	if (mode == null || target != null) {
		content.addView(group_row)
		section_gap(8)
	}
	val week_row = row()
	cell(week_row, command(navigation_marker(this, false)) { change_date(selected_date.minusWeeks(1)) }.apply { textSize = 20f }, 0.8f)
	val current_week = week == monday(today())
	val week_label = "${week.format(format)} - ${week.plusDays(6).format(format)}"
	val week_caption = if (current_week) "$week_label\n(${tr(this, "Current week", "Текущая неделя", "Semaine actuelle")})" else week_label
	cell(week_row, text(week_caption, 12f, if (current_week) palette.primary else muted).apply {
		gravity = Gravity.CENTER
	}, 2.4f)
	cell(week_row, command(navigation_marker(this, true)) { change_date(selected_date.plusWeeks(1)) }.apply { textSize = 20f }, 0.8f)
	content.addView(week_row)
	section_gap(8)
	val days = row()
	for (index in 0..6) {
		val date = week.plusDays(index.toLong())
		val label = date.format(DateTimeFormatter.ofPattern("EEE", interface_locale(this))).replaceFirstChar { it.titlecase(interface_locale(this)) }
		cell(days, command("${if (date == selected_date) collapse_marker(this, false) else " "}\n$label\n${date.dayOfMonth}", calendar_cell = true) { change_date(date) }.apply {
			textSize = 11f * org.example.rsreuwidget.settings.typography_scale(this@render_schedule, display_font)
			minHeight = dp(44)
			setTextColor(if (date == selected_date) palette.primary else muted)
			if (date == selected_date) setTypeface(display_font, android.graphics.Typeface.BOLD)
			setPadding(dp(1), dp(1), dp(1), dp(1))
			includeFontPadding = false
			contentDescription = date.toString()
			isSelected = date == selected_date
		})
	}
	content.addView(days)
	section_gap(4)
	rule()
	val day_row = row()
	val date_info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	date_info.addView(text(selected_date.toString(), 13f, palette.primary))
	date_info.addView(text(data.lessons?.let { class_count(it.count { lesson -> lesson.title.isNotBlank() }, interface_language(this)) } ?: tr(this, "No data", "Нет данных", "Aucune donnée"), 12f, muted))
	day_row.addView(date_info, LinearLayout.LayoutParams(0, -2, 1f))
	val actions = row().apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
	val refresh_action = page_action_icon(PageAction.REFRESH, tr(this, "Refresh", "Обновить", "Actualiser")) {
		if (mode == null) request_refresh(this, monday(selected_date))
		else if (target == null) load_catalog(mode, true) else load_browse_week(true)
	}
	actions.addView(refresh_action, LinearLayout.LayoutParams(dp(44), dp(44)))
	actions.addView(page_action_icon(PageAction.TODAY, tr(this, "Today", "Сегодня", "Aujourd’hui")) { change_date(today()) }, LinearLayout.LayoutParams(dp(44), dp(44)))
	actions.addView(page_action_icon(PageAction.SOURCE, tr(this, "Source", "Источник", "Source")) {
		try {
			startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(when {
				target != null -> browse_url(target, selected_date)
				mode != null -> browse_url(mode, browse_states.getValue(mode).filters)
				else -> official_url(this, selected_date)
			})))
		} catch (_: android.content.ActivityNotFoundException) {
			android.widget.Toast.makeText(this, tr(this, "No browser available", "Браузер недоступен", "Aucun navigateur disponible"), android.widget.Toast.LENGTH_SHORT).show()
		}
	}, LinearLayout.LayoutParams(dp(44), dp(44)))
	day_row.addView(actions, LinearLayout.LayoutParams(-2, -2))
	content.addView(day_row)
	val lessons = data.lessons
	val browse_key = target?.let { browse_url(it, selected_date) }
	if (browse_key != null) {
		val status = when {
			browse_key in browse_pending -> tr(this, "Loading…", "Загрузка…", "Chargement…")
			browse_errors.containsKey(browse_key) -> data_load_message(this, browse_errors[browse_key].orEmpty(), lessons != null)
			else -> display_status(this, data.status)
		}
		content.addView(text(status, 12f, muted))
	}
	if (mode == null && settings(this).group.isNotBlank()) {
		val original = snapshot(this, selected_date)
		if (schedule_load_failed(original.status, original.lessons != null)) {
			content.addView(text(data_load_message(this, original.status, original.lessons != null), 12f, muted))
		}
	}
	if (mode == BrowseMode.ROOM && lessons != null && selected_date == today()) {
		val now = moscow_time().format(DateTimeFormatter.ofPattern("HH:mm"))
		val active = lessons.filter { now >= it.time.substringBefore('–') && now < it.time.substringAfter('–') }
		val next = lessons.filter { it.time.substringBefore('–') > now }.minByOrNull { it.time.substringBefore('–') }
		val room_status = if (active.isNotEmpty()) {
			tr(this, "Scheduled class until ", "Занятие по расписанию до ", "Cours prévu jusqu’à ") + active.maxOf { it.time.substringAfter('–') }
		} else {
			tr(this, "No scheduled class now", "Сейчас нет занятий по расписанию", "Aucun cours prévu actuellement") +
				if (next != null) " / ${tr(this, "Next", "Следующее", "Suivant")}: ${next.time.substringBefore('–')}" else ""
		}
		content.addView(text(room_status, 12f, muted))
	}
	if (mode != null && target == null) {
		content.addView(text(tr(this, "Choose an item above.", "Выберите объект выше.", "Choisissez un élément ci-dessus."), 15f, muted))
	} else if (lessons == null || lessons.isEmpty()) {
		content.addView(text(if (mode == null && settings(this).group.isBlank()) tr(this, "Choose your group in settings.", "Выберите свою группу в настройках.", "Choisissez votre groupe dans les paramètres.") else if (lessons == null) tr(this, "No schedule loaded.", "Расписание не загружено.", "Emploi du temps non chargé.") else tr(this, "No classes.", "Нет пар.", "Aucun cours."), 16f).apply {
			setPadding(0, dp(24), 0, dp(24))
		})
	} else {
		val now = moscow_time()
		val current_date = today()
		val progress = lessons.map { lesson_progress(it, selected_date, current_date, now) }
		val policy = finished_policy(this)
		val count = progress.count { it.finished }
		if (selected_date == current_date) {
			val next = lessons.mapNotNull { lesson_interval(it)?.first }.filter { it > now }.minOrNull()
			if (next != null) {
				val minutes = (Duration.between(now, next).seconds + 59) / 60
				content.addView(text(tr(this, "Next class in $minutes min", "До следующей пары $minutes мин", "Prochain cours dans $minutes min"), 13f, palette.accent))
			}
		}
		if (count > 0 && policy == 0) {
			val finished_label = if (finished_expanded)
				tr(this, "Hide finished ($count)", "Свернуть прошедшие ($count)", "Replier les cours terminés ($count)")
			else tr(this, "Finished classes ($count)", "Прошедшие пары ($count)", "Cours terminés ($count)")
			content.addView(command("$finished_label  ${collapse_marker(this, finished_expanded)}") {
				finished_expanded = !finished_expanded
				render_schedule()
			}.apply { gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL })
		}
		for ((index, lesson) in lessons.withIndex()) {
			val info = progress[index]
			val finished = info.finished
			val current = info.active
			if (finished && (policy == 2 || (policy == 0 && !finished_expanded))) continue
			val previous = lessons.take(index).filter { prior ->
				val end = lesson_interval(prior)?.second
				val start = lesson_interval(lesson)?.first
				end != null && start != null && end < start
			}.maxByOrNull { lesson_interval(it)!!.second }
			if (previous != null && lessons.take(index).none { it.time == lesson.time }) {
				val gap = gap_minutes(previous, lesson)
				if (gap != null) {
					val end = lesson_interval(previous)!!.second
					val start = lesson_interval(lesson)!!.first
					val label = if (selected_date == current_date && now >= end && now < start) {
						val left = (Duration.between(now, start).seconds + 59) / 60
						tr(this, "Break: $gap min · $left min left", "Перемена: $gap мин · осталось $left мин", "Pause : $gap min · reste $left min")
					} else tr(this, "Break: $gap min", "Перемена: $gap мин", "Pause : $gap min")
					content.addView(text(label, 12f, muted))
				}
			}
			val marker = if (current) action_marker(this) else if (finished) "x" else " "
			val time = numbered_lesson_time(lesson, data.bell_times, settings(this).university)
			content.addView(text("$marker $time", 12f, muted).apply {
				if (current) text = SpannableString(text).apply {
					setSpan(ForegroundColorSpan(palette.primary), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
				}
			})
			content.addView(text(display_subject(this, lesson.title).ifBlank { tr(this, "Check changes", "Проверьте изменения", "Vérifiez les modifications") }, 17f, if (finished) muted else palette.primary).apply {
				if (finished) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
			})
			val type_label = display_type(this, lesson.type)
			val details = listOf(type_label, lesson.rooms).filter { it.isNotBlank() }.joinToString(" / ")
			content.addView(text(details, 13f, muted).apply {
				if (type_label.isNotBlank()) {
					text = SpannableString(details).apply {
						setSpan(ForegroundColorSpan(lesson_type_color(lesson.type)), 0, type_label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
					}
				}
			})
			if (lesson.rooms.isNotBlank() && settings(this).university == "rsreu" && lesson.room_links.isNotEmpty()) {
				val details_view = content.getChildAt(content.childCount - 1)
				details_view.setOnClickListener { open_lesson_links(BrowseMode.ROOM, lesson.room_links) }
				details_view.isFocusable = true
			}
			if ((mode != null || show_teachers(this)) && lesson.teachers.isNotBlank()) {
				val names = teacher_rows(lesson.teachers)
				for (name in names) {
					val links = lesson.teacher_links.filter { link ->
						name == link.label || name.startsWith("${link.label} (")
					}
					content.addView(text(name, 12f, muted).apply {
						if (settings(this@render_schedule).university == "rsreu" && links.isNotEmpty()) {
							setOnClickListener { open_lesson_links(BrowseMode.TEACHER, links) }
							isFocusable = true
						}
					})
				}
			}
			if (mode != null && lesson.groups.isNotBlank()) content.addView(text("${tr(this, "Groups", "Группы", "Groupes")}: ${lesson.groups}", 12f, muted))
			if (lesson.note.isNotBlank()) content.addView(note_view(lesson.note))
			if (current) {
				content.addView(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
					max = 100
					this.progress = info.percent
					progressTintList = ColorStateList.valueOf(palette.accent)
				}, LinearLayout.LayoutParams(-1, dp(5)))
				content.addView(text(tr(this, "${info.remaining} min left · ${info.percent}%", "Осталось ${info.remaining} мин · ${info.percent}%", "Reste ${info.remaining} min · ${info.percent}%"), 12f, muted))
				class_break(lesson, now)?.let { pause ->
					val minutes = pause.minutes
					val end = pause.end
					val label = if (pause.active) tr(this, "Break · $minutes min left · ends $end", "Перерыв · осталось $minutes мин · до $end", "Pause · reste $minutes min · fin $end")
					else tr(this, "Break in $minutes min · 5 min · until $end", "Перерыв через $minutes мин · 5 мин · до $end", "Pause dans $minutes min · 5 min · jusqu’à $end")
					content.addView(text(label, 12f, palette.accent))
				}
			}
			rule()
		}
	}

	theme_footer()
}
