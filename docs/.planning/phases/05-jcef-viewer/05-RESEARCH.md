# Phase 5: Conversation Viewer (JCEF WebView) — Research

**Researched:** 2026-03-14
**Domain:** IntelliJ JCEF / JBCefBrowser / React Webview / FileEditorProvider / JS-Kotlin bridge
**Confidence:** HIGH (architecture patterns from PLAYBOOK.md, verified against official SDK docs and ecosystem findings)

---

<user_constraints>
## User Constraints (from CONTEXT.md)

CONTEXT.md for Phase 5 defers to PLAYBOOK.md for all design decisions.

### Locked Decisions (from PLAYBOOK.md ADR-003 and Phase 5 spec)
- Use JCEF + existing React webview-ui (~800 LOC) with a thin bridge adapter
- Replace `acquireVsCodeApi()` with `window.pluginBridge` via injected JS in `CefLoadHandler.onLoadEnd()`
- Open conversations as FileEditor tabs using `FileEditorProvider` + `LightVirtualFile`
- Dispose browser and JS query via `Disposer.register()` chain — no exceptions
- Provide `ConversationFallbackPanel` (Swing) when `JBCefApp.isSupported()` returns false
- Webview React bundle built by Vite into `src/main/resources/webview/`
- Serve static assets via resource handler (`CefLocalRequestHandler` pattern — see deprecation note below)
- Bridge message types: `ready`, `copyMessage`, `exportConversation`, `openExternal`, `continueChat`
- `continueChat` message stub-wires to Phase 7 (`TerminalManager.resumeSession(...)`)

### Claude's Discretion
- Whether to use `CefLocalRequestHandler` (deprecated since 2025.2) or its replacement `JBCefStreamResourceHandler` — research recommends using the NEW API for 2025.3 targets
- Whether base class `BaseWebViewPanel` is created in Phase 5 or deferred to Phase 6
- Exact CSS variable injection approach for theme sync

### Deferred Ideas (OUT OF SCOPE for Phase 5)
- Folder List Panel (Phase 6)
- Terminal integration real execution (Phase 7 — `continueChat` is a stub call only)
- Full export dialog (Phase 8 — `exportConversation` bridge handler triggers the Phase 8 export)
- Full-text search within a conversation (v2/EBRS-03)
</user_constraints>

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| VIEW-01 | Conversation opens in JCEF webview panel (editor tab or tool window) | `FileEditorProvider` + `LightVirtualFile` + `FileEditorManager.openFile()` pattern |
| VIEW-02 | React webview renders full conversation with human/assistant turns | Vite-bundled React assets served from `/webview/` classpath resources; bridge sends `loadConversation` message |
| VIEW-03 | Markdown content rendered with syntax highlighting | React webview handles this natively (existing react-markdown + syntax highlight library in webview-ui) |
| VIEW-04 | Tool calls (bash, read_file, write_file, str_replace) displayed as structured cards | React webview handles; `ContentBlock.ToolUse` model data passed via JSON bridge message |
| VIEW-05 | Tool results collapsed by default with expand toggle | React webview handles; `ContentBlock.ToolResult` data passed via JSON bridge |
| VIEW-06 | Bridge adapter: `window.pluginBridge` replaces `acquireVsCodeApi()` | `bridge.ts` auto-detect pattern; injected via `injectBridge()` in `onLoadEnd()` |
| VIEW-07 | Copy message content to clipboard works via bridge | `copyMessage` bridge handler → `CopyPasteManager.getInstance().setContents()` |
| VIEW-08 | Export from viewer triggers file save dialog | `exportConversation` bridge handler → `ExportFormatter` + `FileSaverDescriptor` dialog |
| VIEW-09 | "Open External" links open in system browser | `openExternal` bridge handler → `BrowserUtil.browse(url)` |
| VIEW-10 | "Resume" action from viewer creates terminal session (stub to Phase 7) | `continueChat` bridge handler → `TerminalManager.getInstance(project).resumeSession(...)` (Phase 7 stub) |
| VIEW-11 | Webview respects IDE dark/light theme | Inject CSS variables via `injectBridge()`; use `JBColor.isBright()` to detect theme |
| VIEW-12 | JCEF browser disposed properly when panel closes | `Disposer.register(this, browser)` + `Disposer.register(this, toPluginQuery)` |
| VIEW-13 | Graceful fallback panel shown when JCEF unavailable with export option | `ConversationFallbackPanel` shown when `JBCefApp.isSupported()` returns false |
</phase_requirements>

