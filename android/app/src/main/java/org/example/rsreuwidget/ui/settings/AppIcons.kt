package org.example.rsreuwidget.ui

import android.app.Activity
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
import android.widget.ImageView
import android.widget.LinearLayout
import android.view.Gravity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.settings.preferences
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val icon_import_request = 220
private const val icon_export_request = 221
private const val rsreu_icon_url = "https://rasp.rsreu.ru/img/favicon.png"
private val launcher_aliases = listOf("Default", "Softpaw", "Terminal")
private val launcher_resources = listOf(R.mipmap.shhdule_original, R.mipmap.shhdule_softpaw, R.mipmap.shhdule_terminal)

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



private fun MainActivity.launcher_component(name: String) = ComponentName(packageName, "$packageName.Launcher$name")

private fun MainActivity.launcher_enabled(name: String): Boolean {
	val state = packageManager.getComponentEnabledSetting(launcher_component(name))
	return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
		(state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && name == "Default")
}



private fun MainActivity.active_launcher_icon(): Int {
	val saved = preferences(this).getString("launcher_alias", null)
	val selected = saved?.let { launcher_aliases.indexOf(it) } ?: -1
	if (selected >= 0 && launcher_enabled(launcher_aliases[selected])) return selected
	return launcher_aliases.indexOfFirst { launcher_enabled(it) }.coerceAtLeast(0)
}



