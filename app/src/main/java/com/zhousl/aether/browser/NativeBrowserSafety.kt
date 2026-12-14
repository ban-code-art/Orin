package com.zhousl.aether.browser

import java.net.URI
import org.json.JSONObject

object NativeBrowserSafety {
    private val BlockedSchemes = setOf("javascript", "file", "content", "data", "intent", "tel", "mailto", "sms")
    private val PaymentHostKeywords = listOf(
        "checkout.stripe.com",
        "paypal.com",
        "alipay.com",
        "wx.tenpay.com",
        "pay.weixin.qq.com",
        "pay.google.com",
        "applepay",
        "cashier.",
    )
    private val PaymentPathKeywords = listOf(
        "/checkout",
        "/payment",
        "/pay/",
        "/order/pay",
        "/billing/pay",
    )

    fun normalizeBrowserUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        val lower = trimmed.lowercase()
        val colonIdx = lower.indexOf(':')
        val slashIdx = lower.indexOf('/')
        val hasScheme = colonIdx > 0 && (slashIdx < 0 || colonIdx < slashIdx)
        val candidate = if (hasScheme) {
            val scheme = lower.substring(0, colonIdx)
            if (scheme in BlockedSchemes) return null
            if (scheme != "http" && scheme != "https") return null
            trimmed
        } else if (trimmed.contains('.') && !trimmed.contains(' ')) {
            "https://$trimmed"
        } else {
            "https://www.bing.com/search?q=${java.net.URLEncoder.encode(trimmed, "UTF-8")}"
        }
        return runCatching {
            val uri = URI(candidate)
            if (uri.host.isNullOrBlank()) null else candidate
        }.getOrNull()
    }

    fun isSensitivePaymentUrl(url: String): Boolean {
        val lower = url.trim().lowercase()
        if (lower.isBlank()) return false
        val host = runCatching { URI(lower).host.orEmpty() }.getOrDefault("")
        val path = runCatching { URI(lower).path.orEmpty() }.getOrDefault("")
        if (PaymentHostKeywords.any { host.contains(it) }) return true
        if (PaymentPathKeywords.any { path.contains(it) }) return true
        return false
    }

    fun buildReadPageScript(): String = """
        (function() {
          try {
            var title = document.title || '';
            var url = window.location.href || '';
            var bodyClone = document.body ? document.body.cloneNode(true) : null;
            if (bodyClone) {
              var skip = bodyClone.querySelectorAll('script, style, noscript, svg');
              for (var s = 0; s < skip.length; s++) skip[s].remove();
            }
            var rawText = bodyClone ? (bodyClone.innerText || bodyClone.textContent || '') : '';
            var cleanText = rawText.replace(/\n{3,}/g, '\n\n').trim().slice(0, 6500);

            var nodes = document.querySelectorAll('a[href], button, input, textarea, select, [role="button"], [role="link"]');
            var elements = [];
            var nextId = 1;
            for (var i = 0; i < nodes.length && elements.length < 40; i++) {
              var el = nodes[i];
              var rect = el.getBoundingClientRect();
              if (rect.width < 6 || rect.height < 6) continue;
              if (rect.bottom < -200 || rect.top > window.innerHeight + 600) continue;
              var style = window.getComputedStyle(el);
              if (style.visibility === 'hidden' || style.display === 'none' || style.opacity === '0') continue;
              el.setAttribute('data-aether-id', String(nextId));
              var tag = el.tagName.toLowerCase();
              var inputType = (el.getAttribute('type') || '').toLowerCase();
              var label = (el.innerText || el.getAttribute('aria-label') || el.getAttribute('placeholder') || el.getAttribute('title') || el.value || '').replace(/\s+/g, ' ').trim().slice(0, 80);
              if (!label && tag === 'a') label = (el.getAttribute('href') || '').slice(0, 60);
              if (!label && tag !== 'input' && tag !== 'textarea') continue;
              elements.push({
                id: nextId,
                tag: tag,
                inputType: inputType,
                label: label || (tag + (inputType ? ':' + inputType : '')),
                href: tag === 'a' ? (el.href || '').slice(0, 140) : ''
              });
              nextId++;
            }
            return JSON.stringify({
              ok: true,
              title: title,
              url: url,
              scrollY: Math.round(window.scrollY || 0),
              scrollHeight: Math.round(document.documentElement.scrollHeight || 0),
              text: cleanText,
              elements: elements
            });
          } catch (e) {
            return JSON.stringify({ ok: false, error: String(e) });
          }
        })();
    """.trimIndent()

    fun buildClickElementScript(elementId: Int): String = """
        (function() {
          try {
            var el = document.querySelector('[data-aether-id="$elementId"]');
            if (!el) return JSON.stringify({ ok: false, error: 'Element #$elementId not found. Call browser_read_page first.' });
            var tag = el.tagName.toLowerCase();
            var type = (el.getAttribute('type') || '').toLowerCase();
            if (tag === 'input' && type === 'password') {
              return JSON.stringify({ ok: false, sensitive: 'password', error: 'Refused to interact with password field.' });
            }
            el.scrollIntoView({ behavior: 'smooth', block: 'center' });
            var prevOutline = el.style.outline;
            var prevShadow = el.style.boxShadow;
            el.style.outline = '3px solid #3B82F6';
            el.style.boxShadow = '0 0 0 6px rgba(59,130,246,0.28)';
            setTimeout(function() {
              el.style.outline = prevOutline;
              el.style.boxShadow = prevShadow;
            }, 650);
            var label = (el.innerText || el.getAttribute('aria-label') || el.getAttribute('placeholder') || tag).replace(/\s+/g, ' ').trim().slice(0, 60);
            el.click();
            return JSON.stringify({ ok: true, label: label, url: window.location.href });
          } catch (e) {
            return JSON.stringify({ ok: false, error: String(e) });
          }
        })();
    """.trimIndent()

    fun buildTypeElementScript(
        elementId: Int,
        text: String,
        submit: Boolean,
    ): String {
        val quotedText = JSONObject.quote(text)
        return """
            (function() {
              try {
                var el = document.querySelector('[data-aether-id="$elementId"]');
                if (!el) return JSON.stringify({ ok: false, error: 'Element #$elementId not found. Call browser_read_page first.' });
                var type = (el.getAttribute('type') || '').toLowerCase();
                if (type === 'password') {
                  return JSON.stringify({ ok: false, sensitive: 'password', error: 'Password fields require manual user entry.' });
                }
                el.scrollIntoView({ behavior: 'smooth', block: 'center' });
                var prevOutline = el.style.outline;
                el.style.outline = '3px solid #3B82F6';
                setTimeout(function() { el.style.outline = prevOutline; }, 700);
                el.focus();
                var proto = el.tagName.toLowerCase() === 'textarea'
                  ? window.HTMLTextAreaElement.prototype
                  : window.HTMLInputElement.prototype;
                var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                if (setter && setter.set) {
                  setter.set.call(el, $quotedText);
                } else {
                  el.value = $quotedText;
                }
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                if (${if (submit) "true" else "false"}) {
                  if (el.form) {
                    if (el.form.requestSubmit) el.form.requestSubmit();
                    else el.form.submit();
                  } else {
                    el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true }));
                    el.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true }));
                  }
                }
                return JSON.stringify({ ok: true, submitted: ${if (submit) "true" else "false"}, url: window.location.href });
              } catch (e) {
                return JSON.stringify({ ok: false, error: String(e) });
              }
            })();
        """.trimIndent()
    }

    fun buildScrollScript(direction: String): String {
        val normalized = direction.trim().lowercase()
        val scrollExpr = when (normalized) {
            "up" -> "window.scrollBy({ top: -Math.round(window.innerHeight * 0.75), behavior: 'smooth' });"
            "top" -> "window.scrollTo({ top: 0, behavior: 'smooth' });"
            "bottom" -> "window.scrollTo({ top: document.documentElement.scrollHeight, behavior: 'smooth' });"
            else -> "window.scrollBy({ top: Math.round(window.innerHeight * 0.75), behavior: 'smooth' });"
        }
        return """
            (function() {
              try {
                $scrollExpr
                return JSON.stringify({
                  ok: true,
                  scrollY: Math.round(window.scrollY || 0),
                  scrollHeight: Math.round(document.documentElement.scrollHeight || 0),
                  viewportHeight: Math.round(window.innerHeight || 0)
                });
              } catch (e) {
                return JSON.stringify({ ok: false, error: String(e) });
              }
            })();
        """.trimIndent()
    }

    /**
     * Unescapes the JSON string returned by Android WebView.evaluateJavascript.
     */
    fun decodeJsEvalString(rawResult: String?): JSONObject? {
        if (rawResult.isNullOrBlank() || rawResult == "null") return null
        return runCatching {
            val unwrapped = if (rawResult.startsWith("\"") && rawResult.endsWith("\"")) {
                JSONObject("""{"v":$rawResult}""").getString("v")
            } else {
                rawResult
            }
            JSONObject(unwrapped)
        }.getOrNull()
    }
}
