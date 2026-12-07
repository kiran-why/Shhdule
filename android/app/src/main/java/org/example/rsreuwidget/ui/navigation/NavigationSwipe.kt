package org.example.rsreuwidget.ui

import android.view.MotionEvent
import kotlin.math.abs

internal class NavigationSwipe(private val distance: Float, private val slop: Float,
	private val direction: Int) {
	private var start_x = 0f
	private var start_y = 0f
	private var tracking = false



	fun cancel() { tracking = false }

	fun matches(event: MotionEvent): Boolean {
		when (event.actionMasked) {
			MotionEvent.ACTION_DOWN -> {
				start_x = event.rawX
				start_y = event.rawY
				tracking = true
			}
			MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> tracking = false
			MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
				if (!tracking) return false
				val horizontal = (event.rawX - start_x) * direction
				val vertical = abs(event.rawY - start_y)
				// Once a vertical scroll or a reverse gesture starts, do not open the drawer.
				if (horizontal < -slop || (vertical > slop && vertical > horizontal)) tracking = false

				if (event.actionMasked == MotionEvent.ACTION_UP) {
					val matched = tracking && horizontal >= distance && horizontal >= vertical * 1.5f
					tracking = false
					return matched
				}
			}
		}
		return false
	}
}
