package org.example.rsreuwidget.ui

import org.example.rsreuwidget.campus.CampusPage
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseMode
import org.example.rsreuwidget.settings.settings
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.terminal.close_terminal

internal fun MainActivity.open_navigation_menu() {
	val swipe = NavigationSwipe(dp(64).toFloat(), dp(16).toFloat(), -1)
	val dialog = object : Dialog(this@open_navigation_menu) {
		override fun dispatchTouchEvent(event: MotionEvent): Boolean {
			if (swipe.matches(event)) {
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
	val panel = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		background = LayerDrawable(arrayOf(ColorDrawable(palette.muted), ColorDrawable(palette.background))).apply {
			val stroke = dp(1).coerceAtLeast(1)
			setLayerInset(1, 0, stroke, stroke, stroke)
		}
		setPadding(dp(12), dp(12), dp(12), dp(12))
	}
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
	panel.addView(heading, LinearLayout.LayoutParams(-1, dp(44)))
	panel.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply {
		bottomMargin = dp(8)
	})
	val navigation = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	val scroller = ScrollView(this).apply { addView(navigation) }
	panel.addView(scroller, LinearLayout.LayoutParams(-1, 0, 1f))

	fun item(parent: LinearLayout, icon: Int, label: String, active: Boolean = false, settings_item: Boolean = false, action: () -> Unit) {
		val color = if (active && palette.name == "CUSTOM") palette.on_selected else palette.primary
		val entry = row().apply {
			minimumHeight = dp(38)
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
		entry.addView(ImageView(this).apply {
			setImageResource(icon)
			setColorFilter(color)
			setPadding(dp(4), dp(8), dp(4), dp(8))
			scaleType = ImageView.ScaleType.FIT_CENTER
			importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
		}, LinearLayout.LayoutParams(dp(28), dp(32)).apply { marginEnd = dp(6) })
		entry.addView(text(label, 14f, color), LinearLayout.LayoutParams(0, -2, 1f))
		parent.addView(entry, LinearLayout.LayoutParams(-1, -2))
	}
	fun separator(parent: LinearLayout) {
		parent.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply {
			setMargins(0, dp(8), 0, dp(8))
		})
	}
	if (org.example.rsreuwidget.campus.menu_section_enabled(this, "groups")) item(navigation, R.drawable.navigation_groups, tr(this, "Groups", "Группы", "Groupes"), !settings_open && !makeups_open && !tasks_open && campus.page == null && browse_mode == null) {
		switch_browse(null)
	}
	if (settings(this).university == "rsreu") {
		if (org.example.rsreuwidget.campus.menu_section_enabled(this, "teachers")) item(navigation, R.drawable.navigation_teachers, tr(this, "Teachers", "Преподаватели", "Enseignants"), !settings_open && browse_mode == BrowseMode.TEACHER) { switch_browse(BrowseMode.TEACHER) }
		if (org.example.rsreuwidget.campus.menu_section_enabled(this, "rooms")) item(navigation, R.drawable.navigation_rooms, tr(this, "Rooms", "Аудитории", "Salles"), !settings_open && browse_mode == BrowseMode.ROOM) { switch_browse(BrowseMode.ROOM) }
	}
	if (settings(this).university == "rsreu" && CampusPage.values().any { it != CampusPage.GAMES && org.example.rsreuwidget.campus.campus_page_enabled(this, it) }) {
		separator(navigation)
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.ATTESTATION)) item(navigation, R.drawable.navigation_attestation, campus_label(CampusPage.ATTESTATION), !settings_open && campus.page == CampusPage.ATTESTATION) { open_campus(CampusPage.ATTESTATION) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.LIBRARY)) item(navigation, R.drawable.navigation_library, campus_label(CampusPage.LIBRARY), !settings_open && campus.page == CampusPage.LIBRARY) { open_campus(CampusPage.LIBRARY) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.CONTACTS)) item(navigation, R.drawable.navigation_contacts, campus_label(CampusPage.CONTACTS), !settings_open && campus.page == CampusPage.CONTACTS) { open_campus(CampusPage.CONTACTS) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.MAP)) item(navigation, R.drawable.navigation_rooms, campus_label(CampusPage.MAP), !settings_open && campus.page == CampusPage.MAP) { open_campus(CampusPage.MAP) }
		if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.QA)) item(navigation, R.drawable.navigation_library, campus_label(CampusPage.QA), !settings_open && campus.page == CampusPage.QA) { open_campus(CampusPage.QA) }
	}
	separator(navigation)
	if (org.example.rsreuwidget.campus.menu_section_enabled(this, "makeups")) item(navigation, R.drawable.navigation_makeups, tr(this, "Make-up classes", "Отработки", "Rattrapages"), !settings_open && makeups_open) {
		browse_mode = null
		tasks_open = false
		settings_open = false
		campus.page = null
		makeups_open = true
		finished_expanded = false
		render_schedule()
	}
	if (org.example.rsreuwidget.campus.menu_section_enabled(this, "tasks")) item(navigation, R.drawable.navigation_tasks, tr(this, "Tasks", "Задачи", "Tâches"), !settings_open && tasks_open) {
		browse_mode = null
		makeups_open = false
		settings_open = false
		campus.page = null
		tasks_open = true
		render_schedule()
	}
	if (org.example.rsreuwidget.campus.campus_page_enabled(this, CampusPage.GAMES)) {
		separator(navigation)
		item(navigation, R.drawable.navigation_games, campus_label(CampusPage.GAMES), campus.page == CampusPage.GAMES) { open_campus(CampusPage.GAMES) }
	}
	separator(panel)
	item(panel, R.drawable.navigation_settings, tr(this, "Settings", "Настройки", "Paramètres"), settings_open, settings_item = true) { render_settings() }
	dialog.setContentView(panel)
	dialog.setCanceledOnTouchOutside(true)
	dialog.window?.apply {
		setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
		setGravity(Gravity.LEFT or Gravity.TOP)
		addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
		setDimAmount(0.45f)
		setWindowAnimations(R.style.NavigationDrawerAnimation)
	}
	dialog.show()
	dialog.window?.setLayout(minOf(dp(300), (resources.displayMetrics.widthPixels * 0.82f).toInt()), -1)
}
