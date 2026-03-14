---
phase: 05-jcef-viewer
plan: "03"
subsystem: ui
tags: [jcef, webview, bridge, tree, kotlin, typescript, loading, types]

# Dependency graph
requires:
  - phase: 05-jcef-viewer/05-01
    provides: BaseWebViewPanel + ConversationWebViewPanel + Kotlin bridge infrastructure
  - phase: 05-jcef-viewer/05-02
    provides: React rendering layer + bridge.ts

provides:
  - End-to-end working conversation viewer: double-click → JCEF tab → rendered conversation
  - TypeScript types aligned with Kotlin Conversation/ConversationMessage model (content: String)
  - Semi-transparent loading overlay in sidebar (JLayeredPane-based) with animated spinner
  - JBLoadingPanel on conversation tab (start on open, stop when data sent)
  - sessionIdIndex (unbounded map) in ConversationScanner bypassing LRU eviction for 500+ sessions
  - ${`...`} template literal escaping in sendToWebview preventing JS crash on code conversations
  - Double-click using getPathForLocation() for reliable hit detection

affects:
  - 06-folder-panel (ConversationTreePanel.kt heavily modified — understand new JLayeredPane structure)
  - 09-testing (ConversationEditorProviderTest activated with 5 passing tests)

# Tech tracking
tech-stack:
  patterns:
    - JLayeredPane with doLayout() override for tree loading overlay (DEFAULT/PALETTE/POPUP layers)
    - AnimatedIcon.Default() scaled via Graphics2D.scale() for custom spinner size
    - JBLoadingPanel wrapping JCEF browser component for per-tab loading state
    - sessionIdIndex (unbounded MutableMap) alongside LRU metaCache to handle large conversation sets
    - Template literal escaping: replace("\\", "\\\\").replace("`", "\\`").replace("\${", "\\\${")
    - bridge.ts retry loop: setTimeout(tryPost, 50) until window.__sendToKotlin available
    - onLoadEnd injects bridge + self-sends {"type":"ready"} to trigger Kotlin load

key-files:
  modified:
    - src/main/kotlin/com/claudehistory/ui/webview/BaseWebViewPanel.kt
    - src/main/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanel.kt
    - src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt
    - src/main/kotlin/com/claudehistory/ui/tree/ConversationTreeStructure.kt
    - src/main/kotlin/com/claudehistory/ui/tree/TreeToolbarActions.kt
    - src/main/kotlin/com/claudehistory/ui/tree/ClaudeHistoryToolWindowFactory.kt
    - src/main/kotlin/com/claudehistory/core/scanner/ConversationScanner.kt
    - webview/src/bridge.ts
    - webview/src/main.tsx
    - webview/src/App.tsx
    - webview/src/types.ts
    - webview/src/components/MessageCard.tsx
  deleted:
    - webview/src/components/ToolCallCard.tsx

key-decisions:
  - "types.ts rewritten to match Kotlin flat model: message.type ('user'/'assistant'), content: String — original types.ts expected ContentBlock[] array causing silent React crash"
  - "sessionIdIndex added as unbounded map: metaCache is LRU(100) but user has 518 conversations — most evicted before click"
  - "JCEF loaded via http://localhost not file:/// — CEF resource handler only intercepts http(s) requests"
  - "Template literal ${} escaping: conversations contain code with ${expr} which breaks JS template literal injection"
  - "JLayeredPane chosen over JBLoadingPanel for sidebar: JBLoadingPanel has no semi-transparent dimming; JLayeredPane allows custom overlay at PALETTE_LAYER"
  - "getPathForLocation() replaces selectionPath for double-click: more reliable, doesn't depend on selection state"
  - "ToolCallCard.tsx deleted: Kotlin scanner extracts content as plain String, no ContentBlock array sent to webview"

patterns-established:
  - "sendToWebview escapes: backslash → double-backslash, backtick → escaped backtick, ${ → \\${"
  - "Sidebar loading: startLoading() always called on EDT (ClaudeHistoryToolWindowFactory / RefreshAction.actionPerformed)"
  - "Tab loading: JBLoadingPanel.startLoading() in ConversationWebViewPanel.init, stopLoading() after sendToWebview"
  - "Empty-state text cleared in startLoading(), restored in stopLoading() to avoid flash during scan"

