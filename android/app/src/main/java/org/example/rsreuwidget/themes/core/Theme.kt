package org.example.rsreuwidget.themes

import android.content.Context
import android.graphics.Color
import org.example.rsreuwidget.settings.preferences

internal data class ScheduleTheme(val name: String, val label: String, val background: Int, val surface: Int,
	val primary: Int, val muted: Int, val border: Int, val selected: Int, val on_selected: Int,
	val accent: Int, val cat_height: Int, val show_logo: Boolean,
	val system_font: Boolean, val light_system_bars: Boolean, val browse_fill: Int, val browse_border: Int,
	val lecture_color: Int? = null, val practice_color: Int? = null, val lab_color: Int? = null, val background_image: String? = null, val custom_icons: Map<String, String> = emptyMap()) {
	val ordinal: Int get() = values().indexOfFirst { it.name == name }.coerceAtLeast(0)
	companion object {
		val SHHWARE = ScheduleTheme("SHHWARE", "Shhware", Color.BLACK, Color.BLACK, Color.WHITE, 0xFFA0A0A0.toInt(),
			0xFF333333.toInt(), 0xFF252525.toInt(), Color.WHITE, Color.WHITE, 64, true, false, false, Color.BLACK, Color.WHITE)
		val SOFTPAW = ScheduleTheme("SOFTPAW", "Softpaw", 0xFFFFFAFD.toInt(), Color.WHITE, 0xFF51345D.toInt(), 0xFF795B86.toInt(),
			0xFFE5CFEA.toInt(), 0xFFEEDAF8.toInt(), 0xFF51345D.toInt(), 0xFFAD5297.toInt(), 96, false, false, true,
			0xFFF7EAFB.toInt(), 0xFFBE96CE.toInt())
		val RSREU = ScheduleTheme("RSREU", "RSREU", Color.WHITE, 0xFFE5EDF3.toInt(), 0xFF142F44.toInt(), 0xFF2D4659.toInt(),
			0xFF8298A8.toInt(), 0xFFD5E5EF.toInt(), 0xFF142F44.toInt(), 0xFF005A91.toInt(), 0, false, true, true,
			0xFFE5EDF3.toInt(), 0xFF005A91.toInt())
		val CUSTOM = SHHWARE.copy(name = "CUSTOM", label = "Custom", show_logo = false)
		private fun scene(name: String, label: String, bg: Long, fg: Long, accent: Long, surface: Long) =
			SHHWARE.copy(name = name, label = label, background = bg.toInt(), surface = surface.toInt(), primary = fg.toInt(),
				muted = fg.toInt(), border = surface.toInt(), selected = surface.toInt(), on_selected = fg.toInt(),
				accent = accent.toInt(), show_logo = false, browse_fill = bg.toInt(), browse_border = accent.toInt())
		val JUNGLE = scene("JUNGLE", "Jungle", 0xFF10251B, 0xFFE2F4CF, 0xFFA8D982, 0xFF294B32)
		val AQUATIC = scene("AQUATIC", "Aquatic", 0xFF102C3B, 0xFFE1F7FF, 0xFF76DCD5, 0xFF20475C)
		val WINTER = scene("WINTER", "Winter", 0xFF172C42, 0xFFF1F9FF, 0xFFFFCE86, 0xFF32495C)
		val SPACE = scene("SPACE", "Space", 0xFF151328, 0xFFF0E5FF, 0xFFBC9BFF, 0xFF302849)
		val DESERT = scene("DESERT", "Desert", 0xFF302219, 0xFFFFEACB, 0xFFF6BD79, 0xFF59402B)
		fun values() = arrayOf(SHHWARE, SOFTPAW, RSREU, JUNGLE, AQUATIC, WINTER, SPACE, DESERT, CUSTOM)
	}
}



internal fun schedule_theme(context: Context): ScheduleTheme {
	if (preferences(context).getBoolean("daily_theme", false)) {
		val themes = theme_choices(context).map { it.second }
		return themes[Math.floorMod(java.time.LocalDate.now().toEpochDay(), themes.size.toLong()).toInt()]
	}
	val name = preferences(context).getString("interface_theme", ScheduleTheme.SHHWARE.name)
	if (name == "VIKUSYA") return ScheduleTheme.SOFTPAW
	if (name == "CUSTOM" || name?.startsWith("CUSTOM:") == true) return custom_theme(context, name)
	return ScheduleTheme.values().firstOrNull { it.name == name } ?: ScheduleTheme.SHHWARE
}



internal fun migrate_theme(context: Context) {
	val prefs = preferences(context)
	if (prefs.getString("interface_theme", null) == "VIKUSYA")
		prefs.edit().putString("interface_theme", ScheduleTheme.SOFTPAW.name).apply()
}



internal fun ScheduleTheme.lesson_color(type: String): Int = when (type) {
	"LECTURE" -> lecture_color ?: if (light_system_bars) 0xFF28733D.toInt() else 0xFF81C784.toInt()
	"PRACTICE" -> practice_color ?: if (light_system_bars) 0xFF185FA7.toInt() else 0xFF64B5F6.toInt()
	"LAB" -> lab_color ?: if (light_system_bars) 0xFF7846A1.toInt() else 0xFFCE93D8.toInt()
	else -> muted
}
