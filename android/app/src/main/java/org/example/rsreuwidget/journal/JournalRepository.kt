package org.example.rsreuwidget.journal

import java.io.IOException
import java.net.URI
import org.jsoup.Connection
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.example.rsreuwidget.library.Material
import org.example.rsreuwidget.library.MaterialSource
import org.example.rsreuwidget.library.parse_materials

internal const val journal_home = "https://edu.rsreu.ru/"
internal const val attestation_url = journal_home + "attestation"
internal const val marks_url = journal_home + "marks"
internal data class JournalResult(val attestation: AttestationSnapshot? = null, val marks: MarksSnapshot? = null)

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
				401 -> throw JournalLoginException()
				403 -> throw JournalAccessException()
				200 -> return response.parse()
				else -> throw IOException("Portal HTTP error")
			}
		}
		throw IOException("Portal redirect limit")
	}



	private fun fetch(client: Connection, marks: Boolean): JournalResult = if (marks)
		JournalResult(marks = parse_marks(get_document(client, marks_url)))
	else JournalResult(attestation = parse_attestation(get_document(client, attestation_url)))



	private fun authenticate(login: String, password: String, remember: Boolean): Connection {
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
			200, 401 -> throw JournalLoginException()
			403 -> throw JournalAccessException()
			else -> throw IOException("Portal HTTP error")
		}
		session = client
		remember_failed = false
		if (remember) {
			val cookie = client.cookieStore().get(URI(journal_home)).firstOrNull { it.name == "PHPSESSID" }
			val credentials_saved = remembered.save_credentials(login, password)
			val cookie_saved = cookie != null && remembered.save(cookie)
			remember_failed = !credentials_saved
			if (!cookie_saved) remembered.clear_cookie()
		}
		return client
	}



	fun login(login: String, password: String, remember: Boolean = true, marks: Boolean = false): JournalResult =
		fetch(authenticate(login, password, remember), marks)



	private fun <T> authorized(operation: (Connection) -> T): T {
		val client = session ?: run {
			val cookie = remembered.read()
			if (cookie == null) {
				val credentials = remembered.credentials() ?: throw JournalLoginException()
				try {
					authenticate(credentials.first, credentials.second, true)
				} catch (error: JournalLoginException) {
					remembered.clear()
					throw error
				}
			} else Jsoup.newSession().timeout(30000).maxBodySize(4 * 1024 * 1024).also {
				it.cookieStore().add(URI(journal_home), cookie)
				session = it
			}
		}
		return try {
			val result = operation(client)
			if (remembered.exists()) {
				val cookie = client.cookieStore().get(URI(journal_home)).firstOrNull { it.name == "PHPSESSID" }
				remember_failed = cookie == null || !remembered.save(cookie)
				if (remember_failed) remembered.clear_cookie()
			}
			result
		} catch (error: JournalLoginException) {
			session = null
			remembered.clear_cookie()
			val credentials = remembered.credentials() ?: throw error
			try {
				operation(authenticate(credentials.first, credentials.second, true))
			} catch (login_error: JournalLoginException) {
				remembered.clear()
				throw login_error
			}
		}
	}



	fun refresh(marks: Boolean = false): JournalResult = authorized { fetch(it, marks) }



	fun library_materials(login: String? = null, password: String? = null): List<Material> {
		if (login != null && password != null) {
			clear()
			authenticate(login, password, true)
		}
		return authorized { client ->
			val home = get_document(client, journal_home + "disciplines")
			if (home.selectFirst("form[name=auth_login]") != null) throw JournalLoginException()
			val pages = linkedMapOf(home.location() to home)
			// Only follow discipline links actually supplied by the authenticated portal.
			val links = home.select("a[href]").mapNotNull { anchor ->
				val address = runCatching { portal_url(home.location(), anchor.absUrl("href")) }.getOrNull() ?: return@mapNotNull null
				val uri = URI(address)
				address.takeIf { (uri.path.startsWith("/disciplines/") || uri.path == "/disciplines" && uri.query != null) && uri.fragment == null && it !in pages }
			}.distinct().take(20)
			for (address in links) {
				val document = get_document(client, address)
				if (document.selectFirst("form[name=auth_login]") != null) throw JournalLoginException()
				pages[address] = document
			}
			pages.flatMap { (address, document) -> parse_materials(document, MaterialSource("РГРТУ · учебные дисциплины", address)) }.distinctBy { it.url }
		}
	}



	// Do not forward portal session cookies to the separate E-library host.
	fun library_cookie(address: java.net.URL): String? {
		if (address.protocol != "https" || address.host != "edu.rsreu.ru" || address.userInfo != null || address.port !in listOf(-1, 443)) return null
		return session?.cookieStore()?.get(URI(journal_home))?.firstOrNull { it.name == "PHPSESSID" && !it.hasExpired() }?.let { "${it.name}=${it.value}" }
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
	var snapshot: AttestationSnapshot? = null
	var marks_snapshot: MarksSnapshot? = null
	var marks_selected = 0
	val attempted = BooleanArray(2)
	var selected = 0
	var loading = false
	var error: String? = null
	var signed_in = false
}
