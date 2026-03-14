# Phase 7: Terminal Integration — Research

**Researched:** 2026-03-14
**Domain:** IntelliJ Platform Terminal Plugin API (org.jetbrains.plugins.terminal), build 253 (WebStorm/IDEA 2025.3)
**Confidence:** MEDIUM — core method signatures confirmed via multiple sources; new Reworked Terminal API is explicitly marked experimental by JetBrains

---

<user_constraints>
## User Constraints (from CONTEXT.md)

CONTEXT.md for phase 07 contains only:

> All design decisions, API mappings, architecture choices, and quality gates are documented in `PLAYBOOK.md` at the project root. No additional context capture needed.

No locked decisions, discretion areas, or deferred ideas were specified beyond the PLAYBOOK.
</user_constraints>

---

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| TERM-01 | "Resume in Terminal" action creates new terminal tab with descriptive name | `TerminalToolWindowManager.createShellWidget(workingDir, tabName, true, true)` is the confirmed path; tab name is the second parameter |
| TERM-02 | Terminal sends correct `claude --resume <session-id>` command | `TerminalWidget.sendCommandToExecute(command)` is confirmed stable on both classic and reworked engines |
| TERM-03 | Terminal opens in correct project working directory | First parameter of `createShellWidget` is the working directory string; pass `meta.projectPath`, fall back to `project.basePath` |
| TERM-04 | Account flag included when available (`--account <account>`) | `ConversationMeta.account` is a non-nullable `String`; treat empty string as absent |
| TERM-05 | Active sessions tracked across the plugin | `ConcurrentHashMap<String, String>` in `TerminalManager`; no platform API needed for this |
</phase_requirements>

---

## Summary

Phase 7 implements a single feature: converting the existing `TerminalManager` stub into a real project-level service that creates a terminal tab and sends a `claude --resume` command. The infrastructure is already in place — `TerminalManager.kt` exists at `src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt`, `ConversationWebViewPanel` already calls `TerminalManager.getInstance(project).resumeSession(sessionId, projectPath)`, the tree panel has a stub action at line 334, and `build.gradle.kts` already declares `bundledPlugin("org.jetbrains.plugins.terminal")` and `plugin.xml` already has `<depends>org.jetbrains.plugins.terminal</depends>`.

The implementation requires: (1) converting `TerminalManager` from a manually-constructed non-service into a `@Service(Level.PROJECT)` with injected `CoroutineScope`; (2) wiring `TerminalToolWindowManager.createShellWidget()` + `widget.sendCommandToExecute()`; (3) replacing the stub in `ConversationTreePanel` line 334 with a real action; and (4) registering `TerminalManager` as a project service in `plugin.xml`.

The critical risk is the IntelliJ Reworked Terminal (default since 2025.2): `createShellWidget` still works and returns a `TerminalWidget`, `sendCommandToExecute` is confirmed stable on the `TerminalWidget` interface across both engines, but the new `TerminalToolWindowTabsManager`/`TerminalSendTextBuilder` API (available in 2025.3) is explicitly experimental and subject to change. The PLAYBOOK approach (classic API) is the safe choice for v1.

**Primary recommendation:** Implement using `TerminalToolWindowManager.createShellWidget()` + `TerminalWidget.sendCommandToExecute()` as documented in PLAYBOOK section 7.1. Do not adopt the experimental Reworked Terminal API (`TerminalToolWindowTabsManager`). Have the clipboard+modal fallback for environments where the terminal plugin is unavailable.

---

## Standard Stack

### Core
| Class | Package | Purpose | Why Standard |
|-------|---------|---------|--------------|
| `TerminalToolWindowManager` | `org.jetbrains.plugins.terminal` | Creates new terminal shell tabs | The public manager; `createLocalShellWidget` was deprecated; `createShellWidget` is the current method |
| `TerminalWidget` | `com.intellij.terminal.ui` | Interface for interacting with any terminal tab | Works across Classic, Bridge, and Reworked engines; do not use concrete subtypes |
| `ConcurrentHashMap` | `java.util.concurrent` | Thread-safe active sessions map | No IntelliJ API needed for pure session tracking |

