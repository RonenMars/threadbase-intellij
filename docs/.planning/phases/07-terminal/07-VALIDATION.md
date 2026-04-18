---
phase: 7
slug: terminal
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-03-14
---

# Phase 7 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (jupiter) + mockk |
| **Config file** | `build.gradle.kts` — `useJUnitPlatform()` |
| **Quick run command** | `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test --tests "com.claudehistory.terminal.*"` |
| **Full suite command** | `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew test` |
| **Estimated runtime** | ~30 seconds |

---

## Sampling Rate

- **After every task commit:** Run quick command
- **After every plan wave:** Run full suite
- **Before `/gsd:verify-work`:** Full suite must be green
- **Max feedback latency:** ~30 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 07-00-01 | 00 | 0 | TERM-01,02,03,04,05 | unit stubs | `./gradlew test --tests "*.TerminalManagerTest"` | ❌ W0 | ⬜ pending |
| 07-01-01 | 01 | 1 | TERM-01,02,03,04,05 | unit | `./gradlew test --tests "*.TerminalManagerTest"` | ✅ W0 | ⬜ pending |
| 07-01-02 | 01 | 1 | TERM-01,02,03 | build | `./gradlew build` | ✅ | ⬜ pending |
| 07-02-01 | 02 | 2 | TERM-01,02,03,04 | build + manual | `./gradlew build` | ✅ | ⬜ pending |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `src/test/kotlin/com/claudehistory/terminal/TerminalManagerTest.kt` — stubs for TERM-01 through TERM-05

*Test stubs: pure unit tests covering `buildResumeCommand` (pure logic, no mocks) and `isSessionActive` (HashMap logic). `TerminalToolWindowManager` calls are not testable without IDE platform; mock for compile-time tests only.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Terminal tab opens with correct name | TERM-01 | Requires running IDE with terminal plugin | Run `./gradlew runIde`, right-click conversation → Resume in Terminal, verify tab appears as "Claude: <first 8 chars of sessionId>" |
| `claude --resume` command visible in terminal | TERM-02 | Requires real terminal process | Verify the command appears in the terminal after ~500ms delay |
| Terminal opens in conversation project dir | TERM-03 | Requires real filesystem + PTY | Run `pwd` in the terminal tab; verify it shows the conversation's `projectPath` |
| Account flag included when available | TERM-04 | Requires conversation with non-blank account | Use conversation that has account metadata; verify `--account <account>` appended |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 30s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
