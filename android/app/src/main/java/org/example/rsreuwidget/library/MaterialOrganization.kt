package org.example.rsreuwidget.library

import java.util.Locale

internal enum class MaterialSubject {
	MATHEMATICS, PHYSICS, INFORMATICS, PROGRAMMING, APPLIED_MATHEMATICS, AUTOMATED_CONTROL, CONTROL_ENGINEERING, RADIO_CIRCUITS, RADIO_BASICS, COMPLEX_SIGNALS, DIGITAL_SIGNAL_PROCESSORS, DIGITAL_CIRCUITS, DIGITAL_SIGNAL_PROCESSING, ELECTRICAL_COMMUNICATION, RADIO, CHEMISTRY, HISTORY, PHILOSOPHY, LAW, HUMANITIES, FOREIGN_LANGUAGE, COMPUTER_ENGINEERING, INFORMATION_SECURITY, OTHER
}

internal enum class MaterialKind {
	LECTURES, CALCULATIONS, PRACTICE, LABS, GUIDES, TEXTBOOKS, OTHER, CATALOGS
}

private val author_prefix = Regex("^(?:[\\p{L}-]+\\s+[\\p{L}]\\.\\s*[\\p{L}]\\.\\s*[,.;]*\\s*)+")
private val author_name = Regex("""[\p{L}-]+\s+\p{L}\.\s*\p{L}\.""")

internal fun material_authors(material: Material): List<String> {
	val prefix = author_prefix.find(material.title.trimStart())?.value ?: return emptyList()
	return author_name.findAll(prefix).map { it.value.replace(Regex("""\s+"""), " ") }.toList()
}

private val title_tokens = Regex("[0-9]+|[^0-9]+")
private val part_marker = Regex("(?<![\\p{L}\\p{N}_])(?:часть|части|ч\\.|том|т\\.|part|volume|тема|раздел)\\s*([0-9]+)", RegexOption.IGNORE_CASE)



internal fun material_subject(material: Material): MaterialSubject = when {
	material.department.startsWith("Высшая математика") -> MaterialSubject.MATHEMATICS
	material.department.startsWith("Физика") -> MaterialSubject.PHYSICS
	material.department == "ТОР" && Regex("радиотехнические цепи|РТЦиС", RegexOption.IGNORE_CASE).containsMatchIn(material.title) -> MaterialSubject.RADIO_CIRCUITS
	material.department == "ТОР" && material.title.contains("Основы радиотехники", true) -> MaterialSubject.RADIO_BASICS
	material.department == "ТОР" && material.title.contains("Сложные сигналы", true) -> MaterialSubject.COMPLEX_SIGNALS
	material.department == "ТОР" && Regex("ЦСП|сигнальных процессор", RegexOption.IGNORE_CASE).containsMatchIn(material.title) -> MaterialSubject.DIGITAL_SIGNAL_PROCESSORS
	material.department == "ТОР" && material.title.contains("Цифровые цепи и сигналы", true) -> MaterialSubject.DIGITAL_CIRCUITS
	material.department == "ТОР" && Regex("цифровая обработка сигналов|многоскоростная обработка|адаптивная фильтрация|ЦОС|СЦОС", RegexOption.IGNORE_CASE).containsMatchIn(material.title) -> MaterialSubject.DIGITAL_SIGNAL_PROCESSING
	material.department == "ТОР" && Regex("теория электрической связи|(?<![\\p{L}\\p{N}_])ТЭС(?![\\p{L}\\p{N}_])", RegexOption.IGNORE_CASE).containsMatchIn(material.title) -> MaterialSubject.ELECTRICAL_COMMUNICATION
	material.department == "ТОР" -> MaterialSubject.RADIO
	material.department == "Информатика" || Regex("(?<![\\p{L}\\p{N}_])(?:основы |теоретические основы )?информатик[аи](?![\\p{L}\\p{N}_])|алгебра логики|системы счисления", RegexOption.IGNORE_CASE).containsMatchIn(material.title) -> MaterialSubject.INFORMATICS
	Regex("программирован|алгоритмизац|алгоритмы|структуры данных|programming", RegexOption.IGNORE_CASE).containsMatchIn(material.title) -> MaterialSubject.PROGRAMMING
	material.department == "Химия" -> MaterialSubject.CHEMISTRY
	material.department == "Иностранный язык" -> MaterialSubject.FOREIGN_LANGUAGE
	material.department == "ИФП" && material.title.contains("истори", true) -> MaterialSubject.HISTORY
	material.department == "ИФП" && material.title.contains("философ", true) -> MaterialSubject.PHILOSOPHY
	material.department == "ИФП" && Regex("право|правов", RegexOption.IGNORE_CASE).containsMatchIn(material.title) -> MaterialSubject.LAW
	material.department == "ИФП" -> MaterialSubject.HUMANITIES
	material.department == "ЭВМ" -> MaterialSubject.COMPUTER_ENGINEERING
	material.department == "ИБ" -> MaterialSubject.INFORMATION_SECURITY
	material.department == "ВПМ" -> MaterialSubject.APPLIED_MATHEMATICS
	material.department == "АСУ" -> MaterialSubject.AUTOMATED_CONTROL
	material.department == "АИТУ" -> MaterialSubject.CONTROL_ENGINEERING
	else -> MaterialSubject.OTHER
}



