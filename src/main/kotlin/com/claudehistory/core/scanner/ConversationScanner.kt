package com.claudehistory.core.scanner

import com.claudehistory.core.model.Conversation
import com.claudehistory.core.model.ConversationMeta
import com.claudehistory.core.model.ConversationMessage
import com.claudehistory.core.model.MessageMetadata
import com.claudehistory.core.model.MessageRole
import com.claudehistory.core.model.MessageSnapshot
import com.claudehistory.core.model.ToolUseBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.fileSize
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

class ConversationScanner {

    private val metaCache: MutableMap<String, ConversationMeta> = lruMap(100)
    private val conversationCache: MutableMap<String, Conversation> = lruMap(5)
    // Full index by sessionId — not LRU-limited, holds all scanned metas
    private val sessionIdIndex: MutableMap<String, ConversationMeta> = mutableMapOf()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    // System tags injected by Claude Code hooks, IDE integrations, and the runtime.
    private val systemTagRegex: Regex = run {
        val tags = listOf(
            "system-reminder",
            "command-name",
            "command-message",
            "command-args",
            "ide_selection",
            "ide_opened_file",
            "local-command-stdout",
            "local-command-caveat",
            "retrieval_status",
            "task_id",
            "task_type",
            "task-id",
            "task-notification",
            "fast_mode_info",
            "persisted-output",
            "tool_use_error",
            "user-prompt-submit-hook",
            "thinking",
            "ask_user"
        )
        Regex("<(${tags.joinToString("|")})[^>]*>[\\s\\S]*?</\\1>")
    }

    companion object {
        private fun <K, V> lruMap(capacity: Int): MutableMap<K, V> =
            object : LinkedHashMap<K, V>(capacity, 0.75f, true) {
                override fun removeEldestEntry(eldest: Map.Entry<K, V>): Boolean = size > capacity
            }
    }

    suspend fun scanAllMeta(
        configDirs: List<Pair<Path, String>>,
        onProgress: (scanned: Int, total: Int) -> Unit = { _, _ -> }
    ): List<ConversationMeta> = withContext(Dispatchers.IO) {
        metaCache.clear()
        conversationCache.clear()
        sessionIdIndex.clear()

        val results = mutableListOf<ConversationMeta>()
        var scanned = 0

        for ((projectsDir, account) in configDirs) {
            if (!projectsDir.exists()) continue

            val projectDirs = try {
                projectsDir.listDirectoryEntries()
            } catch (_: Exception) {
                continue
            }

            for (projectDir in projectDirs) {
                if (projectDir.name.startsWith(".")) continue
                if (!projectDir.isDirectory()) continue

                val fallbackName = decodeProjectName(projectDir.name)
                val jsonlFiles = findJsonlFiles(projectDir)

                for (filePath in jsonlFiles) {
                    scanned++
                    try {
                        val meta = parseConversationMeta(filePath, fallbackName, account)
                        if (meta != null) {
                            results.add(meta)
                            metaCache[meta.id] = meta
                            sessionIdIndex[meta.sessionId] = meta
                        }
                    } catch (_: Exception) {
                        // Skip files that fail to parse entirely
                    }
                    onProgress(scanned, scanned)
                }
            }
        }

        results.sortByDescending { it.timestamp }
        results
    }

    private fun findJsonlFiles(dir: Path): List<Path> {
        val results = mutableListOf<Path>()
        val entries = try {
            dir.listDirectoryEntries()
        } catch (_: Exception) {
            return results
        }

        for (entry in entries) {
            val entryName = entry.name
            if (entryName.startsWith(".") || entryName == "memory") continue

            if (entry.isRegularFile() && entryName.endsWith(".jsonl")) {
                if (entry.fileSize() > 0) {
                    results.add(entry)
                }
            } else if (entry.isDirectory()) {
                if (entryName != "subagents" && entryName != "tool-results") {
                    results.addAll(findJsonlFiles(entry))
                }
            }
        }

        return results
    }

