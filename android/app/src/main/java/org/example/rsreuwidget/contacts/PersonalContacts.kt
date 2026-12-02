package org.example.rsreuwidget.contacts

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject



internal fun read_personal_contacts(context: Context): List<Contact> {
	val prefs = context.getSharedPreferences("personal_contacts", Context.MODE_PRIVATE)
	val data = JSONArray(prefs.getString("entries", "[]"))
	return List(data.length()) { index ->
		val item = data.getJSONObject(index)
		Contact(item.getString("name"), item.getString("section"), "", item.getString("phone"), "", item.getString("id"))
	}
}



internal fun save_personal_contacts(context: Context, contacts: List<Contact>): Boolean {
	val data = JSONArray()
	for (contact in contacts) {
		data.put(JSONObject().put("id", requireNotNull(contact.personal_id)).put("name", contact.name)
			.put("section", contact.section).put("phone", contact.phone))
	}
	return context.getSharedPreferences("personal_contacts", Context.MODE_PRIVATE).edit().putString("entries", data.toString()).commit()
}



internal fun personal_dial_number(phone: String): String? {
	val value = phone.trim()
	if (!Regex("\\+?[0-9 ()-]+").matches(value)) return null
	val digits = value.filter { it in '0'..'9' }
	if (digits.length !in 5..15) return null
	return when {
		value.startsWith("+") -> "+$digits"
		digits.length == 11 && digits.startsWith("8") -> "+7${digits.substring(1)}"
		digits.length == 11 && digits.startsWith("7") -> "+$digits"
		else -> digits
	}
}
