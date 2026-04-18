# Phase 6: Folder List Panel — Research

**Researched:** 2026-03-14
**Domain:** IntelliJ Platform JCEF + React webview (second panel, folder-scoped browsing)
**Confidence:** HIGH — all findings verified against live codebase; infrastructure already working in Phase 5

---

<user_constraints>
## User Constraints (from CONTEXT.md)

CONTEXT.md contains only: "All design decisions, API mappings, architecture choices, and quality gates are documented in `PLAYBOOK.md` at the project root. No additional context capture needed."

No locked decisions, discretion areas, or deferred ideas section. All design authority defaults to PLAYBOOK.md + codebase patterns.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| FLDR-01 | Second JCEF panel for browsing conversations within a specific folder | BaseWebViewPanel + FileEditor stack fully reusable; `FolderListWebViewPanel` extends `BaseWebViewPanel`; React app needs a `FolderListView` component rendered when `view=folder-list` URL param is present |
| FLDR-02 | Folder list supports sort and date range filtering | `HistoryService.getFilteredMeta(FilterOptions)` + `ConversationFilters.applySorting()` already work; Kotlin sends filtered list to React; React renders interactive sort/filter controls OR Kotlin re-sends data on filter change (Kotlin-side filtering is simpler and reuses existing logic) |
| FLDR-03 | Active terminal sessions highlighted in folder list | `TerminalManager.isSessionActive(sessionId)` exists; Kotlin includes `isActive: Boolean` per entry in the JSON payload; React renders a visual indicator; Phase 7 delivers TerminalManager — Phase 6 wires the stub that's already present |
</phase_requirements>

---

## Summary

Phase 6 builds a second JCEF panel that opens when a user right-clicks a folder node and selects "Browse Folder". The panel shows all conversations under that folder path, with the same sort and date range filtering as the main tree.

All the hard JCEF infrastructure problems were solved in Phase 5. `BaseWebViewPanel` handles browser construction, Disposer chain, JS query creation (with IJPL-186252 NPE protection), resource handler, bridge injection in `onLoadEnd()`, and `sendToWebview()`. Phase 6 creates a new `FolderListWebViewPanel` that extends `BaseWebViewPanel` exactly as `ConversationWebViewPanel` does.

The single new problem is the React side: the existing webview app serves one view (the conversation detail view). Phase 6 needs a `FolderListView` React component. The simplest approach — given the existing build pipeline — is to add a URL-param based view switch in `App.tsx` (read `?view=folder-list&path=...` from `window.location.search`), add the `FolderListView` component, and add a `ConversationMeta` type to `types.ts`. No second Vite entry point or second bundle needed.

**Primary recommendation:** Extend `BaseWebViewPanel` for `FolderListWebViewPanel`; add `FolderListView` React component selected by URL param; open as a `FolderListFileEditor` (same `FileEditorProvider` pattern as Phase 5) using a dedicated `LightVirtualFile` keyed by folder path. Kotlin sends `loadFolderList` with filtered/sorted `ConversationMeta[]` JSON; React renders the list; user clicks a row to open the conversation viewer (sends `openConversation` to Kotlin).

---

## Standard Stack

### Core (already in project — no new dependencies)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| JBCefBrowser | IntelliJ 2025.3 bundled | JCEF browser host | Already used in Phase 5; only JCEF option since JavaFX removed |
| JBCefJSQuery | IntelliJ 2025.3 bundled | React→Kotlin message channel | Already working via `BaseWebViewPanel.toPluginQuery` |
| React | 18.x (in webview/package.json) | Folder list UI | Already bundled; add FolderListView component |
| Vite | Current (webview/vite.config.ts) | Build tooling | Fixed output names already configured |
| kotlinx.serialization | Current (project dep) | JSON encoding of ConversationMeta list | Already used in ConversationWebViewPanel |

### No New Dependencies Required
Phase 6 adds zero new Gradle dependencies and zero new npm packages. All infrastructure is reused from Phase 5.

### Installation
```bash
# Nothing new to install — all dependencies already present
```

---

## Architecture Patterns

### Recommended Project Structure

