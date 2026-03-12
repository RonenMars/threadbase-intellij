# Architecture Patterns

**Domain:** IntelliJ Platform plugin — hybrid UI (JCEF + Swing) with Lucene search
**Researched:** 2026-03-12
**Overall confidence:** HIGH (primary sources: IntelliJ Platform SDK docs, verified against PLAYBOOK.md decisions)

---

## Recommended Architecture

### Layer Diagram

```
┌───────────────────────────────────────────────────────────────┐
│                     UI Layer (EDT)                            │
│                                                               │
│  ┌─────────────────────┐    ┌───────────────────────────────┐ │
│  │   ToolWindow (Swing) │    │   Editor Tabs (JCEF)          │ │
│  │                     │    │                               │ │
│  │  ClaudeHistory-     │    │  ConversationFileEditor       │ │
│  │  ToolWindowFactory  │    │    └── ConversationWebView-   │ │
│  │    └── Tree (Swing) │    │          Panel                │ │
│  │    └── Toolbar      │    │    └── FolderListWebView-     │ │
│  │    └── SpeedSearch  │    │          Panel                │ │
│  └──────────┬──────────┘    └──────────────┬────────────────┘ │
│             │                              │                  │
│             │   project.service<CoroutineScope>().launch {}   │
│             │   withContext(Dispatchers.EDT) { ... }          │
└─────────────┼──────────────────────────────┼──────────────────┘
              │                              │
              │   service<HistoryService>()  │
              ▼                              ▼
┌───────────────────────────────────────────────────────────────┐
│                  Service Layer (Background)                    │
│                                                               │
│  ┌──────────────────────────────────────────────────────────┐ │
│  │  HistoryService (Project-Level, @Service.Level.PROJECT)  │ │
│  │  — owns: scanner, indexer, export                        │ │
│  │  — receives: Project + CoroutineScope via constructor    │ │
│  │  — implements: Disposable                                │ │
│  └──────────┬──────────────────────────┬────────────────────┘ │
│             │                          │                      │
│  ┌──────────▼──────┐      ┌────────────▼────────┐            │
│  │  ProfileManager  │      │   HistorySettings    │            │
│  │  (App-Level)     │      │   (Project-Level)    │            │
│  │  @Service.APP    │      │   @State(WORKSPACE)  │            │
│  └──────────┬───────┘      └─────────────────────┘            │
│             │                                                 │
└─────────────┼───────────────────────────────────────────────-─┘
              │   getConfigDirs()
              ▼
┌───────────────────────────────────────────────────────────────┐
│                  Core Layer (Pure Kotlin, no IDE deps)         │
│                                                               │
│  ┌──────────────┐  ┌──────────────┐  ┌─────────────────────┐  │
│  │ Conversation  │  │ Conversation  │  │  ExportFormatter   │  │
│  │ Scanner       │  │ Indexer       │  │  ConversationFilter│  │
│  │ (JSONL I/O)   │  │ (Lucene 9.x)  │  │  (pure functions)  │  │
│  └──────────────┘  └──────────────┘  └─────────────────────┘  │
│                                                               │
│  ┌──────────────┐  ┌──────────────┐                           │
│  │ model/        │  │ WorktreeParser│                          │
│  │ (data classes)│  │ execFileNoThrow                          │
│  └──────────────┘  └──────────────┘                           │
└───────────────────────────────────────────────────────────────┘
              │                    │
         ~/.claude/           Terminal
         projects/*.jsonl     (TerminalManager)
```

---

## Component Boundaries

### Core Layer — `com.claudehistory.core`

Zero IDE imports. No `com.intellij.*` anywhere in this package. This constraint is enforced by CI.

| Component | Responsibility | Input | Output |
|-----------|---------------|-------|--------|
| `model/` | Data types: `Conversation`, `ConversationMeta`, `Message`, `ContentBlock`, `Profile` | — | Shared by all layers |
| `scanner/ConversationScanner` | Read JSONL files from disk; streaming parse; LRU cache for meta and full conversations | `List<Path>` (config dirs) | `List<ConversationMeta>`, `Conversation` |
| `indexer/ConversationIndexer` | Lucene 9.x in-memory index; add/search/clear documents; thread-safe via `SearcherManager` | `List<ConversationMeta>`, query string | `List<SearchResult>` |
| `profiles/ProfileManager` | Load/save profile configs from `~/.claude/`; provide config dirs | Storage path | `List<Profile>`, `List<Path>` |
| `export/ExportFormatter` | Build export content strings for Markdown/JSON/text formats | `Conversation`, `ExportFormat` | `ExportContent` |
| `filters/ConversationFilters` | Filter and sort `ConversationMeta` lists by project, date, count | `List<ConversationMeta>`, filter params | `List<ConversationMeta>` |

