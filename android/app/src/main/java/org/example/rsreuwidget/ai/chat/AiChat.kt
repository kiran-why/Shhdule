package org.example.rsreuwidget.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.AtomicFile
import java.io.File
import java.util.UUID
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.net.ssl.HttpsURLConnection
import org.json.JSONArray
import org.json.JSONObject

internal data class AiAttachment(
	val name: String,
	val mime_type: String,
	val data_base64: String? = null,
	val text_content: String? = null
)

internal data class AiSource(val label: Int, val doc_id: String, val name: String, val location: String)

internal data class AiMessage(
	val role: String,
	val content: String,
	val created_at: Long = System.currentTimeMillis(),
	val attachments: List<AiAttachment> = emptyList(),
	val sources: List<AiSource> = emptyList(),
	val response_model: String? = null,
	val configured_model: String? = null,
	val web_sources: List<AiWebSource> = emptyList(),
	val web_searched: Boolean = false
)

internal data class AiConversation(
	val id: String,
	val title: String,
	val created_at: Long,
	val updated_at: Long,
	val messages: List<AiMessage>
)

internal class AiChatStore(context: Context) {
	private val app = context.applicationContext
	private val metadata = app.getSharedPreferences("shh_ai_chat_meta", Context.MODE_PRIVATE)
	private val legacy = app.getSharedPreferences("shh_ai_chat", Context.MODE_PRIVATE)
	private val file = AtomicFile(File(app.filesDir, "shh_ai_conversations.enc"))
	private val alias = "shhdule_ai_chat_v1"



