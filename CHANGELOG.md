# Changelog

## [1.0.0] — Milestone 1

### Added
- **Conversation Tree**: Sidebar tool window showing all Claude Code conversations grouped by project path, with folder/file hierarchy
- **Search**: Incremental in-memory search with 300ms debounce; Ctrl+Shift+H shortcut focuses the search field from anywhere in the IDE
- **Sort Options**: Recent First, Oldest First, Most Messages, Least Messages, Alphabetical
- **Date Filters**: All Time, Today, This Week, This Month
- **JCEF Viewer**: Full conversation viewer rendered with React, supporting Markdown, code blocks with syntax highlighting, tool use cards (Read, Write, Bash, Edit, etc.)
- **Fallback Panel**: Plain-text conversation viewer when JCEF is unavailable
- **Resume in Terminal**: Right-click any conversation to resume the Claude session in the IDE terminal via `claude --resume <sessionId>`
- **Export**: Export conversations as Markdown, JSON, or plain text via a file-save dialog
- **Copy Session ID**: Copy session ID to clipboard from context menu
- **Profile Support**: Multiple Claude account profiles with config directory isolation
- **Refresh**: Manual refresh action to re-scan conversations

### Technical
- Built on IntelliJ Platform Gradle Plugin 2.x (DSL v2)
- Kotlin 2.3.10, targeting IDE builds 253–263.*
- All AnAction handlers use `ActionUpdateThread.BGT` to avoid SlowOperations
- `HistoryService` and `TerminalManager` receive `CoroutineScope` via constructor injection (no GlobalScope)
- JCEF bridge message injection performed in `CefLoadHandler.onLoadEnd()` to avoid race conditions

### Signing and Publishing
Required environment variables:
- `CERTIFICATE_CHAIN_FILE` — path to PEM certificate chain file
- `PRIVATE_KEY_FILE` — path to PEM private key file
- `PRIVATE_KEY_PASSWORD` — private key password (optional)
- `PUBLISH_TOKEN` — JetBrains Marketplace publish token (for `./gradlew publishPlugin`)
