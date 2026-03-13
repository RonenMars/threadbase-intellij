package com.claudehistory.core

import com.claudehistory.core.export.ExportFormatter
import com.claudehistory.core.model.Conversation
import com.claudehistory.core.model.ConversationMessage
import com.claudehistory.core.model.ExportFormat
import com.claudehistory.core.model.MessageRole
import kotlinx.serialization.json.Json
import kotlinx.serialization.decodeFromString
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.BeforeEach

class ExportFormatterTest {

    private lateinit var conversation: Conversation

    @BeforeEach
    fun setUp() {
        conversation = Conversation(
            id = "path/to/file.jsonl",
            filePath = "path/to/file.jsonl",
            projectPath = "/Users/test/myproject",
            projectName = "test/myproject",
            sessionId = "sess-abc123",
            sessionName = "test-session",
            messages = listOf(
                ConversationMessage(
                    type = MessageRole.user,
                    content = "Hello Claude",
                    timestamp = "2025-01-15T10:00:00.000Z"
                ),
                ConversationMessage(
                    type = MessageRole.assistant,
                    content = "Hi! How can I help?",
                    timestamp = "2025-01-15T10:00:05.000Z"
                )
            ),
            fullText = "Hello Claude Hi! How can I help?",
            timestamp = "2025-01-15T10:00:05.000Z",
            messageCount = 2,
            account = "default"
        )
    }

    @Test
    fun `Markdown output starts with Conversation Export`() {
        val result = ExportFormatter.buildExportContent(conversation, ExportFormat.MARKDOWN)
        assertTrue(result.content.startsWith("# Conversation Export"), "Should start with '# Conversation Export'")
    }

    @Test
    fun `Markdown output contains You and Claude role headers`() {
        val result = ExportFormatter.buildExportContent(conversation, ExportFormat.MARKDOWN)
        assertTrue(result.content.contains("## You"), "Should contain '## You'")
        assertTrue(result.content.contains("## Claude"), "Should contain '## Claude'")
    }

    @Test
    fun `Markdown output contains session ID and project name`() {
        val result = ExportFormatter.buildExportContent(conversation, ExportFormat.MARKDOWN)
        assertTrue(result.content.contains("sess-abc123"), "Should contain session ID")
        assertTrue(result.content.contains("test/myproject"), "Should contain project name")
    }

    @Test
    fun `Plain text output starts with CONVERSATION EXPORT`() {
        val result = ExportFormatter.buildExportContent(conversation, ExportFormat.TEXT)
        assertTrue(result.content.startsWith("CONVERSATION EXPORT"), "Should start with 'CONVERSATION EXPORT'")
    }

    @Test
    fun `Plain text output contains You and Claude role labels`() {
        val result = ExportFormatter.buildExportContent(conversation, ExportFormat.TEXT)
        assertTrue(result.content.contains("[You]"), "Should contain '[You]'")
        assertTrue(result.content.contains("[Claude]"), "Should contain '[Claude]'")
    }

    @Test
    fun `JSON output is valid JSON that can be parsed back`() {
        val result = ExportFormatter.buildExportContent(conversation, ExportFormat.JSON)
        val parsed = Json.decodeFromString<Conversation>(result.content)
        assertEquals(conversation.sessionId, parsed.sessionId)
        assertEquals(conversation.messageCount, parsed.messageCount)
    }

    @Test
    fun `JSON output contains the session ID`() {
        val result = ExportFormatter.buildExportContent(conversation, ExportFormat.JSON)
        assertTrue(result.content.contains("sess-abc123"), "JSON should contain session ID")
    }

    @Test
    fun `defaultFilename for markdown is conversation-first8 md`() {
        val result = ExportFormatter.buildExportContent(conversation, ExportFormat.MARKDOWN)
        // sessionId = "sess-abc123", take(8) = "sess-abc"
        assertEquals("conversation-sess-abc.md", result.defaultFilename)
    }

    @Test
    fun `defaultFilename for JSON is conversation-first8 json`() {
        val result = ExportFormatter.buildExportContent(conversation, ExportFormat.JSON)
        assertEquals("conversation-sess-abc.json", result.defaultFilename)
    }

    @Test
    fun `defaultFilename for text is conversation-first8 txt`() {
        val result = ExportFormatter.buildExportContent(conversation, ExportFormat.TEXT)
        assertEquals("conversation-sess-abc.txt", result.defaultFilename)
    }
}
