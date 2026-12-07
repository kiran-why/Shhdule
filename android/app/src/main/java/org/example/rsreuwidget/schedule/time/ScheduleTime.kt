package org.example.rsreuwidget.schedule

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

private val university_zone = ZoneId.of("Europe/Moscow")



internal fun today(): LocalDate = LocalDate.now(university_zone)



internal fun moscow_time(): LocalTime = LocalTime.now(university_zone)



internal fun monday(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
