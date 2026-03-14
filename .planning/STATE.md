---
gsd_state_version: 1.0
milestone: v1.1
milestone_name: milestone
status: executing
stopped_at: Completed 07-02-PLAN.md
last_updated: "2026-03-14T16:55:07.288Z"
last_activity: "2026-03-13 — Completed 03-01 (Service layer: PersistentStateComponent + project service + startup activity + plugin.xml registrations)"
progress:
  total_phases: 11
  completed_phases: 8
  total_plans: 22
  completed_plans: 22
  percent: 89
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-03-12)

**Core value:** Developers using Claude Code in JetBrains IDEs can instantly find, view, and resume any past conversation without leaving their IDE.
**Current focus:** Phase 0 — Scaffolding

## Current Position

Phase: 3 of 10 (Service Layer) — Plan 1 of 2 complete
Plan: 1 of 2 in current phase (03-01 complete)
Status: Phase 3 In Progress — HistorySettings + HistoryService + HistoryStartupActivity wired into IntelliJ DI (SVCL-01..SVCL-06)
Last activity: 2026-03-13 — Completed 03-01 (Service layer: PersistentStateComponent + project service + startup activity + plugin.xml registrations)

Progress: [█████████░] 89% (Phase 0 complete + Phase 1 complete + Phase 2 complete + Phase 3 Plan 1 complete)

## Performance Metrics

**Velocity:**
- Total plans completed: 2
- Average duration: 34min
- Total execution time: 1.14 hours

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| 00-scaffolding | 2 completed | 68min | 34min |
| Phase 00-scaffolding P01 | 52min | 3 tasks | 13 files |
| Phase 00-scaffolding P02 | 16min | 2 tasks | 6 files |
| Phase 01-core-layer P01 | 2min | 2 tasks | 2 files |
| Phase 01-core-layer P02 | 3min | 3 tasks | 3 files |
| Phase 01-core-layer P03 | 4min | 3 tasks | 7 files |
| Phase 02-search-engine P01 | 2min | 2 tasks | 4 files |
| Phase 02-search-engine P02 | 2min | 2 tasks | 1 files |

**Recent Trend:**
- Last 5 plans: 2min, 3min, 4min, 2min, 2min
- Trend: Consistent fast execution on pure-Kotlin core tasks

