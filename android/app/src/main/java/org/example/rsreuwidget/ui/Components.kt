package org.example.rsreuwidget.ui

import org.example.rsreuwidget.settings.text_scale
import org.example.rsreuwidget.settings.cats_enabled

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.view.WindowManager
import android.widget.ListView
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
import org.example.rsreuwidget.campus.CampusPage
import org.example.rsreuwidget.R
import org.example.rsreuwidget.schedule.web_links
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.ScheduleTheme

internal fun MainActivity.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()



internal fun MainActivity.text(value: String, size: Float = 14f, color: Int = palette.primary): TextView = TextView(this).apply {
	text = value
	textSize = size * text_scale(this@text)
	typeface = display_font
	setTextColor(color)
	setPadding(0, dp(4), 0, dp(4))
}



internal fun MainActivity.row(): LinearLayout = LinearLayout(this).apply {
	orientation = LinearLayout.HORIZONTAL
	gravity = Gravity.CENTER_VERTICAL
}



internal fun MainActivity.section_gap(height: Int = 12) {
	content.addView(View(this), LinearLayout.LayoutParams(-1, dp(height)))
}



internal fun MainActivity.rule(top_margin: Int = 8) {
	content.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply {
		setMargins(0, dp(top_margin), 0, dp(8))
	})
}



internal fun MainActivity.command(value: String, active: Boolean = false, plain: Boolean = false, action: () -> Unit): TextView = text(value, 13f).apply {
	gravity = Gravity.CENTER
	minHeight = dp(44)
	setPadding(dp(2), dp(4), dp(2), dp(4))
	if (active && plain) {
		text = "▸ " + text
		isSelected = true
	}
	background = null
	defaultFocusHighlightEnabled = false
	isClickable = true
	isFocusable = true
	setOnClickListener { action() }
}



internal fun MainActivity.cell(parent: LinearLayout, view: View, weight: Float = 1f) {
	parent.addView(view, LinearLayout.LayoutParams(0, -2, weight))
}



