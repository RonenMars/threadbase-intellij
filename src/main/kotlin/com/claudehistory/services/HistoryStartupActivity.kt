package com.claudehistory.services

import com.claudehistory.core.profiles.ProfileManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.startup.ProjectActivity
import java.nio.file.Path

class HistoryStartupActivity : ProjectActivity {
    override suspend fun execute(project: Project) {
        // SVCL-04: Only pre-warm ProfileManager, NO JSONL scanning
        // SVCL-06: Must complete in <50ms
        val storageDir = Path.of(System.getProperty("user.home"), ".claude-history-plugin")
        ProfileManager.ensureProfilesExist(storageDir)
    }
}
