# Feature Landscape

**Domain:** IntelliJ Platform plugin for browsing Claude Code conversation history (JSONL files)
**Researched:** 2026-03-12

---

## Research Basis

This analysis draws from:
- The existing VSCode extension being ported (primary source of truth)
- Ecosystem tools solving the same problem: claude-history (Rust CLI), claude-code-history-viewer (Electron),
  claude-JSONL-browser (web), claude-code-viewer (web), agsoft.claude-history-viewer (VSCode), doorsofperception.claude-code-history (VSCode)
- Reference AI coding plugins with chat history: JetBrains AI Assistant, ProxyAI, Continue.dev, Refact.ai, Sourcegraph Cody
- Community pain points from GitHub issues (anthropics/claude-code #394, #25130, #18435) and the DEV.to comparison article

The core problem is well-understood: Claude Code saves every conversation as JSONL at `~/.claude/projects/`, but
finding old sessions is painful — no built-in cross-project search, limited session naming, no in-IDE access.

---

## Table Stakes

Features users expect. Missing = product feels incomplete or users reach for a terminal tool instead.

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Sidebar tree grouped by project path | Every reference tool groups by project. JetBrains AI Assistant, ProxyAI, Continue.dev all use a tool window sidebar as the primary conversation entry point. | Med | Swing `SimpleTreeStructure` — native IntelliJ feel. Already in VSCode source. |
| Conversation list with title and date | The VSCode extension derives a title from `firstHumanMessage` and shows `lastModified`. Users need a scannable list — without a title they cannot distinguish sessions. | Low | Date format should use relative time (e.g., "3 days ago") for recent items, absolute for older. |
| Open / view a conversation | The only reason users open the plugin. Renders the full message thread including human turns, assistant turns, tool calls, and tool results. | High | JCEF + React webview. The React components already exist in VSCode source. |
| Markdown rendering in messages | Claude responses are heavily markdown. Without rendering, the conversation is unreadable. Confirmed must-have by every existing tool (claude-history, CCHV, agsoft viewer). | Med | Already implemented in existing React webview; syntax highlighting included. |
| Tool call / tool result display | Claude Code sessions are tool-heavy (bash, read_file, write_file, str_replace). Users need to see what tools ran. All existing tools address this; `claude-history` even offers truncated/full/hidden modes. | Med | Collapse tool results by default (keeps long sessions readable). Toggle to expand. |
| Full-text search across all conversations | Identified as the #1 missing feature in the built-in Claude Code CLI (Issue #394, DEV.to comparison). Every serious tool (claude-history fuzzy search, agsoft indexed search, CCHV global search) includes this. Users say: "I solved this exact problem last Tuesday — where did I find the answer?" | High | Apache Lucene 9.x in-memory index. Already designed in PLAYBOOK. Keyboard shortcut: `Ctrl+Shift+H`. |
| Resume conversation in terminal | The built-in `claude --resume <session-id>` is the canonical way to continue work. Every existing tool exposes this (claude-history, agsoft, CCHV right-click copy). Without it, the plugin is read-only and loses half its value. | Med | Uses IntelliJ `TerminalWidget` API. Inject `claude --resume <id>` into embedded terminal. |
| Sort conversations (date, message count) | Users need newest-first by default; power users want to sort by message count to find large sessions. | Low | Pure in-memory sort on `ConversationMeta` list. |
| Persistent state across IDE restarts | IntelliJ standard expectation. Last selected conversation, last search query, sort/filter preferences must survive restart. | Low | `PersistentStateComponent` / `@State` + `@Storage`. |
| Graceful JCEF unavailability | Android Studio and remote dev environments disable JCEF. Plugin must not crash — show fallback message. Proven risk: JCEF out-of-process mode (2025.1+) has known issues. | Low | Detect `JBCefApp.isSupported()` before creating browser. Fallback Swing panel with plain text. |
| Keyboard shortcut to open search | `Ctrl+Shift+H` is already established by the VSCode extension and matches user muscle memory across tools (doorsofperception uses the same binding). | Low | Register as `<action>` in plugin.xml. |

---

## Differentiators

Features that set this plugin apart from both terminal-based tools and generic AI chat history managers.
Not expected, but create significant perceived value.

| Feature | Value Proposition | Complexity | Notes |
|---------|-------------------|------------|-------|
| IDE-native tree (not another Electron app) | All existing desktop viewers (CCHV, yanicklandry, agsoft) are Electron apps or web UIs — they require switching out of the IDE. This plugin puts history exactly where the developer is working. JetBrains users strongly prefer native-feeling tool windows. | Med | Swing tree with native IDE theme integration. Speed search built in. |
| Project-path scoping to current open project | The tree can highlight/filter to the current open project automatically. A developer working in `/Users/me/projects/my-app` immediately sees that project's conversations at the top. No other tool does this (they show everything equally). | Low | Read `Project.basePath` from IntelliJ API. Auto-select matching tree node on tool window open. |
| Multi-profile support | Power users (agencies, contractors, personal/work accounts) use multiple `~/.claude/` equivalent directories. The VSCode extension supports this; no other history viewer does. `claude-code-profiles` tool exists as workaround, showing real demand. | Med | ProfileManager already designed in PLAYBOOK. Profiles stored in persistent state. |
| Export in Markdown / JSON / plain text | Requested in GitHub Issue #394 multiple times. Claude Code's built-in `/export` works in-session only; no tool provides export from a history browser. Gives developers a way to document decisions, write PRs, onboard teammates. | Low | Pure string transformation. Already in VSCode source — direct Kotlin port. |
| Worktree awareness | Claude Code is widely used with `git worktree` for parallel agents. Conversations reference worktree paths. Surface this: show the worktree branch name alongside conversation entries. `claude-history` (Rust) does this via `workmux` integration. | Med | Parse `git worktree list` output (WorktreeParser already in PLAYBOOK). Optional display in tree node labels. |
| Folder list panel (second JCEF panel) | The VSCode extension has a two-panel layout: a JCEF folder list panel to browse conversations within a specific folder, plus the main conversation viewer. This "folder browser" UX pattern is not present in any other history tool. | Med | Phase 6 in PLAYBOOK. Second JCEF webview; lower priority than core viewer. |
| Filter by date range | Power users want to find "what I worked on last week" or "before the release." JetBrains AI Assistant and ProxyAI both expose time-based filtering in their chat history. | Low | Filter operates on in-memory `ConversationMeta` list. Date picker dialog or preset ranges (Today, This Week, This Month). |
| Tool result visualization quality | The React webview already renders tool results as structured cards (file diffs, bash output, file operations). agsoft viewer also does this and calls it a differentiator. Most simpler tools (claude-history TUI, JSONL-browser) show raw text or truncated blobs. | Med | Inherited from existing React webview. Key: collapse long bash outputs by default. |
| Context menu with copy actions | Right-click on a conversation: Copy Session ID (for `claude --resume`), Copy file path, Open in file manager. These small affordances are consistently mentioned in tool changelogs (CCHV right-click, agsoft context menu) as highly requested. | Low | `PopupHandler` + `ActionGroup` — standard IntelliJ pattern. |

---

## Anti-Features

Features to explicitly NOT build. Each represents a scope trap that would derail delivery without adding core value.

| Anti-Feature | Why Avoid | What to Do Instead |
|--------------|-----------|-------------------|
| Real-time conversation sync / live streaming | This plugin reads files on disk, not a live connection. Live sync would require polling or file watchers with debounce logic, adding significant complexity and battery/IO cost. No existing history viewer does this. | Poll on tool window focus or provide a manual "Refresh" button. Out of scope per PROJECT.md. |
| Token cost analytics and dashboards | CCHV has this; it's a full analytics product. Adds significant UI complexity (charts, billing API integration, quota tracking). Separate concern from "find and resume past conversations." | Optionally surface message count and model in conversation metadata — that's enough signal. |
| Conversation editing / annotation | Modifying JSONL files would break Claude Code's own session resume capability. Dangerous and confusing. ProxyAI and Cody don't offer this for their history either. | Read-only viewer. Export to markdown if user wants to annotate. |
| Built-in Claude API integration (sending new messages) | This is a *history browser*, not an AI chat client. Continue.dev, ProxyAI, Cody all have chat clients — market is saturated. Adding chat would bloat plugin scope massively and conflict with Claude Code CLI's model. | Resume in terminal. Let Claude Code CLI handle conversation continuation. |
| Cross-IDE sync / cloud backup | Syncing JSONL files to a server introduces privacy concerns (conversations contain code and credentials) and a server to maintain. Community concern about data privacy is strong (doorsofperception explicitly advertises "zero data to any server"). | Local-only. Files stay in `~/.claude/projects/`. |
| Diff view / code change tracking | agsoft does this well. Adds need to track file modification events at the tool-call level, cross-reference with git history, and render diffs. Large surface area. | Surface the list of tool calls (file writes, edits) in the conversation viewer. Actual diffs are out of scope for v1. |
| Credential / PII scrubbing for export | Sanitizing secrets from exported conversations requires pattern matching on API keys, tokens, passwords. High false-positive/negative risk. Not done by any existing tool reliably. | Warn user in export dialog: "Review export for sensitive content before sharing." |
| Session sharing / publishing | Converts a local privacy-respecting tool into a network feature. Significant backend work. Zero user demand in existing issue trackers. | — |
| Custom theme engine | IntelliJ inherits IDE theme via JCEF/CSS variables and Swing LAF. Building custom theme controls duplicates the IDE. Already explicitly out of scope in PROJECT.md. | — |
| Mobile / Android Studio support | JCEF is unavailable on Android Studio; the tool window would degrade to a fallback. Android Studio users are not Claude Code's primary audience. | Show fallback message; explicitly target desktop IDEs only per PROJECT.md. |

---

## Feature Dependencies

```
[1] JSONL Scanner (Phase 1)
    → [2] In-Memory Lucene Index (Phase 2)
    → [3] HistoryService (Phase 3)
        → [4] Sidebar Tree UI (Phase 4)          ← users can browse
        → [5] Conversation Viewer (JCEF, Phase 5) ← users can read
            → [6] Folder List Panel (JCEF, Phase 6) ← enhanced browsing
        → [7] Terminal Resume (Phase 7)          ← users can continue work
        → [8] Commands/Menus/Export (Phase 8)    ← users can export/search

[2] → Search is only meaningful after index exists
[4] → Tree depends on HistoryService having loaded ConversationMeta list
[5] → Viewer depends on Scanner being able to parse full Conversation
[7] → Resume depends on having a session ID from the tree or viewer
[8] → Export depends on full Conversation parse (not just meta)

Multi-profile support: feeds into [1] (Scanner needs config dirs from ProfileManager)
Filter/sort: operates on in-memory list after [3] loads data — zero additional dependencies
```

---

## MVP Recommendation

The minimum viable plugin that delivers the core value proposition ("find, view, and resume past conversations
without leaving the IDE") requires exactly these features, in this order:

**Must-have for v1.0:**
1. JSONL Scanner + ConversationMeta model
2. In-memory Lucene index with full-text search
3. HistoryService + persistent state
4. Sidebar tree (project-grouped, date-sorted)
5. Conversation viewer (JCEF + React, tool calls collapsed by default)
6. Terminal resume action
7. Keyboard shortcut `Ctrl+Shift+H` + context menu (Copy Session ID, Resume)

**Include in v1.0 (low complexity, high value):**
- Export to Markdown / JSON / plain text
- Filter by date range (simple preset ranges: today, week, month)
- Multi-profile support (already designed, avoids post-release complexity)
- Graceful JCEF fallback

**Defer to v1.1:**
- Folder list panel (Phase 6) — secondary browsing UX, complex JCEF setup, low demand from users who don't know the VSCode extension
- Worktree branch display — nice-to-have, requires `git worktree list` subprocess
- Project-path auto-scoping to current open project — polish feature, easy to add post-launch

**Never build (anti-features above):**
- Live sync, analytics dashboards, conversation editing, built-in AI chat, cloud backup, diff tracking

---

## Competitive Summary

| Tool | Browsing | Full-Text Search | Resume | Export | IDE Native | Multi-Profile |
|------|----------|-----------------|--------|--------|------------|---------------|
| Claude Code CLI (built-in) | Scrolling list | None | Yes | In-session only | No | No |
| claude-history (Rust TUI) | Project list | Fuzzy | Yes | No | No | No |
| CCHV (Electron) | Project tree | Global | Copy ID only | Screenshot | No | No |
| agsoft VSCode ext. | Sidebar | Indexed + direct | Yes (terminal) | Markdown | VSCode only | No |
| doorsofperception VSCode ext. | Sidebar list | Keyword filter | No | No | VSCode only | No |
| **Claude History (this plugin)** | **Native tree** | **Lucene full-text** | **Yes (terminal)** | **MD/JSON/text** | **JetBrains** | **Yes** |

This plugin is the only solution offering all six capabilities together, and the only one native to JetBrains IDEs.

---

## Sources

- VSCode extension source: `/Users/ronen/Desktop/dev/personal/vscode-claude-code-manager/src/` (primary)
- PLAYBOOK.md: project feature list and architecture decisions
- PROJECT.md: requirements and constraints
- [DEV.to: I Tested 4 Tools for Browsing Claude Code Session History](https://dev.to/gonewx/i-tested-4-tools-for-browsing-claude-code-session-history-17ie) — MEDIUM confidence (WebSearch verified)
- [agsoft claude-history-viewer VSCode Marketplace](https://marketplace.visualstudio.com/items?itemName=agsoft.claude-history-viewer) — HIGH confidence (official marketplace)
- [doorsofperception VSCode Marketplace](https://marketplace.visualstudio.com/items?itemName=doorsofperception.claude-code-history) — HIGH confidence (official marketplace)
- [claude-history GitHub (Rust CLI)](https://github.com/raine/claude-history) — HIGH confidence (GitHub)
- [jhlee0409/claude-code-history-viewer](https://github.com/jhlee0409/claude-code-history-viewer) — HIGH confidence (GitHub)
- [anthropics/claude-code Issue #394](https://github.com/anthropics/claude-code/issues/394) — HIGH confidence (official issue tracker)
- [JetBrains AI Assistant Chat docs](https://www.jetbrains.com/help/ai-assistant/ai-chat.html) — HIGH confidence (official)
- [ProxyAI GitHub](https://github.com/carlrobertoh/ProxyAI) — HIGH confidence (GitHub)
- [Continue.dev DeepWiki IntelliJ page](https://deepwiki.com/continuedev/continue/7-intellij-plugin) — MEDIUM confidence (secondary source)
- [kent gigger: Claude Code conversation history](https://kentgigger.com/posts/claude-code-conversation-history) — MEDIUM confidence (blog, corroborates other sources)
