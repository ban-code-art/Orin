package com.zhousl.aether.media

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zhousl.aether.data.AppSettings
import com.zhousl.aether.data.LlmProviderConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mediaGenDataStore by preferencesDataStore(name = "aether_media_gen_prefs")

enum class ImageGenProtocol(
    val id: String,
    val displayName: String,
) {
    OpenAiImages("openai_images", "OpenAI Images 协议"),
    GeminiImagen("gemini_imagen", "Google Gemini 原生生图"),
    OpenAiChatImage("openai_chat_image", "Chat 接口多模态生图"),
    ;

    companion object {
        fun fromId(id: String?): ImageGenProtocol =
            entries.firstOrNull { it.id == id } ?: OpenAiImages
    }
}

enum class VideoGenProtocol(
    val id: String,
    val displayName: String,
) {
    OpenAiVideos("openai_videos", "OpenAI Sora / Videos 协议"),
    AsyncTaskCompatible("async_compatible", "通用异步视频任务 API"),
    ;

    companion object {
        fun fromId(id: String?): VideoGenProtocol =
            entries.firstOrNull { it.id == id } ?: OpenAiVideos
    }
}

data class MediaProviderPreset(
    val id: String,
    val displayName: String,
    val brandProviderId: String,
    val defaultBaseUrl: String,
    val defaultModelId: String,
    val suggestedModels: List<String>,
    val imageProtocol: ImageGenProtocol = ImageGenProtocol.OpenAiImages,
    val videoProtocol: VideoGenProtocol = VideoGenProtocol.OpenAiVideos,
)

object MediaProviderPresets {
    val imagePresets = listOf(
        MediaProviderPreset(
            id = "openai",
            displayName = "OpenAI",
            brandProviderId = "openai",
            defaultBaseUrl = "https://api.openai.com/v1",
            defaultModelId = "gpt-image-1",
            suggestedModels = listOf("gpt-image-1", "dall-e-3"),
            imageProtocol = ImageGenProtocol.OpenAiImages,
        ),
        MediaProviderPreset(
            id = "google",
            displayName = "Google Gemini",
            brandProviderId = "google",
            defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
            defaultModelId = "gemini-2.5-flash-image-preview",
            suggestedModels = listOf("gemini-2.5-flash-image-preview", "gemini-2.0-flash-exp-image-generation"),
            imageProtocol = ImageGenProtocol.GeminiImagen,
        ),
        MediaProviderPreset(
            id = "xai",
            displayName = "xAI Grok",
            brandProviderId = "xai",
            defaultBaseUrl = "https://api.x.ai/v1",
            defaultModelId = "grok-2-image",
            suggestedModels = listOf("grok-2-image"),
            imageProtocol = ImageGenProtocol.OpenAiImages,
        ),
        MediaProviderPreset(
            id = "zai",
            displayName = "智谱 CogView",
            brandProviderId = "zai",
            defaultBaseUrl = "https://open.bigmodel.cn/api/paas/v4",
            defaultModelId = "cogview-4",
            suggestedModels = listOf("cogview-4", "cogview-3-plus"),
            imageProtocol = ImageGenProtocol.OpenAiImages,
        ),
        MediaProviderPreset(
            id = "openai-compatible",
            displayName = "自定义 / 中转站",
            brandProviderId = "openai-compatible",
            defaultBaseUrl = "https://api.openai.com/v1",
            defaultModelId = "flux-1.1-pro",
            suggestedModels = listOf("flux-1.1-pro", "gpt-image-1", "dall-e-3"),
            imageProtocol = ImageGenProtocol.OpenAiImages,
        ),
    )

    val videoPresets = listOf(
        MediaProviderPreset(
            id = "openai",
            displayName = "OpenAI Sora",
            brandProviderId = "openai",
            defaultBaseUrl = "https://api.openai.com/v1",
            defaultModelId = "sora-2",
            suggestedModels = listOf("sora-2", "sora-2-pro"),
            videoProtocol = VideoGenProtocol.OpenAiVideos,
        ),
        MediaProviderPreset(
            id = "minimax",
            displayName = "MiniMax 海螺",
            brandProviderId = "minimax",
            defaultBaseUrl = "https://api.minimax.io/v1",
            defaultModelId = "MiniMax-Hailuo-02",
            suggestedModels = listOf("MiniMax-Hailuo-02", "video-01"),
            videoProtocol = VideoGenProtocol.AsyncTaskCompatible,
        ),
        MediaProviderPreset(
            id = "zai",
            displayName = "智谱清影",
            brandProviderId = "zai",
            defaultBaseUrl = "https://open.bigmodel.cn/api/paas/v4",
            defaultModelId = "cogvideox-3",
            suggestedModels = listOf("cogvideox-3", "cogvideox-2"),
            videoProtocol = VideoGenProtocol.AsyncTaskCompatible,
        ),
        MediaProviderPreset(
            id = "openai-compatible",
            displayName = "自定义视频中转",
            brandProviderId = "openai-compatible",
            defaultBaseUrl = "https://api.openai.com/v1",
            defaultModelId = "sora-2",
            suggestedModels = listOf("sora-2", "veo-3", "kling-v2"),
            videoProtocol = VideoGenProtocol.AsyncTaskCompatible,
        ),
    )
}

