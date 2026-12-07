package org.example.rsreuwidget.schedule

import java.time.Duration
import java.time.LocalTime

internal data class ClassBreak(val start: LocalTime, val end: LocalTime, val active: Boolean, val minutes: Long)



internal fun class_break(lesson: Lesson, now: LocalTime): ClassBreak? {
	val (start, end) = lesson_interval(lesson) ?: return null
	val duration = Duration.between(start, end).toMinutes()
	if (duration < 75 || now < start || now >= end) return null
	val break_start = start.plusMinutes((duration - 5) / 2)
	val break_end = break_start.plusMinutes(5)
	if (now >= break_end) return null
	val active = now >= break_start
	val target = if (active) break_end else break_start
	return ClassBreak(break_start, break_end, active, (Duration.between(now, target).seconds + 59) / 60)
}



internal fun gap_minutes(previous: Lesson, next: Lesson): Long? {
	val end = lesson_interval(previous)?.second ?: return null
	val start = lesson_interval(next)?.first ?: return null
	return Duration.between(end, start).toMinutes().takeIf { it > 0 }
}
