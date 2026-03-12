# Claude History — IntelliJ Plugin

## What This Is

An IntelliJ Platform plugin that lets developers browse, search, and manage their Claude Code conversation history stored as JSONL files on disk. It is a pure Kotlin port of an existing VSCode extension (~4,800 LOC, 48 files), targeting WebStorm 2025.3+ and IntelliJ IDEA 2025.3+. The plugin features a native Swing sidebar tree, JCEF+React conversation viewer, Apache Lucene full-text search, multi-profile support, terminal integration for resuming sessions, and export capabilities.

## Core Value

Developers using Claude Code in JetBrains IDEs can instantly find, view, and resume any past conversation without leaving their IDE.

## Requirements

### Validated

(None yet — ship to validate)

### Active

- [ ] Scan and parse JSONL conversation files from `~/.claude/projects/` directories
- [ ] Display conversations grouped by project path in a native Swing sidebar tree
- [ ] Full-text search across conversation history using Apache Lucene 9.x
- [ ] Rich conversation viewer using JCEF + existing React webview-ui
- [ ] Folder list panel (second JCEF webview) for browsing conversations within a folder
- [ ] Resume Claude Code sessions from conversation history via integrated terminal
- [ ] Multi-profile support for multiple Claude Code configurations
- [ ] Export conversations in Markdown, JSON, and plain text formats
- [ ] Sort and filter conversations by date, message count, project path
- [ ] Context menus, toolbar actions, and keyboard shortcuts (Ctrl+Shift+H for search)
- [ ] Persistent state for user preferences across IDE restarts
- [ ] Graceful fallback when JCEF is unavailable (Android Studio, remote dev)

### Out of Scope

- Mobile IDE support — Plugin targets desktop JetBrains IDEs only
- Node.js subprocess architecture — Core is small enough for direct Kotlin port (ADR-001)
- Lucene 10.x — Panama FFI conflicts with IntelliJ classloader (ADR-002)
- JavaFX WebView — Removed in IntelliJ 2025.1+, JCEF is the only option (ADR-003)
- Real-time conversation sync — Plugin reads files on disk, not a live connection
- Custom theme engine — Inherits IDE theme via JCEF/Swing integration

## Context

**Source material**: The VSCode extension lives at `/Users/ronen/Desktop/dev/personal/vscode-claude-code-manager/src/` and has a clean architecture:
- `src/core/` (~2,000 LOC) — Pure data transformation, zero editor dependencies → direct Kotlin port
- `src/webview-ui/` (~800 LOC) — React 18 conversation viewer → reuse with thin bridge adapter
- `src/services/` + `src/providers/` + `src/webview/` (~1,500 LOC) — Heavy VSCode dependency → full Kotlin rewrite
- Tests (~400 LOC) — Vitest/jsdom → rewrite with JUnit/BasePlatformTestCase

**Architecture**: Hybrid approach — Kotlin core (Scanner, Indexer, Profiles, Export, Filters) + JCEF React webview for rich rendering + native Swing tree for sidebar. Inspired by Continue.dev plugin architecture but without Node.js subprocess overhead.

**Reference plugins studied**: ProxyAI, Continue.dev, Refact.ai, Sourcegraph Cody — all use similar JCEF patterns.

**JSONL format**: Claude Code stores conversations as JSONL files with one JSON object per line. Each line contains a message with role (human/assistant), content blocks (text, tool_use, tool_result), and timestamps. Metadata is derived from first/last lines.

## Constraints

- **IDE Platform**: WebStorm 2025.3+ (sinceBuild 253) through 2026.3 (untilBuild 263.*) — uses `com.intellij.modules.platform` dependency
- **JVM**: Java 21 (JDK toolchain)
- **Build System**: Gradle 8.13+ with IntelliJ Platform Gradle Plugin 2.12+ (new `intellijPlatform {}` DSL)
- **Search Engine**: Apache Lucene 9.12.1 (not 10.x) with ByteBuffersDirectory for in-memory operation
- **Serialization**: kotlinx-serialization-json 1.7.3 for JSONL parsing
- **Coroutines**: kotlinx-coroutines-core 1.9.0 for async I/O and EDT dispatching
- **JCEF**: Must handle unavailability gracefully; out-of-process mode (2025.1+) may need `-Dide.browser.jcef.out-of-process.enabled=false`
- **Terminal API**: Use `TerminalWidget` interface only — avoid casting to implementation classes (Reworked Terminal in 2025.2+)
- **Plugin dependencies**: `org.jetbrains.plugins.terminal`, `com.intellij.platform.images`

## Key Decisions

| Decision | Rationale | Outcome |
|----------|-----------|---------|
| Pure Kotlin core (ADR-001) | Core is ~2K LOC, eliminates Node.js runtime dependency (~50-100MB), removes IPC/process lifecycle complexity | — Pending |
| Lucene 9.x over FlexSearch (ADR-002) | Native JVM, in-memory ByteBuffersDirectory, IntelliJ bundles Lucene internally, ~6MB zero-dep | — Pending |
| JCEF + React webview (ADR-003) | Reuses ~800 LOC React components, only bridge adapter needed, proven by Continue.dev/Refact.ai | — Pending |
| Swing tree for sidebar (ADR-004) | Native IntelliJ look, lower memory, built-in speed search/accessibility, JetBrains recommended | — Pending |
| WebStorm primary target (ADR-005) | Claude Code audience is web developers; `com.intellij.modules.platform` ensures IDEA compatibility | — Pending |

---
*Last updated: 2026-03-12 after initialization*
