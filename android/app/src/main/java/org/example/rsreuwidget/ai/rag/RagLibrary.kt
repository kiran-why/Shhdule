package org.example.rsreuwidget.ai

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipFile

internal data class RagDocument(val id: String, val name: String, val subject: String, val category: String, val semester: String, val indexed: Boolean = true, val size: Long = 0, val error: String = "", val family: String? = null, val version: Int = 0)
internal data class RagHit(val name: String, val location: String, val text: String, val subject: String, val doc_id: String = "", val passage_id: Long = 0)

internal class RagLibrary(context: Context) : SQLiteOpenHelper(context.applicationContext, "shh_rag_v1.db", null, 3) {
	private val app = context.applicationContext
	private val originals = File(app.filesDir, "rag_originals")

	override fun onCreate(db: SQLiteDatabase) {
		db.execSQL("CREATE TABLE documents (id TEXT PRIMARY KEY, hash TEXT UNIQUE NOT NULL, name TEXT NOT NULL, subject TEXT NOT NULL, category TEXT NOT NULL, semester TEXT NOT NULL, created INTEGER NOT NULL, deleted INTEGER, indexed INTEGER NOT NULL DEFAULT 1, index_error TEXT NOT NULL DEFAULT '', family TEXT, version_order INTEGER NOT NULL DEFAULT 0)")
		db.execSQL("CREATE VIRTUAL TABLE passages USING fts4(doc_id, name, location, body, tokenize=unicode61)")
		create_vectors(db)
		create_purge_queue(db)
	}

