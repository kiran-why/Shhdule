package org.example.rsreuwidget.ui

import org.example.rsreuwidget.settings.background_enabled
import org.example.rsreuwidget.pets.heart_score

import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.effects.PawButton
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.terminal.open_terminal
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.themes.SoftpawBackground
import org.example.rsreuwidget.themes.ShhwareBackground
import org.example.rsreuwidget.themes.SceneBackground
import org.example.rsreuwidget.themes.shhware_eyes_enabled
import org.example.rsreuwidget.themes.shhware_web_enabled
import org.example.rsreuwidget.themes.schedule_theme
import org.example.rsreuwidget.themes.theme_choices

internal fun MainActivity.theme_background_drawable(for_menu: Boolean = false): Drawable {
	if (!background_enabled(this)) return ColorDrawable(palette.background)
	org.example.rsreuwidget.themes.custom_background(this, palette.background_image, palette.background)?.let { return it }
	return when {
		palette == ScheduleTheme.SOFTPAW -> SoftpawBackground(this)
		palette == ScheduleTheme.SHHWARE -> ShhwareBackground(this,
			draw_web = for_menu && shhware_web_enabled(this), draw_eyes = shhware_eyes_enabled(this))
		palette.name in listOf("JUNGLE", "AQUATIC", "WINTER", "SPACE", "DESERT") -> SceneBackground(this, palette)
		else -> ColorDrawable(palette.background)
	}
}

@Suppress("DEPRECATION")
internal fun MainActivity.apply_palette() {
	palette = schedule_theme(this)
	root.setBackgroundColor(palette.background)
	desert_cactus.visibility = if (palette == ScheduleTheme.DESERT && background_enabled(this)) View.VISIBLE else View.GONE
	val custom_image = if (background_enabled(this)) org.example.rsreuwidget.themes.custom_background(this, palette.background_image, palette.background) else null
	if (custom_image != null) {
		root.background = custom_image
		scroll.setBackgroundColor(Color.TRANSPARENT)
	} else if (palette == ScheduleTheme.SOFTPAW && background_enabled(this)) scroll.background = SoftpawBackground(this)
	else if (palette == ScheduleTheme.SHHWARE && background_enabled(this)) {
		root.background = ShhwareBackground(this, draw_web = false)
		scroll.setBackgroundColor(android.graphics.Color.TRANSPARENT)
		shhware_web_overlay.background = ShhwareBackground(this, draw_eyes = false, fill_background = false)
	}
	else if (background_enabled(this) && palette.name in listOf("JUNGLE","AQUATIC","WINTER","SPACE","DESERT")) {
		scroll.setBackgroundColor(android.graphics.Color.TRANSPARENT)
		root.background = org.example.rsreuwidget.themes.SceneBackground(this, palette)
	} else scroll.setBackgroundColor(palette.background)
	update_shhware_web_overlay()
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
	}
}



internal fun MainActivity.update_shhware_web_overlay() {
	val enabled = palette == ScheduleTheme.SHHWARE && background_enabled(this) && shhware_web_enabled(this)
	if (!enabled) {
		shhware_web_overlay.visibility = View.GONE
		shhware_web_overlay.translationY = 0f
		shhware_web_overlay.alpha = 1f
		return
	}
	val overlay_height = shhware_web_overlay.height.takeIf { it > 0 } ?: dp(104)
	val scroll_y = scroll.scrollY.coerceAtLeast(0)
	val progress = (scroll_y / overlay_height.toFloat()).coerceIn(0f, 1f)
	shhware_web_overlay.visibility = if (progress >= 1f) View.GONE else View.VISIBLE
	shhware_web_overlay.translationY = -scroll_y.toFloat().coerceAtMost(overlay_height.toFloat())
	shhware_web_overlay.alpha = 1f - progress * 0.08f
}



