package com.claudehistory.terminal

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import java.util.concurrent.ConcurrentHashMap

/**
 * Wave 0 test scaffold for Phase 7 terminal integration.
 *
 * Pure-logic tests (TERM-02, TERM-04, TERM-05) run green immediately using local helpers
 * or standard JDK types. TERM-01 and TERM-03 stubs are @Disabled until Wave 1 implements
 * TerminalManager.buildResumeCommand (internal) and the terminal tab creation logic.
 */
class TerminalManagerTest {

    /**
     * Local helper that mirrors the production command-building logic Wave 1 will implement
     * in TerminalManager.buildResumeCommand(). Tests against this spec are green in Wave 0.
     */
    private fun buildCmd(sessionId: String, account: String?): String {
        val parts = mutableListOf("claude", "--resume", sessionId)
        if (!account.isNullOrBlank()) {
            parts.addAll(listOf("--account", account))
        }
        return parts.joinToString(" ")
    }

    // ---- TERM-02: command building without account ----

    @Test
    fun `TERM-02 command without account`() {
        assertEquals("claude --resume abc12345", buildCmd("abc12345", null))
    }

    @Test
    fun `TERM-02 command with blank account omitted`() {
        assertEquals("claude --resume abc12345", buildCmd("abc12345", ""))
    }

    // ---- TERM-04: command building with account ----

    @Test
    fun `TERM-04 command with account`() {
        assertEquals("claude --resume abc12345 --account myaccount", buildCmd("abc12345", "myaccount"))
    }

    @Test
    fun `TERM-04 whitespace account omitted`() {
        assertEquals("claude --resume abc12345", buildCmd("abc12345", "   "))
    }

    // ---- TERM-05: session-active tracking via ConcurrentHashMap ----

    @Test
    fun `TERM-05 fresh map has no active sessions`() {
        val sessions = ConcurrentHashMap<String, String>()
        assertFalse(sessions.containsKey("any"))
    }

    @Test
    fun `TERM-05 session active after add`() {
        val sessions = ConcurrentHashMap<String, String>()
        sessions["sess1"] = "tabName"
        assertTrue(sessions.containsKey("sess1"))
    }

    // ---- TERM-01: tab name format (Wave 1 stub) ----

    @Test
    @Disabled("Wave 0 stub — requires Wave 1 TerminalManager implementation")
    fun `TERM-01 tab name format`() {
        // Expected: tab name = "Claude: " + sessionId.take(8)
        // Verify by calling TerminalManager and inspecting the opened terminal tab title.
        // Will be wired in Wave 1 when TerminalManager.resumeSession() is implemented.
    }

    // ---- TERM-03: working directory resolution (Wave 1 stubs) ----

    @Test
    @Disabled("Wave 0 stub — requires Wave 1 TerminalManager implementation")
    fun `TERM-03 working directory uses projectPath`() {
        // Expected: when projectPath is non-blank, the terminal tab opens with workingDir = projectPath
        // Will be wired in Wave 1.
    }

    @Test
    @Disabled("Wave 0 stub — requires Wave 1 TerminalManager implementation")
    fun `TERM-03 working directory falls back to project basePath`() {
        // Expected: when projectPath is null/blank, workingDir = project.basePath
        // Will be wired in Wave 1.
    }
}
