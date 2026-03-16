# Phase 9 Plan: Testing

## Goal
Fix pre-existing ProfileManagerTest failures, add edge-case tests.

## Root Cause of ProfileManagerTest Failures
`loadProfiles()` checks `~/.config/threadbase/profiles.json` first via `SHARED_PROFILES_FILE`.
When that file exists on the developer's machine (e.g. ronen's machine), all tests that expect
the DEFAULT_PROFILE to be returned when no profiles exist in tempDir will fail.

## Fix Applied
Added `sharedProfilesFile: Path = SHARED_PROFILES_FILE` parameter to `loadProfiles()`.
Tests pass a non-existent path via `noSharedProfiles(tempDir)` to isolate from real profiles.
Production callers unchanged (default parameter preserves backward compat).

## New Tests Added

### ConversationScannerTest
- Unicode content (Japanese, French, Arabic) handled correctly
- Message >10k chars: preview capped at 200, contentSnippet capped at 5000
- Corrupted line mid-file: valid lines still parsed correctly

### ConversationFiltersTest
- LEAST_MESSAGES sort: lowest count first
- dateRange ALL includes all items
- Empty list → empty result

## Test Results
- All 101 tests pass (was 91 before phases 8-9, 4 pre-existing failures fixed)
