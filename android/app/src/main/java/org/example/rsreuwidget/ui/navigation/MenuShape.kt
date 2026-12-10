package org.example.rsreuwidget.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Region
import android.graphics.drawable.Drawable
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.preferences
import kotlin.random.Random

internal enum class MenuStyle { CLASSIC, ROUNDED, DRIP }

internal fun fullscreen_menu(context: Context): Boolean = preferences(context).getBoolean("menu_fullscreen", true)



internal val selectable_menu_styles = listOf(MenuStyle.CLASSIC, MenuStyle.ROUNDED)



internal fun menu_style(context: Context): MenuStyle {
	val prefs = preferences(context)
	val saved = prefs.getInt("menu_style", MenuStyle.CLASSIC.ordinal)
	val style = selectable_menu_styles.find { it.ordinal == saved } ?: MenuStyle.CLASSIC
	if (style.ordinal != saved) prefs.edit().putInt("menu_style", style.ordinal).apply()
	return style
}



internal fun MainActivity.menu_shape(style: MenuStyle, preview: Boolean = false, fragment: Int = 0, fill_alpha: Int = 255): Drawable =
	MenuSurface(style, if (preview) palette.primary else palette.background, border, dp(1).coerceAtLeast(1).toFloat(),
		dp(if (preview) 1 else 2).coerceAtLeast(1) / 2f, dp(if (preview) 5 else 14).toFloat(), fragment, preview,
		if (preview) 255 else fill_alpha.coerceIn(0, 255))



