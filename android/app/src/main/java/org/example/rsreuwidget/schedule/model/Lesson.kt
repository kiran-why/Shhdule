package org.example.rsreuwidget.schedule

internal data class Lesson(val time: String, val title: String, val type: String, val rooms: String, val teachers: String, val note: String = "", val groups: String = "",
	val teacher_links: List<ScheduleLink> = emptyList(), val room_links: List<ScheduleLink> = emptyList())

internal data class ScheduleLink(val id: String, val label: String)



internal data class ParsedWeek(val parity: String, val days: List<List<Lesson>>, val published_days: Int = 7, val bell_times: List<List<String>> = emptyList())
