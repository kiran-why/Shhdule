package org.example.rsreuwidget.campus

import android.app.Activity
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.themes.schedule_theme
import org.example.rsreuwidget.ui.button_label

private const val portal_host = "edu.rsreu.ru"
private const val portal_home = "https://edu.rsreu.ru/"

class JournalActivity : Activity() {
	private lateinit var browser: WebView
	private lateinit var root: LinearLayout

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		val palette = schedule_theme(this)
		val page = if (intent.getStringExtra("page") == "marks") "marks" else "attestation"
		val page_url = portal_home + page
		window.statusBarColor = palette.background
		window.navigationBarColor = palette.background
		root = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			setBackgroundColor(palette.background)
		}
		val heading = TextView(this).apply {
			text = if (page == "marks") tr(this@JournalActivity, "Marks", "Ведомость", "Résultats") else tr(this@JournalActivity, "Attestation", "Аттестация", "Évaluation")
			setTextColor(palette.primary)
			textSize = 17f
			gravity = Gravity.CENTER
			typeface = Typeface.MONOSPACE
			setPadding(0, 12, 0, 4)
		}
		root.addView(heading)
		val origin = TextView(this).apply {
			text = portal_host
			setTextColor(palette.muted)
			gravity = Gravity.CENTER
			typeface = Typeface.MONOSPACE
		}
		root.addView(origin)
		val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
		fun action(label: String, on_click: () -> Unit) {
			val button = TextView(this).apply {
				text = button_label(label)
				textSize = 13f
				setTextColor(palette.primary)
				gravity = Gravity.CENTER
				typeface = Typeface.MONOSPACE
				minimumHeight = (48 * resources.displayMetrics.density).toInt()
				isFocusable = true
				setOnClickListener { on_click() }
			}
			actions.addView(button, LinearLayout.LayoutParams(0, -2, 1f))
		}
		action(tr(this, "Back", "Назад", "Retour")) { finish() }
		action(tr(this, "Results", "Результаты", "Résultats")) { browser.loadUrl(page_url) }
		action(tr(this, "Portal", "Портал", "Portail")) { browser.loadUrl(portal_home) }
		root.addView(actions)
		browser = WebView(this).apply {
			settings.javaScriptEnabled = true
			settings.domStorageEnabled = true
			settings.allowFileAccess = false
			settings.allowContentAccess = false
			settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
			settings.cacheMode = WebSettings.LOAD_NO_CACHE
			CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
			webViewClient = object : WebViewClient() {
				override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
					if (!allowed_portal(Uri.parse(url))) {
						view.stopLoading()
						view.loadUrl(portal_home)
					}
				}

				override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
					if (allowed_portal(request.url)) return false
					if (request.isForMainFrame) Toast.makeText(this@JournalActivity, tr(this@JournalActivity, "External address blocked. Use the official portal in your browser if needed.", "Внешний адрес заблокирован. При необходимости откройте официальный портал в браузере.", "Adresse externe bloquée. Utilisez le portail officiel dans votre navigateur si nécessaire."), Toast.LENGTH_LONG).show()
					return true
				}
			}
		}
		root.addView(browser, LinearLayout.LayoutParams(-1, 0, 1f))
		setContentView(root)
		browser.loadUrl(page_url)
	}



	private fun allowed_portal(uri: Uri): Boolean = uri.scheme == "https" && uri.host == portal_host && uri.userInfo == null && (uri.port == -1 || uri.port == 443)



	override fun onDestroy() {
		root.removeView(browser)
		browser.stopLoading()
		browser.destroy()
		super.onDestroy()
	}
}
