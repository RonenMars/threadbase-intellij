# Claude History — IntelliJ Plugin

A JetBrains-native history browser for Claude Code sessions. Displays your local JSONL conversation history in a native Swing tree with a React-powered JCEF webview for message rendering — all without leaving the IDE.

---

## Features

### Conversation Browser

- **Native Swing tree** grouped by project path, sorted by recency (configurable)
- **Speed search** — type in the tree panel to jump to matching sessions by project or session name
- **Path compaction** — long project paths are shortened for display without losing information
- **Git branch badges** — each conversation item shows its git branch name when available
- **Profile support** — scan from multiple Claude config directories via persistent settings

### Conversation Viewer (JCEF)

- **React webview** embedded in the tool window via JCEF, reusing the VS Code extension's webview-ui components
- **Rich tool result cards** — Edit diffs, Bash terminal output, Read/Write/Glob/Grep file operations, Task agent/create/update cards
- **Message navigation** — keyboard shortcuts to jump between messages, previous/next, jump to first/last
- **Token and model metadata** — each assistant message shows model name, input/output token counts, cache read/creation tokens, and stop reason
- **Copy message** — copy individual message content to the clipboard
- **Export** — export the current conversation as Markdown, plain text, or JSON
- **Fallback plain-text view** — used automatically when JCEF is unavailable in the IDE build

### Terminal Integration

- **Resume in IDE terminal** — opens a new terminal tab and runs `claude --resume <session-id>` in the conversation's project directory
- **Keyboard shortcut** — `Ctrl+Shift+H` (or configured via IDE keymap) to resume the focused conversation

### Context Menus

Right-click any conversation item for:

- **Open Conversation** — load the conversation in the webview panel
- **Resume in Terminal** — open a terminal and resume the session
- **Export Conversation** — save as Markdown, plain text, or JSON
- **Copy Session ID** — copy the UUID to clipboard

### Sort Options

- Most Recent (default)
- Oldest First
- Most Messages
- Fewest Messages
- Alphabetical
- By Git Branch

### Settings

Persistent settings stored in IntelliJ's `PersistentStateComponent`:

- Sort order
- Last search query
- Enabled profiles (list of `CLAUDE_CONFIG_DIR` paths)

---

## Architecture

```
src/main/kotlin/com/claudehistory/
├── core/                          # Pure Kotlin — zero IDE imports
│   ├── model/
│   │   ├── Models.kt              # ConversationMeta, Conversation, ContentBlock, Profile, Message
│   │   └── Types.kt               # Domain enums and value types
│   ├── scanner/
│   │   └── ConversationScanner.kt # Streaming JSONL parser with lazy loading
│   ├── indexer/
│   │   └── ConversationIndexer.kt # In-memory search index
│   ├── export/
│   │   └── ExportFormatter.kt     # Markdown / plain-text / JSON formatters
│   └── filters/
│       └── ConversationFilters.kt # Sort and filter pipeline
├── services/
│   ├── HistoryService.kt          # Project-level service — orchestrates scanner + indexer
│   └── HistorySettings.kt         # PersistentStateComponent for user preferences
└── ui/
    ├── tree/
    │   ├── ConversationTreeStructure.kt   # AbstractTreeStructure + speed search
    │   └── ConversationNode.kt            # Tree node — renders path, branch badge, date
    ├── webview/
    │   ├── ConversationPanel.kt           # JBCefBrowser host + JS↔Kotlin bridge
    │   └── WebviewProtocol.kt             # Typed message contract
    └── actions/
        ├── OpenConversationAction.kt
        ├── ResumeInTerminalAction.kt
        └── FocusSearchAction.kt

webview/                           # Shared React components (same as VS Code extension webview-ui)
src/main/resources/
└── META-INF/
    └── plugin.xml                 # Plugin descriptor — tool windows, actions, services
```

### Architectural Boundaries

The `core/` package has **zero IntelliJ Platform imports**. This is enforced by the project structure and checked in CI. Core modules can be tested with JUnit 5 and plain Kotlin without launching an IDE sandbox (`BasePlatformTestCase` is used only for UI tests that need the IDE environment).

`HistoryService` is the only component in `services/` that directly uses `core/` modules. All UI actions and tool window components talk to `HistoryService`, never to `core/` directly.

### JCEF Bridge

The webview uses `JBCefBrowser` to host the React application. Kotlin → JS communication goes through `CefBrowser.executeJavaScript()`; JS → Kotlin communication goes through `JBCefJSQuery`. The protocol is a typed discriminated union matching the VS Code extension's message contract.

---

## Build and Run

### Prerequisites

- **JDK** 17 or later
- **IntelliJ IDEA** (any edition) or **Android Studio** with Kotlin plugin

### Run in Sandboxed IDE

```bash
./gradlew runIde
```

This builds the plugin and launches a sandboxed instance of the configured IDE (WebStorm 2025.3 by default) with the plugin loaded.

### Build Plugin Distribution

```bash
./gradlew buildPlugin
```

Produces a `.zip` in `build/distributions/` that can be installed via **Settings → Plugins → Install Plugin from Disk**.

### Run Tests

```bash
./gradlew test
```

Core unit tests (JUnit 5, no IDE sandbox required).

```bash
./gradlew testIde
```

Integration tests using `BasePlatformTestCase` (requires IDE sandbox — runs in the Gradle test process).

### Verify Plugin

```bash
./gradlew verifyPlugin
```

Runs the IntelliJ Plugin Verifier against the configured IDE versions to check API compatibility.

---

## Compatibility

| IntelliJ Platform Build | IDE versions |
|---|---|
| `sinceBuild = "253"` | WebStorm 2025.3, IntelliJ IDEA 2025.3 |
| `untilBuild = "263.*"` | Any 2026.3.x build |

Tested primarily against WebStorm 2025.3. Expected to work in IntelliJ IDEA, PyCharm, GoLand, and other JetBrains IDEs on the same platform version.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Kotlin 2.x |
| Platform | IntelliJ Platform Gradle Plugin 2.x |
| Build | Gradle 8.13+ |
| Serialization | kotlinx-serialization-json |
| Embedded browser | JCEF (JBCefBrowser) |
| UI | Native Swing + React 18 (webview) |
| Tests | JUnit 5, BasePlatformTestCase, Mockk |

---

## How It Works

On IDE startup, `HistoryService` is initialized as a project-level service. It scans all enabled profile directories for JSONL files and builds an in-memory search index. The tree view queries `HistoryService` for the conversation list and refreshes on index changes.

When a conversation is selected, `ConversationPanel` loads the full JSONL for that session (streamed lazily) and sends it to the React webview via the JCEF bridge. The webview renders messages, tool cards, and navigation controls entirely in the React/browser context; user interactions (copy, export, navigate) send typed messages back to Kotlin via `JBCefJSQuery`.

---

## License

MIT — not affiliated with Anthropic. Claude Code is a product of Anthropic.
