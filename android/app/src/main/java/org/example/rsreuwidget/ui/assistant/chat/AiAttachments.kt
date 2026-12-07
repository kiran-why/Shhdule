package org.example.rsreuwidget.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Xml
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.ai.AiAttachment
import org.example.rsreuwidget.ai.RagPdf
import org.example.rsreuwidget.settings.tr
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

private const val ai_attachment_request_code = 6417
private const val max_attachment_count = 6
private const val max_attachment_bytes = 8 * 1024 * 1024
private const val max_file_bytes = 12 * 1024 * 1024
private const val max_pdf_bytes = 100L * 1024 * 1024
private const val max_pdf_text_chars = 400_000
private const val max_text_bytes = 160 * 1024
private const val max_image_bytes = 2 * 1024 * 1024



internal fun MainActivity.open_ai_attachment_picker() {
	val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
		type = "*/*"
		addCategory(Intent.CATEGORY_OPENABLE)
		putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
		putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
			"image/*", "application/pdf", "text/plain", "text/markdown", "text/csv", "application/json",
			"application/xml", "text/xml", "application/rtf", "text/rtf",
			"application/vnd.openxmlformats-officedocument.wordprocessingml.document",
			"application/vnd.openxmlformats-officedocument.presentationml.presentation"
		))
		addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
	}
	startActivityForResult(intent, ai_attachment_request_code)
}



internal fun MainActivity.finish_ai_attachment(request_code: Int, result_code: Int, data: Intent?) {
	if (request_code != ai_attachment_request_code || result_code != android.app.Activity.RESULT_OK || data == null) return
	val selected_uris = mutableListOf<Uri>()
	val clip = data.clipData
	if (clip != null) {
		for (index in 0 until clip.itemCount) clip.getItemAt(index)?.uri?.let { selected_uris.add(it) }
	} else data.data?.let { selected_uris.add(it) }
	val uris = selected_uris.distinct()
	if (uris.isEmpty()) return
	if (ai_pending_attachments.size >= max_attachment_count) {
		ai_attachment_error = tr(this, "The attachment limit is 6 files per message", "Можно прикрепить не больше 6 файлов к сообщению", "La limite est de 6 fichiers par message")
		render_schedule()
		return
	}
	val pending_attachments = ai_pending_attachments.toList()
	val pending_count = pending_attachments.size
	val pending_size = pending_attachments.sumOf { (it.data_base64?.length ?: 0) + (it.text_content?.length ?: 0) }
	ai_attachment_busy = true
	ai_attachment_error = ""
	render_schedule()
	Thread {
		val loaded = mutableListOf<AiAttachment>()
		var failure: String? = null
		try {
			for (uri in uris) {
				val remaining_count = max_attachment_count - pending_count - loaded.size
				if (remaining_count <= 0) break
				val next = read_ai_attachment(applicationContext, uri).take(remaining_count)
				val size = pending_size + (loaded + next).sumOf { (it.data_base64?.length ?: 0) + (it.text_content?.length ?: 0) }
				if (size > max_attachment_bytes) throw IOException("The combined attachments are too large. Keep them under 8 MB.")
				loaded.addAll(next)
			}
			if (loaded.isEmpty()) throw IOException("No supported files were selected")
		} catch (error: Exception) {
			failure = error.message?.take(220) ?: "Could not read the selected files"
		}
		runOnUiThread {
			ai_attachment_busy = false
			if (loaded.isNotEmpty()) ai_pending_attachments.addAll(loaded)
			if (failure != null) ai_attachment_error = attachment_error_text(failure.orEmpty())
			if (!isDestroyed && ai_open) {
				render_schedule()
				scroll.post { scroll.fullScroll(android.view.View.FOCUS_DOWN) }
			}
		}
	}.start()
}



