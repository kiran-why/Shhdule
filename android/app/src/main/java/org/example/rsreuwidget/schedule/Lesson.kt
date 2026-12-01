package org.example.rsreuwidget.schedule

internal data class Lesson(val time: String, val title: String, val type: String, val rooms: String, val teachers: String, val note: String = "", val groups: String = "")



internal data class ParsedWeek(val parity: String, val days: List<List<Lesson>>)
