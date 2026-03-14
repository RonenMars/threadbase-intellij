package com.claudehistory.ui.tree

import com.claudehistory.core.filters.FilterOptions
import com.claudehistory.core.model.ConversationMeta
import com.claudehistory.services.HistoryService
import com.claudehistory.services.HistorySettings
import com.claudehistory.ui.tree.nodes.ConversationNode
import com.claudehistory.ui.tree.nodes.PathSegmentNode
import com.intellij.icons.AllIcons
import com.intellij.openapi.Disposable
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.claudehistory.ui.webview.ConversationEditorProvider
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.SearchTextField
import com.intellij.ui.SimpleTextAttributes
import com.intellij.ui.TreeSpeedSearch
import com.intellij.ui.PopupHandler
import com.intellij.ui.tree.AsyncTreeModel
import com.intellij.ui.tree.StructureTreeModel
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.tree.TreeUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.BorderLayout
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.JPanel
import javax.swing.Timer
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener
import javax.swing.tree.TreePath

/**
 * Main tool window panel containing the conversation tree backed by AsyncTreeModel.
 * Provides speed search, double-click to open, context menu stubs, empty state, and data loading.
 *
 * Implements TREE-01, TREE-06, TREE-07, TREE-08, TREE-09 (search wired via toolbar), TREE-10, TREE-14.
 */
