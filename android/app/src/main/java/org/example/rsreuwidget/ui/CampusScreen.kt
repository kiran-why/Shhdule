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

private const val material_export_request = 230
private const val material_import_request = 231



internal fun MainActivity.campus_label(page: CampusPage): String = when (page) {
	CampusPage.CONTACTS -> tr(this, "Contacts", "Контакты", "Contacts")
	CampusPage.LIBRARY -> tr(this, "Library", "Библиотека", "Bibliothèque")
	CampusPage.ATTESTATION -> tr(this, "Journal", "Журнал", "Journal")
	CampusPage.QA -> "Q/A"
	CampusPage.MAP -> tr(this, "Campus map", "Карта университета", "Plan du campus")
	CampusPage.GAMES -> tr(this, "Time killers", "Таймкиллеры", "Passe-temps")
}



internal fun MainActivity.open_campus(page: CampusPage) {
	if (!org.example.rsreuwidget.campus.campus_page_enabled(this, page)) return
	settings_open = false
	makeups_open = false
	tasks_open = false
	browse_mode = null
	campus.page = page
	render_schedule()
	scroll.post { if (campus.page == page && !settings_open) scroll.scrollTo(0, 0) }
}



internal fun MainActivity.render_campus(page: CampusPage) {
	when (page) {
		CampusPage.CONTACTS -> render_contacts()
		CampusPage.LIBRARY -> render_library()
		CampusPage.ATTESTATION -> render_journal()
		CampusPage.QA -> render_qa()
		CampusPage.MAP -> render_campus_directory()
		CampusPage.GAMES -> render_games()
	}
}



private fun MainActivity.campus_message(message: String) {
	Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}



private fun MainActivity.campus_open(uri: Uri, action: String = Intent.ACTION_VIEW) {
	try {
		startActivity(Intent(action, uri).apply {
			if (uri.scheme == "content") {
				setDataAndType(uri, "application/pdf")
				addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
			}
		})
	} catch (_: android.content.ActivityNotFoundException) {
		campus_message(tr(this, "No compatible app", "Нет подходящего приложения", "Aucune application compatible"))
	}
}



private fun MainActivity.campus_search(value: String, debounce: Boolean = false, on_input: (String) -> Unit = {}, on_change: (String) -> Unit) {
	val input = settings_input(value).apply {
		hint = tr(this@campus_search, "Search…", "Поиск…", "Rechercher…")
		setHintTextColor(muted)
		addTextChangedListener(object : TextWatcher {
			override fun beforeTextChanged(value: CharSequence?, start: Int, count: Int, after: Int) = Unit
			private var pending: Runnable? = null
			override fun onTextChanged(value: CharSequence?, start: Int, before: Int, count: Int) {
				val query = value?.toString().orEmpty()
				on_input(query)
				pending?.let { removeCallbacks(it) }
				if (!debounce) on_change(query) else {
					val update = Runnable { if (isAttachedToWindow) on_change(query) }
					pending = update
					postDelayed(update, 220L)
				}
			}
			override fun afterTextChanged(value: Editable?) = Unit
		})
	}
	content.addView(input, LinearLayout.LayoutParams(-1, dp(44)))
	section_gap(8)
}



private fun MainActivity.campus_rule(parent: LinearLayout, section: Boolean = false) {
	parent.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply {
		if (!section) setMargins(0, dp(6), 0, dp(6))
	})
}



private fun MainActivity.campus_error() {
	content.addView(text(tr(this, "Could not refresh. Saved data may be outdated. Check your internet connection and try disabling VPN.", "Не удалось обновить. Сохранённые данные могут устареть. Проверьте интернет-соединение и попробуйте отключить VPN.", "Actualisation impossible. Les données enregistrées peuvent être anciennes. Vérifiez votre connexion Internet et essayez de désactiver le VPN."), 12f, muted))
}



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



