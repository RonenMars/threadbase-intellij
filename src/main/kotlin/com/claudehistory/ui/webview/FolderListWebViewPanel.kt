package com.claudehistory.ui.webview

import com.claudehistory.core.filters.FilterOptions
import com.claudehistory.services.HistoryService
import com.claudehistory.services.HistorySettings
import com.claudehistory.terminal.TerminalManager
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.ui.JBColor
import com.intellij.ui.components.JBLoadingPanel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.awt.BorderLayout
import javax.swing.JComponent

class FolderListWebViewPanel(
    private val project: Project,
    private val folderPath: String
) : BaseWebViewPanel() {

    @Serializable
    private data class FolderListEntry(
        val meta: com.claudehistory.core.model.ConversationMeta,
        val isActive: Boolean
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loadingPanel = JBLoadingPanel(BorderLayout(), this)

    override val component: JComponent get() = loadingPanel

    init {
        Disposer.register(this) { scope.cancel() }
        loadingPanel.add(browser.component, BorderLayout.CENTER)
        loadingPanel.startLoading()
        val theme = if (JBColor.isBright()) "light" else "dark"
        browser.loadURL("http://localhost/index.html?view=folder-list&theme=$theme")
    }

    override fun handleWebviewMessage(messageJson: String) {
        thisLogger().info("FolderListWebViewPanel: received message: $messageJson")
        try {
            val obj = json.parseToJsonElement(messageJson).jsonObject
            val type = obj["type"]?.jsonPrimitive?.content ?: return

            when (type) {
                "ready" -> loadFolderData()
                "openConversation" -> {
                    val sessionId = obj["sessionId"]?.jsonPrimitive?.content ?: return
                    openConversationById(sessionId)
                }
                else -> {
                    thisLogger().debug("FolderListWebViewPanel: unknown message type '$type'")
                }
            }
        } catch (e: Exception) {
            thisLogger().warn("FolderListWebViewPanel: failed to handle message: $messageJson", e)
        }
    }

    private fun loadFolderData() {
        thisLogger().info("FolderListWebViewPanel: loadFolderData() called for $folderPath")
        scope.launch {
            try {
                val service = HistoryService.getInstance(project)
                service.ensureInitialized()
                val settings = HistorySettings.getInstance()
                val allMeta = service.getFilteredMeta(FilterOptions(dateRange = settings.dateRange, sortBy = settings.sortOption))
                val folderMeta = allMeta.filter { meta ->
                    val normalized = meta.projectPath.trimStart('/')
                    normalized == folderPath || normalized.startsWith("$folderPath/")
                }
                val entries = folderMeta.map { meta ->
                    FolderListEntry(meta, TerminalManager.getInstance(project).isSessionActive(meta.sessionId))
                }
                val payload = json.encodeToString(ListSerializer(FolderListEntry.serializer()), entries)
                ApplicationManager.getApplication().invokeLater {
                    loadingPanel.stopLoading()
                    sendToWebview("loadFolderList", payload)
                }
            } catch (e: Exception) {
                thisLogger().warn("FolderListWebViewPanel: failed to load folder data for $folderPath", e)
            }
        }
    }

    private fun openConversationById(sessionId: String) {
        scope.launch {
            try {
                val service = HistoryService.getInstance(project)
                val meta = service.getAllMeta().find { it.sessionId == sessionId } ?: run {
                    thisLogger().warn("FolderListWebViewPanel: no meta found for sessionId=$sessionId")
                    return@launch
                }
                val virtualFile = ConversationEditorProvider.getOrCreateVirtualFile(meta)
                ApplicationManager.getApplication().invokeLater {
                    FileEditorManager.getInstance(project).openFile(virtualFile, true)
                }
            } catch (e: Exception) {
                thisLogger().warn("FolderListWebViewPanel: failed to open conversation $sessionId", e)
            }
        }
    }
}
