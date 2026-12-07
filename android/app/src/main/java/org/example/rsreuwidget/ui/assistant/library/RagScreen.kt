package org.example.rsreuwidget.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import org.example.rsreuwidget.workers.RagImportWorker
import android.widget.LinearLayout
import org.example.rsreuwidget.schedule.cached_makeup_lessons
import org.example.rsreuwidget.settings.typography_scale
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.ai.AgentSettings
import org.example.rsreuwidget.ai.AssistantMode
import org.example.rsreuwidget.ai.AiUsage
import org.example.rsreuwidget.ai.AiStore
import org.example.rsreuwidget.ai.AiProvider
import org.example.rsreuwidget.ai.RagVectors
import org.example.rsreuwidget.ai.request_rag_embeddings
import org.example.rsreuwidget.ai.RagDocument
import org.example.rsreuwidget.ai.RagLibrary
import org.example.rsreuwidget.ai.search_app_help
import org.example.rsreuwidget.settings.tr

private const val rag_import_code = 6418
private const val rag_folder_code = 6419
private const val rag_folder_tag = "rag-import-folder"
private const val rag_document_tag = "rag-reindex-id:"
private const val rag_import_work = "rag-import-queue"
private const val rag_import_name_tag = "rag-import-name:"
private const val rag_import_uri_tag = "rag-import-uri:"
private const val rag_import_subject_tag = "rag-import-subject:"
private const val rag_import_category_tag = "rag-import-category:"
private const val rag_import_semester_tag = "rag-import-semester:"
internal data class RagImportOptions(val subject: String, val category: String, val semester: String)

