package org.example.rsreuwidget.schedule

import java.time.LocalTime
import java.util.Locale

internal fun lesson_number(lesson: Lesson, bell_times: List<String>, university: String): Int? {
	val start = lesson_interval(lesson)?.first ?: return null
	val index = bell_times.indexOfFirst { time ->
		runCatching { LocalTime.parse(time.substringBefore('–').trim()) }.getOrNull() == start
	}
	if (index >= 0) return index + 1

	// Use the existing standard bell schedule for older caches without bell times.
	if (bell_times.isNotEmpty()) return null
	return (1..8).firstOrNull { makeup_start(university, it, emptyList()) == start }
}



internal fun numbered_lesson_time(lesson: Lesson, bell_times: List<String>, university: String): String {
	val number = lesson_number(lesson, bell_times, university) ?: return lesson.time
	return "${String.format(Locale.ROOT, "%02d", number)} / ${lesson.time}"
}
