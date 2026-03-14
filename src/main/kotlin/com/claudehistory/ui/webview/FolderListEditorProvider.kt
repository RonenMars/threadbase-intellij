package com.claudehistory.ui.webview

import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.fileEditor.FileEditorPolicy
import com.intellij.openapi.fileEditor.FileEditorProvider
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.testFramework.LightVirtualFile
import java.util.concurrent.ConcurrentHashMap

class FolderListEditorProvider : FileEditorProvider, DumbAware {

    companion object {
        // Cache LightVirtualFile instances by folderPath to prevent duplicate tabs (Pitfall 6)
        internal val virtualFileCache = ConcurrentHashMap<String, LightVirtualFile>()

        fun getOrCreateVirtualFile(folderPath: String): LightVirtualFile {
            return virtualFileCache.getOrPut(folderPath) {
                val safeName = folderPath.replace("/", "_").trimStart('_')
                LightVirtualFile("$safeName.claude-folder", FolderListFileType.INSTANCE, folderPath)
            }
        }
    }

    override fun accept(project: Project, file: VirtualFile): Boolean {
        return file.fileType is FolderListFileType
    }

    override fun createEditor(project: Project, file: VirtualFile): FileEditor {
        val folderPath = (file as? LightVirtualFile)?.content?.toString() ?: file.nameWithoutExtension
        return FolderListFileEditor(project, file, folderPath)
    }

    override fun getEditorTypeId(): String = "claude-folder-list-viewer"
    override fun getPolicy(): FileEditorPolicy = FileEditorPolicy.HIDE_DEFAULT_EDITOR
}
