package org.example.rsreuwidget.effects

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import org.example.rsreuwidget.R
import org.example.rsreuwidget.pets.CatView
import org.example.rsreuwidget.pets.record_heart

internal class HeartFlightView(context: Context) : View(context) {
	private val heart = BitmapFactory.decodeResource(resources, R.drawable.theme_heart_flight)
	private val paint = Paint().apply { isFilterBitmap = false }
	private val rect = RectF()
	private val density = resources.displayMetrics.density
	private var pet: CatView? = null
	private var paw: View? = null
	private var started = 0L
	private var released = 0L
	private var burst = 0L
	private var size = 0f
	private var x = 0f
	private var y = 0f
	private var end_x = 0f
	private var end_y = 0f
	private data class Particle(val x: Float, val y: Float, val size: Float)
	private var particles = emptyList<Particle>()
	var on_catch: ((Int) -> Unit)? = null
	val busy get() = paw != null || released != 0L || burst != 0L

	init { isClickable = false; isFocusable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

	fun cancel() {
		paw = null; pet?.set_heart_jump(null); pet = null; released = 0; burst = 0; invalidate()
	}

	private fun center(view: View): Pair<Float, Float> {
		val origin = IntArray(2); val location = IntArray(2)
		getLocationInWindow(origin); view.getLocationInWindow(location)
		return (location[0] - origin[0] + view.width * view.scaleX / 2f) to (location[1] - origin[1] + view.height * view.scaleY / 2f)
	}

	fun hold(view: View, cat: CatView) {
		cancel(); paw = view; pet = cat; started = SystemClock.uptimeMillis(); invalidate()
	}

	private fun charge_size(now: Long): Float {
		val seconds = (now - started).coerceAtLeast(0L) / 1000f
		return ((18f + 32f * sqrt(seconds)) * density).coerceAtMost(minOf(width, height).coerceAtLeast(1) * 0.80f)
	}



	fun release_hold() {
		val view = paw ?: return
		val now = SystemClock.uptimeMillis(); val point = center(view)
		x = point.first; y = point.second
		size = charge_size(now)
		particles = List((8 + size / density * 0.55f).toInt().coerceIn(8, 100)) {
			Particle(Random.nextFloat() * 2f - 1f, Random.nextFloat() * 2f - 1f, 4f + Random.nextFloat() * 7f)
		}
		paw = null; released = now; invalidate()
	}

	private fun draw_heart(canvas: Canvas, x: Float, y: Float, size: Float, alpha: Int = 255) {
		paint.alpha = alpha; rect.set(x-size/2,y-size/2,x+size/2,y+size/2)
		canvas.drawBitmap(heart,null,rect,paint)
	}

	override fun onDraw(canvas: Canvas) {
		val now = SystemClock.uptimeMillis()
		paw?.let { val p = center(it); draw_heart(canvas, p.first, p.second, charge_size(now)) }
		if (released != 0L) {
			val t = ((now-released)/850f).coerceIn(0f,1f)
			val cat = pet
			if (cat != null && cat.isAttachedToWindow) {
				val p = center(cat); val head = cat.heart_target()
				end_x = p.first-cat.width/2f+head.x; end_y = p.second-cat.height/2f+head.y
			} else { end_x = x; end_y = y-60*density }
			val arc = sin(t*Math.PI).toFloat()
			draw_heart(canvas, x + (end_x-x)*t + arc*36*density, y + (end_y-y)*t - arc*50*density, size * (1f - 0.85f*t))
			if (t >= 1f) { released = 0; burst = now; if (cat?.isAttachedToWindow == true) on_catch?.invoke(record_heart(context)) }
		}
		if (burst != 0L) {
			val t = ((now-burst)/450f).coerceIn(0f,1f)
			for (particle in particles) draw_heart(canvas, end_x + particle.x * t * 90 * density, end_y + particle.y * t * 75 * density, particle.size * density, (255 * (1-t)).toInt())
			pet?.set_heart_jump(t)
			if (t >= 1f) { pet?.set_heart_jump(null); burst = 0; pet = null }
		}
		if (busy) postInvalidateOnAnimation()
	}

	override fun onDetachedFromWindow() { cancel(); super.onDetachedFromWindow() }
}
