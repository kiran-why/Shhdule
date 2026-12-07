package org.example.rsreuwidget.schedule

import java.util.Locale

private val spaces = Regex("[\\s\\p{Z}]+")
private val subgroup = Regex("^(.+?)\\s+(?:группа|гр\\.|п\\.г\\.)\\s*(\\d+)$", RegexOption.IGNORE_CASE)
private val since_date = Regex("^(.+?)\\s+с\\s+(\\d{1,2}\\.\\d{1,2}(?:\\.\\d{2,4})?)$", RegexOption.IGNORE_CASE)
private val elective = Regex("^(.+?)\\s*\\(факультатив\\)$", RegexOption.IGNORE_CASE)

// Keep translations separate from cached subject names and user-entered data.
private val subject_names = listOf(
	Triple("Физика", "Physics", "Physique"),
	Triple("Математика", "Mathematics", "Mathématiques"),
	Triple("Высшая математика", "Higher mathematics", "Mathématiques supérieures"),
	Triple("Информатика", "Computer science", "Informatique"),
	Triple("Иностранный язык", "Foreign language", "Langue étrangère"),
	Triple("Иностранный язык в профессиональной сфере", "Foreign language for professional purposes", "Langue étrangère à visée professionnelle"),
	Triple("Английский язык", "English", "Anglais"),
	Triple("Русский язык", "Russian", "Russe"),
	Triple("Русский язык как иностранный", "Russian as a foreign language", "Russe langue étrangère"),
	Triple("Французский язык", "French", "Français"),
	Triple("Физическая культура и спорт", "Physical education and sports", "Éducation physique et sportive"),
	Triple("Физическая культура", "Physical education", "Éducation physique"),
	Triple("Элективные дисциплины по физической культуре и спорту", "Elective courses in physical education and sports", "Cours optionnels d’éducation physique et sportive"),
	Triple("История России", "History of Russia", "Histoire de la Russie"),
	Triple("История", "History", "Histoire"),
	Triple("Введение в профессиональную деятельность", "Introduction to professional practice", "Introduction à la pratique professionnelle"),
	Triple("Введение в профессию", "Introduction to the profession", "Introduction à la profession"),
	Triple("Введение в проектную деятельность (Обучение служением)", "Introduction to project work (Service learning)", "Introduction à la conduite de projets (Apprentissage par le service)"),
	Triple("Инженерная и компьютерная графика", "Engineering and computer graphics", "Dessin technique et infographie"),
	Triple("Инженерная графика", "Engineering graphics", "Dessin technique"),
	Triple("Начертательная геометрия", "Descriptive geometry", "Géométrie descriptive"),
	Triple("Начертательная геометрия и инженерная графика", "Descriptive geometry and engineering graphics", "Géométrie descriptive et dessin technique"),
	Triple("Основы российской государственности", "Foundations of Russian statehood", "Fondements de l’État russe"),
	Triple("Интернет-технологии", "Internet technologies", "Technologies Internet"),
	Triple("Линейная алгебра", "Linear algebra", "Algèbre linéaire"),
	Triple("Геодезия", "Geodesy", "Géodésie"),
	Triple("Государственное регулирование и техническое нормирование в строительстве с учетом международной нормативной базы проектирования", "State regulation and technical standards in construction, including international design standards", "Réglementation publique et normes techniques de construction, y compris les normes internationales de conception"),
	Triple("Деловые и межкультурные коммуникации", "Business and intercultural communication", "Communication professionnelle et interculturelle"),
	Triple("Инженерная геология", "Engineering geology", "Géologie de l’ingénieur"),
	Triple("Композиция", "Composition", "Composition"),
	Triple("Кураторский час", "Academic advisor session", "Séance de tutorat"),
	Triple("Менеджмент", "Management", "Management"),
	Triple("Микроэкономика", "Microeconomics", "Microéconomie"),
	Triple("Надежность электроэнергетических систем", "Power system reliability", "Fiabilité des réseaux électriques"),
	Triple("Несущие системы зданий и расчетные модели", "Building structural systems and computational models", "Systèmes porteurs des bâtiments et modèles de calcul"),
	Triple("Основы архитектурного проектирования", "Fundamentals of architectural design", "Bases de la conception architecturale"),
	Triple("Основы научных исследований", "Fundamentals of scientific research", "Fondements de la recherche scientifique"),
	Triple("Планирование эксперимента в машиностроении", "Experimental design in mechanical engineering", "Plans d’expériences en génie mécanique"),
	Triple("Пропорции в архитектуре", "Proportions in architecture", "Proportions en architecture"),
	Triple("Релейная защита и автоматика", "Relay protection and automation", "Protection par relais et automatismes"),
	Triple("Рисунок", "Drawing", "Dessin"),
	Triple("Самоменеджмент", "Self-management", "Gestion de soi"),
	Triple("Сетевые информационные технологии в электроэнергетике", "Network information technologies in electric power engineering", "Technologies de l’information en réseau dans le génie électrique"),
	Triple("Системы автоматизированного проектирования (САПР)", "Computer-aided design (CAD) systems", "Systèmes de conception assistée par ordinateur (CAO)"),
	Triple("Стилизация", "Stylization", "Stylisation"),
	Triple("Технологическая подготовка машиностроительного производства деталей с использованием информационных технологий", "Process planning for mechanical part manufacturing using information technologies", "Préparation des procédés de fabrication de pièces mécaniques à l’aide des technologies de l’information"),
	Triple("Технологическое обеспечение качества изделий машиностроения", "Manufacturing quality assurance in mechanical engineering", "Assurance qualité de la fabrication en génie mécanique"),
	Triple("Технология машиностроения", "Mechanical manufacturing technology", "Technologie de fabrication mécanique"),
	Triple("Философские проблемы науки и техники", "Philosophical problems of science and technology", "Questions philosophiques des sciences et des techniques"),
	Triple("Химия", "Chemistry", "Chimie"),
	Triple("Цветоведение и колористика", "Color theory and color design", "Théorie des couleurs et coloristique"),
	Triple("Цифровая грамотность", "Digital literacy", "Culture numérique"),
	Triple("Программирование", "Programming", "Programmation"),
	Triple("Основы программирования", "Fundamentals of programming", "Bases de la programmation"),
	Triple("Алгоритмы и структуры данных", "Algorithms and data structures", "Algorithmique et structures de données"),
	Triple("Объектно-ориентированное программирование", "Object-oriented programming", "Programmation orientée objet"),
	Triple("Системное программирование", "Systems programming", "Programmation système"),
	Triple("Операционные системы", "Operating systems", "Systèmes d’exploitation"),
	Triple("Архитектура ЭВМ", "Computer architecture", "Architecture des ordinateurs"),
	Triple("Архитектура вычислительных систем", "Computer systems architecture", "Architecture des systèmes informatiques"),
	Triple("Компьютерные сети", "Computer networks", "Réseaux informatiques"),
	Triple("Вычислительные сети", "Computer networks", "Réseaux informatiques"),
	Triple("Базы данных", "Databases", "Bases de données"),
	Triple("Информационная безопасность", "Information security", "Sécurité de l’information"),
	Triple("Информационные технологии", "Information technology", "Technologies de l’information"),
	Triple("Математический анализ", "Mathematical analysis", "Analyse mathématique"),
	Triple("Дискретная математика", "Discrete mathematics", "Mathématiques discrètes"),
	Triple("Теория вероятностей и математическая статистика", "Probability theory and mathematical statistics", "Théorie des probabilités et statistique mathématique"),
	Triple("Дифференциальные уравнения", "Differential equations", "Équations différentielles"),
	Triple("Аналитическая геометрия", "Analytic geometry", "Géométrie analytique"),
	Triple("Численные методы", "Numerical methods", "Méthodes numériques"),
	Triple("Философия", "Philosophy", "Philosophie"),
	Triple("Экономика", "Economics", "Économie"),
	Triple("Правоведение", "Legal studies", "Études juridiques"),
	Triple("Безопасность жизнедеятельности", "Health and safety", "Santé et sécurité"),
	Triple("Экология", "Ecology", "Écologie"),
	Triple("Электротехника", "Electrical engineering", "Électrotechnique"),
	Triple("Электроника", "Electronics", "Électronique"),
	Triple("Теоретические основы электротехники", "Electrical engineering theory", "Fondements théoriques de l’électrotechnique"),
	Triple("Метрология, стандартизация и сертификация", "Metrology, standardization and certification", "Métrologie, normalisation et certification"),
	Triple("Теоретическая механика", "Theoretical mechanics", "Mécanique théorique"),
	Triple("Сопротивление материалов", "Strength of materials", "Résistance des matériaux"),
	Triple("Материаловедение", "Materials science", "Science des matériaux"),
	Triple("Радиотехника", "Radio engineering", "Radiotechnique"),
	Triple("Цифровая схемотехника", "Digital circuit design", "Conception de circuits numériques"),
	Triple("Микропроцессорные системы", "Microprocessor systems", "Systèmes à microprocesseurs"),
	Triple("Теория автоматического управления", "Control theory", "Théorie de la commande automatique"),
	Triple("Учебная практика", "Academic internship", "Stage d’initiation"),
	Triple("Производственная практика", "Industrial internship", "Stage en entreprise")
).associateBy { subject_key(it.first) }



