package org.example.rsreuwidget.workers

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.example.rsreuwidget.ai.RagLibrary
import java.util.concurrent.TimeUnit

class RagCleanupWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
	override fun doWork(): Result = try {
		RagLibrary(applicationContext).use { it.purge_trash(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(30)) }
		Result.success()
	} catch (error: Exception) {
		Result.retry()
	}
}
