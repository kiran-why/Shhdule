package org.example.rsreuwidget.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.settings.preferences
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.settings.version_is_newer
import org.json.JSONArray
import org.json.JSONObject

private const val releases_api = "https://api.github.com/repos/kiran-why/shh-schedule/releases"

private class ReleaseError(val status: Int) : IOException()

private fun release_request(path: String): String {
	val connection = URL(releases_api + path).openConnection() as HttpURLConnection
	try {
		connection.connectTimeout = 10000
		connection.readTimeout = 10000
		connection.useCaches = false
		connection.setRequestProperty("Accept", "application/vnd.github+json")
		connection.setRequestProperty("User-Agent", "Shhdule")
		connection.setRequestProperty("Cache-Control", "no-cache")
		connection.setRequestProperty("Pragma", "no-cache")
		if (connection.responseCode != 200) throw ReleaseError(connection.responseCode)
		return connection.inputStream.bufferedReader().use { it.readText() }
	} finally {
		connection.disconnect()
	}
}

private fun latest_release(): String = try {
	JSONObject(release_request("/latest")).getString("tag_name")
} catch (error: ReleaseError) {
	if (error.status != 404) throw error
	""
}

private fun fetch_releases(latest: String): JSONObject {
	val list = JSONArray()
	var page = 1
	do {
		val batch = JSONArray(release_request("?per_page=100&page=$page"))
		for (i in 0 until batch.length()) {
			val source = batch.getJSONObject(i)
			if (source.optBoolean("draft")) continue
			val assets = source.getJSONArray("assets")
			val apks = JSONArray()
			for (j in 0 until assets.length()) {
				val asset = assets.getJSONObject(j)
				if (asset.getString("name").endsWith(".apk", true)) apks.put(JSONObject()
					.put("name", asset.getString("name")).put("size", asset.optLong("size", -1))
					.put("url", asset.getString("browser_download_url")))
			}
			list.put(JSONObject().put("tag", source.getString("tag_name"))
				.put("date", source.optString("published_at"))
				.put("name", source.optString("name"))
				.put("preview", source.optBoolean("prerelease")).put("apks", apks))
		}
		page++
	} while (batch.length() == 100)
	return JSONObject().put("latest", latest).put("list", list)
}

