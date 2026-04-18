---
phase: 06-folder-panel
plan: "01"
subsystem: ui
tags: [kotlin, jcef, fileEditor, webview, intellij-plugin]

# Dependency graph
requires:
  - phase: 05-jcef-viewer
    provides: BaseWebViewPanel, ConversationEditorProvider, ConversationWebViewPanel patterns
  - phase: 06-00
    provides: FolderList*Test skeleton stubs
provides:
  - FolderListFileType: FileType sentinel with claude-folder extension
  - FolderListWebViewPanel: JCEF panel filtering conversations by folderPath
  - FolderListFileEditor: FileEditor wrapping FolderListWebViewPanel with Disposer registration
  - FolderListEditorProvider: FileEditorProvider with virtualFileCache keyed by folderPath
  - plugin.xml: FolderListEditorProvider registered as fileEditorProvider
affects: [06-02, 06-03]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - FolderList* quartet mirrors Conversation* quartet from Phase 5 exactly
    - LightVirtualFile cache keyed by folderPath (not sessionId) with content = folderPath
    - FolderListEntry wrapper adds isActive: Boolean = false stub for FLDR-03
    - Filter predicate: trimStart('/') + startsWith("$folderPath/") guards prefix collisions

key-files:
  created:
    - src/main/kotlin/com/claudehistory/ui/webview/FolderListFileType.kt
    - src/main/kotlin/com/claudehistory/ui/webview/FolderListWebViewPanel.kt
    - src/main/kotlin/com/claudehistory/ui/webview/FolderListFileEditor.kt
    - src/main/kotlin/com/claudehistory/ui/webview/FolderListEditorProvider.kt
  modified:
    - src/main/resources/META-INF/plugin.xml
    - src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt
    - src/test/kotlin/com/claudehistory/ui/webview/FolderListEditorProviderTest.kt
    - src/test/kotlin/com/claudehistory/ui/webview/FolderListWebViewPanelTest.kt

key-decisions:
  - "FolderListFileEditor created in Task 1 commit (not Task 2) — FolderListEditorProvider.createEditor() references it, so both must compile together"
  - "TerminalManager.isSessionActive() stub added (returns false) — required for FolderListWebViewPanel.loadFolderData() to compile; Phase 7 will implement"
  - "FolderListEntry wrapper data class annotated @Serializable encodes isActive alongside meta — avoids modifying ConversationMeta"
  - "LightVirtualFile content stores folderPath string — FolderListEditorProvider.createEditor() reads it back via (file as? LightVirtualFile)?.content"

patterns-established:
  - "Folder filter predicate: meta.projectPath.trimStart('/') == folderPath || startsWith(folderPath + '/') — handles leading slash in cwd values"
  - "Disposer.register(this, panel) in FileEditor ensures WebViewPanel disposal follows editor lifecycle"

requirements-completed: [FLDR-01, FLDR-02, FLDR-03]

# Metrics
duration: 4min
completed: 2026-03-14
---

# Phase 6 Plan 01: Folder List Kotlin Backend Summary

**Four FolderList* Kotlin classes (FileType, WebViewPanel, FileEditor, EditorProvider) plus plugin.xml registration — JCEF folder-scoped conversation panel backend complete**

## Performance

- **Duration:** 4 min
- **Started:** 2026-03-14T13:08:33Z
- **Completed:** 2026-03-14T13:12:33Z
- **Tasks:** 2
- **Files modified:** 8

## Accomplishments
- Created FolderListFileType with `claude-folder` extension and Folder icon
- Created FolderListWebViewPanel: loads folder-scoped filtered meta, sends `loadFolderList` with FolderListEntry wrappers (isActive stub = false), opens conversations via ConversationEditorProvider
- Created FolderListFileEditor: JCEF path with Disposer.register, JLabel fallback, getName() returns last path segment
- Created FolderListEditorProvider: virtualFileCache keyed by folderPath, content stored as LightVirtualFile text
- Registered FolderListEditorProvider in plugin.xml
- Updated test stubs to use real production classes (FolderListEditorProvider.virtualFileCache, FolderListFileType.INSTANCE)

