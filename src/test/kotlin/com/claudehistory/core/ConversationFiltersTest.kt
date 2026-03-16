package com.claudehistory.core

import com.claudehistory.core.filters.ConversationFilters
import com.claudehistory.core.filters.FilterOptions
import com.claudehistory.core.model.ConversationMeta
import com.claudehistory.core.model.DateRangeOption
import com.claudehistory.core.model.MessageRole
import com.claudehistory.core.model.SortOption
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.temporal.ChronoUnit

class ConversationFiltersTest {

    private lateinit var items: List<ConversationMeta>

    private fun makeMeta(
        id: String,
        projectPath: String = "/project/alpha",
        projectName: String = "alpha",
        account: String = "default",
        timestamp: Instant = Instant.now(),
        messageCount: Int = 5
    ) = ConversationMeta(
        id = id,
        filePath = "/path/$id.jsonl",
        projectPath = projectPath,
        projectName = projectName,
        sessionId = id,
        sessionName = id,
        timestamp = timestamp.toString(),
        messageCount = messageCount,
        preview = "preview",
        contentSnippet = "snippet",
        lastMessageSender = MessageRole.assistant,
        account = account
    )

    @BeforeEach
    fun setUp() {
        val now = Instant.now()
        items = listOf(
            makeMeta("today", timestamp = now.minus(1, ChronoUnit.HOURS), projectPath = "/project/alpha", projectName = "alpha", account = "default", messageCount = 10),
            makeMeta("two-days", timestamp = now.minus(2, ChronoUnit.DAYS), projectPath = "/project/beta", projectName = "beta", account = "work", messageCount = 3),
            makeMeta("ten-days", timestamp = now.minus(10, ChronoUnit.DAYS), projectPath = "/project/alpha", projectName = "alpha", account = "default", messageCount = 7),
            makeMeta("thirtyfive-days", timestamp = now.minus(35, ChronoUnit.DAYS), projectPath = "/project/gamma", projectName = "gamma", account = "default", messageCount = 1)
        )
    }

    @Test
    fun `applyFilters with no opts returns all items sorted by RECENT`() {
        val result = ConversationFilters.applyFilters(items, FilterOptions())
        assertEquals(4, result.size)
        // Most recent first
        assertEquals("today", result[0].id)
        assertEquals("thirtyfive-days", result[3].id)
    }

    @Test
    fun `applyFilters by project filters correctly`() {
        val result = ConversationFilters.applyFilters(items, FilterOptions(project = "/project/alpha"))
        assertEquals(2, result.size)
        assertTrue(result.all { it.projectPath == "/project/alpha" })
    }

    @Test
    fun `applyFilters by account filters correctly`() {
        val result = ConversationFilters.applyFilters(items, FilterOptions(account = "work"))
        assertEquals(1, result.size)
        assertEquals("two-days", result[0].id)
    }

    @Test
    fun `applyFilters with dateRange TODAY excludes items from yesterday`() {
        val result = ConversationFilters.applyFilters(items, FilterOptions(dateRange = DateRangeOption.TODAY))
        // Only "today" item (1 hour ago) should pass; 2-day, 10-day, 35-day should be excluded
        assertEquals(1, result.size)
        assertEquals("today", result[0].id)
    }

    @Test
    fun `applyFilters with dateRange WEEK excludes items from 8 days ago`() {
        val result = ConversationFilters.applyFilters(items, FilterOptions(dateRange = DateRangeOption.WEEK))
        // "today" and "two-days" pass; "ten-days" and "thirtyfive-days" are excluded
        assertEquals(2, result.size)
        val ids = result.map { it.id }.toSet()
        assertTrue(ids.contains("today"))
        assertTrue(ids.contains("two-days"))
    }

    @Test
    fun `applyFilters with dateRange MONTH excludes items from 32 days ago`() {
        val result = ConversationFilters.applyFilters(items, FilterOptions(dateRange = DateRangeOption.MONTH))
        // "today", "two-days", "ten-days" pass; "thirtyfive-days" is excluded
        assertEquals(3, result.size)
        val ids = result.map { it.id }.toSet()
        assertTrue(ids.contains("today"))
        assertTrue(ids.contains("two-days"))
        assertTrue(ids.contains("ten-days"))
        assertFalse(ids.contains("thirtyfive-days"))
    }

    @Test
    fun `applySorting RECENT most recent timestamp first`() {
        val result = ConversationFilters.applySorting(items, SortOption.RECENT)
        assertEquals("today", result[0].id)
        assertEquals("thirtyfive-days", result[3].id)
    }

    @Test
    fun `applySorting OLDEST oldest timestamp first`() {
        val result = ConversationFilters.applySorting(items, SortOption.OLDEST)
        assertEquals("thirtyfive-days", result[0].id)
        assertEquals("today", result[3].id)
    }

    @Test
    fun `applySorting MOST_MESSAGES highest messageCount first`() {
        val result = ConversationFilters.applySorting(items, SortOption.MOST_MESSAGES)
        assertEquals("today", result[0].id) // messageCount = 10
        assertEquals("thirtyfive-days", result[3].id) // messageCount = 1
    }

    @Test
    fun `applySorting ALPHABETICAL alphabetical by projectName`() {
        val result = ConversationFilters.applySorting(items, SortOption.ALPHABETICAL)
        // alpha, alpha, beta, gamma
        assertEquals("alpha", result[0].projectName)
        assertEquals("gamma", result[3].projectName)
    }

    @Test
    fun `applySorting LEAST_MESSAGES lowest messageCount first`() {
        val result = ConversationFilters.applySorting(items, SortOption.LEAST_MESSAGES)
        assertEquals("thirtyfive-days", result[0].id) // messageCount = 1
        assertEquals("today", result[3].id) // messageCount = 10
    }

    @Test
    fun `applyFilters with dateRange ALL includes all items`() {
        val result = ConversationFilters.applyFilters(items, FilterOptions(dateRange = DateRangeOption.ALL))
        assertEquals(4, result.size)
    }

    @Test
    fun `applyFilters on empty list returns empty list`() {
        val result = ConversationFilters.applyFilters(emptyList(), FilterOptions())
        assertTrue(result.isEmpty())
    }
}
