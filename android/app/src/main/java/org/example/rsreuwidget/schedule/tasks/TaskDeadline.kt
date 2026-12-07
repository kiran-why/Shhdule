package org.example.rsreuwidget.schedule

import android.content.Context
import java.time.LocalDate
import java.time.LocalTime

internal data class ClassDeadline(val date: LocalDate, val time: LocalTime, val title: String, val type: String)



internal fun next_class_deadlines(context: Context): List<ClassDeadline> =
	next_class_deadlines(today(), moscow_time()) { day -> snapshot(context, day).lessons }



internal fun next_class_deadlines(date: LocalDate, now: LocalTime, lessons_for: (LocalDate) -> List<Lesson>?): List<ClassDeadline> {
	val candidates = mutableListOf<ClassDeadline>()
	for (offset in 0L..20L) {
		val day = date.plusDays(offset)
		val lessons = lessons_for(day) ?: break
		for (lesson in lessons) {
			val start = lesson_interval(lesson)?.first ?: continue
			if ((day == date && start <= now) || lesson.title.isBlank()) continue
			candidates.add(ClassDeadline(day, start, lesson.title, lesson.type))
		}
	}
	return candidates.sortedWith(compareBy<ClassDeadline> { it.date }.thenBy { it.time })
		.distinctBy { it.title.trim().lowercase() to it.type }
}
