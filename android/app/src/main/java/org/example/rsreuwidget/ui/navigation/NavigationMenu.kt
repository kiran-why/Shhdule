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
		"ai" -> R.drawable.pixel_ai_assistant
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



private data class NavigationMenuEntry(
	val key: String,
	val section: Int,
	val icon: Int,
	val active: Boolean,
	val settings_item: Boolean,
	val dialog_only: Boolean,
	val action: () -> Unit
)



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
			setPadding(dp(12), dp(3), dp(30), dp(if (id == 4) 8 else 20))
		}
	}
	fun separator(parent: LinearLayout, margin: Int, bottom_margin: Int = 8) {
		parent.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply {
			setMargins(0, dp(margin), 0, dp(bottom_margin))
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
		panel.addView(header)

	val names = menu_names()
	val student_icons = pixel_icons_enabled()
	val entries = mutableListOf<NavigationMenuEntry>()
	fun item(section_id: Int, icon: Int, key: String, active: Boolean = false,
		settings_item: Boolean = false, dialog_only: Boolean = false, action: () -> Unit) {
		entries.add(NavigationMenuEntry(key, section_id, icon, active, settings_item, dialog_only, action))
	}
	if (org.example.rsreuwidget.campus.menu_section_enabled(this, "groups"))
		item(1, R.drawable.navigation_groups, "groups", !settings_open && !makeups_open && !tasks_open && !ai_open && campus.page == null && browse_mode == null) {
			switch_browse(null)
		}
	if (settings(this).university == "rsreu") {
		if (org.example.rsreuwidget.campus.menu_section_enabled(this, "teachers"))
			item(1, R.drawable.navigation_teachers, "teachers", !settings_open && browse_mode == BrowseMode.TEACHER) { switch_browse(BrowseMode.TEACHER) }
		if (org.example.rsreuwidget.campus.menu_section_enabled(this, "rooms"))
			item(1, R.drawable.navigation_rooms, "rooms", !settings_open && browse_mode == BrowseMode.ROOM) { switch_browse(BrowseMode.ROOM) }
	}
	if (settings(this).university == "rsreu" && CampusPage.values().any {
		it != CampusPage.GAMES && org.example.rsreuwidget.campus.campus_page_enabled(this, it)
	}) {
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.ATTESTATION))
			item(2, R.drawable.navigation_attestation, "attestation", !settings_open && campus.page == CampusPage.ATTESTATION) { open_campus(CampusPage.ATTESTATION) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.LIBRARY))
			item(2, R.drawable.navigation_library, "library", !settings_open && campus.page == CampusPage.LIBRARY) { open_campus(CampusPage.LIBRARY) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.CONTACTS))
			item(2, R.drawable.navigation_contacts, "contacts", !settings_open && campus.page == CampusPage.CONTACTS) { open_campus(CampusPage.CONTACTS) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.MAP))
			item(2, R.drawable.navigation_rooms, "map", !settings_open && campus.page == CampusPage.MAP) { open_campus(CampusPage.MAP) }
	}
	if (org.example.rsreuwidget.campus.menu_section_enabled(this, "makeups"))
		item(3, R.drawable.navigation_makeups, "makeups", !settings_open && makeups_open) {
			browse_mode = null
			tasks_open = false
			settings_open = false
			campus.page = null
			makeups_open = true
			finished_expanded = false
			render_schedule()
		}
	if (org.example.rsreuwidget.campus.menu_section_enabled(this, "tasks"))
		item(3, R.drawable.navigation_tasks, "tasks", !settings_open && tasks_open) {
			browse_mode = null
			makeups_open = false
			settings_open = false
			campus.page = null
			tasks_open = true
			render_schedule()
		}
	if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.GAMES))
		item(4, R.drawable.navigation_games, "games", campus.page == CampusPage.GAMES) { open_campus(CampusPage.GAMES) }
	if (org.example.rsreuwidget.campus.menu_section_enabled(this, "ai"))
		item(5, R.drawable.navigation_ai, "ai", !settings_open && ai_open) {
			ai_open = true
			makeups_open = false
			tasks_open = false
			browse_mode = null
			campus.page = null
			render_schedule()
			scroll.post { if (ai_open) scroll.fullScroll(View.FOCUS_DOWN) }
		}
	if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.QA))
		item(5, R.drawable.navigation_qa, "qa", !settings_open && campus.page == CampusPage.QA) { open_campus(CampusPage.QA) }
	item(6, R.drawable.navigation_settings, "settings", settings_open, settings_item = true) { render_settings() }

	fun render_item(entry_data: NavigationMenuEntry): LinearLayout {
		val label = names.getValue(entry_data.key)
		val color = if (entry_data.active && palette.name == "CUSTOM") palette.on_selected else palette.primary
		val entry = row().apply {
			minimumHeight = dp(if (fullscreen) 44 else 38)
			setPadding(dp(4), dp(2), dp(4), dp(2))
			isSelected = entry_data.active
			if (entry_data.active) setBackgroundColor(selection_background())
			isClickable = true
			isFocusable = true
			contentDescription = label
			setOnClickListener {
				dialog.dismiss()
				if (entry_data.dialog_only) { entry_data.action(); return@setOnClickListener }
				if (entry_data.settings_item && settings_open) return@setOnClickListener
				if (terminal_screen != null) close_terminal()
				if (!entry_data.settings_item) campus.page = null
				if (!entry_data.settings_item) ai_open = false
				if (settings_open) { settings_commit?.invoke(); settings_commit = null }
				settings_open = false
				free_rooms_requested = false
				entry_data.action()
			}
		}
		entry.addView(text(if (entry_data.active) action_marker(this) else " ", 14f, color), LinearLayout.LayoutParams(dp(18), -2))
		val custom_icon = org.example.rsreuwidget.themes.custom_theme_icon(this, palette.custom_icons[entry_data.key], dp(24))
		val student_icon = if (student_icons) student_menu_icon(entry_data.key, color) else null
		entry.addView(ImageView(this).apply {
			if (custom_icon != null) {
				setImageDrawable(custom_icon)
				setPadding(dp(2), dp(4), dp(2), dp(4))
			} else if (student_icon != null) {
				setImageDrawable(student_icon)
				when (entry_data.key) {
					"settings" -> setPadding(dp(2), dp(5), dp(2), dp(5))
					else -> setPadding(dp(2), dp(4), dp(2), dp(4))
				}
			} else {
				setImageResource(entry_data.icon)
				setColorFilter(color)
				setPadding(dp(4), dp(8), dp(4), dp(8))
			}
			scaleType = ImageView.ScaleType.FIT_CENTER
			importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
		}, LinearLayout.LayoutParams(dp(28), dp(32)).apply { marginEnd = dp(6) })
		entry.addView(text(label, 14f, color), LinearLayout.LayoutParams(0, -2, 1f))
		return entry
	}

	val order_index = menu_order().withIndex().associate { it.value to it.index }
	val ordered_entries = entries.sortedBy { order_index[it.key] ?: Int.MAX_VALUE }
	val navigation = column()
	var current_section = -1
	var current_group: LinearLayout? = null
	for (entry in ordered_entries) {
		if (entry.section != current_section) {
			current_group?.let {
				if (!drip) separator(navigation, if (entry.section == 6) 8 else 4, if (entry.section == 6) 10 else 4)
				navigation.addView(it, LinearLayout.LayoutParams(-1, -2).apply {
					if (drip && current_section >= 0) topMargin = dp(2)
				})
			}
			current_section = entry.section
			current_group = section(current_section)
		}
		current_group?.addView(render_item(entry), LinearLayout.LayoutParams(-1, -2))
	}
	current_group?.let { navigation.addView(it, LinearLayout.LayoutParams(-1, -2)) }
	val scroller = ScrollView(this).apply {
		isFillViewport = false
		addView(navigation)
	}
	panel.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))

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
