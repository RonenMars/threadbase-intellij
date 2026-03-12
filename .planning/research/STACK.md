# Technology Stack

**Project:** Claude History — IntelliJ Platform Plugin
**Researched:** 2026-03-12
**Research Mode:** Ecosystem / Stack Dimension

---

## Recommended Stack

### Build System

| Technology | Version | Purpose | Why |
|------------|---------|---------|-----|
| Gradle | 8.13+ (latest: 8.14.4) | Build system | IntelliJ Platform Gradle Plugin 2.x requires Gradle 8.13+ minimum; do NOT upgrade to Gradle 9.x yet — IntelliJ Platform Gradle Plugin 2.12 only specifies Gradle 8.13+ as minimum and Gradle 9 compatibility has not been confirmed |
| IntelliJ Platform Gradle Plugin | **2.12.0** (released 2026-03-06) | IntelliJ platform integration, packaging, signing, publishing | Latest stable; the new `intellijPlatform {}` DSL replaces all legacy `intellij {}` config; 2.x is mandatory for new projects (1.x deprecated) |

**Confidence:** HIGH — verified via Gradle Plugin Portal and JetBrains official docs.

**Critical note on plugin ID:** Use `id("org.jetbrains.intellij.platform")` not the old `id("org.jetbrains.intellij")`. These are different plugins.

### Kotlin

| Technology | Version | Purpose | Why |
|------------|---------|---------|-----|
| Kotlin JVM | **2.1.x** (use 2.1.21 or the version bundled with your IDE) | Plugin language | Kotlin 2.x is **required** for IntelliJ Platform 2025.1+. However, use Kotlin 2.1.x rather than 2.3.x — IntelliJ 2025.3 bundles Kotlin 2.2.20; using a compiler version significantly newer than the bundled version risks classloader conflicts. Kotlin 2.1.x is safe and fully compatible. |
| Kotlin serialization compiler plugin | **match Kotlin version** | Enable `@Serializable` annotation processing | Must match your Kotlin version exactly |
| JVM toolchain | **Java 21** | Compile target and runtime JDK | IntelliJ 2025.3 runs on JDK 21; toolchain 21 is mandatory for this target range |

**Confidence:** HIGH — Kotlin 2.x requirement verified via official JetBrains SDK docs. Bundled Kotlin 2.2.20 in 2025.3 verified via JetBrains Platform forum.

**Why NOT Kotlin 2.3.x:** IntelliJ Platform 2025.3 bundles Kotlin 2.2.20. The bundled stdlib must not be overridden. Kotlin 2.3.10 (latest stable as of this research) is a minor version ahead and should work, but the IntelliJ Platform Gradle Plugin does not yet officially document 2.3.x as tested. Pin to 2.1.x for safety, or 2.2.x if needed for a specific feature.

### Core Libraries

| Library | Version | Purpose | Why |
|---------|---------|---------|-----|
| `kotlinx-coroutines-core` | **bundled (do not declare `implementation`)** | Async file I/O, service lifecycle, EDT dispatching | IntelliJ Platform bundles a **patched fork** (`intellij-deps-kotlinx.coroutines`) — plugins must use this bundled version, not their own. Declare `compileOnly` if you need IDE-level autocomplete in build, but do NOT ship your own copy. |
| `kotlinx-serialization-json` | **1.7.3** | JSONL parsing — `Json.decodeFromString`, `Json.parseToJsonElement`, `decodeToSequence` for streaming | Version 1.7.3 is what the PLAYBOOK specifies and is compatible with Kotlin 2.1.x. Version 1.8.x and 1.10.x are available but require Kotlin 2.1+/2.3+ respectively. 1.7.3 is safe. Declare as `implementation` (serialization is NOT bundled by the platform). |
| Apache Lucene `lucene-core` | **9.12.3** | Full-text search index engine | 9.12.3 is the latest 9.x stable (released 2025-09-27). Do NOT use 10.x — Panama FFI incubator features in Lucene 10 conflict with IntelliJ platform classloader restrictions. |
| Apache Lucene `lucene-queryparser` | **9.12.3** | Query string parsing (fuzzy, phrase, wildcard) | Same version as lucene-core; must match exactly. |
| Apache Lucene `lucene-analysis-common` | **9.12.3** | StandardAnalyzer, stemming, tokenization | Same version. Required for StandardAnalyzer used in indexing. |

