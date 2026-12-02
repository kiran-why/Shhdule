package org.example.rsreuwidget.ui

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.EditText
import android.widget.SeekBar
import android.widget.Toast
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.*
import org.json.JSONObject

private fun MainActivity.choose_theme_color(field: EditText) {
	val (dialog, panel) = makeup_dialog(tr(this, "Choose color", "Выбрать цвет", "Choisir la couleur"))
	val initial = runCatching { android.graphics.Color.parseColor(field.text.toString().trim()) }.getOrDefault(palette.primary)
	val channels = intArrayOf(android.graphics.Color.red(initial), android.graphics.Color.green(initial), android.graphics.Color.blue(initial))
	val swatch = View(this)
	panel.addView(swatch, LinearLayout.LayoutParams(-1, dp(64)))
	val hex = text("", 14f)
	panel.addView(hex)
	fun update() {
		val color = android.graphics.Color.rgb(channels[0], channels[1], channels[2])
		swatch.setBackgroundColor(color)
		hex.text = color_hex(color)
	}
	for ((index, label) in listOf("R", "G", "B").withIndex()) {
		val caption = settings_label("$label: ${channels[index]}")
		panel.addView(caption)
		panel.addView(SeekBar(this).apply {
			max = 255
			progress = channels[index]
			progressTintList = ColorStateList.valueOf(palette.accent)
			thumbTintList = ColorStateList.valueOf(palette.accent)
			setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
				override fun onStartTrackingTouch(bar: SeekBar?) = Unit
				override fun onStopTrackingTouch(bar: SeekBar?) = Unit
				override fun onProgressChanged(bar: SeekBar?, value: Int, from_user: Boolean) {
					channels[index] = value
					caption.text = "$label: $value"
					update()
				}
			})
		})
	}
	update()
	panel.addView(command(tr(this, "Apply color", "Применить цвет", "Appliquer la couleur")) {
		field.setText(hex.text)
		dialog.dismiss()
	})
	show_makeup_dialog(dialog, panel)
}



