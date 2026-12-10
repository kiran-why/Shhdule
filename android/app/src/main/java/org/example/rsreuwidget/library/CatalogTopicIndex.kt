package org.example.rsreuwidget.library

// Bibliographic pointers, not downloaded PDF text. Verified against the official
// 2016–2019 RSREU editions. Page is the 1-based PDF page (printed page + 2).
internal data class CatalogTopic(val part: Int, val page: Int, val label: String, val keywords: String = "") {
	val url: String get() = "https://rsreu.ru/component/docman/doc_download/${17237 + part}-fizika-kratkij-kurs-lektsij-chast-$part"
	val title: String get() = "Физика. Краткий курс лекций. Часть $part"
}

internal object CatalogTopicIndex {
	private val topics = listOf(
		CatalogTopic(1, 13, "Кинематика", "механика материальная точка система отсчета"),
		CatalogTopic(1, 15, "Путь и перемещение"),
		CatalogTopic(1, 17, "Скорость"),
		CatalogTopic(1, 19, "Ускорение"),
		CatalogTopic(1, 23, "Вращательное движение и кинематика твёрдого тела", "вращение угловая скорость угловое ускорение"),
		CatalogTopic(1, 24, "Связь угловых и линейных параметров движения"),
		CatalogTopic(1, 25, "Динамика материальной точки", "сила масса импульс"),
		CatalogTopic(1, 27, "Первый закон Ньютона", "законы Ньютона инерциальные системы"),
		CatalogTopic(1, 28, "Второй закон Ньютона"),
		CatalogTopic(1, 29, "Третий закон Ньютона"),
		CatalogTopic(1, 30, "Тяготение, сила тяжести и вес"),
		CatalogTopic(1, 35, "Трение"),
		CatalogTopic(1, 38, "Момент силы"),
		CatalogTopic(1, 40, "Динамика вращательного движения"),
		CatalogTopic(1, 42, "Момент инерции"),
		CatalogTopic(1, 45, "Механическая энергия и законы сохранения"),
		CatalogTopic(1, 48, "Кинетическая энергия"),
		CatalogTopic(1, 49, "Потенциальная энергия"),
		CatalogTopic(1, 53, "Релятивистская механика", "преобразования Галилея"),
		CatalogTopic(1, 58, "Механические колебания"),
		CatalogTopic(1, 59, "Гармонические колебания"),
		CatalogTopic(1, 61, "Маятники"),
		CatalogTopic(1, 66, "Термодинамика и статистическая физика"),
		CatalogTopic(1, 70, "Идеальный газ", "уравнение состояния МКТ"),
		CatalogTopic(1, 76, "Первое начало термодинамики"),
		CatalogTopic(1, 95, "Цикл Карно", "тепловая машина"),
		CatalogTopic(1, 97, "Второе начало термодинамики", "энтропия"),
		CatalogTopic(2, 3, "Электростатика", "электростатическое поле электрический заряд"),
		CatalogTopic(2, 5, "Напряжённость электрического поля", "суперпозиция"),
		CatalogTopic(2, 6, "Теорема Гаусса"),
		CatalogTopic(2, 10, "Электростатический потенциал"),
		CatalogTopic(2, 28, "Энергия конденсатора"),
		CatalogTopic(2, 29, "Постоянный ток"),
		CatalogTopic(2, 33, "Закон Ома"),
		CatalogTopic(2, 36, "Правила Кирхгофа"),
		CatalogTopic(2, 38, "Магнитное поле"),
		CatalogTopic(2, 39, "Сила Лоренца"),
		CatalogTopic(2, 40, "Закон Ампера"),
		CatalogTopic(2, 57, "Электромагнитная индукция"),
		CatalogTopic(2, 60, "Самоиндукция"),
		CatalogTopic(2, 77, "Уравнения Максвелла"),
		CatalogTopic(3, 3, "Упругие волны"),
		CatalogTopic(3, 17, "Электромагнитные волны"),
		CatalogTopic(3, 22, "Интерференция света", "когерентность волновая оптика"),
		CatalogTopic(3, 33, "Дифракция света"),
		CatalogTopic(3, 44, "Дифракционная решётка"),
		CatalogTopic(3, 48, "Поляризация света"),
		CatalogTopic(3, 62, "Дисперсия света"),
		CatalogTopic(3, 73, "Тепловое излучение"),
		CatalogTopic(3, 81, "Формула Планка"),
		CatalogTopic(3, 84, "Фотоэффект", "фотоэлектрический эффект квантовая оптика"),
		CatalogTopic(3, 95, "Эффект Комптона"),
		CatalogTopic(4, 3, "Квантовая механика", "волны де Бройля"),
		CatalogTopic(4, 10, "Волновая функция"),
		CatalogTopic(4, 11, "Уравнение Шрёдингера"),
		CatalogTopic(4, 20, "Атомная физика", "оптическая спектроскопия"),
		CatalogTopic(4, 25, "Теория Бора"),
		CatalogTopic(4, 38, "Лазеры"),
		CatalogTopic(4, 43, "Физика твёрдого тела", "квантовые статистики"),
		CatalogTopic(4, 51, "Сверхпроводимость"),
		CatalogTopic(4, 58, "Проводимость полупроводников"),
		CatalogTopic(4, 71, "Ядерная физика", "строение атомного ядра"),
		CatalogTopic(4, 76, "Радиоактивность")
	)

	fun find(query: String): List<CatalogTopic> {
		val subject = CatalogSearch.subject(query)
		val kind = CatalogSearch.kind(query)
		if (subject != null && subject != MaterialSubject.PHYSICS) return emptyList()
		if (kind != null && kind != MaterialKind.LECTURES && kind != MaterialKind.TEXTBOOKS) return emptyList()
		val terms = CatalogSearch.terms(query)
		if (terms.isEmpty()) return emptyList()
		return topics.filter { CatalogSearch.has_topic(it.label + " " + it.keywords, terms) }
			.sortedByDescending { CatalogSearch.match_count(it.label, terms) }.distinctBy { it.part }.take(4)
	}
}
