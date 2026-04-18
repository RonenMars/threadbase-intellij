---
phase: 05-jcef-viewer
plan: "01"
subsystem: ui
tags: [jcef, jbcef, kotlin, webview, bridge, file-editor, swing, resource-handler]

# Dependency graph
requires:
  - phase: 05-jcef-viewer/05-00
    provides: Vite+React webview assets at src/main/resources/webview/, lazy bridge.ts pattern, @Ignored stub test files
  - phase: 03-service-layer
    provides: HistoryService.loadConversation(), ExportFormatter.buildExportContent()
provides:
  - "BaseWebViewPanel: abstract JCEF panel with browser lifecycle, bridge injection, JBCefStreamResourceHandler setup"
  - "ConversationWebViewPanel: 5 bridge message types (copyMessage, openExternal, continueChat, exportConversation, ready)"
  - "ConversationFallbackPanel: Swing fallback shown when JBCefApp.isSupported() = false"
  - "ConversationFileType: custom FileType for LightVirtualFile (.claude-conv extension)"
  - "ConversationEditorProvider: FileEditorProvider registered in plugin.xml; sessionId-keyed virtual file cache"
  - "ConversationFileEditor: wraps WebViewPanel or FallbackPanel based on JCEF availability"
  - "TerminalManager: Phase 7 stub singleton"
  - "plugin.xml fileEditorProvider extension point registration"
affects: [05-jcef-viewer/05-02, 06-folder-panel, 07-terminal, 08-commands-menus]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "JBCefStreamResourceHandler via CefResourceRequestHandlerAdapter: JBCefStreamResourceHandler implements CefResourceHandler (not CefResourceRequestHandler) — must wrap in adapter"
    - "UserDataHolderBase extension on FileEditor: IntelliJ FileEditor extends UserDataHolder; implement via UserDataHolderBase superclass"
    - "Bridge injection only in CefLoadHandlerAdapter.onLoadEnd() — never before page load"
    - "window.pluginBridge.postMessage calls window.__pluginMessageCallback for lazy Kotlin-to-React delivery"
    - "window.__sendToKotlin exposes JBCefJSQuery invocation function for React-to-Kotlin path"

key-files:
  created:
    - src/main/kotlin/com/claudehistory/ui/webview/BaseWebViewPanel.kt
    - src/main/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanel.kt
    - src/main/kotlin/com/claudehistory/ui/webview/ConversationFallbackPanel.kt
    - src/main/kotlin/com/claudehistory/ui/webview/ConversationFileType.kt
    - src/main/kotlin/com/claudehistory/ui/webview/ConversationEditorProvider.kt
    - src/main/kotlin/com/claudehistory/ui/webview/ConversationFileEditor.kt
    - src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt
  modified:
    - src/main/resources/META-INF/plugin.xml
    - src/test/kotlin/com/claudehistory/ui/webview/FallbackPanelTest.kt

key-decisions:
  - "JBCefStreamResourceHandler wrapping: the class implements CefResourceHandler, not CefResourceRequestHandler; must return it from getResourceHandler() inside a CefResourceRequestHandlerAdapter — discovered during compile"
  - "UserDataHolderBase: ConversationFileEditor extends UserDataHolderBase to satisfy the UserDataHolder contract from FileEditor without manually implementing getUserData/putUserData"
  - "ExportContent.defaultFilename used (not suggestedFilename as plan stated) — actual field name from ExportFormatter.kt"
  - "Conversation.loadConversation(id) takes plain id (not sessionId) — matched to actual HistoryService API"
  - "File.writeText used for export (not VirtualFile.writeText) — avoids VFS complication for file save dialog result"

patterns-established:
  - "JCEF resource serving: CefRequestHandlerAdapter.getResourceRequestHandler → CefResourceRequestHandlerAdapter.getResourceHandler → JBCefStreamResourceHandler"
  - "Fallback-first FileEditor: check JBCefApp.isSupported() at construction; register WebViewPanel with Disposer only when JCEF is available"

requirements-completed: [VIEW-01, VIEW-06, VIEW-07, VIEW-08, VIEW-09, VIEW-10, VIEW-11, VIEW-12, VIEW-13]

# Metrics
duration: 20min
completed: 2026-03-14
---

# Phase 5 Plan 01: JCEF Viewer Infrastructure Summary

**Full Kotlin JCEF panel stack: BaseWebViewPanel with JBCefStreamResourceHandler + 5-message ConversationWebViewPanel + FileEditor/FileType/EditorProvider stack registered in plugin.xml**

## Performance

- **Duration:** ~20 min
- **Started:** 2026-03-14T05:40:56Z
- **Completed:** 2026-03-14T06:01:00Z
- **Tasks:** 2
- **Files modified:** 9 (7 created, 2 modified)

## Accomplishments
- `BaseWebViewPanel` implements full JCEF lifecycle: JBCefBrowser creation, JBCefJSQuery with IJPL-186252 NPE protection, JBCefStreamResourceHandler for classpath asset serving, bridge injection in onLoadEnd(), Disposer chain for browser + toPluginQuery
- `ConversationWebViewPanel` dispatches all 5 bridge message types with coroutine-based loadConversationData() and exportConversation()
- `ConversationFileEditor` stack with JBCefApp.isSupported() check, LightVirtualFile caching by sessionId in EditorProvider, plugin.xml fileEditorProvider registration
- FallbackPanelTest VIEW-13 structural test activated (non-@Ignored); full `./gradlew test` suite remains green

