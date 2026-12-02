package org.example.rsreuwidget.ui

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import android.widget.LinearLayout
import android.widget.Toast
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.PersonalTask
import org.example.rsreuwidget.schedule.read_tasks
import org.example.rsreuwidget.schedule.save_tasks
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.workers.configure_reminders
import org.example.rsreuwidget.workers.request_reminder_check
import org.example.rsreuwidget.widgets.render_widgets
import java.time.LocalDate
import java.util.UUID



private fun MainActivity.update_tasks(tasks: List<PersonalTask>): Boolean {
	if (!runCatching { save_tasks(this, tasks) }.getOrDefault(false)) {
		Toast.makeText(this, tr(this, "Could not save tasks", "Не удалось сохранить задачи", "Impossible d’enregistrer les tâches"), Toast.LENGTH_LONG).show()
		return false
	}
	configure_reminders(this)
	request_reminder_check(this)
	render_schedule()
	render_widgets(this)
	return true
}



private fun MainActivity.edit_task(tasks: List<PersonalTask>, task: PersonalTask?) {
	val (dialog, panel) = makeup_dialog(tr(this, "Task", "Задача", "Tâche"))
	val title = add_makeup_input(panel, tr(this, "Title", "Название", "Titre"), task?.title.orEmpty(), emptyList())
	val details = add_makeup_input(panel, tr(this, "Details", "Описание", "Description"), task?.details.orEmpty(), emptyList())
	var date = task?.date ?: today().plusDays(1)
	panel.addView(settings_label(tr(this, "Due date", "Срок", "Date limite")))
	lateinit var date_field: android.widget.TextView
	date_field = browse_field("$date  ▾") {
		DatePickerDialog(this, { _, year, month, day ->
			date = LocalDate.of(year, month + 1, day)
			date_field.text = "$date  ▾"
		}, date.year, date.monthValue - 1, date.dayOfMonth).show()
	}
	panel.addView(date_field)
	panel.addView(command(tr(this, "Save", "Сохранить", "Enregistrer"), true) {
		val name = title.text.toString().trim()
		if (name.isBlank()) {
			title.error = tr(this, "Enter a title", "Введите название", "Saisissez un titre")
			return@command
		}
		val item = PersonalTask(task?.id ?: UUID.randomUUID().toString(), name, date, details.text.toString().trim(), task?.done ?: false)
		val updated = if (task == null) tasks + item else tasks.map { if (it.id == task.id) item else it }
		if (update_tasks(updated)) {
			dialog.dismiss()
			if (preferences(this).getBoolean("task_reminders", true) && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
				requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 201)
		}
	})
	show_makeup_dialog(dialog, panel)
}



internal fun MainActivity.render_tasks() {
	val tasks = runCatching { read_tasks(this) }.getOrElse {
		content.addView(text(tr(this, "Could not read tasks", "Не удалось прочитать задачи", "Impossible de lire les tâches"), 14f, muted))
		return
	}
	content.addView(command(tr(this, "+ Add task", "+ Добавить задачу", "+ Ajouter une tâche"), true) { edit_task(tasks, null) }, LinearLayout.LayoutParams(-1, dp(44)))
	section_gap(12)
	if (tasks.isEmpty()) content.addView(text(tr(this, "Nothing planned yet.", "Пока ничего не запланировано.", "Rien de prévu pour le moment."), 14f, muted))
	for (task in tasks.sortedWith(compareBy<PersonalTask> { it.done }.thenBy { it.date })) {
		content.addView(text((if (task.done) "✓ " else "□ ") + task.title, 16f, if (task.done) muted else palette.primary))
		val status = when {
			task.done -> tr(this, "Done", "Выполнено", "Terminé")
			task.date < today() -> tr(this, "Overdue", "Просрочено", "En retard")
			task.date == today() -> tr(this, "Today", "Сегодня", "Aujourd’hui")
			else -> tr(this, "Due", "Срок", "Échéance")
		}
		content.addView(text("$status · ${task.date}", 12f, muted))
		if (task.details.isNotBlank()) content.addView(text(task.details, 13f))
		val actions = row()
		cell(actions, command(if (task.done) tr(this, "Reopen", "Вернуть", "Rouvrir") else tr(this, "Done", "Готово", "Terminé")) {
			update_tasks(tasks.map { if (it.id == task.id) it.copy(done = !it.done) else it })
		})
		cell(actions, command(tr(this, "Edit", "Изменить", "Modifier")) { edit_task(tasks, task) })
		cell(actions, command(tr(this, "Delete", "Удалить", "Supprimer")) {
			confirm_makeup_delete(tr(this, "Delete task?", "Удалить задачу?", "Supprimer la tâche ?")) { update_tasks(tasks.filterNot { it.id == task.id }) }
		})
		content.addView(actions)
		rule()
	}
}
