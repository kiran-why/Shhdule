package org.example.rsreuwidget.ui

import android.view.Gravity
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.campus.CampusPage
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.tr

internal fun MainActivity.default_menu_names(): Map<String, String> = linkedMapOf(
	"groups" to tr(this, "Groups", "Группы", "Groupes"),
	"teachers" to tr(this, "Teachers", "Преподаватели", "Enseignants"),
	"rooms" to tr(this, "Rooms", "Аудитории", "Salles"),
	"attestation" to campus_label(CampusPage.ATTESTATION),
	"library" to campus_label(CampusPage.LIBRARY),
	"contacts" to campus_label(CampusPage.CONTACTS),
	"map" to campus_label(CampusPage.MAP),
	"qa" to campus_label(CampusPage.QA),
	"makeups" to tr(this, "Make-up classes", "Отработки", "Rattrapages"),
	"ai" to tr(this, "Assistant", "Ассистент", "Assistant"),
	"tasks" to tr(this, "Tasks", "Задачи", "Tâches"),
	"games" to campus_label(CampusPage.GAMES),
	"settings" to tr(this, "Settings", "Настройки", "Paramètres")
)



internal fun MainActivity.menu_names(): Map<String, String> {
	val store = preferences(this)
	return default_menu_names().mapValues { (key, label) ->
		val saved = store.getString("menu_name_$key", null)?.trim()
		if (key == "ai" && saved.equals("Shh AI", ignoreCase = true)) {
			store.edit().remove("menu_name_ai").apply()
			label
		} else saved?.takeIf { it.isNotEmpty() } ?: label
	}
}



internal fun MainActivity.edit_menu_names() {
	val defaults = default_menu_names()
	val names = menu_names()
	val (dialog, panel) = makeup_dialog(tr(this, "Menu names", "Названия пунктов меню", "Noms du menu"))
	panel.addView(text(tr(this, "Choose a menu item to rename it. Custom names are kept when the language changes.",
		"Выберите пункт для переименования. Свои названия сохраняются при смене языка.",
		"Choisissez un élément à renommer. Les noms personnalisés sont conservés lors du changement de langue."), 12f, muted))
	for ((key, original) in defaults) {
		val name = names.getValue(key)
		val label = if (name == original) original else "$original · $name"
		panel.addView(command(label) {
			dialog.dismiss()
			edit_menu_name(key, original)
		}.apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL }, LinearLayout.LayoutParams(-1, -2))
	}
	show_makeup_dialog(dialog, panel)
}



private fun MainActivity.edit_menu_name(key: String, original: String) {
	val (dialog, panel) = makeup_dialog(original)
	val store = preferences(this)
	val field = settings_input(store.getString("menu_name_$key", null).orEmpty()).apply {
		hint = original
		setHintTextColor(muted)
		setSelection(length())
	}
	panel.addView(field, LinearLayout.LayoutParams(-1, -2))
	panel.addView(text(tr(this, "An empty name restores the default.", "Пустое название возвращает стандартное.",
		"Un nom vide rétablit le nom par défaut."), 12f, muted))
	fun save(value: String) {
		val name = value.trim()
		val editor = store.edit()
		if (name.isEmpty() || name == original) editor.remove("menu_name_$key")
		else editor.putString("menu_name_$key", name)
		editor.apply()
		dialog.dismiss()
		edit_menu_names()
	}
	panel.addView(command(tr(this, "Save", "Сохранить", "Enregistrer")) { save(field.text.toString()) })
	panel.addView(command(tr(this, "Restore default", "Вернуть стандартное", "Rétablir le nom par défaut")) { save("") })
	show_makeup_dialog(dialog, panel)
}
