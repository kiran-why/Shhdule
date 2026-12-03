package org.example.rsreuwidget.schedule.sources.rsreu

import org.example.rsreuwidget.schedule.ScheduleLink

import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.example.rsreuwidget.schedule.Lesson
import org.example.rsreuwidget.schedule.ParsedWeek
import org.json.JSONArray
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

private data class LessonPart(val title: String, val type: String, val room: String, val teacher: String, val subgroup: String, val groups: String,
	val teacher_links: List<ScheduleLink>, val room_links: List<ScheduleLink>)



private val weekdays = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")



private val russian = Locale.forLanguageTag("ru-RU")



internal fun find_group(document: Document, group: String): Int {
	val field = document.selectFirst("div[name=group]") ?: throw IOException("Group list not found")
	val options = JSONArray(field.attr(":options"))
	val matches = mutableListOf<Int>()

	for (index in 0 until options.length()) {
		val option = options.getJSONObject(index)
		val id = option.getInt("value")
		if (id > 0 && option.getString("label").trim().equals(group, ignoreCase = true))
			matches.add(id)
	}

	if (matches.isEmpty()) throw IOException("Group $group not found")
	if (matches.size != 1) throw IOException("Multiple groups match $group")
	return matches.single()
}



private fun normalize(text: String): String = text.replace('\u00a0', ' ').replace(Regex("\\s+"), " ").trim()



private fun schedule_links(lesson: Element, field: String): List<ScheduleLink> = lesson.select("a[href*=\"$field=\"]").mapNotNull { link ->
	val id = Regex("(?:[?&])$field=(\\d+)(?:&|$)").find(link.attr("href"))?.groupValues?.get(1) ?: return@mapNotNull null
	ScheduleLink(id, normalize(link.text()))
}.distinctBy { it.id }



private fun parse_lesson(lesson: Element, browsing: Boolean): LessonPart {
	val type = when (lesson.selectFirst(".schedule-lesson-type-badge")?.text()) {
		"Лек." -> "LECTURE"
		"Лаб." -> "LAB"
		"Упр." -> "PRACTICE"
		else -> lesson.selectFirst(".schedule-lesson-type-badge")?.text().orEmpty()
	}
	val teacher = normalize(lesson.select("a[href*=\"lecturer=\"]").eachText().joinToString(", "))
	val room = normalize(lesson.select("a[href*=\"classroom=\"]").eachText().joinToString(", "))
	val distance = if (lesson.selectFirst(".badge-distance") != null) "REMOTE" else ""
	val groups = normalize(lesson.select("a[href*=\"group=\"]").eachText().distinct().joinToString(", "))
	var raw_title = normalize(lesson.ownText()).removeSuffix("ауд.").trim { it.isWhitespace() || it == ',' }
	if (browsing) raw_title = raw_title.replace(Regex("(?:[,;]\\s*)?(?:ауд\\.|гр\\.|группы?:)\\s*$", RegexOption.IGNORE_CASE), "").trimEnd(',', ' ')
	val subgroup_pattern = Regex(""",?\s*п\.г\.\s*(\d+)\s*$""")
	val subgroup = subgroup_pattern.find(raw_title)?.groupValues?.get(1).orEmpty()
	val parts = subgroup_pattern.replace(raw_title, "").split(',').map { it.trim() }.filter { it.isNotBlank() }
	val title = parts.distinct().joinToString(", ")
	if (title.isBlank()) throw IOException("Missing subject name")
	return LessonPart(title, type, listOf(room, distance).filter { it.isNotBlank() }.joinToString(" / "), teacher, subgroup, groups, schedule_links(lesson, "lecturer"), schedule_links(lesson, "classroom"))
}



private fun combined_details(parts: List<LessonPart>, value: (LessonPart) -> String): String {
	val values = parts.filter { value(it).isNotBlank() }.groupBy(value)
	return values.entries.joinToString(" / ") { (label, items) ->
		val groups = items.map { it.subgroup }.filter { it.isNotBlank() }.distinct()
		if (values.size > 1 && groups.isNotEmpty()) "$label (${groups.joinToString(",")})" else label
	}
}



internal fun parse_schedule(document: Document, group_id: Int, faculty: Int, week: LocalDate): ParsedWeek {
	val selected_group = document.selectFirst("div[name=group]")?.attr(":value")?.toIntOrNull()
	val selected_faculty = document.selectFirst("select[name=faculty] option[selected]")?.attr("value")?.toIntOrNull()
	val selected_week = document.selectFirst("select[name=date] option[selected]")?.attr("value")
	if (selected_group != group_id || selected_faculty != faculty || selected_week != week.toString())
		throw IOException("Site returned a different group, faculty or week")
	return parse_week_table(document, week)
}



internal fun parse_week_table(document: Document, week: LocalDate, browsing: Boolean = false): ParsedWeek {
	val table = document.selectFirst("table.table-vertical-borders") ?: throw IOException("No timetable published for this week")
	val rows = table.select("tr")
	val headers = rows.firstOrNull()?.children()?.filter { it.tagName() == "th" }.orEmpty()
	if (headers.size !in 7..8 || headers.first().text() != "Время")
		throw IOException("Unexpected timetable format")
	val day_count = headers.size - 1
	val date_format = DateTimeFormatter.ofPattern("d MMMM", russian)
	for (day in 0 until day_count) {
		val header = headers[day + 1]
		val header_date = header.selectFirst("span")?.text()
		if (header.ownText() != weekdays[day] || header_date != week.plusDays(day.toLong()).format(date_format))
			throw IOException("Unexpected timetable dates")
	}
	val days = List(7) { mutableListOf<Lesson>() }
	val bells = mutableListOf<String>()

	for (row in rows.drop(1)) {
		val cells = row.children().filter { it.tagName() == "td" }
		if (cells.size != day_count + 1 || cells.any { it.hasAttr("colspan") || it.hasAttr("rowspan") })
			throw IOException("Unexpected timetable row")
		val times = cells.first().children().map { it.text() }
		if (times.size != 2 || times.any { !it.matches(Regex("\\d{2}:\\d{2}")) })
			throw IOException("Invalid class time")
		val start = LocalTime.parse(times[0])
		val end = LocalTime.parse(times[1])
		if (!end.isAfter(start)) throw IOException("Invalid class interval")
		val time = "${times[0]}–${times[1]}"
		bells.add(time)

		for (day in 0 until day_count) {
			val cell = cells[day + 1]
			if (cell.text().isBlank()) continue
			val lessons = cell.children().filter { it.tagName() == "div" }
			if (lessons.isEmpty()) throw IOException("Invalid class cell")
			val parsed = lessons.map { parse_lesson(it, browsing) }
			for ((key, parts) in parsed.groupBy { Triple(it.title, it.type, it.room.endsWith("REMOTE")) }) {
				days[day].add(Lesson(time, key.first, key.second, combined_details(parts) { it.room }, combined_details(parts) { it.teacher }, groups = combined_details(parts) { it.groups },
					teacher_links = parts.flatMap { it.teacher_links }.distinctBy { it.id }, room_links = parts.flatMap { it.room_links }.distinctBy { it.id }))
			}
		}
	}
	val week_label = document.selectFirst("select[name=date] option[selected]")?.text().orEmpty()
	val parity = when {
		"числ." in week_label -> "NUMERATOR"
		"знам." in week_label -> "DENOMINATOR"
		else -> ""
	}
	return ParsedWeek(parity, days, day_count, List(7) { if (it < day_count) bells.toList() else emptyList() })
}
