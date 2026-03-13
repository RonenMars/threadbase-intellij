---
phase: 03-service-layer
plan: 01
subsystem: services
tags: [intellij-plugin, persistent-state, coroutines, lucene, profiles]

# Dependency graph
requires:
  - phase: 01-core-layer
    provides: ConversationScanner, ConversationFilters, ProfileManager, Models (ConversationMeta, Conversation, SortOption, DateRangeOption)
  - phase: 02-search-engine
    provides: ConversationIndexer, SearchResult
provides:
  - HistorySettings: application-level PersistentStateComponent persisting sort, dateRange, lastQuery, defaultProfile
  - HistoryService: project-level service orchestrating scanner + indexer + profiles with CoroutineScope injection
  - HistoryStartupActivity: lightweight ProjectActivity that pre-warms ProfileManager only
  - plugin.xml registrations for all three (applicationService, projectService, postStartupActivity)
affects:
  - 04-ui-tree
  - 05-viewer
  - 06-actions
  - 08-actions

# Tech tracking
tech-stack:
  added: []
  patterns:
    - PersistentStateComponent with nested State inner class (no top-level @Storage)
    - Project service with constructor-injected CoroutineScope (IntelliJ 2025.3 auto-injection)
    - Mutex-guarded lazy initialization pattern (initMutex.withLock)
    - ProjectActivity suspend-based startup (modern 2025.3 API, not deprecated StartupActivity)

key-files:
  created:
    - src/main/kotlin/com/claudehistory/services/HistorySettings.kt
    - src/main/kotlin/com/claudehistory/services/HistoryService.kt
    - src/main/kotlin/com/claudehistory/services/HistoryStartupActivity.kt
  modified:
    - src/main/resources/META-INF/plugin.xml

key-decisions:
  - "HistoryService constructor takes (Project, CoroutineScope) — IntelliJ 2025.3 auto-injects CoroutineScope for project services, no extra wiring needed"
  - "ensureInitialized() uses Mutex not @Synchronized — coroutine-safe, non-blocking, works with suspend functions"
  - "refresh() resets initialized=false and re-runs full scan/index inline under same mutex — simpler than separate flag"
  - "HistoryStartupActivity uses ProjectActivity (suspend-based) not deprecated StartupActivity — runs in background coroutine by platform"

patterns-established:
  - "Service getInstance() via project.getService() / ApplicationManager.getApplication().getService() — standard IntelliJ DI pattern"
  - "State inner class in PersistentStateComponent uses only primitive types (String/Int/Boolean) — required by persistence framework"

requirements-completed: [SVCL-01, SVCL-02, SVCL-03, SVCL-04, SVCL-05, SVCL-06]

# Metrics
duration: 2min
completed: 2026-03-13
---

# Phase 3 Plan 01: Service Layer Summary

**IntelliJ DI service layer wiring HistorySettings (PersistentStateComponent), HistoryService (mutex-guarded lazy scanner+indexer orchestrator with constructor-injected CoroutineScope), and HistoryStartupActivity (ProfileManager pre-warm only) into plugin.xml**

## Performance

- **Duration:** 2 min
- **Started:** 2026-03-13T20:55:43Z
- **Completed:** 2026-03-13T20:57:50Z
- **Tasks:** 3
- **Files modified:** 4

## Accomplishments
- HistorySettings persists 4 user preferences (sort, dateRange, lastQuery, defaultProfile) as an application-level service using PersistentStateComponent
- HistoryService orchestrates scanner + indexer + profiles with a Mutex-guarded ensureInitialized() (first-call lazy, not startup), constructor-injected CoroutineScope, and Disposable cleanup
- HistoryStartupActivity uses the modern ProjectActivity suspend API, pre-warms ProfileManager in <50ms, no JSONL scanning
- All three registered in plugin.xml; full build passes with all tests green

## Task Commits

Each task was committed atomically:

1. **Task 1: Create HistorySettings persistent state service** - `dc41187` (feat)
2. **Task 2: Create HistoryService and HistoryStartupActivity** - `1566dec` (feat)
3. **Task 3: Register services and startup activity in plugin.xml** - `82bb657` (feat)

## Files Created/Modified
- `src/main/kotlin/com/claudehistory/services/HistorySettings.kt` - Application-level PersistentStateComponent with typed getters/setters for SortOption and DateRangeOption
- `src/main/kotlin/com/claudehistory/services/HistoryService.kt` - Project-level service orchestrating scanner/indexer/profiles with Mutex-guarded lazy init
- `src/main/kotlin/com/claudehistory/services/HistoryStartupActivity.kt` - Lightweight ProjectActivity pre-warming ProfileManager only
- `src/main/resources/META-INF/plugin.xml` - Added applicationService, projectService, postStartupActivity registrations

## Decisions Made
- HistoryService constructor takes `(Project, CoroutineScope)` — IntelliJ 2025.3 auto-injects CoroutineScope for project services, no extra wiring needed
- `ensureInitialized()` uses `Mutex` (not `@Synchronized`) — coroutine-safe, non-blocking, works correctly in suspend context
- `refresh()` resets `initialized=false` and re-runs full scan/index inline under same mutex — simpler and cleaner than using separate flags
- `HistoryStartupActivity` uses `ProjectActivity` (suspend-based) not the deprecated `StartupActivity` — runs in background coroutine by platform

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Service layer complete; Phase 4 (UI tree) can call `HistoryService.getInstance(project)`, `ensureInitialized()`, `getAllMeta()`, `search()`, and `getFilteredMeta()`
- HistorySettings ready for UI to read/write sort preference and last search query
- No blockers for Phase 4

## Self-Check: PASSED

All 3 files created and all 3 commits verified.

---
*Phase: 03-service-layer*
*Completed: 2026-03-13*
