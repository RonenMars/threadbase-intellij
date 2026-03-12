package com.claudehistory.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

/**
 * Placeholder unit test to confirm JUnit 5 + opentest4j are wired correctly.
 * Phase 1 will replace this with ConversationScanner unit tests.
 *
 * If this test fails with NoClassDefFoundError: org/opentest4j/AssertionFailedError,
 * add to build.gradle.kts testRuntimeOnly: org.opentest4j:opentest4j:1.3.0
 */
class ScannerPlaceholderTest {

    @Test
    fun `junit5 test framework is wired correctly`() {
        val message = "Hello Claude"
        assertNotNull(message)
        assertEquals(12, message.length)
    }

    @Test
    fun `string operations work as expected`() {
        val sessionId = "sess-abc123"
        assertEquals(true, sessionId.startsWith("sess-"))
        assertEquals("abc123", sessionId.removePrefix("sess-"))
    }
}
