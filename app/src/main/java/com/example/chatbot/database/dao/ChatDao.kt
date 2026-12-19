package com.example.chatbot.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.chatbot.database.entities.ChatMessageEntity

@Dao
interface ChatDao {

    @Insert
    fun insertMessage(message: ChatMessageEntity)

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getMessagesForSession(sessionId: String): List<ChatMessageEntity>

    @Query("SELECT DISTINCT sessionId FROM chat_messages ORDER BY timestamp DESC")
    fun getAllSessionIds(): List<String>

    @Query("SELECT * FROM chat_messages WHERE isUser = 1 GROUP BY sessionId ORDER BY timestamp DESC")
    fun getSessionPreviews(): List<ChatMessageEntity>

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    fun deleteSession(sessionId: String)

    @Query("SELECT COUNT(*) FROM chat_messages")
    fun getTotalMessageCount(): Int

    @Query("SELECT COUNT(*) FROM chat_messages WHERE provider = :provider")
    fun getMessageCountByProvider(provider: String): Int

    @Insert
    fun insertMessages(messages: List<ChatMessageEntity>)

    @Query("SELECT DISTINCT sessionId FROM chat_messages WHERE username = :username ORDER BY timestamp DESC")
    fun getSessionIdsForUser(username: String): List<String>

    @Query("SELECT COUNT(*) FROM chat_messages WHERE username = :username AND isUser = 1")
    suspend fun getTotalMessageCountForUser(username: String): Int
    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentMessagesForSession(sessionId: String, limit: Int): List<ChatMessageEntity>
    @Query("SELECT DISTINCT sessionId FROM chat_messages WHERE username = :username AND chatMode = :chatMode ORDER BY timestamp DESC")
    fun getSessionIdsForUserAndMode(username: String, chatMode: String): List<String>
}