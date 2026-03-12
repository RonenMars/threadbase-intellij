# Project Research Summary

**Project:** Claude History — IntelliJ Platform Plugin
**Domain:** IDE plugin — hybrid UI (JCEF + Swing), full-text search (Lucene), file-system history browser
**Researched:** 2026-03-12
**Confidence:** HIGH

## Executive Summary

This plugin is a read-only conversation history browser for Claude Code sessions, porting an existing VSCode extension to JetBrains IDEs. The domain is well-understood: Claude Code writes every conversation as JSONL to `~/.claude/projects/`, and the core user need is to find, view, and resume past sessions without leaving the IDE. Four research threads confirm a consistent picture: the architecture is layered (pure-Kotlin core, IntelliJ service layer, hybrid Swing + JCEF UI), the recommended stack is tightly version-constrained by the IntelliJ platform, and the feature set is well-scoped by both the existing VSCode source and the competitive landscape.

The recommended approach is to build in strict dependency order: core data models and JSONL scanner first, Lucene indexer second, IntelliJ service layer third, then UI in two tracks (Swing tree for browsing, JCEF/React viewer for reading). Multi-profile support and export should ship in v1.0 because the VSCode code is already written and deferring them creates post-release complexity. Three features belong in v1.1: the folder list panel (second JCEF panel), worktree branch display, and project-path auto-scoping. Real-time sync, analytics, and AI chat integration are explicit anti-features.

The key risks concentrate in three areas. First, JCEF out-of-process mode (default since IntelliJ 2025.1) breaks `JBCefJSQuery` with a known NPE (IJPL-186252) — a workaround exists but must be documented. Second, Lucene's `ServiceLoader` codec discovery fails in the plugin classloader context unless a context classloader switch is applied at `IndexWriter` construction. Third, coroutine scope management is strict: injecting `CoroutineScope` via constructor is mandatory; `GlobalScope` and `project.coroutineScope` are both forbidden. Get these three right in the early phases and the rest follows documented platform patterns.

---

## Key Findings

### Recommended Stack

The stack is almost entirely determined by the IntelliJ Platform target (2025.3+). Most version choices are forced, not preferred. Kotlin must be 2.1.x (not 2.3.x) because IntelliJ 2025.3 bundles Kotlin 2.2.20 and the stdlib must not be duplicated. Coroutines must not be declared as `implementation` — the platform bundles a patched fork. Lucene must be 9.x (not 10.x) because Lucene 10 uses Panama FFI incubator features that conflict with the plugin classloader. JCEF is the only supported web renderer since JavaFX was removed in 2025.1.

**Core technologies:**
- **IntelliJ Platform Gradle Plugin 2.12.0** (`org.jetbrains.intellij.platform`): build, packaging, signing, publishing — mandatory for 2024.2+ targets; 1.x is deprecated
- **Kotlin 2.1.21 + JVM toolchain 21**: plugin language — Kotlin 2.x required for 2025.1+; 2.1.x chosen to stay behind bundled Kotlin 2.2.20
- **kotlinx-serialization-json 1.7.3**: JSONL parsing with streaming `decodeToSequence` — ship as `implementation` (not bundled by platform)
- **Apache Lucene 9.12.3** (`lucene-core`, `lucene-queryparser`, `lucene-analysis-common`): full-text search index — 9.x only; 10.x blocked by classloader
- **JCEF (bundled)**: web rendering for conversation viewer and folder list panel — only option since JavaFX removed
- **React 18 + TypeScript + Vite**: conversation viewer UI — reuse existing ~800 LOC webview-ui from VSCode extension with thin bridge adapter
- **Swing `SimpleTreeStructure` + `AsyncTreeModel`**: sidebar tree — native IntelliJ feel, speed search, keyboard nav
- **Terminal plugin (bundled)** + `TerminalToolWindowTabsManager`: programmatic terminal tab creation for `claude --resume`
- **JUnit Jupiter 5.11.4 + MockK 1.14.9**: testing stack

A complete, verified `build.gradle.kts` reference is in `STACK.md`.

### Expected Features

**Must have (table stakes) — all required for v1.0:**
- Sidebar tree grouped by project path — primary navigation; all comparable tools have this
- Conversation list with title (derived from first human message) and relative date
- Conversation viewer — JCEF + React; the only reason users open the plugin
- Markdown + syntax highlighting rendering — Claude responses are unreadable without it
- Tool call / tool result display with collapsed-by-default results
- Full-text search (Lucene) — identified as #1 missing feature in Claude Code CLI (Issue #394)
- Resume conversation in terminal — `claude --resume <session-id>`; makes plugin writable not just readable
- Sort by date / message count
- Persistent state across IDE restarts
- Graceful JCEF unavailability fallback
- `Ctrl+Shift+H` keyboard shortcut for search

