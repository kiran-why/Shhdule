package org.example.rsreuwidget.journal

import java.io.IOException
import java.net.URI
import org.jsoup.Connection
import org.jsoup.Jsoup
import org.jsoup.nodes.Document

internal const val journal_home = "https://edu.rsreu.ru/"
internal const val attestation_url = journal_home + "attestation"

internal class JournalRepository(context: android.content.Context) {
	private var session: Connection? = null
	private val remembered = RememberedSession(context.applicationContext)
	var remember_failed = false
		private set
	fun has_remembered_session(): Boolean = remembered.exists()



	private fun portal_url(base: String, location: String): String {
		val uri = URI(base).resolve(location)
		if (uri.scheme != "https" || uri.host != "edu.rsreu.ru" || uri.userInfo != null || (uri.port != -1 && uri.port != 443))
			throw JournalFormatException()
		return uri.toString()
	}



	private fun request(client: Connection, address: String): Connection = client.newRequest(portal_url(journal_home, address))
		.followRedirects(false).ignoreHttpErrors(true)



	private fun get_document(client: Connection, address: String): Document {
		var url = address
		repeat(5) {
			val response = request(client, url).method(Connection.Method.GET).execute()
			when (response.statusCode()) {
				301, 302, 303, 307, 308 -> url = portal_url(url, response.header("Location") ?: throw JournalFormatException())
				401, 403 -> throw JournalLoginException()
				200 -> return response.parse()
				else -> throw IOException("Portal HTTP error")
			}
		}
		throw IOException("Portal redirect limit")
	}



	fun login(login: String, password: String, remember: Boolean = false): AttestationSnapshot {
		val client = Jsoup.newSession().timeout(30000).maxBodySize(4 * 1024 * 1024)
		val page = get_document(client, journal_home)
		val form = page.selectFirst("form[name=auth_login]") ?: throw JournalFormatException()
		if (!form.attr("method").equals("post", true) || form.selectFirst("input[name=login]") == null || form.selectFirst("input[name=password]") == null)
			throw JournalFormatException()
		val fields = linkedMapOf<String, String>()
		for (field in form.select("input[type=hidden][name]")) {
			val name = field.attr("name")
			if (name.isNotBlank() && name != "login" && name != "password") fields[name] = field.attr("value")
		}
		if (fields["action"] != "app:auth/user.login" || fields.keys.none { it != "action" }) throw JournalFormatException()
		val destination = portal_url(page.location(), form.attr("action"))
		if (URI(destination).path != "/") throw JournalFormatException()
		fields["login"] = login
		fields["password"] = password
		val response = request(client, destination).referrer(page.location()).header("Origin", "https://edu.rsreu.ru")
			.method(Connection.Method.POST).data(fields).execute()
		when (response.statusCode()) {
			302, 303 -> {
				val target = portal_url(destination, response.header("Location") ?: throw JournalFormatException())
				if (URI(target).path != "/disciplines") throw JournalLoginException()
			}
			200, 401, 403 -> throw JournalLoginException()
			else -> throw IOException("Portal HTTP error")
		}
		val snapshot = parse_attestation(get_document(client, attestation_url))
		session = client
		remember_failed = false
		if (remember) {
			val cookie = client.cookieStore().get(URI(journal_home)).firstOrNull { it.name == "PHPSESSID" }
			remember_failed = cookie == null || !remembered.save(cookie)
		}
		return snapshot
	}



	fun refresh(): AttestationSnapshot {
		val client = session ?: run {
			val cookie = remembered.read() ?: throw JournalLoginException()
			Jsoup.newSession().timeout(30000).maxBodySize(4 * 1024 * 1024).also {
				it.cookieStore().add(URI(journal_home), cookie)
				session = it
			}
		}
		return try {
			val snapshot = parse_attestation(get_document(client, attestation_url))
			if (remembered.exists()) {
				val cookie = client.cookieStore().get(URI(journal_home)).firstOrNull { it.name == "PHPSESSID" }
				remember_failed = cookie == null || !remembered.save(cookie)
				if (remember_failed) remembered.clear()
			}
			snapshot
		} catch (error: JournalLoginException) {
			clear()
			throw error
		}
	}



	fun clear() {
		session?.cookieStore()?.removeAll()
		session = null
		remembered.clear()
		remember_failed = false
	}
}

internal class AttestationState(context: android.content.Context) {
	val repository = JournalRepository(context)
	var restore_attempted = false
	var snapshot: AttestationSnapshot? = null
	var selected = 0
	var loading = false
	var error: String? = null
	var signed_in = false
}
