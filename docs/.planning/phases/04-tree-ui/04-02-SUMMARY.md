---
phase: 04-tree-ui
plan: 02
subsystem: ui
tags: [intellij, swing, async-tree-model, tool-window, search-field, toolbar, popup]

# Dependency graph
requires:
  - phase: 04-tree-ui/04-01
    provides: ConversationTreeStructure, PathSegmentNode, ConversationNode, ClaudeTreeNode
  - phase: 03-service-layer
    provides: HistoryService.ensureInitialized(), getAllMeta(), search(), refresh(), getFilteredMeta()
  - phase: 03-service-layer
    provides: HistorySettings with sortOption, dateRange, lastSearchQuery

provides:
  - ConversationTreePanel: AsyncTreeModel-backed tree with speed search, double-click, context menu, empty state, search field, toolbar
  - ClaudeHistoryToolWindowFactory: DumbAware ToolWindowFactory that creates ConversationTreePanel and triggers loadData()
  - TreeToolbarActions: RefreshAction, SortAction, DateFilterAction + createTreeToolbar() factory function

affects:
  - 05-jcef-viewer (openConversationStub in ConversationTreePanel is the double-click entry point Phase 5 replaces)
  - 08-commands-menus (context menu stubs are placeholders for Phase 8 actions)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "StructureTreeModel + AsyncTreeModel(structureModel, false, disposable) for background tree loading with 500+ conversations"
    - "structureModel.invalidateAsync() (not invalidate()) — safe to call from any thread (Pitfall 4 resolved)"
    - "project.getService(CoroutineScope::class.java).launch for background coroutines in UI code"
    - "PopupHandler from com.intellij.ui.PopupHandler (not com.intellij.ui.popup)"
    - "JBPopupFactory.createListPopup(BaseListPopupStep) for sort/filter popups"
    - "SearchTextField with javax.swing.Timer debounce (300ms, isRepeats=false) for search input"
    - "ActionUpdateThread.BGT on all AnAction.getActionUpdateThread() implementations (Pitfall 7)"
    - "val tree property causes getTree() JVM clash — use non-conflicting method name treeComponent()"

key-files:
  created:
    - src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt
    - src/main/kotlin/com/claudehistory/ui/tree/TreeToolbarActions.kt
  modified:
    - src/main/kotlin/com/claudehistory/ui/tree/ClaudeHistoryToolWindowFactory.kt

key-decisions:
  - "PopupHandler is in com.intellij.ui.PopupHandler (not com.intellij.ui.popup.PopupHandler as the plan referenced)"
  - "Kotlin val tree property generates getTree() JVM getter — explicit fun getTree() causes JVM signature clash; renamed to treeComponent()"
  - "Search field added as SearchTextField Swing component in BorderLayout.NORTH above tree (not as AnAction in group) — integrates cleanly with document listeners and debounce timer"
  - "Toolbar placed EAST of search field (both in a header JPanel at NORTH) — toolbar icon actions at right, search expands to fill"

patterns-established:
  - "ConversationTreePanel owns cachedMeta: rebuildTree() refreshes from service each time to catch settings changes"
  - "setSearchQuery(): blank query resets to rebuildTree(); non-blank calls service.search() then filters cachedMeta by ID set"
  - "Double-click handler: Messages.showInfoMessage as placeholder; Phase 5 replaces this with JCEF viewer"
  - "Context menu: ConversationTreeActionGroup inner class with getChildren() dispatching on node type"

requirements-completed: [TREE-01, TREE-06, TREE-07, TREE-08, TREE-09, TREE-10, TREE-11, TREE-12, TREE-13, TREE-14]

# Metrics
duration: 6min
completed: 2026-03-13
---

# Phase 04 Plan 02: Full Tree UI — ToolWindowFactory, AsyncTreeModel, Toolbar Summary

**AsyncTreeModel-backed conversation tree sidebar with DumbAware ToolWindowFactory, speed search, context menu stubs, search field with debounce, and Refresh/Sort/DateFilter toolbar actions**

## Performance

- **Duration:** 6 min
- **Started:** 2026-03-13T22:39:19Z
- **Completed:** 2026-03-13T22:45:19Z
- **Tasks:** 3
- **Files modified:** 3 (2 created, 1 rewritten)

