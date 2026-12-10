package org.example.rsreuwidget.terminal

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import org.example.rsreuwidget.schedule.*
import org.example.rsreuwidget.settings.display_subject
import org.example.rsreuwidget.themes.schedule_theme

private fun lesson_line(context: Context, lesson: Lesson): String = listOf(
	lesson.time, display_subject(context, lesson.title), lesson.rooms
).filter { it.isNotBlank() }.joinToString(" | ")



internal fun student_command(context: Context, name: String): String? = when (name) {
	"schedule", "tomorrow" -> {
		val date = today().plusDays(if (name == "tomorrow") 1 else 0)
		val data = display_snapshot(context, date)
		val missing = if (snapshot(context, date).lessons == null && data.lessons != null) "University schedule not cached; local make-ups only.\n" else ""
		"$date\n$missing" + (data.lessons?.let { lessons ->
			if (lessons.isEmpty()) "No classes." else lessons.joinToString("\n") { lesson_line(context, it) }
		} ?: "Schedule not cached. Refresh Groups first.") + "\n"
	}
	"next" -> {
		var result = "No next class in the loaded schedule."
		for (offset in 0..7) {
			val date = today().plusDays(offset.toLong())
			val data = display_snapshot(context, date)
			val lessons = data.lessons
			if (lessons == null || snapshot(context, date).lessons == null) {
				result = "Schedule for $date not cached; next class unknown."
				break
			}
			val next = lessons.filter { lesson_interval(it)?.first?.let { time -> offset > 0 || time > moscow_time() } == true }
				.minByOrNull { lesson_interval(it)!!.first }
			if (next != null) { result = "$date | ${lesson_line(context, next)}"; break }
		}
		"$result\n"
	}
	"tasks" -> read_tasks(context).filterNot { it.done }.sortedBy { it.date }.joinToString("\n") { "${it.date} | ${it.title}" }.ifBlank { "No pending tasks." } + "\n"
	"makeup" -> read_makeups(context).joinToString("\n") { subject ->
		"${display_subject(context, subject.title)}\n" + subject.slots.joinToString("\n") { slot ->
			val timing = if (slot.pattern == MakeupPattern.ALTERNATING) "NUMERATOR ${slot.weekday} #${slot.number}; DENOMINATOR ${slot.denominator_weekday} #${slot.denominator_number}"
			else "${slot.pattern} ${slot.date ?: slot.weekday} #${slot.number}"
			"  $timing | ${slot.room} | ${slot.teacher}"
		}
	}.ifBlank { "No make-up classes." } + "\n"
	"theme" -> schedule_theme(context).let { "Theme: ${it.label}\nBackground: %06X\nText: %06X\nAccent: %06X\n".format(it.background and 0xffffff, it.primary and 0xffffff, it.accent and 0xffffff) }
	"vim" -> "Entering Vim...\n:q!\nYou escaped. This time.\n"
	else -> null
}



internal fun cow_text(message: String): String {
	val text = message.ifBlank { "Read the man pages." }.take(100)
	return " ${"_".repeat(text.length + 2)}\n< $text >\n ${"-".repeat(text.length + 2)}\n" + "        \\   ^__^\n         \\  (oo)\\_______\n            (__)\\       )\\/\\\n                ||----w |\n                ||     ||\n"
}



internal fun source_ping(context: Context): String {
	val url = URL(official_url(context))
	val start = android.os.SystemClock.elapsedRealtime()
	val connection = if (org.example.rsreuwidget.settings.settings(context).university == "rsreu")
		org.example.rsreuwidget.network.university_connection(context, url) else url.openConnection() as HttpURLConnection
	return try {
		connection.connectTimeout = 5000
		connection.readTimeout = 5000
		connection.instanceFollowRedirects = false
		connection.requestMethod = "HEAD"
		val status = connection.responseCode
		"${url.host}: HTTP $status in ${android.os.SystemClock.elapsedRealtime() - start} ms (HTTP, not ICMP)\n"
	} finally { connection.disconnect() }
}