**New Kotlin files:**
```
src/main/kotlin/com/claudehistory/ui/webview/
├── BaseWebViewPanel.kt           # EXISTING — no changes
├── ConversationWebViewPanel.kt   # EXISTING — no changes
├── ConversationFileEditor.kt     # EXISTING — no changes
├── ConversationEditorProvider.kt # EXISTING — no changes
├── FolderListWebViewPanel.kt     # NEW: extends BaseWebViewPanel
├── FolderListFileEditor.kt       # NEW: same pattern as ConversationFileEditor
└── FolderListEditorProvider.kt   # NEW: same pattern as ConversationEditorProvider
```

**New React files:**
```
webview/src/
├── App.tsx                       # MODIFY: add view-switch by URL param
├── types.ts                      # MODIFY: add ConversationMeta type for folder list
└── components/
    ├── ConversationView.tsx      # EXISTING — no changes
    ├── MessageCard.tsx           # EXISTING — no changes
    └── FolderListView.tsx        # NEW: renders list of ConversationMeta rows
```

**Context menu change:**
```
src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt
```
The "Browse Folder" stub action in `ConversationTreeActionGroup.getChildren()` must be wired to actually open the `FolderListFileEditor`.

### Pattern 1: FolderListWebViewPanel — Extend BaseWebViewPanel

```kotlin
// src/main/kotlin/com/claudehistory/ui/webview/FolderListWebViewPanel.kt
class FolderListWebViewPanel(
    private val project: Project,
    private val folderPath: String
) : BaseWebViewPanel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val loadingPanel = JBLoadingPanel(BorderLayout(), this)

    override val component: JComponent get() = loadingPanel

    init {
        Disposer.register(this) { scope.cancel() }
        loadingPanel.add(browser.component, BorderLayout.CENTER)
        loadingPanel.startLoading()
        val theme = if (JBColor.isBright()) "light" else "dark"
        // URL param tells React which view to render
        browser.loadURL("http://localhost/index.html?view=folder-list&theme=$theme")
    }

    override fun handleWebviewMessage(messageJson: String) {
        val obj = json.parseToJsonElement(messageJson).jsonObject
        val type = obj["type"]?.jsonPrimitive?.content ?: return
        when (type) {
            "ready" -> loadFolderData()
            "openConversation" -> {
                val sessionId = obj["sessionId"]?.jsonPrimitive?.content ?: return
                // look up meta by sessionId and open via ConversationEditorProvider
                openConversationById(sessionId)
            }
            // future: "sortChanged", "filterChanged" → re-query and re-send
        }
    }

    private fun loadFolderData() {
        scope.launch {
            val service = HistoryService.getInstance(project)
            service.ensureInitialized()
            val settings = HistorySettings.getInstance()
            val allMeta = service.getFilteredMeta(
                FilterOptions(dateRange = settings.dateRange, sortBy = settings.sortOption)
            )
            // Filter to only conversations under this folder path
            val folderMeta = allMeta.filter { it.projectPath.startsWith(folderPath) }
            val payload = json.encodeToString(folderMeta)
            ApplicationManager.getApplication().invokeLater {
                loadingPanel.stopLoading()
                sendToWebview("loadFolderList", payload)
            }
        }
    }

    private fun openConversationById(sessionId: String) {
        val service = HistoryService.getInstance(project)
        val meta = service.getAllMeta().find { it.sessionId == sessionId } ?: return
        val virtualFile = ConversationEditorProvider.getOrCreateVirtualFile(meta)
        ApplicationManager.getApplication().invokeLater {
            FileEditorManager.getInstance(project).openFile(virtualFile, true)
        }
    }
}
```

**Confidence:** HIGH — mirrors `ConversationWebViewPanel` exactly; `BaseWebViewPanel` API verified in codebase.

### Pattern 2: FolderListFileEditor — Same Pattern as ConversationFileEditor

