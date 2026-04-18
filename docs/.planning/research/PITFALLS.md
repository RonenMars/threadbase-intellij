# Domain Pitfalls

**Domain:** IntelliJ Platform Plugin — JCEF + Lucene + Swing + Coroutines
**Project:** Claude History (intellij-claude-code-manager)
**Researched:** 2026-03-12
**Confidence:** HIGH (primary sources: official SDK docs, JetBrains Platform blog, confirmed issue trackers)

---

## Critical Pitfalls

Mistakes that cause crashes, memory leaks, or require rewrites.

---

### Pitfall 1: JCEF Out-of-Process Mode Breaks JBCefJSQuery

**What goes wrong:** In IntelliJ 2025.1+, JCEF runs out-of-process by default. `JBCefJSQuery.create()` fails with a `NullPointerException` ("Cannot read field 'objId' because 'robj' is null") when called, because the remote message router initializes asynchronously and may not be ready. Known as IJPL-186252.

**Why it happens:** The out-of-process JCEF architecture introduced in 2025.1 makes `CefMessageRouter` initialization asynchronous across process boundaries. `JBCefJSQuery` depends on this completing synchronously, which it no longer guarantees.

**Consequences:** The JS bridge between the React webview and the Kotlin host breaks entirely. Messages from `window.pluginBridge.postMessage(...)` never reach the Kotlin handler. The conversation viewer renders but cannot send data back to the plugin.

**Prevention:**
- Document the VM option workaround for affected users: `-Dide.browser.jcef.out-of-process.enabled=false`
- Wrap all `JBCefJSQuery` creation in a `try/catch` with a graceful fallback message
- Monitor IJPL-186252 and later patch releases for platform-level fix
- Test against 2025.1.x *and* 2025.3 — the issue may be fixed in newer patch releases

**Detection:** Plugin works fine during `runIde` (typically in-process) but fails for users on 2025.1. Search logs for `NullPointerException` at `JBCefJSQuery` or `CefMessageRouter`.

**Phase:** Phase 5 (JCEF WebView — Conversation Viewer)

---

### Pitfall 2: JBCefJSQuery and Custom JBCefClient Not Disposed

**What goes wrong:** `JBCefBrowser`, `JBCefClient`, and `JBCefJSQuery` all implement `JBCefDisposable`. If a custom client is created via `JBCefApp.createClient()`, it must be disposed explicitly. Forgetting to dispose them when the tool window closes causes the Chromium subprocess and associated resources to persist for the IDE session.

**Why it happens:** Implicit clients (created by `JBCefBrowser` constructor with no explicit client) are disposed automatically with the browser. Custom clients are not. Developers copy browser creation code without reading the disposal contract.

**Consequences:** Each forgotten `JBCefClient` retains a Chromium renderer process (~100MB RAM). Opening and closing the tool window repeatedly accumulates leaked clients. The IDE eventually runs out of memory or Chromium process handles.

**Prevention:**
- Never create a custom `JBCefClient` unless necessary; use the implicit client (constructor with no client argument)
- If a custom client is needed, register it with `Disposer.register(parentDisposable, jbCefClient)`
- Implement `Disposable` on the tool window panel and call `Disposer.dispose(browser)` in `dispose()`
- Remove all registered handlers in `JBCefClient.dispose()` (handlers added via `addXHandler` must be removed)

**Detection:** IDE memory usage climbs after repeated open/close cycles of the conversation viewer. Check with Memory Snapshot in IDE profiler; look for unreachable `CefBrowser` or `JBCefClient` instances.

**Phase:** Phase 5 and Phase 6 (both JCEF webview phases)

---

### Pitfall 3: Coroutine Scope Leaks via Wrong Scope Parent

**What goes wrong:** Launching coroutines from the project scope or application scope (instead of a service-injected scope) causes either project leaks or plugin class leaks.

**Why it happens:** Two common anti-patterns:
1. `project.coroutineScope.launch { ... }` inside a plugin service — when the plugin unloads, the project scope is still active, so plugin classes referenced in the coroutine lambda are pinned in memory
2. `GlobalScope.launch { ... }` — the launched coroutine is never tied to any lifecycle and can access disposed services

**Consequences:**
- After dynamic plugin reload, old plugin class instances remain loaded (plugin class leak)
- After project close, background tasks continue running against a disposed project (AlreadyDisposedException)
- Memory footprint grows with each plugin reload during development

