# Roadmap: Claude History — IntelliJ Plugin

## Overview

This roadmap ports a ~4,800 LOC VSCode extension to a JetBrains IDE plugin in 11 phases (0–10, plus Phase 11). The first four phases establish a strictly sequential foundation: Gradle scaffolding → pure-Kotlin core → Lucene indexer → IntelliJ service layer. Phase 4 delivers the first visible UI (Swing tree), Phase 5 completes the core read path (JCEF conversation viewer), Phase 6 polishes tree UX. Phases 7–8 are partially parallelizable after Phase 5/6. Phase 11 (folder dashboard) is a future enrichment phase. Phases 9–10 run concurrent with late phases to avoid a testing crunch at the end.

## Phases

- [x] **Phase 0: Scaffolding** - Build infrastructure, CI, and test framework verified
- [x] **Phase 1: Core Layer** - Pure-Kotlin models, scanner, profiles, export, and filters — zero IDE deps
- [x] **Phase 2: Search Engine** - Lucene 9.x in-memory indexer with classloader-safe initialization (completed 2026-03-13)
- [x] **Phase 3: Service Layer** - HistoryService, persistent settings, startup activity wired into IntelliJ DI (completed 2026-03-13)
- [x] **Phase 4: Tree UI** - Native Swing sidebar tree: grouped, sortable, filterable, speed-searchable (completed 2026-03-13)
- [x] **Phase 5: Conversation Viewer** - JCEF + React webview with JS↔Kotlin bridge and JCEF fallback (completed 2026-03-14)
- [x] **Phase 6: Tree UX Polish** - Sort, loading progress, context menu fix, auto-expand; folder panel deferred to Phase 11 (completed 2026-03-14)
- [x] **Phase 7: Terminal Integration** - "Resume in Terminal" via TerminalWidget interface (completed 2026-03-14)
- [ ] **Phase 8: Actions, Menus, Export** - All AnActions, context menu, Ctrl+Shift+H, export dialog
- [ ] **Phase 9: Testing** - Core unit tests ≥90% Kover coverage; service integration tests
- [ ] **Phase 10: Build, Signing, Release** - Plugin signing, Marketplace publishing, verifyPlugin clean

## Phase Details

### Phase 0: Scaffolding
**Goal**: A compiling, runnable, testable plugin skeleton — build correctness guaranteed before any domain code is written
**Depends on**: Nothing
**Requirements**: INFR-01, INFR-02, INFR-03, INFR-04, INFR-05
**Success Criteria** (what must be TRUE):
  1. `./gradlew build` completes with zero warnings using Kotlin 2.1.21, JVM 21, IntelliJ Platform Gradle Plugin 2.12+
  2. `./gradlew runIde` launches WebStorm 2025.3 and the "Claude History" tool window is visible in the sidebar
  3. `./gradlew runIde` also loads cleanly in IntelliJ IDEA 2025.3 (cross-IDE compatibility confirmed)
  4. GitHub Actions CI passes on push (build + test + verifyPlugin)
  5. At least one JUnit 5 test and one `BasePlatformTestCase` test run successfully via `./gradlew test`
**Key risks**:
  - Pitfall 10: Use `webstorm("2025.3")` not `intellijIdeaCommunity()` — the community artifact no longer exists for 2025.3+
  - Pitfall 12: Add `opentest4j:1.3.0` + `junit:4.13.2` to `testRuntimeOnly` or all JUnit5 tests fail with `NoClassDefFoundError`
  - Pitfall 14: Verify `com.intellij.platform.images` availability; use optional `<depends>` if not confirmed present in all target IDEs
  - Version corrections vs playbook: Kotlin 2.1.21 (not 1.9.25), Lucene 9.12.3 (not 9.12.1), coroutines must NOT be `implementation` (platform bundles them)
**Plans**: 2 plans
Plans:
- [x] 00-01-PLAN.md — Gradle build, directory structure, plugin.xml, tool window factory stub (INFR-01, INFR-02, INFR-03)
- [x] 00-02-PLAN.md — GitHub Actions CI + JUnit 5 unit test + BasePlatformTestCase integration test (INFR-04, INFR-05)

