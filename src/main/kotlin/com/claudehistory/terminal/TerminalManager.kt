package com.claudehistory.terminal

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.EDT
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.plugins.terminal.TerminalToolWindowManager
import java.awt.datatransfer.StringSelection
import java.util.concurrent.ConcurrentHashMap

@Service(Service.Level.PROJECT)
class TerminalManager(
    private val project: Project,
    private val cs: CoroutineScope
) : Disposable {

    private val activeSessions = ConcurrentHashMap<String, String>()  // sessionId -> tabName

    fun resumeSession(sessionId: String, projectPath: String?, account: String? = null) {
        cs.launch(Dispatchers.EDT) {
            val tabName = "Claude: ${sessionId.take(8)}"
            val workingDir = projectPath?.takeIf { it.isNotBlank() } ?: project.basePath

            try {
                val manager = TerminalToolWindowManager.getInstance(project)
                val widget = manager.createShellWidget(workingDir, tabName, true, true)

                delay(500)

                val command = buildResumeCommand(sessionId, account)
                widget.sendCommandToExecute(command)

                activeSessions[sessionId] = tabName
            } catch (e: Exception) {
                thisLogger().warn("TerminalManager: failed to create terminal, falling back to clipboard", e)
                val command = buildResumeCommand(sessionId, account)
                ApplicationManager.getApplication().invokeLater {
                    CopyPasteManager.getInstance().setContents(StringSelection(command))
                    Messages.showInfoMessage(
                        project,
                        "Could not open terminal automatically.\n\nCommand copied to clipboard:\n$command",
                        "Resume in Terminal"
                    )
                }
            }
        }
    }

    internal fun buildResumeCommand(sessionId: String, account: String?): String {
        val parts = mutableListOf("claude", "--resume", sessionId)
        if (!account.isNullOrBlank()) {
            parts.addAll(listOf("--account", account))
        }
        return parts.joinToString(" ")
    }

    fun isSessionActive(sessionId: String): Boolean = activeSessions.containsKey(sessionId)

    fun getActiveSessions(): Map<String, String> = activeSessions.toMap()

    override fun dispose() {
        activeSessions.clear()
    }

    companion object {
        fun getInstance(project: Project): TerminalManager = project.service()
    }
}
