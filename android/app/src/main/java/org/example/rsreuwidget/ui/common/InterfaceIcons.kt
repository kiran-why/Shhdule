package org.example.rsreuwidget.ui

import android.content.Context
import android.view.View
import android.view.Gravity
import android.view.ViewGroup
import android.graphics.drawable.ColorDrawable
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListPopupWindow
import org.example.rsreuwidget.R
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.themes.schedule_theme

internal fun MainActivity.pixel_icons_enabled(): Boolean = if (palette == ScheduleTheme.RSREU)
	preferences(this).getBoolean("rsreu_pixel_icons", false)
else preferences(this).getBoolean("student_menu_icons", true)



internal fun MainActivity.interface_icon(pixel: Int, classic: Int): Int = if (pixel_icons_enabled()) pixel else classic



internal fun MainActivity.action_icon_resource(resource: Int): Int {
	if (!pixel_icons_enabled()) return resource
	return when (resource) {
		org.example.rsreuwidget.R.drawable.makeup_delete -> org.example.rsreuwidget.R.drawable.pixel_action_cross
		org.example.rsreuwidget.R.drawable.action_overflow -> org.example.rsreuwidget.R.drawable.pixel_action_more_vertical
		org.example.rsreuwidget.R.drawable.makeup_edit -> org.example.rsreuwidget.R.drawable.pixel_action_pencil
		org.example.rsreuwidget.R.drawable.favorite_small,
		org.example.rsreuwidget.R.drawable.favorite_small_filled -> org.example.rsreuwidget.R.drawable.pixel_action_star
		org.example.rsreuwidget.R.drawable.material_open -> org.example.rsreuwidget.R.drawable.pixel_action_open
		org.example.rsreuwidget.R.drawable.task_check -> org.example.rsreuwidget.R.drawable.pixel_action_check
		org.example.rsreuwidget.R.drawable.navigation_exit -> org.example.rsreuwidget.R.drawable.pixel_action_exit
		else -> resource
	}
}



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



internal enum class PageAction { REFRESH, TODAY, SOURCE, EXIT }


internal fun MainActivity.page_action_icon(kind: PageAction, label: String, action: () -> Unit): android.widget.ImageView {
	val resource = when (kind) {
		PageAction.REFRESH -> interface_icon(org.example.rsreuwidget.R.drawable.pixel_schedule_refresh, org.example.rsreuwidget.R.drawable.navigation_refresh)
		PageAction.TODAY -> interface_icon(org.example.rsreuwidget.R.drawable.pixel_schedule_today, org.example.rsreuwidget.R.drawable.schedule_today)
		PageAction.EXIT -> interface_icon(org.example.rsreuwidget.R.drawable.pixel_action_exit, org.example.rsreuwidget.R.drawable.navigation_exit)
		PageAction.SOURCE -> interface_icon(org.example.rsreuwidget.R.drawable.pixel_schedule_source, org.example.rsreuwidget.R.drawable.schedule_source)
	}
	return page_icon_button(resource, label, action, kind.name.lowercase(java.util.Locale.ROOT))
}



internal fun MainActivity.page_add_action(text: String, label: String, action: () -> Unit): View =
	if (pixel_icons_enabled() || palette.custom_icons.containsKey("add")) page_icon_button(org.example.rsreuwidget.R.drawable.pixel_action_plus, label, action, "add")
	else command(text, action = action).apply { contentDescription = label }



private fun MainActivity.page_icon_button(resource: Int, label: String, action: () -> Unit, key: String): android.widget.ImageView =
	icon_button(resource, label, true, action).apply {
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


internal fun MainActivity.page_actions(primary: List<View>, more: List<Pair<String, () -> Unit>>): LinearLayout = row().apply {
	gravity = Gravity.END or Gravity.CENTER_VERTICAL
	for (action in primary) addView(action, LinearLayout.LayoutParams(dp(44), dp(44)))
	if (more.isNotEmpty()) addView(overflow_action(more), LinearLayout.LayoutParams(dp(44), dp(44)))
}



internal fun MainActivity.overflow_action(actions: List<Pair<String, () -> Unit>>, favorite: Pair<Boolean, () -> Unit>? = null): ImageView {
	val label = tr(this, "More actions", "Другие действия", "Autres actions")
	val items = actions.toMutableList()
	favorite?.let { (selected, toggle) ->
		items.add((if (selected) tr(this, "Remove favorite", "Убрать из избранного", "Retirer des favoris")
			else tr(this, "Add favorite", "Добавить в избранное", "Ajouter aux favoris")) to toggle)
	}
	val anchor = page_icon_button(action_icon_resource(R.drawable.action_overflow), label, {}, "overflow")
	anchor.layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
	anchor.setOnClickListener {
		if (items.isEmpty() || !anchor.isAttachedToWindow) return@setOnClickListener
		val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, items.map { it.first }) {
			override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
				text(action_label(items[position].first), 14f).apply {
					gravity = Gravity.START or Gravity.CENTER_VERTICAL
					minHeight = dp(44)
					setPadding(dp(12), dp(6), dp(12), dp(6))
				}
		}
		val popup = ListPopupWindow(this)
		popup.anchorView = anchor
		popup.setDropDownGravity(Gravity.END)
		popup.width = minOf(dp(280), resources.displayMetrics.widthPixels - dp(24))
		popup.isModal = true
		popup.setBackgroundDrawable(dropdown_window_background())
		popup.setListSelector(ColorDrawable(selection_background()))
		popup.setAdapter(adapter)
		popup.setOnItemClickListener { _, _, position, _ ->
			popup.dismiss()
			items[position].second()
		}
		val attachment = object : View.OnAttachStateChangeListener {
			override fun onViewAttachedToWindow(view: View) = Unit
			override fun onViewDetachedFromWindow(view: View) { popup.dismiss() }
		}
		popup.setOnDismissListener { anchor.removeOnAttachStateChangeListener(attachment) }
		anchor.addOnAttachStateChangeListener(attachment)
		popup.show()
	}
	return anchor
}
