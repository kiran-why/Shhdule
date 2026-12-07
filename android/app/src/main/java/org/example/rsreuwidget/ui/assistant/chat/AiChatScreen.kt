package org.example.rsreuwidget.ui

import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.util.Base64
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import org.example.rsreuwidget.MainActivity
import org.example.rsreuwidget.R
import org.example.rsreuwidget.ai.AgentSettings
import org.example.rsreuwidget.ai.AiProvider
import org.example.rsreuwidget.ai.send_web_research
import org.example.rsreuwidget.ai.valid_web_source
import org.example.rsreuwidget.ai.AssistantMode
import org.example.rsreuwidget.ai.AssistantScope
import org.example.rsreuwidget.ai.RagCitations
import org.example.rsreuwidget.ai.AiSource
import org.example.rsreuwidget.ai.AiUsage
import org.example.rsreuwidget.ai.AiReply
import org.example.rsreuwidget.ai.AiAttachment
import org.example.rsreuwidget.ai.AiChatStore
import org.example.rsreuwidget.ai.AiConfig
import org.example.rsreuwidget.ai.AiMessage
import org.example.rsreuwidget.ai.AiStore
import org.example.rsreuwidget.ai.split_ai_math
import org.example.rsreuwidget.ai.ai_default_model
import org.example.rsreuwidget.ai.send_ai_message
import org.example.rsreuwidget.ai.log_ai_failure
import org.example.rsreuwidget.settings.tr
import org.example.rsreuwidget.settings.typography_scale
import io.ratex.RaTeXSpan
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

internal fun MainActivity.open_ai_history() {
	val store = AiChatStore(this)
	val selected = store.current_id()
	val conversations = store.conversations()
	val (dialog, panel) = makeup_dialog(tr(this, "Chat history", "История чатов", "Historique des discussions"))
	panel.addView(text(tr(this, "Open a previous conversation or remove chats you no longer need.",
		"Открой старый разговор или удали ненужные чаты.",
		"Ouvrez une ancienne discussion ou supprimez celles qui ne sont plus utiles."), 12f, muted))
	if (conversations.isEmpty()) {
		panel.addView(text(tr(this, "No saved conversations yet.", "Сохранённых разговоров пока нет.", "Aucune discussion enregistrée."), 13f, muted))
	}
	for (conversation in conversations) {
		val line = row()
		val title = if (conversation.id == selected) "${conversation.title} · ${tr(this, "open", "открыт", "ouvert")}" else conversation.title
		line.addView(command(title) {
			store.select(conversation.id)
			ai_chat_error = ""
			ai_draft = ""
			ai_pending_attachments.clear()
			ai_attachment_error = ""
			dialog.dismiss()
			render_schedule()
			scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
		}.apply { gravity = Gravity.START or Gravity.CENTER_VERTICAL
			maxLines = 2 }, LinearLayout.LayoutParams(0, -2, 1f))
		line.addView(subject_icon(R.drawable.makeup_edit, tr(this, "Rename chat", "Переименовать чат", "Renommer la discussion")) {
			dialog.dismiss()
			open_ai_rename_chat(conversation.id, conversation.title)
		})
		line.addView(subject_icon(R.drawable.makeup_delete, tr(this, "Delete chat", "Удалить чат", "Supprimer la discussion")) {
			confirm_makeup_delete(tr(this, "Delete this conversation?", "Удалить этот разговор?", "Supprimer cette discussion ?")) {
				store.delete(conversation.id)
				if (selected == conversation.id) {
					ai_pending_attachments.clear()
					ai_draft = ""
				}
				if (store.current_id() == null) store.ensure_current()
				dialog.dismiss()
				render_schedule()
				open_ai_history()
			}
		})
		panel.addView(line)
		panel.addView(text(DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(conversation.updated_at)), 11f, muted))
		panel.addView(View(this).apply { setBackgroundColor(border) }, LinearLayout.LayoutParams(-1, dp(1).coerceAtLeast(1)).apply { topMargin = dp(4); bottomMargin = dp(4) })
	}
	if (conversations.isNotEmpty()) {
		panel.addView(menu_command(tr(this, "Clear all chats", "Удалить всю историю", "Effacer tout l’historique")) {
			confirm_makeup_delete(tr(this, "Delete all saved conversations?", "Удалить все сохранённые разговоры?", "Supprimer toutes les discussions enregistrées ?")) {
				store.clear()
				store.ensure_current()
				ai_pending_attachments.clear()
				ai_draft = ""
				dialog.dismiss()
				render_schedule()
			}
		})
	}
	panel.addView(menu_command(tr(this, "Close", "Закрыть", "Fermer")) { dialog.dismiss() })
	show_makeup_dialog(dialog, panel)
}



