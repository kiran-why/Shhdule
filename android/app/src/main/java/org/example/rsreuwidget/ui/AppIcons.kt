package org.example.rsreuwidget.ui

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.ComponentName
import android.content.pm.PackageManager
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.widget.Toast
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.tr
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val icon_import_request = 220
private const val icon_export_request = 221
private const val rsreu_icon_url = "https://rasp.rsreu.ru/img/favicon.png"

private fun custom_icon(context: Context) = File(context.filesDir, "custom-launcher-icon.png")



private fun decode_icon(input: InputStream): Bitmap {
	val data = input.use {
		val output = java.io.ByteArrayOutputStream()
		val buffer = ByteArray(8192)
		while (true) {
			val count = it.read(buffer)
			if (count < 0) break
			require(output.size() + count <= 2 * 1024 * 1024) { "Image exceeds 2 MiB" }
			output.write(buffer, 0, count)
		}
		output.toByteArray()
	}
	val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
	BitmapFactory.decodeByteArray(data, 0, data.size, bounds)
	require(bounds.outWidth in 1..8192 && bounds.outHeight in 1..8192) { "Invalid image dimensions" }
	var sample = 1
	while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 512) sample *= 2
	val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: error("Invalid image")
	val scale = minOf(1f, 256f / maxOf(bitmap.width, bitmap.height))
	return if (scale == 1f) bitmap else Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true)
}



private fun MainActivity.pin_icon(id: String, icon: Icon) {
	val manager = getSystemService(ShortcutManager::class.java)
	val success = runCatching {
		if (manager == null || !manager.isRequestPinShortcutSupported) false else {
			val shortcut = ShortcutInfo.Builder(this, "shhdule-icon-$id").setShortLabel("Shhdule")
				.setIcon(icon).setIntent(Intent(Intent.ACTION_VIEW, null, this, MainActivity::class.java)).build()
			if (manager.pinnedShortcuts.any { it.id == shortcut.id }) manager.updateShortcuts(listOf(shortcut))
			else manager.requestPinShortcut(shortcut, null)
		}
	}.getOrDefault(false)
	if (!success) Toast.makeText(this,tr(this,"Launcher rejected shortcut","Лаунчер не поддерживает ярлык","Raccourci refusé"),Toast.LENGTH_SHORT).show()
}



private fun MainActivity.select_launcher_icon(softpaw: Boolean) {
	val selected = ComponentName(packageName, "$packageName.Launcher${if (softpaw) "Softpaw" else "Default"}")
	val previous = ComponentName(packageName, "$packageName.Launcher${if (softpaw) "Default" else "Softpaw"}")
	val result = runCatching {
		// Enable the new launcher entry first; MainActivity stays enabled for widgets.
		packageManager.setComponentEnabledSetting(selected, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
		packageManager.setComponentEnabledSetting(previous, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
	}
	Toast.makeText(this, if (result.isSuccess) tr(this,"Icon changed; launcher may take a moment", "Значок изменён; лаунчер может обновиться не сразу", "Icône modifiée ; actualisation du lanceur en attente") else tr(this,"Icon change failed","Не удалось сменить значок","Échec du changement d’icône"),Toast.LENGTH_LONG).show()
}



@Suppress("DEPRECATION")
internal fun MainActivity.choose_app_icon() {
	val choices = arrayOf(tr(this,"Original","Оригинал","Original"), "Softpaw", "RSREU (shortcut, online)",
		tr(this,"Choose custom image","Выбрать своё изображение","Choisir une image"),
		tr(this,"Use saved custom icon","Использовать свой значок","Utiliser l’icône enregistrée"),
		tr(this,"Export/share custom PNG","Экспорт/поделиться PNG","Exporter/partager PNG"))
	AlertDialog.Builder(this).setTitle(tr(this,"App icon / shortcuts","Значок приложения / ярлыки","Icône / raccourcis"))
		.setItems(choices) { _, choice -> when (choice) {
			0 -> select_launcher_icon(false)
			1 -> select_launcher_icon(true)
			2 -> {
				Toast.makeText(this,"Loading RSREU icon…",Toast.LENGTH_SHORT).show()
				Thread {
					val result = runCatching {
						val connection = URL(rsreu_icon_url).openConnection() as HttpURLConnection
						try {
							connection.connectTimeout = 5000; connection.readTimeout = 5000; connection.instanceFollowRedirects = false
							require(connection.responseCode == 200)
							decode_icon(connection.inputStream)
						} finally { connection.disconnect() }
					}
					runOnUiThread { if (!isDestroyed && !isFinishing) result.onSuccess { pin_icon("rsreu", Icon.createWithBitmap(it)) }
						.onFailure { Toast.makeText(this,"RSREU icon unavailable",Toast.LENGTH_SHORT).show() } }
				}.start()
			}
			3 -> runCatching { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), icon_import_request) }
			4 -> custom_icon(this).takeIf { it.isFile }?.let { file -> BitmapFactory.decodeFile(file.path)?.let { pin_icon("custom", Icon.createWithBitmap(it)) } }
				?: Toast.makeText(this,"Choose an image first",Toast.LENGTH_SHORT).show()
			5 -> if (custom_icon(this).isFile) runCatching {
				startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("image/png").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"shhdule-icon.png"), icon_export_request)
			} else Toast.makeText(this,"Choose an image first",Toast.LENGTH_SHORT).show()
			else -> Unit
		} }.setNegativeButton(android.R.string.cancel,null).show()
}



internal fun MainActivity.finish_icon_action(request: Int, result: Int, data: Intent?) {
	if (request !in listOf(icon_import_request, icon_export_request) || result != Activity.RESULT_OK) return
	val uri = data?.data ?: return
	if (request == icon_import_request) {
		val app = applicationContext
		Thread {
			val decoded = runCatching {
				val bitmap = decode_icon(app.contentResolver.openInputStream(uri) ?: error("No image"))
				val file = android.util.AtomicFile(custom_icon(app))
				val output = file.startWrite()
				try { require(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)); file.finishWrite(output) }
				catch (error: Exception) { file.failWrite(output); throw error }
				bitmap
			}
			runOnUiThread { if (!isDestroyed && !isFinishing) decoded.onSuccess { pin_icon("custom", Icon.createWithBitmap(it)) }
				.onFailure { Toast.makeText(this,"Invalid image",Toast.LENGTH_SHORT).show() } }
		}.start()
	} else {
		val success = runCatching { contentResolver.openOutputStream(uri)?.use { out -> custom_icon(this).inputStream().use { it.copyTo(out) } } ?: error("No output") }.isSuccess
		if (success) {
			val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
			send.clipData = android.content.ClipData.newRawUri("Shhdule icon", uri)
			runCatching { startActivity(Intent.createChooser(send, null)) }
		} else Toast.makeText(this,"Export failed",Toast.LENGTH_SHORT).show()
	}
}
