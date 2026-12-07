package org.example.rsreuwidget.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.text.Editable
import android.text.TextWatcher
import android.text.InputType
import android.view.View
import android.widget.LinearLayout
import android.widget.Toast
import java.io.File
import java.util.UUID
import org.example.rsreuwidget.R
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.campus.CampusPage
import org.example.rsreuwidget.contacts.Contact
import org.example.rsreuwidget.contacts.ContactCategory
import org.example.rsreuwidget.contacts.contact_category
import org.example.rsreuwidget.contacts.contacts_url
import org.example.rsreuwidget.contacts.dial_number
import org.example.rsreuwidget.contacts.refresh_contacts
import org.example.rsreuwidget.contacts.read_personal_contacts
import org.example.rsreuwidget.contacts.save_personal_contacts
import org.example.rsreuwidget.contacts.personal_dial_number
import org.example.rsreuwidget.library.Material
import org.example.rsreuwidget.library.MaterialSubject
import org.example.rsreuwidget.library.MaterialKind
import org.example.rsreuwidget.library.material_category
import org.example.rsreuwidget.library.material_subject
import org.example.rsreuwidget.library.material_kind
import org.example.rsreuwidget.library.material_authors
import org.example.rsreuwidget.library.material_is_notes
import org.example.rsreuwidget.library.material_display_title
import org.example.rsreuwidget.library.material_source_url
import org.example.rsreuwidget.library.ordered_materials
import org.example.rsreuwidget.library.material_download_url
import org.example.rsreuwidget.library.download_material
import org.example.rsreuwidget.library.refresh_materials
import org.example.rsreuwidget.library.read_saved_materials
import org.example.rsreuwidget.library.remember_saved_material
import org.example.rsreuwidget.library.forget_saved_material
import org.example.rsreuwidget.settings.tr

private fun MainActivity.refresh_contact_list() {
	val state = campus.contacts
	if (state.loading) return
	state.loading = true
	state.attempted = true
	val context = applicationContext
	campus.executor.execute {
		val result = runCatching { refresh_contacts(context) }
		runOnUiThread {
			if (isDestroyed || isFinishing) return@runOnUiThread
			state.loading = false
			state.failed = result.isFailure
			state.error = result.exceptionOrNull()?.let { org.example.rsreuwidget.settings.load_error_code(it) }.orEmpty()
			state.retained = state.failed && state.entries.isNotEmpty()
			result.getOrNull()?.let { state.entries = it }
			if (campus.page == CampusPage.CONTACTS && !settings_open && terminal_screen == null) render_schedule()
		}
	}
}



private fun MainActivity.contact_key(contact: Contact): String = contact.personal_id?.let { "personal:$it" }
	?: listOf(contact.section, contact.name, contact.extension, contact.phone, contact.room).joinToString("|")



private fun MainActivity.update_personal_contacts(contacts: List<Contact>): Boolean {
	if (runCatching { save_personal_contacts(this, contacts) }.getOrDefault(false)) return true
	campus_message(tr(this, "Could not save contacts", "Не удалось сохранить контакты", "Impossible d’enregistrer les contacts"))
	return false
}



private fun MainActivity.edit_personal_contact(contacts: List<Contact>, contact: Contact?, on_saved: () -> Unit) {
	val (dialog, panel) = makeup_dialog(if (contact == null) tr(this, "Add contact", "Добавить контакт", "Ajouter un contact") else tr(this, "Edit contact", "Изменить контакт", "Modifier le contact"))
	val name = add_makeup_input(panel, tr(this, "Name", "Имя", "Nom"), contact?.name.orEmpty(), emptyList())
	val phone = add_makeup_input(panel, tr(this, "Phone", "Телефон", "Téléphone"), contact?.phone.orEmpty(), emptyList()).apply {
		inputType = InputType.TYPE_CLASS_PHONE
		typeface = display_font
	}
	val description = add_makeup_input(panel, tr(this, "Description (optional)", "Описание (необязательно)", "Description (facultative)"), contact?.section.orEmpty(), emptyList())
	panel.addView(command(tr(this, "Save", "Сохранить", "Enregistrer"), true) {
		val title = name.text.toString().trim()
		val number = phone.text.toString().trim()
		if (title.isBlank()) {
			name.error = tr(this, "Enter a name", "Введите имя", "Saisissez un nom")
			return@command
		}
		if (personal_dial_number(number) == null) {
			phone.error = tr(this, "Enter a valid phone number", "Введите корректный номер телефона", "Saisissez un numéro valide")
			return@command
		}
		val item = Contact(title, description.text.toString().trim(), "", number, "", contact?.personal_id ?: UUID.randomUUID().toString())
		val updated = if (contact == null) contacts + item else contacts.map { if (it.personal_id == contact.personal_id) item else it }
		if (update_personal_contacts(updated)) {
			dialog.dismiss()
			on_saved()
		}
	})
	show_makeup_dialog(dialog, panel)
}



