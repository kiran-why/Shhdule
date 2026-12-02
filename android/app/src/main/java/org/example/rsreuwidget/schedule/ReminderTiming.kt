package org.example.rsreuwidget.schedule

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal fun makeup_due(now: LocalDateTime, start: LocalDateTime): Boolean {
	val seconds = Duration.between(now, start).seconds
	return seconds in 1..86400
}



internal fun task_due(now: LocalDateTime, date: LocalDate, done: Boolean): Boolean {
	if (done || date < now.toLocalDate() || date > now.toLocalDate().plusDays(1)) return false
	return date == now.toLocalDate() || now.toLocalTime() >= LocalTime.of(9, 0)
}
