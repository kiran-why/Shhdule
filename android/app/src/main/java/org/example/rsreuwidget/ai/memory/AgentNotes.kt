package org.example.rsreuwidget.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class AgentNotes(context: Context) {
	private val prefs = context.applicationContext.getSharedPreferences("shh_agent_notes_v1", Context.MODE_PRIVATE)
	var memory_enabled: Boolean
		get() = prefs.getBoolean("enabled", false)
		set(value) { prefs.edit().putBoolean("enabled", value).apply() }

	private fun key(create: Boolean): SecretKey? {
		val alias = "shhdule_agent_notes_v1"
		val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
		(keys.getKey(alias, null) as? SecretKey)?.let { return it }
		if (!create) return null
		return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
			init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
				.setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
		}.generateKey()
	}

	fun read(): List<AgentNote> = synchronized(lock) {
		val stored = prefs.getString("data", null) ?: return@synchronized emptyList()
		val raw = Base64.decode(stored, Base64.NO_WRAP)
		require(raw.size > 28)
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		cipher.init(Cipher.DECRYPT_MODE, key(false) ?: error("Missing notes key"), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
		val plaintext = cipher.doFinal(raw, 12, raw.size - 12)
		try {
			val array = JSONArray(plaintext.toString(Charsets.UTF_8))
			(0 until minOf(array.length(), 100)).map { index ->
				val item = array.getJSONObject(index)
				AgentNote(item.getString("id"), item.getString("trigger"), item.getString("content"), item.optBoolean("subject"))
			}
		} finally { plaintext.fill(0); raw.fill(0) }
	}

	private fun write(notes: List<AgentNote>): Boolean {
		require(notes.size <= 100)
		val array = JSONArray()
		for (note in notes) array.put(JSONObject().put("id", note.id).put("trigger", note.trigger).put("content", note.content).put("subject", note.subject))
		val bytes = array.toString().toByteArray(Charsets.UTF_8)
		try {
			val cipher = Cipher.getInstance("AES/GCM/NoPadding")
			cipher.init(Cipher.ENCRYPT_MODE, key(true) ?: error("Keystore unavailable"))
			return prefs.edit().putString("data", Base64.encodeToString(cipher.iv + cipher.doFinal(bytes), Base64.NO_WRAP)).commit()
		} finally { bytes.fill(0) }
	}

	fun save(note: AgentNote): Boolean = synchronized(lock) {
		require(note.trigger.length in 1..160 && RagText.terms(note.trigger).isNotEmpty() && note.content.length in 1..2000)
		require(!AgentNoteMatch.likely_secret(note.trigger + "\n" + note.content))
		val notes = read().filterNot { it.id == note.id }
		write(notes + note)
	}

	fun delete(id: String): Boolean = synchronized(lock) { write(read().filterNot { it.id == id }) }

	companion object { private val lock = Any() }
}
