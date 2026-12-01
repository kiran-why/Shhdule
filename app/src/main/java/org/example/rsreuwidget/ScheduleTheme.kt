package org.example.rsreuwidget

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.Drawable
import kotlin.random.Random

internal enum class ScheduleTheme(val label: String, val background: Int, val surface: Int,
	val primary: Int, val muted: Int, val border: Int, val selected: Int, val on_selected: Int,
	val accent: Int) {
	SHHWARE("Shhware", Color.BLACK, Color.BLACK, Color.WHITE, 0xFFA0A0A0.toInt(),
		0xFF333333.toInt(), Color.WHITE, Color.BLACK, Color.WHITE),
	VIKUSYA("Softpaw", 0xFFFFFAFD.toInt(), Color.WHITE, 0xFF51345D.toInt(), 0xFF795B86.toInt(),
		0xFFE5CFEA.toInt(), 0xFFEEDAF8.toInt(), 0xFF51345D.toInt(), 0xFFAD5297.toInt()),
	RSREU("RSREU", Color.WHITE, 0xFFF1F6FA.toInt(), 0xFF243746.toInt(), 0xFF576F7E.toInt(),
		0xFFC9DCE9.toInt(), 0xFF246DA8.toInt(), Color.WHITE, 0xFF246DA8.toInt())
}



internal fun schedule_theme(context: Context): ScheduleTheme {
	val name = preferences(context).getString("interface_theme", ScheduleTheme.SHHWARE.name)
	return ScheduleTheme.values().firstOrNull { it.name == name } ?: ScheduleTheme.SHHWARE
}



internal class VikusyaBackground(context: Context) : Drawable() {
	private val paw = BitmapFactory.decodeResource(context.resources, R.drawable.theme_paw)
	private val heart = BitmapFactory.decodeResource(context.resources, R.drawable.theme_heart)
	private val density = context.resources.displayMetrics.density
	private val paint = Paint().apply { isFilterBitmap = false }
	private val target = RectF()
	private val pink = PorterDuffColorFilter(0xFFE8A2C7.toInt(), PorterDuff.Mode.SRC_IN)
	private val purple = PorterDuffColorFilter(0xFFC9A3EA.toInt(), PorterDuff.Mode.SRC_IN)



	override fun draw(canvas: Canvas) {
		canvas.drawColor(ScheduleTheme.VIKUSYA.background)
		if (bounds.isEmpty) return
		val random = Random(621)
		val columns = (bounds.width() / (125f * density)).toInt().coerceAtLeast(2)
		val rows = (bounds.height() / (110f * density)).toInt().coerceAtLeast(1)
		val step_x = bounds.width().toFloat() / columns
		val step_y = bounds.height().toFloat() / rows

		for (row in 0 until rows) {
			for (column in 0 until columns) {
				val x = bounds.left + (column + 0.22f + random.nextFloat() * 0.56f) * step_x
				val y = bounds.top + (row + 0.20f + random.nextFloat() * 0.60f) * step_y
				val size = (24f + random.nextFloat() * 28f) * density
				val bitmap = if ((row + column) % 3 == 0) heart else paw
				paint.colorFilter = if (random.nextBoolean()) pink else purple
				paint.alpha = random.nextInt(55, 96)
				target.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2)
				canvas.save()
				canvas.rotate(random.nextFloat() * 76f - 38f, x, y)
				canvas.drawBitmap(bitmap, null, target, paint)
				canvas.restore()
			}
		}
	}



	override fun setAlpha(alpha: Int) {}



	override fun setColorFilter(colorFilter: ColorFilter?) {}



	@Suppress("DEPRECATION")
	override fun getOpacity(): Int = PixelFormat.OPAQUE
}