**Key invariant:** `ConversationIndexer` takes a `CoroutineScope` in its constructor. It does NOT create its own scope. The scope is owned by the service layer and injected downward.

### Service Layer — `com.claudehistory.services`

Bridges core and UI. Lives in project scope. Manages lifecycle.

| Component | Level | Responsibility | Key APIs |
|-----------|-------|---------------|----------|
| `HistoryServiceImpl` | Project | Orchestrator: owns scanner + indexer; exposes async API to UI | `initialize()`, `refresh()`, `search()`, `getAllMeta()`, `getConversation()` |
| `HistorySettings` | Project | Persistent user preferences (sort, filter, last query) | `SimplePersistentStateComponent<State>` |
| `ProfileManager` | Application | Profile configs; shared across projects; lives as long as IDE | `loadProfiles()`, `getConfigDirs()` |
| `TerminalManager` | Project | Create terminal tabs; send resume commands; track active sessions | `resumeSession()`, `isSessionActive()` |
| `HistoryStartupActivity` | — | Pre-warms `ProfileManager` on project open; defers heavy indexing | `ProjectActivity.execute()` |

**Why `ProfileManager` is application-level:** Profile configuration lives in `~/.claude/` and is shared across all open projects. Making it project-level would create redundant instances and risk inconsistent state.

**Why `HistoryService` is project-level:** Each project may filter conversations differently, has its own coroutine scope, and its Lucene index is disposed when the project closes.

### UI Layer — `com.claudehistory.ui`

All UI runs on EDT. Coroutines must `withContext(Dispatchers.EDT)` before touching Swing components.

| Component | Framework | Responsibility |
|-----------|-----------|---------------|
| `ClaudeHistoryToolWindowFactory` | Swing | Creates sidebar panel; initializes tree; launches initial scan |
| `ConversationTreeStructure` | Swing (`SimpleTreeStructure`) | Builds node hierarchy from `List<ConversationMeta>` |
| `PathSegmentNode` / `ConversationNode` | Swing (`CachingSimpleNode`) | Render tree cells with icons, text, tooltips |
| `ConversationWebViewPanel` | JCEF (`JBCefBrowser`) | Hosts React conversation viewer; manages JS bridge |
| `FolderListWebViewPanel` | JCEF (`JBCefBrowser`) | Hosts React folder list panel |
| `BaseWebViewPanel` | JCEF | Shared JCEF setup: resource handler, bridge injection, message dispatch |
| `ConversationFileEditor` | `FileEditor` | Wraps `ConversationWebViewPanel` for editor tab integration |
| `ConversationFallbackPanel` | Swing | Shown when JCEF unavailable; offers export-only path |

---

## Data Flow

### Flow 1: Initial Load (Plugin Startup → Tree Populated)

```
ProjectActivity.execute(project)
  → ProfileManager.loadProfiles()             [Application service, fast]

ToolWindowFactory.createToolWindowContent()
  → project.service<CoroutineScope>().launch  [Background coroutine]
    → withModalProgress("Indexing...")
      → HistoryService.initialize()
        → indexer.initialize()                [ByteBuffersDirectory, in-memory]
        → scanner.scanAllMeta(configDirs)     [Dispatchers.IO, JSONL reads]
        → indexer.addDocuments(metas)         [Lucene index build]
    → withContext(Dispatchers.EDT)
      → treeStructure.rebuild(metas)          [EDT: update tree nodes]
      → structureModel.invalidateAsync()      [AsyncTreeModel refresh]
```

**Key design:** `withModalProgress` shows a cancellable progress dialog. Tree only updates after indexing completes, preventing partial state flicker.

### Flow 2: User Clicks Conversation → Viewer Opens

