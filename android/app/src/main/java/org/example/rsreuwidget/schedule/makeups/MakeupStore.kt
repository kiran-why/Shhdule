package org.example.rsreuwidget.schedule

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate

internal enum class MakeupPattern { ONCE, NUMERATOR, DENOMINATOR, WEEKLY, ALTERNATING }

internal data class MakeupSlot(
	val id: String,
	val teacher: String,
	val room: String,
	val number: Int,
	val pattern: MakeupPattern,
	val date: LocalDate?,
	val weekday: DayOfWeek?,
	val denominator_weekday: DayOfWeek? = null,
	val denominator_number: Int? = null
) {
	init {
		require(number in 1..99)
		require(if (pattern == MakeupPattern.ALTERNATING) denominator_weekday != null && denominator_number != null && denominator_number in 1..99 else denominator_weekday == null && denominator_number == null)
		require(if (pattern == MakeupPattern.ONCE) date != null && weekday == null else date == null && weekday != null)
	}
}

internal data class MakeupSubject(val id: String, val title: String, val slots: List<MakeupSlot>, val collapsed: Boolean = false)



private fun makeup_store(context: Context) = context.getSharedPreferences("makeup_schedule", Context.MODE_PRIVATE)



internal fun read_makeups(context: Context): List<MakeupSubject> {
	val array = JSONArray(makeup_store(context).getString("subjects", "[]") ?: "[]")
	return List(array.length()) { index ->
		val item = array.getJSONObject(index)
		val slots = item.getJSONArray("slots")
		MakeupSubject(item.getString("id"), item.getString("title"), List(slots.length()) { slot_index ->
			val slot = slots.getJSONObject(slot_index)
			MakeupSlot(slot.getString("id"), slot.getString("teacher"), slot.getString("room"), slot.getInt("number"),
				MakeupPattern.valueOf(slot.getString("pattern")),
				if (slot.isNull("date")) null else LocalDate.parse(slot.getString("date")),
				if (slot.isNull("weekday")) null else DayOfWeek.of(slot.getInt("weekday")),
				if (slot.isNull("denominator_weekday")) null else DayOfWeek.of(slot.getInt("denominator_weekday")),
				if (slot.isNull("denominator_number")) null else slot.getInt("denominator_number"))
		}, item.getBoolean("collapsed"))
	}
}



internal fun save_makeups(context: Context, subjects: List<MakeupSubject>): Boolean {
	val array = JSONArray()
	for (subject in subjects) {
		val slots = JSONArray()
		for (slot in subject.slots) {
			slots.put(JSONObject().put("id", slot.id).put("teacher", slot.teacher).put("room", slot.room)
				.put("number", slot.number).put("pattern", slot.pattern.name)
				.put("date", slot.date?.toString() ?: JSONObject.NULL)
				.put("weekday", slot.weekday?.value ?: JSONObject.NULL)
				.put("denominator_weekday", slot.denominator_weekday?.value ?: JSONObject.NULL)
				.put("denominator_number", slot.denominator_number ?: JSONObject.NULL))
		}
		array.put(JSONObject().put("id", subject.id).put("title", subject.title)
			.put("collapsed", subject.collapsed).put("slots", slots))
	}
	return makeup_store(context).edit().putString("subjects", array.toString()).commit()
}
