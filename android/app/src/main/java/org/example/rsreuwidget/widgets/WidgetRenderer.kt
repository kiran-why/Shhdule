package org.example.rsreuwidget.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.widget.RemoteViews
import java.time.LocalTime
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
import org.example.rsreuwidget.schedule.snapshot
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.schedule.widget_slots
import org.example.rsreuwidget.settings.display_status
import org.example.rsreuwidget.settings.show_teachers
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.themes.schedule_theme

internal fun widget_ids(context: Context, provider: Class<*>): IntArray =
	AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, provider))



internal fun has_widgets(context: Context): Boolean =
	widget_ids(context, ScheduleWidget::class.java).isNotEmpty() || widget_ids(context, NextScheduleWidget::class.java).isNotEmpty()



private fun lesson_text(context: Context, lesson: Lesson, now: LocalTime, markers: Boolean): CharSequence {
	val interval = lesson_interval(lesson)
	val finished = interval != null && now >= interval.second
	val current = interval != null && now >= interval.first && now < interval.second
	val body = SpannableStringBuilder()
	if (markers) body.append(if (current) "> " else if (finished) "x " else "  ")
	body.append(lesson.time)
	if (lesson.rooms.isNotBlank()) body.append(" / " + lesson.rooms)
	body.append("\n")
	val start = body.length
	body.append(lesson.title.ifBlank { tr(context, "Check changes", "Проверьте изменения") })
	if (finished && markers) {
		body.setSpan(StrikethroughSpan(), start, body.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
		body.setSpan(ForegroundColorSpan(if (schedule_theme(context) == ScheduleTheme.SHHWARE) Color.LTGRAY else schedule_theme(context).muted), start, body.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
	}
	if (show_teachers(context) && lesson.teachers.isNotBlank()) body.append("\n" + lesson.teachers)
	if (lesson.note.isNotBlank()) body.append("\n! " + tr(context, "check source", "проверьте источник"))
	return body
}



internal fun full_rows(context: Context, data: Snapshot, now: LocalTime): List<CharSequence> {
	val lessons = data.lessons ?: return listOf(tr(context, "No schedule loaded.", "Расписание не загружено."))
	if (lessons.isEmpty()) return listOf(tr(context, "No classes.", "Нет пар."))
	return lessons.map { lesson_text(context, it, now, true) }
}



internal fun row_view(context: Context, text: CharSequence): RemoteViews =
	RemoteViews(context.packageName, if (schedule_theme(context) == ScheduleTheme.RSREU) R.layout.schedule_widget_row_rsreu else R.layout.schedule_widget_row).apply {
		setTextViewText(R.id.widget_row_text, text)
		setTextColor(R.id.widget_row_text, schedule_theme(context).primary)
	}



private fun compact_type(context: Context, type: String): String = when (type) {
	"LECTURE" -> tr(context, "lecture", "лекция")
	"LAB" -> tr(context, "lab", "лаб.")
	"PRACTICE" -> tr(context, "practice", "практика")
	else -> type
}



private fun render_slot(context: Context, views: RemoteViews, label_id: Int, title_id: Int, label: String, lessons: List<Lesson>, empty: String) {
	val details = lessons.map { lesson ->
		val room = lesson.rooms.replace("REMOTE", tr(context, "remote", "дистант"))
		listOf(compact_type(context, lesson.type), room).filter { it.isNotBlank() }.joinToString(" / ")
	}.filter { it.isNotBlank() }.distinct()
	val titles = lessons.map { it.title.ifBlank { tr(context, "Check changes", "Проверьте изменения") } }.distinct()
	views.setTextViewText(label_id, (listOf(label) + details).joinToString(" / "))
	views.setTextViewText(title_id, titles.joinToString(" / ").ifBlank { empty })
}



private fun render_full(context: Context, manager: AppWidgetManager, ids: IntArray, data: Snapshot, now: LocalTime) {
	if (ids.isEmpty()) return
	val views = RemoteViews(context.packageName, when (schedule_theme(context)) {
		ScheduleTheme.SHHWARE -> R.layout.schedule_widget
		ScheduleTheme.SOFTPAW -> R.layout.schedule_widget_softpaw
		ScheduleTheme.RSREU -> R.layout.schedule_widget_rsreu
	})
	views.setTextViewText(R.id.widget_title, data.title)
	views.setTextViewText(R.id.widget_status, display_status(context, data.status))
	bind_actions(context, views, ScheduleWidget::class.java)

	if (Build.VERSION.SDK_INT >= 31) {
		val items = RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(false).setViewTypeCount(2)
		for ((index, text) in full_rows(context, data, now).withIndex()) {
			items.addItem(index.toLong(), row_view(context, text))
		}
		views.setRemoteAdapter(R.id.widget_list, items.build())
		manager.updateAppWidget(ids, views)
	} else {
		@Suppress("DEPRECATION")
		views.setRemoteAdapter(R.id.widget_list, Intent(context, ScheduleListService::class.java))
		manager.updateAppWidget(ids, views)
		@Suppress("DEPRECATION")
		manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
	}
}



private fun bind_actions(context: Context, views: RemoteViews, provider: Class<*>) {
	val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
	val refresh = PendingIntent.getBroadcast(context, 1, Intent(context, provider).setAction(refresh_action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
	views.setOnClickPendingIntent(R.id.widget_root, open)
	views.setOnClickPendingIntent(R.id.widget_title, open)
	views.setOnClickPendingIntent(R.id.widget_refresh, refresh)
	views.setContentDescription(R.id.widget_refresh, tr(context, "Refresh schedule", "Обновить расписание"))
}



private fun render_next(context: Context, manager: AppWidgetManager, ids: IntArray, data: Snapshot, now: LocalTime) {
	if (ids.isEmpty()) return
	val views = RemoteViews(context.packageName, when (schedule_theme(context)) {
		ScheduleTheme.SHHWARE -> R.layout.next_schedule_widget
		ScheduleTheme.SOFTPAW -> R.layout.next_schedule_widget_softpaw
		ScheduleTheme.RSREU -> R.layout.next_schedule_widget_rsreu
	})
	val lessons = data.lessons
	val slots = widget_slots(lessons.orEmpty(), now)
	val missing = tr(context, "No schedule loaded", "Нет расписания")
	val current_label = tr(context, "now", "сейчас")
	val next_label = tr(context, "next", "далее")

	render_slot(context, views, R.id.widget_current_label, R.id.widget_current, current_label, slots.current,
		if (lessons == null) missing else tr(context, "No class", "Нет пары"))
	render_slot(context, views, R.id.widget_next_label, R.id.widget_next, next_label, slots.next,
		if (lessons == null) "—" else tr(context, "No more classes", "Пар больше нет"))

	val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
	views.setOnClickPendingIntent(R.id.widget_root, open)
	manager.updateAppWidget(ids, views)
}



@Synchronized



internal fun render_widgets(context: Context) {
	val full_ids = widget_ids(context, ScheduleWidget::class.java)
	val next_ids = widget_ids(context, NextScheduleWidget::class.java)
	if (full_ids.isEmpty() && next_ids.isEmpty()) return
	val manager = AppWidgetManager.getInstance(context)
	val date = today()
	val data = snapshot(context, date)
	val now = moscow_time()
	render_full(context, manager, full_ids, data, now)
	render_next(context, manager, next_ids, data, now)
}
