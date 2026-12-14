package com.zhousl.aether.llm

import com.zhousl.aether.data.withRevisionSource
import com.zhousl.aether.document.RevisionRef
import com.zhousl.aether.document.RevisionSource
import com.zhousl.aether.data.AppSettings
import com.zhousl.aether.data.LlmMessage
import com.zhousl.aether.data.LlmTextPart
import com.zhousl.aether.ui.resolveBrandProviderIdForModel
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NativeLlmClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: NativeLlmClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = NativeLlmClient()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun revisionIsUserDataOncePerRequestAcrossToolRoundTrips() = runTest {
        val source = RevisionSource(RevisionRef("S", "m1", "D", 1), "pine-END")
        val original = listOf(LlmMessage("user", listOf(LlmTextPart("edit title"))))
        for ((provider, callJson, answerJson) in listOf(
            Triple("openai",
                """{"choices":[{"message":{"role":"assistant","tool_calls":[{"id":"c1","type":"function","function":{"name":"update_document","arguments":"{}"}}]}}]}""",
                """{"choices":[{"message":{"role":"assistant","content":"ok"}}]}"""),
            Triple("anthropic",
                """{"content":[{"type":"tool_use","id":"c1","name":"update_document","input":{}}]}""",
                """{"content":[{"type":"text","text":"ok"}]}"""),
            Triple("google",
                """{"candidates":[{"content":{"parts":[{"functionCall":{"name":"update_document","args":{}}}]}}]}""",
                """{"candidates":[{"content":{"parts":[{"text":"ok"}]}}]}"""),
        )) {
            val settings = AppSettings(piProviderId = provider, modelId = "test", apiKey = "test",
                baseUrl = server.url("/").toString().trimEnd('/'))
            val input = original.withRevisionSource(source)
            val request = NativeLlmRequest(settings, "system", input, stream = false)
            server.enqueue(MockResponse().setBody(callJson))
            server.enqueue(MockResponse().setBody(answerJson))
            val calls = client.complete(request).toolCalls
            val call = calls.single()
            val messages = input + LlmMessage("assistant", emptyList(),
                providerPayload = NativeBuiltInTools.toOpenAiAssistantToolCallsJson(calls)) +
                LlmMessage("tool", listOf(LlmTextPart("saved")), toolCallId = call.id, toolName = call.name)
            assertEquals("ok", client.complete(request.copy(messages = messages)).text)
            repeat(2) {
                val body = server.takeRequest().body.readUtf8()
                assertEquals(1, Regex("pine-END").findAll(body).count())
                val array = org.json.JSONObject(body).getJSONArray(if (provider == "google") "contents" else "messages")
                val user = (0 until array.length()).map { array.getJSONObject(it) }
                    .single { it.toString().contains("pine-END") }
                assertEquals("user", user.getString("role"))
                assertTrue(user.toString().contains("edit title"))
                if (it == 1) assertTrue(body.contains("saved"))
            }
        }
    }

    @Test
    fun resolveProtocolsAndUrlsCorrectly() {
        assertEquals(
            NativeLlmProtocol.OpenAiChatCompletions,
            resolveNativeLlmProtocol("openai", "https://api.openai.com/v1"),
        )
        assertEquals(
            NativeLlmProtocol.OpenAiChatCompletions,
            resolveNativeLlmProtocol("deepseek", "https://api.deepseek.com"),
        )
        assertEquals(
            NativeLlmProtocol.AnthropicMessages,
            resolveNativeLlmProtocol("anthropic", "https://api.anthropic.com"),
        )
        assertEquals(
            NativeLlmProtocol.AnthropicMessages,
            resolveNativeLlmProtocol("minimax", "https://api.minimax.io/anthropic"),
        )
        assertEquals(
            NativeLlmProtocol.GoogleGemini,
            resolveNativeLlmProtocol("google", "https://generativelanguage.googleapis.com/v1beta"),
        )

        assertEquals(
            "https://api.deepseek.com/v1/chat/completions",
            resolveOpenAiChatCompletionsUrl("https://api.deepseek.com"),
        )
        assertEquals(
            "https://api.z.ai/api/coding/paas/v4/chat/completions",
            resolveOpenAiChatCompletionsUrl("https://api.z.ai/api/coding/paas/v4"),
        )
        assertEquals(
            "https://api.anthropic.com/v1/messages",
            resolveAnthropicMessagesUrl("https://api.anthropic.com"),
        )
        assertEquals(
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:streamGenerateContent?alt=sse",
            resolveGeminiGenerateContentUrl("https://generativelanguage.googleapis.com/v1beta", "gemini-2.5-flash", true),
        )
    }

    @Test
    fun modelBrandIconMappingMatchesMajorFamilies() {
        assertEquals("openai", resolveBrandProviderIdForModel("openai/gpt-5.4", "openrouter"))
        assertEquals("openai", resolveBrandProviderIdForModel("o3-mini", "openai-compatible"))
        assertEquals("anthropic", resolveBrandProviderIdForModel("anthropic/claude-sonnet-4-5", "openrouter"))
        assertEquals("google", resolveBrandProviderIdForModel("gemini-2.5-pro", "openai-compatible"))
        assertEquals("deepseek", resolveBrandProviderIdForModel("deepseek-r1", "openai-compatible"))
        assertEquals("xai", resolveBrandProviderIdForModel("grok-4.3", "openrouter"))
        assertEquals("moonshotai", resolveBrandProviderIdForModel("kimi-k2-thinking", "openai-compatible"))
        assertEquals("zai", resolveBrandProviderIdForModel("glm-5.2", "openai-compatible"))
        assertEquals("minimax", resolveBrandProviderIdForModel("MiniMax-M2.7", "openai-compatible"))
        assertEquals("openrouter", resolveBrandProviderIdForModel("custom-unknown-model", "openrouter"))
    }

    @Test
    fun openAiSseStreamsReasoningTextToolCallsAndUsage() = runTest {
        val sse = buildString {
            appendLine("""data: {"choices":[{"delta":{"reasoning_content":"Think 1 "}}]}""")
            appendLine()
            appendLine("""data: {"choices":[{"delta":{"content":"Hello "}}]}""")
            appendLine()
            appendLine("""data: {"choices":[{"delta":{"content":"world!"}}]}""")
            appendLine()
            appendLine("""data: {"choices":[{"delta":{"tool_calls":[{"index":0,"id":"call_1","function":{"name":"create_document","arguments":"{\"title\":"}}]}}]}""")
            appendLine()
            appendLine("""data: {"choices":[{"delta":{"tool_calls":[{"index":0,"function":{"arguments":"\"Report\"}"}}]},"finish_reason":"tool_calls"}]}""")
            appendLine()
            appendLine("""data: {"choices":[],"usage":{"prompt_tokens":120,"completion_tokens":45,"total_tokens":165,"prompt_tokens_details":{"cached_tokens":80}}}""")
            appendLine()
            appendLine("data: [DONE]")
            appendLine()
        }
        server.enqueue(MockResponse().setResponseCode(200).setBody(sse))

        val settings = AppSettings(
            piProviderId = "openai",
            apiKey = "sk-test",
            baseUrl = server.url("/v1").toString(),
            modelId = "gpt-5.4",
            reasoningEffort = "medium",
        )
        val events = mutableListOf<NativeStreamEvent>()
        val result = client.complete(
            NativeLlmRequest(
                settings = settings,
                systemPrompt = "You are helpful.",
                messages = listOf(LlmMessage("user", listOf(LlmTextPart("Hi")))),
                stream = true,
            ),
        ) { events += it }

        assertEquals("Hello world!", result.text)
        assertEquals("Think 1 ", result.reasoning)
        assertEquals(1, result.toolCalls.size)
        assertEquals("create_document", result.toolCalls[0].name)
        assertEquals("""{"title":"Report"}""", result.toolCalls[0].argumentsJson)
        assertEquals(120L, result.usage?.inputTokens)
        assertEquals(45L, result.usage?.outputTokens)
        assertEquals(80L, result.usage?.cachedInputTokens)
        assertTrue(events.any { it is NativeStreamEvent.TextDelta })
        assertTrue(events.any { it is NativeStreamEvent.ReasoningDelta })

        val recorded = server.takeRequest()
        assertEquals("Bearer sk-test", recorded.getHeader("Authorization"))
        assertEquals("/v1/chat/completions", recorded.path)
    }

    @Test
    fun anthropicSseStreamsThinkingTextAndCacheUsage() = runTest {
        val sse = buildString {
            appendLine("event: message_start")
            appendLine("""data: {"type":"message_start","message":{"usage":{"input_tokens":200,"cache_read_input_tokens":150}}}""")
            appendLine()
            appendLine("event: content_block_delta")
            appendLine("""data: {"type":"content_block_delta","index":0,"delta":{"type":"thinking_delta","thinking":"Step A"}}""")
            appendLine()
            appendLine("event: content_block_delta")
            appendLine("""data: {"type":"content_block_delta","index":1,"delta":{"type":"text_delta","text":"Answer!"}}""")
            appendLine()
            appendLine("event: message_delta")
            appendLine("""data: {"type":"message_delta","delta":{"stop_reason":"end_turn"},"usage":{"output_tokens":30}}""")
            appendLine()
        }
        server.enqueue(MockResponse().setResponseCode(200).setBody(sse))

        val settings = AppSettings(
            piProviderId = "anthropic",
            apiKey = "sk-ant-test",
            baseUrl = server.url("").toString().trimEnd('/'),
            modelId = "claude-sonnet-4-5",
            reasoningEffort = "low",
        )
        val result = client.complete(
            NativeLlmRequest(
                settings = settings,
                systemPrompt = "Be concise.",
                messages = listOf(LlmMessage("user", listOf(LlmTextPart("Hello")))),
                stream = true,
            ),
        )

        assertEquals("Step A", result.reasoning)
        assertEquals("Answer!", result.text)
        assertEquals(200L, result.usage?.inputTokens)
        assertEquals(30L, result.usage?.outputTokens)
        assertEquals(150L, result.usage?.cachedInputTokens)

        val recorded = server.takeRequest()
        assertEquals("sk-ant-test", recorded.getHeader("x-api-key"))
        assertEquals("/v1/messages", recorded.path)
    }

    @Test
    fun geminiSseStreamsThoughtTextAndUsage() = runTest {
        val sse = buildString {
            appendLine("""data: {"candidates":[{"content":{"parts":[{"thought":true,"text":"Plan..."}]}}]}""")
            appendLine()
            appendLine("""data: {"candidates":[{"content":{"parts":[{"text":"Done!"}]},"finishReason":"STOP"}],"usageMetadata":{"promptTokenCount":50,"candidatesTokenCount":12,"thoughtsTokenCount":10,"totalTokenCount":72}}""")
            appendLine()
        }
        server.enqueue(MockResponse().setResponseCode(200).setBody(sse))

        val settings = AppSettings(
            piProviderId = "google",
            apiKey = "AIza-test",
            baseUrl = server.url("/v1beta").toString().trimEnd('/'),
            modelId = "gemini-2.5-flash",
            reasoningEffort = "low",
        )
        val result = client.complete(
            NativeLlmRequest(
                settings = settings,
                systemPrompt = "Help user.",
                messages = listOf(LlmMessage("user", listOf(LlmTextPart("Hi")))),
                stream = true,
            ),
        )

        assertEquals("Plan...", result.reasoning)
        assertEquals("Done!", result.text)
        assertEquals(50L, result.usage?.inputTokens)
        assertEquals(12L, result.usage?.outputTokens)
        assertEquals(10L, result.usage?.reasoningTokens)

        val recorded = server.takeRequest()
        assertEquals("AIza-test", recorded.getHeader("x-goog-api-key"))
        assertEquals("/v1beta/models/gemini-2.5-flash:streamGenerateContent?alt=sse", recorded.path)
    }

    @Test
    fun anthropicAndGeminiMergeParallelToolResultsIntoSingleUserTurn() {
        val parallelCalls = listOf(
            NativeToolCall("call_1", NativeBuiltInTools.TOOL_SEARCH_WEB, """{"query":"Kyoto"}"""),
            NativeToolCall("call_2", NativeBuiltInTools.TOOL_SEARCH_IMAGES, """{"query":"Kyoto autumn"}"""),
        )
        val messages = listOf(
            LlmMessage("user", listOf(LlmTextPart("京都红叶攻略"))),
            LlmMessage(
                role = "assistant",
                contentParts = emptyList(),
                providerPayload = NativeBuiltInTools.toOpenAiAssistantToolCallsJson(parallelCalls),
            ),
            LlmMessage(
                role = "tool",
                contentParts = listOf(LlmTextPart("Web result")),
                toolCallId = "call_1",
                toolName = NativeBuiltInTools.TOOL_SEARCH_WEB,
            ),
            LlmMessage(
                role = "tool",
                contentParts = listOf(LlmTextPart("Image result")),
                toolCallId = "call_2",
                toolName = NativeBuiltInTools.TOOL_SEARCH_IMAGES,
            ),
        )

        val antPayload = client.buildAnthropicPayload(
            NativeLlmRequest(
                settings = AppSettings(piProviderId = "anthropic", apiKey = "sk", modelId = "claude-sonnet-4-5"),
                systemPrompt = "Help",
                messages = messages,
            ),
        )
        val antMsgs = antPayload.getJSONArray("messages")
        // Strict role alternation: user -> assistant -> single merged user (NOT 4 messages!)
        assertEquals(3, antMsgs.length())
        assertEquals("user", antMsgs.getJSONObject(2).getString("role"))
        val antToolResults = antMsgs.getJSONObject(2).getJSONArray("content")
        assertEquals(2, antToolResults.length())
        assertEquals("call_1", antToolResults.getJSONObject(0).getString("tool_use_id"))
        assertEquals("call_2", antToolResults.getJSONObject(1).getString("tool_use_id"))

        val gemPayload = client.buildGeminiPayload(
            NativeLlmRequest(
                settings = AppSettings(piProviderId = "google", apiKey = "AIza", modelId = "gemini-2.5-flash"),
                systemPrompt = "Help",
                messages = messages,
            ),
        )
        val gemContents = gemPayload.getJSONArray("contents")
        assertEquals(3, gemContents.length())
        assertEquals("user", gemContents.getJSONObject(2).getString("role"))
        val gemParts = gemContents.getJSONObject(2).getJSONArray("parts")
        assertEquals(2, gemParts.length())
        assertEquals(NativeBuiltInTools.TOOL_SEARCH_WEB, gemParts.getJSONObject(0).getJSONObject("functionResponse").getString("name"))
        assertEquals(NativeBuiltInTools.TOOL_SEARCH_IMAGES, gemParts.getJSONObject(1).getJSONObject("functionResponse").getString("name"))
    }

    @Test
    fun openAiUsesMaxCompletionTokensForReasoningModelsAndRespectsCompatibilityMode() {
        val reasoningPayload = client.buildOpenAiPayload(
            NativeLlmRequest(
                settings = AppSettings(
                    piProviderId = "openai",
                    apiKey = "sk-test",
                    modelId = "gpt-5.4",
                    compatibilityMode = false,
                ),
                systemPrompt = "Sys",
                messages = listOf(LlmMessage("user", listOf(LlmTextPart("Hi")))),
                stream = true,
                maxTokens = 256,
                temperature = 0.2,
            ),
        )
        assertEquals(256, reasoningPayload.getInt("max_completion_tokens"))
        assertTrue(!reasoningPayload.has("max_tokens"))
        assertTrue(!reasoningPayload.has("temperature"))
        assertTrue(reasoningPayload.has("stream_options"))

        val compatPayload = client.buildOpenAiPayload(
            NativeLlmRequest(
                settings = AppSettings(
                    piProviderId = "openai-compatible",
                    apiKey = "sk-test",
                    modelId = "deepseek-chat",
                    compatibilityMode = true,
                ),
                systemPrompt = "Sys",
                messages = listOf(LlmMessage("user", listOf(LlmTextPart("Hi")))),
                stream = true,
                maxTokens = 256,
                temperature = 0.2,
            ),
        )
        assertEquals(256, compatPayload.getInt("max_tokens"))
        assertTrue(!compatPayload.has("stream_options"))
    }
}
