package org.example.rsreuwidget.ai

internal data class AgentNote(val id: String, val trigger: String, val content: String, val subject: Boolean)

internal object AgentNoteMatch {
	// A conservative exact-word match avoids applying a note because of a vague resemblance.
	fun matches(trigger: String, query: String): Boolean {
		val keys = RagText.terms(trigger)
		val words = RagText.terms(query).toSet()
		return keys.isNotEmpty() && keys.all { it in words }
	}

	fun select(notes: List<AgentNote>, query: String, study: Boolean, memory_enabled: Boolean): List<AgentNote> =
		notes.filter { (if (it.subject) study else memory_enabled) && matches(it.trigger, query) }.take(4)

	fun likely_secret(content: String): Boolean = Regex("(?:(?<![\\p{L}\\p{N}_])(?:password|passwd|пароль|api[_ -]?key|секретный ключ|token|токен)\\s*[:=]|\\bbearer\\s+\\S+|\\bsk-[a-z0-9_-]{12,}|-----begin [a-z ]*private key-----)").containsMatchIn(content.lowercase(java.util.Locale.ROOT))
}
