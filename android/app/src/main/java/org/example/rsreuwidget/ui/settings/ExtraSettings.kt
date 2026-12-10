package org.example.rsreuwidget.ui

import android.app.Dialog
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.ScrollView
import android.graphics.BitmapFactory
import android.widget.ImageView
import android.widget.LinearLayout
import android.view.Gravity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.pets.available_extra_pets
import org.example.rsreuwidget.pets.cat_names
import org.example.rsreuwidget.pets.load
import org.example.rsreuwidget.pets.store_custom_pet
import org.example.rsreuwidget.pets.delete_custom_pet
import org.example.rsreuwidget.pets.is_custom_pet
import android.widget.Toast
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.themes.shhware_web_enabled
import org.example.rsreuwidget.themes.shhware_eyes_enabled

import android.content.res.ColorStateList
import android.widget.CheckBox
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.cat_choice
import org.example.rsreuwidget.settings.resolved_cat_choice
import org.example.rsreuwidget.settings.finished_policy
import org.example.rsreuwidget.settings.launch_screen
import org.example.rsreuwidget.settings.sounds_enabled
import org.example.rsreuwidget.settings.background_enabled
import org.example.rsreuwidget.settings.typography_scale
import org.example.rsreuwidget.settings.optical_ratio
import org.example.rsreuwidget.settings.tr

internal class ExtraSettings(private val activity: MainActivity, private val on_change: () -> Unit) {
	private val prefs = preferences(activity)
	private var chosen_cat = cat_choice(activity)
	private var finished = finished_policy(activity)
	private var launch = launch_screen(activity)
	private var size = prefs.getInt("text_scale", 100).coerceIn(85, 125)
	private var widget_opacity = prefs.getInt("widget_opacity", 100).coerceIn(0, 100)
	private val reminder_values = listOf(0, 15, 30, 45, 60)
	private var reminder = prefs.getInt("reminder_minutes", 0).let { if (it in reminder_values) it else 0 }
	private lateinit var translated_subjects: CheckBox
	private lateinit var makeup_reminders: CheckBox
	private lateinit var task_reminders: CheckBox
	private lateinit var cats: CheckBox
	private var cats_changed = false
	private lateinit var sounds: CheckBox
	private lateinit var cat_chaos: CheckBox
	private var cat_chaos_key: String? = null
	private lateinit var background: CheckBox
	private lateinit var widget_cards: CheckBox
	private lateinit var widget_class_stripe: CheckBox
	private lateinit var widget_animation: CheckBox
	private lateinit var widget_pets: CheckBox
	private lateinit var changes: CheckBox
	private lateinit var updates: CheckBox
	private var logo: CheckBox? = null
	private var shhware_web: CheckBox? = null
	private var shhware_eyes: CheckBox? = null
	private lateinit var electives: CheckBox
	private lateinit var remote: CheckBox


	private fun toggle(label: String, checked: Boolean): CheckBox = with(activity) {
		CheckBox(this).apply {
			text = label
			typeface = display_font
			textSize = 14f * typography_scale(activity, display_font)
			setTextColor(palette.primary)
			buttonTintList = ColorStateList.valueOf(palette.accent)
			isChecked = checked
			setOnCheckedChangeListener { _, _ -> on_change() }
			minHeight = dp(44)
			content.addView(this, LinearLayout.LayoutParams(-1, -2))
		}
	}



	private fun select(label: String, items: List<String>, index: Int, scroll_dialog: Boolean = false, change: (Int) -> Unit) = with(activity) {
		content.addView(settings_label(label))
		content.addView(dropdown(items, index, scroll_dialog = scroll_dialog, on_select = { change(it); on_change() }).apply {
			minHeight = dp(44)
			setPadding(dp(12), dp(6), dp(12), dp(6))
		}, LinearLayout.LayoutParams(-1, -2))
	}


