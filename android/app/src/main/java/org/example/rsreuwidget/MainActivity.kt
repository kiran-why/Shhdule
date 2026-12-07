package org.example.rsreuwidget

import org.example.rsreuwidget.campus.CampusState
import org.example.rsreuwidget.campus.CampusPage
import org.example.rsreuwidget.ui.finish_personal_image
import org.example.rsreuwidget.ui.finish_material_download
import org.example.rsreuwidget.ui.finish_ai_attachment
import org.example.rsreuwidget.ui.finish_rag_import
import org.example.rsreuwidget.ui.RagImportOptions
import org.example.rsreuwidget.ui.restore_launcher_icon
import android.os.Handler
import android.os.Looper
import android.content.Intent
import org.example.rsreuwidget.ui.finish_export
import org.example.rsreuwidget.ui.finish_ai_export
import org.example.rsreuwidget.ui.finish_icon_action
import org.example.rsreuwidget.settings.launch_screen
import org.example.rsreuwidget.settings.cats_enabled
import org.example.rsreuwidget.ui.check_for_updates

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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
import org.example.rsreuwidget.ui.NavigationSwipe
import org.example.rsreuwidget.ai.AiAttachment
import org.example.rsreuwidget.ui.open_navigation_menu
import org.example.rsreuwidget.ui.apply_palette
import org.example.rsreuwidget.ui.update_shhware_web_overlay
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
	internal var personal_image_callback: ((org.example.rsreuwidget.ui.ImportedImage) -> Unit)? = null
	internal var personal_image_pet = false
	private val navigation_swipe by lazy { NavigationSwipe(dp(64).toFloat(), dp(16).toFloat(), 1) }
	internal lateinit var root: FrameLayout
	internal lateinit var content: LinearLayout
	internal lateinit var scroll: ScrollView
	internal lateinit var shhware_web_overlay: View
	internal lateinit var ai_toolbar: LinearLayout
	internal val ai_render_scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
	internal lateinit var cat: CatView
	internal lateinit var desert_cactus: org.example.rsreuwidget.themes.DesertCactus
	internal lateinit var heart_flight: HeartFlightView
	internal var foreground = false
	internal val campus by lazy { CampusState(this) }
	internal var finished_expanded = false
	internal var export_payload: String? = null
	internal var ai_export_payload: String? = null
	private val shake_sensor by lazy { getSystemService(android.content.Context.SENSOR_SERVICE) as android.hardware.SensorManager }
	private var last_shake = 0L
	private val shake_listener = object : android.hardware.SensorEventListener {
		override fun onAccuracyChanged(sensor: android.hardware.Sensor?, accuracy: Int) {}
		override fun onSensorChanged(event: android.hardware.SensorEvent) {
			val v = event.values; val now = android.os.SystemClock.uptimeMillis()
			if (v.size >= 3 && v[0]*v[0]+v[1]*v[1]+v[2]*v[2] > 324f && now-last_shake > 1000L) { last_shake = now; cat.shake() }
		}
	}
	private val clock = Handler(Looper.getMainLooper())
	private val tick = object : Runnable {
		override fun run() {
			if (!foreground) return
			if (!settings_open && !ai_open && terminal_screen == null && schedule_theme(this@MainActivity) != palette) {
				apply_palette()
				render_schedule()
				render_widgets(this@MainActivity)
			}
			if (hasWindowFocus() && !settings_open && !makeups_open && !tasks_open && !ai_open && campus.page == null && terminal_screen == null && !heart_flight.busy) {
				val y = scroll.scrollY
				render_schedule()
				scroll.post { if (!settings_open && terminal_screen == null) scroll.scrollTo(0, y) }
			}
			clock.postDelayed(this, 60000L)
		}
	}
	internal var selected_date = today()
	internal var settings_open = false
	internal var settings_commit: (() -> Unit)? = null
	internal var makeups_open = false
	internal var tasks_open = false
	internal var ai_open = false
	internal var ai_chat_busy = false
	internal var ai_chat_error = ""
	internal var ai_draft = ""
	internal val ai_pending_attachments = mutableListOf<AiAttachment>()
	internal var rag_import_options: RagImportOptions? = null
	internal var ai_attachment_busy = false
	internal var ai_attachment_error = ""
	internal var browse_mode: BrowseMode? = null
	internal val browse_states = BrowseMode.values().associateWith { BrowseState() }
	internal val browse_executor = Executors.newSingleThreadExecutor()
	internal val browse_pending = mutableSetOf<String>()
	internal var free_rooms_requested = false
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
				if (settings_open) update_settings_status() else if (browse_mode == null && !makeups_open && !tasks_open && !ai_open && campus.page == null) render_schedule()
			}
		}
	}



	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
		restore_launcher_icon()
		export_payload = savedInstanceState?.getString("export_payload")
		ai_export_payload = savedInstanceState?.getString("ai_export_payload")
		rag_import_options = savedInstanceState?.getString("rag_subject")?.let { subject -> RagImportOptions(subject, savedInstanceState.getString("rag_category").orEmpty(), savedInstanceState.getString("rag_semester").orEmpty()) }
		makeups_open = savedInstanceState?.getBoolean("makeups_open") == true
		tasks_open = savedInstanceState?.getBoolean("tasks_open") == true || (savedInstanceState == null && intent.getBooleanExtra("open_tasks", false))
		ai_open = savedInstanceState?.getBoolean("ai_open") == true
		if (tasks_open) makeups_open = false
		campus.page = savedInstanceState?.getString("campus_page")?.let { name -> CampusPage.values().firstOrNull { it.name == name } }
		campus.pending_download = savedInstanceState?.getString("campus_download")
		campus.pending_source = savedInstanceState?.getString("campus_download_source")
		migrate_theme(this)
		interface_font = fonts.load(fonts.saved())
		palette = schedule_theme(this)
		val widget_date = intent.getStringExtra("open_schedule_date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
		selected_date = savedInstanceState?.getString("selected_date")?.let { LocalDate.parse(it) } ?: widget_date ?: today()
		content = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			setPadding(dp(16), dp(2), dp(16), dp(24))
			setBackgroundColor(Color.TRANSPARENT)
		}
		scroll = ScrollView(this).apply {
			isFillViewport = true
			setBackgroundColor(Color.TRANSPARENT)
			addView(content)
		}
		ai_toolbar = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			visibility = android.view.View.GONE
			setPadding(dp(16), 0, dp(16), 0)
		}
		val main_column = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			addView(ai_toolbar, LinearLayout.LayoutParams(-1, -2))
			addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
			setOnApplyWindowInsetsListener { view, insets ->
				view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
					insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
				insets
			}
		}
		cat = CatView(this)
		desert_cactus = org.example.rsreuwidget.themes.DesertCactus(this).apply { visibility = View.GONE }
		heart_flight = HeartFlightView(this)
		shhware_web_overlay = View(this).apply {
			visibility = View.GONE
			isClickable = false
			isFocusable = false
			importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
		}
		root = FrameLayout(this).apply {
			addView(main_column, FrameLayout.LayoutParams(-1, -1))
			addView(shhware_web_overlay, FrameLayout.LayoutParams(-1, dp(104), android.view.Gravity.TOP))
			addView(desert_cactus, FrameLayout.LayoutParams(-1, -1))
			addView(heart_flight, FrameLayout.LayoutParams(-1, -1))
		}
		scroll.setOnScrollChangeListener { _, _, _, _, _ -> update_shhware_web_overlay() }
		setContentView(root)
		apply_palette()
		main_column.requestApplyInsets()
		if (ai_open) render_schedule()
		else if (campus.page != null && (settings(this).university == "rsreu" || campus.page == CampusPage.GAMES)) render_schedule()
		else if (!tasks_open && (settings(this).group.isBlank() || (widget_date == null && launch_screen(this) == 3))) render_settings() else {
			render_schedule()
			if (widget_date == null && !makeups_open && !tasks_open && settings(this).university == "rsreu") when (launch_screen(this)) {
				1 -> switch_browse(BrowseMode.TEACHER)
				2 -> switch_browse(BrowseMode.ROOM)
				else -> Unit
			}
		}
		schedule_periodic(this)
		if (settings(this).group.isNotBlank()) {
			request_refresh(this)
			if (monday(selected_date) != monday(today())) load_selected_week()
		}
	}



	override fun onSaveInstanceState(outState: Bundle) {
		outState.putString("selected_date", selected_date.toString())
		outState.putBoolean("makeups_open", makeups_open)
		outState.putBoolean("tasks_open", tasks_open)
		outState.putBoolean("ai_open", ai_open)
		outState.putString("export_payload", export_payload)
		outState.putString("ai_export_payload", ai_export_payload)
		rag_import_options?.let { options ->
			outState.putString("rag_subject", options.subject)
			outState.putString("rag_category", options.category)
			outState.putString("rag_semester", options.semester)
		}
		outState.putString("campus_page", campus.page?.name)
		outState.putString("campus_download", campus.pending_download)
		outState.putString("campus_download_source", campus.pending_source)
		super.onSaveInstanceState(outState)
	}



	override fun onStart() {
		super.onStart()
		foreground = true
		shake_sensor.getDefaultSensor(android.hardware.Sensor.TYPE_ACCELEROMETER)?.let { shake_sensor.registerListener(shake_listener,it,android.hardware.SensorManager.SENSOR_DELAY_UI) }
		if (!settings_open && terminal_screen == null) apply_palette()
		check_for_updates(false)
		clock.removeCallbacks(tick)
		clock.postDelayed(tick, 60000L)
		preferences(this).registerOnSharedPreferenceChangeListener(listener)
		render_widgets(this)
		if (terminal_screen != null) cat.set_active(cats_enabled(this))
		else if (settings_open) update_settings_status() else render_schedule()
	}



	override fun onStop() {
		if (settings_open) settings_commit?.invoke()
		foreground = false
		shake_sensor.unregisterListener(shake_listener)
		clock.removeCallbacks(tick)
		heart_flight.cancel()
		cat.set_active(false)
		preferences(this).unregisterOnSharedPreferenceChangeListener(listener)
		super.onStop()
	}



	override fun onDestroy() {
		heart_flight.cancel()
		cat.release()
		browse_executor.shutdownNow()
		campus.executor.shutdownNow()
		ai_render_scope.cancel()
		super.onDestroy()
	}



	@Suppress("DEPRECATION")
	override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
		super.onActivityResult(requestCode, resultCode, data)
		finish_personal_image(requestCode, resultCode, data)
		finish_ai_attachment(requestCode, resultCode, data)
		finish_rag_import(requestCode, resultCode, data)
		finish_export(requestCode, resultCode, data)
		finish_ai_export(requestCode, resultCode, data)
		finish_icon_action(requestCode, resultCode, data)
		finish_material_download(requestCode, resultCode, data)
	}



	override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults)
		if (requestCode in 200..202 && grantResults.firstOrNull() == android.content.pm.PackageManager.PERMISSION_GRANTED)
			org.example.rsreuwidget.workers.request_reminder_check(this)
	}



	override fun onNewIntent(intent: Intent) {
		super.onNewIntent(intent)
		setIntent(intent)
		if (intent.getBooleanExtra("open_tasks", false)) {
			ai_open = false
			if (terminal_screen != null) close_terminal()
			settings_open = false
			campus.page = null
			makeups_open = false
			browse_mode = null
			tasks_open = true
			render_schedule()
			scroll.post { scroll.scrollTo(0, 0) }
		} else {
			val date = intent.getStringExtra("open_schedule_date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return
			ai_open = false
			if (terminal_screen != null) close_terminal()
			settings_open = false
			selected_date = date
			switch_browse(null)
			scroll.post { scroll.scrollTo(0, 0) }
		}
	}



	internal fun cancel_navigation_swipe() { navigation_swipe.cancel() }

	override fun dispatchTouchEvent(event: MotionEvent): Boolean {
		if (navigation_swipe.matches(event) && hasWindowFocus()) {
			val cancel = MotionEvent.obtain(event)
			cancel.action = MotionEvent.ACTION_CANCEL
			try { super.dispatchTouchEvent(cancel) } finally { cancel.recycle() }
			open_navigation_menu()
			return true
		}
		return super.dispatchTouchEvent(event)
	}



	@Suppress("DEPRECATION")
	override fun onBackPressed() {
		if (terminal_screen != null) {
			if (terminal_screen?.stop_matrix() != true) close_terminal()
		} else if (settings_open) {
			settings_commit?.invoke()
			settings_commit = null
			settings_open = false
			render_schedule()
		} else if (ai_open) {
			ai_open = false
			ai_chat_error = ""
			render_schedule()
		} else if (campus.page != null || makeups_open || tasks_open || browse_mode != null) {
			switch_browse(null)
		} else super.onBackPressed()
	}
}
