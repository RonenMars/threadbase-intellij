package com.claudehistory.core.search

data class SearchResult(
    val id: String,
    val score: Float,
    val projectPath: String,
    val preview: String?
)
