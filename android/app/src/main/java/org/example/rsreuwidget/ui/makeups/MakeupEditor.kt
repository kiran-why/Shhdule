package org.example.rsreuwidget.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.InputType
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.schedule.MakeupPattern
import org.example.rsreuwidget.schedule.MakeupSlot
import org.example.rsreuwidget.schedule.MakeupSubject
import org.example.rsreuwidget.schedule.today
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.settings.preferences
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID

internal fun MainActivity.makeup_dialog(title: String, full_screen: Boolean = false): Pair<Dialog, LinearLayout> {
	val dialog = Dialog(this)
	dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
	val panel = LinearLayout(this).apply {
		orientation = LinearLayout.VERTICAL
		setPadding(dp(12), dp(6), dp(12), dp(12))
		isFocusableInTouchMode = true
	}
	val heading = row()
	heading.addView(text(title, 16f), LinearLayout.LayoutParams(0, -2, 1f))
	heading.addView(close_icon { dialog.dismiss() }, LinearLayout.LayoutParams(dp(44), dp(44)))
	panel.addView(heading)
	val scroller = ScrollView(this).apply {
		if (full_screen) {
			setBackgroundColor(palette.background)
			isVerticalScrollBarEnabled = false
		} else {
			background = dropdown_window_background()
			foreground = dropdown_window_background(android.graphics.Color.TRANSPARENT)
		}
		addView(panel)
	}
	dialog.setContentView(scroller)
	dialog.window?.apply {
		setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
		addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
		setDimAmount(0.55f)
		setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
	}
	return dialog to panel
}



internal fun MainActivity.show_makeup_dialog(dialog: Dialog, panel: LinearLayout, full_screen: Boolean = false) {
	panel.requestFocus()
	dialog.show()
	dialog.window?.setLayout(if (full_screen) -1 else minOf(resources.displayMetrics.widthPixels - dp(32), dp(480)), if (full_screen) -1 else -2)
}



