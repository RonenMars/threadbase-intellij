---
phase: 07-terminal
plan: "01"
subsystem: terminal
tags: [terminal, coroutines, IntelliJ-service, plugin-xml, EDT]

# Dependency graph
requires:
  - phase: 07-00
    provides: Wave 0 TerminalManagerTest scaffold with buildCmd helper and @Disabled stubs
  - phase: 03-service-layer
    provides: HistoryService @Service(Level.PROJECT) + CoroutineScope pattern to follow

provides:
  - TerminalManager as @Service(Level.PROJECT) with injected CoroutineScope
  - resumeSession creating real terminal tab via TerminalToolWindowManager.createShellWidget
  - buildResumeCommand internal function building "claude --resume <id> [--account <acc>]"
  - Clipboard fallback on terminal exception
  - projectService registration in plugin.xml

affects: [08-commands-menus, ConversationTreePanel, ConversationWebViewPanel]

# Tech tracking
tech-stack:
  added: [Dispatchers.EDT (com.intellij.openapi.application.EDT), TerminalToolWindowManager, ConcurrentHashMap]
  patterns: [project-service-with-coroutine-scope, EDT-dispatch-for-UI-ops, clipboard-fallback-on-exception]

key-files:
  created: []
  modified:
    - src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt
    - src/main/resources/META-INF/plugin.xml

key-decisions:
  - "Dispatchers.EDT requires import com.intellij.openapi.application.EDT — not imported anywhere else in the codebase; confirmed available in IntelliJ 2025.3"
  - "buildResumeCommand is internal (not private) so tests can call it directly; pure logic, no IntelliJ DI required"
  - "activeSessions map updated after sendCommandToExecute (not after createShellWidget) — reflects actual successful command send"
  - "Clipboard fallback wraps only the terminal creation path; no separate error handler needed"
  - "TerminalManager registered as projectService immediately alongside HistoryService to prevent ServiceNotRegisteredException at runtime"

patterns-established:
  - "EDT dispatch pattern: cs.launch(Dispatchers.EDT) for all UI-touching terminal operations"
  - "500ms delay before sendCommandToExecute — PTY initialization window before shell accepts input"
  - "Companion getInstance() uses project.service<T>() (not project.getService(T::class.java)) — Kotlin extension idiom"

requirements-completed: [TERM-01, TERM-02, TERM-03, TERM-04, TERM-05]

# Metrics
duration: 11min
completed: 2026-03-14
---

# Phase 07 Plan 01: TerminalManager Service Implementation Summary

**TerminalManager rewritten as @Service(Level.PROJECT) with EDT-dispatched createShellWidget + sendCommandToExecute, clipboard fallback, and projectService registration in plugin.xml**

## Performance

- **Duration:** 11 min
- **Started:** 2026-03-14T16:16:25Z
- **Completed:** 2026-03-14T16:27:41Z
- **Tasks:** 2
- **Files modified:** 2

## Accomplishments
- TerminalManager fully rewritten from manual stub to proper IntelliJ @Service(Level.PROJECT) with CoroutineScope injection
- resumeSession creates a real terminal tab (TerminalToolWindowManager.createShellWidget) with 500ms delay before sendCommandToExecute
- buildResumeCommand internal function handles --account flag when non-blank, omits it when null/blank
- Clipboard+modal fallback fires on any terminal exception (non-standard environments, CI, etc.)
- TerminalManager registered as projectService in plugin.xml so project.service<TerminalManager>() works at runtime
- All 9 TerminalManagerTest tests: 6 passed (TERM-02/04/05 pure logic), 3 skipped (@Disabled Wave 1 stubs)

## Task Commits

Each task was committed atomically:

1. **Task 1: Rewrite TerminalManager as @Service(Level.PROJECT)** - `167661a` (feat)
2. **Task 2: Register TerminalManager as projectService in plugin.xml** - `69c0673` (feat)

**Plan metadata:** (docs commit follows)

## Files Created/Modified
- `src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt` — Full rewrite: @Service(Level.PROJECT), resumeSession, buildResumeCommand (internal), isSessionActive, getActiveSessions, dispose
- `src/main/resources/META-INF/plugin.xml` — Added projectService entry for com.claudehistory.terminal.TerminalManager

## Decisions Made
- `Dispatchers.EDT` requires `import com.intellij.openapi.application.EDT` — confirmed available in IntelliJ 2025.3 after initial compile failure (auto-fixed Rule 3)
- buildResumeCommand is `internal` not `private` — tests can access it directly from same package/module
- activeSessions updated after command send (not after widget creation) to reflect successful command delivery
- Plugin.xml entry placed between HistoryService and postStartupActivity to match plan specification

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Added missing import for Dispatchers.EDT**
- **Found during:** Task 1 (TerminalManager rewrite)
- **Issue:** `cs.launch(Dispatchers.EDT)` compiled with `Unresolved reference 'EDT'` — import `com.intellij.openapi.application.EDT` was missing from file
- **Fix:** Added `import com.intellij.openapi.application.EDT` to imports block
- **Files modified:** src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt
- **Verification:** Compilation succeeded, all tests green
- **Committed in:** 167661a (Task 1 commit)

---

**Total deviations:** 1 auto-fixed (1 blocking — missing import)
**Impact on plan:** Necessary for compilation. No scope creep.

## Issues Encountered
- Initial compile failed with `Unresolved reference 'EDT'` because the plan's class template omitted the `import com.intellij.openapi.application.EDT` line. Added per Rule 3 (blocking issue auto-fix).

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- TerminalManager is fully functional as a project service
- ConversationTreePanel line 334 stub action ("Coming in Phase 7") still points to placeholder — Phase 8 or Wave 2 of Phase 7 should wire the real AnAction calling TerminalManager.getInstance(project).resumeSession(...)
- ConversationWebViewPanel already calls resumeSession but doesn't pass the account parameter — noted in research as deferred to Wave 2 (load ConversationMeta from HistoryService in continueChat handler)
- Full test suite green; plugin builds successfully

---
*Phase: 07-terminal*
*Completed: 2026-03-14*

## Self-Check: PASSED
- FOUND: src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt
- FOUND: src/main/resources/META-INF/plugin.xml
- FOUND: .planning/phases/07-terminal/07-01-SUMMARY.md
- FOUND commit: 167661a (feat(07-01): rewrite TerminalManager as @Service)
- FOUND commit: 69c0673 (feat(07-01): register TerminalManager as projectService)
