package org.example.rsreuwidget.pets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import org.example.rsreuwidget.settings.tr

/** A separate, tappable flag. It owns its idle/hit animation and reports when Tux should retaliate. */
internal class TuxFlagEntity(
	context: Context,
	private val idle_sheet: Bitmap,
	private val hit_sheet: Bitmap,
	private val flag_bounds: RectF,
	private val mirrored: Boolean,
	private val on_removed: (trigger_throw: Boolean) -> Unit
) : View(context) {
	private enum class State { IDLE, HIT, FINISHED }

	private val paint = Paint().apply {
		isFilterBitmap = false
		isAntiAlias = false
	}
	private val source = Rect()
	private val touch_bounds = RectF()
	private var state = State.IDLE
	private var hit_started = 0L
	private var pressed = false
	private var removed = false
	private val idle_cell = tux_flag_cell_width
	private val hit_cell = tux_flag_cell_width
	private val idle_frames = idle_sheet.width / idle_cell
	private val hit_frames = hit_sheet.width / hit_cell
	private val idle_started = SystemClock.uptimeMillis()

	init {
		isClickable = true
		isFocusable = true
		setOnClickListener { }
		contentDescription = tr(context, "Revolutionary flag. Tap to knock it down", "Революционный флаг. Нажми, чтобы сбить его", "Drapeau révolutionnaire. Touchez pour le renverser")
		importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
		setWillNotDraw(false)
		update_touch_bounds()
	}

	override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
		super.onSizeChanged(w, h, oldw, oldh)
		// The visible flag base must stay on the bottom of the pet strip.
		val scale = flag_bounds.height() / tux_flag_cell_height
		flag_bounds.offset(0f, tux_flag_top(h.toFloat(), scale) - flag_bounds.top)
		update_touch_bounds()
	}

	private fun update_touch_bounds() {
		val scale = flag_bounds.width() / tux_flag_cell_width
		val left = if (mirrored) tux_flag_cell_width - tux_flag_idle_right else tux_flag_idle_left
		val right = if (mirrored) tux_flag_cell_width - tux_flag_idle_left else tux_flag_idle_right
		touch_bounds.set(flag_bounds.left + left * scale, flag_bounds.top + tux_flag_idle_top * scale,
			flag_bounds.left + right * scale, flag_bounds.top + tux_flag_ground * scale)
	}

	override fun onDraw(canvas: Canvas) {
		super.onDraw(canvas)
		when (state) {
			State.IDLE -> {
				val frame = ((SystemClock.uptimeMillis() - idle_started) / 125L % idle_frames).toInt()
				source.set(frame * idle_cell, 0, (frame + 1) * idle_cell, tux_flag_cell_height)
				draw_frame(canvas, idle_sheet)
				postInvalidateDelayed(110L)
			}
			State.HIT -> {
				val elapsed = SystemClock.uptimeMillis() - hit_started
				val frame = (elapsed / 95L).toInt()
				if (frame >= hit_frames) {
					state = State.FINISHED
					post { finish_hit() }
					return
				}
				source.set(frame * hit_cell, 0, (frame + 1) * hit_cell, tux_flag_cell_height)
				draw_frame(canvas, hit_sheet)
				postInvalidateDelayed(32L)
			}
			State.FINISHED -> Unit
		}
	}

	private fun draw_frame(canvas: Canvas, sheet: Bitmap) {
		canvas.save()
		if (mirrored) canvas.scale(-1f, 1f, flag_bounds.centerX(), flag_bounds.centerY())
		canvas.drawBitmap(sheet, source, flag_bounds, paint)
		canvas.restore()
	}

	override fun onTouchEvent(event: MotionEvent): Boolean {
		when (event.actionMasked) {
			MotionEvent.ACTION_DOWN -> {
				if (state != State.IDLE || !touch_bounds.contains(event.x, event.y)) return false
				pressed = true
				parent?.requestDisallowInterceptTouchEvent(true)
				return true
			}
			MotionEvent.ACTION_MOVE -> return pressed
			MotionEvent.ACTION_UP -> {
				val was_pressed = pressed
				pressed = false
				parent?.requestDisallowInterceptTouchEvent(false)
				if (was_pressed && touch_bounds.contains(event.x, event.y)) {
					performClick()
					return true
				}
				return was_pressed
			}
			MotionEvent.ACTION_CANCEL -> {
				val was_pressed = pressed
				pressed = false
				parent?.requestDisallowInterceptTouchEvent(false)
				return was_pressed
			}
		}
		return pressed
	}

	override fun performClick(): Boolean {
		if (state == State.IDLE) {
			state = State.HIT
			hit_started = SystemClock.uptimeMillis()
			invalidate()
		}
		return super.performClick()
	}

	fun dismiss() {
		if (removed) return
		removed = true
		state = State.FINISHED
		(parent as? ViewGroup)?.removeView(this)
		on_removed(false)
	}

	private fun finish_hit() {
		if (removed) return
		removed = true
		state = State.FINISHED
		(parent as? ViewGroup)?.removeView(this)
		on_removed(true)
	}
}
