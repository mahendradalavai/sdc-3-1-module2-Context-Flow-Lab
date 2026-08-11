package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ContextFlowDao {

    // Chat Sessions
    @Query("SELECT * FROM chat_sessions ORDER BY createdAt DESC")
    fun getAllSessions(): Flow<List<ChatSessionEntity>>

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    fun getSessionById(sessionId: String): Flow<ChatSessionEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ChatSessionEntity)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: String)

    // Message Turns
    @Query("SELECT * FROM message_turns WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getTurnsForSession(sessionId: String): Flow<List<MessageTurnEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTurn(turn: MessageTurnEntity)

    @Query("DELETE FROM message_turns WHERE sessionId = :sessionId")
    suspend fun deleteTurnsForSession(sessionId: String)

    // Extracted Memories
    @Query("SELECT * FROM extracted_memories WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getMemoriesForSession(sessionId: String): Flow<List<ExtractedMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: ExtractedMemoryEntity)

    @Query("DELETE FROM extracted_memories WHERE sessionId = :sessionId")
    suspend fun deleteMemoriesForSession(sessionId: String)
}