@Suppress("DEPRECATION")
internal fun MainActivity.check_for_updates(manual: Boolean) {
	val prefs = getSharedPreferences("release_checks", android.content.Context.MODE_PRIVATE)
	val current = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
	if (!manual) {
		if (!preferences(this).getBoolean("check_updates", true) || System.currentTimeMillis() - prefs.getLong("last_attempt", 0L) < 86400000L) return
		prefs.edit().putLong("last_attempt", System.currentTimeMillis()).apply()
		browse_executor.execute {
			val latest = runCatching { latest_release() }.getOrNull() ?: return@execute
			if (version_is_newer(latest, current)) runOnUiThread {
				if (isDestroyed || isFinishing || !foreground || !preferences(this).getBoolean("check_updates", true)) {
					prefs.edit().remove("last_attempt").apply()
					return@runOnUiThread
				}
				val (notice, body) = makeup_dialog(tr(this, "Update available", "Доступно обновление", "Mise à jour disponible"))
				body.addView(text(tr(this, "Installed: $current\nLatest stable: $latest", "Установлена: $current\nНовая стабильная версия: $latest", "Installée : $current\nDernière stable : $latest")))
				body.addView(command(tr(this, "Open release manager", "Открыть менеджер версий", "Ouvrir les versions")) {
					notice.dismiss()
					check_for_updates(true)
				})
				body.addView(command(tr(this, "Later", "Позже", "Plus tard")) { notice.dismiss() })
				show_makeup_dialog(notice, body)
			}
		}
		return
	}
	val (dialog, panel) = makeup_dialog(tr(this, "Releases", "Менеджер версий", "Versions"))
	panel.addView(text(tr(this, "To update without losing data, install an APK signed with the same key. A debug APK cannot replace a release APK signed with a different key (or vice versa).",
		"Для обновления без потери данных нужен APK с той же подписью. Debug и release с разными ключами несовместимы.",
		"Pour conserver les données, installez un APK signé avec la même clé."), 12f, muted))
	val status = text(tr(this, "Loading releases…", "Загрузка релизов…", "Chargement des versions…"), 13f, muted)
	panel.addView(status)
	val refresh = page_action_icon(PageAction.REFRESH, tr(this, "Refresh list", "Обновить список", "Actualiser la liste")) { }
	panel.addView(refresh, android.widget.LinearLayout.LayoutParams(-1, dp(44)))
	val releases = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL }
	panel.addView(releases)
	var expanded = false
	fun display(data: JSONObject) {
		releases.removeAllViews()
		val list = data.getJSONArray("list")
		val items = List(list.length()) { list.getJSONObject(it) }.distinctBy { it.getString("tag") }
			.sortedByDescending { it.optString("date") }
		val latest = items.find { it.getString("tag") == data.optString("latest") && !it.getBoolean("preview") }
		val stable = items.find { it !== latest && !it.getBoolean("preview") &&
			(latest == null || it.optString("date") <= latest.optString("date")) }
		fun add_release(item: JSONObject, badge: String?) {
			val tag = item.getString("tag")
			val title = item.optString("name").ifBlank { tag }
			val labels = mutableListOf<String>()
			if (badge != null) labels.add(badge)
			else if (item.getBoolean("preview")) labels.add(tr(this, "Pre-release", "Предрелиз", "Préversion"))
			if (tag.removePrefix("v") == current.removePrefix("v")) labels.add(tr(this, "Installed", "Установлена", "Installée"))
			val line = row()
			line.gravity = android.view.Gravity.CENTER_VERTICAL
			line.addView(text(listOf(title, tag).joinToString(" · ") + if (labels.isNotEmpty()) " · " + labels.joinToString(" · ") else "", 14f, if (item === latest) palette.accent else palette.primary),
				android.widget.LinearLayout.LayoutParams(0, -2, 1f))
			releases.addView(line)
			val apks = item.getJSONArray("apks")
			if (apks.length() == 0) line.addView(text(tr(this, "No APK", "Без APK", "Sans APK"), 12f, muted))
			for (i in 0 until apks.length()) {
				val apk = apks.getJSONObject(i)
				val single = apks.length() == 1
				val button = command(if (single) "APK" else apk.getString("name")) {
					if (version_is_newer(current, tag)) {
						Toast.makeText(this, tr(this, "This version is older than the installed one", "Эта версия старее установленной", "Cette version est antérieure à la version installée"), Toast.LENGTH_LONG).show()
						return@command
					}
					try {
						startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apk.getString("url"))))
					} catch (_: android.content.ActivityNotFoundException) {
						Toast.makeText(this, tr(this, "No browser available", "Браузер недоступен", "Aucun navigateur disponible"), Toast.LENGTH_SHORT).show()
					}
				}
				button.contentDescription = tr(this, "Download", "Скачать", "Télécharger") + " " + apk.getString("name")
				button.minWidth = dp(44)
				(if (single) line else releases).addView(button)
			}
		}
		if (items.isEmpty()) releases.addView(text(tr(this, "No releases", "Релизов нет", "Aucune version")))
		latest?.let { add_release(it, tr(this, "Latest", "Последний", "Dernière")) }
		stable?.let { add_release(it, tr(this, "Stable", "Стабильный", "Stable")) }
		val others = items.filter { it !== latest && it !== stable }
		if (others.isNotEmpty()) {
			val label = tr(this, "Other versions", "Другие версии", "Autres versions")
			releases.addView(command("$label  ${collapse_marker(this, expanded)}") {
				expanded = !expanded
				display(data)
			})
			if (expanded) others.forEach { add_release(it, null) }
		}
	}
	show_makeup_dialog(dialog, panel)
	val cached = prefs.getString("release_list", null)?.let { runCatching { JSONObject(it) }.getOrNull() }
	if (cached != null) display(cached)
	fun load() {
		status.visibility = android.view.View.VISIBLE
		status.text = tr(this, "Loading releases…", "Загрузка релизов…", "Chargement des versions…")
		browse_executor.execute {
			val result = runCatching { fetch_releases(latest_release()) }
			result.onSuccess { prefs.edit().putString("release_list", it.toString()).apply() }
			runOnUiThread {
				if (isDestroyed || isFinishing || !dialog.isShowing) return@runOnUiThread
				result.onSuccess {
					display(it)
					status.visibility = android.view.View.GONE
				}.onFailure { error ->
					val message = if ((error as? ReleaseError)?.status in listOf(403, 429))
						tr(this, "GitHub API limit reached", "Достигнут лимит API GitHub", "Limite de l’API GitHub atteinte")
					else tr(this, "Could not load releases", "Не удалось загрузить релизы", "Chargement des versions impossible")
					status.text = message + if (cached != null) tr(this, " · cached list", " · список из кеша", " · liste en cache") else ""
				}
			}
		}
	}
	refresh.setOnClickListener { load() }
	load()
}
