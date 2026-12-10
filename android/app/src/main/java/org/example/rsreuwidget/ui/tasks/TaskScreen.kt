package org.example.rsreuwidget.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.LinearLayout
import android.widget.Toast
import android.text.Editable
import android.text.TextWatcher
import org.example.rsreuwidget.schedule.cached_makeup_lessons
import org.example.rsreuwidget.schedule.matching_task_subjects
import org.example.rsreuwidget.schedule.complete_task_title
import org.example.rsreuwidget.schedule.deadlines_for_subject
import org.example.rsreuwidget.schedule.next_class_deadlines
import org.example.rsreuwidget.schedule.task_subject_key
import org.example.rsreuwidget.settings.display_subject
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
	val subjects = (cached_makeup_lessons(this, include_browse = false).map { it.title } + next_class_deadlines(this).map { it.title })
		.filter { it.isNotBlank() }.distinctBy { task_subject_key(it) }.sorted()
	val subject_labels = subjects.associateWith { display_subject(this, it) }
	val title = add_makeup_input(panel, tr(this, "Title", "Название", "Titre"), task?.title.orEmpty(), emptyList()).apply {
		setSingleLine(false)
		inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
		imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_NONE
		setHorizontallyScrolling(false)
		maxLines = 8
	}
	val suggestions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	panel.addView(suggestions)
	var chosen_subject: String? = subjects.firstOrNull { task_subject_key(display_subject(this, it)) == task_subject_key(task?.due_lesson.orEmpty().substringBefore(" / ")) }
	fun matches(query: String): List<String> {
		val raw = matching_task_subjects(query, subjects)
		val translated = matching_task_subjects(query, subject_labels.values.toList())
		return (raw + subjects.filter { subject_labels[it] in translated }).distinctBy { task_subject_key(it) }
	}
	var inserting_subject = false
	fun show_suggestions() {
		suggestions.removeAllViews()
		val selected = chosen_subject
		if (selected != null) {
			suggestions.addView(browse_field("${action_marker(this)} ${display_subject(this, selected)}") {
				chosen_subject = null
				show_suggestions()
			}.apply {
				val cross = getDrawable(action_icon_resource(org.example.rsreuwidget.R.drawable.makeup_delete))?.mutate()
				cross?.setTint(palette.primary)
				cross?.setBounds(0, 0, dp(22), dp(22))
				setCompoundDrawablesRelative(null, null, cross, null)
			})
			return
		}
		for (subject in matches(title.text.toString()).take(5)) {
			suggestions.addView(browse_field("+ ${display_subject(this, subject)}") {
				val label = display_subject(this, subject)
				inserting_subject = true
				try {
					val completed = complete_task_title(title.text.toString(), label, listOf(subject))
					title.setText(completed)
					title.setSelection(completed.length)
					chosen_subject = subject
				} finally { inserting_subject = false }
				show_suggestions()
			})
		}
	}
	title.addTextChangedListener(object : TextWatcher {
		override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
		override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
			if (inserting_subject) return
			if (chosen_subject?.let { it in matches(s?.toString().orEmpty()) } != true) chosen_subject = null
			show_suggestions()
		}
		override fun afterTextChanged(s: Editable?) = Unit
	})
	show_suggestions()
	val details = add_makeup_input(panel, tr(this, "Details", "Описание", "Description"), task?.details.orEmpty(), emptyList()).apply {
		setSingleLine(false)
		inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
		imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_NONE
		setHorizontallyScrolling(false)
		maxLines = 8
	}
	var date = task?.date ?: today().plusDays(1)
	var due_time = task?.due_time.orEmpty()
	var due_lesson = task?.due_lesson.orEmpty()
	fun deadline_label() = listOf(date.toString(), due_time, due_lesson).filter { it.isNotBlank() }.joinToString(" · ")
	panel.addView(settings_label(tr(this, "Due date", "Срок", "Date limite")))
	lateinit var date_field: android.widget.TextView
	fun refresh_deadlines() {
		val week = org.example.rsreuwidget.schedule.monday(today())
		for (offset in 0L..2L) org.example.rsreuwidget.workers.request_refresh(this, week.plusWeeks(offset))
		Toast.makeText(this, tr(this, "Refresh requested; reopen after sync.", "Обновление запрошено; откройте список после синхронизации.", "Actualisation demandée ; rouvrez après synchronisation."), Toast.LENGTH_LONG).show()
	}
	fun choose_class(subject: String) {
		val candidates = deadlines_for_subject(next_class_deadlines(this), subject)
		val (picker, choices) = makeup_dialog(display_subject(this, subject))
		if (candidates.isEmpty()) choices.addView(text(tr(this, "No future classes for this subject in cache.", "В кеше нет будущих занятий по этому предмету.", "Aucun cours futur en cache pour cette matière."), 14f, muted))
		for (candidate in candidates) {
			val type = org.example.rsreuwidget.settings.display_type(this, candidate.type)
			val label = listOf(display_subject(this, candidate.title), type).filter { it.isNotBlank() }.joinToString(" / ")
			choices.addView(browse_field("$label\n${candidate.date} · ${candidate.time}") {
				chosen_subject = subject
				show_suggestions()
				date = candidate.date
				due_time = candidate.time.toString()
				due_lesson = label
				date_field.text = action_label("${deadline_label()}  ${collapse_marker(this, false)}")
				picker.dismiss()
			})
		}
		choices.addView(command(tr(this, "Refresh future weeks", "Загрузить следующие недели", "Actualiser les prochaines semaines")) {
			picker.dismiss()
			refresh_deadlines()
		})
		show_makeup_dialog(picker, choices)
	}
	fun choose_subject() {
		val found = matches(title.text.toString())
		val selected = chosen_subject ?: found.singleOrNull()
		if (selected != null) { choose_class(selected); return }
		val available = if (found.isNotEmpty()) found else (subjects + next_class_deadlines(this).map { it.title }).distinctBy { task_subject_key(it) }
		val (picker, choices) = makeup_dialog(tr(this, "Choose subject", "Выберите предмет", "Choisissez une matière"))
		if (available.isEmpty()) choices.addView(text(tr(this, "No subjects in cache.", "В кеше нет предметов.", "Aucune matière en cache."), 14f, muted))
		for (subject in available) choices.addView(browse_field(display_subject(this, subject)) { picker.dismiss(); choose_class(subject) })
		choices.addView(command(tr(this, "Refresh future weeks", "Загрузить следующие недели", "Actualiser les prochaines semaines")) { picker.dismiss(); refresh_deadlines() })
		show_makeup_dialog(picker, choices)
	}
	date_field = browse_field("${deadline_label()}  ${collapse_marker(this, false)}") {
		val (picker, choices) = makeup_dialog(tr(this, "Due date", "Срок", "Date limite"))
		choices.addView(browse_field(tr(this, "Before next class", "До следующей пары", "Avant le prochain cours")) {
			picker.dismiss()
			choose_subject()
		})
		choices.addView(browse_field(tr(this, "Specific date", "Конкретная дата", "Date précise")) {
			picker.dismiss()
			choose_themed_date(date) { chosen_date ->
				date = chosen_date
				due_time = ""
				due_lesson = ""
				date_field.text = action_label("${deadline_label()}  ${collapse_marker(this, false)}")
			}
		})
		show_makeup_dialog(picker, choices)
	}
	panel.addView(date_field)
	panel.addView(command(tr(this, "Save", "Сохранить", "Enregistrer")) {
		val name = title.text.toString().trim()
		if (name.isBlank()) {
			title.error = tr(this, "Enter a title", "Введите название", "Saisissez un titre")
			return@command
		}
		val item = PersonalTask(task?.id ?: UUID.randomUUID().toString(), name, date, details.text.toString().trim(), task?.done ?: false, due_time, due_lesson)
		val updated = if (task == null) tasks + item else tasks.map { if (it.id == task.id) item else it }
		if (update_tasks(updated)) {
			dialog.dismiss()
			if (preferences(this).getBoolean("task_reminders", false) && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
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
	content.addView(command(tr(this, "+ Add task", "+ Добавить задачу", "+ Ajouter une tâche")) { edit_task(tasks, null) }, LinearLayout.LayoutParams(-1, dp(44)))
	section_gap(12)
	if (tasks.isEmpty()) content.addView(text(tr(this, "Nothing planned yet.", "Пока ничего не запланировано.", "Rien de prévu pour le moment."), 14f, muted))
	for (task in tasks.sortedWith(compareBy<PersonalTask> { it.done }.thenBy { it.date }.thenBy { it.due_time.ifBlank { "23:59" } })) {
		val actions = row()
		cell(actions, text(task.title, 16f, if (task.done) muted else palette.primary).apply {
			if (task.done) paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
		})

		actions.addView(subject_icon(org.example.rsreuwidget.R.drawable.task_check,
			if (task.done) tr(this, "Reopen", "Вернуть", "Rouvrir") else tr(this, "Done", "Готово", "Terminé")) {
			update_tasks(tasks.map { if (it.id == task.id) it.copy(done = !it.done) else it })
		}.apply { if (task.done) setColorFilter(palette.primary) })
		actions.addView(overflow_action(listOf(
			tr(this, "Edit", "Изменить", "Modifier") to { edit_task(tasks, task); Unit },
			tr(this, "Delete", "Удалить", "Supprimer") to {
				confirm_makeup_delete(tr(this, "Delete task?", "Удалить задачу?", "Supprimer la tâche ?")) { update_tasks(tasks.filterNot { it.id == task.id }) }
				Unit
			}
		)))
		content.addView(actions)
		val status = when {
			task.done -> tr(this, "Done", "Выполнено", "Terminé")
			(task.date < today() || task.date == today() && task.due_time.isNotBlank() && task.due_time <= org.example.rsreuwidget.schedule.moscow_time().toString().take(5)) -> tr(this, "Overdue", "Просрочено", "En retard")
			task.date == today() -> tr(this, "Today", "Сегодня", "Aujourd’hui")
			else -> tr(this, "Due", "Срок", "Échéance")
		}
		content.addView(text(listOf("$status · ${task.date}", task.due_time, task.due_lesson).filter { it.isNotBlank() }.joinToString(" · "), 12f, muted))
		if (task.details.isNotBlank()) content.addView(text(task.details, 13f, if (task.done) muted else palette.primary).apply {
			if (task.done) paintFlags = paintFlags or android.graphics.Paint.STRIKE_THRU_TEXT_FLAG
		})
		rule()
	}
}
