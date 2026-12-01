package org.example.rsreuwidget.ui

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseMode
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseOption
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseTarget
import org.example.rsreuwidget.schedule.sources.rsreu.browse_url
import org.example.rsreuwidget.schedule.sources.rsreu.load_browse_catalog
import org.example.rsreuwidget.schedule.sources.rsreu.read_browse_week
import org.example.rsreuwidget.schedule.sources.rsreu.refresh_browse_week
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.ScheduleTheme

internal fun MainActivity.switch_browse(mode: BrowseMode?) {
	browse_mode = mode
	render_schedule()
	if (mode != null) {
		val state = browse_states.getValue(mode)
		if (state.catalog == null) load_catalog(mode, false)
		else load_browse_week(false)
	} else load_selected_week()
}



internal fun MainActivity.render_browse_controls() {
	val mode = browse_mode
	val tabs = row()
	fun tab(label: String, active: Boolean, action: () -> Unit) = command(label, active, action).apply {
		minHeight = dp(32)
		setPadding(dp(2), dp(2), dp(2), dp(2))
		textSize = 12f
	}
	cell(tabs, tab(tr(this, "groups", "группы"), mode == null) { switch_browse(null) })
	cell(tabs, tab(tr(this, "teachers", "преподаватели"), mode == BrowseMode.TEACHER) { switch_browse(BrowseMode.TEACHER) })
	cell(tabs, tab(tr(this, "rooms", "аудитории"), mode == BrowseMode.ROOM) { switch_browse(BrowseMode.ROOM) })
	content.addView(tabs)
	if (mode == null) return
	val state = browse_states.getValue(mode)
	val catalog = state.catalog
	if (state.loading) content.addView(text(tr(this, "loading list…", "загрузка списка…"), 12f, muted))
	if (state.error.isNotBlank()) content.addView(text(state.error, 12f, muted))
	if (catalog == null) {
		if (!state.loading) content.addView(browse_field(tr(this, "[ load list ]", "[ загрузить список ]")) { load_catalog(mode, true) })
		return
	}
	if (state.loading) return
	for ((index, field) in catalog.filters.withIndex()) {
		val label = when (field.label) {
			"Факультет" -> tr(this, "Faculty", "Факультет")
			"Кафедра" -> tr(this, "Department", "Кафедра")
			"Корпус" -> tr(this, "Building", "Корпус")
			else -> field.label
		}
		val all = BrowseOption("", tr(this, "All", "Все"))
		val selected = field.options.firstOrNull { it.value == state.filters[field.name] }?.label ?: all.label
		content.addView(settings_label(label))
		content.addView(browse_field("$selected  ▾") {
			choose_browse_option(label, listOf(all) + field.options) { option ->
				val filters = state.filters.toMutableMap()
				for (later in catalog.filters.drop(index)) filters.remove(later.name)
				if (option.value.isNotBlank()) filters[field.name] = option.value
				state.filters = filters
				state.target = null
				state.catalog = null
				load_catalog(mode, true)
			}
		})
	}
	val label = when (mode) {
		BrowseMode.GROUP -> tr(this, "Choose group", "Выбрать группу")
		BrowseMode.TEACHER -> tr(this, "Find teacher", "Найти преподавателя")
		BrowseMode.ROOM -> tr(this, "Find room", "Найти аудиторию")
	}
	content.addView(browse_field("${state.target?.option?.label ?: label}  ▾") {
		choose_browse_option(label, catalog.targets) { option ->
			state.target = BrowseTarget(mode, option, state.filters.toMap())
			render_schedule()
			load_browse_week(false)
		}
	})
	rule()
}



internal fun MainActivity.browse_field(label: String, action: () -> Unit): TextView = command(label, action = action).apply {
	gravity = Gravity.CENTER_VERTICAL
	minHeight = dp(40)
	setPadding(dp(10), dp(6), dp(10), dp(6))
	background = GradientDrawable().apply {
		setColor(palette.browse_fill)
		setStroke(dp(1).coerceAtLeast(1), palette.browse_border)
		if (palette == ScheduleTheme.RSREU) cornerRadius = dp(4).toFloat()
	}
	layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) }
}



internal fun MainActivity.browse_visible(mode: BrowseMode): Boolean = !isFinishing && !isDestroyed &&
	browse_mode == mode && !settings_open && terminal_screen == null



internal fun MainActivity.load_catalog(mode: BrowseMode, force: Boolean) {
	val state = browse_states.getValue(mode)
	if (state.loading || (!force && state.catalog != null)) return
	state.loading = true
	state.error = ""
	val filters = state.filters.toMap()
	if (browse_visible(mode)) render_schedule()
	browse_executor.execute {
		val result = runCatching { load_browse_catalog(mode, filters) }
		runOnUiThread {
			if (isDestroyed) return@runOnUiThread
			state.loading = false
			result.onSuccess { state.catalog = it }.onFailure { state.error = it.message ?: "Network error" }
			if (browse_visible(mode)) render_schedule()
		}
	}
}



internal fun MainActivity.load_browse_week(force: Boolean) {
	val mode = browse_mode ?: return
	val target = browse_states.getValue(mode).target ?: return
	val date = selected_date
	val key = browse_url(target, date)
	if (key in browse_pending) return
	if (!force && read_browse_week(this, target, date).lessons != null) return
	browse_pending.add(key)
	browse_errors.remove(key)
	if (browse_visible(mode)) render_schedule()
	val context = applicationContext
	browse_executor.execute {
		val result = runCatching { refresh_browse_week(context, target, date) }
		runOnUiThread {
			if (isDestroyed) return@runOnUiThread
			browse_pending.remove(key)
			result.onFailure { browse_errors[key] = it.message ?: "Network error" }
			if (browse_visible(mode) && browse_states.getValue(mode).target == target && monday(selected_date) == monday(date)) render_schedule()
		}
	}
}