internal fun MainActivity.open_theme_editor(selected_id: String, on_saved: (String) -> Unit) {
	val (dialog, panel) = makeup_dialog(tr(this, "Theme editor", "Конструктор тем", "Éditeur de thèmes"))
	val choices = theme_choices(this)
	val new_name = tr(this, "New theme", "Новая тема", "Nouveau thème")
	val blank = ScheduleTheme.CUSTOM.copy(label = new_name, background = 0xFF151515.toInt(), surface = 0xFF202020.toInt(),
		primary = 0xFFE6E6E6.toInt(), muted = 0xFFAAAAAA.toInt(), accent = 0xFFB5B5B5.toInt())
	var editing_id = selected_id.takeIf { it.startsWith("CUSTOM") && choices.any { choice -> choice.first == it } }
	val initial = theme_json(editing_id?.let { custom_theme(this, it) } ?: blank)
	val name = settings_input(initial.getString("name"), outlined = false)
	val preview = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)) }
	val preview_title = text("Shhdule", 18f)
	val preview_card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(8), dp(4), dp(8), dp(4)) }
	val preview_time = text("> 02 / 09:55–11:30", 12f)
	val preview_subject = text(tr(this, "Mathematics", "Математика", "Mathématiques"), 16f)
	val preview_types = row()
	val type_labels = listOf(tr(this,"Lecture","Лекция","Cours"), tr(this,"Practice","Практика","TD"), tr(this,"Lab","Лаб.","TP"))
	val type_views = type_labels.map { label -> text(label, 12f).also { cell(preview_types, it) } }
	val preview_selected = text(tr(this, "> Today", "> Сегодня", "> Aujourd’hui"), 14f)
	val preview_accent = text(tr(this, "[ Refresh ]", "[ Обновить ]", "[ Actualiser ]"), 13f)
	preview.addView(preview_title)
	preview_card.addView(preview_time)
	preview_card.addView(preview_subject)
	preview_card.addView(preview_types)
	preview.addView(preview_card)
	preview.addView(preview_selected)
	preview.addView(preview_accent)
	panel.addView(preview)
	val warning = text("", 12f, muted)
	panel.addView(warning)
	panel.addView(text(tr(this, "Tap a swatch to choose a color, or enter HEX.", "Нажми на образец цвета или введи HEX вручную.", "Touchez un échantillon ou saisissez le code HEX."), 12f, muted))
	panel.addView(settings_label(tr(this,"Name","Название","Nom")))
	panel.addView(name)
	val labels = listOf(
		tr(this,"Background","Фон","Fond"), tr(this,"Surface","Панели","Surface"), tr(this,"Text","Текст","Texte"),
		tr(this,"Muted text","Приглушённый текст","Texte atténué"), tr(this,"Border","Границы","Bordure"), tr(this,"Accent","Акцент","Accent"),
		tr(this,"Selected background","Фон выделения","Fond sélectionné"), tr(this,"Selected text","Текст выделения","Texte sélectionné"),
		tr(this,"Lecture","Лекции","Cours"), tr(this,"Practice","Практики","TD"), tr(this,"Lab","Лабораторные","TP"))
	val swatches = mutableListOf<View>()
	val fields = theme_fields.mapIndexed { index, key ->
		panel.addView(settings_label(labels[index] + " (#RRGGBB)"))
		val line = row()
		val swatch = View(this)
		swatches.add(swatch)
		line.addView(swatch, LinearLayout.LayoutParams(dp(32), dp(32)).apply { marginEnd = dp(8) })
		val field = settings_input(initial.getString(key), outlined = false)
		swatch.contentDescription = labels[index]
		swatch.isFocusable = true
		swatch.setOnClickListener { choose_theme_color(field) }
		line.addView(field, LinearLayout.LayoutParams(0, dp(44), 1f))
		panel.addView(line)
		field
	}
	fun toggle(label: String, checked: Boolean): CheckBox = CheckBox(this).apply {
		text = label
		setTextColor(palette.primary)
		buttonTintList = ColorStateList.valueOf(palette.accent)
		typeface = display_font
		isChecked = checked
		panel.addView(this)
	}
	val logo = toggle(tr(this,"Show Shhware logo","Показывать логотип Shhware","Afficher le logo Shhware"), initial.optBoolean("show_logo"))
	val system_font = toggle(tr(this,"Use system font","Использовать системный шрифт","Police système"), initial.optBoolean("system_font"))
	fun read_theme(): ScheduleTheme {
		val json = JSONObject().put("version", 2).put("name", name.text.toString()).put("show_logo", logo.isChecked).put("system_font", system_font.isChecked)
		for ((key, field) in theme_fields.zip(fields)) json.put(key, field.text.toString().trim())
		return parse_custom_theme(json)
	}
	fun update_preview() {
		for ((field, swatch) in fields.zip(swatches)) {
			val value = field.text.toString().trim()
			val color = runCatching { require(value.matches(Regex("#[0-9a-fA-F]{6}"))); android.graphics.Color.parseColor(value) }.getOrNull()
			swatch.background = GradientDrawable().apply { setColor(color ?: palette.background); setStroke(dp(1).coerceAtLeast(1), palette.muted) }
		}
		runCatching { read_theme() }.onSuccess { theme ->
			warning.text = ""
			preview.setBackgroundColor(theme.background)
			preview_title.setTextColor(theme.primary)
			preview_card.background = GradientDrawable().apply { setColor(theme.surface); setStroke(dp(1).coerceAtLeast(1), theme.border) }
			preview_time.setTextColor(theme.muted)
			preview_subject.setTextColor(theme.primary)
			for ((index, type) in listOf("LECTURE", "PRACTICE", "LAB").withIndex()) type_views[index].setTextColor(theme.lesson_color(type))
			preview_selected.setBackgroundColor(theme.selected)
			preview_selected.setTextColor(theme.on_selected)
			preview_accent.setTextColor(theme.accent)
			val font = if (theme.system_font) android.graphics.Typeface.SANS_SERIF else interface_font
			for (view in listOf(preview_title, preview_time, preview_subject, preview_selected, preview_accent) + type_views) view.typeface = font
		}.onFailure { warning.text = tr(this,"Enter a name and valid HEX colors","Введите название и корректные HEX-цвета","Saisissez un nom et des couleurs HEX valides") }
	}
	fun load_draft(theme: ScheduleTheme, id: String?) {
		editing_id = id
		val json = theme_json(theme)
		name.setText(theme.label)
		for ((key, field) in theme_fields.zip(fields)) field.setText(json.getString(key))
		logo.isChecked = theme.show_logo
		system_font.isChecked = theme.system_font
		update_preview()
	}
	val watcher = object : TextWatcher {
		override fun beforeTextChanged(value: CharSequence?, start: Int, count: Int, after: Int) = Unit
		override fun onTextChanged(value: CharSequence?, start: Int, before: Int, count: Int) = Unit
		override fun afterTextChanged(value: Editable?) { update_preview() }
	}
	(name.let { listOf(it) } + fields).forEach { it.addTextChangedListener(watcher) }
	system_font.setOnCheckedChangeListener { _, _ -> update_preview() }
	logo.setOnCheckedChangeListener { _, _ -> update_preview() }
	// Loading a base is explicit; it does not overwrite that saved theme.
	panel.addView(settings_label(tr(this,"Start from","Основа новой темы","Base du nouveau thème")))
	panel.addView(dropdown(listOf(new_name) + choices.map { it.second.label }, 0) { index ->
		if (index == 0) load_draft(blank, null)
		else load_draft(choices[index - 1].second.copy(label = new_name), null)
	})
	panel.addView(command(tr(this,"New blank theme","Новая тема с нуля","Nouveau thème vierge")) { load_draft(blank, null) })
	val saved = choices.filter { it.first.startsWith("CUSTOM") }
	if (saved.isNotEmpty()) {
		panel.addView(settings_label(tr(this,"Edit saved theme","Изменить сохранённую тему","Modifier un thème enregistré")))
		panel.addView(dropdown(listOf("—") + saved.map { it.second.label }, 0) { index ->
			if (index > 0) load_draft(saved[index - 1].second, saved[index - 1].first)
		})
	}
	panel.addView(command(tr(this,"Share theme (JSON)","Поделиться темой (JSON)","Partager le thème (JSON)")) {
		runCatching { read_theme() }.onSuccess { theme ->
			startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, theme_json(theme).toString(2)), null))
		}.onFailure { update_preview() }
	})
	panel.addView(command(tr(this,"Import theme (paste JSON)","Импорт темы (вставить JSON)","Importer un thème (coller JSON)")) {
		val (import_dialog, import_panel) = makeup_dialog("JSON")
		val input = settings_input("").apply { setSingleLine(false); minLines = 4; gravity = Gravity.TOP }
		import_panel.addView(input)
		import_panel.addView(command(tr(this,"Import","Импорт","Importer")) {
			runCatching { require(input.length() <= 8192); parse_custom_theme(JSONObject(input.text.toString())) }.onSuccess { theme ->
				load_draft(theme, null)
				import_dialog.dismiss()
			}.onFailure { input.error = "Invalid theme JSON" }
		})
		show_makeup_dialog(import_dialog, import_panel)
	})
	fun save(as_new: Boolean) {
		runCatching { save_custom_theme(this, if (as_new) null else editing_id, read_theme()) }.onSuccess { id ->
			on_saved(id)
			dialog.dismiss()
			Toast.makeText(this, tr(this,"Theme selected. Save settings to apply.","Тема выбрана. Сохрани настройки для применения.","Thème sélectionné. Enregistrez les paramètres."), Toast.LENGTH_LONG).show()
		}.onFailure { Toast.makeText(this, tr(this,"Could not save theme","Не удалось сохранить тему","Impossible d’enregistrer le thème"), Toast.LENGTH_SHORT).show() }
	}
	panel.addView(command(tr(this,"Save theme","Сохранить тему","Enregistrer le thème")) { save(false) })
	panel.addView(command(tr(this,"Save as new theme","Сохранить как новую тему","Enregistrer comme nouveau thème")) { save(true) })
	update_preview()
	show_makeup_dialog(dialog, panel)
}
