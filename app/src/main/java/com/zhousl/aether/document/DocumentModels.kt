package com.zhousl.aether.document

enum class DocumentFormat(
    val ext: String,
    val mimeType: String,
    val badgeLabel: String,
) {
    Markdown("md", "text/markdown", "MD"),
    PlainText("txt", "text/plain", "TXT"),
    Docx("docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "DOCX"),
    Pdf("pdf", "application/pdf", "PDF"),
    Html("html", "text/html", "HTML"),
    Csv("csv", "text/csv", "CSV"),
    Json("json", "application/json", "JSON"),
    ;

    companion object {
        fun fromFormatOrExtension(raw: String?): DocumentFormat {
            val clean = raw.orEmpty().trim().lowercase().removePrefix(".")
            return when (clean) {
                "md", "markdown" -> Markdown
                "txt", "text" -> PlainText
                "docx", "word", "doc" -> Docx
                "pdf" -> Pdf
                "html", "htm" -> Html
                "csv" -> Csv
                "json" -> Json
                else -> Markdown
            }
        }

        fun fromFileName(fileName: String, mimeType: String = ""): DocumentFormat {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            if (ext.isNotBlank()) {
                return when (ext) {
                    "md", "markdown" -> Markdown
                    "docx" -> Docx
                    "pdf" -> Pdf
                    "html", "htm" -> Html
                    "csv" -> Csv
                    "json" -> Json
                    else -> PlainText
                }
            }
            return when {
                mimeType.contains("pdf", true) -> Pdf
                mimeType.contains("wordprocessingml", true) -> Docx
                mimeType.contains("html", true) -> Html
                mimeType.contains("csv", true) -> Csv
                mimeType.contains("json", true) -> Json
                mimeType.contains("markdown", true) -> Markdown
                else -> PlainText
            }
        }
    }
}

data class GeneratedDocumentResult(
    val documentId: String,
    val title: String,
    val fileName: String,
    val format: DocumentFormat,
    val localPath: String,
    val mimeType: String,
    val version: Int,
    val markdownContent: String,
    val previousContent: String = "",
    val summary: String = "",
    val changeSummary: String = "",
    val sizeBytes: Long = 0L,
)

enum class DiffLineKind {
    Unchanged,
    Added,
    Removed,
}

data class DiffLine(
    val kind: DiffLineKind,
    val text: String,
)

data class LineDiffSummary(
    val lines: List<DiffLine>,
    val addedCount: Int,
    val removedCount: Int,
)
