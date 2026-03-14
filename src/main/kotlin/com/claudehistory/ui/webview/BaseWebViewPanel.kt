package com.claudehistory.ui.webview

import com.intellij.openapi.Disposable
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.util.Disposer
import com.intellij.ui.JBColor
import com.intellij.ui.jcef.JBCefBrowser
import com.intellij.ui.jcef.JBCefJSQuery
import com.intellij.ui.jcef.utils.JBCefStreamResourceHandler
import org.cef.browser.CefBrowser
import org.cef.browser.CefFrame
import org.cef.handler.CefLoadHandlerAdapter
import org.cef.handler.CefRequestHandlerAdapter
import org.cef.handler.CefResourceHandler
import org.cef.handler.CefResourceRequestHandler
import org.cef.handler.CefResourceRequestHandlerAdapter
import javax.swing.JComponent

/**
 * Abstract base panel for JCEF-based webview panels.
 *
 * Handles:
 * - JBCefBrowser construction and Disposer registration
 * - JBCefJSQuery creation with NPE protection (IJPL-186252)
 * - Resource handler setup for /index.html, /assets/main.js, /assets/main.css from classpath /webview/
 * - Bridge injection in CefLoadHandlerAdapter.onLoadEnd() only
 * - Theme detection via JBColor.isBright()
 * - sendToWebview(type, data) for Kotlin-to-JS messages
 *
 * Subclasses must implement handleWebviewMessage(messageJson: String).
 */
abstract class BaseWebViewPanel : Disposable {

    protected val browser: JBCefBrowser = JBCefBrowser()
    protected val toPluginQuery: JBCefJSQuery

    open val component: JComponent get() = browser.component

    init {
        // Create JSQuery wrapped in try/catch for IJPL-186252: NPE in out-of-process JCEF
        toPluginQuery = try {
            JBCefJSQuery.create(browser as com.intellij.ui.jcef.JBCefBrowserBase)
        } catch (e: Exception) {
            thisLogger().warn("JBCefJSQuery creation failed (IJPL-186252 NPE in OOP mode): ${e.message}")
            throw e
        }

        // Register Disposer chain immediately after creation
        Disposer.register(this, browser)
        Disposer.register(this, toPluginQuery)

        // Set up message handler: React → Kotlin
        toPluginQuery.addHandler { messageJson ->
            handleWebviewMessage(messageJson)
            null
        }

        setupResourceHandler()
        setupLoadHandler()
    }

    /**
     * Set up the resource handler to serve webview assets from classpath /webview/.
     * Handles: /index.html, /assets/main.js, /assets/main.css
     */
    private fun setupResourceHandler() {
        browser.jbCefClient.addRequestHandler(object : CefRequestHandlerAdapter() {
            override fun getResourceRequestHandler(
                browser: CefBrowser?,
                frame: CefFrame?,
                request: org.cef.network.CefRequest?,
                isNavigation: Boolean,
                isDownload: Boolean,
                requestInitiator: String?,
                disableDefaultHandling: org.cef.misc.BoolRef?
            ): CefResourceRequestHandler? {
                val url = request?.url ?: return null
                val urlPath = url.substringBefore("?")
                val (path, mimeType) = when {
                    urlPath.endsWith("/index.html") || urlPath.endsWith("/") ->
                        Pair("/webview/index.html", "text/html")
                    urlPath.contains("/assets/main.js") ->
                        Pair("/webview/assets/main.js", "application/javascript")
                    urlPath.contains("/assets/index.css") ->
                        Pair("/webview/assets/index.css", "text/css")
                    else -> return null
                }
                val stream = BaseWebViewPanel::class.java.getResourceAsStream(path) ?: return null
                // JBCefStreamResourceHandler implements CefResourceHandler (not CefResourceRequestHandler),
                // so wrap it in a CefResourceRequestHandlerAdapter.
                val streamHandler = JBCefStreamResourceHandler(stream, mimeType, this@BaseWebViewPanel)
                return object : CefResourceRequestHandlerAdapter() {
                    override fun getResourceHandler(
                        browser: CefBrowser?,
                        frame: CefFrame?,
                        request: org.cef.network.CefRequest?
                    ): CefResourceHandler = streamHandler
                }
            }
        }, browser.cefBrowser)
    }

    /**
     * Set up the load handler to inject the bridge after each page load.
     * Bridge injection ONLY happens in onLoadEnd() — never before.
     */
    private fun setupLoadHandler() {
        browser.jbCefClient.addLoadHandler(object : CefLoadHandlerAdapter() {
            override fun onLoadEnd(browser: CefBrowser?, frame: CefFrame?, httpStatusCode: Int) {
                if (frame?.isMain == true) {
                    thisLogger().info("BaseWebViewPanel: onLoadEnd fired, injecting bridge")
                    injectBridge()
                }
            }
        }, browser.cefBrowser)
    }

    /**
     * Inject the JS bridge after page load.
     *
     * Lazy bridge protocol:
     * - React's bridge.onMessage(cb) registers window.__pluginMessageCallback at app mount time,
     *   BEFORE Kotlin's onLoadEnd() fires.
     * - window.pluginBridge is set here so React's bridge.postMessage() can call it lazily.
     * - window.__sendToKotlin exposes the JBCefJSQuery invocation function for React to call Kotlin.
     */
    private fun injectBridge() {
        val theme = if (JBColor.isBright()) "light" else "dark"
        val js = """
            window.pluginBridge = {
                postMessage: function(type, data) {
                    if (window.__pluginMessageCallback) {
                        window.__pluginMessageCallback({ type: type, data: data });
                    }
                }
            };
            window.__sendToKotlin = function(json) { ${toPluginQuery.inject("json")} };
            document.documentElement.setAttribute('data-theme', '$theme');
            window.__sendToKotlin('{"type":"ready"}');
        """.trimIndent()
        browser.cefBrowser.executeJavaScript(js, browser.cefBrowser.url, 0)
    }

    /**
     * Send a message from Kotlin to the webview (React).
     * Calls window.pluginBridge.postMessage(type, data) in the browser.
     */
    fun sendToWebview(type: String, data: String) {
        val escapedData = data
            .replace("\\", "\\\\")
            .replace("`", "\\`")
            .replace("\${", "\\\${")   // prevent JS template-literal interpolation
        val js = "window.pluginBridge && window.pluginBridge.postMessage('$type', `$escapedData`);"
        browser.cefBrowser.executeJavaScript(js, browser.cefBrowser.url, 0)
    }

    /**
     * Handle an incoming message from the webview (React → Kotlin).
     * Subclasses implement the full message dispatch.
     */
    abstract fun handleWebviewMessage(messageJson: String)

    override fun dispose() {
        // Disposer chain handles browser and toPluginQuery
    }
}
