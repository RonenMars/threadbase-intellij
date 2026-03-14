---
phase: 06-folder-panel
plan: "03"
subsystem: ui
tags: [kotlin, tree, sorting, loading, popup, context-menu, async-tree]

# Dependency graph
requires:
  - phase: 05-jcef-viewer/05-03
    provides: ConversationTreePanel with JLayeredPane loading overlay
  - phase: 06-folder-panel/06-01
    provides: FolderListEditorProvider (subsequently removed)
  - phase: 06-folder-panel/06-02
    provides: React FolderListView (subsequently removed)
provides:
  - Folder panel feature decision: removed as redundant, deferred to Phase 11 with richer scope
  - Tree sort fix: directories before files (alphabetical) within each node
  - First-level tree auto-expand on load and refresh
  - Loading progress counter ("Loading... (N scanned)") during startup and refresh
  - No popup on folder node right-click (suppress empty "Nothing here" popup)
  - AsyncTreeModel duplicate child warning fixed (promiseExpand chained after invalidateAsync)
affects:
  - 11-folder-dashboard (context created in .planning/phases/11-folder-dashboard/11-CONTEXT.md)
  - 07-terminal (ConversationTreePanel context menu unchanged, stubs remain)

# Tech tracking
tech-stack:
  patterns:
    - PathSegmentNode.buildChildren() split: filterIsInstance<PathSegmentNode>() + filterIsInstance<ConversationNode>() → folders first, files second
    - invalidateAsync().onSuccess { invokeLater { promiseExpand(tree, 2) } } — chain expansion after model reset to prevent duplicate-child race condition
    - PopupHandler.invokePopup() override with node type guard (suppress popup for non-ConversationNode)
    - updateLoadingProgress(count) via SwingUtilities.invokeLater — progress from HistoryService.ensureInitialized/refresh callbacks
    - TreeUtil.promiseExpand(tree, 2) — depth 2 required because root is hidden (isRootVisible = false)

key-files:
  modified:
    - src/main/kotlin/com/claudehistory/ui/tree/nodes/PathSegmentNode.kt
    - src/main/kotlin/com/claudehistory/ui/tree/ConversationTreeStructure.kt
    - src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt
    - src/main/kotlin/com/claudehistory/ui/tree/TreeToolbarActions.kt
    - src/main/kotlin/com/claudehistory/services/HistoryService.kt
    - src/main/kotlin/com/claudehistory/core/scanner/ConversationScanner.kt
    - src/main/resources/META-INF/plugin.xml
    - webview/src/App.tsx
    - webview/src/types.ts
  deleted:
    - src/main/kotlin/com/claudehistory/ui/webview/FolderListFileType.kt
    - src/main/kotlin/com/claudehistory/ui/webview/FolderListWebViewPanel.kt
    - src/main/kotlin/com/claudehistory/ui/webview/FolderListFileEditor.kt
    - src/main/kotlin/com/claudehistory/ui/webview/FolderListEditorProvider.kt
    - src/test/kotlin/com/claudehistory/ui/webview/FolderListWebViewPanelTest.kt
    - src/test/kotlin/com/claudehistory/ui/webview/FolderListEditorProviderTest.kt
    - webview/src/components/FolderListView.tsx
  created:
    - .planning/phases/11-folder-dashboard/11-CONTEXT.md

key-decisions:
  - "Folder list panel removed as redundant: sidebar tree already groups conversations by folder; a flat list tab adds no value. Feature deferred to Phase 11 with richer scope (stats, metadata, scoped filter/search, bulk actions)"
  - "PathSegmentNode.buildChildren() is the effective sort point — ConversationTreeStructure.buildFileTree() pre-sorting is belt-and-suspenders only"
  - "promiseExpand depth must be 2 (not 1): with isRootVisible=false, depth 1 only expands the hidden root"
  - "PopupHandler.installPopupMenu shows 'Nothing here' for empty groups — cannot suppress via update(); must override invokePopup() directly"
  - "AsyncTreeModel duplicate child warning root cause: promiseExpand triggered before invalidateAsync completed its internal cache reset"