internal fun MainActivity.open_rag_materials(trash: Boolean = false) {
	val (dialog, panel) = makeup_dialog(if (trash) tr(this, "Trash", "Корзина", "Corbeille") else tr(this, "Study library", "Учебная база", "Base de cours"))
	val settings = AgentSettings(this)
	if (!trash) {
		panel.addView(text(tr(this, "Import lectures, guides and lab work: TXT, MD, CSV, DOCX, PPTX, PDF and images. Local Russian/English OCR for scans.", "Здесь хранятся лекции, методички и лабораторные: TXT, MD, CSV, DOCX, PPTX, PDF и изображения. Локальный OCR на русском и английском.", "Cours et travaux : TXT, MD, CSV, DOCX, PPTX, PDF et images. OCR local russe et anglais."), 12f, muted))
		panel.addView(android.widget.CheckBox(this).apply {
			text = tr(this@open_rag_materials, "Allow relevant excerpts to be sent to the configured AI provider", "Разрешить отправку найденных фрагментов выбранному AI-провайдеру", "Autoriser l’envoi des extraits au fournisseur IA")
			setTextColor(palette.primary)
			typeface = display_font
			textSize = 13f * typography_scale(this@open_rag_materials, display_font)
			buttonTintList = android.content.res.ColorStateList.valueOf(palette.primary)
			isChecked = settings.rag_enabled
			setOnCheckedChangeListener { _, checked -> settings.rag_enabled = checked }
		})
		panel.addView(android.widget.CheckBox(this).apply {
			text = tr(this@open_rag_materials, "Enable extra paid OpenAI embedding requests for study searches", "Разрешить дополнительные платные embeddings-запросы OpenAI при учебном поиске", "Autoriser les requêtes embeddings OpenAI payantes pour les recherches de cours")
			setTextColor(palette.primary); typeface = display_font; textSize = 13f * typography_scale(this@open_rag_materials, display_font)
			buttonTintList = android.content.res.ColorStateList.valueOf(palette.primary)
			isChecked = settings.semantic_enabled
			setOnCheckedChangeListener { _, checked -> settings.semantic_enabled = checked }
		})
		panel.addView(menu_command(tr(this, "API usage", "Статистика API", "Utilisation API")) {
			val total = AiUsage(this).summary()
			val (usage_dialog, body) = makeup_dialog(tr(this, "API usage", "Статистика API", "Utilisation API"))
			body.addView(text("${total.month} · ${total.requests} " + tr(this, "requests", "запросов", "requêtes"), 14f))
			body.addView(text(tr(this, "Reported input tokens", "Входные токены по данным API", "Jetons entrants déclarés") + ": ${total.input}", 13f))
			body.addView(text(tr(this, "Reported output tokens", "Выходные токены по данным API", "Jetons sortants déclarés") + ": ${total.output}", 13f))
			body.addView(text(tr(this, "Requests with unknown usage", "Запросы с неизвестным расходом", "Requêtes avec usage inconnu") + ": ${total.unknown}", 13f))
			body.addView(text("Embeddings: ${total.embedding_requests} / ${total.embedding_tokens} tokens / ${total.embedding_unknown} unknown", 13f))
			body.addView(text(tr(this, "Cost is unknown. Statistics are local and do not include requests made outside this app.", "Стоимость неизвестна. Учитываются только запросы этого приложения.", "Coût inconnu. Statistiques limitées aux requêtes de cette application."), 12f, muted))
			show_makeup_dialog(usage_dialog, body)
		})
		panel.addView(menu_command(tr(this, "Assistant mode", "Режим ассистента", "Mode assistant")) { dialog.dismiss(); open_assistant_modes() })
		panel.addView(menu_command(tr(this, "Import files", "Импорт файлов", "Importer des fichiers")) { dialog.dismiss(); open_rag_import() })
		panel.addView(menu_command(tr(this, "Indexing queue", "Очередь индексации", "File d’indexation")) { dialog.dismiss(); open_rag_import_status() })
		panel.addView(menu_command(tr(this, "Local search (no API)", "Локальный поиск (без API)", "Recherche locale (sans API)")) { dialog.dismiss(); open_rag_search() })
		panel.addView(menu_command(tr(this, "Assistant instructions", "Инструкции ассистента", "Instructions de l’assistant")) { dialog.dismiss(); open_rag_instructions() })
		panel.addView(menu_command(tr(this, "Memory and subject instructions", "Память и инструкции по предметам", "Mémoire et consignes par matière")) { dialog.dismiss(); open_agent_notes() })
		panel.addView(menu_command(tr(this, "Trash", "Корзина", "Corbeille")) { dialog.dismiss(); open_rag_materials(true) })
	} else {
		panel.addView(text(tr(this, "Deleted materials are excluded from search and are permanently removed after 30 days (when Android runs cleanup).", "Удалённые материалы исключены из поиска. Через 30 дней они удаляются безвозвратно при запуске фоновой очистки Android.", "Les documents supprimés sont exclus de la recherche et effacés définitivement après 30 jours lors du nettoyage Android."), 12f, muted))
	}
	val document_list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	panel.addView(document_list)
	document_list.addView(text(tr(this, "Loading…", "Загрузка…", "Chargement…"), 12f, muted).apply {
		val status = this
		Thread {
			val result = runCatching { RagLibrary(applicationContext).use { it.documents(trash) } }
			runOnUiThread {
				if (isDestroyed || !dialog.isShowing) return@runOnUiThread
				status.text = result.fold({ "${it.size}" }, { tr(this@open_rag_materials, "Could not read materials", "Не удалось прочитать материалы", "Lecture impossible") })
				for (doc in result.getOrNull().orEmpty()) {
					document_list.addView(text(doc.name, 14f))
					document_list.addView(text(listOf(doc.subject, doc.category, doc.semester, "${doc.size / 1024} KiB", if (doc.version > 0) "v${doc.version}" else "").filter { it.isNotBlank() }.joinToString(" · "), 12f, muted))
					if (!doc.indexed) document_list.addView(text(tr(this@open_rag_materials, "Original saved; indexing failed", "Оригинал сохранён; ошибка индексации", "Original enregistré ; indexation échouée") + ": " + doc.error, 12f, muted))
					if (!trash) {
						document_list.addView(menu_command(tr(this@open_rag_materials, "Open original", "Открыть оригинал", "Ouvrir l’original")) { open_rag_original(doc.id) })
						if (doc.family == null) document_list.addView(menu_command(tr(this@open_rag_materials, "Link as a new version", "Связать как новую версию", "Lier comme nouvelle version")) {
							val candidates = result.getOrNull().orEmpty().filter { it.id != doc.id }
							if (candidates.isEmpty()) return@menu_command
							choose_search_option(tr(this@open_rag_materials, "Choose previous original", "Выбери предыдущую версию", "Choisir la version précédente"), candidates, { "${it.name} · ${it.subject} · ${it.id.take(8)}" }) { previous ->
								val (confirmation, body) = makeup_dialog(tr(this@open_rag_materials, "Confirm version relationship", "Подтверди связь версий", "Confirmer le lien de versions"))
								body.addView(text("${previous.name} → ${doc.name}", 13f))
								body.addView(menu_command(tr(this@open_rag_materials, "Confirm", "Подтвердить", "Confirmer")) {
									confirmation.dismiss()
									Thread {
										val linked = runCatching { RagLibrary(applicationContext).use { it.link_new_version(doc.id, previous.id) } }
										runOnUiThread {
											if (isDestroyed || !dialog.isShowing) return@runOnUiThread
											if (linked.isSuccess) { dialog.dismiss(); open_rag_materials() }
											else android.widget.Toast.makeText(this@open_rag_materials, "RAG: version link failed", android.widget.Toast.LENGTH_SHORT).show()
										}
									}.start()
								})
								body.addView(menu_command(tr(this@open_rag_materials, "Cancel", "Отмена", "Annuler")) { confirmation.dismiss() })
								show_makeup_dialog(confirmation, body)
							}
						}) else document_list.addView(menu_command(tr(this@open_rag_materials, "Unlink version", "Отвязать версию", "Délier la version")) {
							Thread {
								val unlinked = runCatching { RagLibrary(applicationContext).use { it.unlink_version(doc.id) } }
								runOnUiThread {
									if (isDestroyed || !dialog.isShowing) return@runOnUiThread
									if (unlinked.isSuccess) { dialog.dismiss(); open_rag_materials() }
									else android.widget.Toast.makeText(this@open_rag_materials, "RAG: unlink failed", android.widget.Toast.LENGTH_SHORT).show()
								}
							}.start()
						})
						document_list.addView(menu_command(tr(this@open_rag_materials, "Edit metadata", "Изменить сведения", "Modifier les détails")) { dialog.dismiss(); edit_rag_metadata(doc) })
						if (doc.indexed) document_list.addView(menu_command(tr(this@open_rag_materials, "Build semantic index", "Построить векторный индекс", "Créer l’index vectoriel")) { open_embedding_consent(doc) })
						document_list.addView(menu_command(tr(this@open_rag_materials, "Reindex", "Переиндексировать", "Réindexer")) {
							queue_rag_reindex(doc.id, doc.name) { dialog.dismiss(); open_rag_import_status() }
						})
					}
					document_list.addView(menu_command(if (trash) tr(this@open_rag_materials, "Restore", "Восстановить", "Restaurer") else tr(this@open_rag_materials, "Move to trash", "В корзину", "Mettre à la corbeille")) {
						val change: () -> Unit = {
							Thread {
								val changed = runCatching { RagLibrary(applicationContext).use { it.set_deleted(doc.id, !trash) } }.isSuccess
								runOnUiThread {
									if (isDestroyed || !dialog.isShowing) return@runOnUiThread
									if (!changed) android.widget.Toast.makeText(this@open_rag_materials, "RAG: update failed", android.widget.Toast.LENGTH_SHORT).show()
									dialog.dismiss(); open_rag_materials(trash)
								}
							}.start()
						}
						if (trash) change() else confirm_makeup_delete(doc.name, change)
					})
					if (trash) document_list.addView(menu_command(tr(this@open_rag_materials, "Delete permanently", "Удалить безвозвратно", "Supprimer définitivement")) {
						confirm_makeup_delete(doc.name + " · " + tr(this@open_rag_materials, "Permanent", "Безвозвратно", "Définitif")) {
							Thread {
								val removed = runCatching { RagLibrary(applicationContext).use { it.purge_trash(Long.MAX_VALUE, doc.id) } }
								runOnUiThread {
									if (isDestroyed || !dialog.isShowing) return@runOnUiThread
									if (removed.isFailure) android.widget.Toast.makeText(this@open_rag_materials, "RAG: cleanup pending", android.widget.Toast.LENGTH_LONG).show()
									dialog.dismiss(); open_rag_materials(true)
								}
							}.start()
						}
					})
				}
			}
		}.start()
	})
	panel.addView(menu_command(tr(this, "Close", "Закрыть", "Fermer")) { dialog.dismiss() })
	show_makeup_dialog(dialog, panel)
}

