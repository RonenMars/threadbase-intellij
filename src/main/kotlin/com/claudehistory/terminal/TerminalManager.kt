package com.claudehistory.terminal

import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project

/**
 * Stub for Phase 7 terminal integration.
 * resumeSession() will send `claude --resume <sessionId>` in a new terminal tab.
 */
class TerminalManager private constructor(private val project: Project) {

    fun resumeSession(sessionId: String, projectPath: String?) {
        thisLogger().info("TerminalManager.resumeSession stub — Phase 7 not yet implemented. sessionId=$sessionId, projectPath=$projectPath")
    }

    fun isSessionActive(sessionId: String): Boolean = false

    companion object {
        fun getInstance(project: Project): TerminalManager = TerminalManager(project)
    }
}
