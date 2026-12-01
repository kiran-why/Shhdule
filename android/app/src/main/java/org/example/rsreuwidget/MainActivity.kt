package org.example.rsreuwidget

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.util.concurrent.Executors
import org.example.rsreuwidget.effects.HeartFlightView
import org.example.rsreuwidget.pets.CatView
import org.example.rsreuwidget.schedule.monday
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseMode
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseState
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.settings.FontStore
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.terminal.TerminalScreen
import org.example.rsreuwidget.terminal.close_terminal
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.themes.migrate_theme
import org.example.rsreuwidget.themes.schedule_theme
import org.example.rsreuwidget.ui.apply_palette
import org.example.rsreuwidget.ui.dp
import org.example.rsreuwidget.ui.load_selected_week
import org.example.rsreuwidget.ui.render_schedule
import org.example.rsreuwidget.ui.render_settings
import org.example.rsreuwidget.ui.switch_browse
import org.example.rsreuwidget.ui.update_settings_status
import org.example.rsreuwidget.widgets.render_widgets
import org.example.rsreuwidget.workers.request_refresh
import org.example.rsreuwidget.workers.schedule_periodic

class MainActivity : Activity() {
	internal lateinit var root: FrameLayout
	internal lateinit var content: LinearLayout
	internal lateinit var scroll: ScrollView
	internal lateinit var cat: CatView
	internal lateinit var heart_flight: HeartFlightView
	internal var foreground = false
	internal var selected_date = today()
	internal var settings_open = false
	internal var browse_mode: BrowseMode? = null
	internal val browse_states = BrowseMode.values().associateWith { BrowseState() }
	internal val browse_executor = Executors.newSingleThreadExecutor()
	internal val browse_pending = mutableSetOf<String>()
	internal val browse_errors = mutableMapOf<String, String>()
	internal var terminal_screen: TerminalScreen? = null
	internal var schedule_scroll_y = 0
	internal var previous_soft_input_mode = 0
	internal val fonts = FontStore(this)
	internal var interface_font = Typeface.MONOSPACE
	internal var settings_status: TextView? = null
	internal var palette = ScheduleTheme.SHHWARE
	internal val display_font get() = if (palette.system_font) Typeface.SANS_SERIF else interface_font
	internal val muted get() = palette.muted
	internal val border get() = palette.border
	private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
		runOnUiThread {
			if (terminal_screen == null) {
				if (settings_open) update_settings_status() else if (browse_mode == null) render_schedule()
			}
		}
	}



	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		migrate_theme(this)
		interface_font = fonts.load(fonts.saved())
		palette = schedule_theme(this)
		selected_date = savedInstanceState?.getString("selected_date")?.let { LocalDate.parse(it) } ?: today()
		content = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			setPadding(dp(16), dp(2), dp(16), dp(24))
			setBackgroundColor(Color.TRANSPARENT)
		}
		scroll = ScrollView(this).apply {
			isFillViewport = true
			setBackgroundColor(Color.TRANSPARENT)
			addView(content)
			setOnApplyWindowInsetsListener { view, insets ->
				view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
					insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
				insets
			}
		}
		cat = CatView(this)
		heart_flight = HeartFlightView(this)
		root = FrameLayout(this).apply {
			addView(scroll, FrameLayout.LayoutParams(-1, -1))
			addView(heart_flight, FrameLayout.LayoutParams(-1, -1))
		}
		setContentView(root)
		apply_palette()
		scroll.requestApplyInsets()
		if (settings(this).group.isBlank()) render_settings() else render_schedule()
		schedule_periodic(this)
		if (settings(this).group.isNotBlank()) {
			request_refresh(this)
			if (monday(selected_date) != monday(today())) load_selected_week()
		}
	}



	override fun onSaveInstanceState(outState: Bundle) {
		outState.putString("selected_date", selected_date.toString())
		super.onSaveInstanceState(outState)
	}



	override fun onStart() {
		super.onStart()
		foreground = true
		preferences(this).registerOnSharedPreferenceChangeListener(listener)
		render_widgets(this)
		if (terminal_screen != null) cat.set_active(true)
		else if (settings_open) update_settings_status() else render_schedule()
	}



	override fun onStop() {
		foreground = false
		heart_flight.cancel()
		cat.set_active(false)
		preferences(this).unregisterOnSharedPreferenceChangeListener(listener)
		super.onStop()
	}



	override fun onDestroy() {
		heart_flight.cancel()
		cat.release()
		browse_executor.shutdownNow()
		super.onDestroy()
	}



	@Suppress("DEPRECATION")
	override fun onBackPressed() {
		if (terminal_screen != null) {
			if (terminal_screen?.stop_matrix() != true) close_terminal()
		} else if (settings_open) {
			settings_open = false
			render_schedule()
		} else if (browse_mode != null) {
			switch_browse(null)
		} else super.onBackPressed()
	}
}