**Should have (include in v1.0 — low complexity, high value):**
- Export to Markdown / JSON / plain text — frequently requested in issue #394; code already in VSCode source
- Filter by date range (preset ranges) — low complexity, high utility
- Multi-profile support — already designed; avoids post-release complexity
- Context menu: Copy Session ID, Copy file path, Resume

**Defer to v1.1:**
- Folder list panel (second JCEF panel) — low user demand for unfamiliar panel
- Worktree branch display — requires `git worktree list` subprocess; nice-to-have
- Project-path auto-scoping to current open project — polish feature

**Never build (anti-features):**
Real-time sync, token cost analytics, conversation editing, built-in AI chat, cloud backup, diff tracking.

### Architecture Approach

The architecture is three-layer with a strict dependency contract. The core layer (`com.claudehistory.core`) contains zero IDE imports — pure Kotlin, testable with JUnit alone. The service layer (`com.claudehistory.services`) bridges core and UI via IntelliJ DI, manages coroutine scopes and lifecycle, and exposes an async API. The UI layer (Swing tree + JCEF webview panels) runs exclusively on EDT and communicates with services through coroutine scope switching. The `HistoryService` interface is the architectural seam: once stable, UI and core can evolve independently. A mock `HistoryService` can unblock UI development while the real implementation is refined.

**Major components:**

1. **Core layer** (`model/`, `ConversationScanner`, `ConversationIndexer`, `ProfileManager`, `ExportFormatter`, `ConversationFilters`) — zero IDE deps; all pure Kotlin; fully unit-testable
2. **Service layer** (`HistoryServiceImpl` at project level, `ProfileManager` at app level, `HistorySettings` via `PersistentStateComponent`, `TerminalManager`, `HistoryStartupActivity`) — bridges core to IDE lifecycle; owns coroutine scopes via constructor injection
3. **Swing tree UI** (`ClaudeHistoryToolWindowFactory`, `ConversationTreeStructure`, `PathSegmentNode`/`ConversationNode` via `CachingSimpleNode`, `AsyncTreeModel`) — sidebar; first visible UI; can work without JCEF
4. **JCEF webview UI** (`BaseWebViewPanel`, `ConversationWebViewPanel`, `ConversationFileEditor`, `ConversationFallbackPanel`) — conversation rendering; React + `JBCefJSQuery` bridge; requires JCEF availability check
5. **JS/Kotlin bridge** (`window.pluginBridge` → `JBCefJSQuery` → Kotlin handlers) — bidirectional; bridge injected only after `CefLoadHandler.onLoadEnd()`

Data flows: startup activity pre-warms ProfileManager only; heavy JSONL scan deferred to first tool window open; search is synchronous in-memory Lucene (sub-millisecond for <5K conversations); all UI updates go through `withContext(Dispatchers.EDT)`; `JBCefJSQuery` handlers run on background threads.

### Critical Pitfalls

1. **JCEF out-of-process NPE (IJPL-186252)** — `JBCefJSQuery.create()` throws NPE in IntelliJ 2025.1+ out-of-process mode. Wrap in try/catch with graceful fallback; document `-Dide.browser.jcef.out-of-process.enabled=false` workaround. Affects Phase 5.

2. **Lucene ServiceLoader codec failure** — `ServiceLoader.load(PostingsFormat.class)` uses the platform classloader, which doesn't know about plugin-bundled Lucene JARs. Wrap `IndexWriter` construction in a context classloader switch (save → set plugin classloader → construct → restore). Affects Phase 2.

3. **Coroutine scope leaks** — Never use `GlobalScope`, `project.coroutineScope`, or `application.coroutineScope`. Inject `CoroutineScope` via constructor in all services. The injected scope is automatically cancelled on project close or plugin unload. Affects Phase 3.

4. **`StructureTreeModel.invalidate()` from EDT** — Causes `IllegalStateException`. Invalidate from background thread (`Dispatchers.Default`); reserve EDT for Swing component updates only. Affects Phase 4.

5. **Terminal API implementation casting** — Casting `TerminalWidget` to `JBTerminalWidget` or `ShellTerminalWidget` fails with `ClassCastException` on 2025.2+. Use only the `TerminalWidget` interface and `TerminalWidget.sendCommandToExecute()`. Affects Phase 7.

