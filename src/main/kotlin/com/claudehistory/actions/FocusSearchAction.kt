package com.claudehistory.actions

import com.claudehistory.ui.tree.ConversationTreePanel
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.wm.ToolWindowManager

/**
 * Action that focuses the search field in the Claude History tool window.
 * Registered with keyboard shortcut Ctrl+Shift+H.
 *
 * Looks up the "Claude History" tool window, activates it if hidden,
 * then calls ConversationTreePanel.focusSearch().
 */
class FocusSearchAction : AnAction() {

    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        ApplicationManager.getApplication().invokeLater {
            val toolWindowManager = ToolWindowManager.getInstance(project)
            val toolWindow = toolWindowManager.getToolWindow("Claude History") ?: return@invokeLater
            if (!toolWindow.isVisible) {
                toolWindow.activate(null)
            }
            // Walk the content manager to find the ConversationTreePanel
            val contentManager = toolWindow.contentManager
            for (i in 0 until contentManager.contentCount) {
                val component = contentManager.getContent(i)?.component
                if (component is ConversationTreePanel) {
                    component.focusSearch()
                    break
                }
            }
        }
    }
}
