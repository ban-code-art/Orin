package com.zhousl.aether.web

import com.vladsch.flexmark.html2md.converter.FlexmarkHtmlConverter
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup

private val JsonMediaType = "application/json; charset=utf-8".toMediaType()
private const val DefaultBrowserUserAgent =
    "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

data class WebSearchResult(
    val title: String,
    val url: String,
    val domain: String,
    val snippet: String,
)

data class WebImageResult(
    val imageUrl: String,
    val title: String,
    val sourceDomain: String,
    val sourcePageUrl: String,
)

data class WebSearchResponse(
    val results: List<WebSearchResult> = emptyList(),
    val images: List<WebImageResult> = emptyList(),
    val error: String? = null,
)

class NativeWebSearchEngine(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build(),
) {
    private val htmlConverter = FlexmarkHtmlConverter.builder().build()

    suspend fun searchWeb(
        query: String,
        settings: WebSearchSettings,
        maxResults: Int = 5,
    ): WebSearchResponse = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext WebSearchResponse()
        runCatching {
            when (settings.provider) {
                WebSearchProvider.Tavily -> searchTavily(cleanQuery, settings, maxResults, includeImages = true)
                WebSearchProvider.Brave -> searchBraveWeb(cleanQuery, settings, maxResults)
                WebSearchProvider.Serper -> searchSerperWeb(cleanQuery, settings, maxResults)
                WebSearchProvider.SearXNG -> searchSearxngWeb(cleanQuery, settings, maxResults)
                WebSearchProvider.FreeBuiltIn -> searchDuckDuckGoHtml(cleanQuery, maxResults)
            }
        }.getOrElse { err ->
            WebSearchResponse(error = err.message ?: "Web search failed")
        }
    }

    suspend fun searchImages(
        query: String,
        settings: WebSearchSettings,
        maxResults: Int = 4,
    ): List<WebImageResult> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext emptyList()
        val raw = runCatching {
            when (settings.provider) {
                WebSearchProvider.Tavily -> searchTavily(cleanQuery, settings, maxResults, includeImages = true).images
                WebSearchProvider.Brave -> searchBraveImages(cleanQuery, settings, maxResults)
                WebSearchProvider.Serper -> searchSerperImages(cleanQuery, settings, maxResults)
                WebSearchProvider.SearXNG -> searchSearxngImages(cleanQuery, settings, maxResults)
                WebSearchProvider.FreeBuiltIn -> searchWikimediaImages(cleanQuery, maxResults)
            }
        }.getOrDefault(emptyList())

        val fallback = if (raw.isEmpty() && settings.provider != WebSearchProvider.FreeBuiltIn) {
            runCatching { searchWikimediaImages(cleanQuery, maxResults) }.getOrDefault(emptyList())
        } else {
            raw
        }

        fallback
            .filter { isSafeImageUrl(it.imageUrl) }
            .distinctBy { it.imageUrl }
            .take(maxResults)
    }

    suspend fun fetchWebPageMarkdown(
        url: String,
        maxChars: Int = 10_000,
    ): Result<Pair<String, String>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url.trim())
                .header("User-Agent", DefaultBrowserUserAgent)
                .header("Accept", "text/html,application/xhtml+xml,text/plain;q=0.9,*/*;q=0.8")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val html = resp.body?.string().orEmpty()
                val doc = Jsoup.parse(html, url)
                val title = doc.title().trim().ifBlank { extractDomain(url) }
                doc.select("script, style, nav, footer, header, aside, noscript, iframe, form").remove()
                val mainHtml = doc.selectFirst("article, main, [role=main]")?.html()
                    ?.takeIf { it.length > 200 }
                    ?: doc.body().html()
                val md = htmlConverter.convert(mainHtml)
                    .replace(Regex("\n{3,}"), "\n\n")
                    .trim()
                    .take(maxChars)
                title to md
            }
        }
    }

    // -------------------------------------------------------------------------
    // Provider Implementations
    // -------------------------------------------------------------------------

    internal fun searchTavily(
        query: String,
        settings: WebSearchSettings,
        maxResults: Int,
        includeImages: Boolean,
        endpointUrl: String = "https://api.tavily.com/search",
    ): WebSearchResponse {
        val apiKey = settings.apiKey.trim()
        if (apiKey.isBlank()) return WebSearchResponse(error = "Tavily API Key is not configured.")
        val body = JSONObject()
            .put("api_key", apiKey)
            .put("query", query)
            .put("max_results", maxResults.coerceIn(1, 10))
            .put("include_images", includeImages)
            .put("include_image_descriptions", includeImages)
            .put("search_depth", "basic")

        val req = Request.Builder()
            .url(endpointUrl)
            .post(body.toString().toRequestBody(JsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Tavily HTTP ${resp.code}")
            val json = JSONObject(resp.body?.string().orEmpty())
            val results = parseArray(json.optJSONArray("results")) { item ->
                val url = item.optString("url")
                if (url.isBlank()) null else WebSearchResult(
                    title = item.optString("title").ifBlank { extractDomain(url) },
                    url = url,
                    domain = extractDomain(url),
                    snippet = item.optString("content").take(360),
                )
            }
            val images = mutableListOf<WebImageResult>()
            val rawImages = json.optJSONArray("images")
            if (rawImages != null) {
                for (i in 0 until rawImages.length()) {
                    val entry = rawImages.opt(i)
                    when (entry) {
                        is String -> if (isSafeImageUrl(entry)) {
                            images += WebImageResult(
                                imageUrl = entry,
                                title = query,
                                sourceDomain = extractDomain(entry),
                                sourcePageUrl = entry,
                            )
                        }
                        is JSONObject -> {
                            val imgUrl = entry.optString("url")
                            if (isSafeImageUrl(imgUrl)) {
                                images += WebImageResult(
                                    imageUrl = imgUrl,
                                    title = entry.optString("description").ifBlank { query },
                                    sourceDomain = extractDomain(imgUrl),
                                    sourcePageUrl = imgUrl,
                                )
                            }
                        }
                    }
                }
            }
            return WebSearchResponse(results = results, images = images.take(4))
        }
    }

    private fun searchBraveWeb(
        query: String,
        settings: WebSearchSettings,
        maxResults: Int,
    ): WebSearchResponse {
        val apiKey = settings.apiKey.trim()
        if (apiKey.isBlank()) return WebSearchResponse(error = "Brave Search API Key is not configured.")
        val encoded = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://api.search.brave.com/res/v1/web/search?q=$encoded&count=${maxResults.coerceIn(1, 10)}")
            .header("X-Subscription-Token", apiKey)
            .header("Accept", "application/json")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Brave HTTP ${resp.code}")
            val json = JSONObject(resp.body?.string().orEmpty())
            val results = parseArray(json.optJSONObject("web")?.optJSONArray("results")) { item ->
                val url = item.optString("url")
                if (url.isBlank()) null else WebSearchResult(
                    title = item.optString("title").ifBlank { extractDomain(url) },
                    url = url,
                    domain = extractDomain(url),
                    snippet = item.optString("description").take(360),
                )
            }
            return WebSearchResponse(results = results)
        }
    }

    private fun searchBraveImages(
        query: String,
        settings: WebSearchSettings,
        maxResults: Int,
    ): List<WebImageResult> {
        val apiKey = settings.apiKey.trim()
        if (apiKey.isBlank()) return emptyList()
        val encoded = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://api.search.brave.com/res/v1/images/search?q=$encoded&count=${maxResults.coerceIn(1, 8)}")
            .header("X-Subscription-Token", apiKey)
            .header("Accept", "application/json")
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val json = JSONObject(resp.body?.string().orEmpty())
            parseArray(json.optJSONArray("results")) { item ->
                val imgUrl = item.optJSONObject("properties")?.optString("url").orEmpty()
                    .ifBlank { item.optJSONObject("thumbnail")?.optString("src").orEmpty() }
                val pageUrl = item.optString("url").ifBlank { imgUrl }
                if (!isSafeImageUrl(imgUrl)) null else WebImageResult(
                    imageUrl = imgUrl,
                    title = item.optString("title").ifBlank { query },
                    sourceDomain = extractDomain(pageUrl),
                    sourcePageUrl = pageUrl,
                )
            }
        }
    }

    private fun searchSerperWeb(
        query: String,
        settings: WebSearchSettings,
        maxResults: Int,
    ): WebSearchResponse {
        val apiKey = settings.apiKey.trim()
        if (apiKey.isBlank()) return WebSearchResponse(error = "Serper API Key is not configured.")
        val body = JSONObject().put("q", query).put("num", maxResults.coerceIn(1, 10))
        val req = Request.Builder()
            .url("https://google.serper.dev/search")
            .header("X-API-KEY", apiKey)
            .post(body.toString().toRequestBody(JsonMediaType))
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("Serper HTTP ${resp.code}")
            val json = JSONObject(resp.body?.string().orEmpty())
            val results = parseArray(json.optJSONArray("organic")) { item ->
                val url = item.optString("link")
                if (url.isBlank()) null else WebSearchResult(
                    title = item.optString("title").ifBlank { extractDomain(url) },
                    url = url,
                    domain = extractDomain(url),
                    snippet = item.optString("snippet").take(360),
                )
            }
            return WebSearchResponse(results = results)
        }
    }

    private fun searchSerperImages(
        query: String,
        settings: WebSearchSettings,
        maxResults: Int,
    ): List<WebImageResult> {
        val apiKey = settings.apiKey.trim()
        if (apiKey.isBlank()) return emptyList()
        val body = JSONObject().put("q", query).put("num", maxResults.coerceIn(1, 8))
        val req = Request.Builder()
            .url("https://google.serper.dev/images")
            .header("X-API-KEY", apiKey)
            .post(body.toString().toRequestBody(JsonMediaType))
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val json = JSONObject(resp.body?.string().orEmpty())
            parseArray(json.optJSONArray("images")) { item ->
                val imgUrl = item.optString("imageUrl")
                val pageUrl = item.optString("link").ifBlank { imgUrl }
                if (!isSafeImageUrl(imgUrl)) null else WebImageResult(
                    imageUrl = imgUrl,
                    title = item.optString("title").ifBlank { query },
                    sourceDomain = item.optString("domain").ifBlank { extractDomain(pageUrl) },
                    sourcePageUrl = pageUrl,
                )
            }
        }
    }

    private fun searchSearxngWeb(
        query: String,
        settings: WebSearchSettings,
        maxResults: Int,
    ): WebSearchResponse {
        val base = settings.customBaseUrl.trim().trimEnd('/')
        if (base.isBlank()) return WebSearchResponse(error = "SearXNG Base URL is not configured.")
        val encoded = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("$base/search?q=$encoded&format=json&categories=general")
            .header("User-Agent", DefaultBrowserUserAgent)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("SearXNG HTTP ${resp.code}")
            val json = JSONObject(resp.body?.string().orEmpty())
            val results = parseArray(json.optJSONArray("results")) { item ->
                val url = item.optString("url")
                if (url.isBlank()) null else WebSearchResult(
                    title = item.optString("title").ifBlank { extractDomain(url) },
                    url = url,
                    domain = extractDomain(url),
                    snippet = item.optString("content").take(360),
                )
            }.take(maxResults)
            return WebSearchResponse(results = results)
        }
    }

    private fun searchSearxngImages(
        query: String,
        settings: WebSearchSettings,
        maxResults: Int,
    ): List<WebImageResult> {
        val base = settings.customBaseUrl.trim().trimEnd('/')
        if (base.isBlank()) return emptyList()
        val encoded = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("$base/search?q=$encoded&format=json&categories=images")
            .header("User-Agent", DefaultBrowserUserAgent)
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val json = JSONObject(resp.body?.string().orEmpty())
            parseArray(json.optJSONArray("results")) { item ->
                val imgUrl = item.optString("img_src").ifBlank { item.optString("thumbnail_src") }
                val pageUrl = item.optString("url").ifBlank { imgUrl }
                if (!isSafeImageUrl(imgUrl)) null else WebImageResult(
                    imageUrl = imgUrl,
                    title = item.optString("title").ifBlank { query },
                    sourceDomain = extractDomain(pageUrl),
                    sourcePageUrl = pageUrl,
                )
            }.take(maxResults)
        }
    }

    private fun searchDuckDuckGoHtml(
        query: String,
        maxResults: Int,
    ): WebSearchResponse {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val req = Request.Builder()
            .url("https://html.duckduckgo.com/html/?q=$encoded")
            .header("User-Agent", DefaultBrowserUserAgent)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("DuckDuckGo HTTP ${resp.code}")
            val doc = Jsoup.parse(resp.body?.string().orEmpty())
            val results = doc.select(".result").mapNotNull { el ->
                val anchor = el.selectFirst("a.result__a") ?: return@mapNotNull null
                val rawHref = anchor.attr("href").trim()
                val resolvedUrl = resolveDuckDuckGoHref(rawHref)
                if (resolvedUrl.isBlank()) return@mapNotNull null
                val title = anchor.text().trim().ifBlank { extractDomain(resolvedUrl) }
                val snippet = el.selectFirst(".result__snippet")?.text()?.trim().orEmpty()
                WebSearchResult(
                    title = title,
                    url = resolvedUrl,
                    domain = extractDomain(resolvedUrl),
                    snippet = snippet.take(360),
                )
            }.take(maxResults)
            return WebSearchResponse(results = results)
        }
    }

    private fun searchWikimediaImages(
        query: String,
        maxResults: Int,
    ): List<WebImageResult> {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrnamespace=6&gsrsearch=$encoded&gsrlimit=${maxResults.coerceIn(1, 6)}&prop=imageinfo&iiprop=url|mime&iiurlwidth=800&format=json"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "AetherAndroid/2.0 (Personal Assistant)")
            .build()
        return httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val json = JSONObject(resp.body?.string().orEmpty())
            val pages = json.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
            val list = mutableListOf<WebImageResult>()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
                val mime = info.optString("mime").lowercase()
                if (!mime.startsWith("image/") || mime.contains("svg")) continue
                val imgUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                val descUrl = info.optString("descriptionurl").ifBlank { imgUrl }
                if (isSafeImageUrl(imgUrl)) {
                    list += WebImageResult(
                        imageUrl = imgUrl,
                        title = page.optString("title").removePrefix("File:").substringBeforeLast('.'),
                        sourceDomain = "commons.wikimedia.org",
                        sourcePageUrl = descUrl,
                    )
                }
            }
            list.take(maxResults)
        }
    }

    private fun resolveDuckDuckGoHref(href: String): String {
        if (href.startsWith("http://") || href.startsWith("https://")) {
            val uddg = Regex("[?&]uddg=([^&]+)").find(href)?.groupValues?.getOrNull(1)
            return if (uddg != null) java.net.URLDecoder.decode(uddg, "UTF-8") else href
        }
        if (href.startsWith("//")) return resolveDuckDuckGoHref("https:$href")
        return ""
    }

    private fun <T> parseArray(array: JSONArray?, mapper: (JSONObject) -> T?): List<T> {
        if (array == null) return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                mapper(obj)?.let(::add)
            }
        }
    }

    companion object {
        fun extractDomain(url: String): String = runCatching {
            URI(url.trim()).host?.removePrefix("www.")?.lowercase().orEmpty()
        }.getOrDefault("")

        fun isSafeImageUrl(url: String): Boolean {
            val trimmed = url.trim().lowercase()
            if (!trimmed.startsWith("https://") && !trimmed.startsWith("http://")) return false
            if (trimmed.endsWith(".svg") || trimmed.contains("1x1") || trimmed.contains("pixel.")) return false
            return true
        }
    }
}
