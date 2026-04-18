---
phase: 04-tree-ui
plan: 01
subsystem: ui
tags: [intellij, swing, caching-simple-node, tree-structure, conversation-tree]

# Dependency graph
requires:
  - phase: 03-service-layer
    provides: HistoryService.getAllMeta() returning List<ConversationMeta>
  - phase: 01-core-layer
    provides: ConversationMeta model with projectPath, preview, timestamp fields
  - phase: 02-search-engine
    provides: ConversationFilters.applySorting() for ordering within path groups

provides:
  - ClaudeTreeNode: abstract base class extending CachingSimpleNode with sortKey
  - PathSegmentNode: folder node with conversation count and AllIcons.Nodes.Folder icon
  - ConversationNode: leaf node with title (60-char truncation), relative date, tooltip
  - ConversationTreeStructure: SimpleTreeStructure with rebuild/buildFileTree/compactTree
  - TreeStructureTest: 8 integration tests covering all TREE-02..TREE-05 requirements

affects:
  - 04-tree-ui/04-02 (ToolWindowFactory wires ConversationTreeStructure to AsyncTreeModel)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "CachingSimpleNode and SimpleNode from com.intellij.ui.treeStructure (NOT com.intellij.ide.util.treeView)"
    - "PresentationData from com.intellij.ide.projectView (not treeView)"
    - "PathSegmentNode.getChildNodes() as public accessor for protected buildChildren() in compactTree"
    - "compactTree recursively merges single-child PathSegmentNode chains"

key-files:
  created:
    - src/main/kotlin/com/claudehistory/ui/tree/nodes/ClaudeTreeNode.kt
    - src/main/kotlin/com/claudehistory/ui/tree/nodes/PathSegmentNode.kt
    - src/main/kotlin/com/claudehistory/ui/tree/nodes/ConversationNode.kt
    - src/main/kotlin/com/claudehistory/ui/tree/ConversationTreeStructure.kt
    - src/test/kotlin/com/claudehistory/integration/TreeStructureTest.kt
  modified: []

key-decisions:
  - "CachingSimpleNode/SimpleNode/SimpleTreeStructure are in com.intellij.ui.treeStructure (not com.intellij.ide.util.treeView as the plan stated)"
  - "PresentationData is in com.intellij.ide.projectView; setTooltip() is accessible as Kotlin property (presentation.tooltip = ...)"
  - "getChildNodes() added as public accessor on PathSegmentNode because buildChildren() is protected — needed by compactTree in ConversationTreeStructure"
  - "TreeStructureTest uses BasePlatformTestCase (not plain JUnit 5) because CachingSimpleNode constructor requires IntelliJ platform initialization"

patterns-established:
  - "PathSegmentNode.setChildren() clears the CachingSimpleNode cache via cleanUpCache() — always call when mutating children"
  - "compactTree: recurse first (depth-first), then merge if single-child PathSegmentNode — handles arbitrarily deep single-child chains"
  - "buildFileTree splits projectPath by '/' filtering empty segments — handles leading '/' in absolute Unix paths"

requirements-completed: [TREE-02, TREE-03, TREE-04, TREE-05]

# Metrics
duration: 13min
completed: 2026-03-13
---

# Phase 04 Plan 01: Tree Node Classes and ConversationTreeStructure Summary

**IntelliJ CachingSimpleNode tree hierarchy (ClaudeTreeNode/PathSegmentNode/ConversationNode) with path-segment grouping and single-child compaction via ConversationTreeStructure.rebuild()**

## Performance

- **Duration:** 13 min
- **Started:** 2026-03-13T22:22:40Z
- **Completed:** 2026-03-13T22:35:59Z
- **Tasks:** 2
- **Files modified:** 5 created

## Accomplishments
- Three node classes: ClaudeTreeNode (abstract base with sortKey), PathSegmentNode (folder with recursive count), ConversationNode (leaf with 60-char title and relative date)
- ConversationTreeStructure with buildFileTree (groups by projectPath segments) and compactTree (collapses single-child chains per TREE-03)
- 8 integration tests covering all TREE-02..TREE-05 requirements, all passing via BasePlatformTestCase

