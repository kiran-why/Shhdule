package org.example.rsreuwidget.schedule

import android.content.Context
import org.example.rsreuwidget.settings.preferences

internal fun Snapshot.visible_classes(context: Context): Snapshot {
	val prefs = preferences(context)
	val electives = prefs.getBoolean("show_electives", true)
	val remote = prefs.getBoolean("show_remote", true)
	if (lessons == null || electives && remote) return this
	return copy(lessons = lessons.filterNot { lesson ->
		(!electives && lesson.title.trimEnd().endsWith("(факультатив)", ignoreCase = true)) ||
			(!remote && lesson.rooms.split(" / ").any { it == "REMOTE" })
	})
}

internal data class Snapshot(val title: String, val lessons: List<Lesson>?, val status: String, val parity: String = "", val bell_times: List<String> = emptyList())
