package org.example.rsreuwidget.library

import java.util.Locale

internal object CatalogSearch {
	private fun normalize(value: String) = value.lowercase(Locale.ROOT).replace('ё', 'е')
	private val words = Regex("[\\p{L}\\p{N}]+")
	private val topic_lookup = Regex("(?:где\\s+(?:есть|описан|разобран|рассмотрен|изуча|встреча|найти|содерж)|(?:найд|найт|ищ|поищ|подбер).{0,100}(?<![\\p{L}\\p{N}_])(?:тему|тема|теме)(?![\\p{L}\\p{N}_])|в\\s+(?:каком|какой)\\s+(?:разделе|материале|документе))")
	private val catalog_marker = Regex("(?:в|по)\\s+(?:библиотек|каталог)|(?:library|catalogue|catalog)\\b")
	private val requests = Regex("(?:найд|найт|ищ|поиск|поищ|подбер|покаж|скин|пришл|нуж|да[йи]|где|хочу|откро|в какой лекци|в каком конспект|в какой методич|find|search|looking|need|show|trouv|cherch|besoin)")
	private val materials = Regex("(?:лекци|типов\\p{L}*(?=\\s*(?:$|[?!.,]|расчет|задани|по\\b|номер|№|[0-9]|котор))|типой|типик|ргр|методич|учебник|учебн.{0,5} пособ|конспект|практикум|лабораторн|lecture|textbook|course notes|handout|polycopi|cours)")
	private val private_source = Regex("(?:мо(?:ей|их|ем|ю|и|его)|наш(?:ей|их|ем|у|и))\\s+(?:лекци|методич|конспект|файл)|(?:личн|учебн).{0,5} баз|(?:загруженн|импортированн|прикрепленн).{0,5} (?:файл|документ|лекци)|my (?:notes|lecture|file)")
	private val interface_request = Regex("(?:как|how|comment)\\s+(?:импорт|загруз|добав|настро|upload|import|add)|(?:в|in) (?:настройках|settings)")
	private val institution = Regex("(?:какой|в каком|как называется|что за|which|what)\\s+(?:у меня\\s+|я учусь в\\s+|мой\\s+|моем\\s+|is my\\s+)?(?:вуз|университет|универ|university)|(?:где я учусь|в каком вузе я учусь|какой у меня вуз|какой у меня университет|какой вуз выбран|какой университет выбран|what is my university|which university is selected|quelle est mon universite)")
	private val personal_marker = Regex("(?:у меня|я учусь|мой|моем|моего|выбран|настройк|my |mon |mes )")

	fun is_request(query: String): Boolean {
		val text = normalize(query)
		return requests.containsMatchIn(text) && (materials.containsMatchIn(text) ||
			catalog_marker.containsMatchIn(text) || topic_lookup.containsMatchIn(text) && subject(text) != null) &&
			!Regex("где\\s+(?:проходит|будет)\\s+лекци|во сколько").containsMatchIn(text) &&
			!private_source.containsMatchIn(text) && !interface_request.containsMatchIn(text)
	}

	fun asks_university(query: String): Boolean {
		val text = normalize(query)
		return (institution.containsMatchIn(text) && personal_marker.containsMatchIn(text)) || text.trim().trimEnd('?') == "где я учусь"
	}

	fun references_university(query: String): Boolean = asks_university(query) ||
		Regex("(?:мой|моем|моего|наш|нашем|нашего)\\s+(?:вуз|университет|универ)|(?:выбранн).{0,5} (?:вуз|университет)|my university").containsMatchIn(normalize(query))

	private val stop = setOf("так", "тогда", "попробуй", "попробовать", "теперь", "еще", "можешь", "можно", "пожалуйста", "вообще", "есть", "разделе", "документе", "материале", "каталоге", "каталогу", "каталога", "описан", "описана", "разобрана", "разобран", "рассмотрен", "изучается", "встречается", "содержится", "мне", "меня", "по", "на", "про", "тема", "тему", "теме", "темой", "для", "из", "в", "и", "с", "о", "об", "пожалуйста", "который", "которая", "нужен", "нужна", "нужно", "номер", "номером", "какой", "каком", "какая", "есть", "содержится", "содержатся", "описано", "рассматривается", "рассмотрена", "найтись", "типой", "поиск", "поискать", "ссылку", "ссылка", "найди", "найти", "поищи", "ищи", "ищу", "покажи", "скинь", "пришли", "подбери", "дай", "где", "хочу", "открой", "открыть", "the", "for", "on", "about", "find", "search", "need", "show", "please", "me", "a", "of", "and", "de", "sur", "cours", "lecture", "lectures", "shhdule", "библиотеке", "библиотеку", "библиотеки", "библиотека", "университета", "вуза", "мой", "моего", "нашем", "нашему", "ргрту", "радик")
	private val generic = Regex("^(?:лекци|типов|типой|типик|расчет|ргр|методич|учебник|конспект|задани|лабораторн|практикум|пособи|lecture|textbook|handout)")
	private val math = Regex("математ|алгебр|геометр|интеграл|дифференциал|уравнен|вероятност|предел|парабол|эллипс|гипербол|матриц|производн|вектор|math|algebra")
	private val physics = Regex("физик|physics|physique")
	private val physics_topics = Regex("вращательн|углов.{0,5} (?:скорост|ускорен)|момент.{0,5} (?:инерци|импульс)|кинематик|динамик.{0,12} (?:движен|тел)|механик|термодинамик|электростатик|электромагнит|закон.{0,12} (?:ньютон|ома|кулон)|колебани|оптик|дифракци|интерференци|магнитн.{0,5} пол|квантов.{0,5} физик|rotational motion|angular velocity|moment of inertia|thermodynamics|electrostatics")
	private val subjects = listOf(physics to MaterialSubject.PHYSICS, math to MaterialSubject.MATHEMATICS,
		Regex("информатик|программирован|informatics|programming") to MaterialSubject.INFORMATICS,
		Regex("хими|chemistry|chimie") to MaterialSubject.CHEMISTRY)