private class MenuSurface(
	private val style: MenuStyle, fill: Int, border: Int, stroke: Float,
	private val pixel: Float, private val radius: Float, private val fragment: Int, private val preview: Boolean, fill_alpha: Int
) : Drawable() {
	private val shape = Path()
	private val specks = Path()
	private val ink = Paint().apply { color = border }
	private val body = Paint().apply {
		color = android.graphics.Color.argb(fill_alpha, android.graphics.Color.red(fill), android.graphics.Color.green(fill), android.graphics.Color.blue(fill))
		isAntiAlias = this@MenuSurface.style == MenuStyle.ROUNDED
	}
	private val outline = Paint(body).apply {
		color = border
		this.style = Paint.Style.STROKE
		strokeWidth = stroke
	}

	override fun onBoundsChange(bounds: Rect) {
		shape.reset()
		specks.reset()
		val inset = outline.strokeWidth / 2
		val left = bounds.left.toFloat()
		val top = bounds.top + inset
		val bottom = bounds.bottom - inset
		val right = bounds.right - inset
		if (bottom <= top || right <= left) return

		if (style == MenuStyle.DRIP) {
			val cols = ((right - left) / pixel).toInt().coerceAtLeast(1)
			val rows = ((bottom - top) / pixel).toInt().coerceAtLeast(1)
			val region = Region()
			if (preview && rows >= 16) {
				val split = rows * 3 / 5
				drip_fragment(region, specks, cols, 0, split, 1)
				drip_fragment(region, specks, cols, split + 1, rows, 2)
			} else {
				drip_fragment(region, specks, cols, 0, rows, fragment)
			}
			region.getBoundaryPath(shape)
			val transform = Matrix().apply {
				setScale((right - left) / cols, (bottom - top) / rows)
				postTranslate(left, top)
			}
			shape.transform(transform)
			specks.transform(transform)
			return
		}

		val r = if (style == MenuStyle.ROUNDED) minOf(radius, (bottom - top) / 2, right - left) else 0f
		// Filling implicitly closes this path. Stroking leaves the screen edge open.
		shape.moveTo(left, top)
		shape.lineTo(right - r, top)
		shape.quadTo(right, top, right, top + r)
		shape.lineTo(right, bottom - r)
		shape.quadTo(right, bottom, right - r, bottom)
		shape.lineTo(left, bottom)
	}

	private fun drip_fragment(region: Region, dots: Path, cols: Int, top: Int, bottom: Int, seed: Int) {
		val random = Random(5371 + seed * 179)
		val side_depth = minOf(16, cols / 3)
		val lower_depth = minOf(17, (bottom - top) / 3)
		val wall = cols - side_depth
		val floor = bottom - lower_depth
		region.op(-3, top, wall, floor, Region.Op.UNION)

		fun stamp_down(left: Int, root: Int, width: Int, length: Int, flip: Boolean) {
			for (step in 0 until length) {
				val mask = drip_mask[step * drip_mask.size / length]
				val y = root + step
				for (lane in 0 until width) {
					val bit = if (flip) width - 1 - lane else lane
					if (mask and (1 shl bit) == 0) continue
					val x = left + lane
					if (step < 2) region.op(x, y, x + 1, y + 1, Region.Op.UNION)
					else dots.addRect(x.toFloat(), y.toFloat(), x + 1f, y + 1f, Path.Direction.CW)
				}
			}
		}

		if (lower_depth >= 3) {
			var x = 3 + random.nextInt(2, 7)
			while (x + 7 <= wall) {
				val length = random.nextInt((lower_depth / 3).coerceAtLeast(2), lower_depth + 1)
				val flip = random.nextBoolean()
				val width = random.nextInt(4, 8)
				stamp_down(x, floor, width, length, flip)
				x += width + random.nextInt(1, 10)
			}
		}

		if (side_depth < 4) return
		// Spread the streams along the wall, with the last one hanging below the corner.
		val height = floor - top
		val count = ((height + 15) / 31).coerceAtLeast(1)
		for (i in 0 until count) {
			val start = top + height * i / count + random.nextInt(1, 8)
			val last = i == count - 1
			val end = if (last) bottom else top + height * (i + 1) / count - random.nextInt(1, 8)
			val length = end - start
			if (length < 7) continue
			val reach = minOf(side_depth, random.nextInt(7, 16), length / 3)
			val tip_length = minOf(9, length / 4)
			val solid = length - tip_length
			val bend = minOf(solid / 2, reach + 3)
			val strand = random.nextInt(2, 4).coerceAtMost(reach)

			for (step in 0 until solid) {
				// The outer contour leaves the wall gradually. The inner contour follows
				// a few rows later, peeling a narrow vertical stream off the surface.
				val outer = 1 + (reach - 1) * minOf(step, bend) / bend
				val inner = (reach - strand) * (step - bend / 2).coerceIn(0, bend) / bend
				val tip_inset = if (step >= solid - 2 && strand >= 3) 1 else 0
				region.op(wall + inner, start + step, wall + outer - tip_inset, start + step + 1, Region.Op.UNION)
			}
			val tip = wall + reach - (strand + 1) / 2
			for (step in 0 until tip_length) {
				if (step != 0 && step != 2 && step != 5 && step != 8) continue
				val y = (start + solid + step).toFloat()
				dots.addRect(tip.toFloat(), y, tip + 1f, y + 1f, Path.Direction.CW)
			}
		}
	}

	override fun draw(canvas: Canvas) {
		val saved = canvas.save()
		canvas.clipRect(bounds)
		canvas.drawPath(shape, body)
		if (preview) canvas.drawPath(shape, outline)
		if (!specks.isEmpty) canvas.drawPath(specks, ink)
		canvas.restoreToCount(saved)
	}

	override fun setAlpha(alpha: Int) {
		ink.alpha = alpha
		body.alpha = alpha
		outline.alpha = alpha
		invalidateSelf()
	}

	override fun setColorFilter(filter: ColorFilter?) {
		ink.colorFilter = filter
		body.colorFilter = filter
		outline.colorFilter = filter
		invalidateSelf()
	}

	@Suppress("OVERRIDE_DEPRECATION")
	override fun getOpacity() = PixelFormat.TRANSLUCENT
}


// Each row advances downward. Blank rows break the last threads into dots.
private val drip_mask = intArrayOf(
	0b1111111, 0b1111111, 0b1110111, 0b1111110,
	0b1010111, 0b0101010, 0b1010101, 0b0101010,
	0b0010101, 0b0100010, 0b0010100, 0b0000010,
	0b0010100, 0b0000000, 0b0000100, 0b0000000,
	0b0000000, 0b0000100
)
