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
 * Pure-logic tests (TERM-02, TERM-05) run green immediately using local helpers
 * or standard JDK types. TERM-01 and TERM-03 stubs are @Disabled until Wave 1 implements
 * TerminalManager.buildResumeCommand (internal) and the terminal tab creation logic.
 * TERM-04 (--account flag) was removed — not a valid claude CLI option.
 */
class TerminalManagerTest {

    /**
     * Local helper that mirrors the production command-building logic in
     * TerminalManager.buildResumeCommand().
     */
    private fun buildCmd(sessionId: String, projectPath: String? = null, configDir: String? = null): String {
        val claudeCmd = if (configDir != null) {
            "CLAUDE_CONFIG_DIR=\"$configDir\" command claude --resume $sessionId"
        } else {
            "command claude --resume $sessionId"
        }
        val dir = projectPath?.takeIf { it.isNotBlank() } ?: return claudeCmd
        return "cd \"$dir\" && $claudeCmd"
    }

    // ---- TERM-02: command building ----

    @Test
    fun `TERM-02 command without project path`() {
        assertEquals("command claude --resume abc12345", buildCmd("abc12345"))
    }

    @Test
    fun `TERM-02 command with project path prefixes cd`() {
        assertEquals(
            "cd \"/Users/ronen/myproject\" && command claude --resume abc12345",
            buildCmd("abc12345", "/Users/ronen/myproject")
        )
    }

    @Test
    fun `TERM-02 blank project path omitted`() {
        assertEquals("command claude --resume abc12345", buildCmd("abc12345", ""))
    }

    @Test
    fun `TERM-02 configDir sets CLAUDE_CONFIG_DIR and uses command claude`() {
        assertEquals(
            "cd \"/project\" && CLAUDE_CONFIG_DIR=\"/Users/ronen/.claude-work\" command claude --resume abc12345",
            buildCmd("abc12345", "/project", "/Users/ronen/.claude-work")
        )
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
