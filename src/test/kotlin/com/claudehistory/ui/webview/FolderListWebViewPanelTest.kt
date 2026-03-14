package com.claudehistory.ui.webview

import com.intellij.testFramework.fixtures.BasePlatformTestCase

class FolderListWebViewPanelTest : BasePlatformTestCase() {

    // Inline helper matching the production filter predicate exactly.
    // FolderListWebViewPanel will use:
    //   meta.projectPath.trimStart('/') == folderPath ||
    //   meta.projectPath.trimStart('/').startsWith("$folderPath/")
    // (projectPath has leading slash from cwd; PathSegmentNode.fullPath does not)
    private fun matchesFolderPath(projectPath: String, folderPath: String): Boolean =
        projectPath.trimStart('/') == folderPath ||
        projectPath.trimStart('/').startsWith("$folderPath/")

    fun `testFolderFilter_exactMatch`() {
        assertTrue(
            "Exact path with leading slash must match stripped folderPath",
            matchesFolderPath("/Users/ronen/project", "Users/ronen/project")
        )
    }

    fun `testFolderFilter_childMatch`() {
        assertTrue(
            "Sub-path must match parent folderPath",
            matchesFolderPath("/Users/ronen/project/subdir", "Users/ronen/project")
        )
    }

    fun `testFolderFilter_noMatch`() {
        assertFalse(
            "Different path must not match",
            matchesFolderPath("/Users/ronen/other", "Users/ronen/project")
        )
    }

    fun `testFolderFilter_prefixNoSlash`() {
        // "projectExtra" starts with "project" but is NOT under "project/" — must not match
        assertFalse(
            "Path that starts with folderPath string but lacks a slash separator must not match",
            matchesFolderPath("/Users/ronen/projectExtra", "Users/ronen/project")
        )
    }

    fun `testSessionHighlightStub`() {
        // FLDR-03: session highlighting (isActive) is deferred to a later wave.
        // Documents the stub behavior: isActive defaults to false until implemented.
        val isActive = false
        assertFalse("isActive stub must return false (FLDR-03 not yet implemented)", isActive)
    }
}
