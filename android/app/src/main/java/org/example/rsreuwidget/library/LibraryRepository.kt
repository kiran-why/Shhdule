package org.example.rsreuwidget.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject
import org.example.rsreuwidget.network.is_university_url
import org.example.rsreuwidget.network.university_connection
import org.example.rsreuwidget.network.university_html
import org.jsoup.nodes.Document

internal data class Material(val title: String, val url: String, val department: String, val source_url: String = "")
internal data class SavedMaterial(val title: String, val uri: String, val source: String = "")
internal data class MaterialSource(val name: String, val url: String, val catalog_if_empty: Boolean = false)
private const val math_students = "https://rsreu.ru/faculties/faitu/kafedri/vm/menu-1193"
private const val radio_students = "https://rsreu.ru/faculties/frt/kafedri/tor/menu-384"
internal val material_sources = listOf(
	MaterialSource("АСУ", "https://rsreu.ru/faculties/faitu/kafedri/kafedra-avtomatizirovannykh-sistem-upravleniya/metodicheskie-materialy"),
	MaterialSource("АИТУ", "https://rsreu.ru/faculties/faitu/kafedri/aitu/metodicheskie-materialy"),
	MaterialSource("Высшая математика", "https://rsreu.ru/faculties/faitu/kafedri/vm/literatura"),
	MaterialSource("Высшая математика — Студентам", math_students),
	MaterialSource("Физика", "https://rsreu.ru/faculties/fe/kafedri/oief/menu-1603"),
	MaterialSource("Физика (ЭБС)", "https://rsreu.ru/faculties/fe/kafedri/oief/metodicheskie-materialy"),
	MaterialSource("ВПМ", "https://rsreu.ru/faculties/fvt/kafedri/vpm/metodicheskie-materialy", catalog_if_empty = true),
	MaterialSource("ТОР", radio_students),
	MaterialSource("ЭВМ", "https://rsreu.ru/faculties/fvt/kafedri/evm/laboratornyj-praktikum", catalog_if_empty = true),
	MaterialSource("ИБ", "https://quality.rsreu.ru/faculties/fvt/kafedri/ib/metodicheskie-materialy", catalog_if_empty = true),
	MaterialSource("Химия", "https://quality.rsreu.ru/faculties/fe/kafedri/kafedra-khimicheskoj-tekhnologii/metodicheskie-materialy", catalog_if_empty = true),
	MaterialSource("Иностранный язык", "https://books.rsreu.ru/faculties/ief/kafedri/in-yaz/metodicheskie-materialy", catalog_if_empty = true),
	MaterialSource("ИФП", "https://ftanms.rsreu.ru/faculties/ief/kafedri/iif/metodicheskie-materialy", catalog_if_empty = true)
)
private val math_calculations = listOf(
	"Требования к оформлению типовых расчётов" to "1952-trebovaniya-k-oformleniyu-tipovykh-raschetov",
	"Типовой расчёт: Элементарная математика" to "15903-2021-tipovoj-raschet-1-elementarnaya-matematika",
	"Типовой расчёт: Линейная алгебра" to "15904-2021-tipovoj-raschet-2-linejnaya-algebra",
	"Типовой расчёт: Векторная алгебра и аналитическая геометрия" to "15905-2021-tipovoj-raschet-3-vektornaya-algebra-analiticheskaya-geometriya",
	"РГР: Векторная алгебра (Львова, 2024)" to "19566-vektornaya-algebra-lvova",
	"Типовой расчёт: Пределы и непрерывность" to "15906-2021-tipovoj-raschet-4-predel-i-nepreryvnost",
	"Типовой расчёт: Дифференциальное исчисление функции одной переменной" to "18802-tr-differentsialnoe-ischislenie-funktsii-odnoj-dejstvitelnoj-peremennoj",
	"Типовой расчёт: Интегральное исчисление" to "3684-tipovoj-raschet-6-integr-isch-2013",
	"Типовой расчёт: Линейные пространства" to "3685-tipovoj-raschet-7-linejnye-prostranstva-2013",
	"Типовой расчёт: Функции нескольких переменных" to "3686-tipovoj-raschet-8-fmp-2013",
	"Типовой расчёт: Дифференциальные уравнения и системы" to "3687-tipovoj-raschet-9-du-sdu-2013",
	"РГР: Дифференциальные уравнения (2023)" to "17974-mu-differentsialnyeuravneniya-rgr",
	"Типовой расчёт: Ряды" to "8308-tr-ryady-30-12-2016",
	"Типовой расчёт: Кратные, криволинейные и поверхностные интегралы. Теория поля" to "8307-tr-kratnye-integraly-teoriya-polya-30-12-2016",
	"Типовой расчёт: Теория функций комплексного переменного" to "2402-tfkp-tipovoj-raschjot",
	"Типовой расчёт: Теория вероятностей и математическая статистика" to "6844-tr-teoriya-veroyatnostej-i-ms",
	"РГР: Математическая статистика" to "19517-elkina-konyukhov-matem-statistika-rgr"
).map { (title, path) -> Material(title, "https://rsreu.ru/component/docman/doc_download/$path", "Высшая математика — Студентам", math_students) }
private val informatics_materials = listOf(
	Material("Информатика: практические занятия (2020)", "https://elib.rsreu.ru/ebs/download/2774", "Информатика", "https://web-edu.rsreu.ru/res/programs-file-storage/599391510dc6f1b3.pdf#page=7"),
	Material("Информатика: лабораторные работы (2020)", "https://elib.rsreu.ru/ebs/download/2786", "Информатика", "https://web-edu.rsreu.ru/res/programs-file-storage/599391510dc6f1b3.pdf#page=7"),
	Material("Информатика: лабораторные работы (ВПМ, 2020)", "https://elib.rsreu.ru/ebs/download/2562", "Информатика", "https://web-edu.rsreu.ru/res/programs-file-storage/981c6fc0ca9668fc.pdf#page=19"),
	Material("Информатика: практические занятия (2023)", "https://elib.rsreu.ru/ebs/download/3577", "Информатика", "https://web-edu.rsreu.ru/res/programs-file-storage/f571502092bddfc4.pdf#page=31"),
	Material("Теоретические основы информатики: лабораторные работы", "https://elib.rsreu.ru/ebs/download/3021", "Информатика", "https://web-edu.rsreu.ru/res/programs-file-storage/4b8ecb6396a76e10.pdf#page=6"),
	Material("Основы информатики: лабораторные работы", "https://elib.rsreu.ru/ebs/download/1507", "Информатика", "https://web-edu.rsreu.ru/res/programs-file-storage/08c7224b0855b332.pdf#page=13"),
	Material("Каталог ВПМ: учебные материалы", "https://rsreu.ru/faculties/fvt/kafedri/vpm/metodicheskie-materialy", "Информатика", "https://rsreu.ru/faculties/fvt/kafedri/vpm/metodicheskie-materialy")
)
private val radio_materials = listOf(
	"Лекции: Радиотехнические цепи и сигналы. Часть 1, раздел 1" to "13681-rttsis-lektsii-chast-1-razdel-1",
	"Лекция: Основы радиотехники. Раздел 3" to "13702-osnovy-radiotekhniki-razdel-3-lektsii-avdeev-v-v-1",
	"Лекция: Сложные сигналы в СПР. Раздел 4" to "13703-slozhnye-signaly-v-spr"
).map { (title, path) -> Material(title, "https://rsreu.ru/component/docman/doc_download/$path", "ТОР", radio_students) } +
	listOf(6873, 6874, 6885, 7024, 7187, 7188, 7189).mapIndexed { index, id ->
		val number = index + 1
		Material("Основы программирования ЦСП. Тема $number", "https://rsreu.ru/component/docman/doc_download/$id-osnovy-programmirovaniya-tssp-tema-$number", "ТОР", radio_students)
	}