**Prevention:**
- Declare `HistoryServiceImpl(private val project: Project, private val cs: CoroutineScope)` — the `cs` parameter is injected by the platform with a scope tied to the service's lifetime
- Never use `GlobalScope`, `project.coroutineScope`, or `application.coroutineScope` inside plugin code
- The injected scope is automatically cancelled on project close or plugin unload

**Detection:** After dynamic plugin reload, check for `ClassLoader leaks` warnings in the IDE's event log. `AlreadyDisposedException` on service access in a background thread indicates a leaked scope.

**Phase:** Phase 3 (Service Layer)

---

### Pitfall 4: StructureTreeModel/AsyncTreeModel Updated From EDT

**What goes wrong:** Calling `StructureTreeModel.invalidate()` or `model.invalidate()` directly from the EDT with data computed on a background thread causes `IllegalStateException: StructureTreeModel is used from unexpected thread` or silent corruption.

**Why it happens:** `AsyncTreeModel` is designed to bridge background data loading to EDT rendering. `StructureTreeModel` enforces that its background invoker is not the EDT. When developers call `rebuild()` from within a `launch(Dispatchers.Main)` block or from a Swing event listener, they violate this contract.

**Consequences:** Tree either crashes with an `IllegalStateException`, silently shows stale data, or exhibits thread-safety violations that are intermittent and hard to reproduce.

**Prevention:**
- Always call `StructureTreeModel.invalidate()` from the background thread that computed the new data
- Use `withContext(Dispatchers.Default) { treeModel.invalidate() }` not `withContext(Dispatchers.Main) { treeModel.invalidate() }`
- The Swing component update (selecting nodes, setting visible) goes on EDT; the model invalidation does not

**Detection:** `IllegalStateException: StructureTreeModel is used from unexpected thread` in the IDE's event log. Background invoker assertions fire immediately.

**Phase:** Phase 4 (Tree UI)

---

### Pitfall 5: Lucene Codec SPI Not Found (ClassLoader Isolation)

**What goes wrong:** Lucene uses Java's `ServiceLoader` to discover codec implementations (e.g., `Lucene99Codec`, `Lucene99PostingsFormat`). In the plugin classloader context, `ServiceLoader` uses the thread's context classloader, which is the platform classloader, not the plugin's classloader. Result: `ServiceConfigurationError` or `NoClassDefFoundError` for Lucene codec classes at index creation time.

**Why it happens:** Each IntelliJ plugin has its own classloader. When Lucene calls `ServiceLoader.load(PostingsFormat.class)`, Java searches `META-INF/services/` using the context classloader. The platform classloader does not know about the plugin's bundled Lucene JARs.

**Consequences:** `IndexWriter` construction fails with an opaque error. The entire search indexer is non-functional.

**Prevention:**
- Wrap Lucene initialization in a context classloader switch:
  ```kotlin
  val originalClassLoader = Thread.currentThread().contextClassLoader
  try {
      Thread.currentThread().contextClassLoader = ConversationIndexer::class.java.classLoader
      writer = IndexWriter(directory, config)
      searcherManager = SearcherManager(writer, true, true, SearcherFactory())
  } finally {
      Thread.currentThread().contextClassLoader = originalClassLoader
  }
  ```
- Apply this pattern only at initialization (construction of `IndexWriter`/`SearcherManager`), not on every search call
- Note: IntelliJ bundles its own older Lucene version internally; the plugin classloader isolation prevents conflicts, but the ServiceLoader fix is still required

**Detection:** `ServiceConfigurationError: org.apache.lucene.codecs.PostingsFormat` or `NoClassDefFoundError: Lucene99Codec` in stack traces during `ConversationIndexer.initialize()`.

**Phase:** Phase 2 (Search Engine)

---

### Pitfall 6: SwingUtilities.invokeLater for Write Operations (2025.1+ Threading Change)

**What goes wrong:** In IntelliJ 2025.1+, `SwingUtilities.invokeLater` and `SwingUtilities.invokeAndWait` no longer implicitly acquire the Write-Intent lock. Code that previously worked when scheduled via `SwingUtilities.invokeLater` may now throw `Write-Intent lock is not held` or corrupt the data model.

**Why it happens:** The platform changed the threading model: only `Application.invokeLater()` acquires the Write-Intent lock implicitly. `SwingUtilities.invokeLater` is pure Swing and does not participate in IntelliJ's locking protocol.

**Consequences:** Sporadic write-intent assertion failures on 2025.1+ that did not exist on earlier versions. Hard to reproduce because timing-dependent.

