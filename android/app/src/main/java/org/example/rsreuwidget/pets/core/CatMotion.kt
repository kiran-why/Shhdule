package org.example.rsreuwidget.pets

import kotlin.math.abs
import kotlin.random.Random

internal class CatMotion(private val random: Random = Random.Default) {
	enum class State { IDLE, WALK, LAY, SLEEP, LICK_ONE, LICK_TWO, STRETCH, RISE }

	var state = State.IDLE
		private set
	var state_age = 0L
		private set
	var meow_age: Long? = null
		private set
	var position = 0f
		private set
	var direction = 1
		private set
	private var duration = 4500L
	private var destination = 0f
	private var positioned = false
	private var walk_cycle_duration = 840L
	private var lick_cycle_duration = 900L
	private var stretch_duration = 1820L
	private var walk_stop_at: Long? = null
	var reaction_age: Long? = null
		private set
	private var reaction_duration = 0L

	fun react_for(length: Long) {
		stop_meow()
		reaction_age = 0L
		reaction_duration = length.coerceAtLeast(1L)
		set_state(State.IDLE, 0L)
	}



	fun cancel_reaction() { reaction_age = null }

	fun start_meow(): Boolean {
		if (meow_age != null) return false
		meow_age = 0L
		return true
	}



	fun stop_meow() {
		meow_age = null
	}



	fun set_animation_timing(walk_cycle: Long, lick_cycle: Long, stretch: Long) {
		walk_cycle_duration = walk_cycle.coerceAtLeast(1L)
		lick_cycle_duration = lick_cycle.coerceAtLeast(1L)
		stretch_duration = stretch.coerceAtLeast(1L)
		walk_stop_at?.let { walk_stop_at = ((state_age / walk_cycle_duration) + 1L) * walk_cycle_duration }
	}



	private fun set_state(value: State, length: Long) {
		state = value
		state_age = 0L
		duration = length
		walk_stop_at = null
	}



	fun sleep_for(length: Long) {
		stop_meow()
		set_state(State.SLEEP, length)
	}



	private fun choose_action() {
		val choice = random.nextInt(90)
		when {
			choice < 40 -> set_state(State.IDLE, random.nextLong(4500L, 10001L))
			choice < 60 -> set_state(State.LAY, random.nextLong(12000L, 20001L))
			choice < 75 -> set_state(State.SLEEP, random.nextLong(25000L, 45001L))
			choice < 80 -> set_state(State.LICK_ONE, lick_cycle_duration * random.nextLong(3L, 6L))
			choice < 85 -> set_state(State.LICK_TWO, lick_cycle_duration * random.nextLong(3L, 6L))
			else -> set_state(State.STRETCH, stretch_duration)
		}
	}



	private fun start_walk(left: Float, right: Float) {
		val span = right - left
		if (span <= 0f) {
			choose_action()
			return
		}

		// Exclude nearby destinations so each stroll is visible.
		val minimum_distance = span * 0.25f
		val left_end = position - minimum_distance
		val right_start = position + minimum_distance
		val left_size = (left_end - left).coerceAtLeast(0f)
		val right_size = (right - right_start).coerceAtLeast(0f)
		val offset = random.nextFloat() * (left_size + right_size)
		destination = if (offset < left_size) left + offset else right_start + offset - left_size
		destination = destination.coerceIn(left, right)
		direction = if (destination >= position) 1 else -1
		set_state(State.WALK, 0L)
	}



	private var panic_left = 0L
	private var turn_in = 0L

	fun panic() {
		stop_meow()
		cancel_reaction()
		panic_left = 3000L
		turn_in = 0L
		set_state(State.WALK, 0L)
	}

	fun calm() {
		panic_left = 0L
	}



	fun advance(elapsed: Long, travel_limit: Float, speed: Float) {
		val left = travel_limit * 0.25f
		val right = travel_limit * 0.75f
		if (!positioned && travel_limit > 0f) {
			position = left + (right - left) * random.nextFloat()
			positioned = true
		}

		position = position.coerceIn(left, right)
		if (panic_left > 0L) {
			panic_left = (panic_left - elapsed).coerceAtLeast(0L)
			val intensity = panic_left / 3000f
			turn_in -= elapsed
			if (turn_in <= 0L || position <= left || position >= right) {
				direction = when {
					position <= left -> 1
					position >= right -> -1
					else -> -direction
				}
				turn_in = random.nextLong(180, 460) + ((1f - intensity) * 350).toLong()
			}
			position = (position + direction * speed * (1f + 5f * intensity) * elapsed / 1000f).coerceIn(left, right)
			state_age += elapsed
			if (panic_left == 0L) choose_action()
			return
		}
		val reaction = reaction_age
		if (reaction != null) {
			val age = reaction + elapsed
			if (age < reaction_duration) reaction_age = age
			else {
				reaction_age = null
				start_walk(left, right)
			}
			return
		}
		val speaking = meow_age
		if (speaking != null) {
			val age = speaking + elapsed
			meow_age = if (age >= 1100L) null else age
			return
		}

		state_age += elapsed
		if (state == State.WALK) {
			val stop_at = walk_stop_at
			if (stop_at != null) {
				if (state_age >= stop_at) choose_action()
				return
			}
			destination = destination.coerceIn(left, right)
			val distance = destination - position
			val step = speed * elapsed / 1000f
			if (abs(distance) <= step) {
				position = destination
				walk_stop_at = ((state_age / walk_cycle_duration) + 1L) * walk_cycle_duration
			} else {
				direction = if (distance > 0f) 1 else -1
				position += direction * step
			}
		} else if (state_age >= duration) {
			if (state == State.LAY || state == State.SLEEP)
				set_state(State.RISE, 1120L)
			else
				start_walk(left, right)
		}
	}
}
