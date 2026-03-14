package com.claudehistory.core.search

import com.claudehistory.core.model.ConversationMeta

class ConversationIndexer {

    private var metas: List<ConversationMeta> = emptyList()

    fun initialize() {
        // no-op: in-memory search needs no initialization
    }

    fun addDocuments(newMetas: List<ConversationMeta>) {
        metas = newMetas
    }

    fun search(query: String, limit: Int = 50): List<SearchResult> {
        if (query.isBlank()) return emptyList()
        val q = query.trim().lowercase()
        return metas
            .filter { meta ->
                meta.preview.lowercase().contains(q) ||
                meta.contentSnippet.lowercase().contains(q) ||
                meta.projectPath.lowercase().contains(q) ||
                meta.sessionId.lowercase().contains(q) ||
                meta.account.lowercase().contains(q) ||
                (meta.model?.lowercase()?.contains(q) == true)
            }
            .take(limit)
            .map { meta ->
                SearchResult(
                    id = meta.id,
                    score = 1.0f,
                    projectPath = meta.projectPath,
                    preview = meta.preview
                )
            }
    }

    fun clear() {
        metas = emptyList()
    }

    fun dispose() {
        metas = emptyList()
    }
}
