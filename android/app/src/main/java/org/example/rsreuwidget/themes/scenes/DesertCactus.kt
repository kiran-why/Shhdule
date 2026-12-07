package org.example.rsreuwidget.themes

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import android.view.MotionEvent
import org.example.rsreuwidget.R
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.tr
import kotlin.math.roundToInt

internal class DesertCactus(context: Context) : View(context) {
	private val prefs = preferences(context)
	private var water = prefs.getInt("desert_cactus_water", 0).coerceIn(0, 30)
	private var watered_at = 0L
	private val density = resources.displayMetrics.density
	private val paint = Paint().apply { isAntiAlias = false; isFilterBitmap = false }
	private val target = RectF()
	private val stages = intArrayOf(R.drawable.pixel_cactus_0, R.drawable.pixel_cactus_1, R.drawable.pixel_cactus_2, R.drawable.pixel_cactus_3)
		.map { BitmapFactory.decodeResource(resources, it) }

	init {
		isClickable = true
		isFocusable = true
		defaultFocusHighlightEnabled = false
		contentDescription = tr(context, "Water the cactus", "Полить кактус", "Arroser le cactus")
		setOnClickListener {
			water = (water + 1).coerceAtMost(30)
			prefs.edit().putInt("desert_cactus_water", water).apply()
			watered_at = SystemClock.uptimeMillis()
			invalidate()
		}
	}



	override fun onTouchEvent(event: MotionEvent): Boolean {
		if (event.actionMasked == MotionEvent.ACTION_DOWN) {
			val padding = 16f * density
			if (event.x !in (target.left - padding)..(target.right + padding) ||
				event.y !in (target.top - padding)..(target.bottom + padding)) return false
			parent?.requestDisallowInterceptTouchEvent(true)
		}
		if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL)
			parent?.requestDisallowInterceptTouchEvent(false)
		return super.onTouchEvent(event)
	}



	override fun onDraw(canvas: Canvas) {
		val sprite = stages[when { water < 4 -> 0; water < 10 -> 1; water < 18 -> 2; else -> 3 }]
		val unit = (density * 2.5f).roundToInt().coerceAtLeast(1).toFloat()
		val center = width * 0.67f
		val stem_center = if (water < 4) 1.5f else if (water < 10) 4.5f else 7f
		val left = center - stem_center * unit
		val grid = (density * 2f).roundToInt().coerceAtLeast(1).toFloat()
		val bottom = dune_ground(center, width.toFloat(), height.toFloat(), grid) + grid
		target.set(left, bottom - sprite.height * unit, left + sprite.width * unit, bottom)
		paint.alpha = 255
		canvas.drawBitmap(sprite, null, target, paint)
		val age = SystemClock.uptimeMillis() - watered_at
		if (age in 0..550L) {
			val progress = age / 550f
			paint.color = 0xFF8AC4CE.toInt()
			paint.alpha = (255 * (1f-progress)).toInt()
			for (i in 0..4) {
				val x = target.centerX() + (i-2) * 7f * density
				val y = target.top - (1f-progress)*18f*density + (i%2)*4*density
				canvas.drawRect(x,y,x+unit,y+unit*2,paint)
			}
			postInvalidateOnAnimation()
		}
	}
}