Additional notable pitfalls: `AnAction.update()` must return `ActionUpdateThread.BGT` (Phase 8); `PersistentStateComponent` state class fields must be primitive types only (Phase 3); startup activity must not scan JSONL files — defer to first tool window open (Phase 3); JCEF `JBCefBrowser` and `JBCefJSQuery` must be disposed via `Disposer.register()` (Phases 5–6); add `opentest4j:1.3.0` + `junit:4.13.2` to `testRuntimeOnly` or all JUnit5 tests fail (Phase 0).

---

## Implications for Roadmap

Architecture research defines a clear build order with hard dependencies. Phases 0–5 are strictly sequential. Phases 6, 7, 8 can partially parallelize after Phase 5.

### Phase 0: Scaffolding
**Rationale:** Build setup must be correct before any code runs. Version missteps here (wrong plugin ID, wrong Gradle version, wrong IDEA artifact ID) cascade through all subsequent phases.
**Delivers:** Compiling plugin skeleton, `runIde` working, CI passing, test infrastructure confirmed.
**Uses:** IntelliJ Platform Gradle Plugin 2.12.0, Kotlin 2.1.21, JVM 21, Lucene 9.12.3, JUnit 5.11.4.
**Avoids:** Pitfall 10 (use `webstorm("2025.3")` not `intellijIdeaCommunity`), Pitfall 12 (add `opentest4j` to `testRuntimeOnly`), Pitfall 14 (verify `com.intellij.platform.images` availability).

### Phase 1: Core Layer — Models, Scanner, Profiles, Export, Filters
**Rationale:** Zero IDE dependencies means this is the fastest phase to build and test. All downstream phases depend on these types. Isolating I/O logic here enables full unit testing without IDE context.
**Delivers:** `Conversation`, `ConversationMeta`, `Message`, `ContentBlock`, `Profile` data classes; `ConversationScanner` (JSONL streaming); `ProfileManager` (profile config); `ExportFormatter`; `ConversationFilters`.
**Addresses:** JSONL Scanner table-stakes feature; multi-profile support; export.
**Avoids:** Keeping IDE imports out of this layer (enforced by CI) prevents classloader issues throughout development.

### Phase 2: Search Engine — Lucene Indexer
**Rationale:** Lucene depends on Phase 1 model types. Full-text search is identified as the #1 missing feature in the entire Claude Code ecosystem — build it early to validate the hardest technical risk.
**Delivers:** `ConversationIndexer` with `IndexWriter`, `SearcherManager`, `addDocuments()`, `search()`, `dispose()`.
**Addresses:** Full-text search (table stakes).
**Avoids:** Pitfall 5 — context classloader switch around `IndexWriter` construction is required here; do it once, correctly.

### Phase 3: Service Layer — HistoryService, Settings, Startup
**Rationale:** First contact with IntelliJ APIs. Establishes the coroutine scope pattern and disposable chain that all UI phases depend on. The `HistoryService` interface is the seam that decouples UI from core.
**Delivers:** `HistoryServiceImpl` (project-level), `ProfileManager` (app-level), `HistorySettings` (`PersistentStateComponent`), `HistoryStartupActivity` (pre-warm only), service registration in plugin.xml.
**Addresses:** Persistent state (table stakes); startup performance.
**Avoids:** Pitfall 3 (inject `CoroutineScope` via constructor), Pitfall 6 (use `Application.invokeLater` not `SwingUtilities.invokeLater`), Pitfall 9 (state class fields must be primitive types), Pitfall 13 (defer JSONL scan to tool window open), Pitfall 17 (`@Storage` nested inside `@State`).

### Phase 4: Swing Tree UI
**Rationale:** First visible product milestone. Validates the `HistoryService` API surface with real UI code. Users can browse conversations before the viewer exists.
**Delivers:** `ClaudeHistoryToolWindowFactory`, `ConversationTreeStructure`, `PathSegmentNode`/`ConversationNode`, `AsyncTreeModel` setup, toolbar with sort/filter controls, speed search.
**Addresses:** Sidebar tree, conversation list, sort, filter by date range (all table stakes or high-value includes).
**Avoids:** Pitfall 4 (invalidate `StructureTreeModel` from background thread), Pitfall 16 (capture `ModalityState` at coroutine launch).

