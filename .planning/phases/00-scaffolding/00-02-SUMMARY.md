---
phase: 00-scaffolding
plan: 02
subsystem: infra
tags: [gradle, junit5, junit4, intellij-platform, github-actions, mockk, coroutines]

# Dependency graph
requires:
  - phase: 00-01
    provides: Gradle build configuration with testFramework(TestFrameworkType.Platform) and JUnit 5 dependencies
provides:
  - GitHub Actions CI pipeline (build, test, verifyPlugin on push/PR to main)
  - GitHub Actions release stub (Phase 10 placeholder, manual workflow_dispatch trigger)
  - ScannerPlaceholderTest: 2 JUnit 5 tests confirming Jupiter engine wired correctly
  - ToolWindowIntegrationTest: 2 BasePlatformTestCase tests confirming IntelliJ platform test infrastructure
  - sample-conversation.jsonl: minimal JSONL fixture for future scanner tests
  - All 4 tests pass; ./gradlew test exits 0
affects:
  - All subsequent phases (CI guards every commit; test patterns established here apply to all future tests)
  - Phase 1 (ConversationScanner tests will replace ScannerPlaceholderTest)
  - Phase 3 (HistoryService integration tests will extend ToolWindowIntegrationTest)

# Tech tracking
tech-stack:
  added:
    - junit-platform-launcher 1.11.4 (testRuntimeOnly — required by Gradle 9 with useJUnitPlatform)
    - junit-vintage-engine 5.11.4 (testRuntimeOnly — runs JUnit 4/BasePlatformTestCase via JUnit Platform)
    - GitHub Actions: actions/checkout@v4, actions/setup-java@v4, gradle/actions/setup-gradle@v3, actions/upload-artifact@v4
  patterns:
    - JUnit 4 (BasePlatformTestCase) tests run via junit-vintage-engine through useJUnitPlatform()
    - MockK coroutines must be excluded from test classpath — platform bundles patched kotlinx-coroutines with IntelliJ-specific extensions
    - junit:junit must be testImplementation (not testRuntimeOnly) — BasePlatformTestCase extends TestCase at compile time
    - BasePlatformTestCase method names use backtick syntax (supported by JUnit 4 via vintage engine)

key-files:
  created:
    - .github/workflows/build.yml
    - .github/workflows/release.yml
    - src/test/kotlin/com/claudehistory/core/ScannerPlaceholderTest.kt
    - src/test/kotlin/com/claudehistory/integration/ToolWindowIntegrationTest.kt
    - src/test/testData/sample-conversation.jsonl
  modified:
    - build.gradle.kts

key-decisions:
  - "junit:junit changed to testImplementation — BasePlatformTestCase extends JUnit 4 TestCase at compile time, not just runtime"
  - "Added junit-platform-launcher:1.11.4 — Gradle 9 no longer includes launcher implicitly when useJUnitPlatform() is used"
  - "Added junit-vintage-engine:5.11.4 — required to run JUnit 4 BasePlatformTestCase tests via JUnit Platform runner"
  - "Excluded kotlinx-coroutines from mockk transitive deps — WebStorm 2025.3 bundles IntelliJ-patched coroutines with runBlockingWithParallelismCompensation; MockK 1.14.9 pulled coroutines-core:1.10.2 which lacks this method"

patterns-established:
  - "All future BasePlatformTestCase tests go in src/test/kotlin/com/claudehistory/integration/"
  - "All future pure JUnit 5 unit tests go in src/test/kotlin/com/claudehistory/{subsystem}/"
  - "Test fixtures go in src/test/testData/"
  - "CI runs on ubuntu-latest with Java 21 (Zulu distribution)"

requirements-completed: [INFR-04, INFR-05]

# Metrics
duration: 16min
completed: 2026-03-12
---

# Phase 0 Plan 2: CI and Test Infrastructure Summary

**GitHub Actions CI pipeline and 4 passing tests (2 JUnit 5 + 2 BasePlatformTestCase) with 3 build.gradle.kts fixes required by Gradle 9 and IntelliJ platform coroutines isolation**

## Performance

- **Duration:** 16 min
- **Started:** 2026-03-12T21:06:00Z
- **Completed:** 2026-03-12T21:22:11Z
- **Tasks:** 2
- **Files modified:** 6

## Accomplishments
- GitHub Actions CI pipeline triggers on push/PR to main, runs build + test + verifyPlugin
- 4 tests pass: 2 JUnit 5 (`ScannerPlaceholderTest`) and 2 BasePlatformTestCase (`ToolWindowIntegrationTest`)
- `./gradlew test` exits 0 with no `NoClassDefFoundError` for opentest4j (Pitfall 12 confirmed resolved)
- Phase 0 complete: all 5 requirements INFR-01 through INFR-05 satisfied

## Task Commits

Each task was committed atomically:

1. **Task 1: Create GitHub Actions CI workflow** - `b6206e6` (chore)
2. **Task 2: Write JUnit 5 unit test and BasePlatformTestCase integration test** - `78b0e53` (feat)

**Plan metadata:** _(to be added by final commit)_

## Files Created/Modified
- `.github/workflows/build.yml` - CI pipeline: build, test, verifyPlugin on push/PR to main
- `.github/workflows/release.yml` - Release stub (Phase 10 placeholder, manual trigger)
- `src/test/kotlin/com/claudehistory/core/ScannerPlaceholderTest.kt` - 2 JUnit 5 tests confirming test framework wired
- `src/test/kotlin/com/claudehistory/integration/ToolWindowIntegrationTest.kt` - 2 BasePlatformTestCase tests confirming platform infra
- `src/test/testData/sample-conversation.jsonl` - Minimal JSONL fixture for future scanner tests
- `build.gradle.kts` - 3 fixes: junit scope, junit-platform-launcher, junit-vintage-engine, mockk coroutines exclusion