**Prevention:**
- Never use `SwingUtilities.invokeLater` or `SwingUtilities.invokeAndWait` in plugin code; always use `ApplicationManager.getApplication().invokeLater()`
- Use coroutine dispatchers instead: `withContext(Dispatchers.Main) { ... }` dispatches to `Application.invokeLater` under the hood in the IntelliJ coroutine setup
- For UI-only operations with no platform data access, `SwingUtilities.invokeLater` is still acceptable but is a maintenance risk

**Detection:** `Assertion failed: Write-Intent lock must be held` errors in the IDE event log on 2025.1+. Tests that pass on 2024.3 fail on 2025.1 targets.

**Phase:** Phases 3, 4, 5 (any code that updates UI from background threads)

---

### Pitfall 7: AnAction.update() Performs Slow Operations on EDT

**What goes wrong:** `AnAction.update()` is called frequently to update action enabled/disabled state. Performing any I/O, service calls, or non-trivial logic in `update()` without overriding `getActionUpdateThread()` to return `BGT` causes UI freezes and `SlowOperations` assertions.

**Why it happens:** The platform calls `update()` on the EDT by default (for backward compatibility). With `ActionUpdateThread.OLD_EDT` deprecated and `SlowOperations.assertSlowOperationsAreAllowed` actively enforced, any slow code in `update()` on EDT is now detected and reported as a freeze.

**Consequences:** Toolbar becomes slow, IDE shows "frozen" state, and in newer platform versions the assertion fires visibly in the event log.

**Prevention:**
- Override `getActionUpdateThread()` to return `ActionUpdateThread.BGT` for all custom `AnAction` implementations
- In `update()`, only check things available without locks: `e.presentation.isEnabled = e.project != null`
- Never read files, call `HistoryService.getAllMeta()`, or access Lucene in `update()`

**Detection:** `SlowOperations` assertion in the event log. IDE feels sluggish when context menus or toolbars are shown.

**Phase:** Phase 8 (Commands, Menus, Keybindings)

---

## Moderate Pitfalls

Mistakes that cause incorrect behavior or degrade user experience.

---

### Pitfall 8: Disposable Hierarchy Misconfiguration ("Already Disposed")

**What goes wrong:** Registering a `JBCefBrowser`, `CoroutineScope`, or listener with `Project` or `Application` as the parent disposable causes them to persist after plugin unload. Conversely, registering UI components with a too-short-lived parent causes premature disposal and `AlreadyDisposedException` at runtime.

**Why it happens:** Developers reach for `project` as a convenient disposable parent without considering that project-level scope outlives dynamic plugin reloads.

**Consequences:**
- Too long-lived parent: memory leaks, plugin classes pinned after reload
- Too short-lived parent: `AlreadyDisposedException` when the user reopens the tool window

**Prevention:**
- Use the service itself (`HistoryServiceImpl implements Disposable`) as the disposable parent for JCEF browsers and Lucene resources
- For UI components within a tool window, use `toolWindow.contentManager.addContent(content)` and let the content's disposable manage children
- Never pass raw `project` or `application` as a parent for short-lived UI resources

**Detection:** `AlreadyDisposedException: Container is already disposed` in the event log. Alternatively, memory profiler shows plugin classes present after dynamic reload.

**Phase:** Phases 3, 5, 6

---

### Pitfall 9: PersistentStateComponent State Class Has Non-Serializable Fields

**What goes wrong:** The `State` class nested inside `HistorySettings` is serialized to XML by the platform. If any public field or `@JvmField` is a non-serializable type (e.g., a `Path`, `List<ConversationMeta>`, or Kotlin object), the serializer silently fails or throws `Unable to serialize state`.

**Why it happens:** The platform serializer expects a "bean" state class with primitive fields (`String`, `Int`, `Boolean`, `List<String>`). Developers add convenience fields that are complex objects.

**Consequences:** User preferences silently not persisted across restarts. Or, on startup, the state fails to deserialize and the plugin crashes with `XmlSerializer` exceptions.

**Prevention:**
- State class fields must be `String`, `Int`, `Long`, `Boolean`, `List<String>`, or similarly primitive-ish types
- Mark any non-persistable fields with `@Transient`
- Use `SimplePersistentStateComponent<State>` with `BaseState()` — this is the modern API that gives type-safe delegation (`var sortBy by string("lastModified")`)
- Test state round-trip in a `BasePlatformTestCase` test

**Detection:** Settings not saved after IDE restart. `XmlSerializer` exceptions or silent serialization warnings in the IDE log.

**Phase:** Phase 3 (Service Layer & Persistent State)