```kotlin
// src/main/kotlin/com/claudehistory/ui/webview/FolderListFileEditor.kt
class FolderListFileEditor(
    private val project: Project,
    private val file: VirtualFile,
    folderPath: String
) : FileEditor, UserDataHolderBase() {

    private val panel: JComponent = if (JBCefApp.isSupported()) {
        FolderListWebViewPanel(project, folderPath).also { p ->
            Disposer.register(this, p)
        }.component
    } else {
        // Simple fallback: label with folder path
        JLabel("JCEF unavailable. Cannot display folder list.", SwingConstants.CENTER)
    }

    override fun getComponent(): JComponent = panel
    override fun getPreferredFocusedComponent(): JComponent = panel
    override fun getName(): String = "Folder: ${file.nameWithoutExtension}"
    override fun isValid(): Boolean = true
    override fun isModified(): Boolean = false
    override fun addPropertyChangeListener(listener: PropertyChangeListener) {}
    override fun removePropertyChangeListener(listener: PropertyChangeListener) {}
    override fun getState(level: FileEditorStateLevel): FileEditorState = FileEditorState.INSTANCE
    override fun setState(state: FileEditorState) {}
    override fun dispose() {}
    override fun getFile(): VirtualFile = file
}
```

### Pattern 3: FolderListEditorProvider — Virtual File Keyed by Folder Path

```kotlin
// src/main/kotlin/com/claudehistory/ui/webview/FolderListEditorProvider.kt
class FolderListEditorProvider : FileEditorProvider, DumbAware {

    companion object {
        // Encode folder path into the virtual file name (sanitized)
        private val cache = ConcurrentHashMap<String, LightVirtualFile>()

        fun getOrCreateVirtualFile(folderPath: String): LightVirtualFile {
            return cache.getOrPut(folderPath) {
                // Use sanitized path as filename; extension distinguishes file type
                val safeName = folderPath.replace("/", "_").trimStart('_')
                LightVirtualFile("$safeName.claude-folder", FolderListFileType.INSTANCE, folderPath)
            }
        }
    }

    override fun accept(project: Project, file: VirtualFile): Boolean =
        file.fileType is FolderListFileType

    override fun createEditor(project: Project, file: VirtualFile): FileEditor {
        val folderPath = file.content // stored as file content in LightVirtualFile
        return FolderListFileEditor(project, file, folderPath)
    }

    override fun getEditorTypeId(): String = "claude-folder-list-viewer"
    override fun getPolicy(): FileEditorPolicy = FileEditorPolicy.HIDE_DEFAULT_EDITOR
}
```

**Note:** `LightVirtualFile` accepts content as constructor arg (3rd param). For `ConversationEditorProvider`, the content is `""` and the ID comes from filename. For `FolderListEditorProvider`, store `folderPath` as the content string and read it back in `createEditor()`. Alternatively, store folderPath as user data on the virtual file using `Key.create()`.

### Pattern 4: React View Switch in App.tsx

```typescript
// webview/src/App.tsx — modified
function getViewParam(): string {
    return new URLSearchParams(window.location.search).get('view') ?? 'conversation';
}

export default function App() {
    const view = getViewParam();

    // ... bridge setup ...

    if (view === 'folder-list') {
        return <FolderListView />;
    }
    return <ConversationView conversation={conversation} />;
}
```

The `?view=folder-list` URL param is set by Kotlin when loading the JCEF URL in `FolderListWebViewPanel.init`.

### Pattern 5: FolderListView React Component (Types)

Add to `webview/src/types.ts`:
```typescript
// Minimal ConversationMeta for folder list rows
export interface ConversationMeta {
    id: string;
    sessionId: string;
    projectPath: string;
    projectName: string;
    preview: string;
    timestamp: string;
    messageCount: number;
    account: string;
    model: string | null;
}
```

`FolderListView.tsx` handles the `loadFolderList` bridge message, stores the array in state, and renders each row with preview, relative date, message count, and an "Open" click handler that sends `openConversation` back to Kotlin.

### Pattern 6: Wiring "Browse Folder" Context Menu Action

In `ConversationTreePanel.ConversationTreeActionGroup.getChildren()`, replace the stub for `PathSegmentNode`:

```kotlin
is PathSegmentNode -> arrayOf(
    object : AnAction("Browse Folder", "Browse folder conversations", AllIcons.Nodes.Folder) {
        override fun getActionUpdateThread() = ActionUpdateThread.BGT
        override fun actionPerformed(e: AnActionEvent) {
            val proj = e.project ?: return
            val virtualFile = FolderListEditorProvider.getOrCreateVirtualFile(node.fullPath)
            ApplicationManager.getApplication().invokeLater {
                FileEditorManager.getInstance(proj).openFile(virtualFile, true)
            }
        }
    }
)
```

