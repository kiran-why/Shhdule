package org.example.rsreuwidget.ai

internal enum class AssistantMode { AUTO, CHAT, STUDY, RESEARCH, LOCAL;
	companion object {
		fun from_saved(value: String?): AssistantMode = entries.firstOrNull { it.name == value } ?: AUTO
	}
}

internal object RagCitations {
	private val citation = Regex("\\[L([0-9]+)\\]")
	fun used(answer: String, count: Int): List<Int> = citation.findAll(answer)
		.mapNotNull { it.groupValues[1].toIntOrNull()?.takeIf { id -> id in 1..count } }.distinct().toList()
	fun sanitize(answer: String, count: Int): String = citation.replace(answer) { match ->
		if (match.groupValues[1].toIntOrNull() in 1..count) match.value else "[?]"
	}
}
