package org.example.rsreuwidget

import android.app.Activity
import android.app.Dialog
import android.text.TextWatcher
import android.text.Editable
import android.widget.ListView
import java.util.concurrent.Executors
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.RippleDrawable
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.ListPopupWindow
import android.net.Uri
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.URLSpan
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : Activity() {
	private lateinit var root: FrameLayout
	private lateinit var content: LinearLayout
	private lateinit var scroll: ScrollView
	private lateinit var cat: CatView
	private lateinit var heart_flight: HeartFlightView
	private var foreground = false
	private var selected_date = today()
	private var settings_open = false
	private var browse_mode: BrowseMode? = null
	private val browse_states = BrowseMode.values().associateWith { BrowseState() }
	private val browse_executor = Executors.newSingleThreadExecutor()
	private val browse_pending = mutableSetOf<String>()
	private val browse_errors = mutableMapOf<String, String>()
	private var terminal_screen: TerminalScreen? = null
	private var schedule_scroll_y = 0
	private var previous_soft_input_mode = 0
	private val font_names = listOf("System Mono", "JetBrains Mono", "GNU Unifont", "Fira Code")
	private val font_paths = listOf(null, "fonts/jetbrains_mono.ttf", "fonts/unifont.otf", "fonts/fira_code.ttf")
	private val font_cache = mutableMapOf<Int, Typeface>()
	private var interface_font = Typeface.MONOSPACE
	private var settings_status: TextView? = null
	private var palette = ScheduleTheme.SHHWARE
	private val display_font get() = if (palette == ScheduleTheme.RSREU) Typeface.SANS_SERIF else interface_font
	private val muted get() = palette.muted
	private val border get() = palette.border
	private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
		runOnUiThread {
			if (terminal_screen == null) {
				if (settings_open) update_settings_status() else if (browse_mode == null) render_schedule()
			}
		}
	}



	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		migrate_settings(this)
		interface_font = load_font(saved_font())
		palette = schedule_theme(this)
		selected_date = savedInstanceState?.getString("selected_date")?.let { LocalDate.parse(it) } ?: today()
		content = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			setPadding(dp(16), dp(2), dp(16), dp(24))
			setBackgroundColor(Color.TRANSPARENT)
		}
		scroll = ScrollView(this).apply {
			isFillViewport = true
			setBackgroundColor(Color.TRANSPARENT)
			addView(content)
			setOnApplyWindowInsetsListener { view, insets ->
				view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
					insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
				insets
			}
		}
		cat = CatView(this)
		heart_flight = HeartFlightView(this)
		root = FrameLayout(this).apply {
			addView(scroll, FrameLayout.LayoutParams(-1, -1))
			addView(heart_flight, FrameLayout.LayoutParams(-1, -1))
		}
		setContentView(root)
		apply_palette()
		scroll.requestApplyInsets()
		render_schedule()
		schedule_periodic(this)
		request_refresh(this)
		if (monday(selected_date) != monday(today())) load_selected_week()
	}



	override fun onSaveInstanceState(outState: Bundle) {
		outState.putString("selected_date", selected_date.toString())
		super.onSaveInstanceState(outState)
	}



	override fun onStart() {
		super.onStart()
		foreground = true
		preferences(this).registerOnSharedPreferenceChangeListener(listener)
		render_widgets(this)
		if (terminal_screen != null) cat.set_active(true)
		else if (settings_open) update_settings_status() else render_schedule()
	}



	override fun onStop() {
		foreground = false
		heart_flight.cancel()
		cat.set_active(false)
		preferences(this).unregisterOnSharedPreferenceChangeListener(listener)
		super.onStop()
	}



	override fun onDestroy() {
		heart_flight.cancel()
		cat.release()
		browse_executor.shutdownNow()
		super.onDestroy()
	}



	@Suppress("DEPRECATION")
	override fun onBackPressed() {
		if (terminal_screen != null) {
			if (terminal_screen?.stop_matrix() != true) close_terminal()
		} else if (settings_open) {
			settings_open = false
			render_schedule()
		} else if (browse_mode != null) {
			switch_browse(null)
		} else super.onBackPressed()
	}



	private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()



	private fun text(value: String, size: Float = 14f, color: Int = palette.primary): TextView = TextView(this).apply {
		text = value
		textSize = size
		typeface = display_font
		setTextColor(color)
		setPadding(0, dp(4), 0, dp(4))
	}



	private fun row(): LinearLayout = LinearLayout(this).apply {
		orientation = LinearLayout.HORIZONTAL
		gravity = Gravity.CENTER_VERTICAL
	}



	private fun rule() {
		content.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply {
			setMargins(0, dp(8), 0, dp(8))
		})
	}



	private fun command(value: String, active: Boolean = false, action: () -> Unit): TextView = text(value, 13f).apply {
		gravity = Gravity.CENTER
		minHeight = dp(48)
		setPadding(dp(2), dp(4), dp(2), dp(4))
		if (active) {
			setBackgroundColor(palette.selected)
			setTextColor(palette.on_selected)
		}
		isClickable = true
		isFocusable = true
		setOnClickListener { action() }
	}



	private fun cell(parent: LinearLayout, view: View, weight: Float = 1f) {
		parent.addView(view, LinearLayout.LayoutParams(0, -2, weight))
	}



	private fun header() {
		heart_flight.cancel()
		cat.set_active(false)
		content.removeAllViews()
		val top = FrameLayout(this)
		val logo = ImageView(this).apply {
			setImageResource(R.drawable.shh_favicon)
			setPadding(dp(12), dp(12), dp(12), dp(12))
			scaleType = ImageView.ScaleType.FIT_CENTER
			contentDescription = "Shhware"
			setOnClickListener {
				try {
					startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://shhware.org")))
				} catch (_: android.content.ActivityNotFoundException) {
					android.widget.Toast.makeText(this@MainActivity, tr(this@MainActivity, "No browser available", "Браузер недоступен"), android.widget.Toast.LENGTH_SHORT).show()
				}
			}
		}
		if (palette == ScheduleTheme.SHHWARE)
			top.addView(logo, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.END or Gravity.CENTER_VERTICAL))
		val corner = command(if (settings_open) "←" else "⚙") {
			if (settings_open) onBackPressed() else render_settings()
		}.apply {
			textSize = 24f
			contentDescription = if (settings_open) tr(this@MainActivity, "Back", "Назад") else tr(this@MainActivity, "Settings", "Настройки")
		}
		top.addView(corner, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.START or Gravity.CENTER_VERTICAL))
		if (palette == ScheduleTheme.RSREU) {
			top.addView(text(tr(this, "Schedule", "Расписание"), 19f).apply {
				gravity = Gravity.CENTER
				setTypeface(display_font, Typeface.BOLD)
			}, FrameLayout.LayoutParams(-1, -1).apply { marginStart = dp(48); marginEnd = dp(48) })
		}
		content.addView(top, LinearLayout.LayoutParams(-1, dp(48)))
		if (!settings_open && palette != ScheduleTheme.RSREU) {
			cat.set_vikusya(palette == ScheduleTheme.VIKUSYA)
			cat.contentDescription = tr(this, "Cat. Tap to meow", "Кот. Нажмите, чтобы мяукнул")
			content.addView(cat, LinearLayout.LayoutParams(-1, dp(if (palette == ScheduleTheme.VIKUSYA) 96 else 64)))
			cat.set_active(foreground)
		}
		rule()
	}



	private fun load_selected_week() {
		if (browse_mode != null) {
			load_browse_week(false)
			return
		}
		val data = snapshot(this, selected_date)
		if (data.lessons == null && (data.status == "Waiting for sync" || data.status == "Invalid cache; refresh"))
			request_refresh(this, monday(selected_date))
	}



	private fun change_date(date: LocalDate) {
		selected_date = date
		render_schedule()
		load_selected_week()
	}



	private fun render_schedule() {
		settings_status = null
		if (settings(this).university != "rsreu") browse_mode = null
		header()
		if (settings(this).university == "rsreu") render_browse_controls()
		val mode = browse_mode
		val target = mode?.let { browse_states.getValue(it).target }
		val data = when {
			mode == null -> snapshot(this, selected_date)
			target != null -> read_browse_week(this, target, selected_date)
			else -> Snapshot("", null, "")
		}
		val week = monday(selected_date)
		val format = DateTimeFormatter.ofPattern("dd MMM", interface_locale(this))
		val group_row = row()
		cell(group_row, text(if (mode == null) "${tr(this, "GROUP", "ГРУППА")} ${settings(this).group}" else target?.option?.label.orEmpty(), 15f))
		cell(group_row, text(display_parity(this, data.parity), 12f, muted).apply { gravity = Gravity.END })
		if (mode == null || target != null) content.addView(group_row)
		val week_row = row()
		cell(week_row, command("[ < ]") { change_date(selected_date.minusWeeks(1)) }, 0.8f)
		val current_week = week == monday(today())
		val week_label = "${week.format(format)} - ${week.plusDays(6).format(format)}"
		val week_caption = if (current_week) "$week_label\n(${tr(this, "current week", "текущая неделя")})" else week_label
		cell(week_row, text(week_caption, 12f, if (current_week) palette.primary else muted).apply {
			gravity = Gravity.CENTER
		}, 2.4f)
		cell(week_row, command("[ > ]") { change_date(selected_date.plusWeeks(1)) }, 0.8f)
		content.addView(week_row)
		val days = row()
		for (index in 0..6) {
			val date = week.plusDays(index.toLong())
			val label = date.format(DateTimeFormatter.ofPattern("EEE", interface_locale(this))).uppercase(Locale.ROOT)
			cell(days, command("$label\n${date.dayOfMonth}", date == selected_date) { change_date(date) }.apply {
				textSize = 11f
				minHeight = dp(38)
				setPadding(dp(1), dp(1), dp(1), dp(1))
				includeFontPadding = false
				contentDescription = date.toString()
			})
		}
		content.addView(days)
		rule()
		val day_row = row()
		cell(day_row, text(selected_date.toString(), 13f, muted))
		cell(day_row, text(data.lessons?.let { class_count(it.count { lesson -> lesson.title.isNotBlank() }, interface_language(this)) } ?: tr(this, "NO DATA", "НЕТ ДАННЫХ"), 12f, muted).apply { gravity = Gravity.END })
		content.addView(day_row)
		val lessons = data.lessons
		val browse_key = target?.let { browse_url(it, selected_date) }
		if (browse_key != null) {
			val status = when {
				browse_key in browse_pending -> tr(this, "loading…", "загрузка…")
				browse_errors.containsKey(browse_key) -> tr(this, "load failed: ", "ошибка загрузки: ") + browse_errors[browse_key] + if (lessons != null) tr(this, " / cache", " / кеш") else ""
				else -> display_status(this, data.status)
			}
			content.addView(text(status, 12f, muted))
		}
		if (mode == BrowseMode.ROOM && lessons != null && selected_date == today()) {
			val now = moscow_time().format(DateTimeFormatter.ofPattern("HH:mm"))
			val active = lessons.filter { now >= it.time.substringBefore('–') && now < it.time.substringAfter('–') }
			val next = lessons.filter { it.time.substringBefore('–') > now }.minByOrNull { it.time.substringBefore('–') }
			val room_status = if (active.isNotEmpty()) {
				tr(this, "Scheduled class until ", "Занятие по расписанию до ") + active.maxOf { it.time.substringAfter('–') }
			} else {
				tr(this, "No scheduled class now", "Сейчас нет занятий по расписанию") +
					if (next != null) " / ${tr(this, "next", "следующее")}: ${next.time.substringBefore('–')}" else ""
			}
			content.addView(text(room_status, 12f, muted))
		}
		if (mode != null && target == null) {
			content.addView(text(tr(this, "Choose an item above.", "Выберите объект выше."), 15f, muted))
		} else if (lessons == null || lessons.isEmpty()) {
			content.addView(text(if (lessons == null) tr(this, "No schedule loaded.", "Расписание не загружено.") else tr(this, "No classes.", "Нет пар."), 16f).apply {
				setPadding(0, dp(24), 0, dp(24))
			})
		} else {
			for ((index, lesson) in lessons.withIndex()) {
				val now = moscow_time().format(DateTimeFormatter.ofPattern("HH:mm"))
				val finished = selected_date < today() || (selected_date == today() && now >= lesson.time.substringAfter('–'))
				val current = selected_date == today() && now >= lesson.time.substringBefore('–') && now < lesson.time.substringAfter('–')
				val marker = if (current) ">" else if (finished) "x" else " "
				content.addView(text("$marker ${String.format(Locale.ROOT, "%02d", index + 1)} / ${lesson.time}", 12f, if (current) palette.primary else muted))
				content.addView(text(lesson.title.ifBlank { tr(this, "Check changes", "Проверьте изменения") }, 17f, if (finished) muted else palette.primary).apply {
					if (finished) paintFlags = paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
					if (current) setTypeface(display_font, Typeface.BOLD)
				})
				content.addView(text(listOf(display_type(this, lesson.type), lesson.rooms).filter { it.isNotBlank() }.joinToString(" / "), 13f, muted))
				if ((mode != null || show_teachers(this)) && lesson.teachers.isNotBlank()) content.addView(text(lesson.teachers, 12f, muted))
				if (mode != null && lesson.groups.isNotBlank()) content.addView(text("${tr(this, "Groups", "Группы")}: ${lesson.groups}", 12f, muted))
				if (lesson.note.isNotBlank()) content.addView(note_view(lesson.note))
				rule()
			}
		}
		val actions = row()
		cell(actions, command(tr(this, "[ refresh ]", "[ обновить ]")) {
			if (mode == null) request_refresh(this, monday(selected_date))
			else if (target == null) load_catalog(mode, true) else load_browse_week(true)
		})
		cell(actions, command(tr(this, "[ today ]", "[ сегодня ]")) { change_date(today()) })
		cell(actions, command(tr(this, "[ source ]", "[ источник ]")) {
			try {
				startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(when {
					target != null -> browse_url(target, selected_date)
					mode != null -> browse_url(mode, browse_states.getValue(mode).filters)
					else -> official_url(this, selected_date)
				})))
			} catch (_: android.content.ActivityNotFoundException) {
				android.widget.Toast.makeText(this, tr(this, "No browser available", "Браузер недоступен"), android.widget.Toast.LENGTH_SHORT).show()
			}
		})
		content.addView(actions)
		if (palette == ScheduleTheme.VIKUSYA) {
			val paw = PawButton(this).apply {
				setImageResource(R.drawable.theme_paw_button)
				setPadding(dp(14), dp(14), dp(14), dp(14))
				scaleType = ImageView.ScaleType.FIT_CENTER
				contentDescription = tr(this@MainActivity, "Paw", "Лапка")
				isFocusable = true
				setOnClickListener {
					flash()
					heart_flight.launch(this, cat)
				}
			}
			content.addView(paw, LinearLayout.LayoutParams(dp(100), dp(100)).apply { gravity = Gravity.CENTER_HORIZONTAL })
		} else if (palette == ScheduleTheme.SHHWARE) {
			val terminal = command(">_") { open_terminal() }.apply {
				textSize = 32f
				contentDescription = tr(this@MainActivity, "Open terminal", "Открыть терминал")
			}
			content.addView(terminal, LinearLayout.LayoutParams(dp(100), dp(80)).apply { gravity = Gravity.CENTER_HORIZONTAL })
		} else {
			content.addView(command(tr(this, "Day overview", "Сводка дня"), true) {
				show_day_overview()
			}, LinearLayout.LayoutParams(-1, dp(44)).apply { topMargin = dp(8) })
		}
	}



	private fun switch_browse(mode: BrowseMode?) {
		browse_mode = mode
		render_schedule()
		if (mode != null) {
			val state = browse_states.getValue(mode)
			if (state.catalog == null) load_catalog(mode, false)
			else load_browse_week(false)
		} else load_selected_week()
	}



	private fun render_browse_controls() {
		val mode = browse_mode
		val tabs = row()
		fun tab(label: String, active: Boolean, action: () -> Unit) = command(label, active, action).apply {
			minHeight = dp(32)
			setPadding(dp(2), dp(2), dp(2), dp(2))
			textSize = 12f
		}
		cell(tabs, tab(tr(this, "groups", "группы"), mode == null) { switch_browse(null) })
		cell(tabs, tab(tr(this, "teachers", "преподаватели"), mode == BrowseMode.TEACHER) { switch_browse(BrowseMode.TEACHER) })
		cell(tabs, tab(tr(this, "rooms", "аудитории"), mode == BrowseMode.ROOM) { switch_browse(BrowseMode.ROOM) })
		content.addView(tabs)
		if (mode == null) return
		val state = browse_states.getValue(mode)
		val catalog = state.catalog
		if (state.loading) content.addView(text(tr(this, "loading list…", "загрузка списка…"), 12f, muted))
		if (state.error.isNotBlank()) content.addView(text(state.error, 12f, muted))
		if (catalog == null) {
			if (!state.loading) content.addView(browse_field(tr(this, "[ load list ]", "[ загрузить список ]")) { load_catalog(mode, true) })
			return
		}
		if (state.loading) return
		for ((index, field) in catalog.filters.withIndex()) {
			val label = when (field.label) {
				"Факультет" -> tr(this, "Faculty", "Факультет")
				"Кафедра" -> tr(this, "Department", "Кафедра")
				"Корпус" -> tr(this, "Building", "Корпус")
				else -> field.label
			}
			val all = BrowseOption("", tr(this, "All", "Все"))
			val selected = field.options.firstOrNull { it.value == state.filters[field.name] }?.label ?: all.label
			content.addView(settings_label(label))
			content.addView(browse_field("$selected  ▾") {
				choose_browse_option(label, listOf(all) + field.options) { option ->
					val filters = state.filters.toMutableMap()
					for (later in catalog.filters.drop(index)) filters.remove(later.name)
					if (option.value.isNotBlank()) filters[field.name] = option.value
					state.filters = filters
					state.target = null
					state.catalog = null
					load_catalog(mode, true)
				}
			})
		}
		val label = when (mode) {
			BrowseMode.GROUP -> tr(this, "Choose group", "Выбрать группу")
			BrowseMode.TEACHER -> tr(this, "Find teacher", "Найти преподавателя")
			BrowseMode.ROOM -> tr(this, "Find room", "Найти аудиторию")
		}
		content.addView(browse_field("${state.target?.option?.label ?: label}  ▾") {
			choose_browse_option(label, catalog.targets) { option ->
				state.target = BrowseTarget(mode, option, state.filters.toMap())
				render_schedule()
				load_browse_week(false)
			}
		})
		rule()
	}



	private fun browse_field(label: String, action: () -> Unit): TextView = command(label, action = action).apply {
		gravity = Gravity.CENTER_VERTICAL
		minHeight = dp(40)
		setPadding(dp(10), dp(6), dp(10), dp(6))
		background = GradientDrawable().apply {
			setColor(when (palette) {
				ScheduleTheme.SHHWARE -> Color.BLACK
				ScheduleTheme.VIKUSYA -> 0xFFF7EAFB.toInt()
				ScheduleTheme.RSREU -> palette.surface
			})
			setStroke(dp(1).coerceAtLeast(1), when (palette) {
				ScheduleTheme.SHHWARE -> Color.WHITE
				ScheduleTheme.VIKUSYA -> 0xFFBE96CE.toInt()
				ScheduleTheme.RSREU -> palette.accent
			})
			if (palette == ScheduleTheme.RSREU) cornerRadius = dp(4).toFloat()
		}
		layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(5) }
	}



	private fun show_day_overview() {
		val mode = browse_mode
		val target = mode?.let { browse_states.getValue(it).target }
		val data = when {
			mode == null -> snapshot(this, selected_date)
			target != null -> read_browse_week(this, target, selected_date)
			else -> Snapshot("", null, "")
		}
		val dialog = Dialog(this)
		dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
		val panel = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			background = field_background()
			setPadding(dp(16), dp(4), dp(16), dp(16))
		}
		val heading = row()
		heading.addView(text(tr(this, "Day overview", "Сводка дня"), 18f), LinearLayout.LayoutParams(0, -2, 1f))
		heading.addView(command("×") { dialog.dismiss() }, LinearLayout.LayoutParams(dp(48), dp(48)))
		panel.addView(heading)
		panel.addView(text(selected_date.toString(), 13f, muted))
		val lessons = data.lessons
		if (lessons == null) {
			panel.addView(text(tr(this, "No schedule loaded.", "Расписание не загружено.")))
		} else if (lessons.isEmpty()) {
			panel.addView(text(tr(this, "No classes.", "Нет пар.")))
		} else {
			val timed = lessons.mapNotNull { lesson -> lesson_interval(lesson)?.let { lesson to it } }
			panel.addView(text(class_count(lessons.map { it.time }.distinct().size, interface_language(this)), 18f))
			val start = timed.minOfOrNull { it.second.first }
			val end = timed.maxOfOrNull { it.second.second }
			if (start != null) panel.addView(text(tr(this, "First class: ", "Начало занятий: ") + start))
			if (end != null) panel.addView(text(tr(this, "End of classes: ", "Конец занятий: ") + end))
			val now = moscow_time()
			val slots = when {
				selected_date < today() -> WidgetSlots(emptyList(), emptyList())
				selected_date == today() -> widget_slots(lessons, now)
				else -> WidgetSlots(emptyList(), timed.filter { it.second.first == start }.map { it.first })
			}
			if (slots.current.isNotEmpty()) panel.addView(text(tr(this, "Now: ", "Сейчас: ") + slots.current.joinToString(" / ") { it.title }))
			if (slots.next.isNotEmpty()) {
				panel.addView(text(tr(this, "Next: ", "Следующая пара: ") + slots.next.first().time))
				panel.addView(text(slots.next.joinToString(" / ") { it.title }))
			} else if (timed.isNotEmpty() && selected_date <= today()) {
				panel.addView(text(tr(this, "No more scheduled classes.", "Больше занятий по расписанию нет."), 13f, muted))
			}
			if (timed.size != lessons.size) panel.addView(text(tr(this, "Some class times are unavailable.", "Время некоторых занятий неизвестно."), 12f, muted))
		}
		dialog.setContentView(ScrollView(this).apply { addView(panel) })
		dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
		dialog.show()
		dialog.window?.setLayout((resources.displayMetrics.widthPixels - dp(32)).coerceAtLeast(dp(160)), -2)
	}



	private fun choose_browse_option(label: String, options: List<BrowseOption>, on_select: (BrowseOption) -> Unit) {
		val dialog = Dialog(this)
		dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
		val heading = row().apply {
			addView(text(label, 15f), LinearLayout.LayoutParams(0, -2, 1f))
			addView(command("×") { dialog.dismiss() }.apply {
				textSize = 25f
				contentDescription = tr(this@MainActivity, "Close", "Закрыть")
			}, LinearLayout.LayoutParams(dp(48), dp(48)))
		}
		val search = settings_input("").apply {
			hint = tr(this@MainActivity, "Search", "Поиск")
			setHintTextColor(muted)
			textSize = 14f
		}
		val list = ListView(this).apply {
			setBackgroundColor(palette.surface)
			divider = null
			dividerHeight = 0
			isVerticalFadingEdgeEnabled = false
			isHorizontalFadingEdgeEnabled = false
			overScrollMode = View.OVER_SCROLL_NEVER
			selector = RippleDrawable(ColorStateList.valueOf((palette.accent and 0x00FFFFFF) or 0x22000000),
				null, ColorDrawable(Color.WHITE))
		}
		val list_height = minOf(dp(280), resources.displayMetrics.heightPixels / 3,
			dp(44) * options.size.coerceIn(1, 7))
		val panel = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			background = GradientDrawable().apply {
				setColor(palette.surface)
				setStroke(dp(1).coerceAtLeast(1), border)
			}
			setPadding(dp(12), dp(2), dp(12), dp(8))
			isFocusableInTouchMode = true
			addView(heading, LinearLayout.LayoutParams(-1, dp(48)))
			addView(search, LinearLayout.LayoutParams(-1, dp(40)))
			addView(list, LinearLayout.LayoutParams(-1, list_height).apply { topMargin = dp(6) })
		}
		val visible = options.toMutableList()
		val adapter = object : ArrayAdapter<BrowseOption>(this, android.R.layout.simple_list_item_1, visible) {
			override fun getView(position: Int, convertView: View?, parent: ViewGroup): View =
				text(getItem(position)?.label.orEmpty(), 14f).apply {
					minHeight = dp(44)
					gravity = Gravity.CENTER_VERTICAL
					setPadding(dp(8), dp(4), dp(8), dp(4))
				}
		}
		list.adapter = adapter
		list.setOnItemClickListener { _, _, position, _ ->
			val choice = adapter.getItem(position) ?: return@setOnItemClickListener
			dialog.dismiss()
			on_select(choice)
		}
		search.addTextChangedListener(object : TextWatcher {
			override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
			override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
				val query = s.toString().trim()
				visible.clear()
				visible.addAll(options.filter { option -> query.split(Regex("\\s+")).all { option.label.contains(it, ignoreCase = true) } })
				adapter.notifyDataSetChanged()
			}
			override fun afterTextChanged(s: Editable?) {}
		})
		dialog.setContentView(panel)
		dialog.setCanceledOnTouchOutside(true)
		panel.requestFocus()
		dialog.window?.apply {
			setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
			addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
			setDimAmount(0.55f)
			setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or
				WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
		}
		dialog.show()
		dialog.window?.setLayout(minOf(resources.displayMetrics.widthPixels - dp(32), dp(480)),
			ViewGroup.LayoutParams.WRAP_CONTENT)
	}



	private fun browse_visible(mode: BrowseMode): Boolean = !isFinishing && !isDestroyed &&
		browse_mode == mode && !settings_open && terminal_screen == null



	private fun load_catalog(mode: BrowseMode, force: Boolean) {
		val state = browse_states.getValue(mode)
		if (state.loading || (!force && state.catalog != null)) return
		state.loading = true
		state.error = ""
		val filters = state.filters.toMap()
		if (browse_visible(mode)) render_schedule()
		browse_executor.execute {
			val result = runCatching { load_browse_catalog(mode, filters) }
			runOnUiThread {
				if (isDestroyed) return@runOnUiThread
				state.loading = false
				result.onSuccess { state.catalog = it }.onFailure { state.error = it.message ?: "Network error" }
				if (browse_visible(mode)) render_schedule()
			}
		}
	}



	private fun load_browse_week(force: Boolean) {
		val mode = browse_mode ?: return
		val target = browse_states.getValue(mode).target ?: return
		val date = selected_date
		val key = browse_url(target, date)
		if (key in browse_pending) return
		if (!force && read_browse_week(this, target, date).lessons != null) return
		browse_pending.add(key)
		browse_errors.remove(key)
		if (browse_visible(mode)) render_schedule()
		val context = applicationContext
		browse_executor.execute {
			val result = runCatching { refresh_browse_week(context, target, date) }
			runOnUiThread {
				if (isDestroyed) return@runOnUiThread
				browse_pending.remove(key)
				result.onFailure { browse_errors[key] = it.message ?: "Network error" }
				if (browse_visible(mode) && browse_states.getValue(mode).target == target && monday(selected_date) == monday(date)) render_schedule()
			}
		}
	}



	private fun open_terminal() {
		if (terminal_screen != null || palette != ScheduleTheme.SHHWARE) return
		heart_flight.cancel()
		schedule_scroll_y = scroll.scrollY
		(cat.parent as? ViewGroup)?.removeView(cat)
		scroll.visibility = View.GONE
		previous_soft_input_mode = window.attributes.softInputMode
		window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
		val screen = TerminalScreen(this, interface_font, cat) { close_terminal() }
		terminal_screen = screen
		root.addView(screen, FrameLayout.LayoutParams(-1, -1))
		screen.requestApplyInsets()
		cat.set_active(foreground)
	}



	private fun close_terminal() {
		val screen = terminal_screen ?: return
		screen.hide_keyboard()
		(cat.parent as? ViewGroup)?.removeView(cat)
		root.removeView(screen)
		terminal_screen = null
		window.setSoftInputMode(previous_soft_input_mode)
		scroll.visibility = View.VISIBLE
		render_schedule()
		scroll.post { if (terminal_screen == null) scroll.scrollTo(0, schedule_scroll_y) }
	}



	private fun note_view(note: String): TextView {
		val label = "${tr(this, "source note", "примечание")}: $note"
		val spannable = SpannableString(label)

		for (match in web_links(label)) {
			spannable.setSpan(URLSpan(match.url), match.start, match.start + match.url.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
		}

		return text("", 12f, muted).apply {
			text = spannable
			setLinkTextColor(palette.accent)
			movementMethod = LinkMovementMethod.getInstance()
		}
	}



	private fun update_settings_status() {
		val week = monday(selected_date)
		val data = snapshot(this, selected_date)
		settings_status?.text = "${tr(this, "status", "статус")} ($week): ${display_status(this, data.status)}"
	}



	private fun field_background(active: Boolean = false): GradientDrawable = GradientDrawable().apply {
		setColor(if (active) palette.selected else palette.surface)
		setStroke(dp(1).coerceAtLeast(1), muted)
	}



	private fun settings_label(value: String): TextView = text(value, 12f, muted).apply {
		includeFontPadding = false
		setPadding(0, dp(4), 0, dp(2))
	}



	private fun choice_row(items: List<String>, selected: Int, on_select: (Int) -> Unit): LinearLayout {
		val choices = row()
		val buttons = items.map { item ->
			text(item, 15f).apply {
				gravity = Gravity.CENTER
				includeFontPadding = false
				setPadding(dp(6), 0, dp(6), 0)
				isClickable = true
				isFocusable = true
			}
		}
		fun update_selection(index: Int) {
			buttons.forEachIndexed { position, button ->
				val active = position == index
				button.isSelected = active
				button.background = field_background(active)
				button.setTextColor(if (active) palette.on_selected else palette.primary)
			}
		}

		buttons.forEachIndexed { index, button ->
			choices.addView(button, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
				if (index > 0) marginStart = dp(4)
			})
			button.setOnClickListener {
				update_selection(index)
				on_select(index)
			}
		}
		update_selection(selected)
		return choices
	}



	private fun settings_input(value: String): EditText = EditText(this).apply {
		setSingleLine(true)
		typeface = display_font
		textSize = 15f
		gravity = Gravity.CENTER_VERTICAL
		setTextColor(palette.primary)
		setText(value)
		minHeight = 0
		minimumHeight = 0
		setPadding(dp(10), 0, dp(10), 0)
		background = field_background()
	}



	private fun saved_font(): Int = preferences(this).getInt("interface_font", 0).coerceIn(0, font_names.lastIndex)



	private fun load_font(index: Int): Typeface {
		return font_cache.getOrPut(index) {
			val path = font_paths[index]
			if (path == null) Typeface.MONOSPACE else try {
				Typeface.createFromAsset(assets, path)
			} catch (_: RuntimeException) {
				Typeface.MONOSPACE
			}
		}
	}



	@Suppress("DEPRECATION")
	private fun apply_palette() {
		palette = schedule_theme(this)
		if (palette == ScheduleTheme.VIKUSYA) scroll.background = VikusyaBackground(this)
		else scroll.setBackgroundColor(palette.background)
		window.statusBarColor = palette.background
		window.navigationBarColor = palette.background
		val light_flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
		val flags = window.decorView.systemUiVisibility
		window.decorView.systemUiVisibility = if (palette != ScheduleTheme.SHHWARE) flags or light_flags else flags and light_flags.inv()
	}



	private fun dropdown(items: List<String>, initial: Int, fonts: Boolean = false, on_select: (Int) -> Unit): TextView {
		var selected = initial
		val field = text("${items[selected]}  ▾", 15f).apply {
			gravity = Gravity.CENTER_VERTICAL
			setPadding(dp(10), 0, dp(10), 0)
			background = field_background()
			isClickable = true
			isFocusable = true
		}
		field.setOnClickListener {
			val popup = ListPopupWindow(this)
			popup.anchorView = field
			popup.width = field.width
			popup.isModal = true
			popup.setBackgroundDrawable(field_background())
			popup.setAdapter(object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, items) {
				override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
					val active = position == selected
					return text((if (active) "> " else "  ") + items[position], 15f,
						if (active) palette.on_selected else palette.primary).apply {
						gravity = Gravity.CENTER_VERTICAL
						minHeight = dp(44)
						setPadding(dp(10), 0, dp(10), 0)
						setBackgroundColor(if (active) palette.selected else palette.surface)
						if (fonts) typeface = load_font(position)
					}
				}
			})
			popup.setOnItemClickListener { _, _, position, _ ->
				selected = position
				field.text = "${items[selected]}  ▾"
				popup.dismiss()
				on_select(position)
			}
			popup.show()
		}
		return field
	}



	private fun render_settings() {
		settings_open = true
		header()
		val config = settings(this)
		content.addView(text(tr(this, "> SETTINGS", "> НАСТРОЙКИ"), 18f))
		var selected_font = saved_font()
		var selected_theme = palette.ordinal
		var selected_language = if (interface_language(this) == "ru") 1 else 0
		var selected_university = if (config.university == "sheets") 1 else 0
		val faculty_label = settings_label(tr(this, "FACULTY", "ФАКУЛЬТЕТ"))
		val faculty = settings_input(faculties.firstOrNull { it.first == config.faculty }?.second.orEmpty()).apply {
			hint = "ФЭ"
			setHintTextColor(muted)
		}
		val group = settings_input(config.group)
		fun update_source_fields() {
			faculty.visibility = if (selected_university == 1) View.GONE else View.VISIBLE
			faculty_label.visibility = faculty.visibility
		}
		content.addView(settings_label(tr(this, "LANGUAGE", "ЯЗЫК")))
		content.addView(choice_row(listOf("English", "Русский"), selected_language) { selected_language = it })
		content.addView(settings_label(tr(this, "UNIVERSITY", "УНИВЕРСИТЕТ")))
		content.addView(choice_row(listOf("Радик", "Политех"), selected_university) {
			selected_university = it
			update_source_fields()
		})
		content.addView(faculty_label)
		content.addView(faculty, LinearLayout.LayoutParams(-1, dp(40)))
		content.addView(settings_label(tr(this, "GROUP", "ГРУППА")))
		content.addView(group, LinearLayout.LayoutParams(-1, dp(40)))
		update_source_fields()
		rule()
		val teachers = CheckBox(this).apply {
			text = tr(this@MainActivity, "Show teachers", "Показывать преподавателей")
			typeface = display_font
			setTextColor(palette.primary)
			buttonTintList = ColorStateList.valueOf(palette.accent)
			isChecked = show_teachers(this@MainActivity)
		}
		content.addView(teachers)
		content.addView(settings_label(tr(this, "THEME", "ТЕМА")))
		content.addView(dropdown(ScheduleTheme.values().map { it.label }, selected_theme) { selected_theme = it }, LinearLayout.LayoutParams(-1, dp(40)))
		content.addView(settings_label(tr(this, "FONT", "ШРИФТ")))
		val preview = text("09:55 – 11:30 / История России", 14f).apply { typeface = load_font(selected_font) }
		content.addView(dropdown(font_names, selected_font, true) {
			selected_font = it
			preview.typeface = load_font(selected_font)
		}, LinearLayout.LayoutParams(-1, dp(40)))
		content.addView(preview)
		content.addView(text(tr(this, "Auto refresh: 60 min / MSK", "Автообновление: 60 мин / МСК"), 12f, muted))
		settings_status = text("", 12f, muted).also { content.addView(it) }
		update_settings_status()
		rule()
		content.addView(command(tr(this, "Save", "Сохранить"), true) {
			val name = group.text.toString().trim()
			if (name.isBlank()) {
				group.error = tr(this, "Enter a group number", "Введите номер группы")
				return@command
			}
			val faculty_id = if (selected_university == 1) config.faculty else {
				val abbreviation = faculty.text.toString().trim()
				val match = faculties.firstOrNull { it.second.equals(abbreviation, ignoreCase = true) }
				if (match == null) {
					faculty.error = tr(this, "Use: ФРТ, ФЭ, ФАИТУ, ФВТ, ИЭФ, ОА, ИДО", "Допустимо: ФРТ, ФЭ, ФАИТУ, ФВТ, ИЭФ, ОА, ИДО")
					faculty.requestFocus()
					return@command
				}
				match.first
			}
			val new_config = Settings(name, faculty_id, if (selected_university == 1) "sheets" else "rsreu")
			interface_font = load_font(selected_font)
			preferences(this).edit().putInt("interface_font", selected_font)
				.putString("interface_theme", ScheduleTheme.values()[selected_theme].name).apply()
			apply_palette()
			save_settings(this, new_config, teachers.isChecked, if (selected_language == 1) "ru" else "en")
			settings_open = false
			if (new_config != config) {
				selected_date = today()
				browse_mode = null
			}
			render_schedule()
			render_widgets(this)
			request_refresh(this, monday(selected_date))
			if (monday(selected_date) != monday(today())) request_refresh(this)
		})
		content.addView(text("shh-schedule / v0.11.0", 12f, muted))
	}
}
