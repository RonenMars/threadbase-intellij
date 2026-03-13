package com.claudehistory.ui.tree.nodes

import com.intellij.icons.AllIcons
import com.intellij.ide.projectView.PresentationData
import com.intellij.ui.treeStructure.SimpleNode

/**
 * Folder node representing a path segment in the project hierarchy.
 * Displays the path segment name with a folder icon and recursive conversation count.
 */
class PathSegmentNode(
    parent: SimpleNode?,
    val pathSegment: String,
    val fullPath: String
) : ClaudeTreeNode(parent) {

    private var children: List<SimpleNode> = emptyList()

    fun setChildren(list: List<SimpleNode>) {
        children = list
        cleanUpCache()
    }

    fun getChildNodes(): List<SimpleNode> = children

    override fun buildChildren(): Array<SimpleNode> {
        val sorted = children.sortedWith(Comparator { a, b ->
            val keyA = (a as? ClaudeTreeNode)?.sortKey ?: ""
            val keyB = (b as? ClaudeTreeNode)?.sortKey ?: ""
            keyA.compareTo(keyB)
        })
        return sorted.toTypedArray()
    }

    override fun update(presentation: PresentationData) {
        presentation.setPresentableText(pathSegment)
        presentation.setIcon(AllIcons.Nodes.Folder)
        val count = countConversations()
        presentation.setLocationString("($count)")
    }

    override val sortKey: String get() = pathSegment.lowercase()

    /**
     * Recursively counts the number of ConversationNode leaves under this node.
     */
    fun countConversations(): Int {
        var count = 0
        for (child in children) {
            when (child) {
                is ConversationNode -> count++
                is PathSegmentNode -> count += child.countConversations()
            }
        }
        return count
    }
}
