package org.example.rsreuwidget.pets

import org.example.rsreuwidget.settings.cat_choice
import org.example.rsreuwidget.settings.resolved_cat_choice
import org.example.rsreuwidget.settings.sounds_enabled

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.media.MediaPlayer
import android.os.SystemClock
import android.view.MotionEvent
import android.widget.FrameLayout
import kotlin.math.sin
import org.example.rsreuwidget.R
import org.example.rsreuwidget.settings.tr

class CatView(context: Context) : FrameLayout(context) {
	private val motion = CatMotion()
	private val softpaw_sheet by lazy { BitmapFactory.decodeResource(resources, R.drawable.cat_softpaw) }
	private var softpaw = false
	private val dino = DinoRunner()
	private var dino_color = android.graphics.Color.WHITE
	internal fun is_dino() = variant == 16
	fun shake() {
		if (active && !is_dino() && !tux_throwing) {
			heart_jump = null
			heart_seek_x = null
			motion.panic()
			invalidate()
		}
	}
	private var softpaw_sound = false
	private var variant = 0
	private var extra_pet: ExtraPet? = null
	private var extra_sheets = emptyMap<String, Bitmap>()
	private var extra_idle_height = 32
	private var extra_visible_bottom = 32
	private var tux_taps = 0
	private var tux_throwing = false
	private var tux_idle_action: String? = null
	private var tux_idle_action_started = 0L
	private var tux_next_idle_action = 0L
	private var book_sheet: Bitmap? = null
	private var summon_sheet: Bitmap? = null
	private var flag_idle_sheet: Bitmap? = null
	private var flag_hit_sheet: Bitmap? = null
	private var tux_flag_entity: TuxFlagEntity? = null
	private val summon_frame_count = tux_summon_frames
	private val summon_frame_delay = 92L
	private val throw_frames = intArrayOf(1, 6, 10, 11, 15)
	private val throw_frame_delay = 65L
	private var book_flight: TuxBookFlight? = null
	private var tux_throw_show_impact = true
	private var extra_head = PointF(0.5f, 0.4f)
	private var variant_sheets = emptyMap<String, Bitmap>()
	private var softpaw_head = PointF(20f, 23f)
	private val original_idle by lazy { BitmapFactory.decodeResource(resources, R.drawable.cat_idle) }
	private val idle get() = variant_sheets["idle"] ?: original_idle
	private val original_walk by lazy { BitmapFactory.decodeResource(resources, R.drawable.cat_walk) }
	private val walk get() = variant_sheets["walk"] ?: original_walk
	private val original_meow by lazy { BitmapFactory.decodeResource(resources, R.drawable.cat_meow) }
	private val meow get() = variant_sheets["meow"] ?: original_meow
	private val original_laying by lazy { BitmapFactory.decodeResource(resources, R.drawable.cat_laying) }
	private val laying get() = variant_sheets["laying"] ?: original_laying
	private val meow_vfx = BitmapFactory.decodeResource(resources, R.drawable.cat_meow_vfx)
	private val original_sleep_two by lazy { BitmapFactory.decodeResource(resources, R.drawable.cat_sleep_two) }
	private val sleep_two get() = variant_sheets["sleep_two"] ?: original_sleep_two
	private val original_licking_one by lazy { BitmapFactory.decodeResource(resources, R.drawable.cat_licking_one) }
	private val licking_one get() = variant_sheets["licking_one"] ?: original_licking_one
	private val original_licking_two by lazy { BitmapFactory.decodeResource(resources, R.drawable.cat_licking_two) }
	private val licking_two get() = variant_sheets["licking_two"] ?: original_licking_two
	private val original_stretch by lazy { BitmapFactory.decodeResource(resources, R.drawable.cat_stretch) }
	private val stretch get() = variant_sheets["stretch"] ?: original_stretch
	private val paint = Paint().apply { isFilterBitmap = false }
	private val source = Rect()
	private val target = RectF()
	private val effect_target = RectF()
	private val density = resources.displayMetrics.density
	private var audio: MediaPlayer? = null
	private var active = false
	private var released = false
	private var last_frame = 0L
	private var heart_jump: Float? = null
	private var heart_seek_x: Float? = null

	init {
		setWillNotDraw(false)
		isClickable = true
		isFocusable = true
		contentDescription = tr(context, "Cat. Tap to meow", "Кот. Нажмите, чтобы мяукнул", "Chat. Touchez pour le faire miauler")
		setOnClickListener { play_meow() }
	}



