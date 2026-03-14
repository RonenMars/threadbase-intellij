package com.claudehistory.ui.webview

import com.claudehistory.core.model.ConversationMeta
import com.claudehistory.core.model.MessageRole
import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.fixtures.BasePlatformTestCase

class ConversationEditorProviderTest : BasePlatformTestCase() {

    private val testMeta = ConversationMeta(
        id = "test-id-001",
        filePath = "/test/project/test-session-001.jsonl",
        projectPath = "/test/project",
        projectName = "test-project",
        sessionId = "test-session-001",
        sessionName = "test-session-001",
        timestamp = "2024-01-15T10:00:00Z",
        messageCount = 5,
        preview = "Test message",
        contentSnippet = "Test message content snippet",
        lastMessageSender = MessageRole.user,
        account = "default",
        model = "claude-3-5-sonnet"
    )

    private val otherMeta = ConversationMeta(
        id = "test-id-002",
        filePath = "/test/project/test-session-002.jsonl",
        projectPath = "/test/project",
        projectName = "test-project",
        sessionId = "test-session-002",
        sessionName = "test-session-002",
        timestamp = "2024-01-15T10:00:01Z",
        messageCount = 3,
        preview = "Another message",
        contentSnippet = "Another message content snippet",
        lastMessageSender = MessageRole.assistant,
        account = "default",
        model = "claude-3-5-sonnet"
    )

    override fun tearDown() {
        // Clear the virtual file cache to prevent cross-test pollution
        ConversationEditorProvider.virtualFileCache.clear()
        super.tearDown()
    }

    fun `test VIEW-01 editor provider accepts conversation file type`() {
        val provider = ConversationEditorProvider()
        val vf = LightVirtualFile("test.claude-conv", ConversationFileType.INSTANCE, "")
        assertTrue("Provider should accept ConversationFileType files", provider.accept(project, vf))
    }

    fun `test VIEW-01 editor provider rejects non-conversation file type`() {
        val provider = ConversationEditorProvider()
        val vf = LightVirtualFile("test.txt",
            com.intellij.openapi.fileTypes.PlainTextFileType.INSTANCE, "")
        assertFalse("Provider should reject non-ConversationFileType files", provider.accept(project, vf))
    }

    fun `test VIEW-01 getOrCreateVirtualFile returns same instance for same sessionId`() {
        // Call twice with same meta — must get same LightVirtualFile object (dedup)
        val vf1 = ConversationEditorProvider.getOrCreateVirtualFile(testMeta)
        val vf2 = ConversationEditorProvider.getOrCreateVirtualFile(testMeta)
        assertSame("Same sessionId must return identical LightVirtualFile instance", vf1, vf2)
    }

    fun `test VIEW-01 getOrCreateVirtualFile returns different instances for different sessionIds`() {
        val vf1 = ConversationEditorProvider.getOrCreateVirtualFile(testMeta)
        val vf2 = ConversationEditorProvider.getOrCreateVirtualFile(otherMeta)
        assertNotSame("Different sessionIds must return different LightVirtualFile instances", vf1, vf2)
    }

    fun `test VIEW-01 editor provider type id is correct`() {
        val provider = ConversationEditorProvider()
        assertEquals("claude-conversation-viewer", provider.editorTypeId)
    }
}
