package com.aidetect.hud.knowledge

data class KnowledgeFact(
    val id: String,
    val subject: String,
    val predicate: String,
    val value: String,
    val category: String = "general",
    val source: String = "user",
    val confidence: Float = 1f,
    val verified: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

data class KnowledgeRelation(
    val fromId: String,
    val relation: String,
    val toId: String,
    val confidence: Float = 1f
)

data class KnowledgeFeedback(
    val objectLabel: String,
    val correctedLabel: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class KnowledgeMatch(val fact: KnowledgeFact, val similarity: Float)
