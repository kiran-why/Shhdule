package org.example.rsreuwidget.settings

internal fun version_is_newer(remote: String, local: String): Boolean {
	fun parts(version: String): List<Int>? {
		val normalized = version.removePrefix("v")
		if (!normalized.matches(Regex("[0-9]+(?:\\.[0-9]+)*"))) return null
		return normalized.split('.').map { it.toIntOrNull() ?: return null }
	}
	val a = parts(remote) ?: return false
	val b = parts(local.substringBefore('-')) ?: return false
	for (i in 0 until maxOf(a.size, b.size)) {
		val diff = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 })
		if (diff != 0) return diff > 0
	}
	return '-' in local
}

