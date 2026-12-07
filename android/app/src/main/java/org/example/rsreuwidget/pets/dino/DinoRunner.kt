package org.example.rsreuwidget.pets

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import kotlin.math.max

internal class DinoRunner {
	private var playing = false
	private var failed = false
	private var jump = 0f
	private var velocity = 0f
	private var obstacle = 500f
	private var distance = 0f
	private var field = 320f
	private var buffered = 0f
	private val sprite = listOf("00000011110","00000011111","00000011101","00000011111","10000011100","11000111100","11111111110","01111111000","00111111000","00011110000","00010100000","00010100000")
	private val paint = Paint().apply { isAntiAlias = false; textSize = 10f }

	fun tap() {
		if (!playing || failed) { playing = true; failed = false; obstacle = field + 35; distance = 0f; jump = 0f; velocity = 0f }
		if (jump <= 0f) { velocity = 195f; buffered = 0f } else buffered = 0.13f
	}

	fun draw(canvas: Canvas, width: Float, height: Float, elapsed: Long, color: Int, density: Float) {
		if (width <= 0 || height <= 0) return
		field = width / density
		val dt = elapsed / 1000f
		if (playing && !failed) {
			buffered = max(0f, buffered - dt)
			if (jump > 0f || velocity > 0f) {
				jump = max(0f, jump + velocity * dt - 240f * dt * dt)
				velocity -= 480f * dt
				if (jump == 0f && velocity < 0f) {
					velocity = if (buffered > 0f) 195f else 0f
					buffered = 0f
				}
			}
			obstacle -= (125f + distance / 120f).coerceAtMost(240f) * dt
			distance += dt * 10f
			if (obstacle < -15f) obstacle = field + 30f + kotlin.random.Random.nextInt(10,95)
			if (obstacle - 5f < 39f && obstacle + 5f > 24f && jump < 15f) failed = true
		}
		val ground_color = Color.rgb(128, 128, 128)
		paint.color = ground_color
		canvas.save(); canvas.scale(density,density)
		val ground = height / density
		paint.color = color
		for ((y,row) in sprite.withIndex()) for ((x,bit) in row.withIndex()) if (bit=='1') {
			if (playing && !failed && jump==0f && y==11 && (x==3) == (distance.toInt()%2==0)) continue
			val px = 19f+x*2; val py = ground-24-jump+y*2
			canvas.drawRect(px,py,px+2,py+2,paint)
		}
		if (playing) {
			paint.color = ground_color
			canvas.drawRect(obstacle,ground-17,obstacle+5,ground,paint)
			canvas.drawRect(obstacle-5,ground-11,obstacle,ground-8,paint)
			canvas.drawRect(obstacle-5,ground-15,obstacle-3,ground-9,paint)
			paint.color = color
			canvas.drawText(if (failed) "×  ${distance.toInt()}  ·  TAP" else distance.toInt().toString(),field-90,12f,paint)
		} else canvas.drawText("TAP >",field-65,12f,paint)
		canvas.restore()
	}
}
