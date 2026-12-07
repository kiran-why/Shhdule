package org.example.rsreuwidget.themes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.SystemClock
import org.example.rsreuwidget.R
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

internal fun scene_resource_for(theme: ScheduleTheme): Int = theme.scene_resource()

internal fun ScheduleTheme.scene_resource(): Int = when (name) {
	"JUNGLE" -> R.drawable.scene_jungle
	"AQUATIC" -> R.drawable.scene_aquatic
	"WINTER" -> R.drawable.scene_winter
	"SPACE" -> R.drawable.scene_space
	"DESERT" -> R.drawable.scene_desert
	"SOFTPAW" -> R.drawable.scene_softpaw
	"SHHWARE" -> R.drawable.scene_shhware
	else -> 0
}



private val dune_points = floatArrayOf(0.865f, 0.83f, 0.805f, 0.82f, 0.85f, 0.875f, 0.86f, 0.837f, 0.837f, 0.837f, 0.815f, 0.80f, 0.825f)



internal fun dune_height(x: Float, width: Float, height: Float): Float {
	val position = (x / width.coerceAtLeast(1f)).coerceIn(0f, 1f) * dune_points.lastIndex
	val index = position.toInt().coerceAtMost(dune_points.lastIndex - 1)
	val fraction = position - index
	val smooth = fraction * fraction * (3f - 2f * fraction)
	return height * (dune_points[index] + (dune_points[index + 1] - dune_points[index]) * smooth)
}



internal fun dune_ground(x: Float, width: Float, height: Float, unit: Float): Float {
	val column = kotlin.math.floor(x.coerceIn(0f, width) / unit) * unit
	return (dune_height(column, width, height) / unit).roundToInt() * unit
}



internal class SceneBackground(context: Context, private val theme: ScheduleTheme) : Drawable() {
	private val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
	private val target = RectF()
	private val density = context.resources.displayMetrics.density
	private val next_frame = Runnable { invalidateSelf() }
	private val start = SystemClock.uptimeMillis()
	private val sprites = when (theme.name) {
		"JUNGLE" -> listOf(R.drawable.pixel_vine, R.drawable.pixel_vine_short)
		"AQUATIC" -> listOf(R.drawable.pixel_seaweed, R.drawable.pixel_bubble)
		"WINTER" -> listOf(R.drawable.pixel_tree, R.drawable.pixel_snow_a, R.drawable.pixel_snow_b, R.drawable.pixel_snow_c)
		"SPACE" -> listOf(R.drawable.pixel_star, R.drawable.pixel_star_small)
		"DESERT" -> listOf(R.drawable.pixel_weed, R.drawable.pixel_weed_roll_1, R.drawable.pixel_weed_roll_2, R.drawable.pixel_weed_roll_3, R.drawable.pixel_weed_roll_4, R.drawable.pixel_weed_roll_5, R.drawable.pixel_weed_roll_6, R.drawable.pixel_weed_roll_7)
		else -> emptyList()
	}.map { BitmapFactory.decodeResource(context.resources, it) }
	private data class Particle(val x: Float, val y: Float, val speed: Float, val size: Int, val phase: Float)
	private val particles = Random(621).let { random ->
		List(36) { Particle(random.nextFloat(), random.nextFloat(), 5f + random.nextFloat()*16f, random.nextInt(1, 3), random.nextFloat()*6.28f) }
	}



	private fun sprite(canvas: Canvas, bitmap: Bitmap, x: Float, y: Float, unit: Float, alpha: Int = 255) {
		val left = (x / unit).roundToInt() * unit
		val top = (y / unit).roundToInt() * unit
		target.set(left, top, left + bitmap.width * unit, top + bitmap.height * unit)
		paint.alpha = alpha
		canvas.drawBitmap(bitmap, null, target, paint)
	}



