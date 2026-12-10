package org.example.rsreuwidget.schedule.sources.rsreu

import org.example.rsreuwidget.schedule.links_json
import org.example.rsreuwidget.schedule.read_links

import android.content.Context
import java.io.IOException
import java.net.URLEncoder
import java.time.LocalDate
import org.example.rsreuwidget.schedule.Lesson
import org.example.rsreuwidget.schedule.ParsedWeek
import org.example.rsreuwidget.schedule.Snapshot
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.moscow_time
import org.example.rsreuwidget.schedule.today
import org.json.JSONArray
import org.json.JSONObject
import org.example.rsreuwidget.network.university_html
import org.jsoup.nodes.Document

internal enum class BrowseMode(val field: String) {
	GROUP("group"), TEACHER("lecturer"), ROOM("classroom")
}

internal data class BrowseOption(val value: String, val label: String)
internal data class BrowseField(val name: String, val label: String, val options: List<BrowseOption>)
internal data class BrowseCatalog(val filters: List<BrowseField>, val targets: List<BrowseOption>)
internal data class BrowseTarget(val mode: BrowseMode, val option: BrowseOption, val filters: Map<String, String>)
internal data class BrowseState(
	var catalog: BrowseCatalog? = null,
	var filters: Map<String, String> = emptyMap(),
	var target: BrowseTarget? = null,
	var loading: Boolean = false,
	var error: String = ""
)



internal fun browse_url(mode: BrowseMode, params: Map<String, String> = emptyMap()): String {
	val base = "https://rasp.rsreu.ru/schedule-frame/${mode.field}"
	return if (params.isEmpty()) base else base + "?" + params.entries.joinToString("&") {
		URLEncoder.encode(it.key, "UTF-8") + "=" + URLEncoder.encode(it.value, "UTF-8")
	}
}



internal fun browse_url(target: BrowseTarget, date: LocalDate): String = browse_url(target.mode,
	target.filters + (target.mode.field to target.option.value) + ("date" to monday(date).toString()))



private fun browse_download(context: Context, url: String): Document = university_html(context, url,
	15000, 2 * 1024 * 1024, follow_redirects = false, user_agent = "shh-schedule/0.10 (schedule client)")



internal fun parse_browse_catalog(document: Document, mode: BrowseMode): BrowseCatalog {
	val form = document.selectFirst("form#schedule-form") ?: throw IOException("Schedule form not found")
	val fields = mutableListOf<BrowseField>()
	for (field in form.select("select[name], div[name]")) {
		val name = field.attr("name")
		if (name == "date") continue
		val label = field.closest("label")?.selectFirst(".label")?.text() ?: name
		val options = if (field.hasAttr(":options")) {
			val json = JSONArray(field.attr(":options"))
			List(json.length()) { index ->
				val item = json.getJSONObject(index)
				BrowseOption(item.optString("value"), item.optString("label").trim())
			}
		} else if (field.tagName() == "select") {
			field.select("option").map { BrowseOption(it.attr("value"), it.text().trim()) }
		} else continue
		val valid = options.filter { it.value.isNotBlank() && it.value != "0" && it.value != "null" && it.label.isNotBlank() }
		if (name == mode.field) return BrowseCatalog(fields, valid)
		fields.add(BrowseField(name, label, valid))
	}
	throw IOException("${mode.field} list not found")
}



internal fun load_browse_catalog(context: Context, mode: BrowseMode, filters: Map<String, String>): BrowseCatalog =
	parse_browse_catalog(browse_download(context, browse_url(mode, filters)), mode)



internal fun parse_browse_week(document: Document, target: BrowseTarget, week: LocalDate): ParsedWeek {
	val name = target.mode.field
	val selected = document.selectFirst("div[name=$name]")?.attr(":value")
		?: document.selectFirst("select[name=$name] option[selected]")?.attr("value")
	val selected_week = document.selectFirst("select[name=date] option[selected]")?.attr("value")
	if (selected != target.option.value || selected_week != week.toString())
		throw IOException("Site returned a different selection or week")
	return parse_week_table(document, week, true)
}



internal fun browse_cache(context: Context) = context.getSharedPreferences("browse_schedule", Context.MODE_PRIVATE)



internal fun read_browse_week(context: Context, target: BrowseTarget, date: LocalDate): Snapshot {
	val raw = browse_cache(context).getString(browse_url(target, date), null)
		?: return Snapshot(target.option.label, null, "Waiting for sync")
	return try {
		val json = JSONObject(raw)
		val day = json.getJSONArray("days").getJSONArray(date.dayOfWeek.value - 1)
		val lessons = List(day.length()) { index ->
			val item = day.getJSONObject(index)
			Lesson(item.getString("time"), item.getString("title"), item.getString("type"),
				item.getString("rooms"), item.getString("teachers"), groups = item.optString("groups"),
				teacher_links = read_links(item, "teacher_links"), room_links = read_links(item, "room_links"))
		}
		val bells = json.optJSONArray("bell_times")?.optJSONArray(date.dayOfWeek.value - 1)
		val bell_times = if (bells == null) emptyList() else List(bells.length()) { bells.optString(it) }
		Snapshot(target.option.label, lessons, "SYNCED ${json.getString("updated")} MSK", json.optString("parity"), bell_times)
	} catch (_: Exception) {
		Snapshot(target.option.label, null, "Invalid cache; refresh")
	}
}



internal fun refresh_browse_week(context: Context, target: BrowseTarget, date: LocalDate): ParsedWeek {
	val week = monday(date)
	val url = browse_url(target, week)
	val parsed = parse_browse_week(browse_download(context, url), target, week)
	val days = JSONArray()
	for (day in parsed.days) {
		val lessons = JSONArray()
		for (lesson in day) {
			lessons.put(JSONObject().put("time", lesson.time).put("title", lesson.title)
				.put("type", lesson.type).put("rooms", lesson.rooms).put("teachers", lesson.teachers).put("groups", lesson.groups)
				.put("teacher_links", links_json(lesson.teacher_links)).put("room_links", links_json(lesson.room_links)))
		}
		days.put(lessons)
	}
	val bells = JSONArray()
	for (day in parsed.bell_times) bells.put(JSONArray(day))
	val json = JSONObject().put("days", days).put("parity", parsed.parity).put("bell_times", bells)
		.put("updated", "${today()} ${moscow_time().withSecond(0).withNano(0)}")
		.put("saved", System.currentTimeMillis())
	val prefs = browse_cache(context)
	val editor = prefs.edit().putString(url, json.toString())
	// Keep the secondary cache bounded; it never replaces the home-group cache.
	val old = prefs.all.entries.filter { it.key != url }.map { entry ->
		entry.key to runCatching { JSONObject(entry.value as String).optLong("saved") }.getOrDefault(0L)
	}.sortedByDescending { it.second }
	for ((key, _) in old.drop(39)) editor.remove(key)
	editor.apply()
	return parsed
}
