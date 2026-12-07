package org.example.rsreuwidget.journal

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.net.HttpCookie
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class RememberedSession(context: Context) {
	private val store = context.getSharedPreferences("journal_session", Context.MODE_PRIVATE)
	private val alias = "shhdule_journal_session_v1"

	fun exists(): Boolean = store.contains("session") || store.contains("credentials")



	fun save_credentials(login: String, password: String): Boolean = runCatching {
		val plain = org.json.JSONArray().put(login).put(password).toString().toByteArray(Charsets.UTF_8)
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		cipher.init(Cipher.ENCRYPT_MODE, key(true) ?: error("Keystore unavailable"))
		try {
			val encrypted = cipher.doFinal(plain)
			store.edit().putString("credentials", Base64.encodeToString(encrypted, Base64.NO_WRAP))
				.putString("credentials_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP)).commit()
		} finally {
			plain.fill(0)
		}
	}.getOrDefault(false)



	fun credentials(): Pair<String, String>? {
		if (!store.contains("credentials")) return null
		return runCatching {
			val cipher = Cipher.getInstance("AES/GCM/NoPadding")
			cipher.init(Cipher.DECRYPT_MODE, key(false) ?: error("Missing key"),
				GCMParameterSpec(128, Base64.decode(store.getString("credentials_iv", ""), Base64.NO_WRAP)))
			val data = cipher.doFinal(Base64.decode(store.getString("credentials", ""), Base64.NO_WRAP))
			try {
				val values = org.json.JSONArray(data.toString(Charsets.UTF_8))
				values.getString(0) to values.getString(1)
			} finally {
				data.fill(0)
			}
		}.getOrNull()
	}



	fun clear_cookie() {
		store.edit().remove("session").remove("iv").remove("expires").commit()
	}



	private fun key(create: Boolean): SecretKey? {
		val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
		(keys.getKey(alias, null) as? SecretKey)?.let { return it }
		if (!create) return null
		return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
			init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
				.setBlockModes(KeyProperties.BLOCK_MODE_GCM)
				.setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
		}.generateKey()
	}



	fun save(cookie: HttpCookie): Boolean = runCatching {
		require(cookie.name == "PHPSESSID" && !cookie.hasExpired())
		val plain = cookie.value.toByteArray(Charsets.UTF_8)
		val cipher = Cipher.getInstance("AES/GCM/NoPadding")
		cipher.init(Cipher.ENCRYPT_MODE, key(true) ?: error("Keystore unavailable"))
		try {
			val encrypted = cipher.doFinal(plain)
			val lifetime = if (cookie.maxAge < 0) 7L * 86400 else minOf(cookie.maxAge, 7L * 86400)
			store.edit().putString("session", Base64.encodeToString(encrypted, Base64.NO_WRAP))
				.putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
				.putLong("expires", System.currentTimeMillis() + lifetime * 1000).commit()
		} finally {
			plain.fill(0)
		}
	}.getOrDefault(false)



	fun read(): HttpCookie? {
		if (!store.contains("session")) return null
		val result = runCatching {
			val remaining = (store.getLong("expires", 0) - System.currentTimeMillis()) / 1000
			require(remaining > 0)
			val cipher = Cipher.getInstance("AES/GCM/NoPadding")
			cipher.init(Cipher.DECRYPT_MODE, key(false) ?: error("Missing key"),
				GCMParameterSpec(128, Base64.decode(store.getString("iv", ""), Base64.NO_WRAP)))
			val data = cipher.doFinal(Base64.decode(store.getString("session", ""), Base64.NO_WRAP))
			try {
				val value = data.toString(Charsets.UTF_8)
				HttpCookie("PHPSESSID", value).apply { path = "/"; secure = true; isHttpOnly = true; maxAge = remaining; version = 0 }
			} finally {
				data.fill(0)
			}
		}.getOrNull()
		if (result == null) clear_cookie()
		return result
	}



	fun clear() {
		store.edit().clear().commit()
	}
}
