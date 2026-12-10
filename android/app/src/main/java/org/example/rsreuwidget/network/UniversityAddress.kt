package org.example.rsreuwidget.network

import java.net.URL

internal fun is_university_url(url: URL): Boolean = url.protocol == "https" && url.userInfo == null &&
	(url.port == -1 || url.port == 443) && (url.host.equals("rsreu.ru", true) || url.host.endsWith(".rsreu.ru", true))