	fun set_softpaw(value: Boolean) {
		val saved = cat_choice(context)
		val theme = org.example.rsreuwidget.themes.schedule_theme(context)
		dino_color = theme.primary
		val choice = if (saved == 0 && theme.name == "DESERT") 16 else resolved_cat_choice(saved, value)
		softpaw_sound = value
		softpaw = choice == 7
		if (variant != choice) {
			remove_tux_flag()
			cancel_book_throw()
			tux_taps = 0
			variant = choice
			extra_pet = if (choice > 7 && choice != 16) available_extra_pets(context).firstOrNull { it.id == choice } else null
			extra_sheets = extra_pet?.let { pet -> listOf("idle", "walk", "rest", "jump", "fall", "slide", "attack", "hurt", "displeased", "throw_book", "tea_break", "beret_tip").mapNotNull { action ->
				pet.load(context, action)?.let { action to it }
			}.toMap() }.orEmpty()
			tux_idle_action = null
			tux_idle_action_started = 0L
			tux_next_idle_action = if (extra_pet?.key == "comrade_tux") SystemClock.uptimeMillis() + kotlin.random.Random.nextLong(2500L, 6500L) else 0L
			if (extra_sheets["idle"] == null) extra_pet = null
			book_sheet = if (extra_pet?.key == "comrade_tux") load_book_sheet("book_flight", 120) else null
			summon_sheet = if (extra_pet?.key == "comrade_tux") load_sprite("summon.webp")?.takeIf { it.width == 2048 && it.height == 86 } else null
			flag_idle_sheet = if (extra_pet?.key == "comrade_tux") load_sprite("flag_idle.png")?.takeIf { it.width == 960 && it.height == 104 } else null
			flag_hit_sheet = if (extra_pet?.key == "comrade_tux") load_sprite("flag_hit.png")?.takeIf { it.width == 1560 && it.height == 104 } else null
			extra_idle_height = extra_pet?.let { pet ->
				val sheet = extra_sheets.getValue("idle")
				val pixels = IntArray(sheet.width * sheet.height)
				sheet.getPixels(pixels, 0, sheet.width, 0, 0, sheet.width, sheet.height)
				extra_visible_bottom = ((0 until pet.cell).lastOrNull { y ->
					(0 until pet.cell.coerceAtMost(sheet.width)).any { x -> pixels[y * sheet.width + x] ushr 24 != 0 }
				}?.plus(1) ?: pet.cell).coerceAtLeast(1)
				(0 until pet.cell).count { y -> (0 until sheet.width).any { x -> pixels[y * sheet.width + x] ushr 24 != 0 } }.coerceAtLeast(1)
			} ?: 32
			if (extra_pet == null) extra_visible_bottom = 32
			motion.stop_meow()
			motion.cancel_reaction()
			variant_sheets = if (choice in 1..6) listOf("idle", "walk", "meow", "laying", "sleep_two", "licking_one", "licking_two", "stretch").associateWith { name ->
				context.assets.open("pets/cat_${choice}/${name}.png").use { BitmapFactory.decodeStream(it) }
			} else emptyMap()
		}
		val pet = extra_pet
		val walk_sheet = extra_sheets["walk"]
		val walk_cycle = if (pet != null && walk_sheet != null)
			(walk_sheet.width / pet.cell) * pet.delay
		else if (softpaw) 660L else 840L
		motion.set_animation_timing(walk_cycle, if (softpaw) 960L else 900L, if (softpaw) 1920L else 1820L)
		contentDescription = if (is_cat()) tr(context, "Cat. Tap to meow", "Кот. Нажмите, чтобы мяукнул", "Chat. Touchez pour le faire miauler")
			else tr(context, "Pet. Tap to interact", "Питомец. Нажмите для взаимодействия", "Compagnon. Touchez pour interagir")
		invalidate()
	}



	private fun load_sprite(name: String): Bitmap? = runCatching {
		context.assets.open("pets/comrade_tux/$name").use { BitmapFactory.decodeStream(it) }
	}.getOrNull()



	private fun load_book_sheet(action: String, cell: Int): Bitmap? = load_sprite("$action.png")
		?.takeIf { it.height == cell && it.width >= cell && it.width % cell == 0 }