private fun MainActivity.open_ai_rename_chat(id: String, old_title: String) {
	val store = AiChatStore(this)
	val (dialog, panel) = makeup_dialog(tr(this, "Rename chat", "Переименовать чат", "Renommer la discussion"))
	val field = add_makeup_input(panel, tr(this, "Chat name", "Название чата", "Nom de la discussion"), old_title, emptyList()).apply {
		setSingleLine(true)
		setSelection(text.length)
	}
	panel.addView(menu_command(tr(this, "Save", "Сохранить", "Enregistrer")) {
		if (store.rename(id, field.text.toString())) {
			dialog.dismiss()
			render_schedule()
			open_ai_history()
		} else field.error = tr(this, "Enter a name", "Введи название", "Saisissez un nom")
	})
	show_makeup_dialog(dialog, panel)
}



internal fun MainActivity.render_ai_chat() {
	val connection_store = AiStore(this)
	val saved_config = connection_store.read()
	val chat_store = AiChatStore(this)
	val current_id = chat_store.ensure_current()
	val conversation = chat_store.conversation(current_id)
	val history = conversation?.messages.orEmpty()
	val request_mode = AgentSettings(this).mode
	val web_research = request_mode == AssistantMode.RESEARCH && AgentSettings(this).web_enabled && saved_config?.provider == AiProvider.OPENAI


	ai_toolbar.visibility = View.VISIBLE
	ai_toolbar.setBackgroundColor(android.graphics.Color.TRANSPARENT)

	if (history.isEmpty()) {
		content.addView(text(tr(this,
			"Start a conversation. Chat history is stored encrypted on this device.",
			"Начни разговор. История чатов хранится в зашифрованном виде на устройстве.",
			"Commencez une discussion. L’historique est chiffré sur cet appareil."), 13f, muted))
		section_gap(8)
	}
	if (history.size >= 58) content.addView(text(tr(this, "History retains up to 60 messages per chat; older messages may be removed.", "В чате хранится до 60 сообщений; старые сообщения могут быть удалены.", "Le chat conserve jusqu’à 60 messages ; les anciens peuvent être supprimés."), 12f, muted))
	val visible_history = history.takeLast(60)
	for ((message_index, message) in visible_history.withIndex()) {
		val user_message = message.role == "user"
		val show_image_preview = message_index >= visible_history.size - 12
		val bubble = LinearLayout(this).apply {
			orientation = LinearLayout.VERTICAL
			setPadding(dp(10), dp(8), dp(10), dp(8))
			background = GradientDrawable().apply {
				setColor(if (user_message) selection_background() else palette.background)
				setStroke(dp(1).coerceAtLeast(1), border)
				cornerRadius = dp(6).toFloat()
			}
		}
		if (message.web_searched) {
			val sources_panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
			bubble.addView(menu_command(tr(this, "Web sources", "Веб-источники", "Sources web") + " (${message.web_sources.size}) ▾") {
				sources_panel.visibility = if (sources_panel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
			})
			if (message.web_sources.isEmpty()) sources_panel.addView(text(tr(this, "No structured source links returned by API", "API не вернул структурированных ссылок", "Aucun lien structuré renvoyé par l’API"), 12f, muted))
			for (source in message.web_sources) {
				val kind = when (source.kind) {
					"opened" -> tr(this, "Opened", "Открыт", "Ouvert")
					"consulted" -> tr(this, "Consulted", "Использован поиском", "Consulté")
					else -> tr(this, "Cited", "Цитируется", "Cité")
				}
				sources_panel.addView(menu_command("$kind: ${source.title.ifBlank { source.url }}\n${source.url}") {
					if (valid_web_source(source.url)) runCatching { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(source.url))) }
				})
			}
			bubble.addView(sources_panel)
		}
		if (message.content.isNotBlank()) {
			add_ai_message_content(bubble, message.content)
			if (!user_message) bubble.addView(command(tr(this, "Copy", "Копировать", "Copier")) {
				val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
				clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Shhdule", message.content))
			})
			if (!user_message) bubble.addView(command(tr(this, "Export", "Экспорт", "Exporter")) { choose_ai_export(message) })
		}
		if (!user_message && (message.response_model != null || message.configured_model != null)) {
			val label = if (message.response_model != null) tr(this, "API model", "Модель API", "Modèle API") else tr(this, "Configured model", "Настроенная модель", "Modèle configuré")
			bubble.addView(text("$label: ${message.response_model ?: message.configured_model}", 11f, muted))
		}
		if (message.sources.isNotEmpty()) {
			bubble.addView(text(tr(this, "Sources (IDs checked, not claim verification)", "Источники (ID проверены, не утверждения)", "Sources (ID vérifiés, pas les affirmations)"), 12f, muted))
			for (source in message.sources) bubble.addView(menu_command("[L${source.label}] ${source.name}${if (source.location.isBlank()) "" else " · ${source.location}"}") { open_rag_original(source.doc_id) })
		}
		for (attachment in message.attachments) {
			bubble.addView(ai_attachment_label(attachment.name))
			if (show_image_preview) ai_attachment_preview(attachment)?.let { preview ->
				bubble.addView(preview, LinearLayout.LayoutParams(-1, dp(176)).apply { topMargin = dp(4) })
			}
		}
		content.addView(bubble, LinearLayout.LayoutParams(-1, -2).apply {
			bottomMargin = dp(8)
			if (user_message) marginStart = dp(28) else marginEnd = dp(28)
		})
	}

	content.addView(menu_command(tr(this, "Mode", "Режим", "Mode") + ": " + assistant_mode_label(request_mode) + " ▾") {
		if (!ai_chat_busy && !ai_attachment_busy) open_assistant_modes()
	})
	if (request_mode == AssistantMode.LOCAL) {
		content.addView(text(tr(this, "Local search does not send a request or save it in API chat history.", "Локальный поиск не отправляет запросы и не сохраняет их в истории AI-чата.", "La recherche locale n’envoie aucune requête et ne l’enregistre pas dans le chat IA."), 12f, muted))
		content.addView(menu_command(tr(this, "Search materials", "Искать материалы", "Chercher des documents")) { open_rag_search() })
		return
	}
	if (web_research) content.addView(text(tr(this, "OpenAI web research: only the confirmed current question is sent, without history or attachments. Additional charges may apply.", "Веб-исследование OpenAI: отправляется только подтверждённый вопрос, без истории и вложений. Возможны дополнительные расходы.", "Recherche web OpenAI : seule la question confirmée est envoyée, sans historique ni pièces jointes. Frais supplémentaires possibles."), 12f, muted))
	else if (request_mode == AssistantMode.RESEARCH) content.addView(text(tr(this, "Web search unavailable. Research uses local evidence if permitted; API requests may cost money.", "Веб-поиск недоступен. Исследование использует разрешённые локальные материалы; запрос к API может быть платным.", "Recherche web indisponible. Les sources locales autorisées sont utilisées ; l’API peut être payante."), 12f, muted))
	if (saved_config == null) {
		content.addView(menu_command(tr(this, "Personality modes", "Режимы личности", "Modes de personnalité")) { open_ai_commands() })
		section_gap(16)
		content.addView(text(tr(this, "No API provider connected", "AI-провайдер не подключён", "Aucun fournisseur IA connecté"), 16f))
		content.addView(text(tr(this,
			"To start chatting, configure your API key in Settings → Assistant → API connection. The study library works without AI.",
			"Чтобы начать общение, настрой API в «Настройки → Ассистент → Подключение API». Учебная база доступна и без AI.",
			"Configurez votre clé dans Paramètres → Assistant → Connexion API. La base de cours fonctionne sans IA."), 13f, muted))
		return
	}

	var active_config = saved_config
	val default_model = ai_default_model(active_config.provider)
	if (active_config.model.isBlank() && default_model.isNotBlank()) {
		active_config = AiConfig(active_config.provider, active_config.endpoint, default_model, active_config.api_key)
		connection_store.save(active_config)
	}
	val model = active_config.model.ifBlank { default_model }

	if (ai_chat_busy) content.addView(text(tr(this, "Thinking…", "Думаю…", "Réflexion…"), 12f, palette.accent))
	if (ai_chat_error.isNotBlank()) {
		content.addView(text(ai_chat_error, 12f, palette.accent))
		section_gap(4)
	}

	if (model.isBlank()) {
		content.addView(menu_command(tr(this, "Personality modes", "Режимы личности", "Modes de personnalité")) { open_ai_commands() })
		content.addView(text(tr(this,
			"Set a model ID in API settings before sending a message.",
			"Укажи ID модели в «Настройки → Ассистент → Подключение API».",
			"Définissez un identifiant de modèle dans les paramètres API avant d’envoyer un message."), 13f, muted))
		return
	}

	if (ai_attachment_busy) content.addView(text(tr(this, "Reading attachments…", "Читаю вложения…", "Lecture des pièces jointes…"), 12f, palette.accent))
	if (ai_attachment_error.isNotBlank()) content.addView(text(ai_attachment_error, 12f, palette.accent))
	for ((index, attachment) in ai_pending_attachments.withIndex()) {
		val attachment_row = row()
		attachment_row.addView(ai_attachment_label(attachment.name), LinearLayout.LayoutParams(0, -2, 1f))
		attachment_row.addView(command("×") {
			if (!ai_chat_busy && !ai_attachment_busy) {
				ai_pending_attachments.removeAt(index)
				render_schedule()
			}
		}.apply { textSize = 20f; minWidth = dp(36) })
		content.addView(attachment_row)
	}

	val input = settings_input(ai_draft).apply {
		setSingleLine(false)
		inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
		imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
		minLines = 1
		maxLines = 4
		minHeight = dp(36)
		maxHeight = dp(112)
		gravity = Gravity.CENTER_VERTICAL or Gravity.START
		hint = tr(this@render_ai_chat, "Ask…", "Спроси…", "Demandez…")
		background = null
		setPadding(dp(4), dp(4), dp(4), dp(4))
		terminal_input_style(palette.primary, show_prompt = false)
		isEnabled = !ai_chat_busy
		setOnFocusChangeListener { _, focused ->
			if (focused) post { scroll.post { scroll.fullScroll(View.FOCUS_DOWN) } }
		}
		addTextChangedListener(object : android.text.TextWatcher {
			override fun beforeTextChanged(value: CharSequence?, start: Int, count: Int, after: Int) = Unit
			override fun onTextChanged(value: CharSequence?, start: Int, before: Int, count: Int) {
				ai_draft = value?.toString().orEmpty()
				if (hasFocus()) post { scroll.post { scroll.fullScroll(View.FOCUS_DOWN) } }
			}
			override fun afterTextChanged(value: android.text.Editable?) = Unit
		})
	}

	fun send_message(retry: Boolean = false, approved_web_query: String? = null) {
		val previous = if (retry) {
			chat_store.messages(current_id).lastOrNull()?.takeIf { it.role == "user" } ?: return
		} else null
		val draft = previous?.content ?: input.text.toString().trim()
		if (ai_chat_busy || ai_attachment_busy) return
		val attachments = previous?.attachments ?: ai_pending_attachments.toList()
		if (draft.isBlank() && attachments.isEmpty()) return
		if (!retry && draft.startsWith('/')) {
			if (attachments.isNotEmpty()) {
				input.error = tr(this, "Remove attachments before running a local command", "Убери вложения перед локальной командой", "Retirez les pièces jointes avant une commande locale")
				return
			}
			if (run_ai_local_command(draft)) { ai_draft = ""; input.setText(""); return }
		}
		val question = draft.ifBlank { tr(this, "Please analyze the attached files.", "Проанализируй прикреплённые файлы.", "Veuillez analyser les fichiers joints.") }
		if (question.length > 8000) {
			input.error = tr(this, "Keep the message under 8,000 characters", "Сократи сообщение до 8000 символов", "Limitez le message à 8 000 caractères")
			return
		}
		if (web_research) {
			if (attachments.isNotEmpty()) {
				input.error = tr(this, "Remove attachments or use Study mode", "Убери вложения или выбери учебный режим", "Retirez les pièces jointes ou choisissez le mode Étude")
				return
			}
			if (approved_web_query != question) {
				val (confirmation, body) = makeup_dialog(tr(this, "Confirm paid web search", "Подтверди веб-поиск с возможной оплатой", "Confirmer la recherche web payante"))
				body.addView(text(tr(this, "Only this question will be sent to OpenAI and may be used for web searches. Remove private data and secrets.", "Только этот вопрос будет отправлен OpenAI и может использоваться в веб-поиске. Убери личные данные и секреты.", "Seule cette question sera envoyée à OpenAI et peut servir aux recherches web. Retirez les données privées et secrets."), 12f, muted))
				body.addView(text(question, 13f))
				body.addView(menu_command(tr(this, "Search", "Искать", "Rechercher")) { confirmation.dismiss(); send_message(retry, question) })
				body.addView(menu_command(tr(this, "Cancel", "Отмена", "Annuler")) { confirmation.dismiss() })
				show_makeup_dialog(confirmation, body)
				return
			}
		}
		if (!retry) {
			ai_draft = ""
			ai_pending_attachments.clear()
			ai_attachment_error = ""
		}
		ai_chat_busy = true
		ai_chat_error = ""
		render_schedule()
		scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
		Thread {
			if (!retry && !runCatching { chat_store.append(current_id, AiMessage("user", question, attachments = attachments)) }.onFailure { log_ai_failure("Save user message", it) }.getOrDefault(false)) {
				runOnUiThread {
					ai_chat_busy = false
					ai_draft = draft
					ai_pending_attachments.clear()
					ai_pending_attachments.addAll(attachments)
					ai_chat_error = tr(this, "Could not save the message", "Не удалось сохранить сообщение", "Impossible d’enregistrer le message")
					if (!isDestroyed && ai_open) render_schedule()
				}
				return@Thread
			}
			val request_history = try {
				chat_store.messages(current_id).takeLast(24)
			} catch (error: Exception) {
				log_ai_failure("Read chat history", error)
				runOnUiThread {
					ai_chat_busy = false
					ai_chat_error = tr(this, "Could not read local chat history", "Не удалось прочитать локальную историю чата", "Impossible de lire l’historique local")
					if (!isDestroyed && ai_open) render_schedule()
				}
				return@Thread
			}
			runOnUiThread {
				if (!isDestroyed && ai_open && chat_store.current_id() == current_id) {
					render_schedule()
					scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
				}
			}
			var local_context_warning = false
			var stage = "prepare"
			val result = try {
				val persona = chat_store.persona(current_id)
				val prepared = if (web_research) null else AgentSettings(applicationContext).prepare(request_history, persona, request_mode)
				local_context_warning = prepared?.context_warning == true
				stage = "send"
				val response = if (web_research) send_web_research(active_config, question, persona) else send_ai_message(active_config, checkNotNull(prepared).messages, prepared.policy)
				runCatching { AiUsage(applicationContext).record(response) }.onFailure { log_ai_failure("Usage record", it) }
				val answer = response.text
				if (answer == null) response else {
					stage = "save"
					val checked = if (prepared?.scope == AssistantScope.STUDY) RagCitations.sanitize(answer, prepared.hits.size) else answer
					val source_list = RagCitations.used(checked, prepared?.hits?.size ?: 0).map { id ->
						val hit = checkNotNull(prepared).hits[id - 1]
						AiSource(id, hit.doc_id, hit.name, hit.location)
					}
					if (chat_store.append(current_id, AiMessage("assistant", checked, sources = source_list, response_model = response.model, configured_model = active_config.model, web_sources = response.web_sources, web_searched = response.web_searched))) response else AiReply(failure = tr(this, "Could not save the answer", "Не удалось сохранить ответ", "Impossible d’enregistrer la réponse"))
				}
			} catch (error: Exception) {
				log_ai_failure(stage, error)
				AiReply(failure = when (stage) {
					"save" -> tr(this, "Could not save the answer", "Не удалось сохранить ответ", "Impossible d’enregistrer la réponse")
					"send" -> tr(this, "Could not send the request", "Не удалось отправить запрос", "Impossible d’envoyer la requête")
					else -> tr(this, "Could not prepare the local request", "Не удалось подготовить локальный запрос", "Impossible de préparer la requête locale")
				} + " (${error.javaClass.simpleName})")
			}
			val error = result.status?.let { status ->
				when (status) {
					401 -> tr(this, "API key was rejected (HTTP 401)", "API-ключ отклонён (HTTP 401)", "Clé API refusée (HTTP 401)")
					403 -> result.detail ?: tr(this, "Access denied (HTTP 403)", "Доступ запрещён (HTTP 403)", "Accès refusé (HTTP 403)")
					402 -> result.detail ?: tr(this, "Insufficient credit or spending limit reached (HTTP 402)", "Недостаточно средств или исчерпан лимит расходов (HTTP 402)", "Crédit insuffisant ou plafond atteint (HTTP 402)")
					429 -> result.detail ?: tr(this, "Rate limit reached (HTTP 429)", "Превышен лимит запросов (HTTP 429)", "Limite de requêtes atteinte (HTTP 429)")
					404 -> result.detail ?: tr(this, "Model or API endpoint was not found (HTTP 404)", "Модель или API endpoint не найдены (HTTP 404)", "Modèle ou endpoint API introuvable (HTTP 404)")
					in 400..499 -> result.detail ?: tr(this, "Request rejected (HTTP $status)", "Запрос отклонён (HTTP $status)", "Requête refusée (HTTP $status)")
					in 500..599 -> result.detail ?: tr(this, "Provider server error (HTTP $status)", "Ошибка сервера провайдера (HTTP $status)", "Erreur du serveur fournisseur (HTTP $status)")
					else -> result.detail ?: result.failure
				}
			} ?: result.failure
			val localized_error = if (error?.contains("omit some attached content") == true) tr(this, "The provider request would omit some attachments. Send fewer files or split the document.", "Лимит запроса не позволяет передать все вложения. Отправь меньше файлов или раздели документ.", "La limite de la requête empêcherait d’inclure toutes les pièces jointes. Envoyez moins de fichiers ou divisez le document.") else when (error) {
				"Cannot reach the provider. Check internet, DNS, and VPN." -> tr(this, error, "Нет связи с провайдером. Проверьте интернет, DNS и VPN.", "Fournisseur inaccessible. Vérifiez Internet, DNS et VPN.")
				"The request timed out. Try again or check the VPN connection." -> tr(this, error, "Тайм-аут запроса. Повторите или проверьте VPN.", "Délai de la requête dépassé. Réessayez ou vérifiez le VPN.")
				"TLS connection failed" -> tr(this, error, "Ошибка TLS", "Erreur TLS")
				"Could not send the request" -> tr(this, error, "Не удалось отправить запрос", "Impossible d’envoyer la requête")
				else -> error
			}
			runOnUiThread {
				ai_chat_busy = false
					ai_chat_error = if (result.text != null) {
					if (local_context_warning) tr(this,
						"Some local context could not be loaded; this answer used the available chat context.",
						"Часть локального контекста не загрузилась; ответ использовал доступный контекст чата.",
						"Une partie du contexte local n’a pas pu être chargée ; la réponse utilise le contexte disponible.")
					else ""
				} else localized_error ?: tr(this, "Could not get a reply", "Не удалось получить ответ", "Impossible d’obtenir une réponse")
				if (!isDestroyed && ai_open && chat_store.current_id() == current_id) {
					render_schedule()
					scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
				}
			}
		}.start()
	}

	if (!ai_chat_busy && !ai_attachment_busy && history.lastOrNull()?.role == "user") {
		content.addView(command(tr(this, "Retry last request", "Повторить последний запрос", "Réessayer la dernière demande")) { send_message(true) })
	}
	val composer = row().apply { gravity = Gravity.BOTTOM }
	composer.addView(ai_toolbar_icon(interface_icon(R.drawable.terminal_shhware, R.drawable.ai_commands), tr(this, "Personality modes", "Режимы личности", "Modes de personnalité"), !ai_chat_busy && !ai_attachment_busy) { open_ai_commands() }, LinearLayout.LayoutParams(dp(40), dp(40)))
	composer.addView(ImageView(this).apply {
		setImageResource(interface_icon(R.drawable.pixel_ai_attach, R.drawable.ai_attach))
		(drawable as? android.graphics.drawable.BitmapDrawable)?.isFilterBitmap = false
		scaleType = ImageView.ScaleType.FIT_CENTER
		setColorFilter(palette.primary)
		setPadding(dp(10), dp(10), dp(10), dp(10))
		contentDescription = tr(this@render_ai_chat, "Attach files", "Прикрепить файлы", "Joindre des fichiers")
		isFocusable = true
		isClickable = true
		isEnabled = !ai_chat_busy && !ai_attachment_busy
		setOnClickListener { open_ai_attachment_picker() }
	}, LinearLayout.LayoutParams(dp(40), dp(40)))
	composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
	composer.addView(command(action_marker(this)) {
		send_message()
	}.apply {
		textSize = 24f
		minWidth = dp(44)
		contentDescription = tr(this@render_ai_chat, "Send message", "Отправить сообщение", "Envoyer le message")
		isEnabled = !ai_chat_busy && !ai_attachment_busy
	}, LinearLayout.LayoutParams(dp(44), dp(44)))
	input.setOnEditorActionListener { _, action_id, event ->
		val send = action_id == EditorInfo.IME_ACTION_SEND || event?.let {
			it.keyCode == KeyEvent.KEYCODE_ENTER && it.action == KeyEvent.ACTION_DOWN && !it.isShiftPressed
		} == true
		if (send) {
			send_message()
			true
		} else false
	}
	content.addView(composer, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

}



