package org.example.rsreuwidget.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.widget.RemoteViews
import org.example.rsreuwidget.R
import org.example.rsreuwidget.pets.available_extra_pets
import org.example.rsreuwidget.pets.load
import org.example.rsreuwidget.settings.cat_choice
import org.example.rsreuwidget.settings.cats_enabled
import org.example.rsreuwidget.settings.resolved_cat_choice
import org.example.rsreuwidget.settings.widget_pets_enabled
import org.example.rsreuwidget.themes.ScheduleTheme
import org.example.rsreuwidget.themes.schedule_theme

private val dino_sprite = listOf("00000011110", "00000011111", "00000011101", "00000011111", "10000011100", "11000111100", "11111111110", "01111111000", "00111111000", "00011110000", "00010100000", "00010100000")

private data class PetSheet(val bitmap: Bitmap, val width: Int, val height: Int, val top: Int = 0, val frames: Int = bitmap.width / width)



private fun dino_sheet(color: Int): PetSheet {
	val bitmap = Bitmap.createBitmap(22, 12, Bitmap.Config.ARGB_8888)
	for (frame in 0..1) for ((y, row) in dino_sprite.withIndex()) for ((x, bit) in row.withIndex()) {
		if (bit == '1' && !(y == 11 && (x == 3) == (frame == 0))) bitmap.setPixel(frame * 11 + x, y, color)
	}
	return PetSheet(bitmap, 11, 12)
}



private fun pet_sheets(context: Context): Map<String, PetSheet> {
	val theme = schedule_theme(context)
	val saved = cat_choice(context)
	val choice = if (saved == 0 && theme.name == "DESERT") 16 else resolved_cat_choice(saved, theme == ScheduleTheme.SOFTPAW)
	return when (choice) {
		16 -> {
			val walking = dino_sheet(theme.primary)
			mapOf("idle" to walking.copy(frames = 1), "walk" to walking)
		}
		7 -> {
			val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.cat_softpaw) ?: return emptyMap()
			mapOf("idle" to PetSheet(bitmap, 32, 32, 0, 4),
				"walk" to PetSheet(bitmap, 32, 32, 7 * 32, 6),
				"rest" to PetSheet(bitmap, 32, 32, 6 * 32, 4),
				"lick" to PetSheet(bitmap, 32, 32, 2 * 32, 4),
				"stretch" to PetSheet(bitmap, 32, 32, 5 * 32, 8))
		}
		in 1..6 -> mapOf("idle" to "idle", "walk" to "walk", "lay" to "laying", "rest" to "sleep_two",
			"lick" to "licking_one", "stretch" to "stretch").mapNotNull { (action, file) ->
			val bitmap = runCatching { context.assets.open("pets/cat_${choice}/$file.png").use { BitmapFactory.decodeStream(it) } }.getOrNull()
			bitmap?.let { action to PetSheet(it, 36, 24) }
		}.toMap()
		else -> {
			val pet = available_extra_pets(context).firstOrNull { it.id == choice } ?: return emptyMap()
			listOf("idle", "walk", "rest").mapNotNull { action ->
				pet.load(context, action)?.let { action to PetSheet(it, pet.cell, pet.cell) }
			}.toMap()
		}
	}.filterValues { it.frames > 0 && it.frames <= it.bitmap.width / it.width && it.top + it.height <= it.bitmap.height }
}



private fun visible_bounds(sheets: Collection<PetSheet>): Rect {
	val bounds = Rect()
	for (sheet in sheets) for (frame in 0 until sheet.frames) for (y in 0 until sheet.height) for (x in 0 until sheet.width) {
		if (sheet.bitmap.getPixel(frame * sheet.width + x, sheet.top + y) ushr 24 == 0) continue
		bounds.union(x, y, x + 1, y + 1)
	}
	return bounds
}



private data class Pose(val action: String, val age: Int, val position: Float, val direction: Int)

