package com.claudehistory.ui.tree.nodes

import com.intellij.ui.treeStructure.CachingSimpleNode
import com.intellij.ui.treeStructure.SimpleNode

/**
 * Abstract base class for all nodes in the Claude History tree.
 * Extends CachingSimpleNode for IntelliJ tree compatibility.
 */
abstract class ClaudeTreeNode(parent: SimpleNode?) : CachingSimpleNode(parent) {

    /** Sort key used to order siblings within a parent node. */
    abstract val sortKey: String

    override fun getEqualityObjects(): Array<Any> = arrayOf(name, javaClass)
}