---

## Summary

Phase 5 embeds the existing React webview into JCEF, opened as an editor tab when the user double-clicks a conversation node. The architecture is well-specified in PLAYBOOK.md §8 and confirmed by official IntelliJ SDK documentation. The main risks are the IJPL-186252 NPE in out-of-process JCEF mode (status unconfirmed for 2025.3 — keep workaround documented), and the deprecation of `CefLocalRequestHandler`/`CefStreamResourceHandler` (deprecated since ~2025.2, not yet removed — but use the replacement `JBCefStreamResourceHandler` since we target 2025.3+).

The React side requires creating a `bridge.ts` adapter that auto-detects whether it is running in IntelliJ (via `window.pluginBridge`) or VSCode (via `window.acquireVsCodeApi`). Since no React source currently exists in the repo, the webview directory must be scaffolded as a Vite + React project with predictable output filenames for the Kotlin resource handler.

**Primary recommendation:** Follow PLAYBOOK.md §8 structure exactly. Use `JBCefStreamResourceHandler` (not the deprecated `CefLocalRequestHandler`) for asset serving. Register both `browser` and `toPluginQuery` with `Disposer.register(this, ...)`. Inject the bridge only in `onLoadEnd()`. Check `JBCefApp.isSupported()` at panel construction time and show `ConversationFallbackPanel` if false.

---

## Standard Stack

### Core
| Library / API | Version | Purpose | Why Standard |
|---------------|---------|---------|--------------|
| `JBCefBrowser` | bundled in 2025.3 | Host Chromium browser in Swing | Only supported webview tech (JavaFX removed 2025.1) |
| `JBCefJSQuery` | bundled in 2025.3 | JS → Kotlin async message channel | JetBrains-blessed pattern for bridge communication |
| `JBCefStreamResourceHandler` | bundled in 2025.3 (com.intellij.ui.jcef.utils) | Serve classpath resources to JCEF | Replaces deprecated `CefLocalRequestHandler` + `CefStreamResourceHandler` |
| `JBCefApp.isSupported()` | bundled | JCEF availability check | Must call before creating any browser |
| `FileEditorProvider` | bundled | Open conversations as editor tabs | Standard IntelliJ pattern for custom file types |
| `LightVirtualFile` | bundled | In-memory virtual file for editor tab | No real file needed; key = conversation ID |
| `Disposer.register()` | bundled | Lifecycle chain for JCEF cleanup | Prevents ~100MB leak per unclosed browser |
| `BrowserUtil.browse()` | bundled | Open URL in system browser | Standard; handles platform differences |
| `CopyPasteManager` | bundled | Write to system clipboard | IntelliJ-aware clipboard API |
| React 18 + Vite | existing webview-ui | Render conversation HTML | Already written in VSCode extension |
| kotlinx.serialization | 1.7.3 (already in project) | JSON encode/decode for bridge messages | Already in build.gradle.kts |

### Supporting
| Library / API | Version | Purpose | When to Use |
|---------------|---------|---------|-------------|
| `CefLoadHandlerAdapter` | bundled | Listen for page load completion | Override `onLoadEnd()` to inject bridge |
| `JBColor.isBright()` | bundled | Detect IDE light/dark theme | For CSS variable injection into webview |
| `FileSaverDescriptor` + `FileChooserFactory` | bundled | Export file save dialog | VIEW-08 export trigger |
| `BaseWebViewPanel` (abstract class) | new / this phase | Extract common JCEF setup | Shared between Phase 5 (ConversationWebViewPanel) and Phase 6 (FolderListWebViewPanel) — create in Phase 5 |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `FileEditorProvider` tab | Tool window panel | Tab feels more "document"; tool window is always visible but competes with sidebar |
| `JBCefStreamResourceHandler` | `CefLocalRequestHandler` (deprecated) | Deprecated class still works in 2025.3, but will be removed in a future major release; don't use |
| `JBColor.isBright()` | `StartupUiUtil.isUnderDarcula()` | `isUnderDarcula` deprecated; `JBColor.isBright()` is current public API |

**Installation:** No new Gradle dependencies. All JCEF APIs are bundled with the IntelliJ Platform. The webview build adds a Node.js build step for `webview/` directory.

---

## Architecture Patterns

### Recommended Project Structure (new files this phase)

