package org.example.rsreuwidget.schedule.sources.polytech

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.example.rsreuwidget.schedule.Lesson
import org.example.rsreuwidget.schedule.ParsedWeek
import org.example.rsreuwidget.schedule.append_note_link
import org.example.rsreuwidget.schedule.is_web_url
import org.w3c.dom.Element
import org.xml.sax.InputSource
import org.xml.sax.SAXException

internal const val sheets_source = "https://docs.google.com/spreadsheets/d/1J-MYMkLkA6PrxT-OAyjCfzQcs7h7xhfp2OpIKwDej9Q/htmlview"
private const val sheets_export = "https://docs.google.com/spreadsheets/d/1J-MYMkLkA6PrxT-OAyjCfzQcs7h7xhfp2OpIKwDej9Q/export?format=xlsx"
private const val max_workbook = 8 * 1024 * 1024
private const val max_expanded = 32 * 1024 * 1024
private val day_names = listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")
private data class SheetCell(val value: String, val style: Int)



internal fun download_workbook(): ByteArray {
	val connection = URL(sheets_export).openConnection() as HttpURLConnection
	try {
		connection.connectTimeout = 15000
		connection.readTimeout = 15000
		connection.instanceFollowRedirects = true
		connection.setRequestProperty("User-Agent", "shh-schedule/0.6")
		if (connection.responseCode != 200) throw IOException("Google Sheets HTTP ${connection.responseCode}")
		return connection.inputStream.use { input ->
			val output = ByteArrayOutputStream()
			val buffer = ByteArray(8192)
			while (true) {
				val count = input.read(buffer)
				if (count < 0) break
				if (output.size() + count > max_workbook) throw IOException("Workbook too large")
				output.write(buffer, 0, count)
			}
			output.toByteArray()
		}
	} finally {
		connection.disconnect()
	}
}



private fun unpack_workbook(bytes: ByteArray): Map<String, ByteArray> {
	if (bytes.size > max_workbook || bytes.size < 4 || bytes[0] != 80.toByte() || bytes[1] != 75.toByte())
		throw IOException("Google Sheets did not return an XLSX workbook")
	val entries = mutableMapOf<String, ByteArray>()
	var total = 0
	ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
		val buffer = ByteArray(8192)
		while (true) {
			val entry = zip.nextEntry ?: break
			val output = ByteArrayOutputStream()
			while (true) {
				val count = zip.read(buffer)
				if (count < 0) break
				total += count
				if (total > max_expanded) throw IOException("Workbook expanded size exceeded")
				if (entry.name.startsWith("xl/") && (entry.name.endsWith(".xml") || entry.name.endsWith(".rels")))
					output.write(buffer, 0, count)
			}
			if (output.size() > 0) entries[entry.name] = output.toByteArray()
			zip.closeEntry()
		}
	}
	return entries
}



private fun xml(entries: Map<String, ByteArray>, path: String): Element {
	val bytes = entries[path] ?: throw IOException("Missing workbook part: $path")
	// XLSX XML does not need external entities or DTDs.
	val text = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
		.onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
	if ("<!DOCTYPE" in text || "<!ENTITY" in text || '\u0000' in text) throw IOException("Unsafe workbook XML")
	val factory = DocumentBuilderFactory.newInstance()
	factory.isNamespaceAware = false
	factory.isExpandEntityReferences = false
	val builder = factory.newDocumentBuilder()
	builder.setEntityResolver { _, _ -> throw SAXException("External XML entity forbidden") }
	return builder.parse(InputSource(StringReader(text))).documentElement
}



private fun Element.elements(tag: String): List<Element> {
	val nodes = getElementsByTagName(tag)
	return List(nodes.length) { nodes.item(it) as Element }
}



private fun read_cells(sheet: Element, strings: List<String>): Map<String, SheetCell> = sheet.elements("c").associate { cell ->
	val raw = cell.elements("v").firstOrNull()?.textContent.orEmpty()
	val value = when (cell.getAttribute("t")) {
		"s" -> strings.getOrNull(raw.toIntOrNull() ?: -1).orEmpty()
		"inlineStr" -> cell.elements("t").joinToString("") { it.textContent }
		else -> raw
	}
	cell.getAttribute("r") to SheetCell(value.trim(), cell.getAttribute("s").toIntOrNull() ?: 0)
}



private fun read_note_links(entries: Map<String, ByteArray>, path: String, sheet: Element): Map<String, String> {
	val rel_path = path.substringBeforeLast('/') + "/_rels/" + path.substringAfterLast('/') + ".rels"
	if (rel_path !in entries) return emptyMap()
	val targets = xml(entries, rel_path).elements("Relationship").filter {
		it.getAttribute("Type").endsWith("/hyperlink") && it.getAttribute("TargetMode") == "External"
	}.associate { it.getAttribute("Id") to it.getAttribute("Target") }
	return sheet.elements("hyperlink").mapNotNull { element ->
		val cell = element.getAttribute("ref")
		val url = targets[element.getAttribute("r:id")] ?: return@mapNotNull null
		if (!cell.matches(Regex("C[0-9]+")) || !is_web_url(url)) null else cell to url
	}.toMap()
}



private fun class_type(value: String): String = when (value.trim()) {
	"Л" -> "LECTURE"
	"Лаб", "Лаб." -> "LAB"
	"ПЗ" -> "PRACTICE"
	else -> value
}



