package org.example.rsreuwidget.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.jsoup.Jsoup
import org.jsoup.nodes.Document



internal fun university_connection(context: Context, url: URL): HttpsURLConnection {
	check(is_university_url(url)) { "Invalid university URL" }
	return url.openConnection() as HttpsURLConnection
}



internal fun university_html(context: Context, address: String, timeout_ms: Int, size_limit: Int,
	follow_redirects: Boolean = true, user_agent: String = "Shhdule/1.2.1 (university client)"): Document =
	Jsoup.connect(address).userAgent(user_agent).header("Accept", "text/html,application/xhtml+xml")
		.timeout(timeout_ms).maxBodySize(size_limit).followRedirects(follow_redirects).get()



internal fun university_failure(error: Throwable): String {
	val chain = generateSequence(error) { it.cause }.take(6).toList()
	val message = chain.joinToString(" ") { it.message.orEmpty() }
	val lower = message.lowercase(java.util.Locale.ROOT)
	return when {
		chain.any { it is SecurityException } -> "Network permission denied"
		chain.any { it is java.net.UnknownHostException } -> "DNS"
		chain.any { it is java.net.SocketTimeoutException } -> "Timeout"
		chain.any { it is java.net.SocketException } && ("eperm" in lower || "eacces" in lower || "permission denied" in lower || "operation not permitted" in lower) -> "Socket: permission denied (VPN policy possible)"
		chain.any { it is java.net.SocketException } && ("enetunreach" in lower || "ehostunreach" in lower || "network is unreachable" in lower || "no route to host" in lower) -> "Socket: no route"
		chain.any { it is java.net.SocketException } && ("econnreset" in lower || "reset" in lower) -> "Socket: connection reset"
		chain.any { it is java.net.ConnectException } -> "Socket: connection failed"
		chain.any { it is java.net.SocketException } -> "Socket: connection error"
		chain.any { it is javax.net.ssl.SSLException } -> "TLS"
		"Not a PDF" in message -> "Not PDF / sign-in required"
		"No readable PDF" in message -> "No readable PDF pages"
		"cancelled" in message -> "Time limit / cancelled"
		"Invalid download URL" in message -> "Redirect outside RSREU HTTPS"
		else -> Regex("HTTP [0-9]{3}").find(message)?.value ?: error.javaClass.simpleName
	}
}



private fun probe_university(context: Context, address: String): String = runCatching {
	val url = URL(address)
	val connection = university_connection(context, url)
	try {
		connection.connectTimeout = 5000
		connection.readTimeout = 5000
		connection.instanceFollowRedirects = false
		connection.setRequestProperty("User-Agent", "Shhdule/1.2.1 (university client)")
		connection.setRequestProperty("Accept", "text/html,application/xhtml+xml")
		val status = connection.responseCode
		if (status in 300..399) {
			val target = connection.getHeaderField("Location")?.let { runCatching { URL(url, it) }.getOrNull() }
			"HTTP $status (redirect to ${target?.host ?: "unknown"})"
		} else "HTTP $status"
	} finally { connection.disconnect() }
}.getOrElse { university_failure(it) }



internal fun university_route_report(context: Context): String {
	val manager = context.getSystemService(ConnectivityManager::class.java)
	val active = manager?.activeNetwork?.let { manager.getNetworkCapabilities(it) }
	val vpn = active?.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
	val result = StringBuilder("VPN: ${vpn ?: "unknown"}")
	for ((label, address) in listOf(
		"Schedule" to "https://rasp.rsreu.ru/schedule-frame/group",
		"Physics catalog" to "https://rsreu.ru/faculties/fe/kafedri/oief/menu-1603")) {
		result.append("\n").append(label).append(": ").append(probe_university(context, address))
	}
	return result.toString()
}
