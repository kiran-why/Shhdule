package org.example.rsreuwidget.pets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import org.example.rsreuwidget.settings.preferences
import java.io.File

internal const val custom_pet_start = 1000
private const val custom_pet_prefix = "custom_pet_name_"

internal fun custom_pet_file(context: Context, id: Int): File = File(File(context.filesDir, "custom-pets"), "$id.png")

internal fun custom_pets(context: Context): List<ExtraPet> = preferences(context).all.mapNotNull { (key, value) ->
	if (!key.startsWith(custom_pet_prefix)) return@mapNotNull null
	val id = key.removePrefix(custom_pet_prefix).toIntOrNull() ?: return@mapNotNull null
	val name = value as? String ?: return@mapNotNull null
	if (id < custom_pet_start || !custom_pet_file(context, id).isFile) return@mapNotNull null
	ExtraPet(id, name, "custom_$id", 128)
}.sortedBy { it.id }

internal fun is_custom_pet(id: Int): Boolean = id >= custom_pet_start

@Synchronized
internal fun store_custom_pet(context: Context, name: String, bitmap: Bitmap): Int {
	require(bitmap.width == 128 && bitmap.height == 128)
	val prefs = preferences(context)
	val id = maxOf(custom_pet_start, prefs.getInt("next_custom_pet_id", custom_pet_start), (custom_pets(context).maxOfOrNull { it.id } ?: (custom_pet_start - 1)) + 1)
	check(id < Int.MAX_VALUE)
	val file = custom_pet_file(context, id)
	check(file.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
	try {
		file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
		check(prefs.edit().putString("$custom_pet_prefix$id", name.trim().take(40).ifBlank { "Custom pet" })
			.putInt("next_custom_pet_id", id + 1).commit())
	} catch (error: Exception) { file.delete(); throw error }
	return id
}

internal fun delete_custom_pet(context: Context, id: Int): Boolean {
	if (!is_custom_pet(id)) return false
	val prefs = preferences(context)
	val editor = prefs.edit().remove("$custom_pet_prefix$id")
	if (prefs.getInt("cat_choice", 0) == id) editor.putInt("cat_choice", 0)
	if (!editor.commit()) return false
	custom_pet_file(context, id).delete()
	return true
}