private fun MainActivity.ai_attachment_preview(attachment: AiAttachment): ImageView? {
	val encoded = attachment.data_base64 ?: return null
	if (!attachment.mime_type.startsWith("image/")) return null
	return runCatching {
		val bytes = Base64.decode(encoded, Base64.NO_WRAP)
		try {
			val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
			BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
			var sample = 1
			while (bounds.outWidth / sample > 900 || bounds.outHeight / sample > 900) sample *= 2
			val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
				?: return null
			ImageView(this).apply {
				setImageBitmap(bitmap)
				adjustViewBounds = true
				scaleType = ImageView.ScaleType.FIT_CENTER
				maxHeight = dp(176)
			}
		} finally { bytes.fill(0) }
	}.getOrNull()
}


private fun MainActivity.ai_attachment_label(name: String): LinearLayout = row().apply {
	gravity = Gravity.CENTER_VERTICAL
	addView(ImageView(this@ai_attachment_label).apply {
		setImageResource(interface_icon(R.drawable.pixel_ai_attach, R.drawable.ai_attach))
		setColorFilter(muted)
	}, LinearLayout.LayoutParams(dp(16), dp(16)).apply { marginEnd = dp(6) })
	addView(text(name, 12f, muted), LinearLayout.LayoutParams(0, -2, 1f))
}



