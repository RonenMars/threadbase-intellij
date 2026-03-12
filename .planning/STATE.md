# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-03-12)

**Core value:** Developers using Claude Code in JetBrains IDEs can instantly find, view, and resume any past conversation without leaving their IDE.
**Current focus:** Phase 0 — Scaffolding

## Current Position

Phase: 0 of 10 (Scaffolding)
Plan: 0 of ? in current phase
Status: Ready to plan
Last activity: 2026-03-12 — Roadmap created; ready to begin Phase 0

Progress: [░░░░░░░░░░] 0%

## Performance Metrics

**Velocity:**
- Total plans completed: 0
- Average duration: -
- Total execution time: 0 hours

**By Phase:**

| Phase | Plans | Total | Avg/Plan |
|-------|-------|-------|----------|
| - | - | - | - |

**Recent Trend:**
- Last 5 plans: -
- Trend: -

*Updated after each plan completion*

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- ADR-001: Pure Kotlin core (no Node.js subprocess) — ~2K LOC, direct port, avoids runtime dep
- ADR-002: Lucene 9.x (not 10.x) — Panama FFI conflicts with plugin classloader on 10.x
- ADR-003: JCEF + React webview — reuses ~800 LOC from VSCode extension; JCEF is the only option since JavaFX removed in 2025.1
- ADR-004: Swing tree for sidebar — native IntelliJ look; JCEF only where HTML rendering is required
- Stack correction: Kotlin 2.1.21 (not 1.9.25), Lucene 9.12.3 (not 9.12.1), coroutines must NOT be `implementation`

### Pending Todos

None yet.

### Blockers/Concerns

- JCEF out-of-process NPE (IJPL-186252): unknown if fixed in 2025.3 — must test both modes in Phase 5
- Terminal API (`TerminalSendTextBuilder`) marked experimental in 2025.3 — verify stability before Phase 7; fallback approach: copy session ID to clipboard + modal
- `com.intellij.platform.images` availability: needs verification in Phase 0 before making it a hard `<depends>`

## Session Continuity

Last session: 2026-03-12
Stopped at: Roadmap and STATE.md written; Phase 0 ready to plan
Resume file: None