private fun MainActivity.render_contacts() {
	val state = campus.contacts
	if (!state.attempted) refresh_contact_list()
	val prefs = getSharedPreferences("campus", Context.MODE_PRIVATE)
	val favorites = prefs.getStringSet("contact_favorites", emptySet()).orEmpty().toMutableSet()
	val personal_result = runCatching { read_personal_contacts(this) }
	val personal = personal_result.getOrDefault(emptyList())
	if (personal_result.isFailure) content.addView(text(tr(this, "Could not read personal contacts", "Не удалось прочитать личные контакты", "Impossible de lire les contacts personnels"), 13f, muted))
	if (state.loading) content.addView(text(tr(this, "Loading directory…", "Загрузка справочника…", "Chargement de l’annuaire…"), 12f, muted))
	if (state.failed) campus_error()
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
				results.addView(command("$heading ${if (expanded) "▴" else "▾"}", plain = true) {
					if (!campus.expanded_contact_categories.add(category)) campus.expanded_contact_categories.remove(category)
					show_results()
				})
			}
			if (!expanded) continue
			for ((index, contact) in contacts.withIndex()) {
				if (index > 0) campus_rule(results)
				val contact_heading = row().apply { isBaselineAligned = false }
				contact_heading.addView(text(contact.name, 16f), LinearLayout.LayoutParams(0, -2, 1f))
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
	cell(actions, command(tr(this, "Refresh", "Обновить", "Actualiser")) {
		refresh_contact_list()
		render_schedule()
	})
	cell(actions, command(tr(this, "Source", "Источник", "Source")) { campus_open(Uri.parse(contacts_url)) })
	if (personal_result.isSuccess) {
		cell(actions, command(tr(this, "+ Contact", "+ Контакт", "+ Contact")) {
			edit_personal_contact(personal, null) {
				state.query = ""
				state.filter = 2
				render_schedule()
			}
		}.apply { contentDescription = tr(this@render_contacts, "Add contact", "Добавить контакт", "Ajouter un contact") }, 1.15f)
	}
	content.addView(actions)
}



private fun MainActivity.refresh_library_list() {
	val state = campus.library
	if (state.loading) return
	state.loading = true
	state.attempted = true
	val context = applicationContext
	campus.executor.execute {
		val result = runCatching { refresh_materials(context) }
		runOnUiThread {
			if (isDestroyed || isFinishing) return@runOnUiThread
			state.loading = false
			state.failed = result.getOrNull()?.second ?: true
			result.getOrNull()?.let { state.entries = it.first }
			if (campus.page == CampusPage.LIBRARY && !settings_open && terminal_screen == null) render_schedule()
		}
	}
}



private fun MainActivity.library_subject_label(subject: MaterialSubject): String = when (subject) {
	MaterialSubject.MATHEMATICS -> tr(this, "Mathematics", "Математика", "Mathématiques")
	MaterialSubject.PHYSICS -> tr(this, "Physics", "Физика", "Physique")
	MaterialSubject.INFORMATICS -> tr(this, "Informatics", "Информатика", "Informatique")
	MaterialSubject.PROGRAMMING -> tr(this, "Programming", "Программирование", "Programmation")
	MaterialSubject.APPLIED_MATHEMATICS -> tr(this, "Computational and applied mathematics", "Вычислительная и прикладная математика", "Mathématiques appliquées et numériques")
	MaterialSubject.AUTOMATED_CONTROL -> tr(this, "Automation and control", "Автоматика и управление", "Automatique et commande")
	MaterialSubject.CONTROL_ENGINEERING -> tr(this, "Control and automation (AITU)", "Автоматика и управление (АИТУ)", "Automatique et commande (AITU)")
	MaterialSubject.RADIO_CIRCUITS -> tr(this, "Radio circuits and signals", "Радиотехнические цепи и сигналы", "Circuits et signaux radio")
	MaterialSubject.RADIO_BASICS -> tr(this, "Radio engineering fundamentals", "Основы радиотехники", "Bases de la radioélectronique")
	MaterialSubject.COMPLEX_SIGNALS -> tr(this, "Complex signals in SPR", "Сложные сигналы в СПР", "Signaux complexes en SPR")
	MaterialSubject.DIGITAL_SIGNAL_PROCESSORS -> tr(this, "Digital signal processors", "Цифровые сигнальные процессоры", "Processeurs de signal numérique")
	MaterialSubject.DIGITAL_CIRCUITS -> tr(this, "Digital circuits and signals", "Цифровые цепи и сигналы", "Circuits et signaux numériques")
	MaterialSubject.DIGITAL_SIGNAL_PROCESSING -> tr(this, "Digital signal processing", "Цифровая обработка сигналов", "Traitement numérique du signal")
	MaterialSubject.ELECTRICAL_COMMUNICATION -> tr(this, "Communication theory", "Теория электрической связи", "Théorie des communications")
	MaterialSubject.RADIO -> tr(this, "Telecommunications and radio engineering", "Телекоммуникации и радиотехника", "Télécommunications et radioélectronique")
	MaterialSubject.CHEMISTRY -> tr(this, "Chemistry", "Химия", "Chimie")
	MaterialSubject.HISTORY -> tr(this, "History", "История", "Histoire")
	MaterialSubject.PHILOSOPHY -> tr(this, "Philosophy", "Философия", "Philosophie")
	MaterialSubject.LAW -> tr(this, "Law", "Право", "Droit")
	MaterialSubject.HUMANITIES -> tr(this, "Humanities", "Гуманитарные дисциплины", "Sciences humaines")
	MaterialSubject.FOREIGN_LANGUAGE -> tr(this, "Foreign language", "Иностранный язык", "Langue étrangère")
	MaterialSubject.COMPUTER_ENGINEERING -> tr(this, "Computer engineering", "Вычислительная техника", "Génie informatique")
	MaterialSubject.INFORMATION_SECURITY -> tr(this, "Information security", "Информационная безопасность", "Sécurité informatique")
	MaterialSubject.OTHER -> tr(this, "Other subjects", "Другие дисциплины", "Autres disciplines")
}



