package org.example.rsreuwidget.themes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import java.io.File
import java.util.UUID

internal fun valid_background_id(id: String): Boolean = runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)

private fun background_file(context: Context, id: String): File {
	require(valid_background_id(id))
	return File(File(context.filesDir, "theme-backgrounds"), "$id.png")
}

internal fun store_background(context: Context, bitmap: Bitmap): String {
	val id = UUID.randomUUID().toString()
	val file = background_file(context, id)
	check(file.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
	try {
		file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
	} catch (error: Exception) { file.delete(); throw error }
	return id
}

internal fun remove_unused_background(context: Context, id: String) {
	if (theme_choices(context).any { it.second.background_image == id || id in it.second.custom_icons.values }) return
	if (valid_background_id(id)) background_file(context, id).delete()
}

private val background_cache = android.util.LruCache<String, Bitmap>(1)

internal fun custom_background(context: Context, id: String?, color: Int): Drawable? {
	if (id == null || !valid_background_id(id)) return null
	val file = background_file(context, id)
	if (!file.isFile) return null
	val bitmap = background_cache.get(id) ?: runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()?.also { background_cache.put(id, it) } ?: return null
	return CenterCropBackground(bitmap, color)
}

private class CenterCropBackground(private val bitmap: Bitmap, private val color: Int) : Drawable() {
	private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
	private val target = RectF()
	override fun draw(canvas: Canvas) {
		val scale = maxOf(bounds.width().toFloat() / bitmap.width, bounds.height().toFloat() / bitmap.height)
		val width = bitmap.width * scale
		val height = bitmap.height * scale
		val left = bounds.exactCenterX() - width / 2f
		val top = bounds.exactCenterY() - height / 2f
		target.set(left, top, left + width, top + height)
		canvas.save()
		canvas.clipRect(bounds)
		canvas.drawColor(color)
		canvas.drawBitmap(bitmap, null, target, paint)
		canvas.restore()
	}
	override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
	override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter; invalidateSelf() }
	@Suppress("DEPRECATION") override fun getOpacity() = PixelFormat.TRANSLUCENT
}


// Use a small, aspect-preserving bitmap for each imported icon.
private val icon_cache = android.util.LruCache<String, Bitmap>(24)

internal fun store_theme_icon(context: Context, bitmap: Bitmap): String {
	val scale = minOf(128f / bitmap.width, 128f / bitmap.height, 1f)
	val small = Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1),
		(bitmap.height * scale).toInt().coerceAtLeast(1), false)
	return try { store_background(context, small) } finally { if (small !== bitmap) small.recycle() }
}

internal fun custom_theme_icon(context: Context, id: String?, size: Int): android.graphics.drawable.BitmapDrawable? {
	if (id == null || !valid_background_id(id)) return null
	val file = background_file(context, id)
	if (!file.isFile) return null
	val source = icon_cache.get(id) ?: BitmapFactory.decodeFile(file.absolutePath)?.also { icon_cache.put(id, it) } ?: return null
	val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
	val scale = minOf(size.toFloat() / source.width, size.toFloat() / source.height)
	val width = source.width * scale
	val height = source.height * scale
	val left = (size - width) / 2
	val top = (size - height) / 2
	Canvas(bitmap).drawBitmap(source, null, RectF(left, top, left + width, top + height), Paint().apply { isFilterBitmap = false })
	bitmap.density = context.resources.displayMetrics.densityDpi
	return android.graphics.drawable.BitmapDrawable(context.resources, bitmap).apply { isFilterBitmap = false }
}