```
ConversationNode double-click (EDT)
  → openConversation(project, meta)
    → FileEditorManager.openFile(virtualFile)
      → ConversationEditorProvider.createEditor()
        → ConversationFileEditor(project, file, conversationId)
          → ConversationWebViewPanel.init()
            → JBCefApp.isSupported() check    [JCEF guard]
            → setupResourceHandler()          [CefLocalRequestHandler, serves /webview/*]
            → setupBridge()                   [JBCefJSQuery wires JS→Kotlin]
            → browser.loadURL("http://localhost/index.html")

CefLoadHandler.onLoadEnd()
  → injectBridge(cefBrowser)                 [Injects window.pluginBridge into page JS]
  → loadConversationData()
    → project.service<CoroutineScope>().launch
      → HistoryService.getConversation(id)   [Dispatchers.IO, JSONL full read]
      → withContext(Dispatchers.EDT)
        → sendToWebview("loadConversation", json)
          → cefBrowser.executeJavaScript()   [Kotlin → JS]
```

### Flow 3: Webview Action → Kotlin Handler

```
React component (browser JS)
  → bridge.postMessage("copyMessage", { content })
    → window.pluginBridge.postMessage()      [Injected JS function]
      → JBCefJSQuery inject string           [CEF message mechanism]
        → JBCefJSQuery.addHandler callback   [Kotlin, background thread]
          → when (type)
              "copyMessage"  → CopyPasteManager.setContents()
              "exportConversation" → exportConversation() [launches coroutine]
              "continueChat" → TerminalManager.resumeSession()
              "openExternal" → BrowserUtil.browse()
```

**Critical:** `JBCefJSQuery` handler runs on a background thread, NOT the EDT. Any Swing UI calls after the handler must use `withContext(Dispatchers.EDT)` or `ApplicationManager.invokeLater()`.

### Flow 4: Search Query

```
SearchAction.actionPerformed() (EDT, via toolbar or Ctrl+Shift+H)
  → Messages.showInputDialog()               [blocking modal, EDT]
  → HistoryService.search(query)             [synchronous — Lucene search is fast]
    → indexer.search(query)                  [in-memory, <1ms for typical corpus]
  → treeStructure.rebuild(searchResults)     [EDT, immediate]
  → structureModel.invalidateAsync()
```

**Note:** Lucene search is synchronous here because in-memory search over hundreds of documents is sub-millisecond. No need to offload to background. If corpus grows to 10k+ conversations, revisit this and add `Dispatchers.Default`.

### Flow 5: Dispose Chain

```
Project closes
  → IntelliJ Platform disposes project-level services
    → HistoryServiceImpl.dispose()
      → indexer.dispose()
        → searcherManager.close()
        → writer.close()
        → directory.close()           [ByteBuffersDirectory freed]

ToolWindow tab closes
  → toolWindow.disposable disposed
    → StructureTreeModel disposed
    → AsyncTreeModel disposed

FileEditor tab closes
  → ConversationFileEditor.dispose()
    → Disposer.dispose(panel)
      → ConversationWebViewPanel.dispose()
        → toPluginQuery disposed      [registered via Disposer.register]
        → browser disposed            [registered via Disposer.register]
```

---

## Service Level Design

### Project-Level Services

Registered via `<projectService>` in plugin.xml. One instance per open project. Disposed on project close.

```kotlin
@Service(Service.Level.PROJECT)
class HistoryServiceImpl(
    private val project: Project,
    private val cs: CoroutineScope          // Injected by platform; Dispatchers.Default
) : HistoryService, Disposable {
    // cs is canceled when project closes or plugin unloads
    // No need to cancel it manually — platform handles this
}
```

Constructor signature `(Project, CoroutineScope)` is the platform-recognized pattern for project services. The platform provides a scope whose context contains `Dispatchers.Default` and `CoroutineName("HistoryServiceImpl")`. The scope is a child of the project's scope crossed with the plugin's scope — canceled on whichever happens first.

**Do not** use light services (`@Service` annotation only without plugin.xml registration) for services that need `CoroutineScope` injection, as of mid-2025 there are known issues with constructor injection not being recognized for light services in some configurations.

### Application-Level Services

`ProfileManager` is application-level because profile configuration (`~/.claude/`) is global and shared across projects.

```kotlin
@Service(Service.Level.APP)
class ProfileManagerImpl(
    private val cs: CoroutineScope          // Injected; APP scope, lives until IDE shuts down
) : ProfileManager, Disposable
```