	private fun key(create: Boolean): SecretKey? {
		val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
		(keys.getKey(alias, null) as? SecretKey)?.let { return it }
		if (!create) return null
		return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
			init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
				.setBlockModes(KeyProperties.BLOCK_MODE_GCM)
				.setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
				.build())
		}.generateKey()
	}



	private fun parse_messages(array: JSONArray?): List<AiMessage> = buildList {
		if (array == null) return@buildList
		for (index in 0 until array.length()) {
			val item = array.optJSONObject(index) ?: continue
			val role = item.optString("role")
			val content = item.optString("content").take(12000)
			val attachment_array = item.optJSONArray("attachments")
			val attachments = if (attachment_array == null) emptyList() else buildList {
				for (attachment_index in 0 until attachment_array.length()) {
					val attachment = attachment_array.optJSONObject(attachment_index) ?: continue
					val name = attachment.optString("name").take(120)
					val mime = attachment.optString("mime_type").take(100)
					val data = (attachment.opt("data_base64") as? String)?.takeIf { it.isNotBlank() && it.length <= 2_800_000 }
					val text = (attachment.opt("text_content") as? String)?.takeIf { it.isNotBlank() }?.take(400_000)
					if (name.isNotBlank() && (data != null || text != null)) add(AiAttachment(name, mime, data, text))
				}
			}
			if ((role == "user" || role == "assistant") && (content.isNotBlank() || attachments.isNotEmpty()))
				add(AiMessage(role, content, item.optLong("created_at", System.currentTimeMillis()), attachments, parse_sources(item.optJSONArray("sources")), item.optString("response_model").take(240).takeIf { it.isNotBlank() }, item.optString("configured_model").take(240).takeIf { it.isNotBlank() }, parse_web_sources(item.optJSONArray("web_sources")), item.optBoolean("web_searched")))
		}
	}



	private fun parse_sources(array: JSONArray?): List<AiSource> = buildList {
		if (array == null) return@buildList
		for (index in 0 until minOf(array.length(), 20)) {
			val item = array.optJSONObject(index) ?: continue
			val id = item.optString("doc_id")
			if (runCatching { UUID.fromString(id).toString() == id }.getOrDefault(false)) {
				val label = item.optInt("label")
				if (label in 1..20) add(AiSource(label, id, item.optString("name").take(240), item.optString("location").take(160)))
			}
		}
	}

	private fun chat_title(messages: List<AiMessage>): String {
		val first_message = messages.firstOrNull { it.role == "user" }
		val first = first_message?.content?.takeIf { it.isNotBlank() } ?: first_message?.attachments?.firstOrNull()?.name.orEmpty()
		val title = first.replace(Regex("\\s+"), " ").trim()
		return when {
			title.isBlank() -> "Новый чат"
			title.length > 48 -> title.take(47).trimEnd() + "…"
			else -> title
		}
	}



	private fun parse_conversations(data: ByteArray): MutableList<AiConversation> {
		val json = JSONObject(data.toString(Charsets.UTF_8))
		val array = json.optJSONArray("conversations")
		if (array == null) {
			val messages = parse_messages(json.optJSONArray("messages"))
			if (messages.isEmpty()) return mutableListOf()
			val created = messages.first().created_at
			return mutableListOf(AiConversation(UUID.randomUUID().toString(), chat_title(messages), created,
				messages.last().created_at, messages))
		}
		return buildList {
			for (index in 0 until array.length()) {
				val item = array.optJSONObject(index) ?: continue
				val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
				val messages = parse_messages(item.optJSONArray("messages"))
				val created = item.optLong("created_at", System.currentTimeMillis())
				val updated = item.optLong("updated_at", messages.lastOrNull()?.created_at ?: created)
				val title = item.optString("title").ifBlank { chat_title(messages) }
				add(AiConversation(id, title, created, updated, messages))
			}
		}.toMutableList()
	}



	private fun read_file(): MutableList<AiConversation>? = runCatching {
		val raw = file.openRead().use { input ->
			val output = java.io.ByteArrayOutputStream()
			val buffer = ByteArray(8192)
			while (true) {
				val count = input.read(buffer)
				if (count < 0) break
				if (output.size() + count > 20 * 1024 * 1024) error("Chat history is too large")
				output.write(buffer, 0, count)
			}
			output.toByteArray()
		}
		if (raw.size <= 12) error("Invalid chat store")
		val iv = raw.copyOfRange(0, 12)
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		cipher.init(Cipher.DECRYPT_MODE, key(false) ?: error("Missing key"), GCMParameterSpec(128, iv))
		val data = cipher.doFinal(raw, 12, raw.size - 12)
		try { parse_conversations(data) } finally { data.fill(0); raw.fill(0); iv.fill(0) }
	}.getOrNull()



	private fun read_legacy(): MutableList<AiConversation>? = runCatching {
		val encrypted = legacy.getString("data", null) ?: return null
		val iv = legacy.getString("iv", null) ?: return null
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		cipher.init(Cipher.DECRYPT_MODE, key(false) ?: error("Missing key"), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
		val data = cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP))
		try { parse_conversations(data) } finally { data.fill(0) }
	}.getOrNull()



	@Synchronized
	private fun load(): MutableList<AiConversation> {
		read_file()?.let { return it }
		if (file.baseFile.exists()) return mutableListOf()
		val migrated = read_legacy() ?: return mutableListOf()
		if (write(migrated)) {
			legacy.edit().clear().commit()
			migrated.firstOrNull()?.let { metadata.edit().putString("current_id", it.id).apply() }
		}
		return migrated
	}



	private fun normalized(source: List<AiConversation>): List<AiConversation> {
		var remaining = 12_000_000
		return source.sortedByDescending { it.updated_at }.take(100).mapNotNull { conversation ->
			val messages = conversation.messages.takeLast(60).asReversed().mapNotNull message_loop@ { message ->
				if (remaining <= 0) return@message_loop null
				val content = message.content.take(minOf(12000, remaining))
				remaining -= content.length
				val attachments = message.attachments.take(6).mapNotNull { attachment ->
					val data = attachment.data_base64?.takeIf { it.length <= 2_800_000 && it.length <= remaining }
					if (data != null) remaining -= data.length
					val text = attachment.text_content?.take(minOf(400_000, remaining))
					if (text != null) remaining -= text.length
					if (data != null || !text.isNullOrBlank()) attachment.copy(data_base64 = data, text_content = text) else null
				}
				val web_sources = message.web_sources.take(40).filter { source ->
					val size = source.url.length + source.title.length + 64
					if (size > remaining) false else { remaining -= size; true }
				}
				if (content.isBlank() && attachments.isEmpty()) null else message.copy(content = content, attachments = attachments, web_sources = web_sources)
			}.asReversed()
			if (messages.isEmpty() && conversation.messages.isNotEmpty()) null
			else conversation.copy(title = conversation.title.take(80), messages = messages)
		}
	}



	@Synchronized
	private fun write(source: List<AiConversation>): Boolean = runCatching {
		val conversations = normalized(source)
		val array = JSONArray()
		for (conversation in conversations) {
			val messages = JSONArray()
			for (message in conversation.messages) {
				val attachments = JSONArray()
				for (attachment in message.attachments) {
					attachments.put(JSONObject().put("name", attachment.name).put("mime_type", attachment.mime_type)
						.put("data_base64", attachment.data_base64).put("text_content", attachment.text_content))
				}
				val sources = JSONArray()
				for (source in message.sources.take(20)) sources.put(JSONObject().put("label", source.label).put("doc_id", source.doc_id).put("name", source.name).put("location", source.location))
				messages.put(JSONObject().put("role", message.role).put("content", message.content).put("sources", sources)
					.put("created_at", message.created_at).put("attachments", attachments).put("response_model", message.response_model).put("configured_model", message.configured_model).put("web_sources", web_sources_json(message.web_sources)).put("web_searched", message.web_searched))
			}
			array.put(JSONObject().put("id", conversation.id).put("title", conversation.title)
				.put("created_at", conversation.created_at).put("updated_at", conversation.updated_at)
				.put("messages", messages))
		}
		val data = JSONObject().put("version", 1).put("conversations", array).toString().toByteArray(Charsets.UTF_8)
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		cipher.init(Cipher.ENCRYPT_MODE, key(true) ?: error("Keystore unavailable"))
		val encrypted = cipher.doFinal(data)
		val output = cipher.iv + encrypted
		var stream: java.io.FileOutputStream? = null
		try {
			stream = file.startWrite()
			stream.write(output)
			file.finishWrite(stream)
			stream = null
			true
		} finally {
			stream?.let { file.failWrite(it) }
			data.fill(0)
			encrypted.fill(0)
			output.fill(0)
		}
	}.getOrDefault(false)



	@Synchronized
	fun conversations(): List<AiConversation> = load().sortedByDescending { it.updated_at }



	@Synchronized
	fun conversation(id: String): AiConversation? = load().firstOrNull { it.id == id }



	@Synchronized
	fun current_id(): String? {
		val id = metadata.getString("current_id", null) ?: return null
		return if (load().any { it.id == id }) id else null
	}



	fun persona(id: String): AiPersona = AiPersona.from_saved(metadata.getString("persona:$id", null))



	fun set_persona(id: String, persona: AiPersona): Boolean {
		if (conversation(id) == null) return false
		return metadata.edit().putString("persona:$id", persona.name).commit()
	}



	@Synchronized
	fun select(id: String): Boolean {
		if (load().none { it.id == id }) return false
		return metadata.edit().putString("current_id", id).commit()
	}



	@Synchronized
	fun ensure_current(): String {
		val conversations = load()
		val selected = metadata.getString("current_id", null)
		if (selected != null && conversations.any { it.id == selected }) return selected
		if (conversations.isNotEmpty()) {
			val id = conversations.maxBy { it.updated_at }.id
			metadata.edit().putString("current_id", id).apply()
			return id
		}
		return create()
	}



	@Synchronized
	fun create(): String {
		val now = System.currentTimeMillis()
		val id = UUID.randomUUID().toString()
		val conversations = load().toMutableList()
		val selected = metadata.getString("current_id", null)
		val empty = conversations.firstOrNull { it.id == selected && it.messages.isEmpty() && persona(it.id) == AiPersona.NORMAL }
			?: conversations.firstOrNull { it.messages.isEmpty() && persona(it.id) == AiPersona.NORMAL }
		if (empty != null) {
			metadata.edit().putString("current_id", empty.id).commit()
			return empty.id
		}
		conversations.add(AiConversation(id, "Новый чат", now, now, emptyList()))
		if (write(conversations)) metadata.edit().putString("current_id", id).commit()
		return id
	}



	@Synchronized
	fun messages(id: String): List<AiMessage> = load().firstOrNull { it.id == id }?.messages.orEmpty()



	@Synchronized
	fun append(id: String, message: AiMessage): Boolean {
		if (message.role !in listOf("user", "assistant") || (message.content.isBlank() && message.attachments.isEmpty())) return false
		val conversations = load().toMutableList()
		val index = conversations.indexOfFirst { it.id == id }
		if (index < 0) return false
		val current = conversations[index]
		val messages = (current.messages + message).takeLast(60)
		val title = if (current.messages.none { it.role == "user" } && message.role == "user") chat_title(messages) else current.title
		conversations[index] = current.copy(title = title, updated_at = message.created_at, messages = messages)
		return write(conversations)
	}



	@Synchronized
	fun rename(id: String, title: String): Boolean {
		val name = title.trim().replace(Regex("\\s+"), " ").take(80)
		if (name.isBlank()) return false
		val conversations = load().toMutableList()
		val index = conversations.indexOfFirst { it.id == id }
		if (index < 0) return false
		conversations[index] = conversations[index].copy(title = name, updated_at = System.currentTimeMillis())
		return write(conversations)
	}



	@Synchronized
	fun delete(id: String): Boolean {
		val conversations = load().filterNot { it.id == id }
		if (conversations.size == load().size) return false
		val saved = write(conversations)
		if (saved) metadata.edit().remove("persona:$id").apply()
		if (saved && metadata.getString("current_id", null) == id) {
			val next = conversations.maxByOrNull { it.updated_at }?.id
			metadata.edit().putString("current_id", next).commit()
		}
		return saved
	}



	@Synchronized
	fun clear(): Boolean {
		return runCatching {
			file.delete()
			legacy.edit().clear().commit()
			metadata.edit().clear().commit()
			true
		}.getOrDefault(false)
	}
}