### Phase 1: Core Layer
**Goal**: All pure-Kotlin domain types, the JSONL scanner, profile manager, export formatters, and conversation filters — with zero `com.intellij` imports, enforced by CI
**Depends on**: Phase 0
**Requirements**: DATA-01, DATA-02, DATA-03, DATA-04, DATA-05, DATA-06, DATA-07
**Success Criteria** (what must be TRUE):
  1. `ConversationScanner.scanAllMeta()` reads JSONL files from `~/.claude/projects/` and returns populated `ConversationMeta` objects with correct id, projectPath, firstHumanMessage, lastModified, messageCount, model, sessionId, and account fields
  2. `ConversationScanner.loadConversation()` parses all ContentBlock variants (text, tool_use, tool_result) and skips malformed JSONL files without throwing
  3. LRU cache holds 100 metadata entries and 5 full conversation entries; repeated calls for the same file do not re-read disk
  4. `ProfileManager.getProfiles()` reads `profiles.json`, returns a list of profiles, and creates a default profile when no config exists
  5. `ExportFormatter` produces valid Markdown, JSON, and plain-text output for a sample conversation
  6. CI grep confirms zero `import com.intellij` lines exist anywhere under `src/main/kotlin/com/claudehistory/core/`
**Key risks**:
  - Streaming `decodeToSequence` must handle partial/corrupt JSON lines gracefully (catch per-line, continue iteration)
  - LRU cache must be thread-safe for concurrent coroutine access from `Dispatchers.IO`
**Plans**: 3 plans
Plans:
- [x] 01-01-PLAN.md — Domain data classes (ConversationMeta, Conversation, ContentBlock, Profile, enums) + ModelTest (DATA-02, DATA-03)
- [x] 01-02-PLAN.md — ConversationScanner with LRU caches, JSONL streaming, malformed-line tolerance + tests (DATA-01, DATA-02, DATA-03, DATA-04, DATA-05)
- [x] 01-03-PLAN.md — ProfileManager + ExportFormatter + ConversationFilters + CI grep check + tests (DATA-06, DATA-07)

### Phase 2: Search Engine
**Goal**: A Lucene 9.x in-memory full-text index that indexes ConversationMeta fields and survives plugin classloader isolation
**Depends on**: Phase 1
**Requirements**: SRCH-01, SRCH-02, SRCH-03, SRCH-04, SRCH-05, SRCH-06, SRCH-07
**Success Criteria** (what must be TRUE):
  1. `ConversationIndexer.addDocuments()` indexes a list of `ConversationMeta` objects and `ConversationIndexer.search("claud")` returns conversations containing "claude" (prefix matching works)
  2. Multi-field search across firstMessage, projectPath, model, and sessionId returns results from all matching fields
  3. `search("")` returns an empty list, not all documents
  4. Concurrent reads during a background `addDocuments()` write do not throw or return corrupt data
  5. `ConversationIndexer.dispose()` closes the `IndexWriter` and `SearcherManager` without leaked resources (no open file handles after project close)
  6. `IndexWriter` construction succeeds inside the plugin classloader (context classloader switch applied; no `ServiceConfigurationError` for Lucene codecs)
**Key risks**:
  - Pitfall 5: The context classloader switch around `IndexWriter` construction is mandatory — `ServiceLoader.load(PostingsFormat.class)` fails silently otherwise
  - Lucene 9.12.3 (not 9.12.1 as in playbook) — use correct artifact version
**Plans**: 2 plans
Plans:
- [x] 02-01-PLAN.md — SearchResult data class + ConversationIndexer implementation with classloader switch, multi-field search, prefix matching, thread safety, dispose (SRCH-01, SRCH-02, SRCH-03, SRCH-04, SRCH-05, SRCH-06, SRCH-07)
- [x] 02-02-PLAN.md — ConversationIndexerTest with 10+ tests covering all SRCH-* requirements + full test suite regression check (SRCH-01, SRCH-02, SRCH-03, SRCH-04, SRCH-05, SRCH-06, SRCH-07)

