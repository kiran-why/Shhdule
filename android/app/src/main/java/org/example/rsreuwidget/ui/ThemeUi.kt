package org.example.rsreuwidget.ui

import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.effects.PawButton
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.terminal.open_terminal
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.themes.SoftpawBackground
import org.example.rsreuwidget.themes.schedule_theme

@Suppress("DEPRECATION")
internal fun MainActivity.apply_palette() {
	palette = schedule_theme(this)
	if (palette == ScheduleTheme.SOFTPAW) scroll.background = SoftpawBackground(this)
	else scroll.setBackgroundColor(palette.background)
	window.statusBarColor = palette.background
	window.navigationBarColor = palette.background
	val light_flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
	val flags = window.decorView.systemUiVisibility
	window.decorView.systemUiVisibility = if (palette.light_system_bars) flags or light_flags else flags and light_flags.inv()
}



internal fun MainActivity.theme_footer() {
	if (palette == ScheduleTheme.SOFTPAW) {
		val paw = PawButton(this).apply {
			setImageResource(R.drawable.theme_paw_button)
			setPadding(dp(14), dp(14), dp(14), dp(14))
			scaleType = ImageView.ScaleType.FIT_CENTER
			contentDescription = tr(this@theme_footer, "Paw", "Лапка")
			isFocusable = true
			setOnClickListener {
				flash()
				heart_flight.launch(this, cat)
			}
		}
		content.addView(paw, LinearLayout.LayoutParams(dp(100), dp(100)).apply { gravity = Gravity.CENTER_HORIZONTAL })
	} else if (palette == ScheduleTheme.SHHWARE) {
		val terminal = command(">_") { open_terminal() }.apply {
			textSize = 32f
			contentDescription = tr(this@theme_footer, "Open terminal", "Открыть терминал")
		}
		content.addView(terminal, LinearLayout.LayoutParams(dp(100), dp(80)).apply { gravity = Gravity.CENTER_HORIZONTAL })
	} else {
		content.addView(command(tr(this, "Day overview", "Сводка дня"), true) {
			show_day_overview()
		}, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(8) })
	}
}
