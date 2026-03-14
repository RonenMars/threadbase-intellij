package com.claudehistory.ui.webview

import com.intellij.openapi.fileTypes.FileType
import javax.swing.Icon

class ConversationFileType : FileType {
    companion object {
        @JvmField
        val INSTANCE = ConversationFileType()
    }
    override fun getName(): String = "Claude Conversation"
    override fun getDescription(): String = "Claude conversation history"
    override fun getDefaultExtension(): String = "claude-conv"
    override fun getIcon(): Icon? = null
    override fun isBinary(): Boolean = false
}
