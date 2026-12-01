package org.example.rsreuwidget.effects

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.widget.ImageView
import org.example.rsreuwidget.R

internal class PawButton(context: Context) : ImageView(context) {
	private val glow = BitmapFactory.decodeResource(resources, R.drawable.theme_paw_glow)
	private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
	private val bounds = RectF()
	private var flash_start: Long? = null

	fun flash() {
		flash_start = SystemClock.uptimeMillis()
		invalidate()
	}



	override fun onDraw(canvas: Canvas) {
		val start = flash_start
		if (start != null) {
			val progress = ((SystemClock.uptimeMillis() - start) / 360f).coerceIn(0f, 1f)
			val size = minOf(width - paddingLeft - paddingRight, height - paddingTop - paddingBottom).coerceAtLeast(0)
			val radius = size * (64f / 48f) / 2f
			bounds.set(width / 2f - radius, height / 2f - radius, width / 2f + radius, height / 2f + radius)
			paint.alpha = (105f * (1f - progress)).toInt()
			canvas.drawBitmap(glow, null, bounds, paint)
			if (progress < 1f) postInvalidateOnAnimation() else flash_start = null
		}
		super.onDraw(canvas)
	}
}
