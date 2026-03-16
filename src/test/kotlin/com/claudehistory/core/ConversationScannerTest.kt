package com.claudehistory.core

import com.claudehistory.core.model.MessageRole
import com.claudehistory.core.scanner.ConversationScanner
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createFile
import kotlin.io.path.writeText

class ConversationScannerTest {

    private val sampleLines = listOf(
        """{"type":"user","message":{"content":[{"type":"text","text":"Can you help me refactor this function?"}]},"timestamp":"2025-01-15T10:00:00.000Z","uuid":"msg-001","sessionId":"sess-abc123","slug":"refactor-help","cwd":"/Users/ronen/Desktop/dev/myproject"}""",
        """{"type":"assistant","message":{"content":[{"type":"text","text":"I'll read the file first."},{"type":"tool_use","id":"tool-001","name":"Read","input":{"file_path":"src/main.py"}}],"model":"claude-opus-4-5","stop_reason":"tool_use"},"timestamp":"2025-01-15T10:00:05.000Z","uuid":"msg-002","sessionId":"sess-abc123"}""",
        """{invalid json line here""",
        """{"type":"user","message":{"content":[{"type":"tool_result","tool_use_id":"tool-001","content":"def hello():\n    print('hello')"}]},"timestamp":"2025-01-15T10:00:10.000Z","uuid":"msg-003","sessionId":"sess-abc123","toolUseResult":{"type":"text","file":{"filePath":"src/main.py"}}}""",
        """{"type":"assistant","message":{"content":[{"type":"text","text":"I can see the function. Here's my suggestion for refactoring..."}],"model":"claude-opus-4-5","stop_reason":"end_turn","usage":{"input_tokens":150,"output_tokens":200}},"timestamp":"2025-01-15T10:00:20.000Z","uuid":"msg-004","sessionId":"sess-abc123","gitBranch":"main"}"""
    )

    /**
     * Helper: create a fake Claude Code projects directory with a single session JSONL file.
     * Returns (projectsDir, filePath).
     */
    private fun createFakeProjectsDir(
        tempDir: Path,
        projectDirName: String = "-Users-ronen-Desktop-dev-myproject",
        sessionFileName: String = "sess-abc123.jsonl",
        content: String = sampleLines.joinToString("\n")
    ): Pair<Path, Path> {
        val projectsDir = tempDir.resolve("projects")
        val projectDir = projectsDir.resolve(projectDirName)
        projectDir.createDirectories()
        val filePath = projectDir.resolve(sessionFileName)
        filePath.createFile()
        filePath.writeText(content)
        return Pair(projectsDir, filePath)
    }

    @Test
    fun `scanAllMeta returns ConversationMeta for valid JSONL file`(@TempDir tempDir: Path) =
        runBlocking {
            val (projectsDir, _) = createFakeProjectsDir(tempDir)

            val scanner = ConversationScanner()
            val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

            assertEquals(1, results.size, "Should return exactly 1 ConversationMeta")
            val meta = results[0]
            assertEquals("sess-abc123", meta.sessionId)
            assertEquals("/Users/ronen/Desktop/dev/myproject", meta.projectPath)
            assertEquals(4, meta.messageCount, "messageCount should be 4 (user text + assistant tool_use + user tool_result + assistant final)")
            assertTrue(meta.preview.contains("Can you help me"), "Preview should contain first user message text")
            assertEquals("default", meta.account)
        }

    @Test
    fun `scanAllMeta skips empty files`(@TempDir tempDir: Path) = runBlocking {
        val projectsDir = tempDir.resolve("projects")
        val projectDir = projectsDir.resolve("-Users-ronen-project")
        projectDir.createDirectories()
        val emptyFile = projectDir.resolve("session.jsonl")
        emptyFile.createFile()
        // File has 0 bytes — do not write anything

        val scanner = ConversationScanner()
        val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        assertTrue(results.isEmpty(), "Empty file should produce no results")
    }

    @Test
    fun `scanAllMeta skips files with all malformed lines`(@TempDir tempDir: Path) = runBlocking {
        val content = "{not json}\n{also not json}\n{bad line too}"
        val (projectsDir, _) = createFakeProjectsDir(tempDir, content = content)

        val scanner = ConversationScanner()
        val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        assertTrue(results.isEmpty(), "All-malformed file should produce no results")
    }

    @Test
    fun `scanAllMeta handles partial malformed files`(@TempDir tempDir: Path) = runBlocking {
        val content = listOf(
            """{"type":"user","message":{"content":[{"type":"text","text":"Hello"}]},"timestamp":"2025-01-15T10:00:00.000Z","sessionId":"sess-partial","cwd":"/my/project"}""",
            """{malformed line}""",
            """{"type":"assistant","message":{"content":[{"type":"text","text":"Hi there"}]},"timestamp":"2025-01-15T10:00:05.000Z","sessionId":"sess-partial"}"""
        ).joinToString("\n")

        val (projectsDir, _) = createFakeProjectsDir(
            tempDir,
            sessionFileName = "partial.jsonl",
            content = content
        )

        val scanner = ConversationScanner()
        val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        assertEquals(1, results.size)
        assertEquals(2, results[0].messageCount, "Should have 2 messages (malformed line skipped)")
    }