// RemoteViews cannot run CatMotion. A closed, low-speed sequence uses the same
// poses as CatView, with long stationary periods and no jump at the loop boundary.
private fun pose_at(index: Int, first: Float, second: Float): Pose {
	val direction = if (second > first) 1 else -1
	return when (index) {
		in 0..17 -> Pose("idle", index, first, direction)
		in 18..29 -> Pose("walk", index - 18, first + (second - first) * (index - 17) / 12f, direction)
		in 30..34 -> Pose("lay", index - 30, second, direction)
		in 35..65 -> Pose("rest", index - 35, second, direction)
		in 66..70 -> Pose("rise", index - 66, second, direction)
		in 71..80 -> Pose("idle", index - 71, second, -direction)
		in 81..92 -> Pose("walk", index - 81, second + (first - second) * (index - 80) / 12f, -direction)
		else -> Pose("idle", index - 93, first, direction)
	}
}



private data class RenderedPose(val sheet: PetSheet, val frame: Int, val x: Int, val direction: Int)

internal fun bind_widget_pet(context: Context, views: RemoteViews, width: Int, compact: Boolean): Boolean {
	views.setViewVisibility(R.id.widget_pet_host, android.view.View.GONE)
	views.removeAllViews(R.id.widget_pet_host)
	if (!widget_pets_enabled(context) || !cats_enabled(context) || width < (if (compact) 160 else 220)) return false
	val sheets = pet_sheets(context)
	val idle = sheets["idle"] ?: return false
	val bounds = visible_bounds(sheets.values)
	if (bounds.isEmpty) return false
	val strip_width = (if (compact) (width - 64) * 3 / 5 else (width - 16) * 2 / 5).coerceAtLeast(1)
	val strip_height = if (compact) 18 else 24
	val pet_height = if (compact) 12 else 19
	// Bound bitmap allocation even on resizable tablet widgets.
	val bitmap_width = strip_width.coerceAtMost(128)
	val bitmap_height = (strip_height * bitmap_width / strip_width).coerceAtLeast(1)
	val draw_height = (pet_height * bitmap_width / strip_width).coerceIn(1, bitmap_height)
	val pet_width = (bounds.width() * draw_height / bounds.height()).coerceIn(1, (bitmap_width / 2).coerceAtLeast(1))
	val animation = RemoteViews(context.packageName, R.layout.widget_pet_animation)
	val paint = Paint().apply { isFilterBitmap = false; isAntiAlias = false }
	val cache = mutableMapOf<RenderedPose, Bitmap>()
	val random = kotlin.random.Random.Default
	val a = random.nextFloat() * 0.15f + 0.12f
	val b = random.nextFloat() * 0.15f + 0.65f
	val first = if (random.nextBoolean()) a else b
	val second = if (first == a) b else a
	// Keep RemoteViews compact: sample the full pose cycle into the documented 16-frame strip.
	for (frame_index in 0 until 16) {
		val timeline_index = frame_index * 99 / 15
		val pose = pose_at(timeline_index, first, second)
		val sheet = when (pose.action) {
			"rise" -> sheets["lay"] ?: idle
			"lay" -> sheets["lay"] ?: idle
			else -> sheets[pose.action] ?: idle
		}
		val frame = when {
			pose.action == "rise" && "lay" in sheets -> (sheet.frames - 1 - pose.age * sheet.frames / 5).coerceAtLeast(0)
			pose.action == "lay" && "lay" in sheets -> (pose.age * sheet.frames / 5).coerceAtMost(sheet.frames - 1)
			else -> pose.age % sheet.frames
		}
		val x = ((bitmap_width - pet_width) * pose.position).toInt()
		val key = RenderedPose(sheet, frame, x, pose.direction)
		val bitmap = cache.getOrPut(key) {
			val source_x = frame * sheet.width
			val source = Rect(source_x + bounds.left, sheet.top + bounds.top, source_x + bounds.right, sheet.top + bounds.bottom)
			val target = Rect(x, bitmap_height - draw_height, x + pet_width, bitmap_height)
			Bitmap.createBitmap(bitmap_width, bitmap_height, Bitmap.Config.ARGB_8888).also {
				val canvas = Canvas(it)
				if (pose.direction < 0) canvas.scale(-1f, 1f, target.exactCenterX(), target.exactCenterY())
				canvas.drawBitmap(sheet.bitmap, source, target, paint)
			}
		}
		val child = RemoteViews(context.packageName, R.layout.widget_pet_frame)
		child.setImageViewBitmap(R.id.widget_pet_image, bitmap)
		animation.addView(R.id.widget_pet_flipper, child)
	}
	views.addView(R.id.widget_pet_host, animation)
	views.setViewVisibility(R.id.widget_pet_host, android.view.View.VISIBLE)
	return true
}