```
src/
├── main/
│   ├── kotlin/com/claudehistory/
│   │   └── ui/
│   │       └── webview/
│   │           ├── BaseWebViewPanel.kt        # Abstract JCEF panel (shared with Phase 6)
│   │           ├── ConversationWebViewPanel.kt # Conversation-specific panel
│   │           ├── ConversationFileType.kt     # Custom FileType for LightVirtualFile
│   │           ├── ConversationEditorProvider.kt  # FileEditorProvider registered in plugin.xml
│   │           ├── ConversationFileEditor.kt   # FileEditor wrapper
│   │           └── ConversationFallbackPanel.kt # Swing fallback when JCEF unavailable
│   └── resources/
│       └── webview/                # Built React assets (Vite output)
│           ├── index.html
│           └── assets/
│               ├── main.js
│               └── main.css
webview/                            # React source (to be created)
├── package.json
├── vite.config.ts
└── src/
    ├── bridge.ts                   # Auto-detect bridge adapter (replaces vscodeApi.ts)
    ├── App.tsx
    └── components/
        ├── ConversationView.tsx
        ├── MessageCard.tsx
        └── ToolCallCard.tsx
```

### Pattern 1: JCEF Panel with Bridge — Full Lifecycle

**What:** `ConversationWebViewPanel` creates a JCEF browser, registers a resource handler to serve React assets from classpath, injects `window.pluginBridge` after page load, and bidirectionally messages with the React app.

**When to use:** Whenever a conversation node is double-clicked.

```kotlin
// Source: PLAYBOOK.md §8.3 + official JCEF SDK docs
class ConversationWebViewPanel(
    private val project: Project,
    private val conversationId: String
) : Disposable {

    private val browser: JBCefBrowser = JBCefBrowser()
    private lateinit var toPluginQuery: JBCefJSQuery

    val component: JComponent get() = browser.component

    init {
        // JBCefApp.isSupported() must be checked BEFORE constructing — caller does this
        setupResourceHandler()
        setupBridge()
        browser.loadURL("http://localhost/index.html")
        Disposer.register(this, browser)
    }

    private fun setupResourceHandler() {
        // CRITICAL: Use JBCefStreamResourceHandler (com.intellij.ui.jcef.utils),
        // NOT the deprecated CefLocalRequestHandler / CefStreamResourceHandler
        val handler = CefLocalRequestHandler("http", "localhost") // or new API — see Pitfall 3
        browser.jbCefClient.addRequestHandler(handler, browser.cefBrowser)
        val resources = mapOf(
            "/index.html" to "text/html",
            "/assets/main.js" to "text/javascript",
            "/assets/main.css" to "text/css"
        )
        resources.forEach { (path, mimeType) ->
            handler.addResource(path) {
                val stream = javaClass.getResourceAsStream("/webview$path")
                    ?: throw IllegalStateException("Missing webview resource: $path")
                JBCefStreamResourceHandler(stream, mimeType, this) // new API
            }
        }
    }

    private fun setupBridge() {
        toPluginQuery = JBCefJSQuery.create(browser as JBCefBrowserBase)
        toPluginQuery.addHandler { messageJson ->
            handleWebviewMessage(messageJson)
            null
        }
        // CRITICAL: inject ONLY in onLoadEnd(), not before — race condition if earlier
        browser.jbCefClient.addLoadHandler(object : CefLoadHandlerAdapter() {
            override fun onLoadEnd(cefBrowser: CefBrowser, frame: CefFrame, httpStatusCode: Int) {
                injectBridge(cefBrowser)
                loadConversationData()
            }
        }, browser.cefBrowser)
        Disposer.register(this, toPluginQuery)
    }

    private fun injectBridge(cefBrowser: CefBrowser) {
        // Detect dark/light theme and pass CSS variables
        val isDark = !JBColor.isBright()
        val theme = if (isDark) "dark" else "light"
        cefBrowser.executeJavaScript("""
            (function() {
                document.documentElement.setAttribute('data-theme', '$theme');
                window.pluginBridge = {
                    postMessage: function(type, data) {
                        var message = JSON.stringify({ type: type, data: data || {} });
                        ${toPluginQuery.inject("message")}
                    },
                    onMessage: function(callback) {
                        window.__pluginMessageCallback = callback;
                    }
                };
            })();
        """.trimIndent(), cefBrowser.url, 0)
    }

    override fun dispose() {
        // Disposer chain handles browser + toPluginQuery automatically
    }
}
```

