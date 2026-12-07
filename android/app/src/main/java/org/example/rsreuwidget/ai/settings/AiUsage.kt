package org.example.rsreuwidget.ai

import android.content.Context
import java.time.YearMonth

internal data class AiUsageSummary(val month: String, val requests: Long, val unknown: Long, val input: Long, val output: Long, val embedding_requests: Long, val embedding_tokens: Long, val embedding_unknown: Long)

internal class AiUsage(context: Context) {
	private val prefs = context.applicationContext.getSharedPreferences("shh_ai_usage_v1", Context.MODE_PRIVATE)
	fun summary(): AiUsageSummary = synchronized(lock) {
		val month = YearMonth.now().toString()
		AiUsageSummary(month, prefs.getLong("$month.requests", 0), prefs.getLong("$month.unknown", 0), prefs.getLong("$month.input", 0), prefs.getLong("$month.output", 0), prefs.getLong("$month.embedding_requests", 0), prefs.getLong("$month.embedding_tokens", 0), prefs.getLong("$month.embedding_unknown", 0))
	}
	fun record(response: AiReply) = synchronized(lock) {
		val total = summary()
		val month = total.month
		val known = response.input_tokens != null && response.output_tokens != null
		prefs.edit().putLong("$month.requests", total.requests + 1)
			.putLong("$month.unknown", total.unknown + if (known) 0 else 1)
			.putLong("$month.input", total.input + (response.input_tokens ?: 0))
			.putLong("$month.output", total.output + (response.output_tokens ?: 0)).apply()
	}
	fun record_embedding(tokens: Long?) = synchronized(lock) {
		val total = summary()
		val month = total.month
		prefs.edit().putLong("$month.embedding_requests", total.embedding_requests + 1)
			.putLong("$month.embedding_tokens", total.embedding_tokens + (tokens ?: 0))
			.putLong("$month.embedding_unknown", total.embedding_unknown + if (tokens == null) 1 else 0).apply()
	}
	companion object { private val lock = Any() }
}
