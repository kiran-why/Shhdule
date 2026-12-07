package org.example.rsreuwidget.schedule

import org.json.JSONArray
import org.json.JSONObject

internal fun links_json(links: List<ScheduleLink>): JSONArray = JSONArray().apply {
	for (link in links) put(JSONObject().put("id", link.id).put("label", link.label))
}

internal fun read_links(item: JSONObject, field: String): List<ScheduleLink> {
	val array = item.optJSONArray(field) ?: return emptyList()
	return List(array.length()) { index -> array.getJSONObject(index).let { ScheduleLink(it.getString("id"), it.getString("label")) } }
}