### Phase 3: Service Layer
**Goal**: HistoryService, HistorySettings, and HistoryStartupActivity wired into IntelliJ's DI and lifecycle — with coroutine scopes correctly injected and startup overhead under 50ms
**Depends on**: Phase 2
**Requirements**: SVCL-01, SVCL-02, SVCL-03, SVCL-04, SVCL-05, SVCL-06
**Success Criteria** (what must be TRUE):
  1. `HistoryService.getInstance(project)` returns the service; calling `service.getAllMeta()` from a coroutine returns the full conversation list populated from disk
  2. User's sort preference and last search query survive an IDE restart (loaded from `HistorySettings` on next open)
  3. `HistoryStartupActivity` completes in under 50ms (pre-warms ProfileManager only; no JSONL scanning on startup)
  4. Full JSONL scan triggers on first tool window open, not at IDE launch
  5. Service coroutine scope is injected via constructor; no `GlobalScope` or `project.coroutineScope` usage anywhere in the service layer
**Key risks**:
  - Pitfall 3: Inject `CoroutineScope` via constructor — `HistoryServiceImpl(val project: Project, val cs: CoroutineScope)`; never use `GlobalScope`
  - Pitfall 9: `HistorySettings.State` class fields must be `String`, `Int`, `Boolean`, or `List<String>` — no `Path`, no complex types
  - Pitfall 13: `HistoryStartupActivity.execute()` must not scan JSONL files; defer to first `createToolWindowContent()` call
  - Pitfall 17: Use `@State(storages = [Storage(...)])` nested form — top-level `@Storage` is rejected on 2025.3+
  - Pitfall 6: Use `ApplicationManager.getApplication().invokeLater()` not `SwingUtilities.invokeLater` for any EDT operations
**Plans**: 2 plans
Plans:
- [x] 03-01-PLAN.md — HistorySettings + HistoryService + HistoryStartupActivity + plugin.xml registration (SVCL-01, SVCL-02, SVCL-03, SVCL-04, SVCL-05, SVCL-06)
- [x] 03-02-PLAN.md — BasePlatformTestCase integration tests for all SVCL-* requirements + full suite regression check (SVCL-01, SVCL-02, SVCL-03, SVCL-04, SVCL-05, SVCL-06)

### Phase 4: Tree UI
**Goal**: A native Swing sidebar tool window that displays conversations grouped by project path, with sort/filter controls, speed search, context menu stubs, and an empty state — all backed by live HistoryService data
**Depends on**: Phase 3
**Requirements**: TREE-01, TREE-02, TREE-03, TREE-04, TREE-05, TREE-06, TREE-07, TREE-08, TREE-09, TREE-10, TREE-11, TREE-12, TREE-13, TREE-14
**Success Criteria** (what must be TRUE):
  1. "Claude History" tool window appears in the IDE sidebar with the custom icon; conversations from `~/.claude/projects/` are displayed grouped by project path segments
  2. Single-child path chains collapse into one node (e.g., `users/ronen/myproject` → one node, not three)
  3. Conversation nodes show the first 60 characters of the first human message as the title, plus a relative date (e.g., "2 days ago"); folder nodes show conversation count
  4. Double-clicking a conversation node opens the conversation viewer (stub panel acceptable in this phase)
  5. Typing in the focused tree activates speed search and jumps to a matching node
  6. Toolbar sort control switches between "last modified" and "message count" orderings; filter by preset date range (today / this week / this month) updates the tree
  7. 500+ conversations render without visible lag (AsyncTreeModel background loading)
  8. Empty state message is shown when no conversations are found
**Key risks**:
  - Pitfall 4: `StructureTreeModel.invalidate()` must be called from `Dispatchers.Default`, not from EDT — violating this causes `IllegalStateException`
  - Pitfall 16: Capture `ModalityState.current().asContextElement()` when launching coroutines that later update the tree
**Plans**: 2 plans
Plans:
- [ ] 04-01-PLAN.md — Tree node types (ClaudeTreeNode, PathSegmentNode, ConversationNode) + ConversationTreeStructure with path grouping and single-child compaction + unit tests (TREE-02, TREE-03, TREE-04, TREE-05)
- [ ] 04-02-PLAN.md — ToolWindowFactory rewrite with AsyncTreeModel, toolbar (search/sort/filter/refresh), speed search, double-click, context menu stubs, empty state (TREE-01, TREE-06, TREE-07, TREE-08, TREE-09, TREE-10, TREE-11, TREE-12, TREE-13, TREE-14)

