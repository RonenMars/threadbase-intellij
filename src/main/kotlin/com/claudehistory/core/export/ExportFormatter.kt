package com.claudehistory.core.export

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.claudehistory.core.model.Conversation
import com.claudehistory.core.model.ConversationMessage
import com.claudehistory.core.model.ExportFormat
import com.claudehistory.core.model.MessageRole

data class ExportContent(
    val content: String,
    val defaultFilename: String,
    val extension: String,
    val mimeType: String
)

object ExportFormatter {

    private val prettyJson = Json { prettyPrint = true }
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    fun buildExportContent(conversation: Conversation, format: ExportFormat): ExportContent {
        val sessionPrefix = if (conversation.sessionId.isNotBlank()) {
            conversation.sessionId.take(8)
        } else {
            System.currentTimeMillis().toString()
        }

        return when (format) {
            ExportFormat.MARKDOWN -> ExportContent(
                content = formatAsMarkdown(conversation),
                defaultFilename = "conversation-$sessionPrefix.md",
                extension = "md",
                mimeType = "text/markdown"
            )
            ExportFormat.JSON -> ExportContent(
                content = prettyJson.encodeToString(conversation),
                defaultFilename = "conversation-$sessionPrefix.json",
                extension = "json",
                mimeType = "application/json"
            )
            ExportFormat.TEXT -> ExportContent(
                content = formatAsText(conversation),
                defaultFilename = "conversation-$sessionPrefix.txt",
                extension = "txt",
                mimeType = "text/plain"
            )
        }
    }

    private fun formatTimestamp(timestamp: String): String {
        return try {
            val instant = Instant.parse(timestamp)
            instant.atZone(ZoneId.systemDefault()).format(dateFormatter)
        } catch (e: Exception) {
            "Unknown"
        }
    }

    private fun formatTime(timestamp: String): String {
        return try {
            val instant = Instant.parse(timestamp)
            instant.atZone(ZoneId.systemDefault()).format(timeFormatter)
        } catch (e: Exception) {
            ""
        }
    }

    private fun formatAsMarkdown(conversation: Conversation): String {
        val timestamp = if (conversation.timestamp.isNotBlank()) {
            formatTimestamp(conversation.timestamp)
        } else {
            "Unknown"
        }

        val lines = mutableListOf(
            "# Conversation Export",
            "",
            "**Project:** ${conversation.projectName.ifEmpty { "Unknown" }}",
            "**Session:** ${conversation.sessionId.ifEmpty { "Unknown" }}",
            "**Date:** $timestamp",
            "**Messages:** ${conversation.messageCount}",
            "",
            "---",
            ""
        )

        for (message in conversation.messages) {
            val role = if (message.type == MessageRole.user) "## You" else "## Claude"
            val time = if (message.timestamp.isNotBlank()) {
                " *(${formatTime(message.timestamp)})*"
            } else {
                ""
            }
            lines.add("$role$time")
            lines.add("")
            lines.add(message.content)
            lines.add("")
        }

        return lines.joinToString("\n")
    }

    private fun formatAsText(conversation: Conversation): String {
        val timestamp = if (conversation.timestamp.isNotBlank()) {
            formatTimestamp(conversation.timestamp)
        } else {
            "Unknown"
        }

        val lines = mutableListOf(
            "CONVERSATION EXPORT",
            "===================",
            "",
            "Project: ${conversation.projectName.ifEmpty { "Unknown" }}",
            "Session: ${conversation.sessionId.ifEmpty { "Unknown" }}",
            "Date: $timestamp",
            "Messages: ${conversation.messageCount}",
            "",
            "---",
            ""
        )

        for (message in conversation.messages) {
            val role = if (message.type == MessageRole.user) "[You]" else "[Claude]"
            val time = if (message.timestamp.isNotBlank()) {
                " (${formatTime(message.timestamp)})"
            } else {
                ""
            }
            lines.add("$role$time")
            lines.add(message.content)
            lines.add("")
            lines.add("---")
            lines.add("")
        }

        return lines.joinToString("\n")
    }
}