## Task Commits

Each task was committed atomically:

1. **Task 1: Create tree node classes and ConversationTreeStructure** - `85744ed` (feat)
2. **Task 2: Unit tests for tree grouping, compaction, and node rendering** - `ab69bb8` (test)

## Files Created/Modified
- `src/main/kotlin/com/claudehistory/ui/tree/nodes/ClaudeTreeNode.kt` - Abstract base extending CachingSimpleNode with abstract sortKey
- `src/main/kotlin/com/claudehistory/ui/tree/nodes/PathSegmentNode.kt` - Folder node with setChildren, getChildNodes, countConversations, Folder icon
- `src/main/kotlin/com/claudehistory/ui/tree/nodes/ConversationNode.kt` - Leaf with 60-char preview, formatRelativeDate, Text icon, tooltip
- `src/main/kotlin/com/claudehistory/ui/tree/ConversationTreeStructure.kt` - SimpleTreeStructure with rebuild/buildFileTree/compactTree and inner RootNode
- `src/test/kotlin/com/claudehistory/integration/TreeStructureTest.kt` - 8 BasePlatformTestCase tests

## Decisions Made
- CachingSimpleNode/SimpleNode are in `com.intellij.ui.treeStructure` (the plan referenced the wrong package `com.intellij.ide.util.treeView`)
- PresentationData is in `com.intellij.ide.projectView`; its `tooltip` setter is a Kotlin property not a Java method call
- Added `getChildNodes()` public accessor on PathSegmentNode since `buildChildren()` is protected and cannot be called from `ConversationTreeStructure.compactTree()`
- TreeStructureTest uses `BasePlatformTestCase` because `CachingSimpleNode(parent)` constructor requires IntelliJ platform initialization (class loader, icon registry)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Wrong package for IntelliJ tree classes**
- **Found during:** Task 1 (compilation)
- **Issue:** Plan spec referenced `com.intellij.ide.util.treeView` for CachingSimpleNode/SimpleNode/SimpleTreeStructure; actual package is `com.intellij.ui.treeStructure`. Also PresentationData is in `com.intellij.ide.projectView` not `com.intellij.ide.util.treeView`.
- **Fix:** Corrected all imports to use the right packages; used `presentation.tooltip = ...` Kotlin property syntax instead of `setTooltip()`
- **Files modified:** All four main source files
- **Verification:** `./gradlew compileKotlin` succeeded
- **Committed in:** 85744ed (Task 1 commit)

**2. [Rule 2 - Missing Critical] Added getChildNodes() public accessor**
- **Found during:** Task 1 (compilation)
- **Issue:** `buildChildren()` is protected in `CachingSimpleNode`; `compactTree()` in `ConversationTreeStructure` needed to read a node's children from outside the class hierarchy
- **Fix:** Added `fun getChildNodes(): List<SimpleNode> = children` to PathSegmentNode
- **Files modified:** PathSegmentNode.kt
- **Verification:** `./gradlew compileKotlin` succeeded, compactTree logic functions correctly
- **Committed in:** 85744ed (Task 1 commit)

---

**Total deviations:** 2 auto-fixed (1 bug — wrong package, 1 missing critical — public accessor)
**Impact on plan:** Both auto-fixes required for compilation. No scope creep.

## Issues Encountered
- Pre-existing test failure in `ConversationFiltersTest.applyFilters with dateRange TODAY` — unrelated to this plan, not caused by our changes. Deferred (out of scope per scope boundary rule).

## Next Phase Readiness
- ConversationTreeStructure ready for Plan 02 to wire to AsyncTreeModel in ToolWindowFactory
- All node classes have correct sortKey, update(), and buildChildren() implementations
- No blockers for Plan 02

---
*Phase: 04-tree-ui*
*Completed: 2026-03-13*
