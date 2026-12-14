package com.zhousl.aether.llm

import com.zhousl.aether.data.AppSettings
import com.zhousl.aether.data.LlmMessage
import com.zhousl.aether.data.LlmTokenUsage
import org.json.JSONObject

enum class NativeLlmProtocol {
    OpenAiChatCompletions,
    AnthropicMessages,
    GoogleGemini,
}

data class NativeToolSchema(
    val name: String,
    val description: String,
    val parametersJson: JSONObject = JSONObject().put("type", "object").put("properties", JSONObject()),
)

data class NativeToolCall(
    val id: String,
    val name: String,
    val argumentsJson: String,
)

data class NativeLlmRequest(
    val settings: AppSettings,
    val systemPrompt: String,
    val messages: List<LlmMessage>,
    val tools: List<NativeToolSchema> = emptyList(),
    val stream: Boolean = true,
    val maxTokens: Int? = null,
    val temperature: Double? = null,
)

sealed interface NativeStreamEvent {
    data class TextDelta(val text: String) : NativeStreamEvent
    data class ReasoningDelta(val text: String) : NativeStreamEvent
    data class ToolCallReady(val toolCall: NativeToolCall) : NativeStreamEvent
    data class Usage(val usage: LlmTokenUsage) : NativeStreamEvent
    data class Completed(val finishReason: String = "") : NativeStreamEvent
}

data class NativeCompletionResult(
    val text: String,
    val reasoning: String = "",
    val toolCalls: List<NativeToolCall> = emptyList(),
    val usage: LlmTokenUsage? = null,
    val finishReason: String = "",
)

class NativeLlmException(
    message: String,
    val httpStatus: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)

fun resolveNativeLlmProtocol(
    providerId: String,
    baseUrl: String,
): NativeLlmProtocol {
    val normalizedId = providerId.trim().lowercase()
    val normalizedUrl = baseUrl.trim().lowercase().trimEnd('/')
    return when {
        normalizedId == "anthropic" ||
            normalizedId == "minimax" ||
            normalizedId == "minimax-cn" ||
            normalizedUrl.endsWith("/anthropic") ||
            normalizedUrl.contains("api.anthropic.com") -> NativeLlmProtocol.AnthropicMessages

        normalizedId == "google" ||
            normalizedUrl.contains("generativelanguage.googleapis.com") -> NativeLlmProtocol.GoogleGemini

        else -> NativeLlmProtocol.OpenAiChatCompletions
    }
}

fun resolveOpenAiChatCompletionsUrl(baseUrl: String): String {
    val trimmed = baseUrl.trim().trimEnd('/')
    if (trimmed.isBlank()) return "https://api.openai.com/v1/chat/completions"
    if (trimmed.endsWith("/chat/completions", ignoreCase = true)) return trimmed
    if (Regex(".*/v\\d+([a-z0-9_-]*)?$", RegexOption.IGNORE_CASE).matches(trimmed)) {
        return "$trimmed/chat/completions"
    }
    return "$trimmed/v1/chat/completions"
}

fun resolveAnthropicMessagesUrl(baseUrl: String): String {
    val trimmed = baseUrl.trim().trimEnd('/')
    if (trimmed.isBlank()) return "https://api.anthropic.com/v1/messages"
    if (trimmed.endsWith("/messages", ignoreCase = true)) return trimmed
    if (trimmed.endsWith("/v1", ignoreCase = true)) return "$trimmed/messages"
    return "$trimmed/v1/messages"
}

fun resolveGeminiGenerateContentUrl(
    baseUrl: String,
    modelId: String,
    stream: Boolean,
): String {
    val trimmed = baseUrl.trim().trimEnd('/')
        .ifBlank { "https://generativelanguage.googleapis.com/v1beta" }
    val normalizedModel = modelId.trim().removePrefix("models/")
    val action = if (stream) "streamGenerateContent?alt=sse" else "generateContent"
    return "$trimmed/models/$normalizedModel:$action"
}
