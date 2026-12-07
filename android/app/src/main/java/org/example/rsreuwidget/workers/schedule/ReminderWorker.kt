package org.example.rsreuwidget.workers

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters

class ReminderWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
	override fun doWork(): Result {
		remind_upcoming(applicationContext)
		return Result.success()
	}
}