internal class AiReply(val text: String? = null, val status: Int? = null, val detail: String? = null, val failure: String? = null, val model: String? = null, val input_tokens: Long? = null, val output_tokens: Long? = null, val web_sources: List<AiWebSource> = emptyList(), val web_searched: Boolean = false)

private const val ai_system_prompt = "You are the Shhdule assistant. Answer clearly and directly in the user's language. Use any text or image attachments included with the user's messages. If an attachment is unreadable or unsupported, say so. Never claim access to files that were not attached."


private fun extract_text(value: Any?): String = when (value) {
	is String -> value
	is JSONArray -> buildString {
		for (index in 0 until value.length()) {
			val part = value.optJSONObject(index) ?: continue
			if (part.optString("type") == "text") append(part.optString("text"))
		}
	}
	else -> ""
}

private fun attached_text(message: AiMessage): String = buildString {
	append(message.content)
	for (attachment in message.attachments) {
		val text = attachment.text_content?.takeIf { it.isNotBlank() } ?: continue
		if (isNotEmpty()) append("\n\n")
		append("[Attached file: ").append(attachment.name).append("]\n").append(text)
	}
}



private fun openai_message_content(message: AiMessage): Any {
	val images = message.attachments.filter { !it.data_base64.isNullOrBlank() && it.mime_type.startsWith("image/") }
	val text = attached_text(message)
	if (images.isEmpty()) return text
	return JSONArray().put(JSONObject().put("type", "text").put("text", text.ifBlank { "Please analyze the attached images." })).also { content ->
		for (image in images) {
			val data_url = "data:${image.mime_type};base64,${image.data_base64}"
			content.put(JSONObject().put("type", "image_url")
				.put("image_url", JSONObject().put("url", data_url)))
		}
	}
}



