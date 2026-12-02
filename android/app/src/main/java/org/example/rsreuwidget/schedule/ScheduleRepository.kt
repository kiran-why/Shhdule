package org.example.rsreuwidget.schedule

import android.content.Context
import org.example.rsreuwidget.schedule.sources.custom.custom_url
import org.example.rsreuwidget.schedule.sources.custom.download_custom_week
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.time.LocalDate
import org.example.rsreuwidget.schedule.sources.polytech.download_workbook
import org.example.rsreuwidget.schedule.sources.polytech.parse_sheet
import org.example.rsreuwidget.schedule.sources.polytech.sheets_source
import org.example.rsreuwidget.schedule.sources.rsreu.download_rsreu_week
import org.example.rsreuwidget.schedule.sources.rsreu.rsreu_site
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.settings
import org.json.JSONObject
import org.jsoup.HttpStatusException

internal fun official_url(context: Context, date: LocalDate = today()): String {
	val config = settings(context)
	if (config.university == "sheets") return sheets_source
	if (config.university == "custom") return custom_url(config.source_url, config.group, monday(date))
	val cache = preferences(context).getString(week_key(config, monday(date)), null)
	val group_id = cache?.let { runCatching { JSONObject(it).getInt("group_id") }.getOrNull() }
		?: return "$rsreu_site?faculty=${config.faculty}"
	return "$rsreu_site?faculty=${config.faculty}&group=$group_id&date=${monday(date)}"
}



internal fun refresh_data(context: Context, requested_week: LocalDate = monday(today())) {
	val config = settings(context)
	if (config.group.isBlank()) return
	val week = monday(requested_week)
	val prefs = preferences(context)
	val key = week_key(config, week)

	try {
		val network = context.getSystemService(android.net.ConnectivityManager::class.java)
		if (network != null && network.activeNetwork == null) throw IOException("Network error")
		var group_id = 0
		val parsed = if (config.university == "custom") {
			download_custom_week(config, week)
		} else if (config.university == "sheets") {
			parse_sheet(download_workbook(), config.group, week)
		} else {
			val result = download_rsreu_week(config, week)
			group_id = result.first
			result.second
		}
		store_week(context, config, week, group_id, parsed)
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
		prefs.edit().putString("$key:error", message).remove("$key:empty_candidate").apply()
	}
}
