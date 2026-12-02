package org.example.rsreuwidget.widgets

import org.example.rsreuwidget.settings.finished_policy
import org.example.rsreuwidget.settings.text_scale

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.widget.RemoteViews
import java.time.LocalTime
import java.time.LocalDate
import org.example.rsreuwidget.widget_day_action
import org.example.rsreuwidget.schedule.read_tasks
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.NextScheduleWidget
import org.example.rsreuwidget.R
import org.example.rsreuwidget.ScheduleListService
import org.example.rsreuwidget.ScheduleWidget
import org.example.rsreuwidget.refresh_action
import org.example.rsreuwidget.schedule.Lesson
import org.example.rsreuwidget.schedule.Snapshot
import org.example.rsreuwidget.schedule.lesson_interval
import org.example.rsreuwidget.schedule.moscow_time
import org.example.rsreuwidget.schedule.display_snapshot
import org.example.rsreuwidget.ui.teacher_rows
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.schedule.widget_slots
import org.example.rsreuwidget.schedule.widget_progress
import org.example.rsreuwidget.schedule.class_break
import org.example.rsreuwidget.settings.display_parity
import org.example.rsreuwidget.settings.display_status
import org.example.rsreuwidget.settings.show_teachers
import org.example.rsreuwidget.settings.display_subject
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.themes.schedule_theme

internal fun widget_ids(context: Context, provider: Class<*>): IntArray =
	AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, provider))



internal fun has_widgets(context: Context): Boolean =
	widget_ids(context, ScheduleWidget::class.java).isNotEmpty() || widget_ids(context, NextScheduleWidget::class.java).isNotEmpty()



private fun type_color(context: Context, type: String): Int {
	val dark = !schedule_theme(context).light_system_bars
	return when (type) {
		"LECTURE" -> if (dark) 0xFF81C784.toInt() else 0xFF28733D.toInt()
		"PRACTICE" -> if (dark) 0xFF64B5F6.toInt() else 0xFF185FA7.toInt()
		"LAB" -> if (dark) 0xFFCE93D8.toInt() else 0xFF7846A1.toInt()
		else -> schedule_theme(context).muted
	}
}



