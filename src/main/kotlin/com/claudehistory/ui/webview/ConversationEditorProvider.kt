package com.claudehistory.ui.webview

import com.claudehistory.core.model.ConversationMeta
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorPolicy
import com.intellij.openapi.fileEditor.FileEditorProvider
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.LightVirtualFile
import java.util.concurrent.ConcurrentHashMap

class ConversationEditorProvider : FileEditorProvider, DumbAware {

    companion object {
        // Cache LightVirtualFile instances by conversation ID to prevent duplicate tabs (Pitfall 6)
        internal val virtualFileCache = ConcurrentHashMap<String, LightVirtualFile>()

        fun getOrCreateVirtualFile(meta: ConversationMeta): LightVirtualFile {
            return virtualFileCache.getOrPut(meta.sessionId) {
                LightVirtualFile(
                    "${meta.sessionId}.claude-conv",
                    ConversationFileType.INSTANCE,
                    ""
                )
            }
        }
    }

    override fun accept(project: Project, file: VirtualFile): Boolean {
        return file.fileType is ConversationFileType
    }

    override fun createEditor(project: Project, file: VirtualFile): FileEditor {
        val conversationId = file.nameWithoutExtension
        return ConversationFileEditor(project, file, conversationId)
    }

    override fun getEditorTypeId(): String = "claude-conversation-viewer"
    override fun getPolicy(): FileEditorPolicy = FileEditorPolicy.HIDE_DEFAULT_EDITOR
}