Constructor signature `(CoroutineScope)` (no `Project` parameter) is the platform-recognized pattern for application services.

### Persistent State

Settings use `SimplePersistentStateComponent` with `@State` annotation. Use `StoragePathMacros.WORKSPACE_FILE` for project-scoped preferences (stored in `.idea/workspace.xml`). This is automatically serialized/deserialized by the platform.

```kotlin
@Service(Service.Level.PROJECT)
@State(
    name = "ClaudeHistorySettings",
    storages = [Storage(StoragePathMacros.WORKSPACE_FILE)]
)
class HistorySettings : SimplePersistentStateComponent<HistorySettings.State>(State())
```

---

## Coroutine Scope Management

### Scope Hierarchy

```
IDE Application Scope
  └── Plugin Scope (canceled when plugin unloads)
        ├── Application Service Scope (ProfileManager) — crosses with Plugin Scope
        └── Project Scope (per project)
              └── Project Service Scope (HistoryService) — crosses with Plugin + Project
```

The platform manages this hierarchy. Plugin code must never manually create top-level scopes with `CoroutineScope(...)` — doing so creates unmanaged scopes that can leak after plugin unload.

### Dispatcher Guidelines

| Context | Dispatcher | How |
|---------|-----------|-----|
| JSONL file I/O | `Dispatchers.IO` | `withContext(Dispatchers.IO)` inside suspend fun |
| Lucene search | `Dispatchers.Default` | Default from service scope; search is CPU-bound |
| All Swing/JCEF UI | `Dispatchers.EDT` | `withContext(Dispatchers.EDT)` before any UI call |
| AnAction body | EDT (guaranteed by platform) | — |
| JBCefJSQuery handler | Background thread | Must switch to EDT for UI side effects |

### Coroutine Launch Sites

**From ToolWindowFactory (no injected scope):** Access the project's service-provided scope.
```kotlin
project.service<CoroutineScope>().launch { ... }
```

**From AnAction (short-lived):** Use `currentThreadCoroutineScope()` so the Action System can cancel it.
```kotlin
override fun actionPerformed(e: AnActionEvent) {
    val cs = currentThreadCoroutineScope()
    cs.launch { ... }
}
```

**From a Service method:** Use the injected `cs` directly.
```kotlin
fun loadData() {
    cs.launch { ... }
}
```

---

## JCEF Bridge Pattern

### Architecture

```
Kotlin (JVM)                              JavaScript (Chromium)
─────────────────────────────────────────────────────────────────
JBCefBrowser                              window.pluginBridge
  ├── JBCefJSQuery (toPluginQuery)   ←←←  bridge.postMessage(type, data)
  │     └── addHandler { json → }
  └── executeJavaScript(...)         →→→  window.__pluginMessageCallback(msg)
```

### Kotlin → JavaScript (Host to Webview)

```kotlin
fun sendToWebview(type: String, data: String) {
    // Must run on any thread — CEF handles thread marshaling internally
    browser.cefBrowser.executeJavaScript(
        "if (window.__pluginMessageCallback) { window.__pluginMessageCallback({ type: '$type', data: $data }); }",
        browser.cefBrowser.url, 0
    )
}
```

### JavaScript → Kotlin (Webview to Host)

The `JBCefJSQuery` handles this direction. The `inject()` call generates the JS function call string to be embedded in the injected bridge script:

```kotlin
toPluginQuery = JBCefJSQuery.create(browser as JBCefBrowserBase)
toPluginQuery.addHandler { messageJson ->
    // Runs on background thread — NOT EDT
    handleWebviewMessage(messageJson)
    null  // Return JBCefJSQuery.Response for JS callback, or null
}
```

The bridge is injected **after** `CefLoadHandler.onLoadEnd()` fires. Injecting before page load means the JS context does not yet exist.

### Out-of-Process JCEF (2025.1+)

Since IntelliJ 2025.1, JCEF defaults to out-of-process mode. This has caused crashes and NPE issues (tracked as IJPL-186252, particularly on Windows). The workaround is `-Dide.browser.jcef.out-of-process.enabled=false`. The plugin should:

1. Not try to detect which mode is active — the platform handles it
2. Document the workaround in README for users who hit crashes
3. Test explicitly against both modes in CI if feasible

