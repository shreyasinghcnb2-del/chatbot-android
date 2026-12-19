package com.example.chatbot.database.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
@Entity(tableName = "usage_metrics")
data class UsageMetricEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sessionId: String,
    @ColumnInfo(name = "username") val username: String,
    val eventType: String,          // from MetricEvent enum
    val provider: String,           // which AI provider
    val chatMode: String,           // prsnl or business
    val responseTimeMs: Long = 0L,  // how long AI took to respond
    val isError: Boolean = false,   // did it fail?
    val timestamp: Long = System.currentTimeMillis()
)