internal fun material_category(material: Material): MaterialSubject = when (val subject = material_subject(material)) {
	MaterialSubject.APPLIED_MATHEMATICS -> MaterialSubject.MATHEMATICS
	MaterialSubject.PROGRAMMING, MaterialSubject.COMPUTER_ENGINEERING, MaterialSubject.INFORMATION_SECURITY -> MaterialSubject.INFORMATICS
	MaterialSubject.RADIO_CIRCUITS, MaterialSubject.RADIO_BASICS, MaterialSubject.COMPLEX_SIGNALS,
	MaterialSubject.DIGITAL_SIGNAL_PROCESSORS, MaterialSubject.DIGITAL_CIRCUITS, MaterialSubject.DIGITAL_SIGNAL_PROCESSING,
	MaterialSubject.ELECTRICAL_COMMUNICATION -> MaterialSubject.RADIO
	MaterialSubject.AUTOMATED_CONTROL, MaterialSubject.CONTROL_ENGINEERING -> MaterialSubject.AUTOMATED_CONTROL
	MaterialSubject.HISTORY, MaterialSubject.PHILOSOPHY, MaterialSubject.LAW -> MaterialSubject.HUMANITIES
	else -> subject
}



internal fun material_kind(material: Material): MaterialKind {
	val title = material.title.lowercase(Locale.ROOT).replace('ё', 'е')
	return when {
		title.startsWith("каталог") -> MaterialKind.CATALOGS
		listOf("типовой расчет", "типового расчета", "типовых расчет", "расчетно-графическ", "расчетные задания", "ргр:", "расчетно графическ").any { it in title } || Regex("(?<![\\p{L}\\p{N}_])ргр(?![\\p{L}\\p{N}_])").containsMatchIn(title) -> MaterialKind.CALCULATIONS
		material.department == "Высшая математика — Студентам" && "векторная_алгебра" in title -> MaterialKind.CALCULATIONS
		listOf("график учеб", "программа дисципл", "рабочая программа", "экзаменационн", "дипломникам", "инструкция для студентов", "оценочные материалы").any { it in title } -> MaterialKind.OTHER
		"лаборатор" in title || Regex("(?<![\\p{L}\\p{N}_])лр(?![\\p{L}\\p{N}_])").containsMatchIn(title) || title.contains("комплект методических указаний") && material_subject(material) == MaterialSubject.PHYSICS -> MaterialKind.LABS
		listOf("практическ", "практикум", "задачи", "задания", "practice", "курсовой работ", "контрольной работ", "оформления отчета").any { it in title } -> MaterialKind.PRACTICE
		listOf("конспект лекций", "конспекты лекций", "курс лекций", "тексты лекций", "материалы лекций", "лекция по дисциплине", "лекции:", "лекция:", "слайды по дисциплине", "слайды ", "опорные конспекты по высшей математике", "краткий курс математики", "основы программирования цсп").any { it in title } || title.startsWith("лекция ") || title.startsWith("лекции ") || title.startsWith("lecture ") -> MaterialKind.LECTURES
		"метод" in title -> MaterialKind.GUIDES
		listOf("пособие", "учебник", "курс", "учеб.", "учебное", "общая физика").any { it in title } -> MaterialKind.TEXTBOOKS
		else -> MaterialKind.OTHER
	}
}