### Resource Loading (React Assets)

JCEF cannot load `file://` URLs for bundled resources without security issues. Use `CefLocalRequestHandler` from the `com.intellij.platform.images` bundled plugin to serve resources over a virtual `http://localhost/` domain:

```kotlin
val handler = CefLocalRequestHandler("http", "localhost")
browser.jbCefClient.addRequestHandler(handler, browser.cefBrowser)

handler.addResource("/index.html") {
    CefStreamResourceHandler(
        javaClass.getResourceAsStream("/webview/index.html")!!,
        "text/html", this
    )
}
```

Required dependencies:
- `build.gradle.kts`: `bundledPlugin("com.intellij.platform.images")`
- `plugin.xml`: `<depends>com.intellij.platform.images</depends>`

### JCEF Unavailability

`JBCefApp.isSupported()` returns `false` in: Android Studio (some builds), remote development, IDEs running on JDKs without Chromium. Always guard:

```kotlin
if (!JBCefApp.isSupported()) {
    return ConversationFallbackPanel(project, conversationId)
}
return ConversationWebViewPanel(project, conversationId)
```

---

## Swing Tree Model Pattern

### Component Stack (bottom to top)

```
SimpleTreeStructure        — defines node hierarchy; pure logic
  └── StructureTreeModel   — wraps structure; handles background invalidation
        └── AsyncTreeModel — delegates to StructureTreeModel on background thread;
                             reports back to EDT for rendering
              └── Tree     — Swing JTree; used with TreeSpeedSearch
```

`StructureTreeModel` must NEVER be used directly as a `Tree`'s model — only wrapped in `AsyncTreeModel`. `StructureTreeModel` is slow and involves operations that would block EDT.

### Node Lifecycle

`CachingSimpleNode.buildChildren()` is called once and cached. To refresh the tree:
1. Call `treeStructure.rebuild(newData)` to update internal node data
2. Call `structureModel.invalidateAsync()` to signal the model to re-fetch from the structure
3. The `AsyncTreeModel` then fetches on background thread and updates EDT

**Equality:** `CachingSimpleNode.getEqualityObjects()` controls whether the tree preserves expansion state on rebuild. Return `arrayOf(uniqueId)` for nodes that should be stable across refreshes (avoids collapsing expanded nodes on refresh).

### StructureTreeModel Thread Requirement

As of IntelliJ 2025+, `StructureTreeModel` enforces that it is only used from its expected thread context. When passing the model to `AsyncTreeModel`, provide the correct `Disposable` (typically `toolWindow.disposable`) so the model is disposed with the tool window.

---

## Disposable Lifecycle

### Hierarchy

```
Plugin (auto-parent for all plugin disposables)
  ├── HistoryServiceImpl (project service — auto)
  │     └── ConversationIndexer (manual via Disposer.register or dispose() call)
  ├── ToolWindow.disposable (provided by platform)
  │     ├── StructureTreeModel
  │     └── AsyncTreeModel
  └── ConversationFileEditor (FileEditor lifecycle, via FileEditorManager)
        └── ConversationWebViewPanel
              ├── JBCefBrowser (Disposer.register(this, browser))
              └── JBCefJSQuery (Disposer.register(this, toPluginQuery))
```

### Critical Rule

**Never use `Application` or `Project` as direct parent disposables.** Both implement `Disposable` but must not be used as parents in plugin code. Use:
- Project-scoped resources: project-level service as parent
- ToolWindow resources: `toolWindow.disposable`
- Dialog resources: `DialogWrapper.getDisposable()`
- Short-lived: `Disposer.newDisposable(parent)` with a suitable parent from above

### JCEF Disposal Order

JCEF components have an opinionated disposal order. Register `JBCefJSQuery` and `JBCefBrowser` with `Disposer.register(this, ...)` where `this` is the owning panel. When the panel is disposed, both are released in registered order. Do not call `browser.dispose()` directly — let the `Disposer` tree handle it.

---

## MessageBus for Tree Updates

When search results or refresh operations complete on background threads, the tool window tree needs updating. Two patterns:

**Pattern A — Direct reference (simpler, used by HistoryService):**
The service holds a reference to `ConversationTreeStructure` and calls `rebuild()` directly after `withContext(Dispatchers.EDT)`. Works when the service and tree are in the same project scope.

