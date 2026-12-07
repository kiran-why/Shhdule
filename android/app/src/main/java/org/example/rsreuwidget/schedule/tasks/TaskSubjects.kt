package org.example.rsreuwidget.schedule

import java.util.Locale



internal fun task_subject_key(value: String): String = value.lowercase(Locale.ROOT)
	.replace('ё', 'е').replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()



internal fun matching_task_subjects(query: String, subjects: List<String>): List<String> {
	val key = task_subject_key(query)
	if (key.isBlank()) return emptyList()
	val words = key.split(' ')
	return subjects.filter { task_subject_key(it).isNotBlank() }.distinctBy { task_subject_key(it) }
		.mapNotNull { subject ->
			val name = task_subject_key(subject)
			val score = when {
				key == name -> 0
				(" $key ").contains(" $name ") -> 1
				name.startsWith(key) -> 2
				words.any { it.length >= 3 && name.startsWith(it) } -> 3
				else -> return@mapNotNull null
			}
			subject to score
		}.sortedWith(compareBy<Pair<String, Int>> { it.second }.thenBy { it.first }).map { it.first }
}



internal fun deadlines_for_subject(candidates: List<ClassDeadline>, subject: String): List<ClassDeadline> =
	candidates.filter { task_subject_key(it.title) == task_subject_key(subject) }



internal fun complete_task_title(query: String, subject: String, aliases: List<String> = emptyList()): String {
	val words = Regex("[\\p{L}\\p{N}]+").findAll(query).toList()
	var best: IntRange? = null
	for (alias in listOf(subject) + aliases) {
		val name = task_subject_key(alias).split(' ').filter { it.isNotBlank() }
		for (start in words.indices) {
			var end = start
			while (end < words.size && end - start < name.size) {
				val typed = task_subject_key(words[end].value)
				val expected = name[end - start]
				if (typed != expected && (typed.length < 3 || !expected.startsWith(typed))) break
				val range = words[start].range.first..words[end].range.last
				if (best == null || range.last - range.first > best.last - best.first) best = range
				end++
				if (typed != expected) break
			}
		}
	}
	val range = best
	return if (range != null) query.replaceRange(range, subject)
	else if (query.isBlank()) subject else "$subject — ${query.trim()}"
}
