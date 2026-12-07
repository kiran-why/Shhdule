package org.example.rsreuwidget.ui

private fun split_outside_parentheses(value: String, separators: String): List<String> {
	val result = mutableListOf<String>()
	var depth = 0
	var start = 0
	for ((index, char) in value.withIndex()) {
		when {
			char == '(' -> depth++
			char == ')' -> depth = (depth - 1).coerceAtLeast(0)
			depth == 0 && char in separators -> {
				result.add(value.substring(start, index).trim())
				start = index + 1
			}
		}
	}
	result.add(value.substring(start).trim())
	return result.filter { it.isNotBlank() }
}



internal fun teacher_rows(value: String): List<String> {
	val subgroup = Regex("""\s+\(\d+(?:\s*,\s*\d+)*\)$""")
	return split_outside_parentheses(value, "/\n;").flatMap { part ->
		val suffix = subgroup.find(part)?.value.orEmpty()
		val names = if (suffix.isNotEmpty()) part.removeSuffix(suffix) else part
		split_outside_parentheses(names, ",").map { it + suffix }
	}
}
