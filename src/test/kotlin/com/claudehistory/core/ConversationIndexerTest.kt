package com.claudehistory.core

import com.claudehistory.core.model.MessageRole
import com.claudehistory.core.model.ConversationMeta
import com.claudehistory.core.search.ConversationIndexer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicReference

class ConversationIndexerTest {

    private lateinit var indexer: ConversationIndexer

    @BeforeEach
    fun setUp() {
        indexer = ConversationIndexer()
        indexer.initialize()
    }

    @AfterEach
    fun tearDown() {
        indexer.dispose()
    }

    // SRCH-06 (classloader switch): initialize() completes above without ServiceConfigurationError.
    // In unit tests outside IntelliJ's plugin classloader the switch is harmless (sets same
    // classloader), but the switch is what makes Lucene's ServiceLoader.load(Codec.class) work
    // inside the IDE's plugin classloader. The real integration test lives in Phase 9
    // (BasePlatformTestCase). Here we simply assert no exception was thrown during setUp().

    private fun makeMeta(
        id: String = "test-id",
        filePath: String = "/path/to/file.jsonl",
        projectPath: String = "/Users/ronen/myproject",
        projectName: String = "myproject",
        sessionId: String = "sess-123",
        sessionName: String = "test-session",
        timestamp: String = "2026-03-13T10:00:00Z",
        messageCount: Int = 5,
        preview: String = "Hello, how can I help?",
        contentSnippet: String = "Hello, how can I help? I need to fix a bug in my code.",
        lastMessageSender: MessageRole = MessageRole.user,
        account: String = "default",
        model: String? = null
    ): ConversationMeta = ConversationMeta(
        id, filePath, projectPath, projectName, sessionId, sessionName,
        timestamp, messageCount, preview, contentSnippet, lastMessageSender, account, model
    )

    // SRCH-01
    @Test
    fun `test addDocuments and search returns results`() {
        val metas = listOf(
            makeMeta(id = "conv-1", preview = "Debugging a NullPointerException in my app"),
            makeMeta(id = "conv-2", preview = "Refactoring the authentication service"),
            makeMeta(id = "conv-3", preview = "Writing unit tests for the parser module")
        )
        indexer.addDocuments(metas)

        val results = indexer.search("authentication")
        assertFalse(results.isEmpty(), "Expected at least one search result")
        assertTrue(results.any { it.id == "conv-2" }, "Expected conv-2 in results")
    }

    // SRCH-02 — preview field
    @Test
    fun `test search across preview field`() {
        indexer.addDocuments(listOf(
            makeMeta(id = "conv-npe", preview = "Help me debug a NullPointerException")
        ))
        val results = indexer.search("NullPointerException")
        assertTrue(results.any { it.id == "conv-npe" }, "Expected conv-npe in preview search results")
    }

    // SRCH-02 — projectPath field
    @Test
    fun `test search across projectPath field`() {
        // Use a single unique word (no hyphens) so StandardAnalyzer tokenizes it as-is
        indexer.addDocuments(listOf(
            makeMeta(id = "conv-plugin", projectPath = "/Users/ronen/claudepluginproject")
        ))
        val results = indexer.search("claudepluginproject")
        assertTrue(results.any { it.id == "conv-plugin" }, "Expected conv-plugin in projectPath search results")
    }

    // SRCH-02 — sessionId field
    @Test
    fun `test search across sessionId field`() {
        indexer.addDocuments(listOf(
            makeMeta(id = "conv-sess", sessionId = "abc-unique-session-xyz")
        ))
        val results = indexer.search("abc-unique-session-xyz")
        assertTrue(results.any { it.id == "conv-sess" }, "Expected conv-sess in sessionId search results")
    }

    // SRCH-02 — contentSnippet field
    @Test
    fun `test search across contentSnippet field`() {
        indexer.addDocuments(listOf(
            makeMeta(id = "conv-serial", contentSnippet = "Performing kotlinx serialization migration for the models")
        ))
        val results = indexer.search("serialization")
        assertTrue(results.any { it.id == "conv-serial" }, "Expected conv-serial in contentSnippet search results")
    }

