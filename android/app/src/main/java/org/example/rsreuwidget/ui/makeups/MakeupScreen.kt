package org.example.rsreuwidget.ui

import android.graphics.Typeface
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.schedule.MakeupPattern
import org.example.rsreuwidget.schedule.MakeupSlot
import org.example.rsreuwidget.schedule.MakeupSubject
import org.example.rsreuwidget.schedule.read_makeups
import org.example.rsreuwidget.schedule.save_makeups
import org.example.rsreuwidget.widgets.render_widgets
import org.example.rsreuwidget.workers.request_reminder_check
import org.example.rsreuwidget.workers.configure_reminders
import org.example.rsreuwidget.settings.interface_locale
import org.example.rsreuwidget.settings.display_subject
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.ScheduleTheme
import java.time.DayOfWeek
import java.time.format.TextStyle

internal fun MainActivity.makeup_weekday(day: DayOfWeek): String = day.getDisplayName(TextStyle.FULL, interface_locale(this))
	.replaceFirstChar { it.titlecase(interface_locale(this)) }



internal val makeup_pattern_order = listOf(
	MakeupPattern.ONCE, MakeupPattern.ALTERNATING, MakeupPattern.WEEKLY,
	MakeupPattern.NUMERATOR, MakeupPattern.DENOMINATOR
)



internal fun MainActivity.makeup_pattern_label(pattern: MakeupPattern): String = when (pattern) {
	MakeupPattern.ONCE -> tr(this, "Specific date", "Конкретная дата", "Date précise")
	MakeupPattern.ALTERNATING -> tr(this, "Numerator/denominator", "Числитель/знаменатель", "Numérateur/dénominateur")
	MakeupPattern.WEEKLY -> tr(this, "Every week", "Каждую неделю", "Chaque semaine")
	MakeupPattern.NUMERATOR -> tr(this, "Numerator", "Числитель", "Semaine numérateur")
	MakeupPattern.DENOMINATOR -> tr(this, "Denominator", "Знаменатель", "Semaine dénominateur")
}



private fun MainActivity.slot_label(slot: MakeupSlot): String {
	if (slot.pattern == MakeupPattern.ALTERNATING) {
		val pair = tr(this, "Class", "Пара", "Cours")
		return "${makeup_pattern_label(MakeupPattern.NUMERATOR)} / ${makeup_weekday(slot.weekday!!)} / $pair ${slot.number}\n" +
			"${makeup_pattern_label(MakeupPattern.DENOMINATOR)} / ${makeup_weekday(slot.denominator_weekday!!)} / $pair ${slot.denominator_number}"
	}
	val when_label = if (slot.pattern == MakeupPattern.ONCE) {
		slot.date.toString() + " / " + makeup_weekday(slot.date!!.dayOfWeek)
	} else {
		makeup_pattern_label(slot.pattern) + " / " + makeup_weekday(slot.weekday!!)
	}
	return "$when_label / ${tr(this, "Class", "Пара", "Cours")} ${slot.number}"
}



internal fun MainActivity.update_makeups(subjects: List<MakeupSubject>): Boolean {
	val saved = runCatching { save_makeups(this, subjects) }.getOrDefault(false)
	if (saved) {
		configure_reminders(this)
		request_reminder_check(this)
		render_widgets(this)
		render_schedule()
	} else Toast.makeText(this,
		tr(this, "Could not save make-up schedule", "Не удалось сохранить отработки", "Impossible d’enregistrer les rattrapages"), Toast.LENGTH_LONG).show()
	return saved
}



internal fun MainActivity.confirm_makeup_delete(label: String, action: () -> Unit) {
	val (dialog, panel) = makeup_dialog(label)
	panel.addView(command(tr(this, "Cancel", "Отмена", "Annuler")) { dialog.dismiss() })
	panel.addView(command(tr(this, "Delete", "Удалить", "Supprimer")) {
		dialog.dismiss()
		action()
	})
	show_makeup_dialog(dialog, panel)
}