private fun MainActivity.library_kind_label(kind: MaterialKind): String = when (kind) {
	MaterialKind.LECTURES -> tr(this, "Lectures and notes", "Лекции и конспекты", "Cours et notes")
	MaterialKind.CALCULATIONS -> tr(this, "Standard calculations and projects", "Типовые расчёты", "Calculs types et projets")
	MaterialKind.PRACTICE -> tr(this, "Practical classes and exercises", "Практические занятия и задачи", "Travaux dirigés et exercices")
	MaterialKind.LABS -> tr(this, "Laboratory work", "Лабораторные работы", "Travaux pratiques")
	MaterialKind.GUIDES -> tr(this, "Methodological guides", "Методические указания", "Guides méthodologiques")
	MaterialKind.TEXTBOOKS -> tr(this, "Textbooks and study aids", "Учебники и пособия", "Manuels et supports")
	MaterialKind.OTHER -> tr(this, "Other materials", "Прочие материалы", "Autres documents")
	MaterialKind.CATALOGS -> tr(this, "Catalogs", "Каталоги", "Catalogues")
}



@Suppress("DEPRECATION")
private fun MainActivity.material_row(title: String, uri: String, actions: List<Pair<String, () -> Unit>>): LinearLayout = row().apply {
	isBaselineAligned = false
	cell(this, text(title, 15f))
	val open = tr(this@material_row, "Open", "Открыть", "Ouvrir")
	addView(subject_icon(R.drawable.material_open, "$open · $title") { campus_open(Uri.parse(uri)) })
	if (actions.isNotEmpty()) addView(overflow_action(actions))
}