*Updated after each plan completion*
| Phase 03-service-layer P01 | 2 | 3 tasks | 4 files |
| Phase 03-service-layer P02 | 3min | 2 tasks | 1 files |
| Phase 04-tree-ui P01 | 13min | 2 tasks | 5 files |
| Phase 04-tree-ui P02 | 6 | 3 tasks | 3 files |
| Phase 05-jcef-viewer P00 | 10 | 2 tasks | 14 files |
| Phase 05-jcef-viewer P02 | 4 | 2 tasks | 8 files |
| Phase 05-jcef-viewer P01 | 20 | 2 tasks | 9 files |
| Phase 06-folder-panel P00 | 2 | 2 tasks | 2 files |
| Phase 06-folder-panel P02 | 4 | 2 tasks | 4 files |
| Phase 06-folder-panel P01 | 4 | 2 tasks | 8 files |
| Phase 07-terminal P00 | 1 | 1 tasks | 1 files |
| Phase 07-terminal P01 | 11 | 2 tasks | 2 files |
| Phase 07-terminal P02 | 4 | 2 tasks | 2 files |
| Phase 07-terminal P02 | 15 | 3 tasks | 4 files |

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- ADR-001: Pure Kotlin core (no Node.js subprocess) — ~2K LOC, direct port, avoids runtime dep
- ADR-002: Lucene 9.x (not 10.x) — Panama FFI conflicts with plugin classloader on 10.x
- ADR-003: JCEF + React webview — reuses ~800 LOC from VSCode extension; JCEF is the only option since JavaFX removed in 2025.1
- ADR-004: Swing tree for sidebar — native IntelliJ look; JCEF only where HTML rendering is required
- Stack correction: Kotlin 2.1.21 (not 1.9.25), Lucene 9.12.3 (not 9.12.1), coroutines must NOT be `implementation`
- [Phase 00-scaffolding]: Gradle 9.4.0 required for IntelliJ Platform Gradle Plugin 2.12.0 (not 8.x as STACK.md stated)
- [Phase 00-scaffolding]: instrumentationTools() removed in plugin 2.12.0 — instrumentation now automatic
- [Phase 00-scaffolding]: Use JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home for all Gradle — Kotlin 2.1.21 fails on Java 25 version strings
- [Phase 00-scaffolding P02]: junit:junit must be testImplementation (not testRuntimeOnly) — BasePlatformTestCase extends TestCase at compile time
- [Phase 00-scaffolding P02]: Gradle 9 requires junit-platform-launcher explicitly on testRuntimeClasspath
- [Phase 00-scaffolding P02]: junit-vintage-engine required to run JUnit 4 (BasePlatformTestCase) tests via useJUnitPlatform()
- [Phase 00-scaffolding P02]: Exclude kotlinx-coroutines from MockK deps — IntelliJ Platform 2025.3 bundles patched coroutines with IntelliJ-specific methods not in Maven Central
- [Phase 01-core-layer P01]: ContentBlock sealed class uses @SerialName on each subclass for JSONL type discriminator ("text", "tool_use", "tool_result")
- [Phase 01-core-layer P01]: MessageRole enum values are lowercase (user/assistant) with @SerialName to match JSONL format
- [Phase 01-core-layer P02]: LRU cache via java.util.LinkedHashMap with removeEldestEntry — avoids IntelliJ utility classes per ADR-001
- [Phase 01-core-layer P02]: decodeProjectName is public (not private) to enable direct unit testing without reflection
- [Phase 01-core-layer P02]: scanAllMeta clears both caches at start of each scan to ensure consistent results
- [Phase 01-core-layer P03]: DEFAULT_PROFILE is a top-level val (not inside the object) for easy test access and companion-free access
- [Phase 01-core-layer P03]: ExportContent and FilterOptions defined in their respective packages (export/, filters/) not model/ — formatter/filter-specific types
- [Phase 01-core-layer P03]: Timestamp sort for RECENT/OLDEST uses string comparison (ISO-8601 lexicographic order is correct, avoids Instant parsing overhead)
- [Phase 02-search-engine P01]: Context classloader switch (Thread.currentThread().contextClassLoader = this::class.java.classLoader) wraps IndexWriter construction — required because Lucene 9.x ServiceLoader.load(Codec.class) fails under IntelliJ's plugin classloader
- [Phase 02-search-engine P01]: Empty query returns emptyList() immediately in search() — blank input shows nothing, not all documents (SRCH-04)
- [Phase 02-search-engine P01]: model field on ConversationMeta is String? = null with default — backward compatible, populated from first assistant message JSONL entry
- [Phase 02-search-engine]: StandardAnalyzer tokenizes hyphenated strings — use single-word unique test terms in Lucene field tests
- [Phase 02-search-engine]: SRCH-06 classloader switch tested implicitly via initialize() not throwing; full plugin classloader test deferred to Phase 9 BasePlatformTestCase
- [Phase 03-service-layer]: HistoryService constructor takes (Project, CoroutineScope) — IntelliJ 2025.3 auto-injects CoroutineScope for project services
- [Phase 03-service-layer]: ensureInitialized() uses Mutex not @Synchronized — coroutine-safe, non-blocking, works with suspend functions
- [Phase 03-service-layer]: HistoryStartupActivity uses ProjectActivity (suspend-based) not deprecated StartupActivity — runs in background coroutine by platform
- [Phase 03-service-layer]: Tests verify laziness by calling getAllMeta() before ensureInitialized() — empty list proves JSONL scan is deferred
- [Phase 03-service-layer]: HistorySettings state is reset to defaults after SVCL-03 test to avoid cross-test pollution in BasePlatformTestCase
- [Phase 04-tree-ui]: CachingSimpleNode/SimpleNode/SimpleTreeStructure are in com.intellij.ui.treeStructure (not com.intellij.ide.util.treeView as the plan stated)
- [Phase 04-tree-ui]: PresentationData from com.intellij.ide.projectView; tooltip set via Kotlin property (presentation.tooltip = ...)
- [Phase 04-tree-ui]: PathSegmentNode.getChildNodes() added as public accessor since buildChildren() is protected — used by ConversationTreeStructure.compactTree()
- [Phase 04-tree-ui]: TreeStructureTest uses BasePlatformTestCase because CachingSimpleNode constructor requires IntelliJ platform initialization
- [Phase 04-tree-ui]: PopupHandler is in com.intellij.ui.PopupHandler (not com.intellij.ui.popup.PopupHandler)
- [Phase 04-tree-ui]: Kotlin val property generates JVM getter (getTree()); explicit fun getTree() causes JVM signature clash — rename method to avoid
- [Phase 04-tree-ui]: SearchTextField used as Swing component (not AnAction) for inline search in BorderLayout.NORTH with 300ms debounce Timer
- [Phase 05-jcef-viewer]: Lazy pluginBridge adapter: window.pluginBridge read at call time (not module load) — Kotlin injects it in onLoadEnd() after React mounts, so eager capture always sees undefined
- [Phase 05-jcef-viewer]: window.__pluginMessageCallback registration in bridge.onMessage() — Kotlin calls this directly after onLoadEnd injection; eliminates second postMessage round-trip for Kotlin-to-React messaging
- [Phase 05-jcef-viewer]: Vite fixed output names (assets/main.js) required for Kotlin resource handler — dynamic hashed names would break path registration in Plan 05-01
- [Phase 05-jcef-viewer]: ToolCallCard created in Task 1 commit (not Task 2) — MessageCard imports it; plan task split was logical grouping not hard dependency boundary
- [Phase 05-jcef-viewer]: index.css imported in App.tsx (not main.tsx) — equivalent effect, avoids double import
- [Phase 05-jcef-viewer]: Vite extracts CSS to assets/index.css separately from main.js — Kotlin resource handler serves assets/ directory so both are served correctly
- [Phase 05-jcef-viewer]: JBCefStreamResourceHandler wraps in CefResourceRequestHandlerAdapter: implements CefResourceHandler (not CefResourceRequestHandler) — return from getResourceHandler() inside adapter
- [Phase 05-jcef-viewer]: ConversationFileEditor extends UserDataHolderBase to satisfy FileEditor's UserDataHolder contract without manual getUserData/putUserData implementation
- [Phase 06-folder-panel]: Test stubs reference no production classes — inline helper functions replicate predicates so tests compile before Wave 1 implementation exists
- [Phase 06-folder-panel]: FolderListEditorProviderTest uses PlainTextFileType.INSTANCE as placeholder for FolderListFileType; Wave 1 tests will swap in real type
- [Phase 06-folder-panel]: FolderListView sends bridge.postMessage('ready') itself (not App.tsx) to avoid race condition where Kotlin responds before the component's onMessage handler is registered
- [Phase 06-folder-panel]: URL-param routing via getViewParam() in App.tsx keeps single Vite bundle with zero config changes needed
- [Phase 06-folder-panel]: FolderListFileEditor created in Task 1 commit — required for FolderListEditorProvider.createEditor() to compile
- [Phase 06-folder-panel]: TerminalManager.isSessionActive() stub added returning false — FolderListWebViewPanel FLDR-03 dependency; Phase 7 will implement
- [Phase 06-folder-panel]: FolderListEntry wrapper @Serializable data class adds isActive: Boolean to JSON payload without modifying ConversationMeta
- [Phase 06-folder-panel]: LightVirtualFile content stores folderPath string — read back in createEditor() via (file as? LightVirtualFile)?.content
- [Phase 07-terminal]: Wave 0 uses local buildCmd helper (not TerminalManager directly) so TERM-02/04 tests compile and pass before Wave 1 adds buildResumeCommand
- [Phase 07-terminal]: Dispatchers.EDT requires import com.intellij.openapi.application.EDT — confirmed available in IntelliJ 2025.3
- [Phase 07-terminal]: buildResumeCommand is internal (not private) so tests can call it directly from same module
- [Phase 07-terminal]: activeSessions ConcurrentHashMap updated after sendCommandToExecute to reflect actual successful command delivery
- [Phase 07-terminal]: node.meta.account.takeIf { it.isNotBlank() } converts non-nullable String to String? for resumeSession account param
- [Phase 07-terminal]: continueChat wraps TerminalManager call in scope.launch because getAllMeta() is suspend
- [Phase 07-terminal]: --account flag removed from buildResumeCommand: not a valid claude CLI option (discovered in smoke test)
- [Phase 07-terminal]: continueChat wraps TerminalManager call in scope.launch because getAllMeta() is suspend

### Pending Todos

None yet.

### Blockers/Concerns

- JCEF out-of-process NPE (IJPL-186252): unknown if fixed in 2025.3 — must test both modes in Phase 5
- Terminal API (`TerminalSendTextBuilder`) marked experimental in 2025.3 — verify stability before Phase 7; fallback approach: copy session ID to clipboard + modal
- `com.intellij.platform.images` declared as optional depends (Pitfall 14 applied in Phase 0)

## Session Continuity

Last session: 2026-03-14T16:55:07.286Z
Stopped at: Completed 07-02-PLAN.md
Resume file: None