### Supporting
| Class | Package | Purpose | When to Use |
|-------|---------|---------|-------------|
| `TerminalToolWindowTabsManager` | `org.jetbrains.plugins.terminal` | New Reworked Terminal tab management | Do NOT use in v1 — marked experimental in 2025.3 |
| `TerminalSendTextBuilder` | `org.jetbrains.plugins.terminal` | Rich text-send with bracket pasting | Do NOT use in v1 — part of experimental API |
| `CopyPasteManager` | `com.intellij.openapi.ide` | Clipboard access for fallback | Use when `TerminalToolWindowManager` is unavailable |
| `Messages.showInfoMessage` | `com.intellij.openapi.ui` | Modal dialog for fallback | Show clipboard+instructions when terminal unavailable |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `TerminalToolWindowManager.createShellWidget` | `TerminalToolWindowTabsManager.createTabBuilder()` | New API is richer but officially experimental in 2025.3; may break in 2026.x |
| `widget.sendCommandToExecute(cmd)` | `TerminalView.createSendTextBuilder().shouldExecute().send()` | Experimental; richer paste semantics unnecessary for our single-command use case |

**Installation:** No additional dependencies needed. `bundledPlugin("org.jetbrains.plugins.terminal")` already declared in `build.gradle.kts`. `<depends>org.jetbrains.plugins.terminal</depends>` already in `plugin.xml`.

---

## API Status

### Confirmed Working in 2025.3 (build 253)

#### `TerminalToolWindowManager.createShellWidget`

**Status:** AVAILABLE — not deprecated as of 2025.3. `createLocalShellWidget` was deprecated; `createShellWidget` is the replacement.

**Signature (from PLAYBOOK + community verification):**
```kotlin
fun createShellWidget(
    workingDirectory: String?,   // null = use IDE project root
    tabName: String?,            // null = default "Terminal"
    requestFocus: Boolean,       // true = activate/focus new tab
    deferSessionStartUntilUiShown: Boolean  // true = connect (pass true)
): TerminalWidget
```

**Confidence:** MEDIUM — confirmed via PLAYBOOK documentation, community forum posts, and API change documentation showing `createLocalShellWidget` was replaced by `createShellWidget`; actual method signature for the `tabName` and boolean parameters verified through PLAYBOOK cross-reference.

**Return type:** `TerminalWidget` — an interface. In 2025.3 with Reworked Terminal as default, the concrete type may be `ReworkedTerminalWidget` or `TerminalWidgetBridge`. **Never cast to `JBTerminalWidget` or `ShellTerminalWidget`.**

#### `TerminalWidget.sendCommandToExecute`

**Status:** CONFIRMED STABLE — explicitly listed as "supported APIs" on both Classic and Reworked terminal implementations in the JetBrains terminal 2025.2 migration announcement.

**Signature:**
```kotlin
fun sendCommandToExecute(shellCommand: String)
```

**Confidence:** HIGH — confirmed in the official JetBrains "Terminal Implementation Changes From v2025.2" announcement as a method that works across all terminal engine implementations.

**Timing requirement:** The shell must be initialized before `sendCommandToExecute` is called. Use a coroutine `delay(500)` after `createShellWidget` returns before sending the command (per PLAYBOOK 7.1). This is a known community pattern; there is no documented event-based shell-ready callback in the non-experimental API.

#### Dependency Declarations

**Already in place — no changes needed:**

`build.gradle.kts`:
```kotlin
bundledPlugin("org.jetbrains.plugins.terminal")
```

`plugin.xml`:
```xml
<depends>org.jetbrains.plugins.terminal</depends>
```

**Confidence:** HIGH — verified by reading actual files. Both declarations confirmed present.

### Experimental in 2025.3 (DO NOT USE in v1)