### Anti-Patterns to Avoid

- **Registering a second Vite entry point:** Adding a second HTML entry creates two separate bundles (assets/main.js and assets/folder-list.js) requiring a second `BaseWebViewPanel.setupResourceHandler()` path and second Kotlin resource registration. URL param-based view switching with a single bundle is far simpler.
- **Duplicating BaseWebViewPanel logic:** Never copy-paste the resource handler or bridge injection code into `FolderListWebViewPanel`. It already inherits from `BaseWebViewPanel`. The only additions are constructor and `handleWebviewMessage`.
- **Forgetting Disposer registration:** `FolderListWebViewPanel` must be registered with `Disposer.register(fileEditor, panel)` in `FolderListFileEditor.init`, exactly as done in `ConversationFileEditor`. The Disposer chain in `BaseWebViewPanel` then handles browser and JSQuery disposal.
- **Filtering conversations by `startsWith(folderPath)` without normalizing slashes:** If `folderPath` is `users/ronen/project` (no leading slash) and `ConversationMeta.projectPath` is `users/ronen/project/subdir`, `startsWith` works correctly. Verify that the `fullPath` stored in `PathSegmentNode` matches `ConversationMeta.projectPath` format.
- **Calling `ensureInitialized()` from EDT:** `ensureInitialized()` is a suspend function with mutex; always call from a coroutine on `Dispatchers.IO`.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| JCEF setup/teardown | Custom browser lifecycle | `BaseWebViewPanel` (already exists) | Handles IJPL-186252, Disposer chain, resource handler, bridge |
| JS bridge | Custom postMessage protocol | `BaseWebViewPanel.toPluginQuery` + `sendToWebview()` | Already works; proven in 518-conversation smoke test |
| Filtering/sorting | Custom in-React filter logic | `HistoryService.getFilteredMeta(FilterOptions)` + re-send on change | Reuses tested Kotlin logic; single source of truth |
| Virtual file management | Manual file map | `ConcurrentHashMap<String, LightVirtualFile>` cache (same as ConversationEditorProvider) | Prevents duplicate editor tabs |
| File type registry | Manual file extension handling | `FolderListFileType` (mirror of `ConversationFileType`) | Required for FileEditorProvider.accept() |

**Key insight:** The entire JCEF infrastructure is already written and tested. This phase is primarily a React component addition with a thin Kotlin wrapper.

---

## Common Pitfalls

### Pitfall 1: IJPL-186252 NPE in out-of-process JCEF
**What goes wrong:** `JBCefJSQuery.create()` throws NPE when JCEF runs in out-of-process mode (may be fixed in 2025.3, but not confirmed).
**Why it happens:** `BaseWebViewPanel.init` already wraps creation in try/catch and re-throws. `FolderListWebViewPanel` inherits this protection automatically.
**How to avoid:** No action needed — `BaseWebViewPanel` handles it. `FolderListFileEditor` shows a fallback label if `JBCefApp.isSupported()` returns false.
**Warning signs:** IDE event log shows "JBCefJSQuery creation failed" — already logged at WARN level.

### Pitfall 2: Disposer leak if panel not registered
**What goes wrong:** ~100MB per unclosed folder list tab if `FolderListWebViewPanel` is not registered with `Disposer.register()`.
**Why it happens:** JCEF browser process is a native subprocess; not disposing releases native resources.
**How to avoid:** In `FolderListFileEditor.init`, call `Disposer.register(this, panel)` before any other usage.
**Warning signs:** IDE memory grows with each open/close cycle; eventually OOM.

### Pitfall 3: URL param not read — wrong view rendered
**What goes wrong:** `FolderListWebViewPanel` loads `?view=folder-list` but React always renders `ConversationView` because `App.tsx` ignores the URL param.
**Why it happens:** The React app was built before the folder list view existed.
**How to avoid:** Implement `getViewParam()` helper that reads `window.location.search` at module load time. In App.tsx, branch on `view === 'folder-list'` before any `loadConversation` message handling.
**Warning signs:** Panel shows "Loading conversation..." indefinitely.

