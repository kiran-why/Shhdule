package org.example.rsreuwidget.themes

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import org.example.rsreuwidget.R
import org.example.rsreuwidget.settings.preferences
import kotlin.math.abs
import kotlin.math.roundToInt

private fun legacy_eyes_enabled(context: Context): Boolean {
	val prefs = preferences(context)
	return prefs.getInt("shhware_background_mode", if (prefs.getBoolean("shhware_pixel_background", false)) 1 else 0) in 1..4
}



internal fun shhware_web_enabled(context: Context): Boolean =
	preferences(context).getBoolean("shhware_web_enabled", !legacy_eyes_enabled(context))



internal fun shhware_eyes_enabled(context: Context): Boolean =
	preferences(context).getBoolean("shhware_eyes_enabled", legacy_eyes_enabled(context))



internal class ShhwareBackground(
	context: Context,
	private val draw_web: Boolean = true,
	private val draw_eyes: Boolean = true,
	private val fill_background: Boolean = true
) : Drawable() {
	private val show_web = draw_web && shhware_web_enabled(context)
	private val eyes = if (draw_eyes && shhware_eyes_enabled(context)) BitmapFactory.decodeResource(context.resources, R.drawable.shhware_eye_background) else null
	private val image_paint = Paint().apply { isFilterBitmap = false }
	private val image_target = RectF()
	private val density = context.resources.displayMetrics.density
	private val paint = Paint().apply { color = 0x36FFFFFF }
	private val left = make_web(listOf(43 to 0, 40 to 8, 31 to 19, 21 to 32, 8 to 41, 0 to 37),
		listOf(0.24f, 0.46f, 0.72f, 1f))
	private val right = make_web(listOf(39 to 0, 42 to 10, 32 to 24, 17 to 30, 7 to 43, 0 to 40),
		listOf(0.21f, 0.49f, 0.75f, 1f))



	private fun make_web(spokes: List<Pair<Int, Int>>, rings: List<Float>): Set<Pair<Int, Int>> {
		val pixels = mutableSetOf<Pair<Int, Int>>()
		fun line(start: Pair<Int, Int>, end: Pair<Int, Int>) {
			var (x, y) = start
			val (end_x, end_y) = end
			val dx = abs(end_x - x)
			val dy = -abs(end_y - y)
			val sx = if (x < end_x) 1 else -1
			val sy = if (y < end_y) 1 else -1
			var error = dx + dy
			while (true) {
				pixels.add(x to y)
				if (x == end_x && y == end_y) break
				val next = 2 * error
				if (next >= dy) { error += dy; x += sx }
				if (next <= dx) { error += dx; y += sy }
			}
		}
		for (end in spokes) line(0 to 0, end)
		for ((ring_index, fraction) in rings.withIndex()) {
			val points = spokes.mapIndexed { index, (x, y) ->
				val offset = if (ring_index == rings.lastIndex) 0f else ((index * 7 + ring_index * 3) % 5 - 2) * 0.025f
				(x * (fraction + offset)).roundToInt() to (y * (fraction + offset)).roundToInt()
			}
			for ((index, ends) in points.zipWithNext().withIndex()) {
				val (a, b) = ends
				val sag = if ((index + ring_index) % 2 == 0) 0.83f else 0.91f
				val center = ((a.first + b.first) * 0.5f * sag).roundToInt() to
					((a.second + b.second) * 0.5f * sag).roundToInt()
				line(a, center)
				line(center, b)
			}
		}
		return pixels
	}



	private fun web(canvas: Canvas, pixels: Set<Pair<Int, Int>>, cell: Float) {
		for ((x, y) in pixels) canvas.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, paint)
	}



	override fun draw(canvas: Canvas) {
		if (bounds.isEmpty) return
		canvas.save()
		canvas.clipRect(bounds)
		if (fill_background) canvas.drawColor(Color.BLACK)
		eyes?.let { bitmap ->
			val scale = maxOf(bounds.width().toFloat() / bitmap.width, bounds.height().toFloat() / bitmap.height)
			val width = bitmap.width * scale
			val height = bitmap.height * scale
			image_target.set(bounds.exactCenterX() - width / 2, bounds.exactCenterY() - height / 2,
				bounds.exactCenterX() + width / 2, bounds.exactCenterY() + height / 2)
			canvas.drawBitmap(bitmap, null, image_target, image_paint)
		}
		if (!show_web) {
			canvas.restore()
			return
		}
		val cell = (minOf(92f * density, bounds.width() * 0.26f) / 44f).roundToInt().coerceAtLeast(1).toFloat()
		canvas.save()
		canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
		web(canvas, left, cell)
		canvas.restore()
		canvas.save()
		canvas.translate(bounds.right.toFloat(), bounds.top.toFloat())
		canvas.scale(-1f, 1f)
		web(canvas, right, cell)
		canvas.restore()
		canvas.restore()
	}

	override fun setAlpha(alpha: Int) {}
	override fun setColorFilter(colorFilter: ColorFilter?) {}
	override fun getOpacity(): Int = if (fill_background || eyes != null) PixelFormat.OPAQUE else PixelFormat.TRANSLUCENT
}
