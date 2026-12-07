package org.example.rsreuwidget.ai

internal data class AiMathSegment(
	val text: String = "",
	val latex: String? = null,
	val display: Boolean = false
)

private fun escaped_at(value: String, index: Int): Boolean {
	var slashes = 0
	var cursor = index - 1
	while (cursor >= 0 && value[cursor] == '\\') {
		slashes++
		cursor--
	}
	return slashes % 2 == 1
}

private fun find_math_end(value: String, delimiter: String, start: Int, single_dollar: Boolean): Int {
	var cursor = start
	while (cursor < value.length) {
		val found = value.indexOf(delimiter, cursor)
		if (found < 0) return -1
		if (!escaped_at(value, found) && (!single_dollar || !value.startsWith("$$", found))) return found
		cursor = found + delimiter.length
	}
	return -1
}

internal fun split_ai_math(source: String): List<AiMathSegment> {
	val segments = mutableListOf<AiMathSegment>()
	var plain_start = 0
	var cursor = 0

	while (cursor < source.length) {
		if (source.startsWith("```", cursor) && !escaped_at(source, cursor)) {
			val closing = source.indexOf("```", cursor + 3)
			if (closing < 0) break
			cursor = closing + 3
			continue
		}

		val opening: String
		val closing: String
		val display: Boolean
		val single_dollar: Boolean
		when {
			source.startsWith("\\[", cursor) && !escaped_at(source, cursor) -> {
				opening = "\\["; closing = "\\]"; display = true; single_dollar = false
			}
			source.startsWith("\\(", cursor) && !escaped_at(source, cursor) -> {
				opening = "\\("; closing = "\\)"; display = false; single_dollar = false
			}
			source.startsWith("$$", cursor) && !escaped_at(source, cursor) -> {
				opening = "$$"; closing = "$$"; display = true; single_dollar = false
			}
			source[cursor] == '$' && !escaped_at(source, cursor) -> {
				opening = "$"; closing = "$"; display = false; single_dollar = true
			}
			else -> { cursor++; continue }
		}

		val content_start = cursor + opening.length
		val end = find_math_end(source, closing, content_start, single_dollar)
		if (end <= content_start || source.substring(content_start, end).isBlank()) {
			cursor += opening.length
			continue
		}

		if (plain_start < cursor) segments.add(AiMathSegment(text = source.substring(plain_start, cursor)))
		segments.add(AiMathSegment(latex = source.substring(content_start, end).trim(), display = display))
		cursor = end + closing.length
		plain_start = cursor
	}

	if (plain_start < source.length) segments.add(AiMathSegment(text = source.substring(plain_start)))
	return segments.ifEmpty { listOf(AiMathSegment(text = source)) }
}



internal fun normalize_ratex_math(source: String): String = source
	.replace("\\dfrac", "\\frac")
	.replace("\\tfrac", "\\frac")
	.replace("\\displaystyle", "")
	.replace(Regex("""\\left\b"""), "")
	.replace(Regex("""\\right\b"""), "")
	.replace("\\operatorname{", "\\mathrm{")
	.replace("\\text{", "\\mathrm{")
	.trim()



internal fun display_math_lines(source: String): List<String> {
	val environments = listOf("aligned", "gathered", "align", "align*", "split")
	for (environment in environments) {
		val opening = "\\begin{$environment}"
		val closing = "\\end{$environment}"
		val start = source.indexOf(opening)
		if (start < 0) continue
		val body_start = start + opening.length
		val end = source.indexOf(closing, body_start).let { if (it < 0) source.length else it }
		val body = source.substring(body_start, end)
		val lines = body.split(Regex("""\\\\(?:\\[[^]]+])?"""))
			.map { normalize_ratex_math(it.replace("&", "").replace(Regex("""\\(?:notag|nonumber)\b"""), "")) }
			.filter { it.isNotBlank() }
		return lines.ifEmpty { listOf(normalize_ratex_math(source)) }
	}
	return listOf(normalize_ratex_math(source))
}
