package org.example.rsreuwidget.ui

import android.app.AlertDialog
import android.content.Intent
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.*
import org.json.JSONObject

internal fun MainActivity.open_theme_editor() {
	val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(palette.background); setPadding(dp(16), dp(8), dp(16), dp(8)) }
	val initial = theme_json(if (preferences(this).contains("custom_theme_json")) custom_theme(this) else palette)
	val name = settings_input(initial.getString("name") + if (!preferences(this).contains("custom_theme_json")) " custom" else "")
	panel.addView(settings_label(tr(this, "Name", "Название", "Nom")))
	panel.addView(name)
	val labels = listOf(
		tr(this,"Background","Фон","Fond"), tr(this,"Surface","Панели","Surface"), tr(this,"Text","Текст","Texte"),
		tr(this,"Muted text","Приглушённый текст","Texte atténué"), tr(this,"Border","Границы","Bordure"), tr(this,"Accent","Акцент","Accent"),
		tr(this,"Selected background","Выбранный фон","Fond sélectionné"), tr(this,"Selected text","Выбранный текст","Texte sélectionné"))
	val fields = theme_fields.mapIndexed { index, key ->
		panel.addView(settings_label(labels[index] + " (#RRGGBB)"))
		settings_input(initial.getString(key)).also { panel.addView(it, LinearLayout.LayoutParams(-1, dp(44))) }
	}
	val preview = TextView(this).apply { text = "Shhdule\n08:10–09:45  Physics\n[ Today ]"; textSize = 17f; typeface = display_font; setPadding(dp(12), dp(12), dp(12), dp(12)) }
	panel.addView(preview)
	fun read_theme(): ScheduleTheme {
		val json = JSONObject().put("version", 1).put("name", name.text.toString())
		for ((key, field) in theme_fields.zip(fields)) json.put(key, field.text.toString().trim())
		return parse_custom_theme(json)
	}
	fun update_preview() {
		runCatching { read_theme() }.onSuccess { theme -> preview.setBackgroundColor(theme.background); preview.setTextColor(theme.primary) }
			.onFailure { preview.text = "Invalid color/name"; return }
		preview.text = "Shhdule\n08:10–09:45  Physics\n[ Today ]"
	}
	fun save_theme(theme: ScheduleTheme) {
		preferences(this).edit().putString("custom_theme_json", theme_json(theme).toString()).apply()
	}
	panel.addView(command(tr(this,"Preview","Предпросмотр","Aperçu")) { update_preview() })
	panel.addView(command(tr(this,"Share theme (JSON)","Поделиться темой (JSON)","Partager le thème (JSON)")) {
		runCatching { read_theme() }.onSuccess { theme ->
			startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, theme_json(theme).toString(2)), null))
		}.onFailure { Toast.makeText(this, "Invalid theme", Toast.LENGTH_SHORT).show() }
	})
	panel.addView(command(tr(this,"Import theme (paste JSON)","Импорт темы (вставить JSON)","Importer un thème (coller JSON)")) {
		val input = EditText(this).apply { minLines = 4 }
		val dialog = AlertDialog.Builder(this).setTitle("JSON").setView(input).setNegativeButton(android.R.string.cancel, null).setPositiveButton("Import", null).create()
		dialog.setOnShowListener {
			dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
				runCatching { require(input.length() <= 8192); parse_custom_theme(JSONObject(input.text.toString())) }.onSuccess { theme ->
					val json = theme_json(theme); name.setText(theme.label)
					for ((key, field) in theme_fields.zip(fields)) field.setText(json.getString(key))
					update_preview(); dialog.dismiss()
				}.onFailure { input.error = "Invalid theme JSON" }
			}
		}
		dialog.show()
	})
	update_preview()
	val dialog = AlertDialog.Builder(this).setTitle(tr(this,"Theme editor","Конструктор темы","Éditeur de thème"))
		.setView(ScrollView(this).apply { addView(panel) }).setNegativeButton(android.R.string.cancel, null).setPositiveButton(tr(this,"Save","Сохранить","Enregistrer"), null).create()
	dialog.setOnShowListener {
		dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
			runCatching { read_theme() }.onSuccess { theme ->
				save_theme(theme)
				Toast.makeText(this, tr(this,"Theme saved. Select Custom and save settings.","Тема сохранена. Выбери Custom и сохрани настройки.","Thème enregistré. Sélectionnez Custom puis enregistrez."), Toast.LENGTH_LONG).show()
				dialog.dismiss()
			}.onFailure { Toast.makeText(this,"Invalid theme: use #RRGGBB",Toast.LENGTH_SHORT).show() }
		}
	}
	dialog.show()
}
