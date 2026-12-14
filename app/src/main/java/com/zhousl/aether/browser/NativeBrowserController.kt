package com.zhousl.aether.browser

import android.webkit.WebView
import java.lang.ref.WeakReference
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

enum class BrowserVisibility {
    Hidden,
    InlineCard, // Muse-style compact live browser window right inside the chat screen
    Fullscreen,
    MiniBar,
}

data class NativeBrowserState(
    val visibility: BrowserVisibility = BrowserVisibility.Hidden,
    val currentUrl: String = "https://www.bing.com",
    val pageTitle: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val loadError: String = "",
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isAiControlling: Boolean = false,
    val aiActionBanner: String = "",
    val userTookOver: Boolean = false,
    val sensitivePauseReason: String = "",
)

data class BrowserCommandResult(
    val ok: Boolean,
    val summary: String,
    val userTookOver: Boolean = false,
    val sensitiveBlocked: Boolean = false,
)

class NativeBrowserController {
    private val _state = MutableStateFlow(NativeBrowserState())
    val state: StateFlow<NativeBrowserState> = _state.asStateFlow()

    @Volatile
    private var webViewRef: WeakReference<WebView>? = null

    @Volatile
    private var pendingUrlToLoad: String? = null

    @Volatile
    private var lastLoadedUrl: String? = null

    @Volatile
    private var pageFinishedSignal: CompletableDeferred<Unit>? = null

    fun attachWebView(webView: WebView) {
        webViewRef = WeakReference(webView)
        val pending = pendingUrlToLoad
        if (!pending.isNullOrBlank()) {
            pendingUrlToLoad = null
            lastLoadedUrl = pending
            webView.post { webView.loadUrl(pending) }
        } else if (webView.url.isNullOrBlank() && _state.value.currentUrl.isNotBlank()) {
            val initial = _state.value.currentUrl
            lastLoadedUrl = initial
            webView.post { webView.loadUrl(initial) }
        }
    }

    fun detachWebView(webView: WebView) {
        if (webViewRef?.get() === webView) {
            webViewRef = null
        }
    }

    fun onPageStarted(url: String?, canBack: Boolean, canForward: Boolean) {
        val nextUrl = url.orEmpty()
        _state.update {
            it.copy(
                currentUrl = nextUrl.ifBlank { it.currentUrl },
                isLoading = true,
                progress = 15,
                loadError = "",
                canGoBack = canBack,
                canGoForward = canForward,
            )
        }
    }

    fun onProgressChanged(progress: Int, title: String?) {
        _state.update {
            it.copy(
                progress = progress.coerceIn(0, 100),
                isLoading = progress < 100,
                pageTitle = title?.takeIf { t -> t.isNotBlank() } ?: it.pageTitle,
            )
        }
    }

    fun onPageFinished(url: String?, title: String?, canBack: Boolean, canForward: Boolean) {
        _state.update {
            it.copy(
                currentUrl = url?.ifBlank { it.currentUrl } ?: it.currentUrl,
                pageTitle = title?.ifBlank { it.pageTitle } ?: it.pageTitle,
                isLoading = false,
                progress = 100,
                canGoBack = canBack,
                canGoForward = canForward,
            )
        }
        pageFinishedSignal?.complete(Unit)
    }

    fun onPageError(description: String) {
        _state.update {
            it.copy(
                isLoading = false,
                loadError = description.take(120),
            )
        }
        pageFinishedSignal?.complete(Unit)
    }

    // -------------------------------------------------------------------------
    // User UI Actions
    // -------------------------------------------------------------------------

    fun openManually(url: String = "") {
        val normalized = if (url.isBlank()) {
            _state.value.currentUrl.ifBlank { "https://www.bing.com" }
        } else {
            NativeBrowserSafety.normalizeBrowserUrl(url) ?: return
        }
        val shouldLoad = url.isNotBlank() || lastLoadedUrl.isNullOrBlank()
        _state.update {
            it.copy(
                visibility = BrowserVisibility.InlineCard,
                currentUrl = normalized,
                loadError = "",
                userTookOver = false,
                sensitivePauseReason = "",
            )
        }
        if (shouldLoad) {
            loadUrlOnWebView(normalized)
        }
    }

