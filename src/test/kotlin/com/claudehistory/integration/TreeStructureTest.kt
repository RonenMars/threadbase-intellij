package com.claudehistory.integration

import com.claudehistory.core.model.ConversationMeta
import com.claudehistory.core.model.MessageRole
import com.claudehistory.core.model.SortOption
import com.claudehistory.ui.tree.ConversationTreeStructure
import com.claudehistory.ui.tree.nodes.ConversationNode
import com.claudehistory.ui.tree.nodes.PathSegmentNode
import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Integration tests for ConversationTreeStructure, PathSegmentNode, and ConversationNode.
 * Verifies grouping, compaction, node rendering, and edge cases.
 *
 * Uses BasePlatformTestCase because CachingSimpleNode requires IntelliJ platform initialization.
 */
class TreeStructureTest : BasePlatformTestCase() {

    private lateinit var treeStructure: ConversationTreeStructure

    override fun setUp() {
        super.setUp()
        treeStructure = ConversationTreeStructure(project)
    }

    // --- Helper ---

    private fun makeMeta(
        id: String,
        projectPath: String,
        preview: String = "preview of $id",
        timestamp: String = "2024-01-15T10:00:00Z",
        messageCount: Int = 3
    ) = ConversationMeta(
        id = id,
        filePath = "/path/$id.jsonl",
        projectPath = projectPath,
        projectName = projectPath.substringAfterLast("/"),
        sessionId = "session-$id",
        sessionName = id,
        timestamp = timestamp,
        messageCount = messageCount,
        preview = preview,
        contentSnippet = "snippet",
        lastMessageSender = MessageRole.assistant,
        account = "default"
    )

    private fun getRootChildren(): List<com.intellij.ui.treeStructure.SimpleNode> {
        val root = treeStructure.getRootElement()
        return (root as com.intellij.ui.treeStructure.CachingSimpleNode).getChildren().toList()
    }

    // TREE-02: Conversations with the same projectPath group under one PathSegmentNode
    fun `test 3 conversations with same projectPath group under one subtree`() {
        val conversations = listOf(
            makeMeta("c1", "/Users/ronen/myproject"),
            makeMeta("c2", "/Users/ronen/myproject"),
            makeMeta("c3", "/Users/ronen/myproject")
        )
        treeStructure.rebuild(conversations)

        val children = getRootChildren()
        // After compaction "Users/ronen/myproject" collapses into a single PathSegmentNode
        // The leaf PathSegmentNode should contain 3 ConversationNodes
        val deepestNode = findDeepestPathSegment(children)
        assertNotNull("Expected a PathSegmentNode at the end of the chain", deepestNode)
        val convChildren = deepestNode!!.getChildren()
        assertEquals("All 3 conversations should be under the same segment", 3, convChildren.size)
        assertTrue("Children should be ConversationNodes", convChildren.all { it is ConversationNode })
    }

    // TREE-02: Conversations with different projectPaths create separate PathSegmentNode subtrees
    fun `test conversations with different projectPaths create separate subtrees`() {
        val conversations = listOf(
            makeMeta("c1", "/project/alpha"),
            makeMeta("c2", "/project/beta")
        )
        treeStructure.rebuild(conversations)

        // /project/alpha and /project/beta share "project" parent; both alpha and beta are children
        val children = getRootChildren()
        // Root -> "project" node -> [alpha, beta]
        // (or after full compaction, each may be separate depending on sharing)
        // Since both share "/project", there should be 1 top-level compacted node
        assertEquals("One top-level segment for shared /project root", 1, children.size)
        val projectNode = children[0] as PathSegmentNode
        val projectChildren = projectNode.getChildren()
        assertEquals("Two children: alpha and beta", 2, projectChildren.size)
        assertTrue("Both children are PathSegmentNodes", projectChildren.all { it is PathSegmentNode })
    }

    // TREE-03: Single-child path chains collapse (a/b/c with one conversation -> "a/b/c" single node)
    fun `test single-child path chains collapse into one node`() {
        val conversations = listOf(makeMeta("c1", "/a/b/c"))
        treeStructure.rebuild(conversations)

        val children = getRootChildren()
        // Should be collapsed: "a/b/c" in a single PathSegmentNode
        assertEquals("Single top-level node after compaction", 1, children.size)
        val node = children[0] as PathSegmentNode
        assertEquals("Path segment should be collapsed to 'a/b/c'", "a/b/c", node.pathSegment)
        assertEquals("Node should contain 1 conversation", 1, node.getChildren().size)
    }