	fun set_active(value: Boolean) {
		active = value
		last_frame = 0L
		if (!value) {
			remove_tux_flag()
			tux_idle_action = null
			tux_idle_action_started = 0L
			tux_next_idle_action = 0L
			cancel_book_throw()
			motion.calm()
			stop_sound()
			motion.stop_meow()
			motion.cancel_reaction()
			heart_jump = null
			heart_seek_x = null
		} else if (!released) {
			if (extra_pet?.key == "comrade_tux" && tux_next_idle_action == 0L)
				tux_next_idle_action = SystemClock.uptimeMillis() + kotlin.random.Random.nextLong(2500L, 6500L)
			invalidate()
		}
	}



	fun release() {
		set_active(false)
		if (!released) {
			released = true
			stop_sound()
		}
	}



	private fun play_meow() {
		if (!active || released) return
		if (variant == 16) { dino.tap(); invalidate(); return }
		if (!is_cat()) {
			val pet = extra_pet ?: return
			if (pet.key == "comrade_tux") {
				if (tux_throwing) return
				tux_taps++
				if (tux_taps >= 10) {
					tux_taps = 0
					val throwing = extra_sheets["throw_book"]
					if (throwing != null && book_sheet != null) {
						cancel_book_throw()
						heart_jump = null
						motion.calm()
						tux_throw_show_impact = true
						tux_throwing = true
						motion.react_for(throw_frames.size * throw_frame_delay)
						invalidate()
						return
					}
					android.util.Log.w("Shhdule", "Tux book throw sprites missing or invalid")
				}
			}
			if (motion.reaction_age != null) return
			heart_jump = null
			heart_seek_x = null
			val sheet = extra_sheets[reaction_action()]
			motion.react_for(if (sheet != null) (sheet.width / pet.cell) * pet.delay else 600L)
			if (pet.key == "demon_1") play_sound(R.raw.lilith_reaction)
			invalidate()
			return
		}
		if (heart_jump != null || !motion.start_meow()) return
		play_sound(if (softpaw_sound) R.raw.cat_softpaw_meow else R.raw.cat_meow)
		invalidate()
	}



	private fun stop_sound() {
		val player = audio ?: return
		audio = null
		player.release()
	}



	private fun play_sound(resource: Int) {
		if (resource == 0 || audio != null || !sounds_enabled(context)) return
		val player = runCatching { MediaPlayer.create(context, resource) }.getOrNull() ?: return
		audio = player
		player.setOnCompletionListener { if (audio === it) stop_sound() }
		player.setOnErrorListener { failed, _, _ ->
			if (audio === failed) stop_sound()
			true
		}
		if (runCatching { player.start() }.isFailure) stop_sound()
	}



	internal fun terminal_sleep() {
		if (!active || released) return
		motion.sleep_for(30000L)
		last_frame = 0L
		invalidate()
	}



	internal fun set_heart_jump(progress: Float?, focus_x: Float? = null) {
		if (motion.reaction_age != null && progress != null) return
		heart_jump = progress
		heart_seek_x = if (progress != null) focus_x else null
		last_frame = 0L
		invalidate()
	}



	internal fun is_cat(): Boolean = variant != 16 && (extra_pet?.cat ?: true)



	private fun extra_size(): Float {
		val cell = extra_pet?.cell ?: 32
		val visible_height = if (extra_pet?.key == "demon_1") 44f else 36f
		return minOf(visible_height * density * cell / extra_idle_height, width.toFloat(), height.toFloat()).coerceAtLeast(0f)
	}



	private fun extra_ground_offset(size: Float): Float {
		val pet = extra_pet ?: return 0f
		return ((pet.cell - extra_visible_bottom).coerceAtLeast(0).toFloat() / pet.cell.toFloat()) * size
	}



	private fun jump_height(): Float = (heart_jump?.let { sin(it.coerceIn(0f, 1f) * Math.PI).toFloat() } ?: 0f) * (if (softpaw) 12f else if (extra_pet != null) 14f else 20f) * density



	private fun sprite_top(sprite_height: Float): Float {
		val bottom_padding = if (softpaw) 0f else sprite_height * 2f / 24f
		return height - sprite_height + bottom_padding - jump_height()
	}

	private fun softpaw_left(limit: Float, sprite_width: Float): Float {
		val base = motion.position.coerceIn(limit * 0.25f, limit * 0.75f)
		val seek = heart_seek_x ?: return base
		val desired = (seek - sprite_width / 2f).coerceIn(limit * 0.12f, limit * 0.88f)
		return base + (desired - base) * 0.68f
	}

