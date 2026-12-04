package org.example.rsreuwidget.ui

import org.example.rsreuwidget.campus.CampusPage
import android.app.Dialog
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseMode
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.terminal.close_terminal

private fun MainActivity.student_menu_icon(key: String, ink: Int): BitmapDrawable? {
	val resource = when (key) {
		"groups" -> R.drawable.student_menu_groups
		"teachers" -> R.drawable.student_menu_teachers
		"rooms" -> R.drawable.student_menu_rooms
		"attestation" -> R.drawable.student_menu_gradebook
		"library" -> R.drawable.student_menu_library
		"contacts" -> R.drawable.student_menu_contacts
		"map" -> R.drawable.student_menu_campus_map
		"qa" -> R.drawable.student_menu_qa
		"makeups" -> R.drawable.student_menu_makeups
		"tasks" -> R.drawable.student_menu_tasks
		"games" -> R.drawable.student_menu_games
		"settings" -> R.drawable.student_menu_settings
		else -> return null
	}
	val source = BitmapFactory.decodeResource(resources, resource) ?: return null
	val pixels = IntArray(source.width * source.height)
	source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)

	// New icons are alpha masks. Use the current foreground color for every visible pixel.
	for (index in pixels.indices) {
		val pixel = pixels[index]
		if (Color.alpha(pixel) == 0) continue
		pixels[index] = Color.argb(Color.alpha(pixel) * Color.alpha(ink) / 255, Color.red(ink), Color.green(ink), Color.blue(ink))
	}

	val bitmap = Bitmap.createBitmap(pixels, source.width, source.height, Bitmap.Config.ARGB_8888)
	return BitmapDrawable(resources, bitmap).apply { isFilterBitmap = false }
}