## Task Commits

Each task was committed atomically:

1. **Task 1: BaseWebViewPanel + ConversationWebViewPanel + TerminalManager stub** - `7e2cec1` (feat)
2. **Task 2: FileType + EditorProvider + FileEditor + FallbackPanel + plugin.xml** - `c5e8e56` (feat)

**Plan metadata:** (docs commit — see below)

## Files Created/Modified
- `src/main/kotlin/com/claudehistory/ui/webview/BaseWebViewPanel.kt` - Abstract JCEF panel with browser lifecycle, bridge injection, resource handler setup
- `src/main/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanel.kt` - Conversation-specific webview panel; handles all 5 bridge message types
- `src/main/kotlin/com/claudehistory/ui/webview/ConversationFallbackPanel.kt` - Swing panel shown when JCEF unavailable
- `src/main/kotlin/com/claudehistory/ui/webview/ConversationFileType.kt` - Custom FileType for LightVirtualFile keyed by session ID
- `src/main/kotlin/com/claudehistory/ui/webview/ConversationEditorProvider.kt` - FileEditorProvider with sessionId-keyed virtual file cache; registered in plugin.xml
- `src/main/kotlin/com/claudehistory/ui/webview/ConversationFileEditor.kt` - FileEditor wrapping ConversationWebViewPanel or ConversationFallbackPanel
- `src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt` - Phase 7 stub; resumeSession() logs intent only
- `src/main/resources/META-INF/plugin.xml` - Added fileEditorProvider extension point
- `src/test/kotlin/com/claudehistory/ui/webview/FallbackPanelTest.kt` - VIEW-13 structural test activated (removed @Ignore)

## Decisions Made
- JBCefStreamResourceHandler wrapping: it implements `CefResourceHandler` (not `CefResourceRequestHandler`); must be returned from `getResourceHandler()` inside a `CefResourceRequestHandlerAdapter` wrapper — discovered at compile time
- `UserDataHolderBase`: `ConversationFileEditor` extends this to satisfy the `UserDataHolder` contract without manually implementing `getUserData`/`putUserData` — IntelliJ's `FileEditor` interface extends `UserDataHolder`
- `ExportContent.defaultFilename` used (not `suggestedFilename` as plan stated) — matched to actual `ExportFormatter.kt` implementation
- `File.writeText()` used for export file write (not VirtualFile methods) — cleaner for save dialog results

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed CefRequestHandlerAdapter.getResourceRequestHandler return type mismatch**
- **Found during:** Task 1 (BaseWebViewPanel compilation)
- **Issue:** Plan spec said return `JBCefStreamResourceHandler` from `getResourceRequestHandler()` but the method returns `CefResourceRequestHandler`; `JBCefStreamResourceHandler` implements `CefResourceHandler` (different interface)
- **Fix:** Wrapped `JBCefStreamResourceHandler` in an anonymous `CefResourceRequestHandlerAdapter` that returns it from `getResourceHandler()`
- **Files modified:** src/main/kotlin/com/claudehistory/ui/webview/BaseWebViewPanel.kt
- **Verification:** compileKotlin exits 0
- **Committed in:** 7e2cec1 (Task 1 commit)

**2. [Rule 1 - Bug] Added UserDataHolderBase to ConversationFileEditor**
- **Found during:** Task 2 (ConversationFileEditor compilation)
- **Issue:** `FileEditor` extends `UserDataHolder` which requires `getUserData`/`putUserData` implementations — compile error
- **Fix:** Added `UserDataHolderBase()` as superclass which provides the implementation
- **Files modified:** src/main/kotlin/com/claudehistory/ui/webview/ConversationFileEditor.kt
- **Verification:** compileKotlin exits 0
- **Committed in:** c5e8e56 (Task 2 commit)

**3. [Rule 1 - Bug] Fixed ExportContent field name and API mismatch**
- **Found during:** Task 1 (ConversationWebViewPanel) + Task 2 (ConversationFallbackPanel)
- **Issue:** Plan used `content.suggestedFilename` but actual `ExportContent` has `defaultFilename`; plan also referenced `Conversation.meta.sessionId` but actual `Conversation` is flat (no meta field)
- **Fix:** Used `content.defaultFilename` and `conversation.sessionId` directly
- **Files modified:** ConversationWebViewPanel.kt, ConversationFallbackPanel.kt
- **Verification:** compileKotlin exits 0
- **Committed in:** 7e2cec1, c5e8e56

---

**Total deviations:** 3 auto-fixed (all Rule 1 — API surface mismatches between plan spec and actual compiled types)
**Impact on plan:** All auto-fixes necessary for compilation correctness. No scope creep.

## Issues Encountered
- `CefRequestHandlerAdapter.getResourceRequestHandler` signature uses `org.cef.misc.BoolRef` not `BooleanArray` — updated parameter type accordingly
- `kotlin.test` imports not available in test classpath — switched to `org.junit.Assert.assertNotNull/assertTrue`
- ConversationWebViewPanel `internal override` access modifier rejected (cannot weaken abstract public) — removed `internal`

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Full JCEF viewer infrastructure is in place; Plan 05-02 can focus on the React webview UI implementation
- `ConversationEditorProvider.getOrCreateVirtualFile(meta)` provides the entry point for Phase 4 tree UI to open conversations
- TerminalManager stub is ready for Phase 7 to implement `resumeSession()` with actual terminal API

## Self-Check: PASSED
