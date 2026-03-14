package com.claudehistory.ui.tree

import com.claudehistory.core.model.DateRangeOption
import com.claudehistory.core.model.SortOption
import com.claudehistory.services.HistoryService
import com.claudehistory.services.HistorySettings
import com.intellij.icons.AllIcons
import com.intellij.openapi.actionSystem.ActionManager
import com.intellij.openapi.actionSystem.ActionToolbar
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.DefaultActionGroup
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.popup.JBPopupFactory
import com.intellij.openapi.ui.popup.util.BaseListPopupStep
import com.intellij.openapi.ui.popup.PopupStep
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Creates the toolbar for the conversation tree panel.
 * Contains RefreshAction, SortAction, and DateFilterAction.
 *
 * The search field is added directly to the panel layout (not as an ActionGroup action)
 * because SearchTextField integrates better as a Swing component above the tree.
 */
fun createTreeToolbar(project: Project, panel: ConversationTreePanel): ActionToolbar {
    val group = DefaultActionGroup()
    group.add(RefreshAction(project, panel))
    group.addSeparator()
    group.add(SortAction(panel))
    group.add(DateFilterAction(panel))

    val toolbar = ActionManager.getInstance()
        .createActionToolbar("ClaudeHistoryToolbar", group, true)
    toolbar.targetComponent = panel
    return toolbar
}

/**
 * Refresh action — re-scans conversations via HistoryService.refresh() then reloads the tree.
 * Satisfies TREE-11.
 */
class RefreshAction(
    private val project: Project,
    private val panel: ConversationTreePanel
) : AnAction("Refresh", "Re-scan conversations", AllIcons.Actions.Refresh) {

    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        panel.startLoading()
        panel.cs.launch {
            val service = HistoryService.getInstance(project)
            service.refresh { count -> panel.updateLoadingProgress(count) }
            panel.loadData()
        }
    }
}

/**
 * Sort action — shows a list popup with sort options.
 * Persists selection to HistorySettings and rebuilds the tree.
 * Satisfies TREE-12.
 */
class SortAction(
    private val panel: ConversationTreePanel
) : AnAction("Sort", "Change sort order", AllIcons.ObjectBrowser.Sorted) {

    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val options = SortOption.entries
        val step = object : BaseListPopupStep<SortOption>("Sort Conversations", options) {
            override fun getTextFor(value: SortOption): String = when (value) {
                SortOption.RECENT -> "Recent First"
                SortOption.OLDEST -> "Oldest First"
                SortOption.MOST_MESSAGES -> "Most Messages"
                SortOption.LEAST_MESSAGES -> "Least Messages"
                SortOption.ALPHABETICAL -> "Alphabetical"
            }

            override fun onChosen(selectedValue: SortOption, finalChoice: Boolean): PopupStep<*>? {
                HistorySettings.getInstance().sortOption = selectedValue
                panel.rebuildTree()
                return FINAL_CHOICE
            }
        }
        val currentSort = HistorySettings.getInstance().sortOption
        step.defaultOptionIndex = options.indexOf(currentSort).coerceAtLeast(0)

        val popup = JBPopupFactory.getInstance().createListPopup(step)
        val inputEvent = e.inputEvent
        if (inputEvent != null) {
            popup.showUnderneathOf(inputEvent.component)
        } else {
            popup.showInFocusCenter()
        }
    }
}

/**
 * Date filter action — shows a list popup with date range presets.
 * Persists selection to HistorySettings and rebuilds the tree.
 * Satisfies TREE-13.
 */
class DateFilterAction(
    private val panel: ConversationTreePanel
) : AnAction("Filter by Date", "Filter conversations by date range", AllIcons.General.Filter) {

    override fun getActionUpdateThread() = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val options = DateRangeOption.entries
        val step = object : BaseListPopupStep<DateRangeOption>("Filter by Date", options) {
            override fun getTextFor(value: DateRangeOption): String = when (value) {
                DateRangeOption.ALL -> "All Time"
                DateRangeOption.TODAY -> "Today"
                DateRangeOption.WEEK -> "This Week"
                DateRangeOption.MONTH -> "This Month"
            }

            override fun onChosen(selectedValue: DateRangeOption, finalChoice: Boolean): PopupStep<*>? {
                HistorySettings.getInstance().dateRange = selectedValue
                panel.rebuildTree()
                return FINAL_CHOICE
            }
        }
        val currentRange = HistorySettings.getInstance().dateRange
        step.defaultOptionIndex = options.indexOf(currentRange).coerceAtLeast(0)

        val popup = JBPopupFactory.getInstance().createListPopup(step)
        val inputEvent = e.inputEvent
        if (inputEvent != null) {
            popup.showUnderneathOf(inputEvent.component)
        } else {
            popup.showInFocusCenter()
        }
    }
}
