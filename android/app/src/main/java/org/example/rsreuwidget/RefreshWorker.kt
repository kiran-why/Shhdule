package org.example.rsreuwidget

import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.workers.remind_upcoming

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.LocalDate
import java.time.DayOfWeek
import org.example.rsreuwidget.schedule.read_makeups
import org.example.rsreuwidget.schedule.MakeupPattern
import org.example.rsreuwidget.schedule.week_key
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.prune_cache
import org.example.rsreuwidget.schedule.refresh_data
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.widgets.render_widgets

class RefreshWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
	override fun doWork(): Result {
		synchronized(RefreshWorker::class.java) {
			if (isStopped) return Result.success()
			prune_cache(applicationContext)
			val week = inputData.getString("week")?.let { LocalDate.parse(it) } ?: monday(today())
			refresh_data(applicationContext, week)
			val prefs = preferences(applicationContext)
			val needs_next_week = today().dayOfWeek == DayOfWeek.SUNDAY && prefs.getInt("makeup_reminder_minutes", 1440) > 0 &&
				!prefs.contains(week_key(settings(applicationContext), monday(today()).plusWeeks(1))) &&
				runCatching { read_makeups(applicationContext).any { subject -> subject.slots.any { it.pattern in listOf(MakeupPattern.NUMERATOR, MakeupPattern.DENOMINATOR, MakeupPattern.ALTERNATING) } } }.getOrDefault(false)
			if (inputData.getString("week") == null && (prefs.getBoolean("notify_changes", false) || needs_next_week) && !isStopped)
				refresh_data(applicationContext, week.plusWeeks(1))
			remind_upcoming(applicationContext)
			render_widgets(applicationContext)
		}
		return Result.success()
	}
}
