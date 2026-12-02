package org.example.rsreuwidget.contacts

import java.util.Locale

internal enum class ContactCategory {
	PERSONAL, DEANERIES, RECTORATE, DEPARTMENTS, STUDENT_SUPPORT, LIBRARY,
	DORMITORIES, ADMISSIONS, EDUCATION, MILITARY, COLLEGE, FINANCE, PERSONNEL,
	SECURITY, ADMINISTRATION, OTHER
}



internal fun contact_category(contact: Contact): ContactCategory {
	if (contact.personal_id != null) return ContactCategory.PERSONAL
	val name = contact.name.lowercase(Locale.ROOT).replace('ё', 'е')
	val section = contact.section.lowercase(Locale.ROOT).replace('ё', 'е')
	val label = "$section $name"
	return when {
		"деканат" in label -> ContactCategory.DEANERIES
		"приемн" in label && ("комисс" in label || "абитуриент" in label) || "абитуриент" in label -> ContactCategory.ADMISSIONS
		"профком" in label || "профсоюз" in label || "студенческой молодеж" in label -> ContactCategory.STUDENT_SUPPORT
		"общежит" in label || "студенческого городка" in label -> ContactCategory.DORMITORIES
		"библиотек" in label || "читальный зал" in label || "абонемент" in label -> ContactCategory.LIBRARY
		"военный учебный центр" in section || "вуц" in label -> ContactCategory.MILITARY
		"станкостроительн" in section || "колледж" in section -> ContactCategory.COLLEGE
		"ректорат" in section || Regex("(?<![\\p{L}])(?:про)?ректор").containsMatchIn(name) || "ученый совет" in name -> ContactCategory.RECTORATE
		"кафедр" in label || "факультет" in section || name == "лаборатория" || name == "преподавательская" -> ContactCategory.DEPARTMENTS
		"бухгалтер" in label || "финанс" in label || "экономика и финансы" in label || "касса" in name -> ContactCategory.FINANCE
		"кадр" in label -> ContactCategory.PERSONNEL
		"учебн" in label || "практик" in label || "дистанционного обучения" in label || "аспирантур" in label -> ContactCategory.EDUCATION
		"безопасност" in label || "охран" in label || "воинского учета" in label || "военно-учет" in label || "пропуск" in label -> ContactCategory.SECURITY
		listOf("управлен", "отдел", "центр", "служб", "административ", "архив", "инженер", "хозяйствен", "научн", "инновац").any { it in label } -> ContactCategory.ADMINISTRATION
		else -> ContactCategory.OTHER
	}
}
