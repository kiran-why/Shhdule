package org.example.rsreuwidget.ui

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
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.settings.data_load_message
import org.example.rsreuwidget.settings.load_error_code

internal fun MainActivity.switch_browse(mode: BrowseMode?) {
	ai_open = false
	campus.page = null
	if (mode != BrowseMode.ROOM) free_rooms_requested = false
	makeups_open = false
	tasks_open = false
	browse_mode = mode
	finished_expanded = false
	render_schedule()
	if (mode != null) {
		val state = browse_states.getValue(mode)
		if (state.catalog == null) load_catalog(mode, false)
		else {
			load_browse_week(false)
			if (mode == BrowseMode.ROOM && free_rooms_requested) {
				free_rooms_requested = false
				find_free_rooms(state.catalog!!, state.filters)
			}
		}
	} else load_selected_week()
}



internal fun MainActivity.mode_label(): String = when {
	ai_open -> tr(this, "Assistant", "Ассистент", "Assistant")
	campus.page != null -> campus_label(campus.page!!)
	tasks_open -> tr(this, "Tasks", "Задачи", "Tâches")
	makeups_open -> tr(this, "Make-up classes", "Отработки", "Rattrapages")
	browse_mode == BrowseMode.TEACHER -> tr(this, "Teachers", "Преподаватели", "Enseignants")
	browse_mode == BrowseMode.ROOM -> tr(this, "Rooms", "Аудитории", "Salles")
	else -> tr(this, "Groups", "Группы", "Groupes")
}



internal fun MainActivity.render_browse_controls() {
	val mode = browse_mode
	if (mode == null) return
	val state = browse_states.getValue(mode)
	val catalog = state.catalog
	if (catalog == null && state.target != null) content.addView(text(state.target!!.option.label, 14f))
	if (mode == BrowseMode.TEACHER) {
		val saved = favorites(this)
		if (saved.isNotEmpty()) content.addView(browse_field(tr(this, "Favorite teachers", "Избранные преподаватели", "Enseignants favoris") + " ${collapse_marker(this, false)}") {
			choose_browse_option(tr(this, "Favorite teachers", "Избранные преподаватели", "Enseignants favoris"), saved) { open_browse_target(mode, it) }
		})
		state.target?.option?.let { option ->
			val starred = saved.any { it.value == option.value }
			content.addView(favorite_icon(starred) { toggle_favorite(option) }, LinearLayout.LayoutParams(dp(44), dp(44)))
		}
	}
	if (state.loading) content.addView(text(tr(this, "Loading list…", "Загрузка списка…", "Chargement de la liste…"), 12f, muted))
	if (state.error.isNotBlank()) {
		content.addView(text(data_load_message(this, state.error, state.catalog != null), 12f, muted))
	}
	if (catalog == null) {
		if (!state.loading) content.addView(browse_field(tr(this, "Load list", "Загрузить список", "Charger")) { load_catalog(mode, true) })
		return
	}
	if (state.loading) return
	for ((index, field) in catalog.filters.withIndex()) {
		val label = when (field.label) {
			"Факультет" -> tr(this, "Faculty", "Факультет", "Faculté")
			"Кафедра" -> tr(this, "Department", "Кафедра", "Département")
			"Корпус" -> tr(this, "Building", "Корпус", "Bâtiment")
			else -> field.label
		}
		val all = BrowseOption("", tr(this, "All", "Все", "Tous"))
		val selected = field.options.firstOrNull { it.value == state.filters[field.name] }?.label ?: all.label
		content.addView(settings_label(label))
		content.addView(browse_field("${action_marker(this)} $selected  ${collapse_marker(this, false)}") {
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
	if (mode == BrowseMode.ROOM) content.addView(browse_field(tr(this, "Find free rooms", "Найти свободные аудитории", "Trouver des salles libres")) { find_free_rooms(catalog, state.filters) })
	val label = when (mode) {
		BrowseMode.GROUP -> tr(this, "Choose group", "Выбрать группу", "Choisir un groupe")
		BrowseMode.TEACHER -> tr(this, "Find teacher", "Найти преподавателя", "Trouver un enseignant")
		BrowseMode.ROOM -> tr(this, "Find room", "Найти аудиторию", "Trouver une salle")
	}
	content.addView(browse_field("${action_marker(this)} ${state.target?.option?.label ?: label}  ${collapse_marker(this, false)}") {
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
	minHeight = dp(44)
	setPadding(dp(10), dp(6), dp(10), dp(6))
	layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
}



internal fun MainActivity.browse_visible(mode: BrowseMode): Boolean = !isFinishing && !isDestroyed &&
	browse_mode == mode && !makeups_open && !settings_open && terminal_screen == null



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
			result.onSuccess { state.catalog = it }.onFailure { state.error = load_error_code(it)
				android.util.Log.w("shh-schedule", "Catalog refresh failed", it) }
			if (browse_visible(mode)) {
				render_schedule()
				if (mode == BrowseMode.ROOM && free_rooms_requested) {
					free_rooms_requested = false
					state.catalog?.let { find_free_rooms(it, state.filters) }
				}
			} else if (mode == BrowseMode.ROOM) free_rooms_requested = false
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
			result.onFailure { browse_errors[key] = load_error_code(it)
				android.util.Log.w("shh-schedule", "Browse refresh failed", it) }
			if (browse_visible(mode) && browse_states.getValue(mode).target == target && monday(selected_date) == monday(date)) render_schedule()
		}
	}
}
