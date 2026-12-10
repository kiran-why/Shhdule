package org.example.rsreuwidget.contacts

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import org.example.rsreuwidget.network.university_html
import org.jsoup.nodes.Document

internal const val contacts_url = "https://rsreu.ru/tel"
internal data class Contact(val name: String, val section: String, val extension: String, val phone: String, val room: String, val personal_id: String? = null)
private val initial_contacts = listOf(
	Contact("Приёмная ректора", "Ректорат", "19-04", "72-03-03", "243"),
	Contact("Деканат ФРТ", "Деканаты", "19-95", "72-03-97", "232"),
	Contact("Деканат ФЭ", "Деканаты", "19-71", "72-03-96", "226"),
	Contact("Деканат ФАИТУ", "Деканаты", "19-37", "72-03-95", "224"),
	Contact("Деканат ФВТ", "Деканаты", "19-38", "72-03-93", "135"),
	Contact("Деканат ИЭФ", "Деканаты", "11-01", "72-03-90", "257"),
	Contact("Профком студентов", "Профсоюзные организации", "19-75", "72-03-77", "262")
)
private val local_phone = Regex("\\d{2}[- ]?\\d{2}[- ]?\\d{2}")
private val internal_phone = Regex("\\d{2}[- ]?\\d{2}")



internal fun parse_contacts(document: Document): List<Contact> {
	val contacts = mutableListOf<Contact>()
	for (table in document.select("table")) {
		val rows = table.select("tr").asSequence().filter { it.closest("table") == table }.toList()
		if (rows.none { it.text().contains("внутренний телефон", true) && it.text().contains("городской телефон", true) }) continue
		var section = table.previousElementSibling()?.text()?.takeIf { it.length in 1..160 }.orEmpty()
		for (row in rows) {
			val cells = row.children().asSequence().filter { it.normalName() == "td" || it.normalName() == "th" }.toList()
			val values = cells.map { it.text().trim() }
			if (values.isEmpty()) continue
			if (values.count { it.isNotBlank() } == 1) {
				section = values.first { it.isNotBlank() }
				continue
			}
			if (values.size < 4 || values[0].isBlank()) continue
			if (!internal_phone.containsMatchIn(values[1]) && !local_phone.containsMatchIn(values[2])) continue
			contacts.add(Contact(values[0], section, values[1], values[2], values[3]))
		}
	}
	return contacts.distinct()
}



internal fun refresh_contacts(context: Context): List<Contact> {
	val document = university_html(context, contacts_url, 15000, 2 * 1024 * 1024)
	val contacts = parse_contacts(document)
	check(contacts.isNotEmpty()) { "Empty contact directory" }
	val data = JSONArray()
	for (contact in contacts) data.put(JSONObject().put("name", contact.name).put("section", contact.section)
		.put("extension", contact.extension).put("phone", contact.phone).put("room", contact.room))
	context.getSharedPreferences("campus", Context.MODE_PRIVATE).edit().putString("contacts", data.toString()).apply()
	return contacts
}



internal fun read_contacts(context: Context): List<Contact> = runCatching {
	val data = JSONArray(context.getSharedPreferences("campus", Context.MODE_PRIVATE).getString("contacts", "[]"))
	List(data.length()) { index ->
		val item = data.getJSONObject(index)
		Contact(item.getString("name"), item.getString("section"), item.getString("extension"), item.getString("phone"), item.getString("room"))
	}
}.getOrDefault(emptyList()).ifEmpty { initial_contacts }



internal fun dial_number(phone: String): String? {
	val digits = phone.filter { it.isDigit() }
	return when {
		local_phone.matches(phone.trim()) -> "+74912$digits"
		digits.length == 11 && (digits.startsWith("74912") || digits.startsWith("84912")) -> "+7${digits.substring(1)}"
		else -> null
	}
}
