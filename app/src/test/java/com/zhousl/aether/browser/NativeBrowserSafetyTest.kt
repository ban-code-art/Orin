package com.zhousl.aether.browser

import com.zhousl.aether.data.shouldEnableBrowserToolsForPrompt
import com.zhousl.aether.llm.NativeBuiltInTools
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeBrowserSafetyTest {
    @Test
    fun normalizeBrowserUrlAllowsHttpHttpsAndBlocksDangerousSchemes() {
        assertEquals("https://developer.android.com", NativeBrowserSafety.normalizeBrowserUrl("developer.android.com"))
        assertEquals("https://example.com/path?q=1", NativeBrowserSafety.normalizeBrowserUrl("https://example.com/path?q=1"))
        assertTrue(NativeBrowserSafety.normalizeBrowserUrl("kyoto autumn weather")!!.startsWith("https://www.bing.com/search?q="))

        assertNull(NativeBrowserSafety.normalizeBrowserUrl("javascript:alert(1)"))
        assertNull(NativeBrowserSafety.normalizeBrowserUrl("file:///etc/passwd"))
        assertNull(NativeBrowserSafety.normalizeBrowserUrl("content://com.android.contacts/data"))
        assertNull(NativeBrowserSafety.normalizeBrowserUrl("data:text/html,<h1>hi</h1>"))
        assertNull(NativeBrowserSafety.normalizeBrowserUrl(""))
    }

    @Test
    fun detectsSensitivePaymentUrls() {
        assertTrue(NativeBrowserSafety.isSensitivePaymentUrl("https://checkout.stripe.com/c/pay/cs_test_123"))
        assertTrue(NativeBrowserSafety.isSensitivePaymentUrl("https://www.paypal.com/checkoutnow"))
        assertTrue(NativeBrowserSafety.isSensitivePaymentUrl("https://shop.example.com/checkout/confirm"))
        assertTrue(NativeBrowserSafety.isSensitivePaymentUrl("https://cashier.alipay.com/standard/pay"))

        assertFalse(NativeBrowserSafety.isSensitivePaymentUrl("https://developer.android.com/compose"))
        assertFalse(NativeBrowserSafety.isSensitivePaymentUrl("https://github.com/trending"))
    }

    @Test
    fun jsScriptBuildersAndEvalDecoderWorkCleanly() {
        val typeScript = NativeBrowserSafety.buildTypeElementScript(
            elementId = 3,
            text = "hello \"world\"\nline2",
            submit = true,
        )
        assertTrue(typeScript.contains("""[data-aether-id="3"]"""))
        assertTrue(typeScript.contains("password"))
        assertTrue(typeScript.contains("submitted: true"))

        val clickScript = NativeBrowserSafety.buildClickElementScript(7)
        assertTrue(clickScript.contains("""[data-aether-id="7"]"""))
        assertTrue(clickScript.contains("#3B82F6"))

        val decoded = NativeBrowserSafety.decodeJsEvalString(""""{\"ok\":true,\"label\":\"Search\"}" """)
        assertNull(decoded) // trailing space not a raw eval string
        val validDecoded = NativeBrowserSafety.decodeJsEvalString(""""{\"ok\":true,\"label\":\"Search\"}"""")
        assertNotNull(validDecoded)
        assertTrue(validDecoded!!.getBoolean("ok"))
        assertEquals("Search", validDecoded.getString("label"))
    }

    @Test
    fun browserControllerHandlesVisibilityTakeoverAndPaymentPause() = runTest {
        val controller = NativeBrowserController()
        assertEquals(BrowserVisibility.Hidden, controller.state.value.visibility)

        controller.openManually("example.com")
        assertEquals(BrowserVisibility.InlineCard, controller.state.value.visibility)
        assertEquals("https://example.com", controller.state.value.currentUrl)

        controller.setVisibility(BrowserVisibility.MiniBar)
        assertEquals(BrowserVisibility.MiniBar, controller.state.value.visibility)

        // Payment URL pauses AI control immediately
        val payRes = controller.aiOpenUrl("https://checkout.stripe.com/c/pay/123")
        assertFalse(payRes.ok)
        assertTrue(payRes.sensitiveBlocked)
        assertFalse(controller.state.value.isAiControlling)
        assertTrue(controller.state.value.sensitivePauseReason.isNotBlank())

        // User takeover stops subsequent AI actions
        controller.takeOverByUser()
        assertTrue(controller.state.value.userTookOver)
        val blockedByUser = controller.aiClickElement(1)
        assertFalse(blockedByUser.ok)
        assertTrue(blockedByUser.userTookOver)

        // Reset takeover for a new user turn
        controller.resetAiTakeoverForNewTurn()
        assertFalse(controller.state.value.userTookOver)
    }

    @Test
    fun builtInToolsExposeAllFiveBrowserTools() {
        val tools = NativeBuiltInTools.buildTools(
            webSearchEnabled = false,
            richWidgetsEnabled = false,
            documentToolsEnabled = false,
            browserToolsEnabled = true,
        )
        assertEquals(
            listOf(
                NativeBuiltInTools.TOOL_BROWSER_OPEN,
                NativeBuiltInTools.TOOL_BROWSER_READ_PAGE,
                NativeBuiltInTools.TOOL_BROWSER_CLICK,
                NativeBuiltInTools.TOOL_BROWSER_TYPE,
                NativeBuiltInTools.TOOL_BROWSER_SCROLL,
            ),
            tools.map { it.name },
        )
    }

    @Test
    fun browserToolsStayDisabledForOrdinarySearchQueries() {
        assertFalse(shouldEnableBrowserToolsForPrompt("帮我搜索一下今天京都的天气", browserAlreadyOpen = false))
        assertFalse(shouldEnableBrowserToolsForPrompt("查一下最新的 Kotlin 版本", browserAlreadyOpen = false))
        assertTrue(shouldEnableBrowserToolsForPrompt("打开内置浏览器帮我看看 bing.com", browserAlreadyOpen = false))
        assertTrue(shouldEnableBrowserToolsForPrompt("用浏览器打开 https://github.com", browserAlreadyOpen = false))
        assertTrue(shouldEnableBrowserToolsForPrompt("点击第二个链接", browserAlreadyOpen = true))
    }
}
