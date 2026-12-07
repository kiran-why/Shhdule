package org.example.rsreuwidget.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONObject

internal class AiStore(context: Context) {
	private val store = context.getSharedPreferences("shh_ai_connection", Context.MODE_PRIVATE)
	private val alias = "shhdule_ai_connection_v1"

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



	fun save(config: AiConfig): Boolean = runCatching {
		val endpoint = ai_endpoint(config.provider, config.endpoint) ?: error("Invalid endpoint")
		require(valid_ai_key(config.api_key))
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		cipher.init(Cipher.ENCRYPT_MODE, key(true) ?: error("Keystore unavailable"))
		val data = JSONObject().put("provider", config.provider.name).put("endpoint", endpoint)
			.put("model", config.model).put("key", config.api_key).toString().toByteArray(Charsets.UTF_8)
		try {
			val encrypted = cipher.doFinal(data)
			store.edit().putString("data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
				.putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP)).commit()
		} finally {
			data.fill(0)
		}
	}.getOrDefault(false)



	fun read(): AiConfig? = runCatching {
		val encrypted = store.getString("data", null) ?: return null
		val iv = store.getString("iv", null) ?: return null
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		cipher.init(Cipher.DECRYPT_MODE, key(false) ?: error("Missing key"), GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
		val data = cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP))
		try {
			val json = JSONObject(data.toString(Charsets.UTF_8))
			val provider = AiProvider.valueOf(json.getString("provider"))
			val endpoint = ai_endpoint(provider, json.getString("endpoint")) ?: return null
			val api_key = json.getString("key")
			if (!valid_ai_key(api_key)) return null
			AiConfig(provider, endpoint, json.optString("model"), api_key)
		} finally {
			data.fill(0)
		}
	}.getOrNull()



	fun exists(): Boolean = store.contains("data")



	fun clear(): Boolean = store.edit().clear().commit()
}
