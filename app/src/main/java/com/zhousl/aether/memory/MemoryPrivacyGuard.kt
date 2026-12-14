package com.zhousl.aether.memory

/**
 * Guards long-term memory against storing sensitive credentials and prevents
 * prompt-injection via recalled memory blocks.
 */
object MemoryPrivacyGuard {
    private val SecretPatterns: List<Pair<Regex, String>> = listOf(
        // OpenAI / Anthropic / DeepSeek / generic sk- API keys
        Regex("""\bsk-[A-Za-z0-9_\-]{16,}\b""") to "[REDACTED_API_KEY]",
        // Google API keys (AIza...)
        Regex("""\bAIza[0-9A-Za-z\-_]{25,}\b""") to "[REDACTED_API_KEY]",
        // GitHub tokens
        Regex("""\b(?:ghp|gho|ghu|ghs|ghr|github_pat)_[A-Za-z0-9_]{20,}\b""") to "[REDACTED_TOKEN]",
        // AWS Access Key ID
        Regex("""\bAKIA[0-9A-Z]{16}\b""") to "[REDACTED_KEY]",
        // Bearer tokens
        Regex("""(?i)\bBearer\s+[A-Za-z0-9\-._~+/]+=*\b""") to "Bearer [REDACTED_TOKEN]",
        // JWT tokens
        Regex("""\beyJ[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}\.[A-Za-z0-9_\-]{10,}\b""") to "[REDACTED_JWT]",
        // PEM Private keys
        Regex("""-----BEGIN [A-Z ]*PRIVATE KEY-----[\s\S]*?-----END [A-Z ]*PRIVATE KEY-----""") to "[REDACTED_PRIVATE_KEY]",
        // Explicit password/secret/api_key assignments
        Regex("""(?i)(?:password|passwd|pwd|api[_\-\s]?key|secret[_\-\s]?key|access[_\-\s]?token|auth[_\-\s]?token|密码|密钥)\s*[:=：]\s*["']?[^\s"'，。,;]{4,}["']?""") to "[REDACTED_SECRET]",
    )

    private val HardBlockKeywords = Regex(
        """(?i)\b(sk-[A-Za-z0-9_\-]{16,}|AIza[0-9A-Za-z\-_]{25,}|ghp_[A-Za-z0-9_]{20,}|BEGIN [A-Z ]*PRIVATE KEY)\b""",
    )

    private val FenceTagRegex = Regex(
        """(?i)</?\s*(?:user_profile|memory_context|aether_memory_context|system|developer|assistant_instructions)[^>]*>""",
    )

    fun containsBlockedSecret(text: String): Boolean {
        if (text.isBlank()) return false
        return HardBlockKeywords.containsMatchIn(text) ||
            SecretPatterns.any { (regex, _) -> regex.containsMatchIn(text) }
    }

    fun redactSecrets(text: String): String {
        var result = text
        for ((regex, replacement) in SecretPatterns) {
            result = regex.replace(result, replacement)
        }
        return result
    }

    fun sanitizeForPromptInjection(text: String): String {
        val redacted = redactSecrets(text)
        return FenceTagRegex.replace(redacted, "")
            .replace("\r\n", "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    /** Conservative token estimate for mixed CJK + Latin text. */
    fun estimateTokens(text: String): Int {
        if (text.isBlank()) return 0
        var cjk = 0
        for (ch in text) {
            val code = ch.code
            if (
                code in 0x4E00..0x9FFF ||
                code in 0x3400..0x4DBF ||
                code in 0x3040..0x30FF ||
                code in 0xAC00..0xD7AF
            ) {
                cjk++
            }
        }
        val other = text.length - cjk
        return cjk + (other + 3) / 4
    }

    /**
     * Produces normalized search tokens suitable for SQLite FTS5, including
     * CJK character bigrams so Chinese queries recall accurately without an external ICU extension.
     */
    fun buildSearchTokens(text: String): String {
        val normalized = text.lowercase()
        val tokens = LinkedHashSet<String>()

        // Latin / numeric words
        Regex("""[a-z0-9_+#.-]{2,}""").findAll(normalized).forEach { match ->
            tokens += match.value
        }

        // CJK runs -> unigrams (if short) + bigrams
        Regex("""[\u4E00-\u9FFF\u3400-\u4DBF\u3040-\u30FF\uAC00-\uD7AF]+""").findAll(normalized).forEach { match ->
            val run = match.value
            if (run.length <= 2) {
                tokens += run
            } else {
                for (i in 0 until run.length - 1) {
                    tokens += run.substring(i, i + 2)
                }
            }
        }
        return tokens.joinToString(" ")
    }

    fun buildFts5OrQuery(query: String): String {
        val tokens = buildSearchTokens(query)
            .split(' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(16)
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" OR ") { token ->
            "\"${token.replace("\"", "")}\""
        }
    }
}
