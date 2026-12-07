package org.example.rsreuwidget.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.ai.AiDocx
import org.example.rsreuwidget.ai.AiMessage
import org.example.rsreuwidget.settings.tr
import java.io.OutputStream

private const val docx_request = 6430
private const val pdf_request = 6431

internal fun MainActivity.choose_ai_export(message: AiMessage) {
	val (dialog, panel) = makeup_dialog(tr(this, "Export response", "Экспорт ответа", "Exporter la réponse"))
	panel.addView(text(tr(this, "Save the answer as text in a real document. Markdown and LaTeX remain literal; no AI request is made.", "Сохрани ответ как текст в настоящем документе. Markdown и LaTeX остаются исходным текстом; запроса к AI нет.", "Enregistre la réponse dans un document réel. Markdown et LaTeX restent littéraux ; aucun appel IA."), 12f, muted))
	for ((format, request) in listOf("DOCX" to docx_request, "PDF" to pdf_request)) panel.addView(menu_command(format) {
		dialog.dismiss()
		ai_export_payload = buildString {
			append(message.content)
			if (message.sources.isNotEmpty()) {
				append("\n\n").append(tr(this@choose_ai_export, "Sources", "Источники", "Sources")).append('\n')
				for (source in message.sources) append("[L${source.label}] ${source.name} ${source.location}\n")
			}
			if (message.web_sources.isNotEmpty()) {
				append("\n\n").append(tr(this@choose_ai_export, "Web sources", "Веб-источники", "Sources web")).append('\n')
				for (source in message.web_sources) append("${source.title} ${source.url}\n")
			}
		}
		try {
			startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
				addCategory(Intent.CATEGORY_OPENABLE)
				type = if (request == pdf_request) "application/pdf" else "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
				putExtra(Intent.EXTRA_TITLE, "Shhdule-${message.created_at}.${format.lowercase(java.util.Locale.ROOT)}")
			}, request)
		} catch (_: Exception) {
			ai_export_payload = null
			Toast.makeText(this, tr(this, "No file picker available", "Нет приложения для сохранения файла", "Sélecteur de fichiers indisponible"), Toast.LENGTH_LONG).show()
		}
	})
	show_makeup_dialog(dialog, panel)
}

internal fun MainActivity.finish_ai_export(request: Int, result: Int, data: Intent?) {
	if (request != docx_request && request != pdf_request) return
	val payload = ai_export_payload
	ai_export_payload = null
	val uri = data?.data ?: return
	if (result != Activity.RESULT_OK) return
	Thread {
		val saved = runCatching {
			check(!payload.isNullOrBlank())
			// Generate before opening the selected destination to avoid partial files on rendering failure.
			val temp = java.io.File.createTempFile("shh-export-", ".tmp", cacheDir)
			try {
				temp.outputStream().use { if (request == pdf_request) write_answer_pdf(it, payload) else AiDocx.write(it, payload) }
				val stream = contentResolver.openOutputStream(uri, "wt") ?: error("No output stream")
				stream.use { target -> temp.inputStream().use { it.copyTo(target) } }
			} finally { temp.delete() }
		}.isSuccess
		runOnUiThread {
			if (!isDestroyed) Toast.makeText(this, if (saved) tr(this, "Document saved", "Документ сохранён", "Document enregistré") else tr(this, "Document export failed", "Ошибка экспорта документа", "Échec de l’exportation"), Toast.LENGTH_LONG).show()
		}
	}.start()
}

private fun write_answer_pdf(output: OutputStream, text: String) {
	val paint = TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; textSize = 11f }
	val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, 511).setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).build()
	val pdf = PdfDocument()
	try {
		var line = 0
		var page_number = 1
		while (line < layout.lineCount) {
			val start = layout.getLineTop(line)
			var end = line + 1
			while (end < layout.lineCount && layout.getLineTop(end + 1) - start <= 750) end++
			val height = layout.getLineTop(end) - start
			val page = pdf.startPage(PdfDocument.PageInfo.Builder(595, 842, page_number++).create())
			try {
				page.canvas.save()
				page.canvas.translate(42f, 42f - start)
				page.canvas.clipRect(0f, start.toFloat(), 511f, (start + height).toFloat())
				layout.draw(page.canvas)
				page.canvas.restore()
			} finally { pdf.finishPage(page) }
			line = end
		}
		pdf.writeTo(output)
	} finally { pdf.close() }
}
