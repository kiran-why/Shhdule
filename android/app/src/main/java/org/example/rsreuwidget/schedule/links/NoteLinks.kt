package org.example.rsreuwidget.schedule

import java.net.URI

internal data class WebLink(val start: Int, val url: String)
private val web_url_pattern = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)



internal fun is_web_url(value: String): Boolean = runCatching {
	val uri = URI(value)
	(uri.scheme.equals("https", true) || uri.scheme.equals("http", true)) && !uri.host.isNullOrBlank()
}.getOrDefault(false)



internal fun web_links(text: String): List<WebLink> = web_url_pattern.findAll(text).mapNotNull { match ->
	val url = match.value.trimEnd('.', ',', ';', '!', ')', ']', '}')
	if (is_web_url(url)) WebLink(match.range.first, url) else null
}.toList()



internal fun append_note_link(note: String, link: String): String {
	if (!is_web_url(link) || web_links(note).any { it.url == link }) return note
	return listOf(note, link).filter { it.isNotBlank() }.joinToString("\n")
}
