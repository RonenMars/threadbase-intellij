# Phase 13 Plan: Task Tool Cards in JCEF Viewer

## Goal
Task/TodoWrite tool calls render with a dedicated card instead of plain text.

## Changes Made

### types.ts
- Added `ToolUseBlock` interface: `{ id, name, input: Record<string, unknown> }`
- Added `toolUseBlocks: ToolUseBlock[] | null` to `MessageMetadata`

### TaskToolCard.tsx (new component)
- `TodoWrite`: renders summary (N/M completed) + todo rows with status icons, strikethrough for done items, priority badges
- `TodoRead`: renders todo rows for read-only view
- `Task`: detects operation from input fields (create/update/complete) and renders appropriate badge + content
  - create: green "+" badge, title, description
  - update: blue "↻" badge, title, new status
  - complete: green "✓" badge, title
  - fallback: raw JSON display
- Collapsible via toggle button
- Styling matches existing tool-call-card patterns using CSS vars

### MessageCard.tsx
- Import TaskToolCard and TASK_TOOL_NAMES set (['Task', 'TodoWrite', 'TodoRead'])
- Filter `metadata.toolUseBlocks` for task tool names
- Render `TaskToolCard` per block above the message content

### index.css
- Added all TaskToolCard styles using CSS vars (--tool-bg, --tool-border, --text-secondary, etc.)
- Works in both light and dark IDE themes
- Status-specific colors: green for completed, blue for in-progress