    // SRCH-02 — model field
    @Test
    fun `test search across model field`() {
        val sonnetMeta = makeMeta(id = "conv-sonnet", model = "claude-sonnet-4-20250514")
        val opusMeta = makeMeta(id = "conv-opus", model = "claude-opus-4-20250514")
        val noModelMeta = makeMeta(id = "conv-nomodel", model = null)
        indexer.addDocuments(listOf(sonnetMeta, opusMeta, noModelMeta))

        val opusResults = indexer.search("opus")
        assertTrue(opusResults.any { it.id == "conv-opus" }, "Expected conv-opus in opus search results")
        assertFalse(opusResults.any { it.id == "conv-sonnet" }, "conv-sonnet should NOT appear in opus search results")
        assertFalse(opusResults.any { it.id == "conv-nomodel" }, "conv-nomodel should NOT appear in opus search results")

        val sonnetResults = indexer.search("sonnet")
        assertTrue(sonnetResults.any { it.id == "conv-sonnet" }, "Expected conv-sonnet in sonnet search results")
        assertFalse(sonnetResults.any { it.id == "conv-opus" }, "conv-opus should NOT appear in sonnet search results")
    }

    // SRCH-03
    @Test
    fun `test prefix matching`() {
        indexer.addDocuments(listOf(
            makeMeta(id = "conv-prefix", preview = "I am using claude for code review")
        ))
        val results = indexer.search("claud")
        assertFalse(results.isEmpty(), "Expected prefix match: 'claud' should find 'claude'")
        assertTrue(results.any { it.id == "conv-prefix" }, "Expected conv-prefix in prefix search results")
    }

    // SRCH-04
    @Test
    fun `test empty query returns empty list`() {
        val metas = (1..5).map { i -> makeMeta(id = "conv-$i", preview = "conversation number $i about some topic") }
        indexer.addDocuments(metas)

        val emptyResults = indexer.search("")
        assertTrue(emptyResults.isEmpty(), "Empty string query should return empty list")

        val whitespaceResults = indexer.search("   ")
        assertTrue(whitespaceResults.isEmpty(), "Whitespace-only query should return empty list")
    }

    // SRCH-05
    @Test
    fun `test concurrent reads during writes`() {
        val initialMetas = (1..10).map { i -> makeMeta(id = "init-$i", preview = "initial conversation $i") }
        indexer.addDocuments(initialMetas)

        val error = AtomicReference<Throwable?>(null)
        val startLatch = CountDownLatch(1)
        val writerDone = CountDownLatch(1)

        val writerThread = Thread {
            try {
                startLatch.await()
                val moreMetas = (11..110).map { i -> makeMeta(id = "extra-$i", preview = "extra conversation $i") }
                indexer.addDocuments(moreMetas)
            } catch (t: Throwable) {
                error.set(t)
            } finally {
                writerDone.countDown()
            }
        }
        writerThread.start()
        startLatch.countDown()

        try {
            repeat(50) {
                indexer.search("conversation")
            }
        } catch (t: Throwable) {
            error.set(t)
        }

        writerDone.await()
        val caught = error.get()
        if (caught != null) throw AssertionError("Concurrent access threw an exception", caught)
    }

    // SRCH-07
    @Test
    fun `test dispose closes without error`() {
        indexer.addDocuments(listOf(makeMeta(id = "conv-dispose", preview = "something to index")))
        indexer.search("something")

        // First dispose — should not throw
        indexer.dispose()

        // Second dispose — should also not throw (each close wrapped in try/catch)
        indexer.dispose()
    }

    @Test
    fun `test clear removes all documents`() {
        // Use a single unique word (no hyphens) so StandardAnalyzer tokenizes it as-is
        val metas = (1..5).map { i -> makeMeta(id = "conv-$i", preview = "uniquebeforeterm conversation $i") }
        indexer.addDocuments(metas)

        val beforeClear = indexer.search("uniquebeforeterm")
        assertFalse(beforeClear.isEmpty(), "Expected results before clear")

        indexer.clear()

        val afterClear = indexer.search("uniquebeforeterm")
        assertTrue(afterClear.isEmpty(), "Expected empty results after clear")
    }

    @Test
    fun `test search returns empty when no documents indexed`() {
        // indexer initialized in @BeforeEach but no addDocuments called
        val results = indexer.search("anything")
        assertTrue(results.isEmpty(), "Expected empty results when no documents indexed")
    }

    @Test
    fun `test updateDocument replaces existing on re-index`() {
        indexer.addDocuments(listOf(makeMeta(id = "conv-1", preview = "original message content")))
        indexer.addDocuments(listOf(makeMeta(id = "conv-1", preview = "updated message content")))

        val originalResults = indexer.search("original")
        assertTrue(originalResults.isEmpty(), "Expected 'original' to be gone after re-index")

        val updatedResults = indexer.search("updated")
        assertTrue(updatedResults.any { it.id == "conv-1" }, "Expected conv-1 when searching 'updated'")
    }
}