### Pitfall 4: folderPath → ConversationMeta.projectPath mismatch
**What goes wrong:** `PathSegmentNode.fullPath` (e.g., `users/ronen/project`) does not match the format of `ConversationMeta.projectPath` (e.g., `/users/ronen/project` with leading slash or trailing slash).
**Why it happens:** `ConversationTreeStructure.buildFileTree()` splits by "/" and removes empty segments; path stored in `PathSegmentNode.fullPath` is the segment-joined path without leading slash.
**How to avoid:** Inspect `ConversationScanner` to confirm how `projectPath` is stored. Verify with a `println` in dev that `node.fullPath` prefix-matches at least one `ConversationMeta.projectPath` before opening the panel.
**Warning signs:** Folder list panel opens but shows zero conversations.

### Pitfall 5: FolderListEditorProvider folderPath retrieval
**What goes wrong:** `createEditor()` cannot retrieve `folderPath` from the `LightVirtualFile` because it was not stored in a retrievable location.
**Why it happens:** `LightVirtualFile` content is a `String`; the content is the folderPath itself. Read back as `file.content` in `createEditor()`. However, `LightVirtualFile.content` is the text content of the file, which works fine for storing a path string.
**How to avoid:** Store folderPath as file content in `getOrCreateVirtualFile()`. In `createEditor()`, retrieve via `(file as? LightVirtualFile)?.content ?: file.nameWithoutExtension`. Alternatively, use `file.putUserData(FOLDER_PATH_KEY, folderPath)` for cleaner access.
**Warning signs:** `createEditor()` crashes with null folderPath or opens wrong folder.

### Pitfall 6: EDT violation in coroutine
**What goes wrong:** Calling `HistoryService.ensureInitialized()` from EDT causes coroutine suspension on EDT, potentially freezing the UI.
**Why it happens:** The function acquires a `Mutex` and may block while initialization runs.
**How to avoid:** In `FolderListWebViewPanel.loadFolderData()`, launch on `Dispatchers.IO`. Switch to EDT only for `ApplicationManager.invokeLater { sendToWebview(...) }`.

### Pitfall 7: plugin.xml registration
**What goes wrong:** `FolderListEditorProvider` not registered in `plugin.xml` means `FolderListFileType` files never get the custom editor.
**Why it happens:** IntelliJ discovers `FileEditorProvider` implementations via extension point, not service scan.
**How to avoid:** Add to `plugin.xml`:
```xml
<fileEditorProvider implementation="com.claudehistory.ui.webview.FolderListEditorProvider"/>
```

---

## Code Examples

### ConversationMeta serialization for webview payload

```kotlin
// In FolderListWebViewPanel.loadFolderData()
// ConversationMeta is already @Serializable — just encode the list
val payload = json.encodeToString(ListSerializer(ConversationMeta.serializer()), folderMeta)
sendToWebview("loadFolderList", payload)
```

`ConversationMeta` is `@Serializable` (verified in Models.kt). `kotlinx.serialization.builtins.ListSerializer` needed for top-level list encoding.

### React FolderListView bridge message handler

```typescript
// webview/src/components/FolderListView.tsx
export function FolderListView() {
    const [conversations, setConversations] = useState<ConversationMeta[]>([]);

    useEffect(() => {
        bridge.onMessage((message) => {
            if (message.type === 'loadFolderList') {
                const list: ConversationMeta[] = JSON.parse(message.data as string);
                setConversations(list);
            }
        });
        bridge.postMessage('ready');
    }, []);

    const openConversation = (sessionId: string) => {
        bridge.postMessage('openConversation', { sessionId });
    };

    return (
        <div className="folder-list-container">
            {conversations.map((meta) => (
                <div
                    key={meta.sessionId}
                    className="folder-list-row"
                    onClick={() => openConversation(meta.sessionId)}
                >
                    <span className="row-title">{meta.preview.slice(0, 60)}</span>
                    <span className="row-date">{formatRelativeDate(meta.timestamp)}</span>
                    <span className="row-count">{meta.messageCount} msgs</span>
                </div>
            ))}
        </div>
    );
}
```

### FolderListFileType (new file type, mirror of ConversationFileType)

```kotlin
object FolderListFileType : FileType {
    override fun getName() = "claude-folder-list"
    override fun getDescription() = "Claude Folder List"
    override fun getDefaultExtension() = "claude-folder"
    override fun getIcon() = AllIcons.Nodes.Folder
    override fun isBinary() = false

    @JvmField val INSTANCE = FolderListFileType
}
```

