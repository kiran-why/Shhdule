package org.example.rsreuwidget.ui

import org.example.rsreuwidget.settings.background_enabled
import org.example.rsreuwidget.pets.heart_score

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
	root.setBackgroundColor(palette.background)
	desert_cactus.visibility = if (palette == ScheduleTheme.DESERT && background_enabled(this)) View.VISIBLE else View.GONE
	if (palette == ScheduleTheme.SOFTPAW && background_enabled(this)) scroll.background = SoftpawBackground(this)
	else if (palette == ScheduleTheme.SHHWARE && background_enabled(this)) scroll.background = shhware_background(this)
	else if (background_enabled(this) && palette.name in listOf("JUNGLE","AQUATIC","WINTER","SPACE","DESERT")) {
		scroll.setBackgroundColor(android.graphics.Color.TRANSPARENT)
		root.background = org.example.rsreuwidget.themes.SceneBackground(this, palette)
	} else scroll.setBackgroundColor(palette.background)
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
			(drawable as? android.graphics.drawable.BitmapDrawable)?.isFilterBitmap = false
			setPadding(dp(14), dp(14), dp(14), dp(14))
			scaleType = ImageView.ScaleType.FIT_CENTER
			contentDescription = tr(this@theme_footer, "Paw", "Лапка", "Patte")
			isFocusable = true
			isClickable = true
			on_hold = { heart_flight.hold(this, cat) }
			on_release = { heart_flight.release_hold() }
			on_cancel = { heart_flight.cancel_hold() }
		}
		content.addView(paw, LinearLayout.LayoutParams(dp(100), dp(100)).apply { gravity = Gravity.CENTER_HORIZONTAL })
		val score = text("", 12f, muted).apply { gravity = Gravity.CENTER }
		fun update_score(count: Int) { score.text = tr(this, "Hearts caught this week: $count", "Поймано сердечек за неделю: $count", "Cœurs attrapés cette semaine : $count") }
		update_score(heart_score(this))
		heart_flight.on_catch = { update_score(it) }
		content.addView(score)

	} else if (palette == ScheduleTheme.SHHWARE) {
		val terminal = ImageView(this).apply {
			setImageResource(R.drawable.terminal_shhware)
			(drawable as? android.graphics.drawable.BitmapDrawable)?.isFilterBitmap = false
			setColorFilter(palette.primary)
			scaleType = ImageView.ScaleType.FIT_CENTER
			setPadding(dp(8), 0, dp(8), 0)
			isFocusable = true
			setOnClickListener { open_terminal() }
			contentDescription = tr(this@theme_footer, "Open terminal", "Открыть терминал", "Ouvrir le terminal")
		}
		content.addView(terminal, LinearLayout.LayoutParams(dp(80), dp(44)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(8) })
	} else {
		content.addView(command(tr(this, "Day overview", "Сводка дня", "Résumé de la journée"), true) {
			show_day_overview()
		}, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(8) })
	}
}
