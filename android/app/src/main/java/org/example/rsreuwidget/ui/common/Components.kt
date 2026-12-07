package org.example.rsreuwidget.ui

import org.example.rsreuwidget.settings.typography_scale
import org.example.rsreuwidget.settings.cats_enabled
import org.example.rsreuwidget.settings.preferences

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.view.WindowManager
import android.widget.ListView
import android.graphics.Typeface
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
	textSize = size * typography_scale(this@text, display_font)
	typeface = display_font
	setTextColor(color)
	setPadding(0, dp(4), 0, dp(4))
}



internal fun MainActivity.row(): LinearLayout = LinearLayout(this).apply {
	orientation = LinearLayout.HORIZONTAL
	isBaselineAligned = false
	gravity = Gravity.CENTER_VERTICAL
}



internal class SectionGap(context: android.content.Context) : View(context)



internal fun MainActivity.section_gap(height: Int = 12) {
	content.addView(SectionGap(this), LinearLayout.LayoutParams(-1, dp(height)))
}



internal fun MainActivity.rule(top_margin: Int = 8) {
	content.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply {
		setMargins(0, dp(top_margin), 0, dp(8))
	})
}



internal fun MainActivity.action_label(value: String): String = "${action_marker(this)} " + value.removePrefix("▸ ").removePrefix("> ")



internal fun MainActivity.command(value: String, active: Boolean = false, calendar_cell: Boolean = false, action: () -> Unit): TextView = text(value, 13f).apply {
	val navigation = value.isNotBlank() && value.all { it in "◂▸<>▾▴^v↑↓ " }
	gravity = Gravity.CENTER
	minHeight = dp(44)
	minimumHeight = dp(44)
	setPadding(dp(4), dp(6), dp(4), dp(6))
	text = if (navigation || calendar_cell) value else action_label(value)
	background = null
	isSelected = active
	defaultFocusHighlightEnabled = false
	isClickable = true
	isFocusable = true
	setOnClickListener { action() }
}



internal fun MainActivity.menu_command(value: String, action: () -> Unit): TextView = command(value, action = action).apply {
	gravity = Gravity.START or Gravity.CENTER_VERTICAL
}



internal fun MainActivity.cell(parent: LinearLayout, view: View, weight: Float = 1f) {
	parent.addView(view, LinearLayout.LayoutParams(0, -2, weight))
}