private fun MainActivity.open_rag_import() {
	val (dialog, panel) = makeup_dialog(tr(this, "Import materials", "Импорт материалов", "Importer des documents"))
	val categories = listOf(
		tr(this, "Lectures", "Лекции", "Cours"), tr(this, "Guides", "Методички", "Guides"),
		tr(this, "Lab assignments", "Лабораторные задания", "Travaux pratiques"), tr(this, "My work", "Мои работы", "Mes travaux"),
		tr(this, "Notes", "Конспекты", "Notes"), tr(this, "Textbooks", "Учебники", "Manuels"),
		tr(this, "Exam questions", "Вопросы к экзамену", "Questions d’examen"), tr(this, "Other", "Дополнительное", "Autres"))
	val semesters = (1..12).map { it.toString() }
	val subject = add_makeup_input(panel, tr(this, "Subject", "Предмет", "Matière"), "", emptyList())
	val category = add_makeup_input(panel, tr(this, "Category", "Категория", "Catégorie"), "", categories)
	val semester = add_makeup_input(panel, tr(this, "Semester", "Семестр", "Semestre"), "", semesters)
	panel.addView(text(tr(this, "Suggestions use cached group classes and existing materials. You may enter your own values.", "Подсказки берутся из кеша расписания группы и существующих материалов. Можно вводить свои значения.", "Suggestions issues du cache du groupe et des documents existants. Saisie libre possible."), 12f, muted))
	Thread {
		val lessons = runCatching { cached_makeup_lessons(applicationContext, include_browse = false).map { it.title } }.getOrDefault(emptyList())
		val docs = runCatching { RagLibrary(applicationContext).use { it.documents() } }.getOrDefault(emptyList())
		runOnUiThread {
			if (isDestroyed || !dialog.isShowing) return@runOnUiThread
			subject.set_makeup_candidates(this, lessons + docs.map { it.subject })
			category.set_makeup_candidates(this, categories + docs.map { it.category })
			semester.set_makeup_candidates(this, semesters + docs.map { it.semester })
		}
	}.start()
	panel.addView(menu_command(tr(this, "Select files", "Выбрать файлы", "Choisir les fichiers")) {
		rag_import_options = RagImportOptions(subject.text.toString().trim(), category.text.toString().trim(), semester.text.toString().trim())
		dialog.dismiss()
		startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
			type = "*/*"; addCategory(Intent.CATEGORY_OPENABLE); putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
			addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
		}, rag_import_code)
	})
	panel.addView(menu_command(tr(this, "Select folder (including subfolders)", "Выбрать папку (с подпапками)", "Choisir un dossier (avec sous-dossiers)")) {
		rag_import_options = RagImportOptions(subject.text.toString().trim(), category.text.toString().trim(), semester.text.toString().trim())
		dialog.dismiss()
		startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
			addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
		}, rag_folder_code)
	})
	panel.addView(text(tr(this, "Folder import is a one-time copy, not synchronization. Up to 2000 entries; select smaller subfolders if necessary.", "Импорт папки — разовое копирование, не синхронизация. До 2000 элементов; при необходимости выбери отдельные подпапки.", "Import ponctuel, sans synchronisation. Jusqu’à 2000 entrées ; choisissez de plus petits dossiers si nécessaire."), 12f, muted))
	show_makeup_dialog(dialog, panel)
}