### Phase 5: JCEF Conversation Viewer
**Rationale:** Longest phase. Delivers the core read path: browse tree → open conversation → view full thread with rendered markdown and tool calls. React webview is ~800 LOC already written for VSCode; primary work is the Kotlin bridge and resource serving.
**Delivers:** `BaseWebViewPanel`, `ConversationWebViewPanel`, `ConversationFileEditor`, `ConversationFallbackPanel`, JS↔Kotlin bridge (`JBCefJSQuery`), React webview adapted from VSCode source (`window.pluginBridge` replacing `acquireVsCodeApi()`).
**Addresses:** Conversation viewer, markdown rendering, tool call display (all table stakes).
**Avoids:** Pitfall 1 (JCEF out-of-process NPE — wrap `JBCefJSQuery.create()`, document workaround), Pitfall 2 (dispose browser/client via `Disposer.register()`), Pitfall (bridge injection must happen in `CefLoadHandler.onLoadEnd()`).

### Phase 6: Folder List Panel (v1.1)
**Rationale:** Reuses `BaseWebViewPanel` infrastructure from Phase 5. Lower priority — deferred to v1.1. Users unfamiliar with the VSCode extension won't expect this panel.
**Delivers:** `FolderListWebViewPanel` (second JCEF panel), folder-level browsing UX.
**Avoids:** Same JCEF disposal pitfalls as Phase 5.

### Phase 7: Terminal Integration
**Rationale:** Completes the "resume" action path, which is what converts the plugin from read-only to actionable. Terminal API stabilized in 2025.3 — our target build.
**Delivers:** `TerminalManager.resumeSession()`, `claude --resume <session-id>` injection into embedded terminal, "Resume in Terminal" action triggered from both tree context menu and webview.
**Addresses:** Resume conversation (table stakes).
**Avoids:** Pitfall 11 (never cast `TerminalWidget` to implementation types).

### Phase 8: Commands, Menus, Keybindings, Export
**Rationale:** Final wiring. All actions wrap functionality from prior phases. `Ctrl+Shift+H` search shortcut, context menu, export dialog registered in plugin.xml.
**Delivers:** All `AnAction` registrations, context menu (`PopupHandler`), `Ctrl+Shift+H` shortcut, export dialog, Copy Session ID action.
**Addresses:** Keyboard shortcut, context menu, export (table stakes + v1.0 includes).
**Avoids:** Pitfall 7 (all `AnAction.update()` implementations return `ActionUpdateThread.BGT`).

### Phase 9: Testing
**Delivers:** Full unit test coverage for core layer (pure JUnit5); `BasePlatformTestCase` integration tests for service layer; JCEF fallback tested.
**Avoids:** Pitfall 15 (reset service state in `setUp()` for light tests).

### Phase 10: Build, Signing, Marketplace
**Delivers:** Plugin signing via environment variables, JetBrains Marketplace publishing via `intellijPlatform.publishing {}`.

### Phase Ordering Rationale

- **Phases 0–3 are strictly sequential** because each layer depends on the previous: build → models → indexer → services.
- **Phase 4 before Phase 5** because the tree validates the service API surface at lower risk, and users can browse before the viewer is complete.
- **Phases 6, 7, 8 can partially parallelize after Phase 5** — they share no hard dependencies on each other.
- **Phase 6 deferred to v1.1** based on FEATURES.md analysis: low user demand, complex second JCEF setup.
- **Export and multi-profile in Phase 8 and Phase 1/3 respectively** (not deferred) — both have existing VSCode code to port; deferring them risks regression after launch.

### Research Flags

Phases requiring deeper research during planning:
- **Phase 5 (JCEF Viewer):** JCEF out-of-process mode behavior may change in patch releases; monitor IJPL-186252 status before implementing. The React webview bridge adaptation needs hands-on spike to confirm `window.pluginBridge` protocol is compatible.
- **Phase 7 (Terminal):** Terminal API marked experimental in 2025.3; verify stability before relying on `TerminalSendTextBuilder` API surface.

Phases with well-documented, standard patterns (can skip research-phase):
- **Phase 0 (Scaffolding):** Fully documented in official SDK; `build.gradle.kts` reference in STACK.md is ready to copy.
- **Phase 1 (Core Layer):** Pure Kotlin I/O; no IDE-specific patterns needed.
- **Phase 2 (Lucene Indexer):** Lucene 9.x is mature; the only IntelliJ-specific concern (classloader switch) is fully documented in PITFALLS.md.
- **Phase 3 (Service Layer):** Coroutine scope and `PersistentStateComponent` patterns are officially documented and well-understood.
- **Phase 4 (Swing Tree):** `SimpleTreeStructure` + `AsyncTreeModel` pattern is stable and documented.
- **Phase 8 (Commands):** Standard `AnAction` registration patterns; no novel integration.

