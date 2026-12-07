package org.example.rsreuwidget

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.example.rsreuwidget.widgets.render_widgets

class WidgetClockWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
	override fun doWork(): Result {
		render_widgets(applicationContext)
		return Result.success()
	}
}
