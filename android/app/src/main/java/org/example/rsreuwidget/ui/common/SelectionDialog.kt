package org.example.rsreuwidget.ui

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.RippleDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.ListView
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.schedule.sources.rsreu.BrowseOption
import org.example.rsreuwidget.settings.tr

internal fun MainActivity.choose_browse_option(label: String, options: List<BrowseOption>, on_select: (BrowseOption) -> Unit) =
	choose_search_option(label, options, BrowseOption::label, on_select)



internal fun <T> MainActivity.choose_search_option(label: String, options: List<T>, name: (T) -> String, on_select: (T) -> Unit) {
	val dialog = Dialog(this)
	dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
	val heading = row().apply {
		addView(text(label, 15f), LinearLayout.LayoutParams(0, -2, 1f))
		addView(close_icon { dialog.dismiss() }, LinearLayout.LayoutParams(dp(44), dp(44)))
	}
	val search = settings_input("").apply {
		hint = tr(this@choose_search_option, "Search", "Поиск", "Rechercher")
		setHintTextColor(muted)
		textSize = 14f * org.example.rsreuwidget.settings.typography_scale(this@choose_search_option, display_font)
	}
	val list = ListView(this).apply {
		setBackgroundColor(palette.background)
		divider = null
		dividerHeight = 0
		isVerticalFadingEdgeEnabled = false
		isHorizontalFadingEdgeEnabled = false
		overScrollMode = View.OVER_SCROLL_NEVER
		selector = RippleDrawable(ColorStateList.valueOf(selection_background()),
			null, ColorDrawable(Color.WHITE))
	}
	val list_height = minOf(dp(280), resources.displayMetrics.heightPixels / 3,
		dp(44) * options.size.coerceIn(1, 7))
	val panel = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		background = dropdown_window_background()
		foreground = dropdown_window_background(android.graphics.Color.TRANSPARENT)
		setPadding(dp(12), dp(2), dp(12), dp(8))
		isFocusableInTouchMode = true
		addView(heading, LinearLayout.LayoutParams(-1, dp(44)))
		addView(search, LinearLayout.LayoutParams(-1, dp(44)))
		addView(list, LinearLayout.LayoutParams(-1, list_height).apply { topMargin = dp(6) })
	}
	val visible = options.toMutableList()
	val adapter = object : ArrayAdapter<T>(this, android.R.layout.simple_list_item_1, visible) {
		override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
			text(action_label(name(visible[position])), 14f).apply {
				minHeight = dp(44)
				gravity = Gravity.CENTER_VERTICAL
				setPadding(dp(8), dp(4), dp(8), dp(4))
			}
	}
	list.adapter = adapter
	list.setOnItemClickListener { _, _, position, _ ->
		val choice = visible[position]
		dialog.dismiss()
		on_select(choice)
	}
	search.addTextChangedListener(object : TextWatcher {
		override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
		override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
			val words = s.toString().trim().split(Regex("\\s+"))
			visible.clear()
			visible.addAll(options.filter { option -> words.all { name(option).contains(it, ignoreCase = true) } })
			adapter.notifyDataSetChanged()
		}
		override fun afterTextChanged(s: Editable?) {}
	})
	dialog.setContentView(panel)
	dialog.setCanceledOnTouchOutside(true)
	panel.requestFocus()
	dialog.window?.apply {
		setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
		addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
		setDimAmount(0.55f)
		setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
			WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
	}
	dialog.show()
	dialog.window?.setLayout(minOf(resources.displayMetrics.widthPixels - dp(32), dp(480)),
		ViewGroup.LayoutParams.WRAP_CONTENT)
}