patterns-established:
  - "FolderList feature pattern: when a tab feature is redundant with the sidebar tree, defer until it adds distinct value"
  - "Tree sort pattern: split children into typed groups by filterIsInstance, sort each group independently, concatenate"
  - "Race-safe tree expansion: always chain promiseExpand inside invalidateAsync().onSuccess { invokeLater { ... } }"

requirements-completed: [FLDR-01, FLDR-02, FLDR-03]

# Metrics
duration: ~4h (iterative smoke-test + evaluation session)
completed: 2026-03-14
---

# Phase 6 Plan 03: Wiring + Smoke Test + Scope Change Summary

**Original task (wire Browse Folder action) was superseded by a strategic decision to remove the folder list panel. Phase 6 shipped as tree UX improvements and the folder dashboard feature was deferred to Phase 11.**

## Performance

- **Duration:** ~4 hours (iterative)
- **Completed:** 2026-03-14
- **Tasks:** 1 planned task (superseded) + 5 UX fixes
- **Files modified:** 9 modified, 7 deleted, 1 created

## Accomplishments

### Folder panel removal
- Evaluated folder list panel against sidebar tree: both show the same conversations per folder, making the tab redundant
- Removed all folder panel code: 4 Kotlin classes, 2 test files, 1 React component, 2 TypeScript types
- Removed `FolderListEditorProvider` from plugin.xml
- Created `.planning/phases/11-folder-dashboard/11-CONTEXT.md` capturing the future richer dashboard (stats, metadata, scoped filtering, bulk actions)

### Tree UX improvements (delivered as Phase 6 scope)
1. **Sort: directories before files** — `PathSegmentNode.buildChildren()` now splits into `PathSegmentNode` and `ConversationNode` groups, sorts each alphabetically, returns folders then files
2. **First level auto-expands** — `TreeUtil.promiseExpand(tree, 2)` in both `loadData()` and `rebuildTree()`, chained after `invalidateAsync().onSuccess`
3. **Loading progress counter** — `HistoryService.ensureInitialized`/`refresh` now accept `onProgress: (Int) -> Unit`; `ConversationTreePanel.updateLoadingProgress()` shows "Loading... (N scanned)" in the overlay
4. **No popup on folder right-click** — replaced `PopupHandler.installPopupMenu` with custom `invokePopup()` override that returns early for non-`ConversationNode` nodes
5. **AsyncTreeModel duplicate warning fixed** — `promiseExpand` now chained inside `invalidateAsync().onSuccess { invokeLater { ... } }` to prevent race condition during tree reset

## Deviations from Plan

### Strategic scope change
The original Plan 03 task was to wire `ConversationTreePanel` to open `FolderListEditorProvider`. After smoke testing the completed folder panel (Plans 01-02), the feature was evaluated as redundant with the sidebar tree. Decision: remove the implementation, defer to Phase 11 with genuine added value.

### Smoke test findings (all fixed)
1. Tab title showed normalized path instead of display name — fixed (then removed with feature)
2. Folder panel showed empty "No conversations" — fixed (React effect ordering bug); then removed
3. Context menu showed "Nothing here" popup on folder node — fixed with `invokePopup()` guard
4. Refresh did not expand first level — fixed with `promiseExpand(tree, 2)` in `rebuildTree()`
5. `AsyncTreeModel` duplicate child warnings — fixed with `onSuccess` chaining

## Issues Encountered

- **Empty folder panel**: React `useEffect` ordering — child registers bridge callback first, parent overwrites it with `loadConversation`-only handler, so `loadFolderList` messages were silently dropped. Root cause found and fixed before feature was removed.
- **"Nothing here" popup persistence**: `PopupHandler.installPopupMenu` bypasses `update()` visibility check. Required `invokePopup()` override (not documented in IntelliJ platform docs).

## Next Phase Readiness

- Phase 5 is fully complete (smoke test approved, all VIEW-* requirements met)
- Phase 7 (Terminal Integration) can proceed: `ConversationTreePanel` context menu has `stubAction("Resume in Terminal", ...)` ready to be wired
- Phase 11 (Folder Dashboard) has its context document; can be planned when capacity permits
- `./gradlew build` exits 0; no test regressions

---
*Phase: 06-folder-panel*
*Completed: 2026-03-14*
