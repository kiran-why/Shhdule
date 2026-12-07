package org.example.rsreuwidget.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.Closeable
import java.io.File
import java.io.IOException
import kotlin.math.sqrt

internal class RagOcr(context: Context) : Closeable {
	private val engine: TessBaseAPI

	init {
		val root = File(context.filesDir, "rag_ocr_v1")
		synchronized(model_lock) {
			val directory = File(root, "tessdata")
			check(directory.isDirectory || directory.mkdirs())
			for (language in listOf("rus", "eng")) {
				val name = "$language.traineddata"
				val target = File(directory, name)
				if (target.isFile && target.length() > 0) continue
				val temporary = File(directory, "$name.tmp")
				try {
					context.assets.open("ocr/$name").use { input -> temporary.outputStream().use { output -> input.copyTo(output); output.fd.sync() } }
					check(temporary.renameTo(target))
				} finally { temporary.delete() }
			}
		}
		val api = try { TessBaseAPI() } catch (error: LinkageError) { throw IOException("Local OCR library unavailable", error) }
		try {
			if (!api.init(root.absolutePath, "rus+eng", TessBaseAPI.OEM_LSTM_ONLY)) throw IOException("Could not initialize local OCR")
		} catch (error: Exception) { api.recycle(); throw error }
		api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_AUTO)
		engine = api
	}

	fun recognize(bitmap: Bitmap, stopped: () -> Boolean): String {
		if (stopped()) throw IOException("Indexing cancelled")
		engine.setImage(bitmap)
		val result = engine.getUTF8Text().orEmpty().trim()
		engine.clear()
		if (stopped()) throw IOException("Indexing cancelled")
		return result
	}

	fun page(page: PdfRenderer.Page, stopped: () -> Boolean): String {
		val scale = minOf(3.0, 2600.0 / maxOf(page.width, page.height), sqrt(4_000_000.0 / (page.width.toDouble() * page.height)))
		val bitmap = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
		try {
			bitmap.eraseColor(Color.WHITE)
			page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
			return recognize(bitmap, stopped)
		} finally { bitmap.recycle() }
	}

	fun image(file: File, stopped: () -> Boolean): String {
		val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
		BitmapFactory.decodeFile(file.absolutePath, bounds)
		if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Invalid image")
		var sample = 1
		while (bounds.outWidth.toLong() / sample * (bounds.outHeight.toLong() / sample) > 4_000_000 || maxOf(bounds.outWidth, bounds.outHeight) / sample > 3000) sample *= 2
		val bitmap = BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }) ?: throw IOException("Could not decode image")
		try { return recognize(bitmap, stopped) } finally { bitmap.recycle() }
	}

	override fun close() { engine.recycle() }

	companion object { private val model_lock = Any() }
}