private fun MainActivity.render_library() {
	val state = campus.library
	if (!state.attempted) refresh_library_list()
	content.addView(text(tr(this, "RSREU materials. For protected PDFs, use Open in your signed-in browser, then import the file.", "Материалы РГРТУ. Для защищённых PDF используйте «Открыть» в браузере с авторизацией, затем импортируйте файл.", "Documents de la RSREU. Pour les PDF protégés, ouvrez-les dans votre navigateur connecté, puis importez le fichier."), 12f, muted))
	section_gap(8)
	val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	val authors = state.entries.associateWith(::material_authors)
	val disciplines = state.entries.associateWith(::material_subject)
	val kinds = state.entries.associateWith(::material_kind)
	val by_url = state.entries.associateBy { it.url }
	var saved_files = read_saved_materials(this)
	fun matches(material: Material?) =
		(campus.library_author == null || authors[material].orEmpty().contains(campus.library_author)) &&
		(campus.library_subject == null || disciplines[material] == campus.library_subject) &&
		(campus.library_kind == null || kinds[material] == campus.library_kind)
	val search_index = state.entries.associateWith { material ->
		listOf(material.title, material_display_title(material), material.department,
			library_subject_label(material_category(material)), library_subject_label(material_subject(material)),
			library_kind_label(material_kind(material))).joinToString(" ")
	}
	var result_limit = 40
	fun show_results() {
		results.removeAllViews()
		val query = state.query.trim()
		if (state.filter == 2) {
			val saved = saved_files.filter { file ->
				val material = by_url[file.source]
				matches(material) && (file.title.contains(query, true) || search_index[material].orEmpty().contains(query, true))
			}
			if (saved.isEmpty()) results.addView(text(tr(this, "No saved materials", "Нет сохранённых материалов", "Aucun document enregistré"), 13f, muted))
			for ((index, material) in saved.withIndex()) {
				if (index > 0) campus_rule(results)
				val remove = tr(this, "Remove from list", "Убрать из списка", "Retirer de la liste")
				results.addView(material_row(material.title, material.uri, listOf(remove to {
					forget_saved_material(this, material)
					saved_files = saved_files - material
					show_results()
				})))
			}
			return
		}
		val all_entries = state.entries.filter { material ->
			matches(material) && (query.isEmpty() || search_index.getValue(material).contains(query, true))
		}
		val entries = if (query.isEmpty()) all_entries else all_entries.take(result_limit)
		if (entries.isEmpty() && !state.loading) results.addView(text(tr(this, "No materials found", "Материалы не найдены", "Aucun document trouvé"), 13f, muted))
		val lectures_only = campus.library_kind == MaterialKind.LECTURES && campus.library_author == null && campus.library_subject == null
		val missing_informatics = lectures_only && query.isEmpty() && !state.loading && state.entries.none { disciplines[it] == MaterialSubject.INFORMATICS && kinds[it] == MaterialKind.LECTURES }
		val subjects = entries.groupBy(::material_category)
		val subject_order = listOf(MaterialSubject.MATHEMATICS, MaterialSubject.INFORMATICS, MaterialSubject.PHYSICS, MaterialSubject.CHEMISTRY, MaterialSubject.RADIO, MaterialSubject.AUTOMATED_CONTROL, MaterialSubject.HUMANITIES, MaterialSubject.FOREIGN_LANGUAGE, MaterialSubject.OTHER)
		val visible_subjects = subject_order.filter { it in subjects || it == MaterialSubject.INFORMATICS && missing_informatics }
		for ((subject_index, subject) in visible_subjects.withIndex()) {
			if (subject_index > 0) campus_rule(results, section = true)
			val materials = subjects[subject].orEmpty()
			val expanded = query.isNotEmpty() || subject in campus.expanded_library_subjects
			val indicator = if (expanded) "▴" else "▾"
			val heading = "${library_subject_label(subject)} (${materials.size}) $indicator"
			if (query.isNotEmpty()) {
				results.addView(text(heading, 13f).apply { gravity = android.view.Gravity.CENTER })
			} else {
				results.addView(command(heading, plain = true) {
					if (!campus.expanded_library_subjects.add(subject)) campus.expanded_library_subjects.remove(subject)
					show_results()
				})
			}
			if (expanded) {
				if (subject == MaterialSubject.INFORMATICS && missing_informatics)
					results.addView(text(tr(this, "No verified informatics lecture files yet.", "Конспекты лекций по информатике пока не найдены.", "Aucun fichier de cours d’informatique vérifié pour le moment."), 12f, muted))
				if (subject == MaterialSubject.RADIO && state.filter == 1 && materials.any { material_subject(it) == MaterialSubject.RADIO_CIRCUITS } && materials.none { material_subject(it) == MaterialSubject.RADIO_CIRCUITS && Regex("раздел\\s*2\\b", RegexOption.IGNORE_CASE).containsMatchIn(it.title) })
					results.addView(text(tr(this, "The public catalog contains section 1; section 2 is not listed.", "В открытом каталоге есть раздел 1; ссылка на раздел 2 не найдена.", "Le catalogue public contient la section 1 ; la section 2 est introuvable."), 12f, muted))
				val groups = materials.groupBy { kinds.getValue(it) }
				for (kind in MaterialKind.values()) {
					val items = groups[kind] ?: continue
					val category = LinearLayout(this).apply {
						orientation = LinearLayout.VERTICAL
						setPadding(dp(12), 0, 0, 0)
					}
					if (kind == MaterialKind.CALCULATIONS) {
						val calculations_expanded = query.isNotEmpty() || subject in campus.expanded_library_calculations
						val label = "${library_kind_label(kind)} (${items.size}) ${if (calculations_expanded) "▴" else "▾"}"
						category.addView(command(label, plain = true) {
							if (!campus.expanded_library_calculations.add(subject)) campus.expanded_library_calculations.remove(subject)
							show_results()
						})
						if (!calculations_expanded) {
							results.addView(category)
							continue
						}
					} else category.addView(text(library_kind_label(kind), 13f, muted))
					val ordered = if (subject == MaterialSubject.RADIO) items.groupBy(::material_subject).toSortedMap().values.flatMap(::ordered_materials) else ordered_materials(items)
					for ((index, material) in ordered.withIndex()) {
						if (index > 0) campus_rule(category)
						val actions = mutableListOf<Pair<String, () -> Unit>>()
						if (material_download_url(material.url) != null)
							actions.add(tr(this, "Download", "Скачать", "Télécharger") to { save_material(material) })
						val source = material_source_url(material)
						if (source.isNotBlank() && source != material.url)
							actions.add(tr(this, "Source", "Источник", "Source") to { campus_open(Uri.parse(source)) })
						category.addView(material_row(material_display_title(material), material.url, actions))
						val detail = material_subject(material)
						category.addView(text(if (detail == subject) material.department else library_subject_label(detail), 12f, muted))
						if (material.url.startsWith("https://elib.rsreu.ru/"))
							category.addView(text(tr(this, "E-library — sign-in may be required", "ЭБС — может потребоваться вход", "Bibliothèque — connexion parfois requise"), 12f, muted))
					}
					results.addView(category)
				}
			}
		}
		if (query.isNotEmpty() && all_entries.size > entries.size) {
			results.addView(command(tr(this, "Show more", "Показать ещё", "Afficher plus")) {
				result_limit += 40
				show_results()
			})
		}
	}

	campus_search(state.query, debounce = true, on_input = { state.query = it }) { result_limit = 40; show_results() }
	val controls = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	fun draw_filters() {
		controls.removeAllViews()
		val count = listOfNotNull(campus.library_author, campus.library_subject, campus.library_kind).size + if (state.filter == 2) 1 else 0
		val label = tr(this, "Filters", "Фильтры", "Filtres") + (if (count > 0) " ($count)" else "")
		controls.addView(command("$label ${if (campus.library_filters_open) "▴" else "▾"}", plain = true) {
			campus.library_filters_open = !campus.library_filters_open
			draw_filters()
		})
		if (!campus.library_filters_open) return
		fun <T : Any> select(label: String, values: List<T>, current: T?, name: (T) -> String, change: (T?) -> Unit) {
			val caption = current?.let { "$label · ${name(it)}" } ?: label
			controls.addView(dropdown_field(caption).apply {
				setOnClickListener {
					val all = tr(this@render_library, "All", "Все", "Tous")
					choose_search_option(label, listOf(null) + values, { value -> value?.let(name) ?: all }) {
						change(it)
						result_limit = 40
						draw_filters()
						show_results()
					}
				}
			})
		}
		select(tr(this, "Author", "Автор", "Auteur"), authors.values.flatten().distinct().sorted(), campus.library_author, { it }) { campus.library_author = it }
		select(tr(this, "Discipline", "Дисциплина", "Discipline"), disciplines.values.distinct().sortedBy { library_subject_label(it) }, campus.library_subject, { library_subject_label(it) }) { campus.library_subject = it }
		select(tr(this, "Type", "Тип", "Type"), kinds.values.distinct().sortedBy { library_kind_label(it) }, campus.library_kind, { library_kind_label(it) }) { campus.library_kind = it }
		controls.addView(choice_row(listOf(tr(this, "All", "Все", "Tous"), tr(this, "Downloaded", "Загруженные", "Téléchargés")), if (state.filter == 2) 1 else 0) {
			state.filter = if (it == 1) 2 else 0
			draw_filters()
			show_results()
		})
		controls.addView(command(tr(this, "Reset filters", "Сбросить фильтры", "Réinitialiser les filtres")) {
			campus.library_author = null
			campus.library_subject = null
			campus.library_kind = null
			state.filter = 0
			result_limit = 40
			draw_filters()
			show_results()
		})
	}
	content.addView(controls)
	draw_filters()
	section_gap(8)
	if (state.loading) content.addView(text(tr(this, "Loading materials…", "Загрузка материалов…", "Chargement des documents…"), 12f, muted))
	if (state.failed) campus_error()
	content.addView(results)
	show_results()
	section_gap(8)
	rule()
	val actions = row()
	cell(actions, command(tr(this, "Refresh", "Обновить", "Actualiser")) { refresh_library_list(); render_schedule() })
	cell(actions, command(tr(this, "E-library", "ЭБС", "Bibliothèque")) { campus_open(Uri.parse("https://elib.rsreu.ru/")) })
	cell(actions, command(tr(this, "+ PDF", "+ PDF", "+ PDF")) {
		try {
			startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
				type = "application/pdf"
				addCategory(Intent.CATEGORY_OPENABLE)
			}, material_import_request)
		} catch (_: android.content.ActivityNotFoundException) {
			campus_message(tr(this, "No document picker", "Системное окно выбора файла недоступно", "Sélecteur de documents indisponible"))
		}
	}.apply { contentDescription = tr(this@render_library, "Add local PDF", "Добавить локальный PDF", "Ajouter un PDF local") })
	content.addView(actions)
}



