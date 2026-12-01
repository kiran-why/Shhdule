package org.example.rsreuwidget.ui

import android.content.res.ColorStateList
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.snapshot
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.settings.Settings
import org.example.rsreuwidget.settings.display_status
import org.example.rsreuwidget.settings.faculties
import org.example.rsreuwidget.settings.interface_language
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.save_settings
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.show_teachers
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.widgets.render_widgets
import org.example.rsreuwidget.workers.request_refresh

internal fun MainActivity.update_settings_status() {
	val week = monday(selected_date)
	val data = snapshot(this, selected_date)
	settings_status?.text = "${tr(this, "status", "статус")} ($week): ${display_status(this, data.status)}"
}



internal fun MainActivity.render_settings() {
	settings_open = true
	header()
	val config = settings(this)
	content.addView(text(tr(this, "> SETTINGS", "> НАСТРОЙКИ"), 18f))
	var selected_font = fonts.saved()
	var selected_theme = palette.ordinal
	var selected_language = if (interface_language(this) == "ru") 1 else 0
	var selected_university = if (config.university == "sheets") 1 else 0
	val faculty_label = settings_label(tr(this, "FACULTY", "ФАКУЛЬТЕТ"))
	val faculty = settings_input(faculties.firstOrNull { it.first == config.faculty }?.second.orEmpty()).apply {
		hint = "ФЭ"
		setHintTextColor(muted)
	}
	val group = settings_input(config.group).apply {
		hint = tr(this@render_settings, "Group number", "Номер группы")
		setHintTextColor(muted)
	}
	fun update_source_fields() {
		faculty.visibility = if (selected_university == 1) View.GONE else View.VISIBLE
		faculty_label.visibility = faculty.visibility
	}
	content.addView(settings_label(tr(this, "LANGUAGE", "ЯЗЫК")))
	content.addView(choice_row(listOf("English", "Русский"), selected_language) { selected_language = it })
	content.addView(settings_label(tr(this, "UNIVERSITY", "УНИВЕРСИТЕТ")))
	content.addView(choice_row(listOf("Радик", "Политех"), selected_university) {
		selected_university = it
		update_source_fields()
	})
	content.addView(faculty_label)
	content.addView(faculty, LinearLayout.LayoutParams(-1, dp(40)))
	content.addView(settings_label(tr(this, "GROUP", "ГРУППА")))
	content.addView(group, LinearLayout.LayoutParams(-1, dp(40)))
	update_source_fields()
	rule()
	val teachers = CheckBox(this).apply {
		text = tr(this@render_settings, "Show teachers", "Показывать преподавателей")
		typeface = display_font
		setTextColor(palette.primary)
		buttonTintList = ColorStateList.valueOf(palette.accent)
		isChecked = show_teachers(this@render_settings)
	}
	content.addView(teachers)
	content.addView(settings_label(tr(this, "THEME", "ТЕМА")))
	content.addView(dropdown(ScheduleTheme.values().map { it.label }, selected_theme) { selected_theme = it }, LinearLayout.LayoutParams(-1, dp(40)))
	content.addView(settings_label(tr(this, "FONT", "ШРИФТ")))
	val preview = text("09:55 – 11:30 / История России", 14f).apply { typeface = fonts.load(selected_font) }
	content.addView(dropdown(fonts.names, selected_font, true) {
		selected_font = it
		preview.typeface = fonts.load(selected_font)
	}, LinearLayout.LayoutParams(-1, dp(40)))
	content.addView(preview)
	content.addView(text(tr(this, "Auto refresh: 60 min / MSK", "Автообновление: 60 мин / МСК"), 12f, muted))
	settings_status = text("", 12f, muted).also { content.addView(it) }
	update_settings_status()
	rule()
	content.addView(command(tr(this, "Save", "Сохранить"), true) {
		val name = group.text.toString().trim()
		if (name.isBlank()) {
			group.error = tr(this, "Enter a group number", "Введите номер группы")
			return@command
		}
		val faculty_id = if (selected_university == 1) config.faculty else {
			val abbreviation = faculty.text.toString().trim()
			val match = faculties.firstOrNull { it.second.equals(abbreviation, ignoreCase = true) }
			if (match == null) {
				faculty.error = tr(this, "Use: ФРТ, ФЭ, ФАИТУ, ФВТ, ИЭФ, ОА, ИДО", "Допустимо: ФРТ, ФЭ, ФАИТУ, ФВТ, ИЭФ, ОА, ИДО")
				faculty.requestFocus()
				return@command
			}
			match.first
		}
		val new_config = Settings(name, faculty_id, if (selected_university == 1) "sheets" else "rsreu")
		interface_font = fonts.load(selected_font)
		preferences(this).edit().putInt("interface_font", selected_font)
			.putString("interface_theme", ScheduleTheme.values()[selected_theme].name).apply()
		apply_palette()
		save_settings(this, new_config, teachers.isChecked, if (selected_language == 1) "ru" else "en")
		settings_open = false
		if (new_config != config) {
			selected_date = today()
			browse_mode = null
		}
		render_schedule()
		render_widgets(this)
		request_refresh(this, monday(selected_date))
		if (monday(selected_date) != monday(today())) request_refresh(this)
	})
	content.addView(text("shh-schedule / v${packageManager.getPackageInfo(packageName, 0).versionName}", 12f, muted))
}
