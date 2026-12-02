package org.example.rsreuwidget.ui

import org.example.rsreuwidget.settings.version_is_newer

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.net.HttpURLConnection
import java.net.URL
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.tr
import org.json.JSONObject

private const val releases = "https://github.com/kiran-why/shh-schedule/releases"

@Suppress("DEPRECATION")
internal fun MainActivity.check_for_updates(manual: Boolean) {
	val prefs = getSharedPreferences("release_checks", android.content.Context.MODE_PRIVATE)
	if (!manual && (!preferences(this).getBoolean("check_updates", false) || System.currentTimeMillis() - prefs.getLong("last_attempt", 0L) < 86400000L)) return
	prefs.edit().putLong("last_attempt", System.currentTimeMillis()).apply()
	val current = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
	browse_executor.execute {
		val result = runCatching {
			val connection = URL("https://api.github.com/repos/kiran-why/shh-schedule/releases/latest").openConnection() as HttpURLConnection
			try {
				connection.connectTimeout = 10000; connection.readTimeout = 10000
				connection.setRequestProperty("Accept", "application/vnd.github+json")
				connection.setRequestProperty("User-Agent", "shh-schedule/$current")
				val json = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
				json.getString("tag_name")
			} finally { connection.disconnect() }
		}
		runOnUiThread {
			if (isDestroyed || isFinishing || !foreground) return@runOnUiThread
			result.onSuccess { tag ->
				if (version_is_newer(tag, current)) {
					val (dialog, panel) = makeup_dialog(tr(this, "Update available: $tag", "Доступно обновление: $tag", "Mise à jour disponible : $tag"))
					panel.addView(text(tr(this, "Download the signed APK from GitHub Releases.", "Скачайте подписанный APK из GitHub Releases.", "Téléchargez l’APK signé depuis GitHub Releases.")))
					panel.addView(command(tr(this, "Open Releases", "Открыть Releases", "Ouvrir Releases")) {
						dialog.dismiss()
						runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(releases))) }
					})
					panel.addView(command(tr(this, "Close", "Закрыть", "Fermer")) { dialog.dismiss() })
					show_makeup_dialog(dialog, panel)
				} else if (manual) Toast.makeText(this, tr(this, "No newer stable release", "Новых стабильных версий нет", "Aucune nouvelle version stable"), Toast.LENGTH_SHORT).show()
			}.onFailure { if (manual) Toast.makeText(this, tr(this, "Could not check updates", "Не удалось проверить обновления", "Impossible de vérifier les mises à jour"), Toast.LENGTH_SHORT).show() }
		}
	}
}
