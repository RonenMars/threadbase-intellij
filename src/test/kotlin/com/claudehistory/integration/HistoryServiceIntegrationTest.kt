package com.claudehistory.integration

import com.claudehistory.core.model.DateRangeOption
import com.claudehistory.core.model.SortOption
import com.claudehistory.services.HistoryService
import com.claudehistory.services.HistorySettings
import com.claudehistory.services.HistoryStartupActivity
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import kotlinx.coroutines.runBlocking

/**
 * Integration tests verifying HistoryService, HistorySettings, and HistoryStartupActivity
 * work correctly within the IntelliJ platform DI container.
 *
 * Covers SVCL-01 through SVCL-06.
 */
class HistoryServiceIntegrationTest : BasePlatformTestCase() {

    // SVCL-01: HistoryService is retrievable from IntelliJ DI via getInstance(project)
    fun `test HistoryService getInstance returns service from DI`() {
        val service = HistoryService.getInstance(project)
        assertNotNull(service)
    }

    // SVCL-02: HistoryService was constructed successfully with injected CoroutineScope
    fun `test HistoryService has injected coroutine scope`() {
        val service = HistoryService.getInstance(project)
        // Calling getAllMeta() before ensureInitialized() returns empty list — proves construction succeeded
        val meta = service.getAllMeta()
        assertNotNull(meta)
        assertTrue("getAllMeta() before ensureInitialized() must return empty list", meta.isEmpty())
    }

    // SVCL-03: HistorySettings round-trips sort and dateRange preferences through getState/loadState
    fun `test HistorySettings persists sort and dateRange across load cycles`() {
        val settings = HistorySettings.getInstance()
        assertNotNull(settings)

        // Set values
        settings.sortOption = SortOption.MOST_MESSAGES
        settings.dateRange = DateRangeOption.WEEK
        settings.lastSearchQuery = "test query"
        settings.defaultProfile = "work"

        // Verify getState() reflects the changes
        val state = settings.getState()
        assertEquals("MOST_MESSAGES", state.sortOption)
        assertEquals("WEEK", state.dateRange)
        assertEquals("test query", state.lastSearchQuery)
        assertEquals("work", state.defaultProfile)

        // Round-trip: create new State, load it, verify typed getters
        val newState = HistorySettings.State()
        newState.sortOption = "OLDEST"
        newState.dateRange = "MONTH"
        newState.lastSearchQuery = "round-trip"
        newState.defaultProfile = "personal"
        settings.loadState(newState)

        assertEquals(SortOption.OLDEST, settings.sortOption)
        assertEquals(DateRangeOption.MONTH, settings.dateRange)
        assertEquals("round-trip", settings.lastSearchQuery)
        assertEquals("personal", settings.defaultProfile)

        // Reset to defaults to avoid polluting other tests
        val defaultState = HistorySettings.State()
        settings.loadState(defaultState)
        assertEquals(SortOption.RECENT, settings.sortOption)
        assertEquals(DateRangeOption.ALL, settings.dateRange)
    }

    // SVCL-04: HistoryStartupActivity does not scan JSONL — only pre-warms ProfileManager
    fun `test HistoryStartupActivity does not scan JSONL`() {
        runBlocking {
            val activity = HistoryStartupActivity()
            activity.execute(project)
        }
        // After startup, allMeta must still be empty (no JSONL scan was triggered)
        val meta = HistoryService.getInstance(project).getAllMeta()
        assertTrue("HistoryStartupActivity must not populate allMeta (no JSONL scan)", meta.isEmpty())
    }

    // SVCL-05: getAllMeta() returns empty list before ensureInitialized() is called
    fun `test HistoryService getAllMeta returns empty before ensureInitialized`() {
        val service = HistoryService.getInstance(project)
        val meta = service.getAllMeta()
        assertNotNull(meta)
        assertEquals("allMeta must be empty before ensureInitialized()", 0, meta.size)
    }

    // SVCL-06: HistoryStartupActivity completes in under 50ms
    fun `test HistoryStartupActivity completes under 50ms`() {
        runBlocking {
            val activity = HistoryStartupActivity()
            val startNs = System.nanoTime()
            activity.execute(project)
            val elapsedNs = System.nanoTime() - startNs
            val elapsedMs = elapsedNs / 1_000_000L
            assertTrue(
                "HistoryStartupActivity took ${elapsedMs}ms — must complete in <50ms",
                elapsedNs < 50_000_000L
            )
        }
    }
}
