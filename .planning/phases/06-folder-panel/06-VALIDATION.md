---
phase: 6
slug: folder-panel
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-03-14
---

# Phase 6 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 4 via `BasePlatformTestCase` (established in Phase 0) |
| **Config file** | `build.gradle.kts` — `useJUnitPlatform()` with vintage engine |
| **Quick run command** | `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test --tests "com.claudehistory.*FolderList*"` |
| **Full suite command** | `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test` |
| **Estimated runtime** | ~60 seconds (unit tests); ~5 min (full suite with IDE startup) |

---

## Sampling Rate

- **After every task commit:** Run `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test --tests "com.claudehistory.*FolderList*"`
- **After every plan wave:** Run `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test`
- **Before `/gsd:verify-work`:** Full suite green + manual smoke test (open/close 3 folder panels, verify no crash/OOM)
- **Max feedback latency:** ~60 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 6-01-01 | 01 | 0 | FLDR-01 | unit (stub) | `./gradlew test --tests "*.FolderListWebViewPanelTest"` | ❌ Wave 0 | ⬜ pending |
| 6-01-02 | 01 | 0 | FLDR-01 | unit (stub) | `./gradlew test --tests "*.FolderListEditorProviderTest"` | ❌ Wave 0 | ⬜ pending |
| 6-01-03 | 01 | 1 | FLDR-01 | unit | `./gradlew test --tests "*.FolderListWebViewPanelTest"` | ❌ Wave 0 | ⬜ pending |
| 6-01-04 | 01 | 1 | FLDR-02 | unit | `./gradlew test --tests "*.FolderListWebViewPanelTest.testFolderFilter"` | ❌ Wave 0 | ⬜ pending |
| 6-01-05 | 01 | 1 | FLDR-03 | unit | `./gradlew test --tests "*.FolderListWebViewPanelTest.testSessionHighlightStub"` | ❌ Wave 0 | ⬜ pending |
| 6-02-01 | 02 | 1 | FLDR-01 | unit | `./gradlew test --tests "*.FolderListEditorProviderTest"` | ❌ Wave 0 | ⬜ pending |
| 6-02-02 | 02 | 2 | FLDR-01 | manual smoke | N/A — requires IDE launch | N/A | ⬜ pending |
| 6-02-03 | 02 | 2 | FLDR-01,FLDR-02 | unit (existing) | `./gradlew test --tests "*.ConversationFiltersTest*"` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/test/kotlin/com/claudehistory/ui/webview/FolderListWebViewPanelTest.kt` — stubs for FLDR-01 (filter logic), FLDR-02 (sort/filter application), FLDR-03 (isActive stub)
- [ ] `src/test/kotlin/com/claudehistory/ui/webview/FolderListEditorProviderTest.kt` — stubs for FLDR-01 (virtual file creation, accept(), duplicate tab prevention)

*Note: `BasePlatformTestCase` cannot exercise real JCEF browser panels (requires native rendering). Unit tests exercise Kotlin logic (filter predicate, payload construction, message dispatch) by mocking `HistoryService`. JCEF-specific behaviors (disposal, bridge messages) are manual-only.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| "Browse Folder" context menu opens FolderListFileEditor in editor tab | FLDR-01 | Requires IDE launch + JCEF rendering | Right-click folder node → "Browse Folder" → editor tab opens |
| JCEF browser disposed on panel close (no memory leak) | FLDR-01 | Requires native JCEF lifecycle | Open/close folder panel 10× — no IDE slowdown or OOM |
| Folder panel shows only conversations from selected folder | FLDR-02 | Requires live HistoryService data | Open two different folder panels; verify each shows correct subset |
| Two folder panels open simultaneously show different folder content | FLDR-01 | Requires IDE launch | Open panel A, open panel B → each scoped correctly |

### Manual Smoke Test Protocol

1. `./gradlew runIde` — launch WebStorm
2. Open "Claude History" tool window; wait for tree to load
3. Right-click any folder node → "Browse Folder" → panel opens in editor tab
4. Verify list renders conversations from that folder only
5. Change sort/filter (verify panel uses same controls as tree or has inline sort)
6. Close the panel tab
7. Repeat steps 3–6 ten times — no IDE slowdown or OOM indicates disposal is working
8. Open two different folder panels simultaneously — each shows different folder's conversations

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 60s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