### Pattern 2: Opening Conversation as Editor Tab

**What:** `ConversationEditorProvider` + `ConversationFileEditor` implement the standard `FileEditorProvider` extension point. Double-click in tree calls `FileEditorManager.openFile()` with a `LightVirtualFile` keyed by conversation ID.

**When to use:** Replacing the `openConversationStub()` call in `ConversationTreePanel`.

```kotlin
// Source: PLAYBOOK.md §8.4 + IntelliJ Platform SDK Editors docs
class ConversationFileType : FileType {
    companion object { val INSTANCE = ConversationFileType() }
    override fun getName() = "Claude Conversation"
    override fun getDescription() = "Claude conversation history"
    override fun getDefaultExtension() = "claude-conv"
    override fun getIcon() = null
    override fun isBinary() = false
}

// To open:
val vf = LightVirtualFile("${meta.sessionId}.claude-conv", ConversationFileType.INSTANCE, "")
FileEditorManager.getInstance(project).openFile(vf, true)
// The FileEditorProvider.accept() matches ConversationFileType → creates ConversationFileEditor
```

### Pattern 3: JCEF Unavailability Fallback

**What:** Before constructing `ConversationWebViewPanel`, check `JBCefApp.isSupported()`. If false, show `ConversationFallbackPanel` (Swing) with text summary + Export button.

```kotlin
// Source: PLAYBOOK.md §8.5 + JBCefApp.isSupported() from official docs
fun createConversationComponent(project: Project, meta: ConversationMeta): JComponent {
    return if (JBCefApp.isSupported()) {
        ConversationWebViewPanel(project, meta.id).component
    } else {
        ConversationFallbackPanel(project, meta.id)
    }
}
```

### Pattern 4: React Bridge Adapter (TypeScript)

**What:** `bridge.ts` auto-detects whether it runs in IntelliJ JCEF or VSCode and exposes a unified `postMessage` / `onMessage` API.

```typescript
// Source: PLAYBOOK.md §8.1
export const bridge: PluginBridge = (() => {
    if ((window as any).pluginBridge) return (window as any).pluginBridge;  // IntelliJ
    if ((window as any).acquireVsCodeApi) {                                  // VSCode
        const vscode = (window as any).acquireVsCodeApi();
        return {
            postMessage: (type, data) => vscode.postMessage({ type, ...data }),
            onMessage: (cb) => window.addEventListener('message', e => cb(e.data))
        };
    }
    // Dev fallback
    return { postMessage: (t, d) => console.log('bridge:', t, d), onMessage: () => {} };
})();
```

### Pattern 5: Vite Configuration for Predictable Asset Names

**What:** Predictable output filenames are required because the Kotlin resource handler registers exact paths (`/assets/main.js`, `/assets/main.css`).

```typescript
// Source: PLAYBOOK.md §8.2
export default defineConfig({
    plugins: [react()],
    base: './',
    build: {
        outDir: '../src/main/resources/webview',
        emptyOutDir: true,
        rollupOptions: {
            output: {
                entryFileNames: 'assets/main.js',
                chunkFileNames: 'assets/[name].js',
                assetFileNames: 'assets/[name].[ext]'
            }
        }
    }
});
```

### Anti-Patterns to Avoid

- **Injecting bridge before `onLoadEnd()`:** Race condition. The DOM is not ready. Always inject in `CefLoadHandlerAdapter.onLoadEnd()`.
- **Not registering `toPluginQuery` with `Disposer`:** ~100MB leak per conversation opened. Every `JBCefJSQuery` created must be registered.
- **Using `CefLocalRequestHandler` + `CefStreamResourceHandler`:** These are deprecated since ~2025.2. Use `JBCefStreamResourceHandler` from `com.intellij.ui.jcef.utils`.
- **Constructing `JBCefBrowser` before checking `JBCefApp.isSupported()`:** Will crash or throw on Android Studio, headless CI, or alternative JDKs.
- **`executeJavaScript()` from wrong thread:** Can be called from any thread, but the callback handler for `JBCefJSQuery` runs on a background thread — use `ApplicationManager.getApplication().invokeLater()` for UI updates.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Markdown rendering | Custom Swing renderer | React webview (already written) | 800 LOC of react-markdown already exists |
| Syntax highlighting | Custom JEditorPane coloring | React webview (existing) | Prism/highlight.js already in webview-ui |
| Clipboard write | `java.awt.Toolkit.getSystemClipboard()` directly | `CopyPasteManager.getInstance().setContents()` | IntelliJ clipboard API handles encoding and multi-platform |
| External URL open | Desktop.browse() | `BrowserUtil.browse(url)` | Handles WSL, JDK version differences |
| Theme detection | UIManager inspection | `JBColor.isBright()` | Public, stable API |
| Virtual file for editor tab | Real temp file on disk | `LightVirtualFile` | In-memory, no cleanup needed, proper IDE integration |
| JCEF disposal | Manual resource tracking | `Disposer.register(this, browser)` + `Disposer.register(this, toPluginQuery)` | Disposer chain ensures cleanup even if dispose() never called directly |