## Task Commits

Each task was committed atomically:

1. **Task 1: FolderListFileType + FolderListWebViewPanel + FolderListEditorProvider + plugin.xml** - `c060ae6` (feat)
2. **Task 2: FolderListFileEditor** - (included in Task 1 commit — required for compilation)

## Files Created/Modified
- `src/main/kotlin/com/claudehistory/ui/webview/FolderListFileType.kt` - FileType sentinel for accept() checks
- `src/main/kotlin/com/claudehistory/ui/webview/FolderListWebViewPanel.kt` - JCEF panel with folder filter predicate and FolderListEntry wrapper
- `src/main/kotlin/com/claudehistory/ui/webview/FolderListFileEditor.kt` - FileEditor with Disposer chain and fallback label
- `src/main/kotlin/com/claudehistory/ui/webview/FolderListEditorProvider.kt` - FileEditorProvider with virtualFileCache
- `src/main/resources/META-INF/plugin.xml` - Added FolderListEditorProvider fileEditorProvider entry
- `src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt` - Added isSessionActive() stub
- `src/test/kotlin/com/claudehistory/ui/webview/FolderListEditorProviderTest.kt` - Updated to use real production classes
- `src/test/kotlin/com/claudehistory/ui/webview/FolderListWebViewPanelTest.kt` - Confirmed predicate matches production

## Decisions Made
- FolderListFileEditor created alongside FolderListEditorProvider in the same commit because `createEditor()` references it and both must compile together
- TerminalManager.isSessionActive() stub added (returns false) as a blocking fix — FolderListWebViewPanel needs it; Phase 7 will implement real behavior
- FolderListEntry wrapper class (not ConversationMeta modification) used to add isActive field per FLDR-03 stub requirement

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added TerminalManager.isSessionActive() stub**
- **Found during:** Task 1 (FolderListWebViewPanel creation)
- **Issue:** FolderListWebViewPanel.loadFolderData() calls `TerminalManager.getInstance(project).isSessionActive(sessionId)` but TerminalManager only had resumeSession() — compilation fails
- **Fix:** Added `fun isSessionActive(sessionId: String): Boolean = false` to TerminalManager
- **Files modified:** src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt
- **Verification:** Compilation succeeds, tests pass
- **Committed in:** c060ae6

**2. [Rule 3 - Blocking] FolderListFileEditor created in Task 1 commit**
- **Found during:** Task 1 (FolderListEditorProvider creation)
- **Issue:** FolderListEditorProvider.createEditor() returns FolderListFileEditor — plan Task 2 would have created it but Task 1 cannot compile without it
- **Fix:** Created FolderListFileEditor.kt with full implementation during Task 1
- **Files modified:** src/main/kotlin/com/claudehistory/ui/webview/FolderListFileEditor.kt
- **Verification:** Compilation succeeds, both FolderList*Test files pass
- **Committed in:** c060ae6

---

**Total deviations:** 2 auto-fixed (2 blocking)
**Impact on plan:** Both auto-fixes required for compilation. FolderListFileEditor's implementation is identical to what Task 2 would have produced. No scope creep.

## Issues Encountered
- `./gradlew build` fails on `buildSearchableOptions` task (pre-existing — requires running IDE for headless search indexing). All tests and compilation pass. Build succeeds with `-x buildSearchableOptions`.

## Next Phase Readiness
- All four FolderList* Kotlin classes ready for Plan 02 (React component) and Plan 03 (wiring)
- FolderListEditorProvider.getOrCreateVirtualFile(folderPath) callable from tree panel (Plan 03)
- plugin.xml registration in place — editor opens when virtual file with FolderListFileType is opened

---
*Phase: 06-folder-panel*
*Completed: 2026-03-14*
