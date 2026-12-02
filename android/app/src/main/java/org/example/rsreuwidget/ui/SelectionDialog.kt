package org.example.rsreuwidget.ui

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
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

internal fun MainActivity.choose_browse_option(label: String, options: List<BrowseOption>, on_select: (BrowseOption) -> Unit) {
	val dialog = Dialog(this)
	dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
	val heading = row().apply {
		addView(text(label, 15f), LinearLayout.LayoutParams(0, -2, 1f))
		addView(command("×") { dialog.dismiss() }.apply {
			textSize = 25f
			contentDescription = tr(this@choose_browse_option, "Close", "Закрыть", "Fermer")
		}, LinearLayout.LayoutParams(dp(48), dp(48)))
	}
	val search = settings_input("").apply {
		hint = tr(this@choose_browse_option, "Search", "Поиск", "Rechercher")
		setHintTextColor(muted)
		textSize = 14f
	}
	val list = ListView(this).apply {
		setBackgroundColor(palette.surface)
		divider = null
		dividerHeight = 0
		isVerticalFadingEdgeEnabled = false
		isHorizontalFadingEdgeEnabled = false
		overScrollMode = View.OVER_SCROLL_NEVER
		selector = RippleDrawable(ColorStateList.valueOf((palette.accent and 0x00FFFFFF) or 0x22000000),
			null, ColorDrawable(Color.WHITE))
	}
	val list_height = minOf(dp(280), resources.displayMetrics.heightPixels / 3,
		dp(44) * options.size.coerceIn(1, 7))
	val panel = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		background = GradientDrawable().apply {
			setColor(palette.surface)
			setStroke(dp(1).coerceAtLeast(1), border)
		}
		setPadding(dp(12), dp(2), dp(12), dp(8))
		isFocusableInTouchMode = true
		addView(heading, LinearLayout.LayoutParams(-1, dp(48)))
		addView(search, LinearLayout.LayoutParams(-1, dp(40)))
		addView(list, LinearLayout.LayoutParams(-1, list_height).apply { topMargin = dp(6) })
	}
	val visible = options.toMutableList()
	val adapter = object : ArrayAdapter<BrowseOption>(this, android.R.layout.simple_list_item_1, visible) {
		override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
			text(getItem(position)?.label.orEmpty(), 14f).apply {
				minHeight = dp(44)
				gravity = Gravity.CENTER_VERTICAL
				setPadding(dp(8), dp(4), dp(8), dp(4))
			}
	}
	list.adapter = adapter
	list.setOnItemClickListener { _, _, position, _ ->
		val choice = adapter.getItem(position) ?: return@setOnItemClickListener
		dialog.dismiss()
		on_select(choice)
	}
	search.addTextChangedListener(object : TextWatcher {
		override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
		override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
			val query = s.toString().trim()
			visible.clear()
			visible.addAll(options.filter { option -> query.split(Regex("\\s+")).all { option.label.contains(it, ignoreCase = true) } })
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
