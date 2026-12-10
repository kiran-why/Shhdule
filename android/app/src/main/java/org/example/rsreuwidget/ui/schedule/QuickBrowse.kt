package org.example.rsreuwidget.ui

import android.content.Context
import android.widget.Toast
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.ScheduleLink
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseMode
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseOption
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseTarget
import org.example.rsreuwidget.settings.tr
import org.json.JSONArray
import org.json.JSONObject

private fun favorite_store(context: Context) = context.getSharedPreferences("favorite_teachers", Context.MODE_PRIVATE)

internal fun favorites(context: Context): List<BrowseOption> {
	return runCatching {
		val array = JSONArray(favorite_store(context).getString("list", "[]") ?: "[]")
		List(array.length()) { index -> array.getJSONObject(index).let { BrowseOption(it.getString("id"), it.getString("label")) } }
	}.getOrDefault(emptyList())
}

internal fun MainActivity.open_browse_target(mode: BrowseMode, option: BrowseOption, filters: Map<String, String> = emptyMap()) {
	val state = browse_states.getValue(mode)
	state.target = BrowseTarget(mode, option, filters)
	state.filters = filters
	state.catalog = null
	finished_expanded = false
	switch_browse(mode)
	load_browse_week(false)
}

internal fun MainActivity.open_lesson_links(mode: BrowseMode, links: List<ScheduleLink>) {
	val options = links.map { BrowseOption(it.id, it.label) }
	if (options.size == 1) open_browse_target(mode, options.single())
	else if (options.isNotEmpty()) choose_browse_option(tr(this, "Open schedule", "Открыть расписание", "Ouvrir l’emploi du temps"), options) { open_browse_target(mode, it) }
}

internal fun MainActivity.toggle_favorite(option: BrowseOption) {
	val list = favorites(this).toMutableList()
	val removed = list.removeAll { it.value == option.value }
	if (!removed) list.add(option)
	val json = JSONArray()
	for (item in list) json.put(JSONObject().put("id", item.value).put("label", item.label))
	favorite_store(this).edit().putString("list", json.toString()).apply()
	render_schedule()
}