internal fun MainActivity.open_navigation_menu() {
	val fullscreen = fullscreen_menu(this)
	val swipe = NavigationSwipe(dp(64).toFloat(), dp(16).toFloat(), -1)
	val dialog = object : Dialog(this@open_navigation_menu,
		if (fullscreen) R.style.FullscreenNavigationMenu else 0) {
		override fun dispatchTouchEvent(event: MotionEvent): Boolean {
			if (!fullscreen && swipe.matches(event)) {
				val cancel = MotionEvent.obtain(event)
				cancel.action = MotionEvent.ACTION_CANCEL
				try { super.dispatchTouchEvent(cancel) } finally { cancel.recycle() }
				dismiss()
				return true
			}
			return super.dispatchTouchEvent(event)
		}
	}
	dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
	val style = menu_style(this)
	val drip = !fullscreen && style == MenuStyle.DRIP
	fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	val panel = column().apply {
		if (!drip) {
			background = if (fullscreen) ColorDrawable(palette.background) else menu_shape(style)
			val padding = dp(if (fullscreen) 16 else 12)
			setPadding(padding, dp(12), padding, dp(12))
		}
	}
	fun section(id: Int) = column().apply {
		if (drip) {
			background = menu_shape(style, fragment = id)
			setPadding(dp(12), dp(3), dp(30), dp(20))
		}
	}
	fun separator(parent: LinearLayout, margin: Int) {
		parent.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply {
			setMargins(0, dp(margin), 0, dp(8))
		})
	}
	val header = section(0)
	val heading = row().apply { setPadding(dp(12), 0, 0, 0) }
	heading.addView(text(tr(this, "Menu", "Меню", "Menu"), 16f), LinearLayout.LayoutParams(0, -2, 1f))
	heading.addView(ImageView(this).apply {
		setImageResource(R.drawable.makeup_delete)
		setColorFilter(palette.primary)
		setPadding(dp(12), dp(12), dp(12), dp(12))
		scaleType = ImageView.ScaleType.FIT_CENTER
		contentDescription = tr(this@open_navigation_menu, "Close menu", "Закрыть меню", "Fermer le menu")
		isFocusable = true
		setOnClickListener { dialog.dismiss() }
	}, LinearLayout.LayoutParams(dp(44), dp(44)))
	header.addView(heading, LinearLayout.LayoutParams(-1, dp(44)))
	if (!drip) separator(header, 0)
	panel.addView(header)

	val schedule = section(1)
	val services = section(2)
	val personal = section(3)
	val games = section(4)
	val system = section(5)
	val names = menu_names()
	val student_icons = preferences(this).getBoolean("student_menu_icons", true)
	fun item(parent: LinearLayout, icon: Int, key: String, active: Boolean = false, settings_item: Boolean = false, action: () -> Unit) {
		val label = names.getValue(key)
		val color = if (active && palette.name == "CUSTOM") palette.on_selected else palette.primary
		val entry = row().apply {
			minimumHeight = dp(if (fullscreen) 44 else 38)
			setPadding(dp(4), dp(2), dp(4), dp(2))
			isSelected = active
			if (active) setBackgroundColor(selection_background())
			isClickable = true
			isFocusable = true
			contentDescription = label
			setOnClickListener {
				dialog.dismiss()
				if (settings_item && settings_open) return@setOnClickListener
				if (terminal_screen != null) close_terminal()
				if (!settings_item) campus.page = null
				if (settings_open) { settings_commit?.invoke(); settings_commit = null }
				settings_open = false
				free_rooms_requested = false
				action()
			}
		}
		entry.addView(text(if (active) "▸" else " ", 14f, color), LinearLayout.LayoutParams(dp(18), -2))
		val student_icon = if (student_icons) student_menu_icon(key, color) else null
		entry.addView(ImageView(this).apply {
			if (student_icon != null) {
				setImageDrawable(student_icon)
				setPadding(dp(2), dp(4), dp(2), dp(4))
			} else {
				setImageResource(icon)
				setColorFilter(color)
				setPadding(dp(4), dp(8), dp(4), dp(8))
			}
			scaleType = ImageView.ScaleType.FIT_CENTER
			importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
		}, LinearLayout.LayoutParams(dp(28), dp(32)).apply { marginEnd = dp(6) })
		entry.addView(text(label, 14f, color), LinearLayout.LayoutParams(0, -2, 1f))
		parent.addView(entry, LinearLayout.LayoutParams(-1, -2))
	}
	if (org.example.rsreuwidget.campus.menu_section_enabled(this, "groups")) item(schedule, R.drawable.navigation_groups, "groups", !settings_open && !makeups_open && !tasks_open && campus.page == null && browse_mode == null) {
		switch_browse(null)
	}
	if (settings(this).university == "rsreu") {
		if (org.example.rsreuwidget.campus.menu_section_enabled(this, "teachers")) item(schedule, R.drawable.navigation_teachers, "teachers", !settings_open && browse_mode == BrowseMode.TEACHER) { switch_browse(BrowseMode.TEACHER) }
		if (org.example.rsreuwidget.campus.menu_section_enabled(this, "rooms")) item(schedule, R.drawable.navigation_rooms, "rooms", !settings_open && browse_mode == BrowseMode.ROOM) { switch_browse(BrowseMode.ROOM) }
	}
	if (settings(this).university == "rsreu" && CampusPage.values().any { it != CampusPage.GAMES && org.example.rsreuwidget.campus.campus_page_enabled(this, it) }) {
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.ATTESTATION)) item(services, R.drawable.navigation_attestation, "attestation", !settings_open && campus.page == CampusPage.ATTESTATION) { open_campus(CampusPage.ATTESTATION) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.LIBRARY)) item(services, R.drawable.navigation_library, "library", !settings_open && campus.page == CampusPage.LIBRARY) { open_campus(CampusPage.LIBRARY) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.CONTACTS)) item(services, R.drawable.navigation_contacts, "contacts", !settings_open && campus.page == CampusPage.CONTACTS) { open_campus(CampusPage.CONTACTS) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.MAP)) item(services, R.drawable.navigation_rooms, "map", !settings_open && campus.page == CampusPage.MAP) { open_campus(CampusPage.MAP) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.QA)) item(services, R.drawable.navigation_library, "qa", !settings_open && campus.page == CampusPage.QA) { open_campus(CampusPage.QA) }
	}
	if (org.example.rsreuwidget.campus.menu_section_enabled(this, "makeups")) item(personal, R.drawable.navigation_makeups, "makeups", !settings_open && makeups_open) {
		browse_mode = null
		tasks_open = false
		settings_open = false
		campus.page = null
		makeups_open = true
		finished_expanded = false
		render_schedule()
	}
	if (org.example.rsreuwidget.campus.menu_section_enabled(this, "tasks")) item(personal, R.drawable.navigation_tasks, "tasks", !settings_open && tasks_open) {
		browse_mode = null
		makeups_open = false
		settings_open = false
		campus.page = null
		tasks_open = true
		render_schedule()
	}
	if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.GAMES)) {
		item(games, R.drawable.navigation_games, "games", campus.page == CampusPage.GAMES) { open_campus(CampusPage.GAMES) }
	}
	item(system, R.drawable.navigation_settings, "settings", settings_open, settings_item = true) { render_settings() }
	val groups = listOf(schedule, services, personal, games).filter { it.childCount > 0 }
	if (groups.isNotEmpty()) {
		val navigation = column()
		for ((index, group) in groups.withIndex()) {
			if (!drip && index > 0) separator(navigation, 8)
			val params = LinearLayout.LayoutParams(-1, -2).apply {
				if (drip && index > 0) topMargin = dp(2)
				if (drip && group === groups.last()) weight = 1f
			}
			navigation.addView(group, params)
		}
		val scroller = ScrollView(this).apply {
			isFillViewport = drip
			if (drip) isVerticalScrollBarEnabled = false
			addView(navigation)
		}
		panel.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f).apply {
			if (drip) setMargins(0, dp(2), 0, dp(2))
		})
		if (!drip) separator(panel, 8)
		panel.addView(system)
	} else {
		system.gravity = Gravity.BOTTOM
		panel.addView(system, LinearLayout.LayoutParams(-1, 0, 1f).apply { if (drip) topMargin = dp(2) })
	}
	if (fullscreen) {
		val horizontal = dp(16)
		val vertical = dp(12)
		panel.setOnApplyWindowInsetsListener { view, insets ->
			if (Build.VERSION.SDK_INT >= 30) {
				val safe = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
				view.setPadding(horizontal + safe.left, vertical + safe.top,
					horizontal + safe.right, vertical + safe.bottom)
			} else {
				@Suppress("DEPRECATION")
				view.setPadding(horizontal + insets.systemWindowInsetLeft, vertical + insets.systemWindowInsetTop,
					horizontal + insets.systemWindowInsetRight, vertical + insets.systemWindowInsetBottom)
			}
			insets
		}
	}
	dialog.setContentView(panel)
	dialog.setCanceledOnTouchOutside(!fullscreen)
	dialog.window?.apply {
		if (fullscreen) {
			setBackgroundDrawable(ColorDrawable(palette.background))
			setGravity(Gravity.TOP or Gravity.CENTER_HORIZONTAL)
			clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
			setWindowAnimations(0)
			configure_fullscreen_menu(this, palette.light_system_bars)
		} else {
			setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
			setGravity(Gravity.LEFT or Gravity.TOP)
			addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
			setDimAmount(0.45f)
			setWindowAnimations(R.style.NavigationDrawerAnimation)
		}
	}
	dialog.show()
	val width = if (fullscreen) -1 else minOf(dp(300), (resources.displayMetrics.widthPixels * 0.82f).toInt())
	dialog.window?.setLayout(width, -1)
	if (fullscreen) panel.requestApplyInsets()
}



@Suppress("DEPRECATION")
private fun configure_fullscreen_menu(window: Window, light_bars: Boolean) {
	window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
	window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS or WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION)
	window.statusBarColor = Color.TRANSPARENT
	window.navigationBarColor = Color.TRANSPARENT
	if (Build.VERSION.SDK_INT >= 29) {
		window.isStatusBarContrastEnforced = false
		window.isNavigationBarContrastEnforced = false
	}
	if (Build.VERSION.SDK_INT >= 28) {
		window.attributes = window.attributes.apply {
			layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30)
				WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
			else WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
		}
	}
	if (Build.VERSION.SDK_INT >= 30) {
		window.setDecorFitsSystemWindows(false)
		val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
		window.insetsController?.setSystemBarsAppearance(if (light_bars) mask else 0, mask)
	} else {
		val light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
		val layout = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
		window.decorView.systemUiVisibility = layout or (if (light_bars) light else 0)
	}
}