### Phase 5: Conversation Viewer
**Goal**: Clicking a conversation opens a JCEF panel rendering the full React webview with human/assistant turns, markdown, syntax highlighting, tool call cards, and a working JS↔Kotlin bridge — with graceful fallback when JCEF is unavailable
**Depends on**: Phase 4
**Requirements**: VIEW-01, VIEW-02, VIEW-03, VIEW-04, VIEW-05, VIEW-06, VIEW-07, VIEW-08, VIEW-09, VIEW-10, VIEW-11, VIEW-12, VIEW-13
**Success Criteria** (what must be TRUE):
  1. Double-clicking a conversation node opens a JCEF editor tab or tool window panel showing the full conversation rendered by the React webview
  2. Human and assistant turns are visually distinct; markdown renders with code blocks syntax-highlighted
  3. Tool call blocks (bash, read_file, write_file, str_replace) render as structured cards; tool results are collapsed by default with an expand toggle
  4. `window.pluginBridge.postMessage(...)` from the React app reaches the Kotlin handler (bridge works end-to-end); "Copy message" writes content to the clipboard
  5. "Open External" links open in the system browser
  6. "Resume" button in the viewer creates a terminal session (wired to Phase 7 terminal integration)
  7. Webview CSS matches the IDE's current dark/light theme
  8. Closing the viewer panel disposes the JCEF browser and JS query objects (no memory leak after 10 open/close cycles)
  9. On IDEs where JCEF is unavailable, a fallback panel with a plain-text summary and export button is shown instead of a crash
**Key risks**:
  - Pitfall 1: `JBCefJSQuery.create()` throws NPE in 2025.1+ out-of-process JCEF mode (IJPL-186252) — wrap in try/catch; document `-Dide.browser.jcef.out-of-process.enabled=false` workaround
  - Pitfall 2: JCEF browser and JS query objects must be registered with `Disposer.register()` — memory leak of ~100MB per forgotten instance
  - Bridge injection must happen in `CefLoadHandler.onLoadEnd()`, not before — race condition if injected earlier
  - Research flag: Verify IJPL-186252 status against 2025.3 specifically; keep workaround documented regardless
**Plans**: 4 plans
Plans:
- [ ] 05-00-PLAN.md — Test stubs (Wave 0) + webview Vite/React scaffolding + Gradle buildWebview task (VIEW-01, VIEW-06, VIEW-07, VIEW-09, VIEW-10, VIEW-11, VIEW-12, VIEW-13)
- [ ] 05-01-PLAN.md — Kotlin JCEF infrastructure: BaseWebViewPanel, ConversationWebViewPanel, ConversationFallbackPanel, FileEditor stack, TerminalManager stub, plugin.xml (VIEW-01, VIEW-06..VIEW-13)
- [ ] 05-02-PLAN.md — React webview: bridge.ts, types.ts, ConversationView, MessageCard (markdown+syntax), ToolCallCard (collapsed results), CSS theme variables (VIEW-02, VIEW-03, VIEW-04, VIEW-05, VIEW-06, VIEW-11)
- [ ] 05-03-PLAN.md — Tree integration wiring + ConversationEditorProviderTest + human smoke test checkpoint (VIEW-01, VIEW-02, VIEW-03, VIEW-04, VIEW-05)

### Phase 6: Tree UX Polish
**Goal**: Improve the tree display and interaction quality; evaluate and defer folder panel to Phase 11
**Depends on**: Phase 5
**Requirements**: FLDR-01, FLDR-02, FLDR-03
**Status**: Complete
**Completed**: 2026-03-14
**Success Criteria** (all met):
  1. Tree shows directories before files (alphabetical) within each node
  2. First level auto-expands on load and refresh
  3. Loading progress counter shown during startup and refresh
  4. No popup on folder node right-click
  5. Folder list panel removed as redundant; Phase 11 created for richer dashboard