internal fun MainActivity.add_makeup_input(panel: LinearLayout, label: String, value: String, candidates: List<String>): android.widget.AutoCompleteTextView {
	panel.addView(settings_label(label))
	return makeup_input(value, candidates).apply {
		setPadding(dp(10), dp(6), dp(10), dp(6))
		minHeight = dp(44)
		panel.addView(this, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
	}
}



internal fun MainActivity.rename_makeup_subject(subjects: List<MakeupSubject>, subject: MakeupSubject) {
	val (dialog, panel) = makeup_dialog(tr(this, "Rename subject", "Переименовать предмет", "Renommer la matière"))
	val title = add_makeup_input(panel, tr(this, "Subject", "Предмет", "Matière"), subject.title, makeup_suggestions(subjects).subjects)
	panel.addView(command(tr(this, "Save", "Сохранить", "Enregistrer")) {
		val name = title.text.toString().trim()
		if (name.isBlank()) {
			title.error = tr(this, "Enter a subject", "Введите предмет", "Saisissez une matière")
			return@command
		}
		if (update_makeups(subjects.map { if (it.id == subject.id) it.copy(title = name) else it })) dialog.dismiss()
	})
	show_makeup_dialog(dialog, panel)
}



internal fun MainActivity.edit_makeup_slot(subjects: List<MakeupSubject>, subject: MakeupSubject?, slot: MakeupSlot?) {
	val (dialog, panel) = makeup_dialog(when {
		subject == null -> tr(this, "Add subject", "Добавить предмет", "Ajouter une matière")
		slot == null -> tr(this, "Add session", "Добавить отработку", "Ajouter un rattrapage")
		else -> tr(this, "Edit session", "Изменить отработку", "Modifier le rattrapage")
	})
	val suggestions = makeup_suggestions(subjects)
	val title = if (subject == null) add_makeup_input(panel, tr(this, "Subject", "Предмет", "Matière"), "", suggestions.subjects) else null
	if (subject != null) panel.addView(text(subject.title, 15f))
	val previous = slot ?: subject?.slots?.lastOrNull()
	val teacher = add_makeup_input(panel, tr(this, "Teacher", "Преподаватель", "Enseignant"), previous?.teacher.orEmpty(), suggestions.teachers)
	val room = add_makeup_input(panel, tr(this, "Room", "Аудитория", "Salle"), previous?.room.orEmpty(), suggestions.rooms)
	var pattern = slot?.pattern ?: MakeupPattern.ONCE
	var date = slot?.date ?: today()
	var weekday = slot?.weekday ?: today().dayOfWeek
	var denominator_weekday = slot?.denominator_weekday ?: weekday
	val alternating = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	val numerator_label = settings_label(tr(this, "Day of week", "День недели", "Jour de la semaine"))
	val exact = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	val recurring = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	fun update_pattern() {
		exact.visibility = if (pattern == MakeupPattern.ONCE) View.VISIBLE else View.GONE
		recurring.visibility = if (pattern == MakeupPattern.ONCE) View.GONE else View.VISIBLE
		alternating.visibility = if (pattern == MakeupPattern.ALTERNATING) View.VISIBLE else View.GONE
		numerator_label.text = if (pattern == MakeupPattern.ALTERNATING) tr(this, "Numerator day", "День числителя", "Jour du numérateur") else tr(this, "Day of week", "День недели", "Jour de la semaine")
	}
	panel.addView(settings_label(tr(this, "Repeat", "Повторение", "Répétition")))
	panel.addView(dropdown(makeup_pattern_order.map { makeup_pattern_label(it) }, makeup_pattern_order.indexOf(pattern)) {
		pattern = makeup_pattern_order[it]
		update_pattern()
	}, LinearLayout.LayoutParams(-1, dp(44)).apply { bottomMargin = dp(8) })
	exact.addView(settings_label(tr(this, "Date", "Дата", "Date")))
	lateinit var date_field: android.widget.TextView
	date_field = browse_field("$date  ${collapse_marker(this, false)}") {
		choose_themed_date(date) { chosen_date ->
			date = chosen_date
			date_field.text = action_label("$date  ${collapse_marker(this, false)}")
		}
	}
	exact.addView(date_field)
	recurring.addView(numerator_label)
	recurring.addView(dropdown(DayOfWeek.values().map { makeup_weekday(it) }, weekday.value - 1) {
		weekday = DayOfWeek.of(it + 1)
	}, LinearLayout.LayoutParams(-1, dp(44)).apply { bottomMargin = dp(8) })
	panel.addView(exact)
	panel.addView(recurring)
	val number = add_makeup_input(panel, tr(this, "Class number", "Номер пары", "Numéro du cours"), slot?.number?.toString().orEmpty(), suggestions.numbers).apply {
		inputType = InputType.TYPE_CLASS_NUMBER
	}
	alternating.addView(settings_label(tr(this, "Denominator day", "День знаменателя", "Jour du dénominateur")))
	alternating.addView(dropdown(DayOfWeek.values().map { makeup_weekday(it) }, denominator_weekday.value - 1) {
		denominator_weekday = DayOfWeek.of(it + 1)
	}, LinearLayout.LayoutParams(-1, dp(44)).apply { bottomMargin = dp(8) })
	val denominator_number = add_makeup_input(alternating, tr(this, "Class number", "Номер пары", "Numéro du cours"),
		slot?.denominator_number?.toString().orEmpty(), suggestions.numbers).apply {
		inputType = InputType.TYPE_CLASS_NUMBER
		hint = tr(this@edit_makeup_slot, "Same if empty", "Та же, если пусто", "Identique si vide")
		setHintTextColor(muted)
	}
	panel.addView(alternating)
	update_pattern()
	panel.addView(command(tr(this, "Save", "Сохранить", "Enregistrer")) {
		val name = title?.text?.toString()?.trim() ?: subject?.title.orEmpty()
		if (name.isBlank()) {
			title?.error = tr(this, "Enter a subject", "Введите предмет", "Saisissez une matière")
			return@command
		}
		val class_number = number.text.toString().toIntOrNull()
		if (class_number == null || class_number !in 1..99) {
			number.error = tr(this, "Enter a class number (1–99)", "Введите номер пары (1–99)", "Saisissez un numéro de cours (1–99)")
			return@command
		}
		val second_number = if (pattern == MakeupPattern.ALTERNATING) {
			val value = denominator_number.text.toString().trim()
			val parsed = if (value.isEmpty()) class_number else value.toIntOrNull()
			if (parsed == null || parsed !in 1..99) {
				denominator_number.error = tr(this, "Enter a class number (1–99)", "Введите номер пары (1–99)", "Saisissez un numéro de cours (1–99)")
				return@command
			}
			parsed
		} else null
		val entry = MakeupSlot(slot?.id ?: UUID.randomUUID().toString(), teacher.text.toString().trim(),
			room.text.toString().trim(), class_number, pattern,
			if (pattern == MakeupPattern.ONCE) date else null,
			if (pattern == MakeupPattern.ONCE) null else weekday,
			if (pattern == MakeupPattern.ALTERNATING) denominator_weekday else null, second_number)
		val updated = if (subject == null) subjects + MakeupSubject(UUID.randomUUID().toString(), name, listOf(entry))
			else subjects.map {
				if (it.id != subject.id) it else it.copy(slots = if (slot == null) it.slots + entry else it.slots.map { old -> if (old.id == slot.id) entry else old })
			}
		if (update_makeups(updated)) {
			dialog.dismiss()
			if (preferences(this).getInt("makeup_reminder_minutes", 0) > 0 && Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
				requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 202)
		}
	})
	show_makeup_dialog(dialog, panel)
}