	fun render_theme_options() = with(activity) {
		if (palette == ScheduleTheme.SHHWARE) {
			logo = toggle(tr(this, "Show Shhware logo", "Показывать логотип Shhware", "Afficher le logo Shhware"), prefs.getBoolean("show_logo", true))
			content.addView(settings_label(tr(this, "Shhware background", "Фон Shhware", "Fond Shhware")))
			shhware_web = toggle(tr(this, "Spiderweb", "Паутина", "Toile d’araignée"), shhware_web_enabled(this))
			shhware_eyes = toggle(tr(this, "Eyes", "Глаза", "Yeux"), shhware_eyes_enabled(this))
		}

		if (palette == ScheduleTheme.SOFTPAW) {
			val chaos_key = "heart_catch_chaos"
			cat_chaos = toggle(tr(this, "Cat chaos mode", "Пидорасенье кота", "Mode chaos du chat"), prefs.getBoolean(chaos_key, false))
			cat_chaos_key = chaos_key
			content.addView(text(tr(this, "Try to catch all hearts at once, interrupting the current jump.", "Питомец пытается ловить все сердечки сразу, прерывая текущий прыжок.", "Le compagnon tente de saisir tous les cœurs à la fois."), 12f, muted))
		}

		background = toggle(tr(this, "Decorative background", "Декоративный фон", "Fond décoratif"), background_enabled(this))
	}



	fun sync_background_setting() {
		background.setOnCheckedChangeListener(null)
		background.isChecked = prefs.getBoolean("background_enabled", background.isChecked)
		background.setOnCheckedChangeListener { _, _ -> on_change() }
	}