private val math_course_materials = listOf(
	Material("Краткий курс математики. Часть 1", "https://elib.rsreu.ru/ebs/download/2128", "Высшая математика", "https://web-edu.rsreu.ru/res/programs-file-storage/b6f5803c1cb4093e.pdf#page=9"),
	Material("Краткий курс математики. Часть 2", "https://elib.rsreu.ru/ebs/download/699", "Высшая математика", "https://web-edu.rsreu.ru/res/programs-file-storage/b6f5803c1cb4093e.pdf#page=8"),
	Material("Краткий курс математики. Часть 3 (Дискретная математика)", "https://rsreu.ru/component/docman/doc_download/4506-kratkij-kurs-matematiki-chast-3", "Высшая математика"),
	Material("Краткий курс математики. Часть 4 (Теория вероятностей и математическая статистика)", "https://rsreu.ru/component/docman/doc_download/4507-kratkij-kurs-matematiki-chast-4", "Высшая математика")
)
private val initial_materials = listOf(
	Material("Технологии программирования — методические указания", "https://elib.rsreu.ru/ebs/download/4136", "АСУ"),
	Material("Службы Active Directory, DNS и DHCP — лабораторные работы", "https://elib.rsreu.ru/ebs/download/4123", "АСУ"),
	Material("Теория информационных процессов и систем — лабораторные работы", "https://elib.rsreu.ru/ebs/download/4197", "АСУ"),
	Material("Конспект лекций по проектированию цифровых устройств (англ.)", "https://elib.rsreu.ru/ebs/download/3889", "АИТУ"),
	Material("Аналитическая геометрия: методические указания", "https://rsreu.ru/component/docman/doc_download/20079-analit-geometriya-bogatova", "Высшая математика"),
	Material("Опорные конспекты по высшей математике. Часть 1", "https://rsreu.ru/component/docman/doc_download/1514-buhenskiy-opornye-konspekt-1", "Высшая математика"),
	Material("Опорные конспекты по высшей математике. Часть 2", "https://rsreu.ru/component/docman/doc_download/1887-buhenskii-elkina-maslova-opornie-konsp-po-vm-p2-19-05", "Высшая математика"),
	Material("Опорные конспекты по высшей математике. Часть 3", "https://rsreu.ru/component/docman/doc_download/1926-buhenskii-elkina-lukjanova-opornie-konsp-po-vm-p3", "Высшая математика"),
	Material("Физика. Краткий курс лекций. Часть 1", "https://rsreu.ru/component/docman/doc_download/17238-fizika-kratkij-kurs-lektsij-chast-1", "Физика"),
	Material("Физика. Краткий курс лекций. Часть 2", "https://rsreu.ru/component/docman/doc_download/17239-fizika-kratkij-kurs-lektsij-chast-2", "Физика"),
	Material("Физика. Краткий курс лекций. Часть 3", "https://rsreu.ru/component/docman/doc_download/17240-fizika-kratkij-kurs-lektsij-chast-3", "Физика"),
	Material("Физика. Краткий курс лекций. Часть 4", "https://rsreu.ru/component/docman/doc_download/17241-fizika-kratkij-kurs-lektsij-chast-4", "Физика"),
	Material("Практические занятия по физике. Часть 1", "https://rsreu.ru/component/docman/doc_download/17242-prakticheskie-zanyatiya-po-fizike-chast-1", "Физика"),
	Material("Комплект методических указаний (л. 353)", "https://rsreu.ru/component/docman/doc_download/20647-1-j-sem-l-353", "Физика"),
	Material("Каталог методических материалов", "https://rsreu.ru/faculties/fvt/kafedri/vpm/metodicheskie-materialy", "ВПМ"),
	Material("Каталог методических материалов и лекций", "https://rsreu.ru/faculties/frt/kafedri/tor/menu-384", "ТОР")
)
private val material_link = Regex("https?://elib\\.rsreu\\.ru/ebs/download/([0-9]+)/?", RegexOption.IGNORE_CASE)
private const val maximum_pdf_size = 64L * 1024 * 1024