internal fun MainActivity.header() {
	heart_flight.cancel()
	heart_flight.on_catch = null
	cat.set_active(false)
	ai_toolbar.removeAllViews()
	ai_toolbar.visibility = View.GONE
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
	val chat = ai_open && !settings_open
	val arcade = !settings_open && !chat && campus.page == CampusPage.GAMES
	if (show_logo && !chat)
		top.addView(logo, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.END or Gravity.CENTER_VERTICAL))
	if (chat) {
		val store = org.example.rsreuwidget.ai.AiChatStore(this)
		val current_id = store.ensure_current()
		val idle = !ai_chat_busy && !ai_attachment_busy
		val actions = row().apply {
			addView(ai_toolbar_icon(interface_icon(R.drawable.pixel_new_chat, R.drawable.ai_new_chat), tr(this@header, "New chat", "Новый чат", "Nouvelle discussion"), idle && store.messages(current_id).isNotEmpty()) {
				create_ai_chat()
			}, LinearLayout.LayoutParams(dp(40), dp(44)))
			addView(ai_toolbar_icon(interface_icon(R.drawable.pixel_study_base, R.drawable.ai_study_library), tr(this@header, "Study library", "Учебная база", "Base de cours"), idle) {
				open_rag_materials()
			}, LinearLayout.LayoutParams(dp(40), dp(44)))
			addView(ai_toolbar_icon(interface_icon(R.drawable.pixel_chat_history, R.drawable.ai_history), tr(this@header, "History", "История чатов", "Historique"), idle) {
				open_ai_history()
			}, LinearLayout.LayoutParams(dp(40), dp(44)))
		}
		top.addView(actions, FrameLayout.LayoutParams(-2, -1, Gravity.END or Gravity.CENTER_VERTICAL))
	}
	val corner = if (settings_open) command(navigation_marker(this, false)) { onBackPressed() }.apply {
		textSize = 24f
		contentDescription = tr(this@header, "Back", "Назад", "Retour")
	} else ImageView(this).apply {
		setImageResource(interface_icon(R.drawable.pixel_navigation_menu, R.drawable.navigation_menu))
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
			maxLines = 1
			ellipsize = android.text.TextUtils.TruncateAt.END
			if (chat) setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
			if (palette.system_font) setTypeface(display_font, Typeface.BOLD)
		}, FrameLayout.LayoutParams(-1, -1).apply {
			marginStart = dp(44)
			marginEnd = dp(if (chat) 120 else 44)
		})
	}
	if (!settings_open && !arcade) section_gap(8)
	if (ai_open && !settings_open) ai_toolbar.addView(top, LinearLayout.LayoutParams(-1, dp(44)))
	else content.addView(top, LinearLayout.LayoutParams(-1, dp(44)))
	val show_cat = !settings_open && palette.cat_height > 0 && cats_enabled(this)
	if (settings_open) {
		content.addView(text(tr(this, "Settings", "Настройки", "Paramètres"), 18f).apply {
			gravity = Gravity.CENTER
		}, LinearLayout.LayoutParams(-1, dp(64)))
	} else if (show_cat) {
		if (!arcade && !chat) section_gap(8)
		cat.set_softpaw(palette == ScheduleTheme.SOFTPAW)
		content.addView(cat, LinearLayout.LayoutParams(-1, dp(if (arcade) 48 else 64)))
		cat.set_active(foreground)
	}
	if (!settings_open && !show_cat) section_gap(4)
	if (show_cat && cat.is_dino()) {
		content.addView(View(this).apply { setBackgroundColor(0xFF808080.toInt()) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply { bottomMargin = dp(8) })
	} else rule(if (show_cat) 0 else 8)
	if (!settings_open && !arcade && campus.page != CampusPage.LIBRARY) section_gap(8)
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



internal class SettingsLabel(context: android.content.Context) : TextView(context)



internal fun MainActivity.settings_label(value: String): TextView = SettingsLabel(this).apply {
	text = value
	textSize = 12f * typography_scale(this@settings_label, display_font)
	typeface = display_font
	setTextColor(palette.primary)
	includeFontPadding = false
	setTypeface(display_font, Typeface.BOLD)
	alpha = 0.82f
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
			button.text = action_label(items[position])
			button.background = null
			button.setTextColor(if (active) palette.primary else muted)
			button.setTypeface(display_font, if (active) Typeface.BOLD else Typeface.NORMAL)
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



internal fun MainActivity.settings_input(value: String): EditText = EditText(this).apply {
	setSingleLine(true)
	typeface = display_font
	textSize = 15f * typography_scale(this@settings_input, display_font)
	gravity = Gravity.CENTER_VERTICAL
	setTextColor(palette.primary)
	setHintTextColor(muted)
	setText(value)
	minHeight = dp(44)
	minimumHeight = dp(44)
	setPadding(dp(10), 0, dp(10), 0)
	setHighlightColor(selection_background())
	terminal_input_style(palette.primary)
}



internal fun MainActivity.dropdown_window_background(fill: Int = palette.background): android.graphics.drawable.GradientDrawable {
	val inset = dp(1).coerceAtLeast(1)
	return object : android.graphics.drawable.GradientDrawable() {
		override fun getPadding(padding: android.graphics.Rect): Boolean {
			padding.set(inset, inset, inset, inset)
			return true
		}
	}.apply {
		setColor(fill)
		setStroke(inset, 0xFF808080.toInt())
	}
}



internal fun MainActivity.dropdown_field(label: String): TextView = text(action_label("$label  ${collapse_marker(this, false)}"), 15f).apply {
	minHeight = dp(44)
	gravity = Gravity.CENTER_VERTICAL
	setPadding(dp(10), dp(6), dp(10), dp(6))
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
				return text(action_label(items[position]), 15f,
					if (active) palette.primary else muted).apply {
					gravity = Gravity.CENTER_VERTICAL
					minHeight = dp(44)
					setPadding(dp(10), 0, dp(10), 0)
					setBackgroundColor(Color.TRANSPARENT)
					if (fonts) {
						typeface = this@dropdown.fonts.load(position)
						textSize = 15f * typography_scale(this@dropdown, typeface)
					}
					isSelected = active
					if (active) setTypeface(typeface, Typeface.BOLD)
				}
			}
		}
		fun select(position: Int) {
			selected = position
			field.text = action_label("${items[selected]}  ${collapse_marker(this, false)}")
			on_select(position)
		}
		if (scroll_dialog) {
			val dialog = Dialog(this)
			dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
			val list = ListView(this).apply {
				this.adapter = adapter
				divider = null
				dividerHeight = 0
				background = dropdown_window_background()
				foreground = dropdown_window_background(android.graphics.Color.TRANSPARENT)
				val inset = dp(1).coerceAtLeast(1)
				setPadding(inset, inset, inset, inset)
				clipToPadding = true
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
			popup.setBackgroundDrawable(dropdown_window_background())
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
