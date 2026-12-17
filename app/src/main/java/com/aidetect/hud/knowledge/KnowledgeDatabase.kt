package com.aidetect.hud.knowledge

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/** Local facts, relationships, feedback and optional vectors from a real embedding model. */
class KnowledgeDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "fusion_knowledge.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE facts(
            id TEXT PRIMARY KEY, subject TEXT NOT NULL, predicate TEXT NOT NULL,
            value TEXT NOT NULL, category TEXT NOT NULL, source TEXT NOT NULL,
            confidence REAL NOT NULL, verified INTEGER NOT NULL, updated_at INTEGER NOT NULL,
            embedding BLOB)""")
        db.execSQL("CREATE INDEX facts_subject_idx ON facts(subject)")
        db.execSQL("CREATE INDEX facts_category_idx ON facts(category)")
        db.execSQL("""CREATE TABLE relations(
            from_id TEXT NOT NULL, relation TEXT NOT NULL, to_id TEXT NOT NULL,
            confidence REAL NOT NULL, PRIMARY KEY(from_id, relation, to_id))""")
        db.execSQL("""CREATE TABLE feedback(
            id INTEGER PRIMARY KEY AUTOINCREMENT, object_label TEXT NOT NULL,
            corrected_label TEXT NOT NULL, note TEXT NOT NULL, created_at INTEGER NOT NULL)""")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Add explicit migrations when the schema version changes.
    }

    @Synchronized
    fun putFact(fact: KnowledgeFact, embedding: FloatArray? = null) {
        val values = ContentValues().apply {
            put("id", fact.id); put("subject", fact.subject); put("predicate", fact.predicate)
            put("value", fact.value); put("category", fact.category); put("source", fact.source)
            put("confidence", fact.confidence.coerceIn(0f, 1f))
            put("verified", if (fact.verified) 1 else 0); put("updated_at", fact.updatedAt)
            if (embedding != null) put("embedding", encodeVector(embedding))
        }
        writableDatabase.insertWithOnConflict("facts", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun putRelation(relation: KnowledgeRelation) {
        val values = ContentValues().apply {
            put("from_id", relation.fromId); put("relation", relation.relation)
            put("to_id", relation.toId); put("confidence", relation.confidence.coerceIn(0f, 1f))
        }
        writableDatabase.insertWithOnConflict("relations", null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun saveFeedback(feedback: KnowledgeFeedback) {
        val values = ContentValues().apply {
            put("object_label", feedback.objectLabel); put("corrected_label", feedback.correctedLabel)
            put("note", feedback.note); put("created_at", feedback.createdAt)
        }
        writableDatabase.insert("feedback", null, values)
    }

    fun searchText(query: String, limit: Int = 30): List<KnowledgeFact> {
        val term = query.trim()
        if (term.isEmpty()) return emptyList()
        val pattern = "%${term.replace("%", "\\%").replace("_", "\\_")}%"
        val sql = """SELECT id,subject,predicate,value,category,source,confidence,verified,updated_at
            FROM facts WHERE subject LIKE ? OR predicate LIKE ? OR value LIKE ? OR category LIKE ?
            ORDER BY verified DESC, confidence DESC, updated_at DESC LIMIT ?"""
        val result = mutableListOf<KnowledgeFact>()
        readableDatabase.rawQuery(sql, arrayOf(pattern, pattern, pattern, pattern, limit.coerceIn(1, 200).toString())).use { c ->
            while (c.moveToNext()) result += c.toFact()
        }
        return result
    }

    fun searchSimilar(queryVector: FloatArray, limit: Int = 10): List<KnowledgeMatch> {
        if (queryVector.isEmpty()) return emptyList()
        val matches = mutableListOf<KnowledgeMatch>()
        readableDatabase.rawQuery(
            "SELECT id,subject,predicate,value,category,source,confidence,verified,updated_at,embedding FROM facts WHERE embedding IS NOT NULL",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val vector = decodeVector(c.getBlob(9)) ?: continue
                val score = cosine(queryVector, vector)
                if (score > 0f) matches += KnowledgeMatch(c.toFact(), score)
            }
        }
        return matches.sortedByDescending { it.similarity }.take(limit.coerceIn(1, 100))
    }

    fun getRelations(entityId: String): List<KnowledgeRelation> {
        val result = mutableListOf<KnowledgeRelation>()
        readableDatabase.rawQuery(
            "SELECT from_id,relation,to_id,confidence FROM relations WHERE from_id=? OR to_id=?",
            arrayOf(entityId, entityId)
        ).use { c ->
            while (c.moveToNext()) result += KnowledgeRelation(c.getString(0), c.getString(1), c.getString(2), c.getFloat(3))
        }
        return result
    }

    fun factCount(): Long = readableDatabase.rawQuery("SELECT COUNT(*) FROM facts", null).use {
        if (it.moveToFirst()) it.getLong(0) else 0L
    }

    private fun android.database.Cursor.toFact() = KnowledgeFact(
        getString(0), getString(1), getString(2), getString(3), getString(4),
        getString(5), getFloat(6), getInt(7) == 1, getLong(8)
    )

    private fun encodeVector(vector: FloatArray): ByteArray {
        val buffer = ByteBuffer.allocate(vector.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        vector.forEach { buffer.putFloat(it) }
        return buffer.array()
    }

    private fun decodeVector(bytes: ByteArray): FloatArray? {
        if (bytes.isEmpty() || bytes.size % 4 != 0) return null
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(bytes.size / 4) { buffer.float }
    }

    private fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size) return 0f
        var dot = 0.0; var aa = 0.0; var bb = 0.0
        for (i in a.indices) { dot += a[i] * b[i]; aa += a[i] * a[i]; bb += b[i] * b[i] }
        val denominator = sqrt(aa) * sqrt(bb)
        return if (denominator == 0.0) 0f else (dot / denominator).toFloat()
    }
}