internal fun MainActivity.header() {
	heart_flight.cancel()
	heart_flight.on_catch = null
	cat.set_active(false)
	content.removeAllViews()
	val top = FrameLayout(this)
	val logo = ImageView(this).apply {
		setImageResource(R.drawable.shh_favicon)
		setColorFilter(palette.primary)
		setPadding(dp(12), dp(12), dp(12), dp(12))
		scaleType = ImageView.ScaleType.FIT_CENTER
		contentDescription = "Shhware"
		setOnClickListener {
			try {
				startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shhware.org")))
			} catch (_: android.content.ActivityNotFoundException) {
				android.widget.Toast.makeText(this@header, tr(this@header, "No browser available", "Браузер недоступен", "Aucun navigateur disponible"), android.widget.Toast.LENGTH_SHORT).show()
			}
		}
	}
	val show_logo = palette == ScheduleTheme.SHHWARE && org.example.rsreuwidget.settings.preferences(this).getBoolean("show_logo", true)
	if (show_logo)
		top.addView(logo, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.END or Gravity.CENTER_VERTICAL))
	val corner = if (settings_open) command("◂", plain = true) { onBackPressed() }.apply {
		textSize = 24f
		contentDescription = tr(this@header, "Back", "Назад", "Retour")
	} else ImageView(this).apply {
		setImageResource(R.drawable.navigation_menu)
		setColorFilter(palette.primary)
		setPadding(dp(12), dp(12), dp(12), dp(12))
		scaleType = ImageView.ScaleType.FIT_CENTER
		contentDescription = tr(this@header, "Menu", "Меню", "Menu")
		isFocusable = true
		setOnClickListener { open_navigation_menu() }
	}
	top.addView(corner, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
	if (!settings_open) {
		top.addView(text(mode_label(), 16f).apply {
			gravity = Gravity.CENTER
			if (palette.system_font) setTypeface(display_font, Typeface.BOLD)
		}, FrameLayout.LayoutParams(-1, -1).apply { marginStart = dp(44); marginEnd = if (show_logo) dp(44) else 0 })
	}
	if (!settings_open) section_gap(8)
	content.addView(top, LinearLayout.LayoutParams(-1, dp(44)))
	val show_cat = !settings_open && palette.cat_height > 0 && cats_enabled(this)
	if (settings_open) {
		content.addView(text(tr(this, "Settings", "Настройки", "Paramètres"), 18f).apply {
			gravity = Gravity.CENTER
		}, LinearLayout.LayoutParams(-1, dp(64)))
	} else if (show_cat) {
		section_gap(8)
		cat.set_softpaw(palette == ScheduleTheme.SOFTPAW)
		content.addView(cat, LinearLayout.LayoutParams(-1, dp(64)))
		cat.set_active(foreground)
	}
	if (!settings_open && !show_cat) section_gap(4)
	if (show_cat && cat.is_dino()) {
		content.addView(View(this).apply { setBackgroundColor(0xFF808080.toInt()) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply { bottomMargin = dp(8) })
	} else rule(if (show_cat) 0 else 8)
	if (!settings_open && campus.page != CampusPage.LIBRARY) section_gap(8)
}



internal fun MainActivity.note_view(note: String): TextView {
	val label = "${tr(this, "Source note", "Примечание", "Note de la source")}: $note"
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
		text(item, 13f).apply {
			gravity = Gravity.CENTER
			includeFontPadding = false
			setPadding(dp(2), dp(4), dp(2), dp(4))
			minHeight = dp(44)
			isClickable = true
			isFocusable = true
		}
	}
	fun update_selection(index: Int) {
		buttons.forEachIndexed { position, button ->
			val active = position == index
			button.isSelected = active
			button.text = (if (active) "▸ " else "  ") + items[position]
			button.background = null
			button.setTextColor(palette.primary)
		}
	}

	buttons.forEachIndexed { index, button ->
		choices.addView(button, LinearLayout.LayoutParams(0, -2, 1f).apply {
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



internal fun MainActivity.settings_input(value: String, outlined: Boolean = true): EditText = EditText(this).apply {
	setSingleLine(true)
	typeface = display_font
	textSize = 15f * text_scale(this@settings_input)
	gravity = Gravity.CENTER_VERTICAL
	setTextColor(palette.primary)
	setText(value)
	minHeight = dp(44)
	minimumHeight = dp(44)
	setPadding(dp(10), 0, dp(10), 0)
	background = if (outlined) field_background() else ColorDrawable(palette.surface)
	setHighlightColor(selection_background())
	terminal_input_style(palette.primary)
}



internal fun MainActivity.dropdown_field(label: String): TextView = text("▸ $label  ▾", 15f).apply {
	minHeight = dp(44)
	gravity = Gravity.CENTER_VERTICAL
	setPadding(dp(10), 0, dp(10), 0)
	background = null
	isClickable = true
	isFocusable = true
}



internal fun MainActivity.dropdown(items: List<String>, initial: Int, fonts: Boolean = false, scroll_dialog: Boolean = false, on_select: (Int) -> Unit): TextView {
	var selected = initial
	val field = dropdown_field(items[selected])
	field.setOnClickListener {
		val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, items) {
			override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
				val active = position == selected
				return text((if (active) "▸ " else "  ") + items[position], 15f,
					palette.primary).apply {
					gravity = Gravity.CENTER_VERTICAL
					minHeight = dp(44)
					setPadding(dp(10), 0, dp(10), 0)
					setBackgroundColor(palette.surface)
					if (fonts) typeface = this@dropdown.fonts.load(position)
				}
			}
		}
		fun select(position: Int) {
			selected = position
			field.text = "▸ ${items[selected]}  ▾"
			on_select(position)
		}
		if (scroll_dialog) {
			val dialog = Dialog(this)
			dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
			val list = ListView(this).apply {
				this.adapter = adapter
				divider = null
				dividerHeight = 0
				background = ColorDrawable(palette.surface)
				selector = ColorDrawable(selection_background())
				overScrollMode = View.OVER_SCROLL_NEVER
				setOnItemClickListener { _, _, position, _ ->
					dialog.dismiss()
					select(position)
				}
			}
			dialog.setContentView(list)
			dialog.setCanceledOnTouchOutside(true)
			dialog.window?.apply {
				setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
				addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
				setDimAmount(0.55f)
			}
			dialog.show()
			dialog.window?.setLayout(minOf(dp(400), resources.displayMetrics.widthPixels - dp(32)),
				minOf(dp(352), resources.displayMetrics.heightPixels / 2))
			list.setSelection(selected)
		} else {
			val popup = ListPopupWindow(this)
			popup.anchorView = field
			popup.width = field.width
			popup.isModal = true
			popup.setBackgroundDrawable(ColorDrawable(palette.surface))
			popup.setListSelector(ColorDrawable(selection_background()))
			popup.setAdapter(adapter)
			popup.setOnItemClickListener { _, _, position, _ ->
				popup.dismiss()
				select(position)
			}
			popup.show()
		}
	}
	return field
}



internal fun MainActivity.selection_background(): Int {
	if (palette.name == "CUSTOM") return palette.selected
	return if (palette.light_system_bars) 0xFFE0E0E0.toInt() else 0xFF252525.toInt()
}