---

### Pitfall 10: IntelliJ Platform Gradle Plugin 2.x — intellijIdeaCommunity() Removed for 2025.3+

**What goes wrong:** The `intellijIdeaCommunity("2025.3")` helper was removed. Using it with plugin version 2.x and a 2025.3 target produces `Artifact 'IC-2025.3' not found`. The project does not build.

**Why it happens:** Starting with 2025.3, IntelliJ IDEA CE and UE are distributed as a unified platform. The old community/ultimate split no longer exists.

**Consequences:** CI breaks for any project targeting 2025.3 that hasn't migrated. PLAYBOOK.md uses `webstorm("2025.3")` (not `intellijIdeaCommunity`), so this is only relevant if the build configuration is later expanded.

**Prevention:**
- Use `webstorm("2025.3")` for the primary target (already correct in PLAYBOOK.md)
- If adding IDEA as a secondary test target, use `intellijIdea("2025.3")` (not `intellijIdeaCommunity`)
- Require IntelliJ Platform Gradle Plugin 2.10.4 or later for 2025.3 targets

**Detection:** Gradle sync fails with `Artifact 'IC-2025.3...' not found`.

**Phase:** Phase 0 (Scaffolding)

---

### Pitfall 11: Terminal API — Casting to Concrete Implementation Classes

**What goes wrong:** Code that casts `TerminalWidget` to `JBTerminalWidget` or `ShellTerminalWidget` fails with `ClassCastException` on 2025.2+ because these implementation classes are for the classic terminal only. The Reworked Terminal (default since 2025.2) uses a different implementation hierarchy.

**Why it happens:** Old examples and tutorials show the cast pattern because the `TerminalWidget` interface historically had limited API. Developers needing to send commands would cast to the concrete class.

**Consequences:** `ClassCastException` at runtime on any IDE version 2025.2+. The plugin's terminal integration completely breaks.

**Prevention:**
- Use only `TerminalWidget` interface methods
- Send commands via `TerminalWidget.sendCommandToExecute(command)` — this is the cross-implementation API
- Never cast to `JBTerminalWidget`, `ShellTerminalWidget`, or any `com.intellij.terminal.*` implementation class
- Note: the Reworked Terminal API stabilized in 2025.3; for the target range (2025.3+), use only the stable interface

**Detection:** `ClassCastException: ShellTerminalWidget cannot be cast to JBTerminalWidget` in the IDE event log when the user opens a terminal for "Resume Session".

**Phase:** Phase 7 (Terminal Integration)

---

### Pitfall 12: IntelliJ Platform Gradle Plugin 2.x — Missing opentest4j for JUnit5 Tests

**What goes wrong:** Adding `testFramework(TestFrameworkType.Platform)` and `testFramework(TestFrameworkType.JUnit5)` does not automatically include `opentest4j`. Tests fail at runtime with `NoClassDefFoundError: org/opentest4j/AssertionFailedError` even though `junit-jupiter` is listed as a dependency.

**Why it happens:** The platform test framework JARs do not declare `opentest4j` as a transitive dependency. This is a known gap documented in the Gradle plugin FAQ (IJPL-157292, IJPL-159134).

**Consequences:** All JUnit5 tests fail immediately before any test logic runs.

**Prevention:**
- Add explicitly to `build.gradle.kts`:
  ```kotlin
  testRuntimeOnly("org.opentest4j:opentest4j:1.3.0")
  testRuntimeOnly("junit:junit:4.13.2")  // required for JUnit Vintage engine bridge
  ```
- These are test-scope only and do not affect the distributed plugin JAR

**Detection:** Test run immediately fails with `NoClassDefFoundError: org/opentest4j/AssertionFailedError` before any test method executes.

**Phase:** Phase 0 (Scaffolding) and Phase 9 (Testing)

---

### Pitfall 13: postStartupActivity Performing Heavy I/O Synchronously

**What goes wrong:** Implementing `ProjectActivity.execute()` and immediately scanning all JSONL files from `~/.claude/projects/` blocks project opening for seconds. The IDE shows as frozen during project load.

**Why it happens:** `ProjectActivity` runs as a suspending coroutine, but developers write it as a sequential scan without yielding. Scanning thousands of files takes 1–3 seconds.

**Consequences:** Every project open is visibly slow. Users file complaints about the plugin degrading IDE startup.

**Prevention:**
- In `HistoryStartupActivity.execute()`, only pre-warm the `ProfileManager` (reads one small JSON config file) — defer the full JSONL scan
- Trigger the scan lazily on first tool window open via `HistoryToolWindowFactory.createToolWindowContent()`
- Show a "Loading..." placeholder in the tree while indexing runs in the background

