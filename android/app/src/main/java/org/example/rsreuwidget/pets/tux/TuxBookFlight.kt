package org.example.rsreuwidget.pets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.BitmapFactory
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.view.View
import org.example.rsreuwidget.R

// The overlay owns its clock so the impact can outlive the pet's reaction.
internal class TuxBookFlight(pet: View, private val sheet: Bitmap,
	x: Float, y: Float, private val initial_size: Float, private val show_impact_crack: Boolean = true) : Drawable() {
	private val host = pet.rootView
	private val paint = Paint().apply { isFilterBitmap = false }
	private val source = Rect()
	private val target = RectF()
	private val start_x: Float
	private val start_y: Float
	private val flight_frames = sheet.width / 120
	private val impact_at = 340L
	private var impact_x = 0f
	private var impact_y = 0f
	private val crack_duration = 2800L
	private val crack_bitmap = BitmapFactory.decodeResource(pet.resources, R.drawable.tux_screen_crack)
	private val crack_target = RectF()
	private var age = 0L
	private var started = 0L
	private var playing = false
	private val tick = object : Runnable {
		override fun run() {
			if (!playing) return
			age = SystemClock.uptimeMillis() - started
			val total_duration = if (show_impact_crack) impact_at + crack_duration else impact_at
			if (!host.isAttachedToWindow || age >= total_duration) {
				remove()
				return
			}
			invalidateSelf()
			host.postOnAnimation(this)
		}
	}

	init {
		val pet_location = IntArray(2)
		val host_location = IntArray(2)
		pet.getLocationInWindow(pet_location)
		host.getLocationInWindow(host_location)
		start_x = pet_location[0] - host_location[0] + x
		start_y = pet_location[1] - host_location[1] + y
	}



	fun start() {
		if (playing || !host.isAttachedToWindow || host.width <= 0 || host.height <= 0) return
		setBounds(0, 0, host.width, host.height)
		started = SystemClock.uptimeMillis()
		age = 0L
		playing = true
		host.overlay.add(this)
		host.postOnAnimation(tick)
	}



	fun remove() {
		playing = false
		host.removeCallbacks(tick)
		host.overlay.remove(this)
	}



	override fun onBoundsChange(bounds: Rect) {
		impact_x = bounds.exactCenterX()
		impact_y = bounds.exactCenterY()
		crack_target.set(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat())
	}



	override fun draw(canvas: Canvas) {
		if (!playing) return
		if (show_impact_crack && age >= impact_at) {
			val fade = ((impact_at + crack_duration - age) / 650f).coerceIn(0f, 1f)
			paint.alpha = (255 * fade).toInt()
			canvas.drawBitmap(crack_bitmap, null, crack_target, paint)
			return
		}

		val progress = (age / (impact_at - 1).toFloat()).coerceIn(0f, 1f)
		val x = start_x + (impact_x - start_x) * progress
		val y = start_y + (impact_y - start_y) * progress
		val frame = (progress * flight_frames).toInt().coerceIn(0, flight_frames - 1)
		val cell = 120
		val end_size = minOf(bounds.width(), bounds.height()) * 1.05f
		val size = initial_size * 0.55f + (end_size - initial_size * 0.55f) * progress
		paint.style = Paint.Style.FILL
		paint.isAntiAlias = false
		paint.alpha = 255
		source.set(frame * cell, 0, (frame + 1) * cell, cell)
		target.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2)
		canvas.drawBitmap(sheet, source, target, paint)
	}



	override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }



	override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter; invalidateSelf() }



	@Suppress("OVERRIDE_DEPRECATION")
	override fun getOpacity() = PixelFormat.TRANSLUCENT
}
