package com.claudehistory.ui.webview

import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorState
import com.intellij.openapi.fileEditor.FileEditorStateLevel
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.util.UserDataHolderBase
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.ui.jcef.JBCefApp
import java.beans.PropertyChangeListener
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.SwingConstants

class FolderListFileEditor(
    private val project: Project,
    private val file: VirtualFile,
    private val folderPath: String
) : FileEditor, UserDataHolderBase() {

    // Check JCEF availability at construction time (Pitfall 5)
    private val panel: JComponent = if (JBCefApp.isSupported()) {
        FolderListWebViewPanel(project, folderPath).also { panel ->
            Disposer.register(this, panel)
        }.component
    } else {
        JLabel("JCEF unavailable. Cannot display folder list.", SwingConstants.CENTER)
    }

    override fun getComponent(): JComponent = panel
    override fun getPreferredFocusedComponent(): JComponent = panel
    override fun getName(): String = "Folder: ${folderPath.substringAfterLast('/')}"
    override fun isValid(): Boolean = true
    override fun isModified(): Boolean = false
    override fun addPropertyChangeListener(listener: PropertyChangeListener) {}
    override fun removePropertyChangeListener(listener: PropertyChangeListener) {}
    override fun getState(level: FileEditorStateLevel): FileEditorState = FileEditorState.INSTANCE
    override fun setState(state: FileEditorState) {}
    override fun dispose() {
        // Disposer chain handles FolderListWebViewPanel if registered
    }
    override fun getFile(): VirtualFile = file
}
