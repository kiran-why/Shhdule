package org.example.rsreuwidget.ai

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.IOException

internal object RagPdf {
	fun extract(context: Context, file: File, stopped: () -> Boolean = { false }): List<Pair<String, String>> {
		val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
		val renderer = try { PdfRenderer(descriptor) } catch (error: Exception) {
			descriptor.close()
			throw error
		}
		var ocr: RagOcr? = null
		try {
			return renderer.use { pdf ->
				var total = 0L
				val sections = mutableListOf<Pair<String, String>>()
				for (index in 0 until pdf.pageCount) {
					if (stopped()) throw IOException("Indexing cancelled")
					pdf.openPage(index).use { page ->
						val layer = if (Build.VERSION.SDK_INT >= 35) page_text(page) else ""
						val text = if (layer.isNotBlank()) layer else {
							val engine = ocr ?: RagOcr(context).also { ocr = it }
							engine.page(page, stopped)
						}
						total += text.length
						if (total > 8L * 1024 * 1024) throw IOException("Extracted PDF text exceeds the indexing limit")
						val location = "page ${index + 1}" + if (layer.isBlank()) " (OCR)" else ""
						sections.add(location to text)
					}
				}
				if (sections.none { it.second.isNotBlank() }) throw IOException("PDF has no readable text after OCR")
				sections
			}
		} finally { ocr?.close() }
	}

	@android.annotation.TargetApi(35)
	private fun page_text(page: PdfRenderer.Page): String = page.textContents.joinToString("\n") { it.text }.trim()
}
