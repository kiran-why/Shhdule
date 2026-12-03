package org.example.rsreuwidget.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.ImageView
import android.widget.LinearLayout
import android.view.Gravity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.pets.available_extra_pets
import org.example.rsreuwidget.pets.cat_names
import org.example.rsreuwidget.pets.load
import org.example.rsreuwidget.themes.ScheduleTheme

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
import org.example.rsreuwidget.settings.text_scale
import org.example.rsreuwidget.settings.tr

internal class ExtraSettings(private val activity: MainActivity, private val on_change: () -> Unit) {
	private val prefs = preferences(activity)
	private var chosen_cat = cat_choice(activity)
	private var finished = finished_policy(activity)
	private var launch = launch_screen(activity)
	private val sizes = listOf(85, 100, 110, 125)
	private var size = prefs.getInt("text_scale", 100).let { if (it in sizes) it else 100 }
	private val reminder_values = listOf(0, 15, 30, 45, 60)
	private var reminder = prefs.getInt("reminder_minutes", 0).let { if (it in reminder_values) it else 0 }
	private lateinit var translated_subjects: CheckBox
	private lateinit var makeup_reminders: CheckBox
	private lateinit var task_reminders: CheckBox
	private lateinit var cats: CheckBox
	private var cats_changed = false
	private lateinit var sounds: CheckBox
	private lateinit var background: CheckBox
	private lateinit var widget_cards: CheckBox
	private lateinit var widget_class_stripe: CheckBox
	private lateinit var widget_animation: CheckBox
	private lateinit var changes: CheckBox
	private lateinit var updates: CheckBox
	private var logo: CheckBox? = null
	private lateinit var electives: CheckBox
	private lateinit var remote: CheckBox


	private fun toggle(label: String, checked: Boolean): CheckBox = with(activity) {
		CheckBox(this).apply {
			text = label
			typeface = display_font
			textSize = 14f * text_scale(activity)
			setTextColor(palette.primary)
			buttonTintList = ColorStateList.valueOf(palette.accent)
			isChecked = checked
			setOnCheckedChangeListener { _, _ -> on_change() }
			minHeight = dp(44)
			content.addView(this, LinearLayout.LayoutParams(-1, -2))
		}
	}



	private fun select(label: String, items: List<String>, index: Int, scroll_dialog: Boolean = false, change: (Int) -> Unit) = with(activity) {
		content.addView(settings_label(label).apply { setPadding(0, dp(4), 0, dp(6)) })
		content.addView(dropdown(items, index, scroll_dialog = scroll_dialog, on_select = { change(it); on_change() }).apply {
			minHeight = dp(44)
			setPadding(dp(12), dp(6), dp(12), dp(6))
		}, LinearLayout.LayoutParams(-1, -2))
		section_gap(12)
	}


	fun render_theme_options() = with(activity) {
		if (palette == ScheduleTheme.SHHWARE) logo = toggle(tr(this, "Show Shhware logo", "Показывать логотип Shhware", "Afficher le logo Shhware"), prefs.getBoolean("show_logo", true))
		background = toggle(tr(this, "Decorative background", "Декоративный фон", "Fond décoratif"), background_enabled(this))
	}



	fun render_text_options() = with(activity) {
		select(tr(this, "Text size", "Размер текста", "Taille du texte"), sizes.map { "$it%" }, sizes.indexOf(size)) { size = sizes[it] }
	}



	fun render_navigation() = with(activity) {
		select(tr(this, "Startup screen", "Экран при запуске", "Écran de démarrage"), listOf(tr(this, "Groups", "Группы", "Groupes"), tr(this, "Teachers", "Преподаватели", "Enseignants"), tr(this, "Rooms", "Аудитории", "Salles"), tr(this, "Settings", "Настройки", "Paramètres")), launch) { launch = it }
	}



	fun render_pets() = with(activity) {
		cats = toggle(tr(this, "Show pets", "Показывать питомцев", "Afficher les compagnons"), prefs.getBoolean("cats_enabled", true))
		cats.setOnCheckedChangeListener { _, _ -> cats_changed = true; on_change() }
		section_gap(8)
		val preview = ImageView(this).apply {
			scaleType = ImageView.ScaleType.FIT_CENTER
			contentDescription = tr(activity, "Selected pet preview", "Предпросмотр питомца", "Aperçu du compagnon sélectionné")
		}
		val extra = available_extra_pets(this)
		val ids = (0..7).toList() + extra.map { it.id } + 16
		fun update_preview() {
			val choice = resolved_cat_choice(chosen_cat, palette == ScheduleTheme.SOFTPAW)
			val pet = extra.firstOrNull { it.id == choice }
			if (choice == 16) { preview.setImageResource(R.drawable.dino_preview); preview.setColorFilter(palette.primary); return }
			preview.clearColorFilter()
			val sprite = if (pet != null) pet.load(activity, "idle")
				else if (choice in 1..6) assets.open("pets/cat_${choice}_idle.png").use { BitmapFactory.decodeStream(it) }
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
		select(tr(this, "Pet", "Питомец", "Compagnon"), listOf(tr(this, "Theme default", "По умолчанию", "Par défaut")) + cat_names + extra.map { it.name } + "Dino", ids.indexOf(chosen_cat).coerceAtLeast(0), scroll_dialog = true) {
			chosen_cat = ids[it]; update_preview()
		}
		content.addView(preview, LinearLayout.LayoutParams(dp(76), dp(36)).apply { gravity = Gravity.CENTER_HORIZONTAL })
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
		widget_animation = toggle(tr(this, "Animate widget backgrounds (experimental)", "Анимация фона виджетов (экспериментально)", "Animer le fond des widgets (expérimental)"), org.example.rsreuwidget.settings.widget_animation_enabled(this))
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
		updates = toggle(tr(this, "Automatic update checks", "Автоматическая проверка обновлений", "Recherche automatique des mises à jour"), prefs.getBoolean("check_updates", false))
	}



	fun save() {
		val editor = prefs.edit()
		logo?.let { editor.putBoolean("show_logo", it.isChecked) }
		editor
			.putBoolean("show_electives", electives.isChecked).putBoolean("show_remote", remote.isChecked)
		if (cats_changed) editor.putBoolean("cats_enabled", cats.isChecked)
		editor.putBoolean("translate_subjects", translated_subjects.isChecked).putBoolean("sounds_enabled", sounds.isChecked)
			.putBoolean("widget_cards_enabled", widget_cards.isChecked).putBoolean("widget_class_stripe_enabled", widget_class_stripe.isChecked)
			.putBoolean("widget_animation_enabled", widget_animation.isChecked)
			.putBoolean("background_enabled", background.isChecked).putInt("cat_choice", chosen_cat).putInt("text_scale", size)
			.putInt("finished_policy", finished).putInt("launch_screen", launch).putInt("reminder_minutes", reminder)
			.putInt("makeup_reminder_minutes", if (makeup_reminders.isChecked) 1440 else 0).putBoolean("task_reminders", task_reminders.isChecked).putBoolean("notify_changes", changes.isChecked).putBoolean("check_updates", updates.isChecked).apply()
	}

	fun notifications_requested() = reminder > 0 || makeup_reminders.isChecked || task_reminders.isChecked || changes.isChecked
}