internal fun material_download_url(value: String): String? {
	val url = runCatching { URL(value.trim()) }.getOrNull() ?: return null
	if (url.protocol !in listOf("http", "https") || url.userInfo != null ||
		(url.port != -1 && url.port != 443 && !(url.protocol == "http" && url.port == 80))) return null
	if (!url.host.equals("rsreu.ru", true) && !url.host.endsWith(".rsreu.ru", true)) return null
	val normalized = URL("https", url.host, url.file).toExternalForm()
	val elib = material_link.matchEntire(normalized)
	if (elib != null) return "https://elib.rsreu.ru/ebs/download/${elib.groupValues[1]}"
	if (url.path.endsWith(".pdf", true)) return normalized
	if (url.path.matches(Regex("/component/docman/doc_download/[0-9]+(?:-[^/]+)?/?", RegexOption.IGNORE_CASE))) return normalized
	val query = url.query.orEmpty().split('&').toSet()
	if (url.path.endsWith("/index.php") && "option=com_docman" in query && "task=doc_download" in query &&
		query.any { it.matches(Regex("gid=[0-9]+")) }) return normalized
	return null
}



internal fun parse_materials(document: Document, source: MaterialSource): List<Material> {
	val materials = mutableListOf<Material>()
	val article = document.selectFirst(".item-page, [itemprop=articleBody]") ?: document
	for (anchor in article.select("a[href]")) {
		val link = material_download_url(anchor.absUrl("href")) ?: continue
		val container = anchor.closest("tr")?.takeIf { it.childrenSize() >= 2 && it.text().length <= 1800 }
			?: anchor.closest("li") ?: anchor.closest("p, h4, h5, blockquote") ?: anchor.parent() ?: continue
		val anchor_title = anchor.text().trim()
		if (anchor_title.isBlank()) continue
		if (source.name == "ТОР" && Regex("\\((?:docx?|zip|ppsx?|pptx?)\\s*~", RegexOption.IGNORE_CASE).containsMatchIn(container.text()) &&
			!Regex("\\(pdf\\s*~", RegexOption.IGNORE_CASE).containsMatchIn(container.text())) continue
		val sibling_text = container.select("a[href]").filter { material_download_url(it.absUrl("href")) == link }.joinToString(" ") { it.text().trim() }.trim()
		val title = if ((source.name.startsWith("Высшая математика") || source.name == "ТОР") && sibling_text.length >= 8) sibling_text
		else if (material_link.matches(link) && container.tagName() == "tr" ||
			anchor_title.length < 8 || anchor_title.startsWith("http", true) || anchor_title.equals("скачать", true))
			container.text().replace(material_link, "").trim().trimEnd('–', '-', ':', '.', ' ')
		else anchor_title
		if (title.length < 8 || title.length > 1800) continue
		materials.add(Material(title, link, source.name, source.url))
	}

	// Some department tables print E-library URLs without hyperlinks.
	for (element in article.select("tr, p, li, h4, h5")) {
		val text = element.text()
		if (text.length > 1800) continue
		for (match in material_link.findAll(text)) {
			val link = material_download_url(match.value) ?: continue
			if (materials.any { it.url == link }) continue
			val title = text.replace(material_link, "").trim().trimEnd('–', '-', ':', '.', ' ')
			if (title.length >= 8) materials.add(Material(title, link, source.name, source.url))
		}
	}
	return materials.distinctBy { it.url }
}



