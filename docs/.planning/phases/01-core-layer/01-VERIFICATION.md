---
phase: 01-core-layer
verified: 2026-03-13T07:00:00Z
status: passed
score: 10/10 must-haves verified
re_verification: false
---

# Phase 1: Core Layer Verification Report

**Phase Goal:** All pure-Kotlin domain types, the JSONL scanner, profile manager, export formatters, and conversation filters — with zero `com.intellij` imports, enforced by CI
**Verified:** 2026-03-13T07:00:00Z
**Status:** passed
**Re-verification:** No — initial verification

---

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | ConversationMeta can be constructed with all required fields (id, projectPath, firstHumanMessage, lastModified, messageCount, model, sessionId, account) | VERIFIED | `Models.kt` defines all 12 fields including all listed; `ModelTest` round-trip test passes |
| 2 | Conversation holds a ConversationMeta plus a List<ConversationMessage> | VERIFIED | `Models.kt` lines 94–106: `Conversation` data class with `messages: List<ConversationMessage>` |
| 3 | ContentBlock is a sealed class with text, tool_use, and tool_result variants | VERIFIED | `Models.kt` lines 35–56: sealed class with `@SerialName("text")`, `@SerialName("tool_use")`, `@SerialName("tool_result")`; test confirms discriminator output |
| 4 | Profile data class compiles with id, label, emoji, configDir, enabled fields | VERIFIED | `Models.kt` lines 110–116; `ProfileManagerTest` round-trips Profile with all fields |
| 5 | All types are annotated with @Serializable | VERIFIED | `Models.kt`: every data class and sealed class carries `@Serializable`; `ModelTest` serialization round-trips all pass |
| 6 | scanAllMeta reads JSONL files from configDirs and returns ConversationMeta list; handles malformed lines, empty files, directory skipping, and LRU caching | VERIFIED | `ConversationScanner.kt` implements all behaviors; 11/11 `ConversationScannerTest` tests pass |
| 7 | ProfileManager loads profiles.json with default fallback; getConfigDirs returns enabled-only pairs | VERIFIED | `ProfileManager.kt` object; 7/7 `ProfileManagerTest` tests pass |
| 8 | ExportFormatter produces Markdown/JSON/text with correct headers and filename | VERIFIED | `ExportFormatter.kt`; 10/10 `ExportFormatterTest` tests pass (including defaultFilename and role labels) |
| 9 | ConversationFilters.applyFilters filters by date range and applySorting covers all 5 SortOption values | VERIFIED | `ConversationFilters.kt`; 10/10 `ConversationFiltersTest` tests pass |
| 10 | Zero `com.intellij` imports in core layer, enforced by CI | VERIFIED | `grep -r "import com.intellij" src/main/kotlin/com/claudehistory/core/` returns no results; `build.yml` contains DATA-07 grep step that exits 1 on violation |

**Score:** 10/10 truths verified

---

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `src/main/kotlin/com/claudehistory/core/model/Models.kt` | All domain data classes and enums | VERIFIED | 132 lines; 12 types defined, all @Serializable |
| `src/test/kotlin/com/claudehistory/core/ModelTest.kt` | Serialization round-trip tests | VERIFIED | 5 tests, 0 failures |
| `src/main/kotlin/com/claudehistory/core/scanner/ConversationScanner.kt` | JSONL scanner with LRU caches | VERIFIED | 463 lines; full streaming implementation, no com.intellij imports |
| `src/test/kotlin/com/claudehistory/core/ConversationScannerTest.kt` | Scanner unit tests | VERIFIED | 11 tests, 0 failures |
| `src/test/testData/sample-conversation.jsonl` | Realistic Claude Code JSONL fixture | VERIFIED | 5 lines: user text, assistant tool_use, malformed line, user tool_result, assistant final |
| `src/main/kotlin/com/claudehistory/core/profiles/ProfileManager.kt` | Profile config loading/saving | VERIFIED | 88 lines; DEFAULT_PROFILE, load/ensure/save/getConfigDirs |
| `src/main/kotlin/com/claudehistory/core/export/ExportFormatter.kt` | Markdown/JSON/text export | VERIFIED | 144 lines; ExportContent data class, all 3 formats implemented |
| `src/main/kotlin/com/claudehistory/core/filters/ConversationFilters.kt` | Filter + sort logic | VERIFIED | 66 lines; FilterOptions, applyFilters, applySorting, getDateRangeCutoff |
| `src/test/kotlin/com/claudehistory/core/ProfileManagerTest.kt` | ProfileManager unit tests | VERIFIED | 7 tests, 0 failures |
| `src/test/kotlin/com/claudehistory/core/ExportFormatterTest.kt` | ExportFormatter unit tests | VERIFIED | 10 tests, 0 failures |
| `src/test/kotlin/com/claudehistory/core/ConversationFiltersTest.kt` | ConversationFilters unit tests | VERIFIED | 10 tests, 0 failures |
| `.github/workflows/build.yml` | CI step enforcing DATA-07 | VERIFIED | Step "Verify zero com.intellij imports in core layer (DATA-07)" present after "Run tests" step |

