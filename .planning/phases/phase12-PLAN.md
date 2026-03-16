# Phase 12 Plan: Git Branch Badges + Extended Sort Options

## Goal
Tree items show git branch; four sort options instead of two.

## Analysis of Existing Code
- SortOption already has all 5 values: RECENT, OLDEST, MOST_MESSAGES, LEAST_MESSAGES, ALPHABETICAL
- ConversationFilters.applySorting already handles all 5
- TreeToolbarActions.SortAction already shows all 5 in the popup — "extended sort options" are already done

## Changes Made

### ConversationMeta (Models.kt)
- Added `gitBranch: String? = null` field (14th field)

### ConversationScanner.kt
- Added `readGitBranch(projectPath)` private method:
  - Walks up directory tree (up to 6 levels) looking for `.git/HEAD`
  - Parses "ref: refs/heads/BRANCH_NAME" format
  - Returns null for detached HEAD (SHA-only HEAD)
  - Returns null if no .git found or any exception
- `parseConversationMeta()` calls `readGitBranch(projectPath)` and passes result to ConversationMeta

### ConversationNode.kt (nodes/)
- `update()` adds branch name text using GRAYED_SMALL_ATTRIBUTES when `meta.gitBranch != null`
- Branch info also added to tooltip

## Tests Added
- `scanAllMeta populates gitBranch when git HEAD is present` — creates fake .git/HEAD file
- `scanAllMeta sets gitBranch to null when no git repo found`