---

## State of the Art

| Old Approach (Playbook Draft) | Current Approach (Phase 5 Result) | Impact on Phase 6 |
|-------------------------------|----------------------------------|-------------------|
| `BaseWebViewPanel` with `initializeJcef(htmlResourcePath)` method | `BaseWebViewPanel` with single shared resource handler for `/webview/` classpath dir | Phase 6 inherits the single-bundle approach; same resource handler serves both views via URL param |
| Separate `webview-list/` React source | Single `webview/` with view-param routing | No second Vite config needed; simpler build |
| `lateinit var toPluginQuery` | `val toPluginQuery` initialized in `init` block | Already done; Phase 6 inherits |

**Deprecated/outdated (from playbook that was superseded by Phase 5 implementation):**
- Playbook Section 9.2 shows `BaseWebViewPanel` with `initializeJcef(htmlResourcePath)` taking a resource path parameter — the actual implementation uses a fixed `/webview/` classpath prefix in a single resource handler. Phase 6 must NOT add a second resource handler registration.
- Playbook Section 9.1 mentions `webview-list/` as a separate React project — superseded by single-bundle view-param approach.

---

## Open Questions

1. **folderPath format consistency**
   - What we know: `PathSegmentNode.fullPath` is built by joining segments with `/` (no leading slash). `ConversationMeta.projectPath` is set by `ConversationScanner`.
   - What's unclear: Whether `ConversationScanner` stores projectPath with or without leading slash; whether it exactly matches `fullPath` or requires a prefix match.
   - Recommendation: Verify in `ConversationScanner.kt` before writing the filter predicate. Use `startsWith` with normalized path (no trailing slash on folderPath).

2. **FolderListEditorProvider folderPath storage strategy**
   - What we know: `LightVirtualFile` accepts content as 3rd constructor argument; `ConversationEditorProvider` uses `""` and derives ID from filename. Two approaches for folderPath: (a) store as file content, (b) use `UserData` with a `Key`.
   - What's unclear: Which approach is cleaner given IntelliJ platform serialization of virtual files across restarts.
   - Recommendation: Use approach (a) — store folderPath as file content. It's simpler and `LightVirtualFile` is in-memory only anyway.

3. **FLDR-03 terminal session highlighting dependency on Phase 7**
   - What we know: `TerminalManager.isSessionActive(sessionId)` exists as a stub in the current codebase. It returns `false` always until Phase 7 wires real terminal tracking.
   - What's unclear: Whether FLDR-03 should be deferred until Phase 7 or wired as an always-false stub in Phase 6 that lights up automatically when Phase 7 completes.
   - Recommendation: Wire the stub now. Kotlin includes `isActive: false` in the payload for all rows. When Phase 7 populates `TerminalManager.activeSessions`, the next panel open will show correct state. No Phase 6 rework needed.

---

## Validation Architecture

