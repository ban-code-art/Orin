package com.zhousl.aether.document

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.vladsch.flexmark.html2md.converter.FlexmarkHtmlConverter
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import org.jsoup.Jsoup

class NativeDocumentEngine(
    private val context: Context?,
    private val outputDir: File,
) {
    @Volatile
    private var pdfBoxInitialized = false
    private val htmlConverter = FlexmarkHtmlConverter.builder().build()

    fun extractTextFromBytes(
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        maxChars: Int = 80_000,
    ): String {
        if (bytes.isEmpty()) return ""
        val format = DocumentFormat.fromFileName(fileName, mimeType)
        val extracted = runCatching {
            when (format) {
                DocumentFormat.Docx -> NativeDocxCodec.extractText(bytes)
                DocumentFormat.Pdf -> extractPdfText(bytes)
                DocumentFormat.Html -> {
                    val rawHtml = bytes.toString(Charsets.UTF_8)
                    val doc = Jsoup.parse(rawHtml)
                    doc.select("script, style, noscript").remove()
                    htmlConverter.convert(doc.body().html()).trim()
                }
                DocumentFormat.Markdown,
                DocumentFormat.PlainText,
                DocumentFormat.Csv,
                DocumentFormat.Json,
                -> decodeUtf8StrippingBom(bytes)
            }
        }.getOrElse {
            decodeUtf8StrippingBom(bytes)
        }
        return extracted.trim().take(maxChars)
    }

    fun generateDocument(
        documentId: String = "doc-${UUID.randomUUID().toString().take(8)}",
        title: String,
        format: DocumentFormat,
        markdownContent: String,
        version: Int = 1,
        previousContent: String = "",
        summary: String = "",
        changeSummary: String = "",
    ): GeneratedDocumentResult {
        outputDir.mkdirs()
        val cleanTitle = title.trim().ifBlank { "Untitled Document" }
        val safeBase = sanitizeFileName(cleanTitle)
        val versionSuffix = if (version > 1) "_v$version" else ""
        val fileName = "${safeBase}${versionSuffix}.${format.ext}"
        val uniqueDiskName = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}_$fileName"
        val destFile = File(outputDir, uniqueDiskName)
        val normalizedContent = markdownContent.replace("\r\n", "\n").trim()

        when (format) {
            DocumentFormat.Markdown -> destFile.writeText(normalizedContent, Charsets.UTF_8)
            DocumentFormat.PlainText -> destFile.writeText(stripMarkdownForPlainText(normalizedContent), Charsets.UTF_8)
            DocumentFormat.Csv -> {
                val csvText = extractCsvBody(normalizedContent)
                // UTF-8 BOM ensures Excel / WPS open Chinese CSV cleanly.
                FileOutputStream(destFile).use { out ->
                    out.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                    out.write(csvText.toByteArray(Charsets.UTF_8))
                }
            }
            DocumentFormat.Json -> {
                destFile.writeText(extractCodeFenceBody(normalizedContent), Charsets.UTF_8)
            }
            DocumentFormat.Html -> {
                destFile.writeText(renderStandaloneHtml(cleanTitle, normalizedContent), Charsets.UTF_8)
            }
            DocumentFormat.Docx -> {
                NativeDocxCodec.writeDocx(cleanTitle, normalizedContent, destFile)
            }
            DocumentFormat.Pdf -> {
                writePdfDocument(cleanTitle, normalizedContent, destFile)
            }
        }

        return GeneratedDocumentResult(
            documentId = documentId,
            title = cleanTitle,
            fileName = fileName,
            format = format,
            localPath = destFile.absolutePath,
            mimeType = format.mimeType,
            version = version,
            markdownContent = normalizedContent,
            previousContent = previousContent,
            summary = summary.trim(),
            changeSummary = changeSummary.trim(),
            sizeBytes = destFile.length(),
        )
    }

    private fun extractPdfText(bytes: ByteArray): String {
        val appCtx = context?.applicationContext
        if (!pdfBoxInitialized && appCtx != null) {
            synchronized(this) {
                if (!pdfBoxInitialized) {
                    runCatching { PDFBoxResourceLoader.init(appCtx) }
                    pdfBoxInitialized = true
                }
            }
        }
        PDDocument.load(ByteArrayInputStream(bytes)).use { document ->
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
                startPage = 1
                endPage = document.numberOfPages.coerceAtMost(60)
            }
            return stripper.getText(document).orEmpty().trim()
        }
    }

    private fun writePdfDocument(
        title: String,
        markdown: String,
        destFile: File,
    ) {
        val pageWidth = 595 // A4 at 72 dpi
        val pageHeight = 842
        val marginX = 48f
        val marginTop = 52f
        val marginBottom = 56f
        val contentWidth = (pageWidth - marginX * 2).toInt()

        val pdf = PdfDocument()
        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var cursorY = marginTop

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val h1Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 19f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val h2Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val h3Paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val codePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#374151")
            textSize = 10f
            typeface = Typeface.MONOSPACE
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#9CA3AF")
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E7EB")
            strokeWidth = 1f
        }
        val codeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3F4F6")
        }

        fun finishPageWithFooter() {
            canvas.drawText("— $pageNumber —", pageWidth / 2f, pageHeight - 26f, footerPaint)
            pdf.finishPage(page)
        }

        fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > pageHeight - marginBottom) {
                finishPageWithFooter()
                pageNumber += 1
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                canvas = page.canvas
                cursorY = marginTop
            }
        }

        fun drawTextBlock(
            text: String,
            paint: TextPaint,
            indent: Float = 0f,
            spacingBefore: Float = 0f,
            spacingAfter: Float = 8f,
            drawCodeBg: Boolean = false,
        ) {
            val width = (contentWidth - indent.toInt()).coerceAtLeast(100)
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(4f, 1.12f)
                .setIncludePad(false)
                .build()
            val totalH = layout.height.toFloat()
            ensureSpace(spacingBefore + totalH + spacingAfter)
            cursorY += spacingBefore
            if (drawCodeBg) {
                canvas.drawRoundRect(
                    marginX + indent - 6f,
                    cursorY - 4f,
                    pageWidth - marginX + 6f,
                    cursorY + totalH + 4f,
                    6f,
                    6f,
                    codeBgPaint,
                )
            }
            canvas.save()
            canvas.translate(marginX + indent, cursorY)
            layout.draw(canvas)
            canvas.restore()
            cursorY += totalH + spacingAfter
        }

        try {
            val lines = markdown.lines()
            val firstLine = lines.firstOrNull { it.isNotBlank() }.orEmpty().trim()
            if (title.isNotBlank() && !firstLine.startsWith("# ")) {
                drawTextBlock(title, h1Paint, spacingAfter = 14f)
            }

            var inCodeBlock = false
            val codeBuf = mutableListOf<String>()

            for (raw in lines) {
                val trimmed = raw.trim()
                if (trimmed.startsWith("```")) {
                    if (inCodeBlock) {
                        if (codeBuf.isNotEmpty()) {
                            drawTextBlock(
                                codeBuf.joinToString("\n"),
                                codePaint,
                                indent = 8f,
                                spacingBefore = 4f,
                                spacingAfter = 10f,
                                drawCodeBg = true,
                            )
                            codeBuf.clear()
                        }
                        inCodeBlock = false
                    } else {
                        inCodeBlock = true
                    }
                    continue
                }
                if (inCodeBlock) {
                    codeBuf += raw
                    continue
                }
                if (trimmed.isBlank()) {
                    cursorY += 4f
                    continue
                }
                when {
                    trimmed.startsWith("# ") -> {
                        drawTextBlock(cleanInlineMarkdown(trimmed.removePrefix("# ")), h1Paint, spacingBefore = 10f, spacingAfter = 10f)
                    }
                    trimmed.startsWith("## ") -> {
                        drawTextBlock(cleanInlineMarkdown(trimmed.removePrefix("## ")), h2Paint, spacingBefore = 10f, spacingAfter = 8f)
                    }
                    trimmed.startsWith("### ") || trimmed.startsWith("#### ") -> {
                        val t = trimmed.replace(Regex("^#{3,4}\\s+"), "")
                        drawTextBlock(cleanInlineMarkdown(t), h3Paint, spacingBefore = 8f, spacingAfter = 6f)
                    }
                    trimmed == "---" || trimmed == "***" -> {
                        ensureSpace(14f)
                        cursorY += 6f
                        canvas.drawLine(marginX, cursorY, pageWidth - marginX, cursorY, dividerPaint)
                        cursorY += 10f
                    }
                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                        drawTextBlock("• ${cleanInlineMarkdown(trimmed.drop(2))}", bodyPaint, indent = 12f, spacingAfter = 5f)
                    }
                    trimmed.startsWith("> ") -> {
                        drawTextBlock(cleanInlineMarkdown(trimmed.removePrefix("> ")), bodyPaint, indent = 14f, spacingAfter = 6f)
                    }
                    else -> {
                        drawTextBlock(cleanInlineMarkdown(trimmed), bodyPaint, spacingAfter = 7f)
                    }
                }
            }
            if (codeBuf.isNotEmpty()) {
                drawTextBlock(codeBuf.joinToString("\n"), codePaint, indent = 8f, drawCodeBg = true)
            }
            finishPageWithFooter()
            FileOutputStream(destFile).use { out ->
                pdf.writeTo(out)
            }
        } finally {
            pdf.close()
        }
    }

    companion object {
        fun sanitizeFileName(raw: String): String {
            val cleaned = raw.trim()
                .replace(Regex("""[\\/:*?"<>|]"""), "_")
                .replace(Regex("""\s+"""), "_")
                .trim('_')
                .take(48)
            return cleaned.ifBlank { "document" }
        }

        fun decodeUtf8StrippingBom(bytes: ByteArray): String {
            val text = bytes.toString(Charsets.UTF_8)
            return if (text.startsWith("\uFEFF")) text.substring(1) else text
        }

        fun cleanInlineMarkdown(text: String): String = text
            .replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
            .replace(Regex("""\*([^*]+)\*"""), "$1")
            .replace(Regex("""`([^`]+)`"""), "$1")
            .replace(Regex("""\[([^\]]+)]\([^)]+\)"""), "$1")

        fun stripMarkdownForPlainText(markdown: String): String = markdown
            .lines()
            .joinToString("\n") { line ->
                val t = line.trimStart()
                when {
                    t.startsWith("```") -> ""
                    t.startsWith("#") -> cleanInlineMarkdown(t.replace(Regex("^#{1,6}\\s+"), ""))
                    else -> cleanInlineMarkdown(line)
                }
            }
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()

        private fun extractCodeFenceBody(content: String): String {
            val match = Regex("""```[a-zA-Z0-9_-]*\n([\s\S]*?)```""").find(content)
            return match?.groupValues?.get(1)?.trim() ?: content
        }

        private fun extractCsvBody(content: String): String = extractCodeFenceBody(content)

        fun renderStandaloneHtml(title: String, markdown: String): String {
            val bodyHtml = buildString {
                var inCode = false
                var inTable = false
                var tableHeaderDone = false
                markdown.lines().forEach { raw ->
                    val t = raw.trim()
                    if (t.startsWith("```")) {
                        if (inCode) {
                            append("</code></pre>\n")
                            inCode = false
                        } else {
                            if (inTable) { append("</tbody></table>\n"); inTable = false; tableHeaderDone = false }
                            append("<pre><code>")
                            inCode = true
                        }
                        return@forEach
                    }
                    if (inCode) {
                        append(escapeHtml(raw)).append("\n")
                        return@forEach
                    }
                    if (t.startsWith("|") && t.endsWith("|")) {
                        val isSep = t.replace("|", "").replace("-", "").replace(":", "").isBlank()
                        if (isSep) return@forEach
                        val cells = t.removePrefix("|").removeSuffix("|").split("|").map { it.trim() }
                        if (!inTable) {
                            append("<table><thead><tr>")
                            cells.forEach { append("<th>${inlineHtml(it)}</th>") }
                            append("</tr></thead><tbody>\n")
                            inTable = true
                            tableHeaderDone = true
                        } else if (tableHeaderDone) {
                            append("<tr>")
                            cells.forEach { append("<td>${inlineHtml(it)}</td>") }
                            append("</tr>\n")
                        }
                        return@forEach
                    } else if (inTable) {
                        append("</tbody></table>\n")
                        inTable = false
                        tableHeaderDone = false
                    }
                    when {
                        t.isBlank() -> Unit
                        t.startsWith("# ") -> append("<h1>${inlineHtml(t.removePrefix("# "))}</h1>\n")
                        t.startsWith("## ") -> append("<h2>${inlineHtml(t.removePrefix("## "))}</h2>\n")
                        t.startsWith("### ") -> append("<h3>${inlineHtml(t.removePrefix("### "))}</h3>\n")
                        t.startsWith("- ") || t.startsWith("* ") -> append("<p class=\"bullet\">• ${inlineHtml(t.drop(2))}</p>\n")
                        t.startsWith("> ") -> append("<blockquote>${inlineHtml(t.removePrefix("> "))}</blockquote>\n")
                        t == "---" || t == "***" -> append("<hr/>\n")
                        else -> append("<p>${inlineHtml(t)}</p>\n")
                    }
                }
                if (inCode) append("</code></pre>\n")
                if (inTable) append("</tbody></table>\n")
            }

            return """
                <!DOCTYPE html>
                <html lang="zh-CN">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>${escapeHtml(title)}</title>
                  <style>
                    body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif; max-width: 780px; margin: 36px auto; padding: 0 20px; color: #1f2937; line-height: 1.72; }
                    h1, h2, h3 { color: #111827; margin-top: 1.5em; }
                    pre { background: #f3f4f6; padding: 14px; border-radius: 10px; overflow-x: auto; }
                    code { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: 0.92em; background: #f3f4f6; padding: 2px 5px; border-radius: 4px; }
                    pre code { background: transparent; padding: 0; }
                    blockquote { border-left: 3px solid #cbd5e1; margin: 12px 0; padding: 4px 14px; color: #475569; }
                    table { border-collapse: collapse; width: 100%; margin: 16px 0; }
                    th, td { border: 1px solid #d1d5db; padding: 8px 12px; text-align: left; }
                    th { background: #f9fafb; font-weight: 600; }
                    .bullet { padding-left: 12px; margin: 4px 0; }
                  </style>
                </head>
                <body>
                $bodyHtml
                </body>
                </html>
            """.trimIndent()
        }

        private fun inlineHtml(text: String): String {
            var escaped = escapeHtml(text)
            escaped = escaped.replace(Regex("""\*\*([^*]+)\*\*"""), "<strong>$1</strong>")
            escaped = escaped.replace(Regex("""\*([^*]+)\*"""), "<em>$1</em>")
            escaped = escaped.replace(Regex("""`([^`]+)`"""), "<code>$1</code>")
            return escaped
        }

        private fun escapeHtml(text: String): String = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        /**
         * Computes a clean line-by-line LCS diff for before/after document revisions.
         */
        fun computeLineDiff(before: String, after: String): LineDiffSummary {
            val oldLines = before.replace("\r\n", "\n").lines()
            val newLines = after.replace("\r\n", "\n").lines()
            // Guard against huge quadratic DP tables on massive documents
            if (oldLines.size * newLines.size > 360_000) {
                val simple = buildList {
                    oldLines.forEach { add(DiffLine(DiffLineKind.Removed, it)) }
                    newLines.forEach { add(DiffLine(DiffLineKind.Added, it)) }
                }
                return LineDiffSummary(simple, newLines.size, oldLines.size)
            }
            val n = oldLines.size
            val m = newLines.size
            val dp = Array(n + 1) { IntArray(m + 1) }
            for (i in n - 1 downTo 0) {
                for (j in m - 1 downTo 0) {
                    dp[i][j] = if (oldLines[i] == newLines[j]) {
                        dp[i + 1][j + 1] + 1
                    } else {
                        maxOf(dp[i + 1][j], dp[i][j + 1])
                    }
                }
            }
            val result = mutableListOf<DiffLine>()
            var i = 0
            var j = 0
            var added = 0
            var removed = 0
            while (i < n && j < m) {
                when {
                    oldLines[i] == newLines[j] -> {
                        result += DiffLine(DiffLineKind.Unchanged, oldLines[i])
                        i++
                        j++
                    }
                    dp[i + 1][j] >= dp[i][j + 1] -> {
                        result += DiffLine(DiffLineKind.Removed, oldLines[i])
                        removed++
                        i++
                    }
                    else -> {
                        result += DiffLine(DiffLineKind.Added, newLines[j])
                        added++
                        j++
                    }
                }
            }
            while (i < n) {
                result += DiffLine(DiffLineKind.Removed, oldLines[i++])
                removed++
            }
            while (j < m) {
                result += DiffLine(DiffLineKind.Added, newLines[j++])
                added++
            }
            return LineDiffSummary(result, addedCount = added, removedCount = removed)
        }
    }
}
