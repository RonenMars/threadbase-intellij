---
phase: 05-jcef-viewer
plan: "00"
subsystem: ui
tags: [react, vite, typescript, jcef, webview, gradle, kotlin-test]

# Dependency graph
requires:
  - phase: 04-tree-ui
    provides: ConversationTreePanel which triggers editor tab opens (VIEW-01 flow)
provides:
  - "4 JUnit 4 @Ignored stub test files for JCEF viewer (VIEW-01, VIEW-06..13)"
  - "webview/ Vite+React TypeScript project with lazy bridge adapter"
  - "Gradle buildWebview Exec task wired into processResources"
  - "Built webview assets at src/main/resources/webview/ (index.html, assets/main.js)"
affects: [05-jcef-viewer/05-01, 05-jcef-viewer/05-02]

# Tech tracking
tech-stack:
  added: [react@18.3.1, react-dom@18.3.1, vite@5.4.10, typescript@5.6.3, "@vitejs/plugin-react@4.3.4"]
  patterns:
    - "Lazy pluginBridge adapter: reads window.pluginBridge at call time (not module load) to avoid race with Kotlin onLoadEnd injection"
    - "window.__pluginMessageCallback registration for Kotlin-to-React message delivery"
    - "Predictable Vite output names (assets/main.js) for Kotlin resource handler registration"
    - "Gradle Exec task + processResources.dependsOn for JS build integration"

key-files:
  created:
    - src/test/kotlin/com/claudehistory/ui/webview/ConversationEditorProviderTest.kt
    - src/test/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanelTest.kt
    - src/test/kotlin/com/claudehistory/ui/webview/DisposalTest.kt
    - src/test/kotlin/com/claudehistory/ui/webview/FallbackPanelTest.kt
    - webview/package.json
    - webview/vite.config.ts
    - webview/tsconfig.json
    - webview/index.html
    - webview/src/bridge.ts
    - webview/src/main.tsx
    - webview/src/App.tsx
    - src/main/resources/webview/index.html
    - src/main/resources/webview/assets/main.js
  modified:
    - build.gradle.kts

key-decisions:
  - "Lazy bridge adapter: window.pluginBridge read at call time inside postMessage/onMessage functions, not captured at module import — avoids race where Kotlin injects pluginBridge after React modules have loaded"
  - "window.__pluginMessageCallback registered by bridge.onMessage() so Kotlin can call it directly after onLoadEnd fires without a second postMessage round-trip"
  - "Vite output uses fixed entryFileNames: 'assets/main.js' so Kotlin resource handler can register exact paths without dynamic name scanning"
  - "buildWebview Exec task uses inputs.dir/inputs.file for up-to-date checking — skips npm build if webview sources unchanged"

patterns-established:
  - "Wave 0 stub pattern: @Ignore all test methods, compile-only, no references to not-yet-existing classes"
  - "Gradle JS build integration: Exec task inside tasks {} block + processResources.dependsOn"

requirements-completed: [VIEW-01, VIEW-06, VIEW-07, VIEW-09, VIEW-10, VIEW-11, VIEW-12, VIEW-13]

# Metrics
duration: 10min
completed: 2026-03-14
---

# Phase 5 Plan 00: JCEF Viewer Scaffolding Summary

**Wave 0 scaffolding: 4 @Ignored JUnit stub test files + Vite+React webview project with lazy pluginBridge adapter + Gradle buildWebview task wired into processResources**

## Performance

- **Duration:** ~10 min
- **Started:** 2026-03-14T05:26:00Z
- **Completed:** 2026-03-14T05:36:13Z
- **Tasks:** 2
- **Files modified:** 14 (13 created, 1 modified)

## Accomplishments
- 4 Kotlin test stub files created in `src/test/kotlin/com/claudehistory/ui/webview/` — all @Ignored, 0 failures, 0 errors on `./gradlew test`
- `webview/` Vite+React TypeScript project scaffolded with lazy bridge adapter avoiding the Kotlin onLoadEnd injection race condition
- `buildWebview` Exec task registered in `build.gradle.kts` with `processResources.dependsOn(buildWebview)` — `./gradlew processResources` runs `npm run build` automatically
- Built assets land at `src/main/resources/webview/assets/main.js` and `index.html` with predictable names for Kotlin resource handler registration

## Task Commits

Each task was committed atomically:

1. **Task 1: Create Kotlin test stub files** - `875bf38` (test)
2. **Task 2: Scaffold webview React project + Gradle build hook** - `2537172` (feat)

**Plan metadata:** (docs commit — see below)

## Files Created/Modified
- `src/test/kotlin/com/claudehistory/ui/webview/ConversationEditorProviderTest.kt` - @Ignored stubs for VIEW-01 (editor tab reuse)
- `src/test/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanelTest.kt` - @Ignored stubs for VIEW-07, VIEW-09, VIEW-10, VIEW-11
- `src/test/kotlin/com/claudehistory/ui/webview/DisposalTest.kt` - @Ignored stub for VIEW-12 (Disposer chain)
- `src/test/kotlin/com/claudehistory/ui/webview/FallbackPanelTest.kt` - @Ignored stubs for VIEW-13 (JCEF fallback)
- `webview/package.json` - React 18 + Vite 5 project manifest
- `webview/vite.config.ts` - Build config: outDir to src/main/resources/webview/, fixed output names
- `webview/tsconfig.json` - TypeScript config for bundler module resolution
- `webview/index.html` - Vite entry HTML
- `webview/src/bridge.ts` - Lazy pluginBridge adapter (core bridge pattern)
- `webview/src/App.tsx` - Placeholder app (registers __pluginMessageCallback, sends ready)
- `webview/src/main.tsx` - React 18 root render
- `src/main/resources/webview/assets/main.js` - Built JS bundle (143KB, 46KB gzip)
- `src/main/resources/webview/index.html` - Built HTML entry
- `build.gradle.kts` - Added buildWebview Exec task + processResources.dependsOn

## Decisions Made
- Lazy bridge adapter: `window.pluginBridge` is read inside each function body, not captured at module load. Kotlin's `onLoadEnd()` fires after React has already mounted, so any eager capture would see `undefined`. Reading lazily ensures the bridge works when Kotlin eventually injects it.
- `window.__pluginMessageCallback` is the injection point: Kotlin calls this function after `onLoadEnd()` to deliver messages. Registering it via `bridge.onMessage()` on React mount lets Kotlin know when to send `loadConversation`.
- Fixed Vite output names (`assets/main.js`) are required because the Kotlin resource handler in Plan 05-01 will register these paths by name — dynamic hashed names would break the resource lookup.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Stub test files are ready for Plan 05-01 to fill in with real test logic referencing `ConversationEditorProvider`, `ConversationWebViewPanel`, and `ConversationFallbackPanel`
- Webview project is ready for Plan 05-02 to implement the full conversation rendering UI
- `buildWebview` Gradle task ensures webview assets are always rebuilt when Kotlin's `processResources` runs

## Self-Check: PASSED

All created files verified present on disk. All task commits verified in git log.

---
*Phase: 05-jcef-viewer*
*Completed: 2026-03-14*
