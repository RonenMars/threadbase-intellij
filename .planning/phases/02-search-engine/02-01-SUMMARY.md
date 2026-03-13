---
phase: 02-search-engine
plan: 01
subsystem: search
tags: [lucene, kotlin, indexer, full-text-search, in-memory]

# Dependency graph
requires:
  - phase: 01-core-layer
    provides: ConversationMeta model, ConversationScanner JSONL parser
provides:
  - SearchResult data class (id, score, projectPath, preview)
  - ConversationIndexer Lucene 9.x in-memory search engine
  - model field on ConversationMeta populated from first assistant message
affects: [03-ui-sidebar, 07-conversation-loading, search-service-integration]

# Tech tracking
tech-stack:
  added: []  # Lucene 9.12.3 was already in build.gradle.kts; no new deps added
  patterns:
    - Context classloader switch around IndexWriter construction for plugin classloader isolation
    - SearcherManager acquire/release pattern for thread-safe concurrent reads
    - ByteBuffersDirectory for zero-disk in-memory Lucene index
    - MultiFieldQueryParser with QueryParser.escape(query) + "*" for prefix matching
    - updateDocument with Term("id") for upsert semantics (no duplicates on re-index)

key-files:
  created:
    - src/main/kotlin/com/claudehistory/core/search/SearchResult.kt
    - src/main/kotlin/com/claudehistory/core/search/ConversationIndexer.kt
  modified:
    - src/main/kotlin/com/claudehistory/core/model/Models.kt
    - src/main/kotlin/com/claudehistory/core/scanner/ConversationScanner.kt

key-decisions:
  - "Context classloader switch (Thread.currentThread().contextClassLoader = this::class.java.classLoader) wraps IndexWriter construction — required because Lucene 9.x uses ServiceLoader.load(Codec.class) internally which fails under IntelliJ's plugin classloader (SRCH-06)"
  - "Empty query returns emptyList() immediately — not all documents — matching search UX expectation that blank input shows nothing (SRCH-04)"
  - "model field stored with Field.Store.NO in Lucene — it is only used for search filtering, not for display (projectPath and preview are stored for display)"
  - "ConversationMeta.model added as val model: String? = null with default to maintain backward compatibility at all call sites"

patterns-established:
  - "Plugin classloader isolation: any Lucene operation using ServiceLoader must switch context classloader to this::class.java.classLoader before calling Lucene APIs"
  - "All core/search/ files must have zero com.intellij imports (DATA-07 boundary)"
  - "dispose() closes resources in reverse creation order: searcherManager -> writer -> directory, each wrapped in try/catch"

requirements-completed: [SRCH-01, SRCH-02, SRCH-03, SRCH-04, SRCH-05, SRCH-06, SRCH-07]

# Metrics
duration: 2min
completed: 2026-03-13
---

# Phase 02 Plan 01: ConversationIndexer Summary

**Lucene 9.12.3 in-memory full-text search engine with 7-field indexing, prefix matching, plugin classloader isolation, and thread-safe SearcherManager acquire/release pattern**

## Performance

- **Duration:** 2 min
- **Started:** 2026-03-13T07:07:14Z
- **Completed:** 2026-03-13T07:09:10Z
- **Tasks:** 2
- **Files modified:** 4

## Accomplishments

- ConversationMeta gains `model` field (String? = null) populated from first assistant message in JSONL scan
- SearchResult data class delivers id, score, projectPath, preview to callers with zero Lucene coupling
- ConversationIndexer implements initialize/addDocuments/search/clear/dispose lifecycle with all SRCH requirements met
- search() covers model field enabling "search by opus" to find claude-opus conversations (SRCH-02)
- Context classloader switch prevents ServiceLoader failure under IntelliJ's plugin classloader (SRCH-06)

## Task Commits

Each task was committed atomically:

1. **Task 1: Add model field to ConversationMeta and populate in scanner** - `7eff017` (feat)
2. **Task 2: Create SearchResult data class and ConversationIndexer** - `95c7bb9` (feat)

## Files Created/Modified

- `src/main/kotlin/com/claudehistory/core/model/Models.kt` - Added `val model: String? = null` as last field of ConversationMeta
- `src/main/kotlin/com/claudehistory/core/scanner/ConversationScanner.kt` - Track first non-null model from JSONL entries and pass to ConversationMeta constructor
- `src/main/kotlin/com/claudehistory/core/search/SearchResult.kt` - New: data class with id, score, projectPath, preview
- `src/main/kotlin/com/claudehistory/core/search/ConversationIndexer.kt` - New: Lucene in-memory indexer with classloader switch, 7-field indexing, prefix search, thread-safe acquire/release, dispose

## Decisions Made

- Context classloader switch wraps only IndexWriter construction (not all Lucene operations) — the minimum surface area for the fix
- MultiFieldQueryParser fields list excludes `id` and `sessionId` StringFields from search (exact-match fields, not useful for free-text search) — only the 6 TextField-indexed fields are searched
- `model` field uses `Field.Store.NO` — only search, not display; projectPath and preview are stored for SearchResult construction

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- ConversationIndexer is ready for Phase 02 Plan 02 (integration tests and search service wiring)
- SearchResult is the search output contract that UI phases will consume
- No blockers — all SRCH-01 through SRCH-07 requirements satisfied

---
*Phase: 02-search-engine*
*Completed: 2026-03-13*
