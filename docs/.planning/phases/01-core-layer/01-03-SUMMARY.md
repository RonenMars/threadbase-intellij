---
phase: 01-core-layer
plan: 03
subsystem: core
tags: [kotlin, kotlinx-serialization, profiles, export, filters, ci]

requires:
  - phase: 01-core-layer/01-01
    provides: Domain data classes (Profile, ProfilesConfig, Conversation, ConversationMeta, ExportFormat, SortOption, DateRangeOption)

provides:
  - ProfileManager: load/save/ensure profiles.json with DEFAULT_PROFILE fallback, getConfigDirs with ~ expansion
  - ExportFormatter: Markdown/JSON/plaintext export with ExportContent, suggested filename
  - ConversationFilters: applyFilters (project/account/dateRange), applySorting (5 SortOption values)
  - DATA-07 CI check: grep step in build.yml that fails if com.intellij imported in core/

affects: [02-scanner, 03-indexer, 04-ui-sidebar, 07-resume-session]

tech-stack:
  added: []
  patterns:
    - "Kotlin object singleton for stateless utility modules (ProfileManager, ExportFormatter, ConversationFilters)"
    - "kotlinx.serialization Json { ignoreUnknownKeys=true; prettyPrint=true } for profile config I/O"
    - "java.time.Instant.parse() for ISO-8601 timestamp comparison with try/catch -> Instant.EPOCH fallback"
    - "CI grep check pattern for architectural boundary enforcement"

key-files:
  created:
    - src/main/kotlin/com/claudehistory/core/profiles/ProfileManager.kt
    - src/main/kotlin/com/claudehistory/core/export/ExportFormatter.kt
    - src/main/kotlin/com/claudehistory/core/filters/ConversationFilters.kt
    - src/test/kotlin/com/claudehistory/core/ProfileManagerTest.kt
    - src/test/kotlin/com/claudehistory/core/ExportFormatterTest.kt
    - src/test/kotlin/com/claudehistory/core/ConversationFiltersTest.kt
  modified:
    - .github/workflows/build.yml

key-decisions:
  - "DEFAULT_PROFILE is a top-level val (not inside the object) for easy test access and companion-free access"
  - "ExportContent is a data class in export package (not in model/) since it is formatter-specific"
  - "FilterOptions is a data class in filters package alongside ConversationFilters"
  - "Timestamp comparison uses string sort for RECENT/OLDEST (ISO-8601 lexicographic sort is correct)"

patterns-established:
  - "Pure Kotlin core modules: zero com.intellij imports, enforced by DATA-07 CI grep step"
  - "Fallback-first profile loading: any parse error or empty profiles returns DEFAULT_PROFILE without throwing"

requirements-completed: [DATA-06, DATA-07]

duration: 4min
completed: 2026-03-13
---

# Phase 1 Plan 03: ProfileManager, ExportFormatter, ConversationFilters Summary

**Pure-Kotlin profile config, multi-format conversation export, and filter/sort logic with DATA-07 CI architectural boundary enforcement**

## Performance

- **Duration:** 4 min
- **Started:** 2026-03-13T06:31:22Z
- **Completed:** 2026-03-13T06:35:50Z
- **Tasks:** 3
- **Files modified:** 7

## Accomplishments

