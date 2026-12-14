package com.zhousl.aether.web

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class WebSearchProvider(
    val storageValue: String,
    val labelZh: String,
    val requiresApiKey: Boolean,
    val subtitleZh: String,
) {
    Tavily(
        storageValue = "tavily",
        labelZh = "Tavily（推荐：需填 API Key）",
        requiresApiKey = true,
        subtitleZh = "专为 AI 优化，支持精准网页搜索、正文摘要与搜图",
    ),
    Brave(
        storageValue = "brave",
        labelZh = "Brave Search（需填 API Key）",
        requiresApiKey = true,
        subtitleZh = "独立搜索引擎，支持网页与图片搜索",
    ),
    Serper(
        storageValue = "serper",
        labelZh = "Serper（Google 搜索，需填 API Key）",
        requiresApiKey = true,
        subtitleZh = "Google 实时网页与图片搜索结果",
    ),
    SearXNG(
        storageValue = "searxng",
        labelZh = "SearXNG（自建实例 URL）",
        requiresApiKey = false,
        subtitleZh = "填写你的自建 SearXNG URL，支持网页与图片",
    ),
    FreeBuiltIn(
        storageValue = "free_builtin",
        labelZh = "免 Key 备选（仅海外网络可用）",
        requiresApiKey = false,
        subtitleZh = "无 API Key 时尝试 DuckDuckGo + 维基图库",
    );

    companion object {
        fun fromStorage(value: String?): WebSearchProvider =
            entries.firstOrNull { it.storageValue == value } ?: Tavily
    }
}

data class WebSearchSettings(
    val enabledByDefault: Boolean = true,
    val provider: WebSearchProvider = WebSearchProvider.Tavily,
    val apiKey: String = "",
    val customBaseUrl: String = "",
    val autoVisualRichness: Boolean = true,
) {
    val isReady: Boolean
        get() = when (provider) {
            WebSearchProvider.FreeBuiltIn -> true
            WebSearchProvider.SearXNG -> customBaseUrl.trim().startsWith("http")
            WebSearchProvider.Tavily,
            WebSearchProvider.Brave,
            WebSearchProvider.Serper,
            -> apiKey.trim().isNotBlank()
        }
}

private val Context.webSearchDataStore by preferencesDataStore(name = "aether_web_search")

class WebSearchPreferencesRepository(
    private val context: Context,
) {
    val settings: Flow<WebSearchSettings> = context.webSearchDataStore.data.map { prefs ->
        WebSearchSettings(
            enabledByDefault = prefs[ENABLED_BY_DEFAULT] ?: true,
            provider = WebSearchProvider.fromStorage(prefs[PROVIDER]),
            apiKey = prefs[API_KEY].orEmpty(),
            customBaseUrl = prefs[CUSTOM_BASE_URL].orEmpty(),
            autoVisualRichness = prefs[AUTO_VISUAL_RICHNESS] ?: true,
        )
    }

    suspend fun update(transform: (WebSearchSettings) -> WebSearchSettings) {
        context.webSearchDataStore.edit { prefs ->
            val current = WebSearchSettings(
                enabledByDefault = prefs[ENABLED_BY_DEFAULT] ?: true,
                provider = WebSearchProvider.fromStorage(prefs[PROVIDER]),
                apiKey = prefs[API_KEY].orEmpty(),
                customBaseUrl = prefs[CUSTOM_BASE_URL].orEmpty(),
                autoVisualRichness = prefs[AUTO_VISUAL_RICHNESS] ?: true,
            )
            val next = transform(current)
            prefs[ENABLED_BY_DEFAULT] = next.enabledByDefault
            prefs[PROVIDER] = next.provider.storageValue
            prefs[API_KEY] = next.apiKey
            prefs[CUSTOM_BASE_URL] = next.customBaseUrl
            prefs[AUTO_VISUAL_RICHNESS] = next.autoVisualRichness
        }
    }

    private companion object {
        val ENABLED_BY_DEFAULT = booleanPreferencesKey("web_search_enabled_by_default")
        val PROVIDER = stringPreferencesKey("web_search_provider")
        val API_KEY = stringPreferencesKey("web_search_api_key")
        val CUSTOM_BASE_URL = stringPreferencesKey("web_search_custom_base_url")
        val AUTO_VISUAL_RICHNESS = booleanPreferencesKey("auto_visual_richness")
    }
}