internal fun MainActivity.finish_rag_import(request_code: Int, result_code: Int, data: Intent?) {
	if (request_code != rag_import_code && request_code != rag_folder_code) return
	val folder = request_code == rag_folder_code
	val options = rag_import_options
	rag_import_options = null
	if (result_code != Activity.RESULT_OK || data == null || options == null) return
	val uris = (data.clipData?.let { clip -> (0 until clip.itemCount).mapNotNull { clip.getItemAt(it).uri } }
		?: listOfNotNull(data.data)).distinct()
	if (uris.isEmpty()) return

	val granted = mutableListOf<Uri>()
	try {
		for (uri in uris) {
			contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
			granted.add(uri)
		}
	} catch (error: Exception) {
		android.widget.Toast.makeText(this, error.message ?: "Could not retain selected files", android.widget.Toast.LENGTH_LONG).show()
		// Earlier grants remain available for a later explicit selection.
		return
	}
	Thread {
		val queued = runCatching {
			val manager = WorkManager.getInstance(applicationContext)
			for (uri in granted) {
				val name = runCatching {
					val source = if (folder) android.provider.DocumentsContract.buildDocumentUriUsingTree(uri, android.provider.DocumentsContract.getTreeDocumentId(uri)) else uri
					contentResolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
						if (cursor.moveToFirst()) cursor.getString(0) else null
					}
				}.getOrNull()?.takeIf { it.isNotBlank() }?.take(180) ?: "Material"
				val request = rag_source_request(uri, name, options, folder)
				manager.enqueueUniqueWork(rag_source_work_name(uri), androidx.work.ExistingWorkPolicy.KEEP, request).result.get()
			}
		}
		runOnUiThread {
			if (isDestroyed) return@runOnUiThread
			if (queued.isSuccess) open_rag_import_status()
			else android.widget.Toast.makeText(this, queued.exceptionOrNull()?.message ?: "Some selected files could not be queued", android.widget.Toast.LENGTH_LONG).show()
		}
	}.start()
}



private fun rag_source_work_name(uri: Uri): String = "rag-source-" + java.util.UUID.nameUUIDFromBytes(uri.toString().toByteArray(Charsets.UTF_8))

private fun rag_source_request(uri: Uri, name: String, options: RagImportOptions, folder: Boolean): androidx.work.OneTimeWorkRequest =
	OneTimeWorkRequestBuilder<RagImportWorker>().setInputData(workDataOf(
		RagImportWorker.KEY_URI to uri.toString(), RagImportWorker.KEY_FOLDER to folder,
		RagImportWorker.KEY_NAME to name, RagImportWorker.KEY_SUBJECT to options.subject.take(160),
		RagImportWorker.KEY_CATEGORY to options.category.take(80), RagImportWorker.KEY_SEMESTER to options.semester.take(40)
	)).addTag(rag_import_work).apply { if (folder) addTag(rag_folder_tag) }
		.addTag("$rag_import_name_tag$name").addTag("$rag_import_uri_tag$uri")
		.addTag("$rag_import_subject_tag${options.subject.take(160)}")
		.addTag("$rag_import_category_tag${options.category.take(80)}")
		.addTag("$rag_import_semester_tag${options.semester.take(40)}").build()

private fun MainActivity.queue_rag_reindex(id: String, name: String, done: () -> Unit) {
	val request = OneTimeWorkRequestBuilder<RagImportWorker>().setInputData(workDataOf(
		RagImportWorker.KEY_DOCUMENT to id, RagImportWorker.KEY_NAME to name
	)).addTag(rag_import_work).addTag("$rag_document_tag$id").addTag("$rag_import_name_tag$name").build()
	Thread {
		val queued = runCatching { WorkManager.getInstance(applicationContext).enqueueUniqueWork("rag-reindex-$id", androidx.work.ExistingWorkPolicy.KEEP, request).result.get() }
		runOnUiThread {
			if (isDestroyed) return@runOnUiThread
			if (queued.isSuccess) done()
			else android.widget.Toast.makeText(this, "RAG: could not queue reindex", android.widget.Toast.LENGTH_LONG).show()
		}
	}.start()
}