private fun MainActivity.contact_category_label(category: ContactCategory): String = when (category) {
	ContactCategory.PERSONAL -> tr(this, "Personal contacts", "Личные контакты", "Contacts personnels")
	ContactCategory.DEANERIES -> tr(this, "Dean’s offices", "Деканаты", "Décanats")
	ContactCategory.RECTORATE -> tr(this, "Rectorate", "Ректорат", "Rectorat")
	ContactCategory.DEPARTMENTS -> tr(this, "Departments", "Кафедры", "Départements")
	ContactCategory.STUDENT_SUPPORT -> tr(this, "Student support and unions", "Студенческие и профсоюзные организации", "Associations et syndicats")
	ContactCategory.LIBRARY -> tr(this, "Library", "Библиотека", "Bibliothèque")
	ContactCategory.DORMITORIES -> tr(this, "Dormitories", "Общежития", "Résidences universitaires")
	ContactCategory.ADMISSIONS -> tr(this, "Admissions", "Приёмная комиссия", "Admissions")
	ContactCategory.EDUCATION -> tr(this, "Academic services", "Учебные службы", "Services pédagogiques")
	ContactCategory.MILITARY -> tr(this, "Military training centre", "Военный учебный центр", "Centre de formation militaire")
	ContactCategory.COLLEGE -> tr(this, "College", "Колледж", "Collège")
	ContactCategory.FINANCE -> tr(this, "Finance and accounting", "Финансы и бухгалтерия", "Finances et comptabilité")
	ContactCategory.PERSONNEL -> tr(this, "Personnel services", "Отдел кадров", "Ressources humaines")
	ContactCategory.SECURITY -> tr(this, "Security", "Охрана и безопасность", "Sécurité")
	ContactCategory.ADMINISTRATION -> tr(this, "Administration and services", "Управления, центры и отделы", "Administration et services")
	ContactCategory.OTHER -> tr(this, "Other contacts", "Прочие контакты", "Autres contacts")
}



