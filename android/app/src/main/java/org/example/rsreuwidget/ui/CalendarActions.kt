package org.example.rsreuwidget.ui

import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.snapshot
import org.example.rsreuwidget.schedule.sources.rsreu.read_browse_week

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import java.time.LocalDate
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.Lesson
import org.example.rsreuwidget.schedule.export_calendar
import org.example.rsreuwidget.schedule.lesson_interval
import org.example.rsreuwidget.settings.display_subject
import org.example.rsreuwidget.settings.tr

private const val export_request = 201

internal fun MainActivity.choose_calendar_export() {
	val date = selected_date
	val mode = browse_mode
	val target = mode?.let { browse_states.getValue(it).target }
	val lessons = (if (mode == null) snapshot(this, date) else target?.let { read_browse_week(this, it, date) })?.lessons
	if (lessons == null) {
		Toast.makeText(this, tr(this, "Load the schedule first", "Сначала загрузите расписание", "Chargez d’abord l’emploi du temps"), Toast.LENGTH_SHORT).show()
		return
	}
	val week = monday(date)
	val (dialog, panel) = makeup_dialog(tr(this, "Export to calendar", "Экспорт в календарь", "Exporter vers le calendrier"))
	panel.addView(command(tr(this, "Selected day", "Выбранный день", "Jour sélectionné")) {
		dialog.dismiss()
		export_days(date.toString(), mapOf(date to lessons))
	})
	panel.addView(command(tr(this, "Selected week", "Выбранная неделя", "Semaine sélectionnée")) {
		dialog.dismiss()
		val days = linkedMapOf<LocalDate, List<Lesson>>()
		for (index in 0..6) {
			val day = week.plusDays(index.toLong())
			val entries = (if (target == null && mode == null) snapshot(this, day) else target?.let { read_browse_week(this, it, day) })?.lessons
			if (entries == null) {
				Toast.makeText(this, tr(this, "Load the full week first", "Сначала загрузите всю неделю", "Chargez d’abord la semaine entière"), Toast.LENGTH_SHORT).show()
				return@command
			}
			days[day] = entries
		}
		export_days(week.toString() + "-week", days)
	})
	panel.addView(command(tr(this, "Cancel", "Отмена", "Annuler")) { dialog.dismiss() })
	show_makeup_dialog(dialog, panel)
}

@Suppress("DEPRECATION")
private fun MainActivity.export_days(label: String, days: Map<LocalDate, List<Lesson>>) {
	val lessons = days.values.flatten()
	if (lessons.none { it.title.isNotBlank() && lesson_interval(it) != null }) {
		Toast.makeText(this, tr(this, "No exportable classes", "Нет пар для экспорта", "Aucun cours à exporter"), Toast.LENGTH_SHORT).show()
		return
	}
	export_payload = export_calendar(days) { display_subject(this, it) }
	try {
		startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
			addCategory(Intent.CATEGORY_OPENABLE)
			type = "text/calendar"
			putExtra(Intent.EXTRA_TITLE, "Shhdule-$label.ics")
		}, export_request)
	} catch (_: android.content.ActivityNotFoundException) {
		export_payload = null
		Toast.makeText(this, tr(this, "No document picker available", "Нет приложения для сохранения файла", "Aucun sélecteur de fichiers disponible"), Toast.LENGTH_SHORT).show()
	}
}

internal fun MainActivity.finish_export(request: Int, result: Int, data: Intent?) {
	if (request != export_request) return
	val payload = export_payload
	export_payload = null
	if (result != Activity.RESULT_OK || data?.data == null) return
	val success = payload != null && runCatching {
		val stream = contentResolver.openOutputStream(data.data!!) ?: error("No output stream")
		stream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
	}.isSuccess
	Toast.makeText(this, if (success) tr(this, "Calendar file saved", "Файл календаря сохранён", "Fichier calendrier enregistré") else tr(this, "Export failed", "Ошибка экспорта", "Échec de l’exportation"), Toast.LENGTH_SHORT).show()
}