internal fun MainActivity.render_makeups() {
	val subjects = runCatching { read_makeups(this) }.getOrElse {
		content.addView(text(tr(this, "Could not read the saved make-up schedule.", "Не удалось прочитать сохранённые отработки.", "Impossible de lire les rattrapages enregistrés."), 14f, muted))
		return
	}
	content.addView(command(tr(this, "+ Add subject", "+ Добавить предмет", "+ Ajouter une matière")) {
		edit_makeup_slot(subjects, null, null)
	}, LinearLayout.LayoutParams(-1, dp(44)))
	section_gap(12)
	if (subjects.isEmpty()) content.addView(text(tr(this,
		"Add a subject and the times given by your teacher.", "Добавьте предмет и время отработок, которое вам назначили.", "Ajoutez une matière et les horaires donnés par votre enseignant."), 14f, muted))
	for (subject in subjects) {
		val arrow = collapse_marker(this, !subject.collapsed)
		val heading = row()
		val title = browse_field("${display_subject(this, subject.title)} (${subject.slots.size})  $arrow") {
			update_makeups(subjects.map { if (it.id == subject.id) it.copy(collapsed = !it.collapsed) else it })
		}.apply { setTypeface(display_font, Typeface.NORMAL) }
		heading.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
		heading.addView(subject_icon(org.example.rsreuwidget.R.drawable.makeup_edit,
			tr(this, "Rename subject", "Переименовать предмет", "Renommer la matière")) { rename_makeup_subject(subjects, subject) })
		heading.addView(subject_icon(org.example.rsreuwidget.R.drawable.makeup_delete,
			tr(this, "Delete subject", "Удалить предмет", "Supprimer la matière")) {
			confirm_makeup_delete(tr(this, "Delete ${display_subject(this, subject.title)} and all its sessions?", "Удалить ${display_subject(this, subject.title)} и все отработки по нему?", "Supprimer ${display_subject(this, subject.title)} et tous ses rattrapages ?")) {
				update_makeups(subjects.filterNot { it.id == subject.id })
			}
		})
		content.addView(heading, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
		if (subject.collapsed) continue
		for ((slot_index, slot) in subject.slots.withIndex()) {
			val last_slot = slot_index == subject.slots.lastIndex
			val actions = row()
			if (last_slot) {
				content.addView(text(slot_label(slot), 14f))
				if (slot.teacher.isNotBlank()) content.addView(text(slot.teacher, 13f, muted))
				if (slot.room.isNotBlank()) content.addView(text("${tr(this, "Room", "Аудитория", "Salle")}: ${slot.room}", 13f, muted))
				cell(actions, command(tr(this, "+ Add session", "+ Добавить отработку", "+ Ajouter un rattrapage")) {
					edit_makeup_slot(subjects, subject, null)
				}.apply { gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL })
			} else cell(actions, text(slot_label(slot), 14f))
			actions.addView(subject_icon(org.example.rsreuwidget.R.drawable.makeup_edit, tr(this, "Edit", "Изменить", "Modifier")) { edit_makeup_slot(subjects, subject, slot) })
			actions.addView(subject_icon(org.example.rsreuwidget.R.drawable.makeup_delete, tr(this, "Delete", "Удалить", "Supprimer")) {
				confirm_makeup_delete(tr(this, "Delete this session?", "Удалить эту отработку?", "Supprimer ce rattrapage ?")) {
					update_makeups(subjects.map { if (it.id == subject.id) it.copy(slots = it.slots.filterNot { entry -> entry.id == slot.id }) else it })
				}
			})
			content.addView(actions)
			if (!last_slot) {
				if (slot.teacher.isNotBlank()) content.addView(text(slot.teacher, 13f, muted))
				if (slot.room.isNotBlank()) content.addView(text("${tr(this, "Room", "Аудитория", "Salle")}: ${slot.room}", 13f, muted))
				rule(4)
			}
		}
		if (subject.slots.isEmpty()) content.addView(command(tr(this, "+ Add session", "+ Добавить отработку", "+ Ajouter un rattrapage")) {
			edit_makeup_slot(subjects, subject, null)
		}.apply { gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL })
		rule()
	}
	if (palette != ScheduleTheme.RSREU) theme_footer()
}



internal fun MainActivity.subject_icon(resource: Int, label: String, action: () -> Unit): ImageView = ImageView(this).apply {
	setImageResource(resource)
	setColorFilter(muted)
	contentDescription = label
	val compact = fonts.saved() == 2
	val size = dp(44)
	val pad = dp(if (compact) 14 else 13)
	setPadding(pad, pad, pad, pad)
	scaleType = ImageView.ScaleType.FIT_CENTER
	layoutParams = LinearLayout.LayoutParams(size, size).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
	defaultFocusHighlightEnabled = false
	isFocusable = true
	setOnClickListener { action() }
}



internal fun MainActivity.close_icon(action: () -> Unit) =
	subject_icon(R.drawable.makeup_delete, tr(this, "Close", "Закрыть", "Fermer"), action)



internal fun MainActivity.overflow_action(actions: List<Pair<String, () -> Unit>>, favorite: Pair<Boolean, () -> Unit>? = null): ImageView =
	subject_icon(R.drawable.action_overflow, tr(this, "More actions", "Другие действия", "Autres actions")) {
		val (dialog, panel) = makeup_dialog(tr(this, "More actions", "Другие действия", "Autres actions"))
		for ((label, action) in actions) panel.addView(command(label) { dialog.dismiss(); action() }.apply {
			gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
		})
		favorite?.let { (selected, toggle) ->
			val item = command(tr(this, "Favorites", "Избранное", "Favoris")) { dialog.dismiss(); toggle() }
			val star = getDrawable(if (selected) R.drawable.favorite_small_filled else R.drawable.favorite_small)?.mutate()
			star?.setTint(palette.primary)
			star?.setBounds(0, 0, dp(20), dp(20))
			item.setCompoundDrawablesRelative(null, null, star, null)
			item.gravity = android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL
			item.isSelected = selected
			panel.addView(item)
		}
		show_makeup_dialog(dialog, panel)
	}



internal fun MainActivity.favorite_icon(selected: Boolean, action: () -> Unit): ImageView =
	subject_icon(if (selected) R.drawable.favorite_small_filled else R.drawable.favorite_small,
		if (selected) tr(this, "Remove favorite", "Убрать из избранного", "Retirer des favoris")
		else tr(this, "Add favorite", "В избранное", "Ajouter aux favoris"), action)