internal fun MainActivity.create_ai_chat() {
	if (ai_chat_busy || ai_attachment_busy) return
	val store = AiChatStore(this)
	val current_id = store.ensure_current()
	if (store.messages(current_id).isEmpty()) return
	store.create()
	ai_chat_error = ""
	ai_draft = ""
	ai_pending_attachments.clear()
	ai_attachment_error = ""
	render_schedule()
	scroll.post { scroll.scrollTo(0, 0) }
}



private data class PendingInlineMath(val latex: String, val start: Int, val end: Int)



private fun MainActivity.add_ai_message_content(parent: LinearLayout, source: String) {
	var inline_text = SpannableStringBuilder()
	val pending_math = mutableListOf<PendingInlineMath>()

	fun flush_inline_text() {
		if (inline_text.isEmpty()) return
		val builder = SpannableStringBuilder(inline_text)
		while (builder.isNotEmpty() && builder.last() == '\n') builder.delete(builder.length - 1, builder.length)
		val message_text = text(builder.toString(), 14f).apply {
			text = builder
			setPadding(0, dp(2), 0, dp(2))
		}
		parent.addView(message_text)
		if (pending_math.isNotEmpty()) {
			val formulas = pending_math.toList().sortedByDescending { it.start }
			ai_render_scope.launch {
				val size = 14f * typography_scale(this@add_ai_message_content, display_font)
				for (formula in formulas) {
					try {
						val span = RaTeXSpan.create(this@add_ai_message_content, formula.latex, size, color = palette.primary, displayMode = false)
						builder.setSpan(span, formula.start, formula.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
					} catch (_: Exception) {
						// Keep the visible source when parsing fails.
					}
				}
				message_text.text = builder
			}
		}
		inline_text = SpannableStringBuilder()
		pending_math.clear()
	}

	for (segment in split_ai_math(source)) {
		val latex = segment.latex
		if (latex == null) {
			append_ai_markdown(inline_text, if (inline_text.isEmpty()) segment.text.trimStart('\n') else segment.text)
			continue
		}
		if (!segment.display) {
			val start = inline_text.length
			inline_text.append(latex)
			pending_math.add(PendingInlineMath(org.example.rsreuwidget.ai.normalize_ratex_math(latex), start, inline_text.length))
			continue
		}

		flush_inline_text()
		for (line in org.example.rsreuwidget.ai.display_math_lines(latex)) {
			val formula_text = text(line, 16f).apply {
				setPadding(dp(2), dp(2), dp(2), dp(2))
				setHorizontallyScrolling(true)
				includeFontPadding = false
			}
			val formula = HorizontalScrollView(this).apply {
				isHorizontalScrollBarEnabled = false
				isScrollbarFadingEnabled = true
				addView(formula_text, android.widget.FrameLayout.LayoutParams(-2, -2))
			}
			parent.addView(formula, LinearLayout.LayoutParams(-1, -2))
			ai_render_scope.launch {
				try {
					val size = 16f * typography_scale(this@add_ai_message_content, display_font)
					val rendered = RaTeXSpan.create(this@add_ai_message_content, line, size, color = palette.primary, displayMode = true)
					formula_text.text = SpannableStringBuilder(line).apply {
						setSpan(rendered, 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
					}
				} catch (error: Exception) {
					android.util.Log.w("ShhduleAI", "Could not render a display formula; keeping LaTeX fallback", error)
				}
			}
		}
	}
	flush_inline_text()
}


internal fun MainActivity.ai_toolbar_icon(icon: Int, label: String, enabled: Boolean, action: () -> Unit): ImageView = ImageView(this).apply {
	setImageResource(icon)
	(drawable as? android.graphics.drawable.BitmapDrawable)?.isFilterBitmap = false
	setColorFilter(palette.primary)
	scaleType = ImageView.ScaleType.FIT_CENTER
	setPadding(dp(12), dp(8), dp(12), dp(8))
	contentDescription = label
	tooltipText = label
	isFocusable = true
	setOnClickListener { action() }
	isEnabled = enabled
	alpha = if (enabled) 1f else .4f
}
