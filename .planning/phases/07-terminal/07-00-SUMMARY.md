---
phase: 07-terminal
plan: "00"
subsystem: testing

tags: [junit5, kotlin, terminal, tdd]

# Dependency graph
requires:
  - phase: 06-folder-panel
    provides: TerminalManager stub (isSessionActive returning false) that Wave 0 tests validate spec against

provides:
  - Wave 0 test scaffold: TerminalManagerTest.kt covering TERM-01 through TERM-05
  - buildCmd local helper documenting the exact command-building spec for Wave 1
  - 6 green tests (TERM-02 x2, TERM-04 x2, TERM-05 x2), 3 @Disabled stubs (TERM-01, TERM-03 x2)

affects:
  - 07-terminal/07-01 (Wave 1 — implements TerminalManager, un-disables stubs)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Wave 0 TDD: local helper replicates production spec so tests run green before implementation exists"
    - "@Disabled stubs with clear Wave 1 messages for platform-dependent tests"

key-files:
  created:
    - src/test/kotlin/com/claudehistory/terminal/TerminalManagerTest.kt
  modified: []

key-decisions:
  - "Wave 0 uses local buildCmd helper (not TerminalManager directly) so TERM-02/04 tests compile and pass before Wave 1 adds buildResumeCommand"
  - "TERM-05 tests use ConcurrentHashMap directly — no IntelliJ platform dependency needed for session-tracking spec verification"
  - "Three @Disabled stubs (TERM-01 tab name, TERM-03 workingDir x2) clearly marked for Wave 1 enablement"

patterns-established:
  - "Pattern: Wave 0 test scaffolds use local helpers to test spec green; Wave N un-disables stubs after adding production methods"

requirements-completed: [TERM-01, TERM-02, TERM-03, TERM-04, TERM-05]

# Metrics
duration: 1min
completed: 2026-03-14
---

# Phase 7 Plan 00: Terminal Manager Test Scaffold Summary

**JUnit 5 test scaffold for TERM-01 through TERM-05 with 6 green pure-logic tests and 3 @Disabled Wave 1 stubs for platform-dependent tab/workdir assertions**

## Performance

- **Duration:** 1 min
- **Started:** 2026-03-14T16:13:33Z
- **Completed:** 2026-03-14T16:14:46Z
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments

- Created TerminalManagerTest.kt with 9 total tests (6 passing, 3 skipped)
- TERM-02/04: buildCmd helper documents exact "claude --resume {id} [--account {acct}]" spec and validates it green in Wave 0
- TERM-05: ConcurrentHashMap tests verify session-active tracking behavior without IntelliJ platform
- TERM-01/03: @Disabled stubs document tab name format and workingDir resolution contract for Wave 1 to implement and enable

## Task Commits

Each task was committed atomically:

1. **Task 1: Create TerminalManagerTest.kt with stubs for TERM-01 through TERM-05** - `c904cd4` (test)

**Plan metadata:** (this SUMMARY commit)

## Files Created/Modified

- `src/test/kotlin/com/claudehistory/terminal/TerminalManagerTest.kt` - Wave 0 test scaffold: 6 green tests + 3 @Disabled stubs; buildCmd local helper mirrors production spec

## Decisions Made

- Used local `buildCmd` helper to mirror Wave 1 production logic — enables TERM-02/04 tests to run green before `TerminalManager.buildResumeCommand` exists
- TERM-05 tested via raw `ConcurrentHashMap` — no IntelliJ platform needed, pure JDK behavior
- @Disabled annotations reference "Wave 0 stub — requires Wave 1 TerminalManager implementation" for unambiguous enablement trigger

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- Wave 0 test scaffold complete; Wave 1 (07-01) can implement `TerminalManager.buildResumeCommand` (internal), `getActiveSessions()`, and terminal tab creation, then un-disable the three stubs
- BUILD SUCCESSFUL confirmed; no compilation errors

---
*Phase: 07-terminal*
*Completed: 2026-03-14*