private fun anthropic_message_content(message: AiMessage): Any {
	val images = message.attachments.filter { !it.data_base64.isNullOrBlank() && it.mime_type.startsWith("image/") }
	val text = attached_text(message)
	if (images.isEmpty()) return text
	return JSONArray().put(JSONObject().put("type", "text").put("text", text.ifBlank { "Please analyze the attached images." })).also { content ->
		for (image in images) {
			content.put(JSONObject().put("type", "image")
				.put("source", JSONObject().put("type", "base64").put("media_type", image.mime_type).put("data", image.data_base64)))
		}
	}
}



private data class AiRequestHistory(val messages: List<AiMessage>, val incomplete_attachments: Boolean)



private fun request_messages(messages: List<AiMessage>): AiRequestHistory {
	val recent = messages.takeLast(24)
	val included_images = mutableSetOf<Pair<Int, Int>>()
	val included_text = mutableSetOf<Pair<Int, Int>>()
	var remaining_images = 6
	var remaining_text_files = 8
	var remaining_text_chars = 400_000
	var incomplete = false
	for (message_index in recent.indices.reversed()) {
		for (attachment_index in recent[message_index].attachments.indices.reversed()) {
			val attachment = recent[message_index].attachments[attachment_index]
			val key = message_index to attachment_index
			if (!attachment.data_base64.isNullOrBlank()) {
				if (remaining_images > 0) {
					included_images.add(key)
					remaining_images--
				} else incomplete = true
			}
			val text = attachment.text_content?.takeIf { it.isNotBlank() }
			if (text != null) {
				if (remaining_text_files > 0 && text.length <= remaining_text_chars) {
					included_text.add(key)
					remaining_text_files--
					remaining_text_chars -= text.length
				} else incomplete = true
			}
		}
	}
	val prepared = recent.mapIndexed { message_index, message ->
		message.copy(attachments = message.attachments.mapIndexedNotNull { attachment_index, attachment ->
			val key = message_index to attachment_index
			when {
				!attachment.data_base64.isNullOrBlank() -> attachment.takeIf { key in included_images }
				!attachment.text_content.isNullOrBlank() -> attachment.takeIf { key in included_text }
				else -> null
			}
		})
	}
	return AiRequestHistory(prepared, incomplete)
}



