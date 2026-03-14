package com.claudehistory.services

import com.claudehistory.core.filters.ConversationFilters
import com.claudehistory.core.filters.FilterOptions
import com.claudehistory.core.model.Conversation
import com.claudehistory.core.model.ConversationMeta
import com.claudehistory.core.profiles.ProfileManager
import com.claudehistory.core.scanner.ConversationScanner
import com.claudehistory.core.search.ConversationIndexer
import com.claudehistory.core.search.SearchResult
import com.intellij.openapi.Disposable
import com.intellij.openapi.project.Project
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.nio.file.Path

class HistoryService(private val project: Project, private val cs: CoroutineScope) : Disposable {

    private val scanner = ConversationScanner()
    private val indexer = ConversationIndexer()
    private var allMeta: List<ConversationMeta> = emptyList()
    private var initialized = false
    private val initMutex = Mutex()

    companion object {
        fun getInstance(project: Project): HistoryService {
            return project.getService(HistoryService::class.java)
        }
    }

    suspend fun ensureInitialized(onProgress: (Int) -> Unit = {}) {
        initMutex.withLock {
            if (initialized) return
            val storageDir = getStorageDir()
            val profilesConfig = ProfileManager.loadProfiles(storageDir)
            val configDirs = ProfileManager.getConfigDirs(profilesConfig)
            indexer.initialize()
            val results = scanner.scanAllMeta(configDirs, onProgress = { scanned, _ -> onProgress(scanned) })
            indexer.addDocuments(results)
            allMeta = results
            initialized = true
        }
    }

    fun getAllMeta(): List<ConversationMeta> = allMeta

    suspend fun loadConversation(id: String): Conversation? = scanner.loadConversation(id)

    fun search(query: String): List<SearchResult> = indexer.search(query)

    suspend fun refresh(onProgress: (Int) -> Unit = {}) {
        initMutex.withLock {
            initialized = false
            indexer.clear()
            val storageDir = getStorageDir()
            val profilesConfig = ProfileManager.loadProfiles(storageDir)
            val configDirs = ProfileManager.getConfigDirs(profilesConfig)
            indexer.initialize()
            val results = scanner.scanAllMeta(configDirs, onProgress = { scanned, _ -> onProgress(scanned) })
            indexer.addDocuments(results)
            allMeta = results
            initialized = true
        }
    }

    fun getFilteredMeta(options: FilterOptions): List<ConversationMeta> {
        return ConversationFilters.applyFilters(allMeta, options)
    }

    private fun getStorageDir(): Path {
        return Path.of(System.getProperty("user.home"), ".claude-history-plugin")
    }

    override fun dispose() {
        indexer.dispose()
    }
}