    private suspend fun parseConversationMeta(
        filePath: Path,
        fallbackProjectName: String,
        account: String
    ): ConversationMeta? = withContext(Dispatchers.IO) {
        var sessionId = ""
        var sessionName = ""
        var latestTimestamp = ""
        var cwd = ""
        var messageCount = 0
        var lastSender = MessageRole.user
        val previewParts = mutableListOf<String>()
        val snippetParts = mutableListOf<String>()
        var snippetLength = 0
        val SNIPPET_MAX = 5000
        val PREVIEW_MAX = 200
        var model: String? = null
        var firstMessage: MessageSnapshot? = null
        var lastMessage: MessageSnapshot? = null

        Files.newBufferedReader(filePath).use { reader ->
            reader.lineSequence().forEach { line ->
                if (line.isBlank()) return@forEach

                val entry: JsonObject = try {
                    json.parseToJsonElement(line).jsonObject
                } catch (_: Exception) {
                    return@forEach
                }

                if (cwd.isEmpty()) {
                    entry["cwd"]?.jsonPrimitive?.contentOrNull?.let { cwd = it }
                }
                if (sessionId.isEmpty()) {
                    entry["sessionId"]?.jsonPrimitive?.contentOrNull?.let { sessionId = it }
                }
                if (sessionName.isEmpty()) {
                    entry["slug"]?.jsonPrimitive?.contentOrNull?.let { sessionName = it }
                }
                entry["timestamp"]?.jsonPrimitive?.contentOrNull?.let { ts ->
                    if (ts > latestTimestamp) latestTimestamp = ts
                }

                if (model == null) {
                    val entryModel = entry["message"]?.jsonObject?.get("model")?.jsonPrimitive?.contentOrNull
                    if (entryModel != null) {
                        model = entryModel
                    }
                }

                val type = entry["type"]?.jsonPrimitive?.contentOrNull
                if (type != "user" && type != "assistant") return@forEach

                val isMeta = entry["isMeta"]?.jsonPrimitive?.booleanOrNull ?: false
                if (isMeta) return@forEach

                val messageContent = entry["message"]?.jsonObject?.get("content")
                val content = extractContent(messageContent)
                val hasToolUseResult = type == "user" && entry["toolUseResult"] != null
                val isOnlyToolResult = isOnlyToolResult(messageContent)

                val counts = content.isNotBlank() || (hasToolUseResult && isOnlyToolResult)
                if (counts) {
                    messageCount++
                    lastSender = if (type == "user") MessageRole.user else MessageRole.assistant

                    if (content.isNotBlank()) {
                        val ts = entry["timestamp"]?.jsonPrimitive?.contentOrNull ?: ""
                        if (firstMessage == null) {
                            firstMessage = MessageSnapshot(text = content.take(200), timestamp = ts)
                        }
                        lastMessage = MessageSnapshot(text = content.take(200), timestamp = ts)

                        val currentPreviewLen = previewParts.sumOf { it.length }
                        if (currentPreviewLen < PREVIEW_MAX) {
                            previewParts.add(content)
                        }
                        if (snippetLength < SNIPPET_MAX) {
                            val remaining = SNIPPET_MAX - snippetLength
                            val chunk = if (content.length > remaining) content.substring(0, remaining) else content
                            snippetParts.add(chunk)
                            snippetLength += chunk.length
                        }
                    }
                }
            }
        }

        if (messageCount == 0) return@withContext null

        val projectPath = if (cwd.isNotEmpty()) cwd else fallbackProjectName
        val preview = previewParts.joinToString(" ").take(PREVIEW_MAX)
        val gitBranch = readGitBranch(projectPath)

        ConversationMeta(
            id = filePath.toString(),
            filePath = filePath.toString(),
            projectPath = projectPath,
            projectName = getShortProjectName(projectPath),
            sessionId = sessionId.ifEmpty {
                filePath.fileName.toString().removeSuffix(".jsonl")
            },
            sessionName = sessionName,
            timestamp = latestTimestamp.ifEmpty { java.time.Instant.now().toString() },
            messageCount = messageCount,
            preview = preview,
            contentSnippet = snippetParts.joinToString(" "),
            lastMessageSender = lastSender,
            account = account,
            model = model,
            gitBranch = gitBranch,
            firstMessage = firstMessage,
            lastMessage = lastMessage
        )
    }

    private fun extractContent(contentElement: JsonElement?): String {
        if (contentElement == null) return ""

        return when (contentElement) {
            is JsonPrimitive -> cleanContent(contentElement.contentOrNull ?: "")
            is JsonArray -> {
                contentElement
                    .mapNotNull { item ->
                        if (item !is JsonObject) return@mapNotNull null
                        when (item["type"]?.jsonPrimitive?.contentOrNull) {
                            "text" -> item["text"]?.jsonPrimitive?.contentOrNull
                            "tool_result" -> {
                                val c = item["content"]
                                if (c is JsonPrimitive) c.contentOrNull else null
                            }
                            else -> null
                        }
                    }
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .let { cleanContent(it) }
            }
            else -> ""
        }
    }