private fun SpannableStringBuilder.colored(value: String, color: Int) {
	if (value.isEmpty()) return
	val start = length
	append(value)
	setSpan(ForegroundColorSpan(color), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
}



private fun lesson_text(context: Context, lesson: Lesson, now: LocalTime): CharSequence {
	val theme = schedule_theme(context)
	val interval = lesson_interval(lesson)
	val finished = interval != null && now >= interval.second
	val current = interval != null && now >= interval.first && now < interval.second
	val body = SpannableStringBuilder()
	if (current) body.colored(tr(context, "Now  ", "Сейчас  ", "En cours  "), theme.primary)
	body.colored(lesson.time, if (current) theme.primary else theme.muted)
	body.append("\n")
	if (lesson.type.isNotBlank()) {
		body.colored(compact_type(context, lesson.type), if (finished) theme.muted else type_color(context, lesson.type))
		body.append(" · ")
	}
	val start = body.length
	body.colored(display_subject(context, lesson.title).ifBlank { tr(context, "Check changes", "Проверьте изменения", "Vérifiez les modifications") }, if (finished) theme.muted else theme.primary)
	if (finished) body.setSpan(StrikethroughSpan(), start, body.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
	if (lesson.rooms.isNotBlank()) body.colored("\n" + lesson.rooms.replace("REMOTE", tr(context, "Remote", "Дистант", "À distance")), theme.muted)
	if (show_teachers(context) && lesson.teachers.isNotBlank()) body.colored("\n" + teacher_rows(lesson.teachers).joinToString("\n"), theme.muted)
	if (current) break_caption(context, lesson, now)?.let { body.colored("\n" + it, theme.muted) }
	if (lesson.note.isNotBlank()) body.colored("\n! " + tr(context, "Check source", "Проверьте источник", "Vérifiez la source"), theme.muted)
	return body
}



internal data class WidgetRow(val text: CharSequence, val type: String = "", val current: Boolean = false)



internal fun full_rows(context: Context, data: Snapshot, now: LocalTime): List<WidgetRow> {
	val lessons = data.lessons ?: return listOf(WidgetRow(tr(context, "No schedule loaded.", "Расписание не загружено.", "Emploi du temps non chargé.")))
	if (lessons.isEmpty()) return listOf(WidgetRow(tr(context, "No classes.", "Нет пар.", "Aucun cours.")))
	val visible = if (finished_policy(context) == 2) lessons.filter { lesson_interval(it)?.second?.let { end -> now < end } ?: true } else lessons
	if (visible.isEmpty()) return listOf(WidgetRow(tr(context, "No remaining classes", "Оставшихся пар нет", "Aucun cours restant")))
	return visible.map { lesson ->
		val interval = lesson_interval(lesson)
		WidgetRow(lesson_text(context, lesson, now), lesson.type, interval != null && now >= interval.first && now < interval.second)
	}
}



internal fun row_view(context: Context, row: WidgetRow, width: Int, font: WidgetText = WidgetText(context)): RemoteViews =
	RemoteViews(context.packageName, if (schedule_theme(context).system_font) R.layout.schedule_widget_row_rsreu else R.layout.schedule_widget_row).apply {
		val theme = schedule_theme(context)
		font.bind(this, R.id.widget_row_text, R.id.widget_row_text_image, row.text, 12f * text_scale(context), theme.primary, width - 38, 20)
		setInt(R.id.widget_row_card, "setBackgroundColor", if (row.current) when (theme) {
			ScheduleTheme.SHHWARE -> 0xFF171717.toInt()
			ScheduleTheme.SOFTPAW -> theme.selected
			else -> theme.surface
		} else theme.background)
		setInt(R.id.widget_row_accent, "setBackgroundColor", if (row.current) theme.primary else theme.border)
		setOnClickFillInIntent(R.id.widget_row_card, Intent())
	}



private fun compact_type(context: Context, type: String): String = when (type) {
	"MAKEUP" -> tr(context, "Make-up", "Отработка", "Rattrapage")
	"LECTURE" -> tr(context, "Lecture", "Лекция", "Cours magistral")
	"LAB" -> tr(context, "Lab", "Лаб.", "TP")
	"PRACTICE" -> tr(context, "Practice", "Практика", "TD")
	else -> type
}



private fun render_slot(context: Context, views: RemoteViews, font: WidgetText, width: Int, label_id: Int, label_image: Int, title_id: Int, title_image: Int, label: String, lessons: List<Lesson>, empty: String) {
	val theme = schedule_theme(context)
	val header = SpannableStringBuilder(label)
	val times = lessons.map { it.time }.filter { it.isNotBlank() }.distinct()
	if (times.isNotEmpty()) header.append("  ·  " + times.joinToString(" / "))
	val body = SpannableStringBuilder()
	for (lesson in lessons.distinctBy { listOf(it.title, it.type, it.rooms, it.teachers) }) {
		if (body.isNotEmpty()) body.append("\n")
		if (lesson.type.isNotBlank()) {
			body.colored(compact_type(context, lesson.type), type_color(context, lesson.type))
			body.append(" · ")
		}
		body.append(display_subject(context, lesson.title).ifBlank { tr(context, "Check changes", "Проверьте изменения", "Vérifiez les modifications") })
		if (lesson.rooms.isNotBlank()) body.colored("\n" + lesson.rooms.replace("REMOTE", tr(context, "Remote", "Дистант", "À distance")), theme.muted)
		if (show_teachers(context) && lesson.teachers.isNotBlank()) body.colored("\n" + teacher_rows(lesson.teachers).joinToString("\n"), theme.muted)
	}
	if (body.isEmpty()) body.colored(empty, theme.muted)
	font.bind(views, label_id, label_image, header, 10f * text_scale(context), theme.muted, width - 26, 1)
	font.bind(views, title_id, title_image, body, 11f * text_scale(context), theme.primary, width - 26, 8)
}



private fun break_caption(context: Context, lesson: Lesson, now: LocalTime): String? {
	val pause = class_break(lesson, now) ?: return null
	val minutes = pause.minutes
	return if (pause.active) tr(context, "Break · $minutes min left", "Перерыв · ещё $minutes мин", "Pause · reste $minutes min")
	else tr(context, "Break in $minutes min", "Перерыв через $minutes мин", "Pause dans $minutes min")
}



private fun day_summary(context: Context, data: Snapshot, now: LocalTime): String {
	val lessons = data.lessons ?: return tr(context, "Waiting for schedule", "Ожидание расписания", "En attente de l’emploi du temps")
	val intervals = lessons.mapNotNull(::lesson_interval).distinct()
	if (lessons.isEmpty()) return tr(context, "Free day", "Свободный день", "Journée libre")
	if (intervals.isEmpty()) return tr(context, "Check lesson times", "Проверьте время пар", "Vérifiez les horaires")
	val done = intervals.count { now >= it.second }
	val progress = widget_progress(lessons, now)
	val count = tr(context, "$done/${intervals.size} done", "$done/${intervals.size} завершено", "$done/${intervals.size} terminés")
	val next = intervals.filter { it.first > now }.minByOrNull { it.first }
	return when {
		progress != null -> "$count · " + (lessons.firstNotNullOfOrNull { break_caption(context, it, now) } ?: tr(context, "Ends ${progress.end}", "До ${progress.end}", "Fin à ${progress.end}"))
		next != null -> "$count · " + tr(context, "Next ${next.first}", "Далее ${next.first}", "Suivant à ${next.first}")
		else -> count
	}
}



private fun bind_progress(views: RemoteViews, id: Int, lessons: List<Lesson>, now: LocalTime) {
	val progress = widget_progress(lessons, now)
	views.setViewVisibility(id, if (progress == null) View.GONE else View.VISIBLE)
	views.setProgressBar(id, 100, progress?.percent ?: 0, false)
}



private fun render_full(context: Context, manager: AppWidgetManager, id: Int, data: Snapshot, now: LocalTime, date: LocalDate) {
	val width = widget_width(context, id, true)
	val font = WidgetText(context)
	val theme = schedule_theme(context)
	val views = RemoteViews(context.packageName, when (theme) {
		ScheduleTheme.SHHWARE -> R.layout.schedule_widget
		ScheduleTheme.SOFTPAW -> R.layout.schedule_widget_softpaw
		ScheduleTheme.RSREU -> R.layout.schedule_widget_rsreu
		else -> R.layout.schedule_widget
	})
	val parity = display_parity(context, data.parity)
	font.bind(views, R.id.widget_title, R.id.widget_title_image, listOf(data.title, parity).filter { it.isNotBlank() }.joinToString(" · "), 12f * text_scale(context), theme.primary, width - 40, 2)
	val summary = if (date == today()) day_summary(context, data, now) else if (data.lessons != null)
		tr(context, "${data.lessons.size} classes", "Пар: ${data.lessons.size}", "Cours : ${data.lessons.size}")
	else tr(context, "Waiting for schedule", "Ожидание расписания", "En attente de l’emploi du temps")
	font.bind(views, R.id.widget_summary, R.id.widget_summary_image, summary, 11f * text_scale(context), theme.muted, width - 16, 2)
	val intervals = data.lessons.orEmpty().mapNotNull(::lesson_interval).distinct()
	views.setViewVisibility(R.id.widget_day_progress, if (date == today() && intervals.isNotEmpty()) View.VISIBLE else View.GONE)
	val done = intervals.count { now >= it.second }
	views.setProgressBar(R.id.widget_day_progress, intervals.size.coerceAtLeast(1), done, false)
	font.bind(views, R.id.widget_status, R.id.widget_status_image, display_status(context, data.status), 10f * text_scale(context), theme.muted, width - 16, 1)
	for ((control, image, step) in listOf(Triple(R.id.widget_previous, R.id.widget_previous_image, -1),
		Triple(R.id.widget_today, R.id.widget_today_image, 0), Triple(R.id.widget_forward, R.id.widget_forward_image, 1))) {
		val intent = Intent(context, ScheduleWidget::class.java).setAction(widget_day_action).putExtra("step", step)
		val action = PendingIntent.getBroadcast(context, 20 + step, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
		val label = when (step) { -1 -> "<"; 1 -> ">"; else -> tr(context, "Today", "Сегодня", "Aujourd’hui") }
		font.bind(views, control, image, label, 11f, theme.primary, if (step == 0) width - 108 else 24, 1, true, action)
		val description = when (step) {
			-1 -> tr(context, "Previous day", "Предыдущий день", "Jour précédent")
			1 -> tr(context, "Next day", "Следующий день", "Jour suivant")
			else -> label
		}
		views.setContentDescription(control, description)
		views.setContentDescription(image, description)
	}

	@Suppress("DEPRECATION")
	views.setRemoteAdapter(R.id.widget_list, Intent(context, ScheduleListService::class.java)
		.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).setData(android.net.Uri.parse("shhdule://widget/$id")))
	bind_actions(context, views, ScheduleWidget::class.java, font)
	manager.updateAppWidget(id, views)
	@Suppress("DEPRECATION")
	manager.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
}



private fun bind_actions(context: Context, views: RemoteViews, provider: Class<*>, font: WidgetText) {
	val theme = schedule_theme(context)
	if (theme.name == "CUSTOM") {
		views.setInt(R.id.widget_root, "setBackgroundColor", theme.background)
		views.setInt(R.id.widget_refresh_image, "setColorFilter", theme.primary)
		views.setInt(R.id.widget_tasks_image, "setColorFilter", theme.primary)
	}
	val full = provider == ScheduleWidget::class.java
	val date = if (full) widget_date(context) else today()
	val intent = Intent(context, MainActivity::class.java).putExtra("open_schedule_date", date.toString()).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
	val open = PendingIntent.getActivity(context, if (full) 40 else 41, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
	val refresh = PendingIntent.getBroadcast(context, 1, Intent(context, provider).setAction(refresh_action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
	views.setOnClickPendingIntent(R.id.widget_root, open)
	views.setOnClickPendingIntent(R.id.widget_title, open)
	views.setOnClickPendingIntent(R.id.widget_title_image, open)
	views.setOnClickPendingIntent(R.id.widget_title_frame, open)

	if (full) {
		// Collection rows use a shared mutable template, not the root click listener.
		val row_open = PendingIntent.getActivity(context, 42, intent, PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
		views.setPendingIntentTemplate(R.id.widget_list, row_open)
		for (target in intArrayOf(R.id.widget_schedule_area, R.id.widget_summary_frame, R.id.widget_status_frame, R.id.widget_day_progress))
			views.setOnClickPendingIntent(target, open)
	}

	val refresh_description = tr(context, "Refresh schedule", "Обновить расписание", "Actualiser l’emploi du temps")
	views.setOnClickPendingIntent(R.id.widget_refresh_frame, refresh)
	views.setContentDescription(R.id.widget_refresh_image, refresh_description)
	val tasks = Intent(context, MainActivity::class.java).putExtra("open_tasks", true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
	val tasks_action = PendingIntent.getActivity(context, 30, tasks, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
	val count = runCatching { read_tasks(context).count { !it.done && it.date <= today().plusDays(1) } }.getOrDefault(0)
	val label = if (count > 9) "9+" else count.toString()
	views.setViewVisibility(R.id.widget_tasks_count_frame, if (count > 0) View.VISIBLE else View.GONE)
	if (count > 0) font.bind(views, R.id.widget_tasks, R.id.widget_tasks_count_image, label, 10f, theme.primary, 20, 1, true)
	views.setOnClickPendingIntent(R.id.widget_tasks_frame, tasks_action)
	views.setContentDescription(R.id.widget_tasks_image, tr(context, "Tasks ($count due soon)", "Задачи ($count срочных)", "Tâches ($count urgentes)"))
}



private fun render_next(context: Context, manager: AppWidgetManager, id: Int, data: Snapshot, now: LocalTime) {
	val width = widget_width(context, id, false)
	val font = WidgetText(context)
	val theme = schedule_theme(context)
	val views = RemoteViews(context.packageName, when (theme) {
		ScheduleTheme.SHHWARE -> R.layout.next_schedule_widget
		ScheduleTheme.SOFTPAW -> R.layout.next_schedule_widget_softpaw
		ScheduleTheme.RSREU -> R.layout.next_schedule_widget_rsreu
		else -> R.layout.next_schedule_widget
	})
	val lessons = data.lessons
	val slots = widget_slots(lessons.orEmpty(), now)
	val missing = tr(context, "No schedule loaded", "Нет расписания", "Emploi du temps indisponible")
	val current_label = slots.current.firstNotNullOfOrNull { break_caption(context, it, now) } ?: if (slots.current.isEmpty()) tr(context, "Now", "Сейчас", "En cours") else tr(context, "Now", "Сейчас", "En cours")
	val next_start = slots.next.mapNotNull(::lesson_interval).minOfOrNull { it.first }
	val next_minutes = next_start?.let { ((java.time.Duration.between(now, it).seconds + 59) / 60).coerceAtLeast(0) }
	val next_label = if (next_minutes != null) tr(context, "Next +${next_minutes}m", "Далее +${next_minutes}м", "Suivant +${next_minutes} min") else tr(context, "Next", "Далее", "Suivant")
	bind_progress(views, R.id.widget_current_progress, slots.current, now)

	render_slot(context, views, font, width, R.id.widget_current_label, R.id.widget_current_label_image, R.id.widget_current, R.id.widget_current_image, current_label, slots.current,
		if (lessons == null) missing else tr(context, "No class", "Нет пары", "Pas de cours"))
	render_slot(context, views, font, width, R.id.widget_next_label, R.id.widget_next_label_image, R.id.widget_next, R.id.widget_next_image, next_label, slots.next,
		if (lessons == null) "—" else tr(context, "No more classes", "Пар больше нет", "Plus de cours"))

	font.bind(views, R.id.widget_title, R.id.widget_title_image, data.title.substringBefore(" / "), 11f * text_scale(context), theme.primary, width - 84, 1)
	bind_actions(context, views, NextScheduleWidget::class.java, font)
	manager.updateAppWidget(id, views)
}



@Synchronized



internal fun render_widgets(context: Context) {
	val full_ids = widget_ids(context, ScheduleWidget::class.java)
	val next_ids = widget_ids(context, NextScheduleWidget::class.java)
	if (full_ids.isEmpty() && next_ids.isEmpty()) return
	val manager = AppWidgetManager.getInstance(context)
	val date = today()
	val data = display_snapshot(context, date)
	val now = moscow_time()
	val full_date = widget_date(context)
	val full_now = widget_time(full_date)
	val full_data = display_snapshot(context, full_date)
	for (id in full_ids) render_full(context, manager, id, full_data, full_now, full_date)
	for (id in next_ids) render_next(context, manager, id, data, now)
}



internal fun widget_date(context: Context): LocalDate {
	val value = context.getSharedPreferences("widget_navigation", Context.MODE_PRIVATE).getString("date", null)
	return value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
		?.takeIf { it >= today().minusDays(7) && it <= today().plusDays(7) } ?: today()
}



internal fun widget_time(date: LocalDate): LocalTime = if (date == today()) moscow_time() else LocalTime.MIN