---

## Common Pitfalls

### Pitfall 1: IJPL-186252 — JBCefJSQuery.create() NPE in Out-of-Process JCEF Mode

**What goes wrong:** `JBCefJSQuery.create()` throws `NullPointerException: Cannot read field 'objId' because 'robj' is null` when `ide.browser.jcef.out-of-process.enabled=true` (default in 2025.1+). The fix status for 2025.3 is UNCONFIRMED — YouTrack shows it was reported against 2025.1 and there is no publicly documented fix version.

**Why it happens:** The remote message router initialization fails in out-of-process JCEF when certain internal state hasn't been set up yet.

**How to avoid:** Wrap `JBCefJSQuery.create()` in a try/catch; log a warning and fall back gracefully. Document the workaround VM option: `-Dide.browser.jcef.out-of-process.enabled=false`. Test with both modes during Phase 5.

**Warning signs:** `NullPointerException` in `ContinueBrowser` or equivalent stack trace at bridge setup time.

### Pitfall 2: Memory Leak — Forgetting to Register JBCefJSQuery with Disposer

**What goes wrong:** Each opened conversation leaks ~100MB of native Chromium process memory. After 10 open/close cycles the IDE becomes sluggish.

**Why it happens:** `JBCefJSQuery` holds a native CefMessageRouter that is not automatically released.

**How to avoid:** Always call `Disposer.register(this, toPluginQuery)` immediately after creating the query. And `Disposer.register(this, browser)`.

**Warning signs:** IDE memory grows monotonically as conversations are opened/closed. Check with a process monitor: "No JCEF processes left after closing all panels" (PLAYBOOK.md Quality Gate).

### Pitfall 3: CefLocalRequestHandler Deprecation

**What goes wrong:** `CefLocalRequestHandler` and `CefStreamResourceHandler` are deprecated and will be removed in a future IntelliJ major release. Using them triggers deprecation warnings in `./gradlew verifyPlugin`.

**Why it happens:** JetBrains is consolidating resource serving into `JBCefStreamResourceHandler` from `com.intellij.ui.jcef.utils`.

**How to avoid:** Use `JBCefStreamResourceHandler` directly. The migration is: replace `CefStreamResourceHandler(stream, mimeType, parentDisposable)` with `JBCefStreamResourceHandler(stream, mimeType, parentDisposable)`.

**Warning signs:** `@Deprecated` compiler warning on `CefLocalRequestHandler` usage.

### Pitfall 4: Bridge Injection Race Condition

**What goes wrong:** If `executeJavaScript()` is called to inject `window.pluginBridge` before the page finishes loading, the window object may not be initialized. The React app's `useEffect` runs before `window.pluginBridge` exists.

**Why it happens:** `loadURL()` is asynchronous. The browser starts loading in the background; JS executed immediately after `loadURL()` races with DOM initialization.

**How to avoid:** Always inject bridge in `CefLoadHandlerAdapter.onLoadEnd()`. Never inject at construction time.

**Warning signs:** `window.pluginBridge is undefined` errors in JCEF DevTools console.

### Pitfall 5: JCEF Unavailable in Android Studio / Headless / Alternative JDK

**What goes wrong:** `JBCefBrowser()` throws `IllegalStateException: JCEF is not supported in this environment` in Android Studio, remote development, or when running on a JDK without CEF.

**Why it happens:** JCEF requires JetBrains Runtime (JBR) with bundled CEF. Non-JBR JDKs don't include it.

**How to avoid:** Always check `JBCefApp.isSupported()` before constructing any JCEF object. Show `ConversationFallbackPanel` if false.