**Detection:** IDE startup profiler shows `HistoryStartupActivity` taking >100ms. Measureable in `./gradlew runIde` with startup profiling enabled.

**Phase:** Phase 3 (Service Layer) and Phase 6 when StartupActivity is introduced

---

## Minor Pitfalls

Mistakes that cause subtle bugs or developer friction.

---

### Pitfall 14: plugin.xml Declares Dependency on com.intellij.platform.images as <depends>

**What goes wrong:** The `<depends>com.intellij.platform.images</depends>` declaration is used for JCEF resource serving. However, `com.intellij.platform.images` may not be available in all JetBrains IDEs (e.g., certain headless builds) or its ID may change across platform versions. Treating it as a hard dependency causes the plugin to fail to load in those environments.

**Why it happens:** The PLAYBOOK.md lists it as a hard `<depends>`, but this plugin is only needed for image/resource serving support and is optional infrastructure.

**Consequences:** Plugin fails to load with "Requires plugin: com.intellij.platform.images" in environments where it's not present.

**Prevention:**
- Verify at Phase 0 whether `com.intellij.platform.images` is actually needed for JCEF resource serving in the target IDE versions
- If optional, use `<depends optional="true" config-file="plugin-images.xml">com.intellij.platform.images</depends>` with a separate extension XML
- Test on a minimal IntelliJ IDEA Community install to confirm availability

**Detection:** Plugin fails to load with dependency resolution error on certain IDE variants.

**Phase:** Phase 0 (Scaffolding)

---

### Pitfall 15: Light Tests Sharing Mutable Service State

**What goes wrong:** `BasePlatformTestCase` (light tests) reuses the same project instance across tests in a test class. If `HistoryServiceImpl` is accessed in one test and modifies internal state (e.g., `allMeta` list), the next test inherits that state.

**Why it happens:** Light test project reuse is a performance optimization. Developers writing stateful service tests expect isolation between tests.

**Consequences:** Test order-dependent failures. Tests pass in isolation but fail when run as a suite.

**Prevention:**
- Call `HistoryService.getInstance(project).refresh()` in `setUp()` for any test that depends on a clean state
- Keep `core/` unit tests (Scanner, Indexer, Filters) as pure JUnit5 tests with no IDE context — these get full isolation for free
- Reserve `BasePlatformTestCase` tests for integration tests that need the actual IntelliJ project/service infrastructure

**Detection:** Tests pass individually but fail when run with `./gradlew test`. Failure points differ by test execution order.

**Phase:** Phase 9 (Testing)

---

### Pitfall 16: Modality State Not Set When Launching Coroutines That Touch UI

**What goes wrong:** A coroutine launched without an explicit `ModalityState` context element performs a `withContext(Dispatchers.Main)` switch during a modal dialog. The UI update is queued but not executed until the dialog closes, appearing as a "frozen" update.

**Why it happens:** `Dispatchers.Main` in IntelliJ uses `ModalityState.defaultModalityState()` unless explicitly overridden. During a modal dialog, the "default" state may not match the current modality.

**Consequences:** Progress indicators or tree updates appearing to "lag" by one user interaction after a modal dialog was shown.

**Prevention:**
- When launching a coroutine that will later update the UI, capture modality at launch time:
  ```kotlin
  cs.launch(ModalityState.current().asContextElement()) {
      val data = withContext(Dispatchers.IO) { loadData() }
      withContext(Dispatchers.Main) { tree.model.invalidate() }
  }
  ```
- This ensures the UI update runs under the same modality state that was active when the work began

**Detection:** Tree or panel fails to update after operations that involve progress dialogs. Update appears after the next user interaction.

**Phase:** Phase 4 (Tree UI) and Phase 5 (JCEF)

---

### Pitfall 17: @Storage Annotation Used at Top Level in 2025.3+

**What goes wrong:** Using `@Storage` as a standalone annotation rather than nested inside `@State.storages` compiles without error but is now rejected at runtime in IntelliJ Platform 2025.3+.

**Why it happens:** Older docs and examples showed `@Storage` used directly. The API restriction was tightened in 2025.3.

**Consequences:** Plugin fails to persist state with a cryptic serialization error on 2025.3.

**Prevention:**
- Always use the nested form:
  ```kotlin
  @State(
      name = "ClaudeHistorySettings",
      storages = [Storage(StoragePathMacros.WORKSPACE_FILE)]
  )
  ```
  This is already the correct form in the PLAYBOOK.md.

