---
phase: 00-scaffolding
plan: 01
subsystem: infra
tags: [gradle, intellij-platform, kotlin, lucene, webstorm, plugin]

# Dependency graph
requires: []
provides:
  - Gradle 9.4.0 build configuration with IntelliJ Platform Gradle Plugin 2.12.0
  - build.gradle.kts targeting WebStorm 2025.3 with Kotlin 2.1.21 and Lucene 9.12.3
  - plugin.xml with toolWindow registration for ClaudeHistoryToolWindowFactory
  - ClaudeHistoryToolWindowFactory stub (satisfies plugin.xml factoryClass reference)
  - Full src/ directory structure matching PLAYBOOK.md section 3.3
  - Plugin ZIP artifact (build/distributions/claude-history-intellij-1.0.0.zip)
  - Verified compatible with WS-253.31033.133 and WS-261.22158.36

affects:
  - All subsequent phases (every phase depends on this build foundation)
  - Phase 2 (Search Engine — Lucene 9.12.3 already on classpath)
  - Phase 4 (Tree UI — ClaudeHistoryToolWindowFactory stub to be replaced)
  - Phase 5 (JCEF — plugin-images.xml optional extension file ready)

# Tech tracking
tech-stack:
  added:
    - Gradle 9.4.0 (required by IntelliJ Platform Gradle Plugin 2.12.0)
    - IntelliJ Platform Gradle Plugin 2.12.0
    - Kotlin JVM 2.1.21 with K2 compiler
    - kotlinx-serialization-json 1.7.3
    - Apache Lucene 9.12.3 (core, queryparser, analysis-common)
    - JUnit Jupiter 5.11.4
    - MockK 1.14.9
    - opentest4j 1.3.0 (testRuntimeOnly — required for JUnit5 test runner)
  patterns:
    - instrumentationTools() removed in plugin 2.12.0 — instrumentation now automatic
    - TestFrameworkType imported via org.jetbrains.intellij.platform.gradle.TestFrameworkType
    - com.intellij.platform.images as optional depends (Pitfall 14 applied)
    - coroutines NOT in implementation (platform-bundled, would cause ClassCastException)
    - pluginVerification.ides { recommended() } required for verifyPlugin task

key-files:
  created:
    - build.gradle.kts
    - settings.gradle.kts
    - gradle.properties
    - gradle/libs.versions.toml
    - gradle/wrapper/gradle-wrapper.properties
    - gradlew / gradlew.bat
    - src/main/resources/META-INF/plugin.xml
    - src/main/resources/META-INF/plugin-images.xml
    - src/main/kotlin/com/claudehistory/ui/tree/ClaudeHistoryToolWindowFactory.kt
    - src/main/resources/icons/claude-history.svg
    - .gitignore
  modified: []

key-decisions:
  - "Gradle 9.4.0 required (not 8.14.4 as STACK.md stated) — plugin 2.12.0 requires Gradle 9.0.0+"
  - "instrumentationTools() removed from build.gradle.kts — API removed in plugin 2.12.0, now automatic"
  - "Added explicit import for TestFrameworkType (org.jetbrains.intellij.platform.gradle)"
  - "Used WebStorm's bundled JBR (Java 21) as JAVA_HOME — Kotlin 2.1.21 can't parse Java 25 version strings"
  - "Added pluginVerification.ides { recommended() } block required by plugin 2.12.0 verifyPlugin task"

patterns-established:
  - "Run all Gradle commands with JAVA_HOME pointing to WebStorm JBR: /Applications/WebStorm.app/Contents/jbr/Contents/Home"
  - "verifyPlugin requires pluginVerification.ides block; verifyPluginStructure works without IDEs"

requirements-completed: [INFR-01, INFR-02, INFR-03]

# Metrics
duration: 52min
completed: 2026-03-12
---

# Phase 0 Plan 1: Scaffolding Summary

**IntelliJ Platform Gradle Plugin 2.12.0 project skeleton for WebStorm 2025.3 with Kotlin 2.1.21, Lucene 9.12.3, compiling plugin ZIP verified compatible against WS-253 and WS-261**

## Performance

- **Duration:** 52 min
- **Started:** 2026-03-12T20:08:08Z
- **Completed:** 2026-03-12T21:00:11Z
- **Tasks:** 3
- **Files modified:** 13

## Accomplishments
- Gradle project compiles and produces plugin ZIP (`build/distributions/claude-history-intellij-1.0.0.zip`)
- `ClaudeHistoryToolWindowFactory` compiles as a valid `ToolWindowFactory` with tool window visible in plugin descriptor
- Plugin verified compatible against WS-253.31033.133 (2025.3) and WS-261.22158.36 (future release)
- Cross-IDE compatibility ensured: only `<depends>com.intellij.modules.platform</depends>`, no JS-specific dependencies

## Task Commits

Each task was committed atomically:

1. **Task 1: Initialize Gradle project** - `baef6dd` (chore)
2. **Task 2: Directory structure, plugin.xml, and tool window factory** - `5f1385c` (feat)
3. **Task 3: Verify full build** - `be56034` (chore)

**Plan metadata:** _(to be added by final commit)_

## Files Created/Modified
- `build.gradle.kts` - Gradle build with IntelliJ Platform Gradle Plugin 2.12.0, Kotlin 2.1.21, Lucene 9.12.3
- `settings.gradle.kts` - Root project name with foojay toolchain resolver
- `gradle.properties` - Plugin metadata and JVM heap settings
- `gradle/libs.versions.toml` - Version catalog documenting key versions
- `gradle/wrapper/gradle-wrapper.properties` - Gradle 9.4.0 distribution URL
- `gradlew / gradlew.bat` - Standard Gradle wrapper scripts
- `src/main/resources/META-INF/plugin.xml` - Plugin descriptor with toolWindow registration
- `src/main/resources/META-INF/plugin-images.xml` - Empty optional extension file for com.intellij.platform.images
- `src/main/kotlin/com/claudehistory/ui/tree/ClaudeHistoryToolWindowFactory.kt` - Stub tool window factory
- `src/main/resources/icons/claude-history.svg` - 13x13 clock/history SVG icon
- `.gitignore` - Excludes build/, .gradle/, .intellijPlatform/, .idea/