private fun MainActivity.open_rag_import_status() {
	val (dialog, panel) = makeup_dialog(tr(this, "Indexing queue", "Очередь индексации", "File d’indexation"))
	val entries = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	panel.addView(text(tr(this, "Indexing runs in the background. Cancelled jobs can be retried; completed files remain. Android may stop work after a force-stop.", "Индексация идёт в фоне. Отменённые задачи можно повторить; обработанные файлы сохраняются. Android может остановить очередь после принудительной остановки приложения.", "Indexation en arrière-plan. Les tâches annulées peuvent être relancées ; les fichiers traités restent. Android peut suspendre la file après un arrêt forcé."), 12f, muted))
	panel.addView(entries)
	fun refresh() {
		entries.removeAllViews()
		entries.addView(text(tr(this, "Loading…", "Загрузка…", "Chargement…"), 12f, muted))
		Thread {
			val result = runCatching { WorkManager.getInstance(applicationContext).getWorkInfosByTag(rag_import_work).get() }
			runOnUiThread {
				if (isDestroyed || !dialog.isShowing) return@runOnUiThread
				entries.removeAllViews()
				val infos = result.getOrNull().orEmpty()
				if (result.isFailure) entries.addView(text(tr(this, "Could not read the import queue", "Не удалось прочитать очередь импорта", "Impossible de lire la file d’importation"), 13f))
				else if (infos.isEmpty()) entries.addView(text(tr(this, "No queued imports", "Очередь пуста", "Aucune importation en attente"), 13f, muted))
				for (info in (infos.filterNot { it.state.isFinished } + infos.filter { it.state.isFinished }.takeLast(20))) {
					val name = info.tags.firstOrNull { it.startsWith(rag_import_name_tag) }
						?.removePrefix(rag_import_name_tag)
						?.takeIf { it.isNotBlank() }
						?: info.progress.getString(RagImportWorker.KEY_NAME)
						?: "Material"
					val state = when (info.state.name) {
						"ENQUEUED" -> tr(this, "Waiting", "Ожидает", "En attente")
						"RUNNING" -> tr(this, "Indexing", "Индексируется", "Indexation")
						"SUCCEEDED" -> tr(this, "Done", "Готово", "Terminé")
						"FAILED" -> tr(this, "Failed", "Ошибка", "Échec")
						"CANCELLED" -> tr(this, "Cancelled", "Отменено", "Annulé")
						else -> info.state.name
					}
					entries.addView(text("$name · $state", 13f))
					val result_code = info.outputData.getString(RagImportWorker.KEY_RESULT)
					val detail = info.outputData.getString(RagImportWorker.KEY_ERROR) ?: when (result_code) {
						"imported" -> tr(this, "Imported", "Добавлен", "Importé")
						"duplicate" -> tr(this, "Duplicate skipped", "Дубликат пропущен", "Doublon ignoré")
						"reindexed" -> tr(this, "Index updated", "Индекс обновлён", "Index actualisé")
						else -> result_code ?: info.progress.getString(RagImportWorker.KEY_STAGE)
					}
					if (!detail.isNullOrBlank()) entries.addView(text(detail, 11f, muted))
					if (info.state == WorkInfo.State.FAILED || info.state == WorkInfo.State.CANCELLED) add_rag_retry(entries, info, name) { refresh() }
					if (!info.state.isFinished) entries.addView(menu_command(tr(this, "Cancel this job", "Отменить задачу", "Annuler cette tâche")) {
						Thread {
							runCatching { WorkManager.getInstance(applicationContext).cancelWorkById(info.id).result.get() }
							runOnUiThread { if (!isDestroyed && dialog.isShowing) refresh() }
						}.start()
					})
				}
			}
		}.start()
	}
	panel.addView(page_action_icon(PageAction.REFRESH, tr(this, "Refresh", "Обновить", "Actualiser")) { refresh() }, LinearLayout.LayoutParams(-1, dp(44)))
	panel.addView(menu_command(tr(this, "Cancel queue", "Отменить очередь", "Annuler la file")) {
		Thread {
			runCatching { WorkManager.getInstance(applicationContext).cancelAllWorkByTag(rag_import_work).result.get() }
			runOnUiThread { if (!isDestroyed && dialog.isShowing) refresh() }
		}.start()
	})
	panel.addView(menu_command(tr(this, "Close", "Закрыть", "Fermer")) { dialog.dismiss() })
	show_makeup_dialog(dialog, panel)
	refresh()
}
private fun MainActivity.add_rag_retry(entries: LinearLayout, info: WorkInfo, name: String, refresh: () -> Unit) {
	val document_id = info.tags.firstOrNull { it.startsWith(rag_document_tag) }?.removePrefix(rag_document_tag)
	if (document_id != null) {
		entries.addView(menu_command(tr(this, "Retry indexing", "Повторить индексацию", "Réessayer l’indexation")) { queue_rag_reindex(document_id, name, refresh) })
		return
	}
	val folder = rag_folder_tag in info.tags
	val uri_value = info.tags.firstOrNull { it.startsWith(rag_import_uri_tag) }?.removePrefix(rag_import_uri_tag)
	val uri = uri_value?.let(Uri::parse) ?: return
	val retained = contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
	if (!retained) {
		entries.addView(text(tr(this, "Source permission expired; re-import this file to retry.", "Разрешение на чтение истекло; выбери этот файл повторно для импорта.", "Autorisation expirée ; sélectionnez à nouveau le fichier."), 11f, muted))
		return
	}
	fun tag_value(prefix: String): String = info.tags.firstOrNull { it.startsWith(prefix) }?.removePrefix(prefix).orEmpty()
	entries.addView(menu_command(tr(this, "Retry import", "Повторить импорт", "Réessayer l’importation")) {
		val subject = tag_value(rag_import_subject_tag)
		val category = tag_value(rag_import_category_tag)
		val semester = tag_value(rag_import_semester_tag)
		val request = rag_source_request(uri, name, RagImportOptions(subject, category, semester), folder)
		Thread {
			val queued = runCatching { WorkManager.getInstance(applicationContext).enqueueUniqueWork(rag_source_work_name(uri), androidx.work.ExistingWorkPolicy.KEEP, request).result.get() }
			runOnUiThread {
				if (isDestroyed) return@runOnUiThread
				if (queued.isSuccess) refresh()
				else android.widget.Toast.makeText(this, "RAG: retry could not be queued", android.widget.Toast.LENGTH_SHORT).show()
			}
		}.start()
	})
	entries.addView(menu_command(tr(this, "Forget source access", "Отозвать доступ к источнику", "Révoquer l’accès à la source")) {
		Thread {
			val revoked = runCatching {
				val active = WorkManager.getInstance(applicationContext).getWorkInfosByTag("$rag_import_uri_tag$uri").get().any { !it.state.isFinished }
				check(!active) { "Source still has an active job" }
				contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
			}
			runOnUiThread {
				if (isDestroyed) return@runOnUiThread
				if (revoked.isSuccess) refresh()
				else android.widget.Toast.makeText(this, "RAG: source access could not be revoked", android.widget.Toast.LENGTH_SHORT).show()
			}
		}.start()
	})
}



