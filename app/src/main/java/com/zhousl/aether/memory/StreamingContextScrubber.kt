package com.zhousl.aether.memory

/**
 * Stateful streaming scrubber inspired by Hermes' StreamingContextScrubber.
 * Ensures internal memory fence tags (<user_profile>, <memory_context>) are
 * never leaked into visible assistant responses.
 */
class StreamingContextScrubber {
    private val suppressedTagNames = listOf("user_profile", "memory_context", "aether_memory_context")
    private val buffer = StringBuilder()
    private var insideSuppressedTag: String? = null

    fun processChunk(chunk: String): String {
        if (chunk.isEmpty()) return ""
        buffer.append(chunk)
        return drain(flushAll = false)
    }

    fun finish(): String = drain(flushAll = true)

    private fun drain(flushAll: Boolean): String {
        val output = StringBuilder()

        while (buffer.isNotEmpty()) {
            val activeTag = insideSuppressedTag
            if (activeTag != null) {
                val closeToken = "</$activeTag>"
                val closeIndex = buffer.indexOf(closeToken, ignoreCase = true)
                if (closeIndex >= 0) {
                    buffer.delete(0, closeIndex + closeToken.length)
                    insideSuppressedTag = null
                    continue
                }
                if (flushAll) {
                    buffer.clear()
                    insideSuppressedTag = null
                    break
                }
                // Keep enough tail to detect a split closing tag across chunks.
                val keepTail = closeToken.length + 4
                if (buffer.length > keepTail) {
                    buffer.delete(0, buffer.length - keepTail)
                }
                break
            }

            val ltIndex = buffer.indexOf('<')
            if (ltIndex < 0) {
                output.append(buffer)
                buffer.clear()
                break
            }
            if (ltIndex > 0) {
                output.append(buffer, 0, ltIndex)
                buffer.delete(0, ltIndex)
            }

            val gtIndex = buffer.indexOf('>')
            val nextLtIndex = buffer.indexOf('<', startIndex = 1)
            if (nextLtIndex in 1 until (if (gtIndex >= 0) gtIndex else buffer.length)) {
                // Standalone '<' (e.g. "a < b") followed by another '<' later — flush up to next '<'.
                output.append(buffer, 0, nextLtIndex)
                buffer.delete(0, nextLtIndex)
                continue
            }
            if (gtIndex < 0) {
                if (flushAll) {
                    output.append(buffer)
                    buffer.clear()
                } else if (buffer.length > 64 && !couldBeOpeningSuppressedTag(buffer.toString())) {
                    output.append(buffer[0])
                    buffer.deleteCharAt(0)
                    continue
                }
                break
            }

            val tagText = buffer.substring(0, gtIndex + 1)
            val matchedOpenTag = matchOpeningSuppressedTag(tagText)
            if (matchedOpenTag != null) {
                buffer.delete(0, gtIndex + 1)
                insideSuppressedTag = matchedOpenTag
                continue
            }
            val matchedCloseTag = matchClosingSuppressedTag(tagText)
            if (matchedCloseTag != null) {
                buffer.delete(0, gtIndex + 1)
                continue
            }

            // Regular HTML/XML/comparison angle bracket — pass through untouched.
            output.append(tagText)
            buffer.delete(0, gtIndex + 1)
        }

        return output.toString()
    }

    private fun couldBeOpeningSuppressedTag(prefix: String): Boolean {
        val lower = prefix.lowercase()
        return suppressedTagNames.any { name ->
            "<$name".startsWith(lower) || "</$name".startsWith(lower) || lower.startsWith("<$name") || lower.startsWith("</$name")
        }
    }

    private fun matchOpeningSuppressedTag(tagText: String): String? {
        val lower = tagText.lowercase()
        return suppressedTagNames.firstOrNull { name ->
            lower.startsWith("<$name>") || lower.startsWith("<$name ")
        }
    }

    private fun matchClosingSuppressedTag(tagText: String): String? {
        val lower = tagText.lowercase().replace(" ", "")
        return suppressedTagNames.firstOrNull { name ->
            lower == "</$name>"
        }
    }
}
