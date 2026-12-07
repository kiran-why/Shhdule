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
		for ((from, to) in listOf("base schedule" to "базовое расписание", "check source" to "проверьте источник", "google sheets did not return an xlsx workbook" to "google sheets не вернул xlsx", "group not found in workbook" to "группа не найдена в таблице", "waiting for sync" to "ожидание синхронизации", "synced" to "обновлено", "invalid cache; refresh" to "ошибка кеша; обновите", "dns error" to "ошибка DNS", "connection timeout" to "тайм-аут соединения", "network error" to "ошибка сети", "empty schedule; awaiting confirmation" to "пустое расписание; ожидание подтверждения", "parse error" to "ошибка разбора", "cache" to "кеш", "msk" to "мск", "no timetable published for this week" to "расписание на неделю не опубликовано", "week not listed in workbook" to "неделя отсутствует в таблице"))
			result = result.replace(from, to)
	}
	if (interface_language(context) == "fr") {
		for ((from, to) in listOf("base schedule" to "emploi du temps de base", "check source" to "vérifiez la source", "waiting for sync" to "en attente de synchronisation", "synced" to "actualisé", "invalid cache; refresh" to "cache invalide ; actualisez", "dns error" to "erreur DNS", "connection timeout" to "délai de connexion dépassé", "network error" to "erreur réseau", "empty schedule; awaiting confirmation" to "emploi du temps vide ; confirmation en attente", "parse error" to "erreur de lecture", "no timetable published for this week" to "aucun emploi du temps publié cette semaine", "week not listed in workbook" to "semaine absente du classeur"))
			result = result.replace(from, to)
	}
	return result.replace(Regex("(?i)\\bdns\\b"), "DNS").replaceFirstChar { it.titlecase(interface_locale(context)) }
}



internal fun display_subject(context: Context, title: String): String =
	translate_subject(title, interface_language(context), preferences(context).getBoolean("translate_subjects", false))



internal fun schedule_retry_hint(context: Context): String = data_load_message(context)


internal fun schedule_load_failed(status: String, has_data: Boolean): Boolean {
	if (status.isBlank() || status == "Waiting for sync" || status == "Invalid cache; refresh") return false
	if (status.contains("No timetable published", ignoreCase = true) || status.contains("Week not listed", ignoreCase = true)) return false
	return status.endsWith(" / CACHE") || !has_data
}


// Store stable diagnostic categories, never raw URLs or exception messages in the UI.
internal fun load_error_code(error: Throwable): String {
	val causes = generateSequence(error) { it.cause?.takeUnless { cause -> cause === it } }.take(8).toList()
	val message = error.message.orEmpty()
	val http_code = Regex("(?i)\\bHTTP ([1-5][0-9]{2})\\b").find(message)?.groupValues?.get(1)
	return when {
		causes.any { it is java.net.UnknownHostException } -> "DNS error"
		causes.any { it is java.net.SocketTimeoutException } -> "Connection timeout"
		causes.any { it is javax.net.ssl.SSLException } -> "TLS error"
		causes.any { it is org.jsoup.HttpStatusException } -> "HTTP ${(causes.first { it is org.jsoup.HttpStatusException } as org.jsoup.HttpStatusException).statusCode}"
		http_code != null -> "HTTP $http_code"
		message.startsWith("Unexpected ") || message.startsWith("Invalid ") || message.startsWith("Missing ") || message.startsWith("Empty ") || message.startsWith("Site returned ") || message.startsWith("Multiple groups ") || message.contains("not found") || message.contains("did not return an XLSX") -> "Parse error"
		causes.any { it is java.io.IOException } -> "Network error"
		else -> "Parse error"
	}
}

internal fun data_load_message(context: Context, status: String = "", retained: Boolean = false): String {
	val code = status.lowercase(Locale.ROOT)
	val http = Regex("(?i)\\bHTTP [1-5][0-9]{2}\\b").find(status)?.value?.uppercase(Locale.ROOT)
	val reason = when {
		"dns error" in code -> tr(context, "DNS error", "Ошибка DNS", "Erreur DNS")
		"connection timeout" in code -> tr(context, "Connection timeout", "Тайм-аут соединения", "Délai de connexion dépassé")
		"tls error" in code -> tr(context, "TLS error", "Ошибка TLS", "Erreur TLS")
		"network error" in code -> tr(context, "Network error", "Ошибка сети", "Erreur réseau")
		"parse error" in code -> tr(context, "Invalid source response", "Ошибка разбора данных источника", "Réponse de la source invalide")
		"empty schedule; awaiting confirmation" in code -> tr(context, "Empty schedule; awaiting confirmation", "Пустое расписание; ожидание подтверждения", "Emploi du temps vide ; confirmation en attente")
		http != null -> http
		else -> ""
	}
	return buildString {
		append(tr(context, "Could not load data.", "Не удалось загрузить данные.", "Impossible de charger les données."))
		if (reason.isNotBlank()) append(" ").append(reason).append(".")
		if (retained) append(" ").append(tr(context, "Previously available data is shown.", "Показаны ранее доступные данные.", "Les données précédemment disponibles sont affichées."))
		append("\n")
		append(if ("parse error" in code || "empty schedule" in code)
			tr(context, "Check the source and refresh.", "Проверьте источник и обновите.", "Vérifiez la source et actualisez.")
		else tr(context, "Check your internet connection, DNS and VPN, then refresh. The server may be temporarily unavailable.",
			"Проверьте интернет-соединение, DNS и VPN, затем обновите. Возможно, сервер временно недоступен.",
			"Vérifiez la connexion Internet, le DNS et le VPN, puis actualisez. Le serveur peut être temporairement indisponible."))
	}
}