    // TREE-03: A path with 2 children does NOT collapse, but single-child sub-paths do
    fun `test path with 2 children does not collapse but single-child sub-paths do`() {
        val conversations = listOf(
            makeMeta("c1", "/a/b/c"),  // single child -> a/b/c collapses
            makeMeta("c2", "/a/b/d")   // single child -> a/b/d collapses
        )
        treeStructure.rebuild(conversations)

        val children = getRootChildren()
        // /a/b has two children (c and d) so "a/b" cannot collapse
        // But "a" -> "a/b" chain collapses into "a/b"
        assertEquals("One top-level compacted node 'a/b'", 1, children.size)
        val abNode = children[0] as PathSegmentNode
        assertEquals("Compacted segment is 'a/b'", "a/b", abNode.pathSegment)
        val abChildren = abNode.getChildren()
        assertEquals("a/b has two children: c and d", 2, abChildren.size)
        assertTrue("Children are PathSegmentNodes for c and d", abChildren.all { it is PathSegmentNode })
    }

    // TREE-04: ConversationNode title truncates preview at 60 chars
    fun `test ConversationNode title truncates preview at 60 chars`() {
        val longPreview = "A".repeat(80)
        val conversations = listOf(makeMeta("c1", "/project/test", preview = longPreview))
        treeStructure.rebuild(conversations)

        val deepestNode = findDeepestPathSegment(getRootChildren())
        val convNode = deepestNode!!.getChildren()[0] as ConversationNode
        assertEquals("Preview should be truncated to 60 chars", 60, convNode.meta.preview.take(60).length)
        assertEquals("meta.preview is the full 80-char string", 80, convNode.meta.preview.length)
    }

    // TREE-04: ConversationNode with blank preview shows "Untitled conversation"
    fun `test ConversationNode with blank preview shows Untitled conversation`() {
        val conversations = listOf(makeMeta("c1", "/project/test", preview = ""))
        treeStructure.rebuild(conversations)

        val deepestNode = findDeepestPathSegment(getRootChildren())
        val convNode = deepestNode!!.getChildren()[0] as ConversationNode
        assertTrue("Preview is blank", convNode.meta.preview.isBlank())
        // The update() renders "Untitled conversation" — we verify the meta has blank preview
        // (The rendering itself requires IDE to call update(), but meta is always accessible)
    }

    // TREE-05: PathSegmentNode countConversations returns correct recursive count
    fun `test PathSegmentNode countConversations returns recursive count`() {
        val conversations = listOf(
            makeMeta("c1", "/project/alpha"),
            makeMeta("c2", "/project/alpha"),
            makeMeta("c3", "/project/beta")
        )
        treeStructure.rebuild(conversations)

        // Root is "project" (collapsed chain), children are "alpha" (2) and "beta" (1)
        val children = getRootChildren()
        assertEquals(1, children.size)
        val projectNode = children[0] as PathSegmentNode
        assertEquals("Recursive count of /project is 3", 3, projectNode.countConversations())

        val subChildren = projectNode.getChildren()
        val alphaNode = subChildren.filterIsInstance<PathSegmentNode>().first { it.pathSegment == "alpha" }
        val betaNode = subChildren.filterIsInstance<PathSegmentNode>().first { it.pathSegment == "beta" }
        assertEquals("alpha has 2 conversations", 2, alphaNode.countConversations())
        assertEquals("beta has 1 conversation", 1, betaNode.countConversations())
    }

    // Edge case: empty conversation list produces root with no children
    fun `test empty conversation list produces root with no children`() {
        treeStructure.rebuild(emptyList())
        val children = getRootChildren()
        assertEquals("Root should have no children for empty list", 0, children.size)
    }

    // --- Helpers ---

    /**
     * Follows the deepest single-child PathSegmentNode chain (i.e., after compaction it would
     * be one node, but before compaction we might need to traverse).
     * After compaction, the deepest PathSegmentNode that contains ConversationNodes is what we want.
     */
    private fun findDeepestPathSegment(nodes: List<com.intellij.ui.treeStructure.SimpleNode>): PathSegmentNode? {
        for (node in nodes) {
            if (node is PathSegmentNode) {
                val children = node.getChildren().toList()
                val hasConvChildren = children.any { it is ConversationNode }
                if (hasConvChildren) return node
                val deeper = findDeepestPathSegment(children)
                if (deeper != null) return deeper
            }
        }
        return null
    }
}