**Confidence:** HIGH for Lucene 9.12.3 (verified via lucene.apache.org). MEDIUM for kotlinx-serialization 1.7.3 (verified compatible; 1.8+ available but untested against this platform bundle). HIGH for coroutines bundling requirement (verified via official SDK docs and GitHub issue #1573).

### JCEF (Web Content Rendering)

| Technology | Version | Purpose | Why |
|------------|---------|---------|-----|
| JCEF (bundled with IntelliJ) | Platform-provided | Conversation viewer, folder list panel | The **only** supported web rendering technology for IntelliJ plugins since 2025.1 removed JavaFX Runtime. Do not add as a Gradle dependency — it is part of the IntelliJ Platform. |
| React + TypeScript | 18.x (as in existing webview-ui) | Conversation viewer UI | Existing webview-ui from VSCode extension is ~800 LOC. Reuse with thin bridge adapter replacing `acquireVsCodeApi()` with `window.pluginBridge`. |
| Vite | Latest stable (as used by existing project) | Build tool for webview-ui | Used by existing VSCode extension webview-ui. Keep consistent. |

**Confidence:** HIGH for JCEF as mandatory (official SDK docs). MEDIUM for React/Vite reuse (project decision, not researched separately).

**Critical JCEF caveats:**
1. Always call `JBCefApp.isSupported()` before instantiating any JCEF browser. The check can return false in Android Studio, JetBrains Gateway, and remote dev scenarios.
2. Out-of-process JCEF mode was introduced in 2025.1. This mode has known stability issues. If webview behavior is erratic, add `-Dide.browser.jcef.out-of-process.enabled=false` to IDE VM options during development.
3. JCEF browsers must be disposed explicitly via `Disposer.register()` — failure to do so causes memory leaks and lingering Chromium processes.
4. Use `JBCefScrollbarsHelper.buildScrollbarsStyle()` to inject IDE-themed scrollbar CSS into the webview.
5. Bridge JavaScript ↔ Kotlin via `JBCefJSQuery` — do NOT attempt `executeJavaScript` for bidirectional communication; it is fire-and-forget only.

### Swing Tree (Sidebar)

| Technology | Version | Purpose | Why |
|------------|---------|---------|-----|
| `SimpleTreeStructure` + `SimpleNode` | Platform-provided | Tree data model | JetBrains-recommended pattern for custom trees. `SimpleNode` handles equality/icon/children. Do NOT use raw `DefaultMutableTreeNode`. |
| `AsyncTreeModel` | Platform-provided | Non-blocking tree rendering | Wraps `StructureTreeModel` and delegates background calls off EDT. **Required** for any tree with I/O or slow operations — using `StructureTreeModel` directly on the EDT causes freezes and `IllegalStateException`. |
| `com.intellij.ui.treeStructure.Tree` | Platform-provided | JComponent subclass with speed search | Use `com.intellij.ui.treeStructure.Tree` not `javax.swing.JTree`. Gets speed search, proper IDE L&F, and platform keyboard shortcuts for free. |

**Confidence:** MEDIUM — pattern confirmed by official SDK docs and community posts; specific class APIs stable across 2025.x releases.

**Critical tree caveat:** `StructureTreeModel` must only be mutated on EDT. Wrap with `AsyncTreeModel` to permit background loading. When updating nodes, override `SimpleNode.getEqualityObjects()` to prevent tree collapse on refresh.

### Terminal Integration

| Technology | Version | Purpose | Why |
|------------|---------|---------|-----|
| Terminal plugin (`org.jetbrains.plugins.terminal`) | Bundled plugin — declare via `bundledPlugin()` | Open terminal tabs and send `claude --resume <session>` commands | The reworked terminal became default in 2025.2; the public API shipped in 2025.3. |
| `TerminalToolWindowTabsManager` | Platform 2025.3+ API | Create terminal tabs programmatically | New stable API for tab creation. Access via `TerminalToolWindowTabsManager.getInstance(project)`. |
| `TerminalView.sendText()` / `TerminalSendTextBuilder` | Platform 2025.3+ API | Send commands to terminal | Use `shouldExecute()` on the builder to append newline and execute. |

**Confidence:** MEDIUM — API confirmed via JetBrains Platform announcement thread for 2025.3 reworked terminal. API is marked experimental, so it may change in 2026.1.

**Critical terminal caveat:** Do NOT cast `TerminalWidget` to implementation types (`TerminalWidgetBridge`, `TerminalWidgetImpl`, `ReworkedTerminalWidget`). Work exclusively through the `TerminalWidget` interface and the `TerminalToolWindowTabsManager`/`TerminalView` abstractions. Casting broke between 2025.1 and 2025.2 when the reworked terminal shipped.

### Coroutines in Plugin Context

| Dispatcher | Use Case |
|-----------|---------|
| `Dispatchers.Default` | CPU-bound work — Lucene indexing, JSON parsing, data transformation |
| `Dispatchers.IO` | File I/O — reading JSONL files from `~/.claude/projects/` |
| `Dispatchers.EDT` | All UI updates — tree node refresh, JCEF calls, JLabel updates |
| `Dispatchers.Main` | Avoid in plugin code — read/write actions are forbidden here; use `Dispatchers.EDT` instead |

**Service scope pattern (mandatory):**
```kotlin
@Service(Service.Level.PROJECT)
class HistoryService(
    private val project: Project,
    private val cs: CoroutineScope  // injected by IntelliJ DI
) {
    fun loadConversations() {
        cs.launch(Dispatchers.IO) {
            val data = readJsonlFiles()
            withContext(Dispatchers.EDT) {
                updateTree(data)
            }
        }
    }
}
```

Do NOT call `Application.getCoroutineScope()` or `Project.getCoroutineScope()` directly — these are deprecated and cause class leak risks. Inject `CoroutineScope` via constructor.

**Confidence:** HIGH — verified via official IntelliJ Platform SDK coroutines docs.

### Persistent State

| Technology | Purpose | Why |
|------------|---------|-----|
| `PersistentStateComponent<T>` | Store user preferences (sort order, selected profile, window state) across IDE restarts | Platform-native persistence; serializes to XML in `.idea/` workspace file automatically. No external dependency needed. |

Register services with `@State` and `@Storage` annotations. State classes should be plain data classes (no behavior). Use `@Storage(StoragePathMacros.WORKSPACE_FILE)` for project-level state.

### Testing

| Library | Version | Purpose | Why |
|---------|---------|---------|-----|
| JUnit Jupiter | **5.11.4** | Unit test runner | JUnit 5 is the IntelliJ Platform test framework's recommended runner; use `useJUnitPlatform()` in Gradle. JUnit 6 exists (6.0.3 as of 2026-02-15) but is too new — IntelliJ platform test infrastructure is built on JUnit 5. |
| MockK | **1.14.9** | Kotlin mocking | Kotlin-native mocking library with coroutine support. JUnit 5 extension: `@ExtendWith(MockKExtension::class)`. Prefer over Mockito for Kotlin code. |
| `BasePlatformTestCase` | Platform-provided | IntelliJ platform integration tests | "Light" test case — creates lightweight in-memory project. Required for testing anything that touches IntelliJ APIs (services, actions, tree nodes). |
| `TestFrameworkType.Platform` | Resolved via `intellijPlatform.testFramework(...)` | Test infrastructure for BasePlatformTestCase | Declare in `intellijPlatform {}` dependencies block, not as a regular `testImplementation`. |

**Confidence:** HIGH for JUnit 5.11.4 and MockK 1.14.9 (both verified via Maven search results).

---

## Alternatives Considered

| Category | Recommended | Alternative | Why Not |
|----------|-------------|-------------|---------|
| Build plugin | `org.jetbrains.intellij.platform` 2.12 | `org.jetbrains.intellij` 1.x | 1.x is deprecated, not supported for new projects targeting 2024.2+ |
| Search engine | Apache Lucene 9.12.3 | Lucene 10.x | Panama FFI incubator conflicts with IntelliJ classloader; 10.x not supported |
| Search engine | Apache Lucene 9.12.3 | FlexSearch (JS), Tantivy (Rust JNI), CQEngine | All require non-JVM runtimes or lack tokenization/stemming |
| Web rendering | JCEF (bundled) | JavaFX WebView | Removed from IntelliJ Platform in 2025.1; not available |
| Sidebar UI | Swing SimpleTreeStructure | JCEF-based tree | JCEF is heavier, loses native keyboard nav, speed search, and accessibility |
| Mocking | MockK | Mockito | MockK has native Kotlin DSL, coroutine support, no Java reflection workarounds needed |
| State persistence | `PersistentStateComponent` | Manual JSON file, SQLite | Platform-native solution requires zero dependencies and integrates with IDE sync |
| JSONL streaming | `kotlinx-serialization-json decodeToSequence` | Manual `BufferedReader.lines()` | `decodeToSequence` provides lazy per-line parsing; JSONL is whitespace-delimited objects which this API handles natively |
| Kotlin version | 2.1.x | 2.3.x (latest stable) | 2025.3 bundles Kotlin 2.2.20; using a newer version risks classloader conflicts with bundled stdlib |

---

## Complete build.gradle.kts Reference

```kotlin
plugins {
    id("org.jetbrains.kotlin.jvm") version "2.1.21"
    id("org.jetbrains.intellij.platform") version "2.12.0"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.1.21"
}

group = "com.claudehistory"
version = "1.0.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        webstorm("2025.3")
        bundledPlugin("org.jetbrains.plugins.terminal")
        bundledPlugin("com.intellij.platform.images")
        instrumentationTools()
        testFramework(TestFrameworkType.Platform)
    }

    // Search — Lucene 9.x (NOT 10.x)
    implementation("org.apache.lucene:lucene-core:9.12.3")
    implementation("org.apache.lucene:lucene-queryparser:9.12.3")
    implementation("org.apache.lucene:lucene-analysis-common:9.12.3")

    // Serialization — NOT bundled by platform, safe to ship
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // Coroutines — DO NOT declare as implementation; bundled by platform
    // compileOnly only if IDE complains about missing types:
    // compileOnly("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")

    // Testing
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testImplementation("io.mockk:mockk:1.14.9")
}

kotlin {
    jvmToolchain(21)
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "253"    // WebStorm/IDEA 2025.3
            untilBuild = "263.*"  // through 2026.3
        }
    }

    signing {
        certificateChainFile = providers.environmentVariable("CERTIFICATE_CHAIN_FILE")
            .map { file(it) }
        privateKeyFile = providers.environmentVariable("PRIVATE_KEY_FILE")
            .map { file(it) }
        password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }
}

tasks {
    val buildWebview by registering(Exec::class) {
        workingDir = file("webview")
        commandLine("npm", "run", "build")
        inputs.dir("webview/src")
        outputs.dir("webview/dist")
    }

    processResources {
        dependsOn(buildWebview)
    }

    test {
        useJUnitPlatform()
    }
}
```

---

## Key Version Decisions with Rationale

### Why Lucene 9.12.3 not 9.12.1

9.12.3 was released 2025-09-27 (versus 9.12.1 from earlier in 2025). The PLAYBOOK specifies 9.12.1 but 9.12.3 is the current 9.x stable and includes bug fixes for JDK24+ compatibility and vector query handling. Bump to .3.

### Why kotlinx-coroutines is NOT in `implementation`

IntelliJ Platform ships a patched version of kotlinx-coroutines (`intellij-deps-kotlinx.coroutines`) that the IDE itself depends on. Adding `implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:...")` includes a SECOND copy of coroutines on the classpath, which causes classloader conflicts and `ClassCastException` when your coroutine types interact with platform APIs. The platform Gradle Plugin 2.x also raises a warning for this (GitHub issue #1573). Omit the explicit dependency entirely — the bundled version is visible at compile time via the platform classpath.

### Why Kotlin 2.1.x not 2.3.x

Kotlin 2.3.10 is the latest stable as of research date. But IntelliJ Platform 2025.3 bundles Kotlin stdlib 2.2.20. The Kotlin stdlib must not be duplicated. If your compiler is 2.3.x and the bundled runtime is 2.2.x, there is potential for stdlib API divergence. The safe choice for a first-version plugin is Kotlin 2.1.21 — it is within the 2.x requirement, produces Kotlin 2.x bytecode, and uses K2 compiler, while staying behind the bundled runtime version.

---

## Sources

- [IntelliJ Platform Gradle Plugin 2.x — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html) — HIGH confidence
- [IntelliJ Platform Gradle Plugin on Gradle Plugin Portal](https://plugins.gradle.org/plugin/org.jetbrains.intellij.platform) — HIGH confidence (latest version 2.12.0 confirmed)
- [Embedded Browser (JCEF) — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/embedded-browser-jcef.html) — HIGH confidence
- [Coroutine Dispatchers — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/coroutine-dispatchers.html) — HIGH confidence
- [Coroutine Scopes — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/coroutine-scopes.html) — HIGH confidence
- [Kotlin Coroutines in Plugin — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/kotlin-coroutines.html) — HIGH confidence
- [Using Kotlin — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/using-kotlin.html) — HIGH confidence
- [Embedded Terminal — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/embedded-terminal.html) — HIGH confidence
- [Reworked Terminal API available in 2025.3 — JetBrains Platform Forum](https://platform.jetbrains.com/t/reworked-terminal-api-is-available-in-2025-3/3159/1) — MEDIUM confidence (API marked experimental)
- [Apache Lucene Core News — lucene.apache.org](https://lucene.apache.org/core/corenews.html) — HIGH confidence (9.12.3 release confirmed)
- [kotlinx-serialization-json — Maven Central](https://central.sonatype.com/artifact/org.jetbrains.kotlinx/kotlinx-serialization-json) — HIGH confidence (1.7.3 / 1.10.0 latest)
- [kotlinx-coroutines-core — Maven Central](https://central.sonatype.com/artifact/org.jetbrains.kotlinx/kotlinx-coroutines-core) — HIGH confidence (1.10.2 latest, but NOT to be shipped with plugin)
- [MockK Releases — GitHub](https://github.com/mockk/mockk/releases) — HIGH confidence (1.14.9 latest)
- [Kotlin versions for 2025.3 — JetBrains Platform Forum](https://platform.jetbrains.com/t/kotlin-versions-for-2025-3/2789) — MEDIUM confidence (bundled Kotlin 2.2.20 confirmed)
- [IntelliJ Platform API Incompatible Changes 2025 — Official SDK Docs](https://plugins.jetbrains.com/docs/intellij/api-changes-list-2025.html) — HIGH confidence
- [kotlinx-coroutines should not be added explicitly — GitHub Issue #1573](https://github.com/JetBrains/intellij-platform-gradle-plugin/issues/1573) — HIGH confidence
