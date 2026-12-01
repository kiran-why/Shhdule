package org.example.rsreuwidget.schedule

import android.content.Context
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.example.rsreuwidget.settings.Settings
import org.example.rsreuwidget.settings.interface_locale
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.settings
import org.json.JSONArray
import org.json.JSONObject

internal fun week_key(config: Settings, week: LocalDate): String = if (config.university == "rsreu") "v3:${config.faculty}:${config.group}:$week" else "v4:sheets:${config.group}:$week"



internal fun snapshot(context: Context, date: LocalDate = today()): Snapshot {
	val config = settings(context)
	val title = "${config.group} / ${date.format(DateTimeFormatter.ofPattern("EEE, dd MMM", interface_locale(context))).uppercase(Locale.ROOT)}"
	val prefs = preferences(context)
	val key = week_key(config, monday(date))
	val error = prefs.getString("$key:error", "").orEmpty()
	val cached = prefs.getString(key, null) ?: return Snapshot(title, null, error.ifBlank { "Waiting for sync" })

	try {
		val week = JSONObject(cached)
		val day = week.getJSONArray("days").getJSONArray(date.dayOfWeek.value - 1)
		val lessons = List(day.length()) { index ->
			val item = day.getJSONObject(index)
			Lesson(item.getString("time"), item.getString("title"), item.getString("type"), item.getString("rooms"), item.getString("teachers"), item.optString("note"))
		}
		val sync = if (error.isBlank()) "SYNCED ${week.getString("updated")} MSK" else "$error / CACHE"
		val status = if (config.university == "sheets") "base schedule / check source / $sync" else sync
		return Snapshot(title, lessons, status, week.optString("parity"))
	} catch (_: Exception) {
		return Snapshot(title, null, "Invalid cache; refresh")
	}
}



internal fun prune_cache(context: Context) {
	val prefs = preferences(context)
	val date = today()
	val month = YearMonth.from(date).toString()
	if (prefs.getString("last_cache_cleanup", "") == month) return
	val editor = prefs.edit()

	for (key in expired_cache_keys(prefs.all.keys, monday(date))) {
		editor.remove(key)
	}

	for (key in listOf("week_date", "week_group", "week_faculty", "week_group_id", "week_data", "week_updated", "week_error", "cached_date", "cached_body", "cached_group", "updated", "error")) {
		editor.remove(key)
	}

	editor.putString("last_cache_cleanup", month).apply()
}



internal fun store_week(context: Context, config: Settings, week: LocalDate, group_id: Int, parsed: ParsedWeek) {
	val prefs = preferences(context)
	val key = week_key(config, week)
	val days = JSONArray()
	for (day in parsed.days) {
		val lessons = JSONArray()
		for (lesson in day) {
			lessons.put(JSONObject().put("time", lesson.time).put("title", lesson.title)
				.put("type", lesson.type).put("rooms", lesson.rooms).put("teachers", lesson.teachers).put("note", lesson.note))
		}
		days.put(lessons)
	}
	if (settings(context) != config) return
	val updated = "${today().format(DateTimeFormatter.ofPattern("dd.MM"))} ${moscow_time().format(DateTimeFormatter.ofPattern("HH:mm"))}"
	val data = JSONObject().put("group_id", group_id).put("days", days).put("parity", parsed.parity).put("updated", updated)
	prefs.edit().putString(key, data.toString()).remove("$key:error").apply()
}
