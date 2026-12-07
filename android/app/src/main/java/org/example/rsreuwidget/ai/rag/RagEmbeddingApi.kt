package org.example.rsreuwidget.ai

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import javax.net.ssl.HttpsURLConnection

internal data class RagEmbeddingResult(val vectors: List<FloatArray>, val input_tokens: Long?)

internal fun request_rag_embeddings(config: AiConfig, texts: List<String>): RagEmbeddingResult {
	require(config.provider == AiProvider.OPENAI && valid_ai_key(config.api_key))
	require(texts.size in 1..RagVectors.batch_size && texts.all { it.isNotBlank() && it.toByteArray(Charsets.UTF_8).size <= 8000 })
	val connection = URI("https://api.openai.com/v1/embeddings").toURL().openConnection() as HttpsURLConnection
	try {
		connection.requestMethod = "POST"
		connection.instanceFollowRedirects = false
		connection.connectTimeout = 15000
		connection.readTimeout = 90000
		connection.useCaches = false
		connection.doOutput = true
		connection.setRequestProperty("Authorization", "Bearer ${config.api_key}")
		connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
		val payload = JSONObject().put("model", RagVectors.model).put("dimensions", RagVectors.dimensions)
			.put("encoding_format", "float").put("input", JSONArray(texts)).toString().toByteArray(Charsets.UTF_8)
		try { connection.outputStream.use { it.write(payload) } } finally { payload.fill(0) }
		val status = connection.responseCode
		if (status !in 200..299) throw IOException("Embeddings HTTP $status")
		val response = JSONObject(read_body(connection.inputStream, 2 * 1024 * 1024) ?: throw IOException("Embedding response too large"))
		val data = response.getJSONArray("data")
		val result = arrayOfNulls<FloatArray>(texts.size)
		require(data.length() == texts.size)
		for (index in 0 until data.length()) {
			val item = data.getJSONObject(index)
			val position = item.getInt("index")
			require(position in result.indices && result[position] == null)
			val values = item.getJSONArray("embedding")
			require(values.length() == RagVectors.dimensions)
			val vector = FloatArray(values.length()) { values.getDouble(it).toFloat() }
			require(vector.all { it.isFinite() })
			result[position] = vector
		}
		return RagEmbeddingResult(result.map { requireNotNull(it) }, response.optJSONObject("usage")?.optLong("prompt_tokens", -1)?.takeIf { it >= 0 })
	} finally { connection.disconnect() }
}
