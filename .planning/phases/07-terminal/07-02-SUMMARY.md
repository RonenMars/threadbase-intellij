---
phase: 07-terminal
plan: "02"
subsystem: ui
tags: [terminal, anaction, kotlin, coroutines, historyservice]

# Dependency graph
requires:
  - phase: 07-terminal/07-01
    provides: TerminalManager.resumeSession with sessionId, projectPath, account params
  - phase: 03-service-layer
    provides: HistoryService.getAllMeta() suspend function
provides:
  - "ConversationTreePanel context menu Resume in Terminal calls TerminalManager (not a stub)"
  - "ConversationWebViewPanel continueChat handler passes account from HistoryService to resumeSession"
affects: [08-commands-menus, 09-testing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "AnAction inline object pattern: same pattern as Open Conversation action in same file"
    - "scope.launch wrapping suspend HistoryService call inside synchronous message handler"

key-files:
  created: []
  modified:
    - src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt
    - src/main/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanel.kt

key-decisions:
  - "node.meta.account.takeIf { it.isNotBlank() } converts non-nullable String to String? for resumeSession account param"
  - "continueChat wraps TerminalManager call in scope.launch because getAllMeta() is suspend — cannot call directly from synchronous message handler"

patterns-established:
  - "AnAction in context menu: follow Open Conversation pattern (object : AnAction, getActionUpdateThread = BGT, e.project ?: return)"
  - "Suspend service calls in synchronous handlers: use existing scope.launch, do not block the calling thread"

requirements-completed: [TERM-01, TERM-02, TERM-03, TERM-04, TERM-05]

# Metrics
duration: 4min
completed: 2026-03-14
---

# Phase 7 Plan 02: Terminal Wiring Summary

**Real AnAction for Resume in Terminal in tree context menu + account propagation from HistoryService in JCEF webview continueChat handler**

## Performance

- **Duration:** ~4 min
- **Started:** 2026-03-14T16:39:00Z
- **Completed:** 2026-03-14T16:43:03Z
- **Tasks:** 2 of 3 (Task 3 is human smoke test — awaiting verification)
- **Files modified:** 2

## Accomplishments
- Replaced `stubAction("Resume in Terminal", AllIcons.Debugger.Console, "Coming in Phase 7")` with a real `AnAction` that calls `TerminalManager.getInstance(project).resumeSession(node.meta.sessionId, node.meta.projectPath, node.meta.account.takeIf { it.isNotBlank() })`
- Fixed `continueChat` bridge message handler in `ConversationWebViewPanel` to look up account via `HistoryService.getAllMeta()` and pass it to `resumeSession` — previously account was silently dropped
- All existing tests pass (BUILD SUCCESSFUL)

## Task Commits

Each task was committed atomically:

1. **Task 1: Replace stub action in ConversationTreePanel with real AnAction** - `ee8d374` (feat)
2. **Task 2: Fix continueChat handler in ConversationWebViewPanel to pass account** - `3df02a9` (feat)
3. **Task 3: Smoke test** — awaiting human verification

## Files Created/Modified
- `src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt` — Added TerminalManager import; replaced stub with real AnAction at line 334
- `src/main/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanel.kt` — continueChat handler now fetches account via getAllMeta() + scope.launch, passes to resumeSession

## Decisions Made
- `node.meta.account` is a non-nullable `String` — used `.takeIf { it.isNotBlank() }` to produce `String?` for `resumeSession`'s optional `account: String? = null` parameter
- `getAllMeta()` is `suspend` — wrapped `TerminalManager.resumeSession` call in `scope.launch` (the existing IO scope already defined at line 41 of ConversationWebViewPanel)

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 7 terminal integration code is complete — both entry points (tree context menu and JCEF webview) now call `TerminalManager.resumeSession` with full parameters
- Human smoke test (`./gradlew runIde`) required to verify terminal tab opens with correct name, command, working directory, and optional `--account` flag
- After smoke test passes: Phase 7 is complete; Phase 8 (Commands & Menus) can proceed

---
*Phase: 07-terminal*
*Completed: 2026-03-14*

## Self-Check: PASSED

- SUMMARY.md: FOUND
- Commit ee8d374 (Task 1): FOUND
- Commit 3df02a9 (Task 2): FOUND