private fun subject_key(title: String): String = spaces.replace(title.trim(), " ").lowercase(Locale.ROOT).replace('ё', 'е')



private fun translated_subject(title: String, language: String): String? {
	val normalized = spaces.replace(title.trim(), " ")
	val direct = subject_names[subject_key(normalized)]
	if (direct != null) return if (language == "fr") direct.third else direct.second

	for ((pattern, suffix) in listOf(
		subgroup to (if (language == "fr") "groupe" else "group"),
		since_date to (if (language == "fr") "à partir du" else "from")
	)) {
		val match = pattern.matchEntire(normalized) ?: continue
		val base = translated_subject(match.groupValues[1], language) ?: continue
		return "$base $suffix ${match.groupValues[2]}"
	}

	val optional = elective.matchEntire(normalized)
	if (optional != null) {
		val base = translated_subject(optional.groupValues[1], language) ?: return null
		return "$base (${if (language == "fr") "optionnel" else "elective"})"
	}
	return null
}



internal fun translate_subject(title: String, language: String, enabled: Boolean): String {
	if (!enabled || language !in listOf("en", "fr") || title.isBlank()) return title
	translated_subject(title, language)?.let { return it }
	if ('/' !in title) return title

	// A timetable cell may contain separate subjects for different subgroups.
	val parts = title.split('/')
	val translations = parts.map { translated_subject(it, language) }
	if (translations.all { it == null }) return title
	return parts.indices.joinToString(" / ") { translations[it] ?: parts[it].trim() }
}
