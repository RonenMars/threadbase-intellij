---
phase: 06-folder-panel
verified: 2026-03-14T16:00:00Z
status: gaps_found
score: 4/5 must-haves verified (build fails — blocks deployment)
re_verification: false
gaps:
  - truth: "Build passes cleanly (./gradlew build exits 0)"
    status: failed
    reason: "invalidateAsync() returns CompletableFuture<?> not Promise<?>; calling .onSuccess on a CompletableFuture is a compile error"
    artifacts:
      - path: "src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt"
        issue: "Lines 258 and 278: structureModel.invalidateAsync().onSuccess { ... } — onSuccess is not a method on java.util.concurrent.CompletableFuture"
    missing:
      - "Replace .onSuccess { ... } with .thenRun { ApplicationManager.getApplication().invokeLater { TreeUtil.promiseExpand(tree, 2) } } on both CompletableFuture call sites (lines 258 and 278), OR switch from invalidateAsync() to invalidate() (which returns Promise<T> which does have onSuccess)"
---

# Phase 6: Tree UX Polish Verification Report

**Phase Goal:** Improve the tree display and interaction quality; evaluate and defer folder panel to Phase 11
**Verified:** 2026-03-14T16:00:00Z
**Status:** gaps_found
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (from ROADMAP.md Success Criteria)

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | Tree shows directories before files (alphabetical) within each node | VERIFIED | `PathSegmentNode.buildChildren()` (lines 26-30): `filterIsInstance<PathSegmentNode>().sortedBy` + `filterIsInstance<ConversationNode>().sortedBy`, folders concatenated before files |
| 2 | First level auto-expands on load and refresh | PARTIAL | Code intent correct (`TreeUtil.promiseExpand(tree, 2)` called in both `loadData()` and `rebuildTree()`), but `.onSuccess` call on `CompletableFuture` prevents compilation — auto-expand never runs |
| 3 | Loading progress counter shown during startup and refresh | VERIFIED | `updateLoadingProgress(count)` sets `loadingLabel.text = "Loading... ($count scanned)"`; wired from `loadData()` via `ensureInitialized` callback and from `RefreshAction` via `refresh` callback |
| 4 | No popup on folder node right-click | VERIFIED | `invokePopup()` override (lines 172-181) returns early when `node !is ConversationNode`; `PathSegmentNode` branch returns `emptyArray()` (line 338) |
| 5 | Folder list panel removed as redundant; Phase 11 context created | VERIFIED | Zero `FolderList*` files exist anywhere under `src/`; `plugin.xml` has no `FolderListEditorProvider` entry; `.planning/phases/11-folder-dashboard/11-CONTEXT.md` exists with full richer scope (stats, filter, search, bulk actions) |