`TerminalToolWindowTabsManager.createTabBuilder()` and `TerminalSendTextBuilder` are available in 2025.3 but are **explicitly marked experimental** by JetBrains. The announcement states: "The Reworked Terminal API introduced in 2025.3 is experimental and subject to changes in future releases." Using these in v1 creates a significant upgrade compatibility risk.

---

## Architecture Patterns

### Recommended Project Structure (additions for Phase 7)

```
src/main/kotlin/com/claudehistory/
└── terminal/
    └── TerminalManager.kt       # REWRITE from stub to real @Service
```

```
src/test/kotlin/com/claudehistory/
└── terminal/
    └── TerminalManagerTest.kt   # Wave 0 gap — needs creating
```

### Pattern 1: TerminalManager as Project Service

**What:** Convert the current manually-constructed stub into a proper `@Service(Level.PROJECT)` with injected `CoroutineScope`, following the same pattern as `HistoryService`.

**When to use:** Required for `project.service<TerminalManager>()` companion to work, and for proper lifecycle/disposal with the project.

```kotlin
// Source: PLAYBOOK section 7.1 + Phase 3 service pattern
@Service(Service.Level.PROJECT)
class TerminalManager(
    private val project: Project,
    private val cs: CoroutineScope
) : Disposable {

    private val activeSessions = ConcurrentHashMap<String, String>() // sessionId → tabName

    fun resumeSession(sessionId: String, projectPath: String?, account: String? = null) {
        cs.launch(Dispatchers.EDT) {
            val tabName = "Claude: ${sessionId.take(8)}"
            val manager = TerminalToolWindowManager.getInstance(project)
            val workingDir = projectPath?.takeIf { it.isNotBlank() } ?: project.basePath

            val widget = manager.createShellWidget(workingDir, tabName, true, true)

            delay(500) // Allow shell to initialize before sending command

            val command = buildResumeCommand(sessionId, account)
            widget.sendCommandToExecute(command)

            activeSessions[sessionId] = tabName
        }
    }

    private fun buildResumeCommand(sessionId: String, account: String?): String {
        val parts = mutableListOf("claude", "--resume", sessionId)
        if (!account.isNullOrBlank()) {
            parts.addAll(listOf("--account", account))
        }
        return parts.joinToString(" ")
    }

    fun isSessionActive(sessionId: String): Boolean = activeSessions.containsKey(sessionId)

    fun getActiveSessions(): Map<String, String> = activeSessions.toMap()

    override fun dispose() { activeSessions.clear() }

    companion object {
        fun getInstance(project: Project): TerminalManager = project.service()
    }
}
```

### Pattern 2: Fallback When Terminal Plugin Unavailable

**What:** Wrap `TerminalToolWindowManager` access in a try-catch; on failure, copy the command to clipboard and show a modal.

**When to use:** `TerminalToolWindowManager` is in the `org.jetbrains.plugins.terminal` bundled plugin. While marked as `<depends>` (required), defensive coding prevents crashes in edge environments.

```kotlin
// Fallback pattern — wrap resumeSession body in try-catch
try {
    val manager = TerminalToolWindowManager.getInstance(project)
    // ... normal path ...
} catch (e: Exception) {
    thisLogger().warn("TerminalManager: terminal unavailable, falling back to clipboard", e)
    val command = buildResumeCommand(sessionId, account)
    ApplicationManager.getApplication().invokeLater {
        CopyPasteManager.getInstance().setContents(StringSelection(command))
        Messages.showInfoMessage(
            project,
            "Could not open terminal automatically.\n\nCommand copied to clipboard:\n$command\n\nPaste it in your terminal to resume this session.",
            "Resume in Terminal"
        )
    }
}
```

### Anti-Patterns to Avoid

- **Casting to concrete terminal type:** `widget as JBTerminalWidget` or `widget as ShellTerminalWidget` — `ClassCastException` on 2025.2+ with Reworked Terminal as default.
- **Calling `sendCommandToExecute` immediately:** No delay — race condition; shell process not yet ready to receive input.
- **Using `createLocalShellWidget`:** Deprecated; replaced by `createShellWidget`.
- **Using `TerminalToolWindowTabsManager` in v1:** Experimental API; subject to breaking changes.
- **Not registering `TerminalManager` as a project service in `plugin.xml`:** Current stub uses manual construction; `project.service<TerminalManager>()` will throw `ServiceNotRegisteredException` without the XML registration.

