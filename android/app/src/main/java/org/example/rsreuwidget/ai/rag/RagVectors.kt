package org.example.rsreuwidget.ai

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

internal object RagVectors {
	const val model = "text-embedding-3-small"
	const val dimensions = 256
	const val batch_size = 16
	const val max_passages = 4096
	const val index_key = "openai/text-embedding-3-small/256/v1"

	fun encode(values: FloatArray): ByteArray {
		require(values.size == dimensions && values.all { it.isFinite() })
		return ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN).apply { for (value in values) putFloat(value) }.array()
	}

	fun decode(bytes: ByteArray): FloatArray? {
		if (bytes.size != dimensions * 4) return null
		val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
		return FloatArray(dimensions) { buffer.float }.takeIf { it.all(Float::isFinite) }
	}

	fun similarity(a: FloatArray, b: FloatArray): Double {
		if (a.size != b.size || a.isEmpty()) return 0.0
		var dot = 0.0; var norm_a = 0.0; var norm_b = 0.0
		for (i in a.indices) {
			val x = a[i].toDouble(); val y = b[i].toDouble()
			dot += x * y; norm_a += x * x; norm_b += y * y
		}
		return if (norm_a > 0.0 && norm_b > 0.0) (dot / sqrt(norm_a * norm_b)).coerceIn(-1.0, 1.0) else 0.0
	}

	// Reciprocal rank fusion avoids comparing incompatible lexical and cosine score scales.
	fun fuse(lexical: List<Long>, semantic: List<Long>, limit: Int): List<Long> {
		val scores = linkedMapOf<Long, Double>()
		for (ranking in listOf(lexical.distinct(), semantic.distinct())) for ((index, id) in ranking.withIndex()) {
			scores[id] = (scores[id] ?: 0.0) + 1.0 / (60 + index + 1)
		}
		return scores.entries.sortedByDescending { it.value }.take(limit).map { it.key }
	}
}
