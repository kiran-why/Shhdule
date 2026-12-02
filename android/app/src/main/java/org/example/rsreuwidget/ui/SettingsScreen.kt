package org.example.rsreuwidget.ui

import org.example.rsreuwidget.workers.configure_reminders
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest

import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.EditText
import org.example.rsreuwidget.settings.text_scale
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
import org.example.rsreuwidget.settings.schedule_retry_hint
import org.example.rsreuwidget.settings.schedule_load_failed
import org.example.rsreuwidget.settings.faculties
import org.example.rsreuwidget.settings.interface_language
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.save_settings
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.show_teachers
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.widgets.render_widgets
import org.example.rsreuwidget.workers.request_refresh

internal fun MainActivity.update_settings_status() {
	val week = monday(selected_date)
	val data = snapshot(this, selected_date)
	settings_status?.text = "${tr(this, "Status", "Статус", "État")} ($week): ${display_status(this, data.status)}" +
		if (settings(this).group.isNotBlank() && schedule_load_failed(data.status, data.lessons != null)) "\n${schedule_retry_hint(this)}" else ""
}



private fun android.widget.TextView.align_settings_action() = apply {
	gravity = Gravity.START or Gravity.CENTER_VERTICAL
	setPadding(0, paddingTop, paddingRight, paddingBottom)
}



private class SettingsHeading(context: android.content.Context, val label: String) : android.widget.TextView(context)



private fun MainActivity.settings_section(label: String) {
	content.addView(SettingsHeading(this, label).apply {
		text = "$label  ▸"
		textSize = 16f * org.example.rsreuwidget.settings.text_scale(this@settings_section)
		typeface = display_font
		setTextColor(palette.primary)
		minHeight = dp(44)
		gravity = Gravity.CENTER_VERTICAL
		isFocusable = true
	})
}



private fun MainActivity.collapse_settings_sections(): List<LinearLayout> {
	val sections = mutableListOf<LinearLayout>()
	val children = List(content.childCount) { content.getChildAt(it) }
	content.removeAllViews()
	var group: LinearLayout? = null
	for (child in children) {
		if (child is SettingsHeading) {
			content.addView(child)
			val panel = LinearLayout(this).apply {
				orientation = LinearLayout.VERTICAL
				visibility = View.GONE
				setPadding(dp(8), 0, 0, dp(8))
			}
			content.addView(panel, LinearLayout.LayoutParams(-1, -2))
			sections.add(panel)
			group = panel
			child.setOnClickListener {
				val expanded = panel.visibility != View.VISIBLE
				panel.visibility = if (expanded) View.VISIBLE else View.GONE
				child.text = "${child.label}  ${if (expanded) "▾" else "▸"}"
			}
		} else (group ?: content).addView(child)
	}
	return sections
}



private fun MainActivity.university_input_style(field: EditText) = with(field) {
	setSingleLine(true)
	typeface = display_font
	textSize = 13f * text_scale(this@university_input_style)
	includeFontPadding = false
	gravity = Gravity.CENTER_VERTICAL
	setTextColor(palette.primary)
	setHintTextColor(muted)
	minHeight = dp(44)
	minimumHeight = dp(44)
	background = null
	setPadding(dp(2), dp(4), dp(2), dp(4))
	setHighlightColor(selection_background())
	terminal_input_style(palette.primary)
}



private fun MainActivity.faculty_input(initial: String): AutoCompleteTextView {
	val names = faculties.map { it.second }
	val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, names) {
		override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
			text(getItem(position).orEmpty(), 13f).apply {
				minHeight = dp(44)
				gravity = Gravity.CENTER_VERTICAL
				includeFontPadding = false
				setPadding(dp(8), dp(4), dp(8), dp(4))
				setBackgroundColor(palette.surface)
			}
	}
	return AutoCompleteTextView(this).apply {
		university_input_style(this)
		hint = tr(this@faculty_input, "Faculty abbreviation", "Сокращение факультета", "Sigle de la faculté")
		threshold = 1
		setDropDownBackgroundDrawable(ColorDrawable(palette.surface))
		setAdapter(adapter)
		setText(initial, false)
	}
}



