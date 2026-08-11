package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_sessions")
data class ChatSessionEntity(
    @PrimaryKey val id: String,
    val title: String,
    val systemInstruction: String,
    val strategy: String, // FULL_HISTORY, SLIDING_WINDOW, ENTITY_MEMORY, SUMMARY_BUFFER
    val windowSize: Int = 4,
    val isMemoryExtractionEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
