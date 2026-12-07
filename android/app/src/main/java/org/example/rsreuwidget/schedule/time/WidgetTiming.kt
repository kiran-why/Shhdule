package org.example.rsreuwidget.schedule

import java.time.LocalTime

internal data class WidgetSlots(val current: List<Lesson>, val next: List<Lesson>)



internal fun lesson_interval(lesson: Lesson): Pair<LocalTime, LocalTime>? {
	val parts = lesson.time.split('–')
	if (parts.size != 2) return null
	val start = runCatching { LocalTime.parse(parts[0].trim()) }.getOrNull() ?: return null
	val end = runCatching { LocalTime.parse(parts[1].trim()) }.getOrNull() ?: return null
	return if (end > start) start to end else null
}



internal fun widget_slots(lessons: List<Lesson>, now: LocalTime): WidgetSlots {
	val timed = lessons.mapNotNull { lesson -> lesson_interval(lesson)?.let { lesson to it } }
	val current = timed.filter { (_, interval) -> now >= interval.first && now < interval.second }.map { it.first }
	val next_start = timed.map { it.second.first }.filter { it > now }.minOrNull()
	val next = timed.filter { it.second.first == next_start }.map { it.first }
	return WidgetSlots(current, next)
}



internal data class WidgetProgress(val percent: Int, val end: LocalTime)



internal fun widget_progress(lessons: List<Lesson>, now: LocalTime): WidgetProgress? {
	val interval = lessons.mapNotNull(::lesson_interval)
		.filter { now >= it.first && now < it.second }.minByOrNull { it.second } ?: return null
	val duration = interval.second.toSecondOfDay() - interval.first.toSecondOfDay()
	val elapsed = now.toSecondOfDay() - interval.first.toSecondOfDay()
	return WidgetProgress(elapsed * 100 / duration, interval.second)
}
