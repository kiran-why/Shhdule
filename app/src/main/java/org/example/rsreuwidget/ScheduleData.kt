package org.example.rsreuwidget

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.HttpStatusException
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private const val site = "https://rasp.rsreu.ru/schedule-frame/group"
private val university_zone = ZoneId.of("Europe/Moscow")
internal val faculties = listOf(1 to "ФРТ", 2 to "ФЭ", 3 to "ФАИТУ", 4 to "ФВТ", 5 to "ИЭФ", 10 to "ОА", 11 to "ИДО")

internal data class Settings(val group: String, val faculty: Int, val university: String = "rsreu")
internal data class Snapshot(val title: String, val lessons: List<Lesson>?, val status: String, val parity: String = "")



internal fun today(): LocalDate = LocalDate.now(university_zone)



internal fun moscow_time(): LocalTime = LocalTime.now(university_zone)



internal fun monday(date: LocalDate): LocalDate = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))



internal fun preferences(context: Context): SharedPreferences = context.getSharedPreferences("schedule", Context.MODE_PRIVATE)



internal fun settings(context: Context): Settings {
	val prefs = preferences(context)
	return Settings(prefs.getString("group", "620").orEmpty(), prefs.getInt("faculty", 2), prefs.getString("university", "rsreu") ?: "rsreu")
}



internal fun migrate_settings(context: Context) {
	val prefs = preferences(context)
	if (prefs.getString("group", "").isNullOrBlank()) prefs.edit().putString("group", "620").apply()
}



internal fun show_teachers(context: Context): Boolean = preferences(context).getBoolean("show_teachers", false)



internal fun save_settings(context: Context, config: Settings, teachers: Boolean, language: String) {
	preferences(context).edit().putString("group", config.group).putInt("faculty", config.faculty)
		.putBoolean("show_teachers", teachers).putString("language", language).putString("university", config.university).apply()
}



private fun week_key(config: Settings, week: LocalDate): String = if (config.university == "rsreu") "v3:${config.faculty}:${config.group}:$week" else "v4:sheets:${config.group}:$week"



internal fun official_url(context: Context, date: LocalDate = today()): String {
	val config = settings(context)
	if (config.university == "sheets") return sheets_source
	val cache = preferences(context).getString(week_key(config, monday(date)), null)
	val group_id = cache?.let { runCatching { JSONObject(it).getInt("group_id") }.getOrNull() }
		?: return "$site?faculty=${config.faculty}"
	return "$site?faculty=${config.faculty}&group=$group_id&date=${monday(date)}"
}



internal fun snapshot(context: Context, date: LocalDate = today()): Snapshot {
	val config = settings(context)
	val title = "${config.group} / ${date.format(DateTimeFormatter.ofPattern("EEE, dd MMM", interface_locale(context))).uppercase(Locale.ROOT)}"
	val prefs = preferences(context)
	val key = week_key(config, monday(date))
	val error = prefs.getString("$key:error", "").orEmpty()
	val cached = prefs.getString(key, null) ?: return Snapshot(title, null, error.ifBlank { "Waiting for sync" })

	try {
		val week = JSONObject(cached)
		val day = week.getJSONArray("days").getJSONArray(date.dayOfWeek.value - 1)
		val lessons = List(day.length()) { index ->
			val item = day.getJSONObject(index)
			Lesson(item.getString("time"), item.getString("title"), item.getString("type"), item.getString("rooms"), item.getString("teachers"), item.optString("note"))
		}
		val sync = if (error.isBlank()) "SYNCED ${week.getString("updated")} MSK" else "$error / CACHE"
		val status = if (config.university == "sheets") "base schedule / check source / $sync" else sync
		return Snapshot(title, lessons, status, week.optString("parity"))
	} catch (_: Exception) {
		return Snapshot(title, null, "Invalid cache; refresh")
	}
}



private fun download_html(url: String): Document = Jsoup.connect(url)
	.userAgent("shh-schedule/0.5 (personal schedule client)")
	.header("Accept", "text/html,application/xhtml+xml")
	.timeout(15000).maxBodySize(2 * 1024 * 1024).followRedirects(false).get()



internal fun prune_cache(context: Context) {
	val prefs = preferences(context)
	val date = today()
	val month = YearMonth.from(date).toString()
	if (prefs.getString("last_cache_cleanup", "") == month) return
	val editor = prefs.edit()

	for (key in expired_cache_keys(prefs.all.keys, monday(date))) {
		editor.remove(key)
	}

	for (key in listOf("week_date", "week_group", "week_faculty", "week_group_id", "week_data", "week_updated", "week_error", "cached_date", "cached_body", "cached_group", "updated", "error")) {
		editor.remove(key)
	}

	editor.putString("last_cache_cleanup", month).apply()
}



internal fun refresh_data(context: Context, requested_week: LocalDate = monday(today())) {
	val config = settings(context)
	if (config.group.isBlank()) return
	val week = monday(requested_week)
	val prefs = preferences(context)
	val key = week_key(config, week)

	try {
		var group_id = 0
		val parsed = if (config.university == "sheets") {
			parse_sheet(download_workbook(), config.group, week)
		} else {
			val groups = download_html(site)
			group_id = find_group(groups, config.group)
			val page = download_html("$site?faculty=${config.faculty}&group=$group_id&date=$week")
			parse_schedule(page, group_id, config.faculty, week)
		}
		val days = JSONArray()
		for (day in parsed.days) {
			val lessons = JSONArray()
			for (lesson in day) {
				lessons.put(JSONObject().put("time", lesson.time).put("title", lesson.title)
					.put("type", lesson.type).put("rooms", lesson.rooms).put("teachers", lesson.teachers).put("note", lesson.note))
			}
			days.put(lessons)
		}
		if (settings(context) != config) return
		val updated = "${today().format(DateTimeFormatter.ofPattern("dd.MM"))} ${moscow_time().format(DateTimeFormatter.ofPattern("HH:mm"))}"
		val data = JSONObject().put("group_id", group_id).put("days", days).put("parity", parsed.parity).put("updated", updated)
		prefs.edit().putString(key, data.toString()).remove("$key:error").apply()
	} catch (error: Exception) {
		if (settings(context) != config) return
		val message = when (error) {
			is HttpStatusException -> "HTTP ${error.statusCode}"
			is UnknownHostException -> "DNS error"
			is SocketTimeoutException -> "Connection timeout"
			is IOException -> error.message.orEmpty().ifBlank { "Network error" }
			else -> "Parse error: ${error.javaClass.simpleName}"
		}
		android.util.Log.w("shh-schedule", "Schedule refresh failed", error)
		prefs.edit().putString("$key:error", message).apply()
	}
}
