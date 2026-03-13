---
phase: 01-core-layer
plan: 02
subsystem: scanner
tags: [kotlin, jsonl, lru-cache, coroutines, kotlinx-serialization, streaming-parse]

# Dependency graph
requires:
  - phase: 01-01
    provides: ConversationMeta, Conversation, ConversationMessage, MessageMetadata, MessageRole, ToolUseBlock domain types
provides:
  - ConversationScanner.kt — JSONL streaming parser with LRU caches, malformed-line tolerance
  - ConversationScannerTest.kt — 11 unit tests using TempDir fixtures
  - sample-conversation.jsonl — realistic Claude Code JSONL fixture (5 lines including malformed)
affects: [02-search-layer, 03-ui-tree, 05-webview, 07-terminal]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - LRU cache via LinkedHashMap(capacity, 0.75f, true) with removeEldestEntry override
    - Streaming JSONL parse via BufferedReader.lineSequence() with per-line try/catch
    - withContext(Dispatchers.IO) for all file I/O in suspend functions
    - kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = true } for lenient JSONL parsing
    - System tag stripping via single Regex alternation on all known tag names

key-files:
  created:
    - src/main/kotlin/com/claudehistory/core/scanner/ConversationScanner.kt
    - src/test/kotlin/com/claudehistory/core/ConversationScannerTest.kt
  modified:
    - src/test/testData/sample-conversation.jsonl

key-decisions:
  - "LRU cache via java.util.LinkedHashMap with removeEldestEntry — avoids any IntelliJ utility classes"
  - "decodeProjectName is internal/public to enable direct testing without reflection"
  - "scanAllMeta clears both caches at the start of each scan to avoid stale data"
  - "loadConversation returns null for unknown id (not in metaCache) without touching disk"

patterns-established:
  - "All scanner file I/O wrapped in withContext(Dispatchers.IO)"
  - "Per-line JSON parse wrapped in try/catch — malformed lines silently skipped"
  - "Empty files (fileSize == 0) skipped before opening"
  - "Dot-files, memory, subagents, tool-results directories skipped during traversal"

requirements-completed: [DATA-01, DATA-02, DATA-03, DATA-04, DATA-05]

# Metrics
duration: 3min
completed: 2026-03-13
---

# Phase 1 Plan 2: ConversationScanner Summary

**JSONL streaming scanner with LRU meta/conversation caches, malformed-line tolerance, and 11 unit tests covering all skip/decode/cache behaviors**

## Performance

- **Duration:** 3 min
- **Started:** 2026-03-13T06:31:12Z
- **Completed:** 2026-03-13T06:34:42Z
- **Tasks:** 3
- **Files modified:** 3

## Accomplishments

- Replaced placeholder sample-conversation.jsonl with realistic Claude Code format (type:user/assistant, message.content as array, tool_use, tool_result, malformed line)
- Implemented ConversationScanner.kt with streaming JSONL parse, LRU meta cache (100 entries) and conversation cache (5 entries), zero com.intellij imports
- 11 ConversationScannerTest tests pass: valid parse, empty skip, all-malformed skip, partial malformed, nonexistent dir, loadConversation null/found, LRU eviction, dot-file skip, memory dir skip, decodeProjectName

## Task Commits

Each task was committed atomically:

1. **Task 1: Replace sample-conversation.jsonl with realistic fixture** - `e628330` (chore)
2. **Task 2: Implement ConversationScanner.kt** - `9866280` (feat)
3. **Task 3: Write ConversationScannerTest.kt** - `7abd7b7` (test)

## Files Created/Modified

- `src/test/testData/sample-conversation.jsonl` - Realistic Claude Code JSONL (5 lines: user text, assistant tool_use, malformed, user tool_result, assistant final)
- `src/main/kotlin/com/claudehistory/core/scanner/ConversationScanner.kt` - JSONL scanner with scanAllMeta(), loadConversation(), LRU caches, streaming parse
- `src/test/kotlin/com/claudehistory/core/ConversationScannerTest.kt` - 11 unit tests using @TempDir fixtures

## Decisions Made

- LRU cache implemented via java.util.LinkedHashMap with removeEldestEntry — avoids IntelliJ utility classes per ADR-001 constraint
- `decodeProjectName` made public (not private) to allow direct unit testing without reflection
- Both caches cleared at scanAllMeta() start — ensures consistent results across multiple scans

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- ConversationScanner is fully operational and tested; ready for Phase 1 Plan 3 (ProfileManager, ExportFormatter, ConversationFilters)
- loadConversation() returns full Conversation with messages ready for Lucene indexing in Phase 2
- No blockers.

---
*Phase: 01-core-layer*
*Completed: 2026-03-13*
