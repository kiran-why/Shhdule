package org.example.rsreuwidget.widgets

import org.example.rsreuwidget.themes.lesson_color
import org.example.rsreuwidget.themes.scene_resource
import org.example.rsreuwidget.settings.background_enabled
import org.example.rsreuwidget.settings.widget_cards_enabled
import org.example.rsreuwidget.settings.widget_class_stripe_enabled
import org.example.rsreuwidget.settings.widget_animation_enabled

import org.example.rsreuwidget.settings.finished_policy

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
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
import org.example.rsreuwidget.schedule.numbered_lesson_time
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.schedule.moscow_time
import org.example.rsreuwidget.schedule.display_snapshot
import org.example.rsreuwidget.ui.teacher_rows
import org.example.rsreuwidget.ui.action_marker
import org.example.rsreuwidget.ui.navigation_marker
import org.example.rsreuwidget.ui.pixel_icons_enabled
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

private fun type_color(context: Context, type: String): Int = schedule_theme(context).lesson_color(type)



private fun SpannableStringBuilder.colored(value: String, color: Int) {
	if (value.isEmpty()) return
	val start = length
	append(value)
	setSpan(ForegroundColorSpan(color), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
}



private fun lesson_text(context: Context, lesson: Lesson, now: LocalTime, bell_times: List<String>): CharSequence {
	val theme = schedule_theme(context)
	val interval = lesson_interval(lesson)
	val finished = interval != null && now >= interval.second
	val current = interval != null && now >= interval.first && now < interval.second
	val body = SpannableStringBuilder()
	if (current) body.colored("${action_marker(context)} ", theme.primary)
	body.colored(numbered_lesson_time(lesson, bell_times, settings(context).university), if (current) theme.primary else theme.muted)
	body.append("\n")
	if (lesson.type.isNotBlank()) {
		body.colored(compact_type(context, lesson.type), type_color(context, lesson.type))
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



internal data class WidgetRow(val text: CharSequence, val type: String = "", val current: Boolean = false, val is_lesson: Boolean = false)



internal fun full_rows(context: Context, data: Snapshot, now: LocalTime): List<WidgetRow> {
	val lessons = data.lessons ?: return listOf(WidgetRow(tr(context, "No schedule loaded.", "Расписание не загружено.", "Emploi du temps non chargé.")))
	if (lessons.isEmpty()) return listOf(WidgetRow(tr(context, "No classes.", "Нет пар.", "Aucun cours.")))
	val visible = if (finished_policy(context) == 2) lessons.filter { lesson_interval(it)?.second?.let { end -> now < end } ?: true } else lessons
	if (visible.isEmpty()) return listOf(WidgetRow(tr(context, "No remaining classes", "Оставшихся пар нет", "Aucun cours restant")))
	return visible.map { lesson ->
		val interval = lesson_interval(lesson)
		WidgetRow(lesson_text(context, lesson, now, data.bell_times), lesson.type, interval != null && now >= interval.first && now < interval.second, is_lesson = true)
	}
}



internal fun row_view(context: Context, row: WidgetRow, width: Int, font: WidgetText = WidgetText(context)): RemoteViews =
	RemoteViews(context.packageName, if (schedule_theme(context).system_font) R.layout.schedule_widget_row_rsreu else R.layout.schedule_widget_row).apply {
		val theme = schedule_theme(context)
		bind_class_stripe(context, this, R.id.widget_row_accent, R.id.widget_row_content, theme, row.is_lesson, row.type, 6)
		font.bind(this, R.id.widget_row_text, R.id.widget_row_text_image, row.text, 12f, theme.primary, width - 38, 20)
		bind_card_outline(context, this, R.id.widget_row_outline, intArrayOf(R.id.widget_row_border_top, R.id.widget_row_border_bottom,
			R.id.widget_row_border_start, R.id.widget_row_border_end), theme)
		setOnClickFillInIntent(R.id.widget_row_card, Intent())
	}



private fun compact_type(context: Context, type: String): String = when (type) {
	"MAKEUP" -> tr(context, "Make-up", "Отработка", "Rattrapage")
	"LECTURE" -> tr(context, "Lecture", "Лекция", "Cours magistral")
	"LAB" -> tr(context, "Lab", "Лаб.", "TP")
	"PRACTICE" -> tr(context, "Practice", "Практика", "TD")
	else -> type
}



private fun render_slot(context: Context, views: RemoteViews, font: WidgetText, width: Int, label_id: Int, label_image: Int, title_id: Int, title_image: Int, label: String, lessons: List<Lesson>, empty: String, bell_times: List<String>) {
	val theme = schedule_theme(context)
	val header = SpannableStringBuilder(label)
	val times = lessons.map { numbered_lesson_time(it, bell_times, settings(context).university) }.filter { it.isNotBlank() }.distinct()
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
	val stripe_space = if (lessons.isNotEmpty() && widget_class_stripe_enabled(context)) 10 else 0
	font.bind(views, label_id, label_image, header, 10f, theme.muted, width - 26 - stripe_space, 1)
	font.bind(views, title_id, title_image, body, 11f, theme.primary, width - 26 - stripe_space, 4)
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
	font.bind(views, R.id.widget_title, R.id.widget_title_image, listOf(data.title, parity).filter { it.isNotBlank() }.joinToString(" · "), 12f, theme.primary, width - 40, 2)
	val summary = if (date == today()) day_summary(context, data, now) else if (data.lessons != null)
		tr(context, "${data.lessons.size} classes", "Пар: ${data.lessons.size}", "Cours : ${data.lessons.size}")
	else tr(context, "Waiting for schedule", "Ожидание расписания", "En attente de l’emploi du temps")
	font.bind(views, R.id.widget_summary, R.id.widget_summary_image, summary, 11f, theme.muted, width - 16, 2)
	val intervals = data.lessons.orEmpty().mapNotNull(::lesson_interval).distinct()
	views.setViewVisibility(R.id.widget_day_progress, if (date == today() && intervals.isNotEmpty()) View.VISIBLE else View.GONE)
	val done = intervals.count { now >= it.second }
	views.setProgressBar(R.id.widget_day_progress, intervals.size.coerceAtLeast(1), done, false)
	val pet_visible = bind_widget_pet(context, views, width, compact = false)
	font.bind(views, R.id.widget_status, R.id.widget_status_image, display_status(context, data.status), 10f, theme.muted, if (pet_visible) (width - 16) * 3 / 5 else width - 16, 1)
	for ((control, image, step) in listOf(Triple(R.id.widget_previous, R.id.widget_previous_image, -1),
		Triple(R.id.widget_today, R.id.widget_today_image, 0), Triple(R.id.widget_forward, R.id.widget_forward_image, 1))) {
		val intent = Intent(context, ScheduleWidget::class.java).setAction(widget_day_action).putExtra("step", step)
		val action = PendingIntent.getBroadcast(context, 20 + step, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
		val label = when (step) { -1 -> navigation_marker(context, false); 1 -> navigation_marker(context, true); else -> tr(context, "Today", "Сегодня", "Aujourd’hui") }
		font.bind(views, control, image, label, 11f, theme.primary, if (step == 0) width - 88 else 24, 1, true, action)
		val description = when (step) {
			-1 -> tr(context, "Previous day", "Предыдущий день", "Jour précédent")
			1 -> tr(context, "Next day", "Следующий день", "Jour suivant")
			else -> label
		}
		if (step == 0 && pixel_icons_enabled(context)) {
			val bitmap = widget_pixel_icon(context, R.drawable.pixel_schedule_today)
			if (bitmap != null) {
				views.setImageViewBitmap(image, bitmap)
				views.setViewVisibility(control, View.GONE)
				views.setViewVisibility(image, View.VISIBLE)
			}
		}
		views.setInt(image, "setColorFilter", theme.primary)
		views.setContentDescription(control, description)
		views.setContentDescription(image, description)
	}

	@Suppress("DEPRECATION")
	views.setRemoteAdapter(R.id.widget_list, Intent(context, ScheduleListService::class.java)
		.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).setData(android.net.Uri.parse("shhdule://widget/$id")))
	bind_actions(context, views, ScheduleWidget::class.java, id)
	manager.updateAppWidget(id, views)
	@Suppress("DEPRECATION")
	manager.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
}



private fun jungle_widget_background(context: Context, id: Int, color: Int): Bitmap {
	val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
	val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).coerceIn(130, 500)
	val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180).coerceIn(60, 600)
	// Draw at a low, fixed pixel density to limit RemoteViews bitmap size.
	val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
	val canvas = Canvas(bitmap)
	canvas.drawColor(color)
	val vines = listOf(R.drawable.pixel_vine, R.drawable.pixel_vine_short).map { BitmapFactory.decodeResource(context.resources, it) }
	val paint = Paint().apply { isFilterBitmap = false; alpha = 155 }
	val count = (width / 34).coerceAtLeast(4)
	for (i in 0 until count) {
		val vine = vines[i % vines.size]
		val scale = if (i % 3 == 0) 2f else 1f
		val x = (i + 0.3f) * width / count - vine.width * scale / 2
		val y = -(i % 3) * 3f
		canvas.drawBitmap(vine, null, RectF(x, y, x + vine.width * scale, y + vine.height * scale), paint)
	}
	return bitmap
}



private fun bind_class_stripe(context: Context, views: RemoteViews, stripe: Int, content: Int, theme: ScheduleTheme, is_lesson: Boolean, type: String, padding: Int) {
	val visible = is_lesson && widget_class_stripe_enabled(context)
	val density = context.resources.displayMetrics.density
	val inset = (padding * density + 0.5f).toInt()
	val extra = if (visible) (10 * density + 0.5f).toInt() else 0
	views.setViewVisibility(stripe, if (visible) View.VISIBLE else View.GONE)
	views.setInt(stripe, "setBackgroundColor", if (type.isBlank()) theme.border else theme.lesson_color(type))
	views.setViewPadding(content, inset + extra, inset, inset, inset)
}



private fun bind_card_outline(context: Context, views: RemoteViews, outline: Int, sides: IntArray, theme: ScheduleTheme) {
	views.setViewVisibility(outline, if (widget_cards_enabled(context)) View.VISIBLE else View.GONE)
	for (side in sides) views.setInt(side, "setBackgroundColor", theme.border)
}



private fun widget_pixel_icon(context: Context, resource: Int): Bitmap? {
	val icon = BitmapFactory.decodeResource(context.resources, resource) ?: return null
	val metrics = context.resources.displayMetrics
	val size = (16 * metrics.density).toInt().coerceAtLeast(1)
	val bitmap = Bitmap.createScaledBitmap(icon, size, size, false)
	bitmap.density = metrics.densityDpi
	return bitmap
}



private fun bind_actions(context: Context, views: RemoteViews, provider: Class<*>, id: Int) {
	val theme = schedule_theme(context)
	val opacity = org.example.rsreuwidget.settings.preferences(context).getInt("widget_opacity", 100).coerceIn(0, 100)
	val background_alpha = android.graphics.Color.alpha(theme.background) * opacity / 100
	views.setInt(R.id.widget_root, "setBackgroundColor", (theme.background and 0x00ffffff) or (background_alpha shl 24))
	views.setInt(R.id.widget_scene, "setImageAlpha", 255 * opacity / 100)
	val pixel = pixel_icons_enabled(context)
	for ((target, pixel_res, classic_res) in listOf(
		Triple(R.id.widget_refresh_image, R.drawable.pixel_schedule_refresh, R.drawable.navigation_refresh),
		Triple(R.id.widget_tasks_image, R.drawable.student_menu_tasks, R.drawable.navigation_tasks))) {
		val bitmap = if (pixel) widget_pixel_icon(context, pixel_res) else null
		if (bitmap != null) views.setImageViewBitmap(target, bitmap) else views.setImageViewResource(target, classic_res)
		views.setInt(target, "setColorFilter", theme.primary)
	}
	val scene = if (background_enabled(context)) theme.scene_resource() else 0
	val animated = scene != 0 && widget_animation_enabled(context) && bind_widget_animation(context, views, theme)
	if (!animated) views.removeAllViews(R.id.widget_animation_host)
	views.setViewVisibility(R.id.widget_animation_host, if (animated) View.VISIBLE else View.GONE)
	views.setViewVisibility(R.id.widget_scene, if (scene != 0 && !animated) View.VISIBLE else View.GONE)
	if (scene != 0) {
		if (!animated) {
			if (theme == ScheduleTheme.JUNGLE) views.setImageViewBitmap(R.id.widget_scene, jungle_widget_background(context, id, theme.background))
			else views.setImageViewResource(R.id.widget_scene, scene)
		}
		views.setInt(R.id.widget_root, "setBackgroundColor", android.graphics.Color.TRANSPARENT)
	}
	val full = provider == ScheduleWidget::class.java
	if (!full) {
		bind_card_outline(context, views, R.id.widget_current_outline, intArrayOf(R.id.widget_current_border_top, R.id.widget_current_border_bottom,
			R.id.widget_current_border_start, R.id.widget_current_border_end), theme)
		bind_card_outline(context, views, R.id.widget_next_outline, intArrayOf(R.id.widget_next_border_top, R.id.widget_next_border_bottom,
			R.id.widget_next_border_start, R.id.widget_next_border_end), theme)
	}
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
	views.setViewVisibility(R.id.widget_tasks_badge, if (count > 0) View.VISIBLE else View.GONE)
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
	bind_class_stripe(context, views, R.id.widget_current_accent, R.id.widget_current_content, theme, slots.current.isNotEmpty(), widget_slot_type(slots.current.map { it.type }), 5)
	bind_class_stripe(context, views, R.id.widget_next_accent, R.id.widget_next_content, theme, slots.next.isNotEmpty(), widget_slot_type(slots.next.map { it.type }), 5)

	render_slot(context, views, font, width, R.id.widget_current_label, R.id.widget_current_label_image, R.id.widget_current, R.id.widget_current_image, current_label, slots.current,
		if (lessons == null) missing else tr(context, "No class", "Нет пары", "Pas de cours"), data.bell_times)
	render_slot(context, views, font, width, R.id.widget_next_label, R.id.widget_next_label_image, R.id.widget_next, R.id.widget_next_image, next_label, slots.next,
		if (lessons == null) "—" else tr(context, "No more classes", "Пар больше нет", "Plus de cours"), data.bell_times)

	val pet_visible = bind_widget_pet(context, views, width, compact = true)
	font.bind(views, R.id.widget_title, R.id.widget_title_image, data.title.substringBefore(" / "), 11f, theme.primary, if (pet_visible) (width - 64) * 2 / 5 else width - 64, 1)
	bind_actions(context, views, NextScheduleWidget::class.java, id)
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