internal fun MainActivity.theme_dropdown(initial: String, on_select: (String) -> Unit): TextView {
	var selected = initial
	fun selected_label(): String = theme_choices(this).firstOrNull { it.first == selected }?.second?.label
		?: ScheduleTheme.SHHWARE.label
	val field = dropdown_field(selected_label())
	fun select(id: String) {
		selected = id
		field.text = action_label("${selected_label()}  ${collapse_marker(this, false)}")
		on_select(id)
	}
	field.setOnClickListener {
		val choices = theme_choices(this)
		val primary_ids = listOf("SHHWARE", "SOFTPAW", "RSREU")
		val primary = primary_ids.mapNotNull { id -> choices.firstOrNull { it.first == id } }
		val other = choices.filter { it.first !in primary_ids }
		val dialog = Dialog(this)
		dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
		val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
		val scroller = ScrollView(this).apply {
			background = dropdown_window_background()
			addView(panel, android.widget.FrameLayout.LayoutParams(-1, -2))
			overScrollMode = View.OVER_SCROLL_NEVER
			isVerticalScrollBarEnabled = false
		}
		fun add_action(parent: LinearLayout, label: String, active: Boolean = false, action: () -> Unit): TextView {
			val button = command(label, active = active, action = action).apply {
				gravity = Gravity.START or Gravity.CENTER_VERTICAL
				setPadding(dp(12), paddingTop, dp(12), paddingBottom)
				if (active) setTypeface(display_font, Typeface.BOLD)
			}
			parent.addView(button, LinearLayout.LayoutParams(-1, -2))
			return button
		}
		fun add_choice(parent: LinearLayout, choice: Pair<String, ScheduleTheme>) {
			val line = row()
			val choice_button = command(choice.second.label, active = choice.first == selected) {
				dialog.dismiss()
				select(choice.first)
			}.apply {
				gravity = Gravity.START or Gravity.CENTER_VERTICAL
				setPadding(dp(12), paddingTop, dp(12), paddingBottom)
				setTextColor(if (choice.first == selected) palette.primary else muted)
			}
			line.addView(choice_button, LinearLayout.LayoutParams(0, -2, 1f))
			line.addView(subject_icon(R.drawable.makeup_edit, tr(this, "Edit theme", "Редактировать тему", "Modifier le thème")) {
				dialog.dismiss()
				open_theme_editor(choice.first) { select(it) }
			})
			parent.addView(line, LinearLayout.LayoutParams(-1, -2))
		}
		add_action(panel, tr(this, "+ Add theme", "+ Добавить тему", "+ Ajouter un thème")) {
			dialog.dismiss()
			open_theme_editor("") { select(it) }
		}
		for (choice in primary) add_choice(panel, choice)

		if (other.isNotEmpty()) {
			val hidden = LinearLayout(this).apply {
				orientation = LinearLayout.VERTICAL
				visibility = View.GONE
				setPadding(dp(12), 0, 0, 0)
			}
			val other_label = tr(this, "Other themes", "Другие темы", "Autres thèmes") +
				(other.firstOrNull { it.first == selected }?.let { " · ${it.second.label}" } ?: "")
			val toggle = add_action(panel, "$other_label  ${collapse_marker(this, false)}") {}
			toggle.setOnClickListener {
				val expanded = hidden.visibility != View.VISIBLE
				hidden.visibility = if (expanded) View.VISIBLE else View.GONE
				toggle.text = action_label("$other_label  ${collapse_marker(this, expanded)}")
				// Keep the list at its current position when expanding.
			}
			for (choice in other) add_choice(hidden, choice)
			panel.addView(hidden, LinearLayout.LayoutParams(-1, -2))
		}
		dialog.setContentView(scroller)
		dialog.setCanceledOnTouchOutside(true)
		dialog.window?.apply {
			setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
			addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
			setDimAmount(0.55f)
		}
		dialog.show()
		dialog.window?.setLayout(minOf(dp(400), resources.displayMetrics.widthPixels - dp(32)),
			minOf(dp(352), resources.displayMetrics.heightPixels / 2))
	}
	return field
}