- ProfileManager with loadProfiles/ensureProfilesExist/saveProfiles/getConfigDirs, DEFAULT_PROFILE fallback for missing/malformed/empty JSON
- ExportFormatter producing Markdown (## You/## Claude headers), JSON (kotlinx pretty-print round-trip), and plain text ([You]/[Claude] labels) with suggested filename
- ConversationFilters.applyFilters supporting project/account/dateRange filtering and 5-way sorting via SortOption
- 27 unit tests across 3 test files, all passing
- DATA-07 CI grep step added to build.yml to fail the build on any com.intellij import in core/

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement ProfileManager, ExportFormatter, ConversationFilters** - `67a0bac` (feat)
2. **Task 2: Write unit tests** - `12749ba` (test)
3. **Task 3: Add DATA-07 CI check to build.yml** - `438090b` (chore)

## Files Created/Modified

- `src/main/kotlin/com/claudehistory/core/profiles/ProfileManager.kt` - Profile config I/O with fallback to DEFAULT_PROFILE
- `src/main/kotlin/com/claudehistory/core/export/ExportFormatter.kt` - Markdown/JSON/text export with ExportContent
- `src/main/kotlin/com/claudehistory/core/filters/ConversationFilters.kt` - Filter + sort logic with FilterOptions
- `src/test/kotlin/com/claudehistory/core/ProfileManagerTest.kt` - 7 tests
- `src/test/kotlin/com/claudehistory/core/ExportFormatterTest.kt` - 10 tests
- `src/test/kotlin/com/claudehistory/core/ConversationFiltersTest.kt` - 10 tests
- `.github/workflows/build.yml` - Added DATA-07 grep step after test run

## Decisions Made

- DEFAULT_PROFILE is a top-level val (not inside the object) for easy access by tests and calling code
- ExportContent and FilterOptions defined in their respective packages (export/, filters/) rather than model/ — they are formatter/filter-specific types not shared across the core
- Timestamp sort for RECENT/OLDEST uses string comparison (ISO-8601 lexicographic order is semantically correct, avoids Instant parsing overhead in hot paths)

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Fixed missing return statement in ensureProfilesExist**
- **Found during:** Task 1 (initial compilation)
- **Issue:** Kotlin compiler flagged missing return at end of if/else where the if branch used `return try { ... }` but the outer if/else itself was not an expression
- **Fix:** Restructured to `return if (...) { try { ... } } else { ... }` so Kotlin infers the return type from the expression
- **Files modified:** src/main/kotlin/com/claudehistory/core/profiles/ProfileManager.kt
- **Verification:** `./gradlew compileKotlin` BUILD SUCCESSFUL
- **Committed in:** 67a0bac (part of Task 1 commit)

**2. [Rule 1 - Bug] Fixed incorrect take(8) filename assertion in tests**
- **Found during:** Task 2 (test run)
- **Issue:** Test expected "sess-abc1" but `"sess-abc123".take(8)` = "sess-abc" (hyphen counts as a character)
- **Fix:** Corrected expected values to "conversation-sess-abc.md" etc.
- **Files modified:** src/test/kotlin/com/claudehistory/core/ExportFormatterTest.kt
- **Verification:** All 27 tests pass
- **Committed in:** 12749ba (part of Task 2 commit)

---

**Total deviations:** 2 auto-fixed (both Rule 1 bugs)
**Impact on plan:** Minor correctness fixes found during implementation and testing. No scope creep.

## Issues Encountered

None beyond the auto-fixed compilation and test assertion issues above.

## Next Phase Readiness

- Core layer (model, profiles, export, filters) complete and tested
- DATA-07 architectural boundary enforced by CI
- Ready for Plan 01-02 (ConversationScanner) if not yet complete, or Phase 2 work

---
*Phase: 01-core-layer*
*Completed: 2026-03-13*

## Self-Check: PASSED

- FOUND: src/main/kotlin/com/claudehistory/core/profiles/ProfileManager.kt
- FOUND: src/main/kotlin/com/claudehistory/core/export/ExportFormatter.kt
- FOUND: src/main/kotlin/com/claudehistory/core/filters/ConversationFilters.kt
- FOUND: src/test/kotlin/com/claudehistory/core/ProfileManagerTest.kt
- FOUND: src/test/kotlin/com/claudehistory/core/ExportFormatterTest.kt
- FOUND: src/test/kotlin/com/claudehistory/core/ConversationFiltersTest.kt
- FOUND: .planning/phases/01-core-layer/01-03-SUMMARY.md
- FOUND commit: 67a0bac (Task 1 - implementation)
- FOUND commit: 12749ba (Task 2 - tests)
- FOUND commit: 438090b (Task 3 - CI check)
