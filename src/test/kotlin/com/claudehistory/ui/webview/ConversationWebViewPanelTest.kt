package com.claudehistory.ui.webview

import org.junit.Ignore
import org.junit.Test

class ConversationWebViewPanelTest {

    @Test
    @Ignore("Wave 0 stub — implement after Plan 05-01 creates ConversationWebViewPanel")
    fun `VIEW-07 copyMessage handler calls CopyPasteManager`() {
        // TODO: invoke handleWebviewMessage with type=copyMessage, assert CopyPasteManager.getInstance().setContents called
    }

    @Test
    @Ignore("Wave 0 stub — implement after Plan 05-01 creates ConversationWebViewPanel")
    fun `VIEW-09 openExternal handler calls BrowserUtil browse`() {
        // TODO: invoke handleWebviewMessage with type=openExternal url, assert BrowserUtil.browse(url) called
    }

    @Test
    @Ignore("Wave 0 stub — implement after Plan 05-01 creates ConversationWebViewPanel")
    fun `VIEW-10 continueChat handler invokes TerminalManager stub`() {
        // TODO: invoke handleWebviewMessage with type=continueChat sessionId, assert TerminalManager.resumeSession called
    }

    @Test
    @Ignore("Wave 0 stub — implement after Plan 05-01 creates ConversationWebViewPanel")
    fun `VIEW-11 injectBridge includes data-theme attribute`() {
        // TODO: assert injected JS contains data-theme=dark or data-theme=light based on JBColor.isBright()
    }
}
