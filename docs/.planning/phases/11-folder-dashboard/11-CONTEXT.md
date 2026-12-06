# Phase 11: Folder Dashboard

Tracked in [#13](https://github.com/RonenMars/threadbase-intellij/issues/13).

## Goal

Provide a rich, tab-based folder view that adds genuine value over the sidebar tree —
not just a flat list of conversations, but a folder-level dashboard with metadata,
scoped filtering, and bulk actions.

## Why

The sidebar tree already shows conversations grouped by folder.
A tab that just repeats that list is redundant.
This phase ships only when the tab offers capabilities the tree cannot.

## Must-have capabilities (before shipping)

- **Folder stats header** — total conversations, total messages, most-used model,
  date range of activity, active session count
- **Rich conversation rows** — model badge, token counts (input/output), git branch,
  last message sender, message count — all visible without opening the conversation
- **Scoped sort + filter** — sort by message count / recency / tokens; filter by model,
  date range, active session — independent of the global tree filter
- **Scoped search** — free-text search over conversation previews within this folder only
- **Bulk actions** — select multiple rows → export, copy session IDs

## Out of scope for this phase

- Side-by-side conversation comparison (future)
- Folder rename / move (outside plugin scope)

## Entry point (when ready)

Re-add "Browse Folder" to `ConversationTreePanel.ConversationTreeActionGroup`
and re-register `FolderListEditorProvider` in `plugin.xml`.
The JCEF infrastructure from Phase 5 is already in place.
