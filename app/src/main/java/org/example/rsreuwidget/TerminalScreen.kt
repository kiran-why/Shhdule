package org.example.rsreuwidget

import android.app.ActivityManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.SystemClock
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

internal class TerminalScreen(context: Context, private val font: Typeface, private val cat: CatView,
	private val on_exit: () -> Unit) : LinearLayout(context) {
	private val output = label("", 13f)
	private val history = ScrollView(context)
	private val display = FrameLayout(context)
	private var matrix: FrameLayout? = null
	private val input = EditText(context)
	private val lines = mutableListOf<String>()
	private var panic_generation = 0
	private val muted = 0xFFA0A0A0.toInt()

	init {
		orientation = VERTICAL
		setBackgroundColor(Color.BLACK)
		isFocusableInTouchMode = true
		val top = LinearLayout(context).apply { gravity = Gravity.CENTER_VERTICAL }
		top.addView(button("←", 24f) { on_exit() }.apply {
			contentDescription = tr(context, "Back", "Назад")
		}, LayoutParams(dp(48), dp(48)))
		top.addView(label("Shhware / terminal", 15f), LayoutParams(0, -2, 1f))
		addView(top, LayoutParams(-1, dp(48)))
		addView(cat, LayoutParams(-1, dp(64)))
		add_rule()
		history.addView(output, android.widget.FrameLayout.LayoutParams(-1, -2))
		history.isFillViewport = true
		output.setPadding(dp(12), dp(8), dp(12), dp(8))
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
			textSize = 15f
			setTextColor(Color.WHITE)
			setHintTextColor(muted)
			hint = "help"
			contentDescription = tr(context, "Command", "Команда")
			setBackgroundColor(Color.TRANSPARENT)
			setPadding(dp(4), 0, dp(4), 0)
			setOnEditorActionListener { _, action, event ->
				if (event?.keyCode == KeyEvent.KEYCODE_ENTER) {
					if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) submit()
					true
				} else if (action == EditorInfo.IME_ACTION_SEND) {
					submit()
					true
				} else false
			}
		}
		prompt.addView(input, LayoutParams(0, dp(48), 1f))
		prompt.addView(button("↵", 22f) { submit() }.apply {
			contentDescription = tr(context, "Run command", "Выполнить команду")
		}, LayoutParams(dp(48), dp(48)))
		addView(prompt, LayoutParams(-1, dp(48)))
		setOnApplyWindowInsetsListener { view, insets ->
			@Suppress("DEPRECATION")
			val bars = android.graphics.Rect(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
				insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
			val bottom = if (Build.VERSION.SDK_INT >= 30)
				maxOf(bars.bottom, insets.getInsets(WindowInsets.Type.ime()).bottom) else bars.bottom
			view.setPadding(bars.left, bars.top, bars.right, bottom)
			insets
		}
		append("shh-schedule / virtual shell\nType 'help' to list commands.\nNo system shell access.\n")
		requestFocus()
	}



	private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()



	private fun label(value: String, size: Float): TextView = TextView(context).apply {
		text = value
		textSize = size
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
		when (name) {
			"help" -> append("help      list commands\ncat       meow\nsleep     let the cat sleep\npanic     simulate a kernel panic\nfastfetch show device info\ncmatrix   digital rain (q to stop)\npropaganda GNU/Linux department\nclear     clear screen\nexit      return to schedule\n")
			"cat" -> {
				cat.performClick()
				append("meow\n")
			}
			"sleep" -> {
				cat.terminal_sleep()
				append("zzz... (30s)\n")
			}
			"fastfetch" -> append(fastfetch())
			"cmatrix" -> start_matrix()
			"propaganda", "propoganda" -> append(propaganda())
			"panic" -> simulate_panic()
			else -> append("command not found: $command\n")
		}
	}



	@Suppress("DEPRECATION")
	private fun device_info(): String {
		val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
		return """
			shh@android
			-----------
			OS: Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
			Host: ${Build.MANUFACTURER} ${Build.MODEL}
			Kernel: ${System.getProperty("os.version") ?: "unknown"}
			ABI: ${Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"}
			App: shh-schedule $version
			Theme: Shhware
			Shell: virtual
		""".trimIndent() + "\n"
	}



	private fun fastfetch(): String {
		val memory = ActivityManager.MemoryInfo()
		val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
		val memory_text = if (manager != null) {
			manager.getMemoryInfo(memory)
			val gib = 1024.0 * 1024 * 1024
			String.format(Locale.ROOT, "%.1f / %.1f GiB", (memory.totalMem - memory.availMem) / gib, memory.totalMem / gib)
		} else "unknown"
		val minutes = SystemClock.elapsedRealtime() / 60_000
		return device_info().trimEnd() +
			"\nCPU: ${Runtime.getRuntime().availableProcessors()} available processors" +
			"\nMemory: $memory_text\nUptime: ${minutes / 60}h ${minutes % 60}m\n\n"
	}



	private fun propaganda(): String = tr(context, """
		GNU/Linux Department
		====================
		Unofficial student department.

		Read the man pages.
		Compile your dreams.
		Free your software.
		Keep your system simple.

		Windows updates? We have lectures.
		macOS? Nice terminal. Almost.

		Students of all distros, unite!
		GNU/Linux Department is accepting recruits.
	""".trimIndent(), """
		КАФЕДРА GNU/Linux
		====================
		Неофициальная студенческая кафедра.

		Читай man. Изучай исходники.
		Компилируй мечты.
		Свободному софту — свободные люди.

		Windows обновляется — пара идёт.
		macOS: хороший терминал. Почти.

		Линуксоиды всех дистрибутивов, объединяйтесь!
		Кафедра GNU/Linux принимает новобранцев.
	""".trimIndent()) + "\n"



	private fun start_matrix() {
		stop_matrix()
		hide_keyboard()
		val panel = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }
		val rain = MatrixRainView(context).apply {
			contentDescription = tr(context, "Digital rain. Tap to stop.", "Цифровой дождь. Нажмите для выхода.")
			isFocusable = true
			setOnClickListener { stop_matrix() }
		}
		panel.addView(rain, FrameLayout.LayoutParams(-1, -1))
		panel.addView(button(tr(context, "[ q / stop ]", "[ q / выход ]"), 13f) { stop_matrix() }.apply {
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
