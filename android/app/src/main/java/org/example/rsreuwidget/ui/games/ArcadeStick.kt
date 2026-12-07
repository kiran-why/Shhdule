package org.example.rsreuwidget.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.widget.FrameLayout
import android.view.View
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import org.example.rsreuwidget.settings.tr

internal class ArcadeStick(context: Context, private val mode: Int, private val surface: Int,
	private val muted: Int, private val primary: Int, private val input: (Int) -> Unit) : FrameLayout(context) {
	private val density = resources.displayMetrics.density
	private val buttons = mutableListOf<ArrowButton>()
	private var held = -1
	private val repeat_input = object : Runnable {
		override fun run() {
			if (!repeatable(held)) return
			input(held)
			postDelayed(this, 105L)
		}
	}

	init {
		val labels = listOf("←", "→", "↑", "↓")
		val names = listOf(tr(context, "Left", "Влево", "Gauche"), tr(context, "Right", "Вправо", "Droite"),
			tr(context, "Up", "Вверх", "Haut"), tr(context, "Down", "Вниз", "Bas"))
		for (key in labels.indices) {
			val button = ArrowButton(context, key).apply {
				contentDescription = names[key]
				isFocusable = true
				isClickable = true
				defaultFocusHighlightEnabled = false
				isEnabled = mode != 2 || key < 2
				setOnClickListener { input(key) }
				setOnTouchListener { _, event ->
					when (event.actionMasked) {
						MotionEvent.ACTION_DOWN -> {
							parent?.requestDisallowInterceptTouchEvent(true)
							stop_input()
							held = key
							input(key)
							if (repeatable(key)) this@ArcadeStick.postDelayed(repeat_input, 260L)
							refresh_buttons()
						}
						MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
							stop_input()
							parent?.requestDisallowInterceptTouchEvent(false)
						}
					}
					true
				}
			}
			buttons.add(button)
			val gravity = when (key) {
				0 -> Gravity.LEFT or Gravity.CENTER_VERTICAL
				1 -> Gravity.RIGHT or Gravity.CENTER_VERTICAL
				2 -> Gravity.TOP or Gravity.CENTER_HORIZONTAL
				else -> Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
			}
			val size = (46f * density).toInt()
			addView(button, LayoutParams(size, size, gravity))
		}
		refresh_buttons()
	}



	private fun repeatable(key: Int): Boolean = (mode == 1 && key in listOf(0, 1, 3)) || (mode == 2 && key in 0..1)



	private fun refresh_buttons() {
		for ((key, button) in buttons.withIndex()) {
			button.arrow_color = if (button.isEnabled) primary else muted
			button.invalidate()
			button.alpha = if (button.isEnabled) 1f else 0.35f
			button.background = GradientDrawable().apply {
				setColor(surface)
				setStroke(density.toInt().coerceAtLeast(1), if (held == key) primary else muted)
				cornerRadius = 3f * density
			}
		}
	}



	private fun stop_input() {
		removeCallbacks(repeat_input)
		held = -1
		refresh_buttons()
	}



	override fun onDetachedFromWindow() {
		stop_input()
		super.onDetachedFromWindow()
	}
}



private class ArrowButton(context: Context, private val direction: Int) : View(context) {
	var arrow_color = 0
	private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		style = Paint.Style.STROKE
		strokeCap = Paint.Cap.ROUND
		strokeJoin = Paint.Join.ROUND
	}
	private val arrow = Path()



	override fun onDraw(canvas: Canvas) {
		val size = minOf(width, height) * 0.19f
		paint.color = arrow_color
		paint.strokeWidth = resources.displayMetrics.density * 1.6f
		canvas.save()
		canvas.translate(width / 2f, height / 2f)
		canvas.rotate(when (direction) { 0 -> 180f; 2 -> -90f; 3 -> 90f; else -> 0f })
		arrow.reset()
		arrow.moveTo(-size, 0f)
		arrow.lineTo(size, 0f)
		arrow.moveTo(size * 0.28f, -size * 0.68f)
		arrow.lineTo(size, 0f)
		arrow.lineTo(size * 0.28f, size * 0.68f)
		canvas.drawPath(arrow, paint)
		canvas.restore()
	}
}