**Pattern B — MessageBus (decoupled, for cross-component events):**
Define a project-level topic:
```kotlin
interface ConversationUpdateListener {
    fun conversationsUpdated(metas: List<ConversationMeta>)
}

val TOPIC = Topic.create("ConversationUpdate", ConversationUpdateListener::class.java)
```
Service publishes on `project.messageBus.syncPublisher(TOPIC)`, tree subscribes via `project.messageBus.connect(disposable).subscribe(TOPIC, listener)`.

**Recommendation:** Start with Pattern A (direct reference). Migrate to Pattern B if the update fan-out grows (multiple tree views, status bars, etc.).

---

## Startup Sequence

```
IDE Launch
  └── Plugin registered

Project Opens
  └── ProjectActivity.execute(project)     [HistoryStartupActivity]
        └── ProfileManager.loadProfiles()  [fast: reads ~/.claude/profiles.json]

User Opens Tool Window
  └── ToolWindowFactory.createToolWindowContent()
        └── launch coroutine
              └── withModalProgress("Indexing...")
                    └── HistoryService.initialize()
                          ├── indexer.initialize()   [creates Lucene writer]
                          ├── scanner.scanAllMeta()  [Dispatchers.IO]
                          └── indexer.addDocuments() [builds in-memory index]
              └── withContext(EDT)
                    └── tree.rebuild() + invalidateAsync()
```

Heavy I/O is deferred until the first tool window open. This keeps plugin startup impact below 50ms.

---

## Suggested Build Order (Phase Dependencies)

The architecture has clear dependency layers. Each phase must complete before the next can use its outputs.

```
Phase 0: Scaffolding
  ↓ (project structure, Gradle, plugin.xml skeleton)

Phase 1: Core Layer (model, scanner, profiles, export, filters)
  — No IDE deps; testable with pure JUnit 5; no JCEF, no Swing
  ↓ (ConversationMeta, Conversation, scanner, profiles available)

Phase 2: Search Engine (Lucene indexer)
  — Depends on Phase 1 model types
  ↓ (ConversationIndexer, SearchResult available)

Phase 3: Service Layer (HistoryService, HistorySettings, StartupActivity)
  — Depends on Phase 1 + 2; first IDE API contact
  — Establishes coroutine scope pattern; establishes Disposable chain
  ↓ (HistoryService interface stable; UI layers can program against it)

Phase 4: Swing Tree UI
  — Depends on Phase 3 (HistoryService.getAllMeta(), HistoryService.search())
  — First visible UI; validates service API surface
  ↓ (tree works; user can browse without webview)

Phase 5: JCEF Conversation Viewer
  — Depends on Phase 3 (HistoryService.getConversation()) and Phase 4 (trigger from tree)
  — Longest phase; React bridge, resource serving, message protocol
  ↓ (full read path complete: browse → view)

Phase 6: JCEF Folder List Panel
  — Depends on Phase 5 (reuses BaseWebViewPanel)
  — Shorter phase: same JCEF infrastructure, different message protocol
  ↓

Phase 7: Terminal Integration
  — Depends on Phase 5 (continueChat message triggers resumeSession)
  — Also usable from context menu in Phase 4 tree
  ↓

Phase 8: Commands, Menus, Keybindings
  — Depends on all prior phases (actions wrap all functionality)
  — Final wiring: all actions registered in plugin.xml
  ↓

Phase 9: Testing (woven throughout, focused hardening here)
Phase 10: Build, Signing, Marketplace
```

**Critical path:** Phases 0 → 1 → 2 → 3 → 4 → 5 must be sequential. Phases 6, 7, 8 can partially parallelize after Phase 5.

**The service interface (Phase 3) is the architectural seam.** Once `HistoryService` interface is stable, UI development (Phases 4–8) is decoupled from core (Phases 1–2). A mock implementation of `HistoryService` can unblock UI development while the real implementation is refined.

---

## Anti-Patterns to Avoid

### Anti-Pattern 1: Creating Unmanaged CoroutineScopes

**What:** `val cs = CoroutineScope(Dispatchers.Default)` at field initialization time in any service or UI component.

**Why bad:** The scope is not a child of the plugin scope. It will not cancel on plugin unload, causing coroutine leaks. On hot-reload in development, leaked coroutines accumulate.

