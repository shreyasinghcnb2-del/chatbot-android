package com.example.chatbot.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.chatbot.database.entities.UsageMetricEntity

@Dao
interface MetricsDao {

    @Insert
    fun insertMetric(metric: UsageMetricEntity)

    @Query("SELECT AVG(responseTimeMs) FROM usage_metrics WHERE provider = :provider AND isError = 0")
    fun getAvgResponseTimeByProvider(provider: String): Double

    @Query("SELECT COUNT(*) FROM usage_metrics WHERE provider = :provider AND isError = 1")
    fun getErrorCountByProvider(provider: String): Int

    @Query("SELECT COUNT(*) FROM usage_metrics WHERE provider = :provider AND eventType = 'RESPONSE_RECEIVED'")
    fun getUsageCountByProvider(provider: String): Int

    @Query("SELECT COUNT(*) FROM usage_metrics WHERE chatMode = :mode AND eventType = 'MESSAGE_SENT'")
    fun getUsageByMode(mode: String): Int

    @Query("SELECT COUNT(*) FROM usage_metrics WHERE eventType = 'SESSION_STARTED'")
    fun getTotalSessions(): Int

    @Query("SELECT COUNT(*) FROM usage_metrics WHERE eventType = 'DOCUMENT_UPLOADED'")
    fun getTotalDocumentsUploaded(): Int

    @Query("SELECT * FROM usage_metrics ORDER BY timestamp DESC")
    fun getAllMetrics(): List<UsageMetricEntity>
    @Query("SELECT COUNT(DISTINCT sessionId) FROM usage_metrics WHERE username = :username AND eventType = 'MESSAGE_SENT'")
    fun getTotalSessionsForUser(username: String): Int

    @Query("SELECT COUNT(*) FROM usage_metrics WHERE eventType = 'DOCUMENT_UPLOADED' AND username = :username")
    fun getTotalDocumentsUploadedForUser(username: String): Int

    @Query("SELECT COUNT(*) FROM usage_metrics WHERE provider = :provider AND eventType = 'RESPONSE_RECEIVED' AND username = :username")
    fun getUsageCountByProviderForUser(provider: String, username: String): Int

    @Query("SELECT AVG(responseTimeMs) FROM usage_metrics WHERE provider = :provider AND isError = 0 AND username = :username")
    fun getAvgResponseTimeByProviderForUser(provider: String, username: String): Double
    @Query("SELECT COUNT(*) FROM usage_metrics WHERE chatMode LIKE :mode || '%' AND eventType = 'RESPONSE_RECEIVED' AND username = :username")
    fun getUsageByModeForUser(mode: String, username: String): Int
}