requirements-completed: [VIEW-01, VIEW-02, VIEW-03, VIEW-04, VIEW-05, VIEW-06, VIEW-07, VIEW-08, VIEW-09, VIEW-10, VIEW-11]

# Metrics
duration: ~3h (iterative smoke-test session)
completed: 2026-03-14
---

# Phase 5 Plan 03: End-to-End Wiring + Smoke Test Fixes Summary

**Wired tree double-click to JCEF conversation viewer, fixed 8 layered bugs found during smoke testing, and added native loading overlays for both sidebar and conversation tabs**

## Performance

- **Duration:** ~3 hours (iterative)
- **Completed:** 2026-03-14
- **Tasks:** 1 planned task + extensive smoke-test iteration
- **Files modified:** 13 (Kotlin: 7, TypeScript: 6)

## Accomplishments

- Full Phase 5 end-to-end working: double-click → JCEF tab → conversation renders with markdown
- Fixed all 8 bugs discovered during smoke testing (see Deviations)
- Native loading overlay for sidebar (semi-transparent dim + 24×24 spinner + "Loading..." label)
- Native JBLoadingPanel per conversation tab while data loads
- Refresh button shows loading overlay immediately on EDT
- Empty-state text hidden during loading scan, restored after
- Double-click reliable via `getPathForLocation()` instead of `selectionPath`
- 518 conversations supported without LRU eviction breaking load

## Deviations from Plan

### Bugs Fixed During Smoke Testing

**1. JCEF panel blank (ERR_CONNECTION_REFUSED)**
- `file:///index.html` bypassed CEF resource handler → changed to `http://localhost/index.html?theme=$theme`
- Query param broke URL matching → fixed with `substringBefore("?")`

**2. CSS not loading / white background**
- Resource handler matched `/assets/main.css` but Vite outputs `/assets/index.css` → fixed filename

**3. Bridge direction wrong**
- `bridge.ts` called `window.pluginBridge.postMessage` (Kotlin→React direction) instead of `window.__sendToKotlin` (React→Kotlin) → rewrote bridge.ts

**4. 'ready' race condition**
- React `useEffect` fires before `onLoadEnd` injects `__sendToKotlin` → added retry loop in bridge.ts + bridge self-sends `{"type":"ready"}` after injection

**5. NPE on loadConversationData**
- `project.getService(CoroutineScope::class.java)` returned null → replaced with local `CoroutineScope(SupervisorJob() + Dispatchers.IO)`

**6. loadConversation returns null (LRU eviction)**
- `metaCache` LRU capacity 100 but user has 518 conversations; keyed by file path but looked up by sessionId → added unbounded `sessionIdIndex` keyed by sessionId

**7. TypeScript type mismatch (silent React crash)**
- TypeScript `ConversationMessage.content: ContentBlock[]` but Kotlin sends `content: String` → `message.content.map()` on a String throws TypeError, React unmounts silently → rewrote types.ts to match Kotlin flat model, simplified MessageCard to render string via ReactMarkdown

**8. `${...}` in template literal injection**
- `sendToWebview` embeds JSON in backtick template literal → conversations with code containing `${expr}` cause JS ReferenceError, React never receives data → added `replace("\${", "\\\${")` escaping

### UX Improvements Added

- Loading state: removed `LoadingNode` tree leaf, added `JLayeredPane`-based semi-transparent overlay
- Spinner: `AnimatedIcon.Default()` scaled 1.5× to 24×24 with "Loading..." label below
- `JBLoadingPanel` on each conversation tab (component override via `open val`)
- Empty-state text hidden during loading
- IDE sidebar icon updated to 16×16, white stroke, thinner

## Issues Encountered

All issues were layered bugs in the bridge/rendering stack, diagnosed iteratively from IDE logs. No external dependencies or configuration issues.

## Next Phase Readiness

- Phase 6 (folder panel) can proceed: ConversationTreePanel fully wired, tree structure stable
- Note: ConversationTreePanel now uses `JLayeredPane` (`treeContainer`) instead of direct scroll pane — Phase 6 work on tree panel should account for this structure
- `startLoading()` / `stopLoading()` are `internal` methods available to callers in the same package

---
*Phase: 05-jcef-viewer*
*Completed: 2026-03-14*
