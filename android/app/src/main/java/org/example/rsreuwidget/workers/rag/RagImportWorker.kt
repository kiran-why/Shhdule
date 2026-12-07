package org.example.rsreuwidget.workers

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.example.rsreuwidget.ai.RagLibrary
import java.io.IOException
import java.util.Locale

class RagImportWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
	override fun doWork(): Result {
		val name = inputData.getString(KEY_NAME) ?: "Material"
		val document_id = inputData.getString(KEY_DOCUMENT)
		val uri = inputData.getString(KEY_URI)?.let(Uri::parse)
		val folder = inputData.getBoolean(KEY_FOLDER, false)
		var release_permission = false
		return try {
			check_running()
			setProgressAsync(workDataOf(KEY_NAME to name, KEY_STAGE to "Indexing"))
			val result = RagLibrary(applicationContext).use { library ->
				when {
					document_id != null -> { library.reindex(document_id) { isStopped }; "reindexed" }
					uri == null -> throw IOException("Missing source URI")
					folder -> import_folder(library, uri, name)
					else -> if (import_file(library, uri)) "imported" else "duplicate"
				}
			}
			check_running()
			release_permission = true
			Result.success(workDataOf(KEY_NAME to name, KEY_RESULT to result))
		} catch (error: Exception) {
			// Keep the SAF grant for an explicit retry. Already committed files are deduplicated.
			Result.failure(workDataOf(KEY_NAME to name, KEY_ERROR to (error.message ?: "Import failed").take(220)))
		} finally {
			if (release_permission && uri != null) runCatching { applicationContext.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
		}
	}

	private fun check_running() {
		if (isStopped) throw IOException("Indexing cancelled")
	}

	private fun import_file(library: RagLibrary, uri: Uri): Boolean = library.import_file(uri,
		inputData.getString(KEY_SUBJECT).orEmpty(), inputData.getString(KEY_CATEGORY).orEmpty(),
		inputData.getString(KEY_SEMESTER).orEmpty()) { isStopped }

	private fun import_folder(library: RagLibrary, tree: Uri, name: String): String {
		val resolver = applicationContext.contentResolver
		val pending = java.util.ArrayDeque<Pair<String, Int>>()
		pending.add(DocumentsContract.getTreeDocumentId(tree) to 0)
		val visited = HashSet<String>()
		var entries = 0
		var imported = 0
		var duplicates = 0
		var skipped = 0
		var failures = 0
		var first_error = ""
		while (pending.isNotEmpty()) {
			check_running()
			val (directory, depth) = pending.removeFirst()
			if (!visited.add(directory)) continue
			if (depth > 32) throw IOException("Folder depth exceeds 32; imported $imported files")
			val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, directory)
			val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
			resolver.query(children, columns, null, null, null)?.use { cursor ->
				while (cursor.moveToNext()) {
					check_running()
					if (++entries > 2000) throw IOException("Folder exceeds 2000 entries; imported $imported files. Select smaller subfolders.")
					val id = cursor.getString(0)
					val filename = cursor.getString(1).orEmpty()
					if (cursor.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) {
						pending.add(id to depth + 1)
						continue
					}
					if (filename.substringAfterLast('.', "").lowercase(Locale.ROOT) !in supported) { skipped++; continue }
					try {
						if (import_file(library, DocumentsContract.buildDocumentUriUsingTree(tree, id))) imported++ else duplicates++
					} catch (error: Exception) {
						check_running()
						failures++
						if (first_error.isEmpty()) first_error = error.message.orEmpty().take(100)
					}
					setProgressAsync(workDataOf(KEY_NAME to name, KEY_STAGE to "+$imported / =$duplicates / !$failures / -$skipped"))
				}
			} ?: throw IOException("Cannot read a selected directory; imported $imported files")
		}
		val summary = "+$imported / =$duplicates / !$failures / -$skipped"
		if (failures > 0) throw IOException("$summary · $first_error")
		return summary
	}

	companion object {
		private val supported = setOf("txt", "md", "csv", "docx", "pptx", "pdf", "png", "jpg", "jpeg", "webp")
		const val KEY_URI = "uri"
		const val KEY_NAME = "name"
		const val KEY_SUBJECT = "subject"
		const val KEY_CATEGORY = "category"
		const val KEY_SEMESTER = "semester"
		const val KEY_STAGE = "stage"
		const val KEY_RESULT = "result"
		const val KEY_ERROR = "error"
		const val KEY_FOLDER = "folder"
		const val KEY_DOCUMENT = "document"
	}
}
