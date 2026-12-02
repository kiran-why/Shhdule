package org.example.rsreuwidget.effects


import org.example.rsreuwidget.pets.record_heart

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random
import org.example.rsreuwidget.R
import org.example.rsreuwidget.pets.CatView

internal class HeartFlightView(context: Context) : View(context) {
	private data class Particle(val start: Long, val duration: Long, val x: Float, val y: Float,
		val dx: Float, val dy: Float, val size: Float, val rotation: Float, val aimed: Boolean)

	private val heart = BitmapFactory.decodeResource(resources, R.drawable.theme_heart_flight)
	private val paint = Paint().apply { isFilterBitmap = false }
	private val target = RectF()
	private val location = IntArray(2)
	private val origin = IntArray(2)
	private val density = resources.displayMetrics.density
	private val particles = ArrayList<Particle>()
	private var pet: CatView? = null
	private var jump_start: Long? = null
	var on_catch: ((Int) -> Unit)? = null
	val busy get() = particles.isNotEmpty() || jump_start != null

	init {
		isClickable = false
		isFocusable = false
		importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
	}



	fun cancel() {
		particles.clear()
		pet?.set_heart_jump(null)
		pet = null
		jump_start = null
		invalidate()
	}



	fun launch(paw: View, cat: CatView) {
		if (width == 0) return
		if (pet != null && pet !== cat) cancel()
		getLocationInWindow(origin)
		paw.getLocationInWindow(location)
		val x = location[0] - origin[0] + paw.width / 2f
		val y = location[1] - origin[1] + paw.height / 2f
		val now = SystemClock.uptimeMillis()
		val random = Random.Default
		val cat_available = cat.isAttachedToWindow

		// Drop the oldest particles under heavy tapping instead of blocking the button.
		while (particles.size + 14 > 140) particles.removeAt(0)

		for (index in 0 until 14) {
			val aimed = index < 3 && cat_available
			val side = if (index % 2 == 0) -1f else 1f
			val dx = if (aimed) {
				side * (18f + random.nextFloat() * 48f) * density
			} else if (index < 11) {
				val edge = width * (0.12f + random.nextFloat() * 0.50f)
				(if (side < 0f) -edge else width + edge) - x
			} else {
				width * random.nextFloat() - x
			}
			val size = (13f + random.nextFloat() * 15f) * density
			val dy = if (aimed) 0f else -y - size * 2f - height * (0.08f + random.nextFloat() * 0.25f)
			particles.add(Particle(now + random.nextLong(0L, 130L),
				if (aimed) random.nextLong(1250L, 1650L) else random.nextLong(1500L, 2400L),
				x, y, dx, dy, size, side * (15f + random.nextFloat() * 45f), aimed))
		}

		pet = cat
		invalidate()
	}



	override fun onDraw(canvas: Canvas) {
		super.onDraw(canvas)
		val cat = pet ?: return
		
		val now = SystemClock.uptimeMillis()
		val jump = jump_start

		if (jump != null) {
			val progress = (now - jump) / 700f
			if (progress >= 1f) {
				cat.set_heart_jump(null)
				jump_start = null
			} else cat.set_heart_jump(progress.coerceAtLeast(0f))
		}

		getLocationInWindow(origin)
		if (cat.isAttachedToWindow) cat.getLocationInWindow(location)
		val head = cat.heart_target()
		val head_x = location[0] - origin[0] + head.x
		val head_y = location[1] - origin[1] + head.y
		val base_y = location[1] - origin[1] + cat.heart_rest_target().y
		val iterator = particles.iterator()

		while (iterator.hasNext()) {
			val particle = iterator.next()
			val age = now - particle.start
			if (age < 0L) continue
			if (age >= particle.duration) {
				iterator.remove()
				continue
			}
			val fraction = age.toFloat() / particle.duration
			val arc = sin(fraction * Math.PI).toFloat()
			val x: Float
			val y: Float

			if (particle.aimed) {
				// Only a few hearts approach the cat; the others follow independent arcs.
				x = particle.x + (head_x - particle.x) * fraction + particle.dx * arc
				y = particle.y + (base_y - 19f * density - particle.y) * fraction - 32f * density * arc
			} else {
				// Rise across the entire screen; horizontal spread increases gradually.
				x = particle.x + particle.dx * fraction * (0.30f + 0.70f * fraction)
				y = particle.y + particle.dy * fraction * (1.25f - 0.25f * fraction)
			}

			if (particle.aimed && jump_start == null && fraction > 0.50f &&
				abs(x - head_x) < 70f * density && abs(y - base_y) < 115f * density) {
				jump_start = now
				cat.set_heart_jump(0f)
			}

			if (particle.aimed && jump_start != null && abs(x - head_x) < 16f * density && abs(y - head_y) < 18f * density) {
				iterator.remove()
				val score = record_heart(context)
				on_catch?.invoke(score)
				continue
			}
			val size = particle.size * (1f - 0.15f * fraction)
			if (!particle.aimed && (x + size < 0f || x - size > width || y + size < 0f)) {
				iterator.remove()
				continue
			}
			paint.alpha = if (!particle.aimed || fraction < 0.72f) 255
				else (255f * (1f - fraction) / 0.28f).toInt().coerceIn(0, 255)
			target.set(x - size / 2f, y - size / 2f, x + size / 2f, y + size / 2f)
			canvas.save()
			canvas.rotate(particle.rotation * fraction, x, y)
			canvas.drawBitmap(heart, null, target, paint)
			canvas.restore()
		}

		if (particles.isNotEmpty() || jump_start != null) postInvalidateOnAnimation() else pet = null
	}



	override fun onDetachedFromWindow() {
		cancel()
		super.onDetachedFromWindow()
	}
}