	private fun softpaw_direction(left: Float, sprite_width: Float): Int = when {
		heart_seek_x == null -> motion.direction
		heart_seek_x!! < left + sprite_width * 0.45f -> -1
		heart_seek_x!! > left + sprite_width * 0.55f -> 1
		else -> motion.direction
	}



	internal fun heart_target(): PointF {
		if (extra_pet != null) {
			val size = extra_size()
			val limit = (width - size).coerceAtLeast(0f)
			val left = motion.position.coerceIn(limit * 0.25f, limit * 0.75f)
			val head_x = if (motion.direction < 0) 1f - extra_head.x else extra_head.x
			return PointF(left + head_x * size, height - size + extra_ground_offset(size) - jump_height() + extra_head.y * size)
		}
		val sprite_width = minOf(90f * density, width.toFloat())
		val sprite_height = if (softpaw) sprite_width else sprite_width * 24f / 36f
		val limit = (width - sprite_width).coerceAtLeast(0f)
		val left = motion.position.coerceIn(limit * 0.25f, limit * 0.75f)
		if (softpaw) {
			val softLeft = softpaw_left(limit, sprite_width)
			val dir = softpaw_direction(softLeft, sprite_width)
			val head_x = if (dir < 0) 32f - softpaw_head.x else softpaw_head.x
			return PointF(softLeft + head_x * sprite_width / 32f,
				sprite_top(sprite_height) + softpaw_head.y * sprite_width / 32f)
		}
		val head_x = if (motion.direction < 0) 10f else 26f
		return PointF(left + head_x * sprite_width / 36f,
			sprite_top(sprite_height) + 10f * sprite_width / 36f)
	}



	internal fun heart_rest_target(): PointF {
		val head = heart_target()
		head.y += jump_height()
		return head
	}



	override fun onDetachedFromWindow() {
		remove_tux_flag()
		set_active(false)
		super.onDetachedFromWindow()
	}



	override fun onVisibilityAggregated(isVisible: Boolean) {
		super.onVisibilityAggregated(isVisible)
		last_frame = 0L
		if (!isVisible && (tux_throwing || book_flight != null)) {
			cancel_book_throw()
			motion.cancel_reaction()
		}
		if (isVisible && active) invalidate()
	}



