package org.example.rsreuwidget.schedule

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

internal data class LessonProgress(val finished: Boolean, val active: Boolean, val percent: Int, val remaining: Long)

internal fun lesson_progress(lesson: Lesson, date: LocalDate, today: LocalDate, now: LocalTime): LessonProgress {
	val interval = lesson_interval(lesson)
	if (date < today) return LessonProgress(true, false, 100, 0)
	if (date > today || interval == null) return LessonProgress(false, false, 0, 0)
	val (start, end) = interval
	if (now >= end) return LessonProgress(true, false, 100, 0)
	if (now < start) return LessonProgress(false, false, 0, 0)
	val elapsed = Duration.between(start, now).seconds
	val total = Duration.between(start, end).seconds
	return LessonProgress(false, true, (elapsed * 100 / total).toInt(), (Duration.between(now, end).seconds + 59) / 60)
}
