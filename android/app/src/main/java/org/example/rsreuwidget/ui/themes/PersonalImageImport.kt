package org.example.rsreuwidget.ui

import android.app.Activity
import android.content.Intent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.tr
import kotlin.math.roundToInt

private const val personal_image_request = 6429

internal data class ImportedImage(val bitmap: Bitmap, val name: String)

internal fun MainActivity.pick_personal_image(pet: Boolean, on_result: (ImportedImage) -> Unit) {
	if (personal_image_callback != null) return
	personal_image_callback = on_result
	personal_image_pet = pet
	try {
		startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), personal_image_request)
	} catch (_: Exception) {
		personal_image_callback = null
		Toast.makeText(this, tr(this, "Image picker unavailable", "Не удалось открыть выбор изображения", "Sélecteur d’images indisponible"), Toast.LENGTH_SHORT).show()
	}
}

private fun decode_personal_image(context: Context, uri: Uri, pet: Boolean): ImportedImage {
	val resolver = context.contentResolver
	val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
	resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
	require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth <= 32768 && bounds.outHeight <= 32768)
	val limit = if (pet) 512 else 2048
	var sample = 1
	while (maxOf(bounds.outWidth, bounds.outHeight) / sample > limit * 2) sample *= 2
	val decoded = resolver.openInputStream(uri)?.use {
		BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
	} ?: error("Image cannot be decoded")
	val bitmap = try {
		val size = if (pet) 128 else limit
		val scale = minOf(size.toFloat() / decoded.width, size.toFloat() / decoded.height, if (pet) Float.MAX_VALUE else 1f)
		val width = (decoded.width * scale).roundToInt().coerceAtLeast(1)
		val height = (decoded.height * scale).roundToInt().coerceAtLeast(1)
		val output = Bitmap.createBitmap(if (pet) size else width, if (pet) size else height, Bitmap.Config.ARGB_8888)
		val left = (output.width - width) / 2f
		val top = if (pet) (output.height - height).toFloat() else 0f
		Canvas(output).drawBitmap(decoded, null, RectF(left, top, left + width, top + height), Paint().apply { isFilterBitmap = !pet })
		output
	} finally { decoded.recycle() }
	val name = runCatching {
		resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
	}.getOrNull()?.substringBeforeLast('.')?.filterNot { it.isISOControl() }?.trim()?.take(40).orEmpty()
	return ImportedImage(bitmap, name.ifBlank { "Custom pet" })
}

internal fun MainActivity.finish_personal_image(request: Int, result: Int, data: Intent?) {
	if (request != personal_image_request) return
	val callback = personal_image_callback ?: return
	val pet = personal_image_pet
	if (result != Activity.RESULT_OK || data?.data == null) { personal_image_callback = null; return }
	val uri = data.data ?: return
	val context = applicationContext
	Thread {
		val decoded = runCatching { decode_personal_image(context, uri, pet) }
		runOnUiThread {
			personal_image_callback = null
			if (isDestroyed || isFinishing) { decoded.getOrNull()?.bitmap?.recycle(); return@runOnUiThread }
			decoded.onSuccess(callback).onFailure {
				Toast.makeText(this, tr(this, "Could not read image", "Не удалось загрузить изображение", "Impossible de charger l’image"), Toast.LENGTH_SHORT).show()
			}
		}
	}.start()
}
