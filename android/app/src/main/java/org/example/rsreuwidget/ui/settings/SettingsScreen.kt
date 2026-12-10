package org.example.rsreuwidget.ui

import org.example.rsreuwidget.workers.configure_reminders
import android.os.Build
import android.content.pm.PackageManager
import android.Manifest

import android.content.res.ColorStateList
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.EditText
import org.example.rsreuwidget.settings.text_scale
import org.example.rsreuwidget.settings.typography_scale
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
import org.example.rsreuwidget.settings.data_load_message
import org.example.rsreuwidget.settings.schedule_load_failed
import org.example.rsreuwidget.settings.faculties
import org.example.rsreuwidget.settings.interface_language
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.save_settings
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.show_teachers
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.themes.theme_choices
import org.example.rsreuwidget.widgets.render_widgets
import org.example.rsreuwidget.workers.request_refresh

internal fun MainActivity.update_settings_status() {
	val week = monday(selected_date)
	val data = snapshot(this, selected_date)
	settings_status?.text = "${tr(this, "Status", "Статус", "État")} ($week): " +
		if (settings(this).group.isNotBlank() && schedule_load_failed(data.status, data.lessons != null)) data_load_message(this, data.status, data.lessons != null) else display_status(this, data.status)
}



private fun android.widget.TextView.align_settings_action() = apply {
	gravity = Gravity.START or Gravity.CENTER_VERTICAL
	setPadding(0, paddingTop, paddingRight, paddingBottom)
}



private class SettingsHeading(context: android.content.Context, val label: String, val nested: Boolean) : android.widget.TextView(context)



private fun MainActivity.settings_section(label: String, nested: Boolean = false) {
	content.addView(SettingsHeading(this, label, nested).apply {
		text = action_label("$label  ${collapse_marker(this@settings_section, false)}")
		textSize = 16f * typography_scale(this@settings_section, display_font)
		typeface = display_font
		setTextColor(palette.primary)
		minHeight = dp(44)
		gravity = Gravity.CENTER_VERTICAL
		isFocusable = true
	})
}



private fun MainActivity.collapse_settings_sections(): Map<String, Pair<SettingsHeading, LinearLayout>> {
	val sections = linkedMapOf<String, Pair<SettingsHeading, LinearLayout>>()
	val children = List(content.childCount) { content.getChildAt(it) }
	content.removeAllViews()
	var group: LinearLayout? = null
	var top_group: LinearLayout? = null
	var top_label = ""
	for ((index, child) in children.withIndex()) {
		if (child is SectionGap && group != null && children.getOrNull(index + 1) is SettingsLabel) continue
		if (child is SettingsHeading) {
			val parent = if (child.nested) top_group ?: content else content
			parent.addView(child)
			val panel = LinearLayout(this).apply {
				orientation = LinearLayout.VERTICAL
				visibility = View.GONE
				setPadding(dp(8), 0, 0, dp(8))
			}
			parent.addView(panel, LinearLayout.LayoutParams(-1, -2))
			if (!child.nested) { top_group = panel; top_label = child.label }
			sections[if (child.nested) "$top_label/${child.label}" else child.label] = child to panel
			group = panel
			child.setOnClickListener {
				val expanded = panel.visibility != View.VISIBLE
				panel.visibility = if (expanded) View.VISIBLE else View.GONE
				child.text = action_label("${child.label}  ${collapse_marker(this, expanded)}")
			}
		} else {
			val parent = group ?: content
			if (group != null && child is SettingsLabel) {
				val params = (child.layoutParams as? LinearLayout.LayoutParams) ?: LinearLayout.LayoutParams(-1, -2)
				params.topMargin = if (parent.childCount == 0) 0 else dp(12)
				parent.addView(child, params)
			} else parent.addView(child)
		}
	}
	return sections
}



private fun MainActivity.university_input_style(field: EditText) = with(field) {
	setSingleLine(true)
	typeface = display_font
	textSize = 13f * typography_scale(this@university_input_style, display_font)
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
				setBackgroundColor(android.graphics.Color.TRANSPARENT)
			}
	}
	return AutoCompleteTextView(this).apply {
		university_input_style(this)
		inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
		setSingleLine(true)
		hint = tr(this@faculty_input, "Faculty abbreviation", "Сокращение факультета", "Sigle de la faculté")
		threshold = 1
		setDropDownBackgroundDrawable(dropdown_window_background())
		setAdapter(adapter)
		setText(initial, false)
	}
}



