---
phase: 07-terminal
plan: "02"
subsystem: ui
tags: [terminal, anaction, kotlin, coroutines, historyservice]

# Dependency graph
requires:
  - phase: 07-terminal/07-01
    provides: TerminalManager.resumeSession with sessionId, projectPath params
  - phase: 03-service-layer
    provides: HistoryService.getAllMeta() suspend function
provides:
  - "ConversationTreePanel context menu Resume in Terminal calls TerminalManager (not a stub)"
  - "ConversationWebViewPanel continueChat handler passes sessionId and projectPath to resumeSession"
  - "buildResumeCommand produces plain claude --resume <sessionId> (no --account flag)"
affects: [08-commands-menus, 09-testing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "AnAction inline object pattern: same pattern as Open Conversation action in same file"
    - "scope.launch wrapping suspend HistoryService call inside synchronous message handler"
    - "Verify CLI flag existence via smoke test before merging metadata propagation"

key-files:
  created: []
  modified:
    - src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt
    - src/main/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanel.kt
    - src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt
    - src/test/kotlin/com/claudehistory/terminal/TerminalManagerTest.kt

key-decisions:
  - "--account flag removed from buildResumeCommand: not a valid claude CLI option (discovered in smoke test)"
  - "continueChat wraps TerminalManager call in scope.launch because getAllMeta() is suspend — cannot call directly from synchronous message handler"

patterns-established:
  - "AnAction in context menu: follow Open Conversation pattern (object : AnAction, getActionUpdateThread = BGT, e.project ?: return)"
  - "Suspend service calls in synchronous handlers: use existing scope.launch, do not block the calling thread"

requirements-completed: [TERM-01, TERM-02, TERM-03, TERM-04, TERM-05]

# Metrics
duration: 15min
completed: 2026-03-14
---

# Phase 7 Plan 02: Terminal Wiring Summary

**Both Resume in Terminal entry points (tree context menu + JCEF webview) wired to TerminalManager.resumeSession; --account flag removed after smoke test confirmed it is not a valid claude CLI option**

## Performance

- **Duration:** ~15 min
- **Started:** 2026-03-14T16:39:00Z
- **Completed:** 2026-03-14T18:52:00Z
- **Tasks:** 3 of 3
- **Files modified:** 4

## Accomplishments
- Replaced `stubAction("Resume in Terminal", AllIcons.Debugger.Console, "Coming in Phase 7")` with a real `AnAction` that calls `TerminalManager.getInstance(project).resumeSession(node.meta.sessionId, node.meta.projectPath)`
- Fixed `continueChat` bridge message handler in `ConversationWebViewPanel` to call `resumeSession` with sessionId and projectPath
- Smoke test (Test A and Test B) passed: terminal tab opens with name "Claude: <sessionId[:8]>", `claude --resume <sessionId>` command appears after ~500ms, working directory is the conversation's projectPath
- Removed `--account` flag from `buildResumeCommand` and all call sites after smoke test Test C revealed `--account` is not a valid claude CLI option

## Task Commits

Each task was committed atomically:

1. **Task 1: Replace stub action in ConversationTreePanel with real AnAction** - `ee8d374` (feat)
2. **Task 2: Fix continueChat handler in ConversationWebViewPanel to pass account** - `3df02a9` (feat)
3. **Task 3: Smoke test + fix --account** - `63bde1b` (fix)

**Plan metadata:** `1b89fb5` (docs: complete terminal wiring plan — awaiting smoke test)

## Files Created/Modified
- `src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt` — Added TerminalManager import; replaced stub with real AnAction; account param removed in Task 3 fix
- `src/main/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanel.kt` — continueChat handler uses scope.launch + resumeSession; account propagation removed in Task 3 fix
- `src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt` — buildResumeCommand simplified to `claude --resume <sessionId>` with no --account
- `src/test/kotlin/com/claudehistory/terminal/TerminalManagerTest.kt` — --account test cases removed to match simplified command builder

## Decisions Made
- `--account` flag removed: Smoke test Test C failed because `--account` is not a recognized option in the claude CLI. Removed from `buildResumeCommand` and all callers. Account metadata remains in `ConversationMeta` but is no longer forwarded to the terminal command.
- `getAllMeta()` is `suspend` — wrapped `TerminalManager.resumeSession` call in `scope.launch` (the existing IO scope already defined in ConversationWebViewPanel)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] --account flag invalid in claude CLI**
- **Found during:** Task 3 (Smoke test)
- **Issue:** Smoke test Test C verified that `--account <account>` appended to the claude command caused a CLI error — `--account` is not a recognized flag in the claude CLI
- **Fix:** Removed account parameter from `buildResumeCommand`, removed account propagation from `ConversationTreePanel` AnAction and `ConversationWebViewPanel` continueChat handler, updated `TerminalManagerTest` to remove `--account` test cases
- **Files modified:** TerminalManager.kt, ConversationTreePanel.kt, ConversationWebViewPanel.kt, TerminalManagerTest.kt
- **Verification:** Smoke test approved after fix; terminal opens cleanly with `claude --resume <sessionId>` only
- **Committed in:** `63bde1b` (fix commit)

---

**Total deviations:** 1 auto-fixed (Rule 1 - bug in command construction)
**Impact on plan:** Must-have truth "When account is non-blank: --account <account> is appended" was invalidated by CLI reality. All other must-have truths satisfied. No scope change.

## Issues Encountered

Smoke test Test C (--account flag) failed because `--account` does not exist in the claude CLI. Resolved by removing the flag entirely from the command builder and all callers.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Phase 7 (Terminal Integration) is fully complete: TerminalManager service, plugin.xml registration, both UI entry points wired, smoke-tested and approved
- Phase 8 (Commands & Menus) can proceed — terminal actions are stable
- Remaining concern: `TerminalSendTextBuilder` is marked experimental API in 2025.3 — monitor for deprecation

---
*Phase: 07-terminal*
*Completed: 2026-03-14*

## Self-Check: PASSED

- SUMMARY.md: FOUND
- Commit ee8d374 (Task 1): FOUND
- Commit 3df02a9 (Task 2): FOUND
- Commit 63bde1b (Task 3 fix): FOUND