    @Test
    fun `scanAllMeta skips nonexistent directory gracefully`(@TempDir tempDir: Path) = runBlocking {
        val nonexistentDir = tempDir.resolve("does-not-exist")

        val scanner = ConversationScanner()
        var threwException = false
        try {
            val results = scanner.scanAllMeta(listOf(Pair(nonexistentDir, "default")))
            assertTrue(results.isEmpty(), "Nonexistent dir should produce no results")
        } catch (_: Exception) {
            threwException = true
        }

        assertTrue(!threwException, "Should not throw for nonexistent directory")
    }

    @Test
    fun `loadConversation returns null for unknown id`(@TempDir tempDir: Path) = runBlocking {
        val (projectsDir, _) = createFakeProjectsDir(tempDir)

        val scanner = ConversationScanner()
        scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        val result = scanner.loadConversation("unknown-id-that-does-not-exist")
        assertNull(result, "Unknown id should return null")
    }

    @Test
    fun `loadConversation returns full conversation for known id`(@TempDir tempDir: Path) =
        runBlocking {
            val (projectsDir, _) = createFakeProjectsDir(tempDir)

            val scanner = ConversationScanner()
            val metas = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))
            assertEquals(1, metas.size)

            val conversation = scanner.loadConversation(metas[0].id)
            assertNotNull(conversation)
            assertEquals(4, conversation!!.messages.size, "Should have 4 messages")
            assertEquals(MessageRole.user, conversation.messages[0].type)
            assertTrue(
                conversation.messages[0].content.contains("Can you help me refactor"),
                "First message should contain user text"
            )
        }

    @Test
    fun `LRU conversation cache evicts oldest on overflow`(@TempDir tempDir: Path) = runBlocking {
        val projectsDir = tempDir.resolve("projects")
        val projectDir = projectsDir.resolve("-Users-ronen-Desktop-dev-project")
        projectDir.createDirectories()

        // Create 6 distinct JSONL files
        val sessionIds = (1..6).map { "sess-$it" }
        for (sid in sessionIds) {
            val fileContent = """{"type":"user","message":{"content":[{"type":"text","text":"Message for $sid"}]},"timestamp":"2025-01-15T10:00:0${sid.last()}.000Z","sessionId":"$sid","cwd":"/my/project"}"""
            val file = projectDir.resolve("$sid.jsonl")
            file.createFile()
            file.writeText(fileContent)
        }

        val scanner = ConversationScanner()
        val metas = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))
        assertEquals(6, metas.size)

        // Load all 6 conversations — this should fill and overflow the LRU (capacity=5)
        for (meta in metas) {
            scanner.loadConversation(meta.id)
        }

        // The first loaded conversation should have been evicted, but calling loadConversation
        // on it again should succeed (re-parses from file) without throwing
        val firstMeta = metas.first()
        val reloaded = scanner.loadConversation(firstMeta.id)
        assertNotNull(reloaded, "Re-loading evicted conversation should still work (re-parses from file)")
    }

    @Test
    fun `dot-file project directories are skipped`(@TempDir tempDir: Path) = runBlocking {
        val projectsDir = tempDir.resolve("projects")
        val hiddenDir = projectsDir.resolve(".hidden")
        hiddenDir.createDirectories()
        val file = hiddenDir.resolve("session.jsonl")
        file.createFile()
        file.writeText(sampleLines.joinToString("\n"))

        val scanner = ConversationScanner()
        val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        assertTrue(results.isEmpty(), "Dot-file directories should be skipped")
    }

    @Test
    fun `decodeProjectName converts dash-encoded dir to slash-separated path`() {
        val scanner = ConversationScanner()
        val decoded = scanner.decodeProjectName("-Users-ronen-Desktop-dev-myproject")
        assertEquals("/Users/ronen/Desktop/dev/myproject", decoded)
    }

    @Test
    fun `memory directory is skipped`(@TempDir tempDir: Path) = runBlocking {
        val projectsDir = tempDir.resolve("projects")
        val projectDir = projectsDir.resolve("-Users-ronen-project")
        projectDir.createDirectories()

        // Create a "memory" subdirectory with a JSONL file — should be skipped
        val memoryDir = projectDir.resolve("memory")
        memoryDir.createDirectories()
        val memoryFile = memoryDir.resolve("data.jsonl")
        memoryFile.createFile()
        memoryFile.writeText(sampleLines.joinToString("\n"))

        val scanner = ConversationScanner()
        val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        assertTrue(results.isEmpty(), "memory directory should be skipped")
    }

    @Test
    fun `scanAllMeta handles Unicode content correctly`(@TempDir tempDir: Path) = runBlocking {
        val unicodeContent = listOf(
            """{"type":"user","message":{"content":[{"type":"text","text":"日本語のテスト: こんにちは世界！ 🎉 Ünïcödé tëxt"}]},"timestamp":"2025-01-15T10:00:00.000Z","sessionId":"sess-unicode","cwd":"/my/project"}""",
            """{"type":"assistant","message":{"content":[{"type":"text","text":"Voici la réponse en français avec des accents: é, à, ü, ñ, 中文, 한국어, العربية"}]},"timestamp":"2025-01-15T10:00:05.000Z","sessionId":"sess-unicode"}"""
        ).joinToString("\n")
        val (projectsDir, _) = createFakeProjectsDir(tempDir, sessionFileName = "unicode.jsonl", content = unicodeContent)

        val scanner = ConversationScanner()
        val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        assertEquals(1, results.size, "Unicode file should produce one result")
        assertEquals(2, results[0].messageCount, "Should have 2 messages")
        assertTrue(results[0].preview.isNotBlank(), "Preview should be non-blank for Unicode content")
    }

    @Test
    fun `scanAllMeta handles message longer than 10000 chars without error`(@TempDir tempDir: Path) = runBlocking {
        val longText = "A".repeat(15000)
        val content = listOf(
            """{"type":"user","message":{"content":[{"type":"text","text":"$longText"}]},"timestamp":"2025-01-15T10:00:00.000Z","sessionId":"sess-large","cwd":"/my/project"}""",
            """{"type":"assistant","message":{"content":[{"type":"text","text":"Short reply."}]},"timestamp":"2025-01-15T10:00:05.000Z","sessionId":"sess-large"}"""
        ).joinToString("\n")
        val (projectsDir, _) = createFakeProjectsDir(tempDir, sessionFileName = "large.jsonl", content = content)

        val scanner = ConversationScanner()
        val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        assertEquals(1, results.size, "Large message file should produce one result without error")
        assertEquals(2, results[0].messageCount)
        // preview is capped at 200 chars
        assertTrue(results[0].preview.length <= 200, "Preview should be capped at 200 chars")
        // contentSnippet is capped at 5000 chars
        assertTrue(results[0].contentSnippet.length <= 5000, "contentSnippet should be capped at 5000 chars")
    }

    @Test
    fun `scanAllMeta handles corrupted line mid-file correctly`(@TempDir tempDir: Path) = runBlocking {
        val content = listOf(
            """{"type":"user","message":{"content":[{"type":"text","text":"Start of conversation"}]},"timestamp":"2025-01-15T10:00:00.000Z","sessionId":"sess-corrupt","cwd":"/my/project"}""",
            // Simulates a corrupted/truncated line in the middle
            """{"type":"assistant","message":{"content":CORRUPTED_JSON_HERE""",
            """{"type":"assistant","message":{"content":[{"type":"text","text":"End of conversation"}]},"timestamp":"2025-01-15T10:00:10.000Z","sessionId":"sess-corrupt"}"""
        ).joinToString("\n")
        val (projectsDir, _) = createFakeProjectsDir(tempDir, sessionFileName = "corrupt.jsonl", content = content)

        val scanner = ConversationScanner()
        val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        assertEquals(1, results.size, "Corrupted-mid-file should still produce a result")
        assertEquals(2, results[0].messageCount, "Should have 2 messages (corrupted line skipped)")
    }

    @Test
    fun `scanAllMeta populates gitBranch when git HEAD is present`(@TempDir tempDir: Path) = runBlocking {
        // Create a fake git repo with HEAD pointing to "feature/test-branch"
        val fakeProjectDir = tempDir.resolve("my-project")
        fakeProjectDir.createDirectories()
        val gitDir = fakeProjectDir.resolve(".git")
        gitDir.createDirectories()
        gitDir.resolve("HEAD").createFile().writeText("ref: refs/heads/feature/test-branch\n")

        // Create projects dir with the JSONL pointing to fakeProjectDir as cwd
        val projectsDir = tempDir.resolve("projects")
        val projectDir = projectsDir.resolve("-tmp-my-project")
        projectDir.createDirectories()
        val content = """{"type":"user","message":{"content":[{"type":"text","text":"Hello"}]},"timestamp":"2025-01-15T10:00:00.000Z","sessionId":"sess-git","cwd":"${fakeProjectDir}"}"""
        projectDir.resolve("sess-git.jsonl").createFile().writeText(content)

        val scanner = ConversationScanner()
        val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        assertEquals(1, results.size)
        assertEquals("feature/test-branch", results[0].gitBranch, "Should read branch from .git/HEAD")
    }

    @Test
    fun `scanAllMeta sets gitBranch to null when no git repo found`(@TempDir tempDir: Path) = runBlocking {
        // JSONL points to a directory with no .git folder
        val projectsDir = tempDir.resolve("projects")
        val projectDir = projectsDir.resolve("-tmp-no-git-project")
        projectDir.createDirectories()
        val content = """{"type":"user","message":{"content":[{"type":"text","text":"Hello"}]},"timestamp":"2025-01-15T10:00:00.000Z","sessionId":"sess-nogit","cwd":"${tempDir.resolve("no-git-dir")}"}"""
        projectDir.resolve("sess-nogit.jsonl").createFile().writeText(content)

        val scanner = ConversationScanner()
        val results = scanner.scanAllMeta(listOf(Pair(projectsDir, "default")))

        assertEquals(1, results.size)
        assertNull(results[0].gitBranch, "gitBranch should be null when no .git directory found")
    }
}