	override fun draw(canvas: Canvas) {
		val width = bounds.width().toFloat()
		val height = bounds.height().toFloat()
		if (width <= 0f || height <= 0f) return
		val time = (SystemClock.uptimeMillis() - start) / 1000f
		val unit = (density * 2f).roundToInt().coerceAtLeast(1).toFloat()
		canvas.save()
		canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
		canvas.drawColor(theme.background)
		when (theme.name) {
			"JUNGLE" -> for (i in 0..6) {
				val bitmap = sprites[i % 2]
				val scale = if (i % 3 == 1) unit else unit * 1.5f
				val x = width * (i / 6f) - bitmap.width * scale / 2 + sin(time * 0.5f + i) * unit
				sprite(canvas, bitmap, x, -unit * (i % 4), scale, 170)
			}
			"WINTER", "AQUATIC" -> {
				for (i in 0..4) {
					val scale = if (i % 2 == 0) unit * 2 else unit
					val x = width * (i / 4f) - sprites[0].width * scale / 2
					sprite(canvas, sprites[0], x, height - sprites[0].height * scale, scale, 190)
				}
				for ((i, p) in particles.take(25).withIndex()) {
					val travel = (p.y * height + time * p.speed * density) % height
					val y = if (theme.name == "WINTER") travel else height - travel
					val x = p.x * width + sin(time * 0.65f + p.phase) * unit * 2
					val bitmap = if (theme.name == "WINTER") sprites[1 + i % 3] else sprites[1]
					sprite(canvas, bitmap, x, y, unit * p.size / 2, 90 + i % 4 * 23)
				}
			}
			"SPACE" -> {
				for ((i, p) in particles.withIndex()) {
					val alpha = (105 + sin(time * 1.2f + p.phase) * 65).toInt()
					sprite(canvas, sprites[i % 2], p.x * width, p.y * height, unit * p.size / 2, alpha)
				}
				// Occasional diagonal meteor, with a stepped fading tail.
				val age = time % 24f
				if (age in 12f..14.2f) {
					val progress = (age - 12f) / 2.2f
					val cycle = (time / 24f).toInt()
					val x = width * (0.78f + (cycle % 3) * 0.12f - progress * 0.92f)
					val y = height * (0.04f + progress * 0.46f)
					paint.color = theme.primary
					for (i in 0..27) {
						paint.alpha = (245 - i * 8).coerceAtLeast(0)
						val left = ((x + i * unit * 1.5f) / unit).roundToInt() * unit
						val top = ((y - i * unit) / unit).roundToInt() * unit
						val thickness = when { i < 3 -> unit * 3; i < 11 -> unit * 2; else -> unit }
						canvas.drawRect(left, top, left + thickness, top + thickness, paint)
					}
					paint.color = 0xFFFFF0D3.toInt()
					paint.alpha = 255
					val head_x = (x / unit).roundToInt() * unit
					val head_y = (y / unit).roundToInt() * unit
					canvas.drawRect(head_x, head_y, head_x + unit * 2, head_y + unit * 2, paint)
				}
			}
			"DESERT" -> {
				paint.color = 0xFF473224.toInt()
				paint.alpha = 255
				var x = 0f
				while (x < width) {
					val y = dune_ground(width - x, width, height, unit) - height * 0.055f
					canvas.drawRect(x, y, x + unit, height, paint)
					x += unit
				}
				paint.color = theme.surface
				x = 0f
				while (x < width) {
					val y = dune_ground(x, width, height, unit)
					canvas.drawRect(x, y, x + unit, height, paint)
					x += unit
				}
				paint.color = 0xFF795639.toInt()
				for ((i, p) in particles.take(14).withIndex()) {
					val sand_x = (p.x * width / unit).roundToInt() * unit
					val sand_y = dune_ground(sand_x, width, height, unit) + unit * (3 + i % 7)
					paint.alpha = 85
					canvas.drawRect(sand_x, sand_y, sand_x + unit * (2 + i % 4), sand_y + unit, paint)
				}
				val bitmap = sprites[((time * 7f).toInt()) % sprites.size]
				val radius = bitmap.width * unit / 2f
				val center_x = (time * 30f * density) % (width + radius * 2) - radius
				val ground = dune_ground(center_x, width, height, unit)
				sprite(canvas, bitmap, center_x - radius, ground - bitmap.height * unit, unit, 220)
				// A brief, low dust storm; keep the text area readable.
				val storm = time % 39f
				if (storm in 28f..33f) {
					val fade = minOf(storm - 28f, 33f - storm, 1f)
					paint.color = 0xFFD1AB76.toInt()
					for ((i, p) in particles.withIndex()) {
						val dust_x = (p.x * width + storm * density * (28f + p.speed)) % width
						val dust_y = dune_height(dust_x, width, height) - p.y * height * 0.12f
						paint.alpha = (fade * (35 + i % 4 * 14)).toInt()
						val left = (dust_x / unit).roundToInt() * unit
						val top = (dust_y / unit).roundToInt() * unit
						canvas.drawRect(left, top, left + unit * (1 + i % 3), top + unit, paint)
					}
				}
			}
		}
		canvas.restore()
		if (isVisible) scheduleSelf(next_frame, SystemClock.uptimeMillis() + 80L)
	}



	override fun setVisible(visible: Boolean, restart: Boolean): Boolean {
		if (!visible) unscheduleSelf(next_frame) else invalidateSelf()
		return super.setVisible(visible, restart)
	}
	override fun setAlpha(alpha: Int) { paint.alpha = alpha }
	override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter }
	@Suppress("DEPRECATION") override fun getOpacity() = PixelFormat.OPAQUE
}