internal fun material_is_notes(material: Material): Boolean = material.title.contains("Опорные конспекты по высшей математике", true)



internal fun material_visible(material: Material, filter: Int): Boolean = when (filter) {
	0 -> material_kind(material) != MaterialKind.LECTURES || material_is_notes(material)
	1 -> material_kind(material) == MaterialKind.LECTURES
	else -> false
}



internal fun material_display_title(material: Material): String {
	val title = material.title.replace(Regex("\\s+"), " ").trim()
	if (material_subject(material) == MaterialSubject.MATHEMATICS) {
		val notes = Regex("опорные конспекты по высшей математике[., ]+часть\\s*([0-9]+)", RegexOption.IGNORE_CASE).find(title)
		if (notes != null) return "Опорные конспекты по высшей математике. Часть ${notes.groupValues[1]}"
		val course = Regex("краткий курс математики[., :]+(?:часть|ч\\.)\\s*([0-9]+)(?:\\s*\\(([^)]+)\\))?", RegexOption.IGNORE_CASE).find(title)
		if (course != null) {
			val topic = course.groupValues[2]
			return "Краткий курс математики. Часть ${course.groupValues[1]}" + if (topic.isNotBlank()) " ($topic)" else ""
		}
		return title.replace(author_prefix, "").replace(Regex("[. ,;]+РГРТУ,?\\s*[0-9]{4}.*$", RegexOption.IGNORE_CASE), "").trim()
	}
	return title
}



private fun material_sort_title(material: Material): String = material_display_title(material).trim()
	.replace(author_prefix, "").lowercase(Locale.ROOT).replace('ё', 'е')
	.replace(Regex("[\\s\\p{Punct}]+"), " ").trim()



private fun compare_titles(left: String, right: String): Int {
	val left_tokens = title_tokens.findAll(left).map { it.value }.toList()
	val right_tokens = title_tokens.findAll(right).map { it.value }.toList()
	for (index in 0 until minOf(left_tokens.size, right_tokens.size)) {
		val a = left_tokens[index]
		val b = right_tokens[index]
		val order = if (a[0].isDigit() && b[0].isDigit()) {
			val first = a.trimStart('0')
			val second = b.trimStart('0')
			first.length.compareTo(second.length).takeIf { it != 0 } ?: first.compareTo(second)
		} else a.compareTo(b)
		if (order != 0) return order
	}
	return left_tokens.size.compareTo(right_tokens.size)
}



private fun material_series(material: Material): String {
	val title = material_display_title(material).trim().replace(author_prefix, "")
	val part = part_marker.find(title)
	return if (part != null) title.substring(0, part.range.first).trimEnd(' ', '.', ',', ':', '–', '-')
		.lowercase(Locale.ROOT).replace('ё', 'е') else material_sort_title(material)
}



private fun material_part(material: Material): Int = part_marker.find(material_display_title(material))?.groupValues?.get(1)?.toIntOrNull() ?: 0



private val calculation_ids = listOf(1952, 15903, 15904, 15905, 19566, 15906, 18802, 3684, 3685, 3686, 3687, 17974, 8308, 8307, 2402, 6844, 19517)



private fun calculation_order(material: Material): Int {
	if (material_kind(material) != MaterialKind.CALCULATIONS) return Int.MAX_VALUE
	val id = Regex("/doc_download/([0-9]+)").find(material.url)?.groupValues?.get(1)?.toIntOrNull()
	return calculation_ids.indexOf(id).takeIf { it >= 0 } ?: Int.MAX_VALUE
}



internal fun ordered_materials(materials: List<Material>): List<Material> = materials.sortedWith { left, right ->
	calculation_order(left).compareTo(calculation_order(right)).takeIf { it != 0 } ?:
	compare_titles(material_series(left), material_series(right)).takeIf { it != 0 }
		?: material_part(left).compareTo(material_part(right)).takeIf { it != 0 }
		?: compare_titles(material_sort_title(left), material_sort_title(right)).takeIf { it != 0 }
		?: left.url.compareTo(right.url)
}
