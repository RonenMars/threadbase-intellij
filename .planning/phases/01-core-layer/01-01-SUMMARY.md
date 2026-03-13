---
phase: 01-core-layer
plan: 01
subsystem: core
tags: [kotlin, serialization, data-classes, domain-model, kotlinx-serialization]

# Dependency graph
requires:
  - phase: 00-scaffolding
    provides: Gradle build with kotlinx-serialization-json 1.7.3 on classpath
provides:
  - ConversationMeta data class (12 fields matching VSCode types.ts)
  - Conversation data class with messages list
  - ConversationMessage, MessageRole enum (user/assistant)
  - ContentBlock sealed class (Text, ToolUse, ToolResult) with JSONL type discriminators
  - ToolUseBlock, MessageMetadata data classes
  - Profile, ProfilesConfig data classes
  - ExportFormat, SortOption, DateRangeOption enums
  - All types @Serializable for kotlinx-serialization round-trips
affects:
  - 01-02 (scanner — imports ConversationMeta, Conversation, ConversationMessage, ContentBlock)
  - 01-03 (profiles — imports Profile, ProfilesConfig)
  - 02 (search engine — imports ConversationMeta for indexing)
  - 04 (tree UI — imports ConversationMeta for display)

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "ContentBlock sealed class uses @SerialName on each subclass for JSONL type discriminator"
    - "MessageRole enum uses lowercase @SerialName values to match JSONL 'user'/'assistant' strings"
    - "MessageMetadata all-nullable with default null — absent fields omit cleanly"

key-files:
  created:
    - src/main/kotlin/com/claudehistory/core/model/Models.kt
    - src/test/kotlin/com/claudehistory/core/ModelTest.kt
  modified: []

key-decisions:
  - "ContentBlock sealed class uses kotlinx-serialization polymorphism with type field discriminator matching JSONL type values"
  - "MessageRole enum values are lowercase (user/assistant) with @SerialName to match JSONL format — not UserRole.USER"
  - "ProfilesConfig wrapper class added per plan spec to support deserializing profiles.json array"

patterns-established:
  - "All core model types live in package com.claudehistory.core.model — zero IntelliJ imports"
  - "TDD: tests written first (RED), Models.kt implemented (GREEN), all 5 tests pass"

requirements-completed: [DATA-02, DATA-03]

# Metrics
duration: 2min
completed: 2026-03-13
---

# Phase 1 Plan 1: Domain Data Classes Summary

**Pure-Kotlin @Serializable domain model with ConversationMeta (12 fields), ContentBlock sealed class with JSONL type discriminators, and 5 passing serialization round-trip tests**

## Performance

- **Duration:** 2 min
- **Started:** 2026-03-13T06:26:49Z
- **Completed:** 2026-03-13T06:28:19Z
- **Tasks:** 2 (TDD: RED + GREEN each committed)
- **Files modified:** 2

## Accomplishments
- All domain types compiled with @Serializable — ConversationMeta, Conversation, ConversationMessage, ContentBlock, Profile, and enums
- ContentBlock sealed class with @SerialName("text"), @SerialName("tool_use"), @SerialName("tool_result") matching JSONL format
- MessageRole enum serializes to lowercase "user"/"assistant" strings as required by JSONL
- 5 JUnit 5 serialization round-trip tests all pass

## Task Commits

Each task was committed atomically (TDD pattern — RED then GREEN):

1. **Task 1 RED: Failing ModelTest** - `38b47ac` (test)
2. **Task 1+2 GREEN: Models.kt implementation** - `661150e` (feat)

**Plan metadata:** _(to be added by final commit)_

_Note: TDD tasks have RED (test) commit then GREEN (feat) commit._

## Files Created/Modified
- `src/main/kotlin/com/claudehistory/core/model/Models.kt` - All domain data classes and enums (131 lines)
- `src/test/kotlin/com/claudehistory/core/ModelTest.kt` - 5 serialization round-trip tests (132 lines)

## Decisions Made
- ContentBlock sealed class uses kotlinx-serialization polymorphism via @SerialName on each subclass — this matches JSONL "type" field values ("text", "tool_use", "tool_result") exactly
- MessageRole enum values are lowercase (user, assistant) with @SerialName — matches JSONL format, avoids case mismatch bugs
- ProfilesConfig wrapper added to support deserializing profiles.json top-level object

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Models.kt is the foundation; Plans 02 and 03 can now import types via `import com.claudehistory.core.model.*`
- Scanner (01-02) can import ConversationMeta, Conversation, ConversationMessage, ContentBlock, MessageRole
- Profiles (01-03) can import Profile, ProfilesConfig
- All types are @Serializable — scanner can use Json { ignoreUnknownKeys = true } when parsing JSONL

## Self-Check: PASSED

- src/main/kotlin/com/claudehistory/core/model/Models.kt: FOUND
- src/test/kotlin/com/claudehistory/core/ModelTest.kt: FOUND
- Commit 38b47ac: VERIFIED
- Commit 661150e: VERIFIED

---
*Phase: 01-core-layer*
*Completed: 2026-03-13*