internal fun MainActivity.render_settings() {
	settings_open = true
	header()
	val config = settings(this)
	var selected_font = fonts.saved()
	var selected_theme = preferences(this).getString("interface_theme", palette.name) ?: palette.name
	var selected_language = listOf("en", "ru", "fr").indexOf(interface_language(this)).coerceAtLeast(0)
	var selected_university = when (config.university) { "sheets" -> 1; "custom" -> 2; else -> 0 }
	val faculty_label = settings_label(tr(this, "Faculty", "Факультет", "Faculté"))
	val faculty = faculty_input(faculties.firstOrNull { it.first == config.faculty }?.second.orEmpty())
	val group = EditText(this).apply {
		university_input_style(this)
		setText(config.group)
		hint = tr(this@render_settings, "Group number", "Номер группы", "Numéro du groupe")
	}
	val source_label = settings_label(tr(this, "HTTPS JSON URL ({group}, {week})", "HTTPS JSON URL ({group}, {week})", "URL JSON HTTPS ({group}, {week})"))
	val source_input = settings_input(config.source_url, outlined = false).apply { hint = "https://example.org/schedule?group={group}&week={week}" }
	fun update_source_fields() {
		faculty.visibility = if (selected_university != 0) View.GONE else View.VISIBLE
		faculty_label.visibility = faculty.visibility
		source_label.visibility = if (selected_university == 2) View.VISIBLE else View.GONE
		source_input.visibility = source_label.visibility
	}
	val extra = ExtraSettings(this)
	settings_section(tr(this, "University and group", "Университет и группа", "Université et groupe"))
	content.addView(settings_label(tr(this, "University", "Университет", "Université")))
	content.addView(choice_row(listOf("Радик", "Политех", tr(this, "Custom", "Свой", "Perso.")), selected_university) {
		selected_university = it
		update_source_fields()
	})
	content.addView(faculty_label)
	content.addView(faculty, LinearLayout.LayoutParams(-1, -2))
	content.addView(settings_label(tr(this, "Group", "Группа", "Groupe")))
	content.addView(group, LinearLayout.LayoutParams(-1, -2))
	content.addView(source_label)
	content.addView(source_input, LinearLayout.LayoutParams(-1, dp(44)))
	update_source_fields()
	settings_section(tr(this, "Schedule", "Расписание", "Emploi du temps"))
	val teachers = CheckBox(this).apply {
		text = tr(this@render_settings, "Show teachers", "Показывать преподавателей", "Afficher les enseignants")
		typeface = display_font
		setTextColor(palette.primary)
		buttonTintList = ColorStateList.valueOf(palette.accent)
		minHeight = dp(44)
		isChecked = show_teachers(this@render_settings)
	}
	content.addView(teachers)
	extra.render_schedule_options()
	content.addView(command(tr(this, "Export to calendar", "Экспорт в календарь", "Exporter vers le calendrier")) { choose_calendar_export() }.align_settings_action())
	content.addView(text(tr(this, "Auto refresh: 60 min / MSK", "Автообновление: 60 мин / МСК", "Actualisation auto : 60 min / MSK"), 12f, muted))
	settings_status = text("", 12f, muted).also { content.addView(it) }
	update_settings_status()
	settings_section(tr(this, "Interface", "Интерфейс", "Interface"))
	content.addView(settings_label(tr(this, "Language", "Язык", "Langue")))
	content.addView(dropdown(listOf("English", "Русский", "Français"), selected_language) { selected_language = it }, LinearLayout.LayoutParams(-1, dp(44)))
	content.addView(settings_label(tr(this, "Theme", "Тема", "Thème")))
	val theme_picker = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	fun refresh_theme_picker() {
		val themes = org.example.rsreuwidget.themes.theme_choices(this)
		val index = themes.indexOfFirst { it.first == selected_theme }.coerceAtLeast(0)
		selected_theme = themes[index].first
		theme_picker.removeAllViews()
		theme_picker.addView(dropdown(themes.map { it.second.label }, index) { selected_theme = themes[it].first }, LinearLayout.LayoutParams(-1, dp(44)))
	}
	refresh_theme_picker()
	content.addView(theme_picker)
	content.addView(settings_label(tr(this, "App icon", "Значок приложения", "Icône de l’application")))
	content.addView(app_icon_picker(), LinearLayout.LayoutParams(-1, dp(44)))
	content.addView(command(tr(this, "Theme editor", "Конструктор темы", "Éditeur de thème")) {
		open_theme_editor(selected_theme) { selected_theme = it; refresh_theme_picker() }
	}.align_settings_action())
	content.addView(settings_label(tr(this, "Font", "Шрифт", "Police")))
	val preview = text(tr(this, "Example: Read the source, Luke.", "Пример: Читай исходники, Люк.", "Exemple : Lis le code source, Luke."), 14f, muted).apply {
		typeface = fonts.load(selected_font)
	}
	content.addView(dropdown(fonts.names, selected_font, true) {
		selected_font = it
		preview.typeface = fonts.load(selected_font)
	}, LinearLayout.LayoutParams(-1, dp(44)))
	content.addView(preview)
	section_gap(8)
	extra.render_interface()
	settings_section(tr(this, "Menu sections", "Разделы меню", "Rubriques du menu"))
	val menu_options = org.example.rsreuwidget.campus.CampusPage.values().associateWith { page ->
		CheckBox(this).apply {
			text = campus_label(page)
			typeface = display_font
			setTextColor(palette.primary)
			buttonTintList = ColorStateList.valueOf(palette.accent)
			minHeight = dp(44)
			isChecked = org.example.rsreuwidget.campus.campus_page_enabled(this@render_settings, page)
			content.addView(this, LinearLayout.LayoutParams(-1, -2))
		}
	}
	settings_section(tr(this, "Pets", "Питомцы", "Compagnons"))
	extra.render_pets()
	settings_section(tr(this, "Notifications", "Уведомления", "Notifications"))
	extra.render_notifications()
	settings_section(tr(this, "Updates", "Обновления", "Mises à jour"))
	extra.render_updates()
	content.addView(command(tr(this, "Check for updates", "Проверить обновления", "Rechercher des mises à jour")) { check_for_updates(true) }.align_settings_action())

	settings_section(tr(this, "System", "Система", "Système"))
	content.addView(command(tr(this, "Diagnostics", "Диагностика", "Diagnostic")) { show_diagnostics() }.align_settings_action())
	content.addView(command(tr(this, "Cache management", "Управление кешем", "Gestion du cache")) { manage_cache() }.align_settings_action())
	val sections = collapse_settings_sections()
	fun reveal_university() {
		val panel = sections.first()
		if (panel.visibility != View.VISIBLE) {
			val heading = content.getChildAt(content.indexOfChild(panel) - 1)
			heading.performClick()
		}
	}
	rule()
	content.addView(command(tr(this, "Save", "Сохранить", "Enregistrer"), true) {
		val name = group.text.toString().trim()
		if (name.isBlank()) {
			reveal_university()
			group.error = tr(this, "Enter a group number", "Введите номер группы", "Saisissez un numéro de groupe")
			return@command
		}
		val faculty_id = if (selected_university == 0) {
			val chosen = faculties.firstOrNull { it.second.equals(faculty.text.toString().trim(), ignoreCase = true) }
			if (chosen == null) {
				reveal_university()
				faculty.error = tr(this, "Enter a valid faculty abbreviation", "Введите сокращение факультета из подсказок", "Saisissez un sigle de faculté valide")
				faculty.requestFocus()
				return@command
			}
			chosen.first
		} else config.faculty
		val source_url = source_input.text.toString().trim()
		if (selected_university == 2 && runCatching { org.example.rsreuwidget.schedule.sources.custom.custom_url(source_url, name, monday(today())) }.isFailure) {
			reveal_university()
			source_input.error = "HTTPS URL with {group} and {week} required"
			return@command
		}
		val new_config = Settings(name, faculty_id, when (selected_university) { 1 -> "sheets"; 2 -> "custom"; else -> "rsreu" }, source_url)
		interface_font = fonts.load(selected_font)
		preferences(this).edit().putInt("interface_font", selected_font)
			.putString("interface_theme", selected_theme).apply()
		val menu_preferences = preferences(this).edit()
		for ((page, toggle) in menu_options) menu_preferences.putBoolean("menu_${page.name.lowercase(java.util.Locale.ROOT)}", toggle.isChecked)
		menu_preferences.apply()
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
	}.align_settings_action())
	content.addView(text("Shhdule / v${packageManager.getPackageInfo(packageName, 0).versionName}", 12f, muted))
}