internal fun material_source_url(material: Material): String = material.source_url.ifBlank {
	material_sources.firstOrNull { it.name == material.department }?.url.orEmpty()
}



private fun material_key(material: Material): String {
	val docman = Regex("/component/docman/doc_download/([0-9]+)").find(material.url)
	return docman?.let { "docman:${it.groupValues[1]}" } ?: material.url
}



private fun merge_materials(materials: List<Material>): List<Material> {
	val fixed = math_calculations + informatics_materials + radio_materials + math_course_materials + initial_materials.filter {
		material_download_url(it.url) != null
	}
	val departments = materials.map { it.department }.toSet()
	val defaults = initial_materials.filter { it.department !in departments }
	return (fixed + materials + defaults).distinctBy(::material_key)
}



internal fun read_materials(context: Context): List<Material> {
	val cached = runCatching {
		val data = JSONArray(context.getSharedPreferences("campus", Context.MODE_PRIVATE).getString("library", "[]"))
		List(data.length()) { index ->
			val item = data.getJSONObject(index)
			Material(item.getString("title"), item.getString("url"), item.getString("department"), item.optString("source_url").ifBlank {
				if (item.getString("department") == "ТОР") "https://ftanms.rsreu.ru/faculties/frt/kafedri/tor/menu-390" else ""
			})
		}
	}.getOrDefault(emptyList())
	return merge_materials(cached)
}



internal data class MaterialRefresh(val entries: List<Material>, val errors: Set<String>, val retained: Boolean)

internal fun refresh_materials(context: Context): MaterialRefresh {
	val previous = read_materials(context)
	val materials = mutableListOf<Material>()
	val errors = linkedSetOf<String>()
	var retained = false
	for (source in material_sources) {
		try {
			val document = university_html(context, source.url, 15000, 3 * 1024 * 1024)
			val entries = parse_materials(document, source)
			if (entries.isEmpty() && source.catalog_if_empty) {
				materials.add(Material("Каталог методических материалов", source.url, source.name, source.url))
			} else {
				check(entries.isNotEmpty()) { "Empty material directory" }
				materials.addAll(entries)
			}
		} catch (error: Exception) {
			errors.add(org.example.rsreuwidget.settings.load_error_code(error))
			android.util.Log.w("shh-library", "Material source refresh failed", error)
			val cached = previous.filter { it.department == source.name }
			retained = retained || cached.isNotEmpty()
			materials.addAll(cached)
			if (cached.isEmpty() && source.catalog_if_empty)
				materials.add(Material("Каталог методических материалов", source.url, source.name, source.url))
		}
	}
	val result = merge_materials(materials)
	val data = JSONArray()
	for (item in result) data.put(JSONObject().put("title", item.title).put("url", item.url).put("department", item.department).put("source_url", item.source_url))
	context.getSharedPreferences("campus", Context.MODE_PRIVATE).edit().putString("library", data.toString()).apply()
	return MaterialRefresh(result, errors, retained)
}



