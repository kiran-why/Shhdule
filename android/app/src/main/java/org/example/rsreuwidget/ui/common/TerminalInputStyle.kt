package org.example.rsreuwidget.ui

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.EditText
import org.example.rsreuwidget.R
import kotlin.math.ceil



private class InputPrompt(field: EditText, color: Int, private val marker: String) : Drawable() {
	private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		this.color = color
		textSize = field.textSize
		typeface = field.typeface
	}
	override fun getIntrinsicWidth(): Int = ceil(paint.measureText("$marker ")).toInt().coerceAtLeast(1)
	override fun getIntrinsicHeight(): Int = ceil(paint.descent() - paint.ascent()).toInt().coerceAtLeast(1)
	override fun draw(canvas: Canvas) {
		val baseline = bounds.exactCenterY() - (paint.ascent() + paint.descent()) / 2f
		canvas.drawText(marker, bounds.left.toFloat(), baseline, paint)
	}
	override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
	override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter; invalidateSelf() }
	@Suppress("DEPRECATION")
	override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}



internal fun EditText.terminal_input_style(color: Int, show_prompt: Boolean = true) {
	// A shared borderless style, including keyboard focus.
	val left = paddingLeft
	val top = paddingTop
	val right = paddingRight
	val bottom = paddingBottom
	background = null
	setPadding(left, top, right, bottom)
	defaultFocusHighlightEnabled = false
	if (show_prompt) {
		imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
		setCompoundDrawablesRelativeWithIntrinsicBounds(InputPrompt(this, color, action_marker(context)), null, null, null)
		compoundDrawablePadding = (resources.displayMetrics.density * 4).toInt()
	}
	if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
		context.getDrawable(R.drawable.terminal_cursor)?.mutate()?.let { cursor ->
			cursor.setTint(color)
			setTextCursorDrawable(cursor)
		}
	}
}
