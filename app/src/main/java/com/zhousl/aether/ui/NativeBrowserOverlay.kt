package com.zhousl.aether.ui

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.zhousl.aether.browser.BrowserVisibility
import com.zhousl.aether.browser.NativeBrowserController
import com.zhousl.aether.ui.theme.AetherBackground
import com.zhousl.aether.ui.theme.AetherOnPrimary
import com.zhousl.aether.ui.theme.AetherOnSurface
import com.zhousl.aether.ui.theme.AetherOnSurfaceVariant
import com.zhousl.aether.ui.theme.AetherOutlineSoft
import com.zhousl.aether.ui.theme.AetherPrimary
import com.zhousl.aether.ui.theme.AetherSurface
import com.zhousl.aether.ui.theme.AetherSurfaceHigh
import com.zhousl.aether.web.NativeWebSearchEngine
import kotlinx.coroutines.launch

private const val MobileChromeUserAgent =
    "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun NativeBrowserOverlay(
    controller: NativeBrowserController,
    onAskAiAboutCurrentPage: (String) -> Unit,
    onOpenExternal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by controller.state.collectAsState()
    if (state.visibility == BrowserVisibility.Hidden) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    var urlDraft by remember { mutableStateOf(state.currentUrl) }

    LaunchedEffect(state.currentUrl) {
        if (state.currentUrl.isNotBlank()) {
            urlDraft = state.currentUrl
        }
    }

    val webView = remember {
        WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.allowContentAccess = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.setSupportMultipleWindows(false)
            settings.userAgentString = MobileChromeUserAgent
            runCatching {
                val cm = CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(this, true)
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val target = request?.url?.toString().orEmpty()
                    // Allow normal http/https navigation inside WebView; block custom schemes silently.
                    return !(target.startsWith("http://") || target.startsWith("https://"))
                }

                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    controller.onPageStarted(url, view?.canGoBack() == true, view?.canGoForward() == true)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    controller.onPageFinished(
                        url = url,
                        title = view?.title,
                        canBack = view?.canGoBack() == true,
                        canForward = view?.canGoForward() == true,
                    )
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?,
                ) {
                    if (request?.isForMainFrame == true) {
                        val desc = error?.description?.toString().orEmpty().ifBlank { "网页加载失败" }
                        controller.onPageError(desc)
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                    controller.onProgressChanged(newProgress, view?.title)
                }
            }
        }
    }

    DisposableEffect(webView) {
        controller.attachWebView(webView)
        onDispose {
            controller.detachWebView(webView)
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }

    BackHandler(enabled = state.visibility == BrowserVisibility.Fullscreen) {
        if (state.canGoBack) {
            controller.goBack()
        } else {
            controller.setVisibility(BrowserVisibility.InlineCard)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (state.visibility) {
            BrowserVisibility.Hidden -> Unit

            BrowserVisibility.MiniBar -> {
                AndroidView(
                    factory = {
                        (webView.parent as? ViewGroup)?.removeView(webView)
                        webView
                    },
                    modifier = Modifier
                        .size(1.dp)
                        .alpha(0f),
                )
                BrowserMiniPiPBar(
                    title = state.pageTitle.ifBlank { NativeWebSearchEngine.extractDomain(state.currentUrl) },
                    subtitle = if (state.isAiControlling && state.aiActionBanner.isNotBlank()) {
                        state.aiActionBanner
                    } else {
                        NativeWebSearchEngine.extractDomain(state.currentUrl)
                    },
                    isAiControlling = state.isAiControlling,
                    onExpand = { controller.setVisibility(BrowserVisibility.InlineCard) },
                    onClose = { controller.setVisibility(BrowserVisibility.Hidden) },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 54.dp, start = 16.dp, end = 16.dp),
                )
            }

            // Muse-style compact live browser window inside the conversation (non-blocking!)
            BrowserVisibility.InlineCard -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(start = 12.dp, end = 12.dp, bottom = 84.dp)
                        .height(276.dp)
                        .shadow(18.dp, RoundedCornerShape(20.dp), ambientColor = Color(0x28000000), spotColor = Color(0x28000000))
                        .clip(RoundedCornerShape(20.dp))
                        .background(AetherSurface)
                        .border(1.dp, AetherOutlineSoft, RoundedCornerShape(20.dp)),
                ) {
                    // Compact Muse window title bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AetherSurfaceHigh)
                            .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        state.loadError.isNotBlank() -> Color(0xFFDC2626)
                                        state.isAiControlling -> Color(0xFF0285FF)
                                        state.isLoading -> Color(0xFFF59E0B)
                                        else -> Color(0xFF10B981)
                                    },
                                ),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.pageTitle.ifBlank { NativeWebSearchEngine.extractDomain(state.currentUrl) }.ifBlank { "内置浏览器" },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = AetherOnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val sub = when {
                                state.sensitivePauseReason.isNotBlank() -> state.sensitivePauseReason
                                state.isAiControlling && state.aiActionBanner.isNotBlank() -> state.aiActionBanner
                                state.loadError.isNotBlank() -> state.loadError
                                else -> NativeWebSearchEngine.extractDomain(state.currentUrl)
                            }
                            if (sub.isNotBlank()) {
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (state.loadError.isNotBlank()) Color(0xFFDC2626) else AetherOnSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (state.isAiControlling) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF0285FF))
                                    .clickable { controller.takeOverByUser() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) {
                                Text("接管", style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                        }
                        IconButton(
                            onClick = { controller.reload() },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = AetherOnSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                        IconButton(
                            onClick = { controller.setVisibility(BrowserVisibility.Fullscreen) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Rounded.Fullscreen, contentDescription = "放大", tint = AetherOnSurface, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { controller.setVisibility(BrowserVisibility.MiniBar) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "收起", tint = AetherOnSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { controller.setVisibility(BrowserVisibility.Hidden) },
                            modifier = Modifier.size(30.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = AetherOnSurfaceVariant, modifier = Modifier.size(16.dp))
                        }
                    }

                    if (state.isLoading && state.progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { state.progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = Color(0xFF0285FF),
                            trackColor = Color.Transparent,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) {
                        AndroidView(
                            factory = {
                                (webView.parent as? ViewGroup)?.removeView(webView)
                                webView
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (state.loadError.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xEE18181B))
                                    .clickable { controller.reload() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = "加载异常，点此重试",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }

            // Fullscreen expanded browser mode
            BrowserVisibility.Fullscreen -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(AetherBackground)
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AetherSurface)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = { controller.setVisibility(BrowserVisibility.InlineCard) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FullscreenExit,
                                contentDescription = "缩小为对话小窗",
                                tint = AetherOnSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .background(AetherSurfaceHigh)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = if (state.currentUrl.startsWith("https://")) Icons.Rounded.Lock else Icons.Rounded.Public,
                                contentDescription = null,
                                tint = AetherOnSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            BasicTextField(
                                value = urlDraft,
                                onValueChange = { urlDraft = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = AetherOnSurface),
                                cursorBrush = SolidColor(AetherPrimary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(
                                    onGo = {
                                        focusManager.clearFocus()
                                        controller.navigateUserUrl(urlDraft)
                                    },
                                ),
                                modifier = Modifier.weight(1f),
                            )
                        }

                        IconButton(
                            onClick = { onOpenExternal(state.currentUrl) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "外部浏览器打开",
                                tint = AetherOnSurface,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(
                            onClick = { controller.setVisibility(BrowserVisibility.Hidden) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭浏览器",
                                tint = AetherOnSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }

                    if (state.isLoading && state.progress in 1..99) {
                        LinearProgressIndicator(
                            progress = { state.progress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = Color(0xFF0285FF),
                            trackColor = Color.Transparent,
                        )
                    }

                    if (state.isAiControlling || state.sensitivePauseReason.isNotBlank()) {
                        val isWarning = state.sensitivePauseReason.isNotBlank()
                        val bannerBg = if (isWarning) Color(0xFFFFF4E5) else Color(0xFFEAF2FF)
                        val bannerFg = if (isWarning) Color(0xFF9A5B13) else Color(0xFF0285FF)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(bannerBg)
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = bannerFg, modifier = Modifier.size(16.dp))
                            Text(
                                text = state.sensitivePauseReason.ifBlank { state.aiActionBanner.ifBlank { "AI 正在操控浏览器…" } },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = bannerFg,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (state.isAiControlling) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(bannerFg)
                                        .clickable { controller.takeOverByUser() }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Text("我来接管", style = MaterialTheme.typography.labelSmall, color = Color.White)
                                }
                            }
                        }
                    }

                    AndroidView(
                        factory = {
                            (webView.parent as? ViewGroup)?.removeView(webView)
                            webView
                        },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AetherSurface)
                            .border(0.5.dp, AetherOutlineSoft)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = { controller.goBack() },
                            enabled = state.canGoBack,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "后退",
                                tint = if (state.canGoBack) AetherOnSurface else AetherOnSurfaceVariant.copy(alpha = 0.35f),
                            )
                        }
                        IconButton(
                            onClick = { controller.goForward() },
                            enabled = state.canGoForward,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "前进",
                                tint = if (state.canGoForward) AetherOnSurface else AetherOnSurfaceVariant.copy(alpha = 0.35f),
                            )
                        }
                        IconButton(
                            onClick = { controller.reload() },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = AetherOnSurface)
                        }

                        Spacer(Modifier.weight(1f))

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(AetherPrimary)
                                .clickable {
                                    scope.launch {
                                        val prompt = controller.extractCurrentPagePromptForUser()
                                        controller.setVisibility(BrowserVisibility.InlineCard)
                                        onAskAiAboutCurrentPage(prompt)
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = AetherOnPrimary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "让 AI 帮我看当前页",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = AetherOnPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserMiniPiPBar(
    title: String,
    subtitle: String,
    isAiControlling: Boolean,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(10.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(AetherSurface)
            .border(
                1.dp,
                if (isAiControlling) Color(0xFF0285FF).copy(alpha = 0.45f) else AetherOutlineSoft,
                RoundedCornerShape(999.dp),
            )
            .clickable(onClick = onExpand)
            .padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(AetherSurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isAiControlling) Icons.Rounded.AutoAwesome else Icons.Rounded.Public,
                contentDescription = null,
                tint = if (isAiControlling) Color(0xFF0285FF) else AetherOnSurface,
                modifier = Modifier.size(15.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.ifBlank { "内置浏览器" },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = AetherOnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isAiControlling) Color(0xFF0285FF) else AetherOnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "关闭悬浮浏览器",
                tint = AetherOnSurfaceVariant,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}
