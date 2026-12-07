package org.example.rsreuwidget.ai

import java.util.Locale

internal object RagText {
	private val words = Regex("[\\p{L}\\p{N}]+")
	private val stop = setOf("как", "что", "это", "для", "или", "мне", "найди", "покажи", "где", "про", "the", "and", "for", "what", "how")

	fun terms(query: String): List<String> = words.findAll(query.lowercase(Locale.ROOT))
		.map { it.value }.filter { (it.length in 2..64 || it.length == 1 && it[0].isDigit()) && it !in stop }.distinct().take(24).toList()

	fun match(query: String, require_all: Boolean = false): String = terms(query).joinToString(if (require_all) " AND " else " OR ") { if (it.length >= 5 && it.all(Char::isLetter)) "\"${it.dropLast(1)}*\"" else "\"$it\"" }

	fun chunks(text: String): List<String> {
		val result = mutableListOf<String>()
		var start = 0
		while (start < text.length) {
			val limit = minOf(start + 1800, text.length)
			val end = if (limit == text.length) limit else text.lastIndexOf('\n', limit - 1)
				.takeIf { it > start + 900 } ?: text.lastIndexOf(' ', limit - 1).takeIf { it > start + 900 } ?: limit
			text.substring(start, end).trim().takeIf { it.isNotBlank() }?.let(result::add)
			if (end == text.length) break
			start = maxOf(start + 1, end - 180)
		}
		return result
	}

	fun score(query: String, name: String, body: String, subject: String = ""): Int {
		val title = name.lowercase(Locale.ROOT)
		val text = body.lowercase(Locale.ROOT)
		val subject_text = subject.lowercase(Locale.ROOT)
		val title_words = words.findAll(title).map { it.value }.toSet()
		val body_words = words.findAll(text).map { it.value }.toSet()
		val subject_words = words.findAll(subject_text).map { it.value }.toSet()
		val query_terms = terms(query)
		fun weight(term: String, tokens: Set<String>, exact: Int, partial: Int): Int {
			if (term in tokens) return exact
			if (term.length < 5 || !term.all(Char::isLetter)) return 0
			return if (tokens.any { it.startsWith(term.dropLast(1)) }) partial else 0
		}
		var coverage = 0
		val relevance = query_terms.sumOf { term ->
			val score = weight(term, title_words, 8, 4) + weight(term, subject_words, 6, 3) + weight(term, body_words, 3, 1)
			if (score > 0) coverage++
			score
		}
		return relevance + coverage * 4 + if (query_terms.size > 1 && coverage == query_terms.size) 12 else 0
	}
}
