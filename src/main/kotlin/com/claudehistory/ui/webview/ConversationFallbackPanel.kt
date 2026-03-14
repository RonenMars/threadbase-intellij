package com.claudehistory.ui.webview

import com.claudehistory.core.export.ExportFormatter
import com.claudehistory.core.model.ExportFormat
import com.claudehistory.services.HistoryService
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.fileChooser.FileSaverDescriptor
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.components.JBLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.awt.BorderLayout
import java.awt.FlowLayout
import java.io.File
import javax.swing.JButton
import javax.swing.JPanel
import javax.swing.SwingConstants

class ConversationFallbackPanel(
    private val project: Project,
    private val conversationId: String
) : JPanel(BorderLayout()) {

    init {
        val label = JBLabel(
            "<html><center>" +
            "<h3>JCEF Not Available</h3>" +
            "<p>Rich conversation viewing requires JCEF support.</p>" +
            "<p>You can export this conversation instead.</p>" +
            "</center></html>"
        )
        label.horizontalAlignment = SwingConstants.CENTER
        add(label, BorderLayout.CENTER)

        val exportButton = JButton("Export as Markdown")
        exportButton.addActionListener {
            exportAsMarkdown()
        }
        val buttonPanel = JPanel(FlowLayout())
        buttonPanel.add(exportButton)
        add(buttonPanel, BorderLayout.SOUTH)
    }

    private fun exportAsMarkdown() {
        project.getService(CoroutineScope::class.java).launch {
            val conversation = HistoryService.getInstance(project)
                .loadConversation(conversationId) ?: return@launch
            val content = ExportFormatter.buildExportContent(conversation, ExportFormat.MARKDOWN)
            ApplicationManager.getApplication().invokeLater {
                val descriptor = FileSaverDescriptor(
                    "Export Conversation", "Save conversation as Markdown", "md"
                )
                val dialog = FileChooserFactory.getInstance()
                    .createSaveFileDialog(descriptor, project)
                val result = dialog.save(null as VirtualFile?, content.defaultFilename)
                result?.file?.let { File(it.path).writeText(content.content) }
            }
        }
    }
}
