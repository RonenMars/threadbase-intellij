package com.claudehistory.core

import com.claudehistory.core.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ModelTest {

    private val json = Json { encodeDefaults = false; ignoreUnknownKeys = true }

    @Test
    fun `conversationMeta serializes and deserializes correctly`() {
        val meta = ConversationMeta(
            id = "/path/to/conversation.jsonl",
            filePath = "/path/to/conversation.jsonl",
            projectPath = "/Users/dev/myproject",
            projectName = "dev/myproject",
            sessionId = "sess-abc123",
            sessionName = "my-session",
            timestamp = "2024-01-01T10:00:00Z",
            messageCount = 5,
            preview = "Hello, can you help me with this code?",
            contentSnippet = "Hello, can you help me with this code? Sure, I can help.",
            lastMessageSender = MessageRole.assistant,
            account = "profile-1"
        )
        val encoded = json.encodeToString(meta)
        val decoded = json.decodeFromString<ConversationMeta>(encoded)
        assertEquals(meta.id, decoded.id)
        assertEquals(meta.filePath, decoded.filePath)
        assertEquals(meta.projectPath, decoded.projectPath)
        assertEquals(meta.projectName, decoded.projectName)
        assertEquals(meta.sessionId, decoded.sessionId)
        assertEquals(meta.sessionName, decoded.sessionName)
        assertEquals(meta.timestamp, decoded.timestamp)
        assertEquals(meta.messageCount, decoded.messageCount)
        assertEquals(meta.preview, decoded.preview)
        assertEquals(meta.contentSnippet, decoded.contentSnippet)
        assertEquals(meta.lastMessageSender, decoded.lastMessageSender)
        assertEquals(meta.account, decoded.account)
    }

    @Test
    fun `conversation with messages round-trips`() {
        val msg1 = ConversationMessage(
            type = MessageRole.user,
            content = "Can you help me?",
            timestamp = "2024-01-01T10:00:00Z"
        )
        val msg2 = ConversationMessage(
            type = MessageRole.assistant,
            content = "Of course! What do you need?",
            timestamp = "2024-01-01T10:01:00Z"
        )
        val conversation = Conversation(
            id = "/path/to/conv.jsonl",
            filePath = "/path/to/conv.jsonl",
            projectPath = "/Users/dev/project",
            projectName = "dev/project",
            sessionId = "sess-xyz",
            sessionName = "help-session",
            messages = listOf(msg1, msg2),
            fullText = "Can you help me? Of course! What do you need?",
            timestamp = "2024-01-01T10:01:00Z",
            messageCount = 2,
            account = "profile-default"
        )
        val encoded = json.encodeToString(conversation)
        val decoded = json.decodeFromString<Conversation>(encoded)
        assertEquals(2, decoded.messages.size)
        assertEquals("Can you help me?", decoded.messages[0].content)
        assertEquals(MessageRole.user, decoded.messages[0].type)
        assertEquals("Of course! What do you need?", decoded.messages[1].content)
        assertEquals(MessageRole.assistant, decoded.messages[1].type)
        assertEquals(conversation.id, decoded.id)
        assertEquals(conversation.account, decoded.account)
    }

    @Test
    fun `contentBlock sealed class serializes with correct type discriminator`() {
        val textBlock: ContentBlock = ContentBlock.Text(text = "Hello world")
        val encodedText = json.encodeToString(textBlock)
        assertEquals(true, encodedText.contains("\"type\":\"text\""))

        val toolUseBlock: ContentBlock = ContentBlock.ToolUse(
            id = "tool-1",
            name = "read_file",
            input = buildJsonObject { put("path", "/some/file.txt") }
        )
        val encodedToolUse = json.encodeToString(toolUseBlock)
        assertEquals(true, encodedToolUse.contains("\"type\":\"tool_use\""))

        val toolResultBlock: ContentBlock = ContentBlock.ToolResult(
            toolUseId = "tool-1",
            content = "file contents here"
        )
        val encodedToolResult = json.encodeToString(toolResultBlock)
        assertEquals(true, encodedToolResult.contains("\"type\":\"tool_result\""))
    }

    @Test
    fun `messageRole enum serializes to lowercase strings`() {
        val encodedUser = json.encodeToString(MessageRole.user)
        assertEquals("\"user\"", encodedUser)

        val encodedAssistant = json.encodeToString(MessageRole.assistant)
        assertEquals("\"assistant\"", encodedAssistant)
    }

    @Test
    fun `profile serializes and deserializes`() {
        val profile = Profile(
            id = "profile-work",
            label = "Work",
            emoji = "💼",
            configDir = "/Users/dev/.config/claude/work",
            enabled = true
        )
        val encoded = json.encodeToString(profile)
        val decoded = json.decodeFromString<Profile>(encoded)
        assertEquals(profile.id, decoded.id)
        assertEquals(profile.label, decoded.label)
        assertEquals(profile.emoji, decoded.emoji)
        assertEquals(profile.configDir, decoded.configDir)
        assertEquals(profile.enabled, decoded.enabled)
    }
}
