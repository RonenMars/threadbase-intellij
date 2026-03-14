package com.claudehistory.ui.tree

import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory

/**
 * Tool window factory for the "Claude History" sidebar.
 *
 * Implements DumbAware so the panel is visible and usable even while the IDE is indexing.
 * Creates a ConversationTreePanel backed by AsyncTreeModel and triggers initial data load.
 */
class ClaudeHistoryToolWindowFactory : ToolWindowFactory, DumbAware {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val panel = ConversationTreePanel(project, toolWindow.disposable)

        val content = toolWindow.contentManager.factory.createContent(panel, "", false)
        content.isCloseable = false
        toolWindow.contentManager.addContent(content)

        // Kick off background data load after the content is wired into the tool window
        panel.startLoading()
        panel.loadData()
    }
}