private fun MainActivity.render_journal() {
	val labels = listOf(tr(this, "Attestation", "Аттестация", "Évaluation"), tr(this, "Marks", "Ведомость", "Résultats"))
	content.addView(choice_row(labels, campus.journal_tab) {
		campus.journal_tab = it
		render_schedule()
	}, LinearLayout.LayoutParams(-1, -2))
	section_gap(8)
	if (campus.journal_tab == 0) {
		render_attestation()
		return
	}
	content.addView(text(tr(this, "Exams and credits", "Зачёты и экзамены", "Examens et validations"), 17f))
	content.addView(text(tr(this, "Results are shown as published by the university.", "Результаты отображаются в том виде, в котором их публикует университет.", "Les résultats sont affichés tels que publiés par l’université."), 13f))
	rule()
	content.addView(command(tr(this, "Sign in / View", "Войти / Просмотреть", "Connexion / Consulter")) {
		startActivity(Intent(this, org.example.rsreuwidget.campus.JournalActivity::class.java).putExtra("page", "marks"))
	}, LinearLayout.LayoutParams(-1, -2))
	content.addView(command(tr(this, "Open portal", "Открыть портал", "Ouvrir le portail")) { campus_open(Uri.parse("https://edu.rsreu.ru/")) }, LinearLayout.LayoutParams(-1, -2))
}



