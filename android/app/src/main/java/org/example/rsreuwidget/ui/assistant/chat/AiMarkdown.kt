package org.example.rsreuwidget.ui

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan

private val emphasis = Regex("\\*\\*([^*\\n]+)\\*\\*|(?<!\\*)\\*([^*\\n]+)\\*(?!\\*)")

internal fun append_ai_markdown(target: SpannableStringBuilder, source: String) {
	if (source.contains("```")) { target.append(source); return }
	var cursor = 0
	for (match in emphasis.findAll(source)) {
		target.append(source.substring(cursor, match.range.first))
		val start = target.length
		val bold = match.groups[1] != null
		target.append(match.groups[if (bold) 1 else 2]!!.value)
		target.setSpan(StyleSpan(if (bold) Typeface.BOLD else Typeface.ITALIC), start, target.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
		cursor = match.range.last + 1
	}
	target.append(source.substring(cursor))
}
