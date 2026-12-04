package org.example.rsreuwidget.themes

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Shader
import android.graphics.drawable.Drawable
import kotlin.math.roundToInt
import org.example.rsreuwidget.R

internal class SoftpawBackground(context: Context) : Drawable() {
	private val paint = Paint().apply {
		val tile = BitmapFactory.decodeResource(context.resources, R.drawable.softpaw_pattern)
		val scale = (context.resources.displayMetrics.density * 1.7f).roundToInt().coerceAtLeast(1).toFloat()
		shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
			setLocalMatrix(Matrix().apply { setScale(scale, scale) })
		}
		isFilterBitmap = false
	}

	override fun draw(canvas: Canvas) = canvas.drawRect(bounds, paint)

	override fun setAlpha(alpha: Int) {
		paint.alpha = alpha
		invalidateSelf()
	}

	override fun setColorFilter(colorFilter: ColorFilter?) {
		paint.colorFilter = colorFilter
		invalidateSelf()
	}

	@Suppress("DEPRECATION")
	override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
