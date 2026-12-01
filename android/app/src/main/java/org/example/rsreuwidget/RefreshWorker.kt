package org.example.rsreuwidget

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.time.LocalDate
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
			render_widgets(applicationContext)
		}
		return Result.success()
	}
}
