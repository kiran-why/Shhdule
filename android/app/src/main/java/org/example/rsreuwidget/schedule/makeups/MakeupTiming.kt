package org.example.rsreuwidget.schedule

import java.time.LocalDate
import java.time.LocalTime

internal fun makeup_number(slot: MakeupSlot, date: LocalDate, parity: String): Int? {
	return when (slot.pattern) {
		MakeupPattern.ONCE -> slot.number.takeIf { slot.date == date }
		MakeupPattern.WEEKLY -> slot.number.takeIf { slot.weekday == date.dayOfWeek }
		MakeupPattern.NUMERATOR -> slot.number.takeIf { parity == "NUMERATOR" && slot.weekday == date.dayOfWeek }
		MakeupPattern.DENOMINATOR -> slot.number.takeIf { parity == "DENOMINATOR" && slot.weekday == date.dayOfWeek }
		MakeupPattern.ALTERNATING -> when (parity) {
			"NUMERATOR" -> slot.number.takeIf { slot.weekday == date.dayOfWeek }
			"DENOMINATOR" -> slot.denominator_number?.takeIf { slot.denominator_weekday == date.dayOfWeek }
			else -> null
		}
	}
}



internal fun makeup_start(university: String, number: Int, bells: List<String>): LocalTime? {
	val time = if (bells.isNotEmpty()) bells.getOrNull(number - 1)?.substringBefore('–') else {
		// Standard daytime slots verified against the supplied university timetables.
		val starts = when (university) {
			"rsreu" -> listOf("08:10", "09:55", "11:40", "13:35", "15:20", "17:05", "18:50", "20:25")
			"sheets" -> listOf("08:30", "10:15", "12:30", "14:15", "16:00")
			else -> emptyList()
		}
		starts.getOrNull(number - 1)
	}
	return time?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
}