private fun dated_note(note: String, date: LocalDate): String {
	val dates = Regex("(?<![0-9])([0-9]{1,2})\\.([0-9]{1,2})\\.([0-9]{4}|[0-9]{2})(?![0-9])")
		.findAll(note).mapNotNull { match ->
			val year = match.groupValues[3].toInt()
			runCatching { LocalDate.of(if (year < 100) 2000 + year else year, match.groupValues[2].toInt(), match.groupValues[1].toInt()) }.getOrNull()
		}.toList()
	return if (dates.isEmpty() || date in dates) note else ""
}



internal fun parse_sheet(bytes: ByteArray, group: String, week: LocalDate): ParsedWeek {
	val entries = unpack_workbook(bytes)
	val workbook = xml(entries, "xl/workbook.xml")
	val sheets = workbook.elements("sheet")
	val matches = sheets.filter {
		val name = it.getAttribute("name")
		name.equals(group, true) || name.substringBefore(' ').equals(group, true)
	}
	if (matches.size != 1) throw IOException(if (matches.isEmpty()) "Group not found in workbook" else "Multiple groups match")
	val relationship = xml(entries, "xl/_rels/workbook.xml.rels").elements("Relationship").firstOrNull {
		it.getAttribute("Id") == matches.single().getAttribute("r:id")
	} ?: throw IOException("Worksheet not found")
	val target = relationship.getAttribute("Target")
	val path = if (target.startsWith("/")) target.removePrefix("/") else "xl/$target"
	val strings = if (entries.containsKey("xl/sharedStrings.xml")) xml(entries, "xl/sharedStrings.xml").elements("si").map {
		it.elements("t").joinToString("") { text -> text.textContent }
	} else emptyList()
	val sheet = xml(entries, path)
	val cells = read_cells(sheet, strings)
	val hyperlinks = read_note_links(entries, path, sheet)
	fun value(col: String, row: Int): String = cells["$col$row"]?.value.orEmpty()
	val styles = xml(entries, "xl/styles.xml")
	val fills = styles.elements("fills").first().elements("fill").map { fill ->
		fill.elements("fgColor").firstOrNull()?.getAttribute("rgb").orEmpty().takeLast(6).uppercase()
	}
	val style_fills = styles.elements("cellXfs").first().elements("xf").map { it.getAttribute("fillId").toIntOrNull() ?: 0 }
	val max_row = cells.keys.maxOfOrNull { it.dropWhile { ch -> ch.isLetter() }.toIntOrNull() ?: 0 } ?: 0
	if (max_row > 5000) throw IOException("Unexpected worksheet size")
	val legend = (1..max_row).firstOrNull { value("C", it).contains("числитель", true) && value("D", it).contains("знаменатель", true) }
		?: throw IOException("Week legend not found")
	val years = Regex("(20[0-9]{2})\\s*[-–]\\s*(20[0-9]{2})").find(value("C", 3)) ?: throw IOException("Academic year not found")
	val expected_year = if (week.monthValue >= 8) years.groupValues[1].toInt() else years.groupValues[2].toInt()
	if (week.year != expected_year) throw IOException("Week not listed in workbook")
	val date_label = week.format(DateTimeFormatter.ofPattern("dd.MM")) + "-" + week.plusDays(6).format(DateTimeFormatter.ofPattern("dd.MM"))
	val numerator = (legend + 1..max_row).any { value("C", it) == date_label }
	val denominator = (legend + 1..max_row).any { value("D", it) == date_label }
	if (numerator == denominator) throw IOException("Week not listed in workbook")
	val days = List(7) { mutableListOf<Lesson>() }
	val bells = List(7) { mutableListOf<String>() }
	var day = -1
	var time = ""
	var slot_row = -1
	for (row in 6 until legend) {
		val day_name = value("A", row)
		if (day_name == "д/н") { day = -1; time = ""; continue }
		if (day_name in day_names) { day = day_names.indexOf(day_name); time = "" }
		if (day < 0) continue
		val raw_time = value("B", row)
		if (raw_time.isNotBlank()) {
			val match = Regex("([0-9]{1,2})[:.]([0-9]{2})\\s*[-–]\\s*([0-9]{1,2})[:.]([0-9]{2})").matchEntire(raw_time) ?: throw IOException("Invalid class time")
			val start = LocalTime.of(match.groupValues[1].toInt(), match.groupValues[2].toInt())
			val end = LocalTime.of(match.groupValues[3].toInt(), match.groupValues[4].toInt())
			if (!end.isAfter(start)) throw IOException("Invalid class interval")
			time = "$start–$end"
			bells[day].add(time)
			slot_row = row
		}
		val title = value("D", row)
		val raw_note = value("C", row)
		val link = hyperlinks["C$row"].orEmpty()
		if (title.isBlank() && raw_note.isBlank() && link.isBlank()) continue
		if (time.isBlank() || row - slot_row !in 0..1) throw IOException("Unexpected worksheet lesson row")
		val style = cells["${if (title.isNotBlank()) "D" else "C"}$row"]?.style ?: 0
		val color = fills.getOrNull(style_fills.getOrNull(style) ?: 0).orEmpty()
		val is_blue = color in listOf("DEEAF6", "BDD6EE")
		val is_white = color in listOf("", "FFFFFF", "F2F2F2")
		if (!is_blue && !is_white) throw IOException("Unknown timetable cell color")
		if (is_blue != denominator) continue
		val filtered_note = dated_note(raw_note, week.plusDays(day.toLong()))
		val note = if (raw_note.isNotBlank() && filtered_note.isBlank()) "" else append_note_link(filtered_note, link)
		if (title.isBlank() && note.isBlank()) continue
		days[day].add(Lesson(time, title, class_type(value("G", row)), value("F", row), value("E", row), note))
	}
	return ParsedWeek(if (numerator) "NUMERATOR" else "DENOMINATOR", days, bell_times = bells)
}