**Plans**: 4 plans
Plans:
- [x] 06-00-PLAN.md — Wave 0 test stubs for folder panel (subsequently deleted with feature removal)
- [x] 06-01-PLAN.md — Kotlin backend: FolderList* classes (subsequently deleted with feature removal)
- [x] 06-02-PLAN.md — React frontend: FolderListView (subsequently deleted with feature removal)
- [x] 06-03-PLAN.md — Tree UX fixes + folder panel evaluation + removal + Phase 11 context

### Phase 7: Terminal Integration
**Goal**: "Resume in Terminal" creates a new terminal tab, sends `claude --resume <session-id>` in the correct working directory, with optional `--account` flag — using only the `TerminalWidget` interface
**Depends on**: Phase 5
**Requirements**: TERM-01, TERM-02, TERM-03, TERM-04, TERM-05
**Success Criteria** (what must be TRUE):
  1. Triggering "Resume in Terminal" (from context menu or viewer) opens a new terminal tab with a descriptive name (e.g., "Claude: <conversation title>")
  2. The terminal tab sends `claude --resume <session-id>` and the command executes (Claude CLI picks up the session)
  3. Terminal opens with the working directory set to the conversation's project path, not the IDE project root
  4. When account metadata is present, `--account <account>` is appended to the command
  5. Active session tracking allows the plugin to know which sessions are currently open
**Key risks**:
  - Pitfall 11: Never cast `TerminalWidget` to `JBTerminalWidget` or `ShellTerminalWidget` — `ClassCastException` on 2025.2+ reworked terminal
  - Research flag: `TerminalSendTextBuilder` and `TerminalToolWindowTabsManager` are marked experimental in 2025.3 — verify stability before implementing; have fallback (copy session ID to clipboard + modal with instructions) ready
**Plans**: 3 plans
Plans:
- [ ] 07-00-PLAN.md — Wave 0 test stubs: TerminalManagerTest covering TERM-01 through TERM-05 (TERM-01, TERM-02, TERM-03, TERM-04, TERM-05)
- [ ] 07-01-PLAN.md — TerminalManager @Service rewrite + plugin.xml registration (TERM-01, TERM-02, TERM-03, TERM-04, TERM-05)
- [ ] 07-02-PLAN.md — Wiring: tree panel stub replaced + webview account fix + human smoke test (TERM-01, TERM-02, TERM-03, TERM-04, TERM-05)

### Phase 8: Actions, Menus, Export
**Goal**: All AnActions registered in plugin.xml, context menu wired per node type, Ctrl+Shift+H search shortcut, export dialog with file save — completing the full interaction surface
**Depends on**: Phase 5 (for viewer actions), Phase 7 (for resume action)
**Requirements**: ACTN-01, ACTN-02, ACTN-03, ACTN-04, ACTN-05, ACTN-06, ACTN-07, ACTN-08, EXPT-01, EXPT-02, EXPT-03, EXPT-04, EXPT-05
**Success Criteria** (what must be TRUE):
  1. Pressing `Ctrl+Shift+H` from anywhere in the IDE focuses the search field in the Claude History tool window
  2. Right-clicking a conversation node shows: Open Conversation, Resume in Terminal, Export (Markdown/JSON/text), Copy Session ID
  3. Right-clicking a folder node shows: Browse Folder (stub if Phase 6 deferred)
  4. All context menu actions are enabled/disabled correctly based on the selected node type (no enabled "Open Conversation" on a folder node)
  5. Selecting Export opens a file save dialog with the suggested filename including the conversation title or session ID; file is written in the chosen format (Markdown, JSON, or plain text) with all messages and role labels
  6. All `AnAction.getActionUpdateThread()` overrides return `BGT` — no slow operations on EDT
**Key risks**:
  - Pitfall 7: `AnAction.update()` must return `ActionUpdateThread.BGT`; any service call or I/O in `update()` causes `SlowOperations` assertion and UI freezes
**Plans**: TBD

### Phase 9: Testing