    fun navigateUserUrl(rawInput: String) {
        val normalized = NativeBrowserSafety.normalizeBrowserUrl(rawInput) ?: return
        _state.update {
            it.copy(
                currentUrl = normalized,
                loadError = "",
                sensitivePauseReason = "",
            )
        }
        loadUrlOnWebView(normalized)
    }

    fun setVisibility(visibility: BrowserVisibility) {
        _state.update {
            it.copy(
                visibility = visibility,
                isAiControlling = if (visibility == BrowserVisibility.Hidden) false else it.isAiControlling,
                aiActionBanner = if (visibility == BrowserVisibility.Hidden) "" else it.aiActionBanner,
            )
        }
        if (visibility == BrowserVisibility.Hidden) {
            lastLoadedUrl = null
        }
    }

    fun takeOverByUser() {
        _state.update {
            it.copy(
                isAiControlling = false,
                aiActionBanner = "",
                userTookOver = true,
                sensitivePauseReason = "",
            )
        }
    }

    fun goBack() {
        webViewRef?.get()?.let { wv ->
            if (wv.canGoBack()) wv.goBack()
        }
    }

    fun goForward() {
        webViewRef?.get()?.let { wv ->
            if (wv.canGoForward()) wv.goForward()
        }
    }

    fun reload() {
        _state.update { it.copy(loadError = "") }
        val wv = webViewRef?.get()
        if (wv != null) {
            if (wv.url.isNullOrBlank()) {
                wv.loadUrl(_state.value.currentUrl)
            } else {
                wv.reload()
            }
        }
    }

    fun finishAiSession() {
        _state.update {
            it.copy(
                isAiControlling = false,
                aiActionBanner = "",
            )
        }
    }

    fun resetAiTakeoverForNewTurn() {
        _state.update {
            it.copy(
                userTookOver = false,
                sensitivePauseReason = "",
            )
        }
    }

    suspend fun extractCurrentPagePromptForUser(): String {
        val result = aiReadPage(fromUserAction = true)
        val state = _state.value
        val title = state.pageTitle.ifBlank { state.currentUrl }
        return if (result.ok) {
            "请帮我查看并分析我当前打开的网页：\n标题：$title\n网址：${state.currentUrl}\n\n网页正文摘要：\n${result.summary.take(3000)}"
        } else {
            "请帮我查看我当前打开的网页：$title (${state.currentUrl})"
        }
    }

    // -------------------------------------------------------------------------
    // AI Built-in Browser Commands
    // -------------------------------------------------------------------------