## Accomplishments
- ConversationTreePanel (JPanel extending BorderLayout) with StructureTreeModel + AsyncTreeModel for background tree loading for 500+ conversations without lag (TREE-14)
- Speed search via TreeSpeedSearch mapping ConversationNode.preview and PathSegmentNode.pathSegment (TREE-07)
- Double-click opens stub info dialog; context menu stubs per node type (ConversationNode: Open/Resume/Export/Copy Session ID, PathSegmentNode: Browse Folder) (TREE-06, TREE-08)
- SearchTextField with 300ms debounce timer wired to setSearchQuery() (TREE-09)
- RefreshAction/SortAction/DateFilterAction toolbar with JBPopupFactory list popups persisting to HistorySettings (TREE-11, TREE-12, TREE-13)
- ClaudeHistoryToolWindowFactory rewritten as DumbAware, creates panel, triggers loadData() (TREE-01)
- Empty state with secondary grayed text (TREE-10)

## Task Commits

Each task was committed atomically:

1. **Task 1: ConversationTreePanel + ClaudeHistoryToolWindowFactory** - `332e37e` (feat)
2. **Task 2: TreeToolbarActions + search field wiring** - `6cfd226` (feat)
3. **Task 3: Full build verification** - no new commit (verification only)

## Files Created/Modified
- `src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt` - Full tree panel with AsyncTreeModel, speed search, double-click, context menu, search field, toolbar wiring
- `src/main/kotlin/com/claudehistory/ui/tree/TreeToolbarActions.kt` - createTreeToolbar(), RefreshAction, SortAction, DateFilterAction
- `src/main/kotlin/com/claudehistory/ui/tree/ClaudeHistoryToolWindowFactory.kt` - Rewritten as DumbAware factory, creates ConversationTreePanel, calls loadData()

## Decisions Made
- `PopupHandler` is in `com.intellij.ui.PopupHandler` — the plan referenced `com.intellij.ui.popup.PopupHandler` which doesn't exist
- Kotlin `val tree` property generates a `getTree()` JVM getter, causing a JVM signature clash with an explicit `fun getTree(): Tree`. Renamed the explicit method to `treeComponent()` to avoid the clash
- Used `SearchTextField` as a Swing component added directly to the panel (not as an `AnAction`) — fits naturally in `BorderLayout.NORTH` with a document listener and debounce Timer
- Toolbar placed EAST of search field in a shared header JPanel at NORTH of main panel

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Wrong package for PopupHandler**
- **Found during:** Task 1 (compilation)
- **Issue:** Plan spec referenced `com.intellij.ui.popup.PopupHandler`; actual class is `com.intellij.ui.PopupHandler` (in `intellij.platform.ide.jar`)
- **Fix:** Corrected import to `com.intellij.ui.PopupHandler`
- **Files modified:** ConversationTreePanel.kt
- **Verification:** `./gradlew compileKotlin` succeeded
- **Committed in:** 332e37e (Task 1 commit)

**2. [Rule 1 - Bug] JVM signature clash from val tree property vs fun getTree()**
- **Found during:** Task 1 (compilation)
- **Issue:** Kotlin `val tree` generates `getTree()` JVM getter which clashes with explicit `fun getTree(): Tree`
- **Fix:** Renamed explicit method to `treeComponent()` — same purpose, no clash
- **Files modified:** ConversationTreePanel.kt
- **Verification:** `./gradlew compileKotlin` succeeded
- **Committed in:** 332e37e (Task 1 commit)

---

**Total deviations:** 2 auto-fixed (2 bugs — wrong import, JVM signature clash)
**Impact on plan:** Both auto-fixes required for compilation. No scope creep.

## Issues Encountered
- Pre-existing test failure `ConversationFiltersTest.applyFilters with dateRange TODAY` (noted in Plan 01 SUMMARY) — unrelated to our changes, not caused by Phase 4 code. Deferred (out of scope per scope boundary rule).

## Next Phase Readiness
- Full tree UI is complete — sidebar shows conversations grouped by project path
- Double-click stub is the entry point Phase 5 (JCEF viewer) will replace
- Context menu stubs are placeholders for Phase 8 (commands/menus)
- No blockers for Phase 5 (JCEF viewer)

## Self-Check: PASSED
- ConversationTreePanel.kt: FOUND
- TreeToolbarActions.kt: FOUND
- ClaudeHistoryToolWindowFactory.kt: FOUND
- 04-02-SUMMARY.md: FOUND
- Commit 332e37e: FOUND
- Commit 6cfd226: FOUND

---
*Phase: 04-tree-ui*
*Completed: 2026-03-13*
