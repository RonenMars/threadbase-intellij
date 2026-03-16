package com.claudehistory.ui.webview

import com.claudehistory.core.export.ExportFormatter
import com.claudehistory.core.model.ExportFormat
import com.claudehistory.core.profiles.ProfileManager
import com.claudehistory.services.HistoryService
import com.claudehistory.terminal.TerminalManager
import com.intellij.icons.AllIcons
import com.intellij.ide.BrowserUtil
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.application.ApplicationManager
import com.intellij.ui.components.JBLoadingPanel
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.fileChooser.FileSaverDescriptor
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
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
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.SwingConstants
import java.io.File

/**
 * Conversation-specific webview panel extending BaseWebViewPanel.
 * Handles bridge message types and provides Prev/Next message navigation toolbar.
 */
class ConversationWebViewPanel(
    private val project: Project,
    private val conversationId: String
) : BaseWebViewPanel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loadingPanel = JBLoadingPanel(BorderLayout(), this)

    // Navigation state — updated once conversation loads
    private var messageCount = 0
    private var currentIndex = 0  // 0-based

    // Navigation label: "1 / 47" — clicking opens jump dialog
    private val navLabel = JLabel("", SwingConstants.CENTER).also { label ->
        label.font = label.font.deriveFont(label.font.size2D * 0.9f)
        label.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (messageCount <= 0) return
                val input = Messages.showInputDialog(
                    project,
                    "Go to message (1–$messageCount):",
                    "Jump to Message",
                    Messages.getQuestionIcon(),
                    "${currentIndex + 1}",
                    null
                ) ?: return
                val target = input.trim().toIntOrNull() ?: return
                if (target < 1 || target > messageCount) return
                navigateTo(target - 1)
            }
        })
    }

    override val component: JComponent get() = loadingPanel

    init {
        Disposer.register(this) { scope.cancel() }

        // Build Prev/Next navigation toolbar
        val navGroup = DefaultActionGroup()
        navGroup.add(object : AnAction("Previous Message", "Go to previous message", AllIcons.Actions.Back) {
            override fun getActionUpdateThread() = ActionUpdateThread.BGT
            override fun update(e: AnActionEvent) {
                e.presentation.isEnabled = messageCount > 0 && currentIndex > 0
            }
            override fun actionPerformed(e: AnActionEvent) {
                if (currentIndex > 0) navigateTo(currentIndex - 1)
            }
        })
        navGroup.add(object : AnAction("Next Message", "Go to next message", AllIcons.Actions.Forward) {
            override fun getActionUpdateThread() = ActionUpdateThread.BGT
            override fun update(e: AnActionEvent) {
                e.presentation.isEnabled = messageCount > 0 && currentIndex < messageCount - 1
            }
            override fun actionPerformed(e: AnActionEvent) {
                if (currentIndex < messageCount - 1) navigateTo(currentIndex + 1)
            }
        })
        val navToolbar = ActionManager.getInstance()
            .createActionToolbar("ClaudeHistoryNav", navGroup, true)
        navToolbar.targetComponent = loadingPanel

        val navPanel = javax.swing.JPanel(BorderLayout())
        navPanel.add(navToolbar.component, BorderLayout.WEST)
        navPanel.add(navLabel, BorderLayout.CENTER)

        loadingPanel.add(navPanel, BorderLayout.NORTH)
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
     * Navigate to a message by 0-based index.
     * Updates currentIndex, refreshes the label, and sends the navigate message to the webview.
     */
    internal fun navigateTo(index: Int) {
        currentIndex = index.coerceIn(0, (messageCount - 1).coerceAtLeast(0))
        ApplicationManager.getApplication().invokeLater {
            updateNavLabel()
        }
        // Send navigate command to React webview
        val js = "window.pluginBridge && window.pluginBridge.postMessage('navigate', '${currentIndex}');"
        browser.cefBrowser.executeJavaScript(js, browser.cefBrowser.url, 0)
    }

    private fun updateNavLabel() {
        navLabel.text = if (messageCount > 0) "${currentIndex + 1} / $messageCount" else ""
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
                    messageCount = conversation.messageCount
                    currentIndex = 0
                    updateNavLabel()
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