internal fun MainActivity.render_settings(open_sections: Set<String> = emptySet()) {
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
	val source_input = settings_input(config.source_url).apply { hint = "https://example.org/schedule?group={group}&week={week}" }
	fun update_source_fields() {
		faculty.visibility = if (selected_university != 0) View.GONE else View.VISIBLE
		faculty_label.visibility = faculty.visibility
		source_label.visibility = if (selected_university == 2) View.VISIBLE else View.GONE
		source_input.visibility = source_label.visibility
	}
	var changed: () -> Unit = {}
	val extra = ExtraSettings(this) { changed() }
	content.addView(settings_label(tr(this, "Language", "Язык", "Langue")))
	content.addView(dropdown(listOf("English", "Русский", "Français"), selected_language) { selected_language = it; changed() }, LinearLayout.LayoutParams(-1, dp(44)))
	section_gap(8)
	settings_section(tr(this, "University and group", "Университет и группа", "Université et groupe"))
	content.addView(settings_label(tr(this, "University", "Университет", "Université")))
	content.addView(dropdown(listOf("Радик", "Политех", tr(this, "Custom", "Свой", "Perso.")), selected_university) {
		selected_university = it
		update_source_fields()
		changed()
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
		textSize = 14f * typography_scale(this@render_settings, display_font)
		setTextColor(palette.primary)
		buttonTintList = ColorStateList.valueOf(palette.accent)
		minHeight = dp(44)
		isChecked = show_teachers(this@render_settings)
	}
	content.addView(teachers)
	extra.render_schedule_options()
	section_gap(8)
	content.addView(settings_label(tr(this, "Schedule data", "Данные расписания", "Données des cours")))
	content.addView(text(tr(this, "Auto refresh: 60 min / MSK", "Автообновление: 60 мин / МСК", "Actualisation auto : 60 min / MSK"), 12f, muted))
	settings_status = text("", 12f, muted).also { content.addView(it) }
	update_settings_status()
	content.addView(command(tr(this, "Export to calendar", "Экспорт в календарь", "Exporter vers le calendrier")) { choose_calendar_export() }.align_settings_action())
	settings_section(tr(this, "Widgets", "Виджеты", "Widgets"))
	extra.render_widgets_options()
	settings_section(tr(this, "Interface", "Интерфейс", "Interface"))
	settings_section(tr(this, "Theme and appearance", "Тема и оформление", "Thème et apparence"), nested = true)
	if (theme_choices(this).none { it.first == selected_theme }) selected_theme = ScheduleTheme.SHHWARE.name
	val theme_picker = theme_dropdown(selected_theme) {
		selected_theme = it
		extra.sync_background_setting()
		changed()
	}
	content.addView(theme_picker, LinearLayout.LayoutParams(-1, dp(44)))
	val daily_theme = CheckBox(this).apply {
		text = tr(this@render_settings, "New theme every day", "Новая тема каждый день", "Un thème par jour")
		setTextColor(palette.primary)
		typeface = display_font
		textSize = 14f * typography_scale(this@render_settings, display_font)
		buttonTintList = ColorStateList.valueOf(palette.accent)
		isChecked = preferences(this@render_settings).getBoolean("daily_theme", false)
	}
	content.addView(settings_label(tr(this, "App icon", "Значок приложения", "Icône de l’application")))
	content.addView(app_icon_picker(), LinearLayout.LayoutParams(-1, dp(52)))
	content.addView(daily_theme)
	content.addView(settings_label(tr(this, "Interface icons", "Иконки интерфейса", "Icônes de l’interface")))
	val icon_theme_is_rsreu = selected_theme == org.example.rsreuwidget.themes.ScheduleTheme.RSREU.name
	val icon_style_key = if (icon_theme_is_rsreu) "rsreu_pixel_icons" else "student_menu_icons"
	val icon_style_default = !icon_theme_is_rsreu
	content.addView(dropdown(listOf(
		tr(this, "Pixel", "Пиксельные", "Pixel"),
		tr(this, "Classic", "Стандартные", "Classiques")
	), if (preferences(this).getBoolean(icon_style_key, icon_style_default)) 0 else 1) { index ->
		preferences(this).edit().putBoolean(icon_style_key, index == 0).apply()
		render_widgets(this)
	}, LinearLayout.LayoutParams(-1, dp(44)))
	extra.render_theme_options()
	content.addView(command(tr(this, "Reset to defaults", "Сбросить оформление", "Rétablir les réglages d’apparence")) {
		val (dialog, panel) = makeup_dialog(tr(this, "Reset appearance?", "Сбросить оформление?", "Réinitialiser l’apparence ?"))
		panel.addView(text(tr(this, "Restore Shhware, pixel font and icons, and default appearance. Your account, group and files are kept.", "Вернуть Shhware, пиксельный шрифт, иконки и стандартное оформление. Аккаунт, группа и файлы сохранятся.", "Rétablir Shhware, la police et les icônes pixel. Le compte, le groupe et les fichiers sont conservés."), 13f))
		panel.addView(command(tr(this, "Cancel", "Отмена", "Annuler")) { dialog.dismiss() })
		panel.addView(command(tr(this, "Reset", "Сбросить", "Réinitialiser")) {
			dialog.dismiss()
			settings_commit?.invoke()
			settings_commit = null
			preferences(this).edit()
				.putString("interface_theme", ScheduleTheme.SHHWARE.name)
				.putInt("interface_font", 2).putInt("text_scale", 100)
				.putBoolean("daily_theme", false).putBoolean("student_menu_icons", true)
				.putBoolean("background_enabled", true).putBoolean("show_logo", true)
				.putBoolean("shhware_web_enabled", true).putBoolean("shhware_eyes_enabled", false)
				.putBoolean("cats_enabled", true).putInt("cat_choice", 0)
				.putBoolean("sounds_enabled", true).apply()
			interface_font = fonts.load(2)
			apply_palette()
			render_widgets(this)
			val interface_section = tr(this, "Interface", "Интерфейс", "Interface")
			val appearance_section = tr(this, "Theme and appearance", "Тема и оформление", "Thème et apparence")
			render_settings(setOf(interface_section, "$interface_section/$appearance_section"))
		})
		show_makeup_dialog(dialog, panel)
	}.align_settings_action())
	section_gap(12)
	settings_section(tr(this, "Typography", "Типографика", "Typographie"), nested = true)
	content.addView(settings_label(tr(this, "Font", "Шрифт", "Police")))
	val preview = text(tr(this, "Example: Read the source, Luke.", "Пример: Читай исходники, Люк.", "Exemple : Lis le code source, Luke."), 14f, muted).apply {
		typeface = if (palette.system_font) display_font else fonts.load(selected_font)
	}
	content.addView(dropdown(fonts.names, selected_font, true) {
		selected_font = it
		preview.typeface = if (palette.system_font) display_font else fonts.load(selected_font)
		changed()
	}, LinearLayout.LayoutParams(-1, dp(44)))
	extra.render_text_options(preview)
	content.addView(preview)
	section_gap(8)
	settings_section(tr(this, "Pets", "Питомцы", "Compagnons"), nested = true)
	extra.render_pets()
	settings_section(tr(this, "Navigation and menu", "Навигация и меню", "Navigation et menu"), nested = true)
	extra.render_navigation()
	content.addView(command(tr(this, "Menu order", "Порядок пунктов меню", "Ordre des éléments du menu")) { edit_menu_order() }.align_settings_action())
	section_gap(8)
	content.addView(command(tr(this, "Menu names", "Названия пунктов меню", "Noms du menu")) { edit_menu_names() }.align_settings_action())
	section_gap(8)
	fun menu_toggle(label: String, enabled: Boolean): CheckBox = CheckBox(this).apply {
		text = label
		typeface = display_font
		textSize = 14f * typography_scale(this@render_settings, display_font)
		setTextColor(palette.primary)
		buttonTintList = ColorStateList.valueOf(palette.accent)
		minHeight = dp(44)
		isChecked = enabled
		content.addView(this, LinearLayout.LayoutParams(-1, -2))
	}
	val extra_menu_options = linkedMapOf<String, CheckBox>()
	val menu_options = linkedMapOf<org.example.rsreuwidget.campus.CampusPage, CheckBox>()
	fun menu_item(key: String, label: String) {
		extra_menu_options[key] = menu_toggle(label, org.example.rsreuwidget.campus.menu_section_enabled(this, key))
	}
	fun campus_item(page: org.example.rsreuwidget.campus.CampusPage) {
		menu_options[page] = menu_toggle(campus_label(page), org.example.rsreuwidget.campus.campus_page_enabled(this, page))
	}
	content.addView(settings_label(tr(this, "Schedule", "Расписание", "Emploi du temps")))
	menu_item("groups", tr(this, "Groups", "Группы", "Groupes"))
	menu_item("teachers", tr(this, "Teachers", "Преподаватели", "Enseignants"))
	menu_item("rooms", tr(this, "Rooms", "Аудитории", "Salles"))
	section_gap(8)
	content.addView(settings_label(tr(this, "University services", "Сервисы университета", "Services universitaires")))
	for (page in listOf(org.example.rsreuwidget.campus.CampusPage.ATTESTATION,
		org.example.rsreuwidget.campus.CampusPage.LIBRARY, org.example.rsreuwidget.campus.CampusPage.CONTACTS,
		org.example.rsreuwidget.campus.CampusPage.MAP, org.example.rsreuwidget.campus.CampusPage.QA)) campus_item(page)
	section_gap(8)
	content.addView(settings_label(tr(this, "Personal tools", "Личные инструменты", "Outils personnels")))
	menu_item("makeups", tr(this, "Make-up classes", "Отработки", "Rattrapages"))
	menu_item("tasks", tr(this, "Tasks", "Задачи", "Tâches"))
	settings_section(tr(this, "Notifications", "Уведомления", "Notifications"))
	extra.render_notifications()
	settings_section(tr(this, "Updates", "Обновления", "Mises à jour"))
	extra.render_updates()
	content.addView(command(tr(this, "Check for updates", "Проверить обновления", "Rechercher des mises à jour")) { check_for_updates(true) }.align_settings_action())

	settings_section(tr(this, "System", "Система", "Système"))
	content.addView(command(tr(this, "Diagnostics", "Диагностика", "Diagnostic")) { show_diagnostics() }.align_settings_action())
	content.addView(command(tr(this, "Cache management", "Управление кешем", "Gestion du cache")) { manage_cache() }.align_settings_action())
	val sections = collapse_settings_sections()
	for ((key, section) in sections) if (key in open_sections) section.first.performClick()
	fun commit_settings(repaint: Boolean = true) {
		if (!settings_open) return
		val old_config = settings(this)
		val old_language = interface_language(this)
		val old_font = fonts.saved()
		val old_size = text_scale(this)
		val old_palette = palette
		val old_logo = preferences(this).getBoolean("show_logo", true)
		val name = group.text.toString().trim()
		val faculty_id = if (selected_university == 0) faculties.firstOrNull { it.second.equals(faculty.text.toString().trim(), ignoreCase = true) }?.first else old_config.faculty
		val source_url = source_input.text.toString().trim()
		val valid_url = selected_university != 2 || runCatching { org.example.rsreuwidget.schedule.sources.custom.custom_url(source_url, name, monday(today())) }.isSuccess
		val new_config = if (name.isNotBlank() && faculty_id != null && valid_url) Settings(name, faculty_id, when (selected_university) { 1 -> "sheets"; 2 -> "custom"; else -> "rsreu" }, source_url) else old_config
		val menu_preferences = preferences(this).edit().putInt("interface_font", selected_font)
			.putString("interface_theme", selected_theme).putBoolean("daily_theme", daily_theme.isChecked)
		for ((page, toggle) in menu_options) menu_preferences.putBoolean("menu_${page.name.lowercase(java.util.Locale.ROOT)}", toggle.isChecked)
		for ((key, toggle) in extra_menu_options) menu_preferences.putBoolean("menu_$key", toggle.isChecked)
		menu_preferences.apply()
		extra.save()
		faculty.setDropDownBackgroundDrawable(dropdown_window_background())
		val language = listOf("en", "ru", "fr")[selected_language]
		save_settings(this, new_config, teachers.isChecked, language)
		interface_font = fonts.load(selected_font)
		apply_palette()
		if (new_config != old_config) {
			selected_date = today()
			makeups_open = false; tasks_open = false; browse_mode = null
			request_refresh(this, monday(selected_date))
		}
		render_widgets(this)
		configure_reminders(this)
		if (repaint && extra.notifications_requested() && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
			requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 200)
		if (repaint && (old_logo != preferences(this).getBoolean("show_logo", true) || old_palette != palette || old_language != language || old_font != selected_font || old_size != text_scale(this))) {
			val opened = sections.filterValues { it.second.visibility == View.VISIBLE }.keys
			val y = scroll.scrollY
			render_settings(opened)
			scroll.post { scroll.scrollTo(0, y) }
		}
	}
	changed = { commit_settings() }
	settings_commit = { commit_settings(false) }
	for (toggle in menu_options.values + extra_menu_options.values + listOf(teachers, daily_theme)) toggle.setOnCheckedChangeListener { _, _ -> changed() }
	val deferred = Runnable { if (settings_open && group.isAttachedToWindow) commit_settings(false) }
	val watcher = object : android.text.TextWatcher {
		override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
		override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
			group.removeCallbacks(deferred); group.postDelayed(deferred, 1000L)
		}
		override fun afterTextChanged(s: android.text.Editable?) {}
	}
	for (field in listOf(group, faculty, source_input)) field.addTextChangedListener(watcher)
	rule()
	content.addView(text(tr(this, "Settings are saved automatically. Only valid schedule details are applied.", "Настройки сохраняются автоматически. Для расписания применяются только корректные данные.", "Enregistrement automatique. Seules les données valides sont appliquées."), 12f, muted))
	content.addView(text("Shhdule / v${packageManager.getPackageInfo(packageName, 0).versionName}", 12f, muted))
}
