package org.example.rsreuwidget.schedule

import java.time.LocalDate
import java.time.format.DateTimeParseException

internal fun class_count(count: Int, language: String): String {
	val noun = if (language == "ru") {
		when {
			count % 100 in 11..14 -> "пар"
			count % 10 == 1 -> "пара"
			count % 10 in 2..4 -> "пары"
			else -> "пар"
		}
	} else if (language == "fr") "cours" else if (count == 1) "class" else "classes"
	return "$count $noun"
}



internal fun expired_cache_keys(keys: Set<String>, current_week: LocalDate): List<String> {
	val pattern = Regex("^(?:v3:[0-9]+:|v4:sheets:|v5:custom:).+:(\\d{4}-\\d{2}-\\d{2})(?::error|:empty_candidate)?$")
	return keys.filter { key ->
		val match = pattern.matchEntire(key) ?: return@filter false
		try {
			LocalDate.parse(match.groupValues[1]).isBefore(current_week)
		} catch (_: DateTimeParseException) {
			false
		}
	}
}
