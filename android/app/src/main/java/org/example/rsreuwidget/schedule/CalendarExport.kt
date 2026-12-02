package org.example.rsreuwidget.schedule

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.Instant
import java.util.UUID

private fun escape_ical(value: String): String = value.replace("\\", "\\\\").replace("\r\n", "\n").replace("\r", "\n").replace("\n", "\\n").replace(";", "\\;").replace(",", "\\,")

private fun fold_ical(line: String): String {
	val result = StringBuilder()
	var bytes = 0
	var index = 0
	while (index < line.length) {
		val code = line.codePointAt(index)
		val text = String(Character.toChars(code))
		val size = text.toByteArray(Charsets.UTF_8).size
		if (bytes + size > 75) { result.append("\r\n "); bytes = 1 }
		result.append(text)
		bytes += size
		index += Character.charCount(code)
	}
	return result.toString()
}

internal fun export_calendar(date: LocalDate, lessons: List<Lesson>): String = export_calendar(mapOf(date to lessons))

internal fun export_calendar(days: Map<LocalDate, List<Lesson>>, subject_name: (String) -> String = { it }): String {
	val format = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)
	val zone = ZoneId.of("Europe/Moscow")
	val stamp = format.format(Instant.now())
	val lines = mutableListOf("BEGIN:VCALENDAR", "VERSION:2.0", "PRODID:-//shh-schedule//Schedule//EN", "CALSCALE:GREGORIAN")
	for ((date, lessons) in days.toSortedMap()) for (lesson in lessons.distinct()) {
		val (start, end) = lesson_interval(lesson) ?: continue
		if (lesson.title.isBlank()) continue
		val identity = "$date|${lesson.time}|${lesson.title}|${lesson.type}|${lesson.rooms}|${lesson.teachers}|${lesson.groups}"
		lines.addAll(listOf("BEGIN:VEVENT", "UID:${UUID.nameUUIDFromBytes(identity.toByteArray(Charsets.UTF_8))}@shh-schedule", "DTSTAMP:$stamp",
			"DTSTART:${format.format(date.atTime(start).atZone(zone).toInstant())}", "DTEND:${format.format(date.atTime(end).atZone(zone).toInstant())}",
			"SUMMARY:${escape_ical(subject_name(lesson.title))}", "LOCATION:${escape_ical(lesson.rooms)}",
			"DESCRIPTION:${escape_ical(listOf(lesson.type, lesson.teachers, lesson.groups, lesson.note).filter { it.isNotBlank() }.joinToString("\n"))}", "END:VEVENT"))
	}
	lines.add("END:VCALENDAR")
	return lines.joinToString("\r\n", postfix = "\r\n") { fold_ical(it) }
}
