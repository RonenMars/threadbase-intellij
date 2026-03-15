package com.claudehistory.ui.webview

import com.claudehistory.core.export.ExportFormatter
import com.claudehistory.core.model.ExportFormat
import com.claudehistory.core.profiles.ProfileManager
import com.claudehistory.services.HistoryService
import com.claudehistory.terminal.TerminalManager
import com.intellij.ide.BrowserUtil
import com.intellij.openapi.application.ApplicationManager
import com.intellij.ui.components.JBLoadingPanel
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.fileChooser.FileSaverDescriptor
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.ui.JBColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.awt.BorderLayout
import java.awt.datatransfer.StringSelection
import javax.swing.JComponent
import java.io.File

/**
 * Conversation-specific webview panel extending BaseWebViewPanel.
 * Handles all 5 bridge message types dispatched from the React webview.
 */
class ConversationWebViewPanel(
    private val project: Project,
    private val conversationId: String
) : BaseWebViewPanel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loadingPanel = JBLoadingPanel(BorderLayout(), this)

    override val component: JComponent get() = loadingPanel

    init {
        Disposer.register(this) { scope.cancel() }
        loadingPanel.add(browser.component, BorderLayout.CENTER)
        loadingPanel.startLoading()
        val theme = if (JBColor.isBright()) "light" else "dark"
        browser.loadURL("http://localhost/index.html?theme=$theme")
    }

    /**
     * Dispatch incoming webview messages to the appropriate handler.
     * Message format: { "type": "...", ... }
     */
    override fun handleWebviewMessage(messageJson: String) {
        thisLogger().info("ConversationWebViewPanel: received message: $messageJson")
        try {
            val obj = json.parseToJsonElement(messageJson).jsonObject
            val type = obj["type"]?.jsonPrimitive?.content ?: return

            when (type) {
                "ready" -> loadConversationData()
                "copyMessage" -> {
                    val content = obj["content"]?.jsonPrimitive?.content ?: ""
                    CopyPasteManager.getInstance().setContents(StringSelection(content))
                }
                "exportConversation" -> {
                    val format = obj["format"]?.jsonPrimitive?.content ?: "MARKDOWN"
                    exportConversation(ExportFormat.valueOf(format.uppercase()))
                }
                "openExternal" -> {
                    val url = obj["url"]?.jsonPrimitive?.content ?: return
                    BrowserUtil.browse(url)
                }
                "continueChat" -> {
                    val sessionId = obj["sessionId"]?.jsonPrimitive?.content ?: return
                    val projectPath = obj["projectPath"]?.jsonPrimitive?.content
                    val account = HistoryService.getInstance(project).getAllMeta()
                        .find { it.sessionId == sessionId }?.account ?: ""
                    val profiles = ProfileManager.loadSharedProfiles()
                    val configDir = ProfileManager.resolveConfigDir(profiles, account)
                    TerminalManager.getInstance(project).resumeSession(sessionId, projectPath, configDir)
                }
                else -> {
                    thisLogger().debug("ConversationWebViewPanel: unknown message type '$type'")
                }
            }
        } catch (e: Exception) {
            thisLogger().warn("ConversationWebViewPanel: failed to handle message: $messageJson", e)
        }
    }

    /**
     * Load conversation data from HistoryService and send it to the webview.
     */
    private fun loadConversationData() {
        thisLogger().info("ConversationWebViewPanel: loadConversationData() called for $conversationId")
        scope.launch {
            try {
                val conversation = HistoryService.getInstance(project).loadConversation(conversationId)
                    ?: run {
                        thisLogger().warn("ConversationWebViewPanel: loadConversation returned null for $conversationId")
                        return@launch
                    }
                thisLogger().info("ConversationWebViewPanel: conversation loaded, sending to webview")
                val conversationJson = json.encodeToString(conversation)
                ApplicationManager.getApplication().invokeLater {
                    loadingPanel.stopLoading()
                    sendToWebview("loadConversation", conversationJson)
                }
            } catch (e: Exception) {
                thisLogger().warn("ConversationWebViewPanel: failed to load conversation $conversationId", e)
            }
        }
    }

    /**
     * Export the conversation in the requested format, showing a file save dialog.
     */
    private fun exportConversation(format: ExportFormat) {
        scope.launch {
            try {
                val conversation = HistoryService.getInstance(project).loadConversation(conversationId)
                    ?: return@launch
                val content = ExportFormatter.buildExportContent(conversation, format)
                ApplicationManager.getApplication().invokeLater {
                    val descriptor = FileSaverDescriptor(
                        "Export Conversation",
                        "Save conversation as ${format.name.lowercase()}",
                        content.extension
                    )
                    val dialog = FileChooserFactory.getInstance().createSaveFileDialog(descriptor, project)
                    val result = dialog.save(null as com.intellij.openapi.vfs.VirtualFile?, content.defaultFilename)
                    result?.file?.let { File(it.path).writeText(content.content) }
                }
            } catch (e: Exception) {
                thisLogger().warn("ConversationWebViewPanel: failed to export conversation $conversationId", e)
            }
        }
    }
}
