package org.example.rsreuwidget.games

import kotlin.random.Random

internal class GameBoard(val mode: Int, private val random: Random = Random.Default) {
	val columns = if (mode == 1) 10 else 16
	val rows = if (mode == 1) 20 else 16
	val cells = IntArray(columns * rows)
	var score = 0; private set
	var over = false; private set
	private val snake = java.util.ArrayDeque<Int>()
	private var direction = 1
	private var next_direction = 1
	private var food = 0
	private var paddle = 6
	private var ball_x = 8
	private var ball_y = 10
	private var dx = 1
	private var dy = -1
	private val shapes = listOf(listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0), listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1), listOf(0 to 0, 1 to 0, 2 to 0, 1 to 1), listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1), listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1), listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1), listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1))
	private var shape = shapes.first()
	private var piece_x = 3
	private var piece_y = 0
	private var color = 2

	init { reset() }

	fun reset() {
		cells.fill(0); score = 0; over = false
		when (mode) {
			0 -> { snake.clear(); snake.addAll(listOf(8 * columns + 8, 8 * columns + 7, 8 * columns + 6)); direction = 1; next_direction = 1; place_food() }
			1 -> spawn()
			else -> { paddle = 6; ball_x = 8; ball_y = 10; dx = 1; dy = -1; for (y in 1..4) for (x in 1 until columns - 1) cells[y * columns + x] = 2 + y % 4 }
		}
	}

	private fun place_food() {
		val free = cells.indices.filter { it !in snake }
		if (free.isEmpty()) over = true else food = free.random(random)
	}

	private fun fits(candidate: List<Pair<Int, Int>>, x: Int, y: Int): Boolean = candidate.all { (a,b) ->
		val px = x + a; val py = y + b
		px in 0 until columns && py in 0 until rows && cells[py * columns + px] == 0
	}

	private fun spawn() {
		shape = shapes.random(random); piece_x = 3; piece_y = 0; color = random.nextInt(2, 7)
		if (!fits(shape, piece_x, piece_y)) over = true
	}

	fun input(key: Int) {
		if (over) return
		when (mode) {
			0 -> { val d = listOf(-1, 1, -columns, columns)[key]; if (d != -direction) next_direction = d }
			1 -> when (key) {
				0, 1 -> { val x = piece_x + if (key == 0) -1 else 1; if (fits(shape,x,piece_y)) piece_x = x }
				2 -> { val rotated = shape.map { (x,y) -> -y to x }; val min = rotated.minOf { it.first }; val candidate = rotated.map { (x,y) -> x-min to y }; for (offset in listOf(0,-1,1,-2,2)) if (fits(candidate,piece_x+offset,piece_y)) { shape = candidate; piece_x += offset; break } }
				3 -> step()
			}
			else -> if (key < 2) paddle = (paddle + if (key == 0) -2 else 2).coerceIn(0,columns-4)
		}
	}

	fun step() {
		if (over) return
		when (mode) {
			0 -> {
				direction = next_direction; val head = snake.first(); val next = head + direction
				val eating = next == food
				if (next !in cells.indices || direction == 1 && head % columns == columns-1 || direction == -1 && head % columns == 0 || next in snake && (eating || next != snake.last())) { over = true; return }
				if (!eating) snake.removeLast()
				snake.addFirst(next); if (eating) { score++; place_food() }
			}
			1 -> {
				if (fits(shape,piece_x,piece_y+1)) { piece_y++; return }
				for ((x,y) in shape) cells[(piece_y+y)*columns+piece_x+x] = color
				var y = rows-1
				while (y >= 0) {
					if ((0 until columns).all { cells[y*columns+it] != 0 }) { for (i in y*columns+columns-1 downTo columns) cells[i] = cells[i-columns]; cells.fill(0,0,columns); score += 100 } else y--
				}
				spawn()
			}
			else -> {
				if (ball_x+dx !in 0 until columns) dx = -dx
				if (ball_y+dy < 0) dy = 1
				val next_x = ball_x+dx; val next_y = ball_y+dy
				if (dy > 0 && next_y >= rows - 1) {
					if (next_x in paddle until paddle + 4) {
						ball_x = next_x
						ball_y = rows - 2
						dy = -1
						// The outer paddle cells deflect the ball away from the center.
						if (next_x == paddle) dx = -1
						if (next_x == paddle + 3) dx = 1
					} else {
						ball_x = next_x
						ball_y = rows - 1
						over = true
					}
					return
				}
				if (cells[next_y*columns+next_x] != 0) { cells[next_y*columns+next_x] = 0; score++; dy = -dy; if (cells.all { it == 0 }) over = true; return }
				ball_x = next_x; ball_y = next_y
			}
		}
	}

	fun frame(): IntArray = cells.copyOf().apply {
		when (mode) {
			0 -> { for (cell in snake) this[cell] = 2; if (!over) this[food] = 4 }
			1 -> if (!over) for ((x,y) in shape) this[(piece_y+y)*columns+piece_x+x] = color
			else -> { for (x in paddle until paddle+4) this[(rows-1)*columns+x] = 2; this[ball_y*columns+ball_x] = 4 }
		}
	}
}
