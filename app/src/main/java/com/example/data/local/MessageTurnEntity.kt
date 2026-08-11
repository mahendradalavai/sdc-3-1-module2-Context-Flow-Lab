package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "message_turns")
data class MessageTurnEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val sender: String, // USER, ASSISTANT, SYSTEM, MEMORY_INJECTION
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val tokenCount: Int = 0,
    val resolvedIntent: String = "",
    val extractedEntitiesJson: String = "{}",
    val isIncludedInContextWindow: Boolean = true,
    val rawPayloadSent: String = ""
)
