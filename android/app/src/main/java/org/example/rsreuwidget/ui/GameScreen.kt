package org.example.rsreuwidget.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.games.GameBoard
import org.example.rsreuwidget.settings.tr

internal fun MainActivity.render_games() {
	val names = listOf(tr(this,"Snake","Змейка","Serpent"), tr(this,"Tetris","Тетрис","Tetris"), tr(this,"Breakout","Арканоид","Casse-briques"))
	content.addView(text(tr(this,"Offline arcade","Офлайн-аркады","Arcade hors ligne"), 14f, muted))
	for ((mode, name) in names.withIndex()) content.addView(command(name) { open_game(mode,name) })
}

private fun MainActivity.open_game(mode: Int, name: String) {
	val (dialog, panel) = makeup_dialog(name)
	val game = GameBoard(mode)
	val score = text("", 14f)
	panel.addView(score)
	var paused = false
	val board = object : View(this) {
		private val paint = Paint()
		private val colors = intArrayOf(palette.surface, palette.primary, 0xFF81C784.toInt(),0xFF64B5F6.toInt(),0xFFEF7777.toInt(),0xFFFFD180.toInt(),0xFFCE93D8.toInt())
		override fun onDraw(canvas: Canvas) {
			val size = minOf(width.toFloat()/game.columns,height.toFloat()/game.rows)
			val left = (width-size*game.columns)/2
			val top = (height-size*game.rows)/2
			paint.style = Paint.Style.STROKE
			paint.strokeWidth = 2f
			paint.color = border
			canvas.drawRect(left, top, left + size * game.columns, top + size * game.rows, paint)
			paint.style = Paint.Style.FILL
			for ((i,value) in game.frame().withIndex()) {
				paint.color = colors[value]
				val x = left+i%game.columns*size; val y = top+i/game.columns*size
				canvas.drawRect(x+1,y+1,x+size-1,y+size-1,paint)
			}
		}
	}
	fun update() {
		score.text = tr(this,"Score: ${game.score}","Счёт: ${game.score}","Score : ${game.score}") + if (game.over) " · " + tr(this,"Game over","Игра окончена","Partie terminée") else ""
		board.invalidate()
	}
	panel.addView(board, LinearLayout.LayoutParams(-1, minOf(dp(340), resources.displayMetrics.heightPixels/2)))
	val controls = ArcadeStick(this, mode, palette.surface, palette.muted, palette.primary) { key ->
		if (!paused) { game.input(key); update() }
	}
	panel.addView(controls, LinearLayout.LayoutParams(dp(144), dp(144)).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL })
	val actions = row()
	cell(actions, command(tr(this,"Restart","Заново","Rejouer")) { game.reset(); paused = false; update() })
	cell(actions, command(tr(this,"Pause / resume","Пауза / продолжить","Pause / reprendre")) { paused = !paused })
	panel.addView(actions)
	val tick = object : Runnable {
		override fun run() {
			if (!dialog.isShowing) return
			if (!paused && foreground && dialog.window?.decorView?.hasWindowFocus() == true) { game.step(); update() }
			board.postDelayed(this, if (mode == 1) 700L else if (mode == 0) 240L else 135L)
		}
	}
	dialog.setOnDismissListener { board.removeCallbacks(tick) }
	show_makeup_dialog(dialog,panel)
	update()
	board.post(tick)
}