internal fun MainActivity.open_rag_search() {
	val (dialog, panel) = makeup_dialog(tr(this, "Local search", "Локальный поиск", "Recherche locale"))
	val field = add_makeup_input(panel, tr(this, "Search query", "Поисковый запрос", "Recherche"), "", emptyList())
	val subject = add_makeup_input(panel, tr(this, "Subject (optional)", "Предмет (необязательно)", "Matière (facultatif)"), "", emptyList())
	val category = add_makeup_input(panel, tr(this, "Category (optional)", "Категория (необязательно)", "Catégorie (facultatif)"), "", emptyList())
	val semester = add_makeup_input(panel, tr(this, "Semester (optional)", "Семестр (необязательно)", "Semestre (facultatif)"), "", emptyList())
	Thread {
		val documents = runCatching { RagLibrary(applicationContext).use { it.documents() } }.getOrDefault(emptyList())
		runOnUiThread {
			if (!isDestroyed && dialog.isShowing) {
				subject.set_makeup_candidates(this, documents.map { it.subject }.filter { it.isNotBlank() }.distinct())
				category.set_makeup_candidates(this, documents.map { it.category }.filter { it.isNotBlank() }.distinct())
				semester.set_makeup_candidates(this, documents.map { it.semester }.filter { it.isNotBlank() }.distinct())
			}
		}
	}.start()
	val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
	panel.addView(menu_command(tr(this, "Search", "Найти", "Rechercher")) {
		val query = field.text.toString().trim()
		val subject_filter = subject.text.toString().trim()
		val category_filter = category.text.toString().trim()
		val semester_filter = semester.text.toString().trim()
		results.removeAllViews()
		if (query.isBlank()) return@menu_command
		Thread {
			val hits = runCatching { RagLibrary(applicationContext).use { it.search(query, 15, subject_filter, category_filter, semester_filter) } }
			runOnUiThread {
				if (isDestroyed || !dialog.isShowing) return@runOnUiThread
				results.removeAllViews()
				if (hits.isFailure) results.addView(text(tr(this, "Search failed", "Ошибка поиска", "Échec de recherche"), 13f))
				else if (hits.getOrNull().orEmpty().isEmpty()) results.addView(text(tr(this, "No matching passages", "Ничего не найдено", "Aucun résultat"), 13f))
				for (hit in hits.getOrNull().orEmpty()) {
					results.addView(text(listOf(hit.name, hit.location, hit.subject).filter { it.isNotBlank() }.joinToString(" · "), 14f))
					results.addView(text(hit.text, 13f, muted))
					if (hit.doc_id.isNotBlank()) results.addView(menu_command(tr(this, "Open original", "Открыть оригинал", "Ouvrir l’original")) { open_rag_original(hit.doc_id) })
				}
			}
		}.start()
	})
	panel.addView(results)
	panel.addView(menu_command(tr(this, "Close", "Закрыть", "Fermer")) { dialog.dismiss() })
	show_makeup_dialog(dialog, panel)
}