`nyquist_validation` is enabled in `.planning/config.json`.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 4 via `BasePlatformTestCase` (established in Phase 0) |
| Config file | `build.gradle.kts` — `useJUnitPlatform()` with vintage engine |
| Quick run command | `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test --tests "com.claudehistory.*FolderList*"` |
| Full suite command | `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| FLDR-01 | "Browse Folder" context menu action opens FolderListFileEditor | Manual smoke test | N/A — requires IDE launch | ❌ Wave 0 |
| FLDR-01 | FolderListWebViewPanel extends BaseWebViewPanel, Disposer chain registered | Unit | `./gradlew test --tests "*.FolderListWebViewPanelTest"` | ❌ Wave 0 |
| FLDR-01 | FolderListEditorProvider.accept() returns true for FolderListFileType | Unit | `./gradlew test --tests "*.FolderListEditorProviderTest"` | ❌ Wave 0 |
| FLDR-02 | loadFolderData() filters meta to only conversations matching folderPath | Unit | `./gradlew test --tests "*.FolderListWebViewPanelTest.testFolderFilter"` | ❌ Wave 0 |
| FLDR-03 | Payload includes isActive field (always false while Phase 7 unimplemented) | Unit | `./gradlew test --tests "*.FolderListWebViewPanelTest.testSessionHighlightStub"` | ❌ Wave 0 |
| FLDR-01 | JCEF disposal — no browser leak after open/close | Manual smoke test | N/A — requires IDE launch | N/A |
| FLDR-02 | Sort/filter produces correct ordering (uses existing ConversationFilters tests) | Unit (existing) | `./gradlew test --tests "*.ConversationFiltersTest*"` | ✅ |

**Note on JCEF tests:** `BasePlatformTestCase` cannot exercise real JCEF browser panels (requires native rendering). JCEF-specific tests (disposal, bridge messages) must be manual smoke tests. Unit tests can exercise the Kotlin logic (filter predicate, payload construction, message dispatch) by mocking `HistoryService`.

### Sampling Rate
- **Per task commit:** `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test --tests "com.claudehistory.*FolderList*"`
- **Per wave merge:** `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test`
- **Phase gate:** Full suite green + manual smoke test (open 3 folder panels, close all, verify memory/no crash) before `/gsd:verify-work`

### Manual Smoke Test Protocol (FLDR-01, FLDR-02, Disposal)

1. `./gradlew runIde` — launch WebStorm
2. Open "Claude History" tool window; wait for tree to load
3. Right-click any folder node → "Browse Folder" → panel opens in editor tab
4. Verify list renders conversations from that folder only
5. Change sort in the panel (or verify panel uses tree's current settings)
6. Close the panel tab
7. Repeat steps 3–6 ten times — no IDE slowdown or OOM indicates disposal is working
8. Open two different folder panels simultaneously — each shows different folder's conversations

### Wave 0 Gaps

- [ ] `src/test/kotlin/com/claudehistory/ui/webview/FolderListWebViewPanelTest.kt` — covers FLDR-01 (filter logic), FLDR-02 (sort/filter application), FLDR-03 (isActive stub)
- [ ] `src/test/kotlin/com/claudehistory/ui/webview/FolderListEditorProviderTest.kt` — covers FLDR-01 (virtual file creation, accept(), duplicate tab prevention)

---

## Sources

### Primary (HIGH confidence)
- Live codebase: `BaseWebViewPanel.kt` — verified JCEF infrastructure, Disposer chain, resource handler, bridge injection pattern
- Live codebase: `ConversationWebViewPanel.kt` — verified subclass pattern (constructor, scope, loadingPanel, init, handleWebviewMessage)
- Live codebase: `ConversationFileEditor.kt` + `ConversationEditorProvider.kt` — verified FileEditor/FileEditorProvider pattern
- Live codebase: `ConversationTreePanel.kt` — verified "Browse Folder" stub location and PathSegmentNode context
- Live codebase: `HistoryService.kt` — verified `getFilteredMeta(FilterOptions)` and `getAllMeta()` API
- Live codebase: `Models.kt` — verified `ConversationMeta` is `@Serializable` with all required fields
- Live codebase: `webview/src/App.tsx`, `bridge.ts`, `types.ts` — verified existing React structure and bridge protocol
- Live codebase: `webview/vite.config.ts` — verified single-bundle output, fixed asset names
- PLAYBOOK.md Section 9 — verified Phase 6 intent (FolderListWebViewPanel, same bridge pattern)

### Secondary (MEDIUM confidence)
- PLAYBOOK.md Section 9 notes the playbook draft proposed a separate `webview-list/` React project and `initializeJcef(htmlResourcePath)` — both superseded by Phase 5's actual implementation. The URL-param routing approach is inferred as the correct current approach based on the single-bundle build pipeline.

### Tertiary (LOW confidence)
- `LightVirtualFile.content` as folderPath storage: inferred from IntelliJ platform behavior; verified by reading ConversationEditorProvider which uses content as `""`. The alternative (UserData Key) is more idiomatic but adds boilerplate.

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — zero new dependencies; all infrastructure verified in live codebase
- Architecture: HIGH — FileEditor + FileEditorProvider pattern directly mirrored from Phase 5; URL param view-switch is straightforward React
- Pitfalls: HIGH — IJPL-186252 and Disposer pitfalls inherited/documented from Phase 5; folder path mismatch is a genuine risk that must be verified

**Research date:** 2026-03-14
**Valid until:** 2026-04-14 (stable IntelliJ platform APIs; no fast-moving dependencies)