---

## Wiring Points

Every location that must be modified or created in Phase 7:

### 1. `TerminalManager.kt` — REWRITE

**File:** `src/main/kotlin/com/claudehistory/terminal/TerminalManager.kt`

**Current state:** Manual stub class (not a service). `resumeSession()` logs and does nothing. `getInstance()` uses `TerminalManager(project)` directly — not `project.service()`.

**Required change:** Full rewrite as `@Service(Level.PROJECT)` per Pattern 1 above.

### 2. `plugin.xml` — ADD projectService registration

**File:** `src/main/resources/META-INF/plugin.xml`

**Current state:** Lines 30–35 have `applicationService` and `projectService` for `HistorySettings` and `HistoryService`. `TerminalManager` is NOT registered.

**Required addition:**
```xml
<projectService serviceImplementation="com.claudehistory.terminal.TerminalManager"/>
```

### 3. `ConversationTreePanel.kt` line 334 — REPLACE stub action

**File:** `src/main/kotlin/com/claudehistory/ui/tree/ConversationTreePanel.kt`

**Current state (line 334):**
```kotlin
stubAction("Resume in Terminal", AllIcons.Debugger.Console, "Coming in Phase 7"),
```

**Required change:** Replace with a real `AnAction` that calls:
```kotlin
TerminalManager.getInstance(project).resumeSession(
    node.meta.sessionId,
    node.meta.projectPath,
    node.meta.account.takeIf { it.isNotBlank() }
)
```

The `meta` object is `ConversationMeta`, which has `sessionId: String`, `projectPath: String`, and `account: String` (non-nullable; check `isNotBlank()` before passing as account).

### 4. `ConversationWebViewPanel.kt` line 81 — ALREADY WIRED (account field missing)

**File:** `src/main/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanel.kt`

**Current state (line 81):**
```kotlin
TerminalManager.getInstance(project).resumeSession(sessionId, projectPath)
```

**Issue:** The `account` parameter is not passed. The `continueChat` webview message includes `sessionId` and `projectPath` but not `account`. The account is available in `ConversationMeta` but not in the bridge message payload.

**Required change:** Either (a) load the `ConversationMeta` to get account when handling `continueChat`, or (b) include account in the bridge message from the React side. Option (a) is simpler since `conversationId` is already available in the panel and `HistoryService` is already used there.

---

## Implementation Approach

### TerminalManager Service Design

The PLAYBOOK pattern (section 7.1) is the correct implementation blueprint. Key decisions:

1. **`@Service(Level.PROJECT)`** with `CoroutineScope cs` injected via constructor — same as `HistoryService` pattern. Register in `plugin.xml` as `<projectService>`.

2. **`cs.launch(Dispatchers.EDT)`** for terminal operations — `TerminalToolWindowManager.getInstance()` and `createShellWidget()` are UI operations that must run on EDT.

3. **500ms `delay()`** between `createShellWidget` and `sendCommandToExecute` — the shell process needs time to initialize its PTY before it can receive input. This is an empirically-established constant from the community; there is no event-based API in the non-experimental path.

4. **`activeSessions: ConcurrentHashMap<String, String>`** — maps `sessionId` to `tabName`. Updated on successful `resumeSession`. Cleared on `dispose()`. No platform API needed for TERM-05.

### Command Construction

```
claude --resume <sessionId>
```
With account:
```
claude --resume <sessionId> --account <account>
```

Account is available in `ConversationMeta.account` (non-nullable `String`). Treat blank string as absent — check `account.isNotBlank()` before including `--account` flag.

Tab name format: `"Claude: ${sessionId.take(8)}"` — gives recognizable names like "Claude: abc12345" without being too long.

### Working Directory Logic

