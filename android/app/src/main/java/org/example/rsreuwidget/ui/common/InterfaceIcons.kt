package org.example.rsreuwidget.ui

import android.content.Context
import android.view.View
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.themes.schedule_theme

internal fun MainActivity.pixel_icons_enabled(): Boolean = if (palette == ScheduleTheme.RSREU)
	preferences(this).getBoolean("rsreu_pixel_icons", false)
else preferences(this).getBoolean("student_menu_icons", true)



internal fun MainActivity.interface_icon(pixel: Int, classic: Int): Int = if (pixel_icons_enabled()) pixel else classic



internal fun pixel_icons_enabled(context: Context): Boolean {
	val theme = schedule_theme(context)
	val prefs = preferences(context)
	return if (theme == ScheduleTheme.RSREU) prefs.getBoolean("rsreu_pixel_icons", false)
		else prefs.getBoolean("student_menu_icons", true)
}



internal fun action_marker(context: Context): String = if (pixel_icons_enabled(context)) "▸" else ">"



internal fun navigation_marker(context: Context, forward: Boolean): String = when {
	pixel_icons_enabled(context) && forward -> "▸"
	pixel_icons_enabled(context) -> "◂"
	forward -> ">"
	else -> "<"
}



internal fun collapse_marker(context: Context, expanded: Boolean): String = when {
	pixel_icons_enabled(context) && expanded -> "▴"
	pixel_icons_enabled(context) -> "▾"
	expanded -> "^"
	else -> "v"
}



internal enum class PageAction { REFRESH, TODAY, SOURCE }


internal fun MainActivity.page_action_icon(kind: PageAction, label: String, action: () -> Unit): android.widget.ImageView {
	val resource = when (kind) {
		PageAction.REFRESH -> interface_icon(org.example.rsreuwidget.R.drawable.pixel_schedule_refresh, org.example.rsreuwidget.R.drawable.navigation_refresh)
		PageAction.TODAY -> interface_icon(org.example.rsreuwidget.R.drawable.pixel_schedule_today, org.example.rsreuwidget.R.drawable.schedule_today)
		PageAction.SOURCE -> interface_icon(org.example.rsreuwidget.R.drawable.pixel_schedule_source, org.example.rsreuwidget.R.drawable.schedule_source)
	}
	return page_icon_button(resource, label, action, kind.name.lowercase(java.util.Locale.ROOT))
}



internal fun MainActivity.page_add_action(text: String, label: String, action: () -> Unit): View =
	if (pixel_icons_enabled() || palette.custom_icons.containsKey("add")) page_icon_button(org.example.rsreuwidget.R.drawable.pixel_action_add, label, action, "add")
	else command(text, action = action).apply { contentDescription = label }



private fun MainActivity.page_icon_button(resource: Int, label: String, action: () -> Unit, key: String): android.widget.ImageView =
	ai_toolbar_icon(resource, label, true, action).apply {
		minimumWidth = dp(44)
		minimumHeight = dp(44)
		// CENTER_INSIDE keeps a wide weighted cell from magnifying the icon.
		scaleType = android.widget.ImageView.ScaleType.CENTER_INSIDE
		// Match the 24 dp drawing area of the pixel navigation menu.
		val icon_size = dp(if (pixel_icons_enabled()) 24 else 20)
		val custom = org.example.rsreuwidget.themes.custom_theme_icon(this@page_icon_button, palette.custom_icons[key], dp(24))
		val original = drawable
		if (custom != null) {
			clearColorFilter()
			setImageDrawable(custom)
		} else if (original != null) {
			val bitmap = android.graphics.Bitmap.createBitmap(icon_size, icon_size, android.graphics.Bitmap.Config.ARGB_8888)
			original.setBounds(0, 0, icon_size, icon_size)
			original.draw(android.graphics.Canvas(bitmap))
			bitmap.density = resources.displayMetrics.densityDpi
			setImageDrawable(android.graphics.drawable.BitmapDrawable(resources, bitmap).apply { isFilterBitmap = false })
		}
		setPadding(0, dp(6), 0, dp(6))
	}