---

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `Models.kt` | `kotlinx-serialization-json 1.7.3` | `@Serializable` annotation | WIRED | Every model type carries `@Serializable`; serialization tests prove the annotation is processed |
| `Models.kt` | scanner, profiles, export, filters | `import com.claudehistory.core.model.*` | WIRED | `ConversationScanner.kt` lines 3–8 import 6 model types; `ProfileManager.kt` imports Profile/ProfilesConfig; `ExportFormatter.kt` imports Conversation/ConversationMessage/ExportFormat/MessageRole; `ConversationFilters.kt` imports ConversationMeta/DateRangeOption/SortOption |
| `ConversationScanner` | `Models.kt` | `import com.claudehistory.core.model.*` | WIRED | Scanner imports and constructs `ConversationMeta` and `Conversation` directly |
| `ConversationScanner.scanAllMeta` | `Files.list / Path` | `withContext(Dispatchers.IO)` | WIRED | Line 77: `withContext(Dispatchers.IO)` wraps all file I/O; `Dispatchers.IO` import present |
| `ConversationScanner` JSONL parsing | `kotlinx.serialization.json.Json` | `Json.parseToJsonElement` per line | WIRED | Line 168: `json.parseToJsonElement(line).jsonObject` in per-line try/catch |
| `ProfileManager` | `kotlinx.serialization.json.Json` | `decodeFromString<ProfilesConfig>` | WIRED | Line 33: `json.decodeFromString<ProfilesConfig>(text)` |
| `ExportFormatter` | `Conversation.messages` | iterates `conversation.messages` | WIRED | Lines 92 and 128: `for (message in conversation.messages)` in both formatAsMarkdown and formatAsText |
| `build.yml` DATA-07 step | `src/main/kotlin/com/claudehistory/core/` | `grep -r "import com.intellij"` | WIRED | Lines 34–39 of `build.yml`: step present, exits 1 on match |

---

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|------------|-------------|--------|----------|
| DATA-01 | 01-02 | Scanner reads JSONL from `~/.claude/projects/` directories | SATISFIED | `scanAllMeta(configDirs)` traverses project subdirs, reads `.jsonl` files; `ConversationScannerTest` test 1 confirms a real JSONL file is read and parsed |
| DATA-02 | 01-01, 01-02 | Scanner extracts ConversationMeta with all 8 listed fields | SATISFIED | `ConversationMeta` in `Models.kt` has all 12 fields (superset); `parseConversationMeta` populates all from JSONL; test asserts `sessionId`, `projectPath`, `messageCount`, `preview`, `account` |
| DATA-03 | 01-01, 01-02 | Scanner parses full Conversation with ConversationMessage and ContentBlock variants | SATISFIED | `parseConversation` builds `Conversation` with `List<ConversationMessage>`; `ContentBlock` sealed class defined; `loadConversation` test asserts 4 messages with correct types and content |
| DATA-04 | 01-02 | Scanner handles malformed JSONL gracefully | SATISFIED | Per-line `try { json.parseToJsonElement(line) } catch { return@forEach }` in both `parseConversationMeta` and `parseConversation`; 3 scanner tests verify malformed-line behavior |
| DATA-05 | 01-02 | LRU cache: 100 entries meta, 5 entries conversation | SATISFIED | `metaCache = lruMap(100)`, `conversationCache = lruMap(5)` using `LinkedHashMap` with `removeEldestEntry`; eviction test confirms 6th load evicts oldest without crash |
| DATA-06 | 01-03 | ProfileManager loads profiles.json, creates defaults if missing | SATISFIED | `ProfileManager.loadProfiles` returns `DEFAULT_PROFILE` for missing/malformed/empty; `ensureProfilesExist` writes defaults; 5 `ProfileManagerTest` tests cover all cases |
| DATA-07 | 01-03 | Core layer has zero `com.intellij` imports, enforced by CI | SATISFIED | `grep -r "import com.intellij" src/main/kotlin/com/claudehistory/core/` returns nothing; `build.yml` DATA-07 step present and will fail CI on any violation |

**All 7 required DATA requirements: SATISFIED**

No orphaned requirements found. REQUIREMENTS.md maps DATA-01 through DATA-07 to Phase 1, and all 7 are claimed across plans 01-02 (DATA-01..05) and 01-03 (DATA-06..07), plus DATA-02/03 also in plan 01-01.

---

### Anti-Patterns Found

No blockers or stubs detected.

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| — | — | No TODOs, placeholders, or empty implementations found in any core file | — | — |

Checked: `Models.kt`, `ConversationScanner.kt`, `ProfileManager.kt`, `ExportFormatter.kt`, `ConversationFilters.kt` and all 5 test files. No `return null` stubs, no `console.log`-only handlers, no `TODO` / `FIXME` / `HACK` comments, no placeholder returns.

---

### Human Verification Required

None. All truths are verifiable from static analysis + test execution results.

---

### Test Summary

| Test Class | Tests | Failures | Errors |
|-----------|-------|----------|--------|
| `ModelTest` | 5 | 0 | 0 |
| `ConversationScannerTest` | 11 | 0 | 0 |
| `ProfileManagerTest` | 7 | 0 | 0 |
| `ExportFormatterTest` | 10 | 0 | 0 |
| `ConversationFiltersTest` | 10 | 0 | 0 |
| **Total (core)** | **43** | **0** | **0** |

`./gradlew test` exits with BUILD SUCCESSFUL (confirmed with `--rerun-tasks`).

---

### Gaps Summary

No gaps. All phase goal components are implemented, substantive, wired, and tested.

---

_Verified: 2026-03-13T07:00:00Z_
_Verifier: Claude (gsd-verifier)_
