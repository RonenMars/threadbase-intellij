package com.claudehistory.ui.tree

import com.claudehistory.core.filters.ConversationFilters
import com.claudehistory.core.model.ConversationMeta
import com.claudehistory.core.model.SortOption
import com.claudehistory.ui.tree.nodes.ConversationNode
import com.claudehistory.ui.tree.nodes.PathSegmentNode
import com.intellij.ide.projectView.PresentationData
import com.intellij.openapi.project.Project
import com.intellij.ui.treeStructure.CachingSimpleNode
import com.intellij.ui.treeStructure.SimpleNode
import com.intellij.ui.treeStructure.SimpleTreeStructure

/**
 * SimpleTreeStructure that groups ConversationMeta objects by project path
 * into a nested folder hierarchy with single-child compaction.
 *
 * Used by Plan 02 to back an AsyncTreeModel in the tool window.
 */
class ConversationTreeStructure(private val project: Project) : SimpleTreeStructure() {

    private val rootNode = RootNode()

    override fun getRootElement(): Any = rootNode

    /**
     * Rebuilds the tree from the given conversation list.
     * Groups by projectPath, sorts within groups, builds a path-segment tree,
     * and compacts single-child chains.
     *
     * @param conversations The flat list of all conversations to display.
     * @param sortOption    How to order conversations within each folder.
     */
    fun rebuild(conversations: List<ConversationMeta>, sortOption: SortOption = SortOption.RECENT) {
        val grouped = conversations.groupBy { it.projectPath }
        val sortedGrouped = grouped.mapValues { (_, list) ->
            ConversationFilters.applySorting(list, sortOption)
        }
        val topLevelNodes = buildFileTree(sortedGrouped)
        val compacted = topLevelNodes.map { compactTree(it) }
        rootNode.setTopLevelChildren(compacted)
        rootNode.cleanUpCache()
    }

    /**
     * Builds a tree of PathSegmentNode and ConversationNode objects from grouped conversations.
     * Each project path is split by "/" and nested into the tree structure.
     *
     * @return The top-level list of PathSegmentNode objects (one per unique root path segment).
     */
    internal fun buildFileTree(grouped: Map<String, List<ConversationMeta>>): List<PathSegmentNode> {
        // Map from fullPath -> PathSegmentNode for the entire tree
        val nodeMap = mutableMapOf<String, PathSegmentNode>()
        // Map from fullPath -> mutable list of children
        val childrenMap = mutableMapOf<String, MutableList<SimpleNode>>()
        val topLevel = mutableListOf<PathSegmentNode>()

        for ((projectPath, conversations) in grouped) {
            val rawSegments = projectPath.split("/").filter { it.isNotEmpty() }
            if (rawSegments.isEmpty()) continue

            // Ensure all ancestor PathSegmentNodes exist
            var accumulatedPath = ""
            for ((index, segment) in rawSegments.withIndex()) {
                val parentPath = accumulatedPath
                accumulatedPath = if (accumulatedPath.isEmpty()) segment else "$accumulatedPath/$segment"

                if (!nodeMap.containsKey(accumulatedPath)) {
                    val parentNode: SimpleNode? = if (parentPath.isEmpty()) null else nodeMap[parentPath]
                    val node = PathSegmentNode(parentNode, segment, accumulatedPath)
                    nodeMap[accumulatedPath] = node
                    childrenMap[accumulatedPath] = mutableListOf()

                    if (parentPath.isEmpty()) {
                        topLevel.add(node)
                    } else {
                        childrenMap[parentPath]?.add(node)
                    }
                }
            }

            // Add conversation leaf nodes under the deepest path segment
            val leafPath = rawSegments.joinToString("/")
            val leafChildren = childrenMap[leafPath]
            if (leafChildren != null) {
                val leafNode = nodeMap[leafPath]
                for (meta in conversations) {
                    leafChildren.add(ConversationNode(leafNode, meta))
                }
            }
        }

        // Assign children to each PathSegmentNode: directories first (alphabetical), then files (alphabetical)
        for ((path, node) in nodeMap) {
            val children = childrenMap[path] ?: emptyList()
            val sorted = children.sortedWith(compareBy(
                { if (it is PathSegmentNode) 0 else 1 },
                { when (it) {
                    is PathSegmentNode -> it.pathSegment.lowercase()
                    is ConversationNode -> it.meta.preview.lowercase()
                    else -> ""
                }}
            ))
            node.setChildren(sorted)
        }

        return topLevel.sortedBy { it.pathSegment.lowercase() }
    }

    /**
     * Collapses single-child PathSegmentNode chains.
     * If a node has exactly one child that is also a PathSegmentNode, the two
     * are merged into a single node with a combined path segment (e.g., "Users/ronen").
     *
     * Recursion continues until no more collapsible chains remain.
     *
     * @param node The PathSegmentNode to potentially compact.
     * @return The (possibly new) node after compaction.
     */
    internal fun compactTree(node: PathSegmentNode): PathSegmentNode {
        // First, recursively compact children
        val rawChildren = node.getChildNodes()
        val compactedChildren: List<SimpleNode> = rawChildren.map { child ->
            if (child is PathSegmentNode) compactTree(child) else child
        }

        // Check if this node has exactly one child that is a PathSegmentNode
        if (compactedChildren.size == 1 && compactedChildren[0] is PathSegmentNode) {
            val onlyChild = compactedChildren[0] as PathSegmentNode
            val mergedSegment = "${node.pathSegment}/${onlyChild.pathSegment}"
            val mergedPath = onlyChild.fullPath
            val merged = PathSegmentNode(node.parent, mergedSegment, mergedPath)
            // The merged node inherits the only child's children
            merged.setChildren(onlyChild.getChildNodes())
            return merged
        }

        // Update children list in case they were compacted
        node.setChildren(compactedChildren)
        return node
    }

    /**
     * Internal root node with no meaningful presentation.
     * Holds top-level path segment nodes as children.
     */
    private inner class RootNode : CachingSimpleNode(null as SimpleNode?) {
        private var topLevelChildren: List<SimpleNode> = emptyList()

        fun setTopLevelChildren(children: List<SimpleNode>) {
            topLevelChildren = children
            cleanUpCache()
        }

        override fun buildChildren(): Array<SimpleNode> = topLevelChildren.toTypedArray()

        override fun update(presentation: PresentationData) {
            presentation.setPresentableText("root")
        }
    }
}
