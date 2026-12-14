package com.zhousl.aether.web

import com.zhousl.aether.data.AppSettings
import com.zhousl.aether.data.LlmMessage
import com.zhousl.aether.data.LlmTextPart
import com.zhousl.aether.llm.NativeBuiltInTools
import com.zhousl.aether.llm.NativeLlmClient
import com.zhousl.aether.llm.NativeLlmRequest
import com.zhousl.aether.llm.NativeToolCall
import com.zhousl.aether.ui.ComparisonItem
import com.zhousl.aether.ui.FormQuestion
import com.zhousl.aether.ui.GalleryImageItem
import com.zhousl.aether.ui.RichMessagePayload
import com.zhousl.aether.ui.RichMessagePayloadCodec
import com.zhousl.aether.ui.RichWidget
import com.zhousl.aether.ui.SourceCitation
import com.zhousl.aether.ui.TimelineStep
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RichWidgetsAndWebSearchTest {
    private lateinit var server: MockWebServer
    private lateinit var searchEngine: NativeWebSearchEngine
    private lateinit var llmClient: NativeLlmClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        searchEngine = NativeWebSearchEngine()
        llmClient = NativeLlmClient()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun payloadCodecRoundTripsAllWidgetsAndCitations() {
        val original = RichMessagePayload(
            citations = listOf(
                SourceCitation(
                    title = "Kotlin Coroutines Guide",
                    url = "https://kotlinlang.org/docs/coroutines-guide.html",
                    snippet = "Official coroutines guide.",
                ),
            ),
            widgets = listOf(
                RichWidget.ChoiceForm(
                    id = "form-1",
                    title = "行程偏好",
                    subtitle = "帮你定制京都 5 日游",
                    questions = listOf(
                        FormQuestion("q1", "预算档位", false, listOf("经济", "舒适", "豪华")),
                        FormQuestion("q2", "感兴趣主题", true, listOf("古寺", "美食", "温泉")),
                    ),
                    submitLabel = "生成行程",
                ),
                RichWidget.Timeline(
                    id = "tl-1",
                    title = "Android 学习路线",
                    subtitle = "4 周上手 Compose",
                    steps = listOf(
                        TimelineStep("W1", "Kotlin 基础", "协程与 Flow", "7 天"),
                        TimelineStep("W2", "Compose UI", "状态管理与动画", "7 天"),
                    ),
                ),
                RichWidget.ImageGallery(
                    id = "img-1",
                    title = "京都红叶实拍",
                    images = listOf(
                        GalleryImageItem(
                            imageUrl = "https://images.example.com/kyoto.jpg",
                            caption = "清水寺秋景",
                            sourceDomain = "kyoto.travel",
                            sourcePageUrl = "https://kyoto.travel/autumn",
                        ),
                    ),
                ),
                RichWidget.Comparison(
                    id = "cmp-1",
                    title = "数据库选型",
                    items = listOf(
                        ComparisonItem(
                            name = "Room + FTS5",
                            badge = "推荐",
                            highlights = listOf("零服务端", "毫秒检索"),
                            pros = "纯本地隐私安全",
                            cons = "不支持跨设备自动同步",
                        ),
                    ),
                ),
                RichWidget.LinkCards(
                    id = "links-1",
                    title = "延伸阅读",
                    links = listOf(
                        SourceCitation(
                            title = "Android Developers",
                            url = "https://developer.android.com/compose",
                            snippet = "Jetpack Compose docs",
                        ),
                    ),
                ),
            ),
        )

        val encoded = RichMessagePayloadCodec.encode(original)
        assertTrue(encoded.isNotBlank())
        val decoded = RichMessagePayloadCodec.decode(encoded)

        assertEquals(1, decoded.citations.size)
        assertEquals("kotlinlang.org", decoded.citations[0].domain)
        assertEquals(5, decoded.widgets.size)

        val form = decoded.widgets[0] as RichWidget.ChoiceForm
        assertEquals("行程偏好", form.title)
        assertEquals(2, form.questions.size)
        assertTrue(form.questions[1].multiSelect)
        assertEquals("生成行程", form.submitLabel)

        val timeline = decoded.widgets[1] as RichWidget.Timeline
        assertEquals(2, timeline.steps.size)
        assertEquals("W1", timeline.steps[0].badge)

        val gallery = decoded.widgets[2] as RichWidget.ImageGallery
        assertEquals("kyoto.travel", gallery.images[0].sourceDomain)

        val comparison = decoded.widgets[3] as RichWidget.Comparison
        assertEquals("Room + FTS5", comparison.items[0].name)
        assertEquals(listOf("零服务端", "毫秒检索"), comparison.items[0].highlights)

        val links = decoded.widgets[4] as RichWidget.LinkCards
        assertEquals("developer.android.com", links.links[0].domain)
    }

    @Test
    fun parseWidgetFromToolArgsHandlesShorthandAndFiltersUnsafeImages() {
        val shorthandForm = RichMessagePayloadCodec.parseWidgetFromToolArgs(
            """{"widget_type":"choice_form","title":"选择语言","options":["Kotlin","Swift","Rust"]}""",
        ) as? RichWidget.ChoiceForm
        assertNotNull(shorthandForm)
        assertEquals(1, shorthandForm!!.questions.size)
        assertEquals(3, shorthandForm.questions[0].options.size)

        val filteredGallery = RichMessagePayloadCodec.parseWidgetFromToolArgs(
            """
            {
              "widget_type": "image_gallery",
              "title": "配图",
              "images": [
                {"url": "https://cdn.site.org/icon.svg", "caption": "blocked svg"},
                {"url": "javascript:alert(1)", "caption": "blocked js"},
                {"url": "https://cdn.site.org/photo.jpg", "source_url": "https://www.site.org/post/1", "caption": "valid"}
              ]
            }
            """.trimIndent(),
        ) as? RichWidget.ImageGallery
        assertNotNull(filteredGallery)
        assertEquals(1, filteredGallery!!.images.size)
        assertEquals("site.org", filteredGallery.images[0].sourceDomain)

        assertNull(RichMessagePayloadCodec.parseWidgetFromToolArgs("not-json"))
        assertNull(RichMessagePayloadCodec.parseWidgetFromToolArgs("""{"widget_type":"unknown","title":"x"}"""))
    }

    @Test
    fun domainExtractionAndSafeImageUrlValidationWork() {
        assertEquals("openai.com", NativeWebSearchEngine.extractDomain("https://www.openai.com/blog/test"))
        assertEquals("m.zhihu.com", NativeWebSearchEngine.extractDomain("https://m.zhihu.com/question/1"))
        assertTrue(NativeWebSearchEngine.isSafeImageUrl("https://images.unsplash.com/photo-123.jpg"))
        assertFalse(NativeWebSearchEngine.isSafeImageUrl("https://example.com/logo.svg"))
        assertFalse(NativeWebSearchEngine.isSafeImageUrl("https://example.com/pixel-1x1.png"))
        assertFalse(NativeWebSearchEngine.isSafeImageUrl("file:///etc/passwd"))
        assertFalse(NativeWebSearchEngine.isSafeImageUrl(""))
    }

    @Test
    fun tavilySearchAndWebPageFetchParseCorrectly() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "results": [
                    {
                      "title": "Aether Release Notes",
                      "url": "https://www.example.com/aether",
                      "content": "Pure native Android assistant."
                    }
                  ],
                  "images": [
                    "https://cdn.example.com/hero.png",
                    {"url": "https://cdn.example.com/diagram.webp", "description": "Architecture"},
                    "https://cdn.example.com/skip.svg"
                  ]
                }
                """.trimIndent(),
            ),
        )

        val response = searchEngine.searchTavily(
            query = "Aether Android",
            settings = WebSearchSettings(provider = WebSearchProvider.Tavily, apiKey = "tvly-test"),
            maxResults = 5,
            includeImages = true,
            endpointUrl = server.url("/search").toString(),
        )
        assertNull(response.error)
        assertEquals(1, response.results.size)
        assertEquals("example.com", response.results[0].domain)
        assertEquals(2, response.images.size)
        assertEquals("Architecture", response.images[1].title)

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                <html>
                  <head><title>Sample Guide</title></head>
                  <body>
                    <nav>Ignore Nav</nav>
                    <article>
                      <h1>Heading One</h1>
                      <p>Hello from clean article content with enough characters to be selected as the main body element in Jsoup parsing tests.</p>
                      <p>Second paragraph of the technical guide explaining how Markdown extraction strips scripts and navigation bars cleanly.</p>
                    </article>
                    <script>alert("bad")</script>
                  </body>
                </html>
                """.trimIndent(),
            ),
        )
        val fetched = searchEngine.fetchWebPageMarkdown(server.url("/guide").toString()).getOrThrow()
        assertEquals("Sample Guide", fetched.first)
        assertTrue(fetched.second.contains("Heading One"))
        assertFalse(fetched.second.contains("Ignore Nav"))
        assertFalse(fetched.second.contains("alert"))
    }

    @Test
    fun builtInToolsAndMultiHopToolCallsSerializeAcrossProviders() = runTest {
        val tools = NativeBuiltInTools.buildTools(
            webSearchEnabled = true,
            richWidgetsEnabled = true,
            documentToolsEnabled = true,
            browserToolsEnabled = true,
        )
        assertEquals(11, tools.size)
        val widgetOnly = NativeBuiltInTools.buildTools(
            webSearchEnabled = false,
            richWidgetsEnabled = true,
            documentToolsEnabled = false,
            browserToolsEnabled = false,
        )
        assertEquals(listOf(NativeBuiltInTools.TOOL_RENDER_WIDGET), widgetOnly.map { it.name })

        val toolCall = NativeToolCall(
            id = "call_search_1",
            name = NativeBuiltInTools.TOOL_SEARCH_WEB,
            argumentsJson = """{"query":"Kyoto weather"}""",
        )
        val multiHopMessages = listOf(
            LlmMessage("user", listOf(LlmTextPart("京都今天天气怎么样？"))),
            LlmMessage(
                role = "assistant",
                contentParts = emptyList(),
                providerPayload = NativeBuiltInTools.toOpenAiAssistantToolCallsJson(listOf(toolCall)),
            ),
            LlmMessage(
                role = "tool",
                contentParts = listOf(LlmTextPart("""{"results":[{"title":"Kyoto 22C"}]}""")),
                toolCallId = "call_search_1",
                toolName = NativeBuiltInTools.TOOL_SEARCH_WEB,
            ),
        )

        // 1. OpenAI format
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """data: {"choices":[{"delta":{"content":"京都今日晴 22°C。"}}]}""" + "\n\ndata: [DONE]\n\n",
            ),
        )
        llmClient.complete(
            NativeLlmRequest(
                settings = AppSettings(
                    piProviderId = "openai",
                    apiKey = "sk-test",
                    baseUrl = server.url("/v1").toString(),
                    modelId = "gpt-5.4",
                ),
                systemPrompt = "Be helpful.",
                messages = multiHopMessages,
                tools = tools,
                stream = true,
            ),
        )
        val openAiBody = JSONObject(server.takeRequest().body.readUtf8())
        val openAiMsgs = openAiBody.getJSONArray("messages")
        assertEquals("assistant", openAiMsgs.getJSONObject(2).getString("role"))
        assertEquals("call_search_1", openAiMsgs.getJSONObject(2).getJSONArray("tool_calls").getJSONObject(0).getString("id"))
        assertEquals("tool", openAiMsgs.getJSONObject(3).getString("role"))
        assertEquals("call_search_1", openAiMsgs.getJSONObject(3).getString("tool_call_id"))

        // 2. Anthropic format
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                "event: content_block_delta\n" +
                    """data: {"type":"content_block_delta","index":0,"delta":{"type":"text_delta","text":"晴 22°C"}}""" + "\n\n",
            ),
        )
        llmClient.complete(
            NativeLlmRequest(
                settings = AppSettings(
                    piProviderId = "anthropic",
                    apiKey = "sk-ant",
                    baseUrl = server.url("").toString().trimEnd('/'),
                    modelId = "claude-sonnet-4-5",
                ),
                systemPrompt = "Be helpful.",
                messages = multiHopMessages,
                tools = tools,
                stream = true,
            ),
        )
        val antBody = JSONObject(server.takeRequest().body.readUtf8())
        val antMsgs = antBody.getJSONArray("messages")
        val antAssistantBlocks = antMsgs.getJSONObject(1).getJSONArray("content")
        assertEquals("tool_use", antAssistantBlocks.getJSONObject(0).getString("type"))
        assertEquals("search_web", antAssistantBlocks.getJSONObject(0).getString("name"))
        val antToolResultBlocks = antMsgs.getJSONObject(2).getJSONArray("content")
        assertEquals("tool_result", antToolResultBlocks.getJSONObject(0).getString("type"))
        assertEquals("call_search_1", antToolResultBlocks.getJSONObject(0).getString("tool_use_id"))

        // 3. Gemini format
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """data: {"candidates":[{"content":{"parts":[{"text":"晴 22°C"}]},"finishReason":"STOP"}]}""" + "\n\n",
            ),
        )
        llmClient.complete(
            NativeLlmRequest(
                settings = AppSettings(
                    piProviderId = "google",
                    apiKey = "AIza-test",
                    baseUrl = server.url("/v1beta").toString().trimEnd('/'),
                    modelId = "gemini-2.5-flash",
                ),
                systemPrompt = "Be helpful.",
                messages = multiHopMessages,
                tools = tools,
                stream = true,
            ),
        )
        val gemBody = JSONObject(server.takeRequest().body.readUtf8())
        val gemContents = gemBody.getJSONArray("contents")
        val modelCallPart = gemContents.getJSONObject(1).getJSONArray("parts").getJSONObject(0)
        assertTrue(modelCallPart.has("functionCall"))
        assertEquals("search_web", modelCallPart.getJSONObject("functionCall").getString("name"))
        val fnRespPart = gemContents.getJSONObject(2).getJSONArray("parts").getJSONObject(0)
        assertTrue(fnRespPart.has("functionResponse"))
        assertEquals("search_web", fnRespPart.getJSONObject("functionResponse").getString("name"))
    }
}
