package org.example.rsreuwidget.effects

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import org.example.rsreuwidget.R
import org.example.rsreuwidget.pets.CatView
import org.example.rsreuwidget.pets.record_heart
import org.example.rsreuwidget.settings.cat_chaos_enabled

internal class HeartFlightView(context: Context) : View(context) {
	private val heart = BitmapFactory.decodeResource(resources, R.drawable.theme_heart_flight)
	private val paint = Paint().apply { isFilterBitmap = false }
	private val rect = RectF()
	private val density = resources.displayMetrics.density
	private var pet: CatView? = null
	private var paw: View? = null
	private var started = 0L
	private data class Particle(val x: Float, val y: Float, val size: Float)
	private data class Target(val headX: Float, val headY: Float, val bodyX: Float, val bodyY: Float)
	private class Flight(
		val start: Long,
		val x: Float,
		val y: Float,
		val size: Float,
		val endX: Float,
		val endY: Float,
		val side: Float,
		val lift: Float,
		val duration: Long,
		val catchable: Boolean,
		val value: Int,
		val particles: List<Particle>
	) {
		var burst = 0L
		var burstX = endX
		var burstY = endY
		var caught = false
	}
	private var jumping = false
	private var focused: Flight? = null
	private var focus_started = 0L
	private val flights = mutableListOf<Flight>()
	var on_catch: ((Int) -> Unit)? = null
	val busy get() = paw != null || flights.isNotEmpty() || focused != null

	init { isClickable = false; isFocusable = false; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

	fun cancel() {
		cancel_hold()
		flights.clear()
		focused = null
		jumping = false
		pet?.set_heart_jump(null)
		pet = null
	}

	fun cancel_hold() {
		paw = null
		invalidate()
	}

	private fun center(view: View): Pair<Float, Float> {
		val origin = IntArray(2); val location = IntArray(2)
		getLocationInWindow(origin); view.getLocationInWindow(location)
		return (location[0] - origin[0] + view.width * view.scaleX / 2f) to (location[1] - origin[1] + view.height * view.scaleY / 2f)
	}

	private fun petTarget(cat: CatView): Target? {
		if (!cat.isAttachedToWindow || !cat.isShown || cat.is_dino()) return null
		val p = center(cat)
		val head = cat.heart_target()
		val rest = cat.heart_rest_target()
		return Target(
			p.first - cat.width / 2f + head.x,
			p.second - cat.height / 2f + head.y,
			p.first - cat.width / 2f + rest.x,
			p.second - cat.height / 2f + rest.y,
		)
	}

	fun hold(view: View, cat: CatView) {
		paw = view
		pet = cat
		started = SystemClock.uptimeMillis()
		invalidate()
	}

	private fun charge_size(now: Long): Float {
		val seconds = (now - started).coerceAtLeast(0L) / 1000f
		return ((18f + 56f * sqrt(seconds * 1.25f)) * density).coerceAtMost(minOf(width, height).coerceAtLeast(1) * 0.82f)
	}

	private fun heart_points(size: Float): Int = ceil((size / density) / 26f).toInt().coerceIn(1, 6)

	fun release_hold() {
		val view = paw ?: return
		val now = SystemClock.uptimeMillis()
		val point = center(view)
		val size = charge_size(now)
		val target = pet?.let { petTarget(it) }
		val points = heart_points(size)
		val totalHearts = (points * 3 + 4).coerceIn(7, 22)
		val aimedHearts = if (target != null) points.coerceIn(1, totalHearts) else 0
		repeat(totalHearts) { index ->
			val catchable = index < aimedHearts
			val particles = List((6 + size / density * (if (catchable) 0.35f else 0.18f)).toInt().coerceIn(6, 40)) {
				Particle(Random.nextFloat() * 2f - 1f, Random.nextFloat() * 2f - 1f, 3f + Random.nextFloat() * 6f)
			}
			val heartSize = (size * (0.32f + Random.nextFloat() * 0.22f)).coerceAtLeast(14f * density)
			val value = heart_points(heartSize)
			val endX: Float
			val endY: Float
			val side: Float
			val lift: Float
			val duration: Long
			if (catchable && target != null) {
				val toHead = Random.nextBoolean()
				endX = (if (toHead) target.headX else target.bodyX) + (Random.nextFloat() * 2f - 1f) * 9f * density
				endY = (if (toHead) target.headY else target.bodyY) + (Random.nextFloat() * 2f - 1f) * 10f * density
				side = (-28f + Random.nextFloat() * 56f) * density
				lift = (98f + Random.nextFloat() * 42f) * density
				duration = 620L + Random.nextLong(0L, 170L)
			} else {
				val angle = (-140f + Random.nextFloat() * 100f) * (PI.toFloat() / 180f)
				val distance = (115f + Random.nextFloat() * 155f + size / density * 0.50f) * density
				endX = point.first + cos(angle) * distance
				endY = point.second + sin(angle) * distance
				side = (-36f + Random.nextFloat() * 72f) * density
				lift = (88f + Random.nextFloat() * 46f) * density
				duration = 540L + Random.nextLong(0L, 220L)
			}
			flights.add(Flight(now + index * 18L, point.first, point.second, heartSize, endX, endY, side, lift, duration, catchable, value, particles))
		}
		paw = null
		invalidate()
	}

	private fun drawHeart(canvas: Canvas, x: Float, y: Float, size: Float, alpha: Int = 255) {
		paint.alpha = alpha
		rect.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2)
		canvas.drawBitmap(heart, null, rect, paint)
	}

