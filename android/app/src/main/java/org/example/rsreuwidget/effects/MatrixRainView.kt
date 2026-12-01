package org.example.rsreuwidget.effects

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import kotlin.math.ceil
import kotlin.random.Random

internal class MatrixRainView(context: Context) : View(context) {
	private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
		typeface = Typeface.MONOSPACE
		textSize = 14f * resources.displayMetrics.density
	}
	private val cell_width = ceil(paint.measureText("W")).coerceAtLeast(1f)
	private val cell_height = ceil(paint.fontSpacing).coerceAtLeast(1f)
	private val glyphs = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ@#%&+*<>".map { it.toString() }
	private val random = Random.Default
	private var streams = emptyArray<Stream>()
	private var last_frame = 0L
	private var rows = 0

	private class Stream(var head: Float, val speed: Float, val trail: Int, val seed: Int)



	override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
		super.onSizeChanged(w, h, oldw, oldh)
		rows = ceil(h / cell_height).toInt()
		streams = Array(ceil(w / cell_width).toInt()) {
			Stream(-random.nextFloat() * rows, 8f + random.nextFloat() * 18f,
				random.nextInt(6, 20), random.nextInt(0, 100_000))
		}
		last_frame = 0L
	}



	override fun onDraw(canvas: Canvas) {
		super.onDraw(canvas)
		canvas.drawColor(Color.BLACK)
		if (rows == 0 || !isShown || windowVisibility != VISIBLE) {
			last_frame = 0L
			return
		}
		val now = SystemClock.uptimeMillis()
		val dt = if (last_frame == 0L) 0f else (now - last_frame).coerceIn(0L, 100L) / 1000f
		last_frame = now
		val tick = (now / 120L % 10_000L).toInt()
		for ((column, stream) in streams.withIndex()) {
			stream.head += stream.speed * dt
			if (stream.head - stream.trail > rows)
				stream.head = -random.nextFloat() * rows * 0.6f
			val head = stream.head.toInt()
			for (offset in 0 until stream.trail) {
				val row = head - offset
				if (row !in 0 until rows) continue
				val green = 45 + 180 * (stream.trail - offset) / stream.trail
				paint.color = if (offset == 0) 0xFFD8FFDD.toInt() else Color.rgb(0, green, green / 5)
				val index = (stream.seed + row * 17 + tick / (1 + row % 5)) % glyphs.size
				canvas.drawText(glyphs[index], column * cell_width, row * cell_height - paint.ascent(), paint)
			}
		}
		postInvalidateDelayed(50L)
	}



	override fun onWindowVisibilityChanged(visibility: Int) {
		super.onWindowVisibilityChanged(visibility)
		last_frame = 0L
		if (visibility == VISIBLE) invalidate()
	}
}