internal fun read_ai_attachment(context: Context, uri: Uri): List<AiAttachment> {
	val resolver = context.contentResolver
	val name = attachment_name(context, uri)
	val mime = resolver.getType(uri)?.lowercase(Locale.ROOT) ?: mime_from_name(name)
	val size = runCatching { resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
		if (cursor.moveToFirst()) cursor.getLong(0) else null
	} }.getOrNull()
	val extension = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
	val size_limit: Long = if (mime == "application/pdf" || extension == "pdf") max_pdf_bytes else max_file_bytes.toLong()
	if (size != null && size > size_limit) throw IOException("The selected file is too large")
	return when {
		mime.startsWith("image/") || extension in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif") -> listOf(read_image_attachment(context, uri, name, mime))
		mime == "application/pdf" || extension == "pdf" -> listOf(read_pdf_attachment(context, uri, name))
		extension == "docx" || mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ->
			listOf(AiAttachment(name, "text/plain", text_content = read_office_text(context, uri, "word/document.xml")))
		extension == "pptx" || mime == "application/vnd.openxmlformats-officedocument.presentationml.presentation" ->
			listOf(AiAttachment(name, "text/plain", text_content = read_office_slides(context, uri)))
		mime.startsWith("text/") || mime == "application/rtf" || extension in setOf("txt", "md", "csv", "json", "xml", "log", "html", "htm", "rtf") ->
			listOf(AiAttachment(name, "text/plain", text_content = read_text_attachment(context, uri)))
		else -> throw IOException("Unsupported file type: $name. Use images, PDF, DOCX, PPTX, TXT, MD, CSV or JSON.")
	}
}



private fun attachment_name(context: Context, uri: Uri): String {
	val resolver = context.contentResolver
	return runCatching { resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
		if (cursor.moveToFirst()) cursor.getString(0) else null
	} }.getOrNull()?.takeIf { it.isNotBlank() }?.take(120) ?: "attachment"
}



private fun mime_from_name(name: String): String = when (name.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
	"jpg", "jpeg" -> "image/jpeg"
	"png" -> "image/png"
	"webp" -> "image/webp"
	"pdf" -> "application/pdf"
	"md" -> "text/markdown"
	"csv" -> "text/csv"
	"json" -> "application/json"
	"xml" -> "application/xml"
	"docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
	"pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
	else -> "application/octet-stream"
}



private fun read_bytes(context: Context, uri: Uri, limit: Int): ByteArray {
	val resolver = context.contentResolver
	val output = ByteArrayOutputStream()
	resolver.openInputStream(uri)?.use { input ->
		val buffer = ByteArray(8192)
		while (true) {
			val count = input.read(buffer)
			if (count < 0) break
			if (output.size() + count > limit) throw IOException("The selected file is too large")
			output.write(buffer, 0, count)
		}
	} ?: throw IOException("Could not open the selected file")
	return output.toByteArray()
}



private fun read_text_attachment(context: Context, uri: Uri): String {
	val bytes = read_bytes(context, uri, max_text_bytes)
	return try {
		val value = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").trim()
		if (value.isBlank()) throw IOException("The selected text file is empty")
		value
	} finally { bytes.fill(0) }
}



private fun read_image_attachment(context: Context, uri: Uri, name: String, mime: String): AiAttachment {
	val bytes = read_bytes(context, uri, max_file_bytes)
	try {
		val supported_mime = mime in setOf("image/jpeg", "image/png", "image/webp")
		val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
		BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
		if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("The selected image could not be decoded")
		if (supported_mime && bytes.size <= max_image_bytes && bounds.outWidth <= 1600 && bounds.outHeight <= 1600)
			return AiAttachment(name, mime, data_base64 = Base64.encodeToString(bytes, Base64.NO_WRAP))
		var sample = 1
		while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
		val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
			?: throw IOException("The selected image could not be decoded")
		try {
			val output = ByteArrayOutputStream()
			var quality = 88
			while (true) {
				output.reset()
				bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
				if (output.size() <= max_image_bytes || quality <= 72) break
				quality -= 8
			}
			if (output.size() > max_image_bytes) throw IOException("The image is too large after compression")
			return AiAttachment(name, "image/jpeg", data_base64 = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP))
		} finally { bitmap.recycle() }
	} finally { bytes.fill(0) }
}



private fun read_pdf_attachment(context: Context, uri: Uri, name: String): AiAttachment {
	val temporary = File.createTempFile("shh-ai-", ".pdf", context.cacheDir)
	try {
		val input = context.contentResolver.openInputStream(uri) ?: throw IOException("Could not open the PDF")
		input.use { source -> temporary.outputStream().use { target ->
			val buffer = ByteArray(65536)
			var total = 0L
			while (true) {
				val count = source.read(buffer)
				if (count < 0) break
				total += count
				if (total > max_pdf_bytes) throw IOException("The PDF exceeds 100 MB")
				target.write(buffer, 0, count)
			}
			target.fd.sync()
		} }

		val pages = RagPdf.extract(context, temporary)
		val content = buildString {
			for ((location, text) in pages) {
				if (isNotEmpty()) append("\n\n")
				append("[").append(location).append("]\n")
				if (text.isBlank()) append("[No readable text recognized on this page]")
				else append(text)
				if (length > max_pdf_text_chars) throw IOException("The PDF text exceeds the 400,000-character chat limit. Import it into the Study library or split the document.")
			}
		}
		return AiAttachment("$name · ${pages.size} ${tr(context, "pages", "стр.", "p.")}", "application/pdf", text_content = content)
	} finally {
		temporary.delete()
	}
}


