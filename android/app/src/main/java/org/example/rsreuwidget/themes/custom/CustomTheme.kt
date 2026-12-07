package org.example.rsreuwidget.themes

import android.content.Context
import android.graphics.Color
import org.example.rsreuwidget.settings.preferences
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

internal val theme_fields = listOf("background", "surface", "text", "muted", "border", "accent", "selected", "on_selected",
	"lecture", "practice", "lab")
internal val custom_icon_keys = setOf("groups", "teachers", "rooms", "attestation", "library", "contacts", "map", "qa", "makeups", "tasks", "games", "settings", "ai", "refresh", "today", "source", "add")
private const val theme_key_prefix = "custom_theme_entry_"



internal fun color_hex(color: Int): String = String.format(Locale.ROOT, "#%06X", color and 0xffffff)



internal fun theme_json(theme: ScheduleTheme, include_local_image: Boolean = false): JSONObject {
	val values = listOf(theme.background, theme.surface, theme.primary, theme.muted, theme.border, theme.accent, theme.selected, theme.on_selected,
		theme.lesson_color("LECTURE"), theme.lesson_color("PRACTICE"), theme.lesson_color("LAB"))
	val json = JSONObject().put("version", 2).put("name", theme.label).put("show_logo", theme.show_logo).put("system_font", theme.system_font)
	for ((key, value) in theme_fields.zip(values)) json.put(key, color_hex(value))
	if (include_local_image) {
		theme.background_image?.let { json.put("background_image", it) }
		json.put("custom_icons", JSONObject(theme.custom_icons))
	}
	return json
}



internal fun parse_custom_theme(json: JSONObject, include_local_image: Boolean = false): ScheduleTheme {
	val version = json.getInt("version")
	require(version in 1..2)
	val name = json.getString("name").trim()
	require(name.isNotEmpty() && name.length <= 40 && name.none { it.isISOControl() })
	val colors = (if (version == 1) theme_fields.take(8) else theme_fields).associateWith { key ->
		val value = json.getString(key)
		require(value.matches(Regex("#[0-9a-fA-F]{6}")))
		Color.parseColor(value)
	}
	val background = colors.getValue("background")
	return ScheduleTheme.CUSTOM.copy(label = name, background = background, surface = colors.getValue("surface"),
		primary = colors.getValue("text"), muted = colors.getValue("muted"), border = colors.getValue("border"),
		accent = colors.getValue("accent"), selected = colors.getValue("selected"), on_selected = colors.getValue("on_selected"),
		light_system_bars = Color.luminance(background) > 0.45f, browse_fill = colors.getValue("surface"), browse_border = colors.getValue("border"),
		lecture_color = colors["lecture"], practice_color = colors["practice"], lab_color = colors["lab"],
		show_logo = json.optBoolean("show_logo", false), system_font = json.optBoolean("system_font", false),
		background_image = if (include_local_image) json.optString("background_image").takeIf(::valid_background_id) else null,
		custom_icons = if (include_local_image) custom_icon_keys.mapNotNull { key ->
			json.optJSONObject("custom_icons")?.optString(key)?.takeIf(::valid_background_id)?.let { key to it }
		}.toMap() else emptyMap())
}



private fun theme_storage_key(id: String): String = if (id == "CUSTOM") "custom_theme_json" else theme_key_prefix + id.removePrefix("CUSTOM:")



internal fun custom_theme(context: Context, id: String = "CUSTOM"): ScheduleTheme = runCatching {
	parse_custom_theme(JSONObject(preferences(context).getString(theme_storage_key(id), "") ?: ""), include_local_image = true)
}.getOrDefault(ScheduleTheme.CUSTOM)



internal fun theme_choices(context: Context): List<Pair<String, ScheduleTheme>> {
	val prefs = preferences(context)
	val builtins = ScheduleTheme.values().filter { it.name != "CUSTOM" }.map { it.name to it }
	val ids = prefs.all.keys.filter { it.startsWith(theme_key_prefix) }.map { "CUSTOM:" + it.removePrefix(theme_key_prefix) }.toMutableList()
	if (prefs.contains("custom_theme_json") || prefs.getString("interface_theme", null) == "CUSTOM") ids.add("CUSTOM")
	return builtins + ids.map { it to custom_theme(context, it) }.sortedBy { it.second.label.lowercase(Locale.ROOT) }
}



internal fun save_custom_theme(context: Context, existing_id: String?, theme: ScheduleTheme): String {
	val id = existing_id?.takeIf { it == "CUSTOM" || it.startsWith("CUSTOM:") } ?: "CUSTOM:${UUID.randomUUID()}"
	val old = existing_id?.let { custom_theme(context, it) }
	val json = theme_json(theme, include_local_image = true)
	parse_custom_theme(json, include_local_image = true)
	check(preferences(context).edit().putString(theme_storage_key(id), json.toString()).commit())
	old?.let { (it.custom_icons.values + listOfNotNull(it.background_image)).forEach { image -> remove_unused_background(context, image) } }
	return id
}



internal fun delete_custom_theme(context: Context, id: String): Boolean {
	if (id != "CUSTOM" && !id.startsWith("CUSTOM:")) return false
	val prefs = preferences(context)
	val old = custom_theme(context, id)
	val editor = prefs.edit().remove(theme_storage_key(id))
	if (prefs.getString("interface_theme", null) == id)
		editor.putString("interface_theme", ScheduleTheme.SHHWARE.name)
	val deleted = editor.commit()
	if (deleted) (old.custom_icons.values + listOfNotNull(old.background_image)).forEach { remove_unused_background(context, it) }
	return deleted
}