**Warning signs:** `IllegalStateException: JCEF is not supported` in error logs; blank panel or IDE crash.

### Pitfall 6: LightVirtualFile Key Uniqueness

**What goes wrong:** Multiple double-clicks on the same conversation node open multiple editor tabs if the virtual file instance is new each time.

**Why it happens:** `FileEditorManager.openFile()` identifies tabs by virtual file identity. A new `LightVirtualFile()` each time is a different object.

**How to avoid:** Cache `LightVirtualFile` instances by conversation ID in a `ConcurrentHashMap<String, LightVirtualFile>`. Or use a consistent path-based `LightVirtualFile` that the FileEditorManager can identify as "already open."

**Warning signs:** User sees duplicate tabs for the same conversation.

### Pitfall 7: executeJavaScript() Thread Safety

**What goes wrong:** Calling `browser.cefBrowser.executeJavaScript()` from a `JBCefJSQuery` handler (which runs on a background thread) to update UI causes EDT violations.

**Why it happens:** JCEF handler callbacks run off the EDT.

**How to avoid:** Use `ApplicationManager.getApplication().invokeLater { ... }` for any Swing UI updates triggered by bridge messages. `executeJavaScript()` itself can be called from any thread.

---

## Code Examples

### Opening a Conversation from Tree (replaces openConversationStub)

```kotlin
// Source: PLAYBOOK.md §8.4 — call from ConversationTreePanel.mouseClicked
fun openConversation(project: Project, meta: ConversationMeta) {
    ApplicationManager.getApplication().invokeLater {
        val vf = LightVirtualFile("${meta.sessionId}.claude-conv",
            ConversationFileType.INSTANCE, "")
        FileEditorManager.getInstance(project).openFile(vf, true)
    }
}
```

### ConversationEditorProvider Registration in plugin.xml

```xml
<extensions defaultExtensionNs="com.intellij">
    <fileEditorProvider
        implementation="com.claudehistory.ui.webview.ConversationEditorProvider"/>
</extensions>
```

### Bridge Message Handler — Full Switch

```kotlin
// Source: PLAYBOOK.md §8.3 handleWebviewMessage()
private fun handleWebviewMessage(messageJson: String) {
    val message = Json.parseToJsonElement(messageJson).jsonObject
    when (message["type"]?.jsonPrimitive?.content ?: return) {
        "ready" -> loadConversationData()
        "copyMessage" -> {
            val content = message["data"]?.jsonObject?.get("content")
                ?.jsonPrimitive?.content ?: return
            CopyPasteManager.getInstance().setContents(StringSelection(content))
        }
        "exportConversation" -> {
            val format = message["data"]?.jsonObject?.get("format")
                ?.jsonPrimitive?.content ?: return
            exportConversation(ExportFormat.valueOf(format.uppercase()))
        }
        "openExternal" -> {
            val url = message["data"]?.jsonObject?.get("url")
                ?.jsonPrimitive?.content ?: return
            BrowserUtil.browse(url)
        }
        "continueChat" -> {
            // Stub: Phase 7 implements TerminalManager. Phase 5 wires the call.
            val sessionId = message["data"]?.jsonObject?.get("sessionId")
                ?.jsonPrimitive?.content ?: return
            val projectPath = message["data"]?.jsonObject?.get("projectPath")
                ?.jsonPrimitive?.content
            // TerminalManager.getInstance(project).resumeSession(sessionId, projectPath)
            // For Phase 5: log stub call
        }
    }
}
```

### Sending Conversation Data to Webview

```kotlin
// Source: PLAYBOOK.md §8.3 loadConversationData()
private fun loadConversationData() {
    project.service<CoroutineScope>().launch {
        val conversation = HistoryService.getInstance(project)
            .loadConversation(conversationId) ?: return@launch
        val json = Json.encodeToString(conversation)
        withContext(Dispatchers.EDT) {
            sendToWebview("loadConversation", json)
        }
    }
}

fun sendToWebview(type: String, data: String) {
    browser.cefBrowser.executeJavaScript(
        "if (window.__pluginMessageCallback) { window.__pluginMessageCallback({ type: '$type', data: $data }); }",
        browser.cefBrowser.url, 0
    )
}
```

### Export Dialog from Viewer

