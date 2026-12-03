package org.example.rsreuwidget.effects

import android.content.Context
import android.view.MotionEvent
import android.widget.ImageView

internal class PawButton(context: Context) : ImageView(context) {
	var on_hold: (() -> Unit)? = null
	var on_release: (() -> Unit)? = null
	var on_cancel: (() -> Unit)? = null

	override fun onTouchEvent(event: MotionEvent): Boolean {
		when (event.actionMasked) {
			MotionEvent.ACTION_DOWN -> {
				parent?.requestDisallowInterceptTouchEvent(true)
				animate().scaleX(0.82f).scaleY(0.82f).setDuration(100).start()
				on_hold?.invoke()
				return true
			}
			MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
				parent?.requestDisallowInterceptTouchEvent(false)
				animate().scaleX(1f).scaleY(1f).setDuration(120).start()
				if (event.actionMasked == MotionEvent.ACTION_UP) { on_release?.invoke(); performClick() } else on_cancel?.invoke()
				return true
			}
		}
		return true
	}

	override fun performClick(): Boolean { super.performClick(); return true }
}