**Instead:** Use constructor-injected `cs: CoroutineScope` in services. Use `project.service<CoroutineScope>()` from tool window factories.

### Anti-Pattern 2: Touching Swing from Non-EDT Thread

**What:** Calling `treeStructure.rebuild()`, `tree.repaint()`, or any Swing method from a coroutine without `withContext(Dispatchers.EDT)`.

**Why bad:** Swing is single-threaded. Concurrent modifications cause intermittent rendering artifacts or `ConcurrentModificationException`.

**Instead:** Always wrap tree/UI updates in `withContext(Dispatchers.EDT) { ... }`.

### Anti-Pattern 3: Using Application/Project as Disposable Parent

**What:** `Disposer.register(project, myDisposable)`.

**Why bad:** JetBrains explicitly documents this as forbidden for plugin code. Can cause disposal order issues and memory leaks between plugin reloads.

**Instead:** Use the service itself as parent (`Disposer.register(this, child)` inside `HistoryServiceImpl`), or use `toolWindow.disposable` for UI resources.

### Anti-Pattern 4: JCEF Bridge Injection Before Page Load

**What:** Calling `injectBridge()` or `executeJavaScript()` in the `JBCefBrowser` init block or before `CefLoadHandler.onLoadEnd()`.

**Why bad:** The JavaScript context does not exist until the page finishes loading. The injection silently fails and `window.pluginBridge` is never set.

**Instead:** Always inject the bridge inside `CefLoadHandler.onLoadEnd()`.

### Anti-Pattern 5: Blocking EDT with Lucene or JSONL I/O

**What:** Calling `scanner.scanAllMeta()` or large `indexer.addDocuments()` directly from a ToolWindowFactory or AnAction on the EDT.

**Why bad:** Freezes the IDE UI. For large conversation histories (500+ files), scanning takes 1-5 seconds on slow disks.

**Instead:** Always wrap I/O in `withContext(Dispatchers.IO)` and expose progress via `ProgressIndicator` or `withModalProgress`.

---

## Scalability Considerations

| Concern | Small (< 500 conversations) | Medium (500–5K) | Large (5K+) |
|---------|----------------------------|-----------------|-------------|
| Scan time | < 0.5s | 1–5s | 5–30s |
| Lucene memory | < 5MB | 15–50MB | 50–200MB |
| Tree render | Instant | Instant | May need virtualization |
| Search latency | < 1ms | < 5ms | < 20ms |

For large corpora: lazy indexing (already planned — only on first tool window open), and consider incremental scanning (index only new/changed files based on mtime). At 5K+ conversations, consider adding a progress notification rather than modal dialog.

---

## Sources

- [Coroutine Scopes — IntelliJ Platform SDK](https://plugins.jetbrains.com/docs/intellij/coroutine-scopes.html) — HIGH confidence
- [Launching Coroutines — IntelliJ Platform SDK](https://plugins.jetbrains.com/docs/intellij/launching-coroutines.html) — HIGH confidence
- [Plugin Services — IntelliJ Platform SDK](https://plugins.jetbrains.com/docs/intellij/plugin-services.html) — HIGH confidence
- [Embedded Browser (JCEF) — IntelliJ Platform SDK](https://plugins.jetbrains.com/docs/intellij/embedded-browser-jcef.html) — HIGH confidence
- [Disposer and Disposable — IntelliJ Platform SDK](https://plugins.jetbrains.com/docs/intellij/disposers.html) — HIGH confidence
- [Messaging Infrastructure — IntelliJ Platform SDK](https://plugins.jetbrains.com/docs/intellij/messaging-infrastructure.html) — HIGH confidence
- [Serving files from Resources for IntelliJ Plugin CEF Browser](https://timweiss.net/blog/2024-01-06-serving-files-from-resources-intellij-cef/) — MEDIUM confidence (independent, aligns with SDK docs)
- [JCEF out-of-process issues IJPL-186252](https://platform.jetbrains.com/t/tests-using-jcef-on-windows-failed-with-2025-1/1493) — MEDIUM confidence (community, confirmed in 2025.1 release)
- PLAYBOOK.md — project-specific architecture decisions with reference plugin analysis (Continue.dev, ProxyAI, Refact.ai, Cody)
