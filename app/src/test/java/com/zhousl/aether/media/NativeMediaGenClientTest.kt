package com.zhousl.aether.media

import com.zhousl.aether.data.AppSettings
import com.zhousl.aether.data.LlmProviderConfig
import com.zhousl.aether.llm.NativeBuiltInTools
import com.zhousl.aether.ui.RichMessagePayload
import com.zhousl.aether.ui.RichMessagePayloadCodec
import com.zhousl.aether.ui.RichWidget
import com.zhousl.aether.ui.resolveBrandProviderIdForModel
import java.io.File
import java.nio.file.Files
import java.util.Base64
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NativeMediaGenClientTest {
    private lateinit var server: MockWebServer
    private lateinit var tempDir: File
    private lateinit var client: NativeMediaGenClient

    // 1x1 transparent PNG bytes
    private val samplePngBytes = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
    )
    private val samplePngBase64: String
        get() = Base64.getEncoder().encodeToString(samplePngBytes)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tempDir = Files.createTempDirectory("aether_media_test").toFile()
        client = NativeMediaGenClient(outputDir = tempDir)
    }

    @After
    fun tearDown() {
        server.shutdown()
        tempDir.deleteRecursively()
    }

    @Test
    fun resolveConfigsReusesChatProviderCredentialsWhenEnabled() {
        val chatProvider = LlmProviderConfig(
            id = "p-openai",
            providerId = "openai",
            name = "OpenAI",
            piProviderId = "openai",
            apiKey = "sk-chat-key",
            baseUrl = "https://api.openai.com/v1",
            modelId = "gpt-5.4",
            isEnabled = true,
        )
        val settings = MediaGenerationSettings(
            imageEnabled = true,
            imageReuseChatProvider = true,
            imageProviderId = "openai",
            imageApiKey = "",
            imageModelId = "gpt-image-1",
            videoEnabled = true,
            videoReuseChatProvider = false,
            videoApiKey = "",
        )
        val resolvedImg = settings.resolveImageConfig(AppSettings(), listOf(chatProvider))
        assertNotNull(resolvedImg)
        assertEquals("sk-chat-key", resolvedImg!!.apiKey)
        assertEquals("gpt-image-1", resolvedImg.modelId)

        // Video does not reuse chat key and has empty key -> null
        assertNull(settings.resolveVideoConfig(AppSettings(), listOf(chatProvider)))
    }

    @Test
    fun openAiImageGenerationAndEditPersistLocalFiles() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[{"b64_json":"$samplePngBase64","revised_prompt":"A sleek cyberpunk cat"}]}""",
            ),
        )
        val config = ResolvedImageGenConfig(
            providerId = "openai",
            protocol = ImageGenProtocol.OpenAiImages,
            baseUrl = server.url("/v1").toString(),
            apiKey = "sk-img",
            modelId = "gpt-image-1",
            defaultSize = "1024x1024",
            defaultQuality = "standard",
        )
        val generated = client.generateImage(config, "cyberpunk cat").getOrThrow()
        assertEquals(GeneratedMediaKind.Image, generated.mediaKind)
        assertEquals("A sleek cyberpunk cat", generated.revisedPrompt)
        assertTrue(File(generated.localPath).isFile)
        val genReq = server.takeRequest()
        assertEquals("/v1/images/generations", genReq.path)
        assertEquals("Bearer sk-img", genReq.getHeader("Authorization"))

        // Iterative edit sends multipart to /v1/images/edits
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"data":[{"b64_json":"$samplePngBase64"}]}""",
            ),
        )
        val edited = client.generateImage(
            config = config,
            prompt = "change background to snowy mountains",
            referenceImageFile = File(generated.localPath),
        ).getOrThrow()
        assertTrue(File(edited.localPath).isFile)
        val editReq = server.takeRequest()
        assertEquals("/v1/images/edits", editReq.path)
        assertTrue(editReq.getHeader("Content-Type").orEmpty().startsWith("multipart/form-data"))
    }

    @Test
    fun geminiAndChatMultimodalImageProtocolsWork() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "candidates": [{
                    "content": {
                      "parts": [
                        {"text": "Here is your painting."},
                        {"inlineData": {"mimeType": "image/png", "data": "$samplePngBase64"}}
                      ]
                    }
                  }]
                }
                """.trimIndent(),
            ),
        )
        val gemConfig = ResolvedImageGenConfig(
            providerId = "google",
            protocol = ImageGenProtocol.GeminiImagen,
            baseUrl = server.url("/v1beta").toString().trimEnd('/'),
            apiKey = "AIza-img",
            modelId = "gemini-2.5-flash-image-preview",
            defaultSize = "1024x1024",
            defaultQuality = "standard",
        )
        val gemResult = client.generateImage(gemConfig, "watercolor landscape").getOrThrow()
        assertTrue(File(gemResult.localPath).isFile)
        assertEquals("Here is your painting.", gemResult.revisedPrompt)
        val gemReq = server.takeRequest()
        assertEquals("AIza-img", gemReq.getHeader("x-goog-api-key"))
        assertEquals("/v1beta/models/gemini-2.5-flash-image-preview:generateContent", gemReq.path)

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"choices":[{"message":{"content":"data:image/png;base64,$samplePngBase64"}}]}""",
            ),
        )
        val chatConfig = ResolvedImageGenConfig(
            providerId = "openrouter",
            protocol = ImageGenProtocol.OpenAiChatImage,
            baseUrl = server.url("/v1").toString(),
            apiKey = "sk-or",
            modelId = "google/gemini-2.5-flash-image-preview",
            defaultSize = "1024x1024",
            defaultQuality = "standard",
        )
        val chatResult = client.generateImage(chatConfig, "minimalist poster").getOrThrow()
        assertTrue(File(chatResult.localPath).isFile)
    }

    @Test
    fun asyncVideoGenerationPollsAndDownloadsMp4() = runTest {
        val downloadUrl = server.url("/cdn/result.mp4").toString()
        // 1. POST /v1/videos -> task id
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"vid_123","status":"queued"}"""))
        // 2. GET /v1/videos/vid_123 -> processing 60%
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"vid_123","status":"processing","progress":60}"""))
        // 3. GET /v1/videos/vid_123 -> completed with video_url
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"id":"vid_123","status":"completed","video_url":"$downloadUrl"}"""))
        // 4. GET /cdn/result.mp4 -> fake mp4 bytes
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "video/mp4")
                .setBody(Buffer().write("FAKE_MP4_DATA".toByteArray())),
        )

        val progressEvents = mutableListOf<String>()
        val config = ResolvedVideoGenConfig(
            providerId = "openai",
            protocol = VideoGenProtocol.OpenAiVideos,
            baseUrl = server.url("/v1").toString(),
            apiKey = "sk-vid",
            modelId = "sora-2",
            defaultAspectRatio = "16:9",
            defaultDurationSec = 5,
        )
        val result = client.generateVideo(
            config = config,
            prompt = "drone shot over Tokyo at twilight",
            pollIntervalMillis = 10L,
            maxPollAttempts = 5,
            onProgress = { progressEvents += it },
        ).getOrThrow()

        assertEquals(GeneratedMediaKind.Video, result.mediaKind)
        assertEquals("16:9", result.aspectRatio)
        assertTrue(File(result.localPath).isFile)
        assertTrue(progressEvents.any { it.contains("60%") })
    }

    @Test
    fun generatedMediaWidgetCodecToolsAndBrandIconsWork() {
        val tools = NativeBuiltInTools.buildTools(
            webSearchEnabled = false,
            richWidgetsEnabled = false,
            imageGenEnabled = true,
            videoGenEnabled = true,
            documentToolsEnabled = false,
            browserToolsEnabled = false,
        )
        assertEquals(
            listOf(NativeBuiltInTools.TOOL_GENERATE_IMAGE, NativeBuiltInTools.TOOL_GENERATE_VIDEO),
            tools.map { it.name },
        )

        val encoded = RichMessagePayloadCodec.encode(
            RichMessagePayload(
                widgets = listOf(
                    RichWidget.GeneratedMedia(
                        id = "gm-1",
                        title = "AI 生成图片",
                        mediaKind = "image",
                        localPath = "/tmp/cat.png",
                        prompt = "a cute cat",
                        modelId = "gpt-image-1",
                        aspectRatio = "16:9",
                    ),
                ),
            ),
        )
        val decoded = RichMessagePayloadCodec.decode(encoded)
        assertEquals(1, decoded.widgets.size)
        val media = decoded.widgets[0] as RichWidget.GeneratedMedia
        assertEquals("gpt-image-1", media.modelId)
        assertEquals("16:9", media.aspectRatio)

        assertEquals("zai", resolveBrandProviderIdForModel("cogview-4"))
        assertEquals("zai", resolveBrandProviderIdForModel("cogvideox-3"))
        assertEquals("minimax", resolveBrandProviderIdForModel("MiniMax-Hailuo-02"))
        assertEquals("openai", resolveBrandProviderIdForModel("sora-2"))
    }
}
