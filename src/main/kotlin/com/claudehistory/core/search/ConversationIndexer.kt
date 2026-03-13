package com.claudehistory.core.search

import com.claudehistory.core.model.ConversationMeta
import org.apache.lucene.analysis.standard.StandardAnalyzer
import org.apache.lucene.document.Document
import org.apache.lucene.document.Field
import org.apache.lucene.document.StringField
import org.apache.lucene.document.TextField
import org.apache.lucene.index.IndexWriter
import org.apache.lucene.index.IndexWriterConfig
import org.apache.lucene.index.Term
import org.apache.lucene.queryparser.classic.MultiFieldQueryParser
import org.apache.lucene.queryparser.classic.QueryParser
import org.apache.lucene.search.SearcherFactory
import org.apache.lucene.search.SearcherManager
import org.apache.lucene.store.ByteBuffersDirectory

class ConversationIndexer {

    private val directory = ByteBuffersDirectory()
    private val analyzer = StandardAnalyzer()
    private var writer: IndexWriter? = null
    private var searcherManager: SearcherManager? = null

    fun initialize() {
        val originalClassLoader = Thread.currentThread().contextClassLoader
        try {
            // Switch to plugin classloader so Lucene's ServiceLoader finds its Codec/PostingsFormat
            Thread.currentThread().contextClassLoader = this::class.java.classLoader

            val config = IndexWriterConfig(analyzer).apply {
                openMode = IndexWriterConfig.OpenMode.CREATE_OR_APPEND
            }
            writer = IndexWriter(directory, config)
            searcherManager = SearcherManager(writer, true, true, SearcherFactory())
        } finally {
            Thread.currentThread().contextClassLoader = originalClassLoader
        }
    }

    fun addDocuments(metas: List<ConversationMeta>) {
        for (meta in metas) {
            val doc = Document()
            doc.add(StringField("id", meta.id, Field.Store.YES))
            doc.add(TextField("preview", meta.preview, Field.Store.YES))
            doc.add(TextField("contentSnippet", meta.contentSnippet, Field.Store.NO))
            doc.add(TextField("projectPath", meta.projectPath, Field.Store.YES))
            doc.add(StringField("sessionId", meta.sessionId, Field.Store.YES))
            doc.add(TextField("account", meta.account, Field.Store.NO))
            doc.add(TextField("model", meta.model ?: "", Field.Store.NO))
            writer?.updateDocument(Term("id", meta.id), doc)
        }
        writer?.commit()
        searcherManager?.maybeRefresh()
    }

    fun search(query: String, limit: Int = 50): List<SearchResult> {
        if (query.isBlank()) return emptyList()

        searcherManager?.maybeRefresh()

        val searcher = searcherManager?.acquire() ?: return emptyList()
        try {
            val fields = arrayOf("preview", "contentSnippet", "projectPath", "sessionId", "account", "model")
            val parser = MultiFieldQueryParser(fields, analyzer)
            parser.defaultOperator = QueryParser.Operator.OR

            val luceneQuery = try {
                parser.parse(QueryParser.escape(query) + "*")
            } catch (_: Exception) {
                try {
                    parser.parse(QueryParser.escape(query))
                } catch (_: Exception) {
                    return emptyList()
                }
            }

            val topDocs = searcher.search(luceneQuery, limit)
            val storedFields = searcher.storedFields()

            return topDocs.scoreDocs.map { scoreDoc ->
                val doc = storedFields.document(scoreDoc.doc)
                SearchResult(
                    id = doc.get("id") ?: "",
                    score = scoreDoc.score,
                    projectPath = doc.get("projectPath") ?: "",
                    preview = doc.get("preview")
                )
            }
        } finally {
            searcherManager?.release(searcher)
        }
    }

    fun clear() {
        writer?.deleteAll()
        writer?.commit()
        searcherManager?.maybeRefresh()
    }

    fun dispose() {
        try { searcherManager?.close() } catch (_: Exception) {}
        try { writer?.close() } catch (_: Exception) {}
        try { directory.close() } catch (_: Exception) {}
    }
}