data class MediaGenerationSettings(
    val imageEnabled: Boolean = false,
    val imageReuseChatProvider: Boolean = false,
    val imageProviderId: String = "openai",
    val imageProtocol: ImageGenProtocol = ImageGenProtocol.OpenAiImages,
    val imageBaseUrl: String = "https://api.openai.com/v1",
    val imageApiKey: String = "",
    val imageModelId: String = "gpt-image-1",
    val imageDefaultSize: String = "1024x1024",
    val imageDefaultQuality: String = "standard",
    val videoEnabled: Boolean = false,
    val videoReuseChatProvider: Boolean = false,
    val videoProviderId: String = "openai",
    val videoProtocol: VideoGenProtocol = VideoGenProtocol.OpenAiVideos,
    val videoBaseUrl: String = "https://api.openai.com/v1",
    val videoApiKey: String = "",
    val videoModelId: String = "sora-2",
    val videoDefaultAspectRatio: String = "16:9",
    val videoDefaultDurationSec: Int = 5,
)

data class ResolvedImageGenConfig(
    val providerId: String,
    val protocol: ImageGenProtocol,
    val baseUrl: String,
    val apiKey: String,
    val modelId: String,
    val defaultSize: String,
    val defaultQuality: String,
) {
    val isReady: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && modelId.isNotBlank()
}

data class ResolvedVideoGenConfig(
    val providerId: String,
    val protocol: VideoGenProtocol,
    val baseUrl: String,
    val apiKey: String,
    val modelId: String,
    val defaultAspectRatio: String,
    val defaultDurationSec: Int,
) {
    val isReady: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && modelId.isNotBlank()
}

fun MediaGenerationSettings.resolveImageConfig(
    chatSettings: AppSettings,
    providerConfigs: List<LlmProviderConfig>,
): ResolvedImageGenConfig? {
    if (!imageEnabled) return null
    val matchedChatProvider = if (imageReuseChatProvider) {
        providerConfigs.firstOrNull {
            it.isEnabled &&
                (it.piProviderId == imageProviderId || it.providerId == imageProviderId) &&
                it.apiKey.isNotBlank()
        } ?: providerConfigs.firstOrNull { it.isEnabled && it.apiKey.isNotBlank() }
    } else {
        null
    }
    val resolvedKey = when {
        imageApiKey.isNotBlank() -> imageApiKey.trim()
        imageReuseChatProvider && matchedChatProvider != null -> matchedChatProvider.apiKey.trim()
        imageReuseChatProvider -> chatSettings.apiKey.trim()
        else -> ""
    }
    val resolvedBaseUrl = when {
        imageReuseChatProvider && imageBaseUrl.isBlank() && matchedChatProvider != null -> matchedChatProvider.baseUrl.trim()
        imageReuseChatProvider && imageBaseUrl.isBlank() -> chatSettings.baseUrl.trim()
        else -> imageBaseUrl.trim()
    }
    val config = ResolvedImageGenConfig(
        providerId = imageProviderId,
        protocol = imageProtocol,
        baseUrl = resolvedBaseUrl,
        apiKey = resolvedKey,
        modelId = imageModelId.trim().ifBlank { "gpt-image-1" },
        defaultSize = imageDefaultSize.ifBlank { "1024x1024" },
        defaultQuality = imageDefaultQuality.ifBlank { "standard" },
    )
    return config.takeIf { it.isReady }
}

fun MediaGenerationSettings.resolveVideoConfig(
    chatSettings: AppSettings,
    providerConfigs: List<LlmProviderConfig>,
): ResolvedVideoGenConfig? {
    if (!videoEnabled) return null
    val matchedChatProvider = if (videoReuseChatProvider) {
        providerConfigs.firstOrNull {
            it.isEnabled &&
                (it.piProviderId == videoProviderId || it.providerId == videoProviderId) &&
                it.apiKey.isNotBlank()
        } ?: providerConfigs.firstOrNull { it.isEnabled && it.apiKey.isNotBlank() }
    } else {
        null
    }
    val resolvedKey = when {
        videoApiKey.isNotBlank() -> videoApiKey.trim()
        videoReuseChatProvider && matchedChatProvider != null -> matchedChatProvider.apiKey.trim()
        videoReuseChatProvider -> chatSettings.apiKey.trim()
        else -> ""
    }
    val resolvedBaseUrl = when {
        videoReuseChatProvider && videoBaseUrl.isBlank() && matchedChatProvider != null -> matchedChatProvider.baseUrl.trim()
        videoReuseChatProvider && videoBaseUrl.isBlank() -> chatSettings.baseUrl.trim()
        else -> videoBaseUrl.trim()
    }
    val config = ResolvedVideoGenConfig(
        providerId = videoProviderId,
        protocol = videoProtocol,
        baseUrl = resolvedBaseUrl,
        apiKey = resolvedKey,
        modelId = videoModelId.trim().ifBlank { "sora-2" },
        defaultAspectRatio = videoDefaultAspectRatio.ifBlank { "16:9" },
        defaultDurationSec = videoDefaultDurationSec.coerceIn(3, 20),
    )
    return config.takeIf { it.isReady }
}

