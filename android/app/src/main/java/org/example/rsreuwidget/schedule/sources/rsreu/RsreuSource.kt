package org.example.rsreuwidget.schedule.sources.rsreu

import java.time.LocalDate
import org.example.rsreuwidget.schedule.ParsedWeek
import org.example.rsreuwidget.settings.Settings
import android.content.Context
import org.example.rsreuwidget.network.university_html
import org.jsoup.nodes.Document

internal const val rsreu_site = "https://rasp.rsreu.ru/schedule-frame/group"



private fun download_html(context: Context, url: String): Document = university_html(context, url,
	15000, 2 * 1024 * 1024, follow_redirects = false, user_agent = "shh-schedule/0.5 (personal schedule client)")



internal fun download_rsreu_week(context: Context, config: Settings, week: LocalDate): Pair<Int, ParsedWeek> {
	val groups = download_html(context, rsreu_site)
	val group_id = find_group(groups, config.group)
	val page = download_html(context, "$rsreu_site?faculty=${config.faculty}&group=$group_id&date=$week")
	return group_id to parse_schedule(page, group_id, config.faculty, week)
}
