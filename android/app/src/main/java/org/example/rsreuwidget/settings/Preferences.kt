package org.example.rsreuwidget.settings

import android.content.Context
import android.content.SharedPreferences

internal val faculties = listOf(1 to "ФРТ", 2 to "ФЭ", 3 to "ФАИТУ", 4 to "ФВТ", 5 to "ИЭФ", 10 to "ОА", 11 to "ИДО")



internal data class Settings(val group: String, val faculty: Int, val university: String = "rsreu", val source_url: String = "")



internal fun preferences(context: Context): SharedPreferences = context.getSharedPreferences("schedule", Context.MODE_PRIVATE)



internal fun settings(context: Context): Settings {
	val prefs = preferences(context)
	return Settings(prefs.getString("group", "").orEmpty(), prefs.getInt("faculty", 2), prefs.getString("university", "rsreu") ?: "rsreu", prefs.getString("custom_source_url", "").orEmpty())
}



internal fun show_teachers(context: Context): Boolean = preferences(context).getBoolean("show_teachers", false)



internal fun save_settings(context: Context, config: Settings, teachers: Boolean, language: String) {
	preferences(context).edit().putString("group", config.group).putInt("faculty", config.faculty)
		.putBoolean("show_teachers", teachers).putString("language", language).putString("university", config.university).putString("custom_source_url", config.source_url).apply()
}
