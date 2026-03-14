package com.claudehistory.ui.webview

import com.intellij.icons.AllIcons
import com.intellij.openapi.fileTypes.FileType
import javax.swing.Icon

class FolderListFileType : FileType {
    companion object {
        @JvmField
        val INSTANCE = FolderListFileType()
    }
    override fun getName(): String = "Claude Folder List"
    override fun getDescription(): String = "Claude folder conversation list"
    override fun getDefaultExtension(): String = "claude-folder"
    override fun getIcon(): Icon? = AllIcons.Nodes.Folder
    override fun isBinary(): Boolean = false
}
