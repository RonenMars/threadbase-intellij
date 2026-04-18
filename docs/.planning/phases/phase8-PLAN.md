# Phase 8 Plan: Actions, Menus, Export

## Goal
Complete the full interaction surface: keyboard shortcut, context menu wired per node type, export dialog.

## Analysis of Existing Code
- `ConversationTreePanel.kt`: Already has a `ConversationTreeActionGroup` inner class with context menu stubs.
  - "Open Conversation" — fully implemented
  - "Resume in Terminal" — fully implemented
  - "Export" — STUB (shows coming-soon message)
  - "Copy Session ID" — uses `java.awt.Toolkit` clipboard (not `CopyPasteManager`)
  - PathSegmentNode → returns `emptyArray()` (no popup shown at all)
- `plugin.xml` has an empty `<actions>` section with placeholder comment.
- No `FocusSearchAction` exists yet.
- `ConversationWebViewPanel.kt` already has full export logic with `FileSaverDescriptor`.
- `ExportFormatter.buildExportContent()` returns `ExportContent` with filename, extension, content.

## Tasks

### Task 1: FocusSearchAction + Keyboard Shortcut
- Create `FocusSearchAction` in `actions/` package
- It needs a reference to the `SearchTextField` in `ConversationTreePanel`
- Solution: Make `searchField` accessible from `ConversationTreePanel`, register action with `ClaudeHistoryToolWindowFactory` as the component
- Register in plugin.xml with `<keyboard-shortcut first-keystroke="ctrl shift H"/>`
- The action must look up the tool window panel via `ToolWindowManager` and call `focusSearch()`

### Task 2: Replace Export Stub with Real ExportDialog
- The `ConversationWebViewPanel` already has export logic — reuse `ExportFormatter` + `FileSaverDescriptor` pattern
- In `ConversationTreePanel.ConversationTreeActionGroup`, replace `stubAction("Export", ...)` with a real export action
- Export action: load conversation via `HistoryService.loadConversation()` then show file save dialog
- Need to handle: loading conversation (suspend fn) → must launch on coroutine scope

### Task 3: Fix Copy Session ID to use CopyPasteManager
- Replace `java.awt.Toolkit.getDefaultToolkit().systemClipboard` with `CopyPasteManager.getInstance()`
- Already imported in TerminalManager; need to import in ConversationTreePanel

### Task 4: Add Browse Folder for PathSegmentNode
- Currently PathSegmentNode right-click returns `emptyArray()` so NO popup shows
- Wire right-click on PathSegmentNode → "Browse Folder" stub using notification instead of Messages

### Task 5: Register FocusSearchAction in plugin.xml

## Key IntelliJ Constraints
- All `getActionUpdateThread()` must return `ActionUpdateThread.BGT`
- Export suspend call → use `panel.cs.launch { ... }` to stay on the correct scope
- `FileSaverDescriptor` must be invoked on EDT (inside `invokeLater`)
- `CopyPasteManager` is the correct IDE clipboard API