internal fun download_material(context: Context, material: Material, size_limit: Long = maximum_pdf_size, timeout_ms: Int = 0, stopped: () -> Boolean = { false }, cookie_header: (URL) -> String? = { null }): File {
	var url = URL(material.url)
	for (attempt in 0..5) {
		check(!stopped()) { "Download cancelled" }
		check(is_university_url(url)) { "Invalid download URL" }
		val connection = university_connection(context, url)
		connection.connectTimeout = if (timeout_ms > 0) timeout_ms else 15000
		connection.readTimeout = if (timeout_ms > 0) timeout_ms else 20000
		connection.instanceFollowRedirects = false
		connection.setRequestProperty("Accept-Encoding", "identity")
		if (url.host in listOf("edu.rsreu.ru", "elib.rsreu.ru")) cookie_header(url)?.let { connection.setRequestProperty("Cookie", it) }
		try {
			val status = connection.responseCode
			if (status in 300..399) {
				url = URL(url, connection.getHeaderField("Location") ?: error("Missing redirect"))
				continue
			}
			check(status == 200) { "HTTP $status" }
			check(connection.contentLengthLong <= size_limit) { "PDF too large" }
			val file = File.createTempFile("shhdule-material-", ".pdf", context.cacheDir)
			try {
				connection.inputStream.buffered().use { input ->
					val signature = ByteArray(5)
					java.io.DataInputStream(input).readFully(signature)
					check(signature.contentEquals("%PDF-".toByteArray(Charsets.US_ASCII))) { "Not a PDF; sign-in may be required" }
					file.outputStream().buffered().use { output ->
						output.write(signature)
						var size = signature.size.toLong()
						val buffer = ByteArray(16384)
						while (true) {
							check(!stopped()) { "Download cancelled" }
							val count = input.read(buffer)
							if (count < 0) break
							size += count
							check(size <= size_limit) { "PDF too large" }
							output.write(buffer, 0, count)
						}
						check(connection.contentLengthLong < 0 || size == connection.contentLengthLong) { "Incomplete download" }
					}
				}
				return file
			} catch (error: Exception) {
				file.delete()
				throw error
			}
		} finally {
			connection.disconnect()
		}
	}
	error("Too many redirects")
}



internal fun read_saved_materials(context: Context): List<SavedMaterial> = runCatching {
	val data = JSONArray(context.getSharedPreferences("campus", Context.MODE_PRIVATE).getString("saved_materials", "[]"))
	List(data.length()) { index ->
		val item = data.getJSONObject(index)
		SavedMaterial(item.getString("title"), item.getString("uri"), item.optString("source"))
	}
}.getOrDefault(emptyList())



private fun store_saved_materials(context: Context, items: List<SavedMaterial>) {
	val data = JSONArray()
	for (item in items) data.put(JSONObject().put("title", item.title).put("uri", item.uri).put("source", item.source))
	context.getSharedPreferences("campus", Context.MODE_PRIVATE).edit().putString("saved_materials", data.toString()).apply()
}



internal fun remember_saved_material(context: Context, uri: Uri, source: String = ""): Boolean {
	val resolver = context.contentResolver
	return runCatching {
		resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
		val title = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
			if (cursor.moveToFirst()) cursor.getString(0) else null
		} ?: "PDF"
		val previous = read_saved_materials(context)
		val item = SavedMaterial(title, uri.toString(), source.ifBlank { previous.find { it.uri == uri.toString() }?.source.orEmpty() })
		store_saved_materials(context, previous.filterNot { it.uri == item.uri } + item)
	}.isSuccess
}



internal fun forget_saved_material(context: Context, item: SavedMaterial) {
	store_saved_materials(context, read_saved_materials(context).filterNot { it.uri == item.uri })
	runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(item.uri), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
}



internal fun fetch_catalog_subject(context: Context, subject: MaterialSubject, stopped: () -> Boolean): List<Material> = buildList {
	val sources = material_sources.filter { material_category(Material("", it.url, it.name)) == subject }.take(2)
	for (source in sources) {
		if (stopped()) break
		try {
			val document = university_html(context, source.url, 6000, 3 * 1024 * 1024)
			addAll(parse_materials(document, source))
		} catch (error: Exception) {
			android.util.Log.w("shh-library", "Assistant catalog source unavailable: ${error.javaClass.simpleName}")
		}
	}
}