```kotlin
// Source: PLAYBOOK.md §8.3 exportConversation()
private fun exportConversation(format: ExportFormat) {
    project.service<CoroutineScope>().launch {
        val conversation = HistoryService.getInstance(project)
            .loadConversation(conversationId) ?: return@launch
        val content = ExportFormatter.buildExportContent(conversation, format)
        withContext(Dispatchers.EDT) {
            val descriptor = FileSaverDescriptor(
                "Export Conversation", "Save conversation",
                content.extension)
            val dialog = FileChooserFactory.getInstance()
                .createSaveFileDialog(descriptor, project)
            val result = dialog.save(null as VirtualFile?, content.defaultFilename)
            result?.file?.writeText(content.content)
        }
    }
}
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| JavaFX WebView for rich UI | JCEF (JBCefBrowser) | 2025.1 | JavaFX completely removed; JCEF is now the only option |
| `CefLocalRequestHandler` + `CefStreamResourceHandler` | `JBCefStreamResourceHandler` (com.intellij.ui.jcef.utils) | ~2025.2 deprecation | Old classes deprecated; use new API to avoid future removal |
| `StartupUiUtil.isUnderDarcula()` for theme detection | `JBColor.isBright()` | Unspecified | Old method deprecated; `JBColor.isBright()` is public stable API |
| In-process JCEF (pre-2025.1) | Out-of-process JCEF (default 2025.1+) | 2025.1 | Can cause NPE in JBCefJSQuery.create(); workaround: `-Dide.browser.jcef.out-of-process.enabled=false` |

**Deprecated/outdated:**
- `CefLocalRequestHandler`: deprecated, use `JBCefStreamResourceHandler`
- `CefStreamResourceHandler`: deprecated, use `JBCefStreamResourceHandler`
- `JavaFX WebView`: completely removed in 2025.1
- `StartupUiUtil.isUnderDarcula()`: deprecated

---

## Open Questions

1. **IJPL-186252 status in 2025.3**
   - What we know: NPE reported in 2025.1 with out-of-process JCEF; workaround is `-Dide.browser.jcef.out-of-process.enabled=false`
   - What's unclear: Whether the JetBrains team fixed it in 2025.2 or 2025.3 before our target build (253.x)
   - Recommendation: Wrap `JBCefJSQuery.create()` in try/catch unconditionally; test both with and without the VM flag during manual testing

2. **JBCefStreamResourceHandler exact constructor signature for 2025.3**
   - What we know: Class is in `com.intellij.ui.jcef.utils` package; replaces `CefStreamResourceHandler`
   - What's unclear: Whether the Kotlin import path and constructor are identical to `CefStreamResourceHandler` or differ
   - Recommendation: Verify at implementation time against 2025.3 platform sources; if constructor differs, adapter may be needed

3. **LightVirtualFile identity for tab deduplication**
   - What we know: `FileEditorManager.openFile()` checks virtual file identity for tab matching
   - What's unclear: Whether path-based equality on `LightVirtualFile` suffices or a `ConcurrentHashMap<conversationId, LightVirtualFile>` is required
   - Recommendation: Use a project-level map cached in `ConversationEditorProvider` or a companion object to deduplicate

4. **TerminalManager stub for VIEW-10 (`continueChat`)**
   - What we know: `continueChat` bridge message should call `TerminalManager.resumeSession()` (Phase 7)
   - What's unclear: Whether Phase 5 should compile with a no-op stub or reference a not-yet-existent class
   - Recommendation: Create a minimal `TerminalManager` stub class in Phase 5 that logs "Coming in Phase 7" — avoids compilation errors and keeps the bridge wiring complete

---

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 (BasePlatformTestCase) + JUnit 5 (Jupiter) — both configured |
| Config file | build.gradle.kts — `useJUnitPlatform()` with vintage engine |
| Quick run command | `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test --tests "com.claudehistory.ui.webview.*"` |
| Full suite command | `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| VIEW-01 | Editor tab opens for ConversationFileType | integration (BasePlatformTestCase) | `./gradlew test --tests "*.ConversationEditorProviderTest"` | ❌ Wave 0 |
| VIEW-06 | bridge.ts auto-detects pluginBridge (unit) | unit (Vitest in webview/) | `cd webview && npm test` | ❌ Wave 0 |
| VIEW-07 | copyMessage calls CopyPasteManager | unit (mock) | `./gradlew test --tests "*.ConversationWebViewPanelTest"` | ❌ Wave 0 |
| VIEW-12 | Dispose chain verified (no Disposer leak) | unit | `./gradlew test --tests "*.DisposalTest"` | ❌ Wave 0 |
| VIEW-13 | Fallback panel shown when JCEF unavailable | unit (mock JBCefApp) | `./gradlew test --tests "*.FallbackPanelTest"` | ❌ Wave 0 |
| VIEW-02,03,04,05 | Webview rendering, markdown, tool cards | manual | `./gradlew runIde` | N/A — manual |
| VIEW-08 | Export dialog opens | manual | `./gradlew runIde` | N/A — manual |
| VIEW-09 | BrowserUtil.browse() called with URL | unit (mock BrowserUtil) | `./gradlew test --tests "*.WebViewPanelTest"` | ❌ Wave 0 |
| VIEW-10 | continueChat stub logs/calls stub | unit | `./gradlew test --tests "*.BridgeHandlerTest"` | ❌ Wave 0 |
| VIEW-11 | CSS variables injected with correct theme | unit | `./gradlew test --tests "*.ThemeInjectionTest"` | ❌ Wave 0 |