	fun render_text_options(preview: android.widget.TextView) = with(activity) {
		val title = tr(this, "Text size", "Размер текста", "Taille du texte")
		val label = settings_label("$title — $size%")
		content.addView(label)
		val slider = android.widget.SeekBar(this).apply {
			max = 40
			progress = size - 85
			progressTintList = ColorStateList.valueOf(palette.accent)
			thumbTintList = ColorStateList.valueOf(palette.accent)
			progressBackgroundTintList = ColorStateList.valueOf(palette.border)
			contentDescription = title
		}
		val bar = row()
		bar.addView(text("85%", 12f, muted))
		cell(bar, slider)
		bar.addView(text("125%", 12f, muted))
		content.addView(bar)
		fun update_preview() {
			label.text = "$title — $size%"
			preview.textSize = 14f * optical_ratio(activity, preview.typeface) * size / 100f
		}
		update_preview()
		var dragging = false
		slider.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
			override fun onStartTrackingTouch(view: android.widget.SeekBar) {
				dragging = true
				cancel_navigation_swipe()
			}
			override fun onProgressChanged(view: android.widget.SeekBar, value: Int, fromUser: Boolean) {
				size = value + 85
				update_preview()
				if (!dragging && fromUser) on_change()
			}
			override fun onStopTrackingTouch(view: android.widget.SeekBar) {
				dragging = false
				on_change()
			}
		})
		content.addView(command(tr(this, "Reset to 100%", "Вернуть 100%", "Rétablir 100 %")) {
			slider.progress = 15
			on_change()
		})
	}



	fun render_navigation() = with(activity) {
		val labels = listOf(tr(this, "Classic", "Классика", "Classique"), tr(this, "Rounded", "Скругление", "Arrondi"))
		val styles = listOf(MenuStyle.CLASSIC, MenuStyle.ROUNDED)
		val selected = styles.indexOf(menu_style(this))
		val drawer_label = settings_label(tr(this, "Side menu style", "Стиль бокового меню", "Style du menu latéral"))
		val previews = row()
		fun show_drawer_style(fullscreen: Boolean) {
			val visibility = if (fullscreen) android.view.View.GONE else android.view.View.VISIBLE
			drawer_label.visibility = visibility
			previews.visibility = visibility
		}
		select(tr(this, "Menu mode", "Режим меню", "Mode du menu"), listOf(
			tr(this, "Fullscreen", "На весь экран", "Plein écran"),
			tr(this, "Side drawer", "Боковое меню", "Menu latéral")
		), if (fullscreen_menu(this)) 0 else 1) { index ->
			prefs.edit().putBoolean("menu_fullscreen", index == 0).apply()
			show_drawer_style(index == 0)
		}
		show_drawer_style(fullscreen_menu(this))
		content.addView(drawer_label)
		val captions = mutableListOf<android.widget.TextView>()
		fun choose(index: Int) {
			prefs.edit().putInt("menu_style", index).apply()
			captions.forEachIndexed { i, caption ->
				caption.text = action_label(labels[i])
				caption.setTextColor(if (i == index) palette.primary else muted)
				caption.setTypeface(display_font, if (i == index) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
				previews.getChildAt(i).isSelected = i == index
			}
		}
		for ((i, style) in styles.withIndex()) {
			val tile = LinearLayout(this).apply {
				orientation = LinearLayout.VERTICAL
				gravity = Gravity.CENTER
				isFocusable = true
				contentDescription = labels[i]
				isSelected = i == selected
				setOnClickListener { choose(i) }
			}
			tile.addView(android.view.View(this).apply { background = menu_shape(style, true) }, LinearLayout.LayoutParams(dp(44), dp(28)))
			val caption = text(action_label(labels[i]), 12f, if (i == selected) palette.primary else muted).apply {
				if (i == selected) setTypeface(display_font, android.graphics.Typeface.BOLD)
			}
			captions.add(caption)
			tile.addView(caption)
			cell(previews, tile)
		}
		content.addView(previews)
		select(tr(this, "Startup screen", "Экран при запуске", "Écran de démarrage"), listOf(tr(this, "Groups", "Группы", "Groupes"), tr(this, "Teachers", "Преподаватели", "Enseignants"), tr(this, "Rooms", "Аудитории", "Salles"), tr(this, "Settings", "Настройки", "Paramètres")), launch) { launch = it }
	}



	private fun choose_pet(names: Map<Int, String>, featured: List<Int>, other: List<Int>, on_import: () -> Unit, on_select: (Int) -> Unit) = with(activity) {
		val dialog = Dialog(this)
		dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
		val panel = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
		}
		val scroller = ScrollView(this).apply {
			background = dropdown_window_background()
			foreground = dropdown_window_background(android.graphics.Color.TRANSPARENT)
			addView(panel, android.widget.FrameLayout.LayoutParams(-1, -2))
			overScrollMode = View.OVER_SCROLL_NEVER
		}
		fun add_pet(parent: LinearLayout, id: Int) {
			val selected = chosen_cat == id
			val button = command(names.getValue(id), active = selected) {
				dialog.dismiss()
				on_select(id)
			}.apply {
				gravity = Gravity.START or Gravity.CENTER_VERTICAL
				setPadding(dp(12), paddingTop, dp(12), paddingBottom)
				setTextColor(if (selected) palette.primary else muted)
				if (selected) setTypeface(display_font, Typeface.BOLD)
			}
			parent.addView(button, LinearLayout.LayoutParams(-1, -2))
		}
		val normal = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
		val anime = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
		val anime_ids = other.filter { it in 18..23 }
		if (anime_ids.isNotEmpty()) {
			val selected_tab = if (chosen_cat in anime_ids) 1 else 0
			normal.visibility = if (selected_tab == 0) View.VISIBLE else View.GONE
			anime.visibility = if (selected_tab == 1) View.VISIBLE else View.GONE
			panel.addView(choice_row(listOf(tr(this, "Pets", "Питомцы", "Compagnons"), tr(this, "Anime", "Аниме", "Anime")), selected_tab) {
				normal.visibility = if (it == 0) View.VISIBLE else View.GONE
				anime.visibility = if (it == 1) View.VISIBLE else View.GONE
			}, LinearLayout.LayoutParams(-1, -2))
		}
		normal.addView(command(tr(this, "+ Add pet", "+ Загрузить своего питомца", "+ Importer un compagnon")) {
			dialog.dismiss()
			on_import()
		}, LinearLayout.LayoutParams(-1, -2))
		add_pet(normal, 0)
		for (id in featured) add_pet(normal, id)
		val ordinary = other.filter { it !in 18..23 }
		if (ordinary.isNotEmpty()) {
			val label = tr(this, "Other pets", "Другие питомцы", "Autres compagnons")
			val hidden = LinearLayout(this).apply {
				orientation = LinearLayout.VERTICAL
				visibility = View.GONE
				setPadding(dp(12), 0, 0, 0)
			}
			val heading = command("$label (${ordinary.size})  ${collapse_marker(activity, false)}") {}.apply {
				gravity = Gravity.START or Gravity.CENTER_VERTICAL
				setPadding(dp(12), paddingTop, dp(12), paddingBottom)
				setOnClickListener {
					val expanded = hidden.visibility != View.VISIBLE
					hidden.visibility = if (expanded) View.VISIBLE else View.GONE
					text = action_label("$label (${ordinary.size})  ${collapse_marker(activity, expanded)}")
					if (expanded) scroller.post { scroller.smoothScrollTo(0, top) }
				}
			}
			normal.addView(heading, LinearLayout.LayoutParams(-1, -2))
			for (id in ordinary) add_pet(hidden, id)
			normal.addView(hidden, LinearLayout.LayoutParams(-1, -2))
		}
		for (id in anime_ids) add_pet(anime, id)
		panel.addView(normal, LinearLayout.LayoutParams(-1, -2))
		panel.addView(anime, LinearLayout.LayoutParams(-1, -2))
		dialog.setContentView(scroller)
		dialog.setCanceledOnTouchOutside(true)
		dialog.window?.apply {
			setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
			addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
			setDimAmount(0.55f)
		}
		dialog.show()
		dialog.window?.setLayout(minOf(dp(400), resources.displayMetrics.widthPixels - dp(32)),
			minOf(dp(352), resources.displayMetrics.heightPixels / 2))
	}



	fun render_pets() = with(activity) {
		cats = toggle(tr(this, "Show pets", "Показывать питомцев", "Afficher les compagnons"), prefs.getBoolean("cats_enabled", true))
		cats.setOnCheckedChangeListener { _, _ -> cats_changed = true; on_change() }
		section_gap(8)
		val preview = ImageView(this).apply {
			scaleType = ImageView.ScaleType.FIT_CENTER
			contentDescription = tr(activity, "Selected pet preview", "Предпросмотр питомца", "Aperçu du compagnon sélectionné")
		}
		var extra = available_extra_pets(this)
		val names = linkedMapOf(0 to tr(this, "Theme default", "По умолчанию", "Par défaut"))
		for ((index, name) in cat_names.withIndex()) names[index + 1] = name
		for (pet in extra) names[pet.id] = pet.name
		names[16] = "Dino"
		names[2] = tr(this, "Shhware cat", "Кот Shhware", "Chat Shhware")
		names[7] = tr(this, "Softpaw cat", "Кот Softpaw", "Chat Softpaw")
		val featured = listOf(17, 14, 16, 2, 7).filter { it in names }
		fun other() = names.keys.filter { it != 0 && it !in featured }
		fun update_preview() {
			val choice = if (chosen_cat == 0 && palette == ScheduleTheme.DESERT) 16
				else resolved_cat_choice(chosen_cat, palette == ScheduleTheme.SOFTPAW)
			val pet = extra.firstOrNull { it.id == choice }
			if (choice == 16) { preview.setImageResource(R.drawable.dino_preview); preview.setColorFilter(palette.primary); return }
			preview.clearColorFilter()
			val sprite = if (pet != null) pet.load(activity, "idle")
				else if (choice in 1..6) assets.open("pets/cat_${choice}/idle.png").use { BitmapFactory.decodeStream(it) }
				else BitmapFactory.decodeResource(resources, R.drawable.cat_softpaw)
			if (sprite == null) { preview.setImageDrawable(null); return }
			val frame_width = pet?.cell ?: if (choice == 7) 32 else 36
			val frame_height = pet?.cell ?: if (choice == 7) 32 else 24
			val frame = Bitmap.createBitmap(sprite, 0, 0, frame_width, frame_height)
			val pixels = IntArray(frame.width * frame.height)
			frame.getPixels(pixels, 0, frame.width, 0, 0, frame.width, frame.height)
			var left = frame.width; var top = frame.height; var right = 0; var bottom = 0
			for (y in 0 until frame.height) for (x in 0 until frame.width) {
				if (pixels[y * frame.width + x] ushr 24 == 0) continue
				left = minOf(left, x); top = minOf(top, y); right = maxOf(right, x + 1); bottom = maxOf(bottom, y + 1)
			}
			val visible = if (right > left && bottom > top) Bitmap.createBitmap(frame, left, top, right - left, bottom - top) else frame
			preview.setImageBitmap(Bitmap.createScaledBitmap(visible, visible.width * 4, visible.height * 4, false))
		}
		content.addView(settings_label(tr(this, "Pet", "Питомец", "Compagnon")))
		val field = dropdown_field(names[chosen_cat] ?: names.getValue(0))
		val delete = command(tr(this, "Remove custom pet", "Удалить своего питомца", "Supprimer le compagnon")) {}.apply { visibility = if (is_custom_pet(chosen_cat)) View.VISIBLE else View.GONE }
		fun select_pet(id: Int) {
			chosen_cat = id
			field.text = action_label("${names.getValue(id)}  ${collapse_marker(activity, false)}")
			delete.visibility = if (is_custom_pet(id)) View.VISIBLE else View.GONE
			update_preview()
			on_change()
		}
		delete.setOnClickListener {
			val id = chosen_cat
			confirm_makeup_delete(tr(this, "Remove this custom pet?", "Удалить этого питомца?", "Supprimer ce compagnon ?")) {
				if (delete_custom_pet(activity, id)) {
					names.remove(id)
					extra = available_extra_pets(activity)
					select_pet(0)
				}
			}
		}
		field.setOnClickListener {
			choose_pet(names, featured, other(), on_import = {
				pick_personal_image(pet = true) { image ->
					try {
						val id = store_custom_pet(activity, image.name, image.bitmap)
						if (field.isAttachedToWindow) {
							extra = available_extra_pets(activity)
							names[id] = extra.first { it.id == id }.name
							select_pet(id)
						}
					} catch (_: Exception) {
						Toast.makeText(activity, tr(activity, "Could not save pet", "Не удалось сохранить питомца", "Impossible d’enregistrer le compagnon"), Toast.LENGTH_SHORT).show()
					} finally { image.bitmap.recycle() }
				}
			}, on_select = { select_pet(it) })
		}
		content.addView(field, LinearLayout.LayoutParams(-1, -2))
		content.addView(preview, LinearLayout.LayoutParams(dp(76), dp(36)).apply { gravity = Gravity.CENTER_HORIZONTAL })
		content.addView(delete)
		update_preview()
		section_gap(8)
		sounds = toggle(tr(this, "Pet sounds", "Звуки питомцев", "Sons des compagnons"), sounds_enabled(this))
	}



	fun render_schedule_options() = with(activity) {
		electives = toggle(tr(this, "Show elective classes", "Показывать факультативные занятия", "Afficher les cours facultatifs"), prefs.getBoolean("show_electives", true))
		remote = toggle(tr(this, "Show remote classes", "Показывать дистанционные занятия", "Afficher les cours à distance"), prefs.getBoolean("show_remote", true))
		translated_subjects = toggle(tr(this, "Translate subject names", "Переводить названия предметов", "Traduire les noms des matières"), prefs.getBoolean("translate_subjects", false))
		content.addView(text(tr(this, "Uses the interface language. Unknown subjects stay in the original language.", "Используется язык интерфейса. Незнакомые предметы остаются на языке оригинала.", "Utilise la langue de l’interface. Les matières inconnues restent dans leur langue d’origine."), 12f, muted))

		section_gap(8)
		select(tr(this, "Finished classes", "Прошедшие пары", "Cours terminés"), listOf(tr(this, "Collapsed (expandable)", "Сворачивать (можно раскрыть)", "Repliés (dépliables)"), tr(this, "Always visible", "Всегда показывать", "Toujours afficher"), tr(this, "Hide completely", "Полностью скрывать", "Masquer complètement")), finished) { finished = it }
	}



	fun render_widgets_options() = with(activity) {
		content.addView(settings_label(tr(this, "Class cards", "Карточки пар", "Cartes de cours")))
		widget_cards = toggle(tr(this, "Outline widget class cards", "Обводка окон пар", "Contour des cartes de cours"), org.example.rsreuwidget.settings.widget_cards_enabled(this))
		widget_class_stripe = toggle(tr(this, "Class stripe on the left", "Полоска слева от пары", "Barre à gauche du cours"), org.example.rsreuwidget.settings.widget_class_stripe_enabled(this))
		section_gap(8)
		content.addView(settings_label(tr(this, "Background", "Фон", "Fond")))
		val opacity_title = tr(this, "Opacity", "Непрозрачность", "Opacité")
		val opacity_label = settings_label("$opacity_title — $widget_opacity%")
		content.addView(opacity_label)
		val opacity_slider = android.widget.SeekBar(this).apply {
			max = 100
			progress = widget_opacity
			progressTintList = ColorStateList.valueOf(palette.accent)
			thumbTintList = ColorStateList.valueOf(palette.accent)
			progressBackgroundTintList = ColorStateList.valueOf(palette.border)
			contentDescription = opacity_title
		}
		val opacity_bar = row()
		opacity_bar.addView(text("0%", 12f, muted))
		cell(opacity_bar, opacity_slider)
		opacity_bar.addView(text("100%", 12f, muted))
		content.addView(opacity_bar)
		var opacity_dragging = false
		opacity_slider.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
			override fun onStartTrackingTouch(view: android.widget.SeekBar) {
				opacity_dragging = true
				cancel_navigation_swipe()
			}
			override fun onProgressChanged(view: android.widget.SeekBar, value: Int, fromUser: Boolean) {
				widget_opacity = value
				opacity_label.text = "$opacity_title — $value%"
				if (fromUser && !opacity_dragging) on_change()
			}
			override fun onStopTrackingTouch(view: android.widget.SeekBar) {
				opacity_dragging = false
				on_change()
			}
		})
		widget_animation = toggle(tr(this, "Animate widget backgrounds (experimental)", "Анимация фона виджетов (экспериментально)", "Animer le fond des widgets (expérimental)"), org.example.rsreuwidget.settings.widget_animation_enabled(this))
		section_gap(8)
		content.addView(settings_label(tr(this, "Pets", "Питомцы", "Compagnons")))
		widget_pets = toggle(tr(this, "Show pets on widgets (experimental)", "Показывать питомцев на виджетах (экспериментально)", "Afficher les compagnons sur les widgets (expérimental)"), org.example.rsreuwidget.settings.widget_pets_enabled(this))
	}



	fun render_notifications() = with(activity) {
		select(tr(this, "Class reminders (approximate)", "Напоминания о парах (примерно)", "Rappels de cours (approximatifs)"), reminder_values.map { if (it == 0) tr(this, "Off", "Выкл.", "Désactivé") else tr(this, "$it min before", "За $it мин", "$it min avant") }, reminder_values.indexOf(reminder)) { reminder = reminder_values[it] }
		changes = toggle(tr(this, "Schedule change notifications", "Уведомления об изменениях расписания", "Notifications de modification des cours"), prefs.getBoolean("notify_changes", false))
		section_gap(8)
		content.addView(settings_label(tr(this, "Personal reminders", "Личные напоминания", "Rappels personnels")))
		makeup_reminders = toggle(tr(this, "Make-up reminders (one day before)", "Напоминания об отработках (за сутки)", "Rappels de rattrapage (la veille)"), prefs.getInt("makeup_reminder_minutes", 0) > 0)
		task_reminders = toggle(tr(this, "Task reminders (one day before)", "Напоминания о задачах (за сутки)", "Rappels de tâches (la veille)"), prefs.getBoolean("task_reminders", false))
	}



	fun render_updates() = with(activity) {
		updates = toggle(tr(this, "Automatic update checks", "Автоматическая проверка обновлений", "Recherche automatique des mises à jour"), prefs.getBoolean("check_updates", true))
	}



	fun save() {
		val editor = prefs.edit()
		logo?.let { editor.putBoolean("show_logo", it.isChecked) }
		shhware_web?.let { editor.putBoolean("shhware_web_enabled", it.isChecked) }
		shhware_eyes?.let { editor.putBoolean("shhware_eyes_enabled", it.isChecked) }
		cat_chaos_key?.let { editor.putBoolean(it, cat_chaos.isChecked) }
		if (shhware_web != null && shhware_eyes != null)
			editor.remove("shhware_background_mode").remove("shhware_pixel_background")
		editor
			.putBoolean("show_electives", electives.isChecked).putBoolean("show_remote", remote.isChecked)
		if (cats_changed) editor.putBoolean("cats_enabled", cats.isChecked)
		editor.putBoolean("translate_subjects", translated_subjects.isChecked).putBoolean("sounds_enabled", sounds.isChecked)
			.putBoolean("widget_cards_enabled", widget_cards.isChecked).putBoolean("widget_class_stripe_enabled", widget_class_stripe.isChecked)
			.putBoolean("widget_animation_enabled", widget_animation.isChecked).putInt("widget_opacity", widget_opacity)
			.putBoolean("widget_pets_enabled", widget_pets.isChecked)
			.putBoolean("background_enabled", background.isChecked).putInt("cat_choice", chosen_cat).putInt("text_scale", size)
			.putInt("finished_policy", finished).putInt("launch_screen", launch).putInt("reminder_minutes", reminder)
			.putInt("makeup_reminder_minutes", if (makeup_reminders.isChecked) 1440 else 0).putBoolean("task_reminders", task_reminders.isChecked).putBoolean("notify_changes", changes.isChecked).putBoolean("check_updates", updates.isChecked).apply()
	}

	fun notifications_requested() = reminder > 0 || makeup_reminders.isChecked || task_reminders.isChecked || changes.isChecked
}