    suspend fun aiOpenUrl(rawUrl: String): BrowserCommandResult {
        if (_state.value.userTookOver) {
            return BrowserCommandResult(
                ok = false,
                summary = "User took over manual control of the browser. Stop browser automation and reply to the user.",
                userTookOver = true,
            )
        }
        val url = NativeBrowserSafety.normalizeBrowserUrl(rawUrl)
            ?: return BrowserCommandResult(ok = false, summary = "Blocked or invalid URL: $rawUrl")

        if (NativeBrowserSafety.isSensitivePaymentUrl(url)) {
            _state.update {
                it.copy(
                    visibility = BrowserVisibility.InlineCard,
                    currentUrl = url,
                    isAiControlling = false,
                    aiActionBanner = "",
                    sensitivePauseReason = "检测到支付/结账页面，已暂停 AI 操作，请您手动完成。",
                )
            }
            loadUrlOnWebView(url)
            return BrowserCommandResult(
                ok = false,
                summary = "Opened payment/checkout page for the user, but paused AI automation for safety. Ask the user to complete it manually.",
                sensitiveBlocked = true,
            )
        }

        val signal = CompletableDeferred<Unit>()
        pageFinishedSignal = signal
        _state.update {
            it.copy(
                visibility = if (it.visibility == BrowserVisibility.Fullscreen) BrowserVisibility.Fullscreen else BrowserVisibility.InlineCard,
                currentUrl = url,
                loadError = "",
                isAiControlling = true,
                aiActionBanner = "AI 正在打开网页…",
                sensitivePauseReason = "",
            )
        }
        withContext(Dispatchers.Main) {
            loadUrlOnWebView(url)
        }
        withTimeoutOrNull(12_000L) {
            signal.await()
        }
        delay(350L)
        val snap = _state.value
        return BrowserCommandResult(
            ok = snap.loadError.isBlank(),
            summary = if (snap.loadError.isNotBlank()) {
                "Browser encountered error while loading ${snap.currentUrl}: ${snap.loadError}"
            } else {
                "Opened in-app browser window at ${snap.currentUrl} (title: ${snap.pageTitle.ifBlank { "loading" }}). Call `browser_read_page` next to inspect content and interactive elements."
            },
        )
    }

    suspend fun aiReadPage(fromUserAction: Boolean = false): BrowserCommandResult {
        if (!fromUserAction && _state.value.userTookOver) {
            return BrowserCommandResult(
                ok = false,
                summary = "User took over manual control of the browser.",
                userTookOver = true,
            )
        }
        if (!fromUserAction) {
            _state.update { it.copy(isAiControlling = true, aiActionBanner = "AI 正在阅读当前页面…") }
        }
        val json = evaluateJs(NativeBrowserSafety.buildReadPageScript())
            ?: return BrowserCommandResult(ok = false, summary = "Browser page is not ready yet. Ensure `browser_open` was called.")

        if (!json.optBoolean("ok", false)) {
            return BrowserCommandResult(ok = false, summary = json.optString("error").ifBlank { "Failed to read page." })
        }
        val title = json.optString("title")
        val url = json.optString("url")
        val text = json.optString("text")
        val elements = json.optJSONArray("elements")
        val formatted = buildString {
            appendLine("Page Title: $title")
            appendLine("URL: $url")
            appendLine()
            appendLine("--- Page Content ---")
            appendLine(text.take(4500))
            if (!fromUserAction && elements != null && elements.length() > 0) {
                appendLine()
                appendLine("--- Interactive Elements (use element_id with browser_click / browser_type) ---")
                for (i in 0 until elements.length()) {
                    val el = elements.optJSONObject(i) ?: continue
                    val id = el.optInt("id")
                    val tag = el.optString("tag")
                    val type = el.optString("inputType")
                    val label = el.optString("label")
                    val tagDesc = if (type.isNotBlank()) "$tag:$type" else tag
                    appendLine("[$id] <$tagDesc> $label")
                }
            }
        }.trim()
        return BrowserCommandResult(ok = true, summary = formatted)
    }

    suspend fun aiClickElement(elementId: Int): BrowserCommandResult {
        if (_state.value.userTookOver) {
            return BrowserCommandResult(ok = false, summary = "User took over manual control.", userTookOver = true)
        }
        if (NativeBrowserSafety.isSensitivePaymentUrl(_state.value.currentUrl)) {
            _state.update {
                it.copy(
                    isAiControlling = false,
                    sensitivePauseReason = "当前为支付页面，已暂停 AI 点击，请您手动操作。",
                )
            }
            return BrowserCommandResult(ok = false, summary = "Paused AI click on sensitive payment page.", sensitiveBlocked = true)
        }
        _state.update { it.copy(isAiControlling = true, aiActionBanner = "AI 正在点击页面元素 #$elementId…") }
        val json = evaluateJs(NativeBrowserSafety.buildClickElementScript(elementId))
            ?: return BrowserCommandResult(ok = false, summary = "Browser is not active.")
        if (!json.optBoolean("ok", false)) {
            val sensitive = json.optString("sensitive")
            if (sensitive.isNotBlank()) {
                _state.update {
                    it.copy(
                        isAiControlling = false,
                        sensitivePauseReason = "涉及密码/隐私输入，已交由您手动操作。",
                    )
                }
                return BrowserCommandResult(ok = false, summary = json.optString("error"), sensitiveBlocked = true)
            }
            return BrowserCommandResult(ok = false, summary = json.optString("error").ifBlank { "Click failed." })
        }
        val label = json.optString("label")
        _state.update { it.copy(aiActionBanner = "AI 点击了「${label.take(20)}」…") }
        delay(800L)
        return BrowserCommandResult(
            ok = true,
            summary = "Clicked element #$elementId ('$label'). Current URL: ${_state.value.currentUrl}. Call `browser_read_page` if you need to see the updated page.",
        )
    }