internal fun MainActivity.render_contacts() {
	val state = campus.contacts
	if (!state.attempted) refresh_contact_list()
	val prefs = getSharedPreferences("campus", Context.MODE_PRIVATE)
	val favorites = prefs.getStringSet("contact_favorites", emptySet()).orEmpty().toMutableSet()
	val personal_result = runCatching { read_personal_contacts(this) }
	val personal = personal_result.getOrDefault(emptyList())
	if (personal_result.isFailure) content.addView(text(tr(this, "Could not read personal contacts", "Не удалось прочитать личные контакты", "Impossible de lire les contacts personnels"), 13f, muted))
	if (state.loading) content.addView(text(tr(this, "Loading directory…", "Загрузка справочника…", "Chargement de l’annuaire…"), 12f, muted))
	if (state.failed) campus_error(state.error, state.retained)
	val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	fun show_results() {
		results.removeAllViews()
		val query = state.query.trim()
		val matches = (if (state.filter == 2) personal else state.entries).filter { contact ->
			val visible = when (state.filter) {
				1 -> contact_key(contact) in favorites
				2 -> contact.personal_id != null
				else -> true
			}
			visible && listOf(contact.name, contact.section, contact.extension, contact.phone, contact.room, contact_category_label(contact_category(contact))).any { it.contains(query, true) }
		}.sortedByDescending { contact_key(it) in favorites }
		if (matches.isEmpty() && !state.loading) results.addView(text(tr(this, "No contacts found", "Контакты не найдены", "Aucun contact trouvé"), 13f, muted))
		val groups = matches.groupBy(::contact_category)
		for ((group_index, category) in ContactCategory.values().filter { it in groups }.withIndex()) {
			val contacts = groups.getValue(category)
			if (group_index > 0) campus_rule(results, section = true)
			val fixed_expanded = query.isNotEmpty() || state.filter != 0
			val expanded = fixed_expanded || category in campus.expanded_contact_categories
			val heading = "${contact_category_label(category)} (${contacts.size})"
			if (fixed_expanded) {
				results.addView(text(heading, 13f).apply { gravity = android.view.Gravity.CENTER })
			} else {
				results.addView(command("$heading ${collapse_marker(this, expanded)}") {
					if (!campus.expanded_contact_categories.add(category)) campus.expanded_contact_categories.remove(category)
					show_results()
				})
			}
			if (!expanded) continue
			for ((index, contact) in contacts.withIndex()) {
				if (index > 0) campus_rule(results)
				val contact_heading = row().apply { isBaselineAligned = false; gravity = android.view.Gravity.CENTER_VERTICAL }
				contact_heading.addView(text(contact.name, 16f).apply { setPadding(0, 0, dp(6), 0) }, LinearLayout.LayoutParams(0, -2, 1f))
				if (contact.personal_id != null) {

					contact_heading.addView(subject_icon(org.example.rsreuwidget.R.drawable.makeup_delete, tr(this, "Delete", "Удалить", "Supprimer")) {
						confirm_makeup_delete(tr(this, "Delete contact?", "Удалить контакт?", "Supprimer le contact ?")) {
							if (update_personal_contacts(personal.filterNot { it.personal_id == contact.personal_id })) {
								favorites.remove(contact_key(contact))
								prefs.edit().putStringSet("contact_favorites", favorites.toSet()).apply()
								render_schedule()
							}
						}
					})

				}
				results.addView(contact_heading)
				if (contact.section.isNotBlank()) results.addView(text(contact.section, 12f, muted))
				if (contact.room.isNotBlank()) results.addView(text("${tr(this, "Room", "Кабинет", "Salle")}: ${contact.room}", 13f))
				if (contact.extension.isNotBlank()) results.addView(text("${tr(this, "Extension", "Внутренний", "Poste")}: ${contact.extension}", 13f))
				if (contact.phone.isNotBlank()) results.addView(text(contact.phone, 14f))
				val number = if (contact.personal_id != null) personal_dial_number(contact.phone) else dial_number(contact.phone)
				val copy = number ?: contact.phone.ifBlank { contact.extension }
				val key = contact_key(contact)
				val toggle_star = {
					if (!favorites.add(key)) favorites.remove(key)
					prefs.edit().putStringSet("contact_favorites", favorites.toSet()).apply()
					show_results()
				}
				val more = mutableListOf<Pair<String, () -> Unit>>()
				if (contact.personal_id != null) {
					more.add(tr(this, "Edit", "Изменить", "Modifier") to { edit_personal_contact(personal, contact) { render_schedule() } })

				} else {
					contact_heading.addView(favorite_icon(key in favorites, toggle_star))
				}
				if (number != null) more.add(tr(this, "Call", "Позвонить", "Appeler") to { campus_open(Uri.fromParts("tel", number, null), Intent.ACTION_DIAL); Unit })
				if (copy.isNotBlank()) more.add(tr(this, "Copy", "Копировать", "Copier") to {
					(getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(contact.name, copy))
				})
				if (more.isNotEmpty()) contact_heading.addView(overflow_action(more, if (contact.personal_id != null) (key in favorites) to toggle_star else null))

			}
		}
	}
	campus_search(state.query) { state.query = it; show_results() }
	content.addView(choice_row(listOf(tr(this, "All", "Все", "Tous"), tr(this, "Favorites", "Избранное", "Favoris"), tr(this, "Personal", "Мои", "Perso")), state.filter) {
		state.filter = it
		show_results()
	}, LinearLayout.LayoutParams(-1, -2))
	section_gap(8)
	content.addView(results)
	show_results()
	section_gap(8)
	rule()
	val actions = row()
	cell(actions, page_action_icon(PageAction.REFRESH, tr(this, "Refresh", "Обновить", "Actualiser")) {
		refresh_contact_list()
		render_schedule()
	})
	cell(actions, page_action_icon(PageAction.SOURCE, tr(this, "Source", "Источник", "Source")) { campus_open(Uri.parse(contacts_url)) })
	if (personal_result.isSuccess) {
		cell(actions, page_add_action(tr(this, "+ Contact", "+ Контакт", "+ Contact"),
			tr(this, "Add contact", "Добавить контакт", "Ajouter un contact")) {
			edit_personal_contact(personal, null) {
				state.query = ""
				state.filter = 2
				render_schedule()
			}
		}, if (pixel_icons_enabled()) 1f else 1.15f)
	}
	content.addView(actions)
}



