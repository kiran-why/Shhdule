package org.example.rsreuwidget.themes

import android.content.Context
import android.graphics.Color
import org.example.rsreuwidget.settings.preferences
import org.json.JSONObject
import java.util.Locale

internal val theme_fields = listOf("background", "surface", "text", "muted", "border", "accent", "selected", "on_selected")



internal fun color_hex(color: Int): String = String.format(Locale.ROOT, "#%06X", color and 0xffffff)



internal fun theme_json(theme: ScheduleTheme): JSONObject {
	val values = listOf(theme.background, theme.surface, theme.primary, theme.muted, theme.border, theme.accent, theme.selected, theme.on_selected)
	val json = JSONObject().put("version", 1).put("name", theme.label)
	for ((key, value) in theme_fields.zip(values)) json.put(key, color_hex(value))
	return json
}



internal fun parse_custom_theme(json: JSONObject): ScheduleTheme {
	require(json.getInt("version") == 1)
	val name = json.getString("name").trim()
	require(name.isNotEmpty() && name.length <= 40 && name.none { it.isISOControl() })
	val colors = theme_fields.associateWith { key ->
		val value = json.getString(key)
		require(value.matches(Regex("#[0-9a-fA-F]{6}")))
		Color.parseColor(value)
	}
	val background = colors.getValue("background")
	return ScheduleTheme.CUSTOM.copy(label = name, background = background, surface = colors.getValue("surface"),
		primary = colors.getValue("text"), muted = colors.getValue("muted"), border = colors.getValue("border"),
		accent = colors.getValue("accent"), selected = colors.getValue("selected"), on_selected = colors.getValue("on_selected"),
		light_system_bars = Color.luminance(background) > 0.45f, browse_fill = colors.getValue("surface"), browse_border = colors.getValue("border"))
}



internal fun custom_theme(context: Context): ScheduleTheme = runCatching {
	parse_custom_theme(JSONObject(preferences(context).getString("custom_theme_json", "") ?: ""))
}.getOrDefault(ScheduleTheme.CUSTOM)
