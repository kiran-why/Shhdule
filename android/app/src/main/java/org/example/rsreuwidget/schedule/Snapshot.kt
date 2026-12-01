package org.example.rsreuwidget.schedule

internal data class Snapshot(val title: String, val lessons: List<Lesson>?, val status: String, val parity: String = "")