	override fun onTouchEvent(event: MotionEvent): Boolean {
		if (variant == 16) {
			when (event.actionMasked) {
				MotionEvent.ACTION_DOWN -> {
					parent?.requestDisallowInterceptTouchEvent(true)
					play_meow()
				}
				MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
			}
			return true
		}
		if (extra_pet?.key == "comrade_tux") {
			when (event.actionMasked) {
				MotionEvent.ACTION_DOWN -> {
					if (!target.contains(event.x, event.y)) return false
					parent?.requestDisallowInterceptTouchEvent(true)
					performClick()
				}
				MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> parent?.requestDisallowInterceptTouchEvent(false)
			}
			return true
		}
		// Keep the empty part of the strip available for scrolling.
		if (variant != 16 && event.actionMasked == MotionEvent.ACTION_DOWN && !target.contains(event.x, event.y)) return false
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
		val left = softpaw_left(limit, sprite_width)
		val top = sprite_top(sprite_height)
		val dir = softpaw_direction(left, sprite_width)
		target.set(left, top, left + sprite_width, top + sprite_height)
		source.set(frame * 32, row * 32, (frame + 1) * 32, (row + 1) * 32)
		canvas.save()
		if (dir < 0) canvas.scale(-1f, 1f, target.centerX(), target.centerY())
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



	private fun reaction_action(): String = if (tux_throwing) "throw_book"
		else listOf("displeased", "attack", "hurt", "slide", "jump", "idle").first { it in extra_sheets }



	private fun cancel_book_throw() {
		book_flight?.remove()
		book_flight = null
		tux_throwing = false
		tux_throw_show_impact = true
	}



	private fun remove_tux_flag() {
		tux_flag_entity?.dismiss()
		tux_flag_entity = null
	}



	private fun summon_tux_flag() {
		if (tux_flag_entity != null) return
		val idle = flag_idle_sheet ?: return
		val hit = flag_hit_sheet ?: return
		if (width <= 0 || height <= 0) return

		val size = extra_size()
		val limit = (width - size).coerceAtLeast(0f)
		val pet_left = motion.position.coerceIn(limit * 0.25f, limit * 0.75f)
		val scale = size / 100f
		val summon_scale = scale * 1.19f
		val flag_width = tux_flag_cell_width * scale
		val flag_height = tux_flag_cell_height * scale
		val mirrored = motion.direction < 0
		// Match the last summon frame's flagpole position and the pet's visible ground line.
		val local_flag_left = if (!mirrored) pet_left + 84f * summon_scale - 25f * scale
			else pet_left + size - 84f * summon_scale - (tux_flag_cell_width - 25f) * scale
		val local_flag_top = tux_flag_top(height.toFloat(), scale)
		// The flag lives in the same scrolling coordinate space as the pet.
		val bounds = RectF(local_flag_left, local_flag_top, local_flag_left + flag_width, local_flag_top + flag_height)
		val entity = TuxFlagEntity(context, idle, hit, bounds, mirrored) { trigger_throw ->
			tux_flag_entity = null
			tux_next_idle_action = SystemClock.uptimeMillis() + kotlin.random.Random.nextLong(20000L, 30001L)
			if (trigger_throw) start_flag_retaliation()
		}
		tux_flag_entity = entity
		post {
			if (!active || !isAttachedToWindow || tux_flag_entity !== entity) {
				entity.dismiss()
				return@post
			}
			addView(entity, FrameLayout.LayoutParams(-1, -1))
			entity.invalidate()
		}
	}



	private fun update_book_throw() {
		if (!tux_throwing || book_flight != null) return
		val age = motion.reaction_age ?: return
		// The fourth keyframe is the first pose without the book.
		if (age < 3 * throw_frame_delay) return
		val sheet = book_sheet ?: return
		val hand_x = if (motion.direction < 0) 0.43f else 0.57f
		val flight = TuxBookFlight(this, sheet, target.left + target.width() * hand_x,
			target.top + target.height() * 0.43f, target.width(), show_impact_crack = tux_throw_show_impact)
		book_flight = flight
		// Do not change the root overlay while the pet's draw pass is in progress.
		post { if (book_flight === flight && active && isAttachedToWindow) flight.start() }
	}


	private fun start_flag_retaliation() {
		if (!active || !isAttachedToWindow || extra_pet?.key != "comrade_tux") return
		val throwing = extra_sheets["throw_book"]
		if (throwing == null || book_sheet == null) return
		cancel_book_throw()
		heart_jump = null
		motion.calm()
		tux_throw_show_impact = true
		tux_throwing = true
		motion.react_for(throw_frames.size * throw_frame_delay)
		invalidate()
	}



	private fun update_tux_idle_action(pet: ExtraPet, now: Long) {
		if (pet.key != "comrade_tux") return
		val can_play = active && motion.state == CatMotion.State.IDLE && motion.reaction_age == null &&
			heart_jump == null && motion.meow_age == null && !tux_throwing
		if (!can_play) {
			if (tux_idle_action != null) {
				tux_idle_action = null
				tux_idle_action_started = 0L
				tux_next_idle_action = now + 6500L
			}
			return
		}
		val current = tux_idle_action
		if (current != null) {
			val duration = if (current == "summon_flag") summon_frame_count * summon_frame_delay
				else (extra_sheets[current]?.width?.div(pet.cell) ?: 0) * pet.delay
			if (duration <= 0L || now - tux_idle_action_started >= duration) {
				if (current == "summon_flag") summon_tux_flag()
				tux_idle_action = null
				tux_idle_action_started = 0L
				tux_next_idle_action = now + kotlin.random.Random.nextLong(10000L, 18001L)
			}
		} else if (tux_next_idle_action == 0L || now >= tux_next_idle_action) {
			val available = listOf("tea_break", "beret_tip").filter { it in extra_sheets }.toMutableList()
			if (tux_flag_entity == null && summon_sheet != null && flag_idle_sheet != null && flag_hit_sheet != null && book_sheet != null)
				available.add("summon_flag")
			if (available.isNotEmpty()) {
				tux_idle_action = available.random()
				tux_idle_action_started = now
			} else tux_next_idle_action = now + 12000L
		}
	}



	private fun draw_tux_summon(canvas: Canvas, size: Float) {
		val sheet = summon_sheet ?: return
		val now = SystemClock.uptimeMillis()
		val frame = ((now - tux_idle_action_started) / summon_frame_delay).toInt().coerceIn(0, summon_frame_count - 1)
		val limit = (width - size).coerceAtLeast(0f)
		val pet_left = motion.position.coerceIn(limit * 0.25f, limit * 0.75f)
		val scale = size / 100f * 1.19f
		val frame_bounds = sprite_frame_bounds(sheet.width, summon_frame_count, frame)
		val composite_width = (frame_bounds.right - frame_bounds.left) * scale
		val composite_height = sheet.height * scale
		val composite_left = if (motion.direction >= 0) pet_left else pet_left + size - composite_width
		val top = height - 75f * scale - jump_height()
		source.set(frame_bounds.left, 0, frame_bounds.right, sheet.height)
		target.set(composite_left, top, composite_left + composite_width, top + composite_height)
		canvas.save()
		if (motion.direction < 0) canvas.scale(-1f, 1f, target.centerX(), target.centerY())
		canvas.drawBitmap(sheet, source, target, paint)
		canvas.restore()
		if (active) postInvalidateDelayed(32L)
	}



	private fun draw_extra(canvas: Canvas, pet: ExtraPet, speaking: Long?) {
		val size = extra_size()
		if (pet.key == "comrade_tux" && tux_idle_action == "summon_flag") {
			draw_tux_summon(canvas, size)
			return
		}
		val limit = (width - size).coerceAtLeast(0f)
		val state = motion.state
		val jump = heart_jump
		val reaction = motion.reaction_age
		val action = when {
			reaction != null -> reaction_action()
			jump != null -> if (jump > 0.55f && "fall" in extra_sheets) "fall" else "jump"
			speaking != null && !pet.cat -> if ("slide" in extra_sheets) "slide" else "jump"
			state == CatMotion.State.WALK -> "walk"
			state == CatMotion.State.SLEEP || state == CatMotion.State.LAY -> "rest"
			else -> tux_idle_action ?: "idle"
		}
		val sheet = extra_sheets[action] ?: extra_sheets.getValue("idle")
		val count = sheet.width / pet.cell
		val frame = if (reaction != null && tux_throwing) throw_frames[(reaction / throw_frame_delay).toInt().coerceIn(0, throw_frames.lastIndex)].coerceAtMost(count - 1)
		else if (reaction != null) (reaction / pet.delay).toInt().coerceIn(0, count - 1)
		else if (jump != null && action in extra_sheets) {
			val progress = if (action == "fall") (jump - 0.55f) / 0.45f else if ("fall" in extra_sheets) jump / 0.55f else jump
			(progress * count).toInt().coerceIn(0, count - 1)
		} else if (action == tux_idle_action && tux_idle_action_started > 0L) {
			((SystemClock.uptimeMillis() - tux_idle_action_started) / pet.delay).toInt().coerceIn(0, count - 1)
		} else (((speaking ?: motion.state_age) / pet.delay) % count).toInt()
		val left = motion.position.coerceIn(limit * 0.25f, limit * 0.75f)
		val recoil = if (reaction != null && action == "idle") sin(reaction / 45.0).toFloat() * 2f * density else 0f
		val top = height - size + extra_ground_offset(size) - jump_height() - recoil
		target.set(left, top, left + size, top + size)
		source.set(frame * pet.cell, 0, (frame + 1) * pet.cell, pet.cell)
		extra_head.set(0.5f, if (pet.cell == 128) 0.30f else 0.45f)
		canvas.save()
		if (motion.direction < 0) canvas.scale(-1f, 1f, target.centerX(), target.centerY())
		canvas.drawBitmap(sheet, source, target, paint)
		canvas.restore()
	}



	override fun onDraw(canvas: Canvas) {
		super.onDraw(canvas)
		val now = SystemClock.uptimeMillis()
		val running = active && isShown && windowVisibility == VISIBLE && !released
		val elapsed = if (running && last_frame != 0L) (now - last_frame).coerceIn(0L, 80L) else 0L
		last_frame = if (running) now else 0L
		if (variant == 16) { dino.draw(canvas,width.toFloat(),height.toFloat(),elapsed,dino_color,density); if (running) postInvalidateOnAnimation(); return }
		val pet = extra_pet
		if (pet != null) {
			val limit = (width - extra_size()).coerceAtLeast(0f)
			if (running && (heart_jump == null || motion.reaction_age != null)) motion.advance(elapsed, limit, density * 42f)
			if (tux_throwing && motion.reaction_age == null) tux_throwing = false
			if (running) update_tux_idle_action(pet, now)
			draw_extra(canvas, pet, if (heart_jump == null) motion.meow_age else null)
			if (running) update_book_throw()
			if (running) postInvalidateDelayed(32L)
			return
		}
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
		val top = sprite_top(sprite_height)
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
