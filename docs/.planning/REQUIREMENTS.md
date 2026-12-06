# Requirements: Claude History — IntelliJ Plugin

**Defined:** 2026-03-12
**Core Value:** Developers using Claude Code in JetBrains IDEs can instantly find, view, and resume any past conversation without leaving their IDE.

## v1 Requirements

### Infrastructure

- [x] **INFR-01**: Plugin builds with `./gradlew build` using IntelliJ Platform Gradle Plugin 2.12+, Kotlin 2.1.x, JVM 21
- [x] **INFR-02**: Plugin loads in WebStorm 2025.3+ via `./gradlew runIde` with tool window visible
- [x] **INFR-03**: Plugin loads in IntelliJ IDEA 2025.3+ (cross-IDE compatibility via `com.intellij.modules.platform`)
- [x] **INFR-04**: CI pipeline builds, tests, and verifies plugin on push/PR
- [x] **INFR-05**: At least 1 unit test and 1 integration test pass via `./gradlew test`

### Data Layer

- [x] **DATA-01**: Scanner reads JSONL conversation files from `~/.claude/projects/` directories
- [x] **DATA-02**: Scanner extracts ConversationMeta (id, projectPath, firstHumanMessage, lastModified, messageCount, model, sessionId, account) from JSONL files
- [x] **DATA-03**: Scanner parses full Conversation with all Message objects and ContentBlock variants (text, tool_use, tool_result)
- [x] **DATA-04**: Scanner handles malformed JSONL gracefully (skip bad files, don't crash)
- [x] **DATA-05**: Scanner uses LRU cache for metadata (100 entries) and full conversations (5 entries)
- [x] **DATA-06**: Multi-profile support: ProfileManager loads config dirs from profiles.json, creates defaults if missing
- [x] **DATA-07**: Core layer has zero `com.intellij` imports (enforced by CI check)

### Search

- [x] **SRCH-01**: Lucene 9.x in-memory index (ByteBuffersDirectory) indexes all ConversationMeta fields
- [x] **SRCH-02**: Multi-field search across firstMessage, projectPath, model, sessionId
- [x] **SRCH-03**: Prefix matching works (typing "claud" matches "claude")
- [x] **SRCH-04**: Empty query returns empty list (not all documents)
- [x] **SRCH-05**: Index is thread-safe for concurrent reads during writes
- [x] **SRCH-06**: Lucene IndexWriter construction uses context classloader switch to avoid ServiceLoader failure
- [x] **SRCH-07**: Index and all Lucene resources are properly disposed on project close

### Services

- [x] **SVCL-01**: HistoryService is a project-level service that orchestrates scanner, indexer, and profile manager
- [x] **SVCL-02**: HistoryService injects CoroutineScope via constructor (no GlobalScope, no project.coroutineScope)
- [x] **SVCL-03**: HistorySettings persists sort, date range, last search query, and default profile across IDE restarts
- [x] **SVCL-04**: StartupActivity only pre-warms ProfileManager (no JSONL scanning at startup)
- [x] **SVCL-05**: Full JSONL indexing deferred to first tool window open
- [x] **SVCL-06**: Plugin startup adds <50ms to IDE launch time

### Tree UI

- [x] **TREE-01**: Sidebar tool window ("Claude History") appears in IDE with custom icon
- [x] **TREE-02**: Conversations displayed in tree grouped by project path segments
- [x] **TREE-03**: Single-child path chains collapse (e.g., Users/ronen/project → one node)
- [x] **TREE-04**: Conversation nodes show title (first 60 chars of first human message) and relative date
- [x] **TREE-05**: Folder nodes show conversation count
- [x] **TREE-06**: Double-click on conversation node opens conversation viewer
- [x] **TREE-07**: Speed search (typing in focused tree jumps to matching node)
- [x] **TREE-08**: Right-click context menu with relevant actions per node type
- [x] **TREE-09**: Toolbar with search, refresh, and filter controls
- [x] **TREE-10**: Empty state shows helpful message when no conversations found
- [x] **TREE-11**: Refresh button re-scans and updates tree
- [x] **TREE-12**: Sort by last modified date (default) or message count
- [x] **TREE-13**: Filter by date range (preset ranges: today, this week, this month)
- [x] **TREE-14**: Tree renders 500+ conversations without visible lag

### Conversation Viewer

- [x] **VIEW-01**: Conversation opens in JCEF webview panel (editor tab or tool window)
- [x] **VIEW-02**: React webview renders full conversation with human/assistant turns
- [x] **VIEW-03**: Markdown content rendered with syntax highlighting
- [x] **VIEW-04**: Tool calls (bash, read_file, write_file, str_replace) displayed as structured cards
- [x] **VIEW-05**: Tool results collapsed by default with expand toggle
- [x] **VIEW-06**: Bridge adapter: `window.pluginBridge` replaces `acquireVsCodeApi()` for IntelliJ
- [x] **VIEW-07**: Copy message content to clipboard works via bridge
- [x] **VIEW-08**: Export from viewer triggers file save dialog
- [x] **VIEW-09**: "Open External" links open in system browser
- [x] **VIEW-10**: "Resume" action from viewer creates terminal session
- [x] **VIEW-11**: Webview respects IDE dark/light theme
- [x] **VIEW-12**: JCEF browser disposed properly when panel closes (no leaked processes)
- [x] **VIEW-13**: Graceful fallback panel shown when JCEF is unavailable with export option

### Terminal

- [x] **TERM-01**: "Resume in Terminal" action creates new terminal tab with descriptive name
- [x] **TERM-02**: Terminal sends correct `claude --resume <session-id>` command
- [x] **TERM-03**: Terminal opens in correct project working directory
- [x] **TERM-04**: ~~Account flag included when available (`--account <account>`)~~ — removed: `--account` is not a valid claude CLI option (confirmed via smoke test)
- [x] **TERM-05**: Active sessions tracked across the plugin

### Actions & Keybindings

- [ ] **ACTN-01**: `Ctrl+Shift+H` opens search from anywhere in IDE
- [ ] **ACTN-02**: Context menu: Open Conversation (on conversation nodes)
- [ ] **ACTN-03**: Context menu: Browse Folder (on folder nodes)
- [ ] **ACTN-04**: Context menu: Resume in Terminal (on conversation nodes)
- [ ] **ACTN-05**: Context menu: Export (Markdown/JSON/text) with file save dialog
- [ ] **ACTN-06**: Context menu: Copy Session ID
- [ ] **ACTN-07**: All actions enable/disable based on selected node type
- [ ] **ACTN-08**: All AnAction.getActionUpdateThread() returns BGT

### Export

- [ ] **EXPT-01**: Export conversation to Markdown format
- [ ] **EXPT-02**: Export conversation to JSON format
- [ ] **EXPT-03**: Export conversation to plain text format
- [ ] **EXPT-04**: Export includes all messages with role labels
- [ ] **EXPT-05**: Suggested filename includes conversation title or session ID

### Quality

- [ ] **QUAL-01**: Core layer unit test coverage ≥90% (Kover)
- [ ] **QUAL-02**: Integration tests pass using BasePlatformTestCase
- [ ] **QUAL-03**: Edge cases handled: malformed JSONL, empty files, Unicode content, very long messages
- [ ] **QUAL-04**: Plugin passes `./gradlew verifyPlugin` with no deprecated API warnings
- [ ] **QUAL-05**: Plugin ZIP is signed with valid certificate

## v2 Requirements

### Folder List Panel

Tracked in [#13](https://github.com/RonenMars/threadbase-intellij/issues/13).

- **FLDR-01**: Second JCEF panel for browsing conversations within a specific folder
- **FLDR-02**: Folder list supports sort and date range filtering
- **FLDR-03**: Active terminal sessions highlighted in folder list

### Enhanced Browsing

- **EBRS-01**: Worktree branch name displayed alongside conversation entries
- **EBRS-02**: Auto-scope tree to current open project on tool window open. Tracked in [#14](https://github.com/RonenMars/threadbase-intellij/issues/14).
- **EBRS-03**: Full-text search within a single conversation (highlight matches). Tracked in [#15](https://github.com/RonenMars/threadbase-intellij/issues/15).

## Out of Scope

| Feature | Reason |
|---------|--------|
| Real-time conversation sync | Read-only file browser; polling/file watchers add complexity and battery cost |
| Token cost analytics | Separate analytics product; out of scope for history browser |
| Conversation editing/annotation | Modifying JSONL breaks Claude Code's session resume capability |
| Built-in AI chat | History browser, not chat client; market saturated (Continue.dev, ProxyAI, Cody) |
| Cloud backup/sync | Privacy risk (conversations contain code); users expect local-only |
| Diff view/code change tracking | Requires git history cross-reference; large surface area |
| Credential/PII scrubbing | High false-positive risk; warn in export dialog instead |
| Session sharing/publishing | Converts local tool into network feature; zero user demand |
| Custom theme engine | IDE theme inherited via JCEF/Swing; no need to duplicate |
| Android Studio support | JCEF unavailable; show fallback message only |
| Lucene 10.x | Panama FFI conflicts with IntelliJ classloader restrictions |
| Node.js subprocess architecture | Core is only ~2K LOC; direct Kotlin port avoids subprocess complexity |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| INFR-01 | Phase 0 | Complete |
| INFR-02 | Phase 0 | Complete |
| INFR-03 | Phase 0 | Complete |
| INFR-04 | Phase 0 | Pending |
| INFR-05 | Phase 0 | Pending |
| DATA-01 | Phase 1 | Pending |
| DATA-02 | Phase 1 | Complete |
| DATA-03 | Phase 1 | Complete |
| DATA-04 | Phase 1 | Pending |
| DATA-05 | Phase 1 | Pending |
| DATA-06 | Phase 1 | Pending |
| DATA-07 | Phase 1 | Pending |
| SRCH-01 | Phase 2 | Complete |
| SRCH-02 | Phase 2 | Complete |
| SRCH-03 | Phase 2 | Complete |
| SRCH-04 | Phase 2 | Complete |
| SRCH-05 | Phase 2 | Complete |
| SRCH-06 | Phase 2 | Complete |
| SRCH-07 | Phase 2 | Complete |
| SVCL-01 | Phase 3 | Complete |
| SVCL-02 | Phase 3 | Complete |
| SVCL-03 | Phase 3 | Complete |
| SVCL-04 | Phase 3 | Complete |
| SVCL-05 | Phase 3 | Complete |
| SVCL-06 | Phase 3 | Complete |
| TREE-01 | Phase 4 | Complete |
| TREE-02 | Phase 4 | Complete |
| TREE-03 | Phase 4 | Complete |
| TREE-04 | Phase 4 | Complete |
| TREE-05 | Phase 4 | Complete |
| TREE-06 | Phase 4 | Complete |
| TREE-07 | Phase 4 | Complete |
| TREE-08 | Phase 4 | Complete |
| TREE-09 | Phase 4 | Complete |
| TREE-10 | Phase 4 | Complete |
| TREE-11 | Phase 4 | Complete |
| TREE-12 | Phase 4 | Complete |
| TREE-13 | Phase 4 | Complete |
| TREE-14 | Phase 4 | Complete |
| VIEW-01 | Phase 5 | Complete |
| VIEW-02 | Phase 5 | Complete |
| VIEW-03 | Phase 5 | Complete |
| VIEW-04 | Phase 5 | Complete |
| VIEW-05 | Phase 5 | Complete |
| VIEW-06 | Phase 5 | Complete |
| VIEW-07 | Phase 5 | Complete |
| VIEW-08 | Phase 5 | Complete |
| VIEW-09 | Phase 5 | Complete |
| VIEW-10 | Phase 5 | Complete |
| VIEW-11 | Phase 5 | Complete |
| VIEW-12 | Phase 5 | Complete |
| VIEW-13 | Phase 5 | Complete |
| TERM-01 | Phase 7 | Complete |
| TERM-02 | Phase 7 | Complete |
| TERM-03 | Phase 7 | Complete |
| TERM-04 | Phase 7 | Complete |
| TERM-05 | Phase 7 | Complete |
| ACTN-01 | Phase 8 | Pending |
| ACTN-02 | Phase 8 | Pending |
| ACTN-03 | Phase 8 | Pending |
| ACTN-04 | Phase 8 | Pending |
| ACTN-05 | Phase 8 | Pending |
| ACTN-06 | Phase 8 | Pending |
| ACTN-07 | Phase 8 | Pending |
| ACTN-08 | Phase 8 | Pending |
| EXPT-01 | Phase 8 | Pending |
| EXPT-02 | Phase 8 | Pending |
| EXPT-03 | Phase 8 | Pending |
| EXPT-04 | Phase 8 | Pending |
| EXPT-05 | Phase 8 | Pending |
| QUAL-01 | Phase 9 | Pending |
| QUAL-02 | Phase 9 | Pending |
| QUAL-03 | Phase 9 | Pending |
| QUAL-04 | Phase 10 | Pending |
| QUAL-05 | Phase 10 | Pending |

**Coverage:**
- v1 requirements: 72 total
- Mapped to phases: 72
- Unmapped: 0 ✓

---
*Requirements defined: 2026-03-12*
*Last updated: 2026-03-12 after initial definition*