    private fun isOnlyToolResult(contentElement: JsonElement?): Boolean {
        if (contentElement !is JsonArray) return false
        if (contentElement.isEmpty()) return false
        return contentElement.all { item ->
            item is JsonObject && item["type"]?.jsonPrimitive?.contentOrNull == "tool_result"
        }
    }

    private fun cleanContent(text: String): String {
        return text
            .replace(systemTagRegex, "")
            .replace(Regex("[^\\S\\n]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    /**
     * Read the current git branch from .git/HEAD at the given project path.
     * Returns the branch name (e.g. "main") or null if not resolvable.
     * Walks up parent directories to find a .git/HEAD file (handles worktrees and submodules).
     */
    private fun readGitBranch(projectPath: String): String? {
        if (projectPath.isBlank()) return null
        return try {
            var dir = Path.of(projectPath)
            var depth = 0
            while (depth < 6 && dir.parent != null) {
                val headFile = dir.resolve(".git").resolve("HEAD")
                if (headFile.isRegularFile()) {
                    val content = headFile.toFile().readText().trim()
                    // Format: "ref: refs/heads/main"
                    return if (content.startsWith("ref: refs/heads/")) {
                        content.removePrefix("ref: refs/heads/")
                    } else {
                        null // detached HEAD — don't show a branch name
                    }
                }
                dir = dir.parent
                depth++
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun decodeProjectName(encoded: String): String {
        // Convert -Users-ronen-myproject to /Users/ronen/myproject
        return encoded.replaceFirst("-", "/").replace("-", "/")
    }

    private fun getShortProjectName(fullPath: String): String {
        val parts = fullPath.split("/").filter { it.isNotBlank() }
        return parts.takeLast(3).joinToString("/")
    }

    suspend fun loadConversation(id: String): Conversation? {
        conversationCache[id]?.let { return it }

        val meta = metaCache[id] ?: sessionIdIndex[id] ?: run {
            java.util.logging.Logger.getLogger(ConversationScanner::class.java.name).warning("ConversationScanner: loadConversation miss for '$id' — metaCache.size=${metaCache.size}, sessionIdIndex.size=${sessionIdIndex.size}, knownInIndex=${sessionIdIndex.containsKey(id)}")
            return null
        }

        val conversation = parseConversation(
            filePath = Path.of(meta.filePath),
            fallbackProjectName = meta.projectName,
            account = meta.account
        ) ?: return null

        conversationCache[id] = conversation
        return conversation
    }

    private suspend fun parseConversation(
        filePath: Path,
        fallbackProjectName: String,
        account: String
    ): Conversation? = withContext(Dispatchers.IO) {
        val messages = mutableListOf<ConversationMessage>()
        var sessionId = ""
        var sessionName = ""
        var latestTimestamp = ""
        var cwd = ""
        val textParts = mutableListOf<String>()
        val pendingToolUses = mutableMapOf<String, String>() // id -> name

        Files.newBufferedReader(filePath).use { reader ->
            reader.lineSequence().forEach { line ->
                if (line.isBlank()) return@forEach

                val entry: JsonObject = try {
                    json.parseToJsonElement(line).jsonObject
                } catch (_: Exception) {
                    return@forEach
                }

                if (cwd.isEmpty()) {
                    entry["cwd"]?.jsonPrimitive?.contentOrNull?.let { cwd = it }
                }
                if (sessionId.isEmpty()) {
                    entry["sessionId"]?.jsonPrimitive?.contentOrNull?.let { sessionId = it }
                }
                if (sessionName.isEmpty()) {
                    entry["slug"]?.jsonPrimitive?.contentOrNull?.let { sessionName = it }
                }
                entry["timestamp"]?.jsonPrimitive?.contentOrNull?.let { ts ->
                    if (ts > latestTimestamp) latestTimestamp = ts
                }

                val type = entry["type"]?.jsonPrimitive?.contentOrNull
                if (type != "user" && type != "assistant") return@forEach

                val isMeta = entry["isMeta"]?.jsonPrimitive?.booleanOrNull ?: false
                if (isMeta) return@forEach

                // Track tool_use blocks from assistant messages
                val messageContent = entry["message"]?.jsonObject?.get("content")
                if (type == "assistant" && messageContent is JsonArray) {
                    for (item in messageContent) {
                        if (item !is JsonObject) continue
                        if (item["type"]?.jsonPrimitive?.contentOrNull == "tool_use") {
                            val toolId = item["id"]?.jsonPrimitive?.contentOrNull ?: continue
                            val toolName = item["name"]?.jsonPrimitive?.contentOrNull ?: continue
                            pendingToolUses[toolId] = toolName
                        }
                    }
                }

                val hasToolUseResult = type == "user" && entry["toolUseResult"] != null
                val isToolResultOnly = hasToolUseResult && isOnlyToolResult(messageContent)

                val content = extractContent(messageContent)

                if (content.isNotBlank() || isToolResultOnly) {
                    val metadata = buildMessageMetadata(entry)

                    messages.add(
                        ConversationMessage(
                            type = if (type == "user") MessageRole.user else MessageRole.assistant,
                            content = content,
                            timestamp = entry["timestamp"]?.jsonPrimitive?.contentOrNull ?: "",
                            uuid = entry["uuid"]?.jsonPrimitive?.contentOrNull,
                            isToolResult = if (isToolResultOnly) true else null,
                            metadata = if (hasNonNullField(metadata)) metadata else null
                        )
                    )

                    if (content.isNotBlank()) {
                        textParts.add(content)
                    }
                }
            }
        }

        if (messages.isEmpty()) return@withContext null

        val projectPath = if (cwd.isNotEmpty()) cwd else fallbackProjectName

        Conversation(
            id = filePath.toString(),
            filePath = filePath.toString(),
            projectPath = projectPath,
            projectName = getShortProjectName(projectPath),
            sessionId = sessionId.ifEmpty {
                filePath.fileName.toString().removeSuffix(".jsonl")
            },
            sessionName = sessionName,
            messages = messages,
            fullText = textParts.joinToString(" "),
            timestamp = latestTimestamp.ifEmpty { java.time.Instant.now().toString() },
            messageCount = messages.size,
            account = account
        )
    }

    private fun buildMessageMetadata(entry: JsonObject): MessageMetadata {
        val message = entry["message"]?.jsonObject
        val usage = message?.get("usage")?.jsonObject

        return MessageMetadata(
            model = message?.get("model")?.jsonPrimitive?.contentOrNull,
            stopReason = message?.get("stop_reason")?.jsonPrimitive?.contentOrNull,
            inputTokens = usage?.get("input_tokens")?.jsonPrimitive?.intOrNull,
            outputTokens = usage?.get("output_tokens")?.jsonPrimitive?.intOrNull,
            cacheReadTokens = usage?.get("cache_read_input_tokens")?.jsonPrimitive?.intOrNull,
            cacheCreationTokens = usage?.get("cache_creation_input_tokens")?.jsonPrimitive?.intOrNull,
            gitBranch = entry["gitBranch"]?.jsonPrimitive?.contentOrNull,
            version = entry["version"]?.jsonPrimitive?.contentOrNull,
            toolUses = extractToolUseNames(entry["message"]?.jsonObject?.get("content")),
            toolUseBlocks = extractToolUseBlocks(entry["message"]?.jsonObject?.get("content"))
        )
    }

    private fun hasNonNullField(metadata: MessageMetadata): Boolean {
        return metadata.model != null ||
            metadata.stopReason != null ||
            metadata.inputTokens != null ||
            metadata.outputTokens != null ||
            metadata.cacheReadTokens != null ||
            metadata.cacheCreationTokens != null ||
            metadata.gitBranch != null ||
            metadata.version != null ||
            (metadata.toolUses != null && metadata.toolUses.isNotEmpty()) ||
            (metadata.toolUseBlocks != null && metadata.toolUseBlocks.isNotEmpty())
    }

    private fun extractToolUseNames(contentElement: JsonElement?): List<String>? {
        if (contentElement !is JsonArray) return null
        val names = contentElement
            .filterIsInstance<JsonObject>()
            .filter { it["type"]?.jsonPrimitive?.contentOrNull == "tool_use" }
            .mapNotNull { it["name"]?.jsonPrimitive?.contentOrNull }
        return if (names.isEmpty()) null else names
    }

    private fun extractToolUseBlocks(contentElement: JsonElement?): List<ToolUseBlock>? {
        if (contentElement !is JsonArray) return null
        val blocks = contentElement
            .filterIsInstance<JsonObject>()
            .filter { it["type"]?.jsonPrimitive?.contentOrNull == "tool_use" }
            .mapNotNull { item ->
                val id = item["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val name = item["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                val input = item["input"]?.jsonObject ?: return@mapNotNull null
                ToolUseBlock(id = id, name = name, input = input)
            }
        return if (blocks.isEmpty()) null else blocks
    }
}
