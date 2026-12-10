package org.example.rsreuwidget.ui

import android.widget.Toast
import androidx.work.WorkManager
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.snapshot
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.schedule.sources.rsreu.browse_cache
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.widgets.render_widgets
import org.example.rsreuwidget.workers.request_refresh
import java.util.concurrent.TimeUnit

private fun schedule_cache_keys(activity: MainActivity): List<String> = preferences(activity).all.keys.filter {
	it.startsWith("v3:") || it.startsWith("v4:sheets:") || it.startsWith("v5:custom:")
}



private fun cache_summary(activity: MainActivity): String {
	val keys = schedule_cache_keys(activity)
	val values = preferences(activity).all
	val browse = browse_cache(activity).all
	val bytes = keys.sumOf { values[it]?.toString()?.toByteArray(Charsets.UTF_8)?.size?.toLong() ?: 0L } +
		browse.values.sumOf { it.toString().toByteArray(Charsets.UTF_8).size.toLong() }
	return "Group weeks: ${keys.count { !it.endsWith(":error") && !it.endsWith(":empty_candidate") }}\nTeacher/room weeks: ${browse.size}\nCached data: ${bytes / 1024} KiB (payload, not disk size)"
}



internal fun MainActivity.show_diagnostics() {
	val config = settings(this)
	val status = snapshot(this, selected_date).status
	val app = applicationContext
	val heading = "Shhdule ${packageManager.getPackageInfo(packageName, 0).versionName}\nAndroid ${android.os.Build.VERSION.RELEASE}\nSource: ${config.university}\nGroup: ${config.group}\nWeek: ${monday(selected_date)}\nSync: $status\n\n${cache_summary(this)}"
	val (dialog, panel) = makeup_dialog(tr(this, "Diagnostics", "Диагностика", "Diagnostic"))
	val message = text("$heading\n\nWorkManager: checking…", 13f)
	panel.addView(message)
	var network_report: String? = null
	panel.addView(command(tr(this, "Copy network report", "Копировать отчёт сети", "Copier le rapport réseau")) {
		val report = network_report
		if (report == null) {
			Toast.makeText(this, tr(this, "Network check in progress", "Проверка сети ещё выполняется", "Vérification du réseau en cours"), Toast.LENGTH_SHORT).show()
		} else {
			val clipboard = getSystemService(android.content.ClipboardManager::class.java)
			clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Shhdule network", report))
		}
	})
	panel.addView(command(getString(android.R.string.ok)) { dialog.dismiss() })
	show_makeup_dialog(dialog, panel)
	Thread {
		fun label(state: String) = when (state) {
			"ENQUEUED" -> tr(this, "scheduled / waiting", "запланировано / ожидает", "planifié / en attente")
			"RUNNING" -> tr(this, "running now", "выполняется", "en cours")
			"SUCCEEDED" -> tr(this, "finished successfully", "выполнено успешно", "terminé avec succès")
			"FAILED" -> tr(this, "failed", "ошибка", "échec")
			"CANCELLED" -> tr(this, "cancelled", "отменено", "annulé")
			"BLOCKED" -> tr(this, "blocked", "заблокировано", "bloqué")
			else -> state.lowercase()
		}
		val states = listOf("schedule-hourly", "widget-clock", "class-reminders").joinToString("\n") { name ->
			val state = runCatching { WorkManager.getInstance(app).getWorkInfosForUniqueWork(name).get(5, TimeUnit.SECONDS)
				.joinToString(", ") { label(it.state.name) }.ifBlank { tr(this, "not scheduled", "не назначено", "non planifié") } }.getOrDefault(tr(this, "unknown", "неизвестно", "inconnu"))
			"$name: $state"
		}
		val network = org.example.rsreuwidget.network.university_route_report(app)
		val hint = tr(this, "ENQUEUED means the task is queued and waiting for Android conditions.", "ENQUEUED означает, что задача поставлена в очередь и ждёт условий Android.", "ENQUEUED signifie que la tâche attend les conditions Android.")
		runOnUiThread {
			if (dialog.isShowing && !isDestroyed) {
				network_report = network
				message.text = "$heading\n\n$states\n\n$network\n\n$hint"
			}
		}
	}.start()
}



internal fun MainActivity.manage_cache() {
	val (dialog, panel) = makeup_dialog(tr(this, "Cache management", "Управление кешем", "Gestion du cache"))
	panel.addView(text(cache_summary(this) + "\n\n" + tr(this,"Clear downloaded schedules? Tasks, make-ups and settings are kept.","Очистить загруженные расписания? Задачи, отработки и настройки сохранятся.","Effacer les emplois du temps téléchargés ? Les tâches, rattrapages et paramètres sont conservés."), 13f))
	panel.addView(command(getString(android.R.string.cancel)) { dialog.dismiss() })
	panel.addView(command(tr(this, "Clear and reload", "Очистить и загрузить", "Effacer et recharger")) {
			dialog.dismiss()
			val editor = preferences(this).edit()
			for (key in schedule_cache_keys(this)) editor.remove(key)
			editor.apply()
			browse_cache(this).edit().clear().apply()
			update_settings_status()
			render_widgets(this)
			request_refresh(this, monday(selected_date))
			if (monday(selected_date) != monday(today())) request_refresh(this)
			Toast.makeText(this,tr(this,"Cache cleared; refreshing","Кеш очищен; обновляем","Cache effacé ; actualisation"),Toast.LENGTH_SHORT).show()
	})
	show_makeup_dialog(dialog, panel)
}
