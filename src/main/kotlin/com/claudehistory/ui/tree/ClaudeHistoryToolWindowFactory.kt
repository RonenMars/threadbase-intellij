package com.claudehistory.ui.tree

import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.intellij.ui.content.ContentFactory
import javax.swing.JLabel
import javax.swing.JPanel
import java.awt.BorderLayout

/**
 * Tool window factory stub for Phase 0 scaffolding.
 * Registers the "Claude History" tool window so it appears in the IDE sidebar.
 * Phase 4 will replace the stub panel with the full AsyncTreeModel-backed conversation tree.
 */
class ClaudeHistoryToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val panel = JPanel(BorderLayout())
        panel.add(JLabel("Claude History — loading..."), BorderLayout.CENTER)

        val content = ContentFactory.getInstance()
            .createContent(panel, "", false)
        toolWindow.contentManager.addContent(content)
    }
}