**Detection:** State not persisted and/or exceptions logged during `loadState()` on 2025.3+.

**Phase:** Phase 3 (Service Layer)

---

## Phase-Specific Warning Summary

| Phase | Topic | Likely Pitfall | Mitigation |
|-------|-------|---------------|------------|
| Phase 0 | Gradle build setup | Missing `opentest4j` for JUnit5 | Add `opentest4j:1.3.0` + `junit:4.13.2` to `testRuntimeOnly` |
| Phase 0 | Gradle 2025.3 target | `intellijIdeaCommunity()` removed | Use `webstorm()` or `intellijIdea()` per version |
| Phase 0 | plugin.xml | Hard `<depends>` on optional bundled plugins | Verify availability; use optional depends with config-file |
| Phase 2 | Lucene initialization | ServiceLoader cannot find codec SPI | Wrap `IndexWriter` construction with context classloader switch |
| Phase 3 | Service scope | `GlobalScope` or project scope coroutine leaks | Inject `CoroutineScope` via constructor; never use GlobalScope |
| Phase 3 | State persistence | Non-serializable fields in State class | Use only primitive-ish types; mark others `@Transient` |
| Phase 3 | Startup activity | Heavy I/O in `postStartupActivity` | Defer JSONL scan to first tool window open |
| Phase 4 | Swing tree threading | `StructureTreeModel.invalidate()` called from EDT | Invalidate from background thread, not `Dispatchers.Main` |
| Phase 4 | Tree UI coroutines | Missing `ModalityState` context element | Capture modality at coroutine launch time |
| Phase 5 | JCEF 2025.1 | `JBCefJSQuery` NPE in out-of-process mode | Handle IJPL-186252; document VM option fallback |
| Phase 5 | JCEF disposal | Custom `JBCefClient` not disposed | Use implicit client; if custom, register with Disposer |
| Phase 6 | JCEF disposal | Second browser also not disposed | Apply same disposal pattern as Phase 5 |
| Phase 7 | Terminal casting | Cast to `JBTerminalWidget` / `ShellTerminalWidget` | Use only `TerminalWidget` interface methods |
| Phase 8 | Actions | `AnAction.update()` slow operations on EDT | Return `ActionUpdateThread.BGT`; keep update() trivial |
| Phase 9 | Tests | Light test shared mutable state | Reset service state in `setUp()`; keep core tests pure JUnit5 |

---

## Sources

- [Embedded Browser (JCEF) — IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/embedded-browser-jcef.html) — HIGH confidence
- [Coroutine Scopes — IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/coroutine-scopes.html) — HIGH confidence
- [Launching Coroutines — IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/launching-coroutines.html) — HIGH confidence
- [Coroutine Tips and Tricks — IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/coroutine-tips-and-tricks.html) — HIGH confidence
- [Threading Model — IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/threading-model.html) — HIGH confidence
- [Changes in threading model in IntelliJ Platform 2025.1](https://platform.jetbrains.com/t/changes-in-threading-model-in-intellij-platform-2025-1/721) — HIGH confidence
- [Disposer and Disposable — IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/disposers.html) — HIGH confidence
- [Plugin Class Loaders — IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/plugin-class-loaders.html) — HIGH confidence
- [IntelliJ Platform Gradle Plugin FAQ](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin-faq.html) — HIGH confidence (opentest4j issue IJPL-157292 documented)
- [Terminal Implementation Changes from v2025.2](https://platform.jetbrains.com/t/terminal-implementation-changes-from-v2025-2-of-intellij-based-ides/2264) — HIGH confidence
- [Reworked Terminal API in 2025.3](https://platform.jetbrains.com/t/reworked-terminal-api-is-available-in-2025-3/3159) — HIGH confidence
- [IntelliJ Platform 2025.3: What Plugin Developers Should Know](https://blog.jetbrains.com/platform/2025/11/intellij-platform-2025-3-what-plugin-developers-should-know/) — HIGH confidence
- [Persisting State of Components — IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/persisting-state-of-components.html) — HIGH confidence
- [IJPL-186252 (JCEF out-of-process JBCefJSQuery NPE)](https://intellij-support.jetbrains.com/hc/en-us/community/posts/22030478079250) — MEDIUM confidence (community report, known issue)
- [Light and Heavy Tests — IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/light-and-heavy-tests.html) — HIGH confidence
- [Action System — IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/action-system.html) — HIGH confidence