```kotlin
val workingDir = projectPath?.takeIf { it.isNotBlank() } ?: project.basePath
```

`ConversationMeta.projectPath` is the Claude Code project directory (e.g., `/Users/ronen/myproject`). Fall back to `project.basePath` (IDE's open project root) only if projectPath is null or blank.

**Note:** On Windows, path format matters. `project.basePath` uses forward slashes (`/`) but the terminal shell may expect backslashes. The `TerminalToolWindowManager` handles this internally — pass the path as-is from `ConversationMeta.projectPath`.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Thread-safe session tracking | Custom lock wrapper | `ConcurrentHashMap` | Already handles concurrent read/write correctly |
| Shell initialization wait | Polling loop checking if shell is ready | `delay(500)` | No public "shell ready" event in stable API; 500ms is established community constant |
| Terminal tab creation | Direct PTY/process spawning | `TerminalToolWindowManager.createShellWidget` | Handles PTY allocation, tab UI, shell selection from user settings |
| Clipboard copy for fallback | Custom clipboard code | `CopyPasteManager.getInstance().setContents(StringSelection(...))` | Already used in `ConversationWebViewPanel` for copyMessage |

---

## Common Pitfalls

### Pitfall 1: Casting TerminalWidget to Concrete Type
**What goes wrong:** `widget as JBTerminalWidget` or `widget as ShellTerminalWidget` throws `ClassCastException` when the Reworked Terminal is active (default since 2025.2).
**Why it happens:** Classic terminal code assumed `createShellWidget` returned `JBTerminalWidget`; Reworked Terminal returns `ReworkedTerminalWidget` or `TerminalWidgetBridge`.
**How to avoid:** Use only `TerminalWidget` interface methods: `sendCommandToExecute()`, `isCommandRunning()`, `getText()`. Never cast.
**Warning signs:** Code importing `com.intellij.terminal.JBTerminalWidget` or `org.jetbrains.plugins.terminal.ShellTerminalWidget`.

### Pitfall 2: Sending Command Before Shell Initializes
**What goes wrong:** `sendCommandToExecute` is called immediately after `createShellWidget` returns; the command is silently dropped because the PTY/shell process has not finished starting.
**Why it happens:** `createShellWidget` is non-blocking; it returns a widget reference before the underlying shell process is ready to receive input.
**How to avoid:** Always `delay(500)` inside the EDT coroutine between `createShellWidget` and `sendCommandToExecute`.
**Warning signs:** Terminal tab opens but is empty; command never appears.

### Pitfall 3: TerminalManager Not Registered as Project Service
**What goes wrong:** `project.service<TerminalManager>()` in the companion `getInstance()` throws `com.intellij.openapi.extensions.ExtensionNotApplicableException` or `ServiceNotRegisteredException` at runtime.
**Why it happens:** The current stub uses `TerminalManager(project)` for construction; rewriting to use `project.service()` requires the `<projectService>` XML entry.
**How to avoid:** Add `<projectService serviceImplementation="com.claudehistory.terminal.TerminalManager"/>` to `plugin.xml` before switching `getInstance()` to `project.service()`.
**Warning signs:** Plugin logs a `ServiceNotRegisteredException` when any "Resume in Terminal" is triggered.

### Pitfall 4: Using the Experimental Reworked Terminal API
**What goes wrong:** `TerminalToolWindowTabsManager` or `TerminalSendTextBuilder` may have breaking changes in 2026.1+, causing verifyPlugin failures or runtime errors on upgrade.
**Why it happens:** JetBrains explicitly marked these APIs as "experimental and subject to changes in future releases" when announcing 2025.3.
**How to avoid:** Use `TerminalToolWindowManager.createShellWidget` + `TerminalWidget.sendCommandToExecute` for v1.
**Warning signs:** Importing from `org.jetbrains.plugins.terminal.block.*` or using `TerminalToolWindowTabsManager`.

### Pitfall 5: Empty Account String vs Null
**What goes wrong:** `ConversationMeta.account` is non-nullable `String`. If account is `""` (empty string), passing `account = ""` to `resumeSession` and including `--account ""` in the command causes a claude CLI error.
**Why it happens:** The domain model uses `String` not `String?` for account; callers must guard.
**How to avoid:** Check `account.isNotBlank()` before including the `--account` flag. In tree panel, pass `node.meta.account.takeIf { it.isNotBlank() }`.
**Warning signs:** Terminal runs `claude --resume abc123 --account ` (trailing empty arg).

### Pitfall 6: Dispatchers.EDT for Terminal Operations
**What goes wrong:** `TerminalToolWindowManager.getInstance()` called from `Dispatchers.IO` or `Dispatchers.Default` throws a threading assertion error.
**Why it happens:** Terminal tool window operations are UI operations requiring EDT.
**How to avoid:** Wrap the entire `resumeSession` body in `cs.launch(Dispatchers.EDT)`.

---

## Code Examples

Verified patterns from official sources and PLAYBOOK:

### Complete TerminalManager Implementation

```kotlin
// Source: PLAYBOOK section 7.1 + API confirmations from JetBrains platform forum
@Service(Service.Level.PROJECT)
class TerminalManager(
    private val project: Project,
    private val cs: CoroutineScope
) : Disposable {

    private val activeSessions = ConcurrentHashMap<String, String>()

    fun resumeSession(sessionId: String, projectPath: String?, account: String? = null) {
        cs.launch(Dispatchers.EDT) {
            val tabName = "Claude: ${sessionId.take(8)}"
            val workingDir = projectPath?.takeIf { it.isNotBlank() } ?: project.basePath

            try {
                val manager = TerminalToolWindowManager.getInstance(project)
                val widget = manager.createShellWidget(workingDir, tabName, true, true)

                delay(500)

                val command = buildResumeCommand(sessionId, account)
                widget.sendCommandToExecute(command)

                activeSessions[sessionId] = tabName
            } catch (e: Exception) {
                thisLogger().warn("TerminalManager: failed to create terminal, falling back to clipboard", e)
                val command = buildResumeCommand(sessionId, account)
                CopyPasteManager.getInstance().setContents(StringSelection(command))
                Messages.showInfoMessage(
                    project,
                    "Could not open terminal automatically.\n\nCommand copied to clipboard:\n$command",
                    "Resume in Terminal"
                )
            }
        }
    }

    private fun buildResumeCommand(sessionId: String, account: String?): String {
        val parts = mutableListOf("claude", "--resume", sessionId)
        if (!account.isNullOrBlank()) {
            parts.addAll(listOf("--account", account))
        }
        return parts.joinToString(" ")
    }

    fun isSessionActive(sessionId: String): Boolean = activeSessions.containsKey(sessionId)

    fun getActiveSessions(): Map<String, String> = activeSessions.toMap()

    override fun dispose() { activeSessions.clear() }

    companion object {
        fun getInstance(project: Project): TerminalManager = project.service()
    }
}
```

### Tree Panel Action Replacement (ConversationTreePanel.kt line 334)

```kotlin
// Replace: stubAction("Resume in Terminal", AllIcons.Debugger.Console, "Coming in Phase 7")
// With:
object : AnAction("Resume in Terminal", "Resume this Claude session in the terminal", AllIcons.Debugger.Console) {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT
    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        TerminalManager.getInstance(project).resumeSession(
            node.meta.sessionId,
            node.meta.projectPath,
            node.meta.account.takeIf { it.isNotBlank() }
        )
    }
}
```

### plugin.xml Addition

```xml
<!-- Terminal Manager — created in Phase 7 -->
<projectService serviceImplementation="com.claudehistory.terminal.TerminalManager"/>
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `createLocalShellWidget()` | `createShellWidget()` | 2024.x | Must use new name; old method no longer functional |
| Cast to `ShellTerminalWidget` + `executeCommand()` | Use `TerminalWidget` interface + `sendCommandToExecute()` | 2025.2 | Casting fails with ClassCastException on Reworked Terminal |
| Classic terminal default | Reworked terminal default | 2025.2 | No plugin code changes needed if using `TerminalWidget` interface only |
| No public send API for Reworked Terminal | `TerminalWidget.sendCommandToExecute` works on both | 2025.2 announcement | Stable path confirmed |
| Experimental-only Reworked API | `TerminalToolWindowTabsManager` added | 2025.3 | Available but experimental; avoid in v1 |

**Deprecated/outdated:**
- `createLocalShellWidget`: Removed; replaced by `createShellWidget`
- Direct cast to `JBTerminalWidget` or `ShellTerminalWidget`: Causes `ClassCastException` on 2025.2+ with Reworked Terminal

---

## Open Questions

1. **500ms delay adequacy**
   - What we know: 500ms is the community-standard delay used in PLAYBOOK and examples
   - What's unclear: Whether very slow machines or remote development scenarios need longer; no event-based "shell ready" hook in the stable API
   - Recommendation: Use 500ms for v1; document as a known limitation; the experimental `TerminalSendTextBuilder` may address this properly in a future release

2. **Account field in `continueChat` bridge message**
   - What we know: `ConversationWebViewPanel` currently passes only `sessionId` and `projectPath` from the webview to `resumeSession`; no `account` in the bridge payload
   - What's unclear: Whether the React webview currently sends account data in the `continueChat` message
   - Recommendation: In the `continueChat` handler, load `ConversationMeta` from `HistoryService` using `conversationId` (already in scope) to get the account field — avoids needing to change the bridge protocol

3. **TERM-05 scope: "active sessions tracked across the plugin"**
   - What we know: Tracking is implemented with a `ConcurrentHashMap`; sessions are added on resume
   - What's unclear: Whether "tracked" means we must also detect when a terminal tab is closed and remove from the map; the stable `TerminalWidget` interface has no close-listener in the non-experimental path
   - Recommendation: For v1, track sessions added (satisfies TERM-05 literal requirement); note that removal-on-close requires the experimental API or polling; defer to v2

---

## Validation Architecture

> `workflow.nyquist_validation` is `true` in `.planning/config.json` — section included.

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (jupiter) + JUnit 4 (BasePlatformTestCase) |
| Config file | `build.gradle.kts` — `useJUnitPlatform()` |
| Quick run command | `./gradlew test --tests "com.claudehistory.terminal.*"` |
| Full suite command | `./gradlew test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| TERM-01 | `resumeSession` creates tab with name "Claude: <first 8 chars>" | unit (mock TerminalToolWindowManager) | `./gradlew test --tests "*.TerminalManagerTest.TERM-01*"` | Wave 0 gap |
| TERM-02 | `buildResumeCommand` returns `claude --resume <sessionId>` | unit (pure logic, no mocks) | `./gradlew test --tests "*.TerminalManagerTest.TERM-02*"` | Wave 0 gap |
| TERM-03 | workingDir set to `projectPath`; falls back to `project.basePath` when null | unit | `./gradlew test --tests "*.TerminalManagerTest.TERM-03*"` | Wave 0 gap |
| TERM-04 | `buildResumeCommand` appends `--account <account>` when non-blank | unit (pure logic) | `./gradlew test --tests "*.TerminalManagerTest.TERM-04*"` | Wave 0 gap |
| TERM-04 | `buildResumeCommand` omits `--account` when account is null or blank | unit (pure logic) | `./gradlew test --tests "*.TerminalManagerTest.TERM-04*"` | Wave 0 gap |
| TERM-05 | `isSessionActive` returns true after `resumeSession` called | unit | `./gradlew test --tests "*.TerminalManagerTest.TERM-05*"` | Wave 0 gap |
| TERM-01 | Terminal tab opens with correct name and command visible | manual | n/a — requires running IDE | n/a |
| TERM-03 | Terminal `pwd` shows conversation project directory | manual | n/a — requires running IDE | n/a |

**Note on testability:** `TerminalToolWindowManager` is a platform service that cannot be instantiated in unit tests. For TERM-01 and TERM-03, extract `buildResumeCommand` and the working directory selection as testable pure functions; mock the manager using mockk for the integration path. TERM-02 and TERM-04 test pure string logic requiring no mocking.

### Sampling Rate
- **Per task commit:** `./gradlew test --tests "com.claudehistory.terminal.*"`
- **Per wave merge:** `./gradlew test`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `src/test/kotlin/com/claudehistory/terminal/TerminalManagerTest.kt` — covers TERM-01 through TERM-05 (pure unit tests; mock `TerminalToolWindowManager`)
- [ ] No framework install needed — JUnit 5 + mockk already configured in `build.gradle.kts`

---

## Sources

### Primary (HIGH confidence)
- JetBrains "Terminal Implementation Changes From v2025.2" announcement — confirmed `sendCommandToExecute` stable on `TerminalWidget` interface for both Classic and Reworked engines; `createLocalShellWidget` deprecated
- `build.gradle.kts` (read directly) — `bundledPlugin("org.jetbrains.plugins.terminal")` confirmed present
- `plugin.xml` (read directly) — `<depends>org.jetbrains.plugins.terminal</depends>` confirmed present
- `TerminalManager.kt` (read directly) — existing stub; current structure confirmed
- `ConversationWebViewPanel.kt` (read directly) — `continueChat` handler already calls `TerminalManager.getInstance(project).resumeSession(sessionId, projectPath)`
- `ConversationTreePanel.kt` line 334 (read directly) — stub action confirmed at exact location
- PLAYBOOK section 7.1 (read directly) — method signatures for `createShellWidget` and `sendCommandToExecute`

### Secondary (MEDIUM confidence)
- [Embedded Terminal | IntelliJ Platform Plugin SDK](https://plugins.jetbrains.com/docs/intellij/embedded-terminal.html) — `TerminalToolWindowTabsManager.createTabBuilder()` and `TerminalSendTextBuilder` documented but marked experimental
- [Reworked Terminal API is available in 2025.3](https://platform.jetbrains.com/t/reworked-terminal-api-is-available-in-2025-3/3159) — experimental status confirmed; `TerminalOptionsProvider.getTerminalEngine()` for engine detection
- [Terminal Implementation Changes From v2025.2](https://platform.jetbrains.com/t/terminal-implementation-changes-from-v2025-2-of-intellij-based-ides/2264) — `sendCommandToExecute` confirmed in supported API list; casting to concrete types deprecated
- [The Reworked Terminal Becomes the Default in 2025.2 | JetBrains Platform Blog](https://blog.jetbrains.com/platform/2025/07/the-reworked-terminal-becomes-the-default-in-2025-2/) — Reworked Terminal default status confirmed

### Tertiary (LOW confidence)
- [Execute command in IntelliJ terminal | JetBrains Platform Forum](https://platform.jetbrains.com/t/execute-command-in-intellij-terminal/479) — `createShellWidget` + `sendCommandToExecute` pattern confirmed as community-recommended approach; `createLocalShellWidget` deprecation cross-referenced
- [How to get terminal text for new TerminalWidget](https://platform.jetbrains.com/t/how-to-get-terminal-text-for-new-terminalwidget/1548) — engine detection, concrete type varieties; note this is about text retrieval not command sending

---

## Metadata

**Confidence breakdown:**
- Standard stack: MEDIUM — `createShellWidget` + `sendCommandToExecute` confirmed via multiple sources; exact parameter count/types for `createShellWidget` rely on PLAYBOOK cross-reference (could not read GitHub source due to rate limits)
- Architecture: HIGH — TerminalManager rewrite pattern is straightforward; all wiring points confirmed by reading actual source files
- Pitfalls: HIGH — casting pitfall confirmed by official JetBrains announcement; other pitfalls from PLAYBOOK + community patterns

**Research date:** 2026-03-14
**Valid until:** 2026-05-14 (60 days — the experimental Reworked Terminal API may stabilize; check before Phase 9 if `verifyPlugin` warns about deprecated usages)
