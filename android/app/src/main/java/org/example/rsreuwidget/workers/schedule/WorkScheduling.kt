package org.example.rsreuwidget.workers

import org.example.rsreuwidget.settings.preferences

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import org.example.rsreuwidget.RefreshWorker
import org.example.rsreuwidget.WidgetClockWorker
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.widgets.has_widgets

internal const val clock_work = "widget-clock"



internal fun schedule_periodic(context: Context) {
	configure_reminders(context)
	val cleanup = PeriodicWorkRequestBuilder<RagCleanupWorker>(1, TimeUnit.DAYS).build()
	WorkManager.getInstance(context).enqueueUniquePeriodicWork("rag-trash-cleanup", ExistingPeriodicWorkPolicy.KEEP, cleanup)
	val request = PeriodicWorkRequestBuilder<RefreshWorker>(1, TimeUnit.HOURS).build()
	WorkManager.getInstance(context).enqueueUniquePeriodicWork("schedule-hourly", ExistingPeriodicWorkPolicy.KEEP, request)

	if (has_widgets(context)) {
		val clock = PeriodicWorkRequestBuilder<WidgetClockWorker>(15, TimeUnit.MINUTES).build()
		WorkManager.getInstance(context).enqueueUniquePeriodicWork(clock_work, ExistingPeriodicWorkPolicy.KEEP, clock)
	}
}



internal fun request_refresh(context: Context, week: LocalDate = monday(today())) {
	val request = OneTimeWorkRequestBuilder<RefreshWorker>().setInputData(workDataOf("week" to week.toString())).build()
	WorkManager.getInstance(context).enqueueUniqueWork("schedule-now-$week", ExistingWorkPolicy.REPLACE, request)
}


internal fun configure_reminders(context: Context) {
	val manager = WorkManager.getInstance(context)
	if (preferences(context).getInt("reminder_minutes", 0) <= 0 && preferences(context).getInt("makeup_reminder_minutes", 0) <= 0 && !preferences(context).getBoolean("task_reminders", false)) {
		manager.cancelUniqueWork("class-reminders")
		return
	}
	val request = PeriodicWorkRequestBuilder<ReminderWorker>(15, TimeUnit.MINUTES).build()
	manager.enqueueUniquePeriodicWork("class-reminders", ExistingPeriodicWorkPolicy.KEEP, request)
}



internal fun request_reminder_check(context: Context) {
	if (preferences(context).getInt("makeup_reminder_minutes", 0) <= 0 && !preferences(context).getBoolean("task_reminders", false)) return
	WorkManager.getInstance(context).enqueueUniqueWork("makeup-reminder-now", ExistingWorkPolicy.REPLACE,
		OneTimeWorkRequestBuilder<ReminderWorker>().build())
}