private fun MainActivity.apply_launcher_icon(name: String) {
	require(name in launcher_aliases)
	val ordered = listOf(name) + launcher_aliases.filterNot { it == name }
	val changes = ordered.mapNotNull { alias ->
		if (launcher_enabled(alias) == (alias == name)) null else launcher_component(alias) to
			if (alias == name) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
	}
	if (changes.isEmpty()) return
	val batch_applied = android.os.Build.VERSION.SDK_INT >= 33 && runCatching {
		packageManager.setComponentEnabledSettings(changes.map { (component, state) ->
			PackageManager.ComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
		})
	}.isSuccess
	if (!batch_applied) {
		// Enable the replacement before disabling any existing launcher entry.
		packageManager.setComponentEnabledSetting(launcher_component(name), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
		check(launcher_enabled(name))
		for (alias in launcher_aliases.filterNot { it == name }) if (launcher_enabled(alias))
			packageManager.setComponentEnabledSetting(launcher_component(alias), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
	}
	check(launcher_enabled(name))
}



internal fun MainActivity.restore_launcher_icon() {
	val prefs = preferences(this)
	val name = prefs.getString("launcher_alias", null)?.takeIf { it in launcher_aliases }
		?: launcher_aliases[active_launcher_icon()]
	runCatching { apply_launcher_icon(name) }.onSuccess {
		if (!prefs.contains("launcher_alias")) prefs.edit().putString("launcher_alias", name).apply()
	}.onFailure { android.util.Log.w("Shhdule", "Could not restore launcher alias", it) }
}



private fun MainActivity.launcher_icon_labels(): List<String> = listOf(
	tr(this, "Original", "Оригинал", "Original"), "Softpaw", "Terminal"
)



internal fun MainActivity.app_icon_picker(): LinearLayout {
	val labels = launcher_icon_labels()
	val resources = launcher_resources
	val preview = ImageView(this).apply {
		scaleType = ImageView.ScaleType.FIT_CENTER
		setPadding(dp(4), dp(4), dp(4), dp(4))
		contentDescription = tr(this@app_icon_picker, "Current app icon preview", "Предпросмотр значка приложения", "Aperçu de l’icône")
	}
	val field = dropdown_field("")
	fun refresh() {
		val index = active_launcher_icon()
		preview.setImageResource(resources[index])
		(preview.drawable as? android.graphics.drawable.BitmapDrawable)?.isFilterBitmap = false
		field.text = action_label("${labels[index]}  ${collapse_marker(this, false)}")
	}
	field.setOnClickListener { choose_app_icon { refresh() } }
	val container = LinearLayout(this).apply {
		orientation = LinearLayout.HORIZONTAL
		gravity = Gravity.CENTER_VERTICAL
		addView(preview, LinearLayout.LayoutParams(dp(48), dp(48)))
		addView(field, LinearLayout.LayoutParams(0, dp(44), 1f).apply { marginStart = dp(8) })
	}
	refresh()
	return container
}



private fun MainActivity.select_launcher_icon(name: String): Boolean {
	val result = runCatching {
		apply_launcher_icon(name)
		preferences(this).edit().putString("launcher_alias", name).apply()
	}
	Toast.makeText(this, if (result.isSuccess) tr(this,"Icon changed; launcher may take a moment", "Значок изменён; лаунчер может обновиться не сразу", "Icône modifiée ; actualisation du lanceur en attente") else tr(this,"Icon change failed; try creating a shortcut","Не удалось сменить значок; попробуйте создать ярлык","Échec du changement ; essayez un raccourci"),Toast.LENGTH_LONG).show()
	return result.isSuccess
}


private fun MainActivity.confirm_icon_preview(bitmap: Bitmap, id: String) {
	val (dialog, panel) = makeup_dialog(tr(this, "Icon preview", "Предпросмотр значка", "Aperçu de l’icône"))
	panel.addView(ImageView(this).apply {
		setImageBitmap(bitmap)
		scaleType = ImageView.ScaleType.FIT_CENTER
		contentDescription = tr(this@confirm_icon_preview, "Shortcut icon", "Значок ярлыка", "Icône du raccourci")
	}, LinearLayout.LayoutParams(dp(96), dp(96)).apply { gravity = Gravity.CENTER_HORIZONTAL })
	panel.addView(command(tr(this, "Create shortcut", "Создать ярлык", "Créer le raccourci")) {
		dialog.dismiss()
		pin_icon(id, Icon.createWithBitmap(bitmap))
	})
	show_makeup_dialog(dialog, panel)
}



@Suppress("DEPRECATION")
internal fun MainActivity.choose_app_icon(on_changed: () -> Unit = {}) {
	val choices = launcher_icon_labels() + listOf(tr(this, "RSREU (shortcut, online)", "РГРТУ (ярлык, онлайн)", "RSREU (raccourci, en ligne)"),
		tr(this,"Custom image (shortcut)","Своё изображение (ярлык)","Image personnalisée (raccourci)"),
		tr(this,"Saved custom shortcut","Сохранённый свой ярлык","Raccourci personnalisé enregistré"),
		tr(this,"Export/share custom PNG","Экспорт/поделиться PNG","Exporter/partager PNG"),
		tr(this,"Create shortcut with built-in icon","Создать ярлык со встроенным значком","Créer un raccourci avec une icône intégrée"))
	val (dialog, panel) = makeup_dialog(tr(this,"App icon / shortcuts","Значок приложения / ярлыки","Icône / raccourcis"))
	val selected = active_launcher_icon()
	val resources = launcher_resources
	val saved_preview = custom_icon(this).takeIf { it.isFile }?.let { BitmapFactory.decodeFile(it.path) }
	for ((choice, label) in choices.withIndex()) {
		val active = choice == selected
		val entry = row()
		if (choice < resources.size || choice == 5 && saved_preview != null) {
			entry.addView(ImageView(this).apply {
				if (choice < resources.size) setImageResource(resources[choice]) else setImageBitmap(saved_preview)
				scaleType = ImageView.ScaleType.FIT_CENTER
				setPadding(dp(4), dp(4), dp(4), dp(4))
			}, LinearLayout.LayoutParams(dp(52), dp(52)))
		}
		val button = command(label, active = active) {
			dialog.dismiss()
			when (choice) {
			in launcher_aliases.indices -> {
				if (select_launcher_icon(launcher_aliases[choice])) on_changed()
			}
			3 -> {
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
					runOnUiThread { if (!isDestroyed && !isFinishing) result.onSuccess { confirm_icon_preview(it, "rsreu") }
						.onFailure { Toast.makeText(this,"RSREU icon unavailable",Toast.LENGTH_SHORT).show() } }
				}.start()
			}
			4 -> runCatching { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), icon_import_request) }
			5 -> custom_icon(this).takeIf { it.isFile }?.let { file -> BitmapFactory.decodeFile(file.path)?.let { confirm_icon_preview(it, "custom") } }
				?: Toast.makeText(this,"Choose an image first",Toast.LENGTH_SHORT).show()
			6 -> if (custom_icon(this).isFile) runCatching {
				startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).setType("image/png").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"shhdule-icon.png"), icon_export_request)
			} else Toast.makeText(this,"Choose an image first",Toast.LENGTH_SHORT).show()
			7 -> {
				val (picker, options) = makeup_dialog(tr(this, "Shortcut icon", "Значок ярлыка", "Icône du raccourci"))
				for ((index, name) in launcher_icon_labels().withIndex()) options.addView(command(name) {
					picker.dismiss()
					pin_icon("builtin-${launcher_aliases[index]}", Icon.createWithResource(this, launcher_resources[index]))
				})
				show_makeup_dialog(picker, options)
			}
			else -> Unit
		}
		}
		button.gravity = Gravity.CENTER_VERTICAL
		button.setTextColor(if (active) palette.primary else muted)
		if (active) button.setTypeface(display_font, android.graphics.Typeface.BOLD)
		entry.addView(button, LinearLayout.LayoutParams(0, -2, 1f))
		entry.setOnClickListener { button.performClick() }
		panel.addView(entry)
	}
	show_makeup_dialog(dialog, panel)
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
			runOnUiThread { if (!isDestroyed && !isFinishing) decoded.onSuccess { confirm_icon_preview(it, "custom") }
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
