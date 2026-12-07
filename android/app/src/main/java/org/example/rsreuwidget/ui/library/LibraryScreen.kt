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
			val refreshed = result.getOrNull()
			state.failed = refreshed == null || refreshed.errors.isNotEmpty()
			state.error = refreshed?.errors?.singleOrNull().orEmpty().ifBlank { result.exceptionOrNull()?.let { org.example.rsreuwidget.settings.load_error_code(it) }.orEmpty() }
			state.retained = refreshed?.retained ?: state.entries.isNotEmpty()
			refreshed?.let { state.entries = it.entries }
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
	val source_label = tr(this@material_row, "Source", "Источник", "Source")
	val source = actions.firstOrNull { it.first == source_label }
	if (source != null) addView(page_action_icon(PageAction.SOURCE, source_label, source.second), LinearLayout.LayoutParams(dp(44), dp(44)))
	val other_actions = actions.filter { it.first != source_label }
	if (other_actions.isNotEmpty()) addView(overflow_action(other_actions))
}



internal fun MainActivity.render_library() {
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
			val indicator = collapse_marker(this, expanded)
			val heading = "${library_subject_label(subject)} (${materials.size}) $indicator"
			if (query.isNotEmpty()) {
				results.addView(text(heading, 13f).apply { gravity = android.view.Gravity.CENTER })
			} else {
				results.addView(command(heading) {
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
						val label = "${library_kind_label(kind)} (${items.size}) ${collapse_marker(this, calculations_expanded)}"
						category.addView(command(label) {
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
		controls.addView(command("$label ${collapse_marker(this, campus.library_filters_open)}") {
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
	if (state.failed) campus_error(state.error, state.retained)
	content.addView(results)
	show_results()
	section_gap(8)
	rule()
	val actions = row()
	cell(actions, page_action_icon(PageAction.REFRESH, tr(this, "Refresh", "Обновить", "Actualiser")) { refresh_library_list(); render_schedule() })
	cell(actions, page_action_icon(PageAction.SOURCE, tr(this, "E-library", "ЭБС", "Bibliothèque")) { campus_open(Uri.parse("https://elib.rsreu.ru/")) })
	cell(actions, page_add_action("+ PDF", tr(this, "Add local PDF", "Добавить локальный PDF", "Ajouter un PDF local")) {
		try {
			startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
				type = "application/pdf"
				addCategory(Intent.CATEGORY_OPENABLE)
			}, material_import_request)
		} catch (_: android.content.ActivityNotFoundException) {
			campus_message(tr(this, "No document picker", "Системное окно выбора файла недоступно", "Sélecteur de documents indisponible"))
		}
	})
	content.addView(actions)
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