private fun MainActivity.open_rag_instructions() {
	val settings = AgentSettings(this)
	val (dialog, panel) = makeup_dialog(tr(this, "Instructions", "Инструкции", "Instructions"))
	val field = add_makeup_input(panel, tr(this, "General preferences (sent to AI)", "Общие инструкции (отправляются AI)", "Préférences générales (envoyées à l’IA)"), settings.instructions, emptyList()).apply { setSingleLine(false); minLines = 4 }
	panel.addView(menu_command(tr(this, "Save", "Сохранить", "Enregistrer")) { settings.instructions = field.text.toString(); dialog.dismiss(); open_rag_materials() })
	show_makeup_dialog(dialog, panel)
}


internal fun MainActivity.assistant_mode_label(mode: AssistantMode): String = when (mode) {
	AssistantMode.AUTO -> tr(this, "Auto", "Авто", "Auto")
	AssistantMode.CHAT -> tr(this, "Chat", "Обычный чат", "Chat")
	AssistantMode.STUDY -> tr(this, "Study", "Учебный", "Étude")
	AssistantMode.RESEARCH -> tr(this, "Research", "Исследование", "Recherche")
	AssistantMode.LOCAL -> tr(this, "Local search", "Локальный поиск", "Recherche locale")
}

internal fun MainActivity.open_assistant_modes() {
	val settings = AgentSettings(this)
	val (dialog, panel) = makeup_dialog(tr(this, "Assistant mode", "Режим ассистента", "Mode assistant"))
	panel.addView(text(tr(this, "AI modes may incur API charges. Private excerpts require separate permission. Local search never calls the API.", "AI-режимы могут расходовать средства API. Для личных фрагментов нужно отдельное разрешение. Локальный поиск не обращается к API.", "Les modes IA peuvent être payants. Les extraits privés nécessitent une autorisation. La recherche locale n’appelle jamais l’API."), 12f, muted))
	panel.addView(android.widget.CheckBox(this).apply {
		text = tr(this@open_assistant_modes, "Allow OpenAI web search in Research mode (confirmation each time)", "Разрешить веб-поиск OpenAI в режиме исследования (с подтверждением каждого запроса)", "Autoriser la recherche web OpenAI en mode Recherche (confirmation à chaque requête)")
		setTextColor(palette.primary); typeface = display_font; textSize = 13f * typography_scale(this@open_assistant_modes, display_font)
		buttonTintList = android.content.res.ColorStateList.valueOf(palette.primary)
		isChecked = settings.web_enabled
		setOnCheckedChangeListener { _, checked -> settings.web_enabled = checked }
	})
	for (mode in AssistantMode.entries) panel.addView(menu_command((if (settings.mode == mode) "✓ " else "") + assistant_mode_label(mode)) {
		settings.mode = mode
		dialog.dismiss()
		if (ai_open) render_schedule()
		else open_rag_materials()
	})
	show_makeup_dialog(dialog, panel)
}

private fun MainActivity.edit_rag_metadata(doc: RagDocument) {
	val (dialog, panel) = makeup_dialog(doc.name)
	val subject = add_makeup_input(panel, tr(this, "Subject", "Предмет", "Matière"), doc.subject, emptyList())
	val category = add_makeup_input(panel, tr(this, "Category", "Категория", "Catégorie"), doc.category, emptyList())
	val semester = add_makeup_input(panel, tr(this, "Semester", "Семестр", "Semestre"), doc.semester, emptyList())
	panel.addView(menu_command(tr(this, "Save", "Сохранить", "Enregistrer")) {
		val values = listOf(subject.text.toString().trim(), category.text.toString().trim(), semester.text.toString().trim())
		Thread {
			val saved = runCatching { RagLibrary(applicationContext).use { it.update_metadata(doc.id, values[0], values[1], values[2]) } }
			runOnUiThread {
				if (isDestroyed || !dialog.isShowing) return@runOnUiThread
				if (saved.isSuccess) { dialog.dismiss(); open_rag_materials() }
				else android.widget.Toast.makeText(this, "RAG: update failed", android.widget.Toast.LENGTH_SHORT).show()
			}
		}.start()
	})
	show_makeup_dialog(dialog, panel)
}


internal fun MainActivity.open_rag_original(id: String) {
	Thread {
		val original = runCatching { RagLibrary(applicationContext).use { it.original(id) } }.getOrNull()
		runOnUiThread {
			if (isDestroyed) return@runOnUiThread
			val opened = original != null && runCatching {
				val (name, file) = original
				val uri = androidx.core.content.FileProvider.getUriForFile(this, "$packageName.ragfiles", file)
				val type = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)) ?: "application/octet-stream"
				startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
			}.isSuccess
			if (!opened) android.widget.Toast.makeText(this, tr(this, "Original unavailable or no viewer installed", "Оригинал недоступен или нет приложения для просмотра", "Original indisponible ou lecteur absent"), android.widget.Toast.LENGTH_LONG).show()
		}
	}.start()
}


