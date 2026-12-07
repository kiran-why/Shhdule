package org.example.rsreuwidget.schedule

import android.content.Context
import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject

internal data class PersonalTask(val id: String, val title: String, val date: LocalDate, val details: String, val done: Boolean = false, val due_time: String = "", val due_lesson: String = "")



private fun task_store(context: Context) = context.getSharedPreferences("personal_tasks", Context.MODE_PRIVATE)



internal fun read_tasks(context: Context): List<PersonalTask> {
	val array = JSONArray(task_store(context).getString("items", "[]") ?: "[]")
	return List(array.length()) { index ->
		val item = array.getJSONObject(index)
		PersonalTask(item.getString("id"), item.getString("title"), LocalDate.parse(item.getString("date")), item.optString("details"), item.optBoolean("done"), item.optString("due_time"), item.optString("due_lesson"))
	}
}



internal fun save_tasks(context: Context, tasks: List<PersonalTask>): Boolean {
	val array = JSONArray()
	for (task in tasks) array.put(JSONObject().put("id", task.id).put("title", task.title)
		.put("date", task.date.toString()).put("details", task.details).put("done", task.done).put("due_time", task.due_time).put("due_lesson", task.due_lesson))
	return task_store(context).edit().putString("items", array.toString()).commit()
}
