package org.example.rsreuwidget.journal

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

internal data class AttestationRow(val discipline: String, val grades: List<Int?>)
internal data class AttestationSemester(val title: String, val months: List<String>, val rows: List<AttestationRow>)
internal data class AttestationSnapshot(val semesters: List<AttestationSemester>, val selected: Int, val partial: Boolean, val fetched_at: Long = System.currentTimeMillis())

internal class JournalFormatException : Exception()
internal class JournalLoginException : Exception()
internal class JournalAccessException : Exception()



internal fun is_journal_login_page(document: Document): Boolean =
	document.selectFirst("form[name=auth_login], form[action*=login], input[name=password][type=password]") != null



private fun parse_table(table: Element, title: String): AttestationSemester {
	val header = table.select("tr").firstOrNull { it.selectFirst("th.field-disciplineTitle") != null } ?: throw JournalFormatException()
	val months = header.children().filter { it.tagName() == "th" }.drop(1).map { it.text().trim() }
	if (months.isEmpty() || months.any { it.isBlank() } || months.distinct().size != months.size)
		throw JournalFormatException()

	val rows = table.select("tr").mapNotNull { row ->
		val cells = row.children().filter { it.tagName() == "td" }
		val discipline = cells.firstOrNull()?.takeIf { it.hasClass("field-disciplineTitle") }?.text()?.trim() ?: return@mapNotNull null
		if (discipline.isEmpty() || cells.size != months.size + 1)
			throw JournalFormatException()
		val grades = cells.drop(1).map { cell ->
			val value = cell.text().trim()
			if (value.isBlank()) null else value.toIntOrNull()?.takeIf { it in 0..2 } ?: throw JournalFormatException()
		}
		AttestationRow(discipline, grades)
	}
	return AttestationSemester(title, months, rows)
}



internal fun parse_attestation(document: Document): AttestationSnapshot {
	if (is_journal_login_page(document)) throw JournalLoginException()
	val root = document.selectFirst(".student-attestation") ?: throw JournalFormatException()
	val titles = root.select(".slides-wrap.semesters > .slide")
	val slides = root.select(".slides-wrap.marks > .slide")
	val active = titles.indexOfFirst { it.hasClass("active") }
	if (titles.isEmpty() || slides.isEmpty() || active < 0 || titles[active].text().isBlank())
		throw JournalFormatException()

	// The observed class suffixes differ; never join semesters by numeric suffix.
	val visible = slides.indexOfFirst { it.attr("style").contains(Regex("margin-left\\s*:\\s*0(?:%|px)?(?:\\s*;|\\s*$)")) }
	if (titles.size == slides.size && (visible == active || (visible < 0 && active == 0))) {
		val semesters = mutableListOf<AttestationSemester>()
		var selected = -1
		for (index in titles.indices) {
			val title = titles[index].text().trim()
			val table = slides[index].selectFirst("table.table")
			val semester = if (title.isBlank() || table == null) null else try {
				parse_table(table, title)
			} catch (error: JournalFormatException) {
				if (index == active) throw error
				null
			}
			if (semester == null) {
				if (index == active) throw JournalFormatException()
				continue
			}
			if (index == active) selected = semesters.size
			semesters.add(semester)
		}
		if (selected < 0) throw JournalFormatException()
		return AttestationSnapshot(semesters, selected, semesters.size != titles.size)
	}

	// If the portal supplies only the current table, avoid guessing other mappings.
	val current = if (slides.size == 1) slides[0] else slides.getOrNull(visible) ?: throw JournalFormatException()
	val table = current.selectFirst("table.table") ?: throw JournalFormatException()
	return AttestationSnapshot(listOf(parse_table(table, titles[active].text().trim())), 0, titles.size > 1)
}
