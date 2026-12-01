package org.example.rsreuwidget.pets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import kotlin.math.sin
import org.example.rsreuwidget.R
import org.example.rsreuwidget.settings.tr

class CatView(context: Context) : View(context) {
	private val motion = CatMotion()
	private val softpaw_sheet by lazy { BitmapFactory.decodeResource(resources, R.drawable.cat_softpaw) }
	private var softpaw = false
	private var softpaw_head = PointF(20f, 23f)
	private val idle = BitmapFactory.decodeResource(resources, R.drawable.cat_idle)
	private val walk = BitmapFactory.decodeResource(resources, R.drawable.cat_walk)
	private val meow = BitmapFactory.decodeResource(resources, R.drawable.cat_meow)
	private val laying = BitmapFactory.decodeResource(resources, R.drawable.cat_laying)
	private val meow_vfx = BitmapFactory.decodeResource(resources, R.drawable.cat_meow_vfx)
	private val sleep_two = BitmapFactory.decodeResource(resources, R.drawable.cat_sleep_two)
	private val licking_one = BitmapFactory.decodeResource(resources, R.drawable.cat_licking_one)
	private val licking_two = BitmapFactory.decodeResource(resources, R.drawable.cat_licking_two)
	private val stretch = BitmapFactory.decodeResource(resources, R.drawable.cat_stretch)
	private val paint = Paint().apply { isFilterBitmap = false }
	private val source = Rect()
	private val target = RectF()
	private val effect_target = RectF()
	private val density = resources.displayMetrics.density
	private val audio = SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
		AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
			.setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
	).build()
	@Volatile private var sample_ready = false
	@Volatile private var softpaw_sample_ready = false
	private var sample_id = 0
	private var softpaw_sample_id = 0
	private var stream_id = 0
	private var active = false
	private var released = false
	private var last_frame = 0L
	private var heart_jump: Float? = null

	init {
		isClickable = true
		isFocusable = true
		contentDescription = tr(context, "Cat. Tap to meow", "Кот. Нажмите, чтобы мяукнул")
		audio.setOnLoadCompleteListener { _, loaded_id, status ->
			when (loaded_id) {
				sample_id -> sample_ready = status == 0
				softpaw_sample_id -> softpaw_sample_ready = status == 0
			}
		}
		sample_id = audio.load(context, R.raw.cat_meow, 1)
		softpaw_sample_id = audio.load(context, R.raw.cat_softpaw_meow, 1)
		setOnClickListener { play_meow() }
	}



	fun set_softpaw(value: Boolean) {
		softpaw = value
		invalidate()
	}



	fun set_active(value: Boolean) {
		active = value
		last_frame = 0L
		if (!value) {
			if (stream_id != 0 && !released) audio.stop(stream_id)
			stream_id = 0
			motion.stop_meow()
			heart_jump = null
		} else if (!released) invalidate()
	}



	fun release() {
		set_active(false)
		if (!released) {
			released = true
			audio.release()
		}
	}



	private fun play_meow() {
		if (!active || released || heart_jump != null || !motion.start_meow()) return
		val sound = if (softpaw) softpaw_sample_id else sample_id
		val ready = if (softpaw) softpaw_sample_ready else sample_ready
		if (ready) stream_id = audio.play(sound, 1f, 1f, 1, 0, 1f)
		invalidate()
	}



	internal fun terminal_sleep() {
		if (!active || released) return
		if (stream_id != 0) audio.stop(stream_id)
		stream_id = 0
		motion.sleep_for(30000L)
		last_frame = 0L
		invalidate()
	}



	internal fun set_heart_jump(progress: Float?) {
		heart_jump = progress
		last_frame = 0L
		invalidate()
	}



	private fun jump_height(): Float = (heart_jump?.let { sin(it.coerceIn(0f, 1f) * Math.PI).toFloat() } ?: 0f) * 28f * density



	internal fun heart_target(): PointF {
		val sprite_width = minOf(90f * density, width.toFloat())
		val sprite_height = if (softpaw) sprite_width else sprite_width * 24f / 36f
		val limit = (width - sprite_width).coerceAtLeast(0f)
		val left = motion.position.coerceIn(limit * 0.25f, limit * 0.75f)
		if (softpaw) {
			val head_x = if (motion.direction < 0) 32f - softpaw_head.x else softpaw_head.x
			return PointF(left + head_x * sprite_width / 32f,
				(height - sprite_height).coerceAtLeast(0f) - jump_height() + softpaw_head.y * sprite_width / 32f)
		}
		val head_x = if (motion.direction < 0) 10f else 26f
		return PointF(left + head_x * sprite_width / 36f,
			(height - sprite_height).coerceAtLeast(0f) - jump_height() + 10f * sprite_width / 36f)
	}



	internal fun heart_rest_target(): PointF {
		val head = heart_target()
		head.y += jump_height()
		return head
	}



	override fun onDetachedFromWindow() {
		set_active(false)
		super.onDetachedFromWindow()
	}



	override fun onVisibilityAggregated(isVisible: Boolean) {
		super.onVisibilityAggregated(isVisible)
		last_frame = 0L
		if (isVisible && active) invalidate()
	}



	override fun onTouchEvent(event: MotionEvent): Boolean {
		// Keep the empty part of the strip available for scrolling.
		if (event.actionMasked == MotionEvent.ACTION_DOWN && !target.contains(event.x, event.y)) return false
		return super.onTouchEvent(event)
	}



	private fun draw_meow_effect(canvas: Canvas, age: Long, sheet: Bitmap, frame_index: Int) {
		val frame_time = age - 140L
		val frame_count = meow_vfx.width / 16
		if (frame_time < 0L || frame_time >= frame_count * 260L) return
		val frame = (frame_time / 260L).toInt()
		val scale = target.width() / 36f
		// Anchor the effect to the head rather than the standing sprite's mouth.
		val head_x = when (sheet) {
			licking_one -> 19f
			licking_two -> 18f
			sleep_two -> 28f
			laying -> if (frame_index >= 6) 24f else 25f
			else -> 26f
		}
		val head_y = when (sheet) {
			licking_one -> 9f
			licking_two -> 14f
			sleep_two -> 17f
			laying -> if (frame_index >= 6) 16f else 10f
			stretch -> if (frame_index in 2..11) 15f else 10f
			else -> 10f
		}
		val left = target.left + (head_x - 2f) * scale
		val top = target.top + (head_y - 5f) * scale
		source.set(frame * 16, 0, (frame + 1) * 16, 16)
		effect_target.set(left, top, left + 16f * scale, top + 16f * scale)
		canvas.drawBitmap(meow_vfx, source, effect_target, paint)
	}



	private fun draw_softpaw(canvas: Canvas, sprite_width: Float, sprite_height: Float, limit: Float, speaking: Long?) {
		val state = motion.state
		val age = motion.state_age
		val jump = heart_jump
		val row = when {
			jump != null -> 8
			state == CatMotion.State.WALK -> 7
			state == CatMotion.State.SLEEP || state == CatMotion.State.LAY -> 6
			state == CatMotion.State.LICK_ONE -> 2
			state == CatMotion.State.LICK_TWO -> 3
			state == CatMotion.State.STRETCH -> 5
			else -> 0
		}
		val count = when (row) {
			5 -> 8
			7 -> 6
			8 -> 7
			else -> 4
		}
		val frame = if (jump != null) (jump * count).toInt().coerceIn(0, count - 1)
			else if (row == 5) (age / 240L).toInt().coerceIn(0, count - 1)
			else ((age / if (row == 7) 110L else 240L) % count).toInt()
		softpaw_head = when (row) {
			6 -> PointF(21f, 27f)
			8 -> PointF(20f, if (frame in 1..3) 18f else 24f)
			else -> PointF(20f, 23f)
		}
		val left = motion.position.coerceIn(limit * 0.25f, limit * 0.75f)
		val top = (height - sprite_height).coerceAtLeast(0f) - jump_height()
		target.set(left, top, left + sprite_width, top + sprite_height)
		source.set(frame * 32, row * 32, (frame + 1) * 32, (row + 1) * 32)
		canvas.save()
		if (motion.direction < 0) canvas.scale(-1f, 1f, target.centerX(), target.centerY())
		canvas.drawBitmap(softpaw_sheet, source, target, paint)
		if (speaking != null) {
			val effect_frame = ((speaking - 140L) / 260L).toInt()
			if (speaking >= 140L && effect_frame in 0 until meow_vfx.width / 16) {
				val scale = sprite_width / 32f
				val effect_x = left + (softpaw_head.x - 1f) * scale
				val effect_y = top + (softpaw_head.y - 6f) * scale
				source.set(effect_frame * 16, 0, (effect_frame + 1) * 16, 16)
				effect_target.set(effect_x, effect_y, effect_x + 16f * scale, effect_y + 16f * scale)
				canvas.drawBitmap(meow_vfx, source, effect_target, paint)
			}
		}
		canvas.restore()
	}



	override fun onDraw(canvas: Canvas) {
		super.onDraw(canvas)
		val now = SystemClock.uptimeMillis()
		val running = active && isShown && windowVisibility == VISIBLE && !released
		val elapsed = if (running && last_frame != 0L) (now - last_frame).coerceIn(0L, 80L) else 0L
		last_frame = if (running) now else 0L
		val sprite_width = minOf(90f * density, width.toFloat())
		val sprite_height = if (softpaw) sprite_width else sprite_width * 24f / 36f
		val limit = (width - sprite_width).coerceAtLeast(0f)
		if (running && heart_jump == null) motion.advance(elapsed, limit, density * 42f)
		val playing = heart_jump != null
		val speaking = if (playing) null else motion.meow_age
		if (softpaw) {
			draw_softpaw(canvas, sprite_width, sprite_height, limit, speaking)
			if (running) postInvalidateDelayed(32L)
			return
		}
		val state = motion.state
		val state_age = motion.state_age
		val moving = speaking == null && state == CatMotion.State.WALK
		val laying_duration = (laying.width / 36) * 140L
		val falling_asleep = state == CatMotion.State.SLEEP && state_age < laying_duration
		val standing_meow = speaking != null && state == CatMotion.State.IDLE
		val sheet = if (playing) walk else if (standing_meow) meow else when (state) {
			CatMotion.State.IDLE -> idle
			CatMotion.State.WALK -> walk
			CatMotion.State.LAY, CatMotion.State.RISE -> laying
			CatMotion.State.SLEEP -> if (falling_asleep) laying else sleep_two
			CatMotion.State.LICK_ONE -> licking_one
			CatMotion.State.LICK_TWO -> licking_two
			CatMotion.State.STRETCH -> stretch
		}
		val frames = sheet.width / 36
		val frame = when {
			playing -> 2.coerceAtMost(frames - 1)
			standing_meow -> ((speaking ?: 0L) / 220L).toInt().coerceIn(0, frames - 1)
			state == CatMotion.State.RISE -> (frames - 1 - (state_age / 140L).toInt()).coerceIn(0, frames - 1)
			state == CatMotion.State.LAY || falling_asleep || state == CatMotion.State.STRETCH -> (state_age / 140L).toInt().coerceIn(0, frames - 1)
			else -> ((state_age / if (state == CatMotion.State.WALK) 105L else 180L) % frames).toInt()
		}
		source.set(frame * 36, 0, (frame + 1) * 36, 24)
		val top = (height - sprite_height).coerceAtLeast(0f) - jump_height()
		val left = motion.position.coerceIn(limit * 0.25f, limit * 0.75f)
		target.set(left, top, left + sprite_width, top + sprite_height)
		canvas.save()
		if (motion.direction < 0) canvas.scale(-1f, 1f, target.centerX(), target.centerY())
		canvas.drawBitmap(sheet, source, target, paint)
		if (speaking != null) draw_meow_effect(canvas, speaking, sheet, frame)
		canvas.restore()
		if (running) postInvalidateDelayed(if (moving) 32L else 80L)
	}
}