	fun subject(query: String): MaterialSubject? {
		val text = normalize(query)
		// A named discipline wins over inferred topic vocabulary.
		if (physics.containsMatchIn(text)) return MaterialSubject.PHYSICS
		if (Regex("математ|math").containsMatchIn(text)) return MaterialSubject.MATHEMATICS
		if (subjects[2].first.containsMatchIn(text)) return MaterialSubject.INFORMATICS
		if (subjects[3].first.containsMatchIn(text)) return MaterialSubject.CHEMISTRY
		if (physics_topics.containsMatchIn(text)) return MaterialSubject.PHYSICS
		return subjects.firstOrNull { it.first.containsMatchIn(text) }?.second
	}

	fun kind(query: String): MaterialKind? = when {
		Regex("типов|типой|типик|ргр|расчетно-графич").containsMatchIn(normalize(query)) -> MaterialKind.CALCULATIONS
		Regex("лекци|конспект|lecture|cours").containsMatchIn(normalize(query)) -> MaterialKind.LECTURES
		Regex("лабораторн").containsMatchIn(normalize(query)) -> MaterialKind.LABS
		Regex("учебник|textbook").containsMatchIn(normalize(query)) -> MaterialKind.TEXTBOOKS
		Regex("методич").containsMatchIn(normalize(query)) -> MaterialKind.GUIDES
		else -> null
	}

	fun terms(query: String): List<String> = words.findAll(normalize(query)).map { it.value }
		.filter { it.length >= 3 && it !in stop && !generic.containsMatchIn(it) && !physics.containsMatchIn(it) && !it.startsWith("математ") && !it.startsWith("информатик") && !it.startsWith("хими") && !it.startsWith("physics") }
		.distinct().take(10).toList()

	private fun matches(word: String, term: String): Boolean {
		if (word == term) return true
		if (word.any(Char::isDigit) || term.any(Char::isDigit)) return false
		val short = if (word.length <= term.length) word else term
		val long = if (word.length <= term.length) term else word
		if (short.length >= 3 && long.startsWith(short) && long.removePrefix(short) in setOf("а", "у", "е", "ы", "и", "ом", "ем", "ов", "ам", "ах", "ами")) return true
		if (word.length < 4 || term.length < 4) return false
		val prefix = minOf(word.length, term.length).let { if (it <= 5) it - 1 else maxOf(4, it - 2) }
		return word.take(prefix) == term.take(prefix)
	}

	fun match_count(text: String, terms: List<String>): Int {
		val tokens = words.findAll(normalize(text)).map { it.value }.toSet()
		return terms.count { term -> tokens.any { matches(it, term) } }
	}

	fun has_topic(text: String, terms: List<String>): Boolean = terms.isNotEmpty() && match_count(text, terms) == terms.size

	// A subject/type-only request is a catalog lookup, not a PDF topic search.
	fun wants_notes(query: String): Boolean = Regex("конспект|course notes|handout").containsMatchIn(normalize(query))

	fun followup(query: String, previous: String): String {
		if (!is_request(query) || !is_request(previous) || terms(query).isNotEmpty() || terms(previous).isEmpty()) return query
		if (!Regex("попробу|поищи еще|поищи в|поищи по|try searching").containsMatchIn(normalize(query))) return query
		val current_subject = subject(query)
		val previous_subject = subject(previous)
		if (current_subject != null && previous_subject != null && current_subject != previous_subject) return query
		return query + " " + terms(previous).joinToString(" ")
	}

	fun rank(query: String, materials: List<Material>): List<Material> {
		val subject = subject(query)
		val kind = kind(query)
		val terms = terms(query)
		val number = if (kind == MaterialKind.CALCULATIONS) Regex("(?:типов\\p{L}*|типой|типик|расчет\\p{L}*|ргр)\\s*(?:расчет\\p{L}*\\s*)?(?:номер\\s*)?(?:№\\s*)?(\\d{1,2})(?!\\d)").find(normalize(query))?.groupValues?.get(1) ?: Regex("(?:^|[^0-9])(\\d{1,2})\\s+(?:типов\\p{L}*|типой|типик|ргр)").find(normalize(query))?.groupValues?.get(1) else null
		return materials.asSequence().filter { material_kind(it) != MaterialKind.CATALOGS }
			.filter { subject == null || material_category(it) == subject }
			.filter { kind == null || material_kind(it) == kind || kind == MaterialKind.GUIDES && material_kind(it) == MaterialKind.PRACTICE || wants_notes(query) && material_kind(it) == MaterialKind.TEXTBOOKS }
			.filter { number == null || Regex("(?:raschet-|расчет[ :№]+)${number}(?![0-9])", RegexOption.IGNORE_CASE).containsMatchIn(normalize(it.title + " " + it.url)) }
			.map { it to match_count(it.title, terms) }
			.sortedWith(compareByDescending<Pair<Material, Int>> { it.second }.thenByDescending {
				if (wants_notes(query) && normalize(it.first.title).contains("конспект")) 3 else if (kind == null && terms.isNotEmpty() && material_kind(it.first) in setOf(MaterialKind.LECTURES, MaterialKind.TEXTBOOKS)) 1 else 0
			}).map { it.first }.toList()
	}
}
