package org.example.rsreuwidget.ai

import java.util.Locale

internal data class AppHelpSection(val title: String, val keywords: String, val body: String)

internal object AppHelpSearch {
	private val word = Regex("[\\p{L}\\p{N}]+")
	private val common = setOf("как", "что", "где", "это", "его", "ее", "там", "можно", "мне", "хочу", "нужно", "надо", "помоги", "покажи", "расскажи", "сделать", "включить", "выключить", "открыть", "поменять", "изменить", "выбрать", "настроить", "добавить", "найти", "how", "what", "where", "can", "the", "and", "for", "with", "change", "open", "add", "use", "please", "comment", "pour", "dans")
	private val app_names = setOf("shhdule", "шхдул", "шедул", "шедьюл")
	private val followup = Regex("^(а\\s+)?(это|этот|эту|его|ее|там|тогда|теперь|дальше|как\\s+это|как\\s+его|как\\s+ее|а\\s+где|and|then|it|that)(?:\\s|[?!.,]|$)", RegexOption.IGNORE_CASE)

	private fun terms(value: String): List<String> = word.findAll(value.lowercase(Locale.ROOT).replace('ё', 'е'))
		.map { it.value }.filter { it.length >= 2 && it !in common }.distinct().toList()

	private val app_context = Regex("""(?:^|[^\p{L}\p{N}])(?:в\s+(?:этом\s+)?приложении|в\s+настройках\s+приложения|в\s+меню\s+приложения|на\s+экране\s+приложения|в\s+интерфейсе\s+приложения|in\s+(?:the|this)\s+app|in\s+app\s+settings|dans\s+l.application)(?:$|[^\p{L}\p{N}])""")
	private val ui_action = Regex("""(?:^|[^\p{L}\p{N}])(?:как|где|настро\p{L}*|помен\p{L}*|измен\p{L}*|смен\p{L}*|выбра\p{L}*|включ\p{L}*|выключ\p{L}*|убра\p{L}*|скры\p{L}*|созда\p{L}*|загруз\p{L}*|импорт\p{L}*|добав\p{L}*|откры\p{L}*|найти|редактир\p{L}*|how|where|change|configure|enable|disable|upload|import|add|comment|activer|modifier)(?:$|[^\p{L}\p{N}])""")
	// Only distinctive UI phrases may imply the application without naming it.
	private val ui_feature = Regex("""(?:помен\p{L}*|измен\p{L}*|смен\p{L}*)\s+(?:визуал|шрифт|питомца)|(?:выбра\p{L}*|загруз\p{L}*|импорт\p{L}*)\s+(?:своего\s+)?(?:пета|питомца)|конструктор\s+тем|свою\s+тему|(?:свой|собственный)\s+фон|свои\s+иконки|иконки\s+(?:меню|интерфейса)|менеджер\s+версий|язык\s+приложения|режим\p{L}*\s+личности|учебн\p{L}*\s+баз\p{L}*|id\s+модели|(?:помен\p{L}*|выбра\p{L}*|смен\p{L}*)\s+тем[уы]|custom\s+background""")
	private val study_source = Regex("""(?:по\s+(?:мо(?:ей|им|ему|им?)\s+|наш(?:ей|им|ему|им?)\s+)?(?:лекци\p{L}*|методич\p{L}*|конспект\p{L}*|учебн\p{L}*\s+материал\p{L}*)|(?:в|из)\s+(?:мо(?:ей|их|ем)\s+|наш(?:ей|их|ем)\s+)?(?:лекци\p{L}*|методич\p{L}*|конспект\p{L}*|учебн\p{L}*\s+материал\p{L}*)|(?:найди|поищи|покажи)\s+(?:мне\s+)?(?:лекци\p{L}*|методич\p{L}*|учебник\p{L}*|конспект\p{L}*|выполненн\p{L}*\s+работ\p{L}*)|(?:my|our)\s+(?:lecture\p{L}*|notes|course\s+materials|assignment)|(?:dans|selon)\s+mes\s+(?:cours|notes))""")
	private val brief_followup = Regex("""^(?:а\s+)?(?:(?:как|где)\s+(?:это|его|ее|их)\s+(?:выбрать|открыть|найти|включить|выключить|изменить|добавить|удалить)|(?:а\s+)?где\s+именно|(?:что|как)\s+дальше)[?!.\s]*$""")

	fun is_product_question(query: String, previous: String = ""): Boolean {
		val normalized = normalize(query)
		if (study_source.containsMatchIn(normalized)) return false
		if (terms(normalized).any { it in app_names }) return true
		if (app_context.containsMatchIn(normalized)) return true
		if (ui_action.containsMatchIn(normalized)) {
			val feature = ui_feature.find(normalized)
			if (feature != null && normalized.substring(feature.range.last + 1).trim().all { it in "?!." }) return true
		}
		return brief_followup.matches(normalized) && previous.isNotBlank() && is_product_question(previous)
	}

	fun is_study_question(query: String): Boolean = study_source.containsMatchIn(normalize(query))

	private fun normalize(query: String): String = query.trim().lowercase(Locale.ROOT).replace('ё', 'е')

	fun parse(markdown: String): List<AppHelpSection> = markdown.split(Regex("(?m)^## ")).drop(1).mapNotNull { section ->
		val lines = section.trim().lines()
		val title = lines.firstOrNull().orEmpty()
		val keywords = lines.getOrNull(1)?.takeIf { it.startsWith("@keywords ") }?.removePrefix("@keywords ") ?: return@mapNotNull null
		val body = lines.drop(2).joinToString("\n").trim()
		if (title.isBlank() || body.isBlank()) null else AppHelpSection(title, keywords, body)
	}

	private fun weight(query: String, candidate: String): Int = when {
		query == candidate -> 3
		query.length >= 4 && candidate.length >= 4 && query.take(minOf(5, query.length, candidate.length)) == candidate.take(minOf(5, query.length, candidate.length)) -> 1
		else -> 0
	}

	fun search(sections: List<AppHelpSection>, query: String, previous: String = "", limit: Int = 4): List<AppHelpSection> {
		val current = terms(query).take(40)
		val context = if (followup.containsMatchIn(query.trim()) || current.isEmpty()) terms(previous).take(40) else emptyList()
		val explicit = current.any { it in app_names }
		val keys = current.filterNot { it in app_names }
		val ranked = sections.map { section ->
			val title = terms(section.title)
			val aliases = terms(section.keywords)
			fun score(values: List<String>): Int = values.sumOf { term ->
				maxOf((title.maxOfOrNull { weight(term, it) } ?: 0) * 3, (aliases.maxOfOrNull { weight(term, it) } ?: 0) * 2)
			}
			section to (score(keys) * 2 + score(context))
		}.filter { it.second >= 6 }.sortedByDescending { it.second }
		if (ranked.isEmpty()) return if (explicit) sections.take(1) else emptyList()
		return ranked.take(limit).map { it.first }
	}
}