@Suppress("DEPRECATION")
private fun MainActivity.save_material(material: Material) {
	if (campus.downloading || campus.pending_download != null) {
		campus_message(tr(this, "A download is already in progress", "Загрузка уже выполняется", "Téléchargement déjà en cours"))
		return
	}
	campus.downloading = true
	campus_message(tr(this, "Downloading PDF…", "Загрузка PDF…", "Téléchargement du PDF…"))
	val context = applicationContext
	campus.executor.execute {
		val result = runCatching { download_material(context, material) }
		runOnUiThread {
			campus.downloading = false
			val file = result.getOrNull()
			if (isDestroyed || isFinishing || !foreground) {
				file?.delete()
				return@runOnUiThread
			}
			if (file == null) {
				campus_message(tr(this, "Cannot download PDF. Open the material to sign in or try again without VPN.", "Не удалось скачать PDF. Откройте материал для входа в ЭБС или попробуйте без VPN.", "PDF indisponible. Ouvrez le document pour vous connecter ou réessayez sans VPN."))
				return@runOnUiThread
			}
			val filename = material_display_title(material).replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").take(100).trim().ifBlank { "shhdule-material" }
			campus.pending_download = file.name
			campus.pending_source = material.url
			try {
				startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
					addCategory(Intent.CATEGORY_OPENABLE)
					type = "application/pdf"
					putExtra(Intent.EXTRA_TITLE, "$filename.pdf")
				}, material_export_request)
			} catch (_: android.content.ActivityNotFoundException) {
				campus.pending_download = null
				file.delete()
				campus_message(tr(this, "No document picker", "Системное окно сохранения недоступно", "Sélecteur de documents indisponible"))
			}
		}
	}
}