    suspend fun aiTypeElement(
        elementId: Int,
        text: String,
        submit: Boolean,
    ): BrowserCommandResult {
        if (_state.value.userTookOver) {
            return BrowserCommandResult(ok = false, summary = "User took over manual control.", userTookOver = true)
        }
        _state.update { it.copy(isAiControlling = true, aiActionBanner = "AI 正在输入框 #$elementId 键入内容…") }
        val json = evaluateJs(NativeBrowserSafety.buildTypeElementScript(elementId, text, submit))
            ?: return BrowserCommandResult(ok = false, summary = "Browser is not active.")
        if (!json.optBoolean("ok", false)) {
            if (json.optString("sensitive").isNotBlank()) {
                _state.update {
                    it.copy(
                        isAiControlling = false,
                        sensitivePauseReason = "检测到密码框，已交由您手动输入。",
                    )
                }
                return BrowserCommandResult(ok = false, summary = json.optString("error"), sensitiveBlocked = true)
            }
            return BrowserCommandResult(ok = false, summary = json.optString("error").ifBlank { "Type failed." })
        }
        delay(if (submit) 1000L else 350L)
        return BrowserCommandResult(
            ok = true,
            summary = "Typed into element #$elementId (submitted=$submit). Current URL: ${_state.value.currentUrl}.",
        )
    }

    suspend fun aiScroll(direction: String): BrowserCommandResult {
        if (_state.value.userTookOver) {
            return BrowserCommandResult(ok = false, summary = "User took over manual control.", userTookOver = true)
        }
        _state.update { it.copy(isAiControlling = true, aiActionBanner = "AI 正在滚动浏览页面…") }
        val json = evaluateJs(NativeBrowserSafety.buildScrollScript(direction))
            ?: return BrowserCommandResult(ok = false, summary = "Browser is not active.")
        delay(450L)
        val scrollY = json.optInt("scrollY")
        val total = json.optInt("scrollHeight")
        return BrowserCommandResult(
            ok = true,
            summary = "Scrolled $direction (position: $scrollY / $total px).",
        )
    }

    private fun loadUrlOnWebView(url: String) {
        val wv = webViewRef?.get()
        if (wv != null) {
            lastLoadedUrl = url
            wv.post { wv.loadUrl(url) }
        } else {
            pendingUrlToLoad = url
        }
    }

    private suspend fun evaluateJs(script: String): JSONObject? {
        var wv = webViewRef?.get()
        if (wv == null) {
            repeat(15) {
                delay(150L)
                wv = webViewRef?.get()
                if (wv != null) return@repeat
            }
        }
        val activeWebView = wv ?: return null
        val deferred = CompletableDeferred<String?>()
        withContext(Dispatchers.Main) {
            activeWebView.evaluateJavascript(script) { value ->
                deferred.complete(value)
            }
        }
        val raw = withTimeoutOrNull(8_000L) { deferred.await() }
        return NativeBrowserSafety.decodeJsEvalString(raw)
    }
}
