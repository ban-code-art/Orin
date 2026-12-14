package com.zhousl.aether.document

import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node

/**
 * Lightweight, zero-bloat pure Kotlin OOXML (.docx) reader and writer.
 * Supports paragraphs, headings, lists, inline bold/italic/code runs, and tables.
 */
object NativeDocxCodec {
    private val InlineTokenRegex = Regex("""(\*\*[^*]+\*\*|\*[^*]+\*|`[^`]+`)""")

    fun extractText(bytes: ByteArray): String {
        val documentXml = readEntryBytes(bytes, "word/document.xml")
            ?: return ""
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        }
        val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(documentXml))
        val body = doc.getElementsByTagNameNS("*", "body").item(0) ?: return ""

        val blocks = mutableListOf<String>()
        val children = body.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i) as? Element ?: continue
            when (node.localName) {
                "p" -> {
                    val line = extractParagraph(node)
                    if (line.isNotBlank()) blocks += line
                }
                "tbl" -> {
                    val tableMd = extractTableAsMarkdown(node)
                    if (tableMd.isNotBlank()) blocks += tableMd
                }
            }
        }
        return blocks.joinToString("\n\n").trim()
    }

    fun writeDocx(
        title: String,
        markdown: String,
        destFile: File,
    ) {
        destFile.parentFile?.mkdirs()
        val documentXml = buildDocumentXml(title, markdown)
        ZipOutputStream(FileOutputStream(destFile)).use { zip ->
            writeZipEntry(zip, "[Content_Types].xml", CONTENT_TYPES_XML)
            writeZipEntry(zip, "_rels/.rels", ROOT_RELS_XML)
            writeZipEntry(zip, "word/_rels/document.xml.rels", DOCUMENT_RELS_XML)
            writeZipEntry(zip, "word/styles.xml", STYLES_XML)
            writeZipEntry(zip, "word/document.xml", documentXml)
        }
    }

    private fun readEntryBytes(zipBytes: ByteArray, entryName: String): ByteArray? {
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.equals(entryName, ignoreCase = true)) {
                    return zis.readBytes()
                }
                entry = zis.nextEntry
            }
        }
        return null
    }

    private fun extractParagraph(p: Element): String {
        val sb = StringBuilder()
        var headingLevel = 0
        val pPr = firstChildByLocalName(p, "pPr")
        if (pPr != null) {
            val style = firstChildByLocalName(pPr, "pStyle")?.getAttribute("w:val").orEmpty()
                .ifBlank { firstChildByLocalName(pPr, "pStyle")?.getAttribute("val").orEmpty() }
            val match = Regex("""Heading(\d)""", RegexOption.IGNORE_CASE).find(style)
            if (match != null) {
                headingLevel = match.groupValues[1].toIntOrNull()?.coerceIn(1, 6) ?: 0
            }
        }
        collectTextNodes(p, sb)
        val text = sb.toString().trim()
        if (text.isBlank()) return ""
        return if (headingLevel > 0) "${"#".repeat(headingLevel)} $text" else text
    }

    private fun extractTableAsMarkdown(tbl: Element): String {
        val rows = mutableListOf<List<String>>()
        val children = tbl.childNodes
        for (i in 0 until children.length) {
            val tr = children.item(i) as? Element ?: continue
            if (tr.localName != "tr") continue
            val cells = mutableListOf<String>()
            val trChildren = tr.childNodes
            for (j in 0 until trChildren.length) {
                val tc = trChildren.item(j) as? Element ?: continue
                if (tc.localName != "tc") continue
                val sb = StringBuilder()
                collectTextNodes(tc, sb)
                cells += sb.toString().replace("\n", " ").replace("|", "\\|").trim()
            }
            if (cells.isNotEmpty()) rows += cells
        }
        if (rows.isEmpty()) return ""
        val colCount = rows.maxOf { it.size }
        val normalized = rows.map { r -> r + List(colCount - r.size) { "" } }
        return buildString {
            append("| ").append(normalized.first().joinToString(" | ")).append(" |\n")
            append("| ").append(List(colCount) { "---" }.joinToString(" | ")).append(" |\n")
            normalized.drop(1).forEach { r ->
                append("| ").append(r.joinToString(" | ")).append(" |\n")
            }
        }.trim()
    }

    private fun collectTextNodes(node: Node, sb: StringBuilder) {
        val children = node.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child is Element) {
                when (child.localName) {
                    "t" -> sb.append(child.textContent.orEmpty())
                    "tab" -> sb.append("\t")
                    "br", "cr" -> sb.append("\n")
                    else -> collectTextNodes(child, sb)
                }
            }
        }
    }

    private fun firstChildByLocalName(parent: Element, localName: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i) as? Element ?: continue
            if (child.localName == localName) return child
        }
        return null
    }

    private fun buildDocumentXml(title: String, markdown: String): String {
        val lines = markdown.replace("\r\n", "\n").lines()
        val body = StringBuilder()
        val firstNonBlank = lines.firstOrNull { it.isNotBlank() }.orEmpty().trim()
        if (title.isNotBlank() && !firstNonBlank.startsWith("# ")) {
            body.append(paragraphXml(title, styleId = "Heading1"))
        }

        var idx = 0
        while (idx < lines.size) {
            val rawLine = lines[idx]
            val trimmed = rawLine.trim()
            if (trimmed.isBlank()) {
                idx++
                continue
            }

            // Fenced code block
            if (trimmed.startsWith("```")) {
                idx++
                val codeLines = mutableListOf<String>()
                while (idx < lines.size && !lines[idx].trim().startsWith("```")) {
                    codeLines += lines[idx]
                    idx++
                }
                if (idx < lines.size) idx++
                codeLines.forEach { codeLine ->
                    body.append(codeParagraphXml(codeLine))
                }
                continue
            }

            // Markdown table
            if (trimmed.startsWith("|") && idx + 1 < lines.size && isTableSeparatorLine(lines[idx + 1])) {
                val tableRows = mutableListOf<List<String>>()
                tableRows += parseTableRow(trimmed)
                idx += 2
                while (idx < lines.size && lines[idx].trim().startsWith("|")) {
                    tableRows += parseTableRow(lines[idx].trim())
                    idx++
                }
                body.append(tableXml(tableRows))
                continue
            }

            // Headings
            val headingMatch = Regex("""^(#{1,4})\s+(.+)$""").matchEntire(trimmed)
            if (headingMatch != null) {
                val level = headingMatch.groupValues[1].length.coerceIn(1, 3)
                body.append(paragraphXml(headingMatch.groupValues[2].trim(), styleId = "Heading$level"))
                idx++
                continue
            }

            // Bullet list
            val bulletMatch = Regex("""^[-*+]\s+(.+)$""").matchEntire(trimmed)
            if (bulletMatch != null) {
                body.append(paragraphXml("• ${bulletMatch.groupValues[1].trim()}", indentLeftTwips = 360))
                idx++
                continue
            }

            // Ordered list
            val numMatch = Regex("""^(\d+[.)])\s+(.+)$""").matchEntire(trimmed)
            if (numMatch != null) {
                body.append(paragraphXml("${numMatch.groupValues[1]} ${numMatch.groupValues[2].trim()}", indentLeftTwips = 360))
                idx++
                continue
            }

            // Blockquote
            if (trimmed.startsWith("> ")) {
                body.append(paragraphXml(trimmed.removePrefix("> ").trim(), indentLeftTwips = 420, isQuote = true))
                idx++
                continue
            }

            // Horizontal rule
            if (trimmed == "---" || trimmed == "***") {
                body.append("""<w:p><w:pPr><w:pBdr><w:bottom w:val="single" w:sz="6" w:space="1" w:color="D9DCE2"/></w:pBdr></w:pPr></w:p>""")
                idx++
                continue
            }

            body.append(paragraphXml(trimmed))
            idx++
        }

        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                $body
                <w:sectPr>
                  <w:pgSz w:w="11906" w:h="16838"/>
                  <w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440"/>
                </w:sectPr>
              </w:body>
            </w:document>
        """.trimIndent()
    }

    private fun paragraphXml(
        text: String,
        styleId: String? = null,
        indentLeftTwips: Int = 0,
        isQuote: Boolean = false,
    ): String {
        val pPr = buildString {
            if (styleId != null || indentLeftTwips > 0 || isQuote) {
                append("<w:pPr>")
                if (styleId != null) append("""<w:pStyle w:val="$styleId"/>""")
                if (indentLeftTwips > 0) append("""<w:ind w:left="$indentLeftTwips"/>""")
                if (isQuote) {
                    append("""<w:pBdr><w:left w:val="single" w:sz="12" w:space="8" w:color="CBD2DF"/></w:pBdr>""")
                }
                append("""<w:spacing w:after="120" w:line="320" w:lineRule="auto"/>""")
                append("</w:pPr>")
            } else {
                append("""<w:pPr><w:spacing w:after="140" w:line="340" w:lineRule="auto"/></w:pPr>""")
            }
        }
        val runs = buildInlineRunsXml(text, italicDefault = isQuote)
        return "<w:p>$pPr$runs</w:p>"
    }

    private fun codeParagraphXml(line: String): String {
        val escaped = escapeXml(line)
        return """<w:p><w:pPr><w:shd w:val="clear" w:color="auto" w:fill="F3F4F6"/><w:ind w:left="240" w:right="240"/><w:spacing w:after="40"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii="Courier New" w:hAnsi="Courier New"/><w:sz w:val="19"/></w:rPr><w:t xml:space="preserve">$escaped</w:t></w:r></w:p>"""
    }

    private fun buildInlineRunsXml(text: String, italicDefault: Boolean = false): String {
        val sb = StringBuilder()
        var cursor = 0
        for (match in InlineTokenRegex.findAll(text)) {
            if (match.range.first > cursor) {
                sb.append(runXml(text.substring(cursor, match.range.first), italic = italicDefault))
            }
            val token = match.value
            when {
                token.startsWith("**") && token.endsWith("**") -> {
                    sb.append(runXml(token.removeSurrounding("**"), bold = true, italic = italicDefault))
                }
                token.startsWith("*") && token.endsWith("*") -> {
                    sb.append(runXml(token.removeSurrounding("*"), italic = true))
                }
                token.startsWith("`") && token.endsWith("`") -> {
                    sb.append(runXml(token.removeSurrounding("`"), isCode = true))
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < text.length) {
            sb.append(runXml(text.substring(cursor), italic = italicDefault))
        }
        return sb.toString()
    }

    private fun runXml(
        text: String,
        bold: Boolean = false,
        italic: Boolean = false,
        isCode: Boolean = false,
    ): String {
        val rPr = buildString {
            if (bold || italic || isCode) {
                append("<w:rPr>")
                if (bold) append("<w:b/>")
                if (italic) append("<w:i/>")
                if (isCode) {
                    append("""<w:rFonts w:ascii="Courier New" w:hAnsi="Courier New"/><w:shd w:val="clear" w:color="auto" w:fill="F3F4F6"/>""")
                }
                append("</w:rPr>")
            }
        }
        return """<w:r>$rPr<w:t xml:space="preserve">${escapeXml(text)}</w:t></w:r>"""
    }

    private fun tableXml(rows: List<List<String>>): String {
        if (rows.isEmpty()) return ""
        val colCount = rows.maxOf { it.size }.coerceAtLeast(1)
        val sb = StringBuilder()
        sb.append(
            """<w:tbl><w:tblPr><w:tblW w:w="9000" w:type="dxa"/><w:tblBorders>""" +
                """<w:top w:val="single" w:sz="4" w:space="0" w:color="D0D5DD"/>""" +
                """<w:left w:val="single" w:sz="4" w:space="0" w:color="D0D5DD"/>""" +
                """<w:bottom w:val="single" w:sz="4" w:space="0" w:color="D0D5DD"/>""" +
                """<w:right w:val="single" w:sz="4" w:space="0" w:color="D0D5DD"/>""" +
                """<w:insideH w:val="single" w:sz="4" w:space="0" w:color="E5E7EB"/>""" +
                """<w:insideV w:val="single" w:sz="4" w:space="0" w:color="E5E7EB"/>""" +
                """</w:tblBorders></w:tblPr>""",
        )
        rows.forEachIndexed { rowIdx, row ->
            val padded = row + List(colCount - row.size) { "" }
            sb.append("<w:tr>")
            padded.forEach { cell ->
                val fill = if (rowIdx == 0) """<w:shd w:val="clear" w:color="auto" w:fill="F3F4F6"/>""" else ""
                val cellRun = if (rowIdx == 0) runXml(cell, bold = true) else buildInlineRunsXml(cell)
                sb.append("""<w:tc><w:tcPr>$fill<w:tcMar><w:top w:w="80" w:type="dxa"/><w:bottom w:w="80" w:type="dxa"/><w:left w:w="120" w:type="dxa"/><w:right w:w="120" w:type="dxa"/></w:tcMar></w:tcPr><w:p>$cellRun</w:p></w:tc>""")
            }
            sb.append("</w:tr>")
        }
        sb.append("</w:tbl>")
        return sb.toString()
    }

    private fun isTableSeparatorLine(line: String): Boolean {
        val t = line.trim()
        return t.startsWith("|") && t.replace("|", "").replace("-", "").replace(":", "").isBlank()
    }

    private fun parseTableRow(line: String): List<String> =
        line.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }

    private fun escapeXml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun writeZipEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private const val CONTENT_TYPES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
  <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
</Types>"""

    private const val ROOT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

    private const val DOCUMENT_RELS_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private const val STYLES_XML = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:style w:type="paragraph" w:default="1" w:styleId="Normal">
    <w:name w:val="Normal"/>
    <w:rPr><w:rFonts w:ascii="Calibri" w:hAnsi="Calibri" w:eastAsia="Microsoft YaHei"/><w:sz w:val="22"/><w:color w:val="1F2937"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading1">
    <w:name w:val="heading 1"/>
    <w:pPr><w:spacing w:before="240" w:after="140"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="36"/><w:color w:val="111827"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading2">
    <w:name w:val="heading 2"/>
    <w:pPr><w:spacing w:before="200" w:after="100"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="28"/><w:color w:val="111827"/></w:rPr>
  </w:style>
  <w:style w:type="paragraph" w:styleId="Heading3">
    <w:name w:val="heading 3"/>
    <w:pPr><w:spacing w:before="160" w:after="80"/></w:pPr>
    <w:rPr><w:b/><w:sz w:val="24"/><w:color w:val="1F2937"/></w:rPr>
  </w:style>
</w:styles>"""
}
