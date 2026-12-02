package org.example.rsreuwidget.settings

import android.content.Context
import org.example.rsreuwidget.schedule.translate_subject
import java.util.Locale

internal fun interface_language(context: Context): String = preferences(context).getString("language", "en") ?: "en"



internal fun interface_locale(context: Context): Locale = when (interface_language(context)) {
	"ru" -> Locale.forLanguageTag("ru-RU")
	"fr" -> Locale.FRENCH
	else -> Locale.ENGLISH
}



internal fun tr(context: Context, english: String, russian: String, french: String = english): String = when (interface_language(context)) {
	"ru" -> russian
	"fr" -> french
	else -> english
}



internal fun display_type(context: Context, type: String): String = when (type) {
	"MAKEUP" -> tr(context, "Make-up", "Отработка", "Rattrapage")
	"LECTURE" -> tr(context, "Lecture", "Лекция", "Cours magistral")
	"LAB" -> tr(context, "Lab", "Лабораторная", "TP")
	"PRACTICE" -> tr(context, "Practice", "Практика", "TD")
	else -> type
}



internal fun display_parity(context: Context, parity: String): String = when (parity) {
	"NUMERATOR" -> tr(context, "Numerator", "Числитель", "Semaine numérateur")
	"DENOMINATOR" -> tr(context, "Denominator", "Знаменатель", "Semaine dénominateur")
	else -> parity
}



internal fun display_status(context: Context, status: String): String {
	var result = status.lowercase(Locale.ROOT)
	if (interface_language(context) == "ru") {
		for ((from, to) in listOf("base schedule" to "базовое расписание", "check source" to "проверьте источник", "google sheets did not return an xlsx workbook" to "google sheets не вернул xlsx", "group not found in workbook" to "группа не найдена в таблице", "waiting for sync" to "ожидание синхронизации", "synced" to "обновлено", "invalid cache; refresh" to "ошибка кеша; обновите", "dns error" to "ошибка dns", "connection timeout" to "тайм-аут соединения", "network error" to "ошибка сети", "empty schedule; awaiting confirmation" to "пустое расписание; ожидание подтверждения", "parse error" to "ошибка разбора", "cache" to "кеш", "msk" to "мск", "no timetable published for this week" to "расписание на неделю не опубликовано", "week not listed in workbook" to "неделя отсутствует в таблице"))
			result = result.replace(from, to)
	}
	if (interface_language(context) == "fr") {
		for ((from, to) in listOf("base schedule" to "emploi du temps de base", "check source" to "vérifiez la source", "waiting for sync" to "en attente de synchronisation", "synced" to "actualisé", "invalid cache; refresh" to "cache invalide ; actualisez", "dns error" to "erreur DNS", "connection timeout" to "délai de connexion dépassé", "network error" to "erreur réseau", "empty schedule; awaiting confirmation" to "emploi du temps vide ; confirmation en attente", "parse error" to "erreur de lecture", "no timetable published for this week" to "aucun emploi du temps publié cette semaine", "week not listed in workbook" to "semaine absente du classeur"))
			result = result.replace(from, to)
	}
	return result.replaceFirstChar { it.titlecase(interface_locale(context)) }
}



internal fun display_subject(context: Context, title: String): String =
	translate_subject(title, interface_language(context), preferences(context).getBoolean("translate_subjects", false))



internal fun schedule_retry_hint(context: Context): String = tr(context,
	"Check your internet connection, try disabling VPN, and refresh. The service may also be unavailable.",
	"Проверьте интернет-соединение, попробуйте отключить VPN и обновить. Возможно, сервер временно недоступен.",
	"Vérifiez votre connexion Internet, essayez de désactiver le VPN et actualisez. Le serveur peut être indisponible.")



internal fun schedule_load_failed(status: String, has_data: Boolean): Boolean {
	if (status.isBlank() || status == "Waiting for sync" || status == "Invalid cache; refresh") return false
	if (status.contains("No timetable published", ignoreCase = true) || status.contains("Week not listed", ignoreCase = true)) return false
	return status.endsWith(" / CACHE") || !has_data
}