---

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH | All versions verified via official sources, Gradle Plugin Portal, Maven Central, JetBrains Platform forum |
| Features | HIGH | VSCode source is primary ground truth; competitive analysis confirmed by official VSCode Marketplace listings and GitHub issue tracker |
| Architecture | HIGH | Primary sources are IntelliJ Platform SDK official docs; all patterns verified against multiple releases |
| Pitfalls | HIGH | Most pitfalls sourced from official SDK docs, confirmed issue trackers (IJPL-186252, IJPL-157292), and JetBrains Platform blog |

**Overall confidence:** HIGH

### Gaps to Address

- **JCEF out-of-process behavior in 2025.3:** IJPL-186252 was reported against 2025.1. Whether it is fixed in 2025.3 is unconfirmed. Test explicitly against both modes during Phase 5; keep the VM option workaround documented regardless.
- **Terminal API stability:** `TerminalSendTextBuilder` and `TerminalToolWindowTabsManager` are marked experimental in 2025.3. Verify they remain stable before building Phase 7; have a fallback approach ready (copy session ID to clipboard + show modal with instructions).
- **`com.intellij.platform.images` availability:** Treat as needing verification in Phase 0. If unavailable in target IDEs, the JCEF resource serving strategy needs adjustment.
- **kotlinx-serialization 1.7.3 vs 1.8+:** 1.7.3 is confirmed compatible; 1.8.x availability confirmed but not tested against this platform bundle. Acceptable risk for v1.0; consider bumping to 1.8.x in v1.1 after platform compatibility is confirmed.

---

## Sources

### Primary (HIGH confidence)
- [IntelliJ Platform Gradle Plugin 2.x — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html)
- [Embedded Browser (JCEF) — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/embedded-browser-jcef.html)
- [Coroutine Scopes — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/coroutine-scopes.html)
- [Launching Coroutines — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/launching-coroutines.html)
- [Plugin Services — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/plugin-services.html)
- [Disposer and Disposable — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/disposers.html)
- [Threading Model — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/threading-model.html)
- [Persisting State of Components — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/persisting-state-of-components.html)
- [Action System — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/action-system.html)
- [IntelliJ Platform Gradle Plugin FAQ](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-faq.html)
- [Apache Lucene Core News — lucene.apache.org](https://lucene.apache.org/core/corenews.html)
- [agsoft claude-history-viewer — VSCode Marketplace](https://marketplace.visualstudio.com/items?itemName=agsoft.claude-history-viewer)
- [anthropics/claude-code Issue #394](https://github.com/anthropics/claude-code/issues/394)
- [Terminal Implementation Changes from v2025.2](https://platform.jetbrains.com/t/terminal-implementation-changes-from-v2025-2-of-intellij-based-ides/2264)
- [IntelliJ Platform 2025.3: What Plugin Developers Should Know](https://blog.jetbrains.com/platform/2025/11/intellij-platform-2025-3-what-plugin-developers-should-know/)
- [Changes in threading model in IntelliJ Platform 2025.1](https://platform.jetbrains.com/t/changes-in-threading-model-in-intellij-platform-2025-1/721)
- VSCode extension source: `/Users/ronen/Desktop/dev/personal/vscode-claude-code-manager/src/` (primary feature ground truth)
- PLAYBOOK.md and PROJECT.md (project-specific architecture decisions)

### Secondary (MEDIUM confidence)
- [Reworked Terminal API in 2025.3 — JetBrains Platform Forum](https://platform.jetbrains.com/t/reworked-terminal-api-is-available-in-2025-3/3159/1) — API marked experimental
- [Kotlin versions for 2025.3 — JetBrains Platform Forum](https://platform.jetbrains.com/t/kotlin-versions-for-2025-3/2789) — bundled Kotlin 2.2.20 confirmed
- [IJPL-186252 (JCEF out-of-process JBCefJSQuery NPE)](https://intellij-support.jetbrains.com/hc/en-us/community/posts/22030478079250) — community report of known issue
- [DEV.to: I Tested 4 Tools for Browsing Claude Code Session History](https://dev.to/gonewx/i-tested-4-tools-for-browsing-claude-code-session-history-17ie) — competitive analysis corroboration
- [Serving files from Resources for IntelliJ Plugin CEF Browser](https://timweiss.net/blog/2024-01-06-serving-files-from-resources-intellij-cef/) — JCEF resource serving pattern

---
*Research completed: 2026-03-12*
*Ready for roadmap: yes*
