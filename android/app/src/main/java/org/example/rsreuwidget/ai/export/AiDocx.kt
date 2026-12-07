package org.example.rsreuwidget.ai

import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

// Minimal WordprocessingML document. Keep Markdown and LaTeX as literal text rather than misrender them.
internal object AiDocx {
	private fun xml(text: String): String = buildString {
		for (character in text) when (character) {
			'&' -> append("&amp;")
			'<' -> append("&lt;")
			'>' -> append("&gt;")
			'\t' -> append("</w:t><w:tab/><w:t xml:space=\"preserve\">")
			else -> if (character >= ' ' && character != '\uFFFE' && character != '\uFFFF') append(character)
		}
	}

	fun write(output: OutputStream, text: String) {
		ZipOutputStream(output).use { zip ->
			fun entry(name: String, body: String) {
				zip.putNextEntry(ZipEntry(name))
				zip.write(body.toByteArray(Charsets.UTF_8))
				zip.closeEntry()
			}
			entry("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/></Types>""")
			entry("_rels/.rels", """<?xml version="1.0" encoding="UTF-8"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/></Relationships>""")
			entry("word/document.xml", buildString {
				append("""<?xml version="1.0" encoding="UTF-8"?><w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>""")
				for (line in text.lines()) {
					append("<w:p><w:r><w:t xml:space=\"preserve\">")
					append(xml(line))
					append("</w:t></w:r></w:p>")
				}
				append("""<w:sectPr><w:pgSz w:w="11906" w:h="16838"/><w:pgMar w:top="1134" w:right="1134" w:bottom="1134" w:left="1134" w:header="567" w:footer="567" w:gutter="0"/></w:sectPr></w:body></w:document>""")
			})
		}
	}
}