## Decisions Made
- Used Gradle 9.4.0 because IntelliJ Platform Gradle Plugin 2.12.0 explicitly requires Gradle 9.0.0+ (STACK.md stated 8.13+ — outdated)
- Removed `instrumentationTools()` from dependencies block — this API was removed in plugin 2.12.0 (instrumentation is now automatic via `InstrumentCodeTask`)
- Added explicit `import org.jetbrains.intellij.platform.gradle.TestFrameworkType` to build.gradle.kts
- Used WebStorm's bundled JBR (Java 21) as JAVA_HOME because Kotlin compiler 2.1.21 has a known bug parsing Java 25.0.2 version strings

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 3 - Blocking] Updated Gradle wrapper from 8.14.4 to 9.4.0**
- **Found during:** Task 1 (Gradle project initialization)
- **Issue:** IntelliJ Platform Gradle Plugin 2.12.0 requires Gradle 9.0.0+. Build failed immediately with "IntelliJ Platform Gradle Plugin requires Gradle Gradle 9.0.0 and higher". STACK.md research stated 8.13+ minimum — the research data was outdated for this plugin version.
- **Fix:** Updated gradle-wrapper.properties distributionUrl from gradle-8.14.4-bin.zip to gradle-9.4.0-bin.zip (latest stable 9.x)
- **Files modified:** gradle/wrapper/gradle-wrapper.properties
- **Verification:** Dependency resolution completed successfully with Gradle 9.4.0
- **Committed in:** baef6dd (Task 1 commit)

**2. [Rule 1 - Bug] Removed instrumentationTools() — API removed in plugin 2.12.0**
- **Found during:** Task 1 (Gradle project initialization)
- **Issue:** `instrumentationTools()` is not a method in `IntelliJPlatformDependenciesExtension` in plugin version 2.12.0. Inspection of the plugin JAR confirmed it was removed. Instrumentation is now automatic via the `InstrumentCodeTask`.
- **Fix:** Removed `instrumentationTools()` call from the `intellijPlatform {}` dependencies block
- **Files modified:** build.gradle.kts
- **Verification:** `./gradlew compileKotlin` and `./gradlew build` both pass
- **Committed in:** baef6dd (Task 1 commit)

**3. [Rule 1 - Bug] Added explicit import for TestFrameworkType**
- **Found during:** Task 1 (Gradle project initialization)
- **Issue:** `TestFrameworkType` was an unresolved reference — in plugin 2.12.0 it requires explicit import
- **Fix:** Added `import org.jetbrains.intellij.platform.gradle.TestFrameworkType` at top of build.gradle.kts
- **Files modified:** build.gradle.kts
- **Verification:** Script compiles, dependency resolution succeeds
- **Committed in:** baef6dd (Task 1 commit)

**4. [Rule 3 - Blocking] Added pluginVerification.ides block to build.gradle.kts**
- **Found during:** Task 3 (Full build verification)
- **Issue:** `./gradlew verifyPlugin` failed with "No IDEs Found — No IDE versions configured for verification". Plugin 2.12.0 requires explicit IDE configuration via `pluginVerification.ides` block.
- **Fix:** Added `pluginVerification { ides { recommended() } }` to `intellijPlatform {}` block
- **Files modified:** build.gradle.kts
- **Verification:** `verifyPlugin` passes, Compatible against WS-253.31033.133 and WS-261.22158.36
- **Committed in:** be56034 (Task 3 commit)

---

**Total deviations:** 4 auto-fixed (1 missing critical config, 2 API bugs, 1 blocking config issue)
**Impact on plan:** All auto-fixes required for the build to work. The STACK.md research data was correct about Gradle 8.13+ being the minimum for an older plugin version, but plugin 2.12.0 (released 2026-03-06) requires 9.0.0+. No scope creep.

## Issues Encountered
- Java 25.0.2 (Homebrew) breaks Kotlin compiler 2.1.21 — `JavaVersion.parse("25.0.2")` throws `IllegalArgumentException`. Used WebStorm's bundled JBR (Java 21.0.9) via `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home` as workaround.
- Plugin verifier cache directory cleanup failed on first `verifyPlugin` run (`DirectoryNotEmptyException`). Cleared `~/.pluginVerifier/extracted-plugins/` and re-ran successfully.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- Build foundation complete; all subsequent phases can compile against this configuration
- Phase 2 (Search Engine) can proceed: Lucene 9.12.3 is already on the classpath
- Phase 4 (Tree UI) can proceed: `ClaudeHistoryToolWindowFactory` stub is in place and ready to be replaced
- Phase 5 (JCEF) can proceed: `plugin-images.xml` optional extension file is in place
- **Important for all future Gradle invocations:** Use `JAVA_HOME=/Applications/WebStorm.app/Contents/jbr/Contents/Home ./gradlew ...` to avoid Kotlin compiler failure with Java 25

## Self-Check: PASSED

- build.gradle.kts: FOUND
- plugin.xml: FOUND
- ClaudeHistoryToolWindowFactory.kt: FOUND
- build/distributions/claude-history-intellij-1.0.0.zip: FOUND
- 00-01-SUMMARY.md: FOUND
- Commits baef6dd, 5f1385c, be56034: VERIFIED

---
*Phase: 00-scaffolding*
*Completed: 2026-03-12*
