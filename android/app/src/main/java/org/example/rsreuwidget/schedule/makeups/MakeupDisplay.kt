package org.example.rsreuwidget.schedule

import android.content.Context
import java.time.LocalDate
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.tr
import org.json.JSONObject

internal fun display_snapshot(context: Context, date: LocalDate): Snapshot {
	val data = snapshot(context, date).visible_classes(context)
	val config = settings(context)
	val week = preferences(context).getString(week_key(config, monday(date)), null)
	val bells = week?.let { runCatching { JSONObject(it).optJSONArray("bell_times")?.optJSONArray(date.dayOfWeek.value - 1) }.getOrNull() }
	val subjects = runCatching { read_makeups(context) }.getOrDefault(emptyList())
	val additions = mutableListOf<Lesson>()
	for (subject in subjects) for (slot in subject.slots) {
		val number = makeup_number(slot, date, data.parity) ?: continue
		val time = bells?.optString(number - 1).orEmpty().ifBlank {
			if (config.university == "rsreu") listOf("08:10–09:45", "09:55–11:30", "11:40–13:15", "13:35–15:10", "15:20–16:55", "17:05–18:40", "18:50–20:15", "20:25–21:50").getOrNull(number - 1).orEmpty() else ""
		}
		additions.add(Lesson(time.ifBlank { tr(context, "Class $number", "Пара $number", "Cours $number") }, subject.title, "MAKEUP", slot.room, slot.teacher))
	}
	if (additions.isEmpty()) return data
	return data.copy(lessons = (data.lessons.orEmpty() + additions).sortedBy { lesson_interval(it)?.first ?: java.time.LocalTime.MAX })
}
