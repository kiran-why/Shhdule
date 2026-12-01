package org.example.rsreuwidget.ui

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.URLSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListPopupWindow
import android.widget.TextView
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.schedule.web_links
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.ScheduleTheme

internal fun MainActivity.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()



internal fun MainActivity.text(value: String, size: Float = 14f, color: Int = palette.primary): TextView = TextView(this).apply {
	text = value
	textSize = size
	typeface = display_font
	setTextColor(color)
	setPadding(0, dp(4), 0, dp(4))
}



internal fun MainActivity.row(): LinearLayout = LinearLayout(this).apply {
	orientation = LinearLayout.HORIZONTAL
	gravity = Gravity.CENTER_VERTICAL
}



internal fun MainActivity.rule() {
	content.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply {
		setMargins(0, dp(8), 0, dp(8))
	})
}



internal fun MainActivity.command(value: String, active: Boolean = false, action: () -> Unit): TextView = text(value, 13f).apply {
	gravity = Gravity.CENTER
	minHeight = dp(48)
	setPadding(dp(2), dp(4), dp(2), dp(4))
	if (active) {
		setBackgroundColor(palette.selected)
		setTextColor(palette.on_selected)
	}
	isClickable = true
	isFocusable = true
	setOnClickListener { action() }
}



internal fun MainActivity.cell(parent: LinearLayout, view: View, weight: Float = 1f) {
	parent.addView(view, LinearLayout.LayoutParams(0, -2, weight))
}



internal fun MainActivity.header() {
	heart_flight.cancel()
	cat.set_active(false)
	content.removeAllViews()
	val top = FrameLayout(this)
	val logo = ImageView(this).apply {
		setImageResource(R.drawable.shh_favicon)
		setPadding(dp(12), dp(12), dp(12), dp(12))
		scaleType = ImageView.ScaleType.FIT_CENTER
		contentDescription = "Shhware"
		setOnClickListener {
			try {
				startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shhware.org")))
			} catch (_: android.content.ActivityNotFoundException) {
				android.widget.Toast.makeText(this@header, tr(this@header, "No browser available", "Браузер недоступен"), android.widget.Toast.LENGTH_SHORT).show()
			}
		}
	}
	if (palette.show_logo)
		top.addView(logo, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END or Gravity.CENTER_VERTICAL))
	val corner = command(if (settings_open) "←" else "⚙") {
		if (settings_open) onBackPressed() else render_settings()
	}.apply {
		textSize = 24f
		contentDescription = if (settings_open) tr(this@header, "Back", "Назад") else tr(this@header, "Settings", "Настройки")
	}
	top.addView(corner, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START or Gravity.CENTER_VERTICAL))
	if (palette.system_font) {
		top.addView(text(tr(this, "Schedule", "Расписание"), 19f).apply {
			gravity = Gravity.CENTER
			setTypeface(display_font, Typeface.BOLD)
		}, FrameLayout.LayoutParams(-1, -1).apply { marginStart = dp(48); marginEnd = dp(48) })
	}
	content.addView(top, LinearLayout.LayoutParams(-1, dp(48)))
	if (!settings_open && palette.cat_height > 0) {
		cat.set_softpaw(palette == ScheduleTheme.SOFTPAW)
		cat.contentDescription = tr(this, "Cat. Tap to meow", "Кот. Нажмите, чтобы мяукнул")
		content.addView(cat, LinearLayout.LayoutParams(-1, dp(palette.cat_height)))
		cat.set_active(foreground)
	}
	rule()
}



internal fun MainActivity.note_view(note: String): TextView {
	val label = "${tr(this, "source note", "примечание")}: $note"
	val spannable = SpannableString(label)

	for (match in web_links(label)) {
		spannable.setSpan(URLSpan(match.url), match.start, match.start + match.url.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
	}

	return text("", 12f, muted).apply {
		text = spannable
		setLinkTextColor(palette.accent)
		movementMethod = LinkMovementMethod.getInstance()
	}
}



internal fun MainActivity.field_background(active: Boolean = false): GradientDrawable = GradientDrawable().apply {
	setColor(if (active) palette.selected else palette.surface)
	setStroke(dp(1).coerceAtLeast(1), muted)
}



internal fun MainActivity.settings_label(value: String): TextView = text(value, 12f, muted).apply {
	includeFontPadding = false
	setPadding(0, dp(4), 0, dp(2))
}



internal fun MainActivity.choice_row(items: List<String>, selected: Int, on_select: (Int) -> Unit): LinearLayout {
	val choices = row()
	val buttons = items.map { item ->
		text(item, 15f).apply {
			gravity = Gravity.CENTER
			includeFontPadding = false
			setPadding(dp(6), 0, dp(6), 0)
			isClickable = true
			isFocusable = true
		}
	}
	fun update_selection(index: Int) {
		buttons.forEachIndexed { position, button ->
			val active = position == index
			button.isSelected = active
			button.background = field_background(active)
			button.setTextColor(if (active) palette.on_selected else palette.primary)
		}
	}

	buttons.forEachIndexed { index, button ->
		choices.addView(button, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
			if (index > 0) marginStart = dp(4)
		})
		button.setOnClickListener {
			update_selection(index)
			on_select(index)
		}
	}
	update_selection(selected)
	return choices
}



internal fun MainActivity.settings_input(value: String): EditText = EditText(this).apply {
	setSingleLine(true)
	typeface = display_font
	textSize = 15f
	gravity = Gravity.CENTER_VERTICAL
	setTextColor(palette.primary)
	setText(value)
	minHeight = 0
	minimumHeight = 0
	setPadding(dp(10), 0, dp(10), 0)
	background = field_background()
}



internal fun MainActivity.dropdown(items: List<String>, initial: Int, fonts: Boolean = false, on_select: (Int) -> Unit): TextView {
	var selected = initial
	val field = text("${items[selected]}  ▾", 15f).apply {
		gravity = Gravity.CENTER_VERTICAL
		setPadding(dp(10), 0, dp(10), 0)
		background = field_background()
		isClickable = true
		isFocusable = true
	}
	field.setOnClickListener {
		val popup = ListPopupWindow(this)
		popup.anchorView = field
		popup.width = field.width
		popup.isModal = true
		popup.setBackgroundDrawable(field_background())
		popup.setAdapter(object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, items) {
			override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
				val active = position == selected
				return text((if (active) "> " else "  ") + items[position], 15f,
					if (active) palette.on_selected else palette.primary).apply {
					gravity = Gravity.CENTER_VERTICAL
					minHeight = dp(44)
					setPadding(dp(10), 0, dp(10), 0)
					setBackgroundColor(if (active) palette.selected else palette.surface)
					if (fonts) typeface = this@dropdown.fonts.load(position)
				}
			}
		})
		popup.setOnItemClickListener { _, _, position, _ ->
			selected = position
			field.text = "${items[selected]}  ▾"
			popup.dismiss()
			on_select(position)
		}
		popup.show()
	}
	return field
}
