package org.example.rsreuwidget.terminal

import org.example.rsreuwidget.settings.cats_enabled

import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.ui.render_schedule
import org.example.rsreuwidget.ui.switch_browse
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseMode

internal fun MainActivity.open_terminal() {
	if (terminal_screen != null || palette != ScheduleTheme.SHHWARE) return
	heart_flight.cancel()
	schedule_scroll_y = scroll.scrollY
	(cat.parent as? ViewGroup)?.removeView(cat)
	scroll.visibility = View.GONE
	ai_toolbar.visibility = View.GONE
	previous_soft_input_mode = window.attributes.softInputMode
	window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
	val screen = TerminalScreen(this, interface_font, cat, {
		if (org.example.rsreuwidget.settings.settings(this).university == "rsreu") {
			close_terminal()
			free_rooms_requested = true
			switch_browse(BrowseMode.ROOM)
		} else android.widget.Toast.makeText(this, "Room search is available for RSREU", android.widget.Toast.LENGTH_SHORT).show()
	}) { close_terminal() }
	terminal_screen = screen
	root.addView(screen, FrameLayout.LayoutParams(-1, -1))
	screen.requestApplyInsets()
	cat.set_active(foreground && cats_enabled(this))
}



internal fun MainActivity.close_terminal() {
	val screen = terminal_screen ?: return
	screen.hide_keyboard()
	(cat.parent as? ViewGroup)?.removeView(cat)
	root.removeView(screen)
	terminal_screen = null
	window.setSoftInputMode(previous_soft_input_mode)
	scroll.visibility = View.VISIBLE
	render_schedule()
	scroll.post { if (terminal_screen == null) scroll.scrollTo(0, schedule_scroll_y) }
}