class MediaGenerationPreferencesRepository(
    private val context: Context,
) {
    private object Keys {
        val imageEnabled = booleanPreferencesKey("image_enabled")
        val imageReuseChat = booleanPreferencesKey("image_reuse_chat")
        val imageProviderId = stringPreferencesKey("image_provider_id")
        val imageProtocol = stringPreferencesKey("image_protocol")
        val imageBaseUrl = stringPreferencesKey("image_base_url")
        val imageApiKey = stringPreferencesKey("image_api_key")
        val imageModelId = stringPreferencesKey("image_model_id")
        val imageDefaultSize = stringPreferencesKey("image_default_size")
        val imageDefaultQuality = stringPreferencesKey("image_default_quality")

        val videoEnabled = booleanPreferencesKey("video_enabled")
        val videoReuseChat = booleanPreferencesKey("video_reuse_chat")
        val videoProviderId = stringPreferencesKey("video_provider_id")
        val videoProtocol = stringPreferencesKey("video_protocol")
        val videoBaseUrl = stringPreferencesKey("video_base_url")
        val videoApiKey = stringPreferencesKey("video_api_key")
        val videoModelId = stringPreferencesKey("video_model_id")
        val videoDefaultAspectRatio = stringPreferencesKey("video_default_aspect_ratio")
        val videoDefaultDuration = intPreferencesKey("video_default_duration")
    }

    val settings: Flow<MediaGenerationSettings> = context.mediaGenDataStore.data.map(::fromPrefs)

    suspend fun update(transform: (MediaGenerationSettings) -> MediaGenerationSettings) {
        context.mediaGenDataStore.edit { prefs ->
            val next = transform(fromPrefs(prefs))
            prefs[Keys.imageEnabled] = next.imageEnabled
            prefs[Keys.imageReuseChat] = next.imageReuseChatProvider
            prefs[Keys.imageProviderId] = next.imageProviderId
            prefs[Keys.imageProtocol] = next.imageProtocol.id
            prefs[Keys.imageBaseUrl] = next.imageBaseUrl
            prefs[Keys.imageApiKey] = next.imageApiKey
            prefs[Keys.imageModelId] = next.imageModelId
            prefs[Keys.imageDefaultSize] = next.imageDefaultSize
            prefs[Keys.imageDefaultQuality] = next.imageDefaultQuality

            prefs[Keys.videoEnabled] = next.videoEnabled
            prefs[Keys.videoReuseChat] = next.videoReuseChatProvider
            prefs[Keys.videoProviderId] = next.videoProviderId
            prefs[Keys.videoProtocol] = next.videoProtocol.id
            prefs[Keys.videoBaseUrl] = next.videoBaseUrl
            prefs[Keys.videoApiKey] = next.videoApiKey
            prefs[Keys.videoModelId] = next.videoModelId
            prefs[Keys.videoDefaultAspectRatio] = next.videoDefaultAspectRatio
            prefs[Keys.videoDefaultDuration] = next.videoDefaultDurationSec
        }
    }

    private fun fromPrefs(prefs: Preferences): MediaGenerationSettings = MediaGenerationSettings(
        imageEnabled = prefs[Keys.imageEnabled] ?: false,
        imageReuseChatProvider = prefs[Keys.imageReuseChat] ?: false,
        imageProviderId = prefs[Keys.imageProviderId] ?: "openai",
        imageProtocol = ImageGenProtocol.fromId(prefs[Keys.imageProtocol]),
        imageBaseUrl = prefs[Keys.imageBaseUrl] ?: "https://api.openai.com/v1",
        imageApiKey = prefs[Keys.imageApiKey] ?: "",
        imageModelId = prefs[Keys.imageModelId] ?: "gpt-image-1",
        imageDefaultSize = prefs[Keys.imageDefaultSize] ?: "1024x1024",
        imageDefaultQuality = prefs[Keys.imageDefaultQuality] ?: "standard",
        videoEnabled = prefs[Keys.videoEnabled] ?: false,
        videoReuseChatProvider = prefs[Keys.videoReuseChat] ?: false,
        videoProviderId = prefs[Keys.videoProviderId] ?: "openai",
        videoProtocol = VideoGenProtocol.fromId(prefs[Keys.videoProtocol]),
        videoBaseUrl = prefs[Keys.videoBaseUrl] ?: "https://api.openai.com/v1",
        videoApiKey = prefs[Keys.videoApiKey] ?: "",
        videoModelId = prefs[Keys.videoModelId] ?: "sora-2",
        videoDefaultAspectRatio = prefs[Keys.videoDefaultAspectRatio] ?: "16:9",
        videoDefaultDurationSec = prefs[Keys.videoDefaultDuration] ?: 5,
    )
}