private fun read_office_text(context: Context, uri: Uri, target: String): String = read_office_xml(context, uri) { entry -> entry == target }



private fun read_office_slides(context: Context, uri: Uri): String = read_office_xml(context, uri) { entry -> entry.matches(Regex("ppt/slides/slide[0-9]+\\.xml")) }



private fun read_office_xml(context: Context, uri: Uri, matches: (String) -> Boolean): String {
	val bytes = read_bytes(context, uri, max_file_bytes)
	try {
		val output = StringBuilder()
		ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
			while (true) {
				val entry = zip.nextEntry ?: break
				if (!entry.isDirectory && matches(entry.name)) {
					val xml = ByteArrayOutputStream()
					val buffer = ByteArray(4096)
					while (true) {
						val count = zip.read(buffer)
						if (count < 0) break
						if (xml.size() + count > 512 * 1024) throw IOException("The document contains too much text")
						xml.write(buffer, 0, count)
					}
					val parser = Xml.newPullParser()
					parser.setInput(ByteArrayInputStream(xml.toByteArray()), "UTF-8")
					while (parser.eventType != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
						if (parser.eventType == org.xmlpull.v1.XmlPullParser.TEXT) output.append(parser.text)
						else if (parser.eventType == org.xmlpull.v1.XmlPullParser.END_TAG && parser.name == "p") output.append('\n')
						parser.next()
					}
					output.append('\n')
					if (output.length > max_text_bytes) throw IOException("The document contains too much text")
				}
				zip.closeEntry()
			}
		}
		return output.toString().trim().takeIf { it.isNotBlank() } ?: throw IOException("No readable text was found in the document")
	} finally { bytes.fill(0) }
}



private fun MainActivity.attachment_error_text(message: String): String = when {
	message.contains("combined attachments", ignoreCase = true) -> tr(this, "The selected files are too large. Keep attachments under 8 MB in total.", "Файлы слишком большие. Общий размер вложений не должен превышать 8 МБ.", "Les fichiers sont trop volumineux. Les pièces jointes ne doivent pas dépasser 8 Mo au total.")
	message.contains("selected file is too large", ignoreCase = true) -> tr(this, message, "Файл превышает допустимый размер: 12 МБ для обычных файлов и 100 МБ для PDF.", "Le fichier dépasse la taille autorisée : 12 Mo pour les fichiers ordinaires et 100 Mo pour les PDF.")
	message.contains("PDF exceeds 100 MB", ignoreCase = true) -> tr(this, message, "Размер PDF превышает 100 МБ.", "Le PDF dépasse 100 Mo.")
	message.startsWith("Unsupported file type", ignoreCase = true) -> tr(this, message, "Формат не поддерживается: $message", "Format non pris en charge : $message")
	message.contains("initialize local OCR", ignoreCase = true) || message.contains("OCR library unavailable", ignoreCase = true) -> tr(this, message, "Не удалось запустить локальное распознавание текста.", "Impossible de démarrer la reconnaissance locale.")
	message.contains("no readable text after OCR", ignoreCase = true) -> tr(this, message, "Не удалось распознать читаемый текст PDF.", "Aucun texte PDF lisible après OCR.")
	message.contains("400,000-character", ignoreCase = true) -> tr(this, message, "Текст PDF слишком большой для одного запроса. Импортируй документ в Учебную базу или раздели его на части.", "Le texte PDF est trop volumineux pour une seule requête. Importez-le dans la base d’étude ou divisez le document.")
	message.contains("could not open", ignoreCase = true) -> tr(this, message, "Не удалось открыть файл: $message", "Impossible d’ouvrir le fichier : $message")
	else -> tr(this, message, "Не удалось добавить вложение: $message", "Impossible d’ajouter la pièce jointe : $message")
}
