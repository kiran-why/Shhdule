package org.example.rsreuwidget.terminal

import org.example.rsreuwidget.settings.cats_enabled

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowInsets
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale
import org.example.rsreuwidget.effects.MatrixRainView
import org.example.rsreuwidget.pets.CatView
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.ui.terminal_input_style

internal class TerminalScreen(context: Context, private val font: Typeface, private val cat: CatView,
	private val on_free: () -> Unit, private val on_exit: () -> Unit) : LinearLayout(context) {
	private val font_scale = org.example.rsreuwidget.settings.typography_scale(context, font)
	private val output = label("", 13f)
	private val history = ScrollView(context)
	private val display = FrameLayout(context)
	private var matrix: FrameLayout? = null
	private val input = EditText(context)
	private val lines = mutableListOf<String>()
	private var panic_generation = 0
	private var terminal_color = Color.WHITE

	init {
		orientation = VERTICAL
		setBackgroundColor(Color.TRANSPARENT)
		isFocusableInTouchMode = true
		val top = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
		top.addView(button(org.example.rsreuwidget.ui.navigation_marker(context, false), 24f) { on_exit() }.apply {
			contentDescription = tr(context, "Back", "Назад", "Retour")
		}, LayoutParams(dp(44), dp(44)))
		top.addView(label(tr(context, "Terminal", "Терминал", "Terminal"), 16f).apply { gravity = Gravity.CENTER }, LayoutParams(0, -2, 1f))
		top.addView(View(context), LayoutParams(dp(44), dp(44)))
		addView(top, LayoutParams(-1, dp(44)))
		if (cats_enabled(context)) addView(cat, LayoutParams(-1, dp(64)))
		if (cats_enabled(context) && cat.is_dino()) addView(View(context).apply { setBackgroundColor(0xFF808080.toInt()) }, LayoutParams(-1, dp(1).coerceAtLeast(1)))
		else add_rule()
		history.addView(output, android.widget.FrameLayout.LayoutParams(-1, -2))
		history.isFillViewport = true
		output.setPadding(0, dp(8), 0, dp(8))
		display.addView(history, FrameLayout.LayoutParams(-1, -1))
		addView(display, LayoutParams(-1, 0, 1f))
		add_rule()
		val prompt = LinearLayout(context).apply {
			gravity = Gravity.CENTER_VERTICAL
			setPadding(dp(12), 0, dp(4), 0)
		}
		prompt.addView(label("$ ", 15f))
		input.apply {
			setSingleLine(true)
			inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
			imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI
			filters = arrayOf(InputFilter.LengthFilter(160))
			typeface = font
			textSize = 15f * font_scale
			setTextColor(Color.WHITE)
			terminal_input_style(Color.WHITE, show_prompt = false)
			contentDescription = tr(context, "Command", "Команда", "Commande")
			setBackgroundColor(Color.TRANSPARENT)
			setPadding(dp(4), 0, dp(4), 0)
			setOnEditorActionListener { _, action, event ->
				if (event?.keyCode == KeyEvent.KEYCODE_ENTER) {
					if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) submit()
					true
				} else if (action == EditorInfo.IME_ACTION_SEND) {
					context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)?.hideSoftInputFromWindow(windowToken, 0)
					submit()
					true
				} else false
			}
		}
		prompt.addView(input, LayoutParams(0, dp(44), 1f))
		prompt.addView(button("↵", 22f) { submit() }.apply {
			contentDescription = tr(context, "Run command", "Выполнить команду", "Exécuter la commande")
		}, LayoutParams(dp(44), dp(44)))
		addView(prompt, LayoutParams(-1, dp(44)))
		setOnApplyWindowInsetsListener { view, insets ->
			@Suppress("DEPRECATION")
			val bars = android.graphics.Rect(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
				insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
			val bottom = if (Build.VERSION.SDK_INT >= 30)
				maxOf(bars.bottom, insets.getInsets(WindowInsets.Type.ime()).bottom) else bars.bottom
			view.setPadding(bars.left + dp(16), bars.top, bars.right + dp(16), bottom)
			insets
		}
		append("Shhdule / virtual shell\nType 'help' to list commands.\nNo system shell access.\n")
		requestFocus()
	}



	private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()



	private fun label(value: String, size: Float): TextView = TextView(context).apply {
		text = value
		textSize = size * font_scale
		typeface = font
		setTextColor(Color.WHITE)
	}



	private fun button(value: String, size: Float, action: () -> Unit): TextView = label(value, size).apply {
		gravity = Gravity.CENTER
		isFocusable = true
		setOnClickListener { action() }
	}



	private fun add_rule() {
		addView(View(context).apply { setBackgroundColor(0xFF333333.toInt()) }, LayoutParams(-1, dp(1).coerceAtLeast(1)))
	}



	private fun append(value: String) {
		lines.addAll(value.lines())
		while (lines.size > 160) lines.removeAt(0)
		output.text = lines.joinToString("\n")
		history.post { history.scrollTo(0, (output.height - history.height).coerceAtLeast(0)) }
	}



	private fun submit() {
		val command = input.text.toString().trim()
		input.text.clear()
		if (command.isEmpty()) return
		val name = command.lowercase(Locale.ROOT)
		if (stop_matrix() && name == "q") return
		if (name == "exit") {
			on_exit()
			return
		}
		if (name == "clear") {
			panic_generation++
			lines.clear()
			output.text = ""
			return
		}
		append("$ $command")
		if (name == "free") { on_free(); return }
		if (name == "ping") {
			append("Checking source…\n")
			Thread {
				val result = runCatching { source_ping(context.applicationContext) }.getOrElse { "Source unavailable: ${it.javaClass.simpleName}\n" }
				post { if (isAttachedToWindow) append(result) }
			}.start()
			return
		}
		if (name == "cowsay" || name.startsWith("cowsay ")) { append(cow_text(command.substringAfter(' ', ""))); return }
		val response = runCatching { student_command(context, name) }.getOrElse { "Unable to read local data.\n" }
		if (response != null) { append(response); return }
		when (name) {
			"help" -> append(help_text())
			"voice" -> {
				if (cats_enabled(context)) {
					cat.performClick()
					append("Your pet reacts.\n")
				} else append("No active pet.\n")
			}
			"sleep" -> {
				cat.terminal_sleep()
				append("zzz... (30s)\n")
			}
			"fastfetch" -> append(fastfetch(context))
			"cmatrix" -> start_matrix()
			"propaganda", "propoganda" -> append(propaganda(context))
			"panic" -> simulate_panic()
			"reset" -> { set_terminal_color(Color.WHITE); append("Default colors restored.\n") }
			"uname", "uname -a" -> append("Linux ${System.getProperty("os.version").orEmpty()} ${Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}\n")
			"whoami" -> append("student\n")
			"pwd" -> append("/home/student (virtual)\n")
			"ls" -> append("schedule.txt  pet  README.md\n")
			"fortune" -> append(fortune_text())
			"sudo" -> append("student is not in the sudoers file. The cat is.\n")
			"color" -> append("color white | green | cyan | amber | pink\n")
			else -> if (name.startsWith("color ")) {
				val color = when (name.substringAfter(' ').trim()) {
					"white" -> Color.WHITE
					"green" -> 0xFF81C784.toInt()
					"cyan" -> 0xFF80DEEA.toInt()
					"amber" -> 0xFFFFC107.toInt()
					"pink" -> 0xFFF48FB1.toInt()
					else -> null
				}
				if (color == null) append("Unknown color. Type color for options.\n") else set_terminal_color(color)
			} else if (name.startsWith("echo ")) append(command.substringAfter(' ') + "\n")
			else append("Command not found: $command\n")
		}
	}



	private fun set_terminal_color(color: Int) {
		terminal_color = color
		output.setTextColor(terminal_color)
		input.setTextColor(terminal_color)
	}



	private fun start_matrix() {
		stop_matrix()
		hide_keyboard()
		val panel = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }
		val rain = MatrixRainView(context).apply {
			contentDescription = tr(context, "Digital rain. Tap to stop.", "Цифровой дождь. Нажмите для выхода.", "Pluie numérique. Touchez pour arrêter.")
			isFocusable = true
			setOnClickListener { stop_matrix() }
		}
		panel.addView(rain, FrameLayout.LayoutParams(-1, -1))
		panel.addView(button(org.example.rsreuwidget.ui.action_marker(context) + " " + tr(context, "q / stop", "q / выход", "q / arrêt"), 13f) { stop_matrix() }.apply {
			setBackgroundColor(Color.BLACK)
		}, FrameLayout.LayoutParams(-1, dp(36), Gravity.BOTTOM))
		history.visibility = View.GONE
		matrix = panel
		display.addView(panel, FrameLayout.LayoutParams(-1, -1))
	}



	fun stop_matrix(): Boolean {
		val panel = matrix ?: return false
		matrix = null
		display.removeView(panel)
		history.visibility = View.VISIBLE
		return true
	}



	private fun simulate_panic() {
		val generation = ++panic_generation
		append("[ simulated ] Kernel panic - not syncing\n[ simulated ] Attempted to kill init!")
		postDelayed({
			if (isAttachedToWindow && panic_generation == generation)
				append("[ recovery ] virtual shell restored\n")
		}, 1000L)
	}



	fun hide_keyboard() {
		(context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
			?.hideSoftInputFromWindow(input.windowToken, 0)
	}



	override fun onDetachedFromWindow() {
		panic_generation++
		super.onDetachedFromWindow()
	}
}
