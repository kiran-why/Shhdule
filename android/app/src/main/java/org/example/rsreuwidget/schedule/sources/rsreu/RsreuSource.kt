package org.example.rsreuwidget.schedule.sources.rsreu

import java.time.LocalDate
import org.example.rsreuwidget.schedule.ParsedWeek
import org.example.rsreuwidget.settings.Settings
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

internal const val rsreu_site = "https://rasp.rsreu.ru/schedule-frame/group"



private fun download_html(url: String): Document = Jsoup.connect(url)
	.userAgent("shh-schedule/0.5 (personal schedule client)")
	.header("Accept", "text/html,application/xhtml+xml")
	.timeout(15000).maxBodySize(2 * 1024 * 1024).followRedirects(false).get()



internal fun download_rsreu_week(config: Settings, week: LocalDate): Pair<Int, ParsedWeek> {
	val groups = download_html(rsreu_site)
	val group_id = find_group(groups, config.group)
	val page = download_html("$rsreu_site?faculty=${config.faculty}&group=$group_id&date=$week")
	return group_id to parse_schedule(page, group_id, config.faculty, week)
}