	override fun onDraw(canvas: Canvas) {
		val now = SystemClock.uptimeMillis()
		paw?.let {
			val p = center(it)
			val base = charge_size(now)
			val chargeSeconds = (now - started).coerceAtLeast(0L) / 1000f
			val beat = 1f + (0.035f + chargeSeconds.coerceAtMost(1.4f) * 0.02f) * sin((now - started) / 95.0 * Math.PI).toFloat().coerceAtLeast(-0.8f)
			drawHeart(canvas, p.first, p.second, base * beat)
		}
		val target = pet?.let { petTarget(it) }
		var jump: Float? = null
		var focusX: Float? = null
		var bestProgress = -1f
		val chaos = cat_chaos_enabled(context)
		if (!chaos) {
			if (focused != null && now - focus_started >= 520L) focused = null
			if (focused == null && target != null) {
				focused = flights.filter { it.catchable && it.burst == 0L && now >= it.start && now - it.start >= it.duration * 0.45f }
					.minByOrNull { it.start + it.duration }
				if (focused != null) focus_started = now
			}
		} else focused = null
		val iterator = flights.iterator()
		while (iterator.hasNext()) {
			val f = iterator.next()
			if (now < f.start) {
				postInvalidateOnAnimation()
				continue
			}
			if (f.burst == 0L) {
				val t = ((now - f.start) / f.duration.toFloat()).coerceIn(0f, 1f)
				val arc = sin(t * Math.PI).toFloat()
				val x = f.x + (f.endX - f.x) * t + arc * f.side
				val y = f.y + (f.endY - f.y) * t - arc * f.lift
				drawHeart(canvas, x, y, f.size * (1f - 0.18f * t))
				if (f.catchable) {
					if (chaos && t > bestProgress) {
						bestProgress = t
						focusX = x
						jump = (0.14f + t * 0.76f).coerceIn(0f, 0.88f)
					}
					if (target != null && !f.caught) {
						val hitRadius = maxOf(f.size * 0.38f, 18f * density)
						val bodyRadius = hitRadius * 1.58f
						val hitHead = hypot(x - target.headX, y - target.headY) <= hitRadius
						val hitBody = hypot(x - target.bodyX, y - target.bodyY) <= bodyRadius
						if ((chaos || f === focused) && (hitHead || hitBody || (chaos && t >= 0.965f))) {
							f.caught = true
							f.burst = now
							f.burstX = if (hitHead) target.headX else if (hitBody) target.bodyX else x
							f.burstY = if (hitHead) target.headY else if (hitBody) target.bodyY else y
							jump = 0.98f
							focusX = f.burstX
							on_catch?.invoke(record_heart(context, f.value))
							continue
						}
					}
				}
				if (t < 1f) continue
				f.burst = now
				f.burstX = x
				f.burstY = y
			}
			val t = ((now - f.burst) / 430f).coerceIn(0f, 1f)
			if (t >= 1f) {
				iterator.remove()
				continue
			}
			if (f.caught && chaos) {
				jump = maxOf(jump ?: 0f, (0.98f - t * 0.30f).coerceAtLeast(0.1f))
				focusX = f.burstX
			}
			val spreadX = if (f.caught) 92f else 70f
			val spreadY = if (f.caught) 82f else 58f
			for (p in f.particles) drawHeart(canvas,
				f.burstX + p.x * t * spreadX * density,
				f.burstY + p.y * t * spreadY * density,
				p.size * density,
				(255 * (1 - t)).toInt())
		}
		if (!chaos) {
			jump = focused?.let { ((now - focus_started) / 520f).coerceIn(0f, 1f) }
			focusX = focused?.endX
		}
		// Flight coordinates are overlay-local; the pet expects its own local X.
		val local_x = focusX?.let { x -> pet?.let { cat -> x - (center(cat).first - cat.width / 2f) } }
		if (jump != null || jumping) pet?.set_heart_jump(jump, local_x)
		jumping = jump != null
		if (busy) postInvalidateOnAnimation()
	}

	override fun onDetachedFromWindow() {
		cancel()
		super.onDetachedFromWindow()
	}
}
