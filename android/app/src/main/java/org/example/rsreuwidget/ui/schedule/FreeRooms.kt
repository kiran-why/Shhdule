package org.example.rsreuwidget.ui

import java.util.concurrent.atomic.AtomicBoolean

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import java.time.LocalTime
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.lesson_interval
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.schedule.moscow_time
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseCatalog
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseOption
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseMode
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseTarget
import org.example.rsreuwidget.schedule.sources.rsreu.refresh_browse_week
import org.example.rsreuwidget.settings.tr

internal fun MainActivity.find_free_rooms(catalog: BrowseCatalog, filters: Map<String, String>) {
	val date = selected_date
	val rooms = catalog.targets.distinctBy { it.value }
	fun floor(option: BrowseOption): Int? = Regex("(?<![0-9])[1-9][0-9]{2}(?![0-9])").find(option.label)?.value?.first()?.digitToInt()
	val floors = rooms.mapNotNull(::floor).distinct().sorted()
	val floor_options = mutableListOf<Int?>().apply {
		addAll(floors)
		if (isEmpty() || rooms.any { floor(it) == null }) add(null)
	}
	var selected_floor = floor_options.firstOrNull()
	val dialog = Dialog(this)
	val cancelled = AtomicBoolean(false)
	dialog.setOnDismissListener { cancelled.set(true) }
	dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
	val panel = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		setPadding(dp(12), dp(4), dp(12), dp(12))
	}
	val heading = row()
	cell(heading, text(tr(this, "Free rooms · $date", "Свободные аудитории · $date", "Salles libres · $date"), 15f), 5f)
	cell(heading, close_icon { dialog.dismiss() })
	panel.addView(heading)
	panel.addView(settings_label(tr(this, "Floor (by room number)", "Этаж (по номеру аудитории)", "Étage (selon le numéro)")))
	val status = text("", 12f, muted)
	val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	val floor_picker = dropdown(floor_options.map { it?.toString() ?: tr(this, "Unknown", "Не определён", "Inconnu") }, 0, on_select = { index ->
		selected_floor = floor_options.getOrNull(index)
		status.text = ""
		results.removeAllViews()
	})
	panel.addView(floor_picker, LinearLayout.LayoutParams(-1, dp(44)))
	val start_input = settings_input(if (date == today()) moscow_time().withSecond(0).withNano(0).toString() else "09:00")
	val end_input = settings_input("18:00")
	panel.addView(settings_label(tr(this, "From (HH:mm, MSK)", "С (ЧЧ:ММ, МСК)", "De (HH:mm, MSK)")))
	panel.addView(start_input, LinearLayout.LayoutParams(-1, dp(44)))
	panel.addView(settings_label(tr(this, "Until (HH:mm, MSK)", "До (ЧЧ:ММ, МСК)", "À (HH:mm, MSK)")))
	panel.addView(end_input, LinearLayout.LayoutParams(-1, dp(44)))
	panel.addView(text(tr(this, "No scheduled classes does not guarantee access.", "Отсутствие пар не гарантирует доступ.", "L’absence de cours ne garantit pas l’accès."), 12f, muted))
	panel.addView(status)
	var offset = 0
	var unknown = 0
	var free = 0
	lateinit var scan: android.widget.TextView
	scan = command(tr(this, "Search", "Поиск", "Rechercher"), true) {
		val start = runCatching { LocalTime.parse(start_input.text.toString().trim()) }.getOrNull()
		val end = runCatching { LocalTime.parse(end_input.text.toString().trim()) }.getOrNull()
		if (start == null || end == null || start >= end) {
			status.text = tr(this, "Invalid time interval", "Неверный интервал времени", "Intervalle horaire invalide")
			return@command
		}
		offset = 0; unknown = 0; free = 0; results.removeAllViews()
		val batch = rooms.filter { floor(it) == selected_floor }
		floor_picker.isEnabled = false
		scan.isEnabled = false
		start_input.isEnabled = false; end_input.isEnabled = false
		status.text = tr(this, "Checking schedules…", "Проверяем расписание…", "Vérification des emplois du temps…")
		val app = applicationContext
		browse_executor.execute {
			val checked = mutableListOf<Pair<BrowseOption, Boolean?>>()
			for (option in batch) {
				if (cancelled.get() || Thread.currentThread().isInterrupted) break
				val target = BrowseTarget(BrowseMode.ROOM, option, filters)
				val available = runCatching {
					val parsed = refresh_browse_week(app, target, date)
					if (date.dayOfWeek.value > parsed.published_days) error("Day not published")
					val lessons = parsed.days[date.dayOfWeek.value - 1]
					val times = lessons.map { lesson_interval(it) ?: error("Unknown class time") }
					times.none { it.first < end && it.second > start }
				}.getOrNull()
				checked.add(option to available)
				try { Thread.sleep(250L) } catch (_: InterruptedException) { break }
			}
			runOnUiThread {
				if (isDestroyed || !dialog.isShowing) return@runOnUiThread
				for ((option, available) in checked) {
					if (available == null) unknown++
					if (available == true) {
						free++
						results.addView(browse_field(option.label) { dialog.dismiss(); open_browse_target(BrowseMode.ROOM, option, filters) })
					}
				}
				offset += checked.size
				status.text = tr(this, "$offset/${batch.size} checked · $free free · $unknown unknown", "Проверено $offset/${batch.size} · свободно $free · неизвестно $unknown", "$offset/${batch.size} vérifiées · $free libres · $unknown inconnues")
				scan.isEnabled = true
				floor_picker.isEnabled = true
				start_input.isEnabled = true; end_input.isEnabled = true
			}
		}
	}
	panel.addView(scan)
	panel.addView(results)
	dialog.setContentView(ScrollView(this).apply {
		background = dropdown_window_background()
		foreground = dropdown_window_background(android.graphics.Color.TRANSPARENT)
		addView(panel)
	})
	panel.isFocusableInTouchMode = true
	panel.requestFocus()
	dialog.window?.apply {
		setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
		addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
		setDimAmount(0.55f)
		setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
	}
	dialog.show()
	dialog.window?.setLayout(minOf(resources.displayMetrics.widthPixels - dp(32), dp(480)), -2)
}
