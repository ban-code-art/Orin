package com.zhousl.aether.llm

import com.zhousl.aether.data.AppSettings
import com.zhousl.aether.data.LlmImagePart
import com.zhousl.aether.data.LlmMessage
import com.zhousl.aether.data.LlmTextPart
import com.zhousl.aether.data.LlmTokenUsage
import com.zhousl.aether.data.applyAetherLlmHeaders
import com.zhousl.aether.data.normalizeReasoningEffort
import java.io.BufferedReader
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private val JsonMediaType = "application/json; charset=utf-8".toMediaType()
private const val AnthropicVersionHeader = "2023-06-01"
private const val DefaultAnthropicMaxTokens = 8192

class NativeLlmClient(
    private val baseHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .build(),
) {
    suspend fun complete(
        request: NativeLlmRequest,
        onEvent: suspend (NativeStreamEvent) -> Unit = {},
    ): NativeCompletionResult = withContext(Dispatchers.IO) {
        val settings = request.settings
        val apiKey = settings.apiKey.trim()
        if (apiKey.isBlank()) {
            throw NativeLlmException("API Key is missing. Please configure a provider API Key in Settings.")
        }
        val modelId = settings.modelId.trim()
        if (modelId.isBlank()) {
            throw NativeLlmException("Model ID is missing. Please select a model first.")
        }

        val protocol = resolveNativeLlmProtocol(
            providerId = settings.piProviderId,
            baseUrl = settings.baseUrl,
        )
        val timeoutSeconds = settings.llmInactivityReconnectTimeoutSeconds.coerceIn(30, 600).toLong()
        val client = baseHttpClient.newBuilder()
            .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
            .build()

        when (protocol) {
            NativeLlmProtocol.OpenAiChatCompletions -> executeOpenAi(client, request, onEvent)
            NativeLlmProtocol.AnthropicMessages -> executeAnthropic(client, request, onEvent)
            NativeLlmProtocol.GoogleGemini -> executeGemini(client, request, onEvent)
        }
    }

    // -------------------------------------------------------------------------
    // OpenAI Chat Completions & OpenAI-Compatible Endpoints
    // -------------------------------------------------------------------------

    private suspend fun executeOpenAi(
        client: OkHttpClient,
        request: NativeLlmRequest,
        onEvent: suspend (NativeStreamEvent) -> Unit,
    ): NativeCompletionResult {
        val settings = request.settings
        val url = resolveOpenAiChatCompletionsUrl(settings.baseUrl)
        val bodyJson = buildOpenAiPayload(request)
        val httpRequest = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${settings.apiKey.trim()}")
            .header("Content-Type", "application/json")
            .apply {
                if (request.stream) header("Accept", "text/event-stream")
            }
            .applyAetherLlmHeaders(settings.userAgent, settings.customHeaders)
            .post(bodyJson.toString().toRequestBody(JsonMediaType))
            .build()

        return client.newCall(httpRequest).executeSuspending().use { response ->
            ensureHttpSuccess(response, "OpenAI")
            if (!request.stream) {
                parseOpenAiNonStreaming(response.body?.string().orEmpty(), onEvent)
            } else {
                parseOpenAiSse(response, onEvent)
            }
        }
    }

    internal fun buildOpenAiPayload(request: NativeLlmRequest): JSONObject {
        val settings = request.settings
        val messagesArray = JSONArray()
        if (request.systemPrompt.isNotBlank()) {
            val sysRole = if (!settings.developerRoleUnsupported &&
                settings.piProviderId.equals("openai", ignoreCase = true) &&
                (settings.modelId.startsWith("o1") || settings.modelId.startsWith("o3") || settings.modelId.startsWith("o4"))
            ) {
                "developer"
            } else {
                "system"
            }
            messagesArray.put(
                JSONObject()
                    .put("role", sysRole)
                    .put("content", request.systemPrompt),
            )
        }
        request.messages.forEach { msg ->
            messagesArray.put(toOpenAiMessage(msg))
        }

        val payload = JSONObject()
            .put("model", settings.modelId.trim())
            .put("messages", messagesArray)
            .put("stream", request.stream)

        if (request.stream && !settings.compatibilityMode) {
            payload.put("stream_options", JSONObject().put("include_usage", true))
        }
        request.maxTokens?.takeIf { it > 0 }?.let { maxTok ->
            if (usesOpenAiMaxCompletionTokens(settings)) {
                payload.put("max_completion_tokens", maxTok)
            } else {
                payload.put("max_tokens", maxTok)
            }
        }
        request.temperature?.let { temp ->
            if (!usesOpenAiMaxCompletionTokens(settings)) {
                payload.put("temperature", temp)
            }
        }

        val effort = normalizeReasoningEffort(settings.reasoningEffort)
        if (effort != "off" && !settings.compatibilityMode) {
            val wireEffort = when (effort) {
                "minimal", "low" -> "low"
                "medium" -> "medium"
                "high", "xhigh", "max" -> "high"
                else -> null
            }
            if (wireEffort != null && supportsOpenAiReasoningEffort(settings)) {
                payload.put("reasoning_effort", wireEffort)
            }
        }

        if (request.tools.isNotEmpty()) {
            val toolsArray = JSONArray()
            request.tools.forEach { tool ->
                toolsArray.put(
                    JSONObject()
                        .put("type", "function")
                        .put(
                            "function",
                            JSONObject()
                                .put("name", tool.name)
                                .put("description", tool.description)
                                .put("parameters", tool.parametersJson),
                        ),
                )
            }
            payload.put("tools", toolsArray)
        }
        return payload
    }

    private fun usesOpenAiMaxCompletionTokens(settings: AppSettings): Boolean {
        val id = settings.modelId.trim().lowercase().substringAfterLast('/')
        return settings.piProviderId.equals("openai", ignoreCase = true) &&
            (id.startsWith("o1") || id.startsWith("o3") || id.startsWith("o4") || id.startsWith("gpt-5"))
    }

    private fun supportsOpenAiReasoningEffort(settings: AppSettings): Boolean {
        val id = settings.modelId.lowercase()
        val provider = settings.piProviderId.lowercase()
        return provider == "openai" ||
            provider == "openrouter" ||
            id.startsWith("o1") ||
            id.startsWith("o3") ||
            id.startsWith("o4") ||
            id.startsWith("gpt-5") ||
            id.contains("thinking") ||
            id.contains("reason")
    }

    private fun toOpenAiMessage(message: LlmMessage): JSONObject {
        if (message.role == "tool") {
            val text = message.contentParts.filterIsInstance<LlmTextPart>().joinToString("\n") { it.text }
            return JSONObject()
                .put("role", "tool")
                .put("tool_call_id", message.toolCallId)
                .put("content", text)
        }
        val hasImages = message.contentParts.any { it is LlmImagePart }
        val json = JSONObject().put("role", message.role)
        val rawToolCalls = message.providerPayload?.optJSONArray("tool_calls")
        if (!hasImages) {
            val text = message.contentParts.filterIsInstance<LlmTextPart>().joinToString("\n") { it.text }
            if (text.isNotEmpty() || rawToolCalls == null) {
                json.put("content", text)
            } else {
                json.put("content", JSONObject.NULL)
            }
        } else {
            val parts = JSONArray()
            message.contentParts.forEach { part ->
                when (part) {
                    is LlmTextPart -> if (part.text.isNotEmpty()) {
                        parts.put(JSONObject().put("type", "text").put("text", part.text))
                    }
                    is LlmImagePart -> {
                        val mime = part.mimeType.ifBlank { "image/jpeg" }
                        parts.put(
                            JSONObject()
                                .put("type", "image_url")
                                .put("image_url", JSONObject().put("url", "data:$mime;base64,${part.base64Data}")),
                        )
                    }
                }
            }
            json.put("content", parts)
        }
        if (rawToolCalls != null && rawToolCalls.length() > 0) {
            json.put("tool_calls", rawToolCalls)
        }
        return json
    }

    private suspend fun parseOpenAiNonStreaming(
        rawBody: String,
        onEvent: suspend (NativeStreamEvent) -> Unit,
    ): NativeCompletionResult {
        val json = JSONObject(rawBody)
        val choice = json.optJSONArray("choices")?.optJSONObject(0)
        val msg = choice?.optJSONObject("message")
        val text = msg?.optString("content").orEmpty()
        val reasoning = msg?.optString("reasoning_content").orEmpty()
            .ifBlank { msg?.optString("reasoning").orEmpty() }
        val finishReason = choice?.optString("finish_reason").orEmpty()
        if (reasoning.isNotBlank()) onEvent(NativeStreamEvent.ReasoningDelta(reasoning))
        if (text.isNotBlank()) onEvent(NativeStreamEvent.TextDelta(text))

        val toolCalls = mutableListOf<NativeToolCall>()
        val rawToolCalls = msg?.optJSONArray("tool_calls")
        if (rawToolCalls != null) {
            for (i in 0 until rawToolCalls.length()) {
                val item = rawToolCalls.optJSONObject(i) ?: continue
                val fn = item.optJSONObject("function") ?: continue
                val tc = NativeToolCall(
                    id = item.optString("id").ifBlank { "call_${UUID.randomUUID()}" },
                    name = fn.optString("name"),
                    argumentsJson = fn.optString("arguments").ifBlank { "{}" },
                )
                toolCalls += tc
                onEvent(NativeStreamEvent.ToolCallReady(tc))
            }
        }
        val usage = parseOpenAiUsage(json.optJSONObject("usage"))
        if (usage != null) onEvent(NativeStreamEvent.Usage(usage))
        onEvent(NativeStreamEvent.Completed(finishReason))
        return NativeCompletionResult(
            text = text,
            reasoning = reasoning,
            toolCalls = toolCalls,
            usage = usage,
            finishReason = finishReason,
        )
    }

    private suspend fun parseOpenAiSse(
        response: Response,
        onEvent: suspend (NativeStreamEvent) -> Unit,
    ): NativeCompletionResult {
        val textBuilder = StringBuilder()
        val reasoningBuilder = StringBuilder()
        val toolCallBuilders = LinkedHashMap<Int, ToolCallAccumulator>()
        var usage: LlmTokenUsage? = null
        var finishReason = ""

        readSseLines(response) { data ->
            if (data == "[DONE]") return@readSseLines
            val chunk = runCatching { JSONObject(data) }.getOrNull() ?: return@readSseLines
            chunk.optJSONObject("error")?.let { err ->
                throw NativeLlmException(err.optString("message").ifBlank { err.toString() })
            }
            parseOpenAiUsage(chunk.optJSONObject("usage"))?.let { parsed ->
                usage = parsed
                onEvent(NativeStreamEvent.Usage(parsed))
            }
            val choice = chunk.optJSONArray("choices")?.optJSONObject(0) ?: return@readSseLines
            val reason = choice.optString("finish_reason")
            if (reason.isNotBlank() && reason != "null") finishReason = reason
            val delta = choice.optJSONObject("delta") ?: return@readSseLines

            val reasoningChunk = delta.optString("reasoning_content")
                .takeIf { it.isNotEmpty() && it != "null" }
                ?: delta.optString("reasoning").takeIf { it.isNotEmpty() && it != "null" }
            if (reasoningChunk != null) {
                reasoningBuilder.append(reasoningChunk)
                onEvent(NativeStreamEvent.ReasoningDelta(reasoningChunk))
            }

            val contentChunk = delta.opt("content") as? String
            if (!contentChunk.isNullOrEmpty()) {
                textBuilder.append(contentChunk)
                onEvent(NativeStreamEvent.TextDelta(contentChunk))
            }

            val tcArray = delta.optJSONArray("tool_calls")
            if (tcArray != null) {
                for (i in 0 until tcArray.length()) {
                    val item = tcArray.optJSONObject(i) ?: continue
                    val index = item.optInt("index", i)
                    val acc = toolCallBuilders.getOrPut(index) { ToolCallAccumulator() }
                    item.optString("id").takeIf { it.isNotBlank() && it != "null" }?.let { acc.id = it }
                    val fn = item.optJSONObject("function")
                    fn?.optString("name")?.takeIf { it.isNotBlank() && it != "null" }?.let { acc.name = it }
                    val argsDelta = fn?.opt("arguments") as? String
                    if (!argsDelta.isNullOrEmpty()) acc.arguments.append(argsDelta)
                }
            }
        }

        val completedToolCalls = toolCallBuilders.values.mapNotNull { acc ->
            if (acc.name.isBlank()) return@mapNotNull null
            NativeToolCall(
                id = acc.id.ifBlank { "call_${UUID.randomUUID()}" },
                name = acc.name,
                argumentsJson = acc.arguments.toString().ifBlank { "{}" },
            ).also { onEvent(NativeStreamEvent.ToolCallReady(it)) }
        }
        onEvent(NativeStreamEvent.Completed(finishReason))
        return NativeCompletionResult(
            text = textBuilder.toString(),
            reasoning = reasoningBuilder.toString(),
            toolCalls = completedToolCalls,
            usage = usage,
            finishReason = finishReason,
        )
    }

    private fun parseOpenAiUsage(obj: JSONObject?): LlmTokenUsage? {
        if (obj == null) return null
        val prompt = obj.optLongOrNull("prompt_tokens")
        val completion = obj.optLongOrNull("completion_tokens")
        val total = obj.optLongOrNull("total_tokens")
        val cached = obj.optJSONObject("prompt_tokens_details")?.optLongOrNull("cached_tokens")
        val reasoning = obj.optJSONObject("completion_tokens_details")?.optLongOrNull("reasoning_tokens")
        if (prompt == null && completion == null && total == null) return null
        return LlmTokenUsage(
            inputTokens = prompt,
            outputTokens = completion,
            totalTokens = total,
            reasoningTokens = reasoning,
            cachedInputTokens = cached,
        ).withMissingTotalResolved()
    }

    // -------------------------------------------------------------------------
    // Anthropic Messages API (Claude + Extended Thinking + Prompt Caching)
    // -------------------------------------------------------------------------

    private suspend fun executeAnthropic(
        client: OkHttpClient,
        request: NativeLlmRequest,
        onEvent: suspend (NativeStreamEvent) -> Unit,
    ): NativeCompletionResult {
        val settings = request.settings
        val url = resolveAnthropicMessagesUrl(settings.baseUrl)
        val bodyJson = buildAnthropicPayload(request)
        val httpRequest = Request.Builder()
            .url(url)
            .header("x-api-key", settings.apiKey.trim())
            .header("anthropic-version", AnthropicVersionHeader)
            .header("Content-Type", "application/json")
            .apply {
                if (request.stream) header("Accept", "text/event-stream")
            }
            .applyAetherLlmHeaders(settings.userAgent, settings.customHeaders)
            .post(bodyJson.toString().toRequestBody(JsonMediaType))
            .build()

        return client.newCall(httpRequest).executeSuspending().use { response ->
            ensureHttpSuccess(response, "Anthropic")
            if (!request.stream) {
                parseAnthropicNonStreaming(response.body?.string().orEmpty(), onEvent)
            } else {
                parseAnthropicSse(response, onEvent)
            }
        }
    }

    internal fun buildAnthropicPayload(request: NativeLlmRequest): JSONObject {
        val settings = request.settings
        val effort = normalizeReasoningEffort(settings.reasoningEffort)
        val thinkingBudget = when (effort) {
            "minimal" -> 1024
            "low" -> 2048
            "medium" -> 6144
            "high" -> 12288
            "xhigh", "max" -> 24576
            else -> 0
        }
        val maxTokens = maxOf(
            request.maxTokens ?: DefaultAnthropicMaxTokens,
            if (thinkingBudget > 0) thinkingBudget + 4096 else DefaultAnthropicMaxTokens,
        )

        val payload = JSONObject()
            .put("model", settings.modelId.trim())
            .put("max_tokens", maxTokens)
            .put("stream", request.stream)

        if (request.systemPrompt.isNotBlank()) {
            payload.put(
                "system",
                JSONArray().put(
                    JSONObject()
                        .put("type", "text")
                        .put("text", request.systemPrompt)
                        .put("cache_control", JSONObject().put("type", "ephemeral")),
                ),
            )
        }
        if (thinkingBudget > 0) {
            payload.put(
                "thinking",
                JSONObject()
                    .put("type", "enabled")
                    .put("budget_tokens", thinkingBudget),
            )
        } else {
            request.temperature?.let { payload.put("temperature", it) }
        }

        val messagesArray = JSONArray()
        var index = 0
        while (index < request.messages.size) {
            val msg = request.messages[index]
            if (msg.role == "tool") {
                // Anthropic requires consecutive tool_result blocks from parallel tool calls
                // to be grouped inside a SINGLE "user" message so roles strictly alternate.
                val toolResultsContent = JSONArray()
                while (index < request.messages.size && request.messages[index].role == "tool") {
                    val toolMsg = request.messages[index]
                    val text = toolMsg.contentParts.filterIsInstance<LlmTextPart>().joinToString("\n") { it.text }
                    toolResultsContent.put(
                        JSONObject()
                            .put("type", "tool_result")
                            .put("tool_use_id", toolMsg.toolCallId)
                            .put("content", text)
                            .put("is_error", toolMsg.isError),
                    )
                    index += 1
                }
                messagesArray.put(
                    JSONObject()
                        .put("role", "user")
                        .put("content", toolResultsContent),
                )
            } else {
                val role = if (msg.role == "assistant") "assistant" else "user"
                val contentArray = JSONArray()
                msg.contentParts.forEach { part ->
                    when (part) {
                        is LlmTextPart -> if (part.text.isNotEmpty()) {
                            contentArray.put(JSONObject().put("type", "text").put("text", part.text))
                        }
                        is LlmImagePart -> {
                            contentArray.put(
                                JSONObject()
                                    .put("type", "image")
                                    .put(
                                        "source",
                                        JSONObject()
                                            .put("type", "base64")
                                            .put("media_type", part.mimeType.ifBlank { "image/jpeg" })
                                            .put("data", part.base64Data),
                                    ),
                            )
                        }
                    }
                }
                if (role == "assistant") {
                    val rawToolCalls = msg.providerPayload?.optJSONArray("tool_calls")
                    if (rawToolCalls != null) {
                        for (i in 0 until rawToolCalls.length()) {
                            val tc = rawToolCalls.optJSONObject(i) ?: continue
                            val fn = tc.optJSONObject("function") ?: continue
                            val inputObj = runCatching { JSONObject(fn.optString("arguments").ifBlank { "{}" }) }
                                .getOrDefault(JSONObject())
                            contentArray.put(
                                JSONObject()
                                    .put("type", "tool_use")
                                    .put("id", tc.optString("id"))
                                    .put("name", fn.optString("name"))
                                    .put("input", inputObj),
                            )
                        }
                    }
                }
                if (contentArray.length() > 0) {
                    messagesArray.put(JSONObject().put("role", role).put("content", contentArray))
                }
                index += 1
            }
        }
        payload.put("messages", messagesArray)

        if (request.tools.isNotEmpty()) {
            val toolsArray = JSONArray()
            request.tools.forEach { tool ->
                toolsArray.put(
                    JSONObject()
                        .put("name", tool.name)
                        .put("description", tool.description)
                        .put("input_schema", tool.parametersJson),
                )
            }
            payload.put("tools", toolsArray)
        }
        return payload
    }

    private suspend fun parseAnthropicNonStreaming(
        rawBody: String,
        onEvent: suspend (NativeStreamEvent) -> Unit,
    ): NativeCompletionResult {
        val json = JSONObject(rawBody)
        val textBuilder = StringBuilder()
        val reasoningBuilder = StringBuilder()
        val toolCalls = mutableListOf<NativeToolCall>()
        val blocks = json.optJSONArray("content")
        if (blocks != null) {
            for (i in 0 until blocks.length()) {
                val block = blocks.optJSONObject(i) ?: continue
                when (block.optString("type")) {
                    "thinking" -> {
                        val t = block.optString("thinking")
                        if (t.isNotEmpty()) {
                            reasoningBuilder.append(t)
                            onEvent(NativeStreamEvent.ReasoningDelta(t))
                        }
                    }
                    "text" -> {
                        val t = block.optString("text")
                        if (t.isNotEmpty()) {
                            textBuilder.append(t)
                            onEvent(NativeStreamEvent.TextDelta(t))
                        }
                    }
                    "tool_use" -> {
                        val tc = NativeToolCall(
                            id = block.optString("id").ifBlank { "toolu_${UUID.randomUUID()}" },
                            name = block.optString("name"),
                            argumentsJson = block.optJSONObject("input")?.toString() ?: "{}",
                        )
                        toolCalls += tc
                        onEvent(NativeStreamEvent.ToolCallReady(tc))
                    }
                }
            }
        }
        val usage = parseAnthropicUsage(json.optJSONObject("usage"))
        if (usage != null) onEvent(NativeStreamEvent.Usage(usage))
        val finishReason = json.optString("stop_reason")
        onEvent(NativeStreamEvent.Completed(finishReason))
        return NativeCompletionResult(
            text = textBuilder.toString(),
            reasoning = reasoningBuilder.toString(),
            toolCalls = toolCalls,
            usage = usage,
            finishReason = finishReason,
        )
    }

    private suspend fun parseAnthropicSse(
        response: Response,
        onEvent: suspend (NativeStreamEvent) -> Unit,
    ): NativeCompletionResult {
        val textBuilder = StringBuilder()
        val reasoningBuilder = StringBuilder()
        val toolBuilders = LinkedHashMap<Int, ToolCallAccumulator>()
        var inputTokens: Long? = null
        var outputTokens: Long? = null
        var cacheReadTokens: Long? = null
        var cacheWriteTokens: Long? = null
        var finishReason = ""

        readSseLines(response) { data ->
            val obj = runCatching { JSONObject(data) }.getOrNull() ?: return@readSseLines
            when (obj.optString("type")) {
                "error" -> {
                    val err = obj.optJSONObject("error")
                    throw NativeLlmException(err?.optString("message").orEmpty().ifBlank { obj.toString() })
                }
                "message_start" -> {
                    val u = obj.optJSONObject("message")?.optJSONObject("usage")
                    if (u != null) {
                        inputTokens = u.optLongOrNull("input_tokens")
                        cacheReadTokens = u.optLongOrNull("cache_read_input_tokens")
                        cacheWriteTokens = u.optLongOrNull("cache_creation_input_tokens")
                    }
                }
                "content_block_start" -> {
                    val index = obj.optInt("index", -1)
                    val block = obj.optJSONObject("content_block")
                    if (index >= 0 && block?.optString("type") == "tool_use") {
                        toolBuilders[index] = ToolCallAccumulator(
                            id = block.optString("id"),
                            name = block.optString("name"),
                        )
                    }
                }
                "content_block_delta" -> {
                    val index = obj.optInt("index", -1)
                    val delta = obj.optJSONObject("delta") ?: return@readSseLines
                    when (delta.optString("type")) {
                        "thinking_delta" -> {
                            val chunk = delta.optString("thinking")
                            if (chunk.isNotEmpty()) {
                                reasoningBuilder.append(chunk)
                                onEvent(NativeStreamEvent.ReasoningDelta(chunk))
                            }
                        }
                        "text_delta" -> {
                            val chunk = delta.optString("text")
                            if (chunk.isNotEmpty()) {
                                textBuilder.append(chunk)
                                onEvent(NativeStreamEvent.TextDelta(chunk))
                            }
                        }
                        "input_json_delta" -> {
                            val chunk = delta.optString("partial_json")
                            if (chunk.isNotEmpty()) {
                                toolBuilders[index]?.arguments?.append(chunk)
                            }
                        }
                    }
                }
                "message_delta" -> {
                    val stop = obj.optJSONObject("delta")?.optString("stop_reason").orEmpty()
                    if (stop.isNotBlank() && stop != "null") finishReason = stop
                    obj.optJSONObject("usage")?.optLongOrNull("output_tokens")?.let { outputTokens = it }
                }
            }
        }

        val completedToolCalls = toolBuilders.values.mapNotNull { acc ->
            if (acc.name.isBlank()) return@mapNotNull null
            NativeToolCall(
                id = acc.id.ifBlank { "toolu_${UUID.randomUUID()}" },
                name = acc.name,
                argumentsJson = acc.arguments.toString().ifBlank { "{}" },
            ).also { onEvent(NativeStreamEvent.ToolCallReady(it)) }
        }
        val usage = if (inputTokens != null || outputTokens != null) {
            LlmTokenUsage(
                inputTokens = inputTokens,
                outputTokens = outputTokens,
                cachedInputTokens = cacheReadTokens,
                cacheWriteTokens = cacheWriteTokens,
            ).withMissingTotalResolved().also { onEvent(NativeStreamEvent.Usage(it)) }
        } else {
            null
        }
        onEvent(NativeStreamEvent.Completed(finishReason))
        return NativeCompletionResult(
            text = textBuilder.toString(),
            reasoning = reasoningBuilder.toString(),
            toolCalls = completedToolCalls,
            usage = usage,
            finishReason = finishReason,
        )
    }

    private fun parseAnthropicUsage(obj: JSONObject?): LlmTokenUsage? {
        if (obj == null) return null
        val input = obj.optLongOrNull("input_tokens")
        val output = obj.optLongOrNull("output_tokens")
        if (input == null && output == null) return null
        return LlmTokenUsage(
            inputTokens = input,
            outputTokens = output,
            cachedInputTokens = obj.optLongOrNull("cache_read_input_tokens"),
            cacheWriteTokens = obj.optLongOrNull("cache_creation_input_tokens"),
        ).withMissingTotalResolved()
    }

    // -------------------------------------------------------------------------
    // Google Gemini API (streamGenerateContent + Thinking + Multimodal)
    // -------------------------------------------------------------------------

    private suspend fun executeGemini(
        client: OkHttpClient,
        request: NativeLlmRequest,
        onEvent: suspend (NativeStreamEvent) -> Unit,
    ): NativeCompletionResult {
        val settings = request.settings
        val url = resolveGeminiGenerateContentUrl(
            baseUrl = settings.baseUrl,
            modelId = settings.modelId,
            stream = request.stream,
        )
        val bodyJson = buildGeminiPayload(request)
        val httpRequest = Request.Builder()
            .url(url)
            .header("x-goog-api-key", settings.apiKey.trim())
            .header("Content-Type", "application/json")
            .apply {
                if (request.stream) header("Accept", "text/event-stream")
            }
            .applyAetherLlmHeaders(settings.userAgent, settings.customHeaders)
            .post(bodyJson.toString().toRequestBody(JsonMediaType))
            .build()

        return client.newCall(httpRequest).executeSuspending().use { response ->
            ensureHttpSuccess(response, "Gemini")
            if (!request.stream) {
                parseGeminiSingleJson(response.body?.string().orEmpty(), onEvent)
            } else {
                parseGeminiSse(response, onEvent)
            }
        }
    }

    internal fun buildGeminiPayload(request: NativeLlmRequest): JSONObject {
        val settings = request.settings
        val payload = JSONObject()
        if (request.systemPrompt.isNotBlank()) {
            payload.put(
                "systemInstruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", request.systemPrompt)),
                ),
            )
        }

        val contents = JSONArray()
        var index = 0
        while (index < request.messages.size) {
            val msg = request.messages[index]
            if (msg.role == "tool") {
                // Gemini requires all functionResponse parts for parallel functionCalls
                // to be combined in a single "user" turn.
                val parts = JSONArray()
                while (index < request.messages.size && request.messages[index].role == "tool") {
                    val toolMsg = request.messages[index]
                    val text = toolMsg.contentParts.filterIsInstance<LlmTextPart>().joinToString("\n") { it.text }
                    parts.put(
                        JSONObject().put(
                            "functionResponse",
                            JSONObject()
                                .put("name", toolMsg.toolName.ifBlank { "tool" })
                                .put("response", JSONObject().put("result", text)),
                        ),
                    )
                    index += 1
                }
                if (parts.length() > 0) {
                    contents.put(JSONObject().put("role", "user").put("parts", parts))
                }
            } else {
                val role = if (msg.role == "assistant") "model" else "user"
                val parts = JSONArray()
                msg.contentParts.forEach { part ->
                    when (part) {
                        is LlmTextPart -> if (part.text.isNotEmpty()) {
                            parts.put(JSONObject().put("text", part.text))
                        }
                        is LlmImagePart -> {
                            parts.put(
                                JSONObject().put(
                                    "inlineData",
                                    JSONObject()
                                        .put("mimeType", part.mimeType.ifBlank { "image/jpeg" })
                                        .put("data", part.base64Data),
                                ),
                            )
                        }
                    }
                }
                if (role == "model") {
                    val rawToolCalls = msg.providerPayload?.optJSONArray("tool_calls")
                    if (rawToolCalls != null) {
                        for (i in 0 until rawToolCalls.length()) {
                            val tc = rawToolCalls.optJSONObject(i) ?: continue
                            val fn = tc.optJSONObject("function") ?: continue
                            val argsObj = runCatching { JSONObject(fn.optString("arguments").ifBlank { "{}" }) }
                                .getOrDefault(JSONObject())
                            parts.put(
                                JSONObject().put(
                                    "functionCall",
                                    JSONObject()
                                        .put("name", fn.optString("name"))
                                        .put("args", argsObj),
                                ),
                            )
                        }
                    }
                }
                if (parts.length() > 0) {
                    contents.put(JSONObject().put("role", role).put("parts", parts))
                }
                index += 1
            }
        }
        payload.put("contents", contents)

        val genConfig = JSONObject()
        request.maxTokens?.takeIf { it > 0 }?.let { genConfig.put("maxOutputTokens", it) }
        request.temperature?.let { genConfig.put("temperature", it) }

        val effort = normalizeReasoningEffort(settings.reasoningEffort)
        if (effort != "off") {
            val thinkingBudget = when (effort) {
                "minimal" -> 512
                "low" -> 2048
                "medium" -> 6144
                "high", "xhigh", "max" -> 16384
                else -> 0
            }
            if (thinkingBudget > 0) {
                genConfig.put(
                    "thinkingConfig",
                    JSONObject()
                        .put("includeThoughts", true)
                        .put("thinkingBudget", thinkingBudget),
                )
            }
        }
        if (genConfig.length() > 0) {
            payload.put("generationConfig", genConfig)
        }

        if (request.tools.isNotEmpty()) {
            val declarations = JSONArray()
            request.tools.forEach { tool ->
                declarations.put(
                    JSONObject()
                        .put("name", tool.name)
                        .put("description", tool.description)
                        .put("parameters", tool.parametersJson),
                )
            }
            payload.put("tools", JSONArray().put(JSONObject().put("functionDeclarations", declarations)))
        }
        return payload
    }

    private suspend fun parseGeminiSingleJson(
        rawBody: String,
        onEvent: suspend (NativeStreamEvent) -> Unit,
    ): NativeCompletionResult {
        val textBuilder = StringBuilder()
        val reasoningBuilder = StringBuilder()
        val toolCalls = mutableListOf<NativeToolCall>()
        val obj = JSONObject(rawBody)
        var usage: LlmTokenUsage? = null
        var finishReason = ""
        processGeminiChunk(obj, textBuilder, reasoningBuilder, toolCalls, onEvent, onUsage = { usage = it }) {
            finishReason = it
        }
        onEvent(NativeStreamEvent.Completed(finishReason))
        return NativeCompletionResult(
            text = textBuilder.toString(),
            reasoning = reasoningBuilder.toString(),
            toolCalls = toolCalls,
            usage = usage,
            finishReason = finishReason,
        )
    }

    private suspend fun parseGeminiSse(
        response: Response,
        onEvent: suspend (NativeStreamEvent) -> Unit,
    ): NativeCompletionResult {
        val textBuilder = StringBuilder()
        val reasoningBuilder = StringBuilder()
        val toolCalls = mutableListOf<NativeToolCall>()
        var usage: LlmTokenUsage? = null
        var finishReason = ""

        readSseLines(response) { data ->
            val obj = runCatching { JSONObject(data) }.getOrNull() ?: return@readSseLines
            processGeminiChunk(obj, textBuilder, reasoningBuilder, toolCalls, onEvent, onUsage = { usage = it }) {
                finishReason = it
            }
        }
        onEvent(NativeStreamEvent.Completed(finishReason))
        return NativeCompletionResult(
            text = textBuilder.toString(),
            reasoning = reasoningBuilder.toString(),
            toolCalls = toolCalls,
            usage = usage,
            finishReason = finishReason,
        )
    }

    private suspend fun processGeminiChunk(
        obj: JSONObject,
        textBuilder: StringBuilder,
        reasoningBuilder: StringBuilder,
        toolCalls: MutableList<NativeToolCall>,
        onEvent: suspend (NativeStreamEvent) -> Unit,
        onUsage: (LlmTokenUsage) -> Unit,
        onFinishReason: (String) -> Unit,
    ) {
        obj.optJSONObject("error")?.let { err ->
            throw NativeLlmException(err.optString("message").ifBlank { err.toString() })
        }
        val usageMeta = obj.optJSONObject("usageMetadata")
        if (usageMeta != null) {
            val parsed = LlmTokenUsage(
                inputTokens = usageMeta.optLongOrNull("promptTokenCount"),
                outputTokens = usageMeta.optLongOrNull("candidatesTokenCount"),
                totalTokens = usageMeta.optLongOrNull("totalTokenCount"),
                reasoningTokens = usageMeta.optLongOrNull("thoughtsTokenCount"),
                cachedInputTokens = usageMeta.optLongOrNull("cachedContentTokenCount"),
            ).withMissingTotalResolved()
            onUsage(parsed)
            onEvent(NativeStreamEvent.Usage(parsed))
        }
        val candidate = obj.optJSONArray("candidates")?.optJSONObject(0) ?: return
        val reason = candidate.optString("finishReason")
        if (reason.isNotBlank() && reason != "null") onFinishReason(reason)
        val parts = candidate.optJSONObject("content")?.optJSONArray("parts") ?: return
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            val isThought = part.optBoolean("thought", false)
            val text = part.opt("text") as? String
            if (!text.isNullOrEmpty()) {
                if (isThought) {
                    reasoningBuilder.append(text)
                    onEvent(NativeStreamEvent.ReasoningDelta(text))
                } else {
                    textBuilder.append(text)
                    onEvent(NativeStreamEvent.TextDelta(text))
                }
            }
            val fnCall = part.optJSONObject("functionCall")
            if (fnCall != null) {
                val tc = NativeToolCall(
                    id = "gemini_call_${UUID.randomUUID()}",
                    name = fnCall.optString("name"),
                    argumentsJson = fnCall.optJSONObject("args")?.toString() ?: "{}",
                )
                toolCalls += tc
                onEvent(NativeStreamEvent.ToolCallReady(tc))
            }
        }
    }

    // -------------------------------------------------------------------------
    // Shared HTTP & SSE Utilities
    // -------------------------------------------------------------------------

    private fun ensureHttpSuccess(response: Response, providerLabel: String) {
        if (response.isSuccessful) return
        val bodySnippet = runCatching { response.body?.string().orEmpty() }.getOrDefault("").take(1500)
        val parsedMessage = extractErrorMessage(bodySnippet).ifBlank {
            "$providerLabel request failed with HTTP ${response.code}."
        }
        throw NativeLlmException(
            message = parsedMessage,
            httpStatus = response.code,
        )
    }

    private fun extractErrorMessage(body: String): String {
        if (body.isBlank()) return ""
        return runCatching {
            val json = JSONObject(body)
            val err = json.opt("error")
            when (err) {
                is JSONObject -> err.optString("message").ifBlank { err.toString() }
                is String -> err
                else -> json.optString("message").ifBlank { body.take(300) }
            }
        }.getOrDefault(body.take(300))
    }

    private suspend fun readSseLines(
        response: Response,
        onData: suspend (String) -> Unit,
    ) {
        val body = response.body ?: return
        val reader: BufferedReader = body.charStream().buffered()
        val dataBuffer = StringBuilder()
        reader.use {
            while (true) {
                currentCoroutineContext().ensureActive()
                val line = it.readLine() ?: break
                if (line.isEmpty()) {
                    if (dataBuffer.isNotEmpty()) {
                        val payload = dataBuffer.toString().trim()
                        dataBuffer.setLength(0)
                        if (payload.isNotEmpty()) onData(payload)
                    }
                    continue
                }
                if (line.startsWith(":")) continue
                if (line.startsWith("data:")) {
                    val value = line.removePrefix("data:").trimStart()
                    if (dataBuffer.isNotEmpty()) dataBuffer.append('\n')
                    dataBuffer.append(value)
                }
            }
            if (dataBuffer.isNotEmpty()) {
                val payload = dataBuffer.toString().trim()
                if (payload.isNotEmpty()) onData(payload)
            }
        }
    }

    private suspend fun Call.executeSuspending(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(
            object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (continuation.isActive) {
                        if (call.isCanceled()) {
                            continuation.resumeWithException(CancellationException("LLM request cancelled"))
                        } else {
                            continuation.resumeWithException(NativeLlmException(e.message ?: "Network error", cause = e))
                        }
                    }
                }

                override fun onResponse(call: Call, response: Response) {
                    if (continuation.isActive) {
                        continuation.resume(response)
                    } else {
                        response.close()
                    }
                }
            },
        )
    }

    private data class ToolCallAccumulator(
        var id: String = "",
        var name: String = "",
        val arguments: StringBuilder = StringBuilder(),
    )

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null
}
