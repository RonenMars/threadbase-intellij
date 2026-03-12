package com.claudehistory.integration

import com.intellij.testFramework.fixtures.BasePlatformTestCase

/**
 * Integration test verifying IntelliJ platform test infrastructure is available.
 * BasePlatformTestCase creates a lightweight in-memory IntelliJ project.
 *
 * Phase 3 will add real HistoryService integration tests here.
 * Phase 9 will add comprehensive coverage.
 */
class ToolWindowIntegrationTest : BasePlatformTestCase() {

    fun `test platform test infrastructure is available`() {
        // The light project is created by BasePlatformTestCase setUp()
        assertNotNull(project)
        assertNotNull(myFixture)
    }

    fun `test project has expected properties`() {
        // Verify the light test project is functional
        assertNotNull(project.name)
        assertTrue(project.name.isNotEmpty())
    }
}