**Score:** 4/5 truths verified (Truth 2 is blocked by the same root cause as the build failure)

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `src/main/kotlin/com/claudehistory/ui/tree/nodes/PathSegmentNode.kt` | buildChildren sorts folders then files | VERIFIED | Exists; `buildChildren()` uses `filterIsInstance` + independent sort per group; substantive and correct |
| `src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt` | loading overlay, popup guard, promiseExpand chaining | PARTIAL | Exists and substantive; popup guard and loading progress are correct; `promiseExpand` chaining broken by `onSuccess` API mismatch |
| `src/main/kotlin/com/claudehistory/ui/tree/TreeToolbarActions.kt` | refresh passes progress callback | VERIFIED | `RefreshAction.actionPerformed` calls `service.refresh { count -> panel.updateLoadingProgress(count) }` |
| `src/main/kotlin/com/claudehistory/services/HistoryService.kt` | onProgress parameter | VERIFIED | Both `ensureInitialized` and `refresh` accept `onProgress: (Int) -> Unit = {}` and thread it through to `scanAllMeta` |
| `src/main/resources/META-INF/plugin.xml` | no FolderListEditorProvider registration | VERIFIED | Only `ConversationEditorProvider` is registered; no `FolderList*` entry present |
| `.planning/phases/11-folder-dashboard/11-CONTEXT.md` | exists with richer dashboard scope | VERIFIED | Exists; documents folder stats, rich rows, scoped sort/filter/search, bulk actions as required before shipping |
| No FolderList* files anywhere in src/ | all deleted | VERIFIED | `find src/ -name "FolderList*"` returns empty; no FolderList references in Kotlin, Java, XML, or TypeScript |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `ConversationTreePanel.loadData()` | `TreeUtil.promiseExpand(tree, 2)` | `invalidateAsync().onSuccess { invokeLater { ... } }` | NOT_WIRED | `invalidateAsync()` returns `CompletableFuture<?>` — no `onSuccess` method; call chain breaks at compile time |
| `ConversationTreePanel.rebuildTree()` | `TreeUtil.promiseExpand(tree, 2)` | `invalidateAsync().onSuccess { invokeLater { ... } }` | NOT_WIRED | Same root cause — `CompletableFuture` has no `onSuccess` |
| `RefreshAction.actionPerformed` | `panel.updateLoadingProgress(count)` | `service.refresh { count -> ... }` | WIRED | Lambda correctly threads count into `updateLoadingProgress` |
| `HistoryService.ensureInitialized` | `onProgress(scanned)` | `scanner.scanAllMeta(configDirs, onProgress = { scanned, _ -> onProgress(scanned) })` | WIRED | onProgress correctly forwarded from scanner callback |
| `ConversationTreePanel.invokePopup()` | early return guard | `if (node !is ConversationNode) return` | WIRED | Guard prevents popup for `PathSegmentNode` and any other non-conversation node type |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| FLDR-01 | 06-03-PLAN.md | Folder sort: directories before files | SATISFIED | `PathSegmentNode.buildChildren()` splits and sorts independently |
| FLDR-02 | 06-03-PLAN.md | First-level auto-expand | BLOCKED | Code written but `onSuccess` API mismatch prevents compilation; auto-expand never fires |
| FLDR-03 | 06-03-PLAN.md | Loading progress counter | SATISFIED | Callback chain from `HistoryService` to `updateLoadingProgress` is correct and wired |

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| `ConversationTreePanel.kt` | 258 | `invalidateAsync().onSuccess { ... }` — `onSuccess` not on `CompletableFuture` | Blocker | Build fails; auto-expand on initial load never fires |
| `ConversationTreePanel.kt` | 278 | `invalidateAsync().onSuccess { ... }` (same) | Blocker | Build fails; auto-expand on refresh never fires |
| `ConversationTreePanel.kt` | 334-335 | `stubAction("Resume in Terminal", ...)`, `stubAction("Export", ...)` | Info | Intentional stubs for Phases 7 and 8; not a Phase 6 concern |

### Human Verification Required

None — all Phase 6 success criteria can be confirmed or denied by static analysis and build output. The build failure is deterministic and blocks all runtime verification anyway.

### Gaps Summary

One root cause blocks two truths and the build:

**`invalidateAsync()` returns `CompletableFuture<?>` but code calls `.onSuccess` (a `Promise<T>` method)**

`StructureTreeModel.invalidateAsync()` (WebStorm 2025.3 / intellij-platform 2.12) was changed from returning `Promise<?>` to returning `CompletableFuture<?>`. The `onSuccess` extension/method exists on `org.jetbrains.concurrency.Promise` but not on `java.util.concurrent.CompletableFuture`. This causes two compilation errors:

- Line 258 in `loadData()`
- Line 278 in `rebuildTree()`

The fix is either:
1. Switch both call sites to use `CompletableFuture.thenRun { ApplicationManager.getApplication().invokeLater { TreeUtil.promiseExpand(tree, 2) } }`
2. Or switch from `invalidateAsync()` to `invalidate()` (which still returns `Promise<?>` and has `onSuccess`)

Note: line 301 in `setSearchQuery` calls `structureModel.invalidateAsync()` without chaining any callback — that one compiles fine and is unaffected.

The SUMMARY.md claim "Build passes; ./gradlew build exits 0" is incorrect for the current working tree state. The `onSuccess` calls were written assuming `invalidateAsync()` returned a `Promise`, which it did in an earlier platform version but does not in WebStorm 2025.3.3.

---

_Verified: 2026-03-14T16:00:00Z_
_Verifier: Claude (gsd-verifier)_
