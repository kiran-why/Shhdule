package org.example.rsreuwidget.journal

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

internal data class MarkCell(val text: String, val pending: Boolean, val unknown: Boolean)
internal data class MarksRow(val discipline: String, val grades: List<MarkCell>)
internal data class MarksSemester(val title: String, val columns: List<String>, val rows: List<MarksRow>)
internal data class MarksSnapshot(val semesters: List<MarksSemester>, val selected: Int, val fetched_at: Long = System.currentTimeMillis())



private fun exam_type(cell: Element): String = cell.classNames().firstOrNull { it.startsWith("exam-type-") } ?: throw JournalFormatException()



internal fun parse_marks(document: Document): MarksSnapshot {
	if (document.selectFirst("form[name=auth_login]") != null) throw JournalLoginException()
	val root = document.selectFirst(".student-marks") ?: throw JournalFormatException()
	val titles = root.select(".slides-wrap.semesters > .slide")
	val slides = root.select(".slides-wrap.marks > .slide")
	if (titles.isEmpty() || slides.size != titles.size) throw JournalFormatException()
	val semesters = titles.map { title ->
		val number = title.classNames().firstOrNull { it.matches(Regex("semester-[0-9]+")) }?.substringAfter('-') ?: throw JournalFormatException()
		val table = slides.singleOrNull { it.hasClass("marks-$number") }?.selectFirst("table.table") ?: throw JournalFormatException()
		val header = table.select("th.field-mark")
		val types = header.map { exam_type(it) }
		if (types.isEmpty() || types.distinct().size != types.size) throw JournalFormatException()
		val rows = table.select("tr").mapNotNull { row ->
			val discipline = row.selectFirst("td.field-disc_name")?.text() ?: return@mapNotNull null
			val cells = row.select("td.field-mark").associateBy { exam_type(it) }
			if (cells.keys != types.toSet()) throw JournalFormatException()
			MarksRow(discipline, types.map { type ->
				val cell = cells.getValue(type)
				val mark = cell.selectFirst(".mark")
				val value = cell.text().trim()
				MarkCell(value, mark?.hasClass("mark-empty") == true, mark != null && !mark.hasClass("mark-empty") && value.isBlank())
			})
		}
		MarksSemester(title.text(), header.map { it.text() }, rows)
	}
	return MarksSnapshot(semesters, titles.indexOfFirst { it.hasClass("active") }.coerceAtLeast(0))
}
