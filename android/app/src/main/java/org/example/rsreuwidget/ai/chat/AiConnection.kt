package org.example.rsreuwidget.ai

import java.net.URI
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

internal enum class AiProvider(val label: String, val endpoint: String) {
	OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1"),
	DEEPSEEK("DeepSeek", "https://api.deepseek.com"),
	OPENAI("OpenAI", "https://api.openai.com/v1"),
	ANTHROPIC("Anthropic", "https://api.anthropic.com/v1"),
	CUSTOM("OpenAI-compatible", "")
}



internal fun ai_default_model(provider: AiProvider): String = when (provider) {
	AiProvider.OPENROUTER -> "openrouter/free"
	AiProvider.DEEPSEEK -> "deepseek-flash"
	else -> ""
}

// Not a data class: the generated toString() must never expose the key.
internal class AiConfig(val provider: AiProvider, val endpoint: String, val model: String, val api_key: String)

internal fun ai_endpoint(provider: AiProvider, value: String): String? {
	if (provider != AiProvider.CUSTOM) return provider.endpoint
	val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return null
	if (!uri.scheme.equals("https", ignoreCase = true) || uri.host == null || uri.rawUserInfo != null ||
		uri.rawQuery != null || uri.rawFragment != null || uri.port == 0 || uri.port > 65535) return null
	return uri.toASCIIString().trimEnd('/')
}



internal fun valid_ai_key(value: String): Boolean = value.isNotEmpty() && value.length <= 4096 && value.all { it in '!'..'~' }



internal enum class AiCheck { OK, AUTH, FORBIDDEN, PAYMENT, LIMIT, ENDPOINT, SERVER, NETWORK, TLS }

internal class AiResult(val kind: AiCheck, val status: Int? = null, val detail: String? = null, val exhausted: Boolean = false)



internal fun entered_ai_key(value: String): String =
	value.trim().removeSurrounding("\"").replaceFirst(Regex("^Bearer[ \\t]+", RegexOption.IGNORE_CASE), "").trim()



internal fun read_body(stream: java.io.InputStream?, limit: Int): String? {
	if (stream == null) return null
	return stream.bufferedReader(Charsets.UTF_8).use { reader ->
		val buffer = CharArray(4096)
		val body = StringBuilder()
		while (true) {
			val count = reader.read(buffer)
			if (count < 0) break
			if (body.length + count > limit) return null
			body.append(buffer, 0, count)
		}
		body.toString()
	}
}



internal fun error_detail(request: HttpsURLConnection, key: String): String? {
	val body = try { read_body(request.errorStream, 64 * 1024)?.trim() } catch (_: java.io.IOException) { null }
	if (body.isNullOrEmpty()) return null
	val message = when {
		body.startsWith("{") -> {
			val json = try { JSONObject(body) } catch (_: org.json.JSONException) { return null }
			val error = json.optJSONObject("error")
			(error?.opt("message") ?: json.opt("message") ?: json.opt("detail") ?: json.opt("error")) as? String
		}
		body.startsWith("<") -> {
			val page = org.jsoup.Jsoup.parse(body)
			listOf(page.title(), page.selectFirst("h1")?.text().orEmpty())
				.filter { it.isNotBlank() }.distinct().joinToString(" · ")
		}
		request.contentType?.substringBefore(';')?.trim().equals("text/plain", true) &&
			body.length <= 300 && body.none { it == '\n' || it == '\r' } -> body
		else -> null
	} ?: return null
	if (message.contains(key, ignoreCase = true) || Regex("(?i)(authorization|x-api-key)\\s*[:=]|bearer\\s+\\S{12,}|sk-[a-z0-9_-]+").containsMatchIn(message)) return null
	return message.replace(Regex("[\\p{C}\\s]+"), " ").trim().take(300).ifEmpty { null }
}



internal fun check_ai_connection(config: AiConfig): AiResult {
	val endpoint = ai_endpoint(config.provider, config.endpoint) ?: return AiResult(AiCheck.ENDPOINT)
	if (!valid_ai_key(config.api_key)) return AiResult(AiCheck.AUTH)
	val path = if (config.provider == AiProvider.OPENROUTER) "/key" else "/models"
	var connection: HttpsURLConnection? = null
	return try {
		val request = URI(endpoint + path).toURL().openConnection() as HttpsURLConnection
		connection = request
		request.requestMethod = "GET"
		request.instanceFollowRedirects = false
		request.connectTimeout = 10000
		request.readTimeout = 15000
		request.useCaches = false
		request.setRequestProperty("Accept", "application/json")
		if (config.provider == AiProvider.ANTHROPIC) {
			request.setRequestProperty("x-api-key", config.api_key)
			request.setRequestProperty("anthropic-version", "2023-06-01")
		} else request.setRequestProperty("Authorization", "Bearer ${config.api_key}")
		val status = request.responseCode
		if (status == 200) {
			val body = read_body(request.inputStream, 4 * 1024 * 1024) ?: return AiResult(AiCheck.ENDPOINT, status)
			val json = try { JSONObject(body) } catch (_: org.json.JSONException) { null }
			if (config.provider == AiProvider.OPENROUTER) {
				val data = json?.optJSONObject("data") ?: return AiResult(AiCheck.ENDPOINT, status)
				AiResult(AiCheck.OK, exhausted = data.optDouble("limit_remaining", Double.NaN) <= 0)
			} else if (json?.optJSONArray("data") != null) AiResult(AiCheck.OK) else AiResult(AiCheck.ENDPOINT, status)
		} else {
			val kind = when (status) {
				401 -> AiCheck.AUTH
				403 -> AiCheck.FORBIDDEN
				402 -> AiCheck.PAYMENT
				429 -> AiCheck.LIMIT
				in 500..599 -> AiCheck.SERVER
				else -> AiCheck.ENDPOINT
			}
			AiResult(kind, status, error_detail(request, config.api_key))
		}
	} catch (_: javax.net.ssl.SSLException) {
		AiResult(AiCheck.TLS)
	} catch (_: java.io.IOException) {
		AiResult(AiCheck.NETWORK)
	} finally {
		connection?.disconnect()
	}
}



internal fun ai_model_ids(config: AiConfig): List<String> {
	val endpoint = ai_endpoint(config.provider, config.endpoint) ?: error("Invalid endpoint")
	check(valid_ai_key(config.api_key))
	val request = URI(endpoint + "/models").toURL().openConnection() as HttpsURLConnection
	return try {
		request.requestMethod = "GET"
		request.instanceFollowRedirects = false
		request.connectTimeout = 10000
		request.readTimeout = 15000
		request.useCaches = false
		request.setRequestProperty("Accept", "application/json")
		if (config.provider == AiProvider.ANTHROPIC) {
			request.setRequestProperty("x-api-key", config.api_key)
			request.setRequestProperty("anthropic-version", "2023-06-01")
		} else request.setRequestProperty("Authorization", "Bearer ${config.api_key}")
		check(request.responseCode == 200)
		val body = read_body(request.inputStream, 8 * 1024 * 1024) ?: error("Model catalog too large")
		val data = JSONObject(body).getJSONArray("data")
		buildList {
			for (index in 0 until data.length()) {
				val id = data.optJSONObject(index)?.optString("id").orEmpty()
				if (id.isNotBlank() && id.length <= 256 && id.none { it.isISOControl() }) add(id)
			}
		}.distinct()
	} finally { request.disconnect() }
}
