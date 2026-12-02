package org.example.rsreuwidget.schedule.sources.custom

import java.net.URI
import java.net.HttpURLConnection
import java.time.LocalDate
import org.example.rsreuwidget.schedule.Lesson
import org.example.rsreuwidget.schedule.ParsedWeek
import org.example.rsreuwidget.schedule.lesson_interval
import org.example.rsreuwidget.settings.Settings
import org.json.JSONObject

internal fun parse_custom_week(payload: String, group: String, week: LocalDate): ParsedWeek {
	val data = JSONObject(payload)
	require(data.getInt("version") == 1 && data.getString("group") == group && data.getString("week") == week.toString())
	val parity = data.optString("parity")
	require(parity in listOf("", "NUMERATOR", "DENOMINATOR"))
	val days = data.getJSONArray("days")
	require(days.length() == 7)
	val lessons = List(7) { index ->
		val day = days.getJSONArray(index)
		require(day.length() <= 100)
		List(day.length()) { lesson_index ->
			val item = day.getJSONObject(lesson_index)
			val lesson = Lesson(item.getString("time").replace('-', '–'), item.getString("title"), item.optString("type"), item.optString("rooms"), item.optString("teachers"), item.optString("note"))
			require(lesson.title.isNotBlank() && lesson_interval(lesson) != null && listOf(lesson.title, lesson.type, lesson.rooms, lesson.teachers, lesson.note).all { it.length <= 1000 })
			lesson
		}.sortedBy { lesson_interval(it)!!.first }
	}
	val bells = data.optJSONArray("bell_times")?.let { array ->
		require(array.length() == 7)
		List(7) { day ->
			val times = array.getJSONArray(day)
			require(times.length() <= 99)
			List(times.length()) { index -> times.getString(index).replace('-', '–').also { require(lesson_interval(Lesson(it, "", "", "", "")) != null) } }
		}
	} ?: emptyList()
	return ParsedWeek(parity, lessons, bell_times = bells)
}



internal fun download_custom_week(config: Settings, week: LocalDate): ParsedWeek {
	val connection = URI(custom_url(config.source_url, config.group, week)).toURL().openConnection() as HttpURLConnection
	try {
		connection.connectTimeout = 10000
		connection.readTimeout = 10000
		connection.instanceFollowRedirects = false
		connection.setRequestProperty("Accept", "application/json")
		require(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
		val payload = connection.inputStream.use { input ->
			val output = java.io.ByteArrayOutputStream()
			val buffer = ByteArray(8192)
			while (true) {
				val count = input.read(buffer)
				if (count < 0) break
				require(output.size() + count <= 1024 * 1024) { "Schedule exceeds 1 MiB" }
				output.write(buffer, 0, count)
			}
			output.toString("UTF-8")
		}
		return parse_custom_week(payload, config.group, week)
	} finally { connection.disconnect() }
}