internal fun MainActivity.finish_material_download(request: Int, result: Int, data: Intent?) {
	if (request == material_import_request) {
		val uri = data?.data
		if (result == Activity.RESULT_OK && uri != null) {
			if (remember_saved_material(this, uri)) {
				campus.library.filter = 2
				if (campus.page == CampusPage.LIBRARY && !settings_open && terminal_screen == null) render_schedule()
			} else campus_message(tr(this, "Cannot retain access to this document", "Не удалось сохранить доступ к документу", "Impossible de conserver l’accès au document"))
		}
		return
	}
	if (request != material_export_request) return
	val filename = campus.pending_download ?: return
	val source = campus.pending_source.orEmpty()
	campus.pending_source = null
	campus.pending_download = null
	if (!filename.startsWith("shhdule-material-") || !filename.endsWith(".pdf") || File(filename).name != filename) return
	val file = File(cacheDir, filename)
	val destination = data?.data
	if (result != Activity.RESULT_OK || destination == null) {
		file.delete()
		return
	}
	val resolver = contentResolver
	val context = applicationContext
	campus.downloading = true
	campus.executor.execute {
		val saved = runCatching {
			file.inputStream().use { input ->
				val output = resolver.openOutputStream(destination, "w") ?: error("Cannot open destination")
				output.use { input.copyTo(it) }
			}
		}.isSuccess
		val remembered = saved && remember_saved_material(context, destination, source)
		if (!saved) runCatching { DocumentsContract.deleteDocument(resolver, destination) }
		file.delete()
		runOnUiThread {
			campus.downloading = false
			if (!isDestroyed) {
				val message = when {
					remembered -> tr(this, "PDF saved", "PDF сохранён", "PDF enregistré")
					saved -> tr(this, "PDF saved to selected location; cannot retain access in library", "PDF сохранён, но постоянный доступ из библиотеки недоступен", "PDF enregistré ; accès durable indisponible")
					else -> tr(this, "Could not save PDF", "Не удалось сохранить PDF", "Impossible d’enregistrer le PDF")
				}
				campus_message(message)
				if (campus.page == CampusPage.LIBRARY && !settings_open && terminal_screen == null) render_schedule()
			}
		}
	}
}



private fun MainActivity.render_campus_directory() {
	content.addView(text(tr(this, "Campus buildings", "Корпуса РГРТУ", "Bâtiments du campus"), 17f))
	content.addView(text(tr(this, "Ryazan, Gagarina St., 59/1", "Рязань, ул. Гагарина, 59/1", "Riazan, rue Gagarina, 59/1"), 14f))
	content.addView(command(tr(this, "Official building directory", "Официальный справочник корпусов", "Annuaire officiel des bâtiments")) {
		campus_open(Uri.parse("https://quality.rsreu.ru/vuz/ahr/khozyajstvennoe-upravlenie"))
	})
	content.addView(command(tr(this, "University structure", "Структура университета", "Structure de l’université")) {
		campus_open(Uri.parse("https://rsreu.ru/vuz/structure"))
	})
	content.addView(command(tr(this, "Open on map", "Открыть на карте", "Ouvrir sur la carte")) {
		campus_open(Uri.parse("https://www.openstreetmap.org/search?query=" + Uri.encode("Рязань, Гагарина 59/1")))
	})
	content.addView(text(tr(this, "Verified floor plans are not available yet.", "Проверенных поэтажных планов пока нет.", "Plans d’étage vérifiés non disponibles."), 12f, muted))
}