## Decisions Made
- Changed `junit:junit` from `testRuntimeOnly` to `testImplementation` — the Kotlin compiler needs `TestCase` (JUnit 4's base class) at compile time since `BasePlatformTestCase` extends it
- Added `junit-platform-launcher:1.11.4` as `testRuntimeOnly` — Gradle 9 no longer auto-provides the JUnit Platform launcher
- Added `junit-vintage-engine:5.11.4` as `testRuntimeOnly` — required to run JUnit 4 tests (`BasePlatformTestCase`) through `useJUnitPlatform()`
- Excluded `kotlinx-coroutines-core` and `kotlinx-coroutines-bom` from MockK's transitive deps — WebStorm 2025.3 bundles a patched coroutines library with IntelliJ-specific methods; the public Maven Central version causes `NoSuchMethodError` at test startup

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Changed junit:junit to testImplementation**
- **Found during:** Task 2 (test file creation)
- **Issue:** Compilation failed with "Cannot access 'TestCase' which is a supertype of 'ToolWindowIntegrationTest'" — `junit:junit` was `testRuntimeOnly` but the Kotlin compiler needs it at compile time since `BasePlatformTestCase` extends `TestCase`
- **Fix:** Changed `testRuntimeOnly("junit:junit:4.13.2")` to `testImplementation("junit:junit:4.13.2")`
- **Files modified:** build.gradle.kts
- **Verification:** `compileTestKotlin` succeeded after change
- **Committed in:** 78b0e53 (Task 2 commit)

**2. [Rule 3 - Blocking] Added junit-platform-launcher for Gradle 9 compatibility**
- **Found during:** Task 2 (first test run after compile fix)
- **Issue:** "Failed to load JUnit Platform. Please ensure that all JUnit Platform dependencies are available on the test's runtime classpath, including the JUnit Platform launcher" — Gradle 9 requires explicit `junit-platform-launcher` on classpath (not auto-provided like Gradle 8)
- **Fix:** Added `testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")`
- **Files modified:** build.gradle.kts
- **Verification:** Test executor started successfully after change
- **Committed in:** 78b0e53 (Task 2 commit)

**3. [Rule 3 - Blocking] Added junit-vintage-engine to run BasePlatformTestCase tests**
- **Found during:** Task 2 (second test run — JUnit Platform started but only JUnit 5 tests ran)
- **Issue:** With `useJUnitPlatform()`, JUnit 4 tests are silently skipped unless `junit-vintage-engine` is present. `ToolWindowIntegrationTest` produced no results at all.
- **Fix:** Added `testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.11.4")`
- **Files modified:** build.gradle.kts
- **Verification:** ToolWindowIntegrationTest appeared in test results
- **Committed in:** 78b0e53 (Task 2 commit)

**4. [Rule 1 - Bug] Excluded coroutines from MockK transitive dependencies**
- **Found during:** Task 2 (third test run — vintage engine active but platform tests fail)
- **Issue:** `NoSuchMethodError: kotlinx.coroutines.BuildersKt.runBlockingWithParallelismCompensation` — WebStorm 2025.3 bundles IntelliJ's patched coroutines library which adds `runBlockingWithParallelismCompensation`. MockK 1.14.9 transitively pulled `kotlinx-coroutines-core:1.10.2` from Maven Central which doesn't have this IntelliJ-specific method, causing classpath conflict at platform startup.
- **Fix:** Added `exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-core")` and `exclude(group = "org.jetbrains.kotlinx", module = "kotlinx-coroutines-bom")` to the mockk dependency block
- **Files modified:** build.gradle.kts
- **Verification:** All 4 tests pass; `BUILD SUCCESSFUL`
- **Committed in:** 78b0e53 (Task 2 commit)

---

**Total deviations:** 4 auto-fixed (3 blocking build issues, 1 runtime classpath conflict)
**Impact on plan:** All auto-fixes required for tests to compile and run. Root cause: Gradle 9 has stricter launcher requirements than Gradle 8, and IntelliJ Platform 2025.3 uses patched coroutines not available on Maven Central.

## Issues Encountered
- The plan's "Pitfall 12" (opentest4j gap) was confirmed NOT present — opentest4j was correctly added in Plan 01 and JUnit 5 tests ran without NoClassDefFoundError.
- The actual issues were Gradle 9-specific launcher requirements and IntelliJ Platform coroutines isolation — both resolved via deviation rules.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Phase 0 is fully complete (INFR-01 through INFR-05 all satisfied)
- CI will guard all commits from Phase 1 onward
- Phase 1 (ConversationScanner) can replace `ScannerPlaceholderTest` with real tests
- Phase 3 (HistoryService) can extend `ToolWindowIntegrationTest` with real integration tests
- **Important for all Gradle invocations:** Use `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew ...`
- **Important for future MockK use:** Always exclude `kotlinx-coroutines-core` from MockK transitive deps

## Self-Check: PASSED

- .github/workflows/build.yml: FOUND
- .github/workflows/release.yml: FOUND
- src/test/kotlin/com/claudehistory/core/ScannerPlaceholderTest.kt: FOUND
- src/test/kotlin/com/claudehistory/integration/ToolWindowIntegrationTest.kt: FOUND
- src/test/testData/sample-conversation.jsonl: FOUND
- build.gradle.kts: FOUND (modified)
- Commits b6206e6, 78b0e53: VERIFIED
- TEST-com.claudehistory.core.ScannerPlaceholderTest.xml: 2 tests, 0 failures
- TEST-com.claudehistory.integration.ToolWindowIntegrationTest.xml: 2 tests, 0 failures

---
*Phase: 00-scaffolding*
*Completed: 2026-03-12*
