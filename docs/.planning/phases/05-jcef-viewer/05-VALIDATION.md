---
phase: 5
slug: jcef-viewer
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-03-14
---

# Phase 5 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 (BasePlatformTestCase) + JUnit 5 (Jupiter) — both configured |
| **Config file** | build.gradle.kts — `useJUnitPlatform()` with vintage engine |
| **Quick run command** | `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test --tests "com.claudehistory.ui.webview.*"` |
| **Full suite command** | `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test` |
| **Estimated runtime** | ~60 seconds |

---

## Sampling Rate

- **After every task commit:** Run `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test`
- **After every plan wave:** Run full suite + `./gradlew runIde` manual smoke test
- **Before `/gsd:verify-work`:** Full suite must be green + manual JCEF integration test
- **Max feedback latency:** 60 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 5-01 | 01 | 0 | VIEW-01 | integration (BasePlatformTestCase) | `./gradlew test --tests "*.ConversationEditorProviderTest"` | ❌ Wave 0 | ⬜ pending |
| 5-02 | 01 | 0 | VIEW-06 | unit (Vitest) | `cd webview && npm test` | ❌ Wave 0 | ⬜ pending |
| 5-03 | 01 | 0 | VIEW-07 | unit (mock) | `./gradlew test --tests "*.ConversationWebViewPanelTest"` | ❌ Wave 0 | ⬜ pending |
| 5-04 | 01 | 0 | VIEW-09 | unit (mock BrowserUtil) | `./gradlew test --tests "*.ConversationWebViewPanelTest"` | ❌ Wave 0 | ⬜ pending |
| 5-05 | 01 | 0 | VIEW-10 | unit | `./gradlew test --tests "*.ConversationWebViewPanelTest"` | ❌ Wave 0 | ⬜ pending |
| 5-06 | 01 | 0 | VIEW-11 | unit | `./gradlew test --tests "*.ConversationWebViewPanelTest"` | ❌ Wave 0 | ⬜ pending |
| 5-07 | 01 | 0 | VIEW-12 | unit | `./gradlew test --tests "*.DisposalTest"` | ❌ Wave 0 | ⬜ pending |
| 5-08 | 01 | 0 | VIEW-13 | unit (mock JBCefApp) | `./gradlew test --tests "*.FallbackPanelTest"` | ❌ Wave 0 | ⬜ pending |
| 5-09 | 01 | 1 | VIEW-02,03,04,05 | manual | `./gradlew runIde` | N/A — manual | ⬜ pending |
| 5-10 | 01 | 1 | VIEW-08 | manual | `./gradlew runIde` | N/A — manual | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

> **Note:** VIEW-10 (continueChat handler) and VIEW-11 (theme injection) tests live in
> `ConversationWebViewPanelTest.kt` — not in separate BridgeHandlerTest or ThemeInjectionTest
> files. All four handler stubs (VIEW-07, VIEW-09, VIEW-10, VIEW-11) are consolidated in that
> one file.

> **Note:** JCEF tests requiring `JBCefBrowser` construction MUST use `BasePlatformTestCase` (not pure JUnit 5) because the JCEF subsystem requires the IntelliJ platform to be initialized. Mock JCEF availability with system property `ide.browser.jcef.enabled=false` to test fallback path without platform.

---

## Wave 0 Requirements

- [ ] `src/test/kotlin/com/claudehistory/ui/webview/ConversationEditorProviderTest.kt` — stubs for VIEW-01
- [ ] `src/test/kotlin/com/claudehistory/ui/webview/ConversationWebViewPanelTest.kt` — stubs for VIEW-07, VIEW-09, VIEW-10, VIEW-11
- [ ] `src/test/kotlin/com/claudehistory/ui/webview/DisposalTest.kt` — stubs for VIEW-12
- [ ] `src/test/kotlin/com/claudehistory/ui/webview/FallbackPanelTest.kt` — stubs for VIEW-13
- [ ] `webview/` React project scaffolding (package.json, vite.config.ts, src/bridge.ts) — required before any React tests
- [ ] Webview build hook in `build.gradle.kts` (Exec task: `cd webview && npm run build`) — needed so Gradle packages React assets into plugin ZIP

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Webview rendering, markdown, tool cards | VIEW-02, VIEW-03, VIEW-04, VIEW-05 | Requires JCEF browser rendering in live IDE | Run `./gradlew runIde`, double-click a conversation, verify turns/markdown/tool cards |
| Export dialog opens | VIEW-08 | UI interaction requires live IDE | Run `./gradlew runIde`, open fallback panel, click Export button |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
