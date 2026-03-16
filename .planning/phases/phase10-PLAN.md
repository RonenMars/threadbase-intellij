# Phase 10 Plan: Build, Signing, Release

## Goal
verifyPlugin clean, plugin signed, Marketplace publishing configured.

## verifyPlugin Results
BUILD SUCCESSFUL - plugin is compatible with builds 253-261.

Deprecated API warnings (pre-existing, not introduced by Phase 8):
1. `TerminalToolWindowManager.createShellWidget(...)` - deprecated terminal API in TerminalManager.kt
2. `ToolWindowFactory.isDoNotActivateOnStart()`, `isApplicable()` - deprecated interface defaults in ClaudeHistoryToolWindowFactory

These warnings are pre-existing and not caused by any Phase 8/9 changes.

## Signing Config
Already in build.gradle.kts:
```
signing {
    certificateChainFile = providers.environmentVariable("CERTIFICATE_CHAIN_FILE").map { file(it) }
    privateKeyFile = providers.environmentVariable("PRIVATE_KEY_FILE").map { file(it) }
    password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
}
```

## Publishing Config
Already in build.gradle.kts:
```
publishing {
    token = providers.environmentVariable("PUBLISH_TOKEN")
}
```

## Changes Made
- Added `change-notes` to plugin.xml with Milestone 1 feature summary
- Created CHANGELOG.md documenting all Milestone 1 features
- Version is already 1.0.0 in build.gradle.kts