private fun MainActivity.open_embedding_consent(doc: RagDocument) {
	if (ai_chat_busy || ai_attachment_busy) return
	val config = AiStore(this).read()
	if (config == null || config.provider != AiProvider.OPENAI) {
		android.widget.Toast.makeText(this, tr(this, "This index currently requires a configured OpenAI API. Local FTS remains available.", "Для этого индекса пока нужен настроенный OpenAI API. Локальный FTS доступен без него.", "Cet index nécessite actuellement l’API OpenAI. FTS local reste disponible."), android.widget.Toast.LENGTH_LONG).show()
		return
	}
	Thread {
		val pending = runCatching { RagLibrary(applicationContext).use { it.pending_embeddings(doc.id) } }
		runOnUiThread {
			if (isDestroyed) return@runOnUiThread
			val hits = pending.getOrNull()
			if (hits == null || hits.isEmpty() || hits.size > RagVectors.max_passages) {
				android.widget.Toast.makeText(this, tr(this, "No pending passages, index limit reached, or read failed", "Нет новых фрагментов, превышен лимит индекса или ошибка чтения", "Aucun extrait, limite atteinte ou lecture échouée"), android.widget.Toast.LENGTH_LONG).show()
				return@runOnUiThread
			}
			val bytes = hits.sumOf { it.text.toByteArray(Charsets.UTF_8).size.toLong() }
			val (dialog, panel) = makeup_dialog(tr(this, "Consent to paid indexing", "Согласие на платную индексацию", "Consentement à l’indexation payante"))
			panel.addView(text("${doc.name}\nOpenAI · ${RagVectors.model}\n${hits.size} passages · $bytes UTF-8 bytes", 13f))
			panel.addView(text(tr(this, "All listed passages will be sent to OpenAI. Approximate upper estimate using bytes as tokens at the documented $0.02/M input tokens (2026-12-07):", "Все указанные фрагменты будут отправлены OpenAI. Приближённая верхняя оценка по UTF-8 байтам при опубликованной цене $0.02 за миллион входных токенов (2026-12-07):", "Tous les extraits indiqués seront envoyés à OpenAI. Estimation haute approximative par octets à $0.02/M jetons (2026-12-07) :") + " $" + String.format(java.util.Locale.ROOT, "%.6f", bytes * 0.02 / 1_000_000), 12f, muted))
			panel.addView(text(tr(this, "Actual cost depends on current pricing and tokenization. Partial batches already sent may be charged even if cancelled.", "Фактическая стоимость зависит от тарифа и токенизации. Уже отправленные пакеты могут тарифицироваться даже при отмене.", "Le coût réel dépend du tarif et de la tokenisation. Les lots déjà envoyés peuvent être facturés même après annulation."), 12f, muted))
			panel.addView(menu_command(tr(this, "Send and index", "Отправить и индексировать", "Envoyer et indexer")) {
				dialog.dismiss()
				val (progress, progress_panel) = makeup_dialog(tr(this, "Semantic indexing", "Векторная индексация", "Indexation vectorielle"))
				val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
				val status = text("0/${hits.size}", 13f)
				progress_panel.addView(status)
				progress_panel.addView(menu_command(tr(this, "Stop after current request", "Остановить после текущего запроса", "Arrêter après la requête en cours")) { cancelled.set(true); progress.dismiss() })
				progress.setOnDismissListener { cancelled.set(true) }
				show_makeup_dialog(progress, progress_panel)
				Thread {
					var done = 0
					val result = runCatching {
						for (batch in hits.chunked(RagVectors.batch_size)) {
							if (cancelled.get()) break
							val current = AiStore(applicationContext).read()
							check(current != null && current.provider == config.provider && current.api_key == config.api_key) { "Provider changed; confirm again" }
							val response = try { request_rag_embeddings(config, batch.map { it.text }) } catch (error: Exception) {
								AiUsage(applicationContext).record_embedding(null)
								throw error
							}
							AiUsage(applicationContext).record_embedding(response.input_tokens)
							RagLibrary(applicationContext).use { it.store_embeddings(batch, response.vectors) }
							done += batch.size
							val count = done
							runOnUiThread { if (!isDestroyed && progress.isShowing) status.text = "$count/${hits.size}" }
						}
					}
					runOnUiThread {
						if (isDestroyed || !progress.isShowing) return@runOnUiThread
						progress.dismiss()
						android.widget.Toast.makeText(this, if (result.isSuccess) "$done/${hits.size}" else "Embedding: ${result.exceptionOrNull()?.javaClass?.simpleName}; $done/${hits.size}", android.widget.Toast.LENGTH_LONG).show()
					}
				}.start()
			})
			panel.addView(menu_command(tr(this, "Cancel", "Отмена", "Annuler")) { dialog.dismiss() })
			show_makeup_dialog(dialog, panel)
		}
	}.start()
}
