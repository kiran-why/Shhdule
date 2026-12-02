package org.example.rsreuwidget.schedule.sources.custom

import java.net.URI
import java.net.URLEncoder
import java.time.LocalDate

internal fun custom_url(template: String, group: String, week: LocalDate): String {
	require(template.length <= 2048 && "{group}" in template && "{week}" in template)
	val uri = URI(template.replace("{group}", URLEncoder.encode(group, "UTF-8")).replace("{week}", week.toString()))
	require(uri.scheme == "https" && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null)
	return uri.toASCIIString()
}
