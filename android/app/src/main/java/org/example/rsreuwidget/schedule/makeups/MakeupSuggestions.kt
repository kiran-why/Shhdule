package org.example.rsreuwidget.schedule

import android.content.Context
import org.example.rsreuwidget.schedule.sources.rsreu.browse_cache
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.settings
import org.json.JSONObject
import java.time.LocalDate

internal fun cached_makeup_lessons(context: Context, include_browse: Boolean = true): List<Lesson> {
	val config = settings(context)
	val prefix = week_key(config, monday(today())).substringBeforeLast(':') + ":"
	val weeks = preferences(context).all.filter { (key, value) ->
		value is String && key.startsWith(prefix) &&
			runCatching { LocalDate.parse(key.removePrefix(prefix)) }.isSuccess
	}.values.toMutableList()
	if (include_browse && config.university == "rsreu") weeks.addAll(browse_cache(context).all.values)
	val lessons = mutableListOf<Lesson>()

	for (week in weeks) {
		val days = runCatching { JSONObject(week as String).getJSONArray("days") }.getOrNull() ?: continue
		for (day_index in 0 until days.length()) {
			val day = days.optJSONArray(day_index) ?: continue
			for (index in 0 until day.length()) {
				val item = day.optJSONObject(index) ?: continue
				lessons.add(Lesson(item.optString("time"), item.optString("title"), item.optString("type"),
					item.optString("rooms"), item.optString("teachers"),
					teacher_links = runCatching { read_links(item, "teacher_links") }.getOrDefault(emptyList()),
					room_links = runCatching { read_links(item, "room_links") }.getOrDefault(emptyList())))
			}
		}
	}
	return lessons
}
