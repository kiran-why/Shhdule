package org.example.rsreuwidget.ui

import org.example.rsreuwidget.workers.configure_reminders
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest

import android.content.res.ColorStateList
import android.view.Gravity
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
	settings_status?.text = "${tr(this, "Status", "Статус", "État")} ($week): ${display_status(this, data.status)}"
}



private fun MainActivity.settings_section(label: String) {
	val heading = row().apply {
		gravity = Gravity.CENTER
		setPadding(0, dp(8), 0, dp(8))
	}
	val line_height = dp(1).coerceAtLeast(1)
	heading.addView(View(this).apply { setBackgroundColor(palette.muted) }, LinearLayout.LayoutParams(0, line_height, 1f))
	heading.addView(text(label, 18f, palette.primary).apply {
		gravity = Gravity.CENTER
		setPadding(dp(10), dp(4), dp(10), dp(4))
		maxWidth = (resources.displayMetrics.widthPixels - dp(96)).coerceAtLeast(dp(96))
	}, LinearLayout.LayoutParams(-2, -2))
	heading.addView(View(this).apply { setBackgroundColor(palette.muted) }, LinearLayout.LayoutParams(0, line_height, 1f))
	content.addView(heading, LinearLayout.LayoutParams(-1, -2).apply {
		setMargins(0, dp(16), 0, dp(10))
	})
}



internal fun MainActivity.render_settings() {
	settings_open = true
	header()
	val config = settings(this)
	content.addView(text(tr(this, "> Settings", "> Настройки", "> Paramètres"), 18f))
	var selected_font = fonts.saved()
	var selected_theme = palette.ordinal
	var selected_language = listOf("en", "ru", "fr").indexOf(interface_language(this)).coerceAtLeast(0)
	var selected_university = if (config.university == "sheets") 1 else 0
	val faculty_label = settings_label(tr(this, "Faculty", "Факультет", "Faculté"))
	val faculty = settings_input(faculties.firstOrNull { it.first == config.faculty }?.second.orEmpty()).apply {
		hint = "ФЭ"
		setHintTextColor(muted)
	}
	val group = settings_input(config.group).apply {
		hint = tr(this@render_settings, "Group number", "Номер группы", "Numéro du groupe")
		setHintTextColor(muted)
	}
	fun update_source_fields() {
		faculty.visibility = if (selected_university == 1) View.GONE else View.VISIBLE
		faculty_label.visibility = faculty.visibility
	}
	val extra = ExtraSettings(this)
	settings_section(tr(this, "University and group", "Университет и группа", "Université et groupe"))
	content.addView(settings_label(tr(this, "University", "Университет", "Université")))
	content.addView(choice_row(listOf("Радик", "Политех"), selected_university) {
		selected_university = it
		update_source_fields()
	})
	content.addView(faculty_label)
	content.addView(faculty, LinearLayout.LayoutParams(-1, dp(40)))
	content.addView(settings_label(tr(this, "Group", "Группа", "Groupe")))
	content.addView(group, LinearLayout.LayoutParams(-1, dp(40)))
	update_source_fields()
	settings_section(tr(this, "Schedule", "Расписание", "Emploi du temps"))
	val teachers = CheckBox(this).apply {
		text = tr(this@render_settings, "Show teachers", "Показывать преподавателей", "Afficher les enseignants")
		typeface = display_font
		setTextColor(palette.primary)
		buttonTintList = ColorStateList.valueOf(palette.accent)
		isChecked = show_teachers(this@render_settings)
	}
	content.addView(teachers)
	extra.render_schedule_options()
	content.addView(command(tr(this, "Export to calendar", "Экспорт в календарь", "Exporter vers le calendrier")) { choose_calendar_export() })
	content.addView(text(tr(this, "Auto refresh: 60 min / MSK", "Автообновление: 60 мин / МСК", "Actualisation auto : 60 min / MSK"), 12f, muted))
	settings_status = text("", 12f, muted).also { content.addView(it) }
	update_settings_status()
	settings_section(tr(this, "Interface", "Интерфейс", "Interface"))
	content.addView(settings_label(tr(this, "Language", "Язык", "Langue")))
	content.addView(dropdown(listOf("English", "Русский", "Français"), selected_language) { selected_language = it }, LinearLayout.LayoutParams(-1, dp(44)))
	content.addView(settings_label(tr(this, "Theme", "Тема", "Thème")))
	content.addView(dropdown(ScheduleTheme.values().map { it.label }, selected_theme) { selected_theme = it }, LinearLayout.LayoutParams(-1, dp(40)))
	content.addView(settings_label(tr(this, "Font", "Шрифт", "Police")))
	val preview = text(tr(this, "Example: Read the source, Luke.", "Пример: Читай исходники, Люк.", "Exemple : Lis le code source, Luke."), 14f, muted).apply {
		typeface = fonts.load(selected_font)
	}
	content.addView(dropdown(fonts.names, selected_font, true) {
		selected_font = it
		preview.typeface = fonts.load(selected_font)
	}, LinearLayout.LayoutParams(-1, dp(40)))
	content.addView(preview)
	section_gap(8)
	extra.render_interface()
	settings_section(tr(this, "Pets", "Питомцы", "Compagnons"))
	extra.render_pets()
	settings_section(tr(this, "Notifications", "Уведомления", "Notifications"))
	extra.render_notifications()
	settings_section(tr(this, "Updates", "Обновления", "Mises à jour"))
	extra.render_updates()
	content.addView(command(tr(this, "Check for updates", "Проверить обновления", "Rechercher des mises à jour")) { check_for_updates(true) })

	rule()
	content.addView(command(tr(this, "Save", "Сохранить", "Enregistrer"), true) {
		val name = group.text.toString().trim()
		if (name.isBlank()) {
			group.error = tr(this, "Enter a group number", "Введите номер группы", "Saisissez un numéro de groupe")
			return@command
		}
		val faculty_id = if (selected_university == 1) config.faculty else {
			val abbreviation = faculty.text.toString().trim()
			val match = faculties.firstOrNull { it.second.equals(abbreviation, ignoreCase = true) }
			if (match == null) {
				faculty.error = tr(this, "Use: ФРТ, ФЭ, ФАИТУ, ФВТ, ИЭФ, ОА, ИДО", "Допустимо: ФРТ, ФЭ, ФАИТУ, ФВТ, ИЭФ, ОА, ИДО", "Utilisez : ФРТ, ФЭ, ФАИТУ, ФВТ, ИЭФ, ОА, ИДО")
				faculty.requestFocus()
				return@command
			}
			match.first
		}
		val new_config = Settings(name, faculty_id, if (selected_university == 1) "sheets" else "rsreu")
		interface_font = fonts.load(selected_font)
		preferences(this).edit().putInt("interface_font", selected_font)
			.putString("interface_theme", ScheduleTheme.values()[selected_theme].name).apply()
		extra.save()
		apply_palette()
		save_settings(this, new_config, teachers.isChecked, listOf("en", "ru", "fr")[selected_language])
		settings_open = false
		finished_expanded = false
		if (new_config != config) {
			selected_date = today()
			makeups_open = false
			tasks_open = false
			browse_mode = null
		}
		render_schedule()
		render_widgets(this)
		configure_reminders(this)
		if (extra.notifications_requested() && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
			requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 200)
		request_refresh(this, monday(selected_date))
		if (monday(selected_date) != monday(today())) request_refresh(this)
	})
	content.addView(text("Shhdule / v${packageManager.getPackageInfo(packageName, 0).versionName}", 12f, muted))
}