internal fun send_ai_message(config: AiConfig, messages: List<AiMessage>, system_prompt: String = ai_system_prompt): AiReply {
	val endpoint = ai_endpoint(config.provider, config.endpoint) ?: return AiReply(failure = "Invalid API URL")
	if (!valid_ai_key(config.api_key)) return AiReply(failure = "Missing API key")
	val model = config.model.trim().ifBlank { ai_default_model(config.provider) }
	if (model.isBlank()) return AiReply(failure = "Set a model ID in Assistant settings")
	if (messages.none { it.role == "user" }) return AiReply(failure = "Enter a message")
	val prepared_history = request_messages(messages)
	if (prepared_history.incomplete_attachments) return AiReply(failure = "The request would omit some attached content because the provider request limit was reached. Send fewer files or split the document into smaller parts.")
	val request_history = prepared_history.messages

	val anthropic = config.provider == AiProvider.ANTHROPIC
	val path = if (anthropic) "/messages" else "/chat/completions"
	var connection: HttpsURLConnection? = null
	return try {
		val request = URI(endpoint + path).toURL().openConnection() as HttpsURLConnection
		connection = request
		request.requestMethod = "POST"
		request.instanceFollowRedirects = false
		request.connectTimeout = 15000
		request.readTimeout = 90000
		request.useCaches = false
		request.doOutput = true
		request.setRequestProperty("Accept", "application/json")
		request.setRequestProperty("Content-Type", "application/json; charset=utf-8")
		if (anthropic) {
			request.setRequestProperty("x-api-key", config.api_key)
			request.setRequestProperty("anthropic-version", "2023-06-01")
		} else request.setRequestProperty("Authorization", "Bearer ${config.api_key}")

		val body = JSONObject().put("model", model)
		if (config.provider == AiProvider.DEEPSEEK) {
			body.put("max_tokens", 2048)
			if (model == "deepseek-v4-pro") {
				body.put("thinking", JSONObject().put("type", "enabled"))
				body.put("reasoning_effort", "high")
			} else body.put("thinking", JSONObject().put("type", "disabled"))
		}
		if (anthropic) {
			body.put("system", system_prompt)
			body.put("max_tokens", 2048)
			val anthropic_messages = JSONArray()
			for (message in request_history) {
				if (message.role == "system") continue
				anthropic_messages.put(JSONObject().put("role", message.role).put("content", anthropic_message_content(message)))
			}
			body.put("messages", anthropic_messages)
		} else {
			val openai_messages = JSONArray()
			openai_messages.put(JSONObject().put("role", "system").put("content", system_prompt))
			for (message in request_history) {
				if (message.role == "system") continue
				openai_messages.put(JSONObject().put("role", message.role).put("content", openai_message_content(message)))
			}
			body.put("messages", openai_messages)
		}
		val payload = body.toString().toByteArray(Charsets.UTF_8)
		try {
			request.outputStream.use { it.write(payload) }
		} finally {
			payload.fill(0)
		}

		val status = request.responseCode
		if (status !in 200..299) {
			val detail = error_detail(request, config.api_key)
			val has_images = request_history.any { message -> message.attachments.any { !it.data_base64.isNullOrBlank() } }
			return AiReply(status = status, detail = if (status == 400 && has_images)
				"The selected model may not support image input. $detail" else detail)
		}
		val response_body = read_body(request.inputStream, 4 * 1024 * 1024)
			?: return AiReply(status = status, failure = "The provider response was too large or could not be read")
		val response = runCatching { JSONObject(response_body) }.getOrNull()
			?: return AiReply(status = status, failure = "The provider returned an invalid response")
		val reply = if (anthropic) {
			extract_text(response.optJSONArray("content"))
		} else {
			val choice = response.optJSONArray("choices")?.optJSONObject(0)
			extract_text(choice?.optJSONObject("message")?.opt("content"))
		}
		if (reply.isBlank()) AiReply(status = status, failure = "The provider returned no text") else AiReply(text = reply.trim(), model = response.optString("model").takeIf { it.isNotBlank() },
			input_tokens = response.optJSONObject("usage")?.optLong(if (anthropic) "input_tokens" else "prompt_tokens", -1)?.takeIf { it >= 0 },
			output_tokens = response.optJSONObject("usage")?.optLong(if (anthropic) "output_tokens" else "completion_tokens", -1)?.takeIf { it >= 0 })
	} catch (_: SocketTimeoutException) {
		AiReply(failure = "The request timed out. Try again or check the VPN connection.")
	} catch (_: javax.net.ssl.SSLException) {
		AiReply(failure = "TLS connection failed")
	} catch (_: IOException) {
		AiReply(failure = "Cannot reach the provider. Check internet, DNS, and VPN.")
	} catch (error: Exception) {
		log_ai_failure("Provider request", error)
		AiReply(failure = "Could not send the request")
	} finally {
		connection?.disconnect()
	}
}
