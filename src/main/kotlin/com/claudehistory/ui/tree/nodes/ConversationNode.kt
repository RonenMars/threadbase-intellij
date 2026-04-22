package com.claudehistory.ui.tree.nodes

import com.claudehistory.core.model.ConversationMeta
import com.claudehistory.core.model.HistoryMessageDisplay
import com.claudehistory.services.HistorySettings
import com.intellij.icons.AllIcons
import com.intellij.ide.projectView.PresentationData
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.treeStructure.SimpleNode
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Leaf node representing a single conversation in the tree.
 * Displays the first 60 chars of the conversation preview and a relative date.
 */
class ConversationNode(
    parent: SimpleNode?,
    val meta: ConversationMeta
) : ClaudeTreeNode(parent) {

    override fun buildChildren(): Array<SimpleNode> = NO_CHILDREN

    override fun update(presentation: PresentationData) {
        val settings = HistorySettings.getInstance()
        val preferredMsg = if (settings.historyMessageDisplay == HistoryMessageDisplay.LAST) {
            meta.lastMessage ?: meta.firstMessage
        } else {
            meta.firstMessage ?: meta.lastMessage
        }

        val title = when {
            preferredMsg != null -> preferredMsg.text.take(60)
            meta.preview.isNotBlank() -> meta.preview.take(60)
            else -> "Untitled conversation"
        }
        val date = formatRelativeDate(meta.timestamp)

        presentation.addText(title, SimpleTextAttributes.REGULAR_ATTRIBUTES)
        presentation.addText("  $date", SimpleTextAttributes.GRAYED_ATTRIBUTES)
        if (meta.gitBranch != null) {
            presentation.addText("  ${meta.gitBranch}", SimpleTextAttributes.GRAYED_SMALL_ATTRIBUTES)
        }
        presentation.setIcon(AllIcons.FileTypes.Text)

        val tooltipBranch = if (meta.gitBranch != null) "\nBranch: ${meta.gitBranch}" else ""
        val tooltipStart = if (meta.firstMessage != null) "\nStarted: ${formatTimestamp(meta.firstMessage.timestamp)}" else ""
        val tooltipLast = if (meta.lastMessage != null) "\nLast: ${formatTimestamp(meta.lastMessage.timestamp)}" else ""
        presentation.tooltip = "Session: ${meta.sessionId}\nProject: ${meta.projectPath}\nMessages: ${meta.messageCount}$tooltipBranch$tooltipStart$tooltipLast"
    }

    /** sortKey uses ISO-8601 timestamp — lexicographic order equals chronological order. */
    override val sortKey: String get() = meta.timestamp

    private fun formatTimestamp(iso: String): String {
        return try {
            val instant = Instant.parse(iso)
            val local = java.time.LocalDateTime.ofInstant(instant, java.time.ZoneId.systemDefault())
            local.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        } catch (_: Exception) {
            iso
        }
    }

    private fun formatRelativeDate(timestamp: String): String {
        return try {
            val instant = Instant.parse(timestamp)
            val now = Instant.now()
            val minutesAgo = ChronoUnit.MINUTES.between(instant, now)
            when {
                minutesAgo < 1 -> "just now"
                minutesAgo < 60 -> "$minutesAgo minutes ago"
                minutesAgo < 1440 -> "${minutesAgo / 60} hours ago"
                minutesAgo < 2880 -> "yesterday"
                minutesAgo < 10080 -> "${minutesAgo / 1440} days ago"
                minutesAgo < 43200 -> "${minutesAgo / 10080} weeks ago"
                minutesAgo < 525600 -> "${minutesAgo / 43200} months ago"
                else -> timestamp
            }
        } catch (e: Exception) {
            ""
        }
    }
}
