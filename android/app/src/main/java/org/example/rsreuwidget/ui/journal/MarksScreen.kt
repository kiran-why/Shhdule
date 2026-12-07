package org.example.rsreuwidget.ui

import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.journal.MarksSnapshot
import org.example.rsreuwidget.settings.tr

internal fun MainActivity.marks_table(snapshot: MarksSnapshot) {
	val state = campus.attestation
	val semester = snapshot.semesters.getOrNull(state.marks_selected) ?: return
	val navigation = row()
	val prev = command(navigation_marker(this, false)) { if (state.marks_selected > 0) { state.marks_selected--; render_schedule() } }
	val next = command(navigation_marker(this, true)) { if (state.marks_selected < snapshot.semesters.lastIndex) { state.marks_selected++; render_schedule() } }
	prev.isEnabled = state.marks_selected > 0
	next.isEnabled = state.marks_selected < snapshot.semesters.lastIndex
	prev.alpha = if (prev.isEnabled) 1f else 0.3f
	next.alpha = if (next.isEnabled) 1f else 0.3f
	navigation.addView(prev, LinearLayout.LayoutParams(dp(42), -2))
	cell(navigation, text(semester.title, 13f).apply { gravity = Gravity.CENTER })
	navigation.addView(next, LinearLayout.LayoutParams(dp(42), -2))
	content.addView(navigation)
	fun add_row(name: String, values: List<String>, heading: Boolean = false) {
		val line = row()
		cell(line, text(name, 12f, if (heading) muted else palette.primary).apply { setPadding(0, dp(7), dp(4), dp(7)) }, 3f)
		for (value in values) cell(line, text(value, if (heading) 10f else 13f, if (heading || value == "○" || value == "—" || value == "?") muted else palette.primary).apply { gravity = Gravity.CENTER })
		content.addView(line)
		content.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)))
	}
	add_row(tr(this, "Discipline", "Дисциплина", "Discipline"), semester.columns, true)
	for (entry in semester.rows) add_row(entry.discipline, entry.grades.map { grade ->
		when { grade.pending -> "○"; grade.text.isNotBlank() -> grade.text; grade.unknown -> "?"; else -> "—" }
	})
	section_gap(8)
	content.addView(text(tr(this, "○ — no grade yet; — — not applicable; ? — unrecognized mark", "○ — оценка не выставлена; — — нет вида контроля; ? — неизвестное обозначение", "○ — note non publiée ; — — sans objet ; ? — résultat inconnu"), 12f, muted))
}
