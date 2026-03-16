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
import com.claudehistory.core.profiles.ProfileManager
import com.claudehistory.terminal.TerminalManager
import com.claudehistory.ui.webview.ConversationEditorProvider
import com.claudehistory.core.export.ExportFormatter
import com.claudehistory.core.model.ExportFormat
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.fileChooser.FileChooserFactory
import com.intellij.openapi.fileChooser.FileSaverDescriptor
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.ide.CopyPasteManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import java.awt.datatransfer.StringSelection
import java.io.File
import com.intellij.ui.AnimatedIcon
import com.intellij.ui.ScrollPaneFactory
import com.intellij.ui.SearchTextField
import com.intellij.util.ui.UIUtil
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
import java.awt.AlphaComposite
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.JComponent
import javax.swing.JLabel
import javax.swing.JLayeredPane
import javax.swing.JPanel
import javax.swing.SwingConstants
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

    private val treeScrollPane = ScrollPaneFactory.createScrollPane(tree)
    private val loadingOverlay = object : JPanel() {
        init { isOpaque = false }
        override fun paintComponent(g: Graphics) {
            val g2 = g.create() as Graphics2D
            try {
                g2.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.5f)
                g2.color = UIUtil.getPanelBackground()
                g2.fillRect(0, 0, width, height)
            } finally {
                g2.dispose()
            }
        }
    }
    private val loadingLabel = JLabel("Loading...", SwingConstants.CENTER).also { it.alignmentX = 0.5f }
    private val spinnerComponent: JPanel = run {
        val scale = 1.5
        val baseIcon = AnimatedIcon.Default()
        val iconComp = object : JComponent() {
            override fun paintComponent(g: Graphics) {
                val g2 = g.create() as Graphics2D
                try {
                    g2.scale(scale, scale)
                    baseIcon.paintIcon(this, g2, 0, 0)
                } finally {
                    g2.dispose()
                }
            }
            override fun getPreferredSize() = Dimension(
                (baseIcon.iconWidth * scale).toInt(),
                (baseIcon.iconHeight * scale).toInt()
            )
            override fun getMinimumSize() = preferredSize
            override fun getMaximumSize() = preferredSize
        }.also { it.alignmentX = 0.5f }
        JPanel().apply {
            isOpaque = false
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(iconComp)
            add(Box.createVerticalStrut(8))
            add(loadingLabel)
        }
    }
    private val treeContainer = object : JLayeredPane() {
        override fun doLayout() {
            val w = width; val h = height
            for (comp in components) {
                if (comp === spinnerComponent) {
                    val sw = spinnerComponent.preferredSize.width
                    val sh = spinnerComponent.preferredSize.height
                    comp.setBounds((w - sw) / 2, (h - sh) / 2, sw, sh)
                } else {
                    comp.setBounds(0, 0, w, h)
                }
            }
        }
    }

    // Cached flat list for search and rebuild operations
    private var cachedMeta: List<ConversationMeta> = emptyList()

    // Exposed so FocusSearchAction can request focus on the search field
    internal val searchTextField = SearchTextField(true)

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
                if (e.clickCount == 2 && javax.swing.SwingUtilities.isLeftMouseButton(e)) {
                    val path = tree.getPathForLocation(e.x, e.y) ?: return
                    val node = TreeUtil.getUserObject(path.lastPathComponent)
                    if (node is ConversationNode) {
                        openConversation(project, node.meta)
                    }
                }
            }
        })

        // Context menu (TREE-08) — show popup for both ConversationNode and PathSegmentNode
        val actionGroup = ConversationTreeActionGroup(project, tree, cs)
        tree.addMouseListener(object : PopupHandler() {
            override fun invokePopup(comp: java.awt.Component, x: Int, y: Int) {
                val path = tree.getPathForLocation(x, y) ?: return
                val node = TreeUtil.getUserObject(path.lastPathComponent)
                if (node !is ConversationNode && node !is PathSegmentNode) return
                com.intellij.openapi.actionSystem.ActionManager.getInstance()
                    .createActionPopupMenu("ClaudeHistoryTreePopup", actionGroup)
                    .component.show(comp, x, y)
            }
        })

        // Search field with 300ms debounce (TREE-09)
        searchTextField.textEditor.emptyText.text = "Search conversations..."
        var debounceTimer: Timer? = null
        searchTextField.addDocumentListener(object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = onTextChanged()
            override fun removeUpdate(e: DocumentEvent) = onTextChanged()
            override fun changedUpdate(e: DocumentEvent) = onTextChanged()
            private fun onTextChanged() {
                debounceTimer?.stop()
                debounceTimer = Timer(300) {
                    setSearchQuery(searchTextField.text)
                }.also { t ->
                    t.isRepeats = false
                    t.start()
                }
            }
        })

        // Toolbar (Refresh, Sort, DateFilter)
        val toolbar = createTreeToolbar(project, this)
        val toolbarAndSearch = JPanel(BorderLayout())
        toolbarAndSearch.add(searchTextField, BorderLayout.CENTER)
        toolbarAndSearch.add(toolbar.component, BorderLayout.EAST)

        // Main layout: search+toolbar at top, tree below
        treeContainer.add(treeScrollPane)
        treeContainer.setLayer(treeScrollPane, JLayeredPane.DEFAULT_LAYER)
        add(toolbarAndSearch, BorderLayout.NORTH)
        add(treeContainer, BorderLayout.CENTER)
    }

    /**
     * Triggers initial data load: initializes HistoryService, applies filters, rebuilds tree.
     * Must be called from any thread — uses project CoroutineScope for background execution.
     */
    internal fun updateLoadingProgress(count: Int) {
        javax.swing.SwingUtilities.invokeLater {
            loadingLabel.text = "Loading... ($count scanned)"
        }
    }

    internal fun startLoading() {
        loadingLabel.text = "Loading..."
        tree.emptyText.clear()
        treeContainer.add(loadingOverlay)
        treeContainer.setLayer(loadingOverlay, JLayeredPane.PALETTE_LAYER)
        treeContainer.add(spinnerComponent)
        treeContainer.setLayer(spinnerComponent, JLayeredPane.POPUP_LAYER)
        treeContainer.revalidate()
        treeContainer.repaint()
    }

    private fun stopLoading() {
        treeContainer.remove(loadingOverlay)
        treeContainer.remove(spinnerComponent)
        treeContainer.revalidate()
        treeContainer.repaint()
        tree.emptyText.text = "No conversations found"
        tree.emptyText.appendSecondaryText(
            "Start a Claude Code conversation to see it here",
            SimpleTextAttributes.GRAYED_ATTRIBUTES,
            null
        )
    }

    fun loadData() {
        cs.launch {
            val service = HistoryService.getInstance(project)
            service.ensureInitialized { count -> updateLoadingProgress(count) }
            val settings = HistorySettings.getInstance()
            cachedMeta = service.getAllMeta()
            val metas = service.getFilteredMeta(FilterOptions(dateRange = settings.dateRange, sortBy = settings.sortOption))
            withContext(Dispatchers.Main) {
                treeStructure.rebuild(metas, settings.sortOption)
                structureModel.invalidateAsync().thenRun {
                    ApplicationManager.getApplication().invokeLater {
                        TreeUtil.promiseExpand(tree, 2)
                    }
                }
                stopLoading()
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
        structureModel.invalidateAsync().thenRun {
            ApplicationManager.getApplication().invokeLater {
                TreeUtil.promiseExpand(tree, 2)
            }
        }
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

    /** Focuses the search text field and selects all text. Called by FocusSearchAction. */
    fun focusSearch() {
        searchTextField.textEditor.requestFocusInWindow()
        searchTextField.textEditor.selectAll()
    }

    private fun openConversation(project: Project, meta: ConversationMeta) {
        val virtualFile = ConversationEditorProvider.getOrCreateVirtualFile(meta)
        ApplicationManager.getApplication().invokeLater {
            FileEditorManager.getInstance(project).openFile(virtualFile, true)
        }
    }

    /**
     * Context menu action group. Provides different actions depending on the selected node type.
     * ConversationNode: Open, Resume, Export, Copy Session ID.
     * PathSegmentNode: Browse Folder (stub).
     */
    private class ConversationTreeActionGroup(
        private val project: Project,
        private val tree: Tree,
        private val cs: CoroutineScope
    ) : DefaultActionGroup() {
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
                    object : AnAction("Resume in Terminal", "Resume this Claude session in the terminal", AllIcons.Debugger.Console) {
                        override fun getActionUpdateThread() = ActionUpdateThread.BGT
                        override fun actionPerformed(e: AnActionEvent) {
                            val project = e.project ?: return
                            val profiles = ProfileManager.loadSharedProfiles()
                            val configDir = ProfileManager.resolveConfigDir(profiles, node.meta.account)
                            TerminalManager.getInstance(project).resumeSession(
                                node.meta.sessionId,
                                node.meta.projectPath,
                                configDir
                            )
                        }
                    },
                    exportAction(node),
                    copySessionIdAction(node.meta.sessionId)
                )
                is PathSegmentNode -> arrayOf(browseFolderAction(node))
                else -> emptyArray()
            }
        }

        private fun exportAction(node: ConversationNode): AnAction {
            return object : AnAction("Export...", "Export conversation to file", AllIcons.ToolbarDecorator.Export) {
                override fun getActionUpdateThread() = ActionUpdateThread.BGT
                override fun actionPerformed(e: AnActionEvent) {
                    val format = Messages.showDialog(
                        project,
                        "Choose export format:",
                        "Export Conversation",
                        arrayOf("Markdown", "JSON", "Plain Text"),
                        0,
                        Messages.getQuestionIcon()
                    )
                    if (format < 0) return
                    val exportFormat = when (format) {
                        0 -> ExportFormat.MARKDOWN
                        1 -> ExportFormat.JSON
                        else -> ExportFormat.TEXT
                    }
                    cs.launch {
                        try {
                            val service = HistoryService.getInstance(project)
                            val conversation = service.loadConversation(node.meta.id) ?: return@launch
                            val content = ExportFormatter.buildExportContent(conversation, exportFormat)
                            ApplicationManager.getApplication().invokeLater {
                                val descriptor = FileSaverDescriptor(
                                    "Export Conversation",
                                    "Save conversation as ${exportFormat.name.lowercase()}",
                                    content.extension
                                )
                                val dialog = FileChooserFactory.getInstance()
                                    .createSaveFileDialog(descriptor, project)
                                val result = dialog.save(
                                    null as com.intellij.openapi.vfs.VirtualFile?,
                                    content.defaultFilename
                                )
                                result?.file?.let { file ->
                                    File(file.path).writeText(content.content)
                                    NotificationGroupManager.getInstance()
                                        .getNotificationGroup("Claude History")
                                        .createNotification(
                                            "Export complete",
                                            "Saved to ${file.name}",
                                            NotificationType.INFORMATION
                                        )
                                        .notify(project)
                                }
                            }
                        } catch (ex: Exception) {
                            com.intellij.openapi.diagnostic.Logger
                                .getInstance(ConversationTreeActionGroup::class.java)
                                .warn("Export failed for conversation ${node.meta.id}", ex)
                        }
                    }
                }
            }
        }

        private fun copySessionIdAction(sessionId: String): AnAction {
            return object : AnAction("Copy Session ID", "Copy session ID to clipboard", AllIcons.Actions.Copy) {
                override fun getActionUpdateThread() = ActionUpdateThread.BGT
                override fun actionPerformed(e: AnActionEvent) {
                    CopyPasteManager.getInstance().setContents(StringSelection(sessionId))
                }
            }
        }

        private fun browseFolderAction(node: PathSegmentNode): AnAction {
            return object : AnAction("Browse Folder", "Browse this folder", AllIcons.Nodes.Folder) {
                override fun getActionUpdateThread() = ActionUpdateThread.BGT
                override fun actionPerformed(e: AnActionEvent) {
                    NotificationGroupManager.getInstance()
                        .getNotificationGroup("Claude History")
                        .createNotification(
                            "Browse Folder",
                            "Folder browsing coming in a future release.",
                            NotificationType.INFORMATION
                        )
                        .notify(project)
                }
            }
        }
    }
}
