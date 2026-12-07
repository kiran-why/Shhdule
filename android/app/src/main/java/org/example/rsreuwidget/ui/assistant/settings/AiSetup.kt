package org.example.rsreuwidget.ui

import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.ai.AiCheck
import org.example.rsreuwidget.ai.AiConfig
import org.example.rsreuwidget.ai.AiProvider
import org.example.rsreuwidget.ai.AiStore
import org.example.rsreuwidget.ai.ai_model_ids
import org.example.rsreuwidget.ai.ai_endpoint
import org.example.rsreuwidget.ai.ai_default_model
import org.example.rsreuwidget.ai.check_ai_connection
import org.example.rsreuwidget.ai.entered_ai_key
import org.example.rsreuwidget.ai.valid_ai_key
import org.example.rsreuwidget.settings.tr

internal fun MainActivity.open_ai_setup() {
	val store = AiStore(this)
	val saved = store.read()
	val providers = AiProvider.values()
	var provider = saved?.provider ?: AiProvider.OPENROUTER
	val (dialog, panel) = makeup_dialog(tr(this, "Assistant", "Ассистент", "Assistant"))
	dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
	panel.addView(text(tr(this, "Connect your own API key to use the assistant. Local material search is available in Study library. The rest of Shhdule works without AI.",
		"Подключи свой API-ключ для Ассистента. Локальный поиск доступен в «Учебная база». Остальные функции Shhdule работают без AI.",
		"Connectez votre clé API pour utiliser l’assistant. La recherche locale est disponible dans Base de cours. Shhdule fonctionne sans IA."), 12f, muted))
	panel.addView(settings_label(tr(this, "Provider", "Провайдер", "Fournisseur")))
	val endpoint = settings_input(saved?.endpoint ?: provider.endpoint).apply {
		hint = "https://example.org/v1"
		inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
		typeface = display_font
		isSaveEnabled = false
		isEnabled = provider == AiProvider.CUSTOM
	}
	val api_key = settings_input("").apply {
		inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
		typeface = display_font
		isSaveEnabled = false
		importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
		imeOptions = imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
		hint = if (saved != null) tr(this@open_ai_setup, "Stored · leave blank to keep", "Сохранён · оставь пустым", "Enregistrée · laisser vide") else "API key"
	}
	fun fallback_models(): List<String> = listOf(ai_default_model(provider), saved?.takeIf { it.provider == provider }?.model.orEmpty()).filter { it.isNotBlank() }.distinct()
	val model = makeup_input(saved?.model?.ifBlank { ai_default_model(provider) } ?: ai_default_model(provider), fallback_models()).apply {
		hint = tr(this@open_ai_setup, "Model ID (optional for OpenRouter and DeepSeek)", "ID модели (необязательно для OpenRouter и DeepSeek)", "ID du modèle (facultatif pour OpenRouter et DeepSeek)")
		inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
		typeface = display_font
		isSaveEnabled = false
		background = null
		foreground = null
		backgroundTintList = null
		isHorizontalScrollBarEnabled = false
		isVerticalScrollBarEnabled = false
		defaultFocusHighlightEnabled = false
		setCompoundDrawablesRelative(null, null, null, null)
		setPadding(0, dp(8), 0, dp(8))
	}
	val status = text(if (saved != null) tr(this, "Connection saved on this device", "Подключение сохранено на устройстве", "Connexion enregistrée sur cet appareil")
		else if (store.exists()) tr(this, "Cannot read saved key. Enter a new key.", "Не удалось прочитать ключ. Введи новый.", "Clé illisible. Saisissez une nouvelle clé.") else "", 12f, muted)
	val model_status = text("", 12f, muted)
	var catalog_generation = 0
	var catalog_loading = false
	var catalog_loaded = false
	fun catalog_reset() {
		catalog_generation++
		catalog_loading = false
		catalog_loaded = false
		model.set_makeup_candidates(this, fallback_models())
		model_status.text = ""
	}
	fun load_catalog(show_errors: Boolean = false) {
		if (catalog_loading || catalog_loaded && !show_errors) return
		val address = ai_endpoint(provider, endpoint.text.toString()) ?: return
		val key = if (api_key.text.isBlank() && saved != null && saved.provider == provider && saved.endpoint == address) saved.api_key else entered_ai_key(api_key.text.toString())
		if (!valid_ai_key(key)) {
			if (show_errors) model_status.text = tr(this, "Enter a key first, or type a model ID manually.", "Сначала введи ключ или укажи ID модели вручную.", "Saisissez une clé ou un identifiant manuellement.")
			return
		}
		val generation = ++catalog_generation
		val config = AiConfig(provider, address, "", key)
		catalog_loading = true
		model_status.text = tr(this, "Loading model IDs…", "Загружаю ID моделей…", "Chargement des identifiants…")
		Thread {
			val result = runCatching { ai_model_ids(config) }
			runOnUiThread {
				if (isDestroyed || !dialog.isShowing || generation != catalog_generation) return@runOnUiThread
				catalog_loading = false
				val ids = result.getOrNull().orEmpty()
				catalog_loaded = ids.isNotEmpty()
				model.set_makeup_candidates(this, fallback_models() + ids)
				model_status.text = if (ids.isEmpty()) tr(this, "Catalog unavailable; enter an ID manually.", "Каталог недоступен; введи ID вручную.", "Catalogue indisponible ; saisie manuelle.")
				else tr(this, "Loaded ${ids.size} model IDs. Type to filter.", "Загружено ID моделей: ${ids.size}. Начни ввод для поиска.", "${ids.size} identifiants chargés. Saisissez pour filtrer.")
				if (model.hasFocus() && model.isEnabled) (model.adapter as? android.widget.Filterable)?.filter?.filter(model.text.toString()) { count ->
					if (count > 0 && generation == catalog_generation && dialog.isShowing && model.hasFocus() && model.isEnabled) model.showDropDown()
				}
			}
		}.start()
	}
	val reset_on_edit = object : android.text.TextWatcher {
		override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
		override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { catalog_reset() }
		override fun afterTextChanged(s: android.text.Editable?) = Unit
	}
	endpoint.addTextChangedListener(reset_on_edit)
	api_key.addTextChangedListener(reset_on_edit)
	model.setOnFocusChangeListener { _, focused -> if (focused) load_catalog() }
	val provider_field = dropdown(providers.map { it.label }, providers.indexOf(provider).coerceAtLeast(0)) { index ->
		provider = providers[index]
		endpoint.setText(if (saved != null && provider == saved.provider) saved.endpoint else provider.endpoint)
		endpoint.isEnabled = provider == AiProvider.CUSTOM
		api_key.text.clear()
		api_key.hint = if (saved != null && provider == saved.provider) tr(this, "Stored · leave blank to keep", "Сохранён · оставь пустым", "Enregistrée · laisser vide") else "API key"
		catalog_reset()
		model.setText(if (saved != null && provider == saved.provider) saved.model.ifBlank { ai_default_model(provider) } else ai_default_model(provider), false)
		status.text = ""
	}
	panel.addView(provider_field)
	panel.addView(settings_label("API URL"))
	panel.addView(endpoint, LinearLayout.LayoutParams(-1, -2))
	panel.addView(settings_label("API key"))
	panel.addView(api_key, LinearLayout.LayoutParams(-1, -2))
	panel.addView(settings_label(tr(this, "Model", "Модель", "Modèle")))
	panel.addView(model, LinearLayout.LayoutParams(-1, -2))
	val load_models = menu_command(tr(this, "Load model list", "Загрузить список моделей", "Charger les modèles")) { load_catalog(true) }
	panel.addView(load_models)
	panel.addView(model_status)
	panel.addView(text(tr(this, "The key is sent directly to the selected provider. API usage may be billed separately. DeepSeek uses deepseek-flash by default; OpenRouter uses its free model router. The check does not generate text.",
		"Ключ отправляется напрямую выбранному провайдеру. API может оплачиваться отдельно. Для DeepSeek по умолчанию используется экономичный deepseek-flash; для сложных задач можно указать deepseek-v4-pro. Для OpenRouter выбран бесплатный маршрутизатор моделей. Проверка не генерирует текст.",
		"La clé est envoyée directement au fournisseur choisi. L’API peut être facturée séparément. DeepSeek utilise deepseek-flash par défaut et OpenRouter son routeur gratuit. Le test ne génère pas de texte."), 12f, muted))
	panel.addView(status)
	var busy = false
	val check = menu_command(tr(this, "Check and save", "Проверить и сохранить", "Vérifier et enregistrer")) { }
	val remove = menu_command(tr(this, "Remove saved connection", "Удалить сохранённое подключение", "Supprimer la connexion")) {
		if (!busy) {
			if (store.clear()) dialog.dismiss()
			else status.text = tr(this, "Could not remove connection", "Не удалось удалить подключение", "Suppression impossible")
		}
	}
	remove.visibility = if (store.exists()) View.VISIBLE else View.GONE
	fun set_busy(value: Boolean) {
		busy = value
		provider_field.isEnabled = !value
		endpoint.isEnabled = !value && provider == AiProvider.CUSTOM
		api_key.isEnabled = !value
		model.isEnabled = !value
		load_models.isEnabled = !value
		check.isEnabled = !value
		remove.isEnabled = !value
	}
	check.setOnClickListener {
		if (busy) return@setOnClickListener
		val address = ai_endpoint(provider, endpoint.text.toString())
		if (address == null) {
			status.text = tr(this, "Enter a valid HTTPS base URL", "Введи корректный HTTPS-адрес API", "Saisissez une URL HTTPS valide")
			return@setOnClickListener
		}
		val entered = entered_ai_key(api_key.text.toString())
		// Never send an existing key to a different provider or endpoint.
		val key = if (api_key.text.isBlank() && saved != null && saved.provider == provider && saved.endpoint == address) saved.api_key else entered
		if (!valid_ai_key(key)) {
			status.text = tr(this, "Enter an API key", "Введи API-ключ", "Saisissez une clé API")
			return@setOnClickListener
		}
		val config = AiConfig(provider, address, model.text.toString().trim(), key)
		set_busy(true)
		status.text = tr(this, "Checking connection…", "Проверка подключения…", "Vérification…")
		Thread {
			val result = check_ai_connection(config)
			runOnUiThread {
				if (isDestroyed || isFinishing || !dialog.isShowing) return@runOnUiThread
				set_busy(false)
				status.text = when (result.kind) {
					AiCheck.OK -> if (store.save(config)) {
						api_key.text.clear()
						dialog.dismiss()
						val message = if (result.exhausted) tr(this, "Key verified and saved. Spending limit reached.", "Ключ подтверждён и сохранён. Лимит расходов исчерпан.", "Clé vérifiée et enregistrée. Plafond de dépenses atteint.")
						else tr(this, "AI connection saved", "Подключение AI сохранено", "Connexion IA enregistrée")
						android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG).show()
						""
					} else tr(this, "Secure storage unavailable", "Защищённое хранилище недоступно", "Stockage sécurisé indisponible")
					AiCheck.AUTH -> tr(this, "Missing, invalid or expired key", "Ключ отсутствует, недействителен или просрочен", "Clé absente, invalide ou expirée")
					AiCheck.FORBIDDEN -> if (result.detail == null) tr(this, "Access denied. No safe explanation was available in the response.", "Доступ запрещён. Из ответа не удалось получить безопасное пояснение.", "Accès refusé. Aucun détail exploitable dans la réponse.")
					else tr(this, "Access denied", "Доступ запрещён", "Accès refusé")
					AiCheck.PAYMENT -> tr(this, "Insufficient credit or spending limit reached", "Недостаточно средств или исчерпан лимит расходов", "Crédit insuffisant ou plafond de dépenses atteint")
					AiCheck.LIMIT -> tr(this, "API rate limit", "Ограничение API", "Limite API")
					AiCheck.ENDPOINT -> tr(this, "Unexpected API response. Check the base URL and endpoint support.", "Неожиданный ответ API. Проверь адрес и поддержку служебного запроса.", "Réponse API inattendue. Vérifiez l’URL et la compatibilité.")
					AiCheck.SERVER -> tr(this, "Provider error", "Ошибка провайдера", "Erreur du fournisseur")
					AiCheck.TLS -> tr(this, "TLS connection failed", "Не удалось установить защищённое соединение TLS", "Échec de la connexion TLS")
					AiCheck.NETWORK -> tr(this, "Cannot reach the provider. Check the network and DNS.", "Нет связи с провайдером. Проверь сеть и DNS.", "Fournisseur inaccessible. Vérifiez le réseau et le DNS.")
				} + (result.status?.let { " (HTTP $it)" } ?: "") + (result.detail?.let { "\n$it" } ?: "")
			}
		}.start()
	}
	panel.addView(check)
	panel.addView(remove)
	panel.addView(menu_command(tr(this, "Close / skip", "Закрыть / пропустить", "Fermer / passer")) { dialog.dismiss() })
	dialog.setOnDismissListener {
		api_key.text.clear()
		if (ai_open && !isDestroyed) render_schedule()
	}
	show_makeup_dialog(dialog, panel)
}
