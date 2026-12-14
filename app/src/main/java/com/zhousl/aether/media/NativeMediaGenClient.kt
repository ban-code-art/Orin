package com.zhousl.aether.media

import java.io.File
import java.util.Base64
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

private val MediaJsonType = "application/json; charset=utf-8".toMediaType()
private val DataUriImageRegex = Regex("""data:(image/[a-zA-Z0-9.+-]+);base64,([A-Za-z0-9+/=\s]+)""")
private val MarkdownRemoteImageRegex = Regex("""!\[[^\]]*]\((https?://[^)\s]+)\)""")

enum class GeneratedMediaKind(val id: String) {
    Image("image"),
    Video("video"),
    ;

    companion object {
        fun fromId(id: String?): GeneratedMediaKind =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: Image
    }
}

data class GeneratedMediaResult(
    val mediaKind: GeneratedMediaKind,
    val localPath: String,
    val remoteUrl: String = "",
    val mimeType: String,
    val prompt: String,
    val revisedPrompt: String = "",
    val modelId: String,
    val aspectRatio: String = "1:1",
)

class NativeMediaGenClient(
    private val outputDir: File,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    suspend fun generateImage(
        config: ResolvedImageGenConfig,
        prompt: String,
        size: String = config.defaultSize,
        quality: String = config.defaultQuality,
        referenceImageFile: File? = null,
    ): Result<GeneratedMediaResult> = withContext(Dispatchers.IO) {
        runCatching {
            outputDir.mkdirs()
            val cleanPrompt = prompt.trim()
            require(cleanPrompt.isNotBlank()) { "Image prompt cannot be empty." }
            when (config.protocol) {
                ImageGenProtocol.OpenAiImages -> {
                    if (referenceImageFile != null && referenceImageFile.isFile) {
                        callOpenAiImageEdit(config, cleanPrompt, size, referenceImageFile)
                    } else {
                        callOpenAiImageGeneration(config, cleanPrompt, size, quality)
                    }
                }
                ImageGenProtocol.GeminiImagen -> {
                    callGeminiNativeImage(config, cleanPrompt, referenceImageFile)
                }
                ImageGenProtocol.OpenAiChatImage -> {
                    callOpenAiChatImage(config, cleanPrompt, referenceImageFile)
                }
            }
        }
    }

    suspend fun generateVideo(
        config: ResolvedVideoGenConfig,
        prompt: String,
        aspectRatio: String = config.defaultAspectRatio,
        durationSec: Int = config.defaultDurationSec,
        referenceImageFile: File? = null,
        pollIntervalMillis: Long = 3_000L,
        maxPollAttempts: Int = 80,
        onProgress: (String) -> Unit = {},
    ): Result<GeneratedMediaResult> = withContext(Dispatchers.IO) {
        runCatching {
            outputDir.mkdirs()
            val cleanPrompt = prompt.trim()
            require(cleanPrompt.isNotBlank()) { "Video prompt cannot be empty." }

            val baseEndpoint = resolveVideoEndpointUrl(config.baseUrl, config.protocol)
            val payload = JSONObject()
                .put("model", config.modelId)
                .put("prompt", cleanPrompt)
                .put("aspect_ratio", aspectRatio)
                .put("duration", durationSec.coerceIn(3, 20))
            if (config.protocol == VideoGenProtocol.OpenAiVideos) {
                payload.put("seconds", durationSec.coerceIn(4, 20).toString())
                payload.put("size", aspectRatioToVideoSize(aspectRatio))
            }
            if (referenceImageFile != null && referenceImageFile.isFile) {
                val b64 = encodeReferenceImageBase64(referenceImageFile)
                if (b64 != null) {
                    payload.put("image_url", "data:${guessImageMime(referenceImageFile.name)};base64,$b64")
                }
            }

            onProgress("正在提交视频生成任务…")
            val createReq = Request.Builder()
                .url(baseEndpoint)
                .header("Authorization", "Bearer ${config.apiKey}")
                .post(payload.toString().toRequestBody(MediaJsonType))
                .build()

            val createJson = httpClient.newCall(createReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("视频接口请求失败 (HTTP ${resp.code}): ${extractErrorDetail(raw)}")
                }
                JSONObject(raw)
            }

            // Some compatible gateways return the final video URL synchronously.
            val immediateUrl = extractVideoUrlFromJson(createJson)
            if (immediateUrl != null) {
                return@runCatching persistVideoResult(
                    remoteUrl = immediateUrl,
                    apiKey = config.apiKey,
                    prompt = cleanPrompt,
                    modelId = config.modelId,
                    aspectRatio = aspectRatio,
                    onProgress = onProgress,
                )
            }

            val taskId = createJson.optString("id")
                .ifBlank { createJson.optString("task_id") }
                .ifBlank { createJson.optJSONObject("data")?.optString("id").orEmpty() }
                .ifBlank { createJson.optJSONObject("data")?.optString("task_id").orEmpty() }
            if (taskId.isBlank()) {
                error("视频接口未返回任务 ID 或视频地址。")
            }

            val pollUrl = "${baseEndpoint.trimEnd('/')}/$taskId"
            var finalVideoUrl: String? = null
            var lastStatus = "queued"

            for (attempt in 1..maxPollAttempts) {
                delay(pollIntervalMillis)
                val pollReq = Request.Builder()
                    .url(pollUrl)
                    .header("Authorization", "Bearer ${config.apiKey}")
                    .get()
                    .build()
                val pollJson = httpClient.newCall(pollReq).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("查询视频进度失败 (HTTP ${resp.code}): ${extractErrorDetail(raw)}")
                    }
                    JSONObject(raw)
                }

                val status = (
                    pollJson.optString("status")
                        .ifBlank { pollJson.optString("state") }
                        .ifBlank { pollJson.optJSONObject("data")?.optString("status").orEmpty() }
                    ).trim().lowercase()
                lastStatus = status.ifBlank { lastStatus }
                val progress = pollJson.optInt("progress", -1)

                val statusLabel = when {
                    progress in 1..99 -> "正在渲染视频 ($progress%)…"
                    status.contains("queue") || status.contains("pend") -> "视频任务排队中…"
                    else -> "正在渲染视频…"
                }
                onProgress(statusLabel)

                val candidateUrl = extractVideoUrlFromJson(pollJson)
                if (candidateUrl != null) {
                    finalVideoUrl = candidateUrl
                    break
                }

                if (status in setOf("completed", "succeeded", "success", "done")) {
                    // OpenAI Videos API serves bytes at GET /videos/{id}/content when no URL field is present.
                    finalVideoUrl = "${pollUrl.trimEnd('/')}/content"
                    break
                }
                if (status in setOf("failed", "error", "cancelled", "canceled")) {
                    val failReason = pollJson.optJSONObject("error")?.optString("message")
                        ?: pollJson.optString("error")
                        ?: pollJson.optString("message")
                    error("视频生成失败: ${failReason.ifBlank { status }}")
                }
            }

            val resolvedUrl = finalVideoUrl ?: error("视频生成超时（最后状态：$lastStatus）。")
            persistVideoResult(
                remoteUrl = resolvedUrl,
                apiKey = config.apiKey,
                prompt = cleanPrompt,
                modelId = config.modelId,
                aspectRatio = aspectRatio,
                onProgress = onProgress,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Image Generation Implementations
    // -------------------------------------------------------------------------

    private fun callOpenAiImageGeneration(
        config: ResolvedImageGenConfig,
        prompt: String,
        size: String,
        quality: String,
    ): GeneratedMediaResult {
        val url = resolveOpenAiImageEndpoint(config.baseUrl, isEdit = false)
        val body = JSONObject()
            .put("model", config.modelId)
            .put("prompt", prompt)
            .put("n", 1)
            .put("size", size.ifBlank { config.defaultSize })
        if (!config.modelId.startsWith("gpt-image", ignoreCase = true) && !config.modelId.contains("cogview", ignoreCase = true)) {
            body.put("response_format", "b64_json")
        }
        if (quality.isNotBlank() && quality != "standard") {
            body.put("quality", quality)
        }

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${config.apiKey}")
            .post(body.toString().toRequestBody(MediaJsonType))
            .build()

        return httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("生图请求失败 (HTTP ${resp.code}): ${extractErrorDetail(raw)}")
            }
            parseOpenAiImageResponse(raw, prompt, config.modelId, sizeToAspectRatio(size))
        }
    }

    private fun callOpenAiImageEdit(
        config: ResolvedImageGenConfig,
        prompt: String,
        size: String,
        referenceImageFile: File,
    ): GeneratedMediaResult {
        val url = resolveOpenAiImageEndpoint(config.baseUrl, isEdit = true)
        val mime = guessImageMime(referenceImageFile.name)
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("model", config.modelId)
            .addFormDataPart("prompt", prompt)
            .addFormDataPart("size", size.ifBlank { config.defaultSize })
            .addFormDataPart(
                "image",
                referenceImageFile.name,
                referenceImageFile.asRequestBody(mime.toMediaType()),
            )
            .build()

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${config.apiKey}")
            .post(multipart)
            .build()

        return httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("改图请求失败 (HTTP ${resp.code}): ${extractErrorDetail(raw)}")
            }
            parseOpenAiImageResponse(raw, prompt, config.modelId, sizeToAspectRatio(size))
        }
    }

    private fun parseOpenAiImageResponse(
        rawJson: String,
        prompt: String,
        modelId: String,
        aspectRatio: String,
    ): GeneratedMediaResult {
        val json = JSONObject(rawJson)
        val data = json.optJSONArray("data")
        val first = data?.optJSONObject(0) ?: error("生图接口未返回图片数据。")
        val revised = first.optString("revised_prompt").trim()
        val b64 = first.optString("b64_json").trim()
        val remoteUrl = first.optString("url").trim()

        val savedFile = when {
            b64.isNotBlank() -> {
                val bytes = Base64.getDecoder().decode(b64.replace("\n", "").replace("\r", ""))
                writeMediaBytes(bytes, "png")
            }
            remoteUrl.startsWith("http://") || remoteUrl.startsWith("https://") -> {
                downloadUrlToFile(remoteUrl, fallbackExt = "png")
            }
            else -> error("生图接口返回中缺少 b64_json 或 url。")
        }

        return GeneratedMediaResult(
            mediaKind = GeneratedMediaKind.Image,
            localPath = savedFile.absolutePath,
            remoteUrl = remoteUrl,
            mimeType = guessImageMime(savedFile.name),
            prompt = prompt,
            revisedPrompt = revised,
            modelId = modelId,
            aspectRatio = aspectRatio,
        )
    }

    private fun callGeminiNativeImage(
        config: ResolvedImageGenConfig,
        prompt: String,
        referenceImageFile: File?,
    ): GeneratedMediaResult {
        val cleanBase = config.baseUrl.trimEnd('/')
        val url = "$cleanBase/models/${config.modelId}:generateContent"
        val parts = JSONArray().put(JSONObject().put("text", prompt))
        if (referenceImageFile != null && referenceImageFile.isFile) {
            val b64 = encodeReferenceImageBase64(referenceImageFile)
                ?: error("参考图片过大（超过 8 MB），请换一张较小的图片后重试。")
            parts.put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", guessImageMime(referenceImageFile.name))
                        .put("data", b64),
                ),
            )
        }
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", parts)))
            .put(
                "generationConfig",
                JSONObject().put("responseModalities", JSONArray().put("TEXT").put("IMAGE")),
            )

        val req = Request.Builder()
            .url(url)
            .header("x-goog-api-key", config.apiKey)
            .post(body.toString().toRequestBody(MediaJsonType))
            .build()

        return httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("Gemini 生图失败 (HTTP ${resp.code}): ${extractErrorDetail(raw)}")
            }
            val json = JSONObject(raw)
            val candidates = json.optJSONArray("candidates") ?: error("Gemini 未返回生成结果。")
            var savedFile: File? = null
            var mime = "image/png"
            val textParts = mutableListOf<String>()

            for (c in 0 until candidates.length()) {
                val resParts = candidates.optJSONObject(c)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts") ?: continue
                for (p in 0 until resParts.length()) {
                    val part = resParts.optJSONObject(p) ?: continue
                    val text = part.optString("text").trim()
                    if (text.isNotBlank()) textParts += text
                    val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                    if (inline != null && savedFile == null) {
                        val b64 = inline.optString("data").trim()
                        if (b64.isNotBlank()) {
                            mime = inline.optString("mimeType").ifBlank { inline.optString("mime_type") }.ifBlank { "image/png" }
                            val ext = if (mime.contains("jpeg") || mime.contains("jpg")) "jpg" else if (mime.contains("webp")) "webp" else "png"
                            val bytes = Base64.getDecoder().decode(b64.replace("\n", "").replace("\r", ""))
                            savedFile = writeMediaBytes(bytes, ext)
                        }
                    }
                }
            }
            val file = savedFile ?: error("Gemini 响应中未包含图片数据。")
            GeneratedMediaResult(
                mediaKind = GeneratedMediaKind.Image,
                localPath = file.absolutePath,
                mimeType = mime,
                prompt = prompt,
                revisedPrompt = textParts.joinToString("\n").take(300),
                modelId = config.modelId,
                aspectRatio = sizeToAspectRatio(config.defaultSize),
            )
        }
    }

    private fun callOpenAiChatImage(
        config: ResolvedImageGenConfig,
        prompt: String,
        referenceImageFile: File?,
    ): GeneratedMediaResult {
        val cleanBase = config.baseUrl.trimEnd('/')
        val url = if (cleanBase.endsWith("/chat/completions")) cleanBase else "$cleanBase/chat/completions"
        val userContent: Any = if (referenceImageFile != null && referenceImageFile.isFile) {
            val b64 = encodeReferenceImageBase64(referenceImageFile)
                ?: error("参考图片过大（超过 8 MB），请换一张较小的图片后重试。")
            val mime = guessImageMime(referenceImageFile.name)
            JSONArray()
                .put(JSONObject().put("type", "text").put("text", prompt))
                .put(
                    JSONObject()
                        .put("type", "image_url")
                        .put("image_url", JSONObject().put("url", "data:$mime;base64,$b64")),
                )
        } else {
            prompt
        }
        val body = JSONObject()
            .put("model", config.modelId)
            .put("modalities", JSONArray().put("image").put("text"))
            .put(
                "messages",
                JSONArray().put(JSONObject().put("role", "user").put("content", userContent)),
            )

        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${config.apiKey}")
            .post(body.toString().toRequestBody(MediaJsonType))
            .build()

        return httpClient.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                error("多模态生图失败 (HTTP ${resp.code}): ${extractErrorDetail(raw)}")
            }
            val json = JSONObject(raw)
            val msg = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                ?: error("接口未返回 message 内容。")

            // 1. OpenRouter `message.images` array
            val imagesArr = msg.optJSONArray("images")
            val firstImageUrl = imagesArr?.optJSONObject(0)?.optJSONObject("image_url")?.optString("url").orEmpty()
                .ifBlank { imagesArr?.optJSONObject(0)?.optString("url").orEmpty() }
            val textContent = msg.optString("content").orEmpty()
            val candidate = firstImageUrl.ifBlank { textContent }

            val dataUriMatch = DataUriImageRegex.find(candidate)
            val savedFile: File
            var remoteUrl = ""
            if (dataUriMatch != null) {
                val mime = dataUriMatch.groupValues[1]
                val b64 = dataUriMatch.groupValues[2].replace(Regex("\\s+"), "")
                val ext = if (mime.contains("jpeg") || mime.contains("jpg")) "jpg" else if (mime.contains("webp")) "webp" else "png"
                savedFile = writeMediaBytes(Base64.getDecoder().decode(b64), ext)
            } else {
                val mdUrl = MarkdownRemoteImageRegex.find(candidate)?.groupValues?.get(1)
                    ?: candidate.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: error("多模态接口响应中未提取到图片。")
                remoteUrl = mdUrl
                savedFile = downloadUrlToFile(mdUrl, fallbackExt = "png")
            }

            GeneratedMediaResult(
                mediaKind = GeneratedMediaKind.Image,
                localPath = savedFile.absolutePath,
                remoteUrl = remoteUrl,
                mimeType = guessImageMime(savedFile.name),
                prompt = prompt,
                modelId = config.modelId,
                aspectRatio = sizeToAspectRatio(config.defaultSize),
            )
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private fun persistVideoResult(
        remoteUrl: String,
        apiKey: String,
        prompt: String,
        modelId: String,
        aspectRatio: String,
        onProgress: (String) -> Unit,
    ): GeneratedMediaResult {
        onProgress("正在保存生成的视频…")
        val downloaded = runCatching {
            downloadUrlToFile(
                url = remoteUrl,
                fallbackExt = "mp4",
                authBearer = apiKey.takeIf { remoteUrl.endsWith("/content") },
                maxBytes = 80L * 1024L * 1024L,
            )
        }.getOrNull()

        return GeneratedMediaResult(
            mediaKind = GeneratedMediaKind.Video,
            localPath = downloaded?.absolutePath.orEmpty(),
            remoteUrl = remoteUrl,
            mimeType = "video/mp4",
            prompt = prompt,
            modelId = modelId,
            aspectRatio = aspectRatio,
        )
    }

    private fun downloadUrlToFile(
        url: String,
        fallbackExt: String,
        authBearer: String? = null,
        maxBytes: Long = 25L * 1024L * 1024L,
    ): File {
        val builder = Request.Builder().url(url).get()
        if (!authBearer.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $authBearer")
        }
        httpClient.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) error("下载生成媒体失败 (HTTP ${resp.code})")
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            val ext = when {
                contentType.contains("mp4") -> "mp4"
                contentType.contains("webm") -> "webm"
                contentType.contains("jpeg") || contentType.contains("jpg") -> "jpg"
                contentType.contains("webp") -> "webp"
                contentType.contains("png") -> "png"
                else -> fallbackExt
            }
            val bytes = resp.body?.bytes() ?: error("下载响应体为空")
            if (bytes.size > maxBytes) error("媒体文件过大 (${bytes.size / (1024 * 1024)} MB)")
            return writeMediaBytes(bytes, ext)
        }
    }

    private fun writeMediaBytes(bytes: ByteArray, ext: String): File {
        val file = File(outputDir, "aether_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext")
        file.writeBytes(bytes)
        return file
    }

    companion object {
        fun resolveOpenAiImageEndpoint(baseUrl: String, isEdit: Boolean): String {
            val clean = baseUrl.trim().trimEnd('/')
            val suffix = if (isEdit) "images/edits" else "images/generations"
            return when {
                clean.endsWith("/$suffix") -> clean
                clean.endsWith("/images/generations") && isEdit -> clean.removeSuffix("/images/generations") + "/images/edits"
                clean.endsWith("/v1") || clean.endsWith("/v4") -> "$clean/$suffix"
                else -> "$clean/$suffix"
            }
        }

        fun resolveVideoEndpointUrl(baseUrl: String, protocol: VideoGenProtocol): String {
            val clean = baseUrl.trim().trimEnd('/')
            return when {
                clean.endsWith("/videos") || clean.endsWith("/video/generations") -> clean
                protocol == VideoGenProtocol.OpenAiVideos -> "$clean/videos"
                else -> "$clean/videos"
            }
        }

        fun extractVideoUrlFromJson(json: JSONObject): String? {
            val directKeys = listOf("video_url", "url", "download_url")
            for (k in directKeys) {
                val v = json.optString(k).trim()
                if (v.startsWith("http://") || v.startsWith("https://")) return v
            }
            val videoObj = json.optJSONObject("video")
            if (videoObj != null) {
                val v = videoObj.optString("url").trim()
                if (v.startsWith("http://") || v.startsWith("https://")) return v
            }
            val dataObj = json.optJSONObject("data")
            if (dataObj != null) {
                extractVideoUrlFromJson(dataObj)?.let { return it }
            }
            val outputObj = json.optJSONObject("output")
            if (outputObj != null) {
                extractVideoUrlFromJson(outputObj)?.let { return it }
            }
            val videoResult = json.optJSONArray("video_result") ?: json.optJSONArray("videos") ?: json.optJSONArray("data")
            if (videoResult != null && videoResult.length() > 0) {
                val first = videoResult.opt(0)
                when (first) {
                    is String -> if (first.startsWith("http://") || first.startsWith("https://")) return first
                    is JSONObject -> extractVideoUrlFromJson(first)?.let { return it }
                }
            }
            return null
        }

        private fun extractErrorDetail(raw: String): String {
            return runCatching {
                val obj = JSONObject(raw)
                obj.optJSONObject("error")?.optString("message").orEmpty()
                    .ifBlank { obj.optString("message") }
                    .ifBlank { raw.take(240) }
            }.getOrDefault(raw.take(240))
        }

        private const val MaxReferenceImageBytes = 8L * 1024L * 1024L

        internal fun encodeReferenceImageBase64(file: File): String? {
            if (!file.isFile || file.length() <= 0L || file.length() > MaxReferenceImageBytes) return null
            return Base64.getEncoder().encodeToString(file.readBytes())
        }

        private fun guessImageMime(filename: String): String = when {
            filename.endsWith(".jpg", true) || filename.endsWith(".jpeg", true) -> "image/jpeg"
            filename.endsWith(".webp", true) -> "image/webp"
            else -> "image/png"
        }

        private fun sizeToAspectRatio(size: String): String = when (size.trim().lowercase()) {
            "1536x1024", "1792x1024", "1280x720" -> "16:9"
            "1024x1536", "1024x1792", "720x1280" -> "9:16"
            else -> "1:1"
        }

        private fun aspectRatioToVideoSize(aspectRatio: String): String = when (aspectRatio.trim()) {
            "9:16" -> "720x1280"
            "1:1" -> "720x720"
            else -> "1280x720"
        }
    }
}
