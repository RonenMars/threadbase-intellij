package com.claudehistory.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// 1. MessageRole enum
@Serializable
enum class MessageRole {
    @SerialName("user")
    user,

    @SerialName("assistant")
    assistant
}

// 2. MessageSnapshot — first/last message preview
@Serializable
data class MessageSnapshot(
    val text: String,
    val timestamp: String
)

// 3. ConversationMeta — 14 fields matching VSCode types.ts
@Serializable
data class ConversationMeta(
    val id: String,
    val filePath: String,
    val projectPath: String,
    val projectName: String,
    val sessionId: String,
    val sessionName: String,
    val timestamp: String,
    val messageCount: Int,
    val preview: String,
    val contentSnippet: String,
    val lastMessageSender: MessageRole,
    val account: String,
    val model: String? = null,       // LLM model from first assistant message metadata
    val gitBranch: String? = null,   // Git branch read from .git/HEAD at project path
    val firstMessage: MessageSnapshot? = null,
    val lastMessage: MessageSnapshot? = null
)

// 3. ContentBlock sealed class with type discriminator
@Serializable
sealed class ContentBlock {
    @Serializable
    @SerialName("text")
    data class Text(val text: String) : ContentBlock()

    @Serializable
    @SerialName("tool_use")
    data class ToolUse(
        val id: String,
        val name: String,
        val input: JsonObject
    ) : ContentBlock()

    @Serializable
    @SerialName("tool_result")
    data class ToolResult(
        val toolUseId: String,
        val content: String? = null,
        val isError: Boolean = false
    ) : ContentBlock()
}

// 4. ToolUseBlock — for tool tracking in MessageMetadata
@Serializable
data class ToolUseBlock(
    val id: String,
    val name: String,
    val input: JsonObject
)

// 5. MessageMetadata — all fields nullable with default null
@Serializable
data class MessageMetadata(
    val model: String? = null,
    val stopReason: String? = null,
    val inputTokens: Int? = null,
    val outputTokens: Int? = null,
    val cacheReadTokens: Int? = null,
    val cacheCreationTokens: Int? = null,
    val gitBranch: String? = null,
    val version: String? = null,
    val toolUses: List<String>? = null,
    val toolUseBlocks: List<ToolUseBlock>? = null
)

// 6. ConversationMessage
@Serializable
data class ConversationMessage(
    val type: MessageRole,
    val content: String,
    val timestamp: String,
    val uuid: String? = null,
    val isToolResult: Boolean? = null,
    val metadata: MessageMetadata? = null
)

// 7. Conversation — 11 fields
@Serializable
data class Conversation(
    val id: String,
    val filePath: String,
    val projectPath: String,
    val projectName: String,
    val sessionId: String,
    val sessionName: String,
    val messages: List<ConversationMessage>,
    val fullText: String,
    val timestamp: String,
    val messageCount: Int,
    val account: String
)

// 8. Profile
@Serializable
data class Profile(
    val id: String,
    val label: String,
    val emoji: String,
    val configDir: String,
    val enabled: Boolean
)

// 9. ProfilesConfig
@Serializable
data class ProfilesConfig(
    val profiles: List<Profile>
)

// 10. HistoryMessageDisplay
enum class HistoryMessageDisplay { FIRST, LAST }

// 11. ExportFormat
enum class ExportFormat { MARKDOWN, JSON, TEXT }

// 11. SortOption
enum class SortOption { RECENT, OLDEST, MOST_MESSAGES, LEAST_MESSAGES, ALPHABETICAL }

// 12. DateRangeOption
enum class DateRangeOption { ALL, TODAY, WEEK, MONTH }
