package com.aidetect.hud.knowledge

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/** Async app facade; database work never blocks the camera analysis thread. */
class KnowledgeEngine(context: Context) : AutoCloseable {
    private val database = KnowledgeDatabase(context)
    private val io: ExecutorService = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun addFact(
        subject: String, predicate: String, value: String,
        category: String = "general", source: String = "user",
        confidence: Float = 1f, verified: Boolean = false,
        embedding: FloatArray? = null
    ) {
        val fact = KnowledgeFact(
            UUID.randomUUID().toString(), subject.trim(), predicate.trim(), value.trim(),
            category.trim(), source.trim(), confidence, verified
        )
        if (fact.subject.isNotEmpty() && fact.predicate.isNotEmpty() && fact.value.isNotEmpty()) {
            io.execute { database.putFact(fact, embedding) }
        }
    }

    fun addRelation(fromId: String, relation: String, toId: String, confidence: Float = 1f) {
        io.execute { database.putRelation(KnowledgeRelation(fromId, relation, toId, confidence)) }
    }

    fun recordCorrection(originalLabel: String, correctedLabel: String, note: String = "") {
        if (originalLabel.isBlank() || correctedLabel.isBlank()) return
        io.execute {
            database.saveFeedback(KnowledgeFeedback(originalLabel.trim(), correctedLabel.trim(), note.trim()))
            database.putFact(KnowledgeFact(
                id = "correction:${UUID.randomUUID()}",
                subject = correctedLabel.trim(), predicate = "user_correction_of",
                value = originalLabel.trim(), category = "feedback",
                source = "user_feedback", confidence = 1f, verified = true
            ))
        }
    }

    fun search(query: String, limit: Int = 30, onResult: (List<KnowledgeFact>) -> Unit) {
        io.execute { val result = database.searchText(query, limit); main.post { onResult(result) } }
    }

    fun searchByEmbedding(vector: FloatArray, limit: Int = 10, onResult: (List<KnowledgeMatch>) -> Unit) {
        io.execute { val result = database.searchSimilar(vector, limit); main.post { onResult(result) } }
    }

    fun count(onResult: (Long) -> Unit) {
        io.execute { val result = database.factCount(); main.post { onResult(result) } }
    }

    override fun close() { io.shutdown(); database.close() }
}
