package org.example.rsreuwidget.ui

import android.graphics.Typeface
import android.view.Gravity
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.interface_locale
import org.example.rsreuwidget.settings.tr
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle



internal fun MainActivity.choose_themed_date(initial: LocalDate, on_select: (LocalDate) -> Unit) {
	val (dialog, panel) = makeup_dialog(tr(this, "Choose date", "Выберите дату", "Choisir la date"))
	var month = YearMonth.from(initial)
	val locale = interface_locale(this)
	val navigation = row()
	val heading = text("", 15f).apply { gravity = Gravity.CENTER }
	val calendar = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	fun refresh() {
		heading.text = "${month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)} ${month.year}"
		calendar.removeAllViews()
		val weekdays = row()
		for (day in DayOfWeek.values()) {
			cell(weekdays, text(day.getDisplayName(TextStyle.SHORT, locale), 12f, muted).apply { gravity = Gravity.CENTER })
		}
		calendar.addView(weekdays)
		val offset = month.atDay(1).dayOfWeek.value - 1
		for (week in 0 until (offset + month.lengthOfMonth() + 6) / 7) {
			val days = row()
			for (column in 0..6) {
				val number = week * 7 + column - offset + 1
				if (number !in 1..month.lengthOfMonth()) {
					cell(days, text(""))
					continue
				}
				val date = month.atDay(number)
				cell(days, command(number.toString(), calendar_cell = true) {
					dialog.dismiss()
					on_select(date)
				}.apply {
					if (date == initial) {
						setTextColor(palette.accent)
						setTypeface(typeface, Typeface.BOLD)
					}
					contentDescription = date.toString()
				})
			}
			calendar.addView(days)
		}
	}
	navigation.addView(command(if (pixel_icons_enabled()) "◂◂" else "<<") { month = month.minusYears(1); refresh() }, LinearLayout.LayoutParams(dp(32), -2))
	navigation.addView(command(navigation_marker(this, false)) { month = month.minusMonths(1); refresh() }, LinearLayout.LayoutParams(dp(32), -2))
	navigation.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))
	navigation.addView(command(navigation_marker(this, true)) { month = month.plusMonths(1); refresh() }, LinearLayout.LayoutParams(dp(32), -2))
	navigation.addView(command(if (pixel_icons_enabled()) "▸▸" else ">>") { month = month.plusYears(1); refresh() }, LinearLayout.LayoutParams(dp(32), -2))
	panel.addView(navigation)
	panel.addView(calendar)
	panel.addView(command(tr(this, "Cancel", "Отмена", "Annuler")) { dialog.dismiss() })
	refresh()
	show_makeup_dialog(dialog, panel)
}