**Note:** JCEF tests that require `JBCefBrowser` construction MUST use `BasePlatformTestCase` (not pure JUnit 5) because the JCEF subsystem requires the IntelliJ platform to be initialized. Mock JCEF availability with system property `ide.browser.jcef.enabled=false` to test fallback path without platform.

### Sampling Rate
- **Per task commit:** `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test`
- **Per wave merge:** Full suite + `./gradlew runIde` manual smoke test
- **Phase gate:** Full suite green + manual JCEF integration test before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `src/test/kotlin/com/claudehistory/ui/webview/ConversationEditorProviderTest.kt` — covers VIEW-01
- [ ] `src/test/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanelTest.kt` — covers VIEW-07, VIEW-09, VIEW-10, VIEW-11
- [ ] `src/test/kotlin/com/claudehistory/ui/webview/DisposalTest.kt` — covers VIEW-12
- [ ] `src/test/kotlin/com/claudehistory/ui/webview/FallbackPanelTest.kt` — covers VIEW-13
- [ ] `webview/` React project scaffolding (package.json, vite.config.ts, src/bridge.ts) — required before any React tests
- [ ] Webview build hook in `build.gradle.kts` (Exec task: `cd webview && npm run build`) — needed so Gradle packages React assets into plugin ZIP

---

## Sources

### Primary (HIGH confidence)
- PLAYBOOK.md §8 (Phase 5 — JCEF WebView, Conversation Viewer) — detailed architecture, code templates, quality gates
- PLAYBOOK.md ADR-003 — JCEF + React decision rationale
- `plugins.jetbrains.com/docs/intellij/embedded-browser-jcef.html` — official JCEF SDK docs: JBCefBrowser, JBCefJSQuery, disposal, onLoadEnd pattern
- Project source code: `HistoryService.kt`, `Models.kt`, `ExportFormatter.kt`, `ConversationTreePanel.kt` — current API surface

### Secondary (MEDIUM confidence)
- `platform.jetbrains.com/t/removal-of-deprecated-apis-ceflocalrequesthandler-and-cefstreamresourcehandler/2513` — JBCefStreamResourceHandler as replacement
- `github.com/continuedev/continue` issue #7285 — IJPL-186252 NPE confirmed in 2025.2 (not yet confirmed fixed in 2025.3)
- `intellij-support.jetbrains.com` — JBColor.isBright() as replacement for StartupUiUtil.isUnderDarcula()

### Tertiary (LOW confidence — verify at implementation)
- JBCefStreamResourceHandler constructor signature — inferred from deprecation annotation; verify against 2025.3 platform sources
- IJPL-186252 fix status in 2025.3 — no confirmed resolution found; treat as unfixed

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — JBCefBrowser/JBCefJSQuery patterns confirmed by official docs and PLAYBOOK.md; deprecation of CefLocalRequestHandler confirmed by platform forum
- Architecture: HIGH — ConversationWebViewPanel, FileEditorProvider pattern, bridge injection in onLoadEnd all confirmed by multiple sources
- Pitfalls: HIGH — IJPL-186252 confirmed by Continue.dev issue tracker; memory leak pattern from official disposal docs; fallback from official JBCefApp.isSupported() docs

**Research date:** 2026-03-14
**Valid until:** 2026-06-01 (stable APIs; JCEF deprecation timeline may accelerate)
