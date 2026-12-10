package org.example.rsreuwidget.ui

internal val default_menu_order_keys = listOf(
	"groups", "teachers", "rooms", "attestation", "library", "contacts", "map", "makeups", "tasks", "qa", "settings"
)



internal fun normalized_menu_order(saved: String?): List<String> {
	val valid = saved.orEmpty().split('|').flatMap {
		if (it == "more") listOf("attestation", "library", "contacts") else listOf(it)
	}.filter { it in default_menu_order_keys }.distinct()
	return valid + default_menu_order_keys.filterNot(valid::contains)
}