Tracked in [#16](https://github.com/RonenMars/threadbase-intellij/issues/16).

**Goal**: Core layer unit test coverage at ≥90% (Kover), service integration tests via BasePlatformTestCase, edge cases verified — delivering confidence for Marketplace release
**Depends on**: Phase 3 (service layer complete), Phase 5 (JCEF fallback path testable)
**Requirements**: QUAL-01, QUAL-02, QUAL-03
**Success Criteria** (what must be TRUE):
  1. `./gradlew koverReport` shows ≥90% line coverage across all `com.claudehistory.core.*` classes
  2. `BasePlatformTestCase` integration tests for `HistoryService` pass: scan returns expected data, settings round-trip correctly, startup activity completes under 50ms
  3. Edge case tests pass: malformed JSONL (corrupted line in the middle of a file), empty JSONL file, Unicode content in messages, message content exceeding 10,000 characters
  4. JCEF fallback panel test confirms the fallback is shown when `JBCefApp.isSupported()` returns false
**Key risks**:
  - Pitfall 15: `BasePlatformTestCase` reuses the project instance across tests — call `HistoryService.refresh()` in `setUp()` for any test that modifies service state
  - Pitfall 12 applies here too: `opentest4j` must be in `testRuntimeOnly` (established in Phase 0)
**Plans**: TBD

### Phase 10: Build, Signing, Release

Tracked in [#18](https://github.com/RonenMars/threadbase-intellij/issues/18).

**Goal**: Plugin ZIP signed with valid certificate, `verifyPlugin` passes with no deprecated API warnings, JetBrains Marketplace publishing configured
**Depends on**: Phase 9 (tests passing), Phase 8 (feature complete)
**Requirements**: QUAL-04, QUAL-05
**Success Criteria** (what must be TRUE):
  1. `./gradlew verifyPlugin` passes with zero deprecated API warnings and zero compatibility errors against the sinceBuild/untilBuild range (253–263.*)
  2. `./gradlew signPlugin` produces a signed plugin ZIP using `CERTIFICATE_CHAIN`, `PRIVATE_KEY`, and `PRIVATE_KEY_PASSWORD` environment variables
  3. The signed plugin ZIP installs cleanly in a fresh WebStorm 2025.3 instance with no errors in the IDE event log
  4. `./gradlew publishPlugin` successfully publishes to JetBrains Marketplace using the `PUBLISH_TOKEN` environment variable
**Key risks**:
  - Any deprecated API warnings discovered here may require code changes in earlier phases — run `verifyPlugin` incrementally during Phase 8 to catch early
**Plans**: TBD

## Progress

**Execution Order:**
Phases 0–5 are strictly sequential. Phases 7 and 8 can start after Phase 5 (no hard dependency on each other). Phase 6 is deferred to v1.1. Phase 9 begins after Phase 3 (core and service layers complete) and continues in parallel with Phases 7–8. Phase 10 follows Phase 9.

| Phase | Plans Complete | Status | Completed |
|-------|----------------|--------|-----------|
| 0. Scaffolding | 2/2 | Complete | 2026-03-12 |
| 1. Core Layer | 3/3 | Complete | 2026-03-13 |
| 2. Search Engine | 2/2 | Complete   | 2026-03-13 |
| 3. Service Layer | 2/2 | Complete   | 2026-03-13 |
| 4. Tree UI | 2/2 | Complete   | 2026-03-13 |
| 5. Conversation Viewer | 4/4 | Complete   | 2026-03-14 |
| 6. Tree UX Polish | 4/4 | Complete   | 2026-03-14 |
| 7. Terminal Integration | 3/3 | Complete   | 2026-03-14 |
| 8. Actions, Menus, Export | 0/? | Not started | - |
| 9. Testing | 0/? | Not started | - |
| 10. Build, Signing, Release | 0/? | Not started | - |

---

## Milestone 2: Viewer & List Parity

**Goal:** Post-launch enrichment milestone. Close the remaining gaps between the IntelliJ plugin and the Electron app that are meaningful in an IDE context — rich conversation reading (message navigation, token metadata), smarter list browsing (git branch badges, additional sort options), and Task tool card support in the shared React viewer.

> **Pre-condition:** Milestone 1 (Phases 0–10) is complete and published to JetBrains Marketplace.

> **Note on existing coverage:** Sort (2 options), date range filter, speed search, copy-message, and context menus are addressed in Milestone 1 Phases 4 and 8. This milestone adds what those phases do not cover.

### Phase 11: Message Navigation + Token/Model Metadata

**Goal:** Reading a long conversation reaches parity with Electron and VS Code — users can jump between messages with toolbar buttons and see token/model info per turn without scrolling through the full content.

**Tasks:**

**Message navigation:**
- Add Prev / Next `AnAction` buttons to the `ConversationWebViewPanel` toolbar using `AllIcons.Actions.Back` / `AllIcons.Actions.Forward`
- Add a message-index label between the buttons (e.g. `"12 / 47"`)
- Send a `navigate` JSON message from Kotlin to the JCEF browser via `CefBrowser.executeJavaScript`
- Handle `navigate` in the React webview: scroll target message into view with a brief highlight pulse
- Direct-index jump: clicking the label opens an `InputDialog`; valid input navigates to that message index

**Token & model metadata:**
- Extend the React message component to render a metadata footer row when `usage` or `model` fields are present
- Show: model name (truncated to 30 chars), input tokens, output tokens, stop reason
- Style as muted secondary text using CSS variables already injected by the JCEF theme bridge

**Success Criteria:**
- Prev/Next buttons navigate between messages; index label tracks current position
- Direct-index jump navigates to the correct message
- Token count and model name appear on messages that carry usage data
- All features work correctly in both light and dark IDE themes

---

### Phase 12: Git Branch Badges + Extended Sort Options

**Goal:** Conversation tree items show which git branch they belong to, and users have four sort options instead of two — matching the Electron sidebar's filtering capabilities.

**Tasks:**

**Git branch badges:**
- Extend `ConversationScanner.kt` to parse the git branch for each conversation by reading `.git/HEAD` relative to the conversation's project path (reuse worktree-parser logic if available)
- Add `gitBranch: String?` to the `ConversationMeta` domain model in `core/model/Models.kt`
- Update `ConversationNode`'s `SimpleColoredComponent` cell renderer to append the branch name as a right-aligned secondary label with `SimpleTextAttributes.GRAYED_SMALL_ATTRIBUTES`
- Prefix branch name with `AllIcons.Vcs.Branch` icon; omit gracefully when `gitBranch` is null

**Extended sort options:**
- Add `OLDEST` and `ALPHA` values to the existing `SortOrder` enum in `core/filters/ConversationFilters.kt`
- Apply the two new orderings in `HistoryService` sort logic
- Update the sort `ComboBoxAction` in `TreeToolbarActions.kt` to expose all four options
- Persist new sort values to `HistorySettings` (no schema change needed — stored as `String`)

**Success Criteria:**
- Branch badges appear on conversations with resolvable git metadata; absent gracefully when not in a git repo
- All four sort options (Most Recent, Oldest, Most Messages, Alphabetical) are available and reorder the tree correctly
- Sort preference persists across IDE restart
- New sort options compose correctly with existing date range and project filters

---

### Phase 13: Task Tool Cards in the JCEF Viewer

**Goal:** Conversations that use Claude's Task / TodoWrite tools render with a dedicated card instead of the generic fallback, giving IntelliJ users the same reading experience as VS Code and Electron.

> **Dependency note:** The React webview components are shared with the VS Code extension. If VS Code Milestone 1 Phase 2 has already landed `TaskToolCard`, this phase is integration-only (rebuild assets, update resource path). If not, the component is implemented here first.

**Tasks:**
- Implement `TaskToolCard` React component in the shared webview component layer:
  - `task_create` state: task title, initial description, "created" status badge
  - `task_update` state: changed fields as before/after diff, new status badge
  - `task_complete` state: checkmark with final task title
- Wire `TaskToolCard` into the tool card dispatcher by matching `tool_use.name`: `Task`, `TodoWrite`, `TodoRead`
- Rebuild and re-bundle the webview assets; update the resource path reference in `ConversationWebViewPanel.kt`
- Verify rendering under both IntelliJ dark and light themes

**Success Criteria:**
- Conversations with Task/TodoWrite tool calls show `TaskToolCard` instead of the generic fallback
- All three states (create, update, complete) render correctly
- Card appearance is consistent with existing Edit/Bash/Read tool cards in both IDE themes
- JCEF fallback plain-text panel is unaffected
