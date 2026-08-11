package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "extracted_memories")
data class ExtractedMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sessionId: String,
    val key: String,
    val value: String,
    val sourceTurnIndex: Int,
    val timestamp: Long = System.currentTimeMillis()
)
