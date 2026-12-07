package org.example.rsreuwidget.workers

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.Duration
import org.json.JSONObject
import org.example.rsreuwidget.schedule.read_tasks
import org.example.rsreuwidget.schedule.makeup_due
import org.example.rsreuwidget.schedule.task_due
import org.example.rsreuwidget.schedule.read_makeups
import org.example.rsreuwidget.schedule.makeup_number
import org.example.rsreuwidget.schedule.makeup_start
import org.example.rsreuwidget.schedule.week_key
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.moscow_time
import org.example.rsreuwidget.schedule.snapshot
import org.example.rsreuwidget.schedule.lesson_interval
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.display_subject
import org.example.rsreuwidget.settings.tr

private fun send_notice(context: Context, channel: String, id: Int, title: String, message: String): Boolean {
	if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return false
	val manager = context.getSystemService(NotificationManager::class.java) ?: return false
	if (!manager.areNotificationsEnabled()) return false
	val label = when (channel) {
		"classes" -> tr(context, "Class reminders", "Напоминания о парах", "Rappels de cours")
		"makeups" -> tr(context, "Make-up reminders", "Напоминания об отработках", "Rappels de rattrapage")
		"tasks" -> tr(context, "Task reminders", "Напоминания о задачах", "Rappels de tâches")
		else -> tr(context, "Schedule changes", "Изменения расписания", "Modifications des cours")
	}
	manager.createNotificationChannel(NotificationChannel(channel, label, NotificationManager.IMPORTANCE_DEFAULT))
	if (manager.getNotificationChannel(channel)?.importance == NotificationManager.IMPORTANCE_NONE) return false
	val open = PendingIntent.getActivity(context, if (channel == "tasks") 32 else 0, Intent(context, MainActivity::class.java).putExtra("open_tasks", channel == "tasks"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
	val notice = Notification.Builder(context, channel).setSmallIcon(android.R.drawable.ic_dialog_info)
		.setContentTitle(title).setContentText(message).setStyle(Notification.BigTextStyle().bigText(message))
		.setContentIntent(open).setAutoCancel(true).build()
	return runCatching { manager.notify(id, notice) }.isSuccess
}

internal fun notify_schedule_change(context: Context, week: java.time.LocalDate) {
	if (!preferences(context).getBoolean("notify_changes", false) || week < monday(today())) return
	send_notice(context, "schedule_changes", week.hashCode(), tr(context, "Schedule changed", "Расписание изменилось", "Emploi du temps modifié"),
		tr(context, "Group ${settings(context).group} · Week of $week. Open the app to review.", "Группа ${settings(context).group} · Неделя с $week. Откройте приложение.", "Groupe ${settings(context).group} · Semaine du $week. Ouvrez l’application pour consulter."))
}

@Synchronized
internal fun remind_upcoming(context: Context) {
	remind_makeups(context)
	remind_tasks(context)
	remind_classes(context)
}



private fun remind_classes(context: Context) {
	val lead = preferences(context).getInt("reminder_minutes", 0)
	if (lead <= 0 || settings(context).group.isBlank()) return
	val date = today()
	val now = moscow_time()
	val lessons = snapshot(context, date).lessons ?: return
	val next = lessons.filter { it.title.isNotBlank() }.mapNotNull { lesson -> lesson_interval(lesson)?.first?.let { it to lesson } }
		.filter { it.first > now }.groupBy { it.first }.minByOrNull { it.key } ?: return
	val minutes = (Duration.between(now, next.key).seconds + 59) / 60
	if (minutes > lead) return
	val store = context.getSharedPreferences("reminder_history", Context.MODE_PRIVATE)
	val key = "$date|${settings(context)}|${next.key}"
	if (store.getString("date", "") != date.toString()) store.edit().clear().putString("date", date.toString()).apply()
	if (store.getBoolean(key, false)) return
	val title = tr(context, "Class in $minutes min", "Пара через $minutes мин", "Cours dans $minutes min")
	val message = next.value.joinToString(" / ") { (_, lesson) -> listOf(display_subject(context, lesson.title), lesson.rooms).filter { it.isNotBlank() }.joinToString(" · ") }
	if (send_notice(context, "classes", key.hashCode(), title, message)) store.edit().putBoolean(key, true).apply()
}



private fun remind_makeups(context: Context) {
	if (preferences(context).getInt("makeup_reminder_minutes", 0) <= 0) return
	val config = settings(context)
	val date = today()
	val now = date.atTime(moscow_time())
	val subjects = runCatching { read_makeups(context) }.getOrElse { return }
	val history = context.getSharedPreferences("makeup_day_history", Context.MODE_PRIVATE)
	// Keep tomorrow's keys after midnight to avoid a second notification.
	for (key in history.all.keys) if (key.substringBefore('|') < date.toString()) history.edit().remove(key).apply()
	for (day in listOf(date, date.plusDays(1))) {
		val week = preferences(context).getString(week_key(config, monday(day)), null)?.let { runCatching { JSONObject(it) }.getOrNull() }
		val parity = week?.optString("parity").orEmpty()
		val array = week?.optJSONArray("bell_times")?.optJSONArray(day.dayOfWeek.value - 1)
		val bells = if (array != null) List(array.length()) { array.optString(it) } else emptyList()
		for (subject in subjects) for (slot in subject.slots) {
			val number = makeup_number(slot, day, parity) ?: continue
			val start = makeup_start(config.university, number, bells) ?: continue
			if (!makeup_due(now, day.atTime(start))) continue
			val key = "$day|${subject.id}|${slot.id}|$start"
			if (history.getBoolean(key, false)) continue
			val title = if (day > date) tr(context, "Make-up class tomorrow", "Завтра отработка", "Rattrapage demain") else tr(context, "Make-up class today", "Сегодня отработка", "Rattrapage aujourd’hui")
			val message = listOf(display_subject(context, subject.title), tr(context, "Class $number at $start", "Пара $number в $start", "Cours $number à $start"), slot.teacher, slot.room).filter { it.isNotBlank() }.joinToString(" · ")
			if (send_notice(context, "makeups", ("makeup|$key").hashCode(), title, message)) history.edit().putBoolean(key, true).apply()
		}
	}
}



private fun remind_tasks(context: Context) {
	if (!preferences(context).getBoolean("task_reminders", false)) return
	val date = today()
	val history = context.getSharedPreferences("task_reminder_history", Context.MODE_PRIVATE)
	for (key in history.all.keys) if (key.substringBefore('|') < date.toString()) history.edit().remove(key).apply()
	val tasks = runCatching { read_tasks(context) }.getOrElse { return }
	for (task in tasks) {
		if (!task_due(date.atTime(moscow_time()), task.date, task.done, task.due_time)) continue
		val key = "${task.date}|${task.id}|${task.due_time}"
		if (history.getBoolean(key, false)) continue
		val title = if (task.date > date) tr(context, "Task due tomorrow", "Завтра срок задачи", "Tâche à terminer demain") else tr(context, "Task due today", "Сегодня срок задачи", "Tâche à terminer aujourd’hui")
		if (send_notice(context, "tasks", ("task|$key").hashCode(), title, listOf(task.title, task.due_time, task.due_lesson, task.details).filter { it.isNotBlank() }.joinToString(" · "))) history.edit().putBoolean(key, true).apply()
	}
}
