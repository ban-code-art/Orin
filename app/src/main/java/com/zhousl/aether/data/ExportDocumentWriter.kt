package com.zhousl.aether.data

import java.io.File
import java.io.OutputStream

internal fun writeArtifactExport(
    source: File,
    format: String,
    markdown: String,
    openOutputStream: (String) -> OutputStream?,
): Boolean {
    if (!source.isFile) {
        return format == "md" && markdown.isNotBlank() && writeExportDocument(markdown, openOutputStream)
    }
    return runCatching {
        source.inputStream().use { input ->
            val output = runCatching { openOutputStream("rwt") }.getOrNull()
                ?: openOutputStream("w") ?: return false
            output.use { input.copyTo(it) }
        }
        true
    }.getOrDefault(false)
}

internal fun writeExportDocument(text: String, openOutputStream: (String) -> OutputStream?): Boolean =
    runCatching {
        // Cloud and pipe-backed providers may only accept "w" and may not support fsync.
        val stream = runCatching { openOutputStream("rwt") }.getOrNull()
            ?: openOutputStream("w")
            ?: return false
        stream.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
        true
    }.getOrDefault(false)