	override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
		if (oldVersion < 2) {
			db.execSQL("ALTER TABLE documents ADD COLUMN indexed INTEGER NOT NULL DEFAULT 1")
			db.execSQL("ALTER TABLE documents ADD COLUMN index_error TEXT NOT NULL DEFAULT ''")
			db.execSQL("ALTER TABLE documents ADD COLUMN family TEXT")
			db.execSQL("ALTER TABLE documents ADD COLUMN version_order INTEGER NOT NULL DEFAULT 0")
			create_vectors(db)
		}
		if (oldVersion < 3) create_purge_queue(db)
	}

	private fun create_purge_queue(db: SQLiteDatabase) {
		db.execSQL("CREATE TABLE pending_purge (id TEXT PRIMARY KEY)")
	}

	private fun create_vectors(db: SQLiteDatabase) {
		db.execSQL("CREATE TABLE vectors (passage_id INTEGER NOT NULL, doc_id TEXT NOT NULL, model TEXT NOT NULL, data BLOB NOT NULL, PRIMARY KEY(passage_id,model))")
	}

	fun pending_embeddings(id: String): List<RagHit> = readableDatabase.rawQuery(
		"SELECT p.rowid,p.name,p.location,p.body,d.subject,d.id FROM passages p JOIN documents d ON d.id=p.doc_id WHERE d.id=? AND d.deleted IS NULL AND d.indexed=1 AND NOT EXISTS (SELECT 1 FROM vectors v WHERE v.passage_id=p.rowid AND v.doc_id=d.id AND v.model=?) LIMIT ${RagVectors.max_passages + 1}", arrayOf(id, RagVectors.index_key)
	).use { cursor -> buildList {
		while (cursor.moveToNext()) add(RagHit(cursor.getString(1), cursor.getString(2), cursor.getString(3), cursor.getString(4), cursor.getString(5), cursor.getLong(0)))
	} }

	fun store_embeddings(hits: List<RagHit>, vectors: List<FloatArray>) = synchronized(import_lock) {
		require(hits.size == vectors.size)
		val db = writableDatabase
		db.beginTransaction()
		try {
			for ((index, hit) in hits.withIndex()) {
				// Rowids may be reused after a reindex. Match the exact input and original before saving.
				val exists = db.rawQuery("SELECT 1 FROM passages p JOIN documents d ON d.id=p.doc_id WHERE p.rowid=? AND p.doc_id=? AND p.body=? AND d.deleted IS NULL AND d.indexed=1", arrayOf(hit.passage_id.toString(), hit.doc_id, hit.text)).use { it.moveToFirst() }
				if (!exists) throw IOException("Material changed during embedding")
				db.insertWithOnConflict("vectors", null, ContentValues().apply { put("passage_id", hit.passage_id); put("doc_id", hit.doc_id); put("model", RagVectors.index_key); put("data", RagVectors.encode(vectors[index])) }, SQLiteDatabase.CONFLICT_REPLACE).also { check(it != -1L) }
			}
			db.setTransactionSuccessful()
		} finally { db.endTransaction() }
	}

	fun has_embeddings(): Boolean = readableDatabase.rawQuery("SELECT 1 FROM vectors v JOIN documents d ON v.doc_id=d.id WHERE v.model=? AND d.deleted IS NULL AND d.indexed=1 LIMIT 1", arrayOf(RagVectors.index_key)).use { it.moveToFirst() }

	fun semantic_search(query: FloatArray, limit: Int = 20): List<RagHit> {
		val scores = mutableListOf<Pair<Double, RagHit>>()
		val sql = "SELECT p.rowid,p.name,p.location,p.body,d.subject,d.id,v.data FROM vectors v JOIN passages p ON p.rowid=v.passage_id AND p.doc_id=v.doc_id JOIN documents d ON d.id=p.doc_id WHERE v.model=? AND d.deleted IS NULL AND d.indexed=1 AND (d.family IS NULL OR NOT EXISTS (SELECT 1 FROM documents n WHERE n.family=d.family AND n.version_order>d.version_order AND n.indexed=1 AND n.deleted IS NULL))"
		readableDatabase.rawQuery(sql, arrayOf(RagVectors.index_key)).use { cursor ->
			while (cursor.moveToNext()) {
				val vector = RagVectors.decode(cursor.getBlob(6)) ?: continue
				val score = RagVectors.similarity(query, vector)
				if (score < 0.25) continue
				val hit = RagHit(cursor.getString(1), cursor.getString(2), cursor.getString(3), cursor.getString(4), cursor.getString(5), cursor.getLong(0))
				scores.add(score to hit)
				if (scores.size > limit * 2) { scores.sortByDescending { it.first }; scores.subList(limit, scores.size).clear() }
			}
		}
		return scores.sortedByDescending { it.first }.take(limit).map { it.second }
	}

	fun documents(trash: Boolean = false): List<RagDocument> = readableDatabase.rawQuery(
		"SELECT id,name,subject,category,semester,indexed,index_error,family,version_order FROM documents WHERE deleted IS ${if (trash) "NOT NULL" else "NULL"} ORDER BY created DESC", null
	).use { cursor -> buildList {
		while (cursor.moveToNext()) add(RagDocument(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3), cursor.getString(4), cursor.getInt(5) != 0, File(originals, cursor.getString(0)).length(), cursor.getString(6), if (cursor.isNull(7)) null else cursor.getString(7), cursor.getInt(8)))
	} }

	fun set_deleted(id: String, deleted: Boolean) = synchronized(import_lock) {
		val values = ContentValues().apply { if (deleted) put("deleted", System.currentTimeMillis()) else putNull("deleted") }
		check(writableDatabase.update("documents", values, "id=?", arrayOf(id)) == 1)
	}


	// Commit database removal and a durable cleanup marker before unlinking the original.
	fun purge_trash(cutoff: Long, only_id: String? = null): Int = synchronized(import_lock) {
		val db = writableDatabase
		val ids = mutableListOf<String>()
		db.beginTransaction()
		try {
			val filter = "deleted IS NOT NULL AND deleted<=?" + if (only_id != null) " AND id=?" else ""
			val args = if (only_id == null) arrayOf(cutoff.toString()) else arrayOf(cutoff.toString(), only_id)
			db.rawQuery("SELECT id FROM documents WHERE $filter", args).use { cursor ->
				while (cursor.moveToNext()) ids.add(cursor.getString(0))
			}
			for (id in ids) {
				db.insertOrThrow("pending_purge", null, ContentValues().apply { put("id", id) })
				db.delete("vectors", "doc_id=?", arrayOf(id))
				db.delete("passages", "doc_id=?", arrayOf(id))
				check(db.delete("documents", "id=?", arrayOf(id)) == 1)
			}
			db.setTransactionSuccessful()
		} finally { db.endTransaction() }
		val pending = db.rawQuery("SELECT id FROM pending_purge", null).use { cursor ->
			buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
		}
		for (id in pending) {
			if (!runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)) throw IOException("Invalid cleanup ID")
			val file = File(originals, id)
			if (file.exists() && !file.delete()) throw IOException("Original cleanup pending")
			db.delete("pending_purge", "id=?", arrayOf(id))
		}
		ids.size
	}

	private fun check_running(stopped: () -> Boolean) {
		if (stopped()) throw IOException("Indexing cancelled")
	}

	fun import_file(uri: Uri, subject: String, category: String, semester: String, stopped: () -> Boolean = { false }): Boolean = synchronized(import_lock) {
		check_running(stopped)
		val name = app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
			if (it.moveToFirst()) it.getString(0) else null
		}?.take(240) ?: throw IOException("File name unavailable")
		val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
		if (extension !in setOf("txt", "md", "csv", "docx", "pptx", "pdf", "png", "jpg", "jpeg", "webp")) throw IOException("Unsupported format: $name")
		if (!originals.isDirectory && !originals.mkdirs()) throw IOException("Cannot create material storage")
		val id = UUID.randomUUID().toString()
		val file = File(originals, id)
		var committed = false
		try {
			val digest = MessageDigest.getInstance("SHA-256")
			val input = app.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $name")
			input.use { source -> file.outputStream().use { target ->
				val buffer = ByteArray(65536)
				var total = 0L
				while (true) {
					check_running(stopped)
					val count = source.read(buffer)
					if (count < 0) break
					total += count
					if (total > 100L * 1024 * 1024) throw IOException("File exceeds 100 MB")
					digest.update(buffer, 0, count)
					target.write(buffer, 0, count)
				}
				target.fd.sync()
			} }
			val hash = digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
			val db = writableDatabase
			val existing = db.rawQuery("SELECT id,indexed,deleted FROM documents WHERE hash=?", arrayOf(hash)).use {
				if (it.moveToFirst()) Triple(it.getString(0), it.getInt(1) != 0, it.isNull(2)) else null
			}
			if (existing != null) {
				if (!existing.second && existing.third) { reindex(existing.first, stopped); return@synchronized true }
				return@synchronized false
			}
			val extracted = runCatching { extract(file, extension, stopped).also { sections ->
				if (sections.none { it.second.isNotBlank() }) throw IOException("No readable text")
			} }
			check_running(stopped)
			val sections = extracted.getOrDefault(emptyList())
			db.beginTransaction()
			try {
				db.insertOrThrow("documents", null, ContentValues().apply {
					put("id", id); put("hash", hash); put("name", name); put("subject", subject.take(160))
					put("category", category.take(80)); put("semester", semester.take(40)); put("created", System.currentTimeMillis())
					put("indexed", if (extracted.isSuccess) 1 else 0); put("index_error", extracted.exceptionOrNull()?.message.orEmpty().take(220))
				})
				for ((location, text) in sections) for (chunk in RagText.chunks(text)) {
					check_running(stopped)
					db.insertOrThrow("passages", null, ContentValues().apply {
						put("doc_id", id); put("name", name); put("location", location); put("body", chunk)
					})
				}
				check_running(stopped)
				db.setTransactionSuccessful()
			} finally { db.endTransaction() }
			committed = true
			if (extracted.isFailure) throw IOException("Original saved; indexing failed: ${extracted.exceptionOrNull()?.message.orEmpty()}")
			true
		} finally { if (!committed) file.delete() }
	}

	fun search(query: String, limit: Int = 6, subject: String = "", category: String = "", semester: String = ""): List<RagHit> {
		val match = RagText.match(query)
		if (match.isBlank()) return emptyList()
		val conditions = mutableListOf("passages MATCH ?", "d.deleted IS NULL", "d.indexed=1", "(d.family IS NULL OR NOT EXISTS (SELECT 1 FROM documents newer WHERE newer.family=d.family AND newer.version_order>d.version_order AND newer.indexed=1 AND newer.deleted IS NULL))")
		val args = mutableListOf(match)
		for ((column, value) in listOf("subject" to subject, "category" to category, "semester" to semester)) {
			if (value.isBlank()) continue
			conditions.add("d.$column = ?")
			args.add(value)
		}
		val candidates = linkedMapOf<Long, RagHit>()
		val sql = "SELECT p.rowid,p.name,p.location,p.body,d.subject,d.id FROM passages p JOIN documents d ON d.id=p.doc_id WHERE ${conditions.joinToString(" AND ")} LIMIT 300"
		val strict = RagText.match(query, require_all = true)
		for (expression in listOf(strict, match).distinct()) {
			args[0] = expression
			readableDatabase.rawQuery(sql, args.toTypedArray()).use { cursor ->
				while (cursor.moveToNext()) candidates.putIfAbsent(cursor.getLong(0), RagHit(cursor.getString(1), cursor.getString(2), cursor.getString(3), cursor.getString(4), cursor.getString(5), cursor.getLong(0)))
			}
		}
		return candidates.values.map { it to RagText.score(query, it.name, it.text, it.subject) }.filter { it.second > 0 }
			.sortedByDescending { it.second }.map { it.first }.distinctBy { Triple(it.doc_id, it.location, it.text) }.take(limit.coerceIn(1, 20))
	}

	// Only explicit user confirmation creates a version family; names and dates do not establish a relationship.
	fun link_new_version(id: String, previous_id: String) = synchronized(import_lock) {
		require(id != previous_id)
		val db = writableDatabase
		db.beginTransaction()
		try {
			val previous_family = db.rawQuery("SELECT family FROM documents WHERE id=? AND deleted IS NULL", arrayOf(previous_id)).use {
				if (!it.moveToFirst()) throw IOException("Previous material unavailable")
				if (it.isNull(0)) null else it.getString(0)
			}
			val family = previous_family ?: previous_id
			if (previous_family == null) check(db.update("documents", ContentValues().apply { put("family", family); put("version_order", 1) }, "id=?", arrayOf(previous_id)) == 1)
			val next = db.rawQuery("SELECT MAX(version_order) FROM documents WHERE family=?", arrayOf(family)).use { it.moveToFirst(); it.getInt(0) + 1 }
			check(db.update("documents", ContentValues().apply { put("family", family); put("version_order", next) }, "id=? AND family IS NULL AND deleted IS NULL", arrayOf(id)) == 1)
			db.setTransactionSuccessful()
		} finally { db.endTransaction() }
	}

	fun unlink_version(id: String) = synchronized(import_lock) {
		check(writableDatabase.update("documents", ContentValues().apply { putNull("family"); put("version_order", 0) }, "id=? AND deleted IS NULL", arrayOf(id)) == 1)
	}

	fun original(id: String): Pair<String, File>? {
		if (!runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)) return null
		val name = readableDatabase.rawQuery("SELECT name FROM documents WHERE id=? AND deleted IS NULL", arrayOf(id)).use {
			if (!it.moveToFirst()) return null
			it.getString(0)
		}
		val file = File(originals, id)
		return if (file.isFile) name to file else null
	}

	fun update_metadata(id: String, subject: String, category: String, semester: String) {
		val values = ContentValues().apply { put("subject", subject.take(160)); put("category", category.take(80)); put("semester", semester.take(40)) }
		check(writableDatabase.update("documents", values, "id=?", arrayOf(id)) == 1)
	}

	fun reindex(id: String, stopped: () -> Boolean = { false }) = synchronized(import_lock) {
		check_running(stopped)
		val db = writableDatabase
		val name = db.rawQuery("SELECT name FROM documents WHERE id=? AND deleted IS NULL", arrayOf(id)).use {
			if (!it.moveToFirst()) throw IOException("Material unavailable")
			it.getString(0)
		}
		val sections = extract(File(originals, id), name.substringAfterLast('.', "").lowercase(Locale.ROOT), stopped)
		check_running(stopped)
		if (sections.none { it.second.isNotBlank() }) throw IOException("No readable text")
		db.beginTransaction()
		try {
			db.delete("vectors", "doc_id=?", arrayOf(id))
			db.delete("passages", "doc_id=?", arrayOf(id))
			for ((location, text) in sections) for (chunk in RagText.chunks(text)) {
				check_running(stopped)
				db.insertOrThrow("passages", null, ContentValues().apply {
					put("doc_id", id); put("name", name); put("location", location); put("body", chunk)
				})
			}
			check(db.update("documents", ContentValues().apply { put("indexed", 1); put("index_error", "") }, "id=? AND deleted IS NULL", arrayOf(id)) == 1)
			check_running(stopped)
			db.setTransactionSuccessful()
		} finally { db.endTransaction() }
	}

	private fun extract(file: File, extension: String, stopped: () -> Boolean): List<Pair<String, String>> {
		if (extension == "pdf") return RagPdf.extract(app, file, stopped)
		if (extension in setOf("png", "jpg", "jpeg", "webp")) return RagOcr(app).use { listOf("image (OCR)" to it.image(file, stopped)) }
		if (extension in setOf("txt", "md", "csv")) {
			return listOf("" to file.inputStream().use { read_limited(it, 8 * 1024 * 1024, stopped).toString(Charsets.UTF_8).removePrefix("\uFEFF") })
		}
		return ZipFile(file).use { zip ->
			val entries = zip.entries().asSequence().filter { entry -> !entry.isDirectory &&
				if (extension == "docx") entry.name == "word/document.xml" else entry.name.matches(Regex("ppt/slides/slide[0-9]+\\.xml"))
			}.take(1001).toList()
			if (entries.size > 1000) throw IOException("Too many document sections")
			var remaining = 32 * 1024 * 1024
			entries.sortedBy { it.name.substringAfterLast("slide").substringBefore('.').toIntOrNull() ?: 0 }.map { entry ->
				val bytes = zip.getInputStream(entry).use { read_limited(it, minOf(remaining, 4 * 1024 * 1024), stopped) }
				remaining -= bytes.size
				val parser = Xml.newPullParser()
				parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
				parser.setInput(bytes.inputStream(), null)
				val output = StringBuilder()
				var in_text = false
				while (parser.eventType != XmlPullParser.END_DOCUMENT) {
					check_running(stopped)
					when (parser.eventType) {
						XmlPullParser.START_TAG -> if (parser.name.substringAfter(':') == "t") in_text = true
						XmlPullParser.TEXT -> if (in_text) output.append(parser.text)
						XmlPullParser.END_TAG -> when (parser.name.substringAfter(':')) { "t" -> in_text = false; "p", "tr" -> output.append('\n'); "tc" -> output.append('\t') }
					}
					parser.next()
				}
				val location = if (extension == "pptx") "slide ${entry.name.substringAfterLast("slide").substringBefore('.')}" else ""
				location to output.toString()
			}
		}
	}

	private fun read_limited(input: InputStream, limit: Int, stopped: () -> Boolean): ByteArray {
		val output = java.io.ByteArrayOutputStream()
		val buffer = ByteArray(8192)
		while (true) {
			check_running(stopped)
			val count = input.read(buffer)
			if (count < 0) break
			if (count > limit - output.size()) throw IOException("Extracted text exceeds the current indexing limit")
			output.write(buffer, 0, count)
		}
		return output.toByteArray()
	}

	companion object { private val import_lock = Any() }
}