class ConversationTreePanel(
    private val project: Project,
    private val disposable: Disposable
) : JPanel(BorderLayout()) {

    private val supervisorJob = SupervisorJob()
    internal val cs = CoroutineScope(supervisorJob + Dispatchers.Default)
    private val treeStructure = ConversationTreeStructure(project)
    private val structureModel = StructureTreeModel(treeStructure, disposable)
    private val asyncModel = AsyncTreeModel(structureModel, false, disposable)
    val tree = Tree(asyncModel)

    // Cached flat list for search and rebuild operations
    private var cachedMeta: List<ConversationMeta> = emptyList()

    init {
        Disposer.register(disposable) { supervisorJob.cancel() }

        // Tree appearance
        tree.isRootVisible = false
        tree.emptyText.text = "No conversations found"
        tree.emptyText.appendSecondaryText(
            "Start a Claude Code conversation to see it here",
            SimpleTextAttributes.GRAYED_ATTRIBUTES,
            null
        )

        // Speed search (TREE-07)
        TreeSpeedSearch.installOn(tree, false) { treePath ->
            val node = TreeUtil.getUserObject(treePath.lastPathComponent)
            when (node) {
                is ConversationNode -> node.meta.preview.take(60)
                is PathSegmentNode -> node.pathSegment
                else -> ""
            }
        }

        // Double-click handler (TREE-06)
        tree.addMouseListener(object : MouseAdapter() {
            override fun mouseClicked(e: MouseEvent) {
                if (e.clickCount == 2) {
                    val path: TreePath? = tree.selectionPath
                    val last = path?.lastPathComponent ?: return
                    val node = TreeUtil.getUserObject(last)
                    if (node is ConversationNode) {
                        openConversation(project, node.meta)
                    }
                }
            }
        })

        // Context menu stubs (TREE-08)
        val actionGroup = ConversationTreeActionGroup(tree)
        PopupHandler.installPopupMenu(tree, actionGroup, "ClaudeHistoryTreePopup")

        // Search field with 300ms debounce (TREE-09)
        val searchField = SearchTextField(true)
        searchField.textEditor.emptyText.text = "Search conversations..."
        var debounceTimer: Timer? = null
        searchField.addDocumentListener(object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = onTextChanged()
            override fun removeUpdate(e: DocumentEvent) = onTextChanged()
            override fun changedUpdate(e: DocumentEvent) = onTextChanged()
            private fun onTextChanged() {
                debounceTimer?.stop()
                debounceTimer = Timer(300) {
                    setSearchQuery(searchField.text)
                }.also { t ->
                    t.isRepeats = false
                    t.start()
                }
            }
        })

        // Toolbar (Refresh, Sort, DateFilter)
        val toolbar = createTreeToolbar(project, this)
        val toolbarAndSearch = JPanel(BorderLayout())
        toolbarAndSearch.add(searchField, BorderLayout.CENTER)
        toolbarAndSearch.add(toolbar.component, BorderLayout.EAST)

        // Main layout: search+toolbar at top, tree below
        add(toolbarAndSearch, BorderLayout.NORTH)
        add(ScrollPaneFactory.createScrollPane(tree), BorderLayout.CENTER)
    }

    /**
     * Triggers initial data load: initializes HistoryService, applies filters, rebuilds tree.
     * Must be called from any thread — uses project CoroutineScope for background execution.
     */
    fun loadData() {
        treeStructure.showLoading()
        structureModel.invalidateAsync()
        cs.launch {
            val service = HistoryService.getInstance(project)
            service.ensureInitialized()
            val settings = HistorySettings.getInstance()
            cachedMeta = service.getAllMeta()
            val metas = service.getFilteredMeta(FilterOptions(dateRange = settings.dateRange, sortBy = settings.sortOption))
            withContext(Dispatchers.Main) {
                treeStructure.rebuild(metas, settings.sortOption)
                structureModel.invalidateAsync()
            }
        }
    }

    /**
     * Rebuilds tree from live service data using current sort/filter settings.
     * Skips ensureInitialized — data is already loaded.
     */
    fun rebuildTree() {
        val settings = HistorySettings.getInstance()
        val service = HistoryService.getInstance(project)
        cachedMeta = service.getAllMeta()
        val metas = service.getFilteredMeta(FilterOptions(dateRange = settings.dateRange, sortBy = settings.sortOption))
        treeStructure.rebuild(metas, settings.sortOption)
        structureModel.invalidateAsync()
    }

    /**
     * Filters the tree to show only conversations matching the search query.
     * If query is blank, reverts to full filtered/sorted view.
     */
    fun setSearchQuery(query: String) {
        val settings = HistorySettings.getInstance()
        if (query.isBlank()) {
            rebuildTree()
            return
        }
        settings.lastSearchQuery = query
        val service = HistoryService.getInstance(project)
        val searchResults = service.search(query)
        val matchingIds = searchResults.map { it.id }.toSet()
        val filtered = cachedMeta.filter { it.id in matchingIds }
        treeStructure.rebuild(filtered, settings.sortOption)
        structureModel.invalidateAsync()
    }

    /** Returns the underlying Tree component for use as toolbar target component. */
    fun treeComponent(): Tree = tree

    private fun openConversation(project: Project, meta: ConversationMeta) {
        val virtualFile = ConversationEditorProvider.getOrCreateVirtualFile(meta)
        ApplicationManager.getApplication().invokeLater {
            FileEditorManager.getInstance(project).openFile(virtualFile, true)
        }
    }

    /**
     * Context menu action group. Provides different actions depending on the selected node type.
     * All stub actions call Messages.showInfoMessage as placeholders for future phases.
     */
    private class ConversationTreeActionGroup(private val tree: Tree) : DefaultActionGroup() {
        override fun getChildren(e: AnActionEvent?): Array<AnAction> {
            val path = tree.selectionPath ?: return emptyArray()
            val node = TreeUtil.getUserObject(path.lastPathComponent)
            return when (node) {
                is ConversationNode -> arrayOf(
                    object : AnAction("Open Conversation", "Open conversation in editor tab", AllIcons.Actions.Preview) {
                        override fun getActionUpdateThread() = ActionUpdateThread.BGT
                        override fun actionPerformed(e: AnActionEvent) {
                            val project = e.project ?: return
                            val virtualFile = ConversationEditorProvider.getOrCreateVirtualFile(node.meta)
                            ApplicationManager.getApplication().invokeLater {
                                FileEditorManager.getInstance(project).openFile(virtualFile, true)
                            }
                        }
                    },
                    stubAction("Resume in Terminal", AllIcons.Debugger.Console, "Coming in Phase 7"),
                    stubAction("Export", AllIcons.ToolbarDecorator.Export, "Coming in Phase 8"),
                    copySessionIdAction(node.meta.sessionId)
                )
                is PathSegmentNode -> arrayOf(
                    stubAction("Browse Folder", AllIcons.Nodes.Folder, "Coming in Phase 6")
                )
                else -> emptyArray()
            }
        }

        private fun stubAction(text: String, icon: javax.swing.Icon?, message: String): AnAction {
            return object : AnAction(text, text, icon) {
                override fun getActionUpdateThread() = ActionUpdateThread.BGT
                override fun actionPerformed(e: AnActionEvent) {
                    val project = e.project ?: return
                    ApplicationManager.getApplication().invokeLater {
                        Messages.showInfoMessage(project, message, text)
                    }
                }
            }
        }

        private fun copySessionIdAction(sessionId: String): AnAction {
            return object : AnAction("Copy Session ID", "Copy session ID to clipboard", AllIcons.Actions.Copy) {
                override fun getActionUpdateThread() = ActionUpdateThread.BGT
                override fun actionPerformed(e: AnActionEvent) {
                    val clipboard = java.awt.Toolkit.getDefaultToolkit().systemClipboard
                    clipboard.setContents(java.awt.datatransfer.StringSelection(sessionId), null)
                }
            }
        }
    }
}
